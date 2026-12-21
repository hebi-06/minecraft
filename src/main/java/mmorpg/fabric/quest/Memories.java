package mmorpg.fabric.quest;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import mmorpg.core.Jobs;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Props;
import mmorpg.fabric.skill.SkillFx;
import net.minecraft.server.level.ServerPlayer;

/**
 * 2026-12-21 기억의 조각 (사용자 카드 "직업 스킬 칸을 대본대로 '레벨 + 기억'으로 — 이번에 넣음 (Recommended)" · claude/main-story.md 3절):
 * 직업 스킬 칸 i (0 ~ 4) 는 해금 레벨 (10 · 15 · 20 · 30 · 40) 과 기억 i + 1 이 모두 있어야 열림. 기억은 이야기에서만 —
 * 1 = 1장 첫 기억 (전직) · 2 = 2장 털린 상자 · 3 = 2장 유적 제단 · 4 = 3장 빛나는 진주 · 5 = 4장 이미르의 심장. 2차 전직 (50) 의 큰 기억은 다섯 칸을 바꿈 (전직 쪽).
 * <ul>
 * <li>플레이어 속성 rpg:memory = 가진 기억 수 (0 ~ 5)</li>
 * <li>처음 읽을 때 (기록이 없으면 — 이 판 전에 만든 캐릭터): 메인 이야기에서 기억을 얻는 단계를 끝낸 만큼 + 지금 최고 레벨로 열린 칸만큼 (사용자 카드 "이미 레벨이
 * 된 사람은 기억을 가진 것으로") — 이미 쓰던 칸이 잠기지 않게</li>
 * <li>얻을 때: 레벨이 이미 차 있으면 바로 "되찾은 힘이 몸에 맞는다", 아니면 그 레벨에 오를 때 (StoryFlow 가 살핌)</li>
 * </ul>
 */
public final class Memories {
    private Memories() {}

    static final String KEY = "rpg:memory";
    /** 기억 수의 끝 (직업 스킬 칸 수) */
    public static final int MAX = Jobs.SLOTS;
    private static final Map<UUID, Integer> CACHE = new HashMap<>();

    /** 기억 n 을 얻는 메인 이야기 단계 (1 ~ 5 — 인덱스 n − 1) */
    static String[] steps() {
        return new String[] {StoryQuests.stepId("c1", 9), StoryQuests.stepId("c2", 4), StoryQuests.stepId("c2", 9), StoryQuests.stepId("c3", 9),
                StoryQuests.stepId("c4", 15)};
    }

    /** 가진 기억 수 (0 ~ 5) */
    public static int of(ServerPlayer sp) {
        if (sp == null) return 0;
        Integer c = CACHE.get(sp.getUUID());
        if (c != null) return c;
        String raw = Props.get(sp, KEY);
        int n;
        if (raw == null) {
            n = Math.max(fromStory(sp), slotsByLevel(Quests.questLevel(sp)));
            Props.set(sp, KEY, String.valueOf(n));
        } else {
            try {
                n = Math.max(0, Math.min(MAX, Integer.parseInt(raw.trim())));
            } catch (NumberFormatException e) {
                n = 0;
            }
        }
        CACHE.put(sp.getUUID(), n);
        return n;
    }

    /**
     * 칸 slot (0 ~ 4) 의 기억이 있는지. 2026-12-22 사용자 "초반에는 1차 스킬 걍 주자 이거 난이도가 좀 높다": 첫 칸 (0) 은 기억 없이 (전직하고 10렙이면 바로) ·
     * "명령어에 기억 안찾아도 스킬 나가게": 서버 설정 memoryFree (/rpg memory free) 면 모든 칸이 기억 없이.
     */
    public static boolean has(ServerPlayer sp, int slot) {
        if (slot <= 0 || free()) return true;
        return of(sp) > slot;
    }

    /** 서버 전체 — 기억 없이 모든 직업 스킬 칸 (관리자 /rpg memory free) */
    public static boolean free() {
        return mmorpg.fabric.ServerSettings.flag("memoryFree");
    }

    /** 관리자 명령어: 가진 기억 수를 n (0 ~ 5) 으로 */
    public static void set(ServerPlayer sp, int n) {
        int v = Math.max(0, Math.min(MAX, n));
        CACHE.put(sp.getUUID(), v);
        Props.set(sp, KEY, String.valueOf(v));
        levelCheck(sp);
    }

    /** 끝낸 이야기 단계에서 얻은 기억 수 */
    static int fromStory(ServerPlayer sp) {
        Map<String, Quest.Entry> st = Quests.stateOf(sp);
        int n = 0;
        String[] s = steps();
        for (int i = 0; i < s.length; i++) {
            Quest.Entry e = st.get(s[i]);
            if (e != null && e.c > 0) n = i + 1;
        }
        return n;
    }

    /** 이 레벨로 열리는 칸 수 */
    static int slotsByLevel(double lv) {
        int n = 0;
        for (int i = 0; i < MAX; i++) if (lv >= Jobs.unlockLevel(i)) n = i + 1;
        return n;
    }

    /** 기억 n (1 ~ 5) 을 얻음 (이미 있으면 그대로). 칸이 바로 열리면 알림 — 열린 칸 번호 (0 ~ 4, 아니면 −1) */
    public static int grant(ServerPlayer sp, int n) {
        int cur = of(sp);
        if (n <= cur) return -1;
        int v = Math.min(MAX, n);
        CACHE.put(sp.getUUID(), v);
        Props.set(sp, KEY, String.valueOf(v));
        int slot = v - 1;
        if (Quests.questLevel(sp) >= Jobs.unlockLevel(slot)) {
            told(sp, slot);
            return slot;
        }
        return -1;
    }

    /** "되찾은 힘이 몸에 맞는다" (칸이 열림 — 한 번) */
    static void told(ServerPlayer sp, int slot) {
        String key = "rpg:memory_told";
        String raw = Props.get(sp, key);
        int was = raw == null ? -1 : Integer.parseInt(raw.trim());
        if (slot <= was) return;
        Props.set(sp, key, String.valueOf(slot));
        Notify.title(sp, "§e되찾은 힘이 몸에 맞는다", "§7직업 스킬 " + (slot + 1) + "번째 칸 §8(⇧" + "RZVBY".charAt(slot) + ")", 10, 60, 20);
        SkillFx.playFor(sp, "random.levelup", 0.8, 0.7);
    }

    /** 레벨이 올라 칸이 열렸는지 살핌 (StoryFlow — 몇 초마다) */
    public static void levelCheck(ServerPlayer sp) {
        int n = of(sp);
        if (n <= 0) return;
        double lv = Quests.questLevel(sp);
        int open = -1;
        for (int i = 0; i < n; i++) if (lv >= Jobs.unlockLevel(i)) open = i;
        if (open < 0) return;
        String raw = Props.get(sp, "rpg:memory_told");
        int was = raw == null ? -1 : Integer.parseInt(raw.trim());
        // 처음 읽은 사람 (이 판 전) 은 이미 열린 칸을 알리지 않음
        if (raw == null) {
            Props.set(sp, "rpg:memory_told", String.valueOf(open));
            return;
        }
        if (open > was) told(sp, open);
    }

    /** 시험 · /questreset: 기억을 0 으로 */
    public static void reset(ServerPlayer sp) {
        CACHE.put(sp.getUUID(), 0);
        Props.set(sp, KEY, "0");
        Props.set(sp, "rpg:memory_told", "-1");
    }

    /** 나간 사람 캐시 */
    public static void forget(UUID id) {
        CACHE.remove(id);
    }
}
