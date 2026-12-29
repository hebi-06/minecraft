package mmorpg.core;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 2026-12-29 무한의 탑 (Tower — rules_more TOWER, JUnit 없이 main — check-core.sh):
 * <ul>
 * <li>층: 같은 번호면 늘 같은 층 · 레벨은 오르다 상한 (그 뒤 체력 · 공격 배율이 층마다 오름) · 수문장 5층마다 (10층마다 큰 수문장) · 물결이 비지 않음 · 땅속 몬스터 없음 ·
 * 테마 10층마다 · 일곱 뒤 「II」</li>
 * <li>순위: 높은 층 → 같은 층이면 짧은 시간 → 먼저 깬 사람 · 등 찾기 · 전투력 순위</li>
 * <li>초기화: 월요일 06:00 (한국 시간) — 그 시각이면 다음 주</li>
 * <li>보상: 깬 층 (10층 · 5층) · 순위 (전체 · 1차 · 2차 — 최소 층 아래는 없음 · {job} 칭호) · 시간 글자</li>
 * </ul>
 * 하나라도 틀리면 종료 코드 1.
 */
public final class TowerTest {
    private TowerTest() {}

    private static final List<String> BAD = new ArrayList<>();
    private static int ok;

    private static void check(boolean cond, String what) {
        if (cond) ok++;
        else BAD.add(what);
    }

    public static void main(String[] args) {
        floors();
        ranking();
        week();
        rewards();
        System.out.println("TowerTest: " + ok + " ok, " + BAD.size() + " bad");
        for (String b : BAD) System.out.println("  FAIL " + b);
        if (!BAD.isEmpty()) System.exit(1);
    }

    static void floors() {
        int cap = Tower.capFloor();
        check(cap > 10 && cap < 40, "cap floor in range " + cap);
        int prev = 0;
        for (int n = 1; n <= cap + 2; n++) {
            int lv = Tower.level(n);
            check(lv >= prev, "level non-decreasing at " + n + " (" + prev + " → " + lv + ")");
            prev = lv;
        }
        check(Tower.level(1) <= 6 && Tower.level(cap) == 58 && Tower.level(cap + 30) == 58, "level start · cap " + Tower.level(1) + " · " + Tower.level(cap));
        double hp = 1;
        double atk = 1;
        for (int n = 1; n <= 120; n++) {
            Tower.Floor f = Tower.floor(n);
            Tower.Floor again = Tower.floor(n);
            check(f.equals(again), "same floor for same n " + n);
            check(f.n() == n && f.limitTicks() >= 20 * 60, "floor number · limit " + n);
            check(!f.waves().isEmpty(), "waves at " + n);
            for (List<Tower.Spawn> w : f.waves()) {
                check(!w.isEmpty(), "wave non-empty at " + n);
                for (Tower.Spawn s : w) {
                    check(s.count() > 0 && Tower.kind(s.key()) != null, "spawn kind at " + n + " " + s);
                    check(!s.key().equals("worm_larva") && !s.key().equals("void_borer"), "no burrowers at " + n);
                    check(Tower.kind(s.key()).level() <= Math.max(Tower.level(n), Tower.kinds().get(0).level()), "kind level ≤ floor level at " + n + " " + s);
                }
            }
            check(f.guard() == (n % 5 == 0), "guard every 5 at " + n);
            check(f.big() == (n % 10 == 0), "big guard every 10 at " + n);
            if (f.guard()) {
                check(f.guardHp() > 1 && f.guardScale() > 1 && f.guardAtk() > 1, "guard multipliers at " + n);
                check(f.limitTicks() > Tower.floor(n - 1).limitTicks() || n == 5 && f.limitTicks() > Tower.floor(4).limitTicks(), "guard floors longer at " + n);
            }
            check(f.hpMult() >= hp - 1e-9 && f.atkMult() >= atk - 1e-9, "multipliers non-decreasing at " + n);
            hp = f.hpMult();
            atk = f.atkMult();
            check(n <= cap ? !f.beyond() : f.beyond(), "beyond only after cap at " + n + " (" + f.hpMult() + ")");
            check(f.theme() == ((n - 1) / 10) % Tower.themes().size(), "theme band at " + n);
            check(f.total() >= 2 && f.total() <= 12, "monster count at " + n + " " + f.total());
        }
        check(Tower.floor(1).themeName().equals(Tower.themes().get(0).name()), "first theme name " + Tower.floor(1).themeName());
        check(Tower.floor(71).themeName().endsWith(" II") && Tower.floor(71).cycle() == 1, "second cycle name " + Tower.floor(71).themeName());
        check(Tower.floor(cap + 10).hpMult() > 2.5 && Tower.floor(cap + 10).hpMult() < 4, "beyond hp ×1.12 per floor " + Tower.floor(cap + 10).hpMult());
        check(Tower.themes().size() == 7, "seven themes");
        // 1층은 가장 약한 몬스터 · 정예는 레벨 상한 가까이
        Tower.Floor f1 = Tower.floor(1);
        check(Tower.kind(f1.waves().get(0).get(0).key()).level() <= 5, "floor 1 weak " + f1.waves());
        Tower.Floor deep = Tower.floor(cap + 5);
        for (List<Tower.Spawn> w : deep.waves()) for (Tower.Spawn s : w) check(Tower.kind(s.key()).elite() && Tower.kind(s.key()).level() >= 52, "beyond elites " + s);
        // 수문장 키 = 그 층의 몬스터
        check(Tower.floor(5).guardKey() != null && Tower.kind(Tower.floor(5).guardKey()) != null, "guard key");
        check(Tower.clock(83450).equals("1:23.45") && Tower.clock(5000).equals("0:05.00") && Tower.clock(61010).equals("1:01.01"), "clock " + Tower.clock(83450));
    }

    static void ranking() {
        List<Tower.Rec> recs = new ArrayList<>();
        recs.add(new Tower.Rec("a", "A", "swordsman", 20, 90_000, 100));
        recs.add(new Tower.Rec("b", "B", "mage", 22, 150_000, 300));
        recs.add(new Tower.Rec("c", "C", "priest", 22, 80_000, 500));
        recs.add(new Tower.Rec("d", "D", "priest", 22, 80_000, 400));
        recs.add(new Tower.Rec("e", "E", "archer", 0, 0, 0));
        List<Tower.Rec> s = Tower.rank(recs);
        check(s.size() == 4, "zero floor dropped " + s.size());
        check(s.get(0).key().equals("d") && s.get(1).key().equals("c") && s.get(2).key().equals("b") && s.get(3).key().equals("a"),
                "order floor → time → earlier " + s);
        check(Tower.rankOf(s, "b") == 3 && Tower.rankOf(s, "e") == 0, "rank of");
        check(Tower.better(21, 999_999, 20, 1) && Tower.better(20, 50, 20, 60) && !Tower.better(20, 60, 20, 60) && !Tower.better(19, 1, 20, 999_999), "better");
        List<Tower.CpRec> cps = Tower.rankCp(List.of(new Tower.CpRec("a", "A", "mage", 5000, 1), new Tower.CpRec("b", "B", "mage", 9000, 2),
                new Tower.CpRec("c", "C", "mage", 0, 3)));
        check(cps.size() == 2 && cps.get(0).key().equals("b") && Tower.rankOfCp(cps, "a") == 2, "cp order " + cps);
    }

    static void week() {
        ZoneId kst = ZoneId.of("Asia/Seoul");
        long wed = ZonedDateTime.of(2026, 12, 30, 15, 0, 0, 0, kst).toInstant().toEpochMilli();
        long mon6 = ZonedDateTime.of(2027, 1, 4, 6, 0, 0, 0, kst).toInstant().toEpochMilli();
        check(Tower.weekEnd(wed) == mon6, "next monday 06:00 KST");
        check(Tower.weekEnd(mon6) == mon6 + 7L * 24 * 3600 * 1000, "at the reset → next week");
        check(Tower.weekEnd(mon6 - 1) == mon6, "a moment before → this reset");
        check(Tower.resetText().equals("월요일 06:00"), "reset text " + Tower.resetText());
        check(Tower.leftText(3L * 86400_000 + 4 * 3600_000).equals("3일 4시간") && Tower.leftText(9 * 60_000).equals("9분"), "left text");
    }

    static void rewards() {
        check(Tower.floorReward(10).ticket() >= 1 && Tower.floorReward(10).gold() > Tower.floorReward(5).gold(), "floor 10 reward " + Tower.floorReward(10));
        check(Tower.floorReward(5).gold() > 0 && Tower.floorReward(5).ticket() == 0, "floor 5 reward " + Tower.floorReward(5));
        check(Tower.floorReward(7).empty() && Tower.floorReward(0).empty(), "no reward on other floors");
        int min = Tower.rewardMinFloor();
        check(Tower.rankReward("all", 1, min - 1, null).empty(), "below min floor → none");
        Tower.Reward top = Tower.rankReward("all", 1, min, null);
        check(top.adv() >= 1 && top.cosmetics().contains("title_tower_peak") && top.cosmetics().contains("aura_tower"), "overall 1st " + top);
        check(Tower.rankReward("all", 2, 30, null).cosmetics().contains("title_tower_conqueror"), "overall 2nd");
        check(!Tower.rankReward("all", 10, 30, null).empty() && Tower.rankReward("all", 31, 30, null).empty(), "overall table end");
        Tower.Reward job = Tower.rankReward("base", 1, 30, "priest");
        check(job.cosmetics().contains("title_tower_priest"), "job title " + job);
        check(Tower.rankReward("adv", 1, 30, "warlock").cosmetics().contains("title_tower_warlock"), "advance title");
        check(Tower.rankReward("adv", 1, 30, "warlock").cosmetics().contains("skin_warlock") && !Tower.rankReward("adv", 2, 30, "warlock").cosmetics().contains("skin_warlock")
                && Tower.rankReward("base", 1, 30, "priest").cosmetics().stream().noneMatch(c -> c.startsWith("skin_")), "advance skin (1st of the 2nd job board only)");
        check(Tower.rankReward("adv", 4, 30, "warlock").empty() && Tower.rewardedRanks("adv") == 3, "advance table end");
        Tower.Reward sum = top.plus(job);
        check(sum.adv() == top.adv() + job.adv() && sum.cosmetics().size() == 3, "rewards stack " + sum);
        check(top.text().contains("한정 뽑기권"), "reward text " + top.text());
    }
}
