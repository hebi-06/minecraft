#!/usr/bin/env python3
"""보스들을 큰 덩어리 느낌으로 (2027-01-02 — 사용자 "헬은 냅둬 그리고 나머지 보스도 큰덩어리 느낌으로 만들자", 기준은 claude/baldr-raid.md 「큰 덩어리 느낌」).
뼈대 (이름 · 피벗 · 쉬는 회전) 와 동작은 있는 그대로 두고 (Boss.load) 상자와 그림만 새로 그림 → tools/boss_art/<키> 의 geo · png · glow 만 바뀜 (animation 은 그대로).
  상자 100개 밑 · 굵은 픽셀 (px = 모델 px / 칸) · 납작한 색 두세 톤 + 네모난 이음줄 · 어두운 관절 · 큰 어깨와 손 · 큰 머리와 빛나는 눈.

  python3 tools/chunky_bosses.py [키 …]                       # tools/boss_art 로 내보냄 (다음: pc_bosses.py → vanilla_models.py → self_mark_guard.py)
  python3 tools/chunky_bosses.py [키 …] --preview <폴더>       # 미리보기 JSON (tools 밖 보기 페이지)
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from chunky import Boss, block, edge, grooves, hx, lit, pick, plain, slits, split, stamp  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
GOLD = ("#ffdc70", "#eab03e", "#c4842a", "#9a5f22")
BOSSES = {}


def boss(key, scale, variants=("",), px=3):
    """그리기 함수 등록: f(K, B) — K = 뼈대를 가져온 Boss, B = K.box"""
    def wrap(f):
        def make():
            K = Boss.load(key, scale, variants, px)
            f(K, K.box)
            K.settle()
            return K
        BOSSES[key] = make
        return make
    return wrap


def sides(f):
    """오른쪽 (+x) 기준으로 적은 상자들을 양쪽에: f(뼈 이름 앞말, X) — X(x, w) 는 상자의 x 시작"""
    f("right", lambda x, w: x, 1)
    f("left", lambda x, w: -x - w, -1)


def scythe_blade(B, bone, x, cy, cz, ro, segs, paint, glow, thick=4.5):
    """굽은 날 (x 면에 누운 초승달): 가운데 (cy, cz) · 바깥 반지름 ro. segs = ((각, 길이, 너비) …) — 각 0 = 앞 (-z), 90 = 아래. 안쪽 가장자리가 빛남"""
    for i, (a, L, w) in enumerate(segs):
        t, thick = math.radians(a), thick + (0.3 if i % 2 else -0.3 if i else 0)   # 겹친 판이 깜빡이지 않게 두께를 번갈아
        c = [x, cy - (ro - w / 2) * math.sin(t), cz - (ro - w / 2) * math.cos(t)]
        if a <= 45:
            B(bone, [x - thick / 2, c[1] - L / 2, c[2] - w / 2], [thick, L, w], edge(paint, glow, {"right": "l", "left": "r", "back": "lrtb"}), r=[a, 0, 0] if a else None, p=c)
        else:
            B(bone, [x - thick / 2, c[1] - w / 2, c[2] - L / 2], [thick, w, L], edge(paint, glow, {"right": "t", "left": "t", "top": "lrtb"}), r=[a - 90, 0, 0] if a != 90 else None, p=c)


# ==================================================================== 허수아비 킹 — 호박 머리 · 보라 외투 · 짚 · 나무 십자 · 큰 낫 · 왼어깨의 까마귀 (진짜 표시)
STRAW = ("#f6d878", "#e0b648", "#ae7f26", "#8f651b")
WOOD = ("#8f5f38", "#774c2c", "#523219", "#3f2613")
COAT = ("#7146ab", "#5d3694", "#3c2068", "#2f1853")
PUMP = ("#f7962c", "#e67c18", "#b04f0a", "#8f3e08")
STEEL = ("#96a2b6", "#7d8aa0", "#525d73", "#404a5d")
CROW = ("#33323f", "#262530", "#191820", "#121118")
FIRE_EYE = "#ffd23c"

PUMPKIN_FACE = """
.oo....oo.
oYYo..oYYo
oYYYooYYYo
.oYYooYYo.
..oo..oo..
Yo..oo..oY
YYoYooYoYY
oYYYYYYYYo
.oYoYYoYo.
..o.oo.o..
"""


def pumpkin_head(B, bone, x, y, z):
    """호박 머리 (가운데 아래 앞 모서리가 x · y · z): 옆으로 불룩한 두 겹"""
    face = {"Y": (FIRE_EYE, 1), "o": (PUMP[3], 0)}
    B(bone, [x - 18, y + 3, z + 3], [36, 27, 30], grooves(PUMP, 4, 3))
    B(bone, [x - 15, y, z], [30, 33, 36], stamp(grooves(PUMP, 3, 1), PUMPKIN_FACE, face))


@boss("scarecrow_king", 0.94)
def scarecrow_king(K, B):
    coat = lambda s, **k: block(COAT, s, **k)                       # noqa: E731
    straw = lambda s: grooves(STRAW, 2, s)                         # noqa: E731
    wood = lambda s: grooves(WOOD, 3, s)                           # noqa: E731
    gold = lambda s: block(GOLD, s, flat=True)                     # noqa: E731
    # 허리 · 외투 자락
    B("body", [-13.5, 73.5, -7.5], [27, 9, 15], block(WOOD, 1, line=False))
    B("body", [-15, 78, -9], [30, 6, 18], straw(2))
    B("body", [-4.5, 77, -11.4], [9, 7.5, 3], gold(3))
    sides(lambda n, X, s: (B(n + "Skirt", [X(1.5, 15), 42, -11.4], [15, 37.5, 4.5], coat(4 + s)), B(n + "Skirt", [X(1.2, 15.6), 36, -11.7], [15.6, 6, 5.1], gold(5))))
    B("lantern", [-16.5, 57, -21], [9, 12, 9], stamp(block(("#4b4456", "#3a3445", "#2a2533", "#1f1b27"), 6, flat=True), "YY\nYY", {"Y": ("#ffb52e", 1)}, face=("front", "back", "left", "right")))
    B("lantern", [-13.5, 69, -18], [3, 9, 12], wood(7))
    # 망토: 위 한 판 · 아래 세 갈래
    B("cape", [-18, 46.5, 6], [36, 37.5, 4.5], coat(8))
    for i, (x, w, h) in enumerate(((-19.5, 12, 30), (-7.5, 15, 39), (7.5, 12, 24))):
        B("cape2", [x, 46.5 - h, 6], [w, h, 4.5], coat(9 + i))
    # 몸통: 짚이 터져 나온 앞섶 · 넓은 어깨 · 등에 멘 나무 가로대
    B("chest", [-15, 84, -10.5], [30, 21, 21], coat(12))
    B("chest", [-21, 102, -12], [42, 19.5, 24], coat(13))
    B("chest", [-6, 84, -13.5], [12, 37.5, 4.5], straw(14))
    B("chest", [-13.5, 118.5, -10.5], [27, 6, 21], straw(15))
    B("chest", [-42, 106.5, 12], [84, 7.5, 7.5], wood(16))
    for x in (-51, 42):
        B("chest", [x, 104.4, 10], [9, 12, 12], straw(17))
    # 머리 · 비뚤어진 금관
    pumpkin_head(B, "head", 0, 120, -18)
    B("crown", [-13.5, 150, -13.5], [27, 6, 27], gold(20))
    for i, (x, z, h) in enumerate(((-13.5, -13.5, 9), (7.5, -13.5, 9), (-3, -13.5, 13.5), (-13.5, 7.5, 9), (7.5, 7.5, 9))):
        B("crown", [x, 156, z], [6, h, 6], gold(21 + i))
    B("crown", [-3, 150.6, -15], [6, 4.8, 3], lit("#c77dff", "#a14fe8"))

    def arm(n, X, s):
        B(n + "Arm", [X(10.5, 18), 99, -9], [18, 18, 18], coat(30 + s))
        B(n + "Arm", [X(9.9, 19.2), 96, -9.6], [19.2, 4.5, 19.2], gold(31))
        B(n + "Arm", [X(13.5, 9), 84, -4.5], [9, 13.5, 9], wood(32))
        B(n + "Forearm", [X(9, 15), 60, -7.5], [15, 25.5, 15], coat(33 + s))
        B(n + "Forearm", [X(7.5, 18), 55.5, -9], [18, 6, 18], straw(34))
    sides(arm)
    B("rightHand", [7.5, 42, -6], [12, 13.5, 12], wood(35))
    B("leftHand", [-19.5, 42, -6], [12, 12, 12], wood(36))
    for i in range(3):
        B("leftHand", [-19.5 + i * 4.5, 30, -6], [3, 12, 4.5], wood(37 + i))
    # 까마귀 (왼어깨)
    crow = lambda s: block(CROW, s, line=False)                    # noqa: E731
    B("crow", [-33, 117, -7.5], [12, 9, 15], crow(40))
    B("crowHead", [-31.5, 124.5, -13.5], [9, 9, 9], stamp(crow(41), "Y", {"Y": ("#ff5a3c", 1)}, face=("left", "right")))
    B("crowHead", [-28.5, 126, -19.5], [3, 3, 6], plain("#e0a63a"))
    B("crowWingR", [-21.9, 117, -6], [3, 7.5, 18], crow(42))
    B("crowWingL", [-35.1, 117, -6], [3, 7.5, 18], crow(43))
    B("crowTail", [-31.5, 118.5, 6], [9, 3, 12], crow(44))

    def leg(n, X, s):
        B(n + "Leg", [X(1.5, 12), 42, -6], [12, 34.5, 12], block(WOOD, 50 + s, line=False))
        B(n + "Shin", [X(0.6, 13.8), 34.5, -6.9], [13.8, 7.5, 13.8], straw(51))
        B(n + "Shin", [X(2.1, 10.8), 9, -5.4], [10.8, 27, 10.8], wood(52))
        B(n + "Foot", [X(0, 15), 0, -13.5], [15, 10.5, 21], block(("#4d3a5c", "#3d2c4b", "#2b1d36", "#1f1428"), 53, line=False))
        B(n + "Foot", [X(3, 9), 0, -19.5], [9, 6, 6], gold(54))
    sides(leg)
    # 낫: 굵은 자루 · 다섯 단으로 굽은 날 (안쪽 가장자리가 불빛)
    B("scythe", [11.25, 45.25, -87], [4.5, 4.5, 126], wood(60))
    for z in (-60, -24, 15, 36):
        B("scythe", [10.5, 44.5, z], [6, 6, 4.5], gold(61))
    B("scythe", [9.75, 43.75, -93], [7.5, 9, 12], gold(62))
    scythe_blade(B, "scythe", 13.5, 42, -54, 54, ((0, 24, 21), (22.5, 22.5, 18), (45, 22.5, 15), (67.5, 24, 10.5), (90, 21, 7.5)), block(STEEL, 63, line=False), "#ffa02c")


# ==================================================================== 전갈 둘 — 등판 세 장 · 큰 집게 · 굵은 꼬리 마디 · 독주머니. 사막 = 주황 등판 + 모래빛 + 연두 독 / 바위 = 현무암 + 용암 이음줄
def scorpion(K, B, shell, pale, joint, tip, glow, eye, hot):
    sh = lambda s, **k: block(shell, s, glow_line=hot, **k)        # noqa: E731
    pa = lambda s: block(pale, s, line=False)                      # noqa: E731
    jo = lambda s: block(joint, s, line=False)                     # noqa: E731
    ti = lambda s: block(tip, s, flat=True)                        # noqa: E731
    # 몸: 어두운 배 · 모래빛 옆구리 셋 · 등판 셋 (계단처럼 겹침)
    B("body", [-12, 4.5, -36], [24, 7.5, 60], jo(1))
    for i, (x, z, w, d, tw, td, ty) in enumerate(((-18, -42, 36, 27, 42, 25.5, 24), (-19.5, -15, 39, 24, 45, 24, 27), (-15, 9, 30, 21, 36, 19.5, 24))):
        B("body", [x, 9, z], [w, 16.5, d], pa(2 + i))
        B("body", [-tw / 2, ty, z + 1.5], [tw, 9, td], sh(5 + i))
    B("body", [-8.1, 12, 30], [16.2, 13.5, 7.5], jo(8))
    B("body", [-7.5, 35.1, -9], [15, 3, 12], ti(9))
    B("body", [-4.5, 36.6, -6], [9, 3, 6], lit(glow))
    sides(lambda n, X, s: [B("body", [X(x, 4.5), y, z], [4.5, 9, 4.5], ti(10)) for x, y, z in ((12, 32.4, -36), (15, 35.4, -13.5), (15, 35.4, 1.5), (10.5, 32.4, 18))])
    # 얼굴: 눈 여섯 · 큰 송곳니 둘
    B("body", [-12, 9, -48], [24, 15, 7.5], stamp(sh(11, line=False), "E.EE.E\n......\n.E..E.", {"E": (eye, 1)}, dy=-1))
    sides(lambda n, X, s: B("body", [X(1.5, 7.5), 1.5, -52.5], [7.5, 12, 7.5], ti(12)))

    def claw(n, X, s):
        B(n + "Claw", [X(10.5, 12), 11.4, -51], [12, 12, 22.5], jo(20))
        B(n + "Claw", [X(8.4, 16.2), 20.4, -47.4], [16.2, 6, 15], sh(21, line=False))
        B(n + "Arm", [X(3, 27), 6, -84], [27, 21, 34.5], pa(22))
        B(n + "Arm", [X(0.6, 31.8), 24, -81.6], [31.8, 9, 28.5], sh(23 + s))
        B(n + "Arm", [X(3, 12), 7.5, -112.5], [12, 18, 28.5], sh(24 + s))
        B(n + "Arm", [X(6, 9), 9, -121.5], [9, 13.5, 9], ti(25))
        B(n + "Finger", [X(19.5, 10.5), 7.5, -111], [10.5, 16.5, 30], pa(26))
        B(n + "Finger", [X(18, 9), 9, -120], [9, 13.5, 9], ti(27))
    sides(claw)

    def legs(n, X, s):
        for k, z in enumerate((-30, -20, -10, 0)):
            B(f"{n}Leg{k}", [X(15, 22.5), 11.4, z - 4.5], [22.5, 10.5, 9], sh(30 + k, line=False))
            B(f"{n}Shin{k}", [X(30, 9), 3, z - 4.2], [9, 15, 8.4], pa(34 + k))
            B(f"{n}Shin{k}", [X(31.5, 6), -12, z - 3], [6, 15, 6], ti(38))
    sides(legs)
    # 꼬리 다섯 마디 (마디마다 등에 판) · 독주머니 (옆 · 위로 빛이 샘) · 침
    for k, (z, w) in enumerate(((36, 18), (55, 16.5), (74, 15), (92, 13.5), (109, 12))):
        B(f"tail{k + 1}", [-w / 2, 18 - w / 2, z - 1.5], [w, w, 19.5], pa(40 + k))
        B(f"tail{k + 1}", [-w / 2 - 1.5, 18 - w / 2 - 3, z + 1.5], [w + 3, 6, 13.5], sh(45 + k, line=False))   # 말린 꼬리의 바깥쪽 = 쉬는 자세의 아래
    B("stinger", [-10.5, 9, 124.5], [21, 19.5, 19.5], stamp(sh(50, line=False), "GG.GG\nGG.GG\n.....\nGG.GG", {"G": (glow, 1)}, face=("left", "right", "top")))
    B("stingTip", [-3.6, 13.5, 142.5], [7.2, 9, 13.5], ti(51))
    B("stingTip", [-2.1, 15, 154.5], [4.2, 6, 9], lit(glow))


@boss("desert_scorpion", 1.4)
def desert_scorpion(K, B):
    scorpion(K, B, ("#ee9244", "#d97a2e", "#934413", "#7a360d"), ("#f2dba4", "#e2c484", "#b18d4c", "#94713a"), ("#69452f", "#573724", "#3e2618", "#2f1c11"),
             ("#5d3030", "#4a2527", "#33181b", "#271114"), "#b8ff3d", "#ff4b38", False)


@boss("rock_scorpion", 1.9)
def rock_scorpion(K, B):
    scorpion(K, B, ("#4c4f59", "#3e414a", "#ff7c1f", "#2a2c33"), ("#858b97", "#717783", "#4d525d", "#40444e"), ("#33353d", "#292b32", "#1d1e24", "#15161b"),
             ("#26272d", "#1d1e23", "#141519", "#0f1013"), "#ffb437", "#ffb437", True)


# ==================================================================== 크라켄 — 층층이 쌓인 네모 머리 · 커다란 외눈 둘 · 산호 왕관 · 굵은 팔 여덟 (마디 둘씩 한 상자)
SEA = ("#64a06a", "#4c8556", "#28503a", "#1f3f2e")
SUCK = ("#d9a4e8", "#b87bd0", "#7a4496", "#5e3377")
CORAL = ("#ff9a63", "#f07a45", "#b04b22", "#8c3916")
ABYSS = ("#24433c", "#1b352f", "#122621", "#0d1c18")

BIG_EYE = """
.YYY.
YYKYY
YYKYY
YYKYY
.YYY.
"""


@boss("kraken", 0.85, px=5)
def kraken(K, B):
    sea = lambda s, **k: block(SEA, s, **k)                        # noqa: E731
    dark = lambda s: block(ABYSS, s, line=False)                   # noqa: E731
    coral = lambda s: block(CORAL, s, flat=True)                   # noqa: E731
    B("base", [-30, 0, -30], [60, 25, 60], dark(1))
    B("body", [-35, 22, -35], [70, 30, 70], sea(2))
    B("body", [-37.5, 50, -37.5], [75, 7.5, 72.5], dark(3))
    B("body", [-12.5, 7.5, -42.5], [25, 17.5, 10], dark(4))
    B("beak", [-7.5, 5, -47.5], [15, 12.5, 12.5], block(("#f2dba4", "#d9b877", "#a8814a", "#86653a"), 5, flat=True))
    B("siphon", [25, 15, 2.5], [20, 12.5, 12.5], sea(6, line=False))
    eye = {"Y": ("#ffb72e", 1), "K": ("#2a1206", 0)}

    def eyes(n, X, s):
        B(n + "Eye", [X(9, 30), 20, -40], [30, 30, 15], stamp(dark(7), BIG_EYE, eye))
        B(n + "Eye", [X(6.5, 35), 50, -45], [35, 7.5, 20], sea(8, line=False))
        B(n + "Lid", [X(11.5, 25), 25, -38.5], [25, 22.5, 3], sea(9, line=False))
        B(n + "Eye2", [X(5, 12.5), 24.5, -40], [12.5, 12.5, 10], stamp(dark(10), "Y", {"Y": ("#ffb72e", 1)}))
    sides(eyes)
    # 머리 네 층 (위로 갈수록 좁음) + 층 사이 어두운 띠 + 옆 지느러미 판
    for i, (y, h, x, z0, d) in enumerate(((45, 30, 35, -25, 70), (75, 40, 42.5, -30, 85), (115, 25, 32.5, -20, 65), (140, 15, 20, -7.5, 42.5))):
        B("mantle", [-x, y, z0], [2 * x, h, d], sea(20 + i))
    B("mantle", [-37.5, 70, -27.5], [75, 7.5, 77.5], dark(25))
    B("mantle", [-35, 111, -24], [70, 7.5, 72.5], dark(26))
    sides(lambda n, X, s: B("mantle", [X(42.5, 12.5), 80, 0], [12.5, 30, 50], sea(27, line=False)))
    for x, y, z, h in ((-5, 155, 5, 25), (-32.5, 140, 0, 20), (22.5, 140, 0, 20), (-7.5, 140, 37.5, 20)):
        B("mantle", [x, y, z], [10, h, 10], coral(30))
    # 팔: 홀수 마디에만 (짝수 마디는 바닐라에서 앞 마디에 묶임 — pc_bosses vfold)
    W = {1: 27.5, 3: 25, 5: 20, 7: 15, 9: 10, 10: 8.5, 11: 7.5}   # 끝 마디는 굽어서 10번에도

    def arms(side, X, s):
        for n in (1, 2, 3, 4):
            z = [K.B[f"{side}Arm{n}_{k}"]["pivot"][2] for k in range(1, 13)] + [-200]
            for k, w in W.items():
                z1 = z[9] if k == 9 else z[10] if k == 10 else max(z[k + 1] if k + 1 < 12 else -201, -201)
                h = max(7.5, w * 0.8)
                B(f"{side}Arm{n}_{k}", [-w / 2, 13.5 - h / 2, z1 - 2], [w, h, z[k - 1] - z1 + 4], split(sea(40 + k + n, line=w > 12), block(SUCK, 50 + k, line=False), 1))
            for k in (1, 3):
                w = W[k]
                B(f"{side}Arm{n}_{k}", [-w / 2 + 2.5, 13.5 + w * 0.4 - 2.5, z[k + 1] + 5], [w - 5, 7.5, 22.5], dark(60) if k == 3 else coral(61))
    sides(arms)


# ==================================================================== 거대 웜 — 넓은 껍질 고리와 붉은 살 마디가 번갈아 · 네 갈래로 벌어지는 입 · 깨진 땅
SHELL = ("#ecd29a", "#d8b877", "#9a753c", "#7c5c2d")
FLESH = ("#8e2f35", "#762329", "#ff8b3a", "#4f151b")
DIRT = ("#7d6650", "#695441", "#45362a", "#35291f")


@boss("great_worm", 1.0, px=5)
def great_worm(K, B):
    shell = lambda s, **k: block(SHELL, s, **k)                    # noqa: E731
    flesh = lambda s: slits(FLESH, 4, seed=s)                      # noqa: E731
    dirt = lambda s: block(DIRT, s, line=False)                    # noqa: E731
    horn = lambda s: block(("#5b4632", "#4a3828", "#33261a", "#271c13"), s, flat=True)   # noqa: E731
    B("base", [-42.5, -2.5, -42.5], [85, 5, 85], block(DIRT, 1))
    for i in range(1, 9):
        x, _, z = K.B[f"rubble{i}"]["pivot"]
        w = (27.5, 22.5, 30, 20, 27.5, 22.5, 27.5, 20)[i - 1]
        B(f"rubble{i}", [x - w / 2, -5, z - 25], [w, 12.5 if i % 2 else 15, 25], dirt(2 + i))
    # 마디: 홀수 = 껍질 고리 (넓음), 짝수 = 붉은 살 (이음줄이 빛남)
    for k in range(1, 12):
        y = K.B[f"seg{k}"]["pivot"][1]
        if k % 2:
            w = 77.5 if k < 7 else 72.5 if k == 7 else 65
            B(f"seg{k}", [-w / 2, y + 1, -w / 2], [w, 15, w], shell(20 + k))
            B(f"seg{k}", [-w / 2 + 6, y - 3, -w / 2 + 6], [w - 12, 23, w - 12], horn(31))
            if k in (3, 5, 7, 9):
                for x, z, dx, dz in ((w / 2 - 2.5, -5, 12.5, 10), (-w / 2 - 10, -5, 12.5, 10), (-5, w / 2 - 2.5, 10, 12.5)):
                    B(f"seg{k}", [x, y + 4, z], [dx, 10, dz], horn(32))
        else:
            w = 55 if k < 8 else 50
            B(f"seg{k}", [-w / 2, y - 4, -w / 2], [w, 25, w], flesh(20 + k))
    # 머리: 두꺼운 목깃 · 눈 (네 면에 빛나는 네모 셋씩) · 입속 불빛 · 네 턱
    eyes = stamp(shell(40), "Y..Y..Y\n.......", {"Y": ("#ffb13d", 1)}, face=("front", "back", "left", "right"))
    B("head", [-37.5, 187.5, -37.5], [75, 15, 75], horn(41))
    B("head", [-32.5, 197.5, -32.5], [65, 20, 65], eyes)
    B("head", [-22.5, 212.5, -22.5], [45, 7.5, 45], lit("#ff9a3c", "#c2451f"))

    def petal(n, ax, sg):
        """턱 하나: 바깥 껍질 판 둘 + 끝의 송곳니 + 안쪽 붉은 살 (다물면 네 쪽 부리)"""
        def bx(u, y, v, su, sy, sv, paint):
            """u = 턱의 너비 쪽, v = 바깥 쪽 (가운데에서의 거리)"""
            o = [u, y, sg * v if sg > 0 else -v - sv] if ax == 2 else [sg * v if sg > 0 else -v - sv, y, u]
            B(n + "Petal", o, [su, sy, sv] if ax == 2 else [sv, sy, su], paint)
        bx(-17.5, 210, 16, 35, 25, 12.5, shell(42 + (sg > 0) + ax, line=False))
        bx(-12.5, 232.5, 19, 25, 17.5, 11, shell(46))
        bx(-5, 247.5, 21, 10, 15, 8, block(("#fff6df", "#f0e0bd", "#c9b084", "#a88f64"), 47, flat=True))
        bx(-15, 215, 13, 30, 20, 4, block(FLESH, 44, line=False))
    petal("front", 2, -1)
    petal("back", 2, 1)
    petal("right", 0, 1)
    petal("left", 0, -1)


# ==================================================================== 요르문간드 — 청록 비늘 상자가 이어진 몸 · 금빛 배 · 등의 빛나는 지느러미 · 네모난 용 머리와 뿔
TEAL = ("#2f9c95", "#21827f", "#0f4a4e", "#0b393d")
BELLY = ("#f0d78f", "#dcbc69", "#a17c34", "#7f6128")
FIN = ("#8dfff0", "#4fe3d6")
BONE = ("#f4ead0", "#ddcda6", "#a8946a", "#877552")


@boss("jormungandr", 0.7, px=6)
def jormungandr(K, B):
    teal = lambda s, **k: block(TEAL, s, **k)                      # noqa: E731
    skin = lambda s: split(teal(s), block(BELLY, s, line=False), 2)   # noqa: E731
    deep = lambda s: block(("#17595c", "#114a4d", "#0a3134", "#072528"), s, line=False)   # noqa: E731
    bone = lambda s: block(BONE, s, flat=True)                     # noqa: E731
    fin = lit(FIN[1], FIN[0])

    def seg(n, z0, z1, w, h, i, f=True):
        """마디 하나: 몸통 + (하나 걸러) 등판 · 지느러미"""
        B(n, [-w / 2, 0, z0], [w, h, z1 - z0 + 3], skin(i))
        if f:
            B(n, [-3, h - 3, (z0 + z1) / 2 - 7.5], [6, 15 if w > 18 else 9, 15], fin)
        else:
            B(n, [-w / 2 - 1.5, h - 6, z0 + 4], [w + 3, 9, z1 - z0 - 8], deep(i))
    for i, (n, z0, z1, w) in enumerate((("neck4", -24, 2, 27), ("neck3", 0, 28, 30), ("neck2", 26, 54, 33), ("neck1", 52, 80, 36))):
        seg(n, z0, z1, w, w, 1 + i, i % 2 == 1)
    seg("body", 78, 120, 39, 36, 6)
    zs = [K.B[f"tail{k}"]["pivot"][2] for k in range(1, 17)] + [416]
    for k in range(1, 17):
        w = 36 - 1.9 * (k - 1)
        seg(f"tail{k}", zs[k - 1] - 2, zs[k], w, w * 0.94, 10 + k, k % 2 == 0)
    B("tailFin", [-3, -3, 411], [6, 24, 21], fin)
    B("tailFin", [-3, 9, 429], [6, 21, 15], fin)
    # 머리: 네모난 두개골 · 눈두덩 · 긴 주둥이 · 아래턱 · 송곳니
    gl = {"Y": ("#ffe14d", 1), "K": ("#10282b", 0)}
    B("head", [-18, 3, -57], [36, 30, 39], stamp(stamp(teal(30), "KYY\nKYY", gl, face="right", dx=2), "YYK\nYYK", gl, face="left", dx=-1))
    B("head", [-15, 3, -93], [30, 18, 39], teal(31))
    B("head", [-21, 30, -60], [42, 9, 24], deep(32))
    B("head", [-16.5, 19.5, -96], [33, 6, 15], deep(33))
    B("head", [-3, 36, -48], [6, 15, 21], fin)
    sides(lambda n, X, s: [B("head", [X(x, 6), y, z], [6, 12, 6], bone(34)) for x, y, z in ((9, -6, -93), (9, -3, -75))])
    B("jaw", [-15, -12, -87], [30, 12, 63], split(deep(35), block(BELLY, 35, line=False), 1))
    sides(lambda n, X, s: B("jaw", [X(9, 6), -3, -84], [6, 12, 6], bone(36)))

    def horns(n, X, s):
        B(n + "Horn", [X(6, 10.5), 21, -45], [10.5, 10.5, 33], bone(37))
        B(n + "HornTip", [X(7.5, 7.5), 22.5, -14], [7.5, 7.5, 21], bone(38))
        B(n + "Horn2", [X(9, 9), 12, -41], [9, 9, 30], bone(39))
        B(n + "Frill", [X(13.5, 4.5), 0, -36], [4.5, 27, 27], fin)
    sides(horns)


# ==================================================================== 니드호그 — 검보라 비늘 상자 · 핏빛 날개막과 심장 · 네모난 용 머리 · 굵은 다리와 발톱
SCALE_ = ("#5f5788", "#4c4570", "#a62c4f", "#221d3a")
BLOOD = ("#a62c4f", "#8a2242", "#521129", "#3d0c1e")
RED = "#ff3f52"


@boss("nidhogg", 1.0, px=5)
def nidhogg(K, B):
    sc = lambda s, **k: block(SCALE_, s, **k)                      # noqa: E731
    low = lambda s: block(("#8d86ab", "#756e94", "#4b4568", "#3b3655"), s, line=False)   # noqa: E731
    skin = lambda s, k=2: split(sc(s), low(s), k)                  # noqa: E731
    dark = lambda s: block(("#2b2644", "#221e38", "#15122a", "#100d20"), s, line=False)  # noqa: E731
    bone = lambda s: block(BONE, s, flat=True)                     # noqa: E731
    web = lambda s: grooves(BLOOD, 3, s)                           # noqa: E731
    B("body", [-22.5, 35, -45], [45, 45, 40], skin(1, 3))
    B("body", [-17.5, 37.5, -7.5], [35, 37.5, 27.5], skin(2, 3))
    B("body", [-20, 35, 17.5], [40, 42.5, 25], skin(3, 3))
    B("body", [-27.5, 57.5, -40], [55, 17.5, 25], sc(4, line=False))
    B("body", [-12.5, 37.5, -49], [25, 25, 7.5], dark(5))
    B("body", [-7.5, 42.5, -52.5], [15, 15, 7.5], lit(RED, "#a62c4f"))
    for z, h in ((-37.5, 15), (-12.5, 12.5), (12.5, 12.5)):
        B("body", [-5, 75 if z == -12.5 else 77.5, z], [10, h, 15], dark(6))
    for i, (z0, z1, w) in enumerate(((-62, -38, 32.5), (-82, -60, 29), (-100, -80, 26), (-116, -98, 23))):
        B(f"neck{i + 1}", [-w / 2, 52.5 + i, z0 - 3], [w, w - 3, z1 - z0 + 4], skin(10 + i))
        B(f"neck{i + 1}", [-3.75, 77.5 - i * 2.5, z0 + 3], [7.5, 9, 12.5], dark(14))
    gl = {"Y": (RED, 1), "K": ("#120e22", 0)}
    B("head", [-16, 54, -142.5], [32, 27.5, 30], stamp(stamp(sc(20), "KYY", gl, face="right", dx=1), "YYK", gl, face="left", dx=-1))
    B("head", [-11.25, 54, -172.5], [22.5, 15, 32.5], sc(21))
    B("head", [-18.75, 74, -147.5], [37.5, 7.5, 22.5], dark(22))
    B("head", [-13, 66, -174], [26, 6, 14], dark(23))
    sides(lambda n, X, s: [B("head", [X(x, 5), 46, z], [5, 9, 5], bone(24)) for x, z in ((5.5, -171), (5.5, -156))])
    B("jaw", [-10, 44, -167.5], [20, 9, 51], skin(25, 1))
    sides(lambda n, X, s: B("jaw", [X(4, 5), 52, -165], [5, 7.5, 5], bone(26)))

    def horns(n, X, s):
        B(n + "Horn", [X(3, 10), 66, -127], [10, 10, 35], bone(27))
        B(n + "HornTip", [X(4.25, 7.5), 67.25, -95], [7.5, 7.5, 22.5], bone(28))
        B(n + "Horn2", [X(6.75, 7.5), 58, -124], [7.5, 7.5, 25], bone(29))
    sides(horns)

    def wing(n, X, s):
        B(n + "Wing", [X(15, 52.5), 69, -17.5], [52.5, 9, 10], sc(30, line=False))
        B(n + "Wing", [X(17.5, 47.5), 71, -8], [47.5, 3, 45], web(31))
        B(n + "WingTip", [X(61, 57.5), 69.5, -17], [57.5, 7.5, 8], sc(32, line=False))
        B(n + "WingTip", [X(62.5, 27.5), 71.2, -9.5], [27.5, 3, 52.5], web(33))
        B(n + "WingTip", [X(90, 22.5), 71, -9.5], [22.5, 3, 35], web(34))
        B(n + "WingTip", [X(59, 7.5), 70.5, -30], [7.5, 7.5, 14], bone(35))
    sides(wing)

    def legs(n, X, s):
        B(n + "FrontLeg", [X(11, 22.5), 35, -41], [22.5, 35, 26], sc(40 + s))
        B(n + "FrontShin", [X(12.5, 16), 10, -37], [16, 30, 16], sc(42, line=False))
        B(n + "FrontFoot", [X(10.5, 20), 0, -47.5], [20, 12.5, 27.5], dark(43))
        B(n + "HindLeg", [X(9, 22.5), 30, 10], [22.5, 35, 27.5], sc(44 + s))
        B(n + "HindShin", [X(11, 15), 10, 17.5], [15, 27.5, 15], sc(46, line=False))
        B(n + "HindFoot", [X(8.5, 20), 0, 5], [20, 12.5, 27.5], dark(47))
        for b, x, z in (("FrontFoot", 10.5, -55), ("HindFoot", 8.5, -2.5)):
            for i in (0, 1):
                B(n + b, [X(x + 1 + i * 10.5, 7.5), 0, z], [7.5, 6, 9], bone(48))
    sides(legs)
    z = [K.B[f"tail{k}"]["pivot"][2] for k in range(1, 9)] + [184]
    for k in range(1, 9):
        w = 31 - 2.9 * (k - 1)
        B(f"tail{k}", [-w / 2, 58 - w / 2, z[k - 1] - 3], [w, w, z[k] - z[k - 1] + 5], skin(50 + k, 1))
        if k % 2:
            B(f"tail{k}", [-3.75, 57 + w / 2, z[k - 1] + 4], [7.5, 9, 12.5], dark(60))
    B("tailTip", [-10, 53.5, 182.5], [20, 6, 20], sc(61, line=False))
    B("tailTip", [-5, 54, 200], [10, 5, 17.5], lit(RED, "#a62c4f"))


# ==================================================================== 스콜과 하티 — 한 몸의 두 늑대. 오른쪽 (+x) = 하티 (흰 서리 · 달), 왼쪽 = 스콜 (검은 재 · 해).
#   상태 텍스처: 밑 그림 = 황혼 (둘 다 깨어 있음) · day = 하티의 빛이 꺼짐 · night = 스콜의 빛이 꺼짐
FROST = ("#f4fafd", "#dbe8f0", "#93b6cb", "#7798ae")
ASH = ("#453a40", "#352c32", "#1e181d", "#171216")
MOON, MOON_OFF = "#86e6ff", "#8fa9b8"
SUNF, SUNF_OFF = "#ffa52b", "#5c4438"


@boss("skoll_hati", 0.9, ("", "day", "night"), px=5)
def skoll_hati(K, B):
    mo, mg = [MOON, MOON_OFF, MOON], [1, 0, 1]
    su, sg_ = [SUNF, SUNF, SUNF_OFF], [1, 1, 0]
    frost = lambda s, **k: block(FROST, s, **k)                    # noqa: E731
    lines = ("#453a40", "#352c32", "#ff7a1f", "#171216")
    ash = lambda s, **k: block([lines, lines, ASH], s, glow_line=[True, True, False], rows=True, **k)   # noqa: E731
    ashp = lambda s: block(ASH, s, line=False)                     # noqa: E731
    bone = lambda s: block(BONE, s, flat=True)                     # noqa: E731

    def light(col, on, rim):
        """켜지면 빛나고 꺼지면 어두운 색"""
        return lambda q: (np.where(((q.edge == 0) & (q.w > 2) & (q.h > 2))[..., None], hx(rim if on[q.v] else col[q.v]), hx(col[q.v])), np.full((q.h, q.w), float(on[q.v])))
    ice, fire = light(mo, mg, "#d8f8ff"), light(su, sg_, "#ff6a1f")

    def both(a, b):
        """몸 가운데 (x = 0) 에서 두 털이 들쭉날쭉 갈림"""
        def f(q):
            ca, ga = a(q)
            cb, gb = b(q)
            m = q.X < np.where(np.floor(q.Y / 5) % 2 == 0, 2.5, -2.5) + np.where(np.floor(q.Z / 10) % 2 == 0, 0, 2.5)
            return np.where(m[..., None], cb, ca), np.where(m, gb, ga)
        return f
    B("body", [-25, 30, -50], [50, 47.5, 40], both(frost(1), ash(1)))
    B("body", [-20, 35, -12.5], [40, 37.5, 27.5], both(frost(2), ash(2)))
    B("body", [-22.5, 32.5, 12.5], [45, 42.5, 27.5], both(frost(3), ash(3)))
    B("body", [-30, 50, -55], [60, 35, 25], both(frost(4, line=False), ashp(4)))
    for z, h in ((-45, 15), (-20, 12.5), (5, 12.5), (27.5, 10)):
        B("body", [2.5, 77.5 if z == -45 else 70, z], [7.5, h + (5 if z == -45 else 0), 10], ice)
        B("body", [-10, 77.5 if z == -45 else 70, z], [7.5, h + (5 if z == -45 else 0), 10], fire)

    def head(n, X, s):
        r = s > 0
        fur, pl, lt = (frost, lambda k: frost(k, line=False), ice) if r else (ash, ashp, fire)
        col, on = (mo, mg) if r else (su, sg_)
        B(n + "Neck", [X(-1, 25), 52.5, -71], [25, 32.5, 34], fur(10))
        B(n + "Neck", [X(-4, 31), 47.5, -56], [31, 40, 15], pl(11))
        gl = {"Y": (col, on), "K": ("#15171c", 0)}
        B(n + "Head", [X(-3.5, 25), 57.5, -90], [25, 22.5, 25], stamp(stamp(fur(12), "KYY", gl, face="right", dx=1), "YYK", gl, face="left", dx=-1))
        B(n + "Head", [X(1.5, 15), 57.5, -112.5], [15, 12.5, 25], pl(13))
        B(n + "Head", [X(4, 10), 66, -115], [10, 6, 7.5], plain("#15171c"))
        B(n + "Head", [X(-5, 28), 75, -92.5], [28, 6, 12.5], pl(14))
        for x in (-3.5, 14):
            B(n + "Head", [X(x, 7.5), 78, -76], [7.5, 14, 7.5], pl(15))
        for x in (2.5, 10.5):
            B(n + "Head", [X(x, 5), 50, -111], [5, 7.5, 5], bone(16))
        B(n + "Jaw", [X(2.5, 13), 48, -107.5], [13, 8, 38], pl(17))
        B(n + "Jaw", [X(4, 10), 55, -102.5], [10, 3, 27.5], plain("#a8324a"))
        for x in (3, 10.5):
            B(n + "Jaw", [X(x, 4.5), 55, -107], [4.5, 7.5, 4.5], bone(18))
        # 다리 · 꼬리
        B(n + "FrontLeg", [X(3.5, 17.5), 29, -44], [17.5, 34, 22.5], fur(20))
        B(n + "FrontShin", [X(5, 14), 7, -42.5], [14, 31, 15], pl(21))
        B(n + "FrontPaw", [X(3.5, 17), 0, -52.5], [17, 10, 24], fur(22, line=False) if r else ashp(22))
        B(n + "HindLeg", [X(3, 19), 34, 13], [19, 31, 27.5], fur(23))
        B(n + "HindShin", [X(5, 14), 12.5, 25], [14, 30, 15], pl(24))
        B(n + "HindFoot", [X(3.5, 17), 0, 14], [17, 14, 24], pl(25))
        B(n + "Tail1", [X(-0.5, 13), 57.5, 37.5], [13, 13, 22.5], pl(26))
        B(n + "Tail2", [X(-4, 20), 56, 55], [20, 20, 22.5], fur(27))
        B(n + "Tail3", [X(-1, 14), 57, 73], [14, 14, 25], lt)
    sides(head)
    # 하티의 달 (세운 초승달) · 스콜의 해 (불꽃 왕관)
    for o, sz in (([1.5, 74, -79], [15, 6, 7.5]), ([-5, 78, -79], [7.5, 15, 7.5]), ([15.5, 78, -79], [7.5, 15, 7.5]), ([-2.5, 91, -79], [6, 7.5, 7.5]), ([14.5, 91, -79], [6, 7.5, 7.5])):
        B("rightCrest", o, sz, ice)
    for o, sz in (([-20, 76, -88], [22, 7.5, 22]), ([-17.5, 82, -84], [7.5, 12.5, 7.5]), ([-8, 82, -84], [7.5, 17.5, 7.5]), ([-13, 82, -74], [7.5, 15, 7.5])):
        B("leftCrown", o, sz, fire)


# ==================================================================== 이미르 — 서리 바위 몸 · 털가죽 어깨와 허리 · 얼음 수염과 뿔 · 두 날 얼음 도끼. crack1 ~ 3 = 다리 얼음에 번지는 금
ICE = ("#dff3fb", "#b5d8e9", "#5f98ba", "#4a7c9c")
FUR = ("#8a6a4c", "#72553b", "#493423", "#372719")
FROSTB = ("#ffffff", "#e6f4fa", "#b4d3e2", "#98bccd")
CYAN = "#7df0ff"


@boss("ymir", 1.4, ("", "crack1", "crack2", "crack3"), px=4)
def ymir(K, B):
    ice = lambda s, **k: block(ICE, s, **k)                        # noqa: E731
    fur = lambda s: grooves(FUR, 2, s)                             # noqa: E731
    white = lambda s: grooves(FROSTB, 2, s)                        # noqa: E731
    gold = lambda s: block(GOLD, s, flat=True)                     # noqa: E731
    cy = lit(CYAN, "#d4fbff")

    def cracked(s):
        """다리 얼음: 상태마다 빛나는 금이 늘어남"""
        base = ice(s)

        def f(q):
            c, g = base(q)
            if q.v and q.side:
                m = np.zeros((q.h, q.w), bool)
                x = (q.w // 2 + s) % max(1, q.w)
                for j in range(q.h):
                    x = min(q.w - 1, max(0, x + (1 if rnd_(s, j, q.face) > 0.66 else -1 if rnd_(s, j, q.face) < 0.33 else 0)))
                    if j < q.h * (0.45 + 0.28 * q.v):
                        m[j, x] = True
                        if q.v >= 2 and j % 3 == 1:
                            m[j, max(0, x - 2):x] = True
                        if q.v >= 3 and j % 3 == 2:
                            m[j, x:x + 3] = True
                c, g = np.where(m[..., None], hx(CYAN), c), np.where(m, 1.0, g)
            return c, g
        return f
    B("body", [-20, 38, -14], [40, 22, 26], fur(1))
    B("body", [-22, 56, -16], [44, 8, 30], block(("#5a4230", "#4a3526", "#2f2117", "#241811"), 2, flat=True))
    B("body", [-6, 55, -18], [12, 10, 4], stamp(gold(3), "Y", {"Y": (CYAN, 1)}))
    B("kiltF", [-10, 32, -18], [20, 26, 4], ice(4, line=False))
    B("kiltB", [-14, 32, 10], [28, 28, 4], fur(5))
    B("chest", [-22, 62, -14], [44, 24, 28], ice(6))
    B("chest", [-30, 84, -18], [60, 26, 34], ice(7))
    B("chest", [-32, 104, -16], [64, 10, 32], fur(8))
    B("chest", [-4, 88, -20], [8, 12, 4], cy)
    B("cape", [-28, 26, 14], [56, 80, 6], fur(9))
    # 머리: 네모난 얼굴 · 낮은 눈썹 · 굽은 뿔 (끝이 빛남) · 세 단 수염
    B("head", [-14, 108, -18], [28, 28, 26], stamp(ice(10, line=False), "YY...YY\n.......\n...L...", {"Y": (CYAN, 1), "L": (ICE[3], 0)}, dy=0))
    B("head", [-16, 126, -21], [32, 8, 31], ice(11, line=False))
    B("head", [-14, 134, -16], [28, 6, 22], white(12))

    def horn(n, X, s):
        B("head", [X(14, 12), 124, -8], [12, 10, 10], block(BONE, 13, flat=True))
        B("head", [X(22, 8), 130, -7], [8, 16, 8], block(BONE, 14, flat=True))
        B("head", [X(23, 6), 146, -6], [6, 8, 6], cy)
    sides(horn)
    B("beard", [-14, 92, -23], [28, 22, 8], white(15))
    B("beard", [-10, 74, -22], [20, 20, 7], white(16))
    B("beard", [-5, 64, -21], [10, 12, 6], white(17))

    def arm(n, X, s):
        B(n + "Arm", [X(18, 28), 92, -14], [28, 24, 28], fur(20))
        B(n + "Arm", [X(28, 8), 114, -6], [8, 12, 8], cy)
        B(n + "Arm", [X(20, 20), 74, -10], [20, 20, 20], ice(21 + s))
        B(n + "Forearm", [X(17, 26), 50, -13], [26, 28, 26], ice(23 + s))
        B(n + "Forearm", [X(16, 28), 66, -14], [28, 6, 28], gold(24))
        B(n + "Hand", [X(20, 20), 34, -11], [20, 17, 22], ice(25, line=False))
    sides(arm)
    # 도끼: 자루 + 쇠테 + 위아래 두 날 (가장자리가 빛남)
    B("axe", [27.5, 40.5, -98], [5, 5, 118], grooves(WOOD, 3, 30))
    for z in (-66, -20, 16):
        B("axe", [26, 39, z], [8, 8, 5], gold(31))
    B("axe", [25, 35, -94], [10, 16, 24], gold(32))
    for up in (1, -1):
        y = (lambda a, h, up=up: 43 + a if up > 0 else 43 - a - h)
        e = {"right": "t" if up > 0 else "b", "left": "t" if up > 0 else "b", "top": "lrtb" if up > 0 else "", "bottom": "" if up > 0 else "lrtb", "front": "t" if up > 0 else "b", "back": "t" if up > 0 else "b"}
        B("axe", [27, y(8, 12), -94], [6, 12, 24], ice(33, line=False))
        B("axe", [27.3, y(18, 16), -100], [5.4, 16, 36], edge(ice(34, line=False), CYAN, e))
        B("axe", [27.6, y(28, 8), -104], [4.8, 8, 44], edge(ice(35, line=False), CYAN, e))

    def leg(n, X, s):
        B(n + "Leg", [X(1, 21), 28, -11], [21, 29, 21], fur(40))
        B(n + "Shin", [X(0, 23), 5, -14], [23, 28, 26], cracked(41 + s))
        B(n + "Shin", [X(3, 17), 24, -17], [17, 12, 6], ice(42, line=False))
        B(n + "Foot", [X(-0.5, 24), 0, -21], [24, 9, 32], block(FUR, 43, line=False))
        B(n + "Foot", [X(2, 19), 0, -25], [19, 6, 5], ice(44, line=False))
    sides(leg)


# ==================================================================== 수르트 — 금 간 흑요석 몸 · 불꽃 왕관과 수염 · 쇠뿔 · 왼손의 큰 건틀릿 · 불의 대검.
#   상태 텍스처: blade = 칼의 빛이 꺼짐 · fist = 건틀릿의 빛이 꺼짐 · both = 둘 다 (부위의 핵이 부서지면)
LAVA = "#ff6a1c"
OBSID = ("#463c40", "#352d31", LAVA, "#211b1e")
IRON = ("#6a6570", "#534f59", "#2f2c34", "#232127")
CLOTH = ("#a33a22", "#862c1a", "#4f170d", "#3b1009")


def flame(top="#ff5a1a", mid="#ff9a26", low="#ffe066"):
    """불꽃 덩어리 (스스로 빛남): 위 = 붉음 → 아래 = 노랑, 끝이 들쭉날쭉"""
    def f(q):
        y = (q.y + 0.5) / q.h + np.where(np.floor(q.x / 2) % 2 == 0, 0.08, -0.08)
        if not q.side:
            return np.broadcast_to(hx(top if q.face == "top" else low), (q.h, q.w, 3)), np.ones((q.h, q.w))
        return np.where((y < 0.34)[..., None], hx(top), np.where((y < 0.7)[..., None], hx(mid), hx(low))), np.ones((q.h, q.w))
    return f


@boss("surtr", 3.2, ("", "blade", "fist", "both"), px=2.5)
def surtr(K, B):
    rock = lambda s, **k: block(OBSID, s, glow_line=True, **k)     # noqa: E731
    dull = lambda s: block(("#463c40", "#352d31", "#241e21", "#211b1e"), s, line=False)   # noqa: E731
    iron = lambda s, **k: block(IRON, s, **k)                      # noqa: E731
    gold = lambda s: block(GOLD, s, flat=True)                     # noqa: E731
    off = (OBSID[0], OBSID[1], "#57302a", OBSID[3])
    arm_on, fist_on = [1, 0, 1, 0], [1, 1, 0, 0]

    def part(on, s, **k):
        """부위 (칼 · 건틀릿): 핵이 부서진 상태에서는 이음줄의 빛이 꺼짐"""
        return block([OBSID if v else off for v in on], s, glow_line=[bool(v) for v in on], **k)

    def hot(on, c="#ffb52e", rim="#ff7a1f"):
        return lit_if(on, c, rim, "#4a2b26", "#3a211e")
    B("body", [-20, 42.5, -15], [40, 22.5, 30], dull(1))
    B("body", [-22.5, 60, -17.5], [45, 10, 35], iron(2, line=False))
    B("body", [-7.5, 57.5, -20], [15, 15, 5], stamp(gold(3), "YY\nYY", {"Y": ("#ffb52e", 1)}))
    B("loin", [-10, 35, -18.5], [20, 27.5, 5], stamp(block(CLOTH, 4, line=False), "GGGGGGGG", {"G": (GOLD[1], 0)}, dy=5))

    def leg(n, X, s):
        B(n + "Tasset", [X(20, 5), 42.5, -12.5], [5, 25, 25], iron(5))
        B(n + "Leg", [X(4, 22.5), 32.5, -10], [22.5, 30, 20], rock(6 + s))
        B(n + "Shin", [X(3, 25), 7.5, -12.5], [25, 27.5, 22.5], iron(8))
        B(n + "Shin", [X(6.5, 17.5), 27.5, -17.5], [17.5, 12.5, 7.5], gold(9))
        B(n + "Foot", [X(1.75, 27.5), 0, -22.5], [27.5, 10, 32.5], dull(10))
        B(n + "Foot", [X(4.25, 22.5), 0, -27.5], [22.5, 6, 5], iron(11, line=False))
    sides(leg)
    B("chest", [-20, 70, -13.75], [40, 20, 27.5], rock(12))
    B("chest", [-30, 87.5, -18.75], [60, 27.5, 37.5], rock(13))
    B("chest", [-10, 71, -19], [20, 20, 6], stamp(gold(14), "..YY..\n.YYYY.\nYYWWYY\nYYWWYY\n.YYYY.\n..YY..", {"Y": ("#ff8a1f", 1), "W": ("#fff0a0", 1)}))
    B("chest", [-12.5, 112.5, -12.5], [25, 5, 25], dull(15))
    sides(lambda n, X, s: [B("chest", [X(7.5, 12.5), 100, 17.5], [12.5, 30, 12.5], iron(16)), B("chest", [X(9.25, 9), 128, 19.25], [9, 5, 9], lit("#ffd24a", LAVA))])
    # 머리: 네모난 투구 얼굴 · 쇠 왕관 테 · 불꽃
    B("head", [-15, 112.5, -17.5], [30, 27.5, 25], stamp(dull(20), "YYY....YYY\n.YY....YY.\n..........\n...KKKK...", {"Y": ("#fff0a0", 1), "K": ("#160f11", 0)}, dx=1))
    B("head", [-17.5, 130, -20], [35, 10, 30], iron(21, line=False))
    B("head", [-17.9, 137.5, -20.4], [35.8, 5, 30.8], gold(22))
    B("jaw", [-11.25, 107.5, -18], [22.5, 7.5, 18], dull(23))
    B("beard", [-12.5, 95, -26], [25, 17.5, 10], flame())
    B("beard", [-6.25, 89, -25], [12.5, 7.5, 8], flame("#ffb52e", "#ffd24a", "#ffe066"))
    B("flames", [-10, 140, -13.75], [20, 17.5, 20], flame())
    B("flames", [-5, 155, -8.75], [10, 17.5, 10], flame("#ff4a14", "#ff7a1f", "#ffab30"))
    sides(lambda n, X, s: B("flameR" if s > 0 else "flameL", [X(5, 10), 140, -11], [10, 22.5, 10], flame()))
    B("mane", [-12.5, 117.5, 6], [25, 27.5, 12.5], flame())

    def horn(n, X, s):
        B(n + "Horn", [X(12.5, 17.5), 125, -10], [17.5, 10, 10], iron(25, line=False))
        B(n + "Horn", [X(26, 9), 128, -9.5], [9, 20, 9], iron(26, line=False))
        B(n + "Horn", [X(26.75, 7.5), 147, -8.75], [7.5, 10, 7.5], lit("#ffb52e", LAVA))
        B(n + "Pauldron", [X(21, 30), 92.5, -17.5], [30, 22.5, 35], iron(27))
        B(n + "Pauldron", [X(20, 32.5), 90, -18.75], [32.5, 5, 37.5], gold(28))
        B(n + "Pauldron", [X(23, 25), 113.75, -13.75], [25, 7.5, 27.5], rock(29))
        B(n + "Pauldron", [X(44, 7.5), 110, -5], [7.5, 17.5, 10], iron(30, line=False))
    sides(horn)
    B("rightArm", [23.5, 77.5, -10], [20, 30, 20], rock(31))
    B("rightForearm", [22.25, 55, -12.5], [22.5, 27.5, 25], iron(32))
    B("rightHand", [23.5, 43.75, -10], [20, 15, 20], dull(33))
    B("leftArm", [-43.5, 77.5, -10], [20, 30, 20], rock(34))
    B("leftForearm", [-50, 52.5, -15], [32.5, 32.5, 30], part(fist_on, 35))
    for y in (52, 78):
        B("leftForearm", [-51.25, y, -16.25], [35, 6, 32.5], gold(36))
    for y, z in ((70, -5), (58, -5)):
        B("leftForearm", [-60, y, z], [10, 7.5, 10], iron(37, line=False))
    B("leftHand", [-50, 32.5, -15], [30, 21, 30], part(fist_on, 38))
    for i in range(3):
        B("leftHand", [-48.75 + i * 10, 30, -17.5], [7.5, 10, 7.5], hot(fist_on))
    # 불의 대검
    B("sword", [31, 49, -7.5], [5, 5, 32.5], dull(40))
    B("sword", [28.5, 46.5, 24], [10, 10, 7.5], gold(41))
    B("sword", [27.25, 29, -15], [12.5, 45, 7.5], iron(42, line=False))
    B("sword", [26, 46.5, -17.5], [15, 10, 10], hot(arm_on, "#fff0a0", "#ff8a1f"))
    glow_edges = {"right": "tb", "left": "tb", "top": "lrtb", "bottom": "lrtb", "front": "lrtb"}
    for i, (z, L, h) in enumerate(((-57.5, 42.5, 25), (-92.5, 36, 20), (-117.5, 26, 15), (-132.5, 16, 7.5))):
        B("sword", [31 - 0.15 * i, 51.5 - h / 2, z], [5 + 0.3 * i, h, L], edge(part(arm_on, 43 + i), ["#ffb52e", "#4a2b26", "#ffb52e", "#4a2b26"], glow_edges, glow=arm_on))
    for y, z in ((62.5, -47.5), (32.5, -66), (59, -84)):
        B("sword", [31.25, y, z], [4.5, 7.5, 10], hot(arm_on, "#ff8a1f", "#ff5a1a"))


def lit_if(on, c, rim, off, off_rim):
    """켜진 상태에서만 빛나는 색"""
    def f(q):
        a, b = (c, rim) if on[q.v] else (off, off_rim)
        return np.where(((q.edge == 0) & (q.w > 2) & (q.h > 2))[..., None], hx(b), hx(a)), np.full((q.h, q.w), float(on[q.v]))
    return f


# ==================================================================== 공허의 기사 — 검푸른 갑옷 덩어리 · 금 테 · 투구의 보랏빛 눈 · 오른어깨에서 자라는 공허 결정 · 얇은 흰 칼. rage = 이음줄이 모두 빛남
ARMOR = ("#56618a", "#454f73", "#252c45", "#1c2236")
VGLOW = "#a869ff"


@boss("void_knight", 1.6, ("", "rage"), px=2)
def void_knight(K, B):
    ar = lambda s, **k: block([ARMOR, (ARMOR[0], ARMOR[1], VGLOW, ARMOR[3])], s, glow_line=[False, True], **k)   # noqa: E731
    dk = lambda s: block(("#2b3046", "#222738", "#151826", "#10131e"), s, line=False)   # noqa: E731
    gold = lambda s: block(GOLD, s, flat=True)                     # noqa: E731
    cloth = lambda s: block(("#5a3a8c", "#492e74", "#2b1949", "#211338"), s)   # noqa: E731
    cr = lit(VGLOW, "#d9b8ff")
    B("body", [-9, 42, -8], [18, 12, 16], dk(1))
    B("body", [-10, 50, -9], [20, 5, 18], gold(2))
    B("tabard", [-5, 24, -10.5], [10, 27, 2.5], stamp(cloth(3), "G...G\nG...G\nG.Y.G\nGYYYG\nG.Y.G\nG...G\nG...G\nGGGGG", {"G": (GOLD[1], 0), "Y": (VGLOW, 1)}, dy=2))

    def leg(n, X, s):
        B(n + "Tasset", [X(8.5, 4), 37, -7.5], [4, 15, 14], ar(4, line=False))
        B(n + "Leg", [X(1, 10), 27, -5.5], [10, 21, 11], dk(5))
        B(n + "Shin", [X(0.5, 11), 6, -6.5], [11, 22, 13], ar(6))
        B(n + "Shin", [X(1.5, 9), 25, -10], [9, 8, 5], gold(7))
        B(n + "Foot", [X(0, 12), 0, -11], [12, 7, 19], ar(8, line=False))
        B(n + "Foot", [X(1.5, 9), 0, -15], [9, 4, 4], gold(9))
    sides(leg)
    B("chest", [-10, 54, -7], [20, 10, 14], dk(10))
    B("chest", [-15, 62, -10], [30, 19, 20], ar(11))
    B("chest", [-12, 66, -12], [24, 4, 3], gold(12))
    B("chest", [-4, 66, -13.5], [8, 10, 4], stamp(gold(13), ".YY.\nYWWY\nYWWY\n.YY.", {"Y": (VGLOW, 1), "W": ("#f0e2ff", 1)}))
    B("chest", [-9, 79, -8], [18, 4, 15], gold(14))
    # 투구: 네모 · 앞의 T 자 눈구멍이 빛남 · 금 볏
    B("head", [-8, 81, -9.5], [16, 17, 17], stamp(ar(15, line=False), "GGGGGGGG\n........\nKYYKKYYK\nKKKKKKKK\n...KK...\n...KK...\n...KK...", {"G": (GOLD[1], 0), "K": ("#0c0e18", 0), "Y": ("#d9a6ff", 1)}, dy=0))
    B("head", [-1.5, 92, -11], [3, 9, 20], gold(16))

    def side(n, X, s):
        B(n + "Horn", [X(4, 6), 88, -1], [6, 12, 6], dk(17))
        B(n + "Horn", [X(4.5, 5), 99, 2], [5, 11, 5], dk(18))
        B(n + "Horn", [X(5, 4), 109, 5], [4, 8, 4], cr)
        B(n + "Pauldron", [X(9, 19), 67.3, -10.7], [19, 15, 21.4], ar(20 + s))
        B(n + "Pauldron", [X(8, 21), 65, -11.6], [21, 4, 23.2], gold(21))
        B(n + "Arm", [X(11, 11), 57, -5.5], [11, 16, 11], dk(22))
        B(n + "Forearm", [X(9.5, 14), 43, -7], [14, 17, 14], ar(23 + s))
        B(n + "Forearm", [X(9, 15), 56, -7.5], [15, 3, 15], gold(24))
        B(n + "Hand", [X(11, 10), 35, -6], [10, 10, 11], dk(25))
        B(n + "Cape", [X(0.2, 14.5), 46, 8], [14.5, 32, 3], cloth(26))
        B(n + "Cape2", [X(0, 15.5), 14 if s > 0 else 20, 8.2], [15.5, 33 if s > 0 else 27, 3], cloth(27))
    sides(side)
    for o, sz in (([12, 81, -5], [7, 14, 7]), ([20, 79, 0], [6, 10, 6]), ([24, 72, -6], [6, 7, 6])):
        B("rightPauldron", o, sz, cr)
    B("leftPauldron", [-23, 81, -4], [6, 9, 6], ar(28, line=False))
    for o, sz in (([24.5, 50, -3], [4, 9, 4]), ([8, 47, -10], [4, 7, 4])):
        B("shards", o, sz, cr)
    # 칼: 금 코등이 · 흰 날 (가장자리가 보랏빛)
    B("sword", [14.5, 39, -5], [3, 3, 19], dk(30))
    B("sword", [13.5, 38, 13], [5, 5, 4], gold(31))
    B("sword", [13, 29.5, -9], [6, 22, 5], gold(32))
    steel = block(("#f2f4ff", "#dfe3f8", "#9aa3c8", "#838cb2"), 33, line=False)
    core = lambda q: (lambda c, g, m: (np.where(m[..., None], hx("#f6f0ff"), c), np.where(m, 1.0, g)))(*steel(q), (q.y == q.h // 2 - (q.h > 4)) & (q.face in ("right", "left")))   # noqa: E731
    ge = {"right": "b", "left": "b", "bottom": "lrtb"}
    for i, (z, L, h) in enumerate(((-30, 22, 12), (-48, 19, 10), (-60, 13, 6))):
        B("sword", [14.5 - 0.1 * i, 40.5 - h / 2, z], [3 + 0.2 * i, h, L], edge(core, VGLOW, ge))


# ==================================================================== 로키 — 연미복의 마술사. 반은 흰 가면 · 반은 공허가 드러난 얼굴, 금관 조각과 떠 있는 분홍 결정, 오른팔 = 공허의 갈고리, 왼손의 뱀 지팡이
TAIL = ("#4a3563", "#3a294f", "#21162f", "#191024")
MAG = ("#d23c94", "#ae2c78", "#6d1849", "#531137")
PINK = "#ff74c8"
VARM = ("#2c2038", "#21172b", PINK, "#150e1d")
MASKW = ("#fffaf2", "#efe6da", "#c9bba9", "#a99a88")


def LOKI(K, B):
    coat = lambda s, **k: block(TAIL, s, **k)                      # noqa: E731
    mag = lambda s: block(MAG, s, line=False)                      # noqa: E731
    void = lambda s, **k: block(VARM, s, glow_line=True, **k)      # noqa: E731
    vd = lambda s: block(("#2c2038", "#21172b", "#150e1d", "#110b18"), s, line=False)   # noqa: E731
    gold = lambda s: block(GOLD, s, flat=True)                     # noqa: E731
    cr = lit(PINK, "#ffd0ee")
    B("body", [-9, 60, -7], [18, 12, 14], coat(1, line=False))
    B("body", [-9.5, 69, -7.5], [19, 4, 15], gold(2))
    sides(lambda n, X, s: B(n + "Tail", [X(0.5, 11), 30, 5], [11, 41, 4], split(coat(3), mag(3), 3)))
    # 몸: 조끼 (금 단추) · 넓은 어깨의 연미복 · 높이 선 깃
    B("chest", [-10, 70, -8], [20, 18, 16], stamp(mag(4), "..GG..\n......\n..GG..\n......\n..GG..", {"G": (GOLD[0], 0)}))
    B("chest", [-16, 84, -9], [32, 18, 18], coat(5))
    sides(lambda n, X, s: B("chest", [X(4, 8), 72, -10], [8, 30, 4], coat(6, line=False)))
    B("chest", [-4, 90, -11], [8, 12, 4], stamp(block(MASKW, 7, line=False), "Y", {"Y": (PINK, 1)}, dy=1))
    B("chest", [-15, 98, 3], [30, 18, 5], pick(lambda q: (coat(8, line=False) if q.face == "back" else mag(8))(q)))
    B("cape", [-22, 62, 9.5], [30, 37, 3], coat(9))
    B("capeLow", [-25, 22, 10.5], [32, 45, 3], split(coat(10), mag(10), 3))
    # 머리: 오른쪽 맨얼굴 · 왼쪽은 공허 (가면이 그 위를 덮음)
    face = ("HHHHHVVVVV\nHHHHHVVVVV\nFFFFFVVVVV\nKKFFFVVPPV\nFPPKFVPPVV\nFFPFFVVVVV\nFFFFFVVVVV\nFTKTKVPVPV\nFFTKTVVPVP\nFFFFFVVVVV")
    B("head", [-10, 104, -10], [20, 22, 20], stamp(coat(11, line=False), face, {"F": ("#a99bb5", 0), "V": ("#170f20", 0), "P": (PINK, 1), "K": ("#1a1122", 0), "T": ("#fff4fa", 0), "H": (TAIL[2], 0)}, dy=0))
    B("head", [-11, 124, -11.5], [22, 7, 23], coat(12, line=False))
    B("head", [8, 108, -10.5], [4, 18, 12], coat(13, line=False))
    for o, sz in (([-11.5, 129, -12], [14, 4, 14]), ([-11.5, 133, -12], [4, 9, 4]), ([-5, 133, -12.5], [4, 12, 4]), ([-11.5, 133, -2], [4, 9, 4])):
        B("head", o, sz, gold(14))
    wm = {"K": ("#2a1a30", 0), "P": (PINK, 1), "G": (GOLD[1], 0), "C": (MASKW[2], 0)}
    B("mask", [-11, 115, -12.5], [11, 11, 3], stamp(block(MASKW, 15, line=False), "GGGGG.\nKKC...\nCKPPK.\n.CKKK.\n......", wm))
    B("maskLow", [-11, 104, -12.5], [11, 11, 3], stamp(block(MASKW, 16, line=False), "....C.\nC....K\nKKKKKK\n.K.K.K\n..C...", wm))
    B("jaw", [-6, 100, -9], [12, 5, 14], vd(17))
    B("hairBack", [-10, 98, 7], [20, 28, 5], coat(18))
    for o, sz in (([5, 128, -8], [5, 9, 5]), ([10, 124, -2], [4, 8, 4]), ([5, 131, 1], [4, 7, 4])):
        B("shards", o, sz, cr)
    # 오른팔 (공허): 결정이 돋은 어깨 · 빛나는 금 · 긴 손톱
    B("rightArm", [7, 68, -8], [16, 30, 16], void(20))
    B("rightArm", [9, 96, -7], [15, 7, 14], vd(21))
    for o, sz in (([13, 102, -5], [6, 10, 6]), ([20, 98, 0], [6, 9, 6])):
        B("rightArm", o, sz, cr)
    B("rightForearm", [7, 44, -8], [16, 27, 16], void(22))
    B("rightHand", [8, 34, -7], [13, 12, 14], vd(23))
    for i, z in enumerate((-3.7, -1.2, 1.2, 3.6)):
        B(f"rightF{i + 1}", [12.3, 13 + abs(i - 1.5), z * 1.5 - 1.5], [4, 23, 3], edge(vd(24), PINK, {"front": "b", "back": "b", "right": "b", "left": "b", "bottom": "lrtb"}))
    B("rightThumb", [10, 23, -8], [4, 17, 4], edge(vd(25), PINK, {"front": "b", "back": "b", "right": "b", "left": "b", "bottom": "lrtb"}))
    for i in range(1, 7):
        B(f"snakeN{i}", [9, 41, -15], [11, 11, 15], void(26 + i, line=i % 2 == 0))
    se = stamp(stamp(void(33, line=False), "..PP.", {"P": (PINK, 1)}, face="right", dx=1, dy=-1), ".PP..", {"P": (PINK, 1)}, face="left", dx=-1, dy=-1)
    B("snake", [4, 42, -24], [22, 13, 26], se)
    B("snake", [6, 54, -8], [18, 5, 16], vd(34))
    sides(lambda n, X, s: B("snake", [14.6 + s * 6 - 1.5, 36, -23], [3, 7, 3], block(MASKW, 35, flat=True)))
    B("snakeJaw", [6, 36, -23], [18, 6, 22], mag(36))
    # 왼팔 · 뱀 지팡이
    B("leftArm", [-20, 71, -6.5], [13, 27, 13], coat(40))
    B("leftForearm", [-20, 50, -6.5], [13, 23, 13], coat(41))
    B("leftForearm", [-21, 49, -7.5], [15, 5, 15], mag(42))
    B("leftHand", [-19, 42, -6], [11, 10, 11], vd(43))
    B("staff", [-15.5, 8, -3], [3.5, 100, 3.5], vd(44))
    for y in (8, 62, 98):
        B("staff", [-16.5, y, -4], [5.5, 4, 5.5], gold(45))
    B("staff", [-18.5, 106, -6], [9.5, 4, 9.5], gold(46))
    B("staff", [-17.5, 110, -5], [7.5, 11, 7.5], cr)
    for i, (x, y, z) in enumerate(((-18, 70, -5), (-12.5, 78, -5), (-18, 86, -3), (-14, 92, -7))):
        B("staff", [x, y, z], [5, 7, 7], void(47 + i, line=False))
    for i in range(1, 5):
        B(f"staffNeck{i}", [-16.3, 107, -11.3], [5, 5, 8.5], vd(51))
    B("staffSnake", [-17, 106.5, -10], [6.5, 6, 9], stamp(void(52, line=False), "P", {"P": (PINK, 1)}, face=("left", "right")))
    B("staffJaw", [-16.3, 105, -9.5], [5, 2.5, 8], mag(53))

    def leg(n, X, s):
        B(n + "Leg", [X(0.7, 9), 41, -5], [9, 28, 10], coat(54, line=False))
        B(n + "Shin", [X(1, 8.5), 15, -4.5], [8.5, 29, 9], coat(55, line=False))
        B(n + "Foot", [X(0.5, 9.5), 10, -11], [9.5, 8, 15], vd(56))
        B(n + "Foot", [X(2, 6.5), 10, -14], [6.5, 4, 4], gold(57))
    sides(leg)
    for x, y, z in ((20, 40, -12), (-22, 55, -14), (23, 80, 10), (-21, 90, 12), (2, 96, -23)):
        B("orbit", [x - 2, y - 3, z - 2], [4, 7, 4], cr)
    for x, z, w, d in ((-3, -32, 5, 30), (-28, -3, 26, 4), (4, 0, 28, 5), (-2, 4, 4, 22), (-8, -8, 16, 16)):
        B("rift", [x, 0.1, z], [w, 0.5, d], lit(PINK, "#c2338c") if w != 16 else lit("#1b0f24", "#6d1849"))


@boss("loki", 3.2, px=2)
def loki(K, B):
    LOKI(K, B)


def rnd_(s, j, face):
    v = math.sin(s * 12.9898 + j * 78.233 + len(face) * 37.719 + ord(face[0]) * 4.581) * 43758.5453
    return v - math.floor(v)


# ==================================================================== 딸린 소품 (tools/pc_bosses.py PROPS 의 art · 웜 유충은 tools/larva_art.py 가 들판 몬스터로도 옮김)
@boss("loki_mirror", 3.2, px=2)
def loki_mirror(K, B):
    LOKI(K, B)
    K.mirror()


@boss("great_pumpkin", 2.0, px=2.5)
def great_pumpkin(K, B):
    face = {"Y": (FIRE_EYE, 1), "o": (PUMP[3], 0)}
    B("pumpkin", [-15, 2.5, -12.5], [30, 22.5, 25], grooves(PUMP, 4, 3))
    B("pumpkin", [-12.5, 0, -15], [25, 27.5, 30], stamp(grooves(PUMP, 3, 1), PUMPKIN_FACE, face, dy=0))
    B("pumpkin", [-5, 27, -5], [10, 2.5, 10], block(("#7fa35a", "#668947", "#3f5a2b", "#30451f"), 2, flat=True))
    B("pumpkin", [-2.5, 29, -2.5], [5, 6, 5], grooves(WOOD, 2, 3))


@boss("kraken_tentacle", 0.6, px=5)
def kraken_tentacle(K, B):
    z = [K.B[f"seg{k}"]["pivot"][2] for k in range(1, 13)] + [-177]
    for k, w in {1: 27.5, 3: 25, 5: 20, 7: 15, 9: 10, 10: 8.5, 11: 7.5}.items():
        z1 = z[9] if k == 9 else z[10] if k == 10 else max(z[k + 1] if k + 1 < 12 else -178, -178)
        h = max(7.5, w * 0.8)
        B(f"seg{k}", [-w / 2, -h / 2, z1 - 2], [w, h, z[k - 1] - z1 + 4], split(block(SEA, 40 + k, line=w > 12), block(SUCK, 50 + k, line=False), 1))
    for k in (1, 3):
        w = (27.5, 25)[k // 2]
        B(f"seg{k}", [-w / 2 + 2.5, w * 0.4 - 2.5, z[k + 1] + 5], [w - 5, 7.5, 22.5], block(ABYSS, 60, line=False) if k == 3 else block(CORAL, 61, flat=True))


def serpent_bits(husk=False):
    """요르문간드의 몸 재질 (허물이면 빛바랜 색): (몸 · 등판 · 지느러미)"""
    if husk:
        pale, belly = ("#d3e6d8", "#b9d1c2", "#8aa89a", "#73907f"), ("#efe8cf", "#dcd3b4", "#b3a882", "#968c69")
        return (lambda s: split(block(pale, s), block(belly, s, line=False), 2)), (lambda s: block(("#a9c4b5", "#93b0a0", "#6d8b7b", "#5b7768"), s, line=False)), block(("#e6f5ec", "#d2e8db", "#a7c6b6", "#93b2a2"), 9, flat=True)
    return (lambda s: split(block(TEAL, s), block(BELLY, s, line=False), 2)), (lambda s: block(("#17595c", "#114a4d", "#0a3134", "#072528"), s, line=False)), lit(FIN[1], FIN[0])


@boss("jorm_ring", 1.0, px=4)
def jorm_ring(K, B):
    skin, deep, fin = serpent_bits()
    for k in range(36):
        B(f"s{k}", [-31, 0, -356], [62, 28, 24], skin(k % 7))
        if k % 2:
            B(f"s{k}", [-8, 25, -347], [16, 12, 6], fin)
        else:
            B(f"s{k}", [-20, 22, -358], [40, 8, 28], deep(k % 5))


@boss("jorm_skin", 0.7, px=6)
def jorm_skin(K, B):
    skin, deep, fin = serpent_bits(True)
    z = [K.B[f"k{k}"]["pivot"][2] for k in range(1, 8)] + [69]
    for k in range(1, 8):
        w = 30 - 1.4 * (k - 1)
        B(f"k{k}", [-w / 2, 0, z[k - 1] - 2], [w, w * 0.94, z[k] - z[k - 1] + 3], skin(10 + k))
        if k % 2:
            B(f"k{k}", [-3, w * 0.94 - 3, z[k - 1] + 3], [6, 12, 14], fin)
        else:
            B(f"k{k}", [-w / 2 - 1.5, w * 0.94 - 6, z[k - 1] + 3], [w + 3, 9, 13], deep(k))


@boss("surtr_core", 1.0, ("", "fist", "crown"), px=2.5)
def surtr_core(K, B):
    hotc = lit(["#ffb52e", "#ff5a3c", "#ffe066"], ["#fff0a0", "#ffb09a", "#ffffff"])
    B("core", [-7.5, 16.5, -7.5], [15, 15, 15], hotc, r=[0, 45, 0], p=[0, 24, 0])
    B("core", [-5, 11.5, -5], [10, 25, 10], hotc)
    for x, z in ((-10, -2.5), (5, -2.5), (-2.5, -10), (-2.5, 5)):
        B("core", [x, 14, z], [5, 20, 5], block(IRON, 1, flat=True))
    for y in (9, 34):
        B("core", [-7.5, y, -7.5], [15, 5, 15], block(GOLD, 2, flat=True))


@boss("worm_larva", 1.2, px=2)
def worm_larva(K, B):
    shell = lambda s: block(SHELL, s, line=False)                  # noqa: E731
    flesh = lambda s: block(FLESH, s, line=False)                  # noqa: E731
    horn = lambda s: block(("#5b4632", "#4a3828", "#33261a", "#271c13"), s, flat=True)   # noqa: E731
    B("base", [-4, 0, 0], [8, 4, 14], flesh(1))
    B("base", [-3, 0, 13], [6, 3, 5], horn(2))
    B("seg1", [-8, 3, -8], [16, 5, 16], shell(3))
    B("seg2", [-5, 7, -5], [10, 7, 10], flesh(4))
    B("seg3", [-7, 12.5, -7], [14, 6, 14], shell(5))
    B("head", [-6, 18, -6], [12, 11, 12], stamp(shell(6), "Y....Y\n......", {"Y": ("#ffb13d", 1)}, dy=-1))
    B("head", [-4, 18.5, -7], [8, 7, 2], lit("#ff9a3c", "#c2451f"))
    for n, o, sz in (("jawTop", [-3, 22.5, -11], [6, 3, 6]), ("jawBottom", [-3, 16.5, -11], [6, 3, 6]), ("jawRight", [3.5, 18, -11], [3, 6, 6]), ("jawLeft", [-6.5, 18, -11], [3, 6, 6])):
        B(n, o, sz, horn(7))


def main():
    args = sys.argv[1:]
    out = None
    if "--preview" in args:
        i = args.index("--preview")
        out = args[i + 1]
        args = args[:i]
    for k in args or list(BOSSES):
        K = BOSSES[k]()
        n = len(K.cubes)
        if n > 100:
            print(f"!! {k}: 상자 {n} 개 (100 넘음)")
        if out:
            for v in range(len(K.variants)):
                K.preview(out, "new_" + k + (f"_{K.variants[v]}" if v else ""), v)
            print(k, "상자", n)
        else:
            K.export(os.path.join(ROOT, "tools", "boss_art"))


if __name__ == "__main__":
    main()
