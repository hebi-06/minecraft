package mmorpg.fabric.test;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import mmorpg.core.Weapons;
import mmorpg.fabric.job.JobSkills;
import mmorpg.fabric.job.SpiritLine;
import mmorpg.fabric.vanilla.FpArms;
import mmorpg.fabric.vanilla.VanillaCosmetics;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.phys.Vec3;

/**
 * 2027-01-02 정령술사 줄: 곁에 남는 정령 (1차 하나 · 각성 셋 → 공명) · 정령으로 변신 (반전 — 속성을 갈아입음 · 동화 · 평타로 사람) · 1인칭 정령 앞발의 프레임 수. 스킬의 피해 틱은
 * RpgJobTimingTests (spiritist · elementalist · spiritbrawler).
 */
public final class RpgSpiritTests {
    private static final String ENV = "mmorpg:spirit";
    private static final String ENV2 = "mmorpg:spirit_form";

    private static ServerPlayer caster(GameTestHelper h, String job) {
        RpgJobTests.floor(h);
        ServerPlayer sp = RpgJobTests.jobPlayer(h, job, Map.of("int", 60), 40);
        RpgJobTests.hold(sp, Weapons.weaponFrom("tome", 0, "common"));
        RpgJobTests.home(h, sp);
        return sp;
    }

    private static void cast(GameTestHelper h, ServerPlayer sp, int slot) {
        RpgJobTests.home(h, sp);
        JobSkills.resetCooldowns(sp);
        h.assertTrue(JobSkills.press(sp, slot), "slot " + slot + " cast");
    }

    /** 1차: 끝난 정령은 하나만 곁에 (다른 스킬이면 바뀜) · 마법책 평타가 맞으면 거들어 쏨 */
    @GameTest(environment = ENV, maxTicks = 200)
    public void companion(GameTestHelper h) {
        ServerPlayer sp = caster(h, "spiritist");
        Husk z = RpgJobTests.dummy(h, 4);
        h.runAfterDelay(3, () -> cast(h, sp, 0));
        h.runAfterDelay(50, () -> {
            h.assertTrue(SpiritLine.pals(sp).equals(List.of("fire")), "the fox stays " + SpiritLine.pals(sp));
            Vec3 at = SpiritLine.palSpots(sp).get(0);
            h.assertTrue(at.distanceTo(sp.position()) < 5, "beside the caster " + at.distanceTo(sp.position()));
            cast(h, sp, 3);
        });
        h.runAfterDelay(100, () -> {
            h.assertTrue(SpiritLine.pals(sp).equals(List.of("ice")), "the stag replaces the fox " + SpiritLine.pals(sp));
            h.assertTrue(TestDummies.dealt(z) > 0, "damage");
            RpgJobTests.cleanup(sp);
            h.assertTrue(SpiritLine.pals(sp).isEmpty(), "no companion without the job");
            z.discard();
            RpgGearTests.done(h, sp);
        });
    }

    /** 각성: 서로 다른 정령 셋이 모인 채 직업 스킬을 쓰면 셋이 모두 날아가 터짐 (공명) */
    @GameTest(environment = ENV, maxTicks = 320)
    public void resonance(GameTestHelper h) {
        ServerPlayer sp = caster(h, "elementalist");
        Husk z = RpgJobTests.dummy(h, 4);
        h.runAfterDelay(3, () -> cast(h, sp, 0)); // 불 (30 + 6)
        h.runAfterDelay(50, () -> cast(h, sp, 1)); // 번개 (날아가 내려앉음 20)
        h.runAfterDelay(90, () -> cast(h, sp, 3)); // 얼음 (40 + 8)
        h.runAfterDelay(150, () -> {
            h.assertTrue(SpiritLine.pals(sp).size() == 3, "three spirits " + SpiritLine.pals(sp));
            cast(h, sp, 1);
            h.assertTrue(SpiritLine.pals(sp).isEmpty(), "all three leave for the resonance " + SpiritLine.pals(sp));
        });
        h.runAfterDelay(200, () -> {
            h.assertTrue(SpiritLine.pals(sp).equals(List.of("thunder")), "only the last one stays " + SpiritLine.pals(sp));
            RpgJobTests.cleanup(sp);
            z.discard();
            RpgGearTests.done(h, sp);
        });
    }

    /** 반전: 스킬 동안 그 속성의 몸 (손 숨김) → 다른 속성이면 갈아입음 · 동화 +1, 끝나고 조금 뒤 사람으로 */
    @GameTest(environment = ENV2, maxTicks = 200)
    public void form(GameTestHelper h) {
        ServerPlayer sp = caster(h, "spiritbrawler");
        Husk z = RpgJobTests.dummy(h, 3);
        h.assertTrue(SpiritLine.formOf(sp).isEmpty() && !VanillaCosmetics.handsHidden(sp), "human first");
        h.runAfterDelay(3, () -> {
            cast(h, sp, 0);
            h.assertTrue(SpiritLine.formOf(sp).equals("fire") && VanillaCosmetics.handsHidden(sp) && sp.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY), "fire body " + SpiritLine.formOf(sp));
            h.assertTrue(SpiritLine.syncOf(sp) == 1, "first element " + SpiritLine.syncOf(sp));
        });
        h.runAfterDelay(28, () -> {
            h.assertTrue(SpiritLine.formOf(sp).equals("fire"), "still the spirit in the gap");
            cast(h, sp, 3);
            h.assertTrue(SpiritLine.formOf(sp).equals("ice"), "changed into ice " + SpiritLine.formOf(sp));
            h.assertTrue(SpiritLine.syncOf(sp) == 2, "another element " + SpiritLine.syncOf(sp));
        });
        h.runAfterDelay(120, () -> {
            h.assertTrue(SpiritLine.formOf(sp).isEmpty() && !VanillaCosmetics.handsHidden(sp) && !sp.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY), "human again " + SpiritLine.formOf(sp));
            h.assertTrue(TestDummies.dealt(z) > 0, "damage");
            RpgJobTests.cleanup(sp);
            z.discard();
            RpgGearTests.done(h, sp);
        });
    }

    /** 1인칭 정령 앞발의 정의 (tools/spirit_fp.py) 는 보내는 쿨타임 (FpArms.SPIRIT_TICKS) 과 프레임 수가 같음 */
    @GameTest(maxTicks = 5)
    public void fistFrames(GameTestHelper h) {
        for (Map.Entry<String, Integer> e : FpArms.SPIRIT_TICKS.entrySet()) {
            int n = -1;
            try (InputStream in = RpgSpiritTests.class.getResourceAsStream("/assets/rpg/items/fparm/sp/" + e.getKey() + ".json")) {
                h.assertTrue(in != null, "definition " + e.getKey());
                JsonArray cases = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("model").getAsJsonArray("cases");
                n = cases.get(0).getAsJsonObject().getAsJsonObject("model").getAsJsonArray("entries").size();
            } catch (java.io.IOException x) {
                h.assertTrue(false, e.getKey() + " " + x);
            }
            h.assertTrue(n == e.getValue(), e.getKey() + " frames " + n + " = " + e.getValue());
        }
        h.succeed();
    }
}
