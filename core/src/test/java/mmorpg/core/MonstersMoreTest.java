package mmorpg.core;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 9단계 시험 (JUnit 없이 main — check-core.sh): 자바 전용 규칙 덧붙임 (rules_more.json) 과 레벨업 곡선.
 * <ul>
 * <li>덧붙임: 몬스터 27종 (애드온 6 + 새 8 + 0.32.0 공허 5 + 2026-12-04 나라 섬 6 + 2026-12-21 도적 2) — 순서는 레벨 순, 몬스터마다 설정 · 전리품 · 반복 의뢰, 애드온 6종은 그대로 (rules.json 과 같음)</li>
 * <li>2026-12-04 나라 섬 (사용자 "몬스터가 섬마다 다 다르게"): 번개 (thunder) 갓파 · 가마이타치 · 라이주 (20 ~ 30렙), 바위 (sage) 부유 가오리 · 바실리스크 ·
 * 분동 골렘 (55 ~ 58렙 — 공허와 같은 처치 수), 특성 값 (charge water · gust · strike · bubble · gaze · well · shock weight), 섬 맵 사냥터는 섬마다 몬스터가 겹치지 않음</li>
 * <li>새 몬스터: 지역 (farm · desert · sea · north) 마다 둘 + 공허 (void) 다섯, 특성 값 (hop · charge · burrow · pack · onHit · shock · shell ·
 * 공허 leap · blink · orb · tunnel · spikes), 전리품 아이템 이름이 겹치지 않음</li>
 * <li>0.32.0 공허: 42 · 48 · 52 · 55 · 58렙, 체력 '아주 단단하게' (5,000 ~ 15,000 · 레벨 순), 제 레벨에서 한 레벨에 드는 처치 수 (반복 의뢰 포함) 40 ~ 55, 반복 의뢰는 레벨로 열림</li>
 * <li>레벨마다 경험치를 주는 몬스터가 있음 (내 레벨 + 2 이하 · xpUntil 이 내 레벨보다 큼 — 0 ~ 59)</li>
 * <li>Leveling: 바닐라 곡선 · ×3 · 0.24.1 갈수록 더 (10렙 뒤로 커져 40렙에서 ×3 더) · 퀘스트 레벨 보상 → 바닐라 경험치</li>
 * <li>Rules.merge: 표는 더하고 목록 · 값은 바꾸고 "_" 는 건너뜀</li>
 * </ul>
 * 하나라도 틀리면 종료 코드 1.
 */
public final class MonstersMoreTest {
    private MonstersMoreTest() {}

    private static final List<String> BAD = new ArrayList<>();
    private static int ok;

    private static void check(boolean cond, String what) {
        if (cond) ok++;
        else BAD.add(what);
    }

    private static final List<String> OLD = List.of("scarecrow", "gulon", "skeljaskrimsli", "nix", "draugr", "troll");
    private static final Map<String, List<String>> NEW = new LinkedHashMap<>();

    static {
        NEW.put("farm", List.of("nisse", "boar"));
        NEW.put("desert", List.of("sand_scorpion", "worm_larva"));
        NEW.put("sea", List.of("crab", "grendel"));
        NEW.put("north", List.of("frost_wolf", "frost_giant"));
        NEW.put("void", List.of("void_leaper", "void_stalker", "void_jelly", "void_borer", "void_behemoth"));
        NEW.put("thunder", List.of("kappa", "kamaitachi", "raiju"));
        NEW.put("sage", List.of("float_ray", "basilisk", "weight_golem"));
    }

    private static Map<String, Object> resource(String path) throws IOException {
        try (InputStream in = MonstersMoreTest.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException(path);
            return Json.parseObject(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    public static void main(String[] argv) throws IOException {
        Rules r = Rules.get();
        check(Rules.hasMore(), "overlay present");
        List<String> order = r.strings("MONSTER_ORDER");
        Obj mons = r.obj("MONSTERS");
        Obj drops = r.obj("MONSTER_DROPS");
        Obj rep = r.obj("REPEAT_QUESTS");
        check(order.size() == 27, "27 monsters " + order); // 2026-12-21 + 도적 둘 (새 메인 이야기 1 · 2장)
        check(order.get(0).equals("scarecrow"), "scarecrow first (무기 시험 길 안내)");
        Set<String> all = new HashSet<>(order);
        check(all.size() == order.size(), "unique order");
        for (String k : OLD) check(all.contains(k), "old " + k);
        for (List<String> ks : NEW.values()) for (String k : ks) check(all.contains(k), "new " + k);
        // 몬스터마다: 설정 · 전리품 · 반복 의뢰, 레벨 순
        double prev = -1;
        Set<String> items = new HashSet<>();
        Set<String> names = new HashSet<>();
        for (String k : order) {
            Obj m = mons.objOrNull(k);
            check(m != null, "MONSTERS." + k);
            if (m == null) continue;
            double lv = m.num("level");
            check(lv >= prev, "level order " + k + " " + lv + " after " + prev);
            prev = lv;
            check(m.num("xpUntil") > lv, k + " xpUntil > level");
            check(m.num("hp") > 0 && m.num("attack") > 0 && m.num("xp") > 0, k + " hp · attack · xp");
            check(m.list("box").size() == 2 && m.num("scale") > 0, k + " box · scale");
            check(m.list("color").size() == 3, k + " color");
            check(!m.obj("sounds").str("windup").isEmpty() && !m.obj("sounds").str("hit").isEmpty(), k + " sounds");
            check(!m.str("trait").isEmpty(), k + " trait");
            Obj d = drops.objOrNull(k);
            check(d != null && d.str("item").equals("rpg:loot_" + k), "drop item " + k);
            if (d != null) {
                check(items.add(d.str("item")), "drop item unique " + k);
                check(names.add(d.str("name")), "drop name unique " + d.str("name"));
                check(d.num("chance") > 0 && d.num("chance") <= 1 && d.num("price") > 0, k + " drop chance · price");
            }
            Obj q = rep.objOrNull(k);
            check(q != null && q.num("count") > 0 && q.num("emerald") > 0 && q.num("xp") > 0, "repeat quest " + k);
        }
        // 애드온 6종은 rules.json 그대로
        Map<String, Object> base = resource(Rules.RESOURCE);
        @SuppressWarnings("unchecked")
        Map<String, Object> baseMons = (Map<String, Object>) base.get("MONSTERS");
        // 2026-12-24 레벨 계수 (LevelScale · Rules.applyLevelScale): 체력 × 계수 × 1.5 · 공격 × 계수 × 1.3 — 그 밖은 그대로
        for (String k : OLD) check(Json.stringify(scaledMonster(baseMons.get(k))).equals(Json.stringify(mons.get(k))), "old " + k + " unchanged (레벨 계수 뒤)");
        // 새 몬스터: 지역 · 특성
        for (Map.Entry<String, List<String>> e : NEW.entrySet()) {
            for (String k : e.getValue()) check(e.getKey().equals(mons.obj(k).str("region")), k + " region " + e.getKey());
        }
        Obj nisse = mons.obj("nisse");
        check(nisse.obj("hop").num("back") > 0 && nisse.obj("hop").num("pause") > 0, "nisse hop");
        Obj boar = mons.obj("boar").obj("charge");
        check(boar.num("range") > 6.5 && boar.num("prep") > 0 && boar.num("dash") > 0 && boar.num("knock") > 0 && boar.num("mult") >= 1, "boar charge");
        check("poison".equals(mons.obj("sand_scorpion").obj("onHit").str("effect")), "scorpion poison");
        check(mons.obj("crab").num("shell") > 0 && "slowness".equals(mons.obj("crab").obj("onHit").str("effect")), "crab shell · grab");
        Obj burrow = mons.obj("worm_larva").obj("burrow");
        check(burrow.num("detect") > 0 && burrow.num("rest") > 0 && burrow.num("emerge") > 0, "larva burrow");
        check("wither".equals(mons.obj("grendel").obj("onHit").str("effect")), "grendel wither");
        check(mons.obj("frost_wolf").obj("pack").num("radius") > 0, "wolf pack");
        check(mons.obj("frost_giant").obj("shock").num("radius") > 0 && "ice".equals(mons.obj("frost_giant").obj("shock").str("fx")), "giant ice shock");
        // 0.32.0 공허 다섯: 특성 · 체력 · 처치 수 · 반복 의뢰 레벨
        int[] voidLv = {42, 48, 52, 55, 58};
        double prevHp = 0;
        for (int i = 0; i < 5; i++) {
            String k = NEW.get("void").get(i);
            Obj m = mons.obj(k);
            check(m.num("level") == voidLv[i] && m.truthy("void"), k + " level " + voidLv[i] + " · void");
            // 2026-12-23 체력 다시 맞추기 (사용자 '보통' — 정예 10초: 그 레벨 지속 딜 (CI 딜 측정) × 10초 × 0.85)
            double hp0 = designHp(m); // 2026-12-24 레벨 계수 전 (설정 값)
            check(hp0 >= 2000 && hp0 <= 6000 && hp0 > prevHp, k + " hp 2,000 ~ 6,000 rising " + hp0);
            prevHp = hp0;
            Obj q = rep.obj(k);
            double eff = m.num("xp") + q.num("xp") / (q.num("count") * 2);
            double kills = Leveling.need((int) m.num("level")) / eff;
            check(kills >= 120 && kills <= 165, k + " kills per level " + kills); // 2026-12-24 필요 경험치 ×3 (예전 40 ~ 55)
            check(q.num("minLevel") > 0 && q.num("minLevel") <= m.num("level"), k + " repeat minLevel " + q.numOr("minLevel", 0));
            check(drops.obj(k).num("price") > drops.obj("frost_giant").num("price"), k + " drop price above frost giant");
        }
        Obj leap = mons.obj("void_leaper").obj("leap");
        check(leap.num("range") > leap.num("min") && leap.num("prep") > 0 && leap.num("air") > 0 && leap.num("radius") > 0 && leap.num("mult") >= 1, "leaper leap");
        check(mons.obj("void_leaper").obj("pack").num("radius") > 0 && "screech".equals(mons.obj("void_leaper").obj("pack").str("anim")), "leaper swarm");
        Obj blink = mons.obj("void_stalker").obj("blink");
        check(blink.num("range") > blink.num("min") && blink.num("vanish") > 0 && blink.num("open") >= 10 && blink.num("strike") > 0 && blink.num("mult") >= 1
                && blink.num("arc") > 0, "stalker blink (균열이 열린 뒤 0.5초 넘게 — 비킬 틈)");
        Obj orb = mons.obj("void_jelly").obj("orb");
        check(orb.num("range") > orb.num("keep") && orb.num("keep") > mons.obj("void_jelly").num("reach") && orb.num("speed") > 0 && orb.num("life") > 0
                && orb.num("radius") > 0 && orb.num("attack") > 0, "jelly orb");
        Obj tunnel = mons.obj("void_borer").obj("tunnel");
        check(tunnel.num("range") > tunnel.num("min") && tunnel.num("dive") > 0 && tunnel.num("speed") > 0 && tunnel.num("max") > 0 && tunnel.num("warn") >= 10
                && tunnel.num("lift") > 0, "borer tunnel (경고 0.5초 넘게)");
        Obj spikes = mons.obj("void_behemoth").obj("spikes");
        check(spikes.num("count") >= 3 && spikes.num("step") > spikes.num("radius") && spikes.num("prep") >= 10 && spikes.num("gap") > 0 && spikes.num("linger") > 0,
                "behemoth spikes");
        check("void".equals(mons.obj("void_behemoth").obj("shock").str("fx")), "behemoth void shock");
        // 2026-12-04 나라 섬 여섯: 레벨 · 특성 · 처치 수 (바위 나라는 공허와 같은 40 ~ 55)
        for (String k : NEW.get("thunder")) {
            Obj m = mons.obj(k);
            check(m.num("level") >= 20 && m.num("level") <= 30 && !m.truthy("void"), k + " thunder level 20 ~ 30 " + m.num("level"));
            check(rep.obj(k).num("minLevel") > 0 && rep.obj(k).num("minLevel") <= m.num("level"), k + " repeat minLevel");
        }
        for (String k : NEW.get("sage")) {
            Obj m = mons.obj(k);
            check(m.num("level") >= 55 && m.num("level") <= 58 && !m.truthy("void"), k + " sage level 55 ~ 58 " + m.num("level"));
            check(designHp(m) >= 2000 && designHp(m) <= 6000, k + " hp 2,000 ~ 6,000 " + designHp(m));
            Obj q = rep.obj(k);
            double kills = Leveling.need((int) m.num("level")) / (m.num("xp") + q.num("xp") / (q.num("count") * 2));
            check(kills >= 120 && kills <= 165, k + " kills per level " + kills); // 2026-12-24 필요 경험치 ×3
            check(q.num("minLevel") > 0 && q.num("minLevel") <= m.num("level"), k + " repeat minLevel");
        }
        Obj kappa = mons.obj("kappa");
        check(kappa.truthy("amphibious") && "water".equals(kappa.obj("charge").str("fx")) && kappa.obj("charge").num("range") > kappa.num("reach")
                && kappa.obj("charge").num("prep") >= 10, "kappa: amphibious · water charge (예고 0.5초 넘게)");
        Obj gust = mons.obj("kamaitachi").obj("gust");
        check(gust.num("range") > gust.num("min") && gust.num("min") > mons.obj("kamaitachi").num("reach") && gust.num("prep") >= 10 && gust.num("speed") > 0
                && gust.num("dash") > 0 && gust.num("width") > 0 && gust.num("mult") >= 1, "kamaitachi gust (예고 0.5초 넘게)");
        check(mons.obj("kamaitachi").obj("pack").num("radius") > 0 && "screech".equals(mons.obj("kamaitachi").obj("pack").str("anim")), "kamaitachi pack");
        Obj strike = mons.obj("raiju").obj("strike");
        check(strike.num("range") > strike.num("min") && strike.num("prep") + strike.num("air") >= 20 && strike.num("radius") > 0 && strike.num("mult") >= 1
                && strike.num("stun") > 0 && strike.num("stun") <= 1, "raiju strike (경고 원 1초 넘게 · 감전 1초 이하)");
        Obj bubble = mons.obj("float_ray").obj("bubble");
        check(bubble.num("range") > bubble.num("keep") && bubble.num("keep") > mons.obj("float_ray").num("reach") && bubble.num("speed") > 0
                && bubble.num("life") > 0 && bubble.num("radius") > 0 && bubble.num("attack") > 0 && bubble.num("lift") > 0 && bubble.num("float") > 0, "float ray bubble");
        Obj gaze = mons.obj("basilisk").obj("gaze");
        check(gaze.num("range") > 0 && gaze.num("prep") >= 20 && gaze.num("arc") > 0 && gaze.num("arc") < 180 && gaze.num("facing") > 0 && gaze.num("facing") < 90
                && gaze.num("stone") > 0 && gaze.num("stone") <= 3, "basilisk gaze (예고 1초 · 석화 3초 이하)");
        Obj well = mons.obj("weight_golem").obj("well");
        check(well.num("radius") > well.num("slam") && well.num("prep") >= 20 && well.num("pull") > 0 && well.num("mult") >= 1 && well.list("heavy").size() == 2,
                "weight golem well (끌어당김 1초 넘게)");
        check("weight".equals(mons.obj("weight_golem").obj("shock").str("fx")), "weight golem shock fx");
        // 섬 맵 사냥터: 섬마다 몬스터가 겹치지 않음 · 번개 · 바위 나라 섬은 새 몬스터
        Map<String, String> islandOf = new LinkedHashMap<>();
        Map<String, Set<String>> perIsland = new LinkedHashMap<>();
        for (mmorpg.core.field.FieldPlan.Site s : mmorpg.core.field.FieldPlan.get().sites("zone")) {
            check(all.contains(s.mob()), "zone " + s.id() + " mob " + s.mob());
            String was = islandOf.putIfAbsent(s.mob(), s.island());
            check(was == null || was.equals(s.island()), "zone mob " + s.mob() + " on two islands (" + was + ", " + s.island() + ")");
            perIsland.computeIfAbsent(s.island(), x -> new HashSet<>()).add(s.mob());
        }
        check(perIsland.getOrDefault("thunder", Set.of()).equals(Set.of("kappa", "kamaitachi", "raiju")), "thunder zones " + perIsland.get("thunder"));
        check(perIsland.getOrDefault("sage", Set.of()).equals(Set.of("float_ray", "basilisk", "weight_golem")), "sage zones " + perIsland.get("sage"));
        // 레벨마다 경험치를 주는 몬스터 (내 레벨 + 2 이하, xpUntil > 내 레벨)
        for (int lv = 0; lv <= 59; lv++) {
            boolean any = false;
            for (String k : order) {
                Obj m = mons.obj(k);
                if (m.num("level") <= lv + 2 && m.num("xpUntil") > lv) any = true;
            }
            check(any, "xp source at level " + lv);
        }
        // 레벨업 곡선
        check(Leveling.baseNeed(0) == 7 && Leveling.baseNeed(14) == 35 && Leveling.baseNeed(15) == 37 && Leveling.baseNeed(29) == 107
                && Leveling.baseNeed(30) == 112 && Leveling.baseNeed(39) == 193, "vanilla curve");
        check(Math.abs(Leveling.needMult() - 9) < 1e-9, "needMult 9 (2026-12-24 ×3 — 예전 3)");
        // 0.24.1 갈수록 더 (ramp): 10렙까지 바닐라 × 3 그대로, 그 뒤 한 레벨마다 커져 40렙에서 × 3 (= 바닐라 × 9), 그 뒤로도 같은 기울기
        check(Leveling.ramp(0) == 1 && Leveling.ramp(10) == 1 && Math.abs(Leveling.ramp(25) - 2) < 1e-9 && Math.abs(Leveling.ramp(40) - 3) < 1e-9
                && Math.abs(Leveling.ramp(55) - 4) < 1e-9, "ramp 1 · 1 · 2 · 3 · 4 at 0 · 10 · 25 · 40 · 55");
        check(Leveling.need(0) == 63 && Leveling.need(9) == 225 && Leveling.need(10) == 243, "need up to level 10 = vanilla × 9 " + Leveling.need(0) + " " + Leveling.need(10));
        check(Leveling.need(11) == 278 && Leveling.need(20) == 930 && Leveling.need(30) == 2352 && Leveling.need(39) == 5095 && Leveling.need(40) == 5454
                && Leveling.need(45) == 7410, "need with ramp " + Leveling.need(11) + " " + Leveling.need(20) + " " + Leveling.need(30) + " " + Leveling.need(39)
                        + " " + Leveling.need(40) + " " + Leveling.need(45));
        for (int lv = 10; lv < 60; lv++) check(Leveling.need(lv + 1) > Leveling.need(lv), "need grows at " + lv);
        // 0.24.2 최고 레벨 60
        check(Leveling.maxLevel() == 60 && Leveling.atMax(60) && Leveling.atMax(61) && !Leveling.atMax(59), "max level 60 " + Leveling.maxLevel());
        check(Leveling.pointsForLevels(0, 3) == 7 + 9 + 11, "quest 3 levels at 0 = 27 " + Leveling.pointsForLevels(0, 3));
        check(Leveling.pointsForLevels(30, 1) == 112 && Leveling.pointsForLevels(5, 0) == 0, "quest levels → points (vanilla — ramp 없음)");
        check(Leveling.total(1) == 63 && Leveling.total(11) == 1683 && Leveling.total(40) == 57956, "total to 11 = 1,683 · to 40 = 57,956 (2026-12-24 ×3 — 예전 561 · 19,317) "
                + Leveling.total(11) + " " + Leveling.total(40));
        // merge
        Map<String, Object> a = new LinkedHashMap<>();
        Map<String, Object> t = new LinkedHashMap<>();
        t.put("x", 1);
        a.put("T", t);
        a.put("L", new ArrayList<>(List.of(1, 2)));
        a.put("N", 1);
        Map<String, Object> o = new LinkedHashMap<>();
        Map<String, Object> t2 = new LinkedHashMap<>();
        t2.put("y", 2);
        t2.put("_c", "skip");
        o.put("T", t2);
        o.put("L", List.of(3));
        o.put("N", 5);
        o.put("_comment", "skip");
        Rules.merge(a, o);
        check(Json.stringify(a).equals("{\"T\":{\"x\":1,\"y\":2},\"L\":[3],\"N\":5}"), "merge " + Json.stringify(a));

        // 2026-12-19 갈래 (extends — 5장 성벽 위의 수르트): 바탕 위에 깊게 합침 · extends 는 지움
        Map<String, Object> e0 = new LinkedHashMap<>();
        Map<String, Object> base0 = new LinkedHashMap<>();
        base0.put("hp", 10);
        base0.put("arena", new LinkedHashMap<>(Map.of("theme", "muspel", "radius", 44)));
        e0.put("a", base0);
        Map<String, Object> var0 = new LinkedHashMap<>();
        var0.put("extends", "a");
        var0.put("arena", new LinkedHashMap<>(Map.of("theme", "wall")));
        e0.put("b", var0);
        Map<String, Object> top = new LinkedHashMap<>();
        top.put("BOSSES", e0);
        Rules.resolveExtends(top);
        @SuppressWarnings("unchecked")
        Map<String, Object> got = (Map<String, Object>) ((Map<String, Object>) top.get("BOSSES")).get("b");
        check(got.get("hp").equals(10) && !got.containsKey("extends") && "a".equals(got.get("variantOf")) && ((Map<?, ?>) got.get("arena")).get("theme").equals("wall")
                && ((Map<?, ?>) got.get("arena")).get("radius").equals(44), "extends " + Json.stringify(got));
        Obj sw = Rules.get().obj("BOSSES").objOrNull("surtr_wall");
        Obj su = Rules.get().obj("BOSSES").obj("surtr");
        check(sw != null && sw.num("hp") == su.num("hp") && sw.obj("arena").str("theme").equals("fire_wall") && sw.obj("meteors").num("first") == su.obj("meteors").num("first")
                && sw.truthy("story") && !sw.truthy("trial") && sw.strOrNull("extends") == null && "surtr".equals(sw.strOrNull("variantOf"))
                && Mobs.bossId("surtr_wall").equals("rpg:boss_surtr") && Mobs.altarId("surtr_wall").equals("rpg:altar_surtr_wall")
                && !Relics.bossRolls("surtr_wall").isEmpty() && Relics.bossRolls("surtr_wall").equals(Relics.bossRolls("surtr")), "surtr_wall extends surtr");

        System.out.println("MonstersMoreTest: " + ok + " ok, " + BAD.size() + " failed");
        for (String b : BAD) System.out.println("  FAIL " + b);
        if (!BAD.isEmpty()) System.exit(1);
    }

    /** 2026-12-24 레벨 계수 전 체력 (설정 값 — 계수 × 일반 몬스터 ×1.5 로 나눔) */
    static double designHp(Obj m) {
        Obj ls = Rules.get().root().objOrNull("LEVEL_SCALE");
        double mult = ls == null ? 1 : ls.numOr("monsterHp", 1);
        return Math.round(m.num("hp") / (LevelScale.of(m.num("level")) * mult));
    }

    /** 2026-12-24 애드온 몬스터 설정에 레벨 계수를 곱한 모습 (Rules.applyLevelScale 과 같게 — 체력 · 공격) */
    @SuppressWarnings("unchecked")
    static Object scaledMonster(Object raw) {
        if (!(raw instanceof Map<?, ?> m0) || !(m0.get("level") instanceof Number lv)) return raw;
        Map<String, Object> m = new LinkedHashMap<>((Map<String, Object>) m0);
        Obj ls = Rules.get().root().objOrNull("LEVEL_SCALE");
        double k = LevelScale.of(lv.doubleValue());
        if (ls != null && m.get("hp") instanceof Number hp) m.put("hp", Math.round(hp.doubleValue() * k * ls.numOr("monsterHp", 1) * 10) / 10.0);
        if (ls != null && m.get("attack") instanceof Number at) m.put("attack", Math.round(at.doubleValue() * k * ls.numOr("monsterAttack", 1) * 10) / 10.0);
        // 2026-12-26 실버 단위 (SilverScale · Rules.applySilverScale): 떨어뜨리는 실버 [확률, 최소, 최대] 의 최소 · 최대 × 그 레벨 배율
        if (SilverScale.ON && m.get("emerald") instanceof List<?> em && em.size() >= 3) {
            List<Object> ne = new java.util.ArrayList<>((List<Object>) em);
            for (int i = 1; i <= 2; i++) if (ne.get(i) instanceof Number n) ne.set(i, (double) SilverScale.round(n.doubleValue() * SilverScale.of(lv.doubleValue())));
            m.put("emerald", ne);
        }
        return m;
    }
}
