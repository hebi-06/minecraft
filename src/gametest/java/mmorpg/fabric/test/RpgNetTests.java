package mmorpg.fabric.test;

import java.util.ArrayList;
import java.util.List;
import mmorpg.fabric.NetMeter;
import mmorpg.fabric.mob.RpgMonster;
import mmorpg.fabric.vanilla.VanillaClients;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 2026-12-26 통신 시험: 모드 없는 사람 곁의 사냥터 한 무리 (14마리 · 4 ~ 30칸) 가 5초 동안 보내는 뼈 자세 패킷 수 — 아끼기를 끈 때 (예전) 와 켠 때.
 * 결과는 [net-test] 줄 (사냥터 하나 · 한 사람 몫)
 */
public final class RpgNetTests {
    private static final Logger LOG = LoggerFactory.getLogger("mmorpg-net-test");

    @GameTest(environment = "mmorpg:net", maxTicks = 320)
    public void monsterBonesPackets(GameTestHelper h) {
        ServerPlayer sp = RpgMonsterTests.player(h, 1.5, 2, 1.5, 300);
        sp.getPacketContext().set(VanillaClients.MODDED, false);
        List<RpgMonster> mobs = new ArrayList<>();
        String[] kinds = {"draugr", "boar"};
        for (int i = 0; i < 14; i++) mobs.add(RpgMonsterTests.monster(h, kinds[i % 2], 1.5 + (i % 3) * 2, 2, 5.5 + i * 2, false));
        long[] n = new long[2];
        h.runAfterDelay(40, () -> {
            for (RpgMonster m : mobs) h.assertTrue(mmorpg.fabric.vanilla.VanillaModels.watch(m, sp), "watching " + m);
            NetMeter.saver(false);
            NetMeter.start(100000, s -> {});
        });
        h.runAfterDelay(140, () -> {
            n[0] = NetMeter.calls(sp, ClientboundSetEntityDataPacket.class);
            NetMeter.stop();
            NetMeter.saver(true);
        });
        h.runAfterDelay(160, () -> NetMeter.start(100000, s -> {}));
        h.runAfterDelay(260, () -> {
            n[1] = NetMeter.calls(sp, ClientboundSetEntityDataPacket.class);
            NetMeter.stop();
            for (RpgMonster m : mobs) m.discard();
            LOG.info("[net-test] entity data packets in 5s, 14 mobs: before {} ({}/s) after {} ({}/s)", n[0], n[0] / 5, n[1], n[1] / 5);
            h.assertTrue(n[0] > 500, "bones were sent " + n[0]);
            h.assertTrue(n[1] > 0 && n[1] < n[0] * 0.75, "saver sends less: " + n[0] + " -> " + n[1]);
            h.succeed();
        });
    }
}
