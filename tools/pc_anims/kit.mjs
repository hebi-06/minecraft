// PC 보스 새 동작 도우미 (tools/pc_anims/<id>.mjs 가 씀). 캔버스 pc-kit.js (K) 의 act · plant · late 와 같은 규칙에
// 크기 (s) 열쇠 · 캔버스 동작을 시간만 바꿔 다시 쓰기 · 반복 동작을 늘려 한 번 동작으로 만들기를 더함.

// 열쇠 자세 목록 (K.at 과 같은 이음) → 0.05초 표
export function curve(K, ks, step = 0.05) {
  const out = {}, end = ks[ks.length - 1][0], n = Math.round(end / step);
  for (let i = 0; i <= n; i++) { const t = Math.min(end, i * step); out[t.toFixed(2)] = K.at(ks, t).map(v => Math.round(v * 1000) / 1000); }
  return out;
}

// act 에 크기 (s) 를 더함: bones = { 뼈: { r, p, s } }
export const act2 = (K, len, bones, o = {}) => ({
  animation_length: len, override_previous_animation: true, ...o,
  bones: Object.fromEntries(Object.entries(bones).map(([n, { r, p, s }]) => [n, {
    ...(r ? { rotation: curve(K, r) } : {}), ...(p ? { position: curve(K, p) } : {}), ...(s ? { scale: curve(K, s) } : {}),
  }])),
});

// 0.05초 표 { "0.00": [x, y, z], … } 의 t 초 값 (선형)
export function sample(tab, t) {
  // 열쇠 글자는 "0.00" · "0.4" 처럼 섞일 수 있음 → 숫자 · 값 짝으로
  const ks = Object.entries(tab).map(([k, v]) => [Number(k), v]).sort((a, b) => a[0] - b[0]);
  if (!ks.length) return [0, 0, 0];
  if (t <= ks[0][0]) return ks[0][1].slice();
  if (t >= ks[ks.length - 1][0]) return ks[ks.length - 1][1].slice();
  let lo = 0, hi = ks.length - 1;
  while (hi - lo > 1) { const m = (lo + hi) >> 1; if (ks[m][0] <= t) lo = m; else hi = m; }
  const a = ks[lo][1], b = ks[hi][1], u = (t - ks[lo][0]) / (ks[hi][0] - ks[lo][0]);
  return a.map((v, i) => v + (b[i] - v) * u);
}

const CH = ['rotation', 'position', 'scale'];

// 캔버스 동작을 시간만 바꿔 다시 씀: segs = [[새 t0, 새 t1, 옛 t0, 옛 t1], …] (새 시간 0 ~ len 을 덮음)
export function retime(anim, segs, len, o = {}) {
  const old = t => { for (const [a, b, c, d] of segs) if (t >= a - 1e-9 && t <= b + 1e-9) return c + (d - c) * (b > a ? (t - a) / (b - a) : 1); return segs[segs.length - 1][3]; };
  const bones = {};
  for (const [bn, ch] of Object.entries(anim.bones)) {
    const nb = {};
    for (const c of CH) {
      if (!ch[c]) continue;
      if (typeof ch[c] !== 'object' || Array.isArray(ch[c])) throw new Error(`retime: ${bn}.${c} 는 표가 아님`);
      const out = {}, n = Math.round(len / 0.05);
      for (let i = 0; i <= n; i++) { const t = Math.min(len, i * 0.05); out[t.toFixed(2)] = sample(ch[c], old(t)).map(v => Math.round(v * 1000) / 1000); }
      nb[c] = out;
    }
    bones[bn] = nb;
  }
  return { animation_length: len, override_previous_animation: true, ...o, bones };
}

// 반복 동작 (0.05초 표) 을 len 초 한 번 동작으로: 처음 fin 초에 쉬는 자세에서 들어가고, 끝 fout 초에 쉬는 자세로 돌아옴 (그 사이는 반복)
export function stretchLoop(anim, len, fin, fout, o = {}) {
  const L = anim.animation_length;
  const env = t => { const io = u => 0.5 - 0.5 * Math.cos(Math.PI * Math.max(0, Math.min(1, u))); return Math.min(io(t / fin), io((len - t) / fout)); };
  const bones = {};
  for (const [bn, ch] of Object.entries(anim.bones)) {
    const nb = {};
    for (const c of CH) {
      if (!ch[c]) continue;
      const rest = c === 'scale' ? 1 : 0, out = {}, n = Math.round(len / 0.05);
      for (let i = 0; i <= n; i++) {
        const t = Math.min(len, i * 0.05), w = env(t), v = sample(ch[c], t % L);
        out[t.toFixed(2)] = v.map(x => Math.round((rest + (x - rest) * w) * 1000) / 1000);
      }
      nb[c] = out;
    }
    bones[bn] = nb;
  }
  return { animation_length: len, override_previous_animation: true, ...o, bones };
}

// 0.1초마다 번갈아 (캔버스 flutter · flapA 와 같음)
export const flutter = (t0, t1, a, b, step = 0.1) => Array.from({ length: Math.round((t1 - t0) / step) }, (_, k) => [+(t0 + (k + 1) * step).toFixed(2), k % 2 ? a : b, 'io']);
