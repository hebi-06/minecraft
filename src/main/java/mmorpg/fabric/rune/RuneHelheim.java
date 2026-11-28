package mmorpg.fabric.rune;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import mmorpg.core.Obj;
import mmorpg.core.Runes;
import mmorpg.fabric.DamageNumbers;
import mmorpg.fabric.Tasks;
import mmorpg.fabric.skill.Kit;
import mmorpg.fabric.skill.Opt;
import mmorpg.fabric.skill.SkillFx;
import mmorpg.fabric.skill.V;
import mmorpg.fabric.vfx.Vfx;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 2026-11-28 아홉째 한정 초월 룬 헬헤임의 문 (helheim · helheimGate — 사용자 "룬 추가 작업 할거임 이거는 잘 만들어야 함 한정룬으로 헬의 힘을 쓰는 룬을 만들거임"
 * → 고른 것: 컨셉 "헬헤임의 문 — 겨눈 곳에 헬헤임의 거대한 문 (뼈 · 얼음 · 금 장식) 이 솟아 열리고, 망자의 손 수십이 둘레 적을 붙잡아 문 앞으로 끌어간 뒤, 문이 닫히는
 * 순간 굘 강의 얼음 물결이 터져 나옴" · 헬 모습 "헬의 일부만 (하늘의 두 눈 · 망자의 창 — 보스 모델과 따로)" · 세기 "신급 (얼음 여왕과 같게)").
 * 다른 한정 룬처럼 위력 P 의 적용 스탯 = 네 스탯의 합 × 1.0, 마법 피해 (무속성 — 흰 · 노랑 숫자), 피해는 몹 무적 시간을 피해 (RuneLimited.hit). 수치는 RUNES.helheim
 * (rules_more.json — 망자의 손 2.5 × 8 + 굘 강의 물결 14, 재사용 36초 · 신급 예산 × 1.125), 돌파는 rune_break.json (3 · 6돌 + 6돌 망자의 창 — finale, 피해 없음).
 * 3D 물체 = tools/vfx_hel.py (문 틀 · 문짝 둘 · 문 안 · 망자의 손 · 움켜쥔 손 · 망자의 창), 2D = 묶음 el_hel (tools/jobvfx/helheim.py — 하늘의 두 눈 · 땅 마법진 · 혼 +
 * 공용 그림). 보는 사람의 왼쪽 = 헬의 오른쪽 = 죽은 쪽 (얼음빛), 오른쪽 = 산 쪽 (보랏빛).
 * <ol>
 *   <li>쓸 때 (0 ~ 6): 조준한 곳 (range 칸) 에 헬헤임의 땅 마법진 (반은 얼음빛 · 반은 보랏빛 — 반지름 radius) 이 퍼지고, 그 뒤 하늘에 헬의 두 눈 (왼쪽 얼음빛 ·
 *       오른쪽 보랏빛) 이 뜸 · 종소리</li>
 *   <li>문이 솟음 (2 ~ 17): 조준한 곳에서 시전자 반대쪽으로 반지름 × 0.55 뒤 땅에서 헬헤임의 문 (높이 5.5 ~ 8.5칸 — 카메라에서 멀수록 큼) 이 갈라진 땅 · 뼈 가루 ·
 *       얼음 조각과 함께 솟음. 문짝은 닫힘</li>
 *   <li>문이 열림 (18 ~ 26): 문짝 둘이 안쪽 (헬헤임 쪽) 으로 열리고 문 안의 헬헤임 (검보랏빛 소용돌이 · 저편 얼음빛) 이 드러남 · 찬 안개가 문지방에서 흘러나옴</li>
 *   <li>망자의 손 (charge 틱부터 gap 틱마다 hits 번): 범위 안 적마다 발밑이 갈라지며 망자의 손 둘 (보스는 큰 손 셋) 이 솟아 (PRE 틱) 움켜쥠 → 위력 × mult (보스 ×
 *       bossUtilMult) · 묶음 (구속 XI — 다음 손까지) · 문 앞 (문지방 앞 1.7칸 — 옆으로는 조금씩 남김) 으로 끌려감 (끌 수 있는 몹만 — 보스 · 플레이어 · 허수아비는 끌지
 *       않음), 움켜쥔 손은 몸을 따라옴 · 다음 손이 솟으면 앞 손은 가라앉음. 붙잡힌 적에서 혼이 빠져나와 문으로 빨려 들어감, 빈 자리에도 손이 솟았다 가라앉음</li>
 *   <li>문이 닫힘 · 굘 강의 물결 (마지막 손 finish 틱 뒤): 두 눈이 노려보고 문짝이 쾅 닫힌 뒤 (crush − 2) 문지방 아래에서 굘 강의 얼음 물결이 시전자 쪽으로 밀려 나오며
 *       (3D 파도 — 지나간 자리에 얼음 가시) 범위 안 모든 적 위력 × crush (보스 ×) · 타격 반응 (밀쳐냄 · 띄움 0.35), 망자의 손이 가라앉음</li>
 *   <li>끝: 문이 땅으로 가라앉고 두 눈이 감김. 6돌 망자의 창 (finale — 피해 없음): 닫힌 문 위 두 눈 사이에서 거대한 망자의 창 (은빛 자루 · 금 고리 · 얼음 결정 날) 이
 *       내리꽂혀 문을 꿰뚫어 봉인 — 얼음 · 금빛 터짐, 하늘빛이 차가운 남빛 (rpg:ult_helspear) 으로, 창과 문이 함께 가라앉음</li>
 * </ol>
 * 화면 색 연출 (하늘빛 · 번쩍임) 은 3돌부터 (헬헤임의 짙은 보랏빛 밤 rpg:ult_helheim · 얼음빛 번쩍임 — rules_more ULT_RUNES_MORE). 화면 흔들림 없음 (사용자 "멀미나").
 * 쓰러지거나 차원을 옮기면 남은 것은 멈춤 (물체 · 그림은 정해진 틱 뒤 사라짐).
 */
final class RuneHelheim {
    private RuneHelheim() {}

    static final String FN = "helheimGate";
    private static final double[][] COLOR = RuneKit.colorOf("helheim");
    /** 계열 빛 (보랏빛) · 심지 (옅은 얼음빛) */
    static final double[] VIOLET = COLOR[0];
    static final double[] PALE = COLOR[1];
    /** 산 쪽 보랏빛 · 죽은 쪽 얼음빛 · 금 · 헬헤임 안개 */
    static final double[] LIVE = {0.66, 0.34, 1.0};
    static final double[] LIVE_CORE = {0.93, 0.85, 1.0};
    static final double[] DEAD = {0.42, 0.82, 1.0};
    static final double[] DEAD_CORE = {0.9, 0.98, 1.0};
    static final double[] GOLD = {1.0, 0.8, 0.36};
    static final double[] GOLD_CORE = {1.0, 0.96, 0.8};
    static final double[] MIST = {0.22, 0.12, 0.36};
    static final double[] FROST = {0.86, 0.95, 1.0};
    /** 하늘빛: 헬헤임의 짙은 보랏빛 밤 · 6돌 망자의 창 뒤 차가운 남빛 (rules_more ULT_FOGS_MORE) */
    static final String SKY_FOG = "rpg:ult_helheim";
    static final String SPEAR_FOG = "rpg:ult_helspear";
    /** 3D 물체 (tools/vfx_hel.py) */
    static final String GATE = "rpg:vfx/hel_gate";
    static final String DOOR_L = "rpg:vfx/hel_door_l";
    static final String DOOR_R = "rpg:vfx/hel_door_r";
    static final String PORTAL = "rpg:vfx/hel_portal";
    static final String HAND = "rpg:vfx/dead_hand";
    static final String HAND_GRIP = "rpg:vfx/dead_hand_grip";
    static final String SPEAR = "rpg:vfx/hel_spear";
    /** 문: 쥔 곳 = 문지방 가운데 땅 · 높이 48 픽셀 · 문짝 돌쩌귀 (모델 픽셀) · 문 안 가운데 · 아치 꼭대기 */
    static final double[] GATE_GRIP = {8, -16, 8};
    static final double GATE_PX = 48;
    static final double[] HINGE_L = {-2, -16, 8};
    static final double[] HINGE_R = {18, -16, 8};
    static final double[] PORTAL_MID = {8, 2, 8};
    static final double[] ARCH_TOP = {8, 30, 8};
    /** 망자의 손: 쥔 곳 = 팔 밑동 · 밑동에서 손끝까지 (픽셀) */
    static final double[] HAND_BASE = {8, -14, 8};
    static final double HAND_PX = 38;
    /** 망자의 창: 쥔 곳 = 자루 가운데 · 길이 (픽셀 — 촉 끝 y 32 · 물미 y −16) */
    static final double[] SPEAR_MID = {8, 8, 8};
    static final double SPEAR_PX = 48;
    /** 2D 그림판 (묶음 el_hel) */
    static final String EYE_DEAD = "el_hel_eyed";
    static final String EYE_LIVE = "el_hel_eyel";
    static final String SIGIL = "el_hel_sigil";
    static final String SOUL = "el_hel_soul";
    static final String FLASH = "el_hel_flash";
    /** 문: 솟기 시작 · 다 솟음 · 문짝이 열리는 틱 수 (charge 안에 다 열림) · 문이 닫히는 틱 수 (crush − 2 에 쾅) · 가라앉는 틱 수 */
    static final int RISE_FROM = 2;
    static final int RISE_TO = 17;
    static final int OPEN_TICKS = 7;
    static final int CLOSE_TICKS = 6;
    static final int SINK = 18;
    /** 문짝이 열리는 각 (안쪽으로) */
    static final double OPEN_DEG = 100;
    /** 망자의 손: 솟기 전에 땅이 갈라지는 틱 (손이 땅속에서 솟는 틱) · 솟은 뒤 피해가 들어가는 틱 · 가라앉는 틱 */
    static final int PRE = 3;
    static final int STRIKE = 1;
    static final int SINK_HAND = 5;
    /** 시전자 눈 · 3인칭 카메라에서 이 칸 안에는 손을 띄우지 않음 (1인칭 화면을 덮지 않게) */
    static final double CLEAR = 2.4;
    /** 적이 많으면 손은 이만큼의 적까지 (피해는 모두) */
    static final int HAND_TARGETS = 10;

    /** 시전 하나 (시험 · 사진첩): 끌려간 적 · 띄운 손 수 · 문 자리 · 문지방 앞 (끌려가는 곳) · 쓴 틱 */
    static final class Cast {
        final Set<UUID> dragged = new HashSet<>();
        final Map<UUID, Hold> holds = new HashMap<>();
        int hands;
        Vec3 gate;
        Vec3 sill;
        Vec3 aim;
        final long at = Tasks.now();
    }

    /** 붙잡힌 적 하나: 움켜쥔 손 (몸을 따라감 — 손마다 몸에서 떨어진 자리) · 지난 몸 자리 */
    static final class Hold {
        final LivingEntity e;
        final List<Vfx.Prop> grips = new ArrayList<>();
        final List<Vec3> offs = new ArrayList<>();
        Vec3 last;

        Hold(LivingEntity e) {
            this.e = e;
            this.last = e.position();
        }
    }

    private static final Map<UUID, Cast> LAST = new HashMap<>();

    static void register() {
        RuneCast.register(FN, RuneHelheim::cast);
        RuneSystem.onForget(LAST::remove);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> LAST.clear());
    }

    /** 시험용: 이 사람의 마지막 시전 {끌려간 적 수, 띄운 손 수, 문 x, 문 z, 문지방 앞 x, 문지방 앞 z, 쓴 틱, 조준한 곳 x, 조준한 곳 z} (없으면 null) */
    static double[] last(UUID id) {
        Cast c = LAST.get(id);
        if (c == null || c.gate == null) return null;
        return new double[] {c.dragged.size(), c.hands, c.gate.x, c.gate.z, c.sill.x, c.sill.z, c.at, c.aim.x, c.aim.z};
    }

    /** 땅 높이 (x, z) — hint 둘레에서 못 찾으면 hint */
    static double groundY(ServerLevel level, double x, double z, double hint) {
        return RuneTerra.groundY(level, x, z, hint);
    }

    /** 문 모델 점 (픽셀) 의 세계 자리: 문 쥔 곳 g · 회전 q · 크기 s */
    static Vec3 gatePoint(Vec3 g, Quaternionf q, double s, double[] px) {
        Vector3f d = new Vector3f((float) ((px[0] - GATE_GRIP[0]) / 16 * s), (float) ((px[1] - GATE_GRIP[1]) / 16 * s), (float) ((px[2] - GATE_GRIP[2]) / 16 * s));
        q.transform(d);
        return new Vec3(g.x + d.x, g.y + d.y, g.z + d.z);
    }

    /** 문 틀 · 문짝 둘 · 문 안 (같은 쥔 곳 틀 — 문짝은 돌쩌귀를 쥔 곳으로 돌림) */
    static final class Gate {
        final Vfx.Fx fx;
        final Vec3 g;
        final Quaternionf q;
        final double s;
        final double H;
        Vfx.Prop frame;
        Vfx.Prop doorL;
        Vfx.Prop doorR;
        Vfx.Prop portal;
        double dy;
        double open;

        Gate(Vfx.Fx fx, Vec3 g, Quaternionf q, double s, double H) {
            this.fx = fx;
            this.g = g;
            this.q = q;
            this.s = s;
            this.H = H;
        }

        /** 땅속 dy 칸 (음수) · 문짝 열림 open 도 */
        void spawn(double dy0) {
            dy = dy0;
            Vec3 at = V.up(g, dy);
            frame = RuneProps.prop(fx, GATE, at, GATE_GRIP, q, s);
            portal = RuneProps.prop(fx, PORTAL, at, GATE_GRIP, q, s);
            doorL = RuneProps.prop(fx, DOOR_L, V.up(gatePoint(g, q, s, HINGE_L), dy), HINGE_L, doorRot(1, 0), s);
            doorR = RuneProps.prop(fx, DOOR_R, V.up(gatePoint(g, q, s, HINGE_R), dy), HINGE_R, doorRot(-1, 0), s);
        }

        /** 문짝 회전: 왼쪽 (+1) 은 모델 Y 둘레 +각 · 오른쪽 (−1) 은 −각 (둘 다 안쪽 — 모델 −Z 쪽으로 열림) */
        Quaternionf doorRot(int side, double deg) {
            return new Quaternionf(q).mul(new Quaternionf().rotateY((float) Math.toRadians(side * deg)));
        }

        /** ticks 틱 동안 높이 dy · 문짝 open 도로 */
        void to(double dy1, double open1, int ticks) {
            dy = dy1;
            open = open1;
            Vec3 at = V.up(g, dy);
            frame.move(at, ticks);
            portal.move(at, ticks);
            doorL.to(V.up(gatePoint(g, q, s, HINGE_L), dy), doorRot(1, open), -1, ticks);
            doorR.to(V.up(gatePoint(g, q, s, HINGE_R), dy), doorRot(-1, open), -1, ticks);
        }

        void remove() {
            frame.remove();
            portal.remove();
            doorL.remove();
            doorR.remove();
        }
    }

    /** 하늘의 두 눈 한 벌 (볼 사람 who 에게만 — null 이면 모두): 왼쪽 = 죽은 쪽 (얼음빛) · 오른쪽 = 산 쪽 (보랏빛), 높이 h 칸 (너비 = 높이 × 2) */
    static final class Eyes {
        final Vfx.Fx fx;
        final Vfx.Sprite l;
        final Vfx.Sprite r;
        final Vec3 atL;
        final Vec3 atR;
        final double h;

        Eyes(ServerLevel level, Vec3 mid, Vec3 side, double gap, double h, int life, java.util.function.Predicate<ServerPlayer> who) {
            this.h = h;
            atL = V.add(mid, side, -gap);
            atR = V.add(mid, side, gap);
            fx = Vfx.at(level, mid, life, who);
            l = fx.sprite(EYE_DEAD, atL).frame(0).size(h);
            r = fx.sprite(EYE_LIVE, atR).frame(0).size(h);
        }

        /**
         * 뜸 (0 → 3, 2틱마다 — 다 뜬 뒤 지워지기 전에 되풀이로 바꿈) → 3 · 4 되풀이 (6틱마다 — 4 = 홍채가 밝아짐) → 노려봄 (crush − 10 — 4 · 5 되풀이: 밝은 홍채 ·
         * 좁아진 눈동자) → 감김 (closeAt 부터 3 → 0, 2틱마다 한 칸 — 되풀이 한 칸으로 붙잡아 둠)
         */
        void animate(int crushAt, int closeAt) {
            for (Vfx.Sprite e : List.of(l, r)) e.play(1, 0, 4, 2, false);
            fx.on(8, () -> {
                for (Vfx.Sprite e : List.of(l, r)) e.play(8, 3, 2, 6, true);
            });
            fx.on(crushAt - 10, () -> {
                for (Vfx.Sprite e : List.of(l, r)) e.play(crushAt - 10, 4, 2, 4, true);
            });
            for (int i = 0; i < 4; i++) {
                final int fr = 3 - i;
                final int when = closeAt + i * 2;
                fx.on(when, () -> {
                    l.play(when, fr, 1, 1, true);
                    r.play(when, fr, 1, 1, true);
                });
            }
            l.until(closeAt + 10);
            r.until(closeAt + 10);
        }

        /** 두 눈에 번쩍 (헬 묶음 섬광 그림 — 이 벌을 보는 사람에게만, 눈 높이 × k) */
        void flash(double k) {
            for (Vec3 at : List.of(atL, atR)) {
                Vfx.Sprite s = fx.sprite(FLASH, at).size(h * k);
                s.play(fx.age(), 0, 8, 1, false);
            }
        }
    }

    // ------------------------------------------------------------ 시전

    static boolean cast(ServerPlayer sp, Runes.Rune r, double P, Obj k) {
        ServerLevel level = sp.level();
        String life = RuneKit.lifeToken(sp);
        boolean fin = RuneLimited.finale(sp, r);
        double R = k.num("radius");
        Vec3 c = RuneKit.groundAim(sp, k.numOr("range", 20));
        int charge = (int) k.num("charge");
        int gap = (int) k.num("gap");
        int hits = (int) k.num("hits");
        int lastWave = charge + (hits - 1) * gap;
        int crushAt = lastWave + (int) k.numOr("finish", 16);
        double bossMult = Runes.bossUtilMult(k, Runes.utilCost(r)); // 보스는 끌려가지 않는 대신 × 1 ÷ (1 − 유틸)
        Vec3 f = V.hdist(c, sp.position()) < 1.5 ? Kit.facingOf(sp) : V.flat(V.sub(c, sp.position()));
        Vec3 right = V.rightOf(f);
        // 문 자리: 조준한 곳에서 시전자 반대쪽 (적 무리 뒤) — 땅 높이. 조준한 곳 가까이 보스가 있으면 그 몸 뒤 (몸 너비의 반 + 2.4칸) 에 · 높이는 보스 키 × 1.15
        // 이상 (11칸까지 — 판 1 은 허수아비 왕보다 작은 문이 몸에 묻혔음, CI 46161330037)
        LivingEntity big = null;
        for (LivingEntity e : Kit.around(sp, c, Math.min(R, 4.5), 6)) {
            if (mmorpg.fabric.boss.Bosses.isBossEntity(e) && (big == null || e.getBbWidth() > big.getBbWidth())) big = e;
        }
        double back0 = Math.max(3.0, Math.min(5.2, R * 0.55));
        double back = big != null ? Math.max(back0, V.dot(V.sub(big.position(), c), f) + big.getBbWidth() * 0.5 + 2.4) : back0;
        Vec3 g0 = V.add(c, f, back);
        double gy = groundY(level, g0.x, g0.z, c.y);
        Vec3 g = new Vec3(g0.x, Math.abs(gy - c.y) > 3 ? c.y : gy, g0.z);
        double H0 = Math.max(5.5, Math.min(8.5, RuneKit.camDist(sp, V.up(g, 3)) * 0.62));
        double H = big != null ? Math.max(H0, Math.min(11.0, big.getBbHeight() * 1.15)) : H0;
        double s = H / (GATE_PX / 16.0);
        Quaternionf q = RuneProps.facing(V.scale(f, -1), V.UP);
        Vec3 sill = V.add(g, f, -1.7);
        RuneLimited.Tally tally = new RuneLimited.Tally();
        Cast cast = new Cast();
        cast.gate = g;
        cast.sill = sill;
        cast.aim = c;
        LAST.put(sp.getUUID(), cast);
        double skyK = skyTicksOf(sp);
        RuneKit.ultSkyFor(sp, level, c, FN, (int) Math.round((crushAt + (fin ? 50 : 30)) / skyK), SKY_FOG);
        int end = crushAt + (fin ? 46 : SINK + 14);

        // ---- 쓸 때: 시전자 발밑 룬 · 손에서 조준한 곳으로 보랏빛 · 땅 마법진 · 종소리
        SkillFx.rune(level, sp.position(), Opt.of("size", 1.5, "life", (charge + 4) / 20.0, "color", VIOLET, "alpha", 0.9, "rate", 140.0, "progress", 1.0));
        Vec3 hand = V.add(V.up(sp.getEyePosition(), -0.45), V.rightOf(Kit.facingOf(sp)), -0.35);
        RuneKit.flyStreak(level, hand, V.up(c, 0.4), 34, LIVE, LIVE_CORE, 0.85, 0.28);
        RuneKit.selfCue(sp, VIOLET, PALE, true);
        Vfx.Fx ground = Vfx.at(level, V.up(c, 0.07), end + 4);
        List<Vfx.Sprite> sigil = sigil(ground, V.up(c, 0.07), f, right, 2 * R + 1.2);
        sigilSize(sigil, (2 * R + 1.2) * 0.2, 0);
        ground.on(1, () -> sigilSize(sigil, 2 * R + 1.2, 8)); // 다음 틱에 (띄우는 패킷은 처음 크기 — 커지는 보간이 보이게)
        for (Vfx.Sprite t : sigil) t.fade(crushAt + 8, 10);
        RuneKit.novaRing(level, c, R * 0.25, 3.2, DEAD, DEAD_CORE, Opt.of("life", 0.5, "fade", 0.5));
        SkillFx.play(level, "block.bell.use", c, 0.5, 1.6);
        SkillFx.play(level, "block.bell.resonate", c, 0.6, 0.9);
        SkillFx.play(level, "ambient.soul_sand_valley.mood", c, 0.8, 1.2);
        SkillFx.play(level, "block.beacon.power_select", sp.position(), 0.6, 1.0);

        // ---- 하늘의 두 눈 (왼쪽 = 죽은 쪽 얼음빛 · 오른쪽 = 산 쪽 보랏빛): 0 감김 → 3 뜸 → 3 · 4 · 5 되풀이 → 끝에 감김. 두 벌 (보는 사람마다 하나):
        // 쓴 사람 1인칭 = 문 양옆 (시전자 눈에서 문 너머 6칸 · 올려본 각 17° · 옆으로 21° · 크기는 거리 × 0.16 — 문 위에 띄우면 1인칭 화면 위로 잘림,
        // CI 46161330037), 다른 사람 · 3인칭 (영상 카메라 포함) = 문 위 (판 1 자리 — 옆에서 보면 양옆 눈 하나가 화면 밖으로 나감, CI 46163325239)
        boolean selfAbove = mmorpg.fabric.vfx.PBridge.thirdPersonOf(sp);
        int closeAt = crushAt + (fin ? 30 : 12);
        Vec3 aboveMid = RuneKit.skyPoint(sp, g, 3.5, 20, H + 1.6, H + 5.5);
        List<Eyes> eyePairs = new ArrayList<>();
        eyePairs.add(new Eyes(level, aboveMid, right, 2.9 + H * 0.06, 2.0 + H * 0.06, end + 4, selfAbove ? null : p -> p != sp));
        if (!selfAbove) {
            Vec3 eye0 = sp.getEyePosition();
            double toGate = Math.hypot(g.x - eye0.x, g.z - eye0.z);
            Vec3 ef = toGate > 1.5 ? V.flat(V.sub(g, eye0)) : f;
            double eh = toGate + 6.0;
            double fh = Math.max(2.2, eh * 0.16);
            double fgap = Math.max(H * 0.5 + fh * 0.9, eh * Math.tan(Math.toRadians(21)));
            Vec3 flankMid = new Vec3(eye0.x + ef.x * eh, Math.max(g.y + H * 0.8, eye0.y + Math.tan(Math.toRadians(17)) * eh), eye0.z + ef.z * eh);
            eyePairs.add(new Eyes(level, flankMid, V.rightOf(ef), fgap, fh, end + 4, p -> p == sp));
        }
        for (Eyes e : eyePairs) e.animate(crushAt, closeAt);
        SkillFx.play(level, "entity.elder_guardian.curse", aboveMid, 0.6, 0.9);
        RuneKit.later(2, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            for (Eyes e : eyePairs) e.flash(0.75);
        });

        // ---- 문이 솟음 (땅이 갈라지며 · 뼈 가루 · 얼음 조각)
        Vfx.Fx gfx = Vfx.at(level, g, end + 6);
        Gate gate = new Gate(gfx, g, q, s, H);
        gate.spawn(-(H + 0.8));
        gfx.on(RISE_FROM, () -> gate.to(0, 0, RISE_TO - RISE_FROM));
        RuneKit.glowCrack(level, g, H * 0.55, VIOLET, DEAD_CORE, Opt.of("life", (RISE_TO + 10) / 20.0, "fade", 0.5, "v", 1.0));
        Kit.ticks(t -> {
            if (!RuneKit.sameLife(sp, life) || t > RISE_TO - RISE_FROM) return false;
            if (t % 2 == 0) {
                Vec3 base = V.add(g, right, (Kit.rand() - 0.5) * H * 0.8);
                RuneGlacier.shards(level, V.up(base, 0.2), 6, 0.5, 0.3, 0.12);
                SkillFx.fx(level, "rpg:dust", V.up(base, 0.4), Opt.of("size", 1.4, "life", 0.7, "color", MIST, "alpha", 0.55));
            }
            if (t % 5 == 0) {
                SkillFx.play(level, "block.deepslate.break", g, 0.5 + t * 0.01, 1.2);
                SkillFx.play(level, "block.bone_block.break", g, 0.6, 1.0);
            }
            return true;
        });
        SkillFx.play(level, "block.respawn_anchor.charge", g, 0.5, 1.2);
        SkillFx.play(level, "entity.warden.emerge", g, 0.8, 1.0);

        // ---- 문이 열림 (안쪽으로) · 찬 안개 · 문 안의 빛
        int openAt = charge - OPEN_TICKS - 1;
        gfx.on(openAt, () -> gate.to(0, OPEN_DEG, OPEN_TICKS));
        RuneKit.later(openAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            SkillFx.play(level, "block.iron_door.open", g, 0.5, 1.6);
            SkillFx.play(level, "entity.warden.sonic_charge", g, 0.55, 1.0);
            SkillFx.play(level, "block.portal.trigger", g, 1.4, 0.35);
        });
        RuneKit.later(charge - 2, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            Vec3 mid = gatePoint(g, q, s, PORTAL_MID);
            RuneKit.skyFlare(level, mid, H * 0.38, DEAD, DEAD_CORE, Opt.of("life", 0.5, "grow", 0.4, "fade", 0.6));
            RuneKit.novaRing(level, V.up(sill, 0.1), 1.0, 3.0, DEAD, DEAD_CORE, Opt.of("life", 0.5));
            for (int i = 0; i < 7; i++) {
                Vec3 from = V.add(V.up(g, 0.4), right, (i - 3) * H * 0.07);
                Vec3 to = V.add(V.add(from, f, -(R * 0.8)), right, (i - 3) * 0.5);
                RuneKit.flyStreak(level, from, V.up(to, 0.2), 14, MIST, FROST, 0.9, 0.35);
            }
        });
        // 문이 열려 있는 동안: 문지방에서 찬 안개 · 문 안의 혼 반짝임 (4틱마다)
        RuneKit.later(charge, () -> Kit.ticks(t -> {
            if (!RuneKit.sameLife(sp, life) || t >= crushAt - CLOSE_TICKS - 2 - charge) return false;
            if (t % 4 != 0) return true;
            Vec3 p = V.add(V.add(sill, right, (Kit.rand() - 0.5) * H * 0.5), f, -Kit.rand() * 1.5);
            if (RuneKit.camDist(sp, p) > 3) SkillFx.fx(level, "rpg:dust", V.up(p, 0.3), Opt.of("size", 1.6, "life", 0.9, "color", MIST, "alpha", 0.45));
            RuneGlacier.snow(level, V.up(p, 0.6), 2, 0.4, 0.2, 0.01);
            if (t % 8 == 0) {
                Vec3 mid = gatePoint(g, q, s, PORTAL_MID);
                RuneKit.skyFlare(level, V.add(mid, right, (Kit.rand() - 0.5) * H * 0.3), 0.7, DEAD, DEAD_CORE, Opt.of("life", 0.35, "grow", 0.3, "fade", 0.6));
            }
            return true;
        }));

        // ---- 망자의 손 (gap 틱마다 hits 번)
        Vfx.Fx hfx = Vfx.at(level, c, end + 4);
        for (int i = 0; i < hits; i++) {
            final int at = charge + i * gap;
            final int wave = i;
            final int left = hits - i;
            Map<UUID, List<Vfx.Prop>> risen = new HashMap<>();
            RuneKit.later(at - PRE, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                int drawn = 0;
                for (LivingEntity e : Kit.around(sp, c, R, 4)) {
                    if (drawn++ >= HAND_TARGETS) break;
                    risen.put(e.getUUID(), raise(sp, level, hfx, e, f, right, wave, cast));
                    RuneKit.glowCrack(level, V.up(e.position(), 0.05), 1.0 + e.getBbWidth(), VIOLET, DEAD_CORE,
                            Opt.of("life", 0.6, "fade", 0.5, "v", (double) (wave % 2)));
                }
                // 빈 자리에도 손 (적이 적을수록 많이 — 카메라 가까이 · 시전자 쪽 앞자리는 빼고)
                int extra = risen.isEmpty() ? 4 : risen.size() < 3 ? 2 : 1;
                for (int j = 0; j < extra; j++) {
                    Vec3 p = null;
                    for (int tries = 0; tries < 8 && p == null; tries++) {
                        Vec3 qq = RuneGlacier.anywhere(c, R * 0.9, c.y);
                        qq = new Vec3(qq.x, groundY(level, qq.x, qq.z, c.y), qq.z);
                        if (RuneKit.camDist(sp, V.up(qq, 1.0)) > CLEAR + 1.6 && Math.abs(qq.y - c.y) < 3 && !RuneGlacier.nearSide(sp, c, R, qq, 0.2)) p = qq;
                    }
                    if (p != null) decoHand(level, hfx, p, f, cast);
                }
            });
            RuneKit.later(at, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                // 움켜쥠: 솟은 손 → 움켜쥔 손 (같은 자리) · 앞 손은 가라앉음
                for (Map.Entry<UUID, List<Vfx.Prop>> en : risen.entrySet()) {
                    Hold h = cast.holds.get(en.getKey());
                    LivingEntity e = h != null ? h.e : findIn(level, c, R + 6, en.getKey());
                    if (e == null) {
                        for (Vfx.Prop p : en.getValue()) sinkProp(hfx, p);
                        continue;
                    }
                    if (h == null) {
                        h = new Hold(e);
                        cast.holds.put(e.getUUID(), h);
                    }
                    for (Vfx.Prop old : h.grips) sinkProp(hfx, old);
                    h.grips.clear();
                    h.offs.clear();
                    h.last = e.position();
                    for (Vfx.Prop p : en.getValue()) {
                        Vfx.Prop gp = RuneProps.prop(hfx, HAND_GRIP, p.pos(), HAND_BASE, p.rot(), p.scale());
                        p.remove();
                        h.grips.add(gp);
                        h.offs.add(V.sub(gp.pos(), e.position()));
                    }
                    soul(sp, level, RuneLimited.body(e), gatePoint(g, q, s, PORTAL_MID), 12 + (int) (Kit.rand() * 4));
                }
                for (int j = 0; j < 2; j++) {
                    Vec3 p = RuneGlacier.anywhere(c, R * 0.85, c.y);
                    if (RuneKit.camDist(sp, p) > 3) soul(sp, level, V.up(p, 0.4), gatePoint(g, q, s, PORTAL_MID), 16 + (int) (Kit.rand() * 5));
                }
                for (Vfx.Sprite t : sigil) t.frame(1);
                ground.on(ground.age() + 3, () -> {
                    for (Vfx.Sprite t : sigil) t.frame(0);
                });
                Vec3 mid = c;
                SkillFx.play(level, "block.soul_sand.break", mid, 0.55, 1.4);
                SkillFx.play(level, "entity.skeleton.ambient", mid, 0.45 + Kit.rand() * 0.1, 0.9);
                if (wave % 2 == 0) SkillFx.play(level, "entity.drowned.ambient", mid, 0.5, 0.8);
                SkillFx.play(level, "block.chain.place", mid, 0.6, 0.8);
            });
            RuneKit.later(at + STRIKE, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                for (LivingEntity e : Kit.around(sp, c, R, 4)) {
                    boolean boss = mmorpg.fabric.boss.Bosses.isBossEntity(e);
                    RuneLimited.hit(sp, life, e, P, k.num("mult") * (boss ? bossMult : 1), DamageNumbers.Style.HAND, tally, x -> grabbed(sp, level, x, cast, g, f, right,
                            c, R, left, gap, boss));
                }
            });
        }
        // 붙잡힌 적을 따라가는 손 (매 틱 — 몸이 움직인 만큼)
        Kit.ticks(t -> {
            if (!RuneKit.sameLife(sp, life) || t > crushAt + 2) return false;
            for (Hold h : cast.holds.values()) {
                if (h.e.isRemoved() || !h.e.isAlive()) continue;
                Vec3 p = h.e.position();
                if (p.distanceToSqr(h.last) < 1e-4) continue;
                for (int j = 0; j < h.grips.size(); j++) h.grips.get(j).move(V.add(p, h.offs.get(j)), 1);
                h.last = p;
            }
            return true;
        });

        // ---- 문이 닫힘 · 굘 강의 물결
        RuneKit.later(crushAt - 10, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            SkillFx.play(level, "entity.elder_guardian.curse", aboveMid, 0.5, 1.0);
            for (Eyes e : eyePairs) e.flash(0.9);
        });
        gfx.on(crushAt - CLOSE_TICKS - 2, () -> gate.to(0, 0, CLOSE_TICKS));
        RuneKit.later(crushAt - 2, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            SkillFx.play(level, "entity.zombie.attack_iron_door", g, 0.5, 1.6);
            SkillFx.play(level, "block.iron_door.close", g, 0.45, 1.6);
            SkillFx.play(level, "block.anvil.land", g, 0.5, 0.9);
            SkillFx.fx(level, "rpg:dust", V.up(sill, 0.3), Opt.of("size", 2.6, "life", 0.8, "color", MIST, "alpha", 0.7));
            RuneKit.novaRing(level, V.up(g, 0.1), H * 0.15, 3.0, GOLD, GOLD_CORE, Opt.of("life", 0.4));
        });
        RuneKit.later(crushAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            RuneKit.later(1, () -> RuneKit.ultFlashFor(sp, level, c, FN, "flash", Opt.of("time", new double[] {0.03, 0.0, 0.3})));
            gjoll(sp, level, g, sill, f, right, c, R, H);
            for (LivingEntity e : Kit.around(sp, c, R, 5)) {
                boolean boss = mmorpg.fabric.boss.Bosses.isBossEntity(e);
                RuneLimited.hit(sp, life, e, P, k.num("crush") * (boss ? bossMult : 1), DamageNumbers.Style.GJOLL, tally, x -> {
                    if (!boss) RuneKit.knock(x, V.scale(f, -1), 0.35, k.numOr("lift", 0.35));
                    RuneGlacier.shards(level, RuneLimited.body(x), 14, x.getBbWidth() * 0.5, x.getBbHeight() * 0.3, 0.15);
                });
            }
            // 망자의 손이 놓고 가라앉음
            for (Hold h : cast.holds.values()) {
                for (Vfx.Prop p : h.grips) sinkProp(hfx, p);
                h.grips.clear();
            }
        });
        RuneLimited.saveTally(sp, FN, tally, crushAt + 10);

        // ---- 끝: 문이 가라앉음 (6돌은 망자의 창이 꿰뚫은 뒤)
        if (fin) {
            RuneKit.later(crushAt + 6, () -> spear(sp, level, gate, aboveMid, eyePairs, right, life, skyK));
            gfx.on(crushAt + 30, () -> gate.to(-(H + 1.0), 0, SINK));
        } else {
            gfx.on(crushAt + 8, () -> gate.to(-(H + 1.0), 0, SINK));
        }
        int sinkAt = crushAt + (fin ? 30 : 8);
        RuneKit.later(sinkAt, () -> {
            SkillFx.play(level, "block.deepslate.break", g, 0.45, 1.2);
            SkillFx.play(level, "block.bone_block.break", g, 0.5, 1.0);
            for (int i = 0; i < 6; i++) {
                Vec3 base = V.add(g, right, (i - 2.5) * H * 0.14);
                SkillFx.fx(level, "rpg:dust", V.up(base, 0.4), Opt.of("size", 1.6, "life", 0.9, "color", MIST, "alpha", 0.55));
            }
        });
        gfx.on(sinkAt + SINK + 1, gate::remove);
        return true;
    }

    /** 이 사람이 지금 쓴 헬헤임의 문의 하늘빛 시간 배율 (3돌 미만이면 1 — 긴 룬이라 6돌 배율 1.5 를 나눠 씀) */
    static double skyTicksOf(ServerPlayer sp) {
        mmorpg.core.RuneBreak.Fx fx = Breakthrough.castFx(sp, FN);
        return fx != null && fx.skyTicks() > 0 ? fx.skyTicks() : 1;
    }

    /** 이 둘레에서 id 의 몸 (없으면 null) */
    static LivingEntity findIn(ServerLevel level, Vec3 c, double r, UUID id) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(c, c).inflate(r))) {
            if (e.getUUID().equals(id)) return e.isAlive() ? e : null;
        }
        return null;
    }

    // ------------------------------------------------------------ 땅 마법진 (2 × 2 조각 · 땅에 눕힘 — 반은 얼음빛 (보는 사람 왼쪽) · 반은 보랏빛)

    static List<Vfx.Sprite> sigil(Vfx.Fx fx, Vec3 at, Vec3 f, Vec3 right, double size) {
        Quaternionf face = Vfx.basis(right, f, V.UP);
        List<Vfx.Sprite> out = new ArrayList<>();
        for (int rr = 0; rr < 2; rr++) {
            for (int cc = 0; cc < 2; cc++) {
                Vfx.Sprite t = fx.sprite(SIGIL + "_" + rr + cc, at).fixed(face).frame(0);
                out.add(t);
            }
        }
        return out;
    }

    /** 마법진 조각 넷의 크기 · 자리 (지름 size — ticks 틱 보간) */
    static void sigilSize(List<Vfx.Sprite> tiles, double size, int ticks) {
        double t0 = size / 2;
        for (int n = 0; n < tiles.size(); n++) {
            int rr = n / 2;
            int cc = n % 2;
            Vfx.Sprite t = tiles.get(n);
            t.offset((cc - 0.5) * t0, (0.5 - rr) * t0);
            t.to(null, t0, ticks);
        }
    }

    // ------------------------------------------------------------ 망자의 손

    /**
     * 적 하나 둘레에 망자의 손이 솟음 (PRE 틱 — 땅속에서 손바닥을 적 쪽으로 · 조금 기울어): 끌 수 있는 적은 둘 (끌려가는 쪽의 양옆 — 앞뒤로 번갈아), 보스는 큰 손 셋
     * (둘레). 손 높이 = 몸 높이 × 1.0 (1.4 ~ 3.8칸 — 보스는 × 0.7, 2.4 ~ 6칸 — 판 2: 판 1 의 × 0.85 · 잿빛 손은 몹 옆에서 묻혔음, CI 46161330037) · 손목에 얼음빛
     * 혼불 (솟는 동안 — 땅에서 손을 따라 오름). 시전자 눈 · 카메라에서 CLEAR 칸 안이면 띄우지 않음
     */
    static List<Vfx.Prop> raise(ServerPlayer sp, ServerLevel level, Vfx.Fx fx, LivingEntity e, Vec3 f, Vec3 right, int wave, Cast cast) {
        List<Vfx.Prop> out = new ArrayList<>();
        boolean boss = mmorpg.fabric.boss.Bosses.isBossEntity(e);
        double bw = e.getBbWidth();
        double bh = e.getBbHeight();
        double hh = boss ? Math.max(2.4, Math.min(6.0, bh * 0.7)) : Math.max(1.4, Math.min(3.8, bh * 1.0));
        int n = boss ? 3 : 2;
        double a0 = boss ? wave * 40.0 : (wave % 2 == 0 ? 25.0 : -25.0);
        for (int i = 0; i < n; i++) {
            Vec3 dir;
            if (boss) dir = V.turnY(f, a0 + i * 120.0);
            else dir = V.turnY(i == 0 ? right : V.scale(right, -1), i == 0 ? a0 : -a0);
            Vec3 at = V.add(e.position(), dir, bw * 0.5 + (boss ? 0.7 : 0.45));
            double gy = groundY(level, at.x, at.z, e.getY());
            if (Math.abs(gy - e.getY()) < 2.5) at = new Vec3(at.x, gy, at.z);
            if (RuneKit.camDist(sp, V.up(at, hh * 0.5)) < CLEAR) continue;
            // 시전자 카메라 가까이 (4.5칸 안) 는 작게 (× 0.6 까지 — 1인칭 화면 아래를 큰 손이 덮지 않게, CI 46163325239)
            double hk = hh * RuneKit.nearK(sp, V.up(at, hh * 0.5), 4.5, 0.6);
            Vec3 toBody = V.flat(V.sub(e.position(), at));
            Vec3 axis = V.unit(V.add(V.UP, toBody, 0.32));
            Quaternionf rot = handRot(axis, toBody);
            double sc = (hk + 0.5) / (HAND_PX / 16.0);
            Vec3 buried = V.add(at, axis, -(hk + 0.8));
            Vfx.Prop p = RuneProps.prop(fx, HAND, buried, HAND_BASE, rot, sc * 0.8);
            Vec3 up = V.add(at, axis, -0.5);
            fx.on(fx.age() + 1, () -> p.to(up, null, sc, PRE - 1));
            out.add(p);
            cast.hands++;
            // 손목의 혼불 (땅에서 손을 따라 솟고 움켜쥘 때 꺼짐)
            Vfx.Sprite wisp = fx.sprite(SOUL, V.up(at, 0.2)).size(hk * 0.4);
            wisp.play(fx.age(), 0, 6, 2, true);
            Vec3 wispTo = V.add(at, axis, hk * 0.32);
            fx.on(fx.age() + 1, () -> wisp.to(wispTo, hk * 0.62, PRE - 1));
            wisp.fade(fx.age() + PRE, 3);
            wisp.until(fx.age() + PRE + 4);
            RuneGlacier.shards(level, V.up(at, 0.15), 5, 0.3, 0.2, 0.1);
            SkillFx.fx(level, "rpg:dust", V.up(at, 0.35), Opt.of("size", 0.9, "life", 0.5, "color", MIST, "alpha", 0.6));
        }
        return out;
    }

    /** 손의 회전: 모델 +Y = 팔 (axis) · +Z = 손바닥이 보는 쪽 (palm — axis 에 수직으로 맞춤) */
    static Quaternionf handRot(Vec3 axis, Vec3 palm) {
        Vec3 y = V.unit(axis);
        Vec3 z = V.sub(palm, V.scale(y, V.dot(palm, y)));
        if (V.len(z) < 1e-4) z = Math.abs(y.y) < 0.9 ? V.cross(y, V.UP) : new Vec3(1, 0, 0);
        z = V.unit(z);
        Vec3 x = V.unit(V.cross(y, z));
        return Vfx.basis(x, y, z);
    }

    /** 빈 자리의 손: 솟아 허공을 움켜쥐고 가라앉음 */
    static void decoHand(ServerLevel level, Vfx.Fx fx, Vec3 at, Vec3 f, Cast cast) {
        double hh = 1.2 + Kit.rand() * 1.2;
        Vec3 lean = V.turnY(f, (Kit.rand() - 0.5) * 360);
        Vec3 axis = V.unit(V.add(V.UP, lean, 0.25));
        Quaternionf rot = handRot(axis, V.scale(f, -1));
        double sc = (hh + 0.5) / (HAND_PX / 16.0);
        Vfx.Prop p = RuneProps.prop(fx, HAND, V.add(at, axis, -(hh + 0.8)), HAND_BASE, rot, sc * 0.8);
        Vec3 up = V.add(at, axis, -0.5);
        fx.on(fx.age() + 1, () -> p.to(up, null, sc, PRE - 1));
        int grab = fx.age() + PRE + 2;
        fx.on(grab, () -> {
            Vfx.Prop gp = RuneProps.prop(fx, HAND_GRIP, p.pos(), HAND_BASE, p.rot(), p.scale());
            p.remove();
            fx.on(fx.age() + 4, () -> sinkProp(fx, gp));
        });
        cast.hands++;
        RuneGlacier.shards(level, V.up(at, 0.15), 4, 0.3, 0.2, 0.1);
    }

    /** 손이 가라앉음 (SINK_HAND 틱 — 땅속으로 · 작아짐) 뒤 지움 */
    static void sinkProp(Vfx.Fx fx, Vfx.Prop p) {
        if (p == null) return;
        double sc = p.scale();
        p.to(V.up(p.pos(), -Math.max(1.6, sc * 2.0)), null, sc * 0.6, SINK_HAND);
        fx.on(fx.age() + SINK_HAND + 1, p::remove);
    }

    /**
     * 망자의 손에 맞음 (피해가 들어간 뒤): 끌 수 있는 적은 문 앞 (문지방 앞 1.7칸 + 옆으로 남긴 몫) 쪽으로 이번 손 몫만큼 (남은 손 수로 나눔 · 0.8 ~ 2.8칸) 6틱에 끌려감,
     * 보스가 아니면 묶음 (구속 XI — 다음 손까지 · 마지막 손은 문이 닫힐 때까지). 몸에서 얼음빛 혼 조각
     */
    static void grabbed(ServerPlayer sp, ServerLevel level, LivingEntity x, Cast cast, Vec3 g, Vec3 f, Vec3 right, Vec3 c, double R, int left, int gap, boolean boss) {
        if (x.isRemoved() || !x.isAlive()) return;
        SkillFx.fx(level, "rpg:arrow_spark", RuneLimited.body(x), Opt.of("dir", V.UP, "speed", 3.0, "size", 0.3, "grow", 0.8, "life", 0.4, "color", DEAD_CORE, "alpha", 1.0));
        if (boss) return;
        RuneKit.effect(x, "slowness", gap + 6, 10);
        if (!RuneGravity.gravityMovable(x) || Kit.hasFamily(x, "rpg_dummy")) return;
        Vec3 from = x.position();
        double lat = Math.max(-2.2, Math.min(2.2, V.dot(V.sub(from, c), right))) * 0.6;
        Vec3 hold = V.add(V.add(cast.sill, right, lat), f, -0.0);
        Vec3 d = new Vec3(hold.x - from.x, 0, hold.z - from.z);
        double dist = Math.hypot(d.x, d.z);
        if (dist < 0.5) return;
        double step = Math.min(dist, Math.max(0.8, Math.min(2.8, dist / Math.max(1, left) * 1.3)));
        Vec3 u = new Vec3(d.x / dist, 0, d.z / dist);
        cast.dragged.add(x.getUUID());
        int n = 6;
        for (int i = 1; i <= n; i++) {
            final double k = 1 - Math.pow(1 - i / (double) n, 2);
            final int ii = i;
            RuneKit.later(1 + i, () -> {
                if (x.isRemoved() || !x.isAlive()) return;
                Vec3 p = V.add(from, u, step * k);
                RuneKit.moveTo(x, new Vec3(p.x, RuneKit.groundAt(level, p, p.y), p.z), null);
                if (ii % 2 == 0) SkillFx.fx(level, "rpg:dust", V.up(x.position(), 0.15), Opt.of("size", 0.8, "life", 0.4, "color", MIST, "alpha", 0.5));
            });
        }
    }

    /** 혼 하나: from (몸) 에서 솟아 문 안 (to) 으로 ticks 틱에 빨려 들어가며 작아짐 */
    static void soul(ServerPlayer sp, ServerLevel level, Vec3 from, Vec3 to, int ticks) {
        Vfx.Fx s = Vfx.at(level, from, ticks + 4);
        Vfx.Sprite w = s.sprite(SOUL, from).size(0.7);
        w.play(0, 0, 6, 2, true);
        Vec3 up = V.up(from, 1.0);
        s.on(1, () -> w.to(up, 0.85, 4));
        s.on(5, () -> w.to(to, 0.3, Math.max(1, ticks - 5)));
        w.until(ticks + 1);
    }

    // ------------------------------------------------------------ 굘 강의 물결

    /**
     * 문지방 아래에서 굘 강의 얼음 물결이 시전자 쪽으로 밀려 나옴: 3D 파도 벽 (폭 = 범위 × 1.8 · 높이 2.4칸 — 범위 × 2 를 9틱에) · 지나간 자리에 줄지어 솟는 얼음 가시 ·
     * 물보라 · 얼음 조각 · 문 앞 충격 고리 (얼음빛 · 금빛) · 혼이 터져 나옴. 시전자 눈 · 카메라 가까이는 얼음 가시를 세우지 않음
     */
    static void gjoll(ServerPlayer sp, ServerLevel level, Vec3 g, Vec3 sill, Vec3 f, Vec3 right, Vec3 c, double R, double H) {
        Vec3 back = V.scale(f, -1);
        double dist = Math.max(4, V.hdist(sill, c) + R * 0.9);
        // 시전자 앞에서 멈춤 (물마루 앞 끝 · 부서지며 1.2칸 더 감 — 시전자 3.2칸 앞까지): 판 1 은 시전자를 지나 1인칭 화면을 다 덮었음 (CI 46161330037)
        dist = Math.max(2.0, Math.min(dist, V.hdist(sill, sp.position()) + 0.6 - 3.8 - 1.2));
        int ticks = 9;
        RuneTide.waveWall(level, V.up(V.add(sill, f, 0.6), 0.0), back, R * 1.8, 2.4, dist, ticks);
        RuneKit.novaRing(level, V.up(sill, 0.12), 1.2, 4.2, DEAD, DEAD_CORE, Opt.of("life", 0.6));
        RuneKit.later(2, () -> RuneKit.novaRing(level, V.up(sill, 0.12), 1.0, 3.4, GOLD, GOLD_CORE, Opt.of("life", 0.5)));
        // 물결이 지나간 길만 검게 (판 1 은 범위 × 1.05 — 1인칭 발밑까지 검보랏빛 판이 덮었음, CI 46163325239)
        RuneKit.glowCrack(level, V.add(sill, back, dist * 0.5), Math.max(2.5, dist * 0.55 + 1.0), DEAD, DEAD_CORE, Opt.of("life", 2.2, "fade", 0.5, "v", 1.0));
        SkillFx.burst(level, V.up(sill, 1.0), DEAD_CORE, 1.6 * RuneKit.nearK(sp, V.up(sill, 1), 8, 0.4), 0.4);
        RuneGlacier.shards(level, V.up(sill, 0.6), 60, R * 0.4, 0.6, 0.3);
        level.sendParticles(ParticleTypes.SPLASH, sill.x, sill.y + 0.5, sill.z, 80, R * 0.4, 0.3, R * 0.4, 0.5);
        SkillFx.play(level, "entity.generic.splash", sill, 0.55, 1.6);
        SkillFx.play(level, "item.trident.riptide_3", sill, 0.6, 1.2);
        SkillFx.play(level, "block.glass.break", sill, 0.55, 1.2);
        SkillFx.play(level, "entity.player.hurt_freeze", sill, 0.6, 1.0);
        // 지나간 자리에 얼음 가시 (줄마다 — 물결과 같은 빠르기)
        int rows = 5;
        for (int i = 0; i < rows; i++) {
            final double along = dist * (i + 0.6) / rows;
            final int ii = i;
            RuneKit.later(1 + (int) Math.round(ticks * (i + 0.6) / rows), () -> {
                for (int j = -2; j <= 2; j++) {
                    Vec3 p = V.add(V.add(sill, back, along), right, j * R * 0.32 + (Kit.rand() - 0.5) * 0.8);
                    p = new Vec3(p.x, groundY(level, p.x, p.z, sill.y), p.z);
                    if (RuneKit.camDist(sp, V.up(p, 1.0)) < CLEAR + 0.8 || Math.abs(p.y - sill.y) > 3) continue;
                    RuneProps.iceSpike(level, p, 1.0 + Kit.rand() * 1.2 - ii * 0.08, 10 + (int) (Kit.rand() * 6), Kit.rand() * 360);
                    level.sendParticles(ParticleTypes.SPLASH, p.x, p.y + 0.3, p.z, 10, 0.4, 0.2, 0.4, 0.3);
                }
                if (ii % 2 == 0) SkillFx.play(level, "block.glass.break", V.add(sill, back, along), 0.7 + ii * 0.06, 0.8);
            });
        }
        // 문에서 터져 나오는 혼
        Vec3 mid = V.up(g, H * 0.35);
        for (int i = 0; i < 8; i++) {
            double a = (i - 3.5) * 16;
            Vec3 d = V.unit(V.add(V.turnY(back, a), V.UP, 0.3));
            RuneKit.flyStreak(level, mid, V.add(mid, d, R * 0.7), 20, DEAD, DEAD_CORE, 0.8, 0.3);
        }
    }

    // ------------------------------------------------------------ 6돌 망자의 창

    /**
     * 6돌 망자의 창 (피해 없음): 두 눈 사이 높이에 거대한 창 (길이 = 문 높이 × 1.5) 이 촉을 아래로 나타나 (금빛 · 얼음빛 섬광) 닫힌 문의 아치를 지나 문지방까지 내리꽂힘
     * (5틱) → 얼음 · 금빛 터짐 · 하늘빛이 차가운 남빛 · 창은 문과 함께 가라앉음
     */
    static void spear(ServerPlayer sp, ServerLevel level, Gate gate, Vec3 eyes, List<Eyes> eyePairs, Vec3 right, String life, double skyK) {
        if (!RuneKit.sameLife(sp, life)) return;
        double L = gate.H * 1.9;
        double sc = L / (SPEAR_PX / 16.0);
        Vec3 down = V.DOWN;
        Quaternionf rot = RuneProps.along(down, right);
        Vec3 top = gatePoint(gate.g, gate.q, gate.s, ARCH_TOP);
        // 창 가운데 (쥔 곳) 자리: 촉 끝이 문지방 (땅 + 0.3) 에 닿을 때 = 땅 + 0.3 + (촉 끝 − 가운데) 의 길이
        double tipToMid = (32 - SPEAR_MID[1]) / 16.0 * sc;
        Vec3 endMid = V.up(new Vec3(top.x, gate.g.y, top.z), 0.3 + tipToMid);
        Vec3 startMid = new Vec3(endMid.x, Math.max(eyes.y + 2.5, endMid.y + L * 0.9), endMid.z);
        Vfx.Fx fx = gate.fx;
        Vfx.Prop p = RuneProps.prop(fx, SPEAR, startMid, SPEAR_MID, rot, sc * 0.6);
        fx.on(fx.age() + 1, () -> p.size(sc, 4));
        RuneKit.skyFlare(level, V.add(startMid, down, -L * 0.4), 2.6, GOLD, GOLD_CORE, Opt.of("life", 0.5, "grow", 0.5, "fade", 0.6));
        for (Eyes e : eyePairs) e.flash(1.1);
        SkillFx.play(level, "item.trident.return", startMid, 0.5, 1.4);
        SkillFx.play(level, "block.beacon.activate", startMid, 0.6, 1.2);
        fx.on(fx.age() + 5, () -> p.move(endMid, 5));
        // 내리꽂히는 자취 (촉 끝 — 얼음빛 · 금빛 두 줄)
        double tipOff = (32 - SPEAR_MID[1]) / 16.0 * sc;
        RuneKit.later(5, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            Vec3 a = V.up(startMid, -tipOff);
            Vec3 b = V.up(endMid, -tipOff);
            RuneKit.streak(level, V.add(a, right, 0.25), V.add(b, right, 0.25), DEAD_CORE, 0.9, 0.35, 0.9, 0);
            RuneKit.streak(level, V.add(a, right, -0.25), V.add(b, right, -0.25), GOLD_CORE, 0.6, 0.3, 0.85, 0.05);
        });
        RuneKit.later(10, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            RuneKit.ultSkyFor(sp, level, gate.g, FN, (int) Math.round(60 / skyK), SPEAR_FOG);
            Vec3 hit = V.up(gate.g, 0.4);
            RuneKit.novaRing(level, V.up(gate.g, 0.12), gate.H * 0.2, 4.0, DEAD, DEAD_CORE, Opt.of("life", 0.7));
            RuneKit.later(2, () -> RuneKit.novaRing(level, V.up(gate.g, 0.12), gate.H * 0.15, 3.4, GOLD, GOLD_CORE, Opt.of("life", 0.6)));
            RuneKit.skyFlare(level, V.up(gate.g, gate.H * 0.5), gate.H * 0.55, DEAD, DEAD_CORE, Opt.of("life", 0.6, "grow", 0.5, "fade", 0.6));
            RuneKit.streak(level, V.up(gate.g, 0.2), V.up(gate.g, gate.H * 1.3), DEAD_CORE, 0.6, 0.5, 0.95, 0);
            RuneGlacier.shards(level, V.up(gate.g, gate.H * 0.5), 90, gate.H * 0.25, gate.H * 0.3, 0.35);
            RuneGlacier.snow(level, V.up(gate.g, gate.H * 0.6), 40, gate.H * 0.3, gate.H * 0.3, 0.06);
            RuneKit.glowCrack(level, hit, gate.H * 0.7, GOLD, GOLD_CORE, Opt.of("life", 1.6, "fade", 0.5, "v", 0.0));
            for (int i = 0; i < 10; i++) {
                double a = Math.PI * 2 * i / 10 + Kit.rand() * 0.3;
                Vec3 from = V.up(gate.g, 1.0 + Kit.rand() * gate.H * 0.6);
                Vec3 d = V.unit(new Vec3(Math.cos(a), 0.2 + Kit.rand() * 0.4, Math.sin(a)));
                RuneKit.rfx2(level, "icicle", from, Opt.of("dir", d, "speed", 9.0 + Kit.rand() * 5, "size", 0.5 + Kit.rand() * 0.3, "life", 0.5, "fade", 0.3), DEAD,
                        DEAD_CORE);
            }
            SkillFx.play(level, "item.trident.thunder", hit, 0.6, 1.6);
            SkillFx.play(level, "block.anvil.land", hit, 0.45, 1.2);
            SkillFx.play(level, "block.amethyst_block.break", hit, 0.6, 1.2);
            SkillFx.play(level, "block.glass.break", hit, 0.5, 1.2);
        });
        // 창은 문과 함께 가라앉음 (문은 crush + 30 에 SINK 틱)
        fx.on(fx.age() + 24, () -> p.move(V.up(endMid, -(gate.H + 1.5)), SINK));
        fx.on(fx.age() + 24 + SINK + 1, p::remove);
    }
}
