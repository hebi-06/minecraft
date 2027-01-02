package mmorpg.fabric.vanilla;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.skill.SkillFx;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundClearTitlesPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundSetPlayerInventoryPacket;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetCameraPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-19 3인칭 연출 틀 (스토리 연출 시스템의 첫 조각 — 세계관 13절 "관전 카메라가 표시 엔티티를 따라가고 배우는 뼈 몸, 자막 · 위아래 검은 띠는 화면 그림 글자"):
 * 보는 사람의 카메라를 연출 카메라 (보이지 않는 갑옷 거치대 — 서버가 틱마다 옮김, 클라이언트가 부드럽게 이음) 에 붙이고, 화면 끝에 붙은 위아래 검은 띠 ·
 * 아래 띠의 자막 (말하는 이 + 대사 한 줄) · 가운데 제목 카드를 그림. 바닐라 패킷만 써서 모드 · 모드 없는 클라이언트가 같음.
 * <p>띠 (2판 — 1판은 제목 한 장이라 GUI 배율마다 창 크기가 달라 영상에서 가운데 좁은 띠만 보였음): 위 띠 = 이 장면의 보스 막대 (이름 = 검은 그림 글자
 * cut_top · 건너뛰기 안내 cut_tip — 보스 막대는 화면 위에 붙음, 막대 그림은 이름 글자가 덮음) · 아래 띠 = 액션바 (검은 그림 글자 cut_bot · 자막
 * cut_say — 액션바는 화면 아래에 붙음, 1초마다 다시 보내 사라지지 않게, 다른 액션바 글은 막음). 몹 보스 막대는 장면 동안 숨김 (위 띠가 첫 막대가 되게).
 * 카메라가 사람이 아니면 바닐라가 핫바 · 하트를 그리지 않음 (조준점은 1인칭이면 남음). 1인칭이면 바닐라가 자기 손 (맨팔 · 든 아이템) 을 화면 구석에 그대로
 * 그려서 (CI 50440256447 영상 — 살색 팔), 장면 동안 그 사람의 핫바 · 왼손 칸에만 빈 그림 아이템 (rpg:cut_hand) 을 보냄 (서버 가방은 그대로 · 끝나면 진짜를 다시).
 * <ul>
 * <li>컷 ({@link Shot}): 눈 자리 a → b · 보는 곳 a → b 를 ticks 틱 동안 (부드럽게 — 처음 · 끝이 느림)</li>
 * <li>자막 ({@link Line}): 장면 처음부터 from ~ to 틱 · 말하는 이 · 대사</li>
 * <li>연출 동안 걷기 · 뛰기 막음 (이동 속도 · 점프 힘 −100% — 잠깐 붙는 것), 다른 큰 글자 (Notify.title) · HUD 를 보내지 않음</li>
 * <li>건너뛰기: Shift (누르는 순간) — 그 사람만 바로 끝 (모두 건너뛰면 장면도 끝 — onEnd 가 그때 불림). 나가면 · 죽으면 그 사람만 끝</li>
 * </ul>
 * 배우 · 번개 같은 장면 속 일은 부른 쪽 (보스 모듈의 틀) 이 같은 시간표로 함. 사용자: 화면 흔들림은 연출 컷에만 약하게 (2026-11-18) — 이 틀은 흔들지 않음.
 */
public final class Cutscene {
    private Cutscene() {}

    private static final Identifier FREEZE = Mmorpg.id("cutscene_freeze");
    /** 연출 카메라 표 (저장된 세계에서 다시 불러오지 않음) */
    public static final String TAG = "rpg_cutscene_cam";
    /** 1인칭 손 가리개: 빈 그림 (assets/rpg/items/cut_hand.json — minecraft:empty) · 이름 없음 (핫바 위 이름 글이 뜨지 않게). 처음 쓸 때 만듦 (모드를 켤 때는 아이템 구성 요소가 아직 없음) */
    private static ItemStack handItem;
    /** 인벤토리 메뉴의 핫바 첫 칸 · 왼손 칸 */
    private static final int MENU_HOTBAR = 36, MENU_OFFHAND = 45;

    private static ItemStack handCover() {
        if (handItem == null) {
            ItemStack s = new ItemStack(Items.PAPER);
            s.set(DataComponents.ITEM_MODEL, Mmorpg.rpg("cut_hand"));
            s.set(DataComponents.CUSTOM_NAME, Component.empty());
            handItem = s;
        }
        return handItem;
    }

    /** 자막 색: 말하는 이 · 대사 · 건너뛰기 안내 */
    private static final int NAME = 0xFFD45C, TEXT = 0xFFFFFF, HINT = 0x9A9AAE;

    /** 한 컷: 눈 자리 eyeFrom → eyeTo · 보는 곳 lookFrom → lookTo (ticks 틱 — 부드럽게) */
    public record Shot(Vec3 eyeFrom, Vec3 eyeTo, Vec3 lookFrom, Vec3 lookTo, int ticks, boolean smooth) {
        /** 컷 (처음 · 끝이 부드럽게 — 천천히 떠나 천천히 멈춤) */
        public Shot(Vec3 eyeFrom, Vec3 eyeTo, Vec3 lookFrom, Vec3 lookTo, int ticks) {
            this(eyeFrom, eyeTo, lookFrom, lookTo, ticks, true);
        }

        /** 멈춘 컷 */
        public static Shot hold(Vec3 eye, Vec3 look, int ticks) {
            return new Shot(eye, eye, look, look, ticks);
        }

        /** 2026-12-20 고른 빠르기의 컷 (이어 붙인 컷들이 멈칫하지 않음 — 둘레를 도는 카메라) */
        public static Shot linear(Vec3 eyeFrom, Vec3 eyeTo, Vec3 lookFrom, Vec3 lookTo, int ticks) {
            return new Shot(eyeFrom, eyeTo, lookFrom, lookTo, ticks, false);
        }
    }

    /**
     * 자막: 장면 처음부터 from ~ to 틱 · 말하는 이 · 대사. 말하는 이가 null 이면 가운데 제목 카드 (대사의 첫 줄 = 제목 · 다음 줄 = 부제 — "\n").
     * 2026-12-23 card 가 있으면 움직이는 카드 ({@link Card} — 보스 입장)
     */
    public record Line(int from, int to, String speaker, String text, Card card) {
        public Line(int from, int to, String speaker, String text) {
            this(from, to, speaker, text, null);
        }

        /** 2026-12-23 움직이는 카드 줄 (from ~ to 틱) */
        public static Line card(int from, int to, Card card) {
            return new Line(from, to, null, "", card);
        }
    }

    /**
     * 2026-12-23 움직이는 제목 카드 (보스 입장 — BossCard): 제목 = 그 줄이 시작될 때 한 번 (바닐라 제목 시간 — {@link #CARD_IN} 틱 동안 나타나고 끝
     * {@link #CARD_OUT} 틱 동안 사라짐 · 다시 보내면 나타남이 처음부터라 한 번만), 부제 = 틱마다 (t = 그 줄이 시작된 뒤 틱 — 부제는 다시 보내도 시간이 그대로)
     */
    public interface Card {
        Component title();

        Component subtitle(int t);
    }

    /** 움직이는 카드가 나타나는 · 사라지는 틱 */
    static final int CARD_IN = 5, CARD_OUT = 10;

    /** 돌아가는 장면 */
    public static final class Run {
        final ServerLevel level;
        final List<Shot> shots;
        final List<Line> lines;
        final Runnable onEnd;
        final Set<UUID> viewers = new LinkedHashSet<>();
        final Map<UUID, ServerPlayer> players = new HashMap<>();
        final Map<UUID, Boolean> shiftWas = new HashMap<>();
        final int total;
        /** 2026-12-20 보는 사람의 몸도 장면 안에 (VanillaRig.cinema) — playWithSelf */
        boolean self;
        ArmorStand cam;
        /** 위 띠 (보스 막대) */
        ServerBossEvent band;
        /** 아래 띠 (액션바) 의 지금 글 */
        Component bar;
        int t;
        boolean ended;
        Line shown;
        /**
         * 2026-12-24 이 틱까지는 건너뛸 수 없음 (튜토리얼 연출 — 사용자 "사람들이 말로 하면 다 스킵을 때려서 … 애니메이션 같은 연출로": 처음 볼 때는 끝까지 ·
         * 다시 볼 때는 바로 건너뛸 수 있음)
         */
        public int noSkipUntil;

        Run(ServerLevel level, List<Shot> shots, List<Line> lines, Runnable onEnd) {
            this.level = level;
            this.shots = List.copyOf(shots);
            this.lines = List.copyOf(lines);
            this.onEnd = onEnd;
            int n = 0;
            for (Shot s : shots) n += Math.max(1, s.ticks());
            total = n;
        }

        /** 장면이 시작된 뒤 틱 */
        public int t() {
            return t;
        }

        /** 2026-12-24 처음 ticks 틱 동안 건너뛸 수 없음 (위 띠 안내도 그동안 「튜토리얼」) */
        public Run lockSkip(int ticks) {
            noSkipUntil = Math.max(0, ticks);
            if (band != null) band.setName(topBand(noSkipUntil <= t));
            return this;
        }

        /** 장면 전체 틱 */
        public int total() {
            return total;
        }

        /** 끝났는지 (다 봤거나 모두 건너뜀) */
        public boolean ended() {
            return ended;
        }

        /** 아직 보고 있는 사람 수 */
        public int watching() {
            return viewers.size();
        }

        /**
         * 2026-12-24 (2) 띠 없이 (서재의 책 — 사용자 "책은 3D로 아이콘은 그 위에 2D로": 사진처럼 장면만 · 위아래 검은 띠 · 보스 막대 없음). 아래 안내는 {@link #bar} 로 그냥 글
         */
        public void plain() {
            if (band != null) band.removeAllPlayers();
        }

        /** 2026-12-24 서재의 책 (quest.BookScene): 위 띠 글을 바꿈 (그 뒤 건너뛰기 안내로 되돌리지 않음) */
        public void band(Component name) {
            if (band != null && name != null) band.setName(name);
        }

        /** 2026-12-24 같은 것 — 아래 띠 (액션바) 글을 바꾸고 바로 보냄 (그 뒤 1초마다 다시 보냄) */
        public void bar(Component text) {
            if (text == null) return;
            bar = text;
            for (UUID id : viewers) {
                ServerPlayer p = players.get(id);
                if (p != null && !p.hasDisconnected()) p.connection.send(new ClientboundSetActionBarTextPacket(text));
            }
        }
    }

    private static final List<Run> RUNS = new ArrayList<>();
    /** 보고 있는 사람 → 장면 */
    private static final Map<UUID, Run> WATCH = new HashMap<>();
    /** 시험: 지금까지 튼 장면 수 · 건너뛴 사람 수 */
    public static int played;
    public static int skipped;

    static void init() {
        mmorpg.fabric.mob.BedrockMob.hideBarsFor = Cutscene::watching;
        // 2026-12-24 (3) 사용자 "보스 들어갔을때 연츌 되는데 그때 보스가 움직이면서 플레이어 때림": 장면을 보는 사람은 걷지도 막지도 못하니 맞지 않음
        // (보스 · 몬스터 · 떨어짐 모두 — 무적을 뚫는 피해 (공허 · /kill) 만 통과)
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof ServerPlayer sp
                && watching(sp) && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)));
        ServerTickEvents.END_SERVER_TICK.register(server -> tick());
        mmorpg.fabric.RpgLeave.register((handler, server) -> {
            Run r = WATCH.remove(handler.player.getUUID());
            if (r != null) {
                r.viewers.remove(handler.player.getUUID());
                r.players.remove(handler.player.getUUID());
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (Run r : new ArrayList<>(RUNS)) finish(r, false);
        });
        // 저장된 세계에 남은 연출 카메라 (서버가 장면 도중 멈춤) 는 불러오지 않음
        ServerEntityEvents.ALLOW_LOAD.register((entity, level, reason, fromDisk) -> !(fromDisk && entity instanceof ArmorStand && entity.entityTags().contains(TAG)));
    }

    /** 이 사람이 연출을 보고 있는지 (큰 글자 · HUD 막기) */
    public static boolean watching(ServerPlayer sp) {
        return sp != null && WATCH.containsKey(sp.getUUID());
    }

    /**
     * 2026-12-19 연출을 보는 사람의 카메라 눈 자리 (보지 않으면 null). 몸은 제자리에 있고 카메라만 멀리 가므로, 모드 없는 클라이언트 효과 (vfx.PBridge) 가 보낼 사람을 고를 때 ·
     * 평평한 그림을 돌려 세울 눈으로 씀 (큰 기억의 허공 — 머리 위 110칸에서 효과가 안 보였음 · 불의 밤 불덩이)
     */
    public static Vec3 camOf(ServerPlayer sp) {
        Run r = sp == null ? null : WATCH.get(sp.getUUID());
        return r == null || r.cam == null || r.cam.isRemoved() ? null : r.cam.getEyePosition();
    }

    /**
     * 장면을 틂: who = 보는 사람 (다른 장면을 보고 있는 사람 · 죽은 사람은 뺌), shots = 컷 차례, lines = 자막, onEnd = 끝나면 (다 봤거나 모두 건너뜀 — 한 번).
     * 볼 사람이 없으면 바로 onEnd 를 부르고 null
     */
    public static Run play(ServerLevel level, Collection<ServerPlayer> who, List<Shot> shots, List<Line> lines, Runnable onEnd) {
        // 2026-12-20 사용자 "켜고 영상으로 확인": 모든 연출에서 보는 사람의 몸도 장면 안에
        return play(level, who, shots, lines, onEnd, true);
    }

    /**
     * 2026-12-20 같은 것 — 보는 사람의 몸도 장면 안에 (바닐라는 카메라가 다른 엔티티일 때 자기 몸을 그리지 않음: 그동안 뼈 몸을 띄우고 내 화면에도 보임).
     * (처음엔 7장만 — 사용자 "켜고 영상으로 확인" 뒤 play 도 같음)
     */
    public static Run playWithSelf(ServerLevel level, Collection<ServerPlayer> who, List<Shot> shots, List<Line> lines, Runnable onEnd) {
        return play(level, who, shots, lines, onEnd, true);
    }

    /** 내 몸 없이 (카메라가 보는 사람 자리를 지나는 장면) */
    public static Run playWithoutSelf(ServerLevel level, Collection<ServerPlayer> who, List<Shot> shots, List<Line> lines, Runnable onEnd) {
        return play(level, who, shots, lines, onEnd, false);
    }

    private static Run play(ServerLevel level, Collection<ServerPlayer> who, List<Shot> shots, List<Line> lines, Runnable onEnd, boolean self) {
        Run r = new Run(level, shots, lines, onEnd);
        r.self = self;
        for (ServerPlayer p : who) {
            if (p == null || p.isRemoved() || !p.isAlive() || WATCH.containsKey(p.getUUID()) || GachaCinematic.active(p)) continue;
            r.viewers.add(p.getUUID());
            r.players.put(p.getUUID(), p);
        }
        if (r.viewers.isEmpty() || shots.isEmpty()) {
            if (onEnd != null) onEnd.run();
            return null;
        }
        // 2026-12-20 열린 창 (보스 도전 창 · 대화 등) 을 닫음 — 창이 열린 채면 장면 전체가 흐린 배경 뒤에 가려짐
        for (ServerPlayer p : r.players.values()) {
            mmorpg.fabric.ui.Forms.close(p);
            VanillaMenu.close(p);
        }
        Vec3[] first = pose(r, 0);
        ArmorStand cam = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.TRIGGERED);
        if (cam == null) {
            if (onEnd != null) onEnd.run();
            return null;
        }
        cam.setInvisible(true);
        cam.setNoGravity(true);
        // (26.3 에는 setInvulnerable 없음 — 장면 동안 공중 높이 · 보는 사람은 걷지 못함, 장면이 끝나면 치움)
        cam.setSilent(true);
        cam.noPhysics = true;
        cam.addTag(TAG);
        place(cam, first[0], first[1]);
        if (!level.addFreshEntity(cam)) {
            if (onEnd != null) onEnd.run();
            return null;
        }
        r.cam = cam;
        r.band = new ServerBossEvent(UUID.randomUUID(), topBand(), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS);
        r.band.setProgress(0F);
        r.bar = bottomBand(null);
        RUNS.add(r);
        played++;
        Mmorpg.LOG.info("[cutscene] play · {} viewers · {} shots · {} ticks · cam {}", r.players.size(), shots.size(), r.total(), cam.getId());
        for (ServerPlayer p : r.players.values()) {
            WATCH.put(p.getUUID(), r);
            r.shiftWas.put(p.getUUID(), p.isShiftKeyDown());
            freeze(p, true);
            mmorpg.fabric.mob.BedrockMob.hideBarsNow(p);
            hands(p, true);
            if (self) VanillaRig.cinema(p, true); // 2026-12-20 내 몸도 장면 안에 (바닐라는 카메라가 다른 엔티티면 자기 몸을 그리지 않음)
            r.band.addPlayer(p);
            p.connection.send(new ClientboundClearTitlesPacket(true));
            p.connection.send(new ClientboundSetActionBarTextPacket(r.bar));
            // 2027-01-01 옆의 퀘스트 판도 바로 숨김 (1초마다 보는 것을 기다리면 첫 장면에 1초 남짓 남아 있었음)
            try {
                mmorpg.fabric.quest.QuestTracker.update(p);
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[cutscene] quest panel", e);
            }
        }
        return r;
    }

    /** 이 사람의 장면을 건너뜀 (그 사람만 — 모두 건너뛰면 장면 끝) */
    public static void skip(ServerPlayer p) {
        Run r = p == null ? null : WATCH.get(p.getUUID());
        if (r == null) return;
        skipped++;
        release(r, p);
        if (r.viewers.isEmpty()) finish(r, true);
    }

    /** 장면을 바로 끝냄 (부른 쪽 — 싸움이 끝남 등): onEnd 를 부를지 */
    public static void stop(Run r, boolean callEnd) {
        if (r != null && !r.ended) finish(r, callEnd);
    }

    // ------------------------------------------------------------ 틱

    private static void tick() {
        if (RUNS.isEmpty()) return;
        for (Run r : new ArrayList<>(RUNS)) {
            if (r.ended) continue;
            r.t++;
            // 나간 · 죽은 사람 · 건너뛰기 (Shift 를 누르는 순간)
            for (UUID id : new ArrayList<>(r.viewers)) {
                ServerPlayer p = r.players.get(id);
                if (p == null || p.isRemoved() || !p.isAlive() || p.hasDisconnected()) {
                    if (p != null) release(r, p);
                    else r.viewers.remove(id);
                    continue;
                }
                boolean sh = p.isShiftKeyDown();
                boolean was = Boolean.TRUE.equals(r.shiftWas.put(id, sh));
                if (sh && !was && r.t > Math.max(4, r.noSkipUntil)) {
                    skipped++;
                    release(r, p);
                    SkillFx.playFor(p, "ui.button.click", 1.2, 0.5);
                }
            }
            if (r.viewers.isEmpty() || r.t >= r.total) {
                finish(r, true);
                continue;
            }
            if (r.noSkipUntil > 0 && r.t == r.noSkipUntil + 1 && r.band != null) r.band.setName(topBand(true));
            Vec3[] at = pose(r, r.t);
            if (r.cam != null && !r.cam.isRemoved()) place(r.cam, at[0], at[1]);
            // 카메라를 붙임 (거치대가 클라이언트에 생긴 뒤 — 처음 몇 틱 동안 되풀이)
            if (r.t <= 6 && r.t % 2 == 0) {
                for (UUID id : r.viewers) {
                    ServerPlayer p = r.players.get(id);
                    if (p != null && r.cam != null) p.connection.send(new ClientboundSetCameraPacket(r.cam));
                }
            }
            // 자막 (바뀔 때) · 아래 띠 (1초마다 다시 — 액션바는 3초 뒤 사라짐)
            Line now = null;
            for (Line l : r.lines) if (r.t >= l.from() && r.t < l.to()) now = l;
            boolean changed = now != r.shown;
            if (changed) {
                r.shown = now;
                r.bar = bottomBand(now);
            }
            if (changed || r.t % 20 == 0) {
                for (UUID id : r.viewers) {
                    ServerPlayer p = r.players.get(id);
                    if (p == null) continue;
                    p.connection.send(new ClientboundSetActionBarTextPacket(r.bar));
                    if (changed && now != null && now.speaker() == null && now.card() == null) card(p, now);
                }
            }
            // 2026-12-23 움직이는 카드: 처음엔 시간 · 부제 · 제목, 그 뒤 틱마다 부제
            if (now != null && now.card() != null) {
                Component sub = now.card().subtitle(r.t - now.from());
                for (UUID id : r.viewers) {
                    ServerPlayer p = r.players.get(id);
                    if (p == null) continue;
                    if (changed) {
                        int dur = Math.max(CARD_IN + CARD_OUT + 1, now.to() - now.from());
                        p.connection.send(new ClientboundSetTitlesAnimationPacket(CARD_IN, dur - CARD_IN - CARD_OUT, CARD_OUT));
                        p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
                        p.connection.send(new ClientboundSetTitleTextPacket(now.card().title()));
                    } else {
                        p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
                    }
                }
            }
        }
    }

    /** t 틱의 눈 자리 · 보는 곳 */
    private static Vec3[] pose(Run r, int t) {
        int left = t;
        for (Shot s : r.shots) {
            int n = Math.max(1, s.ticks());
            if (left < n || s == r.shots.get(r.shots.size() - 1)) {
                double k = Mth.clamp((double) left / n, 0, 1);
                double e = s.smooth() ? k * k * (3 - 2 * k) : k;
                return new Vec3[] {lerp(s.eyeFrom(), s.eyeTo(), e), lerp(s.lookFrom(), s.lookTo(), e)};
            }
            left -= n;
        }
        Shot s = r.shots.get(r.shots.size() - 1);
        return new Vec3[] {s.eyeTo(), s.lookTo()};
    }

    private static Vec3 lerp(Vec3 a, Vec3 b, double k) {
        return new Vec3(a.x + (b.x - a.x) * k, a.y + (b.y - a.y) * k, a.z + (b.z - a.z) * k);
    }

    /** 거치대를 눈 자리 (거치대 눈 높이만큼 아래 발) 에 · 보는 곳을 보게 */
    private static void place(ArmorStand cam, Vec3 eye, Vec3 look) {
        double dx = look.x - eye.x;
        double dy = look.y - eye.y;
        double dz = look.z - eye.z;
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.max(1e-6, Math.hypot(dx, dz))));
        cam.snapTo(eye.x, eye.y - cam.getEyeHeight(), eye.z, yaw, pitch);
        cam.setYHeadRot(yaw);
        cam.setYBodyRot(yaw);
    }

    // ------------------------------------------------------------ 끝

    /** 한 사람을 놓아줌: 카메라를 그 사람에게 · 띠 · 자막 걷기 · 걷기 풀기 */
    private static void release(Run r, ServerPlayer p) {
        r.viewers.remove(p.getUUID());
        r.players.remove(p.getUUID());
        WATCH.remove(p.getUUID(), r);
        freeze(p, false);
        if (r.self) VanillaRig.cinema(p, false);
        if (r.band != null) r.band.removePlayer(p);
        if (!p.hasDisconnected()) {
            p.connection.send(new ClientboundSetCameraPacket(p));
            p.connection.send(new ClientboundClearTitlesPacket(true));
            p.connection.send(new ClientboundSetActionBarTextPacket(Component.empty()));
            hands(p, false);
        }
    }

    private static void finish(Run r, boolean callEnd) {
        if (r.ended) return;
        r.ended = true;
        Mmorpg.LOG.info("[cutscene] end at {}/{} · viewers {} · end call {}", r.t(), r.total(), r.players.size(), callEnd);
        for (ServerPlayer p : new ArrayList<>(r.players.values())) release(r, p);
        r.viewers.clear();
        if (r.band != null) r.band.removeAllPlayers();
        RUNS.remove(r);
        if (r.cam != null && !r.cam.isRemoved()) r.cam.discard();
        if (callEnd && r.onEnd != null) {
            try {
                r.onEnd.run();
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[cutscene] end", e);
            }
        }
    }

    private static void freeze(ServerPlayer sp, boolean on) {
        for (var attr : List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH)) {
            AttributeInstance a = sp.getAttribute(attr);
            if (a == null) continue;
            if (on) a.addOrUpdateTransientModifier(new AttributeModifier(FREEZE, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            else a.removeModifier(FREEZE);
        }
    }

    // ------------------------------------------------------------ 그림 글자

    /** 띠 한 조각의 너비 (그림 글자 32 텍셀 × 76/8 — cine.json band_* 의 adv − 1) · 양쪽으로 BAND_N 개씩 (가운데 포함 2 × BAND_N + 1 — GUI 4800 px 너비까지) */
    static final int BAND_W = 304, BAND_N = 8;
    /** 건너뛰기 안내 (위 띠 오른쪽) 의 가운데 x (GUI px — 화면 가운데 기준) */
    static final int TIP_X = 170;

    /** 검은 띠 조각들 (가운데 기준 이어 붙임) */
    private static void band(GachaCinematic.Cine c, String glyph) {
        for (int i = -BAND_N; i <= BAND_N; i++) c.glyph(glyph, i * BAND_W, 0xFFFFFF);
    }

    /** 위 띠 (보스 막대 이름): 검은 띠 · 건너뛰기 안내 */
    static Component topBand() {
        return topBand(true);
    }

    /** 2026-12-24 같은 것 — tip false = 건너뛸 수 없는 동안 (튜토리얼 연출을 처음 볼 때 — 안내 대신 「튜토리얼」) */
    static Component topBand(boolean tip) {
        GachaCinematic.Cine c = new GachaCinematic.Cine();
        band(c, "band_top");
        c.text("cut_tip", tip ? "Shift 건너뛰기" : "튜토리얼", HINT, TIP_X);
        return c.build();
    }

    /** 2026-12-24 서재의 책: 위 띠 (가운데 제목 — 금빛 · 오른쪽 안내) */
    public static Component topBandText(String title, String tip) {
        GachaCinematic.Cine c = new GachaCinematic.Cine();
        band(c, "band_top");
        if (title != null && !title.isEmpty()) c.text("cut_tip", title, NAME, 0);
        if (tip != null && !tip.isEmpty()) c.text("cut_tip", tip, HINT, TIP_X);
        return c.build();
    }

    /** 2026-12-24 같은 것 — 아래 띠 (가운데 한 줄 · 색) */
    public static Component bottomBandText(String text, int rgb) {
        GachaCinematic.Cine c = new GachaCinematic.Cine();
        band(c, "band_bot");
        if (text != null && !text.isEmpty()) c.text("cut_say", text, rgb, 0);
        return c.build();
    }

    /**
     * 2026-12-24 (2) 띠 없이 아래 한 줄 (서재의 책 안내 — 자막 자리: GUI 배율이 커도 화면 맨 아래에 붙음. 그냥 액션바 글은 배율 4 에서 화면 3/4 높이로 올라와 책 앞의 이름과
     * 겹침)
     */
    public static Component bottomText(String text, int rgb) {
        GachaCinematic.Cine c = new GachaCinematic.Cine();
        if (text != null && !text.isEmpty()) c.text("cut_say", text, rgb, 0);
        return c.build();
    }

    /** 2026-12-24 서재의 책: 버리기 (Q) · 손 바꾸기 (F) 뒤 손 칸 그림을 다시 덮음 (클라이언트가 먼저 비운 칸) */
    public static void refreshHands(ServerPlayer sp) {
        if (sp != null && WATCH.containsKey(sp.getUUID()) && !sp.hasDisconnected()) hands(sp, true);
    }

    /** 아래 띠 (액션바): 검은 띠 · 자막 (말하는 이 금빛 + 대사 — 한 줄 가운데). 제목 카드 줄이면 띠만 */
    static Component bottomBand(Line l) {
        GachaCinematic.Cine c = new GachaCinematic.Cine();
        band(c, "band_bot");
        if (l != null && l.speaker() != null) {
            String who = l.speaker().isEmpty() ? "" : l.speaker();
            int gap = who.isEmpty() ? 0 : 10;
            int wn = who.isEmpty() ? 0 : c.textWidth("cut_say", who);
            int wl = c.textWidth("cut_say", l.text());
            int left = -(wn + gap + wl) / 2;
            if (!who.isEmpty()) c.text("cut_say", who, NAME, left + wn / 2);
            c.text("cut_say", l.text(), TEXT, left + wn + gap + wl / 2);
        }
        return c.build();
    }

    /** 1인칭 손 가리기 (핫바 아홉 칸 · 왼손 칸 — 장면 동안 고른 칸을 바꿔도) · 되돌리기 (진짜 아이템 — 보내는 길에 스킬 모드 핫바 · 맨팔이 다시 덮음) */
    private static void hands(ServerPlayer p, boolean hide) {
        if (p.connection == null) return;
        Inventory inv = p.getInventory();
        ItemStack h = handCover();
        for (int i = 0; i < 9; i++) p.connection.send(new ClientboundSetPlayerInventoryPacket(i, hide ? h : inv.getItem(i).copy()));
        p.connection.send(new ClientboundSetPlayerInventoryPacket(Inventory.SLOT_OFFHAND, hide ? h : inv.getItem(Inventory.SLOT_OFFHAND).copy()));
    }

    /**
     * 보내기 직전 (VanillaPackets.rewrite — 스킬 모드 핫바 · 맨팔보다 먼저): 연출을 보는 사람의 핫바 · 왼손 칸으로 가는 아이템은 빈 그림으로. 바꿀 것이 없으면 null
     */
    public static Packet<?> guardHands(ServerPlayer sp, Packet<?> packet) {
        if (WATCH.isEmpty() || sp == null || !WATCH.containsKey(sp.getUUID())) return null;
        if (packet instanceof ClientboundSetPlayerInventoryPacket p) {
            boolean hand = (p.slot() >= 0 && p.slot() < 9) || p.slot() == Inventory.SLOT_OFFHAND;
            return !hand || p.contents() == handCover() ? null : new ClientboundSetPlayerInventoryPacket(p.slot(), handCover());
        }
        if (packet instanceof ClientboundContainerSetSlotPacket p) {
            int i = p.getSlot();
            boolean hand = p.getContainerId() == 0 && ((i >= MENU_HOTBAR && i < MENU_HOTBAR + 9) || i == MENU_OFFHAND);
            return hand ? new ClientboundContainerSetSlotPacket(p.getContainerId(), p.getStateId(), i, handCover()) : null;
        }
        return null;
    }

    /** 보낸 뒤 (VanillaPackets.after): 가방 전체가 갔으면 손 칸을 다시 가림 */
    public static void afterHands(ServerPlayer sp, Packet<?> packet) {
        if (WATCH.isEmpty() || sp == null || !(packet instanceof ClientboundContainerSetContentPacket) || !WATCH.containsKey(sp.getUUID())) return;
        hands(sp, true);
    }

    /** 가운데 제목 카드 (바닐라 제목 · 부제 — 그 줄 동안) */
    private static void card(ServerPlayer p, Line l) {
        String[] part = l.text().split("\n", 2);
        int dur = Math.max(20, l.to() - l.from());
        p.connection.send(new ClientboundSetTitlesAnimationPacket(6, dur - 14, 8));
        p.connection.send(new ClientboundSetSubtitleTextPacket(part.length > 1 ? Component.literal(part[1]).withColor(TEXT) : Component.empty()));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(part[0]).withColor(NAME)));
    }

    /**
     * 보내기 직전 (VanillaPackets.rewrite): 연출을 보는 사람에게 가는 액션바는 이 장면의 아래 띠만 (다른 글이 띠를 지우지 않게) — 보는 사람이 아니면 null
     */
    public static ClientboundSetActionBarTextPacket guardActionBar(ServerPlayer sp, ClientboundSetActionBarTextPacket p) {
        Run r = sp == null ? null : WATCH.get(sp.getUUID());
        if (r == null || r.bar == null) return null;
        return p.text() == r.bar ? p : new ClientboundSetActionBarTextPacket(r.bar);
    }

    /** 시험: 이 장면의 위 띠 (보스 막대) */
    public static ServerBossEvent bandOf(Run r) {
        return r == null ? null : r.band;
    }

    /** 시험: 이 장면의 아래 띠 (액션바 글) */
    public static Component barOf(Run r) {
        return r == null ? null : r.bar;
    }

    /** 시험: 이 장면의 카메라 거치대 */
    public static ArmorStand camOf(Run r) {
        return r == null ? null : r.cam;
    }

    /** 시험: 이 사람이 보는 장면 */
    public static Run runOf(ServerPlayer sp) {
        return sp == null ? null : WATCH.get(sp.getUUID());
    }

    /** 시험: 돌아가는 장면 수 */
    public static int active() {
        return RUNS.size();
    }

    /** 시험: 장면을 보는 사람 모두 (UUID) */
    public static Set<UUID> viewers(Run r) {
        return r == null ? Set.of() : new HashSet<>(r.viewers);
    }
}
