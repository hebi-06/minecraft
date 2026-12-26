// 공허의 기사 (PC) 게임 동작 · 상태 텍스처 (2026-12-20 — 사용자 "보스 모델링 … 공허 기사 … pc 서버로 옮긴 만큼 더 손볼거고" ·
// "지금 디자인 그대로 더 정교하게": 예전 모바일 모델 (사용자 디자인 · 128 텍스처) 을 캔버스의 PC 모델 (같은 디자인 — 금테 검은 판금 · 보랏빛 보석 ·
// 뿔 투구 · 잠식된 오른팔 · 룬 장검 · 갈라진 망토) 로).
//
// 캔버스 동작은 자바 판 패턴 (BossVoidKnight 0.33.0) 의 시각에 맞춰 한 덩어리로 짜여 있음 (내려베기 0.90 타격 · 박힌 칼 2.40 까지 …). 모듈은 패턴마다
// X_ready (선딜레이 시작) → X (타격 LEAD 2틱 앞) → X_rec (빈틈 끝) 을 따로 틂 → 캔버스 동작을 그 시각에서 잘라 셋으로 나눔 (cut — 앞 조각은 끝 자세 유지:
// 다음 조각이 늦게 와도 (각성 뒤 선딜레이 × 0.85 는 일찍 옴) 끊김이 작음). 3연격의 셋째는 모듈이 combo3 · combo3_rec 를 틂 (예전엔 내려베기 조각을 빌림).
//
// 이름 (모듈 · 늘 켜 둠): idle · stride (rpg:gait — 걸음을 시간으로) · strafe · strafeL (rpg:strafe ±) · hurt (q.hurt_time) · dash · dash_stop · backstep
//   · cleave_ready · cleave · cleave_rec (내려베기) · thrust_ready · thrust · thrust_rec (돌진 찌르기) · leap_ready · leap_air · slam · slam_rec (도약 내려찍기)
//   · spin_ready · spin · spin_rec (회전 베기) · vanish · appear · blink_slash · blink_rec (균열 걸음) · combo1_ready · combo1 · combo2 · combo3_ready · combo3 ·
//   combo3_rec (3연격) · cross_ready · cross · cross_rec (공허 참) · roar (각성) · attack (원거리 균열 파편 — 캔버스 shard) · spawn (등장) · die (죽음)
import { act2, retime, sample } from './kit.mjs';

// 캔버스 attack (내려베기) 은 모듈의 원거리 견제 이름 attack 으로 바꿔 씀 (내려베기는 cleave* 조각) · thrust · spin 은 모듈의 타격 조각 이름
export const REPLACE = ['attack', 'thrust', 'spin'];
export const ALIAS = { backstep: 'back' };

// 2페이즈 텍스처 (렌더 컨트롤러 Array.skin[rpg:phase]): 공허 빛이 더 세고 밝게 (수정 · 불길 · 보석 · 금 간 판의 금)
export function variants(K) {
  return {
    rage: {
      gem: K.mat('#d2a4ff', 'glow', { glow: 1, light: '#ffffff' }),
      crystal: K.mat('#b07bff', 'glow', { glow: 1, light: '#ffffff', dark: '#3c1478' }),
      voidf: K.mat('#a066ff', 'fire', { glow: 1, dark: '#3c1478', light: '#ffffff' }),
      plateC: K.mat('#2e2840', 'plate', { crack: 'w', light: '#e0d0ff' }),
    },
  };
}

const T = 'q.life_time';
const CH = ['rotation', 'position', 'scale'];

// 캔버스 동작 a 의 [t0, t1] 조각 (길이 t1 − t0, 끝 자세 유지 — 다음 조각까지)
const cut = (a, t0, t1, hold = true) => retime(a, [[0, +(t1 - t0).toFixed(2), t0, t1]], +(t1 - t0).toFixed(2), hold ? { loop: 'hold_on_last_frame' } : {});

// 동작 a 의 t 초 자세 (뼈 → 채널 → 값)
function poseOf(a, t) {
  const out = {};
  for (const [bn, ch] of Object.entries(a.bones)) {
    out[bn] = {};
    for (const c of CH) if (ch[c] && typeof ch[c] === 'object' && !Array.isArray(ch[c])) out[bn][c] = sample(ch[c], t);
  }
  return out;
}

// 동작 a 의 처음 dur 초를 자세 from 에서 부드럽게 넘어오게 (from 에만 있는 뼈는 쉬는 값으로 돌아감)
function blendIn(a, from, dur) {
  const len = a.animation_length, n = Math.round(len / 0.05);
  const w = t => { const u = Math.min(1, t / dur); return u * u * (3 - 2 * u); };
  const bones = {};
  const names = new Set([...Object.keys(a.bones), ...Object.keys(from)]);
  for (const bn of names) {
    const nb = {};
    for (const c of CH) {
      const tab = a.bones[bn]?.[c];
      const f = from[bn]?.[c];
      if (!tab && !f) continue;
      const rest = c === 'scale' ? [1, 1, 1] : [0, 0, 0];
      const out = {};
      for (let i = 0; i <= n; i++) {
        const t = Math.min(len, i * 0.05), k = w(t);
        const v = tab ? sample(tab, t) : rest, s = f || rest;
        out[t.toFixed(2)] = v.map((x, j) => Math.round((s[j] + (x - s[j]) * k) * 1000) / 1000);
      }
      nb[c] = out;
    }
    bones[bn] = nb;
  }
  return { ...a, bones };
}

// 두 동작을 이어 붙임 (b 는 a 의 끝 자세에서 blend 초 동안 넘어옴)
function chain(a, b, blend, o = {}) {
  const bb = blendIn(b, poseOf(a, a.animation_length), blend);
  const la = a.animation_length, len = +(la + bb.animation_length).toFixed(2), n = Math.round(len / 0.05);
  const bones = {};
  for (const bn of new Set([...Object.keys(a.bones), ...Object.keys(bb.bones)])) {
    const nb = {};
    for (const c of CH) {
      const ta = a.bones[bn]?.[c], tb = bb.bones[bn]?.[c];
      if (!ta && !tb) continue;
      const rest = c === 'scale' ? [1, 1, 1] : [0, 0, 0];
      const out = {};
      for (let i = 0; i <= n; i++) {
        const t = Math.min(len, i * 0.05);
        const v = t <= la + 1e-9 ? (ta ? sample(ta, t) : rest) : (tb ? sample(tb, t - la) : rest);
        out[t.toFixed(2)] = v.map(x => Math.round(x * 1000) / 1000);
      }
      nb[c] = out;
    }
    bones[bn] = nb;
  }
  return { animation_length: len, override_previous_animation: true, ...o, bones };
}

// 동작 a 의 끝 자세를 extra 초 더 들고 있으면서 뼈마다 회전 add 를 부드럽게 더함
function holdExtend(a, extra, add, o = {}) {
  const la = a.animation_length, len = +(la + extra).toFixed(2), n = Math.round(len / 0.05);
  const bones = {};
  for (const bn of new Set([...Object.keys(a.bones), ...Object.keys(add)])) {
    const nb = {};
    for (const c of CH) {
      const tab = a.bones[bn]?.[c];
      const plus = c === 'rotation' ? add[bn] : null;
      if (!tab && !plus) continue;
      const rest = c === 'scale' ? [1, 1, 1] : [0, 0, 0];
      const out = {};
      for (let i = 0; i <= n; i++) {
        const t = Math.min(len, i * 0.05);
        const v = tab ? sample(tab, Math.min(t, la)) : rest;
        const u = t <= la ? 0 : (t - la) / extra, k = u * u * (3 - 2 * u);
        out[t.toFixed(2)] = v.map((x, j) => Math.round((x + (plus ? plus[j] * k : 0)) * 1000) / 1000);
      }
      nb[c] = out;
    }
    bones[bn] = nb;
  }
  return { ...a, animation_length: len, ...o, bones };
}

export default function anims(K, mob) {
  const c = mob.anims;
  const out = {};

  // ── 걸음 (늘 켜 둠, 무게 rpg:gait): 캔버스 걷기를 시간으로 (모듈이 틱마다 옮기는 몸 — 걸은 거리가 늘지 않음), 한 걸음 0.5초 ──
  out.stride = JSON.parse(JSON.stringify(c.walk).replace(/q\.modified_distance_moved \* 30/g, `${T} * 360`).replace(/q\.modified_move_speed/g, '1'));
  if (JSON.stringify(out.stride).includes('modified_')) throw new Error('void_knight stride: 걷기 식을 시간으로 바꾸지 못함');

  // ── 맞음 (늘 켜 둠): 가슴 · 머리 움찔 ──
  const F = 'math.pow(q.hurt_time / 10, 2)';
  out.hurt = { loop: true, bones: { chest: { rotation: [`-${F} * 4`, 0, `${F} * 2`] }, head: { rotation: [`-${F} * 8`, 0, `${F} * 4`] } } };

  // ── 달려듦 (모듈 dash — 이동 컨트롤러에서 다음까지 유지): 걸음 (stride) 위에 몸을 숙이고 칼을 낮게 앞으로 · 망토가 뒤로 (0.3초에 들어감) ──
  out.dash = act2(K, 0.3, {
    chest: { r: [[0, K.Z], [0.3, [10, 0, 0], 'io']] },
    head: { r: [[0, K.Z], [0.3, [-8, 0, 0], 'io']] },
    rightCape: { r: [[0, K.Z], [0.3, [-22, 0, 0], 'io']] }, leftCape: { r: [[0, K.Z], [0.3, [-22, 0, 0], 'io']] },
  }, { loop: 'hold_on_last_frame', override_previous_animation: false });
  // 멈춤 (0.45초): 미끄러지며 몸을 젖혀 버팀 → 제자리
  out.dash_stop = act2(K, 0.45, {
    body: { r: [[0, K.Z], [0.12, [-6, 0, 0], 'out'], [0.45, K.Z, 'io']], p: [[0, K.Z], [0.12, [0, -3, 0], 'out'], [0.45, K.Z, 'io']] },
    chest: { r: [[0, [10, 0, 0]], [0.12, [-8, 0, 0], 'out'], [0.45, K.Z, 'io']] },
    rightCape: { r: [[0, [-22, 0, 0]], [0.16, [18, 0, 0], 'out'], [0.45, K.Z, 'io']] }, leftCape: { r: [[0, [-22, 0, 0]], [0.16, [18, 0, 0], 'out'], [0.45, K.Z, 'io']] },
  });

  // ── 내려베기 (모듈 windup 18 · open 30 — 캔버스 attack: 0.72 버팀 끝 · 0.90 타격 · 2.40 까지 박힌 칼 · 3.0 제자리) ──
  const cleave = c.attack;
  out.cleave_ready = cut(cleave, 0, 0.72);
  out.cleave = cut(cleave, 0.80, 2.40);
  out.cleave_rec = cut(cleave, 2.40, 3.0, false);

  // ── 돌진 찌르기 (windup 16 · time 5 · rec 27틱 — 캔버스 thrust: 0.66 당김 끝 · 0.80 타격 · 1.20 까지 돌진 · 1.8 제자리) ──
  out.thrust_ready = cut(c.thrust, 0, 0.66);
  out.thrust = cut(c.thrust, 0.70, 1.35);
  out.thrust_rec = cut(c.thrust, 1.35, 1.8, false);

  // ── 도약 내려찍기 (windup 20 · jump 12 · open 30 — 캔버스 leap: 0.40 박차고 뜀 · 1.00 타격 · 2.50 까지 박힌 칼 · 3.2 제자리) ──
  out.leap_ready = cut(c.leap, 0, 0.40);
  out.leap_air = cut(c.leap, 0.40, 0.88);
  out.slam = cut(c.leap, 0.90, 2.50);
  out.slam_rec = cut(c.leap, 2.50, 3.2, false);

  // ── 회전 베기 (windup 20 · open 30 — 캔버스 spin: 0.85 감음 끝 · 1.00 타격 · 2.0 내려앉아 제자리 (몸 회전 −360 = 0)) ──
  out.spin_ready = cut(c.spin, 0, 0.85);
  out.spin = cut(c.spin, 0.90, 2.0);
  out.spin_rec = cut(c.spin, 1.95, 2.0, false);

  // ── 균열 걸음 (vanish 7 · hidden 14 · windup 12 · rec +8 — 캔버스 rift: 0.35 땅속 · 1.05 솟구침 · 1.65 타격 · 2.3 제자리) ──
  out.vanish = cut(c.rift, 0, 0.35);
  out.appear = cut(c.rift, 1.05, 1.50);
  out.blink_slash = cut(c.rift, 1.55, 2.05);
  out.blink_rec = cut(c.rift, 2.05, 2.3, false);

  // ── 3연격 (windup 12 · 10 · 16 · open 30 — 캔버스 combo: 타격 0.60 · 1.10 · 1.90, 1.75 까지 셋째를 치켜들고 버팀) ──
  out.combo1_ready = cut(c.combo, 0, 0.48);
  out.combo1 = cut(c.combo, 0.50, 1.0);
  out.combo2 = cut(c.combo, 1.0, 1.10);
  out.combo3_ready = cut(c.combo, 1.10, 1.78);
  out.combo3 = cut(c.combo, 1.80, 2.05);
  out.combo3_rec = cut(c.combo, 2.05, 2.6, false);

  // ── 공허 참 (leap_ready → leap_air 1틱 → cross_ready 12틱 (내려앉음) → cross 70틱 → 72틱 타격 → cross_rec 122틱 — 캔버스 voidcut:
  //   0 ~ 0.6 경례 · 3.2 까지 모음 · 3.45 머리 위로 젖힘 · 3.60 무릎 꿇고 내리꽂음 · 5.1 까지 박힌 칼 · 5.8 제자리) ──
  //   cross_ready = 도약 공중 자세에서 0.3초에 경례로 넘어와 (내려앉음) 모음 · 젖힘 (캔버스 0 ~ 3.45 를 2.9초로)
  const vc = c.voidcut;
  const gather = retime(vc, [[0, 2.9, 0, 3.45]], 2.9, { loop: 'hold_on_last_frame' });
  out.cross_ready = blendIn(gather, poseOf(out.leap_air, out.leap_air.animation_length), 0.3);
  out.cross = cut(vc, 3.50, 5.10);
  out.cross_rec = cut(vc, 5.10, 5.8, false);

  // ── 원거리 균열 파편 (모듈 attack · far windup 30 — 캔버스 shard: 1.50 던짐) ──
  out.attack = JSON.parse(JSON.stringify(c.shard));

  // ── 등장 (모듈 spawn — ARRIVE 40틱): 균열에서 솟구쳐 나와 (캔버스 rift 1.05 ~ 1.40) 가슴을 젖히고 두 팔을 V 로 (캔버스 roar 0.6 ~ 2.4) ──
  const rise = cut(c.rift, 1.0, 1.40, false);
  const cry = cut(c.roar, 0.6, 2.4, false);
  out.spawn = chain(rise, cry, 0.35, { loop: 'hold_on_last_frame' });
  // spawn 끝 자세에서 쉬는 자세로 (다음 동작이 덮을 때까지 들고 있지 않게 — 0.4초)
  out.spawn = chain(out.spawn, act2(K, 0.4, { body: { r: [[0, K.Z], [0.4, K.Z]] } }), 0.4);

  // ── 죽음 (모듈 die — 유지): 칼을 앞 땅에 꽂으며 무릎을 꿇음 (캔버스 voidcut 3.40 ~ 4.20 을 1.4초로) → 그대로 0.8초 동안 고개 · 가슴을 떨굼 ──
  const kneel = retime(vc, [[0, 1.4, 3.40, 4.20]], 1.4);
  out.die = holdExtend(kneel, 0.8, { head: [34, 0, 6], chest: [10, 0, 0] }, { loop: 'hold_on_last_frame' });

  // ── 2026-12-26 덧붙임 (사용자 "다른 보스도 광역으로 때리는 기믹 모션 같은것들 넣어줘" — boss.MoreVoidKnight) ──
  // 차원 붕괴 (rend — 2.3초, 끝 자세 유지): 칼을 세워 모음 (캔버스 voidcut 0 ~ 3.45 를 1.3초로) → 무릎 꿇고 땅에 꽂음 (3.45 ~ 3.70 을 0.25초 — 1.55초에 꽂힘)
  //   → 꽂은 채 버팀 (3.70 ~ 4.60) · rend_rec (voidcut 5.10 ~ 5.8 — 칼을 뽑고 일어남)
  out.rend = retime(vc, [[0, 1.3, 0, 3.45], [1.3, 1.55, 3.45, 3.70], [1.55, 2.3, 3.70, 4.60]], 2.3, { loop: 'hold_on_last_frame' });
  out.rend_rec = cut(vc, 5.10, 5.8, false);
  // 공허의 발자국 (brand — 1.8초): 두 팔을 벌려 포효하듯 (캔버스 roar 0.3 ~ 1.5 를 0.9초로) → 왼손을 뻗어 표식을 날림 (shard 1.2 ~ 1.6 을 0.4초 — 1.2초에 날림)
  //   → 돌아옴 (shard 1.6 ~ 2.1)
  out.brand = chain(retime(c.roar, [[0, 0.9, 0.3, 1.5]], 0.9), retime(c.shard, [[0, 0.4, 1.2, 1.6], [0.4, 0.9, 1.6, 2.1]], 0.9), 0.2);

  return out;
}
