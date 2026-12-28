package mmorpg.fabric.ui;

import java.util.ArrayList;
import java.util.List;
import mmorpg.core.RuneTip;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;

/**
 * 2026-12-28 스킬 설명의 「▶ 추가 옵션 쉬프트 우클릭으로 펼치기」 (사용자 스크린샷 · 카드 "넣기"): 보는 사람마다 펼침 상태 (플레이어 꼬리표 — 다시 들어와도 그대로).
 * 룬 아이템 (가방 · 창고 · 상자 — 실제 칸을 Shift + 우클릭: AbstractContainerMenu.clicked — EquipClickMixin) · 상자 창 (VanillaForms — 펼친 줄이 든 설명) · 메뉴 스킬 쪽
 * (VanillaSkillBar) 에서 Shift + 우클릭하면 바뀜. 설명은 펼친 판으로 만들고 접혔으면 {@link #view} 가 펼친 줄을 숨김.
 */
public final class TipToggle {
    private TipToggle() {}

    static final String TAG = "rpg_tip_open";

    /** 펼쳤는지 */
    public static boolean open(ServerPlayer sp) {
        return sp != null && sp.entityTags().contains(TAG);
    }

    /** 펼침 ↔ 접음 (가방 · 열린 창의 칸을 다시 보냄 — 설명이 보는 사람마다 새로 만들어짐) */
    public static void toggle(ServerPlayer sp) {
        if (sp == null) return;
        if (open(sp)) sp.removeTag(TAG);
        else sp.addTag(TAG);
        sp.inventoryMenu.sendAllDataToRemote();
        if (sp.containerMenu != sp.inventoryMenu) sp.containerMenu.sendAllDataToRemote();
        mmorpg.fabric.skill.SkillFx.playFor(sp, "ui.button.click", 1.5, 0.25);
    }

    /**
     * 실제 칸 누름 (가방 화면 · 창고 · 상자): Shift + 우클릭 (QUICK_MOVE · 오른쪽 단추) 으로 룬을 누르면 펼침을 바꾸고 옮기지 않음 (true = 막음 — 서버가 칸을 다시 보내
     * 클라이언트가 미리 옮긴 것을 되돌림)
     */
    public static boolean onClick(AbstractContainerMenu menu, ServerPlayer sp, int slotId, int button, ContainerInput input) {
        if (input != ContainerInput.QUICK_MOVE || button != 1 || slotId < 0 || slotId >= menu.slots.size()) return false;
        if (!(menu.slots.get(slotId).getItem().getItem() instanceof mmorpg.fabric.rune.RuneItem)) return false;
        toggle(sp);
        return true;
    }

    /**
     * 펼친 판으로 만든 설명 → 접혔으면 「▼ 추가 옵션」 줄부터 다음 빈 줄 앞까지를 「▶ 추가 옵션 쉬프트 우클릭으로 펼치기」 한 줄로 (펼쳤으면 그대로)
     */
    public static List<String> view(List<String> lore, boolean open) {
        if (open || lore == null) return lore;
        int at = -1;
        for (int i = 0; i < lore.size(); i++) {
            if (strip(lore.get(i)).equals(strip(RuneTip.MORE_OPEN))) {
                at = i;
                break;
            }
        }
        if (at < 0) return lore;
        List<String> out = new ArrayList<>(lore.subList(0, at));
        out.add(RuneTip.MORE_CLOSED);
        int end = at + 1;
        while (end < lore.size() && !strip(lore.get(end)).isEmpty()) end++;
        out.addAll(lore.subList(end, lore.size()));
        return out;
    }

    /** 펼친 줄이 든 설명인지 (상자 창이 Shift + 우클릭을 펼침으로 받을지) */
    public static boolean hasMore(List<String> lore) {
        if (lore == null) return false;
        for (String l : lore) if (strip(l).equals(strip(RuneTip.MORE_OPEN))) return true;
        return false;
    }

    static String strip(String s) {
        return s == null ? "" : s.replaceAll("§.", "").strip();
    }
}
