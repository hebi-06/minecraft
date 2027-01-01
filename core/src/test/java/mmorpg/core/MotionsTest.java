package mmorpg.core;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 0.38.0 동작 시험 (JUnit 없이 main — check-core.sh): rules_more.json MOTION 의 연타 차례 (근접 무기 아홉 · 칼 · 마검 · 낫 = 가로 → 세로 → 회전),
 * 연타 단계 규칙 (comboWindow 안이면 다음 · 끝이면 처음 · 넘으면 처음), 회전 베기 · 구르기 값, 구르기 틱마다 빠르기 (합 = 거리 · 줄어듦),
 * 스킬 → 동작 표가 무기 스킬 · 룬 (fn) · 직업 스킬을 모두 덮는지, 동작 이름이 poses.json 과 같은지 (열쇠 t 0 → 1 · 오름차순 · 1인칭 열쇠).
 */
public final class MotionsTest {
    private MotionsTest() {}

    private static final List<String> BAD = new ArrayList<>();
    private static int ok;

    private static void check(boolean cond, String what) {
        if (cond) ok++;
        else BAD.add(what);
    }

    /** 2026-11-14 동작 이름 → poses.json 의 ticks (평타 동작 빠르기 시험) */
    private static final Map<String, Integer> MOTION_TICKS = motionTicks();

    @SuppressWarnings("unchecked")
    private static Map<String, Integer> motionTicks() {
        Map<String, Integer> out = new java.util.HashMap<>();
        try {
            Map<String, Object> pj = Json.parseObject(Files.readString(Path.of("src/main/resources/assets/mmorpg/motion/poses.json"), StandardCharsets.UTF_8));
            for (Map.Entry<String, Object> e : ((Map<String, Object>) pj.get("motions")).entrySet()) {
                Object t = ((Map<String, Object>) e.getValue()).get("ticks");
                if (t instanceof Number n) out.put(e.getKey(), n.intValue());
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        return out;
    }

    /** 룬 동작 수 · 왼손 맨손 (fpo) 인 것 · 소품을 드는 것 */
    private static final int[] RUNE_SHAPES = new int[3];

    /**
     * 0.46.0 룬 동작 (rn_) 의 꼴: 손 (hands — main · off) 이 아는 값, 왼손을 맨손 · 소품으로 쓰면 1인칭 왼팔 열쇠 (fpo — t 0 → 1 · 오름차순),
     * 소품 (hold · holdOff) 은 그 아이템 정의 (assets/rpg/items) 가 있고 보이는 구간 (holdAt · holdOffAt — 짝수 개 · 0 ~ 1 · 오름차순) 이 맞음,
     * 몸을 돌리는 동작 (spin) 은 끝 열쇠가 360° 의 배수 (돌아선 채 끝나지 않게)
     */
    @SuppressWarnings("unchecked")
    private static void runeShape(String name, Map<String, Object> m) {
        RUNE_SHAPES[0]++;
        Map<String, Object> hands = m.get("hands") instanceof Map<?, ?> h ? (Map<String, Object>) h : Map.of();
        String main = String.valueOf(hands.getOrDefault("main", "weapon"));
        String off = String.valueOf(hands.getOrDefault("off", "weapon"));
        check(List.of("weapon", "fist", "prop", "thrown", "swap").contains(main) && List.of("weapon", "fist", "prop").contains(off), name + " hands " + hands);
        if (!off.equals("weapon")) {
            RUNE_SHAPES[1]++;
            List<Object> fpo = (List<Object>) m.get("fpo");
            check(fpo != null && fpo.size() >= 3, name + " fpo (off-hand " + off + ")");
            if (fpo != null) {
                double last = -1;
                for (Object k : fpo) {
                    double t = ((Number) ((Map<String, Object>) k).get("t")).doubleValue();
                    check(t >= last && t >= 0 && t <= 1, name + " fpo t order " + t);
                    last = t;
                }
                check(last == 1, name + " fpo ends at 1");
            }
        }
        for (String[] pr : new String[][] {{"hold", "holdAt", main}, {"holdOff", "holdOffAt", off}}) {
            boolean usesProp = pr[2].equals("prop") || pr[2].equals("swap");
            Object model = m.get(pr[0]);
            if (!usesProp) {
                check(model == null || pr[0].equals("hold"), name + " " + pr[0] + " without a prop hand");
                continue;
            }
            RUNE_SHAPES[2]++;
            check(model instanceof String, name + " " + pr[0] + " model");
            if (model instanceof String id && id.startsWith("rpg:")) {
                check(Files.exists(Path.of("src/main/resources/assets/rpg/items/" + id.substring(4) + ".json")), name + " prop item " + id);
            }
            List<Object> win = (List<Object>) m.get(pr[1]);
            check(win != null && !win.isEmpty() && win.size() % 2 == 0, name + " " + pr[1] + " pairs");
            if (win != null) {
                double last = -1;
                for (Object o : win) {
                    double t = ((Number) o).doubleValue();
                    check(t >= last && t >= 0 && t <= 1, name + " " + pr[1] + " order " + t);
                    last = t;
                }
            }
        }
        List<Object> keys = (List<Object>) m.get("keys");
        if (keys != null && !keys.isEmpty()) {
            boolean spins = false;
            for (Object k : keys) spins |= ((Map<String, Object>) k).containsKey("spin");
            if (spins) {
                Object end = ((Map<String, Object>) keys.get(keys.size() - 1)).get("spin");
                double deg = end instanceof Number n ? n.doubleValue() : 0;
                check(Math.abs(deg % 360) < 1e-6, name + " spin ends facing forward " + deg);
            }
        }
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] argv) throws Exception {
        Rules r = Rules.get();
        // 연타 차례
        // 2026-11-14 평타에서 회전을 뺌 (사용자 — 마검 · 낫 = 무기마다 새 마무리). 2026-11-15 칼 = 왼쪽 → 오른쪽 · 오른쪽 → 왼쪽 가로 베기 2타 (사용자
        // "오른쪽에서 왼쪽으로 가는것도 만들어줘 총 2종의 모션으로"). 2026-11-26 칼 = 오른쪽 → 왼쪽 · 왼쪽 → 오른쪽 가로 베기 → 세로 베기 3타 (사용자 "검 가로
        // 우에서부터 베기 가로 좌에서부터 베기 세로 베기 순으로")
        check(Motions.combo("sword").equals(List.of("slash_h", "slash_hb", "slash_v")), "combo sword " + Motions.combo("sword"));
        check(Motions.combo("greatsword").equals(List.of("slash_h", "slash_v", "gs_slam")), "combo greatsword " + Motions.combo("greatsword"));
        check(Motions.combo("scythe").equals(List.of("slash_h", "slash_v", "reap_up")), "combo scythe " + Motions.combo("scythe"));
        for (String t : List.of("sword", "greatsword", "scythe", "dagger", "axe", "hammer", "lance", "shield", "scepter")) {
            check(!Motions.combo(t).contains("spin") && !Motions.combo(t).contains("spin2"), "no spin in basic combo " + t);
        }
        check(Motions.combo("dagger").equals(List.of("dagger_x")), "dagger");
        // 2026-11-26 도끼 = 가로 휘두르기 (새 동작 axe_sweep) → 내려찍기 2타 (사용자 "도끼는 모션 하나 더 추가하자 너무 밋밋해"), 망치는 내려찍기 그대로
        check(Motions.combo("axe").equals(List.of("axe_sweep", "chop")) && Motions.combo("hammer").equals(List.of("chop")), "axe sweep → chop · hammer chop");
        check(Motions.combo("lance").equals(List.of("thrust", "lance_sweep")) && Motions.combo("shield").equals(List.of("bash"))
                && Motions.combo("scepter").equals(List.of("smite")), "lance (0.42.0 찌르기 → 가로 휘두르기) · shield · scepter");
        check(Motions.combo("bow").isEmpty() && Motions.combo("wand").isEmpty() && Motions.combo(null).isEmpty(), "ranged none");
        // 2026-11-27 활 · 완드 평타의 3인칭 몸 동작 (연타가 아닌 한 동작): 활 = 당겨 바로 놓음 (놓는 열쇠가 앞 0.2 안 — 화살은 누르는 순간 나감), 완드 = 시전 끝에 내지름
        check("bow_basic".equals(Motions.rangedMotion("bow")) && "wand_basic".equals(Motions.rangedMotion("wand")) && Motions.rangedMotion("sword") == null
                && Motions.rangedMotion(null) == null, "ranged motions " + Motions.rangedMotion("bow") + " " + Motions.rangedMotion("wand"));
        // 가장 빠른 공속 (× 2) 의 재사용 대기 안에 끝남: 활 = 20 × 1.6 ÷ 2 = 16틱 ≥ 14 ÷ 빠르기 1.5, 완드 = 빠르기 1 로 16틱 ≤ max(시전 10 + 1, 16)
        int fastest = (int) Math.round(20 * AttackSpeed.rangedSlow() / 2.0);
        check(MOTION_TICKS.get("bow_basic") / Motions.playSpeed(2.0) <= fastest && MOTION_TICKS.get("wand_basic") <= Math.max(11, fastest),
                "ranged motions end within the fastest cooldown " + fastest + " " + MOTION_TICKS.get("bow_basic") + " " + MOTION_TICKS.get("wand_basic"));
        for (String t : List.of("sword", "greatsword", "scythe", "dagger", "axe", "hammer", "lance", "shield", "scepter")) {
            for (String m : Motions.combo(t)) check(Motions.KNOWN.contains(m), "known " + m);
        }
        // 연타 단계
        int win = Motions.comboWindow();
        check(win == 24, "window " + win);
        check(Motions.nextStep(0, 0, 100, 3) == 1, "first swing 1");
        check(Motions.nextStep(1, 100, 110, 3) == 2, "1 → 2");
        check(Motions.nextStep(2, 100, 100 + win, 3) == 3, "2 → 3 at window edge");
        check(Motions.nextStep(3, 100, 105, 3) == 1, "3 → 1 (wrap)");
        check(Motions.nextStep(2, 100, 100 + win + 1, 3) == 1, "past window → 1");
        check(Motions.nextStep(1, 100, 90, 3) == 1, "time went back → 1");
        check(Motions.nextStep(1, 100, 105, 1) == 1, "single motion stays 1");
        check(Motions.nextStep(1, 100, 105, 0) == 0, "no combo 0");
        // 회전 베기 · 구르기
        check(Math.abs(Motions.spinRatio() - 0.4) < 1e-9 && Math.abs(Motions.spinRange() - 3) < 1e-9, "spin 0.4 · 3");
        check(Motions.rollTicks() == 10 && Math.abs(Motions.rollDistance() - 4) < 1e-9 && Motions.rollCooldown() == 20 && Motions.doubleTap() == 6,
                "roll 10 ticks · 4 blocks · 20 cooldown · 6 tap");
        double[] v = Motions.rollSpeeds();
        double sum = 0;
        for (double x : v) sum += x;
        check(v.length == Motions.rollTicks() && Math.abs(sum - Motions.rollDistance()) < 1e-9, "roll speeds sum " + sum);
        for (int i = 1; i < v.length; i++) check(v[i] < v[i - 1], "roll slows " + i);
        check(v[0] < 1.0, "first tick under 1 block/tick (moved-too-quickly safe) " + v[0]);
        // 0.39.0 평타 사이 · 참격 범위
        // 2026-11-14 민첩 = 공속: 기본 평타 사이 10 → 16틱 (0.8초)
        check(Motions.attackInterval() == 16 && Motions.serverInterval() == 14, "interval 16 · server 14");
        // 공격 속도 배율 (민첩 · 직업 태세): 16 ÷ 배율 반올림, 서버는 2틱 여유 — 민첩 100 (×2) → 8 · 거인의 무게 ×0.75 → 21 · 불사의 분노 ×1.4 → 11
        check(Motions.attackInterval(1.0) == 16 && Motions.attackInterval(1.04) == 15 && Motions.attackInterval(1.16) == 14 && Motions.attackInterval(1.2) == 13
                && Motions.serverInterval(1.2) == 11 && Motions.attackInterval(0) == 16 && Motions.attackInterval(2.0) == 8 && Motions.serverInterval(2.0) == 6
                && Motions.attackInterval(0.75) == 21 && Motions.serverInterval(0.75) == 19 && Motions.attackInterval(1.4) == 11 && Motions.serverInterval(1.4) == 9,
                "attack speed intervals");
        // 민첩 = 공속 (ATTACK_SPEED): 1 + 1% × min(민첩, 100), 무기 공격력의 민첩 계수 = 요구 민첩 + max(100, 요구) 를 넘은 몫
        check(AttackSpeed.enabled() && Math.abs(AttackSpeed.speedOf(0) - 1) < 1e-9 && Math.abs(AttackSpeed.speedOf(50) - 1.5) < 1e-9
                && Math.abs(AttackSpeed.speedOf(100) - 2) < 1e-9 && Math.abs(AttackSpeed.speedOf(180) - 2) < 1e-9 && Math.abs(AttackSpeed.maxSpeed() - 2) < 1e-9, "dex speed");
        Weapon dag = Weapons.weaponFrom("dagger", 40, "transcend");
        Weapon swd = Weapons.weaponFrom("sword", 40, "transcend");
        double req = AttackSpeed.reqOf(dag);
        java.util.Map<String, Double> st = new java.util.HashMap<>(java.util.Map.of("str", 0.0, "dex", 110.0, "int", 0.0, "vit", 0.0));
        if (StatRoles.enabled()) {
            // 2026-12-05 스탯 역할 (StatRoles): 민첩은 공격력을 더하지 않음 (공속 · 치명타만) — 직업 없이 든 단검 = 1 + 힘 × 계수 (2판: 요구 스탯 없음)
            check(req == 110 && AttackSpeed.reqOf(swd) == 0, "dagger 40 req data dex 110 · sword none " + req);
            check(Math.abs(Combat.statMultiplier(st, dag) - 1) < 1e-9, "dagger dex 110 → no attack " + Combat.statMultiplier(st, dag));
            st.put("str", 70.0);
            check(Math.abs(Combat.statMultiplier(st, dag) - (1 + StatRoles.rate("str") * 70)) < 1e-9, "dagger str 70 " + Combat.statMultiplier(st, dag));
            st.put("str", 0.0);
            st.put("dex", 150.0);
            check(Math.abs(Combat.statMultiplier(st, swd) - 1) < 1e-9, "sword dex 150 → no attack (over 100 too)");
            check(Math.abs(AttackSpeed.speed(st) - 2) < 1e-9, "dex 150 still speed ×2");
        } else {
            check(req == 110 && AttackSpeed.reqOf(swd) == 0, "dagger 40 req dex 110 · sword none " + req);
            check(Math.abs(Combat.statMultiplier(st, dag) - (1 + 0.01 * 110)) < 1e-9, "dagger at req = old strength " + Combat.statMultiplier(st, dag));
            st.put("dex", 130.0);
            check(Math.abs(Combat.statMultiplier(st, dag) - (1 + 0.01 * 130)) < 1e-9, "dagger over req · over 100 = +1%/pt " + Combat.statMultiplier(st, dag));
            st.put("dex", 60.0);
            check(Math.abs(Combat.statMultiplier(st, swd) - 1) < 1e-9, "sword dex 60 → speed only");
            st.put("dex", 150.0);
            check(Math.abs(Combat.statMultiplier(st, swd) - 1.5) < 1e-9, "sword dex 150 → +50% (over 100)");
            Weapon scy = Weapons.weaponFrom("scythe", 40, "transcend");
            st.put("dex", 89.0);
            check(Math.abs(Combat.statMultiplier(st, scy) - (1 + 0.01 * AttackSpeed.reqOf(scy))) < 1e-9, "scythe dex between req and 100 → req only");
        }
        // 2026-11-14 평타 몸 동작 빠르기 = 1 + (공속 − 1) × 0.5 (0.7 ~ 2.2) · 동작 틱 ÷ 빠르기
        check(Math.abs(Motions.playSpeed(1) - 1) < 1e-9 && Math.abs(Motions.playSpeed(2) - 1.5) < 1e-9 && Math.abs(Motions.playSpeed(3) - 2) < 1e-9
                && Math.abs(Motions.playSpeed(5) - 2.2) < 1e-9 && Math.abs(Motions.playSpeed(0.75) - 0.875) < 1e-9 && Math.abs(Motions.playSpeed(0.2) - 0.7) < 1e-9
                && Motions.playSpeed(0) == 1 && Motions.playSpeed(Double.NaN) == 1, "play speed");
        check(Motions.playTicks(9, 1) == 9 && Motions.playTicks(9, 1.5) == 6 && Motions.playTicks(12, 1.5) == 8 && Motions.playTicks(8, 1.5) == 5
                && Motions.playTicks(9, 0.875) == 10 && Motions.playTicks(1, 2.2) == 1 && Motions.playTicks(9, 0) == 9, "play ticks");
        // 공속 ×2 (민첩 100) 에서도 평타 동작은 다음 평타 전에 끝남 (동작 틱 ≤ 평타 사이)
        for (String t : List.of("sword", "greatsword", "scythe", "dagger", "axe", "hammer", "lance", "shield", "scepter")) {
            for (double sp : new double[] {1, 1.5, 2, 2.8}) {
                int gap = Motions.attackInterval(sp);
                for (String m : Motions.combo(t)) {
                    Integer ticks = MOTION_TICKS.get(m);
                    check(ticks != null && Motions.playTicks(ticks, Motions.playSpeed(sp)) <= gap + 1, "motion " + m + " ends before the next swing at speed " + sp);
                }
            }
        }
        check(Motions.areaEnabled() && Motions.areaMax() == 6, "area on · max 6");
        for (String t : List.of("sword", "greatsword", "scythe", "dagger", "axe", "hammer", "lance", "shield", "scepter")) {
            for (String m : Motions.combo(t)) {
                Motions.Area a = Motions.area(m, t);
                check(a != null && List.of("arc", "band", "line", "ring").contains(a.shape()) && a.range() >= 1.4 && a.range() <= 6, "area " + t + " " + m + " " + a);
                if (a == null) continue;
                // 바로 앞 1.2칸 (눈높이보다 조금 아래 — 좀비 가운데) 은 늘 맞음, 바로 뒤 1.2칸은 회전만 (0.40.0: 단검 · 도끼 궤적은 1.5 ~ 1.9칸)
                check(Motions.inArea(a, 1.2, 0, -0.6, 0.3), "front hit " + m);
                check(Motions.inArea(a, -1.2, 0, -0.6, 0.3) == a.shape().equals("ring"), "behind only ring " + m);
                check(!Motions.inArea(a, a.range() + 1.0, 0, 0, 0.3), "past range " + m);
            }
        }
        // 0.40.0 가로 베기: 궤적이 덮는 앞쪽 160° · 거리는 칼 궤적이 닿는 곳 (보통 2.3 · 초월 3.45 — reach 표). 2026-11-27 사용자 "피해 범위를 키우고":
        // 궤적 거리 × BASIC_SLASH.scale (참격 판 반지름과 같게 — 1.35)
        double sk = Motions.slashScale();
        check(Math.abs(sk - 1.35) < 1e-9, "slash scale 1.35 " + sk);
        Motions.Area h = Motions.area("slash_h", "sword");
        check(Math.abs(h.angle() - 160) < 1e-9 && Math.abs(h.range() - 2.3 * sk) < 1e-9, "sword arc 160° · 2.3 × scale " + h);
        double s45 = Math.sin(Math.toRadians(45)) * 2.0;
        double c45 = Math.cos(Math.toRadians(45)) * 2.0;
        check(Motions.inArea(h, c45, s45, 0, 0), "arc 45° side in");
        double s75 = Math.sin(Math.toRadians(75)) * 2.0;
        double c75 = Math.cos(Math.toRadians(75)) * 2.0;
        check(Motions.inArea(h, c75, s75, 0, 0), "arc 75° side in");
        check(!Motions.inArea(h, 0.17, 1.95, 0, 0), "arc 85° side out");
        check(Motions.inArea(h, 0.17, 1.95, 0, 0.6) == (Math.atan2(1.95, 0.17) <= Math.toRadians(80) + Math.asin(0.6 / Math.hypot(0.17, 1.95))), "arc pad widens");
        check(!Motions.inArea(h, 2.3 * sk + 0.2, 0, 0, 0.1) && Motions.inArea(h, 2.9, 0, 0, 0.1), "sword arc ends at 2.3 × scale (+ body)");
        Motions.Area top = Motions.area("slash_h", "sword", 4);
        check(Math.abs(top.range() - 3.45 * sk) < 1e-9 && Motions.inArea(top, 4.0, 0, 0, 0.3), "transcend sword reaches 3.45 × scale " + top);
        check(Math.abs(Motions.area("slash_h", "sword", 9).range() - 3.45 * sk) < 1e-9 && Math.abs(Motions.area("slash_h", "sword", -1).range() - 2.3 * sk) < 1e-9,
                "grade outside the table → nearest");
        Motions.Area sc = Motions.area("slash_h", "scythe");
        check(Math.abs(sc.angle() - 160) < 1e-9 && Math.abs(sc.range() - 3.05 * sk) < 1e-9 && sc.range() > h.range(), "scythe arc 160° · 3.05 × scale (longer than a sword) "
                + sc);
        Motions.Area dx = Motions.area("dagger_x", "dagger");
        check(Math.abs(dx.angle() - 120) < 1e-9 && Math.abs(dx.range() - 1.5 * sk) < 1e-9, "dagger X 120° · 1.5 × scale " + dx);
        // 0.42.0 창: 찌르기는 줄 4칸 (fixed — reach 표를 쓰지 않음 · 2026-11-27 부터 × scale = 5.4), 가로 휘두르기는 궤적이 닿는 곳 (보통 3.45 · 초월 3.9 — × scale) · 앞 160°
        for (int g = 0; g <= 4; g++) check(Math.abs(Motions.area("thrust", "lance", g).range() - 4.0 * sk) < 1e-9, "lance thrust fixed 4 × scale (grade " + g + ")");
        check(Math.abs(Motions.area("bash", "shield").range() - 2.6 * sk) < 1e-9, "shield bash 2.6 × scale " + Motions.area("bash", "shield"));
        Motions.Area ls = Motions.area("lance_sweep", "lance");
        check(ls.shape().equals("arc") && Math.abs(ls.angle() - 160) < 1e-9 && Math.abs(ls.range() - 3.45 * sk) < 1e-9
                && Math.abs(Motions.area("lance_sweep", "lance", 4).range() - 3.9 * sk) < 1e-9, "lance sweep arc 160° · 3.45 · 3.9 (× scale) " + ls);
        check(Motions.inArea(ls, 1.0, -3.0, 0, 0.3) && Motions.inArea(ls, 1.0, 3.0, 0, 0.3) && !Motions.inArea(Motions.area("thrust", "lance"), 1.0, 3.0, 0, 0.3),
                "lance sweep reaches both sides (thrust line does not)");
        // 2026-11-27 휘두르기 · 찌르기 모두 × scale (판과 같게) — 찌르기 줄 (5.4) 이 휘두르기 (보통 4.66 · 초월 5.27) 보다 멂 (창의 성격 그대로)
        check(!Motions.inArea(ls, -1.2, 0, -0.6, 0.3) && Motions.inArea(Motions.area("thrust", "lance"), 3.9, 0.3, 0, 0.3)
                && !Motions.inArea(ls, 3.45 * sk + 0.5, 0, 0, 0.3), "lance sweep: not behind · ends at 3.45 × scale");
        for (int g = 0; g <= 4; g++) check(Motions.area("thrust", "lance", g).range() > Motions.area("lance_sweep", "lance", g).range(), "thrust longer than sweep (grade " + g + ")");
        // 2026-11-26 도끼 가로 휘두르기: 앞 160° · 거리는 도끼 궤적이 닿는 곳 (보통 1.9 · 초월 2.75 — reach 표), 양옆까지 (내려찍기 띠는 옆이 좁음)
        Motions.Area ax = Motions.area("axe_sweep", "axe");
        check(ax.shape().equals("arc") && Math.abs(ax.angle() - 160) < 1e-9 && Math.abs(ax.range() - 1.9 * sk) < 1e-9
                && Math.abs(Motions.area("axe_sweep", "axe", 4).range() - 2.75 * sk) < 1e-9, "axe sweep arc 160° · 1.9 · 2.75 (× scale) " + ax);
        check(Motions.inArea(ax, 0.6, -1.5, 0, 0.3) && Motions.inArea(ax, 0.6, 1.5, 0, 0.3) && !Motions.inArea(Motions.area("chop", "axe"), 0.6, 1.5, 0, 0.3),
                "axe sweep reaches both sides (chop band does not)");
        Motions.Area v2 = Motions.area("slash_v", "sword");
        check(Motions.inArea(v2, 2.5, 0.5, 1.2, 0.3) && !Motions.inArea(v2, 2.5, 1.5, 0, 0.3), "band narrow sideways · tall");
        Motions.Area ln = Motions.area("thrust", "lance");
        check(Motions.inArea(ln, 3.9, 0.3, 0, 0.3) && !Motions.inArea(ln, 2, 1.2, 0, 0.3), "line long · thin");
        Motions.Area rg = Motions.area("spin", "sword");
        check(Motions.inArea(rg, -1.8, 1, 0.5, 0.3) && !Motions.inArea(rg, 0, 0, 4.5, 0.3) && !Motions.inArea(rg, 3.5, 0, 0.5, 0.3), "ring around · not far · not high");
        // 0.40.0 참격 궤적 규칙: 평타 여섯은 궤적이 참격을 대신 (창 찌르기 · 방패 밀치기는 예전 참격)
        check(Motions.trailEnabled(), "trail on");
        for (String m : List.of("slash_h", "slash_hb", "slash_v", "spin", "gs_slam", "reap_up", "dagger_x", "chop", "smite", "lance_sweep", "axe_sweep")) {
            check(Motions.trailBasic(m), "trail basic " + m);
        }
        check(!Motions.trailBasic("thrust") && !Motions.trailBasic("bash") && !Motions.trailBasic("cast") && !Motions.trailBasic(null), "no trail for thrust · bash");
        // 그리기 설정 (클라이언트 BladeTrails 가 읽음): 겹 몫 0 ~ 1 · 1인칭 너비 · 가까이 옅어짐 [가까운, 먼]
        Obj trail = Rules.get().root().obj("TRAIL");
        Obj ly = trail.obj("layers");
        check(ly.num("glowIn") >= 0 && ly.num("glowIn") < 1 && ly.num("auraIn") >= 0 && ly.num("auraIn") < 1 && ly.num("auraOut") >= 0 && trail.num("glowTo") >= 1,
                "trail layers");
        Obj fpc = trail.obj("fp");
        check(fpc.num("width") > 0 && fpc.num("maxWidth") > 0 && fpc.num("alpha") > 0 && fpc.num("alpha") <= 1, "trail fp band");
        Obj lk = trail.obj("look"); // 0.41.0 평타 강화 모습이 실린 궤적: 심지 희게 몫 · 1인칭 늘임 몫
        check(lk.num("core") >= 0 && lk.num("core") <= 1 && lk.num("fp") > 0 && lk.num("fp") <= 1, "trail look");
        for (String k : List.of("fp", "world")) {
            List<Object> nr = trail.obj("near").list(k);
            check(nr.size() == 2 && ((Number) nr.get(0)).doubleValue() >= 0 && ((Number) nr.get(1)).doubleValue() > ((Number) nr.get(0)).doubleValue(), "trail near " + k);
        }
        for (String t : List.of("sword", "greatsword", "scythe", "dagger", "axe", "hammer", "scepter", "lance")) {
            Double r0 = Motions.reach(t, 0);
            Double r4 = Motions.reach(t, 4);
            check(r0 != null && r4 != null && r0 >= 1.4 && r4 <= 4.5, "reach row " + t + " " + r0 + " … " + r4);
        }
        check(Motions.area("cast", "wand") == null && Motions.area("nope", "sword") == null, "no area for skills");
        // 0.41.0 평타 강화 모습: 평타 강화 룬 다섯 (fn) · 직업 평타 태세 셋, 룬마다 범위 배율 (사용자 — 룬마다 다르게), 사신 현신 5칸
        check(SwingLooks.enabled(), "swing looks on");
        Obj strike = Rules.get().obj("RUNES").obj("strike");
        for (String g : strike.keys()) {
            String fn = strike.obj(g).str("fn");
            check(SwingLooks.of(fn) != null, "strike rune look " + g + " " + fn);
        }
        // 0.51.0 2차 직업: 곰의 화신 (워로드 — 분노 100 · 평타 범위 ×1.5) · 재설계안 2판: 용의 피 (소드마스터 태세) · 광란 (블러드 나이트 태세) · 제미니 소드
        // (소드 콜러 — 칼빛만 · 범위 그대로 → 2026-11-07 엘리멘탈 블레이드 프로스트타이드). 2026-11-05 사용자 "직업 중에 구지 강화 시키면 어색한 애들은 빼자" — 마검 각성 · 거인의 무게 · 불사의 분노 · 스펠
        // 오버드라이브 · 다시 벼린 칼 (궁극기) 의 모습은 뺌 (피해 스킬이 됨). 2026-11-07 3판: 스펙트럴 사이스 (소울 리퍼 — 영혼 낫 · 5칸)
        Map<String, Double> scales = Map.ofEntries(Map.entry("edgeHone", 1.15), Map.entry("flurry", 1.2), Map.entry("bloodBlade", 1.3), Map.entry("cleave", 1.4),
                Map.entry("swordGod", 1.5), Map.entry("swordsman_mirror", 1.2), Map.entry("reaper_avatar", 1.0), Map.entry("giantslayer_giant", 2.0),
                Map.entry("elementalblade_tide", 1.0), Map.entry("swordmaster_blood", 1.15), Map.entry("bloodknight_frenzy", 1.2), Map.entry("soulreaper_scythe", 1.3));
        for (Map.Entry<String, Double> e : scales.entrySet()) {
            SwingLooks.Look l = SwingLooks.of(e.getKey());
            // 2027-01-01 거대화는 싸우는 내내 켜져 있어 색 없이 범위만 (평타 색 = 든 무기의 색)
            boolean color = l != null && l.glow() != null && l.aura() != null && SwingLooks.pack(l.glow()) != 0;
            check(l != null && Math.abs(l.scale() - e.getValue()) < 1e-9 && color != e.getKey().equals("giantslayer_giant"), "look " + e.getKey() + " " + l);
        }
        check(SwingLooks.keys().size() == scales.size(), "look keys " + SwingLooks.keys());
        SwingLooks.Look av = SwingLooks.of("reaper_avatar");
        double sb = SwingLooks.baseRange("scythe", 0);
        // 2026-11-27 칸으로 정한 범위도 × 1.35 (5 → 6.75칸 — 예전과 같은 비율 × 1.64)
        check(Math.abs(sb - 3.05 * sk) < 1e-9 && Math.abs(av.range() - 5 * sk) < 1e-9 && Math.abs(av.scaleAt(sb) - 5 / 3.05) < 1e-9 && av.fits("scythe") && !av.fits("sword"),
                "reaper avatar 6.75 blocks " + sb);
        SwingLooks.Look ss = SwingLooks.of("soulreaper_scythe");
        check(Math.abs(ss.scaleAt(sb) - Math.max(1.3, 5 * sk / (3.05 * sk))) < 1e-9 && ss.fits("scythe") && !ss.fits("sword"), "spectral scythe max(× 1.3, 6.75 blocks)");
        check(SwingLooks.of("cleave").fits("sword") && SwingLooks.of("cleave").fits("bow"), "rune looks fit any weapon");
        check(!SwingLooks.of("swordsman_mirror").fits("greatsword") && SwingLooks.of("swordsman_mirror").fits("sword"), "job look weapons");
        check(SwingLooks.of("giantslayer_giant").fits("axe") && !SwingLooks.of("giantslayer_giant").fits("sword") && SwingLooks.of("warlord_bear") == null
                && SwingLooks.of("gladiator_fury") == null && SwingLooks.of("spellblade_awaken") == null && SwingLooks.of("swordmaster_ult") == null, "second-job looks: axe");
        check(SwingLooks.of("arcaneblade_overdrive") == null && SwingLooks.of("elementalblade_tide").fits("sword") && !SwingLooks.of("elementalblade_tide").fits("axe"),
                "second-job looks: magic sword");
        check(Math.abs(SwingLooks.baseRange("sword", 0) - 2.3 * sk) < 1e-9 && SwingLooks.baseRange("bow", 0) == 0, "base range (first combo motion)");
        check(SwingLooks.of("nope") == null && SwingLooks.pack(new double[] {0, 0, 0}) == 1 && SwingLooks.pack(new double[] {1, 0.5, 0}) == 0xFF8000, "pack");
        // 스킬 표 (룬 · 직업 스킬 — 2026-11-16 무기 스킬 동작 wp_ 는 무기 스킬과 함께 지움)
        Set<String> want = new HashSet<>();
        Obj root = r.root();
        check(Motions.KNOWN.stream().noneMatch(Motions::weaponMotion) && !root.has("HERO_SKILLS"), "no weapon skill motions · hero skills");
        Obj runes = root.obj("RUNES");
        Set<String> fns = new HashSet<>();
        for (String fam : runes.keys()) {
            if (fam.startsWith("_")) continue;
            Object o = runes.get(fam);
            Iterable<?> vals = o instanceof Map<?, ?> m ? m.values() : o instanceof List<?> l ? l : List.of();
            for (Object d : vals) if (d instanceof Map<?, ?> m && m.get("fn") instanceof String fn) fns.add(fn);
        }
        for (String fn : fns) want.add("rune:" + fn);
        int jobs = 0;
        List<Jobs.Job> allJobs = new java.util.ArrayList<>(Jobs.all());
        allJobs.addAll(Jobs.allAdvanced()); // 0.51.0 2차 직업 스킬도 동작이 있어야 함
        for (Jobs.Job j : allJobs) {
            for (Jobs.Skill k : j.skills()) {
                if (k.id() == null || k.id().isEmpty()) continue;
                want.add(k.id());
                jobs++;
            }
        }
        check(fns.size() >= 117, "rune fns " + fns.size() + " (2026-11-11 한정 3 뺌)");
        check(jobs >= 55, "job skills " + jobs);
        for (String k : want) check(Motions.skillMotion(k) != null, "skill motion " + k);
        // 0.46.0 등급마다 다른 룬 동작 열쇠 (rune:fn:등급 — 정령 소환): fn 이 있는 룬 · 그 등급이 있어야 함
        Set<String> gradeKeys = new HashSet<>();
        for (String fam : runes.keys()) {
            if (fam.startsWith("_") || !(runes.get(fam) instanceof Map<?, ?> grades)) continue;
            for (Map.Entry<?, ?> g : grades.entrySet()) {
                if (g.getValue() instanceof Map<?, ?> d && d.get("fn") instanceof String fn) gradeKeys.add("rune:" + fn + ":" + g.getKey());
            }
        }
        // 0.47.0 직업 스킬 단계 열쇠 (스킬 id:단계 — 서버가 그 순간에 다시 보냄 JobKit.motion): 그 직업 스킬이 있어야 함 · 직업 스킬 동작 (jb_)
        Set<String> jobIds = new HashSet<>();
        for (Jobs.Job j : allJobs) for (Jobs.Skill k : j.skills()) jobIds.add(k.id());
        int phases = 0;
        int runePhases = 0;
        int commons = 0;
        for (String k : Motions.skillKeys()) {
            // 2026-11-18 축복의 길 공용 스킬 (common:id — CommonSkills.cast): 스탯 트리의 공용 스킬이어야 함 · 룬 동작 (rn_ — 같은 몸짓을 빌림)
            if (k.startsWith("common:")) {
                commons++;
                check(StatTree.skill(k.substring(7)) != null && Motions.runeMotion(Motions.skillMotion(k)), "common skill key " + k + " → " + Motions.skillMotion(k));
                continue;
            }
            if (k.contains(":") && !k.startsWith("rune:")) {
                String base = k.substring(0, k.indexOf(':'));
                phases++;
                check(jobIds.contains(base) && Motions.jobMotion(Motions.skillMotion(k)), "job phase key " + k + " → " + Motions.skillMotion(k));
                continue;
            }
            // 2026-11-13 룬 단계 열쇠 (rune:fn:단계 — 효과가 그 순간에 다시 보냄 MotionSystem.skill: 블랙홀 붕괴 · 대분화 터짐): 그 룬이 있어야 함 · 룬 동작 (rn_)
            if (k.startsWith("rune:") && k.indexOf(':', 5) > 0 && !gradeKeys.contains(k)) {
                String base = k.substring(0, k.indexOf(':', 5));
                runePhases++;
                check(want.contains(base) && Motions.runeMotion(Motions.skillMotion(k)), "rune phase key " + k + " → " + Motions.skillMotion(k));
                continue;
            }
            check(want.contains(k) || gradeKeys.contains(k), "no stray key " + k);
        }
        check(runePhases >= 2, "rune phase keys " + runePhases);
        check(commons == StatTree.skillDefs().size(), "common skill keys " + commons + " / " + StatTree.skillDefs().size());
        check(phases >= 18, "job phase keys " + phases);
        // 0.47.0 직업 스킬마다 그 스킬만의 동작 (jb_)
        Set<String> jobMotionNames = new HashSet<>();
        for (String id : jobIds) {
            String mo = Motions.skillMotion(id);
            check(Motions.jobMotion(mo), "job motion " + id + " → " + mo);
            if (mo != null) jobMotionNames.add(mo);
        }
        check(jobMotionNames.size() >= 55, "job motions " + jobMotionNames.size());
        // 0.46.0 룬마다 그 룬만의 동작 (rn_ — 룬이 하는 행동: 주먹 · 던지기 · 베기 · 부르기 …), 등급 열쇠가 있으면 그 등급의 것
        int runeDefs = 0;
        Set<String> runeMotions = new HashSet<>();
        for (String fam : runes.keys()) {
            if (fam.startsWith("_") || !(runes.get(fam) instanceof Map<?, ?> grades)) continue;
            for (Map.Entry<?, ?> g : grades.entrySet()) {
                if (!(g.getValue() instanceof Map<?, ?> d) || !(d.get("fn") instanceof String fn)) continue;
                runeDefs++;
                String mo = Motions.runeSkillMotion(fn, String.valueOf(g.getKey()));
                check(mo != null && Motions.runeMotion(mo), "rune motion " + fam + "." + g.getKey() + " " + fn + " → " + mo);
                if (mo != null) runeMotions.add(mo);
            }
        }
        check(runeDefs >= 120 && runeMotions.size() >= 115, "rune motions " + runeDefs + " defs · " + runeMotions.size() + " motions");
        check("rn_chain_fist".equals(Motions.runeSkillMotion("chainFist", "common")) && "rn_smoke_bomb".equals(Motions.runeSkillMotion("smokeBomb", "noble"))
                && "rn_spirit_water".equals(Motions.runeSkillMotion("summonSpirits", "rare"))
                && "rn_spirit_earth".equals(Motions.runeSkillMotion("summonSpirits", "hero"))
                && "rn_spirit_fire".equals(Motions.runeSkillMotion("summonSpirits", "nope"))
                && "rn_spellblade_release".equals(Motions.runeSkillMotion("spellbladeRelease", "transcend")), "rune motion picks (grade key · fallback)");
        check(Motions.runeSkillMotion("nothing", "common") == null && Motions.runeSkillMotion(null, "common") == null, "unknown rune → null");
        check(Motions.skillMotion("mjolnir_throw") == null && Motions.skillMotion("gaebolg_pierce") == null && Motions.skillMotion("gram_charge") == null,
                "weapon skills have no motion (2026-11-16 무기 스킬 지움)");
        check(Motions.skillMotion("warrior_charge").equals("jb_warrior_charge")
                && Motions.skillMotion("warrior_charge:slam").equals("jb_warrior_charge_slam") && Motions.skillMotion("guardian_throw:catch").equals("jb_guardian_throw_catch"),
                "dashes (0.47.0 직업 스킬은 jb_ — 돌격 끝의 내려찍기 · 방패를 받음은 단계 열쇠)");
        check(Motions.skillMotion("swordmaster_ult").equals("jb_swordmaster_ult") && Motions.skillMotion("swordmaster_parry:riposte").equals("jb_swordmaster_parry_riposte")
                && Motions.skillMotion("swordmaster_echo").equals("jb_swordmaster_echo") && Motions.skillMotion("swordmaster_ring:cut1") == null
                && Motions.skillMotion("swordmaster_ult:dive") == null && Motions.skillMotion("swordmaster_ult:slash") == null
                && Motions.skillMotion("bloodknight_cleave:3").equals("jb_bloodknight_cleave_3") && Motions.skillMotion("bloodknight_ult:leap").equals("jb_bloodknight_ult_leap")
                && Motions.skillMotion("bloodknight_ult:x1") == null && Motions.skillMotion("bloodknight_ult").equals("jb_bloodknight_ult"),
                "0.51.0 2차 직업 스킬 동작 (jb_ — 받아치기 · 뛰어올라 내리꽂음은 단계 열쇠 · 2026-11-07 블레이드 에코 · 엑스칼리버는 한 동작)");
        check(Motions.skillMotion("giantslayer_cleave").equals("jb_giantslayer_cleave") && Motions.skillMotion("giantslayer_ult").equals("jb_giantslayer_ult")
                && Motions.skillMotion("warlord_rend") == null && Motions.skillMotion("warlord_rend:slam") == null
                && Motions.skillMotion("frostraider_ult").equals("jb_frostraider_ult") && Motions.skillMotion("frostraider_throw").equals("jb_frostraider_throw")
                && Motions.skillMotion("frostraider_throw:recall").equals("jb_frostraider_throw_recall") && Motions.skillMotion("lycan_fang") == null
                && Motions.skillMotion("giantslayer_leap").equals("jb_giantslayer_leap") && Motions.skillMotion("giantslayer_sweep").equals("jb_giantslayer_sweep")
                && Motions.skillMotion("giantslayer_heart").equals("jb_giantslayer_heart") && Motions.skillMotion("warlord_stomp") == null
                && Motions.skillMotion("frostraider_shatter").equals("jb_frostraider_shatter") && Motions.skillMotion("frostraider_jotunn").equals("jb_frostraider_jotunn")
                && Motions.skillMotion("gladiator_ult") == null && Motions.skillMotion("gladiator_grinder:catch") == null && Motions.skillMotion("gladiator_fury") == null,
                "전사 2차 동작 (2026-11-28 자이언트 슬레이어 — 워로드 동작은 뺌 · 2026-11-07 프로스트 바이트 되부름은 단계 열쇠 — 글래디에이터 · 울프헤딘 동작은 뺌)");
        check(Motions.skillMotion("yggwarden_grasp").equals("jb_yggwarden_grasp") && Motions.skillMotion("yggwarden_ult:fall").equals("jb_yggwarden_ult_fall")
                && Motions.skillMotion("yggwarden_bark").equals("jb_yggwarden_bark") && Motions.skillMotion("phoenix_ult:dive") == null && Motions.skillMotion("phoenix_bash") == null,
                "수호기사 각성 동작 (2026-11-28 이그드라실 워든 — 포트리스 끝 내리침은 단계 열쇠 · 피닉스 가드 동작은 뺌)");
        check(Motions.skillMotion("arcaneblade_ult").equals("jb_arcaneblade_ult") && Motions.skillMotion("arcaneblade_ult:slam").equals("jb_arcaneblade_ult_slam")
                && Motions.skillMotion("arcaneblade_crescent").equals("jb_arcaneblade_crescent") && Motions.skillMotion("arcaneblade_cross").equals("jb_arcaneblade_cross")
                && Motions.skillMotion("elementalblade_ult:final").equals("jb_elementalblade_ult_final") && Motions.skillMotion("elementalblade_flare:spin").equals("jb_elementalblade_flare_spin")
                && Motions.skillMotion("elementalblade_bolt").equals("jb_elementalblade_bolt") && Motions.skillMotion("swordcaller_orbit") == null
                && Motions.skillMotion("hexblade_ult") == null && Motions.skillMotion("runeknight_anvil") == null && Motions.skillMotion("runeknight_carve") == null
                && Motions.skillMotion("arcaneblade_rift").equals("jb_arcaneblade_rift") && Motions.skillMotion("arcaneblade_rift:close").equals("jb_arcaneblade_rift_close")
                && Motions.skillMotion("arcaneblade_overdrive") == null && Motions.skillMotion("mage_overload").equals("jb_mage_overload")
                && Motions.skillMotion("mage_overload:split").equals("jb_mage_overload_split") && Motions.skillMotion("spellblade_awaken").equals("jb_spellblade_awaken"),
                "0.51.0 마검사 2차 동작 (내려쳐 가름 · 칼을 받음은 단계 열쇠 — 헥스 블레이드 · 룬 나이트 · 룬 스미스 동작은 뺌)");
        check(Motions.skillMotion("trickster_swap").equals("jb_trickster_swap") && Motions.skillMotion("trickster_swap:stab").equals("jb_trickster_swap_stab")
                && Motions.skillMotion("trickster_dash:back").equals("jb_trickster_dash_back") && Motions.skillMotion("trickster_twin:x").equals("jb_trickster_twin_x")
                && Motions.skillMotion("trickster_waltz").equals("jb_trickster_waltz") && Motions.skillMotion("trickster_phantom") == null && Motions.skillMotion("trickster_palace") == null
                && Motions.skillMotion("trickster_ult:final").equals("jb_trickster_ult_final") && Motions.skillMotion("trickster_rose") == null
                && Motions.skillMotion("pierrot_spring").equals("jb_pierrot_spring") && Motions.skillMotion("pierrot_ult:bow").equals("jb_pierrot_ult_bow")
                && Motions.skillMotion("pierrot_ult:cheer").equals("jb_pierrot_ult_cheer") && Motions.skillMotion("bladedancer_ray") == null,
                "0.51.0 암살자 2차 동작 (재설계안 2판 — 찌르기 · 돌아옴 · X · 터뜨림 · 환호 · 인사는 단계 열쇠, 1판 트릭스터 · 블레이드 댄서 동작은 뺌)");
        check(Motions.skillMotion("soulreaper_scythe").equals("jb_soulreaper_scythe") && Motions.skillMotion("soulreaper_lantern") == null
                && Motions.skillMotion("executioner_headhunt").equals("jb_executioner_headhunt") && Motions.skillMotion("executioner_headhunt:x").equals("jb_executioner_headhunt_x")
                && Motions.skillMotion("executioner_raven").equals("jb_executioner_raven") && Motions.skillMotion("executioner_chains:drop").equals("jb_executioner_chains_drop")
                && Motions.skillMotion("executioner_knell").equals("jb_executioner_knell") && Motions.skillMotion("executioner_ult:drop").equals("jb_executioner_ult_drop")
                && Motions.skillMotion("executioner_condemn") == null && Motions.skillMotion("executioner_stalk") == null
                && Motions.skillMotion("executioner_guillotine:drop") == null && Motions.skillMotion("executioner_lastday") == null,
                "사신 2차 동작 (2026-11-07 3판 — 헤드헌트 X · 사슬 끝의 내리찍음 · 단두대 칼날의 내리그음은 단계 열쇠, 랜턴 오브 소울즈 · 컨뎀 · 섀도 스토크 · 길로틴 · "
                + "원 라스트 데이 동작은 뺌)");
        check(Motions.skillMotion("nothing") == null, "unknown → null");
        // poses.json 과 같은 이름
        Path poses = Path.of("src/main/resources/assets/mmorpg/motion/poses.json");
        Map<String, Object> pj = Json.parseObject(Files.readString(poses, StandardCharsets.UTF_8));
        Map<String, Object> motions = (Map<String, Object>) pj.get("motions");
        check(motions.keySet().equals(Motions.KNOWN), "poses.json names " + motions.keySet());
        for (Map.Entry<String, Object> e : motions.entrySet()) {
            Map<String, Object> m = (Map<String, Object>) e.getValue();
            // 0.44.0 대장장이 망치질 (smith_hammer — 세 번 침) · 0.45.0 가게 동작 (룬술사 rune_* · 상인 shop_*) 만 길게, 0.46.0 룬 동작 (rn_) 은 3.2초까지
            boolean work = e.getKey().equals("smith_hammer") || e.getKey().startsWith("rune_") || e.getKey().startsWith("shop_");
            // 0.47.0 직업 스킬 동작 (jb_) 은 5초까지 (성가 · 방패 투척처럼 길게 이어지는 것)
            // 0.48.0 무기 스킬 동작 (wp_) 도 5초까지 (뇌우 · 성역처럼 오래 비는 것 — 끝은 단계 열쇠로 다시)
            boolean skillMo = Motions.jobMotion(e.getKey()) || Motions.weaponMotion(e.getKey());
            // 2026-12-19 연출 배우 자세 (st_) 는 30초 (처음부터 그 자세로 머묾)
            int maxTicks = Motions.storyMotion(e.getKey()) ? 600 : Motions.runeMotion(e.getKey()) ? 64 : skillMo ? 100 : work ? 40 : 20;
            if (Motions.runeMotion(e.getKey()) || skillMo) runeShape(e.getKey(), m);
            check(((Number) m.get("ticks")).intValue() >= 6 && ((Number) m.get("ticks")).intValue() <= maxTicks, e.getKey() + " ticks");
            for (String part : List.of("keys", "fp")) {
                List<Object> keys = (List<Object>) m.get(part);
                check(keys != null && keys.size() >= 2, e.getKey() + " " + part);
                if (keys == null) continue;
                double last = -1;
                for (Object k : keys) {
                    double t = ((Number) ((Map<String, Object>) k).get("t")).doubleValue();
                    check(t >= last && t >= 0 && t <= 1, e.getKey() + " " + part + " t order " + t);
                    last = t;
                }
                check(((Number) ((Map<String, Object>) keys.get(0)).get("t")).doubleValue() == 0 && last == 1, e.getKey() + " " + part + " 0 → 1");
            }
        }
        check(RUNE_SHAPES[0] >= 115 + 70 + 50 && RUNE_SHAPES[1] >= 60 + 20 + 25 && RUNE_SHAPES[2] >= 5, "rune · job · weapon shapes (motions · off-hand bare · props) "
                + java.util.Arrays.toString(RUNE_SHAPES));
        System.out.println("[motions-test] checks ok " + ok + ", bad " + BAD.size());
        for (String b : BAD) System.out.println("  BAD " + b);
        if (!BAD.isEmpty()) System.exit(1);
    }
}
