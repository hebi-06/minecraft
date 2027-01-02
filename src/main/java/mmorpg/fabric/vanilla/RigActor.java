package mmorpg.fabric.vanilla;

import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ChunkAttachment;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.motion.MotionPoses;
import mmorpg.fabric.npc.GodNpcs;
import mmorpg.fabric.motion.Pose;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Brightness;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 2026-12-19 뼈 몸 배우 (사용자 "스토리에 속성 신이랑 싸우는 갓도 넣고 싶음 스토리 보스로 번개랑 불만 플레이어랑 싸우게 하고 싶은네" · 고른 모습 "사람 크기 + 거대한
 * 형상"): 플레이어 뼈 몸 ({@link VanillaRig} — 뼈 10 · 스킨 픽셀마다 색) 을 사람에게 태우지 않고 세계의 한 자리에 세움. 신 보스의 몸 · 등 뒤에 솟는 거대한 빛의
 * 형상 · 연출 배우가 씀. 표시 엔티티라 모드 · 모드 없는 클라이언트가 같은 것을 봄 (보스 엔티티 자체는 보이지 않음 — 맞는 칸 · 체력 · 보스 막대만).
 * <ul>
 * <li>몸: 스킨 그림 (64 × 64 — 자원 경로) 의 픽셀 색을 뼈 모델 (rpg:vrig/&lt;형&gt;/&lt;뼈&gt;) 의 색으로 · 머리 장식 (머리 뼈를 따라감) · 두 손에 든 것</li>
 * <li>움직임: {@link #moveTo} (자리 · 몸 방향 — 걸은 만큼 다리를 젓고 팔을 흔듦) · {@link #play} (플레이어 동작 — MotionPoses, 모드 · 뼈 몸과 같은 자세) ·
 * {@link #scaleTo} (크기 — 솟아오름 · 줄어듦)</li>
 * <li>빛의 형상: {@link Look#flat} 한 색 + 늘 밝게 ({@link #spawn} 의 look.glow)</li>
 * </ul>
 * 자세 셈은 VanillaRig.Rig.pose 와 같은 차례 (바닐라 HumanoidModel 자세 → 동작 자세를 무게만큼 섞음 → 뿌리) — 사람에게 타지 않으므로 탄 높이를 빼지 않고, 웅크림 ·
 * 꾸미기 · 뒤로 잡는 무기는 없음.
 */
public final class RigActor extends ElementHolder {
    /**
     * 모습: 스킨 그림의 자원 경로 · 가는 팔 · 머리 장식 · 주 손 · 다른 손 아이템 모델 (없으면 null) · 한 색 (빛의 형상 — null 이면 스킨 색) · 늘 밝게 ·
     * 등 소품 (신 NPC 와 같은 자료 — gods.json props: 발 기준 픽셀 · ops, 몸통을 따라 기울고 돎)
     */
    public record Look(String skin, boolean slim, String head, String main, String off, Integer flat, boolean glow, List<GodNpcs.Prop> props) {
        public Look(String skin, boolean slim, String head, String main, String off) {
            this(skin, slim, head, main, off, null, false, List.of());
        }

        /** 같은 모습에 등 소품 */
        public Look withProps(List<GodNpcs.Prop> p) {
            return new Look(skin, slim, head, main, off, flat, glow, p == null ? List.of() : List.copyOf(p));
        }

        /** 같은 모습을 늘 밝게 (밤의 싸움터에서도 신이 또렷이 — 2026-12-19 이나에) */
        public Look bright() {
            return new Look(skin, slim, head, main, off, flat, true, props);
        }

        /** 같은 모습을 한 색의 빛으로 (등 뒤의 거대한 형상 — 머리 장식은 빼고 손에 든 것 · 등 소품은 제 색 그대로 늘 밝게) */
        public Look light(int rgb) {
            return new Look(skin, slim, null, main, off, rgb, true, props);
        }
    }

    private static final float PI = (float) Math.PI;
    private static final Vector3f HIP = new Vector3f(0, 12, 0);
    private static final float FLIP_PIVOT = 0.55F;
    private static final Map<String, VanillaRig.Skin> SKINS = new HashMap<>();
    private static final List<RigActor> ALL = new ArrayList<>();
    /** 시험: 지금까지 세운 배우 수 */
    public static int made;

    private final ServerLevel level;
    private final Vec3 origin;
    private final boolean slim;
    /** 2026-12-24 이 사람에게만 보임 (null 이면 모두) */
    private final java.util.UUID only;
    private final ItemDisplayElement[] bones = new ItemDisplayElement[VanillaRig.BONES];
    private final ItemDisplayElement main;
    private final ItemDisplayElement off;
    private final ItemDisplayElement hat;
    /** 등 소품 (look.props 와 같은 차례) */
    private final List<GodNpcs.Prop> backProps;
    private final List<ItemDisplayElement> back = new ArrayList<>();
    /** 등 소품마다 잠깐 커지는 정도 (0 ~ 1 — 북이 울림) */
    private float[] backPulse;
    private Vec3 pos;
    /** 몸 방향 (도 — 마크 yaw: 0 남 · 90 서) */
    private float yaw;
    private float headYaw;
    private float headPitch;
    private float scale = 1;
    private boolean mainShown = true;
    private boolean offShown = true;
    private boolean ended;
    // 동작
    private String motion;
    private MotionPoses.Motion m;
    private double start;
    private int ticks;
    private final Pose pose = new Pose();
    // 걸음
    private double lastX = Double.NaN;
    private double lastZ;
    private float walkPos;
    private float walkSpeed;
    private int age;
    /** 몸통 틀 (배우 발 기준 — 블록, 등에 붙이는 소품이 따라감) */
    private Matrix4f bodyFrame = new Matrix4f();
    /** 2027-01-02 몸 뿌리 (모델 공간) — 떠 있는 마법책의 곧은 각도 (HoverGrip) */
    private Matrix4f rootM;

    private RigActor(ServerLevel level, Vec3 at, float yaw, Look look, VanillaRig.Skin given, java.util.UUID only) {
        this.level = level;
        this.origin = at;
        this.pos = at;
        this.yaw = yaw;
        this.only = only;
        this.slim = given != null ? given.slim() : look.slim();
        for (int i = 0; i < VanillaRig.BONES; i++) bones[i] = element(ItemDisplayContext.NONE, look.glow());
        main = element(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, look.glow());
        off = element(ItemDisplayContext.THIRD_PERSON_LEFT_HAND, look.glow());
        hat = element(ItemDisplayContext.HEAD, look.glow());
        VanillaRig.Skin skin = given != null ? given : look.flat() != null ? glow(look.skin(), look.slim(), look.flat()) : skin(look.skin(), look.slim());
        VanillaRig.BoneDef[] defs = VanillaRig.bonesOf(slim ? "slim" : "wide");
        if (defs != null && skin != null) for (int i = 0; i < VanillaRig.BONES; i++) bones[i].setItem(VanillaRig.boneItem(defs[i], i, skin, slim ? "slim" : "wide"));
        if (look.main() != null) main.setItem(item(look.main()));
        if (look.off() != null) off.setItem(item(look.off()));
        if (look.head() != null) hat.setItem(item(look.head()));
        backProps = look.props() == null ? List.of() : look.props();
        for (GodNpcs.Prop p : backProps) {
            ItemDisplayElement e = element(ItemDisplayContext.NONE, true);
            e.setItem(item(p.model().toString()));
            back.add(e);
        }
        backPulse = new float[backProps.size()];
        pose();
    }

    /** 배우 하나를 세움 (at = 발 · yaw = 몸 방향 도). 치울 때 {@link #remove} */
    public static RigActor spawn(ServerLevel level, Vec3 at, float yaw, Look look) {
        return spawnFor(level, at, yaw, look, null);
    }

    /** 2026-12-24 한 사람에게만 보이는 배우 (튜토리얼 연출 무대 — only = 보는 사람, null 이면 모두) */
    public static RigActor spawnFor(ServerLevel level, Vec3 at, float yaw, Look look, java.util.UUID only) {
        return attach(new RigActor(level, at, yaw, look, null, only), level, at);
    }

    /**
     * 2026-12-24 그 사람의 스킨을 입은 배우 (튜토리얼 연출 무대의 "나" — 받는 중이면 기본 스킨) · main = 주 손 아이템 모델 (없으면 null) · only = 보는 사람
     */
    public static RigActor spawnAs(ServerLevel level, Vec3 at, float yaw, net.minecraft.server.level.ServerPlayer who, String main, java.util.UUID only) {
        VanillaRig.Skin skin = VanillaRig.skinOf(who);
        return attach(new RigActor(level, at, yaw, new Look(null, skin.slim(), null, main, null), skin, only), level, at);
    }

    private static RigActor attach(RigActor a, ServerLevel level, Vec3 at) {
        ChunkAttachment.ofTicking(a, level, at);
        ALL.add(a);
        made++;
        return a;
    }

    @Override
    public boolean startWatching(net.minecraft.server.network.ServerGamePacketListenerImpl c) {
        if (only != null && !only.equals(c.getPlayer().getUUID())) return false;
        return super.startWatching(c);
    }

    /** 남은 배우 모두 치움 (서버가 멈출 때 · 시험) */
    public static void clear() {
        for (RigActor a : new ArrayList<>(ALL)) a.remove();
    }

    /** 지금 서 있는 배우 수 (시험) */
    public static int active() {
        return ALL.size();
    }

    private ItemDisplayElement element(ItemDisplayContext ctx, boolean glow) {
        ItemDisplayElement e = new ItemDisplayElement(ItemStack.EMPTY);
        e.setItemDisplayContext(ctx);
        e.setInterpolationDuration(1);
        e.setTeleportDuration(2);
        // 크기 0 = 가려짐 판정 없음 (판정 상자가 발에서 위로만 — 큰 형상 · 누운 자세에서 사라지지 않게)
        e.setDisplaySize(0F, 0F);
        e.setViewRange(2F);
        if (glow) e.setBrightness(Brightness.FULL_BRIGHT);
        addElement(e);
        return e;
    }

    private static ItemStack item(String model) {
        Identifier id = Identifier.tryParse(model);
        if (id == null) return ItemStack.EMPTY;
        ItemStack s = new ItemStack(Items.PAPER);
        s.set(DataComponents.ITEM_MODEL, id);
        return s;
    }

    /** 자원의 스킨 그림 (한 번 읽어 둠) */
    private static VanillaRig.Skin skin(String path, boolean slim) {
        return SKINS.computeIfAbsent(path + (slim ? "|slim" : "|wide"), k -> {
            try (InputStream in = RigActor.class.getResourceAsStream(path)) {
                if (in == null) {
                    Mmorpg.LOG.warn("[actor] skin missing {}", path);
                    return VanillaRig.ours();
                }
                return VanillaRig.decode(in.readAllBytes(), slim);
            } catch (IOException | RuntimeException e) {
                Mmorpg.LOG.warn("[actor] skin {}: {}", path, e.toString());
                return VanillaRig.ours();
            }
        });
    }

    /**
     * 빛의 형상 스킨 (2026-12-19 CI 50424725022 영상 — 한 색 덩어리는 판지처럼 보여): 스킨의 무늬 (얼굴 · 옷 · 머리칼) 는 남기고 빛 색 rgb 쪽으로 GLOW 만큼 섞어
     * 밝힘 (늘 밝게와 함께 — 금빛으로 빛나는 같은 사람)
     */
    private static VanillaRig.Skin glow(String path, boolean slim, int rgb) {
        String key = path + (slim ? "|slim" : "|wide") + "|glow" + Integer.toHexString(rgb);
        VanillaRig.Skin hit = SKINS.get(key);
        if (hit != null) return hit;
        // 바탕 스킨을 먼저 (같은 표의 computeIfAbsent 안에서 표를 다시 바꾸지 않게)
        VanillaRig.Skin base = skin(path, slim);
        {
            int[] px = base.argb().clone();
            float lr = (rgb >> 16 & 255) / 255F;
            float lg = (rgb >> 8 & 255) / 255F;
            float lb = (rgb & 255) / 255F;
            for (int i = 0; i < px.length; i++) {
                int a = px[i] >>> 24;
                if (a == 0) continue;
                float r = (px[i] >> 16 & 255) / 255F;
                float g = (px[i] >> 8 & 255) / 255F;
                float b = (px[i] & 255) / 255F;
                // 밝기는 그대로 살리고 (무늬) 색은 빛 쪽으로
                float lum = 0.3F * r + 0.59F * g + 0.11F * b;
                float t = 0.55F + 0.45F * lum;
                r = Mth.clamp(lerp(r, lr * t, GLOW) * 1.15F, 0F, 1F);
                g = Mth.clamp(lerp(g, lg * t, GLOW) * 1.15F, 0F, 1F);
                b = Mth.clamp(lerp(b, lb * t, GLOW) * 1.15F, 0F, 1F);
                px[i] = a << 24 | Math.round(r * 255) << 16 | Math.round(g * 255) << 8 | Math.round(b * 255);
            }
            VanillaRig.Skin out = new VanillaRig.Skin(px, slim, null);
            SKINS.put(key, out);
            return out;
        }
    }

    /** 빛의 형상: 빛 색 쪽으로 섞는 정도 */
    private static final float GLOW = 0.72F;

    // ------------------------------------------------------------ 바깥에서

    public Vec3 position() {
        return pos;
    }

    public float yaw() {
        return yaw;
    }

    public boolean alive() {
        return !ended;
    }

    /** 자리 (발) · 몸 방향 (도) 을 옮김 — 걸은 만큼 다리를 저음 */
    public void moveTo(Vec3 at, float yawDeg) {
        pos = at;
        yaw = yawDeg;
    }

    /** 고개 (몸에서 좌우 · 위아래 도) */
    public void look(float yawRel, float pitch) {
        headYaw = Mth.clamp(yawRel, -70F, 70F);
        headPitch = Mth.clamp(pitch, -60F, 60F);
    }

    /** 크기 (1 = 사람) — 다음 틱부터 그 크기 (표시 변환의 보간만큼 부드럽게) */
    public void scaleTo(float k) {
        scale = Math.max(0.01F, k);
    }

    /** 플레이어 동작을 함 (MotionPoses 의 이름 — 없으면 false). speed = 빠르기 (1 = 제 길이) */
    public boolean play(String name, float speed) {
        MotionPoses.Motion mo = MotionPoses.get(name);
        if (mo == null) return false;
        motion = name;
        m = mo;
        start = Tasks.now() + 1;
        ticks = Math.max(2, mmorpg.core.Motions.playTicks(mo.ticks, speed));
        return true;
    }

    /** 지금 하는 동작 (없으면 null) */
    public String motion() {
        return motion;
    }

    /** 동작의 길이 (틱 — 없는 동작이면 0) */
    public static int ticksOf(String name, float speed) {
        MotionPoses.Motion mo = MotionPoses.get(name);
        return mo == null ? 0 : Math.max(2, mmorpg.core.Motions.playTicks(mo.ticks, speed));
    }

    /** 등 소품 i 가 잠깐 커짐 (북이 울림 — power 0 ~ 1, 몇 틱에 걸쳐 돌아옴) */
    public void pulse(int i, float power) {
        if (i >= 0 && i < backPulse.length) backPulse[i] = Math.max(backPulse[i], Mth.clamp(power, 0F, 1F));
    }

    /** 등 소품 수 */
    public int props() {
        return back.size();
    }

    /** 등 소품 i 의 세계 자리 (가운데 — 없으면 몸 자리) */
    public Vec3 propAt(int i) {
        if (i < 0 || i >= backProps.size()) return pos;
        Matrix4f m = propMatrix(i);
        Vector3f c = m.transformPosition(new Vector3f(0, 0, 0));
        return pos.add(c.x, c.y, c.z);
    }

    /** 2026-12-19 6장 「맹세」 오른손에 든 것을 바꿈 (검은 껍질이 갈라진 칼 → 얼음빛 칼날 · 시그리드가 받아 듦 — 아이템 모델 id, null 이면 빈손) */
    public void holdMain(String model) {
        main.setItem(model == null ? ItemStack.EMPTY : item(model));
    }

    /** 손에 든 것을 보이거나 숨김 (던진 창 · 내려놓은 방패) */
    public void hands(boolean mainOn, boolean offOn) {
        mainShown = mainOn;
        offShown = offOn;
    }

    /** 몸통 틀 (발 기준 블록 좌표 — 등에 붙이는 소품용: 세계 자리 = position() + 이 틀의 점) */
    public Matrix4f bodyFrame() {
        return new Matrix4f(bodyFrame);
    }

    /**
     * 2026-12-19 몸 둘레 테두리 빛 (발광 외곽선 — 큰 기억의 빛 사람 꼴: 사용자 "회색 마네킹처럼 보임" → 몸이 빛 덩어리로 · 둘레가 빛남). 뼈마다 같은 색이라 한 몸의
     * 외곽선으로 보임
     */
    public RigActor outline(int rgb) {
        for (ItemDisplayElement e : bones) {
            e.setGlowColorOverride(rgb);
            e.setGlowing(true);
        }
        return this;
    }

    public void remove() {
        if (ended) return;
        ended = true;
        ALL.remove(this);
        destroy();
    }

    @Override
    protected void onTick() {
        if (ended) return;
        age++;
        pose();
    }

    // ------------------------------------------------------------ 자세 → 표시 변환 (VanillaRig.Rig.pose 와 같은 셈)

    private static final class Part {
        float x, y, z, xRot, yRot, zRot;

        void set(float px, float py, float pz) {
            x = px;
            y = py;
            z = pz;
            xRot = yRot = zRot = 0;
        }

        Matrix4f matrix(Matrix4f root, float dx) {
            Matrix4f mm = new Matrix4f(root).translate((x + dx) / 16F, y / 16F, z / 16F);
            if (xRot != 0 || yRot != 0 || zRot != 0) mm.rotate(new Quaternionf().rotationZYX(zRot, yRot, xRot));
            return mm;
        }
    }

    private final Part head = new Part();
    private final Part body = new Part();
    private final Part rarm = new Part();
    private final Part larm = new Part();
    private final Part rleg = new Part();
    private final Part lleg = new Part();

    private void pose() {
        double now = Tasks.now();
        Pose p = null;
        if (motion != null) {
            double t = (now - start) / ticks;
            if (t >= 1) {
                motion = null;
                m = null;
            } else {
                p = MotionPoses.evaluate(m, (float) Math.max(0, t), false, pose);
                if (p.w <= 0) p = null;
            }
        }
        // 걸음 (움직인 만큼)
        double dx = Double.isNaN(lastX) ? 0 : pos.x - lastX;
        double dz = Double.isNaN(lastX) ? 0 : pos.z - lastZ;
        lastX = pos.x;
        lastZ = pos.z;
        float moved = (float) Math.sqrt(dx * dx + dz * dz) / Math.max(0.2F, scale);
        walkSpeed += (Math.min(1F, moved * 4F) - walkSpeed) * 0.4F;
        walkPos += walkSpeed;
        // 바닐라 HumanoidModel.setupAnim (걸음 · 고개 · 든 팔 · 숨)
        head.set(0, 0, 0);
        head.xRot = headPitch * Mth.DEG_TO_RAD;
        head.yRot = headYaw * Mth.DEG_TO_RAD;
        body.set(0, 0, 0);
        rarm.set(-5, slim ? 2.5F : 2, 0);
        larm.set(5, slim ? 2.5F : 2, 0);
        rleg.set(-1.9F, 12, 0);
        lleg.set(1.9F, 12, 0);
        rarm.xRot = Mth.cos(walkPos * 0.6662F + PI) * 2F * walkSpeed * 0.5F;
        larm.xRot = Mth.cos(walkPos * 0.6662F) * 2F * walkSpeed * 0.5F;
        rleg.xRot = Mth.cos(walkPos * 0.6662F) * 1.4F * walkSpeed;
        lleg.xRot = Mth.cos(walkPos * 0.6662F + PI) * 1.4F * walkSpeed;
        boolean heldMain = mainShown && !main.getItem().isEmpty();
        boolean heldOff = offShown && !off.getItem().isEmpty();
        if (heldMain) rarm.xRot = rarm.xRot * 0.5F - PI / 10F;
        if (heldOff) larm.xRot = larm.xRot * 0.5F - PI / 10F;
        rarm.zRot += Mth.cos(age * 0.09F) * 0.05F + 0.05F;
        larm.zRot -= Mth.cos(age * 0.09F) * 0.05F + 0.05F;
        rarm.xRot += Mth.sin(age * 0.067F) * 0.05F;
        larm.xRot -= Mth.sin(age * 0.067F) * 0.05F;
        // 동작 (모드 MotionRender.applyModel)
        float raBend = 0, laBend = 0, rk = 0, lk = 0;
        if (p != null) {
            float w = p.w;
            if (p.has(Pose.BODY)) {
                float lean = lerp(body.xRot, p.lean, w);
                float twist = lerp(body.yRot, p.twist, w);
                float side = lerp(body.zRot, p.side, w);
                Matrix3f rb = new Matrix3f().rotationZYX(side, twist, lean);
                Vector3f neck = new Vector3f(0, 0, 0).sub(HIP).mul(rb).add(HIP);
                body.xRot = lean;
                body.yRot = twist;
                body.zRot = side;
                body.x = neck.x;
                body.y = neck.y;
                body.z = neck.z;
                head.x = neck.x;
                head.y = neck.y;
                head.z = neck.z;
                Vector3f rs = new Vector3f(-5, 2, 0).sub(HIP).mul(rb).add(HIP);
                Vector3f ls = new Vector3f(5, 2, 0).sub(HIP).mul(rb).add(HIP);
                rarm.x = lerp(rarm.x, rs.x, w);
                rarm.y = lerp(rarm.y, rs.y, w);
                rarm.z = lerp(rarm.z, rs.z, w);
                larm.x = lerp(larm.x, ls.x, w);
                larm.y = lerp(larm.y, ls.y, w);
                larm.z = lerp(larm.z, ls.z, w);
            }
            if (p.has(Pose.HEAD)) {
                head.xRot += p.headX * w;
                head.yRot += p.headY * w;
            }
            if (p.has(Pose.RA)) {
                armTo(rarm, p.ra, w);
                raBend = p.raBend * w;
            }
            if (p.has(Pose.LA)) {
                armTo(larm, p.la, w);
                laBend = p.laBend * w;
            }
            float wl = w;
            if (p.softLegs) wl *= 1 - Math.min(1, walkSpeed * 2.5F);
            if (p.has(Pose.LEGS) && wl > 0) {
                rleg.xRot = lerp(rleg.xRot, p.rlX, wl);
                rleg.yRot = lerp(rleg.yRot, p.rlY, wl);
                rleg.zRot = lerp(rleg.zRot, p.rlZ, wl);
                lleg.xRot = lerp(lleg.xRot, p.llX, wl);
                lleg.yRot = lerp(lleg.yRot, p.llY, wl);
                lleg.zRot = lerp(lleg.zRot, p.llZ, wl);
                rk = p.rk * wl;
                lk = p.lk * wl;
            }
        }
        // 몸 (LivingEntityRenderer: Ry(180 − 몸) · 뿌리 · S(−1, −1, 1) · 0.9375 · T(0, −1.501, 0)) — 발이 표시 엔티티의 자리
        Matrix4f root = new Matrix4f().scale(scale).rotateY((180F - yaw) * Mth.DEG_TO_RAD);
        Matrix4f rootJ = new Matrix4f().scale(scale).rotateY((180F - yaw) * Mth.DEG_TO_RAD);
        if (p != null && p.has(Pose.ROOT)) {
            float w = p.w;
            float wu = p.softLegs && p.up < 0 ? w * (1 - Math.min(1, walkSpeed * 2.5F)) : w;
            if (p.up != 0 || p.fwd != 0) {
                root.translate(0, p.up * wu, -p.fwd * w);
                rootJ.translate(0, p.up * wu, -p.fwd * w);
            }
            if (p.spin != 0) {
                root.rotateY(p.spin);
                rootJ.rotateY(p.spin);
            }
            if (p.flip != 0) {
                root.translate(0, FLIP_PIVOT, 0).rotateX(-p.flip).translate(0, -FLIP_PIVOT, 0);
                rootJ.translate(0, FLIP_PIVOT, 0).rotateX(-p.flip).translate(0, -FLIP_PIVOT, 0);
            }
        }
        root.scale(-1F, -1F, 1F).scale(0.9375F).translate(0, -1.501F, 0);
        rootM = root;
        rootJ.scale(0.9375F).translate(0, 1.501F, 0);
        bodyFrame = new Matrix4f(rootJ).translate(-body.x / 16F, -body.y / 16F, body.z / 16F).rotateZ(body.zRot).rotateY(-body.yRot).rotateX(-body.xRot);
        Matrix4f mh = head.matrix(root, 0);
        Matrix4f mb = body.matrix(root, 0);
        Matrix4f mra = rarm.matrix(root, 0);
        Matrix4f mla = larm.matrix(root, 0);
        Matrix4f mrl = rleg.matrix(root, 0);
        Matrix4f mll = lleg.matrix(root, 0);
        float rjx = slim ? -0.5F : -1F;
        float ljx = slim ? 0.5F : 1F;
        Vec3 offset = pos.subtract(origin);
        set(VanillaRig.HEAD, mh, offset);
        set(VanillaRig.BODY, mb, offset);
        set(VanillaRig.RA_U, mra, offset);
        set(VanillaRig.RA_L, bend(mra, rjx, 4, 0, raBend), offset);
        set(VanillaRig.LA_U, mla, offset);
        set(VanillaRig.LA_L, bend(mla, ljx, 4, 0, laBend), offset);
        set(VanillaRig.RL_U, mrl, offset);
        set(VanillaRig.RL_L, bend(mrl, 0, 6, 0, rk), offset);
        set(VanillaRig.LL_U, mll, offset);
        set(VanillaRig.LL_L, bend(mll, 0, 6, 0, lk), offset);
        // 머리 장식 (CustomHeadLayer: 머리 · T(0, −0.25, 0) · S(0.625, −0.625, −0.625))
        hat.setOffset(offset);
        if (!hat.getItem().isEmpty()) {
            hat.setTransformation(new Matrix4f(mh).translate(0, -0.25F, 0).scale(0.625F, -0.625F, -0.625F));
            hat.startInterpolationIfDirty();
        }
        // 든 것 (ItemInHandLayer — 가는 팔은 손이 바깥으로 0.5 픽셀)
        hand(main, true, slim ? rarm.matrix(root, 0.5F) : mra, raBend, rjx, p, mainShown, offset);
        hand(off, false, slim ? larm.matrix(root, -0.5F) : mla, laBend, ljx, p, offShown, offset);
        // 등 소품 (신 NPC 의 고리 · 북 — 몸통 틀을 따라감, 울린 북은 잠깐 커짐)
        for (int i = 0; i < back.size(); i++) {
            ItemDisplayElement e = back.get(i);
            e.setOffset(offset);
            e.setTransformation(propMatrix(i));
            e.startInterpolationIfDirty();
            backPulse[i] = Math.max(0F, backPulse[i] - 0.25F);
        }
    }

    /**
     * 등 소품 i 의 변환 (발 기준 블록 — 표시 엔티티 변환): 몸통 틀 · 목 → 발 (24 픽셀) · 픽셀 크기 · GodNpcs ops (gods.json) · 아이템 크기 ·
     * 아이템 표시의 Y 180° 되돌림 (GodNpcs.GodHolder.pose 와 같은 셈 — 마네킹 대신 몸통 틀)
     */
    private Matrix4f propMatrix(int i) {
        GodNpcs.Prop p = backProps.get(i);
        Matrix4f m = new Matrix4f(bodyFrame).translate(0, -1.501F, 0).scale(1 / 16F);
        GodNpcs.ops(m, p.ops(), age);
        float k = 16F * p.k() * (1 + 0.45F * backPulse[i]);
        return m.scale(k).rotateY(PI);
    }

    private static float lerp(float a, float b, float u) {
        return a + (b - a) * u;
    }

    private static void armTo(Part arm, Quaternionf target, float w) {
        Quaternionf vanilla = new Quaternionf().rotationZYX(arm.zRot, arm.yRot, arm.xRot);
        Quaternionf q = vanilla.slerp(target, w, new Quaternionf());
        Vector3f e = new Matrix3f().set(q).getEulerAnglesZYX(new Vector3f());
        arm.xRot = e.x;
        arm.yRot = e.y;
        arm.zRot = e.z;
    }

    /** 팔꿈치 · 무릎 아래 (관절 j — 픽셀, x 축으로 a 라디안) */
    private static Matrix4f bend(Matrix4f mm, float jx, float jy, float jz, float a) {
        if (a == 0) return mm;
        return new Matrix4f(mm).translate(jx / 16F, jy / 16F, jz / 16F).rotateX(a).translate(-jx / 16F, -jy / 16F, -jz / 16F);
    }

    private void set(int i, Matrix4f part, Vec3 offset) {
        bones[i].setOffset(offset);
        bones[i].setTransformation(new Matrix4f(part).rotateX(PI));
        bones[i].startInterpolationIfDirty();
    }

    /** 손에 든 것 (VanillaRig.Rig.hand 와 같은 변환 — 굽힘 · 비틀기 · 손목 · Rx(−90°) · Ry(180°) · T(±1/16, 0.125, −0.625) · 아이템 표시의 Y 180° 되돌림) */
    private void hand(ItemDisplayElement e, boolean right, Matrix4f arm, float bendA, float jx, Pose p, boolean shown, Vec3 offset) {
        e.setOffset(offset);
        if (e.getItem().isEmpty()) return;
        Matrix4f mm = new Matrix4f(arm);
        if (!shown) {
            // 숨김: 크기 0 (아이템을 바꾸지 않고 — 다시 보일 때 깜박이지 않게)
            e.setTransformation(mm.scale(0F));
            e.startInterpolationIfDirty();
            return;
        }
        if (bendA != 0) mm.translate(jx / 16F, 4 / 16F, 0).rotateX(bendA).translate(-jx / 16F, -4 / 16F, 0);
        if (p != null && p.has(right ? Pose.RA : Pose.LA)) {
            float tw = (right ? p.raTwist : p.laTwist) * p.w;
            float wr = (right ? p.raWrist : p.laWrist) * p.w;
            float dv = (right ? p.raDev : p.laDev) * p.w;
            float cx = jx / 16F;
            if (tw != 0) mm.translate(cx, 0, 0).rotateY(tw).translate(-cx, 0, 0);
            if (wr != 0 || dv != 0) {
                float wy = 9.5F / 16F;
                mm.translate(cx, wy, 0);
                if (wr != 0) mm.rotateX(wr);
                if (dv != 0) mm.rotateZ(dv);
                mm.translate(-cx, -wy, 0);
            }
        }
        // 2026-12-24 3인칭 쉬는 자세 = 바닐라 (무기 모델 display): 동작 중에는 무게만큼 예전 자세로 (VanillaRig.Rig.hand 와 같음 — HoldTilt)
        if (p != null && p.w > 0 && p.has(right ? Pose.RA : Pose.LA) && e.getItem().getItem() instanceof mmorpg.fabric.RpgWeaponItem wi && wi.weapon() != null) {
            mmorpg.fabric.motion.HoldTilt.apply(mm, right, wi.weapon().type(), p.w);
            if (mmorpg.fabric.motion.HoverGrip.is(wi.weapon().type())) mmorpg.fabric.motion.HoverGrip.apply(mm, rootM, right, p.w); // 2027-01-02 마법책
        }
        mm.rotateX(-PI / 2F).rotateY(PI).translate((right ? 1 : -1) / 16F, 0.125F, -0.625F).rotateY(PI);
        e.setTransformation(mm);
        e.startInterpolationIfDirty();
    }
}
