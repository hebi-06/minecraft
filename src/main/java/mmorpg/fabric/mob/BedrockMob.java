package mmorpg.fabric.mob;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import mmorpg.core.Json;
import mmorpg.fabric.BedrockText;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/**
 * 애드온 엔티티 (몬스터 · 보스 · 보스 소품) 의 바탕: 수치는 MobData (행동 팩 그대로), 그리기는 클라이언트 BedrockRenderer (리소스 팩 그대로).
 * <ul>
 * <li>속성 (베드락 entity.setProperty / q.property — rpg:flash · rpg:gait …): setProp · prop. 클라이언트에 글자 (JSON) 로 동기화 → 렌더 컨트롤러 · 동작 식</li>
 * <li>동작 틀기 (베드락 entity.playAnimation(이름, {controller, stopExpression})): playAnimation. 컨트롤러마다 하나 (같은 컨트롤러에 새로 틀면 바뀜),
 * 튼 틱과 함께 동기화 → 클라이언트가 지난 시간으로 그림 (늦게 들어온 사람도 같은 자세). 멈춤 식 기본 q.any_animation_finished · "0" = 다음 동작까지</li>
 * <li>사건 (triggerEvent — rpg:hold · rpg:release …): 컴포넌트 묶음을 더하고 빼서 이동 빠르기를 바꿈 (minecraft:movement)</li>
 * <li>보스 막대 (minecraft:boss — 이름 · hud_range 안 플레이어), 피해 면역 (damage_sensor), 효과 면역, 물속 숨, 밀리지 않음, 사라지지 않음, 경험치 구슬 없음</li>
 * </ul>
 * 이름표: setNameTag (베드락 서식 글자 그대로 — always_show 면 늘 보임).
 */
public abstract class BedrockMob extends PathfinderMob {
    private static final EntityDataAccessor<String> PROPS = SynchedEntityData.defineId(BedrockMob.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> ANIMS = SynchedEntityData.defineId(BedrockMob.class, EntityDataSerializers.STRING);
    /** playAnimation 의 기본 컨트롤러 이름 (베드락과 같음) */
    public static final String RUNTIME = "__runtime_controller";

    public final MobData.Def def;
    /** 서버의 속성 값 (기본값과 다른 것만) */
    private final Map<String, Double> props = new LinkedHashMap<>();
    /** 서버의 튼 동작: 컨트롤러 → [동작 이름, 튼 틱 (세계 시간), 멈춤 식] */
    private final Map<String, Object[]> anims = new LinkedHashMap<>();
    private final Set<String> groups = new LinkedHashSet<>();
    private ServerBossEvent bossBar;
    /** 2026-12-22 보스 체력바 아래 줄 (모래시계 · 시간 — VanillaBossBar.row): 막대가 두 칸 높이라 늘 막대 바로 뒤에 보냄 (다음 막대가 그 아래에) */
    private ServerBossEvent bossRow;
    /** 막대 위 이름 글자 (null = 이름표 def.bossName — 보스 모듈이 바꿈: 거대 웜 구출 진행 · 수르트 업화) */
    private String barName;
    /** 막대 아래 남은 시간 (틱 — −1 = 없음) · 마지막 1분 */
    private long barTime = -1;
    private boolean barUrgent;
    private String barKey = "";
    private String rowKey = "";
    private int barSentAt = -100;
    /** holdBarFor 로 붙든 사람 → 그때까지 (세계 시각) */
    private final Map<UUID, Long> barKeep = new java.util.HashMap<>();

    // 클라이언트: 동기화된 글자를 읽은 것 (글자가 바뀔 때만 다시 읽음)
    private String propsSrc = "";
    private Map<String, Double> propsSeen = Map.of();
    private String animsSrc = "";
    private List<Playing> animsSeen = List.of();

    /** 튼 동작 하나 (클라이언트가 읽은 것): 컨트롤러 · 동작 이름 · 튼 틱 · 멈춤 식 */
    public record Playing(String controller, String anim, long start, String stop) {}

    protected BedrockMob(EntityType<? extends BedrockMob> type, Level level) {
        super(type, level);
        MobData.Def d = MobData.get(EntityType.getKey(type).toString());
        if (d == null) throw new IllegalStateException("MobData 에 없는 엔티티: " + EntityType.getKey(type));
        this.def = d;
        if (!d.gravity()) setNoGravity(true);
        if (!d.collision()) this.noPhysics = true;
        if (d.persistent()) setPersistenceRequired();
        triggerEvent("minecraft:entity_spawned");
        refreshDimensions();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PROPS, "");
        builder.define(ANIMS, "");
    }

    /** 속성 글자가 바뀌면 (서버 setProp · 클라이언트 동기화 모두) onPropsChanged */
    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (PROPS.equals(key)) onPropsChanged();
    }

    /** 속성이 바뀜 (9단계 — 웜 유충이 숨으면 충돌 상자를 낮춤 등). 기본은 아무것도 안 함 */
    protected void onPropsChanged() {}

    // ------------------------------------------------------------ 속성

    /** 속성 값 (bool = 0/1, enum = 번호). 서버는 지금 값, 클라이언트는 동기화된 값. 없는 속성 = 0 */
    public double prop(String id) {
        Double v = level().isClientSide() ? syncedProps().get(id) : props.get(id);
        if (v != null) return v;
        MobData.Prop p = def.props().get(id);
        return p == null ? 0 : p.def();
    }

    public boolean propBool(String id) {
        return prop(id) != 0;
    }

    public int propInt(String id) {
        return (int) Math.round(prop(id));
    }

    public void setProp(String id, boolean value) {
        setProp(id, value ? 1 : 0);
    }

    /** 속성 바꾸기 (서버). 이 종류에 없는 속성은 무시, float · int 는 범위 안으로 */
    public void setProp(String id, double value) {
        if (level().isClientSide()) return;
        MobData.Prop p = def.props().get(id);
        if (p == null) return;
        double v = Math.max(p.min(), Math.min(p.max(), value));
        if ("int".equals(p.type()) || "enum".equals(p.type())) v = Math.round(v);
        Double old = props.get(id);
        if (old != null && old == v) return;
        if (old == null && v == p.def()) return;
        props.put(id, v);
        entityData.set(PROPS, Json.stringify(props));
    }

    /** 클라이언트: 동기화된 속성 (id → 값) */
    @SuppressWarnings("unchecked")
    public Map<String, Double> syncedProps() {
        String s = entityData.get(PROPS);
        if (!s.equals(propsSrc)) {
            propsSrc = s;
            Map<String, Double> m = new LinkedHashMap<>();
            if (!s.isEmpty()) {
                try {
                    for (Map.Entry<String, Object> e : Json.parseObject(s).entrySet()) {
                        if (e.getValue() instanceof Number n) m.put(e.getKey(), n.doubleValue());
                    }
                } catch (RuntimeException ignored) {
                    // 잘못된 글자면 기본값
                }
            }
            propsSeen = Collections.unmodifiableMap(m);
        }
        return propsSeen;
    }

    // ------------------------------------------------------------ 동작

    /** 동작 틀기 (기본 컨트롤러, 한 번 끝까지 돌면 멈춤) — 이름은 전체 이름 (animation.rpg.boss.surtr.slam) */
    public void playAnimation(String animation) {
        playAnimation(animation, null, null);
    }

    /** 동작 틀기: controller (null = 기본) 의 동작을 바꿈, stopExpression (null = q.any_animation_finished, "0" = 다음 동작까지 유지) */
    public void playAnimation(String animation, String controller, String stopExpression) {
        if (level().isClientSide() || animation == null) return;
        anims.put(controller == null ? RUNTIME : controller, new Object[] {animation, level().getGameTime(), stopExpression == null ? "" : stopExpression});
        syncAnims();
    }

    /** 컨트롤러의 동작을 멈춤 (null = 모두) */
    public void stopAnimation(String controller) {
        if (level().isClientSide()) return;
        if (controller == null) anims.clear();
        else anims.remove(controller);
        syncAnims();
    }

    private void syncAnims() {
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object[]> e : anims.entrySet()) out.put(e.getKey(), List.of(e.getValue()[0], ((Long) e.getValue()[1]).doubleValue(), e.getValue()[2]));
        entityData.set(ANIMS, Json.stringify(out));
    }

    /** 클라이언트: 동기화된 튼 동작 */
    public List<Playing> syncedAnims() {
        String s = entityData.get(ANIMS);
        if (!s.equals(animsSrc)) {
            animsSrc = s;
            List<Playing> list = new java.util.ArrayList<>();
            if (!s.isEmpty()) {
                try {
                    for (Map.Entry<String, Object> e : Json.parseObject(s).entrySet()) {
                        if (e.getValue() instanceof List<?> l && l.size() >= 3) {
                            list.add(new Playing(e.getKey(), String.valueOf(l.get(0)), ((Number) l.get(1)).longValue(), String.valueOf(l.get(2))));
                        }
                    }
                } catch (RuntimeException ignored) {
                    // 잘못된 글자면 없음
                }
            }
            animsSeen = List.copyOf(list);
        }
        return animsSeen;
    }

    // ------------------------------------------------------------ 사건 (컴포넌트 묶음)

    /** 베드락 사건 (rpg:hold · rpg:release · rpg:release_fast · minecraft:entity_spawned): 묶음을 더하고 빼서 이동 빠르기를 다시 정함 */
    public void triggerEvent(String event) {
        List<List<String>> ev = def.events().get(event);
        if (ev == null) return;
        groups.removeAll(ev.get(1));
        groups.addAll(ev.get(0));
        double move = def.movement();
        for (String g : groups) {
            Double m = def.groupMovement().get(g);
            if (m != null) move = m;
        }
        AttributeInstance a = getAttribute(Attributes.MOVEMENT_SPEED);
        if (a != null) a.setBaseValue(move);
    }

    /** 지금 들어 있는 묶음 */
    public Set<String> groups() {
        return Collections.unmodifiableSet(groups);
    }

    // ------------------------------------------------------------ 이름표 · 보스 막대

    /** 이름표 (베드락 서식 글자 — 자바에서는 한 줄. 여러 줄 이름표는 글자 표시 엔티티로) */
    public void setNameTag(String text) {
        if (text == null || text.isEmpty()) {
            setCustomName(null);
            setCustomNameVisible(false);
            return;
        }
        setCustomName(Component.literal(BedrockText.toJava(text)));
        setCustomNameVisible(def.nameAlways());
    }

    /** 2026-12-19 연출 (vanilla.Cutscene) 을 보는 사람에게는 보스 막대를 숨김 (연출의 위 띠가 첫 보스 막대 자리에 오게) — Cutscene.init 이 정함 */
    public static java.util.function.Predicate<ServerPlayer> hideBarsFor = p -> false;
    /** 살아 있는 보스 막대 (바로 숨기기) */
    private static final java.util.Set<ServerBossEvent> BARS = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    /** 이 사람에게서 모든 몹 보스 막대를 바로 뗌 (다시 붙는 것은 tickBossBar — hideBarsFor 가 풀린 뒤) */
    public static void hideBarsNow(ServerPlayer p) {
        for (ServerBossEvent b : java.util.List.copyOf(BARS)) if (b.getPlayers().contains(p)) b.removePlayer(p);
    }

    /** 막대가 있는 몹 (틱이 멈춘 몹의 막대를 거두려고 — sweepBars) */
    private static final java.util.Set<BedrockMob> BAR_MOBS = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    /** 마지막으로 막대를 돌본 게임 시각 */
    private long lastBarTick;

    /**
     * 2026-12-23 사용자 "죽으면 보스 체력바가 위에 계속 떠있음": 죽어 먼 곳에서 되살아나면 보스가 있는 청크가 내려가 보스 틱 (tickBossBar) 이 멈춰 막대를 뗄 몹이
     * 없었음. 죽을 때 · 되살아날 때 그 사람 (UUID — 되살아나면 플레이어 객체가 바뀜) 을 모든 보스 막대에서 떼고 붙들어 둔 것도 지움 · 20틱마다 2초 넘게 틱이 없는 몹
     * (청크가 내려감 · 사라짐) 의 막대에서 모두를 뗌
     */
    public static void initBars() {
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer p) dropBars(p);
        });
        net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            dropBars(oldPlayer);
            dropBars(newPlayer);
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 20 == 0) sweepBars();
        });
    }

    /** 그 사람 (UUID) 을 모든 보스 막대에서 떼고 붙들어 둔 것을 지움 */
    public static void dropBars(ServerPlayer p) {
        if (p == null) return;
        UUID id = p.getUUID();
        for (ServerBossEvent b : java.util.List.copyOf(BARS)) {
            for (ServerPlayer q : java.util.List.copyOf(b.getPlayers())) if (q == p || q.getUUID().equals(id)) b.removePlayer(q);
        }
        for (BedrockMob m : java.util.List.copyOf(BAR_MOBS)) m.barKeep.remove(id);
    }

    /** 틱이 멈춘 (청크가 내려감 · 사라짐) 보스의 막대를 거둠 */
    static void sweepBars() {
        for (BedrockMob m : java.util.List.copyOf(BAR_MOBS)) {
            boolean stale = m.isRemoved() || !m.isAlive() || m.level().getGameTime() - m.lastBarTick > 40;
            if (!stale) continue;
            if (m.bossBar != null) m.bossBar.removeAllPlayers();
            if (m.bossRow != null) m.bossRow.removeAllPlayers();
            m.barKeep.clear();
        }
    }

    /**
     * 보스 막대 (minecraft:boss 가 있는 종류만, 없으면 null) — 서버. 2026-12-22 클로드 디자인 「보스 몹 PC」 체력바: 흰색 막대 (팩에서 투명) 의 이름 자리에
     * 그림 글꼴로 이름 · 굵은 막대 · 해골 · 체력 · ×줄 (VanillaBossBar.title) + 바로 뒤 아래 줄 (bossRow — 모래시계 · 시간)
     */
    public ServerBossEvent bossBar() {
        if (bossBar == null && def.bossName() != null && !level().isClientSide()) {
            bossBar = newBar();
            bossRow = newBar();
            BARS.add(bossBar);
            BARS.add(bossRow);
            BAR_MOBS.add(this);
            lastBarTick = level().getGameTime();
            refreshBar(true);
            refreshRow(true);
        }
        return bossBar;
    }

    private static ServerBossEvent newBar() {
        ServerBossEvent e = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS);
        e.setDarkenScreen(false);
        e.setPlayBossMusic(false);
        e.setCreateWorldFog(false);
        return e;
    }

    /** 보스 체력바 아래 줄 (모래시계 · 시간 — 공허의 기사 · 헬의 제한 시간) */
    public ServerBossEvent bossRow() {
        bossBar();
        return bossRow;
    }

    /**
     * 이 사람에게 막대를 보임 (없으면 막대 → 아래 줄 차례로 — 화면의 보스 막대는 받은 차례로 쌓임). 보스 모듈도 부름 (공허의 기사 · 헬 — 싸움터 둘레 사람에게
     * 10틱마다, 예전 시간 막대처럼 엔티티 틱과 따로)
     */
    public void showBarTo(ServerPlayer p) {
        ServerBossEvent bar = bossBar();
        if (bar == null || p == null || p.isRemoved() || !p.isAlive() || !isAlive() || hideBarsFor.test(p)) return;
        refreshBar(false);
        if (!bar.getPlayers().contains(p)) {
            bar.addPlayer(p);
            if (bossRow.getPlayers().contains(p)) bossRow.removePlayer(p);
            bossRow.addPlayer(p);
        } else if (!bossRow.getPlayers().contains(p)) {
            bossRow.addPlayer(p);
        }
    }

    /** 보스 모듈이 정한 사람 (싸움터 둘레) 에게 ticks 동안 막대를 붙들어 둠 — hud_range 밖이어도 이 동안은 떼지 않음 (막대가 깜박이지 않게) */
    public void holdBarFor(ServerPlayer p, int ticks) {
        if (p == null) return;
        barKeep.put(p.getUUID(), level().getGameTime() + ticks);
        showBarTo(p);
    }

    /** 막대 위 이름 글자를 바꿈 (베드락 서식 글자 — null 이면 이름표로) */
    public void setBarName(String text) {
        barName = text;
        refreshBar(true);
    }

    /** 막대 위 이름 글자 (자바 서식 — 이름표 앞부분은 이름으로, VanillaBossBar.name) */
    public String barText() {
        String label = def.bossName() == null ? "" : BedrockText.toJava(def.bossName());
        return mmorpg.fabric.vanilla.VanillaBossBar.name(barName != null ? BedrockText.toJava(barName) : label, label);
    }

    /** 막대 아래 남은 시간 (틱 — 음수 = 없앰) · 마지막 1분 (붉게) */
    public void setBarTime(long ticks, boolean urgent) {
        barTime = ticks < 0 ? -1 : ticks;
        barUrgent = urgent && ticks >= 0;
        refreshRow(false);
    }

    public long barTime() {
        return barTime;
    }

    public boolean barUrgent() {
        return barUrgent;
    }

    /** 막대 글자를 새로 (바뀐 것이 있을 때만 · 2틱에 한 번까지 — force 는 바로) */
    private void refreshBar(boolean force) {
        if (bossBar == null) return;
        String label = def.bossName() == null ? "" : BedrockText.toJava(def.bossName());
        String text = barName != null ? BedrockText.toJava(barName) : label;
        float hp = getHealth();
        float max = getMaxHealth();
        // 2026-12-24 남은 체력 숫자 = 이 보스 레벨의 단위 (core Units — UnitLevels)
        int lv = mmorpg.fabric.UnitLevels.of(this);
        String key = mmorpg.core.Units.at(lv, () -> mmorpg.fabric.vanilla.VanillaBossBar.key(def.id(), text, label, hp, max));
        if (key.equals(barKey) || (!force && tickCount - barSentAt < 2 && tickCount >= barSentAt)) return;
        barKey = key;
        barSentAt = tickCount;
        bossBar.setName(mmorpg.core.Units.at(lv, () -> mmorpg.fabric.vanilla.VanillaBossBar.title(def.id(), text, label, hp, max)));
    }

    private void refreshRow(boolean force) {
        if (bossRow == null) return;
        String key = barTime < 0 ? "" : mmorpg.core.BossBarView.clock(barTime) + (barUrgent ? "!" : "");
        if (!force && key.equals(rowKey)) return;
        rowKey = key;
        bossRow.setName(mmorpg.fabric.vanilla.VanillaBossBar.row(barTime, barUrgent));
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel sl) {
            // 집 (minecraft:home): 처음 놓인 자리 둘레 restriction_radius 칸
            if (def.homeRadius() > 0 && !hasHome()) setHomeTo(blockPosition(), (int) Math.round(def.homeRadius()));
            if (def.bossName() != null) tickBossBar(sl);
        }
    }

    /** 목표 (BedrockGoals · 보스 엔진이 더하고 뺌) */
    public GoalSelector goals() {
        return goalSelector;
    }

    /** 대상 고르기 목표 */
    public GoalSelector targets() {
        return targetSelector;
    }

    /** 바닐라 근접 피해는 없음 (몬스터 · 보스의 공격은 스크립트가 — 애드온 combat.js 가 바닐라 근접을 막은 것과 같음) */
    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        return false;
    }

    /** 보스 막대: 체력 비율 · 그림 글자, hud_range 안 (같은 차원) 플레이어에게만 — 아래 줄은 늘 막대 바로 뒤 (화면의 보스 막대는 받은 차례로 쌓임) */
    private void tickBossBar(ServerLevel level) {
        ServerBossEvent bar = bossBar();
        if (bar == null) return;
        lastBarTick = level.getGameTime();
        bar.setProgress(Math.max(0F, Math.min(1F, getHealth() / Math.max(1F, getMaxHealth()))));
        refreshBar(false);
        if (tickCount % 10 != 0) return;
        long now = level.getGameTime();
        barKeep.values().removeIf(t -> t < now);
        double r = def.bossRange() > 0 ? def.bossRange() : 40;
        for (ServerPlayer p : level.players()) {
            Long keep = barKeep.get(p.getUUID());
            boolean held = keep != null && keep >= now;
            boolean near = (p.distanceToSqr(this) <= r * r || held) && isAlive() && !hideBarsFor.test(p);
            if (near) showBarTo(p);
            else if (bar.getPlayers().contains(p)) {
                bar.removePlayer(p);
                bossRow.removePlayer(p);
            }
        }
        for (ServerPlayer p : List.copyOf(bar.getPlayers())) {
            if (p.level() != level || p.isRemoved()) {
                bar.removePlayer(p);
                bossRow.removePlayer(p);
            }
        }
        for (ServerPlayer p : List.copyOf(bossRow.getPlayers())) if (!bar.getPlayers().contains(p)) bossRow.removePlayer(p);
    }

    /** 2026-12-22 죽으면 체력바 · 아래 줄을 바로 뗌 (죽는 동작 동안 0 막대가 남지 않게 — 예전 시간 막대도 싸움이 끝나면 바로 사라졌음) */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (bossBar != null) bossBar.removeAllPlayers();
        if (bossRow != null) bossRow.removeAllPlayers();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (bossBar != null) {
            bossBar.removeAllPlayers();
            BARS.remove(bossBar);
        }
        if (bossRow != null) {
            bossRow.removeAllPlayers();
            BARS.remove(bossRow);
        }
        super.remove(reason);
    }

    // ------------------------------------------------------------ 수치 (행동 팩)

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        if (def.noDamage().contains("fall") || def.noDamage().contains("all")) return false;
        return super.causeFallDamage(distance, multiplier, source);
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            Set<String> no = def.noDamage();
            if (no.contains("all")) return true;
            if (no.contains("fall") && source.is(DamageTypes.FALL)) return true;
            if (no.contains("suffocation") && (source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING))) return true;
            if (no.contains("drowning") && source.is(DamageTypes.DROWN)) return true;
            if (no.contains("entity_explosion") && source.is(DamageTypeTags.IS_EXPLOSION)) return true;
        }
        return super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        String name = effect.getEffect().getRegisteredName();
        int colon = name.indexOf(':');
        if (def.effectImmune().contains(colon >= 0 ? name.substring(colon + 1) : name)) return false;
        return super.canBeAffected(effect);
    }

    @Override
    public boolean canBreatheUnderwater() {
        return def.breathesWater() || super.canBreatheUnderwater();
    }

    @Override
    public boolean isPushable() {
        return def.pushable() && super.isPushable();
    }

    /** 맞을 수 없는 것 (보스 글자 · 업화 막대) 은 조준에도 잡히지 않음 */
    @Override
    public boolean isPickable() {
        return !def.noDamage().contains("all") && super.isPickable();
    }

    /** 그리는 거리: 작은 충돌 상자에 큰 모델 (요르문간드의 고리 · 보스 글자) 도 멀리서 보이게 (최소 4칸 크기로 셈) */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        double d = Math.max(4.0, getBoundingBox().getSize()) * 64.0 * getViewScale();
        return distance < d * d;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected int getBaseExperienceReward(ServerLevel level) {
        return 0;
    }
}
