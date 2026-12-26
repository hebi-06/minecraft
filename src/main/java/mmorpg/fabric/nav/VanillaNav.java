package mmorpg.fabric.nav;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import mmorpg.fabric.quest.Quests;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-22 모드 없는 클라이언트의 길 안내 (사용자 "길안내가 안보임" · "어디로 가라고 하는지 잘 안보임"): 모드 클라이언트는 화면 위 화살표 칸 (NavHud) 이 있지만
 * 바닐라는 바닥 빛 화살표 · 빛기둥뿐이었음.
 * <ul>
 * <li>방향 (내가 보는 쪽 기준 여덟 — 0 = 앞, 시계 방향) · 거리 · 높이 · 도착 → 오른쪽 퀘스트 판의 한 줄 (QuestTracker · VanillaQuestPanel — 바뀔 때 판을 새로)</li>
 * <li>위치 막대 점 (경험치 막대 자리 — 바닐라 locator bar): 목적지 쪽 점 (메인 노랑 · 그 밖 초록)</li>
 * </ul>
 * 처음 판 (2026-12-22) 의 화면 맨 위 길 안내 막대 (보스 막대 자리 — 할 일 · 화살표 · 거리, 막대 = 진행) 는 없앰 (사용자 "저거 위에 시간표시바도 없애고" — 보스 체력바 위에서
 * 시간 막대처럼 보였음). 보스 필드 · 연출 · 갈 곳 없음 · /nav off 면 치움.
 */
public final class VanillaNav {
    private VanillaNav() {}

    /** 판의 길 안내 한 줄: 방향 (0 ~ 7 · −1 = 화살표 없음 — 글자만) · 거리 글자 · 높이 글자 (▲6 · ▼12 · 없으면 "") · 도착 · 덧붙임 글자 (도착 · 다른 섬 …) */
    public record Hint(int dir, String dist, String height, boolean here, String tail) {
        String text() {
            if (here) return "도착" + (tail.isEmpty() ? "" : " · " + tail);
            return dir < 0 ? tail : ARROWS[dir] + " " + dist + (height.isEmpty() ? "" : " " + height);
        }
    }

    static final class State {
        Hint hint;
        /** 위치 막대 (경험치 막대 자리 — locator bar) 의 길 안내 점: 보낸 칸 (null = 없음) · 색 */
        final UUID waypoint = UUID.randomUUID();
        net.minecraft.core.Vec3i point;
        int pointColor;
        /** 시험 (VanillaProbe.probePin): 판의 길 안내를 Nav 틱이 덮지 않음 */
        boolean pinned;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    /** 지금 길 안내 (판에 넣을 것 — 없으면 null) */
    public static Hint hint(ServerPlayer sp) {
        State s = STATES.get(sp.getUUID());
        return s == null ? null : s.hint;
    }

    /** 지금 길 안내 글자 (시험 · 기록 — 없으면 null) */
    public static String text(ServerPlayer sp) {
        Hint h = hint(sp);
        return h == null ? null : h.text();
    }

    /** Nav 틱 (4틱마다 — 모드 없는 사람만): 화면 칸 (hud) 과 같은 것을 판 · 점으로 */
    static void tick(ServerPlayer sp, NavNet.NavPayload hud, Quests.NavGoal g) {
        State pin = STATES.get(sp.getUUID());
        if (pin != null && pin.pinned) return;
        if (hud == null || !hud.visible() || g == null || mmorpg.fabric.vanilla.Cutscene.watching(sp)) {
            hide(sp.getUUID());
            return;
        }
        State st = STATES.computeIfAbsent(sp.getUUID(), u -> new State());
        boolean here = hud.dim().equals(mmorpg.fabric.npc.NpcData.dimId(sp.level()));
        Hint h;
        String tail = hud.tail().replaceAll("§.", "").trim();
        if (tail.startsWith("·")) tail = tail.substring(1).trim();
        if (hud.mode() == NavNet.NavPayload.HERE) {
            h = new Hint(-1, "", "", true, tail);
        } else if (hud.mode() == NavNet.NavPayload.ARROW && here) {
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
            if (mmorpg.fabric.NetMeter.saver()) d = d >= 100 ? Math.round(d / 10) * 10 : d >= 30 ? Math.round(d / 5) * 5 : d; // 2026-12-26 걸을 때 1m 마다 판을 통째로 다시 보내지 않게
            String dist = d >= 1000 ? String.format(java.util.Locale.ROOT, "%.1fkm", d / 1000) : Math.round(d) + "m";
            double dy = hud.y() - p.y;
            String height = Math.abs(dy) >= 6 && d < 160 ? (dy > 0 ? "▲" : "▼") + Math.round(Math.abs(dy)) : "";
            h = new Hint(k, dist, height, false, "");
        } else {
            // 갈 곳을 모름 · 다른 섬 (차원) · 제단 없음 … — 글자만
            h = tail.isEmpty() ? null : new Hint(-1, "", "", false, tail);
        }
        boolean changed = !java.util.Objects.equals(h, st.hint);
        st.hint = h;
        if (changed) mmorpg.fabric.quest.QuestTracker.update(sp);
        // 위치 막대 점 (바닐라 locator bar — 화면 아래 막대에 목적지 쪽 점, 방향은 클라이언트가 매 프레임)
        if (hud.mode() == NavNet.NavPayload.ARROW && here) {
            net.minecraft.core.Vec3i at = new net.minecraft.core.Vec3i((int) Math.floor(hud.x()), (int) Math.floor(hud.y()), (int) Math.floor(hud.z()));
            int rgb = g.main() ? 0xFFD040 : 0x60E070;
            if (!at.equals(st.point) || rgb != st.pointColor) {
                net.minecraft.world.waypoints.Waypoint.Icon icon = new net.minecraft.world.waypoints.Waypoint.Icon();
                icon.color = java.util.Optional.of(rgb);
                sp.connection.send(st.point == null
                        ? net.minecraft.network.protocol.game.ClientboundTrackedWaypointPacket.addWaypointPosition(st.waypoint, icon, at)
                        : net.minecraft.network.protocol.game.ClientboundTrackedWaypointPacket.updateWaypointPosition(st.waypoint, icon, at));
                st.point = at;
                st.pointColor = rgb;
            }
        } else if (st.point != null) {
            sp.connection.send(net.minecraft.network.protocol.game.ClientboundTrackedWaypointPacket.removeWaypoint(st.waypoint));
            st.point = null;
        }
    }

    /** 길 안내를 치움 (갈 곳 없음 · 끔 · 나감) */
    static void hide(UUID id) {
        State was = STATES.get(id);
        if (was != null && was.pinned) return;
        State st = STATES.remove(id);
        if (st == null) return;
        net.minecraft.server.MinecraftServer server = mmorpg.fabric.quest.Quests.server();
        ServerPlayer sp = server == null ? null : server.getPlayerList().getPlayer(id);
        if (sp != null && st.point != null) sp.connection.send(net.minecraft.network.protocol.game.ClientboundTrackedWaypointPacket.removeWaypoint(st.waypoint));
        if (sp != null && st.hint != null) mmorpg.fabric.quest.QuestTracker.update(sp);
    }

    /** 시험 (VanillaProbe — 모의 세계에는 갈 곳이 없을 수 있음): 이 길 안내를 판에 고정 (null = 풂 — 다음 Nav 틱이 다시 셈) */
    public static void probePin(ServerPlayer sp, Hint h) {
        if (h == null) {
            State st = STATES.get(sp.getUUID());
            if (st != null) st.pinned = false;
            mmorpg.fabric.quest.QuestTracker.update(sp);
            return;
        }
        State st = STATES.computeIfAbsent(sp.getUUID(), u -> new State());
        st.pinned = true;
        st.hint = h;
        mmorpg.fabric.quest.QuestTracker.update(sp);
    }
}
