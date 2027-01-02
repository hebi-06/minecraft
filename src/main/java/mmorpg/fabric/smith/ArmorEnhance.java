package mmorpg.fabric.smith;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import mmorpg.core.ArmorGear;
import mmorpg.core.Js;
import mmorpg.fabric.BedrockText;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.gear.ArmorData;
import mmorpg.fabric.gear.ArmorSystem;
import mmorpg.fabric.gear.RpgArmorItem;
import mmorpg.fabric.ui.ChestForm;
import mmorpg.fabric.ui.Forms;
import mmorpg.fabric.ui.Icon;
import mmorpg.fabric.ui.Inv;
import mmorpg.fabric.ui.Slot;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * 2026-12-04 갑옷 강화 (갑옷 개편 — 사용자 "갑옷의 레벨 증가 제한을 없앨거임" → 강화 상한 없음): 대장장이 강화 창의 탭 (장신구 · 아티팩트 강화 창의 윗줄 여덟째 칸).
 * <ul>
 *   <li>고르는 곳: 입은 갑옷 넷 (그 자리에서) · 가방의 갑옷</li>
 *   <li>+1 ~ +10: 성공 확률 · 강화석 · 빛나는 강화석 · 등급 배수는 무기와 같음, +11 부터 단계마다 확률 × 0.85 (12.8 → +15 6.7 → +20 3% … — 2027-01-02 무기와 같은 셈) · 재료는 끝없이 오름
 *       (core.ArmorGear.enhanceCost)</li>
 *   <li>효과: 주옵션 × (1 + 강화 배율 — +10 × 1.52, 그 뒤 단계마다 +0.08). 부옵션 · 방어력은 그대로</li>
 *   <li>실패해도 단계는 떨어지지 않음 (재료만 씀 — 수호 주문서 없음). +10 부터 성공은 서버 전체 알림</li>
 * </ul>
 */
public final class ArmorEnhance {
    private ArmorEnhance() {}

    /** 윗줄 (무기 · 장신구 강화 창과 같은 자리): 0 레벨 올리기로 · 1 무기 강화로 · 2 강화석 · 3 빛나는 강화석 · 4 설명 · 7 장신구 강화로 · 8 보스 무기 제작으로 */
    static final int SMITH_TAB = 0;
    static final int WEAPON_TAB = 1;
    static final int STONE_SLOT = 2;
    static final int BRIGHT_SLOT = 3;
    static final int INFO_SLOT = 4;
    static final int GEAR_TAB = 7;
    static final int CRAFT_TAB = 8;
    static final int ROWS = 6;
    /** 입은 갑옷 넷 (투구 · 갑옷 · 바지 · 신발) */
    public static final int WORN_FIRST = 10;
    /** 가방의 갑옷 (아래 세 줄) */
    static final int BAG_FIRST = 27;
    /** 자리 번호: 가방 0 ~ 35 · 입은 칸 WORN + 0 ~ 3 */
    static final int WORN = 1000;
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    /** 강화 성공 판정의 난수 (0 이상 1 미만 — 이 값이 성공 확률보다 작으면 성공. 시험이 정할 수 있게) */
    public static java.util.function.DoubleSupplier rand = Math::random;

    /** 강화할 갑옷 하나: 자리 · 아이템 (그 때의 복사본) · 갑옷 */
    public record Entry(int loc, ItemStack item, ArmorGear.Worn worn) {
        int n() {
            return worn.enh();
        }

        String where() {
            return loc >= WORN ? "입은 칸 · " + ArmorGear.pieceName(ArmorGear.PIECES.get(loc - WORN)) : "가방";
        }

        String name(int k, boolean dark) {
            return ArmorGear.name(worn.def(), worn.grade(), k, dark);
        }

        String effect(int k) {
            ArmorGear.Concept c = ArmorGear.concept(worn.def().concept());
            return c == null ? "" : ArmorGear.line(c.stat(), ArmorGear.mainValue(worn.def(), worn.grade(), k));
        }
    }

    static ItemStack at(ServerPlayer sp, int loc) {
        if (loc >= WORN) return sp.getItemBySlot(SLOTS[loc - WORN]);
        return Inv.get(sp, loc);
    }

    static void put(ServerPlayer sp, int loc, ItemStack stack) {
        if (loc >= WORN) sp.setItemSlot(SLOTS[loc - WORN], stack);
        else Inv.set(sp, loc, stack);
    }

    static Entry entryAt(ServerPlayer sp, int loc) {
        ItemStack s = at(sp, loc);
        ArmorGear.Worn w = ArmorData.worn(s);
        return w == null ? null : new Entry(loc, s.copy(), w);
    }

    private static boolean same(ItemStack now, Entry e) {
        ArmorGear.Worn w = ArmorData.worn(now);
        return w != null && w.def().id().equals(e.worn().def().id()) && w.enh() == e.n() && w.grade().equals(e.worn().grade()) && w.subs().equals(e.worn().subs());
    }

    /** 창의 칸 배치: 칸 → 강화할 것 (입은 칸 넷 → 가방 (핫바부터)) · 가방에서 못 보인 수 */
    record Layout(Entry[] at, int hidden) {}

    static Layout layout(ServerPlayer sp) {
        Entry[] at = new Entry[ROWS * 9];
        for (int i = 0; i < 4; i++) at[WORN_FIRST + i] = entryAt(sp, WORN + i);
        int k = 0;
        int hidden = 0;
        for (int i = 0; i < Inv.SIZE; i++) {
            Entry e = entryAt(sp, i);
            if (e == null) continue;
            if (BAG_FIRST + k < at.length) at[BAG_FIRST + k++] = e;
            else hidden++;
        }
        return new Layout(at, hidden);
    }

    /** 강화 비용 글 ("강화석 3 · 빛나는 강화석 1") */
    static String costText(ArmorGear.EnhCost c, boolean dark) {
        String v = dark ? "§0" : "§f";
        String l = dark ? "§8" : "§7";
        String s = l + EnhanceWindow.STONE.str("name") + " " + v + c.stone();
        if (c.bright() > 0) s += l + " · " + EnhanceWindow.BRIGHT.str("name") + " " + v + c.bright();
        return s;
    }

    /** 모자란 재료 ["강화석 3", …] (없으면 빈 목록) */
    static List<String> lacking(ServerPlayer sp, ArmorGear.EnhCost c) {
        int st = Inv.count(sp, EnhanceWindow.itemOf(EnhanceWindow.STONE));
        int br = Inv.count(sp, EnhanceWindow.itemOf(EnhanceWindow.BRIGHT));
        List<String> lack = new ArrayList<>();
        if (st < c.stone()) lack.add(EnhanceWindow.STONE.str("name") + " " + (c.stone() - st));
        if (br < c.bright()) lack.add(EnhanceWindow.BRIGHT.str("name") + " " + (c.bright() - br));
        return lack;
    }

    /** 모자란 재료 글 (없으면 null) */
    static String shortage(ServerPlayer sp, ArmorGear.EnhCost c) {
        List<String> lack = lacking(sp, c);
        return lack.isEmpty() ? null : "§4재료 부족: " + String.join(" · ", lack) + "§r";
    }

    private static List<String> slotLore(Entry e) {
        ArmorGear.EnhCost c = ArmorGear.enhanceCost(e.n(), e.worn().grade());
        List<String> out = new ArrayList<>();
        out.add("§r§7" + e.where());
        out.add("§r§7강화 §f+" + e.n() + " → +" + (e.n() + 1) + "§7 · 성공 §a" + EnhanceWindow.pct(c.rate()));
        out.add("§r§a" + e.effect(e.n()));
        out.add("§r§7→ §f" + e.effect(e.n() + 1));
        out.add("§r§7재료: " + costText(c, false));
        out.add("§r§8실패해도 단계는 그대로 (재료만 씀)");
        return out;
    }

    private static ChestForm buildForm(ServerPlayer sp, Layout lay, String message) {
        int st = Inv.count(sp, EnhanceWindow.itemOf(EnhanceWindow.STONE));
        int br = Inv.count(sp, EnhanceWindow.itemOf(EnhanceWindow.BRIGHT));
        ChestForm form = new ChestForm("대장장이 §8· §7갑옷 강화", ROWS);
        form.set(SMITH_TAB, Slot.of("textures/items/iron_ingot", "§6레벨 올리기로").lore("§7영웅 무기 · " + mmorpg.core.Weapons.levelUpName() + " 레벨 제한 올리기 창"));
        form.set(WEAPON_TAB, Slot.of("textures/items/iron_sword", "§6무기 강화로").lore("§7가진 RPG 무기 강화 창"));
        if (mmorpg.core.Enhance.gearEnabled()) {
            form.set(GEAR_TAB, Slot.of(Icon.item(GearEnhance.icon()), "§d장신구 · 아티팩트 강화로").lore("§7낀 장신구 · 판의 아티팩트 · 가방의 것", "§7옵션 · 스탯 줄이 오름"));
        }
        form.set(STONE_SLOT, Slot.of(EnhanceWindow.STONE.str("icon"), EnhanceWindow.STONE.str("color") + "보유 " + EnhanceWindow.STONE.str("name") + " §f" + st).count(st));
        form.set(BRIGHT_SLOT, Slot.of(EnhanceWindow.BRIGHT.str("icon"), EnhanceWindow.BRIGHT.str("color") + "보유 " + EnhanceWindow.BRIGHT.str("name") + " §f" + br).count(br));
        form.set(INFO_SLOT, Slot.of(Icon.sprite("pane"), "§d갑옷 강화 §f(+1 ~ 끝없이)").lore("§7주옵션이 오릅니다 (부옵션 · 방어력은 그대로)",
                "§7+10 이면 × " + Js.str(1 + ArmorGear.enhanceBonus(10)) + ", 그 뒤 단계마다 +" + Js.str(ArmorGear.enhanceBonus(11) - ArmorGear.enhanceBonus(10)),
                "§7+11부터 성공 확률이 점점 희박해집니다", "§7실패해도 단계는 떨어지지 않음", "§7+" + ArmorGear.enhanceAnnounceFrom() + " 이상 성공은 서버 전체 알림").deco());
        form.set(CRAFT_TAB, Slot.of("textures/items/iron_sword", "§6보스 무기 제작으로").lore("§7보스 재료로 영웅 무기 · " + mmorpg.core.Weapons.levelUpName() + " 만들기", "§7안 쓰는 갑옷 · 장비 큐브 분해 (골드)"));
        int count = 0;
        for (int i = 0; i < lay.at().length; i++) {
            Entry e = lay.at()[i];
            if (e != null) {
                form.set(i, Slot.of(e.item(), "§r" + e.name(e.n(), false)).lore(slotLore(e)));
                count++;
            }
        }
        for (int i = 0; i < 4; i++) {
            if (form.get(WORN_FIRST + i) == null) form.set(WORN_FIRST + i, Slot.of(Icon.sprite("pane_off"), "§8입은 " + ArmorGear.pieceName(ArmorGear.PIECES.get(i)) + " · 비어 있음").deco());
        }
        form.fillEmpty();
        List<String> lines = new ArrayList<>();
        lines.add("§8둘째 줄: 입은 갑옷 (벗지 않고 그 자리에서) · 아래 세 줄: 가방의 갑옷§r");
        if (count == 0) lines.add("§8강화할 갑옷이 없습니다.§r");
        else lines.add("§8칸을 누르면 확인 창이 열립니다 · 상한 없음 · 실패해도 단계 그대로§r");
        if (lay.hidden() > 0) lines.add("§8가방에 " + lay.hidden() + "개 더 있음 (앞의 것부터 보임)§r");
        if (message != null && !message.isEmpty()) lines.add(message);
        form.body(String.join("\n", lines));
        return form;
    }

    /** 확인 창: 11 강화하기 · 13 갑옷 · 15 취소 */
    private static void confirm(ServerPlayer sp, Entry e, Consumer<Boolean> pick) {
        ArmorGear.EnhCost c = ArmorGear.enhanceCost(e.n(), e.worn().grade());
        int st = Inv.count(sp, EnhanceWindow.itemOf(EnhanceWindow.STONE));
        int br = Inv.count(sp, EnhanceWindow.itemOf(EnhanceWindow.BRIGHT));
        ChestForm form = new ChestForm("갑옷 강화 §8· §7+" + e.n() + " → +" + (e.n() + 1));
        form.set(11, Slot.of(Icon.sprite("icon_check"), "§a강화하기 §7(성공 " + EnhanceWindow.pct(c.rate()) + ")").lore("§r§7실패해도 단계는 그대로"));
        List<String> lore = new ArrayList<>(ArmorGear.lore(e.worn().def(), e.worn().grade(), e.worn().subs(), e.n()));
        lore.add("§r§7" + e.where());
        form.set(13, Slot.of(e.item(), "§r" + e.name(e.n(), false)).lore(lore));
        form.set(15, Slot.of(Icon.sprite("icon_cross"), "§c취소"));
        form.fillEmpty();
        List<String> lines = List.of(e.name(e.n(), true) + " §8→ §0§l+" + (e.n() + 1) + "§r §8(" + e.where() + ")§r",
                "§8성공 확률 §2§l" + EnhanceWindow.pct(c.rate()) + "§r§8 · " + (ArmorGear.raw(e.worn().def()) ? "기본 방어력 덤" : "주옵션") + " ×" + Js.str(1 + ArmorGear.enhanceBonus(e.n())) + " → §0×"
                        + Js.str(1 + ArmorGear.enhanceBonus(e.n() + 1)) + "§r",
                "§8" + e.effect(e.n()) + " → §0" + e.effect(e.n() + 1) + "§r",
                "§8재료 " + costText(c, true) + " §8(보유 §0" + st + "§8" + (c.bright() > 0 ? " / §0" + br : "") + "§8)§r",
                "§8초록 칸: 강화 · 빨간 칸: 취소§r");
        form.body(String.join("\n", lines));
        form.show(sp, sel -> pick.accept(sel == 11));
    }

    /** 강화 한 번 (확인 창에서 누른 뒤): 재료 확인 → 망치질 연출 → 그 자리의 것 · 재료가 그대로면 재료를 받고 판정 */
    public static void enhanceOnce(ServerPlayer sp, Entry e, Consumer<String> done) {
        if (!same(at(sp, e.loc()), e)) {
            done.accept("§4옮겨져서 취소했습니다. 다시 골라 주세요.§r");
            return;
        }
        ArmorGear.EnhCost c = ArmorGear.enhanceCost(e.n(), e.worn().grade());
        String short0 = shortage(sp, c);
        if (short0 != null) {
            done.accept(short0);
            return;
        }
        mmorpg.fabric.quest.Pathfinder.mark(sp, "enhance"); // 2026-12-27 길라잡이 「강화 해보기」
        EnhanceWindow.hammerFx(sp, ArmorGear.gradeIndex(e.worn().grade()));
        Forms.busy(sp, EnhanceWindow.ANIM_TICKS + 2);
        Tasks.later(EnhanceWindow.ANIM_TICKS, () -> {
            if (sp.isRemoved() || sp.isDeadOrDying()) return;
            done.accept(judge(sp, e, c));
        });
    }

    /** 판정 (연출 · 제목 없이 — 모드 클라이언트 창도): 그 자리의 것 · 재료를 다시 보고 재료를 받고 판정 → 성공이면 복사본에 단계를 적어 그 자리에 다시 놓음 */
    public static EnhanceWindow.Outcome judgeQuiet(ServerPlayer sp, Entry e, ArmorGear.EnhCost c) {
        ItemStack cur = at(sp, e.loc());
        if (!same(cur, e)) return new EnhanceWindow.Outcome("error", e.n(), e.n(), "§4강화 중에 옮겨서 취소했습니다. 재료는 쓰지 않았습니다.§r");
        String short1 = shortage(sp, c);
        if (short1 != null) return new EnhanceWindow.Outcome("error", e.n(), e.n(), short1);
        if (!Inv.remove(sp, EnhanceWindow.itemOf(EnhanceWindow.STONE), c.stone())
                || (c.bright() > 0 && !Inv.remove(sp, EnhanceWindow.itemOf(EnhanceWindow.BRIGHT), c.bright()))) {
            return new EnhanceWindow.Outcome("error", e.n(), e.n(), "§4재료를 쓰지 못했습니다§r");
        }
        if (rand.getAsDouble() >= c.rate()) return new EnhanceWindow.Outcome("keep", e.n(), e.n(), "§8실패: +" + e.n() + " 그대로입니다 (재료만 썼습니다)§r");
        int n = e.n() + 1;
        ItemStack now = cur.copy();
        ArmorData.setEnh(now, n);
        put(sp, e.loc(), now);
        if (e.loc() >= WORN) ArmorSystem.refresh(sp);
        return new EnhanceWindow.Outcome("success", e.n(), n, "§2§l성공! §r" + e.name(n, true) + "§8 (" + e.effect(n) + ")§r");
    }

    static String judge(ServerPlayer sp, Entry e, ArmorGear.EnhCost c) {
        EnhanceWindow.Outcome o = judgeQuiet(sp, e, c);
        int n = o.after();
        if (o.ok()) {
            EnhanceWindow.successFx(sp, Math.min(n, 20));
            Notify.title(sp, "§6§l+" + n + " 강화 성공!", "§r" + e.name(n, false));
            if (n >= ArmorGear.enhanceAnnounceFrom()) announce(sp, e, n);
        } else if (o.kind().equals("keep")) {
            EnhanceWindow.failFx(sp, false, false);
            Notify.title(sp, "§7강화 실패", "§7+" + n + " 그대로");
        }
        return o.text();
    }

    /** 높은 단계 성공: 서버 모두에게 채팅 알림 · 폭죽 소리 */
    static void announce(ServerPlayer sp, Entry e, int n) {
        MinecraftServer server = sp.level().getServer();
        if (server == null) return;
        server.getPlayerList().broadcastSystemMessage(Component.literal(BedrockText.toJava("§6§l[갑옷 강화] §r§f" + sp.getName().getString() + "님이 ")).append(
                Component.literal(BedrockText.toJava(e.name(n, false)))).append(Component.literal(BedrockText.toJava(" §e§l" + n + "강§r§f을 성공하였습니다!"))), false);
        for (ServerPlayer pl : server.getPlayerList().getPlayers()) mmorpg.fabric.skill.SkillFx.playFor(pl, "firework.blast", 1.0, 0.7);
    }

    /** 갑옷 강화 창 반복. next: "smith" · "craft" · null (무기 · 장신구 강화 탭은 이 안에서 오감) */
    static void step(ServerPlayer sp, String message, int guard, Consumer<String> next) {
        if (guard >= 200) {
            next.accept(null);
            return;
        }
        Layout lay = layout(sp);
        buildForm(sp, lay, message).show(sp, sel -> {
            if (sel < 0) next.accept(null);
            else if (sel == SMITH_TAB) next.accept("smith");
            else if (sel == WEAPON_TAB) EnhanceWindow.step(sp, "", guard + 1, next);
            else if (sel == GEAR_TAB && mmorpg.core.Enhance.gearEnabled()) GearEnhance.step(sp, "", guard + 1, next);
            else if (sel == CRAFT_TAB) next.accept("craft");
            else {
                Entry e = sel >= 0 && sel < lay.at().length ? lay.at()[sel] : null;
                if (e == null) step(sp, "", guard + 1, next);
                else confirm(sp, e, go -> {
                    if (!go) step(sp, "", guard + 1, next);
                    else enhanceOnce(sp, e, msg -> step(sp, msg, guard + 1, next));
                });
            }
        });
    }

    /** 시험 · 명령어: 갑옷 강화 창을 바로 엶 */
    public static void open(ServerPlayer sp, Consumer<String> next) {
        step(sp, "", 0, next);
    }

    /** 시험용: 입은 칸 i (0 투구 ~ 3 신발) 의 자리 번호 */
    public static int wornLoc(int i) {
        return WORN + i;
    }

    /** 갑옷 강화를 쓰는지 (규칙에 ARMOR_GEAR) */
    public static boolean enabled() {
        return ArmorGear.enabled() && ArmorData.TYPE != null;
    }

    /** 탭 그림: 초월 방패 성벽 갑옷 (없으면 철 갑옷) */
    static ItemStack icon() {
        ArmorGear.Def d = ArmorGear.def("shieldwall", "atk", "chest");
        ItemStack s = d == null ? ItemStack.EMPTY : ArmorData.create(d, "transcend", List.of(), 0);
        return s.isEmpty() ? new ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE) : s;
    }

    /** 무기 · 장신구 강화 창의 갑옷 강화 탭 칸 */
    static Slot tabSlot() {
        return Slot.of(icon(), "§b갑옷 강화로").lore("§7입은 갑옷 · 가방의 갑옷", "§7주옵션이 오름 · 상한 없음", "§7실패해도 단계 그대로");
    }

    /** 이 아이템이 강화할 수 있는 갑옷인지 */
    public static boolean enhanceable(ItemStack s) {
        return s != null && s.getItem() instanceof RpgArmorItem;
    }
}
