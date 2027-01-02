package mmorpg.fabric.boss;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import mmorpg.core.Obj;
import mmorpg.core.Rules;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Props;
import mmorpg.fabric.RpgLeave;
import mmorpg.fabric.RpgWeaponItem;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.Status;
import mmorpg.fabric.ui.Forms;
import mmorpg.fabric.vanilla.Cutscene;
import mmorpg.fabric.vanilla.VanillaCosmetics;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetCameraPacket;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 2027-01-02 보스전에서 쓰러지면 (사용자 "보스전에서 죽으면 관전하게 해줬으면 하는디 죽은 위치에 묘비 뜨고 거기에 10초 서 있으면 부활되게 부활 횟수는 파티당 2회" ·
 * "다 죽고 실패하면 죽은 위치 그대로 있게 스폰 위치에 있는게 아니라"). 결계가 닫힌 보스 필드 싸움 ({@link BossFields}) 의 참가자에게만 — 수는 rules_more BOSS_REVIVE.
 * <ul>
 * <li>쓰러질 피해는 죽는 화면 없이 막음 (ALLOW_DEATH). 버프 · 보호막 · 표식은 진짜 죽음처럼 걷힘 (AFTER_DEATH 를 그대로 부름). 묘비를 비추는 짧은 연출 뒤 관전:
 * 자유롭게 나는 눈, 좌클릭 = 동료를 뒤에서 따라감 (다시 누르면 다음 동료), Shift = 자유 시점. 필드를 벗어나지 못함 · 자리 (enc.locked) 는 그대로.</li>
 * <li>묘비 ({@link GraveStone}): 살아 있는 동료가 둘레 radius 칸에 seconds 초 서 있으면 부활 — 벗어나면 그만큼 도로 줄어듦. 한 싸움에 perParty 번, 다 쓰면 빛이 꺼진
 * 묘비만 남음. 체력 hp 몫으로 일어나 guard 초 동안 맞지 않음.</li>
 * <li>모두 쓰러지면 (혼자여도) wipe 초 뒤 싸움이 끝나고 저마다 쓰러진 자리에서 가득 찬 체력으로 일어남. 이기면 쓰러져 있던 사람도 일어나 보상을 받음.</li>
 * <li>관전 모드지만 클라이언트의 이름 목록에는 원래 모드로 알림: 관전하는 눈에는 보이지 않는 엔티티 (보스 대역 갑옷 거치대) 가 흐리게 보이고 숫자 키로 아무에게나
 * 순간이동하는 창이 뜨는 것을 막음 — 벽은 통과하지 못함.</li>
 * <li>접속이 끊기면 그 자리에서 살아 있는 몸으로 저장, 싸움이 끝나기 전에 들어오면 다시 관전.</li>
 * </ul>
 */
public final class BossGraves {
    private BossGraves() {}

    static final Obj CFG = Rules.get().obj("BOSS_REVIVE");
    /** 시험이 끌 수 있음 (끄면 예전처럼 바닐라 죽음) */
    public static boolean on = true;
    /** 시험 · 영상: 막은 죽음 · 살린 수 · 전멸 */
    public static int falls, revives, wipes;

    /** 쓰러짐 연출 (틱) */
    static final int SCENE = 46;
    /** 관전하는 눈이 결계 밖으로 나갈 수 있는 거리 · 이만큼 멀면 순간이동으로 떠난 것 */
    static final double ROAM = 10, GONE = 40;
    /** 강제 종료에 대비해 적어 두는 속성 (원래 모드 · 묘비 자리) */
    private static final String KEY = "bossDown";

    /** 쓰러진 사람 */
    public static final class Down {
        public final UUID id;
        public final String name;
        final Bosses.Enc enc;
        final ServerLevel level;
        /** 쓰러지기 전 게임 모드 · 들고 있던 칸 */
        final GameType mode;
        final int slot;
        final long since;
        /** 묘비 자리 (서 있을 수 있는 바닥) */
        Vec3 at;
        GraveStone stone;
        /** 살린 틱 (0 ~ need) · 지금 살리는 사람 */
        double done;
        UUID helper;
        /** 부활을 다 써서 더 살릴 수 없음 */
        boolean closed;
        /** 접속이 끊김 · 끊긴 뒤 다시 보이기 시작한 틱 (0 = 아직) */
        boolean away;
        long backAt;
        /** 연출이 끝나 자유롭게 보는 중 */
        boolean free;
        boolean watched;
        Cutscene.Run scene;
        /** 동료를 따라가는 카메라 · 그 동료 */
        ArmorStand cam;
        UUID watch;
        float camYaw;
        long camAt;
        Vec3 eye = Vec3.ZERO;
        Vec3 look = Vec3.ZERO;
        long clickAt;

        Down(ServerPlayer sp, Bosses.Enc enc, Vec3 at, long now) {
            this.id = sp.getUUID();
            this.name = sp.getPlainTextName();
            this.enc = enc;
            this.level = sp.level();
            this.mode = sp.gameMode.getGameModeForPlayer();
            this.slot = sp.getInventory().getSelectedSlot();
            this.at = at;
            this.since = now;
        }

        public Vec3 at() {
            return at;
        }

        public double progress() {
            return Math.min(1, done / need());
        }

        public boolean closed() {
            return closed;
        }

        public GraveStone stone() {
            return stone;
        }
    }

    private static final Map<UUID, Down> DOWN = new LinkedHashMap<>();
    /** 일어난 뒤 맞지 않는 사람 → 끝나는 틱 */
    private static final Map<UUID, Long> SAFE = new HashMap<>();

    static int need() {
        return Math.max(1, (int) Math.round(CFG.numOr("seconds", 10) * 20));
    }

    static int perParty() {
        return Math.max(0, (int) CFG.numOr("perParty", 2));
    }

    static double radius() {
        return CFG.numOr("radius", 2.5);
    }

    /** 이 싸움에 남은 부활 수 */
    public static int left(Bosses.Enc enc) {
        return Math.max(0, perParty() - enc.revives);
    }

    /** 보스전에서 쓰러져 관전 중인지 */
    public static boolean isDown(Entity e) {
        return !DOWN.isEmpty() && e != null && DOWN.containsKey(e.getUUID());
    }

    public static Down of(UUID id) {
        return id == null ? null : DOWN.get(id);
    }

    /** 일어난 뒤 맞지 않는 동안인지 (Status.kill — 즉사도) */
    public static boolean safe(Entity e) {
        Long t = SAFE.isEmpty() || e == null ? null : SAFE.get(e.getUUID());
        return t != null && Tasks.now() < t;
    }

    static List<Down> in(Bosses.Enc enc) {
        List<Down> out = new ArrayList<>();
        for (Down d : DOWN.values()) if (d.enc == enc) out.add(d);
        return out;
    }

    /** 서서 싸우는 사람 (참가 차례) */
    static List<ServerPlayer> standing(Bosses.Enc enc) {
        return BossKit.fighters(enc);
    }

    private static ServerPlayer online(Down d) {
        ServerPlayer p = d.level.getServer().getPlayerList().getPlayer(d.id);
        return p == null || p.isRemoved() ? null : p;
    }

    // ------------------------------------------------------------ 훅

    static void init() {
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> !(entity instanceof ServerPlayer sp && fall(sp, source)));
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof ServerPlayer sp && safe(sp)
                && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)));
        RpgLeave.register((handler, server) -> gone(handler.player));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer sp = handler.player;
            Tasks.later(2, () -> recover(sp));
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (Down d : new ArrayList<>(DOWN.values())) {
                ServerPlayer sp = online(d);
                if (sp != null) gone(sp);
                if (d.stone != null) d.stone.regrow();
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            DOWN.clear();
            SAFE.clear();
        });
        CommandRegistrationCallback.EVENT.register((d, access, env) -> d.register(Commands.literal("관전").then(Commands.literal("나가기").executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            if (!leave(p)) Notify.say(p, "§7보스전을 관전하는 중이 아닙니다");
            return 1;
        }))));
    }

    /** 결계가 닫힌 싸움의 참가자면 그 싸움 (아니면 null) */
    static Bosses.Enc fightOf(ServerPlayer sp) {
        for (Bosses.Enc enc : Bosses.allEncounters()) {
            if (!BossFields.locked(enc) || enc.dim != sp.level() || !enc.locked.contains(sp.getUUID())) continue;
            if ("fight".equals(enc.state) || "intro".equals(enc.state)) return enc;
        }
        return null;
    }

    /** 바닐라 불사의 토템이 먼저 막는지 */
    private static boolean totem(ServerPlayer sp, DamageSource src) {
        return !src.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && (sp.getMainHandItem().is(Items.TOTEM_OF_UNDYING) || sp.getOffhandItem().is(Items.TOTEM_OF_UNDYING));
    }

    // ------------------------------------------------------------ 쓰러짐

    /** 쓰러질 피해 (ALLOW_DEATH): 보스전의 참가자면 죽음을 막고 관전으로 (true = 막음) */
    static boolean fall(ServerPlayer sp, DamageSource src) {
        if (!on || sp == null || sp.isRemoved()) return false;
        if (DOWN.containsKey(sp.getUUID())) { // 관전 중의 /kill · 공허, 다시 들어온 바로 그 틱
            sp.setHealth(sp.getMaxHealth());
            return true;
        }
        if (!sp.gameMode.getGameModeForPlayer().isSurvival()) return false;
        Bosses.Enc enc = fightOf(sp);
        if (enc == null || totem(sp, src)) return false;
        down(sp, src, enc);
        return true;
    }

    private static void down(ServerPlayer sp, DamageSource src, Bosses.Enc enc) {
        long now = Tasks.now();
        falls++;
        float yaw = sp.getYRot();
        Vec3 at = ground(enc, sp.position());
        Down d = new Down(sp, enc, at, now);
        d.closed = left(enc) <= 0;
        DOWN.put(d.id, d);
        sp.setHealth(sp.getMaxHealth());
        ItemStack weapon = weaponOf(sp);
        // 진짜 죽음처럼: 버프 · 보호막 · 표식 · 자세 · 스킬 모드 · 보스 막대 … 를 저마다의 죽음 훅이 걷음
        try {
            ServerLivingEntityEvents.AFTER_DEATH.invoker().afterDeath(sp, src);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[boss-grave] after death", e);
        }
        Forms.close(sp);
        sp.closeContainer();
        scrub(sp);
        remember(sp, d);
        ghost(sp);
        boolean solo = enc.locked.size() <= 1;
        boolean wiped = standing(enc).isEmpty() && !someoneAway(enc);
        if (wiped) {
            enc.wipeAt = now + Math.max(10, Math.round(CFG.numOr("wipe", 3) * 20));
            wipes++;
        }
        // 묘비: 앞 (얼굴) 은 보스 반대쪽 = 연출 카메라 쪽
        Vec3 back = awayFrom(enc, at, yaw);
        d.stone = GraveStone.raise(d.level, at, back, head(sp), weapon, d.name, radius(), d.closed || wiped);
        BossKit.play(d.level, "block.bell.use", at, 0.55, 1.8);
        BossKit.play(d.level, "block.deepslate_tiles.break", at, 0.6, 1.2);
        d.level.sendParticles(ParticleTypes.SOUL, sp.getX(), sp.getY() + 1, sp.getZ(), 14, 0.3, 0.6, 0.3, 0.04);
        int n = left(enc);
        if (!solo) {
            BossKit.say(enc, "§c[보스] §f" + d.name + "§7님이 쓰러졌습니다" + (wiped ? "" : " §8· §7남은 부활 §f" + n + "회"));
            if (!wiped && n > 0) hint(sp);
        }
        if (wiped && !solo) for (Down o : in(enc)) if (o != d) banner(online(o), "전멸");
        // 묘비를 비추는 연출 → 관전
        // (묘비는 화면 아래쪽에 — 가운데의 큰 글자가 얼굴 · 이름을 가리지 않게)
        Vec3 body = at.add(0, 1.05, 0);
        Vec3 l0 = at.add(0, 2.75, 0);
        Vec3 look = at.add(0, 3.45, 0);
        Vec3 e0 = clip(d.level, body, at.add(back.scale(4.6)).add(0, 2.2, 0), sp);
        Vec3 e1 = clip(d.level, body, at.add(back.scale(8.5)).add(0, 4.2, 0), sp);
        int len = wiped ? (int) (enc.wipeAt - now) + 6 : SCENE;
        Component big = Component.literal(wiped && !solo ? "전멸" : "쓰러졌다").withStyle(Style.EMPTY.withBold(true).withColor(0xE2453C));
        Component small = Component.literal(wiped || n <= 0 ? " " : "남은 부활 " + n).withStyle(Style.EMPTY.withColor(0xD6DEE8));
        d.eye = e1;
        d.look = look;
        Cutscene.Line card = Cutscene.Line.card(6, len - 4, new Cutscene.Card() {
            @Override
            public Component title() {
                return big;
            }

            @Override
            public Component subtitle(int t) {
                return small;
            }
        });
        d.scene = Cutscene.playWithoutSelf(d.level, List.of(sp), List.of(new Cutscene.Shot(e0, e1, l0, look, len)), List.of(card), () -> fly(d));
    }

    /** 접속이 끊긴 채 쓰러지지 않은 참가자가 있는지 (돌아오면 살릴 수 있음 — 바로 전멸로 치지 않고 빈 필드 규칙 10초) */
    private static boolean someoneAway(Bosses.Enc enc) {
        for (UUID id : enc.locked) if (!DOWN.containsKey(id) && enc.dim.getServer().getPlayerList().getPlayer(id) == null) return true;
        return false;
    }

    /** 몸에 남은 것 (효과 · 불 · 얼음 · 숨 · 속도 · 탄 것 · 속박) 을 걷음 */
    private static void scrub(ServerPlayer sp) {
        sp.removeAllEffects();
        sp.clearFire();
        sp.setTicksFrozen(0);
        sp.setAirSupply(sp.getMaxAirSupply());
        sp.setAbsorptionAmount(0);
        sp.stopUsingItem();
        sp.stopRiding();
        sp.resetFallDistance();
        sp.setDeltaMovement(Vec3.ZERO);
        Status.clear(sp);
    }

    /** 관전 모드로 (이름 목록의 내 모드는 그대로 — 클래스 설명) · 다른 사람 화면에서 몸을 거둠 */
    private static void ghost(ServerPlayer sp) {
        ClientboundPlayerInfoUpdatePacket mine = new ClientboundPlayerInfoUpdatePacket(ClientboundPlayerInfoUpdatePacket.Action.UPDATE_GAME_MODE, sp);
        sp.setGameMode(GameType.SPECTATOR);
        sp.connection.send(mine);
        sp.level().getChunkSource().move(sp);
    }

    private static void hint(ServerPlayer sp) {
        sp.sendSystemMessage(Component.literal("동료가 묘비 곁에 " + need() / 20 + "초 서 있으면 다시 일어납니다 ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal("[나가기]").withStyle(Style.EMPTY.withColor(0xFFC66B).withClickEvent(new ClickEvent.RunCommand("/관전 나가기")))));
    }

    private static void banner(ServerPlayer sp, String text) {
        if (sp != null) Notify.title(sp, "§4§l" + text, "", 4, 44, 12);
    }

    /** 보스에게서 묘비 쪽 (가로) — 보스가 겹쳐 있으면 보던 쪽의 뒤 */
    private static Vec3 awayFrom(Bosses.Enc enc, Vec3 at, float yaw) {
        Vec3 from = enc.center;
        for (Bosses.Unit u : enc.units) if (u.alive && Bosses.valid(u.boss)) from = u.boss.position();
        double dx = at.x - from.x;
        double dz = at.z - from.z;
        double l = Math.hypot(dx, dz);
        if (l < 0.6) {
            double a = Math.toRadians(yaw);
            return new Vec3(Math.sin(a), 0, -Math.cos(a));
        }
        return new Vec3(dx / l, 0, dz / l);
    }

    /** from 에서 to 로 가는 길이 블록에 막히면 그 앞까지 */
    private static Vec3 clip(ServerLevel level, Vec3 from, Vec3 to, Entity who) {
        BlockHitResult h = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, who));
        if (h.getType() == HitResult.Type.MISS) return to;
        Vec3 d = to.subtract(from);
        double l = d.length();
        double k = l < 1e-6 ? 0 : Math.max(0.15, (h.getLocation().distanceTo(from) - 0.4) / l);
        return from.add(d.scale(Math.min(1, k)));
    }

    private static ItemStack head(ServerPlayer sp) {
        ItemStack head = new ItemStack(Items.PLAYER_HEAD);
        head.set(DataComponents.PROFILE, ResolvableProfile.createResolved(sp.getGameProfile()));
        return head;
    }

    /** 묘비 곁에 꽂을 무기 (다른 사람에게 보이던 모습 — 스킨까지, 없으면 빈 것) */
    private static ItemStack weaponOf(ServerPlayer sp) {
        ItemStack st = sp.getMainHandItem();
        if (!(st.getItem() instanceof RpgWeaponItem)) st = sp.getInventory().getItem(VanillaCosmetics.equippedIndex(sp));
        if (!(st.getItem() instanceof RpgWeaponItem)) return ItemStack.EMPTY;
        ItemStack out = VanillaCosmetics.effectStack(BuiltInRegistries.ITEM.getKey(st.getItem()), sp);
        return out == null ? ItemStack.EMPTY : out;
    }

    // ------------------------------------------------------------ 묘비 자리

    /** 묘비 자리: 쓰러진 곳의 바닥 → 서 있을 수 없으면 (물 · 용암 · 벽 속 · 공중) 가장 가까운 바닥. 원 안쪽 · 큰 보스의 몸 밖 · 다른 묘비와 겹치지 않게 */
    static Vec3 ground(Bosses.Enc enc, Vec3 died) {
        Arena.Altar a = enc.a;
        Vec3 c = enc.center;
        double edge = Math.max(2, Arena.arenaSize(a).radius() - radius() - 1);
        double dx = died.x - c.x;
        double dz = died.z - c.z;
        double r = Math.hypot(dx, dz);
        double x = r > edge ? c.x + dx / r * edge : died.x;
        double z = r > edge ? c.z + dz / r * edge : died.z;
        double top = Math.min(died.y + 1.2, a.y + 3.2);
        double base = Math.atan2(c.z - z, c.x - x); // 가운데 쪽부터
        for (int pass = 0; pass < 3; pass++) { // 0 모두 지킴 · 1 얕은 물도 · 2 겹쳐도
            for (double d = 0; d <= 15; d += 1.5) {
                int n = d == 0 ? 1 : 12;
                for (int i = 0; i < n; i++) {
                    double ang = base + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * Math.PI * 2 / n;
                    double px = x + Math.cos(ang) * d;
                    double pz = z + Math.sin(ang) * d;
                    if (Math.hypot(px - c.x, pz - c.z) > edge + 0.01) continue;
                    if (pass < 2 && crowded(enc, px, pz)) continue;
                    Double y = floorAt(enc.dim, px, pz, Math.max(top, a.y + 1.2), a.y - 4, pass > 0);
                    if (y != null) return new Vec3(px, y, pz);
                }
            }
        }
        return new Vec3(c.x, a.y, c.z);
    }

    /** 움직이지 않는 보스의 몸 곁 · 다른 묘비 곁 */
    private static boolean crowded(Bosses.Enc enc, double x, double z) {
        for (Bosses.Unit u : enc.units) {
            if (!u.alive || !Bosses.valid(u.boss) || !Bosses.stationary(u)) continue;
            if (Math.hypot(u.boss.getX() - x, u.boss.getZ() - z) < BossKit.bossSize(u.def).half() + 1.2) return true;
        }
        for (Down d : DOWN.values()) if (d.enc == enc && Math.hypot(d.at.x - x, d.at.z - z) < 2.2) return true;
        return false;
    }

    /** (x, z) 에서 위에서 아래로 처음 만나는 바닥의 높이 (위 두 칸이 비어 있어야 · 용암 · 물이면 null — wet 이면 얕은 물은 됨) */
    static Double floorAt(ServerLevel level, double x, double z, double from, double to, boolean wet) {
        for (int y = Mth.floor(from); y >= Mth.floor(to); y--) {
            BlockPos p = BlockPos.containing(x, y, z);
            BlockState s = level.getBlockState(p);
            if (!fluidOk(s, wet)) return null;
            VoxelShape v = s.getCollisionShape(level, p);
            if (v.isEmpty()) continue;
            for (int k = 1; k <= 2; k++) {
                BlockPos q = p.above(k);
                BlockState u = level.getBlockState(q);
                if (!u.getCollisionShape(level, q).isEmpty() || !fluidOk(u, wet && k == 1)) return null;
            }
            return y + v.max(Direction.Axis.Y);
        }
        return null;
    }

    private static boolean fluidOk(BlockState s, boolean wet) {
        return s.getFluidState().isEmpty() || wet && s.getFluidState().is(net.minecraft.tags.FluidTags.WATER);
    }

    // ------------------------------------------------------------ 틱

    /** 보스 틱의 끝 (Bosses.tick) */
    static void tick(long now) {
        if (!SAFE.isEmpty()) safeFx(now);
        if (DOWN.isEmpty()) return;
        Set<Bosses.Enc> fights = new LinkedHashSet<>();
        for (Down d : new ArrayList<>(DOWN.values())) {
            if (DOWN.get(d.id) != d) continue;
            try {
                step(d, now);
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[boss-grave] " + d.name, e);
            }
            if (DOWN.get(d.id) == d) fights.add(d.enc);
        }
        for (Bosses.Enc enc : fights) {
            if (enc.wipeAt <= 0) continue;
            if (!standing(enc).isEmpty()) enc.wipeAt = 0; // 끊겼던 사람이 돌아옴
            else if (now >= enc.wipeAt) Bosses.endEncounter(enc, "wipe");
        }
    }

    private static void step(Down d, long now) {
        if (Bosses.encounterAt(d.enc.a) != d.enc) { // 싸움이 이미 없음 (끝날 때 ended 가 부름 — 안전하게)
            ended(d.enc);
            return;
        }
        ServerPlayer sp = online(d);
        if (sp == null) {
            d.away = true;
            d.backAt = 0;
            return;
        }
        if (d.away && !back(d, sp, now)) return;
        if (BossKit.modeOf(sp) != GameType.SPECTATOR) { // 운영자가 게임 모드를 바꿈: 그대로 둠
            drop(d, sp);
            return;
        }
        Vec3 c = d.enc.center;
        if (sp.level() != d.level || Math.hypot(sp.getX() - c.x, sp.getZ() - c.z) > Arena.arenaSize(d.enc.a).radius() + GONE) {
            moved(d, sp);
            return;
        }
        // 쓰러진 바로 뒤에 들어온 효과 (맞으면 붙는 것) · 늦게 닿는 불: 관전하는 눈을 가리지 않게
        if (!sp.getActiveEffects().isEmpty()) sp.removeAllEffects();
        if (sp.isOnFire()) sp.clearFire();
        if (now - d.since <= 4) Status.clear(sp);
        if (now % 10 == 0) settleStone(d);
        boolean scene = Cutscene.watching(sp);
        if (!scene && d.watched && d.cam != null) sp.connection.send(new ClientboundSetCameraPacket(d.cam)); // 보스 연출이 끝나 카메라가 제 몸으로 돌아왔음
        d.watched = scene;
        if (d.free && !scene) {
            if (d.cam != null) follow(d, sp, now);
            else if (now % 2 == 0) bound(d, sp);
        }
        raise(d, now);
        if (DOWN.get(d.id) == d && now % 10 == 0 && !scene) hud(d, sp);
    }

    /** 묘비 밑의 바닥이 없어졌으면 (무너짐 · 용암) 가까운 바닥으로 */
    private static void settleStone(Down d) {
        Double y = floorAt(d.level, d.at.x, d.at.z, d.at.y + 0.9, d.at.y - 0.6, true);
        if (y != null && Math.abs(y - d.at.y) < 0.3) return;
        Vec3 old = d.at;
        d.at = new Vec3(0, -1.0e6, 0); // 제 자리를 겹침으로 세지 않게
        Vec3 at = ground(d.enc, old);
        d.at = at;
        if (at.distanceTo(old) < 0.3) return;
        d.done = 0;
        if (d.stone != null) d.stone = d.stone.moveTo(at);
    }

    /** 살리기: 묘비 둘레에 서 있는 동료가 있으면 차오르고, 아무도 없으면 도로 줄어듦 (연출을 보는 동안은 멈춤) */
    private static void raise(Down d, long now) {
        if (d.closed || d.stone == null || now - d.since < 20) return;
        ServerPlayer by = null;
        boolean paused = false;
        double best = radius();
        for (ServerPlayer p : standing(d.enc)) {
            double h = BossKit.hdist(p.position(), d.at);
            if (h > radius() || Math.abs(p.getY() - d.at.y) > 2.5) continue;
            if (Cutscene.watching(p)) {
                paused = true;
                continue;
            }
            if (by == null || h < best) {
                by = p;
                best = h;
            }
        }
        d.helper = by == null ? null : by.getUUID();
        if (by != null) d.done = Math.min(need(), d.done + 1);
        else if (!paused && d.done > 0) d.done = Math.max(0, d.done - CFG.numOr("drain", 1));
        d.stone.progress(d.progress(), by != null || d.done > 0 ? (int) Math.ceil((need() - d.done) / 20.0) : 0, by == null ? null : by.position().add(0, 1.1, 0));
        if (d.done >= need()) revive(d, by);
    }

    private static void revive(Down d, ServerPlayer by) {
        Bosses.Enc enc = d.enc;
        ServerPlayer sp = online(d);
        if (sp == null) return;
        enc.revives++;
        revives++;
        rise(d, sp, CFG.numOr("hp", 0.5), true);
        int n = left(enc);
        BossKit.say(enc, "§a[보스] §f" + d.name + "§7님이 다시 일어났습니다 §8· §7남은 부활 §f" + n + "회");
        if (n <= 0) {
            for (Down o : in(enc)) {
                o.closed = true;
                o.done = 0;
                if (o.stone != null) o.stone.close();
            }
        }
    }

    // ------------------------------------------------------------ 일어남

    /** 묘비 자리에서 일어남: 원래 모드 · 체력 몫 hp · guard 초 동안 맞지 않음. light = 부활 · 승리의 빛 */
    private static void rise(Down d, ServerPlayer sp, double hp, boolean light) {
        DOWN.remove(d.id, d);
        unwatch(d, sp);
        d.at = solid(d);
        Vec3 at = d.at;
        sp.setGameMode(d.mode);
        float yaw = BossKit.yawTo(at, faceOf(d));
        sp.teleportTo(d.level, at.x, at.y + 0.02, at.z, Set.of(), yaw, 0F, true);
        sp.setYHeadRot(yaw);
        sp.setYBodyRot(yaw);
        scrub(sp);
        body(d, sp, hp);
        SAFE.put(d.id, Tasks.now() + Math.round(CFG.numOr("guard", 3) * 20));
        d.level.getChunkSource().move(sp);
        if (d.stone != null) d.stone.crumble(light);
        if (light) {
            RuneKit.novaRing(d.level, at, 0.7, 4.5, GOLD, WHITE, Opt.of("life", 0.75));
            RuneKit.skyFlare(d.level, at.add(0, 1.2, 0), 3.2, GOLD, WHITE, Opt.of("life", 0.6));
            SkillFx.fx(d.level, "rpg:shock_ring", at.add(0, 0.12, 0), Opt.of("dir", Vec3.ZERO, "size", 4.2, "life", 0.7, "color", GOLD, "alpha", 0.95));
            d.level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, at.x, at.y + 1, at.z, 50, 0.4, 0.8, 0.4, 0.35);
            BossKit.play(d.level, "item.totem.use", at, 1.15, 0.9);
            BossKit.play(d.level, "block.beacon.activate", at, 1.4, 1.4);
        } else {
            d.level.sendParticles(ParticleTypes.SOUL, at.x, at.y + 0.6, at.z, 16, 0.4, 0.4, 0.4, 0.05);
            BossKit.play(d.level, "block.respawn_anchor.charge", at, 0.9, 1.0);
        }
    }

    static final double[] GOLD = {1.0, 0.80, 0.34};
    static final double[] WHITE = {1.0, 0.97, 0.86};

    /** 되돌릴 몸 (체력 몫 · 들고 있던 칸 · 적어 둔 것 지움) */
    private static void body(Down d, ServerPlayer sp, double hp) {
        sp.setHealth((float) Math.max(1, sp.getMaxHealth() * hp));
        if (sp.getInventory().getSelectedSlot() != d.slot) {
            sp.getInventory().setSelectedSlot(d.slot);
            sp.connection.send(new ClientboundSetHeldSlotPacket(d.slot));
        }
        sp.inventoryMenu.sendAllDataToRemote();
        Props.set(sp, KEY, null);
    }

    /** 일어나서 볼 곳: 보스 (없으면 싸움터 가운데) */
    private static Vec3 faceOf(Down d) {
        for (Bosses.Unit u : d.enc.units) if (u.alive && Bosses.valid(u.boss)) return u.boss.position();
        return d.enc.center;
    }

    /** 싸움이 끝난 뒤의 묘비 자리 (싸움터 블록이 되돌아왔으면 그 위로) */
    private static Vec3 solid(Down d) {
        Double y = floorAt(d.level, d.at.x, d.at.z, d.at.y + 0.9, d.at.y - 0.6, true);
        if (y != null) return new Vec3(d.at.x, y, d.at.z);
        Vec3 old = d.at;
        d.at = new Vec3(0, -1.0e6, 0);
        return ground(d.enc, old);
    }

    /** 이김 (Bosses.bossDied — 보상 · 마지막 연출 앞): 쓰러져 있던 사람도 일어나 함께 */
    static void won(Bosses.Enc enc) {
        for (Down d : in(enc)) {
            ServerPlayer sp = online(d);
            if (sp == null || d.away) lost(d);
            else rise(d, sp, CFG.numOr("hp", 0.5), true);
        }
    }

    /** 싸움이 끝남 (Bosses.cleanup 의 맨 끝 — 전멸 · 초기화): 저마다 쓰러진 자리에서 가득 찬 체력으로. 원 안에서 일어나도 도전 창이 바로 뜨지 않음 */
    static void ended(Bosses.Enc enc) {
        for (Down d : in(enc)) {
            ServerPlayer sp = online(d);
            if (sp == null || d.away) {
                lost(d);
                continue;
            }
            rise(d, sp, 1, false);
            BossFields.settle(enc.a, d.id);
            BossKit.notify(sp, "§7원 밖으로 나갔다가 들어오면 다시 도전할 수 있습니다", 100);
        }
    }

    /** 묘비만 거둠 (사람은 이미 없음) */
    private static void lost(Down d) {
        DOWN.remove(d.id, d);
        if (d.stone != null) d.stone.crumble(false);
    }

    /** 게임 모드가 바뀜 (운영자): 사람은 그대로 두고 묘비만 거둠 */
    private static void drop(Down d, ServerPlayer sp) {
        unwatch(d, sp);
        Props.set(sp, KEY, null);
        lost(d);
    }

    /** 순간이동으로 떠남: 그 자리에서 되돌림 · 싸움에서 빠짐 */
    private static void moved(Down d, ServerPlayer sp) {
        unwatch(d, sp);
        sp.setGameMode(d.mode);
        scrub(sp);
        body(d, sp, 1);
        sp.level().getChunkSource().move(sp);
        d.enc.locked.remove(d.id);
        lost(d);
        BossKit.notify(sp, "§7레이드에서 빠졌습니다 §8· §f싸움이 끝날 때까지 다시 들어갈 수 없습니다", 80);
    }

    /** 그만 보고 나감 (/관전 나가기): 되살아나는 자리 (침대 · 마을) 로 */
    public static boolean leave(ServerPlayer sp) {
        Down d = DOWN.get(sp.getUUID());
        if (d == null) return false;
        moved(d, sp);
        TeleportTransition to = sp.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING);
        sp.teleport(to);
        return true;
    }

    /** 접속이 끊김 · 서버를 끔 (저장 앞): 묘비 자리에 살아 있는 몸으로. 자리는 남아 싸움이 끝나기 전에 들어오면 다시 관전 */
    private static void gone(ServerPlayer sp) {
        SAFE.remove(sp.getUUID());
        Down d = DOWN.get(sp.getUUID());
        if (d == null || d.away) return;
        d.away = true;
        d.backAt = 0;
        d.free = false;
        d.helper = null;
        d.done = 0;
        d.scene = null;
        discardCam(d);
        sp.setCamera(sp);
        sp.setGameMode(d.mode);
        sp.snapTo(d.at.x, d.at.y + 0.02, d.at.z, sp.getYRot(), 0F);
        sp.setHealth(sp.getMaxHealth());
        sp.getInventory().setSelectedSlot(d.slot);
        Props.set(sp, KEY, null);
        if (d.stone != null) d.stone.progress(0, 0, null);
    }

    /** 끊겼던 사람이 그 자리로 돌아옴 → 다시 관전 (다른 곳에 있으면 기다림 — 오래면 빠짐). 관전으로 되돌렸으면 true */
    private static boolean back(Down d, ServerPlayer sp, long now) {
        if (d.backAt == 0) d.backAt = now;
        if (now - d.backAt < 10 || mmorpg.fabric.quest.CharSelectScene.active(sp)) return false;
        if (sp.level() != d.level || sp.position().distanceTo(d.at) > 24) {
            if (now - d.backAt > 200) {
                d.enc.locked.remove(d.id);
                lost(d);
            }
            return false;
        }
        d.away = false;
        scrub(sp);
        remember(sp, d);
        ghost(sp);
        fly(d);
        return true;
    }

    /** 강제 종료 뒤: 관전 모드로 저장된 몸이면 적어 둔 모드 · 자리로 */
    private static void recover(ServerPlayer sp) {
        if (sp.isRemoved() || DOWN.containsKey(sp.getUUID())) return;
        String raw = Props.get(sp, KEY);
        if (raw == null) return;
        Props.set(sp, KEY, null);
        String[] p = raw.split("\\|");
        if (BossKit.modeOf(sp) != GameType.SPECTATOR || p.length < 4) return;
        try {
            sp.setGameMode(GameType.valueOf(p[0]));
            sp.teleportTo(sp.level(), Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]), Set.of(), sp.getYRot(), 0F, true);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[boss-grave] recover " + raw, e);
        }
    }

    private static void remember(ServerPlayer sp, Down d) {
        Props.set(sp, KEY, String.format(Locale.ROOT, "%s|%.2f|%.2f|%.2f", d.mode.name(), d.at.x, d.at.y + 0.02, d.at.z));
    }

    /** 일어난 뒤 맞지 않는 동안: 몸 둘레의 빛 · 시간이 지난 것 치움 */
    private static void safeFx(long now) {
        for (Map.Entry<UUID, Long> e : new ArrayList<>(SAFE.entrySet())) {
            if (now >= e.getValue()) {
                SAFE.remove(e.getKey());
                continue;
            }
            if (now % 3 != 0) continue;
            for (Bosses.Enc enc : Bosses.allEncounters()) {
                ServerPlayer p = enc.dim.getServer().getPlayerList().getPlayer(e.getKey());
                if (p == null || p.level() != enc.dim) continue;
                double a = now * 0.5;
                for (ServerPlayer v : enc.dim.players()) {
                    boolean me = v == p; // 1인칭 눈앞을 가리지 않게 발밑에만
                    double r = me ? 1.15 : 0.75;
                    for (int i = 0; i < 2; i++) {
                        enc.dim.sendParticles(v, ParticleTypes.END_ROD, false, false, p.getX() + Math.cos(a + i * Math.PI) * r, p.getY() + (me ? 0.1 : 0.3 + (now % 30) / 20.0),
                                p.getZ() + Math.sin(a + i * Math.PI) * r, 1, 0, 0.02, 0, 0.005);
                    }
                }
                break;
            }
        }
    }

    // ------------------------------------------------------------ 관전

    /** 연출이 끝남 → 자유롭게 보는 눈 (연출 카메라가 있던 자리에서) */
    private static void fly(Down d) {
        d.scene = null;
        ServerPlayer sp = online(d);
        if (sp == null || d.away || DOWN.get(d.id) != d) return;
        if (d.eye == Vec3.ZERO) {
            d.look = d.at.add(0, 1.05, 0);
            d.eye = d.at.add(0, 3.4, 0);
        }
        d.free = true;
        view(d, sp, d.eye, d.look);
        sp.getAbilities().flying = true;
        sp.onUpdateAbilities();
        hud(d, sp);
    }

    /** 관전하는 눈을 eye 에 · look 을 보게 */
    private static void view(Down d, ServerPlayer sp, Vec3 eye, Vec3 look) {
        float[] r = rot(eye, look);
        sp.teleportTo(d.level, eye.x, eye.y - sp.getEyeHeight(), eye.z, Set.of(), r[0], r[1], false);
    }

    private static float[] rot(Vec3 eye, Vec3 look) {
        double dx = look.x - eye.x;
        double dz = look.z - eye.z;
        return new float[] {(float) (Math.toDegrees(Math.atan2(dz, dx)) - 90), (float) -Math.toDegrees(Math.atan2(look.y - eye.y, Math.max(1e-6, Math.hypot(dx, dz))))};
    }

    /** 자유 시점은 필드 둘레까지만 (조금 벗어나면 부드럽게 밀고, 많이면 옮김) */
    private static void bound(Down d, ServerPlayer sp) {
        Vec3 c = d.enc.center;
        Arena.Size s = Arena.arenaSize(d.enc.a);
        double max = s.radius() + ROAM;
        double low = d.enc.a.y - 1.5;
        double top = d.enc.a.y + s.height() + ROAM;
        double dx = sp.getX() - c.x;
        double dz = sp.getZ() - c.z;
        double r = Math.hypot(dx, dz);
        double y = sp.getY();
        if (r <= max && y >= low && y <= top) return;
        if (r > max + 4 || y < low - 3 || y > top + 4) {
            double k = r > max ? (max - 0.5) / r : 1;
            sp.teleportTo(d.level, c.x + dx * k, Mth.clamp(y, low + 0.5, top - 0.5), c.z + dz * k, Set.of(), sp.getYRot(), sp.getXRot(), false);
            return;
        }
        Kit.launch(sp, r > max ? -dx / r * 0.45 : 0, y < low ? 0.35 : y > top ? -0.35 : 0, r > max ? -dz / r * 0.45 : 0);
    }

    /**
     * 좌클릭 (휘두르기 · 공격 · 관전 패킷 — 믹스인): 관전 중이면 동료를 뒤에서 따라감 → 다음 동료 → 마지막 뒤에는 자유 시점. 관전 중이 아니면 false (평소의 공격)
     */
    public static boolean click(ServerPlayer sp) {
        Down d = DOWN.isEmpty() || sp == null ? null : DOWN.get(sp.getUUID());
        if (d == null) return false;
        long now = Tasks.now();
        if (!d.free || d.away || now - d.clickAt < 5 || Cutscene.watching(sp)) return true;
        d.clickAt = now;
        List<ServerPlayer> up = standing(d.enc);
        int i = -1;
        for (int k = 0; k < up.size(); k++) if (up.get(k).getUUID().equals(d.watch)) i = k;
        if (i + 1 >= up.size()) {
            unfollow(d, sp);
            return true;
        }
        ServerPlayer t = up.get(i + 1);
        d.watch = t.getUUID();
        d.camYaw = t.getYRot();
        d.camAt = now;
        if (d.cam == null || d.cam.isRemoved()) {
            d.cam = EntityTypes.ARMOR_STAND.create(d.level, EntitySpawnReason.TRIGGERED);
            if (d.cam == null) return true;
            d.cam.setInvisible(true);
            d.cam.setNoGravity(true);
            d.cam.setSilent(true);
            d.cam.noPhysics = true;
            d.cam.addTag(Cutscene.TAG);
            aim(d, t);
            d.level.addFreshEntity(d.cam);
            sp.setCamera(d.cam);
        }
        SkillFx.playFor(sp, "ui.button.click", 1.3, 0.4);
        hud(d, sp);
        return true;
    }

    /** 동료를 뒤 위에서 (부드럽게 돌며) 따라감. Shift (바닐라가 카메라를 제 몸으로) · 동료가 쓰러짐 · 나감이면 끝 */
    private static void follow(Down d, ServerPlayer sp, long now) {
        ServerPlayer t = null;
        for (ServerPlayer p : standing(d.enc)) if (p.getUUID().equals(d.watch)) t = p;
        if (t == null || d.cam.isRemoved() || sp.getCamera() != d.cam) {
            unfollow(d, sp);
            return;
        }
        d.camYaw += Mth.wrapDegrees(t.getYRot() - d.camYaw) * 0.16F;
        aim(d, t);
        long k = now - d.camAt;
        if (k <= 8 && k % 2 == 0) sp.connection.send(new ClientboundSetCameraPacket(d.cam)); // 거치대가 클라이언트에 생긴 뒤에도 붙게
    }

    private static void aim(Down d, ServerPlayer t) {
        double a = Math.toRadians(d.camYaw);
        Vec3 f = new Vec3(-Math.sin(a), 0, Math.cos(a));
        Vec3 head = t.position().add(0, 1.7, 0);
        d.eye = clip(d.level, head, head.subtract(f.scale(5.4)).add(0, 2.0, 0), t);
        d.look = head.add(f.scale(3));
        float[] r = rot(d.eye, d.look);
        d.cam.snapTo(d.eye.x, d.eye.y - d.cam.getEyeHeight(), d.eye.z, r[0], r[1]);
        d.cam.setYHeadRot(r[0]);
        d.cam.setYBodyRot(r[0]);
    }

    /** 자유 시점으로 (따라가던 카메라 자리에서) */
    private static void unfollow(Down d, ServerPlayer sp) {
        boolean had = d.cam != null;
        d.watch = null;
        if (!had) return;
        ArmorStand cam = d.cam;
        d.cam = null;
        if (sp.getCamera() != sp) sp.setCamera(sp);
        cam.discard();
        view(d, sp, d.eye, d.look);
        hud(d, sp);
    }

    private static void discardCam(Down d) {
        if (d.cam != null && !d.cam.isRemoved()) d.cam.discard();
        d.cam = null;
        d.watch = null;
    }

    /** 연출 · 따라가기를 모두 끝냄 (일어나기 앞) */
    private static void unwatch(Down d, ServerPlayer sp) {
        d.free = false;
        Cutscene.Run s = d.scene;
        d.scene = null;
        if (s != null) Cutscene.stop(s, false);
        if (sp.getCamera() != sp) sp.setCamera(sp);
        discardCam(d);
        sp.connection.send(new ClientboundSetActionBarTextPacket(Component.empty()));
    }

    /** 화면 아래 한 줄 (다른 알림이 떠 있으면 쉼) */
    private static void hud(Down d, ServerPlayer sp) {
        if (!Notify.actionbarFree(sp)) return;
        String t;
        int rgb = 0xDCE6F2;
        ServerPlayer by = d.helper == null ? null : d.level.getServer().getPlayerList().getPlayer(d.helper);
        ServerPlayer seen = d.watch == null ? null : d.level.getServer().getPlayerList().getPlayer(d.watch);
        if (d.enc.wipeAt > 0) t = "";
        else if (by != null) {
            t = by.getPlainTextName() + "님이 살리는 중 · " + (int) Math.ceil((need() - d.done) / 20.0);
            rgb = 0xFFD873;
        } else if (seen != null) t = seen.getPlainTextName() + " · 좌클릭 다음 · Shift 자유 시점";
        else t = "관전 중 · 남은 부활 " + left(d.enc) + " · 좌클릭 동료 시점";
        sp.connection.send(new ClientboundSetActionBarTextPacket(Cutscene.bottomText(t, rgb)));
    }

    // ------------------------------------------------------------ 시험

    /** 시험 · 영상: 쓰러진 사람 수 */
    public static int count() {
        return DOWN.size();
    }

    /** 시험: 따라가는 동료 (없으면 null) */
    public static UUID watching(ServerPlayer sp) {
        Down d = DOWN.get(sp.getUUID());
        return d == null || d.cam == null ? null : d.watch;
    }

    /** 시험: 연출을 건너뛰고 바로 관전 */
    public static void testSkipScene(ServerPlayer sp) {
        Down d = DOWN.get(sp.getUUID());
        if (d != null && d.scene != null) Cutscene.skip(sp);
    }
}
