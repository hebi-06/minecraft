package mmorpg.fabric.quest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import mmorpg.fabric.FxDisplays;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.boss.Arena;
import mmorpg.fabric.boss.BossKit;
import mmorpg.fabric.boss.BossFields;
import mmorpg.fabric.boss.Bosses;
import mmorpg.fabric.field.FieldWorld;
import mmorpg.fabric.field.HelGate;
import mmorpg.fabric.field.HelRift;
import mmorpg.fabric.mob.Monsters;
import mmorpg.fabric.mob.RpgMonster;
import mmorpg.fabric.motion.MotionSystem;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.rune.RuneMob;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-20 7장 「망자의 여왕」 자리 연출 · 물결 (사용자 카드 "7-1 ~ 7-7 다" — claude/quest-story-ch5-7.md 7장 · claude/ch7-implementation.md):
 * <ul>
 * <li>7-1 「걀라르 다리」 (하랄 31 — 다리 남쪽 어귀): 다리에 올라서면 연출 (약 16초) — 금빛 지붕 아래 양옆에 늘어선 망자 · 다리 가운데에서 망자들의 손에
 *     발목을 잡혀 버둥대는 공허 거수 → 손이 풀리고 거수가 달려옴 → 다리를 건너려는 거수 물결 (북쪽 끝에서 · 둘까지 — 나올 때마다 망자의 손이 잠깐 붙잡음).</li>
 * <li>7-2 「거수의 뿔」 (하랄): 같은 물결의 거수를 잡으면 뿔이 떨어짐 (셋). 7-1 을 끝내면 신전 문이 닫힌 채 보임 (HelGate.close), 7-2 를 끝내면 하랄이 깎은 뿔피리.</li>
 * <li>7-3 「울리는 다리」 (시그리드 30 — 신전 문 앞): 문 앞에서 뿔피리를 불면 문이 열림 (HelGate — 열린 뒤 onOpened 가 7-3 을 채움).</li>
 * <li>7-4 「예언의 마지막 줄」 (시그리드): 7-4 를 진행 중인 사람이 필드 헬 제단을 부르면 이야기 헬 (Bosses.variant → hel_story — 연출은 boss.HelStory).</li>
 * <li>7-6 「등을 맞댐」 (헬 32): 신전 안 (싸움 원) 에 들어서면 헬이 틈을 붙잡고 · 틈에서 공허 거수가 쏟아짐 (셋까지 — 망자의 손이 붙잡아 약해짐) → 둘을 잡으면
 *     연출 (12초 — 등을 맞댄 둘 · "등을 맡기겠다, 인간." "모험가야.") → 다섯을 잡으면 틈이 가라앉음.</li>
 * <li>7-7 「30년 만의 인사」 (헬 → 하랄): 하랄과 말하면 연출 (약 35초) — 다리 저편의 헬 · 30년 동안 건너지 못한 다리를 천천히 건너는 하랄 · 다리 가운데의 인사 ·
 *     처음으로 고개를 숙이는 헬 · 다리 너머 대균열 틈 "저 너머에 아버지가 있다." · 7장 끝.</li>
 * </ul>
 */
public final class Ch7Scenes {
    private Ch7Scenes() {}

    static final String SEEN_BRIDGE = "rpg_ch7_bridge";
    static final String GOT_HORN = "rpg_ch7_horn";
    static final String MOB = "void_behemoth";
    static final int BRIDGE_ALIVE = 2;
    static final int BRIDGE_EVERY = 120;
    static final int BACKS_ALIVE = 3;
    static final int BACKS_EVERY = 90;
    /** 연출 길이 (틱) */
    static final int BRIDGE = 330;
    static final int BACKS = 250;
    static final int GREET = 720;
    /** 「등을 맞댐」 거수의 체력 몫 (망자의 손이 붙잡아 약해짐) */
    static final double BACKS_HP = 0.4;

    static final double[] VIOLET = HelActors.VIOLET;
    static final double[] PINK = HelActors.PINK;
    static final double[] LIGHT = HelActors.LIGHT;
    static final double[] SOUL = HelActors.SOUL;
    static final double[] PALE = HelActors.PALE;

    /** 물결 하나 (다리 · 등을 맞댐) */
    static final class Wave {
        final Set<UUID> mobs = new HashSet<>();
        long next;
        boolean scene;
        /** 등을 맞댐: 헬 배우 · 가운데 · 연출을 본 뒤인지 */
        RuneMob hel;
        Vec3 center;
        boolean backsSeen;
        int killed;
        /** 영상 (퀘스트 없이 — 살피기가 멈추지 않게) */
        boolean film;
        /** 등을 맞댐: 헬이 틈을 붙잡는 자리 (원 북쪽 가장자리) */
        Vec3 home;
        final boolean backs;

        Wave(boolean backs) {
            this.backs = backs;
        }
    }

    static final Map<UUID, Wave> WAVES = new HashMap<>();
    /** 물결 몬스터 → 지키는 사람 */
    static final Map<UUID, UUID> OWNER = new HashMap<>();
    /** 영상 (VanillaProbe): 이 사람이 부르는 헬은 이야기 헬 */
    public static UUID forceStory;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Ch7Scenes::tick);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> died(entity));
        var prevPlace = Quests.scenePlace;
        Quests.scenePlace = (p, q) -> {
            Vec3 v = place(p, q);
            return v != null ? v : prevPlace.apply(p, q);
        };
        var prevOpened = HelGate.onOpened;
        HelGate.onOpened = p -> {
            prevOpened.accept(p);
            Quests.sceneStep(p, SideQuests.nationId("ch7", 3), 1);
        };
        var prevVariant = Bosses.variant;
        Bosses.variant = (p, a) -> {
            String v = variant(p, a);
            return v != null ? v : prevVariant.apply(p, a);
        };
        var prevAcc = Quests.onAccepted;
        Quests.onAccepted = (p, q) -> {
            prevAcc.accept(p, q);
            accepted(p, q);
        };
        var prevFin = Quests.onFinished;
        Quests.onFinished = (p, q) -> {
            prevFin.accept(p, q);
            finished(p, q);
        };
        // 7-6 을 진행 중인 사람 (물결 · 영상 포함) 에게는 신전 (헬 싸움 원) 의 도전 창이 뜨지 않음 — 이야기 물결이 그 자리에서 벌어짐
        var prevSealed = BossFields.sealed;
        BossFields.sealed = (p, a) -> prevSealed.test(p, a) || ("hel".equals(a.key) && atTempleStory(p));
    }

    static String fmt(Vec3 v) {
        return v == null ? "-" : String.format(java.util.Locale.ROOT, "(%.1f %.1f %.1f)", v.x, v.y, v.z);
    }

    /** 신전에서 이야기가 벌어지는 사람 (7-6 진행 중 · 등을 맞댐 물결 · 영상) */
    static boolean atTempleStory(ServerPlayer p) {
        Wave w = WAVES.get(p.getUUID());
        return (w != null && w.backs) || FILMING.contains(p.getUUID()) || status(p, 6).equals("active");
    }

    /** 영상을 찍는 사람 (VanillaProbe — 퀘스트 없이 연출을 틂) */
    static final Set<UUID> FILMING = new HashSet<>();

    // ------------------------------------------------------------ 자리 · 상태

    static Vec3 mark(String id) {
        return HelRift.mark(id);
    }

    static String status(ServerPlayer p, int step) {
        Quest q = Quests.getQuest(SideQuests.nationId("ch7", step));
        return q == null ? "" : Quests.statusOf(p, q);
    }

    static boolean busy(ServerPlayer p) {
        return Cutscene.watching(p) || p.isSpectator() || !p.isAlive() || !FieldWorld.isField(p.level());
    }

    static double hdist(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    static Vec3 flat(Vec3 v) {
        double L = Math.hypot(v.x, v.z);
        return L < 1e-6 ? new Vec3(0, 0, 1) : new Vec3(v.x / L, 0, v.z / L);
    }

    static float yawOf(Vec3 f) {
        return (float) Math.toDegrees(Math.atan2(-f.x, f.z));
    }

    static Vec3 lerpV(Vec3 a, Vec3 b, double k) {
        return new Vec3(a.x + (b.x - a.x) * k, a.y + (b.y - a.y) * k, a.z + (b.z - a.z) * k);
    }

    /** 헬 보스 필드 제단 (이 세계의 것 · 없으면 null) */
    static Arena.Altar helAltar(ServerLevel level) {
        String dim = mmorpg.fabric.npc.NpcData.dimId(level);
        for (Arena.Altar a : Arena.altars()) if (a.field && a.built && "hel".equals(a.key) && a.dim.equals(dim)) return a;
        return null;
    }

    /** 신전 안 (헬 싸움 원) 가운데 · 반지름 */
    static Vec3 temple(ServerLevel level) {
        Arena.Altar a = helAltar(level);
        return a == null ? null : Arena.arenaCenter(a);
    }

    static int templeRadius(ServerLevel level) {
        Arena.Altar a = helAltar(level);
        return a == null ? 24 : Arena.arenaSize(a).radius();
    }

    /** 길 안내 (이야기 자리 목표): 7-1 · 7-2 = 다리 남쪽 어귀 · 7-3 = 신전 문 앞 · 7-6 = 신전 안 */
    static Vec3 place(ServerPlayer p, Quest q) {
        if (p == null || q == null || !FieldWorld.isField(p.level())) return null;
        if (q.id.equals(SideQuests.nationId("ch7", 1)) || q.id.equals(SideQuests.nationId("ch7", 2))) return mark("ch7_bridge_s");
        if (q.id.equals(SideQuests.nationId("ch7", 3))) {
            HelGate.Spot s = HelGate.spot(p);
            return s != null ? s.gateCenter().add(0, -3, 4) : mark("npc_30");
        }
        if (q.id.equals(SideQuests.nationId("ch7", 6))) return temple(p.level());
        return null;
    }

    /** 7-4 를 진행 중인 사람이 필드 헬 제단을 부르면 이야기 헬 */
    static String variant(ServerPlayer p, Arena.Altar a) {
        if (p == null || a == null || !"hel".equals(a.key)) return null;
        if (p.getUUID().equals(forceStory)) return "hel_story";
        return status(p, 4).equals("active") ? "hel_story" : null;
    }

    static void accepted(ServerPlayer p, Quest q) {
        // 7-2 를 받으면 신전 문이 닫힌 채 보임 (7-1 을 끝낼 때 닫았으면 그대로)
        if (q.id.equals(SideQuests.nationId("ch7", 2)) && HelGate.state(p) == null) HelGate.close(p);
    }

    static void finished(ServerPlayer p, Quest q) {
        if (q.id.equals(SideQuests.nationId("ch7", 1)) && HelGate.state(p) == null) HelGate.close(p);
        if (q.id.equals(SideQuests.nationId("ch7", 2))) giveHorn(p);
        if (q.id.equals(SideQuests.nationId("ch7", 7))) Tasks.later(10, () -> {
            if (!p.isRemoved()) greetScene(p);
        });
    }

    /** 하랄이 깎은 거수의 뿔피리 (없으면) */
    static void giveHorn(ServerPlayer p) {
        if (HelGate.hasHorn(p)) return;
        ItemStack h = HelGate.horn();
        if (!p.getInventory().add(h)) p.spawnAtLocation(p.level(), h);
        p.addTag(GOT_HORN);
        Notify.notify(p, "§b[메인] §f하랄이 깎아 준 §b거수의 뿔피리§f를 받았다 §8· §7신전 문 앞에서 불자");
        SkillFx.playFor(p, "item.goat_horn.sound.0", 0.6, 0.9);
    }

    // ------------------------------------------------------------ 영상

    /**
     * 영상 (VanillaProbe scene:ch7_bridge · ch7_backs · ch7_greet — 섬 맵 세계): 그 연출의 자리로 옮기고 100틱 뒤 (땅이 생기게) 틂 (퀘스트 · 셈 없이). 옮긴 때부터
     * 연출 끝까지의 틱 — 모르는 이름이면 0
     */
    public static int film(ServerPlayer p, String which) {
        switch (which) {
            case "ch7_bridge" -> {
                Vec3 s = mark("ch7_bridge_s");
                Vec3 n = mark("ch7_bridge_n");
                if (s == null || n == null) return 0;
                Vec3 d = flat(n.subtract(s));
                BossKit.teleport(p, s.subtract(d.scale(4)), n.add(0, 1.6, 0));
                Wave w = new Wave(false);
                w.scene = true;
                w.film = true;
                w.next = Long.MAX_VALUE;
                WAVES.put(p.getUUID(), w);
                Tasks.later(100, () -> {
                    BossKit.teleport(p, s.add(d.scale(1.5)), n.add(0, 1.6, 0));
                    bridgeScene(p, w, false);
                });
                return 100 + BRIDGE + 140;
            }
            case "ch7_backs" -> {
                Vec3 c = temple(p.level());
                if (c == null) return 0;
                UUID id = p.getUUID();
                FILMING.add(id);
                BossKit.teleport(p, c.add(0, 0, 6), c.add(0, 1.6, -10));
                Tasks.later(100, () -> startBacks(p, true));
                int len = 100 + 160 + BACKS + 160;
                Tasks.later(len + 20, () -> FILMING.remove(id));
                return len;
            }
            case "ch7_greet" -> {
                Vec3 s = mark("ch7_bridge_s");
                Vec3 n = mark("ch7_bridge_n");
                if (s == null || n == null) return 0;
                Vec3 d = flat(n.subtract(s));
                BossKit.teleport(p, s.subtract(d.scale(3)), n.add(0, 1.6, 0));
                Tasks.later(100, () -> greetScene(p));
                return 100 + GREET + 40;
            }
            default -> {
                return 0;
            }
        }
    }

    // ------------------------------------------------------------ 살피기

    static void tick(MinecraftServer server) {
        long now = Tasks.now();
        if (now % 10 != 4) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            try {
                check(p, now);
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[ch7] scene check {}", p.getName().getString(), e);
            }
        }
        if (now % 100 == 4) WAVES.keySet().removeIf(id -> {
            if (server.getPlayerList().getPlayer(id) != null) return false;
            OWNER.values().removeIf(id::equals);
            return true;
        });
    }

    static void check(ServerPlayer p, long now) {
        Wave w = WAVES.get(p.getUUID());
        if (w != null && (w.scene || w.film)) return;
        if (busy(p)) return;
        // 7-3: 뿔피리가 없으면 다시 (잃어버림 · 7-2 를 이 판 전에 끝냄) · 문은 닫힌 채
        if (status(p, 3).equals("active")) {
            if (HelGate.state(p) == null) HelGate.close(p);
            if (HelGate.CLOSED.equals(HelGate.state(p)) && !HelGate.hasHorn(p)) giveHorn(p);
        }
        // 7-1 · 7-2 다리 물결
        String s1 = status(p, 1);
        String s2 = status(p, 2);
        boolean bridge = s1.equals("active") || s2.equals("active");
        if (w != null && !w.backs && !bridge) {
            stop(p, w, s1.equals("ready") || s2.equals("ready"));
            w = null;
        }
        if (bridge) {
            if (s2.equals("active") && HelGate.state(p) == null) HelGate.close(p);
            bridgeCheck(p, w, now, s1.equals("active") ? 1 : 2);
            return;
        }
        // 7-6 등을 맞댐
        boolean backs = status(p, 6).equals("active");
        if (w != null && w.backs && !backs) {
            stop(p, w, status(p, 6).equals("ready"));
            return;
        }
        if (backs) backsCheck(p, w, now);
    }

    static void stop(ServerPlayer p, Wave w, boolean done) {
        WAVES.remove(p.getUUID());
        for (UUID id : w.mobs) {
            OWNER.remove(id);
            Entity e = p.level().getEntity(id);
            if (e != null && e.isAlive()) {
                Vec3 at = e.position();
                p.level().sendParticles(ParticleTypes.SCULK_SOUL, at.x, at.y + 1, at.z, 12, 0.6, 0.6, 0.6, 0.02);
                e.discard();
            }
        }
        w.mobs.clear();
        if (w.backs) {
            if (w.hel != null) {
                Vec3 h = HelRift.helAt();
                RuneMob hel = w.hel;
                if (h != null && hel.alive()) {
                    hel.moveTo(h, 50, 0.6, RuneMob.SMOOTH, true);
                    Tasks.later(52, hel::discard);
                } else hel.discard();
            }
            Tasks.later(54, HelRift::release);
        }
        if (done) {
            if (w.backs) {
                Notify.notify(p, "§6[메인] §f틈이 가라앉았다 · 헬에게 돌아가자");
                Vec3 r = HelRift.riftCenter();
                if (r != null) RuneKit.novaRing(p.level(), r, 1.0, 10, SOUL, PALE, Opt.of("life", 0.8));
            } else Notify.notify(p, "§6[메인] §f다리가 조용해졌다 · 하랄에게 돌아가자");
        }
    }

    /** 물결 몬스터가 죽음 → 지키는 사람의 그 단계를 셈 */
    static void died(LivingEntity e) {
        UUID who = OWNER.remove(e.getUUID());
        if (who == null || !(e.level() instanceof ServerLevel level)) return;
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(who);
        if (p == null) return;
        Wave w = WAVES.get(who);
        if (w != null) w.mobs.remove(e.getUUID());
        Vec3 at = e.position();
        if (w != null && w.backs) {
            w.killed++;
            Quests.sceneStep(p, SideQuests.nationId("ch7", 6), 1);
            // 둘을 잡으면 「등을 맞댐」
            if (!w.backsSeen && w.killed >= 2) {
                w.backsSeen = true;
                Wave ww = w;
                Tasks.later(16, () -> {
                    if (!p.isRemoved() && WAVES.get(p.getUUID()) == ww) backsScene(p, ww, true);
                });
            }
            return;
        }
        if (status(p, 2).equals("active")) {
            hornDrop(p, at);
            Quests.sceneStep(p, SideQuests.nationId("ch7", 2), 1);
        } else Quests.sceneStep(p, SideQuests.nationId("ch7", 1), 1);
    }

    /** 거수의 뿔 (7-2): 쓰러진 거수에서 뿔이 떨어져 그 사람에게 날아감 */
    static void hornDrop(ServerPlayer p, Vec3 at) {
        ServerLevel level = p.level();
        ItemStack horn = HelGate.horn();
        var d = FxDisplays.item(level, at.add(0, 1.4, 0), horn, FxDisplays.of(Vec3.ZERO, new org.joml.Quaternionf(), 0.9), 30,
                FxDisplays.light(15, 15));
        if (d != null) {
            Tasks.later(8, () -> {
                Vec3 to = p.position().add(0, 1.2, 0).subtract(at.add(0, 1.4, 0));
                FxDisplays.move(d, FxDisplays.of(to, new org.joml.Quaternionf().rotateY((float) Math.PI), 0.5), 14);
            });
        }
        SkillFx.fx(level, "rpg:ember", at.add(0, 1.4, 0), Opt.of("size", 0.8, "life", 0.6, "speed", 0.4, "color", PALE, "alpha", 0.9));
        BossKit.play(level, "block.bone_block.break", at, 0.8, 0.8);
    }

    // ------------------------------------------------------------ 7-1 · 7-2 걀라르 다리

    static void bridgeCheck(ServerPlayer p, Wave w, long now, int step) {
        Vec3 s = mark("ch7_bridge_s");
        Vec3 n = mark("ch7_bridge_n");
        if (s == null || n == null) return;
        Vec3 c = lerpV(s, n, 0.5);
        double half = hdist(s, n) / 2;
        boolean near = hdist(p.position(), c) <= half + 14 && Math.abs(p.getY() - s.y) < 12;
        if (w == null) {
            if (!near) return;
            // 다리에 올라섬 (남쪽 끝에서 3칸 안 · 갑판 위)
            boolean onBridge = hdist(p.position(), c) <= half + 3;
            if (step == 1 && !p.entityTags().contains(SEEN_BRIDGE)) {
                if (!onBridge) return;
                p.addTag(SEEN_BRIDGE);
                w = new Wave(false);
                w.scene = true;
                WAVES.put(p.getUUID(), w);
                bridgeScene(p, w, true);
                return;
            }
            w = new Wave(false);
            w.next = now + 20;
            WAVES.put(p.getUUID(), w);
            Notify.title(p, "§3걀라르 다리", "§7다리를 건너려는 공허 거수를 막아라", 10, 50, 20);
        }
        // 다리에서 멀어지면 그만 (다시 오면 처음부터 — 잡은 수는 그대로)
        if (hdist(p.position(), c) > half + 60) {
            stop(p, w, false);
            return;
        }
        w.mobs.removeIf(id -> {
            Entity e = p.level().getEntity(id);
            boolean gone = e == null || !e.isAlive();
            if (gone) OWNER.remove(id);
            return gone;
        });
        Quest q = Quests.getQuest(SideQuests.nationId("ch7", step));
        int need = q == null ? 0 : (int) Math.max(0, q.count - Quests.progressOf(p, q));
        if (now >= w.next && w.mobs.size() < Math.min(BRIDGE_ALIVE, need)) {
            w.next = now + BRIDGE_EVERY;
            bridgeSpawn(p, w, n, flat(s.subtract(n)), 1.0, true);
        }
    }

    /** 다리를 건너려는 거수 하나 (북쪽 끝 · 남쪽을 봄): 잠깐 망자의 손이 발목을 붙잡음 */
    static RpgMonster bridgeSpawn(ServerPlayer p, Wave w, Vec3 at0, Vec3 face, double hp, boolean held) {
        ServerLevel level = p.level();
        Vec3 at = at0.add(face.scale(-2.0)).add(BossKit.random() - 0.5, 0, 0);
        RpgMonster m = Monsters.spawnAt(level, MOB, at, yawOf(face));
        if (m == null) return null;
        if (hp < 1) m.setHealth((float) (m.getMaxHealth() * hp));
        w.mobs.add(m.getUUID());
        OWNER.put(m.getUUID(), p.getUUID());
        level.sendParticles(ParticleTypes.SCULK_SOUL, at.x, at.y + 0.5, at.z, 16, 0.8, 0.4, 0.8, 0.02);
        if (held) holdBy(level, m, 50);
        return m;
    }

    /** 망자의 손 둘이 거수의 발목을 붙잡음 (ticks 틱 — 그동안 못 움직임) → 놓고 가라앉음 */
    static void holdBy(ServerLevel level, RpgMonster m, int ticks) {
        Vec3 at = m.position();
        Vec3 f = flat(m.getLookAngle());
        Vec3 side = new Vec3(-f.z, 0, f.x);
        m.setNoAi(true);
        List<RuneMob> hands = new ArrayList<>();
        for (int s = -1; s <= 1; s += 2) {
            Vec3 h = at.add(side.scale(0.75 * s)).add(f.scale(-0.2));
            RuneMob r = HelActors.hand(level, h, flat(at.subtract(h)), 0.62, ticks + 40);
            if (r != null) {
                hands.add(r);
                Tasks.later(6, () -> HelActors.handAnim(r, "grab"));
                Tasks.later(14, () -> HelActors.handAnim(r, "hold"));
            }
        }
        BossKit.play(level, "entity.evoker_fangs.attack", at, 0.6, 0.8);
        Tasks.later(ticks, () -> {
            if (m.isAlive()) m.setNoAi(false);
            for (RuneMob r : hands) {
                HelActors.handAnim(r, "release");
                Tasks.later(6, () -> HelActors.sink(level, r, 14));
            }
        });
    }

    /**
     * 「걀라르 다리」 (7-1 — 약 16.5초): 다리 어귀 낮게 — 금빛 지붕 아래 양옆에 늘어선 망자 (공격하지 않고 너를 봄) · 하랄 "30년 전에도 여기서 발이 멈췄다" →
     * 다리 가운데 — 망자들의 손에 발목을 잡혀 버둥대는 공허 거수 · 시그리드 "헬한테 바치려는 거야." → 너의 뒤 — 손이 풀리고 거수가 달려옴 → 물결
     */
    static void bridgeScene(ServerPlayer p, Wave w, boolean count) {
        ServerLevel level = p.level();
        Vec3 s = mark("ch7_bridge_s");
        Vec3 n = mark("ch7_bridge_n");
        if (s == null || n == null) {
            w.scene = false;
            return;
        }
        Vec3 d = flat(n.subtract(s));
        Vec3 side = new Vec3(-d.z, 0, d.x);
        Vec3 mid = lerpV(s, n, 0.55);
        // 2026-12-20 연출에 내 몸도 나옴 (VanillaRig.cinema): 다리 첫 칸 오른쪽에 세움 — 카메라가 왼쪽 뒤로 지나 멈춤 (등이 화면을 채우지 않게)
        BossKit.teleport(p, s.add(d.scale(2.4)).add(side.scale(0.9)), mid.add(0, 1.6, 0));
        RpgMonster[] beast = new RpgMonster[1];
        List<RuneMob> hands = new ArrayList<>();
        beast[0] = Monsters.spawnAt(level, MOB, mid, yawOf(d.scale(-1)));
        if (beast[0] != null) {
            beast[0].setNoAi(true);
            w.mobs.add(beast[0].getUUID());
            if (count) OWNER.put(beast[0].getUUID(), p.getUUID());
            for (int k = 0; k < 4; k++) {
                int s2 = k < 2 ? -1 : 1;
                Vec3 h = mid.add(side.scale(0.9 * s2)).add(d.scale(k % 2 == 0 ? 0.7 : -0.7));
                RuneMob r = HelActors.hand(level, h, flat(mid.subtract(h)), 0.66, BRIDGE + 60);
                if (r != null) {
                    hands.add(r);
                    Tasks.later(8, () -> HelActors.handAnim(r, "grab"));
                    Tasks.later(16, () -> HelActors.handAnim(r, "hold"));
                }
            }
        }
        // 거수가 버둥댐 (발목이 잡힌 채 공격 동작 · 울부짖음)
        for (int t = 120; t < 250; t += 26) {
            Tasks.later(t, () -> {
                if (beast[0] == null || !beast[0].isAlive()) return;
                beast[0].playAnimation("animation.rpg.monster." + MOB + ".attack");
                BossKit.play(level, "entity.ravager.roar", mid, 0.6, 0.7 + BossKit.random() * 0.2);
                level.sendParticles(ParticleTypes.SCULK_SOUL, mid.x, mid.y + 0.4, mid.z, 6, 0.6, 0.2, 0.6, 0.02);
            });
        }
        // 3 손이 풀림 → 거수가 달려옴 (싸움)
        Tasks.later(BRIDGE - 40, () -> {
            for (RuneMob r : hands) {
                HelActors.handAnim(r, "release");
                Tasks.later(6, () -> HelActors.sink(level, r, 14));
            }
            BossKit.play(level, "entity.ravager.roar", mid, 0.9, 0.9);
        });
        Tasks.later(BRIDGE, () -> {
            if (beast[0] != null && beast[0].isAlive()) beast[0].setNoAi(false);
            w.scene = false;
            w.next = Tasks.now() + 60;
            if (!p.isRemoved() && count) Notify.title(p, "§3걀라르 다리", "§7다리를 건너려는 공허 거수를 막아라", 10, 50, 20);
        });
        // 카메라
        Vec3 gate = s.subtract(d.scale(1.0));
        List<Cutscene.Shot> shots = List.of(
                // 1 다리 어귀 낮게 — 금빛 지붕 아래로 늘어선 망자들 (다리 끝까지)
                new Cutscene.Shot(gate.subtract(d.scale(2.5)).add(side.scale(-0.6)).add(0, 1.3, 0), gate.add(d.scale(0.4)).add(side.scale(-0.4)).add(0, 1.5, 0),
                        mid.add(0, 1.6, 0), mid.add(0, 1.4, 0), 120),
                // 2 다리 가운데 — 발목이 잡혀 버둥대는 거수 (옆 낮게)
                new Cutscene.Shot(mid.add(side.scale(2.4)).add(d.scale(-3.4)).add(0, 0.9, 0), mid.add(side.scale(2.0)).add(d.scale(-2.6)).add(0, 0.8, 0), mid.add(0, 0.6, 0),
                        mid.add(0, 1.0, 0), 120),
                // 3 너의 뒤 — 손이 풀리고 거수가 고개를 듦
                new Cutscene.Shot(s.add(d.scale(-1.6)).add(side.scale(-0.8)).add(0, 2.2, 0), s.add(d.scale(-0.8)).add(side.scale(-0.6)).add(0, 2.0, 0), mid.add(0, 1.6, 0),
                        mid.add(0, 1.8, 0), BRIDGE - 240));
        List<Cutscene.Line> lines = List.of(
                new Cutscene.Line(14, 112, "하랄", "…생각났다. 30년 전에도 여기서 발이 멈췄다. 폐하는 건너가셨고."),
                new Cutscene.Line(130, 236, "시그리드", "망자들이 거수를 끌고 가고 있어. …헬한테 바치려는 거야."));
        Cutscene.playWithSelf(level, List.of(p), shots, lines, null);
    }

    // ------------------------------------------------------------ 7-6 등을 맞댐

    static void backsCheck(ServerPlayer p, Wave w, long now) {
        ServerLevel level = p.level();
        Vec3 c = temple(level);
        if (c == null) return;
        int R = templeRadius(level);
        Arena.Altar a = helAltar(level);
        if (w == null) {
            if (hdist(p.position(), c) > R - 2 || Math.abs(p.getY() - c.y) > 6) return;
            if (a != null && Bosses.encounterAt(a) != null) return;
            startBacks(p, false);
            return;
        }
        if (hdist(p.position(), c) > R + 30 || (a != null && Bosses.encounterAt(a) != null)) {
            stop(p, w, false);
            return;
        }
        w.mobs.removeIf(id -> {
            Entity e = level.getEntity(id);
            boolean gone = e == null || !e.isAlive();
            if (gone) OWNER.remove(id);
            return gone;
        });
        // 가끔 망자의 손이 거수 하나의 발목을 붙잡음
        if (now % 80 == 4 && !w.mobs.isEmpty()) {
            for (UUID id : w.mobs) {
                if (level.getEntity(id) instanceof RpgMonster m && m.isAlive() && !m.isNoAi() && BossKit.random() < 0.5) {
                    holdBy(level, m, 40);
                    break;
                }
            }
        }
        Quest q = Quests.getQuest(SideQuests.nationId("ch7", 6));
        int need = q == null ? 0 : (int) Math.max(0, q.count - Quests.progressOf(p, q));
        if (now >= w.next && w.mobs.size() < Math.min(BACKS_ALIVE, need)) {
            w.next = now + BACKS_EVERY;
            riftSpawn(p, w);
        }
    }

    /** 「등을 맞댐」 시작: 헬이 틈 앞에서 안개 걸음으로 원 가운데에 · 틈을 붙잡음 · 틈이 크게 일렁임 */
    static void startBacks(ServerPlayer p, boolean film) {
        ServerLevel level = p.level();
        Vec3 c = temple(level);
        if (c == null) return;
        Wave w = new Wave(true);
        w.center = c;
        w.next = Tasks.now() + 80;
        WAVES.put(p.getUUID(), w);
        HelRift.borrow();
        Vec3 r = HelRift.riftAt();
        Vec3 face = r == null ? new Vec3(0, 0, -1) : flat(r.subtract(c));
        // 헬은 원 북쪽 가장자리에서 틈을 붙잡음 (싸움 가운데를 가리지 않게 — 거수들은 그 곁을 지나 쏟아짐)
        Vec3 at = backsHome(level, c, face);
        w.home = at;
        w.hel = HelActors.hel(level, false, at, face, 20 * 60 * 10);
        HelActors.anim(w.hel, "appear");
        level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.6, at.z, 40, 1.0, 0.4, 1.0, 0.02);
        Tasks.later(10, () -> HelActors.hold(w.hel, "hold"));
        Vec3 rc = HelRift.riftCenter();
        if (rc != null) {
            RuneKit.skyFlare(level, rc, 10, VIOLET, LIGHT, Opt.of("life", 0.8));
            BossKit.play(level, "entity.warden.sonic_charge", rc, 1.2, 0.6);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, rc.x, rc.y, rc.z, 120, 2.0, 5.0, 1.0, 0.3);
        }
        w.film = film;
        backsAura(p, w, level, rc, 0);
        // 2026-12-20 사용자: 제목 "뤼그 못 뤼그" (rygg mot rygg — 등을 맞대고)
        Notify.title(p, "§3뤼그 못 뤼그", "§7헬이 틈을 붙잡는 동안 쏟아지는 것들을 막아라", 10, 60, 20);
        Tasks.later(30, () -> Notify.notify(p, "§3헬: §f아버지가 또 민다. 내가 틈을 잡는 동안 저것들을 막아라."));
        if (film) {
            // 영상: 거수 둘을 바로 · 잡은 셈으로 연출
            w.next = Long.MAX_VALUE;
            Tasks.later(40, () -> riftSpawn(p, w));
            Tasks.later(70, () -> riftSpawn(p, w));
            Tasks.later(160, () -> {
                w.backsSeen = true;
                backsScene(p, w, false);
            });
            Tasks.later(160 + BACKS + 150, () -> stop(p, w, true));
        }
    }

    /** 등을 맞댐 동안 헬이 틈을 붙잡는 자리: 원 북쪽 가장자리 (반지름 − 5) */
    static Vec3 backsHome(ServerLevel level, Vec3 c, Vec3 face) {
        return c.add(face.scale(Math.max(4, templeRadius(level) - 5)));
    }

    /** 안개 걸음 (헬이 흩어졌다가 to 에 나타남 — 연기 · 영혼 · 거울 소리) */
    static void mistStep(ServerLevel level, RuneMob hel, Vec3 to, Vec3 face, String holdAfter) {
        if (hel == null || !hel.alive()) return;
        Vec3 from = hel.pos();
        HelActors.anim(hel, "vanish");
        // 흩어짐: 검보라 먼지 · 영혼 · 거꾸로 빨려 드는 가루 (흰 구름 덩이는 1인칭 코앞에서 화면을 가렸음 — CI 50590573196)
        mistPuff(level, from);
        BossKit.play(level, "entity.illusioner.mirror_move", from, 0.7, 0.8);
        Tasks.later(7, () -> {
            if (!hel.alive()) return;
            hel.place(to);
            hel.face(face);
            HelActors.anim(hel, "appear");
            mistPuff(level, to);
            if (holdAfter != null) Tasks.later(10, () -> HelActors.hold(hel, holdAfter));
        });
    }

    /** 안개 걸음의 한 자리 (헬 키만큼 — 검보라 먼지 · 영혼 · 거꾸로 드는 가루) */
    static void mistPuff(ServerLevel level, Vec3 feet) {
        for (int i = 0; i < 4; i++) {
            SkillFx.fx(level, "rpg:dust", feet.add((BossKit.random() - 0.5) * 1.4, 0.5 + i * 1.1, (BossKit.random() - 0.5) * 1.4),
                    Opt.of("size", 2.4, "life", 1.1, "color", HelActors.DEEP, "alpha", 0.7));
        }
        level.sendParticles(ParticleTypes.SCULK_SOUL, feet.x, feet.y + 2, feet.z, 12, 0.6, 1.4, 0.6, 0.02);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, feet.x, feet.y + 2.2, feet.z, 50, 0.5, 1.5, 0.5, 0.05);
    }

    /** 물결 동안 헬의 기운 · 틈의 일렁임 (6틱마다 — 물결이 끝나거나 헬이 사라지면 멈춤) */
    static void backsAura(ServerPlayer p, Wave w, ServerLevel level, Vec3 rc, int t) {
        if (WAVES.get(p.getUUID()) != w || w.hel == null || !w.hel.alive() || t > 20 * 60 * 10) return;
        HelActors.realAura(level, w.hel.pos());
        if (t % 30 == 0 && rc != null) level.sendParticles(ParticleTypes.REVERSE_PORTAL, rc.x, rc.y, rc.z, 20, 1.6, 4.0, 0.8, 0.2);
        Tasks.later(6, () -> backsAura(p, w, level, rc, t + 6));
    }

    /** 틈에서 쏟아지는 거수 하나 (틈 밑에서 비집고 나와 원 쪽으로) — 망자의 손이 붙잡아 약해진 채 */
    static void riftSpawn(ServerPlayer p, Wave w) {
        ServerLevel level = p.level();
        Vec3 r = HelRift.riftAt();
        Vec3 c = w.center;
        if (r == null || c == null) return;
        Vec3 d = flat(c.subtract(r));
        Vec3 side = new Vec3(-d.z, 0, d.x);
        Vec3 at = r.add(d.scale(3.5)).add(side.scale((BossKit.random() - 0.5) * 6));
        RpgMonster m = Monsters.spawnAt(level, MOB, at, yawOf(d));
        if (m == null) return;
        m.setHealth((float) (m.getMaxHealth() * BACKS_HP));
        w.mobs.add(m.getUUID());
        OWNER.put(m.getUUID(), p.getUUID());
        Vec3 rc = HelRift.riftCenter();
        if (rc != null) RuneKit.rfx2(level, "rift", rc.add(0, -4, 0), Opt.of("dir", new Vec3(0, 1, 0), "size", 3.0, "life", 0.8, "grow", 0.4, "alpha", 0.9, "fade", 0.4), PINK, LIGHT);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 1, at.z, 40, 0.8, 1.0, 0.8, 0.1);
        BossKit.play(level, "block.end_portal_frame.fill", at, 0.7, 0.8);
        BossKit.play(level, "entity.ravager.roar", at, 0.7, 0.8);
    }

    /**
     * 「등을 맞댐」 (물결 한가운데 · 12.5초): 둘의 둘레를 도는 카메라 — 헬과 네가 등을 맞대고 섬 · 거수들이 에워싸고 바닥에서 망자의 손들이 솟아 발목을 잡음 →
     * 둘의 옆얼굴 — "등을 맡기겠다, 인간." "모험가야." (연출 동안 거수는 멈춤 · 그 사람은 다치지 않음)
     */
    static void backsScene(ServerPlayer p, Wave w, boolean count) {
        ServerLevel level = p.level();
        if (w.hel == null || !w.hel.alive()) return;
        w.scene = true;
        Vec3 P0 = new Vec3(p.getX(), w.center.y, p.getZ());
        Vec3 c = w.center;
        // 그 사람이 원 가장자리면 가운데 쪽으로
        final Vec3 P = hdist(P0, c) > 10 ? lerpV(c, P0, 10 / hdist(P0, c)) : P0;
        if (P != P0) BossKit.teleport(p, P);
        Vec3 r = HelRift.riftAt();
        Vec3 f = r == null ? new Vec3(0, 0, -1) : flat(r.subtract(P)); // 헬이 보는 쪽 (틈)
        Vec3 H = P.add(f.scale(1.25));
        Vec3 side = new Vec3(-f.z, 0, f.x);
        mistStep(level, w.hel, H, f, "hold");
        MotionSystem.story(p, "guard", yawOf(f.scale(-1)), 0.8F);
        // 2026-12-20 자리 기록 (영상에서 둘이 원 가운데에 안 보이던 것 살핌)
        Mmorpg.LOG.info("[ch7] backs P={} H={} hel={} me={} f={}", fmt(P), fmt(H), fmt(w.hel.pos()), fmt(p.position()), fmt(f));
        for (int t : new int[] {10, 40, 90, 130, 200}) Tasks.later(t, () -> {
            if (!p.isRemoved()) Mmorpg.LOG.info("[ch7] backs +{} hel={} alive={} me={}", t, w.hel == null ? "-" : fmt(w.hel.pos()), w.hel != null && w.hel.alive(), fmt(p.position()));
        });
        p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, BACKS + 20, 9, false, false));
        // 거수는 멈춤 · 둘레에 망자의 손
        List<RpgMonster> frozen = new ArrayList<>();
        for (UUID id : w.mobs) {
            if (level.getEntity(id) instanceof RpgMonster m && m.isAlive()) {
                m.setNoAi(true);
                frozen.add(m);
            }
        }
        Tasks.later(30, () -> {
            for (RpgMonster m : frozen) if (m.isAlive()) holdBy(level, m, BACKS - 40);
            for (int i = 0; i < 6; i++) {
                double a = i * Math.PI / 3 + 0.3;
                Vec3 at = P.add(Math.cos(a) * 5.5, 0, Math.sin(a) * 5.5);
                RuneMob h = HelActors.hand(level, at, flat(P.subtract(at)), 0.9, BACKS + 40);
                if (h != null) Tasks.later(BACKS - 10, () -> HelActors.sink(level, h, 14));
            }
            BossKit.play(level, "entity.evoker_fangs.attack", P, 0.9, 0.7);
        });
        // 음악이 차오름 (종 · 비컨)
        Tasks.later(10, () -> SkillFx.playFor(p, "block.beacon.power_select", 0.8, 0.6));
        Tasks.later(118, () -> SkillFx.playFor(p, "block.beacon.activate", 0.9, 0.8));
        Tasks.later(200, () -> SkillFx.playFor(p, "ui.toast.challenge_complete", 0.6, 0.8));
        // 헬은 다시 틈 가장자리로 (네 앞을 가리지 않게) — 장면이 끝나기 조금 앞서 흩어짐: 1인칭으로 돌아온 첫 틱에 헬의 몸 안이 보이지 않게
        Tasks.later(BACKS - 12, () -> {
            if (w.hel != null && w.hel.alive()) mistStep(level, w.hel, w.home != null ? w.home : backsHome(level, c, f), f, "hold");
        });
        Tasks.later(BACKS, () -> {
            for (RpgMonster m : frozen) if (m.isAlive()) m.setNoAi(false);
            w.scene = false;
            w.next = Tasks.now() + 30;
        });
        // 카메라: 둘레를 돎 (120틱 — 12 조각을 고른 빠르기로 이어 붙이고 각도만 천천히 떠나 천천히 멈춤) → 옆얼굴
        Vec3 mid = lerpV(P, H, 0.5);
        List<Cutscene.Shot> shots = new ArrayList<>();
        int legs = 12;
        double from = Math.PI * 0.15;
        double span = Math.PI * 1.28;
        java.util.function.IntFunction<Vec3> orbit = i -> {
            double k = (double) i / legs;
            double a = from + span * k * k * (3 - 2 * k);
            return mid.add(side.scale(Math.cos(a) * 7.5)).add(f.scale(Math.sin(a) * 7.5)).add(0, 3.0 - 0.6 * k, 0);
        };
        for (int i = 0; i < legs; i++) shots.add(Cutscene.Shot.linear(orbit.apply(i), orbit.apply(i + 1), mid.add(0, 2.4, 0), mid.add(0, 2.4, 0), 10));
        // 둘의 옆얼굴 (헬 5칸 · 너 1.8칸 — 둘 다 머리까지 들어오게 6 → 5칸으로 천천히 다가감)
        shots.add(new Cutscene.Shot(mid.add(side.scale(6.0)).add(0, 2.4, 0), mid.add(side.scale(5.0)).add(0, 2.6, 0), mid.add(0, 2.6, 0), mid.add(0, 2.8, 0), BACKS - 120));
        String me = p.getName().getString();
        List<Cutscene.Line> lines = List.of(
                new Cutscene.Line(140, 196, "헬", "등을 맡기겠다, 인간."),
                new Cutscene.Line(200, BACKS, me, "모험가야."));
        Cutscene.playWithSelf(level, List.of(p), shots, lines, null);
    }

    // ------------------------------------------------------------ 7-7 30년 만의 인사

    /**
     * 「30년 만의 인사」 (7-7 — 하랄과 말한 뒤 · 약 36초 · 흔들림 없음 · 조용하게): 다리 저편에 선 헬 → 30년 동안 건너지 못한 다리를 천천히 건너는 하랄 → 다리 가운데
     * "30년 전 그날, 당신을 봤소…" → 헬 "기억한다…" · "네 왕은 30년 동안 내 등을 지켰다." → 하랄이 너를 봄 "이 아이는 내 손자요." → 처음으로 고개를 숙이는 헬
     * "그날 돌아선 자가 있어서, 오늘 등을 맡길 자가 왔구나." → 헬의 시선을 따라 다리 너머 대균열 틈 "저 너머에 아버지가 있다." · 7장 끝
     */
    static void greetScene(ServerPlayer p) {
        ServerLevel level = p.level();
        Vec3 s = mark("ch7_bridge_s");
        Vec3 n = mark("ch7_bridge_n");
        if (s == null || n == null) return;
        Vec3 d = flat(n.subtract(s));
        Vec3 side = new Vec3(-d.z, 0, d.x);
        Vec3 H0 = n.add(d.scale(-1.0));
        Vec3 meet = lerpV(s, n, 0.56);
        Vec3 Hm = meet.add(d.scale(1.7));
        Vec3 Ha0 = s.add(d.scale(-1.2)).add(side.scale(-0.4));
        Vec3 Ham = meet.add(d.scale(-1.6));
        HelRift.borrow();
        // 2026-12-20 연출에 내 몸도 나옴 (VanillaRig.cinema): 다리 남쪽 어귀 밖에서 지켜봄 — 카메라들보다 뒤 (하랄 · 헬 컷을 가리지 않게)
        BossKit.teleport(p, s.add(d.scale(-6.0)), lerpV(s, n, 0.5).add(0, 1.6, 0));
        Mannequin haralNpc = MainNpcs.findMainNpc(level.getServer(), "main_31");
        if (haralNpc != null) {
            haralNpc.setInvisible(true);
            haralNpc.setCustomNameVisible(false);
        }
        RuneMob[] hel = new RuneMob[1];
        RigActor[] haral = new RigActor[1];
        hel[0] = HelActors.hel(level, false, H0, d.scale(-1), GREET + 80);
        haral[0] = RigActor.spawn(level, Ha0, yawOf(d), new RigActor.Look("/assets/rpg/textures/entity/god/haral.png", false, null, null, null));
        for (int t = 0; t < GREET; t += 6) Tasks.later(t, () -> {
            if (hel[0] != null && hel[0].alive()) HelActors.realAura(level, hel[0].pos());
        });
        // 1 하랄이 다리 첫 칸에 발을 올림 → 천천히 건넘 (느리게 — 걸음마다 발소리)
        int walk0 = 40;
        int walk = 250;
        for (int k = 0; k <= walk; k += 2) {
            int kk = k;
            Tasks.later(walk0 + k, () -> {
                if (haral[0] == null || !haral[0].alive()) return;
                double u = (double) kk / walk;
                u = u * u * (3 - 2 * u);
                haral[0].moveTo(lerpV(Ha0, Ham, u), yawOf(d));
                if (kk % 18 == 0) BossKit.play(level, "block.deepslate_tiles.step", haral[0].position(), 0.6, 0.9);
            });
        }
        // 헬도 다리 가운데까지 (떠서 천천히)
        Tasks.later(120, () -> {
            if (hel[0] != null) hel[0].moveTo(Hm, 160, 0, RuneMob.SMOOTH, false);
        });
        // 5 하랄이 너를 봄 · 6 헬이 처음으로 고개를 숙임
        Vec3 me = p.position();
        Tasks.later(462, () -> {
            if (haral[0] != null) haral[0].moveTo(Ham, yawOf(flat(me.subtract(Ham))));
        });
        Tasks.later(536, () -> {
            if (haral[0] != null) haral[0].moveTo(Ham, yawOf(d));
            HelActors.hold(hel[0], "bow");
        });
        int[] notes = {560, 578, 594, 612};
        float[] pitch = {0.6F, 0.71F, 0.8F, 0.53F};
        for (int i = 0; i < notes.length; i++) {
            float pp = pitch[i];
            Tasks.later(notes[i], () -> SkillFx.playFor(p, "block.note_block.harp", 0.8, pp));
        }
        // 7 헬의 시선을 따라 다리 너머 틈
        Tasks.later(620, () -> {
            HelActors.anim(hel[0], "bow_rec");
            if (hel[0] != null) hel[0].face(d);
        });
        Tasks.later(GREET, () -> {
            if (hel[0] != null && hel[0].alive()) {
                HelActors.anim(hel[0], "vanish");
                Tasks.later(10, hel[0]::discard);
            }
            if (haral[0] != null) haral[0].remove();
            if (haralNpc != null && !haralNpc.isRemoved()) {
                haralNpc.setInvisible(false);
                haralNpc.setCustomNameVisible(true);
            }
            HelRift.release();
            if (!p.isRemoved()) {
                Notify.title(p, "§67장 끝", "§7망자의 여왕", 10, 70, 30);
                SkillFx.playFor(p, "ui.toast.challenge_complete", 0.8, 0.9);
            }
        });
        // 카메라
        Vec3 helFace = Hm.add(0, HelActors.HEAD, 0);
        Vec3 haFace = Ham.add(0, 1.6, 0);
        List<Cutscene.Shot> shots = List.of(
                // 1 다리 앞 — 첫 칸에 발을 올리는 하랄 (발치 낮게) · 다리 저편의 헬
                new Cutscene.Shot(Ha0.add(d.scale(-3.0)).add(side.scale(1.4)).add(0, 0.7, 0), Ha0.add(d.scale(-1.8)).add(side.scale(1.2)).add(0, 0.9, 0), Ha0.add(d.scale(2)).add(0, 0.6, 0),
                        lerpV(Ha0, H0, 0.5).add(0, 1.8, 0), 140),
                // 1 이어서 — 건너는 하랄의 등 (느리게 따라감)
                new Cutscene.Shot(Ha0.add(d.scale(-2.2)).add(side.scale(0.4)).add(0, 1.8, 0), lerpV(Ha0, Ham, 0.62).add(d.scale(-3.0)).add(side.scale(0.4)).add(0, 1.9, 0),
                        lerpV(Ha0, Ham, 0.2).add(0, 1.6, 0), Ham.add(0, 1.8, 0), 150),
                // 2026-12-20 지붕 덮인 다리 안 (갑판 폭 7 · 양옆 망자 · 지붕 밑 6칸) — 카메라는 복도 안 (옆 2.2 안) · 지붕 밑에서만
                // 2 다리 가운데 — 하랄의 오른 어깨 너머로 마주 선 헬
                new Cutscene.Shot(Ham.add(d.scale(-3.2)).add(side.scale(1.9)).add(0, 1.5, 0), Ham.add(d.scale(-2.7)).add(side.scale(1.7)).add(0, 1.6, 0),
                        lerpV(Ham, Hm, 0.6).add(0, 2.4, 0), lerpV(Ham, Hm, 0.6).add(0, 2.7, 0), 90),
                // 3 · 4 헬 (하랄 눈높이에서 올려다봄 — 지붕 밑의 얼굴)
                new Cutscene.Shot(Ham.add(d.scale(0.3)).add(side.scale(-0.5)).add(0, 1.7, 0), Ham.add(d.scale(0.6)).add(side.scale(-0.4)).add(0, 1.75, 0), helFace, helFace, 84),
                // 5 하랄이 너를 봄 (돌아선 하랄의 얼굴 — 남쪽에서)
                new Cutscene.Shot(Ham.add(d.scale(-1.6)).add(side.scale(0.7)).add(0, 1.75, 0), Ham.add(d.scale(-1.4)).add(side.scale(0.6)).add(0, 1.7, 0), haFace, haFace, 76),
                // 6 고개를 숙이는 헬 (하랄 곁 낮게 — 앞쪽 가장자리에 하랄의 옆모습)
                new Cutscene.Shot(Ham.add(d.scale(-0.6)).add(side.scale(2.2)).add(0, 1.3, 0), Ham.add(d.scale(-0.4)).add(side.scale(2.1)).add(0, 1.35, 0), Hm.add(0, 3.6, 0),
                        Hm.add(d.scale(-0.8)).add(0, 2.6, 0), 84),
                // 7 헬의 시선을 따라 — 하랄의 등 너머 돌아선 헬의 등 · 다리 북쪽 끝 (그 너머 대균열 틈) — 둘 다 북쪽을 봄
                new Cutscene.Shot(Hm.add(d.scale(-7.2)).add(side.scale(-1.0)).add(0, 1.8, 0), Hm.add(d.scale(-6.4)).add(side.scale(-0.9)).add(0, 2.1, 0),
                        Hm.add(d.scale(8)).add(0, 3.0, 0), Hm.add(d.scale(12)).add(0, 3.4, 0), GREET - 624));
        List<Cutscene.Line> lines = List.of(
                new Cutscene.Line(300, 380, "하랄", "30년 전 그날, 당신을 봤소. 폐하는 다리를 건너셨고, 나는 도망쳤소."),
                new Cutscene.Line(384, 430, "헬", "기억한다. 다리 앞에서 돌아선 자가 하나 있었지."),
                new Cutscene.Line(434, 460, "헬", "네 왕은 30년 동안 내 등을 지켰다."),
                new Cutscene.Line(466, 534, "하랄", "이 아이는 내 손자요."),
                new Cutscene.Line(546, 618, "헬", "그날 돌아선 자가 있어서, 오늘 등을 맡길 자가 왔구나."),
                new Cutscene.Line(640, GREET, "헬", "저 너머에 아버지가 있다."));
        Cutscene.playWithSelf(level, List.of(p), shots, lines, null);
    }
}
