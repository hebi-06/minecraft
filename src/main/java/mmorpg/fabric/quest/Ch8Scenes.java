package mmorpg.fabric.quest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.boss.Arena;
import mmorpg.fabric.boss.BossFields;
import mmorpg.fabric.boss.BossKit;
import mmorpg.fabric.boss.Bosses;
import mmorpg.fabric.boss.LokiFaces;
import mmorpg.fabric.boss.LokiStage;
import mmorpg.fabric.boss.RaidWeekly;
import mmorpg.fabric.field.FieldWorld;
import mmorpg.fabric.field.HelRift;
import mmorpg.fabric.mob.BedrockMob;
import mmorpg.fabric.mob.Monsters;
import mmorpg.fabric.mob.RpgMonster;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.rune.RuneMob;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.vanilla.Cutscene;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-27 8장 「아버지」 자리 연출 · 물결 (claude/quest-story-ch8.md — 사용자 "우리 헬까지만 넣었으니깐 로키를 넣자 스토리도 넣고"):
 * <ul>
 * <li>틈 너머 무대 (boss.LokiStage — 엔드): 8-3 을 받은 뒤 대균열 틈 밑에 들어서면 무대 객석 뒤로 (8장을 마친 사람 · 운영자도). 객석 뒤 빛 문으로 돌아옴.</li>
 * <li>8-3 「막이 오른다」: 무대에 처음 오면 연출 (약 26초) — 등불의 빛 · 떠 있는 무대와 빈 객석 · 조명이 켜지고 내려오는 로키 · 깊은 인사 "30년 만에 북쪽이구나."
 *     (하랄의 목소리) · 헬 "…아버지." · 꼭두각시가 일어섬 "이번엔 끝까지 갈 거야." (시그리드의 목소리) → 무대 위 꼭두각시 (공허 추적자 — 머리 위로 분홍 실) 물결.</li>
 * <li>8-4 「아는 얼굴들」: 무대에 오면 하랄 · 시그리드 · 하늬 · 헬의 모습 넷이 걸어옴 (boss.LokiFaces — 그림자는 모두에게) → 갈고리 손 그림자의 얼굴을 치면 끝 ·
 *     틀리면 웃으며 흩어지고 넷이 다시 · 가운데에 닿으면 다시.</li>
 * <li>8-5 「아버지」: 8-5 를 진행 중인 사람이 무대 원에서 도전하면 이야기 로키 (Bosses.variant → loki_story — 연출은 boss.LokiStory).</li>
 * <li>8-6 「보는 이들」 (헬 → 하랄): 하랄과 말하면 연출 (약 26초) — 다시 틈을 붙잡는 헬 · 셋이 헬의 등을 봄 "가라. 네가 갈 곳은 아직 많다." · 틈 위 하늘의 눈들이
 *     하나둘 뜸 · 모든 눈이 너를 봄 · "8장 끝 — 아버지" → 주간 레이드 「거짓의 무대」 가 열림 (RaidWeekly.unlocked).</li>
 * </ul>
 */
public final class Ch8Scenes {
    private Ch8Scenes() {}

    static final String CH = "ch8";
    static final String MOB = "void_stalker";
    static final String SEEN_CURTAIN = "rpg_ch8_curtain";
    static final int PUPPETS_ALIVE = 3;
    static final int PUPPETS_EVERY = 60;
    /** 연출 길이 (틱) */
    public static final int CURTAIN = 520;
    public static final int WATCHERS = 520;
    /** 아는 얼굴들: 걸어오는 틱 · 다시 걸어오기까지 */
    static final int FACES_TIME = 220;
    static final int FACES_AGAIN = 60;
    static final double FACES_RING = 22; // 2026-12-27 무대 반지름 36 (예전 22 무대는 15)
    static final DustParticleOptions THREAD = new DustParticleOptions(0xFF5CC8, 0.8F);
    static final double[] PINK = {1.0, 0.36, 0.78};
    static final double[] LIGHT = {1.0, 0.88, 0.97};

    /** 무대 위 이야기 하나 (그 사람의 — 꼭두각시 물결 · 아는 얼굴들) */
    static final class Run {
        final Arena.Altar a;
        final boolean faces;
        final Set<UUID> mobs = new HashSet<>();
        long next;
        boolean scene;
        RuneMob hel;
        LokiFaces.Run game;
        long again;
        boolean film;

        Run(Arena.Altar a, boolean faces) {
            this.a = a;
            this.faces = faces;
        }
    }

    static final Map<UUID, Run> RUNS = new HashMap<>();
    /** 꼭두각시 → 지키는 사람 */
    static final Map<UUID, UUID> OWNER = new HashMap<>();
    /** 영상 (VanillaProbe): 이 사람이 부르는 로키는 이야기 로키 */
    public static UUID forceStory;
    /** 영상 · 시험: 연출 · 판 수 */
    public static int curtains;
    public static int facesWon;
    public static int watchers;
    static final Set<UUID> FILMING = new HashSet<>();

    private static final String BALDR_NEWS = "rpg.baldr_news";

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Ch8Scenes::tick);
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> Tasks.later(160, () -> baldrNews(handler.player)));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> died(entity));
        LokiStage.canEnter = Ch8Scenes::canEnter;
        LokiStage.refuseText = Ch8Scenes::refuse;
        LokiStage.onArrive = Ch8Scenes::arrived;
        RaidWeekly.unlocked = (p, a) -> raidOpen(p);
        var prevVariant = Bosses.variant;
        Bosses.variant = (p, a) -> {
            String v = variant(p, a);
            return v != null ? v : prevVariant.apply(p, a);
        };
        var prevSealed = BossFields.sealed;
        BossFields.sealed = (p, a) -> prevSealed.test(p, a) || (LokiStage.KEY.equals(a.key) && atStageStory(p));
        var prevFin = Quests.onFinished;
        Quests.onFinished = (p, q) -> {
            prevFin.accept(p, q);
            finished(p, q);
        };
        var prevPlace = Quests.scenePlace;
        Quests.scenePlace = (p, q) -> {
            Vec3 v = place(p, q);
            return v != null ? v : prevPlace.apply(p, q);
        };
    }

    // ------------------------------------------------------------ 상태

    static String status(ServerPlayer p, int step) {
        Quest q = Quests.getQuest(SideQuests.nationId(CH, step));
        return q == null ? "" : Quests.statusOf(p, q);
    }

    /** 그 단계를 받았는지 (진행 · 보고 · 끝) */
    static boolean reached(ServerPlayer p, int step) {
        String s = status(p, step);
        return s.equals("active") || s.equals("ready") || s.equals("done");
    }

    /** 틈 너머로 갈 수 있는지: 8-3 을 받은 뒤 (8장을 마친 사람 포함) · 영상 · 운영자 */
    static boolean canEnter(ServerPlayer p) {
        return reached(p, 3) || FILMING.contains(p.getUUID()) || Arena.canManage(p);
    }

    /** 틈이 밀어낼 때 (8장을 시작한 사람에게만) */
    static String refuse(ServerPlayer p) {
        if (!reached(p, 1)) return null;
        return "§5[틈] §7틈이 너를 밀어낸다 §8· §f헬: \"등불 없이는 삼켜진다. 아직이다.\"";
    }

    /** 2026-12-27 8장을 마쳤는지 (낚시 — 로키 연어가 폭포 밑에 나옴) */
    public static boolean chapterDone(ServerPlayer p) {
        return p != null && status(p, 6).equals("done");
    }

    /** 주간 레이드를 열었는지 (8장 끝 · 운영자) */
    static boolean raidOpen(ServerPlayer p) {
        return status(p, 6).equals("done") || Arena.canManage(p);
    }

    /** 8-5 를 진행 중인 사람이 무대 원을 부르면 이야기 로키 */
    static String variant(ServerPlayer p, Arena.Altar a) {
        if (p == null || a == null || !LokiStage.KEY.equals(a.key)) return null;
        if (p.getUUID().equals(forceStory)) return "loki_story";
        return status(p, 5).equals("active") ? "loki_story" : null;
    }

    /** 무대에서 이야기가 벌어지는 사람 (8-3 · 8-4 진행 중 · 물결 · 영상) — 도전 창이 뜨지 않음 */
    static boolean atStageStory(ServerPlayer p) {
        return RUNS.containsKey(p.getUUID()) || FILMING.contains(p.getUUID()) || status(p, 3).equals("active") || status(p, 4).equals("active");
    }

    /** 길 안내: 섬 맵에서는 틈 밑 · 무대에서는 무대 가운데 */
    static Vec3 place(ServerPlayer p, Quest q) {
        if (p == null || q == null) return null;
        boolean ours = q.id.equals(SideQuests.nationId(CH, 3)) || q.id.equals(SideQuests.nationId(CH, 4));
        if (!ours) return null;
        Arena.Altar a = LokiStage.stageOf(p);
        if (a != null) return Arena.arenaCenter(a);
        return p.level() instanceof ServerLevel lv && FieldWorld.isField(lv) ? HelRift.riftAt() : null;
    }

    static boolean busy(ServerPlayer p) {
        return Cutscene.watching(p) || p.isSpectator() || !p.isAlive();
    }

    static Vec3 flat(Vec3 v) {
        double L = Math.hypot(v.x, v.z);
        return L < 1e-6 ? new Vec3(0, 0, 1) : new Vec3(v.x / L, 0, v.z / L);
    }

    static float yawOf(Vec3 f) {
        return (float) Math.toDegrees(Math.atan2(-f.x, f.z));
    }

    // ------------------------------------------------------------ 무대에 도착

    static void arrived(ServerPlayer p, Arena.Altar a) {
        if (FILMING.contains(p.getUUID())) return;
        if (status(p, 3).equals("active")) {
            Tasks.later(10, () -> {
                if (!p.isRemoved() && LokiStage.stageOf(p) == a) startPuppets(p, a, !p.entityTags().contains(SEEN_CURTAIN), false);
            });
            return;
        }
        if (status(p, 4).equals("active")) {
            Tasks.later(40, () -> {
                if (!p.isRemoved() && LokiStage.stageOf(p) == a) startFaces(p, a, false);
            });
            return;
        }
        if (status(p, 5).equals("active")) {
            Notify.notify(p, "§d[메인] §f무대 위 (싸움 원) 에 들어서서 도전하자 §8· §7헬이 곁에서 함께 싸운다", 120);
        }
    }

    // ------------------------------------------------------------ 8-3 막이 오른다 · 꼭두각시

    /** 꼭두각시 물결 (scene = 「막이 오른다」 연출부터) */
    static void startPuppets(ServerPlayer p, Arena.Altar a, boolean scene, boolean film) {
        stop(p, RUNS.get(p.getUUID()));
        Run r = new Run(a, false);
        r.film = film;
        r.next = Tasks.now() + 20;
        RUNS.put(p.getUUID(), r);
        if (scene) {
            r.scene = true;
            curtainScene(p, r, !film);
        } else {
            Notify.title(p, "§d막이 오른다", "§7무대 위 공허의 꼭두각시를 쓰러뜨려라", 10, 50, 20);
        }
    }

    static void puppetCheck(ServerPlayer p, Run r, long now) {
        r.mobs.removeIf(id -> {
            Entity e = p.level().getEntity(id);
            boolean gone = e == null || !e.isAlive();
            if (gone) OWNER.remove(id);
            return gone;
        });
        int need;
        if (r.film) need = 3;
        else {
            Quest q = Quests.getQuest(SideQuests.nationId(CH, 3));
            need = q == null ? 0 : (int) Math.max(0, q.count - Quests.progressOf(p, q));
            if (!status(p, 3).equals("active") || need <= 0) {
                stop(p, r);
                return;
            }
        }
        if (now >= r.next && r.mobs.size() < Math.min(PUPPETS_ALIVE, need)) {
            r.next = now + PUPPETS_EVERY;
            puppet(p, r);
        }
    }

    /** 꼭두각시 하나: 무대 위 (사람 반대쪽 고리) 에서 실에 매달려 일어섬 */
    static RpgMonster puppet(ServerPlayer p, Run r) {
        ServerLevel level = p.level();
        Vec3 c = Arena.arenaCenter(r.a);
        Vec3 away = flat(c.subtract(p.position()));
        double ang = Math.atan2(away.z, away.x) + (BossKit.random() - 0.5) * 1.8;
        double rr = Arena.arenaSize(r.a).radius() * 0.4;
        Vec3 at = new Vec3(c.x + Math.cos(ang) * rr, c.y, c.z + Math.sin(ang) * rr);
        RpgMonster m = Monsters.spawnAt(level, MOB, at, yawOf(flat(p.position().subtract(at))));
        if (m == null) return null;
        r.mobs.add(m.getUUID());
        OWNER.put(m.getUUID(), p.getUUID());
        for (double y = 0; y < 14; y += 0.7) level.sendParticles(THREAD, at.x, at.y + 2 + y, at.z, 1, 0.02, 0.1, 0.02, 0);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 1, at.z, 24, 0.4, 0.8, 0.4, 0.05);
        BossKit.play(level, "entity.illusioner.cast_spell", at, 1.3, 0.6);
        return m;
    }

    /** 꼭두각시 실 (머리 위로 어둠까지 늘어진 분홍 실) */
    static void threads(ServerPlayer p, Run r) {
        ServerLevel level = p.level();
        for (UUID id : r.mobs) {
            Entity e = level.getEntity(id);
            if (e == null || !e.isAlive()) continue;
            Vec3 at = e.position();
            double top = e.getBbHeight();
            for (int k = -1; k <= 1; k += 2) {
                for (double y = 0; y < 10; y += 1.1) {
                    level.sendParticles(THREAD, at.x + k * 0.25, at.y + top + 0.2 + y, at.z, 1, 0.0, 0.05, 0.0, 0);
                }
            }
        }
    }

    static void died(LivingEntity e) {
        UUID who = OWNER.remove(e.getUUID());
        if (who == null || !(e.level() instanceof ServerLevel level)) return;
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(who);
        Run r = RUNS.get(who);
        if (r != null) r.mobs.remove(e.getUUID());
        Vec3 at = e.position();
        level.sendParticles(THREAD, at.x, at.y + 3, at.z, 30, 0.2, 2.0, 0.2, 0);
        BossKit.play(level, "entity.leash_knot.break", at, 1.2, 0.8);
        if (p == null || (r != null && r.film)) return;
        int n = Quests.sceneStep(p, SideQuests.nationId(CH, 3), 1);
        if (n >= 0 && r != null) {
            Quest q = Quests.getQuest(SideQuests.nationId(CH, 3));
            if (q != null && n >= q.count) curtainUp(p, r);
        }
    }

    /** 꼭두각시를 다 쓰러뜨림: 막이 다시 오름 (붉은 가루가 위로) · 빈 무대 */
    static void curtainUp(ServerPlayer p, Run r) {
        ServerLevel level = p.level();
        Vec3 c = Arena.arenaCenter(r.a);
        for (int t = 0; t < 40; t += 4) {
            int tt = t;
            Tasks.later(t, () -> {
                double y = 4 + tt * 0.6;
                for (int i = -6; i <= 6; i++) level.sendParticles(new DustParticleOptions(0xC8102E, 1.8F), c.x + i * 2.4, c.y + y, c.z - 25, 2, 0.6, 0.6, 0.1, 0);
            });
        }
        BossKit.play(level, "block.wool.place", c, 0.6, 1.2);
        Notify.title(p, "§d막이 다시 올랐다", "§7무대는 비어 있다 §8· §7헬에게 돌아가자 (객석 뒤 빛 문)", 10, 60, 20);
        Tasks.later(60, () -> stop(p, RUNS.get(p.getUUID())));
    }

    /**
     * 「막이 오른다」 (8-3 — 약 26초 · 흔들림 없음): 1 등 뒤 (도착 마루) — 어둠 속 무대 · 2 높이 — 떠 있는 둥근 무대 · 빈 객석 · 큰 아치 · 3 객석 —
     * 조명 하나가 탁 켜지고 빛 속으로 로키가 천천히 내려옴 (제목 카드) · 4 로키 얼굴 — 깊은 인사 "30년 만에 북쪽이구나." (하랄의 목소리) · 5 헬 "…아버지." ·
     * 6 무대 — 손가락을 튕기자 꼭두각시들이 일어섬 "이번엔 끝까지 갈 거야." (시그리드의 목소리) · 로키는 흩어짐 → 물결
     */
    static void curtainScene(ServerPlayer p, Run r, boolean count) {
        ServerLevel level = p.level();
        Arena.Altar a = r.a;
        Vec3 c = Arena.arenaCenter(a);
        Vec3 land = LokiStage.arrival(a);
        curtains++;
        // 헬 (도착 마루 — 사람 왼쪽) · 로키 (보이지 않게 높이 — 조명이 켜지면 내려옴)
        Vec3 helAt = land.add(-2.6, 0, -1.0);
        r.hel = HelActors.hel(level, false, helAt, new Vec3(0, 0, -1), CURTAIN + 400);
        HelActors.hold(r.hel, "hold");
        double lokiY = 26;
        BedrockMob loki = null;
        try {
            loki = BossKit.spawn(level, "rpg:boss_loki", c.add(0, lokiY, 0), 0F);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[ch8] loki actor", e);
        }
        BedrockMob L = loki;
        if (L != null) {
            L.setNoAi(true);
            L.setInvisible(true);
            BossKit.teleport(L, c.add(0, lokiY, 0), c.add(0, lokiY, 10));
        }
        String anim = "animation.rpg.boss.loki.";
        // 3 조명 (196): 빛 기둥 · 내려옴 (196 ~ 276)
        Tasks.later(196, () -> {
            BossKit.play(level, "block.beacon.activate", c, 1.4, 1.0);
            BossKit.play(level, "block.lever.click", c, 0.6, 1.0);
            if (L != null && !L.isRemoved()) {
                L.setInvisible(false);
                L.playAnimation(anim + "appear", "rpg_atk", "0");
            }
        });
        for (int t = 196; t < 300; t += 2) {
            int tt = t;
            Tasks.later(t, () -> {
                for (double y = 0; y < 34; y += 1.6) level.sendParticles(ParticleTypes.END_ROD, c.x + (BossKit.random() - 0.5) * 3, c.y + y, c.z + (BossKit.random() - 0.5) * 3,
                        1, 0, 0, 0, 0);
                if (tt % 6 == 0) SkillFx.fx(level, "rpg:tele_fill", c.add(0, 0.07, 0), Opt.of("dir", Vec3.ZERO, "size", 4.2, "life", 0.4, "color", new double[] {1, 0.95, 0.8},
                        "alpha", 0.5, "grow", 1.0));
                if (L != null && !L.isRemoved() && tt <= 276) {
                    double k = Math.min(1, (tt - 196) / 80.0);
                    double e = k * k * (3 - 2 * k);
                    BossKit.teleport(L, c.add(0, lokiY * (1 - e), 0), c.add(0, lokiY * (1 - e), 10));
                }
            });
        }
        // 4 인사 (300)
        Tasks.later(300, () -> {
            if (L != null && !L.isRemoved()) L.playAnimation(anim + "bow", "rpg_atk", "0");
        });
        // 6 손가락 (446) · 꼭두각시 (470) · 흩어짐 (490)
        Tasks.later(446, () -> {
            if (L != null && !L.isRemoved()) L.playAnimation(anim + "laugh", "rpg_atk", "0");
            BossKit.play(level, "entity.witch.celebrate", c, 0.6, 1.0);
        });
        Tasks.later(470, () -> {
            if (!p.isRemoved() && RUNS.get(p.getUUID()) == r) {
                for (int i = 0; i < 3; i++) puppet(p, r);
                r.next = Tasks.now() + PUPPETS_EVERY;
            }
        });
        Tasks.later(490, () -> {
            if (L == null || L.isRemoved()) return;
            L.playAnimation(anim + "vanish", "rpg_atk", "0");
            Vec3 at = L.position();
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 10, at.z, 200, 3, 8, 3, 0.2);
            RuneKit.rfx2(level, "rift", at.add(0, 10, 0), Opt.of("dir", new Vec3(0, 1, 0), "size", 5.0, "life", 1.2, "grow", 0.5, "alpha", 0.95, "fade", 0.35), PINK, LIGHT);
            BossKit.play(level, "entity.illusioner.mirror_move", at, 0.6, 1.2);
        });
        Tasks.later(516, () -> {
            if (L != null && !L.isRemoved()) L.discard();
        });
        // 카메라 (무대 반지름 SR 에 맞춤 — 2026-12-27 무대 22 → 36)
        final double SR = Arena.arenaSize(r.a).radius();
        Vec3 head = c.add(0, 23.8, 0);
        Vec3 helFace = helAt.add(0, HelActors.HEAD, 0);
        List<Cutscene.Shot> shots = List.of(
                new Cutscene.Shot(land.add(2.6, 2.4, 3.0), land.add(1.8, 3.0, 1.0), c.add(0, 4, 0), c.add(0, 6, 0), 90), // 빛 문 (4칸 뒤) 앞에서 — 예전엔 문 안에서 시작
                new Cutscene.Shot(c.add(SR * 1.7, SR * 1.5, SR * 1.35), c.add(SR * 1.2, SR * 1.7, SR * 0.55), c, c.add(0, 2, -4), 100),
                new Cutscene.Shot(c.add(0, 9, SR + 12), c.add(0, 12, SR + 4), c.add(0, 18, 0), c.add(0, 13, 0), 110),
                // 인사 (300 ~): 숙이는 머리를 따라 내려다봄 — 끝 자세의 얼굴은 발에서 앞 약 6칸 · 높이 약 19.5칸 (가까우면 어깨만 보였음)
                new Cutscene.Shot(c.add(6, 22, 20), c.add(5, 21, 17), head, c.add(0, 19.5, 6), 80),
                new Cutscene.Shot(helFace.add(1.6, -0.3, -2.6), helFace.add(1.3, -0.2, -2.2), helFace, helFace.add(0, 0, -1), 60),
                new Cutscene.Shot(c.add(-10, 6, SR + 8), c.add(-6, 7, SR + 5), c.add(0, 8, 0), c.add(0, 6, 0), CURTAIN - 440));
        List<Cutscene.Line> lines = List.of(
                new Cutscene.Line(226, 290, null, "§d로키\n§7거짓과 변신의 신"),
                new Cutscene.Line(306, 378, "로키", "\"30년 만에 북쪽이구나.\" §7(하랄의 목소리)"),
                new Cutscene.Line(384, 438, "헬", "…아버지."),
                new Cutscene.Line(450, CURTAIN - 6, "로키", "\"이번엔 끝까지 갈 거야.\" §7(시그리드의 목소리)"));
        if (Cutscene.watching(p)) Cutscene.skip(p); // 2026-12-27 앞 장면 (들어올 때 소개 등) 이 남아 있으면 이 장면이 통째로 빠졌음 (CI 51975211486)
        Cutscene.playWithSelf(level, List.of(p), shots, lines, () -> {
            r.scene = false;
            if (count && !p.isRemoved()) p.addTag(SEEN_CURTAIN);
            if (r.hel != null && r.hel.alive()) HelActors.hold(r.hel, "hold");
            if (!p.isRemoved()) Notify.title(p, "§d막이 오른다", "§7무대 위 공허의 꼭두각시를 쓰러뜨려라", 10, 50, 20);
        });
    }

    // ------------------------------------------------------------ 8-4 아는 얼굴들

    static void startFaces(ServerPlayer p, Arena.Altar a, boolean film) {
        stop(p, RUNS.get(p.getUUID()));
        Run r = new Run(a, true);
        r.film = film;
        RUNS.put(p.getUUID(), r);
        Vec3 land = LokiStage.arrival(a);
        r.hel = HelActors.hel(p.level(), false, land.add(-2.6, 0, -1.0), new Vec3(0, 0, -1), 20 * 60 * 10);
        HelActors.hold(r.hel, "hold");
        Notify.title(p, "§d아는 얼굴들", "§7헬: \"모습은 바꿔도 그림자는 못 바꾼다. 발밑을 봐라.\"", 10, 70, 20);
        r.again = Tasks.now() + 50;
    }

    /** 매 틱: 얼굴들이 걸어옴 · 맞은 얼굴 · 가운데에 닿음 */
    static void facesTick(ServerPlayer p, Run r, long now) {
        if (r.game == null) {
            if (now < r.again) return;
            Vec3 c = Arena.arenaCenter(r.a);
            // 2026-12-27 사람이 무대 위 (얼굴들이 걸어오는 고리 안쪽) 에 올라와야 시작 — 도착 마루는 무대 가운데에서 42칸 뒤라 첫 물결을 보지도 못하고 놓쳤음
            if (Math.hypot(p.getX() - c.x, p.getZ() - c.z) > FACES_RING + 4) {
                if (now % 40 == 0) Notify.bar(p, "§d무대 위로 올라가자 §8· §7얼굴들이 무대 가장자리에서 걸어온다");
                return;
            }
            r.game = LokiFaces.start(p.level(), c, FACES_RING, FACES_TIME, null, null);
            BossKit.play(p.level(), "entity.illusioner.prepare_mirror", c, 0.8, 1.2);
            return;
        }
        LokiFaces.Run g = r.game;
        if (g.hitFace != null) {
            LokiFaces.Face f = g.hitFace;
            g.hitFace = null;
            if (f.real) {
                facesWin(p, r, f);
                return;
            }
            LokiFaces.pop(g, f);
            Notify.notify(p, "§7(친 얼굴이 웃으며 연기로 흩어졌다) §f헬: \"아니다. 다시.\"", 60);
            Tasks.later(24, () -> {
                if (RUNS.get(p.getUUID()) != r || r.game != g) return;
                LokiFaces.close(g, false);
                r.game = null;
                r.again = Tasks.now() + FACES_AGAIN;
            });
            return;
        }
        if (!LokiFaces.tick(g, now)) {
            LokiFaces.close(g, false);
            r.game = null;
            r.again = now + FACES_AGAIN;
            Notify.notify(p, "§7얼굴들이 무대 가운데에 닿자 웃으며 흩어졌다 §8· §f헬: \"다시 온다. 발밑을 봐라.\"", 60);
            SkillFx.playFor(p, "entity.witch.celebrate", 0.8, 0.8);
        }
    }

    /** 진짜를 찾음: 가면이 비틀리고 로키의 모습이 객석 위로 떠올랐다가 사라짐 · "균열에… 아무도…" (기사의 목소리) */
    static void facesWin(ServerPlayer p, Run r, LokiFaces.Face f) {
        ServerLevel level = p.level();
        Vec3 at = f.pos;
        LokiFaces.close(r.game, true);
        r.game = null;
        facesWon++;
        if (!r.film) Quests.sceneStep(p, SideQuests.nationId(CH, 4), 1);
        BedrockMob loki = null;
        try {
            loki = BossKit.spawn(level, "rpg:boss_loki", at, yawOf(flat(p.position().subtract(at))));
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[ch8] loki actor", e);
        }
        BedrockMob L = loki;
        String anim = "animation.rpg.boss.loki.";
        RuneKit.rfx2(level, "rift", at.add(0, 3, 0), Opt.of("dir", new Vec3(0, 1, 0), "size", 3.0, "life", 1.0, "grow", 0.5, "alpha", 0.95, "fade", 0.35), PINK, LIGHT);
        BossKit.play(level, "block.glass.break", at, 0.7, 1.0);
        if (L != null) {
            L.setNoAi(true);
            L.playAnimation(anim + "appear", "rpg_atk", "0");
            Vec3 face = p.position();
            for (int t = 20; t <= 80; t += 2) {
                int tt = t;
                Tasks.later(t, () -> {
                    if (L.isRemoved()) return;
                    double k = (tt - 20) / 60.0;
                    double e = k * k * (3 - 2 * k);
                    Vec3 q = at.add(0, 16 * e, 0);
                    BossKit.teleport(L, q, new Vec3(face.x, q.y, face.z));
                });
            }
            Tasks.later(84, () -> {
                if (L.isRemoved()) return;
                L.playAnimation(anim + "vanish", "rpg_atk", "0");
                Vec3 q = L.position();
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, q.x, q.y + 10, q.z, 160, 3, 7, 3, 0.2);
            });
            Tasks.later(112, () -> {
                if (!L.isRemoved()) L.discard();
            });
        }
        Notify.title(p, "§d로키", "§f\"균열에… 아무도…\" §7(기사의 목소리)", 10, 70, 20);
        Tasks.later(90, () -> {
            if (!p.isRemoved()) Notify.notify(p, "§f헬: \"이제 숨을 데가 없다. 다음은 무대 위다.\" §8· §7헬에게 돌아가자 (객석 뒤 빛 문)", 120);
            stop(p, RUNS.get(p.getUUID()));
        });
    }

    // ------------------------------------------------------------ 살피기

    static void tick(MinecraftServer server) {
        long now = Tasks.now();
        if (!RUNS.isEmpty()) {
            for (Map.Entry<UUID, Run> e : new ArrayList<>(RUNS.entrySet())) {
                ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
                Run r = e.getValue();
                if (p == null) {
                    stop(null, r);
                    RUNS.remove(e.getKey());
                    continue;
                }
                try {
                    if (r.faces && !r.scene) facesTick(p, r, now);
                    if (!r.faces && now % 4 == 0) threads(p, r);
                } catch (RuntimeException ex) {
                    Mmorpg.LOG.warn("[ch8] tick {}", p.getName().getString(), ex);
                }
            }
        }
        if (now % 10 != 6) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            try {
                check(p, now);
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[ch8] scene check {}", p.getName().getString(), e);
            }
        }
    }

    static void check(ServerPlayer p, long now) {
        Run r = RUNS.get(p.getUUID());
        if (r == null || r.scene) return;
        // 무대를 떠나면 그만 (다시 오면 처음부터 — 잡은 수는 그대로)
        if (LokiStage.stageOf(p) != r.a) {
            stop(p, r);
            return;
        }
        if (busy(p)) return;
        if (r.faces) {
            if (!r.film && !status(p, 4).equals("active")) stop(p, r);
            return;
        }
        puppetCheck(p, r, now);
    }

    static void stop(ServerPlayer p, Run r) {
        if (r == null) return;
        if (p != null) RUNS.remove(p.getUUID(), r);
        if (r.game != null) LokiFaces.close(r.game, false);
        r.game = null;
        for (UUID id : r.mobs) {
            OWNER.remove(id);
            Entity e = p != null ? p.level().getEntity(id) : null;
            if (e != null && e.isAlive()) {
                Vec3 at = e.position();
                p.level().sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 1, at.z, 12, 0.4, 0.6, 0.4, 0.02);
                e.discard();
            }
        }
        r.mobs.clear();
        if (r.hel != null && r.hel.alive()) HelActors.dissolve(r.hel.level(), r.hel, r.hel.pos(), 12);
        r.hel = null;
    }

    // ------------------------------------------------------------ 8-6 보는 이들

    static void finished(ServerPlayer p, Quest q) {
        if (q.id.equals(SideQuests.nationId(CH, 6))) Tasks.later(10, () -> {
            if (!p.isRemoved()) watchersScene(p);
        });
    }

    /**
     * 「보는 이들」 (8-6 끝 — 약 26초): 1 신전 안 틈 앞 — 다시 틈을 붙잡는 헬 (틈은 더 커지지 않음) · 2 셋 (하랄 · 시그리드 · 너) 이 헬의 등을 봄 "가라. 네가 갈 곳은 아직
     * 많다." · 3 틈 위 하늘 — '보는 이들' 의 눈이 하나, 둘… 그 어느 때보다 많이 뜸 · 4 모든 눈이 너를 봄 · 5 "8장 끝 — 아버지" → 주간 레이드 알림
     */
    static void watchersScene(ServerPlayer p) {
        ServerLevel level = p.level();
        Vec3 r = HelRift.riftAt();
        Vec3 h = HelRift.helAt();
        if (r == null || h == null || !FieldWorld.isField(level)) {
            watchersEnd(p);
            return;
        }
        watchers++;
        Vec3 out = flat(h.subtract(r));
        Vec3 side = new Vec3(-out.z, 0, out.x);
        Vec3 rc = r.add(0, HelRift.RIFT_Y + HelRift.RIFT_H / 2 - 1, 0);
        // 셋 (하랄 · 시그리드 · 너) 이 헬의 등 뒤에 섬 — 하랄 · 시그리드는 배우
        Vec3 stand = h.add(out.scale(7));
        List<mmorpg.fabric.vanilla.RigActor> actors = new ArrayList<>();
        mmorpg.fabric.vanilla.RigActor haral = mmorpg.fabric.vanilla.RigActor.spawn(level, stand.add(side.scale(-2.2)), yawOf(out.scale(-1)),
                new mmorpg.fabric.vanilla.RigActor.Look("/assets/rpg/textures/entity/god/haral.png", false, null, null, null).bright());
        mmorpg.fabric.vanilla.RigActor sig = mmorpg.fabric.vanilla.RigActor.spawn(level, stand.add(side.scale(2.2)), yawOf(out.scale(-1)),
                new mmorpg.fabric.vanilla.RigActor.Look("/assets/rpg/textures/entity/god/sigrid.png", true, null, null, null).bright());
        if (haral != null) actors.add(haral);
        if (sig != null) actors.add(sig);
        BossKit.teleport(p, stand, rc);
        // 보는 이들의 눈 (틈 위 하늘 — 하나둘씩): 흰 빛 · 검은 눈동자 (아이템 표시 대신 가루 — 둥근 흰 테 + 가운데 검은 점)
        List<Vec3> eyes = new ArrayList<>();
        java.util.Random rnd = new java.util.Random(p.getUUID().getLeastSignificantBits());
        for (int i = 0; i < 26; i++) {
            double ang = rnd.nextDouble() * Math.PI * 2;
            double rad = 6 + rnd.nextDouble() * 26;
            eyes.add(rc.add(side.scale(Math.cos(ang) * rad)).add(0, 14 + Math.abs(Math.sin(ang)) * 14 + rnd.nextDouble() * 8, 0).add(out.scale(-8 - rnd.nextDouble() * 10)));
        }
        for (int t = 220; t < WATCHERS - 20; t += 3) {
            int tt = t;
            Tasks.later(t, () -> {
                int n = Math.min(eyes.size(), 1 + (tt - 220) / 6);
                Vec3 cam = Cutscene.camOf(p);
                Vec3 look = cam != null ? cam : p.getEyePosition();
                for (int i = 0; i < n; i++) {
                    int born = 220 + i * 6;
                    double open = Math.min(1.0, (tt - born) / 12.0); // 눈을 뜸 (12틱 — 가는 줄에서 둥글게)
                    eye(p, eyes.get(i), look, 1.0 + (i % 3) * 0.35, open);
                }
            });
        }
        for (int t = 220; t < 360; t += 24) {
            float pitch = 0.5F + (t - 220) / 400F;
            Tasks.later(t, () -> SkillFx.playFor(p, "block.amethyst_block.resonate", pitch, 0.7));
        }
        Tasks.later(380, () -> SkillFx.playFor(p, "ambient.soul_sand_valley.mood", 0.6, 1.0));
        HelRift.borrow();
        RuneMob hel = HelActors.hel(level, false, h, r.subtract(h), WATCHERS + 40);
        HelActors.hold(hel, "hands");
        Vec3 helFace = h.add(0, HelActors.HEAD, 0);
        List<Cutscene.Shot> shots = List.of(
                new Cutscene.Shot(h.add(out.scale(10)).add(side.scale(6)).add(0, 4, 0), h.add(out.scale(8)).add(side.scale(4)).add(0, 5, 0), rc, rc.add(0, -2, 0), 110),
                new Cutscene.Shot(stand.add(out.scale(5)).add(0, 2.4, 0), stand.add(out.scale(4)).add(0, 2.6, 0), helFace, helFace.add(0, -0.4, 0), 110),
                new Cutscene.Shot(rc.add(out.scale(18)).add(0, -2, 0), rc.add(out.scale(16)).add(0, 4, 0), rc.add(0, 10, 0), rc.add(0, 18, 0), 150),
                new Cutscene.Shot(rc.add(out.scale(-6)).add(0, 24, 0), rc.add(out.scale(-4)).add(0, 22, 0), stand.add(0, 1.6, 0), stand.add(0, 1.6, 0), 90),
                Cutscene.Shot.hold(stand.add(out.scale(3)).add(0, 2, 0), stand.add(0, 1.6, 0), WATCHERS - 460));
        List<Cutscene.Line> lines = List.of(
                new Cutscene.Line(120, 214, "헬", "가라. 네가 갈 곳은 아직 많다."),
                new Cutscene.Line(470, WATCHERS - 4, null, "§68장 끝\n§7아버지"));
        if (Cutscene.watching(p)) Cutscene.skip(p);
        Cutscene.playWithSelf(level, List.of(p), shots, lines, () -> {
            for (mmorpg.fabric.vanilla.RigActor a : actors) a.remove();
            if (hel != null && hel.alive()) hel.discard();
            HelRift.release();
            watchersEnd(p);
        });
    }

    static final DustParticleOptions EYE_RIM = new DustParticleOptions(0xF4F0FF, 2.6F);
    static final DustParticleOptions EYE_IRIS = new DustParticleOptions(0xB46BFF, 2.2F);
    static final DustParticleOptions EYE_PUPIL = new DustParticleOptions(0x0A0410, 4.0F);

    /**
     * 보는 이들의 눈 하나 (그 사람에게만 · 카메라 쪽을 봄): 2026-12-27 크게 (가로 반지름 3.2 × scale) — 빛나는 흰 테 (아몬드 모양 위아래 곡선) · 보랏빛 홍채 고리 ·
     * 검은 눈동자. open 0 → 1 = 가는 줄에서 눈을 뜸. (예전 1.4 × 0.7 가루 테는 20 ~ 40칸 밖에서 점처럼 보였음)
     */
    static void eye(ServerPlayer p, Vec3 at, Vec3 look, double scale, double open) {
        ServerLevel level = p.level();
        Vec3 d = look.subtract(at).normalize();
        Vec3 right = new Vec3(-d.z, 0, d.x);
        if (right.lengthSqr() < 1e-6) right = new Vec3(1, 0, 0);
        right = right.normalize();
        Vec3 upv = right.cross(d).normalize();
        double rx = 3.2 * scale;
        double ry = 1.5 * scale * Math.max(0.08, open);
        // 테: 위 · 아래 곡선 (아몬드 — 양 끝이 뾰족)
        int n = 26;
        for (int i = 0; i <= n; i++) {
            double x = -1 + 2.0 * i / n;
            double y = (1 - x * x) * ry;
            for (int sgn = -1; sgn <= 1; sgn += 2) {
                Vec3 q = at.add(right.scale(x * rx)).add(upv.scale(sgn * y));
                level.sendParticles(p, EYE_RIM, true, false, q.x, q.y, q.z, 1, 0, 0, 0, 0);
            }
        }
        if (open < 0.35) return;
        // 홍채 고리 · 눈동자 (카메라 쪽으로 조금 앞)
        double ir = Math.min(ry * 0.85, 1.05 * scale);
        Vec3 c = at.add(d.scale(0.15));
        for (int i = 0; i < 14; i++) {
            double a = Math.PI * 2 * i / 14;
            Vec3 q = c.add(right.scale(Math.cos(a) * ir)).add(upv.scale(Math.sin(a) * ir));
            level.sendParticles(p, EYE_IRIS, true, false, q.x, q.y, q.z, 1, 0, 0, 0, 0);
        }
        Vec3 pupil = at.add(d.scale(0.3));
        level.sendParticles(p, EYE_PUPIL, true, false, pupil.x, pupil.y, pupil.z, 4, ir * 0.18, ir * 0.18, ir * 0.18, 0);
    }

    static void watchersEnd(ServerPlayer p) {
        if (p.isRemoved()) return;
        Notify.title(p, "§d[주간 레이드] 거짓의 무대", "§7공허의 무대가 매주 다시 열린다 — 파티 3명 이상", 10, 80, 20);
        p.sendSystemMessage(net.minecraft.network.chat.Component.literal(mmorpg.fabric.BedrockText.toJava(
                "§d[주간 레이드] §f헬: \"공허는 먹은 것을 버리지 않는다. 아버지의 잔상이 또 막을 올리겠지. 그땐 혼자 오지 마라.\"\n"
                        + "§7대균열 틈 밑으로 들어가 무대 위 원에서 도전 §8· §7파티 3~4명 · 주 1회 보상 (" + RaidWeekly.resetText() + " 초기화) · 한정 룬 「속이는 자의 기록」")));
        Tasks.later(120, () -> baldrNews(p));
    }

    /** 2027-01-01 둘째 레이드 알림 (레이드를 연 사람에게 한 번 — 8장을 마친 뒤 · 이미 마친 사람은 접속 때) */
    static void baldrNews(ServerPlayer p) {
        if (p == null || p.isRemoved() || !status(p, 6).equals("done") || p.entityTags().contains(BALDR_NEWS)) return;
        p.addTag(BALDR_NEWS);
        Notify.title(p, "§6[주간 레이드] 빛이 꺼진 전당", "§7대균열 틈이 한 곳을 더 비춘다 — 파티 3명 이상", 10, 80, 20);
        p.sendSystemMessage(net.minecraft.network.chat.Component.literal(mmorpg.fabric.BedrockText.toJava(
                "§6[주간 레이드] §f헬: \"잠들지 못하는 빛이 하나 있다. 틈으로 와라. 그 아이에게 죽음을 돌려줘야 한다.\"\n"
                        + "§7대균열 틈 밑에서 §6빛이 꺼진 전당§7을 고르면 됨 §8· §7주 1회 보상 · 미스틸테인 재료 · 부옵션을 다시 뽑는 실")));
    }

    // ------------------------------------------------------------ 영상

    /**
     * 영상 (VanillaProbe scene:ch8_curtain · ch8_faces · ch8_watchers — 섬 맵 세계): 무대 (엔드) · 틈 앞으로 옮기고 100틱 뒤 연출 (퀘스트 · 셈 없이). 옮긴 때부터
     * 연출 끝까지의 틱 (모르는 이름 · 무대가 없으면 0). 끝나면 섬 맵 (틈 앞) 으로 돌아옴
     */
    public static int film(ServerPlayer p, String which) {
        UUID id = p.getUUID();
        switch (which) {
            case "ch8_curtain", "ch8_faces" -> {
                List<Arena.Altar> st = LokiStage.stages(true);
                if (st.isEmpty()) return 0;
                Arena.Altar a = st.get(0);
                FILMING.add(id);
                if (Cutscene.watching(p)) Cutscene.skip(p);
                LokiStage.travel(p, a);
                boolean faces = which.equals("ch8_faces");
                int len = faces ? 100 + 50 + FACES_TIME + 200 : 100 + CURTAIN + 200;
                Tasks.later(100, () -> {
                    if (p.isRemoved()) return;
                    if (faces) {
                        Vec3 c = Arena.arenaCenter(a);
                        BossKit.teleport(p, c.add(0, 0.1, FACES_RING - 4), c.add(0, 1.6, 0)); // 얼굴들이 걸어오는 고리 안쪽에서 가운데를 봄 (얼굴들이 앞으로 걸어감)
                        startFaces(p, a, true);
                        // 진짜를 침 (걸어오는 동안 가운데쯤)
                        Tasks.later(50 + FACES_TIME * 2 / 3, () -> {
                            Run r = RUNS.get(id);
                            if (r != null && r.game != null) r.game.hitFace = r.game.real();
                        });
                    } else startPuppets(p, a, true, true);
                });
                Tasks.later(len, () -> {
                    stop(p, RUNS.get(id));
                    FILMING.remove(id);
                    if (!p.isRemoved()) LokiStage.goBack(p);
                });
                return len + 10;
            }
            case "ch8_watchers" -> {
                Vec3 h = HelRift.helAt();
                if (h == null) return 0;
                if (Cutscene.watching(p)) Cutscene.skip(p);
                BossKit.teleport(p, h.add(0, 0, 8), h.add(0, 2, 0));
                Tasks.later(100, () -> {
                    if (!p.isRemoved()) watchersScene(p);
                });
                return 100 + WATCHERS + 40;
            }
            default -> {
                return 0;
            }
        }
    }
}
