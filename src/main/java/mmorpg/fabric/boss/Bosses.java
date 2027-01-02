package mmorpg.fabric.boss;

import static mmorpg.fabric.boss.BossKit.BOSS;
import static mmorpg.fabric.boss.BossKit.BOSSES;
import static mmorpg.fabric.boss.BossKit.audience;
import static mmorpg.fabric.boss.BossKit.bossHit;
import static mmorpg.fabric.boss.BossKit.bossLabel;
import static mmorpg.fabric.boss.BossKit.bossSize;
import static mmorpg.fabric.boss.BossKit.disc;
import static mmorpg.fabric.boss.BossKit.fanMarks;
import static mmorpg.fabric.boss.BossKit.fighters;
import static mmorpg.fabric.boss.BossKit.groundUnder;
import static mmorpg.fabric.boss.BossKit.hdist;
import static mmorpg.fabric.boss.BossKit.inFan;
import static mmorpg.fabric.boss.BossKit.knock;
import static mmorpg.fabric.boss.BossKit.lobArc;
import static mmorpg.fabric.boss.BossKit.meleeTarget;
import static mmorpg.fabric.boss.BossKit.play;
import static mmorpg.fabric.boss.BossKit.random;
import static mmorpg.fabric.boss.BossKit.rgb;
import static mmorpg.fabric.boss.BossKit.say;
import static mmorpg.fabric.boss.BossKit.showFaceText;
import static mmorpg.fabric.boss.BossKit.snd;
import static mmorpg.fabric.boss.BossKit.sound;
import static mmorpg.fabric.boss.BossKit.title;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;
import mmorpg.core.Economy;
import mmorpg.core.Js;
import mmorpg.core.Mobs;
import mmorpg.core.Obj;
import mmorpg.core.Rules;
import mmorpg.fabric.BedrockText;
import mmorpg.fabric.DamageNumbers;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.economy.Wallet;
import mmorpg.fabric.gear.GearItems;
import mmorpg.fabric.mob.BedrockMob;
import mmorpg.fabric.mob.RpgEntities;
import mmorpg.fabric.mob.RpgBoss;
import mmorpg.fabric.nav.Nav;
import mmorpg.fabric.npc.NpcData;
import mmorpg.fabric.quest.QuestSystem;
import mmorpg.fabric.rune.RuneItems;
import mmorpg.fabric.rune.Ult;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.Status;
import mmorpg.fabric.ui.Inv;
import mmorpg.fabric.ui.MenuForm;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 보스 엔진 (bosses.js v1.8.0~v2.27.0): 제단 누르기 → 소환 → 싸움 → 보상 · 재사용 대기 / 초기화. 이름 · 순서는 애드온 그대로.
 * <ul>
 * <li>보스 체력: 바닐라 체력 (보스 막대에 보임) 을 엔진이 줄임. 플레이어가 준 피해는 RpgBoss · RpgProp 의 hurtServer 가 {@link #absorb} 로 가져와
 * (바닐라 피해 없음) 플레이어마다 무적 시간 (BOSS.iframes) 을 따로 셈 → 파티가 때리면 그만큼 빨리 잡힘. 환경 · 몹 피해는 받지 않음.
 * 평타 (근접 · 활 · 완드) 와 스킬 · 룬 피해는 무적 시간을 따로 셈 (스킬 · 룬 = RpgCombat 의 맞힘 기억에 숫자 모양이 있는 것)</li>
 * <li>맞으면 붉게 번쩍임 (속성 rpg:flash → 렌더 컨트롤러), 피해 숫자 · 치명타 · 참격은 평소와 같이 (DamageNumbers.feedback) + 근접 보너스 » · 모듈 표시</li>
 * <li>싸우는 사람이 필드에 없는 채로 BOSS.resetAfter 틱 → 초기화 (재사용 대기 없음). 잡으면 필드 안이었거나 participantGrace 틱 안에 때린 사람 모두 보상</li>
 * <li>패턴은 보스별 모듈 ({@link BossModule}) 이 고르고, 엔진은 틀 (cast) · 평타 · 원거리 견제 · 끌어오기 · 정리를 맡음. 여러 마리 싸움 (units) 은 마리마다</li>
 * </ul>
 * 자바에서 달라진 점: 피해는 before 이벤트 + 다음 틱 처리 대신 hurtServer 안에서 바로 처리 (돌려주는 값 = 들어갔는지 — 애드온의 absorbed),
 * /fog 대신 하늘빛 패킷 (BossKit.FOGS), 남은 보스 · 소품은 디스크에서 불러올 때 막음 (ServerEntityEvents.ALLOW_LOAD), 시간은 Tasks.now().
 */
public final class Bosses {
    private Bosses() {}

    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-boss");
    private static final Rules R = Rules.get();
    /** 근접 보너스가 붙은 피해 숫자 앞 표시 (v2.3.0) */
    public static final String CLOSE_MARK = "§c»";

    /** 보스 모듈 — 새 보스는 여기에 한 줄 (애드온 bosses.js 의 MODS) */
    static final List<BossModule> MODULES = List.of(
            new BossScarecrow(),
            new BossScorpions(),
            new BossKraken(),
            new BossWorm(),
            new BossJormungandr(),
            new BossNidhogg(),
            new BossSkoll(),
            new BossYmir(),
            new BossSurtr(),
            new BossSurtr("surtr_wall"), // 2026-12-19 5장 5-8 성벽 위의 수르트 (같은 싸움 · 큰 문 요새 테라스 · 하늘에서 내려앉음)
            new BossVoidKnight(),
            new BossVoidKnight("void_knight_pass"), // 2026-12-19 6장 6-5 길목의 공허 기사 (같은 싸움 · 균열 곶 끝 · 「다시, 그 길목」 · 「맹세」)
            new BossHel(),
            new BossHel("hel_story"), // 2026-12-20 7장 7-4 「예언의 마지막 줄」 (같은 싸움 · 약하게 · 2페이즈에서 「두 헬」 — HelStory)
            new BossLaeta(),
            new BossFortia(),
            new BossLoki(), // 2026-12-27 주간 레이드 로키 (파티 3명 이상 · 주 1회 — RaidWeekly · 공허 속 마술 무대 LokiStage)
            new BossBaldr(), // 2027-01-01 주간 레이드 발드르 (빛이 꺼진 전당 — 미스틸테인 재료 · 부옵션 다시 뽑기 실)
            new BossLoki("loki_story")); // 8장 8-5 「아버지」 (같은 싸움 · 약하게 · 헬과 함께 — LokiStory)

    /**
     * 2026-12-19 보스 영상 (VanillaProbe boss:&lt;키&gt;): 지원하는 모듈 (신의 시험 BossLaeta) 은 한 편에 싸움 전체가 들어가게 패턴 · 페이즈를 차례로 보여줌 (체력을
     * 문턱으로 내림). 영상 밖에서는 늘 false
     */
    public static volatile boolean filmDemo;

    /** 보스 키 → 모듈 */
    static final Map<String, BossModule> MODS = new LinkedHashMap<>();

    // ------------------------------------------------------------ 싸움 · 마리

    /** 플레이어마다 무적 시간 (마리 · 소품마다 따로): 그 사이 더 센 공격은 차이만큼 */
    public static final class Iframe {
        public long tick;
        public double amount;

        Iframe(long tick, double amount) {
            this.tick = tick;
            this.amount = amount;
        }
    }

    /**
     * 싸움에 든 사람 (보상 · 즉사 대상): 준 피해 합 · 마지막으로 때린 틱 · 쓰러진 틱.
     * 2026-12-03 파티 기여도 (party.Contrib — 모두 피해 같은 값): given = 내 피해 중 다른 파티원의 버프가 늘린 몫 (그 사람의 buff 로 감) · heal · shield · buff · tank,
     * 받은 덤 (bonusSilver · bonusGold · mvp — 시험 · 알림)
     */
    public static final class Part {
        public ServerPlayer p;
        public String name;
        public double dmg;
        public double given;
        public double heal;
        public double shield;
        public double buff;
        public double tank;
        public long last;
        /** 마지막으로 도운 틱 (회복 · 보호막 · 버프 · 탱 — 보상을 받을 사람: participantGrace 안) */
        public long helped = -1000000L;
        public long diedAt = -1;
        public int bonusSilver;
        public int bonusGold;
        public boolean mvp;

        Part(ServerPlayer p, long last) {
            this.p = p;
            this.last = last;
            this.name = p != null ? p.getName().getString() : "?";
        }

        /** 기여도 (피해 같은 값): 내 몫의 피해 + 회복 + 보호막 + 버프 + 탱 */
        public double total() {
            return Math.max(0, dmg - given) + heal + shield + buff + tank;
        }
    }

    /** 도발 (아이기스의 방패): 그 사람 · 끝나는 틱 */
    public record Taunt(UUID id, long until) {}

    /** 패턴 틀의 한 단계: at = 틱 (cast 에 넘길 때는 시작 뒤 틱, 틀 안에서는 절대 틱), fn(그 마리, now) */
    public record Step(long at, StepFn fn) {}

    @FunctionalInterface
    public interface StepFn {
        void run(Unit u, long now);
    }

    /** 틀 단계 [시작 뒤 틱, fn] (애드온 [t, (e, now) => …]) */
    public static Step step(long at, StepFn fn) {
        return new Step(at, fn);
    }

    /** 진행 중인 틀 */
    public static final class Cast {
        public final String id;
        public final long until;
        final ArrayDeque<Step> steps;

        Cast(String id, long until, List<Step> steps) {
            this.id = id;
            this.until = until;
            this.steps = new ArrayDeque<>(steps);
        }

        /** 남은 단계 수 */
        public int left() {
            return steps.size();
        }
    }

    /**
     * 싸움의 기억 (애드온 enc.mem): 모듈이 start 에서 자기 것 (이 클래스를 넓힌 것) 으로 바꿈 — {@code enc.mem = new M()}, 쓸 때 {@code (M) u.mem}.
     * 엔진 · 도구가 보는 칸: fog (보스 안개 — BossKit.syncBossFog) · fogWant
     */
    public static class Mem {
        public Map<UUID, BossKit.Fog> fog;
        public String fogWant;
    }

    /**
     * 보스 한 마리 (애드온 Unit — 한 마리 보스는 싸움 자신). 칸 이름은 애드온 그대로:
     * enc · key · index · def (설정 — 여러 마리면 units 한 줄 + 싸움의 level · color · sounds) · a (제단) · dim (세계) · center · feat (필드 특징 자리) ·
     * parts · api · mod · mem · boss (엔티티) · alive · home · leash · iframes · cast · meleeAt · staggerUntil · held · immune · fast · dmgMult · cdMult ·
     * faceTo · faceNow (움직이지 않는 보스의 각도, 라디안) · farAt · farPausedAt · taunt
     */
    public static class Unit {
        public Enc enc;
        public String key;
        public int index;
        public Obj def;
        public Arena.Altar a;
        public ServerLevel dim;
        public Vec3 center;
        public Arena.Features feat;
        public Map<UUID, Part> parts;
        public Api api;
        public BossModule mod;
        public Mem mem;
        public BedrockMob boss;
        public boolean alive = true;
        public Vec3 home;
        public double leash;
        public final Map<String, Iframe> iframes = new HashMap<>();
        public Cast cast;
        public long meleeAt;
        public long staggerUntil;
        public boolean held;
        public boolean immune;
        public boolean fast;
        /** 주는 피해 배율 (애드온 dmgMult ?? 1) */
        public double dmgMult = 1;
        /** 재사용 대기 배율 (애드온 cdMult ?? 1) */
        public double cdMult = 1;
        public Double faceTo;
        public Double faceNow;
        public Long farAt;
        public Long farPausedAt;
        public Taunt taunt;
    }

    /** 싸움 하나 (제단마다 — 애드온 Enc): state "summon" · "fight" · "dead", t0, spawnAt, units, emptySince, props, starter, farShots, farTold, farSince, area */
    public static final class Enc extends Unit {
        public String state;
        public long t0;
        public long spawnAt;
        public List<Unit> units = List.of();
        public Long emptySince;
        public final Set<Entity> props = new LinkedHashSet<>();
        public ServerPlayer starter;
        /**
         * 2026-12-03 함께 싸울 수 있는 사람 (사용자 "도전한 파티만"): 도전한 사람의 파티원 (도전할 때 — 파티가 없으면 혼자), null = 누구나 (명령 · 시험의 소환).
         * 이 밖의 사람은 피해가 막히고 · 보스가 노리지 않고 · 보상 · 기여도가 없음
         */
        public Set<UUID> allowed;
        public List<FarShot> farShots = new ArrayList<>();
        public boolean farTold;
        public final Map<UUID, Long> farSince = new HashMap<>();
        public String area;
        /** 보스 필드 (BossFields — 제단 없는 섬 맵 신전): 참가자 (도전 때 빈 묶음 · 결계가 닫히면 그때 원 안의 사람) · 닫힌 때 (0 = 아직) — 제단 싸움은 null */
        public Set<UUID> locked;
        public long lockedAt;
        /** 2026-12-22 제한 시간 (BossClock — 0 = 없음 · 모듈 시계): 끝나는 틱 · 즉사 틱 (0 = 아님) · 다음 시간 초과 틱 */
        public long limitAt;
        public long doomAt;
        public long timeoutAt;
        /** 2026-12-24 파티별 체력 (partyHp): 셈한 인원 (0 = 아직) */
        public int partyN;
        /** 2026-12-26 덧붙인 광역 기믹 · 싸움터 (BossMore — 없는 보스는 null) */
        public BossMore.State more;
        /** 2027-01-02 묘비 · 부활 (BossGraves): 이 싸움에서 쓴 부활 수 · 모두 쓰러져 싸움이 끝나는 틱 (0 = 아님) */
        public int revives;
        public long wipeAt;
    }

    /** 날아가는 원거리 견제: 던진 마리 · 떨어질 자리 · 떨어지는 틱 · 모양 */
    public record FarShot(Unit u, Vec3 spot, long hitAt, Obj style) {}

    /** 맞는 소품 (v2.0.0): 최대 체력 · 피해 숫자 높이 (0 = 없음) · 플레이어마다 무적 시간 · 쓰러짐 */
    public static final class PropInfo {
        public final double max;
        public final double textHeight;
        final Map<String, Iframe> iframes = new HashMap<>();
        public boolean dead;

        PropInfo(double max, double textHeight) {
            this.max = max;
            this.textHeight = textHeight;
        }
    }

    /**
     * 맞은 기록 (애드온 h): 싸움 · 마리 (소품이면 null) · 맞은 것 · 때린 사람 · 피해 (무적 시간 · 근접 보너스 뒤) · 원인 · 소품인지 · 맞는 소품 정보 ·
     * close (근접 보너스를 받음) · near (근접 보너스 거리에서 때림 — 보너스가 0 이어도) · skill (스킬 · 룬 피해)
     */
    public static final class Hit {
        public final Enc enc;
        public final Unit unit;
        public final LivingEntity target;
        public final ServerPlayer p;
        public final double amount;
        public final DamageSource cause;
        public final boolean prop;
        public final PropInfo info;
        public final boolean close;
        public final boolean near;
        public final boolean skill;
        final RpgCombat.Mark mark;

        Hit(Enc enc, Unit unit, LivingEntity target, ServerPlayer p, double amount, DamageSource cause, boolean prop, PropInfo info, boolean close,
                boolean near, boolean skill, RpgCombat.Mark mark) {
            this.enc = enc;
            this.unit = unit;
            this.target = target;
            this.p = p;
            this.amount = amount;
            this.cause = cause;
            this.prop = prop;
            this.info = info;
            this.close = close;
            this.near = near;
            this.skill = skill;
            this.mark = mark;
        }
    }

    /** 모듈 hurt 의 돌려주는 값 (애드온: 수 또는 {amount, mark}) */
    public record Hurt(double amount, String mark) {
        public static Hurt of(double amount) {
            return new Hurt(amount, "");
        }

        public static Hurt of(double amount, String mark) {
            return new Hurt(amount, mark == null ? "" : mark);
        }
    }

    /** 제단 → 싸움 */
    private static final Map<Arena.Altar, Enc> encs = new LinkedHashMap<>();
    /** 보스 · 소품 엔티티 → 싸움 */
    private static final Map<UUID, Enc> byEntity = new HashMap<>();
    /** 보스 엔티티 → 그 마리 */
    private static final Map<UUID, Unit> unitById = new HashMap<>();
    /** 싸움이 가진 엔티티 (보스 · 소품 · 감옥): 이 밖의 보스 · 소품 엔티티는 남은 것 (디스크에서 불러올 때 지움) */
    private static final Set<UUID> owned = new HashSet<>();
    /** 필드 밖에서 때려 막힌 공격 알림 (플레이어 → 틱) */
    private static final Map<UUID, Long> farWarned = new HashMap<>();
    /** 맞는 소품: 엔티티 → 정보 */
    private static final Map<UUID, PropInfo> propInfo = new HashMap<>();
    /** 피해 숫자 자리를 정하는 동안의 때린 사람 (큰 보스의 textNear) */
    private static ServerPlayer feedbackAttacker;

    // ------------------------------------------------------------ 조회

    /** 이 엔티티 (보스 · 소품) 의 싸움 (없으면 null) */
    public static Enc encounterOf(Entity e) {
        return e == null ? null : byEntity.get(e.getUUID());
    }

    /** 보스 엔티티 → 그 마리 (소품이면 null) */
    public static Unit unitOf(Entity e) {
        return e == null ? null : unitById.get(e.getUUID());
    }

    /** 제단의 싸움 (없으면 null) */
    public static Enc encounterAt(Arena.Altar a) {
        return encs.get(a);
    }

    public static List<Enc> allEncounters() {
        return new ArrayList<>(encs.values());
    }

    /** 살아 있는 엔티티인지 (애드온 isValid — 쓰러지는 모습 중이면 아님) */
    static boolean valid(Entity e) {
        return e != null && !e.isRemoved() && (!(e instanceof LivingEntity le) || le.isAlive());
    }

    /** 남은 체력 비율 (마리마다) */
    static double ratio(Unit u) {
        if (!u.alive || u.boss == null) return 0;
        float max = u.boss.getMaxHealth();
        return max > 0 ? u.boss.getHealth() / max : 1;
    }

    public static double bossRatio(Unit u) {
        return ratio(u);
    }

    static boolean live(Enc enc) {
        return encs.get(enc.a) == enc && "fight".equals(enc.state);
    }

    /** 2026-12-23 입장 연출 중인지 (BossIntro — 보스가 나타났지만 싸움은 연출 뒤) */
    static boolean intro(Enc enc) {
        return encs.get(enc.a) == enc && "intro".equals(enc.state);
    }

    /** 같은 싸움의 살아 있는 다른 마리 (없으면 null) */
    static Unit other(Unit u) {
        for (Unit x : u.enc.units) if (x != u && x.alive) return x;
        return null;
    }

    static boolean stationary(Unit u) {
        return u.def.objOrNull("stationary") != null;
    }

    // ------------------------------------------------------------ 소환

    /**
     * 소환 시작 (제단 연출 BOSS.summonDelay 틱 뒤 보스가 나옴). 이미 싸우는 중 · 모듈이 없는 보스면 null
     * @param by 소환한 플레이어 (없으면 null)
     */
    public static Enc summon(Arena.Altar a, ServerPlayer by) {
        if (a == null || encs.containsKey(a) || !MODS.containsKey(a.key)) return null;
        ServerLevel dim = Arena.levelOf(a);
        if (dim == null) return null;
        String key = keyFor(by, a);
        Obj def = BOSSES.obj(key);
        long now = Tasks.now();
        Vec3 center = Arena.arenaCenter(a);
        Enc enc = new Enc();
        enc.a = a;
        enc.key = key;
        enc.index = 0;
        enc.def = def;
        enc.mod = MODS.get(key);
        enc.dim = dim;
        enc.center = center;
        enc.feat = Arena.arenaFeatures(a);
        enc.state = "summon";
        enc.t0 = now;
        enc.spawnAt = now + (long) BOSS.num("summonDelay");
        enc.parts = new LinkedHashMap<>();
        enc.meleeAt = 0;
        enc.immune = false;
        enc.staggerUntil = 0;
        enc.mem = new Mem();
        enc.starter = by;
        enc.allowed = by == null ? null : new LinkedHashSet<>(mmorpg.fabric.party.Parties.circle(by));
        if (enc.allowed != null && enc.allowed.size() >= 2) {
            // 2026-12-03 파티원에게: 누가 함께 싸우는지 (파티원만 — 피해 · 보상 · 기여도)
            List<String> who = new ArrayList<>();
            mmorpg.fabric.party.Parties.Party party = mmorpg.fabric.party.Parties.of(by);
            for (UUID id : enc.allowed) who.add(party != null ? party.name(id) : id.toString());
            for (UUID id : enc.allowed) {
                ServerPlayer m = dim.getServer().getPlayerList().getPlayer(id);
                if (m != null) m.sendSystemMessage(Component.literal(BedrockText.toJava("§a[파티] §6" + def.str("name") + "§f에게 도전합니다: §f"
                        + String.join(" §7· §f", who) + " §8(파티원만 함께 싸우고 기여도로 덤을 받습니다)")));
            }
        }
        enc.held = false;
        enc.api = API;
        enc.alive = true;
        enc.home = center;
        enc.leash = Mobs.unitHomeRadius(a.key, null) + 0.5;
        enc.enc = enc;
        List<Obj> uds = def.objsOrNull("units");
        if (uds != null) {
            List<Unit> units = new ArrayList<>();
            for (int i = 0; i < uds.size(); i++) units.add(makeUnit(enc, uds.get(i), i));
            enc.units = List.copyOf(units);
        } else enc.units = List.of(enc);
        // v2.12.0 큰 필드 (arena.tick): 싸우는 동안 필드를 붙잡음 (사람이 한쪽 끝에 있어도 보스 · 블록이 멈추지 않게, 끝나면 놓음)
        Obj ar = def.obj("arena");
        if (ar.truthy("tick")) enc.area = Ticking.holdArea(dim, center, ar.num("radius") + 4 + ar.numOr("margin", 0), "f");
        encs.put(a, enc);
        // 2026-12-23 입장 연출이 있으면 이름 큰 글자는 연출의 제목 카드로 (같은 이름이 두 번 뜨지 않게)
        if (!BossIntro.enabled(enc)) title(enc, "§6§l" + def.str("name"), "§7" + def.strOr("title", "") + " §8· §fLv." + Js.str(def.num("level")) + " §8· §7권장 " + def.strOr("recommend", "3~4명"));
        say(enc, "§6[보스] §f" + (by != null ? by.getName().getString() : "누군가") + "님이 §6" + def.str("name") + "§f" + mmorpg.fabric.tree.WorldTree.josa(def.str("name"), "을", "를") + " 깨웠습니다!");
        sound(enc, snd(enc, "summon"), enc.center, 0.8, 1);
        return enc;
    }

    /**
     * 2026-12-20 같은 제단의 이야기 갈래 (7장 7-4 「예언의 마지막 줄」 — 사용자 "이야기용으로 약하게"): 부른 사람 (by) 에게 맞는 보스 키 (없으면 null —
     * 제단 키 그대로). quest.Ch7Scenes 가 정함 (7-4 를 진행 중인 사람이 필드 헬 제단을 부르면 hel_story)
     */
    public static java.util.function.BiFunction<ServerPlayer, Arena.Altar, String> variant = (p, a) -> null;

    /** 이 사람이 이 제단에서 부르는 보스 키 (갈래가 있고 그 모듈 · 설정이 있으면 갈래, 아니면 제단 키) */
    public static String keyFor(ServerPlayer by, Arena.Altar a) {
        if (by == null || a == null) return a == null ? null : a.key;
        String v;
        try {
            v = variant.apply(by, a);
        } catch (RuntimeException e) {
            LOG.warn("[mmorpg] boss variant", e);
            v = null;
        }
        return v != null && MODS.containsKey(v) && BOSSES.objOrNull(v) != null ? v : a.key;
    }

    /** 2026-12-20 이야기 끝 (BOSSES.<키>.storyEnd — 7장 헬: 2페이즈에 들면 연출로 넘어가고 처치로 침): 터지는 연출 · 쓰러지는 모습 없이 조용히 끝 */
    public static boolean isStoryEnd(Obj def) {
        return def != null && def.truthy("storyEnd");
    }

    /** 여러 마리 싸움의 한 마리: 설정 (units 한 줄) + 싸움 레벨 · 색 · 소리, 제 자리 = 가운데 + spawn */
    private static Unit makeUnit(Enc enc, Obj ud, int i) {
        Vec3 c = enc.center;
        double[] sp = BossKit.pair(ud, "spawn");
        double sx = sp != null ? sp[0] : 0;
        double sz = sp != null ? sp[1] : 0;
        Unit u = new Unit();
        u.enc = enc;
        u.key = ud.str("key");
        u.index = i;
        u.def = unitDef(enc, ud, i);
        u.a = enc.a;
        u.dim = enc.dim;
        u.center = c;
        u.feat = enc.feat;
        u.parts = enc.parts;
        u.api = enc.api;
        u.mod = enc.mod;
        u.mem = enc.mem;
        u.alive = true;
        u.home = new Vec3(c.x + sx, c.y, c.z + sz);
        u.leash = Mobs.unitHomeRadius(enc.key, ud) + 0.5;
        return u;
    }

    /** { ...ud, level: 싸움 level, color: ud.color ?? 싸움 color, sounds: { ...싸움 sounds, ...ud.sounds } } */
    private static Obj unitDef(Enc enc, Obj ud, int i) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (String k : ud.keys()) m.put(k, ud.get(k));
        m.put("level", enc.def.get("level"));
        m.put("color", ud.get("color") != null ? ud.get("color") : enc.def.get("color"));
        Map<String, Object> sounds = new LinkedHashMap<>();
        Obj es = enc.def.objOrNull("sounds");
        if (es != null) for (String k : es.keys()) sounds.put(k, es.get(k));
        Obj us = ud.objOrNull("sounds");
        if (us != null) for (String k : us.keys()) sounds.put(k, us.get(k));
        m.put("sounds", Collections.unmodifiableMap(sounds));
        return new Obj(Collections.unmodifiableMap(m), "BOSSES." + enc.key + ".units[" + i + "]");
    }

    /** 보스가 서는 높이 (바닥 기준): 걷는 보스는 1칸 위에서 내려앉고, 움직이지 않는 보스 (중력 없음) 는 stationary.y 에 그대로 */
    static double liftOf(Unit u) {
        Obj st = u.def.objOrNull("stationary");
        return st != null ? st.numOr("y", 0) : 1;
    }

    /** 수식어: 마리의 title (없거나 빈 글이면 싸움의 title) */
    private static String titleOf(Unit u) {
        String t = u.def.strOrNull("title");
        return t != null && !t.isEmpty() ? t : u.enc.def.strOrNull("title");
    }

    private static void spawnBoss(Enc enc) {
        Vec3 c = enc.center;
        long now = Tasks.now();
        for (Unit u : enc.units) {
            BedrockMob e;
            try {
                e = BossKit.spawn(enc.dim, Mobs.bossId(u.key), new Vec3(u.home.x, u.home.y + liftOf(u), u.home.z), 0F);
            } catch (RuntimeException err) {
                LOG.warn("[mmorpg] boss spawn", err);
                e = null;
            }
            if (e == null) {
                LOG.warn("[mmorpg] boss spawn failed: {}", Mobs.bossId(u.key));
                endEncounter(enc, "error");
                return;
            }
            u.boss = e;
            byEntity.put(e.getUUID(), enc);
            unitById.put(e.getUUID(), u);
            owned.add(e.getUUID());
            levelHp(u, e);
            try {
                e.setNameTag(bossLabel(enc.def.num("level"), titleOf(u), u.def.str("name"))); // 보스 막대 이름과 같은 글
                // 여러 마리면 가운데 (서로) 를 보고 나옴
                if (u != enc) BossKit.teleport(e, new Vec3(u.home.x, u.home.y + 1, u.home.z), new Vec3(c.x, u.home.y + 1, c.z));
                // 움직이지 않는 보스: 깨운 사람 쪽 (없으면 남쪽) 을 보고 나옴
                if (stationary(u)) {
                    Vec3 p = enc.starter != null && !enc.starter.isRemoved() ? enc.starter.position() : new Vec3(c.x, c.y, c.z + 8);
                    setFacing(u, Math.atan2(p.z - u.home.z, p.x - u.home.x));
                    u.faceTo = u.faceNow;
                }
            } catch (RuntimeException err) {
                LOG.warn("[mmorpg] boss spawn setup", err);
            }
            u.meleeAt = now + 30;
            SkillFx.fx(enc.dim, "rpg:shock_ring", new Vec3(u.home.x, u.home.y + 0.1, u.home.z), Opt.of("dir", Vec3.ZERO, "size", 3.0, "life", 0.8, "color",
                    rgb(u.def, "color"), "alpha", 0.9));
        }
        enc.state = "fight";
        sound(enc, snd(enc, "roar"), c, 0.8, 1);
        // 2026-12-24 결계 닫기 · 파티별 체력 (모듈 시작 전 — 체력 몫을 보는 패턴이 늘어난 체력을 보게). 원에 아무도 없으면 lock 이 싸움을 거둠
        if (enc.locked != null) BossFields.lock(enc);
        if (!enc.alive || encs.get(enc.a) != enc) return;
        partyHp(enc);
        // 2026-12-23 입장 연출 (BossIntro — 사용자 "모든 보스들 입장했을때 보스 입장 연출이 나왔으면 좋겠음 신들처럼"): 제 등장이 없는 보스는 연출 동안 가만히 · 무적 —
        // 싸움 시작 (모듈 · 제한 시간) 은 연출이 끝난 뒤
        if (BossIntro.begin(enc, now)) return;
        startFight(enc, now);
    }

    /** 파티별 체력 설정 (BOSS_PARTY — rules_more) */
    private static final Obj PARTY = mmorpg.core.Rules.get().root().objOrNull("BOSS_PARTY");

    /**
     * 2026-12-24 파티별 보스 체력 (사용자 피드백 "파티별 보스 체력 개선" · 카드 "한 명마다 +100%"): 체력 = 혼자 기준 × (1 + perPlayer × (인원 − 1)).
     * 월드 보스 (partySize — 공허의 기사 4 · 헬 6) 는 그 인원 기준으로 맞춘 체력이라 (인원 몫) / (설정 인원 몫). 이야기 · 신의 시험 싸움은 그대로.
     * 인원 = 결계가 닫힐 때 참가자 (보스 필드) · 아니면 싸움터 안의 사람 (제단 · 시험) — maxPlayers 까지
     */
    public static double partyMult(Obj def, String key, int n) {
        if (PARTY == null || def == null || def.truthy("trial") || def.truthy("story") || def.truthy("scene") || isStoryEnd(def)) return 1;
        double per = PARTY.numOr("perPlayer", 1);
        int cap = (int) PARTY.numOr("maxPlayers", 8);
        int m = Math.max(1, Math.min(cap, n));
        Obj sizes = PARTY.objOrNull("partySize");
        double designed = sizes == null ? 1 : sizes.numOr(key, 1);
        return (1 + per * (m - 1)) / (1 + per * (designed - 1));
    }

    /** 나온 마리들의 최대 · 지금 체력을 인원에 맞춤 (한 번) */
    static void partyHp(Enc enc) {
        if (enc.partyN > 0) return;
        int n = enc.locked != null ? enc.locked.size() : BossKit.fighters(enc).size();
        enc.partyN = Math.max(1, n);
        double k = partyMult(enc.def, enc.key, enc.partyN);
        if (Math.abs(k - 1) < 1e-9) return;
        for (Unit u : enc.units) {
            if (u.boss == null) continue;
            net.minecraft.world.entity.ai.attributes.AttributeInstance a = u.boss.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
            if (a == null) continue;
            double max = Math.max(1, Math.min(RpgEntities.MAX_HEALTH_CAP, a.getBaseValue() * k));
            a.setBaseValue(max);
            u.boss.setHealth((float) max);
        }
        if (enc.partyN > 1) say(enc, "§6[보스] §f" + enc.partyN + "명이 함께 싸웁니다 §8· §7체력 ×" + Js.str(Math.round(k * 10) / 10.0));
    }

    /** 싸움 시작: 모듈 시작 · 마리들의 기억 · 제한 시간 (2026-12-23 입장 연출이 보스를 붙잡았으면 연출이 끝난 뒤 — BossIntro.finish) */
    static void startFight(Enc enc, long now) {
        enc.state = "fight";
        try {
            enc.mod.start(enc);
        } catch (RuntimeException err) {
            LOG.warn("[mmorpg] boss start", err);
        }
        try {
            BossMore.start(enc); // 2026-12-26 덧붙인 광역 기믹 · 싸움터
        } catch (RuntimeException err) {
            LOG.warn("[mmorpg] boss more start", err);
        }
        // 모듈이 싸움의 기억 (mem) 을 새로 만들면 마리들도 같은 것을 봄
        for (Unit u : enc.units) u.mem = enc.mem;
        BossClock.start(enc, now);
    }

    // ------------------------------------------------------------ 피해 (RpgBoss · RpgProp 의 hurtServer)

    private static ServerPlayer attackerOf(DamageSource src) {
        return src != null && src.getEntity() instanceof ServerPlayer sp ? sp : null;
    }

    /** 플레이어마다 무적 시간 (마리 · 소품마다 따로): 그 사이 더 센 공격은 차이만큼 (바닐라와 같은 규칙을 사람마다 따로). 막히면 0 */
    static double throughIframes(Map<String, Iframe> map, String id, double amount, long now) {
        return throughIframes(map, id, amount, now, BOSS.num("iframes"));
    }

    /** 같은 것 — 무적 시간 window 틱 (0.39.0 근접 평타는 평타 사이 Motions.serverInterval: 공격 대기 없이 매번 온전한 피해, 같은 휘두르기는 한 번) */
    static double throughIframes(Map<String, Iframe> map, String id, double amount, long now, double window) {
        Iframe last = map.get(id);
        if (last != null && now - last.tick < window) {
            if (amount <= last.amount) return 0;
            double diff = amount - last.amount;
            last.amount = amount;
            return diff;
        }
        map.put(id, new Iframe(now, amount));
        return amount;
    }

    /** 필드 밖 (울타리 너머) 에서 때린 공격인지 (패턴이 닿지 않는 곳에서 안전하게 때리지 못하게 막음, 가끔 알림) */
    static boolean hitFromOutside(Enc enc, ServerPlayer p, long now) {
        // 보스 필드: 결계가 닫힌 뒤에는 참가자만 (원 밖 곁에서 때리는 사람 막음)
        if (!BossFields.allowed(enc, p)) {
            if (now - farWarned.getOrDefault(p.getUUID(), -100L) > 40) {
                farWarned.put(p.getUUID(), now);
                BossKit.notify(p, "§c레이드 참가자만 보스에게 피해를 줄 수 있습니다", 40);
            }
            return true;
        }
        if (Arena.inArena(enc.a, NpcData.dimId(p.level()), p.position(), BOSS.num("combatMargin"))) return false;
        if (now - farWarned.getOrDefault(p.getUUID(), -100L) > 40) {
            farWarned.put(p.getUUID(), now);
            BossKit.notify(p, "§c필드 밖에서는 보스에게 피해를 줄 수 없습니다", 40);
        }
        return true;
    }

    /**
     * RpgBoss · RpgProp 의 hurtServer (애드온 absorb + processHit): 싸움의 보스 · 소품이면 피해를 가져감 (바닐라 피해 없음).
     * null = 이 엔진의 것이 아님 (바닐라 피해 그대로 — 싸움 밖 · /kill 같은 무적을 넘는 피해), true = 들어감 (스킬의 "맞힘"), false = 막힘
     */
    public static Boolean absorb(BedrockMob e, ServerLevel level, DamageSource src, float damage) {
        Enc enc = byEntity.get(e.getUUID());
        if (enc == null) return null;
        if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return null; // /kill · 세계 밖
        ServerPlayer p = attackerOf(src);
        if (p == null) return false; // 환경 · 몹 피해 없음
        if (!allowed(enc, p)) { // 2026-12-03 도전한 파티만 (사용자 "도전한 파티만")
            if (Tasks.now() - farWarned.getOrDefault(p.getUUID(), -100L) > 40) {
                farWarned.put(p.getUUID(), Tasks.now());
                BossKit.notify(p, "§c다른 파티가 도전 중인 보스입니다 §8· §7도전한 파티만 함께 싸울 수 있습니다", 50);
            }
            return false;
        }
        damage = (float) (damage * Math.max(0, RpgCombat.takenMult.applyAsDouble(e))); // 0.20.0 심연의 낙인 (낙인 찍힌 보스 · 소품은 더 아픔 — 무적 시간 비교도 이 값으로)
        damage = (float) (damage * RpgCombat.pairMultOf(p, e)); // 2026-12-10 갑옷 「토벌」 (보스 피해 — 공격자를 아는 배율)
        long now = Tasks.now();
        // 무적 시간 칸: 평타 (근접 · 활 · 완드) 와 스킬 · 룬 피해는 따로 (v2.1.0: 평타 바로 뒤에 쓴 스킬이 막히거나 줄지 않게)
        RpgCombat.Mark mark = RpgCombat.takeMark(e, p);
        boolean skill = mark != null && mark.style() != null;
        String ch = skill ? p.getUUID() + "|skill" : p.getUUID().toString();
        // 0.39.0 근접 평타 (공격 대기 없음 — 평타 사이는 서버가 serverInterval 로 막음): 무적 시간을 그만큼으로 (서버 틱이 어긋나 8 ~ 9틱 뒤에 온 평타도 온전히)
        double window = mark != null && mark.melee() && mark.style() == null ? Math.min(BOSS.num("iframes"),
                mmorpg.core.Motions.serverInterval(RpgCombat.attackSpeed.applyAsDouble(p))) : BOSS.num("iframes"); // 0.51.0 공격 속도 (2차 직업 태세)
        Unit u = unitById.get(e.getUUID());
        if (u == null) {
            // 2026-12-04 맞는 자리 소품 (요르문간드의 내려친 꼬리): 모듈이 정한 마리가 맞은 것처럼 (무적 시간 · 필드 밖 막기도 그 마리 것) × 배수,
            // 번쩍임 · 피해 숫자는 소품 자리에
            Unit fu = null;
            double fk = 1;
            try {
                fu = enc.mod.propForward(enc, e);
                if (fu != null) fk = enc.mod.propForwardMult(enc, e);
            } catch (RuntimeException ex) {
                LOG.warn("[mmorpg] boss prop forward", ex);
            }
            if (fu != null) {
                if (!"fight".equals(enc.state) || !fu.alive || BossClock.over(enc, now) || hitFromOutside(enc, p, now)) return false;
                double amount = throughIframes(fu.iframes, ch, damage, now, window);
                if (amount <= 0) return false;
                processHit(new Hit(enc, fu, e, p, amount * fk, src, false, null, false, false, skill, mark), now);
                return true;
            }
            PropInfo info = propInfo.get(e.getUUID());
            if (info != null) {
                // 맞는 소품 (촉수 등): 보스처럼 무적 시간 · 필드 밖 막기, 체력은 엔진이
                if (!"fight".equals(enc.state) || info.dead) return false;
                double amount = hitFromOutside(enc, p, now) ? 0 : throughIframes(info.iframes, ch, damage, now, window);
                if (amount <= 0) return false;
                boolean close = BOSS.obj("close").num("bonus") > 0 && isClose(e, null, p, info.textHeight > 0 ? info.textHeight : 3);
                processHit(new Hit(enc, null, e, p, amount * (close ? 1 + BOSS.obj("close").num("bonus") : 1), src, true, info, close, close, skill, mark), now);
                return true;
            }
            // 소품 (분신 등): 모듈이 처리
            processHit(new Hit(enc, null, e, p, damage, src, true, null, false, false, skill, mark), now);
            return true;
        }
        if (!"fight".equals(enc.state) || !u.alive) return false;
        if (BossClock.over(enc, now)) return false; // 2026-12-22 시간 초과 뒤에는 피해 없음
        if (hitFromOutside(enc, p, now)) return false;
        double amount = throughIframes(u.iframes, ch, damage, now, window);
        if (amount <= 0) return false; // 막힌 공격은 맞은 것으로 치지 않음 (스킬의 흡혈 등)
        // 근접 보너스 (v2.3.0): 몸 가까이에서 준 피해는 더 셈 (무적 시간은 원래 피해로 셈). near = 보너스와 상관없이 몸 가까이에서 때렸는지 (v2.5.0)
        boolean near = isClose(e, u.def, p, 3);
        double bonus = BOSS.obj("close").num("bonus");
        boolean close = bonus > 0 && near;
        processHit(new Hit(enc, u, e, p, amount * (close ? 1 + bonus : 1), src, false, null, close, near, skill, mark), now);
        return true;
    }

    /**
     * 근접 보너스를 받는 자리인지 (v2.3.0): 때린 사람이 몸 겉면 (가로: 가운데 − 반폭) 에서 BOSS.close.range 칸 안, 높이도 몸 둘레 (날고 있는 보스 밑은 아님).
     * def 가 없으면 (맞는 소품) 반폭 0.6칸 · 키 height
     */
    public static boolean isClose(Entity e, Obj def, Entity p, double height) {
        BossKit.Size size = def != null && def.listOrNull("box") != null ? bossSize(def) : new BossKit.Size(0.6, height);
        Vec3 l = e.position();
        Vec3 q = p.position();
        return Math.hypot(q.x - l.x, q.z - l.z) - size.half() <= BOSS.obj("close").num("range") && q.y > l.y - 3 && q.y < l.y + size.height() + 1;
    }

    /**
     * v2.12.0 큰 보스의 피해 숫자 자리: 몸 가운데 l 에서 때린 사람 쪽으로 몸 겉면 (반폭 + 0.6칸, 때린 사람보다 멀지 않게), 높이 = 그 사람 눈높이.
     * 때린 사람이 없거나 몸 안이면 null (보통 자리)
     */
    public static Vec3 textNearAt(Vec3 l, Obj def, Entity attacker) {
        if (attacker == null || attacker.isRemoved()) return null;
        Vec3 q = attacker.position();
        BossKit.Size size = bossSize(def);
        double dx = q.x - l.x;
        double dz = q.z - l.z;
        double L = Math.hypot(dx, dz);
        if (L < 0.5) return null;
        double r = Math.min(size.half() + 0.6, Math.max(0, L - 0.8));
        double y = Math.max(l.y + 1, Math.min(l.y + size.height() - 1, q.y + 1.5));
        return new Vec3(l.x + (dx / L) * r, y, l.z + (dz / L) * r);
    }

    /** 보스의 바닐라 근접 (엔티티가 휘두른 것) 은 막음 — 스크립트 공격 (isOwnHit) 과 쓰러지는 플레이어의 마무리만 통과 (ALLOW_DAMAGE) */
    private static boolean block(LivingEntity victim, DamageSource src) {
        Entity m = src.getEntity();
        if (m == null || !byEntity.containsKey(m.getUUID()) || !src.is(DamageTypes.MOB_ATTACK)) return false;
        if (victim instanceof ServerPlayer sp && sp.isDeadOrDying()) return false;
        return !BossKit.isOwnHit(victim, m);
    }

    /** 맞으면 붉게 번쩍임 (속성 rpg:flash, BOSS.flashTicks 틱) */
    static void flash(Entity e) {
        if (!(e instanceof BedrockMob m)) return;
        m.setProp("rpg:flash", true);
        Tasks.later((int) BOSS.num("flashTicks"), () -> {
            if (!m.isRemoved()) m.setProp("rpg:flash", false);
        });
    }

    /** 피해 숫자 · 치명타 · 참격 · 무기 맞힘 훅 (combat.js hitFeedback — mark = 숫자 앞 표시) */
    private static void feedback(LivingEntity target, ServerPlayer p, double amount, RpgCombat.Mark m, String mark) {
        feedbackAttacker = p;
        try {
            DamageNumbers.feedback(target, p, amount, m, mark);
        } catch (RuntimeException e) {
            LOG.warn("[mmorpg] boss feedback", e);
        } finally {
            feedbackAttacker = null;
        }
    }

    /** 싸움에 든 사람 (보상 · 즉사 대상): 피해가 들어간 공격만 셈. dealt = 실제로 준 피해 (v2.12.0 딜 순위 — 무적일 때 때린 것은 싸움에 든 것으로만) */
    static void noteHit(Enc enc, ServerPlayer p, double amount, long now, double dealt, boolean basic) {
        if (!(amount > 0)) return;
        Part part = enc.parts.get(p.getUUID());
        if (part == null) {
            part = new Part(p, now);
            enc.parts.put(p.getUUID(), part);
        }
        part.dmg += Math.max(0, dealt);
        part.last = now;
        part.p = p;
        part.name = p.getName().getString();
        // 2026-12-03 파티 기여도: 다른 파티원의 가하는 피해 + 버프가 늘린 몫은 그 사람의 것
        if (dealt > 0) {
            Part mine = part;
            mmorpg.fabric.party.Contrib.splitDealt(p, dealt, basic, (u, share) -> {
                if (enc.allowed != null && !enc.allowed.contains(u.giver())) return;
                Part g = partOf(enc, u.giver(), null);
                if (g == null) return;
                g.buff += share;
                mine.given += share;
            });
        }
    }

    /** 이 싸움의 사람 몫 (없으면 만듦 — 접속하지 않은 파티원은 이름만, 모르는 사람이면 null) */
    static Part partOf(Enc enc, UUID id, ServerPlayer online) {
        Part part = enc.parts.get(id);
        if (part != null) {
            if (online != null) part.p = online;
            return part;
        }
        ServerPlayer p = online != null ? online : enc.dim.getServer().getPlayerList().getPlayer(id);
        mmorpg.fabric.party.Parties.Party party = mmorpg.fabric.party.Parties.of(id);
        if (p == null && party == null) return null;
        part = new Part(p, -1000000L);
        if (p == null) part.name = party.name(id);
        enc.parts.put(id, part);
        return part;
    }

    /** 2026-12-03 도전한 파티의 사람인지 (allowed 가 없으면 누구나) */
    public static boolean allowed(Unit u, ServerPlayer p) {
        Enc enc = u == null ? null : u.enc;
        return enc == null || enc.allowed == null || p != null && enc.allowed.contains(p.getUUID());
    }

    /** 2026-12-03 이 사람이 함께 싸우는 보스 싸움 (도전한 파티 · 싸우는 중), 없으면 null */
    public static Enc fightOf(UUID id) {
        if (id == null) return null;
        for (Enc enc : encs.values()) {
            if (!"fight".equals(enc.state)) continue;
            if (enc.allowed != null ? enc.allowed.contains(id) : enc.parts.containsKey(id)) return enc;
        }
        return null;
    }

    /**
     * 2026-12-03 파티 기여도 (party.Contrib): who 가 target 에게 한 일 (회복 · 보호막 · 버프 · 탱 — 피해 같은 값) — 둘이 같은 보스 싸움에 들었을 때만.
     * amount 는 셀 때만 계산
     */
    public static void credit(UUID who, ServerPlayer online, ServerPlayer target, mmorpg.fabric.party.Contrib.Kind kind, java.util.function.DoubleSupplier amount) {
        Enc enc = fightOf(who);
        if (enc == null || target == null) return;
        if (enc.allowed != null ? !enc.allowed.contains(target.getUUID()) : fightOf(target.getUUID()) != enc) return;
        double v = amount.getAsDouble();
        if (!(v > 0) || Double.isNaN(v) || Double.isInfinite(v)) return;
        Part part = partOf(enc, who, online);
        if (part == null) return;
        part.helped = Tasks.now();
        switch (kind) {
            case HEAL -> part.heal += v;
            case SHIELD -> part.shield += v;
            case BUFF -> part.buff += v;
            case TANK -> part.tank += v;
            default -> part.dmg += v;
        }
    }

    /** 맞는 소품 (촉수 등): 체력을 줄이고 번쩍임 · 피해 숫자 → 모듈 propHit, 체력 0 이면 propDied (치우기는 모듈) */
    private static void propHurt(Hit h, long now) {
        Enc enc = h.enc;
        if (!"fight".equals(enc.state) || h.info.dead || !(h.amount > 0)) return;
        double amount = h.amount;
        noteHit(enc, h.p, amount, now, amount, !h.skill);
        double left = Math.max(0, h.target.getHealth() - amount);
        if (left > 0) h.target.setHealth((float) left);
        flash(h.target);
        feedback(h.target, h.p, amount, h.mark, h.close ? CLOSE_MARK : "");
        if (left <= 0) h.info.dead = true;
        try {
            if (!BossMore.propHit(enc, h.target, h.p, amount, left)) enc.mod.propHit(enc, h.target, h.p, amount, left);
        } catch (RuntimeException e) {
            LOG.warn("[mmorpg] boss prop", e);
        }
        if (left > 0) return;
        try {
            if (!BossMore.propDied(enc, h.target, h.p)) enc.mod.propDied(enc, h.target, h.p);
        } catch (RuntimeException e) {
            LOG.warn("[mmorpg] boss prop died", e);
        }
    }

    private static void processHit(Hit h, long now) {
        Enc enc = h.enc;
        if (encs.get(enc.a) != enc || h.target.isRemoved()) return;
        if (h.prop) {
            if (h.info != null) {
                propHurt(h, now);
                return;
            }
            try {
                if (!BossMore.propHit(enc, h.target, h.p, h.amount, Double.NaN)) enc.mod.propHit(enc, h.target, h.p, h.amount, Double.NaN);
            } catch (RuntimeException e) {
                LOG.warn("[mmorpg] boss prop", e);
            }
            return;
        }
        unitHit(h, h.unit, h.amount, h.target, now);
    }

    /** 마리가 받은 공격: 모듈 hurt → 무적 · 체력 · 번쩍임 · 피해 숫자 (shown 자리 — 보통은 그 마리) · 쓰러짐 · afterHurt */
    private static void unitHit(Hit h, Unit u, double amount0, LivingEntity shown, long now) {
        Enc enc = h.enc;
        if (!"fight".equals(enc.state) || u == null || !u.alive || u.boss == null) return;
        double amount = amount0;
        // 모듈 hurt: 받을 피해 · 피해 숫자 앞 표시 (v2.4.0 약점 …), 맞은 기록 h (h.near · h.close · h.skill)
        String mark = "";
        try {
            Hurt r = enc.mod.hurt(u, h.p, amount, h);
            if (r != null) {
                amount = r.amount();
                mark = r.mark() == null ? "" : r.mark();
            }
        } catch (RuntimeException e) {
            LOG.warn("[mmorpg] boss hurt", e);
        }
        if (!live(enc) || !u.alive) return;
        noteHit(enc, h.p, amount, now, u.immune ? 0 : amount, !h.skill);
        if (u.immune || amount <= 0) {
            showFaceText(h.p, "§7무적", Opt.of("dist", 2.4, "side", 0.5, "up", 0.1));
            return;
        }
        double left = Math.max(0, u.boss.getHealth() - amount);
        if (left > 0) u.boss.setHealth((float) left);
        flash(u.boss);
        if (shown != u.boss) flash(shown);
        // 0.34.0 피해 숫자 앞 표시 (빈틈 · 약점 · 지침 · 반격 …) 는 BOSS_HINTS.marks 일 때만 — 가까이 » 는 그대로 (사용자 "빈틈, 약점 같은 것도 빼")
        if (!mark.isEmpty() && !BossKit.hints("marks")) {
            mark = "";
            BossKit.hiddenHints++;
        }
        feedback(shown, h.p, amount, h.mark, mark + (h.close ? CLOSE_MARK : ""));
        if (left <= 0) {
            unitDied(enc, u, h.p);
            return;
        }
        try {
            enc.mod.afterHurt(u, h.p, amount, left);
        } catch (RuntimeException e) {
            LOG.warn("[mmorpg] boss after hurt", e);
        }
    }

    // ------------------------------------------------------------ 소품

    /**
     * 소품 (분신 · 폭탄): 받는 공격을 모듈이 처리하고 (propHit), 싸움이 끝나면 함께 치움.
     * hp &gt; 0 이면 맞는 소품 (v2.0.0 촉수): 엔티티 체력 (엔티티 정의의 최대 체력 = hp) 을 엔진이 줄이고 무적 시간 · 번쩍임 · 피해 숫자 (textHeight = 숫자 높이, 0 = 보통)
     */
    public static void addProp(Enc enc, Entity e, double hp, double textHeight) {
        if (e == null) return;
        enc.props.add(e);
        byEntity.put(e.getUUID(), enc);
        owned.add(e.getUUID());
        if (hp > 0) {
            propInfo.put(e.getUUID(), new PropInfo(hp, textHeight));
            // 2026-12-24 레벨 계수: 소품의 체력 = 설정 hp (core Rules 가 보스 레벨의 계수를 곱한 값 — 엔티티 정의는 예전 값)
            if (e instanceof LivingEntity le) {
                net.minecraft.world.entity.ai.attributes.AttributeInstance a = le.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                if (a != null && Math.abs(a.getBaseValue() - hp) > 0.05) {
                    a.setBaseValue(Math.max(1, Math.min(RpgEntities.MAX_HEALTH_CAP, hp)));
                    le.setHealth((float) le.getMaxHealth());
                }
            }
        }
    }

    /**
     * 2026-12-24 레벨 계수 (core LevelScale): 나온 마리의 최대 체력 = 설정 hp (마리의 hp · 없으면 싸움의 hp — core Rules 가 그 레벨의 계수를 곱한 값).
     * 설정에 없으면 엔티티 정의의 체력 × 그 레벨의 계수 (인원 몫 partyHp 는 싸움을 시작할 때 이 위에)
     */
    static void levelHp(Unit u, LivingEntity e) {
        net.minecraft.world.entity.ai.attributes.AttributeInstance a = e.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (a == null || !mmorpg.core.LevelScale.ON) return;
        double hp = u.def.numOr("hp", u.enc.def.numOr("hp", 0));
        double max = hp > 0 ? hp : a.getBaseValue() * mmorpg.core.LevelScale.of(u.def.numOr("level", 1));
        a.setBaseValue(Math.max(1, Math.min(RpgEntities.MAX_HEALTH_CAP, max)));
        e.setHealth((float) e.getMaxHealth());
    }

    public static void addProp(Enc enc, Entity e) {
        addProp(enc, e, 0, 0);
    }

    public static void dropProp(Enc enc, Entity e) {
        if (e == null) return;
        enc.props.remove(e);
        byEntity.remove(e.getUUID());
        owned.remove(e.getUUID());
        propInfo.remove(e.getUUID());
        if (!e.isRemoved()) e.discard();
    }

    /** 맞는 소품을 더는 맞지 않게 (물러나는 촉수 등): 공격은 가져가되 피해 없음 */
    public static void retireProp(Entity e) {
        PropInfo i = e == null ? null : propInfo.get(e.getUUID());
        if (i != null) i.dead = true;
    }

    /** 싸움이 가진 엔티티로 표시만 (감옥처럼 바닐라 피해를 그대로 받는 것): 남은 것 정리에서 빠짐 */
    public static void own(Entity e) {
        if (e != null) owned.add(e.getUUID());
    }

    public static void disown(Entity e) {
        if (e != null) owned.remove(e.getUUID());
    }

    /** 맞는 소품 정보 (없으면 null — 시험용) */
    public static PropInfo propInfoOf(Entity e) {
        return e == null ? null : propInfo.get(e.getUUID());
    }

    // ------------------------------------------------------------ 끝 (처치 · 초기화)

    private static void cleanup(Enc enc) {
        BossIntro.stop(enc); // 2026-12-23 입장 연출 중에 끝나면 연출도 거둠
        try {
            enc.mod.end(enc);
        } catch (RuntimeException e) {
            LOG.warn("[mmorpg] boss end", e);
        }
        try {
            BossMore.end(enc);
        } catch (RuntimeException e) {
            LOG.warn("[mmorpg] boss more end", e);
        }
        for (Entity e : new ArrayList<>(enc.props)) dropProp(enc, e);
        for (Unit u : enc.units) {
            if (u.boss == null) continue;
            byEntity.remove(u.boss.getUUID());
            unitById.remove(u.boss.getUUID());
            owned.remove(u.boss.getUUID());
        }
        Ticking.releaseArea(enc.area);
        enc.area = null;
        encs.remove(enc.a, enc);
        BossGraves.ended(enc); // 2027-01-02 쓰러져 있던 사람은 쓰러진 자리에서 일어남 (싸움터 블록이 되돌아온 뒤)
    }

    /**
     * 초기화 (보상 없음, 재사용 대기 없음): 보스는 제단으로 돌아감. why = "empty" (싸우는 사람 없음) · "manual" (/boss reset · 관리 창) · "lost" (보스가 사라짐) ·
     * "removed" (제단이 없어짐) · "error" · "wipe" (모두 쓰러짐 — BossGraves)
     */
    public static void endEncounter(Enc enc, String why) {
        if (enc == null || encs.get(enc.a) != enc) return;
        BossClock.end(enc);
        for (Unit u : enc.units) {
            BedrockMob b = u.boss;
            try {
                if (valid(b) && u.alive) {
                    Vec3 at = b.position();
                    SkillFx.fx(enc.dim, "rpg:bash_burst", new Vec3(at.x, at.y + 2, at.z), Opt.of("dir", new Vec3(0, 0, 1), "size", 3.0, "life", 0.5, "color",
                            rgb(u.def, "color"), "alpha", 0.9));
                    b.discard();
                }
            } catch (RuntimeException e) {
                // 무시
            }
        }
        if (!why.equals("error") && !why.equals("removed")) {
            say(enc, (why.equals("wipe") ? "§c[보스] §7모두 쓰러져 " : "§7[보스] ") + enc.def.str("name") + "이(가) 제단으로 돌아갔습니다 "
                    + (why.equals("empty") ? "(필드에 싸우는 사람이 없음)" : ""));
        }
        cleanup(enc);
    }

    /** [최소, 최대, 확률] → 개수 (확률이면 하나 더) */
    static int rollRange(List<Double> r) {
        return rollRange(r, 1);
    }

    /**
     * 2026-12-04 레이드 드랍 (갑옷 약탈 · 부옵션 — mult = 1 + %): 덤 +1 확률 × mult (확률이 없는 줄은 mult − 1 의 확률로 +1), 최대 아무것도 없는 줄 ([0, 0]) 은 그대로
     */
    static int rollRange(List<Double> r, double mult) {
        if (r == null || r.size() < 2) return 0;
        double lo = r.get(0);
        double hi = r.get(1);
        int n = (int) (lo + Math.floor(random() * (hi - lo + 1)));
        // 난수를 쓰는 차례는 예전과 같게 (덤 확률이 적힌 줄은 늘 한 번 · 배율이 없으면 적히지 않은 줄은 쓰지 않음 — 시험의 정한 난수)
        if (r.size() > 2) {
            if (random() < Math.min(1, r.get(2) * mult)) n += 1;
        } else if (hi > 0 && mult > 1 && random() < Math.min(1, mult - 1)) {
            n += 1;
        }
        return Math.max(0, n);
    }

    /** 2026-12-04 레이드 드랍 배율 (1 + % — 갑옷), 보상 아이템을 한 번 더 굴릴 확률 (갑옷 초월 「약탈」) */
    public static java.util.function.ToDoubleFunction<ServerPlayer> raidMult = sp -> 1;
    public static java.util.function.ToDoubleFunction<ServerPlayer> rerollChance = sp -> 0;

    /** 2026-12-23 보스 장비 큐브를 주는 쪽 (갑옷 — GearCubes.bossCubes): 사람 · 세계 · 튀어나올 자리 · 보스 레벨 · 수 → 받은 것 글자 (없으면 null) */
    public interface CubeGift {
        String give(ServerPlayer p, ServerLevel level, Vec3 from, double bossLevel, int n);
    }

    public static CubeGift cubeGift = (p, level, from, lv, n) -> null;

    /** 보상이 튀어나올 자리: 살아 있는 보스 몸 (가운데 높이 — 4칸까지) · 없으면 필드 가운데 위 */
    private static Vec3 lootFrom(Enc enc) {
        for (Unit u : enc.units) {
            if (valid(u.boss)) return u.boss.position().add(0, Math.min(4, Math.max(1, u.boss.getBbHeight() * 0.5)), 0);
        }
        return enc.center.add(0, 1.5, 0);
    }

    /** n 개를 64 씩 묶어 줌 */
    private static void giveMany(ServerPlayer p, Item item, int n) {
        if (item == null) return;
        for (int left = n; left > 0; left -= 64) Inv.give(p, new ItemStack(item, Math.min(64, left)));
    }

    /**
     * 보상 한 사람분 (아이템, 경험치) → 받은 것 글자. v2.12.0: ticketAdv = 고급 룬 뽑기권, 모듈 bonusLoot(enc) = 더 주는 것 {키: 개수} — 굴린 수에 더함
     */
    static List<String> reward(Enc enc, ServerPlayer p) {
        mmorpg.fabric.quest.Pathfinder.mark(p, "boss"); // 2026-12-27 길라잡이 「보스 쓰러뜨리기」
        Obj L = enc.def.objOrNull("loot");
        if (L == null) L = BossKit.obj();
        Map<String, Double> bonus = null;
        try {
            bonus = enc.mod.bonusLoot(enc);
        } catch (RuntimeException e) {
            LOG.warn("[mmorpg] boss bonus loot", e);
        }
        Map<String, Double> b = bonus == null ? Map.of() : bonus;
        Function<String, Integer> more = k -> (int) Math.max(0, Math.floor(b.getOrDefault(k, 0.0)));
        List<String> got = new ArrayList<>();
        // 0.21.0 화폐: 실버 (예전 에메랄드 그대로 — 지갑으로) · 골드 (ECONOMY.bossGold — 유저 장터 · 장식 화폐)
        int silver = rollRange(L.numbersOrNull("emerald")) + more.apply("emerald");
        if (silver > 0) {
            Inv.earn(p, silver);
            got.add(Inv.CURRENCY_NAME + " " + silver);
        }
        int[] gr = Economy.bossGold(enc.key);
        int gold = rollRange(List.of((double) gr[0], (double) gr[1]));
        if (gold > 0) {
            Wallet.give(p, Economy.Kind.GOLD, gold);
            got.add("§6골드 " + gold + "§r§f");
        }
        // 2026-12-04 레이드 드랍 (갑옷 약탈 · 부옵션): 아이템 줄의 덤 확률 × 배율, 초월 「약탈」 은 아이템을 한 번 더 굴림
        double raidMul = Math.max(1, raidMult.applyAsDouble(p));
        rollItems(got, p, L, more, raidMul, enc);
        double reroll = rerollChance.applyAsDouble(p);
        if (reroll > 0 && random() < reroll) {
            got.add("§5약탈! §f보상 아이템 한 번 더");
            rollItems(got, p, L, more, raidMul, enc);
        }
        got.addAll(mmorpg.fabric.relic.RelicSystem.dropForBoss(p, enc.key)); // 0.43.0 아티팩트 (RELICS.drops.bosses — 사람마다)
        double xp = L.numOr("xp", 0) * Math.max(0, mmorpg.fabric.quest.Loot.xpMult.applyAsDouble(p)); // 2026-12-04 갑옷 경험치 옵션
        // 0.24.2 최고 레벨 (60) 이면 경험치 없음 (줄도 빼고)
        if (xp > 0 && !mmorpg.core.Leveling.atMax(p.experienceLevel)) {
            int n = (int) Math.round(xp);
            p.giveExperiencePoints(n);
            got.add("경험치 " + n);
        }
        return got;
    }

    /** 보상 아이템 (룬 뽑기권 · 레이드 재료 · 보스 재료 · 2026-12-23 장비 큐브) — raidMul = 레이드 드랍 배율 */
    private static void rollItems(List<String> got, ServerPlayer p, Obj L, Function<String, Integer> more, double raidMul, Enc enc) {
        giveTickets(got, p, rollRange(L.numbersOrNull("ticket"), raidMul), false, "룬 뽑기권");
        giveTickets(got, p, rollRange(L.numbersOrNull("ticketAdv"), raidMul), true, "고급 룬 뽑기권");
        Obj raid = R.obj("RAID_MATERIALS");
        for (String k : List.of("stone", "bright", "scroll", "ore")) {
            giveLoot(got, p, GearItems.byId(raid.obj(k).str("item")), rollRange(L.numbersOrNull(k), raidMul), raid.obj(k).str("name"));
        }
        // 보스 재료 (v2.0.0): 보스 무기 제작용
        Obj mats = R.obj("BOSS_MATERIALS");
        for (String k : R.strings("BOSS_MATERIAL_ORDER")) {
            giveLoot(got, p, GearItems.byId(mats.obj(k).str("item")), rollRange(L.numbersOrNull(k), raidMul) + more.apply(k), mats.obj(k).str("name"));
        }
        // 2026-12-23 장비 큐브 (사용자 "보스는 상자를 많이 줌 %는 똑같이" — loot.cubes 개, 한 개마다 몬스터 드랍과 같은 등급 확률 · 레이드 드랍 배율도 받음).
        // 난수 차례는 예전 줄들 뒤 (예전 보상의 정한 난수 시험이 그대로)
        int cubes = rollRange(L.numbersOrNull("cubes"), raidMul);
        if (cubes > 0 && enc != null && enc.dim != null) {
            String line = cubeGift.give(p, enc.dim, lootFrom(enc), enc.def.numOr("level", 1), cubes);
            if (line != null) got.add(line);
        }
    }

    private static void giveLoot(List<String> got, ServerPlayer p, Item item, int n, String label) {
        if (n <= 0 || item == null) return;
        giveMany(p, item, n);
        got.add(label + " " + n);
    }

    private static void giveTickets(List<String> got, ServerPlayer p, int n, boolean adv, String label) {
        if (n <= 0) return;
        for (int left = n; left > 0; left -= 64) Inv.give(p, RuneItems.ticket(Math.min(64, left), adv));
        got.add(label + " " + n);
    }

    static boolean canReward(ServerPlayer p) {
        if (p == null || p.isRemoved()) return false;
        GameType gm = BossKit.modeOf(p);
        return gm != GameType.CREATIVE && gm != GameType.SPECTATOR;
    }

    /** 한 마리가 쓰러짐: 모두 쓰러졌으면 처치 (보상), 아니면 그 마리만 쓰러뜨리고 모듈에 알림 (남은 마리의 분노 등) */
    static void unitDied(Enc enc, Unit u, ServerPlayer lastHitter) {
        if (!u.alive || !"fight".equals(enc.state)) return;
        u.alive = false;
        u.cast = null;
        u.immune = false;
        boolean all = true;
        for (Unit x : enc.units) if (x.alive) all = false;
        if (all) {
            bossDied(enc, lastHitter, u);
            return;
        }
        BedrockMob b = u.boss;
        Vec3 at = valid(b) ? b.position() : u.home;
        if (b != null) {
            byEntity.remove(b.getUUID());
            unitById.remove(b.getUUID());
            owned.remove(b.getUUID());
        }
        double[] col = rgb(u.def, "color");
        SkillFx.fx(enc.dim, "rpg:bash_burst", new Vec3(at.x, at.y + 1.5, at.z), Opt.of("dir", new Vec3(0, 0, 1), "size", 3.5, "life", 0.6, "color", col, "alpha", 0.95));
        SkillFx.fx(enc.dim, "rpg:shock_ring", new Vec3(at.x, at.y + 0.1, at.z), Opt.of("dir", Vec3.ZERO, "size", 4.0, "life", 0.8, "color", col, "alpha", 0.9));
        play(enc.dim, snd(u, "death"), at, 0.7, 1);
        say(enc, "§6[보스] §e" + (lastHitter != null ? lastHitter.getName().getString() : "누군가") + "§f님이 §6" + u.def.str("name") + "§f을(를) 쓰러뜨렸습니다!");
        try {
            enc.mod.unitDied(enc, u);
        } catch (RuntimeException e) {
            LOG.warn("[mmorpg] boss unit died", e);
        }
        killEntity(b);
    }

    /** 바닐라 죽음 (쓰러지는 모습) — 안 되면 치움 */
    private static void killEntity(BedrockMob b) {
        if (!valid(b)) return;
        try {
            b.kill(b.level() instanceof ServerLevel sl ? sl : null);
        } catch (RuntimeException e) {
            if (!b.isRemoved()) b.discard();
        }
    }

    private static void bossDied(Enc enc, ServerPlayer lastHitter, Unit lastUnit) {
        if ("dead".equals(enc.state)) return;
        enc.state = "dead";
        BossGraves.won(enc); // 2027-01-02 쓰러져 있던 사람도 일어나 마지막 연출 · 보상을 함께
        BedrockMob b = (lastUnit != null ? lastUnit : enc.units.get(0)).boss;
        // 모듈이 쓰러지는 자리를 정리 (v2.3.0 니드호그: 날다가 쓰러지면 땅에 내려놓음)
        try {
            enc.mod.dying(enc);
        } catch (RuntimeException e) {
            LOG.warn("[mmorpg] boss dying", e);
        }
        try {
            BossMore.end(enc); // 2026-12-26 덧붙인 기믹 · 싸움터를 바로 거둠 (쓰러진 뒤 표식이 터지지 않게)
        } catch (RuntimeException e) {
            LOG.warn("[mmorpg] boss more end", e);
        }
        try {
            celebrate(enc, lastHitter, valid(b) ? b.position() : enc.center);
        } catch (RuntimeException e) {
            LOG.warn("[mmorpg] boss reward", e);
        } finally {
            // 보상 중에 오류가 나도 싸움은 반드시 정리 (보스가 무적으로 남지 않게)
            cleanup(enc);
            // 2026-12-19 신의 시험: 죽는 모습 · 죽음 연기 없이 맞는 칸만 치움 (몸 = 뼈 몸 배우는 모듈이 인사하고 거둠)
            // 2026-12-20 이야기 끝 (7장 헬) 도 — 모듈이 같은 자리 같은 자세의 배우로 바꿔 연출을 이음
            if (isTrial(enc.def) || isStoryEnd(enc.def)) {
                if (valid(b)) b.discard();
            } else killEntity(b);
        }
    }

    /** 2026-12-19 신의 시험인지 (BOSSES.<키>.trial — 쓰러뜨림 대신 "인정" 글 · 조용한 끝) */
    public static boolean isTrial(Obj def) {
        return def != null && def.truthy("trial");
    }

    /** 보스 처치 훅 (v2.6.0 메인 퀘스트의 보스 처치): fn(보스 키, 보상을 받은 플레이어들) */
    private static final List<BiConsumer<String, List<ServerPlayer>>> killHooks = new ArrayList<>();

    public static void addBossKillHook(BiConsumer<String, List<ServerPlayer>> fn) {
        if (fn != null) killHooks.add(fn);
    }

    /** 시험용: 훅 빼기 */
    public static void removeBossKillHook(BiConsumer<String, List<ServerPlayer>> fn) {
        killHooks.remove(fn);
    }

    /** 처치 훅을 부름 (celebrate, 시험) */
    public static void notifyBossKilled(String key, List<ServerPlayer> players) {
        for (BiConsumer<String, List<ServerPlayer>> h : List.copyOf(killHooks)) {
            try {
                h.accept(key, players);
            } catch (RuntimeException e) {
                LOG.warn("[mmorpg] boss kill hook", e);
            }
        }
    }

    /** 세 자리마다 쉼표 (12,345) */
    public static String commas(double n) {
        String s = Js.str(Math.max(0, Js.round(n)));
        return s.replaceAll("\\B(?=(\\d{3})+(?!\\d))", ",");
    }

    /** v2.12.0 초월 보스: 준 피해 순위 줄 (보스와 맞는 소품에 들어간 피해의 합, 많은 순서로 8명까지) */
    public static List<String> damageBoard(Enc enc) {
        List<Part> list = new ArrayList<>();
        for (Part x : enc.parts.values()) if (x.dmg > 0) list.add(x);
        list.sort(Comparator.comparingDouble((Part x) -> x.dmg).reversed());
        double total = 0;
        for (Part x : list) total += x.dmg;
        if (!(total > 0)) return List.of();
        List<String> lines = new ArrayList<>();
        lines.add("§6[딜 순위] §f" + enc.def.str("name") + " §7— 모두 §f" + commas(total));
        for (int i = 0; i < Math.min(8, list.size()); i++) {
            Part x = list.get(i);
            String name = x.p != null ? x.p.getName().getString() : "?";
            lines.add("§e" + (i + 1) + ". §f" + name + " §6" + commas(x.dmg) + " §7(" + Js.str(Js.round((x.dmg / total) * 100)) + "%)");
        }
        return lines;
    }

    /**
     * 2026-12-03 기여도 순위 (사용자 "순위 표시"): 기여도 (Part.total — 피해 같은 값) 많은 순서로 8명까지, 줄마다 몫 (피해 · 회복 · 보호 · 버프 · 탱).
     * 1등은 ♛ (MVP — 1등 덤 보상)
     */
    public static List<String> contribBoard(Enc enc) {
        List<Part> list = new ArrayList<>();
        for (Part x : enc.parts.values()) if (x.total() > 0) list.add(x);
        list.sort(Comparator.comparingDouble(Part::total).reversed());
        double total = 0;
        for (Part x : list) total += x.total();
        if (!(total > 0)) return List.of();
        List<String> lines = new ArrayList<>();
        lines.add("§6[기여도 순위] §f" + enc.def.str("name") + " §7— 모두 §f" + commas(total));
        for (int i = 0; i < Math.min(8, list.size()); i++) {
            Part x = list.get(i);
            List<String> kinds = new ArrayList<>();
            double dealt = Math.max(0, x.dmg - x.given);
            if (dealt >= 0.5) kinds.add("§c피해 " + commas(dealt));
            if (x.heal >= 0.5) kinds.add("§a회복 " + commas(x.heal));
            if (x.shield >= 0.5) kinds.add("§e보호 " + commas(x.shield));
            if (x.buff >= 0.5) kinds.add("§d버프 " + commas(x.buff));
            if (x.tank >= 0.5) kinds.add("§9탱 " + commas(x.tank));
            lines.add((i == 0 && list.size() > 1 ? "§6♛ " : "§e" + (i + 1) + ". ") + "§f" + x.name + " §6" + commas(x.total()) + " §7("
                    + Js.str(Js.round((x.total() / total) * 100)) + "%)" + (kinds.isEmpty() ? "" : " §8· " + String.join(" §8· ", kinds)));
        }
        return lines;
    }

    /** 덤을 나눌 사람: 보상을 받는 사람 중 기여도가 있는 사람 (많은 순서) */
    static List<Part> contributors(Enc enc, Map<UUID, ServerPlayer> who) {
        List<Part> out = new ArrayList<>();
        for (Map.Entry<UUID, ServerPlayer> e : who.entrySet()) {
            Part x = enc.parts.get(e.getKey());
            if (x != null && x.total() > 0) out.add(x);
        }
        out.sort(Comparator.comparingDouble(Part::total).reversed());
        return out;
    }

    /**
     * 2026-12-03 파티 덤 (사용자 "1등 추가 보상" · "기여도에 따라 보상 추가 지급" — 기본 보상은 모두 그대로): 기여한 사람이 PARTY.contrib.minPlayers (2) 명
     * 이상이면 — 덤 = 실버 · 골드 평균 × PARTY.reward.pool × 기여한 사람 수 를 기여도 몫대로, 1등 = 실버 · 골드 평균 × mvpSilver · mvpGold.
     * 룬 뽑기권은 넣지 않음 (사용자 "뽑기권은 이제 길드코인이나 골드, 이런걸로 뺄거라서"). 사람 → 받은 덤 글자
     */
    static Map<UUID, List<String>> partyBonus(Enc enc, Map<UUID, ServerPlayer> who) {
        Map<UUID, List<String>> out = new HashMap<>();
        Obj P = mmorpg.fabric.party.Parties.PARTY;
        Obj rw = P.objOrNull("reward");
        Obj cb = P.objOrNull("contrib");
        List<Part> list = contributors(enc, who);
        int min = (int) (cb == null ? 2 : cb.numOr("minPlayers", 2));
        if (rw == null || list.size() < Math.max(2, min)) return out;
        double total = 0;
        for (Part x : list) total += x.total();
        if (!(total > 0)) return out;
        Obj L = enc.def.objOrNull("loot");
        List<Double> em = L == null ? null : L.numbersOrNull("emerald");
        double silverAvg = em == null || em.isEmpty() ? 0 : (em.get(0) + em.get(Math.min(1, em.size() - 1))) / 2;
        int[] gr = Economy.bossGold(enc.key);
        double goldAvg = (gr[0] + gr[1]) / 2.0;
        int n = list.size();
        for (int i = 0; i < n; i++) {
            Part x = list.get(i);
            ServerPlayer p = who.get(uuidOf(enc, x));
            if (p == null) continue;
            double share = x.total() / total;
            double silver = silverAvg * rw.numOr("pool", 0.3) * n * share;
            double gold = goldAvg * rw.numOr("pool", 0.3) * n * share;
            boolean mvp = i == 0;
            if (mvp) {
                silver += silverAvg * rw.numOr("mvpSilver", 0.5);
                gold += goldAvg * rw.numOr("mvpGold", 0.5);
            }
            List<String> got = new ArrayList<>();
            int sv = (int) Math.round(silver);
            int gd = (int) Math.round(gold);
            if (sv > 0) {
                Inv.earn(p, sv);
                got.add(Inv.CURRENCY_NAME + " +" + sv);
            }
            if (gd > 0) {
                Wallet.give(p, Economy.Kind.GOLD, gd);
                got.add("§6골드 +" + gd + "§r§f");
            }
            x.bonusSilver = sv;
            x.bonusGold = gd;
            x.mvp = mvp;
            if (mvp) got.add(0, "§6♛ 1등§r§f");
            got.add("§7(기여도 " + Js.str(Js.round(share * 100)) + "%)");
            out.put(p.getUUID(), got);
        }
        return out;
    }

    private static UUID uuidOf(Enc enc, Part x) {
        for (Map.Entry<UUID, Part> e : enc.parts.entrySet()) if (e.getValue() == x) return e.getKey();
        return null;
    }

    /** 처치: 보상 · 재사용 대기 · 알림 · 연출 (at = 마지막으로 쓰러진 자리) */
    private static void celebrate(Enc enc, ServerPlayer lastHitter, Vec3 at) {
        long now = Tasks.now();
        String name = enc.def.str("name");
        // 2026-12-19 신의 시험 (BOSSES.<키>.trial — 원소신이 힘의 일부로 겨루는 스토리 보스): 쓰러뜨린 것이 아니라 인정받은 것 — 글만 다르고 보상 · 퀘스트 셈은 같음,
        // 터지는 연출 없음 (모듈이 dying 에서 제 끝 인사를 함)
        boolean trial = isTrial(enc.def);
        // 2026-12-20 이야기 끝 (7장 헬 — 「두 헬」 연출로 넘어감): 글 · 큰 글자 · 터지는 연출 없이 보상 · 퀘스트 셈만
        boolean story = isStoryEnd(enc.def);
        // 보상 받을 사람: 지금 필드 안이거나 participantGrace 안에 때린 사람 (크리에이티브 · 관전은 빼고, 방금 쓰러진 사람은 받음)
        // 2026-12-03 도전한 파티만 (allowed) · 필드 밖에서 도운 파티원 (회복 · 보호막 · 버프 — participantGrace 안) 도
        Map<UUID, ServerPlayer> who = new LinkedHashMap<>();
        for (ServerPlayer p : Arena.playersIn(enc.a, 2)) if (canReward(p) && allowed(enc, p) && BossFields.allowed(enc, p)) who.put(p.getUUID(), p);
        for (Map.Entry<UUID, Part> e : enc.parts.entrySet()) {
            Part pt = e.getValue();
            if (now - Math.max(pt.last, pt.helped) <= BOSS.num("participantGrace") && canReward(pt.p) && allowed(enc, pt.p)) who.put(e.getKey(), pt.p);
        }
        // 2026-12-24 재사용 대기는 사람마다 (BossCooldowns): 아직 기다리는 사람은 이 싸움의 보상 · 처치 셈 없음 (도운 것만)
        String cdKey = cdKeyOf(enc);
        for (java.util.Iterator<ServerPlayer> it = who.values().iterator(); it.hasNext();) {
            ServerPlayer p = it.next();
            double wait = BossCooldowns.leftSec(p, cdKey);
            if (wait > 0) {
                it.remove();
                p.sendSystemMessage(Component.literal(BedrockText.toJava("§6[보스] §7재사용 대기 중이라 이번 보상은 없습니다 §8(" + fmtTime(wait) + " 남음)")));
            }
        }
        List<String> names = new ArrayList<>();
        for (ServerPlayer p : who.values()) names.add(p.getName().getString());
        Map<UUID, List<String>> bonus = partyBonus(enc, who);
        for (ServerPlayer p : who.values()) {
            List<String> got = reward(enc, p);
            List<String> more = bonus.getOrDefault(p.getUUID(), List.of());
            p.sendSystemMessage(Component.literal(BedrockText.toJava((story ? "§6[이야기] §f" + name + "와의 싸움이 멈췄다" : trial ? "§6[시험] §f" + name + "의 시험 통과!"
                    : "§6[보스] §f" + name + " 처치!") + " §7보상: §f"
                    + (got.isEmpty() ? "없음" : String.join("§7, §f", got))
                    + (more.isEmpty() ? "" : "\n§a[파티] §7기여도 덤: §f" + String.join("§7, §f", more)))));
        }
        // v2.12.0 초월 보스 (0.33.0: 설정 board 인 보스도 — 공허 기사): 순위 + 모듈이 남기는 줄 — 보상을 받은 사람과 필드 둘레의 사람에게
        // 2026-12-03 순위는 기여도 (피해 · 회복 · 보호막 · 버프 · 탱 — 사용자 "순위 표시"), 둘 이상이 함께 잡으면 어느 보스든
        if ("transcend".equals(enc.def.strOrNull("tier")) || enc.def.truthy("board") || contributors(enc, who).size() >= 2) {
            List<String> notes = null;
            try {
                notes = enc.mod.killNote(enc);
            } catch (RuntimeException e) {
                LOG.warn("[mmorpg] boss kill note", e);
            }
            List<String> lines = new ArrayList<>(contribBoard(enc));
            if (notes != null) lines.addAll(notes);
            Map<UUID, ServerPlayer> to = new LinkedHashMap<>();
            for (ServerPlayer p : audience(enc)) to.put(p.getUUID(), p);
            to.putAll(who);
            for (String line : lines) say(enc, line, new ArrayList<>(to.values()));
        }
        // 퀘스트 (v2.6.0): 보상을 받은 사람 모두 처치로 셈
        notifyBossKilled(enc.key, new ArrayList<>(who.values()));
        MinecraftServer server = enc.dim.getServer();
        String by = !names.isEmpty() ? String.join(", ", names) : lastHitter != null ? lastHitter.getName().getString() : "누군가";
        if (!story) server.getPlayerList().broadcastSystemMessage(Component.literal(BedrockText.toJava(trial ? "§6[시험] §e" + by + "§f님이 §6" + name + "§f에게 인정받았습니다!"
                : "§6[보스] §e" + by + "§f님이 §6" + name + "§f을(를) 쓰러뜨렸습니다!")), false);
        // 2026-12-24 재사용 대기는 보상을 받은 사람마다 (예전 제단 하나에 하나 — 한 사람이 잡으면 모두 기다렸음)
        // 2026-12-27 주간 레이드 (RaidWeekly): 다음 초기화까지
        double cdSec = RaidWeekly.isRaid(enc.def) ? RaidWeekly.lockSeconds() : enc.def.numOr("cooldown", 600);
        for (ServerPlayer p : who.values()) BossCooldowns.start(p, cdKey, cdSec);
        enc.a.cooldownUntil = 0;
        Arena.saveAltars();
        // 연출: 큰 폭발 + 소리, 보스는 바닐라 죽음
        double[] col = rgb(enc.def, "color");
        if (!trial && !story) {
            for (int i = 0; i < 3; i++) {
                SkillFx.fx(enc.dim, "rpg:bash_burst", new Vec3(at.x, at.y + 1 + i * 1.5, at.z), Opt.of("dir", new Vec3(0, 0, 1), "size", 3.0 + i, "life", 0.6, "color", col,
                        "alpha", 0.95));
            }
            SkillFx.fx(enc.dim, "rpg:shock_ring", new Vec3(at.x, at.y + 0.1, at.z), Opt.of("dir", Vec3.ZERO, "size", 5.0, "life", 0.9, "color", col, "alpha", 0.9));
        }
        if (story) return;
        play(enc.dim, snd(enc, "death"), at, 0.9, 1);
        play(enc.dim, "random.totem", at, 1, 0.8);
        if (trial) title(enc, "§6§l시험 통과!", "§7" + name + "에게 인정받았습니다");
        else title(enc, "§6§l" + name + " 처치!", "§7보상을 받았습니다");
    }

    // ------------------------------------------------------------ 싸움 (매 틱)

    /** 패턴 틀 시작 (마리마다): steps = step(시작 뒤 틱, fn(u, now)) …, length = 끝나는 틱 (그동안 그 마리의 다른 패턴 · 평타 없음) */
    public static void cast(Unit u, String id, int length, List<Step> steps) {
        long now = Tasks.now();
        List<Step> abs = new ArrayList<>(steps.size());
        for (Step s : steps) abs.add(new Step(now + s.at(), s.fn()));
        abs.sort(Comparator.comparingLong(Step::at));
        u.cast = new Cast(id, now + length, abs);
    }

    public static void cast(Unit u, String id, int length, Step... steps) {
        cast(u, id, length, List.of(steps));
    }

    /** 보스를 제자리에 (이동 막기) / 풀기: 엔티티 사건으로 이동 빠르기를 바꿈. 분노 (fast) 면 빠른 걸음으로 풂 */
    public static void hold(Unit u, boolean on) {
        if (!valid(u.boss) || u.held == on) return;
        u.held = on;
        u.boss.triggerEvent(on ? "rpg:hold" : u.fast ? "rpg:release_fast" : "rpg:release");
    }

    private static final double TAU = Math.PI * 2;

    /** 각도 차이 a - b (-π ~ π) */
    static double angDiff(double a, double b) {
        double d = (a - b) % TAU;
        if (d > Math.PI) d -= TAU;
        if (d < -Math.PI) d += TAU;
        return d;
    }

    /**
     * 몸 방향을 바로 정함 (움직이지 않는 보스): ang = 가로 각도 (라디안, +x 에서 +z 쪽으로). 제 자리 (home + 높이) 에서 그쪽을 봄 (고개를 숙이지 않게).
     * 늘 제 자리로 옮기므로 스킬 넉백 등으로 조금 밀려도 돌아옴
     */
    static void setFacing(Unit u, double ang) {
        u.faceNow = ang;
        BedrockMob b = u.boss;
        if (!valid(b)) return;
        BossKit.place(b, u.dim, new Vec3(u.home.x, u.home.y + liftOf(u), u.home.z), BossKit.yawOfAng(ang));
    }

    /** 몸 돌리기 (움직이지 않는 보스): dir = 가로 방향 (길이 상관없음). 매 틱 stationary.turn 도씩 그쪽으로 */
    public static void face(Unit u, Vec3 dir) {
        if (!stationary(u) || Math.hypot(dir.x, dir.z) < 1e-6) return;
        u.faceTo = Math.atan2(dir.z, dir.x);
    }

    /** 제 자리 옮기기 (v2.1.0 거대 웜의 굴 이동): home 을 at (바닥 높이) 으로 바꾸고 바로 그 자리로 (ang = 바라볼 각도, null 이면 지금 방향) */
    public static void seat(Unit u, Vec3 at, Double ang) {
        u.home = at;
        double a = ang != null ? ang : u.faceNow != null ? u.faceNow : 0;
        setFacing(u, a);
        u.faceTo = a;
    }

    /** 자리와 방향을 바로 정함 (v2.2.0 헤엄치는 보스: 모듈이 매 틱 옮김). seat 과 달리 바라보려는 쪽 (faceTo) 은 그대로 */
    public static void pose(Unit u, Vec3 at, double ang) {
        u.home = at;
        setFacing(u, ang);
    }

    /** 아직 더 돌아야 하는 각도 (라디안, 0 = 다 돌았음) */
    public static double turnLeft(Unit u) {
        if (u.faceTo == null || u.faceNow == null) return 0;
        return Math.abs(angDiff(u.faceTo, u.faceNow));
    }

    /** 매 틱: 원하는 방향 쪽으로 stationary.turn 도까지 */
    private static void turnTick(Unit u) {
        if (u.faceTo == null || u.faceNow == null) return;
        double d = angDiff(u.faceTo, u.faceNow);
        if (Math.abs(d) < 1e-4) return;
        double step = (u.def.obj("stationary").numOr("turn", 16) * Math.PI) / 180;
        setFacing(u, Math.abs(d) <= step ? u.faceTo : u.faceNow + Math.signum(d) * step);
    }

    /** 빠른 걸음으로 (짝 잃은 분노): 멈춰 있지 않으면 바로 바꿈 */
    public static void setFast(Unit u) {
        u.fast = true;
        if (u.held || !valid(u.boss)) return;
        u.boss.triggerEvent("rpg:release_fast");
    }

    /**
     * 동작 틀기 (animation.rpg.boss.&lt;마리 키&gt;.&lt;name&gt;): target = 틀 엔티티 (null = 그 마리), controller · stop = playAnimation 선택
     * (땅속처럼 다음 동작까지 유지할 때 stop "0")
     */
    public static void anim(Unit u, String name, Entity target, String controller, String stop) {
        Entity t = target != null ? target : u.boss;
        // 2026-12-19 갈래 보스 (성벽 위의 수르트 — 바탕 엔티티 rpg:boss_surtr): 동작 이름도 바탕 키
        if (t instanceof BedrockMob m && !m.isRemoved()) m.playAnimation("animation.rpg.boss." + Mobs.baseKey(u.key) + "." + name, controller, stop);
    }

    public static void anim(Unit u, String name, Entity target) {
        anim(u, name, target, null, null);
    }

    public static void anim(Unit u, String name) {
        anim(u, name, null, null, null);
    }

    /** 모듈이 대상에서 뺀 사람 (삼켜진 사람 등, 모듈 targetable) 을 뺌 */
    static List<ServerPlayer> targetable(Enc enc, List<ServerPlayer> list) {
        try {
            List<ServerPlayer> out = new ArrayList<>();
            // 2026-12-24 (3) 장면 (입장 연출 · 튜토리얼 연출) 을 보는 사람은 걷지도 막지도 못함 → 패턴 · 평타가 노리지 않음 (제 등장이 있는 보스 — 이미르 · 수르트 — 는
            // 입장 연출 동안 싸움이 이미 시작)
            for (ServerPlayer p : list) if (!mmorpg.fabric.vanilla.Cutscene.watching(p) && enc.mod.targetable(enc, p)) out.add(p);
            return out;
        } catch (RuntimeException e) {
            LOG.warn("[mmorpg] boss targets", e);
            return list;
        }
    }

    /** 평타: 앞 부채꼴 (그 마리에게 가장 가까운 플레이어가 닿으면). 시작했으면 true (시험 · 사진첩이 바로 부를 수 있음) */
    public static boolean melee(Unit u, long now, List<ServerPlayer> list) {
        Obj m = u.def.objOrNull("melee");
        if (m == null || now < u.meleeAt || !valid(u.boss)) return false;
        BedrockMob b = u.boss;
        double half = bossSize(u.def).half();
        double reach = m.num("reach");
        // 닿는 사람 가운데 가장 가까운 사람 — v2.20.0 도발 (아이기스의 방패) 한 사람이 닿으면 그 사람
        List<ServerPlayer> pool = new ArrayList<>();
        for (ServerPlayer p : list) if (hdist(p.position(), b.position()) - half - 0.3 <= reach) pool.add(p);
        ServerPlayer tgt = meleeTarget(u, pool, b.position());
        if (tgt == null) return false;
        double dx = tgt.getX() - b.getX();
        double dz = tgt.getZ() - b.getZ();
        double L = Math.hypot(dx, dz);
        if (L == 0) L = 1;
        Vec3 dir = new Vec3(dx / L, 0, dz / L);
        Vec3 apex = b.position();
        double radius = half + reach;
        int windup = (int) m.num("windup");
        double cone = m.num("cone");
        fanMarks(u.dim, apex, dir, Js.round(radius), cone, windup, new double[] {1.0, 0.25, 0.15});
        face(u, dir); // 움직이지 않는 보스: 대상 쪽으로 몸을 돌림 (걷는 보스는 스스로 봄)
        anim(u, m.strOr("anim", "slash"));
        sound(u, snd(u, "swing"), b.position(), 0.8, 1);
        u.meleeAt = now + (long) Js.round(m.num("every") * u.cdMult);
        hold(u, true);
        double damage = m.num("damage");
        cast(u, "melee", windup + 6, step(windup, (e, t) -> {
            for (ServerPlayer p : targetable(e.enc, fighters(e))) {
                if (!inFan(p.position(), apex, dir, radius, cone, 0.5)) continue;
                bossHit(e, p, damage, Opt.of("knock", knock(dir.x * 1.2, dir.z * 1.2, 0.35), "directional", true));
            }
            sound(e, snd(e, "hit"), apex, 0.9, 1);
            // 2026-12-26 평타 이펙트를 부채꼴 크기에 맞게 (사용자 "보스들 평타를 보스 크기에 맞게" — 카드: 판정 범위 + 이펙트): 큰 참격 (반지름 × 0.95 — 예전 × 0.6) +
            // 겹친 둘째 참격 · 부채꼴 끝 땅에 충격 고리와 금 (반지름에 맞춤) · 먼지
            double[] col = rgb(e.def, "color");
            SkillFx.fx(e.dim, "rpg:slash_heavy_r_glow", new Vec3(apex.x + dir.x * radius * 0.5, apex.y + 1.2, apex.z + dir.z * radius * 0.5),
                    Opt.of("dir", dir, "speed", 0.0, "spin", 0.0, "size", radius * 0.95, "life", 0.3, "color", col, "alpha", 0.95));
            SkillFx.fx(e.dim, "rpg:slash_heavy_r_glow", new Vec3(apex.x + dir.x * radius * 0.42, apex.y + 0.8, apex.z + dir.z * radius * 0.42),
                    Opt.of("dir", dir, "speed", 0.0, "spin", 180.0, "size", radius * 0.7, "life", 0.22, "color", col, "alpha", 0.7));
            Vec3 tip = new Vec3(apex.x + dir.x * radius * 0.72, apex.y + 0.06, apex.z + dir.z * radius * 0.72);
            SkillFx.fx(e.dim, "rpg:shock_ring", new Vec3(tip.x, tip.y + 0.06, tip.z), Opt.of("dir", Vec3.ZERO, "size", Math.max(1.6, radius * 0.38), "life", 0.45, "color", col,
                    "alpha", 0.9));
            SkillFx.fx(e.dim, "rpg:ground_crack", tip, Opt.of("dir", Vec3.ZERO, "spin", Math.toDegrees(Math.atan2(dir.z, dir.x)), "size", Math.max(2.0, radius * 0.6), "life",
                    1.0, "color", col, "alpha", 0.85));
            e.dim.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, tip.x, tip.y + 0.3, tip.z, (int) Math.min(30, 6 + radius * 2), radius * 0.2, 0.15, radius * 0.2, 0.03);
        }), step(windup + 5, (e, t) -> hold(e, false)));
        return true;
    }

    /** 제 자리 (home) 에서 너무 멀어졌으면 (밀려남 · 끼임) 제 자리로. 움직이지 않는 보스는 조금만 밀려도 조용히 제 자리로 (방향은 그대로) */
    private static void leash(Unit u) {
        BedrockMob b = u.boss;
        Vec3 h = u.home;
        if (stationary(u)) {
            Vec3 l = b.position();
            if (Math.hypot(l.x - h.x, l.z - h.z) > 0.25 || Math.abs(l.y - (h.y + liftOf(u))) > 0.25) setFacing(u, u.faceNow != null ? u.faceNow : 0);
            return;
        }
        if (hdist(b.position(), h) <= u.leash && Math.abs(b.getY() - h.y) < 6) return;
        BossKit.teleport(b, new Vec3(h.x, h.y + liftOf(u), h.z));
        SkillFx.fx(u.dim, "rpg:bash_burst", new Vec3(h.x, h.y + 2, h.z), Opt.of("dir", new Vec3(0, 0, 1), "size", 2.5, "life", 0.4, "color", rgb(u.def, "color"),
                "alpha", 0.8));
    }

    private static void fightTick(Enc enc, long now) {
        for (Unit u : enc.units) {
            if (u.alive && !valid(u.boss)) {
                endEncounter(enc, "lost");
                return;
            }
        }
        List<ServerPlayer> list = fighters(enc);
        if (list.isEmpty()) {
            if (enc.emptySince == null) enc.emptySince = now;
            if (now - enc.emptySince > BOSS.num("resetAfter")) {
                endEncounter(enc, "empty");
                return;
            }
        } else enc.emptySince = null;
        if (now % 10 == 0) for (Unit u : enc.units) if (u.alive) leash(u);
        // 헤엄치는 보스 (swim) · 걷고 나는 보스 (drive) 는 모듈이 몸을 돌림
        for (Unit u : enc.units) if (u.alive && stationary(u) && !u.def.truthy("swim") && !u.def.truthy("drive")) turnTick(u);
        try {
            enc.mod.tick(enc, now, list);
        } catch (RuntimeException e) {
            LOG.warn("[mmorpg] boss tick", e);
        }
        try {
            BossMore.tick(enc, now, list);
        } catch (RuntimeException e) {
            LOG.warn("[mmorpg] boss more tick", e);
        }
        if (!live(enc)) return;
        // 2026-12-22 제한 시간 (일반 5분 · 월드 보스 10분 — 넘기면 필드 안 모두 즉사)
        try {
            BossClock.tick(enc, now, list);
        } catch (RuntimeException e) {
            LOG.warn("[mmorpg] boss clock", e);
        }
        // 평타 · 패턴 고르기의 대상 (삼켜진 사람 등은 모듈이 뺌)
        List<ServerPlayer> targets = targetable(enc, list);
        // 원거리 견제 (v2.3.0): 멀리 떨어진 사람에게 던짐 (틀 없이), 날아가는 것이 떨어짐
        try {
            farTrack(enc, now, targets);
        } catch (RuntimeException e) {
            LOG.warn("[mmorpg] boss far track", e);
        }
        for (Unit u : enc.units) {
            if (!u.alive || u.def.objOrNull("far") == null) continue;
            try {
                farTick(enc, u, now, targets);
            } catch (RuntimeException e) {
                LOG.warn("[mmorpg] boss far", e);
            }
        }
        try {
            farShotTick(enc, now);
        } catch (RuntimeException e) {
            LOG.warn("[mmorpg] boss far shot", e);
        }
        if (!live(enc)) return;
        for (Unit u : enc.units) {
            if (!u.alive) continue;
            unitTick(enc, u, now, targets);
            if (!live(enc)) return;
        }
    }

    // ------------------------------------------------------------ 원거리 견제 (v2.3.0)

    /** 원거리 견제 모양: 날아가는 파티클 · 색 · 크기 · 발밑 원 색 · 떨어질 때 (splash · dust · fire · spike · ice, 색 mark) · 던질 때 · 떨어질 때 소리 */
    public record Look(String shot, double[] color, double size, double[] disc, String hit, double[] mark, String sound, String land) {}

    public static final Map<String, Look> FAR_LOOKS = Map.of(
            "fire", new Look("rpg:glob", new double[] {1.0, 0.55, 0.15}, 1.0, new double[] {1.0, 0.5, 0.14}, "fire", new double[] {1.0, 0.5, 0.14}, "mob.blaze.shoot",
                    "random.explode"),
            "rock", new Look("rpg:boulder", new double[] {1, 1, 1}, 0.9, new double[] {0.66, 0.52, 0.38}, "dust", new double[] {0.56, 0.48, 0.4}, "mob.irongolem.throw",
                    "dig.stone"),
            "ink", new Look("rpg:glob", new double[] {0.14, 0.1, 0.22}, 1.1, new double[] {0.62, 0.3, 0.96}, "splash", new double[] {0.2, 0.12, 0.3}, "mob.squid.ambient",
                    "random.splash"),
            "venom", new Look("rpg:glob", new double[] {0.55, 0.95, 0.25}, 1.0, new double[] {0.55, 0.95, 0.25}, "splash", new double[] {0.55, 0.95, 0.25},
                    "mob.llama.spit", "random.fizz"),
            "spike", new Look("rpg:glob", new double[] {0.74, 0.3, 0.96}, 0.8, new double[] {0.74, 0.3, 0.96}, "spike", new double[] {0.74, 0.3, 0.96},
                    "mob.enderdragon.flap", "random.fizz"),
            // v2.4.0 스콜과 하티의 밤: 달 서리 (눈밭에서도 보이게 원은 짙은 파랑)
            "frost", new Look("rpg:glob", new double[] {0.78, 0.93, 1.0}, 1.0, new double[] {0.3, 0.55, 1.0}, "splash", new double[] {0.75, 0.92, 1.0},
                    "mob.snowgolem.shoot", "random.glass"),
            // v2.5.0 이미르: 얼음 창 (날아가는 쪽으로 길쭉한 창, 떨어진 자리에 얼음 가시가 솟음)
            "ice", new Look("rpg:ice_lance", new double[] {0.72, 0.93, 1.0}, 1.6, new double[] {0.2, 0.5, 1.0}, "ice", new double[] {0.75, 0.93, 1.0},
                    "mob.irongolem.throw", "random.glass"),
            // 0.35.0 헬: 망자의 창 (영혼 빛 창, 떨어진 자리에 뼈 가시가 솟음 — 어두운 헬헤임 바닥에서 보이게 원은 밝은 청록)
            "soul", new Look("rpg:ice_lance", new double[] {0.55, 0.95, 1.0}, 1.5, new double[] {0.4, 0.95, 1.0}, "ice", new double[] {0.9, 0.9, 0.82},
                    "entity.vex.charge", "particle.soul_escape"));

    /** 큰 패턴 (모듈 farOk 가 false) 이 끝난 뒤 원거리 견제를 쉬는 틱 */
    public static final long FAR_GRACE = 80;
    /** 이만큼 (틱) 계속 멀리 있어야 노림 (보스에게 밀려나거나 잠깐 물러선 사람은 아님) */
    public static final long FAR_SETTLE = 40;

    /** 살아 있는 마리 중 가장 가까운 몸 겉면 (가로: 가운데 − 반폭) 까지의 거리 */
    static double farDist(Enc enc, ServerPlayer p) {
        double d = Double.POSITIVE_INFINITY;
        for (Unit x : enc.units) {
            if (!x.alive || !valid(x.boss)) continue;
            d = Math.min(d, hdist(p.position(), x.boss.position()) - bossSize(x.def).half());
        }
        return d;
    }

    /** 원거리 견제 대상: 몸 겉면에서 far.from 칸 넘게 떨어진 사람, 가장 먼 사람부터 count 명. 속박된 사람은 노리지 않음. ok(p) = 더 거를 것 */
    public static List<ServerPlayer> farTargets(Unit u, List<ServerPlayer> list, Predicate<ServerPlayer> ok) {
        Obj F = u.def.obj("far");
        record D(ServerPlayer p, double d) {}
        List<D> ds = new ArrayList<>();
        for (ServerPlayer p : list) {
            if (Status.isRooted(p) || !ok.test(p)) continue;
            double d = farDist(u.enc, p);
            if (d > F.num("from") && d < Double.POSITIVE_INFINITY) ds.add(new D(p, d));
        }
        ds.sort(Comparator.comparingDouble((D x) -> x.d()).reversed());
        List<ServerPlayer> out = new ArrayList<>();
        for (int i = 0; i < Math.min((int) F.numOr("count", 2), ds.size()); i++) out.add(ds.get(i).p());
        return out;
    }

    /** 매 틱: 모듈이 쉬게 하는지 (쉰 마지막 틱) · 사람마다 멀리 있기 시작한 틱 */
    private static void farTrack(Enc enc, long now, List<ServerPlayer> list) {
        List<Unit> units = new ArrayList<>();
        for (Unit u : enc.units) if (u.alive && u.def.objOrNull("far") != null && valid(u.boss)) units.add(u);
        if (units.isEmpty()) return;
        for (Unit u : units) {
            boolean ok = !u.immune && now >= u.staggerUntil;
            if (ok) {
                try {
                    ok = enc.mod.farOk(u, now);
                } catch (RuntimeException e) {
                    LOG.warn("[mmorpg] boss far ok", e);
                    ok = false;
                }
            }
            if (!ok) u.farPausedAt = now;
        }
        double from = Double.POSITIVE_INFINITY;
        for (Unit u : units) from = Math.min(from, u.def.obj("far").num("from"));
        Set<UUID> seen = new HashSet<>();
        for (ServerPlayer p : list) {
            if (farDist(enc, p) <= from) continue;
            seen.add(p.getUUID());
            enc.farSince.putIfAbsent(p.getUUID(), now);
        }
        enc.farSince.keySet().removeIf(id -> !seen.contains(id));
    }

    /** 마리마다: 때가 되면 멀리 떨어진 사람 발밑에 원 + 던짐 (떨어지는 것은 farShotTick). 쉬는 중 · 쉰 직후 · 대상이 없으면 1초 뒤 다시 봄 */
    private static void farTick(Enc enc, Unit u, long now, List<ServerPlayer> list) {
        Obj F = u.def.obj("far");
        if (!valid(u.boss)) return;
        if (u.farAt == null) u.farAt = now + (long) F.numOr("first", 200);
        if (now < u.farAt) return;
        boolean rested = u.farPausedAt == null || now - u.farPausedAt >= FAR_GRACE;
        List<ServerPlayer> far = rested ? farTargets(u, list, p -> now - enc.farSince.getOrDefault(p.getUUID(), now) >= FAR_SETTLE) : List.of();
        if (far.isEmpty()) {
            u.farAt = now + 20;
            return;
        }
        double[] ev = BossKit.pair(F, "every");
        double lo = ev[0];
        double hi = ev[1];
        u.farAt = now + (long) Js.round((lo + Math.floor(random() * (hi - lo + 1))) * u.cdMult);
        farThrow(enc, u, now, far);
    }

    /** 원거리 견제 한 번: 대상 발밑에 원 + 던진 것이 포물선으로 (떨어지는 것은 farShotTick — 시험 · 사진첩이 바로 부를 수 있게 따로) */
    public static void farThrow(Enc enc, Unit u, long now, List<ServerPlayer> far) {
        Obj F = u.def.obj("far");
        Obj S = farStyleOf(enc, u);
        Look L = FAR_LOOKS.getOrDefault(S.strOr("look", "rock"), FAR_LOOKS.get("rock"));
        Vec3 from = null;
        try {
            from = enc.mod.farFrom(u, S);
        } catch (RuntimeException e) {
            from = null;
        }
        Vec3 at = u.boss.position();
        if (from == null) from = new Vec3(at.x, at.y + bossSize(u.def).height() * 0.75, at.z);
        int windup = (int) S.num("windup");
        double t = windup / 20.0;
        double radius = S.num("radius");
        for (ServerPlayer p : far) {
            // 떨어지는 자리 = 서 있는 바닥 (뛰는 중이면 발밑 땅)
            Vec3 spot = new Vec3(p.getX(), groundUnder(p, u.center.y), p.getZ());
            disc(u.dim, spot, radius, windup, L.disc());
            BossKit.Arc arc = lobArc(from, new Vec3(spot.x, spot.y + 0.3, spot.z), t);
            SkillFx.fx(u.dim, L.shot(), from, Opt.of("dir", arc.dir(), "speed", arc.speed(), "size", L.size(), "life", t, "spin", random() * 360, "color", L.color(),
                    "alpha", 1.0));
            BossKit.hintFace(p, "§e§l" + S.str("name") + "! §f발밑 원 밖으로", Opt.of("dist", 2.4, "up", 0.45));
            enc.farShots.add(new FarShot(u, spot, now + windup, S));
        }
        sound(u, L.sound(), from, 0.9, 1);
        if (!enc.farTold) {
            enc.farTold = true;
            double bonus = BOSS.obj("close").num("bonus");
            BossKit.hintSay(enc, "§e[보스] " + S.str("name") + ": §f" + u.def.str("name") + "에게서 " + Js.str(F.num("from")) + "칸 넘게 떨어져 있으면 가장 먼 사람부터 발밑에 원이 뜨고 "
                    + S.str("name") + "이(가) 날아옵니다 — 원 밖으로" + (bonus > 0 ? " §7(가까이 붙어 싸우면 준 피해 +" + Js.str(Js.round(bonus * 100)) + "%)" : ""));
        }
    }

    /** 이번 원거리 견제의 모양 (v2.4.0): 마리 설정 far 에 모듈 farStyle(u) 가 돌려준 것을 덮어씀. 던질 때 정해 날아가는 것에 붙임 */
    private static Obj farStyleOf(Enc enc, Unit u) {
        Obj F = u.def.obj("far");
        Obj over = null;
        try {
            over = enc.mod.farStyle(u);
        } catch (RuntimeException e) {
            LOG.warn("[mmorpg] boss far style", e);
        }
        return over != null ? BossKit.merge(F, over) : F;
    }

    /** 날아간 것이 떨어짐: 원 안 (반지름 + 0.3칸, 위아래 3칸) 의 사람에게 피해 + 효과 (때린 엔티티 없이: 게임이 보스 쪽에서 밀어내지 않음) */
    private static void farShotTick(Enc enc, long now) {
        if (enc.farShots.isEmpty()) return;
        List<FarShot> due = new ArrayList<>();
        List<FarShot> keep = new ArrayList<>();
        for (FarShot s : enc.farShots) (now >= s.hitAt() ? due : keep).add(s);
        if (due.isEmpty()) return;
        enc.farShots = keep;
        List<ServerPlayer> list = targetable(enc, fighters(enc));
        for (FarShot s : due) {
            Unit u = s.u();
            Obj F = s.style() != null ? s.style() : u.def.obj("far");
            Look L = FAR_LOOKS.getOrDefault(F.strOr("look", "rock"), FAR_LOOKS.get("rock"));
            double radius = F.num("radius");
            farImpact(enc.dim, L, s.spot(), radius);
            play(enc.dim, L.land(), s.spot(), 0.9, 1);
            if (!u.alive || !valid(u.boss)) continue;
            for (ServerPlayer p : list) {
                // 원이 뜬 뒤 속박된 사람 (감옥 · 뿌리 등으로 비킬 수 없게 된 사람) 은 맞지 않음
                if (hdist(p.position(), s.spot()) > radius + 0.3 || Math.abs(p.getY() - s.spot().y) > 3 || Status.isRooted(p)) continue;
                boolean landed = bossHit(u, p, F.num("damage"), Opt.of("noSource", true, "cause", "projectile", "effect", BossKit.effect(F.objOrNull("effect"))));
                double burn = F.numOr("burn", 0);
                if (landed && burn > 0 && !p.isRemoved()) p.igniteForSeconds((float) burn);
            }
        }
    }

    /** 떨어진 자리 연출 */
    static void farImpact(ServerLevel dim, Look L, Vec3 at, double radius) {
        double[] c = L.mark();
        switch (L.hit()) {
            case "splash" -> SkillFx.fx(dim, "rpg:splash", new Vec3(at.x, at.y + radius * 0.75, at.z), Opt.of("size", radius, "life", 0.6, "color", c, "alpha", 0.95));
            case "fire" -> {
                SkillFx.fx(dim, "rpg:bash_burst", new Vec3(at.x, at.y + 1, at.z), Opt.of("dir", new Vec3(0, 0, 1), "size", radius * 1.2, "life", 0.45, "color", c, "alpha",
                        0.95));
                SkillFx.fx(dim, "rpg:shock_ring", new Vec3(at.x, at.y + 0.1, at.z), Opt.of("dir", Vec3.ZERO, "size", radius, "life", 0.5, "color", c, "alpha", 0.9));
            }
            case "ice" -> {
                SkillFx.fx(dim, "rpg:ice_spike", at, Opt.of("size", radius * 0.95, "life", 1.2, "spin", 0.0, "color", c, "alpha", 1.0));
                SkillFx.fx(dim, "rpg:splash", new Vec3(at.x, at.y + radius * 0.6, at.z), Opt.of("size", radius * 0.9, "life", 0.5, "color", c, "alpha", 0.9));
                SkillFx.fx(dim, "rpg:ground_crack", new Vec3(at.x, at.y + 0.05, at.z), Opt.of("dir", Vec3.ZERO, "spin", random() * 360, "size", radius * 2, "life", 1.0,
                        "color", new double[] {0.35, 0.45, 0.62}, "alpha", 0.85));
            }
            case "spike" -> {
                SkillFx.fx(dim, "rpg:ground_crack", new Vec3(at.x, at.y + 0.05, at.z), Opt.of("dir", Vec3.ZERO, "spin", random() * 360, "size", radius * 2.2, "life", 1.0,
                        "color", c, "alpha", 0.9));
                SkillFx.fx(dim, "rpg:splash", new Vec3(at.x, at.y + radius * 0.6, at.z), Opt.of("size", radius * 0.8, "life", 0.5, "color", c, "alpha", 0.9));
            }
            default -> SkillFx.fx(dim, "rpg:ground_crack", new Vec3(at.x, at.y + 0.05, at.z), Opt.of("dir", Vec3.ZERO, "spin", random() * 360, "size", radius * 2.2,
                    "life", 1.0, "color", new double[] {0.36, 0.28, 0.22}, "alpha", 0.85));
        }
        SkillFx.fx(dim, "rpg:dust", new Vec3(at.x, at.y + radius * 0.35, at.z), Opt.of("size", radius, "life", 0.7, "color", c, "alpha", 0.8));
    }

    // ------------------------------------------------------------ 마리 · 틱

    /** 한 마리의 틱: 진행 중인 틀의 단계, 없으면 패턴 고르기 → 평타 */
    private static void unitTick(Enc enc, Unit u, long now, List<ServerPlayer> list) {
        if (u.cast != null) {
            Cast c = u.cast;
            while (!c.steps.isEmpty() && c.steps.peekFirst().at() <= now) {
                Step st = c.steps.pollFirst();
                try {
                    st.fn().run(u, now);
                } catch (RuntimeException e) {
                    LOG.warn("[mmorpg] boss step " + c.id, e);
                }
                if (!live(enc) || !u.alive) return;
                // 단계가 틀을 끊거나 새 틀로 바꿨으면 (속박 · 반격 등) 옛 틀의 남은 단계는 하지 않음
                if (u.cast != c) return;
            }
            if (c.steps.isEmpty() && now >= c.until && u.cast == c) u.cast = null;
            return;
        }
        if (now < u.staggerUntil || list.isEmpty()) return;
        boolean started = false;
        try {
            // 2026-12-26 덧붙인 광역 기믹이 먼저 (때가 된 것이 있으면)
            started = BossMore.pick(u, now, list) || enc.mod.pick(u, now, list);
        } catch (RuntimeException e) {
            LOG.warn("[mmorpg] boss pick", e);
        }
        if (!started && live(enc)) melee(u, now, list);
    }

    private static void tick() {
        long now = Tasks.now();
        for (Enc enc : new ArrayList<>(encs.values())) {
            try {
                if ("summon".equals(enc.state)) {
                    summonFx(enc, now);
                    // 2026-12-19 하늘이 있는 보스 (밤 · 노을 — sky): 부르는 동안부터 (등장 연출이 처음부터 그 하늘 — 성벽 위의 수르트 영상에서 첫 1초가 낮이었음)
                    Double sky = enc.def.numOrNull("sky");
                    if (sky != null) for (ServerPlayer p : BossKit.audience(enc)) BossSky.show(p, sky.longValue());
                    if (now >= enc.spawnAt) {
                        spawnBoss(enc);
                        if (enc.locked != null && (live(enc) || intro(enc))) BossFields.lock(enc);
                    }
                    continue;
                }
                // 2026-12-23 입장 연출 동안 (BossIntro — 보스는 가만히 · 무적)
                if ("intro".equals(enc.state)) {
                    BossIntro.tick(enc, now);
                    continue;
                }
                if ("fight".equals(enc.state)) fightTick(enc, now);
            } catch (RuntimeException e) {
                LOG.warn("[mmorpg] boss tick " + enc.key, e);
            }
        }
        BossKit.cleanOwn(now);
        BossGraves.tick(now);
        BossFields.tick(now);
    }

    private static void summonFx(Enc enc, long now) {
        long k = now - enc.t0;
        if (k % 5 != 0) return;
        Vec3 c = enc.center;
        double delay = BOSS.num("summonDelay");
        double r = 1 + (k / delay) * 3;
        double[] col = rgb(enc.def, "color");
        SkillFx.fx(enc.dim, "rpg:shock_ring", new Vec3(c.x, c.y + 0.1, c.z), Opt.of("dir", Vec3.ZERO, "size", r, "life", 0.5, "color", col, "alpha", 0.85));
        SkillFx.fx(enc.dim, "rpg:skill_rune", new Vec3(c.x, c.y + 0.12, c.z), Opt.of("size", 2.5, "life", 0.4, "spin", (double) (k * 9), "speed", 60.0, "grow", 0.0,
                "progress", Math.min(1, k / delay), "color", col, "alpha", 0.9));
        // 여러 마리: 나올 자리마다 모이는 고리
        for (Unit u : enc.units) {
            if (u == enc) continue;
            SkillFx.fx(enc.dim, "rpg:shock_ring", new Vec3(u.home.x, u.home.y + 0.1, u.home.z), Opt.of("dir", Vec3.ZERO, "size", Math.max(0.5, 3.5 - (k / delay) * 3),
                    "life", 0.5, "color", rgb(u.def, "color"), "alpha", 0.85));
        }
        if (k % 20 == 0) play(enc.dim, "mob.warden.heartbeat", c, 0.8, 1);
    }

    // ------------------------------------------------------------ 제단 누르기

    static String fmtTime(double sec) {
        long s = (long) Math.max(0, Math.ceil(sec));
        return (s / 60) + "분 " + String.format("%02d", s % 60) + "초";
    }

    /**
     * 제단 누르기 (애드온 rpg:boss_altar 블록 부품 → onAltarTouch — Arena.onAltarUse): 웅크린 관리자 (운영자 · 크리에이티브) = 관리 창,
     * 싸우는 중 = 체력 %, 짓는 중 · 필드 없음 · 재사용 대기 = 알림, 아니면 도전 창 → 도전 = 소환
     */
    public static void onAltarTouch(ServerPlayer player, Arena.Altar a) {
        if (a == null || player == null || player.isRemoved()) return;
        Obj def = BOSSES.obj(a.key);
        if (player.isShiftKeyDown() && Arena.canManage(player)) {
            manageMenu(player, a);
            return;
        }
        Enc enc = encs.get(a);
        if (enc != null) {
            Function<Unit, String> pct = u -> Js.str("fight".equals(enc.state) ? Js.round(ratio(u) * 100) : 100);
            String hp;
            if (enc.units.size() > 1) {
                List<String> parts = new ArrayList<>();
                for (Unit u : enc.units) parts.add(u.def.strOr("short", u.def.str("name")) + " " + pct.apply(u) + "%");
                hp = String.join(" · ", parts);
            } else hp = pct.apply(enc) + "%";
            BossKit.notify(player, "§6" + def.str("name") + " §7전투 중 §8· §f체력 " + hp + " §8· §f필드 안 " + fighters(enc).size() + "명", 60);
            return;
        }
        if (Arena.isBuilding(a)) {
            BossKit.notify(player, "§7보스 필드를 짓는 중입니다", 40);
            return;
        }
        if (!a.built) {
            BossKit.notify(player, Arena.canManage(player) ? "§7보스 필드가 없습니다 §8· §f웅크리고 눌러 필드를 지으세요"
                    : "§7보스 필드가 없어 도전할 수 없습니다 §8· §f운영자가 필드를 지어야 합니다", 60);
            return;
        }
        double left = waitOf(player, a);
        if (left > 0) {
            BossKit.notify(player, "§7" + def.str("name") + "에게 다시 도전하기까지 §f" + fmtTime(left) + " §8(재사용 대기는 사람마다)", 60);
            return;
        }
        askChallenge(player, a, def, sel -> {
            if (sel != 0 || encs.containsKey(a) || !Arena.altars().contains(a) || !a.built) return;
            if (waitOf(player, a) > 0) return;
            summon(a, player);
        });
    }

    /** 2026-12-24 그 사람이 이 제단의 보스에 다시 도전하기까지 남은 초 (사람마다 — BossCooldowns · 예전에 저장된 제단 기다림도 끝날 때까지 봄) */
    public static double waitOf(ServerPlayer p, Arena.Altar a) {
        if (a == null) return 0;
        double old = (a.cooldownUntil - System.currentTimeMillis()) / 1000.0;
        return Math.max(Math.max(0, old), BossCooldowns.leftSec(p, cdKey(keyFor(p, a), a)));
    }

    /**
     * 2026-12-27 재사용 대기의 키: 제단 키 — 이야기 갈래 (설정 story — 7장 hel_story · 8장 loki_story 처럼 같은 제단의 갈래) 는 갈래 키 (주간 레이드 로키의 잠금이
     * 8장 이야기 싸움을 막지 않게 · 이야기 싸움의 1분 대기가 레이드를 막지 않게)
     */
    static String cdKey(String bossKey, Arena.Altar a) {
        if (a == null) return bossKey;
        Obj d = bossKey == null ? null : BOSSES.objOrNull(bossKey);
        return d != null && !bossKey.equals(a.key) && d.truthy("story") ? bossKey : a.key;
    }

    static String cdKeyOf(Enc enc) {
        return cdKey(enc.key, enc.a);
    }

    /** 2026-12-23 도전 창의 장비 큐브 줄 (" · §e장비 큐브 3~4개§7" — loot.cubes 가 없으면 "") */
    static String cubeNote(Obj loot) {
        List<Double> c = loot == null ? null : loot.numbersOrNull("cubes");
        if (c == null || c.size() < 2 || c.get(1) <= 0) return "";
        int lo = (int) Math.round(c.get(0));
        int hi = (int) Math.round(c.get(1));
        return " · §e장비 큐브 " + (lo == hi ? String.valueOf(lo) : lo + "~" + hi) + "개§7";
    }

    /** 도전 창 (레벨 · 권장 인원 · 규칙 · 보상 · 재사용 대기) */
    static MenuForm challengeMenu(ServerPlayer player, Arena.Altar a, Obj def) {
        return new MenuForm("§l" + def.str("name") + "에게 도전", challengeBody(player, a, def)).button("§4도전").button("취소");
    }

    /**
     * 2026-12-28 도전 창 묻기 (사용자 "보스 진행 또는 포기 창도 바꾸자 UI 로"): 모드 없는 클라이언트는 그림 창 (challengeWindow — vanilla.VanillaBossPage),
     * 그 밖 (모드 클라이언트 · 시험 Forms.HEADLESS) 은 예전 글 창. onSel = 0 도전 · 1 취소 · -1 닫음 (한 번만)
     */
    public static void askChallenge(ServerPlayer player, Arena.Altar a, Obj def, java.util.function.IntConsumer onSel) {
        boolean shown = false;
        try {
            shown = challengeWindow.open(player, a, def, onSel);
        } catch (RuntimeException e) {
            LOG.warn("[mmorpg] boss challenge window", e);
        }
        if (!shown) challengeMenu(player, a, def).show(player, onSel);
    }

    /** 그림 도전 창 (열었으면 true — VanillaForms.init 이 넣음) */
    public interface ChallengeWindow {
        boolean open(ServerPlayer player, Arena.Altar a, Obj def, java.util.function.IntConsumer onSel);
    }

    public static ChallengeWindow challengeWindow = (p, a, d, s) -> false;

    /** 2026-12-28 그림 도전 창의 보상 칸 하나: kind = gold · silver · xp · ticket · ticket_adv · item (item = 아이템 id) · cube */
    public record ChallengeLoot(String kind, String item, String name, int lo, int hi) {}

    /**
     * 2026-12-28 그림 도전 창 (VanillaBossPage) 에 그릴 것: key = 그림 키 (이야기 갈래면 갈래 키 — 그림이 없으면 altarKey), 권장 인원 (짧게 — "3~4"),
     * 제한 시간 (분 — 0 = 없음), 다시 도전 (짧게 · 길게), 보상 칸, detail = 예전 창의 글 줄 (초상에 마우스를 올리면)
     */
    public record Challenge(String key, String altarKey, String name, String title, int level, boolean transcend, boolean raid, boolean field,
                            String recommend, String recommendShort, int limitMin, boolean world, String again, String againShort,
                            List<ChallengeLoot> loot, List<String> detail) {}

    public static Challenge challengeInfo(ServerPlayer player, Arena.Altar a, Obj def) {
        String key = keyFor(player, a);
        boolean transcend = "transcend".equals(def.strOrNull("tier"));
        boolean raid = RaidWeekly.isRaid(def);
        String rec = transcend ? "초월 장비를 갖춘 4명 파티" : def.strOr("party", "3~4명 파티 (혼자서는 사실상 어려움)");
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+\\s*~\\s*\\d+|\\d+)\\s*명").matcher(rec);
        String recShort = raid ? RaidWeekly.minPlayers() + "~" + mmorpg.fabric.party.Parties.max() : m.find() ? m.group(1).replace(" ", "") : "?";
        long lim = BossClock.limitOf(def);
        int limMin = lim <= 0 ? 0 : (int) Math.round(lim / 1200.0);
        int cdMin = (int) Math.round(def.numOr("cooldown", 600) / 60);
        String again = raid ? "주 1회 보상 (레이드)" : "잡은 뒤 " + cdMin + "분 (사람마다)";
        String againShort = raid ? "주1회" : cdMin >= 60 && cdMin % 60 == 0 ? (cdMin / 60) + "시간" : cdMin + "분";
        List<ChallengeLoot> loot = new ArrayList<>();
        Obj L = def.objOrNull("loot");
        int[] gold = Economy.bossGold(key); // 보상과 같은 키 (Bosses.reward — enc.key)
        if (gold[1] > 0) loot.add(new ChallengeLoot("gold", null, "골드", gold[0], gold[1]));
        if (L != null) {
            addLoot(loot, L, "emerald", "silver", null, Inv.CURRENCY_NAME.replaceAll("§.", ""));
            double xp = L.numOr("xp", 0);
            if (xp > 0) loot.add(new ChallengeLoot("xp", null, "경험치", (int) Math.round(xp), (int) Math.round(xp)));
            addLoot(loot, L, "ticket", "ticket", null, "룬 뽑기권");
            addLoot(loot, L, "ticketAdv", "ticket_adv", null, "고급 룬 뽑기권");
            addLoot(loot, L, "cubes", "cube", null, "장비 큐브");
            Obj mats = R.obj("BOSS_MATERIALS");
            for (String k : R.strings("BOSS_MATERIAL_ORDER")) addLoot(loot, L, k, "item", mats.obj(k).str("item"), mats.obj(k).str("name"));
            Obj rm = R.obj("RAID_MATERIALS");
            for (String k : List.of("stone", "bright", "scroll", "ore")) addLoot(loot, L, k, "item", rm.obj(k).str("item"), rm.obj(k).str("name"));
        }
        List<String> detail = new ArrayList<>(List.of(challengeBody(player, a, def).split("\n")));
        return new Challenge(key, a.key, def.str("name"), def.strOr("title", ""), (int) def.num("level"), transcend, raid, a.field, rec, recShort, limMin,
                def.truthy("world"), again, againShort, loot, detail);
    }

    private static void addLoot(List<ChallengeLoot> out, Obj L, String field, String kind, String item, String name) {
        List<Double> r = L.numbersOrNull(field);
        if (r == null || r.size() < 2) return; // rollRange 와 같게 (셋째 수 = 덤 +1 확률)
        int lo = (int) Math.round(r.get(0));
        int hi = (int) Math.round(r.get(1)) + (r.size() > 2 && r.get(2) > 0 ? 1 : 0);
        if (hi <= 0) return;
        out.add(new ChallengeLoot(kind, item, name, Math.max(0, lo), hi));
    }

    /** 도전 창의 글 (예전 창 · 그림 창 초상 설명) */
    static String challengeBody(ServerPlayer player, Arena.Altar a, Obj def) {
        Obj loot = def.objOrNull("loot");
        Obj mats = R.obj("BOSS_MATERIALS");
        // 보스 재료 (v2.0.0): 이 보스가 주는 것만 (0.33.0: 모두 아직 쓰는 곳이 없는 재료 future 면 "준비 중")
        List<String> matList = new ArrayList<>();
        boolean allFuture = true;
        for (String k : R.strings("BOSS_MATERIAL_ORDER")) {
            if (loot != null && loot.truthy(k)) {
                matList.add(mats.obj(k).str("color") + mats.obj(k).str("name") + "§7");
                allFuture &= mats.obj(k).truthy("future");
            }
        }
        // v2.3.0 근접 보너스 · 원거리 견제 안내
        Obj far = def.objOrNull("far");
        List<Obj> units = def.objsOrNull("units");
        if (far == null && units != null) {
            for (Obj u : units) {
                if (u.objOrNull("far") != null) {
                    far = u.obj("far");
                    break;
                }
            }
        }
        List<String> rules = new ArrayList<>();
        Obj close = BOSS.obj("close");
        if (close.num("bonus") > 0) {
            rules.add("§c근접 보너스: §f보스 몸 " + Js.str(close.num("range")) + "칸 안에서 준 피해 +" + Js.str(Js.round(close.num("bonus") * 100)) + "%");
        }
        // v2.4.0: 밤에 다른 것을 던지는 보스 (스콜과 하티: far.night) — 0.34.0 패턴 안내라 BOSS_HINTS.notes 일 때만
        if (far != null && BossKit.hints("notes")) {
            Obj night = far.objOrNull("night");
            rules.add("§e원거리 견제: §f" + Js.str(far.num("from")) + "칸 넘게 떨어지면 " + far.str("name") + (night != null ? " §7(밤: " + night.str("name") + ")" : ""));
        }
        String rule = rules.isEmpty() ? "" : "\n" + String.join(" §8· ", rules);
        // v2.12.0 초월 보스: 머리말 + 깨는 법 (설정 notes 한 줄씩 — 0.33.0 공허 기사처럼 초월이 아닌 보스도 notes 가 있으면), 보스 재료 줄은 "초월 장비 재료"
        boolean transcend = "transcend".equals(def.strOrNull("tier"));
        List<Object> notesRaw = def.listOrNull("notes");
        String notes = "";
        // 0.34.0: 깨는 법은 BOSS_HINTS.notes 일 때만 (사용자 "패턴을 알려주는 것을 없애고 여러 번의 리트라이를 겪어야 잡을 수 있게")
        if (notesRaw != null && !notesRaw.isEmpty() && BossKit.hints("notes")) {
            List<String> ns = new ArrayList<>();
            for (Object o : notesRaw) ns.add(String.valueOf(o));
            notes = "\n\n§6§l패턴을 깨는 법§r\n" + String.join("\n", ns);
        }
        String matNote = matList.isEmpty() ? "" : "\n§7보스 재료: " + String.join(" · ", matList) + " §8(" + (transcend ? "초월 장비 재료"
                : allFuture ? "장비 재료 — 준비 중" : "대장장이 보스 무기 제작") + ")";
        String with = "";
        if (units != null) {
            List<String> names = new ArrayList<>();
            for (Obj u : units) names.add(u.str("name"));
            with = "\n§7함께 나옴: §f" + String.join(" §7· §f", names) + " §7(모두 쓰러뜨려야 보상)";
        }
        // 2026-12-03 도전한 파티만 함께 싸움 (파티원 이름)
        mmorpg.fabric.party.Parties.Party party = mmorpg.fabric.party.Parties.of(player);
        String partyLine = party == null ? "\n§a파티: §7없음 — 혼자 싸웁니다 §8(/파티 로 파티를 만들면 함께 싸울 수 있습니다)"
                : "\n§a파티 " + party.size() + "명이 함께 싸웁니다: §f" + String.join(" §7· §f", party.ordered().stream().map(party::name).toList())
                        + " §8(기여도 1등 · 몫대로 덤)";
        // 보스 필드 (제단 없음): 결계 규칙 — 파티가 있으면 파티원이 모두 원 안에 있어야 도전 (BossFields.startRule = Parties.startRule)
        String lock = a != null && a.field ? "\n§c결계: §f도전하면 결계가 닫힐 때 원 안에 있는 " + (party == null ? "사람" : "파티원") + "만 싸웁니다 §7(끝날 때까지 아무도 들어오지 못하고, 나가면 다시 못 들어옴)" : "";
        String body = (transcend ? "§c§l[초월 보스]§r " : "") + "§f" + def.strOr("title", "") + " §7— §fLv." + Js.str(def.num("level")) + with + lock
                + "\n§7권장: " + (transcend ? "초월 장비를 갖춘 4명 파티" : def.strOr("party", "3~4명 파티 (혼자서는 사실상 어려움)")) + partyLine + BossClock.menuLine(def) + rule + notes
                + "\n\n§7보상: 실버 · §6골드§7 · 경험치 · 룬 뽑기권" + (transcend ? " · 고급 룬 뽑기권" : "") + " · 강화 재료" + cubeNote(loot) + matNote
                + (RaidWeekly.isRaid(def) ? RaidWeekly.menuLine(def)
                        : "\n§7잡은 사람은 " + Js.str(Js.round(def.numOr("cooldown", 600) / 60)) + "분 동안 다시 도전할 수 없습니다 §8(사람마다)");
        return body;
    }

    /** 제단 관리 창 (웅크린 운영자 · 크리에이티브): 필드 (다시) 짓기 · 재사용 대기 없애기 · 보스 초기화 · 닫기 */
    static void manageMenu(ServerPlayer player, Arena.Altar a) {
        Obj def = BOSSES.obj(a.key);
        Enc enc = encs.get(a);
        long cd = (long) Math.max(0, Math.ceil(waitOf(player, a)));
        new MenuForm("§l" + def.str("name") + " 제단 관리", "§7필드: " + (a.built ? "§a지어짐" : "§c없음") + " §8· §7재사용 대기: §f" + cd + "초" + (enc != null ? " §8· §c전투 중" : ""))
                .button(a.built ? "필드 다시 짓기" : "필드 짓기")
                .button("재사용 대기 없애기")
                .button("보스 초기화 (돌려보내기)")
                .button("닫기")
                .show(player, sel -> {
                    if (sel == 0) Arena.askBuild(player, a);
                    else if (sel == 1) {
                        a.cooldownUntil = 0;
                        Arena.saveAltars();
                        BossCooldowns.clearOnline(player.level().getServer(), a.key);
                        BossKit.notify(player, "§a재사용 대기를 없앴습니다 §7(접속한 모두)", 40);
                    } else if (sel == 2 && encs.get(a) != null) endEncounter(encs.get(a), "manual");
                });
    }

    /** 제단이 없어지면 싸움도 정리 */
    static void onAltarRemoved(Arena.Altar a) {
        Enc enc = encs.get(a);
        if (enc != null) endEncounter(enc, "removed");
    }

    // ------------------------------------------------------------ 남은 것 정리

    private static Set<String> strayCache;

    /** 보스 · 소품 엔티티 종류 (보스 9 + 분신 · 모듈의 propIds) */
    static Set<String> strayTypes() {
        Set<String> c = strayCache;
        if (c != null) return c;
        Set<String> out = new HashSet<>();
        for (String k : R.strings("ALL_BOSS_ORDER")) for (String u : Mobs.bossUnitKeys(k)) out.add(Mobs.bossId(u));
        for (BossModule m : MODS.values()) out.addAll(m.propIds());
        strayCache = Set.copyOf(out);
        return strayCache;
    }

    /** 싸움이 없는 보스 · 소품 엔티티인지 */
    static boolean isStray(Entity e) {
        return strayTypes().contains(Kit.typeId(e)) && !owned.contains(e.getUUID());
    }

    /** 남아 있는 보스 · 소품 엔티티 치우기 (세계를 다시 불러오면 싸움 기록이 없으므로 — 불러온 것만) */
    public static void clearStrays() {
        MinecraftServer s = Arena.server();
        if (s == null) return;
        Set<String> ids = strayTypes();
        for (ServerLevel level : s.getAllLevels()) {
            List<Entity> list = new ArrayList<>();
            for (Entity e : level.getAllEntities()) if (e != null && ids.contains(Kit.typeId(e)) && !owned.contains(e.getUUID())) list.add(e);
            for (Entity e : list) if (!e.isRemoved()) e.discard();
        }
    }

    /** 보스 엔티티인지 (보스 9종의 마리 — 분신 · 소품은 아님) */
    public static boolean isBossEntity(Entity e) {
        if (e == null) return false;
        String id = Kit.typeId(e);
        for (String k : R.strings("ALL_BOSS_ORDER")) for (String u : Mobs.bossUnitKeys(k)) if (Mobs.bossId(u).equals(id)) return true;
        return false;
    }

    // ------------------------------------------------------------ 보스 안개

    /** v2.27.0 이 사람에게 보스 안개가 씌워져 있는지 (싸움마다 mem.fog). 초월 룬의 하늘빛이 보스 안개를 가리지 않게 (Ult.skyBlocked) */
    public static boolean hasBossFog(ServerPlayer player) {
        for (Enc enc : encs.values()) {
            BossKit.Fog f = enc.mem != null && enc.mem.fog != null ? enc.mem.fog.get(player.getUUID()) : null;
            if (f != null && f.id() != null) return true;
        }
        return false;
    }

    /** 보스 안개 걷기 → 싸움 중인 보스 모듈에 알림 (fogCleared: 필드 둘레의 사람이면 모듈이 다시 씌움) */
    public static void clearBossFog(List<ServerPlayer> list) {
        for (ServerPlayer p : list) {
            BossKit.dropFog(p);
            for (Enc enc : new ArrayList<>(encs.values())) {
                try {
                    enc.mod.fogCleared(enc, p);
                } catch (RuntimeException e) {
                    LOG.warn("[mmorpg] boss fog", e);
                }
            }
        }
    }

    // ------------------------------------------------------------ 초기화 (main.js registerBosses)

    private static boolean initialized;

    /**
     * 피해 숫자 자리 (fx.js setDamageTextAnchor): 보스 · 분신은 가슴 높이, 맞는 소품은 정한 높이, 큰 보스 (textNear) 는 때린 사람 쪽 몸 겉면.
     * 자바: 글자 엔티티는 깊이 시험을 받아 몸 안에 두면 몸에 가려짐 (베드락의 숫자는 몸 위에 그려짐) → 가슴 높이 숫자도 몸 가운데가 아니라
     * 때린 사람 쪽 몸 겉면 (반폭 + 0.5칸, 때린 사람보다 멀지 않게 — textNearAt 과 같은 가로 자리, 높이는 가슴 그대로)
     */
    public static Vec3 textAnchor(LivingEntity victim, ServerPlayer attacker) {
        Enc enc = byEntity.get(victim.getUUID());
        if (enc == null) return null;
        PropInfo pi = propInfo.get(victim.getUUID());
        if (pi != null && pi.textHeight > 0) return new Vec3(victim.getX(), victim.getY() + pi.textHeight, victim.getZ());
        Unit u = unitById.get(victim.getUUID());
        Obj def = u != null ? u.def : enc.def;
        if (def.listOrNull("box") == null) return null;
        Vec3 l = victim.position();
        if (def.truthy("textNear")) {
            Vec3 near = textNearAt(l, def, attacker);
            if (near != null) return near;
        }
        double y = l.y + def.numOr("textHeight", Math.min(bossSize(def).height() * 0.45, 3.2));
        Vec3 side = surfaceToward(l, def, attacker);
        return side != null ? new Vec3(side.x, y, side.z) : new Vec3(l.x, y, l.z);
    }

    /** 몸 가운데 l 에서 때린 사람 쪽 몸 겉면 (반폭 + 0.5칸, 때린 사람보다 0.8칸 앞까지만). 때린 사람이 없거나 몸 안이면 null */
    static Vec3 surfaceToward(Vec3 l, Obj def, Entity attacker) {
        if (attacker == null || attacker.isRemoved()) return null;
        double dx = attacker.getX() - l.x;
        double dz = attacker.getZ() - l.z;
        double L = Math.hypot(dx, dz);
        if (L < 0.5) return null;
        double r = Math.min(bossSize(def).half() + 0.5, Math.max(0, L - 0.8));
        return new Vec3(l.x + (dx / L) * r, l.y, l.z + (dz / L) * r);
    }

    /** 모듈 등록 (키 → 모듈) */
    public static void register(BossModule m) {
        MODS.put(m.key(), m);
        strayCache = null;
    }

    /** 이 키의 모듈 (없으면 null) */
    public static BossModule module(String key) {
        return MODS.get(key);
    }

    /** Mmorpg.onInitialize (ArenaGuard.init 다음): 모듈 · 피해 흡수 · 훅 (제단 누르기 · 도발 · 섬광 난무 · 하늘빛 · 피해 숫자 · 길 안내 · 퀘스트) · 틱 · 명령어 */
    public static void init() {
        if (initialized) return;
        initialized = true;
        for (BossModule m : MODULES) register(m);
        RpgBoss.absorb = Bosses::absorb;
        // v2.27.0 보스 안개 아래에서는 초월 룬 하늘빛을 씌우지 않음
        Predicate<ServerPlayer> skyPrev = Ult.skyBlocked;
        Ult.skyBlocked = p -> hasBossFog(p) || skyPrev.test(p);
        // v2.20.0 도발 (직업 스킬 — mmorpg.fabric.skill.Taunts): ticks 동안 그 보스 (마리) 의 평타가 도발한 사람을 먼저 노림 (닿는 거리 안이면 — 패턴은 그대로). 소품은 아님
        // (2026-11-16 무기 스킬을 지우며 섬광 난무 (솔라스) 의 보스 필드 확인은 뺌)
        mmorpg.fabric.skill.Taunts.addTauntHook((sp, e, ticks) -> {
            Unit u = e == null ? null : unitById.get(e.getUUID());
            if (u == null || !u.alive) return false;
            u.taunt = new Taunt(sp.getUUID(), Tasks.now() + ticks);
            return true;
        });
        Arena.setAltarRemovedHook(Bosses::onAltarRemoved);
        Arena.onAltarUse = Bosses::onAltarTouch;
        // 보스 · 분신은 피해 숫자를 가슴 높이에서 (머리는 너무 높음)
        Function<LivingEntity, Vec3> anchorPrev = DamageNumbers.anchor;
        DamageNumbers.anchor = e -> {
            Vec3 v = textAnchor(e, feedbackAttacker);
            return v != null ? v : anchorPrev.apply(e);
        };
        // 길 안내: 싸우는 보스 필드 근처에서는 화면 칸을 숨김
        Nav.bossFights = () -> {
            List<Nav.BossFight> out = new ArrayList<>();
            for (Enc enc : encs.values()) out.add(new Nav.BossFight(enc.a.nav(), enc.center));
            return out;
        };
        // 퀘스트 (v2.6.0 메인 퀘스트의 보스 처치): 보상을 받은 사람 모두
        addBossKillHook(QuestSystem::onBossKilled);
        ServerTickEvents.END_SERVER_TICK.register(server -> tick());
        BossSky.init();
        BossGraves.init();
        // 디스크에서 불러온 보스 · 소품 중 싸움이 없는 것 (청크가 내려가 싸움이 끝난 뒤 남은 것 · 서버를 다시 켬) 은 들이지 않음
        ServerEntityEvents.ALLOW_LOAD.register((entity, level, reason, fromDisk) -> !(fromDisk && isStray(entity)));
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !block(entity, source));
        // v2.5.0: 처음 들어온 사람에게 남아 있을 수 있는 보스 안개를 걷음 (싸움 중이면 모듈이 다시 씌움)
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> clearBossFog(List.of(handler.player)));
        // 쓰러진 사람: 다시 때리기 전까지는 즉사 기믹이 따라가지 않게 (다시 살아난 곳이 멀어도)
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity instanceof ServerPlayer sp)) return;
            for (Enc enc : encs.values()) {
                Part part = enc.parts.get(sp.getUUID());
                if (part != null) part.diedAt = Tasks.now();
            }
        });
        ServerLifecycleEvents.SERVER_STARTED.register(server -> clearStrays());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            encs.clear();
            byEntity.clear();
            unitById.clear();
            owned.clear();
            farWarned.clear();
            propInfo.clear();
            BossKit.clear();
        });
        BossCommands.init();
    }

    // ------------------------------------------------------------ 모듈이 쓰는 엔진 함수 (enc.api)

    /** 애드온 enc.api = { cast, hold, anim, setFast, addProp, dropProp, retireProp, own, disown, other, ratio, face, turnLeft, seat, pose } */
    public static final class Api {
        Api() {}

        public void cast(Unit u, String id, int length, Step... steps) {
            Bosses.cast(u, id, length, steps);
        }

        public void cast(Unit u, String id, int length, List<Step> steps) {
            Bosses.cast(u, id, length, steps);
        }

        public void hold(Unit u, boolean on) {
            Bosses.hold(u, on);
        }

        public void anim(Unit u, String name) {
            Bosses.anim(u, name);
        }

        public void anim(Unit u, String name, Entity target) {
            Bosses.anim(u, name, target);
        }

        public void anim(Unit u, String name, Entity target, String controller, String stop) {
            Bosses.anim(u, name, target, controller, stop);
        }

        public void setFast(Unit u) {
            Bosses.setFast(u);
        }

        public void addProp(Enc enc, Entity e) {
            Bosses.addProp(enc, e);
        }

        public void addProp(Enc enc, Entity e, double hp, double textHeight) {
            Bosses.addProp(enc, e, hp, textHeight);
        }

        public void dropProp(Enc enc, Entity e) {
            Bosses.dropProp(enc, e);
        }

        public void retireProp(Entity e) {
            Bosses.retireProp(e);
        }

        public void own(Entity e) {
            Bosses.own(e);
        }

        public void disown(Entity e) {
            Bosses.disown(e);
        }

        public Unit other(Unit u) {
            return Bosses.other(u);
        }

        public double ratio(Unit u) {
            return Bosses.ratio(u);
        }

        public void face(Unit u, Vec3 dir) {
            Bosses.face(u, dir);
        }

        public double turnLeft(Unit u) {
            return Bosses.turnLeft(u);
        }

        public void seat(Unit u, Vec3 at, Double ang) {
            Bosses.seat(u, at, ang);
        }

        public void pose(Unit u, Vec3 at, double ang) {
            Bosses.pose(u, at, ang);
        }
    }

    public static final Api API = new Api();
}
