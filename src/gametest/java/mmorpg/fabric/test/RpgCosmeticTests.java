package mmorpg.fabric.test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import mmorpg.core.Economy;
import mmorpg.core.Json;
import mmorpg.core.Weapons;
import mmorpg.fabric.Props;
import mmorpg.fabric.RpgNet;
import mmorpg.fabric.cosmetic.CosmeticDefs;
import mmorpg.fabric.cosmetic.Cosmetics;
import mmorpg.fabric.cosmetic.Look;
import mmorpg.fabric.economy.EconomyItems;
import mmorpg.fabric.economy.Wallet;
import mmorpg.fabric.ui.Inv;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * 0.13.0 게임 시험 (서버) — 장식: 목록 (칸 · 무기 종류 · 모델 · 아이콘 · 무기 스킨 모델 파일), 사기 (골드 — 0.21.0 · 이미 가짐 · 모자람 · 바로 입음),
 * 입기 · 벗기 (가진 것만 · 무기 종류마다 하나), 기록 (플레이어 속성 JSON · 모르는 키는 뺌 — 2026-11-11 갑옷 스킨 · 숨기기를 뺀 뒤 예전 기록),
 * 운영자 (지급 · 회수 — 입은 것 벗김 · 초기화), 스탯 창 단추 (cosmetic), 명령어 (/장식 · /cosmetic).
 */
public final class RpgCosmeticTests {
    static final String ENV = "mmorpg:cosmetic";

    /** 0.21.0 장식은 골드: 지갑에 절반 · 가방의 금화로 나머지 (둘 다 쓰는지) */
    static ServerPlayer player(GameTestHelper h, int gold) {
        ServerPlayer sp = RpgGearTests.player(h);
        Cosmetics.reset(sp);
        sp.getInventory().clearContent();
        Wallet.set(sp, Economy.Kind.GOLD, gold / 2);
        for (int left = gold - gold / 2; left > 0; left -= 64) sp.getInventory().add(new ItemStack(EconomyItems.GOLD_COIN, Math.min(64, left)));
        return sp;
    }

    /** 가진 골드 (지갑 + 가방의 금화) */
    static int gold(ServerPlayer sp) {
        return (int) Wallet.total(sp, Economy.Kind.GOLD);
    }

    @GameTest(environment = ENV, maxTicks = 20)
    public void cosmeticDefs(GameTestHelper h) {
        Map<String, CosmeticDefs.Def> all = CosmeticDefs.all();
        h.assertTrue(all.size() >= 30, "items " + all.size());
        h.assertTrue(CosmeticDefs.slots().keySet().equals(Set.copyOf(CosmeticDefs.SLOTS)), "slots " + CosmeticDefs.slots().keySet());
        // 2026-11-11 사용자 "없애 갑옷 스킨과 모드 창의 숨기기 없애고": 갑옷 칸 (갑옷 스킨) 없음
        h.assertTrue(CosmeticDefs.SLOTS.equals(List.of("weapon", "head", "back", "aura", "title")), "slots without armor " + CosmeticDefs.SLOTS);
        for (String s : CosmeticDefs.SLOTS) h.assertTrue(!CosmeticDefs.of(s, null).isEmpty(), "samples in slot " + s);
        for (String id : List.of("paladin_chest", "frost_dragon_helmet")) h.assertTrue(CosmeticDefs.get(id) == null && !res("/assets/rpg/items/cosmetic_" + id + ".json"),
                "armor skin removed " + id);
        for (String type : Weapons.allTypes()) h.assertTrue(!CosmeticDefs.of("weapon", type).isEmpty(), "weapon skin sample for " + type);
        // 요정의 날개 (0.14.2): 반투명 · 반짝이는 가루 · 빛 그림
        CosmeticDefs.Def fairy = CosmeticDefs.get("fairy_wings");
        h.assertTrue(fairy != null && "back".equals(fairy.slot()) && fairy.translucent() && fairy.dust() != null && fairy.dust().rate() > 0
                && !fairy.dust().colors().isEmpty(), "fairy wings def " + fairy);
        h.assertTrue(!CosmeticDefs.get("angel_wings").translucent() && CosmeticDefs.get("angel_wings").dust() == null, "other wings unchanged");
        Map<String, Object> fm = Json.parseObject(text("/assets/mmorpg/cosmetic/fairy_wings.json"));
        h.assertTrue(Boolean.TRUE.equals(fm.get("translucent")) && fm.get("emissive") != null && res("/assets/mmorpg/textures/entity/cosmetic/fairy_wings.glow.png"),
                "fairy model translucent + glow " + fm.keySet());
        h.assertTrue(res("/assets/mmorpg/textures/particle/fx/twinkle.png") && text("/assets/mmorpg/particles/fx.json").contains("mmorpg:fx/twinkle"), "twinkle particle");
        // 0.15.0: 머리 4 · 등 3 · 오라 4 · 칭호 6 더함, 불사조 날개는 불티 (ember) · 꽃잎 · 하트 파티클 그림
        for (String id : List.of("cat_ears", "devil_horns", "flower_crown", "ice_crown", "phoenix_wings", "frost_wings", "royal_cape", "sakura_aura", "storm_aura",
                "heart_aura", "shadow_aura", "title_fairy_friend", "title_rune_collector", "title_frost_lord", "title_storm_knight", "title_light_guardian", "title_dark_lord")) {
            h.assertTrue(CosmeticDefs.get(id) != null, "0.15.0 item " + id);
        }
        h.assertTrue("ember".equals(CosmeticDefs.get("phoenix_wings").dust().style()) && "sparkle".equals(CosmeticDefs.get("frost_wings").dust().style()),
                "dust styles");
        h.assertTrue(CosmeticDefs.get("ice_crown").translucent() && CosmeticDefs.get("frost_wings").translucent(), "ice crown · frost wings translucent");
        for (String fx : List.of("petal", "heart")) {
            h.assertTrue(res("/assets/mmorpg/textures/particle/fx/" + fx + ".png") && text("/assets/mmorpg/particles/fx.json").contains("mmorpg:fx/" + fx), fx + " particle");
        }
        for (CosmeticDefs.Def d : all.values()) {
            // 2026-12-27 도감 · 전설 물고기 보상 장식은 값 없음 (사지 못함 — CosmeticDefs.rewardOf)
            h.assertTrue((d.price() > 0 || CosmeticDefs.rewardOf(d.id()) != null) && !d.name().isEmpty(), "price/name " + d.id());
            h.assertTrue(res("/assets/rpg/items/cosmetic_" + d.id() + ".json"), "icon item definition " + d.id());
            h.assertTrue(res("/assets/rpg/textures/item/cosmetic/" + d.id() + ".png"), "icon texture " + d.id());
            switch (d.slot()) {
                case "weapon" -> {
                    h.assertTrue(Weapons.allTypes().contains(d.weapon()), "weapon type " + d.id() + " " + d.weapon());
                    h.assertTrue(d.design() != null && d.design().startsWith(designPrefix(d.weapon())), "design name " + d.design());
                    h.assertTrue(res("/assets/rpg/models/item/model/" + d.design() + ".json"), "skin model " + d.design());
                }
                case "aura" -> h.assertTrue(d.aura() != null && Set.of("embers", "orbit", "frost", "petals", "lightning", "hearts", "shadow").contains(d.aura().kind())
                        && !d.aura().colors().isEmpty(), "aura " + d.id());
                case "title" -> h.assertTrue(d.title() != null && !d.title().isEmpty(), "title " + d.id());
                default -> {
                    h.assertTrue(d.model() != null && res("/assets/mmorpg/cosmetic/" + d.model() + ".json"), "model " + d.id() + " " + d.model());
                    Map<String, Object> m = Json.parseObject(text("/assets/mmorpg/cosmetic/" + d.model() + ".json"));
                    String tex = String.valueOf(m.get("texture"));
                    h.assertTrue(tex.startsWith("mmorpg:") && res("/assets/mmorpg/" + tex.substring(7)), "texture " + tex);
                    h.assertTrue(m.get("parts") instanceof Map<?, ?> parts && !parts.isEmpty(), "parts " + d.model());
                }
            }
        }
        h.succeed();
    }

    /**
     * 2026-12-29 2차 직업 무기 스킨 (사용자 "각 2차 직업에 컨셉에 맞게 무기 스킨을 만들어주자"): 켜진 2차 직업마다 하나 (skin_&lt;직업&gt;) — 그 직업의 무기 종류 · 모양부터 새로 그린
     * 모델 · 움직이는 그림 · 손 자세 · 1인칭 프레임 디자인, 살 수 없음 (무한의 탑 보상). 숨긴 직업 (마검사 줄 …) 의 것은 없음
     */
    @GameTest(environment = ENV, maxTicks = 20)
    public void jobWeaponSkins(GameTestHelper h) {
        int n = 0;
        Set<String> names = new java.util.HashSet<>();
        for (mmorpg.core.Jobs.Job j : mmorpg.core.Jobs.all()) h.assertTrue(CosmeticDefs.get("skin_" + j.id()) == null, "no skin for a first-tier job " + j.id());
        for (mmorpg.core.Jobs.Job j : mmorpg.core.Jobs.allAdvanced()) {
            CosmeticDefs.Def d = CosmeticDefs.get("skin_" + j.id());
            if (mmorpg.core.Jobs.hidden(j.id())) {
                h.assertTrue(d == null, "no skin for " + j.id());
                continue;
            }
            n++;
            h.assertTrue(d != null && "weapon".equals(d.slot()) && d.weapon().equals(j.weapons().get(0)), "job skin " + j.id() + " " + d);
            h.assertTrue(d.design().equals(designPrefix(d.weapon()) + "skin_" + j.id()) && names.add(d.name()), "design · name " + d.design() + " " + d.name());
            h.assertTrue(d.price() == 0 && CosmeticDefs.rewardOf(d.id()) != null && CosmeticDefs.rewardOf(d.id()).contains(j.name()), "reward only " + d.id());
            Map<String, Object> m = Json.parseObject(text("/assets/rpg/models/item/model/" + d.design() + ".json"));
            h.assertTrue(m.get("elements") instanceof List<?> els && els.size() >= 40 && els.size() <= 420, "own shape " + d.design());
            h.assertTrue(m.get("display") instanceof Map<?, ?> disp && disp.containsKey("firstperson_righthand") && disp.containsKey("thirdperson_righthand"), "hand pose " + d.design());
            h.assertTrue(res("/assets/rpg/textures/item/model/" + d.design() + ".png.mcmeta"), "moving light " + d.design());
        }
        h.assertTrue(n == 16, "16 job skins " + n); // 2027-01-02 정령술사 줄 둘
        ServerPlayer sp = player(h, 50);
        h.assertTrue(Cosmetics.buy(sp, "skin_saint") != null && !Cosmetics.owns(sp, "skin_saint"), "cannot buy a job skin");
        h.assertTrue(Cosmetics.give(sp, "skin_saint") && Cosmetics.equip(sp, "skin_saint") == null && "skin_saint".equals(Cosmetics.look(sp).weaponSkin("sword")),
                "worn on every weapon " + Cosmetics.look(sp));
        RpgGearTests.done(h, sp);
    }

    /**
     * 2026-12-29 컨셉 무기의 손 모델 (사용자 "무기 디자인 새로 하나 씩 뽑자"): 컨셉 × 종류마다 모델 · 그림이 있고, 모양부터 새로 그린 것 (레바테인 · 심해 …) 은 손 자세를 갖고
     * 면 수가 정해 둔 수 안 (모드 없는 클라이언트의 힙 = 1인칭 프레임 잎 × 면 수 — claude/first-person-frames.md), 움직이는 그림 (_a) 에는 .mcmeta
     */
    @GameTest(environment = ENV, maxTicks = 20)
    public void conceptWeaponDesigns(GameTestHelper h) {
        Set<String> own = new java.util.TreeSet<>();
        for (mmorpg.core.WeaponConcepts.Concept c : mmorpg.core.WeaponConcepts.all()) {
            for (String type : mmorpg.core.WeaponConcepts.types(c)) {
                String design = type + "_c_" + c.key();
                Map<String, Object> m = Json.parseObject(text("/assets/rpg/models/item/model/" + design + ".json"));
                h.assertTrue(m.get("textures") instanceof Map<?, ?> tex && tex.containsKey("0"), "hand model " + design);
                for (Object t : ((Map<?, ?>) m.get("textures")).values()) {
                    String path = "/assets/rpg/textures/" + String.valueOf(t).replace("rpg:", "") + ".png";
                    h.assertTrue(res(path), "texture " + path);
                    if (path.endsWith("_a.png")) h.assertTrue(res(path + ".mcmeta"), "moving texture " + path);
                }
                if (!(m.get("elements") instanceof List<?> els)) continue;
                own.add(c.key());
                int faces = 0;
                for (Object e : els) faces += ((Map<?, ?>) ((Map<?, ?>) e).get("faces")).size();
                h.assertTrue(faces >= 40 && faces <= ("laevateinn".equals(c.key()) ? 700 : "mistilteinn".equals(c.key()) ? 600 : 420), "face budget " + design + " " + faces);
                h.assertTrue(m.get("display") instanceof Map<?, ?> disp && disp.containsKey("firstperson_righthand") && disp.containsKey("thirdperson_righthand"), "hand pose " + design);
            }
        }
        h.assertTrue(own.containsAll(List.of("laevateinn", "abyss", "worldtree", "starsteel", "rune", "gold",
                "bluesteel", "scorpion", "tide", "thunder", "frost", "snowflake", "flame", "void",
                "trainee", "iron", "field", "redsand", "coral", "bamboo", "steel", "wolfbone", "ice", "volcanic", "lava", "riftstone", "voidstone", "granite", "mistilteinn")), "own designs " + own);
        h.succeed();
    }

    /** 무기 종류 → 디자인 이름 앞 (완드 = staff — 무기 디자인 이름과 같게: 1인칭 세워 들기 · 아이콘 방향이 이름으로 정해짐) */
    static String designPrefix(String type) {
        return ("wand".equals(type) ? "staff" : type) + "_";
    }

    static boolean res(String path) {
        return RpgCosmeticTests.class.getResource(path) != null;
    }

    static String text(String path) {
        try (var in = RpgCosmeticTests.class.getResourceAsStream(path)) {
            return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException | NullPointerException e) {
            return "{}";
        }
    }

    @GameTest(environment = ENV, maxTicks = 20)
    public void buyAndEquip(GameTestHelper h) {
        ServerPlayer sp = player(h, 50);
        CosmeticDefs.Def crown = CosmeticDefs.get("crown");
        h.assertTrue(gold(sp) == 50, "start money " + gold(sp));
        h.assertTrue(Cosmetics.equip(sp, "crown") != null, "cannot equip before buying");
        h.assertTrue(Cosmetics.buy(sp, "crown") == null, "buy crown");
        h.assertTrue(gold(sp) == 50 - crown.price(), "paid " + gold(sp));
        h.assertTrue(Cosmetics.owns(sp, "crown") && "crown".equals(Cosmetics.look(sp).get("head")), "owned + worn " + Cosmetics.look(sp));
        h.assertTrue(Cosmetics.buy(sp, "crown") != null && gold(sp) == 50 - crown.price(), "buying twice refused, no charge");
        // 모자라면 사지 못하고 그대로
        int before = gold(sp);
        h.assertTrue(CosmeticDefs.get("angel_wings").price() > before, "wings cost more than left");
        h.assertTrue(Cosmetics.buy(sp, "angel_wings") != null && gold(sp) == before && !Cosmetics.owns(sp, "angel_wings"), "not enough money");
        // 무기 스킨: 2026-12-23 사용자 "스킨을 어떤 무기라도 하나를 끼우면 그 스킨이 모든 무기에 적용" — 하나만 (마지막에 낀 것이 모든 종류에)
        Cosmetics.give(sp, "sakura_sword");
        Cosmetics.give(sp, "frost_bow");
        h.assertTrue(Cosmetics.equip(sp, "sakura_sword") == null && Cosmetics.equip(sp, "frost_bow") == null, "equip skins");
        Look l = Cosmetics.look(sp);
        h.assertTrue("frost_bow".equals(l.weaponSkin("sword")) && "frost_bow".equals(l.weaponSkin("bow")) && "frost_bow".equals(l.weaponSkin("axe"))
                && l.weapon().size() == 1, "one skin for every weapon " + l);
        h.assertTrue(Cosmetics.clear(sp, "weapon", "sword") == null && Cosmetics.look(sp).weaponSkin("sword") == null
                && Cosmetics.look(sp).weaponSkin("bow") == null, "clear the weapon skin (every type)");
        Cosmetics.equip(sp, "sakura_sword");
        h.assertTrue(Cosmetics.clear(sp, "weapon", null) == null && Cosmetics.look(sp).weapon().isEmpty(), "clear weapon without type = all types");
        // 벗기 · 다시 입기
        h.assertTrue(Cosmetics.clear(sp, "head", null) == null && Cosmetics.look(sp).get("head") == null, "clear head");
        h.assertTrue(Cosmetics.equip(sp, "crown") == null && "crown".equals(Cosmetics.look(sp).get("head")), "equip again (free)");
        h.assertTrue(gold(sp) == before, "equip/clear cost nothing");
        RpgGearTests.done(h, sp);
    }

    /** 2026-11-11 갑옷 숨기기 · 갑옷 스킨을 뺌: 예전 일 (hide · hide_all · show_all) 은 모르는 일, 갑옷 칸 · 숨김 · 산 갑옷 스킨 기록은 읽을 때 버림 */
    @GameTest(environment = ENV, maxTicks = 20)
    public void armorSkinsRemoved(GameTestHelper h) {
        ServerPlayer sp = player(h, 0);
        Props.set(sp, Cosmetics.DATA, "{\"owned\":[\"halo\",\"paladin_chest\"],\"look\":{\"head\":\"halo\",\"chest\":\"paladin_chest\",\"helmet\":\"hide\","
                + "\"boots\":\"hide\"}}");
        Cosmetics.State s = Cosmetics.state(sp);
        h.assertTrue(s.owned().equals(Set.of("halo")), "old armor skin dropped from owned " + s.owned());
        h.assertTrue("halo".equals(s.look().get("head")) && s.look().slots().keySet().equals(Set.of("head")), "old armor slots dropped " + s.look());
        for (String a : List.of("hide", "hide_all", "show_all")) {
            Cosmetics.action(sp, a, "helmet", "");
            h.assertTrue(Cosmetics.look(sp).slots().keySet().equals(Set.of("head")), a + " does nothing " + Cosmetics.look(sp));
        }
        h.assertTrue(Cosmetics.clear(sp, "chest", null) != null, "armor slot unknown");
        RpgGearTests.done(h, sp);
    }

    @GameTest(environment = ENV, maxTicks = 20)
    public void recordAndSanitize(GameTestHelper h) {
        ServerPlayer sp = player(h, 0);
        Cosmetics.give(sp, "halo");
        Cosmetics.equip(sp, "halo");
        Map<String, Object> m = Json.parseObject(Props.get(sp, Cosmetics.DATA));
        h.assertTrue(m.get("owned") instanceof java.util.List<?> o && o.contains("halo"), "record owned " + m);
        h.assertTrue(m.get("look") instanceof Map<?, ?> lm && "halo".equals(lm.get("head")), "record look " + m);
        // 잘못된 기록: 모르는 키 · 다른 칸의 키 · 가지지 않은 것 · 예전 hide · 예전 갑옷 칸 · 무기 종류가 다른 스킨 → 뺌
        Props.set(sp, Cosmetics.DATA, "{\"owned\":[\"halo\",\"nope\",\"crown\",\"sakura_sword\"],\"look\":{\"head\":\"crown\",\"back\":\"halo\","
                + "\"aura\":\"hide\",\"title\":\"title_hero\",\"legs\":\"hide\",\"weapon\":{\"bow\":\"sakura_sword\",\"sword\":\"sakura_sword\"}}}");
        Cosmetics.State s = Cosmetics.state(sp);
        h.assertTrue(s.owned().equals(Set.of("halo", "crown", "sakura_sword")), "unknown owned dropped " + s.owned());
        Look l = s.look();
        h.assertTrue("crown".equals(l.get("head")) && l.get("back") == null && l.get("aura") == null && l.get("title") == null && l.get("legs") == null,
                "sanitized slots " + l);
        h.assertTrue("sakura_sword".equals(l.weaponSkin("sword")) && "sakura_sword".equals(l.weaponSkin("bow")) && l.weapon().size() == 1,
                "sanitized weapon (one entry — every type, 2026-12-23) " + l);
        Props.set(sp, Cosmetics.DATA, "not json");
        h.assertTrue(Cosmetics.state(sp).owned().isEmpty() && Cosmetics.look(sp).isEmpty(), "broken record = empty");
        // Look JSON 왕복
        Look round = Look.parse(new Look(Map.of("axe", "lava_axe"), Map.of("head", "crown", "back", "angel_wings")).json());
        h.assertTrue("lava_axe".equals(round.weaponSkin("axe")) && "crown".equals(round.get("head")) && "angel_wings".equals(round.get("back")),
                "json round trip " + round);
        RpgGearTests.done(h, sp);
    }

    /**
     * 2026-12-27 내 화면 사본의 표시 (사용자 "꾸미기 날개나 워록 날개 왕관이 3인칭으로 봤을때 안 보임 — 다른 사람은 보이는데 본인이 안 보임"): SelfRig.markPixel 이 보이는
     * 칸마다 item.fsh 의 rpgSelfNear 표시를 닮 (불투명 → 알파 254 · 반투명 → 알파 아래 세 비트 001 · RGB 아래 세 비트 011 · 100 · 101) · 색은 5 · 알파는 4 안으로만 바뀜 ·
     * 투명한 칸은 그대로. 몸에 붙는 스킬 효과의 모델 목록 (피의 날개 · 피의 왕관 조각 — 팩에 사본을 만듦)
     */
    @GameTest(environment = ENV, maxTicks = 20)
    public void selfMarks(GameTestHelper h) {
        int[] alphas = {1, 2, 4, 5, 9, 60, 128, 200, 249, 250, 251, 252, 253, 254, 255};
        int[] chans = {0, 1, 3, 4, 7, 8, 100, 127, 128, 200, 251, 252, 253, 254, 255};
        for (int a : alphas) {
            for (int r : chans) {
                for (int g : chans) {
                    int b = (r * 7 + g) & 255;
                    int c = a << 24 | r << 16 | g << 8 | b;
                    int m = mmorpg.fabric.vanilla.SelfRig.markPixel(c);
                    int ma = m >>> 24;
                    int mr = m >> 16 & 255;
                    int mg = m >> 8 & 255;
                    int mb = m & 255;
                    boolean alphaMark = ma == 254 || (ma < 254 && (ma & 7) == 1);
                    h.assertTrue(alphaMark && (mr & 7) == 3 && (mg & 7) == 4 && (mb & 7) == 5, "marked " + Integer.toHexString(c) + " -> " + Integer.toHexString(m));
                    h.assertTrue(mmorpg.fabric.vanilla.SelfRig.isMarked(m), "isMarked " + Integer.toHexString(m));
                    // 가장 가까운 값 — 끝 (0 · 255 곁) 에서만 5 (예: 파랑 0 → 5)
                    h.assertTrue(ma > 0 && Math.abs(ma - a) <= 4 && Math.abs(mr - r) <= 5 && Math.abs(mg - g) <= 5 && Math.abs(mb - b) <= 5,
                            "close " + Integer.toHexString(c) + " -> " + Integer.toHexString(m));
                }
            }
        }
        h.assertTrue(mmorpg.fabric.vanilla.SelfRig.markPixel(0x00123456) == 0x00123456, "transparent texel untouched");
        // 표시가 아닌 칸: 알파 255 · 알파 0 · 알파 아래 비트 다름 · 색 비트 하나 다름
        for (int c : new int[] {0xFF0B0C0D, 0x000B0C0D, 0x800B0C0D, 0xFE0B0C0C, 0xF90A0C0D}) {
            h.assertTrue(!mmorpg.fabric.vanilla.SelfRig.isMarked(c), "not marked " + Integer.toHexString(c));
        }
        h.assertTrue(mmorpg.fabric.vanilla.SelfRig.isMarked(0xFE0B0C0D) && mmorpg.fabric.vanilla.SelfRig.isMarked(0x810B0C0D), "marked samples");
        Set<String> worn = mmorpg.fabric.vfx.Vfx.wornModels();
        h.assertTrue(worn.contains("rpg:vfx/blood_wing") && worn.stream().anyMatch(x -> x.startsWith("rpg:vfx/shard_crown")), "worn models " + worn);
        h.succeed();
    }

    /**
     * 2026-12-27 우리 아이템 그림에 우연히 내 화면 표시와 같은 칸이 없음: 있으면 손에 든 아이템 (1인칭 — 카메라 3.2칸 안) 에서 그 칸이 빠져 보임 (리소스 팩 셰이더
     * item.fsh 가 버림). 실패하면 python3 tools/self_mark_guard.py 로 고침 (그 칸의 파랑을 하나 내림)
     */
    @GameTest(environment = ENV, maxTicks = 20)
    public void noAccidentalSelfMarks(GameTestHelper h) {
        List<String> bad = new java.util.ArrayList<>();
        int files = 0;
        var mod = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer(mmorpg.fabric.Mmorpg.MOD_ID).orElseThrow();
        for (java.nio.file.Path root : mod.getRootPaths()) {
            for (String sub : new String[] {"assets/rpg/textures/item", "assets/rpg/textures/block"}) {
                java.nio.file.Path dir = root.resolve(sub);
                if (!java.nio.file.Files.isDirectory(dir)) continue;
                List<java.nio.file.Path> pngs;
                try (java.util.stream.Stream<java.nio.file.Path> st = java.nio.file.Files.walk(dir)) {
                    pngs = st.filter(x -> x.toString().endsWith(".png") && !x.toString().contains("/self/")).toList();
                } catch (java.io.IOException e) {
                    h.assertTrue(false, "list " + dir + ": " + e);
                    return;
                }
                for (java.nio.file.Path p : pngs) {
                    java.awt.image.BufferedImage img;
                    try (java.io.InputStream in = java.nio.file.Files.newInputStream(p)) {
                        img = javax.imageio.ImageIO.read(in);
                    } catch (java.io.IOException e) {
                        h.assertTrue(false, "read " + p + ": " + e);
                        return;
                    }
                    if (img == null) continue;
                    files++;
                    int n = 0;
                    for (int y = 0; y < img.getHeight(); y++) {
                        for (int x = 0; x < img.getWidth(); x++) if (mmorpg.fabric.vanilla.SelfRig.isMarked(img.getRGB(x, y))) n++;
                    }
                    if (n > 0) bad.add(dir.relativize(p) + " " + n);
                }
            }
        }
        h.assertTrue(files > 1000, "item textures read " + files);
        h.assertTrue(bad.isEmpty(), "accidental self marks (python3 tools/self_mark_guard.py): " + bad);
        h.succeed();
    }

    /**
     * 2026-12-30 모드 없는 클라이언트의 아이템 그림 모음 (items 판) 이 8192 × 4096 안에 남는지. 넘치면 판이 두 배 (그림 메모리 134 → 268 MB) 가 됨.
     * 우리 그림 (움직이는 그림은 한 장) + 내 화면 사본 (SelfRig — 손 모델 · 장식) + 바닐라 아이템 그림 (16 칸 1300 장쯤) 을 바닐라와 같은 방법 (AtlasRoom) 으로 채워 봄 —
     * 넓이만으로는 모름 (무기 그림이 많으면 80% 에서도 넘침). 실패하면: python3 tools/tex_compact.py (몹 · 이펙트 그림을 쓰는 칸만 모음), 그다음 빈자리가 큰 그림부터
     */
    @GameTest(environment = ENV, maxTicks = 20)
    public void itemAtlasRoom(GameTestHelper h) {
        List<int[]> sizes = new java.util.ArrayList<>();
        for (int i = 0; i < 1300; i++) sizes.add(new int[]{16, 16});
        for (int i = 0; i < 18; i++) sizes.add(new int[]{64, 64});
        long texels = 0;
        int files = 0;
        var mod = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer(mmorpg.fabric.Mmorpg.MOD_ID).orElseThrow();
        for (java.nio.file.Path root : mod.getRootPaths()) {
            java.nio.file.Path dir = root.resolve("assets/rpg/textures/item");
            if (!java.nio.file.Files.isDirectory(dir)) continue;
            List<java.nio.file.Path> pngs;
            try (java.util.stream.Stream<java.nio.file.Path> st = java.nio.file.Files.walk(dir)) {
                pngs = st.filter(x -> x.toString().endsWith(".png")).toList();
            } catch (java.io.IOException e) {
                h.assertTrue(false, "list " + dir + ": " + e);
                return;
            }
            for (java.nio.file.Path p : pngs) {
                int[] size;
                try (java.io.DataInputStream in = new java.io.DataInputStream(java.nio.file.Files.newInputStream(p))) {
                    in.skipNBytes(16);  // PNG 머리 8 + IHDR 길이 · 이름 8
                    int w = in.readInt(), hh = in.readInt();
                    java.nio.file.Path meta = p.resolveSibling(p.getFileName() + ".mcmeta");
                    if (java.nio.file.Files.exists(meta)) {  // 움직이는 그림: 한 장만 판에 들어감
                        Map<String, Object> m = Json.parseObject(java.nio.file.Files.readString(meta));
                        if (m.get("animation") instanceof Map<?, ?> a) {
                            int fw = a.get("width") instanceof Number n ? n.intValue() : 0, fh = a.get("height") instanceof Number n ? n.intValue() : 0;
                            if (fw == 0 && fh == 0) fw = fh = Math.min(w, hh);
                            w = fw == 0 ? w : fw;
                            hh = fh == 0 ? hh : fh;
                        }
                    }
                    size = new int[]{w, hh};
                } catch (java.io.IOException e) {
                    h.assertTrue(false, "read " + p + ": " + e);
                    return;
                }
                files++;
                String rel = dir.relativize(p).toString().replace('\\', '/');
                sizes.add(size);
                if (rel.startsWith("model/") || rel.startsWith("vcos/")) sizes.add(size);
            }
        }
        for (int[] z : sizes) texels += (long) z[0] * z[1];
        h.assertTrue(files > 1000, "item textures " + files);
        int[] board = AtlasRoom.stitch(sizes);
        h.assertTrue((long) board[0] * board[1] <= 8192L * 4096L,
                "item atlas " + board[0] + " x " + board[1] + " (" + texels / 1000 + "k texels, " + files + " textures) - run tools/tex_compact.py");
        h.succeed();
    }

    /** 바닐라 Stitcher 흉내: 높은 그림부터 빈자리에 넣고, 안 들어가면 판을 2의 거듭제곱으로 넓힘 (tools 쪽 셈과 같은 판 크기가 나오는 것을 진짜 클라이언트 기록 "Created: 8192x4096" 과 견줌) */
    static final class AtlasRoom {
        final int x, y, w, h;
        boolean full;
        List<AtlasRoom> subs;

        AtlasRoom(int x, int y, int w, int h) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        boolean add(int a, int b) {
            if (full || a > w || b > h) return false;
            if (a == w && b == h && subs == null) return full = true;
            if (subs == null) {
                subs = new java.util.ArrayList<>(3);
                subs.add(new AtlasRoom(x, y, a, b));
                int right = w - a, down = h - b;
                if (right > 0 && down > 0) {
                    if (Math.max(h, right) >= Math.max(w, down)) {
                        subs.add(new AtlasRoom(x, y + b, a, down));
                        subs.add(new AtlasRoom(x + a, y, right, h));
                    } else {
                        subs.add(new AtlasRoom(x + a, y, right, b));
                        subs.add(new AtlasRoom(x, y + b, w, down));
                    }
                } else if (right == 0) subs.add(new AtlasRoom(x, y + b, a, down));
                else subs.add(new AtlasRoom(x + a, y, right, b));
            }
            for (AtlasRoom r : subs) if (r.add(a, b)) return true;
            return false;
        }

        static int[] stitch(List<int[]> sizes) {
            List<int[]> todo = new java.util.ArrayList<>(sizes);
            todo.sort((p, q) -> p[1] != q[1] ? q[1] - p[1] : q[0] - p[0]);
            List<AtlasRoom> rooms = new java.util.ArrayList<>();
            int bx = 0, by = 0, max = 16384;
            for (int[] z : todo) {
                boolean in = false;
                for (AtlasRoom r : rooms) if (in = r.add(z[0], z[1])) break;
                if (in) continue;
                int i = pot(bx), j = pot(by), k = pot(bx + z[0]), l = pot(by + z[1]);
                boolean wide = k <= max && i != k, tall = l <= max && j != l;
                AtlasRoom r;
                if (wide != tall ? wide : k <= max && i <= j) {
                    if (by == 0) by = l;
                    r = new AtlasRoom(bx, 0, k - bx, by);
                    bx = k;
                } else {
                    r = new AtlasRoom(0, by, bx, l - by);
                    by = l;
                }
                r.add(z[0], z[1]);
                rooms.add(r);
            }
            return new int[]{pot(bx), pot(by)};
        }

        static int pot(int n) {
            int p = 1;
            while (p < n) p *= 2;
            return p;
        }
    }

    @GameTest(environment = ENV, maxTicks = 20)
    public void adminAndHooks(GameTestHelper h) {
        ServerPlayer sp = player(h, 0);
        h.assertTrue(Cosmetics.give(sp, "angel_wings") && !Cosmetics.give(sp, "angel_wings"), "give once");
        h.assertTrue(!Cosmetics.give(sp, "nope"), "give unknown");
        Cosmetics.equip(sp, "angel_wings");
        h.assertTrue(Cosmetics.take(sp, "angel_wings") && !Cosmetics.owns(sp, "angel_wings") && Cosmetics.look(sp).get("back") == null, "take strips it");
        Cosmetics.give(sp, "title_hero");
        Cosmetics.equip(sp, "title_hero");
        Cosmetics.reset(sp);
        h.assertTrue(Cosmetics.state(sp).owned().isEmpty() && Cosmetics.look(sp).isEmpty(), "reset");
        h.assertTrue(RpgNet.statAction(sp, "cosmetic"), "stat window button");
        var root = h.getLevel().getServer().getCommands().getDispatcher().getRoot();
        h.assertTrue(root.getChild("장식") != null && root.getChild("cosmetic") != null, "commands");
        for (String sub : new String[] {"입기", "벗기", "사기", "목록", "지급", "회수", "초기화"}) {
            h.assertTrue(root.getChild("장식").getChild(sub) != null, "/장식 " + sub);
        }
        h.assertTrue(root.getChild("장식").getChild("숨기기") == null, "/장식 숨기기 gone (2026-11-11)");
        RpgGearTests.done(h, sp);
    }

    /**
     * 2026-12-28 사용자 "보스 … 바닥 예고 · 눈앞 카운트 숫자가 싸움 중간부터 안 나옴": (1) 청크가 내려가 붙임이 떨어진 알갱이 덩이는 끝나 live 를 돌려줌 (예전에는
     * 영영 남아 MAX_LIVE 에 닿으면 모든 알갱이 · 보스 예고가 버려짐) (2) 둘레가 피해 숫자로 차 있어도 눈앞 글자 (보스 카운트) 는 뜸 (예전 한도는 서버 전체 30)
     */
    @GameTest(environment = ENV, maxTicks = 20)
    public void fxLimits(GameTestHelper h) {
        ServerPlayer sp = RpgGearTests.player(h);
        net.minecraft.world.phys.Vec3 at = sp.position().add(2, 0, 0);
        // 칠한 그림 (Vfx) — 붙임이 떨어지면 (청크 내림과 같은 길) 끝나 ACTIVE 에서 빠짐. PBridge 덩이도 같은 고리 (onAttachmentRemoved)
        int fx0 = mmorpg.fabric.vfx.Vfx.active();
        mmorpg.fabric.vfx.Vfx.Fx fx = mmorpg.fabric.vfx.Vfx.at(h.getLevel(), at, 200);
        h.assertTrue(mmorpg.fabric.vfx.Vfx.active() == fx0 + 1 && fx.getAttachment() != null, "fx attached " + fx0 + " -> " + mmorpg.fabric.vfx.Vfx.active());
        fx.getAttachment().destroy();
        h.assertTrue(mmorpg.fabric.vfx.Vfx.active() == fx0, "detached (chunk unload) fx ends " + mmorpg.fabric.vfx.Vfx.active() + " vs " + fx0);
        // 알갱이 (모드 없는 클라이언트에게 — 시험 서버에서 그려질 때만): 붙임이 떨어지면 live 를 돌려줌
        int live0 = mmorpg.fabric.vfx.PBridge.live();
        int batches0 = mmorpg.fabric.vfx.PBridge.batchCount();
        mmorpg.fabric.boss.BossKit.disc(h.getLevel(), at, 3, 40, null);
        if (mmorpg.fabric.vfx.PBridge.batchCount() > batches0) {
            mmorpg.fabric.vfx.PBridge.detachNearForTest(at, 1.0);
            h.assertTrue(mmorpg.fabric.vfx.PBridge.batchCount() == batches0 && mmorpg.fabric.vfx.PBridge.live() == live0,
                    "chunk-unloaded batches end and give back live (batches " + mmorpg.fabric.vfx.PBridge.batchCount() + " vs " + batches0 + " · live "
                            + mmorpg.fabric.vfx.PBridge.live() + " vs " + live0 + ")");
        }
        for (int i = 0; i < 40; i++) mmorpg.fabric.DamageNumbers.show(sp, 10 + i, mmorpg.fabric.DamageNumbers.Style.CUT, "", 0);
        h.assertTrue(mmorpg.fabric.DamageNumbers.showFace(sp, "3", 2.2, 0, 0.2), "face countdown shows even when damage numbers fill the area");
        h.succeed();
    }
}
