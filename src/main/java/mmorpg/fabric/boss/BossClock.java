package mmorpg.fabric.boss;

import static mmorpg.fabric.boss.BossKit.BOSS;
import static mmorpg.fabric.boss.BossKit.fighters;
import static mmorpg.fabric.boss.BossKit.play;
import static mmorpg.fabric.boss.BossKit.rgb;

import java.util.List;
import mmorpg.core.Obj;
import mmorpg.fabric.Notify;
import mmorpg.fabric.mob.BedrockMob;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.Status;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-22 보스 제한 시간 (사용자 "시간도 일반 보스는 5분으로 하고 월드보스는 10분안에 잡기로 할래" · 카드 답: 월드보스 = 수르트 · 공허의 기사 · 헬 · 이나에 · 포르티아,
 * 시간 초과 = 필드 안 모두 즉사). 설정 BOSS.timeLimit — 보스 정의에 world 가 있으면 world 틱 (10분), 아니면 boss 틱 (5분). 갈래 (성벽 위의 수르트 …) 는 바탕을 따름.
 * 공허의 기사 · 헬 (enrage.limit) 은 모듈이 제 시계와 제 연출 (공허 붕괴 · 헬헤임의 문) 을 씀 — 엔진 시계는 쉼.
 * <ul>
 * <li>싸움이 시작된 때 (소환 → fight) 부터 셈. 연출을 보는 사람이 있거나 살아 있는 마리가 모두 무적이면 (등장 · 연출 · 이나에 · 포르티아의 마지막 시험) 시계가 멈춤</li>
 * <li>보스 막대 아래 모래시계 줄 (BedrockMob.setBarTime — 첫 번째 살아 있는 마리 · 마지막 1분 빨강) · 1분 · 30초 종소리 · 마지막 10초 숫자 (카운트 — 늘 보임)</li>
 * <li>0초: 「시간 초과」 (큰 글자 — 패턴 안내가 아님) · 보스가 더는 피해를 받지 않음 · 어둠 · 필드에 붉은 문양 · 사람마다 조여 오는 고리 → windup 틱 뒤 필드 안 모두 즉사
 * (Status.kill — 보호막 · 불사의 맹약 무시) · every 틱마다 되풀이 (남은 사람이 없으면 빈 필드로 끝남)</li>
 * </ul>
 */
public final class BossClock {
    private BossClock() {}

    /** 시간 초과의 빛 (검붉음 · 불씨) */
    static final double[] DOOM = {0.55, 0.03, 0.08};
    static final double[] EMBER = {1.0, 0.32, 0.26};

    private static Obj cfg() {
        return BOSS.objOrNull("timeLimit");
    }

    /** 모듈이 제 시계를 쓰는지 (공허의 기사 · 헬 — enrage.limit) */
    static boolean moduleClock(Obj def) {
        Obj e = def == null ? null : def.objOrNull("enrage");
        return e != null && e.numOrNull("limit") != null;
    }

    /** 이 보스의 제한 시간 (틱 — 엔진 시계 · 모듈 시계 모두, 없으면 0): 도전 창 · 시험 */
    public static long limitOf(Obj def) {
        if (def == null) return 0;
        if (moduleClock(def)) return (long) def.obj("enrage").num("limit");
        Obj t = cfg();
        return t == null ? 0 : (long) t.numOr(def.truthy("world") ? "world" : "boss", 0);
    }

    /** 도전 창의 한 줄 (제한 시간이 없으면 "") */
    static String menuLine(Obj def) {
        long lim = limitOf(def);
        if (lim <= 0) return "";
        long min = Math.round(lim / 1200.0);
        return "\n§c제한 시간 " + min + "분" + (def.truthy("world") ? " §8(월드 보스)" : "") + "§7: §f넘기면 필드 안 모두 즉사";
    }

    /** 싸움 시작 (Bosses.spawnBoss — state fight) */
    static void start(Bosses.Enc enc, long now) {
        long lim = moduleClock(enc.def) ? 0 : limitOf(enc.def);
        enc.limitAt = lim > 0 ? now + lim : 0;
        enc.doomAt = 0;
        enc.timeoutAt = 0;
    }

    /** 시간이 다 되었는지 (보스가 더는 피해를 받지 않음) */
    public static boolean over(Bosses.Enc enc, long now) {
        return enc != null && enc.limitAt > 0 && now >= enc.limitAt;
    }

    /** 남은 틱 (엔진 시계가 없으면 −1) */
    public static long left(Bosses.Enc enc, long now) {
        return enc == null || enc.limitAt <= 0 ? -1 : Math.max(0, enc.limitAt - now);
    }

    /** 시험: 남은 시간을 left 틱으로 */
    public static void setLeft(Bosses.Enc enc, long now, long left) {
        if (enc != null && enc.limitAt > 0) enc.limitAt = now + left;
    }

    private static boolean ok(BedrockMob b) {
        return b != null && !b.isRemoved() && b.isAlive();
    }

    /** 시간 줄을 붙일 마리: 막대가 있는 첫 번째 살아 있는 마리 */
    static Bosses.Unit barUnit(Bosses.Enc enc) {
        for (Bosses.Unit u : enc.units) if (u.alive && ok(u.boss) && u.boss.bossBar() != null) return u;
        return null;
    }

    /** 시계가 멈추는 때: 연출을 보는 사람 · 살아 있는 마리가 모두 무적 */
    private static boolean paused(Bosses.Enc enc, List<ServerPlayer> list) {
        for (ServerPlayer p : list) if (mmorpg.fabric.vanilla.Cutscene.watching(p)) return true;
        boolean any = false;
        for (Bosses.Unit u : enc.units) {
            if (!u.alive) continue;
            any = true;
            if (!u.immune) return false;
        }
        return any;
    }

    /** 싸움 틱 (Bosses.fightTick — 모듈 틱 뒤) */
    static void tick(Bosses.Enc enc, long now, List<ServerPlayer> list) {
        if (enc.limitAt <= 0) return;
        boolean paused = now < enc.limitAt && paused(enc, list);
        if (paused) enc.limitAt++;
        long left = Math.max(0, enc.limitAt - now);
        Bosses.Unit show = barUnit(enc);
        for (Bosses.Unit u : enc.units) if (u != show && ok(u.boss) && u.boss.barTime() >= 0) u.boss.setBarTime(-1, false);
        if (show != null) {
            show.boss.setBarTime(left, left <= 1200);
            if (now % 10 == 0) for (ServerPlayer p : list) show.boss.holdBarFor(p, 25);
        }
        Vec3 c = enc.center;
        if (!paused && (left == 1200 || left == 600)) play(enc.dim, "block.bell.resonate", c, left == 600 ? 0.7 : 0.55, 1.0);
        if (!paused && left > 0 && left <= 200 && left % 20 == 0) {
            for (ServerPlayer p : BossKit.audience(enc)) if (!p.isRemoved()) Notify.title(p, "§4§l" + (left / 20), "", 0, 18, 4);
            play(enc.dim, "entity.warden.heartbeat", c, 1.0, 1.2);
        }
        if (left > 0) return;
        Obj T = cfg();
        int wu = T == null ? 60 : (int) T.numOr("windup", 60);
        if (enc.doomAt == 0 && now >= enc.timeoutAt && !list.isEmpty()) {
            enc.doomAt = now + wu;
            enc.timeoutAt = now + wu + (T == null ? 100 : (long) T.numOr("every", 100));
            doomStart(enc, wu);
        }
        if (enc.doomAt > 0) {
            if (now < enc.doomAt) {
                if ((enc.doomAt - now) % 10 == 0) doomMark(enc, enc.doomAt - now, wu);
            } else {
                enc.doomAt = 0;
                doomHit(enc);
            }
        }
    }

    /** 0초: 시간 초과 — 큰 글자 · 어둠 · 필드 문양 · 하늘의 구멍 */
    private static void doomStart(Bosses.Enc enc, int wu) {
        Vec3 c = enc.center;
        Bosses.Unit u = barUnit(enc);
        double[] col = rgb(u != null ? u.def : enc.def, "color");
        BossKit.title(enc, "§4§l시간 초과", "§f제한 시간 안에 쓰러뜨리지 못했습니다");
        for (ServerPlayer p : fighters(enc)) p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, wu + 60, 0, false, false));
        double r = enc.def.objOrNull("arena") != null ? enc.def.obj("arena").numOr("radius", 16) : 16;
        RuneKit.domainSigil(enc.dim, c, r, "arcane", DOOM, col, Opt.of("life", wu / 20.0 + 1.2, "spinRate", 90.0, "fade", 0.3));
        RuneKit.rfx(enc.dim, "hole", new Vec3(c.x, c.y + 8, c.z), Opt.of("size", 3.0, "life", wu / 20.0 + 0.8, "cell", 0.0, "spinRate", 160.0, "grow", 4.0, "alpha",
                0.95, "color", DOOM));
        RuneKit.rfx(enc.dim, "hole", new Vec3(c.x, c.y + 8, c.z), Opt.of("size", 3.0, "life", wu / 20.0 + 0.8, "cell", (double) RuneKit.HOLE_CORE, "grow", 4.0));
        SkillFx.fx(enc.dim, "rpg:shock_ring", new Vec3(c.x, c.y + 0.1, c.z), Opt.of("dir", Vec3.ZERO, "size", r, "life", 1.2, "color", EMBER, "alpha", 0.9));
        play(enc.dim, "entity.warden.sonic_charge", c, 0.6, 1.5);
        play(enc.dim, "block.bell.resonate", c, 0.5, 1.5);
        if (u != null) BossKit.sound(u, BossKit.snd(u, "roar"), null, 0.7, 1.2);
    }

    /** 즉사까지: 사람마다 발밑에 조여 오는 붉은 고리 · 연기 (10틱마다) */
    private static void doomMark(Bosses.Enc enc, long until, int wu) {
        double k = Math.max(0.15, until / (double) Math.max(1, wu));
        for (ServerPlayer p : fighters(enc)) {
            Vec3 at = p.position();
            RuneKit.novaRing(enc.dim, at, 0.6 + 2.4 * k, 0.4, DOOM, EMBER, Opt.of("life", 0.5));
            enc.dim.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.2, at.z, 6, 0.5, 0.1, 0.5, 0.02);
        }
        play(enc.dim, "entity.warden.heartbeat", enc.center, 0.8, 1.4);
    }

    /** 즉사: 필드 안 모두 (보호막 · 불사의 맹약 무시) */
    private static void doomHit(Bosses.Enc enc) {
        Bosses.Unit u = barUnit(enc);
        BedrockMob killer = u != null ? u.boss : enc.boss;
        for (ServerPlayer p : fighters(enc)) {
            Vec3 at = p.position();
            RuneKit.novaRing(enc.dim, at, 0.8, 4.0, DOOM, EMBER, Opt.of("life", 0.7));
            SkillFx.fx(enc.dim, "rpg:shock_ring", new Vec3(at.x, at.y + 0.1, at.z), Opt.of("dir", Vec3.ZERO, "size", 2.6, "life", 0.6, "color", EMBER, "alpha", 0.95));
            enc.dim.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 1, at.z, 40, 0.4, 0.9, 0.4, 0.08);
            Status.kill(p, killer);
        }
        play(enc.dim, "ambient.weather.thunder", enc.center, 0.6, 1.5);
    }

    /** 싸움이 끝남 (Bosses.endEncounter): 시간 줄을 치움 */
    static void end(Bosses.Enc enc) {
        if (enc.limitAt <= 0) return;
        enc.limitAt = 0;
        enc.doomAt = 0;
        for (Bosses.Unit u : enc.units) if (ok(u.boss)) u.boss.setBarTime(-1, false);
    }
}
