// 크라켄 (PC) 새 동작 (2026-12-04): 서버 모듈 BossKraken 이 부르는 이름 + 새 패턴 동작 + 맞음 층 + 촉수 소품.
// 촉수 모양 → 뼈 회전 계산은 캔버스 b-kraken.js 와 같음 (마디마다 절대 높이각 E · 옆 굽힘 Lt · 뿌리 방향 h → 쉬는 회전과의 차이).
//
// 모듈이 부르는 이름: bite (평타 — 0.90초에 묾) · slam (촉수 내려치기 — 0.90초에 침) · ink (먹물 — 1.30초에 뿜음) · spin (소용돌이 — 5.50초에 모든 촉수로 내려침)
//   · summon (촉수 소환 — 포효) · stagger (그로기 6초) · call (해일 부르기 — 포효를 늘림 7.0초)
//   · grab (휘감아 내리꽂기 — 캔버스 그대로: 0.85 붙잡음 · 1.70 · 2.10 조임 · 2.70 내리꽂음) · throw (잔해 던지기 — 1.20초에 놓음) · gaze (심해의 눈 — 9.6초)
//   · hurt (늘 켜 둠 — q.hurt_time)
import { act2, retime } from './kit.mjs';

export const ALIAS = { summon: 'roar' };
// 휘감기: 캔버스 동작에 팔 늘이기를 더함 (오른 앞 촉수 뿌리 크기 = 모델 속성 rpg:reach — 서버가 대상 거리에 맞춰 정함, 0.30 ~ 0.85초에 늘고 2.90 ~ 3.50초에 돌아옴)
export const REPLACE = ['grab'];

const DEG = Math.PI / 180;
const AL = [20, 19, 18, 17, 16, 15, 14, 13, 12, 11, 9, 8];
const AW = [26, 24, 22, 20, 18, 15, 12, 10, 8, 6, 5, 3];
const AH = AW.map(w => Math.max(4, Math.round(w * 0.86)));
const YR = 13.5, R0 = 24;
const VEN = k => AH[k] / 2 + (AW[k] >= 9 ? 2 : 0.8);
const ARM_G = { 1: 1, 2: 1, 3: 1.15, 4: 1.25 };
const _ = null;
const io = u => 0.5 - 0.5 * Math.cos(Math.PI * Math.max(0, Math.min(1, u)));
const hitE = u => Math.max(0, Math.min(1, u)) ** 2;
const lerpA = (a, b, u) => a.map((x, i) => x + (b[i] - x) * u);

const fitE = (elev, g = 1) => {
  let y = YR;
  return elev.map((e, k) => {
    const L = AL[k] * g;
    if (e === null) { const c = VEN(k), Rr = Math.hypot(L, c), phi = Math.atan2(c, L); e = (phi + Math.asin(Math.max(-1, Math.min(1, -y / Rr)))) / DEG; }
    y += L * Math.sin(e * DEG);
    return e;
  });
};
// 마디의 배 (빨판) 가 땅 아래로 가지 않게 높이각을 올림 (90° 아래 마디만)
function floorFit(E, g = 1) {
  let y = YR;
  return E.map((e, k) => {
    const L = AL[k] * g, c = VEN(k), ov = k ? Math.round(AW[k] * 0.35) : 0;
    if (e < 90) {
      let lo = -89;
      for (let cand = -30; cand < 90; cand += 0.25) { const s = Math.sin(cand * DEG), co = Math.cos(cand * DEG); if (y + L * s - c * co >= -0.05 && y - ov * s - c * co >= -0.05) { lo = cand; break; } }
      e = Math.max(e, lo);
    }
    y += L * Math.sin(e * DEG);
    return e;
  });
}

export default function (K, mob) {
  const KB = Object.fromEntries(mob.bones.map(b => [b.name, b]));
  const Z = K.Z;
  const restShape = n => { let e = 0, l = 0; const E = [], Lt = []; for (let k = 1; k <= 12; k++) { const r = KB[`rightArm${n}_${k}`].rot; e -= r[0]; l += r[1]; E.push(e); Lt.push(l); } return { h: KB[`rightArm${n}`].rot[1], E, Lt }; };
  const REST = { 1: restShape(1), 2: restShape(2), 3: restShape(3), 4: restShape(4) };
  function shapeRot(n, { h, E, Lt }, side) {
    const sg = side === 'right' ? 1 : -1, out = {};
    out[`${side}Arm${n}`] = [0, +(sg * (h - KB[`rightArm${n}`].rot[1])).toFixed(2), 0];
    let e0 = 0, l0 = 0;
    for (let k = 0; k < 12; k++) { const r = KB[`rightArm${n}_${k + 1}`].rot; out[`${side}Arm${n}_${k + 1}`] = [+(-(E[k] - e0) - r[0]).toFixed(2), +(sg * (Lt[k] - l0 - r[1])).toFixed(2), 0]; e0 = E[k]; l0 = Lt[k]; }
    return out;
  }
  // 틱마다 모양 (shapeAt(t, side) → { h, E, Lt }) → 열쇠 자세 목록
  function armTrack(n, len, shapeAt, sides = ['right', 'left']) {
    const tr = {};
    for (let i = 0; i <= Math.round(len / 0.05); i++) {
      const t = +(i * 0.05).toFixed(2);
      for (const side of sides) {
        const sh = shapeAt(t, side);
        const rot = { ...sh, E: floorFit(sh.E, ARM_G[n]) };
        for (const [b, v] of Object.entries(shapeRot(n, rot, side))) (tr[b] || (tr[b] = { r: [] })).r.push([t, v, 'lin']);
      }
    }
    return tr;
  }
  const mixShape = (A, B, u) => ({ h: A.h + (B.h - A.h) * u, E: lerpA(A.E, B.E, u), Lt: lerpA(A.Lt, B.Lt, u) });
  const FLAT = n => ({ h: REST[n].h, E: fitE(Array(12).fill(_), ARM_G[n]), Lt: REST[n].Lt.map(l => l * 0.4) });
  // 들어 올린 모양 (포효 모양을 조금 낮춤 — 내려치기 · 소용돌이 끝 · 심해의 눈)
  const RISE = {
    1: { h: 30, E: fitE([_, _, _, 30, 55, 72, 82, 86, 84, 76, 60, 40]), Lt: [0, 0, 4, 10, 16, 20, 22, 22, 22, 22, 22, 22] },
    2: { h: 66, E: fitE([_, _, _, _, 25, 50, 68, 78, 80, 74, 60, 40]), Lt: [0, 2, 4, 6, 6, 6, 4, 2, 0, -4, -8, -12] },
    3: { h: 94, E: fitE([_, _, _, 26, 52, 72, 84, 88, 88, 82, 70, 50], 1.15), Lt: REST[3].Lt },
    4: { h: 120, E: fitE([_, 34, 64, 80, 88, 90, 90, 88, 84, 76, 62, 44], 1.25), Lt: REST[4].Lt },
  };
  const out = {};
  const both = (o, ks) => { o[`right${ks[0]}`] = ks[1]; o[`left${ks[0]}`] = ks[1]; };

  // ── 물어뜯기 (1.5초, 0.90초에 묾) ─────────────────────────────
  // 0.15~0.6 몸을 젖히며 들고 부리를 크게 벌림 (앞 촉수 끝이 들림) → 0.9 앞으로 덮치며 부리를 닫음 (몸이 약 0.5블록 나감) → 1.0 반동 → 1.5 제자리
  {
    const tips = [[0, Z], [0.15, Z, 'lin'], [0.6, [-10, 0, 0], 'io'], [0.9, [9, 0, 0], 'hit'], [1.0, [6, 0, 0], 'snap'], [1.5, Z, 'io']];
    const B = {
      body: { r: [[0, Z], [0.15, Z, 'lin'], [0.55, [-7, 0, 0], 'io'], [0.65, [-8, 0, 0], 'io'], [0.9, [9, 0, 0], 'hit'], [1.0, [7, 0, 0], 'snap'], [1.5, Z, 'io']],
        p: [[0, Z], [0.15, Z, 'lin'], [0.55, [0, 4, 3], 'io'], [0.65, [0, 4.5, 3.5], 'io'], [0.9, [0, -1.5, -9], 'hit'], [1.0, [0, -1, -8], 'snap'], [1.5, Z, 'io']] },
      mantle: { r: [[0, Z], [0.2, Z, 'lin'], [0.6, [-6, 0, 0], 'io'], [0.95, [7, 0, 0], 'out'], [1.15, [-2, 0, 0], 'io'], [1.5, Z, 'io']] },
      beak: { r: [[0, Z], [0.2, Z, 'lin'], [0.6, [34, 0, 0], 'io'], [0.78, [36, 0, 0], 'lin'], [0.9, [-3, 0, 0], 'hit'], [1.0, [2, 0, 0], 'out'], [1.5, Z, 'io']] },
      siphon: { r: [[0, Z], [0.6, [0, -10, 6], 'io'], [0.9, [0, 16, -8], 'hit'], [1.1, [0, 8, -4], 'out'], [1.5, Z, 'io']] },
    };
    for (const k of [9, 10, 11, 12]) both(B, [`Arm1_${k}`, { r: K.late(tips, 0.02 * (k - 9)) }]);
    for (const k of [10, 11, 12]) both(B, [`Arm2_${k}`, { r: K.late(tips, 0.03 * (k - 10), 0.6) }]);
    out.bite = act2(K, 1.5, B);
  }

  // ── 촉수 내려치기: 캔버스 내려치기 (타격 1.10초) 를 0.90초 타격 · 1.45초 길이로 (모듈이 타격 18틱 전에 틂 · 30틱 간격으로 이어 침) ──
  out.slam = retime(mob.anims.attack, [[0, 0.9, 0, 1.1], [0.9, 1.05, 1.1, 1.25], [1.05, 1.45, 1.25, 2.0]], 1.45);

  // ── 먹물 분사 (2.0초, 1.30초에 뿜음) ─────────────────────────────
  // 0.2~1.0 몸을 젖혀 들고 외투막이 부풂 · 깔때기가 앞으로 돎 · 부리가 벌어짐 → 1.3 몸을 앞으로 내밀며 외투막을 짜냄 (먹물) → 1.3~1.6 떨며 더 뿜음 → 2.0 제자리
  {
    const crown = [[0, Z], [0.2, Z, 'lin'], [1.0, [6, 0, 0], 'io'], [1.3, [-5, 0, 0], 'hit'], [1.5, [2, 0, 0], 'io'], [2.0, Z, 'io']];
    const B = {
      body: { r: [[0, Z], [0.2, Z, 'lin'], [1.0, [-18, 0, 0], 'io'], [1.1, [-19, 0, 0], 'io'], [1.3, [8, 0, 0], 'hit'], [1.45, [5, 0, 0], 'snap'], [2.0, Z, 'io']],
        p: [[0, Z], [0.2, Z, 'lin'], [1.0, [0, 11, 5], 'io'], [1.1, [0, 12, 5], 'io'], [1.3, [0, 1, -8], 'hit'], [1.45, [0, 0.5, -6], 'snap'], [2.0, Z, 'io']] },
      mantle: { r: [[0, Z], [0.25, Z, 'lin'], [1.05, [-12, 0, 0], 'io'], [1.3, [8, 0, 0], 'hit'], [1.5, [2, 0, 0], 'out'], [2.0, Z, 'io']],
        s: [[0, [1, 1, 1]], [0.25, [1, 1, 1], 'lin'], [1.05, [1.12, 1.15, 1.12], 'io'], [1.3, [0.9, 0.86, 0.9], 'hit'], [1.55, [0.95, 0.93, 0.95], 'out'], [2.0, [1, 1, 1], 'io']] },
      beak: { r: [[0, Z], [0.3, Z, 'lin'], [1.0, [20, 0, 0], 'io'], [1.3, [38, 0, 0], 'out'], [1.6, [30, 0, 0], 'lin'], [2.0, Z, 'io']] },
      siphon: { r: [[0, Z], [0.3, Z, 'lin'], [1.0, [0, -40, 10], 'io'], [1.3, [0, -48, 14], 'hit'], [1.38, [0, -40, 10], 'snap'], [1.46, [0, -48, 14], 'io'], [1.54, [0, -40, 10], 'io'], [2.0, Z, 'io']] },
    };
    for (const n of [3, 4]) for (const k of [4, 5, 6, 7, 8]) both(B, [`Arm${n}_${k}`, { r: K.late(crown, 0.03 * (k - 4) + (n === 4 ? 0.04 : 0)) }]);
    out.ink = act2(K, 2.0, B);
  }

  // ── 소용돌이 (6.5초, 5.50초에 모든 촉수로 내려침) ───────────────
  // 0~0.6 몸을 낮추며 촉수를 들썩 → 0.6~4.9 세 바퀴 돎 (빨라졌다 느려짐 · 촉수가 들려 반대쪽으로 휘어 따라옴) → 4.9~5.25 촉수 여덟을 모두 높이 듦
  // → 5.5 모두 땅을 내려침 → 5.65 튕김 → 6.5 제자리. 돈 각도는 1080° (끝에 제자리와 같은 모습)
  {
    const TURN = 1080, T0 = 0.6, T1 = 4.9;
    const spinU = t => io((t - T0) / (T1 - T0));
    const speed = t => (t <= T0 || t >= T1 ? 0 : Math.sin(Math.PI * (t - T0) / (T1 - T0)));   // 0 ~ 1
    const shape = n => (t, side) => {
      const R = REST[n], sg = side === 'right' ? 1 : -1;
      if (t <= T1) {
        const sp = speed(t), lift = Math.min(1, io(t / 0.6)) * (0.35 + 0.65 * sp);
        const up = [0, 0, 1, 3, 5, 7, 9, 11, 13, 15, 17, 19].map(x => x * lift * (n <= 2 ? 1 : 0.4));
        // 도는 쪽 반대로 휨: 오른쪽 촉수는 + (촉수 오른쪽), 왼쪽은 거울이라 −
        const trail = [0, 1, 2, 4, 6, 8, 10, 12, 14, 16, 18, 20].map(x => x * sp * 1.3 * sg);
        return { h: R.h, E: R.E.map((e, k) => e + up[k]), Lt: R.Lt.map((l, k) => l + trail[k]) };
      }
      if (t <= 5.25) return mixShape(REST[n], RISE[n], io((t - T1) / 0.35));
      if (t <= 5.5) return mixShape(RISE[n], FLAT(n), hitE((t - 5.25) / 0.25));
      if (t <= 5.65) { const u = t <= 5.57 ? (t - 5.5) / 0.07 : 1 - (t - 5.57) / 0.08; const F = FLAT(n); return { ...F, E: F.E.map((e, k) => e + k * 0.8 * Math.max(0, Math.min(1, u))) }; }
      return mixShape(FLAT(n), REST[n], io((t - 5.65) / 0.8));
    };
    const B = {
      base: { r: [[0, Z], [T0, Z, 'lin'], [T1, [0, TURN, 0], 'io'], [6.5, [0, TURN, 0], 'lin']] },
      body: { r: [[0, Z], [0.6, [5, 0, 0], 'io'], [2.7, [3, 0, -4], 'io'], [4.9, [2, 0, 0], 'io'], [5.25, [-10, 0, 0], 'io'], [5.5, [6, 0, 0], 'hit'], [5.62, [4, 0, 0], 'snap'], [6.5, Z, 'io']],
        p: [[0, Z], [0.6, [0, -3, 0], 'io'], [4.9, [0, -2, 0], 'io'], [5.25, [0, 8, 2], 'io'], [5.5, [0, -2, -2], 'hit'], [5.62, [0, -1, -1.5], 'snap'], [6.5, Z, 'io']] },
      mantle: { r: [[0, Z], [0.7, [4, 0, 0], 'io'], [2.7, [2, 0, 6], 'io'], [4.9, [2, 0, 0], 'io'], [5.3, [-10, 0, 0], 'io'], [5.6, [8, 0, 0], 'out'], [5.85, [-2, 0, 0], 'io'], [6.5, Z, 'io']] },
      beak: { r: [[0, Z], [0.6, [10, 0, 0], 'io'], [4.9, [8, 0, 0], 'lin'], [5.25, [34, 0, 0], 'io'], [5.5, [-2, 0, 0], 'hit'], [6.0, Z, 'io'], [6.5, Z, 'lin']] },
    };
    for (let n = 1; n <= 4; n++) Object.assign(B, armTrack(n, 6.5, shape(n)));
    out.spin = act2(K, 6.5, B);
  }

  // ── 2026-12-26 여덟 팔의 포옹 (2.6초 — 사용자 "다른 보스도 광역으로 때리는 기믹 모션 같은것들 넣어줘") ─────────
  // 0~0.5 몸을 높이 들며 촉수 여덟을 활짝 펼침 (뿌리가 바깥으로 · 끝이 들림 — 필드 가장자리에 솟는 거대한 촉수를 부름) → 0.5~1.8 펼친 채 일렁임 →
  // 1.8~2.2 촉수를 안으로 감아 끌어안음 (끝이 몸 쪽으로 말림) → 2.6 제자리
  {
    const SPREAD = n => ({ h: RISE[n].h + (n <= 2 ? 18 : 10), E: RISE[n].E.map((e, k) => e + k * 0.8), Lt: RISE[n].Lt.map((l, k) => l - k * 2.5) });
    const HUG = n => ({ h: REST[n].h - (n <= 2 ? 16 : 8), E: RISE[n].E.map((e, k) => e - k * 1.5), Lt: REST[n].Lt.map((l, k) => l + k * 6) });
    const shape = n => (t, side) => {
      if (t <= 0.5) return mixShape(REST[n], SPREAD(n), io(t / 0.5));
      if (t <= 1.8) { const S = SPREAD(n), w = Math.sin((t - 0.5) * 7 + n * 1.3 + (side === 'right' ? 0 : 1.7)); return { ...S, E: S.E.map((e, k) => e + w * k * 0.6), Lt: S.Lt.map((l, k) => l + w * k * 0.4) }; }
      if (t <= 2.2) return mixShape(SPREAD(n), HUG(n), hitE((t - 1.8) / 0.4));
      return mixShape(HUG(n), REST[n], io((t - 2.2) / 0.4));
    };
    const B = {
      body: { r: [[0, Z], [0.5, [-10, 0, 0], 'io'], [1.8, [-8, 0, 0], 'lin'], [2.2, [8, 0, 0], 'hit'], [2.6, Z, 'io']],
        p: [[0, Z], [0.5, [0, 8, 0], 'io'], [1.8, [0, 7, 0], 'lin'], [2.2, [0, -2, -3], 'hit'], [2.6, Z, 'io']] },
      mantle: { r: [[0, Z], [0.5, [-12, 0, 0], 'io'], [1.8, [-10, 0, 0], 'lin'], [2.2, [10, 0, 0], 'out'], [2.6, Z, 'io']] },
      beak: { r: [[0, Z], [0.5, [30, 0, 0], 'io'], [1.8, [28, 0, 0], 'lin'], [2.2, [-2, 0, 0], 'hit'], [2.6, Z, 'io']] },
    };
    for (let n = 1; n <= 4; n++) Object.assign(B, armTrack(n, 2.6, shape(n)));
    out.embrace = act2(K, 2.6, B);
  }

  // ── 2026-12-26 숨 참기 (반복 2.0초): 몸을 세우고 외투막을 부풀려 촉수를 모두 하늘로 들어 물결치듯 휘저음 (바다를 부름) · 부리를 벌림 ─────────
  {
    const shape = n => (t, side) => {
      const S = RISE[n], w = Math.sin(t * Math.PI + n * 0.9 + (side === 'right' ? 0 : 1.2));
      return { h: S.h + w * 6, E: S.E.map((e, k) => e + 6 + w * k * 0.9), Lt: S.Lt.map((l, k) => l + w * k * 0.8) };
    };
    const B = {
      body: { r: [[0, [-8, 0, 0]], [1.0, [-6, 0, 2], 'io'], [2.0, [-8, 0, 0], 'io']], p: [[0, [0, 6, 0]], [1.0, [0, 7, 0], 'io'], [2.0, [0, 6, 0], 'io']] },
      mantle: { r: [[0, [-14, 0, 0]], [1.0, [-10, 0, 3], 'io'], [2.0, [-14, 0, 0], 'io']] },
      beak: { r: [[0, [26, 0, 0]], [1.0, [32, 0, 0], 'io'], [2.0, [26, 0, 0], 'io']] },
    };
    for (let n = 1; n <= 4; n++) Object.assign(B, armTrack(n, 2.0, shape(n)));
    out.deluge = { ...act2(K, 2.0, B), loop: true };
  }

  // ── 그로기 (6.0초): 몸이 앞으로 주저앉고 외투막이 처짐 · 눈꺼풀이 반쯤 감김 · 부리가 벌어진 채 · 솟은 촉수가 늘어짐 → 비틀비틀 → 5.2~6.0 추스름 ──
  {
    const wob = (a, ph = 0) => [[0, Z], [0.5, [a[0], 0, a[2]], 'out'], ...[1.4, 2.3, 3.2, 4.1, 5.0].map((t, i) => [t, [a[0] - (i % 2) * 1.5, 0, (i % 2 ? 1 : -1) * a[2] * (ph ? -1 : 1)], 'io']), [5.3, [a[0], 0, 0], 'io'], [6.0, Z, 'io']];
    const droop = n => (t, side) => {
      const R = REST[n], u = Math.min(io(t / 0.6), io((6.0 - t) / 0.8));
      const sag = n >= 3 ? 0.55 : 0.15, tw = Math.sin(t * 9 + n * 1.7 + (side === 'right' ? 0 : 2.1)) * (t > 0.6 && t < 5.2 ? 1 : 0);
      return { h: R.h + (side === 'right' ? 1 : -1) * 4 * u, E: R.E.map((e, k) => e + ((n >= 3 ? fitE(Array(12).fill(_), ARM_G[n])[k] : e) - e) * sag * u + tw * (k >= 6 ? k * 0.35 : 0)), Lt: R.Lt };
    };
    const lid = [[0, Z], [0.4, [-55, 0, 0], 'out'], [2.6, [-55, 0, 0], 'lin'], [2.75, [-95, 0, 0], 'io'], [2.9, [-55, 0, 0], 'io'], [5.3, [-55, 0, 0], 'lin'], [6.0, Z, 'io']];
    const B = {
      body: { r: wob([14, 0, 5]), p: [[0, Z], [0.5, [0, -7, 0], 'out'], [5.3, [0, -6, 0], 'lin'], [6.0, Z, 'io']] },
      mantle: { r: wob([16, 0, 6], 1) },
      beak: { r: [[0, Z], [0.5, [14, 0, 0], 'out'], [5.3, [12, 0, 0], 'lin'], [6.0, Z, 'io']] },
      rightLid: { r: lid }, leftLid: { r: lid },
    };
    for (let n = 1; n <= 4; n++) Object.assign(B, armTrack(n, 6.0, droop(n)));
    out.stagger = act2(K, 6.0, B);
  }

  // ── 해일 부르기 (7.0초): 포효의 떠는 구간 (0.6~2.0) 을 네 번 이어 6.2초까지 → 2.0~2.8 가라앉음 ──
  out.call = retime(mob.anims.roar, [[0, 0.6, 0, 0.6], [0.6, 2.0, 0.6, 2.0], [2.0, 3.4, 0.6, 2.0], [3.4, 4.8, 0.6, 2.0], [4.8, 6.2, 0.6, 2.0], [6.2, 7.0, 2.0, 2.8]], 7.0);

  // ── 심해의 눈 (9.6초): 몸을 들고 앞으로 굽어봄 · 큰 눈이 부풂 (눈꺼풀을 뜬 채) · 촉수 반쯤 들고 천천히 일렁임 → 8.8~9.6 가라앉음 (몸 방향은 서버가 빛줄기를 따라 돌림) ──
  {
    const L = 9.6, half = n => mixShape(REST[n], RISE[n], 0.6);
    const sway = n => (t, side) => {
      const u = Math.min(io(t / 0.7), io((L - t) / 0.8)), H = half(n), sg = side === 'right' ? 1 : -1;
      const w = k => Math.sin(t * 2.2 - k * 0.45 + n + (sg > 0 ? 0 : 1.3)) * (k >= 4 ? 3 + k * 0.6 : 0);
      return { h: REST[n].h + (H.h - REST[n].h) * u, E: REST[n].E.map((e, k) => e + (H.E[k] - e) * u + w(k) * u), Lt: REST[n].Lt.map((l, k) => l + (H.Lt[k] - l) * u + w(k + 3) * 0.6 * u) };
    };
    const big = s => [[0, [1, 1, 1]], [0.5, [s, s, s], 'out'], [L - 0.7, [s, s, s], 'lin'], [L, [1, 1, 1], 'io']];
    const open = [[0, Z], [L, Z, 'lin']];
    const B = {
      body: { r: [[0, Z], [0.6, [-6, 0, 0], 'io'], [L - 0.8, [-6, 0, 0], 'lin'], [L, Z, 'io']], p: [[0, Z], [0.6, [0, 5, 1], 'io'], [L - 0.8, [0, 5, 1], 'lin'], [L, Z, 'io']] },
      mantle: { r: [[0, Z], [0.7, [-8, 0, 0], 'io'], [L - 0.8, [-8, 0, 0], 'lin'], [L, Z, 'io']] },
      beak: { r: [[0, Z], [0.6, [12, 0, 0], 'io'], [L - 0.8, [12, 0, 0], 'lin'], [L, Z, 'io']] },
      rightEye: { s: big(1.28) }, leftEye: { s: big(1.28) }, rightEye2: { s: big(1.15) }, leftEye2: { s: big(1.15) },
      rightLid: { r: open }, leftLid: { r: open },
    };
    for (let n = 1; n <= 4; n++) Object.assign(B, armTrack(n, L, sway(n)));
    out.gaze = act2(K, L, B);
  }

  // ── 잔해 던지기 (2.4초, 1.20초에 놓음): 뒤 촉수 둘 (왼 · 오른) + 오른 옆 뒤 촉수가 뒤 땅 (바다) 을 짚어 집음 → 높이 들어 끝을 뒤로 감음
  //    → 앞으로 넘겨 던짐 (1.20 · 1.25 · 1.30 차례로 놓음) → 제자리 ──
  {
    const DIP = n => ({ h: n === 4 ? 150 : 128, E: fitE([_, _, _, _, _, _, _, _, _, 14, 30, 46], ARM_G[n]), Lt: Array(12).fill(0) });
    const UP = n => ({ h: n === 4 ? 128 : 110, E: fitE([_, 40, 70, 88, 96, 104, 112, 122, 134, 150, 166, 180], ARM_G[n]), Lt: Array(12).fill(0) });
    const OVER = n => ({ h: n === 4 ? 110 : 96, E: fitE([_, 50, 72, 84, 86, 82, 74, 62, 48, 32, 18, 6], ARM_G[n]), Lt: Array(12).fill(0) });
    const throwShape = (n, d) => (t0) => {
      const t = t0 - d, R = REST[n];
      if (t <= 0.55) return mixShape(R, DIP(n), io(t / 0.55));
      if (t <= 0.75) return DIP(n);
      if (t <= 1.05) return mixShape(DIP(n), UP(n), io((t - 0.75) / 0.3));
      if (t <= 1.2) return mixShape(UP(n), OVER(n), hitE((t - 1.05) / 0.15));
      if (t <= 1.35) return OVER(n);
      return mixShape(OVER(n), R, io((t - 1.35) / 0.9));
    };
    const B = {
      body: { r: [[0, Z], [0.55, [4, 0, 0], 'io'], [1.05, [-9, 0, 0], 'io'], [1.2, [5, 0, 0], 'hit'], [1.35, [3, 0, 0], 'snap'], [2.4, Z, 'io']],
        p: [[0, Z], [0.55, [0, -2, 0], 'io'], [1.05, [0, 5, 3], 'io'], [1.2, [0, 0, -3], 'hit'], [2.4, Z, 'io']] },
      mantle: { r: [[0, Z], [0.6, [5, 0, 0], 'io'], [1.1, [-9, 0, 0], 'io'], [1.3, [7, 0, 0], 'out'], [1.6, [-2, 0, 0], 'io'], [2.4, Z, 'io']] },
      beak: { r: [[0, Z], [1.0, [16, 0, 0], 'io'], [1.25, [30, 0, 0], 'out'], [2.0, Z, 'io'], [2.4, Z, 'lin']] },
    };
    Object.assign(B, armTrack(4, 2.4, (t, side) => throwShape(4, side === 'right' ? 0 : 0.05)(t)));
    Object.assign(B, armTrack(3, 2.4, (t) => throwShape(3, 0.1)(t), ['right']));
    out.throw = act2(K, 2.4, B);
  }

  // ── 휘감기 + 팔 늘이기 ──
  {
    const g = mob.anims.grab, R = "q.property('rpg:reach')", one = [1, 1, 1];
    const rb = g.bones.rightArm1 || {};
    out.grab = { ...g, bones: { ...g.bones, rightArm1: { ...rb, scale: { '0.00': one, '0.30': one, '0.85': [R, R, R], '2.90': [R, R, R], '3.50': one } } } };
  }

  // ── 맞음 (늘 켜 둠): 몸 · 외투막이 살짝 움찔 (q.hurt_time) ──
  const F = 'math.pow(q.hurt_time / 10, 2)';
  out.hurt = { loop: true, bones: { body: { rotation: [`-${F} * 3`, 0, `${F} * 2`] }, mantle: { rotation: [`-${F} * 4`, 0, 0] }, beak: { rotation: [`${F} * 10`, 0, 0] } } };
  return out;
}

// ── 소품: 크라켄의 촉수 (rpg:prop_kraken_tentacle — 물구덩이에서 솟음) ─────────────────────────
// 앞 촉수 (rightArm1) 의 마디 열둘을 그대로 떼어 세움 (뿌리 → 끝, 빨판이 앞 = 크라켄 쪽). 뼈: root (솟음 · 가라앉음) → spin (휘두르기) → seg1 … seg12
// 동작: rise (0.8) · idle (반복) · coil (1.2 · 유지) · whip (0.6) · sink (0.9 · 유지) · die (1.0 · 유지)
const PE = [90, 90, 89, 87, 84, 80, 74, 64, 50, 32, 10, -15];   // 쉬는 모양: 곧게 서서 끝이 앞 (크라켄 쪽) 으로 갈고리처럼 굽음
export function props(K, mob) {
  const Z = K.Z;
  const src = Array.from({ length: 12 }, (_, k) => mob.bones.find(b => b.name === `rightArm1_${k + 1}`));
  const dz = R0, dy = -YR;
  const move = c => ({ ...c, o: [c.o[0], +(c.o[1] + dy).toFixed(3), +(c.o[2] + dz).toFixed(3)], ...(c.p ? { p: [c.p[0], +(c.p[1] + dy).toFixed(3), +(c.p[2] + dz).toFixed(3)] } : {}) });
  const bones = [
    { name: 'root', pivot: [0, 0, 0], cubes: [] },
    { name: 'spin', parent: 'root', pivot: [0, 0, 0], cubes: [] },
    ...src.map((b, k) => ({
      name: `seg${k + 1}`, parent: k ? `seg${k}` : 'spin', pivot: [0, +(b.pivot[1] + dy).toFixed(3), +(b.pivot[2] + dz).toFixed(3)],
      cubes: b.cubes.map(move), rot: [-(PE[k] - (k ? PE[k - 1] : 0)), 0, 0],
    })),
  ];
  // 모양 E (절대 높이각) → 마디 회전 (쉬는 회전과의 차이). lat = 옆 굽힘 (절대)
  const segRot = (E, lat = Array(12).fill(0)) => {
    const o = {};
    for (let k = 0; k < 12; k++) o[`seg${k + 1}`] = [+(-(E[k] - (k ? E[k - 1] : 0)) - bones[k + 2].rot[0]).toFixed(2), +((lat[k] - (k ? lat[k - 1] : 0))).toFixed(2), 0];
    return o;
  };
  const track = (len, shapeAt, extra = {}) => {
    const tr = {};
    for (let i = 0; i <= Math.round(len / 0.05); i++) {
      const t = +(i * 0.05).toFixed(2), sh = shapeAt(t);
      for (const [b, v] of Object.entries(segRot(sh.E, sh.L))) (tr[b] || (tr[b] = { r: [] })).r.push([t, v, 'lin']);
    }
    return { ...tr, ...extra };
  };
  const CURL = [70, 80, 95, 115, 140, 165, 190, 215, 240, 265, 290, 315];   // 감긴 모양 (끝이 뒤로 말림)
  const BACK = [92, 98, 106, 116, 126, 134, 140, 144, 146, 146, 144, 140];  // 감아올림: 뒤로 젖혀 버팀
  const LOW = [40, 30, 22, 16, 12, 10, 10, 12, 16, 22, 30, 40];             // 휘두를 때 낮게 눕힘
  const DOWN = [20, 8, 2, 0, -2, -2, 0, 4, 10, 20, 34, 52];                 // 쓰러짐: 땅에 누움
  const anims = {
    idle: { loop: true, bones: Object.fromEntries(Array.from({ length: 12 }, (_, k) => [`seg${k + 1}`, { rotation: [`math.sin(q.life_time * 80 - ${k * 30}) * ${(1 + k * 0.45).toFixed(2)}`, `math.sin(q.life_time * 55 - ${k * 26}) * ${(1.2 + k * 0.5).toFixed(2)}`, 0] }])) },
  };
  const lerp = (a, b, u) => a.map((x, i) => x + (b[i] - x) * u);
  // 솟아오름 (0.8): 물속에서 감긴 채 솟구쳐 펴짐 → 살짝 넘쳤다 제자리
  anims.rise = (() => {
    const b = track(0.8, t => ({ E: t < 0.5 ? lerp(CURL, PE, io(t / 0.5)) : lerp(PE, PE.map((e, k) => e - k * 0.8), Math.sin(Math.PI * (t - 0.5) / 0.3)) }),
      { root: { p: [[0, [0, -110, 0]], [0.45, [0, 6, 0], 'out'], [0.6, [0, -2, 0], 'io'], [0.8, Z, 'io']] } });
    return K.act(0.8, b);
  })();
  anims.coil = { ...K.act(1.2, track(1.2, t => ({ E: lerp(PE, BACK, io(t / 1.0)), L: Array.from({ length: 12 }, (_, k) => k * 2.5 * io(t / 1.0)) }),
    { spin: { r: [[0, Z], [1.0, [0, -40, 0], 'io'], [1.2, [0, -45, 0], 'io']] } })), loop: 'hold_on_last_frame' };
  anims.whip = K.act(0.6, track(0.6, t => ({ E: t < 0.12 ? lerp(BACK, LOW, hitE(t / 0.12)) : t < 0.42 ? LOW : lerp(LOW, PE, io((t - 0.42) / 0.18)) }),
    { spin: { r: [[0, [0, -45, 0]], [0.12, [0, 0, 0], 'hit'], [0.42, [0, 360, 0], 'lin'], [0.6, [0, 360, 0], 'lin']] } }));
  // 2026-12-26 내려치기 (1.3초, 0.70초 타격 — 여덟 팔의 포옹: 필드 가장자리의 거대한 촉수가 가운데 쪽으로 쓰러지듯 내려침): 뒤로 젖혀 감아올림 → 앞 (크라켄 쪽)
  //   으로 땅에 누움 → 누운 채 꿈틀 → 1.3 다시 섬
  anims.smash = K.act(1.3, track(1.3, t => ({ E: t < 0.4 ? lerp(PE, BACK, io(t / 0.4)) : t < 0.7 ? lerp(BACK, DOWN, hitE((t - 0.4) / 0.3)) : t < 1.0
      ? DOWN.map((e, k) => e + Math.sin(t * 30 + k) * (k * 0.4)) : lerp(DOWN, PE, io((t - 1.0) / 0.3)) })));
  anims.sink = { ...K.act(0.9, track(0.9, t => ({ E: lerp(PE, CURL, io(t / 0.7)) }), { root: { p: [[0, Z], [0.15, [0, 4, 0], 'io'], [0.9, [0, -120, 0], 'in']] } })), loop: 'hold_on_last_frame' };
  anims.die = { ...K.act(1.0, track(1.0, t => ({ E: t < 0.45 ? PE.map((e, k) => e + Math.sin(t * 40 + k) * (4 + k)) : lerp(PE, DOWN, io((t - 0.45) / 0.55)), L: Array.from({ length: 12 }, (_, k) => (t > 0.45 ? io((t - 0.45) / 0.55) : 0) * k * 3) })),
    { spin: { r: [[0, Z], [0.45, [0, 10, 0], 'io'], [1.0, [0, 25, 0], 'io']] } }), loop: 'hold_on_last_frame' };
  return [{
    id: 'kraken_tentacle', name: '크라켄의 촉수', title: '', scale: 1, cutout: mob.cutout, ao: mob.ao,   // 2026-12-21 보스와 같은 굽기 그늘 (보스 촉수와 같은 질감)
    pal: mob.pal, glow: mob.glow, mats: mob.mats, bones, anims,
  }];
}
