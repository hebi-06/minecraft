package mmorpg.fabric.boss;

import static mmorpg.fabric.boss.BossKit.play;

import java.util.ArrayList;
import java.util.List;
import mmorpg.core.Obj;
import mmorpg.fabric.FxDisplays;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.quest.HelActors;
import mmorpg.fabric.rune.RuneItems;
import mmorpg.fabric.rune.RuneMob;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.vanilla.Cutscene;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-27 8장 8-5 「아버지」 이야기 로키 (loki_story — claude/quest-story-ch8.md · 사용자 카드 "이야기 싸움 + 반복 레이드" · 결말 "흩어지며 「…헬.」"):
 * 레이드 로키와 같은 싸움 ({@link BossLoki} — extends loki) 을 약하게 · 협동 기믹 없이, 헬이 곁에서 함께 싸움.
 * <ul>
 * <li>헬 (배우 rpg:story_hel — 무대 가장자리): hel.every 틱마다 망자의 손으로 로키의 발밑을 붙잡음 (hel.hold 틱 멈칫 · 받는 피해 +hel.bonus)</li>
 * <li>로키의 큰 공격 (갈고리 손 · 뱀의 혀 · 큰 뱀) 이 헬 쪽을 향하면 로키가 멈칫 (공격이 끊기고 빈틈 hel.hesitate 틱) — 헬 곁에서 싸우면 유리</li>
 * <li>「멈칫」 (체력 절반 · 약 13초 · 흔들림 없음): 가면을 뜯어 부숨 → 공허의 손톱이 헬을 향해 → 헬은 피하지 않음 → 손톱이 한 뼘 앞에서 멈춤 →
 *     "아버지. 나다." → 비틀거리며 물러섬 → 2페이즈</li>
 * <li>「…헬.」 (쓰러질 피해를 받으면 — 체력 1 에서 멈추고 무적 · 약 32초): 깊이 고개를 숙인 로키 · 조명이 하나씩 꺼짐 → 헬이 걸어가 손을 뻗음 → "…헬." →
 *     분홍 빛으로 흩어짐 (die) → 룬돌 하나 → "…마지막까지 남은 게, 내 이름이었군." → 처치 (보상 · 퀘스트 셈 — storyEnd: 조용한 끝)</li>
 * </ul>
 */
public final class LokiStory {
    private LokiStory() {}

    /** 「멈칫」 · 「…헬.」 길이 (틱) */
    public static final int HALF = 270;
    public static final int FINALE = 640;
    static final double[] SOUL = HelActors.SOUL;
    /** 영상 · 시험: 튼 수 */
    public static int halves;
    public static int finales;

    /** 이야기 싸움의 상태: 헬 배우 · 다음 붙잡기 틱 · 「멈칫」 · 「…헬.」 을 틀었는지 · 헬이 서는 자리 */
    public static final class S {
        RuneMob hel;
        long nextHold;
        boolean halfway;
        boolean finale;
        Vec3 helAt;
        final List<RuneMob> hands = new ArrayList<>();
        Display.ItemDisplay stone;
    }

    public static boolean on(Bosses.Unit u) {
        return u != null && u.def != null && u.def.truthy("story") && u.def.objOrNull("hel") != null;
    }

    static Vec3 flat(Vec3 v) {
        double L = Math.hypot(v.x, v.z);
        return L < 1e-6 ? new Vec3(0, 0, 1) : new Vec3(v.x / L, 0, v.z / L);
    }

    static List<ServerPlayer> who(Bosses.Enc enc) {
        List<ServerPlayer> w = new ArrayList<>(BossKit.fighters(enc));
        if (w.isEmpty()) w.addAll(BossKit.audience(enc));
        return w;
    }

    // ------------------------------------------------------------ 시작 · 매 틱

    /** BossLoki.start (이야기 갈래): 헬을 무대 가장자리 (부른 사람 쪽) 에 세움 */
    static void start(Bosses.Enc enc, BossLoki.M m, long now) {
        S s = new S();
        m.story = s;
        Vec3 c = enc.center;
        Vec3 lead = enc.starter != null && !enc.starter.isRemoved() ? enc.starter.position() : c.add(0, 0, 10);
        Vec3 toLead = flat(lead.subtract(c));
        Vec3 side = new Vec3(-toLead.z, 0, toLead.x);
        double R = enc.def.obj("arena").num("radius");
        s.helAt = new Vec3(c.x + toLead.x * R * 0.55 + side.x * 4, c.y, c.z + toLead.z * R * 0.55 + side.z * 4);
        s.hel = HelActors.hel(enc.dim, false, s.helAt, flat(c.subtract(s.helAt)), 36000);
        HelActors.hold(s.hel, "hold");
        Obj H = enc.def.obj("hel");
        s.nextHold = now + BossLoki.ARRIVE + (long) H.num("first");
        BossKit.hintSay(enc, "§3[이야기] §f헬이 곁에서 함께 싸웁니다 — 망자의 손이 로키를 붙잡으면 몰아치세요. 로키는 헬을 해치지 못합니다");
    }

    static void tick(Bosses.Enc enc, BossLoki.M m, long now) {
        S s = m.story;
        if (s == null || s.hel == null) return;
        if (now % 6 == 0 && s.hel.alive()) HelActors.realAura(enc.dim, s.hel.pos());
        Obj H = enc.def.obj("hel");
        if (now >= s.nextHold && !BossLoki.busy(m) && enc.cast == null && !m.ending && !s.finale && now >= m.staggerUntil) {
            s.nextHold = now + (long) H.num("every");
            hold(enc, m, s, H);
        }
    }

    /** 헬이 망자의 손으로 로키의 발밑을 붙잡음 (멈칫 · 받는 피해 덤) */
    static void hold(Bosses.Enc enc, BossLoki.M m, S s, Obj H) {
        int hold = (int) H.num("hold");
        Vec3 f = BossLoki.feetOf(enc);
        HelActors.hold(s.hel, "hands");
        play(enc.dim, "entity.evoker.prepare_summon", s.hel.pos(), 0.9, 0.8);
        Tasks.later(10, () -> {
            if (!enc.alive) return;
            for (int i = 0; i < 4; i++) {
                double a = Math.PI * 2 * i / 4 + BossKit.random() * 0.4;
                Vec3 at = new Vec3(f.x + Math.cos(a) * 2.6, f.y, f.z + Math.sin(a) * 2.6);
                RuneMob h = HelActors.hand(enc.dim, at, flat(f.subtract(at)), 1.7, hold + 40);
                if (h == null) continue;
                s.hands.add(h);
                Tasks.later(6, () -> HelActors.handAnim(h, "grab"));
                Tasks.later(14, () -> HelActors.handAnim(h, "hold"));
                Tasks.later(Math.max(16, hold - 14), () -> HelActors.sink(enc.dim, h, 14));
            }
            enc.dim.sendParticles(ParticleTypes.SCULK_SOUL, f.x, f.y + 0.8, f.z, 30, 2.0, 0.5, 2.0, 0.02);
            play(enc.dim, "entity.evoker_fangs.attack", f, 0.7, 1);
            BossLoki.stagger(enc, hold, H.num("bonus"));
            BossKit.hintSay(enc, "§3[이야기] §f헬: §7\"붙잡았다. 지금이다.\"");
        });
        Tasks.later(hold + 14, () -> {
            if (s.hel != null && s.hel.alive()) HelActors.hold(s.hel, "hold");
        });
    }

    /** 로키의 큰 공격이 헬 쪽을 향하면 멈칫 (공격 대신 — true): cone &gt; 0 이면 부채꼴 (apex · dir · len · cone), 아니면 줄 (폭 width) */
    static boolean hesitates(Bosses.Unit u, Vec3 apex, Vec3 dir, double len, double cone, double width) {
        if (!on(u)) return false;
        BossLoki.M m = BossLoki.mem(u);
        S s = m == null ? null : m.story;
        if (s == null || s.hel == null || !s.hel.alive() || s.finale) return false;
        Vec3 h = s.hel.pos();
        boolean in = cone > 0 ? BossKit.inFan(h, apex, dir, len + 1, cone, 0.8) : BossKit.nearSegment(h, apex, BossLoki.ahead(apex, dir, len), width / 2 + 1.2);
        if (!in) return false;
        Obj H = u.def.obj("hel");
        BossLoki.mem(u).body.want = BossLoki.angOf(BossLoki.dirTo(apex, h));
        BossLoki.stagger(u, (int) H.num("hesitate"), H.num("bonus"));
        play(u.dim, "block.note_block.harp", h, 0.5, 0.8);
        for (ServerPlayer p : BossKit.fighters(u)) BossKit.hintFace(p, "§d로키가 헬 앞에서 멈칫했다", Opt.of("dist", 2.4, "up", 0.45));
        return true;
    }

    // ------------------------------------------------------------ 「멈칫」 (체력 절반)

    /** BossLoki.pick (이야기 · 체력 절반): 「멈칫」 연출 → 2페이즈 */
    static boolean halfway(Bosses.Unit u, long now) {
        BossLoki.M m = BossLoki.mem(u);
        S s = m.story;
        m.awakenPending = false;
        if (s == null || s.halfway) {
            BossLoki.awaken(u, now);
            return true;
        }
        s.halfway = true;
        halves++;
        Bosses.Enc enc = u.enc;
        ServerLevel level = enc.dim;
        u.cast = null;
        u.immune = true;
        m.ending = true;
        m.pools.clear();
        Vec3 c = enc.center;
        Vec3 L = BossLoki.feetOf(u);
        double H = BossLoki.heightOf(u);
        Vec3 helFront = L.add(flat(s.helAt.subtract(L)).scale(7.5));
        Vec3 toHel = flat(helFront.subtract(L));
        Vec3 side = new Vec3(-toHel.z, 0, toHel.x);
        BossLoki.setBody(u, L.x, L.z, BossLoki.angOf(toHel));
        // 0 가면을 뜯어 부숨 (awaken 4.2초)
        u.api.anim(u, "awaken", null, BossLoki.ATK, "0");
        play(level, "entity.ender_dragon.growl", L, 0.7, 1.2);
        Tasks.later(36, () -> {
            Vec3 head = L.add(0, H * 0.86, 0);
            play(level, "block.glass.break", head, 0.6, 1.5);
            level.sendParticles(BossLoki.PINK_DUST, head.x, head.y, head.z, 80, 1.5, 1.2, 1.5, 0);
        });
        // 헬이 로키 앞으로 (떠서)
        Tasks.later(60, () -> {
            if (s.hel != null && s.hel.alive()) {
                s.hel.moveTo(helFront, 40, 0, RuneMob.SMOOTH, false);
                HelActors.anim(s.hel, "hold_rec");
            }
        });
        // 1 손톱이 헬을 향해 (claw — 내리꽂기 직전에 멈칫으로)
        Tasks.later(100, () -> {
            if (s.hel != null && s.hel.alive()) s.hel.face(toHel.scale(-1));
            u.api.anim(u, "claw", null, BossLoki.ATK, "0");
            play(level, "entity.player.attack.sweep", L, 0.5, 0.7);
        });
        Tasks.later(127, () -> {
            u.api.anim(u, "stagger", null, BossLoki.ATK, "0");
            play(level, "block.note_block.harp", helFront, 0.5, 1);
            level.sendParticles(ParticleTypes.END_ROD, helFront.x, helFront.y + 4, helFront.z, 30, 0.6, 1.2, 0.6, 0.02);
        });
        Tasks.later(HALF - 30, () -> {
            if (s.hel != null && s.hel.alive()) s.hel.moveTo(s.helAt, 40, 0, RuneMob.SMOOTH, false);
        });
        enc.api.cast(enc, "story_half", HALF, Bosses.step(HALF - 6, (x, n) -> {
            x.immune = false;
            BossLoki.mem(x).ending = false;
            if (BossLoki.ok(x.boss)) x.boss.stopAnimation(BossLoki.ATK);
            BossLoki.phase2Now(x, Tasks.now());
            if (s.hel != null && s.hel.alive()) HelActors.hold(s.hel, "hold");
        }));
        // 카메라
        Vec3 head = L.add(0, H * 0.86, 0);
        Vec3 helFace = helFront.add(0, HelActors.HEAD, 0);
        List<Cutscene.Shot> shots = List.of(
                // 1 가면을 뜯는 로키 (앞 아래에서 올려다봄)
                new Cutscene.Shot(L.add(toHel.scale(14)).add(side.scale(4)).add(0, 3, 0), L.add(toHel.scale(12)).add(side.scale(3)).add(0, 5, 0), head.add(0, -2, 0), head, 96),
                // 2 손톱이 헬을 향함 (옆에서 둘을 한 화면에)
                new Cutscene.Shot(helFront.add(side.scale(16)).add(toHel.scale(-2)).add(0, 6, 0), helFront.add(side.scale(14)).add(toHel.scale(-3)).add(0, 7, 0),
                        L.add(toHel.scale(3)).add(0, H * 0.45, 0), helFront.add(0, 4, 0), 32),
                // 3 헬 (피하지 않고 올려다봄)
                new Cutscene.Shot(helFront.add(toHel.scale(3.4)).add(side.scale(0.8)).add(0, HelActors.HEAD - 0.4, 0), helFront.add(toHel.scale(2.8)).add(side.scale(0.6)).add(0,
                        HelActors.HEAD - 0.2, 0), helFace, helFace.add(toHel.scale(-1)).add(0, 0.4, 0), 40),
                // 4 손톱이 한 뼘 앞에서 멈춤 (헬 등 뒤 낮게 — 거대한 손이 위에서)
                new Cutscene.Shot(helFront.add(toHel.scale(4.5)).add(side.scale(-2)).add(0, 1.6, 0), helFront.add(toHel.scale(4.0)).add(side.scale(-1.8)).add(0, 1.8, 0),
                        helFront.add(toHel.scale(-3)).add(0, 7, 0), L.add(0, H * 0.5, 0), 44),
                // 5 로키의 지워진 얼굴 (높이)
                new Cutscene.Shot(head.add(toHel.scale(9)).add(side.scale(2.5)).add(0, -1, 0), head.add(toHel.scale(8)).add(side.scale(2)).add(0, -0.5, 0), head, head, 30),
                // 6 헬 — "아버지. 나다."
                new Cutscene.Shot(helFront.add(toHel.scale(-3.2)).add(side.scale(1.6)).add(0, HelActors.HEAD - 0.5, 0), helFront.add(toHel.scale(-2.8)).add(side.scale(1.3)).add(0,
                        HelActors.HEAD - 0.3, 0), helFace, helFace, HALF - 242));
        List<Cutscene.Line> lines = List.of(
                new Cutscene.Line(205, HALF - 4, "헬", "아버지. 나다."));
        Cutscene.playWithSelf(level, who(enc), shots, lines, null);
        return true;
    }

    // ------------------------------------------------------------ 「…헬.」 (쓰러질 때)

    /** BossLoki.hurt (이야기): 쓰러질 피해 → 체력 1 에서 멈추고 「…헬.」 (끝에 처치) — 아니면 null */
    static Bosses.Hurt hurt(Bosses.Unit u, ServerPlayer p, double amount) {
        if (!on(u) || !BossLoki.ok(u.boss)) return null;
        BossLoki.M m = BossLoki.mem(u);
        S s = m == null ? null : m.story;
        if (s == null) return null;
        if (s.finale) return Bosses.Hurt.of(0);
        double hp = u.boss.getHealth();
        if (hp - amount > 1) return null;
        finale(u, p);
        return Bosses.Hurt.of(Math.max(0, hp - 1));
    }

    static void finale(Bosses.Unit u, ServerPlayer last) {
        BossLoki.M m = BossLoki.mem(u);
        S s = m.story;
        s.finale = true;
        finales++;
        m.ending = true;
        Bosses.Enc enc = u.enc;
        ServerLevel level = enc.dim;
        BossLoki.clearAll(u);
        u.cast = null;
        m.staggerUntil = 0;
        // 체력 1 (막대가 거의 빈 채로) · 무적은 다음 틱부터 (이 공격의 피해 숫자는 그대로 보이게 — 엔진은 hurt 뒤 무적이면 숫자 대신 「무적」)
        Tasks.later(1, () -> {
            if (BossLoki.ok(u.boss)) u.boss.setHealth(1F);
            u.immune = true;
        });
        Vec3 L = BossLoki.feetOf(u);
        double H = BossLoki.heightOf(u);
        Vec3 c = enc.center;
        Vec3 helStart = s.hel != null && s.hel.alive() ? s.hel.pos() : s.helAt;
        Vec3 toHel = flat(helStart.subtract(L));
        Vec3 side = new Vec3(-toHel.z, 0, toHel.x);
        Vec3 meet = L.add(toHel.scale(6.0));
        BossLoki.setBody(u, L.x, L.z, BossLoki.angOf(toHel));
        // 0 깊이 고개를 숙임 (bow — 끝 자세 유지) · 조명이 하나씩 꺼짐
        u.api.anim(u, "bow", null, BossLoki.ATK, "0");
        for (int i = 0; i < 3; i++) {
            int t = 20 + i * 26;
            Tasks.later(t, () -> {
                play(level, "block.beacon.deactivate", c, 0.8 + 0.1 * BossKit.random(), 0.9);
                for (ServerPlayer p : who(enc)) SkillFx.playFor(p, "block.lever.click", 0.6, 1);
            });
        }
        // 1 헬이 등불을 내려놓고 걸어감
        Tasks.later(60, () -> {
            if (s.hel != null && s.hel.alive()) {
                HelActors.anim(s.hel, "hold_rec");
                s.hel.moveTo(meet, 110, 0, RuneMob.SMOOTH, false);
            }
        });
        // 2 헬이 손을 뻗음 (로키의 손톱 끝을 잡음)
        Tasks.later(180, () -> {
            if (s.hel != null && s.hel.alive()) {
                s.hel.face(toHel.scale(-1));
                HelActors.hold(s.hel, "reach");
            }
            play(level, "block.amethyst_block.resonate", meet, 0.6, 1);
        });
        // 3 "…헬." (300) · 4 흩어짐 (die — 380)
        Tasks.later(380 + 70, () -> {
            if (BossLoki.ok(u.boss)) u.boss.setInvisible(true);
        });
        Tasks.later(380, () -> {
            u.api.anim(u, "die", null, BossLoki.ATK, "0");
            play(level, "entity.illusioner.death", L, 0.7, 1.4);
            for (int t = 0; t < 72; t += 4) {
                Tasks.later(t, () -> {
                    level.sendParticles(BossLoki.PINK_DUST, L.x, L.y + H * 0.5, L.z, 40, 2.5, H * 0.3, 2.5, 0);
                    level.sendParticles(ParticleTypes.END_ROD, L.x, L.y + H * 0.5, L.z, 6, 2.0, H * 0.3, 2.0, 0.03);
                });
            }
            int[] notes = {20, 38, 54, 72};
            float[] pitch = {0.6F, 0.71F, 0.8F, 0.53F};
            for (int i = 0; i < notes.length; i++) {
                float pp = pitch[i];
                Tasks.later(notes[i], () -> {
                    for (ServerPlayer p : who(enc)) SkillFx.playFor(p, "block.note_block.harp", pp, 0.8);
                });
            }
        });
        // 5 룬돌 (무대 바닥)
        Tasks.later(460, () -> {
            ItemStack rune = RuneItems.stack("trick", "transcend");
            if (rune.isEmpty()) rune = new ItemStack(net.minecraft.world.item.Items.AMETHYST_SHARD);
            Vec3 at = L.add(toHel.scale(2.5)).add(0, 0.6, 0);
            s.stone = FxDisplays.item(level, at, rune, FxDisplays.of(Vec3.ZERO, new org.joml.Quaternionf().rotateY((float) BossKit.random() * 3F), 0.9), FINALE - 440,
                    FxDisplays.light(15, 15));
            BossLoki.nova(level, at.add(0, -0.5, 0), 2.2, BossLoki.PINK, BossLoki.LIGHT, 0.8);
            play(level, "block.amethyst_block.chime", at, 0.8, 1);
        });
        // 끝: 처치 (보상 · 퀘스트 셈 — 조용한 끝)
        Tasks.later(FINALE - 4, () -> {
            if (s.stone != null) FxDisplays.remove(s.stone);
            if (enc.alive && "fight".equals(enc.state)) Bosses.unitDied(enc, enc, last);
        });
        // 카메라
        Vec3 helFace = meet.add(0, HelActors.HEAD, 0);
        // 인사 (bow) 끝 자세의 얼굴: 키 비례 (모델 키 약 28칸 · 상자 22.4칸 기준 앞 6.5 · 높이 19)
        double kH = H / 22.4;
        Vec3 bowFace = L.add(toHel.scale(6.5 * kH)).add(0, 19 * kH, 0);
        List<Cutscene.Shot> shots = List.of(
                // 1 고개를 숙인 로키 · 조명이 꺼지는 무대 (멀리 · 객석 쪽에서)
                new Cutscene.Shot(c.add(toHel.scale(20)).add(side.scale(6)).add(0, 6, 0), c.add(toHel.scale(17)).add(side.scale(5)).add(0, 7, 0), L.add(0, H * 0.4, 0),
                        L.add(0, H * 0.35, 0), 70),
                // 2 헬이 걸어감 (헬 뒤를 따라)
                new Cutscene.Shot(helStart.add(toHel.scale(4)).add(side.scale(1.4)).add(0, 3.0, 0), meet.add(toHel.scale(5)).add(side.scale(1.4)).add(0, 3.6, 0),
                        L.add(0, H * 0.3, 0), L.add(0, H * 0.4, 0), 110),
                // 3 손을 뻗는 헬 · 숙인 로키 (둘을 한 화면에 — 멀리 옆에서: 로키 키 약 28칸 — 가까우면 팔만 보였음, CI 51975211486)
                new Cutscene.Shot(L.add(toHel.scale(8)).add(side.scale(22)).add(0, 8, 0), L.add(toHel.scale(7)).add(side.scale(20)).add(0, 9, 0), L.add(toHel.scale(4.5)).add(0, 8, 0),
                        L.add(toHel.scale(4.5)).add(0, 10, 0), 110),
                // 4 숙인 로키의 얼굴 (헬 쪽 아래에서 올려다봄) — "…헬.": 인사 끝 자세 (몸 10° · 가슴 46°) 의 얼굴은 발에서 앞으로 약 6.5칸 · 높이 약 19칸.
                // 예전 카메라 (높이 H × 0.55 · 앞 8칸) 는 숙인 몸 안에 들어가 화면이 까맸음
                new Cutscene.Shot(bowFace.add(toHel.scale(10)).add(side.scale(3.4)).add(0, -5.5, 0), bowFace.add(toHel.scale(8.6)).add(side.scale(2.6)).add(0, -4.6, 0), bowFace,
                        bowFace.add(0, -0.4, 0), 90),
                // 5 흩어지는 로키 · 마지막 빛 아래 헬 (멀리 · 느리게)
                new Cutscene.Shot(meet.add(toHel.scale(12)).add(side.scale(-4)).add(0, 4, 0), meet.add(toHel.scale(14)).add(side.scale(-5)).add(0, 6, 0), L.add(0, H * 0.4, 0),
                        meet.add(0, 3, 0), 80),
                // 6 무대 바닥의 룬돌
                new Cutscene.Shot(L.add(toHel.scale(5)).add(side.scale(1.2)).add(0, 1.6, 0), L.add(toHel.scale(4.4)).add(side.scale(1.0)).add(0, 1.3, 0), L.add(toHel.scale(2.5)).add(0, 0.6, 0),
                        L.add(toHel.scale(2.5)).add(0, 0.6, 0), 60),
                // 7 헬의 옆얼굴 (조금 앞 — 로키가 있던 쪽에서: 예전엔 등 뒤 3/4 라 뒷머리만 보였음)
                new Cutscene.Shot(helFace.add(side.scale(3.6)).add(toHel.scale(-1.6)).add(0, -0.2, 0), helFace.add(side.scale(3.1)).add(toHel.scale(-1.3)).add(0, -0.1, 0),
                        helFace.add(0, -0.3, 0), helFace.add(0, -0.2, 0), FINALE - 520));
        List<Cutscene.Line> lines = List.of(
                new Cutscene.Line(300, 372, "로키", "…헬."),
                new Cutscene.Line(540, FINALE - 6, "헬", "…마지막까지 남은 게, 내 이름이었군."));
        Cutscene.playWithSelf(level, who(enc), shots, lines, null);
    }

    // ------------------------------------------------------------ 끝

    static void end(Bosses.Enc enc, BossLoki.M m) {
        S s = m.story;
        if (s == null) return;
        if (s.hel != null && s.hel.alive()) {
            HelActors.anim(s.hel, "vanish");
            RuneMob h = s.hel;
            Tasks.later(12, h::discard);
        }
        for (RuneMob h : s.hands) if (h != null && h.alive()) h.discard();
        s.hands.clear();
        if (s.stone != null) FxDisplays.remove(s.stone);
    }
}
