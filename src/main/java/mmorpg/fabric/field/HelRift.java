package mmorpg.fabric.field;

import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ChunkAttachment;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import mmorpg.core.field.Blueprint;
import mmorpg.core.field.FieldBuild;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.boss.Arena;
import mmorpg.fabric.boss.BossKit;
import mmorpg.fabric.boss.Bosses;
import mmorpg.fabric.quest.HelActors;
import mmorpg.fabric.rune.RuneMob;
import mmorpg.fabric.vanilla.RigActor;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * 2026-12-20 7장 「망자의 여왕」 대균열 틈 (사용자 카드 "모두에게 늘 (Recommended)" — 헬이 30년 동안 망자의 손으로 붙잡은 틈) · 걀라르 다리의 망자 · 헬:
 * <ul>
 * <li>틈 (섬 맵 자리표 hel_rift — 헬 싸움 원 북쪽 거상 둘 사이, 땅의 갈라진 금은 core FieldHel.rift): 허공의 찢어진 틈 (아이템 표시 — 그림 rpg:story/rift
 *     · 뒤 번짐 rift_halo, 늘 보는 사람 쪽 · 늘 밝게 · 숨 쉬듯 커졌다 작아짐) — Polymer 가상 표시 (청크에 붙음 · 저장하지 않음), 둘레 보랏빛 가루 · 낮은 울림.</li>
 * <li>틈 가장자리를 쥔 거대한 망자의 손 둘 (rpg:story_dead_hand 4.2배 — 앞으로 기울여 쥔 채 버팀) · 틈 밑동을 쥔 작은 손 넷.</li>
 * <li>헬 (rpg:story_hel — 보스 헬 모델 · NPC 32 의 몸): 틈을 등지고 서서 망자의 손으로 틈을 붙잡음 (hold). 헬 보스 필드 싸움 (필드 · 이야기 갈래) · 연출이
 *     헬을 쓰는 동안은 감춤. NPC 32 (마네킹) 는 보이지 않는 큰 맞는 칸 (누르면 대화) — 이름 · 퀘스트 표시는 여기서 헬 머리 위 글로.</li>
 * <li>걀라르 다리 양옆에 늘어선 망자 (자리표 ch7_dead — 뼈 몸 배우 · 6장 망자의 사자 스킨): 공격하지 않고 가까이 온 사람을 고개로 따라 봄 · 눈의 푸른 불.</li>
 * </ul>
 * 사람이 가까이 있을 때만 세우고 (틈 160 · 배우 120 · 다리 72칸), 멀어지면 거둠.
 */
public final class HelRift {
    private HelRift() {}

    static final double SHOW = 160;
    static final double ACTORS = 120;
    static final double BRIDGE = 72;
    static final double LOOK = 14;
    static final int LIFE = 20 * 60 * 60;
    /** 틈 크기 · 아래 끝 높이 (땅 위 칸) */
    public static final double RIFT_W = 8.0;
    public static final double RIFT_H = 22.0;
    public static final double RIFT_Y = 1.4;
    /** 큰 손 크기 (배) · 틈 가운데에서 옆 거리 */
    static final double BIG = 5.2;
    /**
     * 거대한 손의 밑동 (틈에서 옆으로) — 30° 눕힌 팔 (edge) 의 갈고리 손가락 끝이 안쪽 9.7 · 높이 8.7 (5.2배): 두 손이 원 쪽에서 아치를 이루며 틈 밑 끝을 함께
     * 움켜쥠 — 헬을 감싸는 아치 (CI 50590573196 사진첩 · 「망자의 여왕」 영상에서 확인)
     */
    static final double BIG_SIDE = 9.4;
    static final double[] VIOLET = {0.66, 0.34, 1.0};

    static Holder holder;
    static ServerLevel level;
    static final RuneMob[] big = new RuneMob[2];
    static final List<RuneMob> small = new ArrayList<>();
    static RuneMob hel;
    static final List<RigActor> dead = new ArrayList<>();
    /** 연출 · 싸움이 헬을 쓰는 동안 (> 0) — 헬 배우 · 이름 글을 감춤 */
    public static int helUsers;
    /** 만든 수 (시험) */
    public static int built;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(HelRift::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> clear());
    }

    // ------------------------------------------------------------ 자리

    private static Map<String, List<Blueprint.Mark>> marks;

    static List<Blueprint.Mark> marks(String id) {
        if (marks == null) {
            Map<String, List<Blueprint.Mark>> m = new HashMap<>();
            for (Blueprint.Mark k : FieldBuild.build(FieldWorld.terrain()).marks()) m.computeIfAbsent(k.id(), x -> new ArrayList<>()).add(k);
            marks = m;
        }
        return marks.getOrDefault(id, List.of());
    }

    public static Vec3 mark(String id) {
        List<Blueprint.Mark> l = marks(id);
        return l.isEmpty() ? null : new Vec3(l.get(0).x(), l.get(0).y(), l.get(0).z());
    }

    /** 틈 밑 가운데 (땅 위 첫 칸) */
    public static Vec3 riftAt() {
        return mark("hel_rift");
    }

    /** 헬이 서는 자리 (NPC 32) */
    public static Vec3 helAt() {
        return mark("npc_32");
    }

    /** 틈의 가운데 (허공) */
    public static Vec3 riftCenter() {
        Vec3 r = riftAt();
        return r == null ? null : r.add(0, RIFT_Y + RIFT_H / 2 - 1, 0);
    }

    static double hdist(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    /** 헬 보스 필드에 싸움이 있는지 (필드 헬 · 이야기 갈래) */
    public static boolean fighting() {
        for (Arena.Altar a : Arena.altars()) if (a.field && "hel".equals(a.key) && Bosses.encounterAt(a) != null) return true;
        return false;
    }

    /** 헬 배우를 지금 감추는지 */
    public static boolean helHidden() {
        return helUsers > 0 || fighting();
    }

    // ------------------------------------------------------------ 틱

    static void tick(MinecraftServer server) {
        long now = Tasks.now();
        if (now % 20 == 7) refresh(server);
        if (level == null) return;
        Vec3 r = riftAt();
        if (holder != null && r != null && now % 2 == 0) riftAmbient(r, now);
        if (!dead.isEmpty() && now % 4 == 1) deadLook(now);
        if (hel != null && hel.alive() && now % 6 == 0) HelActors.realAura(level, hel.pos());
    }

    static void refresh(MinecraftServer server) {
        Vec3 r = riftAt();
        Vec3 bs = mark("ch7_bridge_s");
        Vec3 bn = mark("ch7_bridge_n");
        if (r == null) return;
        ServerLevel lv = null;
        boolean nearRift = false;
        boolean nearActors = false;
        boolean nearBridge = false;
        Vec3 bc = bs != null && bn != null ? bs.add(bn).scale(0.5) : null;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!(p.level() instanceof ServerLevel pl) || !FieldWorld.isField(pl)) continue;
            double d = hdist(p.position(), r);
            if (d < SHOW) {
                nearRift = true;
                lv = pl;
            }
            if (d < ACTORS) nearActors = true;
            if (bc != null && hdist(p.position(), bc) < BRIDGE) {
                nearBridge = true;
                lv = pl;
            }
        }
        if (lv != null) level = lv;
        if (level == null) return;
        if (nearRift && holder == null) {
            holder = new Holder();
            ChunkAttachment.ofTicking(holder, level, r.add(0, RIFT_Y, 0));
            built++;
        } else if (!nearRift && holder != null) {
            holder.destroy();
            holder = null;
        }
        if (nearActors) ensureActors(r);
        else clearActors();
        if (nearBridge) ensureDead();
        else clearDead();
        if (holder != null) holder.label();
    }

    // ------------------------------------------------------------ 손 · 헬

    static void ensureActors(Vec3 r) {
        for (int i = 0; i < 2; i++) {
            if (big[i] != null && big[i].alive()) continue;
            int side = i == 0 ? -1 : 1;
            Vec3 at = r.add(side * BIG_SIDE, -1.6, 0);
            big[i] = mmorpg.fabric.rune.RuneMob.spawn(HelActors.HAND, level, at, new Vec3(-side, 0, 0), LIFE, BIG, true);
            if (big[i] != null) HelActors.handAnim(big[i], "edge");
        }
        small.removeIf(m -> !m.alive());
        if (small.isEmpty()) {
            double[][] spots = {{-2.2, 1.6, 1.0}, {2.4, -1.2, 1.15}, {-1.4, -2.6, 0.9}, {1.6, 2.4, 1.0}};
            for (double[] s : spots) {
                Vec3 at = r.add(s[0], -0.4, s[1]);
                Vec3 face = new Vec3(-s[0], 0, -s[1]).normalize();
                RuneMob m = mmorpg.fabric.rune.RuneMob.spawn(HelActors.HAND, level, at, face, LIFE, s[2], true);
                if (m != null) {
                    HelActors.handAnim(m, "hold");
                    small.add(m);
                }
            }
        }
        Vec3 h = helAt();
        if (h == null) return;
        boolean hide = helHidden();
        if (hide) {
            if (hel != null) {
                hel.discard();
                hel = null;
            }
        } else if (hel == null || !hel.alive()) {
            hel = HelActors.hel(level, false, h, new Vec3(0, 0, 1), LIFE);
            if (hel != null) HelActors.hold(hel, "hold");
        }
        helNpc(h, hide);
    }

    /** NPC 32 (헬 — 보이지 않는 큰 맞는 칸): 감출 때는 이름도 숨김 (누르면 그래도 대화) */
    static void helNpc(Vec3 h, boolean hide) {
        Mannequin npc = mmorpg.fabric.quest.MainNpcs.findMainNpc(level.getServer(), "main_32");
        if (npc == null) return;
        if (!npc.isInvisible()) npc.setInvisible(true);
        if (npc.isCustomNameVisible()) npc.setCustomNameVisible(false);
    }

    static void clearActors() {
        for (int i = 0; i < 2; i++) {
            if (big[i] != null) big[i].discard();
            big[i] = null;
        }
        for (RuneMob m : small) m.discard();
        small.clear();
        if (hel != null) hel.discard();
        hel = null;
    }

    /** 연출이 헬 배우를 잠깐 씀 (감춤 — 끝나면 release) */
    public static void borrow() {
        helUsers++;
        if (hel != null) {
            hel.discard();
            hel = null;
        }
    }

    public static void release() {
        helUsers = Math.max(0, helUsers - 1);
    }

    // ------------------------------------------------------------ 다리의 망자

    static void ensureDead() {
        if (!dead.isEmpty()) {
            dead.removeIf(a -> !a.alive());
            if (!dead.isEmpty()) return;
        }
        for (Blueprint.Mark m : marks("ch7_dead")) {
            Vec3 at = new Vec3(m.x(), m.y(), m.z());
            float yaw = switch (m.facing()) {
                case "east" -> -90F;
                case "west" -> 90F;
                case "north" -> 180F;
                default -> 0F;
            };
            RigActor a = RigActor.spawn(level, at, yaw, new RigActor.Look("/assets/rpg/textures/entity/god/messenger.png", false, null, null, null));
            dead.add(a);
        }
    }

    static void clearDead() {
        for (RigActor a : dead) a.remove();
        dead.clear();
    }

    /** 망자가 가까운 사람을 고개로 따라 봄 (몸은 그대로) · 눈의 푸른 불 */
    static void deadLook(long now) {
        List<ServerPlayer> ps = level.players();
        for (RigActor a : dead) {
            if (!a.alive()) continue;
            Vec3 head = a.position().add(0, 1.62, 0);
            ServerPlayer best = null;
            double bd = LOOK * LOOK;
            for (ServerPlayer p : ps) {
                if (p.isSpectator()) continue;
                double d = p.distanceToSqr(head);
                if (d < bd) {
                    bd = d;
                    best = p;
                }
            }
            if (best == null) {
                a.look(0F, 0F);
            } else {
                Vec3 to = best.getEyePosition().subtract(head);
                float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
                float rel = net.minecraft.util.Mth.wrapDegrees(yaw - a.yaw());
                rel = Math.max(-75F, Math.min(75F, rel));
                float pitch = (float) -Math.toDegrees(Math.atan2(to.y, Math.hypot(to.x, to.z)));
                a.look(rel, Math.max(-30F, Math.min(30F, pitch)));
            }
            if (now % 12 == 1) {
                double yr = Math.toRadians(a.yaw());
                Vec3 f = new Vec3(-Math.sin(yr), 0, Math.cos(yr));
                Vec3 side = new Vec3(-f.z, 0, f.x);
                for (int s = -1; s <= 1; s += 2) {
                    Vec3 e = head.add(f.scale(0.27)).add(side.scale(0.12 * s)).add(0, 0.02, 0);
                    level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, e.x, e.y, e.z, 1, 0.01, 0.01, 0.01, 0.0);
                }
            }
        }
    }

    // ------------------------------------------------------------ 틈 둘레

    static final DustParticleOptions DUST = new DustParticleOptions(0xA857FF, 1.6F);
    static final DustParticleOptions PINK = new DustParticleOptions(0xFF4FD8, 1.2F);

    static void riftAmbient(Vec3 r, long now) {
        double y0 = r.y + RIFT_Y;
        for (int i = 0; i < 2; i++) {
            double t = BossKit.random();
            double y = y0 + t * RIFT_H;
            double w = RIFT_W * 0.45 * Math.pow(Math.sin(Math.PI * t), 0.85);
            double x = r.x + (BossKit.random() < 0.5 ? -w : w) + (BossKit.random() - 0.5) * 0.6;
            level.sendParticles(BossKit.random() < 0.6 ? DUST : PINK, x, y, r.z + (BossKit.random() - 0.5) * 0.8, 1, 0.05, 0.1, 0.05, 0.0);
        }
        if (now % 6 == 0) level.sendParticles(ParticleTypes.REVERSE_PORTAL, r.x, y0 + RIFT_H * 0.5, r.z, 6, RIFT_W * 0.25, RIFT_H * 0.3, 0.4, 0.02);
        if (now % 10 == 0) level.sendParticles(ParticleTypes.SCULK_SOUL, r.x, r.y + 0.3, r.z, 2, 2.0, 0.1, 3.0, 0.01);
        if (now % 120 == 0) BossKit.play(level, "block.portal.ambient", r.add(0, RIFT_H * 0.5, 0), 0.6, 0.55);
        if (now % 160 == 40) BossKit.play(level, "entity.warden.heartbeat", r.add(0, 2, 0), 0.5, 0.6);
    }

    // ------------------------------------------------------------ 허공의 틈 (표시)

    static ItemStack stack(String model) {
        ItemStack s = new ItemStack(Items.PAPER);
        s.set(DataComponents.ITEM_MODEL, Mmorpg.rpg("story/" + model));
        return s;
    }

    static final class Holder extends ElementHolder {
        final ItemDisplayElement tear;
        final ItemDisplayElement tear2;
        final ItemDisplayElement halo;
        final TextDisplayElement name;
        int age;

        Holder() {
            // 겹 (보는 쪽 앞뒤로 조금씩 — 같은 판이면 깜빡임): 번짐은 뒤 (손 · 헬을 흐리지 않게) · 안쪽 틈은 조금 앞
            halo = element(stack("rift_halo"), RIFT_W * 2.6, RIFT_H * 1.25, RIFT_H * 0.5, -0.7);
            tear = element(stack("rift"), RIFT_W, RIFT_H, RIFT_H * 0.5, 0);
            tear2 = element(stack("rift"), RIFT_W * 0.72, RIFT_H * 0.82, RIFT_H * 0.5, 0.06);
            name = new TextDisplayElement();
            name.setBillboardMode(Display.BillboardConstraints.CENTER);
            name.setBrightness(Brightness.FULL_BRIGHT);
            name.setViewRange(1.2F);
            name.setShadow(true);
            name.setText(Component.empty());
            addElement(halo);
            addElement(tear);
            addElement(tear2);
            addElement(name);
        }

        ItemDisplayElement element(ItemStack s, double w, double h, double up, double toward) {
            ItemDisplayElement e = new ItemDisplayElement(s);
            e.setBillboardMode(Display.BillboardConstraints.VERTICAL);
            e.setBrightness(Brightness.FULL_BRIGHT);
            e.setViewRange(6F);
            e.setDisplaySize((float) Math.max(w, h) * 1.5F, (float) h * 1.5F);
            e.setShadowRadius(0F);
            e.setScale(new Vector3f((float) w, (float) h, 0.6F));
            // 보는 쪽 판 (billboard) 안에서의 옮김: +z 가 보는 사람 쪽
            e.setTranslation(new Vector3f(0, (float) up, (float) toward));
            e.setInterpolationDuration(30);
            return e;
        }

        /** 헬 머리 위 이름 (NPC 32 의 이름 · 퀘스트 표시 — 헬을 감추면 숨김) */
        void label() {
            Vec3 h = helAt();
            Vec3 r = riftAt();
            if (h == null || r == null || level == null) return;
            Mannequin npc = mmorpg.fabric.quest.MainNpcs.findMainNpc(level.getServer(), "main_32");
            Component c = npc == null || helHidden() || hel == null ? Component.empty() : npc.getCustomName();
            name.setText(c == null ? Component.empty() : c);
            Vec3 off = h.subtract(r.add(0, RIFT_Y, 0));
            name.setTranslation(new Vector3f((float) off.x, (float) off.y + 5.9F, (float) off.z));
        }

        @Override
        protected void onTick() {
            age++;
            // 숨 쉬듯: 30틱마다 조금 커졌다 작아짐 (보간) — 안쪽 틈은 엇박
            if (age % 30 == 1) {
                boolean in = (age / 30) % 2 == 0;
                double k = in ? 1.04 : 0.97;
                tear.setScale(new Vector3f((float) (RIFT_W * k), (float) (RIFT_H * (in ? 1.015 : 0.99)), 0.6F));
                tear2.setScale(new Vector3f((float) (RIFT_W * 0.72 * (in ? 0.95 : 1.05)), (float) (RIFT_H * 0.82), 0.6F));
                halo.setScale(new Vector3f((float) (RIFT_W * 2.6 * (in ? 1.08 : 0.94)), (float) (RIFT_H * 1.25), 0.6F));
                tear.startInterpolationIfDirty();
                tear2.startInterpolationIfDirty();
                halo.startInterpolationIfDirty();
            }
        }
    }

    // ------------------------------------------------------------ 치우기

    public static void clear() {
        if (holder != null) holder.destroy();
        holder = null;
        clearActors();
        clearDead();
        level = null;
        helUsers = 0;
    }
}
