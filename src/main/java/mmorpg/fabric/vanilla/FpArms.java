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
 */
public final class FpArms {
    private FpArms() {}

    static volatile boolean enabled = !"false".equals(System.getProperty("mmorpg.fparm"));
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

    /** "model":L{t}R{t} → 팔 잎 (둘이면 composite) */
    private static void expand(StringBuilder b, String range, String left, String right) {
        final String mark = "\"model\":";
        int at = 0;
        while (true) {
            int l = range.indexOf(mark + "L", at);
            int r = range.indexOf(mark + "R", at);
            int next = l < 0 ? r : r < 0 ? l : Math.min(l, r);
            if (next < 0) break;
            int i = next + mark.length();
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
        TINTED.clear();
        DEFAULTS.clear();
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
                }
            } catch (IOException | RuntimeException e) {
                Mmorpg.LOG.warn("[vanilla] fp arms {}: {}", variant, e.toString());
            }
        }
        // 확인용 기록 (CI): 쉬는 자리의 오른팔 (동작 없음 — 2026-12-18 시험 아이템 fpa_t 의 행렬과 같은 자리)
        StringBuilder rest = new StringBuilder();
        FpFrames.trs(rest, local(null, true, false));
        Mmorpg.LOG.info("[vanilla] fp arms: definitions {} · arm frames {} · {} MB of JSON · motions {} · {} ms · rest right arm {}", builtDefinitions, builtLeaves,
                builtChars / 1_000_000, motions().size(), (System.nanoTime() - t0) / 1_000_000, rest);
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

    /** 보이던 팔을 치움: 진짜 왼손 칸을 다시 보냄 */
    static void stop(ServerPlayer sp) {
        if (SHOWN.remove(sp.getUUID()) == null || sp.isRemoved() || sp.connection == null) return;
        sp.connection.send(new ClientboundSetPlayerInventoryPacket(Inventory.SLOT_OFFHAND, sp.getInventory().getItem(Inventory.SLOT_OFFHAND).copy()));
        restored++;
    }

    static void forget(UUID id) {
        SEQ.remove(id);
        SHOWN.remove(id);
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
