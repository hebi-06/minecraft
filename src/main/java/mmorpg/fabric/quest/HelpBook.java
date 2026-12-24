package mmorpg.fabric.quest;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.elements.GuiElement;
import eu.pb4.sgui.api.elements.SimpleGuiElement;
import eu.pb4.sgui.api.gui.SimpleGui;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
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
                    "§e①§f 한마당 대장간의 §e군나르§f에게 말 걸기",
                    "§e②§f 「제작」 쪽에서 만들 무기 (레벨 · 종류) 고르기",
                    "§e③§f 재료 = §a몬스터 전리품§f + §7실버 §f→ 만들기",
                    "§7품질 0 ~ 100% 무작위 — 높을수록 주옵션이 커요",
                    "§6무기는 퀘스트가 주지 않아요 — 직접 만들어요")),
            new Page("smith_more", "대장간 · 강화 · 레벨 · 분해", VanillaGui.Bg.BOOK_SMITH_MORE, List.of(
                    "§e①§f 강화 §6+1 ~ +10 §7— 강화석 · 실버로 더 세게",
                    "§e②§f 레벨 올리기 §7— 영웅 30 → 40 · 초월 40 → 60",
                    "§e③§f 장비 분해 §7— 안 쓰는 갑옷 · 큐브 → §6골드",
                    "§7모두 대장장이 군나르의 창 — 위 칸으로 바꿔요",
                    "")),
            new Page("runesmith", "룬술사 · 룬 갈기", VanillaGui.Bg.BOOK_RUNESMITH, List.of(
                    "§e①§f 룬술사 §d에이빈드 §7(한마당 · 밀밭 이동 공방)",
                    "§e②§f 안 쓰는 룬을 갈면 §d룬 조각",
                    "§e③§f 조각을 모아 §6룬 뽑기권 · 고급 뽑기권",
                    "§7뽑기권은 Shift + F 메뉴 → 「뽑기」에서",
                    "")),
            new Page("runes", "룬 · 직업 스킬", VanillaGui.Bg.BOOK_RUNES, List.of(
                    "§fF §7= 룬 모드 — 숫자 §f1 ~ 8 §7로 룬 스킬",
                    "§7재사용 대기 = 칸이 어두워지고 남은 초가 떠요",
                    "§7직업 스킬 = §f우클릭 · ⇧우클릭 · ⇧좌클릭 · ⇧⇧ · Q · ⇧Q",
                    "§7룬 · 스킬은 메뉴 → 「스킬」에서 칸에 끼워요",
                    "")),
            new Page("equip", "장비 · 장신구", VanillaGui.Bg.BOOK_EQUIP, List.of(
                    "§fShift + F §7→ §b장비 §7— 가방의 것을 누르면 입어요",
                    "§b갑옷 넷 §7= 방어력 · 체력 (상자 · 보스 · 큐브)",
                    "§6장신구 §7(반지 · 목걸이 · 귀걸이 · 팔찌) = 스탯",
                    "§7무기는 9번 칸 — 장비 칸의 무기를 들어요",
                    "")),
            new Page("relic", "아티팩트 판", VanillaGui.Bg.BOOK_RELIC, List.of(
                    "§fShift + F §7→ §6아티팩트 판 §7(3 × 3)",
                    "§7가방의 아티팩트를 누르면 판에 꽂혀요",
                    "§e같은 계열§7을 가로 · 세로로 이으면 §e단계§7가 켜져요",
                    "§7칸마다 스탯 줄을 고르고, 켜진 패시브가 붙어요",
                    "")),
            new Page("stats", "스탯 · 스탯 트리", VanillaGui.Bg.BOOK_STATS, List.of(
                    "§c힘 §e민첩 §a체력 §b마력 §7— 레벨이 오르면 점이 생겨요",
                    "§7메뉴 → 「스탯」에서 찍어요 (무기마다 쓰는 스탯)",
                    "§a스탯 트리 §7— 스탯이 쌓이면 칸 · 갈래가 열려요",
                    "§7잘못 찍었으면 스탯 쪽에서 초기화",
                    "")),
            new Page("board", "의뢰 게시판", VanillaGui.Bg.BOOK_BOARD, List.of(
                    "§7섬마다 마을 이동 지점 곁에 §a의뢰 게시판",
                    "§6한 번 의뢰 §7— 그 섬 몬스터 · 보스 (끝내면 사라짐)",
                    "§a반복 의뢰 §7둘 — 전리품 모으기 (10분마다 다시)",
                    "§7레벨이 모자라면 게시판 의뢰로 채워요",
                    "")),
            new Page("travel", "이동", VanillaGui.Bg.BOOK_TRAVEL, List.of(
                    "§e①§f 이동 지점 §7— 섬마다 있는 빛나는 돌",
                    "§e②§f 섬 안 이동 §7— 메뉴 → 「이동」 (마을 · 항구 · 사냥터)",
                    "§e③§f 항구의 §b뱃사공 §7— 세계 지도로 다른 섬",
                    "§7길 안내 화살표는 퀘스트 창에서 켜고 꺼요",
                    "")),
            new Page("boss", "보스 제단", VanillaGui.Bg.BOOK_BOSS, List.of(
                    "§7원 안에서 도전하면 §c결계§7가 닫혀요",
                    "§7파티가 있으면 파티원 모두 원 안에서",
                    "§6재사용 대기는 사람마다 §7— 잡은 사람만 기다려요",
                    "§7기다리는 사람은 도와줘도 그 싸움 보상이 없어요",
                    "")),
            new Page("people", "사람과 함께", VanillaGui.Bg.BOOK_PEOPLE, List.of(
                    "§7다른 플레이어를 §fShift + 우클릭 §7(일반 모드)",
                    "§b친구 · §a파티 · §c결투 · §6거래 §7창이 열려요",
                    "§7파티로 보스를 잡으면 기여도대로 덤",
                    "§7/파티 · /친구 명령어도 있어요",
                    "")),
            new Page("market", "장터 · 뽑기 · 창고", VanillaGui.Bg.BOOK_MARKET, List.of(
                    "§6장터 §7— 다른 사람이 올린 물건을 사고팔기",
                    "§d뽑기 §7— 뽑기권으로 룬 뽑기",
                    "§b창고 §7— 큰 상자 여러 개 (늘릴 수 있어요)",
                    "§c쓰레기통 §7— 넣고 닫으면 지워져요",
                    "§7모두 Shift + F 메뉴 홈에서")));

    /** 목록 칸 차례 (tools/guide_book.py INDEX 와 같음) · 칸 (줄 0 · 2 · 4 × 칸 0 · 2 · 5 · 7 — 둘 × 둘) */
    static final List<String> INDEX = List.of("smith", "smith_more", "runesmith", "runes", "equip", "relic", "stats", "board", "travel", "boss", "people",
            "market");
    static final int[] INDEX_COLS = {0, 2, 5, 7};

    private static final Map<UUID, Gui> OPEN = new ConcurrentHashMap<>();

    static void init() {
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> OPEN.remove(h.player.getUUID()));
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
                t.text(X, 0, at.title(), VanillaGui.GOLD);
                t.right(RIGHT, 0, (n + 1) + "/" + INDEX.size(), VanillaGui.MUTED);
                for (int i = 0; i < at.lines().size() && i < LINE_D.length; i++) {
                    VanillaTalk.smallText(t, X, LINE_D[i], at.lines().get(i), VanillaGui.CREAM, RIGHT - X);
                }
                // 그림 판 칸: 설명 상자 없는 빈 칸 (누르면 아무것도 안 함)
                for (int i = 0; i < 54; i++) setSlot(i, new SimpleGuiElement(VanillaTalk.hidden(mmorpg.fabric.ui.UiIcons.blank()), (a, b, c, d) -> {}));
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
