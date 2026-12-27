"""0.47.0 직업 스킬 동작 — 성기사 · 사제 · 수호기사 (틱 0 = 스킬이 나간 틱, 효과의 later · every 와 같은 틱)."""
import rune_motion_kit as K
from rune_motion_kit import (A_CHEST, A_HIP, A_POINT_UP, A_PRAY, A_RAISE, A_SPREAD_DOWN, CALL, FP_CROSS, FP_GUARD, FP_LOW, FP_PALM, FP_PALM_UP, FP_RAISE,
                             FPW_DOWN, FPW_FWD, FPW_LOW, FPW_SKY, FPW_SPREAD, FPW_UP, L, LEGS_FIGHT, LEGS_KNEEL, LEGS_LUNGE, LEGS_WIDE, P, RA_UPF, W_HIGH2,
                             W_READY, W_SKY, arm, bent, fpl, fpr, fpw, keyp, nudge, off_bare, strike, use_skill)

Motion = K.Motion


def shield(d, bend, blade=(0, 1, 0), face=(0, 0, 1)):
    """방패를 든 팔 (겉면이 face 쪽)"""
    a = arm(d, bend, list(blade))
    a["face"] = K.n3(face)
    return a


# ------------------------------------------------------------ 성기사 (망치 — 금빛 · 하늘빛 벼락)

# 2026-12-25 팔라딘 새 스킬셋 (성뢰 심판관 — 사용자 "팔라딘 게존 스킬셋도 비꿀거임" · PaladinSkills). 망치는 오른손 · 왼손은 맨손

# 망치를 머리 위로 치켜든 채 (하늘의 성뢰를 받음 — 크루세이드 · 십자가 끝)
CALL_H = P(CALL, ra=arm([0.12, 1, 0.08], 5, [0, 1, 0.02]))
# 몸을 숙여 망치를 오른쪽 아래 뒤로 늘어뜨림 (올려치기 준비) → 몸을 펴며 앞 위로 올려침
UP_LOW = P(body=[26, 22, 0], head=[6, -12], ra=arm([0.4, -0.72, 0.25], 40, [0.25, -0.9, -0.3]), la=L(A_HIP), rl=[-24, 0, 0], ll=[16, 0, 0], rk=46, lk=30,
           root=[-0.22, 0.1])
UP_HIT = P(body=[-14, -18, 0], head=[-18, 8], ra=arm([0.08, 0.9, 0.42], 10, [0.05, 0.95, 0.3]), la=L(A_HIP), rl=[10, 0, 0], ll=[-14, 0, 0], rk=10, lk=14,
           root=[0.05, 0.2])
# 두 손으로 땅에 박은 망치를 짚고 웅크림
CROUCH_H = P(body=[34, 0, 0], ra=arm([0.05, -0.65, 0.76], 10, [0, -0.95, 0.3]), la=arm([-0.02, -0.68, 0.73], 16), rl=[-24, 0, 0], ll=[14, 0, 0], rk=44, lk=30,
             root=[-0.26, 0.1])
# 한쪽 무릎을 꿇고 앞에 꽂은 망치를 짚음 · 왼 주먹은 가슴에
KNEEL_H = P(body=[8, 0, 0], head=[14, 0], ra=arm([0.15, -0.55, 0.82], 60, [0, -1, 0.05]), la=L(A_CHEST), **LEGS_KNEEL)

# 썬더 콤보 (효과: 3 · 14 · 25 에 망치 — 내려찍기 · 옆으로 휘두르기 · 올려쳐 띄움, 칠 때마다 한 걸음)
m = Motion("paladin_smite", 30, "썬더 콤보 — 망치를 내려찍고, 옆으로 크게 휘두르고, 몸을 숙였다가 올려쳐 띄움", fade=(0.03, 0.1))
off_bare(m)
strike(m, "smite", 0.1, 3.0)
strike(m, "slash_h", 8.5, 14.0)
keyp(m, 21.5, UP_LOW, "out3")
keyp(m, 25, UP_HIT, "out3")
keyp(m, 29, P(W_READY, body=[6, 0, 0]))
fpw(m, 21.5, FPW_LOW, "out3")
fpw(m, 25, FPW_UP, "out3")
fpw(m, 29, FPW_LOW)
use_skill(m, "paladin_smite")

# 라이트닝 러시 (효과: 0 ~ 3 번개가 되어 내달림 → 멈춘 자리에서 뛰어오름 → 서버가 내려찍기 4틱 전에 :slam)
HCHARGE = P(body=[28, 10, 0], ra=arm([-0.1, -0.4, 0.9], 80, [-0.95, 0.2, 0.2]), la=arm([-0.05, -0.4, 0.9], 70), rl=[-40, 0, 0], ll=[30, 0, 0], rk=50, lk=30,
            root=[-0.15, 0.2])  # 망치를 가슴 앞에 가로로 들고 숙여 달림
m = Motion("paladin_charge", 12, "라이트닝 러시 — 망치를 가슴 앞에 가로로 들고 숙여 번개처럼 내달린 뒤, 멈춰 뛰어오르며 망치를 머리 위로 치켜듦", fade=(0.03, 0.0))
keyp(m, 0.5, HCHARGE, "out3")
keyp(m, 4, HCHARGE)
keyp(m, 7, P(W_HIGH2, head=[-14, 0]), "out3")
keyp(m, 12, P(W_HIGH2, head=[-16, 0]))
fpw(m, 0.5, dict(p=(-0.6, 0.1, 0.0), blade=(-1, 0.2, 0.2), edge=(0, 0, 1)), "out3")
fpw(m, 4, dict(p=(-0.6, 0.1, 0.0), blade=(-1, 0.2, 0.2), edge=(0, 0, 1)))
fpw(m, 7, FPW_UP, "out3")
fpw(m, 12, FPW_UP)
use_skill(m, "paladin_charge")
m = Motion("paladin_charge_slam", 12, "라이트닝 러시 끝 — 머리 위로 든 망치를 내리꽂음", fade=(0.0, 0.1))
keyp(m, 0, P(W_HIGH2, head=[-16, 0]))
strike(m, "slam", 0.5, 4.0)
keyp(m, 11, P(W_READY, body=[8, 0, 0]))
fpw(m, 0, FPW_UP)
use_skill(m, "paladin_charge:slam")

# 썬더 크로스 (효과: 0 ~ 6 뛰어올라 6 에 땅을 찍음 → 균열이 뻗음 → 18 에 균열에서 성뢰가 솟음)
m = Motion("paladin_quake", 26, "썬더 크로스 — 뛰어올라 두 손으로 망치를 땅에 내리꽂고, 박은 망치를 짚은 채 웅크렸다가 성뢰가 솟을 때 망치를 뽑아 치켜듦", fade=(0.03, 0.1))
strike(m, "slam", 0.2, 6.0)
keyp(m, 9, CROUCH_H)
keyp(m, 16, P(CROUCH_H, body=[36, 0, 0], root=[-0.28, 0.1]))
keyp(m, 19.5, P(CALL_H, head=[-16, 0]), "out3")
keyp(m, 25, P(W_READY, body=[6, 0, 0]), "out")
fpw(m, 9, FPW_DOWN)
fpw(m, 16, FPW_DOWN)
fpw(m, 19.5, FPW_SKY, "out3")
fpw(m, 25, FPW_LOW)
use_skill(m, "paladin_quake")

# 크루세이드 (태세 — 효과: 4 에 하늘의 성뢰가 치켜든 망치로 떨어짐 · 등 뒤 빛의 날개)
m = Motion("paladin_oath", 20, "크루세이드 — 망치를 하늘로 높이 치켜들어 성뢰를 받고, 번개가 감긴 망치를 앞으로 겨눔", fade=(0.04, 0.1))
off_bare(m)
keyp(m, 3, CALL_H, "out3")
keyp(m, 9, P(CALL_H, head=[-30, 0]))
keyp(m, 14, P(W_READY, body=[8, 0, 0]), "out")
fpw(m, 3, FPW_SKY, "out3")
fpw(m, 9, FPW_SKY)
fpw(m, 14, FPW_LOW)
use_skill(m, "paladin_oath")

# 성뢰의 십자가 (효과: 8 에 망치를 앞 땅에 꽂음 → 십자가가 솟음 → 22 · 32 · 42 · 52 번개 → 서버가 터짐 4틱 전에 :blast)
m = Motion("paladin_ult", 60, "성뢰의 십자가 — 망치를 머리 위로 들었다가 앞 땅에 내리꽂고, 한쪽 무릎을 꿇어 꽂은 망치를 짚은 채 솟아오른 십자가를 우러러봄", fade=(0.04, 0.0))
keyp(m, 3, P(W_HIGH2, head=[-12, 0]), "out3")
strike(m, "slam", 4.0, 8.0)
keyp(m, 12, KNEEL_H, "out3")
keyp(m, 56, P(KNEEL_H, head=[-22, 0]))
fpw(m, 3, FPW_UP, "out3")
fpw(m, 12, FPW_DOWN)
fpw(m, 56, FPW_DOWN)
use_skill(m, "paladin_ult")
m = Motion("paladin_ult_blast", 16, "성뢰의 십자가 끝 — 일어서며 꽂은 망치를 뽑아 하늘로 치켜듦 (십자가가 터짐)", fade=(0.0, 0.1))
keyp(m, 0, P(KNEEL_H, head=[-22, 0]))
keyp(m, 4, P(CALL_H, head=[-24, 0]), "out3")
keyp(m, 12, P(W_READY, body=[6, 0, 0]), "out")
fpw(m, 0, FPW_DOWN)
fpw(m, 4, FPW_SKY, "out3")
fpw(m, 12, FPW_LOW)
use_skill(m, "paladin_ult:blast")

# ------------------------------------------------------------ 사제 (홀 — 초록 · 옅은 금빛)

# 2026-12-27 홀리 스마이트 (효과: 6 에 겨눈 적 위로 빛의 기둥 → 16 기둥이 터짐)
SMITE_UP = P(body=[-8, 4, 0], head=[-22, 0], ra=arm([0.15, 0.95, 0.12], 8, [0, 1, 0.05]), la=L(A_RAISE), **LEGS_WIDE)  # 홀을 하늘로 치켜듦 · 왼손도 듦
SMITE_DOWN = P(body=[12, -6, 0], head=[-6, 0], ra=arm([0.06, -0.12, 0.99], 10, [0, -0.15, 1]), la=L(A_SPREAD_DOWN), **LEGS_WIDE)  # 겨눈 적 쪽으로 내리친 끝
m = Motion("priest_heal", 22, "홀리 스마이트 — 홀을 하늘로 치켜들어 (6 빛의 기둥이 꽂힘) 그대로 받들다가 겨눈 적 쪽으로 내리쳐 기둥을 터뜨림 (16)", fade=(0.03, 0.1))
off_bare(m)
keyp(m, 3.5, SMITE_UP, "out3")
keyp(m, 9.0, P(SMITE_UP, head=[-26, 0]))
strike(m, "smite", 12.5, 16.0)
keyp(m, 20.0, SMITE_DOWN)
fpw(m, 3.5, FPW_SKY, "out3")
fpw(m, 9.0, FPW_SKY)
fpw(m, 16.0, FPW_FWD, "out3")
fpw(m, 21.0, FPW_LOW)
fpl(m, 3.5, FP_RAISE, "out3")
fpl(m, 14.0, FP_LOW)
use_skill(m, "saint_accord")  # 2026-12-27 빛 스킬은 2차 세인트 (빛의 성녀) 칸으로

# 2026-12-27 세라핌 차지 (효과: 0 ~ 6 날개 여섯을 펴고 누르는 쪽 7칸을 날아감 → 6 지나간 길이 터짐) — 예전 빛의 걸음의 미끄러짐 그대로
GLIDE = P(body=[8, 0, 0], head=[-4, 0], ra=arm([0.2, 0.3, 0.92], 30, [0, 1, 0.3]), la=arm([-0.55, -0.6, 0.2], 10), rl=[-12, 0, 0], ll=[16, 0, 0], rk=8, lk=14,
          root=[0.04, 0.1])  # 홀을 앞으로 들고 왼팔을 아래로 펼쳐 미끄러짐
m = Motion("priest_step", 12, "세라핌 차지 — 홀을 앞으로 들고 왼팔을 아래로 펼친 채 날개를 펴고 날아감", fade=(0.03, 0.12))
keyp(m, 0.5, GLIDE, "out3")
keyp(m, 4, P(GLIDE, rl=[14, 0, 0], ll=[-12, 0, 0], rk=14, lk=8))
keyp(m, 6.5, P(body=[2, 0, 0], ra=arm([0.2, 0.2, 0.95], 30, [0, 1, 0.2]), la=L(A_HIP)))
fpw(m, 0.5, dict(p=(-0.3, 0.25, -0.1), blade=(0, 1, 0.3)), "out3")
fpw(m, 6.5, FPW_LOW)
use_skill(m, "saint_veil")  # 2026-12-27 빛 스킬은 2차 세인트 (빛의 성녀) 칸으로

# 2026-12-27 디바인 서클 (효과: 0 ~ 10 겨눈 곳에 금빛 법진 → 10 ~ 80 하늘에서 빛의 창 (0.5초마다) → 90 법진이 빛 기둥으로 솟구침)
CIRCLE_DRAW = P(body=[16, -6, 0], head=[10, 0], ra=arm([0.12, -0.4, 0.9], 8, [0.05, -0.35, 0.93]), la=L(A_SPREAD_DOWN), **LEGS_WIDE)  # 홀 끝을 앞 땅에 댐
CIRCLE_HOLD = P(body=[-6, 0, 0], head=[-18, 0], ra=arm([0.1, 0.96, 0.18], 8, [0, 1, 0.08]), la=L(A_RAISE), **LEGS_WIDE)  # 홀을 하늘로 들어 창 비를 부름
m = Motion("priest_hymn", 94, "디바인 서클 — 홀 끝을 앞 땅에 대어 금빛 법진을 둥글게 그리고, 홀을 하늘로 들어 빛의 창 비를 부르다가 (창이 꽂힐 때마다 고개를 조금씩), "
           "90 에 홀을 더 높이 치켜들어 법진을 빛 기둥으로 솟구치게 함", fade=(0.03, 0.06))
off_bare(m)
keyp(m, 3.0, CIRCLE_DRAW, "out3")
keyp(m, 6.5, P(CIRCLE_DRAW, body=[16, 8, 0], ra=arm([0.3, -0.4, 0.86], 8, [0.3, -0.35, 0.88])), "inout")
keyp(m, 10.0, P(CIRCLE_DRAW, body=[16, -12, 0], ra=arm([-0.1, -0.4, 0.9], 8, [-0.1, -0.35, 0.93])), "inout")
keyp(m, 14.0, CIRCLE_HOLD, "out3")
for i, t in enumerate(range(20, 82, 10)):
    keyp(m, t, P(CIRCLE_HOLD, head=[-18 - (i % 2) * 4, 0], body=[-6, 0, 2 if i % 2 else -2]), "inout")
keyp(m, 86.0, P(CIRCLE_HOLD, body=[-4, 0, 0]))
keyp(m, 90.0, P(body=[-12, 0, 0], head=[-28, 0], ra=arm([0.08, 1, 0.05], 2, [0, 1, 0]), la=L(A_RAISE), **LEGS_WIDE), "out3")
fpw(m, 3.0, dict(p=(-0.2, -0.1, -0.2), blade=(0.05, -0.4, 0.9)), "out3")
fpw(m, 10.0, dict(p=(-0.2, -0.1, -0.2), blade=(-0.1, -0.4, 0.9)))
fpw(m, 14.0, FPW_SKY, "out3")
fpw(m, 86.0, FPW_SKY)
fpw(m, 90.0, FPW_SKY)
fpw(m, 93.0, FPW_LOW)
fpl(m, 14.0, FP_RAISE, "out3")
fpl(m, 92.0, FP_LOW)
use_skill(m, "saint_wing")  # 2026-12-27 빛 스킬은 2차 세인트 (빛의 성녀) 칸으로

# 2026-12-27 배틀 프레이어 (태세 — 효과: 0 하늘의 빛이 내려와 홀 머리에 모임 · 머리 위 빛의 고리 · 등 뒤 작은 빛 날개 둘)
PRAY_STAND = P(body=[4, 0, 0], head=[16, 0], ra=bent([0.22, -0.6, 0.7], 118, (-0.75, 0.9, 0.2)), la=L(A_PRAY), rl=[0, 0, 3], ll=[0, 0, -3])  # 선 채 두 손을 모음
m = Motion("priest_stigma", 22, "배틀 프레이어 — 선 채 두 손을 모아 홀을 세워 쥐고 고개를 숙여 기도한 뒤, 홀을 앞 위로 들어 내려온 빛을 홀 머리에 받음", fade=(0.03, 0.08))
off_bare(m)
keyp(m, 3.0, PRAY_STAND, "out3")
keyp(m, 10.0, P(PRAY_STAND, head=[20, 0]))
keyp(m, 14.0, P(body=[-6, 0, 0], head=[-16, 0], ra=arm([0.15, 0.85, 0.5], 10, [0.05, 0.95, 0.3]), la=L(A_RAISE), **LEGS_WIDE), "out3")
keyp(m, 19.0, P(body=[-2, 0, 0], head=[-8, 0], ra=arm([0.15, 0.6, 0.78], 12, [0.05, 0.9, 0.4]), la=L(A_HIP)))
fpw(m, 3.0, dict(p=(-0.42, 0.0, 0.1), blade=(-0.05, 1, 0.15)), "out3")
fpw(m, 10.0, dict(p=(-0.42, 0.0, 0.1), blade=(-0.05, 1, 0.15)))
fpw(m, 14.0, FPW_UP, "out3")
fpw(m, 21.0, FPW_LOW)
fpl(m, 3.0, nudge(FP_PALM, (0.12, -0.2, 0.15), (10, 30, 0)), "out3")
fpl(m, 10.0, nudge(FP_PALM, (0.12, -0.2, 0.15), (10, 30, 0)))
fpl(m, 14.0, FP_RAISE, "out3")
fpl(m, 20.0, FP_LOW)
use_skill(m, "saint_bond")  # 2026-12-27 빛 스킬은 2차 세인트 (빛의 성녀) 칸으로

# 2026-12-27 아크엔젤 디센트 (효과: 0 ~ 18 대천사가 내려옴 → 24 ~ 94 창 비 → 106 창을 내리꽂아 폭발 — 서버가 4틱 전에 :toll) — 예전 새벽의 종의 기도 · 내리침 그대로
PRAY = P(body=[2, 0, 0], head=[-22, 0], ra=bent([0.22, -0.6, 0.7], 118, (-0.75, 0.9, 0.2)), la=L(A_PRAY), **LEGS_KNEEL)  # 무릎 꿇고 두 손을 모음 (홀을 세워 쥠)
m = Motion("priest_ult", 18, "아크엔젤 디센트 — 무릎을 꿇고 두 손을 모아 홀을 세워 쥐고 하늘에서 내려오는 빛의 대천사를 우러러봄", fade=(0.04, 0.06))
off_bare(m)
keyp(m, 3, PRAY, "out3")
keyp(m, 16, P(PRAY, head=[-26, 0]))
fpw(m, 3, dict(p=(-0.42, 0.0, 0.1), blade=(-0.05, 1, 0.15)), "out3")
fpw(m, 16, dict(p=(-0.42, 0.02, 0.1), blade=(-0.05, 1, 0.15)))
fpl(m, 3, nudge(FP_PALM, (0.12, -0.2, 0.15), (10, 30, 0)), "out3")
fpl(m, 16, nudge(FP_PALM, (0.12, -0.2, 0.15), (10, 30, 0)))
use_skill(m, "saint_ult")  # 2026-12-27 빛 스킬은 2차 세인트 (빛의 성녀) 칸으로
m = Motion("priest_ult_toll", 16, "아크엔젤 디센트 끝 — 일어서며 홀을 높이 들었다가 대천사가 창을 내리꽂을 때 함께 내리침", fade=(0.03, 0.08))
keyp(m, 1.2, P(body=[-8, 6, 0], head=[-24, 0], ra=arm([0.2, 0.92, 0.2], 30, [0, 1, -0.2]), la=L(A_RAISE), **LEGS_WIDE), "out3")
strike(m, "smite", 2.2, 4.0)
keyp(m, 10, P(body=[12, -6, 0], head=[-10, 0], ra=arm([0.05, -0.2, 0.98], 10, [0, -0.2, 1]), la=L(A_SPREAD_DOWN), **LEGS_WIDE))
fpw(m, 1.2, FPW_SKY, "out3")
fpw(m, 10, FPW_FWD)
use_skill(m, "saint_ult:toll")  # 2026-12-27 2차 세인트 (빛의 성녀) 궁극기 끝

# ------------------------------------------------------------ 수호기사 (방패 — 오른손에 방패 · 평타 bash)

# 방패 치기 (효과: 0 에 앞 3.5칸 적을 쳐 기절 · 도발)
m = Motion("guardian_bash", 12, "방패 치기 — 방패를 앞으로 힘껏 내질러 침", fade=(0.03, 0.12))
strike(m, "bash", 0.1, 1.2)
keyp(m, 7, P(body=[12, -8, 0], ra=shield([0.05, 0.0, 1], 24), la=arm([-0.35, -0.5, -0.3], 40), rl=[14, 0, 0], ll=[-22, 0, 0], rk=12, lk=22,
             root=[-0.06, 0.22]))
use_skill(m, "guardian_bash")

# 수호 돌입 (효과: 4틱 동안 아군 (없으면 앞 8칸) 쪽으로 돌진 → 닿은 자리 둘레 적을 침)
RUSH = P(body=[24, -10, 0], ra=shield([0.05, 0.0, 1], 22), la=arm([-0.35, -0.5, -0.3], 40), rl=[-40, 0, 0], ll=[30, 0, 0], rk=50, lk=30, root=[-0.15, 0.2])
m = Motion("guardian_rush", 12, "수호 돌입 — 방패를 앞으로 내민 채 숙여 내달리다 닿으며 방패로 침", fade=(0.03, 0.12))
keyp(m, 0.5, RUSH, "out3")
keyp(m, 3.0, RUSH)
strike(m, "bash", 3.2, 4.4)
keyp(m, 8, P(body=[12, -8, 0], ra=shield([0.05, 0.0, 1], 24), la=arm([-0.35, -0.5, -0.3], 40), **LEGS_FIGHT))
fpw(m, 0.5, dict(p=(-0.3, 0.1, -0.35)), "out3")
fpw(m, 3.0, dict(p=(-0.3, 0.1, -0.35)))
use_skill(m, "guardian_rush")

# 방패 투척 (효과: 0 에 방패를 던짐 → 적 사이를 튕김 → 돌아옴 — 돌아오는 때는 서버가 :catch). 방패가 손을 떠난 동안 빈손 (thrown)
m = Motion("guardian_throw", 60, "방패 투척 — 방패를 왼쪽으로 감았다가 옆으로 휘둘러 던지고 빈손으로 막는 자세로 기다림", fade=(0.03, 0.05))
m.set(hands={"main": "thrown"})
keyp(m, 0.3, P(body=[0, -44, 0], ra=shield([-0.55, -0.1, 0.55], 95, (0, 1, 0), (-0.6, 0, 0.8)), la=arm([-0.4, -0.5, -0.3], 30), rl=[10, 0, 0], ll=[-14, 0, 0],
               rk=18, lk=18, root=[-0.08, 0]))
keyp(m, 1.3, P(body=[12, 24, 0], ra=arm([0.55, 0.05, 0.84], 4, [0.2, 0.9, 0.3]), la=arm([-0.5, -0.5, -0.3], 30), rl=[14, 0, 0], ll=[-26, 0, 0], rk=14,
               lk=24, root=[-0.06, 0.2]), "out3")
keyp(m, 3, P(body=[10, 30, 0], ra=arm([0.85, -0.05, 0.4], 10), la=arm([-0.5, -0.5, -0.3], 30), rl=[14, 0, 0], ll=[-26, 0, 0], rk=14, lk=24,
             root=[-0.06, 0.16]), "out")
keyp(m, 8, P(body=[8, -6, 0], ra=bent([0.25, -0.5, 0.65], 90, (-0.3, 1, 0.2)), la=L(A_HIP), **LEGS_FIGHT))
keyp(m, 58, P(body=[8, -6, 0], ra=bent([0.25, -0.5, 0.65], 90, (-0.3, 1, 0.2)), la=L(A_HIP), **LEGS_FIGHT))
m.set(hide=[m.t(1.25), 1.0])
fpw(m, 0.3, dict(p=(-0.7, -0.1, 0.2)))
fpr(m, 1.4, nudge(FP_PALM, (0.1, 0.0, -0.05), (0, -20, 0)), "out3")
fpr(m, 6, FP_GUARD)
fpr(m, 58, FP_GUARD)
use_skill(m, "guardian_throw")
m = Motion("guardian_throw_catch", 10, "방패 투척 — 돌아오는 방패를 손을 뻗어 받아 앞으로 세움", fade=(0.0, 0.12))
m.set(hands={"main": "thrown"}, hide=[0.0, m.t(0.6)])
keyp(m, 0.3, P(body=[4, -4, 0], ra=arm([0.25, 0.1, 0.96], 10, [0, 1, 0]), la=L(A_HIP), **LEGS_FIGHT))
keyp(m, 2.4, P(body=[10, -8, 0], ra=shield([0.12, -0.1, 0.98], 60), la=L(A_HIP), **LEGS_FIGHT), "out3")
keyp(m, 7, P(W_READY, body=[6, 0, 0]))
fpr(m, 0.3, FP_PALM_UP)
m.fp(0.7, (-0.25, 0.1, -0.2), None, None)
fpw(m, 2.4, dict(p=(-0.3, 0.05, -0.15)), "out3")
fpw(m, 7, FPW_LOW)
use_skill(m, "guardian_throw:catch")

# 철옹성 (태세 — 효과: 앞의 큰 빛의 방패가 솟음 · 발밑 고리)
BULWARK = P(body=[18, 0, 0], head=[14, 0], ra=shield([0.15, -0.1, 0.98], 70), la=arm([-0.2, -0.4, 0.85], 60), rl=[-20, 0, 10], ll=[-20, 0, -10], rk=50,
            lk=50, root=[-0.28, 0])  # 낮게 웅크려 방패 뒤로 몸을 숨김
m = Motion("guardian_bulwark", 22, "철옹성 — 다리를 벌려 낮게 웅크리고 방패를 앞에 세워 그 뒤로 몸을 숨김", fade=(0.04, 0.12))
keyp(m, 2.5, BULWARK, "out3")
keyp(m, 16, P(BULWARK, root=[-0.26, 0]))
fpw(m, 2.5, dict(p=(-0.35, 0.05, -0.2)), "out3")
fpw(m, 16, dict(p=(-0.35, 0.05, -0.2)))
fpw(m, 20, FPW_LOW)
use_skill(m, "guardian_bulwark")

# 성채 (효과: 0 ~ 8 둘레 7칸에 돌 성벽이 솟음 — 8초 요새 → 무너짐)
m = Motion("guardian_ult", 20, "성채 — 방패를 머리 위로 들어 땅에 내리찍어 성벽을 솟게 한 뒤 방패를 높이 치켜듦", fade=(0.03, 0.1))
keyp(m, 1.6, P(W_HIGH2, head=[-14, 0]), "out3")
strike(m, "slam", 2.0, 4.2)
keyp(m, 10, P(body=[30, 0, 0], ra=arm([0.05, -0.62, 0.78], 12, [0, -0.9, 0.42]), la=arm([-0.02, -0.65, 0.75], 18), rl=[-20, 0, 0], ll=[12, 0, 0], rk=34,
              lk=24, root=[-0.2, 0.1]))
keyp(m, 14.5, P(body=[-8, 0, 0], head=[-20, 0], ra=shield([0.2, 0.92, 0.25], 20, (0, 1, 0), (0, 0.3, 1)), la=L(A_HIP), **LEGS_WIDE), "out3")
keyp(m, 18, P(body=[-6, 0, 0], head=[-16, 0], ra=shield([0.2, 0.9, 0.25], 20, (0, 1, 0), (0, 0.3, 1)), la=L(A_HIP), **LEGS_WIDE))
fpw(m, 1.6, FPW_UP, "out3")
fpw(m, 10, FPW_DOWN)
fpw(m, 14.5, FPW_SKY, "out3")
use_skill(m, "guardian_ult")
