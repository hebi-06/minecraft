package mmorpg.fabric.vanilla;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.motion.FpPose;
import mmorpg.fabric.motion.MotionPoses;
import mmorpg.fabric.motion.Pose;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundCooldownPacket;
import net.minecraft.network.protocol.game.ClientboundSetPlayerInventoryPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.UseCooldown;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 2026-12-18 모드 없는 클라이언트의 1인칭 맨팔 (사용자 카드 답 "왼팔 · 주먹 둘 다" — 모드 화면에 있던 왼손 맨팔 · 맨손 · 던지기 스킬의 주먹).
 *
 * <p>모드 클라이언트는 룬 · 직업 스킬 동작의 손 모습 (poses.json hands — 왼손 fist · 주 손 fist · thrown · prop) 에 따라 바닐라 1인칭 맨팔을
 * 동작의 열쇠 (fp · fpo) 대로 그린다 (MotionRender.firstPersonHands). 바닐라는 빈 왼손을 그리지 않고, 무기를 든 주 손의 팔도 그리지 않는다.
 *
 * <p>방식: 동작 동안 그 사람의 <b>왼손 칸</b> 에만 보이는 가짜 아이템 (팔 아이템) 을 보낸다 — 서버의 가방은 그대로 (왼손에 진짜 아이템이 있으면 동작 동안
 * 가려졌다가 돌아옴 — 모드 화면도 그 손의 아이템 대신 맨팔). 팔 아이템의 정의 (rpg:fparm/… — 1인칭 왼손 자리에서 쿨타임 → 프레임) 가 팔 모델을
 * transformation 으로 화면의 제자리에 그린다. 왼팔과 오른팔 (주 손이 맨손인 구간 — 무기 정의는 그 구간을 빈 그림으로) 을 한 아이템이 함께 그린다.
 * 프레임: 그려지는 차례가 왼손 아이템 자리 · C · L · x (C = −0.5 옮김, 팔 모델에는 display 가 없음) 라
 * L = C⁻¹ · (왼손 아이템 자리)⁻¹ · [동작 {@link FpPose#arm}] · [바닐라 맨팔 {@link FpPose#vanillaArm}] · F · C (F = diag(−1, −1, 1) — 뼈 모델의 좌표, tools/player_rig.py).
 * CI 50271196606: 이렇게 그린 오른팔이 바닐라가 그린 맨팔과 같은 자리 · 같은 색 (살색 픽셀 88,780개의 평균 차 0.06 / 255 — 기울기 0.1 라디안일 때).
 *
 * <p>팔 모델 = 뼈 몸 (VanillaRig) 의 위팔 + 아래팔 뼈 모델을 하나로 이은 것 (팩을 만들 때 — 프레임마다 잎 하나). 정의는 (형 · 동작) 마다: 스킨 그림을 읽은 사람 =
 * rpg:fparm/&lt;wide|slim&gt;/&lt;동작&gt; (픽셀마다 tint — custom_model_data 색: 오른팔 · 왼팔 차례, 소매는 몸 색에 덮어 한 겹), 바닐라 기본 스킨 =
 * rpg:fparm/def/&lt;형&gt;/&lt;동작&gt; (custom_model_data 글자 0번 = 스킨 이름 — 클라이언트의 그림을 쓰는 모델). 핫바 옆 왼손 칸 테두리는 투명 (VanillaPack) ·
 * 그 칸의 쿨타임 덮개도 숨김 (shaders/core/gui.vsh) — 스킬마다 깜박이지 않게. 오른손잡이만. 끄기: -Dmmorpg.fparm=false
 *
 * <p>2026-12-22 <b>단검을 쥔 오른팔</b> (사용자 "단검 1인칭 모션도 좀 제대로 쥐고 있다는 느낌이 들게"): 바닐라는 무기를 든 손의 팔을 그리지 않아 눈높이에 든 단검이
 * 허공에 떠 보였음. 단검을 든 동안은 늘 팔 아이템을 보냄 — 정의 rpg:fparm/&lt;형&gt;/dg/&lt;동작&gt; (쉬는 자세 dg/_rest): 오른팔의 손바닥이 그 프레임의 단검 손잡이 자리
 * ({@link FpPose#daggerGrip}) 에 오고 팔은 팔꿈치 쪽 ({@link #ANCHOR} — 화면 밖 오른쪽 아래) 으로 (굵기 {@link #HOLD_THICK} · 거기까지 닿게 늘임), 동작이 끝나면 쿨타임이 없어
 * 쉬는 자세 (fallback). 왼팔 · 맨손 구간은 위와 같음. 끄기: -Dmmorpg.fphold=false
 */
public final class FpArms {
    private FpArms() {}

    static volatile boolean enabled = !"false".equals(System.getProperty("mmorpg.fparm"));
    /** 2026-12-22 단검을 쥔 오른팔 */
    static volatile boolean holdEnabled = !"false".equals(System.getProperty("mmorpg.fphold"));
    static final String DIR = "fparm";
    /** 팔 아이템의 쿨타임 묶음 (무기와 따로 — 프레임 시계) */
    static final Identifier GROUP = Mmorpg.rpg("fp_arm");
    /** 인벤토리 메뉴 (창 0) 에서 왼손 칸의 번호 */
    private static final int MENU_OFFHAND = 45;
    private static final String EMPTY = "{\"type\":\"minecraft:empty\"}";
    private static final String[] VARIANTS = {"wide", "slim"};

    // ------------------------------------------------------------ 동작

    private static volatile Set<String> motions;

    /** 맨팔이 나오는 동작 (무기 종류 어느 것으로든 나올 수 있는 동작 가운데 왼손 또는 주 손이 맨손인 프레임이 있는 것) */
    static Set<String> motions() {
        Set<String> m = motions;
        if (m != null) return m;
        Set<String> out = new TreeSet<>();
        for (String type : new TreeSet<>(FpFrames.designs().values())) {
            for (String name : FpFrames.motionsFor(type)) {
                MotionPoses.Motion mo = MotionPoses.get(name);
                if (mo != null && mo.hands.any() && !out.contains(name) && any(name)) out.add(name);
            }
        }
        motions = Collections.unmodifiableSet(out);
        return motions;
    }

    /** 그 동작에 맨팔이 보이는 프레임이 하나라도 있는지 */
    private static boolean any(String motion) {
        for (Matrix4f[] f : frames(motion, false)) if (f[0] != null || f[1] != null) return true;
        return false;
    }

    /** 동작의 프레임마다 {왼팔, 오른팔} 의 transformation (모델 좌표 — null = 그 팔 없음). slim = 가는 팔 (축이 반 픽셀 아래) */
    private static List<Matrix4f[]> frames(String motion, boolean slim) {
        List<Matrix4f[]> out = new ArrayList<>();
        MotionPoses.Motion m = MotionPoses.get(motion);
        if (m == null) return out;
        int n = FpFrames.frameCount(motion);
        Pose p = new Pose();
        for (int k = 0; k < n; k++) {
            MotionPoses.evaluate(m, (k + 0.5F) / n, false, p);
            out.add(new Matrix4f[] {p.offBare() ? local(p, false, slim) : null, p.mainBare() ? local(p, true, slim) : null});
        }
        return out;
    }

    /** 팔 하나의 transformation: C⁻¹ · (왼손 아이템 자리 −0.56, −0.52, −0.72)⁻¹ · 동작 (p = null 이면 쉬는 자리) · 바닐라 맨팔 · F · C */
    static Matrix4f local(Pose p, boolean main, boolean slim) {
        Matrix4f m = new Matrix4f().translate(0.5F, 0.5F, 0.5F).translate(0.56F, 0.52F, 0.72F);
        if (p != null) m.mul(FpPose.arm(p, main, new Matrix4f()));
        return FpPose.vanillaArm(main, slim, m).scale(-1F, -1F, 1F).translate(-0.5F, -0.5F, -0.5F);
    }

    // ------------------------------------------------------------ 2026-12-22 단검을 쥔 오른팔

    /** 단검 정의의 이름 앞 (rpg:fparm/<형>/dg/<동작>) · 쉬는 자세만 있는 정의 */
    static final String DG = "dg/";
    static final String REST_NAME = "_rest";
    /**
     * 팔꿈치 쪽 끝 (카메라 공간 — 화면 오른쪽 아래 귀퉁이 밖, 깊이 0.9): 쥔 팔은 손바닥에서 이쪽으로 뻗음. 처음 (CI 50992096913) 은 바닐라 어깨
     * (0.49, −0.83, −0.53) 로 뻗어 팔이 눈앞을 지나 통나무처럼 크게 보였음 — 바닐라 맨팔처럼 아래에서 거의 곧게 올라오도록 더 멀고 오른쪽으로.
     * 2026-12-29 (0.95, −0.76, −0.90) → 더 오른쪽 (사용자 "저거 단검 너무 팔 뒷꿈치로 가있다"): 팔이 바로 아래에서 올라오면 아래로 내려온 날이 팔뚝에 겹쳐 손이 아니라
     * 팔꿈치 쪽에 달린 것처럼 보였음 → 오른쪽 아래에서 비스듬히 올라와 날과 거의 직각으로 쥠
     */
    static final Vector3f ANCHOR = new Vector3f(1.30F, -0.73F, -0.86F);
    /**
     * 팔꿈치 쪽 끝이 손을 따라가는 몫 (옆 · 앞뒤 — 높이는 그대로 두어 늘 화면 밖): 0 이면 베기 때 손이 왼쪽으로 가며 팔이 화면을 가로질러 길게 늘어났음
     * (CI 50997176887) — 팔 전체가 함께 휘둘러지게
     */
    static final float FOLLOW_X = 0.6F;
    static final float FOLLOW_Z = 0.5F;
    /** 팔 굵기 배율 (바닐라 팔 그대로) */
    static final float HOLD_THICK = 1.0F;
    /** 손바닥 (팔 부위 좌표 칸 — 팔 아래 끝 y 10px 에서 2px 위 · x 는 팔 가운데: 굵은 팔 −1px, 가는 팔 −0.5px) */
    static final float PALM_Y = 8F / 16F;
    /** 손바닥에서 팔 위 끝 (y −2px) 까지 */
    static final float PALM_TO_TOP = 10F / 16F;

    /** 단검으로 나올 수 있는 동작 (정의를 만든 것 — {@link #DAGGER_DEFS}) */
    static List<String> daggerMotions() {
        return FpFrames.motionsFor("dagger");
    }

    /**
     * 단검을 쥔 오른팔의 transformation 글자 (p = null 이면 쉬는 자세): 손바닥 = 그 프레임의 단검 손잡이 자리, 팔은 어깨 쪽 — 바닐라 맨팔의 비틀기에서 가장 적게 돌려
     * 맞춤 · 굵기 {@link #HOLD_THICK} · 길이는 팔꿈치 쪽 끝 ({@link #ANCHOR} — 손이 옮겨 간 만큼 옆 · 앞뒤로 따라감) 까지 닿게 (화면 안에 팔 끝이 보이지 않게). 꼴: 옮김 · 왼 회전 (팔 방향) · 크기 · 오른 회전 (F = z 둘레 180° — 뼈 모델 좌표)
     */
    static String hold(Pose p, boolean slim) {
        Vector3f grip = FpPose.daggerGrip(p, new Vector3f()).add(0.56F, -0.52F, -0.72F);
        Quaternionf qv = FpPose.vanillaArm(true, slim, new Matrix4f()).getNormalizedRotation(new Quaternionf());
        Vector3f axis = qv.transform(new Vector3f(0F, 1F, 0F));
        Vector3f rest = FpPose.daggerGrip(null, new Vector3f()).add(0.56F, -0.52F, -0.72F);
        Vector3f anchor = new Vector3f(ANCHOR).add((grip.x - rest.x) * FOLLOW_X, 0F, (grip.z - rest.z) * FOLLOW_Z);
        Vector3f d = new Vector3f(grip).sub(anchor);
        float len = d.length();
        d.div(len);
        // 2026-12-29 손이 앞으로 뻗는 동작 (찌르기 · 질주 · 던지기) 에서 팔꿈치 쪽 잘린 끝이 오른쪽 아래에 보이면 화면 밖까지 더 늘임
        for (int i = 0; i < 60 && endShown(grip, d, len); i++) len += 0.05F;
        Quaternionf r = new Quaternionf().rotationTo(axis, d).mul(qv);
        if (r.w < 0) r.set(-r.x, -r.y, -r.z, -r.w);
        float sy = Math.max(HOLD_THICK, len / PALM_TO_TOP * 1.04F);
        float palmX = (slim ? -0.5F : -1F) / 16F;
        Matrix4f m = new Matrix4f().translate(0.5F, 0.5F, 0.5F).translate(0.56F, 0.52F, 0.72F).translate(grip).rotate(r).scale(HOLD_THICK, sy, HOLD_THICK)
                .translate(-palmX, -PALM_Y, 0F).scale(-1F, -1F, 1F).translate(-0.5F, -0.5F, -0.5F);
        StringBuilder b = new StringBuilder(180);
        b.append("{\"translation\":[").append(f4(m.m30())).append(',').append(f4(m.m31())).append(',').append(f4(m.m32())).append("],\"left_rotation\":[")
                .append(f4(r.x)).append(',').append(f4(r.y)).append(',').append(f4(r.z)).append(',').append(f4(r.w)).append("],\"scale\":[").append(f4(HOLD_THICK)).append(',')
                .append(f4(sy)).append(',').append(f4(HOLD_THICK)).append("],\"right_rotation\":[0,0,1,0]}");
        return b.toString();
    }

    /** 1인칭 손 시야 (세로 70°) 의 위아래 반 · 옆 반 (21:9 화면까지) — 깊이 1 에서 */
    private static final float VIEW_Y = 0.7002F, VIEW_X = 1.634F;
    /** 팔 굵기의 반 (대각선 — 4 × 4 px) */
    private static final float HOLD_HALF = 0.177F;

    /** 손바닥에서 len 만큼 간 팔 끝 (팔꿈치 쪽) 이 화면 안에 걸리는지 */
    static boolean endShown(Vector3f grip, Vector3f d, float len) {
        float z = -(grip.z - d.z * len);
        if (z <= 0.05F) return false;
        return Math.abs(grip.x - d.x * len) - HOLD_HALF < z * VIEW_X && Math.abs(grip.y - d.y * len) - HOLD_HALF < z * VIEW_Y;
    }

    private static String f4(float v) {
        String t = String.format(java.util.Locale.ROOT, "%.4f", v);
        if (t.contains(".")) t = t.replaceAll("0+$", "").replaceAll("\\.$", "");
        return t.equals("-0") ? "0" : t;
    }

    /** 단검 동작의 프레임마다 잎 글자 (L 왼팔 · R 오른팔 — 맨손이면 맨팔, 단검이 보이면 쥔 팔, 둘 다 없으면 빈 그림) */
    private static List<String> daggerLeaves(String motion, boolean slim) {
        List<String> leaves = new ArrayList<>();
        MotionPoses.Motion m = MotionPoses.get(motion);
        if (m == null) return leaves;
        int n = FpFrames.frameCount(motion);
        Pose p = new Pose();
        for (int k = 0; k < n; k++) {
            MotionPoses.evaluate(m, (k + 0.5F) / n, false, p);
            StringBuilder one = new StringBuilder(220);
            if (p.offBare()) {
                one.append('L');
                FpFrames.trs(one, local(p, false, slim));
            }
            if (p.mainBare()) {
                one.append('R');
                FpFrames.trs(one, local(p, true, slim));
            } else if (FpPose.weaponShown(p)) {
                one.append('R').append(hold(p, slim));
            }
            leaves.add(one.length() == 0 ? EMPTY : one.toString());
        }
        return leaves;
    }

    /** 단검 정의를 만든 동작 (팩에 넣은 것) */
    static final Set<String> DAGGER_DEFS = ConcurrentHashMap.newKeySet();
    public static long builtHoldLeaves;

    // ------------------------------------------------------------ 정의 만들기 (VanillaPack)

    public static int builtDefinitions;
    public static long builtLeaves;
    public static long builtChars;

    private static JsonObject read(String path) throws IOException {
        Optional<Path> f = FabricLoader.getInstance().getModContainer(Mmorpg.MOD_ID).flatMap(mod -> mod.findPath(path));
        if (f.isEmpty()) throw new IOException("missing " + path);
        return JsonParser.parseString(Files.readString(f.get(), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    /**
     * 팔 모델 하나 = 위팔 + 아래팔 뼈 모델 (팔꿈치를 편 채 같은 좌표) 의 면을 이은 것. tinted = 색 입히는 모델 (아래팔의 tint 번호를 위팔 것 뒤로 민다).
     * @return tint 수 (색 입히는 모델 — 아니면 0)
     */
    private static int merge(eu.pb4.polymer.resourcepack.api.ResourcePackBuilder builder, String from, String to, String side, boolean tinted) throws IOException {
        JsonObject upper = read("assets/" + Mmorpg.NS + "/models/item/" + from + side + "_u.json");
        JsonObject lower = read("assets/" + Mmorpg.NS + "/models/item/" + from + side + "_l.json");
        int shift = 0;
        if (tinted) for (JsonElement e : upper.getAsJsonArray("elements")) shift = Math.max(shift, maxTint(e.getAsJsonObject()) + 1);
        int total = shift;
        JsonArray elements = upper.getAsJsonArray("elements").deepCopy();
        for (JsonElement e : lower.getAsJsonArray("elements")) {
            JsonObject el = e.getAsJsonObject().deepCopy();
            if (tinted) {
                for (Map.Entry<String, JsonElement> face : el.getAsJsonObject("faces").entrySet()) {
                    JsonObject f = face.getValue().getAsJsonObject();
                    if (!f.has("tintindex")) continue;
                    int t = f.get("tintindex").getAsInt() + shift;
                    f.addProperty("tintindex", t);
                    total = Math.max(total, t + 1);
                }
            }
            elements.add(el);
        }
        JsonObject out = upper.deepCopy();
        out.add("elements", elements);
        builder.addStringData("assets/" + Mmorpg.NS + "/models/item/" + to + side + ".json", out.toString());
        return total;
    }

    private static int maxTint(JsonObject element) {
        int max = -1;
        for (Map.Entry<String, JsonElement> face : element.getAsJsonObject("faces").entrySet()) {
            JsonObject f = face.getValue().getAsJsonObject();
            if (f.has("tintindex")) max = Math.max(max, f.get("tintindex").getAsInt());
        }
        return max;
    }

    /** 팔 하나의 잎 (색 입히는 모델 — tint 는 custom_model_data 색 offset 번부터 count 개, @T = 프레임의 transformation) */
    private static String tinted(String variant, String side, int offset, int count) {
        StringBuilder b = new StringBuilder(count * 64 + 128);
        b.append("{\"type\":\"minecraft:model\",\"model\":\"").append(Mmorpg.NS).append(":item/").append(DIR).append('/').append(variant).append('/').append(side)
                .append("\",\"transformation\":@T,\"tints\":[");
        for (int i = 0; i < count; i++) {
            if (i > 0) b.append(',');
            b.append("{\"type\":\"minecraft:custom_model_data\",\"index\":").append(offset + i).append(",\"default\":-1}");
        }
        return b.append("]}").toString();
    }

    private static String plain(String variant, String skin, String side) {
        return "{\"type\":\"minecraft:model\",\"model\":\"" + Mmorpg.NS + ":item/" + DIR + "/def/" + variant + "/" + skin + "/" + side + "\",\"transformation\":@T}";
    }

    /**
     * 형 하나의 프레임: 동작마다 {이름, 쿨타임 고르기} — 프레임 자리는 L{왼팔 transformation} · R{오른팔 transformation} (스킨마다 {@link #expand} 가 잎으로 바꿈).
     * count[0] = 팔이 보이는 프레임 수 (이어지는 같은 프레임은 하나)
     */
    private static List<String[]> tree(boolean slim, long[] count) {
        List<String[]> cases = new ArrayList<>();
        for (String motion : motions()) {
            List<String> leaves = new ArrayList<>();
            for (Matrix4f[] f : frames(motion, slim)) {
                if (f[0] == null && f[1] == null) {
                    leaves.add(EMPTY);
                    continue;
                }
                StringBuilder one = new StringBuilder(200);
                if (f[0] != null) {
                    one.append('L');
                    FpFrames.trs(one, f[0]);
                }
                if (f[1] != null) {
                    one.append('R');
                    FpFrames.trs(one, f[1]);
                }
                leaves.add(one.toString());
            }
            for (int k = 0; k < leaves.size(); k++) if (!leaves.get(k).equals(EMPTY) && (k == 0 || !leaves.get(k).equals(leaves.get(k - 1)))) count[0]++;
            StringBuilder r = new StringBuilder(leaves.size() * 200);
            FpFrames.range(r, leaves, EMPTY);
            cases.add(new String[] {motion, r.toString()});
        }
        return cases;
    }

    private static final String HEAD = "{\"hand_animation_on_swap\":false,\"model\":{\"type\":\"minecraft:select\",\"property\":\"minecraft:display_context\",\"cases\":["
            + "{\"when\":\"firstperson_lefthand\",\"model\":";
    private static final String TAIL = "}],\"fallback\":" + EMPTY + "}}";

    /** 색 입힌 팔 — 동작 하나의 정의 (1인칭 왼손 자리에서만 그림 — 가방 · 3인칭 · 땅에서는 빈 그림): 쿨타임 → 프레임 */
    private static String definition(String range, String left, String right) {
        StringBuilder b = new StringBuilder(range.length() * 60 + 512);
        b.append(HEAD);
        expand(b, range, left, right);
        return b.append(TAIL).toString();
    }

    /** 바닐라 기본 스킨 — 동작 하나의 정의: 스킨 이름 (custom_model_data 글자 0번) → 쿨타임 → 프레임 */
    private static String definition(String range, String variant, List<String> skins) {
        StringBuilder b = new StringBuilder(range.length() * 12 + 512);
        b.append(HEAD).append("{\"type\":\"minecraft:select\",\"property\":\"minecraft:custom_model_data\",\"index\":0,\"cases\":[");
        for (int i = 0; i < skins.size(); i++) {
            if (i > 0) b.append(',');
            b.append("{\"when\":\"").append(skins.get(i)).append("\",\"model\":");
            expand(b, range, plain(variant, skins.get(i), "larm"), plain(variant, skins.get(i), "rarm"));
            b.append('}');
        }
        return b.append("],\"fallback\":").append(EMPTY).append('}').append(TAIL).toString();
    }

    /** "model":L{t}R{t} (또는 "fallback":… — 단검 정의의 쉬는 자세) → 팔 잎 (둘이면 composite) */
    private static void expand(StringBuilder b, String range, String left, String right) {
        final String[] marks = {"\"model\":", "\"fallback\":"};
        int at = 0;
        while (true) {
            int next = -1;
            int markLen = 0;
            for (String mark : marks) {
                for (String c : new String[] {"L", "R"}) {
                    int j = range.indexOf(mark + c, at);
                    if (j >= 0 && (next < 0 || j < next)) {
                        next = j;
                        markLen = mark.length();
                    }
                }
            }
            if (next < 0) break;
            int i = next + markLen;
            b.append(range, at, i);
            String lt = null;
            String rt = null;
            if (range.charAt(i) == 'L') {
                int end = range.indexOf('}', i) + 1;
                lt = range.substring(i + 1, end);
                i = end;
            }
            if (i < range.length() && range.charAt(i) == 'R') {
                int end = range.indexOf('}', i) + 1;
                rt = range.substring(i + 1, end);
                i = end;
            }
            if (lt != null && rt != null) {
                b.append("{\"type\":\"minecraft:composite\",\"models\":[").append(left.replace("@T", lt)).append(',').append(right.replace("@T", rt)).append("]}");
            } else if (lt != null) {
                b.append(left.replace("@T", lt));
            } else {
                b.append(right.replace("@T", rt));
            }
            at = i;
        }
        b.append(range, at, range.length());
    }

    /**
     * 2026-12-22 단검 정의 (형 하나): 단검 동작마다 쿨타임 → 프레임 (쥔 팔 · 맨팔 · 왼팔), 쿨타임이 없으면 쉬는 자세의 쥔 팔 (fallback) + 쉬는 자세만 있는 dg/_rest.
     * def = 고르기 글자 (색 입힌 팔 · 기본 스킨) 를 감싸는 정의 만들기
     */
    private static void daggerDefs(eu.pb4.polymer.resourcepack.api.ResourcePackBuilder builder, String variant, java.util.function.BiFunction<String, String, String> def,
            String... prefix) {
        boolean slim = variant.equals("slim");
        String dir = "assets/" + Mmorpg.NS + "/items/" + DIR + "/" + (prefix.length > 0 ? prefix[0] : "") + variant + "/" + DG;
        String rest = "R" + hold(null, slim);
        long leaves = 0;
        for (String motion : daggerMotions()) {
            if (!motion.matches("[a-z0-9_]+")) continue;
            List<String> frames = daggerLeaves(motion, slim);
            if (frames.isEmpty()) continue;
            StringBuilder r = new StringBuilder(frames.size() * 240);
            FpFrames.range(r, frames, rest);
            String d = def.apply(r.toString(), variant);
            builder.addStringData(dir + motion + ".json", d);
            builtDefinitions++;
            builtChars += d.length();
            for (int k = 0; k < frames.size(); k++) if (!frames.get(k).equals(EMPTY) && (k == 0 || !frames.get(k).equals(frames.get(k - 1)))) leaves++;
            DAGGER_DEFS.add(motion);
        }
        StringBuilder only = new StringBuilder(600);
        FpFrames.range(only, List.of(rest), rest);
        String d = def.apply(only.toString(), variant);
        builder.addStringData(dir + REST_NAME + ".json", d);
        builtDefinitions++;
        builtChars += d.length();
        builtHoldLeaves += leaves;
    }

    /** 팩에 넣은 것: 색 입힌 팔이 있는 형 · 기본 스킨 ("slim/alex" …) */
    private static final Set<String> TINTED = ConcurrentHashMap.newKeySet();
    private static final Set<String> DEFAULTS = ConcurrentHashMap.newKeySet();

    /**
     * 팔 모델 · 팔 아이템 정의를 팩에 넣음. 정의는 (형 · 동작) 마다 하나 — rpg:fparm/&lt;형&gt;/&lt;동작&gt; (색 입힌 팔) · rpg:fparm/def/&lt;형&gt;/&lt;동작&gt; (바닐라 기본 스킨 —
     * 스킨 이름으로 고름). 한 파일에 다 넣으면 색 입힌 것이 40MB 를 넘음 (잎마다 tint 226개) — 클라이언트가 읽을 때 한꺼번에 드는 메모리를 작게
     */
    static void write(eu.pb4.polymer.resourcepack.api.ResourcePackBuilder builder) {
        long t0 = System.nanoTime();
        builtDefinitions = 0;
        builtLeaves = 0;
        builtChars = 0;
        builtHoldLeaves = 0;
        TINTED.clear();
        DEFAULTS.clear();
        DAGGER_DEFS.clear();
        if (!enabled) return;
        for (String motion : motions()) {
            if (!motion.matches("[a-z0-9_]+")) Mmorpg.LOG.warn("[vanilla] fp arms: motion name {} cannot be a file name", motion);
        }
        List<String> defaults = VanillaRig.defaultSkins();
        for (String variant : VARIANTS) {
            try {
                // 색 입히는 팔 모델 (오른팔 · 왼팔) — tint 수는 뼈 정의 (VanillaRig) 의 몸 층 수와 같아야 함 (색 차례가 같게)
                int nr = merge(builder, "vrig/" + variant + "/", DIR + "/" + variant + "/", "rarm", true);
                int nl = merge(builder, "vrig/" + variant + "/", DIR + "/" + variant + "/", "larm", true);
                VanillaRig.BoneDef[] bones = VanillaRig.bonesOf(variant);
                long[] count = new long[1];
                List<String[]> cases = tree(variant.equals("slim"), count);
                if (bones != null && nr == VanillaRig.baseTints(bones[VanillaRig.RA_U]) + VanillaRig.baseTints(bones[VanillaRig.RA_L])
                        && nl == VanillaRig.baseTints(bones[VanillaRig.LA_U]) + VanillaRig.baseTints(bones[VanillaRig.LA_L])) {
                    String left = tinted(variant, "larm", nr, nl);
                    String right = tinted(variant, "rarm", 0, nr);
                    for (String[] c : cases) {
                        String def = definition(c[1], left, right);
                        builder.addStringData("assets/" + Mmorpg.NS + "/items/" + DIR + "/" + variant + "/" + c[0] + ".json", def);
                        builtDefinitions++;
                        builtChars += def.length();
                    }
                    builtLeaves += count[0];
                    TINTED.add(variant);
                    if (holdEnabled) daggerDefs(builder, variant, (range, sk) -> definition(range, left, right));
                } else {
                    Mmorpg.LOG.warn("[vanilla] fp arms {}: tints {} · {} do not match the rig — no tinted arms", variant, nr, nl);
                }
                // 바닐라 기본 스킨: 클라이언트의 스킨 그림을 쓰는 팔 모델 (부모 = 이은 모델, 스킨마다 그림만)
                merge(builder, "vrig/def/" + variant + "/", DIR + "/def/" + variant + "/", "rarm", false);
                merge(builder, "vrig/def/" + variant + "/", DIR + "/def/" + variant + "/", "larm", false);
                List<String> skins = new ArrayList<>();
                for (String d : defaults) {
                    int cut = d.indexOf('/');
                    if (cut > 0 && d.substring(0, cut).equals(variant)) skins.add(d.substring(cut + 1));
                }
                for (String skin : skins) {
                    for (String side : new String[] {"rarm", "larm"}) {
                        builder.addStringData("assets/" + Mmorpg.NS + "/models/item/" + DIR + "/def/" + variant + "/" + skin + "/" + side + ".json",
                                "{\"parent\":\"" + Mmorpg.NS + ":item/" + DIR + "/def/" + variant + "/" + side + "\",\"textures\":{\"skin\":\"minecraft:entity/player/" + variant + "/"
                                        + skin + "\"}}");
                    }
                }
                if (!skins.isEmpty()) {
                    for (String[] c : cases) {
                        String def = definition(c[1], variant, skins);
                        builder.addStringData("assets/" + Mmorpg.NS + "/items/" + DIR + "/def/" + variant + "/" + c[0] + ".json", def);
                        builtDefinitions++;
                        builtChars += def.length();
                    }
                    builtLeaves += count[0] * skins.size();
                    for (String skin : skins) DEFAULTS.add(variant + "/" + skin);
                    if (holdEnabled) daggerDefs(builder, variant, (range, sk) -> definition(range, variant, skins), "def/");
                }
            } catch (IOException | RuntimeException e) {
                Mmorpg.LOG.warn("[vanilla] fp arms {}: {}", variant, e.toString());
            }
        }
        // 확인용 기록 (CI): 쉬는 자리의 오른팔 (동작 없음 — 2026-12-18 시험 아이템 fpa_t 의 행렬과 같은 자리)
        StringBuilder rest = new StringBuilder();
        FpFrames.trs(rest, local(null, true, false));
        Mmorpg.LOG.info("[vanilla] fp arms: definitions {} · arm frames {} · {} MB of JSON · motions {} · {} ms · rest right arm {} · dagger hold motions {} frames {} rest {}",
                builtDefinitions, builtLeaves, builtChars / 1_000_000, motions().size(), (System.nanoTime() - t0) / 1_000_000, rest, DAGGER_DEFS.size(), builtHoldLeaves,
                hold(null, false));
    }

    // ------------------------------------------------------------ 재생

    private static final Map<UUID, Integer> SEQ = new ConcurrentHashMap<>();
    /** 지금 왼손 칸에 보이는 팔 아이템 (없으면 진짜 아이템 그대로) */
    private static final Map<UUID, ItemStack> SHOWN = new ConcurrentHashMap<>();
    /** 스킨 → 팔 색 (오른팔 · 왼팔 차례) */
    private static final Map<VanillaRig.Skin, List<Integer>> COLORS = Collections.synchronizedMap(new WeakHashMap<>());
    /** 시험 (사진기): 이 스킨으로 그림 (색 입힌 팔 — 스킨 그림을 읽은 사람의 길) */
    static volatile VanillaRig.Skin testSkin;
    /** 시험 · 영상 기록 */
    public static int played;
    public static int restored;
    public static String lastMotion = "";
    public static String lastModel = "";

    private static List<Integer> colors(VanillaRig.Skin skin, VanillaRig.BoneDef[] bones) {
        return COLORS.computeIfAbsent(skin, s -> {
            List<Integer> c = new ArrayList<>(512);
            for (int bone : new int[] {VanillaRig.RA_U, VanillaRig.RA_L, VanillaRig.LA_U, VanillaRig.LA_L}) for (int v : VanillaRig.flatColors(bones[bone], s)) c.add(v);
            return List.copyOf(c);
        });
    }

    /** 그 스킨 · 동작의 팔 아이템 (왼손 칸에 보낼 가짜 — 종이 + 그 동작의 정의 + 색 · 스킨 이름 + 쿨타임 묶음), 그릴 수 없으면 빈 스택 */
    static ItemStack stack(VanillaRig.Skin skin, String motion) {
        if (skin == null) return ItemStack.EMPTY;
        String variant = skin.slim() ? "slim" : "wide";
        ItemStack st = new ItemStack(Items.PAPER);
        if (skin.vanilla() != null) {
            if (!DEFAULTS.contains(variant + "/" + skin.vanilla())) return ItemStack.EMPTY;
            st.set(DataComponents.ITEM_MODEL, Mmorpg.rpg(DIR + "/def/" + variant + "/" + motion));
            st.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(skin.vanilla()), List.of()));
        } else {
            VanillaRig.BoneDef[] bones = VanillaRig.bonesOf(variant);
            if (bones == null || skin.argb() == null || !TINTED.contains(variant)) return ItemStack.EMPTY;
            st.set(DataComponents.ITEM_MODEL, Mmorpg.rpg(DIR + "/" + variant + "/" + motion));
            st.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(), colors(skin, bones)));
        }
        st.set(DataComponents.USE_COOLDOWN, new UseCooldown(0.01F, Optional.of(GROUP)));
        st.set(DataComponents.TOOLTIP_DISPLAY, new TooltipDisplay(true, it.unimi.dsi.fastutil.objects.ReferenceSortedSets.emptySet()));
        return st;
    }

    // ------------------------------------------------------------ 2026-12-22 단검을 쥔 팔 (재생)

    /** 단검 팔 (dg/…) 이 보이는 사람 */
    private static final Set<UUID> DAGGER = ConcurrentHashMap.newKeySet();
    /** 시험: 단검 팔을 보낸 수 (쉬는 자세 · 동작) */
    public static int holdShown;
    public static int holdPlayed;

    /** 지금 단검 팔을 보여 줄 사람인지: 켬 · 오른손잡이 · 모드 없는 클라이언트 · 프레임이 있는 단검을 듦 · 단검 정의가 있음 */
    static boolean holdsDagger(ServerPlayer sp) {
        if (!enabled || !holdEnabled || DAGGER_DEFS.isEmpty() || sp == null || sp.isRemoved() || sp.getMainArm() != HumanoidArm.RIGHT || !VanillaClients.isVanilla(sp)) return false;
        ItemStack st = sp.getMainHandItem();
        return VanillaFirstPerson.hasFrames(st.getItem()) && "dagger".equals(VanillaCosmetics.weaponType(st.getItem()));
    }

    /**
     * 동작이 나감 (VanillaFirstPerson.play): 단검을 들었으면 보여 주는 동작 (shown — 무기 프레임과 같은 것) 의 단검 정의로 왼손 칸 팔 아이템 · 팔 쿨타임 (끝나도 치우지 않음 —
     * 쿨타임이 없으면 쉬는 자세의 쥔 팔). 아니면 맨팔 (motion = 제 프레임을 보여 주는 동작, 아니면 null)
     */
    static void play(ServerPlayer sp, String motion, String shown, int ticks) {
        if (SPIRIT.contains(sp.getUUID())) return; // 정령으로 변한 동안은 정령의 주먹 그대로
        if (shown != null && holdsDagger(sp) && DAGGER_DEFS.contains(shown)) {
            UUID id = sp.getUUID();
            SEQ.merge(id, 1, Integer::sum); // 앞서 맨팔 동작이 걸어 둔 되돌리기를 무름
            ItemStack arm = stack(testSkin != null ? testSkin : VanillaRig.skinOf(sp), DG + shown);
            if (!arm.isEmpty()) {
                SHOWN.put(id, arm);
                DAGGER.add(id);
                sp.connection.send(new ClientboundSetPlayerInventoryPacket(Inventory.SLOT_OFFHAND, arm));
                sp.connection.send(new ClientboundCooldownPacket(GROUP, ticks));
                holdPlayed++;
                lastMotion = shown;
                lastModel = String.valueOf(arm.get(DataComponents.ITEM_MODEL));
                return;
            }
        }
        play(sp, motion, ticks);
    }

    /** 늘 (VanillaFirstPerson — 4틱마다 · 손 칸을 바꿀 때): 단검을 들었는데 단검 팔이 없으면 쉬는 자세의 쥔 팔을, 단검을 내려놨으면 진짜 왼손 칸으로 */
    static void hold(ServerPlayer sp) {
        UUID id = sp.getUUID();
        boolean want = holdsDagger(sp);
        if (want && !DAGGER.contains(id)) {
            ItemStack arm = stack(testSkin != null ? testSkin : VanillaRig.skinOf(sp), DG + REST_NAME);
            if (arm.isEmpty()) return;
            SEQ.merge(id, 1, Integer::sum);
            SHOWN.put(id, arm);
            DAGGER.add(id);
            sp.connection.send(new ClientboundSetPlayerInventoryPacket(Inventory.SLOT_OFFHAND, arm));
            holdShown++;
            lastModel = String.valueOf(arm.get(DataComponents.ITEM_MODEL));
        } else if (!want && DAGGER.contains(id)) {
            stop(sp);
        }
    }

    static void tickHold(net.minecraft.server.MinecraftServer server) {
        if (!enabled || !holdEnabled || DAGGER_DEFS.isEmpty()) return;
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) hold(sp);
    }

    /**
     * 동작이 나감 (VanillaFirstPerson.play — motion = 제 프레임을 보여 주는 동작, 아니면 null): 맨팔이 나오는 동작이면 왼손 칸에 팔 아이템 · 팔 쿨타임
     * (길이 = 무기 프레임과 같음 — 같은 틱에 같은 프레임), 끝나면 진짜 왼손 칸으로 되돌림. 아니면 (맨팔이 없는 동작 · 왼손잡이 · 껐음) 보이던 팔을 치움
     */
    static void play(ServerPlayer sp, String motion, int ticks) {
        UUID id = sp.getUUID();
        int seq = SEQ.merge(id, 1, Integer::sum);
        if (!enabled || motion == null || sp.getMainArm() != HumanoidArm.RIGHT || !motions().contains(motion)) {
            stop(sp);
            return;
        }
        ItemStack arm = stack(testSkin != null ? testSkin : VanillaRig.skinOf(sp), motion);
        if (arm.isEmpty()) {
            stop(sp);
            return;
        }
        SHOWN.put(id, arm);
        sp.connection.send(new ClientboundSetPlayerInventoryPacket(Inventory.SLOT_OFFHAND, arm));
        sp.connection.send(new ClientboundCooldownPacket(GROUP, ticks));
        played++;
        lastMotion = motion;
        lastModel = String.valueOf(arm.get(DataComponents.ITEM_MODEL));
        Tasks.later(ticks + 1, () -> {
            if (SEQ.getOrDefault(id, 0) == seq) stop(sp);
        });
    }

    // ------------------------------------------------------------ 2027-01-02 정령의 주먹 (스피릿 브롤러)

    /** 정령으로 변한 사람 (그 동안 사람의 맨팔 동작은 그리지 않음) */
    private static final Set<UUID> SPIRIT = ConcurrentHashMap.newKeySet();
    /** 정령 주먹의 정의 (rpg:fparm/sp/&lt;이름&gt;) → 프레임 수 (틱) — tools/spirit_fp.py 가 쓴 것과 같아야 함 (시험 RpgJobTests 가 봄) */
    public static final Map<String, Integer> SPIRIT_TICKS = Map.of("knuckle", 36, "tackle", 33, "crusher", 40, "barrage", 60);
    /** 시험 · 영상 기록 */
    public static int spiritPlayed;

    /**
     * 정령으로 변한 동안의 1인칭 두 주먹: 왼손 칸에 정의 rpg:fparm/sp/&lt;key&gt; (tools/spirit_fp.py — 그 속성의 커다란 주먹이 스킬의 틱에 맞춰 싸움) 를 그 프레임 수만큼의 틱 동안.
     * key = null 이면 아무것도 그리지 않음 (거인 — 정령의 몸이 그대로 보임). {@link #spiritStop} 까지 사람의 팔은 나오지 않음. 몸은 내 1인칭에서 사라져 있음 (VanillaModels.selfView)
     */
    public static void spirit(ServerPlayer sp, String key) {
        if (!enabled || sp == null || sp.isRemoved() || sp.connection == null || !VanillaClients.isVanilla(sp)) return;
        UUID id = sp.getUUID();
        SPIRIT.add(id);
        int seq = SEQ.merge(id, 1, Integer::sum);
        int ticks = key == null ? 0 : SPIRIT_TICKS.getOrDefault(key, 0);
        if (ticks <= 0 || sp.getMainArm() != HumanoidArm.RIGHT) {
            stop(sp);
            return;
        }
        ItemStack st = new ItemStack(Items.PAPER);
        st.set(DataComponents.ITEM_MODEL, Mmorpg.rpg(DIR + "/sp/" + key));
        st.set(DataComponents.USE_COOLDOWN, new UseCooldown(0.01F, Optional.of(GROUP)));
        st.set(DataComponents.TOOLTIP_DISPLAY, new TooltipDisplay(true, it.unimi.dsi.fastutil.objects.ReferenceSortedSets.emptySet()));
        SHOWN.put(id, st);
        sp.connection.send(new ClientboundSetPlayerInventoryPacket(Inventory.SLOT_OFFHAND, st));
        sp.connection.send(new ClientboundCooldownPacket(GROUP, ticks));
        spiritPlayed++;
        Tasks.later(ticks + 1, () -> {
            if (SEQ.getOrDefault(id, 0) == seq) stop(sp);
        });
    }

    /** 사람으로 돌아옴: 정령의 주먹을 치우고 사람의 팔 동작을 다시 받음 */
    public static void spiritStop(ServerPlayer sp) {
        if (sp == null || !SPIRIT.remove(sp.getUUID())) return;
        SEQ.merge(sp.getUUID(), 1, Integer::sum);
        stop(sp);
    }

    /** 보이던 팔을 치움: 진짜 왼손 칸을 다시 보냄 */
    static void stop(ServerPlayer sp) {
        DAGGER.remove(sp.getUUID());
        if (SHOWN.remove(sp.getUUID()) == null || sp.isRemoved() || sp.connection == null) return;
        sp.connection.send(new ClientboundSetPlayerInventoryPacket(Inventory.SLOT_OFFHAND, sp.getInventory().getItem(Inventory.SLOT_OFFHAND).copy()));
        restored++;
    }

    static void forget(UUID id) {
        SPIRIT.remove(id);
        SEQ.remove(id);
        SHOWN.remove(id);
        DAGGER.remove(id);
    }

    /**
     * 보내기 전 (VanillaPackets.rewrite): 팔이 보이는 동안 서버가 왼손 칸을 다시 보내면 (가방 갱신) 그 칸은 팔 아이템으로 — 동작이 끝나기 전에 팔이 사라지지 않게.
     * 바꿀 것이 없으면 null
     */
    static Packet<?> rewrite(ServerPlayer sp, Packet<?> packet) {
        if (SHOWN.isEmpty()) return null;
        if (packet instanceof ClientboundSetPlayerInventoryPacket p) {
            if (p.slot() != Inventory.SLOT_OFFHAND) return null;
            ItemStack arm = SHOWN.get(sp.getUUID());
            return arm == null || p.contents() == arm ? null : new ClientboundSetPlayerInventoryPacket(p.slot(), arm);
        }
        if (packet instanceof ClientboundContainerSetSlotPacket p) {
            if (p.getContainerId() != 0 || p.getSlot() != MENU_OFFHAND) return null;
            ItemStack arm = SHOWN.get(sp.getUUID());
            return arm == null ? null : new ClientboundContainerSetSlotPacket(p.getContainerId(), p.getStateId(), p.getSlot(), arm);
        }
        return null;
    }

    /** 보낸 뒤 (VanillaPackets.after): 가방 전체가 갔으면 왼손 칸의 팔 아이템을 다시 덮음 */
    static void after(ServerPlayer sp, Packet<?> packet) {
        if (SHOWN.isEmpty() || !(packet instanceof ClientboundContainerSetContentPacket)) return;
        ItemStack arm = SHOWN.get(sp.getUUID());
        if (arm != null) sp.connection.send(new ClientboundSetPlayerInventoryPacket(Inventory.SLOT_OFFHAND, arm));
    }

    /** 시험: 맨팔 동작 목록의 한 줄 (왼팔 · 오른팔 수) */
    public static String summary() {
        int left = 0;
        List<String> right = new ArrayList<>();
        for (String name : motions()) {
            MotionPoses.Motion m = MotionPoses.get(name);
            if (m == null) continue;
            if (m.hands.off() != MotionPoses.WEAPON) left++;
            if (m.hands.main() != MotionPoses.WEAPON) right.add(name);
        }
        return "motions " + motions().size() + " (left arm " + left + " · main hand " + right.size() + " " + right + ")";
    }
}
