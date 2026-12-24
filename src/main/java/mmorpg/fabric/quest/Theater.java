package mmorpg.fabric.quest;

import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ChunkAttachment;
import eu.pb4.polymer.virtualentity.api.elements.BlockDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.DisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.vanilla.RigActor;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 2026-12-24 튜토리얼 연출 무대 (사용자 "이게 사람들이 말로 하면 다 스킵을 때려서 … 애니메이션 같은 연출로 보여둬야 함"): 보는 사람 머리 위 하늘에 그 사람에게만 보이는
 * 어두운 방 (검은 상자) 을 세우고 그 안에서 배우 (RigActor) · 소품 (표시 엔티티) 이 움직이는 짧은 장면을 3인칭 카메라 (Cutscene) 로 보여 줌.
 * <ul>
 * <li>무대 = Polymer 요소 묶음 하나 (보는 사람만 — 다른 사람에게는 하늘에 아무것도 없음) · 배우도 보는 사람만 ({@link RigActor#spawnFor})</li>
 * <li>소품마다 열쇠 틀 (자리 · 크기 · 방향 — 시작 틱 · 길이 · 부드럽게): {@link #SAMPLE} 틱마다 그 뒤의 값을 보내고 클라이언트가 그 사이를 이음</li>
 * <li>소리 · 파티클도 보는 사람에게만, 무대 자리에서 (카메라가 무대에 있어 듣는 곳도 무대)</li>
 * <li>땅 · 건물과 겹치지 않게 둘레 땅 높이 위로 (방 높이만큼 비움) — 처음 보는 사람은 건너뛸 수 없음 (TheaterScenes)</li>
 * </ul>
 */
public final class Theater {
    private Theater() {}

    /** 무대 바닥: 발 위로 적어도 · 둘레 땅 (가장 높은 블록) 위로 적어도 */
    static final int ABOVE_FEET = 20, ABOVE_GROUND = 6;
    /** 어두운 방: 반 너비 · 높이 */
    static final float ROOM = 11F, ROOM_H = 10F;
    /** 소품 값을 보내는 틱 간격 (그 뒤 값을 보내고 그 사이는 클라이언트가 이음) */
    static final int SAMPLE = 2;
    /** 화면 그림 1칸의 크기 (크기 값 1 에서 — 모델 1/16 · tools/theater_assets.py) */
    public static final float PX = 1F / 256F;
    /** 무대 블록의 밝기 · 소품 (늘 밝게) */
    static final Brightness SET_LIGHT = new Brightness(13, 13);

    private static final Map<UUID, Stage> STAGES = new HashMap<>();
    /** 시험: 지금까지 세운 무대 수 */
    public static int made;

    static void init() {
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> {
            Stage st = STAGES.get(h.getPlayer().getUUID());
            if (st != null) st.end();
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            for (Stage st : new ArrayList<>(STAGES.values())) st.end();
            STAGES.clear();
        });
    }

    /** 지금 무대가 있는지 */
    public static boolean playing(ServerPlayer sp) {
        Stage s = sp == null ? null : STAGES.get(sp.getUUID());
        return s != null && !s.ended;
    }

    /** 그 사람의 무대 (없으면 null — 시험) */
    public static Stage of(ServerPlayer sp) {
        return sp == null ? null : STAGES.get(sp.getUUID());
    }

    /** sp 머리 위에 무대를 세움 (그 사람에게만 · life 틱 뒤 스스로 치움) — 앞 무대가 있으면 치우고 새로 */
    public static Stage open(ServerPlayer sp, int life) {
        Stage old = STAGES.remove(sp.getUUID());
        if (old != null) old.end();
        ServerLevel level = sp.level();
        Vec3 o = place(level, sp);
        Stage s = new Stage(sp, level, o, life);
        ChunkAttachment.ofTicking(s, level, o);
        STAGES.put(sp.getUUID(), s);
        made++;
        Mmorpg.LOG.info("[theater] stage for {} at {} (feet y {})", sp.getName().getString(), o, (int) sp.getY());
        return s;
    }

    /** 무대 바닥 가운데: 발 위 ABOVE_FEET · 둘레 땅 위 ABOVE_GROUND 중 높은 쪽 (방 높이가 세계 위끝을 넘지 않게) */
    static Vec3 place(ServerLevel level, ServerPlayer sp) {
        int x = sp.getBlockX();
        int z = sp.getBlockZ();
        int top = sp.getBlockY();
        int r = (int) ROOM + 1;
        for (int dx = -r; dx <= r; dx += 4) {
            for (int dz = -r; dz <= r; dz += 4) top = Math.max(top, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x + dx, z + dz));
        }
        double y = Math.max(sp.getY() + ABOVE_FEET, top + ABOVE_GROUND);
        y = Math.min(y, level.getMinY() + level.getHeight() - 1 - ROOM_H - 2);
        return new Vec3(x + 0.5, Math.floor(y), z + 0.5);
    }

    /** 이름으로 찾은 블록 (26.3 에는 색 블록 필드가 없음 — Blocks.BLACK_CONCRETE 등), 없으면 fallback */
    public static BlockState state(String id, net.minecraft.world.level.block.Block fallback) {
        net.minecraft.world.level.block.Block b = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(id));
        return (b == null || b == Blocks.AIR ? fallback : b).defaultBlockState();
    }

    /** 아이템 모델 하나 (종이에 모델 — "rpg:theater/cursor" · "rpg:sword_gold_l10") */
    public static ItemStack model(String id) {
        ItemStack st = new ItemStack(Items.PAPER);
        Identifier m = Identifier.tryParse(id);
        if (m != null) st.set(DataComponents.ITEM_MODEL, m);
        st.set(DataComponents.CUSTOM_NAME, Component.empty());
        return st;
    }

    // ------------------------------------------------------------ 움직임

    /** 부드럽게: 고르게 · 처음과 끝이 천천히 · 빠르게 떠나 천천히 멈춤 · 천천히 떠나 빠르게 · 살짝 넘쳤다 돌아옴 */
    public enum Ease {
        LINEAR, SMOOTH, OUT, IN, BACK;

        double at(double k) {
            k = Math.max(0, Math.min(1, k));
            return switch (this) {
                case LINEAR -> k;
                case SMOOTH -> k * k * (3 - 2 * k);
                case OUT -> 1 - (1 - k) * (1 - k);
                case IN -> k * k;
                case BACK -> {
                    double c1 = 1.70158, c3 = c1 + 1;
                    yield 1 + c3 * Math.pow(k - 1, 3) + c1 * Math.pow(k - 1, 2);
                }
            };
        }
    }

    /** 열쇠 틀 한 칸: start 틱부터 dur 틱 동안 to 로 (arc = 가운데에서 위로 솟는 높이 — 자리만) */
    record Seg(int start, int dur, float[] to, Ease ease, float arc) {}

    /** 한 갈래 (자리 · 크기 · 방향) 의 열쇠 틀 — 겹치지 않게 차례로 */
    static final class Track {
        final float[] base;
        final List<Seg> segs = new ArrayList<>();

        Track(float... base) {
            this.base = base.clone();
        }

        void add(Seg s) {
            int i = segs.size();
            while (i > 0 && segs.get(i - 1).start() > s.start()) i--;
            segs.add(i, s);
        }

        float[] at(double t) {
            float[] cur = base.clone();
            for (Seg s : segs) {
                if (t < s.start()) break;
                double k = s.dur() <= 0 ? 1 : (t - s.start()) / s.dur();
                double e = s.ease().at(k);
                float[] from = cur.clone();
                for (int i = 0; i < cur.length; i++) cur[i] = (float) (from[i] + (s.to()[i] - from[i]) * e);
                if (s.arc() != 0 && cur.length >= 3 && k < 1) {
                    double kk = Math.max(0, Math.min(1, k));
                    cur[1] += (float) (s.arc() * 4 * kk * (1 - kk));
                }
            }
            return cur;
        }

        /** (t0, t1] 안에서 바로 바뀌는 칸 (길이 0) 이 있는지 */
        boolean jumps(int t0, int t1) {
            for (Seg s : segs) if (s.dur() <= 0 && s.start() > t0 && s.start() <= t1) return true;
            return false;
        }
    }

    /** 무대의 소품 하나 (표시 엔티티 요소) */
    public static final class Prop {
        final Stage stage;
        final DisplayElement e;
        final Track pos;
        final Track size;
        /** 도: 몸 방향 (y) · 숙임 (x) · 기울기 (z) */
        final Track rot;
        /** 빙글빙글 (도/틱 — spinFrom 틱부터) */
        float spin;
        int spinFrom = Integer.MAX_VALUE;
        int spinTo = Integer.MAX_VALUE;
        /** 블록 표시: 크기의 가운데로 돌림 (블록 모델은 0 ~ 1) */
        final boolean block;
        /**
         * 2026-12-24 (3) 카메라를 보는 소품 (글자 · 아이콘): 바닐라는 바라보기 회전 뒤에 변환을 곱해 자리 (translation) 까지 카메라 쪽으로 돌아감 (CI 51553401219 영상 — 핫바
         * 위 숫자 · 글자 판이 카메라가 내려다볼수록 위로 밀림) → 자리는 엔티티 자리 (offset · 순간 이동 보간 SAMPLE 틱) 로
         */
        boolean bill;
        /** 무대를 세울 때 카메라를 보게 된 소품: 첫 자리는 바로 (보간 없이 — 무대 가운데에서 날아오지 않게), 그 뒤 SAMPLE 틱 보간 */
        boolean billSnap;
        int sentAt = Integer.MIN_VALUE;
        float[] sentPos;
        float[] sentSize;
        float[] sentRot;
        boolean removed;

        Prop(Stage stage, DisplayElement e, float[] p, float[] s, boolean block) {
            this.stage = stage;
            this.e = e;
            this.pos = new Track(p);
            this.size = new Track(s);
            this.rot = new Track(0, 0, 0);
            this.block = block;
            e.setInterpolationDuration(0);
            e.setTeleportDuration(0);
            e.setDisplaySize(0F, 0F);
            e.setViewRange(4F);
            apply(stage.t, 0);
        }

        /** at 틱부터 ticks 틱 동안 (x, y, z) 로 (무대 바닥 가운데 기준) */
        public Prop move(int at, int ticks, double x, double y, double z, Ease ease) {
            pos.add(new Seg(at, ticks, new float[] {(float) x, (float) y, (float) z}, ease, 0));
            return this;
        }

        /** 같은 것 — 가운데에서 arc 만큼 위로 솟는 길 (던짐) */
        public Prop toss(int at, int ticks, double x, double y, double z, double arc) {
            pos.add(new Seg(at, ticks, new float[] {(float) x, (float) y, (float) z}, Ease.LINEAR, (float) arc));
            return this;
        }

        /** 크기 (한 값 — 블록 표시는 세 값의 비율 그대로 곱) */
        public Prop scale(int at, int ticks, double k, Ease ease) {
            float[] b = size.base;
            float f = (float) k;
            size.add(new Seg(at, ticks, b.length == 3 && block ? new float[] {b[0] * f, b[1] * f, b[2] * f} : new float[] {f, f, f}, ease, 0));
            return this;
        }

        /** 크기 셋 (가로 · 세로 · 깊이 — 막대가 차오름) */
        public Prop scale3(int at, int ticks, double sx, double sy, double sz, Ease ease) {
            size.add(new Seg(at, ticks, new float[] {(float) sx, (float) sy, (float) sz}, ease, 0));
            return this;
        }

        /** 방향 (도) */
        public Prop turn(int at, int ticks, double yaw, double pitch, double roll, Ease ease) {
            rot.add(new Seg(at, ticks, new float[] {(float) yaw, (float) pitch, (float) roll}, ease, 0));
            return this;
        }

        /** at 틱부터 (until 틱까지) 도/틱으로 돎 (몸 방향 쪽) */
        public Prop spin(int at, double degPerTick) {
            return spin(at, Integer.MAX_VALUE, degPerTick);
        }

        public Prop spin(int at, int until, double degPerTick) {
            spinFrom = at;
            spinTo = until;
            spin = (float) degPerTick;
            return this;
        }

        /** 바로 그 자리 · 크기 (at 틱) */
        public Prop set(int at, double x, double y, double z) {
            return move(at, 0, x, y, z, Ease.LINEAR);
        }

        public Prop show(int at, int ticks, double k) {
            return scale(at, ticks, k, Ease.BACK);
        }

        public Prop hide(int at, int ticks) {
            return scale(at, ticks, 0, Ease.IN);
        }

        /** 늘 밝게 (기본) 또는 무대 블록 밝기 */
        public Prop light(Brightness b) {
            e.setBrightness(b);
            return this;
        }

        /** 빛나는 테 (색) */
        public Prop outline(int rgb) {
            e.setGlowColorOverride(rgb);
            e.setGlowing(true);
            return this;
        }

        public Prop noOutline() {
            e.setGlowing(false);
            return this;
        }

        /** 카메라를 늘 봄 (아이콘 · 글자) */
        public Prop billboard() {
            e.setBillboardMode(Display.BillboardConstraints.CENTER);
            if (!bill) {
                bill = true;
                billSnap = stage.t < 1;
                e.setTeleportDuration(billSnap ? 0 : SAMPLE);
                refresh();
            }
            return this;
        }

        /** 글자 (글자 소품만) */
        public Prop text(String s) {
            if (e instanceof TextDisplayElement t) t.setText(Component.literal(s));
            return this;
        }

        /** 아이템 (아이템 소품만 — 화면 그림을 바꿈 등) */
        public Prop item(ItemStack st) {
            if (e instanceof ItemDisplayElement i) i.setItem(st);
            return this;
        }

        public Prop model(String id) {
            return item(Theater.model(id));
        }

        /** 지금 (t 틱) 자리 (무대 기준) */
        public Vec3 posAt(int t) {
            float[] p = pos.at(t);
            return new Vec3(p[0], p[1], p[2]);
        }

        /** 틱마다: 바로 바뀌는 칸이 이 틱이면 바로 · 아니면 SAMPLE 틱마다 그 뒤 값을 보냄 (사이에 바로 바뀌는 칸이 있으면 그 앞까지만) */
        void tick(int t) {
            if (removed) return;
            if (jumps(t - 1, t)) {
                apply(t, 0);
                return;
            }
            if (t % SAMPLE != 0) return;
            if (jumps(t, t + 1)) return;
            if (jumps(t + 1, t + SAMPLE)) {
                apply(t + 1, 1);
                return;
            }
            apply(t + SAMPLE, SAMPLE);
        }

        private boolean jumps(int t0, int t1) {
            return pos.jumps(t0, t1) || size.jumps(t0, t1) || rot.jumps(t0, t1);
        }

        /** 처음 값을 바꾼 뒤 다시 보냄 */
        void refresh() {
            sentPos = null;
            apply(stage.t, 0);
        }

        private void apply(int t, int dur) {
            float[] p = pos.at(t);
            float[] s = size.at(t);
            float[] r = rot.at(t);
            if (t >= spinFrom) r[0] += spin * (Math.min(t, spinTo) - spinFrom);
            if (sentPos != null && same(p, sentPos) && same(s, sentSize) && same(r, sentRot)) return;
            sentPos = p;
            sentSize = s;
            sentRot = r;
            Quaternionf q = new Quaternionf().rotateY((float) Math.toRadians(r[0])).rotateX((float) Math.toRadians(r[1])).rotateZ((float) Math.toRadians(r[2]));
            Vector3f sc = new Vector3f(s[0], s.length > 1 ? s[1] : s[0], s.length > 2 ? s[2] : s[0]);
            Vector3f tr = new Vector3f(p[0], p[1], p[2]);
            if (block) {
                // 블록 모델 (0 ~ 1) 의 가운데 아래가 자리 (돌림 · 크기는 가운데 기준)
                Vector3f c = new Vector3f(-0.5F, 0F, -0.5F).mul(sc);
                q.transform(c);
                tr.add(c);
            }
            if (bill) {
                if (billSnap && stage.t >= 1) {
                    billSnap = false;
                    e.setTeleportDuration(SAMPLE);
                }
                e.setOffset(new Vec3(p[0], p[1], p[2]));
                tr.set(0, 0, 0);
            }
            e.setTranslation(tr);
            e.setScale(sc);
            e.setLeftRotation(q);
            e.setInterpolationDuration(dur);
            e.startInterpolation();
        }

        private static boolean same(float[] a, float[] b) {
            if (a.length != b.length) return false;
            for (int i = 0; i < a.length; i++) if (Math.abs(a[i] - b[i]) > 1e-4F) return false;
            return true;
        }

        /** 치움 (바로) */
        public void remove() {
            if (removed) return;
            removed = true;
            stage.removeElement(e);
        }
    }

    // ------------------------------------------------------------ 무대

    /** 한 사람의 무대 (그 사람에게만 보임) */
    public static final class Stage extends ElementHolder {
        public final ServerPlayer viewer;
        final UUID id;
        public final ServerLevel level;
        /** 바닥 가운데 (세계 자리) */
        public final Vec3 origin;
        final int life;
        final List<Prop> props = new ArrayList<>();
        final List<RigActor> actors = new ArrayList<>();
        final TreeMap<Integer, List<Runnable>> events = new TreeMap<>();
        /** 무대가 선 뒤 틱 (처음 onTick 에서 0) */
        int t = -1;
        boolean ended;
        Runnable onEnd;

        Stage(ServerPlayer viewer, ServerLevel level, Vec3 origin, int life) {
            this.viewer = viewer;
            this.id = viewer.getUUID();
            this.level = level;
            this.origin = origin;
            this.life = life;
        }

        @Override
        public boolean startWatching(ServerGamePacketListenerImpl c) {
            if (!id.equals(c.getPlayer().getUUID())) return false;
            return super.startWatching(c);
        }

        /** 지금 틱 */
        public int t() {
            return Math.max(0, t);
        }

        public boolean ended() {
            return ended;
        }

        /** 무대 기준 (바닥 가운데) → 세계 자리 */
        public Vec3 at(double x, double y, double z) {
            return origin.add(x, y, z);
        }

        /** tick 틱에 할 일 (지난 틱이면 다음 틱에) */
        public Stage on(int tick, Runnable r) {
            events.computeIfAbsent(tick, k -> new ArrayList<>()).add(r);
            return this;
        }

        /** from ~ to 틱 동안 step 틱마다 (k = 몇 번째) */
        public Stage every(int from, int to, int step, java.util.function.IntConsumer r) {
            int k = 0;
            for (int i = from; i <= to; i += Math.max(1, step)) {
                int n = k++;
                on(i, () -> r.accept(n));
            }
            return this;
        }

        @Override
        protected void onTick() {
            if (ended) return;
            t++;
            while (!events.isEmpty() && events.firstKey() <= t) {
                for (Runnable r : events.pollFirstEntry().getValue()) {
                    try {
                        r.run();
                    } catch (RuntimeException e) {
                        Mmorpg.LOG.warn("[theater] event at {}", t, e);
                    }
                    if (ended) return;
                }
            }
            for (Prop p : new ArrayList<>(props)) p.tick(t);
            if (t >= life || viewer.isRemoved()) end();
        }

        // -------------------------------------------------------- 소품

        private <T extends DisplayElement> Prop add(T e, double x, double y, double z, float[] size, boolean block) {
            Prop p = new Prop(this, e, new float[] {(float) x, (float) y, (float) z}, size, block);
            props.add(p);
            addElement(e);
            return p;
        }

        /** 아이템 모델 (가운데가 자리 · 크기 1 = 한 칸) — ctx: FIXED (액자처럼) · GUI (가방 칸 그림) · NONE (모델 그대로) */
        public Prop item(ItemStack st, ItemDisplayContext ctx, double x, double y, double z, double k) {
            ItemDisplayElement e = new ItemDisplayElement(st);
            e.setItemDisplayContext(ctx);
            e.setBrightness(Brightness.FULL_BRIGHT);
            float f = (float) k;
            Prop p = add(e, x, y, z, new float[] {f, f, f}, false);
            // 가방 칸 그림 (GUI) 은 표시 엔티티가 반 바퀴 돌려 그려 뒷면 (좌우가 뒤집힘 — CI 51526593891 영상: 타일 그림이 왼쪽으로) → 반 바퀴 더
            if (ctx == ItemDisplayContext.GUI) {
                p.rot.base[0] = 180F;
                p.refresh();
            }
            return p;
        }

        public Prop item(String model, double x, double y, double z, double k) {
            return item(Theater.model(model), ItemDisplayContext.FIXED, x, y, z, k);
        }

        /** 판 그림 (rpg:theater/… — 그림 1칸 = PX × k) */
        public Prop panel(String name, double x, double y, double z, double k) {
            return item(Theater.model(Mmorpg.NS + ":theater/" + name), ItemDisplayContext.NONE, x, y, z, k);
        }

        /** 블록 (아래 가운데가 자리 · 크기 셋) */
        public Prop block(BlockState st, double x, double y, double z, double sx, double sy, double sz) {
            BlockDisplayElement e = new BlockDisplayElement(st);
            e.setBrightness(SET_LIGHT);
            return add(e, x, y, z, new float[] {(float) sx, (float) sy, (float) sz}, true);
        }

        /** 글자 (가운데 · 카메라를 봄 · 그림자) */
        public Prop text(String s, double x, double y, double z, double k) {
            TextDisplayElement e = new TextDisplayElement(Component.literal(s));
            e.setBackground(0);
            e.setDefaultBackground(false);
            e.setShadow(true);
            e.setSeeThrough(false);
            e.setBrightness(Brightness.FULL_BRIGHT);
            e.setLineWidth(400);
            Prop p = add(e, x, y, z, new float[] {(float) k, (float) k, (float) k}, false);
            return p.billboard();
        }

        /** 같은 것 — 글자 조각 (2026-12-24 (3) 피해 숫자: 게임과 같은 도트 숫자 글꼴 · 색) */
        public Prop textOf(Component c, double x, double y, double z, double k) {
            Prop p = text("", x, y, z, k);
            if (p.e instanceof TextDisplayElement t) t.setText(c);
            return p;
        }

        /** 배우 (그 사람에게만) */
        public RigActor actor(RigActor.Look look, double x, double y, double z, float yaw) {
            RigActor a = RigActor.spawnFor(level, at(x, y, z), yaw, look, id);
            actors.add(a);
            return a;
        }

        /** 보는 사람 모습의 배우 (main = 주 손 모델 — 없으면 null) */
        public RigActor me(String main, double x, double y, double z, float yaw) {
            RigActor a = RigActor.spawnAs(level, at(x, y, z), yaw, viewer, main, id);
            actors.add(a);
            return a;
        }

        /** 배우를 무대 기준 자리로 (걸은 만큼 다리를 저음) */
        public void walk(RigActor a, double x, double y, double z, float yaw) {
            if (a != null && a.alive()) a.moveTo(at(x, y, z), yaw);
        }

        // -------------------------------------------------------- 소리 · 파티클 (보는 사람에게만, 무대 자리에서)

        public void sound(String name, double x, double y, double z, double volume, double pitch) {
            SoundEvent s = mmorpg.fabric.skill.SkillFx.sound(name);
            if (s == null || viewer.isRemoved()) return;
            Vec3 w = at(x, y, z);
            viewer.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(s), SoundSource.PLAYERS, w.x, w.y, w.z, (float) volume,
                    (float) pitch, viewer.getRandom().nextLong()));
        }

        public void fx(ParticleOptions o, double x, double y, double z, int n, double spread, double speed) {
            fx(o, x, y, z, n, spread, spread, spread, speed);
        }

        public void fx(ParticleOptions o, double x, double y, double z, int n, double sx, double sy, double sz, double speed) {
            if (viewer.isRemoved()) return;
            Vec3 w = at(x, y, z);
            level.sendParticles(viewer, o, true, true, w.x, w.y, w.z, n, sx, sy, sz, speed);
        }

        // -------------------------------------------------------- 방

        /** 어두운 방: 검은 바닥 · 네 벽 · 천장 (그 사람에게만 — 하늘 · 땅이 보이지 않게) */
        public Stage room() {
            BlockState dark = state("black_concrete", Blocks.BLACKSTONE);
            float r = ROOM;
            float h = ROOM_H;
            block(dark, 0, -0.52, 0, 2 * r, 0.5, 2 * r);
            block(dark, 0, h, 0, 2 * r, 0.5, 2 * r);
            block(dark, 0, -0.5, -r, 2 * r, h + 0.5, 0.5);
            block(dark, 0, -0.5, r, 2 * r, h + 0.5, 0.5);
            block(dark, -r, -0.5, 0, 0.5, h + 0.5, 2 * r);
            block(dark, r, -0.5, 0, 0.5, h + 0.5, 2 * r);
            for (Prop p : props) p.light(new Brightness(0, 0));
            return this;
        }

        /** 바닥 판 (블록을 tile 칸씩 이어 — x0 ~ x1 · z0 ~ z1, 윗면 높이 0) */
        public Stage floor(BlockState st, int x0, int x1, int z0, int z1, int tile) {
            for (int x = x0; x < x1; x += tile) {
                for (int z = z0; z < z1; z += tile) block(st, x + tile / 2.0, -0.25, z + tile / 2.0, tile, 0.25, tile);
            }
            return this;
        }

        /** 벽 판 (z 자리의 세운 판 — x0 ~ x1 · 높이 0 ~ y1) */
        public Stage wall(BlockState st, int x0, int x1, double z, int y1, int tile) {
            for (int x = x0; x < x1; x += tile) {
                for (int y = 0; y < y1; y += tile) block(st, x + tile / 2.0, y, z, tile, Math.min(tile, y1 - y), 0.5);
            }
            return this;
        }

        /** 끝냄 (배우 · 소품 모두 치움 — 한 번) */
        public void end() {
            if (ended) return;
            ended = true;
            for (RigActor a : actors) if (a.alive()) a.remove();
            actors.clear();
            if (STAGES.get(id) == this) STAGES.remove(id);
            destroy();
            if (onEnd != null) {
                Runnable r = onEnd;
                onEnd = null;
                try {
                    r.run();
                } catch (RuntimeException e) {
                    Mmorpg.LOG.warn("[theater] end", e);
                }
            }
        }
    }
}
