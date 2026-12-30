#!/usr/bin/env python3
"""화강암 무기 (일반 · 50 · 55렙) — 컨셉 무기 새 디자인 27번 (2026-12-30).

디자인 — 「규율의 땅의 돌집」: 바위 나라 사람들이 신전을 짓듯 다듬은 밝은 화강암. 세로 홈을 판 기둥, 쐐기돌을 맞춘 아치, 구리 문과 저울 — 건물의 한 부분이 그대로 무기가 됐다.
  · 따뜻한 잿빛 돌 + 붉은 구리 띠. 붉은 모래 (사암 + 옥빛) · 공허석 (검은 네모 돌) 과 갈리게 밝은 돌 · 기둥 홈 · 쐐기돌로
방식 · 규칙은 weapon_c_abyss.py 와 같음 (일반이라 면을 더 적게 — 빛 · 움직임 없음).

  python3 tools/weapon_c_granite.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, _hx, _steps, design, grad, lv, metal, sg_pts, zs  # noqa: E402

GRAN = grad("grstone", 12, "#60463e", "#9a786a", "#ccaa98", "#f0d4c4", "#fff4ea", emit=1)
RIM = grad("grrim", 7, "#e8dccc", "#fff8ec", "#ffffff", emit=3, edge=False)
BRZ = metal("grbronze", "#4c1a06", "#a04408", "#e07414", "#ffac40", "#ffe098")
DARK = metal("grdark", "#241a16", "#3c2e28", "#5a463c", "#7e665a", "#a88e80")
HIDE = metal("grhide", "#2c1610", "#4c281c", "#70402c", "#985c40", "#c48864")
CORD = grad("grcord", 10, "#a04c10", "#dc8430", "#ffc87c")
LOOK = C.Look(DARK, GRAN, RIM, BRZ, HIDE, CORD, 6, n_plate=12)


def R(y0, y1, z0, z1):
    return {(y, z) for y in range(y0, y1) for z in range(z0, z1)}


def side(sg, a, b):
    """z 구간 a..b 를 앞 (−) · 뒤 (+) 로"""
    return (a, b) if sg > 0 else (-b, -a)


def _speck(y, z):
    h = float(K.cell_hash(np.array([y + 200]), np.array([z + 200]), 311)[0])
    return -2 if h < 0.06 else 1 if h > 0.95 else 0


def _put(v, y, z, t, m, a, x0):
    if x0 is None:
        v.put(y, z, t, m, a)
    else:
        v.put(y, z, 0, m, a, x0=x0, x1=x0 + t)


def stone(v, cells, t=1.75, lo=0, x0=None, over=True):
    """다듬은 돌덩이: 위 · 뒤 모서리는 밝고 아래 · 앞 모서리는 그늘"""
    cells = set(cells)
    for (y, z), k in sorted(K.edge_dist(cells).items()):
        if not over and v.has(y, z):
            continue
        a = 6 + lo + _speck(y, z)
        if k == 0:
            a = 10 if (y + 1, z) not in cells or (y, z + 1) not in cells else 2
        _put(v, y, z, t - (0.375 if k == 0 else 0), GRAN, max(0, min(11, a)), x0)


def flute(v, y0, y1, z0, z1, t=1.75, x0=None, per=4, lo=0):
    """세로 홈을 판 기둥 (홈 하나 = 밝음 · 가운데 · 그늘 · 골)"""
    for y, z in R(y0, y1, z0, z1):
        i = (z1 - 1 - z) % per
        a = (9, 7, 5, 1)[i] if per == 4 else (9, 6, 1)[i]
        _put(v, y, z, t - (0.5 if i == per - 1 else 0), GRAN, a + (lo if i < per - 1 else 0), x0)


def band(v, y0, y1, z0, z1, t, x0=None):
    """구리 띠: 위는 밝고 아래는 어두움"""
    for y, z in R(y0, y1, z0, z1):
        q = (y - y0) / max(1, y1 - y0 - 1)
        _put(v, y, z, t, BRZ, 5 if q > 0.8 else 3 if q > 0.3 else 1, x0)


def cap(v, y0, z, x, k=(3, 3)):
    """기둥머리: 네모 돌판 둘 (아래가 좁음) + 구리 띠"""
    stone(v, R(y0, y0 + k[0], -z + 3, z - 3), x - 0.5, -1)
    stone(v, R(y0 + k[0], y0 + k[0] + k[1], -z, z), x)


def arch(v, cells, n, key, t=1.5, rim=True, seam=0.09):
    """쐐기돌을 맞춘 띠: n 조각, key 번째는 구리 쐐기돌. 안쪽 (u > 0) 은 하얗게 간 날"""
    edge = K.edge_dist(set(cells))
    for (y, z), (g, u) in cells.items():
        i, f = min(n - 1, int(g * n)), (g * n) % 1.0
        if rim and u > 0.62 and g > 0.05:
            v.put(y, z, max(0.375, t - (0.875 if u > 0.8 else 0.375)), RIM, 5 if u > 0.8 else 2)
        elif f < seam and 0.03 < g:
            v.put(y, z, t - 0.375, GRAN, 0)
        elif i == key:
            v.put(y, z, t + 0.375, BRZ, 5 if u < -0.6 else 3 if u < 0.2 else 1)
        else:
            v.put(y, z, t - (0.25 if edge[(y, z)] == 0 else 0), GRAN, max(0, min(11, (10 if u < -0.62 else 7 if u < 0.1 else 5) - (i % 2) + _speck(y, z))))


def sword():
    """검 — 기둥 큰칼. 세로 홈을 판 돌기둥 끝을 뾰족하게 갈았다"""
    d = design("sword", "화강암 검")
    v = d.vox
    flute(v, 10, 52, -6, 6, 1.75)
    for y in range(10, 52):
        for z in (-8, -7, 6, 7):
            v.put(y, z, 0.75 if z in (-8, 7) else 1.25, RIM if z in (-8, 7) else GRAN, 5 if z in (-8, 7) else 9 if z > 0 else 4)
    tip = C.poly_cells([(52, -8), (52, 8), (67.6, 0.5), (67.6, -0.5)])
    for (y, z), k in K.edge_dist(tip).items():
        out = (y, z + 1) not in tip or (y, z - 1) not in tip or (y + 1, z) not in tip
        v.put(y, z, 0.75 if out else 1.625, RIM if out else GRAN, 5 if out else 9 if z > 0 else 5)
    band(v, 49, 54, -7, 7, 2.125)
    band(v, 10, 14, -8, 8, 2.25)
    cap(v, 3, 13, 3.0, (3, 4))
    band(v, 8, 9, -13, 13, 3.125)
    C.hilt(v, LOOK)
    return d


def dagger():
    """단검 — 쐐기돌을 맞춘 돌 발톱"""
    d = design("dagger", "화강암 단검")
    v = d.vox
    cells = K.band([(5.0, 0.0), (10.0, 1.2), (15.0, 0.0), (19.0, -3.6), (21.8, -8.4), (22.2, -14.0)], [4.0, 4.6, 4.0, 3.2, 2.0, 0.4])
    arch(v, cells, 5, 1, 1.25, seam=0.16)
    cap(v, 1, 6, 1.75, (2, 3))
    K.grip(v, -3, 1, HIDE, CORD, DARK, 0.625, 3, 6)
    v.rect(-6, -3, -2, 2, 0.875, DARK)
    return d


def axe():
    """도끼 — 부챗살로 맞춘 쐐기돌 다섯. 한가운데는 구리 쐐기돌"""
    d = design("axe", "화강암 도끼")
    v = d.vox
    C.pole(v, LOOK, "axe", top=41)
    cy, cz, a0, step = 23.5, -1.0, -36.0, 21.6
    for i in range(5):
        a1, a2 = math.radians(a0 - step * i), math.radians(a0 - step * (i + 1))
        r = 29.4 if i == 2 else 27.0
        P = lambda rr, a: (cy + math.cos(a) * rr, cz + math.sin(a) * rr)  # noqa: E731
        cells = C.poly_cells([P(8, a1), P(r, a1), P(r, a2), P(8, a2)])
        for (y, z), k in K.edge_dist(cells).items():
            dy, dz = y + 0.5 - cy, z + 0.5 - cz
            am = (a1 + a2) / 2
            q = (dy * math.cos(am) + dz * math.sin(am)) / (r * math.cos((a1 - a2) / 2))
            w = dy * math.sin(am) - dz * math.cos(am)
            if q > 0.955:
                v.put(y, z, 0.625, RIM, 5)
            elif q > 0.9:
                v.put(y, z, 1.25, RIM, 2)
            elif k == 0:
                v.put(y, z, 1.375, GRAN if i != 2 else BRZ, 0)
            elif i == 2:
                v.put(y, z, 2.25, BRZ, 5 if w < -2.4 else 3 if w < 2 else 1)
            else:
                v.put(y, z, 1.75, GRAN, max(0, min(11, (9 if k == 1 and w < 0 else 6) - i % 2 + _speck(y, z))))
    stone(v, C.poly_cells([(14, -9), (12, 4), (35, 4), (33, -9)]), 2.5)
    band(v, 13, 16, -7, 4, 2.75)
    band(v, 31, 34, -7, 4, 2.75)
    stone(v, R(16, 31, 4, 9), 2.25, -1)
    stone(v, R(13, 34, 9, 14), 2.75)
    return d


def lance():
    """창 — 돌문 창살. 뾰족한 돌기둥 셋을 구리 가로대로 묶었다"""
    d = design("lance", "화강암 창")
    v = d.vox
    C.pole(v, LOOK, "lance")
    for z0, z1, y1, y2, t in ((-12, -6, 46, 57, 1.375), (6, 12, 46, 57, 1.375), (-4, 4, 57, 73, 1.875)):
        flute(v, 26, y1, z0, z1, t, per=4 if z1 - z0 == 8 else 3)
        mid = (z0 + z1) / 2.0
        tip = C.poly_cells([(y1, z0), (y1, z1), (y2, mid + 0.4), (y2, mid - 0.4)])
        for y, z in tip:
            out = (y, z + 1) not in tip or (y, z - 1) not in tip or (y + 1, z) not in tip
            v.put(y, z, 0.75 if out else t - 0.125, RIM if out else GRAN, 5 if out else 9 if z + 0.5 > mid else 5)
        band(v, y1 - 3, y1 + 1, z0, z1, t + 0.375)
    band(v, 31, 35, -14, 14, 2.375)
    cap(v, 19, 14, 2.75, (3, 4))
    v.rect(16, 19, -3, 3, 1.875, BRZ, 3)
    return d


def scythe():
    """낫 — 무너진 아치. 쐐기돌 여덟이 그대로 날이 됐다"""
    d = design("scythe", "화강암 낫")
    v = d.vox
    C.pole(v, LOOK, "scythe")
    cells = K.band([(39.0, 0.0), (42.4, -10.6), (40.2, -21.4), (32.8, -30.6), (22.4, -36.8), (10.4, -39.6)], [5.6, 5.8, 5.4, 4.6, 3.4, 0.5])
    arch(v, cells, 8, 3, 1.75, seam=0.12)
    flute(v, 27, 47, -4, 4, 2.375)
    band(v, 27, 30, -5, 5, 2.625)
    stone(v, R(45, 48, -6, 8), 2.75)
    stone(v, R(48, 51, -8, 10), 3.0)
    stone(v, R(33, 45, 4, 9), 2.125, -1)
    band(v, 37, 41, 4, 9, 2.375)
    return d


def hammer():
    """망치 — 누운 돌기둥. 양 끝은 네모 기둥머리"""
    d = design("hammer", "화강암 망치")
    v = d.vox
    C.pole(v, LOOK, "hammer")
    for y, z in R(9, 29, -10, 10):  # 가로로 누운 홈
        i = (28 - y) % 4
        s = min(y - 9, 28 - y)
        v.put(y, z, (4.25 if s < 2 else 5.0 if s < 4 else 5.5) - (0.5 if i == 3 else 0), GRAN, (9, 7, 5, 1)[i])
    for sg in (1, -1):
        for a, b, y0, y1, x, m in ((7, 9, 8, 30, 5.875, BRZ), (9, 12, 8, 30, 5.75, GRAN), (12, 16, 6, 32, 6.0, GRAN)):
            z0, z1 = side(sg, a, b)
            if m is BRZ:
                for y, z in R(y0, y1, z0, z1):
                    v.put(y, z, x, BRZ, 5 if y > 26 else 3 if y > 13 else 1)
            else:
                stone(v, R(y0, y1, z0, z1), x, 0 if a == 12 else -2)
    v.rect(6, 9, -3, 3, 2.5, BRZ, 3)
    v.rect(29, 32, -4, 4, 3.0, BRZ, 4)
    return d


def shield():
    """방패 — 신전의 문. 박공 아래 기둥 둘, 그 사이의 닫힌 구리 문"""
    d = design("shield", "화강암 방패")
    v = d.vox
    stone(v, R(-19, -16, -14, 14), 2.5, x0=1.0)
    stone(v, R(-16, -13, -13, 13), 2.0, -1, x0=1.0)
    for y, z in R(-13, 11, -8, 8):  # 두 짝 구리 문
        i, j = (y + 13) % 8, z if z >= 0 else -1 - z
        pan = 1 <= i <= 6 and 2 <= j <= 6
        a = 4 if not pan else 1 if i in (1,) or j == 2 else 2
        _put(v, y, z, 1.25 if not pan else 0.75, BRZ, 0 if j == 0 else a, 1.0)
    for sg in (1, -1):
        z0, z1 = side(sg, 2, 4)
        v.rect(-3, 1, z0, z1, 0, GRAN, 10, x0=1.0, x1=2.75)
        z0, z1 = side(sg, 8, 13)
        flute(v, -13, 11, z0, z1, 2.0, x0=1.0, per=3)
        z0, z1 = side(sg, 7, 14)
        stone(v, R(-13, -11, z0, z1), 2.25, x0=1.0)
        stone(v, R(9, 11, z0, z1), 2.25, x0=1.0)
    stone(v, R(11, 14, -14, 14), 2.5, 1, x0=1.0)
    roof = C.poly_cells([(14, -14.6), (14, 14.6), (24.8, 1.0), (24.8, -1.0)])
    for (y, z), k in K.edge_dist(roof).items():
        out = k <= 1 and y > 14
        _put(v, y, z, 2.75 if out else 1.75, GRAN, (10 if z >= 0 else 7) if out else 3, 1.0)
    for y, z in C.poly_cells([(16, -5), (16, 5), (20.4, 0.6), (20.4, -0.6)]):
        _put(v, y, z, 2.25, BRZ, 4 if z >= 0 else 2, 1.0)
    C.hold(v, HIDE, DARK)
    return C.L.lift(d)


def bow():
    """활 — 돌다리 활. 쐐기돌을 이어 휜 두 팔"""
    d = design("bow", "화강암 활")
    v = d.vox
    for sg in (1, -1):
        p, cells = C.limb(sg, hws=(3.6, 4.0, 3.8, 3.2, 2.6, 1.6))
        for (y, z), (g, u) in cells.items():
            i, f, w = min(4, int(g * 5)), (g * 5) % 1.0, u * sg
            if f < 0.13 and g > 0.05:
                v.put(y, z, 1.0, GRAN, 0)
            elif i == 2:
                v.put(y, z, 1.75, BRZ, 5 if w < -0.4 else 3 if w < 0.4 else 1)
            elif w > 0.62:
                v.put(y, z, 0.875, RIM, 4)
            else:
                v.put(y, z, 1.375, GRAN, max(0, min(11, (9 if w < -0.5 else 7 if w < 0.1 else 5) - i % 2 + _speck(y, z))))
    C.string(d, "#e8b880", "#fff0d8", 0)
    stone(v, R(-6, 6, -10, -1), 1.75)
    band(v, 4, 6, -10, -1, 2.0)
    band(v, -6, -4, -10, -1, 2.0)
    v.rect(-4, 4, -5, -1, 1.875, HIDE)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -5, -1, 2.0, CORD, 6)
    return d


def wand():
    """완드 — 돌문의 열쇠. 위는 네모난 열쇠 이, 손 아래는 네모 고리"""
    d = design("wand", "화강암 완드")
    v = d.vox
    C.pole(v, LOOK, "wand")
    flute(v, 26, 58, -4, 4, 2.75)
    teeth = R(32, 56, -16, -4) - R(41, 47, -16, -9) - R(35, 38, -10, -7) - R(50, 53, -10, -7)
    stone(v, teeth, 2.0)
    for y, z in teeth:
        if z == -16:
            v.put(y, z, 1.5, RIM, 4)
    band(v, 29, 32, -5, 5, 3.25)
    band(v, 56, 59, -5, 5, 3.25)
    stone(v, C.poly_cells([(59, -4), (59, 4), (65, 0.8), (65, -0.8)]), 2.5, 1)
    cap(v, 21, 8, 3.25, (3, 3))
    ring = R(-27, -14, -7, 7) - R(-24, -17, -4, 4)
    stone(v, ring, 1.5)
    for y, z in ring:
        if (y, z) in R(-25, -16, -5, 5):
            v.put(y, z, 1.125, BRZ, 3 if y > -20 else 1)
    return d


def scepter():
    """홀 — 저울. 돌기둥 위 구리 저울대에 접시 둘"""
    d = design("scepter", "화강암 홀")
    v = d.vox
    C.pole(v, LOOK, "scepter")
    cap(v, 26, 7, 4.0, (3, 3))
    flute(v, 32, 52, -4, 4, 2.5)
    band(v, 32, 34, -5, 5, 3.25)
    band(v, 48, 52, -5, 5, 3.25)
    for z in range(-15, 15):  # 저울대: 끝으로 갈수록 살짝 처짐
        q = abs(z + 0.5)
        y0 = 53 - (0 if q < 6 else 1 if q < 11 else 2)
        for y in range(y0, y0 + 4):
            v.put(y, z, 1.75, BRZ, 5 if y == y0 + 3 else 3 if y > y0 else 1)
    stone(v, R(56, 60, -4, 4), 3.0)
    stone(v, C.poly_cells([(60, -3), (60, 3), (67, 0.6), (67, -0.6)]), 2.25, 1)
    for sg in (1, -1):
        c = 10.5 * sg
        for y in range(38, 51):  # 접시 줄
            w = 5.0 * (51 - y) / 13.0
            for s in (1, -1):
                v.put(y, int(math.floor(c + s * w)), 0.625, BRZ, 4 if y % 2 else 2)
        z0, z1 = side(sg, 5, 16)
        band(v, 35, 38, z0, z1, 5.0)
        z0, z1 = side(sg, 7, 14)
        band(v, 33, 35, z0, z1, 3.5)
    stone(v, R(38, 43, 8, 13), 2.5, 1)
    K.gem(d, 40.4, -10.5, 3.0, 1.75, K.gem_mat("#a84a08", "#f08c20", "#ffc860", "#fff0b8", "#ffffff", still=True), emit=6, name="amber")
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (240, 206, 168)
NOTES = {"sword": "돌기둥 큰칼", "dagger": "쐐기돌 발톱", "axe": "부챗살 쐐기돌", "lance": "돌문 창살", "scythe": "무너진 아치", "hammer": "누운 돌기둥", "shield": "신전의 문",
         "bow": "돌다리 활", "wand": "돌문의 열쇠", "scepter": "규율의 저울"}
icon = C.icon_maker(np.concatenate([_hx("#241a16", "#60463e", "#9a786a", "#ccaa98", "#f0d4c4", "#fff4ea", "#ffffff"), _steps(5, "#4c1a06", "#a04408", "#e07414", "#ffac40", "#ffe098")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
