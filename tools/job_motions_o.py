"""2026-11-28 새 각성 직업 스킬 동작 (사용자 "전사 각성과 수호기사 각성을 추가할거임" — 고른 컨셉): 전사 각성 자이언트 슬레이어 (워로드 자리) · 수호기사 각성
이그드라실 워든 (피닉스 가드 자리). 틱 0 = 스킬 (또는 단계 열쇠 — 서버가 그 순간에 다시 보냄: JobKit.motionLater) 이 나간 틱, 효과의 later 와 같은 틱
(GiantslayerSkills · WardenSkills).

자이언트 슬레이어는 두 손으로 무겁게 — 치기 전에 머리 뒤까지 크게 젖히고 낮아짐 → 치는 틱에 크게 내디딤 → 박은 채 깊이 웅크려 버팀 (옛 워로드의 무거운 도끼
자세 job_motions_e 를 이어 씀 — 내려찍기 · 뛰어내려찍기 · 한 바퀴). 이그드라실 워든은 방패를 땅에 박는 기사 — 방패를 치켜들고 내리쳐 · 왼손으로 뿌리를 움켜쥐어
끌어당기고 · 무릎 꿇어 박고 · 일어서며 두 팔로 솟는 뿌리를 이끎 (job_motions_n 의 방패 자세). 몸이 뜨는 단계 (퀘이크 리프) 는 다리를 이 파일에서 직접 (softLegs 끔)."""
import rune_motion_kit as K
from job_motions_c import shield
from job_motions_d import carry_spin, first, impacts, strike_with
from job_motions_e import AXE_IMPACT, AXE_OVER
from job_motions_n import FPS_FRONT, FPS_GUARD, FPS_SPREAD, FPS_THRUST, FPL_CLAW, FPL_WING, PLANT, RAISE, RAISE_HI, READY_PH
from rune_motion_kit import (A_CHEST, FP_CROSS, FP_DOWN, FP_GROUND, FP_GUARD, FP_LOW, FP_PALM, FP_PUSH_OUT, FP_RAISE, FP_SPREAD_UP, FPL_RAISE2H, FPW_DOWN,
                             FPW_LOW, FPW_SKY, FPW_SPREAD, FPW_UP, LEGS_WIDE, W_READY, L, P, arm, bent, fpl, fpw, keyp, nudge, off_bare, spin_right, use_skill)

Motion = K.Motion

# ------------------------------------------------------------ 자이언트 슬레이어 (도끼 — 붉은 룬 · 서리 낀 강철, 두 손으로 무겁게)

FPL_SLAM = nudge(FP_DOWN, (-0.2, 0, 0), (0, 40, 0))
FPL_SLAM2 = nudge(FP_DOWN, (-0.2, -0.05, 0), (0, 40, 0))
AXE_BACK = P(AXE_OVER, body=[-24, 4, 0], head=[-18, 0], rl=[20, 0, 4], ll=[-30, 0, -4], rk=30, lk=40, root=[-0.1, 0.05])  # 도끼를 머리 뒤까지 젖힘 (내디딜 준비)

# 자이언트 폴 (효과: 0 ~ 8 도끼를 들어 올림 · 커진 3D 도끼가 머리 위로 → 8 앞을 내려찍음 · 땅이 갈라짐)
m = Motion("giantslayer_cleave", 18, "자이언트 폴 — 두 손으로 도끼를 머리 뒤까지 크게 들어 올리며 몸을 젖혔다가, 크게 내디디며 앞 땅을 힘껏 내려찍고 깊이 웅크려 버틴 뒤 "
           "일어섬", fade=(0.03, 0.1))
off_bare(m)
keyp(m, 2.4, P(AXE_OVER, body=[-18, 4, 0], root=[-0.08, -0.06]), "out3")
keyp(m, 5.6, AXE_BACK)
strike_with(m, "slam", 6.4, 8.0, 9.4, a=P(AXE_BACK, root=[-0.1, 0.18]), b=P(AXE_IMPACT))
keyp(m, 12.0, P(AXE_IMPACT, body=[40, 0, 0], root=[-0.37, 0.28]))
keyp(m, 17.6, P(W_READY, body=[8, 6, 0]), "inout")
fpw(m, 2.4, FPW_UP, "out3")
fpw(m, 5.6, FPW_SKY)
fpw(m, 8.0, FPW_DOWN, "in")
fpw(m, 12.0, FPW_DOWN)
fpw(m, 17.6, FPW_LOW)
fpl(m, 2.4, FPL_RAISE2H, "out3")
fpl(m, 5.6, FPL_RAISE2H)
fpl(m, 8.0, FPL_SLAM, "in")
fpl(m, 12.0, FPL_SLAM2)
fpl(m, 16.6, FP_LOW)
m.set(softLegs=False)
impacts(m, 8.0)
use_skill(m, "giantslayer_cleave")

# 퀘이크 리프 (효과: 0 ~ 12 겨눈 곳으로 뛰어오름 (JobMove.hop) · 머리 위로 든 도끼가 커짐 → 12 내려찍음 · 둥근 충격파 · 띄움)
LP_CROUCH = P(AXE_OVER, body=[24, 0, 0], head=[-20, 0], rl=[-40, 0, 10], ll=[-40, 0, -10], rk=84, lk=84, root=[-0.34, 0])  # 도끼를 머리 위에 들고 깊이 웅크림
LP_AIR = P(AXE_OVER, body=[-22, 0, 0], head=[-24, 0], rl=[-60, 0, 8], rk=100, ll=[-30, 0, -8], lk=80, root=[0, 0.1])  # 하늘에서 몸을 젖히고 다리를 접음
LP_FALL = P(AXE_OVER, body=[-30, 0, 0], head=[-30, 0], rl=[-24, 0, 10], rk=50, ll=[-10, 0, -10], lk=30, root=[0, 0.1])  # 떨어지며 도끼를 끝까지 젖힘
m = Motion("giantslayer_leap", 24, "퀘이크 리프 — 도끼를 두 손으로 머리 위에 들고 깊이 웅크렸다가 높이 뛰어올라 하늘에서 몸을 젖히고 다리를 접은 채, 떨어지며 도끼를 "
           "끝까지 젖혔다가 내려찍고 깊이 웅크려 버틴 뒤 일어섬", fade=(0.03, 0.12))
off_bare(m)
keyp(m, 1.6, LP_CROUCH, "out3")
keyp(m, 2.6, P(LP_CROUCH, body=[30, 0, 0], rk=94, lk=94, root=[-0.4, 0]))
keyp(m, 4.4, LP_AIR, "out")
keyp(m, 8.0, P(LP_AIR, body=[-26, 0, 0], head=[-28, 0], rl=[-64, 0, 8], rk=104))
keyp(m, 10.6, LP_FALL, "inout")
strike_with(m, "slam", 10.8, 12.0, 13.4, a=LP_FALL, b=P(AXE_IMPACT, body=[48, 0, 0], rk=88, lk=60, root=[-0.44, 0.3]))
keyp(m, 16.0, P(AXE_IMPACT, body=[44, 0, 0], root=[-0.4, 0.28]))
keyp(m, 20.0, P(AXE_IMPACT, body=[36, 4, 0], rk=60, lk=40, root=[-0.3, 0.22]), "inout")
keyp(m, 23.6, P(W_READY, body=[10, 6, 0], rk=30, lk=26))
fpw(m, 1.6, FPW_UP, "out3")
fpw(m, 4.4, FPW_SKY, "out")
fpw(m, 10.6, FPW_SKY, "inout", dp=(0.0, 0.08, 0.15))
fpw(m, 12.0, FPW_DOWN, "in")
fpw(m, 20.0, FPW_DOWN)
fpw(m, 23.6, FPW_LOW)
fpl(m, 1.6, FPL_RAISE2H, "out3")
fpl(m, 10.6, FPL_RAISE2H)
fpl(m, 12.0, FPL_SLAM, "in")
fpl(m, 20.0, FPL_SLAM2)
fpl(m, 23.6, FP_LOW)
m.set(softLegs=False)
impacts(m, 12.0)
use_skill(m, "giantslayer_leap")

# 타이탄 스윕 (효과: 0 ~ 14 몸을 왼쪽으로 크게 비틀어 도끼를 왼쪽 뒤로 · 3D 도끼가 거대하게 자람 → 14 앞을 지나며 둘레를 크게 휩쓺 (300°) → 18 다 돌고 버팀)
SW_WIND = P(body=[22, -78, 0], head=[-6, 0], ra=arm([-0.75, -0.25, -0.6], 30, [-0.7, -0.1, -0.7]), la=bent([-0.3, -0.45, -0.2], 70, (-1, 0.3, 0.2)),
            rl=[28, 0, 10], ll=[-36, 0, -10], rk=58, lk=66, root=[-0.36, -0.06])  # 몸을 왼쪽으로 크게 감고 도끼를 왼쪽 뒤로 낮게 (두 손)
SW_FWD = P(K.SPIN_FWD_R, body=[16, 6, 0], ra=arm([0.1, -0.12, 1], 4, [0.5, -0.1, 0.86]), la=arm([-0.9, -0.3, -0.3], 25), rl=[20, 0, 10], ll=[-30, 0, -10],
           rk=46, lk=52, root=[-0.32, 0.12])  # 도끼를 끝까지 뻗고 낮게 돎
SW_END = P(body=[18, 30, 0], head=[-6, 0], ra=arm([0.85, -0.25, 0.45], 10, [0.8, -0.35, -0.5]), la=arm([-0.75, -0.4, -0.4], 25), rl=[24, 0, 10],
           ll=[-34, 0, -10], rk=52, lk=56, root=[-0.34, 0.16])  # 다 돌고 도끼를 오른쪽으로 뻗은 채 버팀
m = Motion("giantslayer_sweep", 30, "타이탄 스윕 — 몸을 왼쪽으로 크게 비틀어 도끼를 왼쪽 뒤로 낮게 젖히고 떨리며 힘을 모으다가, 도끼를 끝까지 뻗어 오른쪽으로 크게 "
           "한 바퀴 휩쓸고 도끼를 뻗은 채 버틴 뒤 거둠", fade=(0.03, 0.12))
off_bare(m)
keyp(m, 2.4, SW_WIND, "out3")
for i, tk in enumerate((4.4, 6.4, 8.4, 10.4)):
    s = (i + 1) / 4
    sg = 1 if i % 2 else -1
    keyp(m, tk, P(SW_WIND, body=[22 + 4 * s, -62 - 10 * s, sg * 1.6], rk=58 + 8 * s, lk=66 + 8 * s, root=[-0.36 - 0.06 * s, -0.06]))
spin_right(m, [14.0], 18.0, wind_tick=12.2, fwd=SW_FWD, end_pose=SW_END)
keyp(m, 12.2, P(SW_WIND, body=[28, -74, 0], rk=68, lk=76, root=[-0.43, -0.06]), "in")
keyp(m, 22.0, P(SW_END, body=[16, 26, 0], root=[-0.3, 0.14], spin=-360))
keyp(m, 29.6, P(W_READY, body=[8, 6, 0], spin=-360))
carry_spin(m, 18.0, -360)
fpw(m, 2.4, dict(p=(-1.2, -0.45, 0.6), blade=(-0.7, -0.2, -0.7)), "out3")
fpw(m, 10.4, dict(p=(-1.3, -0.5, 0.65), blade=(-0.7, -0.2, -0.7)))
fpw(m, 22.0, FPW_SPREAD)
fpw(m, 29.6, FPW_LOW)
fpl(m, 2.4, ((-0.25, -0.2, 0.05), (10, 70, 0)), "out3")
fpl(m, 12.2, FP_LOW, "in")
fpl(m, 29.6, FP_LOW)
m.set(softLegs=False)
impacts(m, 14.0)
use_skill(m, "giantslayer_sweep")

# 자이언트 하트 (태세 — 효과: 0 ~ 6 가슴의 붉은 룬 고동 · 도끼가 단숨에 최대로 자람 → 6 포효)
HT_GATHER = P(body=[30, 0, 0], head=[10, 0], ra=bent([0.2, -0.2, 0.6], 90, (-1, 0.3, 0.2)), la=bent([-0.2, -0.2, 0.6], 90, (1, 0.3, 0.2)), rl=[-30, 0, 10],
              ll=[-30, 0, -10], rk=64, lk=64, root=[-0.3, 0.0])  # 웅크려 도끼 자루를 두 손으로 가슴 앞에 끌어안음 (심장이 뜀)
HT_ROAR = P(AXE_OVER, body=[-26, 0, 0], head=[-38, 0], rl=[0, 0, 14], ll=[0, 0, -14], rk=12, lk=12, root=[0.02, 0.0])  # 일어서며 도끼를 두 손으로 머리 위로 치켜들고 몸을 젖혀 포효
m = Motion("giantslayer_heart", 22, "자이언트 하트 — 웅크려 두 손으로 도끼 자루를 가슴 앞에 끌어안고 심장의 고동을 버티다가, 일어서며 도끼를 머리 위로 치켜들고 몸을 젖혀 "
           "하늘을 향해 포효함", fade=(0.03, 0.1))
off_bare(m)
keyp(m, 2.4, HT_GATHER, "out3")
keyp(m, 4.2, P(HT_GATHER, body=[34, 0, 1.5], root=[-0.34, 0.0]))
keyp(m, 5.2, P(HT_GATHER, body=[32, 0, -1.5], root=[-0.33, 0.0]))
keyp(m, 6.6, HT_ROAR, "out3")
keyp(m, 14.0, P(HT_ROAR, body=[-22, 0, 0], head=[-34, 0]))
keyp(m, 21.6, P(W_READY, body=[8, 6, 0]), "inout")
fpw(m, 2.4, dict(p=(-0.1, -0.15, -0.2), blade=(0.2, 0.9, -0.3)), "out3")
fpw(m, 6.6, FPW_SKY, "out3")
fpw(m, 14.0, FPW_SKY)
fpw(m, 21.6, FPW_LOW)
fpl(m, 2.4, nudge(FP_CROSS, (0.05, -0.05, 0.1)), "out3")
fpl(m, 6.6, FPL_RAISE2H, "out3")
fpl(m, 14.0, FPL_RAISE2H)
fpl(m, 20.6, FP_LOW)
m.set(softLegs=False)
use_skill(m, "giantslayer_heart")

# 헤븐 클리버 (효과: 0 ~ 30 도끼를 하늘로 치켜듦 · 3D 도끼가 구름까지 자람 · 하늘이 어두워짐 → 30 앞을 내려찍음 → 44 찍힌 자리를 따라 땅이 쪼개짐)
GU_SKY = P(body=[-26, 0, 0], head=[-44, 0], ra=arm([0.1, 0.99, 0.05], 6, [0, 0.15, -1]), la=arm([-0.02, 0.99, 0.04], 8), rl=[0, 0, 12], ll=[0, 0, -12], rk=18,
           lk=18, root=[-0.06, 0.0])  # 몸을 젖혀 두 손으로 도끼를 하늘로 곧게 치켜듦
GU_BACK = P(AXE_OVER, body=[-30, 0, 0], head=[-30, 0], rl=[20, 0, 4], ll=[-30, 0, -4], rk=30, lk=40, root=[-0.1, 0.0])  # 내려찍기 직전 — 도끼를 머리 뒤로 끝까지 젖힘
m = Motion("giantslayer_ult", 56, "헤븐 클리버 — 두 손으로 도끼를 하늘로 곧게 치켜들고 몸을 젖혀 떨리며 버티다가 (도끼가 구름까지 자람), 머리 뒤로 끝까지 젖혔다가 크게 "
           "내디디며 앞 땅을 내려찍고, 도끼를 박은 채 깊이 웅크려 버틴 뒤 (땅이 쪼개짐) 일어섬", fade=(0.03, 0.12))
off_bare(m)
keyp(m, 4.0, GU_SKY, "out3")
for i, tk in enumerate((8.0, 12.0, 16.0, 20.0, 24.0)):
    keyp(m, tk, P(GU_SKY, body=[-26 - i, 0, (1 if i % 2 else -1) * 1.4], rk=18 + 2 * i, lk=18 + 2 * i))
keyp(m, 27.6, GU_BACK, "inout")
strike_with(m, "slam", 28.4, 30.0, 31.4, a=GU_BACK, b=P(AXE_IMPACT, body=[50, 0, 0], rk=90, lk=60, root=[-0.46, 0.32]))
keyp(m, 36.0, P(AXE_IMPACT, body=[46, 0, 0], root=[-0.42, 0.3]))
keyp(m, 44.0, P(AXE_IMPACT, body=[42, 2, 0], root=[-0.4, 0.28]))
keyp(m, 48.0, P(AXE_IMPACT, body=[36, 4, 0], rk=60, lk=40, root=[-0.3, 0.22]), "inout")
keyp(m, 55.6, P(W_READY, body=[10, 6, 0]))
fpw(m, 4.0, FPW_SKY, "out3")
fpw(m, 24.0, FPW_SKY, dp=(0.0, 0.06, 0.0))
fpw(m, 27.6, FPW_SKY, "inout", dp=(0.0, 0.08, 0.15))
fpw(m, 30.0, FPW_DOWN, "in")
fpw(m, 48.0, FPW_DOWN)
fpw(m, 55.6, FPW_LOW)
fpl(m, 4.0, FPL_RAISE2H, "out3")
fpl(m, 27.6, FPL_RAISE2H)
fpl(m, 30.0, FPL_SLAM, "in")
fpl(m, 48.0, FPL_SLAM2)
fpl(m, 55.6, FP_LOW)
m.set(softLegs=False)
impacts(m, 30.0, 44.0)
use_skill(m, "giantslayer_ult")

# ------------------------------------------------------------ 이그드라실 워든 (방패 — 이끼 초록 · 나무껍질 · 꽃빛)

# 크게 내디디며 머리 위의 방패를 앞 땅으로 내리침 (왼팔은 옆으로)
YW_SLAM = P(body=[36, 0, 0], head=[-6, 0], ra=shield([0.05, -0.55, 0.83], 10, (0, -0.85, 0.5), (0, 0.5, 0.85)), la=arm([-0.55, -0.35, 0.6], 10), rl=[30, 0, 4],
            ll=[-44, 0, -4], rk=26, lk=54, root=[-0.3, 0.42])

# 루트 그래스프 (효과: 0 ~ 4 방패를 치켜듦 → 4 앞 땅을 내리침 → 8 뿌리가 적을 휘감음 → 8 ~ 14 끌어옴)
GR_REACH = P(YW_SLAM, la=arm([-0.25, -0.1, 0.96], 4))  # 내리친 채 왼손을 앞으로 곧게 뻗음
GR_GRIP = P(YW_SLAM, body=[30, 0, 0], la=bent([-0.2, -0.05, 0.9], 60, (0.3, 1, 0.2)))  # 움켜쥠
GR_YANK = P(body=[-6, 10, 0], head=[-6, 0], ra=shield([0.2, -0.3, 0.9], 60, (0, 1, 0.1), (0.1, 0, 1)), la=bent([-0.2, -0.1, 0.5], 100, (0.3, 1, 0.2)),
            rl=[-20, 0, 8], ll=[10, 0, -8], rk=30, lk=20, root=[-0.16, -0.2])  # 몸을 뒤로 젖히며 움켜쥔 왼손을 끌어당김
m = Motion("yggwarden_grasp", 18, "루트 그래스프 — 방패를 머리 위로 치켜들었다가 크게 내디디며 앞 땅을 내리치고, 왼손을 앞으로 뻗어 움켜쥔 뒤 몸을 뒤로 젖히며 "
           "끌어당김", fade=(0.03, 0.1))
off_bare(m)
keyp(m, 1.8, RAISE, "out3")
keyp(m, 4.0, YW_SLAM, "in")
keyp(m, 6.4, GR_REACH, "out")
keyp(m, 8.0, GR_GRIP, "in")
keyp(m, 11.5, GR_YANK, "out3")
keyp(m, 17.6, READY_PH, "inout")
fpw(m, 1.8, FPW_SKY, "out3")
fpw(m, 4.0, FPW_DOWN, "in")
fpw(m, 8.0, FPW_DOWN)
fpw(m, 11.5, FPS_GUARD, "out3")
fpw(m, 17.6, FPW_LOW)
fpl(m, 1.8, nudge(FP_RAISE, (-0.05, 0.02, 0), (2, 5, 0)), "out3")
fpl(m, 4.0, FP_GROUND, "in")
fpl(m, 6.4, FP_PALM, "out")
fpl(m, 8.0, FPL_CLAW, "in")
fpl(m, 11.5, nudge(FP_GUARD, (0.05, -0.05, 0.15)), "out3")
fpl(m, 16.6, FP_LOW)
m.set(softLegs=False)
impacts(m, 4.0, 8.0)
use_skill(m, "yggwarden_grasp")

# 오크 램 (효과: 0 ~ 6 방패를 앞세워 내달림 → 닿은 적 앞에서 멈춰 들이받음 (2.5칸 앞 과녁 — 2틱쯤) · 지나간 길에 뿌리)
RM_RUN_R = P(body=[26, 0, 0], head=[8, 0], ra=shield([0.15, -0.1, 0.98], 40, (0, 1, 0.05), (0, 0.05, 1)), la=bent([0.25, -0.2, 0.6], 90, (-0.6, 1, 0.2)),
             rl=[30, 0, 4], ll=[-40, 0, -4], rk=30, lk=50, root=[-0.24, 0.3])  # 방패를 앞세워 몸을 숙이고 내달림 (왼손은 방패 뒤를 받침 · 오른발 앞)
RM_RUN_L = P(RM_RUN_R, rl=[-36, 0, 4], ll=[28, 0, -4], rk=54, lk=26)  # 왼발 앞
RM_HIT = P(RM_RUN_R, body=[32, 0, 0], ra=shield([0.12, -0.05, 1], 30, (0, 1, 0.05), (0, 0.05, 1)), rl=[34, 0, 4], ll=[-46, 0, -4], rk=24, lk=56,
           root=[-0.28, 0.46])  # 어깨로 방패를 밀어 들이받음 (크게 내디딤)
m = Motion("yggwarden_ram", 14, "오크 램 — 방패를 앞세워 몸을 숙이고 내달리다 어깨로 방패를 밀어 들이받고, 내디딘 채 버틴 뒤 방패를 가슴 앞에 세움", fade=(0.03, 0.1))
off_bare(m)
keyp(m, 0.8, RM_RUN_R, "out3")
keyp(m, 1.8, RM_RUN_L)
keyp(m, 3.0, RM_HIT, "in")
keyp(m, 6.0, P(RM_HIT, body=[26, 0, 0], root=[-0.22, 0.32]))
keyp(m, 13.6, READY_PH, "inout")
fpw(m, 0.8, FPS_FRONT, "out3")
fpw(m, 3.0, FPS_THRUST, "in")
fpw(m, 6.0, FPS_THRUST)
fpw(m, 13.6, FPW_LOW)
fpl(m, 0.8, FP_GUARD, "out3")
fpl(m, 12.6, FP_LOW)
m.set(softLegs=False)
impacts(m, 3.0)
use_skill(m, "yggwarden_ram")

# 쏜 바인드 (효과: 0 ~ 10 방패를 치켜듦 → 10 땅에 박음 · 가시덩굴 고리가 솟음 → 10 ~ 34 왼손으로 덩굴을 이끎 → 36 주먹을 움켜쥐어 조임)
TB_LEFT = P(PLANT, la=arm([-0.92, -0.25, 0.3], 6))  # 무릎 꿇은 채 왼팔을 왼쪽으로 뻗어 덩굴을 이끎
TB_FRONT = P(PLANT, la=arm([-0.25, -0.1, 0.96], 6))  # 앞으로
TB_RIGHT = P(PLANT, la=arm([0.45, -0.15, 0.88], 8))  # 몸 앞을 지나 오른쪽으로
TB_OPEN = P(PLANT, body=[24, 0, 0], la=arm([-0.3, 0.2, 0.93], 4))  # 손을 펴 앞 위로 듦
TB_CLENCH = P(PLANT, body=[34, 0, 0], la=bent([-0.15, -0.3, 0.6], 120, (0.3, 1, 0.2)), root=[-0.44, 0.0])  # 주먹을 움켜쥐어 끌어내림 (덩굴이 조임)
m = Motion("yggwarden_thorns", 42, "쏜 바인드 — 두 손으로 방패를 머리 위로 들어 올렸다가 무릎을 꿇으며 방패를 땅에 박고, 왼손으로 둘레의 덩굴을 이끌다가 손을 펴 들어 "
           "주먹을 움켜쥐어 끌어내리며 조임", fade=(0.03, 0.1))
off_bare(m)
keyp(m, 2.4, RAISE, "out3")
keyp(m, 6.0, P(RAISE, body=[-14, 0, 1], head=[-30, 0], rk=18, lk=18))
keyp(m, 8.6, RAISE_HI)
keyp(m, 10.0, PLANT, "in")
keyp(m, 13.0, P(PLANT, body=[30, 0, 0], root=[-0.4, 0.0]))
keyp(m, 18.0, TB_LEFT, "inout")
keyp(m, 24.0, TB_FRONT, "inout")
keyp(m, 30.0, TB_RIGHT, "inout")
keyp(m, 33.6, TB_OPEN, "out")
keyp(m, 36.0, TB_CLENCH, "in")
keyp(m, 41.6, READY_PH, "inout")
fpw(m, 2.4, FPW_SKY, "out3")
fpw(m, 8.6, FPW_SKY, dp=(0.02, 0.04, 0.0))
fpw(m, 10.0, FPW_DOWN, "in")
fpw(m, 36.0, FPW_DOWN)
fpw(m, 41.6, FPW_LOW)
fpl(m, 2.4, nudge(FP_RAISE, (-0.05, 0.02, 0), (2, 5, 0)), "out3")
fpl(m, 8.6, nudge(FP_RAISE, (-0.05, 0.02, 0), (2, 5, 0)))
fpl(m, 10.0, FP_GROUND, "in")
fpl(m, 18.0, FPL_WING, "inout")
fpl(m, 24.0, FP_PALM, "inout")
fpl(m, 30.0, FP_PUSH_OUT, "inout")
fpl(m, 33.6, nudge(FP_PALM, (0.0, 0.1, 0.0)), "out")
fpl(m, 36.0, FPL_CLAW, "in")
fpl(m, 40.6, FP_LOW)
m.set(softLegs=False)
impacts(m, 10.0, 36.0)
use_skill(m, "yggwarden_thorns")

# 바크 아머 (태세 — 효과: 0 발밑 뿌리 · 몸을 감는 나무껍질 → 6 일어서며 버팀)
BK_GATHER = P(body=[14, 0, 0], head=[6, 0], ra=shield([0.0, -0.3, 0.95], 95, (-0.4, 1, 0.1), (-0.6, 0, 0.8)), la=L(A_CHEST), rl=[-20, 0, 8], ll=[-20, 0, -8], rk=40,
              lk=40, root=[-0.2, 0.0])  # 방패를 가슴 앞에 끌어안고 웅크림 (껍질이 몸을 감음)
BK_ROOT = P(body=[-8, 0, 0], head=[-14, 0], ra=shield([0.25, -0.2, 0.95], 50, (0, 1, 0.05), (0.1, 0, 1)), la=arm([-0.55, -0.6, 0.2], 8), **LEGS_WIDE)  # 다리를 벌려 땅에 뿌리를 내림
BK_FLEX = P(body=[-14, 0, 0], head=[-22, 0], ra=shield([0.6, 0.3, 0.6], 30, (0, 1, 0), (1, 0, 0.3)), la=bent([-0.6, 0.3, 0.4], 100, (0, 1, 0)), rl=[0, 0, 14],
            ll=[0, 0, -14], rk=14, lk=14, root=[-0.04, 0.0])  # 가슴을 펴고 두 팔에 힘을 줌 (껍질 갑옷)
m = Motion("yggwarden_bark", 22, "바크 아머 — 방패를 가슴에 끌어안고 웅크려 나무껍질이 몸을 감는 동안 버티다가, 다리를 벌려 땅에 뿌리를 내리고 가슴을 펴 두 팔에 힘을 줌",
           fade=(0.03, 0.1))
off_bare(m)
keyp(m, 2.4, BK_GATHER, "out3")
keyp(m, 4.6, P(BK_GATHER, body=[16, 0, 0], root=[-0.22, 0.0]))
keyp(m, 7.0, BK_ROOT, "out3")
keyp(m, 11.0, BK_FLEX, "inout")
keyp(m, 16.0, P(BK_FLEX, body=[-12, 0, 0], head=[-18, 0]))
keyp(m, 21.6, READY_PH, "inout")
fpw(m, 2.4, FPS_GUARD, "out3")
fpw(m, 7.0, FPS_FRONT, "out3")
fpw(m, 11.0, FPS_SPREAD, "inout")
fpw(m, 21.6, FPW_LOW)
fpl(m, 2.4, nudge(FP_CROSS, (0.05, -0.05, 0.1)), "out3")
fpl(m, 7.0, FP_DOWN, "out3")
fpl(m, 11.0, FP_SPREAD_UP, "inout")
fpl(m, 20.6, FP_LOW)
m.set(softLegs=False)
use_skill(m, "yggwarden_bark")

# 월드 트리 포트리스 (효과: 0 ~ 10 방패를 치켜듦 → 10 땅에 박음 · 둘레에 세계수의 뿌리가 솟음 → 14 ~ 26 일어서며 두 팔로 솟는 뿌리를 이끎)
UL_RISE = P(body=[-12, 0, 0], head=[-26, 0], ra=shield([0.7, 0.55, 0.45], 20, (0, 1, 0), (1, 0, 0.3)), la=arm([-0.75, 0.55, 0.35], 6), **LEGS_WIDE)  # 두 팔을 펼쳐 들어 뿌리를 이끎
m = Motion("yggwarden_ult", 34, "월드 트리 포트리스 — 두 손으로 방패를 머리 위로 높이 들어 올렸다가 무릎을 꿇으며 방패를 땅에 깊이 박고, 일어서며 두 팔을 펼쳐 들어 솟는 "
           "뿌리를 이끈 뒤 다리를 벌려 버팀", fade=(0.03, 0.0))
off_bare(m)
keyp(m, 3.0, RAISE, "out3")
keyp(m, 7.6, RAISE_HI)
keyp(m, 10.0, PLANT, "in")
keyp(m, 14.0, P(PLANT, body=[30, 0, 0], root=[-0.4, 0.0]))
keyp(m, 19.0, UL_RISE, "out3")
keyp(m, 26.0, P(UL_RISE, body=[-14, 0, 0], head=[-30, 0]))
keyp(m, 33.6, P(READY_PH, **LEGS_WIDE), "inout")
fpw(m, 3.0, FPW_SKY, "out3")
fpw(m, 7.6, FPW_SKY, dp=(0.02, 0.04, 0.0))
fpw(m, 10.0, FPW_DOWN, "in")
fpw(m, 14.0, FPW_DOWN)
fpw(m, 19.0, FPS_SPREAD, "out3")
fpw(m, 33.6, FPS_FRONT)
fpl(m, 3.0, nudge(FP_RAISE, (-0.05, 0.02, 0), (2, 5, 0)), "out3")
fpl(m, 10.0, FP_GROUND, "in")
fpl(m, 19.0, FP_SPREAD_UP, "out3")
fpl(m, 32.6, FP_LOW)
m.set(softLegs=False)
impacts(m, 10.0)
use_skill(m, "yggwarden_ult")

# 월드 트리 포트리스 :fall (170 − 6 — 내리침 170 = 이 동작의 6): 방패를 머리 위로 치켜들었다가 땅을 힘껏 내리쳐 뿌리들을 가라앉힘
m = Motion("yggwarden_ult_fall", 16, "월드 트리 포트리스 끝 — 방패를 머리 위로 치켜들었다가 크게 내디디며 땅을 힘껏 내리쳐 뿌리들을 가라앉히고, 버틴 뒤 방패를 가슴 앞에 세움",
           fade=(0.0, 0.1))
off_bare(m)
first(m, P(READY_PH, **LEGS_WIDE), FPS_FRONT)
keyp(m, 2.4, RAISE_HI, "out3")
keyp(m, 6.0, YW_SLAM, "in")
keyp(m, 10.0, P(YW_SLAM, body=[32, 0, 0], root=[-0.28, 0.4]))
keyp(m, 15.6, READY_PH, "inout")
fpw(m, 2.4, FPW_SKY, "out3")
fpw(m, 6.0, FPW_DOWN, "in")
fpw(m, 10.0, FPW_DOWN)
fpw(m, 15.6, FPW_LOW)
fpl(m, 2.4, nudge(FP_RAISE, (-0.05, 0.02, 0), (2, 5, 0)), "out3")
fpl(m, 6.0, FP_GROUND, "in")
fpl(m, 14.6, FP_LOW)
m.set(softLegs=False)
impacts(m, 6.0)
use_skill(m, "yggwarden_ult:fall")
