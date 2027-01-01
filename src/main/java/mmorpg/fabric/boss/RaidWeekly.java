package mmorpg.fabric.boss;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import mmorpg.core.Obj;
import mmorpg.core.Rules;
import mmorpg.fabric.BedrockText;
import mmorpg.fabric.party.Parties;
import mmorpg.fabric.rune.RuneItems;
import mmorpg.fabric.ui.Inv;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 2026-12-27 주간 레이드 (rules_more RAID — 사용자 "로키는 초월보스도 아니고 필드보스도 아닌 주에 한번씩만 돌수 있는 레이드 보스" · "레이드 보스는 혼자서 절대
 * 못깨고 같이 해야 깰수 있고 그만큼 보상이 좋음 대신 주에 한번씩만 잡을수 있음"):
 * <ul>
 * <li>도전 ({@link #check} — BossFields.start): 원 안에 도전한 사람의 파티원이 minPlayers 명 이상 · 도전한 사람이 레이드를 연 사람 ({@link #unlocked} — 8장을 끝냄)</li>
 * <li>보상 잠금: 처치해 보상을 받은 사람은 다음 초기화 (RAID.reset — 월요일 06:00 한국 시간) 까지 (BossCooldowns 의 끝 = 초기화 때 — {@link #lockSeconds}).
 * 잠긴 사람도 다른 파티를 도울 수 있음 (보상 · 처치 셈 없음 — Bosses.celebrate)</li>
 * <li>한정 룬: 보상을 받은 사람마다 runeChance 확률로 「속이는 자의 기록」 ({@link #onKill})</li>
 * </ul>
 */
public final class RaidWeekly {
    private RaidWeekly() {}

    /** 레이드를 연 사람인지 (quest.Ch8Scenes 가 끼움 — 8장 「아버지」 를 끝냄 · 운영자는 늘) */
    public static BiPredicate<ServerPlayer, Arena.Altar> unlocked = (p, a) -> true;
    /** 시험: 지금 시각 (ms) */
    public static java.util.function.LongSupplier clock = System::currentTimeMillis;
    /** 시험: 룬 굴림 (0 ~ 1) */
    public static java.util.function.DoubleSupplier roll = Math::random;
    private static boolean hooked;

    static Obj raid() {
        return Rules.get().obj("RAID");
    }

    /** 주간 레이드 보스인지 (설정 tier "raid" — 이야기 갈래 loki_story 는 아님) */
    public static boolean isRaid(Obj def) {
        return def != null && "raid".equals(def.strOrNull("tier"));
    }

    /** 이 시각 (ms) 뒤 첫 초기화 시각 (ms): reset.day 요일 reset.hour 시 정각 (reset.zone) */
    public static long nextReset(long nowMs) {
        Obj r = raid().obj("reset");
        ZoneId zone = ZoneId.of(r.strOr("zone", "Asia/Seoul"));
        DayOfWeek day = DayOfWeek.valueOf(r.strOr("day", "MONDAY"));
        int hour = (int) r.numOr("hour", 6);
        ZonedDateTime now = Instant.ofEpochMilli(nowMs).atZone(zone);
        ZonedDateTime at = now.with(TemporalAdjusters.nextOrSame(day)).withHour(hour).withMinute(0).withSecond(0).withNano(0);
        if (!at.isAfter(now)) at = at.plusWeeks(1);
        return at.toInstant().toEpochMilli();
    }

    /** 처치 뒤 보상 잠금 (초): 다음 초기화까지 */
    public static double lockSeconds() {
        long now = clock.getAsLong();
        return Math.max(60, (nextReset(now) - now) / 1000.0);
    }

    /** 다음 초기화 글 ("월요일 06:00") */
    public static String resetText() {
        Obj r = raid().obj("reset");
        String[] ko = {"월", "화", "수", "목", "금", "토", "일"};
        DayOfWeek day = DayOfWeek.valueOf(r.strOr("day", "MONDAY"));
        return ko[day.getValue() - 1] + "요일 " + String.format("%02d:00", (int) r.numOr("hour", 6));
    }

    /** 도전 전 확인 (by = 누른 사람 · in = 원 안의 사람) → 막는 까닭 (null = 됨). 레이드 보스가 아니면 늘 null. 시험 · 영상의 소환 (by 없음) 은 막지 않음 */
    public static String check(ServerPlayer by, Arena.Altar a, List<ServerPlayer> in) {
        if (by == null || a == null) return null;
        Obj def = BossKit.BOSSES.objOrNull(Bosses.keyFor(by, a));
        if (!isRaid(def)) return null;
        if (!unlocked.test(by, a)) return "§c주간 레이드는 8장 「아버지」를 끝낸 사람이 열 수 있습니다";
        int need = (int) raid().numOr("minPlayers", 3);
        Parties.Party party = Parties.of(by);
        int n = 0;
        if (party != null) for (ServerPlayer p : in) if (party.has(p.getUUID())) n++;
        if (party == null || n < need) {
            return "§c주간 레이드는 파티 " + need + "명 이상이 함께 원 안에 있어야 도전할 수 있습니다 §7(지금 " + Math.max(1, n) + "명 — 혼자 · 둘은 도전 불가)";
        }
        return null;
    }

    /** 원에 들어온 잠긴 사람에게 (BossFields.entered): 레이드면 알림 글 (아니면 null) */
    public static String lockedText(Obj def, double left) {
        if (!isRaid(def)) return null;
        return "§d[주간 레이드] §7이번 주 " + def.str("name") + " 보상을 이미 받았습니다 §8· §f" + resetText() + " §7초기화 (" + Bosses.fmtTime(left)
                + " 남음) §8· §7다른 파티를 돕는 것은 됩니다 (보상 없음)";
    }

    /** 도전 창의 레이드 줄 (아니면 "") */
    /** 2026-12-28 레이드에 들어갈 파티 최소 인원 (그림 도전 창) */
    public static int minPlayers() {
        return (int) raid().numOr("minPlayers", 3);
    }

    public static String menuLine(Obj def) {
        if (!isRaid(def)) return "";
        int need = (int) raid().numOr("minPlayers", 3);
        return "\n§d§l[주간 레이드]§r §f파티 " + need + "~" + Parties.max() + "명만 도전 §7(혼자 · 둘은 불가) §8· §f주 1회 보상 §7(" + resetText() + " 초기화)"
                + "\n§7협동 기믹: " + gimmicks(def) + " — 함께 움직여야 버팁니다"
                + "\n§7보상을 받은 주에는 다른 파티를 도울 수만 있습니다 §8(보상 없음)"
                + (raid().strOr("runeBoss", "loki").equals(keyOf(def)) ? " §8· §d한정 룬 「속이는 자의 기록」 " + Math.round(raid().numOr("runeChance", 0.2) * 100) + "%"
                        : " §8· §e미스틸테인 재료 §8· §6부옵션을 다시 뽑는 실");
    }

    /** 그 레이드의 협동 기믹 이름들 (RAID.gimmicks.&lt;보스 키&gt;) */
    static String gimmicks(Obj def) {
        Obj g = raid().objOrNull("gimmicks");
        String k = keyOf(def);
        return g == null || k == null ? "" : g.strOr(k, "");
    }

    /** 레이드 보스 설정 → 키 (RAID.bosses — 이름으로) */
    static String keyOf(Obj def) {
        for (Object x : raid().list("bosses")) {
            String k = String.valueOf(x);
            Obj o = BossKit.BOSSES.objOrNull(k);
            if (o != null && o.str("name").equals(def.str("name"))) return k;
        }
        return null;
    }

    /** 처치 훅: 레이드 보스를 잡아 보상을 받은 사람마다 — 첫 처치의 칭호 (RAID.titles) · runeBoss 는 runeChance 로 한정 룬 */
    public static void onKill(String key, List<ServerPlayer> who) {
        Obj def = BossKit.BOSSES.objOrNull(key);
        if (!isRaid(def) || who == null) return;
        Obj titles = raid().objOrNull("titles");
        String title = titles == null ? null : titles.strOrNull(key);
        if (title != null) {
            for (ServerPlayer p : who) {
                if (p == null || p.isRemoved() || !mmorpg.fabric.cosmetic.Cosmetics.give(p, title)) continue;
                String name = mmorpg.fabric.cosmetic.CosmeticDefs.get(title).name();
                p.sendSystemMessage(Component.literal(BedrockText.toJava("§d[주간 레이드] §f칭호 §e「" + name + "」§f을 얻었습니다! §8(Shift + F → 꾸미기 → 칭호)")));
            }
        }
        if (!key.equals(raid().strOr("runeBoss", "loki"))) return;
        double chance = raid().numOr("runeChance", 0.2);
        String id = raid().strOr("rune", "rpg:rune_trick_transcend");
        List<String> lucky = new ArrayList<>();
        for (ServerPlayer p : who) {
            if (p == null || p.isRemoved() || roll.getAsDouble() >= chance) continue;
            net.minecraft.world.item.Item item = RuneItems.byId(id);
            if (item == null) continue;
            Inv.give(p, new ItemStack(item));
            lucky.add(p.getName().getString());
            p.sendSystemMessage(Component.literal(BedrockText.toJava("§d[주간 레이드] §f한정 룬 §d「속이는 자의 기록」§f을 얻었습니다!")));
            BossKit.notify(p, "§d§l한정 룬 「속이는 자의 기록」", 80);
        }
        if (lucky.isEmpty() || who.isEmpty()) return;
        ServerPlayer any = who.get(0);
        any.level().getServer().getPlayerList().broadcastSystemMessage(Component.literal(BedrockText.toJava("§d[주간 레이드] §e" + String.join(", ", lucky)
                + "§f님이 로키에게서 한정 룬 §d「속이는 자의 기록」§f을 얻었습니다!")), false);
    }

    /** Mmorpg 시작 (Bosses.init 다음): 처치 훅 */
    public static void init() {
        if (hooked) return;
        hooked = true;
        Bosses.addBossKillHook(RaidWeekly::onKill);
    }
}
