package mmorpg.fabric.mob;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import mmorpg.core.Obj;
import mmorpg.fabric.DamageNumbers;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.boss.BossKit;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.Status;
import mmorpg.fabric.skill.V;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-04 나라 섬 몬스터의 특성 (사용자 "몬스터가 섬마다 다 다르게 하고 싶은데 같은 경우가 좀 있는듯 몬스터 추가하자" — rules_more.json MONSTERS 의
 * gust · strike · bubble · gaze · well, 갓파의 씨름 박치기는 멧돼지 돌진 길 Monsters.charge (fx water)). 공허 특성 (VoidMonsters) 과 같은 틀:
 * 달려들기 대신 (Monsters.fightStep → VoidMonsters.tryTrait → 여기), 진행은 Fight.voidRun (VoidMonsters.Run — kind 로 나눔).
 * <ul>
 * <li>가마이타치 gust (칼바람): 몸을 낮춤 (prep 틱 — 지나갈 길에 바람 자국) → 바람이 되어 꿰뚫고 지나감 (speed 칸/틱 · dash 틱) — 지나간 길 width 칸 안의 사람을
 * 한 번씩 벰 (× mult · 베임 bleed 초 시듦). 벽에 막히면 멈춤</li>
 * <li>라이주 strike (벼락 타기): 털을 곤두세움 (prep 틱 — 떨어질 자리에 금빛 경고 원) → 벼락이 되어 솟구쳐 사라짐 (air 틱 — 맞지 않음) → 경고 원에 벼락과
 * 함께 내리꽂힘 (둘레 radius 칸 × mult · 감전 stun 초 마비)</li>
 * <li>부유 가오리 bubble (무게 빼앗기): keep 칸 밖 range 안이면 제자리에서 배를 빛내 (charge 틱) 무게 없는 거품을 쏨 (speed · homing) → 사람 · 벽 · 수명에 터짐
 * (둘레 radius 칸 attack · 띄움 lift · float 초 천천히 내려옴)</li>
 * <li>바실리스크 gaze (석화 시선): 몸을 일으켜 눈을 빛냄 (prep 틱 — 앞 arc 도 부채꼴 경고 · 둘레 사람에게 "눈을 돌리세요") → 그 순간 range 칸 · 부채꼴 안에서
 * 바실리스크를 보고 있던 사람 (시선과 facing 도 안) 은 stone 초 굳음 (속박 · 침묵 · 나약함), 아니면 × mult</li>
 * <li>분동 골렘 well (무게 더하기): 두 추를 들어 올림 (prep 틱 — 둘레 radius 칸을 pull 칸/틱 끌어당김) → 내려찍음 (둘레 slam 칸 × mult · heavy 구속)</li>
 * </ul>
 */
public final class NationTraits {
    private NationTraits() {}

    // ------------------------------------------------------------ 설정

    public record Gust(double range, double min, int every, int prep, double speed, int dash, double width, double mult, double bleed) {}

    public record Strike(double range, double min, int every, int prep, int air, double radius, double mult, double stun) {}

    public record Bubble(double range, double keep, int every, int charge, double speed, int life, double radius, double attack, double homing, double lift,
            double floatSec) {}

    public record Gaze(double range, int every, int prep, double arc, double mult, double stone, double facing) {}

    public record Well(double range, int every, int prep, double radius, double pull, double slam, double mult, double heavySec, int heavyAmp) {}

    static Gust gust(Obj o) {
        Obj g = o.objOrNull("gust");
        return g == null ? null : new Gust(g.num("range"), g.num("min"), (int) g.num("every"), (int) g.num("prep"), g.num("speed"), (int) g.num("dash"), g.num("width"),
                g.num("mult"), g.numOr("bleed", 0));
    }

    static Strike strike(Obj o) {
        Obj s = o.objOrNull("strike");
        return s == null ? null : new Strike(s.num("range"), s.num("min"), (int) s.num("every"), (int) s.num("prep"), (int) s.num("air"), s.num("radius"), s.num("mult"),
                s.numOr("stun", 0));
    }

    static Bubble bubble(Obj o) {
        Obj b = o.objOrNull("bubble");
        return b == null ? null : new Bubble(b.num("range"), b.num("keep"), (int) b.num("every"), (int) b.num("charge"), b.num("speed"), (int) b.num("life"),
                b.num("radius"), b.num("attack"), b.numOr("homing", 0), b.numOr("lift", 0), b.numOr("float", 0));
    }

    static Gaze gaze(Obj o) {
        Obj g = o.objOrNull("gaze");
        return g == null ? null : new Gaze(g.num("range"), (int) g.num("every"), (int) g.num("prep"), g.num("arc"), g.num("mult"), g.num("stone"), g.num("facing"));
    }

    static Well well(Obj o) {
        Obj w = o.objOrNull("well");
        if (w == null) return null;
        List<Object> h = w.listOrNull("heavy");
        return new Well(w.num("range"), (int) w.num("every"), (int) w.num("prep"), w.num("radius"), w.num("pull"), w.num("slam"), w.num("mult"),
                h != null && h.size() >= 2 ? ((Number) h.get(0)).doubleValue() : 0, h != null && h.size() >= 2 ? ((Number) h.get(1)).intValue() : 0);
    }

    // ------------------------------------------------------------ 색 · 소리

    static final double[] WIND = {0.62, 1.0, 0.8};
    static final double[] WIND_CORE = {0.93, 1.0, 0.97};
    static final double[] VOLT = {1.0, 0.84, 0.25};
    static final double[] VOLT_CORE = {1.0, 0.99, 0.86};
    static final double[] VOLT_BLUE = {0.6, 0.8, 1.0};
    /** 물보라 (룬 파도와 같은 색) */
    static final double[] WATER = RuneKit.colorOf("tide")[0];
    static final double[] FOAM = RuneKit.colorOf("tide")[1];
    static final double[] RAY = {0.5, 0.94, 1.0};
    static final double[] RAY_CORE = {0.93, 1.0, 1.0};
    static final double[] AMBER = {1.0, 0.7, 0.18};
    static final double[] AMBER_CORE = {1.0, 0.95, 0.72};
    static final double[] STONE = {0.66, 0.63, 0.58};
    static final double[] WEIGHT = {1.0, 0.78, 0.28};
    static final double[] WEIGHT_CORE = {1.0, 0.96, 0.76};
    static final double[] LAPIS = {0.32, 0.52, 1.0};
    static final int STONE_RGB = 0x9a948a;
    static final int SAND_RGB = 0xd8c48e;

    /** 나라 몬스터가 쓰는 소리 (시험이 모두 자바 소리로 풀리는지 봄) */
    public static final List<String> SOUNDS = List.of("entity.breeze.charge", "entity.breeze.wind_burst", "entity.breeze.shoot", "entity.breeze.idle_air",
            "entity.player.attack.sweep", "entity.warden.sonic_charge", "entity.lightning_bolt.thunder", "entity.lightning_bolt.impact", "item.trident.thunder",
            "entity.elder_guardian.curse", "block.deepslate.place", "block.beacon.activate", "item.mace.smash_ground_heavy", "entity.player.splash",
            "entity.generic.splash", "entity.fox.screech", "entity.cat.hiss", "entity.iron_golem.attack", "block.amethyst_block.chime");

    // ------------------------------------------------------------ 상태

    /** 날아가는 무게 없는 거품 */
    private static final List<BubbleShot> BUBBLES = new ArrayList<>();
    /** 시험 · 사진첩: 쏜 · 터진 거품 수, 마지막 석화 · 감전 · 끌림 · 벰 수 */
    public static int bubblesFired;
    public static int bubblesBurst;
    public static int lastPetrified;
    public static int lastGazeHit;
    public static int lastStunned;
    public static int lastPulled;
    public static int lastGustHits;
    public static int lastSlamHits;

    /** 이 클래스가 다루는 특성 이름 */
    static boolean handles(String kind) {
        return switch (kind) {
            case "gust", "strike", "bubble", "gaze", "well" -> true;
            default -> false;
        };
    }

    /** 기절 · 빙결로 끊기지 않는 단계 (바람이 된 돌진 · 공중 · 내리꽂힘) */
    static boolean uninterruptible(VoidMonsters.Run r) {
        return r.phase.equals("dash") || r.phase.equals("air");
    }

    // ------------------------------------------------------------ 시작 (VoidMonsters.tryTrait 에서)

    static boolean tryTrait(Monsters.Fight f, Monsters.Gap g, long now) {
        VoidMonsters.Traits t = f.k.traits();
        RpgMonster m = f.m;
        ServerPlayer p = f.player;
        double gap = g.gap();
        if (t.strike() != null && gap >= t.strike().min() && gap <= t.strike().range() && Math.abs(g.dy()) <= 3 && Monsters.canSee(m, f.k, p)) {
            startStrike(f, now);
            return true;
        }
        if (t.gust() != null && gap >= t.gust().min() && gap <= t.gust().range() && Math.abs(g.dy()) <= 2 && Monsters.canSee(m, f.k, p)) {
            startGust(f, now);
            return true;
        }
        if (t.bubble() != null && gap > f.k.reach() && gap <= t.bubble().range() && Monsters.canSee(m, f.k, p)) {
            startBubble(f, now);
            return true;
        }
        if (t.gaze() != null && gap <= t.gaze().range() && Monsters.canSee(m, f.k, p)) {
            startGaze(f, now);
            return true;
        }
        if (t.well() != null && gap <= t.well().range() && Math.abs(g.dy()) <= 3) {
            startWell(f, now);
            return true;
        }
        return false;
    }

    /**
     * 가까이 있어도 쓰는 특성 (Monsters.fightStep — 근접 공격보다 먼저): 바실리스크 석화 시선 · 분동 골렘 무게 더하기는 그 몬스터의 대표 기술이라
     * 근접 사거리 안에서도 재사용 대기마다 씀 (멀면 tryTrait 가 씀)
     */
    static boolean tryClose(Monsters.Fight f, Monsters.Gap g, long now) {
        VoidMonsters.Traits t = f.k.traits();
        if (t == null || (t.gaze() == null && t.well() == null) || f.voidRun != null || now < f.nextTrait) return false;
        RpgMonster m = f.m;
        ServerPlayer p = f.player;
        if (Monsters.rooted(m) || Monsters.hidden(p)) return false;
        if (t.gaze() != null && g.gap() <= t.gaze().range() && Monsters.canSee(m, f.k, p)) {
            startGaze(f, now);
            return true;
        }
        if (t.well() != null && g.gap() <= t.well().range() && Math.abs(g.dy()) <= 3) {
            startWell(f, now);
            return true;
        }
        return false;
    }

    /** 부유 가오리: 거품을 쏠 거리 (사거리 밖 · keep 안) 면 다가오지 않고 그 자리에 머묾 */
    static void hold(Monsters.Fight f, Monsters.Gap g, long now) {
        Bubble b = f.k.traits() != null ? f.k.traits().bubble() : null;
        if (b == null || f.voidRun != null) return;
        if (g.gap() > f.k.reach() + 0.4 && g.gap() <= b.keep() && Monsters.canSee(f.m, f.k, f.player)) {
            f.m.holdUntil = Math.max(f.m.holdUntil, now + 6);
            f.m.getNavigation().stop();
            VoidMonsters.face(f.m, f.player.position());
        }
    }

    // ------------------------------------------------------------ 진행 (2틱마다 — VoidMonsters.step)

    static void step(Monsters.Fight f, VoidMonsters.Run r, long now) {
        switch (r.kind) {
            case "gust" -> gustStep(f, r, now);
            case "strike" -> strikeStep(f, r, now);
            case "bubble" -> bubbleStep(f, r, now);
            case "gaze" -> gazeStep(f, r, now);
            case "well" -> wellStep(f, r, now);
            default -> f.voidRun = null;
        }
    }

    /** 틱마다 (VoidMonsters.tick): 칼바람 돌진 · 벼락 공중 · 끌어당김 */
    static void tickRun(Monsters.Fight f, VoidMonsters.Run r, long now) {
        if (r.kind.equals("gust") && r.phase.equals("dash")) gustTick(f, r, now);
        else if (r.kind.equals("strike") && r.phase.equals("air")) airTick(f, r, now);
        else if (r.kind.equals("well") && r.phase.equals("pull")) pullTick(f, r, now);
    }

    /** 특성을 그만둠 (대상이 사라짐 · 기절): 숨은 몸은 그 자리에 다시 드러남 */
    static void cancel(Monsters.Fight f, VoidMonsters.Run r, long now) {
        RpgMonster m = f.m;
        switch (r.kind) {
            case "gust" -> {
                m.stopAnimation("gust");
                Vec3 v = m.getDeltaMovement();
                m.setDeltaMovement(v.x * 0.2, v.y, v.z * 0.2);
                m.needsSync = true;
            }
            case "strike" -> {
                m.stopAnimation("strike");
                if (m.isInvisible()) m.setInvisible(false);
                VoidMonsters.phase(m, false);
            }
            case "gaze" -> m.stopAnimation("gaze");
            case "well" -> m.stopAnimation("well");
            default -> {
            }
        }
    }

    /** 몸 둘레 (1.5초마다): 갓파 물방울 · 가마이타치 바람 · 라이주 불꽃 · 가오리 빛 알갱이 · 골렘 금빛 */
    static void ambient(ServerLevel level, RpgMonster m, Monsters.Kind k) {
        double h = k.height();
        switch (k.key()) {
            case "kappa" -> level.sendParticles(ParticleTypes.FALLING_WATER, m.getX(), m.getY() + h * 0.95, m.getZ(), 3, 0.15, 0.05, 0.15, 0);
            case "kamaitachi" -> {
                level.sendParticles(ParticleTypes.CHERRY_LEAVES, m.getX(), m.getY() + h * 0.7, m.getZ(), 2, k.half() + 0.3, 0.3, k.half() + 0.3, 0.02);
                level.sendParticles(ParticleTypes.WAX_OFF, m.getX(), m.getY() + h * 0.5, m.getZ(), 2, k.half(), 0.2, k.half(), 0.5);
            }
            case "raiju" -> level.sendParticles(ParticleTypes.ELECTRIC_SPARK, m.getX(), m.getY() + h * 0.7, m.getZ(), 4, k.half() * 0.8, h * 0.25, k.half() * 0.8, 0.05);
            case "float_ray" -> level.sendParticles(ParticleTypes.END_ROD, m.getX(), m.getY() + h * 0.45, m.getZ(), 2, k.half(), 0.2, k.half(), 0.01);
            case "basilisk" -> {
                Vec3 eye = head(m, k);
                level.sendParticles(ParticleTypes.WAX_ON, eye.x, eye.y, eye.z, 1, 0.12, 0.05, 0.12, 0.1);
            }
            case "weight_golem" -> level.sendParticles(ParticleTypes.WAX_ON, m.getX(), m.getY() + h * 0.55, m.getZ(), 2, 0.4, 0.3, 0.4, 0.3);
            default -> {
            }
        }
    }

    /** 몸 둘레 알갱이가 있는 나라 몬스터 (Monsters.serverTick — 갓파는 특성이 없어도) */
    static final java.util.Set<String> AMBIENT = java.util.Set.of("kappa", "kamaitachi", "raiju", "float_ray", "basilisk", "weight_golem");

    // ------------------------------------------------------------ 공용 연출

    /** 물보라 왕관 (갓파 — rpg:rfx_splash 칸 0 · 1, 밑동 = at) + 바닐라 물방울 */
    public static void splash(ServerLevel level, Vec3 at, double size, double life) {
        RuneKit.rfx2(level, "splash", V.up(at, size * 0.84), Opt.of("size", size, "life", life, "grow", 0.3, "fade", 0.55, "alpha", 0.9), WATER, FOAM,
                new int[] {0, 1}, null);
        level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.3, at.z, (int) (10 + size * 10), size * 0.4, 0.2, size * 0.4, 0.2);
    }

    /** 분동 골렘 앞 내려찍기 충격파 (shock fx "weight"): 금빛 고리 · 빛나는 금 · 모래 먼지 */
    public static void weightShockFx(ServerLevel level, Vec3 at, double r) {
        RuneKit.novaRing(level, at, 0.5, r, WEIGHT, WEIGHT_CORE, Opt.of("life", 0.5));
        RuneKit.glowCrack(level, at, r * 0.85, WEIGHT, WEIGHT_CORE, Opt.of("life", 1.2, "fade", 0.5));
        level.sendParticles(new DustParticleOptions(SAND_RGB, 2.0F), at.x, at.y + 0.3, at.z, 22, r * 0.45, 0.15, r * 0.45, 0.02);
        level.sendParticles(ParticleTypes.WAX_ON, at.x, at.y + 0.4, at.z, 10, r * 0.4, 0.3, r * 0.4, 0.4);
        Monsters.play(level, "block.amethyst_block.chime", at, 0.6, 1);
    }

    static Vec3 head(RpgMonster m, Monsters.Kind k) {
        return V.add(V.up(m.position(), k.height() * 0.62), Kit.facingOf(m), k.half() + 0.35);
    }

    // ------------------------------------------------------------ 가마이타치: 칼바람

    static void startGust(Monsters.Fight f, long now) {
        Gust g = f.k.traits().gust();
        RpgMonster m = f.m;
        Monsters.Kind k = f.k;
        ServerLevel level = (ServerLevel) m.level();
        VoidMonsters.Run r = new VoidMonsters.Run("gust", f.player, now);
        r.phase = "prep";
        r.phaseUntil = now + g.prep();
        Vec3 d = V.flat(V.sub(f.player.position(), m.position()));
        r.dir = V.len(d) < 1e-3 ? V.flat(Kit.facingOf(m)) : V.unit(d);
        double len = g.speed() * g.dash();
        r.from = m.position();
        r.spot = V.add(m.position(), r.dir, len);
        f.voidRun = r;
        f.windup = null;
        f.nextTrait = now + g.every();
        f.nextAttack = Math.max(f.nextAttack, now + g.prep() + g.dash() + 8);
        f.nextLunge = Math.max(f.nextLunge, now + g.prep() + g.dash() + 16);
        m.holdUntil = now + g.prep() + g.dash() + 6;
        m.getNavigation().stop();
        VoidMonsters.face(m, V.add(m.position(), r.dir, 3));
        m.playAnimation(Monsters.anim(k, "gust_prep"), "gust", "0");
        // 지나갈 길: 바람 자국 (작은 고리가 길을 따라)
        for (double s = k.half() + 0.6; s <= len + 0.3; s += 1.25) {
            SkillFx.shock(level, V.add(m.position(), r.dir, s), WIND, g.width() * 0.3, g.prep() / 20.0);
        }
        SkillFx.ring(level, V.up(m.position(), 0.25), V.UP, WIND, 0.6 + k.half(), 0.4, 0.5);
        level.sendParticles(ParticleTypes.CHERRY_LEAVES, m.getX(), m.getY() + 0.6, m.getZ(), 10, 0.8, 0.3, 0.8, 0.05);
        Monsters.play(level, "entity.breeze.charge", m.position(), 1.4, 0.9);
        Monsters.play(level, k.windupSound(), m.position(), 1.3, 0.7);
    }

    static void gustStep(Monsters.Fight f, VoidMonsters.Run r, long now) {
        if (!r.phase.equals("prep") || now < r.phaseUntil) return;
        Gust g = f.k.traits().gust();
        RpgMonster m = f.m;
        ServerLevel level = (ServerLevel) m.level();
        r.phase = "dash";
        r.flyStart = now;
        r.flyTicks = g.dash();
        r.last = m.position();
        r.hit.clear();
        m.playAnimation(Monsters.anim(f.k, "gust"), "gust", "0");
        Monsters.play(level, "entity.breeze.wind_burst", m.position(), 1.2, 1);
        Monsters.play(level, "entity.player.attack.sweep", m.position(), 0.8, 1);
        SkillFx.burst(level, V.up(m.position(), 0.5), WIND, 1.2, 0.25);
    }

    /** 바람이 된 돌진 (틱마다): 앞으로 speed 칸/틱 · 지나간 길의 사람을 한 번씩 벰 · 바람 자국 · 막히면 끝 */
    static void gustTick(Monsters.Fight f, VoidMonsters.Run r, long now) {
        Gust g = f.k.traits().gust();
        RpgMonster m = f.m;
        Monsters.Kind k = f.k;
        ServerLevel level = (ServerLevel) m.level();
        Vec3 v = m.getDeltaMovement();
        m.setDeltaMovement(r.dir.x * g.speed(), v.y, r.dir.z * g.speed());
        m.needsSync = true;
        Vec3 a = r.last;
        Vec3 b = m.position();
        // 바람 자국: 흰 초록 초승달 · 줄기 · 벚꽃잎
        Vec3 mid = V.up(V.add(a, V.sub(b, a), 0.5), k.height() * 0.5);
        SkillFx.arc(level, mid, r.dir, Opt.of("shape", "thin", "flip", (now & 1) == 0, "size", 1.3 + g.width() * 0.4, "life", 0.22, "speed", 0.6, "spin",
                (now & 1) == 0 ? 25.0 : -25.0, "color", WIND));
        if (V.len(V.sub(b, a)) > 0.05) SkillFx.beam(level, V.up(a, 0.45), V.up(b, 0.45), WIND_CORE, Opt.of("half", 0.3, "thick", 0.07, "life", 0.25, "alpha", 0.8));
        level.sendParticles(ParticleTypes.CHERRY_LEAVES, b.x, b.y + 0.5, b.z, 3, 0.5, 0.3, 0.5, 0.08);
        for (ServerPlayer p : new ArrayList<>(level.players())) {
            if (r.hit.contains(p.getUUID()) || Monsters.targetState(p, m) != Monsters.State.OK || Monsters.hidden(p)) continue;
            double rel = Math.abs(p.getY() - b.y);
            if (rel > Math.max(2, k.height() + 0.5)) continue;
            if (segDist(p.position(), a, b) > g.width() * 0.5 + 0.3 + k.half() * 0.5) continue;
            r.hit.add(p.getUUID());
            f.hits++;
            lastGustHits++;
            if (Monsters.monsterHit(m, k, p, k.attack() * g.mult() * Monsters.weakMult(m)) && g.bleed() > 0) {
                p.addEffect(new MobEffectInstance(MobEffects.WITHER, (int) Math.round(g.bleed() * 20), 0, false, true));
            }
            Vec3 c = V.up(p.position(), 1.0);
            SkillFx.arc(level, c, r.dir, Opt.of("shape", "heavy", "flip", false, "size", 1.4, "life", 0.2, "speed", 0.8, "spin", 40.0, "color", WIND));
            SkillFx.arc(level, c, r.dir, Opt.of("shape", "heavy", "flip", true, "size", 1.4, "life", 0.2, "speed", 0.8, "spin", -40.0, "color", WIND_CORE));
            Monsters.impactFx(level, m, k, p);
            Monsters.play(level, k.hitSound(), p.position(), 1.2, 1);
        }
        double moved = Math.hypot(b.x - a.x, b.z - a.z);
        r.last = b;
        boolean stuck = now - r.flyStart >= 3 && moved < 0.12 && ++r.travelled >= 2;
        if (now - r.flyStart >= r.flyTicks || stuck) endGust(f, r, now);
    }

    static void endGust(Monsters.Fight f, VoidMonsters.Run r, long now) {
        RpgMonster m = f.m;
        ServerLevel level = (ServerLevel) m.level();
        f.voidRun = null;
        m.stopAnimation("gust");
        Vec3 v = m.getDeltaMovement();
        m.setDeltaMovement(v.x * 0.15, v.y, v.z * 0.15);
        m.needsSync = true;
        m.holdUntil = now + 6;
        f.lastKind = "gust";
        f.lastResolved = now;
        if (r.hit.isEmpty()) f.misses++;
        SkillFx.ring(level, V.up(m.position(), 0.3), V.UP, WIND, 0.9, 0.3, 0.6);
        level.sendParticles(ParticleTypes.CHERRY_LEAVES, m.getX(), m.getY() + 0.6, m.getZ(), 12, 1.0, 0.4, 1.0, 0.06);
        f.nextAttack = Math.max(f.nextAttack, now + 10);
    }

    /** 점 p 와 선분 a-b 의 가로 거리 */
    static double segDist(Vec3 p, Vec3 a, Vec3 b) {
        double ax = b.x - a.x;
        double az = b.z - a.z;
        double l2 = ax * ax + az * az;
        double t = l2 < 1e-9 ? 0 : Math.max(0, Math.min(1, ((p.x - a.x) * ax + (p.z - a.z) * az) / l2));
        return Math.hypot(p.x - (a.x + ax * t), p.z - (a.z + az * t));
    }

    // ------------------------------------------------------------ 라이주: 벼락 타기

    static void startStrike(Monsters.Fight f, long now) {
        Strike s = f.k.traits().strike();
        RpgMonster m = f.m;
        Monsters.Kind k = f.k;
        ServerLevel level = (ServerLevel) m.level();
        VoidMonsters.Run r = new VoidMonsters.Run("strike", f.player, now);
        r.phase = "prep";
        r.phaseUntil = now + s.prep();
        Vec3 tp = f.player.position();
        r.spot = new Vec3(tp.x, VoidMonsters.ground(level, tp, tp.y), tp.z);
        f.voidRun = r;
        f.windup = null;
        f.nextTrait = now + s.every();
        f.nextAttack = Math.max(f.nextAttack, now + s.prep() + s.air() + 12);
        f.nextLunge = Math.max(f.nextLunge, now + s.prep() + s.air() + 20);
        m.holdUntil = now + s.prep() + s.air() + 10;
        m.getNavigation().stop();
        VoidMonsters.face(m, r.spot);
        m.playAnimation(Monsters.anim(k, "strike_prep"), "strike", "0");
        VoidMonsters.warn(level, r.spot, s.radius(), (s.prep() + s.air()) / 20.0, VOLT);
        Vec3 c = V.up(m.position(), k.height() * 0.6);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 24, k.half() + 0.2, k.height() * 0.35, k.half() + 0.2, 0.2);
        SkillFx.shock(level, m.position(), VOLT, (k.half() + 1.0) / 2.1, s.prep() / 20.0);
        Monsters.play(level, "entity.warden.sonic_charge", c, 1.6, 0.6);
        Monsters.play(level, k.windupSound(), c, 0.9, 1);
    }

    static void strikeStep(Monsters.Fight f, VoidMonsters.Run r, long now) {
        Strike s = f.k.traits().strike();
        RpgMonster m = f.m;
        Monsters.Kind k = f.k;
        ServerLevel level = (ServerLevel) m.level();
        if (r.phase.equals("prep")) {
            Vec3 c = V.up(m.position(), k.height() * 0.6);
            if ((now - r.start) % 4 == 0) {
                SkillFx.bolt(level, V.add(c, new Vec3((Kit.rand() - 0.5) * 1.6, 0.6, (Kit.rand() - 0.5) * 1.6), 1), V.add(c, new Vec3((Kit.rand() - 0.5) * 1.2, -0.4,
                        (Kit.rand() - 0.5) * 1.2), 1), VOLT_CORE, Opt.of("jag", 0.25, "thick", 0.05, "life", 0.12));
            }
            if (now < r.phaseUntil) return;
            // 벼락이 되어 솟음: 몸을 감추고 (맞지 않음) 하늘로 번개 줄기
            r.phase = "air";
            r.phaseUntil = now + s.air();
            m.playAnimation(Monsters.anim(k, "strike"), "strike", "0");
            Vec3 top = V.up(m.position(), 16);
            RuneKit.rfx2(level, "bolt", V.up(m.position(), 6), Opt.of("size", 6.0, "life", 0.24, "cell", Math.floor(Kit.rand() * 4)), VOLT, VOLT_CORE,
                    new int[] {0, RuneKit.BOLT_CORE}, null);
            SkillFx.bolt(level, V.up(m.position(), 0.3), top, VOLT_CORE, Opt.of("jag", 0.6, "thick", 0.12, "life", 0.25));
            SkillFx.burst(level, c, VOLT, 1.2 + k.half(), 0.3);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 30, 0.6, 0.8, 0.6, 0.4);
            m.setInvisible(true);
            VoidMonsters.phase(m, true);
            Monsters.setLabel(m, null);
            Monsters.play(level, "entity.lightning_bolt.thunder", c, 1.6, 0.5);
            return;
        }
        if (r.phase.equals("air") && now >= r.phaseUntil) land(f, r, now);
    }

    /** 공중 (틱마다): 떨어질 자리 위에서 번쩍 · 불꽃 (사람이 보고 피할 수 있게) */
    static void airTick(Monsters.Fight f, VoidMonsters.Run r, long now) {
        ServerLevel level = (ServerLevel) f.m.level();
        if ((now & 1) == 0) level.sendParticles(ParticleTypes.ELECTRIC_SPARK, r.spot.x, r.spot.y + 0.4, r.spot.z, 6, 0.8, 0.2, 0.8, 0.15);
        if ((now - r.start) % 5 == 0) {
            Vec3 sky = V.up(r.spot, 9 + Kit.rand() * 3);
            SkillFx.bolt(level, sky, V.up(sky, -2.5 - Kit.rand() * 2), VOLT_CORE, Opt.of("jag", 0.5, "thick", 0.07, "life", 0.15));
        }
    }

    /** 내리꽂힘: 떨어질 자리로 옮겨 드러남 · 큰 벼락 · 둘레 radius 칸 × mult · 감전 마비 */
    static void land(Monsters.Fight f, VoidMonsters.Run r, long now) {
        Strike s = f.k.traits().strike();
        RpgMonster m = f.m;
        Monsters.Kind k = f.k;
        ServerLevel level = (ServerLevel) m.level();
        f.voidRun = null;
        Vec3 at = r.spot;
        Vec3 back = V.flat(V.sub(m.position(), at));
        Vec3 stand = new Vec3(at.x + back.x * (k.half() + 0.6), VoidMonsters.ground((ServerLevel) m.level(), V.add(at, back, k.half() + 0.6), at.y),
                at.z + back.z * (k.half() + 0.6));
        Vec3 face = r.target != null && !r.target.isRemoved() ? r.target.position() : at;
        RuneKit.moveTo(m, stand, new Vec3(face.x, stand.y + k.height() * 0.6, face.z));
        m.setInvisible(false);
        VoidMonsters.phase(m, false);
        m.stopAnimation("strike");
        m.playAnimation(Monsters.anim(k, "strike_land"), "strike", null);
        m.holdUntil = now + 8;
        // 하늘에서 내리꽂는 벼락 (그림 둘 + 지그재그 줄기 셋) · 금 · 고리 · 불꽃
        RuneKit.rfx2(level, "bolt", V.up(at, 7), Opt.of("size", 7.0, "life", 0.3, "cell", Math.floor(Kit.rand() * 4)), VOLT, VOLT_CORE,
                new int[] {0, RuneKit.BOLT_CORE}, null);
        RuneKit.rfx2(level, "bolt", V.up(at, 5), Opt.of("size", 5.0, "life", 0.26, "cell", Math.floor(Kit.rand() * 4)), VOLT_BLUE, VOLT_CORE,
                new int[] {0, RuneKit.BOLT_CORE}, null);
        for (int i = 0; i < 3; i++) {
            Vec3 sky = new Vec3(at.x + (Kit.rand() - 0.5) * 2, at.y + 14, at.z + (Kit.rand() - 0.5) * 2);
            SkillFx.bolt(level, sky, V.up(at, 0.1), i == 0 ? VOLT_CORE : VOLT, Opt.of("jag", 0.6, "thick", i == 0 ? 0.14 : 0.08, "life", 0.25));
        }
        RuneKit.glowCrack(level, at, s.radius() * 0.9, VOLT, VOLT_CORE, Opt.of("life", 1.2));
        RuneKit.novaRing(level, at, 0.5, s.radius(), VOLT, VOLT_CORE, Opt.of("life", 0.4));
        SkillFx.burst(level, V.up(at, 0.6), VOLT, 1.6 + s.radius() * 0.4, 0.3);
        SkillFx.sparks(level, V.up(at, 0.4), VOLT_CORE, 10, 5);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.5, at.z, 50, s.radius() * 0.45, 0.4, s.radius() * 0.45, 0.5);
        SkillFx.burst(level, V.up(at, 1.2), VOLT_CORE, 1.0 + s.radius() * 0.3, 0.15);
        Monsters.play(level, "item.trident.thunder", at, 1.2, 1);
        Monsters.play(level, k.hitSound(), at, 1.0, 1);
        f.lastKind = "strike";
        f.lastResolved = now;
        int n = 0;
        for (ServerPlayer p : new ArrayList<>(level.players())) {
            if (Monsters.targetState(p, m) != Monsters.State.OK) continue;
            if (Math.hypot(p.getX() - at.x, p.getZ() - at.z) > s.radius() + 0.3 || Math.abs(p.getY() - at.y) > 2) continue;
            n++;
            if (Monsters.monsterHit(m, k, p, k.attack() * s.mult() * Monsters.weakMult(m)) && s.stun() > 0) {
                Status.root(p, (int) Math.round(s.stun() * 20), "감전");
                lastStunned++;
            }
            Vec3 c = V.up(p.position(), 1);
            SkillFx.bolt(level, V.up(at, 0.6), c, VOLT_CORE, Opt.of("jag", 0.35, "thick", 0.07, "life", 0.2));
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 14, 0.3, 0.6, 0.3, 0.3);
            Monsters.impactFx(level, m, k, p);
        }
        if (n > 0) f.hits++;
        else f.misses++;
        f.nextAttack = Math.max(f.nextAttack, now + 12);
    }

    // ------------------------------------------------------------ 부유 가오리: 무게 없는 거품

    static void startBubble(Monsters.Fight f, long now) {
        Bubble b = f.k.traits().bubble();
        RpgMonster m = f.m;
        ServerLevel level = (ServerLevel) m.level();
        VoidMonsters.Run r = new VoidMonsters.Run("bubble", f.player, now);
        r.phase = "charge";
        r.phaseUntil = now + b.charge();
        f.voidRun = r;
        f.windup = null;
        f.nextTrait = now + b.every();
        f.nextAttack = Math.max(f.nextAttack, now + b.charge() + 8);
        m.holdUntil = now + b.charge() + 4;
        m.getNavigation().stop();
        VoidMonsters.face(m, f.player.position());
        m.playAnimation(Monsters.anim(f.k, "bubble"));
        Vec3 c = core(m, f.k);
        RuneKit.rfx2(level, "jorb", c, Opt.of("size", 0.55, "life", b.charge() / 20.0, "grow", 1.0, "frames", 6.0, "fps", 12.0, "loop", true, "alpha", 0.85), RAY,
                RAY_CORE, new int[] {0, 6}, null);
        SkillFx.shock(level, m.position(), RAY, (f.k.half() + 1.4) / 2.1, b.charge() / 20.0);
        level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 12, 0.8, 0.3, 0.8, 0.02);
        Monsters.play(level, "entity.breeze.idle_air", c, 0.7, 1.2);
    }

    /** 배 아래 빛 (거품이 나오는 곳) */
    static Vec3 core(RpgMonster m, Monsters.Kind k) {
        return V.up(m.position(), k.height() * 0.42);
    }

    static void bubbleStep(Monsters.Fight f, VoidMonsters.Run r, long now) {
        if (now < r.phaseUntil) return;
        Bubble b = f.k.traits().bubble();
        RpgMonster m = f.m;
        ServerLevel level = (ServerLevel) m.level();
        f.voidRun = null;
        Vec3 from = core(m, f.k);
        Vec3 to = V.up(r.target.position(), 1.0);
        Vec3 v = V.scale(V.unit(V.sub(to, from)), b.speed());
        BUBBLES.add(new BubbleShot(level, m, f.k, from, v, r.target, now));
        bubblesFired++;
        f.lastKind = "bubble";
        f.lastResolved = now;
        Monsters.play(level, "entity.breeze.shoot", from, 0.8, 1);
        SkillFx.burst(level, from, RAY, 1.0, 0.25);
    }

    static final class BubbleShot {
        final ServerLevel level;
        final RpgMonster owner;
        final Monsters.Kind k;
        Vec3 pos;
        Vec3 vel;
        final ServerPlayer target;
        final long born;

        BubbleShot(ServerLevel level, RpgMonster owner, Monsters.Kind k, Vec3 pos, Vec3 vel, ServerPlayer target, long born) {
            this.level = level;
            this.owner = owner;
            this.k = k;
            this.pos = pos;
            this.vel = vel;
            this.target = target;
            this.born = born;
        }
    }

    /** 거품 수 (시험) */
    public static int bubbleCount() {
        return BUBBLES.size();
    }

    /** 거품 (틱마다): 천천히 따라감 · 사람 · 벽에 닿거나 수명이 다하면 터짐 */
    static void bubbleTick(long now) {
        if (BUBBLES.isEmpty()) return;
        for (Iterator<BubbleShot> it = BUBBLES.iterator(); it.hasNext(); ) {
            BubbleShot s = it.next();
            Bubble b = s.k.traits().bubble();
            boolean alive = !s.target.isRemoved() && s.target.level() == s.level && !s.target.isDeadOrDying();
            if (alive && b.homing() > 0) {
                Vec3 want = V.scale(V.unit(V.sub(V.up(s.target.position(), 1.0), s.pos)), b.speed());
                s.vel = V.scale(V.unit(V.add(s.vel, V.sub(want, s.vel), b.homing())), b.speed());
            }
            Vec3 next = V.add(s.pos, s.vel, 1);
            boolean burst = now - s.born >= b.life();
            BlockPos bp = BlockPos.containing(next);
            if (!s.level.getBlockState(bp).getCollisionShape(s.level, bp).isEmpty()) burst = true;
            for (ServerPlayer p : s.level.players()) {
                if (Monsters.targetState(p, s.owner) != Monsters.State.OK) continue;
                if (V.len(V.sub(V.up(p.position(), 0.9), next)) <= 1.0) burst = true;
            }
            s.pos = next;
            if ((now & 1) == 0) {
                Vec3 vel = V.scale(s.vel, 20);
                RuneKit.rfx2(s.level, "jorb", s.pos, Opt.of("size", 0.7, "life", 0.14, "frames", 6.0, "fps", 12.0, "loop", true, "vel", vel, "alpha", 0.8), RAY,
                        RAY_CORE, new int[] {0, 6}, null);
            }
            if ((now % 3) == 0) s.level.sendParticles(ParticleTypes.END_ROD, s.pos.x, s.pos.y, s.pos.z, 1, 0.15, 0.15, 0.15, 0.01);
            if (burst) {
                it.remove();
                bubbleBurst(s, b);
            }
        }
    }

    /** 거품이 터짐: 둘레 radius 칸 피해 (주인이 살아 있을 때) · 무게를 잃고 떠오름 (천천히 내려옴) · 빛 고리 · 위로 솟는 알갱이 */
    static void bubbleBurst(BubbleShot s, Bubble b) {
        bubblesBurst++;
        ServerLevel level = s.level;
        Vec3 at = s.pos;
        RuneKit.novaRing(level, at, 0.4, b.radius(), RAY, RAY_CORE, Opt.of("dir", V.UP, "life", 0.45));
        RuneKit.rfx2(level, "jburst", at, Opt.of("size", b.radius() * 0.8, "life", 0.3, "frames", 8.0, "fps", 8 / 0.3, "spin", Kit.rand() * 360, "alpha", 0.9), RAY,
                RAY_CORE, new int[] {0, 8}, null);
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 26, b.radius() * 0.35, 0.3, b.radius() * 0.35, 0.12);
        Monsters.play(level, "entity.breeze.wind_burst", at, 1.3, 1);
        if (s.owner.isRemoved() || Kit.hasNoHealth(s.owner)) return;
        for (ServerPlayer p : new ArrayList<>(level.players())) {
            if (Monsters.targetState(p, s.owner) != Monsters.State.OK) continue;
            if (V.len(V.sub(V.up(p.position(), 0.9), at)) > b.radius() + 0.4) continue;
            Monsters.monsterHit(s.owner, s.k, p, b.attack() * Monsters.weakMult(s.owner));
            if (b.lift() > 0) {
                Kit.launch(p, 0, b.lift(), 0);
                if (b.floatSec() > 0) p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, (int) Math.round(b.floatSec() * 20), 0, false, true));
                DamageNumbers.showFace(p, "§b§l무게를 잃음!", 2.2, 0, -0.35);
                level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 0.3, p.getZ(), 10, 0.3, 0.1, 0.3, 0.06);
            }
        }
    }

    // ------------------------------------------------------------ 바실리스크: 석화 시선

    static void startGaze(Monsters.Fight f, long now) {
        Gaze g = f.k.traits().gaze();
        RpgMonster m = f.m;
        Monsters.Kind k = f.k;
        ServerLevel level = (ServerLevel) m.level();
        VoidMonsters.Run r = new VoidMonsters.Run("gaze", f.player, now);
        r.phase = "prep";
        r.phaseUntil = now + g.prep();
        Vec3 d = V.flat(V.sub(f.player.position(), m.position()));
        r.dir = V.len(d) < 1e-3 ? V.flat(Kit.facingOf(m)) : V.unit(d);
        f.voidRun = r;
        f.windup = null;
        f.nextTrait = now + g.every();
        f.nextAttack = Math.max(f.nextAttack, now + g.prep() + 14);
        f.nextLunge = Math.max(f.nextLunge, now + g.prep() + 20);
        m.holdUntil = now + g.prep() + 12;
        m.getNavigation().stop();
        VoidMonsters.face(m, V.add(m.position(), r.dir, 3));
        m.playAnimation(Monsters.anim(k, "gaze_prep"), "gaze", "0");
        // 부채꼴 경고: 노려볼 쪽으로 호박빛 고리가 퍼진 줄 다섯
        double half = Math.toRadians(g.arc() / 2);
        for (int i = -1; i <= 1; i++) {
            double a = half * i * 0.9;
            Vec3 u = rot(r.dir, a);
            for (double s = k.half() + 1.0; s <= g.range(); s += 2.2) {
                SkillFx.shock(level, V.add(m.position(), u, s), AMBER, 0.28 + s * 0.015, g.prep() / 20.0);
            }
        }
        for (ServerPlayer p : level.players()) {
            if (Monsters.targetState(p, m) != Monsters.State.OK) continue;
            if (p.distanceTo(m) > g.range() + 4) continue;
            BossKit.notify(p, "§6바실리스크가 노려봅니다 §8· §f눈을 돌리세요!", 30);
        }
        Monsters.play(level, k.windupSound(), m.position(), 0.6, 1.2);
        Monsters.play(level, "entity.elder_guardian.curse", m.position(), 1.4, 0.35);
    }

    /** 가로 방향을 a 라디안 돌림 */
    static Vec3 rot(Vec3 d, double a) {
        double c = Math.cos(a);
        double s = Math.sin(a);
        return new Vec3(d.x * c - d.z * s, 0, d.x * s + d.z * c);
    }

    static void gazeStep(Monsters.Fight f, VoidMonsters.Run r, long now) {
        Gaze g = f.k.traits().gaze();
        RpgMonster m = f.m;
        Monsters.Kind k = f.k;
        ServerLevel level = (ServerLevel) m.level();
        Vec3 eye = head(m, k);
        if ((now - r.start) % 4 == 0) {
            SkillFx.burst(level, eye, AMBER, 0.6 + (now - r.start) / (double) g.prep() * 0.8, 0.2);
            level.sendParticles(ParticleTypes.WAX_ON, eye.x, eye.y, eye.z, 3, 0.2, 0.15, 0.2, 0.2);
        }
        if (now < r.phaseUntil) return;
        f.voidRun = null;
        m.playAnimation(Monsters.anim(k, "gaze"), "gaze", null);
        f.lastKind = "gaze";
        f.lastResolved = now;
        RuneKit.skyFlare(level, eye, 1.6, AMBER, AMBER_CORE, Opt.of("life", 0.4));
        Monsters.play(level, "block.deepslate.place", eye, 0.6, 1);
        double half = g.arc() / 2;
        int stone = 0;
        int seen = 0;
        for (ServerPlayer p : new ArrayList<>(level.players())) {
            if (Monsters.targetState(p, m) != Monsters.State.OK || Monsters.hidden(p)) continue;
            double dx = p.getX() - m.getX();
            double dz = p.getZ() - m.getZ();
            double dist = Math.hypot(dx, dz);
            if (dist > g.range() + 0.5 || Math.abs(p.getY() - m.getY()) > 4) continue;
            double ang = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, (dx * r.dir.x + dz * r.dir.z) / Math.max(1e-6, dist)))));
            if (dist > k.half() + 0.8 && ang > half) continue;
            if (!Monsters.canSee(m, k, p)) continue;
            seen++;
            Vec3 pe = p.getEyePosition();
            Vec3 toEye = V.unit(V.sub(eye, pe));
            double look = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, V.dot(V.unit(p.getLookAngle()), toEye)))));
            Vec3 c = V.up(p.position(), 1.0);
            SkillFx.beam(level, eye, c, AMBER, Opt.of("half", 0.32, "thick", 0.09, "life", 0.35, "alpha", 0.9));
            if (look <= g.facing()) {
                petrify(level, m, k, p, g);
                stone++;
            } else if (g.mult() > 0) {
                Monsters.monsterHit(m, k, p, k.attack() * g.mult() * Monsters.weakMult(m));
                SkillFx.burst(level, c, AMBER, 0.8, 0.2);
            }
        }
        lastPetrified = stone;
        lastGazeHit = seen;
        if (seen > 0) f.hits++;
        else f.misses++;
        f.nextAttack = Math.max(f.nextAttack, now + 12);
    }

    /**
     * 돌로 굳음: 속박 · 침묵 · 나약함 stone 초 (눈앞 글자는 "석화!" 하나), 잿빛 금 · 돌 먼지 (굳은 동안 몇 번 — 다른 사람에게는 몸 둘레에, 굳은 사람
     * 자신에게는 발밑에만: 큰 먼지가 1인칭 화면을 덮지 않게 — 2026-12-04 사진첩)
     */
    static void petrify(ServerLevel level, RpgMonster m, Monsters.Kind k, ServerPlayer p, Gaze g) {
        int ticks = (int) Math.round(g.stone() * 20);
        Status.root(p, ticks, "석화");
        Status.silence(p, ticks, true);
        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 4, false, true));
        Vec3 at = p.position();
        RuneKit.glowCrack(level, at, 1.3, STONE, AMBER_CORE, Opt.of("life", g.stone(), "fade", 0.3));
        DustParticleOptions dust = new DustParticleOptions(STONE_RGB, 1.4F);
        Monsters.around(level, p, dust, 36, 0.02);
        Monsters.play(level, "block.deepslate.place", at, 0.7, 1);
        Monsters.play(level, "entity.elder_guardian.curse", at, 1.8, 0.3);
        for (int i = 4; i < ticks; i += 8) {
            Tasks.later(i, () -> {
                if (p.isRemoved() || !(p.level() instanceof ServerLevel lv) || !Status.isRooted(p)) return;
                Monsters.around(lv, p, dust, 12, 0.01);
            });
        }
        Tasks.later(ticks, () -> {
            if (p.isRemoved() || !(p.level() instanceof ServerLevel lv)) return;
            Monsters.around(lv, p, dust, 24, 0.1);
            Monsters.play(lv, "block.deepslate.break", p.position(), 0.9, 1);
        });
    }

    // ------------------------------------------------------------ 분동 골렘: 무게 더하기

    static void startWell(Monsters.Fight f, long now) {
        Well w = f.k.traits().well();
        RpgMonster m = f.m;
        Monsters.Kind k = f.k;
        ServerLevel level = (ServerLevel) m.level();
        VoidMonsters.Run r = new VoidMonsters.Run("well", f.player, now);
        r.phase = "pull";
        r.phaseUntil = now + w.prep();
        r.spot = m.position();
        r.hit.clear();
        f.voidRun = r;
        f.windup = null;
        f.nextTrait = now + w.every();
        f.nextAttack = Math.max(f.nextAttack, now + w.prep() + 16);
        f.nextLunge = Math.max(f.nextLunge, now + w.prep() + 24);
        m.holdUntil = now + w.prep() + 12;
        m.getNavigation().stop();
        VoidMonsters.face(m, f.player.position());
        m.playAnimation(Monsters.anim(k, "well_prep"), "well", "0");
        VoidMonsters.warn(level, r.spot, w.radius(), w.prep() / 20.0, WEIGHT);
        VoidMonsters.warn(level, r.spot, w.slam(), w.prep() / 20.0, LAPIS);
        SkillFx.rune(level, r.spot, Opt.of("size", w.radius() * 0.9, "life", w.prep() / 20.0 + 0.3, "rate", -60.0, "color", WEIGHT, "alpha", 0.8));
        Monsters.play(level, "block.beacon.activate", m.position(), 0.6, 1);
        Monsters.play(level, k.windupSound(), m.position(), 0.6, 1);
    }

    /** 끌어당기는 간격 (틱) */
    static final int TUG = 4;

    /** 끌어당김 (틱마다): 둘레 radius 칸 사람을 가운데로 (TUG 틱마다 속도 — 크라켄 소용돌이와 같은 밀치기 길) · 안으로 빨려 드는 금빛 알갱이 */
    static void pullTick(Monsters.Fight f, VoidMonsters.Run r, long now) {
        Well w = f.k.traits().well();
        RpgMonster m = f.m;
        ServerLevel level = (ServerLevel) m.level();
        Vec3 c = r.spot;
        for (int i = 0; i < 3; i++) {
            double a = Kit.rand() * Math.PI * 2;
            double rr = w.radius() * (0.6 + Kit.rand() * 0.4);
            Vec3 p = new Vec3(c.x + Math.cos(a) * rr, c.y + 0.3 + Kit.rand() * 1.2, c.z + Math.sin(a) * rr);
            Vec3 v = V.scale(V.sub(V.up(c, 0.8), p), 0.08);
            level.sendParticles(ParticleTypes.WAX_ON, p.x, p.y, p.z, 0, v.x, v.y, v.z, 1);
        }
        if ((now - r.start) % TUG != 0) return;
        for (ServerPlayer p : new ArrayList<>(level.players())) {
            if (Monsters.targetState(p, m) != Monsters.State.OK || mmorpg.fabric.RpgCombat.isSteadfast(p)) continue; // 강철 근육: 끌려가지 않음 (크라켄 소용돌이와 같음)
            double dx = c.x - p.getX();
            double dz = c.z - p.getZ();
            double d = Math.hypot(dx, dz);
            if (d > w.radius() || d < 1.2 || Math.abs(p.getY() - c.y) > 3) continue;
            // 가운데로 pull 칸/틱 (TUG 틱마다 — 달려 나가면 겨우 버팀) · 아래로 살짝 (무거워져 뛰어오르지 못함)
            Kit.knockback(p, dx / d * w.pull(), dz / d * w.pull(), -0.08);
            if (r.hit.add(p.getUUID())) {
                lastPulled++;
                DamageNumbers.showFace(p, "§6§l끌려감!", 2.2, 0, -0.35);
            }
        }
    }

    static void wellStep(Monsters.Fight f, VoidMonsters.Run r, long now) {
        if (!r.phase.equals("pull") || now < r.phaseUntil) return;
        Well w = f.k.traits().well();
        RpgMonster m = f.m;
        Monsters.Kind k = f.k;
        ServerLevel level = (ServerLevel) m.level();
        f.voidRun = null;
        m.playAnimation(Monsters.anim(k, "well"), "well", null);
        f.lastKind = "well";
        f.lastResolved = now;
        Vec3 at = m.position();
        RuneKit.novaRing(level, at, 0.6, w.slam(), WEIGHT, WEIGHT_CORE, Opt.of("life", 0.5));
        RuneKit.novaRing(level, at, 0.4, w.radius() * 0.8, LAPIS, WEIGHT_CORE, Opt.of("life", 0.6));
        RuneKit.glowCrack(level, at, w.slam() * 1.1, WEIGHT, WEIGHT_CORE, Opt.of("life", 1.6, "fade", 0.5));
        SkillFx.burst(level, V.up(at, 0.6), WEIGHT, 2.2, 0.3);
        level.sendParticles(new DustParticleOptions(SAND_RGB, 2.4F), at.x, at.y + 0.3, at.z, 40, w.slam() * 0.4, 0.2, w.slam() * 0.4, 0.04);
        level.sendParticles(ParticleTypes.WAX_ON, at.x, at.y + 0.5, at.z, 20, w.slam() * 0.4, 0.4, w.slam() * 0.4, 0.6);
        Monsters.play(level, "item.mace.smash_ground_heavy", at, 0.7, 1.2);
        Monsters.play(level, k.hitSound(), at, 0.8, 1);
        int n = 0;
        for (ServerPlayer p : new ArrayList<>(level.players())) {
            if (Monsters.targetState(p, m) != Monsters.State.OK) continue;
            if (Math.hypot(p.getX() - at.x, p.getZ() - at.z) > w.slam() + 0.3 || Math.abs(p.getY() - at.y) > 2) continue;
            n++;
            if (Monsters.monsterHit(m, k, p, k.attack() * w.mult() * Monsters.weakMult(m)) && w.heavySec() > 0) {
                p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, (int) Math.round(w.heavySec() * 20), w.heavyAmp(), false, true));
                DamageNumbers.showFace(p, "§6§l무거워짐!", 2.2, 0, -0.35);
            }
            Monsters.impactFx(level, m, k, p);
        }
        lastSlamHits = n;
        if (n > 0) f.hits++;
        else f.misses++;
        f.nextAttack = Math.max(f.nextAttack, now + 14);
    }

    // ------------------------------------------------------------ 등록

    static void tickGlobal(long now) {
        try {
            bubbleTick(now);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] nation bubbles", e);
            BUBBLES.clear();
        }
    }

    /** 시험용: 거품 · 기록을 지움 */
    public static void clearState() {
        BUBBLES.clear();
        bubblesFired = 0;
        bubblesBurst = 0;
        lastPetrified = 0;
        lastGazeHit = 0;
        lastStunned = 0;
        lastPulled = 0;
        lastGustHits = 0;
        lastSlamHits = 0;
    }
}
