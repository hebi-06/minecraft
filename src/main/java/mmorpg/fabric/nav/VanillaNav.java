package mmorpg.fabric.nav;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import mmorpg.fabric.quest.Quests;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-22 모드 없는 클라이언트의 길 안내 막대 (사용자 "길안내가 안보임" · "어디로 가라고 하는지 잘 안보임"): 모드 클라이언트는 화면 위 화살표 칸 (NavHud) 이 있지만
 * 바닐라는 바닥 빛 화살표 · 빛기둥뿐이었음 → 화면 맨 위 막대 (보스 막대 자리) 에 "할 일 · 화살표 (내가 보는 쪽 기준 여덟 방향) · 거리 · 높이" — 메인 이야기는 노랑,
 * 다른 퀘스트는 초록, 막대 채움 = 퀘스트 진행 (처치 3/10 이면 30%). 글자가 바뀔 때만 보냄. 보스 필드 · 연출 · 갈 곳 없음 · /nav off 면 치움.
 */
public final class VanillaNav {
    private VanillaNav() {}

    static final class Bar {
        final ServerBossEvent event;
        String text = "";
        float progress = -1;
        BossEvent.BossBarColor color;
        /** 위치 막대 (경험치 막대 자리 — locator bar) 의 길 안내 점: 보낸 칸 (null = 없음) · 색 */
        final UUID waypoint = UUID.randomUUID();
        net.minecraft.core.Vec3i point;
        int pointColor;

        Bar(ServerPlayer sp) {
            event = new ServerBossEvent(UUID.randomUUID(), Component.literal(""), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
            event.setDarkenScreen(false);
            event.setPlayBossMusic(false);
            event.setCreateWorldFog(false);
            event.addPlayer(sp);
        }
    }

    private static final Map<UUID, Bar> BARS = new HashMap<>();
    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    /** 지금 막대 글자 (시험용 — 없으면 null) */
    public static String text(ServerPlayer sp) {
        Bar b = BARS.get(sp.getUUID());
        return b == null ? null : b.text;
    }

    /** Nav 틱 (2틱마다 — 모드 없는 사람만): 화면 칸 (hud) 과 같은 것을 막대로 */
    static void tick(ServerPlayer sp, NavNet.NavPayload hud, Quests.NavGoal g) {
        if (hud == null || !hud.visible() || g == null || mmorpg.fabric.vanilla.Cutscene.watching(sp)) {
            hide(sp.getUUID());
            return;
        }
        StringBuilder s = new StringBuilder();
        s.append(g.main() ? "§6§l메인 §r" : "§a§l퀘스트 §r");
        s.append(hud.label());
        if (hud.mode() == NavNet.NavPayload.ARROW && hud.dim().equals(mmorpg.fabric.npc.NpcData.dimId(sp.level()))) {
            Vec3 p = sp.position();
            double dx = hud.x() - p.x;
            double dz = hud.z() - p.z;
            double d = Math.hypot(dx, dz);
            double yaw = Math.toRadians(sp.getYRot());
            double fx = -Math.sin(yaw);
            double fz = Math.cos(yaw);
            double ahead = dx * fx + dz * fz;
            double right = dx * -Math.cos(yaw) + dz * -Math.sin(yaw);
            double rel = Math.atan2(right, ahead);
            int k = (int) Math.floorMod(Math.round(rel / (Math.PI / 4)), 8);
            s.append("  §e§l").append(ARROWS[k]).append(" §r§f").append(d >= 1000 ? String.format(java.util.Locale.ROOT, "%.1fkm", d / 1000) : Math.round(d) + "m");
            double dy = hud.y() - p.y;
            if (Math.abs(dy) >= 6 && d < 160) s.append(dy > 0 ? " §b▲" : " §b▼").append(Math.round(Math.abs(dy)));
        } else if (!hud.tail().isEmpty()) {
            s.append(hud.tail());
        }
        String text = s.toString();
        float progress = g.count() > 0 ? (float) Math.max(0.02, Math.min(1, g.n() / (double) g.count())) : 1F;
        BossEvent.BossBarColor color = g.main() ? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.GREEN;
        Bar b = BARS.computeIfAbsent(sp.getUUID(), u -> new Bar(sp));
        if (!b.event.getPlayers().contains(sp)) b.event.addPlayer(sp);
        if (!text.equals(b.text)) {
            b.text = text;
            b.event.setName(Component.literal(text));
        }
        if (progress != b.progress) {
            b.progress = progress;
            b.event.setProgress(progress);
        }
        if (color != b.color) {
            b.color = color;
            b.event.setColor(color);
        }
        // 위치 막대 점 (바닐라 locator bar — 화면 아래 막대에 목적지 쪽 점, 방향은 클라이언트가 매 프레임)
        if (hud.mode() == NavNet.NavPayload.ARROW && hud.dim().equals(mmorpg.fabric.npc.NpcData.dimId(sp.level()))) {
            net.minecraft.core.Vec3i at = new net.minecraft.core.Vec3i((int) Math.floor(hud.x()), (int) Math.floor(hud.y()), (int) Math.floor(hud.z()));
            int rgb = g.main() ? 0xFFD040 : 0x60E070;
            if (!at.equals(b.point) || rgb != b.pointColor) {
                net.minecraft.world.waypoints.Waypoint.Icon icon = new net.minecraft.world.waypoints.Waypoint.Icon();
                icon.color = java.util.Optional.of(rgb);
                sp.connection.send(b.point == null
                        ? net.minecraft.network.protocol.game.ClientboundTrackedWaypointPacket.addWaypointPosition(b.waypoint, icon, at)
                        : net.minecraft.network.protocol.game.ClientboundTrackedWaypointPacket.updateWaypointPosition(b.waypoint, icon, at));
                b.point = at;
                b.pointColor = rgb;
            }
        } else if (b.point != null) {
            sp.connection.send(net.minecraft.network.protocol.game.ClientboundTrackedWaypointPacket.removeWaypoint(b.waypoint));
            b.point = null;
        }
    }

    /** 막대를 치움 (갈 곳 없음 · 끔 · 나감) */
    static void hide(UUID id) {
        Bar b = BARS.remove(id);
        if (b == null) return;
        if (b.point != null) {
            for (ServerPlayer sp : b.event.getPlayers()) sp.connection.send(net.minecraft.network.protocol.game.ClientboundTrackedWaypointPacket.removeWaypoint(b.waypoint));
        }
        b.event.removeAllPlayers();
    }
}
