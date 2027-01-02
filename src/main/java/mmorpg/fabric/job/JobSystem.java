package mmorpg.fabric.job;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import mmorpg.core.Js;
import mmorpg.core.Jobs;
import mmorpg.core.Weapon;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Props;
import mmorpg.fabric.RpgCombat;
import mmorpg.fabric.RpgData;
import mmorpg.fabric.RpgStats;
import mmorpg.fabric.Tasks;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.item.ItemStack;

/**
 * 0.27.0 직업 (사용자 "직업 11종 넣을 거임 … 직업 스킬 구현을 시작하자"): 플레이어의 직업 (Props "rpg:job"), 직업 스킬 칸 (JobSkills.provider — 직업의 스킬
 * 다섯, 칸 i 는 해금 레벨 · 직업 무기 · 요구 스탯이 맞아야 — 아니면 잠김), 직업 위력 P (core.Jobs.power — 룬과 같은 레벨 기본값 × (1 + 적용 스탯 × 2%)),
 * 마검사 「마력 검술」 (RpgCombat.lackOf · powerOf 가 부름 — 칼의 힘 요구를 힘 + 마력으로 · 칼 배율 = 1 + (힘 + 마력 × 0.5) × 2%), 칸이 바뀌면 다시 보냄
 * (직업 · 레벨 · 든 무기 — 5틱마다 견줌), 명령어 /job · /직업.
 */
public final class JobSystem {
    private JobSystem() {}

    /** 플레이어 속성 이름 (직업 id — 없으면 직업 없음) */
    public static final String PROP = "rpg:job";

    /** 직업 스킬 하나의 효과: P = 직업 위력 × 지속 보정, k = 스킬 정의. 나갔으면 true (재사용 대기 시작) */
    @FunctionalInterface
    public interface Impl {
        boolean cast(ServerPlayer sp, Jobs.Job job, Jobs.Skill k, double P);
    }

    private static final Map<String, Impl> IMPL = new HashMap<>();
    /** 마지막으로 보낸 칸 (직업 · 스킬 · 잠김 — 바뀌었을 때만 다시 보냄) */
    private static final Map<UUID, String> SENT = new HashMap<>();
    /** 시전 알림 줄에 덧붙일 말 (0.28.0 — 분노 −30 · 호흡 → 4발: 눈앞 글자 대신 아래 알림 줄에) */
    private static final Map<UUID, String> NOTES = new HashMap<>();

    /** 지금 시전하는 스킬의 알림 줄에 덧붙임 (스킬 효과 안에서 부름) */
    static void note(ServerPlayer sp, String text) {
        NOTES.put(sp.getUUID(), text);
    }

    /** 2026-11-16 룬 위르드식 (PhantomFx.runeLib — 룬 계열 → 칠한 묶음). 영상 견주기 (VanillaProbe runeab: 의 old: 영상) 만 끔 */
    public static boolean RUNE_WYRD = true;

    /**
     * 2026-11-17 보스 위르드식 (PhantomFx.bossLib — 보스 빛 → 칠한 묶음) — 멈춤 (사용자 "보스는 건들지 말아봐 보스 모델링 수정할거야"): 보스 틱의 꼬리표
     * (Tasks.tag "boss:key") 를 되돌려 쓰는 곳이 없고 기본도 꺼 둠. 다시 할 때 Bosses.tick 꼬리표와 함께 켬
     */
    public static boolean BOSS_WYRD = false;

    /** 2026-12-05 스탯 역할 5판: 직업 줄의 성장 곡선 배율 (최고 레벨 — 직업이 없으면 1) */
    public static double growth(ServerPlayer p) {
        return mmorpg.core.StatRoles.growth(job(p), RpgData.of(p).lvmax());
    }

    public static void init() {
        JobSkills.provider = JobSystem::slot;
        JobSkills.header = JobSystem::header;
        // 2026-11-16 위르드식 다리: 칠한 직업 빛으로 부른 예전 파티클 (색 먼지 불티 · 땅 고리 · 터짐) → 묶음 그림 · 바닐라 겹
        mmorpg.fabric.skill.SkillFx.painted = PhantomFx::oldFx;
        mmorpg.fabric.rune.RuneKit.painted = PhantomFx::runeFx; // 2026-11-16 공용 룬 그림 (반짝임 · 빛살 · 충격 고리 · 금 · 섬광 · 문양) 의 위르드식 다리
        JobTraits.init();
        JobRecast.init(); // 0.51.0 다시 쓰기 (리븐 R · 아트록스 Q)
        ElementSystem.init(); // 2026-11-07 원소 반응 (직업 · 룬의 원소 스킬)
        // 2026-12-05 스탯 역할 5판: 직업 줄의 성장 곡선 (core StatRoles.growth — 매지션 · 궁수 후반 지향 · 2026-12-18 6판 전사 0.97 → 0.95 · 워록 · 다크 나이트는 제 표) —
        // 나가는 피해 모두 (회복은 아님)
        java.util.function.ToDoubleFunction<ServerPlayer> dm = RpgCombat.dealtMult;
        RpgCombat.dealtMult = p -> dm.applyAsDouble(p) * growth(p);
        CommonSkills.init(); // 2026-11-18 축복의 길 — 스탯 트리 공용 스킬 16
        SkillKeys.init(); // 2026-11-18 축복의 길 — 스킬 키 여섯 (직업 5 + 공용 1)
        SwordsmanSkills.register();
        SpellbladeSkills.register();
        WarriorSkills.register(); // 0.28.0
        MageSkills.register();
        PhantomArcherSkills.register(); // 2026-11-15 팬텀 아처 (궁수 리메이크)
        AssassinSkills.register(); // 0.29.0
        LancerSkills.register();
        ReaperSkills.register();
        PaladinSkills.register(); // 0.30.0
        PriestSkills.register();
        GuardianSkills.register();
        SwordmasterSkills.register(); // 0.51.0 2차 직업 (검사 각성 · 반전)
        BloodknightSkills.register();
        GiantslayerSkills.register(); // 2026-11-28 전사 각성 자이언트 슬레이어 (워로드 자리 — 사용자 "전사 각성과 수호기사 각성을 추가할거임")
        FrostraiderSkills.register(); // 2026-11-07 재설계안 3판 — 전사 반전 프로스트 레이더 (글래디에이터 대신 · 0.51.0 재설계안 2판의 글래디에이터는 라이칸 대신)
        ArcanebladeSkills.register(); // 0.51.0 2차 직업 (마검사 각성 — 아케인 블레이드)
        ElementalbladeSkills.register(); // 2026-11-07 마검사 반전 엘리멘탈 블레이드 (소드 콜러 대신 — 원소 반응)
        ArcmageSkills.register(); // 0.51.0 2차 직업 (매지션 각성 · 반전)
        NecromancerSkills.register();
        ArsenalKingSkills.register(); // 2026-11-15 궁수 (팬텀 아처) 2차 각성 — 아스널 킹 (옛 스나이퍼 대신)
        BladeRangerSkills.register(); // 2026-11-15 궁수 (팬텀 아처) 2차 반전 — 블레이드 레인저 (옛 배틀 아처 대신)
        TricksterSkills.register(); // 0.51.0 암살자 2차 — 트릭스터
        PierrotSkills.register(); // 0.51.0 암살자 2차 — 피에로 (재설계안 2판 — 블레이드 댄서 대신 광대 소환물 탱커 → 2026-11-28 소환수 딜러)
        StormlancerSkills.register(); // 0.51.0 창술사 2차 — 스톰 랜서 (2026-11-06)
        DragoonSkills.register(); // 0.51.0 창술사 2차 — 드라군 (거리 · 연타 찌르기를 뒤집어 높이 · 내리꽂는 단타)
        SoulreaperSkills.register(); // 0.51.0 사신 2차 — 소울 리퍼 (2026-11-06)
        ExecutionerSkills.register(); // 0.51.0 사신 2차 — 엑시큐셔너 (많이 거두는 흡혈을 뒤집어 하나를 끝내는 처형)
        ThunderlordSkills.register(); // 0.51.0 성기사 2차 — 썬더로드 (2026-11-06)
        TyrantSkills.register(); // 0.51.0 성기사 2차 — 타이런트 (아군을 지키는 광역 제어를 뒤집어 적의 힘을 빼앗아 홀로 커짐)
        SaintSkills.register(); // 0.51.0 사제 2차 — 세인트 (2026-11-06)
        WarlockSkills.register(); // 0.51.0 사제 2차 — 워록 (아군에게 체력을 주는 힐러를 뒤집어 팀의 체력을 빼앗아 쓰는 딜러)
        WardenSkills.register(); // 2026-11-28 수호기사 각성 이그드라실 워든 (피닉스 가드 자리)
        SpiritistSkills.register(); // 2027-01-02 마력 1차 정령술사 (동물 정령 다섯을 불러 싸움)
        ElementalistSkills.register(); // 2027-01-02 정령술사 2차 각성 — 엘리멘탈리스트 (더 큰 정령 · 공명)
        SpiritbrawlerSkills.register(); // 2027-01-02 정령술사 2차 반전 — 스피릿 브롤러 (정령으로 변해 육탄전)
        DarkknightSkills.register(); // 2026-12-26 팔라딘 2차 — 다크 나이트 (명계불 집행관: 체력을 바쳐 낙인을 새기고 쓰러져 가는 적을 처형)
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (Tasks.now() % 5 != 0) return;
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                refresh(sp, false);
                checkAwake(sp);
            }
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            SENT.remove(handler.player.getUUID());
            dropHidden(handler.player);
            carryUpgrades(handler.player);
            darkknightHammers(handler.player);
            JobTraits.sendGauge(handler.player, true);
        });
        mmorpg.fabric.RpgLeave.register((handler, server) -> {
            SENT.remove(handler.player.getUUID());
            JobTraits.forget(handler.player.getUUID());
            JobUpgrades.forget(handler.player.getUUID());
            JobRecast.forget(handler.player.getUUID());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> SENT.clear());
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
    }

    /** 직업 스킬 효과를 넣음 (스킬 id — jobs.json) */
    public static void register(String skillId, Impl impl) {
        IMPL.put(skillId, impl);
    }

    /** 효과가 들어간 스킬인지 (시험용) */
    public static boolean implemented(String skillId) {
        return IMPL.containsKey(skillId);
    }

    // ------------------------------------------------------------ 직업 기록

    /** 직업 id (없으면 "") */
    public static String jobOf(ServerPlayer sp) {
        String v = Props.get(sp, PROP);
        return v == null ? "" : v;
    }

    /** 직업 (없으면 null) */
    public static Jobs.Job job(ServerPlayer sp) {
        return sp == null ? null : Jobs.job(jobOf(sp));
    }

    /** 2026-11-28 지운 2차 직업 → 1차 직업 (들어올 때 dropHidden 이 되돌림) — 2026-12-25 피닉스 가드는 수호기사를 거쳐 팔라딘으로 ({@link #REPLACED}) */
    private static final Map<String, String> REMOVED = Map.of("warlord", "warrior", "phoenix", "guardian");

    /**
     * 2026-12-25 숨긴 직업 → 바꿀 직업 (사용자 "수호기사 없애고 팔라딘이라는 직업 넣을건데" · 카드 "팔라딘으로 자동 변경"): 수호기사 → 팔라딘 · 이그드라실 워든 → 썬더로드 (같은
     * 길의 각성). 들어올 때 {@link #dropHidden} 이 바꾸고 스탯을 돌려주며 ({@link mmorpg.fabric.RpgPlayers#reset}) 가방 · 엔더 상자의 방패를 같은 컨셉 · 레벨의 망치로
     * ({@link mmorpg.fabric.gear.WeaponConvert#retype} — 같이 쓰는 창고는 다른 캐릭터 몫이라 그대로). 다크 나이트는 팔라딘의 반전 2차로 그대로 (2026-12-25 일식 기사 —
     * 망치: {@link #darkknightHammers})
     */
    private static final Map<String, String> REPLACED = Map.of("guardian", "paladin", "yggwarden", "thunderlord");

    /** 숨긴 직업이 바뀔 직업 (없으면 id 그대로 — 캐릭터 고르기 화면이 들어가기 전에도 새 직업으로 보여 줌) */
    public static String replacement(String id) {
        if (id == null || id.isEmpty()) return id;
        String cur = Jobs.job(id) == null && REMOVED.containsKey(id) ? REMOVED.get(id) : id;
        String to = REPLACED.get(cur);
        if (to != null && Jobs.job(to) != null && !Jobs.hidden(to)) cur = to;
        return Jobs.job(cur) == null ? id : cur;
    }

    /** 시험: 저장된 직업 id 를 그대로 씀 (지운 직업이 남은 사람 — dropHidden) */
    public static void testSetRaw(ServerPlayer sp, String id) {
        Props.set(sp, PROP, id);
    }

    /**
     * 2026-11-14 숨긴 직업 (jobs.json hidden — 사용자 "직업을 줄이자" · "둘 다 숨김") 이면 들어올 때 바꿈: 숨긴 2차 직업이고 1차 직업은 그대로면 1차로
     * (워로드 → 전사 · 피닉스 가드 → 수호기사), 1차 직업이 숨겨졌으면 직업 없음 (첫 전직처럼 무료로 다시 고름). 바꿨으면 true
     */
    public static boolean dropHidden(ServerPlayer sp) {
        // 2026-11-28 지운 2차 직업 (워로드 · 피닉스 가드 — 그 자리에 새 각성 자이언트 슬레이어 · 이그드라실 워든) 이 남아 있으면 1차로 (모르는 직업은 비움)
        String raw = jobOf(sp);
        if (!raw.isEmpty() && Jobs.job(raw) == null) {
            String base = REMOVED.get(raw);
            Jobs.Job b = base == null ? null : Jobs.job(base);
            setJob(sp, b == null ? null : b.id());
            if (b == null || !REPLACED.containsKey(b.id())) {
                Notify.say(sp, "§7예전 직업이 없어져 " + (b != null ? "1차 직업 " + b.name() + " (으)로 되돌렸습니다 — 직업 교관에서 새 2차 직업을 고를 수 있습니다."
                        : "직업을 비웠습니다 — 직업 교관에서 다시 고르세요 (무료)."));
                return true;
            }
            // 2026-12-25 피닉스 가드 → 수호기사 → 아래에서 팔라딘 (스탯 · 방패까지)
        }
        Jobs.Job had = job(sp);
        if (had == null || !Jobs.hidden(had.id())) return false;
        String to = REPLACED.get(had.id());
        Jobs.Job now = to == null ? null : Jobs.job(to);
        if (now != null && !Jobs.hidden(now.id())) {
            // 2026-12-25 수호기사 → 팔라딘 (이그드라실 워든 → 썬더로드): 직업을 바꾸고 스탯을 돌려주고 방패를 망치로
            setJob(sp, now.id());
            int points = mmorpg.fabric.RpgPlayers.reset(sp);
            int hammers = mmorpg.fabric.gear.WeaponConvert.retype(sp, "shield", "hammer");
            Notify.say(sp, "§6[직업] §f" + had.display() + " 이(가) §e" + now.display() + " §f(으)로 바뀌었습니다. §7전사처럼 망치로 싸우는 근접 브루저입니다.");
            Notify.say(sp, "§7찍은 스탯 " + points + "포인트를 돌려받았습니다 (무료) — 힘 위주로 다시 찍으세요."
                    + (hammers > 0 ? " 방패 " + hammers + "개는 같은 컨셉 · 레벨의 망치로 바뀌었습니다 (부옵션 · 강화 그대로)." : ""));
            return true;
        }
        Jobs.Job base = Jobs.baseOf(had);
        boolean keepBase = had.advanced() && base != null && !Jobs.hidden(base.id());
        setJob(sp, keepBase ? base.id() : null);
        Notify.say(sp, "§7" + had.display() + " 은(는) 준비 중이라 " + (keepBase ? "1차 직업 " + base.name() + " (으)로 되돌렸습니다."
                : "직업을 비웠습니다 — 직업 교관에서 다시 고르세요 (무료)."));
        return true;
    }

    /**
     * 2026-12-25 수호기사 줄의 직업 스킬 강화 단계 → 팔라딘 줄 (다크 나이트의 1차가 팔라딘이 되어 2차 스킬의 기록 칸이 팔라딘 스킬 id 로 바뀜 · 수호기사에서 바뀐 사람):
     * 팔라딘 줄 (팔라딘 · 썬더로드 · 다크 나이트) 인 사람만, 높은 쪽 (여러 번 들어와도 같음). 옮긴 칸 수
     */
    public static int carryUpgrades(ServerPlayer sp) {
        Jobs.Job b = Jobs.baseOf(job(sp));
        if (b == null || !"paladin".equals(b.id())) return 0;
        int n = JobUpgrades.carry(sp, "guardian", "paladin");
        if (n > 0) Notify.say(sp, "§7직업 스킬 강화 " + n + "칸을 수호기사 기록에서 이어받았습니다.");
        return n;
    }

    /** 2026-12-25 다크 나이트가 망치를 쓰게 됨 (일식 기사 — 사용자 카드 "망치"): 한 번 바꿨는지 */
    static final String DK_HAMMER = "rpg_dk_hammer";

    /**
     * 2026-12-25 다크 나이트 (일식 기사 — 무기가 방패에서 망치로): 들어올 때 한 번, 가방 · 엔더 상자의 방패를 같은 컨셉 · 레벨의 망치로 (부옵션 · 강화 그대로 — 같이 쓰는 창고는
     * 다른 캐릭터 몫이라 그대로). 바꾼 수 (이미 바꿨거나 다크 나이트가 아니면 0)
     */
    public static int darkknightHammers(ServerPlayer sp) {
        Jobs.Job j = job(sp);
        if (j == null || !"darkknight".equals(j.id()) || "1".equals(Props.get(sp, DK_HAMMER))) return 0;
        Props.set(sp, DK_HAMMER, "1");
        int n = mmorpg.fabric.gear.WeaponConvert.retype(sp, "shield", "hammer");
        Notify.say(sp, "§6[직업] §f다크 나이트가 §e일식 기사§f로 바뀌었습니다 — 망치를 들고 체력을 바쳐 검은 태양을 키웁니다."
                + (n > 0 ? " §7방패 " + n + "개는 같은 컨셉 · 레벨의 망치로 바뀌었습니다 (부옵션 · 강화 그대로)." : ""));
        return n;
    }

    /** 직업을 바꿈 (null · 빈 id = 없앰): 자원 · 태세 · 각인 · 직업 스킬 재사용 대기를 지우고 칸을 다시 보냄. 값 · 연출은 JobTrainer */
    public static void setJob(ServerPlayer sp, String id) {
        Jobs.Job j = Jobs.job(id);
        Props.set(sp, PROP, j == null ? null : j.id());
        JobTraits.reset(sp);
        JobSkills.resetCooldowns(sp);
        JobRecast.clear(sp); // 0.51.0 다시 쓰기 창
        refresh(sp, true);
    }

    // ------------------------------------------------------------ 마검사 「마력 검술」 (RpgCombat)

    /** 요구 스탯을 따질 때의 찍은 스탯 (마검사 · 칼: 힘 = 힘 + 마력) — 다른 직업 · 무기는 base 그대로 */
    public static Map<String, Double> reqStats(ServerPlayer sp, Weapon w, Map<String, Double> base) {
        Jobs.Job j = job(sp);
        return j == null || w == null ? base : Jobs.reqStats(j, w.type(), base);
    }

    /** 무기 피해 배율을 셀 때의 스탯 (마검사 · 칼: 힘 = 힘 + 마력 × 0.5) — 다른 직업 · 무기는 eff 그대로 */
    public static Map<String, Double> damageStats(ServerPlayer sp, Weapon w, Map<String, Double> eff) {
        Jobs.Job j = job(sp);
        return j == null || w == null ? eff : Jobs.damageStats(j, w.type(), eff);
    }

    // ------------------------------------------------------------ 위력 · 칸

    /** 직업 위력 P (지속 보정 전 — 유효 스탯 · 최고 레벨) */
    public static double power(ServerPlayer sp, Jobs.Job j) {
        // 2026-12-28 공격력 · 마력 바탕 (core SkillBase — 사용자 "공격력•마력 기준으로 하자"): 장착한 무기의 공격력 · 마력 (스탯 트리 % 전) × 직업 맞춤 값.
        // 무기가 없거나 요구 조건이 모자라면 예전 위력 (직업 계수 스탯)
        if (mmorpg.core.SkillBase.enabled() && mmorpg.core.SkillBase.damage() && j != null) { // 0.51.9: 피해는 예전 위력
            double base = mmorpg.fabric.CombatPowers.skillBase(sp);
            if (base > 0) return base * mmorpg.core.SkillBase.job(j.id());
        }
        return legacyPower(sp, j);
    }

    /** 예전 직업 위력 (직업 계수 스탯 × 직업 몫 — 2026-12-24 직업 6 : 룬 4, core SkillShare.JOB). 회복 · 보호막은 최대 체력 비례라 그대로 */
    /** 0.51.9 설명의 직업 맞춤 값 (그 사람의 예전 위력 ÷ 지금 바탕 — RuneCast.tipK 와 같음), 바탕이 없으면 NaN */
    public static double tipK(ServerPlayer sp, Jobs.Job j) {
        double base = mmorpg.fabric.CombatPowers.skillBase(sp);
        if (j == null || !(base > 0)) return Double.NaN;
        if (mmorpg.core.SkillBase.damage()) return mmorpg.core.SkillBase.job(j.id());
        return legacyPower(sp, j) / base;
    }

    public static double legacyPower(ServerPlayer sp, Jobs.Job j) {
        return basePower(sp, j) * mmorpg.core.SkillShare.JOB;
    }

    /** 직업 몫 배율 없는 위력 (무기 특수 능력 — 직업 스킬이 아님) */
    public static double basePower(ServerPlayer sp, Jobs.Job j) {
        // 2026-12-05 스탯 역할 2판 (core StatRoles): 직업 계수 스탯 (탱커 체력 · 힐러 · 마법 마력 · 나머지 힘 — 든 무기는 쓰지 않음)
        // 2026-12-23 완드 · 홀의 마력 (무기 주 능력치) 은 빼고 — 검 공격력이 직업 스킬에 안 들어가는 것과 같게 (RpgStats.skillStats)
        return Jobs.power(j, RpgStats.skillStats(sp), RpgCombat.weaponOf(sp.getMainHandItem()));
    }

    /** 재사용 대기 틱 = 초 × 20 × 스탯 트리 재사용 대기 (무기 스킬 · 룬과 같음) */
    public static int cooldownTicks(ServerPlayer sp, Jobs.Skill k) {
        return (int) Math.round(k.cd() * 20 * mmorpg.fabric.stattree.StatTrees.cdMult(sp));
    }

    /**
     * 칸의 잠김 사유 ("" = 쓸 수 있음): 해금 레벨 ("15렙") → 기억 ("기억 2" — 2026-12-21) → 마을 ("마을" — 2026-12-23).
     * 2026-12-23 사용자 "직업 스킬이 무기를 들고 있어야 발동할 수 있는게 아니라 무기를 안들고 있어도 되게": 든 무기 · 그 요구 스탯은 보지 않음 (위력은 예전부터 무기와
     * 상관없음 — {@link #power}) · "마을에서는 직업스킬만 안나가게" (룬 · 평타는 그대로 — {@link mmorpg.fabric.field.FieldWorld#inTown})
     */
    public static String lockOf(ServerPlayer sp, Jobs.Job j, Jobs.Skill k) {
        int need = Jobs.unlockLevel(k.slot());
        if (RpgCombat.reqLevelOf(sp) < need) return need + "렙";
        // 2026-12-21 기억의 조각 (메인 이야기 — 칸 i 는 기억 i + 1 까지)
        if (!mmorpg.fabric.quest.Memories.has(sp, k.slot())) return "기억 " + (k.slot() + 1);
        // 2026-12-27 사용자 "무기를 들어야 직업 스킬이 사용되게 다시 수정하고": 장착한 무기 (모드 없는 클라이언트 — 핫바 9번 칸) 를 든 때만
        if (!armed(sp)) return WEAPON;
        if (townLocked(sp)) return TOWN;
        return "";
    }

    /** 마을 안 잠김 사유 */
    public static final String TOWN = "마을";
    /** 2026-12-27 무기를 들지 않음 (잠깐 막힘 — 칸은 깨어 있음) */
    public static final String WEAPON = "무기";

    /**
     * 2026-12-27 스킬을 쓸 수 있게 무기를 들었는지: 손에 RPG 무기 · 장착한 무기 칸 (모드 없는 클라이언트 · 생존 · 모험 — 핫바 9번 칸, gear.Equipment — 직업 무기만
     * 장착됨). 무기 없이 Shift 두 번은 탈것 (SkillKeys.onInput)
     */
    public static boolean armed(ServerPlayer sp) {
        if (sp == null) return false;
        if (!(sp.getMainHandItem().getItem() instanceof mmorpg.fabric.RpgWeaponItem)) return false;
        return mmorpg.fabric.gear.Equipment.holdingEquipped(sp);
    }

    /**
     * 2026-12-24 직업 스킬이 하나씩 깨어남 (사용자 "직업 스킬 직업으로 전직하자 마자 다 세팅하지 않고 하나씩 풀릴때 마다 직업 스킬 하나씩 추가하기"): 레벨 · 기억으로
     * 잠긴 칸은 칸에 보이지 않고 (VanillaHud — 마을 잠김은 잠깐이라 그대로 흐리게), 새로 열리면 큰 글자 · 소리 · 채팅. 깨어 있는 칸 수를 사람마다 (직업:수) — 처음
     * 본 값 · 직업을 바꾼 값은 알리지 않음
     */
    private static final java.util.Map<java.util.UUID, String> AWAKE = new java.util.concurrent.ConcurrentHashMap<>();

    /** 이 칸이 깨어 있는지 (쓸 수 있음 · 마을이라 잠깐 막힘) */
    public static boolean awake(ServerPlayer sp, JobSkills.Skill s) {
        if (s == null) return false;
        String lock = s.lock(sp);
        return lock == null || lock.isEmpty() || TOWN.equals(lock) || WEAPON.equals(lock);
    }

    static void checkAwake(ServerPlayer sp) {
        Jobs.Job j = job(sp);
        if (j == null) {
            AWAKE.remove(sp.getUUID());
            return;
        }
        int n = 0;
        JobSkills.Skill newest = null;
        int key = -1;
        for (int i = 0; i < JobSkills.SIZE; i++) {
            JobSkills.Skill s = JobSkills.skill(sp, i);
            if (!awake(sp, s)) continue;
            n++;
            newest = s;
            key = i;
        }
        String now = j.id() + ":" + n;
        String before = AWAKE.put(sp.getUUID(), now);
        if (before == null || before.equals(now) || !before.startsWith(j.id() + ":")) return;
        int was;
        try {
            was = Integer.parseInt(before.substring(before.indexOf(':') + 1));
        } catch (NumberFormatException e) {
            return;
        }
        if (n <= was || newest == null) return;
        Notify.title(sp, "§6§l새 직업 스킬", "§f「" + newest.name() + "」 이 깨어났습니다");
        Notify.sound(sp, net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP, 0.8F, 1.3F);
        Notify.say(sp, "§6[직업] §f새 스킬 §e「" + newest.name() + "」 §f— §7Shift + " + JobTrainer.KEYS.charAt(Math.max(0, Math.min(JobTrainer.KEYS.length() - 1, key))));
    }

    /** 마을 안이라도 허수아비 곁 (이 거리 안 — 훈련장 · 내가 세운 허수아비) 에서는 직업 스킬을 씀 */
    static final double DUMMY_NEAR = 16;
    /** 마을 잠김을 본 틱 · 그 값 (HUD 가 칸마다 묻는 것 — 한 틱에 한 번만 셈) */
    private static final java.util.Map<java.util.UUID, long[]> TOWN_CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    /** 마을 안이라 직업 스킬이 막히는지 (허수아비 곁은 빼고) */
    public static boolean townLocked(ServerPlayer sp) {
        if (sp == null || sp.level().getServer() == null) return false;
        long now = sp.level().getServer().getTickCount();
        long[] c = TOWN_CACHE.get(sp.getUUID());
        if (c != null && c[0] == now) return c[1] != 0;
        boolean locked = mmorpg.fabric.field.FieldWorld.inTown(sp) && sp.level().getEntitiesOfClass(mmorpg.fabric.npc.TrainingDummy.class,
                sp.getBoundingBox().inflate(DUMMY_NEAR)).isEmpty();
        TOWN_CACHE.put(sp.getUUID(), new long[] {now, locked ? 1 : 0});
        return locked;
    }

    /**
     * 2026-12-23 직업 무기만 (사용자 "해당하는 직업이 아니면 해당 무기를 못 장착하고 평타를 때릴려고 하면 해당하는 무기가 아닙니다"): 직업이 없으면 (전직 전) 모든 무기,
     * 있으면 그 직업 (2차는 1차 무기 포함) 의 무기 종류만
     */
    public static boolean weaponAllowed(ServerPlayer sp, Weapon w) {
        if (w == null) return true;
        Jobs.Job j = job(sp);
        return j == null || j.weapons().isEmpty() || j.usesWeapon(w.type());
    }

    /** 직업 무기가 아닐 때 알림 ("해당하는 무기가 아닙니다 (검사 — 칼)") */
    public static String wrongWeaponText(ServerPlayer sp) {
        Jobs.Job j = job(sp);
        return "§c해당하는 무기가 아닙니다" + (j == null ? "" : " §7(" + j.name() + " — " + j.weaponText() + ")");
    }


    /**
     * 칸 그림: 0.27.0 부터 비움 — 직업 스킬은 룬 그림이 아니라 클라이언트가 스킬 id 로 그리는 메이플식 스킬 아이콘 (GUI 그림 job_skill/&lt;스킬 id&gt;,
     * tools/job_skill_icons.py)
     */
    static ItemStack icon(Jobs.Job j, int slot) {
        return ItemStack.EMPTY;
    }

    /** 칸 하나 (provider 가 부를 때마다 새로 — 재사용 대기는 그때의 스탯 트리) */
    private record Slot(Jobs.Job job, Jobs.Skill k, Impl impl, int cd) implements JobSkills.Skill {
        @Override
        public String id() {
            return k.id();
        }

        @Override
        public String name() {
            return k.name();
        }

        @Override
        public ItemStack icon() {
            return JobSystem.icon(job, k.slot());
        }

        @Override
        public int cooldown() {
            return cd;
        }

        @Override
        public String lock(ServerPlayer sp) {
            return lockOf(sp, job, k);
        }

        @Override
        public int up(ServerPlayer sp) {
            return JobUpgrades.level(sp, k.id());
        }

        @Override
        public boolean cast(ServerPlayer sp) {
            String lock = lockOf(sp, job, k);
            if (!lock.isEmpty()) {
                Notify.notify(sp, "§c" + k.name() + " §7— " + JobSkills.lockText(lock), 30);
                return false;
            }
            // 0.50.0 피해 배율 (Jobs.damageScale — 룬 0.49.0 과 같은 유틸 값 · 시간 보정 × 직업 맞춤: 직업의 초당 피해는 그대로, 유틸이 무거운 스킬은 덜)
            // 0.28.0 매지션 「주문 연쇄」: 4초 안에 다른 직업 스킬이면 위력 × (1 + 연쇄 × 12%)
            int chain = JobTraitsMore.chainNext(sp, job, k);
            // 0.29.0 창술사 「창끝」: 앞으로 움직이며 창 평타를 맞히면 5초 안의 다음 직업 스킬 위력 × (1 + 10%)
            double boost = JobTraits3.castMult(sp, job);
            // 0.30.0 사제 「신앙」: 공격 직업 스킬 (성가 · 새벽의 종) 은 신앙 하나당 위력 × (1 + 10%) — 나가면 모두 씀
            double faith = JobTraits4.castMult(sp, job, k);
            int faithN = JobTraits4.faith(sp);
            // 0.31.0 직업 스킬 강화: 위력 × (1 + 0.1 × 단계) — 모든 타격 (회복 · 보호막 · 태세 값은 JobUpgrades.num 으로 읽는 곳에서)
            int up = JobUpgrades.level(sp, k.id());
            // 0.51.0 블러드 나이트 「피의 갈증」: 체력을 바칠 수 있으면 위력 × (1 + 10%) — 바치는 것은 나간 뒤
            double blood = JobTraits5.castMult(sp, job, k);
            // 2026-12-23 워록 리메이크: 「생명 착취」 (아군 체력을 빼앗는 몫) 는 없어짐 — 체력 소모는 스킬마다 (JobTraits14.payBlood)
            double P = power(sp, job) * Jobs.damageScale(k) * JobTraitsMore.chainMult(job, chain) * boost * faith * Jobs.upMult(up) * blood;
            NOTES.remove(sp.getUUID());
            JobTraits3.beforeCast(sp, job, k); // 0.29.0 암영 중 직업 스킬: 첫 타 강화를 걸어 둠 (나가면 은신이 풀림)
            JobTraits5.beforeCast(sp, job, k); // 0.51.0 소드마스터: 투지 8 이면 이 스킬이 치명
            int move0 = JobMove.gen(sp);
            // 2026-11-07 원소 스킬 (jobs.json elem): 쓰는 동안 (later 로 이어지는 타격까지) 맞은 적에 원소를 묻힘 — 반응 위력의 바탕 = 직업 위력
            Object elem = ElementSystem.enter(Jobs.element(k), power(sp, job), true);
            // 2026-12-03 파티 기여도: 이 스킬 (later 로 이어지는 것까지) 이 주는 회복 · 보호막 · 버프는 이 사람의 것 (그림의 주인 owner 는 그대로)
            int prevActor = Tasks.actor(sp.getId());
            boolean ok;
            try {
                ok = impl.cast(sp, job, k, P);
            } finally {
                Tasks.actor(prevActor);
                ElementSystem.leave(elem);
            }
            // 0.50.0 새 스킬이 나가면 앞 스킬의 몸 움직임 (JobMove) 은 그만 — 새 스킬이 제 움직임을 시작했으면 이미 바뀜 (순간 이동 · 돌진이 끌려 돌아가지 않게)
            if (ok && JobMove.gen(sp) == move0) JobMove.cancel(sp);
            JobTraits3.afterCast(sp, job, k, ok);
            String advNote = JobTraits5.afterCast(sp, job, k, ok); // 0.51.0 치명 → 투지를 씀 · 피의 갈증 → 체력을 바침
            String note = NOTES.remove(sp.getUUID());
            if (advNote != null) note = note == null ? advNote : advNote + " §8· " + note;
            String stageMotion = JobRecast.takeMotion(sp); // 0.51.0 다시 쓰기의 단계 동작 (없으면 스킬 id 동작)
            if (ok) {
                mmorpg.fabric.motion.MotionSystem.skill(sp, stageMotion != null ? stageMotion : k.id()); // 0.38.0 직업 스킬 동작 (MOTION.skills)
                JobTraitsMore.chainCommit(sp, job, k, chain);
                if (boost > 1) JobTraits3.castCommit(sp, job);
                JobTraits4.castCommit(sp, job, k);
                // 2026-12-24 사용자 "직업 스킬 사용하면 체력 핫바 위에 () 치고 위력 몇이라고 써져 있는데 이거 없애" · "스킬 이름하고 쿨타임만 뜨게 하자":
                // 직업 이름 · 위력 · 연쇄 · 창끝 · 신앙 · 덧붙는 말 없이 스킬 이름 (강화 단계) · 재사용 대기 (초)
                int cdT = cooldownTicks(sp, k);
                String cdText = cdT > 0 ? " §8· §7재사용 §f" + Js.str(Math.round(cdT / 2.0) / 10.0) + "초" : "";
                Notify.notify(sp, "§b" + k.name() + (up > 0 ? " §6+" + up : "") + cdText, 24);
            }
            return ok;
        }
    }

    /** JobSkills.provider: 직업 (스킬이 들어간 직업만) 의 칸 i 스킬 — 잠김이어도 칸에는 보임 (누르면 사유) */
    static JobSkills.Skill slot(ServerPlayer sp, int i) {
        Jobs.Job j = job(sp);
        if (j == null || !j.ready()) return null;
        Jobs.Skill k = j.skill(i);
        if (k == null || k.id().isEmpty()) return null;
        Impl impl = IMPL.get(k.id());
        if (impl == null) return null;
        return new Slot(j, k, impl, cooldownTicks(sp, k));
    }

    /** JobSkills.header: 칸 위 직업 이름 · 색 */
    static JobSkills.Header header(ServerPlayer sp) {
        Jobs.Job j = job(sp);
        return j == null ? null : new JobSkills.Header(j.id(), j.display(), Jobs.rgb(j.color()[0]), Jobs.rgb(j.color()[1])); // 직업 이름 (2차 직업도 — 이명은 2026-11-05 지움)
    }

    /** 칸이 바뀌었으면 (또는 force) 클라이언트에 다시 보냄 */
    public static void refresh(ServerPlayer sp, boolean force) {
        if (sp == null || sp.isRemoved()) return;
        String sig = signature(sp);
        if (!force && sig.equals(SENT.get(sp.getUUID()))) return;
        SENT.put(sp.getUUID(), sig);
        JobSkills.send(sp);
        JobTraits.sendGauge(sp, force);
    }

    private static String signature(ServerPlayer sp) {
        StringBuilder b = new StringBuilder(jobOf(sp));
        for (int i = 0; i < JobSkills.SIZE; i++) {
            JobSkills.Skill s = JobSkills.skill(sp, i);
            b.append('|');
            if (s != null) b.append(s.id()).append(':').append(s.lock(sp)).append('+').append(s.up(sp)); // 0.31.0 강화 단계 (칸 배지)
        }
        // 2026-11-18 스킬 키 여섯 · 끼운 공용 스킬 (바뀌면 모드 HUD 칸을 다시)
        b.append('#').append(String.join(",", SkillKeys.binds(sp))).append('#').append(CommonSkills.equipped(sp));
        return b.toString();
    }

    // ------------------------------------------------------------ 명령어 (/job · /직업)

    static boolean admin(CommandSourceStack s) {
        return s.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    /**
     * /job — 내 직업 · 칸 (잠김 · 위력), 운영자: /job set &lt;직업&gt; [대상] (값 없이 — 시험 · 관리), /job clear [대상], /job menu (전직 창 — 직업 교관 없이)
     */
    static void register(CommandDispatcher<CommandSourceStack> d) {
        for (String name : List.of("job", "직업")) {
            LiteralArgumentBuilder<CommandSourceStack> set = Commands.literal("set").requires(JobSystem::admin);
            List<Jobs.Job> jobs = new java.util.ArrayList<>(Jobs.all());
            jobs.addAll(Jobs.allAdvanced()); // 0.51.0 2차 직업 (운영자 /job set swordmaster — 2차 전직 조건 없이)
            for (Jobs.Job j : jobs) {
                for (String word : List.of(j.id(), j.name().replace(' ', '_'))) {
                    set.then(Commands.literal(word).executes(c -> setCmd(c, List.of(c.getSource().getPlayerOrException()), j))
                            .then(Commands.argument("targets", EntityArgument.players()).executes(c -> setCmd(c, EntityArgument.getPlayers(c, "targets"), j))));
                }
            }
            d.register(Commands.literal(name)
                    .executes(c -> info(c.getSource().getPlayerOrException()))
                    .then(set)
                    .then(Commands.literal("clear").requires(JobSystem::admin)
                            .executes(c -> setCmd(c, List.of(c.getSource().getPlayerOrException()), null))
                            .then(Commands.argument("targets", EntityArgument.players()).executes(c -> setCmd(c, EntityArgument.getPlayers(c, "targets"), null))))
                    .then(Commands.literal("menu").requires(JobSystem::admin).executes(c -> {
                        JobTrainer.open(c.getSource().getPlayerOrException(), null);
                        return 1;
                    }))
                    .then(JobUpgrades.command())); // 0.31.0 직업 스킬 강화 (/job up)
        }
    }

    private static int setCmd(CommandContext<CommandSourceStack> c, Collection<ServerPlayer> targets, Jobs.Job j) throws CommandSyntaxException {
        for (ServerPlayer sp : targets) {
            setJob(sp, j == null ? null : j.id());
            Notify.say(sp, j == null ? "§7직업을 지웠습니다." : "§f직업: §b" + j.display() + " §7(" + j.weaponText() + " · " + j.statText() + ")");
        }
        String what = j == null ? "직업 없음" : j.display();
        c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal(targets.size() + "명 → " + what), true);
        return targets.size();
    }

    /** /job: 내 직업 · 칸 다섯 (해금 레벨 · 잠김 · 위력) */
    private static int info(ServerPlayer sp) {
        Jobs.Job j = job(sp);
        if (j == null) {
            Notify.say(sp, "§7직업이 없습니다. §f" + Jobs.changeLevel() + "렙§7부터 마을의 §b직업 교관§7에게서 직업을 고를 수 있습니다.");
            return 1;
        }
        double P = power(sp, j);
        Notify.say(sp, "§f직업 §b" + j.display() + " §7— " + j.role() + " · 무기 " + j.weaponText() + " · 적용 스탯 " + j.statText() + " · 위력 P §f"
                + String.format(Locale.ROOT, "%.1f", P));
        for (int i = 0; i < JobSkills.SIZE; i++) {
            Jobs.Skill k = j.skill(i);
            if (k == null) continue;
            String lock = lockOf(sp, j, k);
            String key = "⇧" + "RZVBY".charAt(i);
            int up = JobUpgrades.level(sp, k.id());
            Notify.say(sp, " §e" + key + " §f" + Jobs.skillLine(k) + (up > 0 ? " §6+" + up : "") + (lock.isEmpty() ? " §a준비" : " §c잠김 (" + JobSkills.lockText(lock) + ")"));
        }
        return 1;
    }
}
