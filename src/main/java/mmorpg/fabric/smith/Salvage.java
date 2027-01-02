package mmorpg.fabric.smith;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import mmorpg.core.ArmorGear;
import mmorpg.core.Economy;
import mmorpg.core.Weapon;
import mmorpg.core.WeaponConcepts;
import mmorpg.fabric.Notify;
import mmorpg.fabric.economy.Wallet;
import mmorpg.fabric.gear.ArmorData;
import mmorpg.fabric.gear.CubeAuto;
import mmorpg.fabric.gear.GearCubeItem;
import mmorpg.fabric.gear.GearCubes;
import mmorpg.fabric.gear.WeaponData;
import mmorpg.fabric.gear.WeaponEnhance;
import mmorpg.fabric.job.JobUpgrades;
import mmorpg.fabric.quest.QuestRewards;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.ui.ChestForm;
import mmorpg.fabric.ui.Icon;
import mmorpg.fabric.ui.Inv;
import mmorpg.fabric.ui.Slot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 2026-12-11 장비 분해 (사용자 "안쓰는 장비나 큐브는 장비분해로 골드로 벌수 있음" — 대장장이 제작 창의 넷째 쪽: 예전 갑옷 제작 자리, {@link Smith#CRAFT_PAGES}).
 * <ul>
 *   <li>분해할 것 = 가방 (핫바부터 36칸 — 입은 갑옷은 아님) 의 섬 갑옷 · 장비 큐브. 받는 골드 = core ArmorGear.salvageGold (등급 값 × 섬 레벨 배율) ·
 *       cubeGold (큐브 — 열지 않고). 지갑으로 바로.</li>
 *   <li>상점에서 산 갑옷 · 예전 갑옷에서 바뀐 갑옷 (ArmorData noGold) 은 목록에 없음 — 실버로 산 것을 골드로 바꾸는 길을 막음 (버리려면 쓰레기통).</li>
 *   <li>상자 창: 가운데 · 아랫줄 = 분해할 것 (18칸까지), 칸을 누르면 분해 — 고귀 이상 · 강화한 갑옷은 확인 창, 큐브 묶음은 하나 / 모두 고르기.
 *       윗줄 6번 칸 = 일반 · 희귀 갑옷 한꺼번에 (강화한 것은 빼고 — 확인 창).</li>
 *   <li>모드 대장장이 창 ({@link SmithUi}): 같은 것을 제작 탭의 "장비 분해" 쪽에 (열쇠 s:칸 · s:all).</li>
 *   <li>2026-12-12 무기도 (사용자 "골드 벌리게 해도 상관 없음 오히려 바라던거임"): 가방의 컨셉 무기 → 골드 = core WeaponConcepts.salvageGold (등급 값 × 레벨 배율 —
 *       0 이면 목록에 없음: 20렙 아래 일반 무기). 상점에서 산 무기 · 예전 무기에서 바뀐 무기 (WeaponData noGold) · 시험용 무기는 목록에 없음. 고귀 이상 · 강화한
 *       무기 · 핫바에 둔 무기 (쓰는 무기일 수 있음) 는 확인 창. 한꺼번에 분해 (일반 · 희귀) 에는 들지 않음 — 갑옷만.</li>
 *   <li>2026-12-12 큐브 자동분해 단계 (gear.CubeAuto — 사용자 "큐브 자동분해 … 한번 누르면 일반등급이하 분해 한번 더 누르면 희귀 등급 이하"): 윗줄
 *       {@link #AUTO_SLOT} 칸을 누를 때마다 한 단계 (모드가 없는 클라이언트는 여기 · "/자동분해" 로, 모드 클라이언트는 화면 아래 표시 + 키).</li>
 * </ul>
 */
public final class Salvage {
    private Salvage() {}

    /** 제작 창 쪽의 등급 이름 (Smith.CraftPage.grade — 무기 등급이 아님) */
    public static final String PAGE = "salvage";
    /** 상자 창: 보유 골드 · 한꺼번에 분해 · 분해할 것 첫 칸 · 최대 수 */
    static final int GOLD_SLOT = 2;
    public static final int ALL_SLOT = 6;
    /** 2026-12-12 큐브 자동분해 단계 칸 (누를 때마다 한 단계) */
    public static final int AUTO_SLOT = 7;
    public static final int FIRST = 9;
    /** 핫바 칸 수 (가방 칸 0 ~ 8 — 여기 둔 무기는 확인 창) */
    static final int HOTBAR = 9;
    static final int MAX_LIST = 18;
    /** 한꺼번에 분해하는 등급 (이 순번까지 — 0 일반 · 1 희귀) */
    static final int BULK_GRADE = 1;

    /**
     * 분해할 것 하나: 가방 칸 · 아이템 (복사본) · 갑옷이면 그 값 (아니면 null) · 큐브면 그 섬 (아니면 null) · 2026-12-12 무기면 그 무기 (아니면 null) ·
     * 하나에 받는 골드
     */
    public record Entry(int slot, ItemStack item, ArmorGear.Worn worn, ArmorGear.Island cube, Weapon weapon, int gold) {
        public boolean isCube() {
            return cube != null;
        }

        public boolean isWeapon() {
            return weapon != null;
        }

        /** 2027-01-01 골드와 함께 돌려받는 재료 (레바테인 → 레바테인 조각 — 미스틸테인 재료, 없으면 null) */
        public WeaponConcepts.Back back() {
            return weapon == null ? null : WeaponConcepts.salvageBack(weapon);
        }

        /** 2026-12-23 등급 큐브의 등급 (예전 큐브 · 큐브가 아니면 null) */
        public String cubeGrade() {
            return cube != null && item.getItem() instanceof GearCubeItem c ? c.grade() : null;
        }

        public int count() {
            return item.getCount();
        }

        /** 등급 순번 (큐브는 0) */
        public int gradeIndex() {
            return worn != null ? ArmorGear.gradeIndex(worn.grade()) : weapon != null ? weapon.gradeIndex() : 0;
        }

        /** 강화 단계 (큐브는 0) */
        public int enh() {
            return worn != null ? worn.enh() : weapon != null ? WeaponEnhance.of(item) : 0;
        }

        /** 핫바에 둔 것인지 (무기면 쓰는 무기일 수 있음) */
        public boolean inHotbar() {
            return slot < HOTBAR;
        }

        /** 한 번 더 물어볼 것 (고귀 이상 · 강화한 갑옷 · 무기, 핫바에 둔 무기 · 2026-12-23 고귀 이상 등급 큐브) */
        public boolean precious() {
            if (worn != null) return gradeIndex() >= 2 || worn.enh() > 0;
            if (cube != null) return cubeGrade() != null && ArmorGear.gradeIndex(cubeGrade()) >= 2;
            return weapon != null && (gradeIndex() >= 2 || enh() > 0 || inHotbar());
        }

        /** 한꺼번에 분해에 드는 것 (일반 · 희귀 갑옷 — 강화하지 않은 것, 무기는 들지 않음) */
        public boolean bulk() {
            return worn != null && gradeIndex() <= BULK_GRADE && worn.enh() == 0;
        }

        /** 보이는 이름 (색 있음) */
        public String name() {
            if (weapon != null) return enh() > 0 ? mmorpg.core.Weapons.enhancedName(weapon, enh(), null) : weapon.name();
            return worn != null ? ArmorGear.name(worn.def(), worn.grade(), worn.enh(), false) : ArmorGear.cubeTitle(cube, cubeGrade(), false) + (count() > 1 ? " §7×" + count() : "");
        }

        /** 밝은 바탕 (창 본문) 의 이름 */
        public String darkName() {
            if (weapon != null) return (enh() > 0 ? "§0+" + enh() + " " : "") + weapon.darkName();
            return worn != null ? ArmorGear.name(worn.def(), worn.grade(), worn.enh(), true) : ArmorGear.cubeTitle(cube, cubeGrade(), true);
        }

        /** 확인 창 · 두 번 누르기의 까닭 ("강화 +3 한 영웅 무기" · "핫바에 둔 무기" — 물어보지 않는 것은 "") */
        public String preciousWhy() {
            if (!precious()) return "";
            if (cube != null) return ArmorGear.gradeName(cubeGrade()) + " 장비 큐브";
            String kind = weapon != null ? "무기" : "갑옷";
            String grade = weapon != null ? weapon.grade().name() : ArmorGear.gradeName(worn.grade());
            if (enh() > 0) return "강화 +" + enh() + " 한 " + grade + " " + kind;
            return gradeIndex() >= 2 ? grade + " " + kind : "핫바에 둔 " + kind;
        }
    }

    public static boolean enabled() {
        return ArmorGear.enabled() && ArmorGear.salvageEnabled();
    }

    static String pageLabel() {
        return "장비 분해";
    }

    /**
     * 이 아이템 하나를 분해하면 받는 골드 (분해할 수 없는 것 — 무기 · 갑옷 · 큐브가 아님 · 골드 없는 무기 · 갑옷 · 시험용 무기 · 낮은 레벨의 일반 무기 — 은 0)
     */
    public static int goldOf(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !enabled()) return 0;
        if (stack.getItem() instanceof GearCubeItem c) return ArmorGear.cubeGold(c.island(), c.grade());
        Weapon weapon = WeaponData.concept(stack);
        if (weapon != null) return WeaponData.givesGold(stack) && !QuestRewards.isTrial(stack) ? WeaponConcepts.salvageGold(weapon) : 0;
        if (!ArmorData.givesGold(stack)) return 0;
        ArmorGear.Worn w = ArmorData.worn(stack);
        return w == null ? 0 : ArmorGear.salvageGold(w.def(), w.grade());
    }

    /** 분해하면 재료를 돌려주는 무기인지 (골드가 없는 것 — 예전 무기에서 바뀐 레바테인 — 도, 시험용은 아님) */
    static boolean givesBack(ItemStack stack) {
        Weapon w = stack == null || stack.isEmpty() || !enabled() ? null : WeaponData.concept(stack);
        return w != null && WeaponConcepts.salvageBack(w) != null && !QuestRewards.isTrial(stack);
    }

    /** 받는 것 한 줄: "골드 +13 · 레바테인 조각 +20" (gold = 골드 색 · mat = 재료 색) */
    static String gain(Entry e, String gold, String mat) {
        WeaponConcepts.Back b = e.back();
        String g = e.gold() > 0 || b == null ? gold + "골드 +" + e.gold() : "";
        return b == null ? g : g + (g.isEmpty() ? "" : " §7· ") + mat + matName(b.mat()) + " +" + b.count();
    }

    private static String matName(String key) {
        mmorpg.core.Obj m = Smith.BOSS_MATERIALS.objOrNull(key);
        return m == null ? key : m.str("name");
    }

    /** 가방 칸 slot (0 ~ 35) 의 분해할 것 (아니면 null) */
    public static Entry entryAt(ServerPlayer sp, int slot) {
        if (sp == null || slot < 0 || slot >= Inv.SIZE) return null;
        ItemStack s = Inv.get(sp, slot);
        int gold = goldOf(s);
        if (gold <= 0 && !givesBack(s)) return null;
        if (s.getItem() instanceof GearCubeItem c) return new Entry(slot, s.copy(), null, c.island(), null, gold);
        Weapon weapon = WeaponData.concept(s);
        if (weapon != null) return new Entry(slot, s.copy(), null, null, weapon, gold);
        return new Entry(slot, s.copy(), ArmorData.worn(s), null, null, gold);
    }

    /** 가방의 분해할 것 모두 (핫바부터) */
    public static List<Entry> entries(ServerPlayer sp) {
        List<Entry> out = new ArrayList<>();
        for (int i = 0; i < Inv.SIZE; i++) {
            Entry e = entryAt(sp, i);
            if (e != null) out.add(e);
        }
        return out;
    }

    /** 한꺼번에 분해할 것 (일반 · 희귀 갑옷 — 강화하지 않은 것) */
    public static List<Entry> bulk(ServerPlayer sp) {
        List<Entry> out = new ArrayList<>();
        for (Entry e : entries(sp)) if (e.bulk()) out.add(e);
        return out;
    }

    static int goldSum(List<Entry> list) {
        int sum = 0;
        for (Entry e : list) sum += e.gold() * e.count();
        return sum;
    }

    // ------------------------------------------------------------ 분해

    /**
     * 그 칸의 것을 count 개 분해 (갑옷은 1 · 큐브는 묶음에서 count 개 — 0 이하면 모두). 결과 문구 (창 본문용 — 되면 "§2완료: …"). 그 칸의 아이템이 e 를 만든 때와
     * 달라졌으면 아무것도 하지 않음. quiet = 눈앞 연출 · 알림 없이 (모드 대장장이 창)
     */
    public static String run(ServerPlayer sp, Entry e, int count, boolean quiet) {
        if (e == null || !enabled()) return "§4분해할 수 없습니다.§r";
        ItemStack now = Inv.get(sp, e.slot());
        if (now.isEmpty() || !ItemStack.isSameItemSameComponents(now, e.item()) || goldOf(now) != e.gold()) return "§4아이템이 옮겨졌습니다 — 다시 골라 주세요.§r";
        int n = e.isCube() ? Math.min(now.getCount(), count <= 0 ? now.getCount() : count) : 1;
        if (n <= 0) return "§4분해할 수 없습니다.§r";
        long gold = (long) e.gold() * n;
        now.shrink(n);
        if (now.isEmpty()) Inv.set(sp, e.slot(), ItemStack.EMPTY);
        if (gold > 0) Wallet.give(sp, Economy.Kind.GOLD, gold);
        lastGold = gold;
        WeaponConcepts.Back back = e.back();
        if (back != null) {
            mmorpg.core.Obj m = Smith.BOSS_MATERIALS.objOrNull(back.mat());
            net.minecraft.world.item.Item it = m == null ? null : Icon.itemById(m.str("item"));
            for (int left = it == null ? 0 : back.count(); left > 0; left -= 64) Inv.give(sp, new ItemStack(it, Math.min(64, left)));
            if (!quiet) fx(sp, e);
            return "§2완료: " + e.darkName() + " §8→ " + gain(e, "§6", "§4") + "§r";
        }
        String what = e.isCube() ? ArmorGear.cubeName(e.cube(), e.cubeGrade()) + (n > 1 ? " ×" + n : "") : e.darkName();
        if (!quiet) fx(sp, gold);
        return "§2완료: " + what + " §8→ §6골드 +" + Economy.fmt(gold) + "§r";
    }

    /** 일반 · 희귀 갑옷 (강화하지 않은 것) 을 모두 분해. 결과 문구 */
    public static String runAll(ServerPlayer sp, boolean quiet) {
        if (!enabled()) return "§4분해할 수 없습니다.§r";
        List<Entry> list = bulk(sp);
        if (list.isEmpty()) return "§4분해할 일반 · 희귀 갑옷이 없습니다.§r";
        long gold = 0;
        int n = 0;
        for (Entry e : list) {
            ItemStack now = Inv.get(sp, e.slot());
            if (now.isEmpty() || !ItemStack.isSameItemSameComponents(now, e.item())) continue;
            Inv.set(sp, e.slot(), ItemStack.EMPTY);
            gold += e.gold();
            n++;
        }
        if (n == 0) return "§4분해할 수 없습니다.§r";
        Wallet.give(sp, Economy.Kind.GOLD, gold);
        lastGold = gold;
        if (!quiet) fx(sp, gold);
        return "§2완료: 일반 · 희귀 갑옷 " + n + "개 §8→ §6골드 +" + Economy.fmt(gold) + "§r";
    }

    /** 시험용: 마지막 분해로 받은 골드 */
    public static volatile long lastGold;

    /** 재료도 돌려받는 분해의 연출 */
    private static void fx(ServerPlayer sp, Entry e) {
        Smith.forgeFx(sp, 1.3, 0.7, 1.5, 0.3, 3);
        SkillFx.playFor(sp, "random.orb", 1.2, 0.8);
        Notify.notify(sp, "§6장비 분해: " + gain(e, "", "§e"), 60);
    }

    /** 분해 연출: 모루 소리 · 불똥 + 금화 소리 · 화면 하단 알림 */
    private static void fx(ServerPlayer sp, long gold) {
        Smith.forgeFx(sp, 1.3, 0.7, 1.5, 0.3, 3);
        SkillFx.playFor(sp, "random.orb", 1.2, 0.8);
        Notify.notify(sp, "§6장비 분해: 골드 +" + Economy.fmt(gold), 50);
    }

    // ------------------------------------------------------------ 상자 창 (모드가 없는 클라이언트 · 예전 창)

    /** 분해할 것 칸의 설명 */
    static List<String> lore(Entry e) {
        List<String> out = new ArrayList<>();
        if (e.isCube()) {
            String g = e.cubeGrade();
            out.add("§r§7" + e.cube().name() + (g == null ? "" : " " + ArmorGear.gradeColor(g, false) + ArmorGear.gradeName(g) + "§r§7") + " 갑옷이 든 큐브 §8(착용 " + e.cube().level() + "렙)");
            out.add("§r§6분해: 골드 +" + e.gold() + " §7(개당)" + (e.count() > 1 ? " §8· 모두 +" + e.gold() * e.count() : ""));
            if (g == null) out.add("§r§8열면 더 높은 등급이 나올 수도 있습니다");
            out.add(e.count() > 1 ? "§r§e누르면 하나 / 모두 고르기" : e.precious() ? "§r§e누르면 확인 창" : "§r§e누르면 분해");
        } else if (e.isWeapon()) {
            Weapon w = e.weapon();
            WeaponConcepts.Concept c = WeaponConcepts.of(w);
            out.add("§r§7" + WeaponConcepts.typeName(w.type()) + " · " + w.grade().color() + w.grade().name() + "§r§8 (" + w.level() + "렙)" + (e.enh() > 0 ? " §e강화 +" + e.enh() : ""));
            String stat = c == null ? null : WeaponConcepts.mainStat(c, w.type());
            if (stat != null) out.add("§r§e  ◆ " + ArmorGear.line(stat, WeaponConcepts.mainValue(c, w.level())));
            else if (c != null) out.add("§r§e  ◆ 깡공 §8(주옵션 없음)");
            for (ArmorGear.Sub s : WeaponData.subs(e.item())) out.add("§r§8  · §7" + ArmorGear.statName(s.kind()) + " §f" + ArmorGear.fmt(s.kind(), s.value()));
            out.add("§r§6분해: " + gain(e, "", "§e"));
            out.add(e.precious() ? "§r§e누르면 확인 창 §8(" + e.preciousWhy() + ")" : "§r§e누르면 바로 분해");
        } else {
            ArmorGear.Worn w = e.worn();
            ArmorGear.Island i = ArmorGear.island(w.def().island());
            out.add("§r§7" + (i == null ? "" : i.name() + " · ") + ArmorGear.pieceName(w.def().piece()) + " · " + ArmorGear.gradeColor(w.grade(), false) + ArmorGear.gradeName(w.grade())
                    + "§r§8 (" + w.def().level() + "렙)");
            ArmorGear.Concept c = ArmorGear.concept(w.def().concept());
            if (c != null) out.add("§r§e  ◆ " + ArmorGear.line(c.stat(), ArmorGear.mainValue(w)));
            for (ArmorGear.Sub s : w.subs()) out.add("§r§8  · §7" + ArmorGear.statName(s.kind()) + " §f" + ArmorGear.fmt(s.kind(), s.value()));
            out.add("§r§6분해: 골드 +" + e.gold());
            out.add(e.precious() ? "§r§e누르면 확인 창 §8(고귀 이상 · 강화한 갑옷)" : "§r§e누르면 바로 분해");
        }
        return out;
    }

    /** 장비 분해 쪽 (Smith.craftStep 이 보여 줌 — 윗줄은 다른 쪽과 같음: 0 강화로 · 4 다음 쪽 · 8 레벨 올리기로) */
    static ChestForm pageForm(ServerPlayer sp, String message, String title, String nextLabel) {
        ChestForm form = new ChestForm(title);
        List<Entry> list = entries(sp);
        List<Entry> bulk = bulk(sp);
        form.set(Smith.TAB_SLOT, Slot.of("textures/items/nether_star", "§6무기 강화로").lore("§7무기 · 갑옷 · 장신구 강화 창"));
        form.set(GOLD_SLOT, JobUpgrades.goldSlot(sp));
        form.set(Smith.CRAFT_INFO_SLOT, Slot.of("textures/items/anvil", "§6장비 분해 §7· §f무기 · 갑옷 · 장비 큐브 → 골드").lore("§e누르면 " + nextLabel + " 보기",
                "§7안 쓰는 무기 · 갑옷 · 장비 큐브를 골드로 바꿉니다", "§7골드 = 등급 값 × 레벨 배율", "§8상점에서 산 것 · 예전 장비 · 낮은 레벨의 일반 무기는 나오지 않음"));
        form.set(ALL_SLOT, bulk.isEmpty()
                ? Slot.of("textures/items/hopper", "§7일반 · 희귀 한꺼번에").lore("§8분해할 일반 · 희귀 갑옷이 없습니다").dim()
                : Slot.of("textures/items/hopper", "§6일반 · 희귀 한꺼번에 §f" + bulk.size() + "개").lore("§r§6골드 +" + goldSum(bulk), "§r§8강화한 갑옷 · 고귀 이상 · 큐브는 빼고",
                        "§r§e누르면 확인 창").count(bulk.size()));
        if (CubeAuto.enabled()) form.set(AUTO_SLOT, autoSlot(sp));
        form.set(Smith.CRAFT_TAB_SLOT, Slot.of("textures/items/iron_ingot", "§6레벨 올리기로").lore("§7영웅 무기 · " + mmorpg.core.Weapons.levelUpName() + " 레벨 제한 올리기 창"));
        for (int i = 0; i < list.size() && i < MAX_LIST; i++) {
            Entry e = list.get(i);
            Slot s = Slot.of(e.item(), e.name()).lore(lore(e));
            form.set(FIRST + i, e.isCube() ? s.count(e.count()) : s);
        }
        form.fillEmpty();
        List<String> lines = new ArrayList<>();
        if (list.isEmpty()) lines.add("§8분해할 무기 · 갑옷 · 장비 큐브가 가방에 없습니다. §0(입은 갑옷은 벗어서 가방에)§r");
        else lines.add("§8칸을 누르면 분해해 골드로 바꿉니다" + (list.size() > MAX_LIST ? " §0(" + (list.size() - MAX_LIST) + "개 더 있음)" : "") + ".§r");
        lines.add("§8윗줄 가운데 칸: " + nextLabel + " 쪽 · 그 오른쪽 칸: 일반 · 희귀 갑옷 한꺼번에" + (CubeAuto.enabled() ? " · 큐브 자동분해 단계" : "") + ".§r");
        if (message != null && !message.isEmpty()) lines.add(message);
        form.body(String.join("\n", lines));
        return form;
    }

    /** 큐브 자동분해 단계 칸: 지금 단계 · 누르면 다음 단계 (그림 = 장비 큐브) */
    static Slot autoSlot(ServerPlayer sp) {
        int step = CubeAuto.step(sp);
        List<ArmorGear.Island> isles = ArmorGear.cubeIslands();
        ItemStack icon = isles.isEmpty() ? ItemStack.EMPTY : GearCubes.stack(isles.get(0), 1);
        String name = "§6큐브 자동분해: " + ArmorGear.autoSalvageLabel(step, false);
        List<String> lore = new ArrayList<>(CubeAuto.lore(step));
        lore.add("§r§e누르면 다음 단계: " + ArmorGear.autoSalvageLabel(ArmorGear.autoSalvageNext(step), false));
        Slot s = icon.isEmpty() ? Slot.of("textures/items/hopper", name) : Slot.of(icon, name);
        return step > 0 ? s.lore(lore).count(step) : s.lore(lore);
    }

    /** 쪽의 칸 → 분해할 것 (그 칸이 아니면 null) */
    static Entry entryOfSlot(ServerPlayer sp, int sel) {
        List<Entry> list = entries(sp);
        int i = sel - FIRST;
        return sel >= FIRST && i < MAX_LIST && i < list.size() ? list.get(i) : null;
    }

    /**
     * 쪽에서 누른 칸의 일 (분해할 것 칸 · 한꺼번에 칸 · 자동분해 단계 칸): 일반 · 희귀 갑옷 · 무기 · 큐브 하나는 바로, 고귀 이상 · 강화한 것 · 핫바의 무기 ·
     * 큐브 묶음 · 한꺼번에는 확인 창.
     * 결과 문구를 done 으로 (취소 · 다른 칸이면 "")
     */
    static void click(ServerPlayer sp, int sel, Consumer<String> done) {
        if (sel == AUTO_SLOT && CubeAuto.enabled()) {
            int step = CubeAuto.cycle(sp);
            done.accept("§2큐브 자동분해: " + ArmorGear.autoSalvageLabel(step, true) + "§r§8 — " + (step > 0 ? "큐브에서 나오면 바로 골드로" : "큐브에서 나온 갑옷은 모두 가방으로") + "§r");
            return;
        }
        if (sel == ALL_SLOT) {
            List<Entry> bulk = bulk(sp);
            if (bulk.isEmpty()) {
                done.accept("");
                return;
            }
            ChestForm form = new ChestForm("장비 분해");
            form.set(11, Slot.of(Icon.sprite("icon_check"), "§a모두 분해"));
            form.set(13, Slot.of("textures/items/hopper", "§6일반 · 희귀 갑옷 §f" + bulk.size() + "개").lore("§r§6골드 +" + goldSum(bulk)).count(bulk.size()));
            form.set(15, Slot.of(Icon.sprite("icon_cross"), "§c취소"));
            form.fillEmpty();
            form.body("§8일반 · 희귀 갑옷 §0" + bulk.size() + "개§8 를 분해합니다 §0(강화한 것 · 큐브는 빼고)§r\n§8받는 골드: §0" + goldSum(bulk) + "§r\n§8왼쪽 초록 칸: 분해 · 오른쪽 빨간 칸: 취소§r");
            form.show(sp, s -> done.accept(s == 11 ? runAll(sp, false) : ""));
            return;
        }
        Entry e = entryOfSlot(sp, sel);
        if (e == null) {
            done.accept("");
            return;
        }
        if (e.isCube() && e.count() > 1) {
            ChestForm form = new ChestForm("장비 분해");
            form.set(4, Slot.of(e.item(), e.name()).lore(lore(e)).count(e.count()).deco());
            form.set(11, Slot.of(Icon.sprite("icon_check"), "§a하나 분해 §6(골드 +" + e.gold() + ")"));
            form.set(13, Slot.of(Icon.sprite("icon_check"), "§a모두 분해 §6(골드 +" + e.gold() * e.count() + ")").count(e.count()));
            form.set(15, Slot.of(Icon.sprite("icon_cross"), "§c취소"));
            form.fillEmpty();
            form.body(ArmorGear.cubeTitle(e.cube(), e.cubeGrade(), true) + " §0×" + e.count() + "§r\n§8열지 않고 분해하면 개당 골드 §0" + e.gold() + "§r\n§8왼쪽: 하나 · 가운데: 모두 · 오른쪽: 취소§r");
            form.show(sp, s -> done.accept(s == 11 ? run(sp, e, 1, false) : s == 13 ? run(sp, e, 0, false) : ""));
            return;
        }
        if (!e.precious()) {
            done.accept(run(sp, e, 1, false));
            return;
        }
        ChestForm form = new ChestForm("장비 분해");
        form.set(11, Slot.of(Icon.sprite("icon_check"), "§a분해 §6(" + gain(e, "", "§e") + "§6)"));
        form.set(13, Slot.of(e.item(), e.name()).lore(lore(e)));
        form.set(15, Slot.of(Icon.sprite("icon_cross"), "§c취소"));
        form.fillEmpty();
        form.body(e.darkName() + "§r\n§8분해하면 되돌릴 수 없습니다 — 받는 것: " + gain(e, "§0", "§0").replace("§7·", "§8·") + "§r"
                + (e.enh() > 0 ? "\n§4강화 +" + e.enh() + " 한 " + (e.isWeapon() ? "무기" : "갑옷") + "입니다 (강화 재료는 돌려받지 못함)§r" : "")
                + (e.isWeapon() && e.inHotbar() ? "\n§4핫바에 둔 무기입니다 — 쓰는 무기가 아닌지 확인하세요§r" : "") + "\n§8왼쪽 초록 칸: 분해 · 오른쪽 빨간 칸: 취소§r");
        form.show(sp, s -> done.accept(s == 11 ? run(sp, e, 1, false) : ""));
    }

    /** 쪽을 처음 여는 점수 (Smith.firstCraftPage): 분해할 것이 있어도 제작 쪽을 먼저 보여 줌 (0) */
    static int score(ServerPlayer sp) {
        return 0;
    }
}
