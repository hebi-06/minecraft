package mmorpg.fabric.quest;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.quest.Theater.Ease;
import mmorpg.fabric.quest.Theater.Prop;
import mmorpg.fabric.quest.Theater.Stage;
import mmorpg.fabric.vanilla.Cutscene;
import mmorpg.fabric.vanilla.RigActor;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Brightness;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * 2026-12-24 캐릭터 고르기 (사용자가 보낸 사진 그대로 — "캐릭 고르는거는 내가 다른 사진으로 보여줬잖아 다시 보여줄테니 그대로 다시 만들어"): 보는 사람 머리 위 무대
 * ({@link Theater}) 에 마을 한 모퉁이 (tools/char_lobby.py → mmorpg/lobby.json — 사암 · 벽돌 · 가문비 뼈대 집 · 돌계단 · 등불 · 이끼 돌담 · 덤불 · 풀밭) 를
 * 세우고 3인칭 카메라로 봄. 그동안 하늘은 낮 (boss.BossSky).
 * <ul>
 * <li>오른쪽: 내 캐릭터 (내 스킨의 배우 — 캐릭터 칸이면 그 직업 무기를 듦 · 빈 칸이면 맨손 · 잠긴 칸이면 자물쇠)</li>
 * <li>왼쪽 흰 글: "[ 신규 캐릭터 생성 ]" · "좌클릭하여 캐릭터를 생성하세요." · "캐릭터 슬롯: 0 / 2" (캐릭터 칸이면 직업 · 레벨 · 이야기)</li>
 * <li>아래 가운데: ◀ [슬롯 상자] ▶ (A · D · 마우스 휠로 넘김 — 상자 안: + · 직업 아이콘 · 자물쇠) · 오른쪽: 플레이 (좌클릭) · 옵션 (우클릭) 단추</li>
 * <li>좌클릭 = 플레이 (캐릭터 = 들어가기 · 빈 칸 = 만들기 · 잠긴 칸 = 한 번 더 눌러 골드로 열기) · 우클릭 = 옵션 (캐릭터 지우기 — 좌클릭 두 번) · F = 닫기 (메뉴에서 연
 * 것만)</li>
 * </ul>
 * 입력: 좌 · 우클릭 · Q · F 는 mixin (GachaCinematicMixin) 이 {@link #input} 으로 · A · D 는 클라이언트가 보내는 움직임 입력 · 휠은 고른 핫바 칸 (연출 동안 핫바 아홉 칸이
 * 모두 같은 빈 그림이라 우클릭은 그대로).
 */
public final class CharSelectScene {
    public enum Key {
        LEFT, RIGHT, PLAY, OPTION, F, Q
    }

    public enum Kind {
        CHAR, EMPTY, LOCKED
    }

    /**
     * 슬롯 하나: no = 칸 번호 (1부터) · title = 맨 위 글 ("[ 신규 캐릭터 생성 ]") · detail = 작은 회색 글 (없으면 "") · line = 안내 ("좌클릭하여 …") · icon = 상자 안
     * 그림 (직업 id · plus · lock · novice) · weapon = 배우가 드는 무기 모델 (없으면 null) · price = 잠긴 칸 값 · current = 지금 캐릭터
     */
    public record Slot(int no, Kind kind, String title, String detail, String line, String icon, String weapon, long price, boolean current) {}

    /** 고른 것 (Characters) */
    public interface Actions {
        /** 플레이: 캐릭터 = 들어가기 · 빈 칸 = 만들기 · 잠긴 칸 = 열기 (확인 뒤) */
        void play(CharSelectScene c, Slot s);

        /** 옵션 → 지우기 (두 번 확인 뒤) */
        void delete(CharSelectScene c, Slot s);

        /** F (메뉴에서 연 것만): 닫기 */
        void back(CharSelectScene c);
    }

    enum Mode {
        NORMAL, OPTIONS, CONFIRM_DELETE, CONFIRM_BUY
    }

    /** 카메라가 다가오는 틱 · 무대 수명 */
    static final int INTRO = 44, LIFE = 20 * 60 * 60 * 6;
    /** 글 (무대 기준 — 카메라 (0, 1.3, 4.2) 에서 본 사진 자리: 왼쪽 30% · 높이 47 · 55 · 62%) */
    static final double TX = -1.12, TZ = 1.8, TITLE_Y = 1.33, DETAIL_Y = 1.19, LINE_Y = 1.0, COUNT_Y = 0.78, TEXT_K = 0.74, DETAIL_K = 0.44;
    /** 오른쪽 단추 (플레이 · 옵션 · 닫기 — CI 51623045577 영상: 글이 작고 바탕이 안 보였음 → 크게 · 진하게) */
    static final double BX = 2.26, BZ = 2.2, BTN_Y = 1.47, BTN_GAP = 0.15, BTN_K = 0.42;
    static final int BTN_BG = 0xB0181818;
    /** 아래 슬롯 상자 · 화살표 · 키 (카메라 앞 가까이 — 화면 아래 가운데 · 키는 화살표 바깥 옆) */
    static final double SX = 0.05, SY = 0.44, SZ = 3.0, BOX_K = 0.28, ARROW_DX = 0.17, ARROW_K = 0.3, KEY_DX = 0.085, KEY_DY = 0.008, KEY_K = 0.25;
    /** 자물쇠 그림 (잠긴 칸 — 배우 자리) */
    static final double LOCK_K = 1.1;
    static final FontDescription FONT = new FontDescription.Resource(Mmorpg.rpg("charsel"));
    static final String MOUSE_L = "\ue000", MOUSE_R = "\ue001", KEY_A = "\ue002", KEY_D = "\ue003", KEY_F = "\ue004", BOX_PLUS = "\ue005",
            ARROW_L = "\ue006", ARROW_R = "\ue007", BOX_LOCK = "\ue008";
    static final List<String> BOX_JOBS = List.of("swordsman", "warrior", "mage", "archer", "assassin", "priest", "paladin", "spiritist", "novice"); // 2026-12-25 수호기사 칸 → 팔라딘 (tools/char_lobby.py BOX_JOBS 와 같은 차례)
    static final int WHITE = 0xFFFFFF, GREY = 0xC8C2B6, GOLD = 0xFFD45C, RED = 0xFF8A70, DIM = 0x9A968E;

    private static final Map<UUID, CharSelectScene> ACTIVE = new HashMap<>();
    /** 시험: 지금까지 연 수 · 넘긴 수 */
    public static int opened, moves;

    public final ServerPlayer viewer;
    public final Stage stage;
    final Cutscene.Run run;
    final Actions actions;
    final Runnable onAbort;
    /** 접속 고르기 (F 닫기 없음) */
    final boolean login;
    List<Slot> slots;
    String count;
    int index;
    Mode mode = Mode.NORMAL;
    boolean ready;
    boolean closing;
    boolean ended;
    // 입력 (오른 끝 — 누른 때만)
    boolean leftWas;
    boolean rightWas;
    Key lastKey;
    long lastKeyAt = Long.MIN_VALUE / 2;
    int selWas;
    long sky;
    // 무대
    Lobby lobby;
    RigActor actor;
    Prop lock;
    Prop title;
    Prop detail;
    Prop line;
    Prop countText;
    Prop play;
    Prop option;
    Prop back;
    Prop box;
    Prop arrowL;
    Prop arrowR;
    Prop keyA;
    Prop keyD;
    String held;
    int lookAt;

    private CharSelectScene(ServerPlayer viewer, Stage stage, Cutscene.Run run, List<Slot> slots, int start, String count, boolean login, Actions actions,
            Runnable onAbort) {
        this.viewer = viewer;
        this.stage = stage;
        this.run = run;
        this.slots = List.copyOf(slots);
        this.index = Math.max(0, Math.min(slots.size() - 1, start));
        this.count = count;
        this.login = login;
        this.actions = actions;
        this.onAbort = onAbort;
    }

    static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (ACTIVE.isEmpty()) return;
            for (CharSelectScene c : new ArrayList<>(ACTIVE.values())) {
                try {
                    c.tick();
                } catch (RuntimeException e) {
                    Mmorpg.LOG.warn("[charselect] tick", e);
                    c.abort();
                }
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (CharSelectScene c : new ArrayList<>(ACTIVE.values())) c.abort();
            ACTIVE.clear();
        });
    }

    // ------------------------------------------------------------ 바깥에서

    public static boolean active(ServerPlayer sp) {
        return sp != null && ACTIVE.containsKey(sp.getUUID());
    }

    public static CharSelectScene of(ServerPlayer sp) {
        return sp == null ? null : ACTIVE.get(sp.getUUID());
    }

    /** 누름 (mixin · 시험) — 고르는 중이면 받아서 true (원래 동작은 막음). 같은 키가 3틱 안에 또 오면 버림 (우클릭 한 번 = 두 손의 아이템 사용 둘) */
    public static boolean input(ServerPlayer sp, Key k) {
        CharSelectScene c = of(sp);
        if (c == null) return false;
        long now = mmorpg.fabric.Tasks.now();
        if (k == c.lastKey && now - c.lastKeyAt < 3) return true;
        c.lastKey = k;
        c.lastKeyAt = now;
        try {
            c.key(k);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[charselect] key {}", k, e);
        }
        return true;
    }

    /** 고르는 화면을 엶 (start = 처음 슬롯 · count = "캐릭터 슬롯: 0 / 2" · login = 접속 고르기). 못 열면 null */
    public static CharSelectScene open(ServerPlayer sp, List<Slot> slots, int start, String count, boolean login, Actions actions, Runnable onAbort) {
        if (sp == null || sp.isRemoved() || !sp.isAlive() || slots.isEmpty() || ACTIVE.containsKey(sp.getUUID()) || Cutscene.watching(sp)
                || Theater.playing(sp)) return null;
        Lobby lb = Lobby.get();
        if (lb == null) return null;
        mmorpg.fabric.ui.Forms.close(sp);
        if (sp.containerMenu != sp.inventoryMenu) sp.closeContainer();
        Stage st = Theater.open(sp, LIFE);
        CharSelectScene[] self = new CharSelectScene[1];
        List<Cutscene.Shot> shots = new ArrayList<>();
        double[] e = lb.eye;
        double[] l = lb.look;
        // 왼쪽 뒤 · 조금 높은 데서 다가옴 → 사진 자리 (멈춤)
        shots.add(TheaterScenes.shot(st, TheaterScenes.v(e[0] - 0.9, e[1] + 0.55, e[2] + 1.6), e, TheaterScenes.v(l[0] - 0.4, l[1] + 0.2, l[2]), l, INTRO));
        shots.add(TheaterScenes.shot(st, e, e, l, l, LIFE));
        Cutscene.Run run = Cutscene.playWithoutSelf(sp.level(), List.of(sp), shots, List.of(), () -> {
            CharSelectScene c = self[0];
            if (c != null) c.abort();
        });
        if (run == null) {
            st.end();
            return null;
        }
        run.lockSkip(Integer.MAX_VALUE / 4);
        run.plain();
        CharSelectScene c = new CharSelectScene(sp, st, run, slots, start, count, login, actions, onAbort);
        self[0] = c;
        c.lobby = lb;
        c.selWas = sp.getInventory().getSelectedSlot();
        boolean[] in = input(sp);
        c.leftWas = in[0];
        c.rightWas = in[1];
        long day = dayTime(sp);
        c.sky = day >= 1000 && day <= 11000 ? day : 5000;
        try {
            c.build();
        } catch (RuntimeException ex) {
            Mmorpg.LOG.warn("[charselect] build", ex);
            Cutscene.stop(run, false);
            st.end();
            return null;
        }
        ACTIVE.put(sp.getUUID(), c);
        opened++;
        run.bar(Component.empty());
        Mmorpg.LOG.info("[charselect] open for {} · {} slots · start {} · {}", sp.getName().getString(), slots.size(), c.index, login ? "login" : "menu");
        return c;
    }

    public int index() {
        return index;
    }

    public int count() {
        return slots.size();
    }

    public Slot slot() {
        return slots.get(index);
    }

    public boolean ready() {
        return ready && !closing;
    }

    /** 확인 · 옵션 중인지 */
    public boolean asking() {
        return mode != Mode.NORMAL;
    }

    public String mode() {
        return mode.name();
    }

    // ------------------------------------------------------------ 무대 세우기

    private void build() {
        Stage st = stage;
        for (Lobby.Cell b : lobby.blocks) st.block(b.state(), b.x() + b.sx() / 2.0, b.y(), b.z() + b.sz() / 2.0, b.sx(), b.sy(), b.sz()).light(b.light());
        double[] a = lobby.actor;
        float yaw = TheaterScenes.yawTo(a[0], a[2], lobby.eye[0], lobby.eye[2]);
        Slot s = slot();
        held = s.weapon();
        actor = st.me(held, a[0], a[1], a[2], yaw);
        actor.look(0, 4);
        lock = st.item(Theater.model(Mmorpg.NS + ":theater/book/icon_lock"), ItemDisplayContext.NONE, a[0], a[1] + 0.5, a[2], 0);
        lock.rot.base[0] = yaw;
        lock.refresh();
        // 글 (왼쪽)
        title = text("", TX, TITLE_Y, TZ, 0);
        detail = text("", TX, DETAIL_Y, TZ, 0);
        line = text("", TX, LINE_Y, TZ, 0);
        countText = text("", TX, COUNT_Y, TZ, 0);
        // 단추 (오른쪽 — 어두운 바탕)
        play = button(BTN_Y);
        option = button(BTN_Y - BTN_GAP);
        if (!login) back = button(BTN_Y - 2 * BTN_GAP);
        // 아래 슬롯 상자 · 화살표 · 키
        box = text("", SX, SY, SZ, 0);
        arrowL = text("", SX - ARROW_DX, SY + 0.012, SZ, 0);
        arrowR = text("", SX + ARROW_DX, SY + 0.012, SZ, 0);
        setText(arrowL, glyphs(ARROW_L, WHITE));
        setText(arrowR, glyphs(ARROW_R, WHITE));
        Prop ka = text("", SX - ARROW_DX - KEY_DX, SY + KEY_DY, SZ, 0);
        Prop kd = text("", SX + ARROW_DX + KEY_DX, SY + KEY_DY, SZ, 0);
        keyA = ka;
        keyD = kd;
        setText(ka, glyphs(KEY_A, WHITE));
        setText(kd, glyphs(KEY_D, WHITE));
        int t0 = INTRO - 14;
        stage.on(t0, () -> {
            show(true);
            arrowL.scale(stage.t(), 6, ARROW_K, Ease.BACK);
            arrowR.scale(stage.t(), 6, ARROW_K, Ease.BACK);
            ka.scale(stage.t() + 3, 6, KEY_K, Ease.BACK);
            kd.scale(stage.t() + 3, 6, KEY_K, Ease.BACK);
            play.scale(stage.t() + 4, 6, BTN_K, Ease.BACK);
            option.scale(stage.t() + 6, 6, BTN_K, Ease.BACK);
            if (back != null) back.scale(stage.t() + 8, 6, BTN_K, Ease.BACK);
            buttons();
        });
        stage.on(INTRO, () -> ready = true);
        stage.on(4, () -> stage.sound("block.note_block.chime", a[0], 1.2, a[2], 0.5, 1.4));
    }

    /** 글 소품 (카메라를 봄 · 그림자 · 바탕 없음) */
    private Prop text(String s, double x, double y, double z, double k) {
        return stage.text(s, x, y, z, k);
    }

    /** 단추 소품 (어두운 반투명 바탕 — 사진의 플레이 · 옵션) */
    private Prop button(double y) {
        Prop p = stage.text("", BX, y, BZ, 0);
        if (p.e instanceof TextDisplayElement t) {
            t.setBackground(BTN_BG);
            t.setShadow(false);
        }
        return p;
    }

    static MutableComponent glyphs(String s, int rgb) {
        return Component.literal(s).withStyle(Style.EMPTY.withFont(FONT).withColor(rgb));
    }

    static String boxGlyph(String icon) {
        if (icon == null || icon.equals("plus")) return BOX_PLUS;
        if (icon.equals("lock")) return BOX_LOCK;
        int i = BOX_JOBS.indexOf(icon);
        return String.valueOf((char) (0xE010 + (i < 0 ? BOX_JOBS.size() - 1 : i)));
    }

    // ------------------------------------------------------------ 보이기

    /** 지금 슬롯을 보임 (first = 처음 — 글이 차례로 나타남) */
    private void show(boolean first) {
        Slot s = slot();
        int t = stage.t() + 1;
        setText(title, Component.literal(s.title()).withColor(WHITE));
        setText(detail, Component.literal(s.detail() == null ? "" : s.detail()).withColor(GREY));
        setText(line, Component.literal(s.line()).withColor(WHITE));
        setText(countText, Component.literal(count).withColor(WHITE));
        boolean hasDetail = s.detail() != null && !s.detail().isEmpty();
        int d = first ? 3 : 0;
        title.scale(t, 5, TEXT_K, Ease.OUT);
        detail.scale(t + d, 5, hasDetail ? DETAIL_K : 0, Ease.OUT);
        line.scale(t + 2 * d, 5, TEXT_K * 0.92, Ease.OUT);
        countText.scale(t + 3 * d, 5, TEXT_K * 0.92, Ease.OUT);
        // 상자: 작아졌다 커지며 그림이 바뀜
        setText(box, glyphs(boxGlyph(s.icon()), WHITE));
        if (first) box.scale(t, 8, BOX_K, Ease.BACK);
        else box.scale(t, 2, BOX_K * 0.75, Ease.IN).scale(t + 2, 6, BOX_K, Ease.BACK);
        // 배우 · 자물쇠
        double[] a = lobby.actor;
        if (s.kind() == Kind.LOCKED) {
            actor.scaleTo(0.01F);
            lock.scale(t, 8, LOCK_K, Ease.BACK);
            if (!first) sparkle(0xF2C85A, 8);
        } else {
            lock.scale(t, 4, 0, Ease.IN);
            actor.scaleTo(1F);
            if (s.weapon() == null ? held != null : !s.weapon().equals(held)) {
                held = s.weapon();
                actor.holdMain(held);
            }
            if (!first) sparkle(0xFFE6A0, 10);
            if (s.kind() == Kind.CHAR) actor.play("st_salute", 1.1F);
        }
        buttons();
    }

    /**
     * 배우 둘레 작은 빛 (금빛 가루 · 불꽃놀이 불티 — CI 51623045577 영상: 흰 연기 · 막대 빛은 카메라 가까이에서 큰 흰 덩이로 보였음)
     */
    private void sparkle(int rgb, int n) {
        double[] a = lobby.actor;
        stage.fx(new net.minecraft.core.particles.DustParticleOptions(rgb, 0.7F), a[0], 1.0, a[2], n, 0.22, 0.55, 0.22, 0);
        stage.fx(ParticleTypes.FIREWORK, a[0], 1.1, a[2], Math.max(2, n / 3), 0.18, 0.45, 0.18, 0.01);
    }

    private static void setText(Prop p, Component c) {
        if (p != null && p.e instanceof TextDisplayElement t) t.setText(c);
    }

    /** 단추 글 (지금 모드 — 옵션 중이면 옵션이 금빛) */
    private void buttons() {
        Slot s = slot();
        boolean opt = mode == Mode.OPTIONS || mode == Mode.CONFIRM_DELETE;
        boolean canOpt = s.kind() == Kind.CHAR;
        setText(play, glyphs(MOUSE_L, WHITE).append(Component.literal(" 플레이  ").withStyle(Style.EMPTY.withColor(opt ? DIM : WHITE))));
        setText(option, glyphs(MOUSE_R, WHITE).append(Component.literal(" 옵션     ").withStyle(Style.EMPTY.withColor(opt ? GOLD : canOpt ? WHITE : DIM))));
        if (back != null) setText(back, glyphs(KEY_F, WHITE).append(Component.literal(" 닫기     ").withStyle(Style.EMPTY.withColor(WHITE))));
    }

    /** 왼쪽 글을 바꿈 (옵션 · 확인) */
    private void say(String t, String d, int dColor, String l, int lColor) {
        int tt = stage.t() + 1;
        setText(title, Component.literal(t).withColor(WHITE));
        setText(detail, Component.literal(d == null ? "" : d).withColor(dColor));
        setText(line, Component.literal(l).withColor(lColor));
        title.scale(tt, 2, TEXT_K * 1.08, Ease.OUT).scale(tt + 2, 4, TEXT_K, Ease.SMOOTH);
        detail.scale(tt, 4, d == null || d.isEmpty() ? 0 : DETAIL_K, Ease.OUT);
        buttons();
    }

    // ------------------------------------------------------------ 틱 · 누름

    private void tick() {
        if (ended) return;
        if (viewer.isRemoved() || viewer.hasDisconnected() || stage.ended()) {
            abort();
            return;
        }
        mmorpg.fabric.boss.BossSky.show(viewer, sky);
        boolean[] in = input(viewer);
        if (in[0] && !leftWas) key(Key.LEFT);
        if (in[1] && !rightWas) key(Key.RIGHT);
        leftWas = in[0];
        rightWas = in[1];
        int sel = viewer.getInventory().getSelectedSlot();
        if (sel != selWas) {
            int d = Math.floorMod(sel - selWas, 9);
            selWas = sel;
            key(d <= 4 ? Key.RIGHT : Key.LEFT);
        }
        int t = stage.t();
        ambient(t);
        // 가끔 고개를 돌림 (카메라 쪽 · 옆)
        if (actor != null && t >= lookAt) {
            lookAt = t + 50 + (int) (Math.random() * 60);
            actor.look((float) (Math.random() * 50 - 25), (float) (Math.random() * 10 - 2));
        }
    }

    private void key(Key k) {
        if (ended || closing) return;
        if (k == Key.Q || k == Key.F) Cutscene.refreshHands(viewer);
        if (!ready) return;
        Slot s = slot();
        switch (mode) {
            case NORMAL -> {
                switch (k) {
                    case LEFT -> move(-1);
                    case RIGHT -> move(1);
                    case PLAY -> {
                        if (s.kind() == Kind.LOCKED) {
                            mode = Mode.CONFIRM_BUY;
                            say("[ 슬롯 열기 ]", s.no() + "번 슬롯 · " + s.price() + " 골드", GOLD, "좌클릭 한 번 더: 열기 · 우클릭: 그만두기", GOLD);
                            stage.sound("block.note_block.bell", 0, 1.2, 2.0, 0.7, 1.2);
                        } else {
                            click();
                            actions.play(this, s);
                        }
                    }
                    case OPTION -> {
                        if (s.kind() != Kind.CHAR) {
                            stage.sound("block.note_block.bass", 0, 1.2, 2.0, 0.5, 0.8);
                            return;
                        }
                        mode = Mode.OPTIONS;
                        say("[ 옵션 ]", s.no() + "번 캐릭터", GREY, "좌클릭: 캐릭터 지우기 · 우클릭: 돌아가기", WHITE);
                        click();
                    }
                    case F -> {
                        if (!login) actions.back(this);
                    }
                    default -> {
                    }
                }
            }
            case OPTIONS -> {
                if (k == Key.PLAY) {
                    mode = Mode.CONFIRM_DELETE;
                    say("[ 정말 지울까요? ]", s.no() + "번 캐릭터 · 되돌릴 수 없어요", RED, "좌클릭 한 번 더: 지우기 · 우클릭: 그만두기", RED);
                    stage.sound("block.note_block.bell", 0, 1.2, 2.0, 0.8, 0.8);
                } else cancel(k);
            }
            case CONFIRM_DELETE -> {
                if (k == Key.PLAY) {
                    mode = Mode.NORMAL;
                    actions.delete(this, s);
                } else cancel(k);
            }
            case CONFIRM_BUY -> {
                if (k == Key.PLAY) {
                    mode = Mode.NORMAL;
                    actions.play(this, s);
                } else cancel(k);
            }
        }
    }

    /** 옵션 · 확인을 그만둠 (넘김 키면 그대로 넘김) */
    private void cancel(Key k) {
        mode = Mode.NORMAL;
        stage.sound("item.book.page_turn", 0, 1.2, 2.0, 0.5, 1.4);
        if (k == Key.LEFT) move(-1);
        else if (k == Key.RIGHT) move(1);
        else show(false);
    }

    private void click() {
        stage.sound("ui.button.click", 0, 1.2, 3.0, 0.6, 1.2);
    }

    /** 슬롯을 넘김 (끝이면 화살표만 툭) */
    public void move(int dir) {
        int to = index + dir;
        Prop arrow = dir > 0 ? arrowR : arrowL;
        int t = stage.t() + 1;
        arrow.scale(t, 2, ARROW_K * 1.5, Ease.OUT).scale(t + 2, 5, ARROW_K, Ease.SMOOTH);
        if (to < 0 || to >= slots.size()) {
            stage.sound("block.note_block.bass", SX, SY, SZ, 0.5, 0.7);
            return;
        }
        index = to;
        moves++;
        stage.sound("item.armor.equip_leather", lobby.actor[0], 1.0, lobby.actor[2], 0.6, 1.2);
        stage.sound("block.note_block.hat", SX, SY, SZ, 0.6, 1.4);
        show(false);
    }

    /** 슬롯들을 바꿔 끼움 (칸을 사거나 지운 뒤 — at 슬롯을 다시 보임) */
    public void reset(List<Slot> next, int at, String countLine) {
        slots = List.copyOf(next);
        index = Math.max(0, Math.min(slots.size() - 1, at));
        count = countLine;
        mode = Mode.NORMAL;
        show(false);
    }

    /** 잠깐 알림 (안내 줄을 붉게 — 3초 뒤 되돌림) */
    public void notice(String text) {
        setText(line, Component.literal(text).withColor(RED));
        stage.sound("block.note_block.bass", SX, SY, SZ, 0.7, 0.7);
        int at = stage.t() + 60;
        int idx = index;
        stage.on(at, () -> {
            if (!ended && !closing && mode == Mode.NORMAL && index == idx) setText(line, Component.literal(slot().line()).withColor(WHITE));
        });
    }

    /** 고른 연출: 캐릭터 = 경례 · 빈 칸 = 환호 (빛 가루) / 잠긴 칸을 연 것은 자물쇠가 깨짐 */
    public void celebrate(boolean opened) {
        double[] a = lobby.actor;
        if (opened) {
            stage.fx(ParticleTypes.TOTEM_OF_UNDYING, a[0], 1.0, a[2], 18, 0.25, 0.45, 0.25, 0.22);
            stage.sound("block.chain.break", a[0], 1.0, a[2], 1.0, 1.0);
        }
        sparkle(0xFFD45C, 16);
        stage.sound("entity.player.levelup", a[0], 1.0, a[2], 0.8, 1.2);
    }

    /** 지운 연출: 배우가 연기로 흩어짐 */
    public void vanish() {
        double[] a = lobby.actor;
        stage.fx(ParticleTypes.LARGE_SMOKE, a[0], 0.9, a[2], 10, 0.2, 0.5, 0.2, 0.01);
        stage.fx(new net.minecraft.core.particles.DustParticleOptions(0x6A6470, 0.9F), a[0], 1.0, a[2], 20, 0.22, 0.6, 0.22, 0);
        stage.sound("block.fire.extinguish", a[0], 1.0, a[2], 0.8, 0.8);
    }

    /** 닫음: enter = 이 캐릭터로 (배우가 동작 → 빛 → 잠시 뒤 끝 · after) */
    public void close(boolean enter, Runnable after) {
        if (closing || ended) return;
        closing = true;
        int wait = 4;
        if (enter && actor != null) {
            Slot s = slot();
            actor.play(s.kind() == Kind.EMPTY ? "st_cheer" : "st_salute", 1.0F);
            double[] a = lobby.actor;
            sparkle(0xFFD45C, 18);
            stage.on(stage.t() + 10, () -> sparkle(0xFFF2C0, 12));
            stage.sound("ui.toast.challenge_complete", a[0], 1.0, a[2], 0.6, 1.2);
            stage.sound("block.beacon.activate", a[0], 1.0, a[2], 0.8, 1.4);
            for (Prop p : new Prop[] {title, detail, line, countText, play, option, back, box, arrowL, arrowR, keyA, keyD}) {
                if (p != null) p.hide(stage.t() + 1, 6);
            }
            wait = 34;
        }
        stage.on(stage.t() + wait, () -> finish(after));
    }

    private void finish(Runnable after) {
        if (ended) return;
        ended = true;
        ACTIVE.remove(viewer.getUUID(), this);
        Cutscene.stop(run, false);
        stage.end();
        Mmorpg.LOG.info("[charselect] closed for {} at slot {}", viewer.getName().getString(), slot().no());
        if (after != null) {
            try {
                after.run();
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[charselect] after", e);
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
        Mmorpg.LOG.info("[charselect] aborted for {}", viewer.getName().getString());
        if (onAbort != null) {
            try {
                onAbort.run();
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[charselect] abort", e);
            }
        }
    }

    /** 둘레: 꽃잎이 날림 · 등불 둘레 작은 빛 */
    private void ambient(int t) {
        if (t % 6 == 0) {
            double x = -3 + Math.random() * 7;
            double z = -3 + Math.random() * 4;
            stage.fx(ParticleTypes.CHERRY_LEAVES, x, 4.5 + Math.random() * 2, z, 1, 0.5, 0.2, 0.5, 0);
        }
    }

    /** 세계의 하루 시각 (판마다 이름이 달라질 수 있어 반사로 — 못 읽으면 한밤) */
    static long dayTime(ServerPlayer sp) {
        try {
            Object v = sp.level().getClass().getMethod("getDayTime").invoke(sp.level());
            return Math.floorMod(((Number) v).longValue(), 24000L);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 18000L;
        }
    }

    // ------------------------------------------------------------ A · D (움직임 입력)

    private static Method inputGetter;
    private static Method leftGetter;
    private static Method rightGetter;
    private static boolean inputTried;

    /** 클라이언트가 보낸 움직임 입력의 왼쪽 · 오른쪽 (A · D) — 26.3 ServerPlayer.getLastClientInput (못 읽으면 늘 false) */
    static boolean[] input(ServerPlayer sp) {
        try {
            if (!inputTried) {
                inputTried = true;
                for (Method m : sp.getClass().getMethods()) {
                    if (m.getParameterCount() == 0 && m.getReturnType().getSimpleName().equals("Input") && m.getName().toLowerCase().contains("input")) {
                        inputGetter = m;
                        break;
                    }
                }
                if (inputGetter != null) {
                    Class<?> t = inputGetter.getReturnType();
                    leftGetter = t.getMethod("left");
                    rightGetter = t.getMethod("right");
                }
                Mmorpg.LOG.info("[charselect] movement input {}", inputGetter == null ? "missing" : inputGetter.getName());
            }
            if (inputGetter == null) return new boolean[2];
            Object in = inputGetter.invoke(sp);
            if (in == null) return new boolean[2];
            return new boolean[] {(Boolean) leftGetter.invoke(in), (Boolean) rightGetter.invoke(in)};
        } catch (ReflectiveOperationException | RuntimeException e) {
            inputGetter = null;
            return new boolean[2];
        }
    }

    // ------------------------------------------------------------ 무대 자료 (mmorpg/lobby.json)

    /** 마을 모퉁이 (블록 · 카메라 · 배우 자리) — 한 번 읽어 둠 */
    static final class Lobby {
        record Cell(int x, int y, int z, BlockState state, Brightness light, int sx, int sy, int sz) {}

        final double[] eye;
        final double[] look;
        final double[] actor;
        final List<Cell> blocks;
        private static Lobby cached;
        private static boolean failed;
        /** 시험: 못 읽은 블록 상태 수 · 이름 */
        static int unknown;
        static final List<String> unknownNames = new ArrayList<>();

        Lobby(double[] eye, double[] look, double[] actor, List<Cell> blocks) {
            this.eye = eye;
            this.look = look;
            this.actor = actor;
            this.blocks = blocks;
        }

        static synchronized Lobby get() {
            if (cached != null || failed) return cached;
            try (InputStream in = CharSelectScene.class.getResourceAsStream("/mmorpg/lobby.json")) {
                if (in == null) throw new IllegalStateException("mmorpg/lobby.json missing");
                JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                List<Cell> out = new ArrayList<>();
                int bad = 0;
                for (JsonElement e : o.getAsJsonArray("blocks")) {
                    JsonArray r = e.getAsJsonArray();
                    BlockState st = parse(r.get(3).getAsString());
                    if (st == null) {
                        bad++;
                        if (unknownNames.size() < 20) unknownNames.add(r.get(3).getAsString());
                        continue;
                    }
                    int sx = r.size() > 6 ? r.get(6).getAsInt() : 1;
                    int sy = r.size() > 7 ? r.get(7).getAsInt() : 1;
                    int sz = r.size() > 8 ? r.get(8).getAsInt() : 1;
                    out.add(new Cell(r.get(0).getAsInt(), r.get(1).getAsInt(), r.get(2).getAsInt(), st, new Brightness(r.get(4).getAsInt(), r.get(5).getAsInt()), sx, sy, sz));
                }
                cached = new Lobby(vec(o.getAsJsonArray("eye")), vec(o.getAsJsonArray("look")), vec(o.getAsJsonArray("actor")), List.copyOf(out));
                unknown = bad;
                Mmorpg.LOG.info("[charselect] lobby {} blocks ({} unknown {})", out.size(), bad, unknownNames);
            } catch (Exception e) {
                failed = true;
                Mmorpg.LOG.warn("[charselect] lobby", e);
            }
            return cached;
        }

        static double[] vec(JsonArray a) {
            return new double[] {a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
        }

        /** "spruce_stairs[facing=north,half=bottom]" → 블록 상태 (이름이 바뀐 블록은 옛 · 새 이름으로 — 없으면 null) */
        static BlockState parse(String s) {
            String id = s;
            String props = "";
            int b = s.indexOf('[');
            if (b >= 0) {
                id = s.substring(0, b);
                props = s.substring(b + 1, s.length() - 1);
            }
            Block block = find(id);
            if (block == null) {
                String alt = switch (id) {
                    case "iron_chain" -> "chain";
                    case "chain" -> "iron_chain";
                    case "short_grass" -> "grass";
                    default -> null;
                };
                if (alt != null) block = find(alt);
            }
            if (block == null) return null;
            BlockState st = block.defaultBlockState();
            if (!props.isEmpty()) {
                for (String kv : props.split(",")) {
                    int eq = kv.indexOf('=');
                    if (eq <= 0) continue;
                    Property<?> p = block.getStateDefinition().getProperty(kv.substring(0, eq).trim());
                    if (p != null) st = with(st, p, kv.substring(eq + 1).trim());
                }
            }
            return st;
        }

        private static Block find(String id) {
            Identifier rid = Identifier.tryParse(id.contains(":") ? id : "minecraft:" + id);
            if (rid == null) return null;
            Block b = BuiltInRegistries.BLOCK.getValue(rid);
            return b == null || b == Blocks.AIR ? null : b;
        }

        private static <T extends Comparable<T>> BlockState with(BlockState st, Property<T> p, String v) {
            Optional<T> val = p.getValue(v);
            return val.isPresent() ? st.setValue(p, val.get()) : st;
        }
    }

    /** 시험: 무대 블록 수 · 못 읽은 블록 수 (못 읽은 이름 — 로그) */
    public static int[] lobbyStats() {
        Lobby l = Lobby.get();
        return l == null ? new int[] {-1, -1} : new int[] {l.blocks.size(), Lobby.unknown};
    }

    public static List<String> lobbyUnknown() {
        Lobby.get();
        return List.copyOf(Lobby.unknownNames);
    }

    /** 시험: 블록 상태 글 → 상태 (없으면 null) */
    public static BlockState parseState(String s) {
        return Lobby.parse(s);
    }

    /** 시험: 열린 수 */
    public static int activeCount() {
        return ACTIVE.size();
    }
}
