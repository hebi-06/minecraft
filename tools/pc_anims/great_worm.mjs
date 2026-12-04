// 거대 웜 (PC) 새 동작 (2026-12-04): 서버 모듈 BossWorm 이 부르는 이름 + 새 패턴 동작 + 맞음 층.
// 몸 모양 → 뼈 회전 계산은 캔버스 b-worm.js 와 같음 (마디마다 절대 기울기 Phi — 세로에서 앞으로 + · 옆 굽힘 Lat · 몸 방향 yaw · 몸 높이 y).
// 크기 1.0 기준 (16 px = 1블록): 몸통 휘두르기의 머리 반지름 약 8블록 (설정 sweep.radius 8), 덮치기 끝 약 5 · 7.5 · 9.2블록 (devour.reach 9.2).
//
// 모듈이 부르는 이름: slam (평타 — 1.00초에 내리찍음, 앞 약 4.5블록) · sweep (1.50 ~ 2.10초에 270° 쓸기) · dive (땅속으로, 유지) · emerge (솟구침 0.35초)
//   · strike (발밑에서 튀어나와 삼키고 들어감, 유지) · rear (삼키기 겨눔 2초) · lunge_near · lunge · lunge_far (덮치기 — 0.20초에 닿음)
//   · bulge (삼킨 배 — 반복, 다른 틀) · spit (뱉기 0.30초) · gag (구역질 2초) · quake (대지 분출 — 2.00 · 3.70초에 내리침) · rend (대지 가르기 — 1.50초에 내리침)
//   · acid (산성 뱉기 — 0.95초에 뱉음) · howl (포식자의 포효 — 높이 솟아 울부짖음) · hurt (늘 켜 둠)
import { act2, retime } from './kit.mjs';

// 캔버스 몸통 휘두르기 · 뱉기 · 솟구침을 모듈 시간으로 다시 씀
export const REPLACE = ['sweep', 'spit', 'emerge'];

const WL = [20, 19, 19, 18, 18, 17, 17, 16, 16, 15, 15], HL = 24;
const SLn = [...WL, HL], SW2 = [42, 41, 40, 39, 38, 37, 36, 35, 34, 33, 32, 44];
const REST = [-4, -6, -6, -4, 2, 12, 26, 44, 62, 80, 98, 116];
const SEGS = [...WL.map((_, k) => `seg${k + 1}`), 'head'];
const DEG = Math.PI / 180;
const io = u => 0.5 - 0.5 * Math.cos(Math.PI * Math.max(0, Math.min(1, u)));
const hitE = u => Math.max(0, Math.min(1, u)) ** 2;
const outE = u => 1 - (1 - Math.max(0, Math.min(1, u))) ** 3;
const lerpA = (a, b, u) => a.map((x, i) => x + (b[i] - x) * u);

// 캔버스의 모양 (b-worm.js)
const SL_W = [-6, -10, -14, -18, -22, -24, -22, -14, 0, 18, 40, 64];          // 젖혀 쳐듦
const SW_REAR = [-4, -8, -11, -14, -16, -16, -12, -4, 10, 28, 48, 70];      // 삼키기 겨눔
const SW_UP = [-2, -4, -5, -5, -3, 0, 4, 10, 16, 22, 28, 34];               // 삼키고 쳐듦
const SP_BACK = [-2, -5, -8, -10, -12, -12, -10, -4, 6, 20, 36, 54];        // 뱉기 전 젖힘
const SP_OUT = [0, 3, 8, 14, 22, 32, 44, 58, 72, 86, 100, 112];             // 뱉음
const UPRIGHT = [0, 0, 0, 0, 0, 0, 0, 0, 2, 5, 10, 18];
const RO_UP = [-4, -7, -9, -10, -9, -6, -2, 4, 10, 16, 20, 18];
const DEEP = -250;
// 새 모양 (tools/pc_anims 에서 앞 거리 · 땅 높이에 맞춰 풂 — 마디 관절이 땅 위 20px 넘게)
const SLAM_NEAR = [0, 0, 0, 5.5, 25.9, 55.4, 88.5, 120.6, 147.7, 166.6, 174.8, 175];   // 닫힌 턱 끝이 앞 약 4.5블록 땅
const REND_HIT = [0, 0, 7, 24.5, 48.6, 76.1, 103.9, 129.9, 151.9, 168.3, 177.9, 180];  // 약 5블록 (턱을 닫고 땅을 가름)
const LUNGE = {
  near: [0, 0, 7, 24.5, 48.6, 76.1, 103.9, 129.9, 151.9, 168.3, 177.9, 180],           // 벌린 입이 앞 약 5블록 땅 위
  mid: [4.4, 14, 27.7, 44.1, 62.1, 80.8, 99.2, 116.8, 133, 147.3, 159.2, 171.3],         // 약 7.5블록
  far: [13.7, 28.9, 43.2, 56.9, 70.3, 83.4, 96.3, 108.9, 121.4, 133.7, 145.9, 158],      // 약 9.2블록
};

export default function (K, mob) {
  const Z = K.Z;
  function wormPose(Phi, Lat) {
    const out = {};
    SEGS.forEach((n, k) => { out[n] = [+((Phi[k] - (k ? Phi[k - 1] : 0)) - (REST[k] - (k ? REST[k - 1] : 0))).toFixed(2), 0, Lat ? +Lat[k].toFixed(2) : 0]; });
    return out;
  }
  // 셋째 마디부터 땅 아래로 가는 마디는 세로 쪽으로 세움 (몸이 땅속으로 드나드는 동안 y < 0 은 그대로)
  function floorPhi(Phi, y0 = 0, tipL = 27) {
    let y = y0;
    return Phi.map((p, k) => {
      const L = SLn[k], h = SW2[k] / 2 + 3;
      const low = q => { const c = Math.cos(q * DEG), sn = Math.abs(Math.sin(q * DEG)); let v = Math.min(y, y + L * c) - h * sn; if (k === 11) v = Math.min(v, y + (L + tipL) * c - 4 * sn); return v; };
      if (k >= 2 && y0 >= 0 && low(p) < 0) { const st = p > 0 ? -0.25 : 0.25; for (let i = 0; i < 800 && low(p) < 0; i++) p += st; }
      y += L * Math.cos(p * DEG);
      return p;
    });
  }
  function wormTrack(len, at) {
    const tr = { body: { r: [], p: [] } };
    for (let i = 0; i <= Math.round(len / 0.05); i++) {
      const t = +(i * 0.05).toFixed(2), s = at(t), P = wormPose(floorPhi(s.Phi, s.y || 0, s.tipL ?? 27), s.Lat);
      for (const [b, v] of Object.entries(P)) (tr[b] || (tr[b] = { r: [] })).r.push([t, v, 'lin']);
      tr.body.r.push([t, [0, +(s.yaw || 0).toFixed(2), 0], 'lin']);
      tr.body.p.push([t, [0, +(s.y || 0).toFixed(2), 0], 'lin']);
    }
    return tr;
  }
  const petals = ks => ({
    frontPetal: { r: ks.map(([t, a, e]) => [t, [a, 0, 0], e]) }, backPetal: { r: ks.map(([t, a, e]) => [t, [-a, 0, 0], e]) },
    rightPetal: { r: ks.map(([t, a, e]) => [t, [0, 0, -a], e]) }, leftPetal: { r: ks.map(([t, a, e]) => [t, [0, 0, a], e]) },
  });
  // 굴 둘레 흙덩이가 튐 (내려칠 때)
  const rubbleHop = (t0, k = 1) => Object.fromEntries(Array.from({ length: 8 }, (_, i) => [`rubble${i + 1}`, {
    r: [[0, Z], [t0, Z, 'lin'], [t0 + 0.05, [(-4 - (i % 3)) * k, 0, 0], 'out'], [t0 + 0.2, [1 * k, 0, 0], 'io'], [t0 + 0.35, Z, 'io']],
  }]));
  const merge = (...xs) => {
    const o = {};
    for (const x of xs) for (const [b, ch] of Object.entries(x)) {
      if (!o[b]) { o[b] = { ...ch }; continue; }
      // 같은 뼈 · 같은 열쇠 목록이 겹치면 시간 순으로 이어 붙임 (흙덩이 튐 두 번)
      for (const c of ['r', 'p', 's']) if (ch[c]) o[b][c] = o[b][c] ? [...o[b][c], ...ch[c].filter(k => k[0] > o[b][c][o[b][c].length - 1][0])] : ch[c];
    }
    return o;
  };
  const out = {};

  // ── 머리 내려찍기 (평타, 1.9초 — 1.00초에 앞 약 4.5블록 땅을 내리찍음) ──
  // 0.15~0.7 몸을 젖혀 머리를 쳐듦 (턱을 벌려 으르렁) → 0.7~0.8 버팀 (턱을 닫음) → 0.8~1.0 위에서 고리처럼 넘어와 내리꽂음 → 1.0~1.15 튐 → 1.9 제자리
  out.slam = act2(K, 1.9, merge(wormTrack(1.9, t => {
    let Phi;
    if (t <= 0.15) Phi = REST;
    else if (t <= 0.7) Phi = REST.map((p, k) => p + (SL_W[k] - p) * io((t - 0.15 - 0.012 * (11 - k)) / 0.45));
    else if (t <= 0.8) Phi = SL_W;
    else if (t <= 1.0) Phi = SL_W.map((p, k) => p + (SLAM_NEAR[k] - p) * hitE((t - 0.8) / 0.2));
    else if (t <= 1.15) Phi = SLAM_NEAR.map((p, k) => p - (k >= 8 ? (k - 7) * 2.5 : 0) * Math.sin(Math.PI * (t - 1.0) / 0.15));
    else Phi = SLAM_NEAR.map((p, k) => p + (REST[k] - p) * io((t - 1.15 - 0.02 * (11 - k)) / 0.55));
    return { Phi };
  }), petals([[0, 0], [0.3, 0, 'lin'], [0.6, 20, 'io'], [0.75, 20, 'lin'], [0.85, -3, 'in'], [1.3, -3, 'lin'], [1.9, 0, 'io']]), rubbleHop(1.0)));

  // ── 몸통 휘두르기: 캔버스 휘두르기 (1.0 ~ 2.0초 쓸기) 를 모듈 예고 1.5초 · 쓸기 0.6초 (1.50 ~ 2.10초) 로 ──
  out.sweep = retime(mob.anims.sweep, [[0, 1.5, 0, 1.0], [1.5, 2.1, 1.0, 2.0], [2.1, 3.3, 2.0, 3.2]], 3.3);

  // ── 잠수 (1.0초, 유지): 캔버스 잠수를 1초에 — 곧게 서서 떨며 굴로 ──
  out.dive = { ...retime(mob.anims.burrow, [[0, 0.3, 0, 0.45], [0.3, 1.0, 0.45, 2.2]], 1.0), loop: 'hold_on_last_frame' };
  // ── 솟구침 (1.6초): 0.35초에 굴 밖으로 (모듈이 부를 때 피해) → 비명 → 제자리 ──
  out.emerge = retime(mob.anims.emerge, [[0, 0.35, 0.15, 0.6], [0.35, 1.6, 0.6, 1.8]], 1.6);

  // ── 발밑에서 튀어나와 삼킴 (진동 감지, 1.4초, 유지): 땅속 → 0.25초 입을 벌려 높이 튀어나옴 → 0.4초 닫음 → 1.4초 다시 땅속 ──
  out.strike = { ...act2(K, 1.4, merge(wormTrack(1.4, t => {
    if (t <= 0.25) return { Phi: UPRIGHT, y: DEEP + (DEEP * -1 + 8) * outE(t / 0.25), tipL: 0 };
    if (t <= 0.6) return { Phi: lerpA(UPRIGHT, SW_UP, io((t - 0.25) / 0.35)), y: 8 * (1 - io((t - 0.25) / 0.35)) };
    return { Phi: lerpA(SW_UP, UPRIGHT, io((t - 0.6) / 0.25)), y: DEEP * hitE((t - 0.6) / 0.8) };
  }), petals([[0, 60], [0.25, 62, 'lin'], [0.4, -3, 'hit'], [1.4, -3, 'lin']]))), loop: 'hold_on_last_frame' };

  // ── 삼키기 겨눔 (2.0초): 몸을 젖혀 머리를 들고 턱 넷을 활짝 벌림 → 대상 쪽으로 머리를 흔들며 노림 (끝 모양 = 덮치기 시작) ──
  out.rear = act2(K, 2.0, merge(wormTrack(2.0, t => {
    const u = io((t - 0.1) / 0.5), w = t > 0.6 ? Math.sin((t - 0.6) * Math.PI * 2.2) * Math.min(1, (t - 0.6) / 0.3) : 0;
    return { Phi: lerpA(REST, SW_REAR, u).map((p, k) => p + (k >= 8 ? w * (k - 7) * 1.5 : 0)), Lat: SEGS.map((_, k) => (k >= 6 ? w * (k - 5) * 1.2 : 0)) };
  }), petals([[0, 0], [0.15, 0, 'lin'], [0.6, 55, 'out'], [2.0, 55, 'lin']])));

  // ── 덮치기 (0.9초 — 0.20초에 닿아 0.25초에 턱을 닫음): 겨눈 모양 → 대상 위로 내리덮음 → 삼키고 쳐듦 → 제자리 쪽으로 ──
  for (const [name, key] of [['lunge_near', 'near'], ['lunge', 'mid'], ['lunge_far', 'far']]) {
    const L = LUNGE[key];
    out[name] = act2(K, 0.9, merge(wormTrack(0.9, t => {
      if (t <= 0.2) return { Phi: lerpA(SW_REAR, L, hitE(t / 0.2) * 0.5 + io(t / 0.2) * 0.5), tipL: 0 };
      if (t <= 0.3) return { Phi: L, tipL: 0 };
      return { Phi: lerpA(L, SW_UP, io((t - 0.3) / 0.45)).map((p, k) => p + (REST[k] - SW_UP[k]) * io((t - 0.75) / 0.15)) };
    }), petals([[0, 55], [0.18, 58, 'lin'], [0.26, -3, 'hit'], [0.4, 0, 'out'], [0.9, 0, 'lin']]), rubbleHop(0.2, 0.6)));
  }

  // ── 삼킨 배 (반복 1.2초 — 다른 틀에서 겹침): 몸 가운데 마디가 부풀어 꿈틀 (삼킨 사람이 든 덩이) ──
  out.bulge = {
    loop: true, animation_length: 1.2,
    bones: Object.fromEntries([3, 4, 5, 6, 7].map(k => {
      const ph = (k - 3) * 40, a = [0.1, 0.2, 0.26, 0.2, 0.12][k - 3];
      const s = `1 + ${a} * (0.75 + 0.25 * math.sin(q.anim_time * 300 - ${ph}))`;
      return [`seg${k + 1}`, { scale: [s, 1, s] }];
    })),
  };

  // ── 뱉기 (1.0초 — 0.30초에 뱉음): 캔버스 뱉기의 젖힘 · 내밂만 ──
  out.spit = retime(mob.anims.spit, [[0, 0.15, 0.4, 0.65], [0.15, 0.3, 0.65, 0.85], [0.3, 1.0, 0.85, 1.6]], 1.0);

  // ── 구역질 (2.0초): 머리를 숙이고 몸을 꺾으며 꿀럭꿀럭 (턱이 벌어졌다 닫힘) → 제자리 ──
  {
    const DROOP = [-2, -3, -3, 0, 6, 16, 30, 48, 68, 90, 112, 134];
    out.gag = act2(K, 2.0, merge(wormTrack(2.0, t => {
      const u = Math.min(io(t / 0.35), io((2.0 - t) / 0.5));
      const heave = Math.max(0, Math.sin(t * Math.PI * 3.5)) * u;
      return { Phi: lerpA(REST, DROOP, u).map((p, k) => p - heave * (k >= 6 ? (k - 5) * 3 : 0)), Lat: SEGS.map((_, k) => Math.sin(t * 9 - k * 0.7) * u * (k >= 4 ? 2.5 : 0.8)) };
    }), petals([[0, 0], [0.35, 18, 'io'], [0.6, 4, 'io'], [0.9, 24, 'io'], [1.2, 6, 'io'], [1.5, 20, 'io'], [2.0, 0, 'io']])));
  }

  // ── 대지 분출 (4.4초 — 2.00 · 3.70초에 머리로 땅을 내리침, 둘째는 몸을 90° 돌려) ──
  {
    const hit = (t, t0) => SL_W.map((p, k) => p + (SLAM_NEAR[k] - p) * hitE((t - t0) / 0.25));
    out.quake = act2(K, 4.4, merge(wormTrack(4.4, t => {
      let Phi, yaw = 0;
      if (t <= 0.3) Phi = REST;
      else if (t <= 1.6) Phi = lerpA(REST, SL_W, io((t - 0.3) / 1.0));
      else if (t <= 1.75) Phi = SL_W;
      else if (t <= 2.0) Phi = hit(t, 1.75);
      else if (t <= 2.2) Phi = SLAM_NEAR.map((p, k) => p - (k >= 8 ? (k - 7) * 2.5 : 0) * Math.sin(Math.PI * (t - 2.0) / 0.2));
      else if (t <= 3.2) { Phi = lerpA(SLAM_NEAR, SL_W, io((t - 2.2) / 0.9)); yaw = 90 * io((t - 2.2) / 0.9); }
      else if (t <= 3.45) { Phi = SL_W; yaw = 90; }
      else if (t <= 3.7) { Phi = hit(t, 3.45); yaw = 90; }
      else if (t <= 3.9) { Phi = SLAM_NEAR.map((p, k) => p - (k >= 8 ? (k - 7) * 2.5 : 0) * Math.sin(Math.PI * (t - 3.7) / 0.2)); yaw = 90; }
      else { Phi = lerpA(SLAM_NEAR, REST, io((t - 3.9) / 0.5)); yaw = 90 * (1 - io((t - 3.9) / 0.5)); }
      return { Phi, yaw };
    }), petals([[0, 0], [1.0, 30, 'io'], [1.8, 30, 'lin'], [1.95, -3, 'in'], [2.6, 28, 'io'], [3.5, 28, 'lin'], [3.65, -3, 'in'], [4.4, 0, 'io']]),
      rubbleHop(2.0), rubbleHop(3.7)));
  }

  // ── 대지 가르기 (2.1초 — 1.50초에 머리로 땅을 가름): 젖혀 쳐듦 → 앞 약 5블록 땅을 내리침 → 제자리 ──
  out.rend = act2(K, 2.1, merge(wormTrack(2.1, t => {
    let Phi;
    if (t <= 0.2) Phi = REST;
    else if (t <= 1.0) Phi = REST.map((p, k) => p + (SL_W[k] - p) * io((t - 0.2 - 0.012 * (11 - k)) / 0.7));
    else if (t <= 1.25) Phi = SL_W;
    else if (t <= 1.5) Phi = SL_W.map((p, k) => p + (REND_HIT[k] - p) * hitE((t - 1.25) / 0.25));
    else if (t <= 1.7) Phi = REND_HIT;
    else Phi = REND_HIT.map((p, k) => p + (REST[k] - p) * io((t - 1.7 - 0.015 * (11 - k)) / 0.35));
    return { Phi };
  }), petals([[0, 0], [0.4, 0, 'lin'], [0.9, 24, 'io'], [1.25, 24, 'lin'], [1.4, -3, 'in'], [1.8, -3, 'lin'], [2.1, 0, 'io']]), rubbleHop(1.5)));

  // ── 산성 뱉기 (1.8초 — 0.95초에 뱉음): 몸을 젖혀 꿈틀 (뿌리에서 머리로 물결) → 앞으로 내밀며 턱을 벌려 산성 덩이를 뱉음 → 제자리 ──
  out.acid = act2(K, 1.8, merge(wormTrack(1.8, t => {
    let Phi, Lat = null;
    if (t <= 0.6) {
      Phi = lerpA(REST, SP_BACK, io(t / 0.6));
      Lat = SEGS.map((_, k) => { const c = 0.05 + k * 0.04, d = (t - c) / 0.12; return Math.abs(d) < 1 ? 5 * Math.cos(d * Math.PI / 2) * (k % 2 ? 1 : -1) : 0; });
    } else if (t <= 0.75) Phi = SP_BACK;
    else if (t <= 0.95) Phi = lerpA(SP_BACK, SP_OUT, hitE((t - 0.75) / 0.2));
    else if (t <= 1.1) Phi = lerpA(SP_OUT, SP_OUT.map((p, k) => p - k * 0.6), outE((t - 0.95) / 0.15));
    else Phi = lerpA(SP_OUT.map((p, k) => p - k * 0.6), REST, io((t - 1.1) / 0.7));
    return { Phi, Lat };
  }), petals([[0, 0], [0.6, 8, 'io'], [0.85, 10, 'lin'], [0.95, 64, 'hit'], [1.15, 50, 'out'], [1.8, 0, 'io']])));

  // ── 포식자의 포효 (3.0초): 몸이 굴에서 조금 솟아 머리를 하늘로 들고 턱 넷을 끝까지 벌림 → 몸을 떨며 울부짖음 → 가라앉음 ──
  out.howl = act2(K, 3.0, merge(wormTrack(3.0, t => {
    const u = t <= 0.7 ? io(t / 0.7) : t <= 2.3 ? 1 : 1 - io((t - 2.3) / 0.7);
    const sh = t > 0.7 && t < 2.3 ? Math.sin((t - 0.7) * Math.PI * 12) * Math.min(1, (t - 0.7) / 0.2, (2.3 - t) / 0.2) : 0;
    return { Phi: lerpA(REST, RO_UP, u), y: 6 * u, Lat: SEGS.map((_, k) => sh * (k > 5 ? (k - 5) * 0.6 : 0)) };
  }), petals([[0, 0], [0.6, 70, 'out'], [0.9, 62, 'io'], [1.1, 70, 'io'], [1.3, 62, 'io'], [1.5, 70, 'io'], [1.7, 62, 'io'], [1.9, 70, 'io'], [2.3, 64, 'lin'], [3.0, 0, 'io']]),
    rubbleHop(0.4, 2.5)));

  // ── 맞음 (늘 켜 둠): 머리 · 위 마디가 살짝 움찔 (q.hurt_time) ──
  const F = 'math.pow(q.hurt_time / 10, 2)';
  out.hurt = { loop: true, bones: { seg9: { rotation: [`-${F} * 4`, 0, 0] }, head: { rotation: [`-${F} * 8`, 0, `${F} * 3`] } } };
  return out;
}
