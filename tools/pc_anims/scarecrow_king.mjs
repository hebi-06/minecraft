// 허수아비 킹 PC 모델 새 동작 (2026-12-04). 캔버스 동작: idle · walk · attack (낫 베기 0.8초 타격) · harvest (수확의 낫 5.0초) · cast (시전 0.9초) · roar (등장 · 웃음) · stagger (반복).
// 모듈 (BossScarecrow) 이 부르는 이름: slash (엔진 평타 — attack 별칭) · raise (수확의 낫 — harvest 별칭) · cast · point · vanish · appear · stagger · tell,
// 새 패턴: smite (불붙은 밀밭 — 땅 내려찍기 0.8초) · kick (굴러오는 큰 호박 — 0.55초) · roar (허수아비 군대), 분신: no_crow (까마귀 숨김).
import { act2, retime, stretchLoop, flutter, sample } from './kit.mjs';

export const ALIAS = { slash: 'attack', raise: 'harvest' };
// 캔버스의 stagger (2.0초 반복) 를 5.0초 한 번 동작으로 바꿈 (진짜를 찾았을 때 100틱)
export const REPLACE = ['stagger'];

export default function anims(K, mob) {
  const Z = K.Z;
  const SKL = [1, -1].map(sx => {
    const s = sx > 0 ? 'right' : 'left';
    return { thigh: `${s}Leg`, shin: `${s}Shin`, foot: `${s}Foot`, at: [6 * sx, 5, -1], ax: [[`${s}Leg`, 0], [`${s}Shin`, 0], [`${s}Leg`, 2]], knee: [1, 1], yaw: true };
  });
  const plant = (len, body, legs = SKL) => K.plant(mob.bones, len, { body }, legs);
  // 까마귀 날개 (캔버스 wings 와 같음: a = 0 접음)
  const wings = ks => ({
    crowWingR: { r: ks.map(([t, a, e]) => [t, [+(a * 0.9).toFixed(1), 0, 0], e]) },
    crowWingL: { r: ks.map(([t, a, e]) => [t, [+(a * 0.35).toFixed(1), 0, -a], e]) },
  });
  const out = {};

  // 가리키기 (1.0초, 0.45초에 가리킴 — 짚단 감옥): 왼팔을 앞으로 뻗어 짚 손가락으로 대상을 가리킴 · 까마귀가 퍼덕
  const PB = { r: [[0, Z], [0.25, [-3, -5, 0], 'io'], [0.45, [3, 4, 0], 'hit'], [0.75, [2, 3, 0], 'lin'], [1.0, Z, 'io']],
    p: [[0, Z], [0.25, [0, 0, 0.8], 'io'], [0.45, [0, -1.2, -1], 'hit'], [0.75, [0, -1, -0.8], 'lin'], [1.0, Z, 'io']] };
  out.point = act2(K, 1.0, {
    body: PB, ...plant(1.0, PB),
    chest: { r: [[0, Z], [0.25, [-6, -8, 0], 'io'], [0.45, [6, 6, 0], 'hit'], [0.75, [5, 5, 0], 'lin'], [1.0, Z, 'io']] },
    head: { r: [[0, Z], [0.25, [-12, 6, -6], 'io'], [0.45, [8, -4, 0], 'hit'], [0.75, [7, -4, 0], 'lin'], [1.0, Z, 'io']] },
    leftArm: { r: [[0, Z], [0.25, [-10, 0, -70], 'io'], [0.45, [-82, 0, 40], 'hit'], [0.75, [-80, 0, 38], 'lin'], [1.0, Z, 'io']] },
    leftForearm: { r: [[0, Z], [0.25, [0, 0, -28], 'io'], [0.45, [0, 0, -26], 'hit'], [0.75, [0, 0, -24], 'lin'], [1.0, Z, 'io']] },
    leftHand: { r: [[0, Z], [0.25, [0, 0, -20], 'io'], [0.45, [0, 0, 2], 'hit'], [1.0, Z, 'io']] },
    cape: { r: [[0, Z], [0.3, [12, 0, 0], 'io'], [0.6, [8, 0, 0], 'io'], [1.0, Z, 'io']] },
    crowHead: { r: [[0, Z], [0.25, [-28, 0, 0], 'io'], [0.6, [-10, 0, 0], 'io'], [1.0, Z, 'io']] },
    ...wings([[0, 0], [0.2, 60, 'out'], ...flutter(0.2, 0.6, 75, 30), [1.0, 0, 'io']]),
  });

  // 사라짐 (0.6초 — 0.6초에 분신 사이에서 나타남): 몸을 웅크리며 짚이 오그라들듯 빙글 돌며 땅으로 꺼져 작아짐 (끝 자세 그대로 — 나타남이 덮음)
  out.vanish = act2(K, 0.6, {
    body: { r: [[0, Z], [0.15, [8, 0, 0], 'io'], [0.55, [0, 540, 0], 'in'], [0.6, [0, 540, 0], 'lin']],
      p: [[0, Z], [0.15, [0, -4, 0], 'io'], [0.55, [0, -16, 0], 'in'], [0.6, [0, -16, 0], 'lin']],
      s: [[0, [1, 1, 1]], [0.15, [1.05, 0.9, 1.05], 'io'], [0.55, [0.02, 0.02, 0.02], 'in'], [0.6, [0.02, 0.02, 0.02], 'lin']] },
    chest: { r: [[0, Z], [0.15, [22, 0, 0], 'io'], [0.6, [26, 0, 0], 'lin']] },
    head: { r: [[0, Z], [0.15, [24, 0, 10], 'io'], [0.6, [30, 0, 10], 'lin']] },
    leftArm: { r: [[0, Z], [0.15, [0, 0, 44], 'io'], [0.6, [0, 0, 50], 'lin']] },
    rightArm: { r: [[0, Z], [0.15, [12, 0, -10], 'io'], [0.6, [14, 0, -12], 'lin']] },
    cape: { r: [[0, Z], [0.15, [-6, 0, 0], 'io'], [0.6, [28, 0, 0], 'in']] },
    crow: { p: [[0, Z], [0.12, [0, 3, 0], 'out'], [0.6, [0, 6, 2], 'io']] },
    ...wings([[0, 0], [0.12, 70, 'out'], ...flutter(0.12, 0.6, 85, 35)]),
  }, { loop: 'hold_on_last_frame' });

  // 나타남 (0.5초): 땅에서 빙글 돌며 솟아 짚이 부풀듯 커짐 → 두 팔을 벌리고 섬
  out.appear = act2(K, 0.5, {
    body: { r: [[0, [0, -360, 0]], [0.32, [-4, 0, 0], 'out'], [0.5, Z, 'io']],
      p: [[0, [0, -16, 0]], [0.32, [0, 1.5, 0], 'out'], [0.5, Z, 'io']],
      s: [[0, [0.02, 0.02, 0.02]], [0.32, [1.08, 1.12, 1.08], 'out'], [0.5, [1, 1, 1], 'io']] },
    chest: { r: [[0, [24, 0, 0]], [0.32, [-8, 0, 0], 'out'], [0.5, Z, 'io']] },
    head: { r: [[0, [28, 0, 10]], [0.32, [-14, 0, -4], 'out'], [0.5, Z, 'io']] },
    leftArm: { r: [[0, [0, 0, 48]], [0.32, [0, 0, -14], 'out'], [0.5, Z, 'io']] },
    rightArm: { r: [[0, [14, 0, -12]], [0.32, [0, 0, 16], 'out'], [0.5, Z, 'io']] },
    cape: { r: [[0, [28, 0, 0]], [0.32, [6, 0, 0], 'out'], [0.5, Z, 'io']] },
    ...wings([[0, 40], [0.32, 80, 'out'], [0.5, 0, 'io']]),
  });

  // 알아볼 단서 (0.8초 — 분신 중 진짜만): 어깨의 큰 까마귀가 부리를 쳐들고 울며 날갯짓, 왕이 까마귀 쪽으로 고개를 돌림
  out.tell = act2(K, 0.8, {
    head: { r: [[0, Z], [0.2, [0, -14, -8], 'io'], [0.6, [0, -12, -6], 'lin'], [0.8, Z, 'io']] },
    crow: { p: [[0, Z], [0.12, [0, 2.5, 0], 'out'], [0.6, [0, 2, 0], 'lin'], [0.8, Z, 'io']], r: [[0, Z], [0.12, [-10, 0, 0], 'out'], [0.8, Z, 'io']] },
    crowHead: { r: [[0, Z], [0.12, [-45, 0, 0], 'out'], [0.25, [-30, 15, 0], 'io'], [0.4, [-45, -10, 0], 'io'], [0.6, [-20, 0, 0], 'io'], [0.8, Z, 'io']] },
    crowTail: { r: [[0, Z], [0.12, [-25, 0, 0], 'out'], [0.6, [-15, 0, 0], 'lin'], [0.8, Z, 'io']] },
    ...wings([[0, 0], [0.1, 70, 'out'], ...flutter(0.1, 0.6, 88, 28), [0.8, 0, 'io']]),
  });

  // 비틀거림 (5.0초 한 번 — 진짜를 찾았을 때 100틱): 캔버스 반복 동작 (2.0초) 을 늘림
  out.stagger = stretchLoop(mob.anims.stagger, 5.0, 0.4, 0.6);

  // 땅 내려찍기 (1.6초, 0.80초 타격 — 불붙은 밀밭): 수확의 낫을 짧게 (치켜들기 0 ~ 0.8 → 0 ~ 0.45, 젖힘 · 내리치기 4.6 ~ 5.0 → 0.45 ~ 0.8, 박힘 · 회복)
  out.smite = retime(mob.anims.harvest, [[0, 0.45, 0, 0.8], [0.45, 0.6, 4.6, 4.75], [0.6, 0.8, 4.75, 5.0], [0.8, 1.1, 5.0, 5.3], [1.1, 1.6, 5.3, 6.0]], 1.6);

  // 발차기 (1.2초, 0.55초 타격 — 굴러오는 큰 호박): 오른발을 뒤로 감았다가 앞으로 걷어참 (왼발은 땅에) · 몸은 뒤로 젖히며 팔로 균형
  const KB = { r: [[0, Z], [0.3, [6, 0, 0], 'io'], [0.55, [-12, 0, 0], 'hit'], [0.75, [-10, 0, 0], 'lin'], [1.2, Z, 'io']],
    p: [[0, Z], [0.3, [0, -1.5, 0], 'io'], [0.55, [0, 0.5, 2.5], 'hit'], [0.75, [0, 0.5, 2.5], 'lin'], [1.2, Z, 'io']] };
  out.kick = act2(K, 1.2, {
    body: KB, ...plant(1.2, KB, [SKL[1]]),
    rightLeg: { r: [[0, Z], [0.3, [28, 0, 0], 'io'], [0.55, [-78, 0, 0], 'hit'], [0.75, [-86, 0, 0], 'out'], [1.2, Z, 'io']] },
    rightShin: { r: [[0, Z], [0.3, [58, 0, 0], 'io'], [0.55, [4, 0, 0], 'hit'], [0.75, [2, 0, 0], 'lin'], [1.2, Z, 'io']] },
    rightFoot: { r: [[0, Z], [0.3, [10, 0, 0], 'io'], [0.55, [-18, 0, 0], 'hit'], [1.2, Z, 'io']] },
    rightSkirt: { r: [[0, Z], [0.55, [-30, 0, 0], 'hit'], [0.75, [-34, 0, 0], 'out'], [1.2, Z, 'io']] },
    chest: { r: [[0, Z], [0.3, [8, 6, 0], 'io'], [0.55, [-8, -4, 0], 'hit'], [0.75, [-6, -3, 0], 'lin'], [1.2, Z, 'io']] },
    head: { r: [[0, Z], [0.3, [10, 0, 0], 'io'], [0.55, [16, 0, 0], 'hit'], [0.75, [14, 0, 0], 'lin'], [1.2, Z, 'io']] },
    leftArm: { r: [[0, Z], [0.3, [0, 0, -8], 'io'], [0.55, [-20, 0, -16], 'hit'], [0.75, [-18, 0, -14], 'lin'], [1.2, Z, 'io']] },
    rightArm: { r: [[0, Z], [0.3, [-16, 0, 4], 'io'], [0.55, [10, 0, 18], 'hit'], [0.75, [8, 0, 16], 'lin'], [1.2, Z, 'io']] },
    cape: { r: K.late([[0, Z], [0.3, [4, 0, 0], 'io'], [0.55, [24, 0, 0], 'out'], [0.75, [20, 0, 0], 'lin'], [1.2, Z, 'io']], 0.08) },
    cape2: { r: K.late([[0, Z], [0.55, [14, 0, 0], 'out'], [1.2, Z, 'io']], 0.12) },
    lantern: { r: K.late([[0, Z], [0.3, [-10, 0, 4], 'io'], [0.55, [22, 0, -8], 'out'], [0.9, [-8, 0, 3], 'io'], [1.2, Z, 'io']], 0.06) },
    crowHead: { r: [[0, Z], [0.5, [-20, 10, 0], 'io'], [0.8, [-30, -10, 0], 'io'], [1.2, Z, 'io']] },
    ...wings([[0, 0], [0.5, 50, 'out'], ...flutter(0.5, 0.9, 75, 25), [1.2, 0, 'io']]),
  });

  // 2026-12-26 달밤의 대수확 (사용자 "다른 보스도 광역으로 때리는 기믹 모션 같은것들 넣어줘"): 가운데에서 낫을 몸 오른쪽으로 뻗고 도는 자세 (반복 — 서버가 몸을 돌림).
  //   낮은 낫 reap_low = 낫 베기 0.6초 자세 (날이 땅 위 약 1칸 · 몸 오른쪽 가로) · 높은 낫 reap_high = 그 자세에서 몸을 세우고 팔 · 낫을 어깨 높이로.
  //   1.0초마다 가볍게 들썩 · 망토가 바깥으로 날림 · 까마귀가 날개를 폄
  const freeze = (src, t, len, add = {}) => {
    const bones = {};
    for (const [bn, ch] of Object.entries(src.bones)) {
      const nb = {};
      for (const [c, k] of [['rotation', 'r'], ['position', 'p']]) {
        const tab = ch[c];
        if (!tab || typeof tab !== 'object' || Array.isArray(tab)) continue;
        const v = sample(tab, t), d = (add[bn] && add[bn][k]) || [0, 0, 0];
        nb[c] = v.map((x, i) => Math.round((x + d[i]) * 1000) / 1000);
      }
      if (Object.keys(nb).length) bones[bn] = nb;
    }
    for (const [bn, a] of Object.entries(add)) {
      if (bones[bn]) continue;
      bones[bn] = { ...(a.r ? { rotation: a.r } : {}), ...(a.p ? { position: a.p } : {}) };
    }
    // 들썩 (몸) · 망토 (바깥으로) · 까마귀 날개
    const b0 = bones.body?.position || [0, 0, 0];
    bones.body = { ...(bones.body || {}), position: { '0.00': b0, [(len / 2).toFixed(2)]: [b0[0], b0[1] - 0.6, b0[2]], [len.toFixed(2)]: b0 } };
    const c0 = bones.cape?.rotation || [0, 0, 0];
    bones.cape = { ...(bones.cape || {}), rotation: { '0.00': [c0[0] + 22, c0[1], c0[2] - 10], [(len / 2).toFixed(2)]: [c0[0] + 30, c0[1], c0[2] - 14], [len.toFixed(2)]: [c0[0] + 22, c0[1], c0[2] - 10] } };
    const w = wings([[0, 55], ...flutter(0, len, 75, 35, len / 4)]);
    for (const [bn, ch] of Object.entries(w)) bones[bn] = { rotation: Object.fromEntries(Object.entries(K.at ? (() => { const o = {}; for (let i = 0; i <= Math.round(len / 0.05); i++) { const tt = Math.min(len, i * 0.05); o[tt.toFixed(2)] = K.at(ch.r, tt).map(v => Math.round(v * 1000) / 1000); } return o; })() : {})) };
    return { animation_length: len, loop: true, override_previous_animation: true, bones };
  };
  out.reap_low = freeze(mob.anims.attack, 0.6, 1.0);
  out.reap_high = freeze(mob.anims.attack, 0.6, 1.0, {
    body: { p: [0, 3.5, 0] },
    chest: { r: [-14, 0, 0] },
    rightArm: { r: [0, 0, 0] },
    scythe: { r: [0, 0, 0] },
  });

  // 2026-12-26 까마귀 배달 (1.4초 — 0.7초에 까마귀 떼가 내리꽂힘): 왼팔을 하늘로 쳐들고 손가락을 펴 까마귀를 부름 · 고개를 젖힘 · 어깨 까마귀가 울며 퍼덕 → 팔을 휘둘러 가리킴
  out.call = act2(K, 1.4, {
    chest: { r: [[0, Z], [0.35, [-10, 0, 0], 'io'], [0.7, [6, 4, 0], 'hit'], [1.0, [4, 2, 0], 'lin'], [1.4, Z, 'io']] },
    head: { r: [[0, Z], [0.35, [-30, 0, 4], 'io'], [0.7, [6, -6, 0], 'hit'], [1.0, [4, -4, 0], 'lin'], [1.4, Z, 'io']] },
    leftArm: { r: [[0, Z], [0.35, [-168, 0, 12], 'io'], [0.55, [-172, 0, 8], 'lin'], [0.7, [-84, 0, 36], 'hit'], [1.0, [-80, 0, 34], 'lin'], [1.4, Z, 'io']] },
    leftForearm: { r: [[0, Z], [0.35, [0, 0, -10], 'io'], [0.7, [0, 0, -24], 'hit'], [1.4, Z, 'io']] },
    leftHand: { r: [[0, Z], [0.35, [0, 0, -30], 'io'], [0.7, [0, 0, 4], 'hit'], [1.4, Z, 'io']] },
    cape: { r: K.late([[0, Z], [0.4, [14, 0, 0], 'io'], [0.8, [24, 0, 0], 'out'], [1.4, Z, 'io']], 0.08) },
    crow: { p: [[0, Z], [0.2, [0, 3, 0], 'out'], [0.7, [0, 4, 1], 'io'], [1.4, Z, 'io']], r: [[0, Z], [0.2, [-14, 0, 0], 'out'], [1.4, Z, 'io']] },
    crowHead: { r: [[0, Z], [0.15, [-50, 0, 0], 'out'], [0.4, [-30, 12, 0], 'io'], [0.7, [-48, -8, 0], 'io'], [1.4, Z, 'io']] },
    ...wings([[0, 0], [0.12, 80, 'out'], ...flutter(0.12, 1.1, 90, 30), [1.4, 0, 'io']]),
  });

  // 분신: 까마귀가 없음 (진짜 왕의 표시)
  out.no_crow = { loop: true, bones: { crow: { scale: [0.001, 0.001, 0.001] } } };
  // 맞음: 가슴 · 고개가 살짝 젖혀짐 (q.hurt_time — 늘 켜 둠)
  const F = 'math.pow(q.hurt_time / 10, 2)';
  out.hurt = { loop: true, bones: { chest: { rotation: [`-${F} * 4`, 0, 0] }, head: { rotation: [`-${F} * 7`, 0, `${F} * 4`] } } };
  // 2026-12-26 수확의 회전 베기 (사용자 "허수아비 버스는 레이저 쏘던디 그거 말고 낫 들고 … 한바퀴 돌게" — MoreScarecrow whirl): 낫 베기 (attack) 의 자세를 이어 붙임 —
  //   0 → 1.3초 낫을 오른쪽 뒤로 젖히고 웅크림 (attack 0.6초 자세 + 더 낮게 · 더 비틀어) · 1.6초까지 버팀 → 1.65초 낫을 오른 앞으로 뻗음 (attack 0.72초 — 휘두르는 가운데)
  //   · 2.0초까지 그대로 (서버가 몸을 0.4초에 한 바퀴 돌림) → 2.2초 따라 휘두름 (attack 1.05초) → 2.6초 돌아옴.
  //   spin2 (2페이즈 두 바퀴 — 3.5초): 첫 바퀴 뒤 0.5초 동안 다시 젖혔다가 (2.25 · 2.5초) 2.55 ~ 2.9초 한 바퀴 더 → 3.1초 따라감 → 3.5초
  {
    const atk = mob.anims.attack;
    const poseOf = (t, add = {}) => {
      const o = {};
      for (const [bn, ch] of Object.entries(atk.bones)) {
        const tab = k => (ch[k] && typeof ch[k] === 'object' && !Array.isArray(ch[k]) ? sample(ch[k], t) : null);
        o[bn] = { r: tab('rotation'), p: tab('position') };
      }
      for (const [bn, a] of Object.entries(add)) {
        o[bn] = o[bn] || {};
        for (const k of ['r', 'p']) if (a[k]) o[bn][k] = (o[bn][k] || [0, 0, 0]).map((v, i) => v + a[k][i]);
      }
      return o;
    };
    const build = (len, keys) => {
      const names = new Set();
      keys.forEach(([, P]) => P && Object.keys(P).forEach(n => names.add(n)));
      const bones = {};
      for (const n of names) for (const k of ['r', 'p']) {
        const ks = keys.map(([t, P, e], i) => (i ? [t, (P && P[n] && P[n][k]) || [0, 0, 0], e || 'io'] : [t, (P && P[n] && P[n][k]) || [0, 0, 0]]));
        if (ks.every(([, v]) => v.every(x => Math.abs(x) < 1e-6))) continue;
        bones[n] = bones[n] || {};
        bones[n][k] = ks;
      }
      return act2(K, len, bones);
    };
    const COCK = poseOf(0.6, { body: { p: [0, -3, 0] }, chest: { r: [6, 12, 0] }, head: { r: [-4, -8, 0] } });
    const COCK2 = poseOf(0.62, { body: { p: [0, -3.5, 0] }, chest: { r: [7, 15, 0] }, head: { r: [-5, -10, 0] } });
    const EXT = poseOf(0.72, { body: { p: [0, -1.5, 0] }, chest: { r: [3, 0, 0] }, cape: { r: [26, 0, -12] }, cape2: { r: [16, 0, 0] } });
    const FOL = poseOf(1.05);
    out.spin = build(2.6, [[0, null], [1.3, COCK, 'io'], [1.6, COCK2, 'lin'], [1.65, EXT, 'snap'], [2.0, EXT, 'lin'], [2.2, FOL, 'out'], [2.6, null, 'io']]);
    out.spin2 = build(3.5, [[0, null], [1.3, COCK, 'io'], [1.6, COCK2, 'lin'], [1.65, EXT, 'snap'], [2.0, EXT, 'lin'], [2.25, COCK, 'io'], [2.5, COCK2, 'lin'],
      [2.55, EXT, 'snap'], [2.9, EXT, 'lin'], [3.1, FOL, 'out'], [3.5, null, 'io']]);
  }

  return out;
}

// 소품: 굴러오는 큰 호박 (rpg:prop_great_pumpkin — 왕의 호박 머리를 떼어 크게: 새긴 얼굴 · 꼭지 · 잎, 가운데 축으로 앞으로 구름)
export function props(K, mob) {
  const head = mob.bones.find(b => b.name === 'head');
  const keep = head.cubes.filter(c => !['burlap', 'rope'].includes(c.m));
  const lo = Math.min(...keep.map(c => c.o[1])), hi = Math.max(...keep.filter(c => c.m !== 'stem' && c.m !== 'leaf').map(c => c.o[1] + c.s[1]));
  const dy = -lo, mid = (hi - lo) / 2;
  const move = c => ({ ...c, o: [c.o[0], +(c.o[1] + dy).toFixed(3), c.o[2]], ...(c.p ? { p: [c.p[0], +(c.p[1] + dy).toFixed(3), c.p[2]] } : {}) });
  return [{
    id: 'great_pumpkin', name: '큰 호박', title: '', scale: 1, cutout: mob.cutout, ao: mob.ao,   // 2026-12-21 보스와 같은 굽기 그늘
    pal: mob.pal, glow: mob.glow, mats: mob.mats,
    bones: [
      { name: 'root', pivot: [0, 0, 0], cubes: [] },
      { name: 'pumpkin', parent: 'root', pivot: [0, +mid.toFixed(3), 0], cubes: [...keep.map(move),
        // 2026-12-21 꼭지 옆 타들어 가는 심지 (끝 불씨) — 호박 폭탄 (rpg:prop_pumpkin_bomb) 도 이 모델을 작게 씀 (사용자 "패턴하고 연출에서도 모댈 바꾸고")
        K.R(K.C([3.2, hi + dy - 0.2, -2.2], [1, 4.5, 1], 'rope'), [0, 0, -22.5], [3.7, hi + dy, -1.7]),
        K.C([4.4, hi + dy + 3.6, -2.4], [1.4, 1.4, 1.4], 'flame')] },
    ],
    anims: {
      // 호박 폭탄: 점점 빨리 부풂 (예전 애드온 pulse 그대로)
      pulse: { loop: true, bones: { pumpkin: { scale: ['1 + math.abs(math.sin(q.life_time * (200 + q.life_time * 400))) * 0.18',
        '1 + math.abs(math.sin(q.life_time * (200 + q.life_time * 400))) * 0.25', '1 + math.abs(math.sin(q.life_time * (200 + q.life_time * 400))) * 0.18'] } } },
      // 구르기: 앞 (−z) 으로 초당 400° (크기 2.0 · 반지름 약 1.4칸 · 초당 10칸) + 살짝 흔들림
      roll: { loop: true, bones: { pumpkin: { rotation: ['q.life_time * 400', 'math.sin(q.life_time * 240) * 4', 'math.sin(q.life_time * 180) * 3'] } } },
    },
  }];
}
