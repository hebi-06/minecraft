#!/usr/bin/env python3
"""공허석 무기 (일반 · 55렙) — 컨셉 무기 새 디자인 26번 (2026-12-30).

디자인 — 「공허 섬의 검은 돌」: 자로 잰 듯 네모반듯하게 잘린 검푸른 돌. 계단처럼 층층이 깎이고, 한가운데에 네모난 구멍이 뚫려 있고, 구멍 둘레와 이음매에서만 흰 푸른빛이 샌다.
  · 검푸른 돌 + 옅은 남보라 모서리 + 가는 흰 푸른빛 선. 공허 (찢긴 모양 · 보랏빛 테) · 룬 (잿빛 석판 · 옥빛 글자) 과 갈리게 곧은 네모 · 계단 · 구멍으로
방식 · 규칙은 weapon_c_abyss.py 와 같음 (일반이라 면을 더 적게 — 선만 제자리 빛, 움직임 없음).

  python3 tools/weapon_c_voidstone.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, _hx, _steps, design, grad, lv, metal, sg_pts, zs  # noqa: E402

STONE = grad("vsstone", 12, "#0e0e24", "#1e1e46", "#32326e", "#4e4e9c", "#7676d0", emit=2)
EDGE = grad("vsedge", 7, "#5c5cc8", "#9494f4", "#c8c8ff", emit=5, edge=False)
GLYPH = grad("vsglyph", 6, "#78d8ff", "#c4f2ff", "#ffffff", emit=14, edge=False)
DARK = metal("vsdark", "#08081a", "#14142c", "#242446", "#3a3a68", "#5e5e98")
HIDE = metal("vshide", "#0e0e1e", "#1c1c38", "#303058", "#4a4a80", "#7070b0")
CORD = grad("vscord", 10, "#4c8cc0", "#84c4ec", "#c8f0ff", emit=3)
LOOK = C.Look(DARK, STONE, EDGE, GLYPH, HIDE, CORD, 6, n_plate=12)


def slab(v, cells, t=1.75, lo=0, x0=None, cut=False, bev=2, over=True):
    """곧게 자른 돌판: 위 · 뒤 모서리는 밝고 아래 · 앞 모서리는 어두움. cut = 앞쪽 모서리를 날로"""
    cells = set(cells)
    ys = [c[0] for c in cells]
    lo_y, hi_y = min(ys), max(ys) + 1
    for (y, z), k in sorted(K.edge_dist(cells).items()):
        if not over and v.has(y, z):
            continue
        m, a, th = STONE, 2 + lo + lv((y - lo_y) / (hi_y - lo_y), 0, 4), t
        if k < bev:
            lit = any((y + q, z) not in cells or (y, z + q) not in cells for q in range(1, bev + 1))
            a = (10 if k == 0 else 8) if lit else (1 if k == 0 else 2)
        if k == 0:
            th = t - 0.375
            if cut and (y, z - 1) not in cells:
                m, a, th = EDGE, 5, max(0.375, t - 0.75)
            elif (y + 1, z) not in cells or (y, z + 1) not in cells:
                m, a = EDGE, 1
        if x0 is None:
            v.put(y, z, th, m, max(0, a))
        else:
            v.put(y, z, 0, m, max(0, a), x0=x0, x1=x0 + th)


def R(y0, y1, z0, z1):
    return {(y, z) for y in range(y0, y1) for z in range(z0, z1)}


def ring(v, y0, y1, z0, z1, t, x0=None, a=4):
    """네모 구멍의 빛나는 테 (한 칸)"""
    for y, z in R(y0, y1, z0, z1):
        if y in (y0, y1 - 1) or z in (z0, z1 - 1):
            if x0 is None:
                v.put(y, z, t, GLYPH, a)
            else:
                v.put(y, z, 0, GLYPH, a, x0=x0, x1=x0 + t)


def line(v, pts, t, x0=None, a=3):
    """곧은 홈 줄 (한 칸 폭)"""
    for (a0, b0), (a1, b1) in zip(pts, pts[1:]):
        n = max(abs(a1 - a0), abs(b1 - b0), 1)
        for q in range(n + 1):
            y, z = a0 + int(round((a1 - a0) * q / n)), b0 + int(round((b1 - b0) * q / n))
            if x0 is None:
                v.put(y, z, t, GLYPH, a)
            else:
                v.put(y, z, 0, GLYPH, a, x0=x0, x1=x0 + t)


def cube(v, y0, y1, z0, z1, x, lo=0):
    """네모 돌덩이 (두께까지 큼): 모서리 한 칸은 살짝 들어감"""
    for y, z in R(y0, y1, z0, z1):
        k = min(y - y0, y1 - 1 - y, z - z0, z1 - 1 - z)
        lit = y1 - 1 - y <= 1 or z1 - 1 - z <= 1
        a = ((10 if k == 0 else 8) if lit else (1 if k == 0 else 2)) if k < 2 else 2 + lo + lv((y - y0) / (y1 - y0), 0, 4)
        v.put(y, z, x - (0.75 if k == 0 else 0), STONE, a)


def sword():
    """검 — 검은 돌기둥. 가운데가 길게 뚫렸고 끝은 계단으로 깎였다"""
    d = design("sword", "공허석 검")
    v = d.vox
    body = R(9, 52, -8, 7) | R(52, 56, -8, 4) | R(56, 60, -8, 1) | R(60, 64, -8, -2) | R(64, 67, -8, -5)
    slot = R(18, 46, -2, 1)
    slab(v, body - slot, 1.75, cut=True)
    ring(v, 17, 47, -3, 2, 2.0)
    cube(v, 3, 10, -13, 12, 2.75)
    line(v, [(6, -10), (6, -5)], 3.0)
    line(v, [(6, 4), (6, 9)], 3.0)
    C.hilt(v, LOOK)
    return d


def dagger():
    """단검 — 등이 계단으로 깎인 돌 발톱"""
    d = design("dagger", "공허석 단검")
    v = d.vox
    cells = C.poly_cells([(5, 5), (13, 5), (13, 3), (18, 3), (18, 0), (22, 0), (22, -5), (25, -5), (25, -12), (23.6, -15), (19.4, -9), (14.6, -5), (5, -3.6)])
    slab(v, cells, 1.375, 1, bev=1)
    for (y, z) in cells:  # 안쪽이 날
        if (y - 1, z) not in cells and z < -3 or (y, z - 1) not in cells and y > 6:
            v.put(y, z, 0.625, EDGE, 5)
    line(v, [(8, 1), (14, 1), (14, -1), (18, -1), (18, -4), (20, -4)], 1.5)
    cube(v, 2, 6, -5, 6, 1.75)
    K.grip(v, -3, 2, HIDE, CORD, DARK, 0.625, 3, 6)
    v.rect(-6, -3, -2, 2, 0.875, DARK)
    return d


def axe():
    """도끼 — 계단으로 벌어지는 돌판. 가운데 네모 구멍"""
    d = design("axe", "공허석 도끼")
    v = d.vox
    C.pole(v, LOOK, "axe", top=40)
    body = R(15, 33, -8, 4) | R(11, 37, -15, -8) | R(6, 42, -22, -15) | R(1, 47, -29, -22)
    hole = R(18, 30, -20, -10)
    slab(v, body - hole, 1.875, cut=True)
    ring(v, 17, 31, -21, -9, 2.125)
    line(v, [(24, -8), (24, -4)], 2.125)
    cube(v, 14, 34, -4, 4, 2.75)
    cube(v, 17, 31, 4, 14, 2.5, 1)
    line(v, [(24, 6), (24, 11)], 2.75)
    return d


def lance():
    """창 — 오벨리스크. 밑단이 계단으로 넓어진다"""
    d = design("lance", "공허석 창")
    v = d.vox
    C.pole(v, LOOK, "lance")
    body = R(34, 57, -6, 6) | C.poly_cells([(57, -6), (57, 6), (72, 0.4), (72, -0.4)])
    slot = R(36, 54, -1, 1)
    slab(v, body - slot, 1.875, 1, cut=True)
    for y, z in body - slot:  # 뒤쪽도 날
        if (y, z + 1) not in body:
            v.put(y, z, 1.125, EDGE, 4)
    ring(v, 35, 55, -2, 2, 2.125)
    cube(v, 28, 35, -8, 8, 2.375, 1)
    cube(v, 21, 29, -10, 10, 2.75)
    line(v, [(25, -7), (25, -3)], 3.0)
    line(v, [(25, 2), (25, 6)], 3.0)
    cube(v, 17, 21, -5, 5, 2.0)
    return d


def scythe():
    """낫 — 등이 계단인 큰 돌날"""
    d = design("scythe", "공허석 낫")
    v = d.vox
    C.pole(v, LOOK, "scythe")
    cells = C.poly_cells([(34, 4), (50, 4), (50, -13), (45, -13), (45, -21), (39, -21), (39, -28), (32, -28), (32, -34), (23, -34), (23, -38), (13, -38), (8, -39.6), (14, -34), (22, -28), (28.6, -20), (32.4, -11), (34, -3)])
    slab(v, cells, 1.75)
    for (y, z) in cells:
        if (y - 1, z) not in cells and z < -2:
            v.put(y, z, 0.75, EDGE, 5)
            if (y + 1, z) in cells:
                v.put(y + 1, z, 1.25, EDGE, 3)
    line(v, [(43, -2), (43, -10), (39, -10), (39, -17), (34, -17), (34, -24), (28, -24), (28, -30), (22, -30)], 1.875)
    cube(v, 31, 48, -4, 9, 2.75)
    ring(v, 36, 43, -1, 6, 3.0)
    for y, z in R(37, 42, 0, 5):
        v.put(y, z, 1.5, STONE, 0)
    cube(v, 36, 43, 9, 14, 2.0, 1)
    return d


def hammer():
    """망치 — 어긋나게 맞물린 두 돌덩이"""
    d = design("hammer", "공허석 망치")
    v = d.vox
    C.pole(v, LOOK, "hammer")
    cube(v, 11, 35, 1, 15, 6.0)
    cube(v, 6, 30, -15, 0, 6.0)
    for y in range(11, 30):  # 두 덩이 사이에서 새는 빛
        v.put(y, 0, 5.75, GLYPH, 3)
    for y0, z0 in ((16, 4), (11, -12)):
        ring(v, y0, y0 + 14, z0, z0 + 8, 6.125)
        for y, z in R(y0 + 1, y0 + 13, z0 + 1, z0 + 7):
            v.put(y, z, 5.0, STONE, 1)
    return d


def shield():
    """방패 — 위에서 내려다본 계단 탑. 층층이 올라가 한가운데 네모 빛"""
    d = design("shield", "공허석 방패")
    v = d.vox
    base = (R(-19, 24, -8, 8) | R(-15, 21, -12, 12) | R(-9, 16, -14, 14))
    slab(v, base, 1.0, x0=1.0)
    for q, (y0, y1, z0, z1) in enumerate(((-13, 18, -9, 9), (-9, 14, -7, 7), (-5, 10, -5, 5))):
        slab(v, R(y0, y1, z0, z1), 1.75 + 0.75 * q, q, x0=1.0)
    ring(v, -2, 7, -3, 3, 3.75, x0=1.0)
    for y, z in R(-1, 6, -2, 2):
        v.put(y, z, 0, STONE, 0, x0=1.0, x1=3.25)
    for pts in ([(16, 0), (20, 0)], [(-16, 0), (-12, 0)]):
        line(v, pts, 1.125, x0=1.0)
    C.hold(v, HIDE, DARK)
    return C.L.lift(d)


def bow():
    """활 — 계단처럼 물러나는 네모 돌 넷씩"""
    d = design("bow", "공허석 활")
    v = d.vox
    for sg in (1, -1):
        for q, (y0, y1, z0, z1, t) in enumerate(((27, 33, 1, 7, 1.0), (20, 29, -3, 3, 1.25), (12, 22, -7, 0, 1.5), (4, 14, -10, -2, 1.75))):
            a, b = (y0, y1) if sg > 0 else (-y1, -y0)
            slab(v, R(a, b, z0, z1), t, 1 if q % 2 else 0, cut=True, bev=1)
        for y0, z0 in ((28, 2), (21, -1), (13, -5)):  # 이음매의 빛
            for z in range(z0, z0 + 3):
                y = y0 if sg > 0 else -y0 - 1
                v.put(y, z, 1.75, GLYPH, 3)
    C.string(d, "#8cdcff", "#ecfcff", 10)
    v.rect(-5, 5, -9, -1, 1.875, DARK)
    v.rect(-3, 3, -5, -1, 2.0, HIDE)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -5, -1, 2.125, CORD, 6)
    return d


def wand():
    """완드 — 검은 돌문. 문 안에 흰 푸른빛 결정"""
    d = design("wand", "공허석 완드")
    v = d.vox
    C.pole(v, LOOK, "wand")
    cube(v, 23, 29, -9, 9, 3.75)
    for a, b in ((-12, -6), (6, 12)):
        cube(v, 28, 54, a, b, 2.75, 1)
        line(v, [(32, (a + b) // 2), (48, (a + b) // 2)], 3.0)
    cube(v, 52, 58, -15, 15, 3.5)
    cube(v, 58, 62, -8, 8, 2.5, 1)
    v.rect(29, 33, -1, 1, 0.75, DARK)
    v.rect(47, 52, -1, 1, 0.75, DARK)
    K.gem(d, 40, 0, 5.6, 2.75, K.gem_mat("#48b8ff", "#84dcff", "#c0f4ff", "#ecfcff", "#ffffff", still=True), emit=14, name="gem")
    return d


def scepter():
    """홀 — 쌓은 돌 셋. 사이사이에서 빛이 샌다"""
    d = design("scepter", "공허석 홀")
    v = d.vox
    C.pole(v, LOOK, "scepter")
    v.rect(26, 62, -2, 2, 2.0, GLYPH, 3)
    cube(v, 27, 36, -6, 6, 6.0)
    cube(v, 37, 50, -9, 9, 9.0, 1)
    ring(v, 40, 47, -4, 4, 9.125)
    for y, z in R(41, 46, -3, 3):
        v.put(y, z, 8.0, STONE, 0)
    cube(v, 51, 59, -5, 5, 5.0)
    cube(v, 60, 65, -3, 3, 3.0, 2)
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (124, 124, 236)
NOTES = {"sword": "검은 돌기둥", "dagger": "계단 발톱", "axe": "구멍 뚫린 돌판", "lance": "오벨리스크", "scythe": "계단 돌날", "hammer": "맞물린 두 덩이", "shield": "계단 탑",
         "bow": "네모 돌 활", "wand": "검은 돌문", "scepter": "쌓은 돌 셋"}
icon = C.icon_maker(np.concatenate([_hx("#0c0c1c", "#1a1a36", "#2a2a54", "#42427e", "#6464b4", "#9494f4", "#c8c8ff"), _steps(4, "#78d8ff", "#c4f2ff", "#ffffff")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
