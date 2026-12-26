// 요르문간드 (PC) 게임 동작 · 뼈 (2026-12-04). 캔버스 모델은 똬리를 튼 자세 — 게임에서는 해자를 헤엄쳐 돌므로:
//   · bones: 꼬리 마디의 똬리 꺾임 (y) 을 풀어 곧게 (들어 올린 끝 세 마디의 x 는 그대로), 머리 (가운데) 를 원점으로 (z + DZ),
//            목 (neck1) 을 뿌리 뼈로 떼고 몸 (body) 의 회전 중심을 목뿌리로 → 몸 · 꼬리가 목뿌리에서 돌고 (rpg:tail) 원을 따라 굽음 (rpg:curve)
//   · slither (늘 켜 둠): 몸 = rpg:tail + 굽힘, 꼬리 마디마다 굽힘 × (앞뒤 마디 길이 평균 / SEG), 해자에서는 몸 · 목이 rpg:sink 만큼 잠김
//   · 패턴 동작: bite (물어뜯기 — 0.9초 타격) · dash (독니 돌진 — 1.6초에 덮침, 돌진 내내 그대로) · coil (꼬리 휘감기 — 1.5초 타격, 굽힘 부호 쪽 = 섬 안쪽)
//     · rear (독해 범람 — 높이 쳐들고 3.5초에 내려침) · hiss (아홉 걸음의 독 — 포효를 1.5초로) · ring (세계 고리 — 고리 틀, 끝 자세 그대로)
//     · emerge (솟구침 — 고리 틀) · constrict (독 간헐천 — 몸 조이기) · shed (허물 벗기) · spew (갈비뼈 다리 — 섬 위로 독을 토함) · slam (꼬리 내려치기) · hurt
import { act2, retime } from './kit.mjs';

export const DZ = 100;                                   // 머리 가운데 (똬리 자세의 z −100) → 원점
const NECK_ROOT = -20 + DZ;                              // 목뿌리 (neck1 회전 중심) z
const TL = [18, 20, 20, 20, 20, 20, 20, 20, 19, 19, 18, 18, 17, 16, 15, 14];  // 꼬리 마디 길이 (캔버스 TL)
const BODY = 40;                                         // 몸 마디 길이 (목뿌리 → tail1)
export const SEG = 20;                                   // 굽힘 rpg:curve 의 기준 마디 길이 (px) — 설정 swim.seg = SEG × 크기 / 16
export const SINK_PX = 20.57;                            // 잠김 1 = 0.9칸 (크기 0.7: 0.9 × 16 / 0.7)
export const REPLACE = ['idle'];

// 뼈 마디마다 굽힘 비율 (마디 사이 꺾임 = 앞뒤 마디 길이 평균 / SEG, 몸은 목뿌리에서 접선과 반 마디)
export const BEND = (() => {
  const o = { body: BODY / 2 / SEG };
  let prev = BODY;
  TL.forEach((L, i) => { o[`tail${i + 1}`] = +((prev + L) / 2 / SEG).toFixed(4); prev = L; });
  o.tailFin = 1.0;
  return o;
})();

export function bones(K, mob) {
  const mv = c => ({ ...c, o: [c.o[0], c.o[1], c.o[2] + DZ], ...(c.p ? { p: [c.p[0], c.p[1], c.p[2] + DZ] } : {}) });
  return mob.bones.map(b => {
    const nb = { ...b, pivot: [b.pivot[0], b.pivot[1], b.pivot[2] + DZ], cubes: b.cubes.map(mv) };
    if (b.name === 'neck1') delete nb.parent;
    if (b.name === 'body') nb.pivot = [0, 14, NECK_ROOT];
    if (/^tail\d+$/.test(b.name)) nb.rot = [b.rot ? b.rot[0] : 0, 0, 0];
    return nb;
  });
}

const T = 'q.life_time';
const io = u => 0.5 - 0.5 * Math.cos(Math.PI * Math.max(0, Math.min(1, u)));
const NECK = ['neck1', 'neck2', 'neck3', 'neck4', 'head'];
const NECK_REST = [-35, -35, -15, 35, 60];               // 캔버스 쉬는 회전 (x) — 절대 기울기 [-35, -70, -85, -50, 10]
const TAILS = Array.from({ length: 16 }, (_, i) => `tail${i + 1}`);

export default function (K, mob) {
  const Z = K.Z;
  const out = {};
  const x0 = v => [v, 0, 0];
  // 목 자세 [neck1, neck2, neck3, neck4, head] (쉬는 회전에 더하는 x) 열쇠 목록 → 뼈마다 r
  const neckKeys = (frames) => Object.fromEntries(NECK.map((n, i) => [n, { r: frames.map(([t, pose, e]) => [t, x0(pose[i]), e]) }]));
  // 절대 기울기 (마디마다 수평에서 — 음수 = 위로) → 쉬는 회전에 더할 값. 쉬는 자세 = REST_ABS
  const ABS = th => { let prev = 0; return th.map((t, i) => { const a = +(t - prev - NECK_REST[i]).toFixed(2); prev = t; return a; }); };

  // ── 대기: 캔버스 대기 (목 · 머리 · 턱 · 귀 지느러미 흔들림 + 꼬리 끝) — 꼬리 끝 흔들림은 굽힘 위에 더해짐 ──
  out.idle = {
    loop: true, bones: {
      neck1: { rotation: [`math.sin(${T} * 40) * 1.5`, `math.sin(${T} * 22) * 2`, 0] },
      neck3: { rotation: [`math.sin(${T} * 40 + 60) * 2`, `math.sin(${T} * 22 + 40) * 2`, 0] },
      head: { rotation: [`math.sin(${T} * 40 + 120) * 3`, `math.sin(${T} * 22 + 80) * 4`, 0] },
      jaw: { rotation: [`(math.sin(${T} * 70) + 1) * 1`, 0, 0] },   // 2026-12-21 입을 닫고 숨만 쉼 (사용자 "입 벌리고 있으니깐 바보 같음")
      rightFrill: { rotation: [0, `math.sin(${T} * 90) * 5`, 0] },
      leftFrill: { rotation: [0, `-math.sin(${T} * 90) * 5`, 0] },
      ...Object.fromEntries(TAILS.map((n, i) => [n, { rotation: [0, `math.sin(${T} * 60 - ${i * 28}) * ${(0.6 + i * 0.12).toFixed(2)}`, 0] }])),
      tailFin: { rotation: [0, `math.sin(${T} * 60 - 480) * 8`, 0] },
    },
  };

  // ── 헤엄 (늘 켜 둠): 꼬리 방향 · 원을 따라 굽음 · 잠김 ──
  const C = "q.property('rpg:curve')";
  const SINK = `-q.property('rpg:sink') * ${SINK_PX}`;
  out.slither = {
    loop: true, bones: {
      body: { rotation: [0, `q.property('rpg:tail') + ${C} * ${BEND.body}`, 0], position: [0, SINK, 0] },
      neck1: { position: [0, SINK, 0] },
      ...Object.fromEntries([...TAILS, 'tailFin'].map(n => [n, { rotation: [0, `${C} * ${BEND[n]}`, 0] }])),
    },
  };

  // ── 맞음 (늘 켜 둠): 목 · 머리가 살짝 움찔 ──
  const F = 'math.pow(q.hurt_time / 10, 2)';
  out.hurt = { loop: true, bones: { neck3: { rotation: [`-${F} * 3`, 0, 0] }, head: { rotation: [`-${F} * 7`, 0, `${F} * 3`] } } };

  // ── 물어뜯기 (평타 — 0.9초 타격): 캔버스 물기 (0.7초 타격) 를 늘림 ──
  out.bite = retime(mob.anims.attack, [[0, 0.9, 0, 0.7], [0.9, 1.6, 0.7, 1.5]], 1.6);

  // ── 독니 돌진 (3.5초): 1.5초까지 목을 S 로 감아 뒤로 젖히고 입을 벌림 → 1.6초 머리를 앞 낮게 쭉 뻗어 덮침 → 3.2초까지 그대로 (돌진) → 3.5초 돌아옴 ──
  const DASH_BACK = ABS([-60, -100, -110, -72, -22]);
  const DASH_GO = ABS([-14, -6, 0, 4, 10]);
  out.dash = act2(K, 3.5, {
    ...neckKeys([[0, [0, 0, 0, 0, 0]], [1.3, DASH_BACK, 'io'], [1.5, DASH_BACK.map(v => v * 1.08), 'lin'], [1.62, DASH_GO, 'hit'], [1.72, DASH_GO.map((v, i) => v + (i === 4 ? 4 : 0)), 'snap'],
      [3.2, DASH_GO, 'io'], [3.5, [0, 0, 0, 0, 0], 'io']]),
    jaw: { r: [[0, Z], [1.3, [40, 0, 0], 'io'], [1.62, [48, 0, 0], 'lin'], [3.2, [44, 0, 0], 'lin'], [3.5, Z, 'io']] },
    rightFrill: { r: [[0, Z], [1.3, [0, -26, -8], 'io'], [1.62, [0, 18, 6], 'snap'], [3.2, [0, 16, 6], 'lin'], [3.5, Z, 'io']] },
    leftFrill: { r: [[0, Z], [1.3, [0, 26, 8], 'io'], [1.62, [0, -18, -6], 'snap'], [3.2, [0, -16, -6], 'lin'], [3.5, Z, 'io']] },
  });

  // ── 꼬리 휘감기 (2.3초 — 1.5초 타격): 굽힘 부호 s (= 섬 안쪽) 반대로 꼬리를 감아 둠 → 1.5초 섬 안쪽으로 휘둘러 감음 → 돌아옴 ──
  const S = `math.clamp(${C} * 100, -1, 1)`;
  const ramp = i => (0.55 + 0.45 * Math.sin(Math.PI * Math.min(1, (i + 1) / 12))).toFixed(3);
  const coilKeys = (k) => ({ '0.0': [0, 0, 0], '1.0': [0, `${S} * ${-4.2 * k}`, 0], '1.4': [0, `${S} * ${-5.0 * k}`, 0], '1.5': [0, `${S} * ${8.2 * k}`, 0],
    '1.8': [0, `${S} * ${6.0 * k}`, 0], '2.3': [0, 0, 0] });
  out.coil = {
    animation_length: 2.3,
    bones: {
      ...Object.fromEntries(TAILS.slice(1, 14).map((n, i) => [n, { rotation: coilKeys(+ramp(i)) }])),
      neck2: { rotation: { '0.0': [0, 0, 0], '1.0': [-8, 0, 0], '1.5': [6, 0, 0], '2.3': [0, 0, 0] } },
      head: { rotation: { '0.0': [0, 0, 0], '1.0': [-10, 0, 0], '1.5': [8, 0, 0], '2.3': [0, 0, 0] } },
      jaw: { rotation: { '0.0': [0, 0, 0], '1.0': [36, 0, 0], '1.5': [24, 0, 0], '2.3': [0, 0, 0] } },
    },
  };

  // ── 독해 범람 (7초): 0.6초 높이 쳐들어 하늘을 보고 포효 (입 · 귀 지느러미) → 3.3초까지 → 3.5초 섬 쪽으로 내려침 → 3.9초 낮게 → 6.5초까지 → 7초 돌아옴 ──
  const UP = ABS([-62, -82, -92, -98, -62]);
  const DOWN = ABS([-30, -12, 14, 34, 52]);
  const LOW = ABS([-34, -32, -16, 0, 14]);
  out.rear = act2(K, 7.0, {
    ...neckKeys([[0, [0, 0, 0, 0, 0]], [0.6, UP, 'io'], [3.3, UP.map(v => v * 1.12), 'lin'], [3.5, DOWN, 'hit'], [3.9, LOW, 'io'], [6.5, LOW, 'lin'], [7.0, [0, 0, 0, 0, 0], 'io']]),
    jaw: { r: [[0, Z], [0.6, [44, 0, 0], 'io'], [3.3, [42, 0, 0], 'lin'], [3.5, [50, 0, 0], 'snap'], [3.9, [32, 0, 0], 'io'], [6.5, [26, 0, 0], 'lin'], [7.0, Z, 'io']] },
    rightFrill: { r: [[0, Z], [0.6, [0, -28, -10], 'io'], [3.3, [0, -26, -10], 'lin'], [3.6, [0, -10, -4], 'io'], [7.0, Z, 'io']] },
    leftFrill: { r: [[0, Z], [0.6, [0, 28, 10], 'io'], [3.3, [0, 26, 10], 'lin'], [3.6, [0, 10, 4], 'io'], [7.0, Z, 'io']] },
  });

  // ── 쉭쉭거림 (아홉 걸음의 독 — 1.5초): 캔버스 포효를 줄임 ──
  out.hiss = retime(mob.anims.roar, [[0, 0.3, 0, 0.5], [0.3, 1.1, 0.5, 1.9], [1.1, 1.5, 1.9, 2.4]], 1.5);

  // ── 세계 고리 (고리 틀 · 끝 자세 그대로): 목을 낮춰 고리를 따라 앞을 보고 입을 벌림 ──
  const RING = ABS([-16, -12, -6, 0, 6]);
  out.ring = {
    ...act2(K, 0.6, {
      ...neckKeys([[0, [0, 0, 0, 0, 0]], [0.6, RING, 'io']]),
      jaw: { r: [[0, Z], [0.6, [44, 0, 0], 'io']] },
      rightFrill: { r: [[0, Z], [0.6, [0, -22, -8], 'io']] }, leftFrill: { r: [[0, Z], [0.6, [0, 22, 8], 'io']] },
    }), loop: 'hold_on_last_frame', override_previous_animation: false,
  };

  // ── 솟구침 (고리 틀 — 0.9초): 물 밑 깊이 (몸 · 목 −170px ≈ 7.4칸) 에서 솟아 살짝 넘쳤다 제자리 ──
  const EM = [[0, [0, -170, 0]], [0.5, [0, 6, 0], 'out'], [0.9, Z, 'io']];
  out.emerge = {
    ...act2(K, 0.9, {
      body: { p: EM }, neck1: { p: EM, r: [[0, [-20, 0, 0]], [0.5, [-20, 0, 0], 'lin'], [0.9, Z, 'io']] },
      neck2: { r: [[0, [-10, 0, 0]], [0.5, [-10, 0, 0], 'lin'], [0.9, Z, 'io']] },
      head: { r: [[0, [-20, 0, 0]], [0.5, [-20, 0, 0], 'lin'], [0.9, Z, 'io']] },
      jaw: { r: [[0, [44, 0, 0]], [0.5, [44, 0, 0], 'lin'], [0.9, Z, 'io']] },
    }), override_previous_animation: false,
  };

  // ── 독 간헐천 (몸 조이기 — 4.6초): 0.8초 목을 낮게 움츠려 해자를 노려봄 → 우물 넷이 솟는 2.0 · 2.6 · 3.2 · 3.8초마다 몸을 조여 꿈틀 → 4.6초 풀림 ──
  const CR = ABS([-30, -48, -34, 6, 24]);
  const pulse = (k) => {
    const ks = [[0, Z], [0.8, [0, 0, 0], 'io']];
    for (const t of [2.0, 2.6, 3.2, 3.8]) ks.push([+(t - 0.12).toFixed(2), [0, -2.2 * k, 0], 'io'], [t, [0, 3.0 * k, 0], 'hit'], [+(t + 0.25).toFixed(2), [0, 0.6 * k, 0], 'io']);
    ks.push([4.6, Z, 'io']);
    return ks;
  };
  out.constrict = act2(K, 4.6, {
    ...neckKeys([[0, [0, 0, 0, 0, 0]], [0.8, CR, 'io'], [1.88, CR, 'lin'], [2.0, CR.map(v => v * 1.2), 'hit'], [2.6, CR.map(v => v * 1.2), 'lin'], [3.2, CR.map(v => v * 1.25), 'lin'],
      [3.8, CR.map(v => v * 1.3), 'lin'], [4.1, CR, 'io'], [4.6, [0, 0, 0, 0, 0], 'io']]),
    jaw: { r: [[0, Z], [0.8, [8, 0, 0], 'io'], [3.8, [8, 0, 0], 'lin'], [4.1, [28, 0, 0], 'io'], [4.6, Z, 'io']] },
    body: { p: [[0, Z], [0.8, [0, -4, 0], 'io'], [4.1, [0, -4, 0], 'lin'], [4.6, Z, 'io']] },
    ...Object.fromEntries(TAILS.map((n, i) => [n, { r: pulse(i % 2 ? -1 : 1) }])),
  });

  // ── 허물 벗기 (2.6초): 머리부터 꼬리 끝까지 비틂 (z 물결이 뒤로 지나감) · 목을 흔들어 젖힘 → 1.8초 허물이 벗겨짐 → 돌아옴 ──
  const twist = (i, amp) => {
    const t0 = 0.35 + i * 0.07;
    return [[0, Z], [t0, [0, 0, 0], 'lin'], [t0 + 0.2, [0, 0, amp], 'io'], [t0 + 0.4, [0, 0, -amp * 0.8], 'io'], [t0 + 0.6, [0, 0, amp * 0.4], 'io'], [Math.min(2.6, t0 + 0.85), Z, 'io'], [2.6, Z, 'lin']];
  };
  const SH = [ABS([-55, -92, -104, -84, -42]), ABS([-16, -32, -42, -12, 28])];
  out.shed = act2(K, 2.6, {
    neck1: { r: [[0, Z], [0.4, x0(SH[0][0]), 'io'], [0.8, [SH[1][0], 0, 14], 'io'], [1.2, [SH[0][0], 0, -14], 'io'], [1.8, [SH[1][0], 0, 6], 'io'], [2.6, Z, 'io']] },
    neck2: { r: [[0, Z], [0.4, x0(SH[0][1]), 'io'], [0.8, [SH[1][1], 0, -10], 'io'], [1.2, [SH[0][1], 0, 10], 'io'], [1.8, x0(SH[1][1]), 'io'], [2.6, Z, 'io']] },
    neck3: { r: [[0, Z], [0.4, x0(SH[0][2]), 'io'], [0.8, x0(SH[1][2]), 'io'], [1.2, x0(SH[0][2]), 'io'], [1.8, x0(SH[1][2]), 'io'], [2.6, Z, 'io']] },
    neck4: { r: [[0, Z], [0.4, x0(SH[0][3]), 'io'], [0.8, x0(SH[1][3]), 'io'], [1.2, x0(SH[0][3]), 'io'], [1.8, x0(SH[1][3]), 'io'], [2.6, Z, 'io']] },
    head: { r: [[0, Z], [0.4, x0(SH[0][4]), 'io'], [0.8, [SH[1][4], 12, 0], 'io'], [1.2, [SH[0][4], -12, 0], 'io'], [1.8, x0(SH[1][4]), 'io'], [2.6, Z, 'io']] },
    jaw: { r: [[0, Z], [0.4, [46, 0, 0], 'io'], [1.8, [42, 0, 0], 'lin'], [2.6, Z, 'io']] },
    rightFrill: { r: [[0, Z], [0.4, [0, -30, -12], 'io'], [1.8, [0, -26, -10], 'lin'], [2.6, Z, 'io']] },
    leftFrill: { r: [[0, Z], [0.4, [0, 30, 12], 'io'], [1.8, [0, 26, 10], 'lin'], [2.6, Z, 'io']] },
    body: { r: twist(0, 10) },
    ...Object.fromEntries(TAILS.map((n, i) => [n, { r: twist(i + 1, 12 + i * 0.4) }])),
  });

  // ── 독 토하기 (갈비뼈 다리 — 3.2초): 0.6초 높이 쳐들어 섬 쪽을 내려다봄 → 0.9 · 1.5 · 2.1초 목을 꿀렁이며 독을 토함 → 3.2초 돌아옴 ──
  const SP = ABS([-46, -76, -96, -72, 28]);
  const SP2 = ABS([-40, -68, -86, -56, 46]);
  out.spew = act2(K, 3.2, {
    ...neckKeys([[0, [0, 0, 0, 0, 0]], [0.6, SP, 'io'], [0.9, SP2, 'hit'], [1.2, SP, 'io'], [1.5, SP2, 'hit'], [1.8, SP, 'io'], [2.1, SP2, 'hit'], [2.6, SP, 'io'], [3.2, [0, 0, 0, 0, 0], 'io']]),
    jaw: { r: [[0, Z], [0.6, [48, 0, 0], 'io'], [2.6, [48, 0, 0], 'lin'], [3.2, Z, 'io']] },
    rightFrill: { r: [[0, Z], [0.6, [0, -30, -12], 'io'], [2.6, [0, -28, -10], 'lin'], [3.2, Z, 'io']] },
    leftFrill: { r: [[0, Z], [0.6, [0, 30, 12], 'io'], [2.6, [0, 28, 10], 'lin'], [3.2, Z, 'io']] },
  });

  // ── 꼬리 내려치기 (갈비뼈 다리 — 5.3초): 1.3초 꼬리 가운데 (tail2 ~ tail12) 를 높이 쳐들어 (뒤집은 U) → 1.5초 다리 위로 내려침
  //    (tail5 ~ tail7 이 2칸 높이에 평평하게 — 잠기지 않은 몸 기준) → 4.5초까지 그대로 (때릴 수 있음) → 5.3초 물로 돌아옴.
  //    꼬리 x 회전은 + 가 위 (꼬리는 +z 로 뻗음). 절대 기울기 φ → 부모와의 차이 ──
  const REL = phi => phi.map((v, i) => +(v - (i ? phi[i - 1] : 0)).toFixed(2));
  const SL_N = ['tail2', 'tail3', 'tail4', 'tail5', 'tail6', 'tail7', 'tail8', 'tail9', 'tail10', 'tail11', 'tail12', 'tail13'];
  const SL_UP = REL([60, 75, 85, 65, 20, -30, -70, -80, -70, -20, -20, 0]);
  const SL_DOWN = REL([50, 60, 50, 0, 0, 0, -50, -60, -50, 0, 0, 0]);
  const SL_BOUNCE = REL([46, 56, 46, 4, 0, -4, -46, -56, -46, 0, 0, 0]);
  const zeros = SL_N.map(() => 0);
  out.slam = act2(K, 5.3, {
    ...Object.fromEntries(SL_N.map((n, i) => [n, { r: [[0, Z], [1.3, x0(SL_UP[i]), 'io'], [1.5, x0(SL_DOWN[i]), 'hit'], [1.62, x0(SL_BOUNCE[i]), 'snap'], [1.8, x0(SL_DOWN[i]), 'io'],
      [4.5, x0(SL_DOWN[i]), 'lin'], [5.3, x0(zeros[i]), 'io']] }])),
    tailFin: { r: [[0, Z], [1.3, [0, 18, 0], 'io'], [1.5, [0, -10, 0], 'hit'], [2.2, [0, 6, 0], 'io'], [4.5, [0, -4, 0], 'io'], [5.3, Z, 'io']] },
    neck2: { r: [[0, Z], [1.3, [-8, 0, 0], 'io'], [1.5, [6, 0, 0], 'hit'], [2.0, Z, 'io']] },
    jaw: { r: [[0, Z], [1.3, [40, 0, 0], 'io'], [1.6, [22, 0, 0], 'io'], [5.3, Z, 'io']] },
  });
  out.slam.override_previous_animation = false;

  // ── 2026-12-26 세계뱀의 낙하 (사용자 "다른 보스도 광역으로 때리는 기믹 모션 같은것들 넣어줘") ─────────
  // 솟구침 (tower — 2.4초, 끝 자세 유지): 몸을 물 위로 높이 들어 목을 곧게 하늘로 세움 → 머리를 숙여 섬을 내려다봄 · 입을 벌림 · 귀 지느러미를 활짝 → 끝까지 일렁임
  const TOWER = ABS([-84, -94, -98, -100, -34]);
  out.tower = {
    ...act2(K, 2.4, {
      ...neckKeys([[0, [0, 0, 0, 0, 0]], [0.9, TOWER, 'out'], [1.4, TOWER.map((v, i) => v + (i === 4 ? 6 : i === 2 ? -2 : 0)), 'io'], [1.9, TOWER.map((v, i) => v + (i === 4 ? -4 : 0)), 'io'],
        [2.4, TOWER, 'io']]),
      body: { p: [[0, Z], [0.9, [0, 36, 0], 'out'], [1.6, [0, 39, 0], 'io'], [2.4, [0, 37, 0], 'io']] },
      jaw: { r: [[0, Z], [0.9, [46, 0, 0], 'io'], [1.6, [52, 0, 0], 'io'], [2.4, [48, 0, 0], 'io']] },
      rightFrill: { r: [[0, Z], [0.9, [0, -32, -12], 'io'], [2.4, [0, -30, -12], 'lin']] },
      leftFrill: { r: [[0, Z], [0.9, [0, 32, 12], 'io'], [2.4, [0, 30, 12], 'lin']] },
    }), loop: 'hold_on_last_frame',
  };
  // 쓰러짐 (fall — 1.8초, 0.25초에 땅을 침): 솟구친 자세에서 앞으로 무너지듯 내리꽂아 섬 위에 목을 길게 눕힘 (머리는 땅에) → 1.3초까지 그대로 → 돌아옴
  const FALL = ABS([-6, 4, 10, 14, 22]);
  out.fall = act2(K, 1.8, {
    ...neckKeys([[0, TOWER], [0.25, FALL, 'hit'], [0.35, FALL.map((v, i) => v + (i === 4 ? -6 : 0)), 'snap'], [1.3, FALL, 'lin'], [1.8, [0, 0, 0, 0, 0], 'io']]),
    body: { p: [[0, [0, 37, 0]], [0.25, [0, 4, 0], 'hit'], [0.4, [0, 6, 0], 'snap'], [1.3, [0, 3, 0], 'lin'], [1.8, Z, 'io']] },
    jaw: { r: [[0, [48, 0, 0]], [0.25, [20, 0, 0], 'hit'], [1.3, [16, 0, 0], 'lin'], [1.8, Z, 'io']] },
    rightFrill: { r: [[0, [0, -30, -12]], [0.3, [0, 14, 6], 'snap'], [1.8, Z, 'io']] },
    leftFrill: { r: [[0, [0, 30, 12]], [0.3, [0, -14, -6], 'snap'], [1.8, Z, 'io']] },
  });
  return out;
}

// ── 소품 ──────────────────────────────────────────────────────────────
// 세계 고리 (rpg:prop_jorm_ring, 크기 1): 가운데 둘레 반지름 RR (21.5칸) 에 몸 마디 36 (8.333° 마다, 틈 = 앞 60°) — 지금 고리와 같은 뼈대 · 같은 constrict
//   (반지름 rpg:radius 로 마디를 안쪽으로 옮기고 길이를 줄임, 나올 때 0.8초 솟음). 마디 = PC 몸 마디 (청록 비늘 · 배 · 비늘판 · 등줄기 · 빛나는 볏 · 뿔 가시 · 발광점) × 0.7
// 허물 (rpg:prop_jorm_skin, 크기 0.7 — 보스와 같음): 꼬리 일곱 마디 (tail3 ~ tail9) 를 벗은 허물 색으로 (빛나지 않음), 가운데 마디가 원점
const RR = 344, RING_N = 36;
function ringSeg(K, i) {
  // 2026-12-21 새 몸 마디와 같게 (캔버스 b-jormungandr.js seg — 사용자 "패턴하고 연출에서도 모댈 바꾸고"): 길이 방향이 x (고리의 접선) 인 마디.
  //   몸통은 모서리를 두 번 깎은 둥근 단면 (큐브 셋) · 배 비늘판 · 등 판 둘 · 등줄기 · 지느러미 볏 · 볏 가시 · 양옆 발광점 셋 (엇갈림)
  //   z 가 작은 쪽 (zc - w / 2) = 고리 바깥, 큰 쪽 = 안 (싸움터를 보는 쪽 — 네 마디마다 따개비)
  const C = K.C, L = 56, w = 22, h = 20, fin = 10, half = Math.ceil(L / 2), b = 3, sw = 7, sx = 2;
  const zc = -RR, x0 = -L / 2, top = h;
  const out = [
    C([x0 + 1, 3 + b, zc - w / 2], [L - 2, h - 3 - 2 * b, w], 'scale'), C([x0, 3, zc - w / 2 + b], [L, h - 3, w - 2 * b], 'scale'),
    C([x0 + 0.5, 3 + b / 2, zc - w / 2 + b / 2], [L - 1, h - 3 - b, w - b], 'scale'),
    C([x0 + 0.5, 0, zc - w / 2 + 1.75], [L - 1, 6, w - 3.5], 'belly'),
    C([x0 + 1.5, top - 1, zc + sx], [L - 3, 3, sw], 'plate'), C([x0 + 1.5, top - 1, zc - sx - sw], [L - 3, 3, sw], 'plate'),
    C([x0 + 0.5, top - 1, zc - 2.5], [L - 1, 3, 5], 'ridge'),
    C([x0 + 2, top + 1, zc - 0.5], [half - 1, fin, 1], 'fin'), C([x0 + 1 + half, top + 1, zc - 0.5], [L - half - 2, Math.max(2, Math.round(fin * 0.55)), 1], 'fin'),
    K.spike([x0 + 0.5, top + 1, zc - 1.5], fin + 4, [0, 0, -26], 'horn', 3),
    ...[1, -1].flatMap(sd => {
      const z = sd > 0 ? zc + w / 2 - 0.5 : zc - w / 2 - 0.5;
      return [C([x0 + half - 1.5, Math.round(h * 0.5), z], [3, 2, 1], 'spot'), C([x0 + 1.5, Math.round(h * 0.72), z], [2, 1.5, 1], 'spot'),
        C([x0 + L - 3.5, Math.round(h * 0.3), z], [2, 1.5, 1], 'spot')];
    }),
  ];
  // 마디마다 같은 자리의 큐브는 텍스처 자리를 함께 씀 (uk — 36 마디가 한 벌)
  //   끝면 (x 쪽) 은 그늘을 굽지 않음: 이웃 마디와 비스듬히 겹쳐 안쪽으로 뚫고 나온 끝면이 검은 줄로 보였음
  const shared = out.flat(3).map((c, j) => ({ ...c, uk: `rs${j}`, aoOff: ['right', 'left'] }));
  // 따개비 (네 마디마다 · 안쪽 옆구리 — 몸 마디 barn 과 같은 꼴)
  if (i % 4 === 1) {
    const xb = x0 + Math.round(L * 0.3), zi = zc + w / 2 - 1;
    shared.push(...[C([xb, top - 8, zi], [3, 3, 2.5], 'barn'), C([x0 + Math.round(L * 0.55), top - 4, zi], [2, 2, 2], 'barn'),
      C([xb + 0.5, top - 7.5, zi + 2.5], [2, 2, 0.5], 'barnD')].map((c, j) => ({ ...c, uk: `rb${j}` })));
  }
  // 고리 끝 (틈의 꼬리 쪽): 세운 꼬리 지느러미
  if (i === RING_N - 1) shared.push(C([L / 2 - 2, 4, zc - 0.5], [16, 20, 1], 'fin'), C([L / 2 - 2, 23, zc - 1], [16, 2, 2], 'horn'));
  return shared;
}

export function props(K, mob0) {
  const mob = { ...mob0, bones: bones(K, mob0) };
  const ringBones = [{ name: 'ring', pivot: [0, 0, 0], cubes: [] }];
  for (let k = 0; k < RING_N; k++) {
    ringBones.push({ name: `r${k}`, parent: 'ring', pivot: [0, 0, 0], cubes: [], rot: [0, +(34.167 + k * 8.3333).toFixed(3), 0] });
    ringBones.push({ name: `s${k}`, parent: `r${k}`, pivot: [0, 0, -RR], cubes: ringSeg(K, k) });
  }
  const rise = '(math.min(1, q.life_time / 0.8) - 1) * 32';
  const ring = {
    id: 'jorm_ring', name: '요르문간드의 고리', title: '', scale: 1, pal: mob.pal, glow: mob.glow, mats: mob.mats, bones: ringBones,
    ao: mob.ao, faceUV: true,   // 2026-12-21 보스와 같은 굽기 그늘 · 면마다 배치
    anims: {
      constrict: { loop: true, bones: Object.fromEntries(Array.from({ length: RING_N }, (_, k) => [`s${k}`, {
        position: [0, rise, "(21.5 - q.property('rpg:radius')) * 16"], scale: ["math.max(0.12, q.property('rpg:radius') / 21.5)", 1, 1],
      }])) },
    },
  };
  // 허물: tail3 ~ tail9 의 큐브를 허물 재질로, 가운데 (tail6) 를 원점으로
  const SKIN = { scale: 'skin', belly: 'skinBelly', plate: 'skinPlate', ridge: 'skinPlate', fin: 'skinFin', horn: 'skinHorn', spot: 'skinFin', barn: 'skinPlate', barnD: 'skinHorn' };
  const src = ['tail3', 'tail4', 'tail5', 'tail6', 'tail7', 'tail8', 'tail9'].map(n => mob.bones.find(b => b.name === n));
  const z0 = src[3].pivot[2] + 10, y0 = 0;
  const mv = c => ({ ...c, m: SKIN[c.m] || 'skin', o: [c.o[0], c.o[1] - y0, c.o[2] - z0], ...(c.p ? { p: [c.p[0], c.p[1] - y0, c.p[2] - z0] } : {}) });
  const skinBones = [{ name: 'root', pivot: [0, 0, 0], cubes: [] }];
  src.forEach((b, k) => skinBones.push({ name: `k${k + 1}`, parent: k ? `k${k}` : 'root', pivot: [0, b.pivot[1], b.pivot[2] - z0], cubes: b.cubes.map(mv) }));
  const T2 = 'q.life_time';
  const skin = {
    id: 'jorm_skin', name: '요르문간드의 허물', title: '', scale: 1, pal: mob.pal, glow: '', ao: mob.ao,
    faceUV: true,   // 2026-12-21 보스와 같이 면마다 배치 (둥근 마디로 큐브가 늘어도 512×256 안에)
    mats: {
      skin: K.mat('#b9d2c4', 'scale', { light: '#ffffff', dark: '#3c5248' }),
      skinBelly: K.mat('#dccfa6', 'belly', { light: '#fffbe8' }),
      skinPlate: K.mat('#a3bfb1', 'shell', { light: '#f4fff8', dark: '#33463e' }),
      skinFin: K.mat('#9fc2b8', 'membrane', { light: '#ffffff', dark: '#2c4a44' }),
      skinHorn: K.mat('#cfc6aa', 'bone'),
    },
    bones: skinBones,
    anims: {
      // 떠다님: 물결 따라 출렁 (마디마다 늦게) + 위아래
      float: { loop: true, bones: {
        root: { position: [0, `math.sin(${T2} * 70) * 0.8`, 0], rotation: [0, 0, `math.sin(${T2} * 45) * 2`] },
        ...Object.fromEntries(Array.from({ length: 7 }, (_, k) => [`k${k + 1}`, { rotation: [`math.sin(${T2} * 90 - ${k * 45}) * 3`, `math.sin(${T2} * 60 - ${k * 38}) * 4`, 0] }])),
      } },
      // 벗겨져 나옴 (1초): 물 밑에서 떠오르며 펴짐
      appear: { animation_length: 1.0, bones: {
        root: { position: { '0.0': [0, -26, 0], '0.6': [0, 2, 0], '1.0': [0, 0, 0] } },
        ...Object.fromEntries(Array.from({ length: 7 }, (_, k) => [`k${k + 1}`, { rotation: { '0.0': [0, (k % 2 ? 1 : -1) * 18, 0], '0.7': [0, 0, 0], '1.0': [0, 0, 0] } }])),
      } },
    },
  };
  return [ring, skin];
}
