package mmorpg.fabric.boss;

import static mmorpg.fabric.boss.Bosses.step;
import static mmorpg.fabric.boss.BossKit.fighters;
import static mmorpg.fabric.boss.BossKit.play;
import static mmorpg.fabric.boss.BossKit.random;
import static mmorpg.fabric.boss.BossKit.snd;

import com.mojang.math.Transformation;
import java.util.ArrayList;
import java.util.List;
import mmorpg.core.Obj;
import mmorpg.fabric.FxDisplays;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.motion.MotionSystem;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.vanilla.Cutscene;
import mmorpg.fabric.vanilla.RigActor;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 2026-12-19 6장 「맹세」 길목의 공허 기사 (void_knight_pass — 사용자 "길목 돌다리 앞 새 싸움터" · "연출에 시그리드 · 하랄 · 선왕 배우로 세움"):
 * claude/quest-story-ch5-7.md 6-5 · 6-6 의 연출 둘. 싸움은 공허 기사 그대로 ({@link BossVoidKnight} — extends void_knight).
 * <ul>
 * <li>「다시, 그 길목」 (등장 · 약 16.5초 · 무적 · 패턴 없음): 돌다리 끝 검보라 안개에서 기사가 걸어 나옴 (쇠 끄는 소리 · 칼끝 불티) → 기사의 돌판 앞에서 칼을
 * 들어 땅에 꽂음 — 충격파가 싸움터를 휩쓸고 눈보라가 밀려옴 → 앞장선 사람의 등 뒤 낮게: 몸을 숙여 버티며 (st_brace) 충격파를 뚫고 한 걸음 · 또 한 걸음 → 소리가
 * 멎었다가 뿔피리 · 제목 카드 → 싸움. 기사는 말하지 않음 (토막 말은 「맹세」 에)</li>
 * <li>「맹세」 (쓰러질 때 · 약 44초 · 흔들림 없음 · 조용히): 무릎 꿇은 기사 · 흰 섬광과 함께 투구가 반쯤 갈라져 늙은 얼굴 (선왕 배우 old_king — 시그리드를 닮음) →
 * "균열에… 아무도…" → 걸어와 무릎 꿇는 시그리드 "이제 제가 지키겠습니다, 할아버지." → 내민 칼의 검은 껍질이 갈라지고 얼음빛 칼날 · 시그리드가 받아 칼집에 꽂음
 * → 몸이 눈송이 같은 빛으로 흩어져 칼로 → "흰 얼굴의 여인… 틈을…" · 룬돌 하나 → 남쪽 어귀에서 오래 경례하는 하랄 "폐하, 늦었습니다."</li>
 * </ul>
 * 자리는 BOSSES.void_knight_pass.scene (가운데에서 [x, 위, z] — far · slab · lead · haral). 배우는 싸움과 따로 (싸움이 정리돼도 시간표대로).
 */
final class KnightPass {
    private KnightPass() {}

    /** 컷 길이 (틱): 걸어 나옴 · 칼을 꽂음 · 충격파를 뚫음 */
    static final int WALK = 96;
    static final int PLANT = 84;
    static final int PUSH = 150;
    /** 「맹세」 전체 (틱) */
    static final int OATH = 880;

    static final double[] VIOLET = BossVoidKnight.VIOLET;
    static final double[] PINK = BossVoidKnight.PINK;
    static final double[] LIGHT = BossVoidKnight.LIGHT;
    static final double[] DEEP = BossVoidKnight.DEEP;
    static final double[] WHITE = {1.0, 0.99, 0.96};
    static final double[] ICE = {0.62, 0.88, 1.0};
    static final double[] BLACK = {0.05, 0.03, 0.08};

    /** 손에 든 칼 (아이템 모델): 검은 껍질 · 얼음빛 칼날 */
    static final String BLACK_SWORD = "rpg:sword_void_l50";
    static final String ICE_SWORD = "rpg:sword_ice_l30";
    /** 「맹세」 에 남는 룬돌 (6-6 보상 — 한정 룬 「선왕의 기록」 계열) */
    static String runeFamily = "oath";

    /** 이 갈래의 연출이 켜졌는지 (BOSSES.&lt;키&gt;.scene.pass) */
    static boolean on(Bosses.Unit u) {
        Obj sc = u.def.objOrNull("scene");
        return sc != null && sc.truthy("pass");
    }

    /** 연출 자리 (scene.&lt;이름&gt; = [가운데에서 x, 위, z]) */
    static Vec3 at(Bosses.Unit u, String key) {
        List<Double> v = u.def.obj("scene").numbersOrNull(key);
        Vec3 c = u.center;
        return v == null || v.size() < 3 ? c : new Vec3(c.x + v.get(0), c.y + v.get(1), c.z + v.get(2));
    }

    /** 마크 yaw (도 — 0 남 · 90 서) 로 dir 쪽을 봄 */
    static float yawOf(Vec3 dir) {
        return (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
    }

    static Vec3 flat(Vec3 d) {
        double n = Math.hypot(d.x, d.z);
        return n < 1e-6 ? new Vec3(0, 0, 1) : new Vec3(d.x / n, 0, d.z / n);
    }

    static Vec3 lerp(Vec3 a, Vec3 b, double k) {
        return new Vec3(a.x + (b.x - a.x) * k, a.y + (b.y - a.y) * k, a.z + (b.z - a.z) * k);
    }

    // ------------------------------------------------------------ 「다시, 그 길목」

    /** 등장 (BossVoidKnight.start 가 부름 — 몸 · 기억을 만든 뒤): 연출 · 무적 · 싸움 시계를 연출 뒤로 */
    static void arrive(Bosses.Enc enc, BossVoidKnight.M m, long now) {
        ServerLevel level = enc.dim;
        Vec3 c = enc.center;
        Vec3 far = at(enc, "far");
        Vec3 slab = at(enc, "slab");
        Vec3 lead0 = at(enc, "lead");
        int total = WALK + PLANT + PUSH;
        double south = BossVoidKnight.angOf(BossVoidKnight.dirTo(far, c));
        m.body.x = far.x;
        m.body.z = far.z;
        m.body.yaw = south;
        m.body.want = south;
        BossVoidKnight.place(enc);
        // 싸움 시계 · 패턴은 연출 뒤부터
        m.t0 = now + total;
        m.limit = m.t0 + (long) enc.def.obj("enrage").num("limit");
        m.collapseAt = m.limit;
        for (String id : List.of("cleave", "thrust", "leap", "spin", "combo")) m.next.put(id, now + total + 20);
        m.next.put("blink", now + total + (long) enc.def.obj("blink").num("first"));
        m.nextAttack = now + total + 10;
        m.flipAt = now + total + 40;
        enc.immune = true;
        List<ServerPlayer> who = new ArrayList<>(fighters(enc));
        ServerPlayer lead = enc.starter != null && who.contains(enc.starter) ? enc.starter : who.isEmpty() ? null : who.get(0);
        // 돌다리 끝 검보라 안개 (기사가 걸어 나옴)
        for (int t = 0; t < 46; t += 3) {
            int tt = t;
            Tasks.later(t, () -> {
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, far.x, far.y + 1.6, far.z, 26, 1.6, 1.4, 1.6, 0.02);
                if (tt % 6 == 0) SkillFx.fx(level, "rpg:dust", new Vec3(far.x + (random() - 0.5) * 3, far.y + 0.4, far.z + (random() - 0.5) * 3),
                        Opt.of("size", 2.6, "life", 1.4, "color", DEEP, "alpha", 0.8));
            });
        }
        List<Bosses.Step> steps = new ArrayList<>();
        // 걸어 나옴 (쇠 끄는 소리 · 칼끝 불티 · 발소리)
        steps.add(step(6, (x, n) -> {
            BossVoidKnight.M mm = BossVoidKnight.mem(x);
            mm.move = new BossVoidKnight.Move(far, slab, Tasks.now(), WALK - 18, 0, "walk");
            mm.body.gaitTo = 1;
        }));
        for (int t = 10; t < WALK - 10; t += 14) {
            int tt = t;
            steps.add(step(t, (x, n) -> {
                Vec3 b = BossVoidKnight.feetOf(x);
                play(x.dim, snd(x, "step"), b, 0.55, 1.4);
                play(x.dim, "block.chain.step", b, 0.6, 1.0);
                if (tt % 28 == 10) play(x.dim, "block.grindstone.use", b, 0.45, 0.9);
                // 칼끝이 돌다리를 긁음 (오른쪽 뒤 · 보라 불티)
                Vec3 f = BossVoidKnight.dirOf(BossVoidKnight.mem(x).body.yaw);
                Vec3 tip = b.add(-f.z * 1.3 - f.x * 1.2, 0.1, f.x * 1.3 - f.z * 1.2);
                SkillFx.fx(x.dim, "rpg:ember", tip, Opt.of("size", 0.9, "life", 0.5, "speed", 1.2, "color", PINK, "alpha", 0.95));
            }));
        }
        steps.add(step(WALK - 10, (x, n) -> BossVoidKnight.mem(x).body.gaitTo = 0));
        // 칼을 들어 땅에 꽂음 → 충격파
        steps.add(step(WALK, (x, n) -> x.api.anim(x, "cleave_ready", null, BossVoidKnight.ATK, "0")));
        // (CI 50560353242: slam 은 도약 내려찍기라 다리가 들려 거꾸로 꽂히듯 보였음 → 서서 내리베는 cleave 끝 자세 — 칼끝이 땅에)
        steps.add(step(WALK + 16, (x, n) -> x.api.anim(x, "cleave", null, BossVoidKnight.ATK, "0")));
        steps.add(step(WALK + 18, (x, n) -> shock(x, slab, true)));
        for (int t = WALK + 46; t < total - 30; t += 26) steps.add(step(t, (x, n) -> shock(x, slab, false)));
        // 소리가 멎었다가 — 뿔피리 · 싸움
        steps.add(step(total - 18, (x, n) -> {
            play(x.dim, "event.raid.horn", slab, 0.8, 3.0);
            RuneKit.skyFlare(x.dim, slab.add(0, 4, 0), 16, VIOLET, LIGHT, Opt.of("life", 0.8));
            SkillFx.burst(x.dim, slab.add(0, 2.5, 0), PINK, 4.0, 0.6);
        }));
        steps.add(step(total - 4, (x, n) -> {
            x.api.anim(x, "cleave_rec", null, BossVoidKnight.ATK, null);
            x.immune = false;
        }));
        enc.api.cast(enc, "arrive", total, steps);
        // 연출 (볼 사람이 없으면 시간표만)
        if (who.isEmpty()) return;
        Vec3 side = new Vec3(1, 0, 0);
        Vec3 fwd = BossVoidKnight.dirTo(slab, c); // 기사가 보는 쪽 (남)
        Vec3 lead1 = lead0.add(fwd.scale(-2.7));
        List<Cutscene.Shot> shots = List.of(
                // 1 돌다리 끝에서 걸어 나오는 기사 (돌판 곁 낮게 — 다가옴)
                new Cutscene.Shot(slab.add(3.2, 1.0, 5.0), slab.add(2.4, 0.9, 3.4), far.add(0, 2.8, 0), slab.add(0, 2.8, -2.5), WALK),
                // 2 칼 (옆 낮게) → 충격파가 퍼지며 물러남
                new Cutscene.Shot(slab.add(side.scale(4.2)).add(0, 1.2, 3.0), slab.add(side.scale(6.5)).add(0, 2.2, 6.5), slab.add(0, 1.6, 1.2), slab.add(0, 1.2, 3.0),
                        PLANT),
                // 3 앞장선 사람의 등 뒤 낮게 — 한 걸음씩
                new Cutscene.Shot(lead0.add(0.9, 1.5, 3.4), lead1.add(0.9, 1.45, 3.4), slab.add(0, 3.0, 0), slab.add(0, 3.4, 0), PUSH));
        List<Cutscene.Line> lines = List.of(
                new Cutscene.Line(10, 74, "시그리드", "이번엔 끝까지 갈 거야."),
                new Cutscene.Line(total - 22, total + 2, null, enc.def.str("name") + "\n" + enc.def.strOr("title", "")));
        Cutscene.play(level, who, shots, lines, null);
        List<ServerPlayer> rest = new ArrayList<>(who);
        rest.remove(lead);
        ground(rest, c, (int) enc.def.obj("arena").numOr("radius", 22), total);
        // 앞장선 사람: 충격파 앞에 세움 → 버티는 자세로 세 걸음 (그 사람만 — 다른 사람은 제자리)
        if (lead == null) return;
        int t1 = WALK + PLANT;
        float north = yawOf(fwd.scale(-1));
        Tasks.later(t1 - 2, () -> {
            if (lead.isRemoved() || !lead.isAlive()) return;
            BossKit.teleport(lead, lead0, slab.add(0, 1.6, 0));
            MotionSystem.story(lead, "guard", north, 0.8F);
        });
        for (int s = 0; s < 3; s++) {
            int ts = t1 + 30 + s * 32;
            Vec3 from = lead0.add(fwd.scale(-0.9 * s));
            for (int k = 1; k <= 8; k++) {
                int kk = k;
                Tasks.later(ts + k, () -> {
                    if (lead.isRemoved() || !lead.isAlive()) return;
                    BossKit.teleport(lead, from.add(fwd.scale(-0.9 * kk / 8.0)), slab.add(0, 1.6, 0));
                });
            }
            Tasks.later(ts + 6, () -> {
                if (lead.isRemoved()) return;
                Vec3 p = lead.position();
                play(level, "block.deepslate_tiles.step", p, 0.7, 1.4);
                play(level, "block.snow.step", p, 0.8, 1.2);
                level.sendParticles(ParticleTypes.SNOWFLAKE, p.x, p.y + 0.2, p.z, 14, 0.4, 0.1, 0.4, 0.05);
                MotionSystem.story(lead, "guard", north, 0.8F);
            });
        }
    }

    /**
     * 연출 동안 보는 사람을 판 바닥 (가운데 높이 · 그 자리 x z — 반지름 안으로) 에 세움: 시작 · 60틱마다 (연출이 걷기를 막은 채 공중에 있으면 서버가 "떠 있다" 고 쫓아냄)
     */
    static void ground(List<ServerPlayer> who, Vec3 c, int radius, int ticks) {
        for (int t = 0; t <= ticks; t += 60) {
            Tasks.later(t, () -> {
                for (ServerPlayer p : who) {
                    if (p.isRemoved() || !p.isAlive()) continue;
                    Vec3 v = p.position();
                    double r = Math.hypot(v.x - c.x, v.z - c.z);
                    double k = r > radius - 1.5 ? (radius - 1.5) / r : 1;
                    Vec3 at = new Vec3(c.x + (v.x - c.x) * k, c.y, c.z + (v.z - c.z) * k);
                    if (Math.abs(v.y - c.y) > 0.05 || k < 1 || !p.onGround()) BossKit.teleport(p, at);
                }
            });
        }
    }

    /** 칼을 꽂은 충격파 (first = 첫 한 번 — 크게) · 뒤로는 맥박처럼 밀려오는 눈보라 */
    static void shock(Bosses.Unit u, Vec3 slab, boolean first) {
        ServerLevel level = u.dim;
        Vec3 fwd = BossVoidKnight.dirTo(slab, u.center);
        Vec3 tip = slab.add(fwd.scale(1.6));
        if (first) {
            RuneKit.novaRing(level, tip, 0.6, 36, PINK, LIGHT, Opt.of("life", 0.9));
            RuneKit.novaRing(level, tip, 0.4, 20, VIOLET, LIGHT, Opt.of("life", 0.6));
            RuneKit.glowCrack(level, tip, 6, VIOLET, PINK, Opt.of("life", 6.0, "fade", 0.3));
            SkillFx.fx(level, "rpg:ground_crack", new Vec3(tip.x, tip.y + 0.05, tip.z), Opt.of("dir", Vec3.ZERO, "spin", random() * 360, "size", 9.0, "life", 6.0,
                    "color", DEEP, "alpha", 0.9));
            SkillFx.burst(level, tip.add(0, 1.0, 0), VIOLET, 4.0, 0.6);
            RuneKit.skyFlare(level, tip.add(0, 2.0, 0), 10, VIOLET, LIGHT, Opt.of("life", 0.6));
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, tip.x, tip.y + 0.4, tip.z, 60, 2.0, 0.3, 2.0, 0.3);
            play(level, snd(u, "heavy"), tip, 0.6, 2.0);
            play(level, "entity.warden.sonic_boom", tip, 0.7, 1.6);
            play(level, "entity.generic.explode", tip, 0.5, 1.0);
        } else {
            RuneKit.novaRing(level, tip, 1.0, 20, VIOLET, LIGHT, Opt.of("life", 0.8, "alpha", 0.7));
            play(level, "entity.warden.heartbeat", tip, 0.6, 2.0);
            play(level, "item.elytra.flying", tip, 0.5, 0.25);
        }
        // 눈보라가 남쪽 (앞장선 사람 쪽) 으로 밀려옴
        for (int i = 0; i < (first ? 70 : 36); i++) {
            double a = (random() - 0.5) * 1.6;
            Vec3 d = new Vec3(fwd.x * Math.cos(a) - fwd.z * Math.sin(a), 0, fwd.x * Math.sin(a) + fwd.z * Math.cos(a));
            Vec3 p = tip.add(d.scale(1 + random() * 3)).add(0, 0.3 + random() * 2.2, 0);
            level.sendParticles(ParticleTypes.SNOWFLAKE, p.x, p.y, p.z, 0, d.x, 0.02, d.z, 1.1 + random() * 0.8);
        }
    }

    // ------------------------------------------------------------ 「맹세」

    /** 쓰러질 때 (BossVoidKnight.dying 이 부름): 연출 · 배우 · 룬돌 · 밤 하늘 (싸움이 정리돼도 시간표대로) */
    static void oath(Bosses.Enc enc, BossVoidKnight.M m) {
        ServerLevel level = enc.dim;
        Vec3 c = enc.center;
        List<ServerPlayer> who = new ArrayList<>(fighters(enc));
        // 무릎 꿇는 자리: 쓰러진 자리 (가운데에서 15칸 안 — 배우 · 카메라가 판 위에)
        Vec3 k0 = BossVoidKnight.feetOf(enc);
        Vec3 off = new Vec3(k0.x - c.x, 0, k0.z - c.z);
        double r = Math.hypot(off.x, off.z);
        Vec3 K = r > 15 ? new Vec3(c.x + off.x / r * 15, c.y, c.z + off.z / r * 15) : new Vec3(k0.x, c.y, k0.z);
        Vec3 f = r < 2 ? new Vec3(0, 0, 1) : flat(new Vec3(c.x - K.x, 0, c.z - K.z));
        Vec3 s = new Vec3(-f.z, 0, f.x);
        float yawK = yawOf(f);
        float scale = (float) enc.def.obj("scene").numOr("kingScale", 1.6);
        Vec3 sigEnd = K.add(f.scale(2.4));
        Vec3 sigStart = K.add(f.scale(8.5)).add(s.scale(1.5));
        Vec3 H = at(enc, "haral");
        Vec3 dirHK = flat(K.subtract(H));
        Vec3 sH = new Vec3(-dirHK.z, 0, dirHK.x);
        Vec3 head = K.add(0, 1.5 * scale, 0).add(f.scale(0.25));
        Vec3 mid = lerp(K, sigEnd, 0.5);
        // 기사 몸: 무릎 꿇는 동작 (die 의 앞) → 섬광 때 감춤
        if (BossVoidKnight.ok(enc.boss)) {
            enc.boss.stopAnimation(BossVoidKnight.ATK);
            enc.boss.stopAnimation(BossVoidKnight.MOVE);
            enc.api.anim(enc, "die", null, "die", "0");
        }
        RigActor[] king = new RigActor[1];
        RigActor[] sigrid = new RigActor[1];
        RigActor[] haral = new RigActor[1];
        Display.ItemDisplay[] stone = new Display.ItemDisplay[1];
        Double sky = enc.def.numOrNull("sky");
        if (sky != null) for (int t = 0; t <= OATH + 10; t += 2) Tasks.later(t, () -> {
            for (ServerPlayer p : who) if (!p.isRemoved()) BossSky.show(p, sky.longValue());
        });
        // 눈 (내내 — 음악이 멎고 눈 내리는 소리)
        for (int t = 0; t < OATH; t += 4) {
            int tt = t;
            Tasks.later(t, () -> {
                level.sendParticles(ParticleTypes.SNOWFLAKE, K.x, K.y + 7, K.z, 16, 7, 2, 7, 0.01);
                if (tt % 120 == 0) play(level, "item.elytra.flying", K, 0.5, 0.12);
            });
        }
        // 1 무릎 꿇은 기사 → 흰 섬광 · 투구가 반쯤 갈라짐 (선왕 배우)
        Tasks.later(34, () -> {
            SkillFx.burst(level, head, WHITE, 2.6, 0.5);
            RuneKit.skyFlare(level, head, 5, WHITE, ICE, Opt.of("life", 0.5));
            play(level, "block.anvil.land", head, 0.6, 0.6);
            play(level, "entity.item.break", head, 0.7, 1.0);
            if (BossVoidKnight.ok(enc.boss)) enc.boss.setInvisible(true);
            king[0] = RigActor.spawn(level, K, yawK, new RigActor.Look("/assets/rpg/textures/entity/god/old_king.png", false, null, BLACK_SWORD, null).bright());
            king[0].scaleTo(scale);
            king[0].play("st_kneel", 1F);
            // 갈라진 투구 조각 · 검은 재
            for (int i = 0; i < 6; i++) {
                Vec3 p = head.add((random() - 0.5) * 0.8, random() * 0.4, (random() - 0.5) * 0.8);
                SkillFx.fx(level, "rpg:ember", p, Opt.of("size", 0.9, "life", 1.4, "speed", 0.6, "color", BLACK, "alpha", 0.95));
            }
        });
        // 갑옷 틈의 보라 빛이 꺼져 감
        for (int t = 40; t < 380; t += 16) {
            int tt = t;
            Tasks.later(t, () -> {
                if (king[0] == null || !king[0].alive()) return;
                Vec3 p = K.add((random() - 0.5) * 1.6, 0.4 + random() * 1.4 * scale, (random() - 0.5) * 1.6);
                SkillFx.fx(level, "rpg:ember", p, Opt.of("size", 0.5, "life", 0.6, "speed", 0.4, "color", VIOLET, "alpha", 0.9 - tt / 600.0));
            });
        }
        // 3 걸어와 무릎 꿇는 시그리드
        Tasks.later(236, () -> {
            sigrid[0] = RigActor.spawn(level, sigStart, yawOf(K.subtract(sigStart)),
                    new RigActor.Look("/assets/rpg/textures/entity/god/sigrid.png", true, null, null, null).bright());
        });
        for (int t = 240; t <= 300; t++) {
            double k = (t - 240) / 60.0;
            Tasks.later(t, () -> {
                if (sigrid[0] == null || !sigrid[0].alive()) return;
                Vec3 p = lerp(sigStart, sigEnd, k * k * (3 - 2 * k));
                sigrid[0].moveTo(p, yawOf(K.subtract(p)));
            });
        }
        Tasks.later(302, () -> {
            if (sigrid[0] != null) sigrid[0].play("st_kneel", 1F);
            play(level, "block.snow.step", sigEnd, 0.8, 1.0);
        });
        // 4 칼을 내밂 → 검은 껍질이 갈라짐 · 얼음빛 칼날 → 시그리드가 받아 칼집에
        Tasks.later(382, () -> {
            if (king[0] != null) king[0].play("st_offer", 1F);
        });
        Tasks.later(430, () -> {
            Vec3 blade = K.add(f.scale(1.4 * scale)).add(0, 0.9 * scale, 0);
            for (int i = 0; i < 18; i++) {
                Vec3 p = blade.add(f.scale((random() - 0.5) * 1.6)).add((random() - 0.5) * 0.3, (random() - 0.5) * 0.3, (random() - 0.5) * 0.3);
                SkillFx.fx(level, "rpg:ember", p, Opt.of("size", 0.8, "life", 1.2, "speed", 0.8, "color", i % 3 == 0 ? VIOLET : BLACK, "alpha", 0.95));
            }
            level.sendParticles(ParticleTypes.END_ROD, blade.x, blade.y, blade.z, 20, 0.6, 0.2, 0.6, 0.02);
            SkillFx.burst(level, blade, ICE, 2.0, 0.5);
            play(level, "block.amethyst_cluster.break", blade, 0.6, 1.2);
            play(level, "block.glass.break", blade, 0.8, 0.6);
            if (king[0] != null) king[0].holdMain(ICE_SWORD);
        });
        Tasks.later(446, () -> play(level, "block.amethyst_block.resonate", K, 1.6, 2.0));
        Tasks.later(476, () -> {
            if (king[0] != null) king[0].holdMain(null);
            if (sigrid[0] != null) {
                sigrid[0].holdMain(ICE_SWORD);
                sigrid[0].play("st_stand", 1F);
            }
            play(level, "item.armor.equip_chain", sigEnd, 1.2, 0.8);
        });
        Tasks.later(512, () -> {
            if (sigrid[0] != null) sigrid[0].holdMain(null);
            Vec3 hip = sigEnd.add(s.scale(-0.35)).add(0, 0.8, 0);
            level.sendParticles(ParticleTypes.END_ROD, hip.x, hip.y, hip.z, 10, 0.15, 0.3, 0.15, 0.01);
            SkillFx.burst(level, hip, ICE, 1.0, 0.4);
            play(level, "item.armor.equip_iron", sigEnd, 0.7, 1.0);
        });
        // 5 몸이 눈송이 같은 빛으로 흩어져 칼로 (낮은 현 — 줄 하나)
        for (int t = 552; t < 640; t += 3) {
            int tt = t;
            Tasks.later(t, () -> {
                double k = (tt - 552) / 88.0;
                level.sendParticles(ParticleTypes.SNOWFLAKE, K.x, K.y + 1.2 * scale, K.z, 10, 0.5 * scale, 0.7 * scale, 0.5 * scale, 0.04);
                level.sendParticles(ParticleTypes.END_ROD, K.x, K.y + (0.6 + k) * scale, K.z, 4, 0.4, 0.6, 0.4, 0.03);
                // 맹세의 빛이 칼 (시그리드의 칼집) 로
                Vec3 hip = sigEnd.add(s.scale(-0.35)).add(0, 0.8, 0);
                Vec3 p = lerp(K.add(0, 1.2 * scale, 0), hip, (tt % 12) / 12.0);
                level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.0);
            });
        }
        int[] notes = {560, 590, 620, 656};
        float[] pitch = {0.6F, 0.53F, 0.5F, 0.45F};
        for (int i = 0; i < notes.length; i++) {
            int ii = i;
            Tasks.later(notes[i], () -> play(level, "block.note_block.harp", K, pitch[ii], 0.6));
        }
        Tasks.later(622, () -> {
            Vec3 p = K.add(0, 1.0 * scale, 0);
            SkillFx.burst(level, p, WHITE, 2.4 * scale, 0.8);
            level.sendParticles(ParticleTypes.SNOWFLAKE, p.x, p.y, p.z, 60, 0.8 * scale, 1.0 * scale, 0.8 * scale, 0.08);
            play(level, "block.amethyst_block.chime", p, 0.8, 1.6);
            if (king[0] != null) king[0].remove();
        });
        // 6 마지막 빛 · 룬돌 하나
        Tasks.later(700, () -> {
            ItemStack rune = mmorpg.fabric.rune.RuneItems.stack(runeFamily, "transcend");
            if (rune.isEmpty()) rune = mmorpg.fabric.rune.RuneItems.ticket(1, true);
            Transformation tf = new Transformation(new Vector3f(0, 0, 0), new Quaternionf().rotateX((float) Math.toRadians(-90)), new Vector3f(0.7F, 0.7F, 0.7F),
                    new Quaternionf());
            stone[0] = FxDisplays.item(level, K.add(0, 0.08, 0), rune, tf, OATH - 700 + 40, Brightness.FULL_BRIGHT);
            level.sendParticles(ParticleTypes.END_ROD, K.x, K.y + 0.4, K.z, 16, 0.2, 0.5, 0.2, 0.02);
            play(level, "block.amethyst_block.place", K, 0.8, 1.0);
        });
        // 7 남쪽 어귀에서 오래 경례하는 하랄
        Tasks.later(700, () -> haral[0] = RigActor.spawn(level, H, yawOf(dirHK), new RigActor.Look("/assets/rpg/textures/entity/god/haral.png", false, null, null, null)
                .bright()));
        Tasks.later(792, () -> {
            if (haral[0] != null) haral[0].play("st_salute", 1F);
        });
        Tasks.later(OATH + 6, () -> {
            if (sigrid[0] != null) sigrid[0].remove();
            if (haral[0] != null) haral[0].remove();
            if (king[0] != null) king[0].remove();
            FxDisplays.remove(stone[0]);
            for (ServerPlayer p : who) if (!p.isRemoved()) Notify.notify(p, "§6[메인] §f전초기지의 시그리드에게 돌아가자");
        });
        if (who.isEmpty()) return;
        // 보는 사람을 판 바닥에 (CI 50558505305 — 마지막 공격에 떠 있던 채 연출이 묶어 "floating too long" 으로 쫓겨남) — 시작 · 60틱마다
        ground(who, c, (int) enc.def.obj("arena").numOr("radius", 22), OATH);
        List<Cutscene.Shot> shots = List.of(
                // 1 무릎 꿇은 기사 (앞에서 비스듬히 낮게 — 천천히 다가감)
                new Cutscene.Shot(K.add(f.scale(6.0)).add(s.scale(2.6)).add(0, 1.3, 0), K.add(f.scale(4.2)).add(s.scale(1.8)).add(0, 1.2, 0), K.add(0, 1.4 * scale, 0),
                        head, 140),
                // 2 반쯤 드러난 얼굴 가까이
                new Cutscene.Shot(head.add(f.scale(1.9)).add(s.scale(0.7)).add(0, 0.05, 0), head.add(f.scale(1.6)).add(s.scale(0.55)).add(0, 0.02, 0), head, head, 100),
                // 3 옆에서 둘 — 걸어와 무릎 꿇는 시그리드
                new Cutscene.Shot(mid.add(s.scale(6.0)).add(0, 1.7, 0), mid.add(s.scale(5.0)).add(0, 1.5, 0), mid.add(0, 1.3, 0), mid.add(0, 1.2, 0), 140),
                // 4 둘 사이의 칼 가까이
                new Cutscene.Shot(mid.add(s.scale(2.6)).add(0, 1.7, 0).add(f.scale(0.4)), mid.add(s.scale(2.2)).add(0, 1.6, 0).add(f.scale(0.2)),
                        K.add(f.scale(1.3 * scale)).add(0, 0.9 * scale, 0), mid.add(0, 1.1, 0), 160),
                // 5 흩어지는 빛 (넓게 — 빛을 따라 위로)
                new Cutscene.Shot(K.add(f.scale(7.0)).add(s.scale(4.0)).add(0, 2.6, 0), K.add(f.scale(7.5)).add(s.scale(4.4)).add(0, 3.6, 0), K.add(0, 1.6, 0),
                        K.add(0, 3.8, 0), 140),
                // 6 남은 빛 · 룬돌 (바닥 가까이)
                new Cutscene.Shot(K.add(f.scale(2.4)).add(s.scale(0.9)).add(0, 0.7, 0), K.add(f.scale(2.0)).add(s.scale(0.8)).add(0, 0.6, 0), K.add(0, 0.3, 0),
                        K.add(0, 0.25, 0), 110),
                // 7 하랄의 어깨 너머 — 빛이 흩어진 자리
                new Cutscene.Shot(H.add(dirHK.scale(-2.2)).add(sH.scale(0.9)).add(0, 1.9, 0), H.add(dirHK.scale(-2.0)).add(sH.scale(0.8)).add(0, 1.85, 0),
                        K.add(0, 1.0, 0), K.add(0, 0.8, 0), 90));
        List<Cutscene.Line> lines = List.of(
                new Cutscene.Line(150, 236, "기사", "균열에… 아무도…"),
                new Cutscene.Line(306, 378, "시그리드", "이제 제가 지키겠습니다, 할아버지."),
                new Cutscene.Line(690, 770, "기사", "흰 얼굴의 여인… 틈을…"),
                new Cutscene.Line(802, 878, "하랄", "폐하, 늦었습니다."));
        Cutscene.play(level, who, shots, lines, null);
    }
}
