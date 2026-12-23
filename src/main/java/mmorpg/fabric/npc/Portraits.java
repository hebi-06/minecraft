package mmorpg.fabric.npc;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.quest.MainQuests;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;

/**
 * 2026-12-22 대화창 얼굴 (사용자 피드백 "스토리 UI 없음" · 카드 "이야기 대화창 꾸미기"): 모드 없는 클라이언트 대화창 왼쪽에 말하는 사람의 얼굴 — 금테 둥근 판 위의
 * 머리 (스킨마다 아이템 모델 rpg:portrait/&lt;스킨&gt; — tools/portrait_heads.py, 판은 tools/portrait_frame.py).
 * <ul>
 * <li>NPC 를 누르면 그 마네킹의 스킨을 기억 (speaking) — 대화창 제목이 그 이름이면 그 얼굴</li>
 * <li>누르지 않고 열리는 대화 (이야기 흐름 · 이야기 일지 다시 읽기) 는 이름으로: 메인 NPC (FieldSetup.mainSkin) · 원소신 (GodNpcs)</li>
 * <li>리소스 팩 스킨 (rpg:entity/god/…) 만 — 플레이어 이름 스킨 · 기본 스킨 NPC 는 얼굴 없음</li>
 * </ul>
 * 플레이어 머리 아이템 (특수 모델) 은 큰 대화창 그림에서 자리가 어긋나고 잘려 (CI 50874881629) 보통 모델로 만듦.
 */
public final class Portraits {
    private Portraits() {}

    /** 얼굴 모델 (스킨 이름 → rpg:portrait/<이름>) 이 있는지 (모드 jar 의 리소스 — 처음 물을 때 한 번) */
    private static final Map<String, Boolean> HAS = new ConcurrentHashMap<>();

    private record Speaker(String name, String skin) {}

    /** 사람마다 마지막으로 누른 NPC (이름 · 스킨) */
    private static final Map<UUID, Speaker> SPEAKERS = new ConcurrentHashMap<>();

    /**
     * NPC 를 누름 (Npcs — 대화를 열기 전). 보이지 않는 마네킹 (헬 — 몸은 보스 모델 배우) · 리소스 팩 스킨이 아닌 마네킹은 얼굴 없음 — 이름으로만 찾음
     */
    public static void speaking(ServerPlayer sp, Entity npc) {
        if (sp == null || !(npc instanceof Mannequin m)) return;
        String skin = m.isInvisible() ? null : skinOf(m.getProfile());
        if (skin == null) {
            SPEAKERS.remove(sp.getUUID());
            return;
        }
        SPEAKERS.put(sp.getUUID(), new Speaker(plain(NpcData.name(npc)), skin));
    }

    public static void forget(UUID id) {
        SPEAKERS.remove(id);
    }

    /** 대화창 제목 (말하는 사람 이름) 의 얼굴 아이템 — 모르는 이름이면 null */
    public static ItemStack head(ServerPlayer sp, String title) {
        String skin = skin(sp, title);
        if (skin == null) return null;
        ItemStack st = new ItemStack(Items.PAPER);
        st.set(DataComponents.ITEM_MODEL, Mmorpg.rpg("portrait/" + skin));
        return st;
    }

    /**
     * 2026-12-23 네모난 대화창 (vanilla.VanillaTalk) 의 얼굴: 판 없는 머리 (rpg:portrait_head/&lt;스킨&gt; — 판은 창 바탕 그림). 모르는 이름이면 null
     */
    public static ItemStack face(ServerPlayer sp, String title) {
        String skin = skin(sp, title);
        if (skin == null) return null;
        ItemStack st = new ItemStack(Items.PAPER);
        st.set(DataComponents.ITEM_MODEL, Mmorpg.rpg("portrait_head/" + skin));
        return st;
    }

    /** 말하는 사람의 스킨 이름 (얼굴 모델이 있는 것만 — 없으면 null) */
    static String skin(ServerPlayer sp, String title) {
        String name = plain(title);
        if (name.isEmpty()) return null;
        Speaker s = sp == null ? null : SPEAKERS.get(sp.getUUID());
        if (s != null && s.name().equals(name)) return s.skin();
        return byName(name);
    }

    /** 이름 → 스킨 이름 (메인 NPC 중 스킨이 있는 사람 · 원소신 — 없으면 null) */
    static String byName(String name) {
        for (MainQuests.MainNpc d : MainQuests.MAIN_NPCS) {
            if (!plain(d.name()).equals(name)) continue;
            String[] skin = mmorpg.fabric.field.FieldSetup.mainSkin(d.n());
            String n = skin == null ? null : faceName(Identifier.parse(skin[0]));
            if (n != null) return n;
        }
        GodNpcs.God g = GodNpcs.get(name);
        return g == null ? null : faceName(g.skin());
    }

    /** 프로필의 리소스 팩 스킨 → 스킨 이름 (아니면 null) */
    static String skinOf(ResolvableProfile p) {
        if (p == null) return null;
        var body = p.skinPatch().body();
        return body.isPresent() ? faceName(body.get().id()) : null;
    }

    /** 스킨 그림 id (rpg:entity/god/<이름>) → 얼굴 모델이 있으면 그 이름 */
    static String faceName(Identifier tex) {
        if (tex == null || !tex.getNamespace().equals(Mmorpg.NS) || !tex.getPath().startsWith("entity/god/")) return null;
        String n = tex.getPath().substring("entity/god/".length());
        boolean has = HAS.computeIfAbsent(n, k -> Portraits.class.getResource("/assets/" + Mmorpg.NS + "/items/portrait/" + k + ".json") != null);
        return has ? n : null;
    }

    /**
     * 얼굴이 있는 대화창의 이름판: "직함 이름" → 직함은 회색 · 이름은 굵은 금빛 (예: §7길드장 §e§l높새). 한 낱말이면 이름만
     */
    public static String nameplate(String title) {
        String t = plain(title);
        int k = t.lastIndexOf(' ');
        if (k <= 0) return "§e§l" + t;
        return "§7" + t.substring(0, k) + " §e§l" + t.substring(k + 1);
    }

    static String plain(String s) {
        return s == null ? "" : s.replaceAll("§.", "").strip();
    }
}
