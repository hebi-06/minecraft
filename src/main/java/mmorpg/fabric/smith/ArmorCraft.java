package mmorpg.fabric.smith;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import mmorpg.core.ArmorGear;
import mmorpg.core.Economy;
import mmorpg.fabric.Notify;
import mmorpg.fabric.economy.Wallet;
import mmorpg.fabric.gear.ArmorData;
import mmorpg.fabric.gear.ArmorSystem;
import mmorpg.fabric.job.JobUpgrades;
import mmorpg.fabric.shop.ArmorShop;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.ui.ChestForm;
import mmorpg.fabric.ui.Icon;
import mmorpg.fabric.ui.Inv;
import mmorpg.fabric.ui.Slot;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-04 갑옷 제작 (갑옷 개편 — core.ArmorGear, 사용자 "몬스터 드랍 + 대장장이 제작" · "지역마다 갑옷이 다름"): 대장장이 제작 창의 넷째 쪽 (예전 공허의 갑옷 자리 —
 * {@link Smith#CRAFT_PAGES}).
 * <ul>
 *   <li>쪽: 섬 열둘 (섬 칸 — 그 섬 갑옷 이름 · 레벨 · 컨셉 넷).</li>
 *   <li>섬 창: 컨셉 넷 (줄마다) × 등급 넷 (희귀 · 고귀 · 영웅 · 초월 — 일반은 상점), 아랫줄 = 그 섬 재료 · 골드 (가진 수).</li>
 *   <li>부위 창: 부위 넷 (누르면 확인 창) · 네 부위 한 번에 · 돌아가기. 확인 창에서 실버 · 골드 · 그 섬 몬스터 전리품을 내고 갑옷 (부옵션은 굴림 — 등급 수만큼).</li>
 * </ul>
 * 비용 = ArmorGear.craftCost (한 벌 값 × 섬 레벨 배율 × 부위 값 몫). 다 있는지 확인한 뒤 내고, 가방이 차면 아무것도 쓰지 않음.
 */
public final class ArmorCraft {
    private ArmorCraft() {}

    /** 쪽: 섬 칸 (가운데 두 줄) */
    static final int[] ISLAND_SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
    /** 섬 창: 돌아가기 · 섬 설명 · 컨셉 줄의 첫 칸 (줄 1 ~ 4 의 둘째 칸) · 등급 칸 (줄마다 넷째 ~ 일곱째 칸) · 아랫줄 가진 것 */
    public static final int ISLE_BACK = 0;
    static final int ISLE_INFO = 4;
    static final int[] HAVE = {46, 48, 50, 52};
    /** 부위 창: 부위 칸 (10 ~ 13) · 네 부위 한 번에 · 돌아가기 */
    public static final int PIECE_FIRST = 10;
    public static final int SET_SLOT = 15;
    public static final int BACK_SLOT = 22;

    /** 갑옷을 만들 수 있는지 (규칙에 ARMOR_GEAR) */
    public static boolean enabled() {
        return ArmorGear.enabled();
    }

    /** 섬 창의 등급 칸 (컨셉 줄 c — 0 ~ 3, 등급 g — 0 희귀 ~ 3 초월) */
    public static int gradeSlot(int c, int g) {
        return (c + 1) * 9 + 3 + g;
    }

    /** 섬 창의 칸 → [컨셉 줄, 등급] (등급 칸이 아니면 null) */
    static int[] gradeAt(int slot) {
        int row = slot / 9 - 1;
        int col = slot % 9 - 3;
        return row >= 0 && row < 4 && col >= 0 && col < ArmorGear.craftGrades().size() ? new int[] {row, col} : null;
    }

    /** 쪽의 칸 → 섬 키 (섬 칸이 아니면 null) */
    static String islandAt(int slot) {
        List<ArmorGear.Island> all = ArmorGear.islands();
        for (int i = 0; i < ISLAND_SLOTS.length && i < all.size(); i++) if (ISLAND_SLOTS[i] == slot) return all.get(i).key();
        return null;
    }

    /** 섬 칸 번호 (시험용) */
    public static int islandSlot(String island) {
        List<ArmorGear.Island> all = ArmorGear.islands();
        for (int i = 0; i < all.size() && i < ISLAND_SLOTS.length; i++) if (all.get(i).key().equals(island)) return ISLAND_SLOTS[i];
        return -1;
    }

    // ------------------------------------------------------------ 비용

    /** 여러 부위의 비용 (합침) */
    public static ArmorGear.Cost cost(String island, String grade, List<ArmorGear.Def> pieces) {
        ArmorGear.Cost c = new ArmorGear.Cost(0, 0, Map.of());
        for (ArmorGear.Def d : pieces) {
            ArmorGear.Cost p = ArmorGear.craftCost(island, grade, d.piece());
            if (p != null) c = c.plus(p);
        }
        return c;
    }

    /** 모자란 것 ["실버 20", "골드 5", "공허 핵 12"] (없으면 빈 목록) */
    public static List<String> lack(ServerPlayer sp, ArmorGear.Cost c) {
        List<String> out = new ArrayList<>();
        int silver = Inv.money(sp);
        if (silver < c.silver()) out.add(Inv.CURRENCY_NAME + " " + (c.silver() - silver));
        long gold = Wallet.total(sp, Economy.Kind.GOLD);
        if (gold < c.gold()) out.add("골드 " + (c.gold() - gold));
        for (Map.Entry<String, Integer> x : c.items().entrySet()) {
            JobUpgrades.Mat m = JobUpgrades.mat(x.getKey());
            int have = m.item() == null ? 0 : Inv.count(sp, m.item());
            if (have < x.getValue()) out.add(m.name() + " " + (x.getValue() - have));
        }
        return out;
    }

    /** 비용 줄 ["실버 12/40", "공허 독주머니 70/70", …] — 채웠으면 초록 (dark: 창 본문용 어두운 글자) */
    static List<String> costParts(ServerPlayer sp, ArmorGear.Cost c, boolean dark) {
        List<String> out = new ArrayList<>();
        if (c.silver() > 0) {
            int have = Inv.money(sp);
            String ok = dark ? (have >= c.silver() ? "§2" : "§4") : (have >= c.silver() ? "§a" : "§7");
            out.add(ok + Inv.CURRENCY_NAME + " " + (dark ? Economy.fmt(have) : "§f" + Math.min(have, c.silver())) + "/" + c.silver());
        }
        if (c.gold() > 0) {
            long gold = Wallet.total(sp, Economy.Kind.GOLD);
            String ok = dark ? (gold >= c.gold() ? "§2" : "§4") : (gold >= c.gold() ? "§a" : "§7");
            out.add(ok + "골드 " + (dark ? Economy.fmt(gold) : "§f" + Math.min(gold, c.gold())) + "/" + c.gold());
        }
        for (Map.Entry<String, Integer> x : c.items().entrySet()) out.add(Smith.itemLine(sp, x.getKey(), x.getValue(), dark));
        return out;
    }

    private static List<String> costLore(ServerPlayer sp, ArmorGear.Cost c) {
        List<String> out = new ArrayList<>();
        for (String s : costParts(sp, c, false)) out.add("§r" + s);
        out.add(lack(sp, c).isEmpty() ? "§r§a만들 수 있음" : "§r§c재료 부족");
        return out;
    }

    // ------------------------------------------------------------ 쪽 (섬 고르기)

    static String pageLabel() {
        return "갑옷 제작";
    }

    /** 갑옷 제작 쪽 (Smith.craftStep 이 보여 줌 — 윗줄은 다른 쪽과 같음: 0 강화로 · 4 다음 쪽 · 8 레벨 올리기로) */
    static ChestForm pageForm(ServerPlayer sp, String message, String title, String nextLabel) {
        ChestForm form = new ChestForm(title);
        form.set(Smith.TAB_SLOT, Slot.of("textures/items/nether_star", "§6무기 강화로").lore("§7+1 ~ +10 무기 강화 창"));
        List<ArmorGear.Island> all = ArmorGear.islands();
        ArmorGear.Def info = all.isEmpty() ? null : ArmorGear.def(all.get(0).key(), all.get(0).concepts().get(0), "chest");
        form.set(Smith.CRAFT_INFO_SLOT, Slot.of(info == null ? Icon.sprite("pane") : Icon.item(ArmorShop.armorItem(info)), "§5갑옷 제작 §7· §f섬마다 컨셉 넷")
                .lore("§e누르면 " + nextLabel + " 보기", "§7섬 몬스터 전리품 · 실버 · 골드로", "§7희귀 ~ 초월 갑옷을 부위마다 만듭니다", "§7부옵션은 만들 때 굴림 (등급 수만큼)"));
        form.set(Smith.CRAFT_TAB_SLOT, Slot.of("textures/items/iron_ingot", "§6레벨 올리기로").lore("§7영웅 · 초월 무기 레벨 제한 올리기 창"));
        double lv = mmorpg.fabric.RpgCombat.reqLevelOf(sp);
        for (int i = 0; i < all.size() && i < ISLAND_SLOTS.length; i++) {
            ArmorGear.Island isle = all.get(i);
            ArmorGear.Def chest = ArmorGear.def(isle.key(), isle.concepts().get(0), "chest");
            List<String> lore = new ArrayList<>();
            lore.add("§r§7" + isle.name() + " · 요구 " + isle.level() + "렙" + (lv < isle.level() ? " §c(지금 입을 수 없음)" : ""));
            List<String> cs = new ArrayList<>();
            for (String c : isle.concepts()) cs.add(ArmorGear.concept(c).colored());
            lore.add("§r§7컨셉: " + String.join("§7 · ", cs));
            List<String> mats = new ArrayList<>();
            for (String id : isle.items()) mats.add(JobUpgrades.mat(id).name());
            lore.add("§r§8재료: " + String.join(" · ", mats));
            lore.add("§r§e누르면 컨셉 · 등급 고르기");
            form.set(ISLAND_SLOTS[i], Slot.of(ArmorShop.armorItem(chest), "§f" + isle.name() + " 갑옷 §7(" + isle.level() + "렙)").lore(lore));
        }
        form.fillEmpty();
        List<String> lines = new ArrayList<>();
        lines.add("§8섬 칸을 누르면 그 섬 갑옷 (컨셉 넷 × 희귀 ~ 초월) 을 고릅니다. 윗줄 가운데 칸: " + nextLabel + " 쪽.§r");
        lines.add("§8재료: 그 섬 몬스터 전리품 + 실버 (영웅 · 초월은 골드).§r");
        if (message != null && !message.isEmpty()) lines.add(message);
        form.body(String.join("\n", lines));
        return form;
    }

    // ------------------------------------------------------------ 섬 창 · 부위 창 · 확인 창

    /** 섬 창: 컨셉 넷 × 등급 넷. 돌아가기면 back */
    public static void islandWindow(ServerPlayer sp, String island, String message, int guard, Runnable back) {
        ArmorGear.Island isle = ArmorGear.island(island);
        if (guard >= 50 || isle == null) {
            back.run();
            return;
        }
        List<String> grades = ArmorGear.craftGrades();
        ChestForm form = new ChestForm(isle.name() + " 갑옷 제작 §8· §7" + isle.level() + "렙", 6);
        form.set(ISLE_BACK, Slot.of(Icon.sprite("icon_cross"), "§7섬 고르기로"));
        form.set(ISLE_INFO, Slot.of(Icon.sprite("pane"), "§f" + isle.name() + " §7· 요구 " + isle.level() + "렙").lore("§7줄 = 컨셉 (주옵션)", "§7칸 = 등급 (희귀 ~ 초월)",
                "§7부옵션: 희귀 1 · 고귀 2 · 영웅 3 · 초월 4", "§7초월은 특수 능력").deco());
        for (int c = 0; c < isle.concepts().size() && c < 4; c++) {
            String concept = isle.concepts().get(c);
            ArmorGear.Concept con = ArmorGear.concept(concept);
            ArmorGear.Def chest = ArmorGear.def(island, concept, "chest");
            List<String> clore = new ArrayList<>();
            clore.add("§7" + con.colored() + "§7 컨셉 §8· §7" + con.desc());
            if (con.ability() != null) clore.add("§c초월 「" + con.abilityName() + "」 §7" + ArmorGear.abilityText(concept, 1) + " (부위마다)");
            form.set((c + 1) * 9 + 1, Slot.of(ArmorShop.armorItem(chest), "§f" + ArmorGear.setName(island, concept) + " 세트 §8· " + con.colored()).lore(clore).deco());
            for (int g = 0; g < grades.size(); g++) {
                String grade = grades.get(g);
                List<ArmorGear.Def> set = ArmorShop.pieces(isle, concept);
                ArmorGear.Cost cost = cost(island, grade, set);
                double main = 0;
                for (ArmorGear.Def d : set) main += ArmorGear.mainValue(d, grade, 0);
                List<String> lore = new ArrayList<>();
                lore.add("§r§6한 벌 주옵션 §f" + ArmorGear.line(con.stat(), main));
                lore.add("§r§b부옵션 " + ArmorGear.subCount(grade) + "개 §7(만들 때 굴림)");
                if ("transcend".equals(grade) && con.ability() != null) lore.add("§r§c특수 능력 「" + con.abilityName() + "」");
                lore.add("§r§7한 벌:");
                for (String s : costParts(sp, cost, false)) lore.add("§r  " + s);
                lore.add("§r§e누르면 부위 고르기");
                ItemStack icon = ArmorData.create(chest, grade, List.of(), 0);
                form.set(gradeSlot(c, g), Slot.of(icon, ArmorGear.gradeColor(grade, false) + ArmorGear.gradeName(grade) + " §f" + ArmorGear.setName(island, concept) + " 세트")
                        .lore(lore));
            }
        }
        haveSlots(sp, form, isle);
        form.fillEmpty();
        List<String> lines = new ArrayList<>();
        lines.add("§8줄 = 컨셉 · 칸 = 등급. 칸을 누르면 부위 창이 열립니다.§r");
        if (mmorpg.fabric.RpgCombat.reqLevelOf(sp) < isle.level()) lines.add("§4지금 입을 수 없음: 레벨 " + isle.level() + "§r");
        if (message != null && !message.isEmpty()) lines.add(message);
        form.body(String.join("\n", lines));
        form.show(sp, sel -> {
            if (sel < 0 || sel == ISLE_BACK) {
                back.run();
                return;
            }
            int[] at = gradeAt(sel);
            if (at != null && at[0] < isle.concepts().size()) {
                String concept = isle.concepts().get(at[0]);
                String grade = grades.get(at[1]);
                pieceWindow(sp, island, concept, grade, "", 0, () -> islandWindow(sp, island, "", guard + 1, back));
            } else islandWindow(sp, island, "", guard + 1, back);
        });
    }

    /** 아랫줄: 실버 · 골드 · 그 섬 재료 둘 (가진 수) */
    private static void haveSlots(ServerPlayer sp, ChestForm form, ArmorGear.Island isle) {
        form.set(HAVE[0], Slot.of(Icon.sprite("pane"), "§f보유 " + Inv.CURRENCY_NAME + " §f" + Economy.fmt(Inv.money(sp))).deco());
        long gold = Wallet.total(sp, Economy.Kind.GOLD);
        form.set(HAVE[1], JobUpgrades.goldSlot(sp).deco(false).count(gold));
        for (int i = 0; i < isle.items().size() && i + 2 < HAVE.length; i++) {
            JobUpgrades.Mat m = JobUpgrades.mat(isle.items().get(i));
            int n = m.item() == null ? 0 : Inv.count(sp, m.item());
            Slot s = m.item() == null ? Slot.of(Icon.sprite("pane"), m.name()) : Slot.of(Icon.item(m.item()), m.code() + "보유 " + m.name() + " §f" + n);
            form.set(HAVE[i + 2], s.count(n).lore("§7" + m.from()));
        }
    }

    /** 부위 창: 10 ~ 13 부위 (누르면 확인 창), 15 네 부위 한 번에, 22 돌아가기 */
    public static void pieceWindow(ServerPlayer sp, String island, String concept, String grade, String message, int guard, Runnable back) {
        ArmorGear.Island isle = ArmorGear.island(island);
        if (guard >= 50 || isle == null) {
            back.run();
            return;
        }
        List<ArmorGear.Def> pieces = ArmorShop.pieces(isle, concept);
        if (pieces.size() < 4) {
            back.run();
            return;
        }
        ArmorGear.Concept con = ArmorGear.concept(concept);
        ChestForm form = new ChestForm(ArmorGear.gradeName(grade) + " " + ArmorGear.setName(island, concept) + " 세트 §8· §7" + con.name());
        for (int i = 0; i < pieces.size(); i++) {
            ArmorGear.Def d = pieces.get(i);
            List<String> lore = new ArrayList<>(ArmorGear.lore(d, grade, List.of(), 0));
            lore.add("§r§8(부옵션 " + ArmorGear.subCount(grade) + "개는 만들 때 굴림)");
            lore.addAll(costLore(sp, cost(island, grade, List.of(d))));
            form.set(PIECE_FIRST + i, Slot.of(ArmorData.create(d, grade, List.of(), 0), ArmorGear.name(d, grade, 0, false)).lore(lore));
        }
        List<String> setLore = new ArrayList<>(costLore(sp, cost(island, grade, pieces)));
        form.set(SET_SLOT, Slot.of(Icon.sprite("icon_check"), "§a네 부위 한 번에 만들기").lore(setLore));
        form.set(BACK_SLOT, Slot.of(Icon.sprite("icon_cross"), "§7돌아가기"));
        form.fillEmpty();
        List<String> wear = ArmorShop.lack(sp, pieces.get(0));
        List<String> lines = new ArrayList<>();
        lines.add("§8부위 칸: 그 부위 만들기 · 초록 칸: 네 부위 한 번에§r");
        lines.add("§8요구: 레벨 " + isle.level() + "§r");
        if (!wear.isEmpty()) lines.add("§4지금 입을 수 없음: " + String.join(" · ", wear) + "§r");
        if (message != null && !message.isEmpty()) lines.add(message);
        form.body(String.join("\n", lines));
        form.show(sp, sel -> {
            if (sel < 0 || sel == BACK_SLOT) {
                back.run();
                return;
            }
            Consumer<String> again = msg -> pieceWindow(sp, island, concept, grade, msg, guard + 1, back);
            if (sel >= PIECE_FIRST && sel < PIECE_FIRST + pieces.size()) confirm(sp, island, grade, List.of(pieces.get(sel - PIECE_FIRST)), again);
            else if (sel == SET_SLOT) confirm(sp, island, grade, pieces, again);
            else again.accept("");
        });
    }

    /** 확인 창: 11 만들기 · 13 만들 갑옷 · 15 취소. 결과 문구를 done 으로 (취소면 "") */
    private static void confirm(ServerPlayer sp, String island, String grade, List<ArmorGear.Def> pieces, Consumer<String> done) {
        ArmorGear.Def a = pieces.get(0);
        boolean one = pieces.size() == 1;
        ArmorGear.Cost c = cost(island, grade, pieces);
        ChestForm form = new ChestForm("갑옷 제작");
        form.set(11, Slot.of(Icon.sprite("icon_check"), "§a만들기"));
        ArmorGear.Def shown = one ? a : pieces.get(Math.min(1, pieces.size() - 1));
        List<String> info = new ArrayList<>(ArmorGear.lore(shown, grade, List.of(), 0));
        if (!one) info.add(0, "§r§f네 부위: 투구 · 갑옷 · 바지 · 신발");
        form.set(13, Slot.of(ArmorData.create(shown, grade, List.of(), 0), one ? ArmorGear.name(a, grade, 0, false) : setName(a, grade, false)).lore(info));
        form.set(15, Slot.of(Icon.sprite("icon_cross"), "§c취소"));
        form.fillEmpty();
        List<String> wear = ArmorShop.lack(sp, a);
        List<String> lines = new ArrayList<>();
        lines.add((one ? ArmorGear.name(a, grade, 0, true) : setName(a, grade, true)) + "§r");
        lines.add("§8부옵션 " + ArmorGear.subCount(grade) + "개 (만들 때 굴림) · 요구 레벨 " + a.level() + "§r");
        if (!wear.isEmpty()) lines.add("§4지금 입을 수 없음: " + String.join(" · ", wear) + "§r");
        List<String> parts = costParts(sp, c, true);
        for (int i = 0; i < parts.size(); i += 2) lines.add("§8" + String.join(" §8· ", parts.subList(i, Math.min(parts.size(), i + 2))) + "§r");
        lines.add("§8왼쪽 초록 칸: 만들기 · 오른쪽 빨간 칸: 취소§r");
        form.body(String.join("\n", lines));
        form.show(sp, sel -> done.accept(sel == 11 ? craft(sp, island, grade, pieces, false) : ""));
    }

    /** "희귀 붉은 모래 세트 · 치명타" */
    static String setName(ArmorGear.Def d, String grade, boolean dark) {
        ArmorGear.Island i = ArmorGear.island(d.island());
        ArmorGear.Concept c = ArmorGear.concept(d.concept());
        return ArmorGear.gradeColor(grade, dark) + ArmorGear.gradeName(grade) + " " + ArmorGear.setName(d) + " 세트" + (dark ? "§8" : "§7") + " · " + (c == null ? "" : c.colored());
    }

    /**
     * 갑옷 만들기 (craft). 결과 문구 (창 본문용 — 되면 "§2완료: …"). 비용이 모두 있는지 · 낸 뒤 가방에 갑옷이 들어가는지 확인한 뒤, 재료 → 골드 → 실버 순으로 내고
     * 갑옷을 줌 (부옵션은 굴림). 모자라거나 가방이 차면 아무것도 쓰지 않음. quiet = 연출 · 알림 없이 (대장장이 전용 창)
     */
    public static String craft(ServerPlayer sp, String island, String grade, List<ArmorGear.Def> pieces, boolean quiet) {
        if (!enabled() || pieces.isEmpty() || pieces.stream().anyMatch(java.util.Objects::isNull) || ArmorGear.craftCost(island, grade, "chest") == null) {
            return "§4갑옷을 만들 수 없습니다.§r";
        }
        ArmorGear.Cost c = cost(island, grade, pieces);
        List<String> lack = lack(sp, c);
        if (!lack.isEmpty()) return Smith.lackMessage(sp, lack);
        List<ItemStack> items = new ArrayList<>();
        for (ArmorGear.Def d : pieces) {
            ItemStack it = ArmorData.roll(d, grade, ArmorSystem.rand);
            if (it.isEmpty()) return "§4갑옷을 만들 수 없습니다.§r";
            items.add(it);
        }
        List<Inv.Take> takes = new ArrayList<>();
        for (Map.Entry<String, Integer> x : c.items().entrySet()) {
            JobUpgrades.Mat m = JobUpgrades.mat(x.getKey());
            if (m.item() != null) takes.add(new Inv.Take(m.item(), x.getValue()));
        }
        takes.addAll(Wallet.takes(sp, Economy.Kind.GOLD, c.gold()));
        takes.addAll(Inv.payTakes(sp, c.silver()));
        if (!Inv.fitsAfter(sp, takes, items)) return Inv.bagFull(sp);
        for (Map.Entry<String, Integer> x : c.items().entrySet()) {
            JobUpgrades.Mat m = JobUpgrades.mat(x.getKey());
            if (m.item() == null || !Inv.remove(sp, m.item(), x.getValue())) return "§4결제 오류§r";
        }
        if (c.gold() > 0 && !Wallet.pay(sp, Economy.Kind.GOLD, c.gold())) return "§4결제 오류§r";
        if (c.silver() > 0 && !Inv.pay(sp, c.silver())) return "§4결제 오류§r";
        for (ItemStack it : items) Inv.give(sp, it);
        ArmorGear.Def a = pieces.get(0);
        boolean one = pieces.size() == 1;
        lastCrafted = List.copyOf(items);
        if (!quiet) {
            craftFx(sp, grade);
            List<String> wear = ArmorShop.lack(sp, a);
            String what = one ? ArmorGear.name(a, grade, 0, false) : setName(a, grade, false);
            Notify.notify(sp, "§5갑옷 제작: " + what + (wear.isEmpty() ? "" : " §7(입으려면 " + String.join(" · ", wear) + ")"), 60);
        }
        return "§2완료: " + (one ? ArmorGear.name(a, grade, 0, true) : setName(a, grade, true) + " §8(네 부위)") + "§r";
    }

    /** 시험용: 마지막으로 만든 갑옷 */
    public static volatile List<ItemStack> lastCrafted = List.of();

    /** 만들기 연출: 모루 소리 · 불꽃 + 등급 색 빛 (초월은 크게) */
    private static void craftFx(ServerPlayer sp, String grade) {
        Smith.forgeFx(sp, 0.8, 0.9, 1.1, 0.6, 4);
        ServerLevel level = sp.level();
        Vec3 at = sp.position().add(0, 1.0, 0);
        boolean big = ArmorGear.announces(grade);
        SkillFx.play(level, "resonate.amethyst_block", at, 0.9, 1.0);
        SkillFx.playFor(sp, "armor.equip_iron", 0.8, 1);
        SkillFx.particle(level, ParticleTypes.ENCHANT, at, big ? 60 : 30, 0.5, 0.6);
        if (big) SkillFx.particle(level, ParticleTypes.END_ROD, at, 16, 0.4, 0.05);
    }

    /** 쪽 처음 여는 점수 (Smith.firstCraftPage): 가진 섬 재료 수 (섬마다 희귀 한 벌에 드는 만큼까지 — 가장 많은 섬) */
    static int score(ServerPlayer sp) {
        if (!enabled()) return 0;
        int best = 0;
        for (ArmorGear.Island isle : ArmorGear.islands()) {
            ArmorGear.Cost c = ArmorGear.craftSetCost(isle.key(), "rare");
            if (c == null) continue;
            int s = 0;
            for (Map.Entry<String, Integer> x : c.items().entrySet()) {
                JobUpgrades.Mat m = JobUpgrades.mat(x.getKey());
                s += Math.min(m.item() == null ? 0 : Inv.count(sp, m.item()), x.getValue());
            }
            best = Math.max(best, s);
        }
        return best;
    }
}
