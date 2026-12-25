"""0.51.0 2차 직업 스킬 동작 — 수호기사 2차 (2026-11-06 다시 — 사용자 "레인보우 컨셉이 개짜치고 반전도 이렇다할 멋이 없음 … 나는 멋이 제일 중요함" → 고른 것:
푸른 불사조 · 타락한 흑기사): 각성 피닉스 가드 · 반전 다크 나이트 (틱 0 = 스킬이 나간 틱, 효과의 later · every 와 같은 틱 — PhoenixSkills · DarkknightSkills). 둘 다 방패
(오른손 — 1차 수호기사 job_motions_c 꼴, 왼손은 맨손). 단계 열쇠 (스킬 id:단계) 의 동작은 서버가 그 순간에 다시 보냄 (JobKit.motionLater — 블루 인페르노의 터짐
:burst, 피닉스 디센트의 내리꽂음 :dive, 피스트의 물기 :bite, 어비설 메이의 터뜨림 :crush · JobRecast.motion — 크런치의 다시 누름 :2). 단계 동작의 틱 0 열쇠는 앞 동작의
끝 자세 (한 장 쉬는 자세로 튀지 않게). 피닉스 가드는 방패를 치켜들고 · 날개처럼 팔을 펼쳐 날아들고 · 무릎 꿇어 방패를 박고 · 가슴을 펴 포효하고 · 하늘로 방패를
치켜들어 불사조를 부르는 영웅의 큰 동작, 다크 나이트는 방패를 낮게 들고 몸을 숙인 짐승 같은 기사 — 방패를 앞으로 내질러 물고 · 비틀어 찢고 · 엎드려 뛰어들고 ·
땅에 박은 방패 뒤에서 끌어당기고 · 웅크려 포효하고 · 왼손을 갈퀴처럼 들어 땅의 아가리를 부름 (1차 수호기사 · 다른 직업과 겹치지 않게 — 1차의 방패 치기 strike 꼴은
쓰지 않음)."""
import rune_motion_kit as K
from job_motions_c import shield
from job_motions_d import first, impacts
from rune_motion_kit import (A_CHEST, A_HIP, A_PULL, CALL, FP_CHAMBER, FP_CROSS, FP_DOWN, FP_GROUND, FP_GUARD, FP_JAB, FP_LOW, FP_PALM, FP_PUSH_OUT, FP_RAISE,
                             FP_SPREAD_UP, FPW_DOWN, FPW_LOW, FPW_SKY, FPW_UP, LEGS_FIGHT, LEGS_WIDE, P, L, W_HIGH2, arm, bent, fpl, fpw, keyp, nudge, off_bare,
                             strike, use_skill)

Motion = K.Motion

# 피닉스 가드 끝 자세: 방패를 가슴 앞에 세워 들고 왼손은 허리에
READY_PH = P(body=[8, -4, 0], head=[-4, 0], ra=shield([0.2, -0.35, 0.9], 70, (0, 1, 0.1), (0.1, 0, 1)), la=L(A_HIP), **LEGS_FIGHT)
# 다크 나이트 끝 자세: 방패를 낮게 앞으로 내민 채 몸을 숙이고 왼손은 갈퀴처럼 펴 허리 앞에 (노려봄)
READY_DK = P(body=[18, 8, 0], head=[8, -6], ra=shield([0.3, -0.55, 0.78], 55, (0.1, 1, 0.2), (0.2, 0, 1)), la=bent([-0.3, -0.6, 0.55], 70, (0.2, 1, 0.3)),
             **LEGS_FIGHT)

# 1인칭 방패 꼴
FPS_FRONT = dict(p=(-0.3, 0.1, -0.35))  # 앞 가운데에 세움
FPS_GUARD = dict(p=(-0.35, 0.05, -0.2))  # 가슴 앞
FPS_BACK = dict(p=(0.45, -0.25, 0.35))  # 오른쪽 뒤 허리로 당김 (화면 오른쪽 아래 밖)
FPS_THRUST = dict(p=(-0.32, 0.12, -0.6))  # 앞으로 곧게 내지름 (조준점 가까이)
FPS_SPREAD = dict(p=(0.5, 0.0, -0.05))  # 오른쪽 바깥으로 펼침 (날개)
FPL_CLAW = ((-0.05, 0.25, -0.35), (60, 40, 0))  # 왼손을 앞 위로 갈퀴처럼 듦
FPL_WING = ((-0.3, 0.05, -0.05), (20, -40, 0))  # 왼팔을 왼쪽 바깥으로 펼침 (날개)

# 두 손으로 방패를 머리 위로 높이 듦 (불꽃을 받음 · 날개가 펼쳐짐)
RAISE = P(body=[-12, 0, 0], head=[-28, 0], ra=shield([0.1, 0.97, 0.2], 25, (0, 1, 0), (0, 0.4, 1)), la=bent([0.1, 0.97, 0.18], 14, (-0.3, 1, 0)), rl=[0, 0, 10],
          ll=[0, 0, -10], rk=14, lk=14, root=[-0.04, 0.0])
RAISE_HI = P(RAISE, body=[-16, 0, -1], head=[-32, 0], rk=20, lk=20, root=[-0.06, 0.0])
# 무릎을 꿇으며 방패를 앞 땅에 내리꽂음 (왼손은 땅을 짚음)
PLANT = P(body=[34, 0, 0], head=[2, 0], ra=shield([0.06, -0.62, 0.78], 18, (0, -0.3, 1), (0, 0.6, 0.8)), la=arm([-0.3, -0.85, 0.42], 8), rl=[6, 0, 6], rk=94,
          ll=[-84, 0, -6], lk=88, root=[-0.42, 0.0])

# 2026-11-28 피닉스 가드는 지움 (수호기사 각성 자리에 이그드라실 워든 — job_motions_o). 위의 방패 자세 (READY_PH · RAISE · PLANT · FPS_* · FPL_*) 는 워든이 이어 씀

# ------------------------------------------------------------ 다크 나이트 (2026-12-26 명계불 집행관 — 망치: 팔라딘의 반전, DarkknightSkills)
# 사용자 "다크나이트 먼가 스킬셋이 너무 촌티나는데 재 설계하자" (12-25 일식 기사 대신): 몸을 숙인 처형인 — 명계불 망치를 내려찍고 왼손으로 혼불을 앞으로 보내고 ·
# 망치를 끌며 망자의 손 사이를 내달려 내려찍고 · 왼손으로 땅을 움켜쥐어 세 번 끌어당긴 뒤 뛰어올라 내려찍고 · 갑옷 틈의 명계불을 터뜨리며 포효하고 · 망치를 하늘로
# 들어 거대한 망자 기사를 부른 뒤 함께 단두대처럼 내리침. 단계 열쇠: 헬 그립의 뛰어오름 :leap (28) · 라스트 벨의 내리침 :chop (닿기 4틱 전 — 거대한 기사도 같은
# 동작을 함: RigActor 가 jb_darkknight_ult · jb_darkknight_ult_chop 을 그대로 씀)

# 끝 자세: 몸을 숙여 망치를 오른쪽 아래로 늘어뜨리고 왼손은 갈퀴처럼 허리 앞에 (노려봄)
READY_DKH = P(body=[18, 8, 0], head=[8, -6], ra=arm([0.35, -0.75, 0.45], 30, [0.15, -0.95, 0.3]), la=bent([-0.3, -0.6, 0.55], 70, (0.2, 1, 0.3)), **LEGS_FIGHT)
# 망치를 머리 위로 치켜듦 (한 손)
CALL_DK = P(CALL, ra=arm([0.12, 1, 0.08], 5, [0, 1, 0.02]), la=bent([-0.3, 0.3, 0.6], 80, (0.2, 1, 0.3)))
CROUCH_DK = P(body=[36, 0, 0], ra=arm([0.05, -0.65, 0.76], 10, [0, -0.95, 0.3]), la=arm([-0.25, -0.8, 0.5], 12), rl=[-26, 0, 0], ll=[16, 0, 0], rk=48, lk=32,
              root=[-0.3, 0.1])
# 망치를 땅에 박은 채 왼팔을 앞으로 쓸어 혼불을 보냄 (몸을 왼쪽으로 비틂)
SEND = P(body=[22, -10, 0], head=[4, 6], ra=arm([0.25, -0.8, 0.55], 15, [0.05, -0.95, 0.3]), la=arm([-0.35, 0.05, 0.95], 5), **LEGS_WIDE)
# 망치를 뒤로 끌며 몸을 숙여 내달림 (왼팔은 앞으로 — 두 걸음)
DRAG = P(body=[34, 10, 0], head=[-8, -8], ra=arm([0.45, -0.6, -0.35], 20, [0.3, -0.6, -0.75]), la=arm([-0.45, -0.3, 0.6], 25), rl=[-50, 0, 6], rk=70,
         ll=[30, 0, -4], lk=30, root=[-0.18, 0])
DRAG2 = P(DRAG, rl=[30, 0, 6], rk=30, ll=[-50, 0, -4], lk=70)
# 웅크려 왼손으로 앞 땅을 움켜쥠 → 손을 앞으로 뻗음 → 주먹을 허리로 끌어당김 (몸을 뒤로 젖힘)
GRIP_LOW = P(body=[36, 0, 0], head=[-4, 0], ra=arm([0.4, -0.75, 0.2], 25, [0.2, -0.9, -0.3]), la=arm([-0.15, -0.8, 0.6], 10), rl=[-30, 0, 8], rk=60,
             ll=[10, 0, -6], lk=40, root=[-0.3, 0])
GRIP_REACH = P(GRIP_LOW, body=[24, 0, 0], head=[-2, 0], la=arm([-0.2, -0.05, 1.0], 8))
GRIP_PULL = P(GRIP_LOW, body=[14, -12, 0], head=[2, 4], la=bent([-0.35, -0.45, 0.4], 110, (0.2, 1, 0.3)), root=[-0.22, -0.06])
# 갑옷 틈의 명계불을 터뜨리며 두 팔을 아래로 벌리고 젖혀 포효
FLEX = P(body=[-8, 0, 0], head=[-28, 0], ra=arm([0.6, -0.55, 0.35], 35, [0.3, -0.9, 0.3]), la=bent([-0.6, -0.5, 0.35], 60, (0.2, 1, 0.3)), **LEGS_WIDE)
# 망치를 하늘로 들어 망자 기사를 부름 (왼팔은 아래로 펼침) · 종이 울릴 때 젖혀짐
SUMMON = P(CALL_DK, head=[-30, 0], la=arm([-0.75, -0.35, 0.45], 20), **LEGS_WIDE)
TOLLP = P(SUMMON, body=[-12, 0, 0], head=[-38, 0])

# 고스트플레임 크래시 (효과: 0 에 망치에 명계불 → 4 에 내려찍음 → 6 에 혼불이 갈라져 땅을 타고 → 16 에 적에게 닿아 터짐)
m = Motion("darkknight_crunch", 20, "고스트플레임 크래시 — 명계불이 붙은 망치를 내려찍고, 망치를 땅에 박은 채 왼팔을 앞으로 쓸어 땅을 타는 혼불을 보냄", fade=(0.03, 0.1))
strike(m, "smite", 0.1, 4.0)
keyp(m, 9, SEND, "out3")
keyp(m, 14, P(SEND, body=[20, -6, 0], la=arm([-0.25, 0.1, 0.97], 5)))
keyp(m, 19, READY_DKH)
fpw(m, 9, FPW_DOWN, "out3")
fpw(m, 14, FPW_DOWN)
fpw(m, 19, FPW_LOW)
fpl(m, 9, FP_PALM, "out3")
fpl(m, 14, nudge(FP_PALM, (0.05, 0, -0.05)))
fpl(m, 19, FP_LOW)
use_skill(m, "darkknight_crunch")

# 데스 마치 (효과: 0 ~ 6 망자의 손이 길을 냄 → 2 ~ 6 그 길을 내달림 → 8 에 내려찍고 손이 적을 붙잡음)
m = Motion("darkknight_lunge", 14, "데스 마치 — 망치를 뒤로 끌며 몸을 숙여 망자의 손 사이를 내달리고, 적 앞에서 두 손으로 치켜든 망치를 내려찍음", fade=(0.03, 0.1))
keyp(m, 1.0, DRAG, "out3")
keyp(m, 3.5, DRAG2)
keyp(m, 5.0, W_HIGH2, "out3")
strike(m, "slam", 5.5, 8.0)
keyp(m, 13, READY_DKH)
fpw(m, 1.0, FPW_LOW, "out3")
fpw(m, 3.5, FPW_LOW)
fpw(m, 5.0, FPW_UP, "out3")
fpl(m, 1.0, FP_LOW)
use_skill(m, "darkknight_lunge")

# 헬 그립 (효과: 0 에 왼손으로 땅을 움켜쥠 → 2 에 거대한 손이 솟음 → 6 · 16 · 26 에 움켜쥐어 끌어당김 → 28 에 서버가 :leap)
m = Motion("darkknight_feast", 30, "헬 그립 — 웅크려 왼손으로 땅을 움켜쥐고, 손을 앞으로 뻗었다 주먹을 허리로 끌어당기기를 세 번 (땅에서 솟은 거대한 손이 따라 움켜쥠)",
           fade=(0.03, 0.0))
keyp(m, 2, GRIP_LOW, "out3")
for t in (6, 16, 26):
    keyp(m, t - 1.5, GRIP_REACH, "out3")
    keyp(m, t + 1.5, GRIP_PULL, "in")
keyp(m, 30, GRIP_PULL)
fpw(m, 2, FPW_LOW, "out3")
fpl(m, 2, FP_GROUND, "out3")
for t in (6, 16, 26):
    fpl(m, t - 1.5, FP_PALM, "out3")
    fpl(m, t + 1.5, FP_CHAMBER, "in")
use_skill(m, "darkknight_feast")
# :leap (효과: 28 = 0 에 뛰어오름 → 10 (38) 에 내려찍어 처형)
m = Motion("darkknight_feast_leap", 22, "헬 그립 처형 — 거대한 손 위로 뛰어올라 두 손으로 치켜든 망치를 내려찍음", fade=(0.0, 0.1))
keyp(m, 0, GRIP_PULL)
keyp(m, 3, W_HIGH2, "out3")
strike(m, "slam", 7.0, 10.0)
keyp(m, 14, CROUCH_DK)
keyp(m, 20, READY_DKH, "out")
fpw(m, 3, FPW_UP, "out3")
fpw(m, 14, FPW_DOWN)
fpw(m, 20, FPW_LOW)
fpl(m, 3, FP_RAISE, "out3")
fpl(m, 14, FP_LOW)
use_skill(m, "darkknight_feast:leap")

# 헬하임 아머 (태세 — 효과: 0 에 갑옷 틈마다 명계불이 터짐 · 비명)
m = Motion("darkknight_frenzy", 20, "헬하임 아머 — 두 팔을 아래로 벌리고 몸을 젖혀 포효하며 갑옷 틈의 명계불을 터뜨린 뒤 망치를 낮게 늘어뜨림", fade=(0.04, 0.1))
keyp(m, 3, FLEX, "out3")
keyp(m, 10, P(FLEX, body=[-12, 0, 0], head=[-34, 0]))
keyp(m, 16, READY_DKH, "out")
fpw(m, 3, FPW_LOW, "out3")
fpw(m, 16, FPW_LOW)
fpl(m, 3, nudge(FP_PUSH_OUT, (0.05, -0.12, 0.05)), "out3")
fpl(m, 10, nudge(FP_PUSH_OUT, (0.08, -0.1, 0.05)))
fpl(m, 16, FP_LOW)
use_skill(m, "darkknight_frenzy")

# 라스트 벨 (효과: 0 ~ 16 거대한 망자 기사가 솟음 → 10 · 20 · 30 종 → 서버가 내리치기 4틱 전 (42) 에 :chop). 거대한 기사도 이 동작을 그대로 함
m = Motion("darkknight_ult", 44, "라스트 벨 — 망치를 하늘로 들어 거대한 망자 기사를 부르고 (종이 울릴 때마다 몸이 젖혀짐), 두 손으로 망치를 머리 위로 치켜듦",
           fade=(0.04, 0.0))
keyp(m, 4, SUMMON, "out3")
for t in (10, 20, 30):
    keyp(m, t - 1, SUMMON)
    keyp(m, t + 1, TOLLP, "out")
    keyp(m, t + 5, SUMMON, "inout")
keyp(m, 36, SUMMON)
keyp(m, 40, W_HIGH2, "out3")
keyp(m, 44, W_HIGH2)
fpw(m, 4, FPW_SKY, "out3")
fpw(m, 36, FPW_SKY)
fpw(m, 40, FPW_UP, "out3")
fpl(m, 4, FP_LOW)
fpl(m, 36, FP_LOW)
fpl(m, 40, FP_RAISE, "out3")
use_skill(m, "darkknight_ult")
# :chop (효과: 42 = 0 → 4 (46) 에 기사와 함께 단두대처럼 내리침)
m = Motion("darkknight_ult_chop", 26, "라스트 벨 — 거대한 망자 기사와 함께 치켜든 망치를 처형대에 내리치고 웅크린 채 버팀", fade=(0.0, 0.1))
keyp(m, 0, W_HIGH2)
strike(m, "slam", 1.0, 4.0)
keyp(m, 9, CROUCH_DK)
keyp(m, 16, P(CROUCH_DK, body=[38, 0, 0]))
keyp(m, 24, READY_DKH, "out")
fpw(m, 0, FPW_UP)
fpw(m, 9, FPW_DOWN)
fpw(m, 16, FPW_DOWN)
fpw(m, 24, FPW_LOW)
use_skill(m, "darkknight_ult:chop")
