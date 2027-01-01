package mmorpg.fabric.gear;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import mmorpg.core.ArmorGear;
import mmorpg.core.Obj;
import mmorpg.core.Rules;
import mmorpg.core.WeaponConcepts;
import mmorpg.fabric.Notify;
import mmorpg.fabric.shop.Shop;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.ui.ChestForm;
import mmorpg.fabric.ui.Icon;
import mmorpg.fabric.ui.Inv;
import mmorpg.fabric.ui.Slot;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * 2027-01-01 부옵션 다시 뽑기 (사용자 카드 "부옵션 다시 뽑기 재료" — rules_more REROLL: 주간 레이드 발드르의 맹세의 금실). 대장장이 무기 강화 창의 가운데 칸 · 대화의 선택지에서:
 * <ol>
 * <li>장비 고르기 (입은 갑옷 · 가방의 무기와 갑옷 — 부옵션이 있는 것)</li>
 * <li>한 줄만 (금실 one 개) 또는 모두 (all 개) 다시 굴림</li>
 * <li>지금 것 ↔ 새 것을 나란히 보고 고름 (닫으면 지금 것 그대로 — 금실은 굴릴 때 씀)</li>
 * </ol>
 * 굴리는 법은 장비를 얻을 때와 같음 (core ArmorGear.rollSubs · WeaponConcepts.rollSubs — 줄마다 따로, 같은 부옵션이 겹쳐도 됨).
 */
public final class SubReroll {
    private SubReroll() {}

    static final int FIRST = 9;
    static final int ROWS = 5;
    static final int MAX_LIST = (ROWS - 1) * 9;
    /** 자리 번호: 가방 0 ~ 35 · 입은 칸 WORN + 0 ~ 3 */
    static final int WORN = 1000;
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    /** 시험 기록 */
    public static int rolled;

    /** 다시 굴릴 장비 하나: 자리 · 그때의 아이템 (복사본) */
    public record Entry(int loc, ItemStack item) {}

    static Obj cfg() {
        return Rules.get().root().objOrNull("REROLL");
    }

    public static boolean enabled() {
        return cfg() != null && mat() != null;
    }

    public static Item mat() {
        Obj m = cfg() == null ? null : Rules.get().obj("BOSS_MATERIALS").objOrNull(cfg().str("mat"));
        return m == null ? null : Icon.itemById(m.str("item"));
    }

    static String matName() {
        return Rules.get().obj("BOSS_MATERIALS").obj(cfg().str("mat")).str("name");
    }

    public static int cost(boolean all) {
        return (int) cfg().num(all ? "all" : "one");
    }

    static ItemStack at(ServerPlayer sp, int loc) {
        return loc >= WORN ? sp.getItemBySlot(SLOTS[loc - WORN]) : Inv.get(sp, loc);
    }

    /** 부옵션이 있는 장비 (입은 갑옷 먼저 · 가방 차례) */
    public static List<Entry> entries(ServerPlayer sp) {
        List<Entry> out = new ArrayList<>();
        for (int i = 0; i < 4; i++) add(sp, WORN + i, out);
        for (int i = 0; i < Inv.SIZE && out.size() < MAX_LIST; i++) add(sp, i, out);
        return out;
    }

    private static void add(ServerPlayer sp, int loc, List<Entry> out) {
        ItemStack s = at(sp, loc);
        GearAdmin.Target t = GearAdmin.targetOf(s);
        if (t != null && !t.subs().isEmpty()) out.add(new Entry(loc, s.copy()));
    }

    /** 그 자리의 장비 (그대로일 때만 — 바뀌었으면 null) */
    static GearAdmin.Target live(ServerPlayer sp, Entry e) {
        ItemStack now = at(sp, e.loc());
        return ItemStack.isSameItemSameComponents(now, e.item()) ? GearAdmin.targetOf(now) : null;
    }

    static List<ArmorGear.Sub> roll(GearAdmin.Target t) {
        return t.isWeapon() ? WeaponConcepts.rollSubs(t.weapon(), ArmorSystem.rand) : ArmorGear.rollSubs(t.def(), t.grade(), ArmorSystem.rand);
    }

    /**
     * 굴림 (line = 그 줄만 0부터 · −1 = 모두): 금실을 쓰고 새 부옵션을 돌려줌 (아직 적지 않음 — {@link #take}). 금실이 모자라거나 장비가 바뀌었으면 null.
     * 2026-12-28 줄마다 따로 굴리므로 한 줄은 새로 굴린 첫 줄을 그 자리에
     */
    public static List<ArmorGear.Sub> reroll(ServerPlayer sp, Entry e, int line) {
        GearAdmin.Target t = live(sp, e);
        if (t == null || !enabled()) return null;
        List<ArmorGear.Sub> old = t.subs();
        if (old.isEmpty() || line >= old.size()) return null;
        if (Inv.count(sp, mat()) < cost(line < 0)) return null; // Inv.remove 는 모자라도 있는 만큼 가져가므로 먼저 셈
        List<ArmorGear.Sub> fresh = roll(t);
        if (fresh.isEmpty() || !Inv.remove(sp, mat(), cost(line < 0))) return null;
        rolled++;
        if (line < 0) return List.copyOf(fresh);
        List<ArmorGear.Sub> out = new ArrayList<>(old);
        out.set(line, fresh.get(0));
        return List.copyOf(out);
    }

    /** 새 부옵션을 장비에 적음. 장비가 그대로가 아니면 false */
    public static boolean take(ServerPlayer sp, Entry e, List<ArmorGear.Sub> subs) {
        GearAdmin.Target t = live(sp, e);
        if (t == null) return false;
        t.write(new ArrayList<>(subs));
        sp.inventoryMenu.broadcastChanges();
        return true;
    }

    // ------------------------------------------------------------ 창

    /** 대장장이 무기 강화 창의 칸 */
    public static Slot tabSlot(ServerPlayer sp) {
        int n = Inv.count(sp, mat());
        return Slot.of(new ItemStack(mat()), "§6부옵션 다시 뽑기").lore("§7무기 · 갑옷의 부옵션을 다시 굴립니다", "§7새 것이 마음에 안 들면 지금 것을 그대로 둡니다",
                "§7재료: §e" + matName() + " §f" + n + "개 §8(주간 레이드 발드르)").count(n);
    }

    static String lineText(ArmorGear.Sub s, double[] range) {
        return ArmorGear.statName(s.kind()) + " §f" + ArmorGear.fmt(s.kind(), s.value()) + ArmorGear.rollTag(s.value(), range);
    }

    /** 장비 고르는 창 (반복). done = 닫으면 null · 강화 창으로 돌아가면 "enhance" */
    public static void step(ServerPlayer sp, String message, int guard, Consumer<String> next) {
        if (guard >= 200 || !enabled()) {
            next.accept(null);
            return;
        }
        List<Entry> list = entries(sp);
        int n = Inv.count(sp, mat());
        ChestForm form = new ChestForm("대장장이 §8· §7부옵션 다시 뽑기", ROWS);
        form.set(0, Slot.of("textures/items/nether_star", "§6무기 강화로").lore("§7+1 ~ +10 무기 강화 창"));
        form.set(4, Slot.of(new ItemStack(mat()), "§e보유 " + matName() + " §f" + n + "개").lore("§7한 줄만 다시: §f" + cost(false) + "개 §8· §7모두 다시: §f" + cost(true) + "개",
                "§7주간 레이드 §6발드르§7에게서 얻습니다").count(n));
        for (int i = 0; i < list.size(); i++) {
            Entry e = list.get(i);
            GearAdmin.Target t = GearAdmin.targetOf(e.item());
            List<String> lore = new ArrayList<>();
            lore.add(e.loc() >= WORN ? "§8입은 갑옷" : "§8가방");
            for (ArmorGear.Sub s : t.subs()) lore.add("§8· §7" + lineText(s, t.range(s.kind())));
            lore.add("§e누르면 고르기");
            form.set(FIRST + i, Slot.of(e.item(), e.item().getHoverName().getString()).lore(lore));
        }
        form.fillRange(0, 9, Slot.PANE);
        form.body((list.isEmpty() ? "§8부옵션이 있는 무기 · 갑옷이 없습니다.§r" : "§8다시 뽑을 장비를 누르세요.§r") + (message == null || message.isEmpty() ? "" : "\n" + message));
        form.show(sp, sel -> {
            if (sel < 0) next.accept(null);
            else if (sel == 0) next.accept("enhance");
            else {
                int i = sel - FIRST;
                if (i < 0 || i >= list.size()) step(sp, "", guard + 1, next);
                else gear(sp, list.get(i), msg -> step(sp, msg, guard + 1, next));
            }
        });
    }

    /** 줄 자리 (가운데 줄 9 ~ 17 에 고르게) */
    static int[] linePlaces(int n) {
        return switch (n) {
            case 1 -> new int[] {13};
            case 2 -> new int[] {12, 14};
            case 3 -> new int[] {11, 13, 15};
            case 4 -> new int[] {10, 12, 14, 16};
            default -> new int[] {11, 12, 13, 14, 15, 16, 17};
        };
    }

    /** 한 장비: 줄마다 · 모두 */
    static void gear(ServerPlayer sp, Entry e, Consumer<String> back) {
        GearAdmin.Target t = live(sp, e);
        if (t == null) {
            back.accept("§4장비가 자리를 옮겼습니다.§r");
            return;
        }
        int n = Inv.count(sp, mat());
        List<ArmorGear.Sub> subs = t.subs();
        int[] at = linePlaces(subs.size());
        ChestForm form = new ChestForm("부옵션 다시 뽑기");
        form.set(4, Slot.of(e.item(), e.item().getHoverName().getString()).deco());
        for (int i = 0; i < subs.size() && i < at.length; i++) {
            ArmorGear.Sub s = subs.get(i);
            double[] r = t.range(s.kind());
            form.set(at[i], Slot.of(new ItemStack(mat()), "§e" + lineText(s, r)).lore("§7이 줄만 다시 뽑기", "§7재료: §e" + matName() + " §f" + n + "/" + cost(false),
                    n >= cost(false) ? "§a누르면 바로 굴립니다" : "§c재료 부족").count(i + 1));
        }
        form.set(18, Slot.of("textures/items/arrow", "§7장비 고르기로"));
        form.set(22, Slot.of("textures/items/nether_star", "§6모든 줄 다시 뽑기").lore("§7재료: §e" + matName() + " §f" + n + "/" + cost(true),
                n >= cost(true) ? "§a누르면 바로 굴립니다" : "§c재료 부족"));
        form.fillEmpty();
        // 오른쪽 글: 줄 번호 (칸 차례) · 드는 실 — 마우스를 올리지 않아도 보이게
        StringBuilder text = new StringBuilder("§8금실 §0" + n + "개§r");
        for (int i = 0; i < subs.size() && i < at.length; i++) text.append("\n§6").append(i + 1).append(" §0").append(plain(subs.get(i))).append("§r");
        text.append("\n§8한 줄 ").append(cost(false)).append(" · 별 = 모두 ").append(cost(true)).append("§r");
        form.body(text.toString());
        form.show(sp, sel -> {
            int line = -2;
            if (sel == 22) line = -1;
            for (int i = 0; i < subs.size() && i < at.length; i++) if (sel == at[i]) line = i;
            if (line == -2) {
                back.accept("");
                return;
            }
            if (Inv.count(sp, mat()) < cost(line < 0)) {
                Shop.angry(sp);
                Notify.notify(sp, "§c" + matName() + "이 모자랍니다 §8(주간 레이드 발드르)", 50);
                gear(sp, e, back);
                return;
            }
            List<ArmorGear.Sub> fresh = reroll(sp, e, line);
            if (fresh == null) {
                back.accept("§4다시 굴리지 못했습니다.§r");
                return;
            }
            SkillFx.playFor(sp, "block.anvil.use", 1.4, 0.6);
            SkillFx.playFor(sp, "block.amethyst_block.chime", 1.1, 1);
            sp.level().sendParticles(ParticleTypes.END_ROD, sp.getX(), sp.getY() + 1.4, sp.getZ(), 14, 0.5, 0.5, 0.5, 0.04);
            compare(sp, e, subs, fresh, back);
        });
    }

    /** 오른쪽 글에 적는 한 줄 (굴린 정도는 빼고) */
    private static String plain(ArmorGear.Sub s) {
        return ArmorGear.statName(s.kind()) + " " + ArmorGear.fmt(s.kind(), s.value());
    }

    /** 달라진 줄만 (지금 · 새 것) */
    private static String changed(List<ArmorGear.Sub> subs, List<ArmorGear.Sub> other, String color) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < subs.size(); i++) {
            if (i < other.size() && other.get(i).equals(subs.get(i))) continue;
            out.append("\n").append(color).append(plain(subs.get(i))).append("§r");
        }
        return out.toString();
    }

    static List<String> lines(GearAdmin.Target t, List<ArmorGear.Sub> subs, List<ArmorGear.Sub> other) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < subs.size(); i++) {
            boolean same = i < other.size() && other.get(i).equals(subs.get(i));
            out.add((same ? "§8· §7" : "§e▶ §e") + lineText(subs.get(i), t.range(subs.get(i).kind())));
        }
        return out;
    }

    /** 지금 것 ↔ 새 것 */
    static void compare(ServerPlayer sp, Entry e, List<ArmorGear.Sub> old, List<ArmorGear.Sub> fresh, Consumer<String> back) {
        GearAdmin.Target t = live(sp, e);
        if (t == null) {
            back.accept("§4장비가 자리를 옮겼습니다.§r");
            return;
        }
        ChestForm form = new ChestForm("새 부옵션 §8· §7어느 것으로 할까");
        List<String> a = lines(t, old, fresh);
        a.add("§f누르면 지금 것 그대로");
        List<String> b = lines(t, fresh, old);
        b.add("§a누르면 새 것으로");
        form.set(11, Slot.of(e.item(), "§7지금 것").lore(a));
        form.set(13, Slot.of(new ItemStack(mat()), "§8닫으면 지금 것 그대로").deco());
        form.set(15, Slot.of(e.item(), "§a새 것").lore(b));
        form.fillEmpty();
        form.body("§8지금 (왼쪽)§r" + changed(old, fresh, "§0") + "\n§2새 것 (오른쪽)§r" + changed(fresh, old, "§2"));
        form.show(sp, sel -> {
            if (sel != 15) {
                back.accept("§8지금 부옵션을 그대로 두었습니다.§r");
                return;
            }
            if (!take(sp, e, fresh)) {
                back.accept("§4장비가 자리를 옮겨 적지 못했습니다.§r");
                return;
            }
            SkillFx.playFor(sp, "entity.player.levelup", 1.3, 0.6);
            SkillFx.playFor(sp, "block.beacon.power_select", 1.6, 0.5);
            sp.level().sendParticles(ParticleTypes.TOTEM_OF_UNDYING, sp.getX(), sp.getY() + 1.2, sp.getZ(), 24, 0.4, 0.6, 0.4, 0.2);
            back.accept("§2새 부옵션을 적었습니다.§r");
        });
    }
}
