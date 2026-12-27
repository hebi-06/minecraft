package mmorpg.fabric.leisure;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.DoubleSupplier;
import mmorpg.core.Leisure;
import mmorpg.core.field.FieldIsles;
import mmorpg.core.field.FieldTerrain;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.mixin.FishingHookAccessor;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.vanilla.VanillaFishHud;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-27 낚시 (사용자 "낚시랑 채집 컨텐츠 만들고 싶음 도감 컨텐츠도" — 카드: 게이지 붙잡기 · 전설 물고기). 바닐라 낚싯대 · 찌 · 줄을 그대로 쓰고 (모드 없는 클라이언트도
 * 그대로 보임) 서버가 입질 뒤를 맡음:
 * <ol>
 * <li>던짐 → 찌가 물에 닿으면 미끼 빠르기 (낚싯대 등급 · 물고기 떼) — 바닐라 기다림 · 물고기가 다가오는 물결 · 입질 (찌가 잠김) 그대로 + 화면 가운데 큰 「!」 · 종소리</li>
 * <li>입질 동안 우클릭 → 바닐라 전리품 대신 손맛 게이지 ({@link Leisure.Gauge}): 그 자리 (섬 · 바다 · 민물 · 논 · 폭포 밑 · 낮밤 · 날씨) · 숙련 · 운으로 물고기를 정함
 * (표류물은 물 종류마다 가끔). Shift 를 누르면 초록 칸 →, 떼면 ← · 물고기가 칸 안이면 채움이 오름 · 찌가 물고기 쪽으로 이리저리 끌려감 · 물보라</li>
 * <li>채움이 가득 → 낚음: 물고기가 물에서 튀어 올라 눈앞으로 (CatchReveal — 등급 빛기둥 · 크기 · 새 도감 · 신기록) · 숙련 경험치 · 도감 · 가방.
 * 채움이 0 → 놓침</li>
 * <li>전설: 안드바리 (폭포 밑 · 낮) · 로키 연어 (폭포 밑 · 밤 · 8장을 마친 사람 — 그물이 없으면 85% 에서 웃으며 빠져나감)</li>
 * </ol>
 * 게이지 동안 Shift 는 스킬 키 (Shift 두 번) 로 세지 않음 (SkillKeys.busy). 몹 · 사람은 낚아 끌지 않음.
 */
public final class Fishing {
    private Fishing() {}

    /** 시험이 정할 수 있는 난수 (0 이상 1 미만) */
    public static DoubleSupplier rand = Math::random;
    /** 게이지 최대 시간 (틱) */
    static final int MAX_TICKS = 20 * 90;
    /** 폭포 밑 웅덩이로 치는 거리 (볼거리 자리에서 — 칸) */
    static final double FALL_RANGE = 11;

    static final class HookInfo {
        boolean lureSet;
        int lastNibble;
        Leisure.Spot spot;
    }

    static final class Session {
        ServerPlayer sp;
        FishingHook hook;
        Leisure.Fish fish;
        Leisure.Drift drift;
        Leisure.Gauge g;
        int rod;
        int mastery;
        Vec3 anchor;
        Vec3 right;
        long start;
        boolean escape;
        boolean net;
        double lastFish;
        boolean school;
        String region = "";
        String water = "";
    }

    static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();
    static final Map<UUID, Boolean> SHIFT = new ConcurrentHashMap<>();
    static final Map<Integer, HookInfo> HOOKS = new ConcurrentHashMap<>();
    /** 입질 표시 (사람 → 끝 틱) */
    static final Map<UUID, Long> BITE = new ConcurrentHashMap<>();
    /** 시험 · 사진: 낚은 수 · 놓친 수 · 시작한 수 */
    public static int caught, lost, started;
    /** 시험 · 사진: 정해 둔 다음 물고기 (null = 고르기) */
    public static volatile String forceNext;

    static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Fishing::tick);
        mmorpg.fabric.RpgLeave.register((handler, server) -> {
            end(handler.player, false, "quit");
            SHIFT.remove(handler.player.getUUID());
            BITE.remove(handler.player.getUUID());
        });
    }

    // ------------------------------------------------------------ 입력 · 상태

    /** 게이지를 하는 중인지 (Shift 를 스킬 키로 세지 않음) */
    public static boolean reeling(ServerPlayer sp) {
        return sp != null && SESSIONS.containsKey(sp.getUUID());
    }

    /** 움직임 입력의 Shift (VanillaInputMixin — 서버 스레드) */
    public static void onInput(ServerPlayer sp, boolean shift) {
        if (sp != null) SHIFT.put(sp.getUUID(), shift);
    }

    static boolean shift(ServerPlayer sp) {
        Boolean b = SHIFT.get(sp.getUUID());
        return b != null ? b : sp.isShiftKeyDown();
    }

    /** 손의 낚싯대 (주 손 먼저 — 없으면 빈 것) */
    static ItemStack rodStack(Player p) {
        ItemStack m = p.getMainHandItem();
        if (m.is(Items.FISHING_ROD)) return m;
        ItemStack o = p.getOffhandItem();
        return o.is(Items.FISHING_ROD) ? o : ItemStack.EMPTY;
    }

    // ------------------------------------------------------------ 찌 (FishingHookMixin)

    /** 게이지 동안은 바닐라 기다림 · 입질을 멈춤 */
    public static boolean holdVanilla(FishingHook hook) {
        Player owner = hook.getPlayerOwner();
        if (owner == null) return false;
        Session s = SESSIONS.get(owner.getUUID());
        return s != null && s.hook == hook;
    }

    /** 살아 있는 것은 낚아 끌지 않음 (아이템은 바닐라 그대로) */
    public static boolean blocksHit(FishingHook hook, Entity target) {
        return target instanceof LivingEntity;
    }

    /** 찌 틱 끝: 물에 처음 닿으면 미끼 빠르기 · 그 자리 · 입질 표시 */
    public static void hookTick(FishingHook hook) {
        if (!(hook.level() instanceof ServerLevel level)) return;
        if (!(hook.getPlayerOwner() instanceof ServerPlayer sp)) return;
        if (hook.isRemoved()) {
            HOOKS.remove(hook.getId());
            return;
        }
        HookInfo hi = HOOKS.computeIfAbsent(hook.getId(), k -> new HookInfo());
        FishingHookAccessor acc = (FishingHookAccessor) hook;
        if (!hi.lureSet && hook.isInWater()) {
            hi.lureSet = true;
            // 2026-12-27 처음 던짐: 낚시 튜토리얼 연출 먼저 (그 찌는 거둠)
            if (LeisureTutorial.firstCast(sp)) {
                hook.discard();
                return;
            }
            hi.spot = spotAt(sp, level, hook.position());
            int tier = Math.max(0, LeisureItems.rodTier(rodStack(sp)));
            boolean school = FishSchools.near(level, hook.position());
            double mult = Leisure.rod(tier).waitMult() * (school ? 0.45 : 1);
            int lure = (int) Math.round(Math.max(0, 1 - mult) * 380);
            acc.mmorpg$setLureSpeed(lure);
            if (acc.mmorpg$lured() > 0) acc.mmorpg$setLured(Math.max(1, acc.mmorpg$lured() - lure));
        }
        int nib = acc.mmorpg$nibble();
        if (!SESSIONS.containsKey(sp.getUUID()) && nib > 0 && hi.lastNibble <= 0) biteCue(sp, level, hook, nib);
        hi.lastNibble = nib;
    }

    /** 입질: 화면 가운데 「!」 · 종소리 · 찌 둘레 물보라 */
    static void biteCue(ServerPlayer sp, ServerLevel level, FishingHook hook, int nib) {
        BITE.put(sp.getUUID(), Tasks.now() + nib);
        SkillFx.playFor(sp, "block.note_block.bell", 1.7, 0.8);
        Vec3 p = hook.position();
        level.sendParticles(ParticleTypes.SPLASH, p.x, p.y + 0.1, p.z, 10, 0.25, 0.05, 0.25, 0.15);
        level.sendParticles(ParticleTypes.BUBBLE_POP, p.x, p.y + 0.1, p.z, 6, 0.2, 0.05, 0.2, 0.02);
    }

    /** 우클릭 (retrieve 처음): 게이지 동안이면 찌를 그대로 (0), 입질 중이면 게이지 시작 (0), 몹을 낚았으면 끊음 (0), 아니면 바닐라 (null — 빈 손으로 감음) */
    public static Integer retrieve(FishingHook hook, ItemStack rod) {
        if (!(hook.level() instanceof ServerLevel level) || !(hook.getPlayerOwner() instanceof ServerPlayer sp)) return null;
        Session s = SESSIONS.get(sp.getUUID());
        if (s != null) return s.hook == hook ? 0 : null;
        if (hook.getHookedIn() != null) {
            hook.discard();
            return 0;
        }
        int nib = ((FishingHookAccessor) hook).mmorpg$nibble();
        if (nib > 0) {
            start(sp, level, hook, rod);
            return 0;
        }
        return null;
    }

    // ------------------------------------------------------------ 자리

    /** 그 자리의 낚시 조건 (섬 · 물 종류 · 낮밤 · 비 · 천둥 · 숙련 · 전설 조건) */
    static Leisure.Spot spotAt(ServerPlayer sp, ServerLevel level, Vec3 at) {
        String region = "midgard";
        String water = "fresh";
        BlockPos pos = BlockPos.containing(at);
        try {
            if (mmorpg.fabric.field.FieldWorld.isField(level) && level == level.getServer().overworld()) {
                FieldTerrain.Column col = mmorpg.fabric.field.FieldWorld.terrain().sample(pos.getX(), pos.getZ(), new FieldTerrain.Column());
                if (col.island != null) region = mmorpg.fabric.field.IslandTravel.groupOf(col.island.id());
                if (col.terrace == 2) water = "paddy";
                else if (nearFall(at)) water = "fall";
                else if (!col.land()) water = "sea";
            } else if (level.getBiome(pos).is(BiomeTags.IS_OCEAN)) {
                water = "sea";
            }
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[leisure] spot", e);
        }
        if (Leisure.region(region) == null) region = "midgard";
        long t = dayTime(level);
        boolean night = t >= 13000 && t < 23000;
        boolean rain = raining(level, pos.above());
        boolean thunder = rain && thundering(level);
        LeisureData d = LeisureData.of(sp);
        boolean loki = mmorpg.fabric.quest.Ch8Scenes.chapterDone(sp) || d.loki > 0;
        return new Leisure.Spot(region, water, night, rain, thunder, d.fishLevel(), true, loki);
    }

    /** 세계의 하루 시각 0 ~ 23999 (판마다 이름이 달라질 수 있어 반사로 — 못 읽으면 한낮) */
    public static long dayTime(ServerLevel level) {
        try {
            Object v = level.getClass().getMethod("getDayTime").invoke(level);
            return Math.floorMod(((Number) v).longValue(), 24000L);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 6000L;
        }
    }

    /** 밤인지 (13000 ~ 23000) */
    public static boolean night(ServerLevel level) {
        long t = dayTime(level);
        return t >= 13000 && t < 23000;
    }

    /** 그 자리에 비가 오는지 (반사 — 못 읽으면 아님) */
    static boolean raining(ServerLevel level, BlockPos pos) {
        try {
            return (Boolean) level.getClass().getMethod("isRainingAt", BlockPos.class).invoke(level, pos);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    /** 천둥이 치는지 (반사 — 못 읽으면 아님) */
    static boolean thundering(ServerLevel level) {
        try {
            return (Boolean) level.getClass().getMethod("isThundering").invoke(level);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    private static List<double[]> falls;

    /** 폭포 밑 웅덩이 둘레인지 (섬 맵 볼거리 — waterfall · oasisfall · frozenfall · lavafall) */
    static boolean nearFall(Vec3 at) {
        if (falls == null) {
            List<double[]> out = new ArrayList<>();
            try {
                for (FieldIsles.Poi p : mmorpg.fabric.field.FieldWorld.terrain().pois()) {
                    if (p.kind().endsWith("fall")) out.add(new double[] {p.x(), p.z()});
                }
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[leisure] falls", e);
            }
            falls = out;
        }
        for (double[] f : falls) if (Math.hypot(at.x - f[0], at.z - f[1]) <= FALL_RANGE) return true;
        return false;
    }

    /** 폭포 자리 (사진 · 시험) */
    public static List<double[]> fallSpots() {
        nearFall(Vec3.ZERO);
        return falls;
    }

    // ------------------------------------------------------------ 게이지

    static void start(ServerPlayer sp, ServerLevel level, FishingHook hook, ItemStack rod) {
        HookInfo hi = HOOKS.computeIfAbsent(hook.getId(), k -> new HookInfo());
        Leisure.Spot spot = hi.spot != null ? hi.spot : spotAt(sp, level, hook.position());
        LeisureData d = LeisureData.of(sp);
        Session s = new Session();
        s.sp = sp;
        s.hook = hook;
        s.rod = Math.max(0, LeisureItems.rodTier(rod));
        s.mastery = d.fishLevel();
        s.school = FishSchools.near(level, hook.position());
        s.region = spot.region();
        s.water = spot.water();
        double luck = Leisure.luck(Leisure.rod(s.rod), s.mastery) + (s.school ? 15 : 0);
        String forced = forceNext;
        forceNext = null;
        if (forced != null && Leisure.driftById(forced) != null) s.drift = Leisure.driftById(forced);
        else if (forced != null && Leisure.fishById(forced) != null) s.fish = Leisure.fishById(forced);
        else if (rand.getAsDouble() * 100 < Leisure.driftChance(spot.water()) * (1 + luck / 200)) s.drift = Leisure.rollDrift(luck, rand.getAsDouble());
        else s.fish = Leisure.roll(Leisure.pool(spot), luck, rand.getAsDouble());
        if (s.fish != null && s.fish.id().equals("legend_loki_salmon")) {
            s.net = hasNet(sp);
            s.escape = d.loki == 0 || !s.net;
        }
        double zone = Leisure.zoneMult(Leisure.rod(s.rod), s.mastery);
        s.g = s.drift != null ? new Leisure.Gauge("common", "calm", false, zone * 1.1, rand) : new Leisure.Gauge(s.fish, zone, rand);
        s.anchor = hook.position();
        Vec3 look = sp.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        if (flat.lengthSqr() < 1e-6) flat = new Vec3(0, 0, 1);
        flat = flat.normalize();
        s.right = new Vec3(-flat.z, 0, flat.x);
        s.start = Tasks.now();
        s.lastFish = s.g.fishPos;
        FishingHookAccessor acc = (FishingHookAccessor) hook;
        acc.mmorpg$setNibble(9999);
        hook.getEntityData().set(FishingHookAccessor.mmorpg$biting(), true);
        SESSIONS.put(sp.getUUID(), s);
        BITE.remove(sp.getUUID());
        started++;
        SkillFx.playFor(sp, "entity.fishing_bobber.retrieve", 1.25, 0.9);
        level.playSound(null, s.anchor.x, s.anchor.y, s.anchor.z, net.minecraft.sounds.SoundEvents.PLAYER_SPLASH_HIGH_SPEED, net.minecraft.sounds.SoundSource.PLAYERS, 0.6F, 1.3F);
        Vec3 p = hook.position();
        level.sendParticles(ParticleTypes.SPLASH, p.x, p.y + 0.15, p.z, 16, 0.35, 0.1, 0.35, 0.25);
        Mmorpg.LOG.info("[leisure] {} hooks {} ({} · {} · rod {} · mastery {}{})", sp.getName().getString(), s.drift != null ? s.drift.id() : s.fish.id(), s.region, s.water,
                s.rod, s.mastery, s.school ? " · school" : "");
    }

    static boolean hasNet(ServerPlayer sp) {
        for (int i = 0; i < sp.getInventory().getContainerSize(); i++) {
            if (LeisureItems.NET.equals(LeisureItem.idOf(sp.getInventory().getItem(i)))) return true;
        }
        return false;
    }

    static void takeNet(ServerPlayer sp) {
        for (int i = 0; i < sp.getInventory().getContainerSize(); i++) {
            ItemStack st = sp.getInventory().getItem(i);
            if (LeisureItems.NET.equals(LeisureItem.idOf(st))) {
                st.shrink(1);
                return;
            }
        }
    }

    private static void tick(MinecraftServer server) {
        if (SESSIONS.isEmpty()) return;
        for (Session s : new ArrayList<>(SESSIONS.values())) {
            ServerPlayer sp = s.sp;
            if (sp.isRemoved() || !sp.isAlive() || s.hook.isRemoved() || sp.fishing != s.hook) {
                end(sp, false, s.hook.isRemoved() || sp.fishing != s.hook ? "line" : "quit");
                continue;
            }
            if (Tasks.now() - s.start > MAX_TICKS) {
                end(sp, false, "lost");
                continue;
            }
            boolean shift = shift(sp);
            int res = s.g.step(shift);
            if (s.escape && s.g.progress >= 0.85) {
                end(sp, false, "loki");
                continue;
            }
            animate(s, shift);
            if (res == 1) end(sp, true, "caught");
            else if (res == -1) end(sp, false, "lost");
        }
    }

    /** 찌가 물고기 쪽으로 끌려감 · 물보라 · 등급 빛 · 감는 소리 */
    static void animate(Session s, boolean shift) {
        FishingHook hook = s.hook;
        if (!(hook.level() instanceof ServerLevel level)) return;
        ((FishingHookAccessor) hook).mmorpg$setNibble(9999);
        double off = (s.g.fishPos - s.g.length / 2) / (s.g.length / 2);
        Vec3 target = s.anchor.add(s.right.scale(off * 1.6));
        Vec3 cur = hook.position();
        Vec3 dv = target.subtract(cur);
        hook.setDeltaMovement(hook.getDeltaMovement().add(dv.x * 0.1, -0.015, dv.z * 0.1));
        int t = s.g.ticks;
        double jump = Math.abs(s.g.fishPos - s.lastFish);
        s.lastFish = s.g.fishPos;
        if (t % 3 == 0) level.sendParticles(ParticleTypes.SPLASH, cur.x, cur.y + 0.1, cur.z, 3, 0.18, 0.04, 0.18, 0.12);
        if (jump > 2.2) {
            level.sendParticles(ParticleTypes.SPLASH, cur.x, cur.y + 0.15, cur.z, 12, 0.3, 0.08, 0.3, 0.3);
            level.sendParticles(ParticleTypes.FISHING, cur.x, cur.y + 0.05, cur.z, 4, 0.3, 0.02, 0.3, 0.02);
        }
        String grade = s.drift != null ? "common" : s.fish.grade();
        int gi = Leisure.gradeIndex(grade);
        if (gi >= 2 && t % 5 == 0) {
            level.sendParticles(new DustParticleOptions(Leisure.gradeColor(grade), 0.7F), cur.x, cur.y + 0.2, cur.z, 2 + gi, 0.25, 0.1, 0.25, 0.01);
            if (gi >= 4) level.sendParticles(ParticleTypes.END_ROD, cur.x, cur.y + 0.3, cur.z, 1, 0.2, 0.15, 0.2, 0.01);
        }
        if (shift && t % 4 == 0) SkillFx.playFor(s.sp, "block.tripwire.click_on", 1.8, 0.25);
        if (!s.g.inside && t % 12 == 0) SkillFx.playFor(s.sp, "entity.fishing_bobber.retrieve", 0.7, 0.35);
        if (s.g.inside && t % 16 == 0) SkillFx.playFor(s.sp, "block.amethyst_block.chime", 1.4 + s.g.progress * 0.6, 0.35);
    }

    /** 게이지 끝 (낚음 · 놓침 · 그만둠) — 찌를 치움 */
    static void end(ServerPlayer sp, boolean ok, String why) {
        if (sp == null) return;
        Session s = SESSIONS.remove(sp.getUUID());
        if (s == null) return;
        try {
            if (ok) success(s);
            else fail(s, why);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[leisure] fishing end", e);
        }
        HOOKS.remove(s.hook.getId());
        if (!s.hook.isRemoved()) s.hook.discard();
    }

    static void success(Session s) {
        ServerPlayer sp = s.sp;
        ServerLevel level = (ServerLevel) s.hook.level();
        Vec3 at = s.hook.position();
        LeisureData d = LeisureData.of(sp);
        boolean perfect = s.g.perfect;
        String id = s.drift != null ? s.drift.id() : s.fish.id();
        String grade = Leisure.entryGrade(id);
        double size = s.fish != null ? Leisure.size(s.fish, rand.getAsDouble(), perfect) : 0;
        double before = d.best(id);
        boolean fresh = d.record(id, 1, size);
        boolean record = !fresh && size > 0 && size > before;
        int lv0 = d.fishLevel();
        d.fishXp += Leisure.fishXp(grade, perfect);
        d.fishCount++;
        if (perfect) d.perfect++;
        boolean legend = s.fish != null && s.fish.legend();
        if (s.fish != null && s.fish.id().equals("legend_loki_salmon")) {
            d.loki = 2;
            takeNet(sp);
        }
        d.save(sp);
        caught++;
        mmorpg.fabric.ui.Inv.give(sp, LeisureItems.stack(id, 1));
        CatchReveal.play(sp, level, at, id, size, fresh, record, perfect);
        String name = Leisure.gradeCode(grade) + Leisure.entryName(id);
        String tail = (fresh ? " §e✦ 새 도감!" : record ? " §6▲ 신기록!" : "") + (perfect ? " §d완벽!" : "");
        Notify.say(sp, "§b[낚시] §f" + (s.drift != null ? "건졌다! " : "낚았다! ") + name + (size > 0 ? " §7" + LeisureItem.num(size) + "cm" : "") + tail);
        int lv1 = d.fishLevel();
        // 숙련 오름 제목은 낚은 물고기 보여 주기 (눈앞 가운데 — 54틱) 가 끝난 뒤 (같은 자리에 겹쳐 물고기가 가려졌음)
        if (lv1 > lv0) {
            int wait = CatchReveal.LEAP + CatchReveal.HOLD + CatchReveal.SUCK + 4;
            Tasks.later(wait, () -> {
                if (!sp.isRemoved() && sp.connection != null) LeisureDex.levelUp(sp, "낚시", lv1);
            });
        }
        if (legend && s.fish.id().equals("legend_andvari")) {
            Notify.say(sp, "§6안드바리 §7— §f\"내 금은 가져가도… 반지만은 안 된다!\"");
        }
        if (legend && s.fish.id().equals("legend_loki_salmon")) {
            Notify.say(sp, "§2로키 연어 §7— §f\"그물이라니, 반칙이야! …좋아, 이번만은 네가 이겼다.\"");
        }
        if (Leisure.gradeIndex(grade) >= 4) {
            MinecraftServer server = level.getServer();
            Component msg = Component.literal("§c§l[낚시] §f" + sp.getPlainTextName() + "§7 님이 " + (legend ? "§6전설 " : "") + name + "§7 을(를) 낚았습니다!"
                    + (size > 0 ? " §8(" + LeisureItem.num(size) + "cm)" : ""));
            server.getPlayerList().broadcastSystemMessage(msg, false);
            skyEyes(level, sp, legend);
        }
        if (legend) {
            String title = Leisure.legendTitle(id);
            if (title != null && mmorpg.fabric.cosmetic.Cosmetics.give(sp, title)) {
                Notify.say(sp, "§6[전설] §f칭호 §e" + mmorpg.fabric.cosmetic.CosmeticDefs.get(title).name() + " §f을(를) 얻었습니다 §8(Shift + F → 꾸미기 → 칭호)");
            }
            d.claimed.add("legend:" + id);
            d.save(sp);
        }
        LeisureDex.afterRecord(sp, id, fresh);
    }

    static void fail(Session s, String why) {
        ServerPlayer sp = s.sp;
        lost++;
        if (s.hook.level() instanceof ServerLevel level) {
            Vec3 p = s.hook.position();
            level.sendParticles(ParticleTypes.SPLASH, p.x, p.y + 0.1, p.z, 18, 0.4, 0.08, 0.4, 0.3);
            level.playSound(null, p.x, p.y, p.z, net.minecraft.sounds.SoundEvents.GENERIC_SPLASH, net.minecraft.sounds.SoundSource.PLAYERS, 0.5F, 1.4F);
        }
        switch (why) {
            case "loki" -> {
                LeisureData d = LeisureData.of(sp);
                boolean first = d.loki == 0;
                if (first) {
                    d.loki = 1;
                    d.save(sp);
                }
                SkillFx.playFor(sp, "entity.witch.celebrate", 1.4, 0.9);
                Notify.say(sp, first ? "§2로키 연어 §7— §f\"하하! 맨손으로 날 잡겠다고? 그물이라도 가져오시지!\""
                        : "§2로키 연어 §7— §f\"또 왔어? 그물 없이는 어림없지.\"");
                Notify.say(sp, "§8(항구의 §b어부§8에게서 「로키의 그물」을 — 가방에 있으면 빠져나가지 못한다)");
                CatchReveal.escape(sp, (ServerLevel) s.hook.level(), s.hook.position(), s.fish.id());
            }
            case "lost" -> {
                Notify.notify(sp, "§7놓쳤다… §8(채움이 바닥남)", 50);
                SkillFx.playFor(sp, "entity.fishing_bobber.splash", 0.7, 0.6);
            }
            case "line" -> Notify.notify(sp, "§7줄이 풀렸다 §8(낚싯대를 바꾸거나 너무 멀어짐)", 50);
            default -> {
            }
        }
    }

    /** 초월 · 전설: 하늘에 보는 이들의 눈 (세계관 — 큰 업적 알림) */
    static void skyEyes(ServerLevel level, ServerPlayer sp, boolean legend) {
        Vec3 f = sp.getLookAngle();
        Vec3 flat = new Vec3(f.x, 0, f.z);
        flat = flat.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : flat.normalize();
        Vec3 side = new Vec3(-flat.z, 0, flat.x);
        Vec3 sky = sp.position().add(flat.scale(10)).add(0, 26, 0);
        int n = legend ? 1 : 0;
        for (int i = -n; i <= n; i++) {
            Vec3 at = sky.add(side.scale(i * 9)).add(0, Math.abs(i) * -3, 0);
            SkillFx.fx(level, "rpg:rfx_skyeye", at, Opt.of("dir", new Vec3(0, -1, 0), "size", i == 0 ? 8.0 : 6.0, "life", 3.6, "cell", 0.0, "frames", 4.0, "fps", 3.0,
                    "color", new double[] {1.0, 0.95, 0.85}, "alpha", 1.0, "fade", 0.25));
        }
        SkillFx.play(level, "beacon.activate", sp.position(), 1.2, 0.6);
    }

    // ------------------------------------------------------------ 화면 (VanillaFishHud)

    /** 이 사람의 화면 가운데 표시 (게이지 · 입질 — 없으면 null) */
    static VanillaFishHud.Frame frame(ServerPlayer sp) {
        Session s = SESSIONS.get(sp.getUUID());
        if (s == null) {
            Long until = BITE.get(sp.getUUID());
            if (until == null) return null;
            if (Tasks.now() > until || sp.fishing == null) {
                BITE.remove(sp.getUUID());
                return null;
            }
            return new VanillaFishHud.Frame(VanillaFishHud.Mode.BITE, "입질! 우클릭", 0xFFE070, 0, 0, false, 0, 0, -1, 0, 0, "", 0, false);
        }
        Leisure.Gauge g = s.g;
        int inner = VanillaFishHud.INNER_W;
        int zx = (int) Math.round(g.zonePos / g.length * inner);
        int zw = (int) Math.round(g.zoneW / g.length * inner);
        int fx = (int) Math.round(g.fishPos / g.length * inner);
        int gx = g.fakePos >= 0 ? (int) Math.round(g.fakePos / g.length * inner) : -1;
        String grade = s.drift != null ? "common" : s.fish.grade();
        boolean legend = s.fish != null && s.fish.legend();
        int fishRgb = s.drift != null ? 0xC8C8C8 : legend ? 0xFFD24A : Leisure.gradeColor(grade);
        String label = s.drift != null ? "무언가 걸렸다…" : legend ? "전설의 물고기!" : Leisure.gradeName(grade) + " 물고기가 걸렸다!";
        int labelRgb = s.drift != null ? 0xD8D8D8 : legend ? 0xFFD24A : Leisure.gradeColor(grade);
        int prog = (int) Math.round(g.progress * (VanillaFishHud.TRACK_W - 4));
        int progRgb = g.progress < 0.3 ? 0xFF7A4A : g.progress < 0.7 ? 0xFFCC52 : 0x7CFF9A;
        String hint;
        int hintRgb;
        if (g.ticks < 70) {
            hint = "Shift 꾹 → 초록 칸이 오른쪽 · 떼면 왼쪽";
            hintRgb = 0xB8C0D8;
        } else if (g.perfect) {
            hint = "✦ 완벽하게 붙잡는 중";
            hintRgb = 0xFFF1A8;
        } else {
            hint = "";
            hintRgb = 0;
        }
        return new VanillaFishHud.Frame(VanillaFishHud.Mode.GAUGE, label, labelRgb, zx, zw, g.inside, fx, fishRgb, gx, prog, progRgb, hint, hintRgb,
                g.perfect && g.inside && g.ticks % 10 < 5);
    }

    /** 시험: 이 사람의 게이지 (없으면 null) */
    public static Leisure.Gauge gauge(ServerPlayer sp) {
        Session s = SESSIONS.get(sp.getUUID());
        return s == null ? null : s.g;
    }

    /** 시험: 게이지의 물고기 id (표류물이면 그 id · 없으면 null) */
    public static String hooked(ServerPlayer sp) {
        Session s = SESSIONS.get(sp.getUUID());
        return s == null ? null : s.drift != null ? s.drift.id() : s.fish.id();
    }

    /** 시험 · 사진: 찌 없이 게이지를 바로 (찌가 있으면 그 찌) — 붙잡는 칸 자리 · 채움을 정할 수 있게 게이지를 돌려줌 */
    public static Leisure.Gauge testStart(ServerPlayer sp, FishingHook hook, String id) {
        forceNext = id;
        start(sp, (ServerLevel) hook.level(), hook, rodStack(sp));
        return gauge(sp);
    }

    /** 시험: 게이지를 바로 끝냄 (ok = 낚음) */
    public static void testEnd(ServerPlayer sp, boolean ok) {
        end(sp, ok, ok ? "caught" : "lost");
    }

    /** 시험: 입질 표시 (틱) */
    public static void testBite(ServerPlayer sp, int ticks) {
        BITE.put(sp.getUUID(), Tasks.now() + ticks);
    }
}
