package mmorpg.fabric.quest;

import mmorpg.fabric.boss.BossKit;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.rune.RuneMob;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.Tasks;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-20 7장 「망자의 여왕」 헬 배우 (사용자 카드 "환영도 헬 보스 모델로 (Recommended)" — tools/ch7_actors.py · tools/story_mobs_art.py):
 * 진짜 헬 (rpg:story_hel — 보스 헬과 같은 모델 · 텍스처) · 환영 헬 (rpg:story_hel_phantom — 같은 모델, 검보라 빛 테 · 뺨 · 손등의 금 같은 무늬) ·
 * 망자의 손 (rpg:story_dead_hand). 셋 다 rune.RuneMob (스스로 생각하지 않음 · 맞지 않음 · 저장하지 않음) — 연출 · 대균열 틈 (field.HelRift) 이 움직임.
 * 헬 둘은 보스 헬의 동작 (animation.rpg.boss.hel.* — tools/hel_anims.py: reach · hold · close_ready · close · bow · vanish · appear · roar …) 을 틂.
 */
public final class HelActors {
    private HelActors() {}

    public static final String REAL = "rpg:story_hel";
    public static final String PHANTOM = "rpg:story_hel_phantom";
    public static final String HAND = "rpg:story_dead_hand";
    static final String ANIM = "animation.rpg.boss.hel.";
    static final String HAND_ANIM = "animation.rpg.monster.story_dead_hand.";

    /** 크기 2 (보스 헬과 같음) 의 몸: 머리 가운데 높이 · 어깨 높이 · 오른 어깨 옆 거리 · 뻗은 팔 길이 (발 기준 칸 — 떠 있는 0.375 칸 포함) */
    public static final double HEAD = 4.8;
    public static final double SHOULDER = 4.05;
    public static final double SHOULDER_SIDE = 0.72;
    public static final double ARM = 2.0;

    public static final double[] VIOLET = {0.66, 0.34, 1.0};
    public static final double[] PINK = {1.0, 0.31, 0.85};
    public static final double[] LIGHT = {1.0, 0.86, 0.98};
    public static final double[] DEEP = {0.22, 0.1, 0.36};
    public static final double[] SOUL = {0.36, 0.9, 1.0};
    public static final double[] PALE = {0.88, 0.95, 1.0};
    public static final double[] BONE = {0.93, 0.9, 0.8};

    /** 헬 하나를 at (발) 에 face 쪽을 보게 세움 (phantom = 환영) — life 틱 뒤 스스로 사라짐. 못 세우면 null */
    public static RuneMob hel(ServerLevel level, boolean phantom, Vec3 at, Vec3 face, int life) {
        return RuneMob.spawn(phantom ? PHANTOM : REAL, level, at, face, life, 1, true);
    }

    /** 헬의 동작 (끝나면 늘 트는 동작으로) */
    public static void anim(RuneMob m, String name) {
        if (m != null && m.alive()) m.play(ANIM + name);
    }

    /** 헬의 동작 · 끝 자세를 다음 동작까지 */
    public static void hold(RuneMob m, String name) {
        if (m != null && m.alive()) m.holdFull(ANIM + name);
    }

    /** 오른쪽 (보는 쪽 fwd 의 오른쪽 — 수평) */
    public static Vec3 rightOf(Vec3 fwd) {
        Vec3 f = new Vec3(fwd.x, 0, fwd.z).normalize();
        return new Vec3(-f.z, 0, f.x);
    }

    /** reach 자세의 뻗은 오른손 끝 (발 feet · 보는 쪽 fwd) */
    public static Vec3 reachHand(Vec3 feet, Vec3 fwd) {
        Vec3 f = new Vec3(fwd.x, 0, fwd.z).normalize();
        return feet.add(f.scale(ARM + 0.3)).add(rightOf(f).scale(SHOULDER_SIDE * 0.75)).add(0, SHOULDER - 0.15, 0);
    }

    /** 환영의 흔적 1 — 몸 윤곽을 따라 번지는 검보라 빛 (한 번 — 부른 쪽이 몇 틱마다) */
    public static void phantomAura(ServerLevel level, Vec3 feet, Vec3 fwd) {
        Vec3 r = rightOf(fwd);
        for (int i = 0; i < 3; i++) {
            double h = 0.3 + BossKit.random() * 4.6;
            double w = h > 3.6 ? 0.55 : 0.75 + (3.6 - h) * 0.12;
            Vec3 q = feet.add(r.scale((BossKit.random() - 0.5) * 2 * w)).add(0, h, 0).add(new Vec3(fwd.x, 0, fwd.z).normalize().scale((BossKit.random() - 0.5) * 0.7));
            SkillFx.fx(level, "rpg:ember", q, Opt.of("size", 0.5, "life", 0.7, "speed", 0.35, "color", BossKit.random() < 0.3 ? PINK : VIOLET, "alpha", 0.9));
        }
        if (BossKit.random() < 0.4) level.sendParticles(ParticleTypes.REVERSE_PORTAL, feet.x, feet.y + 2.4, feet.z, 3, 0.5, 1.4, 0.5, 0.01);
    }

    /** 진짜 헬의 둘레 (보스 헬과 같은 영혼 · 흰 재 — 한 번) */
    public static void realAura(ServerLevel level, Vec3 feet) {
        level.sendParticles(ParticleTypes.SCULK_SOUL, feet.x, feet.y + 2.4, feet.z, 1, 0.6, 1.2, 0.6, 0.01);
        level.sendParticles(ParticleTypes.WHITE_ASH, feet.x, feet.y + 0.4, feet.z, 5, 1.0, 0.2, 1.0, 0.01);
    }

    /** 환영이 검보라 연기로 흩어짐 (흔적 1 · 두 번째): 안개 걸음 동작 · 연기 · 거꾸로 이는 보라 가루 → after 틱 뒤 지움 */
    public static void dissolve(ServerLevel level, RuneMob m, Vec3 feet, int after) {
        if (m == null) return;
        anim(m, "vanish");
        for (int i = 0; i < 6; i++) {
            SkillFx.fx(level, "rpg:dust", feet.add((BossKit.random() - 0.5) * 1.6, 0.4 + i * 0.8, (BossKit.random() - 0.5) * 1.6),
                    Opt.of("size", 3.0, "life", 1.8, "color", DEEP, "alpha", 0.85));
        }
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, feet.x, feet.y + 2.2, feet.z, 90, 0.6, 1.6, 0.6, 0.06);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, feet.x, feet.y + 2, feet.z, 30, 0.6, 1.4, 0.6, 0.02);
        level.sendParticles(ParticleTypes.SQUID_INK, feet.x, feet.y + 2.4, feet.z, 20, 0.5, 1.2, 0.5, 0.02);
        RuneKit.novaRing(level, feet, 0.6, 5, VIOLET, LIGHT, Opt.of("life", 0.6, "alpha", 0.8));
        BossKit.play(level, "entity.illusioner.mirror_move", feet, 0.8, 0.9);
        Tasks.later(Math.max(1, after), m::discard);
    }

    /** 망자의 손 하나를 땅 at 에서 솟게 (face = 손바닥 쪽 · scale 배 · life 틱) — 솟는 동작 · 영혼 · 뼈 가시. 못 세우면 null */
    public static RuneMob hand(ServerLevel level, Vec3 at, Vec3 face, double scale, int life) {
        RuneMob m = RuneMob.spawn(HAND, level, at, face, life, scale, true);
        if (m == null) return null;
        m.play(HAND_ANIM + "rise");
        level.sendParticles(ParticleTypes.SCULK_SOUL, at.x, at.y + 0.3, at.z, (int) (6 + 4 * scale), 0.4 * scale, 0.1, 0.4 * scale, 0.02);
        level.sendParticles(ParticleTypes.SOUL, at.x, at.y + 0.2, at.z, (int) (4 + 3 * scale), 0.5 * scale, 0.1, 0.5 * scale, 0.02);
        SkillFx.fx(level, "rpg:shock_ring", at.add(0, 0.08, 0), Opt.of("dir", Vec3.ZERO, "size", 1.2 * scale, "life", 0.5, "color", SOUL, "alpha", 0.8));
        return m;
    }

    /** 망자의 손 동작 (rise · spread · grab · hold · brace · release · sink) */
    public static void handAnim(RuneMob m, String name) {
        // 2026-12-20 끝 자세를 다음 동작까지 (holdFull): 이어 도는 동작 (hold · brace · edge — 식만 있고 키 없음 = 길이 0) 을 play 로 틀면 바로 "끝남" 으로
        // 늘 트는 동작 (곧게 선 idle) 으로 돌아가, 틈의 거대한 손이 기둥처럼 곧게 서 있었음 (사진첩 fr_19) · 움켜쥔 손 (grab) 도 0.2초 뒤 풀렸음
        if (m != null && m.alive()) m.holdFull(HAND_ANIM + name);
    }

    /** 망자의 손이 가라앉아 사라짐 (after 틱 뒤 지움) */
    public static void sink(ServerLevel level, RuneMob m, int after) {
        if (m == null || !m.alive()) return;
        handAnim(m, "sink");
        Vec3 at = m.pos();
        level.sendParticles(ParticleTypes.SCULK_SOUL, at.x, at.y + 0.3, at.z, 6, 0.4, 0.1, 0.4, 0.02);
        Tasks.later(Math.max(1, after), m::discard);
    }
}
