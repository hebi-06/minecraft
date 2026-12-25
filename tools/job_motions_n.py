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
from rune_motion_kit import (A_CHEST, A_HIP, A_PULL, CALL, FP_CROSS, FP_DOWN, FP_GROUND, FP_GUARD, FP_JAB, FP_LOW, FP_PALM, FP_PUSH_OUT, FP_RAISE,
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

# ------------------------------------------------------------ 다크 나이트 (2026-12-25 일식 기사 — 망치: 팔라딘의 반전, DarkknightSkills)
# 몸을 숙인 짐승 같은 기사는 그대로 — 망치를 낮게 늘어뜨리고 · 내려찍고 · 웅크려 그림자로 가라앉고 · 땅을 짓누른 채 왼손으로 움켜쥐어 끌어당기고 · 하늘로 치켜들어
# 검은 태양을 부름. 단계 열쇠: 이클립스 폴의 내리꽂음 :slam (닿기 6틱 전) · 터짐 :nova (4틱 전)

# 끝 자세: 몸을 숙여 망치를 오른쪽 아래로 늘어뜨리고 왼손은 갈퀴처럼 허리 앞에 (노려봄)
READY_DKH = P(body=[18, 8, 0], head=[8, -6], ra=arm([0.35, -0.75, 0.45], 30, [0.15, -0.95, 0.3]), la=bent([-0.3, -0.6, 0.55], 70, (0.2, 1, 0.3)), **LEGS_FIGHT)
# 망치를 머리 위로 치켜듦 (한 손) · 두 손으로 하늘 높이
CALL_DK = P(CALL, ra=arm([0.12, 1, 0.08], 5, [0, 1, 0.02]), la=bent([-0.3, 0.3, 0.6], 80, (0.2, 1, 0.3)))
RAISE2 = P(body=[-12, 0, 0], head=[-30, 0], ra=arm([0.08, 0.97, 0.2], 20, [0, 1, 0.1]), la=bent([0.08, 0.97, 0.18], 14, (-0.3, 1, 0)), rl=[0, 0, 10], ll=[0, 0, -10],
           rk=16, lk=16, root=[-0.05, 0.0])
# 몸을 낮춰 망치를 오른쪽 아래 뒤로 (올려치기 준비) → 몸을 펴며 올려침
DK_LOW = P(body=[30, 24, 0], head=[10, -12], ra=arm([0.42, -0.7, 0.22], 40, [0.25, -0.9, -0.35]), la=bent([-0.3, -0.5, 0.6], 70, (0.2, 1, 0.3)), rl=[-28, 0, 0],
           ll=[18, 0, 0], rk=56, lk=34, root=[-0.26, 0.1])
DK_UP = P(body=[-10, -18, 0], head=[-14, 8], ra=arm([0.08, 0.9, 0.42], 10, [0.05, 0.95, 0.3]), la=arm([-0.5, -0.5, 0.5], 20), rl=[12, 0, 0], ll=[-16, 0, 0], rk=14,
          lk=18, root=[0.0, 0.25])
# 깊이 웅크림 (그림자로 가라앉음)
SINK = P(body=[44, 0, 0], head=[12, 0], ra=arm([0.3, -0.85, 0.35], 30, [0.1, -0.95, 0.3]), la=arm([-0.3, -0.85, 0.4], 10), rl=[-70, 0, 6], ll=[-70, 0, -6], rk=110,
         lk=110, root=[-0.62, 0.0])
# 망치로 땅을 짓누르고 왼손을 앞으로 뻗음 (중력장)
PRESS = P(body=[26, 0, 0], head=[2, 0], ra=arm([0.2, -0.75, 0.6], 20, [0.05, -0.95, 0.3]), la=arm([-0.1, 0.12, 1.0], 8), **LEGS_WIDE)
PRESS_PULL = P(PRESS, body=[18, 0, 0], la=bent([-0.2, 0.0, 0.5], 95, (0.2, 1, 0.3)))
CROUCH_DK = P(body=[36, 0, 0], ra=arm([0.05, -0.65, 0.76], 10, [0, -0.95, 0.3]), la=arm([-0.25, -0.8, 0.5], 12), rl=[-26, 0, 0], ll=[16, 0, 0], rk=48, lk=32,
              root=[-0.3, 0.1])

# 이클립스 크러시 (효과: 4 에 내려찍기 → 15 에 올려치며 검은 불꽃 물결)
m = Motion("darkknight_crunch", 20, "이클립스 크러시 — 검은 불꽃이 붙은 망치를 내려찍고, 몸을 낮춰 되받아 올려치며 불꽃을 앞으로 쓸어 보냄", fade=(0.03, 0.1))
strike(m, "smite", 0.1, 4.0)
keyp(m, 11.5, DK_LOW, "out3")
keyp(m, 15, DK_UP, "out3")
keyp(m, 19, READY_DKH)
fpw(m, 11.5, FPW_LOW, "out3")
fpw(m, 15, FPW_UP, "out3")
fpw(m, 19, FPW_LOW)
fpl(m, 15, FP_PALM, "out3")
fpl(m, 19, FP_LOW)
use_skill(m, "darkknight_crunch")

# 섀도 스텝 (효과: 0 ~ 2 그림자로 녹음 → 2 에 적의 등 뒤로 → 뛰어올라 8 에 내려찍음)
m = Motion("darkknight_lunge", 14, "섀도 스텝 — 깊이 웅크려 그림자로 가라앉았다가, 적의 등 뒤에서 솟아 뛰어오르며 망치를 머리 위로 들어 내려찍음", fade=(0.03, 0.1))
keyp(m, 1.5, SINK, "out3")
keyp(m, 3.5, P(W_HIGH2, head=[-10, 0]), "out3")
strike(m, "slam", 4.5, 8.0)
keyp(m, 13, READY_DKH)
fpw(m, 1.5, FPW_LOW, "out3")
fpw(m, 3.5, FPW_UP, "out3")
use_skill(m, "darkknight_lunge")

# 그래비티 웰 (효과: 0 에 땅을 짓누름 → 6 · 16 · 26 에 끌어당김 → 38 에 검은 태양이 내려앉아 짓뭉갬)
m = Motion("darkknight_feast", 42, "그래비티 웰 — 망치로 땅을 짓누른 채 왼손을 앞으로 뻗어 움켜쥐듯 끌어당기기를 세 번, 검은 태양이 내려앉을 때 주먹을 내리쳐 짓뭉갬",
           fade=(0.03, 0.1))
keyp(m, 1.5, PRESS, "out3")
for t in (6, 16, 26):
    keyp(m, t - 1.5, PRESS, "out3")
    keyp(m, t + 1.5, PRESS_PULL, "in")
keyp(m, 34, P(PRESS, la=arm([-0.1, 0.7, 0.7], 10)), "out3")
keyp(m, 38, P(PRESS, body=[30, 0, 0], la=bent([-0.1, -0.35, 0.7], 100, (0.2, 1, 0.3))), "in")
keyp(m, 42, READY_DKH)
fpw(m, 1.5, FPW_DOWN, "out3")
fpw(m, 38, FPW_DOWN)
for t in (6, 16, 26):
    fpl(m, t - 1.5, FP_PALM, "out3")
    fpl(m, t + 1.5, nudge(FP_PALM, (0.05, -0.05, 0.25), (-10, 10, 0)), "in")
fpl(m, 34, FP_RAISE, "out3")
fpl(m, 38, FP_DOWN, "in")
fpl(m, 42, FP_LOW)
use_skill(m, "darkknight_feast")

# 블랙 선 (태세 — 효과: 0 ~ 8 망치에서 검은 태양이 솟아 머리 위에 뜸)
m = Motion("darkknight_frenzy", 20, "블랙 선 — 망치를 하늘로 치켜들어 검은 태양을 띄우고, 몸을 젖혀 포효한 뒤 망치를 낮게 늘어뜨림", fade=(0.04, 0.1))
keyp(m, 4, P(CALL_DK, head=[-26, 0]), "out3")
keyp(m, 10, P(CALL_DK, body=[-8, 0, 0], head=[-34, 0]))
keyp(m, 16, READY_DKH, "out")
fpw(m, 4, FPW_SKY, "out3")
fpw(m, 10, FPW_SKY)
fpw(m, 16, FPW_LOW)
use_skill(m, "darkknight_frenzy")

# 이클립스 폴 (효과: 0 ~ 30 검은 태양이 내려옴 → 서버가 닿기 6틱 전에 :slam · 터짐 4틱 전에 :nova)
m = Motion("darkknight_ult", 30, "이클립스 폴 — 망치를 두 손으로 하늘 높이 치켜들어 해를 가리고, 검은 태양을 끌어내리듯 버팀", fade=(0.04, 0.0))
keyp(m, 4, RAISE2, "out3")
keyp(m, 24, P(RAISE2, head=[-36, 0], rk=24, lk=24, root=[-0.1, 0.0]))
fpw(m, 4, FPW_SKY, "out3")
fpw(m, 24, FPW_SKY)
fpl(m, 4, FP_RAISE, "out3")
use_skill(m, "darkknight_ult")
m = Motion("darkknight_ult_slam", 16, "이클립스 폴 — 치켜든 망치를 검은 태양과 함께 땅으로 내리꽂음", fade=(0.0, 0.0))
keyp(m, 0, P(RAISE2, head=[-36, 0], rk=24, lk=24, root=[-0.1, 0.0]))
strike(m, "slam", 1.0, 6.0)
keyp(m, 10, CROUCH_DK)
keyp(m, 16, P(CROUCH_DK, body=[38, 0, 0]))
fpw(m, 10, FPW_DOWN)
use_skill(m, "darkknight_ult:slam")
m = Motion("darkknight_ult_nova", 16, "이클립스 폴 끝 — 박은 망치를 짚고 일어서며 왼팔을 펼쳐 검은 불꽃을 터뜨림", fade=(0.0, 0.1))
keyp(m, 0, P(CROUCH_DK, body=[38, 0, 0]))
keyp(m, 4, P(body=[-10, 0, 0], head=[-18, 0], ra=arm([0.3, -0.7, 0.6], 20, [0.1, -0.95, 0.3]), la=arm([-0.95, 0.25, 0.2], 5), **LEGS_WIDE), "out3")
keyp(m, 14, READY_DKH, "out")
fpw(m, 0, FPW_DOWN)
fpw(m, 14, FPW_LOW)
fpl(m, 4, FP_SPREAD_UP, "out3")
fpl(m, 14, FP_LOW)
use_skill(m, "darkknight_ult:nova")
