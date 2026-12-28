package mmorpg.fabric.test;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import mmorpg.core.RuneBreak;
import mmorpg.core.Runes;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.RpgPlayers;
import mmorpg.fabric.rune.RuneAwaken;
import mmorpg.fabric.rune.RuneCast;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 2026-12-28 돌파 다양화 (3돌 특성 · 6돌 각성 — RuneAwaken): 영웅 · 초월 새 룬을 차례로 앞 3칸 과녁 하나에 0돌 · 6돌로 써서 받은 피해를 잼 (과녁은 밀려나지 않게
 * 밀쳐냄 저항 1 — 시간 측정 RpgRuneTimingTests 와 같은 틀). 확인: 6돌의 받은 피해 ÷ (위력 × 계수 × 6돌 총 배율 RuneBreak.total) 이 0돌의 비율과 같음
 * (0돌에 다 맞은 룬은 ±3% — 각성 모듈이 그 몫을 다 넣음, 몇 타 빗나간 룬은 0돌 비율의 85% 이상), 피해 모듈이 있는 룬은 모듈 피해가 들어감
 * (RuneAwaken.moduleHits). 결과는 로그 [rune-awaken]
 */
public final class RpgRuneAwakenTests {
    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-rune-awaken");
    private static final int QUIET = 100;
    private static final int NONE = 200;
    private static final int MAX = 440;

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer sp = h.makeMockServerPlayerInLevel();
        try {
            Method m = ServerGamePacketListenerImpl.class.getDeclaredMethod("markClientLoaded");
            m.setAccessible(true);
            m.invoke(sp.connection);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("cannot mark mock player loaded", e);
        }
        sp.setGameMode(GameType.SURVIVAL);
        RpgPlayers.onJoin(sp);
        return sp;
    }

    private static void clearStrays(GameTestHelper h, net.minecraft.world.entity.Entity... keep) {
        var box = new net.minecraft.world.phys.AABB(h.absoluteVec(new Vec3(-14, -4, -14)), h.absoluteVec(new Vec3(30, 12, 30)));
        java.util.Set<net.minecraft.world.entity.Entity> own = java.util.Set.of(keep);
        for (net.minecraft.world.entity.Mob m : h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, box,
                e -> !own.contains(e) && e instanceof net.minecraft.world.entity.monster.Enemy)) {
            m.discard();
        }
    }

    private static Husk dummy(GameTestHelper h) {
        Husk m = TestDummies.make(h.spawnWithNoFreeWill(EntityTypes.HUSK, 1.5F, 2F, 4.5F));
        m.setYRot(180F);
        m.setYHeadRot(180F);
        m.setYBodyRot(180F);
        m.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        m.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 20 * 600, 0, false, false));
        return m;
    }

    /** 차례로 재는 상태 (룬마다 0돌 → 6돌) */
    private static final class Probe {
        final List<Runes.Rune> runes = new ArrayList<>();
        int idx;
        int lv;
        boolean measuring;
        final List<String> failures = new ArrayList<>();
        long t0;
        int first = -1;
        int last = -1;
        double prev;
        double want;
        double ratio0 = -1;
        int mods0;
        boolean cast;
        Husk z;
    }

    /** 6돌의 기대 피해 (위력 × 계수 × 총 배율 × 피해 배율 — 평타 강화 룬은 각성 몫만, 6돌 한 번 더 (echo) 는 더함) */
    private static double want(ServerPlayer sp, Runes.Rune r, int lv) {
        double P = RuneCast.power(sp, r.family()) * RuneBreak.coef(lv) * Runes.damageScale(r);
        boolean strike = r.def().truthy("bonus") && !r.def().truthy("mult");
        double total = RuneBreak.total(r, lv);
        if (strike) return lv == 0 ? 0 : P * RuneBreak.share(r, lv) * total;
        RuneBreak.Extra ex = RuneBreak.extraFor(r, lv);
        double echo = ex != null && "echo".equals(ex.type()) ? ex.mult() : 0;
        return P * total * (1 + echo);
    }

    /** 이 등급의 돌파가 있는 룬 (한정 · 무기 전용 빼고 — 계열 차례) 중 part 번째 반 (0 · 1) */
    private static List<Runes.Rune> runesOf(String grade, int part) {
        List<Runes.Rune> all = new ArrayList<>();
        for (String f : Runes.ALL_FAMILIES) {
            if (Runes.LIMITED_ORDER.contains(f) || Runes.weaponOnly(f) != null) continue;
            Runes.Rune r = Runes.parseRune(Runes.runeId(f, grade));
            if (r != null && RuneBreak.awakened(r)) all.add(r);
        }
        int half = (all.size() + 1) / 2;
        return part == 0 ? all.subList(0, half) : all.subList(half, all.size());
    }

    private static void probe(GameTestHelper h, String grade, int part) {
        for (int x = 0; x < 10; x++) for (int z = 0; z < 10; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        ServerPlayer sp = player(h);
        sp.setExperienceLevels(40);
        RpgPlayers.checkLevelUp(sp);
        for (String s : new String[] {"str", "dex", "vit", "int"}) RpgPlayers.setStat(sp, s, 120);
        Probe p = new Probe();
        p.runes.addAll(runesOf(grade, part));
        h.assertTrue(p.runes.size() >= 8, grade + " runes " + p.runes.size());
        h.succeedWhen(() -> {
            long now = h.getTick();
            if (now < 3) throw h.assertionException("loading");
            if (!p.measuring) {
                if (p.idx >= p.runes.size()) {
                    h.getLevel().getServer().getPlayerList().remove(sp);
                    h.assertTrue(p.failures.isEmpty(), grade + " " + part + " awaken: " + String.join(" / ", p.failures));
                    return;
                }
                Runes.Rune r = p.runes.get(p.idx);
                Vec3 at = h.absoluteVec(new Vec3(1.5, 2, 1.5));
                sp.snapTo(at.x, at.y, at.z, 0F, 0F);
                sp.setDeltaMovement(Vec3.ZERO);
                sp.removeAllEffects();
                RpgHealth.healFull(sp);
                RuneCast.resetCooldowns(sp);
                mmorpg.fabric.rune.RuneMarks.testClear();
                p.z = dummy(h);
                clearStrays(h, p.z);
                sp.lookAt(EntityAnchorArgument.Anchor.EYES, p.z.getEyePosition());
                p.want = want(sp, r, p.lv);
                p.mods0 = RuneAwaken.moduleHits;
                p.cast = RuneCast.castRune(sp, r, false, p.lv);
                p.t0 = now + Runes.castAddTicks(r);
                p.first = -1;
                p.last = -1;
                p.prev = 0;
                p.measuring = true;
                throw h.assertionException("measuring");
            }
            int t = (int) (now - p.t0);
            double d = TestDummies.dealt(p.z);
            if (d > p.prev + 1e-9) {
                if (p.first < 0) p.first = t;
                p.last = t;
                p.prev = d;
            }
            boolean done = t >= MAX || (p.first >= 0 && t - p.last >= QUIET) || (p.first < 0 && t >= NONE) || !p.cast && t >= 5;
            if (!done) throw h.assertionException("measuring " + t);
            Runes.Rune r = p.runes.get(p.idx);
            String id = r.family() + "." + r.grade() + "@" + p.lv;
            double ratio = p.want > 0 ? p.prev / p.want : -1;
            int mods = RuneAwaken.moduleHits - p.mods0;
            LOG.info("[rune-awaken] {} {} cast={} first={} last={} dealt={} want={} ratio={} modules={} last={}", id, r.def().strOrNull("fn"), p.cast, p.first,
                    p.last, String.format(Locale.ROOT, "%.1f", p.prev), String.format(Locale.ROOT, "%.1f", p.want), String.format(Locale.ROOT, "%.3f", ratio), mods,
                    RuneAwaken.lastModule);
            double vuln = r.def().numOr("vuln", 0);
            if (!p.cast) p.failures.add(id + " not cast");
            else if (p.lv == 0) {
                p.ratio0 = ratio;
            } else if (p.want > 0) {
                // 신성 (성기사 계열) 은 언데드 과녁에 본 타격만 ×1.5 — 각성 모듈은 그대로라 0돌 비율과 조금 다름 → 넉넉히
                boolean lenient = p.ratio0 >= 0 && p.ratio0 < 0.98 || "holy".equals(r.family());
                if (!lenient) {
                    if (ratio < 0.97 || ratio > 1.03 * (1 + vuln))
                        p.failures.add(id + " dealt " + Math.round(p.prev) + " vs " + Math.round(p.want) + " (ratio " + String.format(Locale.ROOT, "%.3f", ratio) + ")");
                } else if (ratio < p.ratio0 * 0.85) {
                    p.failures.add(id + " partial " + String.format(Locale.ROOT, "%.3f", ratio) + " < 0돌 " + String.format(Locale.ROOT, "%.3f", p.ratio0) + " × 0.85");
                }
                boolean damageModule = false;
                for (RuneBreak.Mod m : RuneBreak.mods(r, 6)) damageModule |= m.share() > 0;
                if (damageModule && mods <= 0) p.failures.add(id + " no module damage");
            }
            p.z.discard();
            if (p.lv == 0) p.lv = 6;
            else {
                p.lv = 0;
                p.ratio0 = -1;
                p.idx++;
            }
            p.measuring = false;
            throw h.assertionException("next");
        });
    }

    @GameTest(environment = "mmorpg:aw_hero_a", maxTicks = 14000)
    public void awakenHeroA(GameTestHelper h) {
        probe(h, "hero", 0);
    }

    @GameTest(environment = "mmorpg:aw_hero_b", maxTicks = 14000)
    public void awakenHeroB(GameTestHelper h) {
        probe(h, "hero", 1);
    }

    @GameTest(environment = "mmorpg:aw_transcend_a", maxTicks = 14000)
    public void awakenTranscendA(GameTestHelper h) {
        probe(h, "transcend", 0);
    }

    @GameTest(environment = "mmorpg:aw_transcend_b", maxTicks = 14000)
    public void awakenTranscendB(GameTestHelper h) {
        probe(h, "transcend", 1);
    }
}
