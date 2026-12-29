package mmorpg.fabric.tower;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import mmorpg.core.Tower;
import mmorpg.fabric.FxDisplays;
import mmorpg.fabric.Mmorpg;
import mmorpg.fabric.Notify;
import mmorpg.fabric.Props;
import mmorpg.fabric.RpgData;
import mmorpg.fabric.RpgHealth;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.UnitLevels;
import mmorpg.fabric.boss.Bosses;
import mmorpg.fabric.character.Characters;
import mmorpg.fabric.duel.Duels;
import mmorpg.fabric.job.CommonSkills;
import mmorpg.fabric.job.JobSkills;
import mmorpg.fabric.job.JobSystem;
import mmorpg.fabric.mob.Monsters;
import mmorpg.fabric.mob.RpgEntities;
import mmorpg.fabric.mob.RpgMonster;
import mmorpg.fabric.rune.RuneCast;
import mmorpg.fabric.rune.RuneKit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.vanilla.Cutscene;
import mmorpg.fabric.vanilla.VanillaBossBar;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 2026-12-29 무한의 탑 도전 (혼자 — 사용자 카드 "혼자만" · "이어서 오르는데"): 탑의 문 · 창에서 「도전」 → 빈 무대로 옮겨져 이번 주 다음 층 (가장 높이 깬 층 + 1).
 * <ul>
 * <li>층 시작: 체력 가득 · 해로운 효과 · 재사용 대기 지움 (층마다 같은 조건 — 시간 기록을 견주게) → 「N층」 제목 · 3 · 2 · 1 → 몬스터 (균열에서) · 시간 잼</li>
 * <li>물결: 앞 물결을 다 잡으면 다음 · 수문장 층 (5층마다) 은 거대한 수문장 + 졸개. 화면 위 막대 = 남은 적 체력 · 아래 줄 = 남은 시간</li>
 * <li>깸: 시간 (그 층을 깬 시간 — 같은 층이면 짧은 쪽이 위) · 기록 · 그 주 처음 깬 층의 보상 → 가운데 빛기둥 (다음 층) · 남쪽 발판 (나가기) · 60초 뒤 나감</li>
 * <li>실패: 쓰러짐 (죽지 않고 체력 1 — RpgHealth.rescue) · 시간 초과 · 나가기 (/탑 나가기) → 3초 뒤 원래 자리로 (그 층 기록 없음 — 다시 도전 가능)</li>
 * <li>나감: 들어오기 전 체력 비율 · 재사용 대기로 되돌림 (탑을 재사용 대기 지우기로 쓰지 못하게) · 원래 자리 (나갔다 들어와도 — 플레이어 속성)</li>
 * </ul>
 */
public final class TowerRun {
    private TowerRun() {}

    enum Phase { INTRO, FIGHT, CLEAR, ASCEND, FAIL }

    /** 몬스터 태그 (경험치 · 전리품 없음 · 이 무대의 것) */
    static final String TAG = "rpg_tower";
    /** 원래 자리 (플레이어 속성 — "차원|x|y|z|yaw|pitch") */
    static final String BACK = "rpg:tower_back";
    /** 소개 (3 · 2 · 1) · 실패 뒤 나가기 · 깬 뒤 오래 있으면 나감 · 오름 (빛기둥) (틱) */
    static final int INTRO = 60, FAIL_OUT = 60, IDLE_OUT = 1200, ASCEND = 26;
    /** 시험: 실패 뒤 나가기까지 (틱) */
    public static final int FAIL_OUT_TICKS = FAIL_OUT;

    record Snap(float hpRatio, Map<String, long[]> job, Map<String, long[]> rune, long[] common) {}

    static final class Run {
        final UUID id;
        final String charKey;
        final int slot;
        final Snap snap;
        int floor;
        Tower.Floor spec;
        Phase phase = Phase.INTRO;
        long t0;
        long fightAt;
        long nextWaveAt = -1;
        int wave;
        long clearMs;
        long phaseAt;
        String failWhy;
        boolean firstFloor = true;
        boolean ended;
        final List<RpgMonster> mobs = new ArrayList<>();
        RpgMonster guard;
        double maxHp;
        ServerBossEvent bar;
        ServerBossEvent row;
        String barKey = "";
        final List<Display> shows = new ArrayList<>();
        /** 무대 청크를 붙잡은 이름 (Ticking — 몬스터가 있는 청크가 내려가지 않게) */
        String area;

        Run(UUID id, String charKey, int slot, Snap snap) {
            this.id = id;
            this.charKey = charKey;
            this.slot = slot;
            this.snap = snap;
        }
    }

    static final Map<UUID, Run> RUNS = new ConcurrentHashMap<>();
    /** 몬스터 → 공격 배율 */
    static final Map<UUID, Double> ATK = new ConcurrentHashMap<>();
    static final Map<UUID, Boolean> GUARDS = new ConcurrentHashMap<>();
    /** 시험 · 영상: 층 시작을 기다리지 않음 (소개 0) */
    public static boolean quick;
    /** 시험: 만든 층 · 깬 층 · 실패 수 */
    public static int floorsStarted, floorsCleared, fails;

    public static boolean inRun(ServerPlayer p) {
        return p != null && RUNS.containsKey(p.getUUID());
    }

    public static boolean fighting(ServerPlayer p) {
        Run r = p == null ? null : RUNS.get(p.getUUID());
        return r != null && (r.phase == Phase.FIGHT || r.phase == Phase.INTRO);
    }

    /** 시험: 지금 층 · 단계 · 남은 몬스터 */
    public static String state(ServerPlayer p) {
        Run r = p == null ? null : RUNS.get(p.getUUID());
        if (r == null) return "none";
        int alive = 0;
        for (RpgMonster m : r.mobs) if (m.isAlive() && !m.isRemoved()) alive++;
        return r.phase.name().toLowerCase() + " " + r.floor + " wave " + r.wave + " alive " + alive + " slot " + r.slot;
    }

    /** 시험: 그 사람 도전의 살아 있는 몬스터 */
    public static List<RpgMonster> mobs(ServerPlayer p) {
        Run r = p == null ? null : RUNS.get(p.getUUID());
        List<RpgMonster> out = new ArrayList<>();
        if (r != null) for (RpgMonster m : r.mobs) if (m.isAlive() && !m.isRemoved()) out.add(m);
        return out;
    }

    /** 시험: 그 사람 도전의 수문장 (없으면 null) */
    public static RpgMonster guard(ServerPlayer p) {
        Run r = p == null ? null : RUNS.get(p.getUUID());
        return r == null ? null : r.guard;
    }

    /** 수문장 크기 = 제 크기 × 배율 (넘으면 GUARD_SCALE_MAX — 분동 골렘 1.7 × 2.2 = 3.74 · 키 9칸) */
    public static final double GUARD_SCALE_MAX = 4.0;

    public static double guardScale(double own, double mult) {
        return Math.max(own, Math.min(GUARD_SCALE_MAX, own * mult));
    }

    // ------------------------------------------------------------ 들어가기

    /** 도전할 수 있는지 (안 되면 까닭) */
    public static String why(ServerPlayer sp) {
        if (sp == null || sp.isRemoved() || !sp.isAlive() || sp.isSpectator()) return "§c지금은 도전할 수 없습니다";
        if (RUNS.containsKey(sp.getUUID())) return "§7이미 탑 안에 있습니다";
        if (RpgData.of(sp).lvmax() < Tower.minLevel()) return "§c무한의 탑은 레벨 " + Tower.minLevel() + "부터 (직업을 고른 뒤) 도전할 수 있습니다";
        if (JobSystem.jobOf(sp).isEmpty()) return "§c직업을 고른 뒤 도전할 수 있습니다 §7(모험가 길드의 직업 교관)";
        if (Duels.inDuel(sp.getUUID())) return "§c결투 중에는 도전할 수 없습니다";
        if (Bosses.fightOf(sp.getUUID()) != null) return "§c보스와 싸우는 중에는 도전할 수 없습니다";
        if (Cutscene.watching(sp)) return "§c연출이 끝난 뒤 도전하세요";
        if (Characters.choosing(sp)) return "§c캐릭터를 고른 뒤 도전하세요";
        return null;
    }

    static int freeSlot() {
        for (int k = 0; k < Tower.slots(); k++) {
            boolean used = false;
            for (Run r : RUNS.values()) if (r.slot == k) used = true;
            if (!used) return k;
        }
        return -1;
    }

    /** 도전 (탑의 문 · 창 · /탑 도전): 옮겼으면 null, 아니면 까닭 */
    public static String enter(ServerPlayer sp) {
        String why = why(sp);
        if (why != null) return why;
        MinecraftServer s = sp.level().getServer();
        ServerLevel level = TowerArena.level(s);
        if (level == null) return "§c탑 무대를 찾을 수 없습니다";
        int slot;
        synchronized (RUNS) {
            slot = freeSlot();
            if (slot < 0) return "§7지금은 탑의 모든 층이 차 있습니다 — 잠시 뒤에 다시";
            Snap snap = new Snap(sp.getHealth() / Math.max(1F, sp.getMaxHealth()), JobSkills.snapshot(sp), RuneCast.snapshot(sp), CommonSkills.snapshot(sp));
            RUNS.put(sp.getUUID(), new Run(sp.getUUID(), Characters.key(sp), slot, snap));
        }
        Run r = RUNS.get(sp.getUUID());
        if (TowerArena.slotAt(sp) < 0) Props.set(sp, BACK, backOf(sp));
        TowerSystem.touch(sp);
        TowerData.Char c = TowerData.of(r.charKey);
        r.floor = c.f + 1;
        try {
            startFloor(r, sp);
        } catch (RuntimeException e) {
            Mmorpg.LOG.warn("[tower] start", e);
            end(r, sp, true);
            return "§c탑 무대를 열지 못했습니다";
        }
        return null;
    }

    static String backOf(ServerPlayer sp) {
        return mmorpg.fabric.npc.NpcData.dimId(sp.level()) + "|" + sp.getX() + "|" + sp.getY() + "|" + sp.getZ() + "|" + sp.getYRot() + "|" + sp.getXRot();
    }

    /** 층 시작: 무대 (테마) · 둘레 정리 · 옮김 · 몸 상태 · 소개 */
    static void startFloor(Run r, ServerPlayer sp) {
        ServerLevel level = TowerArena.level(sp.level().getServer());
        r.spec = Tower.floor(r.floor);
        if (r.area == null) r.area = mmorpg.fabric.boss.Ticking.holdArea(level, TowerArena.mid(r.slot), TowerArena.R + 6, "tw");
        TowerArena.build(level, r.slot, r.spec.theme());
        clearArea(level, r.slot);
        dropShows(r);
        Vec3 at = TowerArena.spawn(r.slot);
        sp.stopRiding();
        sp.teleportTo(level, at.x, at.y, at.z, java.util.Set.of(), 180F, 0F, true);
        sp.setDeltaMovement(Vec3.ZERO);
        sp.resetFallDistance();
        refresh(sp);
        r.phase = Phase.INTRO;
        r.t0 = Tasks.now();
        r.phaseAt = r.t0;
        r.wave = 0;
        r.nextWaveAt = -1;
        r.fightAt = 0;
        r.clearMs = 0;
        r.guard = null;
        r.maxHp = 0;
        r.mobs.clear();
        floorsStarted++;
        Tower.Theme th = r.spec.themeOf();
        Vec3 mid = TowerArena.mid(r.slot);
        RuneKit.novaRing(level, mid.add(0, 0.1, 0), 0.6, 7, th.glow(), th.core(), Opt.of("life", 0.7));
        level.sendParticles(ParticleTypes.END_ROD, mid.x, mid.y + 2, mid.z, 40, 3, 2, 3, 0.02);
        SkillFx.playFor(sp, "block.beacon.activate", 1.2, 0.7);
        String sub = "§7" + r.spec.themeName() + " §8· " + (r.spec.guard() ? "§c" + (r.spec.big() ? "큰 수문장" : "수문장") : "§f적 " + r.spec.total())
                + " §8· §7제한 " + Tower.clock(r.spec.limitTicks() * 50L).replaceAll("\\.00$", "");
        Notify.title(sp, color(th) + "§l" + r.floor + "층", sub, 6, 40, 10);
        ensureBars(r, sp);
        updateBars(r, sp, Tasks.now());
    }

    static String color(Tower.Theme th) {
        double[] g = th.glow();
        return nearest(((int) (g[0] * 255) << 16) | ((int) (g[1] * 255) << 8) | (int) (g[2] * 255));
    }

    /** 테마 빛 색에 가까운 § 색 */
    static String nearest(int rgb) {
        int[][] pal = {{0xFFAA00, '6'}, {0x55FFFF, 'b'}, {0xFF5555, 'c'}, {0xFFFF55, 'e'}, {0xAA5500, '6'}, {0x55FF55, 'a'}, {0xFF55FF, 'd'}, {0xFFFFFF, 'f'}};
        int best = 0;
        double bd = Double.MAX_VALUE;
        for (int i = 0; i < pal.length; i++) {
            int c = pal[i][0];
            double d = Math.pow(((c >> 16) & 255) - ((rgb >> 16) & 255), 2) + Math.pow(((c >> 8) & 255) - ((rgb >> 8) & 255), 2) + Math.pow((c & 255) - (rgb & 255), 2);
            if (d < bd) {
                bd = d;
                best = i;
            }
        }
        return "§" + (char) pal[best][1];
    }

    /** 체력 가득 · 불 · 해로운 효과 · 재사용 대기 지움 */
    static void refresh(ServerPlayer sp) {
        if (sp == null || sp.isRemoved() || sp.isDeadOrDying()) return;
        JobSkills.resetCooldowns(sp);
        RuneCast.resetCooldowns(sp);
        CommonSkills.restore(sp, null);
        sp.clearFire();
        for (MobEffectInstance e : new ArrayList<>(sp.getActiveEffects())) {
            if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) sp.removeEffect(e.getEffect());
        }
        RpgHealth.healFull(sp);
    }

    /** 무대 둘레의 남은 몬스터 · 탑 표시 (서버를 다시 켠 뒤 등) 치움 */
    static void clearArea(ServerLevel level, int slot) {
        Vec3 m = TowerArena.mid(slot);
        AABB box = new AABB(m, m).inflate(TowerArena.R + 6, 20, TowerArena.R + 6);
        for (Entity e : level.getEntitiesOfClass(Entity.class, box, x -> x instanceof RpgMonster || x.entityTags().contains(TAG))) {
            if (e instanceof ServerPlayer) continue;
            ATK.remove(e.getUUID());
            GUARDS.remove(e.getUUID());
            e.discard();
        }
    }

    // ------------------------------------------------------------ 틱

    static void tick(MinecraftServer s) {
        if (RUNS.isEmpty()) return;
        long now = Tasks.now();
        for (Run r : new ArrayList<>(RUNS.values())) {
            ServerPlayer sp = s.getPlayerList().getPlayer(r.id);
            if (sp == null) {
                end(r, null, false);
                continue;
            }
            try {
                step(r, sp, now);
            } catch (RuntimeException e) {
                Mmorpg.LOG.warn("[tower] step {}", sp.getName().getString(), e);
                end(r, sp, true);
            }
        }
    }

    static void step(Run r, ServerPlayer sp, long now) {
        if (r.ended) return;
        // 다른 곳으로 옮겨짐 · 캐릭터를 바꿈 → 끝 (기록 없음)
        if (TowerArena.slotAt(sp) != r.slot && r.phase != Phase.ASCEND && now - r.phaseAt > 5 || !Characters.key(sp).equals(r.charKey)) {
            end(r, sp, false);
            return;
        }
        ServerLevel level = (ServerLevel) sp.level();
        Vec3 mid = TowerArena.mid(r.slot);
        // 떨어짐 (벽 밖 · 바닥 밑)
        if (sp.getY() < mid.y - 6 && r.phase != Phase.FAIL) {
            Vec3 at = TowerArena.spawn(r.slot);
            sp.teleportTo(level, at.x, at.y, at.z, java.util.Set.of(), 180F, 0F, true);
            sp.resetFallDistance();
        }
        switch (r.phase) {
            case INTRO -> intro(r, sp, level, now);
            case FIGHT -> fight(r, sp, level, now);
            case CLEAR -> cleared(r, sp, level, now);
            case ASCEND -> ascending(r, sp, level, now);
            case FAIL -> {
                if (now - r.phaseAt >= FAIL_OUT) end(r, sp, true);
            }
        }
        if (now % 5 == 0 && (r.phase == Phase.FIGHT || r.phase == Phase.INTRO)) updateBars(r, sp, now);
    }

    static void intro(Run r, ServerPlayer sp, ServerLevel level, long now) {
        int len = quick ? 0 : r.firstFloor ? INTRO : INTRO - 20;
        long t = now - r.t0;
        int left = (int) ((len - t + 19) / 20);
        if (!quick && t > 0 && t < len && t % 20 == 0 && left >= 1 && left <= 3) {
            Notify.title(sp, color(r.spec.themeOf()) + "§l" + r.floor + "층", "§f§l" + left, 0, 22, 2);
            SkillFx.playFor(sp, "block.note_block.hat", 1.4 - left * 0.12, 0.8);
        }
        if (t < len) return;
        r.phase = Phase.FIGHT;
        r.phaseAt = now;
        r.fightAt = now;
        r.firstFloor = false;
        Notify.title(sp, "§c§l시작", "", 0, 12, 6);
        SkillFx.playFor(sp, "item.trident.thunder", 1.4, 0.5);
        spawnWave(r, sp, level, 0);
    }

    static void fight(Run r, ServerPlayer sp, ServerLevel level, long now) {
        if (now - r.fightAt >= r.spec.limitTicks()) {
            fail(r, sp, "시간 초과");
            return;
        }
        if (r.nextWaveAt >= 0) {
            if (now >= r.nextWaveAt) {
                r.nextWaveAt = -1;
                spawnWave(r, sp, level, r.wave);
            }
            return;
        }
        if (now % 5 != 0) return;
        r.mobs.removeIf(m -> m.isRemoved() || !m.isAlive());
        // 몬스터가 무대 밖으로 (떨어짐 · 튕김) → 가운데로
        Vec3 mid = TowerArena.mid(r.slot);
        for (RpgMonster m : r.mobs) {
            if (m.getY() < mid.y - 4 || Math.hypot(m.getX() - mid.x, m.getZ() - mid.z) > TowerArena.R + 1.5) m.teleportTo(mid.x, mid.y, mid.z - 5);
            if (now % 40 == 0 && Monsters.fightOf(m) == null) Monsters.tauntMonster(m, sp, 40);
        }
        if (!r.mobs.isEmpty()) return;
        if (r.wave + 1 < r.spec.waves().size()) {
            r.wave++;
            r.nextWaveAt = now + 20;
            Notify.notify(sp, "§e" + (r.wave + 1) + "번째 물결 §7— 균열이 다시 열린다", 40);
            SkillFx.playFor(sp, "block.respawn_anchor.charge", 0.8, 0.7);
            return;
        }
        clear(r, sp, level, now);
    }

    // ------------------------------------------------------------ 몬스터

    static void spawnWave(Run r, ServerPlayer sp, ServerLevel level, int wave) {
        List<Tower.Spawn> plan = r.spec.waves().get(Math.min(wave, r.spec.waves().size() - 1));
        Vec3 mid = TowerArena.mid(r.slot);
        Tower.Theme th = r.spec.themeOf();
        if (wave == 0 && r.spec.guard()) {
            Vec3 at = mid.add(0, 0, -5);
            RpgMonster g = spawn(r, sp, level, r.spec.guardKey(), at, r.spec.guardHp(), r.spec.guardAtk(), r.spec.guardScale(), true);
            r.guard = g;
            RuneKit.rfx2(level, "rift", at.add(0, 2.2, 0), Opt.of("dir", new Vec3(0, 1, 0), "size", 4.2, "life", 1.4, "grow", 0.6, "alpha", 0.95, "fade", 0.4), th.glow(),
                    th.core());
            RuneKit.skyFlare(level, at.add(0, 5, 0), 7, th.glow(), th.core(), Opt.of("life", 0.8));
            RuneKit.novaRing(level, at.add(0, 0.1, 0), 1.0, 9, th.glow(), th.core(), Opt.of("life", 0.9));
            SkillFx.playFor(sp, "entity.wither.spawn", 0.9, 0.35);
            Monsters.Kind k = Monsters.kind(r.spec.guardKey());
            Notify.title(sp, "§c§l" + (r.spec.big() ? "큰 수문장" : "수문장"), "§f" + (k == null ? r.spec.guardKey() : k.name()) + " §7· Lv." + r.spec.level(), 4, 40, 10);
        }
        int total = 0;
        for (Tower.Spawn s : plan) total += s.count();
        int i = 0;
        for (Tower.Spawn s : plan) {
            for (int n = 0; n < s.count(); n++) {
                double a = total <= 1 ? 0 : -60 + 120.0 * i / (total - 1);
                double rad = 9 + (i % 2) * 2;
                double ar = Math.toRadians(a + (wave % 2) * 12);
                Vec3 at = mid.add(Math.sin(ar) * rad, 0, -Math.cos(ar) * rad);
                spawn(r, sp, level, s.key(), at, 1, 1, 1, false);
                i++;
            }
        }
        r.maxHp = 0;
        for (RpgMonster m : r.mobs) if (m.isAlive()) r.maxHp += m.getMaxHealth();
    }

    static RpgMonster spawn(Run r, ServerPlayer sp, ServerLevel level, String key, Vec3 at, double hpX, double atkX, double scale, boolean guard) {
        float yaw = (float) Math.toDegrees(Math.atan2(-(sp.getX() - at.x), sp.getZ() - at.z));
        RpgMonster m = Monsters.spawnAt(level, key, at, yaw);
        if (m == null) return null;
        m.addTag(TAG);
        double hp = m.getMaxHealth() * r.spec.hpMult() * hpX;
        AttributeInstance a = m.getAttribute(Attributes.MAX_HEALTH);
        if (a != null) {
            a.setBaseValue(Math.max(1, Math.min(RpgEntities.MAX_HEALTH_CAP, hp)));
            m.setHealth(m.getMaxHealth());
        }
        if (scale > 1.001) {
            // 몬스터 제 크기 (규칙 scale — 분동 골렘 1.7 …) 에 곱함 — 같은 종류 졸개보다 늘 크게 · 천장 (14칸) 아래로
            AttributeInstance sc = m.getAttribute(Attributes.SCALE);
            if (sc != null) sc.setBaseValue(guardScale(sc.getBaseValue(), scale));
        }
        ATK.put(m.getUUID(), r.spec.atkMult() * atkX);
        if (guard) {
            GUARDS.put(m.getUUID(), true);
            Monsters.refreshLabel(m); // 맞기 전에도 「[수문장]」
        }
        Monsters.Kind k = Monsters.kindOf(m);
        if (k != null && !k.traits().isVoid()) {
            Tower.Theme th = r.spec.themeOf();
            RuneKit.rfx2(level, "rift", at.add(0, 1.2, 0), Opt.of("dir", new Vec3(0, 1, 0), "size", 1.8, "life", 0.8, "grow", 0.3, "alpha", 0.9, "fade", 0.3), th.glow(),
                    th.core());
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 1, at.z, 24, 0.4, 0.8, 0.4, 0.06);
        }
        Monsters.tauntMonster(m, sp, 60);
        r.mobs.add(m);
        return m;
    }

    // ------------------------------------------------------------ 깸 · 실패

    static void clear(Run r, ServerPlayer sp, ServerLevel level, long now) {
        r.phase = Phase.CLEAR;
        r.phaseAt = now;
        r.clearMs = Math.max(50, (now - r.fightAt) * 50);
        floorsCleared++;
        hideBars(r);
        TowerData.Char c = TowerData.of(r.charKey);
        TowerSystem.touch(sp);
        boolean before = c.f > 0 && r.floor == c.f;
        long oldMs = c.t;
        boolean first = TowerData.record(c, r.floor, r.clearMs, System.currentTimeMillis());
        boolean best = first || before && r.clearMs < oldMs;
        Vec3 mid = TowerArena.mid(r.slot);
        Tower.Theme th = r.spec.themeOf();
        double[] gold = {1.0, 0.84, 0.3};
        RuneKit.novaRing(level, mid.add(0, 0.1, 0), 1.0, 14, gold, new double[] {1, 0.97, 0.8}, Opt.of("life", 1.0));
        RuneKit.skyFlare(level, mid.add(0, 6, 0), 9, th.glow(), th.core(), Opt.of("life", 0.9));
        level.sendParticles(ParticleTypes.FIREWORK, mid.x, mid.y + 4, mid.z, 120, 4, 3, 4, 0.12);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, sp.getX(), sp.getY() + 1, sp.getZ(), 40, 0.6, 0.8, 0.6, 0.4);
        SkillFx.playFor(sp, "ui.toast.challenge_complete", 1.0, 0.8);
        Notify.title(sp, "§6§l" + r.floor + "층 돌파", "§f" + Tower.clock(r.clearMs) + (best ? " §e§l새 기록" : " §7(기록 " + Tower.clock(c.t) + ")"), 4, 50, 14);
        Tower.Reward rw = first ? Tower.floorReward(r.floor) : Tower.Reward.NONE;
        if (!rw.empty()) TowerSystem.give(sp, rw, "§d[무한의 탑] §f" + r.floor + "층 첫 돌파 보상");
        Notify.say(sp, "§d[무한의 탑] §f" + r.floor + "층 §6돌파 §7— §f" + Tower.clock(r.clearMs) + (best ? " §e(이번 주 기록)" : "")
                + " §8· §e가운데 빛기둥 §7→ " + (r.floor + 1) + "층 §8· §7남쪽 발판 → 나가기");
        // 빛기둥 · 나가기 글자
        Display.TextDisplay up = FxDisplays.text(level, mid.add(0, 3.2, 0), Component.literal(mmorpg.fabric.BedrockText.toJava("§e§l▲ " + (r.floor + 1) + "층\n§7빛기둥에 들어서면 오름")),
                FxDisplays.of(Vec3.ZERO, new Quaternionf(), 1.1), IDLE_OUT + 200, 0x40000000, Display.BillboardConstraints.CENTER, false);
        if (up != null) r.shows.add(up);
        Display.TextDisplay out = FxDisplays.text(level, TowerArena.exit(r.slot).add(0, 1.6, 0), Component.literal(mmorpg.fabric.BedrockText.toJava("§f나가기\n§7기록은 남음")),
                FxDisplays.of(Vec3.ZERO, new Quaternionf(), 0.9), IDLE_OUT + 200, 0x40000000, Display.BillboardConstraints.CENTER, false);
        if (out != null) r.shows.add(out);
        TowerSystem.boardDirty();
    }

    /**
     * 빛기둥 반지름 — 속이 빈 두 겹 나선 (가운데에 선 사람의 눈에서 2.6칸 밖 — 1.5칸이면 빛 알갱이 하나가 화면에 손톱만 하게 보였음 · 2026-12-29 영상) ·
     * 들어섬 판정은 그 안쪽
     */
    static final double TUBE = 2.6, STEP_IN = 1.8;

    static void cleared(Run r, ServerPlayer sp, ServerLevel level, long now) {
        Vec3 mid = TowerArena.mid(r.slot);
        Tower.Theme th = r.spec.themeOf();
        if (now % 3 == 0) {
            double a0 = now * 0.23;
            for (int i = 0; i < 8; i++) {
                double a = a0 + i * Math.PI / 4;
                double h = 0.2 + Math.floorMod(now * 7 + i * 23, 90) / 10.0;
                level.sendParticles(ParticleTypes.END_ROD, mid.x + Math.cos(a) * TUBE, mid.y + h, mid.z + Math.sin(a) * TUBE, 0, 0, 1, 0, 0.07);
            }
        }
        if (now % 30 == 0) RuneKit.novaRing(level, mid.add(0, 0.05, 0), 0.4, 2.2, th.glow(), th.core(), Opt.of("life", 0.8));
        if (now % 10 == 0) {
            Vec3 ex = TowerArena.exit(r.slot);
            level.sendParticles(ParticleTypes.WAX_OFF, ex.x, ex.y + 0.1, ex.z, 4, 0.8, 0.05, 0.2, 0.01);
        }
        if (now - r.phaseAt < 20) return;
        if (Math.hypot(sp.getX() - mid.x, sp.getZ() - mid.z) <= STEP_IN) {
            ascend(r, sp, level, now);
            return;
        }
        Vec3 ex = TowerArena.exit(r.slot);
        if (Math.abs(sp.getX() - ex.x) <= 1.6 && Math.abs(sp.getZ() - ex.z) <= 0.9 && sp.getY() < ex.y + 1.2) {
            Notify.notify(sp, "§7탑을 나갑니다 — 다음엔 §f" + (r.floor + 1) + "층§7부터", 60);
            end(r, sp, true);
            return;
        }
        if (now - r.phaseAt >= IDLE_OUT) {
            Notify.notify(sp, "§7오래 머물러 탑 밖으로 나왔습니다 — 다음엔 §f" + (r.floor + 1) + "층§7부터", 80);
            end(r, sp, true);
        }
    }

    static void ascend(Run r, ServerPlayer sp, ServerLevel level, long now) {
        r.phase = Phase.ASCEND;
        r.phaseAt = now;
        dropShows(r);
        Vec3 mid = TowerArena.mid(r.slot);
        // 기둥 한가운데로 (둘레 빛이 고르게 감싸게)
        sp.teleportTo(level, mid.x, sp.getY(), mid.z, java.util.Set.of(), sp.getYRot(), sp.getXRot(), false);
        sp.addEffect(new MobEffectInstance(MobEffects.LEVITATION, ASCEND, 2, false, false));
        Tower.Theme th = r.spec.themeOf();
        RuneKit.novaRing(level, mid.add(0, 0.1, 0), 0.6, 5, th.glow(), th.core(), Opt.of("life", 0.6));
        SkillFx.playFor(sp, "block.beacon.power_select", 1.3, 0.8);
        SkillFx.playFor(sp, "block.portal.travel", 1.8, 0.25);
    }

    static void ascending(Run r, ServerPlayer sp, ServerLevel level, long now) {
        Vec3 p = sp.position();
        // 발 아래 둘레에서 아래로 흘러내리는 빛 (오르는 느낌 — 눈높이에는 안 생김)
        if (now % 2 == 0) {
            double a0 = now * 0.37;
            for (int i = 0; i < 6; i++) {
                double a = a0 + i * Math.PI / 3;
                level.sendParticles(ParticleTypes.END_ROD, p.x + Math.cos(a) * 1.7, p.y - 0.3, p.z + Math.sin(a) * 1.7, 0, 0, -1, 0, 0.14);
            }
        }
        if (now - r.phaseAt < ASCEND) return;
        sp.removeEffect(MobEffects.LEVITATION);
        r.floor++;
        startFloor(r, sp);
    }

    static void fail(Run r, ServerPlayer sp, String why) {
        if (r.phase == Phase.FAIL || r.phase == Phase.CLEAR) return;
        r.phase = Phase.FAIL;
        r.phaseAt = Tasks.now();
        r.failWhy = why;
        fails++;
        hideBars(r);
        dropMobs(r);
        RpgHealth.healFull(sp);
        SkillFx.playFor(sp, "block.beacon.deactivate", 0.8, 0.8);
        Notify.title(sp, "§c§l" + r.floor + "층 실패", "§7" + why + " §8· §f다시 " + r.floor + "층부터 도전할 수 있습니다", 4, 50, 10);
        Notify.say(sp, "§d[무한의 탑] §c" + r.floor + "층 실패 §7(" + why + ") §8· §7이번 주 기록은 그대로 — 다시 도전하면 " + r.floor + "층부터");
    }

    /** /탑 나가기 · 창의 나가기: 싸우는 중이면 실패로, 깬 뒤면 바로 */
    public static boolean quit(ServerPlayer sp) {
        Run r = sp == null ? null : RUNS.get(sp.getUUID());
        if (r == null) return false;
        if (r.phase == Phase.FIGHT || r.phase == Phase.INTRO) fail(r, sp, "나가기");
        else end(r, sp, true);
        return true;
    }

    /** 도전 끝: 몬스터 · 막대 · 글자 치움, (그 사람이 있으면) 들어오기 전 상태 · 원래 자리로 */
    static void end(Run r, ServerPlayer sp, boolean sendBack) {
        if (r.ended) return;
        r.ended = true;
        RUNS.remove(r.id, r);
        hideBars(r);
        dropMobs(r);
        dropShows(r);
        mmorpg.fabric.boss.Ticking.releaseArea(r.area);
        r.area = null;
        if (sp == null || sp.isRemoved()) return;
        sp.removeEffect(MobEffects.LEVITATION);
        Snap s = r.snap;
        if (s != null && !sp.isDeadOrDying()) {
            sp.setHealth(Math.max(1F, Math.min(sp.getMaxHealth(), s.hpRatio() * sp.getMaxHealth())));
            JobSkills.restore(sp, s.job());
            RuneCast.restore(sp, s.rune());
            CommonSkills.restore(sp, s.common());
        }
        if (sendBack || TowerArena.slotAt(sp) >= 0) sendBack(sp);
    }

    /** 원래 자리로 (속성 BACK — 없거나 탑 무대 안이면 세계 시작 자리) */
    static void sendBack(ServerPlayer sp) {
        MinecraftServer s = sp.level().getServer();
        String raw = Props.get(sp, BACK);
        Props.set(sp, BACK, null);
        ServerLevel to = null;
        double x = 0, y = 0, z = 0;
        float yaw = sp.getYRot(), pitch = 0F;
        String[] p = raw == null ? null : raw.split("\\|");
        if (p != null && p.length >= 6) {
            try {
                to = mmorpg.fabric.npc.NpcData.levelOf(s, p[0]);
                x = Double.parseDouble(p[1]);
                y = Double.parseDouble(p[2]);
                z = Double.parseDouble(p[3]);
                yaw = Float.parseFloat(p[4]);
                pitch = Float.parseFloat(p[5]);
            } catch (RuntimeException e) {
                to = null;
            }
        }
        if (to == null || TowerArena.near(to, x, y, z)) {
            to = s.overworld();
            var sp0 = to.getRespawnData().pos();
            x = sp0.getX() + 0.5;
            y = sp0.getY();
            z = sp0.getZ() + 0.5;
        }
        sp.stopRiding();
        sp.teleportTo(to, x, y, z, java.util.Set.of(), yaw, pitch, false);
        sp.setDeltaMovement(Vec3.ZERO);
        sp.resetFallDistance();
        SkillFx.playFor(sp, "block.portal.travel", 1.6, 0.25);
    }

    static void dropMobs(Run r) {
        for (RpgMonster m : r.mobs) {
            ATK.remove(m.getUUID());
            GUARDS.remove(m.getUUID());
            if (!m.isRemoved()) m.discard();
        }
        r.mobs.clear();
        r.guard = null;
    }

    static void dropShows(Run r) {
        for (Display d : r.shows) FxDisplays.remove(d);
        r.shows.clear();
    }

    // ------------------------------------------------------------ 막대

    static void ensureBars(Run r, ServerPlayer sp) {
        if (r.bar == null) {
            r.bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS);
            r.bar.setDarkenScreen(false);
            r.bar.setPlayBossMusic(false);
            r.bar.setCreateWorldFog(false);
            r.bar.addPlayer(sp);
        }
        if (r.row == null) {
            r.row = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS);
            r.row.setProgress(0F);
            r.row.addPlayer(sp);
        }
        r.barKey = "";
    }

    static void updateBars(Run r, ServerPlayer sp, long now) {
        ensureBars(r, sp);
        double hp = 0;
        int alive = 0;
        for (RpgMonster m : r.mobs) {
            if (m.isRemoved() || !m.isAlive()) continue;
            hp += m.getHealth();
            alive++;
        }
        int wavesLeft = Math.max(0, r.spec.waves().size() - r.wave - 1);
        double max = Math.max(1, r.maxHp);
        String name = r.floor + "층 · " + (r.phase == Phase.INTRO ? r.spec.themeName() : r.guard != null && r.guard.isAlive() ? (r.spec.big() ? "큰 수문장" : "수문장")
                : "남은 적 " + alive + (wavesLeft > 0 ? " · 물결 " + wavesLeft : ""));
        long left = r.phase == Phase.FIGHT ? r.spec.limitTicks() - (now - r.fightAt) : r.spec.limitTicks();
        Entity unit = r.mobs.isEmpty() ? sp : r.mobs.get(0);
        String look = r.guard != null ? Monsters.kindOf(r.guard) == null ? "rpg:tower" : Monsters.kindOf(r.guard).id() : "rpg:tower";
        double fhp = r.phase == Phase.INTRO ? 1 : hp;
        double fmax = r.phase == Phase.INTRO ? 1 : max;
        String key = UnitLevels.at(unit, () -> VanillaBossBar.key(look, name, null, fhp, fmax)) + "|" + left / 20;
        if (!key.equals(r.barKey)) {
            r.barKey = key;
            r.bar.setName(UnitLevels.at(unit, () -> VanillaBossBar.title(look, name, null, fhp, fmax)));
            r.bar.setProgress((float) Math.max(0, Math.min(1, fhp / fmax)));
            r.row.setName(VanillaBossBar.row(Math.max(0, left), left <= 600));
        }
    }

    static void hideBars(Run r) {
        if (r.bar != null) r.bar.removeAllPlayers();
        if (r.row != null) r.row.removeAllPlayers();
        r.bar = null;
        r.row = null;
    }

    // ------------------------------------------------------------ 훅

    /** 쓰러질 피해 (RpgHealth.rescue): 싸우는 중이면 막고 실패로 */
    static boolean rescue(ServerPlayer sp) {
        Run r = RUNS.get(sp.getUUID());
        return r != null && (r.phase == Phase.FIGHT || r.phase == Phase.INTRO);
    }

    static void rescued(ServerPlayer sp) {
        Run r = RUNS.get(sp.getUUID());
        if (r != null) fail(r, sp, "쓰러짐");
    }

    /** 바닐라 죽음 (RPG 체력을 거치지 않은 피해): 탑 안이면 막고 실패로 */
    static boolean saveFromDeath(ServerPlayer sp) {
        Run r = RUNS.get(sp.getUUID());
        if (r == null) return false;
        sp.setHealth(Math.max(1F, sp.getMaxHealth() * 0.05F));
        fail(r, sp, "쓰러짐");
        return true;
    }

    /** 나감 (접속 끊김): 몬스터 · 막대 치움 (자리는 속성에 — 들어오면 joined) */
    static void left(UUID id) {
        Run r = RUNS.get(id);
        if (r != null) end(r, null, false);
    }

    /** 들어옴: 탑 무대에 서 있으면 (도전 없이) 원래 자리로 */
    static void joined(ServerPlayer sp) {
        if (sp == null || sp.isRemoved() || RUNS.containsKey(sp.getUUID())) return;
        if (TowerArena.slotAt(sp) >= 0) sendBack(sp);
        else if (Props.get(sp, BACK) != null && sp.level() != TowerArena.level(sp.level().getServer())) Props.set(sp, BACK, null);
    }

    /** 서버를 끔: 모두 끝 (몬스터 치움) */
    static void stopAll() {
        for (Run r : new ArrayList<>(RUNS.values())) end(r, null, false);
        RUNS.clear();
        ATK.clear();
        GUARDS.clear();
    }

    /** 시험: 모두 끝 · 셈 0 */
    public static void testReset(MinecraftServer s) {
        for (Run r : new ArrayList<>(RUNS.values())) end(r, s == null ? null : s.getPlayerList().getPlayer(r.id), false);
        RUNS.clear();
        floorsStarted = floorsCleared = fails = 0;
    }

    static double atk(RpgMonster m) {
        Double v = ATK.get(m.getUUID());
        return v == null ? 1 : v;
    }

    static boolean isGuard(Entity e) {
        return GUARDS.containsKey(e.getUUID());
    }

    static boolean towerLevel(Level lv) {
        return lv instanceof ServerLevel s && s == TowerArena.level(s.getServer());
    }
}
