"""0.51.0 2차 직업 스킬 동작 — 전사 각성 워로드 (재설계안 2판 — 사용자 "이펙트가 전직업보다 안좋았음 타격감이 없었음 이펙트가 작았음 동작이 뻣뻣했음")
· 반전 프로스트 레이더 (2026-11-07 재설계안 3판 — 글래디에이터 대신). 틱 0 = 스킬 (또는 단계 열쇠 — 서버가 그 순간에 다시 보냄: JobKit.motion ·
JobRecast.motion) 이 나간 틱, 효과의 later · every 와 같은 틱 (WarlordSkills · FrostraiderSkills).

뻣뻣하지 않게 (job_motions_d 와 같은 기준): 치기 전에 반대쪽으로 크게 감고 낮아짐 → 치는 틱에 뿌리가 앞으로 (내디딤) → 지나쳐 멈췄다 되돌아옴 · 멈춘 자세도
숨 쉬듯 조금씩 · 이어지는 단계는 앞 단계의 끝 자세에서 바로 (들어오는 무게 0). 맞는 때 (impacts — 클라이언트 멈칫이 이 자세에 맞춰 멈춤).
워로드는 두 손으로 무겁게 (도끼를 끌고 · 들어 올려 · 내려찍음), 프로스트 레이더는 한 손 도끼를 던지고 되부름 (빈 손을 뻗어 움켜쥐고 젖힘 · 받음).
몸 쓰는 직업 기준 (제 몸 · 제 도끼 동작만). 몸이 뜨는 단계 (아이스 바운드) 는 다리를 이 파일에서 직접 (softLegs 끔)."""
import rune_motion_kit as K
from job_motions_d import LUNGE_DEEP, carry_spin, first, impacts, strike_with
from rune_motion_kit import (A_CROSS, A_GUARD, A_POINT, A_THROW_FOLLOW, A_THROW_REL, A_THROW_WIND, FP_CHAMBER, FP_DOWN, FP_GUARD, FP_JAB, FP_JAB2,
                             FP_LOW, FP_PUSH_OUT, FPL_RAISE2H, FPW_DOWN, FPW_LOW, FPW_SKY, FPW_SPREAD, FPW_UP, W_HIGH2, W_READY, L, P, arm, bent, fpl,
                             fpw, keyp, nudge, off_bare, spin_right, use_skill)

Motion = K.Motion

# 두 손으로 도끼를 머리 위로 크게 (내려찍기 준비)
AXE_OVER = P(W_HIGH2, head=[-14, 0], body=[-16, 0, 0])
# 내려찍고 도끼를 땅에 박은 채 버팀
AXE_PLANT = P(body=[34, 0, 0], ra=arm([0.05, -0.62, 0.78], 12, [0, -0.9, 0.42]), la=arm([-0.02, -0.65, 0.75], 18), rl=[-24, 0, 0], ll=[16, 0, 0], rk=40,
              lk=30, root=[-0.26, 0.16])
# 내리찍은 자리에서 깊이 웅크려 버팀 (큰 내려찍기)
AXE_IMPACT = P(AXE_PLANT, body=[44, 0, 0], head=[-8, 0], rl=[-34, 0, 10], ll=[20, 0, -8], rk=76, lk=48, root=[-0.4, 0.3])
# 무거운 도끼를 오른쪽 아래에 늘어뜨림 (쉼)
AXE_HANG = P(body=[12, 18, 0], head=[-4, 0], ra=arm([0.45, -0.75, 0.4], 30, [0.4, -0.3, 0.85]), la=arm([-0.45, -0.75, 0.3], 30), rl=[18, 0, 4], ll=[-22, 0, -4],
             rk=26, lk=30, root=[-0.14, 0.12])
FPW_HANG = dict(p=(0.25, -0.5, 0.2), blade=(0.5, 0.15, 0.85))

# 2026-11-28 워로드는 지움 (전사 각성 자리에 자이언트 슬레이어 — job_motions_o). 위의 무거운 도끼 자세 (AXE_OVER · AXE_PLANT · AXE_IMPACT · AXE_HANG) 는 자이언트 슬레이어가 이어 씀

# ------------------------------------------------------------ 프로스트 레이더 (2026-11-07 재설계안 3판 — 글래디에이터 대신: 한 손 서리 도끼를 던져 박고 되부름 ·
# 왼 주먹은 턱 앞 — 얼음빛 · 서리 흰빛)

FR_READY = P(body=[14, -8, 0], head=[-6, 0], ra=arm([0.4, -0.3, 0.86], 75, [0.2, 0.7, 0.68]), la=L(A_GUARD), rl=[20, 0, 6], ll=[-24, 0, -6], rk=30, lk=32,
             root=[-0.16, 0.08])  # 낮게 몸을 숙이고 도끼를 앞에 · 왼 주먹은 턱 앞 (싸울 자세)
FPW_FR = dict(p=(0.1, -0.15, -0.05), blade=(0.2, 0.75, 0.6))
# 도끼를 던진 뒤: 빈 오른손을 앞으로 펼침 (박힌 도끼와 이어짐) · 왼 주먹은 턱 앞
FR_EMPTY = P(body=[12, -10, 0], head=[-6, 0], ra=arm([0.3, 0.05, 0.95], 12, [0.1, 0.9, 0.3]), la=L(A_GUARD), rl=[20, 0, 6], ll=[-24, 0, -6], rk=30, lk=32,
             root=[-0.14, 0.08])
FPW_EMPTY = dict(p=(0.05, 0.05, -0.35), blade=(0.15, 0.95, 0.25))
# 되부름: 빈 손을 앞으로 끝까지 뻗어 움켜쥠 (떨림) → 몸을 뒤로 젖혀 잡아당김 → 날아온 도끼를 받아 손이 뒤로 밀림
PULL_REACH = P(FR_EMPTY, body=[18, -14, 0], ra=arm([0.25, 0.15, 0.96], 4, [0.1, 0.95, 0.2]), root=[-0.2, 0.14])
PULL_YANK = P(FR_READY, body=[-12, 16, 0], head=[-10, 0], ra=bent([0.45, -0.1, 0.35], 80, (0, 0.4, -1)), la=arm([-0.5, -0.4, 0.3], 30), rl=[-24, 0, 8],
              ll=[16, 0, -8], rk=20, lk=30, root=[0.06, -0.16])
CATCH_REACH = P(FR_READY, body=[6, -10, 0], ra=arm([0.25, 0.25, 0.94], 6, [0.1, 0.9, 0.4]))
CATCH_HIT = P(FR_READY, body=[0, 8, 0], head=[-10, 0], ra=arm([0.55, 0.1, 0.55], 50, [0.2, 0.95, -0.25]), root=[-0.1, -0.08])
CATCH_TWIRL = P(FR_READY, body=[12, -4, 0], ra=arm([0.55, 0.0, 0.7], 70, [0.3, -0.2, 0.9]))
# 던지기: 도끼를 오른 어깨 뒤로 크게 감아 낮아짐 (왼손은 겨눈 적을 가리킴) → 크게 내디디며 앞으로 던짐 → 던진 손이 앞 아래로 따라감
TH_WIND = P(body=[4, 34, 0], head=[-8, 0], ra=A_THROW_WIND, la=arm([0.6, 0.1, 0.75], 30), rl=[20, 0, 6], ll=[-26, 0, -6], rk=40, lk=40, root=[-0.22, -0.08])
TH_REL = P(body=[22, -26, 0], head=[-8, 0], ra=A_THROW_REL, la=arm([-0.4, -0.55, 0.15], 30), root=[-0.16, 0.36], **LUNGE_DEEP)
TH_FOLLOW = P(body=[26, -30, 0], head=[-6, 0], ra=A_THROW_FOLLOW, la=arm([-0.45, -0.6, 0.1], 30), root=[-0.2, 0.4], **LUNGE_DEEP)
LEAP_CROUCH = P(body=[30, -6, 0], head=[-14, 0], ra=arm([0.2, 0.9, -0.35], 40, [0.05, 0.35, -0.94]), la=arm([-0.4, -0.5, -0.5], 30), rl=[-42, 0, 10],
                ll=[-42, 0, -10], rk=84, lk=84, root=[-0.34, 0.0])  # 도끼를 머리 위로 들며 웅크림
SLAM_AIR = P(AXE_OVER, body=[-26, 0, 0], ra=arm([0.1, 0.8, -0.58], 34, [0, 0.0, -1]), la=arm([-0.05, 0.8, -0.56], 38), rl=[-48, 0, 8], rk=90, ll=[-22, 0, -8],
             lk=76, root=[0.02, 0.14])  # 떠서 두 손으로 도끼를 머리 뒤까지 젖힘

# 프로스트 바이트 (효과: 2 던짐 → 6 박힘 (서리 +2 — 맞히면 멈칫) → 10 틱 뒤부터 다시 누르면 단계 :recall). 롤 드레이븐 Q · 올라프 Q
m = Motion("frostraider_throw", 16, "프로스트 바이트 — 도끼를 오른 어깨 뒤로 감아 낮아졌다가 크게 내디디며 앞으로 회전시켜 던지고, 던진 손을 앞으로 펼친 채 (박힌 도끼와 이어짐) "
           "왼 주먹을 들고 버팀", fade=(0.03, 0.1))
off_bare(m)
keyp(m, 1.0, TH_WIND, "out3")
keyp(m, 1.6, P(TH_WIND, body=[6, 40, 0], root=[-0.25, -0.12]), "in")
keyp(m, 2.0, TH_REL, "in")
m.arc(2.0, "ra", (-0.2, 0.6, 1))
m.head.setdefault("trail", []).append([m.t(1.6), m.t(3.0)])
keyp(m, 4.0, TH_FOLLOW, "out")
keyp(m, 8.0, FR_EMPTY, "inout")
keyp(m, 15.4, P(FR_EMPTY, body=[10, -8, 0]))
fpw(m, 1.0, dict(p=(0.75, 0.55, 0.45), blade=(0.3, 0.75, -0.6)), "out3")
fpw(m, 1.6, dict(p=(0.8, 0.6, 0.55), blade=(0.25, 0.7, -0.67)), "in")
fpw(m, 2.0, FPW_SPREAD, "in", dp=(-0.3, 0.1, 0.4))
fpw(m, 4.0, FPW_DOWN, "out")
fpw(m, 8.0, FPW_EMPTY, "inout")
fpw(m, 15.4, FPW_EMPTY)
fpl(m, 1.0, nudge(FP_PUSH_OUT, (0.2, 0.05, 0.15), (0, -20, 0)), "out3")
fpl(m, 2.0, FP_LOW, "in")
fpl(m, 8.0, FP_GUARD, "inout")
fpl(m, 15.4, FP_GUARD)
impacts(m, 6.0)
use_skill(m, "frostraider_throw")

# 되부름 (단계 :recall — 0 = 다시 누름: 0 ~ 5 빈 손을 앞으로 뻗어 움켜쥐고 떪 (박힌 도끼가 얼음을 터뜨리며 비틀림) → 5 몸을 젖혀 잡아당김 (도끼가 뽑히며 벰 —
# 맞히면 멈칫) → 9 날아온 도끼를 받음 (손이 뒤로 밀림) → 손목으로 한 바퀴 돌려 싸울 자세)
m = Motion("frostraider_throw_recall", 14, "되부름 — 빈 오른손을 앞으로 끝까지 뻗어 움켜쥐고 떨다가 몸을 뒤로 젖혀 잡아당기고, 날아온 도끼를 받아 손이 뒤로 밀린 뒤 "
           "손목으로 한 바퀴 돌려 싸울 자세", fade=(0.03, 0.1))
off_bare(m)
first(m, P(FR_EMPTY), FPW_EMPTY)
keyp(m, 1.6, PULL_REACH, "out3")
keyp(m, 2.6, P(PULL_REACH, body=[19, -12, 0]))
keyp(m, 3.4, P(PULL_REACH, body=[17, -16, 0]))
keyp(m, 4.2, P(PULL_REACH, body=[19, -13, 0]))
keyp(m, 5.4, PULL_YANK, "out")
keyp(m, 8.0, CATCH_REACH, "inout")
keyp(m, 9.2, CATCH_HIT, "out")
keyp(m, 11.4, CATCH_TWIRL, "inout")
keyp(m, 13.6, P(FR_READY))
m.arc(11.4, "ra", (0.6, 0.0, 1))
fpw(m, 1.6, dict(p=(0.05, 0.12, -0.45), blade=(0.15, 0.95, 0.2)), "out3")
fpw(m, 5.4, dict(p=(0.3, -0.1, 0.25), blade=(0.3, 0.9, -0.3)), "out")
fpw(m, 8.0, dict(p=(0.05, 0.1, -0.35), blade=(0.15, 0.95, 0.25)), "inout")
fpw(m, 9.2, dict(p=(0.25, 0.25, 0.25), blade=(0.25, 0.9, -0.35)), "out")
fpw(m, 11.4, dict(p=(0.2, -0.1, -0.05), blade=(0.35, -0.2, 0.9)), "inout")
fpw(m, 13.6, FPW_FR)
fpl(m, 1.6, FP_GUARD)
fpl(m, 13.6, FP_GUARD)
impacts(m, 5.0)
use_skill(m, "frostraider_throw:recall")

# 아이스 바운드 (효과: 0 ~ 10 서리 바람을 타고 날아감 (JobMove.hop — 박힌 도끼의 적 · 겨눈 적 앞으로) → 10 내려찍음 (둘레 · 얼음 가시 — 맞히면 멈칫) · 서리 갑옷)
m = Motion("frostraider_leap", 14, "아이스 바운드 — 도끼를 머리 위로 들며 웅크렸다 뛰어올라 공중에서 무릎을 당기고 두 손으로 도끼를 머리 뒤까지 젖힌 뒤, 내려앉으며 곧게 "
           "내려찍어 깊이 웅크려 버팀", fade=(0.02, 0.1))
off_bare(m)
keyp(m, 1.2, LEAP_CROUCH, "out3")
keyp(m, 3.0, P(AXE_OVER, body=[-18, 0, 0], rl=[-56, 0, 8], rk=96, ll=[-28, 0, -8], lk=82, root=[0.0, 0.12]), "out")
keyp(m, 7.6, SLAM_AIR)
strike_with(m, "slam", 8.4, 10.0, 11.4, a=P(SLAM_AIR), b=P(AXE_IMPACT))
keyp(m, 13.4, P(AXE_IMPACT, body=[38, 0, 0], root=[-0.35, 0.25]))
fpw(m, 1.2, FPW_UP, "out3")
fpw(m, 3.0, FPW_SKY, "out")
fpw(m, 13.4, FPW_DOWN)
fpl(m, 1.2, FPL_RAISE2H, "out3")
fpl(m, 7.6, nudge(FPL_RAISE2H, (0.05, 0.1, 0.0), (8, 0, 0)))
fpl(m, 9.0, ((0.18, 0.12, 0.05), (45, -15, 0)))
fpl(m, 10.0, nudge(FP_DOWN, (-0.2, 0, 0), (0, 40, 0)), "in")
fpl(m, 13.4, nudge(FP_DOWN, (-0.2, -0.05, 0), (0, 40, 0)))
m.set(softLegs=False)
impacts(m, 10.0)
use_skill(m, "frostraider_leap")

# 샤터 (효과: 0 ~ 8 도끼를 머리 위로 감아 올림 → 8 내려찍어 얼음 결정에 가둠 (맞히면 멈칫) → 22 ~ 27 몸을 크게 비틀어 감음 → 28 결정째 가로로 후려쳐 깨부숨 (큰 숫자))
TW_WIND = P(body=[10, 70, 0], head=[-6, 0], ra=arm([0.75, -0.2, -0.6], 30, [0.6, 0.2, -0.75]), la=bent([0.3, -0.3, 0.3], 80, (0.8, 0.2, -0.3)), rl=[22, 0, 8],
            ll=[-30, 0, -8], rk=46, lk=50, root=[-0.28, -0.1])  # 몸을 오른쪽으로 크게 감고 도끼를 오른쪽 뒤 낮게
TW_HIT = P(body=[18, -60, 0], head=[-6, 0], root=[-0.2, 0.4], **LUNGE_DEEP)  # 크게 내디디며 왼쪽 끝까지 돌아감
OVER2 = P(AXE_OVER, body=[-24, 0, 0], head=[-18, 0], rl=[22, 0, 6], ll=[-30, 0, -6], rk=30, lk=40, root=[-0.12, 0.1])
m = Motion("frostraider_shatter", 34, "샤터 — 두 손으로 도끼를 머리 위로 크게 들어 올렸다가 내디디며 곧게 내려찍어 얼음 결정에 가두고, 도끼를 땅에 댄 채 숨을 고른 뒤 "
           "몸을 오른쪽으로 크게 비틀어 감았다가 결정째 가로로 크게 후려침", fade=(0.03, 0.1))
off_bare(m)
keyp(m, 3.0, P(OVER2, body=[-18, 0, 0], head=[-14, 0]), "out3")
keyp(m, 6.0, OVER2)
strike_with(m, "slam", 6.6, 8.0, 9.6, a=P(OVER2), b=P(AXE_IMPACT))
keyp(m, 13.0, P(AXE_PLANT, body=[36, 0, 0]))
keyp(m, 18.0, P(AXE_PLANT, body=[32, 4, 0], root=[-0.24, 0.14]))
keyp(m, 22.0, P(TW_WIND, body=[8, 50, 0]), "inout")
keyp(m, 25.6, TW_WIND, "out3")
strike_with(m, "slash_h", 26.4, 28.0, 30.4, a=P(TW_WIND), b=P(TW_HIT))
keyp(m, 33.4, P(FR_READY))
fpw(m, 3.0, FPW_UP, "out3")
fpw(m, 6.0, FPW_SKY)
fpw(m, 13.0, FPW_DOWN)
fpw(m, 22.0, FPW_LOW, "inout")
fpw(m, 33.4, FPW_FR)
fpl(m, 3.0, FPL_RAISE2H, "out3")
fpl(m, 8.0, nudge(FP_DOWN, (-0.2, 0, 0), (0, 40, 0)), "in")
fpl(m, 18.0, FP_LOW)
fpl(m, 33.4, FP_GUARD)
impacts(m, 8.0, 28.0)
use_skill(m, "frostraider_shatter")

# 요툰 그립 (태세 — 0 등 뒤 서리 거인이 깨어나 도끼를 크게 내려침 (JobTraits16.jotunnOn) · 얼음 고리 셋)
GATHER = P(body=[30, 0, 0], head=[10, 0], ra=bent([0.2, -0.2, 0.6], 90, (-1, 0.3, 0.2)), la=bent([-0.2, -0.2, 0.6], 90, (1, 0.3, 0.2)), rl=[-30, 0, 10],
           ll=[-30, 0, -10], rk=70, lk=70, root=[-0.3, 0])  # 웅크려 도끼와 왼 주먹을 가슴 앞에 모음
ROAR = P(body=[-16, 0, 0], head=[-26, 0], ra=arm([0.85, 0.45, 0.15], 20, [0.4, 0.9, 0.1]), la=L(arm([0.85, 0.45, 0.15], 20)), rl=[0, 0, 14], ll=[0, 0, -14],
         rk=16, lk=16, root=[-0.02, 0.0])  # 몸을 뒤로 젖히며 두 팔을 크게 벌려 하늘로 포효
m = Motion("frostraider_jotunn", 18, "요툰 그립 — 웅크려 도끼와 왼 주먹을 가슴 앞에 모았다가 몸을 뒤로 젖히며 두 팔을 크게 벌려 하늘을 향해 포효하고 (등 뒤 서리 거인이 깨어남), "
           "낮게 내디뎌 싸울 자세", fade=(0.03, 0.1))
off_bare(m)
keyp(m, 2.0, GATHER, "out3")
keyp(m, 4.4, ROAR, "out")
keyp(m, 9.0, P(ROAR, body=[-18, 0, 0], head=[-28, 0]))
keyp(m, 12.0, P(FR_READY, body=[18, -8, 0], root=[-0.2, 0.1]), "inout")
keyp(m, 17.4, P(FR_READY))
fpw(m, 2.0, FPW_LOW, "out3")
fpw(m, 4.4, FPW_SPREAD, "out")
fpw(m, 12.0, FPW_FR, "inout")
fpl(m, 2.0, FP_CHAMBER, "out3")
fpl(m, 4.4, nudge(FP_PUSH_OUT, (0.25, 0.1, 0.1), (0, -30, 0)), "out")
fpl(m, 12.0, FP_GUARD, "inout")
use_skill(m, "frostraider_jotunn")

# 핌불윈터 (효과: 0 ~ 6 도끼를 몸 뒤 아래로 감음 → 6 하늘 높이 던짐 → 하늘이 얼어붙음 · 빙하 도끼가 자람 → 26 겨눈 곳에 내리꽂힘 (맞히면 멈칫) → 42 되부름
# (빈 손을 뻗어 움켜쥐고 젖힘) → 46 빙하가 산산이 깨짐 · 도끼를 받음 (큰 숫자))
UP_WIND = P(body=[24, 10, 0], head=[-4, 0], ra=arm([0.3, -0.6, -0.7], 30, [0.2, -0.3, -0.9]), la=arm([-0.3, -0.5, 0.6], 30), rl=[-34, 0, 10], ll=[-34, 0, -10],
            rk=70, lk=70, root=[-0.3, 0])  # 도끼를 몸 뒤 아래로 감고 깊이 웅크림
UP_THROW = P(body=[-20, -4, 0], head=[-34, 0], ra=arm([0.1, 0.99, 0.05], 2, [0, 1, 0.05]), la=arm([-0.5, -0.4, 0.4], 30), rl=[0, 0, 10], ll=[0, 0, -10], rk=6,
             lk=6, root=[0.0, 0.02])  # 몸을 펴며 하늘로 던져 올림
SUMMON = P(body=[-8, -12, 0], head=[-20, 0], ra=arm([0.15, 0.97, 0.15], 4, [0.05, 1, 0.1]), la=L(A_POINT), rl=[16, 0, 8], ll=[-20, 0, -8], rk=18, lk=22,
           root=[-0.04, 0.02])  # 오른손은 하늘로 뻗고 왼손으로 겨눈 곳을 가리킴 (빙하 도끼를 부름)
m = Motion("frostraider_ult", 50, "핌불윈터 — 도끼를 몸 뒤 아래로 감아 웅크렸다 하늘 높이 던져 올리고, 오른손을 하늘로 뻗은 채 왼손으로 겨눈 곳을 가리켜 빙하 도끼를 부르다 "
           "왼손을 내리꽂듯 휘둘러 내리고, 빈 손을 앞으로 뻗어 움켜쥐며 몸을 젖혀 되불러 받음", fade=(0.03, 0.1))
off_bare(m)
keyp(m, 3.0, UP_WIND, "out3")
keyp(m, 5.0, P(UP_WIND, body=[28, 12, 0], root=[-0.34, 0]), "in")
keyp(m, 6.0, UP_THROW, "in")
m.head.setdefault("trail", []).append([m.t(5.0), m.t(6.6)])
keyp(m, 9.0, P(UP_THROW, body=[-18, -6, 0]), "out")
keyp(m, 13.0, SUMMON, "inout")
keyp(m, 22.0, P(SUMMON, body=[-10, -14, 0], head=[-22, 0]))
keyp(m, 26.0, P(SUMMON, body=[18, -10, 0], head=[-4, 0], la=arm([-0.2, -0.7, 0.7], 10), root=[-0.16, 0.16]), "in")
keyp(m, 30.0, P(FR_EMPTY, body=[16, -10, 0]))
keyp(m, 38.0, PULL_REACH, "inout")
keyp(m, 39.4, P(PULL_REACH, body=[19, -12, 0]))
keyp(m, 40.6, P(PULL_REACH, body=[17, -16, 0]))
keyp(m, 42.0, PULL_YANK, "out")
keyp(m, 45.0, CATCH_REACH, "inout")
keyp(m, 46.2, CATCH_HIT, "out")
keyp(m, 49.4, P(FR_READY))
fpw(m, 3.0, FPW_LOW, "out3")
fpw(m, 6.0, FPW_SKY, "in")
fpw(m, 9.0, FPW_EMPTY, "out")
fpw(m, 38.0, dict(p=(0.05, 0.12, -0.45), blade=(0.15, 0.95, 0.2)), "inout")
fpw(m, 42.0, dict(p=(0.3, -0.1, 0.25), blade=(0.3, 0.9, -0.3)), "out")
fpw(m, 46.2, dict(p=(0.25, 0.25, 0.25), blade=(0.25, 0.9, -0.35)), "out")
fpw(m, 49.4, FPW_FR)
fpl(m, 3.0, FP_LOW, "out3")
fpl(m, 13.0, nudge(FP_JAB2, (0.0, 0.1, 0.0)), "inout")
fpl(m, 26.0, nudge(FP_DOWN, (-0.2, 0, 0), (0, 40, 0)), "in")
fpl(m, 30.0, FP_GUARD)
fpl(m, 49.4, FP_GUARD)
impacts(m, 26.0, 46.0)
use_skill(m, "frostraider_ult")
