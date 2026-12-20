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
