package mmorpg.fabric.quest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.quest.Theater.Ease;
import mmorpg.fabric.quest.Theater.Prop;
import mmorpg.fabric.quest.Theater.Stage;
import mmorpg.fabric.vanilla.Cutscene;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Brightness;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-24 서재의 큰 책 (사용자 "직업 선택은 해당 사진처럼 하고 싶음" · "책은 3D로 아이콘은 그 위에 2D로 뛰우라고" — 카드 "좌·우클릭 넘김 · Shift 고름", 캐릭터
 * 고르기도 "직업 선택과 같게"): 보는 사람 머리 위 무대 ({@link Theater}) 에 어두운 책장 서재 · 책상 · 블록 모양 3D 책 (tools/book_assets.py — 글자 줄만 있는 종이
 * 쪽) 을 세우고, 책 위에 고를 것의 2D 도트 아이콘을 크게 띄움 (둥둥) · 아래에 이름 (흰 글). 위아래 띠 없이 장면만 ({@link Cutscene.Run#plain}).
 * <ul>
 * <li>좌클릭 = 앞 쪽 · 우클릭 = 다음 쪽 (한 장이 책등을 축으로 넘어가고 아이콘이 책으로 들어갔다 다음 것이 솟음) · Shift = 고르기 · Q · F = 책마다 — 입력은 mixin
 * (GachaCinematicMixin) 이 {@link #input} 으로 넘기고 막음</li>
 * <li>확인 ({@link #ask}): 아이콘이 빛나고 이름이 금빛 · 아래 안내에 물음 — 같은 키를 한 번 더 누르면 됨, 다른 키는 그만둠</li>
 * </ul>
 */
public final class BookScene {
    public enum Key {
        PREV, NEXT, PICK, Q, F
    }

    /** 펼친 쪽 하나 (책 위에 띄우는 것) */
    public interface Spread {
        /** 아이콘 (rpg:theater/book/icon_&lt;이름&gt; — 직업 id · plus · lock · novice) */
        String icon();

        /** 큰 이름 (흰 글) */
        String name();

        /** 작은 글 (이름 아래 — 줄바꿈 가능) */
        default String sub() {
            return "";
        }

        /** 빛 · 고를 때 테두리 색 */
        default int color() {
            return 0xF5D98E;
        }

        /** 아래 안내 (null = 책의 기본 안내) */
        default String hint() {
            return null;
        }
    }

    /** 고르기 · Q · F (앞 · 다음 쪽은 책이 넘김) */
    public interface Keys {
        void key(BookScene b, Key k);
    }

    /** 책 크기 (모델 16 = 한 칸) · 반쪽이 책등에서 들린 각 (V 꼴) */
    static final double K = 1.15, V = 5.0;
    /** 책등의 쪽 윗면 (무대 기준) — 책상 위 */
    static final double BX = 0, BY = 1.32, BZ = 0;
    /** 책상 윗면 (반쪽이 V 로 들린 바깥 가죽 끝 — 1.15 × sin 5° − 0.2875 × cos 5°) */
    static final double TABLE_Y = BY - 0.19;
    /** 책 위 아이콘: 아래 끝 높이 · 크기 (한 칸 = 16 도트) · 둥둥 */
    static final double ICON_Y = BY + 0.42, ICON_Z = BZ - 0.18, ICON_K = 1.45, BOB = 0.05;
    /** 이름 · 작은 글 (카메라 앞 — 책 앞쪽 아래) */
    static final double NAME_Y = BY + 0.06, NAME_Z = BZ + 1.05, NAME_K = 0.62, SUB_K = 0.36;
    /** 한 장 넘기는 틱 · 겉장을 여는 틱 · 무대 수명 */
    static final int FLIP = 12, OPEN_AT = 30, LIFE = 20 * 60 * 60 * 6;
    static final String BOOK = Mmorpg.NS + ":theater/book/";
    static final Brightness SHELF = new Brightness(8, 8), FLOOR = new Brightness(6, 6), TABLE = new Brightness(10, 10);

    private static final Map<UUID, BookScene> ACTIVE = new HashMap<>();
    /** 시험: 지금까지 연 책 · 넘긴 장 */
    public static int opened, flips;

    public final ServerPlayer viewer;
    public final Stage stage;
    final Cutscene.Run run;
    List<Spread> spreads;
    final Keys keys;
    final String defaultHint;
    final Runnable onAbort;
    int index;
    boolean ready;
    boolean flipping;
    int queued;
    boolean closing;
    boolean ended;
    boolean shiftWas;
    Prop left;
    Prop right;
    Prop icon;
    Prop nameText;
    Prop subText;
    int bobAt;
    boolean bobUp;
    Ask asking;

    /** 묻는 중: 같은 키 · 되면 · 물음 글 */
    record Ask(Key key, Runnable yes, String prompt) {}

    private BookScene(ServerPlayer viewer, Stage stage, Cutscene.Run run, List<Spread> spreads, int start, Keys keys, String hint, Runnable onAbort) {
        this.viewer = viewer;
        this.stage = stage;
        this.run = run;
        this.spreads = List.copyOf(spreads);
        this.index = Math.max(0, Math.min(spreads.size() - 1, start));
        this.keys = keys;
        this.defaultHint = hint;
        this.onAbort = onAbort;
    }

    static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (ACTIVE.isEmpty()) return;
            for (BookScene b : new ArrayList<>(ACTIVE.values())) {
                try {
                    b.tick();
                } catch (RuntimeException e) {
                    Mmorpg.LOG.warn("[book] tick", e);
                    b.abort();
                }
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (BookScene b : new ArrayList<>(ACTIVE.values())) b.abort();
            ACTIVE.clear();
        });
    }

    // ------------------------------------------------------------ 바깥에서

    /** 이 사람이 책을 보고 있는지 */
    public static boolean active(ServerPlayer sp) {
        return sp != null && ACTIVE.containsKey(sp.getUUID());
    }

    /** 이 사람의 책 (없으면 null) */
    public static BookScene of(ServerPlayer sp) {
        return sp == null ? null : ACTIVE.get(sp.getUUID());
    }

    /** 누름 (mixin · 시험) — 책을 보고 있으면 받아서 true (원래 동작은 막음) */
    public static boolean input(ServerPlayer sp, Key k) {
        BookScene b = of(sp);
        if (b == null) return false;
        try {
            b.key(k);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[book] key {}", k, e);
        }
        return true;
    }

    /**
     * 책을 펼침: spreads = 펼친 쪽들, start = 처음 펼칠 쪽, hint = 아래 기본 안내, keys = 고르기 · Q · F, onAbort = 고르지 않고 끝남 (나감 · 죽음 · 서버가 멈춤 —
     * 덮기는 keys 가 {@link #close}). 펼 수 없으면 null
     */
    public static BookScene open(ServerPlayer sp, List<Spread> spreads, int start, String hint, Keys keys, Runnable onAbort) {
        if (sp == null || sp.isRemoved() || !sp.isAlive() || spreads.isEmpty() || ACTIVE.containsKey(sp.getUUID()) || Cutscene.watching(sp)
                || Theater.playing(sp)) return null;
        mmorpg.fabric.ui.Forms.close(sp);
        if (sp.containerMenu != sp.inventoryMenu) sp.closeContainer();
        Stage st = Theater.open(sp, LIFE);
        BookScene[] self = new BookScene[1];
        List<Cutscene.Shot> shots = new ArrayList<>();
        shots.add(TheaterScenes.shot(st, TheaterScenes.v(0.3, BY + 1.7, BZ + 5.2), eye(), TheaterScenes.v(0, BY + 0.6, BZ - 1.0), look(), OPEN_AT + 4));
        shots.add(TheaterScenes.shot(st, eye(), eye(), look(), look(), LIFE));
        Cutscene.Run run = Cutscene.playWithoutSelf(sp.level(), List.of(sp), shots, List.of(), () -> {
            BookScene b = self[0];
            if (b != null) b.abort();
        });
        if (run == null) {
            st.end();
            return null;
        }
        run.lockSkip(Integer.MAX_VALUE / 4);
        run.plain();
        BookScene b = new BookScene(sp, st, run, spreads, start, keys, hint, onAbort);
        self[0] = b;
        b.shiftWas = sp.isShiftKeyDown();
        try {
            b.build();
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[book] build", e);
            Cutscene.stop(run, false);
            st.end();
            return null;
        }
        ACTIVE.put(sp.getUUID(), b);
        opened++;
        b.hint(null);
        Mmorpg.LOG.info("[book] open for {} · {} spreads · start {}", sp.getName().getString(), spreads.size(), b.index);
        return b;
    }

    static double[] eye() {
        return TheaterScenes.v(BX, BY + 0.98, BZ + 2.1);
    }

    static double[] look() {
        return TheaterScenes.v(BX, BY + 0.62, BZ - 0.55);
    }

    /** 지금 펼친 쪽 */
    public int index() {
        return index;
    }

    public int count() {
        return spreads.size();
    }

    /** 다 펼쳐져 누를 수 있는지 (겉장을 연 뒤 · 넘기는 중이 아님) */
    public boolean ready() {
        return ready && !flipping && !closing;
    }

    /** 묻는 중인지 */
    public boolean asking() {
        return asking != null;
    }

    public Spread spread() {
        return spreads.get(index);
    }

    // ------------------------------------------------------------ 서재 · 책 세우기

    private Prop part(String model, double roll) {
        Prop p = stage.item(Theater.model(BOOK + model), ItemDisplayContext.NONE, BX, BY, BZ, K);
        p.rot.base[2] = (float) roll;
        p.refresh();
        return p;
    }

    private void build() {
        Stage st = stage;
        st.room();
        BlockState oak = Theater.state("dark_oak_planks", Blocks.OAK_PLANKS);
        BlockState log = Theater.state("dark_oak_log", Blocks.OAK_LOG);
        BlockState shelf = Theater.state("bookshelf", Blocks.OAK_PLANKS);
        BlockState chiseled = Theater.state("chiseled_bookshelf", Blocks.OAK_PLANKS).trySetValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        // 바닥
        for (int x = -7; x < 7; x += 2) {
            for (int z = -6; z < 6; z += 2) st.block(oak, x + 1, -0.25, z + 1, 2, 0.25, 2).light(FLOOR);
        }
        // 뒤 벽 (책장 다섯 줄 · 기둥) · 위 처마
        for (int x = -7; x < 7; x++) {
            boolean pillar = x == -7 || x == -3 || x == 2 || x == 6;
            for (int y = 0; y < 6; y++) {
                BlockState s = pillar ? log : ((x * 7 + y * 3) % 5 == 0 ? chiseled : shelf);
                st.block(s, x + 0.5, y, -3.6, 1, 1, 1).light(SHELF);
            }
        }
        // 옆 벽 (앞쪽은 비움 — 카메라)
        for (int side : new int[] {-1, 1}) {
            for (int z = -3; z < 1; z++) {
                for (int y = 0; y < 6; y++) st.block(z == -1 && y < 3 ? log : shelf, side * 6.5, y, z + 0.5, 1, 1, 1).light(SHELF);
            }
        }
        // 책상 (어두운 나무 — 다리 넷): 윗면 = 반쪽 가죽의 바깥 아래 끝 (책등 띠는 책상 속으로)
        double topY = TABLE_Y;
        st.block(oak, BX, topY - 0.14, BZ - 0.05, 3.6, 0.14, 2.3).light(TABLE);
        for (int sx : new int[] {-1, 1}) {
            for (int sz : new int[] {-1, 1}) st.block(log, BX + sx * 1.6, 0, BZ - 0.05 + sz * 0.95, 0.22, topY - 0.14, 0.22).light(TABLE);
        }
        // 촛대 (책상 양끝)
        BlockState candle = Theater.state("candle", Blocks.TORCH).trySetValue(BlockStateProperties.CANDLES, 3).trySetValue(BlockStateProperties.LIT, true);
        for (int side : new int[] {-1, 1}) st.block(candle, BX + side * 1.5, topY, BZ - 0.75, 0.75, 0.75, 0.75).light(TABLE);
        // 책: 오른쪽 반 + 닫힌 겉장 (왼쪽 반은 겉장을 연 뒤)
        right = part("book_right", V);
        left = part("book_left", -V);
        java.util.Arrays.fill(left.size.base, 0F);
        left.refresh();
        Prop cover = part("book_cover", V);
        int t0 = OPEN_AT;
        cover.turn(t0, 16, 0, 0, 180 - V, Ease.SMOOTH);
        stage.on(t0, () -> {
            stage.sound("item.book.page_turn", BX, BY, BZ, 1.0, 0.7);
            stage.sound("block.enchantment_table.use", BX, BY, BZ, 0.7, 1.2);
            burst(24);
        });
        stage.on(t0 + 14, () -> left.scale(stage.t(), 3, K, Ease.OUT));
        stage.on(t0 + 17, () -> {
            cover.remove();
            ready = true;
            showSpread(true);
        });
        stage.on(6, () -> stage.sound("block.enchantment_table.use", BX, BY, BZ, 0.5, 0.8));
    }

    // ------------------------------------------------------------ 틱 · 누름

    private void tick() {
        if (ended) return;
        if (viewer.isRemoved() || viewer.hasDisconnected() || stage.ended()) {
            abort();
            return;
        }
        boolean sh = viewer.isShiftKeyDown();
        if (sh && !shiftWas) key(Key.PICK);
        shiftWas = sh;
        int t = stage.t();
        ambient(t);
        bob(t);
    }

    private void key(Key k) {
        if (ended || closing) return;
        if (k == Key.Q || k == Key.F) Cutscene.refreshHands(viewer);
        if (!ready || flipping) {
            if (k == Key.NEXT || k == Key.PREV) queued = k == Key.NEXT ? 1 : -1;
            return;
        }
        if (asking != null) {
            Ask a = asking;
            if (k == a.key()) {
                asking = null;
                a.yes().run();
            } else {
                cancelAsk();
            }
            return;
        }
        switch (k) {
            case NEXT -> flip(1);
            case PREV -> flip(-1);
            default -> keys.key(this, k);
        }
    }

    /** 한 장 넘김 (dir 1 = 다음 · −1 = 앞). 끝이면 툭 */
    public void flip(int dir) {
        int to = index + dir;
        if (to < 0 || to >= spreads.size()) {
            stage.sound("item.book.put", BX, BY, BZ, 0.8, 0.6);
            nudge(dir);
            return;
        }
        flipping = true;
        flips++;
        hideSpread();
        int t0 = stage.t() + 1;
        Prop sheet = part("book_sheet", dir > 0 ? V : 180 - V);
        sheet.turn(t0, FLIP, 0, 0, dir > 0 ? 180 - V : V, Ease.SMOOTH);
        stage.sound("item.book.page_turn", BX, BY, BZ, 1.0, 0.9 + Math.random() * 0.25);
        burst(6);
        stage.on(t0 + FLIP, () -> {
            index = to;
            flipping = false;
            showSpread(false);
            int q = queued;
            queued = 0;
            if (q != 0) flip(q);
        });
        stage.on(t0 + FLIP + 2, sheet::remove);
    }

    /** 끝 쪽에서 더 넘기려 함: 반쪽이 살짝 들렸다 내려앉음 */
    private void nudge(int dir) {
        Prop p = dir > 0 ? right : left;
        double base = dir > 0 ? V : -V;
        int t = stage.t() + 1;
        p.turn(t, 3, 0, 0, base + (dir > 0 ? 9 : -9), Ease.OUT).turn(t + 3, 5, 0, 0, base, Ease.SMOOTH);
    }

    /** 쪽을 바꿔 끼움 (캐릭터 칸을 사거나 지운 뒤 — 같은 자리를 다시 띄움) */
    public void reset(List<Spread> next, int at) {
        spreads = List.copyOf(next);
        index = Math.max(0, Math.min(spreads.size() - 1, at));
        asking = null;
        hideSpread();
        stage.on(stage.t() + 5, () -> showSpread(false));
    }

    /** 책 위에 띄움: 아이콘이 책에서 솟고 (빛 가루) · 이름 · 작은 글 */
    private void showSpread(boolean first) {
        Spread s = spreads.get(index);
        int t = stage.t() + 1;
        Prop ic = stage.item(Theater.model(BOOK + "icon_" + s.icon()), ItemDisplayContext.NONE, BX, BY + 0.02, ICON_Z, 0);
        ic.move(t, 10, BX, ICON_Y, ICON_Z, Ease.OUT).scale(t, 10, ICON_K, Ease.BACK);
        icon = ic;
        bobAt = t + 12;
        bobUp = true;
        Vec3 c = new Vec3(BX, ICON_Y + ICON_K * 0.5, ICON_Z);
        int rgb = s.color();
        stage.fx(new DustParticleOptions(rgb, 1.3F), c.x, c.y - 0.3, c.z, 18, 0.35, 0.35, 0.1, 0);
        stage.fx(ParticleTypes.END_ROD, BX, BY + 0.2, ICON_Z, 12, 0.3, 0.15, 0.15, 0.06);
        stage.sound("block.amethyst_block.chime", BX, BY + 0.5, BZ, 0.7, first ? 0.9 : 1.2);
        nameText = stage.textOf(Component.literal(s.name()).withColor(0xFFFFFF), BX, NAME_Y, NAME_Z, 0);
        nameText.scale(t + 2, 4, NAME_K, Ease.OUT);
        String sub = s.sub();
        if (sub != null && !sub.isEmpty()) {
            subText = stage.textOf(Component.literal(sub).withColor(0xBFB6A8), BX, NAME_Y - 0.17, NAME_Z, 0);
            subText.scale(t + 4, 4, SUB_K, Ease.OUT);
        } else subText = null;
        hint(null);
    }

    /** 띄운 것을 거둠: 아이콘이 책으로 들어감 · 글이 사라짐 */
    private void hideSpread() {
        int t = stage.t() + 1;
        if (icon != null) {
            Prop ic = icon;
            ic.move(t, 5, BX, BY + 0.02, ICON_Z, Ease.IN).scale(t, 5, 0, Ease.IN);
            stage.on(t + 6, ic::remove);
            icon = null;
        }
        for (Prop p : new Prop[] {nameText, subText}) {
            if (p == null) continue;
            p.hide(t, 3);
            stage.on(t + 4, p::remove);
        }
        nameText = null;
        subText = null;
    }

    /** 아이콘 둥둥 (위아래 · 살짝 기울기) */
    private void bob(int t) {
        if (icon == null || closing || t < bobAt) return;
        int len = 30;
        double y = ICON_Y + (bobUp ? BOB : -BOB);
        icon.move(t, len, BX, y, ICON_Z, Ease.SMOOTH).turn(t, len, bobUp ? 4 : -4, 0, 0, Ease.SMOOTH);
        bobUp = !bobUp;
        bobAt = t + len;
    }

    /** 아래 안내 (null = 이 쪽의 안내 · 없으면 책의 기본 안내) */
    public void hint(String text) {
        String h = text;
        if (h == null) h = spreads.get(index).hint();
        if (h == null) h = defaultHint;
        run.bar(Component.literal(h).withColor(0xD8D2C4));
    }

    // ------------------------------------------------------------ 물음 · 끝

    /** 확인: 아이콘이 빛나고 이름이 금빛 · 아래 안내에 물음 → 같은 키를 한 번 더 누르면 yes (다른 키는 그만둠) */
    public void ask(Key key, String prompt, Runnable yes) {
        asking = new Ask(key, yes, prompt);
        run.bar(Component.literal(prompt).withColor(0xFF9A7A));
        Spread s = spreads.get(index);
        if (icon != null) {
            icon.outline(s.color());
            int t = stage.t() + 1;
            icon.scale(t, 3, ICON_K * 1.12, Ease.OUT).scale(t + 3, 5, ICON_K, Ease.SMOOTH);
        }
        setName(s.name(), 0xFFD45C);
        stage.sound("block.note_block.bell", BX, BY + 0.5, BZ, 0.8, 1.2);
    }

    private void cancelAsk() {
        asking = null;
        if (icon != null) icon.noOutline();
        setName(spreads.get(index).name(), 0xFFFFFF);
        hint(null);
        stage.sound("item.book.page_turn", BX, BY, BZ, 0.5, 1.4);
    }

    private void setName(String s, int rgb) {
        if (nameText != null && nameText.e instanceof eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement t) {
            t.setText(Component.literal(s).withColor(rgb));
        }
    }

    /** 책을 덮고 끝냄 (glow = 고른 것이 빛나는 색 — 0 이면 그냥): after 는 카메라가 돌아온 뒤 */
    public void close(int glow, Runnable after) {
        if (closing || ended) return;
        closing = true;
        asking = null;
        int t = stage.t() + 1;
        int wait = 6;
        if (glow != 0) {
            left.outline(glow);
            right.outline(glow);
            if (icon != null) {
                icon.outline(glow);
                icon.move(t, 16, BX, ICON_Y + 0.35, ICON_Z, Ease.OUT).turn(t, 16, 360, 0, 0, Ease.OUT).scale(t, 16, ICON_K * 1.15, Ease.OUT);
            }
            setName(spreads.get(index).name(), 0xFFD45C);
            stage.sound("ui.toast.challenge_complete", BX, BY, BZ, 0.8, 1.0);
            stage.sound("block.beacon.activate", BX, BY, BZ, 1.0, 1.3);
            Vec3 c = new Vec3(BX, ICON_Y + ICON_K * 0.5, ICON_Z);
            for (int k = 0; k < 5; k++) stage.on(t + k * 4, () -> burst(14));
            stage.on(t + 4, () -> {
                stage.fx(ParticleTypes.TOTEM_OF_UNDYING, c.x, c.y, c.z, 70, 0.6, 0.6, 0.3, 0.5);
                stage.fx(ParticleTypes.END_ROD, c.x, c.y, c.z, 34, 0.6, 0.6, 0.3, 0.12);
                stage.fx(new DustParticleOptions(glow, 1.6F), c.x, c.y, c.z, 40, 0.7, 0.7, 0.3, 0);
            });
            wait = 44;
        } else {
            stage.sound("item.book.put", BX, BY, BZ, 1.0, 0.7);
        }
        stage.on(t + wait, () -> finish(after));
    }

    private void finish(Runnable after) {
        if (ended) return;
        ended = true;
        ACTIVE.remove(viewer.getUUID(), this);
        Cutscene.stop(run, false);
        stage.end();
        Mmorpg.LOG.info("[book] closed for {} at {}", viewer.getName().getString(), index);
        if (after != null) {
            try {
                after.run();
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[book] after", e);
            }
        }
    }

    /** 고르지 않고 끝남 (나감 · 죽음 · 장면이 밖에서 멈춤 · 서버가 멈춤) */
    public void abort() {
        if (ended) return;
        ended = true;
        ACTIVE.remove(viewer.getUUID(), this);
        Cutscene.stop(run, false);
        stage.end();
        Mmorpg.LOG.info("[book] aborted for {}", viewer.getName().getString());
        if (onAbort != null) {
            try {
                onAbort.run();
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[book] abort", e);
            }
        }
    }

    // ------------------------------------------------------------ 둘레 효과

    /** 책장의 글자가 책으로 날아듦 (n 개) */
    void burst(int n) {
        for (int i = 0; i < n; i++) {
            double dx = (Math.random() - 0.5) * 3.4;
            double dy = 0.6 + Math.random() * 1.8;
            double dz = -1.3 - Math.random() * 1.8;
            stage.fx(ParticleTypes.ENCHANT, BX, BY + 0.05, BZ, 0, dx, dy, dz, 1.0);
        }
    }

    private void ambient(int t) {
        if (t % 4 == 0) burst(1);
        if (t % 5 == 0) {
            double topY = TABLE_Y;
            for (int side : new int[] {-1, 1}) stage.fx(ParticleTypes.SMALL_FLAME, BX + side * 1.5, topY + 0.52, BZ - 0.75, 1, 0.05, 0.01, 0.05, 0.002);
        }
        if (icon != null && t % 7 == 0) {
            Spread s = spreads.get(index);
            double x = BX + (Math.random() - 0.5) * ICON_K;
            double y = ICON_Y + Math.random() * ICON_K;
            stage.fx(new DustParticleOptions(s.color(), 0.7F), x, y, ICON_Z - 0.05, 1, 0.02, 0.02, 0.02, 0);
        }
    }

    /** 시험: 펼친 책 수 */
    public static int activeCount() {
        return ACTIVE.size();
    }
}
