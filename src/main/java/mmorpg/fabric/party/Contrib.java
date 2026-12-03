package mmorpg.fabric.party;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import mmorpg.core.Obj;
import mmorpg.core.Runes;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.RpgStats;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.boss.Bosses;
import mmorpg.fabric.skill.Guards;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;

/**
 * 2026-12-03 파티 기여도 (사용자 "기여도를 힐러랑 딜러의 기여도가 비슷하게" · 탱커 "넣음 — 막은 피해도 회복과 같은 비율로"): 보스 싸움에서 한 일을 모두
 * "피해 같은 값" 으로 셈 — 순위 (Bosses.contribBoard) · 1등 보상 · 기여도 몫의 덤 보상.
 * <ul>
 * <li>피해: 보스 · 맞는 소품에 들어간 피해 (Bosses.noteHit). 다른 파티원이 건 가하는 피해 + (지원 룬 · 세계수의 가호 · 걀라르호른 · 평타는 공격 속도 + 도) 가
 * 늘린 몫은 건 사람의 것 (버프)</li>
 * <li>회복 · 보호막 · 막은 피해 → 피해 같은 값: 룬 설계의 예산 비율 그대로 (tools/rune_set.py SUPPORT_HEAL — 예산 1 = 위력 P 의 피해 = 최대 체력 × 0.01905 ×
 * 회복 배율 의 회복) → 체력 h = h ÷ (받는 사람 최대 체력 × 0.01905 × 준 사람 회복 배율) × 준 사람 위력 P. 같은 예산을 회복에 쓴 사람과 피해에 쓴 사람이
 * 같은 기여도</li>
 * <li>회복: 오른 양 + 넘친 양 × PARTY.contrib.overheal (남에게만 — 나에게 준 회복은 오른 양만). 준 사람을 모르는 회복 (흡혈 같은 평타 덤) 은 세지 않음</li>
 * <li>보호막: 남에게 준 것은 준 양 × shieldGrant + 흡수한 양 × (1 − shieldGrant), 나에게 준 것은 흡수한 양만 (탱)</li>
 * <li>막은 피해: 방패 · 내 Guards · 창벽 같은 원천 감소 = 탱 (맞은 사람), 다른 파티원이 건 Guards · 받는 피해 − 버프 = 버프 (건 사람), 수호 돌입 · 소울본드로
 * 대신 받은 피해 = 탱 (대신 받은 사람)</li>
 * </ul>
 * 싸움 밖 (보스 싸움에 든 파티원이 아님) 의 회복 · 막은 피해는 세지 않음.
 */
public final class Contrib {
    private Contrib() {}

    public enum Kind { DAMAGE, HEAL, SHIELD, BUFF, TANK }

    static final Obj C = Parties.PARTY.objOrNull("contrib");
    /** 예산 1 의 회복 = 최대 체력 × SUPPORT_HEAL × 회복 배율 (tools/rune_set.py — 그로브 블레싱 희귀 15초 · 예산 8.75 → 0.1667) */
    public static final double SUPPORT_HEAL = 0.1667 / 8.75;
    /** 위력 · 회복 배율을 볼 룬 계열 (가장 높은 스탯 하나 — best) */
    static final String FAMILY = "body";

    /** 접속을 끊은 사람의 환산 (마지막 값) */
    private static final Map<UUID, Double> FACTOR = new ConcurrentHashMap<>();

    static double overheal() {
        return C == null ? 0.5 : C.numOr("overheal", 0.5);
    }

    static double shieldGrant() {
        return C == null ? 0.5 : C.numOr("shieldGrant", 0.5);
    }

    static void init() {
        RpgHealth.healHook = Contrib::healed;
        RpgHealth.shieldGiver = p -> {
            UUID g = Guards.giverNow(p);
            return g == null ? RpgHealth.NOBODY : g;
        };
        RpgHealth.shieldHook = Contrib::shield;
        RpgHealth.preventHook = Contrib::prevented;
    }

    // ------------------------------------------------------------ 환산

    /** 체력 1 (받는 사람 최대 체력에 대한 비율 1 = 최대 체력만큼) 의 피해 같은 값 — 준 사람의 위력 P ÷ (SUPPORT_HEAL × 회복 배율) */
    public static double factor(ServerPlayer giver) {
        if (giver == null) return 0;
        Map<String, Double> st = RpgStats.effective(giver);
        double p = Runes.runePower(st, FAMILY);
        double scale = Math.max(1, Runes.supportScale(st, FAMILY));
        double f = p / (SUPPORT_HEAL * scale);
        FACTOR.put(giver.getUUID(), f);
        return f;
    }

    static double factor(UUID giver, ServerPlayer online) {
        if (online != null) return factor(online);
        return giver == null ? 0 : FACTOR.getOrDefault(giver, 0.0);
    }

    /** 체력 hp (받는 사람 target 기준) → 피해 같은 값 */
    public static double hpToDamage(UUID giver, ServerPlayer giverOnline, ServerPlayer target, double hp) {
        if (!(hp > 0) || target == null) return 0;
        double max = Math.max(1, RpgHealth.maxOf(target));
        return hp / max * factor(giver, giverOnline);
    }

    /** 지금 효과를 주는 사람 (Tasks.actor — 직업 스킬 · 룬을 쓰는 동안), 없으면 null. -1 = 세지 않음 */
    static ServerPlayer actor(ServerLevel level) {
        int id = Tasks.actor();
        if (id <= 0 || level == null) return null;
        Entity e = level.getEntity(id);
        return e instanceof ServerPlayer sp ? sp : null;
    }

    static ServerPlayer online(ServerPlayer near, UUID id) {
        if (id == null || near == null) return null;
        ServerPlayer p = near.level().getServer().getPlayerList().getPlayer(id);
        return p != null && !p.isRemoved() ? p : null;
    }

    // ------------------------------------------------------------ 훅

    /** RpgHealth.healBy: 준 사람 (Tasks.actor) 의 회복 — 남에게는 넘친 양도 overheal 만큼 */
    static void healed(ServerPlayer target, double amount, double got) {
        if (Tasks.actor() < 0) return;
        ServerPlayer by = actor(target.level());
        if (by == null) return;
        double counted = got + (by != target ? Math.max(0, amount - got) * overheal() : 0);
        if (!(counted > 0)) return;
        Bosses.credit(by.getUUID(), by, target, Kind.HEAL, () -> hpToDamage(by.getUUID(), by, target, counted));
    }

    /** RpgHealth 보호막: 남에게 준 것은 준 양 × shieldGrant + 흡수 × (1 − shieldGrant), 나에게 준 것은 흡수만 (탱) */
    static void shield(ServerPlayer target, UUID giver, double amount, boolean used) {
        if (giver == null || RpgHealth.NOBODY.equals(giver)) return;
        ServerPlayer by = online(target, giver);
        boolean self = giver.equals(target.getUUID());
        double share = self ? (used ? 1 : 0) : (used ? 1 - shieldGrant() : shieldGrant());
        if (!(share > 0)) return;
        Bosses.credit(giver, by, target, self ? Kind.TANK : Kind.SHIELD, () -> hpToDamage(giver, by, target, amount * share));
    }

    /** RpgHealth.onLoss: 막아 준 피해 — 방패 · 내 감소는 탱, 다른 파티원이 건 감소는 버프 */
    static void prevented(ServerPlayer sp, DamageSource source, double shieldSaved, double restSaved, int kind, Guards.Guard guard) {
        if (shieldSaved > 0) Bosses.credit(sp.getUUID(), sp, sp, Kind.TANK, () -> hpToDamage(sp.getUUID(), sp, sp, shieldSaved));
        if (!(restSaved > 0)) return;
        UUID g0 = sp.getUUID();
        if (kind == 0 && guard != null && guard.giver() != null) g0 = guard.giver();
        else if (kind == 2) g0 = strongestCut(sp);
        UUID giver = g0;
        ServerPlayer by = giver.equals(sp.getUUID()) ? sp : online(sp, giver);
        Bosses.credit(giver, by, sp, giver.equals(sp.getUUID()) ? Kind.TANK : Kind.BUFF, () -> hpToDamage(giver, by, sp, restSaved));
    }

    /** 수호 돌입 · 소울본드: guardian 이 ally 의 피해 relieved 를 대신 받음 → 탱 (대신 받은 사람) */
    public static void absorbedFor(ServerPlayer ally, ServerPlayer guardian, double relieved) {
        if (ally == null || guardian == null || !(relieved > 0)) return;
        Bosses.credit(guardian.getUUID(), guardian, ally, Kind.TANK, () -> hpToDamage(guardian.getUUID(), guardian, ally, relieved));
    }

    // ------------------------------------------------------------ 버프 몫

    /** 걸린 받는 피해 − 버프 중 가장 센 것을 건 사람 (모르면 맞은 사람) */
    static UUID strongestCut(ServerPlayer sp) {
        UUID[] best = {sp.getUUID()};
        double[] v = {0};
        java.util.function.BiConsumer<UUID, Double> take = (g, c) -> {
            if (c > v[0]) {
                v[0] = c;
                best[0] = g;
            }
        };
        mmorpg.fabric.rune.RuneKit.supportGivers(sp, false, false, take);
        mmorpg.fabric.rune.RuneGrove.givers(sp, false, take);
        mmorpg.fabric.relic.RelicPassives.hornGivers(sp, false, take);
        return best[0];
    }

    /** 가하는 피해 + 버프를 건 다른 사람들과 세기 (basic = 평타 — 공격 속도 + 도) */
    public record Up(UUID giver, double up) {}

    static List<Up> ups(ServerPlayer attacker, boolean basic) {
        List<Up> out = new ArrayList<>();
        java.util.function.BiConsumer<UUID, Double> take = (g, u) -> {
            if (g != null && !g.equals(attacker.getUUID()) && u > 0) out.add(new Up(g, u));
        };
        mmorpg.fabric.rune.RuneKit.supportGivers(attacker, true, basic, take);
        mmorpg.fabric.rune.RuneGrove.givers(attacker, true, take);
        mmorpg.fabric.relic.RelicPassives.hornGivers(attacker, true, take);
        return out;
    }

    /**
     * Bosses.noteHit: 준 피해 dealt 중 다른 파티원의 버프가 늘린 몫을 그 사람들에게 나눔 (몫 = dealt × up ÷ (1 + 모든 up 의 합)). 돌려줌: 때린 사람에게 남는 피해
     */
    public static double splitDealt(ServerPlayer attacker, double dealt, boolean basic, java.util.function.BiConsumer<Up, Double> give) {
        if (!(dealt > 0) || attacker == null) return dealt;
        List<Up> ups = ups(attacker, basic);
        if (ups.isEmpty()) return dealt;
        double sum = 1;
        for (Up u : ups) sum += u.up();
        double kept = dealt;
        for (Up u : ups) {
            double part = dealt * u.up() / sum;
            kept -= part;
            give.accept(u, part);
        }
        return Math.max(0, kept);
    }
}
