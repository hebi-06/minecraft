package mmorpg.fabric.quest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import mmorpg.core.field.Blueprint;
import mmorpg.core.field.FieldBuild;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.boss.BossKit;
import mmorpg.fabric.boss.BossSky;
import mmorpg.fabric.field.FieldWorld;
import mmorpg.fabric.mob.Monsters;
import mmorpg.fabric.mob.RpgMonster;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.vanilla.Cutscene;
import mmorpg.fabric.vanilla.RigActor;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-19 6장 「맹세」 자리 연출 (사람이 그 자리에 가면 — claude/quest-story-ch5-7.md 6-2 · 6-3 · 사용자 "전초기지부터 다"):
 * <ul>
 * <li>「틈을 여는 헬」 (6-2 — 이야기 자리 목표 scene 8): 6-2 를 받은 사람이 북문 동쪽 망루 꼭대기 (자리표 ch6_watch) 에 오르면 그 사람에게만 밤 · 바람이 멎음 →
 * 연출 (약 25초): 망루에서 목책 너머 눈밭 — 흰 얼굴의 여인 (헬의 환영 hel_phantom · 몸 윤곽에 검보라 빛 — 흔적 1) → 손을 뻗자 허공에 작은 틈 (손등의 금 같은
 * 무늬 — 흔적 2) → 옆얼굴 (뺨에도 같은 무늬 — 흔적 2 · 두 번째) → 틈에서 공허 생물이 쏟아지고 여인은 검보라 연기로 흩어짐 (흔적 1 · 두 번째) · 병사 "헬이다! 헬이
 * 틈을 연다!" → 쏟아진 공허 생물 (해파리 · 추적자 — 한꺼번에 넷까지) 을 잡을 때마다 6-2 를 하나씩 셈. 한 번 본 연출은 다시 틀지 않음 (표 rpg_ch6_phantom — 다시
 * 오르면 물결만). 전초기지에서 멀어지면 (90칸) 그만</li>
 * <li>「망자의 전갈」 (6-3 — scene 1): 6-3 을 받은 사람이 북문 밖 (자리표 ch6_gate) 14칸 안 → 흰 수의의 망자 (눈에 푸른 불 — 공격하지 않음) "다가오지 마라." ·
 * "공허의 냄새가 가장 짙은 자. 여왕께서 이르셨다. 다가오지 마라." → 맥박 한 번 → 재처럼 흩어짐 → 6-3 을 채움 (약 15초 · 한 번 — 끊겨도 다시 가면 채움)</li>
 * </ul>
 * 아무도 흔적을 말하지 않음 (7장 반전의 단서). 흔들림 없음.
 */
public final class Ch6Scenes {
    private Ch6Scenes() {}

    static final String SEEN_PHANTOM = "rpg_ch6_phantom";
    static final String SEEN_MESSENGER = "rpg_ch6_messenger";
    /** 물결: 한꺼번에 있는 공허 생물 수 · 부르는 틈 (틱) · 전초기지에서 이만큼 멀어지면 그만 */
    static final int MAX_ALIVE = 4;
    static final int SPAWN_EVERY = 60;
    static final double LEAVE = 90;
    /** 연출 길이 (틱) */
    static final int PHANTOM = 500;
    static final int MESSENGER = 300;

    static final double[] VIOLET = {0.66, 0.34, 1.0};
    static final double[] PINK = {1.0, 0.31, 0.85};
    static final double[] LIGHT = {1.0, 0.86, 0.98};
    static final double[] DEEP = {0.22, 0.1, 0.36};
    static final double[] ASH = {0.86, 0.86, 0.84};
    static final double[] SOUL = {0.4, 0.86, 1.0};

    /** 6-2 를 지키는 사람: 부른 공허 생물 · 다음 부를 틱 · 연출 중 · 틈 자리 */
    static final class Watch {
        final List<UUID> mobs = new ArrayList<>();
        long next;
        boolean scene;
        Vec3 rift;
    }

    static final Map<UUID, Watch> WATCH = new HashMap<>();
    /** 물결의 공허 생물 → 지키는 사람 */
    static final Map<UUID, UUID> OWNER = new HashMap<>();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Ch6Scenes::tick);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> died(entity));
        Quests.scenePlace = Ch6Scenes::place;
    }

    // ------------------------------------------------------------ 자리

    /** 섬 맵 자리표 (이름 → 자리 — 한 번 셈) */
    private static Map<String, Vec3> marks;

    static Vec3 mark(String id) {
        if (marks == null) {
            Map<String, Vec3> m = new HashMap<>();
            for (Blueprint.Mark k : FieldBuild.build(FieldWorld.terrain()).marks()) m.put(k.id(), new Vec3(k.x(), k.y(), k.z()));
            marks = m;
        }
        return marks.get(id);
    }

    static String status(ServerPlayer p, int step) {
        Quest q = Quests.getQuest(SideQuests.nationId("ch6", step));
        return q == null ? "" : Quests.statusOf(p, q);
    }

    static boolean busy(ServerPlayer p) {
        return Cutscene.watching(p) || p.isSpectator() || !p.isAlive() || !FieldWorld.isField(p.level());
    }

    /** 길 안내 (이야기 자리 목표): 6-2 = 망루 꼭대기 · 6-3 = 북문 밖 */
    static Vec3 place(ServerPlayer p, Quest q) {
        if (p == null || q == null || !FieldWorld.isField(p.level())) return null;
        if (q.id.equals(SideQuests.nationId("ch6", 2))) return mark("ch6_watch");
        if (q.id.equals(SideQuests.nationId("ch6", 3))) return mark("ch6_gate");
        return null;
    }

    static double hdist(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    /** 망루 꼭대기에 서 있는지 */
    static boolean onWatch(ServerPlayer p) {
        Vec3 w = mark("ch6_watch");
        return w != null && hdist(p.position(), w) <= 3.5 && p.getY() >= w.y - 1.5 && p.getY() <= w.y + 4;
    }

    // ------------------------------------------------------------ 영상

    /**
     * 영상 (VanillaProbe scene:ch6_phantom · ch6_messenger — 섬 맵 세계): 그 연출의 자리로 옮기고 100틱 뒤 (땅이 생기게) 틂 (퀘스트 · 셈 없이). 옮긴 때부터 연출 끝
     * (물결 조금) 까지의 틱 — 모르는 이름이면 0
     */
    public static int film(ServerPlayer p, String which) {
        switch (which) {
            case "ch6_phantom" -> {
                Vec3 w = mark("ch6_watch");
                Vec3 ph = mark("ch6_phantom");
                if (w == null || ph == null) return 0;
                BossKit.teleport(p, w, ph.add(0, 1.6, 0));
                Watch wt = new Watch();
                wt.scene = true;
                wt.next = Long.MAX_VALUE;
                WATCH.put(p.getUUID(), wt);
                Tasks.later(100, () -> phantomScene(p, wt, false));
                return 100 + PHANTOM + 120;
            }
            case "ch6_messenger" -> {
                Vec3 g = mark("ch6_gate");
                if (g == null) return 0;
                Vec3 at = g.add(0, 0, 9);
                BossKit.teleport(p, at, g.add(0, 1.6, 0));
                Tasks.later(100, () -> messengerScene(p, false));
                return 100 + MESSENGER;
            }
            default -> {
                return 0;
            }
        }
    }

    // ------------------------------------------------------------ 살피기

    static void tick(MinecraftServer server) {
        long now = Tasks.now();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Watch w = WATCH.get(p.getUUID());
            if (w != null) BossSky.show(p, 18000);
            if (now % 10 != 0) continue;
            try {
                check(p, w, now);
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[ch6] scene check {}", p.getName().getString(), e);
            }
        }
        if (now % 100 == 0) WATCH.keySet().removeIf(id -> {
            if (server.getPlayerList().getPlayer(id) != null) return false;
            OWNER.values().removeIf(id::equals);
            return true;
        });
    }

    static void check(ServerPlayer p, Watch w, long now) {
        if (w != null && w.scene) return;
        if (busy(p)) return;
        // 「망자의 전갈」 (6-3)
        if (status(p, 3).equals("active")) {
            Vec3 g = mark("ch6_gate");
            if (g != null && hdist(p.position(), g) <= 14 && Math.abs(p.getY() - g.y) < 6) {
                if (!p.entityTags().contains(SEEN_MESSENGER)) {
                    p.addTag(SEEN_MESSENGER);
                    messengerScene(p, true);
                } else Quests.sceneStep(p, SideQuests.nationId("ch6", 3), 1);
                return;
            }
        }
        // 「틈을 여는 헬」 (6-2)
        String s2 = status(p, 2);
        if (!s2.equals("active")) {
            if (w != null) stopWatch(p, w, s2.equals("ready"));
            return;
        }
        if (w == null) {
            if (!onWatch(p)) return;
            w = new Watch();
            WATCH.put(p.getUUID(), w);
            Vec3 ph = mark("ch6_phantom");
            w.rift = ph == null ? p.position().add(0, 0, -20) : ph.add(-0.35, 0, 1.8);
            if (!p.entityTags().contains(SEEN_PHANTOM)) {
                // 밤 · 바람이 멎음 → 연출
                w.scene = true;
                p.addTag(SEEN_PHANTOM);
                Notify.title(p, "§5밤의 망루", "§7목책 너머 눈밭을 지켜보라", 10, 50, 20);
                BossKit.play(p.level(), "item.elytra.flying", p.position(), 0.4, 0.4);
                Watch ww = w;
                Tasks.later(50, () -> {
                    if (p.isRemoved() || WATCH.get(p.getUUID()) != ww) return;
                    phantomScene(p, ww, true);
                });
                return;
            }
            w.next = now + 20;
            Notify.title(p, "§5밤의 망루", "§7틈에서 쏟아지는 공허 생물을 막아라", 10, 50, 20);
        }
        // 전초기지에서 멀어지면 그만 (다시 오르면 처음부터 — 잡은 수는 그대로)
        Vec3 camp = mark("npc_27");
        if (camp != null && (hdist(p.position(), camp) > LEAVE || p.getY() < camp.y - 30)) {
            stopWatch(p, w, false);
            return;
        }
        w.mobs.removeIf(id -> {
            Entity e = p.level().getEntity(id);
            boolean gone = e == null || !e.isAlive();
            if (gone) OWNER.remove(id);
            return gone;
        });
        Quest q = Quests.getQuest(SideQuests.nationId("ch6", 2));
        int need = q == null ? 0 : (int) Math.max(0, q.count - Quests.progressOf(p, q));
        if (now >= w.next && w.mobs.size() < Math.min(MAX_ALIVE, need)) {
            w.next = now + SPAWN_EVERY;
            spawnFromRift(p, w, w.mobs.size());
        }
    }

    static void stopWatch(ServerPlayer p, Watch w, boolean done) {
        WATCH.remove(p.getUUID());
        for (UUID id : w.mobs) {
            OWNER.remove(id);
            Entity e = p.level().getEntity(id);
            if (e != null && e.isAlive()) e.discard();
        }
        w.mobs.clear();
        if (done) {
            Notify.notify(p, "§6[메인] §f틈이 닫혔다 · 보르길드에게 돌아가자");
            Vec3 r = w.rift;
            if (r != null) RuneKit.novaRing(p.level(), r, 0.6, 6, VIOLET, LIGHT, Opt.of("life", 0.6));
        }
    }

    /** 물결의 공허 생물이 죽음 → 지키는 사람의 6-2 를 하나 셈 */
    static void died(LivingEntity e) {
        UUID who = OWNER.remove(e.getUUID());
        if (who == null || !(e.level() instanceof ServerLevel level)) return;
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(who);
        if (p == null) return;
        Watch w = WATCH.get(who);
        if (w != null) w.mobs.remove(e.getUUID());
        Quests.sceneStep(p, SideQuests.nationId("ch6", 2), 1);
    }

    /** 틈에서 공허 생물 하나 (해파리 · 추적자 번갈아) — 틈 둘레에서 비집고 나와 목책 쪽을 봄 */
    static RpgMonster spawnFromRift(ServerPlayer p, Watch w, int i) {
        ServerLevel level = p.level();
        Vec3 r = w.rift;
        if (r == null) return null;
        double a = BossKit.random() * Math.PI * 2;
        Vec3 at = new Vec3(r.x + Math.cos(a) * 1.5, r.y, r.z + Math.sin(a) * 1.5);
        RuneKit.rfx2(level, "rift", r.add(0, 1.6, 0), Opt.of("dir", new Vec3(0, 1, 0), "size", 1.6, "life", 1.2, "grow", 0.5, "alpha", 0.95, "fade", 0.35), PINK, LIGHT);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 1, at.z, 30, 0.6, 0.8, 0.6, 0.1);
        BossKit.play(level, "block.end_portal_frame.fill", at, 0.6, 1.2);
        Vec3 gate = mark("ch6_gate");
        Vec3 look = gate != null ? gate : p.position();
        float yaw = (float) Math.toDegrees(Math.atan2(-(look.x - at.x), look.z - at.z));
        RpgMonster m = Monsters.spawnAt(level, i % 2 == 0 ? "void_stalker" : "void_jelly", at, yaw);
        if (m != null) {
            w.mobs.add(m.getUUID());
            OWNER.put(m.getUUID(), p.getUUID());
        }
        return m;
    }

    // ------------------------------------------------------------ 「틈을 여는 헬」

    /** 연출 (약 25초 — PHANTOM 틱). count = 퀘스트를 셈 (영상은 셈 없이 물결만 조금) */
    static void phantomScene(ServerPlayer p, Watch w, boolean count) {
        ServerLevel level = p.level();
        Vec3 W = mark("ch6_watch");
        Vec3 P = mark("ch6_phantom");
        Vec3 G = mark("ch6_gate");
        if (W == null || P == null || G == null) {
            w.scene = false;
            return;
        }
        w.scene = true;
        // 여인은 남쪽 (전초기지) 을 봄 — 오른쪽 = 서쪽 (−x)
        Vec3 fwd = new Vec3(0, 0, 1);
        Vec3 right = new Vec3(-1, 0, 0);
        Vec3 hand = P.add(fwd.scale(0.75)).add(right.scale(0.35)).add(0, 1.45, 0);
        Vec3 rift = P.add(fwd.scale(1.9)).add(right.scale(0.35)).add(0, 1.5, 0);
        w.rift = new Vec3(rift.x, P.y, rift.z);
        Vec3 headP = P.add(0, 1.62, 0);
        RigActor[] hel = new RigActor[1];
        Tasks.later(2, () -> {
            hel[0] = RigActor.spawn(level, P, 0F, new RigActor.Look("/assets/rpg/textures/entity/god/hel_phantom.png", true, null, null, null).bright()).outline(0x9B4DFF);
        });
        // 흔적 1: 몸 윤곽을 따라 번지는 검보라 빛 (내내)
        for (int t = 4; t < 430; t += 5) {
            Tasks.later(t, () -> {
                if (hel[0] == null || !hel[0].alive()) return;
                Vec3 q = P.add((BossKit.random() - 0.5) * 0.9, 0.2 + BossKit.random() * 1.7, (BossKit.random() - 0.5) * 0.6);
                SkillFx.fx(level, "rpg:ember", q, Opt.of("size", 0.45, "life", 0.6, "speed", 0.3, "color", VIOLET, "alpha", 0.9));
            });
        }
        // 2 손을 뻗음 → 허공에 작은 틈 · 손등의 무늬 (흔적 2)
        Tasks.later(112, () -> {
            if (hel[0] != null) hel[0].play("st_reach", 1F);
        });
        for (int t = 130; t < 240; t += 6) {
            Tasks.later(t, () -> SkillFx.fx(level, "rpg:ember", hand.add((BossKit.random() - 0.5) * 0.2, (BossKit.random() - 0.5) * 0.2, 0),
                    Opt.of("size", 0.35, "life", 0.4, "speed", 0.2, "color", PINK, "alpha", 0.95)));
        }
        Tasks.later(150, () -> {
            RuneKit.rfx2(level, "rift", rift, Opt.of("dir", new Vec3(0, 1, 0), "size", 0.9, "life", 14.0, "grow", 0.6, "alpha", 0.95, "fade", 0.2), PINK, LIGHT);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, rift.x, rift.y, rift.z, 40, 0.3, 0.6, 0.3, 0.2);
            BossKit.play(level, "entity.warden.sonic_charge", rift, 1.2, 1.2);
            BossKit.play(level, "block.glass.break", rift, 0.5, 0.8);
        });
        // 3 옆얼굴 — 뺨의 무늬 (흔적 2 · 두 번째) · 낮은 잡음 한 번
        Tasks.later(262, () -> BossKit.play(level, "entity.warden.nearby_closer", headP, 0.6, 0.8));
        // 4 틈에서 쏟아지는 공허 생물 · 여인은 검보라 연기로 흩어짐 (흔적 1 · 두 번째)
        Tasks.later(344, () -> {
            RuneKit.rfx2(level, "rift", rift, Opt.of("dir", new Vec3(0, 1, 0), "size", 2.6, "life", 8.0, "grow", 0.5, "alpha", 0.95, "fade", 0.3), PINK, LIGHT);
            RuneKit.skyFlare(level, rift, 8, VIOLET, LIGHT, Opt.of("life", 0.6));
            BossKit.play(level, "entity.warden.sonic_boom", rift, 0.6, 1.4);
        });
        for (int i = 0; i < MAX_ALIVE; i++) {
            int ii = i;
            Tasks.later(352 + i * 16, () -> {
                if (p.isRemoved()) return;
                if (count && WATCH.get(p.getUUID()) != w) return;
                spawnFromRift(p, w, ii);
            });
        }
        Tasks.later(430, () -> {
            if (hel[0] != null) {
                for (int i = 0; i < 4; i++) SkillFx.fx(level, "rpg:dust", P.add((BossKit.random() - 0.5) * 1.2, 0.4 + i * 0.45, (BossKit.random() - 0.5) * 1.2),
                        Opt.of("size", 2.4, "life", 1.6, "color", DEEP, "alpha", 0.85));
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, P.x, P.y + 1, P.z, 60, 0.4, 0.9, 0.4, 0.05);
                level.sendParticles(ParticleTypes.LARGE_SMOKE, P.x, P.y + 1, P.z, 24, 0.4, 0.8, 0.4, 0.02);
                BossKit.play(level, "entity.illusioner.mirror_move", P, 0.7, 1.0);
                hel[0].remove();
            }
        });
        List<Cutscene.Shot> shots = List.of(
                // 1 망루 앞 (지붕 · 기둥 밖) 에서 목책 너머 눈밭으로 다가감 (달 없는 밤 — 흰 얼굴의 여인)
                new Cutscene.Shot(W.add(-1.0, 1.2, -2.6), W.add(-3.5, -1.0, -9.0), P.add(0, 1.0, 0), P.add(0, 1.3, 0), 120),
                // 2 여인의 손 (오른쪽 앞 — 손등 · 허공의 작은 틈)
                new Cutscene.Shot(P.add(right.scale(2.8)).add(fwd.scale(2.0)).add(0, 1.6, 0), P.add(right.scale(2.3)).add(fwd.scale(1.7)).add(0, 1.55, 0), hand,
                        lerpV(hand, rift, 0.5), 120),
                // 3 옆얼굴 (왼쪽 — 뺨의 무늬)
                new Cutscene.Shot(P.add(right.scale(-1.6)).add(fwd.scale(0.7)).add(0, 1.72, 0), P.add(right.scale(-1.35)).add(fwd.scale(0.6)).add(0, 1.7, 0),
                        headP.add(fwd.scale(0.1)), headP.add(fwd.scale(0.1)), 100),
                // 4 북문과 여인 사이 (옆 높이) 에서 틈 — 쏟아지는 공허 생물 · 흩어지는 여인
                new Cutscene.Shot(lerpV(G, P, 0.45).add(3.4, 2.6, 0), lerpV(G, P, 0.5).add(2.8, 2.2, 0), P.add(0, 1.4, 0), rift.add(0, -0.6, 0), PHANTOM - 340));
        List<Cutscene.Line> lines = List.of(new Cutscene.Line(438, PHANTOM, "병사", "헬이다! 헬이 틈을 연다!"));
        Cutscene.play(level, List.of(p), shots, lines, null);
        Tasks.later(PHANTOM + 2, () -> {
            w.scene = false;
            w.next = Tasks.now() + 40;
            if (!p.isRemoved() && count) Notify.notify(p, "§6[메인] §f목책으로 쏟아지는 공허 생물을 막아라");
        });
    }

    static Vec3 lerpV(Vec3 a, Vec3 b, double k) {
        return new Vec3(a.x + (b.x - a.x) * k, a.y + (b.y - a.y) * k, a.z + (b.z - a.z) * k);
    }

    // ------------------------------------------------------------ 「망자의 전갈」

    /** 연출 (약 15초 — MESSENGER 틱). count = 끝나면 6-3 을 채움 */
    static void messengerScene(ServerPlayer p, boolean count) {
        ServerLevel level = p.level();
        Vec3 G = mark("ch6_gate");
        if (G == null) return;
        Vec3 pp = p.position();
        Vec3 d = flat(pp.subtract(G)); // 망자 → 그 사람
        Vec3 side = new Vec3(-d.z, 0, d.x);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        Vec3 head = G.add(0, 1.62, 0);
        RigActor ghost = RigActor.spawn(level, G, yaw, new RigActor.Look("/assets/rpg/textures/entity/god/messenger.png", false, null, null, null));
        // 눈의 푸른 불
        for (int t = 0; t < 230; t += 6) {
            Tasks.later(t, () -> {
                if (!ghost.alive()) return;
                for (int s = -1; s <= 1; s += 2) {
                    Vec3 e = head.add(d.scale(0.27)).add(side.scale(0.12 * s)).add(0, 0.02, 0);
                    level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, e.x, e.y, e.z, 1, 0.01, 0.01, 0.01, 0.0);
                }
            });
        }
        // 맥박 한 번 (그 사람에게만 들림) · 발밑 검보라 고리
        Tasks.later(200, () -> {
            if (p.isRemoved()) return;
            SkillFx.playFor(p, "entity.warden.heartbeat", 0.9, 1.2);
            RuneKit.novaRing(level, p.position(), 0.5, 4, VIOLET, LIGHT, Opt.of("life", 0.5, "alpha", 0.8));
        });
        // 재처럼 흩어짐: 몸이 조금 주저앉으며 위에서부터 재 → 사라짐 · 바람에 날리는 재
        Tasks.later(222, () -> {
            ghost.scaleTo(0.9F);
            level.sendParticles(ParticleTypes.WHITE_ASH, G.x, G.y + 1.6, G.z, 80, 0.3, 0.3, 0.3, 0.02);
            BossKit.play(level, "block.sand.break", G, 0.5, 1.0);
        });
        Tasks.later(232, () -> {
            level.sendParticles(ParticleTypes.WHITE_ASH, G.x, G.y + 1.0, G.z, 260, 0.4, 0.9, 0.4, 0.03);
            level.sendParticles(ParticleTypes.ASH, G.x, G.y + 1.0, G.z, 120, 0.4, 0.9, 0.4, 0.03);
            level.sendParticles(ParticleTypes.SOUL, G.x, G.y + 1.2, G.z, 18, 0.3, 0.6, 0.3, 0.03);
            for (int i = 0; i < 4; i++) SkillFx.fx(level, "rpg:dust", G.add(0, 0.3 + i * 0.5, 0), Opt.of("size", 2.2, "life", 1.6, "color", ASH, "alpha", 0.85));
            BossKit.play(level, "block.sand.break", G, 0.6, 1.0);
            BossKit.play(level, "particle.soul_escape", G, 0.8, 1.0);
            ghost.remove();
        });
        for (int t = 236; t < 290; t += 4) {
            int tt = t;
            Tasks.later(t, () -> {
                Vec3 q = G.add(side.scale((tt - 236) * 0.06)).add(0, 0.6 + (tt - 236) * 0.02, 0);
                level.sendParticles(ParticleTypes.WHITE_ASH, q.x, q.y, q.z, 24, 0.5, 0.4, 0.5, 0.02);
            });
        }
        List<Cutscene.Shot> shots = List.of(
                // 1 다가가며 — 문 앞의 망자 (가운데 거리 · 어깨 높이)
                new Cutscene.Shot(G.add(d.scale(6.0)).add(side.scale(1.0)).add(0, 1.75, 0), G.add(d.scale(4.4)).add(side.scale(0.8)).add(0, 1.7, 0), head, head, 90),
                // 2 망자의 얼굴 가까이 (똑바로 봄)
                new Cutscene.Shot(head.add(d.scale(1.9)).add(side.scale(0.15)), head.add(d.scale(1.5)).add(side.scale(0.1)), head, head, 110),
                // 3 흩어지는 망자 (조금 물러나)
                new Cutscene.Shot(G.add(d.scale(4.2)).add(side.scale(1.6)).add(0, 1.4, 0), G.add(d.scale(4.6)).add(side.scale(1.8)).add(0, 1.5, 0), G.add(0, 1.1, 0),
                        G.add(0, 0.9, 0), MESSENGER - 200));
        List<Cutscene.Line> lines = List.of(
                new Cutscene.Line(12, 84, "망자", "다가오지 마라."),
                new Cutscene.Line(96, 196, "망자", "공허의 냄새가 가장 짙은 자. 여왕께서 이르셨다. 다가오지 마라."));
        Cutscene.play(level, List.of(p), shots, lines, null);
        if (count) Tasks.later(MESSENGER, () -> {
            if (!p.isRemoved()) Quests.sceneStep(p, SideQuests.nationId("ch6", 3), 1);
        });
    }

    static Vec3 flat(Vec3 v) {
        double n = Math.hypot(v.x, v.z);
        return n < 1e-6 ? new Vec3(0, 0, 1) : new Vec3(v.x / n, 0, v.z / n);
    }
}
