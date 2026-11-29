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
 * (rules_more.json — 망자의 손 2.5 × 8 + 영혼의 폭풍 14, 재사용 36초 · 신급 예산 × 1.125), 돌파는 rune_break.json (3 · 6돌 + 6돌 쌍둥이 문 — finale, 총 피해는 그대로).
 * 3D 물체 = tools/vfx_hel.py (문 틀 · 문짝 둘 · 문 안 · 망자의 손 · 움켜쥔 손), 2D = 묶음 el_hel (tools/jobvfx/helheim.py — 하늘의 두 눈 · 땅 마법진 · 혼 · 가로 회오리
 * 옆모습 · 소용돌이 고리 · 비명 지르는 넋 + 공용 그림). 보는 사람의 왼쪽 = 헬의 오른쪽 = 죽은 쪽 (얼음빛), 오른쪽 = 산 쪽 (보랏빛).
 * 2026-11-29 도감 메모 (사용자 "파도랑 창 없애고 망자들이 밖으로 엄청 많이 나가면서 폭딜을 넣는거로 하자"): 끝의 굘 강 물결 (3D 파도) · 6돌 망자의 창을 빼고 망자의 쇄도
 * (3D 망자 떼) 로 → 같은 날 판 3 (사용자 "저런 느낌말고 영혼의 폭풍이 불어서 쟤네를 공격하는 거임 예시로 옛날 사신 1차 궁 같은 느낌" · "3d로 하지 말고 2d 느낌으로"):
 * 3D 망자를 빼고 2D 영혼의 폭풍 (혼의 회오리 · 넋 · 혼불 — 사신 게이트 오브 언더월드의 혼 터짐처럼 도트 2D) → 판 4 (사용자 "문에서 부터 나오는 회오리로 하고 싶음
 * 세로로 서있는게 아니라 가로로"): 세운 회오리 대신 문 구멍에서 시전자 쪽으로 뻗는 가로 회오리. 피해 · 틱 · 유틸은 그대로.
 * <ol>
 *   <li>쓸 때 (0 ~ 6): 조준한 곳 (range 칸) 에 헬헤임의 땅 마법진 (반은 얼음빛 · 반은 보랏빛 — 반지름 radius) 이 퍼지고, 그 뒤 하늘에 헬의 두 눈 (왼쪽 얼음빛 ·
 *       오른쪽 보랏빛) 이 뜸 · 종소리</li>
 *   <li>문이 솟음 (2 ~ 17): 조준한 곳에서 시전자 반대쪽으로 반지름 × 0.55 뒤 땅에서 헬헤임의 문 (높이 5.5 ~ 8.5칸 — 카메라에서 멀수록 큼) 이 갈라진 땅 · 뼈 가루 ·
 *       얼음 조각과 함께 솟음. 문짝은 닫힘</li>
 *   <li>문이 열림 (18 ~ 26): 문짝 둘이 안쪽 (헬헤임 쪽) 으로 열리고 문 안의 헬헤임 (검보랏빛 소용돌이 · 저편 얼음빛) 이 드러남 · 찬 안개가 문지방에서 흘러나옴</li>
 *   <li>망자의 손 (charge 틱부터 gap 틱마다 hits 번): 범위 안 적마다 발밑이 갈라지며 망자의 손 둘 (보스는 큰 손 셋) 이 솟아 (PRE 틱) 움켜쥠 → 위력 × mult (보스 ×
 *       bossUtilMult) · 묶음 (구속 XI — 다음 손까지) · 문 앞 (문지방 앞 1.7칸 — 옆으로는 조금씩 남김) 으로 끌려감 (끌 수 있는 몹만 — 보스 · 플레이어 · 허수아비는 끌지
 *       않음), 움켜쥔 손은 몸을 따라옴 · 다음 손이 솟으면 앞 손은 가라앉음. 붙잡힌 적에서 혼이 빠져나와 문으로 빨려 들어감, 빈 자리에도 손이 솟았다 가라앉음</li>
 *   <li>영혼의 폭풍 (판 5 — 문짝이 열리기 시작하고 3틱 뒤부터 crush 까지): 문 구멍 가운데에서 2D 가로 회오리가 문이 보는 쪽 (시전자 쪽 정면) 으로 뻗어 나옴 (입구가
 *       좁고 바깥으로 넓어지는 긴 깔때기 — 끝 반지름 문 × 0.34 · 길이 문 × 1.4, 문지방 앞 적들을 지나 · 1인칭 눈 4.5칸 앞까지) · 처음엔 0.75배로 뻗어 나와 손이 붙잡는
 *       동안 자람 (0.9배까지) · 옆모습 깔때기 두 겹 (축 둘레로 카메라를 봄 — 축 끝에서 보는 1인칭에서는 옅어짐) · 소용돌이 고리가 문에서 나와 커지며 흘러옴 (1인칭 = 문에서
 *       밀려오는 소용돌이 굴 · 옆에서 보면 옅어짐) · 혼불이 2틱마다 하나씩 나선을 그리며 바깥으로 → 마지막 손 무렵 (crush 앞 STORM_LEAD 틱 — 1초) 두 눈이 노려보고 문짝이 활짝
 *       젖혀지며 회오리가 다 자람 · 혼불 (범위 × 3.2) 이 몰아쳐 나옴 · 비명 지르는 넋 다섯이 문에서 나와 회오리를 돌다 붙잡힌 적에게 세 번 덮쳐 번쩍 → crush 3틱 앞 회오리가
 *       조여 들고 crush 틱에 터짐 (붙잡힌 적들 자리에서 큰 소용돌이 고리가 확 퍼짐 · 혼불이 축에서 사방으로 · 넋이 찢겨 흩어짐 · 충격 고리 · 큰 번쩍) — 범위 안 모든 적
 *       위력 × crush (보스 ×) · 타격 반응 (회오리가 부는 쪽 — 시전자 쪽으로 밀쳐냄 · 띄움 0.35), 망자의 손이 가라앉음. 시전자 카메라에 가까우면 고리 · 넋 · 혼불이 작아짐.
 *       보스를 겨눴으면 회오리가 몸 너비를 감쌀 굵기로 몸 앞까지 뻗음</li>
 *   <li>끝: 폭풍이 터진 뒤 문짝이 쾅 닫히고 문이 땅으로 가라앉음 · 두 눈이 감김</li>
 *   <li>6돌 쌍둥이 문 (finale — 2026-11-29 사용자 룬 도감 표시 "6돌 특수효과로 문 한개 더 소환해서 양쪽에서 끌어가면서 딜 주는걸로 대신 추가된 문은 기존 문보다 약하게
 *       떄림" · 물음 답 "좌우로 마주 봄" · "총합 그대로 나눔"): 조준한 곳 (보스를 겨눴으면 그 몸) 양옆에 문 둘이 마주 보고 솟음 (기존 문 = 시전자 왼쪽 · 맞은편 문 =
 *       오른쪽, TWIN_SIZE 배 크기). 망자의 손이 두 문에서 번갈아 (기존 문 = 0 · 2 · 4 … 번째) 적을 붙잡아 가운데로 끌어감 — 맞은편 문의 손 하나 = 기존 문의 손 × twin
 *       (Runes.twinMults — 손 합은 mult × hits 그대로), 혼은 그 차례 문으로 빨려 들어가고 문에서 적으로 혼 줄기. 두 문에서 회오리가 가운데로 뻗어 붙잡힌 적들 자리에서
 *       부딪쳐 터짐 (큰 한 방은 하나 — crush 그대로) · 혼불 1.8배 · 넋 여덟 (기존 문 다섯 · 맞은편 셋) · 하늘빛이 차가운 남빛 (rpg:ult_helstorm). 예전 6돌 영혼의 대폭풍
 *       (곁 회오리 둘) 은 뺌</li>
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
    /** 하늘빛: 헬헤임의 짙은 보랏빛 밤 · 6돌 영혼의 대폭풍 동안 차가운 남빛 (rules_more ULT_FOGS_MORE) */
    static final String SKY_FOG = "rpg:ult_helheim";
    static final String STORM_FOG = "rpg:ult_helstorm";
    /** 3D 물체 (tools/vfx_hel.py) */
    static final String GATE = "rpg:vfx/hel_gate";
    static final String DOOR_L = "rpg:vfx/hel_door_l";
    static final String DOOR_R = "rpg:vfx/hel_door_r";
    static final String PORTAL = "rpg:vfx/hel_portal";
    static final String HAND = "rpg:vfx/dead_hand";
    static final String HAND_GRIP = "rpg:vfx/dead_hand_grip";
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
    /**
     * 영혼의 폭풍: crush 앞 몇 틱부터 (문에서 혼이 불어 나옴 — 마지막 손 앞 · 판 2 CI 46212048896: 12틱이면 회오리가 솟자마자 터져 0.3초밖에 안 보였음) ·
     * 회오리가 다 솟는 틱 수 · crush 뒤 문짝이 닫히는 틱
     */
    static final int STORM_LEAD = 20;
    static final int STORM_GROW = 6;
    static final int CLOSE_AFTER = 6;
    /** 2D 그림판 (묶음 el_hel) */
    static final String EYE_DEAD = "el_hel_eyed";
    static final String EYE_LIVE = "el_hel_eyel";
    static final String SIGIL = "el_hel_sigil";
    static final String SOUL = "el_hel_soul";
    static final String FLASH = "el_hel_flash";
    /**
     * 영혼의 폭풍 (2026-11-29 판 4 — 사용자 "문에서 부터 나오는 회오리로 하고 싶음 세로로 서있는게 아니라 가로로"): 가로 회오리의 옆모습 깔때기 (축 둘레로 카메라를 봄 ·
     * 되풀이) · 축을 따라 본 소용돌이 고리 (문에서 흘러나옴 · 되풀이) · 비명 지르는 넋. 판 3 의 세운 회오리 · 밑동 땅 회오리는 뺌
     */
    static final String VORTEX = "el_hel_vortex";
    static final String WHIRL = "el_hel_whirl";
    static final String WAIL = "el_hel_wail";
    /** 문: 솟기 시작 · 다 솟음 · 문짝이 열리는 틱 수 (charge 안에 다 열림) · 문이 닫히는 틱 수 (폭풍이 터진 뒤 — 쾅) · 가라앉는 틱 수 */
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
    /**
     * 2026-11-29 6돌 쌍둥이 문: 맞은편 문 크기 (기존 문 × — 약한 문) · 문이 가운데에서 떨어진 거리 (반지름 × 0.6 을 이 안으로 — 보스면 몸 너비의 반 + 2.4칸 넘게)
     */
    static final double TWIN_SIZE = 0.85;
    static final double TWIN_GAP_MIN = 4.6;
    static final double TWIN_GAP_MAX = 6.0;

    /** 2026-11-29 문 하나 (6돌 쌍둥이 문이면 둘): 문 · 그 연출 · 정면 (문지방 앞 · 회오리가 뻗는 쪽) · 옆 (문 너비 쪽) · 문지방 앞 · 기존 문인지 */
    static final class Door {
        final Gate gate;
        final Vfx.Fx fx;
        final Vec3 face;
        final Vec3 lat;
        final Vec3 sill;
        final boolean main;

        Door(Gate gate, Vfx.Fx fx, Vec3 face, Vec3 lat, Vec3 sill, boolean main) {
            this.gate = gate;
            this.fx = fx;
            this.face = face;
            this.lat = lat;
            this.sill = sill;
            this.main = main;
        }

        Vec3 portal() {
            return gatePoint(gate.g, gate.q, gate.s, PORTAL_MID);
        }
    }

    /** 시전 하나 (시험 · 사진첩): 끌려간 적 · 띄운 손 수 · 문 자리 · 문지방 앞 (끌려가는 곳) · 쓴 틱 */
    static final class Cast {
        final Set<UUID> dragged = new HashSet<>();
        final Map<UUID, Hold> holds = new HashMap<>();
        int hands;
        Vec3 gate;
        Vec3 sill;
        Vec3 aim;
        /** 2026-11-29 6돌 쌍둥이 문: 끌려가는 가운데 (두 문 사이) — 없으면 문지방 앞 · 가운데를 보는 쪽 (두 문을 잇는 줄에 수직 — 그 쪽으로 남긴 몫만큼 앞뒤로) */
        Vec3 meet;
        Vec3 meetF;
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
        // 2026-11-29 6돌 쌍둥이 문 (twin): 망자의 손이 두 문에서 번갈아 — 손 하나의 배율 {기존 문, 맞은편 문} (합 = mult × hits 그대로)
        double[] tw = Runes.twinMults(k);
        boolean twin = tw[1] > 0;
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
        Vec3 g = onGround(level, V.add(c, f, back), c.y);
        // 6돌 쌍둥이 문: 가운데 (보스를 겨눴으면 그 몸) 양옆에 마주 봄 — 기존 문 = 보는 사람 왼쪽 · 맞은편 문 = 오른쪽, 문지방 앞이 가운데 쪽 (사용자 물음 답 "좌우로 마주
        // 봄"). 양옆은 시전자 카메라 (영상이면 영상 카메라 — CI 46231166149: 시전자 기준이면 옆에서 찍는 영상 카메라 앞에 기존 문이 서서 화면 반을 가렸음) 에서 가운데를 보는
        // 쪽 (tf) 의 왼쪽 · 오른쪽 (tr)
        Vec3 meet = null;
        double gapD = 0;
        Vec3 tf = f;
        Vec3 tr = right;
        if (twin) {
            meet = big != null ? new Vec3(big.getX(), c.y, big.getZ()) : c;
            Vec3 cam = mmorpg.fabric.vfx.PBridge.eyeOf(sp);
            tf = V.hdist(meet, cam) < 1.5 ? f : V.flat(V.sub(meet, cam));
            tr = V.rightOf(tf);
            gapD = Math.max(TWIN_GAP_MIN, Math.min(TWIN_GAP_MAX, R * 0.6));
            if (big != null) gapD = Math.max(gapD, big.getBbWidth() * 0.5 + 2.4);
            g = onGround(level, V.add(meet, tr, -gapD), c.y);
        }
        double H0 = Math.max(5.5, Math.min(8.5, RuneKit.camDist(sp, V.up(g, 3)) * 0.62));
        double H = big != null ? Math.max(H0, Math.min(11.0, big.getBbHeight() * 1.15)) : H0;
        Vec3 face = twin ? tr : V.scale(f, -1);
        Vec3 sill = V.add(g, face, 1.7);
        RuneLimited.Tally tally = new RuneLimited.Tally();
        Cast cast = new Cast();
        cast.gate = g;
        cast.sill = sill;
        cast.aim = c;
        cast.meet = meet;
        cast.meetF = tf;
        LAST.put(sp.getUUID(), cast);
        double skyK = skyTicksOf(sp);
        RuneKit.ultSkyFor(sp, level, c, FN, (int) Math.round((crushAt + 34) / skyK), SKY_FOG);
        // 영혼의 폭풍 (stormAt 부터) → crush 틱에 터진 뒤 문짝이 닫히고 (closeDoorAt · 쾅) 가라앉음 (sinkAt)
        int stormAt = crushAt - STORM_LEAD;
        int closeDoorAt = crushAt + CLOSE_AFTER;
        int sinkAt = closeDoorAt + CLOSE_TICKS + 3;
        int end = sinkAt + SINK + 2;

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
        // CI 46161330037), 다른 사람 · 3인칭 (영상 카메라 포함) = 문 위 (판 1 자리 — 옆에서 보면 양옆 눈 하나가 화면 밖으로 나감, CI 46163325239).
        // 6돌 쌍둥이 문은 두 문 사이 (가운데) 위
        Vec3 eyeAt = twin ? meet : g;
        boolean selfAbove = mmorpg.fabric.vfx.PBridge.thirdPersonOf(sp);
        int closeAt = closeDoorAt + 2;
        Vec3 aboveMid = RuneKit.skyPoint(sp, eyeAt, 3.5, 20, H + 1.6, H + 5.5);
        List<Eyes> eyePairs = new ArrayList<>();
        eyePairs.add(new Eyes(level, aboveMid, right, 2.9 + H * 0.06, 2.0 + H * 0.06, end + 4, selfAbove ? null : p -> p != sp));
        if (!selfAbove) {
            Vec3 eye0 = sp.getEyePosition();
            double toGate = Math.hypot(eyeAt.x - eye0.x, eyeAt.z - eye0.z);
            Vec3 ef = toGate > 1.5 ? V.flat(V.sub(eyeAt, eye0)) : f;
            double eh = toGate + 6.0;
            double fh = Math.max(2.2, eh * 0.16);
            double fgap = Math.max(H * 0.5 + fh * 0.9, eh * Math.tan(Math.toRadians(21)));
            Vec3 flankMid = new Vec3(eye0.x + ef.x * eh, Math.max(eyeAt.y + H * 0.8, eye0.y + Math.tan(Math.toRadians(17)) * eh), eye0.z + ef.z * eh);
            eyePairs.add(new Eyes(level, flankMid, V.rightOf(ef), fgap, fh, end + 4, p -> p == sp));
        }
        for (Eyes e : eyePairs) e.animate(crushAt, closeAt);
        SkillFx.play(level, "entity.elder_guardian.curse", aboveMid, 0.6, 0.9);
        RuneKit.later(2, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            for (Eyes e : eyePairs) e.flash(0.75);
        });

        // ---- 문이 솟음 (땅이 갈라지며 · 뼈 가루 · 얼음 조각) — 6돌 쌍둥이 문은 둘 (맞은편 문은 TWIN_SIZE 배)
        List<Door> doors = new ArrayList<>();
        doors.add(door(level, g, face, twin ? tf : right, H, end, true));
        if (twin) doors.add(door(level, onGround(level, V.add(meet, tr, gapD), c.y), V.scale(tr, -1), tf, H * TWIN_SIZE, end, false));
        for (Door d : doors) {
            d.gate.spawn(-(d.gate.H + 0.8));
            d.fx.on(RISE_FROM, () -> d.gate.to(0, 0, RISE_TO - RISE_FROM));
            RuneKit.glowCrack(level, d.gate.g, d.gate.H * 0.55, VIOLET, DEAD_CORE, Opt.of("life", (RISE_TO + 10) / 20.0, "fade", 0.5, "v", 1.0));
            SkillFx.play(level, "block.respawn_anchor.charge", d.gate.g, 0.5, 1.2);
            SkillFx.play(level, "entity.warden.emerge", d.gate.g, 0.8, 1.0);
        }
        Kit.ticks(t -> {
            if (!RuneKit.sameLife(sp, life) || t > RISE_TO - RISE_FROM) return false;
            for (Door d : doors) {
                if (t % 2 == 0) {
                    Vec3 base = V.add(d.gate.g, d.lat, (Kit.rand() - 0.5) * d.gate.H * 0.8);
                    RuneGlacier.shards(level, V.up(base, 0.2), 6, 0.5, 0.3, 0.12);
                    SkillFx.fx(level, "rpg:dust", V.up(base, 0.4), Opt.of("size", 1.4, "life", 0.7, "color", MIST, "alpha", 0.55));
                }
                if (t % 5 == 0) {
                    SkillFx.play(level, "block.deepslate.break", d.gate.g, 0.5 + t * 0.01, 1.2);
                    SkillFx.play(level, "block.bone_block.break", d.gate.g, 0.6, 1.0);
                }
            }
            return true;
        });

        // ---- 문이 열림 (안쪽으로) · 찬 안개 · 문 안의 빛
        int openAt = charge - OPEN_TICKS - 1;
        double mistReach = twin ? gapD * 0.85 : R * 0.8;
        for (Door d : doors) {
            d.fx.on(openAt, () -> d.gate.to(0, OPEN_DEG, OPEN_TICKS));
            RuneKit.later(openAt, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                SkillFx.play(level, "block.iron_door.open", d.gate.g, 0.5, 1.6);
                SkillFx.play(level, "entity.warden.sonic_charge", d.gate.g, 0.55, 1.0);
                SkillFx.play(level, "block.portal.trigger", d.gate.g, 1.4, 0.35);
            });
            RuneKit.later(charge - 2, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                Vec3 mid = d.portal();
                RuneKit.skyFlare(level, mid, d.gate.H * 0.38, DEAD, DEAD_CORE, Opt.of("life", 0.5, "grow", 0.4, "fade", 0.6));
                RuneKit.novaRing(level, V.up(d.sill, 0.1), 1.0, 3.0, DEAD, DEAD_CORE, Opt.of("life", 0.5));
                for (int i = 0; i < 7; i++) {
                    Vec3 from = V.add(V.up(d.gate.g, 0.4), d.lat, (i - 3) * d.gate.H * 0.07);
                    Vec3 to = V.add(V.add(from, d.face, mistReach), d.lat, (i - 3) * 0.5);
                    RuneKit.flyStreak(level, from, V.up(to, 0.2), 14, MIST, FROST, 0.9, 0.35);
                }
            });
            // 문이 열려 있는 동안: 문지방에서 찬 안개 · 문 안의 혼 반짝임 (4틱마다)
            RuneKit.later(charge, () -> Kit.ticks(t -> {
                if (!RuneKit.sameLife(sp, life) || t >= stormAt - 1 - charge) return false;
                if (t % 4 != 0) return true;
                Vec3 p = V.add(V.add(d.sill, d.lat, (Kit.rand() - 0.5) * d.gate.H * 0.5), d.face, Kit.rand() * 1.5);
                if (RuneKit.camDist(sp, p) > 3) SkillFx.fx(level, "rpg:dust", V.up(p, 0.3), Opt.of("size", 1.6, "life", 0.9, "color", MIST, "alpha", 0.45));
                RuneGlacier.snow(level, V.up(p, 0.6), 2, 0.4, 0.2, 0.01);
                if (t % 8 == 0) {
                    Vec3 mid = d.portal();
                    RuneKit.skyFlare(level, V.add(mid, d.lat, (Kit.rand() - 0.5) * d.gate.H * 0.3), 0.7, DEAD, DEAD_CORE, Opt.of("life", 0.35, "grow", 0.3, "fade", 0.6));
                }
                return true;
            }));
        }

        // ---- 망자의 손 (gap 틱마다 hits 번 — 6돌 쌍둥이 문은 두 문에서 번갈아: 기존 문 = 0 · 2 · 4 … 번째, 맞은편 문의 손 = 기존 문 × twin)
        Vfx.Fx hfx = Vfx.at(level, c, end + 4);
        final Vec3 tfF = tf;
        final Vec3 trF = tr;
        for (int i = 0; i < hits; i++) {
            final int at = charge + i * gap;
            final int wave = i;
            final int left = hits - i;
            final Door hd = doors.get(twin ? i % 2 : 0);
            final double wm = twin ? tw[i % 2] : k.num("mult");
            Map<UUID, List<Vfx.Prop>> risen = new HashMap<>();
            RuneKit.later(at - PRE, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                int drawn = 0;
                for (LivingEntity e : Kit.around(sp, c, R, 4)) {
                    if (drawn++ >= HAND_TARGETS) break;
                    risen.put(e.getUUID(), raise(sp, level, hfx, e, tfF, trF, wave, cast)); // 쌍둥이 문은 손이 두 문 쪽 (tr) 에서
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
                Vec3 portal = hd.portal();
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
                    soul(sp, level, RuneLimited.body(e), portal, 12 + (int) (Kit.rand() * 4));
                    // 6돌 쌍둥이 문: 이 차례 문에서 붙잡힌 적으로 혼 줄기 (어느 쪽 문이 끄는지 — 기존 문 얼음빛 · 맞은편 문 보랏빛)
                    if (twin) RuneKit.streak(level, portal, RuneLimited.body(e), hd.main ? DEAD : LIVE, 0.14, 0.35, 0.55, 0);
                }
                for (int j = 0; j < 2; j++) {
                    Vec3 p = RuneGlacier.anywhere(c, R * 0.85, c.y);
                    if (RuneKit.camDist(sp, p) > 3) soul(sp, level, V.up(p, 0.4), portal, 16 + (int) (Kit.rand() * 5));
                }
                if (twin) RuneKit.skyFlare(level, portal, hd.gate.H * 0.26, hd.main ? DEAD : LIVE, hd.main ? DEAD_CORE : LIVE_CORE, Opt.of("life", 0.35, "grow", 0.3, "fade", 0.6));
                for (Vfx.Sprite t : sigil) t.frame(1);
                ground.on(ground.age() + 3, () -> {
                    for (Vfx.Sprite t : sigil) t.frame(0);
                });
                Vec3 mid = c;
                SkillFx.play(level, "block.soul_sand.break", mid, 0.55, 1.4);
                SkillFx.play(level, "entity.skeleton.ambient", mid, 0.45 + Kit.rand() * 0.1, 0.9);
                if (wave % 2 == 0) SkillFx.play(level, "entity.drowned.ambient", mid, 0.5, 0.8);
                SkillFx.play(level, "block.chain.place", twin ? hd.gate.g : mid, 0.6, 0.8);
            });
            RuneKit.later(at + STRIKE, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                for (LivingEntity e : Kit.around(sp, c, R, 4)) {
                    boolean boss = mmorpg.fabric.boss.Bosses.isBossEntity(e);
                    RuneLimited.hit(sp, life, e, P, wm * (boss ? bossMult : 1), DamageNumbers.Style.HAND, tally, x -> grabbed(sp, level, x, cast, f, right, c, left, gap, boss));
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

        // ---- 영혼의 폭풍 (사용자 "영혼의 폭풍이 불어서 쟤네를 공격하는 거임 · 옛날 사신 1차 궁 같은 느낌" · "3d로 하지 말고 2d 느낌으로" · 판 4 "문에서 부터 나오는
        // 회오리로 하고 싶음 세로로 서있는게 아니라 가로로" · 판 5 "저거 회오리 처음부터 나오게하고 위치가 이상함 문이 정면을 보면 똑같이 정면을 보게 해줘"): 문짝이 열리기
        // 시작하면 문 구멍 가운데에서 2D 가로 회오리가 문이 보는 쪽 (시전자 쪽 정면) 으로 뻗어 나와 손이 붙잡는 동안 자람 → 마지막 손 무렵 두 눈이 노려보고 문짝이 활짝
        // 젖혀지며 회오리가 다 자라고 넋이 덮침 → crush 틱에 폭풍이 터지며 큰 한 방. 6돌 쌍둥이 문은 두 문에서 회오리가 가운데로 뻗어 붙잡힌 적들 자리에서 부딪쳐 터짐
        RuneKit.later(stormAt - 1, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            SkillFx.play(level, "entity.elder_guardian.curse", aboveMid, 0.5, 1.0);
            for (Door d : doors) SkillFx.play(level, "block.iron_door.open", d.gate.g, 0.5, 0.7);
            for (Eyes e : eyePairs) e.flash(0.9);
        });
        for (Door d : doors) d.fx.on(stormAt - 1, () -> d.gate.to(0, OPEN_DEG + 14, 2));
        Storm[] stormRef = new Storm[doors.size()];
        final LivingEntity bigF = big;
        final Vec3 meetF = meet;
        int vortexAt = openAt + VORTEX_DELAY;
        for (int di = 0; di < doors.size(); di++) {
            final int dd = di;
            final Door d = doors.get(di);
            Vfx.Fx sfx = Vfx.at(level, d.sill, crushAt + 24);
            RuneKit.later(vortexAt, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                stormRef[dd] = storm(sp, level, sfx, d.gate, d.sill, d.face, c, R, fin, life, cast, crushAt - vortexAt, STORM_LEAD, bigF, meetF);
            });
        }
        RuneKit.later(stormAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            for (int di = 0; di < doors.size(); di++) {
                Door d = doors.get(di);
                // 혼불 몫 · 넋 수: 한 문이면 6돌 1.8배 · 여덟, 쌍둥이 문은 기존 문 1.1 · 다섯 + 맞은편 문 0.7 · 셋 (합 1.8 · 여덟)
                double soulK = twin ? (d.main ? 1.1 : 0.7) : fin ? 1.8 : 1.0;
                int wailN = twin ? (d.main ? 5 : 3) : fin ? 8 : 5;
                stormSurge(sp, level, stormRef[di], d.gate, d.sill, c, R, life, skyK, cast, soulK, wailN, fin && !twin, fin && d.main);
            }
        });
        RuneKit.later(crushAt - 3, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            for (Storm st : stormRef) stormSqueeze(st);
        });
        RuneKit.later(crushAt, () -> {
            if (!RuneKit.sameLife(sp, life)) return;
            RuneKit.later(1, () -> RuneKit.ultFlashFor(sp, level, c, FN, "flash", Opt.of("time", new double[] {0.03, 0.0, 0.3})));
            for (int di = 0; di < doors.size(); di++) {
                Door d = doors.get(di);
                stormBurst(sp, level, stormRef[di], twin ? meetF : d.sill, f, !d.main);
            }
            for (LivingEntity e : Kit.around(sp, c, R, 5)) {
                boolean boss = mmorpg.fabric.boss.Bosses.isBossEntity(e);
                RuneLimited.hit(sp, life, e, P, k.num("crush") * (boss ? bossMult : 1), DamageNumbers.Style.SOULSTORM, tally, x -> {
                    if (!boss) RuneKit.knock(x, V.scale(f, -1), 0.35, k.numOr("lift", 0.35));
                    Vec3 body = RuneLimited.body(x);
                    SkillFx.fx(level, "rpg:arrow_spark", body, Opt.of("dir", V.UP, "speed", 4.0, "size", 0.45, "grow", 1.0, "life", 0.5, "color", DEAD_CORE, "alpha", 1.0));
                    SkillFx.fx(level, "rpg:arrow_spark", body, Opt.of("dir", V.unit(V.add(V.scale(f, -1), V.UP, 0.4)), "speed", 5.0, "size", 0.35, "grow", 0.8, "life", 0.45,
                            "color", LIVE_CORE, "alpha", 1.0));
                });
            }
            // 망자의 손이 놓고 가라앉음
            for (Hold h : cast.holds.values()) {
                for (Vfx.Prop p : h.grips) sinkProp(hfx, p);
                h.grips.clear();
            }
        });
        RuneLimited.saveTally(sp, FN, tally, crushAt + 10);

        // ---- 끝: 폭풍이 터진 뒤 문짝이 쾅 닫히고 문이 가라앉음
        for (Door d : doors) {
            d.fx.on(closeDoorAt, () -> d.gate.to(0, 0, CLOSE_TICKS));
            RuneKit.later(closeDoorAt + CLOSE_TICKS, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                SkillFx.play(level, "entity.zombie.attack_iron_door", d.gate.g, 0.5, 1.4);
                SkillFx.play(level, "block.iron_door.close", d.gate.g, 0.45, 1.4);
                SkillFx.play(level, "block.anvil.land", d.gate.g, 0.45, 0.9);
                SkillFx.fx(level, "rpg:dust", V.up(d.sill, 0.3), Opt.of("size", 2.6, "life", 0.8, "color", MIST, "alpha", 0.7));
                RuneKit.novaRing(level, V.up(d.gate.g, 0.1), d.gate.H * 0.15, 3.0, GOLD, GOLD_CORE, Opt.of("life", 0.4));
            });
            d.fx.on(sinkAt, () -> d.gate.to(-(d.gate.H + 1.0), 0, SINK));
            RuneKit.later(sinkAt, () -> {
                SkillFx.play(level, "block.deepslate.break", d.gate.g, 0.45, 1.2);
                SkillFx.play(level, "block.bone_block.break", d.gate.g, 0.5, 1.0);
                for (int i = 0; i < 6; i++) {
                    Vec3 base = V.add(d.gate.g, d.lat, (i - 2.5) * d.gate.H * 0.14);
                    SkillFx.fx(level, "rpg:dust", V.up(base, 0.4), Opt.of("size", 1.6, "life", 0.9, "color", MIST, "alpha", 0.55));
                }
            });
            d.fx.on(sinkAt + SINK + 1, d.gate::remove);
        }
        return true;
    }

    /** 땅 위 자리 (p 의 땅 높이 — refY 에서 3칸 넘게 다르면 refY) */
    static Vec3 onGround(ServerLevel level, Vec3 p, double refY) {
        double gy = groundY(level, p.x, p.z, refY);
        return new Vec3(p.x, Math.abs(gy - refY) > 3 ? refY : gy, p.z);
    }

    /** 2026-11-29 문 하나를 만듦 (땅 g · 정면 face · 옆 lat · 높이 H — 연출은 end + 6 틱): 아직 띄우지 않음 (spawn 은 부르는 쪽) */
    static Door door(ServerLevel level, Vec3 g, Vec3 face, Vec3 lat, double H, int end, boolean main) {
        Vfx.Fx gfx = Vfx.at(level, g, end + 6);
        double s = H / (GATE_PX / 16.0);
        Gate gate = new Gate(gfx, g, RuneProps.facing(face, V.UP), s, H);
        return new Door(gate, gfx, face, lat, V.add(g, face, 1.7), main);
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
     * 보스가 아니면 묶음 (구속 XI — 다음 손까지 · 마지막 손은 문이 닫힐 때까지). 몸에서 얼음빛 혼 조각. 6돌 쌍둥이 문은 두 문 사이 가운데 (cast.meet — 앞뒤로 남긴 몫) 로
     */
    static void grabbed(ServerPlayer sp, ServerLevel level, LivingEntity x, Cast cast, Vec3 f, Vec3 right, Vec3 c, int left, int gap, boolean boss) {
        if (x.isRemoved() || !x.isAlive()) return;
        SkillFx.fx(level, "rpg:arrow_spark", RuneLimited.body(x), Opt.of("dir", V.UP, "speed", 3.0, "size", 0.3, "grow", 0.8, "life", 0.4, "color", DEAD_CORE, "alpha", 1.0));
        if (boss) return;
        RuneKit.effect(x, "slowness", gap + 6, 10);
        if (!RuneGravity.gravityMovable(x) || Kit.hasFamily(x, "rpg_dummy")) return;
        Vec3 from = x.position();
        Vec3 hold;
        if (cast.meet != null) {
            Vec3 mf = cast.meetF != null ? cast.meetF : f;
            double al = Math.max(-2.2, Math.min(2.2, V.dot(V.sub(from, cast.meet), mf))) * 0.6;
            hold = V.add(cast.meet, mf, al);
        } else {
            double lat = Math.max(-2.2, Math.min(2.2, V.dot(V.sub(from, c), right))) * 0.6;
            hold = V.add(cast.sill, right, lat);
        }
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

    // ------------------------------------------------------------ 영혼의 폭풍 (2026-11-29 판 4 — 2D 가로 회오리)

    /**
     * 가로 회오리 옆모습 그림 (tools/jobvfx/helheim.py vortex_frame — 448 × 256) 의 모양 (그림 단위 — 너비의 반 = 1): 그림 높이 · 깔때기 입구가 그림 가운데에서 문 쪽으로
     * 떨어진 몫 · 깔때기 길이 · 반지름 (입구 VX_R0 + VX_R1 × 몫^VX_POW — 끝 0.52)
     */
    static final double VX_H = 1.143;
    static final double VX_MOUTH = 0.96;
    static final double VX_LEN = 1.9;
    static final double VX_R0 = 0.21;
    static final double VX_R1 = 0.31;
    static final double VX_POW = 0.9;
    /** 소용돌이 고리 (whirl_frame): 문에서 몇 틱마다 하나 · 끝까지 흘러가는 틱 · 팔이 닿는 그림 반지름 몫 · 카메라에서 이 거리 몫보다 크게 그리지 않음 (1인칭 화면을 덮지 않게) */
    static final int RING_EVERY = 2;
    static final int RING_T = 11;
    static final double RING_FILL = 0.9;
    static final double NEAR_R = 0.42;
    /**
     * 판 5 (사용자 "저거 회오리 처음부터 나오게하고 위치가 이상함 문이 정면을 보면 똑같이 정면을 보게 해줘"): 회오리 축 = 문이 보는 쪽 그대로 (판 4 의 시전자 오른쪽 34° ·
     * 보스 12° 틀기를 뺌 — 문에서 비스듬히 빠져 나가 문 옆에서 나오는 것처럼 보였음) · 입구 = 문 구멍 가운데 (판 4 의 문 키 × 0.075 내리기도 뺌). 문짝이 열리기 시작하고
     * VORTEX_DELAY 틱 뒤 회오리가 나와 (BUILD0 크기) 손이 붙잡는 동안 BUILD1 까지 자라고, 마지막 손 무렵 (crush 앞 STORM_LEAD 틱) 다 자람 (1). 판 5 첫 영상
     * (CI 46224045926): 0.5 → 0.85 배는 문지방 앞에 붙잡힌 적들에 가려 손이 붙잡는 동안 거의 안 보였음 → 0.75 → 0.9 배 · 고리를 짙게
     */
    static final int VORTEX_DELAY = 3;
    static final double BUILD0 = 0.75;
    static final double BUILD1 = 0.9;
    /** 6돌 곁 회오리 둘 (다 자랄 때 가운데 회오리 양옆으로 BRANCH_DEG 도 — 셋이 문에서 부채꼴): 길이 · 굵기 몫 */
    static final double BRANCH_DEG = 28;
    static final double BRANCH_LEN = 0.72;
    static final double BRANCH_K = 0.6;

    /**
     * 가로 회오리 하나 (가운데 · 6돌 곁 회오리 둘): 입구 m (문 구멍 가운데) · 축 a (수평 — 바깥, 시전자 쪽) · u (축에 수직인 수평 — u × 위 = a: 각이 커지면 a 둘레 양의
     * 쪽 = 시전자에게 반시계, 그림이 도는 쪽) · 길이 (칸) · 그림 단위 하나의 칸 k (끝 반지름 0.74 k) · 그림 가로 배율 · 옆모습 그림 · 그 크기 (그림 높이 — 칸) ·
     * 아직 고리를 내보내는지
     */
    static final class Funnel {
        final Vec3 m;
        final Vec3 a;
        final Vec3 u;
        final double len;
        final double k;
        final double sx;
        Vfx.Sprite body;
        /** 안쪽 겹 (0.8배 · 칸 차례 반 바퀴 어긋남 — 혼 띠가 촘촘해 옆에서 깔때기가 덩어리로 보이게) */
        Vfx.Sprite inner;
        final double size;
        boolean on = true;
        /** 지금 자란 몫 (1 = 다 자람 — 길이 · 굵기 모두, 입구는 문에 붙은 채) · 마지막으로 돌린 방향 · 보이는 몫 (카메라가 거의 그대로면 다시 보내지 않음) */
        double cur = 1;
        Quaternionf lastQ;
        double lastA = -1;

        Funnel(Vec3 m, Vec3 a, double len, double k) {
            this.m = m;
            this.a = a;
            this.u = V.UP.cross(a);
            this.len = len;
            this.k = k;
            this.sx = len / (VX_LEN * k);
            this.size = VX_H * k;
        }

        /** 입구에서 s 칸의 회오리 반지름 (그림 깔때기와 같은 모양) */
        double rad(double s) {
            double q = Math.max(0, Math.min(1, s / len));
            return k * (VX_R0 + VX_R1 * Math.pow(q, VX_POW));
        }

        /** 지금 자란 길이 · 입구에서 s 칸의 지금 반지름 (다 자란 깔때기를 cur 배로 줄인 모양) */
        double lenNow() {
            return len * cur;
        }

        double radNow(double s) {
            double c = Math.max(0.05, cur);
            return c * rad(s / c);
        }

        /** ticks 틱 동안 to 배로 자람 (옆모습 두 겹 — 입구 끝은 문에 붙은 채) */
        void grow(double to, int ticks) {
            cur = to;
            double sz = size * cur;
            if (body != null && !body.gone()) body.to(center(sz), sz, ticks);
            if (inner != null && !inner.gone()) inner.to(center(sz * 0.8), sz * 0.8, ticks);
        }

        Vec3 axis(double s) {
            return V.add(m, a, s);
        }

        /** 입구에서 s 칸 · 각 phi (도) · 축에서 rho 칸 */
        Vec3 at(double s, double phi, double rho) {
            double p = Math.toRadians(phi);
            return V.add(V.add(axis(s), u, Math.cos(p) * rho), V.UP, Math.sin(p) * rho);
        }

        /** 옆모습 그림의 가운데 (크기 sz — 입구 끝이 m 에) */
        Vec3 center(double sz) {
            return V.add(m, a, VX_MOUTH * sz / VX_H * sx);
        }

        /** 고리: 축에 수직으로 서서 앞면이 바깥 (시전자 쪽) */
        Quaternionf ringQ() {
            return Vfx.basis(u, V.UP, a);
        }

        /** 옆모습: 그림 가로 = 축 · 앞면 = 축 둘레로 카메라 쪽 (카메라가 반대쪽이면 그림이 위아래로 뒤집혀 혼이 도는 쪽이 그대로) */
        Quaternionf sideQ(Vec3 cam) {
            Vec3 to = V.sub(cam, center(size));
            Vec3 n = V.sub(to, V.scale(a, V.dot(to, a)));
            n = V.len(n) < 1e-3 ? V.UP : V.unit(n);
            return Vfx.basis(a, n.cross(a), n);
        }

        /** 옆모습의 보이는 몫: 카메라가 축 끝에서 보면 (1인칭 — 시전자는 늘 축 위) 납작한 판이라 0, 옆으로 갈수록 1 */
        double sideAlpha(Vec3 cam) {
            Vec3 to = V.sub(cam, center(size));
            double d = V.len(to);
            if (d < 1e-3) return 0;
            double perp = V.len(V.sub(to, V.scale(a, V.dot(to, a))));
            return Math.max(0, Math.min(1, (perp / d - 0.1) / 0.3));
        }

        /** 고리의 보이는 몫 (축 위 s): 카메라가 축을 따라 보면 1, 옆에서 보면 (고리가 선으로 보임) 0 */
        double ringAlpha(Vec3 cam, double s) {
            Vec3 to = V.sub(cam, axis(s));
            double d = V.len(to);
            if (d < 1e-3) return 1;
            return Math.max(0, Math.min(1, (Math.abs(V.dot(to, a)) / d - 0.15) / 0.35));
        }

        /** 옆모습 겹 둘을 카메라 쪽으로 (보이는 몫 · ticks 틱 보간 — 카메라가 거의 그대로면 (3.6° · 몫 0.04 안) 보내지 않음: 자라는 보간을 끊지 않게) */
        void faceCam(Vec3 cam, int ticks) {
            double al = sideAlpha(cam);
            Quaternionf q = sideQ(cam);
            if (lastQ != null && Math.abs(al - lastA) < 0.04 && Math.abs(lastQ.dot(q)) > 0.9995) return;
            lastQ = q;
            lastA = al;
            if (body != null && !body.gone()) {
                body.alpha(al);
                body.face(q, ticks);
            }
            if (inner != null && !inner.gone()) {
                inner.alpha(al * 0.8);
                inner.face(q, ticks);
            }
        }
    }

    /** 고리 하나: 그림 · 회오리 · 흘러가기 시작한 틱 · 입구에서 s0 → s1 (칸) · 크기 배율 */
    static final class Ring {
        final Vfx.Sprite s;
        final Funnel fu;
        final int from;
        final double s0;
        final double s1;
        final double kk;

        Ring(Vfx.Sprite s, Funnel fu, int from, double s0, double s1, double kk) {
            this.s = s;
            this.fu = fu;
            this.from = from;
            this.s0 = s0;
            this.s1 = s1;
            this.kk = kk;
        }

        double sAt(int age) {
            return s0 + (s1 - s0) * Math.max(0, Math.min(1, (age - from) / (double) RING_T));
        }

        /** 나이 age 의 그림 크기 (칸 — 흘러가며 커지는 중간) */
        double sizeAt(ServerPlayer sp, int age) {
            return 2 * ringR(sp, fu, sAt(age), kk) / RING_FILL;
        }
    }

    /** 폭풍 하나 (조이고 터질 때 씀): 가운데 회오리 · 6돌 곁 회오리 · 고리 · 혼불 · 넋 · 붙잡힌 적들 가운데 (터지는 자리) · 그 축 위 자리 (칸) · 조였는지 */
    static final class Storm {
        final Vfx.Fx fx;
        final ServerPlayer sp;
        final Funnel main;
        /** 회오리 모두 (가운데 + 6돌 곁 회오리 — 다 자랄 때 더함) */
        final List<Funnel> funnels = new ArrayList<>();
        final List<Funnel> branches = new ArrayList<>();
        /** 다 자라는 나이 (마지막 손 무렵 — 두 눈이 노려봄) · 터지는 나이 */
        int surgeAt;
        int crushAt;
        final List<Ring> rings = new ArrayList<>();
        final List<Orbit> souls = new ArrayList<>();
        final List<Orbit> wails = new ArrayList<>();
        Vec3 hitC;
        double hitS;
        boolean squeezed;
        /** 2026-11-29 6돌 쌍둥이 문: 두 회오리가 만나는 가운데 (없으면 null) */
        Vec3 meet;

        Storm(Vfx.Fx fx, ServerPlayer sp, Funnel main) {
            this.fx = fx;
            this.sp = sp;
            this.main = main;
            funnels.add(main);
        }

        /** 축 위 s 에서 도는 반지름 (지금 회오리 반지름 × rk + pad — 조이면 작게, 카메라 가까이에서는 거리 × NEAR_R 까지) */
        double orbitR(Funnel fu, double s, double rk, double pad) {
            double r = fu.radNow(s) * rk * (squeezed ? 0.55 : 1) + pad;
            return Math.min(r, NEAR_R * viewDist(sp, fu.axis(s)) + 0.2);
        }
    }

    /** 회오리를 도는 것 하나 (혼불 · 넋): 그림 · 회오리 · 축 위 자리 (칸) · 각 (도) · 반지름 배율 · 바깥으로 (칸/틱) · 각속도 (도/틱) · 크기 · 넋이 머물 자리 · 도는 중인지 */
    static final class Orbit {
        final Vfx.Sprite s;
        final Funnel fu;
        double at;
        double phi;
        final double rk;
        final double ds;
        final double spin;
        final double size;
        double goal = -1;
        boolean on;

        Orbit(Vfx.Sprite s, Funnel fu, double at, double phi, double rk, double ds, double spin, double size) {
            this.s = s;
            this.fu = fu;
            this.at = at;
            this.phi = phi;
            this.rk = rk;
            this.ds = ds;
            this.spin = spin;
            this.size = size;
        }
    }

    /**
     * 영혼의 폭풍 — 회오리가 나옴 (문짝이 열리기 시작하고 VORTEX_DELAY 틱 뒤 · 사용자 "저거 회오리 처음부터 나오게하고 위치가 이상함 문이 정면을 보면 똑같이 정면을 보게
     * 해줘"): 문 구멍 가운데에서 2D 가로 회오리가 문이 보는 쪽 (시전자 쪽 정면) 으로 뻗어 나옴 — 입구 반지름 = 끝의 0.4 · 끝 반지름 = 문 × 0.34 (6돌 × 1.15) · 길이 =
     * 문 × 1.4 (6돌 × 1.1 — 문지방 앞 적들을 지나 · 1인칭 눈에서 4.5칸 앞까지). 처음엔 BUILD0 크기로 뻗어 나와 (6틱) 손이 붙잡는 동안 BUILD1 까지 자람 (10틱마다) — 다
     * 자라는 것은 stormSurge (crush 앞 lead 틱). 옆모습 깔때기 두 겹 (el_hel_vortex — 축 둘레로 카메라를 봄, 축 끝에서 보면 옅어짐) · 소용돌이 고리 (el_hel_whirl — 문에서
     * 자라는 동안 3틱마다 · 다 자라면 RING_EVERY 틱마다 나와 RING_T 틱에 끝까지 흘러가며 커짐, 옆에서 보면 옅어짐) · 자라는 동안 혼불 2틱마다 하나 (조금 작게 — 나선을 그리며
     * 바깥으로, 여섯에 하나는 바람 줄기) ·
     * 바람 소리 · 땅 먼지. 보스를 겨눴으면 몸 너비를 감쌀 굵기로 몸 앞까지. 반환 = 다 자라고 · 조이고 · 터질 때 쓸 폭풍
     */
    static Storm storm(ServerPlayer sp, ServerLevel level, Vfx.Fx fx, Gate gate, Vec3 sill, Vec3 a, Vec3 c, double R, boolean fin, String life,
            Cast cast, int span, int lead, LivingEntity big, Vec3 meet) {
        int a0 = fx.age();
        int aS = a0 + span - lead;
        int aC = a0 + span;
        Vec3 cam = mmorpg.fabric.vfx.PBridge.eyeOf(sp);
        boolean onBoss = big != null && !big.isRemoved() && big.isAlive();
        Vec3 mid = gatePoint(gate.g, gate.q, gate.s, PORTAL_MID);
        // 길이 · 굵기: 문 크기 · 문지방 앞 (1.7칸) 의 적을 지나 · 보스 · 1인칭 눈 (끝이 눈에서 4.5칸 앞까지). 6돌 쌍둥이 문 (meet) 은 두 회오리가 가운데에서 만남
        // (입구에서 가운데 너머 0.3칸까지 — 굵기는 문 크기 그대로 · 맞은편 문은 문이 작아 가늘게)
        double len = Math.max(gate.H * 1.4 * (fin ? 1.1 : 1.0), 1.7 + 1.8);
        double k = gate.H * 0.34 * (fin ? 1.15 : 1.0) / (VX_R0 + VX_R1);
        if (meet != null) len = Math.max(3.0, V.dot(V.sub(meet, mid), a) + 0.3);
        if (onBoss) {
            // 보스: 몸을 지나 몸 앞까지 (굵기는 몸 너비만 — 판 4 CI 46218071260: 키까지 감싸게 하니 끝이 10칸 넘게 커져 화면을 덮었음). 쌍둥이 문은 몸 가운데에서 만남
            double db = Math.max(0.5, V.dot(V.sub(big.position(), mid), a));
            if (meet == null) len = Math.max(len, db + big.getBbWidth() * 0.5 + 1.6);
            double need = big.getBbWidth() * 0.5 + 0.6;
            k = Math.max(k, need / (VX_R0 + VX_R1 * Math.pow(Math.min(1, db / len), VX_POW)));
        }
        Vec3 toCam = V.sub(cam, mid);
        double along = V.dot(toCam, a);
        double perp = V.len(V.sub(toCam, V.scale(a, along)));
        if (along > 0 && perp < 4.5) len = Math.min(len, Math.max(2.2, along - Math.sqrt(4.5 * 4.5 - perp * perp)));
        Funnel main = new Funnel(mid, a, len, k);
        Storm st = new Storm(fx, sp, main);
        st.surgeAt = aS;
        st.crushAt = aC;
        st.meet = meet;
        st.hitC = V.up(meet != null ? meet : sill, 1.0);
        st.hitS = Math.max(0.5, Math.min(len * 0.9, V.dot(V.sub(st.hitC, mid), a)));
        // 문 안이 번쩍 (작게) · 바람 소리
        RuneKit.skyFlare(level, mid, gate.H * 0.32, DEAD, DEAD_CORE, Opt.of("life", 0.5, "grow", 0.4, "fade", 0.6));
        SkillFx.play(level, "entity.breeze.wind_burst", gate.g, 0.7, 0.6);
        SkillFx.play(level, "ambient.soul_sand_valley.additions", sill, 0.8, 0.7);
        // 옆모습 깔때기: 문 구멍에서 뻗어 나와 (6틱) BUILD0 → 손이 붙잡는 동안 10틱마다 조금씩 BUILD1 까지
        spawnBody(fx, main, cam, 0.15, BUILD0, 6);
        fx.each(a0 + 10, aS - 2, 10, age -> {
            if (!RuneKit.sameLife(sp, life) || main.cur >= 1) return;
            double p = Math.min(1, (age - a0) / (double) Math.max(1, aS - a0));
            main.grow(BUILD0 + (BUILD1 - BUILD0) * p, 10);
        });
        // 소용돌이 고리: 문에서 (자라는 동안 3틱마다 · 다 자라면 RING_EVERY 틱마다 — 곁 회오리는 3틱마다) — 조이기 전까지
        fx.each(a0, aC - 4, 1, age -> {
            if (!RuneKit.sameLife(sp, life)) return;
            boolean full = age >= aS;
            for (Funnel fu : new ArrayList<>(st.funnels)) {
                if (!fu.on) continue;
                boolean isMain = fu == main;
                int t = age - (isMain ? a0 : aS + 1);
                if (t < 0 || t % (isMain && full ? RING_EVERY : 3) != 0) continue;
                double al = !isMain ? 0.85 : full ? 0.95 : 0.75 + 0.15 * (age - a0) / (double) Math.max(1, aS - a0);
                ring(sp, fx, st, fu, 1.0, al);
            }
        });
        // 자라는 동안 혼불: 2틱마다 하나 (작게 — 다 자랄 때 몰아침은 stormSurge)
        fx.each(a0 + 2, aS - 1, 2, age -> {
            if (RuneKit.sameLife(sp, life)) soulOut(sp, level, fx, st, main, 0.85, (age - a0) % 12 == 2);
        });
        // 2틱마다: 혼불 · 넋을 다음 자리로 · 옆모습을 카메라 쪽으로 (나온 뒤 · 카메라가 움직일 때만) · 바람 소리 · 땅 먼지
        fx.each(a0 + 3, aC + 1, 2, age -> {
            if (!RuneKit.sameLife(sp, life)) return;
            for (Orbit o : st.souls) {
                if (!o.on || o.s.gone()) continue;
                o.at += o.ds * 2;
                o.phi += o.spin * 2;
                if (o.at >= o.fu.lenNow() * 0.96) {
                    o.on = false;
                    o.s.fade(age, 3);
                    continue;
                }
                o.s.to(o.fu.at(o.at, o.phi, st.orbitR(o.fu, o.at, o.rk, 0)), -1, 2);
            }
            for (Orbit o : st.wails) {
                if (!o.on || o.s.gone()) continue;
                o.phi += o.spin * 2;
                o.at += (o.goal - o.at) * 0.4;
                o.s.to(o.fu.at(o.at, o.phi, st.orbitR(o.fu, o.at, o.rk, 0.45)), -1, 2);
            }
            if (age >= a0 + 10) {
                Vec3 eye = mmorpg.fabric.vfx.PBridge.eyeOf(sp);
                for (Funnel fu : st.funnels) if (fu.on) fu.faceCam(eye, 2);
            }
            boolean full = age >= aS;
            if ((age - a0) % (full ? 6 : 10) == 3) SkillFx.play(level, "entity.breeze.whirl", main.axis(main.lenNow() * 0.5), full ? 0.9 : 0.55, 0.55 + Kit.rand() * 0.15);
            if ((age - a0) % (full ? 4 : 6) == 1) {
                Vec3 g = main.axis(main.lenNow() * (0.3 + Kit.rand() * 0.6));
                Vec3 p = new Vec3(g.x, groundY(level, g.x, g.z, gate.g.y) + 0.3, g.z);
                if (RuneKit.camDist(sp, p) > 3) SkillFx.fx(level, "rpg:dust", p, Opt.of("size", 1.2 + main.radNow(main.lenNow() * 0.6) * 0.4, "life", 0.7, "color", MIST, "alpha", 0.45));
            }
        });
        return st;
    }

    /**
     * 영혼의 폭풍 — 다 자람 (마지막 손 무렵 — crush 앞 STORM_LEAD 틱): 회오리가 다 자람 (STORM_GROW 틱) · 문 안의 헬헤임이 번쩍 · 바람 · 비명 · 혼불이 몰아쳐 나옴 (범위 × 3.2,
     * 6돌 × 1.8 — 앞의 4분의 3 동안, 넷에 하나는 바람 줄기) · 비명 지르는 넋 (다섯, 6돌 여덟 — 문에서 나와 회오리 둘레를 돌다 붙잡힌 적에게 세 번 덮침 — 터지기 11 · 8 ·
     * 5틱 앞). 6돌 영혼의 대폭풍: 곁 회오리 둘 (가운데 회오리 양옆 BRANCH_DEG 도 — 셋이 부채꼴, 터지기 직전 가운데로) · 하늘빛이 차가운 남빛. 붙잡힌 적들 가운데 (터지는
     * 자리) 를 다시 셈
     */
    static void stormSurge(ServerPlayer sp, ServerLevel level, Storm st, Gate gate, Vec3 sill, Vec3 c, double R, String life, double skyK, Cast cast, double soulK,
            int wailN, boolean branches, boolean sky) {
        if (st == null) return;
        Vfx.Fx fx = st.fx;
        int a0 = fx.age();
        int lead = Math.max(6, st.crushAt - a0);
        Funnel main = st.main;
        Vec3 mid = main.m;
        Vec3 cam = mmorpg.fabric.vfx.PBridge.eyeOf(sp);
        main.grow(1.0, STORM_GROW);
        // 붙잡힌 적들 가운데 (터지는 자리)
        List<LivingEntity> ts = targets(sp, cast, c, R);
        if (!ts.isEmpty()) {
            Vec3 sum = Vec3.ZERO;
            for (LivingEntity e : ts) sum = V.add(sum, RuneLimited.body(e));
            st.hitC = V.scale(sum, 1.0 / ts.size());
        }
        for (LivingEntity b : ts) {
            if (!mmorpg.fabric.boss.Bosses.isBossEntity(b)) continue;
            // 보스: 몸 앞 (회오리가 부는 쪽) — 쌍둥이 문은 두 회오리가 몸 가운데에서 만남
            st.hitC = st.meet != null ? V.up(b.position(), b.getBbHeight() * 0.5) : V.add(V.up(b.position(), b.getBbHeight() * 0.5), main.a, b.getBbWidth() * 0.5);
            break;
        }
        st.hitS = Math.max(0.5, Math.min(main.len * 0.9, V.dot(V.sub(st.hitC, mid), main.a)));
        // 문 안이 번쩍 · 바람 소리 · 비명
        RuneKit.skyFlare(level, mid, gate.H * 0.5, LIVE, LIVE_CORE, Opt.of("life", 0.6, "grow", 0.4, "fade", 0.6));
        RuneKit.later(2, () -> RuneKit.skyFlare(level, mid, gate.H * 0.4, DEAD, DEAD_CORE, Opt.of("life", 0.5, "grow", 0.4, "fade", 0.6)));
        SkillFx.play(level, "entity.breeze.wind_burst", gate.g, 1.0, 0.55);
        SkillFx.play(level, "entity.vex.charge", sill, 0.7, 0.6);
        SkillFx.play(level, "ambient.soul_sand_valley.additions", sill, 1.0, 0.7);
        if (sky) RuneKit.ultSkyFor(sp, level, c, FN, (int) Math.round(50 / skyK), STORM_FOG);
        // 6돌 (한 문 — 쌍둥이 문 전): 곁 회오리 둘 (가운데 회오리 양옆 — 셋이 부채꼴)
        if (branches) {
            Vec3 f = V.scale(main.a, -1);
            for (int side = -1; side <= 1; side += 2) {
                Funnel br = new Funnel(mid, yawed(f, main.u, side * BRANCH_DEG), main.len * BRANCH_LEN, main.k * BRANCH_K);
                st.branches.add(br);
                st.funnels.add(br);
                spawnBody(fx, br, cam, 0.2, 1.0, STORM_GROW);
            }
        }
        // 혼불이 몰아쳐 나옴 (앞의 4분의 3 동안 고르게)
        int n = (int) Math.round(R * 3.2 * soulK);
        for (int i = 0; i < n; i++) {
            double uu = (i + Kit.rand() * 0.9) / n;
            int dt = (int) Math.round(Math.max(0, lead - 6) * uu);
            final boolean streak = i % 4 == 0;
            fx.on(a0 + dt, () -> {
                if (RuneKit.sameLife(sp, life)) soulOut(sp, level, fx, st, main, 1.0, streak);
            });
        }
        // 비명 지르는 넋: 문에서 나와 회오리 둘레를 돌며 비명 → 붙잡힌 적에게 덮침
        int wn = wailN;
        for (int i = 0; i < wn; i++) {
            final int ii = i;
            fx.on(a0 + 2 + i, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                double phi = 90 + ii * (360.0 / wn) + (Kit.rand() - 0.5) * 30;
                double goal = main.len * (0.3 + 0.32 * ((ii * 0.37) % 1.0));
                double size = (1.5 + Kit.rand() * 0.4) * RuneKit.nearK(sp, main.axis(goal), 7.0, 0.6);
                Vfx.Sprite s = fx.sprite(WAIL, main.at(0.4, phi, main.radNow(0.4) * 0.6)).size(size * 0.6).frame(0);
                Orbit o = new Orbit(s, main, 0.4, phi, 1.1, 0, 13 + Kit.rand() * 5, size);
                o.goal = goal;
                st.wails.add(o);
                int b = fx.age();
                fx.on(b + 1, () -> s.to(null, size, 3));
                fx.on(b + 2, () -> s.frame(1));
                fx.on(b + 4, () -> s.frame(2));
                s.play(b + 6, 3, 2, 3, true);
                o.on = true;
                if (ii % 2 == 0) SkillFx.play(level, "entity.vex.ambient", main.axis(goal), 0.6, 0.5 + Kit.rand() * 0.3);
            });
        }
        // 넋이 덮침 (터지기 11 · 8 · 5틱 앞 — 셋에 하나씩): 가장 가까운 붙잡힌 적의 몸으로 2틱 → 번쩍 → 2틱에 돌아옴
        for (int wave = 0; wave < 3; wave++) {
            final int ww = wave;
            fx.on(st.crushAt - 11 + wave * 3, () -> {
                if (!RuneKit.sameLife(sp, life)) return;
                List<LivingEntity> tt = targets(sp, cast, c, R);
                if (tt.isEmpty()) return;
                for (int i = ww; i < st.wails.size(); i += 3) {
                    Orbit o = st.wails.get(i);
                    if (!o.on || o.s.gone()) continue;
                    Vec3 p = o.s.pos();
                    LivingEntity best = null;
                    for (LivingEntity e : tt) if (best == null || e.distanceToSqr(p) < best.distanceToSqr(p)) best = e;
                    Vec3 body = RuneLimited.body(best);
                    o.on = false;
                    o.s.to(V.add(body, V.unit(V.sub(p, body)), 0.4), -1, 2);
                    int b = fx.age();
                    fx.on(b + 2, () -> {
                        strikeFlash(sp, level, fx, body, RuneKit.nearK(sp, body, 6.0, 0.6));
                        SkillFx.play(level, "entity.vex.hurt", body, 0.7, 0.6 + Kit.rand() * 0.3);
                    });
                    fx.on(b + 3, () -> {
                        o.s.to(o.fu.at(o.at, o.phi, st.orbitR(o.fu, o.at, o.rk, 0.45)), -1, 2);
                        fx.on(fx.age() + 2, () -> o.on = true);
                    });
                }
            });
        }
    }

    /** 옆모습 깔때기 두 겹을 띄움: from 배 크기로 문 구멍에 생겨 다음 틱부터 ticks 틱에 to 배로 자람 (칸 차례는 저마다 어긋남) */
    static void spawnBody(Vfx.Fx fx, Funnel fu, Vec3 cam, double from, double to, int ticks) {
        fu.cur = from;
        double s0 = fu.size * from;
        Quaternionf q = fu.sideQ(cam);
        double al = fu.sideAlpha(cam);
        fu.lastQ = q;
        fu.lastA = al;
        fu.body = fx.sprite(VORTEX, fu.center(s0)).fixed(q).size(s0).squash(fu.sx, 1).alpha(al);
        fu.body.play(fx.age() - (int) (Kit.rand() * 8), 0, 8, 1, true);
        fu.inner = fx.sprite(VORTEX, fu.center(s0 * 0.8)).fixed(q).size(s0 * 0.8).squash(fu.sx, 1).alpha(al * 0.8);
        fu.inner.play(fx.age() - 4 - (int) (Kit.rand() * 4), 0, 8, 1, true);
        fx.on(fx.age() + 1, () -> fu.grow(to, ticks));
    }

    /** 혼불 하나: 문 구멍에서 나와 회오리를 따라 나선을 그리며 바깥으로 (지금 길이 끝에서 옅어짐) · streak 면 바람 줄기 하나 */
    static void soulOut(ServerPlayer sp, ServerLevel level, Vfx.Fx fx, Storm st, Funnel fu, double sizeK, boolean streak) {
        double L = fu.lenNow();
        double phi = Kit.rand() * 360;
        double rk = 0.65 + Kit.rand() * 0.45;
        double size = (0.65 + Kit.rand() * 0.45) * sizeK * RuneKit.nearK(sp, fu.axis(L * 0.6), 7.0, 0.6);
        double ds = L * (0.05 + Kit.rand() * 0.022);
        Orbit o = new Orbit(fx.sprite(SOUL, fu.at(0.25, phi, fu.radNow(0.25) * rk * 0.5)).size(size * 0.5), fu, 0.25, phi, rk, ds, 22 + Kit.rand() * 10, size);
        o.s.play(fx.age() - (int) (Kit.rand() * 12), 0, 6, 2, true); // 혼불 일렁임 (칸 차례를 저마다 어긋냄)
        st.souls.add(o);
        int b = fx.age();
        fx.on(b + 1, () -> {
            o.at += o.ds * 2;
            o.phi += o.spin * 2;
            o.s.to(fu.at(o.at, o.phi, st.orbitR(fu, o.at, o.rk, 0)), o.size, 2);
        });
        fx.on(b + 3, () -> o.on = true);
        if (streak) {
            Vec3 from = fu.at(0.3, phi, fu.radNow(0.3) * 0.8);
            Vec3 to = fu.at(L * 0.9, phi + 140, st.orbitR(fu, L * 0.9, 1.0, 0));
            boolean ice = Kit.rand() < 0.5;
            RuneKit.flyStreak(level, from, to, 30, ice ? DEAD : LIVE, ice ? DEAD_CORE : LIVE_CORE, 0.8, 0.26);
        }
    }

    /** 문 정면 (시전자 쪽 −f) 에서 시전자 오른쪽으로 deg 도 돌린 수평 방향 */
    static Vec3 yawed(Vec3 f, Vec3 right, double deg) {
        double y = Math.toRadians(deg);
        return V.unit(V.add(V.scale(f, -Math.cos(y)), right, Math.sin(y)));
    }

    /** 소용돌이 고리 하나: 문 앞 s0 에서 생겨 RING_T 틱에 끝 (길이 × 0.97) 까지 흘러가며 커짐 · 끝 4틱에 옅어짐 (돌림 · 칸 차례는 저마다 다르게) */
    static void ring(ServerPlayer sp, Vfx.Fx fx, Storm st, Funnel fu, double kk, double alpha) {
        double s0 = Math.min(0.45, fu.lenNow() * 0.1);
        double s1 = fu.lenNow() * 0.97;
        // 옆에서 보면 (영상 카메라) 고리는 선으로 보여 옅게 — 거의 옆이면 내보내지 않음
        double va = alpha * fu.ringAlpha(mmorpg.fabric.vfx.PBridge.eyeOf(sp), fu.lenNow() * 0.5);
        if (va < 0.05) return;
        double r0 = ringR(sp, fu, s0, kk);
        double r1 = ringR(sp, fu, s1, kk);
        Vfx.Sprite s = fx.sprite(WHIRL, fu.axis(s0)).fixed(fu.ringQ()).size(2 * r0 / RING_FILL).alpha(va);
        s.roll(Kit.rand() * 360, 0);
        s.play(fx.age() - (int) (Kit.rand() * 8), 0, 8, 1, true);
        int b = fx.age();
        st.rings.add(new Ring(s, fu, b + 1, s0, s1, kk));
        fx.on(b + 1, () -> s.to(fu.axis(s1), 2 * r1 / RING_FILL, RING_T));
        s.fade(b + 1 + RING_T - 4, 4);
    }

    /** 축 위 s 의 고리 반지름 (지금 회오리 반지름 × 0.92 × kk — 옆모습 깔때기 안쪽에 · 카메라에서 거리 × NEAR_R 까지) */
    static double ringR(ServerPlayer sp, Funnel fu, double s, double kk) {
        return Math.min(fu.radNow(s) * 0.92 * kk, NEAR_R * viewDist(sp, fu.axis(s)));
    }

    /** 보는 카메라까지 거리: 시험 영상이면 영상 카메라 (PBridge.eyeOf — 3인칭 영상에서 시전자 눈으로 재면 시전자 가까운 회오리 끝이 괜히 작아짐), 아니면 1인칭 눈 · 3인칭 근사 중 가까운 쪽 */
    static double viewDist(ServerPlayer sp, Vec3 at) {
        Vec3 cam = mmorpg.fabric.vfx.PBridge.eyeOf(sp);
        return cam.distanceToSqr(sp.getEyePosition()) > 0.01 ? V.len(V.sub(at, cam)) : RuneKit.camDist(sp, at);
    }

    /** 폭풍이 노릴 적: 붙잡힌 적 (살아 있는) — 없으면 범위 안 적 */
    static List<LivingEntity> targets(ServerPlayer sp, Cast cast, Vec3 c, double R) {
        List<LivingEntity> out = new ArrayList<>();
        if (cast != null) for (Hold hd : cast.holds.values()) if (!hd.e.isRemoved() && hd.e.isAlive()) out.add(hd.e);
        if (out.isEmpty()) out.addAll(Kit.around(sp, c, R, 5));
        return out;
    }

    /** 넋이 적을 친 자리: 얼음빛 번쩍 (2D) · 혼 조각 */
    static void strikeFlash(ServerPlayer sp, ServerLevel level, Vfx.Fx fx, Vec3 at, double k) {
        fx.sprite(FLASH, at).size(1.5 * k).play(fx.age(), 0, 8, 1, false);
        SkillFx.fx(level, "rpg:arrow_spark", at, Opt.of("dir", V.UP, "speed", 3.0, "size", 0.35, "grow", 0.8, "life", 0.4, "color", DEAD_CORE, "alpha", 1.0));
    }

    /** 회오리가 조여 듦 (crush 3틱 앞): 깔때기가 가늘어지고 고리가 오므라듦 · 혼불이 축으로 감겨 듦 · 6돌 곁 회오리가 가운데 축으로 휘어 들어 사라짐 */
    static void stormSqueeze(Storm st) {
        if (st == null) return;
        st.squeezed = true;
        Funnel m = st.main;
        if (m.body != null && !m.body.gone()) {
            m.body.squash(m.sx, 0.8);
            m.body.to(m.center(m.size * 0.94), m.size * 0.94, 3);
        }
        if (m.inner != null && !m.inner.gone()) {
            m.inner.squash(m.sx, 0.75);
            m.inner.to(m.center(m.size * 0.72), m.size * 0.72, 3);
        }
        int age = st.fx.age();
        for (Ring rg : st.rings) {
            if (rg.s.gone()) continue;
            if (rg.fu != m) {
                rg.s.fade(age, 3);
                continue;
            }
            rg.s.to(null, rg.sizeAt(st.sp, age + 3) * 0.78, 3);
        }
        Vec3 eye = mmorpg.fabric.vfx.PBridge.eyeOf(st.sp);
        for (Funnel br : st.branches) {
            br.on = false;
            for (Vfx.Sprite b : new Vfx.Sprite[] {br.body, br.inner}) {
                if (b == null || b.gone()) continue;
                b.face(m.sideQ(eye), 3);
                b.to(m.center(b.sizeNow() * 0.7), b.sizeNow() * 0.7, 3);
                b.fade(age + 1, 3);
            }
        }
        SkillFx.play(st.fx.level(), "entity.breeze.inhale", m.axis(m.len * 0.5), 1.0, 0.6);
    }

    /**
     * crush 틱 — 폭풍이 터짐: 깔때기가 부풀며 사라짐 · 고리가 크게 퍼지며 사라짐 · 붙잡힌 적들 자리에 큰 소용돌이 고리 (확 퍼짐) · 혼불이 축에서 사방으로 흩날림
     * (시전자 카메라 쪽은 위로) · 넋이 찢겨 흩어짐 · 큰 번쩍 (2D) · 보랏빛 · 얼음빛 충격 고리 · 넋빛 터짐 (카메라 가까우면 작게) · 혼 조각 · 소리
     */
    static void stormBurst(ServerPlayer sp, ServerLevel level, Storm st, Vec3 ground, Vec3 f, boolean minor) {
        if (minor && st == null) return;
        Vec3 hit = st != null ? st.hitC : V.up(ground, 1.0);
        double r = 2.4;
        Vec3 a = V.scale(f, -1);
        Vec3 u = V.UP.cross(a);
        if (st != null) {
            Vfx.Fx fx = st.fx;
            int age = fx.age();
            Funnel m = st.main;
            m.on = false;
            r = m.radNow(st.hitS);
            // 깔때기가 부풀며 빨리 사라짐 (판 4 셋째 영상 CI 46220737692 — 1.25배 · 5틱이면 큰 반투명 띠가 화면 반을 덮어 뭉개 보였음)
            if (m.body != null && !m.body.gone()) {
                m.body.squash(m.sx * 1.06, 1.12);
                m.body.to(m.center(m.size * 1.1), m.size * 1.1, 2);
                m.body.fade(age + 1, 3);
            }
            if (m.inner != null && !m.inner.gone()) {
                m.inner.squash(m.sx * 1.06, 1.12);
                m.inner.to(m.center(m.size * 0.92), m.size * 0.92, 2);
                m.inner.fade(age, 2);
            }
            for (Ring rg : st.rings) {
                if (rg.s.gone()) continue;
                rg.s.to(rg.fu.axis(rg.sAt(age)), rg.sizeAt(sp, age) * 1.8, 3);
                rg.s.fade(age, 4);
            }
            // 붙잡힌 적들 자리의 큰 소용돌이 고리 (확 퍼지며 사라짐)
            Vec3 at = m.axis(st.hitS);
            double r0 = ringR(sp, m, st.hitS, 1.05);
            double ba = m.ringAlpha(mmorpg.fabric.vfx.PBridge.eyeOf(sp), st.hitS);
            if (ba > 0.05) {
                Vfx.Sprite blast = fx.sprite(WHIRL, at).fixed(m.ringQ()).size(2 * r0 / RING_FILL).alpha(ba);
                blast.play(age, 0, 8, 1, true);
                fx.on(age + 1, () -> blast.to(null, 2 * r0 / RING_FILL * 2.2, 4));
                blast.fade(age + 1, 5);
            }
            for (Orbit o : st.souls) {
                if (o.s.gone()) continue;
                o.on = false;
                Vec3 p = o.s.pos();
                Vec3 out = V.sub(p, o.fu.axis(o.at));
                out = V.len(out) < 0.05 ? V.UP : V.unit(out);
                Vec3 to = V.add(V.add(p, out, 2.0 + Kit.rand() * 2.5), o.fu.a, 0.8 + Kit.rand() * 1.2);
                if (RuneKit.camDist(sp, to) < 4.2) to = V.up(p, 2.5);
                o.s.to(to, o.size * 0.35, 6);
                o.s.fade(age + 2, 5);
            }
            for (Orbit o : st.wails) {
                if (o.s.gone()) continue;
                o.on = false;
                o.s.play(age, 5, 3, 2, false);
                Vec3 p = o.s.pos();
                Vec3 out = V.sub(p, o.fu.axis(o.at));
                out = V.len(out) < 0.05 ? V.UP : V.unit(out);
                o.s.to(V.up(V.add(p, out, 0.8), 0.6), -1, 6);
            }
            if (!minor) fx.sprite(FLASH, hit).size(2 * r * 0.9 * RuneKit.nearK(sp, hit, 7.0, 0.5)).play(age, 0, 8, 1, false);
        }
        if (minor) return; // 2026-11-29 쌍둥이 문의 맞은편 회오리: 번쩍 · 충격 고리 · 불티 · 소리는 기존 문 쪽 한 번만
        RuneKit.novaRing(level, V.up(ground, 0.12), 1.2, 4.6, LIVE, LIVE_CORE, Opt.of("life", 0.6));
        RuneKit.later(2, () -> RuneKit.novaRing(level, V.up(ground, 0.12), 1.0, 3.6, DEAD, DEAD_CORE, Opt.of("life", 0.5)));
        SkillFx.burst(level, hit, DEAD_CORE, 1.8 * RuneKit.nearK(sp, hit, 8, 0.4), 0.4);
        for (int i = 0; i < 12; i++) {
            double t = Math.toRadians(i * 30 + Kit.rand() * 10);
            Vec3 d = V.unit(V.add(V.add(V.scale(u, Math.cos(t)), V.UP, Math.sin(t) * 0.85), a, 0.35));
            SkillFx.fx(level, "rpg:arrow_spark", hit, Opt.of("dir", d, "speed", 6.0 + Kit.rand() * 3, "size", 0.4, "grow", 0.8, "life", 0.5,
                    "color", i % 2 == 0 ? DEAD_CORE : LIVE_CORE, "alpha", 1.0));
        }
        SkillFx.play(level, "entity.warden.sonic_boom", hit, 0.5, 1.5);
        SkillFx.play(level, "entity.breeze.wind_burst", hit, 1.2, 0.5);
        SkillFx.play(level, "entity.vex.death", hit, 0.6, 0.6);
        SkillFx.play(level, "particle.soul_escape", hit, 1.6, 0.7);
    }
}
