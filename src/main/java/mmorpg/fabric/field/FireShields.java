package mmorpg.fabric.field;

import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ChunkAttachment;
import eu.pb4.polymer.virtualentity.api.elements.BlockDisplayElement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import mmorpg.core.field.FieldFire;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.quest.Quest;
import mmorpg.fabric.quest.Quests;
import mmorpg.fabric.quest.SideQuests;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * 2026-12-19 5-6 「삼켜진 방패」 (claude/quest-story-ch5-7.md — "방패를 걸 때마다 무너진 성벽 한 줄이 한 칸씩 다시 채워진다"): 큰 문 동쪽 바깥 면의 무너진 줄 (방패 12장
 * 자리 — core FieldFire.brokenShield) 을 그 사람에게만 표시 블록으로 다시 채움 (Polymer 가상 표시 엔티티 — 보는 사람 = 주인). 채운 수 = 5-6 진행 (균열 칼날 모은 수 ·
 * 12까지), 5-6 을 끝냈으면 12. 늘 때 (성벽 가까이) 그 방패에 불티 · 망치 소리 · 알림. 다른 사람에게는 무너진 채 (세계 블록은 그대로).
 */
public final class FireShields {
    private FireShields() {}

    /** 보이는 거리 (무너진 줄 가운데에서) */
    static final double SHOW = 180;

    static final Map<UUID, Wall> SHOWN = new HashMap<>();

    /** 그 사람에게만 보이는 채운 방패 n 장 */
    static final class Wall extends ElementHolder {
        final UUID owner;
        final int n;

        Wall(UUID owner, int n, Vec3 anchor) {
            this.owner = owner;
            this.n = n;
            for (int i = 0; i < n; i++) {
                for (FieldFire.Cell c : FieldFire.brokenShield(i)) {
                    BlockDisplayElement e = new BlockDisplayElement(FieldPieces.state(c.block()));
                    e.setTranslation(new Vector3f((float) (c.x() - anchor.x), (float) (c.y() - anchor.y), (float) (c.z() - anchor.z)));
                    e.setViewRange(3F);
                    e.setShadowRadius(0F);
                    addElement(e);
                }
            }
        }

        @Override
        public boolean startWatching(ServerGamePacketListenerImpl player) {
            if (!owner.equals(player.getPlayer().getUUID())) return false;
            return super.startWatching(player);
        }
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(FireShields::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> hide(h.getPlayer().getUUID()));
    }

    /** 방패 i 의 가운데 (바다 쪽 한 겹 · 줄 1 높이) */
    static Vec3 center(int i) {
        List<FieldFire.Cell> cells = FieldFire.brokenShield(i);
        double x = 0;
        double y = 0;
        double z = 0;
        for (FieldFire.Cell c : cells) {
            x += c.x() + 0.5;
            y += c.y() + 0.5;
            z += c.z() + 0.5;
        }
        int k = Math.max(1, cells.size());
        return new Vec3(x / k, y / k, z / k);
    }

    /** 붙일 자리 (가운데 방패의 가운데 칸) */
    static Vec3 anchor() {
        Vec3 c = center(FieldFire.brokenCount() / 2);
        return new Vec3(Math.floor(c.x), Math.floor(c.y), Math.floor(c.z));
    }

    /** 이 사람이 다시 채운 방패 수 (5-6 진행 · 끝냈으면 모두) */
    public static int filled(ServerPlayer p) {
        Quest q = Quests.getQuest(SideQuests.nationId("ch5", 6));
        if (q == null) return 0;
        String s = Quests.statusOf(p, q);
        if (s.equals("done")) return FieldFire.brokenCount();
        if (!s.equals("active") && !s.equals("ready")) return 0;
        // 2026-12-24 모으기 수가 늘어 (QuestPace — 칼날 12 → 25) 방패 열둘을 진행 비율대로 채움
        int n = FieldFire.brokenCount();
        return (int) Math.max(0, Math.min(n, Math.floor(Quests.progressOf(p, q) * n / Math.max(1, q.count))));
    }

    static void tick(MinecraftServer server) {
        long now = Tasks.now();
        if (now % 40 != 7) return;
        Vec3 a = null;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            try {
                ServerLevel level = p.level();
                if (!FieldWorld.isField(level)) {
                    hide(p.getUUID());
                    continue;
                }
                if (a == null) a = anchor();
                boolean near = p.position().distanceTo(a) < SHOW;
                int want = near ? filled(p) : 0;
                Wall w = SHOWN.get(p.getUUID());
                int have = w == null ? 0 : w.n;
                if (want == have) continue;
                hide(p.getUUID());
                if (want > 0 && level.isLoaded(BlockPos.containing(a))) {
                    Wall nw = new Wall(p.getUUID(), want, a);
                    ChunkAttachment.of(nw, level, a);
                    SHOWN.put(p.getUUID(), nw);
                    // 늘었으면 (가까이) 새로 건 방패에 불티 · 망치 소리 · 알림
                    if (have > 0 && want > have && p.position().distanceTo(a) < 120) {
                        for (int i = have; i < want; i++) {
                            Vec3 c = center(i);
                            SkillFx.fx(level, "rpg:ember", c, Opt.of("size", 3.0, "life", 0.8, "speed", 2.0, "color", new double[] {1.0, 0.62, 0.2}, "alpha", 0.9));
                        }
                        SkillFx.play(level, "random.anvil_use", center(want - 1), 0.8, 1.2);
                        Notify.notify(p, "§7무너진 성벽 줄에 방패가 걸렸다 §8(§f" + want + "§8/" + FieldFire.brokenCount() + ")", 80);
                    }
                }
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[fire-shields] {}", p.getName().getString(), e);
            }
        }
    }

    static void hide(UUID id) {
        Wall w = SHOWN.remove(id);
        if (w != null) w.destroy();
    }
}
