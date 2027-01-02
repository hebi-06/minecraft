package mmorpg.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * 0.38.0 동작 규칙 (rules_more.json MOTION — 서버 · 클라이언트가 같이 씀): 무기 종류마다 평타 동작 차례 (연타 단계), 회전 베기 둘레 판정,
 * 쉬프트 두 번 구르기 (거리 · 틱 · 재사용 대기 · 두 번 누름 간격), 스킬 → 동작 (무기 스킬 id · 직업 스킬 id · rune:룬 fn).
 * 동작의 모양 (열쇠 자세) 은 클라이언트 assets/mmorpg/motion/poses.json.
 */
public final class Motions {
    private Motions() {}

    /** 평타 · 무기 스킬 · 직업 스킬 · 가게 동작 이름 (poses.json 에 손으로 쓴 것) */
    public static final Set<String> BASE = Set.of("slash_h", "slash_v", "spin", "dagger_x", "chop", "thrust", "lance_sweep", "bash", "smite", "skill_slash",
            "skill_flurry", "slam", "leap_slam", "dash", "throw", "throw_weapon", "cast", "cast_up", "guard", "shoot", "shoot_up", "spin2", "roll",
            "smith_hammer", "rune_channel", "rune_merge", "shop_hand", "shop_count",
            // 2026-11-14 평타 (회전 대신): 칼 반대 가로 베기 · 마검 크게 내려찍기 · 낫 거꾸로 베어 올리기
            "slash_hb", "gs_slam", "reap_up",
            // 2026-11-26 도끼 가로 휘두르기 (사용자 "도끼는 모션 하나 더 추가하자 너무 밋밋해")
            "axe_sweep",
            // 2026-11-27 활 · 완드 평타 3인칭 (사용자 "활하고 완드는 알아서 만들어봐")
            "bow_basic", "wand_basic", "tome_basic", "tome_basic2");

    /**
     * 동작 이름 전부 (poses.json 과 같아야 함 — 시험이 확인): BASE + 0.46.0 룬 동작 (rules_more MOTION.runeMotions — tools/rune_motions.py 가 poses.json 과 함께
     * 씀, 이름은 rn_ 로 시작) + 0.47.0 직업 스킬 동작 (MOTION.jobMotions — tools/job_motions.py, jb_). 0.48.0 무기 스킬 동작 (MOTION.weaponMotions — wp_) 은
     * 2026-11-16 무기 스킬과 함께 지움 (있으면 읽음)
     */
    public static final Set<String> KNOWN = known();

    private static Set<String> known() {
        java.util.Set<String> out = new java.util.LinkedHashSet<>(BASE);
        try {
            Obj c = Rules.get().obj("MOTION");
            for (String key : List.of("runeMotions", "jobMotions", "weaponMotions", "storyMotions")) if (c.has(key)) for (Object o : c.list(key)) out.add(String.valueOf(o));
        } catch (RuntimeException e) {
            // 규칙을 못 읽으면 BASE 만 (스킬 동작 없이 — 시험이 잡음)
        }
        return Collections.unmodifiableSet(out);
    }

    /** 2026-12-19 연출 배우 자세 (st_ — tools/story_motions.py · 오래 머무는 자세 30초 · 배우만 씀) */
    public static boolean storyMotion(String name) {
        return name != null && name.startsWith("st_");
    }

    /** 0.46.0 룬 동작 이름 (rn_ — 길이 상한이 평타보다 김) */
    public static boolean runeMotion(String name) {
        return name != null && name.startsWith("rn_");
    }

    /** 0.47.0 직업 스킬 동작 이름 (jb_ — 궁극기는 5초까지) */
    public static boolean jobMotion(String name) {
        return name != null && name.startsWith("jb_");
    }

    /** 0.48.0 무기 스킬 동작 이름 (wp_ — 긴 초월 스킬은 5초까지, 때가 바뀌는 끝은 단계 열쇠로 다시 보냄) */
    public static boolean weaponMotion(String name) {
        return name != null && name.startsWith("wp_");
    }

    private static Obj cfg() {
        return Rules.get().obj("MOTION");
    }

    /** 무기 종류의 평타 동작 차례 (없으면 빈 목록 — 바닐라 휘두르기) */
    public static List<String> combo(String weaponType) {
        Obj c = cfg().objOrNull("combo");
        if (c == null || weaponType == null || !c.has(weaponType)) return List.of();
        List<String> out = new ArrayList<>();
        for (Object o : c.list(weaponType)) out.add(String.valueOf(o));
        return Collections.unmodifiableList(out);
    }

    /** 다음 평타가 이어지는 틱 수 */
    public static int comboWindow() {
        return (int) cfg().numOr("comboWindow", 24);
    }

    /**
     * 다음 평타의 연타 단계 (1 ~ size): 앞 평타 (단계 lastStep · 틱 lastTick) 에서 comboWindow 틱 안이면 다음 단계 (끝이면 1), 아니면 1.
     * lastStep 0 = 앞 평타 없음.
     */
    public static int nextStep(int lastStep, long lastTick, long now, int size) {
        if (size <= 0) return 0;
        if (lastStep <= 0 || now - lastTick > comboWindow() || now < lastTick) return 1;
        return lastStep % size + 1;
    }

    // ------------------------------------------------------------ 0.39.0 평타 사이 · 참격 범위

    /** 평타 사이 틱 (공격 대기 대신 — 이보다 빨리 누르면 선입력: 앞 동작이 끝나는 순간 나감, 매번 온전한 피해) */
    public static int attackInterval() {
        return Math.max(1, (int) cfg().numOr("interval", 10));
    }

    /** 서버가 받는 평타 사이 틱 (클라이언트 · 서버 틱이 조금 어긋나도 받게 intervalSlack 만큼 여유) */
    public static int serverInterval() {
        return Math.max(1, attackInterval() - (int) cfg().numOr("intervalSlack", 2));
    }

    /**
     * 0.51.0 공격 속도 배율 speed 의 평타 사이 틱 (1 = 그대로, 1.2 = 20% 빠름 → 10 ÷ 1.2 = 8.3 → 8틱). 틱 단위라 반올림
     * (재설계안 2판: 뵈드바르 「거인의 무게」 ×0.75 → 13틱 · 스타르카드 「불사의 분노」 ×1.4 → 7틱)
     */
    public static int attackInterval(double speed) {
        if (!(speed > 0) || Math.abs(speed - 1) < 1e-9) return attackInterval();
        return Math.max(1, (int) Math.round(attackInterval() / speed));
    }

    /** 공격 속도 배율 speed 에서 서버가 받는 평타 사이 틱 (intervalSlack 여유) */
    public static int serverInterval(double speed) {
        return Math.max(1, attackInterval(speed) - (int) cfg().numOr("intervalSlack", 2));
    }

    /**
     * 2026-11-14 평타 몸 동작 빠르기 (사용자 "공속이 빠를수록 평타가 빨리 나가게"): 1 + (공격 속도 배율 − 1) × MOTION.playSpeed.share 를 [min, max] 안으로
     * (1 = poses.json 의 ticks — 공속 ×2 면 ×1.5: 평타 사이 (÷2) 보다 덜 줄여 휘두름이 너무 짧아지지 않게, 동작은 늘 다음 평타 전에 끝남).
     * 서버 (MotionSystem.swung — 둘레 사람 · 뼈 몸 · 기본 참격 판) 와 모드 클라이언트 (내 평타 — ClientMotions.attackSwing) 가 같은 값을 씀
     */
    public static double playSpeed(double attackSpeed) {
        if (!(attackSpeed > 0)) return 1;
        Obj c = cfg().objOrNull("playSpeed");
        double share = c == null ? 0.5 : c.numOr("share", 0.5);
        double lo = c == null ? 0.7 : c.numOr("min", 0.7);
        double hi = c == null ? 2.2 : c.numOr("max", 2.2);
        return Math.max(lo, Math.min(hi, 1 + (attackSpeed - 1) * share));
    }

    /** 동작 틱 ticks 를 빠르기 speed 로 (반올림 · 1 이상 — speed 가 1 이면 그대로) */
    public static int playTicks(int ticks, double speed) {
        if (!(speed > 0) || Math.abs(speed - 1) < 1e-6) return Math.max(1, ticks);
        return Math.max(1, (int) Math.round(ticks / speed));
    }

    private static Obj areaCfg() {
        Obj a = cfg().objOrNull("area");
        return a != null ? a : new Obj(new java.util.LinkedHashMap<>(), "MOTION.area");
    }

    /** 참격 범위 피해를 쓰는지 (끄면 예전대로 — 회전 베기 · 낫 넓게 베기만 다른 적에게) */
    public static boolean areaEnabled() {
        return areaCfg().truthy("enabled");
    }

    /** 한 번 휘두를 때 범위로 맞는 적 수 상한 (조준한 적 빼고) */
    public static int areaMax() {
        return (int) areaCfg().numOr("max", 6);
    }

    /**
     * 참격 범위: shape = arc (앞 부채꼴) · band (앞 띠) · line (앞 줄) · ring (둘레), range 칸, angle 도 (arc), width 칸 (band · line), height 칸
     * (arc · band 는 보는 방향 기준 위아래 폭, ring 은 발에서 위로)
     */
    public record Area(String shape, double range, double angle, double width, double height) {}

    /** 이 동작 · 무기 종류의 참격 범위 (무기 종류 배율 scale 를 range · angle · width 에 곱함 — 등급 모름: reach 표는 보통 등급). 없는 동작이면 null */
    public static Area area(String motion, String weaponType) {
        return area(motion, weaponType, 0);
    }

    /**
     * 이 동작 · 무기 종류 · 등급 (0 보통 ~ 4 초월) 의 참격 범위: shapes 의 모양 · 폭 (scale 배율), 거리는 0.40.0 reach 표 (무기 종류마다 등급별 — 참격 궤적이
     * 닿는 거리) 가 있으면 그것, 없으면 shapes 의 range × scale. 0.42.0 shapes 에 fixed 가 있으면 reach 표를 쓰지 않음 (창 찌르기 — 궤적이 없는 동작은
     * 그 range 그대로, 같은 창의 가로 휘두르기는 reach). 없는 동작이면 null
     */
    public static Area area(String motion, String weaponType, int grade) {
        Obj shapes = areaCfg().objOrNull("shapes");
        if (shapes == null || motion == null || !shapes.has(motion)) return null;
        Obj a = shapes.obj(motion);
        Obj sc = areaCfg().objOrNull("scale");
        double k = sc != null && weaponType != null ? sc.numOr(weaponType, 1) : 1;
        double range = a.num("range") * k;
        Double r = a.truthy("fixed") ? null : reach(weaponType, grade);
        if (r != null) range = r;
        range *= slashScale();
        return new Area(a.str("shape"), range, Math.min(360, a.numOr("angle", 0) * k), a.numOr("width", 0) * k, a.numOr("height", 2));
    }

    /**
     * 2026-11-27 사용자 "피해 범위를 키우고": 평타 범위 거리 = 참격 판 크기와 같게 — (궤적 거리 또는 fixed 의 range) × BASIC_SLASH.scale
     * (2026-11-26 "참격은 더 크게" 때 판만 × 1.35 로 키워 0.39.0 "이펙트 범위만큼 피해" 와 어긋났던 것). 창 찌르기 줄 · 방패 밀치기도 판과 함께 키움
     * (찌르기 줄이 휘두르기보다 길게 — 창의 성격). 꺼져 있으면 1
     */
    public static double slashScale() {
        Obj b = Rules.get().root().objOrNull("BASIC_SLASH");
        return b == null || !b.truthy("enabled") ? 1 : b.numOr("scale", 1);
    }

    /** 0.40.0 참격 궤적이 닿는 거리 (MOTION.area.reach — 무기 종류마다 [보통 … 초월], 등급이 표 밖이면 가장 가까운 칸). 없으면 null */
    public static Double reach(String weaponType, int grade) {
        Obj r = areaCfg().objOrNull("reach");
        if (r == null || weaponType == null || !r.has(weaponType)) return null;
        java.util.List<Object> row = r.list(weaponType);
        if (row.isEmpty()) return null;
        int i = Math.max(0, Math.min(row.size() - 1, grade));
        return ((Number) row.get(i)).doubleValue();
    }

    // ------------------------------------------------------------ 0.40.0 참격 궤적 (rules_more TRAIL — 그리기는 클라이언트 BladeTrails)

    private static Obj trailCfg() {
        return Rules.get().root().objOrNull("TRAIL");
    }

    /** 참격 궤적을 쓰는지 */
    public static boolean trailEnabled() {
        Obj t = trailCfg();
        return t != null && t.truthy("enabled");
    }

    /** 이 평타 동작은 궤적이 참격을 대신하는지 (서버가 예전 눈앞 초승달 참격을 그리지 않음) */
    public static boolean trailBasic(String motion) {
        Obj t = trailCfg();
        if (t == null || motion == null || !t.truthy("enabled") || !t.has("basic")) return false;
        for (Object o : t.list("basic")) if (motion.equals(String.valueOf(o))) return true;
        return false;
    }

    /**
     * 점이 범위 안인지 (순수 계산 — 시험 가능): arc · band · line 은 눈 기준 보는 방향의 앞 fwd · 오른쪽 lat · 위 up (칸),
     * ring 은 발 기준 가로 (fwd · lat) · 높이 up. pad = 맞는 쪽 몸의 반폭 (그만큼 넓혀 셈)
     */
    public static boolean inArea(Area a, double fwd, double lat, double up, double pad) {
        if (a == null) return false;
        double p = Math.max(0, pad);
        switch (a.shape()) {
            case "arc" -> {
                double d = Math.hypot(fwd, lat);
                if (d - p > a.range() || fwd < -p || Math.abs(up) > a.height() / 2 + p) return false;
                if (d <= p) return true;
                double half = Math.toRadians(a.angle() / 2) + Math.asin(Math.min(1, p / d));
                return Math.abs(Math.atan2(lat, fwd)) <= half;
            }
            case "band" -> {
                return fwd >= -p && fwd <= a.range() + p && Math.abs(lat) <= a.width() / 2 + p && Math.abs(up) <= a.height() / 2 + p;
            }
            case "line" -> {
                return fwd >= -p && fwd <= a.range() + p && Math.hypot(lat, up) <= a.width() / 2 + p;
            }
            case "ring" -> {
                return Math.hypot(fwd, lat) - p <= a.range() && up >= -1 - p && up <= a.height() + p;
            }
            default -> {
                return false;
            }
        }
    }

    /** 회전 베기가 둘레 적에게 주는 몫 (맞힌 피해 ×) */
    public static double spinRatio() {
        return cfg().obj("spin").numOr("ratio", 0.4);
    }

    /** 회전 베기 둘레 (칸) */
    public static double spinRange() {
        return cfg().obj("spin").numOr("range", 3);
    }

    private static Obj roll() {
        return cfg().obj("roll");
    }

    public static int rollTicks() {
        return (int) roll().numOr("ticks", 10);
    }

    public static double rollDistance() {
        return roll().numOr("distance", 4);
    }

    public static int rollCooldown() {
        return (int) roll().numOr("cooldown", 20);
    }

    /** 쉬프트를 두 번 누른 것으로 보는 간격 (틱) */
    public static int doubleTap() {
        return (int) roll().numOr("doubleTap", 6);
    }

    /**
     * 구르기 틱마다 빠르기 (칸/틱 — 합 = rollDistance): 처음이 빠르고 끝으로 갈수록 느려짐 ((1 - i / n)^0.6 꼴).
     */
    public static double[] rollSpeeds() {
        int n = Math.max(1, rollTicks());
        double[] v = new double[n];
        double sum = 0;
        for (int i = 0; i < n; i++) {
            v[i] = Math.pow(1 - (i + 0.5) / n, 0.6);
            sum += v[i];
        }
        double k = rollDistance() / sum;
        for (int i = 0; i < n; i++) v[i] *= k;
        return v;
    }

    /**
     * 2026-11-27 활 · 완드 평타의 3인칭 몸 동작 (MOTION.ranged — 무기 종류 → 동작, 사용자 "활하고 완드는 알아서 만들어봐"). 없거나 모르는 동작이면 null
     */
    public static String rangedMotion(String weaponType) {
        Obj r = cfg().objOrNull("ranged");
        if (r == null || weaponType == null) return null;
        String m = r.strOrNull(weaponType);
        return m != null && KNOWN.contains(m) ? m : null;
    }

    /** 스킬 → 동작 (key = 무기 스킬 id · 직업 스킬 id · "rune:" + 룬 fn). 없으면 null */
    public static String skillMotion(String key) {
        Obj s = cfg().objOrNull("skills");
        if (s == null || key == null) return null;
        String m = s.strOrNull(key);
        return m != null && KNOWN.contains(m) ? m : null;
    }

    /**
     * 0.46.0 룬 → 동작: 등급마다 다른 열쇠 ("rune:" + fn + ":" + 등급 — 정령 소환처럼 fn 하나를 여러 등급이 쓰면) 가 있으면 그것, 없으면 "rune:" + fn. 없으면 null
     */
    public static String runeSkillMotion(String fn, String grade) {
        if (fn == null) return null;
        String m = grade == null ? null : skillMotion("rune:" + fn + ":" + grade);
        return m != null ? m : skillMotion("rune:" + fn);
    }

    /** 스킬 표의 열쇠 전부 (시험) */
    public static Set<String> skillKeys() {
        Obj s = cfg().objOrNull("skills");
        return s == null ? Set.of() : s.keys();
    }
}
