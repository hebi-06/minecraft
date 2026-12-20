package mmorpg.fabric.field;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ChunkAttachment;
import eu.pb4.polymer.virtualentity.api.elements.BlockDisplayElement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import mmorpg.core.field.HelGateDesign;
import mmorpg.fabric.BedrockText;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Props;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.boss.Arena;
import mmorpg.fabric.boss.BossFields;
import mmorpg.fabric.boss.BossKit;
import mmorpg.fabric.npc.NpcData;
import mmorpg.fabric.skill.Kit;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Brightness;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 헬헤임 신전 문 (2026-12-04 사용자 "B로 하자" — 궁전 · 헬그린드를 없앤 뒤 7장 무대: 7-2 "다리 끝 … 굳게 닫힌 신전 문에 뿔 자국이 가득하다" → 뿔피리를 불면
 * "신전 문이 안쪽으로 천천히 열린다", 7-3 · 7-7 "신전 안" = 싸움 원). 위상 (claude/map-layout.md 5절 — 사람마다 다른 것은 표시 엔티티 · 입자 · 밀어냄으로만):
 * <ul>
 * <li>플레이어 속성 {@link #KEY} = {@link #CLOSED} (7-2 진행 중 — 이야기 퀘스트가 {@link #close} 로 정함) 인 사람에게만 싸움 원 남쪽 끝 (망자의 길이 원에 닿는 곳)
 * 에 문이 보임 (Polymer 가상 표시 엔티티 — 보는 사람 걸러내기, 모양은 core {@link HelGateDesign}). 다른 사람에게는 지금처럼 건물 없는 영역.</li>
 * <li>닫힌 동안: 그 사람에게만 원 둘레 봉인 고리 (영혼 불 · 청록 먼지) · 문 둘레 서늘한 입자, 원 안으로 들어가려 하면 밀려남 (기둥 · 문짝도 밀어냄), 원에 들어가도 도전 창
 * 없음 (BossFields.sealed).</li>
 * <li>문 앞에서 거수의 뿔피리 ({@link #horn}) 를 불면 ({@link #blow}): 뿔피리 소리가 망자의 길을 따라 메아리 → 뿔 자국이 차례로 영혼 빛 → 틈이 빛남 → 봉인이 솟았다
 * 흩어짐 → 문짝이 안쪽으로 천천히 열림 (6 걸음) → 위에서부터 영혼 가루로 흩어져 사라짐. 속성 = {@link #OPENED}, 끝나면 {@link #onOpened} (7-2 완료).</li>
 * <li>흔들림 약하게 (7-2 "뿔피리 소리가 다리를 따라 길게 울린다 — 흔들림 약하게"): 이야기 쓰는 법 (claude/quest-story-ch0-1.md — 2026-11-18 사용자) 대로 연출 밖에서는
 * 카메라를 빼앗지 않고 시선만 8틱 아주 조금 (상대 회전 순간이동 — 합이 0 이라 원래 시선으로 돌아옴). 스킬 · 보스의 화면 흔들림 (RpgNet.shake) 은 그대로 끔.</li>
 * </ul>
 * 시험 · 운영: /helgate close · open · clear · horn · status [대상].
 */
public final class HelGate {
    private HelGate() {}

    /** 플레이어 속성 (Props — 죽어도 그대로) 과 값 */
    public static final String KEY = "rpg:phase:hel_gate";
    public static final String CLOSED = "closed";
    public static final String OPENED = "opened";
    /** 뿔피리 표시 (아이템 CUSTOM_DATA) */
    static final String HORN_TAG = "rpg_hel_horn";

    /** 문을 연 뒤 (7-2 완료 — 이야기 퀘스트가 끼움) */
    public static Consumer<ServerPlayer> onOpened = p -> {};

    /** 문을 띄우는 거리 · 거두는 거리 (문 가운데에서) */
    static final double SHOW = 112;
    static final double HIDE = 144;
    /** 봉인 고리 반지름 = 원 반지름 + SEAL (문짝 면과 같은 줄) */
    static final double SEAL = 1.5;
    /** 사람 몸 반 너비 (밀어낼 때) */
    static final double BODY = 0.3;

    /** 열림 연출 (뿔피리를 분 뒤 틱): 뿔 자국 (무리마다 MARK_GAP) → 틈 → 봉인 풀림 → 문 6 걸음 → 사라짐 (위에서부터) → 끝 */
    static final int T_MARK = 6;
    static final int MARK_GAP = 4;
    static final int T_SEAM = 50;
    static final int T_UNSEAL = 58;
    static final int T_OPEN = 66;
    static final int OPEN_STEPS = 6;
    static final int OPEN_STEP = 10;
    static final int T_FADE = T_OPEN + OPEN_STEPS * OPEN_STEP + 14;
    static final int FADE_SPAN = 44;
    static final int FADE_LIFE = 10;
    static final int T_END = T_FADE + FADE_SPAN + FADE_LIFE + 6;

    /** 흔들림 약하게: 뿔피리를 분 뒤 이 틱부터 NUDGE 의 틱마다 시선을 (가로 · 세로 도) 만큼 돌림 */
    static final int T_NUDGE = 2;
    static final float[][] NUDGE = nudges(8, 0.9, 0.55);

    /** 시선 흔들림 (n 틱 · 가로 · 세로 최대 도): 줄어드는 사인 꼴의 자리 → 틱마다 바뀜 (끝 자리 0 — 합이 0) */
    static float[][] nudges(int n, double yaw, double pitch) {
        float[][] d = new float[n][2];
        double py = 0;
        double pp = 0;
        for (int i = 1; i <= n; i++) {
            double k = 1 - i / (double) n;
            double oy = yaw * Math.sin(Math.PI * i / 2) * k;
            double op = pitch * Math.sin(Math.PI * i / 2 + 1.2) * k;
            d[i - 1][0] = (float) (oy - py);
            d[i - 1][1] = (float) (op - pp);
            py = oy;
            pp = op;
        }
        return d;
    }

    /**
     * 영혼 빛 (뿔 자국 · 틈이 빛날 때 — 늘 밝게): 흰 문짝의 자국은 짙은 청록, 검은 문짝의 자국 · 틈은 밝은 청록 (2026-12-04 CI 47298998370 사진 — 바다 랜턴은 가는
     * 줄이 흰빛으로 보여 흰 문짝에서 자국이 사라져 보였음)
     */
    static final String LIT_PALE = "minecraft:cyan_concrete";
    static final String LIT_DARK = "minecraft:diamond_block";
    static final int TEAL = 0x56E0E8;

    private static final Map<UUID, Gate> GATES = new HashMap<>();
    /** 접속한 사람 가운데 속성이 CLOSED 인 사람 */
    private static final Set<UUID> CLOSED_NOW = new HashSet<>();
    private static final Map<UUID, Long> WARNED = new HashMap<>();
    private static final Map<UUID, Long> HORN_AT = new HashMap<>();
    private static boolean initialized;

    /** FieldWorld.init: 틱 · 뿔피리 · 접속 · 명령 · BossFields 의 도전 창 막기 */
    static void init() {
        if (initialized) return;
        initialized = true;
        ServerTickEvents.END_SERVER_TICK.register(HelGate::tick);
        UseItemCallback.EVENT.register(HelGate::onUse);
        ServerPlayConnectionEvents.JOIN.register((h, sender, server) -> refresh(h.player));
        ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> leave(h.player));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (Gate g : new ArrayList<>(GATES.values())) g.end();
            GATES.clear();
            CLOSED_NOW.clear();
        });
        CommandRegistrationCallback.EVENT.register((d, ra, env) -> register(d));
        BossFields.sealed = (p, a) -> "hel".equals(a.key) && sealed(p);
    }

    // ------------------------------------------------------------ 상태

    /** 그 사람의 위상 (null = 없음 · CLOSED · OPENED) */
    public static String state(ServerPlayer p) {
        return Props.get(p, KEY);
    }

    /** 7-2 를 받음: 문이 닫힌 채 보임 (이미 연 사람도 다시 닫힘 — 시험 · 운영) */
    public static void close(ServerPlayer p) {
        Gate g = GATES.remove(p.getUUID());
        if (g != null) g.end();
        Props.set(p, KEY, CLOSED);
        CLOSED_NOW.add(p.getUUID());
    }

    /** 위상을 지움 (문 · 봉인 없음 — 7장 전과 같음) */
    public static void clear(ServerPlayer p) {
        Gate g = GATES.remove(p.getUUID());
        if (g != null) {
            g.fire();
            g.end();
        }
        Props.set(p, KEY, null);
        CLOSED_NOW.remove(p.getUUID());
    }

    /** 봉인되어 원에 못 들어가는지 (닫힘 · 여는 중이면 봉인이 풀리기 전까지) */
    public static boolean sealed(ServerPlayer p) {
        if (!CLOSED_NOW.contains(p.getUUID())) {
            Gate g = GATES.get(p.getUUID());
            return g != null && g.openAt >= 0 && g.age - g.openAt < T_UNSEAL;
        }
        return true;
    }

    static void refresh(ServerPlayer p) {
        if (CLOSED.equals(state(p))) CLOSED_NOW.add(p.getUUID());
        else CLOSED_NOW.remove(p.getUUID());
    }

    static void leave(ServerPlayer p) {
        UUID u = p.getUUID();
        Gate g = GATES.remove(u);
        if (g != null) {
            g.fire();
            g.end();
        }
        CLOSED_NOW.remove(u);
        WARNED.remove(u);
        HORN_AT.remove(u);
    }

    // ------------------------------------------------------------ 자리

    /**
     * 문 자리: 헬의 보스 필드 (지어진 제단 자리 · 같은 세계 · 가장 가까운 것). origin = 문 틀 원점 (제단 칸 x, 바닥 위 첫 칸 y, z + 원 반지름 + 1 — 칸 모서리),
     * anchor = 표시 엔티티의 자리 (문 앞 망자의 길 위 빈 칸 — 표시 엔티티의 밝기는 이 칸의 빛)
     */
    public record Spot(ServerLevel level, Arena.Altar altar, Vec3 center, int radius, Vec3 origin, Vec3 anchor) {
        /** 문 틀 좌표 → 세계 */
        public Vec3 world(double x, double y, double z) {
            return origin.add(x, y, z);
        }

        /** 문 가운데 (세계) */
        public Vec3 gateCenter() {
            return world(HelGateDesign.SEAM_X, HelGateDesign.DOOR_H / 2, 1);
        }
    }

    /** 그 사람 세계의 헬 보스 필드 문 자리 (없으면 null) */
    public static Spot spot(ServerPlayer p) {
        ServerLevel level = p.level();
        String dim = NpcData.dimId(level);
        Spot best = null;
        double bd = Double.MAX_VALUE;
        for (Arena.Altar a : Arena.altars()) {
            if (!a.field || !a.built || !"hel".equals(a.key) || !a.dim.equals(dim)) continue;
            int R = Arena.arenaSize(a).radius();
            Vec3 o = new Vec3(a.x, a.y, a.z + R + 1);
            double d = p.position().distanceToSqr(o);
            if (d >= bd) continue;
            bd = d;
            best = new Spot(level, a, Arena.arenaCenter(a), R, o, o.add(HelGateDesign.SEAM_X, 1.2, 3.0));
        }
        return best;
    }

    // ------------------------------------------------------------ 뿔피리

    /** 거수의 뿔피리 (7-2 — 하랄이 공허 거수의 뿔을 깎아 만듦): 염소 뿔 · 이름 · 설명 · 표시 */
    public static ItemStack horn() {
        ItemStack st = new ItemStack(Items.GOAT_HORN);
        // 2026-12-20 그림: 하랄이 깎은 검보라 거수의 뿔 (tools/ch7_horn.py — 바닐라 염소 뿔 그림 대신)
        st.set(DataComponents.ITEM_MODEL, mmorpg.fabric.Mmorpg.rpg("story/behemoth_horn"));
        st.set(DataComponents.CUSTOM_NAME, text("§b거수의 뿔피리"));
        st.set(DataComponents.LORE, new ItemLore(List.of(text("§7하랄이 공허 거수의 뿔을 깎아 만든 뿔피리"), text("§7망자의 문은 소리로 두드린다"),
                text("§8신전 문 앞에서 불기 (누르기)"))));
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(HORN_TAG, true);
        st.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return st;
    }

    public static boolean isHorn(ItemStack st) {
        if (st == null || st.isEmpty() || !st.is(Items.GOAT_HORN)) return false;
        CustomData d = st.get(DataComponents.CUSTOM_DATA);
        return d != null && d.copyTag().getBooleanOr(HORN_TAG, false);
    }

    public static boolean hasHorn(ServerPlayer p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (isHorn(p.getInventory().getItem(i))) return true;
        return false;
    }

    private static Component text(String s) {
        return Component.literal(BedrockText.toJava(s)).withStyle(st -> st.withItalic(false));
    }

    /** 뿔피리 쓰기: 바닐라 악기 소리가 있으면 바닐라가 불고 (손에 들어 부는 모습 · 재사용 대기), 없으면 여기서 소리. 문 앞이면 열림 */
    static InteractionResult onUse(Player player, Level level, InteractionHand hand) {
        if (level.isClientSide() || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        ItemStack st = player.getItemInHand(hand);
        if (!isHorn(st)) return InteractionResult.PASS;
        boolean vanilla = st.has(DataComponents.INSTRUMENT);
        long now = Tasks.now();
        Long last = HORN_AT.get(sp.getUUID());
        if (last != null && now - last < 40) return vanilla ? InteractionResult.PASS : InteractionResult.FAIL;
        HORN_AT.put(sp.getUUID(), now);
        if (!vanilla) sound(sp.level(), "item.goat_horn.sound.0", sp.getEyePosition(), 3.0, 0.85);
        blow(sp);
        return vanilla ? InteractionResult.PASS : InteractionResult.SUCCESS;
    }

    /** 뿔피리를 붊: 닫힌 사람이 문 앞 (망자의 길 위 — 문에서 14칸 안) 이면 문을 엶. 연 것인지 */
    public static boolean blow(ServerPlayer p) {
        if (!CLOSED_NOW.contains(p.getUUID())) return false;
        Spot s = spot(p);
        if (s == null) return false;
        double lx = p.getX() - s.origin().x;
        double lz = p.getZ() - s.origin().z;
        boolean front = lx >= HelGateDesign.PILLAR_W0 - 1.5 && lx <= HelGateDesign.PILLAR_E1 + 1.5 && lz >= HelGateDesign.LEAF_Z1 + 0.2 && lz <= 14
                && Math.abs(p.getY() - s.origin().y) < 4;
        if (!front) {
            if (p.position().distanceTo(s.gateCenter()) < 90) Notify.notify(p, "§7뿔피리 소리가 흩어집니다 §8· §f신전 문 앞에서 불어 보세요", 70);
            return false;
        }
        return open(p);
    }

    /** 문을 엶 (자리 확인 없이 — 이야기 · 시험): 닫힌 사람이면 속성 = OPENED, 가까우면 연출 (끝나면 onOpened), 멀면 바로 onOpened */
    public static boolean open(ServerPlayer p) {
        if (!CLOSED.equals(state(p))) return false;
        Props.set(p, KEY, OPENED);
        CLOSED_NOW.remove(p.getUUID());
        Gate g = GATES.get(p.getUUID());
        if (g == null) {
            Spot s = spot(p);
            if (s != null && p.position().distanceTo(s.gateCenter()) < SHOW && s.level().isLoaded(BlockPos.containing(s.anchor()))) g = show(p, s);
        }
        if (g == null) {
            fireOpened(p);
            return true;
        }
        g.openAt = g.age;
        return true;
    }

    static void fireOpened(ServerPlayer p) {
        try {
            onOpened.accept(p);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[hel-gate] onOpened", e);
        }
    }

    // ------------------------------------------------------------ 틱

    static void tick(MinecraftServer server) {
        if (CLOSED_NOW.isEmpty() && GATES.isEmpty()) return;
        long now = Tasks.now();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            UUID u = p.getUUID();
            Gate g = GATES.get(u);
            boolean closed = CLOSED_NOW.contains(u);
            if (!closed && g == null) continue;
            try {
                tickPlayer(p, g, closed, now);
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[hel-gate] tick " + p.getName().getString(), e);
            }
        }
        // 끝난 · 주인이 없는 문
        GATES.values().removeIf(g -> {
            if (!g.ended && server.getPlayerList().getPlayer(g.owner) != null) return false;
            g.end();
            return true;
        });
        if (now % 1200 == 0) {
            WARNED.entrySet().removeIf(e -> now - e.getValue() > 1200);
            HORN_AT.entrySet().removeIf(e -> now - e.getValue() > 1200);
        }
    }

    private static void tickPlayer(ServerPlayer p, Gate g, boolean closed, long now) {
        Spot s = g != null ? g.spot : spot(p);
        if (g != null && (p.level() != g.spot.level() || g.ended)) {
            g.fire();
            g.end();
            GATES.remove(p.getUUID());
            g = null;
            s = spot(p);
        }
        if (s == null) return;
        double d = p.position().distanceTo(s.gateCenter());
        if (g == null) {
            if (!closed || d > SHOW || !s.level().isLoaded(BlockPos.containing(s.anchor()))) return;
            g = show(p, s);
        } else if (d > HIDE) {
            g.fire();
            g.end();
            GATES.remove(p.getUUID());
            return;
        }
        boolean opening = g.openAt >= 0;
        int since = opening ? g.age - g.openAt : -1;
        boolean seal = closed || opening && since < T_UNSEAL;
        if (seal) {
            push(p, s, now);
            if (now % 10 == 0 && d < s.radius() + 70) ring(p, s, now);
        }
        if (closed && now % 10 == 5 && d < 48) ambient(p, s, now);
        if (closed && !g.noted && d < 30) {
            g.noted = true;
            Notify.notify(p, "§3굳게 닫힌 신전 문 §8· §7문에 뿔 자국이 가득하다", 100);
            if (hasHorn(p)) Tasks.later(70, () -> {
                if (!p.isRemoved() && CLOSED_NOW.contains(p.getUUID())) Notify.notify(p, "§7문 앞에서 §b거수의 뿔피리§7를 불어 보세요", 90);
            });
        }
    }

    /** 문을 띄움 (그 사람에게만) */
    static Gate show(ServerPlayer p, Spot s) {
        Gate g = new Gate(p.getUUID(), s);
        g.build();
        ChunkAttachment.ofTicking(g, s.level(), s.anchor());
        GATES.put(p.getUUID(), g);
        return g;
    }

    // ------------------------------------------------------------ 봉인 · 밀어냄

    /**
     * 봉인 (닫힌 동안): 원 (반지름 R + SEAL) 안으로 들어오면 밖으로 (깊으면 바로 옮김), 기둥 · 문짝 상자에 들어오면 가까운 면으로 (문짝은 늘 앞쪽 — 망자의 길로).
     * 관전 · 크리에이티브는 그대로 (짓는 운영자 · 사진첩)
     */
    static void push(ServerPlayer p, Spot s, long now) {
        GameType gm = p.gameMode.getGameModeForPlayer();
        if (gm == GameType.SPECTATOR || gm == GameType.CREATIVE || !p.isAlive()) return;
        Arena.Size size = Arena.arenaSize(s.altar());
        if (p.getY() < s.altar().y - 3 || p.getY() > s.altar().y + size.height() + 1) return;
        Vec3 c = s.center();
        double r = Math.hypot(p.getX() - c.x, p.getZ() - c.z);
        double Rs = s.radius() + SEAL;
        if (r > Rs + 12) return;
        double lx = p.getX() - s.origin().x;
        double ly = p.getY() - s.origin().y;
        double lz = p.getZ() - s.origin().z;
        // 기둥 · 문짝
        double[][] solids = HelGateDesign.solids();
        for (int i = 0; i < solids.length; i++) {
            double[] b = solids[i];
            if (ly > b[4] || ly < -1.5) continue;
            double x0 = b[0] - BODY;
            double z0 = b[1] - BODY;
            double x1 = b[2] + BODY;
            double z1 = b[3] + BODY;
            if (lx <= x0 || lx >= x1 || lz <= z0 || lz >= z1) continue;
            boolean door = i == solids.length - 1;
            double[] pen = {lx - x0, x1 - lx, lz - z0, z1 - lz};
            int k = 3;
            if (!door) for (int j = 0; j < 4; j++) if (pen[j] < pen[k]) k = j;
            double[] dir = {k == 0 ? -1 : k == 1 ? 1 : 0, k == 2 ? -1 : k == 3 ? 1 : 0};
            if (pen[k] > 0.45) BossKit.teleport(p, new Vec3(p.getX() + dir[0] * (pen[k] + 0.05), p.getY(), p.getZ() + dir[1] * (pen[k] + 0.05)));
            else Kit.launch(p, dir[0] * 0.32, 0.05, dir[1] * 0.32);
            if (door) warn(p, s, now);
            return;
        }
        if (r >= Rs + BODY) return;
        double ux = r < 0.01 ? 0 : (p.getX() - c.x) / r;
        double uz = r < 0.01 ? 1 : (p.getZ() - c.z) / r;
        if (r < Rs - 1.2) BossKit.teleport(p, new Vec3(c.x + ux * (Rs + 2.5), s.altar().y + 0.05, c.z + uz * (Rs + 2.5)));
        else Kit.launch(p, ux * 0.55, 0.15, uz * 0.55);
        Vec3 at = new Vec3(c.x + ux * Rs, p.getY() + 1, c.z + uz * Rs);
        s.level().sendParticles(p, ParticleTypes.SOUL_FIRE_FLAME, true, false, at.x, at.y, at.z, 12, 0.25, 0.6, 0.25, 0.03);
        warn(p, s, now);
    }

    private static void warn(ServerPlayer p, Spot s, long now) {
        Long last = WARNED.get(p.getUUID());
        if (last != null && now - last < 50) return;
        WARNED.put(p.getUUID(), now);
        Notify.notify(p, "§3신전이 굳게 봉인되어 있습니다" + (hasHorn(p) ? " §8· §7문 앞에서 뿔피리를 불어 보세요" : ""), 60);
        sound(p, "block.respawn_anchor.deplete", s.gateCenter(), 0.7, 0.8);
    }

    /** 봉인 고리 (그 사람에게만 · 10틱마다): 원 둘레 (R + SEAL) 바닥 영혼 불 + 청록 먼지 두 줄 (번갈아), 문 뒤는 비움 */
    static void ring(ServerPlayer p, Spot s, long now) {
        Vec3 c = s.center();
        double Rs = s.radius() + SEAL;
        DustParticleOptions dust = new DustParticleOptions(TEAL, 1.4F);
        int n = (int) Math.round(Math.PI * 2 * Rs / 1.7);
        long phase = now / 10;
        for (int i = 0; i < n; i++) {
            double ang = Math.PI * 2 * (i + (phase % 2) * 0.5) / n;
            double x = c.x + Math.cos(ang) * Rs;
            double z = c.z + Math.sin(ang) * Rs;
            double lx = x - s.origin().x;
            if (z > c.z && lx > HelGateDesign.PILLAR_W0 - 0.5 && lx < HelGateDesign.PILLAR_E1 + 0.5) continue;
            s.level().sendParticles(p, ParticleTypes.SOUL_FIRE_FLAME, true, false, x, c.y + 0.1, z, 1, 0.05, 0.1, 0.05, 0.015);
            s.level().sendParticles(p, dust, true, false, x, c.y + 0.7 + (i % 2) * 0.9, z, 1, 0.05, 0.25, 0.05, 0);
        }
    }

    /** 닫힌 문 둘레 (그 사람에게만): 문짝 밑의 서늘한 김 · 틈의 영혼 · 들보에서 떨어지는 눈, 가끔 먼 신음 */
    static void ambient(ServerPlayer p, Spot s, long now) {
        ServerLevel level = s.level();
        Vec3 base = s.world(HelGateDesign.SEAM_X, 0.15, HelGateDesign.LEAF_Z1 + 0.3);
        level.sendParticles(p, ParticleTypes.WHITE_ASH, true, false, base.x, base.y, base.z, 6, 2.6, 0.05, 0.25, 0.01);
        level.sendParticles(p, ParticleTypes.SNOWFLAKE, true, false, base.x, s.origin().y + HelGateDesign.DOOR_H - 0.2, s.origin().z + 2.1, 3, 3.0, 0.1, 0.3, 0.01);
        if (now % 40 == 5) {
            Vec3 seam = s.world(HelGateDesign.SEAM_X, 1 + (now / 40 % 7), HelGateDesign.LEAF_Z1 + 0.1);
            level.sendParticles(p, ParticleTypes.SOUL, true, false, seam.x, seam.y, seam.z, 1, 0.02, 0.3, 0.05, 0.01);
        }
        if (now % 200 == 5) sound(p, "ambient.soul_sand_valley.additions", s.gateCenter(), 0.7, 0.8);
    }

    // ------------------------------------------------------------ 소리

    static SoundEvent soundOf(String id) {
        Identifier rl = Identifier.withDefaultNamespace(id);
        return BuiltInRegistries.SOUND_EVENT.containsKey(rl) ? BuiltInRegistries.SOUND_EVENT.getValue(rl) : null;
    }

    /** 그 사람에게만 · 그 자리에서 */
    static void sound(ServerPlayer p, String id, Vec3 at, double volume, double pitch) {
        SoundEvent s = soundOf(id);
        if (s == null) return;
        Holder<SoundEvent> h = BuiltInRegistries.SOUND_EVENT.wrapAsHolder(s);
        p.connection.send(new ClientboundSoundPacket(h, SoundSource.AMBIENT, at.x, at.y, at.z, (float) volume, (float) pitch, p.getRandom().nextLong()));
    }

    /** 둘레 모두에게 */
    static void sound(ServerLevel level, String id, Vec3 at, double volume, double pitch) {
        SoundEvent s = soundOf(id);
        if (s != null) level.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, (float) volume, (float) pitch);
    }

    // ------------------------------------------------------------ 문 (표시 엔티티)

    /** 상자 하나의 표시와 지금 모습 (문 틀 좌표) */
    static final class Piece {
        final HelGateDesign.Part part;
        final BlockDisplayElement e;
        /** 가운데 (문 틀) · 회전 · 크기 */
        Vector3f center;
        Quaternionf rot;
        Vector3f size;
        /** 사라지기 시작하는 연출 틱 */
        int fadeAt;
        boolean gone;

        Piece(HelGateDesign.Part part, BlockState state) {
            this.part = part;
            this.e = new BlockDisplayElement(state);
            this.center = new Vector3f((float) part.x(), (float) part.y(), (float) part.z());
            this.rot = new Quaternionf().rotateZ((float) part.rotZ());
            this.size = new Vector3f((float) part.sx(), (float) part.sy(), (float) part.sz());
            e.setViewRange(3F);
            e.setShadowRadius(0F);
            if (part.glow()) e.setBrightness(Brightness.FULL_BRIGHT);
        }
    }

    /** 그 사람에게만 보이는 문 하나 (Polymer 가상 표시 엔티티 묶음 — 문 앞 길 위 칸에 붙음) */
    static final class Gate extends ElementHolder {
        final UUID owner;
        final Spot spot;
        final List<Piece> pieces = new ArrayList<>();
        int age;
        /** 열림 연출을 시작한 나이 (−1 = 닫힘) */
        int openAt = -1;
        boolean ended;
        boolean fired;
        /** "굳게 닫힌 신전 문" 알림을 보였는지 */
        boolean noted;

        Gate(UUID owner, Spot spot) {
            this.owner = owner;
            this.spot = spot;
        }

        void build() {
            List<HelGateDesign.Part> parts = HelGateDesign.parts();
            // 사라지는 차례: 위에서부터 (높이 + 조금의 흔들림)
            List<Piece> order = new ArrayList<>();
            for (HelGateDesign.Part part : parts) {
                Piece pc = new Piece(part, FieldPieces.state(part.block()));
                pieces.add(pc);
                order.add(pc);
                apply(pc, 0);
                addElement(pc.e);
            }
            order.sort((a, b) -> Double.compare(b.center.y + jitter(b), a.center.y + jitter(a)));
            for (int i = 0; i < order.size(); i++) order.get(i).fadeAt = T_FADE + (int) Math.round(FADE_SPAN * i / (double) Math.max(1, order.size() - 1));
        }

        static double jitter(Piece p) {
            double h = Math.sin(p.part.x() * 12.9898 + p.part.y() * 78.233 + p.part.z() * 37.719) * 43758.5453;
            return (h - Math.floor(h)) * 1.6;
        }

        /** 상자를 지금 모습으로 (ticks 틱 보간) — 가운데가 그 자리에 오게 옮김 = 가운데 − 회전 (크기 / 2), 자리 기준은 anchor */
        void apply(Piece pc, int ticks) {
            Vec3 a = spot.anchor().subtract(spot.origin());
            Vector3f half = new Vector3f(pc.size).mul(0.5F);
            Vector3f t = new Vector3f(pc.center).sub((float) a.x, (float) a.y, (float) a.z).sub(new Quaternionf(pc.rot).transform(half));
            pc.e.setInterpolationDuration(Math.max(0, ticks));
            pc.e.setTranslation(t);
            pc.e.setLeftRotation(new Quaternionf(pc.rot));
            pc.e.setScale(new Vector3f(pc.size));
            pc.e.startInterpolationIfDirty();
        }

        /** 이 문을 보는 사람 = 주인뿐 */
        boolean sees(UUID viewer) {
            return owner.equals(viewer);
        }

        @Override
        public boolean startWatching(ServerGamePacketListenerImpl player) {
            if (!sees(player.getPlayer().getUUID())) return false;
            return super.startWatching(player);
        }

        @Override
        protected void onTick() {
            if (ended) return;
            if (openAt >= 0) {
                try {
                    step(age - openAt);
                } catch (RuntimeException e) {
                    Mmorpg.LOG.warn("[hel-gate] open", e);
                    fire();
                    end();
                }
            }
            age++;
        }

        ServerPlayer player() {
            return spot.level().getServer().getPlayerList().getPlayer(owner);
        }

        /** 열림 연출 한 틱 (t = 뿔피리를 분 뒤 틱) */
        void step(int t) {
            ServerPlayer p = player();
            if (p == null) {
                fire();
                end();
                return;
            }
            ServerLevel level = spot.level();
            if (t == 0) echo(p);
            if (t >= T_NUDGE && t < T_NUDGE + NUDGE.length) {
                float[] d = NUDGE[t - T_NUDGE];
                p.teleportTo(p.level(), 0, 0, 0, Relative.ALL, d[0], d[1], false);
            }
            // 뿔 자국이 차례로 영혼 빛
            for (int m = 1; m <= HelGateDesign.MARKS; m++) {
                if (t != T_MARK + (m - 1) * MARK_GAP) continue;
                Vec3 mc = null;
                for (Piece pc : pieces) {
                    if (pc.part.mark() != m) continue;
                    lit(pc);
                    if (mc == null) mc = world(pc);
                }
                if (mc != null) {
                    level.sendParticles(p, ParticleTypes.SOUL, true, false, mc.x, mc.y, mc.z + 0.2, 6, 0.25, 0.3, 0.1, 0.02);
                    sound(p, "block.amethyst_block.chime", mc, 1.2, 0.5 + 0.03 * m);
                }
            }
            if (t == T_SEAM) {
                for (Piece pc : pieces) {
                    if (pc.part.group() == HelGateDesign.Group.SEAM) lit(pc);
                    if (pc.part.block().equals("minecraft:gold_block")) pc.e.setBrightness(Brightness.FULL_BRIGHT);
                }
                Vec3 sc = spot.world(HelGateDesign.SEAM_X, HelGateDesign.DOOR_H / 2, HelGateDesign.LEAF_Z1 + 0.2);
                level.sendParticles(p, ParticleTypes.END_ROD, true, false, sc.x, sc.y, sc.z, 30, 0.04, HelGateDesign.DOOR_H / 3, 0.05, 0.01);
                sound(p, "block.beacon.activate", sc, 1.0, 0.6);
            }
            if (t == T_UNSEAL) unseal(p);
            if (t >= T_OPEN && t <= T_OPEN + OPEN_STEPS * OPEN_STEP && (t - T_OPEN) % OPEN_STEP == 0) swing(p, (t - T_OPEN) / OPEN_STEP);
            // 사라짐 (위에서부터 — 하나는 FADE_LIFE 틱에 줄어들어 거둠)
            if (t >= T_FADE) {
                int puffs = 0;
                for (Piece pc : pieces) {
                    if (pc.gone) continue;
                    if (t == pc.fadeAt) {
                        pc.size = new Vector3f(0.001F);
                        apply(pc, FADE_LIFE);
                        if (puffs++ % 3 == 0) {
                            Vec3 w = world(pc);
                            level.sendParticles(p, ParticleTypes.SOUL, true, false, w.x, w.y, w.z, 1, 0.15, 0.15, 0.15, 0.02);
                            level.sendParticles(p, ParticleTypes.WHITE_ASH, true, false, w.x, w.y, w.z, 3, 0.25, 0.25, 0.25, 0.01);
                        }
                    } else if (t == pc.fadeAt + FADE_LIFE + 1) {
                        pc.gone = true;
                        removeElement(pc.e);
                    }
                }
                if ((t - T_FADE) % 8 == 0 && t < T_FADE + FADE_SPAN) sound(p, "particle.soul_escape", spot.gateCenter(), 1.4, 0.7 + 0.1 * ((t - T_FADE) / 8 % 4));
            }
            if (t >= T_END) {
                Notify.notify(p, "§3신전 문이 열렸습니다", 80);
                fire();
                end();
            }
        }

        /** 뿔피리 메아리: 망자의 길을 따라 남쪽 (걀라르 다리 쪽) 으로 세 번 — 점점 멀고 작게 */
        void echo(ServerPlayer p) {
            // 틱 · 남쪽 거리 · 크기 (크기 × 16칸까지 들림 — 멀수록 작게 들림: 약 0.44 · 0.29 · 0.19)
            double[][] at = {{14, 18, 2.0}, {30, 34, 3.0}, {48, 52, 4.0}};
            for (double[] e : at) {
                Tasks.later((int) e[0], () -> {
                    if (p.isRemoved()) return;
                    sound(p, "item.goat_horn.sound.0", p.position().add(0, 2, e[1]), e[2], 0.82);
                });
            }
            sound(p, "block.respawn_anchor.charge", spot.gateCenter(), 0.8, 0.5);
        }

        /** 영혼 빛으로 (늘 밝게 — 뿔 자국은 4틱에 굵어짐) */
        void lit(Piece pc) {
            pc.e.setBlockState(FieldPieces.state(pc.part.group() == HelGateDesign.Group.LEAF_W ? LIT_PALE : LIT_DARK));
            pc.e.setBrightness(Brightness.FULL_BRIGHT);
            if (pc.part.mark() > 0) {
                pc.size = new Vector3f(0.15F, pc.size.y, pc.size.z);
                apply(pc, 4);
            }
        }

        /** 봉인 풀림: 고리가 영혼 불 기둥으로 솟았다 흩어짐 (그 사람에게만) */
        void unseal(ServerPlayer p) {
            ServerLevel level = spot.level();
            Vec3 c = spot.center();
            double Rs = spot.radius() + SEAL;
            DustParticleOptions dust = new DustParticleOptions(TEAL, 2.0F);
            int n = (int) Math.round(Math.PI * 2 * Rs / 2.2);
            for (int i = 0; i < n; i++) {
                double ang = Math.PI * 2 * i / n;
                double x = c.x + Math.cos(ang) * Rs;
                double z = c.z + Math.sin(ang) * Rs;
                level.sendParticles(p, ParticleTypes.SOUL_FIRE_FLAME, true, false, x, c.y + 0.3, z, 5, 0.1, 1.2, 0.1, 0.06);
                level.sendParticles(p, dust, true, false, x, c.y + 2.5, z, 2, 0.1, 1.5, 0.1, 0);
            }
            sound(p, "block.respawn_anchor.deplete", spot.gateCenter(), 1.2, 0.6);
            sound(p, "particle.soul_escape", spot.gateCenter(), 1.6, 0.5);
        }

        /** 문 한 걸음 (k = 0 ~ OPEN_STEPS): 문짝 둘이 경첩 둘레로 안쪽으로 (10틱 보간), 틈은 첫 걸음에 거둠 · 소리 · 들보에서 떨어지는 눈 · 문틈으로 새는 영혼 */
        void swing(ServerPlayer p, int k) {
            ServerLevel level = spot.level();
            if (k == 0) {
                for (Piece pc : pieces) {
                    if (pc.part.group() != HelGateDesign.Group.SEAM || pc.gone) continue;
                    pc.gone = true;
                    removeElement(pc.e);
                }
                sound(p, "block.iron_door.open", spot.gateCenter(), 1.4, 0.45);
            }
            if (k >= OPEN_STEPS) {
                sound(p, "block.basalt.break", spot.gateCenter(), 1.2, 0.5);
                return;
            }
            double phi = HelGateDesign.openAngle(k + 1, OPEN_STEPS);
            for (Piece pc : pieces) {
                HelGateDesign.Group g = pc.part.group();
                if (pc.gone || g != HelGateDesign.Group.LEAF_W && g != HelGateDesign.Group.LEAF_E) continue;
                boolean west = g == HelGateDesign.Group.LEAF_W;
                double hx = west ? HelGateDesign.HINGE_W : HelGateDesign.HINGE_E;
                float a = (float) (west ? phi : -phi);
                Quaternionf ry = new Quaternionf().rotateY(a);
                Vector3f rel = new Vector3f((float) (pc.part.x() - hx), (float) pc.part.y(), (float) (pc.part.z() - HelGateDesign.HINGE_Z));
                ry.transform(rel);
                pc.center = new Vector3f((float) (rel.x + hx), rel.y, (float) (rel.z + HelGateDesign.HINGE_Z));
                pc.rot = new Quaternionf(ry).mul(new Quaternionf().rotateZ((float) pc.part.rotZ()));
                apply(pc, OPEN_STEP);
            }
            sound(p, "block.grindstone.use", spot.gateCenter(), 0.9, 0.45);
            Vec3 top = spot.world(HelGateDesign.SEAM_X, HelGateDesign.DOOR_H - 0.1, 1.0);
            level.sendParticles(p, ParticleTypes.SNOWFLAKE, true, false, top.x, top.y, top.z, 14, 3.0, 0.1, 0.8, 0.02);
            level.sendParticles(p, ParticleTypes.WHITE_ASH, true, false, top.x, top.y, top.z, 20, 3.0, 0.2, 0.8, 0.01);
            Vec3 gap = spot.world(HelGateDesign.SEAM_X, 1.2, HelGateDesign.LEAF_Z0);
            level.sendParticles(p, ParticleTypes.SOUL, true, false, gap.x, gap.y, gap.z, 4 + k * 2, 0.4 + k * 0.3, 0.8, 0.2, 0.03);
        }

        /** 상자 가운데의 세계 자리 */
        Vec3 world(Piece pc) {
            return spot.world(pc.center.x, pc.center.y, pc.center.z);
        }

        /** 열림을 알림 (한 번 — 연출이 끝나거나 끊길 때) */
        void fire() {
            if (fired || openAt < 0) return;
            fired = true;
            ServerPlayer p = player();
            if (p != null) fireOpened(p);
        }

        void end() {
            if (ended) return;
            ended = true;
            destroy();
        }

        /** 시험용: 띄운 상자 수 */
        int count() {
            int n = 0;
            for (Piece pc : pieces) if (!pc.gone) n++;
            return n;
        }
    }

    /** 시험용: 그 사람의 문 (없으면 null) — 띄운 상자 수 · 여는 중인지 · 연출 틱 */
    public record View(int pieces, boolean opening, int age) {}

    public static View view(ServerPlayer p) {
        Gate g = GATES.get(p.getUUID());
        if (g == null || g.ended) return null;
        return new View(g.count(), g.openAt >= 0, g.openAt >= 0 ? g.age - g.openAt : -1);
    }

    /** owner 의 문을 viewer 가 볼 수 있는지 (Gate.startWatching 의 걸러내기와 같은 것) */
    public static boolean canSee(ServerPlayer owner, ServerPlayer viewer) {
        Gate g = GATES.get(owner.getUUID());
        return g != null && !g.ended && g.sees(viewer.getUUID());
    }

    // ------------------------------------------------------------ 명령

    static void register(CommandDispatcher<CommandSourceStack> d) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("helgate").requires(s -> s.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER));
        for (String op : List.of("close", "open", "clear", "horn", "status")) {
            root.then(Commands.literal(op)
                    .executes(c -> run(c, List.of(c.getSource().getPlayerOrException()), op))
                    .then(Commands.argument("targets", EntityArgument.players()).executes(c -> run(c, EntityArgument.getPlayers(c, "targets"), op))));
        }
        d.register(root);
    }

    private static int run(CommandContext<CommandSourceStack> c, Collection<ServerPlayer> targets, String op) throws CommandSyntaxException {
        int n = 0;
        for (ServerPlayer p : targets) {
            String msg;
            switch (op) {
                case "close" -> {
                    close(p);
                    msg = "헬헤임 신전 문: 닫힘 (7-2) — " + p.getName().getString();
                }
                case "open" -> msg = (open(p) ? "헬헤임 신전 문: 엶 — " : "닫힌 상태가 아님 — ") + p.getName().getString();
                case "clear" -> {
                    clear(p);
                    msg = "헬헤임 신전 문: 지움 — " + p.getName().getString();
                }
                case "horn" -> {
                    Notify.give(p, horn());
                    msg = "거수의 뿔피리를 줌 — " + p.getName().getString();
                }
                default -> {
                    View v = view(p);
                    Spot s = spot(p);
                    msg = p.getName().getString() + ": " + (state(p) == null ? "없음" : state(p)) + (v == null ? "" : " · 상자 " + v.pieces() + (v.opening() ? " · 여는 중 " + v.age() : ""))
                            + (s == null ? " · 헬 필드 없음" : String.format(java.util.Locale.ROOT, " · 문까지 %.0f칸", p.position().distanceTo(s.gateCenter())));
                }
            }
            String text = msg;
            c.getSource().sendSystemMessage(Component.literal(text));
            n++;
        }
        return n;
    }
}
