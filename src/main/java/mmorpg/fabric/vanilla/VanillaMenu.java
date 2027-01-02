package mmorpg.fabric.vanilla;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.elements.GuiElement;
import eu.pb4.sgui.api.elements.SimpleGuiElement;
import eu.pb4.sgui.api.gui.SimpleGui;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.RpgNet;
import mmorpg.fabric.economy.Wallet;
import mmorpg.fabric.skill.SkillFx;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * 모드 없는 클라이언트의 메뉴 (Shift + F). 2판 (2026-11-08 — 사용자 "너무 똑같은데 조금은 다르게", "색이나 배열이나 그런거 다르게 해서 그리고
 * 바닐라 아이템으로 꾸미는가 너무 밤티남", 세 창 (뽑기 · 스탯 트리 · 스킬 장착) 은 "Claude 가 새로 디자인").
 *
 * <p>6줄 상자 메뉴 (9 × 6, sgui) 하나에 쪽을 바꿔 그림 (제목 · 칸만 바꿈 — 다시 열지 않음). 모드 창과 같은 남색 판 · 금테 (tools/vanilla_gui.py).
 * 줄 0 = 위 탭 (홈 · 스탯 · 장비 · 스킬 — 칸 둘씩) + 닫기 (칸 8), 줄 1 ~ 5 = 쪽 내용, 아래 (가방 자리 · 줄 6 ~ 9) = 쪽마다:
 * 진짜 가방을 비춤 (홈 · 스탯 · 장비 · 스킬 — 누르면 쪽마다 할 일: 스킬 쪽 = 룬 고르기, 장비 쪽 = 갑옷 · 아티팩트 끼기 · 왼손) 또는 그 쪽의 단추판
 * (스탯 트리 = 방향 키 · 탭, 뽑기 = 최근 결과 · 단추 — 3판 2026-11-08 사용자 그림). 가방 자리까지 메뉴가 그리므로 (sgui manipulatePlayerSlots)
 * 가방은 비춘 그림 (아이템 복사본 — 5틱마다 진짜 가방과 맞춤). 그림 조각은 모두 직접 그린 것 (바닐라 아이템 그림 없음 — 큰 타일 그림만 게임 아이템 그림).
 * <ul>
 *   <li>홈: 큰 타일 넷 (장비 · 스킬 · 장터 · 뽑기 — 칸 넷 × 줄 둘, 왼쪽 그림 + 이름 · 설명) + 빠른 단추 아홉 (줄 5), 제목 줄에 레벨 · 직업 · 금화</li>
 *   <li>스탯 (VanillaStats) · 스탯 트리 (VanillaTree) · 장비 (VanillaEquip) · 스킬 (VanillaSkillBar) · 뽑기 (VanillaGacha)</li>
 * </ul>
 */
public final class VanillaMenu {
    private VanillaMenu() {}

    public enum Page { HOME, STATS, EQUIP, SKILLS, TREE, GACHA, COSMETIC, MAP, RELIC, STORAGE, DEX, PATH, FISH, PEOPLE, BOSS, TOWER }

    /** 위 탭 없는 전용 창 (뽑기 · 꾸미기 · 지도 · 아티팩트 판 · 창고 고르기 — 줄 0 에 돌아가기 · 닫기) */
    static boolean ownWindow(Page p) {
        return p == Page.GACHA || p == Page.COSMETIC || p == Page.MAP || p == Page.RELIC || p == Page.STORAGE || p == Page.DEX || p == Page.PATH || p == Page.FISH
                || p == Page.PEOPLE || p == Page.BOSS || p == Page.TOWER;
    }

    /** 홈 타일 그림 (VanillaPack 이 rpg:vtile/&lt;이름&gt; 아이템 모델로 — 게임 아이템 그림, 칸 밖까지 1.5배) */
    public static final Map<String, String> TILES = new LinkedHashMap<>();

    static {
        TILES.put("equip", Mmorpg.NS + ":item/sword/sword_l40_hero");
        TILES.put("skill", Mmorpg.NS + ":item/rune/rune_blade_hero");
        TILES.put("market", Mmorpg.NS + ":item/material/gold_coin");
        TILES.put("gacha", Mmorpg.NS + ":item/rune/rune_ticket");
    }

    /** 메뉴 칸 수 (9 × 6) — 그 뒤 가방 27 (54 ~ 80) · 핫바 9 (81 ~ 89) */
    static final int SIZE = 54;
    /** 가방 자리까지 (메뉴가 그림 — 줄 6 ~ 9) */
    static final int ALL = SIZE + 36;

    /** 열린 메뉴 (사람마다 하나) */
    private static final Map<UUID, MenuGui> OPEN = new ConcurrentHashMap<>();

    /** 2026-12-24 (3) 처음 여는 쪽의 튜토리얼 연출 (quest.TheaterScenes — 사용자 "ㅇㅇ 다른것도 같은 방식으로 하자"): 없으면 null */
    static String sceneOf(Page p) {
        return switch (p) {
            case STATS, TREE -> mmorpg.fabric.quest.TheaterScenes.STATS;
            case SKILLS -> mmorpg.fabric.quest.TheaterScenes.SOCKET; // 2026-12-27 룬 끼우기 (예전 「룬 · 직업 스킬」 은 길라잡이 · 안내서)
            case GACHA -> mmorpg.fabric.quest.TheaterScenes.GACHA; // 2026-12-27 룬 뽑기 (사용자 "룬 뽑기도 넣어")
            case COSMETIC -> mmorpg.fabric.quest.TheaterScenes.COSMETIC; // 2026-12-27 꾸미기 · 3인칭 모습
            case STORAGE -> mmorpg.fabric.quest.TheaterScenes.MARKET;
            case EQUIP -> mmorpg.fabric.quest.TheaterScenes.EQUIP;
            case RELIC -> mmorpg.fabric.quest.TheaterScenes.RELIC;
            default -> null;
        };
    }

    /** 메뉴를 그 쪽으로 엶 (이미 열려 있으면 그 자리에서 쪽만 바꿈) */
    public static void open(ServerPlayer sp, Page page) {
        if (sp == null || sp.isRemoved()) return;
        mmorpg.fabric.quest.Pathfinder.mark(sp, "menu"); // 2026-12-27 길라잡이 「메뉴 열기」
        // 2026-12-24 (3) 처음 여는 기능이면 연출 먼저 (끝나면 그 쪽으로)
        String scene = sceneOf(page);
        if (scene != null && mmorpg.fabric.quest.TheaterScenes.firstThen(sp, scene, () -> open(sp, page))) return;
        MenuGui g = OPEN.get(sp.getUUID());
        if (g != null && g.isOpen()) {
            g.show(page);
            return;
        }
        g = new MenuGui(sp);
        OPEN.put(sp.getUUID(), g);
        g.page = page;
        g.refresh();
        g.open();
        SkillFx.playFor(sp, "ui.button.click", 1.4, 0.35);
    }

    /** 2026-12-28 낚시터 창 (어부 · /요리 — tab = rod · sell · cook · net, null 이면 낚싯대) */
    public static void openFish(ServerPlayer sp, String tab) {
        if (sp == null || sp.isRemoved()) return;
        open(sp, Page.FISH);
        MenuGui g = current(sp);
        if (g == null) return;
        g.fishTab = tab;
        g.refresh();
    }

    /** 2026-12-28 보스 도전 창 (Bosses.askChallenge → VanillaBossPage.open — 모드 없는 클라이언트). 열려 있던 메뉴는 그 창으로 */
    static void openBoss(ServerPlayer sp, VanillaBossPage.Ask ask) {
        if (sp == null || sp.isRemoved()) return;
        MenuGui g = OPEN.get(sp.getUUID());
        if (g != null && g.isOpen()) {
            g.dropBoss();
            g.bossAsk = ask;
            g.show(Page.BOSS);
            return;
        }
        g = new MenuGui(sp);
        OPEN.put(sp.getUUID(), g);
        g.page = Page.BOSS;
        g.bossAsk = ask;
        g.refresh();
        g.open();
        SkillFx.playFor(sp, "block.respawn_anchor.charge", 0.7, 0.35);
    }

    /** 2026-12-29 무한의 탑 창 (탑의 문 · /탑 · 홈 단추) — tab = 순위표 키 (null 이면 그대로 · 처음은 전체) */
    public static void openTower(ServerPlayer sp, String tab) {
        if (sp == null || sp.isRemoved()) return;
        open(sp, Page.TOWER);
        MenuGui g = current(sp);
        if (g == null) return;
        if (tab != null) {
            g.towerBoard = tab;
            g.towerJob = null;
            g.towerPage = 0;
        }
        g.refresh();
    }

    /** 2026-12-28 사람 창 (다른 플레이어 Shift + 우클릭 · 친구 목록) */
    public static void openPeople(ServerPlayer sp, ServerPlayer target) {
        if (sp == null || sp.isRemoved() || target == null) return;
        MenuGui g = current(sp);
        if (g != null) {
            g.peopleId = target.getUUID();
            g.show(Page.PEOPLE);
            return;
        }
        open(sp, Page.PEOPLE);
        g = current(sp);
        if (g == null) return;
        g.peopleId = target.getUUID();
        g.refresh();
    }

    /** 스탯 트리 쪽으로 (그 나무 — StatTrees.open 의 모드 없는 클라이언트) */
    public static void openTree(ServerPlayer sp, String stat) {
        MenuGui g = current(sp);
        if (g == null) {
            open(sp, Page.TREE);
            g = current(sp);
        }
        if (g == null) return;
        if (stat != null) g.treeStat = stat;
        g.treeSel = -1;
        g.treeTop = -1;
        g.show(Page.TREE);
    }

    /** 열린 메뉴 (없으면 null — 시험 · 쪽 그리는 곳) */
    static MenuGui current(ServerPlayer sp) {
        MenuGui g = sp == null ? null : OPEN.get(sp.getUUID());
        return g != null && g.isOpen() ? g : null;
    }

    /**
     * 2027-01-02 열린 메뉴 · 보스 도전 창을 닫음 (연출이 시작될 때 Cutscene.play — 12-28 의 그림 도전 창은 Forms 가 모르는 창이라 동료가 먼저 도전을 누르면 입장 연출과
     * 싸움을 가린 채 남아 있었음). 기다리던 도전은 부르지 않음
     */
    public static void close(ServerPlayer sp) {
        MenuGui g = current(sp);
        if (g == null) return;
        g.bossAsk = null;
        g.close();
    }

    /** 2027-01-02 보스 도전 창만 닫음 (동료가 도전을 누름 — BossFields.start) */
    public static void closeBoss(ServerPlayer sp) {
        MenuGui g = current(sp);
        if (g != null && g.page == Page.BOSS) close(sp);
    }

    /** 칸 번호 (줄 r 0 ~ 9 — 6 ~ 8 가방 자리, 9 핫바 자리 · 칸 c) */
    static int idx(int r, int c) {
        return r * 9 + c;
    }

    /** 가방 칸 → 메뉴의 칸 번호 (가방 9 ~ 35 = 54 ~ 80, 핫바 0 ~ 8 = 81 ~ 89) */
    static int invIndex(int slot) {
        return slot < Inventory.SELECTION_SIZE ? SIZE + 27 + slot : SIZE + slot - Inventory.SELECTION_SIZE;
    }

    /** 가방의 빈 칸에 넣음 (가방 9 ~ 35 먼저, 그다음 핫바 — 2026-12-23 장비 칸이면 무기 칸 (9번) 은 빼고). 넣었으면 true */
    static boolean bag(ServerPlayer sp, ItemStack stack) {
        Inventory inv = sp.getInventory();
        boolean locked = mmorpg.fabric.gear.Equipment.locked(sp);
        for (int pass = 0; pass < 2; pass++) {
            int from = pass == 0 ? Inventory.SELECTION_SIZE : 0;
            int to = pass == 0 ? Inventory.INVENTORY_SIZE : Inventory.SELECTION_SIZE;
            for (int i = from; i < to; i++) {
                if (!inv.getItem(i).isEmpty() || (locked && i == mmorpg.fabric.gear.Equipment.SLOT)) continue;
                inv.setItem(i, stack);
                inv.setChanged();
                return true;
            }
        }
        return false;
    }

    /** 쪽 제목 (제목 줄 왼쪽 — 금색) */
    static void title(VanillaGui.Title t, String name) {
        t.text(10, 0, name, VanillaGui.GOLD);
    }

    /** 메뉴 하나 (쪽 · 쪽마다의 상태) */
    static final class MenuGui extends SimpleGui {
        final ServerPlayer sp;
        Page page = Page.HOME;
        /** 스킬 쪽: 고른 룬 (룬 칸 또는 가방 칸) */
        VanillaSkillBar.Pick skillPick;
        /** 스킬 쪽 (2026-11-18 스킬 키): 고른 스킬 ("j1" ~ "j5" · "c:&lt;공용 스킬 id&gt;") · 키 칸에서 고른 것인지 (아니면 가진 스킬 줄) */
        String keyPick;
        boolean keyPickFromKey;
        /** 뽑기 쪽: 고른 뽑기 (null = 마지막 뽑기 → 한정 → 일반) */
        String gachaKey;
        /** 뽑기 쪽: 스탯 뽑기의 스탯 · 확인 창 (0 = 없음, 1 · 10 = 그 수로 뽑을지 묻는 중) */
        String gachaStat;
        int gachaConfirm;
        /** 스탯 트리 쪽: 보는 나무 ("sum" = 합계) · 고른 칸 (단계 × 2 + 갈래 (0 · 1, 갈래 아님 = 0) — -1 = 저절로) · 보이는 맨 윗줄 · 초기화 누른 때 (틱) */
        String treeStat;
        /** 꾸미기 쪽 (2026-11-08): 보는 칸 (weapon · helmet … title) · 사려고 한 번 누른 장식 · 그때 (틱) */
        String cosTab = "weapon";
        String cosArm;
        long cosArmAt;
        /** 2026-12-29 꾸미기 쪽: 보는 쪽 (27칸씩) */
        int cosPage;
        int treeSel = -1;
        int treeTop = -1;
        long treeArm;
        /** 아티팩트 판 쪽 (2026-12-23): 고른 칸 (-1 = 첫 빈 칸) */
        int relicSel = -1;
        /** 창고 고르기 쪽: 사려고 한 번 누른 상자 (0 = 없음) · 그때 (틱) */
        int storeArm;
        long storeArmAt;
        /** 도감 쪽 (2026-12-27): 보는 탭 (fish · gather · drift · food · reward — null = 물고기) · 쪽 */
        String dexTab;
        int dexPage;
        /** 길라잡이 쪽 (2026-12-27): 보는 쪽 (-1 = 지금 단계가 있는 쪽) */
        int pathPage = -1;
        /** 2026-12-28 낚시터 탭 (rod · sell · cook · net — null = 낚싯대) · 사람 창의 그 사람 */
        String fishTab;
        java.util.UUID peopleId;
        /** 2026-12-28 보스 도전 창: 기다리는 도전 (고르거나 닫으면 한 번만 — dropBoss) */
        VanillaBossPage.Ask bossAsk;
        /** 2026-12-29 무한의 탑 창: 보는 순위표 (all · cp · job:&lt;id&gt;) · 고른 1차 직업 (2차 탭) · 쪽 */
        String towerBoard;
        String towerJob;
        int towerPage;
        /** 가방 자리에 비춘 가방 (진짜 가방과 다르면 다시 비춤) */
        private final ItemStack[] mirrored = new ItemStack[36];
        private int ticks;

        MenuGui(ServerPlayer sp) {
            super(MenuType.GENERIC_9x6, sp, true);
            this.sp = sp;
            setLockPlayerInventory(true);
        }

        /** 이 쪽이 가방 자리에 진짜 가방을 비추는지 (스탯 트리는 그 자리를 단추판으로, 뽑기 확인 창은 어둡게 덮음) */
        boolean showsBag() {
            return page != Page.TREE && page != Page.MAP && page != Page.DEX && page != Page.PATH && page != Page.PEOPLE && page != Page.BOSS && page != Page.TOWER
                    && !(page == Page.GACHA && gachaConfirm > 0);
        }

        /** 보스 도전 창을 떠남 (닫기 · 다른 쪽): 기다리던 도전은 -1 (한 번만) */
        void dropBoss() {
            VanillaBossPage.Ask a = bossAsk;
            bossAsk = null;
            if (a != null) a.fire(-1);
        }

        void show(Page p) {
            if (p != page && page == Page.BOSS) dropBoss();
            // 2026-12-24 (3) 처음 여는 기능 쪽: 연출 먼저 (메뉴를 닫고 — 끝나면 그 쪽으로 다시)
            String scene = p != page ? sceneOf(p) : null;
            if (scene != null && mmorpg.fabric.quest.TheaterScenes.firstThen(sp, scene, () -> VanillaMenu.open(sp, p))) return;
            if (p != page) {
                skillPick = null;
                keyPick = null;
                gachaConfirm = 0;
                cosArm = null;
                storeArm = 0;
                pathPage = -1;
                SkillFx.playFor(sp, "ui.button.click", 1.7, 0.3);
            }
            page = p;
            refresh();
        }

        /** 쪽을 다시 그림 (칸 · 제목) */
        void refresh() {
            for (int i = 0; i < ALL; i++) clearSlot(i);
            VanillaGui.Bg bg = switch (page) {
                case HOME -> VanillaGui.Bg.HOME;
                case STATS -> VanillaGui.Bg.STATS;
                case EQUIP -> VanillaGui.Bg.EQUIP;
                case SKILLS -> VanillaGui.Bg.SKILLS;
                case TREE -> VanillaGui.Bg.TREE;
                case GACHA -> gachaConfirm > 0 ? VanillaGui.Bg.GACHA_CONFIRM : VanillaGui.Bg.GACHA;
                case COSMETIC -> VanillaGui.Bg.COSMETIC;
                case MAP -> VanillaGui.Bg.MAP;
                case RELIC -> VanillaGui.Bg.RELIC;
                case STORAGE -> VanillaGui.Bg.STORAGE;
                case DEX -> VanillaGui.Bg.DEX;
                case PATH -> VanillaGui.Bg.PATH;
                case FISH -> VanillaGui.Bg.FISH;
                case PEOPLE -> VanillaGui.Bg.PEOPLE;
                case BOSS -> VanillaGui.Bg.BOSS;
                case TOWER -> VanillaGui.Bg.TOWER;
            };
            // 2026-12-24 넓은 테 (사용자 "창 테두리만 넓게" — 날개 대신): 지도 말고는 그림이 창 양옆으로 MENU_RIM 칸씩 넓음 (tools/vanilla_gui.py frame)
            VanillaGui.Title t = page == Page.MAP ? new VanillaGui.Title().background(bg)
                    : new VanillaGui.Title().background(bg, -VanillaGui.MENU_RIM, VanillaGui.BG_W + 2 * VanillaGui.MENU_RIM);
            if (!ownWindow(page)) tabs(); // 뽑기 · 꾸미기 · 지도 · 아티팩트 판 · 창고는 전용 창 (위 탭 없음)
            if (showsBag()) mirrorBag();
            // 2026-12-24 메뉴의 숫자 (체력 · 공격력 · 스탯 트리) = 이 사람 레벨의 보이는 단위 (core Units — 레벨 따라 커짐)
            mmorpg.fabric.UnitLevels.at(sp, () -> {
                switch (page) {
                    case HOME -> home(t);
                    case STATS -> VanillaStats.render(this, t);
                    case EQUIP -> VanillaEquip.render(this, t);
                    case SKILLS -> VanillaSkillBar.render(this, t);
                    case TREE -> VanillaTree.render(this, t);
                    case GACHA -> VanillaGacha.render(this, t);
                    case COSMETIC -> VanillaCosmeticPage.render(this, t);
                    case MAP -> VanillaWorldMap.render(this, t);
                    case RELIC -> VanillaRelicPage.render(this, t);
                    case STORAGE -> VanillaStoragePage.render(this, t);
                    case DEX -> VanillaDexPage.render(this, t);
                    case PATH -> VanillaPathPage.render(this, t);
                    case FISH -> VanillaFishPage.render(this, t);
                    case PEOPLE -> VanillaPeoplePage.render(this, t);
                    case BOSS -> VanillaBossPage.render(this, t);
                    case TOWER -> VanillaTowerPage.render(this, t);
                }
                // 2026-12-24 (2) 날개는 뺌 (사용자 "shift +f 창 저렇게 만들라는거 아닌데 더 정신 없어서 졌음" · 카드 "창 테두리만 넓게")
                return null;
            });
            // 2026-12-24 처음 안내 (quest.Guide): 그 걸음의 아이템이 가방에서 빛남 (장비 쪽 — 갑옷 · 장신구, 아티팩트 판 — 아티팩트)
            String gf = mmorpg.fabric.quest.Guide.focus(sp);
            if (!gf.isEmpty() && showsBag() && ((page == Page.EQUIP && (gf.equals("armor") || gf.equals("accessory"))) || (page == Page.RELIC && gf.equals("relic")))) {
                for (int s = 0; s < 36; s++) if (mmorpg.fabric.quest.Guide.matches(gf, sp.getInventory().getItem(s))) markBag(s);
            }
            setTitle(t.build());
        }

        /** 칸 하나 (줄 r 0 ~ 9 · 칸 c) */
        void set(int r, int c, ItemStack icon, GuiElement.ClickCallback cb) {
            setSlot(idx(r, c), new SimpleGuiElement(icon, cb == null ? GuiElement.EMPTY_CALLBACK : cb));
        }

        /** 가방 자리에 진짜 가방을 비춤 (복사본 — 누르면 쪽마다 할 일, 아이템은 움직이지 않음) */
        private void mirrorBag() {
            Inventory inv = sp.getInventory();
            for (int s = 0; s < 36; s++) mirrorSlot(inv, s);
        }

        private void mirrorSlot(Inventory inv, int s) {
            ItemStack st = inv.getItem(s);
            mirrored[s] = st.copy();
            int slot = s;
            // 2026-12-27 스킨은 장착한 무기 (9번 칸) 에만 — 비춘 가방 칸도 같게
            ItemStack shown = s == VanillaCosmetics.equippedIndex(sp) ? VanillaCosmetics.markEquipped(st.copy()) : st.copy();
            setSlot(invIndex(s), new SimpleGuiElement(shown, (ix, type, a, g) -> bagClick(slot, type)));
        }

        /** 비춘 가방 칸 하나를 빛나게 (고른 룬 — 스킬 쪽) */
        void markBag(int slot) {
            if (slot < 0 || slot >= 36) return;
            ItemStack st = sp.getInventory().getItem(slot).copy();
            if (slot == VanillaCosmetics.equippedIndex(sp)) st = VanillaCosmetics.markEquipped(st);
            st.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            setSlot(invIndex(slot), new SimpleGuiElement(st, (ix, type, a, g) -> bagClick(slot, type)));
        }

        private void bagClick(int slot, ClickType type) {
            switch (page) {
                case SKILLS -> VanillaSkillBar.inventoryClick(this, slot, type);
                case EQUIP -> VanillaEquip.inventoryClick(this, slot, type);
                case RELIC -> VanillaRelicPage.inventoryClick(this, slot, type);
                case FISH -> VanillaFishPage.inventoryClick(this, slot, type);
                default -> {
                }
            }
        }

        /** 틱마다: 비춘 가방을 진짜 가방과 맞춤 (5틱마다 — 주운 것 · 뽑은 룬) · 쪽마다 움직임 (뽑기 결과 펼침은 Tasks) */
        @Override
        public void onTick() {
            if (++ticks % 5 != 0 || !showsBag()) return;
            Inventory inv = sp.getInventory();
            for (int s = 0; s < 36; s++) {
                if (mirrored[s] == null || !ItemStack.matches(inv.getItem(s), mirrored[s])) mirrorSlot(inv, s);
            }
        }

        /** 왼쪽 클릭이면 run */
        static GuiElement.ClickCallback left(Runnable run) {
            return (ix, type, a, g) -> {
                if (type.isLeft) run.run();
            };
        }

        /** 메뉴를 닫고 그다음 (채팅 · 다른 창을 여는 단추) */
        void closeThen(Consumer<ServerPlayer> next) {
            close();
            next.accept(sp);
        }

        /** 위 탭 (줄 0 · 칸 둘씩) + 닫기 (칸 8) */
        private void tabs() {
            String[][] tabs = {{"홈", "타일 · 빠른 단추"}, {"스탯", "스탯 올리기 · 스탯 트리"}, {"장비", "갑옷 · 무기 · 아티팩트"}, {"스킬", "룬 칸 · 스킬 키 (직업 · 공용 스킬)"}};
            Page[] pages = {Page.HOME, Page.STATS, Page.EQUIP, Page.SKILLS};
            for (int i = 0; i < 4; i++) {
                Page p = pages[i];
                boolean on = page == p || (ownWindow(page) && p == Page.HOME) || (page == Page.TREE && p == Page.STATS);
                ItemStack icon = VanillaGui.blank((on ? "§6" : "§f") + tabs[i][0], List.of("§7" + tabs[i][1]));
                GuiElement.ClickCallback cb = left(() -> show(p));
                set(0, 2 * i, icon, cb);
                set(0, 2 * i + 1, icon, cb);
            }
            set(0, 8, VanillaGui.blank("§c닫기", List.of("§7Shift + F 로 다시 열기")), left(this::close));
        }

        private void home(VanillaGui.Title t) {
            // 제목 줄: 금화만 (오른쪽 — 사용자 "글자를 최대한 줄여서", 레벨 · 직업은 장비 타일 설명)
            String g = VanillaGui.commas(Wallet.total(sp, mmorpg.core.Economy.Kind.GOLD));
            t.right(166, 0, g, VanillaGui.GOLD);
            t.text(166 - VanillaGui.width(g) - VanillaGui.width(VanillaGui.COIN) - 2, 0, VanillaGui.COIN, VanillaGui.WHITE);
            mmorpg.core.Jobs.Job job = mmorpg.fabric.job.JobSystem.job(sp);
            String who = "§7Lv." + sp.experienceLevel + " · " + (job == null ? "직업 없음" : job.name());

            // 2026-12-24 처음 안내 (quest.Guide): 누를 곳을 제목 줄 왼쪽에
            String gf = mmorpg.fabric.quest.Guide.focus(sp);
            // 2026-12-28 걸음마다 (예전에는 「다른 사람과」 에도 「장비」 가 떴음 · 마지막 걸음 「길라잡이」 는 가운데 이정표)
            String gHint = switch (gf) {
                case "armor", "accessory" -> "▶ 「장비」를 누르세요";
                case "relic" -> "▶ 아래 줄 「아티팩트 판」";
                case "pathfinder" -> "▶ 가운데 이정표 「길라잡이」";
                default -> "";
            };
            if (!gHint.isEmpty()) t.text(10, 0, gHint, VanillaGui.GOLD);
            // 2026-12-24 (2) 고른 방향 (시안 Final-Menu — 사용자 "저거 창은 바꾼다고 했는데 옛날 창 그대로인데?"): 줄 1 = 레벨 (굵게) · 직업 · 경험치 막대 · %
            double xp = Math.max(0, Math.min(1, sp.experienceProgress));
            t.big(10, 37, "Lv." + sp.experienceLevel, VanillaGui.WHITE, true);
            if (job != null) t.text(t.cursor() + 5, 35, VanillaGui.fit(job.name(), VanillaGui.XP_X - t.cursor() - 9), VanillaGui.GOLD);
            t.glyph(VanillaGui.XP_X, -1, "xp" + Math.round(xp * VanillaGui.XP_STEPS), VanillaGui.GREEN);
            t.num(VanillaGui.XP_X + VanillaGui.XP_W + 4, 35, Math.round(xp * 100) + "%", VanillaGui.GREEN);
            String lvTip = "§7경험치 " + Math.round(xp * 100) + "% §8· 다음 레벨까지";
            // 2026-12-24 캐릭터 여러 개 (character.Characters): 레벨 줄을 누르면 모험가의 서 (캐릭터 고르기 · 바꾸기)
            for (int c = 0; c < 9; c++) set(1, c, VanillaGui.blank("§fLv." + sp.experienceLevel + (job == null ? "" : " §6" + job.name()),
                    List.of(lvTip, "", "§e눌러서 캐릭터 고르기 · 바꾸기")), left(() -> closeThen(p -> {
                        String why = mmorpg.fabric.character.Characters.openMenu(p);
                        if (why != null) p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§c" + why));
                    })));
            // 줄 2 ~ 4: 큰 타일 넷 (2칸 × 3줄 — 그림 · 이름은 바탕에)
            tile(0, 2, "equip", "§b장비", "§7갑옷 · 무기 · 아티팩트 끼고 빼기\n" + who, () -> show(Page.EQUIP));
            tile(2, 2, "skill", "§a스킬", "§7룬 칸 (F → 숫자) · 스킬 키 여섯 (직업 · 공용 스킬)", () -> show(Page.SKILLS));
            tile(5, 2, "market", "§6장터", "§7다른 사람이 올린 물건을 사고 팖",
                    () -> closeThen(p -> mmorpg.fabric.quest.TheaterScenes.firstOr(p, mmorpg.fabric.quest.TheaterScenes.MARKET, () -> RpgNet.statAction(p, "market"))));
            tile(7, 2, "gacha", "§d뽑기", "§7룬 뽑기 전용 창 (1회 · " + mmorpg.core.Gacha.multi() + "회)", () -> show(Page.GACHA));
            // 2026-12-29 가운데 아래 = 무한의 탑 (사용자 "무한의 탑부터 하자") — 탑 그림 단추 (rpg:vui/tower)
            int[] tw = mmorpg.fabric.tower.TowerSystem.mine(sp);
            set(4, 4, VanillaGui.ui("tower", "§d무한의 탑", List.of("§7혼자 오르는 탑 · 직업별 · 2차 직업별 · 전체 · 전투력 순위",
                    tw[0] > 0 ? "§7이번 주 §e" + tw[0] + "층 §f" + mmorpg.core.Tower.clock(tw[1]) : "§7이번 주 기록 없음 · 1층부터",
                    "§8" + mmorpg.core.Tower.resetText() + " 초기화 · 한마당 광장 남쪽 「탑의 문」", "", "§e눌러서 열기")), left(() -> show(Page.TOWER)));
            // 2026-12-27 길라잡이 (사용자 "무엇을 할지 모르는 뉴비들을 위한 것") — 지금 할 일 · 받을 보상
            mmorpg.core.Pathfinder.Step pst = mmorpg.fabric.quest.Pathfinder.current(sp);
            boolean pReady = mmorpg.fabric.quest.Pathfinder.ready(sp);
            set(2, 4, VanillaGui.blank("§e길라잡이", pst == null ? List.of("§a모든 단계를 마쳤습니다!", "", "§e눌러서 열기")
                    : List.of("§7지금: §f" + pst.name() + " §8(" + (mmorpg.fabric.quest.Pathfinder.currentIndex(sp) + 1) + "/" + mmorpg.core.Pathfinder.size() + ")",
                            "§8" + pst.where(), pReady ? "§e보상을 받을 수 있어요!" : "§7보상: §f" + mmorpg.core.Pathfinder.rewardText(pst), "", "§e눌러서 열기")),
                    left(() -> show(Page.PATH)));
            // 2026-12-28 튜토리얼 걸음 「길라잡이」 동안에도 고리 (누를 곳)
            if (pReady || "pathfinder".equals(mmorpg.fabric.quest.Guide.focus(sp))) t.glyph(VanillaGui.cellX(4), 2, "ring", 0xFFE070);
            // 2026-12-27 가운데 = 도감 (낚시 · 채집 · 표류물 · 요리 — 사용자 "낚시랑 채집 컨텐츠 만들고 싶음 도감 컨텐츠도")
            int dexClaim = mmorpg.fabric.leisure.LeisureDex.claimable(sp).size();
            set(3, 4, VanillaGui.blank("§b도감", List.of("§7물고기 · 채집물 · 표류물 · 요리 모음", "§7모은 수 보상 (칭호 · 영구 스탯 · 골드)",
                    dexClaim > 0 ? "§e받을 수 있는 보상 " + dexClaim + "개" : "§8낚싯대는 항구의 어부에게서", "", "§e눌러서 열기")), left(() -> show(Page.DEX)));
            if (dexClaim > 0) t.glyph(VanillaGui.cellX(4), 3, "ring", 0xFFE070);

            quick(0, "§e퀘스트", "§7받은 퀘스트 · 진행 · 이야기 일지", p -> RpgNet.statAction(p, "quest"));
            // 2026-12-23 사용자 "창고 늘리는것도 안되고 있고" — 모드 없는 클라이언트는 상자 고르기 · 사기를 명령어로만 했음 → 창고 고르기 창
            set(5, 1, VanillaGui.blank("§d창고", List.of("§7엔더 창고 (큰 상자 " + mmorpg.core.Storage.chests() + "개)", "§7상자 고르기 · 다음 상자 사기", "", "§e눌러서 열기")),
                    left(() -> show(Page.STORAGE)));
            // 2026-12-21 칸 3 = 세계 지도 (탈것 고르기는 탈것 단추 우클릭)
            set(5, 2, VanillaGui.blank("§6탈것", List.of("§7고른 탈것을 불러 탐 · 타고 있으면 돌려보냄", "", "§e좌클릭 §7부르기 · 돌려보내기", "§e우클릭 §7탈것 고르기")),
                    (slot, click, action, gui) -> closeThen(p -> mmorpg.fabric.quest.TheaterScenes.firstOr(p, mmorpg.fabric.quest.TheaterScenes.MOUNT,
                            () -> RpgNet.statAction(p, click.isRight ? "mount_select" : "mount"))));
            // 2026-12-22 사용자 "메뉴창에서 하는 TP는 해당 섬 위치 이동으로" — 섬 안 이동 (다른 섬은 항구의 뱃사공 · 세계 지도)
            set(5, 3, VanillaGui.blank("§b이동", List.of("§7이 섬 안 주요 장소로 바로 이동", "§7마을 · 항구 · 사냥터 · 보스 제단 · 지금 퀘스트", "§7다른 섬으로는 §b항구의 뱃사공", "", "§e눌러서 열기")),
                    left(() -> closeThen(mmorpg.fabric.field.IslandTravel::open)));
            // 2026-12-23 사용자 "아티팩트도 바꾸는게 안되고 있음" — 예전엔 채팅 요약뿐 → 아티팩트 판 창 (꽂기 · 빼기 · 자리 바꾸기 · 스탯 줄)
            set(5, 4, VanillaGui.blank("§6아티팩트 판", List.of("§73 × 3 판에 아티팩트 꽂기 · 빼기 · 자리 바꾸기", "§7칸마다 스탯 줄 고르기 · 켜진 패시브", "", "§e눌러서 열기")),
                    left(() -> show(Page.RELIC)));
            set(5, 5, VanillaGui.blank("§a스탯 트리", List.of("§7스탯마다 열리는 칸 · 고를 갈래", "", "§e눌러서 열기")), left(() -> show(Page.TREE)));
            set(5, 6, VanillaGui.blank("§d꾸미기", List.of("§7무기 스킨 · 갑옷 숨기기 · 스킨 · 머리 · 등 장식 · 오라 · 칭호", "", "§e눌러서 열기")),
                    left(() -> show(Page.COSMETIC)));
            quick(7, "§c쓰레기통", "§7넣고 닫으면 지워집니다", p -> RpgNet.statAction(p, "trash"));
            // 2026-12-24 그림 안내서 (사용자 "기능이 어떤 것이 있는지 모른다 … 하나하나 자세히 그림 같은걸로" — quest.HelpBook): 누르면 목록 쪽
            set(5, 8, VanillaGui.blank("§b안내서 · 조작", List.of(
                    "§e눌러서 그림 안내서 §7(기능마다 그림 설명)",
                    "",
                    "§fF §7룬 모드 — 숫자 키로 룬",
                    "§f우클릭 · ⇧우클릭 · ⇧좌클릭 · ⇧⇧ · Q · ⇧Q §7직업 스킬 키",
                    "§fShift + F §7이 메뉴 · §f다른 사람 Shift + 우클릭 §7사람 창",
                    "§fF5 §73인칭에서 내 모션: §f꾸미기 → 내 모션 보기 §8(1인칭 화면을 가려 기본은 꺼짐)")),
                    left(() -> closeThen(p -> mmorpg.fabric.quest.HelpBook.open(p, null))));
        }

        /**
         * 타일 (2026-12-24 (2) 시안 — 칸 둘 × 줄 셋, 큰 그림 · 이름은 바탕 그림 menu_home: 모든 칸이 같은 설명 · 같은 일). tip 은 줄바꿈 (\n) 으로 여러 줄
         */
        private void tile(int c0, int r0, String key, String name, String tip, Runnable run) {
            List<String> lore = new java.util.ArrayList<>(List.of(tip.split("\n")));
            lore.add("");
            lore.add("§e눌러서 열기");
            GuiElement.ClickCallback cb = left(run);
            for (int r = r0; r < r0 + 3; r++) {
                for (int c = c0; c < c0 + 2; c++) set(r, c, VanillaGui.blank(name, lore), cb);
            }
        }

        /** 빠른 단추 (줄 5 · 칸 c — 그림은 바탕에) — 다른 창 · 채팅을 여는 것은 메뉴를 닫고 */
        private void quick(int c, String name, String tip, Consumer<ServerPlayer> run) {
            set(5, c, VanillaGui.blank(name, List.of(tip, "", "§e눌러서 열기")), left(() -> closeThen(run)));
        }

        /** 누름은 모두 칸의 할 일 (가방 자리도 메뉴가 그린 칸 — sgui manipulatePlayerSlots 는 가방을 늘 잠금) */
        @Override
        public boolean onAnyClick(int index, ClickType type, ContainerInput action) {
            return true;
        }

        @Override
        public void onPlayerClose(boolean success) {
            OPEN.remove(sp.getUUID(), this);
            dropBoss();
        }
    }
}
