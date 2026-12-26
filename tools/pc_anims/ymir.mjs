// 이미르 (PC) 게임 상태 텍스처 (2026-12-26 — 사용자 "이미르 저거 옛날 모델링 아닌가? 다시 세련되게 바꾸고" → 시안 C 「태초의 서리 거인」 · "도끼를 정상적인 플레이처럼 들게").
// 동작은 모두 캔버스 (pc/b-ymir-anim.js — 모듈 BossYmir · MoreYmir 가 부르는 이름 · 타격 시각 그대로).
//
// 균열 텍스처 (렌더 컨트롤러 controller.render.rpg_boss_ymir 의 Array.crack — 예전과 같은 이름, 속성 rpg:crack 0 ~ 3):
//   다리의 서리 얼음 갑주 (재질 legIce — 허벅지 판 · 정강이 · 무릎 덮개) 에 금이 감. 금 자리는 같고 (같은 칸 배치) 색만 단계마다 —
//   crack1 가는 어두운 금 · crack2 빛나는 푸른 금 (얼음이 조금 흐려짐) · crack3 흰빛으로 갈라진 금 (얼음이 탁해짐 — 이때 무릎을 꿇음)
export function variants(K) {
  return {
    crack1: { legIce: K.mat('#b6e0f4', 'shell', { crack: 'q', dark: '#1a4a7a', light: '#ffffff' }) },
    crack2: { legIce: K.mat('#a4d0e8', 'shell', { crack: 'x', dark: '#123a66', light: '#f0ffff' }) },
    crack3: { legIce: K.mat('#8eb6d0', 'shell', { crack: 'w', dark: '#0a2448', light: '#dff4ff' }), legIceG: K.mat('#e8fdff', 'glow', { glow: 1, dark: '#4ab8e8', light: '#ffffff' }) },
  };
}

export default function anims() {
  return {};
}
