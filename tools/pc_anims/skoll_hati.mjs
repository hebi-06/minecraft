// 스콜과 하티 (PC) 게임 동작 · 상태 텍스처 (2026-12-04).
//
// 좌우: 캔버스 좌표 (블록벤치 화면 — 오른쪽 +x = 하티) 는 내보내기 (pc-export geoJson) 가 베드락 좌표 (x 뒤집기) 로 바꾸므로 게임에서도 하티가 몸 오른쪽
//   (모듈 BossSkoll: 스콜 = 왼쪽 머리, 하티 = 오른쪽 · 잠든 머리 쪽 옆구리 약점) — 동작 값 (회전 · 위치) 은 캔버스와 같은 베드락 규칙이라 그대로 씀.
//
// 동작 (모듈이 부르는 이름): idle · stride (rpg:gait) · sun_up (낮: 하티가 잠듦) · moon_up (밤: 스콜이 잠듦) · both_up (황혼: 둘 다 깨어 으르렁) · hurt
//   · bite_sun / bite_moon (물어뜯기 0.7초 타격 — 그 머리만) · howl (울부짖음 1.6초 — 캔버스 포효) · wheel (태양 바퀴: 1.6초 모아 4.3초)
//   · pounce (도약: 1.1초 웅크림 → 뛰어오름, 끝 = AIR 그대로) · hunt (달빛 사냥 0.9초 → AIR) · leap (심판 · 등장 0.3초 → AIR) · land (AIR → 내려앉아 묾)
//   · judge (심판: 두 머리가 하늘로 울부짖음 — 끝 자세 그대로) · rest (심판 끝 → 쉼) · winded (지침 2초) · tired (일식을 멈춤 — 지침 5초)
//   · aim (선돌 튕기기 질주: 웅크려 노려봄 1초 → CROUCH) · dash (질주 0.8초 CROUCH → CROUCH) · kick (선돌 차기 0.4초) · pant (숨 고르기 1.5초)
//   · eclipse (일식: 두 머리가 하늘로 10초 울부짖음 → 10초에 내리꽂음)
import { act2, retime } from './kit.mjs';

export const REPLACE = ['pounce'];

// 상태 텍스처 (렌더 컨트롤러 Array.phase: 0 낮 = day · 1 밤 = night · 2 황혼 = 기본): 잠든 머리의 눈은 감기고 갈기 · 뿔 · 왕관의 빛이 꺼짐
export function variants(K) {
  const hatiSleeps = {
    eyeH: K.mat('#aab4c4', 'smooth', { dark: '#3a4a68', light: '#ffffff' }),
    frost: K.mat('#7d9cb4', 'fire', { dark: '#2a3a58', light: '#c4d8e8' }),
    moon: K.mat('#9aa8b8', 'smooth', { dark: '#3a4a68', light: '#dde6f0' }),
    moonTip: K.mat('#8a9cb0', 'smooth', { dark: '#3a4a68', light: '#d0dcea' }),
  };
  const skollSleeps = {
    eyeS: K.mat('#4a4042', 'smooth', { dark: '#050304', light: '#8a7a76' }),
    flame: K.mat('#8a4a2a', 'fire', { dark: '#2a0e04', light: '#c07a4a' }),
  };
  return { day: hatiSleeps, night: skollSleeps };
}

const T = 'q.life_time';
const SIDES = ['right', 'left'];

export default function (K, mob) {
  const Z = K.Z;
  const B = mob.bones;
  const canvas = mob.anims;
  const raw = {};
  const flip = K.flip;
  const late = K.late;
  // 다리 발 고정 (캔버스 SH_LEGS 와 같음): 앞발 · 뒷발을 땅의 제자리에 — move = 발 자리 옮기기 열쇠 (뛰어오름)
  const LEGS = (fmove, hmove) => [1, -1].flatMap(sx => {
    const s = sx > 0 ? 'right' : 'left';
    return [
      { thigh: `${s}FrontLeg`, shin: `${s}FrontShin`, foot: `${s}FrontPaw`, at: [12 * sx, 11, -36], ax: [[`${s}FrontLeg`, 0], [`${s}FrontShin`, 0], [`${s}FrontLeg`, 2]], knee: [1, -1], ...(fmove ? { move: fmove } : {}) },
      { thigh: `${s}HindLeg`, shin: `${s}HindShin`, foot: `${s}HindFoot`, at: [12 * sx, 18, 31], ax: [[`${s}HindLeg`, 0], [`${s}HindShin`, 0], [`${s}HindLeg`, 2]], knee: [1, 1], ...(hmove ? { move: hmove } : {}) },
    ];
  });
  // 몸 열쇠 (r · p) + 발 고정을 함께 넣은 동작
  const withLegs = (len, body, rest, fmove, hmove, o = {}) => act2(K, len, { body, ...K.plant(B, len, { body }, LEGS(fmove, hmove)), ...rest }, o);
  const tails = (ks, d = 0.06) => ({ rightTail1: { r: late(ks, d) }, leftTail1: { r: late(flip(ks), d + 0.03) }, rightTail3: { r: late(ks, d + 0.1, 0.7) }, leftTail3: { r: late(flip(ks), d + 0.12, 0.7) } });

  // ── 걸음 (늘 켜 둠, 무게 rpg:gait): 캔버스 걷기를 시간으로 (모듈이 옮기는 몸 — 걸은 거리가 늘지 않음). 걸음 빠르기 초당 4칸 ≈ 한 걸음 0.85초 ──
  raw.stride = JSON.parse(JSON.stringify(canvas.walk).replace(/q\.modified_distance_moved \* 24/g, `${T} * 420`).replace(/q\.modified_move_speed/g, '1'));

  // ── 맞음 (늘 켜 둠): 두 목 · 머리 움찔 ──
  const F = 'math.pow(q.hurt_time / 10, 2)';
  raw.hurt = { loop: true, bones: {
    rightNeck: { rotation: [`-${F} * 5`, `${F} * 3`, 0] }, leftNeck: { rotation: [`-${F} * 5`, `-${F} * 3`, 0] },
    rightHead: { rotation: [`-${F} * 8`, 0, `${F} * 4`] }, leftHead: { rotation: [`-${F} * 8`, 0, `-${F} * 4`] },
    body: { rotation: [`-${F} * 2`, 0, 0] },
  } };

  // ── 낮밤 자세 (늘 켜 둠, 무게 = 속성): 잠든 머리는 고개를 떨구고 숨을 쉼 (턱 닫음) · 깬 머리는 고개를 듦 ──
  const sleep = s => ({
    [`${s}Neck`]: { rotation: [`42 + math.sin(${T} * 50) * 1.5`, s === 'right' ? -10 : 10, 0] },
    [`${s}Head`]: { rotation: [`16 + math.sin(${T} * 50 - 40) * 1.2`, 0, s === 'right' ? 6 : -6] },
    [`${s}Jaw`]: { rotation: [-10, 0, 0] },
  });
  const alert = s => ({ [`${s}Neck`]: { rotation: [-6, 0, 0] }, [`${s}Head`]: { rotation: [-4, 0, 0] } });
  raw.sun_up = { loop: true, bones: { ...sleep('right'), ...alert('left') } };
  raw.moon_up = { loop: true, bones: { ...sleep('left'), ...alert('right') } };
  raw.both_up = { loop: true, bones: {
    rightNeck: { rotation: [-9, 0, 0] }, leftNeck: { rotation: [-9, 0, 0] },
    rightHead: { rotation: [-6, 0, 0] }, leftHead: { rotation: [-6, 0, 0] },
    rightJaw: { rotation: [`7 + math.sin(${T} * 260) * 2`, 0, 0] }, leftJaw: { rotation: [`7 + math.sin(${T} * 260 + 90) * 2`, 0, 0] },
    leftCrown: { position: [0, `math.sin(${T} * 520) * 0.6`, 0] },
  } };

  // ── 물어뜯기 (평타 — 모듈 windup 14틱 = 0.7초 타격): 캔버스 번갈아 물기의 그 머리 차례를 0.7초 타격으로 ──
  const biteOf = (s) => {
    const R = s === 'right';
    const sg = R ? 1 : -1;
    // 캔버스: 스콜 (왼쪽) 몸 r [8, -8] · p [-2, …] / 하티 (오른쪽) 몸 r [8, 8] · p [2, …]
    const body = {
      r: [[0, Z], [0.4, [-3, -6 * sg, 0], 'io'], [0.7, [8, 8 * sg, 0], 'hit'], [0.8, [7, 7 * sg, 0], 'snap'], [1.3, Z, 'io']],
      p: [[0, Z], [0.4, [0, -1, 4], 'io'], [0.7, [2 * sg, -4, -4], 'hit'], [0.8, [1.5 * sg, -3.5, -3.5], 'snap'], [1.3, Z, 'io']],
    };
    const NK = [[0, Z], [0.4, [-16, 4 * sg, 0], 'io'], [0.7, [57.6, 8 * -sg, 0], 'hit'], [0.8, [54.6, 7 * -sg, 0], 'snap'], [0.98, [8, 0, 0], 'io'], [1.3, Z, 'io']];
    const HD = [[0, Z], [0.4, [-14, 0, 0], 'io'], [0.7, [-32.8, 0, 0], 'hit'], [0.75, [-31.8, 8 * -sg, 0], 'snap'], [0.8, [-31.8, -6 * -sg, 0], 'io'],
      [0.85, [-32.8, 3 * -sg, 0], 'io'], [0.98, [-8, 0, 0], 'io'], [1.3, Z, 'io']];
    const JW = [[0, Z], [0.4, [26, 0, 0], 'io'], [0.62, [30, 0, 0], 'lin'], [0.7, [-10, 0, 0], 'hit'], [0.88, [-8, 0, 0], 'lin'], [1.02, [6, 0, 0], 'out'], [1.3, Z, 'io']];
    const o = R ? 'left' : 'right';
    const lean = [[0, Z], [0.5, [-5, 6 * sg, 0], 'io'], [1.3, Z, 'io']];
    const TB = [[0, Z], [0.4, [0, -10, 0], 'io'], [0.7, [0, 14, 0], 'snap'], [1.0, [0, -6, 0], 'io'], [1.3, Z, 'io']];
    return withLegs(1.3, body, {
      [`${s}Neck`]: { r: NK }, [`${s}Head`]: { r: HD }, [`${s}Jaw`]: { r: JW }, [`${o}Neck`]: { r: lean },
      ...tails(TB, 0.08),
    });
  };
  raw.bite_moon = biteOf('right');
  raw.bite_sun = biteOf('left');

  // ── 울부짖음 (낮밤 바뀜 1.2초 · 황혼 2초 · 사슬 · 등장): 캔버스 포효 (2.6초) 를 1.6초로 ──
  raw.howl = retime(canvas.roar, [[0, 0.4, 0, 0.6], [0.4, 1.2, 0.6, 2.0], [1.2, 1.6, 2.0, 2.6]], 1.6);

  // ── 태양 바퀴 (4.3초): 1.2초 스콜이 고개를 하늘로 젖혀 불을 모음 → 1.6초 앞으로 고개를 꺾어 포효 (햇살 줄기가 돎) → 3.8초까지 버팀 → 돌아옴 ──
  {
    const body = { r: [[0, Z], [1.2, [-8, 0, 0], 'io'], [1.6, [4, 0, 0], 'out'], [3.8, [3, 0, 0], 'lin'], [4.3, Z, 'io']],
      p: [[0, Z], [1.2, [0, 2, 3], 'io'], [1.6, [0, -3, -2], 'out'], [3.8, [0, -3, -2], 'lin'], [4.3, Z, 'io']] };
    const TR = [];
    for (let t = 1.7; t < 3.75; t += 0.15) TR.push([+t.toFixed(2), [0, 0.8 * (TR.length % 2 ? 1 : -1), 0], 'io']);
    raw.wheel = withLegs(4.3, body, {
      leftNeck: { r: [[0, Z], [1.2, [-34, 8, 0], 'io'], [1.6, [10, -4, 0], 'out'], [3.8, [8, -4, 0], 'lin'], [4.3, Z, 'io']] },
      leftHead: { r: [[0, Z], [1.2, [-30, 0, 0], 'io'], [1.6, [-6, 0, 0], 'out'], [3.8, [-6, 0, 0], 'lin'], [4.3, Z, 'io']] },
      leftJaw: { r: [[0, Z], [1.2, [22, 0, 0], 'io'], [1.6, [34, 0, 0], 'out'], [3.8, [30, 0, 0], 'lin'], [4.3, Z, 'io']] },
      leftCrown: { p: [[0, Z], [1.2, [0, 1.5, 0], 'io'], ...TR.map(([t, v]) => [t, [v[1] * 0.6, 1.2 + v[1], 0], 'io']), [3.8, [0, 1, 0], 'io'], [4.3, Z, 'io']] },
      rightNeck: { r: [[0, Z], [1.2, [-8, 6, 0], 'io'], [3.8, [-6, 4, 0], 'lin'], [4.3, Z, 'io']] },
      ...tails([[0, Z], [1.2, [20, 0, 0], 'io'], [3.8, [18, 0, 0], 'lin'], [4.3, Z, 'io']], 0.05),
    });
  }

  // ── 뛰어오름 (도약 · 달빛 사냥 · 심판/등장): c 초까지 웅크림 → j 초에 박참 (모듈이 이때부터 몸을 포물선으로 옮김) → j + 0.35 초에 AIR → len 까지 그대로 ──
  const AIR_R = [-8, 0, 0], AIR_P = [0, 8, -4], AIR_N = [14, 0, 0], AIR_H = [-10, 0, 0], AIR_J = [24, 0, 0], AIR_T = [30, 0, 0];
  const FAIR = [0, 20, -12], HAIR = [0, 12, 10];
  const jump = (len, c, j) => {
    const a = +(j + 0.35).toFixed(2);
    const body = {
      r: [[0, Z], [c, [7, 0, 0], 'io'], [j, [8, 0, 0], 'lin'], [+(j + 0.15).toFixed(2), [-14, 0, 0], 'out'], [a, AIR_R, 'io'], [len, AIR_R, 'lin']],
      p: [[0, Z], [c, [0, -14, 7], 'io'], [j, [0, -15, 8], 'lin'], [+(j + 0.15).toFixed(2), [0, 14, -4], 'out'], [a, AIR_P, 'io'], [len, AIR_P, 'lin']],
    };
    const fm = [[0, Z], [j, Z, 'lin'], [+(j + 0.1).toFixed(2), [0, 12, -6], 'out'], [+(j + 0.25).toFixed(2), [0, 24, -14], 'out'], [a, FAIR, 'io'], [len, FAIR, 'lin']];
    const hm = [[0, Z], [+(j + 0.02).toFixed(2), Z, 'lin'], [+(j + 0.15).toFixed(2), [0, 10, 8], 'out'], [a, HAIR, 'io'], [len, HAIR, 'lin']];
    const NK = [[0, Z], [c, [16, 0, 0], 'io'], [j, [18, 0, 0], 'lin'], [+(j + 0.15).toFixed(2), [-14, 0, 0], 'out'], [a, AIR_N, 'io'], [len, AIR_N, 'lin']];
    const HD = [[0, Z], [c, [-8, 0, 0], 'io'], [+(j + 0.15).toFixed(2), [-12, 0, 0], 'out'], [a, AIR_H, 'io'], [len, AIR_H, 'lin']];
    const JW = [[0, Z], [j, [10, 0, 0], 'io'], [a, AIR_J, 'io'], [len, AIR_J, 'lin']];
    const TL = [[0, Z], [c, [-12, 0, 0], 'io'], [+(j + 0.15).toFixed(2), [34, 0, 0], 'out'], [a, AIR_T, 'io'], [len, AIR_T, 'lin']];
    return withLegs(len, body, {
      rightNeck: { r: NK }, leftNeck: { r: flip(NK) }, rightHead: { r: HD }, leftHead: { r: flip(HD) }, rightJaw: { r: JW }, leftJaw: { r: JW },
      rightTail1: { r: TL }, leftTail1: { r: flip(TL) }, rightTail3: { r: TL.map(([t, v, e]) => [t, v.map(x => x * 0.6), e]) }, leftTail3: { r: flip(TL.map(([t, v, e]) => [t, v.map(x => x * 0.6), e])) },
    }, fm, hm);
  };
  raw.pounce = jump(1.7, 0.95, 1.1);
  raw.hunt = jump(1.4, 0.75, 0.9);
  raw.leap = jump(0.8, 0.2, 0.3);

  // ── 내려앉기 (1.0초): AIR → 0.15초 앞발이 땅에 닿으며 두 머리가 내리꽂아 묾 (하티 → 스콜 한 틱 늦게) → 충격을 받아 주저앉았다 일어섬 ──
  {
    const body = {
      r: [[0, AIR_R], [0.15, [10, 0, 0], 'in'], [0.3, [6, 0, 0], 'out'], [0.5, [2, 0, 0], 'io'], [1.0, Z, 'io']],
      p: [[0, AIR_P], [0.15, [0, -6, -4], 'in'], [0.3, [0, -9, -4], 'out'], [0.5, [0, -4, -3], 'io'], [1.0, Z, 'io']],
    };
    const NK = [[0, AIR_N], [0.15, [22, 0, 0], 'hit'], [0.3, [18, 0, 0], 'out'], [1.0, Z, 'io']];
    const HD = [[0, AIR_H], [0.15, [10, 0, 0], 'hit'], [1.0, Z, 'io']];
    const JW = [[0, AIR_J], [0.15, [-10, 0, 0], 'hit'], [0.4, [-8, 0, 0], 'lin'], [1.0, Z, 'io']];
    const TL = [[0, AIR_T], [0.2, [10, 0, 0], 'in'], [0.45, [-6, 0, 0], 'io'], [0.7, [2, 0, 0], 'io'], [1.0, Z, 'io']];
    raw.land = withLegs(1.0, body, {
      rightNeck: { r: NK }, leftNeck: { r: late(flip(NK), 0.05) }, rightHead: { r: HD }, leftHead: { r: late(flip(HD), 0.05) },
      rightJaw: { r: JW }, leftJaw: { r: late(JW, 0.05) },
      rightTail1: { r: TL }, leftTail1: { r: flip(TL) }, rightTail3: { r: late(TL, 0.06, 0.7) }, leftTail3: { r: late(flip(TL), 0.08, 0.7) },
    }, [[0, FAIR], [0.15, Z, 'in'], [1.0, Z, 'lin']], [[0, HAIR], [0.2, Z, 'in'], [1.0, Z, 'lin']]);
  }

  // ── 심판 (1.6초에 두 머리가 하늘로 울부짖는 자세 — HOWL 틀, 끝 자세 그대로) · 쉼 (그 자세에서 1.6초에 걸쳐 내려와 숨을 고름) ──
  const JB_R = [-7, 0, 0], JB_P = [0, 2, 0], JN = [-32, -6, 0], JH = [-40, 0, 0], JJ = [32, 0, 0], JT = [24, 0, 0];
  raw.judge = withLegs(1.6, { r: [[0, Z], [0.6, [-6, 0, 0], 'io'], [1.6, JB_R, 'lin']], p: [[0, Z], [0.6, [0, 2, 0], 'io'], [1.6, JB_P, 'lin']] }, {
    rightNeck: { r: [[0, Z], [0.6, [-30, -6, 0], 'io'], [1.6, JN, 'lin']] }, leftNeck: { r: flip([[0, Z], [0.7, [-30, -6, 0], 'io'], [1.6, JN, 'lin']]) },
    rightHead: { r: [[0, Z], [0.6, [-38, 0, 0], 'io'], [1.6, JH, 'lin']] }, leftHead: { r: [[0, Z], [0.7, [-38, 0, 0], 'io'], [1.6, JH, 'lin']] },
    rightJaw: { r: [[0, Z], [0.5, [30, 0, 0], 'io'], [1.6, JJ, 'lin']] }, leftJaw: { r: [[0, Z], [0.6, [30, 0, 0], 'io'], [1.6, JJ, 'lin']] },
    rightTail1: { r: [[0, Z], [0.6, JT, 'io'], [1.6, JT, 'lin']] }, leftTail1: { r: flip([[0, Z], [0.66, JT, 'io'], [1.6, JT, 'lin']]) },
  });
  const pantKeys = (t0, t1, lo, hi, step = 0.16) => { const o = []; let k = 0; for (let t = t0; t < t1 - 1e-6; t += step) o.push([+t.toFixed(2), [k++ % 2 ? lo : hi, 0, 0], 'io']); return o; };
  raw.rest = withLegs(1.6, { r: [[0, JB_R], [0.6, [3, 0, 0], 'io'], [1.6, Z, 'io']], p: [[0, JB_P], [0.6, [0, -3, 1], 'io'], [1.6, Z, 'io']] }, {
    rightNeck: { r: [[0, JN], [0.6, [16, 0, 0], 'io'], [1.6, Z, 'io']] }, leftNeck: { r: [[0, flip([[0, JN]])[0][1]], [0.6, [16, 0, 0], 'io'], [1.6, Z, 'io']] },
    rightHead: { r: [[0, JH], [0.6, [4, 0, 0], 'io'], [1.6, Z, 'io']] }, leftHead: { r: [[0, JH], [0.6, [4, 0, 0], 'io'], [1.6, Z, 'io']] },
    rightJaw: { r: [[0, JJ], ...pantKeys(0.5, 1.3, 10, 18), [1.6, Z, 'io']] }, leftJaw: { r: [[0, JJ], ...pantKeys(0.58, 1.3, 10, 18), [1.6, Z, 'io']] },
    rightTail1: { r: [[0, JT], [0.8, [-4, 0, 0], 'io'], [1.6, Z, 'io']] }, leftTail1: { r: [[0, flip([[0, JT]])[0][1]], [0.8, [-4, 0, 0], 'io'], [1.6, Z, 'io']] },
  });

  // ── 지침 (2초 · 5초): 몸을 낮추고 두 머리를 늘어뜨린 채 헐떡임 (턱이 빠르게 여닫힘) · 꼬리를 내림 ──
  const tiredOf = (len) => {
    const e = +(len - 0.4).toFixed(2);
    const body = { r: [[0, Z], [0.3, [8, 0, 0], 'io'], [e, [7, 0, 0], 'lin'], [len, Z, 'io']], p: [[0, Z], [0.3, [0, -8, 2], 'io'], [e, [0, -8, 2], 'lin'], [len, Z, 'io']] };
    const NK = [[0, Z], [0.3, [38, 0, 0], 'io'], [e, [36, 0, 0], 'lin'], [len, Z, 'io']];
    const HD = [[0, Z], [0.3, [12, 0, 0], 'io'], [e, [12, 0, 0], 'lin'], [len, Z, 'io']];
    const TL = [[0, Z], [0.3, [40, 0, 0], 'io'], [e, [38, 0, 0], 'lin'], [len, Z, 'io']];
    return withLegs(len, body, {
      rightNeck: { r: NK }, leftNeck: { r: flip(NK) }, rightHead: { r: HD }, leftHead: { r: HD },
      rightJaw: { r: [[0, Z], ...pantKeys(0.3, e, 12, 22), [len, Z, 'io']] }, leftJaw: { r: [[0, Z], ...pantKeys(0.38, e, 12, 22), [len, Z, 'io']] },
      rightTail1: { r: TL }, leftTail1: { r: flip(TL) },
    });
  };
  raw.winded = tiredOf(2.0);
  raw.tired = tiredOf(5.0);

  // ── 선돌 튕기기 질주: aim (1초 웅크려 노려봄 → CROUCH) → dash (0.8초 CROUCH → 두 번 박차는 질주 → CROUCH) → kick (0.4초 선돌을 뒷발로 참 → CROUCH)
  //    → pant (1.5초 CROUCH → 숨 고르기 → 제자리) ──
  const CR_R = [6, 0, 0], CR_P = [0, -10, 4], CR_N = [24, 0, 0], CR_H = [-12, 0, 0], CR_J = [8, 0, 0], CR_T = [10, 0, 0];
  const crouchRest = (ks) => ({
    rightNeck: { r: ks.n }, leftNeck: { r: flip(ks.n) }, rightHead: { r: ks.h }, leftHead: { r: flip(ks.h) }, rightJaw: { r: ks.j }, leftJaw: { r: ks.j },
    rightTail1: { r: ks.t }, leftTail1: { r: flip(ks.t) },
  });
  {
    const TRM = pantKeys(0.5, 1.0, 6, 10, 0.1);
    raw.aim = withLegs(1.0, { r: [[0, Z], [0.5, CR_R, 'io'], [1.0, CR_R, 'lin']], p: [[0, Z], [0.5, CR_P, 'io'], [1.0, CR_P, 'lin']] }, crouchRest({
      n: [[0, Z], [0.5, CR_N, 'io'], [1.0, CR_N, 'lin']], h: [[0, Z], [0.5, CR_H, 'io'], [1.0, CR_H, 'lin']],
      j: [[0, Z], ...TRM.map(([t, v]) => [t, v, 'io']), [1.0, CR_J, 'io']], t: [[0, Z], [0.5, CR_T, 'io'], [1.0, CR_T, 'lin']],
    }));
  }
  {
    // 두 번 박차기 (0.4초마다): 앞발을 멀리 뻗고 뒷발로 밀어냄, 몸이 앞뒤로 출렁
    const body = {
      r: [[0, CR_R], [0.1, [-5, 0, 0], 'out'], [0.3, [5, 0, 0], 'io'], [0.5, [-5, 0, 0], 'io'], [0.7, [5, 0, 0], 'io'], [0.8, CR_R, 'io']],
      p: [[0, CR_P], [0.1, [0, 3, -3], 'out'], [0.3, [0, -6, 1], 'io'], [0.5, [0, 3, -3], 'io'], [0.7, [0, -6, 1], 'io'], [0.8, CR_P, 'io']],
    };
    const fm = [[0, Z], [0.1, [0, 12, -18], 'out'], [0.3, [0, 3, 10], 'io'], [0.5, [0, 12, -18], 'io'], [0.7, [0, 3, 10], 'io'], [0.8, Z, 'io']];
    const hm = [[0, Z], [0.1, [0, 9, 16], 'out'], [0.3, [0, 5, -10], 'io'], [0.5, [0, 9, 16], 'io'], [0.7, [0, 5, -10], 'io'], [0.8, Z, 'io']];
    raw.dash = withLegs(0.8, body, crouchRest({
      n: [[0, CR_N], [0.1, [18, 0, 0], 'io'], [0.3, [28, 0, 0], 'io'], [0.5, [18, 0, 0], 'io'], [0.7, [28, 0, 0], 'io'], [0.8, CR_N, 'io']],
      h: [[0, CR_H], [0.4, [-16, 0, 0], 'io'], [0.8, CR_H, 'io']],
      j: [[0, CR_J], [0.4, [14, 0, 0], 'io'], [0.8, CR_J, 'io']],
      t: [[0, CR_T], [0.2, [40, 0, 0], 'out'], [0.6, [36, 0, 0], 'io'], [0.8, CR_T, 'io']],
    }), fm, hm);
    // 선돌 차기: 앞발로 버티고 몸을 숙여 뒷발로 선돌을 걷어참 → 웅크림
    raw.kick = withLegs(0.4, { r: [[0, CR_R], [0.12, [14, 0, 0], 'out'], [0.4, CR_R, 'io']], p: [[0, CR_P], [0.12, [0, -4, -4], 'out'], [0.4, CR_P, 'io']] }, crouchRest({
      n: [[0, CR_N], [0.12, [32, 0, 0], 'out'], [0.4, CR_N, 'io']], h: [[0, CR_H], [0.4, CR_H, 'lin']], j: [[0, CR_J], [0.12, [-6, 0, 0], 'snap'], [0.4, CR_J, 'io']],
      t: [[0, CR_T], [0.12, [-20, 0, 0], 'out'], [0.4, CR_T, 'io']],
    }), [[0, Z], [0.4, Z, 'lin']], [[0, Z], [0.06, [0, 6, 6], 'out'], [0.14, [0, 16, 22], 'snap'], [0.4, Z, 'io']]);
    raw.pant = withLegs(1.5, { r: [[0, CR_R], [0.3, [5, 0, 0], 'io'], [1.1, [4, 0, 0], 'lin'], [1.5, Z, 'io']], p: [[0, CR_P], [0.3, [0, -6, 2], 'io'], [1.1, [0, -5, 2], 'lin'], [1.5, Z, 'io']] },
      crouchRest({
        n: [[0, CR_N], [0.3, [22, 0, 0], 'io'], [1.1, [20, 0, 0], 'lin'], [1.5, Z, 'io']], h: [[0, CR_H], [0.3, [6, 0, 0], 'io'], [1.5, Z, 'io']],
        j: [[0, CR_J], ...pantKeys(0.2, 1.2, 10, 20), [1.5, Z, 'io']], t: [[0, CR_T], [0.4, [30, 0, 0], 'io'], [1.5, Z, 'io']],
      }));
  }

  // ── 일식 (11.2초): 1초 두 머리가 하늘로 젖혀 울부짖음 → 10초까지 버팀 (천천히 흔들림) → 10초에 몸을 내리꽂아 원판을 깨뜨림 → 돌아옴 ──
  {
    const hold = (v, amp, from, to, step = 1.0) => { const o = []; let k = 0; for (let t = from; t < to - 1e-6; t += step) o.push([+t.toFixed(2), v.map((x, i) => (i === 0 ? x + (k % 2 ? amp : -amp) : x)), 'io']), k++; return o; };
    const body = {
      r: [[0, Z], [1.0, [-9, 0, 0], 'io'], ...hold([-9, 0, 0], 1, 2.0, 9.9), [9.9, [-10, 0, 0], 'io'], [10.05, [10, 0, 0], 'hit'], [10.4, [8, 0, 0], 'out'], [11.2, Z, 'io']],
      p: [[0, Z], [1.0, [0, 3, 1], 'io'], [9.9, [0, 4, 1], 'lin'], [10.05, [0, -7, -3], 'hit'], [10.4, [0, -6, -3], 'out'], [11.2, Z, 'io']],
    };
    const EN = [-34, -8, 0], EH = [-40, 0, 0];
    const NK = [[0, Z], [1.0, EN, 'io'], ...hold(EN, 2, 2.0, 9.9), [9.9, [-36, -8, 0], 'io'], [10.05, [30, 0, 0], 'hit'], [10.4, [26, 0, 0], 'out'], [11.2, Z, 'io']];
    const HD = [[0, Z], [1.0, EH, 'io'], ...hold(EH, 2, 2.5, 9.9), [9.9, [-42, 0, 0], 'io'], [10.05, [10, 0, 0], 'hit'], [11.2, Z, 'io']];
    const JW = [[0, Z], [1.0, [32, 0, 0], 'io'], ...hold([32, 0, 0], 2, 1.5, 9.9, 0.5), [9.9, [34, 0, 0], 'io'], [10.05, [-6, 0, 0], 'hit'], [10.5, [-4, 0, 0], 'lin'], [11.2, Z, 'io']];
    const TL = [[0, Z], [1.0, [26, 0, 0], 'io'], [9.9, [26, 0, 0], 'lin'], [10.1, [40, 0, 0], 'out'], [11.2, Z, 'io']];
    raw.eclipse = withLegs(11.2, body, {
      rightNeck: { r: NK }, leftNeck: { r: late(flip(NK), 0.08) }, rightHead: { r: HD }, leftHead: { r: late(HD, 0.08) },
      rightJaw: { r: JW }, leftJaw: { r: late(JW, 0.1) },
      rightTail1: { r: TL }, leftTail1: { r: flip(TL) },
    });
  }

  // ── 2026-12-26 해와 달의 궤도 (orbit — 2.4초, 사용자 "다른 보스도 광역으로 때리는 기믹 모션 같은것들 넣어줘"): 몸을 낮추고 두 머리가 엇갈려 하늘로 —
  //   0.6초 스콜 (왼쪽) 이 해를 부르듯 높이 울부짖고 → 1.2초 하티 (오른쪽) 가 달을 부름 → 1.8초 둘이 함께 → 2.4초 돌아옴 ──
  {
    const UPN = [-34, -6, 0], UPH = [-36, 0, 0], UPJ = [34, 0, 0];
    const body = { r: [[0, Z], [0.5, [-6, 0, -3], 'io'], [1.1, [-6, 0, 3], 'io'], [1.8, [-8, 0, 0], 'io'], [2.4, Z, 'io']],
      p: [[0, Z], [0.5, [0, -3, 0], 'io'], [1.8, [0, -2, 0], 'lin'], [2.4, Z, 'io']] };
    raw.orbit = withLegs(2.4, body, {
      leftNeck: { r: flip([[0, Z], [0.6, UPN, 'out'], [1.2, [-20, -4, 0], 'io'], [1.8, UPN, 'io'], [2.4, Z, 'io']]) },
      leftHead: { r: [[0, Z], [0.6, UPH, 'out'], [1.2, [-20, 0, 0], 'io'], [1.8, UPH, 'io'], [2.4, Z, 'io']] },
      leftJaw: { r: [[0, Z], [0.6, UPJ, 'out'], [1.2, [12, 0, 0], 'io'], [1.8, UPJ, 'io'], [2.4, Z, 'io']] },
      rightNeck: { r: [[0, Z], [0.6, [-8, 4, 0], 'io'], [1.2, UPN, 'out'], [1.8, UPN, 'io'], [2.4, Z, 'io']] },
      rightHead: { r: [[0, Z], [0.6, [-6, 0, 0], 'io'], [1.2, UPH, 'out'], [1.8, UPH, 'io'], [2.4, Z, 'io']] },
      rightJaw: { r: [[0, Z], [0.6, [8, 0, 0], 'io'], [1.2, UPJ, 'out'], [1.8, UPJ, 'io'], [2.4, Z, 'io']] },
      ...tails([[0, Z], [0.6, [26, 0, 0], 'io'], [1.8, [24, 0, 0], 'lin'], [2.4, Z, 'io']], 0.05),
    });
  }

  // ── 2026-12-26 하늘 보기 (skygaze — 반복 2.0초, 하늘의 시계): 두 머리를 들어 하늘을 올려다보며 천천히 고개를 돌림 (해 · 달을 좇는 눈) ──
  raw.skygaze = { loop: true, animation_length: 2.0, bones: {
    rightNeck: { rotation: [`-24 + math.sin(${T} * 90) * 2`, `math.sin(${T} * 60) * 8`, 0] }, leftNeck: { rotation: [`-24 + math.sin(${T} * 90 + 60) * 2`, `-math.sin(${T} * 60 + 40) * 8`, 0] },
    rightHead: { rotation: [-26, `math.sin(${T} * 60) * 6`, 0] }, leftHead: { rotation: [-26, `-math.sin(${T} * 60 + 40) * 6`, 0] },
    rightJaw: { rotation: [`6 + math.sin(${T} * 180) * 2`, 0, 0] }, leftJaw: { rotation: [`6 + math.sin(${T} * 180 + 90) * 2`, 0, 0] },
  } };

  return raw;
}
