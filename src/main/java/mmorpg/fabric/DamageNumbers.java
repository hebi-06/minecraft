package mmorpg.fabric;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import mmorpg.core.Js;
import mmorpg.core.Rules;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import com.mojang.math.Transformation;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 피해 숫자 (fx.js showDamageText): 맞은 대상 머리 위에 숫자가 떠올라 0.9초 뒤 사라짐.
 * 2026-11-11 지침 (사용자 "딜이 얼마나 들어갔는지 흰색 또는 노랑색(치명타), 속성 딜은 각 속성에 맞는 색으로 표현 치명타시 찐한색으로"): 플레이어가 준 피해의 숫자 색은
 * {@link #ruleColor} 하나 — 무속성 흰색 · 치명타 노랑, 원소 피해 (그 타의 원소 맥락 — ElementSystem) 는 원소 색 · 치명타는 짙은 원소 색. 모양 (Style) 은 크기 ·
 * 앞뒤 글자 (반응 이름 · "!") 만 씀 (예전 스킬마다 색 · 직업 그라데이션 · 무지개는 뺌). 회복 (초록 +) · 내가 받은 피해 (빨강 −) · 상태 글자는 그대로.
 * 자바는 글자 표시 엔티티 (text_display) — 늘 카메라를 보고 (billboard), 밤에도 밝게, 그림자 있는 글자.
 * 18틱 동안 처음 5틱은 빠르게 (0.09칸/틱), 그 뒤 천천히 (0.025) 오름. 한 번에 30개까지 (애드온과 같음).
 * 처음엔 크게 나와 3틱 동안 원래 크기로 줄어듦 (클라이언트 보간). 서버가 꺼질 때 남아 저장된 숫자는 다시 불러오지 않음 (태그 mmorpg_dmg).
 * 2026-11-16 도트 숫자 (사용자 "2번으로 해보자" — 피드백 "스킬을 고퀄 이미지로 하니깐 몹이랑 데미지 피해 표시는 도트여서 괴리감이 든다"): 숫자는 글꼴 rpg:dmg
 * (tools/dmg_font.py — 2 픽셀 굵은 획 · 검은 외곽선 · 위에서 아래로 짙어지는 칠, 글자 색으로 물듦 → 색 규칙 그대로). 굵게 (§l · BOLD) 는 쓰지 않음 (글꼴이 굵음 —
 * 굵게 옮겨 그리면 외곽선이 번짐), 크기는 {@link #NUM_SCALE}.
 */
public final class DamageNumbers {
    private DamageNumbers() {}

    public static final String TAG = "mmorpg_dmg";
    private static final int MAX_TEXTS = 30;
    /** 내 눈앞 글자 (회복) 는 남의 숫자가 많아도 몇 개 더 */
    private static final int SELF_EXTRA = 6;
    /**
     * 2026-12-28 한도는 둘레 LOCAL_R 칸 안에서만 셈 (사용자 "보스 … 눈앞 카운트 숫자 … 싸움 중간부터 안 나옴" — 예전에는 서버 전체 30개라 여러 곳의 싸움 ·
     * 연타 숫자가 서로 막았고 보스 카운트 · 눈앞 글자도 막혔음) · 서버 전체는 GLOBAL_MAX 까지
     */
    private static final double LOCAL_R = 24;
    private static final int GLOBAL_MAX = 240;
    private static final int LIFE = 18;

    /** 숫자 모양 (fx.js TEXT_STYLE) + 글자 크기 (자바: 치명타 · 스킬은 크게) */
    public enum Style {
        NORMAL("§f", "", "", 1.25F),
        CRIT("§6§l", "", "!", 1.6F),
        PLAYER("§c", "-", "", 1.25F),
        SKILL("§b§l", "", "", 1.5F),
        SKILLCRIT("§d§l", "", "!!", 1.75F),
        HEAL("§a§l", "+", "", 1.35F),
        RUNE("§e§l", "", "", 1.5F),
        SPELL("§9§l", "", "", 1.5F),
        SPELLCRIT("§9§l", "", "!!", 1.75F),
        // 0.17.0 무간참역: 영역 베기 (흰 기울임 — 작게, 자주) · 마무리 일섬 (굵은 흰 기울임 !)
        CUT("§f§o", "", "", 1.3F),
        ISSEOM("§f§l§o", "", "!", 2.0F),
        // 0.18.0 대지 가르기: 갈라진 땅 여진 (금빛 — 작게, 자주) · 대검 내려치기 (굵은 금빛 !)
        QUAKE("§6", "", "", 1.4F),
        CLEAVE("§6§l", "", "!", 2.15F),
        // 0.24.0 만년빙하: 거대한 얼음 (얼음빛 굵게) · 빙하 붕괴 (얼음빛 · 흰빛이 글자마다 번갈아 — 굵게 !)
        FROST("§b§l", "", "", 1.5F),
        SHATTER("§b§l", "", "!", 2.1F) {
            @Override
            public String format(String n) {
                return icy(n) + "§b§l!";
            }
        },
        // 2026-11-28 헬헤임의 문: 망자의 손 (흰 — 작게, 자주) · 영혼의 폭풍 (굵게 ! — 2026-11-29 굘 강의 물결 → 망자의 쇄도 → 영혼의 폭풍) — 무속성이라 색은 규칙 (흰 · 노랑)
        HAND("§f", "", "", 1.45F),
        SOULSTORM("§f§l", "", "!", 2.15F),
        // 0.25.0 두 스탯 룬 계열의 마무리 (계열 빛 굵게 ! — 해류 물기둥 · 대해일, 골렘 붕괴, 무투 마지막 일격, 사냥꾼 울부짖음 · 짓밟기, 화산 대분출, 투사 철퇴) ·
        // 화산의 화상 (주황 — 작게, 자주)
        SURGE("§b§l", "", "!", 1.95F),
        RUBBLE("§7§l", "", "!", 1.95F),
        IMPACT("§6§l", "", "!!", 1.95F),
        FERAL("§a§l", "", "!", 1.95F),
        ERUPT("§c§l", "", "!", 2.05F),
        BURN("§6", "", "", 1.3F),
        IRON("§f§l", "", "!", 1.95F),
        // 0.27.0 직업 스킬: 직업 색 두 빛 그라데이션 (글자마다 RGB — Mark.grad, 없으면 흰 굵게), 궁극기 마지막 타는 1.4배 크기 + "!"
        JOB("§f§l", "", "", 1.6F),
        JOB_BIG("§f§l", "", "!", 2.25F),
        // 0.43.0 아티팩트 패시브: 메긴교르드 두 배의 힘 (평타에 더한 몫 — 금빛 굵게 !) · 드라우프니르 금고리 (금빛 · 노랑 번갈아 굵게) · 미미르의 샘 지혜의 일격 (하늘빛 ✦)
        MIGHT("§6§l", "", "!", 1.85F),
        RING("§e§l", "", "", 1.8F) {
            @Override
            public String format(String n) {
                StringBuilder b = new StringBuilder();
                int k = 0;
                for (int i = 0; i < n.length(); i++) {
                    char ch = n.charAt(i);
                    if (Character.isWhitespace(ch)) {
                        b.append(ch);
                        continue;
                    }
                    b.append(k++ % 2 == 0 ? "§6" : "§e").append("§l").append(ch);
                }
                return b + "§6§l◎";
            }
        },
        WISDOM("§b§l", "✦", "", 1.8F),
        // 2026-11-07 원소 반응 (두 원소 색 그라데이션 — 반응 이름 + 숫자, 이름은 rules_more.json ELEMENTS.reactions 와 같게): 증발 · 쇄빙 (즉시 피해 — 크게) ·
        // 과부하 · 열충격 (둘레 폭발) · 용암 (불타는 땅 — 작게, 자주)
        REACT_VAPORIZE("§f§l", "증발 ", "!", 2.05F),
        REACT_SHATTER("§f§l", "쇄빙 ", "!", 2.05F),
        REACT_OVERLOAD("§f§l", "과부하 ", "!", 1.85F),
        REACT_THERMAL("§f§l", "열충격 ", "!", 1.85F),
        REACT_LAVA("§f§l", "용암 ", "", 1.35F);

        final String codes;
        final String before;
        final String after;
        final float scale;

        Style(String codes, String before, String after, float scale) {
            this.codes = codes;
            this.before = before;
            this.after = after;
            this.scale = scale;
        }

        public String format(String n) {
            return codes + before + n + after;
        }
    }

    /** 얼음빛 글자 (글자마다 얼음빛 · 흰빛 번갈아, 굵게 — 빙하 붕괴) */
    public static String icy(String s) {
        StringBuilder b = new StringBuilder();
        int k = 0;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (Character.isWhitespace(ch)) {
                b.append(ch);
                continue;
            }
            b.append(k++ % 2 == 0 ? "§b" : "§f").append("§l").append(ch);
        }
        return b.toString();
    }

    /** 처음 크기 배율 (톡 튀어나옴) */
    private static final float POP = 1.45F;

    /** 2026-11-16 도트 숫자 글꼴 (끄면 바닥 글꼴 굵게 — 예전) */
    public static boolean PIXEL_NUM = true;
    /** 숫자 글꼴 rpg:dmg (tools/dmg_font.py — 칸 높이 12 픽셀 = 12 단위, 바닥 글꼴 숫자 7 단위) */
    static final FontDescription NUM_FONT = new FontDescription.Resource(Mmorpg.rpg("dmg"));
    /**
     * 도트 숫자의 크기 몫: 외곽선 포함 12 단위 × 0.7 ≈ 8.4 단위 — 바닥 글꼴 숫자 (7 + 그림자 1) 와 비슷한 높이 (획 · 외곽선이 굵어 더 잘 읽힘).
     * 0.8 은 1인칭에서 눈앞 숫자가 너무 컸음 (CI 43806604941)
     */
    static final float NUM_SCALE = 0.7F;

    /** 숫자 글자 (도트 숫자면 rpg:dmg — 숫자 · + − . ! , % 밖의 글자는 바닥 글꼴로) */
    static net.minecraft.network.chat.MutableComponent num(String text, int rgb, boolean bold) {
        if (PIXEL_NUM) return Component.literal(text).withStyle(net.minecraft.network.chat.Style.EMPTY.withFont(NUM_FONT).withColor(rgb));
        net.minecraft.network.chat.MutableComponent t = Component.literal(text).withColor(rgb);
        return bold ? t.withStyle(net.minecraft.ChatFormatting.BOLD) : t;
    }

    /** 숫자 크기 (도트 숫자면 NUM_SCALE 몫) */
    static float numScale(float scale) {
        return PIXEL_NUM ? scale * NUM_SCALE : scale;
    }

    // ------------------------------------------------------------ 2026-11-11 숫자 색 규칙

    /** 무속성 · 치명타 (노랑) */
    public static final int WHITE = 0xFFFFFF, YELLOW = 0xFFE03A;

    /** 원소 색 {보통, 치명타 = 짙게} (보통은 rules_more ELEMENTS.list 의 첫 색과 같음 — 머리 위 원소 그림 · 도감의 원소 표) */
    public static int[] elementColors(String el) {
        if (el == null) return null;
        return switch (el) {
            case "fire" -> new int[] {0xFF6B1A, 0xD02A00};
            case "water" -> new int[] {0x2E80FF, 0x0A45C8};
            case "thunder" -> new int[] {0xB861FF, 0x7419D6};
            case "ice" -> new int[] {0x80E6FF, 0x0F9BD6};
            case "rock" -> new int[] {0xCC8F33, 0x8C540A};
            default -> null;
        };
    }

    /** 숫자 색: 원소 (fire · water · thunder · ice · rock — 그 밖 · null 은 무속성) 와 치명타로 */
    public static int ruleColor(boolean crit, String el) {
        int[] c = elementColors(el);
        if (c != null) return crit ? c[1] : c[0];
        return crit ? YELLOW : WHITE;
    }

    /** 치명타 모양 (예전 치명타 숫자 — 표시가 치명타인 타) */
    static boolean critStyle(Style s) {
        return s == Style.CRIT || s == Style.SKILLCRIT || s == Style.SPELLCRIT;
    }

    /** 지금 타의 원소 (직업 · 룬 원소 맥락 — 없으면 null) */
    static String hitElement() {
        mmorpg.fabric.job.ElementSystem.Ctx c = mmorpg.fabric.job.ElementSystem.ctx();
        return c != null && mmorpg.core.Elements.known(c.el()) ? c.el() : null;
    }

    /** 한 색 글자 (앞 표시 mark 는 베드락 서식 그대로, bold = 굵게) */
    public static Component colored(String mark, String text, int rgb, boolean bold) {
        net.minecraft.network.chat.MutableComponent out = Component.empty();
        if (mark != null && !mark.isEmpty()) out.append(Component.literal(BedrockText.toJava(mark)));
        return out.append(num(text, rgb, bold));
    }

    /** 규칙 색 숫자 하나 (모양의 크기 · 앞뒤 글자 · 굵기 — 스킬 모양은 굵게) */
    public static void showColor(LivingEntity victim, double amount, Style style, int rgb, String mark, double lift) {
        if (!Rules.get().obj("CONFIG").truthy("DAMAGE_TEXT")) return;
        if (full(victim.level(), victim.position(), 0)) return;
        if (!(victim.level() instanceof ServerLevel level) || victim.isRemoved()) return;
        Vec3 at = anchor.apply(victim);
        Vec3 head = at != null ? at : victim.getEyePosition();
        RandomSource r = victim.getRandom();
        Vec3 pos = new Vec3(head.x + (r.nextDouble() - 0.5) * 0.7, head.y + 0.3 + lift, head.z + (r.nextDouble() - 0.5) * 0.7);
        spawnText(level, pos, colored(mark, style.before + numberFor(victim, amount) + style.after, rgb, style.codes.contains("§l")), numScale(style.scale), POP);
    }

    /**
     * 숫자를 띄울 자리 (null 이면 눈 높이 — fx.js showDamageText 의 head). 훈련용 허수아비는 머리 위에 기록이 떠 있어서 몸통 높이 (npc.Dummy 가 채움 —
     * 다른 쪽이 더할 때는 앞의 훅을 이어 부름)
     */
    public static java.util.function.Function<LivingEntity, Vec3> anchor = e -> null;

    /** 0.19.0 플레이어가 준 피해가 들어감 (공격자 · 맞은 것 · 실제로 깎인 체력 — 바닐라 피해 · 보스 엔진 모두, 숫자를 띄우기 전) */
    public interface DealtHook {
        void dealt(ServerPlayer attacker, LivingEntity victim, double dealt);
    }

    public static DealtHook dealtHook = (a, v, d) -> {};

    /** 0.20.0 맞은 것의 숫자 앞 표시 (심연의 낙인 — 낙인 찍힌 적은 "◆", 없으면 "") */
    public static java.util.function.Function<LivingEntity, String> victimMark = e -> "";

    private static final class Text {
        final Display.TextDisplay e;
        final double x;
        double y;
        final double z;
        final float scale;
        /** 2026-12-28 눈앞 글자 (보스 카운트 · 상태) — 자리가 모자라면 피해 숫자를 먼저 거둠 */
        boolean priority;
        /** 떠 있는 틱 (LIFE) */
        int life = LIFE;
        int t;

        Text(Display.TextDisplay e, Vec3 p, float scale) {
            this.e = e;
            this.x = p.x;
            this.y = p.y;
            this.z = p.z;
            this.scale = scale;
        }
    }

    /** 크기를 ticks 동안 바꿈 (클라이언트 보간) */
    private static void interp(Text a, int ticks, float scale) {
        a.e.setTransformationInterpolationDelay(0);
        a.e.setTransformationInterpolationDuration(ticks);
        a.e.setTransformation(scaled(scale));
    }

    private static final List<Text> ACTIVE = new ArrayList<>();

    /** 2026-12-28 그 자리 둘레 (LOCAL_R 칸) 에 떠 있는 글자 수가 한도 (MAX_TEXTS + extra) 에 닿았거나 서버 전체가 GLOBAL_MAX 인지 */
    static boolean full(net.minecraft.world.level.Level level, Vec3 at, int extra) {
        if (ACTIVE.size() >= GLOBAL_MAX) return true;
        int n = 0;
        double r2 = LOCAL_R * LOCAL_R;
        for (Text a : ACTIVE) {
            if (a.e.isRemoved() || a.e.level() != level) continue;
            double dx = a.x - at.x;
            double dz = a.z - at.z;
            if (dx * dx + dz * dz <= r2 && ++n >= MAX_TEXTS + extra) return true;
        }
        return false;
    }

    /** 2026-12-28 눈앞 글자 자리 만들기: 차 있으면 둘레 (없으면 서버 전체) 의 가장 오래된 피해 숫자 (눈앞 글자 아님) 하나를 거둠 */
    static void makeRoom(net.minecraft.world.level.Level level, Vec3 at) {
        if (!full(level, at, SELF_EXTRA)) return;
        double r2 = LOCAL_R * LOCAL_R;
        Text oldest = null;
        for (Text a : ACTIVE) {
            if (a.priority || a.e.isRemoved()) continue;
            boolean near = a.e.level() == level && (a.x - at.x) * (a.x - at.x) + (a.z - at.z) * (a.z - at.z) <= r2;
            if (near || ACTIVE.size() >= GLOBAL_MAX) {
                oldest = a;
                break;
            }
        }
        if (oldest != null) {
            oldest.e.discard();
            ACTIVE.remove(oldest);
        }
    }

    static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> tick());
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (Text a : ACTIVE) if (!a.e.isRemoved()) a.e.discard();
            ACTIVE.clear();
        });
        // 꺼지기 전에 남아 저장된 숫자는 다시 불러오지 않음
        ServerEntityEvents.ALLOW_LOAD.register((entity, level, reason, fromDisk) ->
                !(fromDisk && entity instanceof Display.TextDisplay && entity.entityTags().contains(TAG)));
    }

    /** 지금 떠 있는 숫자 수 (시험용) */
    public static int activeCount() {
        return ACTIVE.size();
    }

    /** 2026-12-24 맞은 것 (몬스터 · 보스 · 플레이어) 의 레벨 단위로 (core Units — 1렙 몹은 옛 숫자, 60렙은 ×250) */
    public static String numberFor(net.minecraft.world.entity.Entity victim, double amount) {
        return mmorpg.fabric.UnitLevels.at(victim, () -> number(amount));
    }

    /** 100 미만은 소수 첫째 자리까지 (스탯 1포인트 차이도 보이게), 100 이상은 정수 */
    public static String number(double amount) {
        double v = Math.max(0, amount);
        // 2026-12-23 보이는 단위 (core Units ×250 — 사용자 "공격력 53.2는 좀 아니라고 … 1XXXX" · 카드 "내 체력까지 전부 ×250"): 정수 · 쉼표
        if (mmorpg.core.Units.on()) {
            // 2026-12-24 레벨 단위 (맞은 것의 레벨 — numberFor): 100 아래는 소수 첫째 자리 (1렙 몹 "2.5")
            double s = mmorpg.core.Units.hp(v);
            if ((mmorpg.core.Units.BY_LEVEL || mmorpg.core.Units.FORMAT) && s < 100) return Js.str(Math.max(v > 0 ? 0.1 : 0, Js.round(s * 10) / 10));
            return mmorpg.core.Units.group(Math.max(v > 0 ? 1 : 0, Math.round(s)));
        }
        return v >= 100 ? Js.str(Js.round(v)) : Js.str(Js.round(v * 10) / 10);
    }

    /**
     * 몹 · 플레이어가 맞은 뒤 (LivingEntity#actuallyHurt 끝 — 방어구 · 흡수 뒤 실제로 깎인 양): 플레이어가 준 피해만 숫자
     * (combat.js hitFeedback). 치명타로 기억한 공격이면 금색 + 치명타 연출.
     */
    /** 2026-12-04 플레이어가 맞힘 (피해 · 치명타인지 — 갑옷 초월 특수 능력) */
    public interface HitHook {
        void hit(ServerPlayer attacker, LivingEntity victim, double dealt, boolean crit);
    }

    public static HitHook hitHook = (a, v, d, c) -> {};

    public static void onLivingHurt(LivingEntity victim, DamageSource source, double dealt) {
        if (!(source.getEntity() instanceof ServerPlayer attacker) || attacker == victim || !(dealt > 0)) return;
        feedback(victim, attacker, dealt, RpgCombat.takeMark(victim, attacker), "");
    }

    /**
     * 맞힘 연출 (combat.js hitFeedback): 숫자 (평타 · 치명타 · 스킬 모양) · 치명타 연출 · 무기 맞힘 훅 · 평타에 더한 몫 · 참격.
     * 바닐라 피해 (onLivingHurt) 와 보스 엔진 (바닐라 피해 없이 스크립트가 체력을 줄임 — Bosses) 이 같이 씀.
     * @param m 맞히기 직전에 기억한 공격 (RpgCombat.takeMark — 없으면 null)
     * @param mark 숫자 앞 표시 (보스의 근접 보너스 » · 약점 · 빈틈 …, 없으면 "")
     */
    public static void feedback(LivingEntity victim, ServerPlayer attacker, double dealt, RpgCombat.Mark m, String mark) {
        if (victim == null || attacker == null || attacker == victim || !(dealt > 0)) return;
        Fighting.hit(attacker); // 2027-01-02 방금 맞힘 = 싸우는 중 (플레이어 창을 열지 않음)
        try {
            dealtHook.dealt(attacker, victim, dealt); // 0.19.0 세계수의 가호: 가호를 받은 사람이 맞히면 맞은 적에게 금빛 잎 (RuneGrove)
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] dealt hook", e);
        }
        if (mark == null) mark = "";
        String vm = victimMark.apply(victim);
        if (vm != null && !vm.isEmpty()) mark = vm + mark;
        // 2026-11-11 숫자 색 규칙: 무속성 흰색 · 치명타 노랑, 원소 피해는 원소 색 (치명타 짙게)
        boolean crit = m != null && (m.crit() || critStyle(m.style()));
        try {
            hitHook.hit(attacker, victim, dealt, crit); // 2026-12-04 갑옷 초월 「매의 눈」 · 「처형」 (ArmorPowers)
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[mmorpg] hit hook", e);
        }
        int rgb = ruleColor(crit, hitElement());
        if (m != null && m.style() != null) {
            // 스킬 · 룬 피해: 그 모양의 크기 · 앞뒤 글자 (치명타 · 참격 연출은 스킬이 직접 — combat.js hitFeedback), 빠른 연타는 여러 줄 (0.28.0)
            if (m.split() > 1) showSplit(victim, dealt, m.style(), new int[] {rgb, rgb}, mark, m.split(), m.gap(), m.weights());
            else showColor(victim, dealt, m.style(), rgb, mark, 0);
            return;
        }
        Style style = Style.NORMAL;
        double shown = dealt;
        double extra = 0;
        if (m != null) {
            RpgCombat.WeaponBonus b = m.bonus();
            // 평타에 더한 피해 (마검 부여 · 평타 강화 룬): 숫자를 평타 몫과 더한 몫으로 나눔 (방어로 줄어든 것은 같은 비율로)
            if (b != null && b.total() > 0) {
                extra = shown * Math.min(1, b.add() / b.total());
                shown -= extra;
            }
            if (b != null) RpgCombat.bonusLanded(victim, attacker, m.tick());
            if (m.w() != null) RpgCombat.weaponHit(attacker, victim, m.w(), b);
            if (m.crit()) {
                style = Style.CRIT;
                Fx.crit(victim);
            }
        }
        if (shown > 0) showColor(victim, shown, style, rgb, mark, 0);
        if (extra > 0) showBonus(victim, extra, m.bonus(), rgb);
        if (m != null && m.melee() && m.w() != null) {
            Slash.hit(attacker, victim, m.w(), m.crit()); // 참격 맞힘 연출 (slash.js slashHit)
            WeaponTraits.hit(attacker, victim, m.w(), m.crit(), dealt); // 12단계 새 무기: 넓게 베기 · 내려찍기 · 회복
        }
    }

    /**
     * 평타 숫자 위에 더한 몫 (숫자 모양이 같은 것끼리 합쳐 — 마검 부여 SPELL, 평타 강화 RUNE). 0.27.0 직업 몫 (명경지수 두 번째 베기 · 마검 각성 잔상 ·
     * 마력 각인 폭발 — Bonus.grad) 은 몫마다 한 줄. 색은 평타와 같은 규칙 색 rgb (2026-11-11)
     */
    private static void showBonus(LivingEntity victim, double extra, RpgCombat.WeaponBonus b, int rgb) {
        java.util.Map<Style, double[]> by = new java.util.LinkedHashMap<>();
        java.util.Map<Style, String> marks = new java.util.LinkedHashMap<>();
        List<RpgCombat.Bonus> graded = new ArrayList<>();
        double all = 0;
        for (RpgCombat.Bonus p : b.parts()) {
            all += p.add();
            if (p.grad() != null && p.grad().length >= 2) {
                graded.add(p);
                continue;
            }
            Style st = p.style() != null ? p.style() : Style.SPELL;
            by.computeIfAbsent(st, k -> new double[1])[0] += p.add();
            String mk = p.mark() == null ? "" : p.mark();
            String cur = marks.getOrDefault(st, "");
            if (!cur.contains(mk)) marks.put(st, cur + mk);
        }
        if (graded.isEmpty() && (by.size() <= 1 || !(all > 0))) {
            Style st = by.isEmpty() ? Style.SPELL : by.keySet().iterator().next();
            showColor(victim, extra, st, rgb, b.mark() == null ? "" : b.mark(), 0.45);
            return;
        }
        if (!(all > 0)) return;
        double lift = 0.45;
        for (var e : by.entrySet()) {
            showColor(victim, extra * e.getValue()[0] / all, e.getKey(), rgb, marks.getOrDefault(e.getKey(), ""), lift);
            lift += 0.4;
        }
        for (RpgCombat.Bonus p : graded) {
            showColor(victim, extra * p.add() / all, p.style() != null ? p.style() : Style.JOB, rgb, p.mark() == null ? "" : p.mark(), lift);
            lift += 0.4;
        }
    }

    /**
     * 0.28.0 빠른 연타 숫자 (메이플식 쌓이는 숫자): 한 번 들어간 피해 amount 를 n 줄로 (줄마다 amount ÷ n) — gap 틱마다 한 줄씩 한 칸 위에 (첫 줄은 바로)
     */
    public static void showSplit(LivingEntity victim, double amount, Style style, int[] grad, String mark, int n, int gap) {
        showSplit(victim, amount, style, grad, mark, n, gap, null);
    }

    /** 0.51.0 같은 것 — 줄마다 다른 몫 (weights — n 개, 합에 대한 몫 · null 이면 같게: 도끼 난타의 세 번째 내려침이 큰 숫자) */
    public static void showSplit(LivingEntity victim, double amount, Style style, int[] grad, String mark, int n, int gap, double[] weights) {
        double sum = 0;
        if (weights != null && weights.length == n) for (double w : weights) sum += Math.max(0, w);
        for (int i = 0; i < n; i++) {
            double each = sum > 0 ? amount * Math.max(0, weights[i]) / sum : amount / Math.max(1, n);
            double lift = i * 0.38;
            String mk = i == 0 ? mark : "";
            if (i == 0 || gap <= 0) showGradient(victim, each, style, grad, mk, lift);
            else Tasks.later(i * gap, () -> showGradient(victim, each, style, grad, mk, lift));
        }
    }

    /**
     * 0.27.0 직업 스킬 숫자: 맞은 대상 머리 위에 직업 색 두 빛 그라데이션 (글자마다 grad[0] → grad[1] — 만상귀일 무지갯빛 숫자와 같은 방식, RGB 라 직업 색
     * 그대로) · 굵게. style 은 크기 · 앞뒤 글자 (JOB_BIG = 궁극기 마지막 타 1.4배 + "!")
     */
    public static void showGradient(LivingEntity victim, double amount, Style style, int[] grad, String mark, double lift) {
        if (!Rules.get().obj("CONFIG").truthy("DAMAGE_TEXT") || grad == null || grad.length < 2) return;
        if (full(victim.level(), victim.position(), 0)) return;
        if (!(victim.level() instanceof ServerLevel level) || victim.isRemoved()) return;
        Vec3 at = anchor.apply(victim);
        Vec3 head = at != null ? at : victim.getEyePosition();
        RandomSource r = victim.getRandom();
        Vec3 pos = new Vec3(head.x + (r.nextDouble() - 0.5) * 0.7, head.y + 0.3 + lift, head.z + (r.nextDouble() - 0.5) * 0.7);
        spawnText(level, pos, gradient(mark, style.before + numberFor(victim, amount) + style.after, grad[0], grad[1], true), numScale(style.scale), POP);
    }

    /**
     * 2026-11-07 원소 반응 이름 (피해 없는 반응 — "감전!" · "빙결!"): 맞은 대상 머리 위에 두 원소 색 그라데이션 글자 (숫자보다 조금 높이 — lift 칸 더)
     */
    public static void showLabel(LivingEntity victim, String text, int[] grad, float scale, double lift) {
        if (!Rules.get().obj("CONFIG").truthy("DAMAGE_TEXT") || grad == null || grad.length < 2 || text == null) return;
        if (full(victim.level(), victim.position(), 0)) return;
        if (!(victim.level() instanceof ServerLevel level) || victim.isRemoved()) return;
        Vec3 at = anchor.apply(victim);
        Vec3 head = at != null ? at : victim.getEyePosition();
        Vec3 pos = new Vec3(head.x, head.y + 0.55 + lift, head.z);
        spawnText(level, pos, gradient("", text, grad[0], grad[1], false), scale, POP);
    }

    /** 글자마다 a → b 로 바뀌는 색 (굵게 — 빈칸은 세지 않음), 앞 표시 mark 는 베드락 서식 그대로 */
    public static Component gradient(String mark, String text, int a, int b) {
        return gradient(mark, text, a, b, false);
    }

    /** 같은 것 — numFont 면 숫자 글꼴 (도트 숫자 — 피해 숫자), 아니면 바닥 글꼴 굵게 (반응 이름 등 글자) */
    static Component gradient(String mark, String text, int a, int b, boolean numFont) {
        net.minecraft.network.chat.MutableComponent out = Component.empty();
        if (mark != null && !mark.isEmpty()) out.append(Component.literal(BedrockText.toJava(mark)));
        int n = 0;
        for (int i = 0; i < text.length(); i++) if (!Character.isWhitespace(text.charAt(i))) n++;
        int k = 0;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            double t = n <= 1 ? 0 : (double) k / (n - 1);
            if (!Character.isWhitespace(ch)) k++;
            int rgb = lerpRgb(a, b, t);
            if (numFont) out.append(num(String.valueOf(ch), rgb, true));
            else out.append(Component.literal(String.valueOf(ch)).withColor(rgb).withStyle(net.minecraft.ChatFormatting.BOLD));
        }
        return out;
    }

    /** 0xRRGGBB 사이 (t = 0 ~ 1) */
    public static int lerpRgb(int a, int b, double t) {
        double u = Math.max(0, Math.min(1, t));
        int r = (int) Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * u);
        int g = (int) Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * u);
        int bl = (int) Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * u);
        return (r << 16) | (g << 8) | bl;
    }

    /**
     * 맞은 대상 머리 위에 숫자 (fx.js showDamageText).
     * @param mark 숫자 앞 표시 (베드락 서식, 보스 근접 보너스 » 등)
     * @param lift 더 높이 띄울 칸 (한 번에 나온 둘째 숫자가 첫 숫자를 가리지 않게)
     */
    public static void show(LivingEntity victim, double amount, Style style, String mark, double lift) {
        if (!Rules.get().obj("CONFIG").truthy("DAMAGE_TEXT")) return;
        boolean self = style == Style.HEAL && victim instanceof Player;
        if (full(victim.level(), victim.position(), self ? SELF_EXTRA : 0)) return;
        if (!(victim.level() instanceof ServerLevel level) || victim.isRemoved()) return;
        Vec3 at = anchor.apply(victim);
        Vec3 head = at != null ? at : victim.getEyePosition();
        if (self) {
            // 플레이어가 받은 회복은 얼굴 앞 2칸, 조준점 오른쪽 아래 (머리 위는 1인칭 화면 밖)
            Vec3 v = victim.getViewVector(1F);
            double h = Math.hypot(v.x, v.z);
            if (h < 1e-6) h = 1;
            double fx = v.x / h;
            double fz = v.z / h;
            head = new Vec3(head.x + fx * 2.0 - fz * 0.55, head.y - 0.6, head.z + fz * 2.0 + fx * 0.55);
        }
        RandomSource r = victim.getRandom();
        Vec3 pos = new Vec3(head.x + (r.nextDouble() - 0.5) * 0.7, head.y + 0.3 + lift, head.z + (r.nextDouble() - 0.5) * 0.7);
        if (PIXEL_NUM) {
            // 도트 숫자: 서식 글자 (§ 색) 는 그대로, 굵게 (§l) 만 뺌 — 글꼴이 굵음
            Component text = Component.literal(BedrockText.toJava(mark + style.format(numberFor(victim, amount)).replace("§l", "")))
                    .withStyle(net.minecraft.network.chat.Style.EMPTY.withFont(NUM_FONT));
            spawnText(level, pos, text, numScale(style.scale), POP);
            return;
        }
        spawn(level, pos, BedrockText.toJava(mark + style.format(numberFor(victim, amount))), style.scale);
    }

    /**
     * 플레이어 눈앞에 떠오르는 글자 (fx.js showFaceText: "속박!" · "-3 피의 대가" 등). 보는 방향 수평으로 dist 칸 앞,
     * 오른쪽으로 side 칸, 눈 높이에서 up 칸
     */
    public static boolean showFace(ServerPlayer sp, String text, double dist, double side, double up) {
        if (!Rules.get().obj("CONFIG").truthy("DAMAGE_TEXT") || sp.isRemoved()) return false;
        Vec3 h = sp.getEyePosition();
        Vec3 v = sp.getViewVector(1F);
        double hz = Math.hypot(v.x, v.z);
        if (hz < 1e-6) hz = 1;
        double fx = v.x / hz;
        double fz = v.z / hz;
        Vec3 pos = new Vec3(h.x + fx * dist - fz * side, h.y + up, h.z + fz * dist + fx * side);
        // 2026-12-28 눈앞 글자 (보스 카운트 · 상태) 는 먼저: 둘레가 차 있으면 가장 오래된 피해 숫자를 거두고 띄움
        makeRoom(sp.level(), pos);
        Text a = spawnText(sp.level(), pos, Component.literal(BedrockText.toJava(text)), 1.25F, POP);
        if (a == null) return false;
        a.priority = true;
        return true;
    }

    /** 그 자리에서 떠오르는 글자 (fx.js showTextAt: "+3 경험치" 등) */
    public static void showAt(ServerLevel level, Vec3 at, String text) {
        if (full(level, at, 0)) return;
        RandomSource r = level.getRandom();
        spawn(level, new Vec3(at.x + (r.nextDouble() - 0.5) * 0.4, at.y, at.z + (r.nextDouble() - 0.5) * 0.4), BedrockText.toJava(text), 1.25F);
    }

    static Display.TextDisplay spawn(ServerLevel level, Vec3 pos, String text, float scale) {
        Text a = spawnText(level, pos, Component.literal(text), scale, POP);
        return a == null ? null : a.e;
    }

    /** 글자 하나 띄움 (처음 크기 = scale × start — 둘째 틱부터 scale 로 보간) */
    private static Text spawnText(ServerLevel level, Vec3 pos, Component text, float scale, float start) {
        Display.TextDisplay td = EntityTypes.TEXT_DISPLAY.create(level, EntitySpawnReason.TRIGGERED);
        if (td == null) return null;
        td.setText(text);
        td.setBillboardConstraints(Display.BillboardConstraints.CENTER);
        td.setBackgroundColor(0);
        // 그림자 + 겹쳐 보임 (베드락 이름표처럼 몸 · 블록에 가리지 않음 — 큰 몬스터 · 보스의 몸통에서 떠오르는 숫자가 처음부터 보이게)
        td.setFlags((byte) (Display.TextDisplay.FLAG_SHADOW | Display.TextDisplay.FLAG_SEE_THROUGH));
        td.setBrightnessOverride(Brightness.FULL_BRIGHT); // 밤 · 동굴에서도 밝게
        td.setPosRotInterpolationDuration(1); // 틱마다 옮기는 것을 부드럽게
        // 처음엔 크게 → 3틱 동안 원래 크기로 (톡 튀어나오는 느낌)
        td.setTransformation(scaled(scale * start));
        td.snapTo(pos.x, pos.y, pos.z, 0F, 0F);
        td.addTag(TAG);
        Text a = new Text(td, pos, scale);
        ACTIVE.add(a);
        if (!level.addFreshEntity(td)) {
            ACTIVE.remove(a);
            return null;
        }
        return a;
    }

    /** 크기만 바꾼 변환 */
    static Transformation scaled(float s) {
        return new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(s, s, s), new Quaternionf());
    }

    private static void tick() {
        for (Iterator<Text> it = ACTIVE.iterator(); it.hasNext(); ) {
            Text a = it.next();
            a.t++;
            if (a.e.isRemoved() || a.t > a.life) {
                if (!a.e.isRemoved()) a.e.discard();
                it.remove();
                continue;
            }
            if (a.t == 2) {
                // 셋째 틱 (클라이언트가 처음 모양을 받은 뒤): 원래 크기로 줄어드는 보간
                interp(a, 3, a.scale);
            }
            a.y += a.t < 6 ? 0.09 : 0.025;
            a.e.setPos(a.x, a.y, a.z);
        }
    }
}
