package mmorpg.fabric.shop;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import mmorpg.core.ArmorGear;
import mmorpg.core.Rules;
import mmorpg.fabric.Notify;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.gear.ArmorData;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.ui.ChestForm;
import mmorpg.fabric.ui.Icon;
import mmorpg.fabric.ui.Inv;
import mmorpg.fabric.ui.Slot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 갑옷 상점 (2026-12-04 갑옷 개편 — core.ArmorGear): 상점 레벨 이하에서 가장 높은 상점 섬 (shop) 의 일반 갑옷 — 2026-12-10 그 섬의 일반 세트 다섯
 * (계열마다 하나 — 가운데 줄 11 ~ 15 · 등급마다 컨셉이 달라 희귀 ~ 초월 세트는 여기 없음).
 * 세트 칸 → 부위 창 (부위마다 구매 · 세트 구매 10% 할인). 희귀 ~ 초월은 장비 큐브 (몬스터 드랍 — 2026-12-11 제작은 없음) · 왕실 퀘스트.
 * 2026-12-11 상점에서 산 갑옷은 분해해도 골드 없음 (ArmorData.markNoGold — 실버로 산 것을 골드로 바꾸는 길을 막음).
 */
public final class ArmorShop {
    private ArmorShop() {}

    private static final Rules R = Rules.get();
    static final double SET_DISCOUNT = R.obj("ARMOR_SHOP").num("setDiscount");

    private static final int WEAPON_TAB = 0;
    private static final int BALANCE_SLOT = 4;
    private static final int INFO_SLOT = 8;
    /** 세트 칸 (그 섬의 일반 세트 — 계열 차례, 가운데 줄): 다섯 + 2026-12-11 그 섬의 깡 세트 (「무쇠」) 가 일반이면 여섯째 칸 */
    public static final int[] CONCEPT_SLOTS = {11, 12, 13, 14, 15, 16};

    /** 그 섬의 상점 세트 (일반 등급의 컨셉 — 계열 차례로 다섯, 그 섬의 깡 세트가 일반이면 끝에 하나 더) */
    public static List<String> shopSets(ArmorGear.Island i) {
        return i == null ? List.of() : ArmorGear.sets(i.key(), "common");
    }

    /** 상점 레벨 → 파는 섬 (그 레벨 이하에서 가장 높은 상점 섬) */
    public static ArmorGear.Island island(int level) {
        return ArmorGear.shopIsland(level);
    }

    /** 상점 레벨 → 파는 갑옷의 레벨 (섬 레벨) */
    public static int armorLevelFor(int level) {
        ArmorGear.Island i = island(level);
        return i == null ? 0 : i.level();
    }

    /** 일반 갑옷 하나 (상점 · 명령어 — 부옵션 없음) */
    public static ItemStack armorItem(ArmorGear.Def d) {
        return d == null ? ItemStack.EMPTY : ArmorData.create(d, "common", List.of(), 0);
    }

    /** 요구 조건 중 모자란 것 (레벨 — 섬 레벨) */
    public static List<String> lack(ServerPlayer sp, ArmorGear.Def d) {
        return ArmorGear.lack(d, RpgCombat.reqLevelOf(sp));
    }

    /** 그 섬 · 컨셉의 네 부위 */
    public static List<ArmorGear.Def> pieces(ArmorGear.Island i, String concept) {
        List<ArmorGear.Def> out = new ArrayList<>();
        for (String p : ArmorGear.PIECES) {
            ArmorGear.Def d = ArmorGear.def(i.key(), concept, p);
            if (d != null) out.add(d);
        }
        return out;
    }

    public static int price(ArmorGear.Def d) {
        return ArmorGear.shopPrice(d.level(), d.piece());
    }

    public static int setPrice(ArmorGear.Island i) {
        return ArmorGear.shopSetPrice(i.level());
    }

    /** 컨셉 칸의 설명 줄 (한 벌 — 일반) */
    static List<String> conceptLore(ArmorGear.Island i, String concept) {
        ArmorGear.Concept c = ArmorGear.concept(concept);
        List<String> lore = new ArrayList<>();
        double main = 0;
        int def = 0;
        for (ArmorGear.Def d : pieces(i, concept)) {
            main += ArmorGear.mainValue(d, "common", 0);
            def += ArmorGear.defense(d, "common");
        }
        lore.add("§r§7" + c.colored() + "§7 컨셉 §8· §7" + c.desc());
        // 2026-12-11 깡 컨셉 (「무쇠」): 주옵션이 없고 부위마다 기본 방어력이 같은 % 높음 (더하지 않음 — 한 벌 방어력 줄이 그 값을 넣은 합)
        if (c.raw()) lore.add("§r§6깡 방어 §8(주옵션 없음) §f" + ArmorGear.line(c.stat(), ArmorGear.mainValue(concept, i.level(), "common", "chest", 0)));
        else lore.add("§r§6한 벌 주옵션 §f" + ArmorGear.line(c.stat(), main));
        lore.add("§r§7한 벌 방어력 §f+" + def);
        lore.add("§r§7요구: 레벨 " + i.level());
        lore.add("§r§8일반 (부옵션 없음) · 희귀 ~ 초월은 장비 큐브");
        return lore;
    }

    private static ChestForm buildShop(ServerPlayer sp, ArmorGear.Island isle, String message) {
        ChestForm form = new ChestForm("갑옷 상점 §8· §7" + isle.name() + " (" + isle.level() + "렙)");
        form.set(WEAPON_TAB, Slot.of(mmorpg.fabric.ui.UiIcons.of("sword_emblem"), "§b무기 상점으로"));
        form.set(BALANCE_SLOT, Shop.balanceSlot(sp));
        form.set(INFO_SLOT, Slot.of(mmorpg.fabric.ui.UiIcons.of("armor_emblem"), "§f" + isle.name() + " 갑옷 §7(" + isle.level() + "렙)")
                .lore("§7갑옷의 종류 = 주옵션 (등급마다 세트 다섯 · 컨셉이 다름)", "§7등급이 높을수록 주옵션이 크고 부옵션이 붙음", "§7희귀 ~ 초월: 몬스터가 떨어뜨리는 장비 큐브", "§8상점 갑옷은 분해해도 골드 없음").deco());
        form.set(Shop.SELL_TAB, Shop.sellTabSlot(sp));
        List<String> sets = shopSets(isle);
        for (int n = 0; n < sets.size() && n < CONCEPT_SLOTS.length; n++) {
            String concept = sets.get(n);
            ArmorGear.Concept c = ArmorGear.concept(concept);
            ArmorGear.Def chest = ArmorGear.def(isle.key(), concept, "chest");
            int price = setPrice(isle);
            List<String> lore = new ArrayList<>(conceptLore(isle, concept));
            lore.add("§r§a세트 " + price + " " + Inv.CURRENCY_NAME + " §7(낱개도 팜)");
            form.set(CONCEPT_SLOTS[n], Slot.of(armorItem(chest), "§f" + ArmorGear.setName(isle.key(), concept, "common") + " 세트 §8· " + c.colored()).price(price).lore(lore));
        }
        form.fillEmpty();
        List<String> lines = new ArrayList<>();
        lines.add("§8" + isle.name() + "의 일반 갑옷 " + (sets.size() == 6 ? "여섯" : "다섯") + " · 칸을 누르면 부위별로 살 수 있습니다.§r");
        lines.add("§8종류마다 주옵션이 다릅니다 (컨셉) · 상점은 일반만.§r");
        if (message != null && !message.isEmpty()) lines.add(message);
        form.body(String.join("\n", lines));
        return form;
    }

    /** 한 컨셉의 부위 창: 10 ~ 13 부위 (누르면 구매), 15 세트 구매, 22 돌아가기 */
    private static void conceptWindow(ServerPlayer sp, ArmorGear.Island isle, String concept, String message, int guard, Runnable back) {
        if (guard >= 50) {
            back.run();
            return;
        }
        ArmorGear.Concept c = ArmorGear.concept(concept);
        List<ArmorGear.Def> pieces = pieces(isle, concept);
        int setPrice = setPrice(isle);
        ChestForm form = new ChestForm(ArmorGear.setName(isle.key(), concept, "common") + " 세트 §8· §7" + c.name() + " (" + isle.level() + "렙)");
        for (int i = 0; i < pieces.size(); i++) {
            ArmorGear.Def d = pieces.get(i);
            int price = price(d);
            List<String> lore = new ArrayList<>(ArmorGear.lore(d, "common", List.of(), 0));
            lore.add("§r§a가격: " + price + " " + Inv.CURRENCY_NAME);
            form.set(10 + i, Slot.of(armorItem(d), ArmorGear.name(d, "common", 0, false)).price(price).lore(lore));
        }
        form.set(15, Slot.of(Icon.sprite("icon_check"), "§a세트 구매 §7(4부위, " + Math.round((1 - SET_DISCOUNT) * 100) + "% 할인)").price(setPrice)
                .lore("§r§a" + setPrice + " " + Inv.CURRENCY_NAME));
        form.set(4, Shop.balanceSlot(sp));
        form.set(22, Slot.of(Icon.sprite("icon_cross"), "§7돌아가기"));
        form.fillEmpty();
        List<String> lack = pieces.isEmpty() ? List.of() : lack(sp, pieces.get(0));
        List<String> lines = new ArrayList<>();
        lines.add("§8부위 칸: 그 부위 구매 · 초록 칸: 세트 구매 (§0" + setPrice + "§8)§r");
        lines.add("§8요구: 레벨 " + isle.level() + (lack.isEmpty() ? "" : " §4(지금 " + String.join(" · ", lack) + " 부족)") + "§r");
        if (message != null && !message.isEmpty()) lines.add(message);
        form.body(String.join("\n", lines));
        form.show(sp, sel -> {
            if (sel < 0 || sel == 22) {
                back.run();
                return;
            }
            String msg = "";
            if (sel >= 10 && sel < 10 + pieces.size()) msg = buy(sp, List.of(pieces.get(sel - 10)), price(pieces.get(sel - 10)));
            else if (sel == 15) msg = buy(sp, pieces, setPrice);
            conceptWindow(sp, isle, concept, msg, guard + 1, back);
        });
    }

    /** 구매 (연출 · 알림 없이 — 0.45.0 상인 창): 되면 null, 아니면 까닭 (밝은 창 글 — "§4…") */
    public static String buyQuiet(ServerPlayer sp, List<ArmorGear.Def> list, int price) {
        int bal = Inv.money(sp);
        if (bal < price) return "§4" + Inv.CURRENCY_NAME + " 부족: 필요 " + price + ", 보유 " + bal + "§r";
        List<ItemStack> items = new ArrayList<>();
        for (ArmorGear.Def d : list) {
            ItemStack it = ArmorData.markNoGold(armorItem(d)); // 2026-12-11 상점 갑옷은 분해 골드 없음
            if (it.isEmpty()) return "§4아이템을 만들 수 없습니다.§r";
            items.add(it);
        }
        if (!Inv.fitsAfter(sp, Inv.payTakes(sp, price), items)) return Inv.bagFull(sp);
        if (!Inv.pay(sp, price)) return "§4결제 오류§r";
        for (ItemStack it : items) Inv.give(sp, it);
        return null;
    }

    /** 구매 이름 ("수련생 갑옷 · 공격력" 또는 "수련생 세트 · 공격력") */
    static String boughtName(List<ArmorGear.Def> list, boolean dark) {
        ArmorGear.Def d = list.get(0);
        if (list.size() == 1) return ArmorGear.name(d, "common", 0, dark);
        ArmorGear.Island i = ArmorGear.island(d.island());
        ArmorGear.Concept c = ArmorGear.concept(d.concept());
        return (dark ? "§0" : "§f") + ArmorGear.setName(d, "common") + " 세트" + (dark ? "§8" : "§7") + " · " + (c == null ? "" : c.colored());
    }

    /** 구매 처리. 결과 문구 */
    public static String buy(ServerPlayer sp, List<ArmorGear.Def> list, int price) {
        int bal = Inv.money(sp);
        if (bal < price) {
            Shop.angry(sp);
            Notify.notify(sp, "§c" + Inv.CURRENCY_NAME + " 부족 §7(필요 " + price + ", 보유 " + bal + ")", 40);
            return "§4" + Inv.CURRENCY_NAME + " 부족: 필요 " + price + ", 보유 " + bal + "§r";
        }
        String err = buyQuiet(sp, list, price);
        if (err != null) return err;
        SkillFx.playFor(sp, "armor.equip_iron", 1.1, 1);
        SkillFx.playFor(sp, "random.orb", 1.2, 0.6);
        Shop.happy(sp);
        Notify.notify(sp, "§a구매 완료: " + boughtName(list, false), 40);
        return "§2구매 완료: " + boughtName(list, true) + "§r";
    }

    /** 갑옷 상점 반복 (armorShopLoop). next: "weapons" · "sell" · null */
    public static void armorShopLoop(ServerPlayer sp, int level, Consumer<String> next) {
        step(sp, level, "", 0, next);
    }

    private static void step(ServerPlayer sp, int level, String message, int guard, Consumer<String> next) {
        if (guard >= 100) {
            next.accept(null);
            return;
        }
        ArmorGear.Island isle = island(level);
        if (isle == null) {
            next.accept(null);
            return;
        }
        buildShop(sp, isle, message).show(sp, sel -> {
            if (sel < 0) next.accept(null);
            else if (sel == WEAPON_TAB) next.accept("weapons");
            else if (sel == Shop.SELL_TAB) next.accept("sell");
            else {
                int n = -1;
                for (int i = 0; i < CONCEPT_SLOTS.length; i++) if (CONCEPT_SLOTS[i] == sel) n = i;
                List<String> sets = shopSets(isle);
                if (n >= 0 && n < sets.size()) conceptWindow(sp, isle, sets.get(n), "", 0, () -> step(sp, level, "", guard + 1, next));
                else step(sp, level, "", guard + 1, next);
            }
        });
    }
}
