#!/usr/bin/env python3
"""얼음 무기 (일반 · 30렙) — 컨셉 무기 새 디자인 22번 (2026-12-30).

디자인 — 「녹지 않는 얼음」: 눈꽃성 섬에서 떠 온 맑은 얼음 덩이. 속에는 겨울 것들 (붉은 열매 가지 · 동백꽃 · 물고기) 이 언 채로 비쳐 보이고, 위에는 눈이 소복이 쌓였다.
  · 매끈하게 깎은 물빛 얼음 · 속에 언 붉은 것 · 소복한 눈. 서리 (검은 쇠 + 거친 얼음 기둥) · 눈꽃 (흰 결정 + 사파이어) 과 갈리게 붉은 열매로
방식 · 규칙은 weapon_c_abyss.py 와 같음 (일반이라 면을 더 적게 — 언 것은 얼음과 같은 두께로 칠해서 면이 늘지 않음).

  python3 tools/weapon_c_ice.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, _hx, _steps, design, grad, lv, metal, sg_pts, zs  # noqa: E402

ICE = grad("jice", 12, "#0a5ca8", "#1692dc", "#3cc4f8", "#86e8ff", "#ccfaff", emit=4)
RIM = grad("jrim", 7, "#9cf0ff", "#ccf9ff", "#f4ffff", emit=9, edge=False)
SNOW = grad("jsnow", 6, "#b4dcf8", "#dcf2ff", "#ffffff", emit=4)
BERRY = grad("jberry", 8, "#8c0818", "#d41c2c", "#ff4c48", "#ffb0a4", emit=4)
TWIG = metal("jtwig", "#1c0c0a", "#38201a", "#5a3a2e", "#805a48", "#a88470")
HIDE = metal("jhide", "#0a1430", "#142450", "#223a78", "#3a5ca8", "#6488d4")
CORD = grad("jcord", 10, "#b4dcf8", "#ffffff", emit=2)
LEAF = grad("jleaf", 6, "#0c5430", "#1c8a4c", "#4ccc7c", emit=2)
FISH = grad("jfish", 8, "#d83c08", "#ff7a14", "#ffb848", "#fff0c0", emit=4)
STAR = grad("jstar", 4, "#ffc030", "#ffe88c", "#fffbe0", emit=10, edge=False)
LOOK = C.Look(HIDE, ICE, RIM, BERRY, HIDE, CORD, 6, n_plate=12)


def ice(v, cells, g, t=1.0, edge=None, lo=3, hi=9, sheen=0.55, x0=None):
    """맑은 얼음: 비스듬한 밝은 띠가 지나가고, 가장자리 한 칸은 하얗게 깎였다"""
    for (y, z), k in sorted(K.edge_dist(cells).items()):
        q = g(y, z)
        s = (y * sheen + z) % 17
        a = lv(q, lo, hi) + (3 if s < 2.2 else 1 if s < 4 else 0)
        if k == 0 and (edge is None or edge(y, z)):
            m, a, th = RIM, lv(q, 1, 6), t - 0.5
        elif k == 1:
            m, a, th = ICE, min(11, a + 2), t
        else:
            m, a, th = ICE, max(0, min(11, a)), t
        if x0 is None:
            v.put(y, z, max(0.25, th), m, a)
        else:
            v.put(y, z, 0, m, a, x0=x0, x1=x0 + th)


def berries(v, pts, every=0.16, r=1, start=0.06):
    """언 가지: 검은 가지를 따라 붉은 열매 두세 알씩 (얼음과 같은 두께로 칠함)"""
    for a, b in zip(pts[:-1], pts[1:]):
        for y, z in K.line_cells((int(round(a[0])), int(round(a[1]))), (int(round(b[0])), int(round(b[1])))):
            v.paint(y, z, TWIG, 0)
    g, sg = start, 1
    while g < 0.97:
        y, z, a = C.along(pts, g, side=2.6 * sg)
        y, z = int(round(y)), int(round(z))
        for dy in (0, 1):
            for dz in (0, 1):
                v.paint(y + dy, z + dz, BERRY, 6 if (dy, dz) == (1, 0) else 4)
        for i in (1,):
            m = C.along(pts, g, side=1.2 * sg)
            v.paint(int(round(m[0])), int(round(m[1])), TWIG, 0)
        g += every
        sg = -sg


def snow(v, cells, t, salt=0, drip=2):
    """쌓인 눈: cells 의 윗선에서 1 ~ 3 칸 흘러내림"""
    top = {}
    for y, z in cells:
        top[z] = max(top.get(z, -999), y)
    for z, y in top.items():
        n = (1, 2, 1, 3, 2, 1, 2, 3)[(z + salt + 40) % 8] * drip // 2
        for q in range(-1, n):
            v.put(y - q, z, t, SNOW, 5 if q < 1 else 3)


def holly(v, y, z, t, n=1.0):
    """잎 둘과 붉은 열매 셋"""
    for sg in (1, -1):
        for (yy, zz), (g, u) in K.band([(y, z + 1 * sg), (y + 3 * n, z + 5 * n * sg), (y + 3 * n, z + 9 * n * sg)], [1.0, 2.2, 0.5]).items():
            v.put(yy, zz, t, LEAF, lv(g, 1, 5) - (1 if u * sg > 0 else 0))
    for dy, dz in ((-1, -2), (-1, 1), (2, -1)):
        v.rect(y + dy, y + dy + 2, z + dz, z + dz + 2, t + 0.5, BERRY, 5)
        v.put(y + dy + 1, z + dz, t + 0.5, BERRY, 7)


def sword():
    """검 — 얼음 큰칼. 날 속에 붉은 열매 가지가 언 채로 비친다"""
    d = design("sword", "얼음 검")
    v = d.vox
    cells = C.poly_cells([(9, -6.4), (13, -8.4), (50, -8.0), (66, 0.6), (52, 7.4), (13, 8.4), (9, 6.4)])
    ice(v, cells, lambda y, z: (y - 9) / 56.0, t=1.25, edge=lambda y, z: y > 10)
    berries(v, [(11, 0), (24, 1.6), (38, -1.4), (54, 0.6)], 0.15)
    guard = C.poly_cells([(3, -13), (8, -13), (9, -6), (9, 6), (8, 13), (3, 13)])
    for y, z in guard:
        v.put(y, z, 1.625, ICE, lv((y - 3) / 6.0, 2, 7))
    snow(v, guard, 1.875, 1)
    C.hilt(v, LOOK)
    return d


def dagger():
    """단검 — 얼음 발톱"""
    d = design("dagger", "얼음 단검")
    v = d.vox
    pts = [(5.0, 0.0), (10.0, 1.0), (15.0, -0.2), (19.0, -3.8), (21.8, -8.6), (22.2, -14.0)]
    cells = K.band(pts, [3.2, 4.2, 3.8, 2.8, 1.7, 0.4])
    C.bent(v, cells, 1, ICE, RIM, t=1.0, light=(6, 11), dark=(2, 8), split=0.0)
    berries(v, [(7, 0.6), (13, 0.8), (18, -2.6)], 0.4, start=0.2)
    v.rect(2, 6, -5, 5, 1.25, ICE, 4)
    snow(v, [(y, z) for y in range(2, 6) for z in range(-5, 5)], 1.5, 2, 1)
    K.grip(v, -3, 2, HIDE, CORD, HIDE, 0.625, 3, 6)
    v.rect(-6, -3, -2, 2, 0.875, ICE, 7)
    return d


def axe():
    """도끼 — 언 연못에서 떠낸 얼음판. 속에 붉은 열매 덤불이 얼어 있다"""
    d = design("axe", "얼음 도끼")
    v = d.vox
    C.pole(v, LOOK, "axe")
    head = C.poly_cells([(32, -1), (36, -8), (46, -17), (41, -23), (32, -26.6), (15, -26.6), (6, -23), (1, -17), (11, -8), (15, -1)])
    ice(v, head, lambda y, z: -z / 26.0, t=1.25, edge=lambda y, z: z < -14 or y > 34 or y < 13)
    for a, b, c in (((24, -3), (27, -12), (34, -21)), ((23, -3), (22, -13), (24, -22)), ((22, -3), (17, -11), (12, -20))):  # 세 갈래로 벌어진 언 가지
        berries(v, [a, b, c], 0.27, start=0.3)
    v.rect(15, 32, -3, 3, 1.75, HIDE)
    v.rect(16, 31, 3, 9, 1.75, ICE, 5)
    snow(v, [(y, z) for y in range(16, 32) for z in range(-3, 9)], 2.0, 3)
    snow(v, [c for c in head if c[1] > -17], 1.5, 5)
    return d


def lance():
    """창 — 큰 고드름. 목에 붉은 열매 다발"""
    d = design("lance", "얼음 창")
    v = d.vox
    C.pole(v, LOOK, "lance")
    ice(v, C.poly_cells([(27, -4), (34, -8), (68, 0), (34, 8), (27, 4)]), lambda y, z: (y - 27) / 40.0, t=1.5, edge=lambda y, z: y > 30)
    berries(v, [(32, 0), (42, 1.0), (54, -0.4)], 0.24)
    for sg in (1, -1):
        for z, n in ((9, 13), (5, 9)):
            C.spike(v, 25, z * sg, 8 * sg, n, 4.0, ICE, RIM, t=1.0, light=(6, 11), dark=(3, 8), over=False)
    v.rect(20, 26, -10, 10, 1.5, ICE, 4)
    snow(v, [(y, z) for y in range(20, 26) for z in range(-10, 10)], 1.75, 4)
    v.rect(16, 20, -3, 3, 1.75, HIDE)
    holly(v, 21, 0, 2.0, 0.8)
    return d


def scythe():
    """낫 — 등에 눈이 쌓인 얼음 초승달"""
    d = design("scythe", "얼음 낫")
    v = d.vox
    C.pole(v, LOOK, "scythe")
    pts = [(38.0, -1.0), (41.4, -11.0), (39.0, -21.0), (31.6, -29.8), (21.0, -35.6), (9.0, -38.0)]
    cells = K.band(pts, [5.4, 6.4, 6.0, 4.8, 3.0, 0.5])
    C.bent(v, cells, 1, ICE, RIM, t=1.125, light=(6, 11), dark=(3, 8), split=0.0)
    berries(v, [C.along(pts, g)[:2] for g in (0.06, 0.2, 0.36, 0.52, 0.66)], 0.17)
    back = [c for c, (g, u) in cells.items() if u < -0.5 and g < 0.62]
    snow(v, back, 1.375, 2, 3)
    v.rect(31, 44, -4, 4, 1.75, HIDE)
    for a, n in ((58, 13), (88, 15), (118, 12)):
        C.spike(v, 37, 3, a, n, 5.0, ICE, RIM, t=1.0, light=(6, 11), dark=(3, 8), over=False)
    snow(v, [(y, z) for y in range(31, 44) for z in range(-4, 5)], 2.0, 6)
    return d


def hammer():
    """망치 — 얼음 덩이. 헤엄치던 물고기가 그대로 얼어 있다"""
    d = design("hammer", "얼음 망치")
    v = d.vox
    C.pole(v, LOOK, "hammer")
    for y in range(9, 28):
        for z in range(-14, 14):
            k = min(y - 9, 27 - y, z + 14, 13 - z)
            s = (y * 0.55 + z) % 17
            a = lv((y - 9) / 18.0, 3, 8) + (3 if s < 2.2 else 1 if s < 4 else 0)
            v.put(y, z, 6.0 - (0.75 if k == 0 else 0), RIM if k == 0 else ICE, lv((y - 9) / 18.0, 1, 6) if k == 0 else min(11, a + (2 if k == 1 else 0)))
    fish = C.poly_cells([(18.5, -11), (22.4, -7), (23.6, -1), (21.4, 4), (19.4, 6.4), (23.6, 11), (18.4, 9.4), (13.4, 11), (17.4, 6.4), (15.0, 4), (13.4, -1), (14.6, -7)])
    for y, z in fish:  # 언 물고기
        u = (y + 0.5 - 18.5) / 5.0
        stripe = z in (-4, -3, 1, 2)
        v.paint(y, z, FISH, 7 if stripe else max(0, min(6, 3 + int(round(1.6 * u)) + (1 if z > 6 else 0))))
    v.paint(20, -8, TWIG, 0)
    v.paint(19, -8, TWIG, 0)
    v.paint(20, -9, SNOW, 5)
    snow(v, [(y, z) for y in range(9, 28) for z in range(-14, 14)], 6.25, 1, 4)
    v.rect(28, 30, -8, 9, 4.0, SNOW, 5)
    v.rect(30, 31, -4, 5, 2.5, SNOW, 5)
    for z, n in ((-12, 5), (-8, 3), (-4, 6), (4, 4), (9, 6), (12, 3)):  # 고드름
        for q in range(n):
            w = 2 if q < n * 0.5 else 1
            v.rect(8 - q, 9 - q, z - 1, z - 1 + w, 1.0 if w == 2 else 0.5, RIM, 3 + q // 2)
    v.rect(5, 9, -2, 2, 1.75, HIDE)
    return d


def shield():
    """방패 — 얼음 창. 겨울 동백 한 송이가 활짝 핀 채 얼었다"""
    d = design("shield", "얼음 방패")
    v = d.vox
    cells = C.poly_cells([(20, -9), (23, 0), (20, 9), (12, 13.4), (-6, 13.4), (-14, 8), (-19, 0), (-14, -8), (-6, -13.4), (12, -13.4)])
    for (y, z), k in sorted(K.edge_dist(cells).items()):
        q = (y + 19) / 42.0
        s = (y * 0.55 + z) % 17
        if k <= 1:
            v.put(y, z, 0, RIM if k == 0 else ICE, lv(q, 1, 6) if k == 0 else lv(q, 7, 11), x0=1.0, x1=2.25 if k == 0 else 2.75)
        elif k == 2:
            v.put(y, z, 0, HIDE, 0, x0=1.0, x1=2.5)
        else:
            v.put(y, z, 0, ICE, min(11, lv(q, 2, 7) + (3 if s < 2.2 else 1 if s < 4 else 0)), x0=1.0, x1=2.0)
    cy = 2.0
    for sg in (1, -1):  # 잎
        for (y, z), (g, u) in K.band(sg_pts([(-3, 3), (-8, 8), (-7, 11)], sg), [2.0, 3.0, 0.6]).items():
            if K.edge_dist(cells).get((y, z), 0) > 2:
                v.put(y, z, 0, LEAF, lv(g, 1, 5) - (1 if u > 0 else 0), x0=1.0, x1=2.125)
    for i in range(-10, 10):  # 동백꽃 (꽃잎 다섯)
        for j in range(-10, 10):
            dy, dz = i + 0.5, j + 0.5
            r, a = math.hypot(dy, dz), math.degrees(math.atan2(dz, dy)) % 72
            f = min(a, 72 - a) / 36.0
            if r < 9.6 - 2.6 * f ** 2:
                y = int(cy) + i
                if r < 2.6:
                    v.put(y, j, 0, STAR, 2 if r < 1.5 else 1, x0=1.0, x1=2.75)
                else:
                    v.put(y, j, 0, BERRY, max(0, min(7, lv(r / 9.6, 2, 6) - (3 if f > 0.86 else 0))), x0=1.0, x1=2.375)
    top = {}
    for y, z in cells:
        top[z] = max(top.get(z, -99), y)
    for z, y in top.items():  # 테 위의 눈
        if y > 8:
            for q in range(-2, (1, 2, 1, 3, 2)[(z + 40) % 5]):
                v.put(y - q, z, 0, SNOW, 5 if q < 1 else 3, x0=1.0, x1=3.125)
    C.hold(v, HIDE, HIDE)
    return C.L.lift(d)


def bow():
    """활 — 얼음 활. 팔에 고드름이 돋고 손잡이에 붉은 열매"""
    d = design("bow", "얼음 활")
    v = d.vox
    for sg in (1, -1):
        p, cells = C.limb(sg, hws=(3.0, 3.6, 3.3, 2.6, 1.9, 0.5))
        for g0, n in ((0.24, 11), (0.4, 10), (0.56, 8)):  # 고드름
            y, z, a = C.along(p, g0, side=1.6 * sg)
            C.spike(v, y, z, a - 58 * sg, n, 3.8, ICE, RIM, t=0.75, light=(6, 11), dark=(4, 9))
        C.bent(v, cells, sg, ICE, RIM, t=1.0, light=(4, 11), dark=(2, 8), split=0.0)
        for g0 in (0.3, 0.46, 0.62):
            y, z, a = C.along(p, g0)
            for dy in (0, 1):
                for dz in (0, 1):
                    v.paint(int(round(y)) + dy, int(round(z)) + dz, BERRY, 5 + dy)
    C.string(d, "#9cdcf8", "#f0fdff")
    v.rect(-5, 5, -7, -1, 1.25, HIDE)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -5, -1, 1.375, CORD, 6)
    v.rect(4, 6, -8, -1, 1.5, SNOW, 5)
    for y, z in ((-2, -9), (1, -9), (-1, -11)):
        v.rect(y, y + 2, z, z + 2, 1.5, BERRY, 5)
    return d


def wand():
    """완드 — 얼음 고리 속의 작은 전나무. 꼭대기에 별, 가지마다 눈"""
    d = design("wand", "얼음 완드")
    v = d.vox
    C.pole(v, LOOK, "wand")
    cy = 42
    for y in range(-15, 15):  # 여덟모 얼음 고리
        for z in range(-13, 13):
            q = max(abs(y + 0.5) / 1.14, abs(z + 0.5), (abs(y + 0.5) / 1.14 + abs(z + 0.5)) * 0.72)
            if 10.0 <= q < 13.0:
                s = (y * 0.55 + z) % 17
                v.put(cy + y, z, 1.75 if q < 12 else 1.25, RIM if q >= 12 else ICE, lv((y + 15) / 30.0, 1, 6) if q >= 12 else min(11, lv((y + 15) / 30.0, 3, 8) + (3 if s < 3 else 0)))
    v.rect(29, 33, -7, 7, 3.5, SNOW, 4)
    v.rect(32, 34, -5, 5, 3.0, SNOW, 5)
    v.rect(33, 36, -1, 1, 1.0, TWIG)
    for y0, r in ((36, 6), (39, 5), (42, 4), (45, 3), (48, 2)):  # 전나무
        for q in range(3):
            w = max(1, r - q)
            v.rect(y0 + q, y0 + q + 1, -w, w, max(1.0, w * 0.8), SNOW if q == 2 and r > 2 else LEAF, 4 if q == 2 and r > 2 else 1 + q)
    for y, z in ((37, -4), (38, 2), (41, -2), (43, 2), (46, -1)):
        v.put(y, z, 4.25 if y < 40 else 3.5 if y < 43 else 2.75, BERRY, 6)
    K.gem(d, 52.4, 0, 2.6, 1.0, K.gem_mat("#e08c08", "#ffc030", "#ffe88c", "#fffbe0", "#ffffff", still=True), emit=13, name="star")
    snow(v, [(y, z) for y in range(50, 58) for z in range(-9, 9) if v.has(y, z) and y > 52], 2.0, 3)
    holly(v, 24, 0, 2.0, 0.9)
    v.rect(20, 24, -3, 3, 1.875, HIDE)
    return d


def scepter():
    """홀 — 얼음 봉우리. 눈 덮인 얼음 덩이를 열매 가지로 둘렀다"""
    d = design("scepter", "얼음 홀")
    v = d.vox
    C.pole(v, LOOK, "scepter")
    for y0, y1, r, a in ((30, 34, 6, 3), (34, 44, 8, 5), (44, 50, 6, 7), (50, 55, 4, 9), (55, 59, 2, 11)):
        C.octo(v, y0, y1 - y0, r, ICE, a)
        C.octo(v, y1 - 1, 1, r + 0.25, SNOW, 5)
    for sg in (1, -1):
        C.spike(v, 34, 6 * sg, 34 * sg, 15, 6.0, ICE, RIM, t=1.75, light=(6, 11), dark=(3, 8), over=False)
        for y, z in ((38, -5), (39, 3), (46, -2), (36, 0)):  # 속에 언 열매
            v.rect(y, y + 2, z, z + 2, 0, BERRY, 5, x0=min(sg * 6.5, sg * 8.0), x1=max(sg * 6.5, sg * 8.0))
    C.octo(v, 27, 3, 8, LEAF, 3)
    for i, (x, z) in enumerate(((7, 0), (5, 5), (0, 7), (-5, 5), (-7, 0), (-5, -5), (0, -7), (5, -5))):
        v.rect(28, 31, z - 1, z + 1, 0, BERRY, 5 + i % 2, x0=x - 1.0, x1=x + 1.0)
    v.rect(24, 27, -3, 3, 2.5, HIDE)
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (130, 220, 250)
NOTES = {"sword": "열매 가지가 언 큰칼", "dagger": "얼음 발톱", "axe": "열매 덤불이 언 도끼", "lance": "큰 고드름", "scythe": "눈 쌓인 초승달", "hammer": "물고기가 언 덩이", "shield": "동백이 언 방패",
         "bow": "고드름 활", "wand": "고리 속 전나무", "scepter": "얼음 봉우리"}
icon = C.icon_maker(np.concatenate([_hx("#0a1430", "#142450", "#223a78"), _steps(8, "#0a5ca8", "#1692dc", "#3cc4f8", "#86e8ff", "#f4ffff"), _hx("#8c0818", "#d41c2c", "#ff4c48"), _hx("#dcf2ff", "#1c8a4c", "#ff7a14", "#ffb848")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
