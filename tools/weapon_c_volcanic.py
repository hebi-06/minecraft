#!/usr/bin/env python3
"""화산암 무기 (일반 · 40렙) — 컨셉 무기 새 디자인 23번 (2026-12-30).

디자인 — 「불 나라의 검붉은 바위」: 용암이 식으며 육각으로 갈라진 바위 (주상절리) 를 그대로 떼어 왔다. 면마다 육각 돌이 맞물려 있고, 틈마다 샛노란 유황 결정이 자랐다.
  · 육각으로 갈라진 검붉은 돌 · 살굿빛으로 갈린 날 · 샛노란 유황 결정. 용암석 (검은 껍질 + 흐르는 용암) · 불꽃 (달군 쇠) 과 갈리게 식은 돌로 — 빛나는 것 없음
방식 · 규칙은 weapon_c_abyss.py 와 같음 (일반이라 면을 더 적게 — 육각은 같은 두께에 색으로만).

  python3 tools/weapon_c_volcanic.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, _hx, _steps, design, grad, lv, metal, sg_pts, zs  # noqa: E402

ROCK = grad("vrock", 12, "#34080e", "#74141a", "#b82a24", "#f05836", "#ffa06c", emit=3)
RIM = grad("vkrim", 7, "#ff9c6c", "#ffc8a0", "#ffeedc", emit=6, edge=False)
DARK = metal("vkdark", "#0c0608", "#1e1014", "#362024", "#54363a", "#7c5656")
SULF = grad("vsulf", 10, "#a88400", "#e4c400", "#fff02c", "#fffba8", emit=6)
SRIM = grad("vsrim", 7, "#fff050", "#fffba8", "#ffffff", emit=9, edge=False)
HIDE = metal("vkhide", "#140c0c", "#281818", "#42282a", "#62403e", "#8a625c")
CORD = grad("vkcord", 10, "#a88400", "#e4c400", "#fff02c", emit=2)
LOOK = C.Look(DARK, ROCK, RIM, SULF, HIDE, CORD, 6, n_plate=12)


def hexa(y, z, R=4.4, oy=0.0, oz=0.0):
    """육각 타일 (세운 육각): → (번호 q, r), 가장자리까지의 거리, 안에서의 자리 (dy, dz)"""
    py, pz = y + 0.5 - oy, z + 0.5 - oz
    q = (math.sqrt(3) / 3 * pz - py / 3) / R
    r = (2.0 / 3 * py) / R
    s = -q - r
    a, b, c = round(q), round(r), round(s)
    da, db, dc = abs(a - q), abs(b - r), abs(c - s)
    if da > db and da > dc:
        a = -b - c
    elif db > dc:
        b = -a - c
    cy, cz = R * 1.5 * b, R * math.sqrt(3) * (a + b / 2.0)
    dy, dz = py - cy, pz - cz
    ap = R * math.sqrt(3) / 2
    d = ap - max(abs(dz), abs(dz * 0.5 + dy * 0.866), abs(dz * 0.5 - dy * 0.866))
    return (a, b), d, (dy, dz)


def tone(i, salt=0):
    return float(K.cell_hash(np.array([i[0] + 60]), np.array([i[1] + 60]), 140 + salt)[0])


def rock(v, cells, g, t=1.0, edge=None, R=4.4, lo=3, hi=8, salt=0, oz=0.0, oy=0.0, snap=None, x0=None):
    """육각으로 갈라진 돌판. snap(y, z) 가 참인 쪽은 육각의 윤곽을 따라 들쭉날쭉. edge = 갈아 낸 날"""
    cells = set(cells)
    if snap:
        near = {(y, z) for y, z in cells}
        add = set()
        for y in range(min(c[0] for c in near) - 6, max(c[0] for c in near) + 7):
            for z in range(min(c[1] for c in near) - 6, max(c[1] for c in near) + 7):
                if (y, z) in cells or not snap(y, z):
                    continue
                i, d, (dy, dz) = hexa(y, z, R, oy, oz)
                c = (int(math.floor(y + 0.5 - dy)), int(math.floor(z + 0.5 - dz)))
                if c in cells:
                    add.add((y, z))
        drop = set()
        for y, z in cells:
            if snap(y, z):
                i, d, (dy, dz) = hexa(y, z, R, oy, oz)
                if (int(math.floor(y + 0.5 - dy)), int(math.floor(z + 0.5 - dz))) not in cells:
                    drop.add((y, z))
        cells = (cells | add) - drop
        cells = set(C.L.main_part(sorted(cells)))
    dist = K.edge_dist(cells)
    for (y, z), k in sorted(dist.items()):
        q = g(y, z)
        i, d, (dy, dz) = hexa(y, z, R, oy, oz)
        if k == 0 and edge and edge(y, z):
            m, a, th = RIM, lv(q, 1, 6), max(0.25, t - 0.75)
        elif d < 0.55:
            m, a, th = ROCK, 0, t
        else:
            h = tone(i, salt)
            up = 1 if dy - dz * 0.6 > R * 0.38 else -1 if dy - dz * 0.6 < -R * 0.42 else 0
            m, a, th = ROCK, max(1, min(11, lv(q, lo, hi) + int(round(3.4 * (h - 0.42))) + up)), t
        if x0 is None:
            v.put(y, z, th, m, a)
        else:
            v.put(y, z, 0, m, a, x0=x0, x1=x0 + th)
    return cells


def sulfur(v, y, z, spec, t=1.0, over=False):
    """유황 결정 다발: spec = [(각, 길이, 폭)]"""
    for a, n, w in spec:
        C.spike(v, y, z, a, n, w, SULF, SRIM, t=t, light=(5, 9), dark=(1, 6), over=over)


def sword():
    """검 — 바위에서 떼어 낸 큰칼. 등은 육각 돌의 윤곽 그대로 울퉁불퉁하다"""
    d = design("sword", "화산암 검")
    v = d.vox
    cells = C.poly_cells([(9, -7), (46, -9), (57, -7), (66, 0.6), (58, 4.6), (44, 7), (9, 7)])
    rock(v, cells, lambda y, z: (y - 9) / 56.0, t=1.25, edge=lambda y, z: z < -4 or y > 57, snap=lambda y, z: z > 0 and 11 < y < 56, salt=1)
    sulfur(v, 9, 5, [(20, 13, 4.4), (48, 11, 4.0)], 1.5, True)
    sulfur(v, 9, -5, [(-24, 9, 3.6)], 1.5, True)
    guard = C.poly_cells([(3, -13), (7, -14), (9, -8), (9, 8), (7, 14), (3, 13)])
    rock(v, guard, lambda y, z: 0.2, t=1.75, R=3.4, salt=2)
    C.hilt(v, LOOK)
    return d


def dagger():
    """단검 — 돌 발톱. 등에 유황 결정"""
    d = design("dagger", "화산암 단검")
    v = d.vox
    pts = [(5.0, 0.0), (10.0, 1.2), (15.0, 0.0), (19.0, -3.6), (21.8, -8.4), (22.2, -14.0)]
    cells = K.band(pts, [3.2, 4.2, 3.8, 2.8, 1.7, 0.4])
    rock(v, cells, lambda y, z: cells.get((y, z), (0.5, 0))[0], t=1.0, edge=lambda y, z: cells[(y, z)][1] > 0 or cells[(y, z)][0] > 0.8, R=3.0, lo=4, hi=9, salt=3)
    sulfur(v, 9, 3, [(34, 9, 3.4), (66, 7, 3.0)], 0.75)
    v.rect(2, 6, -5, 5, 1.25, ROCK, 3)
    v.rect(5, 6, -5, 5, 1.25, ROCK, 6)
    K.grip(v, -3, 2, HIDE, CORD, DARK, 0.625, 3, 6)
    v.rect(-6, -3, -2, 2, 0.875, DARK)
    return d


def axe():
    """도끼 — 육각 돌판 도끼"""
    d = design("axe", "화산암 도끼")
    v = d.vox
    C.pole(v, LOOK, "axe")
    head = C.poly_cells([(31, -1), (34, -9), (41, -14), (52, -16.6), (45, -23.4), (35, -27.4), (23.5, -28.6), (12, -27.4), (2, -23.4), (-5, -16.6), (6, -14), (13, -9), (16, -1)])
    rock(v, head, lambda y, z: -z / 27.0, t=1.25, edge=lambda y, z: z < -16, R=4.8, salt=4)
    back = C.poly_cells([(31, 2), (32, 8), (28, 12), (19, 12), (15, 8), (16, 2)])
    rock(v, back, lambda y, z: 0.3, t=2.0, R=4.0, salt=5)
    v.rect(14, 33, -3, 3, 1.75, DARK)
    sulfur(v, 32, 2, [(8, 13, 4.6), (36, 10, 4.0), (-20, 9, 3.6)], 1.25)
    sulfur(v, 23.5, 11, [(74, 9, 4.0), (104, 8, 3.6)], 1.25)
    return d


def lance():
    """창 — 육각 돌기둥을 깎은 창. 목에 유황 결정이 꽃처럼 피었다"""
    d = design("lance", "화산암 창")
    v = d.vox
    C.pole(v, LOOK, "lance")
    cells = C.poly_cells([(27, -4.4), (36, -8.4), (68, 0), (36, 8.4), (27, 4.4)])
    rock(v, cells, lambda y, z: (y - 27) / 40.0, t=1.5, edge=lambda y, z: y > 34, R=4.6, salt=6, oy=2.0)
    for sg in (1, -1):
        sulfur(v, 26, 3 * sg, [(34 * sg, 14, 4.4), (66 * sg, 11, 4.0), (104 * sg, 9, 3.6)], 1.25)
    v.rect(17, 28, -4, 4, 2.0, DARK)
    rock(v, {(y, z) for y in range(20, 26) for z in range(-5, 5)}, lambda y, z: 0.3, t=2.25, R=3.2, salt=7)
    return d


def scythe():
    """낫 — 등이 육각으로 떨어져 나간 바위 초승달"""
    d = design("scythe", "화산암 낫")
    v = d.vox
    C.pole(v, LOOK, "scythe")
    pts = [(38.0, -1.0), (41.0, -11.0), (38.6, -21.0), (31.2, -29.6), (20.8, -35.4), (9.4, -38.0)]
    cells = K.band(pts, [5.2, 6.0, 5.8, 4.6, 2.9, 0.5])
    full = rock(v, cells, lambda y, z: cells.get((y, z), (0.4, 0))[0], t=1.25, edge=lambda y, z: (y, z) in cells and (cells[(y, z)][1] > 0.2 or cells[(y, z)][0] > 0.8), R=4.4, salt=8,
                snap=lambda y, z: y + 0.55 * z > 24 and z > -27)
    del full
    sulfur(v, 42, 0, [(6, 14, 4.8), (34, 12, 4.2), (62, 11, 4.0), (-26, 9, 3.6)], 1.25)
    v.rect(31, 44, -4, 4, 1.875, DARK)
    rock(v, {(y, z) for y in range(34, 42) for z in range(-5, 6)}, lambda y, z: 0.3, t=2.125, R=3.6, salt=9)
    return d


def hammer():
    """망치 — 돌기둥 다발. 길이가 다른 육각 기둥 여섯을 눕혀 묶었다"""
    d = design("hammer", "화산암 망치")
    v = d.vox
    C.pole(v, LOOK, "hammer")
    for i, (y0, a, b, x) in enumerate(((8, -11, 12, 4.0), (12, -15, 14, 5.5), (16, -13, 17, 6.0), (20, -17, 13, 6.0), (24, -12, 15, 5.0), (28, -9, 10, 3.0))):
        for y in range(y0, y0 + 4):
            for z in range(a, b):
                k = y - y0
                end = z in (a, b - 1)
                v.put(y, z, x - (0.5 if k in (0, 3) else 0), RIM if end else ROCK, 2 if end else max(0, min(11, 4 + (i * 5) % 3 + (2 if k == 3 else -3 if k == 0 else 0))))
    v.rect(9, 31, -4, 4, 6.5, DARK)
    for y in (12, 20, 28):
        v.rect(y, y + 1, -4, 4, 6.75, SULF, 6)
    sulfur(v, 31, 5, [(16, 11, 4.2), (44, 9, 3.6)], 1.75)
    sulfur(v, 31, -5, [(-18, 9, 3.8)], 1.75)
    v.rect(5, 9, -2, 2, 1.75, DARK)
    return d


def shield():
    """방패 — 육각 돌 방패. 큰 육각 돌 여남은 개가 높낮이를 달리하며 맞물렸다"""
    d = design("shield", "화산암 방패")
    v = d.vox
    R, cy = 5.4, 2.0
    for (y, z), k in K.edge_dist(C.poly_cells([(21, -12), (21, 12), (4, 13), (-8, 9), (-19, 1), (-19, -1), (-8, -9), (4, -13)])).items():  # 뒤판
        v.put(y, z, 0, SULF if k == 0 else DARK, 4 if k == 0 else 0, x0=1.0, x1=1.625)
    tiles = {}
    for y in range(-24, 30):
        for z in range(-18, 18):
            i, dd, (dy, dz) = hexa(y, z, R, cy, 0.0)
            tiles.setdefault(i, []).append((y, z, dd, dy, dz))
    for i, cs in tiles.items():
        yc, zc = R * 1.5 * i[1], R * math.sqrt(3) * (i[0] + i[1] / 2.0)
        if abs(zc) > 9.8 or abs(yc) > 17 or (yc < -15 and abs(zc) > 6):  # 위에서부터 셋 · 둘 · 셋 · 둘 · 하나
            continue
        h = tone(i, 11)
        x = 2.25 + 0.5 * int(h * 3)
        for y, z, dd, dy, dz in cs:
            if dd < 0:
                continue
            up = dy - dz * 0.6
            if dd < 0.8:
                v.put(y, z, 0, ROCK, 0, x0=1.0, x1=x - 0.5)
            elif dd < 1.7 and up > 1.2:
                v.put(y, z, 0, RIM, 1 + int(h * 2), x0=1.0, x1=x)
            else:
                v.put(y, z, 0, ROCK, max(1, min(11, 5 + int(round(4 * (h - 0.4))) + (1 if up > 1.6 else -1 if up < -1.6 else 0))), x0=1.0, x1=x)
    for y0, z0, a, n, w, x in ((-4, -6, -46, 11, 5.0, 3.5), (-4, -6, 50, 10, 5.0, 3.5), (-5, -6, 10, 15, 6.6, 4.5), (9, 8, 34, 9, 4.6, 3.5), (8, 8, -20, 13, 6.0, 4.5)):  # 틈에서 자란 굵은 유황 기둥 (면 셋 + 뾰족한 끝)
        r = math.radians(a)
        u, m = (math.cos(r), math.sin(r)), (-math.sin(r), math.cos(r))
        P = lambda q, h: (y0 + u[0] * q + m[0] * h, z0 + u[1] * q + m[1] * h)  # noqa: E731
        for y, z in C.poly_cells([P(0, -w / 2), P(n * 0.6, -w / 2), P(n, -w * 0.06), P(n * 0.6, w / 2), P(0, w / 2)]):
            dy, dz = y + 0.5 - y0, z + 0.5 - z0
            q, h = (dy * u[0] + dz * u[1]) / n, (dy * m[0] + dz * m[1]) / w
            v.put(y, z, 0, SRIM if q > 0.62 and h < 0 else SULF, 5 if q > 0.62 and h < 0 else 7 if q > 0.62 else 9 if h < -0.18 else 5 if h < 0.2 else 1, x0=1.0, x1=x - (0.5 if abs(h) > 0.36 or q > 0.8 else 0))
    C.hold(v, HIDE, DARK)
    return C.L.lift(d)


def bow():
    """활 — 바위 활. 앞쪽에 유황 결정이 돋았다"""
    d = design("bow", "화산암 활")
    v = d.vox
    for sg in (1, -1):
        p, cells = C.limb(sg, hws=(3.0, 3.7, 3.4, 2.7, 1.9, 0.5))
        for g0, n in ((0.26, 10), (0.42, 9), (0.58, 7)):
            y, z, a = C.along(p, g0, side=1.8 * sg)
            sulfur(v, y, z, [(a - 44 * sg, n, 3.8)], 0.75)
        rock(v, cells, lambda y, z: cells.get((y, z), (0.5, 0))[0], t=1.0, edge=lambda y, z: cells[(y, z)][1] * sg > 0.3 or cells[(y, z)][0] > 0.85, R=3.4, lo=4, hi=9, salt=12)
    C.string(d, "#e4c400", "#fffba8")
    v.rect(-5, 5, -8, -1, 1.375, DARK)
    v.rect(-3, 3, -5, -1, 1.5, HIDE)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -5, -1, 1.625, CORD, 6)
    sulfur(v, 0, -7, [(-60, 9, 4.0), (-92, 10, 4.2), (-124, 9, 4.0)], 1.0)
    return d


def cluster(v, spec, base=ROCK):
    """선 돌기둥들 (두께 · 칸 자리에 네모 기둥): spec = [(x, z, 반폭, y0, y1, 단)]"""
    for x, z, w, y0, y1, a in spec:
        v.rect(y0, y1 - 1, z - w, z + w, 0, base, a, x0=x - w, x1=x + w)
        v.rect(y0, y1 - 1, z - w, z - w + 1, 0, base, max(0, a - 3), x0=x - w, x1=x + w)
        v.rect(y1 - 1, y1, z - w, z + w, 0, RIM, 1 + a // 4, x0=x - w, x1=x + w)


def wand():
    """완드 — 돌기둥 왕관. 가운데에 큰 유황 결정"""
    d = design("wand", "화산암 완드")
    v = d.vox
    C.pole(v, LOOK, "wand")
    C.octo(v, 24, 4, 6, ROCK, 2)
    C.octo(v, 28, 3, 8, ROCK, 4)
    cluster(v, [(6, 0, 2, 30, 41, 5), (-6, 0, 2, 30, 44, 6), (4, 6, 2, 30, 46, 6), (-4, 6, 2, 30, 39, 4), (4, -6, 2, 30, 38, 4), (-4, -6, 2, 30, 47, 6), (0, 9, 2, 29, 43, 5), (0, -9, 2, 29, 41, 5)])
    for a, n, w in ((0, 27, 7.0), (26, 18, 5.0), (-26, 17, 5.0)):
        C.spike(v, 32, 0, a, n, w, SULF, SRIM, t=2.0 if a == 0 else 1.25, light=(5, 9), dark=(1, 6))
    v.rect(20, 24, -3, 3, 2.0, DARK)
    return d


def scepter():
    """홀 — 주상절리. 높이가 다른 육각 기둥 다발이 솟았다"""
    d = design("scepter", "화산암 홀")
    v = d.vox
    C.pole(v, LOOK, "scepter")
    C.octo(v, 26, 3, 5, ROCK, 1)
    C.octo(v, 29, 3, 7, ROCK, 3)
    cluster(v, [(0, 0, 3, 30, 60, 7), (6, 0, 2, 31, 47, 5), (-6, 0, 2, 31, 51, 6), (3, 5, 2, 31, 53, 6), (-3, 5, 2, 31, 44, 4), (3, -5, 2, 31, 42, 4), (-3, -5, 2, 31, 55, 6), (0, 9, 2, 30, 41, 5), (0, -9, 2, 30, 46, 5)])
    sulfur(v, 34, 9, [(40, 11, 4.0), (72, 9, 3.6)], 1.25)
    sulfur(v, 34, -9, [(-44, 10, 4.0), (-78, 8, 3.6)], 1.25)
    v.rect(33, 35, -10, 10, 7.0, DARK)
    v.rect(35, 36, -10, 10, 7.0, SULF, 5)
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (230, 110, 76)
NOTES = {"sword": "육각 바위 큰칼", "dagger": "돌 발톱", "axe": "육각 돌판 도끼", "lance": "유황 꽃 창", "scythe": "바위 초승달", "hammer": "돌기둥 다발", "shield": "육각 돌 방패",
         "bow": "바위 활", "wand": "유황 왕관", "scepter": "주상절리"}
icon = C.icon_maker(np.concatenate([_hx("#0c0608", "#1e1014", "#362024"), _steps(8, "#2c0a0c", "#601a18", "#9c3222", "#d85c38", "#ffc8a0"), _hx("#a88400", "#e4c400", "#fff02c", "#fffba8")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
