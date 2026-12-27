package mmorpg.fabric.leisure;

import mmorpg.core.Leisure;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.vfx.Vfx;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2026-12-27 요리 연출: 눈앞에 작은 불꽃 고리 (불티 · 불꽃이 원을 그림) 위로 음식 그림이 빙글 돌며 떠오름 (지글지글 · 보글보글) → 등급 색 테두리 · 반짝 → 가슴으로 (가방).
 * 큰 연기 · 용암 파티클 없이 스스로 빛나는 것만 (사용자 규칙).
 */
final class CookFx {
    private CookFx() {}

    static final int RISE = 22, HOLD = 16, SUCK = 6;

    static void play(ServerPlayer sp, String foodId) {
        if (!(sp.level() instanceof ServerLevel level)) return;
        Leisure.Food f = Leisure.foodById(foodId);
        int gi = f == null ? 0 : Leisure.gradeIndex(f.grade());
        int col = f == null ? 0xFFFFFF : Leisure.gradeColor(f.grade());
        Vec3 look = sp.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        flat = flat.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : flat.normalize();
        Vec3 base = sp.position().add(flat.scale(1.6)).add(0, 0.9, 0);
        Vec3 top = base.add(0, 0.75, 0);
        Vfx.Fx fx = Vfx.at(level, base, RISE + HOLD + SUCK + 2);
        float yaw0 = (float) Math.atan2(sp.getX() - base.x, sp.getZ() - base.z);
        Vfx.Prop prop = fx.prop("rpg:leisure/" + foodId, base, p -> {
            p.bright();
            p.to(null, new Quaternionf().rotateY(yaw0), 0.2, 0);
        });
        SkillFx.playFor(sp, "block.campfire.crackle", 1.2, 0.9);
        SkillFx.playFor(sp, "block.fire.ambient", 1.4, 0.6);
        // 불꽃 고리 · 지글지글 (2틱마다)
        fx.each(0, RISE, 2, age -> {
            double a0 = age * 0.55;
            for (int i = 0; i < 6; i++) {
                double a = a0 + i * Math.PI / 3;
                level.sendParticles(ParticleTypes.SMALL_FLAME, base.x + Math.cos(a) * 0.42, base.y - 0.25, base.z + Math.sin(a) * 0.42, 1, 0, 0.01, 0, 0.005);
            }
            if (age % 4 == 0) {
                level.sendParticles(ParticleTypes.WAX_ON, base.x, base.y, base.z, 2, 0.25, 0.15, 0.25, 0.02);
                SkillFx.playFor(sp, age % 8 == 0 ? "block.bubble_column.upwards_inside" : "block.furnace.fire_crackle", 1.3 + age * 0.01, 0.45);
            }
            double u = Math.min(1, (age + 2) / (double) RISE);
            Vec3 at = base.lerp(top, u * u * (3 - 2 * u));
            prop.to(at, new Quaternionf().rotateY(yaw0 + (float) (Math.PI * 4 * u)), 0.2 + 0.6 * u, 2);
        });
        // 다 됨: 테두리 · 반짝 · 소리
        fx.on(RISE, () -> {
            prop.outline(col);
            level.sendParticles(ParticleTypes.END_ROD, top.x, top.y, top.z, 10 + gi * 3, 0.3, 0.3, 0.3, 0.04);
            level.sendParticles(new DustParticleOptions(col, 0.9F), top.x, top.y, top.z, 10, 0.35, 0.3, 0.35, 0);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, top.x, top.y, top.z, 6, 0.4, 0.3, 0.4, 0);
            SkillFx.playFor(sp, "entity.player.levelup", 1.6, 0.55);
            SkillFx.playFor(sp, "block.amethyst_block.chime", 1.2, 0.8);
        });
        fx.each(RISE + 2, RISE + HOLD, 4, age -> {
            double ph = (age - RISE) / 6.0;
            Vec3 at = top.add(0, Math.sin(ph) * 0.05, 0);
            prop.to(at, new Quaternionf().rotateY(yaw0 + (float) Math.sin(ph) * 0.3F), 0.8, 4);
        });
        fx.on(RISE + HOLD, () -> {
            Vec3 chest = sp.position().add(0, 1.0, 0);
            prop.to(chest, new Quaternionf().rotateY(yaw0), 0.1, SUCK);
        });
        fx.on(RISE + HOLD + SUCK, () -> {
            SkillFx.playFor(sp, "entity.item.pickup", 1.0, 0.6);
            Vec3 c = sp.position().add(0, 1.0, 0);
            level.sendParticles(ParticleTypes.WAX_ON, c.x, c.y, c.z, 6, 0.3, 0.3, 0.3, 0.2);
        });
    }
}
