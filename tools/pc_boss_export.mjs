// PC 보스 모델 뽑기: 디자인 캔버스 「Mobile mark weapon design」 의 project/pc/*.js (pc-bosses.js 의 BOSSES) →
// <out>/<id>/ 에 <id>.geo.json · <id>.animation.json · <id>.png (색) · <id>_glow.png (발광 — 빛나는 픽셀만) · <id>.meta.json
// 계산은 캔버스의 블록벤치 내보내기 (pc-export.js geoJson · animJson) 와 같음. 크기 (meta.size) 는 보기 페이지 sizeOf() 와 같은 규칙.
// 쓰는 법: node tools/pc_boss_export.mjs <캔버스 project 폴더> <out 폴더> [id ...]
import { pathToFileURL } from 'node:url';
import path from 'node:path';
import fs from 'node:fs';
import zlib from 'node:zlib';

const [root, out, ...only] = process.argv.slice(2);
if (!root || !out) throw new Error('쓰는 법: node tools/pc_boss_export.mjs <project 폴더> <out 폴더> [id ...]');

// paint() 는 document.createElement('canvas') → getContext('2d') → createImageData / putImageData 만 씀
globalThis.document = {
  createElement: () => {
    const c = { width: 0, height: 0, img: null };
    c.getContext = () => ({
      createImageData: (w, h) => ({ width: w, height: h, data: new Uint8ClampedArray(w * h * 4) }),
      putImageData: img => { c.img = img; },
    });
    return c;
  },
};

const imp = f => import(pathToFileURL(path.join(root, f)).href);
const { BOSSES } = await imp('pc/pc-bosses.js');
const { paint } = await imp('pc/pc-tex.js');
const { geoJson, animJson } = await imp('pc/pc-export.js');

// ---------------------------------------------------------------- PNG (RGBA 8bit, 필터 없음)
const CRC = (() => { const t = new Uint32Array(256); for (let n = 0; n < 256; n++) { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; t[n] = c >>> 0; } return t; })();
const crc32 = b => { let c = 0xffffffff; for (let i = 0; i < b.length; i++) c = CRC[(c ^ b[i]) & 255] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
function chunk(type, data) {
  const len = Buffer.alloc(4); len.writeUInt32BE(data.length);
  const td = Buffer.concat([Buffer.from(type, 'ascii'), data]);
  const crc = Buffer.alloc(4); crc.writeUInt32BE(crc32(td));
  return Buffer.concat([len, td, crc]);
}
function png(img) {
  const { width: w, height: h, data } = img;
  const raw = Buffer.alloc((w * 4 + 1) * h);
  for (let y = 0; y < h; y++) {
    raw[y * (w * 4 + 1)] = 0;
    Buffer.from(data.buffer, data.byteOffset + y * w * 4, w * 4).copy(raw, y * (w * 4 + 1) + 1);
  }
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4); ihdr[8] = 8; ihdr[9] = 6; ihdr[10] = 0; ihdr[11] = 0; ihdr[12] = 0;
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw, { level: 9 })), chunk('IEND', Buffer.alloc(0))]);
}

// ---------------------------------------------------------------- 크기 (boss_metrics.mjs sizeOf 와 같음)
const DEG = Math.PI / 180;
const Rx = a => [1, 0, 0, 0, Math.cos(a), -Math.sin(a), 0, Math.sin(a), Math.cos(a)];
const Ry = a => [Math.cos(a), 0, Math.sin(a), 0, 1, 0, -Math.sin(a), 0, Math.cos(a)];
const Rz = a => [Math.cos(a), -Math.sin(a), 0, Math.sin(a), Math.cos(a), 0, 0, 0, 1];
const mm = (A, B) => [0, 1, 2].flatMap(i => [0, 1, 2].map(j => A[i * 3] * B[j] + A[i * 3 + 1] * B[3 + j] + A[i * 3 + 2] * B[6 + j]));
const mv = (A, v) => [0, 1, 2].map(i => A[i * 3] * v[0] + A[i * 3 + 1] * v[1] + A[i * 3 + 2] * v[2]);
const add = (a, b) => a.map((x, i) => x + b[i]);
const sub = (a, b) => a.map((x, i) => x - b[i]);
const eul = (r = [0, 0, 0]) => mm(Rz(r[2] * DEG), mm(Ry(-r[1] * DEG), Rx(-r[0] * DEG)));
const r2 = x => Math.round(x * 100) / 100;
function sizeOf(mob, cubes) {
  const B = Object.fromEntries(mob.bones.map(b => [b.name, b])), W = {};
  const xf = n => {
    if (W[n]) return W[n];
    const b = B[n], pp = b.parent ? B[b.parent].pivot : [0, 0, 0], L = { R: eul(b.rot), t: sub(b.pivot, pp) };
    if (!b.parent) return (W[n] = L);
    const P = xf(b.parent);
    return (W[n] = { R: mm(P.R, L.R), t: add(mv(P.R, L.t), P.t) });
  };
  const lo = [Infinity, Infinity, Infinity], hi = [-Infinity, -Infinity, -Infinity];
  for (const c of cubes) {
    const M = xf(c.bone), p = B[c.bone].pivot, ctr = c.o.map((v, i) => v + c.s[i] / 2);
    for (let k = 0; k < 8; k++) {
      const corner = [0, 1, 2].map(i => ((k >> i) & 1 ? 0.5 : -0.5) * c.s[i]);
      const q = c.r ? add(mv(eul(c.r), add(sub(ctr, c.p), corner)), sub(c.p, p)) : add(sub(ctr, p), corner);
      const w = add(mv(M.R, q), M.t);
      w.forEach((v, i) => { lo[i] = Math.min(lo[i], v); hi[i] = Math.max(hi[i], v); });
    }
  }
  // 모델 단위 (픽셀) — 블록 = 값 × 배율 / 16
  return { lo: lo.map(r2), hi: hi.map(r2) };
}

// 새 동작: tools/pc_anims/<id>.mjs (default (K, mob) → { 이름: 동작 } · REPLACE = 캔버스 동작을 바꾸는 이름 · ALIAS = { 새 이름: 있는 이름 } 복사
//   · bones(K, mob) = 게임에 맞춘 뼈 (2026-12-04 요르문간드: 똬리 꼬리를 곧게 · 머리를 원점으로 — 이름은 그대로))
const K = await imp('pc/pc-kit.js');
const here = path.dirname(new URL(import.meta.url).pathname);
async function extra(mob) {
  const f = path.join(here, 'pc_anims', `${mob.id}.mjs`);
  if (!fs.existsSync(f)) return { anims: {}, from: {} };
  const m = await import(pathToFileURL(f).href);
  if (m.bones) mob = { ...mob, bones: m.bones(K, mob) };
  const add = m.default(K, mob), replace = new Set(m.REPLACE || []), alias = m.ALIAS || {};
  const anims = { ...mob.anims }, from = Object.fromEntries(Object.keys(mob.anims).map(k => [k, 'canvas']));
  for (const [k, a] of Object.entries(add)) {
    if (anims[k] && !replace.has(k)) throw new Error(`${mob.id}: 동작 이름이 캔버스와 겹침 ${k} (REPLACE 에 넣어야 함)`);
    anims[k] = a; from[k] = from[k] ? 'replaced' : 'new';
  }
  for (const [k, src] of Object.entries(alias)) {
    if (!anims[src]) throw new Error(`${mob.id}: 별칭 ${k} → 없는 동작 ${src}`);
    if (anims[k]) throw new Error(`${mob.id}: 별칭 이름이 겹침 ${k}`);
    anims[k] = JSON.parse(JSON.stringify(anims[src])); from[k] = `alias:${src}`;
  }
  const names = new Set(mob.bones.map(b => b.name));
  for (const [k, a] of Object.entries(anims)) for (const bn of Object.keys(a.bones || {})) if (!names.has(bn)) throw new Error(`${mob.id}.${k}: 없는 뼈 ${bn}`);
  return { anims, from, bones: m.bones ? mob.bones : null };
}

fs.mkdirSync(out, { recursive: true });
for (const mob0 of BOSSES) {
  if (only.length && !only.includes(mob0.id)) continue;
  const ex = await extra(mob0);
  const mob = Object.keys(ex.from).length ? { ...mob0, anims: ex.anims, ...(ex.bones ? { bones: ex.bones } : {}) } : mob0;
  const T = paint(mob);
  const dir = path.join(out, mob.id);
  fs.mkdirSync(dir, { recursive: true });
  fs.writeFileSync(path.join(dir, `${mob.id}.geo.json`), JSON.stringify(geoJson(mob, T), null, 1));
  fs.writeFileSync(path.join(dir, `${mob.id}.animation.json`), JSON.stringify(animJson(mob)));
  fs.writeFileSync(path.join(dir, `${mob.id}.png`), png(T.col.img));
  fs.writeFileSync(path.join(dir, `${mob.id}_glow.png`), png(T.glow.img));
  const meta = {
    id: mob.id, name: mob.name, title: mob.title, scale: mob.scale, tw: T.tw, th: T.th,
    bounds: sizeOf(mob, T.cubes), hit: mob.hit || null, modes: mob.modes || null,
    bones: mob.bones.map(b => ({ name: b.name, parent: b.parent || null, pivot: b.pivot, rot: b.rot || null, cubes: (b.cubes || []).length })),
    anims: Object.fromEntries(Object.entries(mob.anims).map(([k, a]) => [k, { length: a.animation_length ?? null, loop: a.loop ?? null, from: ex.from[k] || 'canvas' }])),
  };
  fs.writeFileSync(path.join(dir, `${mob.id}.meta.json`), JSON.stringify(meta, null, 1));
  console.log(mob.id, `${T.tw}x${T.th}`, 'bones', mob.bones.length, 'cubes', T.cubes.length, 'anims', Object.keys(mob.anims).join(' '));
  const f = path.join(here, 'pc_anims', `${mob0.id}.mjs`);
  if (!fs.existsSync(f)) continue;
  const m = await import(pathToFileURL(f).href);
  // 2026-12-04 상태 텍스처 (tools/pc_anims/<id>.mjs 의 variants(K, mob) = { 이름: 재질 바꿈 } — 같은 재질 이름 · 같은 칸 배치) → <id>_<이름>.png · _glow.png
  const geo0 = JSON.stringify(geoJson(mob, T));
  for (const [vn, ov] of Object.entries(m.variants ? m.variants(K, mob) : {})) {
    const vmob = { ...mob, mats: { ...mob.mats, ...ov } };
    const VT = paint(vmob);
    if (VT.tw !== T.tw || VT.th !== T.th || JSON.stringify(geoJson(vmob, VT)) !== geo0) throw new Error(`${mob.id}: 상태 텍스처 ${vn} 의 칸 배치가 다름`);
    fs.writeFileSync(path.join(dir, `${mob.id}_${vn}.png`), png(VT.col.img));
    fs.writeFileSync(path.join(dir, `${mob.id}_${vn}_glow.png`), png(VT.glow.img));
    console.log('  variant', vn, Object.keys(ov).join(' '));
  }
  // 그 보스의 소품 (tools/pc_anims/<id>.mjs 의 props(K, mob) — 같은 재질 · 칠하기)
  for (const pr of (m.props ? m.props(K, mob0) : [])) {
    const PT = paint(pr);
    const pd = path.join(out, pr.id);
    fs.mkdirSync(pd, { recursive: true });
    fs.writeFileSync(path.join(pd, `${pr.id}.geo.json`), JSON.stringify(geoJson(pr, PT), null, 1));
    fs.writeFileSync(path.join(pd, `${pr.id}.animation.json`), JSON.stringify(animJson(pr)));
    fs.writeFileSync(path.join(pd, `${pr.id}.png`), png(PT.col.img));
    fs.writeFileSync(path.join(pd, `${pr.id}_glow.png`), png(PT.glow.img));
    // 2026-12-21 소품 상태 텍스처 (pr.variants = { 이름: 재질 바꿈 } — 수르트의 핵 fist · crown): 같은 칸 배치 → <id>_<이름>.png · _glow.png
    const pgeo = JSON.stringify(geoJson(pr, PT));
    for (const [vn, ov] of Object.entries(pr.variants || {})) {
      const vp = { ...pr, mats: { ...pr.mats, ...ov } }, VT = paint(vp);
      if (VT.tw !== PT.tw || VT.th !== PT.th || JSON.stringify(geoJson(vp, VT)) !== pgeo) throw new Error(`${pr.id}: 상태 텍스처 ${vn} 의 칸 배치가 다름`);
      fs.writeFileSync(path.join(pd, `${pr.id}_${vn}.png`), png(VT.col.img));
      fs.writeFileSync(path.join(pd, `${pr.id}_${vn}_glow.png`), png(VT.glow.img));
      console.log('  prop variant', pr.id, vn);
    }
    console.log('  prop', pr.id, `${PT.tw}x${PT.th}`, 'cubes', PT.cubes.length, 'size px', JSON.stringify(sizeOf(pr, PT.cubes)));
  }
}
