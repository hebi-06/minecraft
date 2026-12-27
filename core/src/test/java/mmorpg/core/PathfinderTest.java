package mmorpg.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 2026-12-27 길라잡이 시험 (JUnit 없이 main — check-core.sh): 단계 모양 (id 겹침 없음 · 사용자가 말한 단계 — 메뉴 열기 · 강화 · 장비 착용 · 룬 갈기 · 룬 돌파 ·
 * 탈것 — 가 있음 · 2차 전직이 마지막 · 조건 이름 · 연출 이름), 보상 (모든 단계에 보상 · 상시 · 한정 뽑기권이 있음 · 마지막이 가장 큼 · 실버는 그 레벨 배율),
 * 차례 (지금 단계 · 해낸 것은 차례와 상관없이 기억 · 모두 받기는 끊기면 멈춤).
 */
public final class PathfinderTest {
    private PathfinderTest() {}

    private static final List<String> BAD = new ArrayList<>();
    private static int ok;

    private static void check(boolean cond, String what) {
        if (cond) ok++;
        else BAD.add(what);
    }

    static final Set<String> CHECKS = Set.of("mark", "armor", "weapon", "job", "socket", "stat", "accessory", "relic", "fish", "gather", "job2");
    static final Set<String> SCENES = Set.of("", "equip", "relic", "runes", "stats", "smith", "board", "travel", "boss", "mount", "socket", "grind", "gacha",
            "cosmetic", "fishing", "gather");

    public static void main(String[] args) {
        shape();
        rewards();
        order();
        System.out.println("PathfinderTest: " + ok + " ok, " + BAD.size() + " failed");
        for (String b : BAD) System.out.println("  FAIL " + b);
        if (!BAD.isEmpty()) System.exit(1);
    }

    static void shape() {
        List<Pathfinder.Step> st = Pathfinder.steps();
        check(st.size() >= 15 && st.size() <= 30, "steps 15 ~ 30: " + st.size());
        Set<String> ids = new HashSet<>();
        for (Pathfinder.Step s : st) {
            check(ids.add(s.id()), "unique id " + s.id());
            check(CHECKS.contains(s.check()), "check kind " + s.id() + " " + s.check());
            check(SCENES.contains(s.scene()), "scene " + s.id() + " " + s.scene());
            check(!s.name().isEmpty() && !s.where().isEmpty() && !s.how().isEmpty(), "texts " + s.id());
            check(s.level() >= 1 && s.level() <= 60, "level " + s.id());
        }
        for (String need : List.of("menu", "enhance", "equip", "grind", "breakthrough", "mount")) check(ids.contains(need), "user step " + need);
        check(st.get(st.size() - 1).id().equals("job2"), "last = job2");
        check(st.get(0).id().equals("menu"), "first = menu");
        // 레벨은 대체로 오름 (뒤 단계가 앞 단계보다 낮지 않음)
        for (int i = 1; i < st.size(); i++) check(st.get(i).level() >= st.get(i - 1).level(), "level order " + st.get(i).id());
        // 뽑기를 해 보기 전에 뽑기권을 받음
        int gacha = Pathfinder.index("gacha");
        int tickets = 0;
        for (int i = 0; i < gacha; i++) tickets += st.get(i).reward().ticket();
        check(tickets >= 1, "ticket before gacha step: " + tickets);
    }

    static void rewards() {
        Pathfinder.Step last = Pathfinder.steps().get(Pathfinder.size() - 1);
        for (Pathfinder.Step s : Pathfinder.steps()) {
            check(!s.reward().empty(), "reward " + s.id());
            check(s.reward().gold() >= 0 && s.reward().ticket() >= 0 && s.reward().limited() >= 0 && s.reward().silver() >= 0, "non-negative " + s.id());
            check(!Pathfinder.rewardText(s).isEmpty(), "reward text " + s.id());
            if (s != last) {
                check(s.reward().gold() <= last.reward().gold(), "last gold biggest vs " + s.id());
                check(s.reward().limited() <= last.reward().limited(), "last limited biggest vs " + s.id());
            }
        }
        int[] t = Pathfinder.totals();
        check(t[1] >= 5 && t[2] >= 2, "tickets total " + t[1] + " limited " + t[2]);
        check(t[0] >= 20 && t[0] <= 200, "gold total " + t[0]);
        // 실버 = 기본 × 그 레벨 배율 (배율이 꺼져 있으면 기본 그대로)
        Pathfinder.Step menu = Pathfinder.step("menu");
        check(Pathfinder.silver(menu) == SilverScale.amount(menu.reward().silver(), menu.level()), "silver scaled");
        check(Pathfinder.silver(Pathfinder.step("rune")) == 0, "no silver → 0");
    }

    static void order() {
        Set<String> claimed = new HashSet<>();
        Set<String> did = new HashSet<>();
        check(Pathfinder.current(claimed) == 0, "start at 0");
        check(!Pathfinder.claimable("menu", claimed, did), "not done yet");
        did.add("mount"); // 앞 단계를 하지 않고 탈것을 먼저 탐
        check(!Pathfinder.claimable("mount", claimed, did), "mount waits for order");
        did.add("menu");
        check(Pathfinder.claimable("menu", claimed, did), "menu claimable");
        check(Pathfinder.claimRun(claimed, did).size() == 1, "run stops at equip (not done)");
        claimed.add("menu");
        check(Pathfinder.current(claimed) == 1, "now equip");
        did.add("equip");
        did.add("weapon");
        did.add("job");
        List<Pathfinder.Step> run = Pathfinder.claimRun(claimed, did);
        check(run.size() == 4 && run.get(3).id().equals("mount"), "run equip → mount (remembered): " + run.size());
        for (Pathfinder.Step s : run) claimed.add(s.id());
        check(Pathfinder.current(claimed) == Pathfinder.index("socket"), "now socket");
        for (Pathfinder.Step s : Pathfinder.steps()) claimed.add(s.id());
        check(Pathfinder.finished(claimed), "finished");
        check(Pathfinder.current(claimed) == Pathfinder.size(), "current = size when finished");
    }
}
