package mmorpg.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * 2026-12-27 길라잡이 (사용자 "길라잡이라는걸 추가할거임 2차 전직 시키는게 마지막이고 하나씩 깰때마다 골드 실버 상시 뽑기권, 한정 뽑기권 등을 줄거임 이거는 무엇을 할지
 * 모르는 뉴비들을 위한 것이고 메뉴창 열기, 강화 해보기, 장비 착용 해보기, 룬 갈아보기, 룬 돌파해보기, 탈것 타보기 이런 사소한거"): 단계 목록 (pathfinder.json) · 차례 ·
 * 보상. 단계는 차례대로 받음 — 지금 단계 = 받지 않은 첫 단계. 해낸 일 (did) 은 차례와 상관없이 기억해서, 그 단계에 오면 바로 받을 수 있음.
 */
public final class Pathfinder {
    private Pathfinder() {}

    public static final String RESOURCE = "/mmorpg/pathfinder.json";

    /** 보상: 기본 실버 (그 단계 레벨의 배율을 곱함) · 골드 · 상시 뽑기권 · 한정 뽑기권 */
    public record Reward(double silver, int gold, int ticket, int limited) {
        public boolean empty() {
            return silver <= 0 && gold <= 0 && ticket <= 0 && limited <= 0;
        }
    }

    /** 단계: id · 이름 · 어디서 · 어떻게 · 조건 (mark = 그 일을 할 때 · 나머지는 상태) · 연출 (없으면 "") · 레벨 (실버 배율) · 보상 */
    public record Step(String id, String name, String where, String how, String check, String scene, int level, Reward reward) {}

    private static final List<Step> STEPS = load();

    private static List<Step> load() {
        Obj root;
        try (InputStream in = Pathfinder.class.getResourceAsStream(RESOURCE)) {
            if (in == null) throw new IllegalStateException(RESOURCE + " 이 없음");
            root = new Obj(Json.parseObject(new String(in.readAllBytes(), StandardCharsets.UTF_8)), "pathfinder");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        List<Step> out = new ArrayList<>();
        for (Obj o : root.objsOrNull("steps")) {
            Obj r = o.obj("reward");
            Reward rw = new Reward(r.numOr("silver", 0), (int) r.numOr("gold", 0), (int) r.numOr("ticket", 0), (int) r.numOr("limited", 0));
            out.add(new Step(o.str("id"), o.str("name"), o.str("where"), o.str("how"), o.str("check"), o.strOrNull("scene") == null ? "" : o.str("scene"),
                    (int) o.numOr("level", 1), rw));
        }
        return List.copyOf(out);
    }

    public static List<Step> steps() {
        return STEPS;
    }

    public static int size() {
        return STEPS.size();
    }

    public static Step step(String id) {
        for (Step s : STEPS) if (s.id().equals(id)) return s;
        return null;
    }

    public static int index(String id) {
        for (int i = 0; i < STEPS.size(); i++) if (STEPS.get(i).id().equals(id)) return i;
        return -1;
    }

    /** 지금 단계 번호 (받지 않은 첫 단계 — 모두 받았으면 size) */
    public static int current(Collection<String> claimed) {
        for (int i = 0; i < STEPS.size(); i++) if (!claimed.contains(STEPS.get(i).id())) return i;
        return STEPS.size();
    }

    /** 모두 받았는지 */
    public static boolean finished(Collection<String> claimed) {
        return current(claimed) >= STEPS.size();
    }

    /** 이 단계를 지금 받을 수 있는지: 지금 단계이고 해냈음 */
    public static boolean claimable(String id, Collection<String> claimed, Set<String> did) {
        int i = index(id);
        return i >= 0 && i == current(claimed) && did.contains(id);
    }

    /** 지금 단계부터 잇달아 받을 수 있는 단계 (모두 받기 — 해낸 것이 끊기면 거기서 멈춤) */
    public static List<Step> claimRun(Collection<String> claimed, Set<String> did) {
        List<Step> out = new ArrayList<>();
        for (int i = current(claimed); i < STEPS.size(); i++) {
            Step s = STEPS.get(i);
            if (!did.contains(s.id())) break;
            out.add(s);
        }
        return out;
    }

    /** 실버 보상 (그 단계 레벨의 실버 배율) */
    public static long silver(Step s) {
        return s.reward().silver() <= 0 ? 0 : SilverScale.amount(s.reward().silver(), s.level());
    }

    /** 보상 글 (짧게 — "실버 100 · 골드 1 · 상시 뽑기권 1") */
    public static String rewardText(Step s) {
        List<String> parts = new ArrayList<>();
        long sv = silver(s);
        if (sv > 0) parts.add("실버 " + String.format(java.util.Locale.ROOT, "%,d", sv));
        if (s.reward().gold() > 0) parts.add("골드 " + s.reward().gold());
        if (s.reward().ticket() > 0) parts.add("상시 뽑기권 " + s.reward().ticket());
        if (s.reward().limited() > 0) parts.add("한정 뽑기권 " + s.reward().limited());
        return String.join(" · ", parts);
    }

    /** 모든 단계 보상의 합 (기본 실버 · 골드 · 상시 · 한정 — 시험 · 문서) */
    public static int[] totals() {
        int gold = 0, ticket = 0, limited = 0;
        for (Step s : STEPS) {
            gold += s.reward().gold();
            ticket += s.reward().ticket();
            limited += s.reward().limited();
        }
        return new int[] {gold, ticket, limited};
    }
}
