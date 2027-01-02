package mmorpg.fabric.quest;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.elements.GuiElement;
import eu.pb4.sgui.api.elements.SimpleGuiElement;
import eu.pb4.sgui.api.gui.SimpleGui;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.ui.Forms;
import mmorpg.fabric.vanilla.VanillaGui;
import mmorpg.fabric.vanilla.VanillaTalk;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

/**
 * 2026-12-24 그림 안내서 (사용자 "사람들은 기능이 어떤 것이 있는지 모른다 말이야 그런걸 하나하나 자세히 그림 같은걸로 알려줘야 한다" · "우리 대장간 있는거 몰라
 * 사람들"): 기능마다 한 쪽 — 그림 판 (tools/guide_book.py 가 그린 바탕 book/book_&lt;쪽&gt;) · 설명 다섯 줄 (서버 글자) · 단추 (◀ ▶ · 목록 · 닫기).
 * 목록 쪽 = 칸 열둘 (그림 · 이름 — 누르면 그 쪽). 여는 곳: Shift + F 메뉴 홈의 「안내서」 단추 · /안내서 [쪽] · 튜토리얼 걸음의 [그림 보기] ·
 * 대장간 튜토리얼 퀘스트 (GuideQuests).
 */
public final class HelpBook {
    private HelpBook() {}

    /** 쪽: id · 제목 · 바탕 · 설명 줄 (§ 색 — 기본 크림) */
    public record Page(String id, String title, VanillaGui.Bg bg, List<String> lines) {}

    /** 설명 줄 자리 (VanillaGui.LINES — 설명 판 y 120 ~ 192) · 단추 줄 */
    static final int[] LINE_D = {125, 137, 149, 161, 173};
    static final int BAR_D = 196;
    static final int X = 10, RIGHT = 166;

    public static final List<Page> PAGES = List.of(
            new Page("smith", "대장간 · 무기 만들기", VanillaGui.Bg.BOOK_SMITH, List.of(
                    "§e1. §f대장간 §e군나르§f에게 말 걸기",
                    "§e2. §f「제작」에서 무기 고르기",
                    "§e3. §f§a전리품§f + §7실버 §f→ 만들기",
                    "§7품질 0 ~ 100% (높을수록 셈)",
                    "§6무기는 직접 만들어요")),
            new Page("smith_more", "대장간 · 강화 · 레벨 · 분해", VanillaGui.Bg.BOOK_SMITH_MORE, List.of(
                    "§e1. §f강화 §6+1 → 끝없이 §7(강화석)",
                    "§e2. §f레벨 올리기 §7(영웅 · 초월)",
                    "§e3. §f분해 §7— 안 쓰는 것 → §6골드",
                    "§7모두 군나르의 창에서",
                    "")),
            new Page("runesmith", "룬술사 · 룬 갈기", VanillaGui.Bg.BOOK_RUNESMITH, List.of(
                    "§e1. §f룬술사 §d에이빈드",
                    "§e2. §f안 쓰는 룬 → §d룬 조각",
                    "§e3. §f조각 → §6룬 뽑기권",
                    "§7뽑기는 메뉴 → 「뽑기」",
                    "")),
            new Page("runes", "룬 · 직업 스킬", VanillaGui.Bg.BOOK_RUNES, List.of(
                    "§fF §7= 룬 모드 · §f1 ~ " + mmorpg.fabric.rune.SkillBar.SIZE + " §7룬 스킬",
                    "§7쓰고 나면 칸에 남은 초",
                    "§7직업 스킬 = §f우클릭 · Q §7등",
                    "§7메뉴 → 「스킬」에서 끼워요",
                    "")),
            new Page("equip", "장비 · 장신구", VanillaGui.Bg.BOOK_EQUIP, List.of(
                    "§fShift + F §7→ §b장비",
                    "§7가방의 것을 누르면 입어요",
                    "§b갑옷 §7= 방어력 · 체력",
                    "§6장신구 §7= 스탯 (반지 · 목걸이)",
                    "§7무기는 9번 칸")),
            new Page("relic", "아티팩트 판", VanillaGui.Bg.BOOK_RELIC, List.of(
                    "§fShift + F §7→ §6아티팩트 판",
                    "§7가방의 돌을 누르면 꽂혀요",
                    "§e같은 계열§7을 이으면 §e단계 켜짐",
                    "§7칸마다 스탯 · 패시브",
                    "")),
            new Page("stats", "스탯 · 스탯 트리", VanillaGui.Bg.BOOK_STATS, List.of(
                    "§c힘 §e민첩 §a체력 §b마력",
                    "§7레벨이 오르면 점 → 「스탯」",
                    "§a스탯 트리 §7— 쌓이면 열려요",
                    "§7잘못 찍었으면 초기화",
                    "")),
            new Page("board", "의뢰 게시판", VanillaGui.Bg.BOOK_BOARD, List.of(
                    "§7섬마다 마을의 §a의뢰 게시판",
                    "§6한 번 의뢰 §7— 몬스터 · 보스",
                    "§a반복 의뢰 §7— 10분마다",
                    "§7레벨이 모자라면 게시판!",
                    "")),
            new Page("travel", "이동", VanillaGui.Bg.BOOK_TRAVEL, List.of(
                    "§e1. §f이동 지점 §7(빛나는 돌)",
                    "§e2. §f메뉴 → 「이동」 §7섬 안",
                    "§e3. §f항구 §b뱃사공 §7→ 다른 섬",
                    "§7길 안내는 퀘스트 창에서",
                    "")),
            new Page("boss", "보스 제단", VanillaGui.Bg.BOOK_BOSS, List.of(
                    "§7원 안에서 도전 → §c결계",
                    "§7파티는 모두 원 안에서",
                    "§6재사용 대기는 사람마다",
                    "§7대기 중엔 도와도 보상 없음",
                    "§a묘비 곁에 10초 §7→ 동료 부활")),
            new Page("people", "사람과 함께", VanillaGui.Bg.BOOK_PEOPLE, List.of(
                    "§7사람을 §fShift + 우클릭",
                    "§b친구 · §a파티 · §c결투 · §6거래",
                    "§7파티로 잡으면 덤 보상",
                    "§7/파티 · /친구 도 있어요",
                    "")),
            new Page("market", "장터 · 뽑기 · 창고", VanillaGui.Bg.BOOK_MARKET, List.of(
                    "§6장터 §7— 사고팔기",
                    "§d뽑기 §7— 뽑기권으로 룬",
                    "§b창고 §7— 큰 상자 (늘림)",
                    "§c쓰레기통 §7— 넣고 닫으면 삭제",
                    "§7모두 메뉴 홈에서")));

    /** 목록 칸 차례 (tools/guide_book.py INDEX 와 같음) · 칸 (줄 0 · 2 · 4 × 칸 0 · 2 · 5 · 7 — 둘 × 둘) */
    static final List<String> INDEX = List.of("smith", "smith_more", "runesmith", "runes", "equip", "relic", "stats", "board", "travel", "boss", "people",
            "market");
    static final int[] INDEX_COLS = {0, 2, 5, 7};

    private static final Map<UUID, Gui> OPEN = new ConcurrentHashMap<>();

    static void init() {
        mmorpg.fabric.RpgLeave.register((h, s) -> OPEN.remove(h.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> OPEN.clear());
        CommandRegistrationCallback.EVENT.register((d, access, env) -> {
            for (String name : List.of("안내서", "도움말", "guide")) {
                d.register(Commands.literal(name).executes(c -> {
                    open(c.getSource().getPlayerOrException(), null);
                    return 1;
                }).then(Commands.argument("page", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c -> {
                    open(c.getSource().getPlayerOrException(), com.mojang.brigadier.arguments.StringArgumentType.getString(c, "page"));
                    return 1;
                })));
            }
        });
    }

    public static Page page(String id) {
        for (Page p : PAGES) if (p.id().equals(id)) return p;
        return null;
    }

    /** 열기 (id = 쪽 — null · 없는 쪽이면 목록) */
    public static void open(ServerPlayer sp, String id) {
        if (sp == null || sp.isRemoved() || Forms.HEADLESS.contains(sp.getUUID())) return;
        Gui g = OPEN.get(sp.getUUID());
        if (g == null || !g.isOpen()) {
            g = new Gui(sp);
            g.at = page(id);
            g.render();
            OPEN.put(sp.getUUID(), g);
            g.open();
        } else {
            g.at = page(id);
            g.render();
        }
        SkillFx.playFor(sp, "item.book.page_turn", 1.0, 0.8);
    }

    /** 열린 안내서 (시험 — 없으면 null) */
    public static Gui current(ServerPlayer sp) {
        Gui g = sp == null ? null : OPEN.get(sp.getUUID());
        return g != null && g.isOpen() ? g : null;
    }

    /** 채팅의 [그림 보기] (누르면 /안내서 쪽) */
    public static Component link(String id) {
        Page p = page(id);
        String label = "§b§n[그림 보기" + (p == null ? "" : " — " + p.title()) + "]";
        return Component.literal(label).withStyle(Style.EMPTY.withClickEvent(new ClickEvent.RunCommand("/안내서 " + id))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal("§f누르면 그림 안내서가 열려요"))));
    }

    /** 쪽 → 연출 (TheaterScenes — 없으면 null) */
    static String sceneOf(String page) {
        return switch (page == null ? "" : page) {
            case "smith", "smith_more" -> TheaterScenes.SMITH;
            case "equip" -> TheaterScenes.EQUIP;
            case "relic" -> TheaterScenes.RELIC;
            case "people" -> TheaterScenes.PEOPLE;
            case "runes" -> TheaterScenes.RUNES;
            case "runesmith" -> TheaterScenes.GRIND;
            case "stats" -> TheaterScenes.STATS;
            case "board" -> TheaterScenes.BOARD;
            case "travel" -> TheaterScenes.TRAVEL;
            case "boss" -> TheaterScenes.BOSS;
            case "market" -> TheaterScenes.MARKET;
            default -> null;
        };
    }

    public static final class Gui extends SimpleGui {
        final ServerPlayer sp;
        Page at;

        Gui(ServerPlayer sp) {
            super(MenuType.GENERIC_9x6, sp, true);
            this.sp = sp;
            setLockPlayerInventory(true);
        }

        /** 시험: 지금 쪽 (목록이면 "index") */
        public String pageId() {
            return at == null ? "index" : at.id();
        }

        void render() {
            for (int i = 0; i < 90; i++) clearSlot(i);
            VanillaGui.Title t = new VanillaGui.Title().background(at == null ? VanillaGui.Bg.BOOK_INDEX : at.bg());
            if (at == null) {
                t.text(X, 0, "그림 안내서", VanillaGui.GOLD);
                t.right(RIGHT, 0, "칸을 눌러 보세요", VanillaGui.MUTED);
                for (int i = 0; i < INDEX.size(); i++) {
                    Page p = page(INDEX.get(i));
                    if (p == null) continue;
                    int r0 = 2 * (i / 4), c0 = INDEX_COLS[i % 4];
                    GuiElement.ClickCallback cb = (idx, type, action, g) -> {
                        if (type.isLeft || type.isRight) {
                            at = p;
                            SkillFx.playFor(sp, "item.book.page_turn", 1.1, 0.7);
                            render();
                        }
                    };
                    for (int r = r0; r < r0 + 2; r++) {
                        for (int c = c0; c < c0 + 2; c++) {
                            ItemStack st = VanillaGui.named(mmorpg.fabric.ui.UiIcons.blank(), "§e" + p.title(), List.of("§7" + p.lines().get(0).replaceAll("§.", ""), "",
                                    "§e눌러서 보기"));
                            setSlot(r * 9 + c, new SimpleGuiElement(st, cb));
                        }
                    }
                }
                VanillaTalk.smallText(t, X, LINE_D[1], "§f칸을 누르면 §e그 기능의 그림 설명§f이 열려요", VanillaGui.CREAM, RIGHT - X);
                VanillaTalk.smallText(t, X, LINE_D[2], "§7Shift + F 메뉴 → 「안내서」 · §f/안내서", VanillaGui.CREAM, RIGHT - X);
                VanillaTalk.smallText(t, X, LINE_D[3], "§7처음 튜토리얼은 §f/튜토리얼", VanillaGui.CREAM, RIGHT - X);
            } else {
                int n = INDEX.indexOf(at.id());
                String scene = sceneOf(at.id());
                t.text(X, 0, at.title(), VanillaGui.GOLD);
                t.right(RIGHT, 0, scene != null ? "▶ 연출" : (n + 1) + "/" + INDEX.size(), scene != null ? VanillaGui.GOLD : VanillaGui.MUTED);
                for (int i = 0; i < at.lines().size() && i < LINE_D.length; i++) {
                    VanillaTalk.smallText(t, X, LINE_D[i], at.lines().get(i), VanillaGui.CREAM, RIGHT - X);
                }
                if (scene != null) {
                    // 2026-12-24 (2) 그림 판을 누르면 연출 (TheaterScenes — 다시 볼 때는 Shift 로 건너뜀)
                    GuiElement.ClickCallback play = (idx, type, action, g) -> {
                        if (!type.isLeft && !type.isRight) return;
                        close();
                        Tasks.later(2, () -> {
                            if (sp.isRemoved()) return;
                            // 2026-12-24 (3) 장면을 보는 사람은 맞지 않음 — 싸우는 중에는 다시 보기 막음
                            if (!TheaterScenes.calm(sp)) sp.sendSystemMessage(net.minecraft.network.chat.Component.literal("§c싸우는 중에는 연출을 볼 수 없습니다"));
                            else TheaterScenes.play(sp, scene, null);
                        });
                    };
                    ItemStack st = VanillaGui.named(mmorpg.fabric.ui.UiIcons.blank(), "§e▶ 연출로 보기", List.of("§7움직이는 장면으로 보여 줘요", "§8다시 볼 때는 Shift 로 건너뜀"));
                    for (int i = 0; i < 45; i++) setSlot(i, new SimpleGuiElement(st, play));
                    for (int i = 45; i < 54; i++) setSlot(i, new SimpleGuiElement(VanillaTalk.hidden(mmorpg.fabric.ui.UiIcons.blank()), (a, b, c, d) -> {}));
                } else {
                    // 그림 판 칸: 설명 상자 없는 빈 칸 (누르면 아무것도 안 함)
                    for (int i = 0; i < 54; i++) setSlot(i, new SimpleGuiElement(VanillaTalk.hidden(mmorpg.fabric.ui.UiIcons.blank()), (a, b, c, d) -> {}));
                }
            }
            boolean page = at != null;
            t.center(16, BAR_D, "◀", page ? VanillaGui.CREAM : VanillaGui.DIM);
            t.center(34, BAR_D, "▶", page ? VanillaGui.CREAM : VanillaGui.DIM);
            t.center(96, BAR_D, page ? "목록" : "그림 안내서", page ? VanillaGui.GOLD : VanillaGui.DIM);
            t.center(158, BAR_D, "X", VanillaGui.RED);
            bar(0, 0, page ? "이전 쪽" : null, () -> turn(-1));
            bar(1, 1, page ? "다음 쪽" : null, () -> turn(1));
            bar(2, 7, page ? "목록으로" : null, () -> {
                at = null;
                SkillFx.playFor(sp, "item.book.page_turn", 0.9, 0.7);
                render();
            });
            bar(8, 8, "닫기", this::close);
            // 가방 줄 (설명 판 자리): 빈 칸
            for (int i = 54; i < 81; i++) setSlot(i, new SimpleGuiElement(VanillaTalk.hidden(mmorpg.fabric.ui.UiIcons.blank()), (a, b, c, d) -> {}));
            setTitle(t.build());
        }

        private void turn(int by) {
            if (at == null) return;
            int n = INDEX.indexOf(at.id());
            at = page(INDEX.get(Math.floorMod(n + by, INDEX.size())));
            SkillFx.playFor(sp, "item.book.page_turn", 1.2, 0.6);
            render();
        }

        private void bar(int from, int to, String tip, Runnable run) {
            GuiElement.ClickCallback cb = (idx, type, action, g) -> {
                if (type.isLeft || type.isRight) run.run();
            };
            for (int c = from; c <= to; c++) {
                ItemStack st = mmorpg.fabric.ui.UiIcons.blank();
                st = tip == null ? VanillaTalk.hidden(st) : VanillaGui.named(st, tip, List.of());
                setSlot(81 + c, new SimpleGuiElement(st, cb));
            }
        }

        @Override
        public boolean onAnyClick(int index, ClickType type, ContainerInput action) {
            return true;
        }

        @Override
        public void onPlayerClose(boolean success) {
            OPEN.remove(sp.getUUID(), this);
        }
    }
}
