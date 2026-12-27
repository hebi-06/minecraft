package mmorpg.fabric.mob;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 탈것 (6단계 — rpg_mounts: 다이어울프 · 앞으로 더할 탈것). 수치는 행동 팩 그대로 (MobData): 빠르기 (minecraft:movement), 뛰는 힘 (horse.jump_strength),
 * 걸어 오르는 높이 (variable_max_auto_step), 자리 (rideable seats — RpgEntities 가 탄 사람 자리로), 피해 면역 (damage_sensor all).
 * <ul>
 * <li>타기: 첫 탄 사람 (플레이어) 이 몰기 — 말과 같은 조작 (바라보는 쪽으로 돎, 옆 · 뒤는 느리게), 점프 키를 길게 누를수록 높이 뜀 (베드락 can_power_jump —
 * 바닐라 말 뛰기 막대가 화면에 나옴)</li>
 * <li>부르기 · 사라지기 · 연출 · 탄 동안 막기는 탈것 관리 (mount.Mounts — {@link #manager})</li>
 * <li>청크에 저장하지 않음 (shouldBeSaved — 탄 채로 나간 사람은 바닐라처럼 플레이어 데이터에 함께 적혀 다시 들어오면 탄 채로 — 탈것 관리가 그 사람의 탈것으로 기록)</li>
 * <li>탈것의 체력은 화면에 보이지 않음 (다치지 않음), 내리면 탈것이 있던 자리에 섬 (탈것은 곧 사라짐)</li>
 * </ul>
 */
public class RpgMount extends BedrockMob implements PlayerRideableJumping {
    /** 탈것 관리 (부른 기록 · 연출 — mount.Mounts 가 넣음) */
    public interface Manager {
        /** 서버 틱마다 (부른 기록이 없는 탈것 정리 등) */
        void tick(RpgMount m);

        /** 탄 사람이 뛰기 시작 (서버 — 점프 키를 뗌, power 0 ~ 100) */
        void jump(RpgMount m, int power);
    }

    public static Manager manager = new Manager() {
        @Override
        public void tick(RpgMount m) {}

        @Override
        public void jump(RpgMount m, int power) {}
    };

    /** 뛰기 세기 (0 ~ 1 — 점프 키를 뗄 때 정해지고 땅에 닿아 있을 때 뜀) */
    private float pendingJump;

    public RpgMount(EntityType<? extends RpgMount> type, Level level) {
        super(type, level);
        for (String f : def.families()) addTag(f);
    }

    @Override
    protected void registerGoals() {
        BedrockGoals.add(this); // behavior.float (아무도 안 탔을 때 물에 뜸)
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel) {
            if (getControllingPassenger() instanceof Player p && driver(p) instanceof ServerPlayer d && !isRemoved()) driveOnServer(d);
            else driveVx = driveVy = driveVz = 0;
            manager.tick(this);
        }
    }

    // ------------------------------------------------------------ 몰기 (말과 같음 — AbstractHorse)

    /** 첫 탄 사람이 플레이어면 그 사람이 몲 */
    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player p ? p : super.getControllingPassenger();
    }

    /** 누가 타면 스스로 움직이지 않음 (목표 멈춤 — 탄 사람의 입력으로만) */
    @Override
    public boolean isImmobile() {
        return super.isImmobile() || isVehicle();
    }

    @Override
    protected void tickRidden(Player player, Vec3 travel) {
        super.tickRidden(player, travel);
        setRot(player.getYRot(), player.getXRot() * 0.5F);
        this.yRotO = this.yBodyRot = this.yHeadRot = getYRot();
        ServerPlayer driver = driver(player);
        if (driver != null) chargeJump(INPUTS.get(driver.getUUID()));
        if (isLocalInstanceAuthoritative() && onGround()) {
            if (pendingJump > 0) executeRidersJump(pendingJump, travel);
            pendingJump = 0;
        }
    }

    /** 앞뒤 · 옆 입력 (옆은 절반, 뒤는 1/4 — 말과 같음). 서버가 모는 사람 (모드 없는 클라이언트) 은 움직임 입력 패킷의 키 */
    @Override
    protected Vec3 getRiddenInput(Player player, Vec3 travel) {
        float x = player.xxa;
        float z = player.zza;
        ServerPlayer driver = driver(player);
        Input in = driver == null ? null : INPUTS.get(driver.getUUID());
        if (in != null) {
            x = (in.left() ? 1F : 0F) - (in.right() ? 1F : 0F);
            z = (in.forward() ? 1F : 0F) - (in.backward() ? 1F : 0F);
        }
        x *= 0.5F;
        if (z <= 0) z *= 0.25F;
        return new Vec3(x, 0, z);
    }

    // ------------------------------------------------------------ 모드 없는 클라이언트가 몰 때 (2026-12-24 사용자 "탈것 안움직임 고치기")
    // 바닐라 클라이언트에게 탈것은 갑옷 거치대 (VanillaEntities) 라 클라이언트가 몰지 않음 (바닐라에서 몰 수 있는 탈것이 아님 — 탈것 움직임 패킷을 보내지 않음).
    // 그런데 서버는 플레이어가 탄 탈것을 클라이언트 몫으로 보고 스스로 움직이지 않아 제자리였음 → 이 사람이 몰 때는 서버가 움직임 (입력 = 움직임 입력 패킷의
    // 앞뒤 · 옆 · 뜀 키 — 뛰기 막대가 없으니 뜀 키를 누른 시간으로 세기, 0.5초면 가장 높이)

    /** 사람마다 마지막 움직임 입력 (VanillaInputMixin) */
    private static final Map<UUID, Input> INPUTS = new ConcurrentHashMap<>();
    /** 시험용: 모드 클라이언트로 보이는 가짜 플레이어도 서버가 몰게 */
    public static final Set<UUID> DRIVE_FOR_TEST = ConcurrentHashMap.newKeySet();
    /** 뜀 키를 누르고 있던 틱 (서버가 모는 사람) */
    private int jumpCharge;

    public static void onInput(ServerPlayer sp, Input in) {
        INPUTS.put(sp.getUUID(), in);
    }

    /** 2026-12-27 이 사람의 마지막 움직임 입력 (없으면 null — 세라핌 차지 · 블로섬 블링크의 "누르는 쪽") */
    public static Input lastInput(UUID id) {
        return INPUTS.get(id);
    }

    public static void forget(UUID id) {
        INPUTS.remove(id);
        DRIVE_FOR_TEST.remove(id);
    }

    /** 서버가 모는 사람이면 그 사람 (모드 없는 클라이언트) */
    static ServerPlayer driver(Player p) {
        if (!(p instanceof ServerPlayer sp)) return null;
        return DRIVE_FOR_TEST.contains(sp.getUUID()) || mmorpg.fabric.vanilla.VanillaClients.isVanilla(sp) ? sp : null;
    }

    /** 서버가 모는 사람이 탔는지 */
    public boolean serverDriven() {
        return !level().isClientSide() && getControllingPassenger() instanceof Player p && driver(p) != null;
    }

    /** 서버가 몰 때 빠르기: 이동 속도 값 × 이것 = 한 틱에 가는 칸 (말 이동 속도 0.3375 → 초당 약 14.5칸과 같은 자리) */
    static final double DRIVE_SPEED = 2.15;
    /** 서버가 몰 때의 속도 (바닐라는 플레이어가 탄 탈것의 속도를 서버에서 쓰지 않으므로 따로) */
    private double driveVx;
    private double driveVy;
    private double driveVz;

    /**
     * 서버가 몰기 (틱 끝 — 바닐라는 플레이어가 탄 탈것을 클라이언트 몫으로 보아 서버에서 움직이지 않음): 앞뒤 · 옆 키 → 보는 쪽 (탄 사람이 보는 쪽 —
     * tickRidden) 으로 가속 (반씩 다가감 — 부드럽게 서고 출발), 땅이면 모아 둔 뜀 (pendingJump), 공중이면 중력. 오르는 높이 · 막힘은 move 가 (걸어 오르는 높이)
     */
    private void driveOnServer(ServerPlayer driver) {
        Input in = INPUTS.get(driver.getUUID());
        float x = 0F;
        float z = 0F;
        if (in != null) {
            x = ((in.left() ? 1F : 0F) - (in.right() ? 1F : 0F)) * 0.5F;
            z = (in.forward() ? 1F : 0F) - (in.backward() ? 1F : 0F);
            if (z < 0) z *= 0.25F;
        }
        double speed = getAttributeValue(Attributes.MOVEMENT_SPEED) * DRIVE_SPEED;
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        double sin = Mth.sin(yaw);
        double cos = Mth.cos(yaw);
        double tx = (x * cos - z * sin) * speed;
        double tz = (z * cos + x * sin) * speed;
        driveVx = driveVx * 0.5 + tx * 0.5;
        driveVz = driveVz * 0.5 + tz * 0.5;
        if (Math.abs(driveVx) < 1e-3) driveVx = 0;
        if (Math.abs(driveVz) < 1e-3) driveVz = 0;
        if (onGround()) {
            if (driveVy < 0) driveVy = 0;
            if (pendingJump > 0) {
                driveVy = getJumpPower(pendingJump);
                if (z > 0) {
                    driveVx += -0.4F * Mth.sin(yaw) * pendingJump;
                    driveVz += 0.4F * Mth.cos(yaw) * pendingJump;
                }
                pendingJump = 0;
            }
        } else {
            driveVy = (driveVy - 0.08) * 0.98;
        }
        if (driveVx == 0 && driveVz == 0 && driveVy == 0 && onGround()) return;
        move(MoverType.SELF, new Vec3(driveVx, driveVy, driveVz));
        if (verticalCollision && driveVy > 0) driveVy = 0;
        if (horizontalCollision) {
            driveVx *= 0.5;
            driveVz *= 0.5;
        }
    }

    /** 뜀 키: 땅에서 누르는 동안 모으고 (틱마다 10 — 0.5초면 100) 떼면 뜀 (모드 클라이언트의 뛰기 막대와 같은 세기 셈) */
    private void chargeJump(Input in) {
        boolean held = in != null && in.jump();
        if (held) {
            if (onGround()) jumpCharge = Math.min(10, jumpCharge + 1);
            return;
        }
        if (jumpCharge <= 0) return;
        int power = Math.min(100, jumpCharge * 10);
        jumpCharge = 0;
        onPlayerJump(power);
        handleStartJump(power);
    }

    @Override
    protected float getRiddenSpeed(Player player) {
        return (float) getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    /** 뜀: 위로 뛰는 힘 × 세기, 앞으로 가는 중이면 앞으로도 조금 (말과 같음) */
    protected void executeRidersJump(float scale, Vec3 travel) {
        double y = getJumpPower(scale);
        Vec3 d = getDeltaMovement();
        setDeltaMovement(d.x, y, d.z);
        if (travel.z > 0) {
            float s = Mth.sin(getYRot() * Mth.DEG_TO_RAD);
            float c = Mth.cos(getYRot() * Mth.DEG_TO_RAD);
            setDeltaMovement(getDeltaMovement().add(-0.4F * s * scale, 0, 0.4F * c * scale));
        }
    }

    // ------------------------------------------------------------ 뛰기 막대 (PlayerRideableJumping)

    @Override
    public void onPlayerJump(int power) {
        pendingJump = getPlayerJumpPendingScale(Math.max(0, power));
    }

    @Override
    public boolean canJump() {
        return true;
    }

    /** 서버: 뛰기 시작 (연출) */
    @Override
    public void handleStartJump(int power) {
        if (level() instanceof ServerLevel) manager.jump(this, power);
    }

    @Override
    public void handleStopJump() {}

    /** 지금 정해진 뛰기 세기 (시험용) */
    public float pendingJump() {
        return pendingJump;
    }

    // ------------------------------------------------------------ 그 밖

    /** 탈것의 체력은 보이지 않음 (다치지 않음 — RPG 체력 바와 겹치지 않게) */
    @Override
    public boolean showVehicleHealth() {
        return false;
    }

    /** 내리면 탈것이 있던 자리에 섬 (막혀 있으면 바닐라대로 — 탈것은 곧 사라짐) */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 at = position();
        AABB box = passenger.getDimensions(Pose.STANDING).makeBoundingBox(at);
        if (level().noCollision(passenger, box)) return at;
        return super.getDismountLocationForPassenger(passenger);
    }

    /** 청크와 함께 저장하지 않음 (탄 사람이 없는 탈것은 남기지 않음) */
    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    /** 다른 엔티티를 밀지 않음 (탄 채로 다른 플레이어 · 몹을 밀어내지 않게 — 베드락 pushable false) */
    @Override
    protected void pushEntities() {}
}
