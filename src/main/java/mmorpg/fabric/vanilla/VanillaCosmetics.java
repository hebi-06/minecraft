package mmorpg.fabric.vanilla;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.JsonOps;
import eu.pb4.polymer.common.api.PolymerCommonUtils;
import eu.pb4.polymer.core.api.item.PolymerItemUtils;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.EntityAttachment;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import mmorpg.core.Weapon;
import mmorpg.core.Weapons;
import mmorpg.fabric.BedrockText;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.RpgWeaponItem;
import mmorpg.fabric.cosmetic.CosmeticDefs;
import mmorpg.fabric.cosmetic.Cosmetics;
import mmorpg.fabric.cosmetic.Look;
import mmorpg.fabric.gear.RpgArmorItem;
import mmorpg.fabric.mixin.MannequinAccessor;
import mmorpg.fabric.npc.NpcData;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.DisplaySlot;
import org.joml.Matrix4f;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 모드 없는 클라이언트가 보는 장식 (2026-11-08 로드맵 3번 꾸미기 — 사용자 "다음 작업"). 모드 클라이언트는 그대로 (CosmeticNet 모습 표 → 모드가 그림).
 * 그림은 tools/vanilla_cosmetics.py (mmorpg/vanilla_cosmetics.json).
 * <ul>
 * <li>무기 스킨: 손에 든 RPG 무기에 custom_model_data 글자 = 스킨 키 → 무기 아이템 정의 (VanillaPack 이 감쌈) 가 손 (1 · 3인칭) 에서만 스킨 모델
 * — 가방 · 핫바 아이콘은 그대로 (모드와 같음)</li>
 * <li>갑옷 (2026-11-08 사용자 "갑옷 아예 빼버려 안보이게를 기본으로 하자 보이게 하지 마"): 사람 (플레이어 · 마네킹) 의 갑옷은 늘 그리지 않음
 * (RPG 갑옷 = equippable asset 을 뺌, 바닐라 갑옷 = 다른 사람에게 빈 칸). 막는 수치는 그대로 (2026-11-11 갑옷 스킨도 뺌). 머리 장식 = 투구 칸 아이템 모델
 * (custom_model_data → 투구 아이템 정의의 head 자리 · 빈 칸이면 다른 사람에게는 그 그림만 보냄) — 바닐라 CustomHeadLayer 가 머리 움직임 그대로 그림</li>
 * <li>칭호 · 등 장식: 그 사람을 따라가는 표시 엔티티 (글자 · 아이템 — Polymer, 자리 보간 3틱). 등 장식은 서버가 몸 방향 · 웅크림 · 날갯짓을
 * 2 ~ 8틱마다 (그 사이는 보간 — VanillaModels 와 같은 변환 차례)</li>
 * <li>오라 · 날개 가루: 바닐라 파티클 (보는 사람마다 — 48칸)</li>
 * </ul>
 * 내가 보는 내 모습: 무기 스킨 (1인칭에서도) · 갑옷 (안 보임) · 머리 장식은 입은 칸만 (3인칭 F5 — 투구를 쓴 때만 머리 장식). 칭호 · 등 장식 ·
 * 오라는 다른 사람에게만 (서버는 1 · 3인칭을 모름 — 모드도 1인칭에서는 내 오라를 뿌리지 않음) — 꾸미기 창의 미리보기 (마네킹) 로 봄.
 * 투명 (투명화 물약) 이면 모드처럼: 머리 · 등 장식 · 오라 · 칭호 없음.
 */
public final class VanillaCosmetics {
    private VanillaCosmetics() {}

    /** 미리보기 마네킹이 서 있는 틱 */
    static final int PREVIEW_TICKS = 300;
    /** 미리보기 마네킹이 도는 빠르기 (도 / 틱 — 한 바퀴 7.5초) */
    static final float PREVIEW_SPIN = 2.4F;
    /** 칭호 글자 아래 끝 — 이름표 글자 위에 한 줄 (태운 자리 = 몸 높이 기준: 이름표 기준점 +0.5, 글자 9 × 0.025 · 줄 간격 1.15) */
    static final float TITLE_Y = 0.5F - 9 * 0.025F + 9 * 1.15F * 0.025F;
    static final float LINE = 9 * 1.15F * 0.025F;

    // ------------------------------------------------------------ 그림 목록 (vanilla_cosmetics.json)

    /** 뼈 하나 (item · glow = 아이템 모델 — 아이템은 서버가 켠 뒤에 만듦: 모드를 불러올 때 ItemStack 을 만들면 "Components not bound yet" — CI 42455311391) */
    record Bone(String name, String parent, String root, float[] off, float[] rot, String anim, Identifier item, Identifier glow, float k, float[] c0) {}

    record Rig(String root, List<Bone> bones) {}

    /** 투구 칸 아이템 (모델 → rpg:vcos/&lt;모델&gt;) */
    private static final Map<String, Identifier> HEAD = new HashMap<>();
    /** 투구 칸 아이템의 뼈 모델들 (모델 → rpg:item/vcos/&lt;모델&gt;/&lt;뼈&gt; …) — VanillaPack 이 투구 정의를 감쌀 때 */
    private static final Map<String, List<String>> HEAD_MODELS = new LinkedHashMap<>();
    private static final Map<String, Rig> RIGS = new HashMap<>();
    /** 무기 스킨 (손에 든 모델이 있는 것) */
    private static final Set<String> SKINS = new HashSet<>();

    // ------------------------------------------------------------ 상태

    /** 엔티티 UUID → 모습 (플레이어 · 미리보기 마네킹) — 서버 스레드에서만 고침 (패킷을 만드는 스레드는 읽기만) */
    private static final Map<UUID, Look> LOOKS = new ConcurrentHashMap<>();
    private static final Map<UUID, CosmeticHolder> HOLDERS = new HashMap<>();
    /** 2026-12-27 그 사람 화면의 등 장식 사본 (표시한 그림 · 태운 표시 — CosmeticHolder self) */
    private static final Map<UUID, CosmeticHolder> SELF_HOLDERS = new HashMap<>();
    /** 2026-12-27 사람마다 클라이언트가 그리는 몸 방향 · 걸음 ({@link Body}) */
    private static final Map<UUID, Body> BODIES = new HashMap<>();

    /**
     * 2026-12-27 사람의 몸 방향 · 걸음 — 클라이언트의 LivingEntity.tick · tickHeadTurn 과 같은 셈을 서버 틱마다 (등 장식이 따라감): 서버의 yBodyRot · walkAnimation 은
     * 사람에게 맞지 않음 (서버는 연결 틱에서 지난 자리를 지금 자리로 맞춘 뒤 몸을 셈 → 움직이는 쪽으로 돌지 않고 고개에서 50° 안에만 끌려감 — 첫 3인칭 사진 CI 52085837183
     * 에서 내 날개가 몸과 비스듬히 돌아 있었음). 움직이면 움직이는 쪽 (뒤로 걸으면 그 반대) 으로 틱마다 0.3 · 고개에서 50° 넘게 벌어지지 않음 (휘두를 때 고개 쪽으로 도는 것은 뺌 — 서버가
     * 휘두름을 알 길이 마땅치 않음). 클라이언트처럼
     * 접속 · 되살아남 · 차원 바뀜 (클라이언트가 사람을 새로 만듦) 에서 0 부터, 순간이동 (틱에 2칸 넘게) 은 움직임으로 치지 않음 — 서 있는 동안의 몸 (고개와 50° 안의 어디) 까지
     * 클라이언트와 같게
     */
    static final class Body {
        float yaw;
        float walk;
        double x = Double.NaN;
        double z;
        net.minecraft.world.level.Level level;
    }

    /** 한 틱 (VanillaCosmetics.tick — 모든 사람) */
    static void stepBody(ServerPlayer sp) {
        Body b = BODIES.computeIfAbsent(sp.getUUID(), k -> new Body());
        if (b.level != sp.level()) {
            b.level = sp.level();
            b.yaw = 0F;
            b.x = Double.NaN;
        }
        double dx = Double.isNaN(b.x) ? 0 : sp.getX() - b.x;
        double dz = Double.isNaN(b.x) ? 0 : sp.getZ() - b.z;
        b.x = sp.getX();
        b.z = sp.getZ();
        double moved = Math.sqrt(dx * dx + dz * dz);
        if (moved > 2.0) moved = 0; // 순간이동 (클라이언트는 지난 자리도 옮겨 몸을 돌리지 않음)
        b.walk += ((float) Math.min(1.0, moved * 4.0) - b.walk) * 0.4F;
        float look = sp.getYRot();
        float target = b.yaw;
        if (moved > 0.05) {
            target = (float) Math.toDegrees(Math.atan2(-dx, dz));
            if (Math.abs(Mth.wrapDegrees(target - look)) > 95F) target += 180F; // 뒤로 걸으면 몸은 앞
        }
        b.yaw += Mth.wrapDegrees(target - b.yaw) * 0.3F;
        float gap = Mth.wrapDegrees(look - b.yaw);
        if (gap > 50F) b.yaw += gap - 50F;
        else if (gap < -50F) b.yaw += gap + 50F;
        b.yaw = Mth.wrapDegrees(b.yaw);
    }

    /** 시험용: 이 사람의 몸 방향 (없으면 NaN) */
    static float bodyYawOf(Entity e) {
        Body b = BODIES.get(e.getUUID());
        return b == null ? Float.NaN : b.yaw;
    }
    /** 미리보기 마네킹 → (주인, 끝나는 틱) */
    private static final Map<UUID, Preview> PREVIEWS = new LinkedHashMap<>();
    /** 다른 창을 닫으면 가방을 다시 보낼 사람 (투구 · 무기 그림이 바뀜) */
    private static final Set<UUID> PENDING = new HashSet<>();
    /** 지금 만드는 아이템이 누구의 모습을 따를지 (장비 패킷 — 그 엔티티의 모습). 없으면 받는 사람의 모습 (내 가방) */
    private static final ThreadLocal<View> OVERRIDE = new ThreadLocal<>();
    private static final Map<Item, String> TYPES = new ConcurrentHashMap<>();
    private static final Map<Equippable, Map<String, Equippable>> EQUIP = new ConcurrentHashMap<>();

    /** 아이템을 만들 때 따를 모습 (person = 사람 — 갑옷을 그리지 않음) */
    record View(Look look, boolean invisible, boolean person) {}

    record Preview(UUID owner, Mannequin body, long end) {}

    /** 시험용 (VanillaProbe): 장비 패킷을 고친 수 · 마지막으로 보낸 머리 그림 */
    static int rewrites;
    static String lastHead = "";

    static void init() {
        load();
        ServerPlayConnectionEvents.JOIN.register((h, s, server) -> {
            BODIES.remove(h.player.getUUID()); // 클라이언트의 새 사람은 몸 방향 0 부터
            changed(h.player);
        });
        mmorpg.fabric.RpgLeave.register((h, server) -> forget(h.player, server));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            BODIES.remove(newPlayer.getUUID());
            changed(newPlayer);
        });
        ServerTickEvents.END_SERVER_TICK.register(VanillaCosmetics::tick);
    }

    private static void load() {
        try (InputStream in = VanillaCosmetics.class.getResourceAsStream("/mmorpg/vanilla_cosmetics.json")) {
            if (in == null) return;
            JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("head").entrySet()) {
                JsonObject h = e.getValue().getAsJsonObject();
                HEAD.put(e.getKey(), Identifier.parse(h.get("item").getAsString()));
                List<String> models = new ArrayList<>();
                for (JsonElement m : h.getAsJsonArray("models")) models.add(m.getAsString());
                HEAD_MODELS.put(e.getKey(), models);
            }
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("rigs").entrySet()) {
                JsonObject r = e.getValue().getAsJsonObject();
                List<Bone> bones = new ArrayList<>();
                for (JsonElement be : r.getAsJsonArray("bones")) {
                    JsonObject b = be.getAsJsonObject();
                    bones.add(new Bone(b.get("name").getAsString(), str(b, "parent"), b.get("root").getAsString(), floats(b.getAsJsonArray("off")),
                            floats(b.getAsJsonArray("rot")), str(b, "anim"), id(str(b, "item")), id(str(b, "glow")),
                            b.has("k") ? b.get("k").getAsFloat() : 1F, b.has("c0") ? floats(b.getAsJsonArray("c0")) : new float[]{8, 8, 8}));
                }
                RIGS.put(e.getKey(), new Rig(r.get("root").getAsString(), bones));
            }
        } catch (Exception e) {
            Mmorpg.LOG.warn("[vanilla] cosmetics: {}", e.toString());
        }
        for (CosmeticDefs.Def d : CosmeticDefs.all().values()) {
            if (!"weapon".equals(d.slot()) || d.design() == null) continue;
            if (VanillaCosmetics.class.getResource("/assets/rpg/models/item/model/" + d.design() + ".json") != null) SKINS.add(d.id());
        }
        Mmorpg.LOG.info("[vanilla] cosmetics: head {}, rigs {}, weapon skins {}", HEAD.size(), RIGS.size(), SKINS.size());
    }

    private static String str(JsonObject o, String k) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : null;
    }

    private static float[] floats(JsonArray a) {
        float[] f = new float[a.size()];
        for (int i = 0; i < f.length; i++) f[i] = a.get(i).getAsFloat();
        return f;
    }

    private static Identifier id(String model) {
        return model == null ? null : Identifier.parse(model);
    }

    /** 아이템 모델만 있는 종이 (표시 엔티티 · 빈 칸 그림) */
    static ItemStack stack(Identifier model) {
        ItemStack s = new ItemStack(Items.PAPER);
        s.set(DataComponents.ITEM_MODEL, model);
        return s;
    }

    /** 2026-12-27 등 장식 뼈 · 빛 겹 아이템 모델 모두 (rpg:vcos/&lt;장식&gt;/&lt;뼈&gt; — SelfRig 가 내 화면용 사본을 만듦) */
    static java.util.Collection<Identifier> backItems() {
        Set<Identifier> out = new java.util.LinkedHashSet<>();
        for (Rig r : RIGS.values()) {
            for (Bone b : r.bones()) {
                if (b.item() != null) out.add(b.item());
                if (b.glow() != null) out.add(b.glow());
            }
        }
        return out;
    }

    /** 머리 장식 아이템 모델 모두 (rpg:vcos/&lt;모델&gt; — SelfRig 가 내 화면용 사본을 만듦) */
    static java.util.Collection<Identifier> headItems() {
        return List.copyOf(HEAD.values());
    }

    /** 머리에 얹는 그림 (모델 → 뼈 모델들 — VanillaPack 이 투구 정의를 감쌀 때) */
    static Map<String, List<String>> headModels() {
        return HEAD_MODELS;
    }

    /** 무기 스킨 키 → 손에 든 모델 (rpg:item/model/&lt;디자인&gt;) — VanillaPack */
    static Map<String, String> skinDesigns() {
        Map<String, String> m = new LinkedHashMap<>();
        for (CosmeticDefs.Def d : CosmeticDefs.all().values()) if (SKINS.contains(d.id())) m.put(d.id(), d.design());
        return m;
    }

    // ------------------------------------------------------------ 모습

    /** 이 엔티티의 장식 모습 (모르면 EMPTY — 어느 스레드에서나) */
    static Look lookOf(Entity e) {
        if (e == null) return Look.EMPTY;
        Look l = LOOKS.get(e.getUUID());
        return l == null ? Look.EMPTY : l;
    }

    /** 이 사람이 든 type 무기에 보이는 스킨 (없으면 null) — 기억해 둔 모습에서 (Cosmetics.look 은 부를 때마다 기록을 새로 읽음 — 평타마다 부르는 곳은 이것) */
    public static String weaponSkin(ServerPlayer sp, String type) {
        return lookOf(sp).weaponSkin(type);
    }

    /** 장식이 바뀜 (Cosmetics.broadcast · 들어옴 · 다시 살아남): 모습을 새로 읽고 보이는 것을 다시 보냄 — 서버 스레드 */
    public static void changed(ServerPlayer sp) {
        if (sp == null || sp.isRemoved()) return;
        LOOKS.put(sp.getUUID(), Cosmetics.look(sp));
        refresh(sp);
    }

    private static void forget(ServerPlayer sp, MinecraftServer server) {
        LOOKS.remove(sp.getUUID());
        CosmeticHolder h = HOLDERS.remove(sp.getUUID());
        if (h != null) h.destroy();
        CosmeticHolder mine = SELF_HOLDERS.remove(sp.getUUID());
        if (mine != null) mine.destroy();
        BODIES.remove(sp.getUUID());
        PENDING.remove(sp.getUUID());
        HANDS_HIDDEN.remove(sp.getUUID());
        OWN_HIDDEN.remove(sp.getUUID());
        for (Preview p : new ArrayList<>(PREVIEWS.values())) if (p.owner().equals(sp.getUUID())) endPreview(p, server);
    }

    // ------------------------------------------------------------ 2026-11-13 손에 든 것 숨김 (드라군 변신 — job.DragonForm: 사람이 용이 된 동안)

    /** 손에 든 것을 숨긴 사람 */
    private static final Set<UUID> HANDS_HIDDEN = ConcurrentHashMap.newKeySet();
    /** 내 화면에서만 손에 든 것을 숨긴 사람 (뼈 몸 — 내 모션 보기) */
    private static final Set<UUID> OWN_HIDDEN = ConcurrentHashMap.newKeySet();

    /** 2026-11-13 뼈 몸 (VanillaRig — 내 모션 보기): 모드 없는 클라이언트의 내 화면에서만 무기를 손 자리 빈 그림으로 (가방을 다시 보냄) */
    static void hideOwnHands(ServerPlayer sp, boolean hidden) {
        boolean changed = hidden ? OWN_HIDDEN.add(sp.getUUID()) : OWN_HIDDEN.remove(sp.getUUID());
        if (changed && !sp.isRemoved() && VanillaClients.isVanilla(sp)) sp.containerMenu.sendAllDataToRemote();
    }

    /**
     * sp 의 손에 든 것을 보이지 않게 (hidden) / 다시 보이게: 다른 사람 (모드 · 모드 없는 클라이언트) 에게는 장비 패킷의 손 칸을 비우고 (바닐라는 투명이어도 손에
     * 든 것을 그림), 모드 없는 클라이언트의 내 화면 (1 · 3인칭) 은 무기를 손 자리 빈 그림 ("hide" — VanillaPack) 으로 — 바뀌면 장비 · 가방을 다시 보냄
     */
    public static void hideHands(ServerPlayer sp, boolean hidden) {
        boolean changed = hidden ? HANDS_HIDDEN.add(sp.getUUID()) : HANDS_HIDDEN.remove(sp.getUUID());
        if (!changed || sp.isRemoved()) return;
        List<Pair<EquipmentSlot, ItemStack>> hands = List.of(Pair.of(EquipmentSlot.MAINHAND, sp.getMainHandItem().copy()),
                Pair.of(EquipmentSlot.OFFHAND, sp.getOffhandItem().copy()));
        ClientboundSetEquipmentPacket p = new ClientboundSetEquipmentPacket(sp.getId(), hands);
        for (ServerPlayer viewer : sp.level().players()) {
            if (viewer != sp && viewer.distanceToSqr(sp) < 160 * 160) viewer.connection.send(p); // VanillaPackets.rewrite 가 손 칸을 비움 (보던 사람만 받음)
        }
        if (VanillaClients.isVanilla(sp)) sp.containerMenu.sendAllDataToRemote();
    }

    /** e 의 손에 든 것을 숨겼는지 */
    public static boolean handsHidden(Entity e) {
        return e != null && HANDS_HIDDEN.contains(e.getUUID());
    }

    /** 2026-11-13 뼈 몸 (VanillaRig): 다른 사람에게 sp 의 장비 (손 · 갑옷 칸) 를 다시 보냄 (rewrite 가 받는 사람마다 숨김을 정함) */
    static void refreshGear(ServerPlayer sp) {
        List<Pair<EquipmentSlot, ItemStack>> all = new ArrayList<>();
        for (EquipmentSlot s : EquipmentSlot.values()) {
            if (s.getType() == EquipmentSlot.Type.HAND || s.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) all.add(Pair.of(s, sp.getItemBySlot(s).copy()));
        }
        ClientboundSetEquipmentPacket p = new ClientboundSetEquipmentPacket(sp.getId(), all);
        for (ServerPlayer viewer : sp.level().players()) {
            if (viewer != sp && viewer.distanceToSqr(sp) < 160 * 160) viewer.connection.send(p);
        }
    }

    /**
     * 2026-11-13 뼈 몸 (VanillaRig) 의 손에 드는 아이템: 그 사람의 모습 (무기 스킨) 으로 바꾼 바닐라 아이템 (보는 사람마다 다시 바꾸지 않음 — 받는 사람의 모습이
     * 아니라 든 사람의 것). 2027-01-01 주 손 (main) 에 장착한 무기를 들었으면 장착 표를 붙임 — 2026-12-27 스킨을 장착한 무기에만 입힌 뒤로 표가 없어, 싸우는 동안
     * (뼈 몸) 남에게는 스킨 없는 무기가 보였음 (평타 색 영상 CI 53056635487)
     */
    static ItemStack handStack(ServerPlayer owner, ItemStack st, boolean main) {
        if (st.isEmpty()) return ItemStack.EMPTY;
        if (main && holdsEquipped(owner)) st = markEquipped(st);
        if (!VanillaSupport.ours(BuiltInRegistries.ITEM.getKey(st.getItem()))) return st.copy();
        Look own = LOOKS.get(owner.getUUID());
        OVERRIDE.set(new View(own == null ? Look.EMPTY : own, false, true));
        try {
            return PolymerItemUtils.getPolymerItemStack(st, owner.getPacketContext(), owner.registryAccess());
        } finally {
            OVERRIDE.remove();
        }
    }

    /** 뼈 몸의 주 손 무기에 입힌 스킨 ("" = 없음) — 스킨을 바꾸거나 벗으면 손에 든 그림을 다시 보내게 */
    static String handSkin(ServerPlayer owner) {
        String s = holdsEquipped(owner) ? lookOf(owner).weaponSkin("") : null;
        return s == null ? "" : s;
    }

    /** 시험: 이 사람의 뼈 몸이 손에 든 st 의 아이템 모델 (스킨이면 스킨의 디자인) */
    public static String testHandModel(ServerPlayer owner, ItemStack st, boolean main) {
        return String.valueOf(handStack(owner, st, main).get(DataComponents.ITEM_MODEL));
    }

    /** 2026-11-13 뼈 몸 (VanillaRig) 의 머리 장식: 그 사람의 머리 장식 (투구 칸에 그리던 것 — 없으면 빈 것) */
    static ItemStack hatFor(Entity e) {
        Visual v = visual(lookOf(e), "helmet", false);
        if (v.kind() != HEAD_ITEM) return ItemStack.EMPTY;
        Identifier m = HEAD.get(v.value());
        return m == null ? ItemStack.EMPTY : stack(m);
    }

    /** 장비 패킷의 손 칸을 비움 */
    private static ClientboundSetEquipmentPacket emptyHands(ClientboundSetEquipmentPacket p) {
        List<Pair<EquipmentSlot, ItemStack>> out = new ArrayList<>();
        for (Pair<EquipmentSlot, ItemStack> s : p.getSlots()) {
            boolean hand = s.getFirst() == EquipmentSlot.MAINHAND || s.getFirst() == EquipmentSlot.OFFHAND || s.getFirst() == EquipmentSlot.HEAD;
            out.add(hand ? Pair.of(s.getFirst(), ItemStack.EMPTY) : s);
        }
        return new ClientboundSetEquipmentPacket(p.getEntity(), out);
    }

    /** 보이는 것을 다시: 따라가는 표시 엔티티 · 다른 사람의 장비 그림 · 내 가방 (다른 창이 열려 있으면 닫은 뒤) */
    static void refresh(LivingEntity e) {
        Look look = lookOf(e);
        CosmeticHolder old = HOLDERS.remove(e.getUUID());
        if (old != null) old.destroy();
        CosmeticHolder oldMine = SELF_HOLDERS.remove(e.getUUID());
        if (oldMine != null) oldMine.destroy();
        if (CosmeticHolder.wanted(look)) {
            CosmeticHolder h = new CosmeticHolder(e, look, false);
            HOLDERS.put(e.getUUID(), h);
            EntityAttachment.ofTicking(h, e);
        }
        // 2026-12-27 내 등 장식 (사용자 "꾸미기 날개 … 3인칭으로 봤을때 안 보임 — 다른 사람은 보이는데 본인이 안 보임"): 그 사람 (모드 없는 클라이언트) 화면에 태운 사본
        if (e instanceof ServerPlayer sp && VanillaClients.isVanilla(sp) && CosmeticHolder.wantedSelf(look)) {
            CosmeticHolder mine = new CosmeticHolder(e, look, true);
            SELF_HOLDERS.put(e.getUUID(), mine);
            EntityAttachment.ofTicking(mine, e);
            mine.startWatching(sp.connection);
        }
        if (e.level() instanceof ServerLevel level) {
            List<Pair<EquipmentSlot, ItemStack>> all = new ArrayList<>();
            for (EquipmentSlot s : EquipmentSlot.values()) {
                if (s.getType() == EquipmentSlot.Type.HAND || s.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) all.add(Pair.of(s, e.getItemBySlot(s).copy()));
            }
            ClientboundSetEquipmentPacket p = new ClientboundSetEquipmentPacket(e.getId(), all);
            for (ServerPlayer viewer : level.players()) {
                if (viewer != e && VanillaClients.isVanilla(viewer) && viewer.distanceToSqr(e) < 160 * 160) viewer.connection.send(p);
            }
        }
        if (e instanceof ServerPlayer sp && VanillaClients.isVanilla(sp)) PENDING.add(sp.getUUID());
    }

    // ------------------------------------------------------------ 아이템 (VanillaItems.modifyBasePolymerItemStack 끝)

    /** 모드 없는 클라이언트에 가는 RPG 아이템 하나: 그 모습의 무기 스킨 · 갑옷 그림 (out = 바닐라 것) */
    static void convert(ItemStack out, ItemStack stack, PacketContext ctx, HolderLookup.Provider lookup) {
        View view = OVERRIDE.get();
        // 2026-11-18 1인칭 모션 시범 (VanillaFirstPerson): 받는 사람 자신의 지금 동작 이름 — custom_model_data 글자 1번 (없으면 null)
        String fp = null;
        if (view == null) {
            ServerPlayer receiver = receiver(ctx);
            if (receiver == null) return;
            if (stack.getItem() instanceof RpgWeaponItem) fp = VanillaFirstPerson.motionFor(receiver, stack);
            // 2026-11-13 드라군 변신 (hideHands): 내 무기 — 손 (1 · 3인칭) 에서 빈 그림 (가방 · 핫바 · 땅은 그대로)
            if (stack.getItem() instanceof RpgWeaponItem && HANDS_HIDDEN.contains(receiver.getUUID())) {
                weaponLook(out, stack.getItem(), "hide", null, fp);
                return;
            }
            Look own = LOOKS.get(receiver.getUUID());
            // 2026-11-13 뼈 몸 · 내 모션 보기 (hideOwnHands): 3인칭 손에서만 빈 그림 (뼈 몸이 무기를 듦) — 1인칭은 그대로 (스킨이면 스킨)
            if (stack.getItem() instanceof RpgWeaponItem && OWN_HIDDEN.contains(receiver.getUUID())) {
                String skin = own == null || !skinned(stack) ? null : own.weaponSkin(weaponType(stack.getItem()));
                weaponLook(out, stack.getItem(), "hide3p", skin, fp);
                return;
            }
            // 뼈 몸 · 내 모션 보기 동안은 내 화면의 진짜 머리에도 장식을 그리지 않음 (뼈 몸의 머리가 씀 — 투명할 때와 같게)
            view = new View(own == null ? Look.EMPTY : own, receiver.isInvisible() || OWN_HIDDEN.contains(receiver.getUUID()), true);
        }
        if (!view.person()) return;
        Item item = stack.getItem();
        if (item instanceof RpgWeaponItem) {
            weaponLook(out, item, "", skinned(stack) ? view.look().weaponSkin(weaponType(item)) : null, fp);
            VanillaFirstPerson.noSwing(out, stack); // 2026-11-18 1인칭 모션 시범: 바닐라 휘두르기 끔 (시범을 켰을 때만)
            return;
        }
        if (lookup == null) lookup = SERVER_LOOKUP;
        if (lookup == null) return;
        if (!(item instanceof RpgArmorItem)) return;
        Equippable eq = out.get(DataComponents.EQUIPPABLE);
        if (eq == null) return;
        String slot = slotKey(eq.slot());
        if (slot == null) return;
        Visual v = visual(view.look(), slot, view.invisible());
        // 2026-12-04 갑옷 개편: 글자 1번 = 등급 (가방 그림 — ArmorData) 은 그대로 두고 0번 (머리 장식 · 숨김) 만 바꿈
        String grade = mmorpg.fabric.gear.ArmorData.of(stack).grade();
        switch (v.kind()) {
            case HEAD_ITEM -> {
                out.set(DataComponents.CUSTOM_MODEL_DATA, cmd(v.value(), grade));
                out.set(DataComponents.EQUIPPABLE, withAsset(eq, null, lookup));
            }
            case HIDE -> {
                if ("helmet".equals(slot)) out.set(DataComponents.CUSTOM_MODEL_DATA, cmd("hide", grade));
                out.set(DataComponents.EQUIPPABLE, withAsset(eq, null, lookup));
            }
            default -> {
            }
        }
    }

    private static final Map<String, Identifier> WEAPON_MODELS = new ConcurrentHashMap<>();

    /**
     * 2026-12-18 모드 없는 클라이언트에 가는 무기의 모습: 손 모델 디자인의 정의 (item_model = rpg:w/&lt;디자인&gt; — {@link FpFrames}: 스킨이면 스킨의 디자인) +
     * custom_model_data 글자 [모습 ("" · "hide" 손에서 빈 그림 · "hide3p" 3인칭 손에서만), 1인칭 동작 이름 (없으면 ""), 아이템 경로 (가방 그림)].
     * 예전에는 item_model 은 아이템 그대로 두고 글자 0번에 스킨 키 · 숨김을 넣어 아이템 정의 안에서 골랐음 (정의마다 스킨 × 프레임 나무).
     * 정의가 없는 디자인이면 아이템 정의 그대로 (스킨 · 숨김 없이)
     */
    private static void weaponLook(ItemStack out, Item item, String state, String skin, String fp) {
        String design = null;
        if (skin != null && SKINS.contains(skin)) {
            CosmeticDefs.Def d = CosmeticDefs.get(skin);
            if (d != null && FpFrames.hasDesign(d.design())) design = d.design();
        }
        if (design == null) design = FpFrames.designOf(item);
        if (design == null) return;
        out.set(DataComponents.ITEM_MODEL, WEAPON_MODELS.computeIfAbsent(design, k -> Mmorpg.rpg(FpFrames.DIR + "/" + k)));
        out.set(DataComponents.CUSTOM_MODEL_DATA,
                new CustomModelData(List.of(), List.of(), List.of(state, fp == null ? "" : fp, BuiltInRegistries.ITEM.getKey(item).getPath()), List.of()));
    }

    /** 받는 사람 (연결이 없는 문맥 — 설명 만들기 등 — 이면 null) */
    private static ServerPlayer receiver(PacketContext ctx) {
        if (ctx == null) return null;
        try {
            return PolymerCommonUtils.getPlayer(ctx);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** 레지스트리 (아이템을 만드는 곳이 넘겨주지 않을 때) — 서버 틱에서 */
    private static volatile HolderLookup.Provider SERVER_LOOKUP;

    static final int NONE = 0, HIDE = 1, HEAD_ITEM = 3;

    record Visual(int kind, String value) {}

    private static final Visual NOTHING = new Visual(NONE, null);

    private static final Visual HIDDEN = new Visual(HIDE, null);

    /**
     * 사람의 갑옷 칸 하나의 모습 (2026-11-08 사용자 "갑옷 아예 빼버려 안보이게를 기본으로 하자 보이게 하지 마" — 갑옷은 늘 안 보임):
     * 투구 칸 = 머리 장식 (투명이면 없음) → 안 보임, 다른 칸 = 안 보임. 2026-11-11 갑옷 스킨을 뺌 (사용자 "없애 갑옷 스킨과 모드 창의 숨기기 없애고")
     */
    static Visual visual(Look look, String slot, boolean invisible) {
        if ("helmet".equals(slot)) {
            CosmeticDefs.Def hat = invisible ? null : look.def("head");
            if (hat != null && hat.model() != null && HEAD.containsKey(hat.model())) return new Visual(HEAD_ITEM, hat.model());
        }
        return HIDDEN;
    }

    /** 사람 (플레이어 · 마네킹 — 갑옷을 그리지 않고 장식을 입는 몸) */
    static boolean person(Entity e) {
        return e instanceof net.minecraft.world.entity.Avatar;
    }

    /** 갑옷 (RPG 갑옷 · 바닐라 갑옷 태그) — 겉날개 · 호박 · 머리 같은 것은 아님 */
    static boolean armor(ItemStack st) {
        if (st.isEmpty()) return false;
        if (st.getItem() instanceof RpgArmorItem) return true;
        return st.is(net.minecraft.tags.ItemTags.HEAD_ARMOR) || st.is(net.minecraft.tags.ItemTags.CHEST_ARMOR)
                || st.is(net.minecraft.tags.ItemTags.LEG_ARMOR) || st.is(net.minecraft.tags.ItemTags.FOOT_ARMOR);
    }

    static String slotKey(EquipmentSlot s) {
        return switch (s) {
            case HEAD -> "helmet";
            case CHEST -> "chest";
            case LEGS -> "legs";
            case FEET -> "boots";
            default -> null;
        };
    }

    // ------------------------------------------------------------ 2026-12-27 스킨은 장착한 무기에만

    /**
     * 2026-12-27 사용자 "꾸미기 무기가 착용한 무기만 스킨이 껴지고 착용하지 않거나 왼손에 착용한 무기는 스킨이 적용되지 않게": 무기 스킨은 이 표가 붙은 (보내는 사본의
     * custom_data) 무기에만 — 장착한 무기 칸 (핫바 9번 — 가방 칸 · 메뉴가 비춘 칸 · 장비 쪽 무기 칸), 다른 사람 · 마네킹이 손에 든 장착 무기. 가방의 다른 칸 · 왼손 ·
     * 상자 · 창고 · 땅의 무기는 표가 없어 원래 모습. 서버의 진짜 아이템에는 붙이지 않음 (보내는 패킷의 사본 · 창의 그림 사본만)
     */
    public static final String EQUIPPED = "rpg_equipped";
    /** 시험이 끌 수 있음 (false = 예전처럼 모든 무기에 스킨) */
    public static volatile boolean EQUIPPED_ONLY = true;

    /** 장착 표를 붙인 사본 (무기가 아니면 그대로) */
    public static ItemStack markEquipped(ItemStack st) {
        if (st == null || !(st.getItem() instanceof RpgWeaponItem)) return st;
        ItemStack c = st.copy();
        net.minecraft.nbt.CompoundTag tag = c.has(DataComponents.CUSTOM_DATA) ? c.get(DataComponents.CUSTOM_DATA).copyTag() : new net.minecraft.nbt.CompoundTag();
        tag.putBoolean(EQUIPPED, true);
        c.set(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
        return c;
    }

    /** 이 무기에 스킨을 입히는지 (장착 표가 있거나 규칙을 끔) */
    static boolean skinned(ItemStack st) {
        if (!EQUIPPED_ONLY) return true;
        net.minecraft.world.item.component.CustomData d = st == null ? null : st.get(DataComponents.CUSTOM_DATA);
        return d != null && d.copyTag().getBooleanOr(EQUIPPED, false);
    }

    /** 이 사람의 장착한 무기 칸 (가방 번호 — 장비 칸 규칙이면 9번 칸, 아니면 든 칸) */
    public static int equippedIndex(ServerPlayer sp) {
        return mmorpg.fabric.gear.Equipment.locked(sp) ? mmorpg.fabric.gear.Equipment.SLOT : sp.getInventory().getSelectedSlot();
    }

    /** 이 사람이 손에 든 것이 장착한 무기인지 (다른 사람에게 보이는 손 — 장비 칸 규칙이면 9번 칸을 든 때만) */
    static boolean holdsEquipped(Entity e) {
        return !(e instanceof ServerPlayer p) || mmorpg.fabric.gear.Equipment.holdingEquipped(p);
    }

    /**
     * 보내기 전 (VanillaPackets): 내 가방의 장착한 무기 칸으로 가는 한 칸 패킷이면 장착 표를 붙인 사본으로 (아니면 그대로). 메뉴 칸 번호 → 가방 칸은 그 창의 칸으로 찾음
     */
    static Packet<?> markSlot(ServerPlayer sp, Packet<?> packet) {
        if (!VanillaClients.isVanilla(sp)) return packet;
        if (packet instanceof net.minecraft.network.protocol.game.ClientboundSetPlayerInventoryPacket p) {
            if (p.slot() != equippedIndex(sp) || !(p.contents().getItem() instanceof RpgWeaponItem)) return packet;
            return new net.minecraft.network.protocol.game.ClientboundSetPlayerInventoryPacket(p.slot(), markEquipped(p.contents()));
        }
        if (packet instanceof net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket p) {
            if (!(p.getItem().getItem() instanceof RpgWeaponItem)) return packet;
            net.minecraft.world.inventory.AbstractContainerMenu menu = p.getContainerId() == 0 ? sp.inventoryMenu
                    : sp.containerMenu != null && sp.containerMenu.containerId == p.getContainerId() ? sp.containerMenu : null;
            if (menu == null || p.getSlot() < 0 || p.getSlot() >= menu.slots.size()) return packet;
            net.minecraft.world.inventory.Slot slot = menu.slots.get(p.getSlot());
            if (slot.container != sp.getInventory() || slot.getContainerSlot() != equippedIndex(sp)) return packet;
            return new net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket(p.getContainerId(), p.getStateId(), p.getSlot(), markEquipped(p.getItem()));
        }
        return packet;
    }

    /**
     * 창 전체 내용 (가방 화면이 아닌 창 — VanillaPackets.content) 에서 장착한 무기가 놓인 칸: 뒤에서부터 같은 아이템 (내 핫바는 늘 맨 뒤 · 메뉴가 이미 표를 붙인 사본은 같지
     * 않음). 없으면 -1
     */
    static int equippedIn(ServerPlayer sp, List<ItemStack> items) {
        if (!EQUIPPED_ONLY || sp == null || !VanillaClients.isVanilla(sp)) return -1;
        ItemStack st = sp.getInventory().getItem(equippedIndex(sp));
        if (!(st.getItem() instanceof RpgWeaponItem)) return -1;
        for (int i = items.size() - 1; i >= 0; i--) if (ItemStack.matches(items.get(i), st)) return i;
        return -1;
    }

    /**
     * 2026-11-14 효과의 무기 모델 (모드 없는 클라이언트 — Fx3d item:&lt;무기&gt;, vfx.PBridge.Solid): 종이 + 그 무기의 아이템 모델 (rpg:&lt;무기&gt; — 손에 든 것과 같은 모델) ·
     * 주인 (owner) 의 무기 스킨 (모드 클라이언트 FxModels 와 같게). 없는 아이템이면 null
     */
    public static ItemStack effectStack(net.minecraft.resources.Identifier itemId, Entity owner) {
        if (itemId == null || !BuiltInRegistries.ITEM.containsKey(itemId)) return null;
        ItemStack out = new ItemStack(net.minecraft.world.item.Items.PAPER);
        out.set(DataComponents.ITEM_MODEL, itemId);
        // 2026-12-18 스킨은 그 디자인의 정의로 (rpg:w/<디자인> — weaponLook)
        Item item = BuiltInRegistries.ITEM.getValue(itemId);
        if (item instanceof RpgWeaponItem) weaponLook(out, item, "", lookOf(owner).weaponSkin(weaponType(item)), null);
        return out;
    }

    static String weaponType(Item item) {
        return TYPES.computeIfAbsent(item, it -> {
            Weapon w = Weapons.parseWeapon(BuiltInRegistries.ITEM.getKey(it).toString());
            return w == null ? "" : w.type();
        });
    }

    private static CustomModelData cmd(String s) {
        return new CustomModelData(List.of(), List.of(), List.of(s), List.of());
    }

    /** 글자 둘: 0번 = 모습 (스킨 · 숨김 — 없으면 ""), 1번 = 1인칭 동작 이름 (VanillaFirstPerson — null 이면 글자 하나) */
    private static CustomModelData cmd(String s, String fp) {
        return fp == null ? cmd(s) : new CustomModelData(List.of(), List.of(), List.of(s, fp), List.of());
    }

    /** 갑옷 그림 (asset_id) 만 바꾼 equippable (null = 그림 없음) — 코덱으로 (판마다 필드가 바뀌어도 그대로) */
    static Equippable withAsset(Equippable eq, String asset, HolderLookup.Provider lookup) {
        return EQUIP.computeIfAbsent(eq, k -> new ConcurrentHashMap<>()).computeIfAbsent(asset == null ? "" : asset, a -> {
            RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, lookup);
            JsonObject o = Equippable.CODEC.encodeStart(ops, eq).getOrThrow().getAsJsonObject();
            if (a.isEmpty()) o.remove("asset_id");
            else o.addProperty("asset_id", a);
            return Equippable.CODEC.parse(ops, o).getOrThrow();
        });
    }

    // ------------------------------------------------------------ 다른 사람의 장비 (VanillaPackets.rewrite)

    /** 장비 패킷 하나 (모드 없는 클라이언트에게): 그 엔티티의 모습으로 바닐라 아이템을 만들어 넣음 · 빈 칸에 장식 그림 */
    static Packet<?> equipment(ServerPlayer receiver, ClientboundSetEquipmentPacket p) {
        Entity e = receiver.level().getEntity(p.getEntity());
        // 2026-11-13 드라군 변신 (hideHands): 다른 사람에게는 손 칸을 비움 — 모드 클라이언트도 (투명한 몸에 창만 떠 보이지 않게).
        // 뼈 몸 (VanillaRig): 모드 없는 다른 사람에게는 손 · 머리 장식을 비움 (뼈 몸의 손이 듦)
        if (e != null && e != receiver && (HANDS_HIDDEN.contains(e.getUUID()) || VanillaRig.hidesBodyFor(e, receiver))) p = emptyHands(p);
        if (!VanillaClients.isVanilla(receiver)) return p;
        Look look = lookOf(e);
        boolean person = person(e);
        boolean rpg = false;
        for (Pair<EquipmentSlot, ItemStack> s : p.getSlots()) rpg |= VanillaSupport.ours(BuiltInRegistries.ITEM.getKey(s.getSecond().getItem()));
        if (!rpg && !person) return p;
        boolean invisible = e != null && e.isInvisible();
        HolderLookup.Provider lookup = receiver.registryAccess();
        List<Pair<EquipmentSlot, ItemStack>> out = new ArrayList<>();
        OVERRIDE.set(new View(look, invisible, person));
        try {
            for (Pair<EquipmentSlot, ItemStack> s : p.getSlots()) {
                ItemStack st = s.getSecond();
                // 2026-12-27 스킨은 장착한 무기에만: 손 (주 손) 이 장착한 무기일 때 표 (마네킹 · NPC 는 늘), 왼손은 표 없음
                if (s.getFirst() == EquipmentSlot.MAINHAND && holdsEquipped(e)) st = markEquipped(st);
                out.add(Pair.of(s.getFirst(), slotStack(receiver, s.getFirst(), st, look, invisible, person, lookup)));
            }
        } finally {
            OVERRIDE.remove();
        }
        rewrites++;
        return new ClientboundSetEquipmentPacket(p.getEntity(), out);
    }

    private static ItemStack slotStack(ServerPlayer receiver, EquipmentSlot slot, ItemStack st, Look look, boolean invisible, boolean person,
            HolderLookup.Provider lookup) {
        String key = slotKey(slot);
        Visual v = key == null || !person ? NOTHING : visual(look, key, invisible);
        boolean ours = !st.isEmpty() && VanillaSupport.ours(BuiltInRegistries.ITEM.getKey(st.getItem()));
        if (ours) {
            ItemStack c = PolymerItemUtils.getPolymerItemStack(st, receiver.getPacketContext(), lookup);
            if (slot == EquipmentSlot.HEAD) lastHead = v.kind() == HEAD_ITEM ? v.value() : "";
            return c;
        }
        // 빈 칸 · 바닐라 아이템: 머리 장식은 그 그림만, 갑옷은 빈 칸 (겉날개 · 호박 · 머리 같은 갑옷 아닌 것은 그대로)
        if (v.kind() == HIDE && !st.isEmpty() && !armor(st)) return st;
        switch (v.kind()) {
            case HEAD_ITEM -> {
                lastHead = v.value();
                return stack(HEAD.get(v.value()));
            }
            case HIDE -> {
                return ItemStack.EMPTY;
            }
            default -> {
                return st;
            }
        }
    }

    // ------------------------------------------------------------ 틱: 가방 다시 보냄 · 오라 · 미리보기

    private static void tick(MinecraftServer server) {
        if (SERVER_LOOKUP == null) SERVER_LOOKUP = server.registryAccess();
        if (!PENDING.isEmpty()) {
            for (UUID id : new ArrayList<>(PENDING)) {
                ServerPlayer sp = server.getPlayerList().getPlayer(id);
                if (sp == null) {
                    PENDING.remove(id);
                    continue;
                }
                if (sp.containerMenu != sp.inventoryMenu) continue;
                sp.inventoryMenu.sendAllDataToRemote();
                PENDING.remove(id);
            }
        }
        long now = server.getTickCount();
        for (Preview p : new ArrayList<>(PREVIEWS.values())) {
            Mannequin m = p.body();
            ServerPlayer owner = server.getPlayerList().getPlayer(p.owner());
            if (now >= p.end() || m.isRemoved() || owner == null || owner.level() != m.level() || owner.distanceToSqr(m) > 24 * 24) {
                endPreview(p, server);
                continue;
            }
            float yaw = Mth.wrapDegrees(m.getYRot() + PREVIEW_SPIN);
            m.setYRot(yaw);
            m.setYHeadRot(yaw);
            m.setYBodyRot(yaw);
        }
        for (ServerLevel level : server.getAllLevels()) {
            for (ServerPlayer sp : level.players()) {
                stepBody(sp);
                particles(level, sp, now);
            }
            for (Preview p : PREVIEWS.values()) if (p.body().level() == level) particles(level, p.body(), now);
        }
    }

    /** 오라 · 날개 가루 (모습에 있을 때) — 모드 없는 클라이언트에게만 (그 사람 자신은 빼고 — 모드도 1인칭에서는 내 오라를 뿌리지 않음) */
    private static void particles(ServerLevel level, LivingEntity e, long now) {
        Look look = lookOf(e);
        if (look.isEmpty() || e.isInvisible() || e.isSpectator() || e.isRemoved()) return;
        CosmeticDefs.Def aura = look.def("aura");
        CosmeticDefs.Def back = look.def("back");
        if ((aura == null || aura.aura() == null) && (back == null || back.dust() == null)) return;
        List<ServerPlayer> viewers = new ArrayList<>(2);
        for (ServerPlayer v : level.players()) {
            if (v != e && VanillaClients.isVanilla(v) && v.distanceToSqr(e) < 48 * 48) viewers.add(v);
        }
        if (viewers.isEmpty()) return;
        Emit emit = (type, x, y, z, n, dx, dy, dz, sp) -> {
            for (ServerPlayer v : viewers) level.sendParticles(v, type, false, false, x, y, z, n, dx, dy, dz, sp);
        };
        int tick = (int) (now % 1_000_000);
        if (aura != null && aura.aura() != null) VanillaAuras.aura(emit, e, aura.aura(), tick, level.getRandom());
        if (back != null && back.dust() != null) VanillaAuras.dust(emit, e, back.dust(), tick, level.getRandom());
    }

    /** 파티클 하나를 보는 사람들에게 (sendParticles 와 같은 인자) */
    @FunctionalInterface
    interface Emit {
        void send(ParticleOptions type, double x, double y, double z, int count, double dx, double dy, double dz, double speed);
    }

    // ------------------------------------------------------------ 미리보기 (꾸미기 창)

    /** 내 앞에 내 모습 (스킨 · 갑옷 · 손의 무기 · 장식) 의 마네킹을 15초 — 천천히 돌며 앞 · 옆 · 뒤를 보여 줌 */
    public static Mannequin preview(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        for (Preview p : new ArrayList<>(PREVIEWS.values())) if (p.owner().equals(sp.getUUID())) endPreview(p, server);
        ServerLevel level = sp.level();
        Vec3 dir = sp.getViewVector(1F);
        double len = Math.hypot(dir.x, dir.z);
        if (len < 1e-6) {
            dir = new Vec3(0, 0, 1);
            len = 1;
        }
        Vec3 at = new Vec3(sp.getX() + dir.x / len * 2.6, sp.getY(), sp.getZ() + dir.z / len * 2.6);
        Mannequin m = EntityTypes.MANNEQUIN.create(level, EntitySpawnReason.COMMAND);
        if (m == null) return null;
        float yaw = (float) Math.toDegrees(Math.atan2(-(sp.getX() - at.x), sp.getZ() - at.z));
        m.snapTo(at.x, at.y, at.z, yaw, 0F);
        m.setYHeadRot(yaw);
        m.setYBodyRot(yaw);
        NpcData.setup(m);
        try {
            ((MannequinAccessor) m).mmorpg$setProfile(ResolvableProfile.createUnresolved(sp.getGameProfile().name()));
        } catch (RuntimeException ex) {
            Mmorpg.LOG.warn("[vanilla] preview profile: {}", ex.toString());
        }
        for (EquipmentSlot s : EquipmentSlot.values()) {
            if (s.getType() == EquipmentSlot.Type.HAND || s.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) m.setItemSlot(s, sp.getItemBySlot(s).copy());
        }
        Look look = Cosmetics.look(sp);
        LOOKS.put(m.getUUID(), look);
        level.addFreshEntity(m);
        PREVIEWS.put(m.getUUID(), new Preview(sp.getUUID(), m, server.getTickCount() + PREVIEW_TICKS));
        refresh(m);
        Cosmetics.showLook(server, m.getUUID(), look); // 모드 클라이언트도 이 마네킹에 장식을 그림
        return m;
    }

    private static void endPreview(Preview p, MinecraftServer server) {
        PREVIEWS.remove(p.body().getUUID());
        CosmeticHolder h = HOLDERS.remove(p.body().getUUID());
        if (h != null) h.destroy();
        LOOKS.remove(p.body().getUUID());
        Cosmetics.showLook(server, p.body().getUUID(), null);
        if (!p.body().isRemoved()) p.body().discard();
    }

    /** 시험용: 이 사람의 미리보기 마네킹 (없으면 null) */
    static Mannequin previewOf(ServerPlayer sp) {
        for (Preview p : PREVIEWS.values()) if (p.owner().equals(sp.getUUID())) return p.body();
        return null;
    }

    /** 시험용: 태운 장식 (칭호 글 · 뼈 수) */
    static String holderInfo(Entity e) {
        CosmeticHolder h = HOLDERS.get(e.getUUID());
        if (h == null) return "";
        return (h.title != null ? "title " : "") + "bones " + h.parts.size();
    }

    /** 2026-12-27 시험용: 내 화면의 등 장식 사본 (뼈 수 · 보는 사람 · 태운 번호 — 없으면 "-") */
    static String selfHolderInfo(Entity e) {
        CosmeticHolder h = SELF_HOLDERS.get(e.getUUID());
        return h == null ? "-" : "bones " + h.parts.size() + " watchers " + h.getWatchingPlayers().size() + " passengers " + h.getAttachedPassengerEntityIds()
                + " revealed " + h.revealed;
    }

    /** 시험용: 태운 표시 엔티티 번호들 · 보는 사람 수 (클라이언트 기록 "ent …" 과 맞춰 봄) */
    static String holderIds(Entity e) {
        CosmeticHolder h = HOLDERS.get(e.getUUID());
        return h == null ? "-" : h.getEntityIds() + " watchers " + h.getWatchingPlayers().size() + " passengers " + h.getAttachedPassengerEntityIds();
    }

    // ------------------------------------------------------------ 따라가는 표시 엔티티 (칭호 · 등 장식)

    /**
     * 표시 엔티티가 사람을 따라가는 보간 (틱 — 다른 사람 몸의 보간 3틱과 같게). 태우지 않고 (passenger) 자리를 보냄: CI 42455311391 에서 마네킹에 태운
     * 칭호가 발 높이에 그려짐 (태워지지 않음) → 엔티티 자리 (발) 기준으로 변환을 줌 (마네킹 · 플레이어 같은 방법 — 시험에서 확인할 수 있게)
     */
    static final int FOLLOW = 3;

    /** 뼈 하나의 표시 엔티티 (그림 · 빛 겹) */
    record Part(Rig rig, int index, ItemDisplayElement base, ItemDisplayElement glow) {}

    /**
     * 칭호 · 등 장식을 따라가게 하는 표시 엔티티 (다른 사람에게 — 서버는 1 · 3인칭을 모르고 Polymer 도 자기 자신에게는 붙이지 않음).
     * <p>2026-12-27 self = 그 사람 화면의 등 장식 사본 (사용자 "꾸미기 날개나 워록 날개 왕관이 3인칭으로 봤을때 안 보임 — 다른 사람은 보이는데 본인이 안 보임"): 같은 뼈를
     * 표시한 그림 (SelfRig — 리소스 팩 셰이더가 카메라 3.2칸 안의 칸을 버림: 1인칭은 숨고 3인칭 · 연출 카메라는 보임) 으로, 그 사람에게만. 그 사람 화면의 몸에 딱 붙게
     * 태운 표시 (passenger — 자리를 보내 따라가면 내 화면에서는 한 핑만큼 뒤처짐) 라 변환에서 탄 자리 (사람 키) 를 뺌. 내 화면에 뼈 몸이 보일 때 (내 모션 보기 · 연출) 만
     * 뼈 몸의 몸통을 따라가고, 아니면 바닐라 몸 (몸 방향 · 웅크림). 칭호는 없음 (바닐라도 내 이름표는 그리지 않음)
     */
    static final class CosmeticHolder extends ElementHolder {
        final LivingEntity entity;
        final Look look;
        /** 2026-12-27 그 사람 화면의 사본 (표시한 그림 · 태운 표시 · 그 사람에게만) */
        final boolean self;
        TextDisplayElement title;
        final List<Part> parts = new ArrayList<>();
        private boolean shown = true;
        private boolean discrete;
        private int age;
        private int every = 2;
        /** 사본: 태우는 패킷을 보낼 차례 (보기 시작한 뒤 1 · 2틱 — 3틱에 보이게, -1 = 끝남) · 보이게 됨 · 사는 곳 (차원이 바뀌면 다시 보냄) */
        private int mountWait = -1;
        boolean revealed;
        private net.minecraft.world.level.Level lastLevel;

        static boolean wanted(Look look) {
            CosmeticDefs.Def t = look.def("title");
            CosmeticDefs.Def back = look.def("back");
            return (t != null && t.title() != null) || (back != null && back.model() != null && RIGS.containsKey(back.model()));
        }

        /** 2026-12-27 내 화면 사본이 필요한지: 등 장식 뼈에 표시한 그림이 하나라도 있음 (팩에 사본이 없으면 만들지 않음) */
        static boolean wantedSelf(Look look) {
            CosmeticDefs.Def back = look.def("back");
            Rig rig = back == null || back.model() == null ? null : RIGS.get(back.model());
            if (rig == null) return false;
            for (Bone b : rig.bones()) if (SelfRig.has(b.item())) return true;
            return false;
        }

        CosmeticHolder(LivingEntity entity, Look look, boolean self) {
            this.entity = entity;
            this.look = look;
            this.self = self;
            CosmeticDefs.Def t = look.def("title");
            if (!self && t != null && t.title() != null) {
                title = new TextDisplayElement(Component.literal(BedrockText.toJava(t.title())));
                title.setBillboardMode(Display.BillboardConstraints.CENTER);
                title.setBackground(0x40000000);
                title.setSeeThrough(true);
                title.setShadow(false);
                title.setTeleportDuration(FOLLOW);
                addElement(title);
            }
            CosmeticDefs.Def back = look.def("back");
            if (back != null && back.model() != null) rig(RIGS.get(back.model()));
            pose();
        }

        private void rig(Rig rig) {
            if (rig == null) return;
            for (int i = 0; i < rig.bones().size(); i++) {
                Bone b = rig.bones().get(i);
                if (b.item() == null) continue;
                // 사본: 표시한 그림이 없는 뼈는 그 사람 화면에 넣지 않음 (1인칭 카메라를 덮을 수 있음)
                if (self && !SelfRig.has(b.item())) continue;
                ItemDisplayElement glow = b.glow() == null || (self && !SelfRig.has(b.glow())) ? null : element(art(b.glow()));
                parts.add(new Part(rig, i, element(art(b.item())), glow));
            }
        }

        /** 뼈 그림 (사본이면 표시한 그림) */
        private ItemStack art(Identifier model) {
            return self ? SelfRig.mark(stack(model)) : stack(model);
        }

        private ItemDisplayElement element(ItemStack stack) {
            ItemDisplayElement e = new ItemDisplayElement(stack);
            e.setInterpolationDuration(every);
            if (self) {
                // 태운 표시 (VanillaRig.Mirror 와 같음): 크기 0 = 가려짐 판정 없음 · 태운 뒤에 보이게 (태우는 패킷 전에는 발 높이에 그려짐)
                e.setDisplaySize(0F, 0F);
                e.setViewRange(0F);
                e.ignorePositionUpdates();
                addPassengerElement(e);
                return e;
            }
            e.setDisplaySize(2F, 2F);
            e.setTeleportDuration(FOLLOW);
            addElement(e);
            return e;
        }

        @Override
        public boolean startWatching(ServerGamePacketListenerImpl player) {
            if (self) {
                ServerPlayer p = player.getPlayer();
                if (p != entity || !VanillaClients.isVanilla(p)) return false;
                if (!super.startWatching(player)) return false;
                mountWait = 0;
                return true;
            }
            if (VanillaClients.isModded(player.getPlayer())) return false;
            return super.startWatching(player);
        }

        /** 사본: 태우는 패킷 (붙은 홀더의 표시 번호가 실림 — 보기 시작한 뒤 1 · 2틱, 처음 패킷이 듣지 않을 때가 있음: VanillaRig.sendMount) · 3틱에 보이게 */
        private void selfMount() {
            ServerPlayer owner = (ServerPlayer) entity;
            if (lastLevel != null && owner.level() != lastLevel && getWatchingPlayers().contains(owner.connection)) {
                // 차원이 바뀜: 클라이언트가 세계를 새로 받아 사본이 사라짐 → 다시 띄우고 태움
                for (Part p : parts) {
                    p.base().setViewRange(0F);
                    if (p.glow() != null) p.glow().setViewRange(0F);
                }
                revealed = false;
                stopWatching(owner.connection);
                startWatching(owner.connection);
            }
            lastLevel = owner.level();
            if (mountWait < 0) return;
            mountWait++;
            if (mountWait <= 2) {
                if (!owner.isRemoved()) owner.connection.send(new net.minecraft.network.protocol.game.ClientboundSetPassengersPacket(owner));
                return;
            }
            mountWait = -1;
            revealed = true;
            for (Part p : parts) {
                p.base().setViewRange(1F);
                if (p.glow() != null) p.glow().setViewRange(1F);
            }
        }

        @Override
        protected void onTick() {
            if (self) selfMount();
            if (getWatchingPlayers().isEmpty()) return;
            age++;
            int rate = rate();
            if (rate != every) {
                every = rate;
                for (Part p : parts) {
                    p.base().setInterpolationDuration(rate);
                    if (p.glow() != null) p.glow().setInterpolationDuration(rate);
                }
            }
            if (age % every != 0) return;
            pose();
        }

        private int rate() {
            if (VanillaRig.active(entity)) return 1; // 뼈 몸이 움직이는 동안은 틱마다 (뼈 몸과 같게)
            if (self) return 2; // 그 사람 화면 (거리 0)
            double best = Double.MAX_VALUE;
            for (ServerGamePacketListenerImpl c : getWatchingPlayers()) best = Math.min(best, c.getPlayer().distanceToSqr(entity));
            return best < 24 * 24 ? 2 : best < 48 * 48 ? 4 : 8;
        }

        /** 보일지: 투명 · 관전 · 누움 · 헤엄 · 겉날개 · 회전 공격이면 숨김 (몸이 누워 그림이 맞지 않음) */
        private boolean visibleNow() {
            if (entity.isInvisible() || entity.isSpectator() || entity.isRemoved()) return false;
            Pose p = entity.getPose();
            return p == Pose.STANDING || p == Pose.CROUCHING;
        }

        void pose() {
            boolean show = visibleNow();
            if (show != shown) {
                shown = show;
                for (Part p : parts) {
                    Bone b = p.rig().bones().get(p.index());
                    p.base().setItem(show ? art(b.item()) : ItemStack.EMPTY);
                    if (p.glow() != null) p.glow().setItem(show ? art(b.glow()) : ItemStack.EMPTY);
                }
                if (title != null) title.setText(show ? Component.literal(BedrockText.toJava(look.def("title").title())) : Component.empty());
            }
            Body bd = entity instanceof ServerPlayer ? BODIES.get(entity.getUUID()) : null;
            if (!show) return;
            boolean crouch = entity.isCrouching();
            float h = entity.getDimensions(entity.getPose()).height();
            if (title != null) {
                boolean score = entity.level().getScoreboard().getDisplayObjective(DisplaySlot.BELOW_NAME) != null && entity instanceof ServerPlayer;
                title.setTranslation(new org.joml.Vector3f(0, h + TITLE_Y + (score ? LINE : 0), 0));
                if (crouch != discrete) {
                    discrete = crouch;
                    title.setSeeThrough(!crouch);
                }
                title.startInterpolationIfDirty();
            }
            if (parts.isEmpty()) return;
            float s = entity.getScale();
            // LivingEntityRenderer 와 같은 차례 (j 공간): 발 · 웅크림 내림 · 몸 방향 · 사람 크기 0.9375 · 모델 위 1.501
            // 2026-12-27 사람은 클라이언트와 같은 셈의 몸 방향 (Body — 서버의 yBodyRot 은 사람에게 맞지 않음), 마네킹은 그 엔티티의 값
            float yawBody = bd != null ? bd.yaw : entity instanceof ServerPlayer ? entity.getYRot() : entity.yBodyRot;
            Matrix4f root = new Matrix4f().translation(0, crouch ? -2F / 16F * s : 0F, 0)
                    .rotateY((float) Math.toRadians(180F - yawBody))
                    .scale(0.9375F * s)
                    .translate(0, 1.501F, 0);
            Matrix4f body = new Matrix4f(root);
            if (crouch) body.translate(0, -3.2F / 16F, 0).rotateX(-0.5F);
            Matrix4f head = new Matrix4f(root);
            if (crouch) head.translate(0, -4.2F / 16F, 0);
            head.rotateY((float) -Math.toRadians(Mth.wrapDegrees(entity.getYHeadRot() - yawBody)))
                    .rotateX((float) -Math.toRadians(entity.getXRot()));
            // 2026-11-13 뼈 몸 (VanillaRig — 싸우는 동안 모션): 등 장식 · 머리 뼈 장식은 뼈 몸의 몸통 · 머리를 따라감 (회전 베기 · 기울기)
            // 2026-12-27 사본: 그 사람 화면에 뼈 몸이 보일 때만 (내 모션 보기 · 연출 — 아니면 그 사람은 바닐라 몸을 봄)
            boolean rigShown = !self || (entity instanceof ServerPlayer owner && VanillaRig.ownRigShown(owner));
            Matrix4f[] rf = s == 1F && rigShown ? VanillaRig.frames(entity) : null;
            Matrix4f bodyR = rf != null ? rf[0] : body;
            Matrix4f headR = rf != null ? rf[1] : head;
            // 태운 표시 (사본): 엔티티 자리가 사람 키 (탄 자리 — 웅크리면 1.5) 라 발 기준 틀에서 그만큼 내림
            Matrix4f lift = self ? new Matrix4f().translation(0, -entity.getBbHeight(), 0) : null;
            Matrix4f bodyF = lift != null ? new Matrix4f(lift).mul(bodyR) : bodyR;
            Matrix4f headF = lift != null ? new Matrix4f(lift).mul(headR) : headR;
            double speed = bd != null ? bd.walk : Math.max(0, Math.min(1, entity.walkAnimation.speed()));
            float ageTicks = entity.tickCount;
            Map<Rig, Matrix4f[]> worlds = new HashMap<>();
            for (Part p : parts) {
                Matrix4f[] w = worlds.computeIfAbsent(p.rig(), r -> chain(r, "head".equals(r.root()) ? headF : bodyF, ageTicks, speed));
                Bone b = p.rig().bones().get(p.index());
                // 끝의 Y 180°: 아이템 표시의 뒤집힘을 되돌림 (VanillaModels.ITEM_FLIP — 2026-11-12 몹 모델과 같은 고침)
                Matrix4f d = new Matrix4f(w[p.index()]).scale(1F / b.k())
                        .translate(-(b.c0()[0] - 8F) / 16F, -(b.c0()[1] - 8F) / 16F, -(b.c0()[2] - 8F) / 16F)
                        .rotateY(VanillaModels.ITEM_FLIP);
                p.base().setTransformation(d);
                p.base().startInterpolationIfDirty();
                if (p.glow() != null) {
                    p.glow().setTransformation(d);
                    p.glow().startInterpolationIfDirty();
                }
            }
        }

        /** 뼈 사슬 (j 공간): T(자리 / 16) · Rz(z) · Ry(−y) · Rx(−x) — 움직이는 뼈는 모드 PieceModel.setupAnim 과 같은 각을 더함 */
        private static Matrix4f[] chain(Rig rig, Matrix4f base, float age, double speed) {
            List<Bone> bones = rig.bones();
            Matrix4f[] w = new Matrix4f[bones.size()];
            Map<String, Integer> at = new HashMap<>();
            for (int i = 0; i < bones.size(); i++) {
                Bone b = bones.get(i);
                at.put(b.name(), i);
                Integer pi = b.parent() == null ? null : at.get(b.parent());
                Matrix4f m = new Matrix4f(pi == null ? base : w[pi]);
                float[] r = {b.rot()[0], b.rot()[1], b.rot()[2]};
                float oy = b.off()[1];
                if (b.anim() != null) {
                    switch (b.anim()) {
                        case "cape" -> r[0] += (float) (speed * 35 + Math.sin(Math.toRadians(age / 20.0 * 100)) * 2);
                        case "wing_left", "wing_right" -> {
                            double flap = Math.sin(age * (0.14 + speed * 0.22)) * (9 + speed * 14);
                            r[1] += (float) ((b.anim().equals("wing_right") ? 1 : -1) * (flap + speed * 6));
                        }
                        case "flutter_left", "flutter_right", "flutter_low_left", "flutter_low_right" -> {
                            boolean low = b.anim().startsWith("flutter_low");
                            double flap = Math.sin(age * (0.95 + speed * 0.45) - (low ? 0.9 : 0)) * (14 + speed * 10) * (low ? 0.7 : 1);
                            r[1] += (float) ((b.anim().endsWith("right") ? 1 : -1) * (flap + speed * 8));
                        }
                        case "spin" -> r[1] += (float) (age * 2.0 % 360);
                        case "bob" -> oy -= (float) (Math.sin(age * 0.09) * 0.6);
                        default -> {
                        }
                    }
                }
                m.translate(b.off()[0] / 16F, oy / 16F, b.off()[2] / 16F)
                        .rotateZ((float) Math.toRadians(r[2])).rotateY((float) -Math.toRadians(r[1])).rotateX((float) -Math.toRadians(r[0]));
                w[i] = m;
            }
            return w;
        }
    }
}
