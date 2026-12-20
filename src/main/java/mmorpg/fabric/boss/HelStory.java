package mmorpg.fabric.boss;

import static mmorpg.fabric.boss.Bosses.step;
import static mmorpg.fabric.boss.BossKit.fighters;
import static mmorpg.fabric.boss.BossKit.play;
import static mmorpg.fabric.boss.BossKit.random;

import java.util.ArrayList;
import java.util.List;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.field.HelRift;
import mmorpg.fabric.motion.MotionSystem;
import mmorpg.fabric.quest.HelActors;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.rune.RuneMob;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.vanilla.Cutscene;
import mmorpg.fabric.vanilla.RigActor;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-20 7장 「망자의 여왕」 이야기 헬 (hel_story — 사용자 카드 "이야기용으로 약하게" · claude/quest-story-ch5-7.md 7-3 · 7-4): 싸움은 필드 헬과 같고
 * ({@link BossHel} — extends hel) 체력 · 피해만 낮음. 7-4 를 진행 중인 사람이 필드 헬 제단을 부르면 이 갈래 (Bosses.variant — quest.Ch7Scenes).
 * <ul>
 * <li>「망자의 여왕」 (등장 · 20초 · 무적 · 패턴 없음 · 싸움 시계는 연출 뒤부터): 신전 안 — 대균열 틈을 등지고 선 헬 (반은 산 사람 반은 망자 · 바닥에서 솟은 손들이
 *     틈을 붙잡음) · 제목 "그리고 죽음의 여왕이 틈을 열리라" → 헬의 얼굴 (검보라 빛도 무늬도 없음) "공허의 냄새… 너는 대체 뭐냐." → 너와 시그리드 — 시그리드가
 *     얼음빛 칼을 뽑음 "할아버지를 그렇게 만든 것도 너야?" · 헬 "…" · 헬이 손을 내리치자 바닥에서 망자의 손들이 솟음 · 헬이 안개 걸음으로 싸움 원 가운데에 →
 *     싸움.</li>
 * <li>「두 헬」 (체력 절반 — 처치로 침 · 38초 · 흔들림 없음): 맞붙은 순간 뒤에서 찢어지는 소리 → 두 번째 헬 (환영 — 검보라 빛 테 · 뺨 · 손등의 무늬) 이
 *     손을 뻗어 틈을 엶 → 앞의 헬이 싸움을 멈추고 망자의 손들로 그 틈을 닫음 → 둘을 한 화면에 → 너 "저건 네가 아니야." → 헬은 두 번째 헬을 보지 않고 틈을 닫고,
 *     두 번째 헬은 검보라 연기로 흩어짐 "…그래. 저건 아버지다." → 검은 화면 · 예언의 마지막 줄 '열리라' 가 부서지고 '붙잡으리라'.</li>
 * </ul>
 * 헬 배우 (rpg:story_hel · story_hel_phantom — 보스 헬 모델) · 망자의 손 · 시그리드 배우는 싸움과 따로 (싸움이 정리돼도 시간표대로).
 */
public final class HelStory {
    private HelStory() {}

    /** 「망자의 여왕」 · 「두 헬」 길이 (틱) */
    public static final int ARRIVE = 400;
    public static final int TWO = 760;

    static final double[] VIOLET = HelActors.VIOLET;
    static final double[] PINK = HelActors.PINK;
    static final double[] LIGHT = HelActors.LIGHT;
    static final double[] SOUL = HelActors.SOUL;
    static final double[] PALE = HelActors.PALE;
    static final double[] ICE = {0.62, 0.88, 1.0};
    static final String ICE_SWORD = "rpg:sword_ice_l30";

    /** 영상 · 시험: 연출을 튼 수 */
    public static int arrived;
    public static int twoHels;

    public static boolean on(Bosses.Unit u) {
        return u != null && Bosses.isStoryEnd(u.def);
    }

    static Vec3 flat(Vec3 v) {
        double L = Math.hypot(v.x, v.z);
        return L < 1e-6 ? new Vec3(0, 0, 1) : new Vec3(v.x / L, 0, v.z / L);
    }

    static float yawOf(Vec3 f) {
        return (float) Math.toDegrees(Math.atan2(-f.x, f.z));
    }

    static ServerPlayer leadOf(Bosses.Enc enc, List<ServerPlayer> who) {
        if (enc.starter != null && !enc.starter.isRemoved() && who.contains(enc.starter)) return enc.starter;
        ServerPlayer best = null;
        double bd = Double.MAX_VALUE;
        for (ServerPlayer p : who) {
            double d = p.distanceToSqr(enc.center);
            if (d < bd) {
                bd = d;
                best = p;
            }
        }
        return best;
    }

    // ------------------------------------------------------------ 「망자의 여왕」

    /** BossHel.start 끝에서 (이야기 갈래): 체력 · 무적 · 보이지 않음 · 싸움 시계를 연출 뒤로 · 연출 */
    static void arrive(Bosses.Enc enc, BossHel.M m, long now) {
        ServerLevel level = enc.dim;
        // 체력: 같은 엔티티 (rpg:boss_hel — 220만) 를 이야기 체력으로
        if (BossHel.ok(enc.boss)) {
            AttributeInstance mh = enc.boss.getAttribute(Attributes.MAX_HEALTH);
            double hp = enc.def.numOr("hp", 180000);
            if (mh != null) mh.setBaseValue(hp);
            enc.boss.setHealth((float) hp);
            enc.boss.setInvisible(true);
        }
        enc.immune = true;
        // 싸움 시계: 연출만큼 뒤로
        m.t0 += ARRIVE;
        m.limit += ARRIVE;
        m.gateAt = m.limit;
        m.next.replaceAll((k, v) -> v + ARRIVE);
        m.blinkAt += ARRIVE;
        m.nextAttack += ARRIVE;
        arrived++;
        Vec3 c = enc.center;
        List<ServerPlayer> who = new ArrayList<>(BossKit.audience(enc));
        ServerPlayer lead = leadOf(enc, who);
        Vec3 H = HelRift.helAt();
        Vec3 R = HelRift.riftAt();
        if (H == null) H = c.add(0, 0, -28.5);
        if (R == null) R = c.add(0, 0, -35);
        Vec3 Hf = new Vec3(H.x, c.y, H.z);
        Vec3 riftMid = new Vec3(R.x, c.y + HelRift.RIFT_Y + HelRift.RIFT_H * 0.45, R.z);
        Vec3 bossAt = new Vec3(m.body.x, c.y, m.body.z);
        Vec3 L = lead != null ? new Vec3(lead.getX(), c.y, lead.getZ()) : c.add(0, 0, 9);
        Vec3 toHel = flat(Hf.subtract(L));
        Vec3 side = new Vec3(-toHel.z, 0, toHel.x);
        Vec3 sigAt = L.add(side.scale(1.8)).add(toHel.scale(0.4));
        HelRift.borrow();
        RuneMob[] hel = new RuneMob[1];
        RigActor[] sigrid = new RigActor[1];
        List<RuneMob> hands = new ArrayList<>();
        hel[0] = HelActors.hel(level, false, Hf, flat(c.subtract(Hf)), ARRIVE + 40);
        HelActors.hold(hel[0], "hold");
        Tasks.later(4, () -> sigrid[0] = RigActor.spawn(level, sigAt, yawOf(toHel), new RigActor.Look("/assets/rpg/textures/entity/god/sigrid.png", true, null, null, null)));
        // 밤 하늘 · 둘레의 영혼
        Double sky = enc.def.numOrNull("sky");
        for (int t = 0; t <= ARRIVE; t += 2) {
            int tt = t;
            Tasks.later(t, () -> {
                if (sky != null) for (ServerPlayer p : who) if (!p.isRemoved()) BossSky.show(p, sky.longValue());
                if (tt % 6 == 0 && hel[0] != null && hel[0].alive()) HelActors.realAura(level, hel[0].pos());
            });
        }
        // 1 낮은 울림 (합창 대신 — 깊은 종 · 영혼의 바람)
        Tasks.later(6, () -> {
            play(level, "block.beacon.ambient", riftMid, 0.9, 0.5);
            play(level, "ambient.soul_sand_valley.mood", Hf, 0.9, 0.7);
        });
        Tasks.later(70, () -> play(level, "block.bell.resonate", Hf, 0.7, 0.5));
        // 2 헬이 너를 봄 (고개 · 손을 풂)
        Tasks.later(150, () -> HelActors.anim(hel[0], "hold_rec"));
        // 3 시그리드가 얼음빛 칼을 뽑음 · 헬이 손을 내리침 → 바닥에서 망자의 손들이 솟음
        Tasks.later(286, () -> {
            if (sigrid[0] == null) return;
            sigrid[0].holdMain(ICE_SWORD);
            sigrid[0].play("guard", 1F);
            play(level, "item.trident.return", sigAt, 0.8, 1.4);
            RuneKit.novaRing(level, sigAt.add(0, 1.2, 0), 0.3, 2, ICE, LIGHT, Opt.of("life", 0.5, "alpha", 0.9));
        });
        Tasks.later(330, () -> HelActors.hold(hel[0], "hands_ready"));
        Tasks.later(352, () -> {
            HelActors.hold(hel[0], "hands");
            play(level, "entity.evoker_fangs.attack", Hf, 0.9, 0.7);
            play(level, "entity.warden.emerge", Hf, 0.5, 1.2);
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI * 2 / 8 + random() * 0.3;
                double r = 7 + random() * 7;
                Vec3 at = c.add(Math.cos(a) * r, 0, Math.sin(a) * r);
                if (lead != null && at.distanceTo(L) < 3) continue;
                int delay = i * 2;
                Tasks.later(delay, () -> {
                    RuneMob h = HelActors.hand(level, at, flat(c.subtract(at)), 0.9 + random() * 0.5, 160);
                    if (h != null) hands.add(h);
                });
            }
            for (ServerPlayer p : who) if (!p.isRemoved()) SkillFx.playFor(p, "entity.warden.heartbeat", 0.9, 0.8);
        });
        // 4 안개 걸음 — 헬이 틈 앞에서 흩어져 싸움 원 가운데에 (보스) 나타남
        Tasks.later(378, () -> {
            if (hel[0] != null && hel[0].alive()) {
                HelActors.anim(hel[0], "vanish");
                level.sendParticles(ParticleTypes.CLOUD, Hf.x, Hf.y + 1.5, Hf.z, 40, 1.0, 1.2, 1.0, 0.02);
                level.sendParticles(ParticleTypes.SCULK_SOUL, Hf.x, Hf.y + 2, Hf.z, 20, 0.8, 1.6, 0.8, 0.02);
                play(level, "entity.illusioner.mirror_move", Hf, 0.7, 0.8);
            }
        });
        Tasks.later(386, () -> {
            if (hel[0] != null) hel[0].discard();
            level.sendParticles(ParticleTypes.CLOUD, bossAt.x, bossAt.y + 0.6, bossAt.z, 40, 1.2, 0.4, 1.2, 0.02);
        });
        // 싸움 시작: 보이게 · 무적 풂 · 손들은 가라앉음 · 헬은 그대로 둠 (HelRift 는 싸움이 끝나면 다시 세움)
        enc.api.cast(enc, "story_arrive", ARRIVE, step(ARRIVE - 12, (x, n) -> {
            if (BossHel.ok(x.boss)) x.boss.setInvisible(false);
            x.api.anim(x, "appear", null, BossHel.ATK, "0");
        }), step(ARRIVE - 2, (x, n) -> {
            x.immune = false;
            BossKit.hintSay(x, "§3[이야기] §f헬과의 싸움 §7— 바닥의 §b영혼 빛 예고§7를 보고 피하세요");
        }));
        Tasks.later(ARRIVE + 4, () -> {
            for (RuneMob h : hands) HelActors.sink(level, h, 12);
            if (sigrid[0] != null) sigrid[0].remove();
            HelRift.release();
        });
        // 카메라 (컷 셋)
        Vec3 face = Hf.add(0, HelActors.HEAD, 0);
        Vec3 fHel = flat(c.subtract(Hf));
        List<Cutscene.Shot> shots = List.of(
                // 1 신전 안 — 원 남쪽에서 틈과 헬 쪽으로 천천히 (헬이 틈을 등지고 섬 · 솟은 손들이 틈을 붙잡음)
                new Cutscene.Shot(c.add(fHel.scale(-14)).add(0, 3.4, 0).add(0, 0, 0), c.add(fHel.scale(-4)).add(0, 4.6, 0), riftMid.add(0, -1.5, 0), face.add(0, 0.6, 0), 140),
                // 2 헬의 얼굴 (검보라 빛도 무늬도 없음) — 앞 조금 아래에서
                new Cutscene.Shot(Hf.add(fHel.scale(3.4)).add(side.scale(0.6)).add(0, HelActors.HEAD - 0.3, 0), Hf.add(fHel.scale(2.6)).add(side.scale(0.4)).add(0, HelActors.HEAD - 0.1, 0),
                        face, face, 140),
                // 3 너와 시그리드 (뒤 옆 낮게) — 칼을 뽑음 · 저 멀리 헬이 손을 내리치고 바닥에서 손들이 솟음
                new Cutscene.Shot(L.add(toHel.scale(-3.6)).add(side.scale(-1.4)).add(0, 1.9, 0), L.add(toHel.scale(-4.4)).add(side.scale(-1.8)).add(0, 2.4, 0),
                        sigAt.add(0, 1.3, 0), Hf.add(0, 2.6, 0), ARRIVE - 280));
        List<Cutscene.Line> lines = List.of(
                new Cutscene.Line(26, 130, null, "그리고 죽음의 여왕이 틈을 열리라"),
                new Cutscene.Line(156, 276, "헬", "공허의 냄새… 그리고 하늘 너머 것들의 냄새까지. 너는 대체 뭐냐."),
                new Cutscene.Line(290, 340, "시그리드", "할아버지를 그렇게 만든 것도 너야?"),
                new Cutscene.Line(344, 392, "헬", "…"));
        Cutscene.playWithSelf(level, who, shots, lines, null);
        KnightPass.ground(who, c, (int) enc.def.obj("arena").numOr("radius", 24), ARRIVE);
    }

    // ------------------------------------------------------------ 체력 절반

    /** BossHel.afterHurt: 체력이 phase2.at 아래 → 처치로 침 (Bosses — 보상 · 퀘스트 셈) → dying 에서 「두 헬」 */
    static void end(Bosses.Unit u, ServerPlayer p) {
        BossHel.M m = BossHel.mem(u);
        if (m == null || m.awakenPending || m.phase2) return;
        m.awakenPending = true;
        u.cast = null;
        Bosses.unitDied(u.enc, u, p);
    }

    // ------------------------------------------------------------ 「두 헬」

    /** BossHel.dying (이야기 갈래): 같은 자리 · 같은 쪽을 보는 헬 배우로 바꾸고 연출 */
    static void twoHels(Bosses.Enc enc, BossHel.M m) {
        ServerLevel level = enc.dim;
        twoHels++;
        Vec3 c = enc.center;
        List<ServerPlayer> who = new ArrayList<>(fighters(enc));
        if (who.isEmpty()) who.addAll(BossKit.audience(enc));
        ServerPlayer lead = leadOf(enc, who);
        Vec3 B = new Vec3(m.body.x, c.y, m.body.z);
        Vec3 L = lead != null ? new Vec3(lead.getX(), c.y, lead.getZ()) : B.add(BossHel.dirOf(m.body.yaw).scale(6));
        // 맞붙은 자리: 헬과 그 사람이 6칸 안팎 (너무 멀면 헬을 그 사람 쪽으로 당김)
        Vec3 d = flat(L.subtract(B));
        double gap = Math.hypot(L.x - B.x, L.z - B.z);
        if (gap > 8) B = L.subtract(d.scale(6.5));
        Vec3 fHel = d;
        Vec3 side = new Vec3(-d.z, 0, d.x);
        // 두 번째 헬: 너희 뒤 (그 사람 뒤 · 옆으로 비껴) — 원 안
        Vec3 P0 = L.add(d.scale(8.5)).add(side.scale(3.0));
        Vec3 off = P0.subtract(c);
        double rr = Math.hypot(off.x, off.z);
        double R = enc.def.obj("arena").numOr("radius", 24) - 3;
        Vec3 P = rr > R ? new Vec3(c.x + off.x / rr * R, c.y, c.z + off.z / rr * R) : new Vec3(P0.x, c.y, P0.z);
        Vec3 fPh = flat(lerpV(B, L, 0.5).subtract(P));
        Vec3 hand = HelActors.reachHand(P, fPh);
        Vec3 rift = hand.add(fPh.scale(1.4)).add(0, -0.3, 0);
        Vec3 Bf = B;
        HelRift.borrow();
        RuneMob[] hel = new RuneMob[1];
        RuneMob[] ph = new RuneMob[1];
        List<RuneMob> hands = new ArrayList<>();
        hel[0] = HelActors.hel(level, false, Bf, fHel, TWO + 200);
        HelActors.hold(hel[0], "claw_ready");
        // 연출 동안 다치지 않게 · 땅에 세움
        for (ServerPlayer p : who) {
            if (p.isRemoved()) continue;
            p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, TWO + 40, 9, false, false));
        }
        KnightPass.ground(who, c, (int) enc.def.obj("arena").numOr("radius", 24), TWO);
        Double sky = enc.def.numOrNull("sky");
        for (int t = 0; t <= TWO + 10; t += 2) {
            int tt = t;
            Tasks.later(t, () -> {
                if (sky != null) for (ServerPlayer p : who) if (!p.isRemoved()) BossSky.show(p, sky.longValue());
                if (tt % 6 == 0 && hel[0] != null && hel[0].alive()) HelActors.realAura(level, hel[0].pos());
                if (tt % 4 == 0 && ph[0] != null && ph[0].alive()) HelActors.phantomAura(level, P, fPh);
            });
        }
        // 1 맞붙은 순간 — 뒤에서 찢어지는 소리 (6-2 와 같은 소리)
        if (lead != null) MotionSystem.story(lead, "guard", yawOf(d.scale(-1)), 0.8F);
        Tasks.later(40, () -> {
            play(level, "entity.warden.sonic_charge", P, 1.2, 1.2);
            play(level, "block.glass.break", P, 0.6, 0.8);
        });
        // 2 두 번째 헬이 나타나 손을 뻗어 틈을 엶 (흔적 둘)
        Tasks.later(118, () -> {
            ph[0] = HelActors.hel(level, true, P, fPh, TWO);
            HelActors.anim(ph[0], "appear");
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, P.x, P.y + 2.4, P.z, 60, 0.6, 1.6, 0.6, 0.05);
            play(level, "entity.illusioner.mirror_move", P, 0.8, 0.7);
        });
        Tasks.later(150, () -> HelActors.hold(ph[0], "reach"));
        for (int t = 160; t < 380; t += 5) Tasks.later(t, () -> SkillFx.fx(level, "rpg:ember", hand.add((random() - 0.5) * 0.3, (random() - 0.5) * 0.3, (random() - 0.5) * 0.3),
                Opt.of("size", 0.45, "life", 0.45, "speed", 0.25, "color", PINK, "alpha", 0.95)));
        Tasks.later(190, () -> {
            RuneKit.rfx2(level, "rift", rift, Opt.of("dir", new Vec3(0, 1, 0), "size", 1.6, "life", 9.5, "grow", 0.8, "alpha", 0.95, "fade", 0.25), PINK, LIGHT);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, rift.x, rift.y, rift.z, 50, 0.4, 0.8, 0.4, 0.2);
            play(level, "entity.warden.sonic_charge", rift, 1.0, 1.1);
            play(level, "entity.warden.nearby_closer", rift, 0.6, 0.8);
        });
        // 3 앞의 헬이 싸움을 멈추고 망자의 손들로 그 틈을 닫음
        Tasks.later(268, () -> HelActors.hold(hel[0], "close_ready"));
        Tasks.later(300, () -> {
            for (int i = 0; i < 4; i++) {
                double a = i * Math.PI / 2 + Math.PI / 4;
                Vec3 at = new Vec3(rift.x + Math.cos(a) * 1.6, c.y, rift.z + Math.sin(a) * 1.6);
                int ii = i;
                Tasks.later(ii * 3, () -> {
                    RuneMob h = HelActors.hand(level, at, flat(new Vec3(rift.x - at.x, 0, rift.z - at.z)), 1.25, TWO);
                    if (h != null) hands.add(h);
                });
            }
            play(level, "entity.evoker_fangs.attack", rift, 0.9, 0.7);
            play(level, "block.sculk.spread", rift, 1.0, 0.6);
        });
        Tasks.later(330, () -> {
            for (RuneMob h : hands) HelActors.handAnim(h, "grab");
            play(level, "block.gravel.break", rift, 0.8, 0.5);
        });
        Tasks.later(352, () -> {
            for (RuneMob h : hands) HelActors.handAnim(h, "hold");
            HelActors.hold(hel[0], "close");
        });
        // 4 둘을 한 화면에 — 음악이 멎음 (너는 막던 자세를 풂 — 연출이 걷기를 막아 제자리)
        // 6 헬은 두 번째 헬을 보지 않고 틈을 닫음 · 두 번째 헬은 검보라 연기로 흩어짐
        Tasks.later(628, () -> {
            RuneKit.rfx2(level, "rift", rift, Opt.of("dir", new Vec3(0, 1, 0), "size", 0.5, "life", 0.6, "grow", -0.6, "alpha", 0.95, "fade", 0.6), PINK, LIGHT);
            RuneKit.novaRing(level, rift, 0.6, 3, SOUL, PALE, Opt.of("life", 0.5));
            play(level, "block.respawn_anchor.deplete", rift, 0.8, 0.6);
        });
        Tasks.later(640, () -> {
            if (ph[0] != null && ph[0].alive()) HelActors.dissolve(level, ph[0], P, 12);
        });
        Tasks.later(650, () -> {
            for (RuneMob h : hands) HelActors.sink(level, h, 14);
            HelActors.hold(hel[0], "close_rec");
        });
        // 낮은 현악 대신 — 낮은 하프 몇 음
        int[] notes = {660, 676, 690};
        for (int i = 0; i < notes.length; i++) {
            float pitch = new float[] {0.6F, 0.71F, 0.53F}[i];
            Tasks.later(notes[i], () -> {
                for (ServerPlayer p : who) if (!p.isRemoved()) SkillFx.playFor(p, "block.note_block.harp", 0.8, pitch);
            });
        }
        // 7 검은 화면 · 예언의 마지막 줄
        Tasks.later(700, () -> {
            for (ServerPlayer p : who) if (!p.isRemoved()) p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 66, 0, false, false));
        });
        Tasks.later(728, () -> {
            for (ServerPlayer p : who) if (!p.isRemoved()) SkillFx.playFor(p, "block.glass.break", 0.8, 0.6);
        });
        // 끝: 헬은 틈 앞 제자리로 (HelRift 가 다시 세움) · 알림
        Tasks.later(TWO + 4, () -> {
            if (hel[0] != null) hel[0].discard();
            HelRift.release();
            for (ServerPlayer p : who) if (!p.isRemoved()) Notify.notify(p, "§6[메인] §f틈 앞의 헬과 이야기하자");
        });
        // 카메라
        Vec3 mid = lerpV(Bf, L, 0.5);
        Vec3 helFace = Bf.add(0, HelActors.HEAD, 0);
        Vec3 meFace = L.add(0, 1.6, 0);
        List<Cutscene.Shot> shots = List.of(
                // 1 싸움 한가운데 (옆 낮게 — 맞붙은 둘)
                new Cutscene.Shot(mid.add(side.scale(7.5)).add(0, 1.6, 0), mid.add(side.scale(6.5)).add(0, 2.0, 0), mid.add(0, 2.2, 0), mid.add(0, 2.4, 0), 120),
                // 2 뒤쪽 — 두 번째 헬 (손을 뻗어 틈을 엶 · 흔적 둘)
                new Cutscene.Shot(P.add(fPh.scale(7.0)).add(side.scale(2.5)).add(0, 3.0, 0), P.add(fPh.scale(5.2)).add(side.scale(1.8)).add(0, 3.6, 0), P.add(0, 3.6, 0),
                        hand.add(0, 0.3, 0), 140),
                // 3 앞쪽 — 앞의 헬이 싸움을 멈추고 손들로 틈을 닫음 (헬 어깨 너머로 틈)
                // (어깨 바로 뒤는 헬의 머리카락 · 어깨가 화면 반을 가림 — 뒤로 5 · 옆 3 에서 헬을 오른쪽 가장자리에)
                new Cutscene.Shot(Bf.add(fHel.scale(-5.0)).add(side.scale(-3.0)).add(0, 3.2, 0), Bf.add(fHel.scale(-4.4)).add(side.scale(-2.6)).add(0, 3.4, 0),
                        rift.add(0, 0.4, 0), rift, 120),
                // 4 둘을 한 화면에 (높이 · 멀리 — 여는 헬과 닫는 헬)
                new Cutscene.Shot(lerpV(Bf, P, 0.5).add(side.scale(-15)).add(0, 6.5, 0), lerpV(Bf, P, 0.5).add(side.scale(-13)).add(0, 6.0, 0), lerpV(Bf, P, 0.5).add(0, 2.6, 0),
                        lerpV(Bf, P, 0.5).add(0, 2.4, 0), 120),
                // 5 너 (앞 — 얼굴)
                new Cutscene.Shot(L.add(d.scale(-2.6)).add(side.scale(0.5)).add(0, 1.7, 0), L.add(d.scale(-2.1)).add(side.scale(0.4)).add(0, 1.65, 0), meFace, meFace, 100),
                // 6 헬 (앞 아래 — 두 번째 헬은 보지 않음)
                new Cutscene.Shot(Bf.add(fHel.scale(3.2)).add(side.scale(-0.8)).add(0, HelActors.HEAD - 0.4, 0), Bf.add(fHel.scale(2.7)).add(side.scale(-0.6)).add(0, HelActors.HEAD - 0.2, 0),
                        helFace, helFace, 100),
                // 7 검은 화면 (높이 올라 위를 봄 — 밤 하늘 · 눈이 멂: 가까운 헬 · 손이 화면 가장자리에 걸리지 않게)
                Cutscene.Shot.hold(mid.add(0, 14, 0), mid.add(0, 60, 0), TWO - 700));
        String me = lead != null ? lead.getName().getString() : "너";
        List<Cutscene.Line> lines = List.of(
                new Cutscene.Line(520, 596, me, "저건 네가 아니야."),
                new Cutscene.Line(612, 694, "헬", "…그래. 저건 아버지다."),
                new Cutscene.Line(702, 728, null, "그리고 죽음의 여왕이 틈을 §k열리라"),
                new Cutscene.Line(730, TWO, null, "그리고 죽음의 여왕이 틈을 붙잡으리라"));
        Cutscene.playWithSelf(level, who, shots, lines, null);
    }

    static Vec3 lerpV(Vec3 a, Vec3 b, double k) {
        return new Vec3(a.x + (b.x - a.x) * k, a.y + (b.y - a.y) * k, a.z + (b.z - a.z) * k);
    }
}
