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
import mmorpg.fabric.boss.BossKit;
import mmorpg.fabric.boss.BossSky;
import mmorpg.fabric.field.FieldShrines;
import mmorpg.fabric.field.FieldWorld;
import mmorpg.fabric.job.CommonSkills;
import mmorpg.fabric.mob.Monsters;
import mmorpg.fabric.mob.RpgMonster;
import mmorpg.fabric.npc.GodNpcs;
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
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-29 9장 「빈 이삭」 자리 연출 · 물결 (claude/quest-story-ch9.md — 사용자 "간단하게 다음장 만들고 있자" · 카드 "번개 나라 빈 이삭"):
 * <ul>
 * <li>9-2 「사각사각」: 9-2 를 받은 사람이 산허리 물 논 (자리표 ch9_paddy — 사당 길 서쪽) 26칸 안 → 처음 한 번 연출 「빈 이삭」 (약 16초 — 9장 제목 · 속이 빈
 * 이삭의 껍질이 바람에 날림 · 물 논에서 솟는 굴착자) → 물 논에서 솟는 공허 굴착자 (한꺼번에 셋까지) 를 잡을 때마다 하나씩 셈. 논에서 64칸 멀어지면 그만</li>
 * <li>9-3 「삼켜진 벼락」: 9-3 을 받은 사람이 벼락 기둥 앞 마당 (기둥 16칸 안) → 그 사람에게만 밤 → 처음 한 번 연출 (약 21초 — 하늘에서 내려온 벼락이 기둥
 * 위 허공의 틈에 삼켜짐 · 검보라 가루가 논 쪽으로 흩날림) → 틈에서 내려오는 공허 해파리 (셋까지) 를 잡을 때마다 셈</li>
 * <li>9-4 「더 줬다고」: 9-4 를 받은 사람이 마당에 오면 그 사람에게만 밤 · 기둥 앞의 떡장수 라라 (배우 — 그 사람에게만) 가 북을 침 · 틈에서 공허 거수가 떨어짐
 * (둘까지) — 마지막 하나 앞까지 하나씩 셈. 마지막 거수를 잡으면 연출 「넘치는 벼락」 (약 33초 — 사당 뒤에서 솟는 이나에의 몸 · 큰 북 · 틈이 부서짐 · 기둥에서
 * 산허리 논으로 번지는 금빛 벼락 · "봤지?! 더 줬다고 했잖아!" · 보는 이들의 눈 하나 "…모래시계 영감은 또 구경만 하네." · "ㄳ") → 마지막 하나를 셈</li>
 * </ul>
 * 9-3 · 9-4 동안 사당의 밤 벼락 (FieldShrines) 은 쉼 (틈이 벼락을 먹는 중). 흔들림 없음 (사용자 "화면 흔들림은 넣지마 멀미나").
 */
public final class Ch9Scenes {
    private Ch9Scenes() {}

    static final String CH = "ch9";
    static final String SEEN_EMPTY = "rpg_ch9_empty";
    static final String SEEN_SWALLOW = "rpg_ch9_swallow";
    /** 연출 길이 (틱) */
    public static final int EMPTY = 320;
    public static final int SWALLOW = 420;
    public static final int FINALE = 660;
    /** 논 · 마당: 시작하는 거리 · 그만두는 거리 */
    static final double PADDY_NEAR = 26, PADDY_LEAVE = 64;
    static final double YARD_NEAR = 16, YARD_LEAVE = 48;
    /** 자리표 bolt (기둥 꼭대기 피뢰침 위) → 마당 바닥 (발) · 틈 (기둥 꼭대기 위) */
    static final double PILLAR = 29, CRACK_UP = 10;
    /** 한꺼번에 있는 몬스터 · 부르는 틈 (틱) */
    static final int BORERS = 3, JELLIES = 3, BEHEMOTHS = 2;

    static final double[] VIOLET = {0.66, 0.34, 1.0};
    static final double[] PINK = {1.0, 0.31, 0.85};
    static final double[] LIGHT = {1.0, 0.86, 0.98};
    static final double[] GOLD = {1.0, 0.84, 0.3};
    static final double[] RICE = {1.0, 0.97, 0.82};
    /** 속이 빈 이삭 껍질 (마른 짚빛) */
    static final double[] HUSK = {0.86, 0.74, 0.46};
    /** 이나에의 몸 (금빛 한 색 — 보스 laeta actor.light 와 같음) */
    static final int BODY_LIGHT = 0xFFDB5C;
    static final double BODY_SCALE = 11;

    /** 그 사람의 물결 하나 (9-2 논 · 9-3 / 9-4 마당) */
    static final class Run {
        final int step;
        final List<UUID> mobs = new ArrayList<>();
        long next;
        boolean scene;
        /** 틈이 열려 있는지 (9-3 연출 뒤 · 9-4) · 마지막 연출 중 */
        boolean crack;
        boolean finale;
        long nextBolt;
        RigActor lara;
        RigActor body;
        /** 이나에의 몸: 솟기 시작하는 자리 (땅속) · 솟기 시작한 틱 · 가라앉기 시작한 틱 (0 = 아직) */
        Vec3 bodyFrom;
        float bodyYaw;
        long bodyT0;
        long bodySink;
        /** 「넘치는 벼락」 이 끝남 (건너뛰어도 — 늦게 오는 장면 일을 멈춤) */
        boolean ended;
        boolean film;

        Run(int step) {
            this.step = step;
        }
    }

    static final Map<UUID, Run> RUNS = new HashMap<>();
    /** 물결의 몬스터 → 지키는 사람 */
    static final Map<UUID, UUID> OWNER = new HashMap<>();
    /** 영상 · 시험: 연출 수 */
    public static int empties, swallows, finales;
    static final Set<UUID> FILMING = new HashSet<>();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Ch9Scenes::tick);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> died(entity));
        var prevPlace = Quests.scenePlace;
        Quests.scenePlace = (p, q) -> {
            Vec3 v = place(p, q);
            return v != null ? v : prevPlace.apply(p, q);
        };
        var prevHush = FieldShrines.hush;
        FieldShrines.hush = p -> prevHush.test(p) || yardRun(p);
    }

    // ------------------------------------------------------------ 자리 · 상태

    static Vec3 mark(String id) {
        return StoryScenes.mark(id);
    }

    static Quest quest(int step) {
        return Quests.getQuest(SideQuests.nationId(CH, step));
    }

    static String status(ServerPlayer p, int step) {
        Quest q = quest(step);
        return q == null || p == null ? "" : Quests.statusOf(p, q);
    }

    /** 그 단계를 받았는지 (진행 · 보고 · 끝) */
    static boolean reached(ServerPlayer p, int step) {
        String s = status(p, step);
        return s.equals("active") || s.equals("ready") || s.equals("done");
    }

    /** 9장을 마쳤는지 */
    public static boolean chapterDone(ServerPlayer p) {
        return p != null && status(p, 5).equals("done");
    }

    /** 연출 · 관전 · 죽음 · 섬 맵 밖 · 대화창이 열림 (사당지기에게 받자마자 대화가 닫힐 때까지 기다림) */
    static boolean busy(ServerPlayer p) {
        return Cutscene.watching(p) || p.isSpectator() || !p.isAlive() || !FieldWorld.isField(p.level()) || mmorpg.fabric.ui.Forms.isOpen(p);
    }

    static double hdist(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    static Vec3 flat(Vec3 v) {
        double n = Math.hypot(v.x, v.z);
        return n < 1e-6 ? new Vec3(0, 0, -1) : new Vec3(v.x / n, 0, v.z / n);
    }

    static Vec3 lerpV(Vec3 a, Vec3 b, double k) {
        return new Vec3(a.x + (b.x - a.x) * k, a.y + (b.y - a.y) * k, a.z + (b.z - a.z) * k);
    }

    static double random() {
        return BossKit.random();
    }

    /** 마당 바닥 (기둥 밑 — 발 높이) · 틈 (기둥 꼭대기 위) · 라라가 서는 곳 (기둥 앞 — 석등 둘 사이 · 히비키 곁을 비켜) */
    static Vec3 yard() {
        Vec3 b = mark("bolt");
        return b == null ? null : b.subtract(0, PILLAR, 0);
    }

    static Vec3 crack() {
        Vec3 b = mark("bolt");
        return b == null ? null : b.add(0, CRACK_UP, 0);
    }

    static Vec3 laraAt(Vec3 base) {
        return base.add(-0.8, 0, 4.0);
    }

    /** 물 논 한가운데 (자리표는 남쪽 두렁 위 — 사당 쪽으로 6칸) */
    static Vec3 paddy() {
        Vec3 c = mark("ch9_paddy");
        Vec3 b = mark("bolt");
        if (c == null) return null;
        return b == null ? c : c.add(flat(b.subtract(c)).scale(6));
    }

    /** 길 안내 (이야기 자리 목표): 9-2 = 산허리 논 · 9-3 · 9-4 = 벼락 기둥 앞 마당 */
    static Vec3 place(ServerPlayer p, Quest q) {
        if (p == null || q == null || !FieldWorld.isField(p.level())) return null;
        if (q.id.equals(SideQuests.nationId(CH, 2))) return mark("ch9_paddy");
        if (q.id.equals(SideQuests.nationId(CH, 3)) || q.id.equals(SideQuests.nationId(CH, 4))) {
            Vec3 base = yard();
            return base == null ? null : base.add(0, 0, 9);
        }
        return null;
    }

    /** 이 사람이 마당 물결 (9-3 · 9-4) 중인지 — 사당의 밤 벼락을 쉼 */
    static boolean yardRun(ServerPlayer p) {
        Run r = p == null ? null : RUNS.get(p.getUUID());
        return r != null && r.step >= 3 && !r.finale;
    }

    /** 남은 몬스터 수 (그 단계의 목표 − 이미 셈) */
    static int need(ServerPlayer p, int step) {
        Quest q = quest(step);
        return q == null ? 0 : (int) Math.max(0, q.count - Quests.progressOf(p, q));
    }

    // ------------------------------------------------------------ 인사 (한마당 장터의 이네 · 라라 — QuestTalk.storyGreeting)

    /** 9장을 받은 뒤 · 마친 뒤의 이네 · 라라 인사 (아니면 null — 서장 인사 그대로) */
    public static String storyGreet(ServerPlayer sp, String key) {
        if (sp == null || key == null) return null;
        if (key.equals("main_34")) {
            if (chapterDone(sp)) return "고향에서 햅쌀이 왔어요. 한 톨도 비지 않았대요!|…이삭이 원래 이렇게 무거운 거였네요.";
            if (status(sp, 5).equals("active")) return "…모험가님? 손에 든 그거… 이삭인가요?";
            if (reached(sp, 1)) return "고향 논… 괜찮을까요. 촌장님은 편지를 읽으셨겠죠?";
            return null;
        }
        if (key.equals("main_35")) {
            if (status(sp, 4).equals("done")) return "떡 사! 하나 사면 다섯 개 얹어 줄게! …아니 여섯 개!|…칭찬은 천천히 해도 돼. 아주 천천히.";
            if (reached(sp, 1)) return "(광주리가 비어 있다)|…먼저 가 있을게. 아니, 벌써 가 있어. 신경 쓰지 마.";
            return null;
        }
        return null;
    }

    // ------------------------------------------------------------ 살피기

    static void tick(MinecraftServer server) {
        long now = Tasks.now();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Run r = RUNS.get(p.getUUID());
            if (r != null && r.step >= 3) BossSky.show(p, 18000);
            if (r != null && r.body != null && r.body.alive()) bodyTick(p.level(), r, now);
            if (now % 10 != 0) continue;
            try {
                check(p, r, now);
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[ch9] scene check {}", p.getName().getString(), e);
            }
        }
        if (now % 100 == 0) RUNS.keySet().removeIf(id -> {
            if (server.getPlayerList().getPlayer(id) != null) return false;
            Run r = RUNS.get(id);
            if (r != null) clear(server.overworld(), r);
            OWNER.values().removeIf(id::equals);
            return true;
        });
    }

    static void check(ServerPlayer p, Run r, long now) {
        if (r != null && (r.film || r.scene)) return;
        if (busy(p)) return;
        if (status(p, 2).equals("active")) {
            paddyWatch(p, r, now);
            return;
        }
        if (status(p, 3).equals("active")) {
            yardWatch(p, r, now, 3);
            return;
        }
        if (status(p, 4).equals("active")) {
            yardWatch(p, r, now, 4);
            return;
        }
        if (r != null) stop(p, r, r.step >= 2 && status(p, r.step).equals("ready"));
    }

    /** 9-2: 논에 오면 (처음은 연출 「빈 이삭」) 물 논에서 굴착자가 솟음 */
    static void paddyWatch(ServerPlayer p, Run r, long now) {
        Vec3 c = paddy();
        if (c == null) return;
        UUID id = p.getUUID();
        double d = hdist(p.position(), c);
        if (r == null) {
            if (d > PADDY_NEAR || Math.abs(p.getY() - c.y) > 14) return;
            r = new Run(2);
            RUNS.put(id, r);
            if (!p.entityTags().contains(SEEN_EMPTY)) {
                p.addTag(SEEN_EMPTY);
                r.scene = true;
                Run rr = r;
                Tasks.later(20, () -> {
                    if (p.isRemoved() || RUNS.get(id) != rr) return;
                    emptyScene(p, rr, true);
                });
                return;
            }
            r.next = now + 20;
            Notify.title(p, "§6사각사각", "§7이삭을 갉는 것을 쫓아라", 10, 50, 20);
        }
        if (r.step != 2 || d > PADDY_LEAVE) {
            stop(p, r, false);
            return;
        }
        prune(p, r);
        if (now >= r.next && r.mobs.size() < Math.min(BORERS, need(p, 2))) {
            r.next = now + 50;
            spawnBorer(p, r, c);
        }
    }

    /** 9-3 · 9-4: 마당에 오면 밤 — 9-3 은 (처음은 연출 「삼켜진 벼락」) 틈에서 해파리, 9-4 는 라라가 북을 치고 틈에서 거수 */
    static void yardWatch(ServerPlayer p, Run r, long now, int step) {
        Vec3 base = yard();
        Vec3 C = crack();
        if (base == null || C == null) return;
        UUID id = p.getUUID();
        double d = hdist(p.position(), base);
        if (r == null) {
            if (d > YARD_NEAR || Math.abs(p.getY() - base.y) > 8) return;
            r = new Run(step);
            RUNS.put(id, r);
            if (step == 3) {
                if (!p.entityTags().contains(SEEN_SWALLOW)) {
                    p.addTag(SEEN_SWALLOW);
                    r.scene = true;
                    Notify.title(p, "§5사당의 밤", "§7벼락 기둥을 지켜보라", 10, 50, 20);
                    BossKit.play(p.level(), "entity.lightning_bolt.thunder", base.add(0, 30, -40), 0.6, 0.5);
                    Run rr = r;
                    Tasks.later(50, () -> {
                        if (p.isRemoved() || RUNS.get(id) != rr) return;
                        swallowScene(p, rr, true);
                    });
                    return;
                }
                r.crack = true;
                r.next = now + 30;
                Notify.title(p, "§5사당의 밤", "§7틈에서 내려오는 것을 막아라", 10, 50, 20);
            } else {
                r.crack = true;
                r.lara = spawnLara(p, laraAt(base));
                r.next = now + 60;
                Notify.title(p, "§6더 줬다고", "§7라라가 북을 치는 동안 틈에서 떨어지는 것을 막아라", 10, 60, 20);
                Notify.notify(p, "§e라라§7: §f막아! 내가 주는 동안!", 80);
            }
        }
        if (r.step != step || d > YARD_LEAVE) {
            stop(p, r, false);
            return;
        }
        prune(p, r);
        ServerLevel level = p.level();
        if (r.crack && now % 20 == 0) crackFx(level, C, 1.0);
        if (r.crack && now >= r.nextBolt) {
            r.nextBolt = now + 100 + (long) (random() * 60);
            swallowBolt(level, C);
        }
        if (step == 4 && r.lara != null && now % 40 == 0) drum(level, r.lara, laraAt(base));
        int cap = step == 3 ? JELLIES : BEHEMOTHS;
        if (now >= r.next && r.mobs.size() < Math.min(cap, need(p, step))) {
            r.next = now + (step == 3 ? 50 : 70);
            spawnFromCrack(p, r, step == 3 ? "void_jelly" : "void_behemoth", base, C);
        }
    }

    static void prune(ServerPlayer p, Run r) {
        r.mobs.removeIf(id -> {
            Entity e = p.level().getEntity(id);
            boolean gone = e == null || !e.isAlive();
            if (gone) OWNER.remove(id);
            return gone;
        });
    }

    /** 물결을 그만둠 (몬스터 · 배우를 치움). done = 목표를 채움 → 보고하러 갈 곳 */
    static void stop(ServerPlayer p, Run r, boolean done) {
        RUNS.remove(p.getUUID());
        clear(p.level(), r);
        if (!done) return;
        switch (r.step) {
            case 2 -> Notify.notify(p, "§6[메인] §f논이 조용해졌다 · 산꼭대기 사당의 히비키에게 알리자");
            case 3 -> Notify.notify(p, "§6[메인] §f틈이 잠잠해졌다 · 히비키에게 돌아가자");
            default -> Notify.notify(p, "§6[메인] §f이삭이 고개를 숙였다 · 본전의 번개 왕 도도로키에게 가자");
        }
    }

    static void clear(ServerLevel level, Run r) {
        for (UUID id : r.mobs) {
            OWNER.remove(id);
            Entity e = level.getEntity(id);
            if (e != null && e.isAlive()) e.discard();
        }
        r.mobs.clear();
        if (r.lara != null) r.lara.remove();
        if (r.body != null) r.body.remove();
        r.lara = null;
        r.body = null;
    }

    /** 물결의 몬스터가 죽음 → 그 사람의 단계를 하나 셈 (9-4 의 마지막 거수는 연출 「넘치는 벼락」 뒤에) */
    static void died(LivingEntity e) {
        UUID who = OWNER.remove(e.getUUID());
        if (who == null || !(e.level() instanceof ServerLevel level)) return;
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(who);
        if (p == null) return;
        Run r = RUNS.get(who);
        if (r == null) return;
        r.mobs.remove(e.getUUID());
        if (r.film) return;
        if (r.step == 4) {
            Quest q = quest(4);
            if (q != null && Quests.progressOf(p, q) + 1 >= q.count) {
                if (!r.finale) {
                    for (UUID id : new ArrayList<>(r.mobs)) {
                        OWNER.remove(id);
                        Entity m = level.getEntity(id);
                        if (m != null && m.isAlive()) m.discard();
                    }
                    r.mobs.clear();
                    Tasks.later(16, () -> {
                        if (!p.isRemoved() && RUNS.get(who) == r) finale(p, r, true);
                    });
                    r.finale = true;
                    r.scene = true;
                }
                return;
            }
        }
        int n = Quests.sceneStep(p, SideQuests.nationId(CH, r.step), 1);
        if (r.step == 4 && n > 0) {
            String say = switch (n) {
                case 1 -> "§e라라§7: §f하나! 잘했어!";
                case 2 -> "§e라라§7: §f둘! …칭찬은 나중에 해 줄게.";
                default -> "§e라라§7: §f좋아! 하나만 더!";
            };
            Tasks.later(30, () -> {
                if (!p.isRemoved()) Notify.notify(p, say, 60);
            });
        }
    }

    // ------------------------------------------------------------ 몬스터

    /** 물 논에서 굴착자 하나 (논 둘레 4 ~ 9칸 — 물이 솟구치며) */
    static RpgMonster spawnBorer(ServerPlayer p, Run r, Vec3 c) {
        ServerLevel level = p.level();
        double a = random() * Math.PI * 2;
        double rr = 4 + random() * 5;
        int x = (int) Math.floor(c.x + Math.cos(a) * rr);
        int z = (int) Math.floor(c.z + Math.sin(a) * rr);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (Math.abs(y - c.y) > 6) y = (int) Math.floor(c.y);
        Vec3 at = new Vec3(x + 0.5, y, z + 0.5);
        level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.3, at.z, 40, 0.8, 0.3, 0.8, 0.2);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 0.6, at.z, 20, 0.5, 0.4, 0.5, 0.05);
        BossKit.play(level, "entity.player.splash", at, 0.8, 0.8);
        BossKit.play(level, "block.crop.break", at, 0.6, 1.0);
        RpgMonster m = Monsters.spawnAt(level, "void_borer", at, BossKit.yawTo(at, p.position()));
        if (m != null) {
            r.mobs.add(m.getUUID());
            OWNER.put(m.getUUID(), p.getUUID());
        }
        return m;
    }

    /** 틈에서 하나 (마당 남쪽 반 — 기둥에서 7 ~ 12칸): 틈에서 검보라 줄기가 떨어지고 그 자리에 섬 */
    static void spawnFromCrack(ServerPlayer p, Run r, String kind, Vec3 base, Vec3 C) {
        ServerLevel level = p.level();
        double a = (0.12 + random() * 0.76) * Math.PI;
        double rr = 7 + random() * 5;
        Vec3 at = new Vec3(base.x + Math.cos(a) * rr, base.y, base.z + Math.sin(a) * rr);
        RuneKit.flyStreak(level, C, at.add(0, 0.5, 0), 60, VIOLET, LIGHT, 0.5, 0.18);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, C.x, C.y, C.z, 30, 0.6, 0.6, 0.6, 0.2);
        BossKit.play(level, "block.end_portal_frame.fill", C, 0.6, 1.4);
        UUID who = p.getUUID();
        Tasks.later(12, () -> {
            if (p.isRemoved() || RUNS.get(who) != r) return;
            RuneKit.novaRing(level, at, 0.6, kind.equals("void_behemoth") ? 6 : 3.5, VIOLET, LIGHT, Opt.of("life", 0.5));
            if (kind.equals("void_behemoth")) BossKit.play(level, "block.anvil.land", at, 0.5, 0.9);
            RpgMonster m = Monsters.spawnAt(level, kind, at, BossKit.yawTo(at, p.position()));
            if (m != null) {
                r.mobs.add(m.getUUID());
                OWNER.put(m.getUUID(), who);
            }
        });
    }

    // ------------------------------------------------------------ 틈 · 벼락 · 배우

    /** 기둥 위 허공의 틈 (검보라 — life 초) */
    static void crackFx(ServerLevel level, Vec3 C, double life) {
        RuneKit.rfx2(level, "rift", C, Opt.of("dir", new Vec3(0, 1, 0), "size", 2.0, "life", life + 0.3, "grow", 0.25, "alpha", 0.92, "fade", 0.3), PINK, LIGHT);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, C.x, C.y, C.z, 6, 0.5, 0.5, 0.5, 0.03);
    }

    /** 하늘에서 내려온 벼락이 틈에 먹힘 (기둥에 닿지 않음) */
    static void swallowBolt(ServerLevel level, Vec3 C) {
        CommonSkills.shrineBolt(level, C, 40, null);
        crackFx(level, C, 1.4);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, C.x, C.y, C.z, 50, 0.4, 0.4, 0.4, 0.25);
        BossKit.play(level, "entity.lightning_bolt.thunder", C, 1.3, 1.2);
        BossKit.play(level, "entity.warden.sonic_charge", C, 1.4, 0.9);
    }

    /** 떡장수 라라 (그 사람에게만 · 밤에도 또렷이) */
    static RigActor spawnLara(ServerPlayer p, Vec3 at) {
        return RigActor.spawnFor(p.level(), at, 0F, new RigActor.Look("/assets/rpg/textures/entity/god/lara.png", true, null, null, null).bright(), p.getUUID());
    }

    /** 라라가 북을 침 (두 손을 하늘로 · 금빛 불티 · 북소리) */
    static void drum(ServerLevel level, RigActor lara, Vec3 at) {
        if (lara == null || !lara.alive()) return;
        lara.play("rn_thundercloud", 0.7F);
        Vec3 hand = at.add(0, 2.3, 0);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, hand.x, hand.y, hand.z, 12, 0.4, 0.3, 0.4, 0.15);
        level.sendParticles(ParticleTypes.WAX_ON, hand.x, hand.y, hand.z, 8, 0.5, 0.3, 0.5, 0.05);
        BossKit.play(level, "block.note_block.basedrum", at, 0.7, 1.2);
    }

    /** 이나에의 몸 (사당 뒤에서 솟음 — 금빛 한 색 · 등의 북 고리째 · 그 사람에게만) */
    static RigActor spawnBody(ServerPlayer p, Vec3 at, float yaw) {
        GodNpcs.God g = GodNpcs.get("laeta");
        RigActor.Look look = new RigActor.Look("/assets/rpg/textures/entity/god/laeta.png", true, "rpg:god/laeta_head", "rpg:god/laeta_bachi", "rpg:god/laeta_masu")
                .withProps(g != null ? g.props() : List.of()).light(BODY_LIGHT);
        RigActor a = RigActor.spawnFor(p.level(), at, yaw, look, p.getUUID());
        a.scaleTo(2F);
        return a;
    }

    /** 몸: 솟아오름 (bodyT0 부터 60틱 — 크기 2 → 11 · 땅속에서 12칸 위로), 그 뒤 숨 쉬듯. 끝에는 가라앉음 (bodySink 부터 40틱) */
    static void bodyTick(ServerLevel level, Run r, long now) {
        if (r.bodyFrom == null || now < r.bodyT0) return;
        double k = Math.max(0, Math.min(1, (now - r.bodyT0) / 60.0));
        double e = 1 - Math.pow(1 - k, 3);
        if (r.bodySink > 0) {
            double s = Math.max(0, Math.min(1, (now - r.bodySink) / 40.0));
            e *= 1 - s * s;
            if (s >= 1) {
                r.body.remove();
                r.body = null;
                return;
            }
        }
        double breath = Math.sin(now * 0.05) * 0.15 * e;
        r.body.scaleTo((float) (2 + (BODY_SCALE - 2) * e + breath));
        r.body.moveTo(r.bodyFrom.add(0, BODY_RISE * e, 0), r.bodyYaw);
        if (now % 6 == 0 && k >= 1 && r.bodySink == 0) {
            Vec3 at = r.body.position();
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + BODY_SCALE * 1.2, at.z, 4, BODY_SCALE * 0.4, BODY_SCALE * 0.6, BODY_SCALE * 0.4, 0.05);
        }
    }

    /** 몸이 솟는 높이 (땅속 → 발이 마당보다 조금 아래 — 사당 뒤는 산이 내려감) · 기둥에서 북쪽 · 서쪽으로 (본전 지붕에 가리지 않게 — 2026-12-29 영상) */
    static final double BODY_RISE = 12, BODY_BACK = 26, BODY_SIDE = -20;

    // ------------------------------------------------------------ 「빈 이삭」 (9-2)

    /**
     * 연출 「빈 이삭」 (약 16초 — EMPTY 틱): 1 산허리 논 너머 산꼭대기 사당 · 9장 제목 → 2 물 논 위를 낮게 — 속이 빈 이삭 껍질이 바람에 날리고 물 밑에 검보라 불티 ·
     * 고헤이 (목소리) "이삭은 패는데…" → 3 물이 떨리고 굴착자가 솟음 "밤마다 사각사각…" → 물결. count = 퀘스트를 셈 (영상은 셈 없이)
     */
    static void emptyScene(ServerPlayer p, Run r, boolean count) {
        ServerLevel level = p.level();
        Vec3 c = paddy();
        Vec3 B = mark("bolt");
        if (c == null || B == null) {
            r.scene = false;
            return;
        }
        empties++;
        r.scene = true;
        Vec3 up = flat(B.subtract(c));
        Vec3 back = up.scale(-1);
        Vec3 side = new Vec3(-up.z, 0, up.x);
        double wy = c.y - 0.1;
        // 속이 빈 이삭 껍질 (마른 짚빛 — 바람에 날려 오름) · 물 밑 검보라 불티 · 사각사각
        for (int t = 96; t < 300; t += 3) {
            int tt = t;
            Tasks.later(t, () -> {
                for (int i = 0; i < 3; i++) {
                    double a = random() * Math.PI * 2;
                    double rr = 1.5 + random() * 9;
                    Vec3 q = new Vec3(c.x + Math.cos(a) * rr, wy + 0.5 + random() * 1.1, c.z + Math.sin(a) * rr);
                    SkillFx.fx(level, "rpg:ember", q, Opt.of("size", 0.32, "life", 1.6, "speed", 0.35, "color", HUSK, "alpha", 0.9));
                }
                if (tt % 9 == 0) {
                    double a = random() * Math.PI * 2;
                    double rr = random() * 8;
                    level.sendParticles(ParticleTypes.REVERSE_PORTAL, c.x + Math.cos(a) * rr, wy + 0.2, c.z + Math.sin(a) * rr, 4, 0.3, 0.05, 0.3, 0.02);
                }
                if (tt % 12 == 0) BossKit.play(level, "block.crop.break", c.add(side.scale((random() - 0.5) * 10)), 1.4 + random() * 0.4, 0.5);
            });
        }
        BossKit.play(level, "item.elytra.flying", c, 0.5, 0.35);
        // 3 물이 떨리고 굴착자가 솟음
        Tasks.later(222, () -> level.sendParticles(ParticleTypes.SPLASH, c.x, wy + 0.2, c.z, 80, 4, 0.1, 4, 0.1));
        for (int i = 0; i < BORERS; i++) {
            Tasks.later(236 + i * 26, () -> {
                if (p.isRemoved() || (count && RUNS.get(p.getUUID()) != r)) return;
                spawnBorer(p, r, c);
            });
        }
        Vec3 peak = B.add(0, -6, 0);
        List<Cutscene.Shot> shots = List.of(
                // 1 논 너머 산꼭대기 사당 (뒤에서 높이 — 단마다 물이 비친 계단 논)
                new Cutscene.Shot(c.add(back.scale(13)).add(side.scale(5)).add(0, 11, 0), c.add(back.scale(10)).add(side.scale(4)).add(0, 9, 0),
                        c.add(up.scale(24)).add(0, 10, 0), peak, 100),
                // 2 물 논 위를 낮게 (단을 따라 옆으로)
                new Cutscene.Shot(c.add(side.scale(8)).add(back.scale(2)).add(0, 2.2, 0), c.add(side.scale(-4)).add(back.scale(1)).add(0, 1.8, 0), c.add(0, 0.6, 0),
                        c.add(up.scale(4)).add(0, 0.5, 0), 115),
                // 3 물러나며 — 물이 떨리고 굴착자가 솟음
                new Cutscene.Shot(c.add(back.scale(7)).add(0, 2.8, 0), c.add(back.scale(10)).add(0, 4.2, 0), c.add(0, 0.8, 0), c.add(0, 0.4, 0), EMPTY - 215));
        List<Cutscene.Line> lines = List.of(
                new Cutscene.Line(14, 96, null, "§69장\n§7빈 이삭"),
                new Cutscene.Line(112, 208, "고헤이", "이삭은 패는데… 까 보면 속이 비었소."),
                new Cutscene.Line(226, EMPTY - 4, "고헤이", "밤마다 사각사각. …바로 저 소리요."));
        Cutscene.play(level, List.of(p), shots, lines, () -> {
            r.scene = false;
            r.next = Tasks.now() + 40;
            if (!p.isRemoved() && count) Notify.notify(p, "§6[메인] §f물 논을 갉는 공허 굴착자를 쫓아라");
        });
    }

    // ------------------------------------------------------------ 「삼켜진 벼락」 (9-3)

    /**
     * 연출 「삼켜진 벼락」 (약 21초 — SWALLOW 틱 · 밤): 1 기둥 밑에서 올려다봄 · 히비키 "곧 떨어질 거예요" → 2 하늘에서 내려온 벼락이 기둥 꼭대기 열 칸 위에서 끊기고
     * 허공에 틈이 열려 삼킴 (두 번) → 3 틈 가까이 — 검보라 가루가 논 쪽으로 흩날림 "벼락이… 먹혔어요." → 4 마당 — 틈에서 내려오는 해파리 "틈에서 무언가 내려와요!"
     */
    static void swallowScene(ServerPlayer p, Run r, boolean count) {
        ServerLevel level = p.level();
        Vec3 base = yard();
        Vec3 B = mark("bolt");
        Vec3 C = crack();
        if (base == null || B == null || C == null) {
            r.scene = false;
            return;
        }
        swallows++;
        r.scene = true;
        Tasks.later(30, () -> BossKit.play(level, "entity.lightning_bolt.thunder", C.add(0, 30, -30), 0.6, 0.6));
        // 2 벼락이 틈에 먹힘 (두 번)
        Tasks.later(140, () -> {
            r.crack = true;
            swallowBolt(level, C);
            RuneKit.rfx2(level, "rift", C, Opt.of("dir", new Vec3(0, 1, 0), "size", 2.8, "life", 3.0, "grow", 0.5, "alpha", 0.95, "fade", 0.3), PINK, LIGHT);
            BossKit.play(level, "block.glass.break", C, 0.6, 1.0);
        });
        Tasks.later(178, () -> swallowBolt(level, C));
        for (int t = 150; t < SWALLOW; t += 20) Tasks.later(t, () -> crackFx(level, C, 1.0));
        // 3 검보라 가루가 논 쪽 (남쪽 아래) 으로 흩날림
        for (int t = 200; t < 300; t += 4) {
            Tasks.later(t, () -> {
                for (int i = 0; i < 3; i++) {
                    double a = (0.1 + random() * 0.8) * Math.PI;
                    Vec3 to = C.add(Math.cos(a) * (10 + random() * 14), -10 - random() * 12, Math.sin(a) * (10 + random() * 14));
                    RuneKit.flyStreak(level, C, to, 10, VIOLET, LIGHT, 0.22, 0.06);
                }
            });
        }
        Tasks.later(206, () -> BossKit.play(level, "entity.warden.nearby_closer", C, 0.8, 0.8));
        // 4 틈에서 내려오는 해파리
        for (int i = 0; i < JELLIES; i++) {
            Tasks.later(306 + i * 26, () -> {
                if (p.isRemoved() || (count && RUNS.get(p.getUUID()) != r)) return;
                spawnFromCrack(p, r, "void_jelly", base, C);
            });
        }
        List<Cutscene.Shot> shots = List.of(
                // 1 기둥 밑 (남쪽 — 큰 도리이 안쪽) 에서 기둥 꼭대기를 올려다봄
                new Cutscene.Shot(base.add(-1.0, 1.6, 9), base.add(-0.6, 1.8, 7.2), base.add(0, 14, 0), B, 110),
                // 2 기둥 꼭대기 옆 높이 — 벼락이 틈에서 끊김
                new Cutscene.Shot(B.add(11, 2, 7), B.add(9, 4, 5.5), B.add(0, 4, 0), C, 90),
                // 3 틈 가까이
                new Cutscene.Shot(C.add(5, -1.5, 5), C.add(4, -1, 3.6), C, C, 100),
                // 4 마당 동쪽 높이 (벚나무 사이) — 틈에서 남쪽 마당으로 내려오는 해파리
                new Cutscene.Shot(base.add(8.5, 5.5, 2.5), base.add(7.5, 4.5, 1.5), C, base.add(-2, 2, 9), SWALLOW - 300));
        List<Cutscene.Line> lines = List.of(
                new Cutscene.Line(20, 104, "히비키", "곧 떨어질 거예요. …보세요."),
                new Cutscene.Line(212, 296, "히비키", "벼락이… 먹혔어요."),
                new Cutscene.Line(320, SWALLOW - 4, "히비키", "틈에서 무언가 내려와요!"));
        Cutscene.play(level, List.of(p), shots, lines, () -> {
            r.scene = false;
            r.crack = true;
            r.next = Tasks.now() + 40;
            r.nextBolt = Tasks.now() + 120;
            if (!p.isRemoved() && count) Notify.notify(p, "§6[메인] §f틈에서 내려오는 공허 해파리를 막아라");
        });
    }

    // ------------------------------------------------------------ 「넘치는 벼락」 (9-4 끝)

    /**
     * 연출 「넘치는 벼락」 (약 33초 — FINALE 틱 · 밤): 1 라라가 두 손을 하늘로 "자, 이번엔 진짜로 — 넘치게!" → 2 사당 뒤에서 솟는 이나에의 몸 (금빛 · 등의 북 고리)
     * · 이름 카드 → 3 큰 북 셋 · 틈에 내리꽂히는 큰 벼락 — 틈이 부서짐 → 4 산허리 위 높이서: 기둥에 떨어진 벼락이 산허리 논으로 번지며 금빛 벼락이 차례로 →
     * 5 라라 "봤지?! 더 줬다고 했잖아!" → 6 돌아서서 하늘의 눈 하나를 올려다봄 "…모래시계 영감은 또 구경만 하네." → 7 "…네가 다 치웠네? ㄳ" → 몸이 가라앉고 라라는
     * 벼락과 함께 사라짐. count = 끝나면 9-4 의 마지막 하나를 셈
     */
    static void finale(ServerPlayer p, Run r, boolean count) {
        ServerLevel level = p.level();
        Vec3 base = yard();
        Vec3 B = mark("bolt");
        Vec3 C = crack();
        if (base == null || B == null || C == null) {
            r.scene = false;
            r.finale = false;
            return;
        }
        finales++;
        r.finale = true;
        r.scene = true;
        Vec3 L = laraAt(base);
        if (r.lara == null || !r.lara.alive()) r.lara = spawnLara(p, L);
        RigActor lara = r.lara;
        lara.moveTo(L, 0F);
        Vec3 stand = base.add(1.5, 0.05, 8.5);
        BossKit.teleport(p, stand, L.add(0, 1.6, 0));
        // 1 두 손을 하늘로
        Tasks.later(6, () -> lara.play("rn_thundercloud", 0.6F));
        for (int t = 6; t < 96; t += 6) {
            Tasks.later(t, () -> {
                Vec3 h = L.add(0, 2.4, 0);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, h.x, h.y, h.z, 6, 0.4, 0.4, 0.4, 0.1);
                level.sendParticles(ParticleTypes.WAX_ON, h.x, h.y, h.z, 4, 0.5, 0.5, 0.5, 0.04);
            });
        }
        // 2 사당 뒤 (본전 북서쪽 — 지붕에 가리지 않게) 에서 솟는 이나에의 몸 · 마당을 봄
        Vec3 bodyAt = base.add(BODY_SIDE, -BODY_RISE - 4, -BODY_BACK);
        Vec3 bodyTop = base.add(BODY_SIDE, 16, -BODY_BACK);
        float bodyYaw = BossKit.yawTo(bodyAt, base);
        Tasks.later(90, () -> {
            if (p.isRemoved() || r.ended) return;
            r.body = spawnBody(p, bodyAt, bodyYaw);
            r.bodyFrom = bodyAt;
            r.bodyYaw = bodyYaw;
            r.bodyT0 = Tasks.now();
            r.bodySink = 0;
            BossKit.play(level, "block.respawn_anchor.charge", bodyTop.add(0, -8, 0), 0.5, 2.0);
            BossKit.play(level, "entity.lightning_bolt.thunder", bodyTop, 0.5, 1.0);
        });
        // 틈은 부서질 때까지 그대로 (연출 동안은 살피기가 쉬므로 여기서)
        for (int t = 0; t < 270; t += 20) Tasks.later(t, () -> {
            if (!r.ended) crackFx(level, C, 1.0);
        });
        // 3 큰 북 셋 → 틈에 내리꽂히는 큰 벼락 (틈이 부서짐)
        for (int i = 0; i < 3; i++) {
            int ii = i;
            Tasks.later(214 + i * 18, () -> {
                if (r.body != null && r.body.alive()) r.body.pulse(1 + (ii * 3) % 8, 1F);
                BossKit.play(level, "block.note_block.basedrum", bodyTop.add(0, -6, 0), 0.5, 3.0);
                BossKit.play(level, "entity.lightning_bolt.thunder", bodyTop, 1.6, 0.6);
            });
        }
        Tasks.later(270, () -> {
            r.crack = false;
            CommonSkills.godBolt(level, C, 44, 3.2);
            RuneKit.rfx2(level, "rift", C, Opt.of("dir", new Vec3(0, 1, 0), "size", 4.5, "life", 0.6, "grow", 1.4, "alpha", 0.95, "fade", 0.6), PINK, LIGHT);
            RuneKit.skyFlare(level, C, 10, VIOLET, LIGHT, Opt.of("life", 0.6));
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, C.x, C.y, C.z, 140, 1.2, 1.2, 1.2, 0.6);
            level.sendParticles(ParticleTypes.END_ROD, C.x, C.y, C.z, 60, 1.0, 1.0, 1.0, 0.4);
            BossKit.play(level, "block.glass.break", C, 0.6, 2.0);
            BossKit.play(level, "entity.warden.sonic_boom", C, 1.3, 0.8);
        });
        // 4 기둥에 떨어진 벼락이 산허리 논으로 번짐 (남쪽 · 서쪽 비탈 — 기둥에서 차츰 멀리)
        Tasks.later(300, () -> {
            CommonSkills.godBolt(level, B, 40, 2.2);
            FieldShrines.strike(level, B);
            Vec3 foot = base.add(0, 2.2, 0);
            CommonSkills.voltRing(level, foot, 4.5, 1.0, GOLD, RICE);
        });
        for (int i = 0; i < 12; i++) {
            int ii = i;
            Tasks.later(312 + i * 9, () -> {
                double a = (0.35 + ((ii * 7) % 12) / 12.0 * 0.75 + (random() - 0.5) * 0.08) * Math.PI;
                double rr = 28 + ii * 6.5 + random() * 6;
                int x = (int) Math.floor(base.x + Math.cos(a) * rr);
                int z = (int) Math.floor(base.z + Math.sin(a) * rr);
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (y <= level.getMinY() + 1) return;
                Vec3 g = new Vec3(x + 0.5, y, z + 0.5);
                CommonSkills.godBolt(level, g, 30, 1.4);
                SkillFx.burst(level, g.add(0, 1.0, 0), GOLD, 2.6, 0.6);
                level.sendParticles(ParticleTypes.WAX_ON, g.x, g.y + 1, g.z, 50, 3.0, 0.8, 3.0, 0.05);
                level.sendParticles(ParticleTypes.END_ROD, g.x, g.y + 1, g.z, 16, 2.0, 0.6, 2.0, 0.08);
            });
        }
        for (int t = 300; t < 430; t += 5) {
            Tasks.later(t, () -> {
                // 금빛 쌀알 비 (마당 · 남쪽 비탈 위)
                for (int i = 0; i < 4; i++) {
                    Vec3 q = base.add((random() - 0.5) * 50, 16 + random() * 10, 6 + random() * 50);
                    RuneKit.flyStreak(level, q, q.add(0, -9, 0), 9, RICE, GOLD, 0.3, 0.1);
                }
            });
        }
        // 5 돌아서서 — "봤지?!"
        Tasks.later(424, () -> lara.play("cast_up", 0.8F));
        // 6 하늘의 눈 하나 (사당 뒤 위 — 라라가 돌아서서 올려다봄)
        Vec3 E = C.add(-14, 18, -12);
        float toEye = BossKit.yawTo(L, E);
        Tasks.later(522, () -> {
            if (r.ended) return;
            lara.moveTo(L, toEye);
            lara.look(0F, -40F);
        });
        for (int t = 528; t < 604; t += 3) {
            int tt = t;
            Tasks.later(t, () -> {
                if (r.ended) return;
                double open = tt < 540 ? (tt - 528) / 12.0 : tt > 588 ? Math.max(0, (604 - tt) / 16.0) : 1.0;
                Vec3 cam = Cutscene.camOf(p);
                Ch8Scenes.eye(p, E, cam != null ? cam : p.getEyePosition(), 1.4, open);
            });
        }
        Tasks.later(530, () -> SkillFx.playFor(p, "block.amethyst_block.resonate", 0.6F, 0.7));
        // 7 다시 돌아서서 — "ㄳ"
        Tasks.later(602, () -> {
            if (r.ended) return;
            lara.moveTo(L, 0F);
            lara.look(0F, 0F);
        });
        List<Cutscene.Shot> shots = List.of(
                // 1 라라 앞 (두 손을 하늘로)
                new Cutscene.Shot(L.add(0.6, 1.75, 3.6), L.add(0.4, 1.7, 2.8), L.add(0, 1.5, 0), L.add(0, 1.9, 0), 90),
                // 2 마당 남쪽에서 큰 도리이 사이로 — 본전 곁에서 솟는 이나에의 몸
                new Cutscene.Shot(base.add(7, 3.5, 17), base.add(5, 5, 14), base.add(BODY_SIDE * 0.4, 8, -20), bodyTop, 120),
                // 3 틈 곁 (큰 북 · 큰 벼락)
                new Cutscene.Shot(C.add(10, -3, 8), C.add(8, -2, 6.5), C, C.add(0, -2, 0), 90),
                // 4 산허리 위 높이서 사당과 비탈 (번지는 금빛 벼락)
                new Cutscene.Shot(base.add(-22, 22, 60), base.add(-16, 26, 48), base.add(0, 6, 0), base.add(0, -4, 24), 120),
                // 5 라라 가까이
                new Cutscene.Shot(L.add(0.5, 1.7, 3.0), L.add(0.3, 1.65, 2.4), L.add(0, 1.6, 0), L.add(0, 1.6, 0), 100),
                // 6 낮게 뒤에서 (너의 어깨 너머) — 돌아선 라라 너머 하늘의 눈 (기둥 금줄에 가리지 않게 북서쪽)
                new Cutscene.Shot(base.add(3, 1.5, 9.5), base.add(2.6, 1.7, 9), lerpV(L.add(0, 2.5, 0), E, 0.6), E, 80),
                // 7 라라 (다시 이쪽)
                Cutscene.Shot.hold(L.add(0.4, 1.7, 2.6), L.add(0, 1.6, 0), FINALE - 600));
        List<Cutscene.Line> lines = List.of(
                new Cutscene.Line(10, 86, "라라", "자, 이번엔 진짜로 — 넘치게!"),
                new Cutscene.Line(122, 204, null, "§6이나에\n§7번개 · 풍요의 신"),
                new Cutscene.Line(428, 516, "라라", "봤지?! 더 줬다고 했잖아!"),
                new Cutscene.Line(536, 598, "라라", "…모래시계 영감은 또 구경만 하네."),
                new Cutscene.Line(604, FINALE - 4, "라라", "저것들, 내가 치우려고 했는데. 네가 다 치웠네? ㄳ"));
        if (Cutscene.watching(p)) Cutscene.skip(p);
        Cutscene.play(level, List.of(p), shots, lines, () -> finaleEnd(p, r, count));
    }

    /** 「넘치는 벼락」 끝 (다 봤거나 건너뜀): 몸이 가라앉고 라라는 벼락과 함께 사라짐 → 마지막 하나를 셈 */
    static void finaleEnd(ServerPlayer p, Run r, boolean count) {
        if (r.ended) return;
        r.ended = true;
        ServerLevel level = p.level();
        if (r.body != null && r.body.alive() && r.bodySink == 0) r.bodySink = Tasks.now();
        RigActor lara = r.lara;
        if (lara != null && lara.alive()) {
            Vec3 at = lara.position();
            CommonSkills.godBolt(level, at, 26, 1.2);
            level.sendParticles(ParticleTypes.WAX_ON, at.x, at.y + 1, at.z, 30, 0.5, 0.8, 0.5, 0.05);
            lara.remove();
        }
        r.lara = null;
        r.crack = false;
        if (p.isRemoved()) return;
        if (count) Quests.sceneStep(p, SideQuests.nationId(CH, 4), 1);
        // 가라앉는 몸을 다 본 뒤 치움 (밤도 그때 걷힘 — 그동안 scene 이라 살피기가 물결을 다시 열지 않음)
        Tasks.later(44, () -> {
            r.scene = false;
            if (RUNS.get(p.getUUID()) == r && !r.film) stop(p, r, count && status(p, 4).equals("ready"));
        });
    }

    // ------------------------------------------------------------ 영상

    /**
     * 영상 (VanillaProbe scene:ch9_empty · ch9_swallow · ch9_finale — 섬 맵 세계): 그 연출의 자리로 옮기고 100틱 뒤 (땅이 생기게) 틂 (퀘스트 · 셈 없이). 옮긴 때부터
     * 연출 끝 (물결 조금) 까지의 틱 — 모르는 이름이면 0. 끝나면 물결 · 배우를 치움
     */
    public static int film(ServerPlayer p, String which) {
        UUID id = p.getUUID();
        Run old = RUNS.remove(id);
        if (old != null) clear(p.level(), old);
        if (Cutscene.watching(p)) Cutscene.skip(p);
        int len;
        switch (which) {
            case "ch9_empty" -> {
                Vec3 c = paddy();
                Vec3 B = mark("bolt");
                Vec3 m = mark("ch9_paddy");
                if (c == null || B == null || m == null) return 0;
                Run r = new Run(2);
                r.film = true;
                r.scene = true;
                RUNS.put(id, r);
                BossKit.teleport(p, m, c);
                Tasks.later(100, () -> {
                    if (!p.isRemoved() && RUNS.get(id) == r) emptyScene(p, r, false);
                });
                len = 100 + EMPTY + 60;
            }
            case "ch9_swallow" -> {
                Vec3 base = yard();
                if (base == null) return 0;
                Run r = new Run(3);
                r.film = true;
                r.scene = true;
                RUNS.put(id, r);
                BossKit.teleport(p, base.add(1.5, 0.05, 8.5), base.add(0, 3, 0));
                Tasks.later(100, () -> {
                    if (!p.isRemoved() && RUNS.get(id) == r) swallowScene(p, r, false);
                });
                len = 100 + SWALLOW + 80;
            }
            case "ch9_finale" -> {
                Vec3 base = yard();
                if (base == null) return 0;
                Run r = new Run(4);
                r.film = true;
                r.scene = true;
                r.crack = true;
                RUNS.put(id, r);
                BossKit.teleport(p, base.add(1.5, 0.05, 8.5), base.add(0, 3, 0));
                r.lara = spawnLara(p, laraAt(base));
                Tasks.later(40, () -> {
                    if (RUNS.get(id) == r) drum(p.level(), r.lara, laraAt(base));
                });
                Tasks.later(100, () -> {
                    if (!p.isRemoved() && RUNS.get(id) == r) finale(p, r, false);
                });
                len = 100 + FINALE + 60;
            }
            default -> {
                return 0;
            }
        }
        FILMING.add(id);
        int total = len;
        Tasks.later(total, () -> {
            FILMING.remove(id);
            Run r = RUNS.get(id);
            if (r != null && r.film) {
                RUNS.remove(id);
                clear(p.level(), r);
            }
        });
        return total + 10;
    }
}
