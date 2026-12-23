package mmorpg.fabric.vanilla;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import mmorpg.fabric.Mmorpg;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * 2026-12-23 내 모션 보기의 "내 화면" 뼈 몸 (사용자 "1인칭으로 했을때 스티브가 모션 하는게 보임"): 서버는 모드 없는 클라이언트가 1인칭인지 3인칭인지 알 수 없음
 * (바닐라는 시점을 서버에 보내지 않음). 그래서 그 사람에게만 보내는 뼈 몸 (뼈 · 든 무기 · 소품 · 머리 장식 — VanillaRig.Mirror) 은 표시한 그림의 사본을 씀:
 * 불투명한 칸의 알파 254 · RGB 아래 세 비트 101 (색은 2% 안으로만 바뀜). 리소스 팩 셰이더 (shaders/core/item.fsh) 가 카메라 3.2칸 안의 표시한 칸을 버림 —
 * 1인칭은 몸이 카메라를 둘러싸 사라지고, 3인칭 (카메라가 약 4칸 뒤) 은 그대로 보임. 다른 사람이 보는 뼈 몸 · 다른 모든 아이템은 그림 그대로.
 * <p>팩을 만들 때 (VanillaPack) 정의 · 모델 · 그림 사본을 rpg:self/… · rpg:item/self/… 로 만들고, 서버는 내 화면의 아이템 모델만 그 정의로 바꿈 ({@link #mark}).
 */
final class SelfRig {
    private SelfRig() {}

    /** 아이템 모델 (정의) → 내 화면용 정의 */
    private static final Map<Identifier, Identifier> SELF = new ConcurrentHashMap<>();
    private static final Pattern MODEL_REF = Pattern.compile("\"model\"\\s*:\\s*\"([^\"#]+)\"");
    /** 시험: 만든 정의 · 모델 · 그림 수 */
    static int definitions;
    static int models;
    static int textures;

    /** 내 화면용 아이템 (표시한 그림의 정의 — 없으면 그대로) */
    static ItemStack mark(ItemStack st) {
        if (st == null || st.isEmpty()) return st;
        Identifier m = st.get(DataComponents.ITEM_MODEL);
        Identifier s = m == null ? null : SELF.get(m);
        if (s == null) return st;
        ItemStack out = st.copy();
        out.set(DataComponents.ITEM_MODEL, s);
        return out;
    }

    /** 이 아이템 모델에 내 화면용 정의가 있는지 */
    static boolean has(Identifier itemModel) {
        return SELF.containsKey(itemModel);
    }

    // ------------------------------------------------------------ 팩

    /** 한 번 만드는 동안의 상태 (같은 모델 · 그림을 두 번 쓰지 않게) */
    private static final class Job {
        final eu.pb4.polymer.resourcepack.api.ResourcePackBuilder builder;
        final Path root;
        final Set<String> models = new HashSet<>();
        final Set<String> textures = new HashSet<>();

        Job(eu.pb4.polymer.resourcepack.api.ResourcePackBuilder builder, Path root) {
            this.builder = builder;
            this.root = root;
        }
    }

    /** 뼈 (두 형) · 무기 디자인 · 동작 소품 · 머리 장식 — 내 화면용 정의를 만듦 */
    static void write(eu.pb4.polymer.resourcepack.api.ResourcePackBuilder builder, Path root) {
        long t0 = System.nanoTime();
        Job job = new Job(builder, root);
        definitions = models = textures = 0;
        // 뼈 (rpg:vrig/<형>/<뼈> — 스킨 색은 custom_model_data 로 그대로)
        for (String variant : new String[] {"wide", "slim"}) {
            for (String bone : VanillaRig.boneNames()) definition(job, "vrig/" + variant + "/" + bone);
        }
        // 든 무기 (손 모델 디자인 rpg:w/<디자인> — 내 화면은 3인칭 손 모델 하나)
        for (String design : FpFrames.designs().keySet()) {
            String model = selfModel(job, Mmorpg.NS + ":item/model/" + design);
            if (model == null) continue;
            String path = "self/" + FpFrames.DIR + "/" + design;
            job.builder.addStringData("assets/" + Mmorpg.NS + "/items/" + path + ".json", "{\"model\":{\"type\":\"minecraft:model\",\"model\":\"" + model + "\"}}");
            SELF.put(Mmorpg.rpg(FpFrames.DIR + "/" + design), Mmorpg.rpg(path));
            definitions++;
        }
        // 동작 소품 (대장장이 망치 · 덫 · 수리검 …)
        Set<String> props = new java.util.TreeSet<>();
        for (mmorpg.fabric.motion.MotionPoses.Motion m : mmorpg.fabric.motion.MotionPoses.all().values()) {
            if (m.hold != null) props.add(m.hold);
            if (m.hands != null && m.hands.holdOff() != null) props.add(m.hands.holdOff());
        }
        for (String p : props) {
            Identifier id = Identifier.tryParse(p);
            if (id != null && Mmorpg.NS.equals(id.getNamespace())) definition(job, id.getPath());
        }
        // 머리 장식 (rpg:vcos/<모델>)
        for (Identifier h : VanillaCosmetics.headItems()) if (Mmorpg.NS.equals(h.getNamespace())) definition(job, h.getPath());
        Mmorpg.LOG.info("[vanilla] self rig (first-person hidden): {} definitions, {} models, {} textures in {} ms", definitions, models, textures,
                (System.nanoTime() - t0) / 1_000_000);
    }

    /** 아이템 정의 rpg:&lt;path&gt; 의 사본 rpg:self/&lt;path&gt; — 정의 안의 모델을 모두 표시한 모델로 */
    private static void definition(Job job, String path) {
        Path f = job.root.resolve("assets").resolve(Mmorpg.NS).resolve("items").resolve(path + ".json");
        if (!Files.isRegularFile(f)) return;
        String def;
        try {
            def = Files.readString(f, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return;
        }
        Matcher mt = MODEL_REF.matcher(def);
        StringBuilder out = new StringBuilder(def.length() + 256);
        boolean any = false;
        while (mt.find()) {
            String self = selfModel(job, mt.group(1));
            if (self != null) any = true;
            mt.appendReplacement(out, Matcher.quoteReplacement("\"model\":\"" + (self != null ? self : mt.group(1)) + "\""));
        }
        mt.appendTail(out);
        if (!any) return;
        job.builder.addStringData("assets/" + Mmorpg.NS + "/items/self/" + path + ".json", out.toString());
        SELF.put(Mmorpg.rpg(path), Mmorpg.rpg("self/" + path));
        definitions++;
    }

    /** 모델 rpg:&lt;p&gt; 의 자식 rpg:item/self/&lt;p 의 item/ 뒤&gt; — 우리 그림을 모두 표시한 사본으로 (모양 · 손 자세는 부모 그대로). 우리 모델이 아니면 null */
    private static String selfModel(Job job, String modelId) {
        Identifier id = Identifier.tryParse(modelId.contains(":") ? modelId : "minecraft:" + modelId);
        if (id == null || !Mmorpg.NS.equals(id.getNamespace())) return null;
        String rel = id.getPath().startsWith("item/") ? id.getPath().substring(5) : "_/" + id.getPath();
        String selfId = Mmorpg.NS + ":item/self/" + rel;
        if (job.models.contains(selfId)) return selfId;
        // 부모를 따라 그림 이름표 (자식이 부모를 덮음)
        Map<String, String> tex = new LinkedHashMap<>();
        String cur = id.getPath();
        for (int depth = 0; depth < 8 && cur != null; depth++) {
            Path mf = job.root.resolve("assets").resolve(Mmorpg.NS).resolve("models").resolve(cur + ".json");
            if (!Files.isRegularFile(mf)) break;
            com.google.gson.JsonObject o;
            try {
                o = com.google.gson.JsonParser.parseString(Files.readString(mf, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (IOException | RuntimeException e) {
                break;
            }
            if (o.has("textures") && o.get("textures").isJsonObject()) {
                for (Map.Entry<String, com.google.gson.JsonElement> e : o.getAsJsonObject("textures").entrySet()) {
                    if (!tex.containsKey(e.getKey()) && e.getValue().isJsonPrimitive()) tex.put(e.getKey(), e.getValue().getAsString());
                }
            }
            String parent = o.has("parent") ? o.get("parent").getAsString() : null;
            Identifier pid = parent == null ? null : Identifier.tryParse(parent.contains(":") ? parent : "minecraft:" + parent);
            cur = pid != null && Mmorpg.NS.equals(pid.getNamespace()) ? pid.getPath() : null;
        }
        com.google.gson.JsonObject textures = new com.google.gson.JsonObject();
        for (Map.Entry<String, String> e : tex.entrySet()) {
            if (e.getValue().startsWith("#")) continue;
            String marked = markTexture(job, e.getValue());
            if (marked != null) textures.addProperty(e.getKey(), marked);
        }
        if (textures.isEmpty()) return null;
        com.google.gson.JsonObject child = new com.google.gson.JsonObject();
        child.addProperty("parent", Mmorpg.NS + ":" + id.getPath());
        child.add("textures", textures);
        job.builder.addStringData("assets/" + Mmorpg.NS + "/models/item/self/" + rel + ".json", child.toString());
        job.models.add(selfId);
        models++;
        return selfId;
    }

    /** 그림 rpg:&lt;p&gt; 의 표시한 사본 rpg:item/self/&lt;p 의 item/ 뒤&gt; (불투명 칸 알파 254 · RGB 아래 세 비트 101) — 우리 그림이 아니면 null */
    private static String markTexture(Job job, String texId) {
        Identifier id = Identifier.tryParse(texId.contains(":") ? texId : "minecraft:" + texId);
        if (id == null || !Mmorpg.NS.equals(id.getNamespace())) return null;
        String rel = id.getPath().startsWith("item/") ? id.getPath().substring(5) : "_/" + id.getPath();
        String out = Mmorpg.NS + ":item/self/" + rel;
        if (job.textures.contains(out)) return out;
        Path png = job.root.resolve("assets").resolve(Mmorpg.NS).resolve("textures").resolve(id.getPath() + ".png");
        if (!Files.isRegularFile(png)) return null;
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(Files.readAllBytes(png)));
            if (img == null) return null;
            BufferedImage m = new BufferedImage(img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < img.getHeight(); y++) {
                for (int x = 0; x < img.getWidth(); x++) {
                    int c = img.getRGB(x, y);
                    if ((c >>> 24) == 255) {
                        int r = (c >> 16) & 0xF8 | 5;
                        int g = (c >> 8) & 0xF8 | 5;
                        int b = c & 0xF8 | 5;
                        c = 254 << 24 | r << 16 | g << 8 | b;
                    }
                    m.setRGB(x, y, c);
                }
            }
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            ImageIO.write(m, "png", bo);
            job.builder.addData("assets/" + Mmorpg.NS + "/textures/item/self/" + rel + ".png", bo.toByteArray());
            Path meta = png.resolveSibling(png.getFileName() + ".mcmeta");
            if (Files.isRegularFile(meta)) job.builder.addData("assets/" + Mmorpg.NS + "/textures/item/self/" + rel + ".png.mcmeta", Files.readAllBytes(meta));
        } catch (IOException | RuntimeException e) {
            Mmorpg.LOG.warn("[vanilla] self rig texture {}: {}", texId, e.toString());
            return null;
        }
        job.textures.add(out);
        textures++;
        return out;
    }
}
