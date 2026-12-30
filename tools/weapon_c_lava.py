#!/usr/bin/env python3
"""용암석 무기 (일반 · 50렙) — 컨셉 무기 새 디자인 24번 (2026-12-30).

디자인 — 「식지 않은 용암」: 무스펠 섬에서 건져 올린 용암 덩이. 겉은 식어서 검은 껍질이 됐지만 갈라진 틈으로 속의 용암이 그대로 보이고, 아래로는 아직 뚝뚝 떨어진다.
  · 검은 껍질 판 + 굵은 용암 틈 · 녹아 흐르는 방울 · 샛노랗게 달아오른 날. 불꽃 (달군 쇠 · 번지는 색) · 화산암 (식은 붉은 돌) 과 갈리게 검정과 주황의 센 대비로
방식 · 규칙은 weapon_c_abyss.py 와 같음 (일반이라 면을 더 적게 — 틈은 껍질과 같은 두께에 색으로, 움직이지 않는 빛).

  python3 tools/weapon_c_lava.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, _hx, _steps, design, grad, lv, metal, sg_pts, zs  # noqa: E402

CRUST = grad("lcrust", 10, "#1a1214", "#34282c", "#52444a", "#76646a", "#a08c8e", emit=0)
MAGMA = grad("lmagma", 8, "#d81c00", "#ff4404", "#ff7a0c", "#ffb82c", emit=15, edge=False)
RIM = grad("lrim", 7, "#ff8c10", "#ffbe38", "#fff0a0", emit=15, edge=False)
DARK = metal("ldark", "#080506", "#171012", "#2c2224", "#483a3a", "#6c5a56")
HIDE = metal("lhide", "#180a08", "#301612", "#4e2a20", "#724234", "#9c6450")
CORD = grad("lcord", 10, "#c82c00", "#ff6a08", "#ffa81c", emit=8)
LOOK = C.Look(DARK, CRUST, RIM, MAGMA, HIDE, CORD, 6, n_plate=10)


def crack(y, z, S=8.0, salt=0):
    """갈라진 껍질: 가장 가까운 두 씨앗까지의 거리 차 (작을수록 틈) 와 조각 번호"""
    i0, j0 = int(math.floor(y / S)), int(math.floor(z / S))
    best = [(99.0, 0), (99.0, 0)]
    for i in range(i0 - 1, i0 + 2):
        for j in range(j0 - 1, j0 + 2):
            a = float(K.cell_hash(np.array([i + 90]), np.array([j + 90]), 170 + salt)[0])
            b = float(K.cell_hash(np.array([i + 90]), np.array([j + 90]), 171 + salt)[0])
            d = math.hypot(y + 0.5 - (i + 0.2 + 0.6 * a) * S, z + 0.5 - (j + 0.2 + 0.6 * b) * S)
            e = (d, (i, j, a))
            if d < best[0][0]:
                best = [e, best[0]]
            elif d < best[1][0]:
                best[1] = e
    return best[1][0] - best[0][0], best[0][1]


def crust(v, cells, t=1.0, edge=None, S=11.0, salt=0, wide=1.5, g=None, x0=None, hot=0.0):
    """껍질과 틈: edge = 샛노랗게 달아오른 날 (그 안 한 줄은 용암), 나머지 가장자리는 껍질"""
    dist = K.edge_dist(cells)
    ys = [c[0] for c in cells]
    lo, hi = min(ys), max(ys)
    for (y, z), k in sorted(dist.items()):
        w, i = crack(y, z, S, salt)
        q = g(y, z) if g else (y - lo) / max(1.0, float(hi - lo))
        if k == 0 and edge and edge(y, z):
            m, a, th = RIM, lv(q, 1, 6), max(0.25, t - 0.75)
        elif k == 1 and edge and edge(y, z):
            m, a, th = MAGMA, lv(q, 2, 5), t - 0.25
        elif w < wide + hot * q and not (k == 0 and w > 0.9):
            m, a, th = MAGMA, 5 if w < 0.6 else 3 if w < 1.2 else 1, t
        else:
            m, a, th = CRUST, max(0, min(9, 3 + int(round(4 * (i[2] - 0.4))) + (2 if k == 0 else 0) + (1 if w > 4 else 0))), t
        if x0 is None:
            v.put(y, z, th, m, a)
        else:
            v.put(y, z, 0, m, a, x0=x0, x1=x0 + th)
    return dist


def drip(v, y, z, n, w=2, t=0.75):
    """흘러내리는 용암 방울: 위가 가늘고 끝이 굵음"""
    for q in range(n):
        end = q >= n - 3
        ww = w if end or q < 2 else max(1, w - 1)
        z0 = z - ww // 2
        v.rect(y - q - 1, y - q, z0, z0 + ww, t if end or q < 2 else t - 0.25, MAGMA, 6 if q == n - 1 else 4 if end else 3)


def sword():
    """검 — 갈라진 용암석 큰칼. 코등이에서 용암이 떨어진다"""
    d = design("sword", "용암석 검")
    v = d.vox
    cells = C.poly_cells([(9, -6), (13, -8), (22, -7.4), (25, -9), (47, -8.6), (56, -6), (66, 1), (57, 4), (50, 7.6), (36, 6.4), (32, 8.4), (13, 8), (9, 6)])
    crust(v, cells, 1.25, edge=lambda y, z: z < -4 or y > 57, salt=1, hot=0.9)
    guard = C.poly_cells([(3, -12), (6, -15), (9, -12), (9, 12), (6, 15), (3, 12)])
    crust(v, guard, 1.75, S=8.0, salt=2)
    for z, n in ((-11, 6), (-8, 3), (7, 4), (11, 7)):
        drip(v, 3, z, n)
    C.hilt(v, LOOK)
    return d


def dagger():
    """단검 — 용암 발톱"""
    d = design("dagger", "용암석 단검")
    v = d.vox
    cells = K.band([(5.0, 0.0), (10.0, 1.0), (15.0, -0.2), (19.0, -3.8), (21.8, -8.6), (22.2, -14.0)], [3.2, 4.2, 3.9, 2.9, 1.7, 0.4])
    crust(v, set(cells), 1.0, edge=lambda y, z: cells[(y, z)][1] > 0 or cells[(y, z)][0] > 0.8, S=7.0, salt=3, wide=1.3, g=lambda y, z: cells[(y, z)][0])
    v.rect(2, 6, -5, 5, 1.25, CRUST, 3)
    v.rect(5, 6, -5, 5, 1.25, CRUST, 6)
    v.rect(3, 5, -1, 1, 1.375, MAGMA, 5)
    drip(v, 2, -4, 4, 2, 0.625)
    drip(v, 2, 4, 3, 2, 0.625)
    K.grip(v, -3, 2, HIDE, CORD, DARK, 0.625, 3, 6)
    v.rect(-6, -3, -2, 2, 0.875, DARK)
    return d


def axe():
    """도끼 — 금 간 용암판. 날이 통째로 달아올랐다"""
    d = design("axe", "용암석 도끼")
    v = d.vox
    C.pole(v, LOOK, "axe")
    head = C.poly_cells([(32, -1), (34, -9), (47, -16.6), (43, -23), (34, -27), (23.5, -28), (13, -27), (4, -23), (0, -16.6), (13, -9), (15, -1)])
    crust(v, head, 1.25, edge=lambda y, z: z < -16, salt=4, g=lambda y, z: -z / 28.0, hot=1.0)
    for z, y, n in ((-19, 2, 7), (-14, 5, 5), (-23, 5, 4)):
        while not v.has(y, z):
            y += 1
        drip(v, y, z, n)
    back = C.poly_cells([(31, 2), (30, 9), (26, 12), (20, 12), (16, 8), (16, 2)])
    crust(v, back, 2.0, S=8.0, salt=5)
    v.rect(14, 33, -3, 3, 1.875, DARK)
    v.rect(22, 25, -1, 1, 2.125, MAGMA, 5)
    drip(v, 17, 9, 6)
    return d


def lance():
    """창 — 속이 훤히 비치는 용암 창"""
    d = design("lance", "용암석 창")
    v = d.vox
    C.pole(v, LOOK, "lance")
    cells = C.poly_cells([(27, -4), (31, -8.4), (40, -8), (68, 0), (40, 8), (31, 8.4), (27, 4)])
    crust(v, cells, 1.5, edge=lambda y, z: y > 36, salt=6, S=10.0)
    for y in range(31, 58):  # 가운데로 흐르는 굵은 용암
        w = 2 if y < 50 else 1
        for z in range(-w, w):
            v.paint(y, z, MAGMA, 6 if z in (-1, 0) else 3)
    collar = C.poly_cells([(19, -5), (22, -9), (27, -7), (27, 7), (22, 9), (19, 5)])
    crust(v, collar, 2.0, S=8.0, salt=7)
    for z, n in ((-8, 8), (-4, 4), (3, 5), (7, 9)):
        drip(v, 21 if abs(z) > 6 else 19, z, n)
    return d


def scythe():
    """낫 — 녹아내리는 낫. 날에서 용암이 줄줄 흐른다"""
    d = design("scythe", "용암석 낫")
    v = d.vox
    C.pole(v, LOOK, "scythe")
    pts = [(38.0, -1.0), (41.4, -11.0), (39.0, -21.0), (31.6, -29.8), (21.0, -35.6), (9.0, -38.0)]
    cells = K.band(pts, [5.4, 6.2, 5.8, 4.6, 2.9, 0.5])
    for g0, n in ((0.12, 7), (0.24, 11), (0.36, 6), (0.48, 9), (0.6, 5)):
        y, z, a = C.along(pts, g0, side=4.0 - 1.4 * g0)
        drip(v, int(round(y)), int(round(z)), n, 2, 0.75)
    crust(v, set(cells), 1.25, edge=lambda y, z: cells[(y, z)][1] > 0.1 or cells[(y, z)][0] > 0.82, salt=8, g=lambda y, z: cells[(y, z)][0], hot=0.6)
    joint = C.poly_cells([(30, -4), (45, -5), (47, 0), (44, 6), (38, 11), (32, 6), (30, 3)])
    crust(v, joint, 2.0, S=9.0, salt=9)
    drip(v, 34, 7, 6)
    return d


def hammer():
    """망치 — 용암 덩이. 양 끝 타격면이 벌겋게 끓는다"""
    d = design("hammer", "용암석 망치")
    v = d.vox
    C.pole(v, LOOK, "hammer")
    for y in range(9, 29):
        for z in range(-14, 14):
            k = min(y - 9, 28 - y)
            w, i = crack(y, z, 11.0, 10)
            zc = z if z >= 0 else -1 - z
            if zc >= 13 and 0 < k:
                v.put(y, z, 5.0, RIM if zc == 13 and 5 < k else MAGMA, 3 if 5 < k else 4)
            elif w < 1.6:
                v.put(y, z, 6.0 - (1.0 if k == 0 else 0), MAGMA, 5 if w < 0.6 else 3 if w < 1.2 else 1)
            else:
                v.put(y, z, 6.0 - (1.0 if k == 0 else 0), CRUST, max(0, min(9, 3 + int(round(4 * (i[2] - 0.4))) + (2 if k == 0 and y > 20 else 0))))
    for z, n in ((-12, 5), (-9, 8), (-4, 4), (5, 7), (10, 5)):
        drip(v, 9, z, n, 2, 1.5)
    v.rect(5, 9, -2, 2, 1.75, DARK)
    v.rect(29, 31, -3, 3, 3.0, CRUST, 5)
    return d


def shield():
    """방패 — 끓는 못. 갈라진 껍질 한가운데에 용암이 고여 있다"""
    d = design("shield", "용암석 방패")
    v = d.vox
    cells = C.poly_cells([(17, -10), (22, -4), (21, 5), (16, 11), (6, 13.6), (-6, 12), (-14, 8), (-17, 1), (-14, -8), (-5, -12.6), (7, -13.6)])
    cy = 3.0
    for (y, z), k in sorted(K.edge_dist(cells).items()):
        dy, dz = (y + 0.5 - cy) / 1.1, z + 0.5
        r = max(abs(dy), abs(dz), (abs(dy) + abs(dz)) * 0.73)
        w, i = crack(y, z, 10.5, 12)
        if r < 5.6:
            v.put(y, z, 0, MAGMA if r > 2.4 else RIM, (6 if r < 3.8 else 4) if r > 2.4 else 3, x0=1.0, x1=2.0)
        elif r < 7.2:
            v.put(y, z, 0, CRUST, 6 if dy - dz > 0 else 2, x0=1.0, x1=3.25)
        elif w < 1.6 and k > 0:
            v.put(y, z, 0, MAGMA, 5 if w < 0.6 else 3 if w < 1.2 else 1, x0=1.0, x1=2.5)
        else:
            v.put(y, z, 0, CRUST, max(0, min(9, 3 + int(round(4 * (i[2] - 0.4))) + (2 if k == 0 else 0))), x0=1.0, x1=2.75)
    for z, n in ((-9, 5), (-4, 8), (3, 5), (8, 7)):  # 아래로 떨어지는 용암
        y = -20
        while not v.has(y, z):
            y += 1
        for q in range(n):
            ww = 2 if q >= n - 3 or q < 1 else 1
            v.rect(y - q - 1, y - q, z - ww // 2, z - ww // 2 + ww, 0, MAGMA, 6 if q == n - 1 else 4, x0=1.0, x1=2.25)
    C.hold(v, HIDE, DARK)
    return C.L.lift(d)


def bow():
    """활 — 용암석 활. 시위까지 달아올랐다"""
    d = design("bow", "용암석 활")
    v = d.vox
    for sg in (1, -1):
        p, cells = C.limb(sg, hws=(3.0, 3.8, 3.5, 2.8, 2.0, 0.5))
        crust(v, set(cells), 1.0, edge=lambda y, z: cells[(y, z)][1] * sg > 0.4 or cells[(y, z)][0] > 0.86, S=8.0, salt=13, wide=1.4, g=lambda y, z: cells[(y, z)][0])
        for g0, n in ((0.3, 5), (0.5, 7)):  # 앞쪽으로 떨어지는 용암
            y, z, a = C.along(p, g0, side=2.6 * sg)
            drip(v, int(round(y)), int(round(z)), n, 2, 0.625)
    d.box(-0.125, 0.125, -30.5, 30.5, 5.75, 6.05, K.flat_mat("#ff7a08", "#ffd84c"), 13, name="string", faces=("west", "east", "north", "south"))
    v.rect(-5, 5, -8, -1, 1.375, DARK)
    v.rect(-3, 3, -5, -1, 1.5, HIDE)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -5, -1, 1.625, CORD, 6)
    v.rect(-2, 2, -9, -7, 1.625, MAGMA, 5)
    return d


def wand():
    """완드 — 용암 방울. 검은 손아귀가 끓는 용암 한 덩이를 쥐고 있다"""
    d = design("wand", "용암석 완드")
    v = d.vox
    C.pole(v, LOOK, "wand")
    for sg in (1, -1):
        cells = K.band(sg_pts([(23.0, 1.6), (28.0, 7.6), (36.0, 10.8), (45.0, 9.6), (54.0, 4.4)], sg), [2.6, 3.0, 2.9, 2.4, 0.5])
        crust(v, set(cells), 1.5, edge=lambda y, z: cells[(y, z)][0] > 0.8 or (cells[(y, z)][1] * sg > 0 and cells[(y, z)][0] > 0.55), S=8.0, salt=14, wide=1.3, g=lambda y, z: cells[(y, z)][0])
        for y0, y1, a, b in ((25, 31, 2.0, 5.5), (31, 42, 5.0, 8.0), (42, 47, 4.0, 6.5)):  # 두께 쪽 손가락
            v.rect(y0, y1, -1, 1, 0, CRUST, 4 if y0 < 40 else 6, x0=min(sg * a, sg * b), x1=max(sg * a, sg * b))
    K.gem(d, 38, 0, 6.4, 3.25, K.gem_mat("#e62a00", "#ff5a06", "#ff9414", "#ffcc44", "#fff6c8", still=True), emit=15, name="magma")
    drip(v, 32, 0, 7, 2, 1.0)
    C.octo(v, 21, 3, 4, DARK)
    drip(v, 25, -5, 6)
    drip(v, 25, 5, 8)
    return d


def scepter():
    """홀 — 작은 화산. 분화구에서 용암이 넘쳐 산허리를 타고 흐른다"""
    d = design("scepter", "용암석 홀")
    v = d.vox
    C.pole(v, LOOK, "scepter")
    for y0, y1, r, a in ((27, 30, 7, 2), (30, 34, 10, 4), (34, 38, 8, 3), (38, 42, 7, 5), (42, 46, 5, 4), (46, 50, 4, 6)):
        C.octo(v, y0, y1 - y0, r, CRUST, a)
        C.octo(v, y1 - 1, 1, r, CRUST, a + 2)
    C.octo(v, 50, 1, 3, MAGMA, 6)
    for sg in (1, -1):  # 산허리를 타고 흐르는 용암
        for y0, y1, r in ((46, 51, 4), (42, 46, 5), (38, 42, 7), (34, 38, 8), (30, 34, 10)):
            z = 1 if y0 > 40 else 2
            if y0 >= 34:
                v.rect(y0, y1, *((r, r + 1) if sg > 0 else (-r - 1, -r)), 1.0, MAGMA, 4 if y0 % 8 else 6)
            v.rect(y0, y1, -z + (1 if sg > 0 else -1), z + (1 if sg > 0 else -1), 0, MAGMA, 5 if y0 > 38 else 3, x0=min(sg * (r - 0.25), sg * (r + 0.5)), x1=max(sg * (r - 0.25), sg * (r + 0.5)))
    for y, z, h, w in ((51, -1, 5, 2), (54, -3, 3, 2), (53, 2, 3, 2), (57, 0, 3, 2), (58, -5, 2, 1), (57, 4, 2, 1)):  # 솟구치는 용암
        v.rect(y, y + h, z, z + w, 1.0 if w == 2 else 0.5, MAGMA, 6 if y > 55 else 4)
    drip(v, 27, -5, 5)
    drip(v, 27, 6, 7)
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (255, 140, 50)
NOTES = {"sword": "갈라진 큰칼", "dagger": "용암 발톱", "axe": "금 간 용암판", "lance": "용암 창", "scythe": "녹아내리는 낫", "hammer": "끓는 덩이", "shield": "끓는 못",
         "bow": "달아오른 활", "wand": "용암을 쥔 손", "scepter": "작은 화산"}
icon = C.icon_maker(np.concatenate([_hx("#080506", "#171012", "#2a2022", "#483a3a", "#6c5a56"), _steps(8, "#d81c00", "#ff4404", "#ff7a0c", "#ffb82c", "#fff0a0")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
