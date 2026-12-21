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
 * 머리 (플레이어 머리 아이템 + 그 NPC 의 스킨 프로필, 모델 rpg:portrait — 판 그림 하나만 아이템 아틀라스, 머리는 스킨 그림 그대로).
 * <ul>
 * <li>NPC 를 누르면 그 마네킹의 프로필을 기억 (speaking) — 대화창 제목이 그 이름이면 그 얼굴</li>
 * <li>누르지 않고 열리는 대화 (이야기 흐름 · 이야기 일지 다시 읽기) 는 이름으로: 메인 NPC (FieldSetup.mainSkin) · 원소신 (GodNpcs)</li>
 * </ul>
 */
public final class Portraits {
    private Portraits() {}

    /** 얼굴 아이템 모델 (assets/rpg/items/portrait.json — 판 + 머리, oversized_in_gui) */
    static final Identifier MODEL = Mmorpg.rpg("portrait");

    private record Speaker(String name, ResolvableProfile profile) {}

    /** 사람마다 마지막으로 누른 NPC (이름 · 프로필) */
    private static final Map<UUID, Speaker> SPEAKERS = new ConcurrentHashMap<>();

    /**
     * NPC 를 누름 (Npcs — 대화를 열기 전). 보이지 않는 마네킹 (헬 — 몸은 보스 모델 배우) · 스킨을 정하지 않은 마네킹 (기본 프로필) 은 얼굴 없음 — 이름으로만 찾음
     */
    public static void speaking(ServerPlayer sp, Entity npc) {
        if (sp == null || !(npc instanceof Mannequin m)) return;
        ResolvableProfile p = m.getProfile();
        if (p == null || m.isInvisible() || !hasFace(p)) {
            SPEAKERS.remove(sp.getUUID());
            return;
        }
        SPEAKERS.put(sp.getUUID(), new Speaker(plain(NpcData.name(npc)), p));
    }

    /** 그린 스킨 (리소스 팩 그림) 이나 플레이어 이름 스킨이 있는 프로필인지 (기본 프로필 = 아님) */
    static boolean hasFace(ResolvableProfile p) {
        return p.skinPatch().body().isPresent() || p.name().isPresent();
    }

    public static void forget(UUID id) {
        SPEAKERS.remove(id);
    }

    /** 대화창 제목 (말하는 사람 이름) 의 얼굴 아이템 — 모르는 이름이면 null */
    public static ItemStack head(ServerPlayer sp, String title) {
        ResolvableProfile p = profile(sp, title);
        if (p == null) return null;
        ItemStack st = new ItemStack(Items.PLAYER_HEAD);
        st.set(DataComponents.PROFILE, p);
        st.set(DataComponents.ITEM_MODEL, MODEL);
        return st;
    }

    static ResolvableProfile profile(ServerPlayer sp, String title) {
        String name = plain(title);
        if (name.isEmpty()) return null;
        Speaker s = sp == null ? null : SPEAKERS.get(sp.getUUID());
        if (s != null && s.name().equals(name)) return s.profile();
        return byName(name);
    }

    /** 이름 → 스킨 프로필 (메인 NPC 중 스킨이 있는 사람 · 원소신 — 없으면 null) */
    static ResolvableProfile byName(String name) {
        for (MainQuests.MainNpc d : MainQuests.MAIN_NPCS) {
            if (!plain(d.name()).equals(name)) continue;
            String[] skin = mmorpg.fabric.field.FieldSetup.mainSkin(d.n());
            if (skin != null) return GodNpcs.skinProfile(skin[0], skin[1].equals("slim"));
        }
        GodNpcs.God g = GodNpcs.get(name);
        return g == null ? null : GodNpcs.profile(g);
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
