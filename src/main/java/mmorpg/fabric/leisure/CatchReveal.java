package mmorpg.fabric.leisure;

import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ChunkAttachment;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import mmorpg.core.Leisure;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.vfx.Vfx;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2026-12-27 낚은 물고기 연출 (사용자 "시각적 효과를 중요시 여김"): 찌 자리에서 물보라와 함께 물고기 (아이템 그림 — 도트 2D) 가 빙글 돌며 포물선으로 튀어 올라 낚은 사람
 * 눈앞 (2.6칸) 에 멈춤 · 등급 색 테두리 빛 · 고귀부터 찌 자리에 등급 빛기둥 · 이름 · 크기 · 새 도감 · 신기록 · 완벽 글자 → 둥실 떠 있다가 가슴으로 빨려 들어감 (가방).
 * 로키 연어가 빠져나갈 때는 거꾸로 — 높이 튀어 물로 사라짐.
 */
public final class CatchReveal {
    private CatchReveal() {}

    static final int LEAP = 14, HOLD = 34, SUCK = 6;

    static double[] rgb(int c) {
        return new double[] {((c >> 16) & 255) / 255.0, ((c >> 8) & 255) / 255.0, (c & 255) / 255.0};
    }

    /** 낚은 사람 눈앞 (조금 아래) */
    static Vec3 front(ServerPlayer sp) {
        Vec3 look = sp.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        flat = flat.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : flat.normalize();
        // 2026-12-27 찌를 내려다보며 낚으면 (보통 15 ~ 30도) 눈높이에 띄운 물고기 · 이름이 화면 위로 잘렸음 — 보는 높이를 따라 내려 화면 가운데에
        // (발밑에 묻히지 않게 0.75 까지만)
        double pitch = Math.toRadians(Math.max(0, Math.min(60, sp.getXRot())));
        double drop = Math.min(0.75, 2.6 * Math.tan(pitch));
        return sp.getEyePosition().add(flat.scale(2.6)).add(0, -0.25 - drop, 0);
    }

    static Quaternionf facing(Vec3 from, Vec3 to, double spinDeg) {
        double dx = to.x - from.x, dz = to.z - from.z;
        return new Quaternionf().rotateY((float) (Math.atan2(dx, dz) + Math.toRadians(spinDeg)));
    }

    public static void play(ServerPlayer sp, ServerLevel level, Vec3 hook, String id, double size, boolean fresh, boolean record, boolean perfect) {
        String grade = Leisure.entryGrade(id);
        int gi = Leisure.gradeIndex(grade);
        boolean legend = id.startsWith("legend_");
        int col = legend ? 0xFFD24A : Leisure.gradeColor(grade);
        Vec3 start = hook.add(0, 0.2, 0);
        Vec3 end = front(sp);
        double fs = 0.75 + 0.12 * gi + (legend ? 0.35 : 0);
        Leisure.Fish f = Leisure.fishById(id);
        if (f != null) fs += 0.25 * Math.max(0, Math.min(1.1, Leisure.sizeT(f, size)));
        final double finalScale = fs;
        int life = LEAP + HOLD + SUCK + 2;
        Vfx.Fx fx = Vfx.at(level, start, life);
        String model = "rpg:leisure/" + id;
        Vfx.Prop prop = fx.prop(model, start, p -> {
            p.bright();
            p.to(null, facing(start, sp.getEyePosition(), 0), 0.55, 0);
        });
        // 물보라 · 소리
        level.sendParticles(ParticleTypes.SPLASH, start.x, start.y, start.z, 24, 0.4, 0.1, 0.4, 0.35);
        level.sendParticles(ParticleTypes.BUBBLE_POP, start.x, start.y, start.z, 10, 0.35, 0.1, 0.35, 0.05);
        level.playSound(null, start.x, start.y, start.z, net.minecraft.sounds.SoundEvents.PLAYER_SPLASH, net.minecraft.sounds.SoundSource.PLAYERS, 0.7F, 1.2F);
        // 튀어 오름 (2틱마다 다음 자리 — 포물선 · 두 바퀴)
        double peak = 1.6 + Math.min(1.6, start.distanceTo(end) * 0.15);
        fx.each(0, LEAP, 2, age -> {
            double u = Math.min(1, (age + 2) / (double) LEAP);
            Vec3 at = start.lerp(end, u).add(0, peak * 4 * u * (1 - u), 0);
            prop.to(at, facing(at, sp.getEyePosition(), 720 * u), 0.55 + (finalScale - 0.55) * u, 2);
            Vec3 cur = prop.pos();
            level.sendParticles(ParticleTypes.FALLING_WATER, cur.x, cur.y, cur.z, 3, 0.12, 0.08, 0.12, 0);
            if (gi >= 1) level.sendParticles(new DustParticleOptions(col, 0.6F), cur.x, cur.y, cur.z, 1 + gi, 0.15, 0.15, 0.15, 0);
        });
        // 도착: 테두리 빛 · 빛기둥 · 글자 · 소리
        fx.on(LEAP, () -> {
            if (gi >= 1 || legend) prop.outline(col);
            Vec3 at = prop.pos();
            level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 6 + gi * 2, 0.3, 0.3, 0.3, 0.03);
            SkillFx.playFor(sp, gi >= 4 ? "ui.toast.challenge_complete" : gi >= 2 ? "entity.player.levelup" : "entity.experience_orb.pickup", gi >= 4 ? 1.0 : 1.4, 0.7);
            if (gi >= 2 || legend) pillar(level, hook, grade, legend);
            label(level, at.add(0, 0.45 + finalScale * 0.3, 0), id, size, fresh, record, perfect, col, HOLD + SUCK);
        });
        // 둥실
        fx.each(LEAP + 2, LEAP + HOLD, 4, age -> {
            double ph = (age - LEAP) / 8.0;
            Vec3 at = end.add(0, Math.sin(ph) * 0.06, 0);
            prop.to(at, facing(at, sp.getEyePosition(), Math.sin(ph * 0.7) * 18), finalScale, 4);
            if (gi >= 3 && age % 8 == 0) level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 1, 0.35, 0.3, 0.35, 0.01);
        });
        // 가슴으로 빨려 듦
        fx.on(LEAP + HOLD, () -> {
            Vec3 chest = sp.position().add(0, 1.0, 0);
            prop.to(chest, facing(chest, sp.getEyePosition(), 180), 0.1, SUCK);
        });
        fx.on(LEAP + HOLD + SUCK, () -> {
            SkillFx.playFor(sp, "entity.item.pickup", 1.0, 0.6);
            Vec3 c = sp.position().add(0, 1.0, 0);
            level.sendParticles(ParticleTypes.WAX_ON, c.x, c.y, c.z, 6, 0.3, 0.3, 0.3, 0.2);
        });
    }

    /** 고귀부터: 찌 자리에서 하늘로 등급 빛기둥 · 퍼지는 고리 (룬 뽑기 결과와 같은 그림) */
    static void pillar(ServerLevel level, Vec3 at, String grade, boolean legend) {
        int gi = Leisure.gradeIndex(grade);
        double[] col = rgb(legend ? 0xFFD24A : Leisure.gradeColor(grade));
        double h = 3 + gi * 1.5 + (legend ? 3 : 0);
        SkillFx.fx(level, "rpg:arrow_shot", V.up(at, h), Opt.of("dir", V.UP, "speed", 0.0, "size", h, "thick", 0.5 + gi * 0.12, "life", 1.0, "color", col, "alpha", 0.85));
        SkillFx.fx(level, "rpg:arrow_shot", V.up(at, h), Opt.of("dir", V.UP, "speed", 0.0, "size", h * 0.95, "thick", 0.2, "life", 0.8, "color", SkillFx.WHITE, "alpha", 1.0));
        SkillFx.shock(level, at, col, 1.6 + gi * 0.4, 0.5);
        if (gi >= 4 || legend) {
            SkillFx.play(level, "firework.large_blast", at, 1.0, 0.8);
            for (int i = 0; i < 3; i++) {
                final int ii = i;
                Tasks.later(3 + i * 4, () -> SkillFx.shock(level, at, ii % 2 == 1 ? SkillFx.WHITE : col, 2.2 + ii * 1.2, 0.5));
            }
        }
    }

    /** 이름 · 크기 · 새 도감 · 신기록 · 완벽 (그 자리 글자 — ticks 틱 뒤 사라짐) */
    static void label(ServerLevel level, Vec3 at, String id, double size, boolean fresh, boolean record, boolean perfect, int col, int ticks) {
        String grade = Leisure.entryGrade(id);
        StringBuilder b = new StringBuilder();
        b.append(Leisure.gradeCode(grade)).append("§l").append(Leisure.entryName(id));
        b.append("\n§7").append(id.startsWith("legend_") ? "§6전설 · " : "").append(Leisure.gradeName(grade));
        if (size > 0) b.append(" §8· §f").append(LeisureItem.num(size)).append("cm");
        if (fresh) b.append("\n§e✦ 새 도감!");
        else if (record) b.append("\n§6▲ 신기록!");
        if (perfect) b.append(fresh || record ? " §d완벽!" : "\n§d완벽!");
        ElementHolder h = new ElementHolder();
        TextDisplayElement t = new TextDisplayElement(Component.literal(b.toString()));
        t.setBillboardMode(Display.BillboardConstraints.CENTER);
        t.setBackground(0x66000000);
        t.setShadow(true);
        t.setViewRange(0.6F);
        t.setScale(new org.joml.Vector3f(0.7F, 0.7F, 0.7F));
        h.addElement(t);
        ChunkAttachment.ofTicking(h, level, at);
        Tasks.later(ticks, h::destroy);
    }

    /** 로키 연어가 빠져나감: 높이 튀어 멀리 물로 */
    public static void escape(ServerPlayer sp, ServerLevel level, Vec3 hook, String id) {
        Vec3 start = hook.add(0, 0.2, 0);
        Vec3 look = sp.getLookAngle();
        Vec3 away = new Vec3(look.x, 0, look.z);
        away = away.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : away.normalize();
        Vec3 end = start.add(away.scale(4)).add(0, -0.4, 0);
        Vfx.Fx fx = Vfx.at(level, start, 24);
        Vfx.Prop prop = fx.prop("rpg:leisure/" + id, start, p -> p.bright().outline(0x5AE070));
        fx.each(0, 18, 2, age -> {
            double u = Math.min(1, (age + 2) / 18.0);
            Vec3 at = start.lerp(end, u).add(0, 3.2 * 4 * u * (1 - u), 0);
            prop.to(at, facing(at, sp.getEyePosition(), 900 * u), 0.9, 2);
            level.sendParticles(ParticleTypes.FALLING_WATER, at.x, at.y, at.z, 3, 0.12, 0.08, 0.12, 0);
            level.sendParticles(new DustParticleOptions(0x5AE070, 0.7F), at.x, at.y, at.z, 2, 0.2, 0.2, 0.2, 0);
        });
        fx.on(18, () -> {
            level.sendParticles(ParticleTypes.SPLASH, end.x, end.y + 0.3, end.z, 30, 0.5, 0.1, 0.5, 0.4);
            level.playSound(null, end.x, end.y, end.z, net.minecraft.sounds.SoundEvents.PLAYER_SPLASH_HIGH_SPEED, net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 1.1F);
            prop.size(0.01, 2);
        });
    }
}
