package mmorpg.fabric.quest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntConsumer;

import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.quest.Theater.Ease;
import mmorpg.fabric.quest.Theater.Prop;
import mmorpg.fabric.quest.Theater.Stage;
import mmorpg.fabric.vanilla.Cutscene;
import mmorpg.fabric.vanilla.RigActor;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-24 서재의 큰 책 (사용자 "직업 선택은 해당 사진처럼 하고 싶음" · 카드 "좌·우클릭 넘김 · Shift 고름" — 캐릭터 고르기도 "직업 선택과 같게"): 보는 사람 머리 위
 * 무대 ({@link Theater}) 에 책장 서재 · 독서대 · 펼친 큰 책을 세우고 카메라 ({@link Cutscene}) 가 책을 내려다봄. 쪽은 그림 판 (tools/book_assets.py) 이고 넘길 때 한
 * 장이 책등을 축으로 넘어감.
 * <ul>
 * <li>좌클릭 = 앞 쪽 · 우클릭 = 다음 쪽 (넘기는 중이면 하나 기다림) · Shift = 고르기 · Q · F = 책마다 (캐릭터 지우기 · 덮기) — 들어온 입력은
 * mixin (GachaCinematicMixin) 이 {@link #input} 으로 넘기고 막음</li>
 * <li>펼친 쪽마다 {@link Spread}: 왼쪽 · 오른쪽 그림, 위 띠 제목, 아래 띠 안내, 다 펼쳐지면 위에 올리는 것 (글 · 책 위의 혼 — 내 모습)</li>
 * <li>확인 ({@link #ask}): 쪽에 붉은 도장 · 아래 띠에 물음 — 같은 키를 한 번 더 누르면 됨, 다른 키는 그만둠</li>
 * </ul>
 */
public final class BookScene {
    public enum Key {
        PREV, NEXT, PICK, Q, F
    }

    /** 펼친 쪽 하나 */
    public interface Spread {
        /** 왼쪽 쪽 그림 (rpg:theater/book/&lt;이름&gt;) */
        String left();

        /** 오른쪽 쪽 그림 */
        String right();

        /** 위 띠 가운데 제목 */
        default String title() {
            return "";
        }

        /** 아래 띠 안내 (null = 책의 기본 안내) */
        default String hint() {
            return null;
        }

        /** 다 펼쳐졌을 때 (글 · 혼 — {@link #overlay} · {@link #spirit}) */
        default void shown(BookScene b) {}
    }

    /** 고르기 · Q · F (앞 · 다음 쪽은 책이 넘김) */
    public interface Keys {
        void key(BookScene b, Key k);
    }

    /** 책이 기운 각 (먼 쪽이 위 — 도) */
    static final double TILT = 22.0;
    /** 쪽 크기 (모델 너비 16 = 한 칸 → K 칸) · 쪽 너비 · 높이 */
    static final double K = 0.9, PW = K, PH = K * 22 / 16.0;
    /** 책등 가운데 (쪽 윗면 — 무대 기준) */
    static final double BX = 0, BY = 1.30, BZ = 0;
    /** 한 장 넘기는 틱 · 겉장을 여는 틱 · 무대 수명 */
    static final int FLIP = 12, OPEN_AT = 34, LIFE = 20 * 60 * 60 * 6;
    /** 책 위의 혼 (내 모습): 발 자리 · 크기 */
    static final double SPIRIT_Y = BY + 0.42, SPIRIT_Z = BZ - 1.05;
    static final float SPIRIT_K = 0.58F;
    static final String PAGE = Mmorpg.NS + ":theater/book/";

    private static final Map<UUID, BookScene> ACTIVE = new HashMap<>();
    /** 시험: 지금까지 연 책 · 넘긴 장 */
    public static int opened, flips;

    public final ServerPlayer viewer;
    public final Stage stage;
    final Cutscene.Run run;
    final List<Spread> spreads;
    final Keys keys;
    final String cover;
    final String defaultHint;
    final Runnable onAbort;
    int index;
    boolean ready;
    boolean flipping;
    int queued;
    boolean closing;
    boolean ended;
    boolean shiftWas;
    Prop leftPage;
    Prop rightPage;
    Prop leftStack;
    Prop leftCover;
    final List<Prop> overlay = new ArrayList<>();
    RigActor spirit;
    Spirit spiritDef;
    int spiritNext;
    int spiritStep;
    Ask asking;
    Prop seal;

    /** 혼의 동작 고리: 무기 모델 · 빛 색 · 동작들 · 동작마다 효과 (k = 몇 번째 동작) */
    public record Spirit(String weapon, int glow, List<String> motions, IntConsumer fx) {}

    /** 묻는 중: 같은 키 · 되면 · 물음 글 */
    record Ask(Key key, Runnable yes, String prompt) {}

    private BookScene(ServerPlayer viewer, Stage stage, Cutscene.Run run, List<Spread> spreads, int start, Keys keys, String cover, String hint, Runnable onAbort) {
        this.viewer = viewer;
        this.stage = stage;
        this.run = run;
        this.spreads = List.copyOf(spreads);
        this.index = Math.max(0, Math.min(spreads.size() - 1, start));
        this.keys = keys;
        this.cover = cover;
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
     * 책을 펼침: cover = 겉장 그림 (cover_job · cover_char), spreads = 펼친 쪽들, start = 처음 펼칠 쪽, hint = 아래 띠 기본 안내, onAbort = 고르지 않고 끝남 (나감 ·
     * 죽음 · 서버가 멈춤 — 덮기 (F) 는 책마다 keys 가 {@link #close}). 펼 수 없으면 null
     */
    public static BookScene open(ServerPlayer sp, String cover, List<Spread> spreads, int start, String hint, Keys keys, Runnable onAbort) {
        if (sp == null || sp.isRemoved() || !sp.isAlive() || spreads.isEmpty() || ACTIVE.containsKey(sp.getUUID()) || Cutscene.watching(sp)
                || Theater.playing(sp)) return null;
        mmorpg.fabric.ui.Forms.close(sp);
        if (sp.containerMenu != sp.inventoryMenu) sp.closeContainer();
        Stage st = Theater.open(sp, LIFE);
        BookScene[] self = new BookScene[1];
        List<Cutscene.Shot> shots = new ArrayList<>();
        shots.add(TheaterScenes.shot(st, TheaterScenes.v(0.4, BY + 2.1, BZ + 4.6), eye(), TheaterScenes.v(0, BY + 0.5, BZ - 1.2), look(), OPEN_AT + 6));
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
        BookScene b = new BookScene(sp, st, run, spreads, start, keys, cover, hint, onAbort);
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
        b.title(spreads.get(b.index).title());
        b.hint(null);
        Mmorpg.LOG.info("[book] open {} for {} · {} spreads · start {}", cover, sp.getName().getString(), spreads.size(), b.index);
        return b;
    }

    static double[] eye() {
        return TheaterScenes.v(BX, BY + 1.42, BZ + 1.62);
    }

    static double[] look() {
        return TheaterScenes.v(BX, BY + 0.22, BZ - 0.34);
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

    // ------------------------------------------------------------ 책 기하 (책등 가운데 기준: u = 쪽 너비 쪽 · n = 쪽 위 · w = 책등을 따라 가까운 쪽)

    /** 책 기준 → 무대 자리 */
    static Vec3 local(double u, double n, double w) {
        double t = Math.toRadians(TILT);
        return new Vec3(BX + u, BY + n * Math.cos(t) - w * Math.sin(t), BZ + n * Math.sin(t) + w * Math.cos(t));
    }

    /** 오른쪽 쪽 그림 칸 (px · py — 256 × 352) → 무대 자리 (쪽 위로 n) */
    public static Vec3 onRight(double px, double py, double n) {
        return local(px / 256.0 * PW, n, (py / 352.0 - 0.5) * PH);
    }

    public static Vec3 onLeft(double px, double py, double n) {
        return local(-PW + px / 256.0 * PW, n, (py / 352.0 - 0.5) * PH);
    }

    private Prop page(String name, double roll) {
        Prop p = stage.item(Theater.model(PAGE + name), ItemDisplayContext.NONE, BX, BY, BZ, K);
        p.rot.base[1] = (float) TILT;
        p.rot.base[2] = (float) roll;
        p.refresh();
        return p;
    }

    private Prop slab(BlockState st, double u, double n, double w, double su, double sn, double sw) {
        Vec3 at = local(u, n, w);
        Prop p = stage.block(st, at.x, at.y, at.z, su, sn, sw);
        p.rot.base[1] = (float) TILT;
        p.refresh();
        return p;
    }

    /** 블록 소품의 처음 너비를 0 으로 (책등에서 펼쳐지게) */
    private static void zeroWidth(Prop p) {
        p.size.base[0] = 0F;
        p.refresh();
    }

    // ------------------------------------------------------------ 서재 · 책 세우기

    private void build() {
        Stage st = stage;
        st.room();
        BlockState oak = Theater.state("dark_oak_planks", Blocks.OAK_PLANKS);
        BlockState log = Theater.state("dark_oak_log", Blocks.OAK_LOG);
        BlockState shelf = Theater.state("bookshelf", Blocks.OAK_PLANKS);
        BlockState chiseled = Theater.state("chiseled_bookshelf", Blocks.OAK_PLANKS);
        st.floor(oak, -7, 7, -6, 6, 2);
        // 붉은 깔개 (독서대로 이어짐)
        st.block(Theater.state("red_carpet", Blocks.OAK_PRESSURE_PLATE), 0, 0.005, 2.4, 2.2, 0.06, 5.2).light(Theater.SET_LIGHT);
        st.block(Theater.state("yellow_carpet", Blocks.OAK_PRESSURE_PLATE), 0, 0.0, 2.4, 2.5, 0.055, 5.5).light(Theater.SET_LIGHT);
        // 뒤 벽: 책장 칸 (기둥 사이) · 기둥 · 위 처마
        for (int x = -6; x < 6; x++) {
            boolean pillar = x == -6 || x == -3 || x == 2 || x == 5;
            for (int y = 0; y < 5; y++) {
                BlockState s = pillar ? log : ((x * 7 + y * 3) % 5 == 0 ? chiseled.trySetValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH) : shelf);
                st.block(s, x + 0.5, y, -4.0, 1, 1, 1);
            }
        }
        st.block(oak, 0, 5, -3.9, 12.4, 0.5, 1.3);
        // 옆 벽 (앞쪽은 비움 — 카메라)
        for (int side : new int[] {-1, 1}) {
            for (int z = -4; z < -1; z++) {
                for (int y = 0; y < 4; y++) st.block(z == -2 && y < 2 ? log : shelf, side * 6.0, y, z + 0.5, 1, 1, 1);
            }
        }
        // 독서대: 바닥 받침 · 기둥 · 기운 윗판
        st.block(Theater.state("polished_deepslate", Blocks.STONE), BX, 0, BZ - 0.1, 1.1, 0.14, 0.9);
        st.block(log, BX, 0.14, BZ - 0.1, 0.34, BY - 0.42, 0.34);
        slab(oak, 0, -0.24, 0, 2 * PW + 0.34, 0.09, PH + 0.34);
        slab(Theater.state("gold_block", Blocks.YELLOW_WOOL), 0, -0.25, PH / 2 + 0.17, 2 * PW + 0.36, 0.1, 0.03);
        // 책: 가죽 뒤 겉장 (왼 · 오른) · 책등 · 쪽 묶음
        BlockState leather = Theater.state("brown_terracotta", Blocks.BROWN_WOOL);
        BlockState paper = Theater.state("bone_block", Blocks.WHITE_WOOL);
        slab(leather, PW / 2 + 0.02, -0.15, 0, PW + 0.06, 0.035, PH + 0.06);
        leftCover = slab(leather, -PW / 2 - 0.02, -0.15, 0, PW + 0.06, 0.035, PH + 0.06);
        slab(leather, 0, -0.16, 0, 0.09, 0.12, PH + 0.06);
        slab(paper, PW / 2, -0.115, 0, PW - 0.01, 0.11, PH - 0.01);
        leftStack = slab(paper, -PW / 2, -0.115, 0, PW - 0.01, 0.11, PH - 0.01);
        // 닫힌 책: 왼쪽 반은 아직 없음 (처음 크기부터 0 — 무대가 보일 때 번쩍이지 않게)
        zeroWidth(leftCover);
        zeroWidth(leftStack);
        // 쪽 (놓인 둘) — 왼쪽은 겉장을 연 뒤
        Spread s0 = spreads.get(index);
        rightPage = page(s0.right(), 0);
        leftPage = page(s0.left(), 0);
        java.util.Arrays.fill(leftPage.size.base, 0F);
        leftPage.refresh();
        // 촛대 둘 (독서대 양옆)
        BlockState candle = Theater.state("candle", Blocks.TORCH);
        candle = candle.trySetValue(BlockStateProperties.CANDLES, 3).trySetValue(BlockStateProperties.LIT, true);
        for (int side : new int[] {-1, 1}) {
            double x = side * 1.55;
            st.block(Theater.state("dark_oak_fence", Blocks.OAK_FENCE), x, 0, BZ - 0.35, 1, 1.0, 1);
            st.block(Theater.state("polished_blackstone_slab", Blocks.STONE_SLAB), x, 1.0, BZ - 0.35, 0.6, 0.5, 0.6);
            st.block(candle, x, 1.25, BZ - 0.35, 0.8, 0.8, 0.8);
        }
        // 겉장 (닫힌 책 — 오른쪽 위)
        Prop coverFront = page("sheet_" + cover, 0);
        Prop coverBack = page("sheet_" + s0.left(), -180);
        int t0 = OPEN_AT;
        coverFront.turn(t0, 16, 0, TILT, 180, Ease.SMOOTH);
        coverBack.turn(t0, 16, 0, TILT, 0, Ease.SMOOTH);
        Vec3 lc0 = local(0, -0.15, 0), lc1 = local(-PW / 2 - 0.02, -0.15, 0);
        leftCover.set(t0, lc0.x, lc0.y, lc0.z).move(t0, 14, lc1.x, lc1.y, lc1.z, Ease.SMOOTH).scale3(t0, 14, PW + 0.06, 0.035, PH + 0.06, Ease.SMOOTH);
        Vec3 ls0 = local(0, -0.115, 0), ls1 = local(-PW / 2, -0.115, 0);
        leftStack.set(t0, ls0.x, ls0.y, ls0.z).move(t0, 14, ls1.x, ls1.y, ls1.z, Ease.SMOOTH).scale3(t0, 14, PW - 0.01, 0.11, PH - 0.01, Ease.SMOOTH);
        stage.on(t0, () -> {
            stage.sound("item.book.page_turn", BX, BY, BZ, 1.0, 0.7);
            stage.sound("block.enchantment_table.use", BX, BY, BZ, 0.7, 1.2);
            burst(30);
        });
        stage.on(t0 + 16, () -> leftPage.scale(stage.t(), 0, K, Ease.LINEAR));
        stage.on(t0 + 18, () -> {
            coverFront.remove();
            coverBack.remove();
            ready = true;
            showSpread();
        });
        // 처음 들어올 때: 책장의 글자가 책으로 모임
        stage.on(8, () -> stage.sound("block.enchantment_table.use", BX, BY, BZ, 0.5, 0.8));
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
        spiritTick(t);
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
        Spread from = spreads.get(index);
        Spread next = spreads.get(to);
        flipping = true;
        flips++;
        clearOverlay();
        int t0 = stage.t() + 1;
        Prop front, back;
        if (dir > 0) {
            front = page("sheet_" + from.right(), 0);
            back = page("sheet_" + next.left(), -180);
            front.turn(t0, FLIP, 0, TILT, 180, Ease.SMOOTH);
            back.turn(t0, FLIP, 0, TILT, 0, Ease.SMOOTH);
            rightPage.model(PAGE + next.right());
        } else {
            front = page("sheet_" + from.left(), 0);
            back = page("sheet_" + next.right(), 180);
            front.turn(t0, FLIP, 0, TILT, -180, Ease.SMOOTH);
            back.turn(t0, FLIP, 0, TILT, 0, Ease.SMOOTH);
            leftPage.model(PAGE + next.left());
        }
        stage.sound("item.book.page_turn", BX, BY, BZ, 1.0, 0.9 + Math.random() * 0.25);
        burst(8);
        stage.on(t0 + FLIP, () -> {
            if (dir > 0) leftPage.model(PAGE + next.left());
            else rightPage.model(PAGE + next.right());
            index = to;
            flipping = false;
            showSpread();
            int q = queued;
            queued = 0;
            if (q != 0) flip(q);
        });
        stage.on(t0 + FLIP + 2, () -> {
            front.remove();
            back.remove();
        });
    }

    /** 끝 쪽에서 더 넘기려 함: 쪽 끝이 살짝 들렸다 내려앉음 */
    private void nudge(int dir) {
        Prop p = dir > 0 ? rightPage : leftPage;
        int t = stage.t() + 1;
        double r = dir > 0 ? 10 : -10;
        p.turn(t, 3, 0, TILT, r, Ease.OUT).turn(t + 3, 5, 0, TILT, 0, Ease.SMOOTH);
    }

    private void showSpread() {
        Spread s = spreads.get(index);
        title(s.title());
        hint(null);
        try {
            s.shown(this);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[book] shown {}", index, e);
        }
    }

    /** 위 띠 제목 (오른쪽은 쪽 번호) */
    public void title(String t) {
        run.band(Cutscene.topBandText(t, (index + 1) + " / " + spreads.size()));
    }

    /** 아래 띠 (null = 이 쪽의 안내 · 없으면 책의 기본 안내) */
    public void hint(String text) {
        String h = text;
        if (h == null) h = spreads.get(index).hint();
        if (h == null) h = defaultHint;
        run.bar(Cutscene.bottomBandText(h, 0xFFFFFF));
    }

    /** 물음 (붉은 글) */
    private void warn(String text) {
        run.bar(Cutscene.bottomBandText(text, 0xFF9A7A));
    }

    // ------------------------------------------------------------ 물음 · 끝

    /** 확인: 쪽에 붉은 도장 · 아래 띠 물음 → 같은 키를 한 번 더 누르면 yes (다른 키는 그만둠) */
    public void ask(Key key, String prompt, Runnable yes) {
        asking = new Ask(key, yes, prompt);
        warn(prompt);
        stamp();
        stage.sound("item.book.put", BX, BY, BZ, 1.0, 0.8);
    }

    private void cancelAsk() {
        asking = null;
        if (seal != null) {
            seal.hide(stage.t() + 1, 3);
            Prop s = seal;
            stage.on(stage.t() + 5, s::remove);
            seal = null;
        }
        hint(null);
        stage.sound("item.book.page_turn", BX, BY, BZ, 0.5, 1.4);
    }

    /** 오른쪽 쪽 아래에 도장 (위에서 내려와 쿵) */
    private void stamp() {
        if (seal != null) seal.remove();
        Vec3 hi = onRight(196, 286, 0.35), lo = onRight(196, 286, 0.012);
        Prop p = stage.item(Theater.model(PAGE + "seal"), ItemDisplayContext.NONE, hi.x, hi.y, hi.z, 0);
        p.rot.base[1] = (float) (TILT - 90);
        p.rot.base[0] = -12F;
        p.refresh();
        int t = stage.t() + 1;
        p.scale(t, 4, 0.42, Ease.OUT).move(t, 5, lo.x, lo.y, lo.z, Ease.IN);
        stage.on(t + 5, () -> {
            stage.sound("block.honey_block.place", lo.x, lo.y, lo.z, 1.0, 0.7);
            stage.fx(ParticleTypes.CRIT, lo.x, lo.y + 0.05, lo.z, 10, 0.12, 0.02, 0.12, 0.15);
        });
        seal = p;
    }

    /** 책을 덮고 끝냄 (glow = 고른 쪽이 빛나는 색 — 0 이면 그냥): after 는 카메라가 돌아온 뒤 */
    public void close(int glow, Runnable after) {
        if (closing || ended) return;
        closing = true;
        asking = null;
        int t = stage.t() + 1;
        int wait = 4;
        if (glow != 0) {
            leftPage.outline(glow);
            rightPage.outline(glow);
            if (seal != null) seal.outline(glow);
            stage.sound("ui.toast.challenge_complete", BX, BY, BZ, 0.8, 1.0);
            stage.sound("block.beacon.activate", BX, BY, BZ, 1.0, 1.3);
            for (int k = 0; k < 6; k++) stage.on(t + k * 5, () -> burst(16));
            Vec3 c = local(0, 0.3, 0);
            stage.on(t + 6, () -> {
                stage.fx(ParticleTypes.TOTEM_OF_UNDYING, c.x, c.y, c.z, 60, 0.6, 0.4, 0.6, 0.5);
                stage.fx(ParticleTypes.END_ROD, c.x, c.y + 0.3, c.z, 30, 0.5, 0.5, 0.5, 0.12);
            });
            if (spirit != null && spirit.alive() && spiritDef != null && !spiritDef.motions().isEmpty()) {
                String ult = spiritDef.motions().get(spiritDef.motions().size() - 1);
                spirit.play(ult, 1.0F);
                spiritNext = Integer.MAX_VALUE;
                if (spiritDef.fx() != null) spiritDef.fx().accept(spiritDef.motions().size() - 1);
            }
            wait = 46;
        } else {
            stage.sound("item.book.put", BX, BY, BZ, 1.0, 0.7);
        }
        stage.on(t + wait, () -> finish(after));
    }

    private void finish(Runnable after) {
        if (ended) return;
        ended = true;
        ACTIVE.remove(viewer.getUUID(), this);
        if (spirit != null && spirit.alive()) spirit.remove();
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
        if (spirit != null && spirit.alive()) spirit.remove();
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

    // ------------------------------------------------------------ 위에 올리는 것

    /** 쪽 위 글 (카메라를 봄 · 그림자 없음 — 잉크) : 오른쪽 쪽 그림 칸 (px · py) 에 */
    public Prop text(Component c, double px, double py, double k) {
        Vec3 at = onRight(px, py, 0.02);
        Prop p = stage.textOf(c, at.x, at.y, at.z, 0);
        if (p.e instanceof eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement t) {
            t.setShadow(false);
        }
        p.scale(stage.t() + 1, 3, k, Ease.OUT);
        overlay.add(p);
        return p;
    }

    /** 위에 올린 것 (넘기면 치움) */
    public Prop overlay(Prop p) {
        overlay.add(p);
        return p;
    }

    private void clearOverlay() {
        int t = stage.t() + 1;
        for (Prop p : overlay) {
            p.hide(t, 3);
            stage.on(t + 4, p::remove);
        }
        overlay.clear();
        if (seal != null) {
            Prop s = seal;
            s.hide(t, 3);
            stage.on(t + 4, s::remove);
            seal = null;
        }
        if (spirit != null && spirit.alive()) {
            RigActor a = spirit;
            Vec3 at = a.position();
            a.scaleTo(0.01F);
            stage.fx(ParticleTypes.END_ROD, at.x - stage.origin.x, at.y - stage.origin.y + 0.5, at.z - stage.origin.z, 14, 0.25, 0.4, 0.25, 0.04);
            stage.on(t + 4, a::remove);
        }
        spirit = null;
        spiritDef = null;
    }

    /** 책 위의 혼 (내 모습 — 무기를 들고 동작을 되풀이) */
    public RigActor spirit(Spirit def) {
        if (spirit != null && spirit.alive()) spirit.remove();
        RigActor a = stage.me(def.weapon(), BX, SPIRIT_Y, SPIRIT_Z, 0F);
        a.scaleTo(0.01F);
        if (def.glow() != 0) a.outline(def.glow());
        spirit = a;
        spiritDef = def;
        spiritStep = 0;
        int t = stage.t() + 1;
        stage.on(t, () -> {
            if (spirit == a && a.alive()) a.scaleTo(SPIRIT_K);
        });
        Vec3 at = new Vec3(BX, SPIRIT_Y + 0.6, SPIRIT_Z);
        stage.fx(ParticleTypes.END_ROD, at.x, at.y, at.z, 18, 0.2, 0.45, 0.2, 0.05);
        spiritNext = t + 10;
        return a;
    }

    private void spiritTick(int t) {
        if (spirit == null || !spirit.alive() || spiritDef == null || spiritDef.motions().isEmpty() || t < spiritNext) return;
        List<String> ms = spiritDef.motions();
        int k = spiritStep % ms.size();
        String m = ms.get(k);
        if (spirit.play(m, 1.0F)) {
            if (spiritDef.fx() != null) spiritDef.fx().accept(k);
            spiritNext = t + RigActor.ticksOf(m, 1.0F) + 14;
        } else {
            spiritNext = t + 20;
        }
        spiritStep++;
    }

    /** 혼 둘레 자리 (무대 기준 — 효과용) */
    public Vec3 spiritAt(double up) {
        return new Vec3(BX, SPIRIT_Y + up, SPIRIT_Z);
    }

    // ------------------------------------------------------------ 둘레 효과

    /** 책장의 글자가 책으로 날아듦 (n 개) */
    void burst(int n) {
        Vec3 c = local(0, 0.05, 0);
        for (int i = 0; i < n; i++) {
            double dx = (Math.random() - 0.5) * 3.0;
            double dy = 0.6 + Math.random() * 1.6;
            double dz = -1.2 - Math.random() * 1.6;
            stage.fx(ParticleTypes.ENCHANT, c.x, c.y, c.z, 0, dx, dy, dz, 1.0);
        }
    }

    private void ambient(int t) {
        if (t % 3 == 0) burst(1);
        if (t % 5 == 0) {
            for (int side : new int[] {-1, 1}) stage.fx(ParticleTypes.SMALL_FLAME, side * 1.55, 1.72, BZ - 0.35, 1, 0.06, 0.01, 0.06, 0.003);
        }
        if (t % 9 == 0) {
            double x = BX + (Math.random() - 0.5) * 2.4;
            double z = BZ + (Math.random() - 0.5) * 1.6;
            stage.fx(ParticleTypes.END_ROD, x, BY + 2.3, z, 0, 0, -1, 0, 0.02);
        }
        if (t % 13 == 0) {
            double x = (Math.random() - 0.5) * 8;
            stage.fx(new DustParticleOptions(0xF5D98E, 0.6F), x, 1 + Math.random() * 3, -2.5 + Math.random() * 3, 1, 0.1, 0.1, 0.1, 0);
        }
    }

    /** 시험: 펼친 책 수 */
    public static int activeCount() {
        return ACTIVE.size();
    }
}
