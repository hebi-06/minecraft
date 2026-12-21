// 수르트 (PC) 게임 상태 텍스처 · 맞음 (2026-12-20 — 사용자 "보스 모델링 … 수르트 … pc 서버로 옮긴 만큼 더 손볼거고" · "지금 디자인 그대로 더 정교하게":
// 예전 애드온 모델 (128 텍스처) 을 캔버스의 PC 모델 (같은 디자인 — 현무암 몸 · 용암 균열 · 불꽃 왕관 · 왼 건틀릿 · 레바테인) 로).
//
// 캔버스 동작 이름이 모듈 (BossSurtr) 이 부르는 이름과 같고 타격 시각도 자바 패턴에 맞춰 짬 (내려찍기 1.80 · 횡베기 2.80 · 찌르기 1.60 · 불의 주먹 2.30 ·
// 불비 · 발 구르기 2.00) → 동작은 그대로. 걸음 stride (rpg:gait) · 달아오름 blaze (rpg:heat) 도 캔버스.
//
// 상태 텍스처 (렌더 컨트롤러 Array.broken — 예전과 같은 이름): blade = 레바테인의 핵이 부서짐 (칼 불꽃 · 핵 · 녹은 날개 끝이 꺼짐),
//   fist = 건틀릿의 핵이 부서짐 (붉은 룬 금이 꺼짐), both = 둘 다. 불꽃 왕관은 뼈 flames 를 숨김 (part_visibility — 캔버스 뼈 이름 그대로).

export function variants(K) {
  const blade = {
    sfire: K.mat('#4a2a22', 'fire', { dark: '#1a0c08', light: '#7a4a3a' }),
    slava: K.mat('#3a2420', 'rough', { dark: '#140a08', light: '#6a4a40' }),
    score: K.mat('#4a3a30', 'rough', { dark: '#1a120e', light: '#8a6a5a' }),
  };
  const fist = { gaunt: K.mat('#2a2628', 'plate', { crack: 'K', light: '#a09496' }) };
  return { blade, fist, both: { ...blade, ...fist } };
}

export default function anims(K) {
  // ── 맞음 (늘 켜 둠): 가슴 · 머리 움찔 (거인이라 작게) ──
  const F = 'math.pow(q.hurt_time / 10, 2)';
  return {
    hurt: { loop: true, bones: { chest: { rotation: [`-${F} * 2`, 0, `${F} * 1`] }, head: { rotation: [`-${F} * 4`, 0, `${F} * 2`] } } },
  };
}

// 2026-12-21 부위의 핵 (rpg:prop_surtr_core — 사용자 "패턴하고 연출에서도 모댈 바꾸고"): 예전 애드온 핵 (64 텍스처 · 상자 넷) 을 새 수르트와 같은 재질로.
//   뼈 core 하나 (축 y 24 — 예전 동작 appear · spin 이 그대로 돎). 길쭉한 팔면체 결정 (층마다 밝기 다름) 을 검은 쇠 갈비 넷이 감싸고, 가운데 금 띠 ·
//   위아래 금 마개와 뾰족한 끝 · 둘레에 뜬 용암 조각 넷. 부위마다 결정 색만 다른 텍스처 셋 (렌더 컨트롤러 Array.part — sword 주황 · fist 붉음 · crown 금빛)
export function props(K, mob) {
  const { C } = K, M = mob.mats;
  const cubes = [];
  // 결정: 가운데가 가장 넓은 팔면체 (층 넷 + 위아래 끝)
  [[12, 20.5, 7, 'gem'], [9, 17, 14, 'gemL'], [6, 14, 20, 'gem'], [3, 11, 26, 'gemL']].forEach(([w, y, h, m]) => cubes.push(C([-w / 2, y, -w / 2], [w, h, w], m)));
  // 쇠 갈비 넷 (대각선 모서리 — 결정을 따라 아래 좁음 · 가운데 넓음 · 위 좁음)
  for (const [sx, sz] of [[1, 1], [1, -1], [-1, 1], [-1, -1]]) {
    const at = (o, y, h, w = 2) => C([sx * o - w / 2, y, sz * o - w / 2], [w, h, w], 'cage');
    cubes.push(at(4.2, 13, 6), at(6.6, 18.5, 11, 2.2), at(4.2, 29, 6), C([sx * 6.6 - 1.4, 23, sz * 6.6 - 1.4], [2.8, 2, 2.8], 'gold'));
  }
  // 가운데 금 띠 (네모 고리) · 위아래 금 마개 · 끝
  cubes.push(C([-7.6, 23.2, -7.6], [15.2, 1.6, 1], 'gold'), C([-7.6, 23.2, 6.6], [15.2, 1.6, 1], 'gold'), C([-7.6, 23.2, -6.6], [1, 1.6, 13.2], 'gold'), C([6.6, 23.2, -6.6], [1, 1.6, 13.2], 'gold'));
  cubes.push(C([-2.6, 35.6, -2.6], [5.2, 1.4, 5.2], 'gold'), C([-0.8, 37, -0.8], [1.6, 3.5, 1.6], 'gold'), C([-2.6, 10, -2.6], [5.2, 1.4, 5.2], 'gold'), C([-0.8, 6.8, -0.8], [1.6, 3.2, 1.6], 'gold'));
  // 둘레에 뜬 용암 조각 넷 (뼈와 함께 돎)
  [[10.5, 17, 1.5], [-11, 28, -2.5], [2, 31.5, -10.5], [-3, 15.5, 10.5]].forEach(([x, y, z], i) => cubes.push(C([x - 1, y, z - 1], [2, i % 2 ? 2.5 : 3, 2], 'chip')));
  const gem = (c, d, l) => K.mat(c, 'glow', { glow: 1, dark: d, light: l });
  return [{
    id: 'surtr_core', name: '수르트의 핵', title: '', scale: 1, faceUV: true,
    pal: mob.pal || {}, glow: mob.glow || '',
    mats: { gem: M.core, gemL: gem('#ffd890', '#e0601a', '#ffffff'), cage: M.iron, gold: M.gold, chip: M.lava },
    bones: [{ name: 'core', pivot: [0, 24, 0], cubes }],
    anims: {
      appear: { animation_length: 0.3, bones: { core: { scale: { '0': [0.1, 0.1, 0.1], '0.2': [1.25, 1.25, 1.25], '0.3': [1, 1, 1] } } } },
      spin: { loop: true, bones: { core: { rotation: [0, 'q.life_time * 90', 'math.sin(q.life_time * 120) * 12'], position: [0, 'math.sin(q.life_time * 180) * 1.5', 0], scale: '1 + math.abs(math.sin(q.life_time * 240)) * 0.08' } } },
    },
    // 부위 텍스처 (밑 = sword 주황): fist = 붉은 결정 · crown = 금빛 결정
    variants: {
      fist: { gem: gem('#ff5a32', '#8a1005', '#ffe0d0'), gemL: gem('#ff8a64', '#b02010', '#ffffff'), chip: gem('#ff4a2a', '#7a0a02', '#ffd0b0') },
      crown: { gem: gem('#ffd84a', '#b86a05', '#ffffff'), gemL: gem('#fff0a0', '#d08a10', '#ffffff'), chip: gem('#ffcf4a', '#a05a05', '#fff8d0') },
    },
  }];
}
