package mmorpg.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 0.27.0 직업 시험 (JUnit 없이 main — check-core.sh): jobs.json 의 모양 (직업 11 · 순서 · 무기 11종이 하나씩 · 칸 다섯 · 재사용 대기 틀),
 * 세기 (스킬 배율 합 = 검사 틀 × 직업 세기, 부분 합 = 배율 합), 칸 해금 레벨, 직업 위력 P (40렙 의도한 빌드 = 42), 지속 보정 (룬과 같은 단계),
 * 마검사 「마력 검술」 (칼 요구 · 칼 평타 배율 2.76 = 검사의 79%), 마검 힘 계수 1% (티르빙 2.99 = 85%). 하나라도 틀리면 종료 코드 1.
 */
public final class JobsTest {
    private JobsTest() {}

    private static final List<String> BAD = new ArrayList<>();
    private static int ok;

    private static void check(boolean cond, String what) {
        if (cond) ok++;
        else BAD.add(what);
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-6;
    }

    private static boolean near(double a, double b, double eps) {
        return Math.abs(a - b) < eps;
    }

    private static double sum(Jobs.Skill k, String key) {
        double s = 0;
        for (Object o : k.def().list(key)) s += ((Number) o).doubleValue();
        return s;
    }

    /**
     * 0.31.0 직업 스킬 강화: 5단계 · 단계마다 계수 +10% (5단계 ×1.5 = 룬 5돌), 필요 레벨 42 · 44 · 46 · 48 · 50 (2026-12-27 — 예전 44 ~ 60), 값 (골드 · 필드 드랍 · 4 · 5단계 보스 재료 —
     * 모두 있는 아이템), 스킬마다 up 키 (스킬 정의에 있는 값 · 피해 없는 스킬은 창벽 말고 모두 up 키), 곱한 값 · bonus · 글자, 노가다 어림 (스킬 하나 골드 130 · 필드
     * 처치 880)
     */
    private static void upgrade() {
        check(Jobs.upMax() == 5 && near(Jobs.upPer(), 0.1), "upgrade 5 steps · +10%");
        double[] mult = {1, 1.1, 1.2, 1.3, 1.4, 1.5};
        for (int i = 0; i <= 5; i++) check(near(Jobs.upMult(i), mult[i]), "upMult " + i + " = " + Jobs.upMult(i));
        check(near(Jobs.upMult(-2), 1) && near(Jobs.upMult(9), 1.5) && Jobs.upClamp(7) == 5, "upMult clamps");
        check(near(Jobs.upMult(5), RuneBreak.coef(5)), "5단계 = 룬 5돌 계수 " + RuneBreak.coef(5));
        int[] levels = {42, 44, 46, 48, 50}; // 2026-12-27 2차 전직 (50렙) 전에 +5 (사용자 "2차 전직 퀘스트에 직업 스킬 레벨 다 만렙")
        int[] gold = {5, 10, 20, 35, 60};
        int goldSum = 0;
        int dropSum = 0;
        Set<String> drops = new HashSet<>();
        for (Object o : Rules.get().obj("MONSTER_DROPS").keys()) drops.add(Rules.get().obj("MONSTER_DROPS").obj(String.valueOf(o)).str("item"));
        Set<String> boss = new HashSet<>();
        for (Object o : Rules.get().obj("BOSS_MATERIALS").keys()) boss.add(Rules.get().obj("BOSS_MATERIALS").obj(String.valueOf(o)).str("item"));
        Map<String, Integer> bossNeed = new java.util.LinkedHashMap<>();
        for (int to = 1; to <= 5; to++) {
            Jobs.UpStep s = Jobs.upStep(to);
            check(s != null && s.to() == to && s.level() == levels[to - 1] && Jobs.upLevel(to) == levels[to - 1], "step " + to + " level " + (s == null ? -1 : s.level()));
            if (s == null) continue;
            check(s.gold() == gold[to - 1], "step " + to + " gold " + s.gold());
            goldSum += s.gold();
            boolean hasBoss = false;
            for (Jobs.UpItem it : s.items()) {
                check(it.count() > 0 && (drops.contains(it.id()) || boss.contains(it.id())), "step " + to + " item exists " + it.id());
                if (drops.contains(it.id())) dropSum += it.count();
                if (boss.contains(it.id())) {
                    hasBoss = true;
                    bossNeed.merge(it.id(), it.count(), Integer::sum);
                }
            }
            check(hasBoss == (to >= 4), "boss materials only at 4 · 5 (step " + to + ")");
        }
        check(Jobs.upStep(0) == null && Jobs.upStep(6) == null && Jobs.upLevel(6) == Integer.MAX_VALUE, "no step 0 · 6");
        // 노가다 어림 (스킬 하나 0 → 5): 골드 130 · 필드 전리품 440 (50% — 처치 880) · 이미르 재료 4 + 4 · 니드호그 3 · 스콜과 하티 3 (2026-12-27 수르트 재료 대신 — 2차 전직 전)
        check(goldSum == 130 && dropSum == 440, "grind per skill: gold " + goldSum + " · drops " + dropSum);
        check(bossNeed.equals(Map.of("rpg:ymir_heart", 4, "rpg:ymir_bone", 4, "rpg:ygg_root", 3, "rpg:hati_mane", 3)), "boss materials " + bossNeed);
        check(Jobs.upLevel(Jobs.upMax()) <= Jobs.advanceLevel(), "+5 before the 2nd advance (lv " + Jobs.upLevel(Jobs.upMax()) + " ≤ " + Jobs.advanceLevel() + ")");

        // 스킬마다 up 키: 스킬 정의에 있는 값, 피해 없는 스킬 (total 0) 은 창벽 (찌르기가 위력 P) 말고 모두 up 키가 있음
        int withUp = 0;
        for (Jobs.Job j : Jobs.all()) {
            for (Jobs.Skill k : j.skills()) {
                for (Jobs.UpKey u : Jobs.upKeys(k)) {
                    check(k.def().has(u.key()) && !u.name().isEmpty() && List.of("pct", "pctp", "x", "sec").contains(u.fmt()), k.id() + " up key " + u.key());
                }
                if (!Jobs.upKeys(k).isEmpty()) withUp++;
                if (k.total() <= 0 && Jobs.upKeys(k).isEmpty()) check(k.id().equals("lancer_wall"), k.id() + " has no damage and no up key");
                check(!Jobs.upLines(k, 0, 1).isEmpty(), k.id() + " shows what an upgrade does");
            }
        }
        check(withUp == 12, "12 skills with up keys (2026-11-15 팬텀 아처 — 썬더 스텝 · 스톰 아이 빠짐 · 2026-12-25 팔라딘 새 스킬셋 — 돌진 보호막 · 궁극기 회복 빠짐) " + withUp);
        // 0.51.0 4번 칸 (태세 · 강화) 을 피해 스킬로 바꾼 직업 (사용자 "직업 중에 구지 강화 시키면 어색한 애들은 빼자"): 배율 합 = 태세 칸 몫 12 × 세기 (검사 기준
        // 초당 0.4 · 30초) · 직업 맞춤 밖 (budget stance) · 강화 열쇠 없음 (위력 P 가 오름)
        int stanceDamage = 0;
        List<Jobs.Job> every = new ArrayList<>(Jobs.all());
        every.addAll(Jobs.allAdvanced());
        for (Jobs.Job j : every) {
            Jobs.Skill k = j.skill(3);
            check(Jobs.stanceBudget(k) == (k.total() > 0), j.id() + " slot 3 damage ↔ budget stance");
            for (int i : new int[] {0, 1, 2, 4}) check(!Jobs.stanceBudget(j.skill(i)), j.id() + " budget stance only in slot 3");
            if (k.total() <= 0) continue;
            stanceDamage++;
            // 2026-12-27 사제 세기 0.6 → 0.8 (배틀 힐러 — 다섯 칸 모두 피해): 워록 블러드 체인은 예전 몫 12 × 0.6 그대로 (워록의 세기는 그대로 — dps 2.42)
            double sc = j.id().equals("warlock") ? 0.6 : j.scale();
            check(near(k.total(), 12 * sc) && near(k.cd(), stanceCd(k, 30)) && near(Jobs.paceMult(k), k.cd() / 30) && Jobs.upKeys(k).isEmpty() && !k.def().has("dur"), j.id() + " stance budget " + k.total() + " = 12 × "
                    + sc);
        }
        check(stanceDamage == 15, "fifteen slot-3 damage skills (2027-01-02 정령술사 줄 셋 · 2026-12-23 워록 리메이크의 블러드 체인 더함 · 2026-11-28 워로드의 베어 스톰프가 빠지고 자이언트 슬레이어는 자이언트 하트 태세 · 2026-11-15 아스널 킹의 킹스 저지먼트 · 블레이드 레인저의 포지 브레이커 · 팬텀 아처의 팬텀 버스트 · 매지션 · 마검사 · 아케인 블레이드 · 아크메이지 · 네크로맨서 · 피에로 · 스톰 랜서 · 드라군 — 2026-11-07 글래디에이터의 액스 그라인더가 요툰 그립 태세로 · 아크메이지의 스펠 서지가 셀레스티얼 오빗으로 · 소울 리퍼의 랜턴 오브 소울즈가 스펙트럴 사이스 태세로) "
                + stanceDamage);

        Jobs.Job sw = Jobs.job("swordsman");
        Jobs.Skill mirror = sw.skill("swordsman_mirror");
        check(near(Jobs.upValue(mirror, "echo", 0.35, 5), 0.525) && near(Jobs.upValue(mirror, "echo", 0.35, 0), 0.35), "mirror echo ×1.5");
        check(near(Jobs.upValue(mirror, "guard", 0.15, 5), 0.15), "guard is not an up key");
        Jobs.Skill veil = Jobs.job("assassin").skill("assassin_veil");
        check(near(Jobs.upValue(veil, "first", 2.5, 5), 3.25) && near(Jobs.upValue(veil, "first", 2.5, 1), 2.65), "veil first: bonus only (1 + 1.5 × m)");
        Jobs.Skill heal = Jobs.job("priest").skill("priest_heal");
        check(near(Jobs.upValue(heal, "grace", 0.06, 3), 0.078), "priest petal blade grace +30% (2026-12-27 페탈 블레이드 — 은총 회복 · 꽃의 성녀가 1차)");
        Jobs.Skill oath = Jobs.job("paladin").skill("paladin_oath");
        check(near(Jobs.upValue(oath, "dur", 200, 5), 300) && near(Jobs.upValue(oath, "aura", 0.15, 5), 0.15), "oath duration ×1.5 · aura unchanged");

        // 글자
        check(Jobs.upLines(sw.skill(0), 2, 3).equals(List.of("위력 ×1.2 → ×1.3")), "flurry lines " + Jobs.upLines(sw.skill(0), 2, 3));
        check(Jobs.upLines(mirror, 0, 1).equals(List.of("두 번째 베기 35% → 38.5%")), "mirror lines " + Jobs.upLines(mirror, 0, 1));
        check(Jobs.upLines(veil, 0, 1).equals(List.of("첫 공격 ×2.5 → ×2.65")), "veil lines " + Jobs.upLines(veil, 0, 1));
        check(Jobs.upLines(oath, 0, 1).equals(List.of("지속 10초 → 11초")), "oath lines " + Jobs.upLines(oath, 0, 1));
        check(Jobs.upLines(Jobs.job("priest").skill("priest_hymn"), 0, 1).equals(List.of("위력 ×1 → ×1.1", "정원 안 회복 (0.5초마다) 1.5% → 1.65%")),
                "garden lines " + Jobs.upLines(Jobs.job("priest").skill("priest_hymn"), 0, 1));
        check(Jobs.upLines(Jobs.job("saint").skill("saint_wing"), 0, 1).equals(List.of("위력 ×1 → ×1.1", "원 안 회복 (0.5초마다) 1.5% → 1.65%")),
                "circle lines " + Jobs.upLines(Jobs.job("saint").skill("saint_wing"), 0, 1));
        check(Jobs.upLines(Jobs.job("lancer").skill("lancer_wall"), 0, 1).equals(List.of("위력 ×1 → ×1.1")), "wall lines (power only)");
        check(Jobs.upNow(mirror, 2).equals(List.of("두 번째 베기 42%")) && Jobs.upNow(sw.skill(4), 5).equals(List.of("위력 ×1.5")), "now lines");
        check(Jobs.upStars(3).equals("★★★☆☆") && Jobs.upStars(0).equals("☆☆☆☆☆") && Jobs.upStars(9).equals("★★★★★"), "stars");
    }

    public static void main(String[] args) {
        // 모양: 직업 12 (설계 문서 순서 · 2027-01-02 정령술사는 매지션 다음) · 무기 12종이 하나씩 (마검사는 칼 · 마검)
        // 2026-12-25 팔라딘 (성기사를 브루저로 — 사용자 "전사랑 비슷한 포지션") 은 전사 다음
        List<String> ids = List.of("swordsman", "warrior", "paladin", "spellblade", "mage", "spiritist", "archer", "assassin", "lancer", "reaper", "priest", "guardian");
        List<String> names = List.of("검사", "전사", "팔라딘", "마검사", "매지션", "정령술사", "팬텀 아처", "암살자", "창술사", "사신", "사제", "수호기사");
        check(Jobs.order().equals(ids), "order " + Jobs.order());
        for (int i = 0; i < ids.size(); i++) check(Jobs.job(ids.get(i)).name().equals(names.get(i)), "name " + ids.get(i));
        // 2026-11-14 숨긴 직업 (jobs.json hidden — 사용자 "직업을 줄이자" · "궁수, 스나이퍼, 배틀아처, 워로드, 피닉스 가드를 없애라고" · "둘 다 숨김"):
        // 1차 숨김이면 2차까지 · 2차만 숨김 (워로드 · 피닉스 가드) — 데이터는 그대로 (order · all · job)
        // 2026-11-15 궁수는 팬텀 아처로 리메이크해 다시 보임 — 옛 2차 (스나이퍼 · 배틀 아처) 만 숨김
        // 2026-12-25 수호기사 (2차 이그드라실 워든까지) · 타이런트 숨김 → 팔라딘 · 썬더로드 · 다크 나이트 (팔라딘의 반전) 보임
        check(Jobs.visibleOrder().equals(List.of("swordsman", "warrior", "paladin", "mage", "spiritist", "archer", "assassin", "priest")), "visible order " + Jobs.visibleOrder());
        for (String id : List.of("spellblade", "lancer", "reaper", "guardian", "arcaneblade", "elementalblade", "stormlancer", "dragoon", "soulreaper",
                "executioner", "yggwarden", "tyrant")) check(Jobs.hidden(id) && Jobs.job(id) != null, "hidden " + id);
        // 2026-11-28 워로드 · 피닉스 가드 자리에 새 각성 (사용자 "전사 각성과 수호기사 각성을 추가할거임") — 옛 둘은 지움
        check(Jobs.job("warlord") == null && Jobs.job("phoenix") == null && !Jobs.hiddenIds().contains("warlord") && !Jobs.hiddenIds().contains("phoenix"), "warlord · phoenix gone");
        for (String id : List.of("swordsman", "swordmaster", "bloodknight", "warrior", "giantslayer", "frostraider", "mage", "arcmage", "necromancer", "spiritist", "elementalist", "spiritbrawler", "assassin",
                "trickster", "pierrot", "priest", "saint", "warlock", "paladin", "thunderlord", "darkknight", "archer", "arsenalking", "bladeranger"))
            check(!Jobs.hidden(id), "shown " + id);
        check(!Jobs.hidden("") && !Jobs.hidden(null) && !Jobs.hidden("nope"), "hidden(unknown) false");
        check(Jobs.visibleAdvance("warrior", "awaken") == Jobs.job("giantslayer") && Jobs.visibleAdvance("warrior", "invert") == Jobs.job("frostraider")
                && Jobs.visibleAdvancedOf("warrior").equals(List.of(Jobs.job("giantslayer"), Jobs.job("frostraider"))) && Jobs.visibleAdvancedOf("archer").size() == 2
                && Jobs.visibleAdvancedOf("paladin").equals(List.of(Jobs.job("thunderlord"), Jobs.job("darkknight"))) && Jobs.visibleAdvancedOf("swordsman").size() == 2
                && Jobs.visibleAdvance("paladin", "invert") == Jobs.job("darkknight") && Jobs.visibleAdvancedOf("guardian").isEmpty()
                && Jobs.job("tyrant").base().equals("paladin") && Jobs.job("darkknight").base().equals("paladin"),
                "visible advanced");
        Set<String> firstWeapons = new HashSet<>();
        for (Jobs.Job j : Jobs.all()) {
            check(!j.weapons().isEmpty(), j.id() + " has weapons");
            for (String w : j.weapons()) check(Weapons.allTypes().contains(w), j.id() + " weapon type " + w);
            firstWeapons.add(j.weapons().get(j.id().equals("spellblade") ? 1 : 0));
            for (String s : j.stats()) check(Stats.STAT_KEYS.contains(s), j.id() + " stat " + s);
            check(j.color().length == 2 && j.color()[0].length == 3 && j.color()[1].length == 3, j.id() + " two colors");
            for (double[] c : j.color()) for (double v : c) check(v >= 0 && v <= 1, j.id() + " color range");
            check(j.trait() != null && !j.trait().name().isEmpty(), j.id() + " trait");
            check(j.skills().size() == Jobs.SLOTS, j.id() + " five skills");
            double[] cds = {6, 12, 15, 30, 60};
            for (int i = 0; i < j.skills().size(); i++) {
                Jobs.Skill k = j.skills().get(i);
                check(k.slot() == i && !k.name().isEmpty() && !k.desc().isEmpty(), j.id() + " skill " + i);
                check(paceOk(k, cds[i]), j.id() + " skill " + i + " cd " + k.cd());
            }
            if (j.rune() != null) check(Runes.ALL_FAMILIES.contains(j.rune()), j.id() + " rune family " + j.rune());
        }
        check(firstWeapons.size() == 12 && firstWeapons.containsAll(Weapons.allTypes()), "every weapon type has a job " + firstWeapons);
        // 2026-12-31 상점 · 대장장이에 나오는 무기 = 고를 수 있는 직업의 무기 (숨긴 수호기사 · 마검사 · 창술사 · 사신의 방패 · 마검 · 창 · 낫 없음)
        check(Jobs.weaponTypes().equals(List.of("sword", "dagger", "axe", "bow", "wand", "hammer", "scepter", "tome")), "weapon types in use " + Jobs.weaponTypes());
        for (String id : Jobs.visibleOrder()) check(Jobs.weaponTypes().containsAll(Jobs.job(id).weapons()), id + " finds its weapon in the shop");
        check(Jobs.find("검사").id().equals("swordsman") && Jobs.find("spellblade").name().equals("마검사") && Jobs.find("없음") == null && Jobs.job("") == null, "find");
        check(Jobs.job("spellblade").usesWeapon("sword") && Jobs.job("spellblade").usesWeapon("greatsword") && !Jobs.job("swordsman").usesWeapon("greatsword"), "weapons");
        // 2026-12-05 스탯 역할: 적용 스탯 글 = 마력 (마법) / 힘 (물리)
        check(Jobs.job("spellblade").weaponText().equals("칼 · 마검") && Jobs.job("spellblade").statText().equals("마력 (마법)")
                && Jobs.job("guardian").statText().equals("체력 (물리)") && Jobs.job("swordsman").statText().equals("힘 (물리)"), "weapon / stat text");

        // 세기: 배율 합 = 검사 틀 (5 · 3 · 9 · 태세 · 40) × 세기 (설계 문서 — 마검사 ×1.7: 8.5 · 5.1 · 15.3 · 68)
        double[] template = {5, 3, 9, 0, 40};
        for (Jobs.Job j : Jobs.all()) {
            for (int i = 0; i < Jobs.SLOTS; i++) {
                Jobs.Skill k = j.skill(i);
                if (template[i] == 0 || k.total() == 0) continue;
                // 설계 문서의 예외: 사신 혼백 폭발 (기본 8 + 혼) — 2026-12-27 사제는 배틀 힐러 (세기 0.8 — 디바인 서클 7.2 = 9 × 0.8) 라 예외 없음
                if (i == 2 && j.id().equals("reaper")) continue;
                double want = template[i] * j.scale();
                // 스킬이 들어간 직업은 그대로, 나머지는 설계 문서처럼 소수 한 자리 (4.75 → 4.8)
                check(j.ready() ? near(k.total(), want) : Math.abs(k.total() - want) < 0.051, j.id() + " slot " + i + " total " + k.total() + " = " + template[i] + " × " + j.scale());
            }
        }
        Jobs.Job sw = Jobs.job("swordsman");
        Jobs.Job sb = Jobs.job("spellblade");
        Jobs.Job wa = Jobs.job("warrior");
        Jobs.Job mg = Jobs.job("mage");
        Jobs.Job ar = Jobs.job("archer");
        Jobs.Job as = Jobs.job("assassin");
        Jobs.Job la = Jobs.job("lancer");
        Jobs.Job re = Jobs.job("reaper");
        Jobs.Job pa = Jobs.job("paladin");
        Jobs.Job pr = Jobs.job("priest");
        Jobs.Job gu = Jobs.job("guardian");
        check(Jobs.all().stream().allMatch(Jobs.Job::ready) && Jobs.all().size() == 12,
                "ready: all 12 (0.28.0 검사 · 마검사 · 전사 · 매지션 · 궁수 · 0.29.0 암살자 · 창술사 · 사신 · 0.30.0 성기사 · 사제 · 수호기사)");
        Set<String> skillIds = new HashSet<>();
        for (Jobs.Job j : Jobs.all()) {
            for (Jobs.Skill k : j.skills()) check(!k.id().isEmpty() && k.id().startsWith(j.id() + "_") && skillIds.add(k.id()), "unique skill id " + k.id());
        }
        // 부분 합 = 배율 합
        check(near(sum(sw.skill(0), "hits"), 5) && near(sw.skill(0).total(), 5), "연참 1.2 + 1.2 + 2.6");
        check(near(sw.skill(1).num("mult", 0), 3), "섬보 3");
        check(near(sum(sw.skill(2), "hits"), 9), "원월참 4.5 × 2");
        check(near(sum(sw.skill(4), "beats") + sw.skill(4).num("final", 0), 40) && sw.skill(4).def().list("beats").size() == 4, "라그나로크 5 × 4 + 20");
        check(near(sb.skill(0).num("slash", 0) + sb.skill(0).num("burst", 0), 8.5), "비전 참격 3.8 + 4.7");
        check(near(sb.skill(1).num("path", 0) + sb.skill(1).num("blast", 0), 5.1), "마력 도약 2.55 + 2.55");
        // 같은 적을 여러 번 치는 스킬은 무적 시간 (10틱) 만큼 띄움
        check(sw.skill(0).num("gap", 0) >= 10 && sw.skill(2).num("gap", 0) >= 10 && sw.skill(4).num("every", 0) >= 10 && sb.skill(0).num("delay", 0) >= 10
                && sb.skill(1).num("delay", 0) >= 10 && sb.skill(2).num("gap", 0) >= 10 && sb.skill(4).num("gap", 0) >= 10 && sb.skill(4).num("after", 0) >= 10, "i-frame spacing");
        // 라그나로크: 마지막 베기와 내리꽂음 사이도 10틱 넘게 (뛰어오름은 그 안 — 내리꽂는 틱에 땅)
        check(sw.skill(4).num("finalDelay", 0) >= 10 && sw.skill(4).num("hopTicks", 0) < sw.skill(4).num("finalDelay", 0), "라그나로크 내리꽂음 14틱 뒤");
        check(near(sb.skill(2).num("lap", 0) * sb.skill(2).num("laps", 0), 15.3), "룬 검무 5.1 × 3");
        check(near(sum(sb.skill(4), "slashes") + sb.skill(4).num("thrust", 0), 68), "비전 거검 11 × 3 + 35");
        // 스펠 가이저 (0.51.0 — 스펠 인챈트 대신): 룬 원 + 마력 기둥 = 태세 칸 몫 12 × 1.7 · 기둥은 12틱 뒤 (무적 시간)
        check(near(sb.skill(3).num("circle", 0) + sb.skill(3).num("pillar", 0), 20.4) && sb.skill(3).num("eruptAt", 0) - sb.skill(3).num("plantAt", 0) >= 10
                && near(sb.skill(3).num("plantAt", 0), sb.skill(3).num("w", 0)) && near(sb.skill(3).num("eruptAt", 0), sb.skill(3).num("t", 0))
                && Jobs.utils(sb.skill(3)).equals(List.of("root", "lift")), "스펠 가이저 6 + 14.4 · w 6 · t 18");
        // 프리즘 레이 (0.51.0 — 마나 오버로드 대신): 광선 넷 (10틱마다) + 다섯 갈래 = 12 × 1.4
        check(near(sum(mg.skill(3), "beam") + mg.skill(3).num("split", 0), 16.8) && mg.skill(3).num("every", 0) >= 10
                && mg.skill(3).num("splitAt", 0) - mg.skill(3).num("first", 0) - (mg.skill(3).def().list("beam").size() - 1) * mg.skill(3).num("every", 0) >= 10
                && near(mg.skill(3).num("first", 0), mg.skill(3).num("w", 0)) && near(mg.skill(3).num("splitAt", 0), mg.skill(3).num("t", 0)), "프리즘 레이 2.4 × 4 + 7.2 · w 8 · t 48");
        check(sw.skill(1).cooldownTicks() == 240 && sb.skill(4).cooldownTicks() == 1200, "cooldown ticks");

        // 0.28.0 전사 · 매지션 · 궁수: 부분 합 = 배율 합
        check(near(wa.skill(0).num("mult", 0), 6.5) && near(wa.skill(1).num("ram", 0) + wa.skill(1).num("slam", 0), 3.9), "파쇄격 6.5 · 돌격 1.9 + 2.0");
        check(near(wa.skill(2).num("hit", 0) * wa.skill(2).num("hits", 0), 11.7), "대회전 2.34 × 5");
        check(near(wa.skill(4).num("leap", 0) * wa.skill(4).num("leaps", 0) + wa.skill(4).num("final", 0), 52), "격노 도약 7 × 4 + 24");
        check(near(mg.skill(0).num("bolt", 0) * mg.skill(0).num("bolts", 0), 7) && near(mg.skill(1).num("blast", 0), 4.2), "마탄 연사 1.4 × 5 · 위상 전환 4.2");
        check(near(mg.skill(2).num("pulse", 0) * mg.skill(2).num("pulses", 0) + mg.skill(2).num("burst", 0), 12.6), "비전 구체 1.4 × 6 + 4.2");
        check(near(mg.skill(4).num("page", 0) * mg.skill(4).num("pages", 0) + mg.skill(4).num("final", 0), 56)
                && near(mg.skill(4).num("pages", 0) % mg.skill(4).num("waves", 1), 0), "금서 개방 3 × 12 + 20 (물결마다 같은 장 수)");
        // 2026-11-15 팬텀 아처 (궁수 리메이크 — 세기 1.4: 7 · 4.2 · 12.6 · 16.8 (태세 칸 몫) · 56)
        check(near(sum(ar.skill(0), "swords"), 7) && near(ar.skill(0).total(), 7) && ar.skill(0).def().list("swords").size() == 3 && ar.skill(0).name().equals("팬텀 볼리"),
                "팬텀 볼리 2 + 2 + 3 (2026-11-28 칼 → 화살)");
        check(near(ar.skill(1).num("cross", 0) + ar.skill(1).num("back", 0), 4.2) && near(ar.skill(1).total(), 4.2) && ar.skill(1).name().equals("크로스 팽"), "크로스 팽 2.8 + 1.4");
        check(near(ar.skill(2).num("wave", 0) * ar.skill(2).num("waves", 0) + ar.skill(2).num("burst", 0), 12.6) && near(ar.skill(2).total(), 12.6)
                && ar.skill(2).name().equals("애로우 레인"), "애로우 레인 2.0 × 5 + 2.6");
        check(near(ar.skill(3).num("hit", 0) + ar.skill(3).num("blast", 0), 16.8) && near(ar.skill(3).total(), 16.8) && Jobs.stanceBudget(ar.skill(3))
                && ar.skill(3).name().equals("팬텀 버스트"), "팬텀 버스트 5.6 + 11.2 (태세 칸 몫 12 × 1.4)");
        check(near(ar.skill(4).num("wave", 0) * ar.skill(4).num("waves", 0) + ar.skill(4).num("final", 0), 56) && near(ar.skill(4).total(), 56)
                && ar.skill(4).name().equals("애로우 생추어리") && ar.trait().name().equals("환영 화살") && ar.trait().max() == 5 && near(ar.trait().def().num("burst"), 1.0),
                "애로우 생추어리 7 × 6 + 14 · 환영 화살 5 (평타 100%)");
        // 같은 적을 여러 번 치는 것은 10틱 넘게 (빠른 연타는 한 번에 넣고 숫자만 여러 줄 — 마탄 연사 · 속사 · 화살비 한 물결 · 금서의 주문)
        check(wa.skill(2).num("gap", 0) >= 10 && wa.skill(4).num("leapTicks", 0) >= 10 && wa.skill(4).num("finalDelay", 0) >= 10, "warrior i-frame spacing");
        check(mg.skill(2).num("gap", 0) >= 10 && mg.skill(2).num("dur", 0) - mg.skill(2).num("gap", 0) * mg.skill(2).num("pulses", 0) >= 10
                && mg.skill(4).num("gap", 0) >= 10 && mg.skill(4).num("finalDelay", 0) >= 10, "mage i-frame spacing");
        check(ar.skill(1).num("backAt", 0) - ar.skill(1).num("crossAt", 0) >= 10 && ar.skill(2).num("gap", 0) >= 10
                && ar.skill(2).num("burstAt", 0) - ar.skill(2).num("first", 0) - (ar.skill(2).num("waves", 0) - 1) * ar.skill(2).num("gap", 0) >= 10
                && ar.skill(3).num("blastDelay", 0) >= 10 && ar.skill(4).num("every", 0) >= 10
                && ar.skill(4).num("finalAt", 0) - ar.skill(4).num("first", 0) - (ar.skill(4).num("waves", 0) - 1) * ar.skill(4).num("every", 0) >= 10
                && near(ar.skill(1).num("backAt", 0), ar.skill(1).num("t", 0)) && near(ar.skill(1).num("crossAt", 0), ar.skill(1).num("w", 0))
                && near(ar.skill(2).num("burstAt", 0), ar.skill(2).num("t", 0)) && near(ar.skill(2).num("first", 0), ar.skill(2).num("w", 0))
                && near(ar.skill(4).num("finalAt", 0), ar.skill(4).num("t", 0)) && near(ar.skill(4).num("first", 0), ar.skill(4).num("w", 0)), "archer i-frame spacing · t · w");
        // 지속 보정: 대회전 t 40 → short · 격노 도약 · 비전 구체 · 관천일시 → long · 화살비 · 금서 개방 (장판) → zone, 나머지 한방
        check(Jobs.spreadKind(wa.skill(0)) == null && Jobs.spreadKind(wa.skill(1)) == null && "short".equals(Jobs.spreadKind(wa.skill(2)))
                && "long".equals(Jobs.spreadKind(wa.skill(4))), "warrior spread");
        check(Jobs.spreadKind(mg.skill(0)) == null && Jobs.spreadKind(mg.skill(1)) == null && "long".equals(Jobs.spreadKind(mg.skill(2)))
                && "zone".equals(Jobs.spreadKind(mg.skill(4))), "mage spread");
        check(Jobs.spreadKind(ar.skill(0)) == null && "zone".equals(Jobs.spreadKind(ar.skill(2))) && "long".equals(Jobs.spreadKind(ar.skill(4))), "archer spread");
        // 0.29.0 암살자 · 창술사 · 사신: 부분 합 = 배율 합 (설계 문서의 소수 한 자리 대신 틀 × 세기 그대로 — 4.75 · 2.85 · 8.55 / 7.25 · 4.35 · 13.05 / 6.25 · 3.75)
        check(near(as.skill(0).num("base", 0) + as.skill(0).num("per", 0) * as.trait().max(), 4.75), "낙화 0.5 + 0.85 × 표식 5");
        check(near(as.skill(1).num("blast", 0), 2.85) && near(as.skill(2).num("cut", 0) + as.skill(2).num("venom", 0) * as.skill(2).num("ticks", 0), 8.55),
                "잔영 2.85 · 요르문간드의 독니 4.55 + 1 × 4");
        check(near(as.skill(4).num("slash", 0) * as.skill(4).num("slashes", 0) + as.skill(4).num("final", 0), 38), "흑야 3 × 6 + 20");
        check(near(sum(la.skill(0), "hits"), 7.25) && la.skill(0).def().list("hits").size() == 3, "삼연창 2 + 2 + 3.25");
        check(near(la.skill(1).num("slam", 0), 4.35) && near(la.skill(2).num("spin", 0) * la.skill(2).num("spins", 0), 13.05), "장대 도약 4.35 · 선회창 6.525 × 2");
        check(near(la.skill(4).num("thrust", 0) * la.skill(4).num("thrusts", 0) * la.skill(4).num("waves", 0) + la.skill(4).num("final", 0), 58),
                "흐레스벨그의 발톱 1.75 × 4 × 4 + 30");
        check(near(la.skill(3).num("thrust", 0) * la.skill(3).num("dur", 0) / la.skill(3).num("every", 1) / 30, 0.5867, 1e-3), "창벽 1.1 × 16 / 30초 ≈ 0.58 P/초 (검사 태세 0.4 × 1.45)");
        check(near(re.skill(0).num("swing", 0) * re.skill(0).num("swings", 0), 6.25) && near(re.skill(1).num("hit", 0), 3.75), "갈퀴 베기 3.125 × 2 · 망령 걸음 3.75");
        check(near(re.skill(2).num("base", 0) * (1 + re.skill(2).num("per", 0) * 8), 11.2) && near(re.skill(2).num("base", 0) * (1 + re.skill(2).num("per", 0) * 10), 12),
                "혼백 폭발 8 × (1 + 5% × 혼) — 혼 8 = 11.2 · 10 = 12");
        check(near(re.skill(4).num("drain", 0) * re.skill(4).num("drains", 0) + re.skill(4).num("final", 0), 50), "황천문 3 × 6 + 32");
        // 같은 적을 여러 번 치는 것은 10틱 넘게 (흑야는 두 번 벨 때마다 한 번에 — every × 2, 독니의 독은 벤 뒤 every 틱마다)
        check(as.skill(4).num("every", 0) * 2 >= 10 && as.skill(4).num("finalDelay", 0) >= 10 && as.skill(2).num("every", 0) >= 10, "assassin i-frame spacing");
        check(la.skill(0).num("gap", 0) * 2 >= 10 && la.skill(2).num("gap", 0) >= 10 && la.skill(3).num("every", 0) >= 10 && la.skill(4).num("gap", 0) >= 10
                && la.skill(4).num("finalDelay", 0) >= 10, "lancer i-frame spacing");
        // 흐레스벨그의 발톱: 뒤로 뜀 (4틱) · 돌진 (dashTicks) 이 마지막 물결과 꿰뚫음 사이 (finalDelay) 안 — 꿰뚫는 틱 = t
        check(la.skill(4).num("dashTicks", 0) + 6 <= la.skill(4).num("finalDelay", 0)
                && near(la.skill(4).num("first", 0) + (la.skill(4).num("waves", 0) - 1) * la.skill(4).num("gap", 0) + la.skill(4).num("finalDelay", 0), la.skill(4).num("t", 0))
                && near(la.skill(4).num("first", 0), la.skill(4).num("w", 0)), "흐레스벨그의 발톱 timeline (first = w · last = t)");
        check(re.skill(0).num("gap", 0) >= 10 && re.skill(4).num("gap", 0) >= 10 && re.skill(4).num("finalDelay", 0) >= 10, "reaper i-frame spacing");
        // 지속 보정: 잔영 (2초 안에 터짐) · 흑야 → short, 요르문간드의 독니 (독이 2초) · 흐레스벨그의 발톱 (2.5초) → long, 황천문 (장판) → zone, 나머지 한방
        check(Jobs.spreadKind(as.skill(0)) == null && "short".equals(Jobs.spreadKind(as.skill(1))) && "long".equals(Jobs.spreadKind(as.skill(2)))
                && "short".equals(Jobs.spreadKind(as.skill(4))), "assassin spread");
        check(Jobs.spreadKind(la.skill(0)) == null && Jobs.spreadKind(la.skill(1)) == null && Jobs.spreadKind(la.skill(2)) == null
                && "long".equals(Jobs.spreadKind(la.skill(4))), "lancer spread");
        check(Jobs.spreadKind(re.skill(0)) == null && Jobs.spreadKind(re.skill(1)) == null && Jobs.spreadKind(re.skill(2)) == null
                && "zone".equals(Jobs.spreadKind(re.skill(4))), "reaper spread");
        check(as.trait().max() == 5 && near(as.trait().def().num("back"), 0.25) && as.trait().def().num("backArc") == 120, "표식 5 · 등 뒤 +25%p · 120°");
        check(la.trait().max() == 1 && near(la.trait().def().num("edgeBonus"), 0.15) && near(la.trait().def().num("momentum"), 0.1), "창끝 +15% · 다음 스킬 +10%");
        check(re.trait().max() == 10 && re.trait().def().num("kill") == 3 && near(re.trait().def().num("speedPer"), 0.01) && near(re.trait().def().num("leechPer"), 0.001),
                "혼 10 · 처치 +3 · 이동 1% · 흡혈 0.1%");
        // 2026-12-05 스탯 역할 2판 (StatRoles): 물리 직업의 위력 = 힘 계수만 (1당 1.5% — 민첩은 치명타 · 위력에 안 셈)
        check(near(rawPower(as, Map.of("str", 125.0, "lvmax", 40.0)), 12 * (1 + 125 * 0.015)) && near(rawPower(as, Map.of("dex", 125.0, "lvmax", 40.0)), 12)
                && near(rawPower(la, Map.of("str", 89.0, "dex", 36.0, "lvmax", 40.0)), 12 * (1 + 89 * 0.015))
                && near(rawPower(re, Map.of("str", 70.0, "dex", 55.0, "lvmax", 40.0)), 12 * (1 + 70 * 0.015)), "assassin · lancer · reaper P (힘 계수)");
        // 0.30.0 성기사 · 사제 · 수호기사: 부분 합 = 배율 합 (성기사 ×1.1 · 사제 ×0.6 · 수호기사 ×0.8)
        // 2026-12-25 팔라딘 새 스킬셋 (사용자 "팔라딘 게존 스킬셋도 비꿀거임" · 카드 성뢰 심판관 — 3번 썬더 크로스 · 5번 성뢰의 십자가)
        check(near(sum(pa.skill(0), "hits"), 5.5) && pa.skill(0).def().list("hits").size() == 3 && near(pa.skill(1).num("pass", 0) + pa.skill(1).num("slam", 0), 3.3),
                "썬더 콤보 1.5 + 1.5 + 2.5 · 라이트닝 러시 1.3 + 2.0");
        check(near(pa.skill(2).num("slam", 0) + pa.skill(2).num("rise", 0), 9.9), "썬더 크로스 3.3 + 6.6");
        check(near(pa.skill(4).num("pour", 0) * pa.skill(4).num("pours", 0) + pa.skill(4).num("blast", 0), 44), "성뢰의 십자가 4 × 4 + 28");
        // 2026-12-27 빛의 성녀 (사용자 카드 '배틀 힐러' · '스킬 열 개 모두 새로' · "사제랑 각성 둘다 마력챔 … 평타는 중거리" · "1차를 꽃의 성녀로 하고 2차를 빛의 성녀로"):
        // 2차 세인트의 칸 — 다섯 칸 모두 피해 (배틀 프레이어는 태세) — 홀리 스마이트 1.2 + 2.8 · 세라핌 차지 2.4 · 디바인 서클 0.6 × 8 + 2.4 · 아크엔젤 디센트 2.5 × 8 + 12
        // (= 사제 칸 틀 × 0.8 — 1차 꽃의 성녀와 같은 값)
        Jobs.Job lightJob = Jobs.job("saint");
        Jobs.Skill ps = lightJob.skill(0), pch = lightJob.skill(1), pcl = lightJob.skill(2), ppr = lightJob.skill(3), pul = lightJob.skill(4);
        check(near(pr.scale(), 0.8) && near(ps.num("pillar", 0) + ps.num("burst", 0), ps.total()) && near(ps.total(), 4) && near(pch.total(), 2.4)
                && near(pcl.num("spear", 0) * pcl.num("spears", 0) + pcl.num("final", 0), pcl.total()) && near(pcl.total(), 7.2) && ppr.total() == 0
                && near(pul.num("spear", 0) * pul.num("volleys", 0) + pul.num("final", 0), pul.total()) && near(pul.total(), 32),
                "saint (light) totals 4 (1.2 + 2.8) · 2.4 · 7.2 (0.6 × 8 + 2.4) · 태세 · 32 (2.5 × 8 + 12)");
        // 은총 (배율 1당 1.5%): 홀리 스마이트 6% (강화 키) · 디바인 서클 원 안 0.5초마다 1.5% · 아크엔젤 디센트 모두 25% · 4초 쓰러지지 않음
        check(near(ps.num("grace", 0), ps.total() * lightJob.trait().def().num("grace")) && near(pcl.num("zoneHeal", 0), 0.015) && near(pul.num("heal", 0), 0.25)
                && pul.num("undying", 0) == 80 && near(pch.num("shield", 0), 0.12) && ppr.num("dur", 0) == 210 && near(ppr.num("boost", 0), 0.4) && near(ppr.num("pillar", 0), 1.0), "saint (light) heals · shields · prayer (2026-12-27 잼: 프레이어 +40% · 기둥 100%)");
        check(near(gu.skill(0).num("mult", 0), 4) && near(gu.skill(1).num("hit", 0), 2.4) && near(gu.skill(2).num("hit", 0), 7.2) && near(gu.skill(4).num("final", 0), 32),
                "방패 치기 4 · 수호 돌입 2.4 · 방패 투척 7.2 (적마다 한 번) · 성채 32");
        // 같은 적을 여러 번 치는 것은 10틱 넘게 (콤보 세 번 · 돌진 → 내려찍기 · 찍기 → 솟구침 · 쏟아짐 → 터짐 · 성가 · 종은 10틱 넘게)
        List<Double> comboAt = pa.skill(0).def().numbersOrNull("at");
        Jobs.Skill pc = pa.skill(1), pq = pa.skill(2), pu = pa.skill(4);
        check(comboAt != null && comboAt.size() == 3 && comboAt.get(1) - comboAt.get(0) >= 10 && comboAt.get(2) - comboAt.get(1) >= 10
                && pc.num("slamAt", 0) - pc.num("steps", 0) >= 10 && pq.num("riseAt", 0) - pq.num("slamAt", 0) >= 10 && pu.num("every", 0) >= 10
                && pu.num("blastAt", 0) - pu.num("pourAt", 0) - (pu.num("pours", 0) - 1) * pu.num("every", 0) >= 10, "paladin i-frame spacing");
        // 마지막 피해 틱 = t · 첫 피해 = w (RpgJobTimingTests 와 같은 값 — 러시는 2.5칸 앞 과녁에 첫 틱에 닿음)
        check(near(comboAt.get(2), pa.skill(0).num("t", 0)) && near(comboAt.get(0), pa.skill(0).num("w", 0)) && near(pc.num("slamAt", 0), pc.num("t", 0))
                && pc.num("w", 0) <= 2 && near(pq.num("riseAt", 0), pq.num("t", 0)) && near(pq.num("slamAt", 0), pq.num("w", 0))
                && near(pu.num("blastAt", 0), pu.num("t", 0)) && near(pu.num("pourAt", 0), pu.num("w", 0)), "paladin t 25 · 14 · 18 · 62 (w 3 · 1 · 6 · 22)");
        // 같은 적을 여러 번 치는 것은 10틱 넘게 (기둥 → 터짐 · 창 · 마지막 기둥 · 창 비 · 폭발)
        check(ps.num("burstAt", 0) - ps.num("pillarAt", 0) >= 10 && pcl.num("every", 0) >= 10 && pcl.num("finalAt", 0) - pcl.num("first", 0) - (pcl.num("spears", 0) - 1)
                * pcl.num("every", 0) >= 10 && pul.num("every", 0) >= 10 && pul.num("finalAt", 0) - pul.num("first", 0) - (pul.num("volleys", 0) - 1) * pul.num("every", 0) >= 10,
                "priest i-frame spacing");
        // 수호 돌입 · 방패 치기 · 투척 · 성채는 같은 적을 한 번만 · 사제 t = 마지막 피해 · w = 첫 피해
        check(near(ps.num("burstAt", 0), ps.num("t", 0)) && near(ps.num("pillarAt", 0), ps.num("w", 0)) && near(pch.num("steps", 0), pch.num("t", 0))
                && near(pcl.num("finalAt", 0), pcl.num("t", 0)) && near(pcl.num("first", 0), pcl.num("w", 0)) && near(pul.num("finalAt", 0), pul.num("t", 0))
                && near(pul.num("first", 0), pul.num("w", 0)), "priest t 16 · 6 · 90 · 106 (w 6 · 0 · 10 · 24)");
        // 지속 보정: 썬더 콤보 (25틱) · 라이트닝 러시 (내려찍기 14틱) · 썬더 크로스 · 방패 투척 → short, 성뢰의 십자가 · 새벽의 종 → long, 성가 → zone,
        // 성채 (8초 뒤 무너짐) → zoneLong, 나머지 한방
        check("short".equals(Jobs.spreadKind(pa.skill(0))) && "short".equals(Jobs.spreadKind(pa.skill(1))) && "short".equals(Jobs.spreadKind(pa.skill(2)))
                && "long".equals(Jobs.spreadKind(pa.skill(4))), "paladin spread");
        check("short".equals(Jobs.spreadKind(pr.skill(0))) && Jobs.spreadKind(pr.skill(1)) == null && "zoneLong".equals(Jobs.spreadKind(pr.skill(2)))
                && "long".equals(Jobs.spreadKind(pr.skill(4))), "priest spread");
        // 0.50.0 직업 시간 시험: 파수꾼의 방패는 한 적에 한 번에 들어감 (튕겨 가는 것은 다른 적 — 룬과 같이 한 적 기준) → 한방
        check(Jobs.spreadKind(gu.skill(0)) == null && Jobs.spreadKind(gu.skill(1)) == null && Jobs.spreadKind(gu.skill(2)) == null
                && "zoneLong".equals(Jobs.spreadKind(gu.skill(4))) && near(Jobs.spreadMult(gu.skill(4)), 1.15), "guardian spread");
        // 2026-12-25 심판 (브루저): 5가 되면 낙뢰 (위력 × 1) · 0.5초 기절 · 심판의 힘 (8초 안의 다음 공격 스킬 +20%) — 수호 오라 · 보스 받는 피해 없음
        check(pa.trait().max() == 5 && pa.trait().def().num("judgeFor") == 200 && pa.trait().def().num("stun") == 10 && near(pa.trait().def().num("bolt"), 1.0)
                && near(pa.trait().def().num("empower"), 0.2) && pa.trait().def().num("empowerFor") == 160 && near(pa.trait().def().numOr("aura", 0), 0)
                && !pa.trait().def().has("bossTaken"), "심판 5 · 10초 · 낙뢰 × 1 · 기절 0.5초 · 심판의 힘 +20% (8초) · 오라 없음");
        // 2026-12-26 사용자 "모피흡 비중을 맞추자" · "낮춰": 흡혈 10% → 5% (1초에 최대 체력 3% 까지 — JOB_LEECH, jobLeech 에서)
        check(near(pa.skill(3).num("bolt", 0), 0.5) && near(pa.skill(3).num("steal", 0), 0.05) && pa.skill(3).num("judge", 0) == 1 && pa.skill(3).num("dur", 0) == 200
                && !pa.skill(3).def().has("aura") && !pa.skill(3).def().has("regen"), "크루세이드 벼락 50% · 흡혈 5% · 심판 +1 · 10초");
        // 2026-12-27 신앙 (배틀 힐러): 은총 배율 1당 1.5% · 홀 평타 1% (0.5초에 한 번) · 10칸 · 넘친 회복 → 보호막 15% (4초) · 다섯이면 축복 (+5% · 5초 · 10칸) · 홀 평타 8칸 · 홀 흡혈 없음
        check(pr.trait().max() == 5 && near(pr.trait().def().num("grace"), 0.015) && near(pr.trait().def().num("graceBasic"), 0.01) && pr.trait().def().num("graceCd") == 10
                && pr.trait().def().num("graceRange") == 10 && near(pr.trait().def().num("overCap"), 0.15) && pr.trait().def().num("overFor") == 80
                && near(pr.trait().def().num("bless"), 0.05) && pr.trait().def().num("blessFor") == 100 && pr.trait().def().num("bolt") == 8
                && pr.trait().def().num("scepterSteal") == 0 && !pr.trait().def().has("per") && pr.role().startsWith("배틀 힐러"), "신앙 · 은총 · 축복 · 홀 평타 8칸");
        check(gu.trait().max() == 100 && near(gu.trait().def().num("rate"), 0.3) && near(gu.trait().def().num("cap"), 0.5), "반격 30% · 최대 체력 50% 까지");
        check(near(gu.skill(1).num("share", 0), 0.4) && near(gu.skill(1).num("cut", 0), 0.3) && near(gu.skill(4).num("guard", 0), 0.35)
                && near(gu.skill(3).num("front", 0), 1) && near(gu.skill(3).num("side", 0), 0.6), "수호 돌입 40% (−30%) · 성채 −35% · 철옹성 100% · 60%");
        // 2026-12-05 스탯 역할 2판: 탱커 (수호기사) = 체력 계수 1.5%, 힐러 (사제) = 마력 계수 2% — 반전 2차 (타이런트 · 다크 나이트 · 워록) 는 힘 계수.
        // 2026-12-25 팔라딘 (브루저) · 썬더로드는 힘 계수 (전사와 같음)
        Map<String, Double> pa40 = Map.of("str", 89.0, "vit", 36.0, "lvmax", 40.0), pr40 = Map.of("int", 89.0, "vit", 36.0, "lvmax", 40.0),
                gu40 = Map.of("vit", 125.0, "lvmax", 40.0);
        check(near(rawPower(pa, pa40), 12 * (1 + 89 * 0.015)) && near(rawPower(pa, Map.of("vit", 89.0, "lvmax", 40.0)), 12) && near(rawPower(pr, pr40), 12 * (1 + 89 * 0.02))
                && near(rawPower(gu, gu40), 12 * (1 + 125 * 0.015)), "paladin (힘) · priest (마력) · guardian (체력) P");
        check(StatRoles.coefStat(Jobs.job("darkknight")).equals("str") && StatRoles.coefStat(Jobs.job("yggwarden")).equals("vit")
                && StatRoles.coefStat(Jobs.job("tyrant")).equals("str") && StatRoles.coefStat(Jobs.job("thunderlord")).equals("str")
                && StatRoles.coefStat(Jobs.job("paladin")).equals("str")
                && StatRoles.coefStat(Jobs.job("warlock")).equals("int") && StatRoles.coefStat(Jobs.job("saint")).equals("int"),
                "invert 2nd jobs → 힘 계수 (2026-12-23 워록은 마력 — 사용자 \"워록을 마력기반 직업으로 변경하고 치명타가 안터지게\")");
        // 특성 수치
        check(wa.trait().max() == 100 && near(wa.trait().def().num("halfBonus"), 0.1) && near(wa.trait().def().num("fullBonus"), 0.2), "분노 0 ~ 100 · +10% · +20%");
        check(mg.trait().max() == 3 && near(mg.trait().def().num("perChain"), 0.12) && mg.trait().def().num("window") == 80, "주문 연쇄 3 · 12% · 4초");
        check(ar.trait().max() == 5 && ar.trait().def().num("life") == 160 && ar.trait().def().num("burstDelay") >= 10 && ar.trait().def().num("radius") == 2, "환영 화살 5 · 8초 · 0.5초 · 2칸");
        check(near(rawPower(mg, Map.of("int", 125.0, "lvmax", 40.0)), 42) && near(rawPower(ar, Map.of("str", 125.0, "lvmax", 40.0)), 12 * (1 + 125 * 0.015))
                && near(rawPower(mg, Map.of("str", 125.0, "lvmax", 40.0)), 12), "mage (마력 2%) · archer (힘 1.5%) P");

        // 칸 해금 레벨: 10 · 15 · 20 · 30 · 40
        int[] unlock = {10, 15, 20, 30, 40};
        for (int i = 0; i < Jobs.SLOTS; i++) {
            check(Jobs.unlockLevel(i) == unlock[i], "unlock " + i);
            check(Jobs.unlocked(i, unlock[i]) && !Jobs.unlocked(i, unlock[i] - 1), "unlocked at " + unlock[i]);
        }
        check(Jobs.unlockLevel(5) == Integer.MAX_VALUE && Jobs.slotRole(4).equals("궁극기"), "slot range · role");
        check(Jobs.changeLevel() == 10 && Jobs.changeSilver() == 300, "change level 10 · 300 silver");

        // 위력 P: 40렙 의도한 빌드 = 12 × 3.5 = 42 (모든 직업), 10렙 힘 30 = 6 × 1.6
        check(near(rawPower(sw, Map.of("str", 125.0, "lvmax", 40.0)), 12 * (1 + 125 * 0.015)), "swordsman P (힘 1.5%)");
        check(near(rawPower(sb, Map.of("int", 74.0, "str", 51.0, "lvmax", 40.0)), 12 * (1 + 74 * 0.02)), "spellblade (마력 직업) P = 마력만");
        check(near(rawPower(Jobs.job("warrior"), Map.of("str", 89.0, "vit", 36.0, "lvmax", 40.0)), 12 * (1 + 89 * 0.015)), "warrior P (힘만 — 체력은 최대 체력)");
        check(near(rawPower(sw, Map.of("str", 30.0, "dex", 99.0, "lvmax", 10.0)), 6 * (1 + 30 * 0.015)), "swordsman lv10 P (dex not counted)");
        check(near(Jobs.applied(sb, Map.of("int", 74.0, "str", 51.0, "dex", 10.0)), 125), "applied = int + str");

        // 지속 보정 (룬과 같은 단계): 연참 t 12 → +5% · 라그나로크 t 50 → +10% · 룬 검무 장판 → +10% · 나머지 한방
        check("short".equals(Jobs.spreadKind(sw.skill(0))) && near(Jobs.spreadMult(sw.skill(0)), 1.05), "연참 short");
        check(Jobs.spreadKind(sw.skill(1)) == null && Jobs.spreadKind(sw.skill(2)) == null && Jobs.spreadKind(sw.skill(3)) == null, "섬보 · 원월참 · 명경지수 instant");
        check("long".equals(Jobs.spreadKind(sw.skill(4))) && near(Jobs.spreadMult(sw.skill(4)), 1.1), "라그나로크 long");
        check(Jobs.spreadKind(sb.skill(0)) == null && Jobs.spreadKind(sb.skill(1)) == null, "비전 참격 · 마력 도약 instant");
        check("zone".equals(Jobs.spreadKind(sb.skill(2))) && near(Jobs.spreadMult(sb.skill(2)), 1.1), "룬 검무 zone");
        check("long".equals(Jobs.spreadKind(sb.skill(4))), "비전 거검 long");
        // 0.50.0 피해 배율 = (1 − 유틸) × 시간 보정 (선딜 · 첫 피해부터의 지속) × 직업 맞춤 (직업의 초당 피해 그대로)
        check(near(Jobs.totalDamage(sw.skill(0), 42), 42 * 5 * Jobs.damageScale(sw.skill(0))) && near(Jobs.totalDamage(sb.skill(4), 42), 42 * 68 * Jobs.damageScale(sb.skill(4))),
                "total damage = P × 배율 × 피해 배율");
        jobScale(sw, sb, pa, pr, gu);

        // 마검사 「마력 검술」: 칼의 힘 요구 = 힘 + 마력 (40렙 초월 칼 110 ≤ 125), 칼 평타 배율 = 1 + (힘 + 마력 × 0.5) × 2% = 2.76 (검사 3.5 의 79%)
        Map<String, Double> s64 = Map.of("int", 74.0, "str", 51.0, "lvmax", 40.0);
        Weapon sword40 = Weapons.weaponFrom("sword", 40, "transcend");
        check(sword40.req() == 110, "40렙 초월 칼 요구 힘 110 " + sword40.req());
        // 2026-12-05 스탯 역할 2판: 요구 스탯 없음 (CONFIG.REQUIREMENT_ENABLED false) — 누구나 레벨만 맞으면 씀
        check(Weapons.weaponLack(sword40, 40, s64).isEmpty() && Weapons.weaponLack(sword40, 40, Map.of()).isEmpty() && !Weapons.weaponLack(sword40, 39, Map.of()).isEmpty(),
                "no stat requirement · level only");
        check(Weapons.weaponLack(sword40, 40, Jobs.reqStats(sb, "sword", s64)).isEmpty(), "magic sword: str + int fills the sword requirement");
        check(Jobs.reqStats(sw, "sword", s64) == s64 && Jobs.reqStats(sb, "greatsword", s64) == s64, "only spellblade · only swords");
        double m = Combat.statMultiplier(Jobs.damageStats(sb, "sword", s64), sword40);
        double base = Combat.statMultiplier(Map.of("str", 125.0), sword40);
        // 2026-12-05 스탯 역할 2판: 직업 없이 든 칼 = 힘 1.5% (마검사의 칼은 직업 계수 마력 — Combat.statMultiplier(s, w, 마검사) = 1 + 마력 × 2%)
        check(near(m, 1 + 88 * 0.015) && near(base, 1 + 125 * 0.015), "magic sword multiplier " + m + " (swordsman " + base + ")");
        check(near(Combat.statMultiplier(s64, sword40, sb), 1 + 74 * 0.02) && near(Combat.statMultiplier(s64, sword40, sw), 1 + 51 * 0.015),
                "job weapon → job coefficient (spellblade int · swordsman str)");

        // 마검 (티르빙 포함) 힘 계수 2% → 1% (rules_more.json TYPES.greatsword): 6:4 → 1 + 74 × 2% + 51 × 1% = 2.99 (85%)
        Weapon tyr = Weapons.weaponFrom("greatsword", 40, "transcend");
        double mt = Combat.statMultiplier(Jobs.damageStats(sb, "greatsword", s64), tyr);
        // 2026-12-05 스탯 역할: 마검은 직업 없이 마력 (힘 계수 없음) 1 + 74 × 2% = 2.48
        check(near(mt, 2.48), "tyrfing multiplier " + mt);
        check(tyr.reqs().size() == 2 && tyr.reqs().get(0).value() == 74 && tyr.reqs().get(1).value() == 36, "tyrfing requirement unchanged " + tyr.reqs());

        // 글자
        // 2026-11-17 트리니티 엣지 5초 (기준 6초 — 피해 × 5/6: 5.84 → 4.87)
        check(Jobs.skillLine(sw.skill(0)).equals("트리니티 엣지 · 5초 · 배율 4.87") && Jobs.skillLine(sw.skill(3)).equals("미러 블레이드 · 29.5초"), "skill line " + Jobs.skillLine(sw.skill(0)) + " · " + Jobs.skillLine(sw.skill(3)));
        check(Jobs.hex(new double[] {1, 0.5, 0}).equals("#ff8000") && Jobs.rgb(new double[] {0, 0, 1}) == 0xff, "color text");

        upgrade();
        advance();
        jobLeech();

        System.out.println("JobsTest: " + ok + " ok, " + BAD.size() + " failed");
        for (String b : BAD) System.out.println("  FAIL " + b);
        if (!BAD.isEmpty()) System.exit(1);
    }

    /**
     * 2026-12-26 직업 흡혈 한 길 (사용자 "일반 모피흡 있는 애들 모피흡 비중을 맞추자 이거 너무 피흡이 잘됨 특히 워록" · "모피흡 비중을 낮춰" — rules_more JOB_LEECH ·
     * fabric JobLeech): 준 피해에 비례하는 직업 흡혈은 모두 같은 비율 (5%) · 1초에 최대 체력 3% 까지 (모든 직업 흡혈 합), 늘 켜진 특성 흡혈은 제 상한 (블러드 나이트 1% ·
     * 사신 줄기 혼 하나당 0.1%). 설명 글에 상한이 있음
     */
    static void jobLeech() {
        double cap = Rules.get().obj("JOB_LEECH").num("cap");
        check(near(cap, 0.03), "JOB_LEECH cap 3% " + cap);
        String capText = "1초에 최대 체력 3% 까지";
        Jobs.Skill crusade = Jobs.job("paladin").skill(3), chain = Jobs.job("warlock").skill(3), revel = Jobs.job("warlock").skill(4);
        Jobs.Skill armor = Jobs.job("darkknight").skill(3), grip = Jobs.job("tyrant").skill(2);
        check(crusade.id().equals("paladin_oath") && chain.id().equals("warlock_chain") && revel.id().equals("warlock_ult") && armor.id().equals("darkknight_frenzy")
                && grip.id().equals("tyrant_grip"), "lifesteal skills (2026-12-27 사제 홀리 스티그마는 배틀 프레이어로 바뀜 — 흡혈 없음)");
        // 모든 피해 흡혈 · 빨아들임은 같은 비율 (맞춤 — 룬 버서커 · 홀 평타 흡혈의 5% 와 같음)
        double[] rates = {crusade.num("steal", 0), chain.num("drain", 0), revel.num("steal", 0), armor.num("steal", 0), grip.num("leech", 0)};
        for (double r : rates) check(near(r, 0.05), "job lifesteal rate 5% " + java.util.Arrays.toString(rates));
        for (Jobs.Skill k : List.of(crusade, chain, revel, armor, grip)) check(k.desc().contains(capText) && !k.desc().contains("10% 흡혈")
                && !k.desc().contains("12% 흡혈") && !k.desc().contains("30%"), k.id() + " desc names the cap: " + k.desc());
        for (Jobs.Skill k : List.of(crusade, chain, revel, armor, grip)) check(k.desc().contains("5% 흡혈") || k.desc().contains("5% 를 빨아들여") || k.desc().contains("5% 회복"),
                k.id() + " desc names 5%: " + k.desc());
        // 늘 켜진 특성 흡혈: 블러드 나이트 2% (직업 스킬이 맞는 초에만 — 피의 갈증 · 광란 배수를 같이 받음) · 사신 줄기 혼 하나당 0.1% (흡혈 비율과 같은 수)
        Jobs.Job bk = Jobs.job("bloodknight");
        check(near(bk.trait().def().numOr("leechCap", 0), 0.02) && bk.trait().desc().contains("직업 스킬 피해의 5% 흡혈 (1초에 최대 체력 2% 까지)")
                && bk.trait().def().numOr("leechCap", 0) < cap, "bloodknight 5% · 2%/s: " + bk.trait().desc());
        // 워록: 홀 평타 흡혈 없음 (흡혈은 블러드 체인 · 피의 창세록만 — 2026-12-26 "특히 워록")
        Jobs.Job wk = Jobs.job("warlock");
        check(wk.trait().def().numOr("scepterSteal", 1) == 0 && wk.trait().desc().contains("홀 평타 없음") && wk.trait().desc().contains("홀 흡혈도 없음"),
                "warlock: no scepter basic · no scepter lifesteal (2026-12-27)");
        check(Jobs.job("priest").trait().def().numOr("scepterSteal", 1) == 0 && Jobs.job("saint").trait().def().numOr("scepterSteal", 1) == 0,
                "priest · saint: no scepter lifesteal (2026-12-27 — 홀 평타는 은총으로 아군을 살림)");
        for (String id : List.of("reaper", "soulreaper")) {
            Jobs.Job r = Jobs.job(id);
            check(near(r.trait().def().numOr("leechCapPer", 0), r.trait().def().numOr("leechPer", -1)) && r.trait().desc().contains("1초에 최대 체력 0.1% 까지"),
                    id + " soul leech cap 0.1% per soul");
        }
        // 그 밖의 흡혈 키가 남아 있지 않음 (새 흡혈 스킬은 JobLeech 를 거치고 여기에 더함)
        for (Jobs.Job j : Jobs.all()) for (Jobs.Skill k : j.skills()) {
            boolean listed = k == crusade || k == chain || k == revel || k == armor || k == grip;
            if (!listed && k.def().has("steal") && !j.id().equals("tyrant")) check(false, "unlisted steal key " + k.id());
        }
    }

    /**
     * 직업 초당 피해 (피해 스킬의 배율 합 × 피해 배율 ÷ 재사용 대기 — 범위 보정 · 2026-11-07 원소 배율 (원소 스킬 −5%) 은 직업 맞춤 밖이라 뺌). 2026-11-17 받는 피해 증가를
     * 뺀 몫 (dpsAdj) 도 빼고 셈 — 1차 × 1.2 같은 직업 사이 비는 보정 앞의 값
     */
    static double dps(Jobs.Job j) {
        double sum = 0;
        for (Jobs.Skill k : j.skills())
            if (k.total() > 0 && k.cd() > 0 && !Jobs.stanceBudget(k)) sum += k.total() * Jobs.damageScale(k) / Jobs.areaMult(k) / Jobs.elementMult(k) / k.cd();
        return sum / Jobs.dpsAdj(j);
    }

    /**
     * 2026-12-23 워록 리메이크 — 사용자가 바꾼 스킬 차례 ("스킬 1이 스킬 3으로 바꾸자 그리고 스킬 3을 스킬2로 바꾸고"): 0번 칸 생귄 레인 (10초 지속 · 쿨 12) · 2번 칸 블러드
     * 윙 (태세 · 쿨 30) 은 칸의 기준 쿨 (6 · 15) 의 0.6 ~ 1.4 배 밖 — 쿨 비례 (paceMult = 쿨 ÷ 기준) 는 그대로 맞아야 함
     */
    static boolean wkOrder(Jobs.Job a, Jobs.Skill k, double base) {
        if (!a.id().equals("warlock") || (k.slot() != 0 && k.slot() != 2)) return false;
        double pace = k.total() > 0 ? k.cd() / base : 1;
        return near(Jobs.baseCd(k), base) && near(Jobs.paceMult(k), pace);
    }

    /**
     * 2026-11-17 칸의 쿨 (사용자 "직업들 쿨도 줄이거나 늘려도 됨 대신 그만큼 딜 좀 높여줘야 함"): 이동 · 방어 (1) · 태세 (3) 는 기준 그대로, 연계기 · 광역 · 궁극기는
     * 기준의 0.6 ~ 1.4 배 — 기준 쿨 (slotCd) · 재사용 비례 (피해 스킬 = 쿨 ÷ 기준) 가 맞는지
     */
    static boolean paceOk(Jobs.Skill k, double base) {
        boolean cd = k.slot() == 1 ? k.cd() == base : k.slot() == 3 ? stanceOk(k, base) : k.cd() >= base * 0.6 - 1e-9 && k.cd() <= base * 1.4 + 1e-9;
        double pace = k.total() > 0 ? k.cd() / base : 1;
        return cd && near(Jobs.baseCd(k), base) && near(Jobs.paceMult(k), pace);
    }

    /**
     * 2026-11-17 딜타임 (사용자 "직업마다 다른 주기" · "버프 같은 스킬도 쿨 살짝 다르게 해서 딜레이 만들기"): 숨기지 않은 직업의 태세 칸 = 궁극기 ÷ 2 (태세 버프는 + 2초 —
     * 궁극기와 어긋남), 숨긴 직업은 기준 그대로
     */
    static double stanceCd(Jobs.Skill k, double base) {
        Jobs.Job j = Jobs.jobOf(k);
        if (j == null || Jobs.hidden(j.id())) return base;
        return j.skill(4).cd() / 2 + (k.total() > 0 ? 0 : 2);
    }

    /** 2026-12-25 보였다가 숨긴 직업 (수호기사 · 이그드라실 워든 — 팔라딘으로 바꿈) 은 보일 때의 쿨 (궁극기 ÷ 2 + 2초) 도 됨 */
    static boolean stanceOk(Jobs.Skill k, double base) {
        Jobs.Job j = Jobs.jobOf(k);
        if (near(k.cd(), stanceCd(k, base))) return true;
        return j != null && Jobs.hidden(j.id()) && near(k.cd(), j.skill(4).cd() / 2 + (k.total() > 0 ? 0 : 2));
    }

    /**
     * 0.51.0 2차 전직 (jobs.json advance — claude/job-advance.md): 검사 · 전사의 각성 · 반전 — 모양 · 이름 · 칸 · 강화 열쇠 · 세기 (1차 × 1.2) · 무적 시간 띄움 ·
     * 시각 (직업표 차례 — 사용자 "다음 그냥 직업표에 있는 순서대로 하자")
     */
    static void advance() {
        Jobs.Job sw = Jobs.job("swordsman");
        Jobs.Job sm = Jobs.job("swordmaster");
        Jobs.Job bk = Jobs.job("bloodknight");
        Jobs.Job wa = Jobs.job("warrior");
        Jobs.Job wl = Jobs.job("giantslayer"); // 2026-11-28 전사 각성 자이언트 슬레이어 (워로드 자리)
        Jobs.Job fr = Jobs.job("frostraider");
        check(sm != null && bk != null && wl != null && fr != null && Jobs.allAdvanced().size() == 24 && Jobs.job("lycan") == null && Jobs.job("gladiator") == null,
                "advanced jobs " + Jobs.allAdvanced().size());
        if (sm == null || bk == null || wl == null || fr == null) return;
        check(Jobs.advanceLevel() == 50 && near(Jobs.switchSilver(), 600) && near(Jobs.advanceDps(), 1.2), "advance rules (50렙 · 은화 600 · ×1.2)");
        check(Jobs.advancedOf("swordsman").equals(List.of(sm, bk)) && Jobs.advancedOf("warrior").equals(List.of(wl, fr)) && Jobs.advancedOf("spellblade").size() == 2
                && Jobs.advancedOf("mage").size() == 2 && Jobs.advancedOf("spiritist").size() == 2 && Jobs.advancedOf("archer").size() == 2 && Jobs.advancedOf("assassin").size() == 2
                && Jobs.advancedOf("lancer").size() == 2 && Jobs.advancedOf("reaper").size() == 2 && Jobs.advancedOf("paladin").size() == 2
                && Jobs.advancedOf("priest").size() == 2 && Jobs.advancedOf("guardian").size() == 1 && Jobs.advancedOf("nope").isEmpty(),
                "advancedOf (각성 · 반전 순서 — 2026-12-25 다크 나이트가 팔라딘으로 옮겨 수호기사는 각성 하나)");
        check(Jobs.advance("warrior", "awaken") == wl && Jobs.advance("warrior", "invert") == fr && Jobs.baseOf(wl) == wa && Jobs.baseOf(fr) == wa, "warrior advance");
        check(wl.display().equals("자이언트 슬레이어") && fr.display().equals("프로스트 레이더") && "awaken".equals(wl.path()) && "invert".equals(fr.path()),
                "warrior display");
        check(Jobs.find("자이언트 슬레이어") == wl && Jobs.find("워로드") == null && Jobs.find("스타르카드") == null && Jobs.find("frostraider") == fr && Jobs.find("프로스트 레이더") == fr
                && Jobs.find("글래디에이터") == null, "find warrior advanced");
        check(Jobs.advance("swordsman", "awaken") == sm && Jobs.advance("swordsman", "invert") == bk && Jobs.advance("swordsman", "nope") == null
                && Jobs.advance(null, "awaken") == null, "advance(base, path)");
        check(Jobs.baseOf(sm) == sw && Jobs.baseOf(bk) == sw && Jobs.baseOf(sw) == sw && Jobs.baseOf(null) == null, "baseOf");
        check(sm.advanced() && bk.advanced() && !sw.advanced() && "awaken".equals(sm.path()) && "invert".equals(bk.path()) && "swordsman".equals(sm.base()), "base · path");
        check(sm.display().equals("소드마스터") && bk.display().equals("블러드 나이트") && sw.display().equals("검사"), "display 이명(직업명)");
        check(Jobs.pathName("awaken").equals("각성") && Jobs.pathName("invert").equals("반전") && Jobs.pathName("x").isEmpty() && Jobs.paths().equals(List.of("awaken", "invert")),
                "path names");
        check(!Jobs.order().contains("swordmaster") && Jobs.all().size() == 12 && !Jobs.all().contains(sm), "advanced jobs are not first jobs");
        check(Jobs.find("소드마스터") == sm && Jobs.find("swordmaster") == sm && Jobs.find("시구르드") == null && Jobs.find("bloodknight") == bk
                && Jobs.find("블러드 나이트") == bk, "find advanced");
        Set<String> ids = new HashSet<>();
        Set<String> names = new HashSet<>();
        for (Jobs.Job j : Jobs.all()) for (Jobs.Skill k : j.skills()) {
            ids.add(k.id());
            names.add(k.name());
        }
        double[] cds = {6, 12, 15, 30, 60};
        for (Jobs.Job a : Jobs.allAdvanced()) {
            Jobs.Job b = Jobs.baseOf(a);
            // 2026-12-25 다크 나이트는 수호기사에서 팔라딘으로 옮겨 온 반전 — 망치 · 크기도 팔라딘 그대로 (사용자 카드 "망치"). 썬더로드 · 타이런트는 사용자 설계를
            // 기다림 (1차 팔라딘이 새 스킬셋이라 강화 열쇠 수가 다름)
            boolean pending = a.id().equals("thunderlord") || a.id().equals("tyrant");
            check(b != null && a.weapons().equals(b.weapons()) && near(a.scale(), b.scale()) && a.stats().equals(b.stats()), a.id() + " inherits weapons · stats · scale");
            check(a.skills().size() == Jobs.SLOTS && a.trait() != null && !a.trait().desc().isEmpty() && a.ready() && a.display().equals(a.name()), a.id()
                    + " five skills · trait · job name only (no epithet)");
            check(a.color().length == 2 && a.color()[0].length == 3, a.id() + " two colors");
            for (int i = 0; i < Jobs.SLOTS; i++) {
                Jobs.Skill k = a.skill(i);
                check(k.slot() == i && (paceOk(k, cds[i]) || wkOrder(a, k, cds[i])) && k.id().startsWith(a.id() + "_") && !k.desc().isEmpty() && ids.add(k.id()), a.id()
                        + " skill " + i + " " + k.id());
                check(names.add(k.name()), a.id() + " skill name unique " + k.name());
                for (String u : Jobs.utils(k)) check(Rules.get().obj("RUNE_SPREAD").obj("utils").has(u), k.id() + " util " + u + " known");
                if (k.total() > 0) check(k.def().has("t") && (Jobs.areaKind(k) == null || List.of("single", "narrow").contains(Jobs.areaKind(k))), k.id() + " t · area");
                check(Jobs.upId(k.id()).equals(b.skill(i).id()), a.id() + " up id " + k.id() + " → " + Jobs.upId(k.id()));
                check(Jobs.jobOf(k) == a, "jobOf " + k.id());
                // 4번 칸 (태세) 은 강화 스킬 · 태세 칸 몫 피해 스킬 (budget stance) 이 섞임 — 0.51.0 사용자 "딜링기도 괜찮고 버프기도 괜찮고"
                // 2026-11-06 워록은 역할이 바뀐 반전 (힐러 → 원거리 딜러 — 재설계안 2판 기준 5: 새 역할의 목표) 이라 사제의 회복 · 보호막 칸에도 피해
                check((k.total() > 0) == (b.skill(i).total() > 0) || i == 3 || a.id().equals("warlock"), a.id() + " slot " + i + " same role (damage · stance)");
                check(Jobs.upKeys(k).size() == Jobs.upKeys(b.skill(i)).size() || i == 3 || pending, a.id() + " slot " + i + " up keys");
            }
            double r = dps(a) / dps(b);
            check(near(r, Jobs.advanceDps(a), 0.005), a.id() + " dps ×" + r + " (1차 × " + Jobs.advanceDps(a) + " — 피에로 · 엑시큐셔너 1.0)");
        }
        check(Jobs.upId("swordsman_flurry").equals("swordsman_flurry") && Jobs.upId(null) == null, "upId keeps first-job ids");
        // 2026-12-27 게임에 보이는 설명 (직업의 서) 에 다른 게임 이름이 없음 — 설명 끝의 기획 메모 ("롤: …" · "롤에 없는 장치") 는 Jobs.playDesc 가 뗌
        List<Jobs.Job> every = new ArrayList<>(Jobs.all());
        every.addAll(Jobs.allAdvanced());
        for (Jobs.Job j : every) for (Jobs.Skill k : j.skills()) check(!k.desc().contains("롤:") && !k.desc().contains("롤에 없는") && !k.desc().isBlank(), "no design note in desc " + k.id());
        check(Jobs.playDesc("벰 (2.85). 롤: 르블랑 W").equals("벰 (2.85).") && Jobs.playDesc("회복. 롤에 없는 장치").equals("회복.")
                && Jobs.playDesc("트롤 부락: 벰").equals("트롤 부락: 벰") && Jobs.playDesc(null).isEmpty(), "playDesc");
        // 0.51.0 재설계안 2판 (claude/job-advance-redo.md) — 부분 합 = 배율 합: 칼집 섬광 · 받아넘기기는 한 번에 넣고 숫자만 여러 줄, 불의 울타리 가로지르기 다섯,
        // 스타폴 블레이드 혜성 여섯 + 마지막 낙하 / 핏빛 대검 세 번, 피의 사슬 박음 + 끌어당김, 블러드 문 빨아들임 + 초승달 검기 + 피의 기둥
        // (사용자 "검사 궁 2개 다른걸로 바꾸자 멋이 안난다")
        check(near(sm.skill(0).total(), 5) && sm.skill(0).num("lines", 0) >= 2 && near(sm.skill(1).total(), 3) && near(sm.skill(2).total(), 9)
                && "swordmaster_echo".equals(sm.skill(2).id()) && sm.skill(2).num("lines", 0) >= 2
                && near(sm.skill(4).num("beam", 0) + sm.skill(4).num("after", 0), 40) && sm.skill(4).name().equals("엑스칼리버"),
                "swordmaster totals 5 · 3 · 9 (블레이드 에코 — 한 번에) · 40 (엑스칼리버 28 + 12)");
        check(near(sum(bk.skill(0), "casts"), 5) && near(bk.skill(1).total(), 3) && near(bk.skill(2).num("bind", 0) + bk.skill(2).num("pull", 0), 9)
                && near(bk.skill(4).num("drain", 0) + bk.skill(4).num("crescent", 0) + bk.skill(4).num("pillar", 0), 40), "bloodknight totals 5 · 3 · 9 · 40 (8 + 20 + 12)");
        // 같은 적을 여러 번 치는 것은 10틱 넘게 (다시 누르는 단계는 gap — 다시 누를 수 있는 가장 이른 틱 · JobRecast)
        List<Double> cleaveAt = bk.skill(0).def().numbersOrNull("hitAt");
        check(cleaveAt != null && cleaveAt.size() == 3 && bk.skill(0).num("gap", 0) + cleaveAt.get(1) - cleaveAt.get(0) >= 10
                && bk.skill(0).num("gap", 0) + cleaveAt.get(2) - cleaveAt.get(1) >= 10 && bk.skill(0).num("window", 0) > bk.skill(0).num("gap", 0), "핏빛 대검 다시 누름 간격");
        // 엑스칼리버 (2026-11-07 3판): 검격 → 빛의 검 10틱 넘게 / 블러드 문: 빨아들임 → 검기 → 기둥 10틱 넘게 (기둥은 검기만큼 빨리 번짐 — 간격이 줄지 않음)
        Jobs.Skill sf = sm.skill(4);
        check(sf.num("afterAt", 0) - sf.num("hitAt", 0) >= 10 && sf.num("hitAt", 0) > sf.num("swingAt", 0), "엑스칼리버 간격");
        Jobs.Skill bm = bk.skill(4);
        check(bm.num("slamAt", 0) - bm.num("drainAt", 0) >= 10 && bm.num("pillarAt", 0) - bm.num("slamAt", 0) >= 10 && bm.num("pillarSpeed", 0) * 20 >= bm.num("speed", 0),
                "블러드 문 간격");
        check(bk.skill(2).num("delay", 0) >= 10, "bloodknight i-frame spacing (블레이드 에코는 한 번에)");
        // 마지막 피해 틱 = t (RpgJobTimingTests 와 같은 값 — 다시 누르는 스킬은 12틱마다 다시 누름)
        check(near(sm.skill(0).num("sheath", 0), sm.skill(0).num("t", 0)) && near(sm.skill(1).num("window", 0), sm.skill(1).num("t", 0)), "칼집 섬광 t 6 · 받아넘기기 t 10");
        check(near(sm.skill(2).num("sheath", 0), sm.skill(2).num("t", 0)) && near(sm.skill(2).num("sheath", 0), sm.skill(2).num("w", 0)), "블레이드 에코 w · t 26 (칼집에 넣는 틱)");
        check(near(24 + cleaveAt.get(2), bk.skill(0).num("t", 0)) && near(bk.skill(1).num("leap", 0), bk.skill(1).num("t", 0)), "핏빛 대검 t 31 · 피의 돌진 t 6");
        check(near(bk.skill(2).num("first", 0) + bk.skill(2).num("delay", 0) + 2, bk.skill(2).num("t", 0)), "피의 사슬 t 36");
        check(near(sf.num("afterAt", 0), sf.num("t", 0)) && near(sf.num("hitAt", 0), sf.num("w", 0)), "엑스칼리버 w 26 · t 37 (검격의 무적 시간 10틱이 끝난 다음 틱)");
        // 블러드 문: 앞 2.5칸 과녁 — 1칸 앞에 내려앉아 0.8칸 앞에서 검기 · 기둥 시작 → 과녁까지 0.7칸 = 1틱
        check(near(bm.num("drainAt", 0), bm.num("w", 0)) && near(bm.num("pillarAt", 0) + 1, bm.num("t", 0)), "블러드 문 w 10 · t 42");
        // 특성
        check(sm.trait().name().equals("투지") && sm.trait().max() == 8 && near(sm.trait().def().numOr("crit", 0), 0.3), "투지 최대 8 · 치명 +30%");
        // 2026-12-23 사용자 "블러드 나이트도 … 애도 소모하는 hp 늘리자" · 고름 "프렌지 50% · 스킬마다 10%": 현재 체력 10% (예전 최대 체력 4%) · 바닥 20% · 프렌지 50%
        check(bk.trait().name().equals("피의 갈증") && bk.trait().max() == 5 && near(bk.trait().def().numOr("cost", 0), 0.1) && near(bk.trait().def().numOr("floor", 0), 0.2)
                && near(bk.trait().def().numOr("leech", 0), 0.05) && near(bk.trait().def().numOr("leechCap", 0), 0.02) && !bk.trait().def().has("costMin")
                && near(bk.trait().def().numOr("thirstAt", 0), 0.3) && bk.trait().def().numOr("thirstSpeed", 0) > 0 && bk.trait().def().numOr("leechMax", 0) > 0
                && near(bk.skill(3).num("cost", 0), 0.5) && bk.skill(3).id().equals("bloodknight_frenzy"),
                "피의 갈증 현재 체력 10% · 바닥 20% · 프렌지 50% · 흡혈 5% (1초에 최대 체력 2% 까지 — 2026-12-26) · 체력 30% 에서 가장 목마름");
        check(Jobs.skillLine(sm.skill(0)).startsWith("라이트닝 드로우 · 4초 · 배율 ") && Jobs.skillLine(bk.skill(3)).equals("새비지 프렌지 · 32초"), "skill line " + Jobs.skillLine(sm.skill(0)) + " · " + Jobs.skillLine(bk.skill(3)));
        warriorAdvance(wa, wl, fr);
        spellbladeAdvance(Jobs.job("spellblade"), Jobs.job("arcaneblade"), Jobs.job("elementalblade"));
        mageAdvance(Jobs.job("mage"), Jobs.job("arcmage"), Jobs.job("necromancer"));
        spiritistAdvance(Jobs.job("spiritist"), Jobs.job("elementalist"), Jobs.job("spiritbrawler")); // 2027-01-02 정령술사 줄
        archerAdvance(Jobs.job("archer"), Jobs.job("arsenalking"), Jobs.job("bladeranger")); // 2026-11-15 아스널 킹 · 블레이드 레인저 (옛 스나이퍼 · 배틀 아처 대신)
        assassinAdvance(Jobs.job("assassin"), Jobs.job("trickster"), Jobs.job("pierrot"));
        lancerAdvance(Jobs.job("lancer"), Jobs.job("stormlancer"), Jobs.job("dragoon"));
        reaperAdvance(Jobs.job("reaper"), Jobs.job("soulreaper"), Jobs.job("executioner"));
        paladinAdvance(Jobs.job("paladin"), Jobs.job("thunderlord"), Jobs.job("tyrant"));
        priestAdvance(Jobs.job("priest"), Jobs.job("saint"), Jobs.job("warlock"));
        guardianAdvance(Jobs.job("guardian"), Jobs.job("yggwarden"), Jobs.job("darkknight")); // 2026-11-28 이그드라실 워든 (피닉스 가드 자리)
    }

    /**
     * 0.51.0 수호기사 2차 — 2026-11-28 각성 이그드라실 워든 (피닉스 가드 자리 — 사용자 "전사 각성과 수호기사 각성을 추가할거임" · 고른 컨셉 "막을 때 뿌리가 내려
     * 밀려나지 않고 막은 피해 일부가 아군 회복") · 반전 다크 나이트. 부분 합 = 배율 합 (수호기사와 같은 4 · 2.4 · 7.2 · 32), 무적 시간 띄움 · t · w · 특성 (뿌리 내림 = 반격 +
     * 수액 / 탐식) · 유틸 · 범위
     */
    static void guardianAdvance(Jobs.Job gu, Jobs.Job yw, Jobs.Job dk) {
        check(yw != null && dk != null, "guardian advanced jobs");
        if (yw == null || dk == null) return;
        // 2026-12-25 수호기사를 숨기고 다크 나이트를 팔라딘의 반전으로 (사용자 카드 "각성 썬더로드 · 반전 다크 나이트")
        check(Jobs.advance("guardian", "awaken") == yw && Jobs.advance("guardian", "invert") == null && Jobs.baseOf(yw) == gu && Jobs.baseOf(dk) == Jobs.job("paladin")
                && Jobs.advancedOf("guardian").equals(List.of(yw)), "guardian advance");
        check(yw.display().equals("이그드라실 워든") && dk.display().equals("다크 나이트") && Jobs.find("이그드라실 워든") == yw && Jobs.find("다크 나이트") == dk
                && Jobs.find("darkknight") == dk && Jobs.find("yggwarden") == yw && Jobs.find("피닉스 가드") == null && Jobs.find("센티널") == null
                && Jobs.find("어벤저") == null && Jobs.find("sentinel") == null && Jobs.find("avenger") == null, "guardian display · find");
        List<String> ywIds = new ArrayList<>();
        List<String> dkIds = new ArrayList<>();
        for (Jobs.Skill k : yw.skills()) ywIds.add(k.id());
        for (Jobs.Skill k : dk.skills()) dkIds.add(k.id());
        check(ywIds.equals(List.of("yggwarden_grasp", "yggwarden_ram", "yggwarden_thorns", "yggwarden_bark", "yggwarden_ult"))
                && dkIds.equals(List.of("darkknight_crunch", "darkknight_lunge", "darkknight_feast", "darkknight_frenzy", "darkknight_ult")), "guardian advanced skill ids");
        for (int i : new int[] {0, 1, 2, 4}) check(near(yw.skill(i).total(), gu.skill(i).total()) && near(dk.skill(i).total(), gu.skill(i).total()), "guardian totals slot " + i);
        Jobs.Skill yg = yw.skill(0), yr = yw.skill(1), yt = yw.skill(2), yb = yw.skill(3), yu = yw.skill(4);
        Jobs.Skill dc = dk.skill(0), dl = dk.skill(1), df = dk.skill(2), dz = dk.skill(3), du = dk.skill(4);
        check(near(yg.num("grasp", 0), 4) && near(yr.num("ram", 0), 2.4) && near(yt.num("rise", 0) + yt.num("tear", 0), 7.2)
                && near(yu.num("rise", 0) + yu.num("fall", 0), 32), "yggwarden totals 4 · 2.4 · 7.2 (4.8 + 2.4) · 32 (8 + 24)");
        // 2026-12-26 다크 나이트 명계불 집행관 (사용자 "다크나이트 먼가 스킬셋이 너무 촌티나는데 재 설계하자" · 카드 명계불 집행관)
        check(near(dc.num("smash", 0) + dc.num("wisp", 0) * dc.num("wisps", 0), 4) && near(dl.num("slam", 0), 2.4)
                && near(df.num("grab", 0) * df.num("grabs", 0) + df.num("crush", 0), 7.2) && near(du.num("toll", 0) * du.num("tolls", 0) + du.num("chop", 0), 32),
                "darkknight totals 4 (1.6 + 0.8 × 3) · 2.4 · 7.2 (0.8 × 3 + 4.8) · 32 (2 × 3 + 26)");
        // 4번 칸: 바크 아머 · 언홀리 프렌지 강화 태세 (피해 칸 몫 아님)
        check(!Jobs.stanceBudget(yb) && yb.total() == 0 && near(yb.num("dur", 0), 160) && near(yb.cd(), 32) && near(yb.num("cut", 0), 0.25)
                && near(yb.num("thorn", 0), 0.4) && near(yb.num("every", 0), 10) && near(yb.num("sap", 0), 2) && Jobs.upKey(yb, "dur") != null
                && !Jobs.stanceBudget(dz) && dz.total() == 0 && near(dz.num("dur", 0), 200) && near(dz.cd(), 34.5),
                "바크 아머 8초 (쿨 32초 = 월드 트리 포트리스 60 ÷ 2 + 2 · −25% · 가시 × 0.4 · 수액 두 배) · 헬하임 아머 10초 태세 (쿨 34.5초 = 라스트 벨 65 ÷ 2 + 2)");
        // 초당 피해: 이그드라실 워든 = 1차 × 1.2 · 다크 나이트 = 수호기사 × 1.6 (2026-11-28 피의 대가 — claude/job-trait-balance.md). 2026-12-25 1차가 팔라딘이 되어
        // dps 1.6 × 수호기사 ÷ 팔라딘 = 1.14 (직업 스킬 피해 그대로 — 팔라딘 새 스킬셋 2.751)
        check(near(Jobs.advanceDps(yw), 1.2) && near(Jobs.advanceDps(dk), 1.14) && near(dps(yw) / dps(gu), 1.2, 0.005) && near(dps(dk) / dps(gu), 1.6, 0.005)
                && near(dps(dk) / dps(Jobs.job("paladin")), 1.14, 0.005), "yggwarden × 1.2 · darkknight = guardian × 1.6");
        // 같은 적을 여러 번 치는 것은 10틱 넘게 (쏜 바인드 솟음 → 조임 · 포트리스 솟음 → 가라앉음 · 크래시 내려찍기 → 혼불 · 그립 움켜쥠 셋 → 처형 · 종 셋 → 단두대)
        check(yt.num("tearAt", 0) - yt.num("riseAt", 0) >= 10 && yu.num("fallAt", 0) - yu.num("riseAt", 0) >= 10
                && dc.num("wispAt", 0) - dc.num("smashAt", 0) >= 10 && df.num("every", 0) >= 10
                && df.num("crushAt", 0) - df.num("grabAt", 0) - (df.num("grabs", 0) - 1) * df.num("every", 0) >= 10 && du.num("every", 0) >= 10
                && du.num("chopAt", 0) - du.num("tollAt", 0) - (du.num("tolls", 0) - 1) * du.num("every", 0) >= 10, "guardian advanced i-frame spacing");
        // 마지막 피해 틱 = t · 첫 피해 = w (RpgJobTimingTests 와 같은 값 — 오크 램은 2.5칸 앞 과녁에 2틱쯤 닿음 · 크런치는 12틱에 다시 누름)
        check(near(yg.num("graspAt", 0), yg.num("t", 0)) && near(yg.num("graspAt", 0), yg.num("w", 0)) && yg.num("slamAt", 0) < yg.num("graspAt", 0)
                && near(yr.num("t", 0), 4) && near(yr.num("w", 0), 4) && near(yt.num("tearAt", 0), yt.num("t", 0)) && near(yt.num("riseAt", 0), yt.num("w", 0))
                && near(yu.num("fallAt", 0), yu.num("t", 0)) && near(yu.num("riseAt", 0), yu.num("w", 0)) && near(yu.num("fallAt", 0) - yu.num("riseAt", 0), yu.num("dur", 0)),
                "yggwarden t 8 · 4 · 36 · 170 (w 8 · 4 · 10 · 10 — 요새 8초)");
        check(near(dc.num("smashAt", 0), dc.num("w", 0)) && near(dc.num("wispAt", 0), dc.num("t", 0)) && dc.num("wispFrom", 0) > dc.num("smashAt", 0)
                && near(dl.num("slamAt", 0), dl.num("t", 0)) && near(dl.num("slamAt", 0), dl.num("w", 0)) && dl.num("dashAt", 0) + dl.num("steps", 0) < dl.num("slamAt", 0)
                && near(df.num("crushAt", 0), df.num("t", 0)) && near(df.num("grabAt", 0), df.num("w", 0)) && df.num("leapAt", 0) + 6 <= df.num("crushAt", 0)
                && near(du.num("chopAt", 0), du.num("t", 0)) && near(du.num("tollAt", 0), du.num("w", 0)), "darkknight t 16 · 8 · 38 · 46 (w 4 · 8 · 6 · 10)");
        // 특성: 이그드라실 워든 = 수호기사의 반격 (쌓임 그대로) + 뿌리 내림 (막을 때 밀려나지 않음 · 막은 피해 25% → 가장 위험한 아군 회복), 다크 나이트 = 탐식
        for (String key : new String[] {"rate", "cap"}) check(near(yw.trait().def().numOr(key, -1), gu.trait().def().numOr(key, -2)), "반격 " + key + " = 1차");
        check(yw.trait().name().equals("뿌리 내림") && yw.trait().max() == gu.trait().max() && near(yw.trait().def().numOr("sap", 0), 0.25)
                && near(yw.trait().def().numOr("sapRadius", 0), 8), "뿌리 내림 (반격 + 수액 25% · 8칸)");
        check(dk.trait().name().equals("낙인") && dk.trait().max() == 3 && near(dk.trait().def().numOr("keep", 0), 160) && near(dk.trait().def().numOr("paid", 0), 2)
                && near(dk.trait().def().numOr("exec", 0), 0.08) && near(dz.num("flame", 0), 0.8) && near(dz.num("steal", 0), 0.05) && near(dz.num("brand", 0), 1)
                && near(dz.num("cost", 0), 0.5) && near(dc.num("cost", 0), 0.1) && near(df.num("cost", 0), 0.15) && near(du.num("execute", 0), 0.1)
                && near(du.num("executePer", 0), 0.05) && near(dk.trait().def().numOr("floor", 0), 0.2) && near(dk.trait().def().numOr("price", 0), 0.2)
                && near(dk.trait().def().numOr("priceCap", 0), 0.75) && dk.trait().desc().contains("+0.08%") && dk.trait().desc().contains("처형"),
                "낙인 (최대 3 · 8초 · 바친 스킬 +2 · 하나당 잃은 체력 1%마다 +0.08%) · 체력 소모 (지금 체력 — 2026-12-23 사용자 \"다크나이트도 체력 소모 비율을 이정도로 맞춰야 함\") "
                        + "헬하임 아머 50% · 크래시 10% · 그립 15% · 바닥 20% · 명계불 × 0.8 · 흡혈 5% (2026-12-26 — 전 12%) · 라스트 벨 처형 10% + 낙인 하나당 5% · 피의 대가 0.2 (잃은 체력 75% 까지 — 2026-12-19 7판, 전 0.4 · 90%)");
        // 유틸 · 범위 · 선딜
        check("narrow".equals(Jobs.areaKind(yg)) && "narrow".equals(Jobs.areaKind(yr)) && Jobs.areaKind(yt) == null && Jobs.areaKind(yu) == null
                && Jobs.utils(yg).equals(List.of("pull", "taunt")) && Jobs.utils(yr).equals(List.of("blink", "knock"))
                && Jobs.utils(yt).equals(List.of("root", "taunt")) && Jobs.utils(yu).equals(List.of("allyGuard", "healAlly", "knock")), "yggwarden utils · area");
        check("narrow".equals(Jobs.areaKind(dc)) && "single".equals(Jobs.areaKind(dl)) && Jobs.areaKind(df) == null && Jobs.areaKind(du) == null
                && Jobs.utils(dc).isEmpty() && Jobs.utils(dl).equals(List.of("blink", "root")) && Jobs.utils(df).equals(List.of("pull", "leap"))
                && Jobs.utils(du).equals(List.of("pull", "stun1")), "darkknight utils · area");
        check(Jobs.windupTicks(yg) == 8 && Jobs.windupTicks(yr) == 0 && Jobs.windupTicks(yt) == 10 && Jobs.windupTicks(yu) == 10 && Jobs.windupTicks(dc) == 0
                && Jobs.windupTicks(dl) == 8 && Jobs.windupTicks(df) == 6 && Jobs.windupTicks(du) == 10, "windups 8 · 0 (4틱은 선딜 아님) · 10 · 10 / 0 · 8 · 6 · 10");
        check(Jobs.skillLine(yg).startsWith("루트 그래스프 · 6초 · 배율 ") && Jobs.skillLine(yb).equals("바크 아머 · 32초") && Jobs.skillLine(dz).equals("헬하임 아머 · 34.5초"),
                "guardian advanced skill line " + Jobs.skillLine(yb) + " · " + Jobs.skillLine(dz));
        check(yw.color()[0][1] > 0.8 && yw.color()[0][0] < 0.5 && yw.color()[1][0] > 0.95 && dk.color()[0][2] > 0.95 && dk.color()[0][0] < 0.6 && dk.color()[1][2] < 0.2,
                "colors: yggwarden moss · blossom / darkknight ghostflame · navy");
        for (Jobs.Skill k : yw.skills()) check(!k.desc().contains("롤:"), "no LoL name in desc " + k.id());
        for (Jobs.Skill k : dk.skills()) check(!k.desc().contains("롤:"), "no LoL name in desc " + k.id());
    }

    /**
     * 0.51.0 성기사 2차 — 썬더로드 · 타이런트 (재설계안 2판 — 2026-11-06 사용자 "다음 작업": 썬더로드 새 스킬 다섯 · 타이런트는 아군에게 보호를 주는 광역 제어
     * 탱커를 뒤집어 적의 힘을 빼앗아 홀로 커지는 단일 브루저): 부분 합 = 배율 합 (성기사와 같은 5.5 · 3.3 · 9.9 · 44) · 무적 시간 띄움 · t · w · 특성 (심판 —
     * 갈래 벼락 · 아군 보호막 · 오라 −8% / 강탈 — 힘 하나당 +3% · −2% · 크기 +2% · 최대 10) · 초당 피해 (둘 다 × 1.2 — 타이런트는 역할이 바뀌나 강탈 덤을 셈해 그대로)
     */
    static void paladinAdvance(Jobs.Job pa, Jobs.Job tl, Jobs.Job ty) {
        check(tl != null && ty != null, "paladin advanced jobs");
        if (tl == null || ty == null) return;
        // 2026-12-25 반전은 다크 나이트 (수호기사에서 옮겨 옴 — 보이는 쪽), 타이런트는 숨긴 채 팔라딘 줄에 남음
        check(Jobs.advance("paladin", "awaken") == tl && Jobs.advance("paladin", "invert") == Jobs.job("darkknight") && Jobs.baseOf(tl) == pa && Jobs.baseOf(ty) == pa
                && Jobs.advancedOf("paladin").equals(List.of(tl, Jobs.job("darkknight"))) && Jobs.hidden("tyrant"), "paladin advance");
        check(tl.display().equals("썬더로드") && ty.display().equals("타이런트") && Jobs.find("썬더로드") == tl && Jobs.find("스루드") == null
                && Jobs.find("타이런트") == ty && Jobs.find("트림") == null && Jobs.find("tyrant") == ty, "paladin display · find");
        List<String> tlIds = new ArrayList<>();
        List<String> tyIds = new ArrayList<>();
        for (Jobs.Skill k : tl.skills()) tlIds.add(k.id());
        for (Jobs.Skill k : ty.skills()) tyIds.add(k.id());
        check(tlIds.equals(List.of("thunderlord_arc", "thunderlord_step", "thunderlord_spire", "thunderlord_head", "thunderlord_ult"))
                && tyIds.equals(List.of("tyrant_pillage", "tyrant_shackle", "tyrant_grip", "tyrant_colossus", "tyrant_ult")), "paladin advanced skill ids");
        for (int i : new int[] {0, 1, 2, 4}) check(near(tl.skill(i).total(), pa.skill(i).total()) && near(ty.skill(i).total(), pa.skill(i).total()), "paladin totals slot " + i);
        Jobs.Skill ta = tl.skill(0), ts = tl.skill(1), tp = tl.skill(2), th = tl.skill(3), tu = tl.skill(4);
        Jobs.Skill yp = ty.skill(0), ys = ty.skill(1), yg = ty.skill(2), yc = ty.skill(3), yu = ty.skill(4);
        check(near(ta.num("sweep", 0) + ta.num("fork", 0), 5.5) && near(ts.num("strike", 0), 3.3) && near(tp.num("pillar", 0) + tp.num("wave", 0), 9.9)
                && near(tu.num("chains", 0) + tu.num("dawn", 0) + tu.num("shatter", 0), 44), "thunderlord totals 5.5 (2.5 + 3) · 3.3 · 9.9 (6.6 + 3.3) · 44 (8 + 12 + 24)");
        check(near(yp.num("smash", 0), 5.5) && near(ys.num("slam", 0), 3.3) && near(yg.num("squeeze", 0) * yg.num("squeezes", 0) + yg.num("slam", 0), 9.9)
                && near(yu.num("drain", 0) * yu.num("drains", 0) + yu.num("slam", 0), 44), "tyrant totals 5.5 · 3.3 · 9.9 (1.65 × 3 + 4.95) · 44 (4 × 3 + 32)");
        // 4번 칸: 썬더헤드 · 콜로서스 둘 다 강화 태세 (피해 없음 · 10초 — 성기사 수호의 맹세와 같은 칸)
        check(!Jobs.stanceBudget(th) && th.total() == 0 && near(th.num("dur", 0), 200) && !Jobs.stanceBudget(yc) && yc.total() == 0 && near(yc.num("dur", 0), 200),
                "썬더헤드 · 콜로서스 10초 태세");
        // 초당 피해: 둘 다 1차 × 1.2 (타이런트 — 브루저 목표 1.08 ÷ 탱커 0.92 × 1.2 ≈ 1.41 에서 강탈 덤 평균 +18% 쯤을 뺌)
        check(near(Jobs.advanceDps(tl), 1.2) && near(Jobs.advanceDps(ty), 1.2) && near(dps(tl) / dps(pa), 1.2, 0.005) && near(dps(ty) / dps(pa), 1.2, 0.005),
                "thunderlord · tyrant × 1.2");
        // 같은 적을 여러 번 치는 것은 10틱 넘게
        check(ta.num("forkAt", 0) - ta.num("swingAt", 0) >= 10 && tp.num("waveAt", 0) - tp.num("strikeAt", 0) >= 10 && tu.num("dawnAt", 0) - tu.num("chainAt", 0) >= 10
                && tu.num("shatterAt", 0) - tu.num("dawnAt", 0) >= 10 && yg.num("every", 0) >= 10 && yg.num("slamAt", 0) - yg.num("first", 0)
                - (yg.num("squeezes", 0) - 1) * yg.num("every", 0) >= 10 && yu.num("every", 0) >= 10 && yu.num("slamAt", 0) - yu.num("first", 0)
                - (yu.num("drains", 0) - 1) * yu.num("every", 0) >= 10, "paladin advanced i-frame spacing");
        // 마지막 피해 틱 = t · 첫 피해 = w (RpgJobTimingTests 와 같은 값)
        check(near(ta.num("forkAt", 0), ta.num("t", 0)) && near(ta.num("swingAt", 0), ta.num("w", 0)) && near(ts.num("vanish", 0), ts.num("t", 0))
                && near(ts.num("vanish", 0), ts.num("w", 0)) && near(tp.num("waveAt", 0), tp.num("t", 0)) && near(tp.num("strikeAt", 0), tp.num("w", 0))
                && near(tu.num("shatterAt", 0), tu.num("t", 0)) && near(tu.num("chainAt", 0), tu.num("w", 0)), "thunderlord t 16 · 6 · 26 · 46 (w 6 · 6 · 16 · 10)");
        check(near(yp.num("smashAt", 0), yp.num("t", 0)) && near(yp.num("smashAt", 0), yp.num("w", 0)) && near(ys.num("slamAt", 0), ys.num("t", 0))
                && near(ys.num("slamAt", 0), ys.num("w", 0)) && near(yg.num("slamAt", 0), yg.num("t", 0)) && near(yg.num("first", 0), yg.num("w", 0))
                && near(yu.num("slamAt", 0), yu.num("t", 0)) && near(yu.num("first", 0), yu.num("w", 0)), "tyrant t 8 · 10 · 40 · 44 (w 8 · 10 · 10 · 10)");
        // 특성: 썬더로드 = 성기사의 심판 (같은 이름 · 쌓임) + 갈래 벼락 · 아군 보호막 · 오라 −8%, 타이런트 = 강탈. 2026-12-25 팔라딘의 심판은 브루저로 (낙뢰 · 심판의 힘)
        // — 썬더로드는 사용자 설계를 기다리며 예전 심판 (기절 1초 · 보스 받는 피해 · 오라) 그대로: 쌓임 (최대 · 10초) 만 같음
        for (String key : new String[] {"max", "judgeFor"}) {
            check(near(tl.trait().def().numOr(key, -1), pa.trait().def().numOr(key, -2)) || key.equals("max") && tl.trait().max() == pa.trait().max(), "심판 " + key + " = 1차");
        }
        check(tl.trait().name().equals(pa.trait().name()) && near(tl.trait().def().numOr("aura", 0), 0.08) && near(tl.trait().def().numOr("forks", 0), 2)
                && near(tl.trait().def().numOr("forkHit", 0), 0.8) && near(tl.trait().def().numOr("shield", 0), 0.04), "심판 + 갈래 벼락 둘 × 0.8 · 보호막 4% · 오라 −8%");
        check(ty.trait().name().equals("강탈") && ty.trait().max() == 10 && near(ty.trait().def().numOr("dealt", 0), 0.03) && near(ty.trait().def().numOr("taken", 0), 0.02)
                && near(ty.trait().def().numOr("grow", 0), 0.02) && near(ty.trait().def().numOr("weaken", 0), 0.03), "강탈 10 · +3% · −2% · 크기 +2% · 빼앗긴 적 −3%");
        // 유틸 · 범위 · 선딜
        check(Jobs.areaKind(ta) == null && "narrow".equals(Jobs.areaKind(ts)) && Jobs.areaKind(tp) == null && Jobs.areaKind(tu) == null && Jobs.utils(ta).equals(List.of("stun05"))
                && Jobs.utils(ts).equals(List.of("blink", "stun07", "shield")) && Jobs.utils(tp).equals(List.of("stun1", "knock", "shield"))
                && Jobs.utils(tu).equals(List.of("root", "stun1", "invuln")), "thunderlord utils · area");
        check("single".equals(Jobs.areaKind(yp)) && "single".equals(Jobs.areaKind(ys)) && "single".equals(Jobs.areaKind(yg)) && "narrow".equals(Jobs.areaKind(yu))
                && Jobs.utils(yp).isEmpty() && Jobs.utils(ys).equals(List.of("leap", "stun05")) && Jobs.utils(yg).equals(List.of("root", "lifesteal", "stun05"))
                && Jobs.utils(yu).equals(List.of("leap", "heal")), "tyrant utils · area");
        check(Jobs.windupTicks(ta) == 6 && Jobs.windupTicks(ts) == 6 && Jobs.windupTicks(tp) == 16 && Jobs.windupTicks(tu) == 10 && Jobs.windupTicks(yp) == 8
                && Jobs.windupTicks(ys) == 10 && Jobs.windupTicks(yg) == 10 && Jobs.windupTicks(yu) == 10, "windups 6 · 6 · 16 · 10 / 8 · 10 · 10 · 10");
        check(Jobs.slotRole(yg).equals("주력") && !Jobs.slotRole(tp).equals("주력"), "타이런트 3번 칸 = 주력 (단일)");
        check(Jobs.skillLine(ta).startsWith("아크 스매시 · 6초 · 배율 ") && Jobs.skillLine(yc).equals("콜로서스 · 30초"), "paladin advanced skill line " + Jobs.skillLine(yc));
        check(tl.color()[0][0] > 0.95 && tl.color()[0][1] > 0.75 && tl.color()[1][2] > 0.95 && ty.color()[0][2] > 0.95 && ty.color()[0][0] > ty.color()[0][1]
                && ty.color()[1][0] > 0.95, "colors: storm gold · sky / stolen violet · crimson");
    }

    /**
     * 2026-11-06 사제 2차 — 세인트 · 워록 (재설계안 2판 — 사용자 "다음 작업": 세인트 새 스킬 다섯 · 워록은 아군에게 체력을 주는 힐러를 뒤집어 팀의 체력을 빼앗아 쓰는
     * 원거리 딜러): 세인트 부분 합 = 배율 합 (사제와 같은 0 · 0 · 5.6 · 24 — 회복 · 보호막 칸은 피해 없음) · 워록 = 칸 틀 × 세기 0.6 (3 · 1.8 · 5.6 · 24 — 역할이 바뀌어
     * 회복 · 보호막 칸에도 피해 · 사제와 같은 칸은 그대로) · 무적 시간 띄움 · t · w · 특성 (신앙 = 1차 + 넘치는 빛 / 생명 착취 4% · 혼자 8% · 25% · 몫 하나당 +10% ·
     * 최대 5) · 초당 피해 (세인트 × 1.2 · 워록 × 1.425 — 원거리 딜러 목표 1.14 ÷ 힐러 0.96 × 1.2)
     */
    static void priestAdvance(Jobs.Job pr, Jobs.Job sa, Jobs.Job wk) {
        check(sa != null && wk != null, "priest advanced jobs");
        if (sa == null || wk == null) return;
        check(Jobs.advance("priest", "awaken") == sa && Jobs.advance("priest", "invert") == wk && Jobs.baseOf(sa) == pr && Jobs.baseOf(wk) == pr
                && Jobs.advancedOf("priest").equals(List.of(sa, wk)), "priest advance");
        check(sa.display().equals("세인트") && wk.display().equals("워록") && Jobs.find("세인트") == sa && Jobs.find("난나") == null && Jobs.find("워록") == wk
                && Jobs.find("굴베이그") == null && Jobs.find("warlock") == wk, "priest display · find");
        List<String> saIds = new ArrayList<>();
        List<String> wkIds = new ArrayList<>();
        for (Jobs.Skill k : sa.skills()) saIds.add(k.id());
        for (Jobs.Skill k : wk.skills()) wkIds.add(k.id());
        check(saIds.equals(List.of("saint_accord", "saint_veil", "saint_wing", "saint_bond", "saint_ult"))
                && wkIds.equals(List.of("warlock_rain", "warlock_cross", "warlock_wings", "warlock_chain", "warlock_ult")), "priest advanced skill ids");
        for (int i : new int[] {0, 1, 2, 4}) check(near(sa.skill(i).total(), pr.skill(i).total()), "saint totals slot " + i);
        Jobs.Skill ac = pr.skill(0), sv = pr.skill(1), sw = pr.skill(2), sb = pr.skill(3), su = pr.skill(4); // 2026-12-27 꽃 스킬 = 1차 사제 칸 (꽃의 성녀)
        Jobs.Skill wr = wk.skill(0), wc = wk.skill(1), ww = wk.skill(2), wh = wk.skill(3), wu = wk.skill(4);
        // 2026-12-27 꽃의 성녀 (1차 사제 — 같은 날 세인트에서 옮김): 페탈 블레이드 2 × 2 · 블로섬 블링크 1.2 × 2 · 로즈 가든 0.9 × 8 · 버터플라이 댄스 (태세) · 엘리시움 블룸
        // 2.5 × 8 + 꽃씨 2.4 × 5
        int seedMax = pr.trait().def().has("seedMax") ? (int) pr.trait().def().num("seedMax") : 0;
        check(near(ac.num("blade", 0) * ac.num("blades", 0), ac.total()) && near(sv.num("burst", 0) * 2, sv.total()) && near(sw.num("thorn", 0) * sw.num("thorns", 0), sw.total())
                && sb.total() == 0 && seedMax == 5 && near(su.num("petal", 0) * su.num("volleys", 0) + su.num("per", 0) * seedMax, su.total()),
                "priest (flower) totals 4 (2 × 2) · 2.4 (1.2 × 2) · 7.2 (0.9 × 8) · 태세 · 32 (2.5 × 8 + 2.4 × 5)");
        // 2026-12-23 워록 리메이크 (사용자 "진짜 하이리턴 하이 리스크로 할거고 본인 체력만 갈가 먹어" · 차례 "스킬 1이 스킬 3으로 · 스킬 3을 스킬2로"): 부분 합 = 배율 합 —
        // 생귄 레인 0.5 × 40발 (창세록 60발) · 크림슨 크로스 4 × 2 · 블러드 윙 태세 (피해 없음) · 블러드 체인 0.6 × 12 · 피의 창세록 24
        check(near(wr.num("spear", 0) * wr.num("spears", 0), wr.total()) && near(wr.total(), 28) && near(wr.num("spears", 0) / wr.num("pair", 0) * wr.num("ultPair", 0), 60)
                && near(wc.num("slash", 0) * 2, wc.total()) && near(wc.total(), 8) && ww.total() == 0 && near(wh.num("pulse", 0) * wh.num("pulses", 0), wh.total())
                && near(wh.total(), 7.2) && near(wu.num("burst", 0), wu.total()) && near(wu.total(), 24),
                "warlock totals 28 (0.7 × 40 — 창세록 60발 · 2026-12-27 평타 대신 0.5 → 0.7) · 8 (4 × 2) · 0 · 7.2 · 24");
        // 체력 소모 (지금 체력의 몫 — 최대 체력 20% 바닥): 크로스 15% · 날개 50% · 사슬 25% · 레인은 창세록 동안만 10% · 창세록 동안 × 1.5 (사용자 "비용을 더 크게")
        check(!wr.def().has("cost") && near(wr.num("ultCost", 0), 0.1) && near(wc.num("cost", 0), 0.15) && near(ww.num("cost", 0), 0.5) && near(wh.num("cost", 0), 0.25)
                && near(wu.num("costUp", 0), 1.5) && near(wu.num("steal", 0), 0.05) && near(wu.num("dur", 0), 300) && near(ww.num("dur", 0), 240)
                && near(ww.num("amp", 0), 0.6) && near(ww.num("ultAmp", 0), 1.0) && near(wh.num("ultRadius", 0), 1.35) && near(wh.num("drain", 0), 0.05)
                && wu.name().equals("피의 창세록"), "warlock costs 0 (창세록 10%) · 15% · 50% · 25% · × 1.5 · 흡혈 5% 15초 (2026-12-26 — 전 10% · 사슬 30%) · 날개 12초 +60% (창세록 +100%)");
        check(near(wr.cd(), 12) && near(wc.cd(), 12) && near(ww.cd(), 30) && near(wh.cd(), wu.cd() / 2) && near(wu.cd(), 70) && !Jobs.stanceBudget(ww),
                "warlock cd 12 · 12 · 30 · 35 (= 70 ÷ 2) · 70");
        // 초당 피해 (직업 스킬 — dps() 는 dpsAdj 를 뺀 값): 2026-12-27 세인트 = 사제 칸 틀 × 3.02 (컨셉 맞바꿈 뒤 초월 잼 — 3.19 에서 1.019 · 2.55 에서 0.887 · 2.8 에서 0.921 · 2.86 · 2.92 에서 0.924 → 목표 0.94) · 사제 dpsAdj 2.24 (2.36 에서 0.820 · 2.18 에서 0.789 → 0.80) · 워록 = 2.42 (사제 칸 틀이 0.851 → 2.039 로 커져
        // 5.8 × 0.851 ÷ 2.039 — 워록의 직업 스킬 초당 피해 그대로) (2026-12-23 리메이크 — 마력 직업 · 다크 나이트보다 조금 세게: 사용자 "워록이 좀 더 쎄게")
        check(near(Jobs.advanceDps(sa), 3.02) && near(Jobs.advanceDps(wk), 3.169) && near(dps(sa) / dps(pr), 3.02, 0.005) && near(dps(wk) / dps(pr), 3.169, 0.005)
                && near(Jobs.dpsAdj(pr), 2.24) && wk.trait().def().num("basic") == 0
                && near(wk.trait().def().numOr("price", 0), 0.2) && near(wk.trait().def().numOr("priceCap", 0), 0.75),
                "saint × 3.02 · priest dpsAdj 2.24 (초월 잼 — 사제 0.80 · 세인트 0.94) · warlock × 3.169 (예전 5.8 × 0.851 ÷ 2.039 = 2.42 에 레인 28 — 다른 스킬 그대로 · 평타 없음) · 피의 대가 0.2 (75% 까지 — 2026-12-19 7판)");
        // 7판: 두 직업의 피의 대가는 같은 값이고 최대 +15% (설명 글도 같은 수)
        check(near(wk.trait().def().numOr("price", 0) * wk.trait().def().numOr("priceCap", 0), 0.15)
                && wk.trait().desc().contains("+0.2%") && wk.trait().desc().contains("최대 +15%")
                && Jobs.job("darkknight").trait().desc().contains("+0.2%") && Jobs.job("darkknight").trait().desc().contains("최대 +15%"), "피의 대가 최대 +15% · 설명 글");
        // 같은 적을 여러 번 치는 것은 10틱 넘게
        List<Double> bladeAt = ac.def().numbersOrNull("hitAt");
        check(bladeAt != null && bladeAt.size() == 2 && bladeAt.get(1) - bladeAt.get(0) >= 10 && sv.num("burstAt", 0) >= 10 && sw.num("every", 0) >= 10
                && sw.num("bloomAt", 0) - sw.num("first", 0) - (sw.num("thorns", 0) - 1) * sw.num("every", 0) >= 10 && su.num("every", 0) >= 10
                && su.num("finalAt", 0) - su.num("first", 0) - (su.num("volleys", 0) - 1) * su.num("every", 0) >= 10
                && wr.num("every", 0) >= 10 && wh.num("every", 0) >= 10 && wc.num("again", 0) - wc.num("crossAt", 0) >= 10, "priest advanced i-frame spacing");
        // 마지막 피해 틱 = t · 첫 피해 = w (RpgJobTimingTests 와 같은 값)
        check(near(bladeAt.get(1), ac.num("t", 0)) && near(bladeAt.get(0), ac.num("w", 0)) && near(sv.num("burstAt", 0), sv.num("t", 0)) && near(sw.num("bloomAt", 0), sw.num("t", 0))
                && near(sw.num("first", 0), sw.num("w", 0)) && near(su.num("finalAt", 0), su.num("t", 0)) && near(su.num("first", 0), su.num("w", 0)),
                "priest (flower) t 14 · 10 · 90 · 102 (w 4 · 0 · 10 · 20)");
        check(near(wr.num("first", 0) + (wr.num("spears", 0) / wr.num("pair", 0) - 1) * wr.num("every", 0), wr.num("t", 0)) && near(wr.num("first", 0), wr.num("w", 0))
                && near(wc.num("crossAt", 0), wc.num("t", 0)) && near(wc.num("crossAt", 0), wc.num("w", 0))
                && near(wh.num("first", 0) + (wh.num("pulses", 0) - 1) * wh.num("every", 0), wh.num("t", 0)) && near(wh.num("first", 0), wh.num("w", 0))
                && near(wu.num("burstAt", 0), wu.num("t", 0)) && near(wu.num("burstAt", 0), wu.num("w", 0)), "warlock t 200 · 10 · 120 · 24 (w 10 · 10 · 10 · 24)");
        // 특성: 세인트 = 사제의 신앙 · 은총 (같은 값) + 성흔 (꽃씨와 같은 키 · 값 — 다섯 · 8초 · 빛의 창 위력 × 1.5 · 아군 3%), 사제 = 신앙 + 꽃씨, 워록 = 피의 갈망 (2026-12-23)
        for (String key : new String[] {"grace", "graceBasic", "graceCd", "graceRange", "overCap", "overFor", "bless", "blessFor", "blessRange", "bolt", "scepterSteal"})
            check(near(sa.trait().def().numOr(key, -1), pr.trait().def().numOr(key, -2)), "신앙 " + key + " = 1차");
        for (Jobs.Job lj : new Jobs.Job[] {pr, sa})
            check(lj.trait().def().num("seedMax") == 5 && lj.trait().def().num("seedFor") == 160 && near(lj.trait().def().num("bloom"), 1.5)
                    && near(lj.trait().def().num("bloomHeal"), 0.03) && lj.trait().def().num("bloomRange") == 10 && lj.role().startsWith("배틀 힐러"),
                    lj.id() + " 신앙 + 꽃씨 · 성흔 (다섯 · 8초 · × 1.5 · 아군 3%)");
        check(sa.trait().name().equals(pr.trait().name()) && sa.trait().max() == pr.trait().max() && pr.line().contains("꽃의 성녀") && sa.line().contains("빛의 성녀")
                && pr.trait().desc().contains("꽃씨") && sa.trait().desc().contains("성흔"), "꽃의 성녀 (1차) · 빛의 성녀 (2차) — 특성 꽃씨 · 성흔");
        check(wk.trait().name().equals("피의 갈망") && wk.trait().max() == 100 && near(wk.trait().def().numOr("floor", 0), 0.2) && near(wk.trait().def().numOr("low", 0), 0.1)
                && near(wk.trait().def().numOr("heal", 0), 0.15) && near(wk.trait().def().numOr("healCd", 0), 35) && !wk.trait().def().has("take"),
                "피의 갈망 바닥 20% · 10% 아래에서 스킬을 쓰면 15% 회복 (35초) · 아군 체력은 쓰지 않음");
        // 유틸 · 범위 · 선딜
        // 2026-11-17 글리머윙 빛가루 (받는 피해 +10% 5초 — 힐러)
        check("narrow".equals(Jobs.areaKind(ac)) && "narrow".equals(Jobs.areaKind(sv)) && Jobs.areaKind(sw) == null && Jobs.areaKind(su) == null && Jobs.utils(ac).isEmpty()
                && Jobs.utils(sv).equals(List.of("blink", "shield")) && Jobs.utils(sw).equals(List.of("healAlly", "slow")) && Jobs.utils(su).equals(Jobs.utils(sa.skill(4)))
                && Jobs.utils(sa.skill(1)).equals(List.of("blink", "shield")) && Jobs.utils(sa.skill(2)).equals(List.of("healAlly")) && Jobs.utils(sa.skill(0)).isEmpty()
                && "narrow".equals(Jobs.areaKind(sa.skill(0))) && "narrow".equals(Jobs.areaKind(sa.skill(1))) && Jobs.areaKind(sa.skill(2)) == null, "priest · saint utils · area");
        check("single".equals(Jobs.areaKind(wr)) && "narrow".equals(Jobs.areaKind(wc)) && Jobs.areaKind(wh) == null && Jobs.areaKind(wu) == null && Jobs.utils(wr).isEmpty()
                && Jobs.utils(wc).isEmpty() && Jobs.utils(wh).equals(List.of("slow", "lifesteal")) && Jobs.utils(wu).equals(List.of("lifesteal")) && !wu.def().has("vuln"),
                "warlock utils · area");
        check(Jobs.windupTicks(ac) == 0 && Jobs.windupTicks(sw) == 10 && Jobs.windupTicks(su) == 20 && Jobs.windupTicks(sa.skill(0)) == 6 && Jobs.windupTicks(sa.skill(2)) == 10
                && Jobs.windupTicks(sa.skill(4)) == 24 && Jobs.windupTicks(wr) == 10 && Jobs.windupTicks(wc) == 10 && Jobs.windupTicks(wh) == 10
                && Jobs.windupTicks(wu) == 24, "windups priest (flower) 0 · 10 · 20 / saint (light) 6 · 10 · 24 / warlock 10 · 10 · 10 · 24");
        check(Jobs.skillLine(sw).startsWith("로즈 가든 · 15초 · 배율 ") && Jobs.skillLine(sb).equals("버터플라이 댄스 · 32초") && Jobs.skillLine(ww).equals("블러드 윙 · 30초"),
                "priest advanced skill line " + Jobs.skillLine(sw) + " · " + Jobs.skillLine(sb));
        check(sa.color()[0][0] > 0.95 && sa.color()[0][1] > 0.85 && sa.color()[1][1] > 0.95 && wk.color()[0][0] > 0.8 && wk.color()[0][1] < 0.2 && wk.color()[1][1] > 0.7,
                "colors: saint gold · green / warlock blood · witch gold");
    }

    /**
     * 0.51.0 사신 2차 — 소울 리퍼 · 엑시큐셔너 (재설계안 2판 — 2026-11-06 사용자 "다음 작업": 소울 리퍼 새 스킬 다섯 · 엑시큐셔너는 광역 · 많이 거둠 · 흡혈을 뒤집어
     * 단일 · 처형 단타 · 흡혈 없음): 부분 합 = 배율 합 (사신과 같은 6.25 · 3.75 · 8 · 50) · 무적 시간 띄움 · t · w · 특성 (영혼 15 · 영혼 해방 / 처형 — 잃은 체력
     * 10% 당 +5% · 15% 아래 한 방 · 초기화) · 초당 피해 (소울 리퍼 × 1.2 · 엑시큐셔너 × 1.0 — 처형 덤 평균 +25%). 2026-11-07 3판 (직업 스킬 도감 표시 고침):
     * 소울 리퍼 4번 칸 랜턴 오브 소울즈 (태세 칸 몫 피해) → 스펙트럴 사이스 (강화 태세), 엑시큐셔너 다섯을 새로 (헤드헌트 4 + X 2.25 · 레이븐 시프트 · 체인 오브 저지먼트 ·
     * 데스 넬 · 길로틴 오브 헤븐 — 숫자 같음)
     */
    static void reaperAdvance(Jobs.Job re, Jobs.Job sr, Jobs.Job ex) {
        check(sr != null && ex != null, "reaper advanced jobs");
        if (sr == null || ex == null) return;
        check(Jobs.advance("reaper", "awaken") == sr && Jobs.advance("reaper", "invert") == ex && Jobs.baseOf(sr) == re && Jobs.baseOf(ex) == re
                && Jobs.advancedOf("reaper").equals(List.of(sr, ex)), "reaper advance");
        check(sr.display().equals("소울 리퍼") && ex.display().equals("엑시큐셔너") && Jobs.find("소울 리퍼") == sr && Jobs.find("모드구드") == null
                && Jobs.find("엑시큐셔너") == ex && Jobs.find("발리") == null && Jobs.find("executioner") == ex, "reaper display · find");
        List<String> srIds = new ArrayList<>();
        List<String> exIds = new ArrayList<>();
        for (Jobs.Skill k : sr.skills()) srIds.add(k.id());
        for (Jobs.Skill k : ex.skills()) exIds.add(k.id());
        check(srIds.equals(List.of("soulreaper_crescent", "soulreaper_trespass", "soulreaper_harvest", "soulreaper_scythe", "soulreaper_ult"))
                && exIds.equals(List.of("executioner_headhunt", "executioner_raven", "executioner_chains", "executioner_knell", "executioner_ult")),
                "reaper advanced skill ids");
        for (int i : new int[] {0, 1, 2, 4}) check(near(sr.skill(i).total(), re.skill(i).total()) && near(ex.skill(i).total(), re.skill(i).total()), "reaper totals slot " + i);
        Jobs.Skill sc = sr.skill(0), st = sr.skill(1), sh = sr.skill(2), sl = sr.skill(3), su = sr.skill(4);
        Jobs.Skill ec = ex.skill(0), es = ex.skill(1), eg = ex.skill(2), el = ex.skill(3), eu = ex.skill(4);
        check(near(sc.num("spin", 0) * sc.num("spins", 0), 6.25) && near(st.num("burst", 0), 3.75) && near(sh.num("drain", 0) * sh.num("drains", 0) + sh.num("rip", 0), 8)
                && near(su.num("sweep", 0) * su.num("sweeps", 0) + su.num("final", 0), 50), "soul reaper totals 6.25 (3.125 × 2) · 3.75 · 8 (1 × 4 + 4) · 50 (14 × 2 + 22)");
        check(near(ec.num("slash", 0) + ec.num("x", 0), 6.25) && near(ec.num("slash", 0), 4.0) && near(es.num("cut", 0), 3.75) && near(eg.num("drop", 0), 8)
                && near(eu.num("stroke", 0) * eu.num("strokes", 0), 50), "executioner totals 6.25 (4 + X 2.25) · 3.75 · 8 · 50 (25 × 2)");
        // 2026-11-07 3판: 스펙트럴 사이스 · 데스 넬은 강화 (피해 없음 — 8초 · 10초), 스펙트럴 사이스는 넓게 베기 5칸 · 50% (강화 열쇠 ratio) · 처치 1초씩 (최대 4초)
        // 2026-11-27 평타 범위 × 1.35 (사용자 "피해 범위를 키우고"): 5 → 6.75칸
        check(!Jobs.stanceBudget(sl) && sl.total() == 0 && near(sl.num("dur", 0), 160) && near(sl.num("range", 0), 6.75) && near(sl.num("ratio", 0), 0.5)
                && near(sl.num("perKill", 0), 20) && near(sl.num("maxExtra", 0), 80) && Jobs.upKeys(sl).size() == 1 && Jobs.upKey(sl, "ratio") != null
                && !Jobs.stanceBudget(el) && el.total() == 0 && near(el.num("dur", 0), 200), "스펙트럴 사이스 8초 (넓게 베기 6.75칸 · 50%) · 데스 넬 10초");
        // 초당 피해: 소울 리퍼 1차 × 1.2 · 엑시큐셔너 1차 × 1.0 (처형 덤을 따로 셈 — 직업의 dps)
        check(near(Jobs.advanceDps(sr), 1.2) && near(Jobs.advanceDps(ex), 1.0) && near(dps(sr) / dps(re), 1.2, 0.005) && near(dps(ex) / dps(re), 1.0, 0.005),
                "soul reaper × 1.2 · executioner × 1.0");
        // 같은 적을 여러 번 치는 것은 10틱 넘게
        check(sc.num("every", 0) >= 10 && sh.num("every", 0) >= 10 && sh.num("ripAt", 0) - sh.num("first", 0) - (sh.num("drains", 0) - 1) * sh.num("every", 0) >= 10
                && su.num("every", 0) >= 10 && su.num("finalAt", 0) - su.num("sweepAt", 0) - (su.num("sweeps", 0) - 1) * su.num("every", 0) >= 10
                && eu.num("every", 0) >= 10 && ec.num("gap", 0) + ec.num("xAt", 0) - ec.num("slashAt", 0) >= 10, "reaper advanced i-frame spacing (헤드헌트 X 는 11틱 뒤)");
        // 마지막 피해 틱 = t · 첫 피해 = w (RpgJobTimingTests 와 같은 값)
        check(near(sc.num("first", 0) + (sc.num("spins", 0) - 1) * sc.num("every", 0), sc.num("t", 0)) && near(st.num("exitAt", 0), st.num("t", 0))
                && near(st.num("exitAt", 0), st.num("w", 0)) && near(sh.num("ripAt", 0), sh.num("t", 0)) && near(sh.num("first", 0), sh.num("w", 0))
                && near(su.num("finalAt", 0), su.num("t", 0)) && near(su.num("sweepAt", 0), su.num("w", 0)), "soul reaper t 14 · 18 · 50 · 46");
        // 헤드헌트: 첫 벰 slashAt · X = 다시 누를 수 있는 gap 틱에 누름 + xAt (시간 시험은 다시 누를 수 있는 첫 틱에 누름)
        check(near(ec.num("slashAt", 0), ec.num("w", 0)) && near(ec.num("gap", 0) + ec.num("xAt", 0), ec.num("t", 0)) && near(es.num("flyTicks", 0), es.num("t", 0))
                && near(es.num("flyTicks", 0), es.num("w", 0)) && near(eg.num("dropAt", 0), eg.num("t", 0)) && near(eg.num("dropAt", 0), eg.num("w", 0))
                && near(eu.num("first", 0) + (eu.num("strokes", 0) - 1) * eu.num("every", 0), eu.num("t", 0)) && near(eu.num("first", 0), eu.num("w", 0))
                && eu.num("landAt", 0) < eu.num("first", 0) && eg.num("bindAt", 0) < eg.num("dropAt", 0), "executioner t 17 · 8 · 22 · 28 (w 6 · 8 · 22 · 16)");
        // 특성: 소울 리퍼 = 사신의 영혼 (같은 처치 +3 · 이동 · 흡혈) 최대 15 + 영혼 해방, 엑시큐셔너 = 처형
        for (String key : new String[] {"kill", "speedPer", "leechPer"}) check(near(sr.trait().def().numOr(key, -1), re.trait().def().numOr(key, -2)), "영혼 " + key + " = 1차");
        check(sr.trait().name().equals(re.trait().name()) && sr.trait().max() == 15 && near(sr.trait().def().numOr("wisps", 0), 6)
                && near(sr.trait().def().numOr("wispHit", 0), 0.6), "영혼 15 · 망령 여섯 × 0.6");
        check(ex.trait().name().equals("처형") && ex.trait().max() == 10 && near(ex.trait().def().numOr("per", 0), 0.05) && near(ex.trait().def().numOr("maxBonus", 0), 0.5)
                && near(ex.trait().def().numOr("execute", 0), 0.15) && near(el.num("execute", 0), 0.25) && near(el.num("fear", 0), 20) && near(el.num("fearRange", 0), 8),
                "처형 10% 당 +5% · 최대 +50% · 15% (데스 넬 25% · 처형하면 둘레 8칸 공포 1초)");
        // 유틸 · 범위
        check(Jobs.areaKind(sc) == null && "narrow".equals(Jobs.areaKind(st)) && Jobs.areaKind(sh) == null && Jobs.areaKind(sl) == null && Jobs.areaKind(su) == null
                && Jobs.utils(sc).isEmpty() && Jobs.utils(st).equals(List.of("blink", "invuln", "heal")) && Jobs.utils(sh).equals(List.of("lifesteal"))
                && Jobs.utils(sl).isEmpty() && Jobs.utils(su).equals(List.of("lifesteal", "lift")), "soul reaper utils · area");
        check("single".equals(Jobs.areaKind(ec)) && "single".equals(Jobs.areaKind(es)) && "single".equals(Jobs.areaKind(eg)) && "narrow".equals(Jobs.areaKind(eu))
                && Jobs.utils(ec).equals(List.of("vuln10")) && Jobs.utils(es).equals(List.of("leap", "invuln", "buff10")) && Jobs.utils(eg).equals(List.of("root"))
                && Jobs.utils(eu).equals(List.of("root")), "executioner utils · area");
        check(Jobs.windupTicks(sc) == 0 && Jobs.windupTicks(st) == 18 && Jobs.windupTicks(sh) == 10 && Jobs.windupTicks(su) == 20 && Jobs.windupTicks(ec) == 6
                && Jobs.windupTicks(es) == 8 && Jobs.windupTicks(eg) == 22 && Jobs.windupTicks(eu) == 16, "windups 0 · 18 · 10 · 20 / 6 · 8 · 22 · 16");
        check(Jobs.skillLine(sc).startsWith("리핑 크레센트 · 6초 · 배율 ") && Jobs.skillLine(el).equals("데스 넬 · 30초") && Jobs.skillLine(sl).equals("스펙트럴 사이스 · 30초"),
                "reaper advanced skill line " + Jobs.skillLine(el) + " · " + Jobs.skillLine(sl));
        check(sr.color()[0][2] > 0.95 && sr.color()[0][0] < 0.4 && sr.color()[1][2] > sr.color()[1][0] && ex.color()[0][0] > 0.95 && ex.color()[0][1] > 0.6
                && ex.color()[0][2] < 0.4 && ex.color()[1][2] > ex.color()[1][1], "colors: soul blue · deep sea / sunset gold · dusk violet");
    }

    /**
     * 0.51.0 창술사 2차 — 스톰 랜서 · 드라군 (재설계안 2판 — 2026-11-06 사용자 "다음 작업": 스톰 랜서 새 스킬 다섯 · 드라군은 거리 · 직선 · 연타 찌르기를 뒤집어
     * 높이 · 광역 · 내리꽂는 단타): 부분 합 = 배율 합 (창술사와 같은 7.25 · 4.35 · 13.05 · 58 — 렌딩 게일 · 드래곤 브레스는 태세 칸 몫 12 × 1.45) · 무적 시간 띄움 ·
     * t · w · 특성 (창끝 + 바람 4 질풍 창 / 비상 — 공중 −30% · 높이 1칸당 +5% · 최대 6칸)
     */
    static void lancerAdvance(Jobs.Job la, Jobs.Job sl, Jobs.Job dg) {
        check(sl != null && dg != null, "lancer advanced jobs");
        if (sl == null || dg == null) return;
        check(Jobs.advance("lancer", "awaken") == sl && Jobs.advance("lancer", "invert") == dg && Jobs.baseOf(sl) == la && Jobs.baseOf(dg) == la
                && Jobs.advancedOf("lancer").equals(List.of(sl, dg)), "lancer advance");
        check(sl.display().equals("스톰 랜서") && dg.display().equals("드라군") && Jobs.find("스톰 랜서") == sl && Jobs.find("카리") == null && Jobs.find("드라군") == dg
                && Jobs.find("파프니르") == null && Jobs.find("dragoon") == dg, "lancer display · find");
        List<String> slIds = new ArrayList<>();
        List<String> dgIds = new ArrayList<>();
        for (Jobs.Skill k : sl.skills()) slIds.add(k.id());
        for (Jobs.Skill k : dg.skills()) dgIds.add(k.id());
        check(slIds.equals(List.of("stormlancer_cross", "stormlancer_drive", "stormlancer_drill", "stormlancer_rend", "stormlancer_ult"))
                && dgIds.equals(List.of("dragoon_tail", "dragoon_jump", "dragoon_impale", "dragoon_breath", "dragoon_ult")), "lancer advanced skill ids");
        for (int i : new int[] {0, 1, 2, 4}) check(near(sl.skill(i).total(), la.skill(i).total()) && near(dg.skill(i).total(), la.skill(i).total()), "lancer totals slot " + i);
        Jobs.Skill sc = sl.skill(0), sd = sl.skill(1), sr = sl.skill(2), sn = sl.skill(3), su = sl.skill(4);
        Jobs.Skill dt = dg.skill(0), dj = dg.skill(1), di = dg.skill(2), db = dg.skill(3), du = dg.skill(4);
        check(near(sc.num("gust", 0) * 2 + sc.num("cross", 0), 7.25) && near(sd.num("pass", 0) + sd.num("lance", 0), 4.35)
                && near(sr.num("grind", 0) * sr.num("grinds", 0) + sr.num("burst", 0), 13.05) && near(su.num("pulse", 0) * su.num("pulses", 0) + su.num("final", 0), 58),
                "storm lancer totals 7.25 (2 + 2 + 3.25) · 4.35 · 13.05 (3 × 3 + 4.05) · 58 (6 × 5 + 28)");
        check(near(dt.num("sweep", 0) + dt.num("slam", 0), 7.25) && near(dj.total(), 4.35) && near(di.num("skewer", 0) + di.num("slam", 0), 13.05)
                && near(du.num("impact", 0) + du.num("pillars", 0), 58) && near(du.num("outer", 0), 0.6), "dragoon totals 7.25 · 4.35 · 13.05 · 58 (40 + 18)");
        // 렌딩 게일 · 드래곤 브레스 = 태세 칸 몫 (30초 12 × 창술사 세기 1.45) · 직업 맞춤에서 뺌
        check(Jobs.stanceBudget(sn) && Jobs.stanceBudget(db) && near(sn.total(), 12 * la.scale()) && near(db.total(), 12 * la.scale())
                && near(sn.num("spear", 0) * sn.num("spears", 0), sn.total()) && near(db.num("breath", 0), db.total()), "렌딩 게일 · 드래곤 브레스 17.4 (태세 칸 몫)");
        // 초당 피해: 둘 다 1차 × 1.2
        check(near(Jobs.advanceDps(sl), 1.2) && near(Jobs.advanceDps(dg), 1.2) && near(dps(sl) / dps(la), 1.2, 0.005) && near(dps(dg) / dps(la), 1.2, 0.005),
                "storm lancer · dragoon dps = lancer × 1.2");
        // 같은 적을 여러 번 치는 것은 10틱 넘게 (크로스 게일 둘째 바람 창은 서버가 첫째 뒤 10틱으로 미룸 · 터짐은 그 뒤 10틱 — 바람 창이 창끝까지 날아가는 틱 (45칸/초) 을 더해, 게일 드라이브 되찌르기는 뛰어든 뒤
        // — 지나간 벰과 10틱이 안 되면 서버가 미룸, 드릴 · 폭풍의 눈은 10틱마다, 웜테일 · 임페일 · 드래곤폴은 두 번째 피해가 10틱 넘게 뒤)
        check(sc.num("crossAt", 0) - sc.num("thrustA", 0) >= 20 + sc.num("focus", 0) / 45 * 20 && sd.num("gap", 0) + sd.num("stabAt", 0) > sd.num("steps", 0)
                && sr.num("every", 0) >= 10 && sr.num("burstAt", 0) - sr.num("first", 0) - (sr.num("grinds", 0) - 1) * sr.num("every", 0) >= 10
                && su.num("every", 0) >= 10 && su.num("finalAt", 0) - su.num("first", 0) - (su.num("pulses", 0) - 1) * su.num("every", 0) >= 10, "storm lancer i-frame spacing");
        check(dt.num("slamAt", 0) - dt.num("sweepAt", 0) >= 10 && di.num("slamAt", 0) - di.num("skewerAt", 0) >= 10 && du.num("pillarsAt", 0) - du.num("impactAt", 0) >= 10,
                "dragoon i-frame spacing");
        // 마지막 피해 틱 = t · 첫 피해 = w (RpgJobTimingTests 와 같은 값 — 다시 누르는 스킬은 12틱마다 다시 누름)
        check(near(sc.num("crossAt", 0), sc.num("t", 0)) && near(12 + sd.num("stabAt", 0), sd.num("t", 0))
                && near(sr.num("burstAt", 0), sr.num("t", 0)) && near(sr.num("first", 0), sr.num("w", 0)) && near(12 + sn.num("ripAt", 0), sn.num("t", 0))
                && near(sn.num("w", -1), 0) && near(su.num("finalAt", 0), su.num("t", 0)) && near(su.num("first", 0), su.num("w", 0)), "storm lancer t 26 · 14 · 36 · 14 · 70");
        check(near(dt.num("slamAt", 0), dt.num("t", 0)) && near(dt.num("sweepAt", 0), dt.num("w", 0)) && near(12 + dj.num("diveTicks", 0), dj.num("t", 0))
                && near(dj.num("gap", 0) + dj.num("diveTicks", 0), dj.num("w", 0)) && near(di.num("slamAt", 0), di.num("t", 0)) && near(di.num("skewerAt", 0), di.num("w", 0))
                && near(db.num("breathAt", 0), db.num("t", 0)) && near(db.num("breathAt", 0), db.num("w", 0)) && near(du.num("pillarsAt", 0), du.num("t", 0))
                && near(du.num("impactAt", 0), du.num("w", 0)) && du.num("diveAt", 0) > du.num("hideAt", 0) && du.num("hideAt", 0) > du.num("soarAt", 0),
                "dragoon t 18 · 17 · 20 · 14 · 56 (w 6 · 15 · 6 · 14 · 46)");
        // 특성: 스톰 랜서 = 창술사의 창끝 (같은 끝자락 +15% · 밀쳐냄 · 기세) + 바람 4 질풍 창, 드라군 = 비상 (공중 −30% · 높이 1칸당 +5% · 최대 6칸)
        for (String key : new String[] {"edge", "edgeBonus", "push", "momentum", "momentumFor"}) {
            check(near(sl.trait().def().numOr(key, -1), la.trait().def().numOr(key, -2)), "창끝 " + key + " = 1차");
        }
        check(sl.trait().name().equals(la.trait().name()) && sl.trait().max() == 4 && near(sl.trait().def().numOr("gust", 0), 8)
                && near(sl.trait().def().numOr("gustHit", 0), 0.6) && sl.trait().def().numOr("gustDelay", 0) >= 10 && near(sl.trait().def().numOr("windFor", 0), 120),
                "창끝 바람 4 · 질풍 창 8칸 · 위력 × 0.6");
        check(dg.trait().name().equals("비상") && dg.trait().max() == 6 && near(dg.trait().def().numOr("air", 0), 0.3) && near(dg.trait().def().numOr("perBlock", 0), 0.05)
                && near(dg.trait().def().numOr("maxBlocks", 0), 6), "비상 공중 −30% · 1칸당 +5% · 최대 6칸");
        // 유틸 · 범위: 크로스 게일 · 게일 드라이브 · 템페스트 드릴 · 하이 점프 좁은 범위, 나머지 넓음
        check("narrow".equals(Jobs.areaKind(sc)) && "narrow".equals(Jobs.areaKind(sd)) && "narrow".equals(Jobs.areaKind(sr)) && Jobs.areaKind(sn) == null
                && Jobs.areaKind(su) == null && Jobs.utils(sc).isEmpty() && Jobs.utils(sd).equals(List.of("leap", "knock")) && Jobs.utils(sr).equals(List.of("pull", "knock"))
                && Jobs.utils(sn).isEmpty() && Jobs.utils(su).equals(List.of("pull", "lift")), "storm lancer utils · area");
        check(Jobs.areaKind(dt) == null && "narrow".equals(Jobs.areaKind(dj)) && Jobs.areaKind(di) == null && Jobs.areaKind(db) == null && Jobs.areaKind(du) == null
                && Jobs.utils(dt).equals(List.of("lift")) && Jobs.utils(dj).equals(List.of("leap")) && Jobs.utils(di).equals(List.of("stun05"))
                && Jobs.utils(db).equals(List.of("knock")) && Jobs.utils(du).equals(List.of("lift")), "dragoon utils · area");
        check(Jobs.windupTicks(sc) == 0 && Jobs.windupTicks(sd) == 0 && Jobs.windupTicks(sr) == 6 && Jobs.windupTicks(sn) == 0 && Jobs.windupTicks(su) == 14
                && Jobs.windupTicks(dt) == 6 && Jobs.windupTicks(dj) == 15 && Jobs.windupTicks(di) == 6 && Jobs.windupTicks(db) == 14 && Jobs.windupTicks(du) == 46,
                "windups 0 · 0 · 6 · 0 · 14 / 6 · 15 · 6 · 14 · 46");
        check(Jobs.skillLine(sc).startsWith("크로스 게일 · 6초 · 배율 ") && Jobs.skillLine(dg.skill(4)).startsWith("드래곤폴 · 60초 · 배율 "), "lancer advanced skill line");
        check(sl.color()[0][1] > 0.95 && sl.color()[0][0] < 0.5 && sl.color()[1][2] > 0.9 && dg.color()[0][0] > 0.95 && dg.color()[0][1] < 0.3 && dg.color()[0][2] < 0.2
                && dg.color()[1][0] > 0.95 && dg.color()[1][1] > 0.5 && dg.color()[1][2] < 0.3, "colors: jade wind · white / red dragon · flame orange");
    }

    /**
     * 0.51.0 암살자 2차 — 트릭스터 · 피에로 (재설계안 2판 — 2026-11-06 사용자 "다음 작업": 트릭스터 새 스킬 다섯 · 블레이드 댄서 대신 피에로 — 광대 소환물 탱커,
     * 초당 피해 = 1차 암살자 (사용자 "1차 암살자랑 같게" — 직업의 dps 1.0)): 부분 합 = 배율 합 (암살자와 같은 4.75 · 2.85 · 8.55 · 38 — 표식을 터뜨리는 것은 표식
     * 가득 (7) 기준, 할루시네이트는 태세 칸 몫 12 × 0.95) · 무적 시간 띄움 · t · w · 특성 (표식 7 · 옮겨감 / 쇼타임 — 끌어들임 6칸 · 나눠 받음 20% · 색종이 폭죽)
     */
    static void assassinAdvance(Jobs.Job as, Jobs.Job tr, Jobs.Job pr) {
        check(tr != null && pr != null, "assassin advanced jobs");
        if (tr == null || pr == null) return;
        check(Jobs.advance("assassin", "awaken") == tr && Jobs.advance("assassin", "invert") == pr && Jobs.baseOf(tr) == as && Jobs.baseOf(pr) == as, "assassin advance");
        check(tr.display().equals("트릭스터") && pr.display().equals("피에로") && Jobs.find("트릭스터") == tr && Jobs.find("우트가르드") == null && Jobs.find("피에로") == pr
                && Jobs.find("pierrot") == pr && Jobs.job("bladedancer") == null && Jobs.find("블레이드 댄서") == null, "assassin display · find");
        List<String> trIds = new ArrayList<>();
        List<String> prIds = new ArrayList<>();
        for (Jobs.Skill k : tr.skills()) trIds.add(k.id());
        for (Jobs.Skill k : pr.skills()) prIds.add(k.id());
        check(trIds.equals(List.of("trickster_swap", "trickster_dash", "trickster_twin", "trickster_waltz", "trickster_ult"))
                && prIds.equals(List.of("pierrot_box", "pierrot_spring", "pierrot_balloon", "pierrot_doll", "pierrot_ult")), "assassin advanced skill ids (2판 · 트릭스터 3판)");
        // 2026-12-27 트릭스터 4판 (평타 기반 · 고점): 터뜨리는 두 스킬 (섀도 스와프 · 미러 월드) 의 배율 합 = 표식 15 (가득 — × full) 기준, 나머지 칸 · 피에로는 암살자와 같음
        for (int i : new int[] {1, 2}) check(near(tr.skill(i).total(), as.skill(i).total()), "trickster totals slot " + i);
        for (int i : new int[] {0, 1, 2, 4}) check(near(pr.skill(i).total(), as.skill(i).total()), "pierrot totals slot " + i);
        int max = tr.trait().max();
        double full = tr.trait().def().numOr("full", 1);
        Jobs.Skill ts = tr.skill(0), td = tr.skill(1), tp = tr.skill(2), tm = tr.skill(3), tu = tr.skill(4);
        Jobs.Skill pb = pr.skill(0), ps = pr.skill(1), pl = pr.skill(2), pd = pr.skill(3), pu = pr.skill(4);
        check(max == 15 && near(full, 1.2) && near(ts.num("cut", 0) + (ts.num("base", 0) + ts.num("per", 0) * max) * full, ts.total()) && near(ts.total(), 11.39)
                && near(td.total(), 2.85) && near(tp.num("packet", 0) * tp.num("packets", 0) + tp.num("x", 0), 8.55)
                && near(tu.num("slash", 0) + tu.num("flame", 0) * tu.num("flames", 0) + (tu.num("base", 0) + tu.num("per", 0) * max) * full, tu.total())
                && near(tu.total(), 62.4), "trickster totals 11.39 · 2.85 · 8.55 · 62.4 (표식 15 가득 × 1.2)");
        check(near(pb.num("knife", 0) * pb.num("knives", 0), 4.75) && near(ps.total(), 2.85) && near(pl.num("tangle", 0) + pl.num("pop", 0), 8.55)
                && near(pu.num("rocket", 0) * pu.num("volleys", 0) + pu.num("finale", 0), 38), "pierrot totals 4.75 · 2.85 · 8.55 · 38");
        // 할루시네이트 = 태세 칸 몫 (30초 12 × 암살자 세기 0.95) · 직업 맞춤에서 뺌, 팬텀 왈츠 = 강화 (배율 합 없음 — 환영 베기 평타의 50% · 강화 키 reflect)
        check(Jobs.stanceBudget(pd) && near(pd.total(), 12 * as.scale()) && near(pd.num("swing", 0) * pd.num("swings", 0), pd.total()) && tm.total() <= 0 && !Jobs.stanceBudget(tm),
                "할루시네이트 11.4 (태세 칸 몫) · 팬텀 왈츠 강화");
        check(near(tm.num("reflect", 0), 0.5) && Jobs.upKey(tm, "reflect") != null && tm.num("spinAt", 0) >= 2 && near(tm.num("dur", 0), 160), "팬텀 왈츠 50% · 8초");
        check(near(tp.num("passAt", 0) + 6, tp.num("xAt", 0)) && tp.num("passAt", 0) > tp.num("first", 0) + (tp.num("packets", 0) - 1) * tp.num("every", 0)
                && near(tu.num("mirrors", 0), 12) && tu.num("ring", 0) > 3, "트윈 리플렉션 28 엇갈림 → 34 X · 미러 월드 거울 12");
        // 초당 피해 (직업 스킬): 2026-12-27 트릭스터 = 1차 × 1.75 (표식 가득 기준 — 터뜨림이 대부분), 피에로 = 1차 × 1.5 (단검 평타 ×0.6 으로 뺀 몫을 스킬 · 소환물로 —
        // 초월 잼에서 몹 무적 시간에 깎이던 스킬 피해가 늘어 2.1 은 1.26) (2026-11-28 피에로 탱커 → 소환수 딜러 1.2 — 전에는 직업의 dps 1.0)
        check(near(Jobs.advanceDps(tr), 1.75) && near(Jobs.advanceDps(pr), 1.5) && near(Jobs.advanceDps(as), 1) && near(Jobs.advanceDps(), 1.2), "advance dps: trickster 1.75 · pierrot 1.5");
        check(near(dps(pr) / dps(as), 1.5, 0.005) && near(dps(tr) / dps(as), 1.75, 0.005), "pierrot ×1.5 · trickster ×1.75");
        // 같은 적을 여러 번 치는 것은 10틱 넘게 (다시 누르는 찌르기는 지나간 환영의 벰 뒤 10틱 — 서버가 미룸 · 칼 · 불꽃놀이 · 꿰뚫기는 10틱마다)
        check(ts.num("gap", 0) + ts.num("stabAt", 0) >= ts.num("cutAt", 0) && ts.num("t", 0) - ts.num("cutAt", 0) >= 10 && tp.num("every", 0) >= 10
                && tp.num("xAt", 0) - tp.num("first", 0) - (tp.num("packets", 0) - 1) * tp.num("every", 0) >= 10 && tu.num("first", 0) - tu.num("slashAt", 0) >= 10
                && tu.num("every", 0) >= 10 && tu.num("finalAt", 0) - tu.num("first", 0) - (tu.num("flames", 0) - 1) * tu.num("every", 0) >= 10, "trickster i-frame spacing");
        check(pb.num("every", 0) >= 10 && pl.num("popAt", 0) - pl.num("tangleAt", 0) >= 10 && pd.num("every", 0) >= 10 && pu.num("every", 0) >= 10
                && pu.num("finaleAt", 0) - pu.num("first", 0) - (pu.num("volleys", 0) - 1) * pu.num("every", 0) >= 10, "pierrot i-frame spacing");
        // 마지막 피해 틱 = t · 첫 피해 = w (RpgJobTimingTests 와 같은 값 — 다시 누르는 스킬은 12틱마다 다시 누름)
        check(near(12 + ts.num("stabAt", 0), ts.num("t", 0)) && near(td.num("steps", 0), td.num("t", 0)) && near(tp.num("xAt", 0), tp.num("t", 0))
                && near(tu.num("finalAt", 0), tu.num("t", 0)), "trickster t 14 · 4 · 34 · 62");
        check(near(pb.num("first", 0) + (pb.num("knives", 0) - 1) * pb.num("every", 0), pb.num("t", 0)) && near(pb.num("first", 0), pb.num("w", 0))
                && near(ps.num("land", 0), ps.num("t", 0)) && near(ps.num("land", 0), ps.num("w", 0)) && near(pl.num("popAt", 0), pl.num("t", 0))
                && near(pl.num("tangleAt", 0), pl.num("w", 0)) && near(pd.num("first", 0) + (pd.num("swings", 0) - 1) * pd.num("every", 0), pd.num("t", 0))
                && near(pd.num("first", 0), pd.num("w", 0)) && near(pu.num("finaleAt", 0), pu.num("t", 0)) && near(pu.num("first", 0), pu.num("w", 0)),
                "pierrot t 50 · 8 · 24 · 200 · 90 (w 10 · 8 · 14 · 20 · 10)");
        // 특성: 트릭스터 = 암살자의 표식 (같은 등 뒤 +25%p · 10초) 최대 15 · 등 뒤 평타 +2 · 표식 하나당 단검 평타 +1% · 가득 터뜨림 ×1.2 + 옮겨감 (5 이상 · 6칸),
        // 피에로 = 쇼타임 (소환물 넷까지 셈 · 끌어들임 6칸 · 부서지면 색종이 폭죽 둘레 3칸 위력 × 0.8 · 0.5초 기절 · 단검 평타 ×0.6 — 스킬 딜러). 1차 암살자는 그대로 (최대 5 · +1)
        check(tr.trait().name().equals(as.trait().name()) && near(tr.trait().def().numOr("back", 0), as.trait().def().numOr("back", -1))
                && near(tr.trait().def().numOr("markFor", 0), as.trait().def().numOr("markFor", -1)) && near(tr.trait().def().numOr("shift", 0), 5)
                && near(tr.trait().def().numOr("shiftRange", 0), 6) && near(tr.trait().def().numOr("backMarks", 0), 2) && near(tr.trait().def().numOr("perBasic", 0), 0.01)
                && !as.trait().def().has("backMarks") && !as.trait().def().has("perBasic") && !as.trait().def().has("full") && as.trait().max() == 5
                && tr.trait().desc().contains("최대 15") && tr.trait().desc().contains("+2") && tr.line().contains("열다섯"), "표식 15 · 등 뒤 +2 · 평타 +1% · 가득 ×1.2 · 옮겨감");
        check(pr.trait().name().equals("쇼타임") && pr.trait().max() == 4 && near(pr.trait().def().numOr("lure", 0), 6) && !pr.trait().def().has("share")
                && near(pr.trait().def().numOr("popCd", 0), 240) && near(pr.trait().def().numOr("popFor", 0), 30) && near(pr.trait().def().numOr("burst", 0), 0.8)
                && near(pr.trait().def().numOr("burstRadius", 0), 3) && near(pr.trait().def().numOr("stun", 0), 10) && near(pr.trait().def().numOr("basic", 0), 0.6)
                && pr.role().startsWith("스킬 딜러") && pr.trait().desc().contains("−40%"), "쇼타임 6칸 · 펑! 12초에 한 번 1.5초 (나눠 받기 없음) · 폭죽 0.8 · 평타 ×0.6 · 스킬 딜러");
        for (Jobs.Skill k : tr.skills()) check(!k.desc().contains("롤"), "no LoL name in desc " + k.id());
        for (Jobs.Skill k : pr.skills()) check(!k.desc().contains("롤"), "no LoL name in desc " + k.id());
        // 소환물 체력 (내 최대 체력의 몫): 상자 35% · 인형 80% · 피날레 상자 40%, 상자는 둘까지
        check(near(pb.num("hp", 0), 0.35) && near(pd.num("hp", 0), 0.8) && near(pu.num("hp", 0), 0.4) && near(pb.num("boxes", 0), 2) && near(pu.num("boxes", 0), 4),
                "summon hp 35% · 80% · 40%");
        // 유틸 · 범위: 섀도 스와프 · 트윈 리플렉션 · 미러 월드 단일 · 미라주 대시 좁은 범위 · 순간 이동, 잭 인 더 박스 단일 · 도발, 핸드스프링 좁은 범위 · 도약 · 도발 ·
        // 피해 감소, 벌룬 퍼레이드 넓음 · 둔화 · 도발, 그랜드 피날레 넓음 · 도발 · 밀쳐냄
        check("single".equals(Jobs.areaKind(ts)) && "narrow".equals(Jobs.areaKind(td)) && "single".equals(Jobs.areaKind(tp)) && "single".equals(Jobs.areaKind(tu))
                && Jobs.utils(td).equals(List.of("blink")) && Jobs.utils(tp).equals(List.of("blink")) && Jobs.utils(tu).equals(List.of("blink")) && Jobs.utils(ts).isEmpty(),
                "trickster utils · area");
        check("single".equals(Jobs.areaKind(pb)) && "narrow".equals(Jobs.areaKind(ps)) && Jobs.areaKind(pl) == null && "narrow".equals(Jobs.areaKind(pd)) && Jobs.areaKind(pu) == null
                && Jobs.utils(pb).equals(List.of("taunt")) && Jobs.utils(ps).equals(List.of("leap", "taunt")) && !ps.def().has("guard")
                && Jobs.utils(pl).equals(List.of("slow", "taunt")) && Jobs.utils(pu).equals(List.of("taunt", "knock")), "pierrot utils · area");
        check(Jobs.windupTicks(ts) == 0 && Jobs.windupTicks(tu) == 0 && Jobs.windupTicks(pb) == 10 && Jobs.windupTicks(ps) == 8 && Jobs.windupTicks(pl) == 14
                && Jobs.windupTicks(pu) == 10, "windups 0 · 0 · 10 · 8 · 14 · 10");
        check(Jobs.upKey(tm, "reflect") != null && Jobs.upKeys(pd).isEmpty() && Jobs.upKeys(ts).isEmpty(), "assassin advanced up keys");
        check(Jobs.skillLine(tm).equals("팬텀 왈츠 · 29.5초") && Jobs.skillLine(ts).startsWith("섀도 스와프 · 6초 · 배율 ") && Jobs.skillLine(pb).startsWith("잭 인 더 박스 · 6초 · 배율 "),
                "assassin advanced skill line");
        check(tr.color()[0][0] > 0.9 && tr.color()[0][2] > 0.7 && tr.color()[1][1] < 0.2 && pr.color()[0][0] > 0.9 && pr.color()[0][1] < 0.3 && pr.color()[1][0] > 0.95
                && pr.color()[1][1] > 0.85, "colors: magenta · violet / circus red · gold");
    }

    /**
     * 2026-11-15 궁수 (팬텀 아처) 2차 — 아스널 킹 · 블레이드 레인저 (사용자 "2차부터 길가매쉬 같은 느낌으로" · "에미아 같은 근접으로", claude/archer-remake.md — 옛
     * 스나이퍼 · 배틀 아처 대신): 부분 합 = 배율 합 (1차와 같은 7 · 4.2 · 12.6 · 16.8 · 56) · 무적 시간 띄움 · t · w · 특성
     */
    static void archerAdvance(Jobs.Job ar, Jobs.Job ak, Jobs.Job br) {
        check(ak != null && br != null, "archer advanced jobs");
        if (ak == null || br == null) return;
        check(Jobs.advance("archer", "awaken") == ak && Jobs.advance("archer", "invert") == br && Jobs.baseOf(ak) == ar && Jobs.baseOf(br) == ar
                && Jobs.advancedOf("archer").equals(List.of(ak, br)) && Jobs.visibleAdvancedOf("archer").equals(List.of(ak, br)), "archer advance");
        check(ak.display().equals("아스널 킹") && br.display().equals("블레이드 레인저") && Jobs.find("아스널 킹") == ak && Jobs.find("bladeranger") == br
                && Jobs.job("sniper") == null && Jobs.job("battlearcher") == null && Jobs.find("스나이퍼") == null, "archer display · find (옛 2차 없음)");
        List<String> akIds = new ArrayList<>();
        List<String> brIds = new ArrayList<>();
        for (Jobs.Skill k : ak.skills()) akIds.add(k.id());
        for (Jobs.Skill k : br.skills()) brIds.add(k.id());
        check(akIds.equals(List.of("arsenalking_volley", "arsenalking_chain", "arsenalking_rain", "arsenalking_judge", "arsenalking_ult"))
                && brIds.equals(List.of("bladeranger_twin", "bladeranger_boomerang", "bladeranger_storm", "bladeranger_forge", "bladeranger_ult")), "archer advanced skill ids");
        // 칸 합 (1차와 같음 — 직업 맞춤이 × 1.2) · 부분 합 = 배율 합
        double[] totals = {7, 4.2, 12.6, 16.8, 56};
        for (int i = 0; i < Jobs.SLOTS; i++) {
            check(near(ak.skill(i).total(), totals[i]) && near(br.skill(i).total(), totals[i]) && near(ar.skill(i).total(), totals[i]), "archer line slot " + i + " total " + totals[i]);
        }
        check(near(sum(ak.skill(0), "swords"), 7) && near(ak.skill(1).num("bind", 0) + ak.skill(1).num("pull", 0), 4.2)
                && near(ak.skill(2).num("wave", 0) * ak.skill(2).num("waves", 0) + ak.skill(2).num("final", 0), 12.6)
                && near(ak.skill(3).num("hit", 0) + ak.skill(3).num("blast", 0), 16.8) && Jobs.stanceBudget(ak.skill(3))
                && near(ak.skill(4).num("wave", 0) * ak.skill(4).num("waves", 0) + ak.skill(4).num("final", 0), 56), "arsenalking parts = totals");
        check(near(sum(br.skill(0), "cuts"), 7) && near(br.skill(1).num("cross", 0) + br.skill(1).num("spin", 0), 4.2)
                && near(br.skill(2).num("rise", 0) + sum(br.skill(2), "air") + br.skill(2).num("slam", 0), 12.6)
                && near(br.skill(3).num("hit", 0) + br.skill(3).num("wave", 0), 16.8) && Jobs.stanceBudget(br.skill(3))
                && near(br.skill(4).num("wave", 0) * br.skill(4).num("waves", 0) + br.skill(4).num("final", 0), 56), "bladeranger parts = totals");
        // 같은 적을 여러 번 치는 것은 10틱 넘게 · t · w
        Jobs.Skill kc = ak.skill(1);
        Jobs.Skill kr = ak.skill(2);
        Jobs.Skill kj = ak.skill(3);
        Jobs.Skill ku = ak.skill(4);
        check(kc.num("pullAt", 0) - kc.num("bindAt", 0) >= 10 && near(kc.num("bindAt", 0), kc.num("w", 0)) && near(kc.num("pullAt", 0), kc.num("t", 0)), "킹스 체인 간격 · t · w");
        check(kr.num("gap", 0) >= 10 && kr.num("finalAt", 0) - kr.num("first", 0) - (kr.num("waves", 0) - 1) * kr.num("gap", 0) >= 10 && near(kr.num("finalAt", 0), kr.num("t", 0))
                && near(kr.num("first", 0), kr.num("w", 0)), "트레저 레인 간격 · t · w");
        check(kj.num("blastAt", 0) - kj.num("hitAt", 0) >= 10 && near(kj.num("hitAt", 0), kj.num("w", 0)) && near(kj.num("blastAt", 0), kj.num("t", 0)), "킹스 저지먼트 간격 · t · w");
        check(ku.num("every", 0) >= 10 && ku.num("finalAt", 0) - ku.num("first", 0) - (ku.num("waves", 0) - 1) * ku.num("every", 0) >= 10 && near(ku.num("finalAt", 0), ku.num("t", 0))
                && near(ku.num("first", 0), ku.num("w", 0)), "아스널 게이트 간격 · t · w");
        Jobs.Skill bb = br.skill(1);
        Jobs.Skill bs = br.skill(2);
        Jobs.Skill bf = br.skill(3);
        Jobs.Skill bu = br.skill(4);
        check(near(br.skill(0).num("hitAt", 0), br.skill(0).num("t", 0)), "트윈 슬래시 t (한 번에)");
        check(bb.num("spinAt", 0) - bb.num("crossAt", 0) >= 10 && near(bb.num("crossAt", 0), bb.num("w", 0)) && near(bb.num("spinAt", 0), bb.num("t", 0)), "블레이드 부메랑 간격 · t · w");
        // 2026-11-16 라이징 엣지 (옛 블레이드 스톰 대신): 솟음 → 공중 연타 → 내리꽂음 — 같은 적을 10틱 넘게 · 띄움 유틸
        check(bs.num("airAt", 0) - bs.num("riseAt", 0) > 10 && bs.num("slamAt", 0) - bs.num("airAt", 0) > 10 && near(bs.num("riseAt", 0), bs.num("w", 0))
                && near(bs.num("slamAt", 0), bs.num("t", 0)) && Jobs.utils(bs).equals(List.of("lift")) && bs.name().equals("라이징 엣지"), "라이징 엣지 간격 · t · w · 띄움");
        check(bf.num("waveAt", 0) - bf.num("hitAt", 0) >= 10 && near(bf.num("hitAt", 0), bf.num("w", 0)) && near(bf.num("waveAt", 0), bf.num("t", 0)), "포지 브레이커 간격 · t · w");
        check(bu.num("every", 0) >= 10 && bu.num("finalAt", 0) - bu.num("first", 0) - (bu.num("waves", 0) - 1) * bu.num("every", 0) >= 10 && near(bu.num("finalAt", 0), bu.num("t", 0))
                && near(bu.num("first", 0), bu.num("w", 0)) && Jobs.utils(bu).equals(List.of("pull")) && bu.name().equals("블레이드 이클립스"),
                "블레이드 이클립스 간격 · t · w · 끌당");
        // 특성
        check(ak.trait().name().equals("황금 문") && ak.trait().max() == 8 && near(ak.trait().def().numOr("perShot", 0), 2) && near(ak.trait().def().numOr("burst", 0), 1.2)
                && near(ak.trait().def().numOr("radius", 0), 2.5), "황금 문 최대 8 · 한 발에 둘 · 터짐 120%");
        check(br.trait().name().equals("쌍검") && near(br.trait().def().numOr("twin", 0), 4) && near(br.trait().def().numOr("cleave", 0), 0.5)
                && near(br.trait().def().numOr("nearBonus", 0), 0.2) && near(br.trait().def().numOr("farCut", 0), 0.3), "쌍검 4칸 · 베기 50% · +20% / −30%");
        check(Jobs.skillLine(ak.skill(0)).startsWith("골든 볼리 · 7초 · 배율 ") && Jobs.skillLine(br.skill(4)).startsWith("블레이드 이클립스 · 60초 · 배율 "), "archer advanced skill line");
        check(ak.color()[0][0] > 0.9 && ak.color()[0][1] > 0.6 && ak.color()[0][2] < 0.4 && br.color()[0][0] > 0.9 && br.color()[0][1] < 0.6, "colors: gold / forge orange");
    }

    /**
     * 2027-01-02 정령술사 줄 (사용자 "새로운 마력 직업 정령술사 추가 할거고 2차 반전에 … 드라군 같은 컨셉으로 정령으로 변해서 육탄전 … 1차랑 각성은 정령을 소환해 공격"):
     * 1차 정령술사 · 각성 엘리멘탈리스트 · 반전 스피릿 브롤러 — 부분 합 = 배율 합 (매지션과 같은 7 · 4.2 · 12.6 · 16.8 · 56) · 무적 시간 띄움 · t · w · 다섯 스킬의 속성이 모두
     * 다름 · 특성 (정령 계약 · 정령 공명 · 동화)
     */
    static void spiritistAdvance(Jobs.Job si, Jobs.Job el, Jobs.Job sb) {
        check(si != null && el != null && sb != null, "spiritist line jobs");
        if (si == null || el == null || sb == null) return;
        check(Jobs.advance("spiritist", "awaken") == el && Jobs.advance("spiritist", "invert") == sb && Jobs.baseOf(el) == si && Jobs.baseOf(sb) == si, "spiritist advance");
        check(si.name().equals("정령술사") && el.display().equals("엘리멘탈리스트") && sb.display().equals("스피릿 브롤러") && si.weapons().equals(List.of("tome"))
                && si.stats().equals(List.of("int")) && StatRoles.isMagicJob(si) && StatRoles.isMagicJob(el) && StatRoles.isMagicJob(sb), "spiritist display · tome · int");
        List<List<String>> ids = new ArrayList<>();
        for (Jobs.Job j : List.of(si, el, sb)) {
            List<String> l = new ArrayList<>();
            for (Jobs.Skill k : j.skills()) l.add(k.id());
            ids.add(l);
        }
        check(ids.get(0).equals(List.of("spiritist_fox", "spiritist_coil", "spiritist_storm", "spiritist_horn", "spiritist_ult"))
                && ids.get(1).equals(List.of("elementalist_tritail", "elementalist_wing", "elementalist_tide", "elementalist_stampede", "elementalist_ult"))
                && ids.get(2).equals(List.of("spiritbrawler_claw", "spiritbrawler_dive", "spiritbrawler_press", "spiritbrawler_barrage", "spiritbrawler_ult")), "spiritist line skill ids " + ids);
        // 속성: 1차 = 다섯 스킬이 다섯 속성 하나씩, 2차 = 넷이 서로 다르고 궁극기는 각성 = 화염의 최고위 정령 (사용자) · 반전 = 모두 (multi)
        check(Jobs.element(si.skill(0)).equals("fire") && Jobs.element(si.skill(1)).equals("water") && Jobs.element(si.skill(2)).equals("thunder") && Jobs.element(si.skill(3)).equals("ice")
                && Jobs.element(si.skill(4)).equals("rock"), "spiritist elements");
        for (Jobs.Job j : List.of(el, sb)) {
            Set<String> seen = new HashSet<>();
            for (int i = 0; i < 4; i++) check(seen.add(Jobs.element(j.skill(i))), j.id() + " element differs in slot " + i);
        }
        check("fire".equals(Jobs.element(el.skill(4))) && "multi".equals(Jobs.element(sb.skill(4))), "advance ult elements");
        // 사용자 "정령 등급을 하위 정령, 중위 정령, 고위 정령, 최고위 정령으로 … 설명도 저런걸로": 설명에 등급이 있음
        for (int i = 0; i < 4; i++) {
            check(si.skill(i).def().str("desc").contains("중위") && el.skill(i).def().str("desc").contains("고위") && sb.skill(i).def().str("desc").contains("고위"), "spirit ranks in the texts " + i);
        }
        check(el.skill(4).def().str("desc").contains("최고위"), "the highest spirit in the awakened ult");
        Jobs.Skill fx = si.skill(0), cl = si.skill(1), st = si.skill(2), hn = si.skill(3), br = si.skill(4);
        check(near(fx.num("bite", 0) + fx.num("flare", 0) * fx.num("flares", 0), 7) && near(cl.num("surge", 0), 4.2)
                && near(st.num("bolt", 0) * st.num("bolts", 0) + st.num("dive", 0), 12.6) && near(hn.num("pass", 0) + hn.num("gore", 0), 16.8)
                && near(br.num("emerge", 0) + br.num("slam", 0) + br.num("spike", 0), 56), "spiritist totals 7 · 4.2 · 12.6 · 16.8 · 56");
        check(fx.num("flareAt", 0) - fx.num("biteAt", 0) >= 10 && st.num("gap", 0) >= 10 && st.num("diveAt", 0) - st.num("first", 0) - (st.num("bolts", 0) - 1) * st.num("gap", 0) >= 10
                && hn.num("backAt", 0) - hn.num("startAt", 0) - hn.num("runTicks", 0) >= 0 && br.num("slamAt", 0) - br.num("emergeAt", 0) >= 10
                && br.num("spikeAt", 0) - br.num("slamAt", 0) >= 10, "spiritist i-frame spacing");
        check(near(fx.num("biteAt", 0), fx.num("w", 0)) && near(fx.num("flareAt", 0), fx.num("t", 0)) && near(st.num("first", 0), st.num("w", 0)) && near(st.num("diveAt", 0), st.num("t", 0))
                && near(br.num("emergeAt", 0), br.num("w", 0)) && near(br.num("spikeAt", 0), br.num("t", 0)), "spiritist w · t");
        Jobs.Skill nt = el.skill(0), wg = el.skill(1), td = el.skill(2), sp = el.skill(3), ch = el.skill(4);
        check(near(nt.num("flare", 0) * nt.num("flares", 0) + nt.num("pounce", 0), 7) && near(nt.num("flares", 0), 9) && near(wg.num("strike", 0), 4.2)
                && near(td.num("tug", 0) * td.num("tugs", 0) + td.num("slam", 0), 12.6) && near(sp.num("herd", 0) * sp.num("herds", 0) + sp.num("horn", 0), 16.8)
                && near(ch.num("land", 0) + ch.num("foxfire", 0) * ch.num("volleys", 0) + ch.num("crash", 0), 56) && near(ch.num("volleys", 0), 5), "elementalist totals 7 · 4.2 · 12.6 · 16.8 · 56");
        check(nt.num("pounceAt", 0) - nt.num("flareAt", 0) >= 10 && td.num("gap", 0) >= 10 && td.num("slamAt", 0) - td.num("first", 0) - (td.num("tugs", 0) - 1) * td.num("gap", 0) >= 10
                && sp.num("gap", 0) >= 10 && sp.num("hornAt", 0) - sp.num("first", 0) - (sp.num("herds", 0) - 1) * sp.num("gap", 0) >= 10 && ch.num("gap", 0) >= 10
                && ch.num("first", 0) - ch.num("landAt", 0) >= 10 && ch.num("crashAt", 0) - ch.num("first", 0) - (ch.num("volleys", 0) - 1) * ch.num("gap", 0) >= 10, "elementalist i-frame spacing");
        check(near(nt.num("flareAt", 0), nt.num("w", 0)) && near(nt.num("pounceAt", 0), nt.num("t", 0)) && near(td.num("first", 0), td.num("w", 0)) && near(td.num("slamAt", 0), td.num("t", 0))
                && near(ch.num("landAt", 0), ch.num("w", 0)) && near(ch.num("crashAt", 0), ch.num("t", 0)), "elementalist w · t");
        Jobs.Skill kn = sb.skill(0), tk = sb.skill(1), cr = sb.skill(2), bg = sb.skill(3), pn = sb.skill(4);
        check(near(kn.num("jab", 0) * kn.num("jabs", 0) + kn.num("upper", 0), 7) && near(tk.num("ram", 0) + tk.num("kick", 0), 4.2) && near(cr.num("slam", 0) + cr.num("quake", 0), 12.6)
                && near(bg.num("punch", 0) * bg.num("punches", 0) + bg.num("palm", 0), 16.8) && near(pn.num("blow", 0) * pn.num("blows", 0) + pn.num("final", 0), 56),
                "spiritbrawler totals 7 · 4.2 · 12.6 · 16.8 · 56");
        check(kn.num("upperAt", 0) - kn.num("jabAt", 0) >= 10 && tk.num("kickAt", 0) - tk.num("startAt", 0) >= 10 && cr.num("quakeAt", 0) - cr.num("slamAt", 0) >= 10 && bg.num("gap", 0) >= 10
                && bg.num("palmAt", 0) - bg.num("first", 0) - 2 * bg.num("gap", 0) >= 10 && pn.num("gap", 0) >= 10
                && pn.num("finalAt", 0) - pn.num("first", 0) - (pn.num("blows", 0) - 1) * pn.num("gap", 0) >= 10, "spiritbrawler i-frame spacing");
        check(near(kn.num("jabAt", 0), kn.num("w", 0)) && near(kn.num("upperAt", 0), kn.num("t", 0)) && near(tk.num("kickAt", 0), tk.num("t", 0)) && near(cr.num("slamAt", 0), cr.num("w", 0))
                && near(cr.num("quakeAt", 0), cr.num("t", 0)) && near(bg.num("first", 0), bg.num("w", 0)) && near(bg.num("palmAt", 0), bg.num("t", 0)) && near(pn.num("first", 0), pn.num("w", 0))
                && near(pn.num("finalAt", 0), pn.num("t", 0)), "spiritbrawler w · t");
        check(si.trait().name().equals("정령 계약") && near(si.trait().def().num("stay"), 160) && si.trait().max() == 8 && el.trait().name().equals("정령 공명") && el.trait().max() == 3
                && sb.trait().name().equals("동화") && sb.trait().max() == 5 && near(sb.trait().def().num("per"), 0.05) && near(sb.trait().def().num("guard"), 0.3), "spiritist line traits");
        check(Jobs.stanceBudget(hn) && Jobs.stanceBudget(sp) && Jobs.stanceBudget(bg), "slot 3 = stance budget");
    }

    /**
     * 0.51.0 매지션 2차 — 아크메이지 · 네크로맨서 (사용자 "다음 직업표 작업"): 부분 합 = 배율 합 (매지션과 같은 7 · 4.2 · 12.6 · 56) · 무적 시간
     * 띄움 · t · 특성 (주문 연쇄 5 · 별자리 / 망자의 군대 최대 4 · 20초)
     */
    static void mageAdvance(Jobs.Job mg, Jobs.Job am, Jobs.Job nc) {
        check(am != null && nc != null, "mage advanced jobs");
        if (am == null || nc == null) return;
        check(Jobs.advance("mage", "awaken") == am && Jobs.advance("mage", "invert") == nc && Jobs.baseOf(am) == mg && Jobs.baseOf(nc) == mg, "mage advance");
        check(am.display().equals("아크메이지") && nc.display().equals("네크로맨서") && Jobs.find("아크메이지") == am && Jobs.find("나글파르") == null,
                "mage display · find");
        for (int i : new int[] {0, 1, 2, 4}) check(near(am.skill(i).total(), mg.skill(i).total()) && near(nc.skill(i).total(), mg.skill(i).total()), "mage totals slot " + i);
        // 0.51.0 재설계안 2판 (2026-11-06 사용자 "다음 작업" — 매지션 차례): 아크메이지 스타 체인 · 헤일로 배리어 · 스타 볼텍스 · 셀레스티얼 오빗 (태세 칸 몫) · 콘스텔레이션
        // (2026-11-07 3판 — 스펠 서지 · 셀레스티얼 이글 대신), 네크로맨서 그레이브 콜 · 그레이브야드 · 소울 미스트 · 블라이트 (태세 칸 몫 12 × 1.4) · 팬텀 갤리온 — 부분 합 = 배율 합
        List<String> amIds = new ArrayList<>();
        List<String> ncIds = new ArrayList<>();
        for (Jobs.Skill k : am.skills()) amIds.add(k.id());
        for (Jobs.Skill k : nc.skills()) ncIds.add(k.id());
        check(amIds.equals(List.of("arcmage_chain", "arcmage_halo", "arcmage_vortex", "arcmage_orbit", "arcmage_ult"))
                && ncIds.equals(List.of("necromancer_call", "necromancer_yard", "necromancer_mist", "necromancer_blight", "necromancer_ult")), "mage advanced skill ids (2판)");
        Jobs.Skill ac = am.skill(0), ah = am.skill(1), av = am.skill(2), as = am.skill(3), au = am.skill(4);
        Jobs.Skill nk = nc.skill(0), ny = nc.skill(1), nm = nc.skill(2), nb = nc.skill(3), nu = nc.skill(4);
        check(near(ac.num("first", 0) + ac.num("jump", 0) * ac.num("jumps", 0), 7) && near(ah.num("out", 0) + ah.num("back", 0), 4.2)
                && near(av.num("pulse", 0) * av.num("pulses", 0) + av.num("collapse", 0), 12.6) && near(au.num("star", 0) * au.num("stars", 0) + au.num("burst", 0), 56),
                "arcmage totals 7 · 4.2 · 12.6 · 56");
        check(near(nk.num("smash", 0), 7) && near(ny.num("rise", 0) + ny.num("crumble", 0), 4.2) && near(nm.num("burst", 0) + nm.num("mist", 0) * nm.num("pulses", 0), 12.6)
                && near(nu.num("ram", 0) + nu.num("slam", 0) + nu.num("final", 0), 56), "necromancer totals 7 · 4.2 · 12.6 · 56");
        // 블라이트 · 셀레스티얼 오빗 = 태세 칸 몫 (30초 12 × 매지션 세기 1.4) · 직업 맞춤에서 뺌
        check(Jobs.stanceBudget(nb) && near(nb.total(), 16.8) && near(nb.num("tick", 0) * nb.num("ticks", 0), 16.8) && Jobs.stanceBudget(as) && near(as.total(), 16.8)
                && near(as.num("shot", 0) * as.num("shots", 0), 16.8), "블라이트 · 셀레스티얼 오빗 16.8 (태세 칸 몫)");
        // 같은 적을 여러 번 치는 것은 10틱 넘게
        // (콘스텔레이션의 별빛은 적마다 첫 별빛에 한 번 — 숫자만 별빛마다)
        check(av.num("every", 0) >= 10 && av.num("collapseAt", 0) - av.num("first", 0) - (av.num("pulses", 0) - 1) * av.num("every", 0) >= 10 && as.num("every", 0) >= 10
                && au.num("burstAt", 0) - au.num("w", 0) >= 10 && ah.num("t", 0) - ah.num("w", 0) >= 10 && ac.num("perFoe", 0) == 2, "arcmage i-frame spacing");
        check(ny.num("dur", 0) >= 10 && nm.num("first", 0) - nm.num("throwAt", 0) - nm.num("flight", 0) >= 10 && nm.num("every", 0) >= 10 && nb.num("every", 0) >= 10
                && nu.num("dropAt", 0) - nu.num("emergeAt", 0) - nu.num("sail", 0) >= 10 && nu.num("finalAt", 0) - nu.num("dropAt", 0) >= 10, "necromancer i-frame spacing");
        // 마지막 피해 틱 = t · 첫 피해 = w (RpgJobTimingTests 와 같은 값 — 스타 체인은 과녁 하나면 두 번째가 무적 시간 뒤 12)
        check(near(ac.num("hitAt", 0) + 10, ac.num("t", 0)) && near(av.num("collapseAt", 0), av.num("t", 0)) && near(av.num("first", 0), av.num("w", 0))
                && near(as.num("first", 0) + (as.num("shots", 0) - 1) * as.num("every", 0), as.num("t", 0)) && near(as.num("first", 0), as.num("w", 0))
                && near(au.num("burstAt", 0), au.num("t", 0)) && near(au.num("formAt", 0) + au.num("fall", 0), au.num("w", 0)), "arcmage t 12 · 70 · 190 · 56 (w 10 · 10 · 10)");
        check(near(nk.num("smashAt", 0), nk.num("t", 0)) && near(nk.num("smashAt", 0), nk.num("w", 0)) && near(ny.num("riseAt", 0) + ny.num("dur", 0), ny.num("t", 0))
                && near(ny.num("riseAt", 0), ny.num("w", 0)) && near(nm.num("first", 0) + (nm.num("pulses", 0) - 1) * nm.num("every", 0), nm.num("t", 0))
                && near(nm.num("throwAt", 0) + nm.num("flight", 0), nm.num("w", 0)) && near(nb.num("every", 0) * nb.num("ticks", 0), nb.num("t", 0))
                && near(nb.num("every", 0), nb.num("w", 0)) && near(nu.num("finalAt", 0), nu.num("t", 0)) && near(nu.num("emergeAt", 0), nu.num("w", 0)),
                "necromancer t 6 · 66 · 38 · 200 · 56 (w 6 · 6 · 8 · 10 · 10)");
        // 특성: 아크메이지 = 매지션의 주문 연쇄 (같은 +12% · 완드 −0.3초) 최대 5 + 별자리, 네크로맨서 = 망자의 군대 (최대 4 · 20초 · 위력 × 0.4 · 1.5초마다) + 무덤 (10초)
        check(am.trait().name().equals(mg.trait().name()) && am.trait().max() == 5 && near(am.trait().def().numOr("perChain", 0), mg.trait().def().numOr("perChain", -1))
                && near(am.trait().def().numOr("wandCut", 0), mg.trait().def().numOr("wandCut", -1)) && near(am.trait().def().numOr("star", 0), 2.0), "주문 연쇄 5 · 별자리");
        check(nc.trait().name().equals("망자의 군대") && nc.trait().max() == 4 && near(nc.trait().def().numOr("crewFor", 0), 400) && near(nc.trait().def().numOr("crewHit", 0), 0.4)
                && near(nc.trait().def().numOr("crewEvery", 0), 30) && near(nc.trait().def().numOr("graveFor", 0), 200), "망자의 군대 4 · 20초 · 위력 × 0.4 · 무덤 10초");
        // 유틸 · 범위: 헤일로 배리어 보호막 (15%) · 스타 볼텍스 끌당 · 그레이브야드 가둠 (10%) · 소울 미스트 둔화 · 그레이브 콜은 단일
        check(Jobs.utils(ah).equals(List.of("shield")) && near(Jobs.utilCost(ah), 0.15) && Jobs.utils(av).equals(List.of("pull")) && Jobs.utils(ny).equals(List.of("taunt"))
                && near(Jobs.utilCost(ny), 0.1) && Jobs.utils(nm).equals(List.of("slow")) && Jobs.utils(au).equals(List.of("lift")) && Jobs.utils(nu).equals(List.of("knock"))
                && "single".equals(Jobs.areaKind(nk)) && Jobs.areaKind(ac) == null && "narrow".equals(Jobs.areaKind(as)) && Jobs.areaKind(au) == null,
                "mage advanced utils · area");
        check(Jobs.windupTicks(au) == 10 && Jobs.windupTicks(as) == 10 && Jobs.windupTicks(nu) == 10 && Jobs.windupTicks(nk) == 6 && Jobs.windupTicks(nm) == 8,
                "windups 10 · 10 · 10 · 6 · 8");
        check(Jobs.upKeys(as).isEmpty() && Jobs.upKeys(ah).isEmpty() && Jobs.upKeys(nb).isEmpty(), "up keys: none on the stance-budget slot");
        check(Jobs.skillLine(as).startsWith("셀레스티얼 오빗 · 30초 · 배율 ") && Jobs.skillLine(au).startsWith("콘스텔레이션 · 60초 · 배율 ")
                && Jobs.skillLine(nk).startsWith("그레이브 콜 · 7초 · 배율 "), "mage advanced skill line");
        check(am.color()[0][2] > 0.9 && am.color()[1][0] > 0.9 && nc.color()[0][1] > 0.85 && nc.color()[1][0] > 0.85 && nc.color()[1][2] > 0.6,
                "colors: star blue · gold / poison green · bone");
    }

    /**
     * 0.51.0 마검사 2차 — 각성 아케인 블레이드 (2026-11-05 룬 스미스 대신 — 사용자 "컨셉도 이명에 안맞추고 하자" · "커다란 검기가 나오면서 때리면") · 반전 엘리멘탈
     * 블레이드 (2026-11-07 소드 콜러 대신 — 원소 반응 · "모두 원소 (예외)"). 부분 합 = 배율 합 (마검사와 같은 8.5 · 5.1 · 15.3 · 68) · 무적 시간 띄움 · t · w · 특성 ·
     * 원소 · 마력 검술 (2차는 1차 마검사의 칼 규칙을 이어 받음)
     */
    static void spellbladeAdvance(Jobs.Job sb, Jobs.Job ab, Jobs.Job eb) {
        check(ab != null && eb != null, "spellblade advanced jobs");
        if (ab == null || eb == null) return;
        check(Jobs.advance("spellblade", "awaken") == ab && Jobs.advance("spellblade", "invert") == eb && Jobs.baseOf(ab) == sb && Jobs.baseOf(eb) == sb, "spellblade advance");
        check(ab.display().equals("아케인 블레이드") && eb.display().equals("엘리멘탈 블레이드") && Jobs.find("아케인 블레이드") == ab && Jobs.find("arcaneblade") == ab
                && Jobs.find("룬 스미스") == null && Jobs.job("runeknight") == null && Jobs.find("스키르니르") == null && Jobs.find("엘리멘탈 블레이드") == eb
                && Jobs.find("elementalblade") == eb && Jobs.job("swordcaller") == null && Jobs.find("소드 콜러") == null && Jobs.job("hexblade") == null,
                "spellblade display · find");
        List<String> abIds = new ArrayList<>();
        List<String> ebIds = new ArrayList<>();
        for (Jobs.Skill k : ab.skills()) abIds.add(k.id());
        for (Jobs.Skill k : eb.skills()) ebIds.add(k.id());
        check(abIds.equals(List.of("arcaneblade_crescent", "arcaneblade_cross", "arcaneblade_tempest", "arcaneblade_rift", "arcaneblade_ult")), "arcane blade skills " + abIds);
        // 디멘션 슬래시 (0.51.0 — 스펠 오버드라이브 대신): 가르기 + 닫힘 = 태세 칸 몫 12 × 1.7 · 16틱 사이 · 끌당
        Jobs.Skill rf = ab.skill(3);
        check(near(rf.num("slash", 0) + rf.num("close", 0), 20.4) && rf.num("closeAt", 0) - rf.num("slashAt", 0) >= 10 && near(rf.num("slashAt", 0), rf.num("w", 0))
                && near(rf.num("closeAt", 0), rf.num("t", 0)) && Jobs.utils(rf).equals(List.of("pull")) && Jobs.areaKind(rf) == null, "디멘션 슬래시 6.4 + 14 · w 6 · t 22");
        check(ebIds.equals(List.of("elementalblade_flare", "elementalblade_surge", "elementalblade_bolt", "elementalblade_tide", "elementalblade_ult")),
                "elemental blade skills " + ebIds);
        for (int i : new int[] {0, 1, 2, 4}) check(near(ab.skill(i).total(), sb.skill(i).total()) && near(eb.skill(i).total(), sb.skill(i).total()), "spellblade totals slot " + i);
        // 아케인 블레이드: 가로 검기 + 세로 검기 · X 새김 + X 터짐 · 한 바퀴 + 폭풍 · 내려침 + 솟구침
        check(near(ab.skill(0).num("sweep", 0) + ab.skill(0).num("cleave", 0), 8.5) && near(ab.skill(1).num("path", 0) + ab.skill(1).num("cross", 0), 5.1)
                && near(ab.skill(2).num("spin", 0) + ab.skill(2).num("burst", 0), 15.3) && near(ab.skill(4).num("slam", 0) + ab.skill(4).num("rift", 0), 68),
                "arcane blade totals 8.5 · 5.1 · 15.3 · 68");
        // 엘리멘탈 블레이드: 불꽃 베기 + 회오리 · 바위 가시 · 번개 찌르기 + 내리꽂힘 셋 · 다섯 원소의 칼 + 합쳐진 대검
        check(near(eb.skill(0).num("slash", 0) + eb.skill(0).num("spin", 0), 8.5) && near(eb.skill(1).num("spike", 0), 5.1)
                && near(eb.skill(2).num("pierce", 0) + sum(eb.skill(2), "strikes"), 15.3) && eb.skill(2).def().list("strikes").size() == 3
                && near(sum(eb.skill(4), "swords") + eb.skill(4).num("final", 0), 68) && eb.skill(4).def().list("swords").size() == 5, "elemental blade totals 8.5 · 5.1 · 15.3 · 68");
        // 원소: 다섯 스킬 모두 원소 스킬 (사용자 "모두 원소 (예외)" — 불 · 바위 · 전기 · 물과 얼음 · 다섯), 칼라미티의 차례 = 다섯 원소 하나씩
        check("fire".equals(Jobs.element(eb.skill(0))) && "rock".equals(Jobs.element(eb.skill(1))) && "thunder".equals(Jobs.element(eb.skill(2)))
                && Elements.MULTI.equals(Jobs.element(eb.skill(3))) && Elements.MULTI.equals(Jobs.element(eb.skill(4))), "elemental blade elements");
        List<Object> order = eb.skill(4).def().list("order");
        check(order.size() == 5 && new java.util.HashSet<>(order).equals(new java.util.HashSet<Object>(Elements.order())) && Elements.reaction((String) order.get(0),
                (String) order.get(1)) != null && Elements.reaction((String) order.get(2), (String) order.get(3)) != null, "칼라미티 차례: 다섯 원소 · 둘씩 반응 " + order);
        for (Jobs.Skill k : eb.skills()) check(near(Jobs.elementMult(k), 1 - Elements.tax()), "elemental blade tax " + k.id());
        // 같은 적을 여러 번 치는 것은 10틱 넘게 (숫자만 여러 줄)
        check(ab.skill(0).num("gap", 0) >= 10 && ab.skill(1).num("crossAt", 0) - ab.skill(1).num("hitAt", 0) >= 10
                && ab.skill(2).num("burstAt", 0) - ab.skill(2).num("spinAt", 0) >= 10 && ab.skill(4).num("t", 0) - ab.skill(4).num("w", 0) >= 10, "arcane blade i-frame spacing");
        Jobs.Skill fl = eb.skill(0);
        Jobs.Skill bo = eb.skill(2);
        Jobs.Skill ca = eb.skill(4);
        check(fl.num("gap", 0) + fl.num("spinAt", 0) >= fl.num("slashAt", 0) + 10 && bo.num("every", 0) >= 10 && ca.num("every", 0) >= 10
                && ca.num("finalAt", 0) - ca.num("first", 0) - 4 * ca.num("every", 0) >= 10, "elemental blade i-frame spacing");
        // 마지막 피해 틱 = t · 첫 피해 = w (RpgJobTimingTests 와 같은 값 — 앞 2.5칸 과녁 · 다시 누름 12틱)
        Jobs.Skill cr = ab.skill(0);
        double first = cr.num("charge", 0) + Math.ceil((2.5 - cr.num("start", 0)) / cr.num("speed", 1));
        check(near(first, 7) && !cr.def().has("w") && near(first + cr.num("gap", 0), cr.num("t", 0)), "크레센트 엣지 첫 7 · t 17");
        Jobs.Skill cx = ab.skill(1);
        check(near(cx.num("crossAt", 0), cx.num("t", 0)) && cx.num("hitAt", 0) < 8 && !cx.def().has("w"), "팬텀 크로스 t 12 (첫 1)");
        Jobs.Skill te = ab.skill(2);
        check(near(te.num("spinAt", 0), te.num("w", 0)) && near(te.num("burstAt", 0), te.num("t", 0)), "아케인 템페스트 w 8 · t 20");
        Jobs.Skill wc = ab.skill(4);
        check(near(wc.num("slamAt", 0), wc.num("w", 0)) && near(wc.num("riftAt", 0) + Math.ceil((2.5 - wc.num("start", 0)) / wc.num("riftSpeed", 1)), wc.num("t", 0)),
                "월드 클리버 w 21 · t 31");
        check(near(12 + fl.num("spinAt", 0), fl.num("t", 0)) && fl.num("slashAt", 0) < 8 && !fl.def().has("w") && fl.num("gap", 0) <= 12, "플레어 엣지 첫 5 · t 16 (다시 누름 12)");
        Jobs.Skill su = eb.skill(1);
        check(near(su.num("eruptAt", 0), su.num("t", 0)) && near(su.num("eruptAt", 0), su.num("w", 0)) && su.num("dashTicks", 0) < su.num("eruptAt", 0)
                && su.num("dist", 0) > 2.5, "어스 서지 w · t 7");
        check(near(bo.num("chargeAt", 0), bo.num("w", 0)) && near(bo.num("chargeAt", 0) + 3 * bo.num("every", 0), bo.num("t", 0)), "볼트 피어스 w 8 · t 38");
        check(near(ca.num("first", 0), ca.num("w", 0)) && near(ca.num("finalAt", 0), ca.num("t", 0)) && ca.num("riseAt", 0) < ca.num("first", 0), "칼라미티 w 18 · t 70");
        // 특성: 아케인 블레이드 = 마력 각인 최대 5 · 번짐 0.5 · 3칸 (다섯이 차면 한꺼번에 — 거대한 마력 대검), 엘리멘탈 블레이드 = 원소의 칼 (게이지 = 깃든 원소의 차례 — 다섯)
        check(ab.trait().name().equals("마력 각인") && ab.trait().max() == 5 && near(ab.trait().def().numOr("markBurst", 0), sb.trait().def().numOr("markBurst", -1))
                && near(ab.trait().def().numOr("spread", 0), 0.5) && near(ab.trait().def().numOr("spreadRadius", 0), 3) && !ab.trait().def().has("heatFor"),
                "마력 각인 5 · 번짐 0.5 · 3칸");
        check(eb.trait().name().equals("원소의 칼") && eb.trait().max() == Elements.order().size() && near(eb.scale(), sb.scale()), "원소의 칼 5");
        // 마력 검술: 2차는 특성에 magicSword 가 없어도 1차의 칼 규칙 (요구 힘 = 힘 + 마력 · 피해 힘 = 힘 + 마력 × 0.5)
        Map<String, Double> s0 = new java.util.LinkedHashMap<>();
        s0.put("str", 10.0);
        s0.put("int", 40.0);
        for (Jobs.Job a : List.of(ab, eb)) {
            check(Jobs.magicSword(a, "sword") && !Jobs.magicSword(a, "axe"), a.id() + " magic sword");
            check(near(Jobs.reqStats(a, "sword", s0).get("str"), 50) && near(Jobs.damageStats(a, "sword", s0).get("str"), 30), a.id() + " magic sword stats");
        }
        // 유틸: 크레센트 엣지 없음 · 팬텀 크로스 순간 이동 · 아케인 템페스트 끌당 + 띄움 · 월드 클리버 띄움 / 어스 서지 순간 이동 + 받는 피해 줄임 + 띄움 · 나머지 없음
        check(Jobs.utils(ab.skill(0)).isEmpty() && Jobs.utils(ab.skill(1)).equals(List.of("blink")) && Jobs.utils(ab.skill(2)).equals(List.of("pull", "lift"))
                && Jobs.utils(ab.skill(4)).equals(List.of("lift")) && Jobs.utils(eb.skill(1)).equals(List.of("blink", "reduce", "lift"))
                && Jobs.utils(eb.skill(0)).isEmpty() && Jobs.utils(eb.skill(2)).isEmpty() && Jobs.utils(eb.skill(4)).isEmpty(), "spellblade advanced utils");
        check(Jobs.windupTicks(ab.skill(0)) == 0 && Jobs.windupTicks(ab.skill(2)) == 8 && Jobs.windupTicks(ab.skill(4)) == 21 && Jobs.windupTicks(eb.skill(0)) == 0
                && Jobs.windupTicks(eb.skill(1)) == 7 && Jobs.windupTicks(eb.skill(2)) == 8 && Jobs.windupTicks(eb.skill(4)) == 18, "windups 0 · 8 · 21 / 0 · 7 · 8 · 18");
        check("narrow".equals(Jobs.areaKind(ab.skill(0))) && "narrow".equals(Jobs.areaKind(ab.skill(1))) && Jobs.areaKind(ab.skill(2)) == null && Jobs.areaKind(ab.skill(4)) == null
                && "single".equals(Jobs.areaKind(eb.skill(2))) && "single".equals(Jobs.areaKind(eb.skill(4))) && Jobs.slotRole(eb.skill(2)).equals("주력")
                && !Jobs.slotRole(ab.skill(2)).equals("주력"), "areas · 주력");
        check(Jobs.upKeys(ab.skill(3)).isEmpty() && Jobs.upKeys(eb.skill(3)).size() == 1 && Jobs.upKey(eb.skill(3), "echo") != null, "stance up keys");
        check(Jobs.skillLine(ab.skill(3)).startsWith("디멘션 슬래시 · 30초 · 배율 ") && Jobs.skillLine(eb.skill(0)).startsWith("플레어 엣지 · 6초 · 배율 "),
                "spellblade advanced skill line");
        check(ab.color()[0][2] > 0.9 && ab.color()[0][0] > 0.6 && ab.color()[1][1] > 0.9 && ab.color()[1][2] > 0.9 && eb.color()[0][0] > 0.9 && eb.color()[0][2] < 0.5
                && eb.color()[1][2] > 0.9, "colors: purple · cyan / gold · ice blue");
        for (Jobs.Skill k : eb.skills()) check(!k.desc().contains("롤") && (k.total() <= 0 || Jobs.scaleNote(k).contains("원소")), "no LoL names in-game · 원소 몫 " + k.id());
    }

    /**
     * 0.51.0 전사 2차 — 2026-11-28 각성 자이언트 슬레이어 (워로드 자리 — 사용자 "전사 각성과 수호기사 각성을 추가할거임" · 고른 컨셉 "맞힐 때마다 도끼가 커짐 (최대
     * 3배 — 범위 · 피해 증가), 보스에 강함") · 2026-11-07 재설계안 3판 프로스트 레이더 (글래디에이터 대신 — 사용자 "컨셉이 마음에 안듬"). 부분 합 = 배율 합 (전사와 같은
     * 6.5 · 3.9 · 11.7 · 52), 무적 시간 띄움 · 다시 누름 · t · w · 특성 (거대화 / 빙결 5 · 얼어붙음 · 깨짐) · 단일 스킬의 3번 칸 이름 (주력)
     */
    static void warriorAdvance(Jobs.Job wa, Jobs.Job gs, Jobs.Job fr) {
        for (int i : new int[] {0, 1, 2, 4}) check(near(gs.skill(i).total(), wa.skill(i).total()) && near(fr.skill(i).total(), wa.skill(i).total()), "warrior totals slot " + i);
        List<String> gsIds = new ArrayList<>();
        List<String> frIds = new ArrayList<>();
        for (Jobs.Skill k : gs.skills()) gsIds.add(k.id());
        for (Jobs.Skill k : fr.skills()) frIds.add(k.id());
        check(gsIds.equals(List.of("giantslayer_cleave", "giantslayer_leap", "giantslayer_sweep", "giantslayer_heart", "giantslayer_ult")), "giantslayer skills " + gsIds);
        check(frIds.equals(List.of("frostraider_throw", "frostraider_leap", "frostraider_shatter", "frostraider_jotunn", "frostraider_ult")), "frostraider skills " + frIds);
        // 4번 칸: 자이언트 하트 · 요툰 그립 태세 (피해 없음)
        Jobs.Skill gh = gs.skill(3);
        Jobs.Skill jg = fr.skill(3);
        check(gh.total() == 0 && !Jobs.stanceBudget(gh) && near(gh.num("dur", 0), 180) && near(gh.num("cleave", 0), 0.5) && near(gh.num("guard", 0), 0.1)
                && near(gh.cd(), 34) && Jobs.upKey(gh, "cleave") != null, "자이언트 하트 9초 태세 (쿨 34초 = 헤븐 클리버 64 ÷ 2 + 2) · 평타 +50% · −10%");
        check(jg.total() == 0 && near(jg.num("dur", 0), 180) && near(jg.num("echo", 0), 0.6) && near(jg.num("guard", 0), 0.1) && Jobs.upKey(jg, "echo") != null,
                "요툰 그립 9초 태세 (2026-11-17 쿨 34.5초) · 거인의 일격 60% · −10%");
        // 자이언트 슬레이어: 자이언트 폴 6.5 · 퀘이크 리프 3.9 · 타이탄 스윕 11.7 · 헤븐 클리버 내려찍음 30 + 쪼개짐 22 (같은 적을 두 번 — 14틱 띄움)
        Jobs.Skill gc = gs.skill(0);
        Jobs.Skill gl = gs.skill(1);
        Jobs.Skill gw = gs.skill(2);
        Jobs.Skill gu = gs.skill(4);
        check(near(gc.num("mult", 0), 6.5) && near(gl.num("slam", 0), 3.9) && near(gw.num("sweep", 0), 11.7) && near(gu.num("slam", 0) + gu.num("split", 0), 52)
                && gu.num("splitAt", 0) - gu.num("windup", 0) >= 10, "giantslayer totals 6.5 · 3.9 · 11.7 · 30 + 22 · 헤븐 클리버 간격");
        // 마지막 피해 틱 = t · 첫 피해 = w (RpgJobTimingTests 와 같은 값)
        check(near(gc.num("windup", 0), gc.num("t", 0)) && near(gc.num("windup", 0), gc.num("w", 0)) && near(gl.num("leap", 0), gl.num("t", 0))
                && near(gl.num("leap", 0), gl.num("w", 0)) && near(gw.num("windup", 0), gw.num("t", 0)) && near(gw.num("windup", 0), gw.num("w", 0))
                && near(gu.num("splitAt", 0), gu.num("t", 0)) && near(gu.num("windup", 0), gu.num("w", 0)), "giantslayer t 8 · 12 · 14 · 44 (w 8 · 12 · 14 · 30)");
        // 특성 거대화: 최대 10 · 평타 +1 · 직업 스킬 +2 (10틱에 한 번) · 보스 두 배 · 4초 뒤 10틱마다 1 · 하나당 크기 20% · 피해 2% · 범위 4% · 평타 범위 10%
        Obj gt = gs.trait().def();
        check(gs.trait().name().equals("거대화") && gs.trait().max() == 10 && near(gt.numOr("onHit", 0), 1) && near(gt.numOr("onSkill", 0), 2)
                && near(gt.numOr("skillGap", 0), 10) && near(gt.numOr("boss", 0), 2) && near(gt.numOr("keep", 0), 80) && near(gt.numOr("decay", 0), 1)
                && near(gt.numOr("decayEvery", 0), 10) && near(gt.numOr("size", 0), 0.2) && near(gt.numOr("dmg", 0), 0.02) && near(gt.numOr("area", 0), 0.04)
                && near(gt.numOr("swing", 0), 0.1) && near(1 + gs.trait().max() * gt.numOr("size", 0), 3), "거대화 10 = 도끼 3배 · 스킬 범위 +40% · 피해 +20% · 평타 범위 2배");
        check(near(Jobs.advanceDps(gs), 1.2) && near(dps(gs) / dps(wa), 1.2, 0.005), "giantslayer × 1.2 (거대화 덤은 직업 맞춤 밖 — claude/job-trait-balance.md)");
        check("narrow".equals(Jobs.areaKind(gc)) && "narrow".equals(Jobs.areaKind(gl)) && Jobs.areaKind(gw) == null && "narrow".equals(Jobs.areaKind(gu))
                && Jobs.utils(gc).isEmpty() && Jobs.utils(gl).equals(List.of("leap", "lift")) && Jobs.utils(gw).equals(List.of("knock", "slow"))
                && Jobs.utils(gu).equals(List.of("lift")) && Jobs.upKey(gw, "slowFor") != null && Jobs.upKeys(gc).isEmpty() && Jobs.upKeys(gl).isEmpty()
                && Jobs.upKeys(gu).isEmpty(), "giantslayer utils · area · up keys");
        check(Jobs.windupTicks(gc) == 8 && Jobs.windupTicks(gl) == 12 && Jobs.windupTicks(gw) == 14 && Jobs.windupTicks(gu) == 30, "giantslayer windups 8 · 12 · 14 · 30");
        check(Jobs.slotRole(gw).equals("광역") && Jobs.skillLine(gh).equals("자이언트 하트 · 34초") && Jobs.skillLine(gc).startsWith("자이언트 폴 · 7초 · 배율 "),
                "giantslayer skill line " + Jobs.skillLine(gh));
        // 프로스트 레이더: 던짐 + 되부름 = 6.5 · 내리찍기 3.9 · 내려찍기 + 깨부숨 = 11.7 · 내리꽂힘 + 깨짐 = 52
        Jobs.Skill th = fr.skill(0);
        Jobs.Skill lp = fr.skill(1);
        Jobs.Skill sh = fr.skill(2);
        Jobs.Skill ul = fr.skill(4);
        check(near(th.num("throw", 0) + th.num("recall", 0), 6.5) && near(lp.num("slam", 0), 3.9) && near(sh.num("slam", 0) + sh.num("shatter", 0), 11.7)
                && near(ul.num("drop", 0) + ul.num("shatter", 0), 52), "frostraider totals 2.5 + 4 · 3.9 · 4.2 + 7.5 · 20 + 32");
        // 같은 적을 여러 번 치는 것은 10틱 넘게: 되부름 (다시 누를 수 있는 가장 이른 틱 gap + 뽑힘 pull) · 샤터 · 핌불윈터
        check(12 + th.num("pull", 0) - th.num("hitAt", 0) >= 11 && th.num("gap", 0) >= 10 && sh.num("shatterAt", 0) - sh.num("slamAt", 0) >= 10
                && ul.num("shatterAt", 0) - ul.num("dropAt", 0) >= 10, "frostraider i-frame spacing");
        check(near(12 + th.num("pull", 0), th.num("t", 0)) && near(th.num("hitAt", 0), th.num("w", 0)) && th.num("gap", 0) <= 12, "프로스트 바이트 t 17 = 12 + 5 · w 6");
        check(near(lp.num("leap", 0), lp.num("t", 0)) && near(lp.num("leap", 0), lp.num("w", 0)), "아이스 바운드 t 10 = 착지");
        check(near(sh.num("shatterAt", 0), sh.num("t", 0)) && near(sh.num("slamAt", 0), sh.num("w", 0)), "샤터 t 28 · w 8");
        check(near(ul.num("shatterAt", 0), ul.num("t", 0)) && near(ul.num("dropAt", 0), ul.num("w", 0)), "핌불윈터 t 46 · w 26");
        // 특성: 프로스트 레이더 = 빙결 (최대 5 · 6초 · 1.5초 얼어붙음 · 깨짐 +30% · 조각 2칸 × 0.6)
        check(fr.trait().name().equals("빙결") && fr.trait().max() == 5 && near(fr.trait().def().numOr("frostFor", 0), 120) && near(fr.trait().def().numOr("freezeFor", 0), 30)
                && near(fr.trait().def().numOr("shatter", 0), 0.3) && near(fr.trait().def().numOr("shardRadius", 0), 2) && near(fr.trait().def().numOr("shard", 0), 0.6)
                && near(fr.trait().def().numOr("bossTaken", 0), 0) && near(fr.trait().def().numOr("bossFor", 0), 80),
                "빙결 5 · 6초 · 얼어붙음 1.5초 · 깨짐 +30% · 조각 2칸 × 0.6 · 보스는 4초 얼어붙음 (2026-11-17 받는 피해 증가 없음)");
        // 유틸 · 범위: 아이스 바운드 도약 + 보호막 · 샤터 · 핌불윈터 묶음 — 프로스트 바이트 · 샤터는 단일 (범위 보정 +15%) · 아이스 바운드 · 핌불윈터는 좁은 범위
        check("single".equals(Jobs.areaKind(th)) && "single".equals(Jobs.areaKind(sh)) && "narrow".equals(Jobs.areaKind(lp)) && "narrow".equals(Jobs.areaKind(ul)),
                "frostraider area");
        check(Jobs.utils(th).isEmpty() && Jobs.utils(lp).equals(List.of("leap", "shield")) && Jobs.utils(sh).equals(List.of("root", "slow"))
                && Jobs.utils(ul).equals(List.of("root")) && near(sh.num("chill", 0), 60), "frostraider utils");
        // 칸 이름: 단일 스킬의 3번 칸은 주력 (재설계안 2판 기준 8) · 나머지는 그대로
        check(Jobs.slotRole(sh).equals("주력") && Jobs.slotRole(th).equals(Jobs.slotRole(0)), "slot role 주력 for single slot 3");
        check(Jobs.upKey(sh, "chill") != null, "up keys");
        check(Jobs.skillLine(th).startsWith("프로스트 바이트 · 8초 · 배율 ") && Jobs.skillLine(jg).equals("요툰 그립 · 34.5초"), "warrior advanced skill line " + Jobs.skillLine(jg));
        check(fr.color()[0][2] > 0.9 && fr.color()[0][0] < 0.7 && fr.color()[1][1] > 0.95, "colors: ice · frost white");
        check(gs.color()[0][0] > 0.95 && gs.color()[0][1] < 0.4 && gs.color()[1][2] > 0.95, "colors: giantslayer red rune · frost steel");
        for (Jobs.Skill k : fr.skills()) check(!k.desc().contains("롤:"), "no LoL name in desc " + k.id());
        for (Jobs.Skill k : gs.skills()) check(!k.desc().contains("롤:"), "no LoL name in desc " + k.id());
    }

    /** 0.50.0 직업 스킬 재설계: 유틸 값 · 시간 보정 (룬과 같은 표) · 직업 맞춤 */
    static void jobScale(Jobs.Job sw, Jobs.Job sb, Jobs.Job pa, Jobs.Job pr, Jobs.Job gu) {
        Obj utils = Rules.get().obj("RUNE_SPREAD").obj("utils");
        int names = 0;
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (Jobs.Job j : Jobs.all()) {
            double was = 0, now = 0;
            for (Jobs.Skill k : j.skills()) {
                check(seen.add(k.name()), "skill name unique " + k.name());
                names++;
                for (String u : Jobs.utils(k)) check(utils.has(u), k.id() + " util " + u + " known");
                check(Jobs.utilCost(k) <= 0.6 + 1e-9, k.id() + " util ≤ 60%");
                double tm = Jobs.timeMult(k);
                check(tm >= 1 - 1e-9 && tm <= 1.3 + 1e-9, k.id() + " time mult in [1, 1.3] " + tm);
                if (k.total() <= 0) {
                    check(near(Jobs.damageScale(k), 1) && Jobs.scaleNote(k) == null, k.id() + " no damage → scale 1");
                    continue;
                }
                check(k.def().has("t"), k.id() + " damage skill has t");
                // 0.50.0 범위 보정: a = single (+15%) · narrow (+8%) · 없음 — 직업 맞춤 밖에서 곱함
                String a = Jobs.areaKind(k);
                check(a == null || a.equals("single") || a.equals("narrow"), k.id() + " area kind " + a);
                double am = a == null ? 1 : a.equals("single") ? 1.15 : 1.08;
                check(near(Jobs.areaMult(k), am), k.id() + " area mult " + Jobs.areaMult(k));
                // 2026-11-07 원소 배율 (원소 스킬 × 0.95 · 무속성 1 — 직업 맞춤 밖)
                double em = Jobs.element(k) == null ? 1 : 0.95;
                check(near(Jobs.elementMult(k), em), k.id() + " element mult " + Jobs.elementMult(k));
                check(near(Jobs.damageScale(k), (1 - Jobs.utilCost(k)) * tm * Jobs.jobNorm(j) * am * em * Jobs.paceMult(k)), k.id() + " scale = util × time × norm × area × element × pace");
                check(Jobs.jobOf(k) == j, k.id() + " job");
                if (Jobs.stanceBudget(k)) continue; // 0.51.0 태세 칸 몫 (직업 맞춤 밖)
                was += k.total() * Jobs.spreadMult(k) / Jobs.baseCd(k); // 2026-11-17 기준 쿨로 (쿨을 바꾸면 피해가 비례)
                now += k.total() * Jobs.damageScale(k) / Jobs.areaMult(k) / Jobs.elementMult(k) / k.cd();
            }
            check(near(was * Jobs.dpsAdj(j), now), j.id() + " job damage per second kept (without the area bonus · × dpsAdj) " + was + " → " + now);
            double n = Jobs.jobNorm(j);
            // 2026-12-27 사제 배틀 힐러: dpsAdj 2.5 (직업 스킬 초당 피해 = 칸 틀 × 2.5) 라 직업 맞춤이 큼
            check(n > 0.9 && n < (j.id().equals("priest") ? 3.5 : 1.6), j.id() + " norm " + n);
        }
        check(names == 60, "60 skill names " + names);
        // 하나씩: 라그나로크 (0.50.0 발할라를 바꿈 — 선딜 6틱: 돌진해 첫 베기 +6% · 지속 44틱 +10% → ×1.166 · 유틸 없음)
        Jobs.Skill ragnarok = sw.skill(4);
        check(ragnarok.name().equals("블레이드 아포칼립스") && Jobs.windupTicks(ragnarok) == 6 && "long".equals(Jobs.timeKind(ragnarok)), "라그나로크 windup · long");
        check(near(Jobs.timeMult(ragnarok), 1.06 * 1.1) && !Jobs.timeCapped(ragnarok) && near(Jobs.utilCost(ragnarok), 0), "라그나로크 time 1.166");
        // 요르문간드의 독니: S 자로 휘감아 지나감 (순간 이동 값 −10%) · 독 2초 (지속 43틱 +10%)
        Jobs.Skill fang = Jobs.job("assassin").skill(2);
        check(fang.name().equals("바이퍼 팽") && Jobs.utils(fang).equals(List.of("blink")) && near(Jobs.utilCost(fang), 0.10) && near(Jobs.timeMult(fang), 1.1),
                "요르문간드의 독니 blink 10% · long");
        // 섬광 질주: 돌진 −10% · 다음 평타 치명 (피해 — 값 없음)
        check(Jobs.utils(sw.skill(1)).equals(List.of("blink", "crit")) && near(Jobs.utilCost(sw.skill(1)), 0.10), "섬광 질주 util 10%");
        // 만월 베기: 발키리의 가호 (가하는 피해 +10%) −15%
        check(Jobs.utils(sw.skill(2)).equals(List.of("buff10")) && near(Jobs.utilCost(sw.skill(2)), 0.15), "만월 베기 buff 15%");
        // 2026-12-25 라이트닝 러시: 돌진 −10% / 성뢰의 십자가: 끌어당김 · 기절 1.5초 −25% · 선딜 1.1초 (번개가 처음 쏟아지는 틱)
        check(Jobs.utils(pa.skill(1)).equals(List.of("blink")) && near(Jobs.utilCost(pa.skill(1)), 0.10) && Jobs.utils(pa.skill(4)).equals(List.of("pull", "stun15"))
                && near(Jobs.utilCost(pa.skill(4)), 0.25) && Jobs.windupTicks(pa.skill(4)) == 22, "paladin utils");
        // 아스가르드 성벽: 8초 뒤 무너짐 → 선딜 +30% (상한) · 지속 0 → 장판 +10% → 상한 ×1.3
        Jobs.Skill wall = gu.skill(4);
        check(Jobs.windupTicks(wall) == 160 && near(Jobs.windupBonus(wall), 0.3) && "zone".equals(Jobs.timeKind(wall)) && near(Jobs.timeMult(wall), 1.3)
                && Jobs.timeCapped(wall), "성채 windup cap");
        // 직업 맞춤: 2026-12-27 사제 배틀 힐러 — 칸 틀 × dpsAdj 2.5 ÷ (유틸 · 시간 뺀 합)
        double prNorm = Math.round(Jobs.jobNorm(pr) * 100) / 100.0;
        check(prNorm > 2.5 && prNorm < 3.5, "priest norm " + Jobs.jobNorm(pr));
        String note = Jobs.scaleNote(Jobs.job("saint").skill(2)); // 2026-12-27 디바인 서클은 2차 세인트 (빛의 성녀) 칸
        check(note != null && note.contains("유틸 −20%") && note.contains("시간 +") && note.contains("직업 맞춤 ×"), "디바인 서클 note " + note);
        String gnote = Jobs.scaleNote(pr.skill(2)); // 로즈 가든 (1차 사제 — 꽃의 성녀): 회복 · 둔화 −25%
        check(gnote != null && gnote.contains("유틸 −25%") && gnote.contains("직업 맞춤 ×"), "로즈 가든 note " + gnote);
        check(Jobs.skillLine(sw.skill(0)).startsWith("트리니티 엣지 · 5초 · 배율 "), "skill line " + Jobs.skillLine(sw.skill(0)));
        check(sw.trait().name().equals("투지") && Jobs.job("reaper").trait().name().equals("영혼"), "trait names 투지 · 영혼");
        check(near(Jobs.utilCost(pr.skill(0)), 0) && Jobs.damageScale(pr.skill(0)) > 1, "페탈 블레이드 (유틸 없음) scale > 1");
        check(Jobs.utilName("stun07").equals("기절 0.7초") && near(utils.obj("undying").num("cost"), 0.2), "job utils in the table");
        check(sb.skill(2).name().equals("블레이드 왈츠") && near(Jobs.utilCost(sb.skill(2)), 0.10), "푸타르크 검무 룬 결계 10%");
        // 0.50.0 범위 보정 (단일 +15% · 좁은 범위 +8% — 직업 맞춤 밖): 단일 셋 (별빛 마탄 · 질풍 연사 · 검은 장미) · 좁은 범위 18 · 나머지 그대로
        Jobs.Job mg = Jobs.job("mage");
        Jobs.Job ar = Jobs.job("archer");
        Jobs.Job as = Jobs.job("assassin");
        Jobs.Job la = Jobs.job("lancer");
        check("single".equals(Jobs.areaKind(mg.skill(0))) && "single".equals(Jobs.areaKind(ar.skill(0))) && "single".equals(Jobs.areaKind(as.skill(0))),
                "단일: 별빛 마탄 · 질풍 연사 · 검은 장미");
        check("narrow".equals(Jobs.areaKind(la.skill(4))) && "narrow".equals(Jobs.areaKind(sw.skill(1))) && Jobs.areaKind(sw.skill(2)) == null
                && Jobs.areaKind(sw.skill(4)) == null && Jobs.areaKind(ar.skill(4)) == null, "좁은 범위: 흐레스벨그의 발톱 · 섬광 질주 / 만월 베기 · 라그나로크 · 솔의 화살 그대로");
        int singles = 0, narrows = 0;
        for (Jobs.Job j : Jobs.all()) {
            for (Jobs.Skill k : j.skills()) {
                if ("single".equals(Jobs.areaKind(k))) singles++;
                if ("narrow".equals(Jobs.areaKind(k))) narrows++;
                if (k.total() <= 0) check(Jobs.areaKind(k) == null && !k.def().has("a"), k.id() + " no damage → no area");
            }
        }
        check(singles == 4 && narrows == 22, "area kinds 4 single · 22 narrow (2027-01-02 폭스 플레어 · 썬더버드 윙 · 2026-11-15 크로스 팽 · 2026-12-27 홀리 스마이트 · 세라핌 차지): " + singles + " · " + narrows);
        String bolts = Jobs.scaleNote(mg.skill(0));
        check(bolts != null && bolts.contains("단일 +15%"), "별빛 마탄 note " + bolts);
        String claw = Jobs.scaleNote(la.skill(4));
        check(claw != null && claw.contains("좁은 범위 +8%") && claw.contains("시간 +17%"), "흐레스벨그의 발톱 note " + claw);
    }

    /** 2026-12-24 레벨 계수 (LevelScale) 를 뺀 위력 — 예전 기댓값 (40렙 12 × …) 과 견줌 */
    private static double rawPower(Jobs.Job j, java.util.Map<String, Double> s) {
        return Jobs.power(j, s) / LevelScale.of(s.getOrDefault("lvmax", 0.0));
    }
}
