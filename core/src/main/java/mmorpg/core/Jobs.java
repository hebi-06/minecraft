package mmorpg.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 직업 (0.27.0 — 자바 전용, 사용자 "직업 11종 넣을 거임"): 직업마다 무기 · 적용 스탯 · 특성 · 직업 스킬 다섯 (칸 ⇧R · ⇧Z · ⇧V · ⇧B · ⇧Y).
 * 데이터는 {@code /mmorpg/jobs.json}. 순수 계산 (서버 · 클라이언트 · 코어 시험이 같이 씀): 직업 위력 P, 칸 해금 레벨, 지속 보정, 마검사 「마력 검술」
 * 의 요구 · 피해 스탯.
 *
 * <ul>
 * <li>직업 스킬 피해 = P × 배율 × 지속 보정. P = 레벨 기본값 (룬과 같은 {@link Runes#runeLevelBase} — 최고 레벨) × (1 + 적용 스탯 × perPoint),
 * 적용 스탯 = 직업 stats 의 합 (계수 1 — 40렙 의도한 빌드면 모든 직업이 125 → P 42)</li>
 * <li>지속 보정은 룬 (0.26.0 RUNE_SPREAD) 과 같은 단계 · 보너스 — 스킬마다 t (쓴 때부터 마지막 피해까지의 틱) · zone</li>
 * <li>0.31.0 직업 스킬 강화 (upgrade): 스킬마다 0 ~ 5단계, 계수 = 1 + 0.1 × 단계 — 위력 P 와 스킬의 up 키 (회복 · 보호막 · 평타 강화 값 · 지속) 에
 * 곱함. 단계마다 필요한 최고 레벨 · 골드 · 아이템 ({@link #upStep})</li>
 * </ul>
 */
public final class Jobs {
    private Jobs() {}

    public static final String RESOURCE = "/mmorpg/jobs.json";
    /** 칸 수 (⇧R · ⇧Z · ⇧V · ⇧B · ⇧Y) */
    public static final int SLOTS = 5;

    /**
     * 직업 스킬 하나
     *
     * @param slot  칸 (0 ~ 4)
     * @param id    스킬 id (구현이 있는 직업만 — 없으면 "")
     * @param cd    재사용 대기 (초)
     * @param total 과녁 하나의 배율 합 (없으면 0 — 태세 · 회복)
     * @param def   스킬의 정의 그대로 (스킬마다 쓰는 수치)
     */
    public record Skill(int slot, String id, String name, double cd, double total, String desc, Obj def) {
        /** 재사용 대기 (틱) */
        public int cooldownTicks() {
            return (int) Math.round(cd * 20);
        }

        /** 수치 (없으면 fallback) */
        public double num(String key, double fallback) {
            return def.numOr(key, fallback);
        }
    }

    /** 특성 (이름 · 최대 · 풀이 · 정의 그대로) */
    public record Trait(String name, int max, String desc, Obj def) {}

    /**
     * 직업 하나
     *
     * @param weapons 직업 스킬을 쓸 수 있는 무기 종류 (Weapons 의 type)
     * @param stats   적용 스탯 (합)
     * @param rune    전용 룬 계열 (없으면 null)
     * @param ready   스킬이 들어간 직업 (전직 창에서 고를 수 있음)
     * @param scale   검사 대비 직업 스킬 세기
     * @param color   피해 숫자 · 연출 색 두 빛 [[r, g, b], [r, g, b]] (0 ~ 1)
     * @param base    0.51.0 1차 직업 id (1차 직업은 제 id — 2차 직업은 그 1차 직업)
     * @param path    0.51.0 2차 전직의 길 ("" = 1차 · awaken 각성 · invert 반전)
     */
    public record Job(String id, String name, List<String> weapons, List<String> stats, String rune, boolean ready, double scale,
            String role, String line, double[][] color, Trait trait, List<Skill> skills, String base, String path) {
        /** 0.51.0 2차 직업인지 */
        public boolean advanced() {
            return path != null && !path.isEmpty();
        }

        /** 보이는 이름 = 직업 이름 ("검사" · "소드마스터") — 0.51.0 의 이명(직업명) 표기는 지움 (사용자 2026-11-05 "이명을 지우고 다시 직업 이름만") */
        public String display() {
            return name;
        }

        /** 칸 i 의 스킬 (없으면 null) */
        public Skill skill(int slot) {
            return slot >= 0 && slot < skills.size() ? skills.get(slot) : null;
        }

        /** 스킬 id 로 (없으면 null) */
        public Skill skill(String id) {
            for (Skill s : skills) if (s.id().equals(id)) return s;
            return null;
        }

        /** 이 무기 종류로 직업 스킬을 쓸 수 있는지 */
        public boolean usesWeapon(String type) {
            return type != null && weapons.contains(type);
        }

        /** 무기 이름 ("칼 · 마검") */
        public String weaponText() {
            List<String> names = new ArrayList<>();
            for (String w : weapons) {
                Obj t = Rules.get().obj("TYPES").objOrNull(w);
                names.add(t == null ? w : t.str("name"));
            }
            return String.join(" · ", names);
        }

        /** 적용 스탯 이름 ("힘" · "마력 + 힘") */
        public String statText() {
            // 2026-12-05 스탯 역할 2판 (StatRoles): 직업 계수 스탯 — 마력 (마법) · 체력 (물리) · 힘 (물리). 5판: 성장 곡선이 있으면 "· 후반 지향" · "· 초반 지향"
            if (StatRoles.enabled()) {
                String g = StatRoles.growthText(this);
                return Stats.info(StatRoles.coefStat(this)).str("name") + (StatRoles.isMagicJob(this) ? " (마법)" : " (물리)") + (g == null ? "" : " · " + g);
            }
            List<String> names = new ArrayList<>();
            for (String s : stats) names.add(Stats.info(s).str("name"));
            return String.join(" + ", names);
        }
    }

    /** 0.31.0 강화 재료 하나 (아이템 id — "rpg:loot_troll" · 수) */
    public record UpItem(String id, int count) {}

    /**
     * 0.31.0 강화 한 단계 (그 단계로 올리는 값)
     *
     * @param to    올라가는 단계 (1 ~ max)
     * @param level 필요한 최고 레벨
     * @param gold  골드
     * @param items 아이템 (가방에서)
     */
    public record UpStep(int to, int level, int gold, List<UpItem> items) {}

    /**
     * 0.31.0 강화가 곱하는 스킬 값 하나 (jobs[].skills[].up)
     *
     * @param key   스킬 정의의 값 이름 (heal · shield · echo · dur …)
     * @param name  창 · 툴팁에 쓰는 이름
     * @param fmt   글자 모양: pct (0.35 → 35%) · pctp (0.2 → +20%p) · x (0.93 → ×0.93) · sec (틱 160 → 8초)
     * @param bonus 1 을 넘는 몫만 곱함 (배율 값 — 암영 첫 공격 ×2.5 → 1 + 1.5 × 계수)
     */
    public record UpKey(String key, String name, String fmt, boolean bonus) {}

    private record Upgrade(int max, double per, List<UpStep> steps) {}

    /**
     * 0.51.0 2차 전직 (jobs.json advance)
     *
     * @param level  2차 전직 레벨 (최고 레벨)
     * @param silver 각성 ↔ 반전 바꾸기 값 (은화 — 처음 2차 전직은 무료)
     * @param dps    2차 직업의 초당 피해 = 1차 × dps (직업 맞춤)
     * @param paths  길 이름 (awaken → 각성 · invert → 반전 — 순서대로)
     * @param jobs   2차 직업 (id → 직업, advance.order 순서)
     * @param upIds  2차 스킬 id → 같은 칸의 1차 스킬 id (직업 스킬 강화 기록)
     * @param jobDps 2차 직업마다 따로 정한 초당 피해 배수 (jobs.json advance.jobs.&lt;id&gt;.dps — 없으면 dps: 2026-11-06 피에로 = 1차와 같음 1.0)
     */
    private record Advance(int level, double silver, double dps, Map<String, String> paths, Map<String, Job> jobs, Map<String, String> upIds,
            Map<String, Double> jobDps) {}

    /**
     * @param dpsAdj 2026-11-17 직업마다 초당 피해 보정 (jobs.json jobs.&lt;id&gt;.dpsAdj · advance.jobs.&lt;id&gt;.dpsAdj — 없으면 1): 딜러의 받는 피해 증가를 뺀 몫
     *               (사용자 "받피증은 딜러들한테 안넣어주고 힐러랑 한정 룬에만"). 1차 직업의 값은 그 직업에만 (2차 직업의 기준 — 1차의 앞 값 — 에는 넣지 않음)
     * @param slotCd 2026-11-17 칸마다 기준 재사용 대기 (jobs.json slotCd — 6 · 12 · 15 · 30 · 60): 재사용 대기를 바꾼 스킬은 피해 × 재사용 ÷ 기준 ({@link #paceMult})
     */
    private record Data(int changeLevel, double changeSilver, double perPoint, int[] unlock, List<String> slotRoles, Map<String, Job> jobs, Upgrade upgrade,
            Map<String, List<UpKey>> upKeys, Advance advance, List<String> hidden, Map<String, Double> dpsAdj, double[] slotCd) {}

    private static final Data DATA = load();

    // ------------------------------------------------------------------ 데이터

    /** 직업 순서 (전직 창) */
    public static List<String> order() {
        return List.copyOf(DATA.jobs().keySet());
    }

    /**
     * 2026-11-14 숨긴 직업인지 (jobs.json hidden — 사용자 "직업을 줄이자" · "둘 다 숨김"): 1차 직업이 숨겨졌으면 그 2차 직업도. 코드 · 데이터는 그대로 —
     * 직업 교관 (카드 · 2차 전직 창) 에서만 빠지고, 그 직업인 사람은 들어올 때 직업을 비움
     */
    public static boolean hidden(String id) {
        Job j = job(id);
        if (j == null) return false;
        return DATA.hidden().contains(j.id()) || j.advanced() && DATA.hidden().contains(j.base());
    }

    /** 숨긴 직업 id (jobs.json hidden 그대로) */
    public static List<String> hiddenIds() {
        return DATA.hidden();
    }

    /** 2026-11-14 직업 교관에 나오는 1차 직업 (order − 숨긴 직업) */
    public static List<String> visibleOrder() {
        return order().stream().filter(id -> !hidden(id)).toList();
    }

    /** 2026-11-14 직업 교관에 나오는 2차 직업 (숨긴 것 빼고 — 없으면 null) */
    public static Job visibleAdvance(String baseId, String path) {
        Job a = advance(baseId, path);
        return a == null || hidden(a.id()) ? null : a;
    }

    /** 2026-11-14 이 1차 직업의 직업 교관에 나오는 2차 직업들 (숨긴 것 빼고) */
    public static List<Job> visibleAdvancedOf(String baseId) {
        return advancedOf(baseId).stream().filter(a -> !hidden(a.id())).toList();
    }

    private static List<String> weaponTypes;

    /**
     * 2026-12-31 지금 고를 수 있는 직업 (숨긴 직업 빼고 — 1차와 그 2차) 이 쓰는 무기 종류, 종류 차례 (칼 · 단검 · 도끼 · 활 · 완드 · 망치 · 홀). 사용자 "대장간이나 상점에
     * 쓰지 않는 직업들 없애주고": 무기 상점 · 대장장이 제작은 이 종류만 (숨긴 수호기사 · 마검사 · 창술사 · 사신의 방패 · 마검 · 창 · 낫 은 없음). 아이템 · 규칙은 그대로 —
     * jobs.json 의 hidden 에서 빼면 그 직업의 무기도 저절로 돌아옴
     */
    public static List<String> weaponTypes() {
        if (weaponTypes == null) {
            List<String> used = new ArrayList<>();
            for (String id : visibleOrder()) {
                used.addAll(job(id).weapons());
                for (Job a : visibleAdvancedOf(id)) used.addAll(a.weapons());
            }
            weaponTypes = Weapons.allTypes().stream().filter(used::contains).toList();
        }
        return weaponTypes;
    }

    /** 모든 직업 (순서대로) */
    public static List<Job> all() {
        return List.copyOf(DATA.jobs().values());
    }

    /** 직업 (없으면 null — 빈 id 도 null). 0.51.0 2차 직업 id 도 (swordmaster · bloodknight) */
    public static Job job(String id) {
        if (id == null || id.isEmpty()) return null;
        Job j = DATA.jobs().get(id);
        return j != null ? j : DATA.advance().jobs().get(id);
    }

    /** 이름 · id 로 직업 찾기 (명령어 — "검사" · "swordsman" · 0.51.0 "소드마스터" · "swordmaster") */
    public static Job find(String nameOrId) {
        if (nameOrId == null) return null;
        String w = nameOrId.trim();
        Job j = job(w);
        if (j != null) return j;
        for (Job x : DATA.jobs().values()) if (x.name().equals(w)) return x;
        for (Job x : DATA.advance().jobs().values()) if (x.name().equals(w)) return x;
        return null;
    }

    // ------------------------------------------------------------------ 0.51.0 2차 전직 (각성 · 반전)

    /** 모든 2차 직업 (advance.order 순서) */
    public static List<Job> allAdvanced() {
        return List.copyOf(DATA.advance().jobs().values());
    }

    /** 이 1차 직업의 2차 직업들 (각성 · 반전 순서 — 없으면 빈 목록) */
    public static List<Job> advancedOf(String baseId) {
        List<Job> out = new ArrayList<>();
        for (String p : DATA.advance().paths().keySet()) {
            Job a = advance(baseId, p);
            if (a != null) out.add(a);
        }
        return List.copyOf(out);
    }

    /** 1차 직업 baseId 의 길 path (awaken · invert) 2차 직업 (없으면 null) */
    public static Job advance(String baseId, String path) {
        if (baseId == null || path == null) return null;
        // 2026-12-25 한 1차의 같은 길이 둘이면 (팔라딘 반전: 숨긴 타이런트 · 수호기사에서 옮겨 온 다크 나이트) 보이는 쪽 — 다 숨겼으면 앞의 것
        Job first = null;
        for (Job a : DATA.advance().jobs().values()) {
            if (!a.base().equals(baseId) || !a.path().equals(path)) continue;
            if (!hidden(a.id())) return a;
            if (first == null) first = a;
        }
        return first;
    }

    /** 이 직업의 1차 직업 (1차면 그대로 · 없으면 null) */
    public static Job baseOf(Job j) {
        return j == null ? null : j.advanced() ? job(j.base()) : j;
    }

    /** 2차 전직 레벨 (최고 레벨 — 50) */
    public static int advanceLevel() {
        return DATA.advance().level();
    }

    /** 각성 ↔ 반전 바꾸기 값 (은화 — 처음 2차 전직은 무료) */
    public static double switchSilver() {
        return DATA.advance().silver();
    }

    /** 2차 직업의 초당 피해 배수 (1차 × 1.2) */
    public static double advanceDps() {
        return DATA.advance().dps();
    }

    /** 그 2차 직업의 초당 피해 배수 (직업이 따로 정한 dps — 없으면 {@link #advanceDps()}, 1차 직업이면 1) */
    public static double advanceDps(Job a) {
        if (a == null || !a.advanced()) return 1;
        return DATA.advance().jobDps().getOrDefault(a.id(), DATA.advance().dps());
    }

    /** 길 이름 (awaken → 각성 · invert → 반전 · 그 밖은 "") */
    public static String pathName(String path) {
        return path == null ? "" : DATA.advance().paths().getOrDefault(path, "");
    }

    /** 길 순서 (awaken · invert) */
    public static List<String> paths() {
        return List.copyOf(DATA.advance().paths().keySet());
    }

    /** 직업 스킬 강화 기록의 열쇠: 2차 스킬은 같은 칸의 1차 스킬 id (단계가 이어짐), 나머지는 그대로 */
    public static String upId(String skillId) {
        if (skillId == null) return null;
        return DATA.advance().upIds().getOrDefault(skillId, skillId);
    }

    /** 전직 레벨 */
    public static int changeLevel() {
        return DATA.changeLevel();
    }

    /** 직업 바꾸기 값 (실버 — 처음 고를 때는 무료) */
    public static double changeSilver() {
        return DATA.changeSilver();
    }

    /** 적용 스탯 1포인트당 위력 */
    public static double perPoint() {
        return DATA.perPoint();
    }

    /** 칸 i 가 열리는 레벨 */
    public static int unlockLevel(int slot) {
        return slot >= 0 && slot < DATA.unlock().length ? DATA.unlock()[slot] : Integer.MAX_VALUE;
    }

    /** 칸 i 가 이 레벨 (최고 레벨) 에서 열렸는지 */
    public static boolean unlocked(int slot, double level) {
        return level >= unlockLevel(slot);
    }

    /** 칸의 역할 이름 (연계기 · 이동 · 방어 · 광역 · 태세 · 강화 · 궁극기) */
    public static String slotRole(int slot) {
        return slot >= 0 && slot < DATA.slotRoles().size() ? DATA.slotRoles().get(slot) : "";
    }

    /**
     * 0.51.0 스킬의 칸 역할 이름: 단일 직업의 3번 칸 (광역 칸의 스킬이 한 적만 침 — a single) 은 "주력" (재설계안 2판 기준 8 — 칸 이름만), 나머지는 칸의 역할
     */
    public static String slotRole(Skill k) {
        if (k == null) return "";
        if (k.slot() == 2 && "single".equals(areaKind(k))) return "주력";
        return slotRole(k.slot());
    }

    // ------------------------------------------------------------------ 위력

    /** 직업 적용 스탯 = stats 의 합 (유효 스탯 — 장비 · 룬 버프 포함, 룬과 같음) */
    public static double applied(Job j, Map<String, Double> s) {
        if (j == null) return 0;
        double sum = 0;
        for (String k : j.stats()) sum += Stats.get(s, k);
        return sum;
    }

    /** 직업 위력 P = 레벨 기본값 (최고 레벨 lvmax — 룬과 같음) × (1 + 적용 스탯 × perPoint) */
    public static double power(Job j, Map<String, Double> s) {
        return power(j, s, null);
    }

    /**
     * 직업 위력. 2026-12-05 스탯 역할 2판 (StatRoles): 1 + 직업 계수 스탯 × rate (탱커 체력 · 힐러 · 마법 마력 · 나머지 힘 — 1.5% · 2%). 규칙이 없으면 예전 그대로
     * (직업 적용 스탯의 합 × perPoint). w 는 2판부터 쓰지 않음 (1판 요구 체력 몫)
     */
    public static double power(Job j, Map<String, Double> s, Weapon w) {
        if (StatRoles.enabled()) return Runes.runeLevelBase(Stats.get(s, "lvmax")) * StatRoles.jobPower(s, j);
        return Runes.runeLevelBase(Stats.get(s, "lvmax")) * (1 + applied(j, s) * perPoint());
    }

    // ------------------------------------------------------------------ 0.26.0 지속 보정 (룬과 같은 규칙 — 0.50.0 부터 직업 맞춤의 기준)

    private static final Obj SPREAD = Rules.get().root().has("RUNE_SPREAD") ? Rules.get().obj("RUNE_SPREAD") : null;

    /**
     * 0.26.0 지속 보정 단계 (쓴 때부터 마지막 피해까지 t — null = 한방 · 표에 t 없음): short · long · zone · zoneLong. 0.50.0 부터 피해에는
     * {@link #damageScale} (선딜 · 첫 피해부터의 지속 · 유틸 · 직업 맞춤) 을 쓰고, 이 값은 직업 맞춤의 기준 (지금의 초당 피해) 으로만 씀
     */
    public static String spreadKind(Skill k) {
        if (SPREAD == null || k == null || !k.def().has("t")) return null;
        double t = k.def().num("t");
        if (k.def().truthy("zone")) return t > SPREAD.num("zoneLong") ? "zoneLong" : "zone";
        if (t <= SPREAD.num("instant")) return null;
        return t > SPREAD.num("short") ? "long" : "short";
    }

    /** 지속 보정 배율 (1 + 단계의 bonus — 한방이면 1) */
    public static double spreadMult(Skill k) {
        String kind = spreadKind(k);
        return kind == null ? 1 : 1 + SPREAD.obj("bonus").num(kind);
    }

    /** 한 번 쓸 때 과녁 하나의 피해 (P × 배율 합 × 피해 배율 {@link #damageScale} — 조건 보너스 빼고) */
    public static double totalDamage(Skill k, double power) {
        return k == null ? 0 : power * k.total() * damageScale(k);
    }

    // ------------------------------------------------------------------ 0.50.0 유틸 값 · 시간 보정 · 직업 맞춤 (룬 0.49.0 과 같은 값)

    /*
     * 0.50.0 직업 스킬 재설계 (사용자 "룬에서 계수 바꿨던 거처럼 유틸에 따라서 계수 바꾸는걸 똑같이", 고른 것: 직업 안에서 나눔): 스킬마다 jobs.json 의
     * t (쓴 때부터 마지막 피해까지의 틱) · w (첫 피해까지 — 선딜) · zone · u (유틸 — RUNE_SPREAD.utils 의 이름). 피해 배율 = (1 − 유틸 값 합) × 시간 보정
     * × 직업 맞춤. 직업 맞춤 = 직업의 초당 피해 (쿨마다 세기 — 피해 스킬만) 를 0.26.0 지속 보정 때와 같게 두는 값: 유틸이 무거운 스킬은 덜, 가벼운
     * 스킬은 더. 태세 · 회복 · 보호막만 하는 스킬 (배율 합 0) 은 1. 대조 시험 (rules.json 만 — RUNE_SPREAD 없음) 이면 모두 1
     */

    /** 선딜 틱 (쓴 때부터 첫 피해까지 — windup.min 틱 미만은 0, t 가 없으면 0) */
    public static int windupTicks(Skill k) {
        if (SPREAD == null || k == null || !k.def().has("t")) return 0;
        double w = k.def().numOr("w", 0);
        return w >= SPREAD.obj("windup").num("min") ? (int) w : 0;
    }

    /** 선딜 보정 (틱마다 windup.perTick — 0.5초 +10%, 최대 windup.max) */
    public static double windupBonus(Skill k) {
        return SPREAD == null ? 0 : Math.min(SPREAD.obj("windup").num("max"), windupTicks(k) * SPREAD.obj("windup").num("perTick"));
    }

    /** 0.50.0 지속 단계 (첫 피해부터 마지막 피해까지 d = t − w — null = 한방): short · long · zone · zoneLong ({@link Runes#spreadKind} 와 같음) */
    public static String timeKind(Skill k) {
        if (SPREAD == null || k == null || !k.def().has("t")) return null;
        double d = Math.max(0, k.def().num("t") - windupTicks(k));
        if (k.def().truthy("zone")) return d > SPREAD.num("zoneLong") ? "zoneLong" : "zone";
        if (d <= SPREAD.num("instant")) return null;
        return d > SPREAD.num("short") ? "long" : "short";
    }

    /** 지속 보정 (단계의 bonus — 한방이면 0) */
    public static double timeBonus(Skill k) {
        String kind = timeKind(k);
        return kind == null ? 0 : SPREAD.obj("bonus").num(kind);
    }

    /** 시간 보정 = min(cap, (1 + 선딜) × (1 + 지속)) — 표가 없으면 1 */
    public static double timeMult(Skill k) {
        if (SPREAD == null) return 1;
        return Math.min(SPREAD.numOr("cap", Double.POSITIVE_INFINITY), (1 + windupBonus(k)) * (1 + timeBonus(k)));
    }

    /** 시간 보정이 상한에 닿았는지 */
    public static boolean timeCapped(Skill k) {
        return SPREAD != null && SPREAD.has("cap") && (1 + windupBonus(k)) * (1 + timeBonus(k)) > SPREAD.num("cap") + 1e-9;
    }

    /** 스킬의 유틸 (RUNE_SPREAD.utils 의 이름 — 적은 순서) */
    public static List<String> utils(Skill k) {
        if (k == null || !k.def().has("u")) return List.of();
        List<String> out = new ArrayList<>();
        for (Object o : k.def().list("u")) out.add(String.valueOf(o));
        return List.copyOf(out);
    }

    /** 유틸 값 합 (깎는 몫 — 최대 utilMax). 배율 합이 없는 스킬 (태세 · 지원) 은 0 */
    public static double utilCost(Skill k) {
        if (SPREAD == null || k == null || k.total() <= 0) return 0;
        double sum = 0;
        for (String u : utils(k)) sum += SPREAD.obj("utils").obj(u).num("cost");
        return Math.min(SPREAD.numOr("utilMax", 1), sum);
    }

    /** 유틸 이름 ("기절 0.7초") */
    public static String utilName(String key) {
        Obj u = SPREAD == null ? null : SPREAD.obj("utils").objOrNull(key);
        return u == null ? key : u.str("name");
    }

    private static final Map<String, Double> NORM = norms();

    /**
     * 직업마다 직업 맞춤 = Σ (배율 합 × 0.26.0 지속 보정 ÷ 쿨) ÷ Σ (배율 합 × (1 − 유틸) × 시간 보정 ÷ 쿨) — 피해 스킬만. 0.51.0 2차 직업은 1차의 앞 값 (Σ 배율 합 ×
     * 지속 보정 ÷ 쿨 — 1차의 초당 피해) × advance.dps ÷ 2차의 뒤 값 (1차보다 20% — 각성 = 반전)
     */
    private static Map<String, Double> norms() {
        Map<String, Double> out = new LinkedHashMap<>();
        Map<String, Double> was = new LinkedHashMap<>();
        for (Job j : DATA.jobs().values()) {
            double w = wasOf(j), now = nowOf(j);
            was.put(j.id(), w); // 2차 직업의 기준 — 1차 직업의 보정 (dpsAdj) 은 넣지 않음
            out.put(j.id(), SPREAD == null || now <= 0 ? 1.0 : w * dpsAdj(j) / now);
        }
        for (Job a : DATA.advance().jobs().values()) {
            double now = nowOf(a);
            double w = was.getOrDefault(a.base(), 0.0) * advanceDps(a) * dpsAdj(a); // 2026-11-06 피에로 (탱커) 는 1차와 같은 1.0
            out.put(a.id(), SPREAD == null || now <= 0 || w <= 0 ? 1.0 : w / now);
        }
        return Map.copyOf(out);
    }

    /**
     * Σ (배율 합 × 0.26.0 지속 보정 ÷ 칸의 기준 쿨) — 피해 스킬만 (직업 맞춤의 기준: 1차 직업의 초당 피해 — 태세 칸 몫 스킬은 뺌). 2026-11-17 쿨을 바꾼 스킬은
     * 피해도 쿨에 비례 ({@link #paceMult}) 하므로 기준 쿨로 셈 (초당 피해 그대로)
     */
    private static double wasOf(Job j) {
        double sum = 0;
        for (Skill k : j.skills()) if (k.total() > 0 && k.cd() > 0 && !stanceBudget(k)) sum += k.total() * spreadMult(k) / baseCd(k);
        return sum;
    }

    /** Σ (배율 합 × (1 − 유틸) × 시간 보정 ÷ 칸의 기준 쿨) — 피해 스킬만 (태세 칸 몫 스킬은 뺌) */
    private static double nowOf(Job j) {
        double sum = 0;
        for (Skill k : j.skills()) if (k.total() > 0 && k.cd() > 0 && !stanceBudget(k)) sum += k.total() * (1 - utilCost(k)) * timeMult(k) / baseCd(k);
        return sum;
    }

    /**
     * 2026-12-27 게임에 보이는 스킬 설명 (직업의 서 · 툴팁): 설명 끝에 붙은 기획 메모 (" 롤: 제드 W" · " 롤에 없는 장치" — 만들 때 참고한 다른 게임의 이름) 를 뗌
     * (사용자 지침: 게임 안에 다른 게임 이름을 넣지 않음). jobs.json 의 글은 그대로 (기획 기록)
     */
    public static String playDesc(String desc) {
        if (desc == null) return "";
        return desc.replaceFirst("\\s+롤(:|에 없는).*$", "").stripTrailing();
    }

    /** 2026-11-17 칸의 기준 재사용 대기 (jobs.json slotCd — 칸 밖이면 그 스킬의 쿨) */
    public static double baseCd(Skill k) {
        if (k == null) return 0;
        return k.slot() >= 0 && k.slot() < DATA.slotCd().length ? DATA.slotCd()[k.slot()] : k.cd();
    }

    /**
     * 2026-11-17 재사용 비례 (사용자 "직업들 쿨도 줄이거나 늘려도 됨 대신 그만큼 딜 좀 높여줘야 함"): 쿨 ÷ 칸의 기준 쿨 — 쿨이 길면 한 번의 피해가 그만큼 큼 (초당
     * 피해는 그대로). 피해가 없는 스킬은 1
     */
    public static double paceMult(Skill k) {
        if (k == null || k.total() <= 0 || k.cd() <= 0) return 1;
        double b = baseCd(k);
        return b > 0 ? k.cd() / b : 1;
    }

    /** 2026-11-17 직업의 초당 피해 보정 (jobs.json dpsAdj — 없으면 1): 받는 피해 증가를 뺀 딜러의 몫 */
    public static double dpsAdj(Job j) {
        return j == null ? 1 : DATA.dpsAdj().getOrDefault(j.id(), 1.0);
    }

    /**
     * 0.51.0 태세 칸 몫의 피해 스킬 (jobs.json budget "stance" — 사용자 "직업 중에 구지 강화 시키면 어색한 애들은 빼자" · "딜링기도 괜찮고 버프기도 괜찮고"): 4번
     * 칸의 몸 · 평타 강화 대신 넣은 피해 스킬. 배율 합 = 태세 칸 몫 (검사 기준 초당 0.4 × 세기 — 30초면 12 × 세기, job-design.md 칸 틀) 이고 직업 맞춤
     * (wasOf · nowOf) 에서 뺌 — 강화 스킬이 직업 맞춤 밖이던 것과 같아서 다른 스킬 · 2차 기준 (1차 × 1.2) 이 그대로
     */
    public static boolean stanceBudget(Skill k) {
        return k != null && "stance".equals(k.def().strOrNull("budget"));
    }

    /** 직업 맞춤 (직업의 초당 피해를 지금 그대로 두는 값 — 직업이 없으면 1) */
    public static double jobNorm(Job j) {
        return j == null ? 1 : NORM.getOrDefault(j.id(), 1.0);
    }

    /** 이 스킬의 직업 (없으면 null — 0.51.0 2차 직업의 스킬이면 그 2차 직업) */
    public static Job jobOf(Skill k) {
        if (k == null) return null;
        for (Job j : DATA.jobs().values()) if (j.skills().contains(k)) return j;
        for (Job j : DATA.advance().jobs().values()) if (j.skills().contains(k)) return j;
        return null;
    }

    /**
     * 0.50.0 범위 단계 (jobs.json 스킬의 a — 룬과 같은 표 RUNE_SPREAD.area): single 한 적만 · narrow 맞는 넓이 30칸² 이하 · null 그보다 넓음.
     * 배율 합이 없는 스킬은 null
     */
    public static String areaKind(Skill k) {
        if (k == null || k.total() <= 0) return null;
        return k.def().strOrNull("a");
    }

    /** 범위 보정 (단일 +15% · 좁은 범위 +8% — 없으면 1) */
    public static double areaMult(Skill k) {
        return SPREAD == null ? 1 : Runes.areaMult(areaKind(k));
    }

    /**
     * 피해 배율 = (1 − 유틸 값 합) × 시간 보정 × 직업 맞춤 × 범위 보정 — 직업 스킬을 쓸 때 위력 P 에 곱함 (툴팁의 과녁 하나 피해도). 범위 보정은 직업 맞춤
     * 밖 (사용자 "그 스킬만 오름" — 단일 · 좁은 스킬이 많은 직업은 초당 피해가 오름, 직업 맞춤은 범위 보정 없이 셈). 배율 합이 없는 스킬 (태세 ·
     * 회복 · 보호막) · 대조 시험이면 1. 2026-11-17 × 재사용 비례 ({@link #paceMult} — 쿨을 바꾼 스킬)
     */
    public static double damageScale(Skill k) {
        if (SPREAD == null || k == null || k.total() <= 0) return 1;
        return (1 - utilCost(k)) * timeMult(k) * jobNorm(jobOf(k)) * areaMult(k) * elementMult(k) * paceMult(k);
    }

    /** 2026-11-07 이 스킬의 원소 (jobs.json elem — 불 · 물 · 전기 · 얼음 · 바위 · multi, 무속성이면 null) */
    public static String element(Skill k) {
        return k == null ? null : Elements.of(k.def());
    }

    /**
     * 2026-11-07 원소 배율 (원소 스킬 1 − tax · 무속성 1 — 사용자 "무속성 … 원소 부착 스킬보다 좀 더 쎈 대신에 원소 반응을 못 줌"). 직업 맞춤 밖 (원소 스킬이 많은 직업은
     * 초당 피해가 그만큼 낮음 — 반응으로 채움)
     */
    public static double elementMult(Skill k) {
        return Elements.mult(element(k));
    }

    /** 툴팁 한 줄 ("유틸 −25% · 시간 +10% · 단일 +15% · 직업 맞춤 ×1.48 포함") — 피해 배율이 1 이면 null */
    public static String scaleNote(Skill k) {
        if (SPREAD == null || k == null || k.total() <= 0) return null;
        List<String> parts = new ArrayList<>();
        double c = utilCost(k);
        if (c > 1e-9) parts.add("유틸 −" + Math.round(c * 100) + "%");
        double t = timeMult(k);
        if (t > 1 + 1e-9) parts.add("시간 +" + Math.round((t - 1) * 100) + "%");
        double a = areaMult(k);
        if (a > 1 + 1e-9) parts.add(Runes.areaName(areaKind(k)) + " +" + Math.round((a - 1) * 100) + "%");
        double n = jobNorm(jobOf(k));
        if (Math.abs(n - 1) > 0.005) parts.add("직업 맞춤 ×" + Js.str(Math.round(n * 100) / 100.0));
        double pace = paceMult(k);
        if (Math.abs(pace - 1) > 0.005) parts.add("재사용 " + Js.str(k.cd()) + "초 ×" + Js.str(Math.round(pace * 100) / 100.0)); // 2026-11-17 쿨에 비례
        String el = Elements.notePlain(element(k));
        if (el != null) parts.add(el);
        return parts.isEmpty() ? null : String.join(" · ", parts) + " 포함";
    }

    // ------------------------------------------------------------------ 0.31.0 직업 스킬 강화 (upgrade)

    /** 가장 높은 강화 단계 */
    public static int upMax() {
        return DATA.upgrade().max();
    }

    /** 단계마다 더하는 계수 (0.1 — 룬 돌파 1돌과 같음) */
    public static double upPer() {
        return DATA.upgrade().per();
    }

    /** 단계를 0 ~ max 로 자름 */
    public static int upClamp(int level) {
        return Math.max(0, Math.min(upMax(), level));
    }

    /** 강화 계수 = 1 + per × 단계 (0단계 1 · 5단계 1.5) */
    public static double upMult(int level) {
        return 1 + upPer() * upClamp(level);
    }

    /** 단계 to (1 ~ max) 로 올리는 값 (없으면 null) */
    public static UpStep upStep(int to) {
        List<UpStep> steps = DATA.upgrade().steps();
        return to >= 1 && to <= steps.size() ? steps.get(to - 1) : null;
    }

    /** 단계 to 에 필요한 최고 레벨 (없는 단계는 Integer.MAX_VALUE) */
    public static int upLevel(int to) {
        UpStep s = upStep(to);
        return s == null ? Integer.MAX_VALUE : s.level();
    }

    /** 강화가 곱하는 스킬 값들 (없으면 빈 목록 — 그 스킬은 위력 P 로만 세짐) */
    public static List<UpKey> upKeys(Skill k) {
        if (k == null) return List.of();
        List<UpKey> l = DATA.upKeys().get(k.id());
        return l == null ? List.of() : l;
    }

    /** 이 값이 강화로 곱해지는지 (아니면 null) */
    public static UpKey upKey(Skill k, String key) {
        for (UpKey u : upKeys(k)) if (u.key().equals(key)) return u;
        return null;
    }

    /** 강화 단계 level 의 값: 그 스킬의 up 키면 base × 계수 (bonus 면 1 + (base − 1) × 계수), 아니면 base 그대로 */
    public static double upValue(Skill k, String key, double base, int level) {
        UpKey u = upKey(k, key);
        if (u == null || level <= 0) return base;
        double m = upMult(level);
        return u.bonus() ? 1 + (base - 1) * m : base * m;
    }

    /** 위력 (P) 줄을 보이는지: 피해가 있는 스킬 (total > 0) 이거나 up 키가 없는 스킬 (창벽처럼 위력으로만 세짐) */
    public static boolean upShowsPower(Skill k) {
        return k != null && (k.total() > 0 || upKeys(k).isEmpty());
    }

    /** 값 글자 (UpKey.fmt): pct 35% · pctp +20%p · x ×0.93 · sec 8초 */
    public static String upFormat(UpKey u, double v) {
        return switch (u.fmt()) {
            case "pct" -> Js.str(round(v * 100, Math.abs(v) < 0.1 ? 2 : 1)) + "%"; // 10% 아래는 소수 둘째 (성가 1.65%)
            case "pctp" -> "+" + Js.str(round(v * 100, 1)) + "%p";
            case "sec" -> Js.str(round(Math.round(v) / 20.0, 2)) + "초";
            default -> "×" + Js.str(round(v, 2));
        };
    }

    /** 단계 from → to 에서 바뀌는 것 ("위력 ×1.2 → ×1.3" · "두 번째 베기 42% → 45.5%") — 피해 스킬은 위력 줄이 먼저 */
    public static List<String> upLines(Skill k, int from, int to) {
        List<String> out = new ArrayList<>();
        if (k == null) return out;
        if (upShowsPower(k)) out.add("위력 ×" + Js.str(round(upMult(from), 2)) + " → ×" + Js.str(round(upMult(to), 2)));
        for (UpKey u : upKeys(k)) {
            double base = k.num(u.key(), 0);
            out.add(u.name() + " " + upFormat(u, upValue(k, u.key(), base, from)) + " → " + upFormat(u, upValue(k, u.key(), base, to)));
        }
        return out;
    }

    /** 지금 단계의 것 ("위력 ×1.3" · "두 번째 베기 45.5%") */
    public static List<String> upNow(Skill k, int level) {
        List<String> out = new ArrayList<>();
        if (k == null) return out;
        if (upShowsPower(k)) out.add("위력 ×" + Js.str(round(upMult(level), 2)));
        for (UpKey u : upKeys(k)) out.add(u.name() + " " + upFormat(u, upValue(k, u.key(), k.num(u.key(), 0), level)));
        return out;
    }

    /** 별 (단계만큼 ★, 나머지 ☆ — 다섯 칸) */
    public static String upStars(int level) {
        int n = upClamp(level);
        return "★".repeat(n) + "☆".repeat(Math.max(0, upMax() - n));
    }

    private static double round(double v, int places) {
        double p = Math.pow(10, places);
        return Math.round(v * p + (v >= 0 ? 1e-9 : -1e-9)) / p;
    }

    // ------------------------------------------------------------------ 마검사 「마력 검술」 (특성 magicSword)

    /**
     * 이 직업의 마력 검술 정의 (특성 magicSword — 0.51.0 2차 직업은 제 특성에 없으면 1차 직업의 것: 룬 스미스 · 소드 콜러도 마검사의 칼 규칙)
     */
    private static Obj magicSwordDef(Job j) {
        if (j == null) return null;
        Obj ms = j.trait() == null ? null : j.trait().def().objOrNull("magicSword");
        if (ms == null && j.advanced()) {
            Job b = baseOf(j);
            if (b != null && b != j && b.trait() != null) ms = b.trait().def().objOrNull("magicSword");
        }
        return ms;
    }

    /** 마력 검술이 이 무기 종류에 걸리는지 */
    public static boolean magicSword(Job j, String weaponType) {
        Obj ms = magicSwordDef(j);
        if (ms == null || weaponType == null) return false;
        for (Object w : ms.list("weapons")) if (weaponType.equals(w)) return true;
        return false;
    }

    /**
     * 요구 스탯을 따질 때의 스탯 (마력 검술: 칼의 '힘' 을 힘 + 마력으로) — 걸리지 않으면 s 그대로. s 는 바꾸지 않음
     */
    public static Map<String, Double> reqStats(Job j, String weaponType, Map<String, Double> s) {
        return magicSword(j, weaponType) ? shifted(s, magicSwordDef(j).obj("req")) : s;
    }

    /** 피해 배율을 셀 때의 스탯 (마력 검술: 칼의 '힘' 을 힘 + 마력 × 0.5 로) — 걸리지 않으면 s 그대로 */
    public static Map<String, Double> damageStats(Job j, String weaponType, Map<String, Double> s) {
        return magicSword(j, weaponType) ? shifted(s, magicSwordDef(j).obj("damage")) : s;
    }

    /** {stat: {다른 스탯: 계수}} — stat += Σ 다른 스탯 × 계수 */
    private static Map<String, Double> shifted(Map<String, Double> s, Obj add) {
        Map<String, Double> out = new LinkedHashMap<>(s);
        for (String stat : add.keys()) {
            Obj from = add.obj(stat);
            double v = Stats.get(s, stat);
            for (String k : from.keys()) v += Stats.get(s, k) * from.num(k);
            out.put(stat, v);
        }
        return out;
    }

    // ------------------------------------------------------------------ 글자

    /** 색 (0 ~ 1) → "#rrggbb" */
    public static String hex(double[] c) {
        return String.format(java.util.Locale.ROOT, "#%02x%02x%02x", ch(c[0]), ch(c[1]), ch(c[2]));
    }

    /** 색 (0 ~ 1) → 0xRRGGBB */
    public static int rgb(double[] c) {
        return (ch(c[0]) << 16) | (ch(c[1]) << 8) | ch(c[2]);
    }

    private static int ch(double v) {
        return (int) Math.round(Math.max(0, Math.min(1, v)) * 255);
    }

    /** 스킬 한 줄 ("은빛 연격 · 6초 · 배율 5.25" — 0.50.0 배율 = 배율 합 × 피해 배율) */
    public static String skillLine(Skill k) {
        StringBuilder b = new StringBuilder(k.name()).append(" · ").append(Js.str(k.cd())).append("초");
        if (k.total() > 0) b.append(" · 배율 ").append(Js.str(Math.round(k.total() * damageScale(k) * 100) / 100.0));
        return b.toString();
    }

    // ------------------------------------------------------------------ 읽기

    private static Data load() {
        Map<String, Object> json;
        try (InputStream in = Jobs.class.getResourceAsStream(RESOURCE)) {
            if (in == null) throw new IllegalStateException(RESOURCE + " is not on the classpath");
            json = Json.parseObject(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read " + RESOURCE, e);
        }
        Obj root = new Obj(json, "jobs");
        List<Double> ul = root.numbersOrNull("unlock");
        if (ul == null || ul.size() != SLOTS) throw new IllegalStateException("jobs.unlock must have " + SLOTS + " levels");
        int[] unlock = new int[SLOTS];
        for (int i = 0; i < SLOTS; i++) unlock[i] = (int) Math.round(ul.get(i));
        List<String> roles = new ArrayList<>();
        for (Object o : root.list("slotRoles")) roles.add(String.valueOf(o));
        Map<String, Job> jobs = new LinkedHashMap<>();
        Map<String, List<UpKey>> upKeys = new LinkedHashMap<>();
        Obj js = root.obj("jobs");
        for (Object idObj : root.list("order")) {
            String id = String.valueOf(idObj);
            jobs.put(id, parseJob(id, js.obj(id), null, upKeys));
        }
        Advance advance = advance(root, jobs, upKeys);
        List<String> hidden = new ArrayList<>();
        if (root.has("hidden")) for (Object o : root.list("hidden")) hidden.add(String.valueOf(o));
        // 2026-11-17 직업마다 초당 피해 보정 · 칸마다 기준 재사용 대기
        Map<String, Double> adj = new LinkedHashMap<>();
        for (String id : jobs.keySet()) if (js.obj(id).has("dpsAdj")) adj.put(id, js.obj(id).num("dpsAdj"));
        Obj aj = root.has("advance") ? root.obj("advance").objOrNull("jobs") : null;
        if (aj != null) for (String id : advance.jobs().keySet()) if (aj.obj(id).has("dpsAdj")) adj.put(id, aj.obj(id).num("dpsAdj"));
        List<Double> sc = root.numbersOrNull("slotCd");
        double[] slotCd = new double[SLOTS];
        for (int i = 0; i < SLOTS; i++) slotCd[i] = sc != null && sc.size() == SLOTS ? sc.get(i) : new double[] {6, 12, 15, 30, 60}[i];
        return new Data((int) root.num("changeLevel"), root.num("changeSilver"), root.num("perPoint"), unlock, List.copyOf(roles), jobs, upgrade(root),
                Map.copyOf(upKeys), advance, List.copyOf(hidden), Map.copyOf(adj), slotCd);
    }

    /**
     * 직업 하나 (jobs.json 꼴). base 가 있으면 0.51.0 2차 직업 — 무기 · 적용 스탯 · 룬 · scale 은 적지 않았으면 1차 그대로, base · path 를 읽음.
     * 스킬의 up (강화가 곱하는 값) 은 upKeys 에 더함
     */
    private static Job parseJob(String id, Obj o, Job base, Map<String, List<UpKey>> upKeys) {
        List<String> weapons = new ArrayList<>();
        if (o.has("weapons") || base == null) for (Object w : o.list("weapons")) weapons.add(String.valueOf(w));
        else weapons.addAll(base.weapons());
        List<String> stats = new ArrayList<>();
        if (o.has("stats") || base == null) for (Object w : o.list("stats")) stats.add(String.valueOf(w));
        else stats.addAll(base.stats());
        List<Object> colors = o.list("color");
        double[][] color = new double[colors.size()][];
        for (int i = 0; i < colors.size(); i++) {
            List<?> c = (List<?>) colors.get(i);
            color[i] = new double[] {((Number) c.get(0)).doubleValue(), ((Number) c.get(1)).doubleValue(), ((Number) c.get(2)).doubleValue()};
        }
        Obj t = o.objOrNull("trait");
        Trait trait = t == null ? null : new Trait(t.str("name"), (int) t.numOr("max", 0), t.strOr("desc", ""), t);
        List<Skill> skills = new ArrayList<>();
        List<Obj> ss = o.objsOrNull("skills");
        if (ss != null) {
            for (int i = 0; i < ss.size(); i++) {
                Obj k = ss.get(i);
                Skill sk = new Skill(i, k.strOr("id", ""), k.str("name"), k.num("cd"), k.numOr("total", 0), playDesc(k.strOr("desc", "")), k);
                skills.add(sk);
                List<Obj> up = k.objsOrNull("up");
                if (up != null && !sk.id().isEmpty()) {
                    List<UpKey> keys = new ArrayList<>();
                    for (Obj u : up) keys.add(new UpKey(u.str("key"), u.str("name"), u.strOr("fmt", "x"), u.truthy("bonus")));
                    upKeys.put(sk.id(), List.copyOf(keys));
                }
            }
        }
        String rune = o.has("rune") || base == null ? o.strOrNull("rune") : base.rune();
        double scale = o.has("scale") || base == null ? o.numOr("scale", 1) : base.scale();
        return new Job(id, o.str("name"), List.copyOf(weapons), List.copyOf(stats), rune, o.truthy("ready"), scale, o.strOr("role", ""), o.strOr("line", ""), color,
                trait, List.copyOf(skills), base == null ? id : base.id(), base == null ? "" : o.str("path"));
    }

    /** 0.51.0 2차 전직 (jobs.json advance — 없으면 2차 직업 없음: 레벨 무한) */
    private static Advance advance(Obj root, Map<String, Job> jobs, Map<String, List<UpKey>> upKeys) {
        Obj a = root.objOrNull("advance");
        if (a == null) return new Advance(Integer.MAX_VALUE, 0, 1, Map.of(), Map.of(), Map.of(), Map.of());
        Map<String, String> paths = new LinkedHashMap<>();
        Obj ps = a.obj("paths");
        for (String p : ps.keys()) paths.put(p, ps.str(p));
        Map<String, Job> adv = new LinkedHashMap<>();
        Map<String, String> upIds = new LinkedHashMap<>();
        Map<String, Double> jobDps = new LinkedHashMap<>();
        Obj js = a.obj("jobs");
        for (Object idObj : a.list("order")) {
            String id = String.valueOf(idObj);
            Obj o = js.obj(id);
            Job base = jobs.get(o.str("base"));
            if (base == null) throw new IllegalStateException("jobs.advance." + id + ": no base job " + o.str("base"));
            if (jobs.containsKey(id)) throw new IllegalStateException("jobs.advance." + id + ": id used by a first job");
            if (!paths.containsKey(o.str("path"))) throw new IllegalStateException("jobs.advance." + id + ": unknown path " + o.str("path"));
            Job j = parseJob(id, o, base, upKeys);
            adv.put(id, j);
            if (o.has("dps")) jobDps.put(id, o.num("dps"));
            for (Skill k : j.skills()) {
                Skill b = base.skill(k.slot());
                if (b != null && !k.id().isEmpty() && !b.id().isEmpty()) upIds.put(k.id(), b.id());
            }
        }
        return new Advance((int) a.num("level"), a.num("switchSilver"), a.numOr("dps", 1), java.util.Collections.unmodifiableMap(paths), java.util.Collections.unmodifiableMap(adv),
                Map.copyOf(upIds), Map.copyOf(jobDps));
    }

    /** 0.31.0 강화 규칙 (jobs.json upgrade — 없으면 강화 없음: max 0) */
    private static Upgrade upgrade(Obj root) {
        Obj u = root.objOrNull("upgrade");
        if (u == null) return new Upgrade(0, 0, List.of());
        List<Double> levels = u.numbersOrNull("levels");
        List<Obj> ss = u.objsOrNull("steps");
        int max = (int) u.num("max");
        if (levels == null || ss == null || levels.size() != max || ss.size() != max) throw new IllegalStateException("jobs.upgrade needs " + max + " levels · steps");
        List<UpStep> steps = new ArrayList<>();
        for (int i = 0; i < max; i++) {
            Obj s = ss.get(i);
            List<UpItem> items = new ArrayList<>();
            for (Object o : s.list("items")) {
                List<?> pair = (List<?>) o;
                items.add(new UpItem(String.valueOf(pair.get(0)), ((Number) pair.get(1)).intValue()));
            }
            steps.add(new UpStep(i + 1, (int) Math.round(levels.get(i)), (int) s.num("gold"), List.copyOf(items)));
        }
        return new Upgrade(max, u.num("per"), List.copyOf(steps));
    }
}
