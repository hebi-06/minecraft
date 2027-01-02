package mmorpg.fabric.job;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import mmorpg.core.Jobs;
import mmorpg.core.Weapon;
import mmorpg.fabric.Notify;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.rune.IceFx;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.rune.RuneProps;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.Status;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.vfx.Vfx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 2027-01-02 정령술사 반전 스피릿 브롤러 (사용자 "2차 반전에 창술사 반전인 드라군 같은 컨셉으로 정령으로 변해서 육탄전하는 컨셉" · 카드 "속성을 바꿔 입는 정령"): 1차를 거꾸로 — 정령을 부르지
 * 않고 온몸에 두르고 ({@link SpiritForm}) 주먹으로 싸움: 블레이즈 너클 (불 — 원투 · 어퍼컷) · 볼트 태클 (번개 — 들이받고 등 뒤에서 돌려차기) · 마운틴 크러셔 (바위 — 뛰어올라 두 주먹)
 * · 프로즌 배러지 (얼음 — 연타 · 손바닥) · 펜타 임팩트 (거인이 되어 네 속성 → 다섯을 한 주먹에). 다른 속성을 이어 쓸수록 동화 ({@link SpiritLine#sync}). 변신하지 못하면 사람 그대로 같은
 * 숫자 · 그림. 내 1인칭에는 그 속성의 커다란 두 주먹 ({@link SpiritForm#fists}), 날아가는 주먹 소품은 남에게만.
 */
final class SpiritbrawlerSkills {
    private SpiritbrawlerSkills() {}

    static void register() {
        SpiritForm.init();
        JobSystem.register("spiritbrawler_knuckle", SpiritbrawlerSkills::knuckle);
        JobSystem.register("spiritbrawler_tackle", SpiritbrawlerSkills::tackle);
        JobSystem.register("spiritbrawler_crusher", SpiritbrawlerSkills::crusher);
        JobSystem.register("spiritbrawler_barrage", SpiritbrawlerSkills::barrage);
        JobSystem.register("spiritbrawler_ult", SpiritbrawlerSkills::ult);
    }

    // ------------------------------------------------------------ 정령의 주먹 (3D — tools/spirit_fp.py 의 소품, 모두 그 빛으로 물듦)

    private static final String SPIRIT_FIST = "rpg:vfx/spirit_fist";

    /**
     * 주먹 하나가 from 에서 dir 로 len 칸 내질러졌다가 (2틱) 조금 더 밀리며 사라짐 · 크기 size 칸 · 빛 glow · core. roll = 손등이 눕는 각 (도) · who = 보는 사람 (null = 모두)
     */
    static void fistFx(ServerLevel level, Vec3 from, Vec3 dir, double len, double size, double roll, double[] glow, double[] core,
            java.util.function.Predicate<ServerPlayer> who) {
        Vec3 d = V.unit(dir);
        Vec3 side = V.cross(V.UP, d);
        if (V.len(side) < 1e-3) side = new Vec3(1, 0, 0);
        side = V.unit(side);
        Vec3 up = V.unit(V.cross(d, side));
        double a = Math.toRadians(roll);
        Vec3 s2 = V.add(V.scale(side, Math.cos(a)), up, Math.sin(a));
        double s = RuneProps.scaleFor(size, RuneProps.FIST_H);
        Vfx.Fx fx = who == null ? Vfx.at(level, from, 9) : Vfx.at(level, from, 9, who);
        Vfx.Prop p = RuneProps.prop(fx, SPIRIT_FIST, from, RuneProps.FIST_FACE, RuneProps.along(V.scale(d, -1), s2), s * 0.5, glow, core);
        fx.on(1, () -> p.to(V.add(from, d, len), null, s, 2));
        fx.on(4, () -> p.to(V.add(from, d, len + 0.35), null, s * 0.12, 3));
        fx.on(7, p::remove);
    }

    /** 몇 번째 평타인지 (왼손 · 오른손) */
    private static int swings;

    /**
     * 마법책 평타 = 책에서 튀어나오는 정령의 주먹 (SpiritLine.fire 가 부름 — 무기 색): 겨눈 쪽으로 trait reach 칸을 내질러 닿는 적마다 평타 × fist. 직업 스킬 뒤의 남은 변신은 바로 풀림
     */
    static void basic(ServerPlayer sp, Jobs.Job j, Weapon w, LivingEntity primary, String life) {
        ServerLevel level = sp.level();
        double reach = SpiritLine.trait(j, "reach", 4.5);
        double ratio = SpiritLine.trait(j, "fist", 1.25);
        Vec3 eye = sp.getEyePosition();
        LivingEntity aimed = SpiritLine.aim(sp, primary, reach);
        Vec3 look = aimed != null ? V.unit(V.sub(Kit.bodyPoint(aimed), eye)) : sp.getViewVector(1F);
        double len = Math.max(1.2, Kit.rayDist(level, eye, look, reach) - 0.1);
        double[][] c = SpiritLine.paint(sp, w);
        int side = swings++ % 2 == 0 ? 1 : -1;
        Vec3 r = V.rightOf(V.flat(look));
        Vec3 from = V.add(V.up(V.add(eye, look, 0.75), -0.42), r, 0.34 * side);
        Vec3 to = V.add(V.up(eye, -0.2), look, len * 0.82);
        fistFx(level, from, V.sub(to, from), Math.max(0.8, V.len(V.sub(to, from))), 1.25, side * 18, c[0], c[1], null);
        PhantomArcher.trail2d(level, from, to, 0.1, 0.5, c[0], c[1]);
        SkillFx.play(level, "entity.player.attack.strong", from, 1.1 + Kit.rand() * 0.15, 0.8);
        SkillFx.play(level, "item.book.page_turn", from, 1.2, 0.4);
        Set<UUID> struck = new HashSet<>();
        for (Kit.LineHit h : Kit.lineHits(sp, eye, look, len, 1.0)) {
            LivingEntity e = h.e();
            if (!struck.add(e.getUUID())) continue;
            RuneKit.later(2, () -> {
                if (!RuneKit.sameLife(sp, life) || !e.isAlive() || e.isRemoved()) return;
                RpgCombat.castHit(sp, e, w, ratio);
                if (!RuneKit.fxQuota("spiritFist", 6)) return;
                Vec3 b = Kit.bodyPoint(e);
                PhantomArcher.spark2d(level, V.add(b, look, -0.3 - Kit.bodyPad(e)), 1.0 + Kit.bodyPad(e) * 0.4, c[0], c[1]);
                SkillFx.play(level, "entity.player.attack.knockback", b, 1.1, 0.6);
            });
        }
    }

    /** 앞 부채꼴에서 가장 가까운 적까지의 거리 (없으면 −1) */
    private static double nearest(ServerPlayer sp, Vec3 f, double range, double arc) {
        double best = -1;
        for (LivingEntity e : RuneKit.coneAround(sp, sp.position(), f, range, arc)) {
            double d = V.hdist(e.position(), sp.position()) - Kit.bodyPad(e);
            if (best < 0 || d < best) best = d;
        }
        return best;
    }

    private static boolean stuck(ServerPlayer sp, Jobs.Skill k) {
        if (!Status.isRooted(sp) && !Kit.ridingAny(sp)) return false;
        Notify.notify(sp, "§c" + k.name() + " §7— 지금은 움직일 수 없습니다", 30);
        return true;
    }

    // ------------------------------------------------------------ 블레이즈 너클 (불)

    /**
     * 블레이즈 너클: 불의 정령으로 변해 step 칸까지 파고들며 jabAt 틱에 원투 (jab × jabs — 앞 range 칸 · arc 도) → 몸을 낮췄다가 upperAt 틱에 불기둥과 함께 어퍼컷 (upper · 띄움 lift)
     */
    static boolean knuckle(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        Jobs.Job fj = SpiritFx.tint(j, SpiritFx.FIRE);
        int jabAt = Math.max(3, (int) k.num("jabAt", 5));
        int upperAt = Math.max(jabAt + 10, (int) k.num("upperAt", 17));
        int jabs = Math.max(1, (int) k.num("jabs", 2));
        double range = k.num("range", 4);
        double arc = k.num("arc", 110);
        SpiritLine.sync(sp, j, SpiritFx.FIRE, upperAt + 6);
        SpiritForm.Use u = SpiritForm.begin(sp, SpiritFx.FIRE, upperAt + 30);
        SpiritForm.fists(sp, u, "knuckle");
        var others = u == null ? null : PhantomFx.hide1p(sp);
        Vec3 f0 = Kit.facingOf(sp);
        double near = nearest(sp, f0, range + k.num("step", 2.5), 70);
        double step = Math.max(0, Math.min(k.num("step", 2.5), near < 0 ? 1.6 : near - 1.5));
        if (!Status.isRooted(sp) && !Kit.ridingAny(sp) && step > 0.15) JobMove.run(sp, JobMove.to(0, jabAt - 1, JobMove.ahead(sp, step, 0), JobMove.OUT));
        SkillFx.play(level, "item.firecharge.use", sp.position(), 0.9, 0.9);
        RuneKit.later(jabAt - 2, () -> SpiritForm.anim(sp, u, "jab_r"));
        RuneKit.later(jabAt + 2, () -> SpiritForm.anim(sp, u, "jab_l"));
        for (int i = 0; i < 2; i++) {
            int side = i == 0 ? 1 : -1;
            RuneKit.later(jabAt - 1 + i * 4, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                Vec3 f = Kit.facingOf(sp);
                Vec3 from = SpiritForm.at(sp, 1.2, 0.35 * side, 1.35);
                fistFx(level, from, f, 2.2, 1.15, side * 14, SpiritFx.glow(SpiritFx.FIRE), SpiritFx.core(SpiritFx.FIRE), others);
                SpiritFx.shot(level, SpiritFx.FIRE, from, V.add(from, f, 2.6), 3, 0.7);
                SkillFx.play(level, "entity.player.attack.strong", from, 1.0 + side * 0.1, 1.0);
                SkillFx.play(level, "entity.blaze.shoot", from, 1.4, 0.5);
            });
        }
        RuneKit.later(jabAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            for (LivingEntity e : RuneKit.coneAround(sp, sp.position(), Kit.facingOf(sp), range, arc)) {
                JobKit.strikeSplit(sp, e, fj, P, k.num("jab", 1.6) * jabs, jabs, 4, true, false, life, 0, x -> {
                    SpiritFx.hit(sp, e, fj, SpiritFx.FIRE, 1.1);
                    RuneKit.later(4, () -> {
                        if (!e.isRemoved()) PhantomFx.boomSmall(level, PhantomFx.DRAGONL, Kit.bodyPoint(e), 1.3 + Kit.bodyPad(e));
                    });
                });
            }
        });
        // 낮췄다가 (upper 는 튼 뒤 4틱이 정점) 불기둥과 함께 솟구침
        RuneKit.later(upperAt - 4, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            SpiritForm.anim(sp, u, "upper");
            PhantomFx.ring(level, PhantomFx.DRAGONL, SpiritFx.ground(level, V.add(sp.position(), Kit.facingOf(sp), 1.6)), 1.6, 3, 2);
            SkillFx.play(level, "entity.blaze.ambient", sp.position(), 0.7, 0.8);
        });
        RuneKit.later(upperAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            Vec3 f = Kit.facingOf(sp);
            Vec3 g = SpiritFx.ground(level, V.add(sp.position(), f, 2.1));
            fistFx(level, V.up(V.add(sp.position(), f, 1.7), 0.5), V.add(V.UP, f, 0.18), 2.9, 1.7, 0, SpiritFx.glow(SpiritFx.FIRE), SpiritFx.core(SpiritFx.FIRE), others);
            PhantomFx.pillar(level, PhantomFx.DRAGONL, g, 7.0, 1, PhantomFx.hide1p(sp));
            for (int i = -2; i <= 2; i++) {
                Vec3 p = SpiritFx.ground(level, V.add(sp.position(), V.turnY(f, i * 24), 2.6));
                RuneKit.later(Math.abs(i), () -> PhantomFx.flame(level, PhantomFx.DRAGONL, p, 2.6, 1));
            }
            PhantomFx.smash(level, PhantomFx.DRAGONL, g, 2.6, null);
            SkillFx.play(level, "entity.blaze.shoot", g, 0.6, 1.2);
            SkillFx.play(level, "entity.generic.explode", g, 1.2, 0.7);
            for (LivingEntity e : RuneKit.coneAround(sp, sp.position(), f, range, arc)) {
                JobKit.strike(sp, e, fj, P, k.num("upper", 3.8), true, false, life, 0, x -> {
                    SpiritFx.hit(sp, e, fj, SpiritFx.FIRE, 1.6);
                    if (JobKit.pushable(e)) RuneKit.knock(e, f, 0.12, k.num("lift", 0.6));
                });
            }
        });
        RuneKit.later(upperAt + 6, () -> SpiritForm.end(sp, u, SpiritForm.LINGER));
        return true;
    }

    // ------------------------------------------------------------ 볼트 태클 (번개)

    /**
     * 볼트 태클: 번개의 정령으로 변해 startAt 틱부터 ramTicks 틱 동안 앞 dist 칸 (벽 앞까지) 을 들이받고 지나감 (ram — 폭 width 의 적마다 한 번) → 맨 먼저 받은 적의 등 뒤에서 번쩍
     * 나타나 kickAt 틱에 돌려차기 (kick — 앞 부채꼴 · 밀쳐냄 knock). 받은 적이 없으면 그 자리에서 참. 묶였거나 타고 있으면 쓰지 않음
     */
    static boolean tackle(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        if (stuck(sp, k)) return false;
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        Jobs.Job tj = SpiritFx.tint(j, SpiritFx.THUNDER);
        int startAt = Math.max(1, (int) k.num("startAt", 4));
        int ram = Math.max(3, (int) k.num("ramTicks", 7));
        int kickAt = Math.max(startAt + ram + 4, (int) k.num("kickAt", 18));
        double width = k.num("width", 2.6);
        Vec3 f = Kit.facingOf(sp);
        Vec3 o = sp.position();
        double dist = Math.max(1.0, RuneKit.dashDistance(sp, f, k.num("dist", 9), 0.3, 1.5));
        SpiritLine.sync(sp, j, SpiritFx.THUNDER, kickAt + 6);
        SpiritForm.Use u = SpiritForm.begin(sp, SpiritFx.THUNDER, kickAt + 30);
        SpiritForm.fists(sp, u, "tackle");
        RuneKit.later(1, () -> SpiritForm.hold(sp, u, "ram"));
        SkillFx.play(level, "item.trident.thunder", o, 1.7, 0.6);
        JobMove.run(sp, JobMove.to(startAt, startAt + ram, JobMove.landAhead(sp, dist, o.y), JobMove.LINEAR));
        RuneKit.later(startAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            RuneArt.volt(level, V.up(SpiritFx.ground(level, o), 0.1), 1.8, 0.4, Opt.empty());
            SkillFx.play(level, "entity.breeze.jump", o, 0.9, 1.0);
            SkillFx.play(level, "entity.lightning_bolt.impact", o, 1.5, 0.7);
        });
        // 지나간 길: 땅을 기는 번개 · 양옆으로 튀는 전기
        for (int q = 1; q <= ram; q += 2) {
            double s0 = dist * (q - 1) / ram;
            double s1 = dist * Math.min(1, (q + 1.0) / ram);
            RuneKit.later(startAt + q, () -> {
                Vec3 a = V.up(SpiritFx.ground(level, V.add(o, f, s0)), 0.15);
                Vec3 b = V.up(SpiritFx.ground(level, V.add(o, f, s1)), 0.15);
                RuneArt.wheel(level, a, b, 0.7, Opt.empty());
                Vec3 m = V.up(V.add(o, f, s1), 0.9);
                Vec3 r = V.rightOf(f);
                RuneArt.arc(level, V.add(m, r, 0.6), V.add(V.up(m, 0.5), r, 1.9), 0.22, Opt.of("flash", 1.0));
                RuneArt.arc(level, V.add(m, r, -0.6), V.add(V.up(m, 0.5), r, -1.9), 0.22, Opt.of("flash", 1.0));
            });
        }
        LivingEntity first = null;
        for (Kit.LineHit h : Kit.lineHits(sp, V.up(o, 1.1), f, dist + 0.8, width / 2)) {
            LivingEntity e = h.e();
            if (first == null) first = e;
            int at = startAt + Math.max(1, (int) Math.round(Math.max(0, h.t()) / dist * ram));
            JobKit.strike(sp, e, tj, P, k.num("ram", 1.7), true, false, life, at, x -> {
                SpiritFx.hit(sp, e, tj, SpiritFx.THUNDER, 1.2);
                if (JobKit.pushable(e)) RuneKit.knock(e, f, 0.35, 0.2);
            });
        }
        LivingEntity prey = first;
        // 번쩍: 맨 먼저 받은 적의 등 뒤 (온 쪽의 반대) 로 — 적을 봄
        int blinkAt = kickAt - 6;
        RuneKit.later(blinkAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            if (prey != null && prey.isAlive() && !prey.isRemoved() && prey.level() == level) {
                Vec3 spot = TricksterSkills.behindSpot(sp, prey, f);
                if (spot != null) {
                    JobMove.cancel(sp);
                    SpiritForm.hide(sp, u, 2);
                    PhantomFx.burst(level, PhantomFx.VOLT, V.up(sp.position(), 1.1), 1.2, PhantomFx.hide1p(sp));
                    Vec3 from = V.up(sp.position(), 1.1);
                    Kit.moveTo(sp, spot);
                    TricksterSkills.faceTo(sp, prey);
                    RuneArt.arc(level, from, V.up(spot, 1.1), 0.25, Opt.of("flash", 1.0));
                    RuneArt.thunder(level, SpiritFx.ground(level, spot), 6.5, 0.3, Opt.empty());
                    SkillFx.play(level, "entity.enderman.teleport", spot, 1.7, 0.7);
                }
            }
            RuneKit.later(2, () -> SpiritForm.anim(sp, u, "kick"));
        });
        RuneKit.later(kickAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            Vec3 ff = Kit.facingOf(sp);
            Vec3 c = sp.position();
            PhantomFx.slash(level, PhantomFx.VOLT, V.up(c, 1.15), ff, V.scale(V.rightOf(ff), -1), 2.7);
            RuneArt.volt(level, V.up(SpiritFx.ground(level, V.add(c, ff, 1.5)), 0.1), 2.2, 0.4, Opt.empty());
            SkillFx.play(level, "entity.player.attack.sweep", c, 0.8, 1.0);
            SkillFx.play(level, "entity.player.attack.knockback", c, 0.7, 1.0);
            List<LivingEntity> list = RuneKit.coneAround(sp, c, ff, 3.6, 120);
            if (prey != null && prey.isAlive() && !list.contains(prey) && V.hdist(prey.position(), c) < 5) list.add(prey);
            for (LivingEntity e : list) {
                JobKit.strike(sp, e, tj, P, k.num("kick", 2.5), true, false, life, 0, x -> {
                    SpiritFx.hit(sp, e, tj, SpiritFx.THUNDER, 1.6);
                    RuneArt.thunder(level, SpiritFx.ground(level, e.position()), 7, 0.35, Opt.empty());
                    if (JobKit.pushable(e)) RuneKit.knock(e, V.sub(e.position(), sp.position()), k.num("knock", 0.8), 0.3);
                });
            }
        });
        RuneKit.later(kickAt + 7, () -> SpiritForm.end(sp, u, SpiritForm.LINGER));
        return true;
    }

    // ------------------------------------------------------------ 마운틴 크러셔 (바위)

    /**
     * 마운틴 크러셔: 바위의 정령으로 변해 leapHeight 칸 뛰어올라 조준한 곳 (range 칸 — 없으면 앞 fallback 칸) 을 slamAt 틱에 두 주먹으로 내리찍음 (slam — 둘레 radius 칸 · stun 틱
     * 기절) → quakeAt 틱에 여진이 둘레 quakeRadius 칸으로 번지며 바위가 솟음 (quake). 묶였거나 타고 있으면 쓰지 않음
     */
    static boolean crusher(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        if (stuck(sp, k)) return false;
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        Jobs.Job rj = SpiritFx.tint(j, SpiritFx.ROCK);
        int slamAt = Math.max(10, (int) k.num("slamAt", 17));
        int quakeAt = Math.max(slamAt + 10, (int) k.num("quakeAt", 28));
        double R = k.num("radius", 4.5);
        double qr = k.num("quakeRadius", 6.5);
        Vec3 o = sp.position();
        Vec3 land = DragoonSkills.aimSpot(sp, k.num("range", 9), k.num("fallback", 3), 6);
        SpiritLine.sync(sp, j, SpiritFx.ROCK, quakeAt + 6);
        SpiritForm.Use u = SpiritForm.begin(sp, SpiritFx.ROCK, quakeAt + 30);
        SpiritForm.fists(sp, u, "crusher");
        RuneKit.later(1, () -> SpiritForm.hold(sp, u, "leap"));
        JobMove.run(sp, JobMove.hop(2, slamAt - 1, JobMove.at(land), JobMove.hopPeak(sp, o, land, k.num("leapHeight", 5))));
        RuneKit.later(2, () -> {
            PhantomFx.dust(level, PhantomFx.BEAR, SpiritFx.ground(level, o), 3.0);
            PhantomFx.rocks(level, V.up(o, 0.2), 10, 4.5, 0.26);
            PhantomFx.crackS(level, PhantomFx.BEAR, SpiritFx.ground(level, o), 3.0);
            SkillFx.play(level, "item.mace.smash_ground", o, 0.8, 1.0);
        });
        PhantomFx.ring(level, PhantomFx.BEAR, land, R, 6, slamAt - 8);
        RuneKit.later(slamAt - 2, () -> SpiritForm.anim(sp, u, "hammer"));
        RuneKit.later(slamAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            Vec3 f = Kit.facingOf(sp);
            Vec3 c = SpiritFx.ground(level, sp.position());
            Vec3 g = SpiritFx.ground(level, V.add(c, f, 1.1));
            SpiritFx.boom(level, SpiritFx.ROCK, g, R * 0.9);
            PhantomFx.shock(level, PhantomFx.BEAR, c, R * 2.2, 1);
            EarthFx.boulders(level, g, f, 8, 1.0, R * 0.7, 0.3, 0.65, 3.6, SpiritFx.glow(SpiritFx.ROCK));
            SkillFx.play(level, "entity.iron_golem.attack", g, 0.5, 1.2);
            for (LivingEntity e : Kit.around(sp, c, R, 3.5)) {
                JobKit.strike(sp, e, rj, P, k.num("slam", 8.4), true, false, life, 0, x -> {
                    SpiritFx.hit(sp, e, rj, SpiritFx.ROCK, 1.8);
                    if (!JobKit.isBoss(e)) RuneKit.stun(e, (int) k.num("stun", 10), SpiritFx.core(SpiritFx.ROCK), true);
                });
            }
            // 여진: 갈라진 땅이 둘레로 번져 바위가 고리로 솟음
            for (int i = 0; i < 6; i++) PhantomFx.rift(level, PhantomFx.BEAR, c, V.turnY(f, i * 60 + 30), qr, qr / ((quakeAt - slamAt) / 20.0), 1.9);
            for (int q = 0; q < 3; q++) {
                double rr = qr * (0.4 + q * 0.27);
                int n = 5 + q * 2;
                int qq = q;
                RuneKit.later((int) Math.round((quakeAt - slamAt) * (q + 1) / 3.0) - 1, () -> {
                    for (int i = 0; i < n; i++) {
                        Vec3 p = SpiritFx.around(level, c, rr, i * 360.0 / n + qq * 23);
                        EarthFx.spike3d(level, p, 0.5 + qq * 0.1 + Kit.rand() * 0.2, 0.1, 0.5, SpiritFx.glow(SpiritFx.ROCK));
                    }
                    SkillFx.play(level, "block.stone.break", c, 0.7, 1.0);
                });
            }
            RuneKit.later(quakeAt - slamAt, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                PhantomFx.shock(level, PhantomFx.BEAR, c, qr * 2.2, 1);
                SkillFx.play(level, "item.mace.smash_ground", c, 0.7, 1.0);
                for (LivingEntity e : Kit.around(sp, c, qr, 3.5)) {
                    JobKit.strike(sp, e, rj, P, k.num("quake", 4.2), true, false, life, 0, x -> {
                        SpiritFx.hit(sp, e, rj, SpiritFx.ROCK, 1.1);
                        if (JobKit.pushable(e)) RuneKit.knock(e, V.sub(e.position(), c), 0.08, 0.35);
                    });
                }
            });
        });
        RuneKit.later(quakeAt + 3, () -> SpiritForm.end(sp, u, SpiritForm.LINGER));
        return true;
    }

    // ------------------------------------------------------------ 프로즌 배러지 (얼음)

    /**
     * 프로즌 배러지: 얼음의 정령으로 변해 first 틱부터 앞 range 칸 · arc 도에 주먹을 쏟아부음 (punch × punches — gap 틱마다 네 대씩 숫자 네 줄) → 마지막 연타에 얼려 (freeze 틱) palmAt
     * 틱에 손바닥으로 깨부숨 (palm)
     */
    static boolean barrage(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        Jobs.Job ij = SpiritFx.tint(j, SpiritFx.ICE);
        int first = Math.max(3, (int) k.num("first", 6));
        int gap = Math.max(4, (int) k.num("gap", 10));
        int punches = Math.max(1, (int) k.num("punches", 12));
        int volleys = Math.max(1, (int) Math.ceil(punches / 4.0));
        int lastAt = first + gap * (volleys - 1);
        int palmAt = Math.max(lastAt + 10, (int) k.num("palmAt", 40));
        double range = k.num("range", 4.5);
        double arc = k.num("arc", 100);
        SpiritLine.sync(sp, j, SpiritFx.ICE, palmAt + 6);
        SpiritForm.Use u = SpiritForm.begin(sp, SpiritFx.ICE, palmAt + 30);
        SpiritForm.fists(sp, u, "barrage");
        var others = u == null ? null : PhantomFx.hide1p(sp);
        Vec3 f0 = Kit.facingOf(sp);
        double near = nearest(sp, f0, range + 1.5, 70);
        if (!Status.isRooted(sp) && !Kit.ridingAny(sp) && near > 2.2) JobMove.run(sp, JobMove.to(0, first - 1, JobMove.ahead(sp, Math.min(1.8, near - 1.8), 0), JobMove.OUT));
        RuneKit.later(Math.max(0, first - 3), () -> SpiritForm.hold(sp, u, "barrage"));
        SkillFx.play(level, "block.glass.break", sp.position(), 1.4, 0.6);
        // 주먹이 번갈아 쏟아짐 (2틱마다 하나)
        for (int t = first - 2; t <= lastAt + 6; t += 2) {
            int n = t / 2;
            RuneKit.later(t, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                Vec3 f = Kit.facingOf(sp);
                int side = n % 2 == 0 ? 1 : -1;
                Vec3 from = SpiritForm.at(sp, 1.0, side * (0.45 + Kit.rand() * 0.35), 1.0 + Kit.rand() * 0.75);
                Vec3 d = V.turnY(f, (Kit.rand() - 0.5) * 26);
                fistFx(level, from, d, 2.4 + Kit.rand() * 0.9, 0.95, side * 20, SpiritFx.glow(SpiritFx.ICE), SpiritFx.core(SpiritFx.ICE), others);
                if (n % 2 == 0) {
                    IceFx.shards(level, V.add(from, d, 2.5), 5, 0.3, 0.3, 0.14);
                    SkillFx.play(level, "entity.player.attack.strong", from, 1.3 + Kit.rand() * 0.2, 0.6);
                }
            });
        }
        for (int i = 0; i < volleys; i++) {
            int n = Math.min(4, punches - i * 4);
            int ii = i;
            RuneKit.later(first + gap * i, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                for (LivingEntity e : RuneKit.coneAround(sp, sp.position(), Kit.facingOf(sp), range, arc)) {
                    JobKit.strikeSplit(sp, e, ij, P, k.num("punch", 0.8) * n, n, 2, true, false, life, 0, x -> {
                        SpiritFx.hit(sp, e, ij, SpiritFx.ICE, 1.0);
                        RuneKit.effect(e, "slowness", 20, 2);
                        if (ii < volleys - 1) return;
                        RuneKit.later(4, () -> {
                            if (e.isRemoved() || !e.isAlive()) return;
                            int frz = (int) k.num("freeze", 14);
                            if (!JobKit.isBoss(e)) RuneKit.stun(e, frz, SpiritFx.core(SpiritFx.ICE), false);
                            SpiritFx.freeze(e, Math.max(4, palmAt - lastAt - 4));
                            SkillFx.play(level, "entity.player.hurt_freeze", e.position(), 0.7, 0.9);
                        });
                    });
                }
            });
        }
        // 손바닥 (palm 은 튼 뒤 5틱에 닿음)
        RuneKit.later(palmAt - 5, () -> {
            SpiritForm.anim(sp, u, "palm");
            if (RuneKit.sameLife(sp, life)) SkillFx.play(level, "item.trident.riptide_1", sp.position(), 0.8, 0.7);
        });
        RuneKit.later(palmAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            Vec3 f = Kit.facingOf(sp);
            Vec3 at = SpiritForm.at(sp, 1.3, 0.1, 1.3);
            Vfx.Fx fx = RuneProps.fx(level, at, 14);
            Vfx.Group hand = RuneProps.shape(fx, RuneProps.PALM, at, RuneProps.facing(f, V.UP), 0.35, SpiritFx.glow(SpiritFx.ICE), SpiritFx.core(SpiritFx.ICE));
            fx.on(1, () -> hand.to(V.add(at, f, 2.9), null, 1.15, 3));
            fx.on(6, () -> hand.to(V.add(at, f, 3.5), null, 0.2, 4));
            fx.on(10, hand::remove);
            Vec3 g = SpiritFx.ground(level, V.add(sp.position(), f, 2.6));
            SpiritFx.boom(level, SpiritFx.ICE, g, 2.8);
            for (int i = -2; i <= 2; i++) {
                Vec3 p = SpiritFx.ground(level, V.add(sp.position(), V.turnY(f, i * 21), 4.0));
                RuneProps.iceSpike(level, p, 1.6 + Kit.rand() * 0.9, 12, Kit.rand() * 360);
            }
            SkillFx.play(level, "item.mace.smash_air", g, 0.8, 1.0);
            for (LivingEntity e : RuneKit.coneAround(sp, sp.position(), f, range, arc)) {
                JobKit.strike(sp, e, ij, P, k.num("palm", 7.2), true, false, life, 0, x -> {
                    SpiritFx.hit(sp, e, ij, SpiritFx.ICE, 1.8);
                    IceFx.shards(level, Kit.bodyPoint(e), 30, 0.5, 0.6, 0.3);
                    if (JobKit.pushable(e)) RuneKit.knock(e, f, 0.9, 0.25);
                });
            }
        });
        RuneKit.later(palmAt + 7, () -> SpiritForm.end(sp, u, SpiritForm.LINGER));
        return true;
    }

    // ------------------------------------------------------------ 펜타 임팩트 (다섯)

    /** 거인이 내려치는 차례 (동작 · 그 동작이 닿는 틱) — 마지막은 다섯을 모은 바위의 몸 */
    private static final String[][] BLOWS = {{SpiritFx.FIRE, "hammer", "2"}, {SpiritFx.WATER, "palm", "5"}, {SpiritFx.THUNDER, "kick", "4"}, {SpiritFx.ICE, "hammer", "2"}};
    private static final double GIANT = 2.7;
    /** 거인은 내 뒤에 섬 (칸): 다리가 1인칭 눈앞을 가리지 않고, 위에서 떨어지는 두 팔 · 주먹이 눈앞 3칸에 보임 */
    private static final double GIANT_BACK = 1.1;

    /**
     * 펜타 임팩트: 정령의 거인이 되어 (걸어 다닐 수 있음 — 거인이 따라 걸음) first 틱부터 gap 틱마다 불 · 물 · 번개 · 얼음으로 몸을 바꿔 가며 내려침 (blow × blows — 둘레 radius 칸 ·
     * 속성마다 원소를 묻혀 반응이 이어짐) → 다섯 속성을 한 주먹에 모아 finalAt 틱에 대지를 박살 냄 (final — 둘레 finalRadius 칸 · stun 틱 기절). 1인칭은 땅에 선 내 눈앞으로 거인의 두
     * 팔이 위에서 떨어짐 (처음에는 거인의 얼굴 높이로 떠올랐으나 낮은 천장 · 어지러움 · 팔이 눈앞을 덮어 뺌)
     */
    static boolean ult(ServerPlayer sp, Jobs.Job j, Jobs.Skill k, double P) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        int first = Math.max(12, (int) k.num("first", 18));
        int gap = Math.max(10, (int) k.num("gap", 12));
        int blows = Math.max(1, Math.min(BLOWS.length, (int) k.num("blows", 4)));
        int finalAt = Math.max(first + gap * (blows - 1) + 16, (int) k.num("finalAt", 78));
        double R = k.num("radius", 6);
        double fr = k.num("finalRadius", 8);
        Vec3 c = SpiritFx.ground(level, sp.position());
        SpiritLine.sync(sp, j, "multi", finalAt + 8);
        SpiritForm.Use u = SpiritForm.begin(sp, SpiritFx.FIRE, finalAt + 40, GIANT_BACK);
        SpiritForm.grow(sp, u, GIANT, 8);
        SpiritForm.fists(sp, u, "ult"); // 처음에 두 주먹을 하늘로 · 끝에 한 주먹에 모음 — 그 사이는 거인의 팔이 그대로 보임
        PhantomFx.shock(level, PhantomFx.REAP, c, 8, 1);
        PhantomFx.dust(level, PhantomFx.REAP, c, 4.5);
        SkillFx.play(level, "block.beacon.activate", c, 0.9, 1.3);
        SkillFx.play(level, "entity.warden.emerge", c, 1.4, 0.8);
        for (int i = 0; i < blows; i++) {
            String el = BLOWS[i][0];
            String anim = BLOWS[i][1];
            int lead = Integer.parseInt(BLOWS[i][2]);
            int at = first + gap * i;
            int ii = i;
            Jobs.Job ej = SpiritFx.tint(j, el);
            if (i > 0) RuneKit.later(at - 8, () -> SpiritForm.swap(sp, u, el));
            if (anim.equals("hammer")) RuneKit.later(at - 7, () -> SpiritForm.hold(sp, u, "leap"));
            RuneKit.later(at - lead, () -> SpiritForm.anim(sp, u, anim));
            RuneKit.later(at, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                Vec3 f = Kit.facingOf(sp);
                Vec3 c1 = SpiritFx.ground(level, sp.position());
                Vec3 g = SpiritFx.ground(level, V.add(c1, f, 3.2)); // 거인의 주먹이 떨어지는 자리
                SpiritFx.boom(level, el, g, R * 0.7);
                PhantomFx.shock(level, SpiritFx.lib(el), c1, R * 2.1, 1);
                for (int q = 0; q < 4; q++) {
                    Vec3 p = SpiritFx.around(level, c1, R * 0.8, q * 90 + 45 + ii * 20);
                    RuneKit.later(1 + q % 2, () -> accent(level, el, p));
                }
                SkillFx.play(level, "item.mace.smash_ground_heavy", g, 0.8 + ii * 0.07, 1.1);
                ElementSystem.with(el, () -> {
                    for (LivingEntity e : Kit.around(sp, c1, R, 4.5)) {
                        JobKit.strike(sp, e, ej, P, k.num("blow", 6), true, false, life, 0, x -> SpiritFx.hit(sp, e, ej, el, 1.5));
                    }
                });
            });
        }
        // 다섯 속성을 한 주먹에: 둘레에서 다섯 빛이 오른 주먹으로 빨려 듦
        int chargeAt = first + gap * (blows - 1) + 7;
        RuneKit.later(chargeAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            SpiritForm.swap(sp, u, SpiritFx.ROCK);
            SpiritForm.hold(sp, u, "charge");
            SkillFx.play(level, "block.respawn_anchor.charge", c, 0.7, 1.4);
            SkillFx.play(level, "block.amethyst_block.resonate", c, 0.6, 1.6);
        });
        for (int t = chargeAt + 1; t < finalAt - 8; t += 2) {
            int n = (t - chargeAt) / 2;
            RuneKit.later(t, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                String el = SpiritFx.ALL.get(n % 5);
                Vec3 fist = SpiritForm.at(sp, 0.5, 0.75, 2.1);
                Vec3 from = V.up(SpiritFx.around(level, sp.position(), 4.6, n * 72 * 2 + 20), 0.5 + (n % 3) * 0.8);
                SpiritFx.shot(level, el, from, fist, 4, 0.75);
                RuneKit.later(4, () -> PhantomFx.flash(level, SpiritFx.lib(el), fist, 2.2, PhantomFx.hide1p(sp)));
                SkillFx.play(level, "block.amethyst_block.chime", fist, 0.8 + n * 0.12, 1.0);
            });
        }
        RuneKit.later(finalAt - 9, () -> SpiritForm.anim(sp, u, "impact"));
        RuneKit.later(finalAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            Vec3 f = Kit.facingOf(sp);
            Vec3 c1 = SpiritFx.ground(level, sp.position());
            Vec3 g = SpiritFx.ground(level, V.add(c1, f, 3.4));
            PhantomFx.boom(level, PhantomFx.REAP, V.up(g, 0.5), fr * 0.8, null);
            PhantomFx.crackS(level, PhantomFx.BEAR, g, fr * 1.5);
            for (int i = 0; i < 5; i++) {
                String el = SpiritFx.ALL.get(i);
                Vec3 p = SpiritFx.around(level, g, fr * 0.55, i * 72 + 18);
                RuneKit.later(i, () -> SpiritFx.boom(level, el, p, 2.7));
                PhantomFx.rift(level, PhantomFx.BEAR, g, V.turnY(f, i * 72), fr, 40, 2.4);
            }
            PhantomFx.rocks(level, V.up(g, 0.5), 20, 8, 0.42);
            SkillFx.play(level, "item.mace.smash_ground_heavy", g, 0.45, 1.8);
            SkillFx.play(level, "entity.generic.explode", g, 0.55, 1.3);
            SkillFx.play(level, "entity.lightning_bolt.thunder", g, 1.4, 0.7);
            for (LivingEntity e : Kit.around(sp, c1, fr, 4.5)) {
                JobKit.strike(sp, e, j, P, k.num("final", 32), true, true, life, 0, x -> {
                    JobImpact.hit(sp, e, j, 2.3);
                    if (!JobKit.isBoss(e)) RuneKit.stun(e, (int) k.num("stun", 10), JobKit.core(j), true);
                });
            }
        });
        RuneKit.later(finalAt + 10, () -> {
            SpiritForm.grow(sp, u, SpiritForm.SCALE, 5);
            SpiritForm.end(sp, u, SpiritForm.LINGER);
        });
        return true;
    }

    /** 내려친 둘레의 작은 속성 그림 */
    private static void accent(ServerLevel level, String el, Vec3 p) {
        switch (el) {
            case SpiritFx.WATER -> WaterArt.splash(level, p, 2.6, 0.5, null);
            case SpiritFx.THUNDER -> RuneArt.thunder(level, p, 8, 0.36, Opt.empty());
            case SpiritFx.ICE -> RuneProps.iceSpike(level, p, 2.0 + Kit.rand(), 14, Kit.rand() * 360);
            case SpiritFx.ROCK -> EarthFx.spike3d(level, p, 0.9, 0.1, 0.6, SpiritFx.glow(el));
            default -> PhantomFx.flame(level, PhantomFx.DRAGONL, p, 3.0, 1);
        }
    }
}
