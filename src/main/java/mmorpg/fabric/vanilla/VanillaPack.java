package mmorpg.fabric.vanilla;

import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import mmorpg.fabric.Mmorpg;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * 모드 없는 클라이언트가 받을 리소스 팩 (Polymer 가 서버를 켤 때 만듦 · AutoHost 가 같은 포트로 보냄 — 접속할 때 받기 창, 필수):
 * assets/rpg (아이템 정의 · 모델 · 그림 — 바닐라 형식, 약 14MB) + 제단 블록 상태 (Polymer blocks 가 더함).
 * assets/mmorpg (모드만 읽는 형식 — 베드락 모델 · 효과 모델 · 동작 · 애드온 파티클) 는 넣지 않음.
 *
 * <p>처음 켤 때 config/polymer/auto-host.json 이 없으면 전용 서버는 켜 둠 (Polymer 기본은 꺼짐 — 관리자가 끄거나 바꾼 것은 그대로) · 클라이언트는 끔.
 */
final class VanillaPack {
    private VanillaPack() {}

    static void init() {
        PolymerResourcePackUtils.markAsRequired();
        PolymerResourcePackUtils.RESOURCE_PACK_CREATION_EVENT.register(builder ->
                FabricLoader.getInstance().getModContainer(Mmorpg.MOD_ID).ifPresent(mod -> {
                    for (Path root : mod.getRootPaths()) {
                        Path assets = root.resolve("assets").resolve(Mmorpg.NS);
                        if (Files.isDirectory(assets)) builder.copyFromPath(assets, "assets/" + Mmorpg.NS + "/", false);
                        jobIcons(builder, root);
                        guiFonts(builder, root);
                        cosmeticItems(builder, root);
                        postEffects(builder, root);
                    }
                    rigAtlas(builder);
                }));
        // 전용 서버는 켬 · 클라이언트 (싱글 — 다른 사람이 들어오지 않음) 는 끔: 개발 환경 (화면 시험) 에서 Polymer 기본은 켜짐이라 세계를 열 때마다 팩을 다시 만듦
        autoHostDefault(FabricLoader.getInstance().getEnvironmentType() == EnvType.SERVER);
    }

    /**
     * 2026-11-15 시범 (사용자 "너가 추천한거 다 넣어서 시범으로 만들어봐 나는 압도적인 퀄을 중요하게 여김"): 발광 외곽선을 부드러운 빛 번짐 (블룸 흉내) 으로 —
     * assets/minecraft/post_effect/entity_outline.json (실루엣을 네 번 흐려 몸 바깥에만) · shaders/post/vfx_glow.fsh. 이펙트 소품에 발광을 켜면 (Vfx.Prop.outline)
     * 둘레에 빛이 번짐 (벽 너머로도 보임 — 바닐라 발광과 같음)
     */
    private static void postEffects(eu.pb4.polymer.resourcepack.api.ResourcePackBuilder builder, Path root) {
        for (String sub : new String[] {"post_effect", "shaders"}) {
            Path p = root.resolve("assets").resolve("minecraft").resolve(sub);
            if (Files.isDirectory(p)) builder.copyFromPath(p, "assets/minecraft/" + sub + "/", false);
        }
    }

    /**
     * 2026-11-13 뼈 몸의 바닐라 기본 스킨 (VanillaRig.defaultFor — 사용자 "플레이어의 스킨을 그대로 유지시키고 싶은데"): 클라이언트에 있는 그림
     * minecraft:entity/player/&lt;형&gt;/&lt;이름&gt; 을 아이템 모델이 쓰는 아틀라스에 넣음 (모장 그림을 팩에 담지 않고 가리키기만 — 판에 따라 아이템 그림이 blocks 또는
     * items 아틀라스라 둘 다, 없는 아틀라스의 파일은 읽히지 않음)
     */
    private static void rigAtlas(eu.pb4.polymer.resourcepack.api.ResourcePackBuilder builder) {
        java.util.List<String> skins = VanillaRig.defaultSkins();
        if (skins.isEmpty()) return;
        com.google.gson.JsonArray sources = new com.google.gson.JsonArray();
        for (String s : skins) {
            com.google.gson.JsonObject o = new com.google.gson.JsonObject();
            o.addProperty("type", "single");
            o.addProperty("resource", "minecraft:entity/player/" + s);
            sources.add(o);
        }
        com.google.gson.JsonObject atlas = new com.google.gson.JsonObject();
        atlas.add("sources", sources);
        String json = atlas.toString();
        builder.addStringData("assets/minecraft/atlases/blocks.json", json);
        builder.addStringData("assets/minecraft/atlases/items.json", json);
        Mmorpg.LOG.info("[vanilla] rig default skins in atlas: {}", skins.size());
    }

    /**
     * 모드가 GUI 그림으로 그리는 것을 아이템 모델로 (모드 없는 클라이언트는 아이템만 그림): 직업 스킬 아이콘 (mmorpg:job_skill/&lt;스킬 id&gt; —
     * tools/job_skill_icons.py) → rpg:vjob/&lt;id&gt; (+ _locked 어둡게 — 잠긴 칸, 직업 스킬 모드 핫바 VanillaInput), 창 그림 (mmorpg:ui/&lt;이름&gt; —
     * 확인 · 취소 · 이전 · 다음 · 칸 장식 …) → rpg:vui/&lt;이름&gt; (상자 창 칸 VanillaForms).
     */
    private static void jobIcons(eu.pb4.polymer.resourcepack.api.ResourcePackBuilder builder, Path root) {
        Path sprites = root.resolve("assets").resolve(Mmorpg.MOD_ID).resolve("textures").resolve("gui").resolve("sprites");
        Mmorpg.LOG.info("[vanilla] job skill icons {}, ui icons {}", spriteModels(builder, sprites.resolve("job_skill"), "vjob", true),
                spriteModels(builder, sprites.resolve("ui"), "vui", false));
    }

    /**
     * 그림 창 (VanillaGui — 상자 메뉴 제목 글자로 그리는 바탕 · 글자): mmorpg/vanilla/gui (tools/vanilla_gui.py) 를 팩에 —
     * 메뉴 쪽 바탕 (rpg:gui/menu_*.png · 글꼴 rpg:gui_bg), 글자판 (rpg:gui/text.png · 줄 글꼴 rpg:gl&lt;d&gt;), 숫자판 (rpg:gui/num.png ·
     * 숫자 글꼴 rpg:gn&lt;d&gt;), 자리 옮김 (rpg:gui_space), 칸 그림 (icons → rpg:vui/&lt;이름&gt;), 설명 상자 (tooltip → rpg:tooltip/menu_*),
     * 홈 타일 그림 (rpg:vtile/&lt;이름&gt; — 아이템 모델의 gui 자리 옮김 · 크기로 타일 왼쪽 그림 자리 가운데에 크게).
     */
    private static void guiFonts(eu.pb4.polymer.resourcepack.api.ResourcePackBuilder builder, Path root) {
        Path dir = root.resolve("mmorpg").resolve("vanilla").resolve("gui");
        if (!Files.isDirectory(dir)) return;
        try {
            com.google.gson.Gson gson = new com.google.gson.GsonBuilder().disableHtmlEscaping().create();
            // 바탕 그림 (메뉴 쪽마다 하나 — 그림 위 = 창 위 − MENU_TOP: 제목 줄 (y 6) 에서 6 + 7 − ascent)
            com.google.gson.JsonArray bg = new com.google.gson.JsonArray();
            for (VanillaGui.Bg b : VanillaGui.Bg.values()) {
                builder.addData("assets/" + Mmorpg.NS + "/textures/gui/" + b.file + ".png", Files.readAllBytes(dir.resolve(b.file + ".png")));
                com.google.gson.JsonObject p = new com.google.gson.JsonObject();
                p.addProperty("type", "bitmap");
                p.addProperty("file", Mmorpg.NS + ":gui/" + b.file + ".png");
                p.addProperty("height", VanillaGui.MENU_H);
                p.addProperty("ascent", 13 + VanillaGui.MENU_TOP);
                com.google.gson.JsonArray chars = new com.google.gson.JsonArray();
                chars.add(String.valueOf(b.glyph()));
                p.add("chars", chars);
                bg.add(p);
            }
            builder.addStringData("assets/" + Mmorpg.NS + "/font/gui_bg.json", gson.toJson(providers(bg)));
            // 자리 옮김
            com.google.gson.JsonObject adv = new com.google.gson.JsonObject();
            for (int bit = 0; bit <= 8; bit++) {
                adv.addProperty(String.valueOf((char) ('\uF801' + bit)), -(1 << bit));
                adv.addProperty(String.valueOf((char) ('\uF811' + bit)), 1 << bit);
            }
            com.google.gson.JsonObject sp = new com.google.gson.JsonObject();
            sp.addProperty("type", "space");
            sp.add("advances", adv);
            com.google.gson.JsonArray spArr = new com.google.gson.JsonArray();
            spArr.add(sp);
            builder.addStringData("assets/" + Mmorpg.NS + "/font/gui_space.json", gson.toJson(providers(spArr)));
            // 글자판 + 줄 글꼴
            builder.addData("assets/" + Mmorpg.NS + "/textures/gui/text.png", Files.readAllBytes(dir.resolve("text.png")));
            com.google.gson.JsonArray rows = com.google.gson.JsonParser.parseString(Files.readString(dir.resolve("text_chars.json"), StandardCharsets.UTF_8)).getAsJsonArray();
            for (int d : VanillaGui.LINES) {
                builder.addStringData("assets/" + Mmorpg.NS + "/font/gl" + d + ".json", gson.toJson(providers(lineFont("text.png", rows, d, 4))));
            }
            // 숫자판 + 숫자 글꼴
            builder.addData("assets/" + Mmorpg.NS + "/textures/gui/num.png", Files.readAllBytes(dir.resolve("num.png")));
            com.google.gson.JsonObject nums = com.google.gson.JsonParser.parseString(Files.readString(dir.resolve("num_widths.json"), StandardCharsets.UTF_8)).getAsJsonObject();
            com.google.gson.JsonArray numRows = new com.google.gson.JsonArray();
            numRows.add(nums.get("chars").getAsString());
            for (int d : VanillaGui.NUM_LINES) {
                builder.addStringData("assets/" + Mmorpg.NS + "/font/gn" + d + ".json",
                        gson.toJson(providers(lineFont("num.png", numRows, d, nums.get("space").getAsInt()))));
            }
            // 상자 메뉴의 "인벤토리" 글자 (가방 위 — 그림 창의 바탕 위에 겹쳐 보임) 를 비움 (영어 · 한국어)
            for (String lang : new String[]{"en_us", "ko_kr"}) {
                builder.addStringData("assets/minecraft/lang/" + lang + ".json", "{\"container.inventory\":\"\"}");
            }
            // 설명 상자 (tooltip_style rpg:menu → 그림 rpg:tooltip/menu_background · menu_frame, 9 칸 늘림)
            for (String part : new String[]{"menu_background", "menu_frame"}) {
                Path png = dir.resolve("tooltip").resolve(part + ".png");
                if (!Files.exists(png)) continue;
                String base = "assets/" + Mmorpg.NS + "/textures/gui/sprites/tooltip/" + part + ".png";
                builder.addData(base, Files.readAllBytes(png));
                builder.addStringData(base + ".mcmeta", "{\"gui\":{\"scaling\":{\"type\":\"nine_slice\",\"width\":32,\"height\":32,\"border\":9}}}");
            }
            // 홈 타일 그림 (타일 = 칸 넷 × 줄 둘, 왼쪽 그림 자리 30 × 30 — 왼쪽 위 칸의 아이템을 오른쪽 9 · 아래 9 옮기고 1.5배)
            for (Map.Entry<String, String> e : VanillaMenu.TILES.entrySet()) {
                String model = Mmorpg.NS + ":item/vtile/" + e.getKey();
                builder.addStringData("assets/" + Mmorpg.NS + "/models/item/vtile/" + e.getKey() + ".json",
                        "{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\"" + e.getValue() + "\"},"
                                + "\"display\":{\"gui\":{\"rotation\":[0,0,0],\"translation\":[9,-9,0],\"scale\":[1.5,1.5,1.5]}}}");
                // oversized_in_gui: 1.21.6+ 는 GUI 아이템을 칸 (16 × 16) 크기로 잘라 그림 — 칸 밖까지 그리게 (CI 42387417421 사진: 왼쪽 위 조각만 보임)
                builder.addStringData("assets/" + Mmorpg.NS + "/items/vtile/" + e.getKey() + ".json",
                        "{\"model\":{\"type\":\"minecraft:model\",\"model\":\"" + model + "\"},\"oversized_in_gui\":true}");
            }
            glyphFonts(builder, dir, gson);
            cineFonts(builder, dir.resolve("cine"), gson);
            hudFonts(builder, dir.resolve("hud"), rows, numRows, nums.get("space").getAsInt(), gson);
            partyFonts(builder, dir.resolve("party"), rows, numRows, nums.get("space").getAsInt(), gson);
            int big = bigRunes(builder, root);
            Mmorpg.LOG.info("[vanilla] gui backgrounds {}, line fonts {} + {}, tiles {}, icons {}, big runes {}", VanillaGui.Bg.values().length,
                    VanillaGui.LINES.length, VanillaGui.NUM_LINES.length, VanillaMenu.TILES.size(), spriteModels(builder, dir.resolve("icons"), "vui", true), big);
        } catch (IOException | RuntimeException e) {
            Mmorpg.LOG.warn("[vanilla] 그림 창 글꼴을 팩에 넣지 못함: {}", e.toString());
        }
    }

    /**
     * 그림 글자 (tools/vanilla_gui.py tree_sheets — 흰 그림, 글자 색으로 물들임): 줄 글꼴 rpg:gt&lt;r&gt; (r = 0 ~ 9 — 칸 틀 위 = cellY(r)):
     * 선 반쪽 · 탭 빛 · 결과 테 (18 × 18 — 칸 틀 자리), 칸 테 (22 × 22 — 2px 바깥), 목록 테 (56 × 20 — 1px 바깥),
     * rpg:gtx: 세모 (탭 아래 y 215) · 스크롤 손잡이 (나무 판 오른쪽 y 38). 글자 위 = 제목 줄 y (6) + 7 − ascent
     */
    private static void glyphFonts(eu.pb4.polymer.resourcepack.api.ResourcePackBuilder builder, Path dir, com.google.gson.Gson gson) throws IOException {
        Path meta = dir.resolve("tree_glyphs.json");
        if (!Files.exists(meta)) return;
        com.google.gson.JsonObject files = com.google.gson.JsonParser.parseString(Files.readString(meta, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("files");
        for (String f : files.keySet()) {
            builder.addData("assets/" + Mmorpg.NS + "/textures/gui/" + f + ".png", Files.readAllBytes(dir.resolve(f + ".png")));
        }
        for (int r = 0; r < VanillaGui.GLYPH_ROWS; r++) {
            int top = VanillaGui.cellY(r);
            com.google.gson.JsonArray list = new com.google.gson.JsonArray();
            list.add(bitmap("tree_cells", files, 18, 13 - top));
            list.add(bitmap("tree_frames", files, 22, 13 - (top - 2)));
            list.add(bitmap("tree_plate", files, 20, 13 - (top - 1)));
            builder.addStringData("assets/" + Mmorpg.NS + "/font/gt" + r + ".json", gson.toJson(providers(list)));
        }
        com.google.gson.JsonArray x = new com.google.gson.JsonArray();
        x.add(bitmap("tree_tri", files, 4, 13 - VanillaGui.TRI_Y));
        x.add(bitmap("tree_thumb", files, files.getAsJsonObject("tree_thumb").get("h").getAsInt(), 13 - VanillaGui.THUMB_Y));
        if (files.has("tree_bar")) x.add(bitmap("tree_bar", files, files.getAsJsonObject("tree_bar").get("h").getAsInt(), 13 - VanillaGui.BAR_Y));
        builder.addStringData("assets/" + Mmorpg.NS + "/font/gtx.json", gson.toJson(providers(x)));
    }

    /** 바닐라 하트 줄 그림 (투명으로 덮음 — VanillaHud 가 체력 막대를 그림). 탈것 체력 (vehicle_*) 은 그대로 */
    private static final String[] HEART_KINDS = {"container", "full", "half", "hardcore_full", "hardcore_half", "poisoned_full", "poisoned_half",
            "poisoned_hardcore_full", "poisoned_hardcore_half", "withered_full", "withered_half", "withered_hardcore_full", "withered_hardcore_half",
            "absorbing_full", "absorbing_half", "absorbing_hardcore_full", "absorbing_hardcore_half", "frozen_full", "frozen_half",
            "frozen_hardcore_full", "frozen_hardcore_half", "container_hardcore"};
    /** 바닐라 갑옷 · 배고픔 줄 그림 (투명 — 방어는 VanillaHud 배지, 배고픔은 게임에서 꺼짐) */
    private static final String[] BAR_SPRITES = {"armor_empty", "armor_half", "armor_full", "food_empty", "food_empty_hunger", "food_half",
            "food_half_hunger", "food_full", "food_full_hunger"};

    /**
     * 2026-11-08 HUD (VanillaHud — tools/vanilla_hud.py): 그림 rpg:gui/hud/*.png · 글꼴 rpg:hud (hud.json 의 제공자 그대로 — 세로 자리는 ascent),
     * 글자 글꼴 rpg:hud_t&lt;d&gt; (줄 글꼴과 같은 글자판 — 액션바 글자 줄 기준), 바닐라 하트 · 갑옷 · 배고픔 그림은 투명으로 덮음.
     */
    private static void hudFonts(eu.pb4.polymer.resourcepack.api.ResourcePackBuilder builder, Path dir, com.google.gson.JsonArray rows,
                                 com.google.gson.JsonArray numRows, int numSpace, com.google.gson.Gson gson) throws IOException {
        Path meta = dir.resolve("hud.json");
        if (!Files.exists(meta)) return;
        byte[] blank = null;
        try (var files = Files.list(dir)) {
            for (Path png : (Iterable<Path>) files::iterator) {
                String name = png.getFileName().toString();
                if (!name.endsWith(".png")) continue;
                byte[] bytes = Files.readAllBytes(png);
                if (name.equals("blank9.png")) blank = bytes;
                else builder.addData("assets/" + Mmorpg.NS + "/textures/gui/hud/" + name, bytes);
            }
        }
        com.google.gson.JsonObject o = com.google.gson.JsonParser.parseString(Files.readString(meta, StandardCharsets.UTF_8)).getAsJsonObject();
        // 모든 HUD 글꼴에 자리 옮김 글자 (VanillaHud.Line — 같은 글꼴 · 색을 한 조각으로 이어 보냄)
        builder.addStringData("assets/" + Mmorpg.NS + "/font/hud.json", gson.toJson(providers(withMoves(o.getAsJsonArray("providers")))));
        if (o.has("skill_fonts")) {
            com.google.gson.JsonObject sf = o.getAsJsonObject("skill_fonts");
            for (String f : sf.keySet()) builder.addStringData("assets/" + Mmorpg.NS + "/font/" + f + ".json", gson.toJson(providers(withMoves(sf.getAsJsonArray(f)))));
        }
        for (int d : VanillaHud.TEXT_D) {
            builder.addStringData("assets/" + Mmorpg.NS + "/font/hud_t" + d + ".json", gson.toJson(providers(withMoves(lineFont("text.png", rows, d, 4)))));
        }
        for (int d : VanillaHud.NUM_D) {
            builder.addStringData("assets/" + Mmorpg.NS + "/font/hud_n" + d + ".json", gson.toJson(providers(withMoves(lineFont("num.png", numRows, d, numSpace)))));
        }
        if (blank == null) return;
        for (String k : HEART_KINDS) {
            builder.addData("assets/minecraft/textures/gui/sprites/hud/heart/" + k + ".png", blank);
            builder.addData("assets/minecraft/textures/gui/sprites/hud/heart/" + k + "_blinking.png", blank);
        }
        for (String k : BAR_SPRITES) builder.addData("assets/minecraft/textures/gui/sprites/hud/" + k + ".png", blank);
        // 2026-12-04 사용자 "몬스터 잡을때 마크 공속 제한 뜨는거 없앨거임": 바닐라 공격 게이지 (조준점 아래 · 핫바 옆 칼) 그림을 투명으로
        for (String k : ATTACK_INDICATOR_SPRITES) builder.addData("assets/minecraft/textures/gui/sprites/hud/" + k + ".png", blank);
        // 2026-12-04 사용자 "마크 때릴때 어두운 하트 나오는거 없앨거임": 피해 하트 파티클 그림도 투명 (서버도 늘 막음 — AttackMute)
        builder.addData("assets/minecraft/textures/particle/damage.png", blank);
    }

    /** 2026-12-04 바닐라 공격 게이지 그림 (조준점 · 핫바 — 26.3 hud 스프라이트 이름) */
    static final String[] ATTACK_INDICATOR_SPRITES = {"crosshair_attack_indicator_full", "crosshair_attack_indicator_background",
            "crosshair_attack_indicator_progress", "hotbar_attack_indicator_background", "hotbar_attack_indicator_progress"};

    /**
     * 2026-12-03 파티 창 (VanillaPartyHud — tools/party_hud.py): 그림 rpg:gui/party/*.png · 글꼴 rpg:party (party.json 의 제공자 그대로 — 틀 안의 세로 자리는
     * ascent), 글자 글꼴 rpg:party_t&lt;d&gt; · 숫자 글꼴 rpg:party_n&lt;d&gt; (줄 글꼴과 같은 글자판 — 액션바 글자 줄 기준). 셰이더 (shaders/core/text.vsh) 가 틀째
     * 화면 왼쪽 가장자리 가운데로 옮김
     */
    private static void partyFonts(eu.pb4.polymer.resourcepack.api.ResourcePackBuilder builder, Path dir, com.google.gson.JsonArray rows,
                                   com.google.gson.JsonArray numRows, int numSpace, com.google.gson.Gson gson) throws IOException {
        Path meta = dir.resolve("party.json");
        if (!Files.exists(meta)) return;
        try (var files = Files.list(dir)) {
            for (Path png : (Iterable<Path>) files::iterator) {
                String name = png.getFileName().toString();
                if (name.endsWith(".png")) builder.addData("assets/" + Mmorpg.NS + "/textures/gui/party/" + name, Files.readAllBytes(png));
            }
        }
        com.google.gson.JsonObject o = com.google.gson.JsonParser.parseString(Files.readString(meta, StandardCharsets.UTF_8)).getAsJsonObject();
        builder.addStringData("assets/" + Mmorpg.NS + "/font/party.json", gson.toJson(providers(withMoves(o.getAsJsonArray("providers")))));
        for (int d : VanillaPartyHud.TEXT_D) {
            builder.addStringData("assets/" + Mmorpg.NS + "/font/party_t" + d + ".json", gson.toJson(providers(withMoves(lineFont("text.png", rows, d, 4)))));
        }
        for (int d : VanillaPartyHud.NUM_D) {
            builder.addStringData("assets/" + Mmorpg.NS + "/font/party_n" + d + ".json", gson.toJson(providers(withMoves(lineFont("num.png", numRows, d, numSpace)))));
        }
    }

    /** 제공자 목록 맨 앞에 자리 옮김 글자 (U+F801 ~ U+F809 = −1 ~ −256, U+F811 ~ U+F819 = +1 ~ +256 — rpg:gui_space 와 같음) */
    private static com.google.gson.JsonArray withMoves(com.google.gson.JsonArray list) {
        com.google.gson.JsonObject adv = new com.google.gson.JsonObject();
        for (int bit = 0; bit <= 8; bit++) {
            adv.addProperty(String.valueOf((char) ('\uF801' + bit)), -(1 << bit));
            adv.addProperty(String.valueOf((char) ('\uF811' + bit)), 1 << bit);
        }
        com.google.gson.JsonObject sp = new com.google.gson.JsonObject();
        sp.addProperty("type", "space");
        sp.add("advances", adv);
        com.google.gson.JsonArray out = new com.google.gson.JsonArray();
        out.add(sp);
        out.addAll(list);
        return out;
    }

    /**
     * 룬 뽑기 연출 (GachaCinematic — tools/vanilla_gui_cine.py): 그림 rpg:gui/cine/*.png · 글꼴 rpg:cine_* (cine.json 의 fonts — 글꼴마다 세로 자리가
     * 정해진 제공자 목록 그대로)
     */
    private static void cineFonts(eu.pb4.polymer.resourcepack.api.ResourcePackBuilder builder, Path dir, com.google.gson.Gson gson) throws IOException {
        Path meta = dir.resolve("cine.json");
        if (!Files.exists(meta)) return;
        try (var files = Files.list(dir)) {
            for (Path png : (Iterable<Path>) files::iterator) {
                String name = png.getFileName().toString();
                if (name.endsWith(".png")) builder.addData("assets/" + Mmorpg.NS + "/textures/gui/cine/" + name, Files.readAllBytes(png));
            }
        }
        com.google.gson.JsonObject fonts = com.google.gson.JsonParser.parseString(Files.readString(meta, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("fonts");
        for (String f : fonts.keySet()) {
            builder.addStringData("assets/" + Mmorpg.NS + "/font/" + f + ".json", gson.toJson(providers(fonts.getAsJsonArray(f))));
        }
    }

    private static com.google.gson.JsonObject bitmap(String file, com.google.gson.JsonObject files, int height, int ascent) {
        com.google.gson.JsonObject p = new com.google.gson.JsonObject();
        p.addProperty("type", "bitmap");
        p.addProperty("file", Mmorpg.NS + ":gui/" + file + ".png");
        p.addProperty("height", height);
        p.addProperty("ascent", ascent);
        com.google.gson.JsonArray chars = new com.google.gson.JsonArray();
        chars.add(files.getAsJsonObject(file).get("chars").getAsString());
        p.add("chars", chars);
        return p;
    }

    /**
     * 룬 · 뽑기권 그림의 진열용 아이템 (뽑기 창 — VanillaGacha): rpg:vbig/&lt;그림&gt; (2배 · 오른쪽 · 아래 9px — 칸 넷 사이 가운데, 진열판의 큰 그림 —
     * 칸 밖까지 그리게 oversized_in_gui), rpg:vdim/&lt;그림&gt; (어둡게 칠한 것 — 가진 것이 없는 뽑기권 · 닫힌 한정 뽑기).
     * 1배로 자리만 옮긴 그림은 칸 밖이 잘려 그려짐 (CI 42429659728 — oversized 는 크기를 키운 것만) → 반 칸 자리는 쓰지 않음
     */
    private static int bigRunes(eu.pb4.polymer.resourcepack.api.ResourcePackBuilder builder, Path root) {
        Path dir = root.resolve("assets").resolve(Mmorpg.NS).resolve("textures").resolve("item").resolve("rune");
        if (!Files.isDirectory(dir)) return 0;
        int n = 0;
        try (var files = Files.list(dir)) {
            for (Path png : (Iterable<Path>) files::iterator) {
                String name = png.getFileName().toString();
                if (!name.endsWith(".png") || name.startsWith("break_")) continue;
                String id = name.substring(0, name.length() - 4);
                String big = Mmorpg.NS + ":item/vbig/" + id;
                builder.addStringData("assets/" + Mmorpg.NS + "/models/item/vbig/" + id + ".json",
                        "{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\"" + Mmorpg.NS + ":item/rune/" + id + "\"},"
                                + "\"display\":{\"gui\":{\"rotation\":[0,0,0],\"translation\":[9,-9,0],\"scale\":[2,2,2]}}}");
                builder.addStringData("assets/" + Mmorpg.NS + "/items/vbig/" + id + ".json",
                        "{\"model\":{\"type\":\"minecraft:model\",\"model\":\"" + big + "\"},\"oversized_in_gui\":true}");
                builder.addStringData("assets/" + Mmorpg.NS + "/items/vdim/" + id + ".json",
                        "{\"model\":{\"type\":\"minecraft:model\",\"model\":\"" + Mmorpg.NS + ":item/" + id
                                + "\",\"tints\":[{\"type\":\"minecraft:constant\",\"value\":5263440}]}}");
                n++;
            }
        } catch (IOException e) {
            Mmorpg.LOG.warn("[vanilla] 진열용 룬 그림을 팩에 넣지 못함: {}", e.toString());
        }
        return n;
    }

    /** 줄 글꼴 하나: 빈칸 (너비 blank) + 글자판 (칸 12 · 기준선 10 → 칸 위 = 제목 줄 y + 7 − ascent = 3 + d) */
    private static com.google.gson.JsonArray lineFont(String file, com.google.gson.JsonArray rows, int d, int blank) {
        com.google.gson.JsonArray list = new com.google.gson.JsonArray();
        com.google.gson.JsonObject space = new com.google.gson.JsonObject();
        space.addProperty("type", "space");
        com.google.gson.JsonObject one = new com.google.gson.JsonObject();
        one.addProperty(" ", blank);
        space.add("advances", one);
        list.add(space);
        com.google.gson.JsonObject p = new com.google.gson.JsonObject();
        p.addProperty("type", "bitmap");
        p.addProperty("file", Mmorpg.NS + ":gui/" + file);
        p.addProperty("height", 12);
        p.addProperty("ascent", 10 - d);
        p.add("chars", rows);
        list.add(p);
        return list;
    }

    private static com.google.gson.JsonObject providers(com.google.gson.JsonArray list) {
        com.google.gson.JsonObject o = new com.google.gson.JsonObject();
        o.add("providers", list);
        return o;
    }

    private static int spriteModels(eu.pb4.polymer.resourcepack.api.ResourcePackBuilder builder, Path dir, String prefix, boolean locked) {
        if (!Files.isDirectory(dir)) return 0;
        int n = 0;
        try (var files = Files.list(dir)) {
            for (Path png : (Iterable<Path>) files::iterator) {
                String name = png.getFileName().toString();
                if (!name.endsWith(".png")) continue;
                String id = VanillaInput.iconId(name.substring(0, name.length() - 4));
                String model = Mmorpg.NS + ":item/" + prefix + "/" + id;
                byte[] bytes = Files.readAllBytes(png);
                if (pngSide(bytes) > 64) continue; // 창 바탕 (9 칸 늘림 그림 — 아이콘 아님)
                builder.addData("assets/" + Mmorpg.NS + "/textures/item/" + prefix + "/" + id + ".png", bytes);
                builder.addStringData("assets/" + Mmorpg.NS + "/models/item/" + prefix + "/" + id + ".json",
                        "{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\"" + model + "\"}}");
                builder.addStringData("assets/" + Mmorpg.NS + "/items/" + prefix + "/" + id + ".json",
                        "{\"model\":{\"type\":\"minecraft:model\",\"model\":\"" + model + "\"}}");
                if (locked) {
                    builder.addStringData("assets/" + Mmorpg.NS + "/items/" + prefix + "/" + id + "_locked.json",
                            "{\"model\":{\"type\":\"minecraft:model\",\"model\":\"" + model + "\",\"tints\":[{\"type\":\"minecraft:constant\",\"value\":5263440}]}}");
                }
                n++;
            }
        } catch (IOException e) {
            Mmorpg.LOG.warn("[vanilla] {} 그림을 팩에 넣지 못함: {}", prefix, e.toString());
        }
        return n;
    }

    private static final String[] HANDS = {"firstperson_righthand", "firstperson_lefthand", "thirdperson_righthand", "thirdperson_lefthand"};
    private static final String[] FIRST_HANDS = {"firstperson_righthand", "firstperson_lefthand"};
    private static final String[] THIRD_HANDS = {"thirdperson_righthand", "thirdperson_lefthand"};

    /**
     * 2026-11-08 꾸미기 (VanillaCosmetics): RPG 무기 · 투구 아이템 정의를 custom_model_data 글자 (서버가 그 사람의 장식으로 넣음) 로 감쌈 —
     * 무기: 스킨 키면 손 (1 · 3인칭) 에서 스킨 모델 (rpg:item/model/&lt;디자인&gt; — 모드 장식과 같은 모델), 투구: 머리 장식 모델 이름이면 머리 자리 (head —
     * 투구 그림을 뺀 투구를 바닐라가 CustomHeadLayer 로 그림) 에 그 장식 (뼈 모델 묶음 — tools/vanilla_cosmetics.py), "hide" 면 머리 자리 빈 그림.
     * 2026-11-13 무기는 스킨이 없는 계열도 감쌈: "hide" 면 손에서 빈 그림 (드라군 변신 — VanillaCosmetics.hideHands).
     * 다른 자리 (가방 · 핫바 · 땅 · 액자) 와 글자가 없을 때는 그대로. 장식 아이콘의 어두운 것 rpg:vcosdim/&lt;키&gt; (꾸미기 창 — 아직 가지지 않은 것).
     */
    private static void cosmeticItems(eu.pb4.polymer.resourcepack.api.ResourcePackBuilder builder, Path root) {
        Path items = root.resolve("assets").resolve(Mmorpg.NS).resolve("items");
        if (!Files.isDirectory(items)) return;
        com.google.gson.Gson gson = new com.google.gson.GsonBuilder().disableHtmlEscaping().create();
        Map<String, java.util.List<String[]>> byType = new java.util.HashMap<>();
        for (Map.Entry<String, String> e : VanillaCosmetics.skinDesigns().entrySet()) {
            mmorpg.fabric.cosmetic.CosmeticDefs.Def d = mmorpg.fabric.cosmetic.CosmeticDefs.get(e.getKey());
            byType.computeIfAbsent(d.weapon(), k -> new java.util.ArrayList<>()).add(new String[]{e.getKey(), e.getValue()});
        }
        int weapons = 0, helmets = 0;
        for (net.minecraft.world.item.Item item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            net.minecraft.resources.Identifier id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
            if (!Mmorpg.NS.equals(id.getNamespace())) continue;
            Path f = items.resolve(id.getPath() + ".json");
            if (!Files.isRegularFile(f)) continue;
            com.google.gson.JsonArray cases = new com.google.gson.JsonArray();
            com.google.gson.JsonObject def;
            try {
                def = com.google.gson.JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (IOException | RuntimeException e) {
                continue;
            }
            com.google.gson.JsonElement original = def.get("model");
            // 2026-11-18 1인칭 모션 (VanillaFirstPerson): 구운 프레임이 있는 손 모델이면 1인칭 오른손에서 프레임 (스킨 · 숨김 글자와 함께 감쌈) ·
            // 구성 요소 (동작 이름) 가 바뀌어도 손을 내렸다 올리지 않음 (hand_animation_on_swap — 이름을 바꾼 그 틱에 재생)
            boolean fpWrapped = false;
            if (item instanceof mmorpg.fabric.RpgWeaponItem) {
                com.google.gson.JsonElement w = fpWrap(root, id, item, original);
                fpWrapped = w != original;
                original = w;
            }
            if (item instanceof mmorpg.fabric.RpgWeaponItem) {
                String wtype = VanillaCosmetics.weaponType(item);
                java.util.List<String[]> skins = byType.get(wtype);
                // 스킨 손 모델 (1인칭 오른손은 그 스킨 디자인의 프레임 — 구웠으면)
                Map<String, com.google.gson.JsonElement> skinHands = new java.util.HashMap<>();
                if (skins != null) {
                    for (String[] s : skins) {
                        com.google.gson.JsonObject plain = model(Mmorpg.NS + ":item/model/" + s[1]);
                        com.google.gson.JsonObject sel = fpSelect(root, s[1], wtype, plain, null);
                        skinHands.put(s[0], sel == null ? plain : context(new String[]{"firstperson_righthand"}, sel, plain));
                    }
                    for (String[] s : skins) {
                        cases.add(when(s[0], context(HANDS, skinHands.get(s[0]), original)));
                    }
                }
                // 2026-11-13 드라군 변신 (VanillaCosmetics.hideHands — 사람이 용이 된 동안 내 화면): "hide" 면 손 (1 · 3인칭) 에서 빈 그림
                com.google.gson.JsonObject none = new com.google.gson.JsonObject();
                none.addProperty("type", "minecraft:empty");
                cases.add(when("hide", context(HANDS, none, original)));
                // 2026-11-13 뼈 몸 · 내 모션 보기 (VanillaCosmetics.hideOwnHands): "hide3p" 면 3인칭 손에서만 빈 그림 (뼈 몸이 무기를 듦 — 1인칭은 그대로,
                // "hide3p:<스킨>" 이면 1인칭은 그 스킨)
                cases.add(when("hide3p", context(THIRD_HANDS, none, original)));
                if (skins != null) {
                    for (String[] s : skins) {
                        cases.add(when("hide3p:" + s[0], context(THIRD_HANDS, none, context(FIRST_HANDS, skinHands.get(s[0]), original))));
                    }
                }
                weapons++;
            } else if (item instanceof mmorpg.fabric.gear.RpgArmorItem) {
                net.minecraft.world.item.equipment.Equippable eq = item.components().get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
                if (eq == null || eq.slot() != net.minecraft.world.entity.EquipmentSlot.HEAD) continue;
                for (Map.Entry<String, java.util.List<String>> h : VanillaCosmetics.headModels().entrySet()) {
                    com.google.gson.JsonArray parts = new com.google.gson.JsonArray();
                    for (String m : h.getValue()) parts.add(model(m));
                    com.google.gson.JsonObject composite = new com.google.gson.JsonObject();
                    composite.addProperty("type", "minecraft:composite");
                    composite.add("models", parts);
                    cases.add(when(h.getKey(), context(new String[]{"head"}, composite, original)));
                }
                com.google.gson.JsonObject empty = new com.google.gson.JsonObject();
                empty.addProperty("type", "minecraft:empty");
                cases.add(when("hide", context(new String[]{"head"}, empty, original)));
                helmets++;
            } else {
                continue;
            }
            com.google.gson.JsonObject sel = new com.google.gson.JsonObject();
            sel.addProperty("type", "minecraft:select");
            sel.addProperty("property", "minecraft:custom_model_data");
            sel.addProperty("index", 0);
            sel.add("cases", cases);
            sel.add("fallback", original);
            def.add("model", sel);
            if (fpWrapped && VanillaFirstPerson.swapFreeFor(VanillaCosmetics.weaponType(item))) def.addProperty("hand_animation_on_swap", false);
            builder.addStringData("assets/" + Mmorpg.NS + "/items/" + id.getPath() + ".json", gson.toJson(def));
        }
        int dim = 0;
        for (mmorpg.fabric.cosmetic.CosmeticDefs.Def d : mmorpg.fabric.cosmetic.CosmeticDefs.all().values()) {
            builder.addStringData("assets/" + Mmorpg.NS + "/items/vcosdim/" + d.id() + ".json",
                    "{\"model\":{\"type\":\"minecraft:model\",\"model\":\"" + Mmorpg.NS + ":item/cosmetic/" + d.id()
                            + "\",\"tints\":[{\"type\":\"minecraft:constant\",\"value\":5263440}]}}");
            dim++;
        }
        Mmorpg.LOG.info("[vanilla] cosmetics: weapon definitions {}, helmet definitions {}, dim icons {}", weapons, helmets, dim);
        if (FPX_BIG) fpxBig(builder, root);
    }

    /** 실험 Y (2026-12-18): 예전 1인칭 프레임 감싸기를 끄고, 디자인마다 transformation 잎 180 동작 × 19 프레임짜리 정의 하나 (rpg:fpx_big/<n>) — 힙 · 읽는 시간 재기 */
    static final boolean FPX_BIG = true;

    private static void fpxBig(eu.pb4.polymer.resourcepack.api.ResourcePackBuilder builder, Path root) {
        Path dir = root.resolve("assets").resolve(Mmorpg.NS).resolve("models").resolve("item").resolve("model");
        java.util.List<String> designs = new java.util.ArrayList<>();
        try (java.util.stream.Stream<Path> files = Files.list(dir)) {
            for (Path f : (Iterable<Path>) files::iterator) {
                String n = f.getFileName().toString();
                if (n.endsWith(".json")) designs.add(n.substring(0, n.length() - 5));
            }
        } catch (IOException | RuntimeException e) {
            Mmorpg.LOG.warn("[vanilla] fpx big: {}", e.toString());
            return;
        }
        java.util.Collections.sort(designs);
        long chars = 0, leaves = 0, t0 = System.nanoTime();
        java.util.Random rnd = new java.util.Random(7);
        org.joml.Matrix4f mat = new org.joml.Matrix4f();
        for (int d = 0; d < designs.size(); d++) {
            String model = Mmorpg.NS + ":item/model/" + designs.get(d);
            StringBuilder b = new StringBuilder(900_000);
            b.append("{\"hand_animation_on_swap\":false,\"model\":{\"type\":\"minecraft:select\",\"property\":\"minecraft:custom_model_data\",\"index\":1,\"cases\":[");
            for (int m = 0; m < 180; m++) {
                if (m > 0) b.append(',');
                b.append("{\"when\":\"m").append(m).append("\",\"model\":{\"type\":\"minecraft:range_dispatch\",\"property\":\"minecraft:cooldown\",\"entries\":[");
                for (int k = 0; k < 19; k++) {
                    if (k > 0) b.append(',');
                    b.append("{\"threshold\":").append(k == 0 ? "0.0001" : String.format(java.util.Locale.ROOT, "%.4f", k / 19.0));
                    b.append(",\"model\":{\"type\":\"minecraft:model\",\"model\":\"").append(model).append("\",\"transformation\":[");
                    mat.identity().translate(rnd.nextFloat(), rnd.nextFloat(), rnd.nextFloat()).rotateXYZ(rnd.nextFloat(), rnd.nextFloat(), rnd.nextFloat());
                    for (int r = 0; r < 4; r++) {
                        for (int c = 0; c < 4; c++) {
                            if (r + c > 0) b.append(',');
                            float v = mat.get(c, r);
                            if (v == 0F) b.append('0');
                            else if (v == 1F) b.append('1');
                            else b.append(String.format(java.util.Locale.ROOT, "%.4f", v));
                        }
                    }
                    b.append("]}}");
                    leaves++;
                }
                b.append("],\"fallback\":{\"type\":\"minecraft:model\",\"model\":\"").append(model).append("\"}}}");
            }
            b.append("],\"fallback\":{\"type\":\"minecraft:model\",\"model\":\"").append(model).append("\"}}}");
            builder.addStringData("assets/" + Mmorpg.NS + "/items/fpx_big/" + d + ".json", b.toString());
            chars += b.length();
        }
        Mmorpg.LOG.info("[vanilla] fpx big: definitions {} leaves {} chars {} in {} ms", designs.size(), leaves, chars, (System.nanoTime() - t0) / 1_000_000);
    }

    private static com.google.gson.JsonObject model(String id) {
        com.google.gson.JsonObject o = new com.google.gson.JsonObject();
        o.addProperty("type", "minecraft:model");
        o.addProperty("model", id);
        return o;
    }

    /** 구운 1인칭 프레임 파일 이름 (&lt;동작&gt;_&lt;k&gt;.json) */
    private static final java.util.regex.Pattern FRAME = java.util.regex.Pattern.compile("([a-z0-9_]+)_(\\d+)\\.json");

    /**
     * 2026-11-18 1인칭 모션 시범 (VanillaFirstPerson): 무기의 손 모델 (rpg:item/model/&lt;디자인&gt;) 에 구운 프레임
     * (assets/rpg/models/item/fp/&lt;디자인&gt;/&lt;동작&gt;_&lt;k&gt;.json — tools/fp_frames.py) 이 있으면, 1인칭 오른손에서
     * custom_model_data 글자 1번 (동작 이름) → range_dispatch (minecraft:cooldown — 남은 몫 1 → 0 이 프레임 0 → 끝) 로 프레임.
     * 이름이 없으면 그 종류의 첫 연타 동작. 쿨타임이 없으면 (몫 0) 원래 모델. 프레임이 없으면 그대로
     */
    private static com.google.gson.JsonElement fpWrap(Path root, net.minecraft.resources.Identifier id, net.minecraft.world.item.Item item,
            com.google.gson.JsonElement original) {
        String design = handDesign(original);
        if (design == null || FPX_BIG) return original; // 실험 Y: 예전 프레임 감싸기 끔
        com.google.gson.JsonObject sel = fpSelect(root, design, VanillaCosmetics.weaponType(item), original, id);
        return sel == null ? original : context(new String[]{"firstperson_righthand"}, sel, original);
    }

    /**
     * 디자인 하나의 1인칭 프레임 고르기: custom_model_data 글자 1번 (동작 이름) → 그 동작의 프레임 (쿨타임), 이름이 없으면 바탕 동작
     * (VanillaFirstPerson.baseOf — 근접은 첫 연타 동작, 활 bow_basic · 완드 wand_basic). 프레임이 없으면 null. register 면 그 아이템의 구운 동작을 적어 둠
     */
    private static com.google.gson.JsonObject fpSelect(Path root, String design, String type, com.google.gson.JsonElement hand,
            net.minecraft.resources.Identifier register) {
        Path dir = root.resolve("assets").resolve(Mmorpg.NS).resolve("models").resolve("item").resolve("fp").resolve(design);
        if (!Files.isDirectory(dir)) return null;
        Map<String, Integer> motions = new java.util.TreeMap<>();
        try (java.util.stream.Stream<Path> files = Files.list(dir)) {
            for (Path f : (Iterable<Path>) files::iterator) {
                java.util.regex.Matcher m = FRAME.matcher(f.getFileName().toString());
                if (m.matches()) motions.merge(m.group(1), Integer.parseInt(m.group(2)) + 1, Math::max);
            }
        } catch (IOException | RuntimeException e) {
            Mmorpg.LOG.warn("[vanilla] first-person frames {}: {}", design, e.toString());
            return null;
        }
        if (motions.isEmpty()) return null;
        String first = VanillaFirstPerson.baseOf(type);
        if (first == null || !motions.containsKey(first)) {
            first = null;
            for (String m : mmorpg.core.Motions.combo(type)) {
                if (motions.containsKey(m)) {
                    first = m;
                    break;
                }
            }
        }
        if (first == null) first = motions.keySet().iterator().next();
        com.google.gson.JsonArray cases = new com.google.gson.JsonArray();
        for (Map.Entry<String, Integer> e : motions.entrySet()) cases.add(when(e.getKey(), fpRange(design, e.getKey(), e.getValue(), hand)));
        com.google.gson.JsonObject sel = new com.google.gson.JsonObject();
        sel.addProperty("type", "minecraft:select");
        sel.addProperty("property", "minecraft:custom_model_data");
        sel.addProperty("index", 1);
        sel.add("cases", cases);
        sel.add("fallback", fpRange(design, first, motions.get(first), hand));
        if (register != null) VanillaFirstPerson.wrapped(register, motions, first);
        return sel;
    }

    /** 동작 하나의 프레임 n 개: 쿨타임 남은 몫 [j / n, (j + 1) / n) → 프레임 n − 1 − j (처음 몫 1 = 프레임 0), 0 은 원래 모델 */
    private static com.google.gson.JsonObject fpRange(String design, String motion, int n, com.google.gson.JsonElement original) {
        com.google.gson.JsonArray entries = new com.google.gson.JsonArray();
        for (int j = 0; j < n; j++) {
            com.google.gson.JsonObject e = new com.google.gson.JsonObject();
            e.addProperty("threshold", j == 0 ? 0.0001F : (float) j / n);
            e.add("model", model(Mmorpg.NS + ":item/fp/" + design + "/" + motion + "_" + (n - 1 - j)));
            entries.add(e);
        }
        com.google.gson.JsonObject r = new com.google.gson.JsonObject();
        r.addProperty("type", "minecraft:range_dispatch");
        r.addProperty("property", "minecraft:cooldown");
        r.add("entries", entries);
        r.add("fallback", original.deepCopy());
        return r;
    }

    /** 무기 아이템 정의의 손 모델 디자인 (rpg:item/model/&lt;디자인&gt; — select 의 fallback 또는 모델 하나), 없으면 null */
    private static String handDesign(com.google.gson.JsonElement def) {
        if (def == null || !def.isJsonObject()) return null;
        com.google.gson.JsonObject o = def.getAsJsonObject();
        com.google.gson.JsonElement target = o.has("fallback") ? o.get("fallback") : o;
        if (!target.isJsonObject() || !target.getAsJsonObject().has("model") || !target.getAsJsonObject().get("model").isJsonPrimitive()) return null;
        String m = target.getAsJsonObject().get("model").getAsString();
        String pre = Mmorpg.NS + ":item/model/";
        return m.startsWith(pre) ? m.substring(pre.length()) : null;
    }

    /** select 의 경우 하나 (when = 글자) */
    private static com.google.gson.JsonObject when(String value, com.google.gson.JsonElement model) {
        com.google.gson.JsonObject o = new com.google.gson.JsonObject();
        o.addProperty("when", value);
        o.add("model", model);
        return o;
    }

    /** 그 자리 (display_context) 들에서만 model, 나머지는 fallback */
    private static com.google.gson.JsonObject context(String[] contexts, com.google.gson.JsonElement model, com.google.gson.JsonElement fallback) {
        com.google.gson.JsonArray w = new com.google.gson.JsonArray();
        for (String c : contexts) w.add(c);
        com.google.gson.JsonObject one = new com.google.gson.JsonObject();
        one.add("when", w);
        one.add("model", model);
        com.google.gson.JsonArray cases = new com.google.gson.JsonArray();
        cases.add(one);
        com.google.gson.JsonObject o = new com.google.gson.JsonObject();
        o.addProperty("type", "minecraft:select");
        o.addProperty("property", "minecraft:display_context");
        o.add("cases", cases);
        o.add("fallback", fallback.deepCopy());
        return o;
    }

    /** PNG 의 긴 변 (IHDR 너비 · 높이, 읽지 못하면 0) */
    private static int pngSide(byte[] b) {
        if (b.length < 24) return 0;
        int w = ((b[16] & 0xFF) << 24) | ((b[17] & 0xFF) << 16) | ((b[18] & 0xFF) << 8) | (b[19] & 0xFF);
        int h = ((b[20] & 0xFF) << 24) | ((b[21] & 0xFF) << 16) | ((b[22] & 0xFF) << 8) | (b[23] & 0xFF);
        return Math.max(w, h);
    }

    private static void autoHostDefault(boolean enabled) {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("polymer").resolve("auto-host.json");
        if (Files.exists(file)) return;
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, "{\n  \"enabled\": " + enabled + ",\n  \"required\": true\n}\n", StandardCharsets.UTF_8);
            Mmorpg.LOG.info("[vanilla] 리소스 팩 자동 전송 {} ({})", enabled ? "켬" : "끔", file);
        } catch (IOException e) {
            Mmorpg.LOG.warn("[vanilla] {} 를 쓰지 못함: {}", file, e.toString());
        }
    }
}
