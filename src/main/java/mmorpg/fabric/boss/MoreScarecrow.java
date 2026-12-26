package mmorpg.fabric.boss;

import static mmorpg.fabric.boss.BossKit.disc;
import static mmorpg.fabric.boss.BossKit.fighters;
import static mmorpg.fabric.boss.BossKit.hdist;
import static mmorpg.fabric.boss.BossKit.play;
import static mmorpg.fabric.boss.BossKit.random;
import static mmorpg.fabric.boss.BossKit.snd;
import static mmorpg.fabric.boss.BossKit.sound;
import static mmorpg.fabric.boss.BossMore.TAU;
import static mmorpg.fabric.boss.BossMore.UP;
import static mmorpg.fabric.boss.BossMore.add;
import static mmorpg.fabric.boss.BossMore.angOf;
import static mmorpg.fabric.boss.BossMore.arenaR;
import static mmorpg.fabric.boss.BossMore.dirOf;
import static mmorpg.fabric.boss.BossMore.dirTo;
import static mmorpg.fabric.boss.BossMore.up;
import static mmorpg.fabric.boss.BossMore.wrapPi;
import static mmorpg.fabric.boss.Bosses.step;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import mmorpg.core.Obj;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.vfx.Vfx;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-26 허수아비 킹 덧붙임 (사용자 "다른 보스도 광역으로 때리는 기믹 모션 같은것들 넣어줘" — {@link BossMore}, 수치는 BOSSES.scarecrow_king.more).
 * <ul>
 * <li>수확의 회전 베기 (whirl — 2026-12-26 사용자 "레이저 쏘던디 그거 말고 낫 들고 … 한바퀴 돌게"): 그 자리에서 낫을 오른쪽 뒤로 젖히고 웅크렸다가 (새 동작 spin · 2페이즈 spin2)
 * 낫을 뻗은 채 몸을 한 바퀴 — 붉은 바깥 고리 (날) 는 큰 피해 · 안쪽 (자루) 은 덜. 2페이즈는 곧바로 더 넓게 한 바퀴 더</li>
 * <li>까마귀 배달 (post — 규칙 있는 기믹): 왕이 하늘로 팔을 뻗어 까마귀를 부름 (새 동작 call) → 모두의 머리 위에 까마귀 (토템 수까지) → 시간 안에 허수아비 토템 곁에 가면
 * 까마귀가 토템으로 옮겨 앉음 (토템 하나에 하나) · 앉은 토템은 잠시 뒤 불탐 (곁에서 비켜야 함). 못 넘기면 머리 위에서 터져 곁의 사람도 다침</li>
 * </ul>
 */
public final class MoreScarecrow implements BossMore.Add {
    static final double[] FIRE = {1.0, 0.48, 0.1};
    static final double[] EMBER = {1.0, 0.8, 0.32};
    static final double[] CROW = {0.6, 0.32, 0.98};
    static final double[] PALE = {0.95, 0.88, 1.0};
    static final double[] GOLD = {1.0, 0.82, 0.3};
    static final double[] RED = {1.0, 0.2, 0.1};
    static final double[] HARVEST = {1.0, 0.6, 0.22};
    static final double[] BLOOD = {0.92, 0.12, 0.07};

    // ------------------------------------------------------------ 시험

    /** 진행 중인 기믹 (whirl · post · 없으면 null) */
    public static String running(Bosses.Enc enc) {
        Object d = enc.more == null ? null : enc.more.data;
        return d instanceof Spin ? "whirl" : d instanceof Post ? "post" : null;
    }

    /** 까마귀를 받은 토템 수 */
    public static int delivered(Bosses.Enc enc) {
        if (enc.more == null || !(enc.more.data instanceof Post P)) return 0;
        int n = 0;
        for (boolean b : P.claimed) if (b) n++;
        return n;
    }

    /** 머리 위에 앉은 (아직 넘기지도 터지지도 않은) 까마귀 수 */
    public static int carried(Bosses.Enc enc) {
        if (enc.more == null || !(enc.more.data instanceof Post P)) return 0;
        int n = 0;
        for (Crow c : P.crows) if (c.landed && !c.done) n++;
        return n;
    }

    @Override
    public String key() {
        return BossScarecrow.KEY;
    }

    @Override
    public List<String> ids() {
        return List.of("whirl", "post");
    }

    @Override
    public boolean forced() {
        return BossScarecrow.forceNext != null;
    }

    @Override
    public boolean free(Bosses.Unit u, BossMore.State s) {
        BossScarecrow.M m = BossScarecrow.mem(u);
        return m != null && m.cage == null && m.decoys == null && m.soldiers.isEmpty() && !m.staggering && s.data == null;
    }

    @Override
    public int start(Bosses.Unit u, String id, BossMore.State s, long now, List<ServerPlayer> list) {
        return switch (id) {
            case "whirl" -> whirl(u, s, now);
            case "post" -> post(u, s, now, list);
            default -> 0;
        };
    }

    @Override
    public void tick(Bosses.Enc enc, BossMore.State s, long now) {
        if (s.data instanceof Spin w) whirlTick(enc, s, w, now);
        else if (s.data instanceof Post p) postTick(enc, s, p, now);
    }

    @Override
    public void end(Bosses.Enc enc, BossMore.State s) {
        if (s.data instanceof Spin w) whirlStop(enc, w);
        s.data = null;
    }

    // ------------------------------------------------------------ 수확의 회전 베기

    /** 회전 베기 하나 (바퀴들): 가운데 (왕의 발) · 안 반지름 (자루) · 바퀴마다 바깥 반지름 · 지금 바퀴 · 날의 각 */
    static final class Spin {
        final Vec3 c;
        final double inner;
        final double[] outer;
        final int spinT;
        /** 도는 쪽 (각이 줄어드는 쪽 = 왼쪽으로 · 위에서 보아 반시계 — 오른쪽에 뻗은 낫이 앞으로 나감, 낫 베기 평타와 같은 쪽) */
        final int dir = -1;
        final Set<UUID> hit = new HashSet<>();
        int pass = -1;
        long spinFrom = Long.MAX_VALUE;
        long spinTo = Long.MAX_VALUE;
        double ang;
        double yaw0;
        boolean noAi;

        Spin(Vec3 c, double inner, double[] outer, int spinT) {
            this.c = c;
            this.inner = inner;
            this.outer = outer;
            this.spinT = spinT;
        }

        double R() {
            return outer[Math.max(0, Math.min(outer.length - 1, pass))];
        }
    }

    /**
     * 2026-12-26 수확의 회전 베기 (사용자 "허수아비 버스는 레이저 쏘던디 그거 말고 낫 들고 … 한바퀴 돌게" — 필드를 도는 달빛 낫 대신 왕이 제 낫을 휘둘러 한 바퀴):
     * 그 자리에서 낫을 오른쪽 뒤로 젖히고 웅크림 (windup — 발밑에 둥근 예고: 붉은 바깥 고리 = 날 · 옅은 안쪽 = 자루) → 낫을 뻗은 채 몸을 한 바퀴 (spin 틱에 360°)
     * — 날이 지나간 바깥 고리 안 사람은 큰 피해 · 느려짐 · 바깥으로 밀림, 안쪽 (자루) 은 innerDamage 배만. 2페이즈는 곧바로 한 바퀴 더 (바깥 반지름 + grow)
     */
    int whirl(Bosses.Unit u, BossMore.State s, long now) {
        Bosses.Enc enc = u.enc;
        if (enc.boss == null || enc.boss.isRemoved()) return 0;
        Obj d = s.d("whirl");
        int wu = (int) d.num("windup");
        int spinT = (int) d.num("spin");
        int gap = (int) d.num("gap");
        double inner = d.num("inner");
        double outer = d.num("outer");
        double[] outs = s.phase2 ? new double[] {outer, outer + d.num("grow")} : new double[] {outer};
        Vec3 bp = enc.boss.position();
        Vec3 c = new Vec3(bp.x, enc.center.y, bp.z);
        Spin S = new Spin(c, inner, outs, spinT);
        S.yaw0 = enc.boss.getYRot();
        s.data = S;
        BossScarecrow.M m = BossScarecrow.mem(u);
        int total = wu + outs.length * spinT + (outs.length - 1) * gap + 14;
        if (m != null && m.reapAt != null) m.reapAt = Math.max(m.reapAt, now + total + 60);
        Bosses.Api api = enc.api;
        api.hold(enc, true);
        enc.boss.setNoAi(true);
        S.noAi = true;
        api.anim(enc, outs.length > 1 ? "spin2" : "spin");
        BossMore.explain(u, "whirl", "§6[보스] 수확의 회전 베기: §f허수아비 킹이 낫을 뒤로 젖히면 한 바퀴 휘돌립니다 — §c붉은 바깥 고리 (날)§f 가 가장 아프고 §e안쪽 (자루)§f 은 덜 아픕니다. 고리 밖으로 물러나세요"
                + (s.phase2 ? " §7(2페이즈: 곧바로 더 넓게 한 바퀴 더)" : ""));
        play(enc.dim, "entity.player.attack.sweep", c, 0.6, 0.6);
        play(enc.dim, "item.trident.riptide_1", c, 0.5, 0.7);
        spinMarks(enc.dim, S, 0, wu + spinT);
        // 영상: 찍는 사람을 고리 밖으로 (회전이 다 보이게) — 2026-12-26 보스에서 처음 자리 (filmHome — 영상 카메라가 그 뒤에 걸려 있음) 쪽 · 필드 안
        // (보스가 보는 쪽으로 보냈더니 CI 51958603770 첫 회전에서 3초 넘게 화면이 검었음 — 필드 밖으로 나가 카메라가 땅속)
        ServerPlayer fp = enc.starter;
        if (s.filmHome != null && fp != null && !fp.isRemoved()) {
            MoreKraken.glide(u, s, fp, filmSpot(u, s, c, outs[outs.length - 1] + 4, S.yaw0), 10);
        }
        List<Bosses.Step> steps = new ArrayList<>();
        // 젖히는 동안: 날 끝 불씨 · 낫 소리 (점점 빨리)
        for (int t = 6; t < wu; t += Math.max(3, 9 - t / 5)) {
            int tt = t;
            steps.add(step(t, (x, n) -> {
                if (x.enc.boss == null || x.enc.boss.isRemoved()) return;
                Vec3 b = x.enc.boss.position();
                x.dim.sendParticles(ParticleTypes.FLAME, b.x, b.y + 1.2, b.z, 6, 1.2, 0.6, 1.2, 0.01);
                if (tt > wu - 12) play(x.dim, "block.grindstone.use", b, 0.4, 1.6);
            }));
        }
        long at = wu;
        for (int i = 0; i < outs.length; i++) {
            int ii = i;
            steps.add(step(at, (x, n) -> spinStart(x, S, ii, n)));
            steps.add(step(at + spinT, (x, n) -> spinEnd(x, S)));
            if (i + 1 < outs.length) steps.add(step(at + spinT, (x, n) -> spinMarks(x.dim, S, ii + 1, gap + spinT)));
            at += spinT + gap;
        }
        long end = at - gap + 14;
        steps.add(step(end - 1, (x, n) -> {
            whirlStop(x.enc, S);
            x.api.hold(x, false);
            if (x.enc.more != null && x.enc.more.data == S) x.enc.more.data = null;
        }));
        api.cast(enc, "more_whirl", (int) end, steps);
        return (int) end;
    }

    /** 영상: 회전이 다 보이는 자리 — 보스에서 처음 자리 (filmHome) 쪽으로 far 칸 (처음 자리가 더 멀면 그 거리), 필드 안 (결계 반지름 − 3칸) */
    static Vec3 filmSpot(Bosses.Unit u, BossMore.State s, Vec3 c, double far, double yaw0) {
        Vec3 home = new Vec3(s.filmHome.x, c.y, s.filmHome.z);
        double hd = hdist(home, c);
        Vec3 d = hd > 1.0 ? dirTo(c, home) : dirOf(angOfYaw(yaw0));
        Vec3 to = add(c, d, Math.max(hd, far));
        Vec3 m = u.enc.center;
        double lim = arenaR(u) - 3;
        double r = hdist(to, m);
        if (r > lim && r > 1e-6) to = add(m, dirTo(m, to), lim);
        return new Vec3(to.x, s.filmHome.y, to.z);
    }

    /** spin 동작에서 뻗은 낫 날이 몸 방향보다 오른쪽으로 놓인 각 (라디안) */
    static final double BLADE_OFF = 0.35;

    /** 자바 가로 각도 (도) → 바라보는 쪽의 애드온 각 (라디안 — BossKit.yawOfAng 의 반대) */
    static double angOfYaw(double yaw) {
        double r = Math.toRadians(yaw);
        return Math.atan2(Math.cos(r), -Math.sin(r));
    }

    /** 바퀴 i 의 예고: 바깥 고리 (날 — 붉게 채움) · 안쪽 (자루 — 옅게) · 바깥 테 */
    static void spinMarks(ServerLevel dim, Spin S, int i, int ticks) {
        double R = S.outer[Math.min(S.outer.length - 1, i)];
        // 밀밭 위로 띄움 (CI 51949660782 영상: 땅 높이 예고가 다 자란 밀에 가려 길에서만 보였음)
        Vec3 c = up(S.c, MARK_LIFT);
        BossMore.ringMarks(dim, c, S.inner, R, ticks, BLOOD);
        BossKit.disc(dim, c, S.inner, ticks, EMBER, Opt.of("alpha", 0.5));
        BossMore.boldRing(dim, c, R + 0.15, ticks, RED, 0.95);
    }

    /** 회전 베기 예고 높이 (다 자란 밀 위) */
    static final double MARK_LIFT = 0.9;

    static void spinStart(Bosses.Unit u, Spin S, int i, long now) {
        S.pass = i;
        S.hit.clear();
        S.spinFrom = now;
        S.spinTo = now + S.spinT;
        // 날은 몸 오른 앞에서 시작 (spin 동작의 뻗은 낫 — 낫 베기 0.72초 자세: 날이 몸 방향보다 약 20° 오른쪽. 각은 +x 에서 +z 쪽 = 위에서 보아 시계 방향이라 오른쪽 = +)
        S.ang = angOfYaw(u.enc.boss != null ? u.enc.boss.getYRot() : S.yaw0) + BLADE_OFF;
        play(u.dim, "item.trident.riptide_3", S.c, 0.9, 1.3);
        play(u.dim, "entity.player.attack.sweep", S.c, 1.0, 0.5);
    }

    static void spinEnd(Bosses.Unit u, Spin S) {
        S.spinFrom = Long.MAX_VALUE;
        S.spinTo = Long.MAX_VALUE;
        double R = S.R();
        // 다 돈 자리: 불붙은 고리 · 땅 금 · 짚 부스러기
        SkillFx.fx(u.dim, "rpg:shock_ring", up(S.c, 0.15), Opt.of("dir", Vec3.ZERO, "size", R, "life", 0.55, "color", FIRE, "alpha", 0.95));
        SkillFx.fx(u.dim, "rpg:shock_ring", up(S.c, 0.25), Opt.of("dir", Vec3.ZERO, "size", R * 0.6, "life", 0.4, "color", EMBER, "alpha", 0.8));
        for (int k = 0; k < 10; k++) {
            double a = TAU * k / 10 + random() * 0.3;
            SkillFx.fx(u.dim, "rpg:ground_crack", up(add(S.c, dirOf(a), S.inner + random() * (R - S.inner)), 0.06), Opt.of("dir", Vec3.ZERO, "size", 1.6 + random() * 1.4, "life",
                    1.4, "spin", random() * 360, "color", FIRE, "alpha", 0.85));
        }
        u.dim.sendParticles(ParticleTypes.LAVA, S.c.x, S.c.y + 0.5, S.c.z, 16, R * 0.4, 0.2, R * 0.4, 0.1);
        play(u.dim, "entity.generic.explode", S.c, 0.5, 1.4);
    }

    static void whirlTick(Bosses.Enc enc, BossMore.State s, Spin S, long now) {
        if (now < S.spinFrom || now >= S.spinTo) return;
        Obj d = s.d("whirl");
        double step = S.dir * TAU / S.spinT;
        double a0 = S.ang;
        S.ang += step;
        double R = S.R();
        ServerLevel dim = enc.dim;
        // 왕이 뻗은 낫을 따라 돎: 몸 방향 = 날 각 - BLADE_OFF
        if (enc.boss != null && !enc.boss.isRemoved()) {
            float yaw = BossKit.yawOfAng(S.ang - BLADE_OFF);
            enc.boss.setYRot(yaw);
            enc.boss.setYHeadRot(yaw);
            enc.boss.setYBodyRot(yaw);
        }
        // 날 자국: 큰 초승달 참격 둘 (날 끝 · 가운데) · 날을 따라 불씨 · 휩쓸림
        double mid = (S.inner + R) / 2;
        for (double k : new double[] {0.35, 0.75}) {
            double a = a0 + step * k;
            Vec3 tan = dirOf(a + S.dir * Math.PI / 2);
            SkillFx.arc(dim, up(add(S.c, dirOf(a), mid + (R - mid) * 0.35), 1.0), tan, Opt.of("shape", "heavy", "size", R * 0.62, "life", 0.32, "speed", 0.0, "spin", 0.0,
                    "color", FIRE, "aura", EMBER));
        }
        for (int k = 0; k < 6; k++) {
            double r = S.inner * 0.5 + random() * (R - S.inner * 0.5);
            double a = a0 + step * random();
            dim.sendParticles(ParticleTypes.FLAME, S.c.x + Math.cos(a) * r, S.c.y + 0.5 + random() * 0.8, S.c.z + Math.sin(a) * r, 1, 0.05, 0.05, 0.05, 0.02);
        }
        Vec3 tip = add(S.c, dirOf(a0 + step), R - 0.8);
        dim.sendParticles(ParticleTypes.SWEEP_ATTACK, tip.x, tip.y + 0.9, tip.z, 1, 0, 0, 0, 0);
        double dmg = d.num("damage");
        double innerK = d.num("innerDamage");
        for (ServerPlayer p : fighters(enc)) {
            if (S.hit.contains(p.getUUID())) continue;
            double dx = p.getX() - S.c.x;
            double dz = p.getZ() - S.c.z;
            double r = Math.hypot(dx, dz);
            if (r > R + 0.5) continue;
            double rel = wrapPi((Math.atan2(dz, dx) - a0) * S.dir);
            boolean crossed = r < 1.2 || (rel >= -1e-9 && rel <= Math.abs(step) + 1e-9);
            if (!crossed) continue;
            S.hit.add(p.getUUID());
            boolean blade = r >= S.inner;
            Vec3 out = r < 1e-3 ? dirOf(a0) : dirTo(S.c, p.position());
            double kk = d.num("knock") * (blade ? 1 : 0.4);
            if (BossMore.hit(enc, p, blade ? dmg : dmg * innerK, out.x * kk, out.z * kk, blade ? 0.35 : 0.15)) {
                if (blade) BossKit.addEffect(p, "slowness", (int) d.num("slow"), 1, true);
                dim.sendParticles(blade ? ParticleTypes.LAVA : ParticleTypes.CRIT, p.getX(), p.getY() + 1, p.getZ(), blade ? 10 : 6, 0.3, 0.3, 0.3, 0.05);
                play(dim, blade ? "entity.player.attack.crit" : "entity.player.attack.weak", p.position(), 0.9, blade ? 0.8 : 1.2);
            }
        }
    }

    static void whirlStop(Bosses.Enc enc, Spin S) {
        S.spinFrom = Long.MAX_VALUE;
        S.spinTo = Long.MAX_VALUE;
        if (S.noAi && enc.boss != null && !enc.boss.isRemoved()) enc.boss.setNoAi(false);
        S.noAi = false;
    }

    // ------------------------------------------------------------ 까마귀 배달

    static final class Crow {
        final ServerPlayer p;
        Vfx.Sprite s;
        long deadline;
        int totem = -1;
        boolean done;
        boolean landed;
        int shown = -1;

        Crow(ServerPlayer p) {
            this.p = p;
        }
    }

    static final class Post {
        final Vfx.Fx fx;
        final List<Vec3> totems;
        final boolean[] claimed;
        final long[] burnAt;
        final long[] burnEnd;
        final Vfx.Sprite[] perch;
        final List<Crow> crows = new ArrayList<>();
        long end;
        /** 영상: 찍는 사람을 토템으로 옮길 틱 · 되돌릴 틱 */
        long filmTo;
        long filmBack;

        Post(Vfx.Fx fx, List<Vec3> totems) {
            this.fx = fx;
            this.totems = totems;
            int n = totems.size();
            claimed = new boolean[n];
            burnAt = new long[n];
            burnEnd = new long[n];
            perch = new Vfx.Sprite[n];
        }
    }

    static Vec3 totemTop(Vec3 t) {
        return new Vec3(t.x, t.y + 3.4, t.z);
    }

    int post(Bosses.Unit u, BossMore.State s, long now, List<ServerPlayer> list) {
        Bosses.Enc enc = u.enc;
        List<Vec3> totems = enc.feat.totems();
        List<ServerPlayer> who = BossScarecrow.free(enc, fighters(enc));
        if (totems.isEmpty() || who.isEmpty()) return 0;
        Obj d = s.d("post");
        int call = (int) d.num("call");
        int time = (int) d.num(s.phase2 ? "time2" : "time");
        int fuse = (int) d.num("fuse");
        int burnTime = (int) d.num("burnTime");
        Vfx.Fx fx = BossMore.fx(s, enc.center, call + time + fuse + burnTime + 120);
        Post P = new Post(fx, totems);
        P.end = now + call + time + fuse + burnTime + 40;
        s.data = P;
        BossScarecrow.M m = BossScarecrow.mem(u);
        if (m != null && m.reapAt != null) m.reapAt = Math.max(m.reapAt, P.end + 100);
        List<ServerPlayer> pick = new ArrayList<>(who);
        java.util.Collections.shuffle(pick, new java.util.Random((long) (random() * 1e12)));
        for (int i = 0; i < Math.min(pick.size(), totems.size()); i++) P.crows.add(new Crow(pick.get(i)));
        enc.api.hold(enc, true);
        if (enc.boss != null) BossKit.teleport(enc.boss, enc.boss.position(), P.crows.get(0).p.position());
        enc.api.anim(enc, "call");
        sound(enc, snd(enc, "summon"), enc.center, 1.2, 1.2);
        play(enc.dim, "mob.parrot.idle", enc.center, 0.6, 1.6);
        BossMore.explain(u, "post", "§5[보스] 까마귀 배달: §f머리 위 까마귀를 §e허수아비 토템§f에 넘기세요 (토템 하나에 하나) — 넘긴 토템은 곧 불탑니다. 못 넘기면 머리 위에서 터짐");
        // 토템마다 빈 자리 표시 (금빛 기둥 빛)
        for (int i = 0; i < totems.size(); i++) {
            Vec3 t = totems.get(i);
            disc(enc.dim, t, d.num("reach"), call + 20, GOLD, Opt.of("fill", false, "alpha", 0.95));
            SkillFx.beam(enc.dim, up(t, 0.2), up(t, 7), GOLD, Opt.of("half", 0.25, "thick", 0.18, "life", (call + 20) / 20.0, "alpha", 0.8));
        }
        // 하늘에서 까마귀가 날아 내려와 머리에 앉음
        for (Crow cw : P.crows) {
            Vec3 from = add(up(enc.center, 18), dirOf(random() * TAU), 14);
            cw.s = fx.sprite("bm_crow", from).size(1.6).play(0, 0, 6, 2, true);
        }
        List<Bosses.Step> steps = new ArrayList<>();
        steps.add(step(call / 2, (x, n) -> {
            for (Crow cw : P.crows) if (cw.s != null && !cw.p.isRemoved()) cw.s.to(head(cw.p), 1.2, call / 2);
            play(x.dim, "mob.phantom.swoop", x.enc.center, 1.3, 1.2);
        }));
        steps.add(step(call, (x, n) -> {
            P.filmTo = n + 46;
            for (Crow cw : P.crows) {
                cw.deadline = n + time;
                if (cw.s != null) cw.s.remove();
                cw.s = cw.p.isRemoved() ? null : fx.sprite("bm_crowsit", head(cw.p)).size(1.1).frame(0);
                cw.landed = true;
                play(x.dim, "mob.parrot.idle", cw.p.position(), 0.7, 1.0);
            }
        }));
        steps.add(step(call + 6, (x, n) -> x.api.hold(x, false)));
        enc.api.cast(enc, "more_post", call + 8, steps);
        return call + time + fuse + burnTime;
    }

    static Vec3 head(ServerPlayer p) {
        return new Vec3(p.getX(), p.getY() + 2.45, p.getZ());
    }

    static void postTick(Bosses.Enc enc, BossMore.State s, Post P, long now) {
        Obj d = s.d("post");
        ServerLevel dim = enc.dim;
        double reach = d.num("reach");
        if (s.filmHome != null && P.filmTo > 0 && now == P.filmTo) filmWalk(enc, s, P);
        if (s.filmHome != null && P.filmBack > 0 && now == P.filmBack) {
            for (ServerPlayer p : fighters(enc)) p.teleportTo(p.level(), s.filmHome.x, s.filmHome.y, s.filmHome.z, java.util.Set.of(), s.filmYaw, 0F, true);
        }
        boolean active = false;
        for (Crow cw : P.crows) {
            if (cw.done || !cw.landed) {
                active |= !cw.done;
                continue;
            }
            active = true;
            if (cw.p.isRemoved() || !cw.p.isAlive() || !BossKit.okTarget(cw.p)) {
                cw.done = true;
                if (cw.s != null) cw.s.remove();
                continue;
            }
            if (cw.s != null) cw.s.to(head(cw.p), 1.1, 1);
            // 가까운 빈 토템에 닿으면 옮겨 앉음
            int best = -1;
            double bd = reach;
            for (int i = 0; i < P.totems.size(); i++) {
                if (P.claimed[i]) continue;
                double dd = hdist(cw.p.position(), P.totems.get(i));
                if (dd <= bd) {
                    bd = dd;
                    best = i;
                }
            }
            if (best >= 0) {
                deliver(enc, s, P, cw, best, now);
                continue;
            }
            long left = cw.deadline - now;
            if (now % 10 == 0) disc(dim, cw.p.position(), left < 60 ? d.num("blast") : 1.1, 11, left < 60 ? RED : CROW, Opt.of("fill", false, "alpha", 0.75));
            int sec = (int) Math.ceil(left / 20.0);
            if (sec <= 5 && sec >= 1 && sec != cw.shown) {
                cw.shown = sec;
                BossMore.count(enc, cw.p, sec, "§5");
                if (cw.s != null) cw.s.frame(sec % 2);
                play(dim, "mob.parrot.idle", cw.p.position(), 0.5 + sec * 0.05, 0.8);
            }
            if (left <= 0) blast(enc, s, cw, now);
        }
        // 불타는 토템
        for (int i = 0; i < P.totems.size(); i++) {
            if (!P.claimed[i] || P.burnAt[i] == 0) continue;
            active = true;
            Vec3 t = P.totems.get(i);
            if (now < P.burnAt[i]) {
                if (now % 4 == 0) dim.sendParticles(ParticleTypes.SMOKE, t.x, t.y + 3, t.z, 4, 0.3, 0.4, 0.3, 0.01);
                continue;
            }
            if (P.burnEnd[i] == 0) {
                P.burnEnd[i] = now + (long) d.num("burnTime");
                play(dim, "fire.ignite", t, 0.6, 1.6);
                play(dim, "mob.ghast.fireball", t, 0.7, 1.2);
                SkillFx.fx(dim, "rpg:shock_ring", up(t, 0.1), Opt.of("dir", Vec3.ZERO, "size", d.num("burn"), "life", 0.6, "color", FIRE, "alpha", 0.9));
                if (P.perch[i] != null) {
                    P.perch[i].remove();
                    P.perch[i] = null;
                }
            }
            if (now > P.burnEnd[i]) continue;
            double R = d.num("burn");
            if (now % 2 == 0) {
                for (int k = 0; k < 6; k++) {
                    double a = random() * TAU;
                    double r = random() * R;
                    dim.sendParticles(ParticleTypes.FLAME, t.x + Math.cos(a) * r, t.y + 0.2 + random() * 0.6, t.z + Math.sin(a) * r, 1, 0.05, 0.2, 0.05, 0.03);
                }
                dim.sendParticles(ParticleTypes.LAVA, t.x, t.y + 2.5, t.z, 1, 0.3, 0.6, 0.3, 0);
                dim.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, t.x, t.y + 4, t.z, 1, 0.3, 0.4, 0.3, 0.02);
            }
            if ((now - P.burnAt[i]) % 10 == 0) {
                disc(dim, t, R, 11, FIRE, Opt.of("fill", false, "alpha", 0.95));
                for (ServerPlayer p : fighters(enc)) {
                    if (hdist(p.position(), t) > R || Math.abs(p.getY() - t.y) > 3) continue;
                    if (BossKit.bossHit(enc, p, d.num("burnDamage"))) p.igniteForSeconds((float) d.num("fire"));
                }
            }
        }
        if (!active || now > P.end + 200) {
            for (Crow cw : P.crows) if (cw.s != null) cw.s.remove();
            for (Vfx.Sprite sp : P.perch) if (sp != null) sp.remove();
            P.fx.end();
            if (s.data == P) s.data = null;
        }
    }

    /** 영상: 까마귀를 받은 찍는 사람을 가장 가까운 토템 곁으로 (넘기는 모습) — 불이 붙고 조금 뒤 제자리로 */
    static void filmWalk(Bosses.Enc enc, BossMore.State s, Post P) {
        for (Crow cw : P.crows) {
            if (cw.done || !cw.landed || cw.p.isRemoved()) continue;
            int best = -1;
            double bd = Double.MAX_VALUE;
            for (int i = 0; i < P.totems.size(); i++) {
                if (P.claimed[i]) continue;
                double dd = hdist(cw.p.position(), P.totems.get(i));
                if (dd < bd) {
                    bd = dd;
                    best = i;
                }
            }
            if (best < 0) continue;
            Vec3 t = P.totems.get(best);
            Vec3 to = add(t, dirTo(t, enc.center), 2.0);
            cw.p.teleportTo(cw.p.level(), to.x, cw.p.getY(), to.z, java.util.Set.of(), cw.p.getYRot(), 0F, true);
            P.filmBack = mmorpg.fabric.Tasks.now() + 8 + (long) s.d("post").num("fuse") + 14;
            return;
        }
    }

    static void deliver(Bosses.Enc enc, BossMore.State s, Post P, Crow cw, int i, long now) {
        Obj d = s.d("post");
        P.claimed[i] = true;
        cw.totem = i;
        cw.done = true;
        Vec3 t = P.totems.get(i);
        if (cw.s != null) cw.s.remove();
        cw.s = null;
        Vfx.Sprite fly = P.fx.sprite("bm_crow", head(cw.p)).size(1.4).play(P.fx.age(), 0, 6, 2, true);
        fly.to(totemTop(t), 1.4, 8);
        P.fx.on(P.fx.age() + 8, () -> {
            fly.remove();
            P.perch[i] = P.fx.sprite("bm_crowsit", totemTop(t)).size(1.3).frame(1);
        });
        int fuse = (int) d.num("fuse");
        P.burnAt[i] = now + 8 + fuse;
        disc(enc.dim, t, d.num("burn"), 8 + fuse, FIRE);
        play(enc.dim, "mob.parrot.idle", t, 1.1, 1.2);
        enc.dim.sendParticles(ParticleTypes.HAPPY_VILLAGER, cw.p.getX(), cw.p.getY() + 2.2, cw.p.getZ(), 8, 0.3, 0.2, 0.3, 0.02);
    }

    static void blast(Bosses.Enc enc, BossMore.State s, Crow cw, long now) {
        Obj d = s.d("post");
        cw.done = true;
        Vec3 at = cw.p.position();
        if (cw.s != null) cw.s.remove();
        cw.s = null;
        ServerLevel dim = enc.dim;
        double R = d.num("blast");
        play(dim, "random.explode", at, 0.8, 1.4);
        play(dim, "mob.parrot.idle", at, 0.4, 1.4);
        dim.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 1.6, at.z, 2, 0.4, 0.3, 0.4, 0);
        dim.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 1.6, at.z, 30, R * 0.4, 0.6, R * 0.4, 0.03);
        dim.sendParticles(ParticleTypes.WITCH, at.x, at.y + 1.6, at.z, 30, R * 0.4, 0.5, R * 0.4, 0.1);
        SkillFx.fx(dim, "rpg:shock_ring", up(at, 0.1), Opt.of("dir", Vec3.ZERO, "size", R, "life", 0.5, "color", CROW, "alpha", 0.95));
        for (ServerPlayer p : fighters(enc)) {
            if (hdist(p.position(), at) > R || Math.abs(p.getY() - at.y) > 3) continue;
            Vec3 o = dirTo(at, p.position());
            if (BossMore.hit(enc, p, d.num("blastDamage"), o.x * 0.6, o.z * 0.6, 0.3)) BossKit.addEffect(p, "blindness", (int) d.num("blind"), 0, true);
        }
    }
}
