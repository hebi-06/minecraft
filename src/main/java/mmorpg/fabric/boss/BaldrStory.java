package mmorpg.fabric.boss;

import static mmorpg.fabric.boss.BossKit.play;
import static mmorpg.fabric.boss.BossLoki.ahead;
import static mmorpg.fabric.boss.BossLoki.ok;
import static mmorpg.fabric.boss.BossLoki.up;

import java.util.ArrayList;
import java.util.List;
import mmorpg.fabric.FxDisplays;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.boss.BossBaldr.M;
import mmorpg.fabric.quest.HelActors;
import mmorpg.fabric.rune.RuneMob;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.vanilla.Cutscene;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2027-01-01 발드르 레이드의 이야기 (사용자 지침 "스토리에서 스토리 3인칭 연출이나 전투 연출을 넣으면 좋겠음" · claude/baldr-raid.md):
 * <ul>
 * <li>「헬의 부탁」 (전당에 처음 온 사람 한 번 — {@link #arrived}): 빛이 꺼진 전당을 훑고, 곁에 선 헬이 부탁함 — 공허가 그 아이의 죽음을 먹어 버려 끝나지 못한다</li>
 * <li>「새벽」 (마지막 일격 — {@link #finale}): 체력 1 에서 멈추고 무릎을 꿇음 · 후광이 떨어짐 → 헬이 걸어와 가슴의 가지를 뽑음 → 몸에서 공허가 벗겨져 흰 돌 · 금빛이 돌아옴 →
 *     해 문의 꺼진 해 앞으로 새 해가 떠올라 고리를 채움 → 빛으로 흩어짐 → 처치 (보상)</li>
 * </ul>
 */
public final class BaldrStory {
    private BaldrStory() {}

    /** 「새벽」 길이 · 「헬의 부탁」 길이 (틱) */
    public static final int FINALE = 400;
    public static final int ASK = 300;
    static final String SEEN = "rpg.baldr_ask";
    /** 시험 · 영상: 튼 수 */
    public static int finales;
    public static int asks;

    static List<ServerPlayer> who(Bosses.Enc enc) {
        List<ServerPlayer> w = new ArrayList<>(BossKit.fighters(enc));
        if (w.isEmpty()) w.addAll(BossKit.audience(enc));
        return w;
    }

    // ------------------------------------------------------------ 헬의 부탁 (처음 도착)

    static void arrived(ServerPlayer p, Arena.Altar a) {
        if (Bosses.encounterAt(a) != null || p.entityTags().contains(SEEN)) return;
        Tasks.later(12, () -> {
            if (p.isRemoved() || LokiStage.stageOf(p) != a || Cutscene.watching(p) || Bosses.encounterAt(a) != null) return;
            p.addTag(SEEN);
            ask(p, a);
        });
    }

    /** 「헬의 부탁」 (영상도 씀). 튼 틱 수 */
    public static int ask(ServerPlayer p, Arena.Altar a) {
        ServerLevel level = Arena.levelOf(a);
        if (level == null) return 0;
        asks++;
        Vec3 c = Arena.arenaCenter(a);
        Vec3 land = LokiStage.arrival(a);
        Vec3 helAt = land.add(3.4, 0, -7);
        RuneMob hel = HelActors.hel(level, false, helAt, new Vec3(0, 0, -1), ASK + 60);
        HelActors.hold(hel, "hold");
        for (int t = 0; t < ASK; t += 6) {
            Tasks.later(t, () -> {
                if (hel != null && hel.alive()) HelActors.realAura(level, hel.pos());
            });
        }
        // 헬이 이쪽을 돌아봄
        Tasks.later(196, () -> {
            if (hel != null && hel.alive()) hel.face(new Vec3(-0.25, 0, 1));
        });
        Tasks.later(ASK + 10, () -> {
            if (hel == null || !hel.alive()) return;
            HelActors.anim(hel, "vanish");
            level.sendParticles(ParticleTypes.SCULK_SOUL, helAt.x, helAt.y + 2, helAt.z, 24, 0.5, 1.4, 0.5, 0.02);
            Tasks.later(12, hel::discard);
        });
        SkillFx.playFor(p, "block.beacon.ambient", 0.5, 1);
        Vec3 face = helAt.add(0, HelActors.HEAD, 0);
        List<Cutscene.Shot> shots = List.of(
                // 1 전당을 위에서 훑으며 해 문으로
                new Cutscene.Shot(c.add(20, 36, 36), c.add(6, 15, 37), c.add(0, 0, -6), c.add(0, 15, -38), 104),
                // 2 공허가 먹은 쪽 (북동) 의 부서진 기둥 · 떠 있는 덩어리
                new Cutscene.Shot(c.add(4, 7, 14), c.add(12, 6, 6), c.add(38, 10, -12), c.add(42, 13, -20), 84),
                // 3 돌아보는 헬
                new Cutscene.Shot(helAt.add(-2.2, 4.4, 4.6), helAt.add(-1.6, 4.5, 3.8), face.add(0, -0.3, 0), face.add(0, -0.1, 0), ASK - 188));
        List<Cutscene.Line> lines = List.of(
                new Cutscene.Line(14, 98, "헬", "발드르다. 한때 모두가 사랑한 빛이었지."),
                new Cutscene.Line(106, 186, "헬", "공허가 그 아이의 죽음을 먹어 버렸다. 그래서 끝나지 못한다."),
                new Cutscene.Line(200, ASK - 8, "헬", "가슴의 겨우살이 가지만이 그 아이에게 닿는다. …죽음을 돌려줘라."));
        Cutscene.playWithSelf(level, List.of(p), shots, lines, null);
        return ASK;
    }

    // ------------------------------------------------------------ 새벽 (마지막 일격)

    public static void finale(Bosses.Unit u, ServerPlayer last) {
        M m = BossBaldr.mem(u);
        if (m == null || m.ending) return;
        m.ending = true;
        finales++;
        Bosses.Enc enc = u.enc;
        ServerLevel level = enc.dim;
        BossBaldr.clearAll(u);
        u.cast = null;
        m.staggerUntil = 0;
        m.kneeling = false;
        m.shieldUntil = 0;
        // 체력 1 · 무적은 다음 틱부터 (이 공격의 피해 숫자는 그대로 보이게)
        Tasks.later(1, () -> {
            if (ok(u.boss)) u.boss.setHealth(1F);
            u.immune = true;
        });
        // 가운데에서 남쪽 (들어온 쪽) 을 보게 — 등 뒤의 해 문으로 해가 떠오름
        Vec3 c = enc.center;
        Vec3 dir = new Vec3(0, 0, 1);
        Vec3 side = new Vec3(1, 0, 0);
        BossBaldr.setBody(u, c.x, c.z, Math.PI / 2);
        Vec3 f = BossBaldr.feetOf(u);
        u.api.anim(u, "die", null, BossBaldr.ATK, "0");
        play(level, "entity.iron_golem.death", f, 0.5, 2);
        play(level, "block.beacon.deactivate", f, 0.5, 2);
        Tasks.later(18, () -> {
            Chunky.wave(level, up(f, 0.1), 4, 18, 14, true);
            Chunky.debris(level, ahead(f, dir, 5), 18, 8, Chunky.deep(), Chunky.night(), Chunky.white());
            play(level, "block.anvil.land", f, 0.5, 2);
        });
        // 헬이 걸어옴 (발 앞 8칸까지) → 손을 뻗어 가지를 뽑음 (140)
        Vec3 from = ahead(f, dir, 25).add(side.scale(-9));
        Vec3 meet = ahead(f, dir, 11.5);
        m.hel = HelActors.hel(level, false, from, dir.scale(-1), FINALE + 40);
        HelActors.anim(m.hel, "hold_rec");
        Tasks.later(30, () -> {
            if (alive(m)) m.hel.moveTo(meet, 84, 0, RuneMob.SMOOTH, false);
        });
        Vec3 heart = ahead(up(f, 8.4), dir, 4.6);
        Tasks.later(118, () -> {
            if (alive(m)) {
                m.hel.face(dir.scale(-1));
                HelActors.hold(m.hel, "reach");
            }
            play(level, "block.amethyst_block.resonate", meet, 0.6, 2);
        });
        // 가지가 천천히 빠져나와 헬의 손 위로
        Tasks.later(138, () -> {
            u.api.anim(u, "freed", null, "rpg_freed", "0"); // 모델의 가지가 사라지고 (그림 가지로) · 38틱 뒤 떨어진 후광이 도로 모임
            m.branch = LokiActs.group(level, heart, Math.PI / 2, 0.55, BaldrActs.branchParts(), FINALE - 150);
            Vec3 hand = meet.add(0, 6.6, 0);
            Tasks.later(1, () -> LokiActs.glide(m.branch, hand, 34));
            level.sendParticles(ParticleTypes.END_ROD, heart.x, heart.y, heart.z, 40, 0.6, 0.6, 0.6, 0.06);
            play(level, "item.trident.return", heart, 0.6, 2);
        });
        // 공허가 벗겨짐: 처음 텍스처 (흰 돌 · 금) · 보라 파편이 날아감
        Tasks.later(176, () -> {
            m.phase = 1;
            if (ok(u.boss)) u.boss.setProp("rpg:phase", 0);
            m.body.phaseSent = 0;
            for (int i = 0; i < 3; i++) {
                int k = i;
                Tasks.later(i * 4, () -> Chunky.debris(level, up(f, 6 + k * 5), 16, 11, Chunky.night(), Chunky.dark(), Chunky.nightRim()));
            }
            Chunky.wave(level, up(f, 0.2), 4, 30, 18, false);
            play(level, "block.glass.break", f, 0.6, 2);
            play(level, "block.beacon.activate", f, 0.9, 2);
            for (ServerPlayer p : who(enc)) SkillFx.playFor(p, "block.bell.resonate", 1.2, 1);
        });
        // 해가 떠오름 (해 문의 고리 안 — 네모난 해 셋 겹) · 햇살 줄기
        Tasks.later(196, () -> sunrise(m, level, c));
        // 빛으로 흩어짐 (316)
        Tasks.later(316, () -> {
            for (int t = 0; t < 44; t += 4) {
                int k = t;
                Tasks.later(t, () -> {
                    Chunky.debris(level, up(ahead(f, dir, 2), 2 + k * 0.3), 7, 10, Chunky.gold(), Chunky.white(), Chunky.goldRim());
                    level.sendParticles(ParticleTypes.END_ROD, f.x, f.y + 8, f.z, 24, 3.5, 5, 3.5, 0.06);
                });
            }
            play(level, "block.amethyst_block.chime", f, 0.5, 2);
            play(level, "block.beacon.power_select", f, 1.4, 1.5);
        });
        Tasks.later(338, () -> {
            if (ok(u.boss)) u.boss.setInvisible(true);
        });
        int[] notes = {200, 222, 244, 272, 300, 330};
        float[] pitch = {0.6F, 0.75F, 0.9F, 1.0F, 1.2F, 1.5F};
        for (int i = 0; i < notes.length; i++) {
            float pp = pitch[i];
            Tasks.later(notes[i], () -> {
                for (ServerPlayer p : who(enc)) SkillFx.playFor(p, "block.note_block.harp", pp, 0.9);
            });
        }
        Tasks.later(FINALE - 4, () -> {
            if (enc.alive && "fight".equals(enc.state)) Bosses.unitDied(enc, enc, last);
        });
        // 카메라
        Vec3 helFace = meet.add(0, HelActors.HEAD, 0);
        Vec3 head = ahead(up(f, 12), dir, 8.5);
        List<Cutscene.Shot> shots = List.of(
                // 1 무너지는 발드르 (앞 옆 멀리서 낮게)
                new Cutscene.Shot(ahead(f, dir, 30).add(side.scale(15)).add(0, 5, 0), ahead(f, dir, 26).add(side.scale(13)).add(0, 6, 0), up(f, 12), up(f, 8), 60),
                // 2 걸어오는 헬의 등 너머 (거대한 몸이 앞에)
                new Cutscene.Shot(from.add(dir.scale(6)).add(side.scale(1.0)).add(0, 3.6, 0), meet.add(dir.scale(9)).add(side.scale(2.8)).add(0, 4.0, 0), up(f, 8), up(f, 9), 66),
                // 3 두 팔 사이 정면 낮게: 헬의 머리 위로 가지가 뽑힘 (옆에서는 큰 팔이 가림 — CI 53128612641)
                new Cutscene.Shot(ahead(f, dir, 24).add(side.scale(-5)).add(0, 4.4, 0), ahead(f, dir, 21.5).add(side.scale(-4)).add(0, 5.0, 0), ahead(f, dir, 7).add(0, 7.2, 0),
                        ahead(f, dir, 7).add(0, 7.6, 0), 52),
                // 4 공허가 벗겨진 얼굴 (아래에서 올려다봄 · 천천히 물러남)
                new Cutscene.Shot(head.add(dir.scale(11)).add(side.scale(-6)).add(0, -7, 0), head.add(dir.scale(16)).add(side.scale(-9)).add(0, -8, 0), head.add(0, -1, 0), head.add(0, 1, 0), 60),
                // 5 해 문에 차오르는 해 (앞으로 떠오르며 — 남쪽 기둥 · 빛 문에 가리지 않게 z 41 까지만)
                new Cutscene.Shot(c.add(0, 8, 33), c.add(0, 25, 41), c.add(0, 11, -10), c.add(0, 19, -44), FINALE - 238));
        List<Cutscene.Line> lines = List.of(
                new Cutscene.Line(64, 122, "헬", "이제 됐다. 그 가지는 내가 뽑으마."),
                new Cutscene.Line(208, 262, "발드르", "…따뜻하군. 잊고 있었다."),
                new Cutscene.Line(284, FINALE - 30, "헬", "잘 자라, 발드르. 이번엔 깨지 않아도 된다."));
        Cutscene.playWithSelf(level, who(enc), shots, lines, null);
    }

    static boolean alive(M m) {
        return m.hel != null && m.hel.alive();
    }

    /** 해 문 고리의 가운데 높이 (ArenaThemes.sunGate) */
    static final double GATE_Y = 25.5;

    /** 해 문의 고리 안으로 떠오르는 네모난 해 (세 겹 — 꺼진 해 앞) · 전당으로 쏟아지는 햇살 줄기 */
    static void sunrise(M m, ServerLevel level, Vec3 c) {
        Vec3 at = c.add(0, 0, -44.6);
        int life = FINALE - 196 + 320;
        Quaternionf q = new Quaternionf().rotateZ(0.785F);
        // 한 변 · 두께 (고리 안쪽 반지름 16 — 마름모로 세운 한 변 19 는 반지름 13.4)
        double[][] size = {{12.6, 2.4}, {16, 1.6}, {19, 0.8}};
        for (int i = 0; i < 3; i++) {
            Display.BlockDisplay d = Chunky.put(level, at, i == 0 ? Chunky.white() : i == 1 ? Chunky.gold() : Chunky.goldRim(), new Vec3(0, -15, 0), size[i][0], size[i][0], size[i][1], q, life, 15);
            if (d == null) continue;
            d.setViewRange(6F);
            m.sun.add(d);
            Chunky.then(d, 1, Chunky.box(new Vec3(0, GATE_Y, 0), size[i][0], size[i][0], size[i][1], q), 110);
        }
        for (int i = 0; i < 7; i++) {
            int k = i;
            Tasks.later(24 + i * 8, () -> {
                double x = (k - 3) * 9.0;
                Vec3 a = c.add(x * 0.25, GATE_Y, -43);
                Vec3 z = c.add(x * 1.25, 0.3, 14 - Math.abs(k - 3) * 6);
                Chunky.Beam b = Chunky.beam(level, a, a.add(z.subtract(a).scale(0.1)), 0.06, false, life - 30 - k * 8);
                Tasks.later(1, () -> b.aim(a, z, 1.1, 14));
                m.rays.add(b);
            });
        }
        play(level, "block.beacon.activate", c, 0.5, 2);
    }

    static void end(M m) {
        if (m.hel != null && m.hel.alive()) {
            RuneMob h = m.hel;
            HelActors.anim(h, "vanish");
            Tasks.later(12, h::discard);
        }
        m.hel = null;
        LokiActs.Group b = m.branch;
        if (b != null) LokiActs.remove(b);
        m.branch = null;
        for (Chunky.Beam r : m.rays) r.remove();
        m.rays.clear();
        // 해는 보상을 받는 동안 (10초) 더 떠 있다가 사그라짐
        List<Display.BlockDisplay> sun = new ArrayList<>(m.sun);
        m.sun.clear();
        Tasks.later(200, () -> {
            for (Display.BlockDisplay d : sun) if (d != null && !d.isRemoved()) FxDisplays.move(d, Chunky.box(new Vec3(0, GATE_Y, 0), 0.05, 0.05, 0.05, new Quaternionf()), 40);
        });
        Tasks.later(244, () -> sun.forEach(FxDisplays::remove));
    }
}
