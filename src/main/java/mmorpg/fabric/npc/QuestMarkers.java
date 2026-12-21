package mmorpg.fabric.npc;

import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ChunkAttachment;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import mmorpg.fabric.BedrockText;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * 2026-12-22 NPC 머리 위 큰 표시 (사용자 "어디로 가라고 하는지 잘 안보임" · "퀘스트 완료하면 누구한테 가야하는지 표기 잘보이게"): 작은 입자 대신 그 사람에게만
 * 보이는 큰 글자 — 받을 퀘스트 "!" (노랑) · 반복 의뢰 "!" (하늘) · 보고할 퀘스트 "?" (노랑, 더 큼). 이름표 위에서 천천히 위아래로. 64칸 안의 NPC 를 1초마다 살핌
 * (Npcs.questMark — 퀘스트 쪽이 채움), 바뀐 것만 고침 · 멀어지거나 표시가 없어지면 치움.
 */
public final class QuestMarkers {
    private QuestMarkers() {}

    static final double RANGE = 64;

    static final class Mark extends ElementHolder {
        final UUID owner;
        final TextDisplayElement e = new TextDisplayElement();
        String kind = "";
        long seen;
        int age;
        boolean up;

        Mark(UUID owner) {
            this.owner = owner;
            e.setBillboardMode(Display.BillboardConstraints.CENTER);
            e.setBackground(0);
            e.setDefaultBackground(false);
            e.setShadow(true);
            e.setSeeThrough(false);
            e.setBrightness(Brightness.FULL_BRIGHT);
            e.setViewRange(1.5F);
            addElement(e);
        }

        void set(String k) {
            if (k.equals(kind)) return;
            kind = k;
            String t = switch (k) {
                case "ready" -> "§e§l?";
                case "repeat" -> "§b§l!";
                default -> "§e§l!";
            };
            e.setText(Component.literal(BedrockText.toJava(t)));
            float s = k.equals("ready") ? 3.2F : 2.6F;
            e.setScale(new Vector3f(s, s, s));
        }

        @Override
        public boolean startWatching(ServerGamePacketListenerImpl player) {
            if (!owner.equals(player.getPlayer().getUUID())) return false;
            return super.startWatching(player);
        }

        @Override
        protected void onTick() {
            // 천천히 위아래 (10틱마다 보간 — 패킷은 10틱에 하나)
            if (age++ % 12 == 0) {
                up = !up;
                e.setInterpolationDuration(12);
                e.setTranslation(new Vector3f(0, up ? 0.16F : 0F, 0));
                e.startInterpolationIfDirty();
            }
        }
    }

    /** 사람 UUID → (NPC UUID → 표시) */
    private static final Map<UUID, Map<UUID, Mark>> MARKS = new HashMap<>();

    /** 1초마다 (Npcs 틱) */
    static void tick(MinecraftServer server, long now) {
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            Map<UUID, Mark> mine = MARKS.computeIfAbsent(sp.getUUID(), u -> new HashMap<>());
            List<Mannequin> npcs = sp.level().getEntitiesOfClass(Mannequin.class, sp.getBoundingBox().inflate(RANGE), NpcData::isRpgNpc);
            for (Mannequin npc : npcs) {
                if (!npc.isAlive() || npc.distanceTo(sp) > RANGE) continue;
                String mark = Npcs.questMark.apply(sp, NpcData.key(npc));
                if (mark == null) continue;
                Mark m = mine.get(npc.getUUID());
                if (m == null) {
                    m = new Mark(sp.getUUID());
                    m.set(mark);
                    Vec3 h = npc.getEyePosition();
                    ChunkAttachment.ofTicking(m, sp.level(), new Vec3(h.x, h.y + 1.05, h.z));
                    mine.put(npc.getUUID(), m);
                } else {
                    m.set(mark);
                }
                m.seen = now;
            }
            for (Iterator<Map.Entry<UUID, Mark>> it = mine.entrySet().iterator(); it.hasNext();) {
                Map.Entry<UUID, Mark> en = it.next();
                if (en.getValue().seen != now) {
                    en.getValue().destroy();
                    it.remove();
                }
            }
        }
        // 나간 사람
        for (Iterator<Map.Entry<UUID, Map<UUID, Mark>>> it = MARKS.entrySet().iterator(); it.hasNext();) {
            Map.Entry<UUID, Map<UUID, Mark>> en = it.next();
            if (server.getPlayerList().getPlayer(en.getKey()) != null) continue;
            for (Mark m : en.getValue().values()) m.destroy();
            it.remove();
        }
    }

    /** 서버가 멈춤 */
    static void clear() {
        for (Map<UUID, Mark> m : MARKS.values()) for (Mark k : m.values()) k.destroy();
        MARKS.clear();
    }

    /** 시험용: 이 사람에게 보이는 표시 수 */
    public static int count(ServerPlayer sp) {
        Map<UUID, Mark> mine = MARKS.get(sp.getUUID());
        return mine == null ? 0 : mine.size();
    }
}
