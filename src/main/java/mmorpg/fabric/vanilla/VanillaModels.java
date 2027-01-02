package mmorpg.fabric.vanilla;

import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.EntityAttachment;
import eu.pb4.polymer.virtualentity.api.elements.InteractionElement;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import mmorpg.core.Json;
import mmorpg.core.bedrock.Animator;
import mmorpg.core.bedrock.Ctx;
import mmorpg.core.bedrock.Geo;
import mmorpg.core.bedrock.RenderCtl;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.mob.BedrockMob;
import mmorpg.fabric.mob.MobData;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix4f;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 모드 없는 클라이언트의 몬스터 · 보스 · 소품 · 소환물 모습 (2026-11-07 로드맵 1번 2단계): 베드락 모델의 뼈마다 아이템 표시 엔티티 (뼈 아이템 모델 —
 * tools/vanilla_models.py) 를 엔티티 (모드 없는 클라이언트에는 보이지 않는 갑옷 거치대) 에 태우고, 동작은 서버가 클라이언트 BedrockRenderer 와 같은 계산
 * (core bedrock.Animator · RenderCtl) 으로 2 ~ 8틱마다 변환을 보냄 (그 사이는 표시 엔티티의 보간). 맞는 칸은 상호작용 엔티티 (때리면 그 엔티티를 때림).
 * 모드 클라이언트에는 보내지 않음 (지금 그리기 그대로).
 *
 * <p>변환 (블록 · 엔티티 발 기준, 자바 LivingEntityRenderer 와 같은 차례를 x 거울 j 공간 (j = (-x, y, z) 베드락) 으로):
 * T(0, -탄 높이) · S(크기) · Ry(180 - 몸 방향) · Rz(쓰러짐) · T(0, 1.501) · 뼈 사슬 [T(자리 / 16) · Rz(z) · Ry(-y) · Rx(-x) · S(크기)] ·
 * S(1 / k) · T(-(c0 - 8) / 16). 뼈 자리: 뿌리 (-px, py - 24, pz), 자식은 부모 pivot 과의 차이 (x 반대), 동작 위치 (-x, y, z) 를 더함.
 */
public final class VanillaModels {
    private VanillaModels() {}

    /** 아이템 표시가 아이템 모델을 Y 둘레로 돌려 그리는 각 (되돌림 — 표시 변환 끝에 곱함) */
    static final float ITEM_FLIP = (float) Math.PI;

    /** 엔티티 ID → 모습 */
    private static final Map<String, Look> LOOKS = new HashMap<>();
    private static final Map<Entity, MobModel> MODELS = new WeakHashMap<>();

    /** 엔티티 종류 하나의 모습 (뼈 아이템 모델 · 동작) */
    static final class Look {
        final String id;
        final Geo geo;
        final Animator animator;
        final RenderCtl ctl;
        final String path;
        /** 뼈 번호마다 아이템 모델 이름 (상자가 없으면 null) · 줄인 배 · 가운데 · 빛 겹 */
        final String[] model;
        final float[] k;
        final float[][] c0;
        final boolean[] glow;
        final int[] parent;
        final int[] order;
        /**
         * 2026-12-04 묶은 뼈 (크라켄 촉수 마디 — 뼈마다 표시 엔티티라 100 넘는 뼈를 줄임): 뼈 번호 → 상자를 함께 그리는 부모 번호 (-1 = 따로).
         * 묶인 뼈의 동작 회전은 부모에 더하고 (촉수 굽음을 절반의 마디로), 제 동작은 0 (그 아래 뼈는 묶인 뼈의 쉬는 자리를 거쳐 이어짐 — 묶은 상자와 맞음)
         */
        final int[] fold;
        /** 텍스처 이름 (default …) → 모델 경로 앞 ("" = 첫 텍스처, "<텍스처>/" = 다른 텍스처) */
        final Map<String, String> variant;
        final boolean ownDeath;
        final boolean saddled;

        Look(String id, Geo geo, Animator animator, RenderCtl ctl, String path, String[] model, float[] k, float[][] c0, boolean[] glow,
                int[] parent, int[] order, int[] fold, Map<String, String> variant, boolean ownDeath, boolean saddled) {
            this.id = id;
            this.geo = geo;
            this.animator = animator;
            this.ctl = ctl;
            this.path = path;
            this.model = model;
            this.k = k;
            this.c0 = c0;
            this.glow = glow;
            this.parent = parent;
            this.order = order;
            this.fold = fold;
            this.variant = variant;
            this.ownDeath = ownDeath;
            this.saddled = saddled;
        }

        ItemStack stack(int bone, String variantPrefix, boolean glowLayer) {
            ItemStack s = new ItemStack(Items.PAPER);
            s.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(Mmorpg.NS,
                    "vmob/" + path + "/" + variantPrefix + model[bone] + (glowLayer ? "_glow" : "")));
            return s;
        }
    }

    /**
     * 엔티티 종류에 제 죽음 동작 (die) 이 있는지 — 모드 클라이언트 (BedrockRenderer) 와 바닐라 뼈 몸 (여기) 이 바닐라처럼 옆으로 쓰러뜨리지 않는 종류라
     * 죽을 때 서버가 die 를 틀어야 함 (0.32.0 공허 몬스터 · 2026-12-04 나라 몬스터)
     */
    public static boolean ownDeath(net.minecraft.world.entity.Entity e) {
        Look look = LOOKS.get(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString());
        return look != null && look.ownDeath;
    }

    static void init() {
        Map<String, Object> data = read("/assets/mmorpg/bedrock/entities.json");
        Map<String, Object> manifest = read("/mmorpg/vanilla_models.json");
        Map<String, Object> ents = map(data.get("entities"));
        Map<String, Object> models = map(data.get("models"));
        Map<String, Object> anims = map(data.get("animations"));
        Map<String, Object> ctls = map(data.get("render_controllers"));
        Map<String, Object> mModels = map(manifest.get("models"));
        Map<String, Object> mTex = map(manifest.get("textures"));
        for (Map.Entry<String, Object> en : ents.entrySet()) {
            try {
                Look look = look(en.getKey(), map(en.getValue()), models, anims, ctls, mModels, mTex);
                if (look != null) LOOKS.put(en.getKey(), look);
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[vanilla] model {}: {}", en.getKey(), e.toString());
            }
        }
        Mmorpg.LOG.info("[vanilla] mob models {}", LOOKS.size());
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof BedrockMob mob) attach(mob);
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            MobModel m = MODELS.remove(entity);
            if (m != null) m.destroy();
        });
    }

    private static Look look(String id, Map<String, Object> d, Map<String, Object> models, Map<String, Object> anims, Map<String, Object> ctls,
            Map<String, Object> mModels, Map<String, Object> mTex) {
        String geoId = String.valueOf(map(d.get("geometry")).get("default"));
        Map<String, Object> mm = map(mModels.get(geoId));
        if (mm.isEmpty()) return null;
        Geo geo = Geo.parse(map(models.get(geoId)));
        MobData.Def def = MobData.get(id);
        List<String> props = def == null ? List.of() : def.propNames();
        Animator animator = new Animator(geo, d, anims, props);
        RenderCtl ctl = RenderCtl.defaults();
        if (d.get("render_controllers") instanceof List<?> rcs && !rcs.isEmpty() && ctls.get(String.valueOf(rcs.get(0))) instanceof Map<?, ?> m) {
            @SuppressWarnings("unchecked") Map<String, Object> cm = (Map<String, Object>) m;
            ctl = RenderCtl.parse(cm, animator.ctx);
        }
        int n = geo.bones.size();
        String[] model = new String[n];
        float[] k = new float[n];
        float[][] c0 = new float[n][];
        boolean[] glow = new boolean[n];
        Map<String, Object> bones = map(mm.get("bones"));
        for (Geo.Bone b : geo.bones) {
            Map<String, Object> bo = map(bones.get(b.name));
            if (bo.isEmpty()) continue;
            model[b.index] = String.valueOf(bo.get("model"));
            k[b.index] = (float) num(bo.get("k"), 1);
            List<?> c = bo.get("c0") instanceof List<?> l ? l : List.of(8, 8, 8);
            c0[b.index] = new float[]{(float) num(c.get(0), 8), (float) num(c.get(1), 8), (float) num(c.get(2), 8)};
            glow[b.index] = Boolean.TRUE.equals(bo.get("glow"));
        }
        int[] parent = new int[n];
        for (Geo.Bone b : geo.bones) {
            Geo.Bone p = b.parent == null ? null : geo.bone(b.parent);
            parent[b.index] = p == null || p == b ? -1 : p.index;
        }
        int[] order = new int[n];
        boolean[] done = new boolean[n];
        int[] at = {0};
        for (int i = 0; i < n; i++) visit(i, parent, done, order, at, 0);
        int[] fold = new int[n];
        java.util.Arrays.fill(fold, -1);
        for (Map.Entry<String, Object> f : map(mm.get("fold")).entrySet()) {
            Geo.Bone c = geo.bone(f.getKey());
            Geo.Bone p = geo.bone(String.valueOf(f.getValue()));
            if (c != null && p != null && c != p) fold[c.index] = p.index;
        }
        List<?> slugs = mm.get("textures") instanceof List<?> l ? l : List.of();
        String base = slugs.isEmpty() ? "" : String.valueOf(slugs.get(0));
        Map<String, String> variant = new LinkedHashMap<>();
        for (Map.Entry<String, Object> t : map(d.get("textures")).entrySet()) {
            String slug = String.valueOf(mTex.getOrDefault(String.valueOf(t.getValue()), base));
            variant.put(t.getKey().toLowerCase(Locale.ROOT), slug.equals(base) ? "" : slug + "/");
        }
        boolean saddled = def != null && def.components().containsKey("minecraft:is_saddled");
        return new Look(id, geo, animator, ctl, String.valueOf(mm.get("path")), model, k, c0, glow, parent, order, fold, variant,
                animator.anim("die") != null, saddled);
    }

    private static void visit(int i, int[] parent, boolean[] done, int[] order, int[] at, int depth) {
        if (done[i] || depth > parent.length) return;
        if (parent[i] >= 0) visit(parent[i], parent, done, order, at, depth + 1);
        if (done[i]) return;
        done[i] = true;
        order[at[0]++] = i;
    }

    /**
     * 2026-11-14 변신 몹 (워로드 곰 · 드라군 용 — 쓴 사람이 몹이 됨) 을 쓴 사람 (모드 없는 클라이언트) 에게서 숨김: 서버는 그 사람의 1 · 3인칭을 모름 → 1인칭으로 보면
     * 눈이 몹 몸 안 (CI 43577665879 1인칭 영상 — 일어선 곰의 머리 · 몸 · 팔이 화면을 가렸음). 다른 사람은 그대로 봄
     */
    private static final Map<Entity, java.util.Set<java.util.UUID>> HIDDEN = new WeakHashMap<>();

    public static void hideFrom(Entity mob, ServerPlayer viewer) {
        if (mob == null || viewer == null) return;
        HIDDEN.computeIfAbsent(mob, k -> new java.util.HashSet<>()).add(viewer.getUUID());
        MobModel m = MODELS.get(mob);
        if (m != null) {
            for (ServerGamePacketListenerImpl c : new ArrayList<>(m.getWatchingPlayers())) {
                if (c.getPlayer().getUUID().equals(viewer.getUUID())) m.stopWatching(c);
            }
        }
    }

    static boolean hiddenFrom(Entity mob, ServerPlayer viewer) {
        java.util.Set<java.util.UUID> h = HIDDEN.get(mob);
        return h != null && h.contains(viewer.getUUID());
    }

    /**
     * 2027-01-02 변신한 몸을 쓴 사람 (모드 없는 클라이언트) 에게는 표시한 사본으로 (스피릿 브롤러 — 정령의 몸): 카메라 3.2칸 안의 칸은 리소스 팩 셰이더가 버려 ({@link SelfRig}) 1인칭
     * 화면을 가리지 않고, 3인칭 (F5) 에서는 그대로 보임. 다른 사람은 본래 그림. 표시한 사본이 없는 종류면 그냥 숨김
     */
    public static void selfView(Entity mob, ServerPlayer viewer) {
        if (mob == null || viewer == null || !VanillaClients.isVanilla(viewer)) return;
        hideFrom(mob, viewer);
        Look look = LOOKS.get(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString());
        if (!(mob instanceof BedrockMob b) || look == null || !SELF_TYPES.contains(look.id) || mob.isRemoved()) return;
        MobModel m = new MobModel(b, look, viewer.getUUID());
        EntityAttachment.ofTicking(m, mob);
        m.attached = true;
        if (m.getWatchingPlayers().isEmpty()) return;
        ClientboundSetPassengersPacket mount = new ClientboundSetPassengersPacket(mob);
        for (ServerGamePacketListenerImpl c : new ArrayList<>(m.getWatchingPlayers())) c.send(mount);
    }

    /** 내 화면용 사본이 지금 있어야 할 자리 (서버가 틱마다 — {@link #selfAt}) */
    private static final Map<Entity, net.minecraft.world.phys.Vec3> SELF_AT = new WeakHashMap<>();

    /**
     * 2027-01-02 내 화면용 사본 ({@link #selfView}) 을 at 에 그림: 몸은 클라이언트의 자리 보간 (3틱) 만큼 앞당겨 놓으므로 돌진하면 내 카메라보다 두세 칸 앞서 표시 픽셀을 버리는 거리 (3.2칸)
     * 밖에 조각이 보였음 (볼트 다이브 영상 CI 53313908756). 보간된 자리를 서버도 똑같이 셈해 그 차이만큼 사본을 되돌려 늘 내 몸 자리에 둠
     */
    public static void selfAt(Entity mob, net.minecraft.world.phys.Vec3 at) {
        if (mob != null && at != null) SELF_AT.put(mob, at);
    }

    /** 내 화면용 (표시한) 사본을 만들 종류 — 사람이 변신하는 몸 */
    private static final java.util.Set<String> SELF_TYPES = java.util.Set.of("rpg:spirit_fox3", "rpg:spirit_leviathan", "rpg:spirit_thunderbird", "rpg:spirit_elk", "rpg:spirit_bear");

    /** {@link #selfView} 가 쓰는 뼈 아이템 정의 (rpg:&lt;경로&gt;) — SelfRig 가 팩에 사본을 만듦 */
    static List<String> selfItems() {
        List<String> out = new ArrayList<>();
        for (String id : SELF_TYPES) {
            Look l = LOOKS.get(id);
            if (l == null) continue;
            for (int i = 0; i < l.model.length; i++) {
                if (l.model[i] == null) continue;
                out.add("vmob/" + l.path + "/" + l.model[i]);
                if (l.glow[i]) out.add("vmob/" + l.path + "/" + l.model[i] + "_glow");
            }
        }
        return out;
    }

    static void attach(BedrockMob mob) {
        if (MODELS.containsKey(mob)) return;
        Look look = LOOKS.get(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString());
        if (look == null) return;
        MobModel m = new MobModel(mob, look);
        MODELS.put(mob, m);
        EntityAttachment.ofTicking(m, mob); // 이미 보던 사람은 여기서 startWatching (크기를 보냄)
        m.attached = true;
        // 태우기: 홀더가 엔티티에 등록된 뒤에야 Polymer 가 태우는 패킷에 뼈 번호를 실음 (ofTicking 안의 startWatching 때는 아직 — 그때 보내면 빈 목록,
        // CI 43107622066 클라이언트 기록 passengers 0) → 붙인 뒤 이미 보던 사람에게 한 번
        if (!m.getWatchingPlayers().isEmpty()) {
            ClientboundSetPassengersPacket mount = new ClientboundSetPassengersPacket(mob);
            for (ServerGamePacketListenerImpl c : new ArrayList<>(m.getWatchingPlayers())) c.send(mount);
        }
    }

    /** 엔티티 하나의 뼈 표시 엔티티 묶음 — 모드 없는 클라이언트만 봄 */
    static final class MobModel extends ElementHolder {
        private final BedrockMob mob;
        private final Look look;
        private final ItemDisplayElement[] bones;
        private final ItemDisplayElement[] glows;
        private final InteractionElement hit;
        private final boolean[] shown;
        private String variant = "";
        private int age;
        private int every = 2;
        private float hitW = -1;
        private float hitH = -1;
        /** 2026-11-13 직업 스킬의 3D 몹 (드라군 변신의 용 — 늘 시전자 곁): 가까우면 틱마다 자세 (빠른 동작 — 꼬리 휩쓸기 · 내리꽂기 — 의 뼈가 곧게 이어지며 줄어 보이지 않게) */
        private final boolean quick;
        /** 엔티티에 붙음 (EntityAttachment 등록 뒤 — 태우는 패킷에 뼈 번호가 실림) */
        boolean attached;
        /** 2027-01-02 이 사람의 화면에만 (표시한 그림 — {@link #selfView}), 아니면 null */
        private final java.util.UUID self;
        /** 내 화면용: 클라이언트가 보간한 몸 자리 (LivingEntity 의 3걸음 보간과 같은 셈) · 마지막으로 보낸 자리 · 남은 걸음 */
        private net.minecraft.world.phys.Vec3 sim;
        private net.minecraft.world.phys.Vec3 sent;
        private int steps;

        MobModel(BedrockMob mob, Look look) {
            this(mob, look, null);
        }

        MobModel(BedrockMob mob, Look look, java.util.UUID self) {
            this.mob = mob;
            this.look = look;
            this.self = self;
            int n = look.geo.bones.size();
            bones = new ItemDisplayElement[n];
            glows = new ItemDisplayElement[n];
            shown = new boolean[n];
            // 2026-12-24 거르지 않음 (크기 0 = 늘 그림 — 사용자 "가끔 보스가 보임 평소에는 안보임"): 뼈 표시는 몸 꼭대기 (탄 자리) 에 붙고 바닐라의 거르는 상자는
            // 그 자리에서 위로만 [꼭대기, 꼭대기 + 키] 라 몸 (꼭대기 아래로 그림) 을 덮지 못함 — 머리 위가 화면 밖이면 (곁에서 몸통을 보거나 발밑 몹을 내려다볼 때)
            // 보스 · 몹이 통째로 사라졌음. 이야기 배우 (아래) 와 같게 모든 몹을
            float w = 0F;
            float h = 0F;
            for (int i = 0; i < n; i++) {
                if (look.model[i] == null) continue;
                bones[i] = element(stack(i, false), w, h);
                shown[i] = true;
                if (look.glow[i]) glows[i] = element(stack(i, true), w, h);
            }
            // 2026-11-13 아군 몹 (TyrfingWarrior — 맞지 않음 · 조준에도 잡히지 않음) 은 맞는 칸이 없음: 드라군 변신의 용은 시전자 몸을 감싸 조준 · 평타를 가로막았음
            boolean ally = mob instanceof mmorpg.fabric.mob.TyrfingWarrior;
            hit = ally || self != null ? null : InteractionElement.redirect(mob);
            // 2026-11-13 룬 스킬 몹도 1틱마다 (그림자 분신 · 기의 화신의 0.2초 주먹 비 — 2틱마다 보면 0 · 0.1초만 보여 주먹이 늘 거둔 자세로 멈춰 보임)
            String typeId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString();
            // 2026-12-20 7장 이야기 배우 (헬 · 환영 헬 · 망자의 손) 도 — 연출의 느린 손짓 · 버티는 떨림
            quick = ally && (mmorpg.fabric.mob.TyrfingWarrior.JOB_MOBS.contains(typeId) || mmorpg.fabric.mob.TyrfingWarrior.RUNE_MOBS.contains(typeId)
                    || mmorpg.fabric.mob.TyrfingWarrior.STORY_MOBS.contains(typeId));
            // 2026-12-20 이야기 배우의 키 라이트 (헬헤임의 밤에도 흰 옷 · 창백한 손이 보이게 — 빛 띠 (glow) 는 원래 밝음)
            net.minecraft.util.Brightness key = STORY_LIGHT.get(typeId);
            if (key == null && SPIRITS.contains(typeId)) key = SPIRIT_LIGHT;
            if (key != null) for (ItemDisplayElement e : bones) if (e != null) e.setBrightness(key);
            // 2026-12-20 이야기 배우는 거르지 않음 (크기 0 = 늘 그림): 뼈 표시는 몸 꼭대기 (탄 자리) 에 붙어 거르는 상자가 [꼭대기, 꼭대기 + 2 × 키] —
            // 몸보다 위라, 가까이서 수평으로 찍는 연출 컷 (다리 복도 · 등 뒤) 에서는 상자가 화면 밖이라 헬이 통째로 사라졌음 (CI 50581670454 「30년 만의 인사」 마지막 컷 ·
            // 「등을 맞댐」 둘레). 배우는 몇 안 되어 늘 그려도 됨
            if (mmorpg.fabric.mob.TyrfingWarrior.STORY_MOBS.contains(typeId)) {
                for (ItemDisplayElement e : bones) if (e != null) e.setDisplaySize(0F, 0F);
                for (ItemDisplayElement e : glows) if (e != null) e.setDisplaySize(0F, 0F);
                // 2026-12-26 멀리서도 그림 (표시 엔티티는 기본 64칸까지만): 거대한 헬의 환영 (필드 밖 R + 7 · 키 약 16칸) 은 반대편 가장자리에서 55칸 남짓 —
                // 3인칭 카메라 · 필드 밖에서 보는 사람에게도 끊기지 않게. 배우는 몇 안 되어 192칸까지
                // (CI 51902221462 영상에서 환영이 안 보인 것은 이것이 아니라 헬헤임의 문에 끌려간 찍는 사람 반대쪽 = 카메라 뒤에 섰기 때문 — BossHel.demoPick 이 제자리로 되돌림)
                for (ItemDisplayElement e : bones) if (e != null) e.setViewRange(3F);
                for (ItemDisplayElement e : glows) if (e != null) e.setViewRange(3F);
            }
            if (SPIRITS.contains(typeId)) { // 2027-01-02 바로 곁의 커다란 정령 (바위곰 · 거인) 이 1인칭에서 거르는 상자가 화면 밖이라 사라지지 않게 — 몇 안 되어 늘 그림
                for (ItemDisplayElement e : bones) if (e != null) e.setDisplaySize(0F, 0F);
                for (ItemDisplayElement e : glows) if (e != null) e.setDisplaySize(0F, 0F);
            }
            if (hit != null) {
                resizeHit();
                addElement(hit);
            }
            pose(); // 처음 보일 때부터 자세 (뼈가 한 점에 모였다 퍼지지 않게)
        }

        /** 2027-01-02 정령술사의 정령 (동물 정령 · 태초의 짐승 · 정령의 몸): 스스로 빛나는 몸 — 땅속에서 솟을 때 · 어두운 굴에서도 또렷하게 (영상: 물뱀이 솟는 첫 칸이 새까맸음) */
        static final java.util.Set<String> SPIRITS = java.util.Set.of("rpg:spirit_fox", "rpg:spirit_serpent", "rpg:spirit_bird", "rpg:spirit_stag", "rpg:spirit_bear",
                "rpg:spirit_ninetail", "rpg:spirit_fox3", "rpg:spirit_leviathan", "rpg:spirit_thunderbird", "rpg:spirit_elk");
        static final net.minecraft.util.Brightness SPIRIT_LIGHT = new net.minecraft.util.Brightness(12, 15);
        static final Map<String, net.minecraft.util.Brightness> STORY_LIGHT = Map.of(
                "rpg:story_hel", new net.minecraft.util.Brightness(10, 15),
                "rpg:story_hel_phantom", new net.minecraft.util.Brightness(7, 15),
                "rpg:story_dead_hand", new net.minecraft.util.Brightness(8, 15),
                // 2026-12-27 로키 (공허 속 마술 무대 — 엔드: 하늘 빛이 없어 조명 블록 곁만 밝음) · 가면 무도회의 거울 분신
                "rpg:boss_loki", new net.minecraft.util.Brightness(9, 15),
                "rpg:prop_loki_mirror", new net.minecraft.util.Brightness(9, 15),
                // 2027-01-01 발드르 (빛이 꺼진 전당 — 엔드): 흰 돌판 · 금이 회보라 · 갈색으로 죽어 보여서 (CI 53136669937 영상) 기둥과 같은 밝기로
                "rpg:boss_baldr", new net.minecraft.util.Brightness(13, 15));

        /** 뼈 i 의 아이템 (내 화면용이면 표시한 사본) */
        private ItemStack stack(int i, boolean glowLayer) {
            ItemStack s = look.stack(i, variant, glowLayer);
            return self == null ? s : SelfRig.mark(s);
        }

        private ItemDisplayElement element(ItemStack stack, float w, float h) {
            ItemDisplayElement e = new ItemDisplayElement(stack);
            e.setInterpolationDuration(every);
            e.setDisplaySize(w, h);
            e.ignorePositionUpdates();
            addPassengerElement(e);
            return e;
        }

        private void resizeHit() {
            if (hit == null) return;
            float w = mob.getBbWidth();
            float h = mob.getBbHeight();
            if (w != hitW || h != hitH) {
                hitW = w;
                hitH = h;
                hit.setSize(Math.max(0.1F, w), Math.max(0.1F, h));
            }
        }

        /**
         * 뼈를 보기 시작 (짝을 맺을 때 · 이미 보던 사람에게 홀더를 붙일 때): 뼈 표시 엔티티를 띄운 뒤
         * <ol>
         * <li>대역 갑옷 거치대의 크기 (SCALE — 거치대 키 × 크기 = 엔티티 키, 뼈가 타는 높이): 짝을 맺을 때의 속성 패킷은 서버에 만들어진 속성만 실으므로
         *     (크기 속성을 건드린 적 없는 몹은 빠짐 — 2026-11-11 샐러맨더 (키 0.8) 의 뼈가 거치대 키 1.975 에 타서 1.2칸 떠 있던 원인) 크기를 담아 한 번 더 보냄
         *     (Polymer 가 VanillaEntities.StandIn 의 대역 크기로 바꿈)</li>
         * <li>태우기: Polymer 는 탄 것을 짝을 맺을 때 (addPairing) 만 태우는 패킷에 실음 — 엔티티를 불러온 때 (ENTITY_LOAD) 는 곁의 사람과 이미 짝을 맺은
         *     뒤라 이미 보던 사람에게는 뼈가 태워지지 않고 처음 자리에 머물렀음 (곁에서 솟은 샐러맨더가 땅에 묻히고 따라오지 않던 원인 — 이름표 (진짜 탄 것) 가
         *     있는 몬스터는 이름표가 탈 때의 패킷에 뼈가 같이 실려 괜찮았음). 붙인 뒤 (attach — 홀더가 엔티티에 등록된 뒤) 보냄 (Polymer 가 이 사람이 보는
         *     뼈 번호를 더함)</li>
         * </ol>
         */
        @Override
        public boolean startWatching(ServerGamePacketListenerImpl player) {
            if (VanillaClients.isModded(player.getPlayer())) return false;
            if (self != null ? !self.equals(player.getPlayer().getUUID()) : hiddenFrom(mob, player.getPlayer())) return false; // 변신 몹 — 쓴 사람의 1인칭 화면을 가리지 않게
            if (!super.startWatching(player)) return false;
            AttributeInstance size = mob.getAttribute(Attributes.SCALE);
            if (size != null) player.send(new ClientboundUpdateAttributesPacket(mob.getId(), List.of(size)));
            if (attached) player.send(new ClientboundSetPassengersPacket(mob)); // 붙인 뒤 짝을 맺은 사람 (Polymer 도 보냄 — 겹쳐도 같음)
            return true;
        }

        @Override
        protected void onTick() {
            if (getWatchingPlayers().isEmpty()) return;
            age++;
            resizeHit();
            if (self != null) follow();
            int rate = rate();
            if (rate != every) {
                every = rate;
                for (ItemDisplayElement e : bones) if (e != null) e.setInterpolationDuration(rate);
                for (ItemDisplayElement e : glows) if (e != null) e.setInterpolationDuration(rate);
            }
            if (age % every != 0 && age > 1) return;
            pose();
        }

        /** 내 화면용: 클라이언트의 자리 보간을 따라 셈 */
        private void follow() {
            net.minecraft.world.phys.Vec3 t = mob.position();
            if (sim == null || sim.distanceToSqr(t) > 64 * 64) {
                sim = t;
                steps = 0;
            } else if (!t.equals(sent)) steps = 3;
            sent = t;
            if (steps > 0) {
                sim = sim.add(t.subtract(sim).scale(1.0 / steps));
                steps--;
            }
        }

        /** 내 화면용 사본을 제자리로 되돌리는 몫 (칸) */
        private net.minecraft.world.phys.Vec3 shift() {
            net.minecraft.world.phys.Vec3 at = self == null || sim == null ? null : SELF_AT.get(mob);
            net.minecraft.world.phys.Vec3 d = at == null ? net.minecraft.world.phys.Vec3.ZERO : at.subtract(sim);
            return d.lengthSqr() > 12 * 12 ? net.minecraft.world.phys.Vec3.ZERO : d;
        }

        /** 가장 가까운 모드 없는 클라이언트까지 — 가까우면 2틱, 멀면 4 · 8틱마다 */
        private int rate() {
            double best = Double.MAX_VALUE;
            for (ServerGamePacketListenerImpl c : getWatchingPlayers()) {
                ServerPlayer p = c.getPlayer();
                best = Math.min(best, p.distanceToSqr(mob));
            }
            if (quick && best < 32 * 32 && !(mob instanceof mmorpg.fabric.mob.TyrfingWarrior w && w.calm)) return 1;
            return best < 32 * 32 ? 2 : best < 64 * 64 ? 4 : 8;
        }

        private void pose() {
            Look L = look;
            Ctx ctx = L.animator.ctx;
            double[] v = new double[ctx.size()];
            float speed = mob.walkAnimation.speed();
            v[Ctx.LIFE_TIME] = mob.tickCount / 20.0;
            v[Ctx.MOVE_SPEED] = speed;
            v[Ctx.DISTANCE_MOVED] = mob.walkAnimation.position();
            v[Ctx.HURT_TIME] = mob.hurtTime;
            v[Ctx.TARGET_X] = mob.getXRot();
            v[Ctx.TARGET_Y] = Mth.wrapDegrees(mob.getYHeadRot() - mob.yBodyRot);
            v[Ctx.ON_GROUND] = mob.onGround() ? 1 : 0;
            v[Ctx.IN_WATER] = mob.isInWater() ? 1 : 0;
            v[Ctx.HEALTH] = mob.getHealth();
            v[Ctx.MAX_HEALTH] = mob.getMaxHealth();
            v[Ctx.GROUND_SPEED] = mob.getDeltaMovement().horizontalDistance() * 20;
            v[Ctx.IS_MOVING] = speed > 0.01 ? 1 : 0;
            v[Ctx.IS_SADDLED] = L.saddled ? 1 : 0;
            for (String p : ctx.props()) {
                int slot = ctx.prop(p);
                if (slot >= 0) v[slot] = mob.prop(p);
            }
            long now = mob.level().getGameTime();
            List<Animator.Playing> playing = new ArrayList<>();
            for (BedrockMob.Playing p : mob.syncedAnims()) playing.add(new Animator.Playing(p.anim(), Math.max(0, (now - p.start()) / 20.0), p.stop()));
            int n = L.geo.bones.size();
            Animator.Pose pose = new Animator.Pose(n);
            L.animator.apply(v, playing, pose);
            // 묶은 뼈: 동작 회전을 부모로 (아래 뼈부터 — 묶음이 이어져도 끝까지 모임)
            for (int idx = n - 1; idx >= 0; idx--) {
                int i = L.order[idx];
                int f = L.fold[i];
                if (f < 0) continue;
                for (int j = 0; j < 3; j++) {
                    pose.rot[f * 3 + j] += pose.rot[i * 3 + j];
                    pose.rot[i * 3 + j] = 0;
                    pose.pos[i * 3 + j] = 0;
                }
            }
            boolean[] vis = null;
            if (L.ctl.hasVisibility()) {
                vis = new boolean[n];
                L.ctl.visibility(v, L.geo, vis);
            }
            String key = L.ctl.texture(v);
            String var = key == null ? "" : L.variant.getOrDefault(key.toLowerCase(Locale.ROOT), "");
            boolean retexture = !var.equals(variant);
            variant = var;
            boolean hidden = mob.isInvisible();

            float scale = mob.getScale();
            net.minecraft.world.phys.Vec3 off = shift();
            Matrix4f root = new Matrix4f().translation((float) off.x, (float) (off.y - VanillaEntities.riderHeight(mob)), (float) off.z)
                    .scale(scale)
                    .rotateY((float) Math.toRadians(180F - mob.yBodyRot));
            if (mob.deathTime > 0 && !L.ownDeath) {
                float f = Math.min(1F, Mth.sqrt((mob.deathTime - 1F) / 20F * 1.6F));
                root.rotateZ((float) Math.toRadians(f * 90F));
            }
            root.translate(0, 1.501F, 0);
            Matrix4f[] world = new Matrix4f[n];
            for (int idx = 0; idx < n; idx++) {
                int i = L.order[idx];
                Geo.Bone b = L.geo.bones.get(i);
                int p = L.parent[i];
                double ox;
                double oy;
                double oz;
                if (p < 0) {
                    ox = -b.pivot[0];
                    oy = b.pivot[1] - 24;
                    oz = b.pivot[2];
                } else {
                    Geo.Bone pb = L.geo.bones.get(p);
                    ox = -(b.pivot[0] - pb.pivot[0]);
                    oy = b.pivot[1] - pb.pivot[1];
                    oz = b.pivot[2] - pb.pivot[2];
                }
                int k3 = i * 3;
                ox -= pose.pos[k3];
                oy += pose.pos[k3 + 1];
                oz += pose.pos[k3 + 2];
                double rx = b.rotation[0] + pose.rot[k3];
                double ry = b.rotation[1] + pose.rot[k3 + 1];
                double rz = b.rotation[2] + pose.rot[k3 + 2];
                Matrix4f m = new Matrix4f(p < 0 || world[p] == null ? root : world[p]);
                m.translate((float) (ox / 16), (float) (oy / 16), (float) (oz / 16));
                m.rotateZ((float) Math.toRadians(rz)).rotateY((float) -Math.toRadians(ry)).rotateX((float) -Math.toRadians(rx));
                m.scale((float) pose.scale[k3], (float) pose.scale[k3 + 1], (float) pose.scale[k3 + 2]);
                world[i] = m;
            }
            for (int i = 0; i < n; i++) {
                if (bones[i] == null) continue;
                boolean show = !hidden && (vis == null || vis[i]);
                if (retexture || show != shown[i]) {
                    bones[i].setItem(show ? stack(i, false) : ItemStack.EMPTY);
                    if (glows[i] != null) glows[i].setItem(show ? stack(i, true) : ItemStack.EMPTY);
                    shown[i] = show;
                }
                if (!show) continue;
                float kk = L.k[i] <= 0 ? 1F : L.k[i];
                float[] c = L.c0[i];
                // 끝의 Y 180°: 아이템 표시는 아이템 모델을 Y 둘레로 180° 돌려 그림 (DisplayRenderer.ItemDisplayRenderer) — 되돌리지 않으면 뼈마다 제자리에서
                // 뒤로 돌아 그려짐 (2026-11-12 사용자 "드라우그 저렇게 안생기지 않았나" — 얼굴이 뒤통수에 · 방패 · 도끼 · 망토가 뒤집혀 있었음)
                Matrix4f d = new Matrix4f(world[i]).scale(1F / kk).translate(-(c[0] - 8F) / 16F, -(c[1] - 8F) / 16F, -(c[2] - 8F) / 16F)
                        .rotateY(ITEM_FLIP);
                bones[i].setTransformation(d);
                bones[i].startInterpolationIfDirty();
                if (glows[i] != null) {
                    glows[i].setTransformation(d);
                    glows[i].startInterpolationIfDirty();
                }
            }
        }
    }

    // ------------------------------------------------------------ 읽기

    private static Map<String, Object> read(String resource) {
        try (InputStream in = VanillaModels.class.getResourceAsStream(resource)) {
            if (in == null) return Map.of();
            return Json.parseObject(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException e) {
            Mmorpg.LOG.warn("[vanilla] {}: {}", resource, e.toString());
            return Map.of();
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object o) {
        return o instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
    }

    private static double num(Object o, double def) {
        return o instanceof Number x ? x.doubleValue() : def;
    }
}
