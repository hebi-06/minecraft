package mmorpg.fabric.vanilla;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mmorpg.core.Jobs;
import mmorpg.core.Motions;
import mmorpg.core.Runes;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.motion.FpPose;
import mmorpg.fabric.motion.MotionPoses;
import mmorpg.fabric.motion.Pose;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 2026-12-18 모드 없는 클라이언트의 1인칭 무기 프레임 (사용자 "룬 스킬이랑 직업 스킬 같은거 3인칭으로 봤을때 1인칭 시점하고 이펙트 모션등을 일치 시켜줘" —
 * 고른 것: "1인칭 무기 동작" · "모드 없는 클라이언트").
 *
 * <p>예전 (2026-11-18): 디자인마다 대표 동작 일곱쯤만 프레임 모델로 구워 두고 (tools/fp_frames.py — assets/rpg/models/item/fp), 룬 · 직업 스킬 동작 380 개는
 * 그 가운데 닮은 것 (대부분 cast · dash) 으로 보여 줌 → 3인칭 몸은 제 동작을 하는데 1인칭 무기는 늘 비슷한 동작. 자리표 컨셉 무기는 프레임이 아예 없었음.
 *
 * <p>지금: 동작마다 제 1인칭 열쇠 (poses.json fp — 모드 클라이언트가 그리는 것과 같은 값 · 같은 셈 {@link FpPose}) 를 틱마다 한 장씩.
 * 프레임 = 같은 손 모델 + 아이템 모델의 transformation (26.1 팩 형식 83 — display 뒤, 모델 좌표 0 ~ 1 칸에 먹음: CI 50248726254 에서 구운 프레임과 같은 자리).
 * 프레임 모델 파일이 없고 (구운 면 0), 손 모델 디자인마다 정의 하나 (rpg:w/&lt;디자인&gt;) — 아이템 · 스킨 · 숨김 글자마다 나무를 되풀이하지 않음
 * (예전은 아이템 780 × (제 디자인 + 스킨) 나무 — 잎 147만 · 힙 약 1.7GB, CI 50248726254 의 힙 내역).
 *
 * <p>정의 (rpg:w/&lt;디자인&gt;) — custom_model_data 글자: 0 = 모습 ("" · "hide" 손에서 빈 그림 · "hide3p" 3인칭 손에서만 빈 그림), 1 = 동작 이름, 2 = 아이템 경로 (가방 그림).
 * <ul>
 *   <li>가방 · 땅 · 액자: 글자 2번 → 그 아이템의 가방 그림 (디자인 하나를 여러 아이템 · 스킨이 씀)</li>
 *   <li>1인칭 오른손: 글자 1번 (동작) → range_dispatch (minecraft:cooldown — 남은 몫 1 → 0 이 프레임 0 → 끝) → 손 모델 + transformation.
 *       이름이 없으면 바탕 동작 (첫 연타 동작 · 활 bow_basic · 완드 wand_basic), 쿨타임이 없으면 쉬는 자세</li>
 *   <li>그 밖의 손: 손 모델</li>
 * </ul>
 * 받는 사람마다 item_model 을 이 정의로 바꾸는 것은 {@link VanillaCosmetics#convert} (스킨이면 스킨 디자인의 정의), 재생은 {@link VanillaFirstPerson}.
 *
 * <p>동작 = 그 종류 무기로 나올 수 있는 것만 ({@link #motionsFor} — 평타 · 구르기 · 켜진 룬 · 공용 스킬 · 그 종류를 드는 직업의 스킬 · 예전 대표 동작).
 * 이어지는 같은 프레임은 하나로. 무기가 손에 없는 구간 (맨손 · 던진 뒤 · 소품) 은 빈 그림.
 */
final class FpFrames {
    private FpFrames() {}

    /** 정의 폴더 (assets/rpg/items/w/&lt;디자인&gt;.json → rpg:w/&lt;디자인&gt;) */
    static final String DIR = "w";
    private static final String MODEL_PRE = Mmorpg.NS + ":item/model/";
    /** 가방 그림을 그리는 자리 (무기 아이템 정의와 같음) */
    private static final String[] FLAT = {"gui", "ground", "fixed", "head", "on_shelf"};

    // ------------------------------------------------------------ 디자인

    private static volatile Map<String, String> designs;
    private static final Map<Item, String> OWN = new ConcurrentHashMap<>();

    /** 손 모델 이름 → 무기 종류 (앞머리 — staff 는 완드) */
    static String typeOfDesign(String design) {
        int cut = design.indexOf('_');
        String p = cut < 0 ? design : design.substring(0, cut);
        return "staff".equals(p) ? "wand" : p;
    }

    private static Optional<Path> find(String path) {
        return FabricLoader.getInstance().getModContainer(Mmorpg.MOD_ID).flatMap(mod -> mod.findPath(path));
    }

    /** 손 모델 디자인 (assets/rpg/models/item/model/*.json) → 무기 종류 — 프레임을 만들 수 있는 것만 (그 종류의 동작이 있음) */
    static Map<String, String> designs() {
        Map<String, String> d = designs;
        if (d != null) return d;
        synchronized (FpFrames.class) {
            if (designs != null) return designs;
            Map<String, String> out = new TreeMap<>();
            Optional<Path> dir = find("assets/" + Mmorpg.NS + "/models/item/model");
            if (dir.isPresent()) {
                try (java.util.stream.Stream<Path> files = Files.list(dir.get())) {
                    for (Path f : (Iterable<Path>) files::iterator) {
                        String n = f.getFileName().toString();
                        if (!n.endsWith(".json")) continue;
                        String design = n.substring(0, n.length() - 5);
                        String type = typeOfDesign(design);
                        if (!motionsFor(type).isEmpty()) out.put(design, type);
                    }
                } catch (IOException | RuntimeException e) {
                    Mmorpg.LOG.warn("[vanilla] fp designs: {}", e.toString());
                }
            }
            designs = java.util.Collections.unmodifiableMap(out);
            return designs;
        }
    }

    static boolean hasDesign(String design) {
        return design != null && designs().containsKey(design);
    }

    /** 무기 아이템의 제 손 모델 디자인 (아이템 정의의 손 모델 — 정의가 있는 것만, 없으면 null) */
    static String designOf(Item item) {
        String d = OWN.computeIfAbsent(item, it -> {
            String path = BuiltInRegistries.ITEM.getKey(it).getPath();
            try {
                Optional<Path> f = find("assets/" + Mmorpg.NS + "/items/" + path + ".json");
                if (f.isEmpty()) return "";
                String design = handDesign(JsonParser.parseString(Files.readString(f.get(), StandardCharsets.UTF_8)).getAsJsonObject().get("model"));
                return hasDesign(design) ? design : "";
            } catch (IOException | RuntimeException e) {
                return "";
            }
        });
        return d.isEmpty() ? null : d;
    }

    /** 무기 아이템 정의의 손 모델 디자인 (rpg:item/model/&lt;디자인&gt; — select 의 fallback 또는 모델 하나), 없으면 null */
    static String handDesign(JsonElement def) {
        if (def == null || !def.isJsonObject()) return null;
        JsonObject o = def.getAsJsonObject();
        JsonElement target = o.has("fallback") ? o.get("fallback") : o;
        if (!target.isJsonObject() || !target.getAsJsonObject().has("model") || !target.getAsJsonObject().get("model").isJsonPrimitive()) return null;
        String m = target.getAsJsonObject().get("model").getAsString();
        return m.startsWith(MODEL_PRE) ? m.substring(MODEL_PRE.length()) : null;
    }

    // ------------------------------------------------------------ 동작

    private static final Map<String, List<String>> MOTIONS = new ConcurrentHashMap<>();

    /**
     * 이 종류 무기로 나올 수 있는 동작 (처음 = 바탕 — 없는 종류면 빈 목록): 바탕 · 평타 연타 · 예전 대표 동작 (fp_map.json — 목록 밖 동작이 닮은 것으로 가는 곳) ·
     * 활 · 완드 평타 · 구르기 · 스킬 표 (rules_more MOTION.skills) 가운데 켜진 룬 (이 종류로 쓸 수 있는 것) · 공용 스킬 · 이 종류를 드는 직업의 스킬
     */
    static List<String> motionsFor(String type) {
        if (type == null) return List.of();
        List<String> got = MOTIONS.get(type);
        if (got != null) return got;
        List<String> made = reachable(type);
        MOTIONS.put(type, made);
        return made;
    }

    private static List<String> reachable(String type) {
        String base = VanillaFirstPerson.baseOf(type);
        if (base == null) return List.of();
        Set<String> out = new LinkedHashSet<>();
        out.add(base);
        out.addAll(Motions.combo(type));
        out.addAll(VanillaFirstPerson.bakedFor(type));
        String ranged = Motions.rangedMotion(type);
        if (ranged != null) out.add(ranged);
        out.add("roll");
        try {
            Set<String> fns = new java.util.HashSet<>();
            for (String fam : Runes.ACTIVE_FAMILIES) {
                for (String g : Runes.GRADE_ORDER) {
                    if (!Runes.hasGrade(fam, g)) continue;
                    Runes.Rune r = Runes.parseRune(Runes.runeId(fam, g));
                    if (r == null || !Runes.usableWith(r, type)) continue;
                    String fn = r.def().strOrNull("fn");
                    if (fn != null) fns.add(fn);
                }
            }
            List<Jobs.Job> jobs = new ArrayList<>(Jobs.all());
            jobs.addAll(Jobs.allAdvanced());
            Set<String> mine = new java.util.HashSet<>();
            Set<String> ids = new java.util.HashSet<>();
            for (Jobs.Job j : jobs) {
                ids.add(j.id());
                List<String> w = j.weapons();
                if (w == null || w.isEmpty()) {
                    Jobs.Job b = Jobs.baseOf(j);
                    w = b == null ? List.of() : b.weapons();
                }
                if (w != null && w.contains(type)) mine.add(j.id());
            }
            for (String key : new TreeSet<>(Motions.skillKeys())) {
                String m = Motions.skillMotion(key);
                if (m == null) continue;
                boolean in;
                if (key.startsWith("rune:")) {
                    String fn = key.substring(5);
                    int c = fn.indexOf(':');
                    in = fns.contains(c < 0 ? fn : fn.substring(0, c));
                } else if (key.startsWith("common:")) {
                    in = true;
                } else {
                    // 직업 스킬 id (직업 id + "_" + … · 단계는 ":" 뒤): 가장 긴 직업 id
                    String job = null;
                    for (String id : ids) if (key.startsWith(id + "_") && (job == null || id.length() > job.length())) job = id;
                    in = job != null && mine.contains(job);
                }
                // 2027-01-02 스피릿 브롤러: 스킬 동안 책은 숨고 정령의 주먹 (FpArms.spirit) 이 보이므로 책 · 맨팔 프레임을 만들지 않음 (디자인 33 × 198틱 — 클라이언트 메모리)
                if (in && !m.startsWith("jb_spiritbrawler_")) out.add(m);
            }
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[vanilla] fp motions {}: {}", type, e.toString());
        }
        out.removeIf(m -> MotionPoses.get(m) == null);
        return out.contains(base) ? List.copyOf(out) : List.of();
    }

    /** 동작의 프레임 수 (틱마다 한 장 — 가장 적어도 2) */
    static int frameCount(String motion) {
        MotionPoses.Motion m = MotionPoses.get(motion);
        return m == null ? 0 : Math.max(2, m.ticks);
    }

    /**
     * 동작의 프레임마다 손 공간 변환 (k = 0 이 처음 — 틱 가운데 (k + 0.5) / n 의 자세, null = 무기가 손에 없음). 모드 클라이언트의 1인칭과 같은 셈 ({@link FpPose})
     */
    static List<Matrix4f> poses(String type, String motion) {
        MotionPoses.Motion m = MotionPoses.get(motion);
        List<Matrix4f> out = new ArrayList<>();
        if (m == null) return out;
        int n = frameCount(motion);
        Pose p = new Pose();
        for (int k = 0; k < n; k++) {
            MotionPoses.evaluate(m, (k + 0.5F) / n, false, p);
            out.add(FpPose.weaponShown(p) ? FpPose.weapon(p, type, new Matrix4f()) : null);
        }
        return out;
    }

    // ------------------------------------------------------------ 정의 만들기 (VanillaPack — 리소스 팩을 만들 때)

    /** 손 모델의 1인칭 오른손 display (부모 모델까지 올라가며 찾음) → 행렬 (옮김 ÷ 16 칸 · Rx · Ry · Rz · 크기), 없으면 null */
    private static Matrix4f restDisplay(String design, Map<String, JsonObject> cache) {
        String at = design;
        for (int depth = 0; depth < 8 && at != null; depth++) {
            JsonObject model = cache.computeIfAbsent(at, d -> {
                try {
                    Optional<Path> f = find("assets/" + Mmorpg.NS + "/models/item/model/" + d + ".json");
                    return f.isEmpty() ? new JsonObject() : JsonParser.parseString(Files.readString(f.get(), StandardCharsets.UTF_8)).getAsJsonObject();
                } catch (IOException | RuntimeException e) {
                    return new JsonObject();
                }
            });
            JsonObject display = model.has("display") && model.get("display").isJsonObject() ? model.getAsJsonObject("display") : null;
            if (display != null && display.has("firstperson_righthand")) {
                JsonObject d = display.getAsJsonObject("firstperson_righthand");
                float[] r = triple(d, "rotation", 0F);
                float[] t = triple(d, "translation", 0F);
                float[] s = triple(d, "scale", 1F);
                return new Matrix4f().translate(t[0] / 16F, t[1] / 16F, t[2] / 16F)
                        .rotateXYZ((float) Math.toRadians(r[0]), (float) Math.toRadians(r[1]), (float) Math.toRadians(r[2])).scale(s[0], s[1], s[2]);
            }
            String parent = model.has("parent") ? model.get("parent").getAsString() : null;
            at = parent != null && parent.startsWith(MODEL_PRE) ? parent.substring(MODEL_PRE.length()) : null;
        }
        return null;
    }

    private static float[] triple(JsonObject o, String key, float fallback) {
        float[] out = {fallback, fallback, fallback};
        if (o.has(key) && o.get(key).isJsonArray()) {
            JsonArray a = o.getAsJsonArray(key);
            for (int i = 0; i < 3 && i < a.size(); i++) out[i] = a.get(i).getAsFloat();
        }
        return out;
    }

    /** 소수 자리: 문턱 · 행렬 값 5 · 옮김 + 사원수 4 (0.0001 칸 = 화면 0.1 픽셀쯤 · 0.006°) */
    private static final int DIGITS = 5;
    private static final int POSE_DIGITS = 4;
    private static final long[] POW10 = {1, 10, 100, 1000, 10000, 100000};

    private static void num(StringBuilder b, float v, int digits) {
        long unit = POW10[digits];
        long scaled = Math.round((double) v * unit);
        if (scaled == 0) {
            b.append('0');
            return;
        }
        if (scaled < 0) {
            b.append('-');
            scaled = -scaled;
        }
        long frac = scaled % unit;
        b.append(scaled / unit);
        if (frac == 0) return;
        b.append('.');
        String f = Long.toString(frac);
        for (int i = f.length(); i < digits; i++) b.append('0');
        int end = f.length();
        while (end > 0 && f.charAt(end - 1) == '0') end--;
        b.append(f, 0, end);
    }

    /** 돌리기 + 옮기기뿐인 변환을 transformation 의 옮김 + 사원수 꼴로 적음 (소수 4자리) */
    static void trs(StringBuilder b, Matrix4f local) {
        Quaternionf q = local.getNormalizedRotation(new Quaternionf());
        if (q.w < 0) q.set(-q.x, -q.y, -q.z, -q.w); // 같은 회전은 늘 같은 글자 (이어지는 같은 프레임 묶기)
        b.append("{\"translation\":[");
        num(b, local.m30(), POSE_DIGITS);
        b.append(',');
        num(b, local.m31(), POSE_DIGITS);
        b.append(',');
        num(b, local.m32(), POSE_DIGITS);
        b.append("],\"left_rotation\":[");
        num(b, q.x, POSE_DIGITS);
        b.append(',');
        num(b, q.y, POSE_DIGITS);
        b.append(',');
        num(b, q.z, POSE_DIGITS);
        b.append(',');
        num(b, q.w, POSE_DIGITS);
        b.append("],\"scale\":[1,1,1],\"right_rotation\":[0,0,0,1]}");
    }

    /**
     * 잎 하나: 손 모델 (@M 은 디자인마다 바꿔 넣음) + transformation, local = null 이면 빈 그림.
     * rigid (display 의 크기가 세 축 같음 — 프레임 변환이 돌리기 + 옮기기뿐) 면 옮김 + 사원수 꼴 (수 일곱 — 행렬 꼴보다 팩이 6MB 쯤 작음), 아니면 행렬 16 값 (행 차례)
     */
    private static String leaf(Matrix4f local, boolean rigid) {
        if (local == null) return "{\"type\":\"minecraft:empty\"}";
        StringBuilder b = new StringBuilder(200);
        b.append("{\"type\":\"minecraft:model\",\"model\":\"@M\",\"transformation\":");
        if (rigid) {
            trs(b, local);
        } else {
            b.append('[');
            for (int r = 0; r < 4; r++) {
                for (int c = 0; c < 4; c++) {
                    if (r + c > 0) b.append(',');
                    num(b, local.get(c, r), DIGITS);
                }
            }
            b.append(']');
        }
        return b.append('}').toString();
    }

    private static final String REST = "{\"type\":\"minecraft:model\",\"model\":\"@M\"}";

    /**
     * 동작 하나의 프레임 고르기 (쿨타임): 프레임 k (n 장 가운데) 는 남은 몫이 (n − k − 0.5) / n 이상일 때 — 패킷이 닿은 틱 (몫 1) 이 프레임 0, 그 뒤 틱마다 한 장,
     * 몫 0 (쿨타임 없음) 은 쉬는 자세. 이어지는 같은 잎은 한 칸으로 (문턱은 그 묶음의 마지막 프레임 것)
     */
    static void range(StringBuilder b, List<String> leaves, String rest) {
        int n = leaves.size();
        b.append("{\"type\":\"minecraft:range_dispatch\",\"property\":\"minecraft:cooldown\",\"entries\":[");
        boolean first = true;
        for (int k = n - 1; k >= 0; k--) {
            // 뒤에서부터 (문턱이 낮은 것부터): 같은 잎이 이어지는 묶음의 마지막 프레임 k
            int start = k;
            while (start > 0 && leaves.get(start - 1).equals(leaves.get(k))) start--;
            if (!first) b.append(',');
            first = false;
            b.append("{\"threshold\":");
            num(b, (n - k - 0.5F) / n, DIGITS);
            b.append(",\"model\":").append(leaves.get(k)).append('}');
            k = start;
        }
        b.append("],\"fallback\":").append(rest).append('}');
    }

    /** display 의 크기가 세 축 같은지 (같으면 프레임 변환 L = (D · C)⁻¹ · P · (D · C) 가 돌리기 + 옮기기뿐) */
    private static boolean rigid(Matrix4f display) {
        org.joml.Vector3f sc = display.getScale(new org.joml.Vector3f());
        return Math.abs(sc.x - sc.y) < 1e-5F && Math.abs(sc.x - sc.z) < 1e-5F && sc.x > 1e-4F;
    }

    /** 이번에 만든 것 (기록 · 시험) */
    static int builtDefinitions;
    static long builtLeaves;
    static long builtFrames;
    static long builtChars;

    /**
     * 디자인마다 정의를 만들어 팩에 넣음. 1인칭 나무는 (종류 · 쉬는 display) 마다 한 번만 만들고 모델 이름만 바꿔 넣음 (자리표 컨셉은 부모 디자인과 같은 display)
     */
    static void write(eu.pb4.polymer.resourcepack.api.ResourcePackBuilder builder, Map<String, List<String[]>> iconsByType) {
        long t0 = System.nanoTime();
        Map<String, JsonObject> models = new java.util.HashMap<>();
        Map<String, String> trees = new java.util.HashMap<>();
        Map<String, long[]> counts = new java.util.HashMap<>();
        Matrix4f center = new Matrix4f().translate(-0.5F, -0.5F, -0.5F);
        builtDefinitions = 0;
        builtLeaves = 0;
        builtFrames = 0;
        builtChars = 0;
        // 2026-12-23 스킨 하나가 모든 무기 종류에 (cosmetic.Look#weaponSkin): 스킨 디자인의 가방 그림 자리에는 모든 종류의 무기 그림 (단검에 칼 스킨을 끼워도 가방에서는
        // 단검 그림 — 손에서만 칼 스킨)
        List<String[]> allIcons = new ArrayList<>();
        for (List<String[]> l : iconsByType.values()) allIcons.addAll(l);
        java.util.Set<String> skinDesigns = new java.util.HashSet<>();
        for (mmorpg.fabric.cosmetic.CosmeticDefs.Def cd : mmorpg.fabric.cosmetic.CosmeticDefs.all().values()) {
            if ("weapon".equals(cd.slot()) && cd.design() != null) skinDesigns.add(cd.design());
        }
        for (Map.Entry<String, String> e : designs().entrySet()) {
            String design = e.getKey();
            String type = e.getValue();
            Matrix4f display = restDisplay(design, models);
            if (display == null) continue;
            String key = type + "|" + java.util.Arrays.toString(display.get(new float[16]));
            String tree = trees.get(key);
            if (tree == null) {
                // 프레임 = 손 공간 변환 P 를 모델 좌표의 변환으로: 그려지는 차례가 display · (−0.5 옮김) · transformation 이라 L = (D · C)⁻¹ · P · (D · C)
                Matrix4f dc = new Matrix4f(display).mul(center);
                Matrix4f inv = new Matrix4f(dc).invert();
                boolean rigid = rigid(display);
                long[] count = new long[2];
                StringBuilder b = new StringBuilder(1 << 19);
                b.append("{\"type\":\"minecraft:select\",\"property\":\"minecraft:custom_model_data\",\"index\":1,\"cases\":[");
                String baseRange = null;
                boolean firstCase = true;
                for (String motion : motionsFor(type)) {
                    List<String> leaves = new ArrayList<>();
                    for (Matrix4f p : poses(type, motion)) leaves.add(leaf(p == null ? null : new Matrix4f(inv).mul(p).mul(dc), rigid));
                    StringBuilder r = new StringBuilder(leaves.size() * 170);
                    range(r, leaves, REST);
                    count[0] += leaves.size();
                    for (int k = 0; k < leaves.size(); k++) if (k == 0 || !leaves.get(k).equals(leaves.get(k - 1))) count[1]++;
                    if (baseRange == null) baseRange = r.toString(); // 처음 = 바탕 (이름이 없을 때)
                    if (!firstCase) b.append(',');
                    firstCase = false;
                    b.append("{\"when\":\"").append(motion).append("\",\"model\":").append(r).append('}');
                }
                b.append("],\"fallback\":").append(baseRange == null ? REST : baseRange).append('}');
                tree = b.toString();
                trees.put(key, tree);
                counts.put(key, count);
            }
            String model = MODEL_PRE + design;
            String hand = REST.replace("@M", model);
            StringBuilder d = new StringBuilder(tree.length() + 8192);
            d.append("{\"hand_animation_on_swap\":false,\"model\":{\"type\":\"minecraft:select\",\"property\":\"minecraft:display_context\",\"cases\":[");
            // 가방 그림: 글자 2번 (아이템 경로) → 그 아이템의 그림. 글자가 없으면 이 디자인을 제 것으로 쓰는 첫 아이템의 그림 (없으면 손 모델)
            d.append("{\"when\":[");
            for (int i = 0; i < FLAT.length; i++) d.append(i > 0 ? "," : "").append('"').append(FLAT[i]).append('"');
            d.append("],\"model\":{\"type\":\"minecraft:select\",\"property\":\"minecraft:custom_model_data\",\"index\":2,\"cases\":[");
            String ownIcon = null;
            List<String[]> icons = skinDesigns.contains(design) ? allIcons : iconsByType.getOrDefault(type, List.of());
            for (int i = 0; i < icons.size(); i++) {
                String[] ic = icons.get(i); // {아이템 경로, 가방 그림 모델 JSON, 제 디자인}
                if (i > 0) d.append(',');
                d.append("{\"when\":\"").append(ic[0]).append("\",\"model\":").append(ic[1]).append('}');
                if (ownIcon == null && design.equals(ic[2])) ownIcon = ic[1];
            }
            d.append("],\"fallback\":").append(ownIcon != null ? ownIcon : hand).append("}},");
            String hide = "{\"type\":\"minecraft:select\",\"property\":\"minecraft:custom_model_data\",\"index\":0,\"cases\":[{\"when\":%s,\"model\":{\"type\":\"minecraft:empty\"}}],\"fallback\":";
            // 1인칭 오른손: "hide" 면 빈 그림, 아니면 동작 프레임
            d.append("{\"when\":\"firstperson_righthand\",\"model\":").append(String.format(hide, "\"hide\"")).append(tree.replace("@M", model)).append("}},");
            d.append("{\"when\":\"firstperson_lefthand\",\"model\":").append(String.format(hide, "\"hide\"")).append(hand).append("}},");
            // 3인칭 손: "hide" · "hide3p" (뼈 몸이 무기를 듦) 면 빈 그림
            d.append("{\"when\":[\"thirdperson_righthand\",\"thirdperson_lefthand\"],\"model\":").append(String.format(hide, "[\"hide\",\"hide3p\"]")).append(hand).append("}}");
            d.append("],\"fallback\":").append(hand).append("}}");
            builder.addStringData("assets/" + Mmorpg.NS + "/items/" + DIR + "/" + design + ".json", d.toString());
            long[] count = counts.get(key);
            builtDefinitions++;
            builtFrames += count[0];
            builtLeaves += count[1];
            builtChars += d.length();
        }
        // 무기 아이템 → 제 디자인을 미리 읽어 둠 (받는 사람마다 바꾸는 길 — 네트워크 스레드 — 에서 파일을 읽지 않게)
        for (Item item : BuiltInRegistries.ITEM) if (item instanceof mmorpg.fabric.RpgWeaponItem) designOf(item);
        // 확인용 기록 (CI — 2026-12-17 까지 tools/fp_frames.py 가 굽던 프레임 모델과 같은 자세인지 값으로 견줌: 칼 내려찍기 · 단검 평타 (뒤로 잡기) · 활 · 방패)
        for (String[] sm : new String[][] {{"sword_hero_lv0", "slam", "6"}, {"dagger_hero_lv0", "dagger_x", "3"}, {"bow_hero_lv0", "bow_basic", "1"},
                {"shield_hero_lv0", "bash", "4"}}) {
            Matrix4f sd = restDisplay(sm[0], models);
            List<Matrix4f> sample = poses(typeOfDesign(sm[0]), sm[1]);
            int k = Integer.parseInt(sm[2]);
            if (sd == null || sample.size() <= k || sample.get(k) == null) continue;
            Matrix4f dc = new Matrix4f(sd).mul(center);
            Matrix4f local = new Matrix4f(dc).invert().mul(sample.get(k)).mul(dc);
            Mmorpg.LOG.info("[vanilla] fp frames sample {} {} {}: {} = {}", sm[0], sm[1], k, leaf(local, false), leaf(local, rigid(sd)));
        }
        Map<String, Integer> perType = new LinkedHashMap<>();
        for (String type : new TreeSet<>(designs().values())) perType.put(type, motionsFor(type).size());
        Mmorpg.LOG.info("[vanilla] fp frames: definitions {} · frames {} → leaves {} · {} MB of JSON · {} ms · motions per type {}", builtDefinitions, builtFrames,
                builtLeaves, builtChars / 1_000_000, (System.nanoTime() - t0) / 1_000_000, perType);
    }
}
