#!/usr/bin/env python3
"""룬 무기 (고귀 · 30렙) — 컨셉 무기 새 디자인 4번 (2026-12-30).

디자인 — 「조각난 룬석」: 오래된 룬석이 조각조각 깨졌는데, 새겨진 룬 글자의 힘이 조각을 허공에 붙잡아 무기 꼴을 이룬다.
  · 떠 있는 두툼한 석판 조각 · 조각 사이로 비치는 민트빛 힘줄 · 조각마다 새긴 큰 룬 글자 · 청동 고리와 물림쇠
  종류마다: 검 = 네 조각 석판 검 · 단검 = 갈라진 발톱 · 도끼 = 룬 원이 새겨진 석판 · 창 = 떠 있는 오벨리스크 · 낫 = 다섯 조각 초승달 · 망치 = 모서리가 떨어져 나간 거석 ·
  방패 = 비석 · 활 = 돌마디 활 · 완드 = 수정을 도는 석판 · 홀 = 큰 룬 글자.
방식 · 규칙은 weapon_c_abyss.py 와 같음.

  python3 tools/weapon_c_rune.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, L, _hx, _steps, design, flow, grad, lv, metal, pulse, sg_pts  # noqa: E402

STONE = grad("stone", 12, "#272e3a", "#414b5c", "#5f6b7d", "#808d9e", "#a4b0bb", "#c8d2d6", "#e6eeea", emit=1)
EDGE = grad("stoneedge", 7, "#a8c8c0", "#c8e2d6", "#e0f4e8", "#f2fcf4", emit=8, edge=False)
BRONZE = metal("bronze", "#2b1507", "#5c3413", "#97602a", "#cf9446", "#f4cc7e")
WRAP = metal("wrap", "#0e1014", "#1d2129", "#30363f", "#495160", "#6c7686")
CORD = grad("rcord", 10, "#4a2810", "#7c4a1e", "#b47a34", "#e2b060", emit=1)
RUNE = pulse("rune", "#17b48c", "#2fe6b4", "#86ffdc", "#e2fff4", lo=0.6)
FORCE = flow("force", "#0f8a72", "#22d6a6", "#78ffd8", "#e6fff6", lam=14, noise=0.12)
SEAM = grad("seam", 5, "#1cc49a", "#4cf0c4", "#a4ffe2", emit=14, edge=False)
CRYSTAL = K.gem_mat("#0c7a66", "#1fc498", "#5cf4cc", "#bcffe8", "#ffffff")
PEBBLE = K.gem_mat("#3a4454", "#657284", "#93a0ae", "#c0cacf", "#eef4f0", still=True)
LOOK = C.Look(BRONZE, STONE, EDGE, FORCE, WRAP, CORD, 5, n_plate=12)

GLYPH = {  # 5 × 7 룬 글자
    "R": ["###..", "#..#.", "#..#.", "###..", "#.#..", "#..#.", "#...#"],
    "T": ["..#..", ".###.", "#.#.#", "..#..", "..#..", "..#..", "..#.."],
    "Z": ["#.#.#", "#.#.#", ".###.", "..#..", "..#..", "..#..", "..#.."],
    "O": ["..#..", ".#.#.", "#...#", ".#.#.", "..#..", ".#.#.", "#...#"],
    "D": ["#...#", "##.##", "#.#.#", "#.#.#", "#.#.#", "##.##", "#...#"],
    "TH": ["#....", "##...", "#.#..", "#..#.", "#.#..", "##...", "#...."],
    "S": ["#....", "##...", "#.#..", "..#..", "..#.#", "...##", "....#"],
    "L": ["#....", "##...", "#.#..", "#..#.", "#....", "#....", "#...."],
    "E": ["..#..", "..##.", "..#.#", "..#..", "#.#..", ".##..", "..#.."],
}
SMALL = {  # 3 × 5
    "T": [".#.", "###", ".#.", ".#.", ".#."],
    "R": ["##.", "#.#", "##.", "#.#", "#.#"],
    "S": ["#..", "##.", ".#.", ".##", "..#"],
    "L": ["#..", "##.", "#.#", "#..", "#.."],
    "Z": ["#.#", "###", ".#.", ".#.", ".#."],
}


# ------------------------------------------------------------ 모양


def _h(a, b, salt):
    return float(K.cell_hash(np.array([int(a)]), np.array([int(b)]), salt)[0])


def put(v, y, z, t, mat, aux, base=None):
    if base is None:
        v.put(y, z, t, mat, aux)
    else:
        v.put(y, z, 0, mat, aux, x0=base[0], x1=base[1] + t)


def glyph(v, y_top, zc, ch, ph=0, small=False, mat=None):
    """새긴 룬 글자 (찬 칸만 칠함) — y_top 줄에서 아래로, 가운데 zc"""
    art = (SMALL if small else GLYPH)[ch]
    w = len(art[0])
    for r, line in enumerate(art):
        for c, s in enumerate(line):
            y, z = y_top - r, zc - w // 2 + c
            if s == "#" and v.has(y, z):
                v.paint(y, z, mat or RUNE, ph)


def slab(v, cells, t=1.25, edge=None, cut=None, g0=None, g1=None, lo=2, hi=9, salt=0, base=None, shift=(0, 0), bevel=0.375):
    """석판 조각: 큰 면은 거의 고르고 (큼직한 얼룩 한 단), 모서리는 깎여 밝음. edge(y, z) 인 가장자리 = 날, cut 에 든 칸 = 깨진 면 (빛)"""
    S = set(cells)
    dist = K.edge_dist(S)
    ys = [c[0] for c in S]
    y0 = min(ys) if g0 is None else g0
    y1 = max(ys) if g1 is None else g1
    for (y, z), k in sorted(dist.items()):
        g = (y - y0) / max(1.0, float(y1 - y0))
        a = lv(g, lo, hi)
        h = _h(math.floor((y + 0.35 * z) / 5.0), math.floor(z / 6.0), salt + 3)
        yy, zz = y + shift[0], z + shift[1]
        if k == 0 and cut and (y, z) in cut:
            put(v, yy, zz, t - 0.5, SEAM, lv(g, 1, 3), base)
        elif k == 0 and edge and edge(y, z):
            put(v, yy, zz, 0.375, EDGE, lv(g, 1, 6), base)
        elif k == 0:
            up = (y + 1, z) not in S or (y, z - 1) not in S
            put(v, yy, zz, t - bevel, STONE, min(11, a + 4) if up else max(0, a - 2), base)
        else:
            put(v, yy, zz, t, STONE, max(0, min(11, a + (1 if h > 0.72 else -1 if h < 0.24 else 0))), base)
    return {(y + shift[0], z + shift[1]) for y, z in S}


def shatter(v, cells, cuts, shifts, t=1.25, edge=None, salt=0, lo=2, hi=10, **kw):
    """한 덩이를 비스듬한 금 (y, 기울기) 으로 갈라 조각마다 shifts 만큼 띄움"""
    S = set(cells)
    parts = [set() for _ in range(len(cuts) + 1)]
    for y, z in S:
        parts[sum(1 for c, s in cuts if y + 0.5 > c + s * (z + 0.5))].add((y, z))
    ys = [c[0] for c in S]
    out = []
    for i, P in enumerate(parts):
        cut = {c for c in P if any((c[0] + dy, c[1] + dz) in S and (c[0] + dy, c[1] + dz) not in P for dy, dz in C.NEAR)}
        out.append(slab(v, P, t, edge, cut, min(ys), max(ys), lo, hi, salt + i, shift=shifts[i], **kw))
    return out


def force(v, pts, hw=0.6, t=0.375):
    """조각 사이를 잇는 힘줄 (석판보다 먼저 그림)"""
    for y, z in K.band(pts, [hw] * len(pts)):
        v.put(y, z, t, FORCE, 0)


def pebbles(d, bits):
    """떠 있는 잔돌: (y, z, 크기[, x])"""
    for b in bits:
        K.gem(d, b[0], b[1], b[2], 0.35 + 0.35 * b[2], PEBBLE, x=b[3] if len(b) > 3 else 0.0, emit=2, name="pebble")


def collar(v, y0, y1, hz, t=1.5):
    """청동 물림쇠: 위아래 두 줄이 도드라짐"""
    v.rect(y0, y1, -hz, hz, t, BRONZE)
    for y in (y0, y1 - 1):
        v.rect(y, y + 1, -hz - 1, hz + 1, t + 0.25, BRONZE)


def foot(d, y, r=2.6):
    """자루 끝: 청동 갓 아래에 떠 있는 룬돌"""
    v = d.vox
    v.rect(y - 2, y, -2, 2, 1.0, BRONZE)
    v.rect(y - 3, y - 2, -1, 1, 0.5, FORCE, 0)
    K.gem(d, y - 3.4 - r, 0, r, 1.0, PEBBLE, emit=2, name="foot")
    K.gem(d, y - 3.4 - r, 0, r * 0.42, 1.2, CRYSTAL, name="core")


# ------------------------------------------------------------ 종류


def sword():
    """검 — 네 조각으로 갈라진 석판 검. 조각마다 큰 룬이 새겨져 있고, 금 사이로 힘줄이 비친다. 코등이 양쪽의 돌도 떠 있다"""
    d = design("sword", "룬 검")
    v = d.vox
    cells = C.poly_cells([(10, -6.6), (40, -7.6), (51, -4.6), (56, 0.4), (49, 6.4), (10, 6.4)])
    force(v, [(9, 0), (58, 0)], 1.1, 0.5)
    for z in (-4, 3):
        force(v, [(14, z + 0.5), (52, z + 0.5)], 0.45, 0.25)
    shatter(v, cells, [(20, 0.4), (31.4, -0.34), (42, 0.4)], [(0, 0), (2, 1), (4, -1), (6, 0)], t=1.25, edge=lambda y, z: True, salt=1, lo=4, hi=11)
    glyph(v, 17, 0, "R", 0)
    glyph(v, 30, 1, "T", 3)
    glyph(v, 43, -1, "D", 6)
    glyph(v, 56, 0, "Z", 9)
    collar(v, 5, 9, 4)
    K.gem(d, 7, 0, 3.0, 2.25, CRYSTAL, name="core")
    for sg in (1, -1):
        slab(v, C.poly_cells(sg_pts([(5, 6.4), (9, 6.4), (11, 12.6), (7, 15.4), (3, 12.0)], sg)), 1.25, salt=20 + sg, lo=4, hi=9)
        for z in range(5, 7):
            v.rect(6, 8, z if sg > 0 else -1 - z, (z if sg > 0 else -1 - z) + 1, 0.375, FORCE, 0)
        glyph(v, 9, 10 * sg - (1 if sg < 0 else 0), "L" if sg > 0 else "S", 4, small=True)
    pebbles(d, ((24, 11, 1.7), (36, -11, 1.5), (47, 9, 1.3), (30, -10.4, 0.9)))
    C.grip(v, LOOK, -6, 4)
    foot(d, -6)
    return d


def dagger():
    """단검 — 갈라진 발톱. 돌 발톱이 세 조각으로 끊겨 떠 있다"""
    d = design("dagger", "룬 단검")
    v = d.vox
    path = [(5.0, 0.0), (10.0, 1.0), (15.0, -0.2), (19.0, -3.8), (21.6, -8.6), (22.0, -13.6)]
    cells = K.band(path, [3.0, 3.8, 3.5, 2.7, 1.6, 0.4])
    force(v, path[:-1], 0.7, 0.375)
    gaps = ((0.32, 0.38), (0.6, 0.655))
    parts = [set(), set(), set()]
    for c, (g, u) in cells.items():
        g2 = g + 0.05 * u
        if any(a <= g2 < b for a, b in gaps):
            continue
        parts[sum(1 for a, b in gaps if g2 >= b)].add(c)
    for i, P in enumerate(parts):
        cut = {c for c in P if any((c[0] + dy, c[1] + dz) in cells and (c[0] + dy, c[1] + dz) not in P for dy, dz in C.NEAR)}
        slab(v, P, 1.125, edge=lambda y, z: cells[(y, z)][1] > 0 or cells[(y, z)][0] > 0.7, cut=cut, g0=4, g1=22, lo=5, hi=11, salt=30 + i)
    glyph(v, 10, 1, "R", 0, small=True)
    glyph(v, 17, -1, "S", 4, small=True)
    collar(v, 2, 5, 3, 1.0)
    K.gem(d, 3.6, 0, 2.2, 1.6, CRYSTAL, name="core")
    pebbles(d, ((12, 7, 1.4), (17, 4.4, 1.0), (8, -6, 1.0)))
    K.grip(v, -3, 2, WRAP, CORD, BRONZE, 0.625, 3, 5)
    v.rect(-5, -3, -2, 2, 0.875, BRONZE)
    K.gem(d, -7.4, 0, 2.0, 0.875, PEBBLE, emit=2, name="foot")
    return d


def axe():
    """도끼 — 룬 원이 새겨진 석판. 날은 석판에서 떨어져 나가 앞에 떠 있고, 뒤에는 무게추 돌이 맴돈다"""
    d = design("axe", "룬 도끼")
    v = d.vox
    C.haft(v, LOOK, -11, 38, rings=(-11, 8, 37), wrap=(-7, 7))
    for y in (16, 23, 30):
        force(v, [(y + 0.5, 3), (y + 0.5, -22)], 0.9, 0.5)
        force(v, [(y + 0.5, 3), (y + 0.5, 9)], 0.6, 0.375)
    slab(v, C.poly_cells([(33, 4), (34, -4), (40, -14.4), (7, -14.4), (13, -4), (14, 4)]), 1.625, salt=41, lo=3, hi=9, g0=2, g1=44)
    blade = C.poly_cells([(39, -16.6), (43, -14.6), (50, -9.6), (47, -18), (41, -23.4), (32, -26.6), (23.5, -27.4), (15, -26.6), (6, -23.4), (0, -18), (-3, -9.6), (4, -14.6), (8, -16.6)])
    slab(v, blade, 1.125, edge=lambda y, z: z < -18 or y > 43 or y < 4, cut={c for c in blade if c[1] >= -18 and (c[0], c[1] + 1) not in blade and 7 < c[0] < 40}, salt=44, lo=4, hi=11, g0=0, g1=46)
    back = C.poly_cells([(31, 8), (29, 14.6), (18, 14.6), (16, 8)])
    slab(v, back, 1.375, cut={c for c in back if c[1] == 8 and 17 < c[0] < 30}, salt=47, lo=3, hi=8)
    cy, cz = 23.5, -5.5  # 룬 원
    for y in range(10, 38):
        for z in range(-16, 6):
            r = max(abs(y + 0.5 - cy), abs(z + 0.5 - cz), (abs(y + 0.5 - cy) + abs(z + 0.5 - cz)) * 0.72)
            if 6.9 <= r < 7.9 and v.has(y, z):
                v.paint(y, z, RUNE, int(6 + 6 * math.atan2(z + 0.5 - cz, y + 0.5 - cy) / math.pi) % 12)
    glyph(v, 26, -6, "O", 0)
    for y, z, ch in ((35, -22, "S"), (25, -23, "T"), (15, -22, "L")):
        glyph(v, y, z, ch, 5, small=True)
    glyph(v, 26, 11, "R", 8, small=True)
    collar(v, 9, 12, 2, 1.5)
    pebbles(d, ((44, -9, 1.6), (42, 6, 1.8), (5, -10, 1.4), (10, 10, 1.3), (47, -15, 1.0)))
    foot(d, -11)
    return d


def lance():
    """창 — 떠 있는 오벨리스크. 세 토막으로 끊긴 돌기둥이 창끝이 되고, 룬돌들이 그 둘레를 돈다"""
    d = design("lance", "룬 창")
    v = d.vox
    C.haft(v, LOOK, -17, 24, rings=(-17, -8, 7, 14), wrap=(-7, 7))
    force(v, [(22, 0), (57, 0)], 1.1, 0.625)
    cells = C.poly_cells([(27, -4.2), (31, -6.4), (44, -5.2), (56, 0), (44, 5.2), (31, 6.4), (27, 4.2)])
    shatter(v, cells, [(37, 0.34), (46, -0.34)], [(0, 0), (3, 0), (6, 0)], t=2.0, edge=lambda y, z: y > 31, salt=51, lo=5, bevel=0.75)
    glyph(v, 36, 0, "T", 0)
    glyph(v, 47, 0, "L", 4, small=True)
    collar(v, 19, 24, 3, 1.75)
    K.gem(d, 21.5, 0, 2.8, 2.5, CRYSTAL, name="core")
    for sg in (1, -1):
        slab(v, C.poly_cells(sg_pts([(22, 6.6), (27, 9.0), (39, 13.0), (30, 14.6), (22, 11.0)], sg)), 1.125, edge=lambda y, z: abs(z) > 11 or y > 34, salt=55 + sg, lo=3, hi=10)
        for z in range(4, 8):
            v.put(24, z if sg > 0 else -1 - z, 0.375, FORCE, 0)
        glyph(v, 29, 11 * sg - (1 if sg < 0 else 0), "S" if sg > 0 else "R", 7, small=True)
    pebbles(d, ((45, 10, 1.6), (50, -8.6, 1.4), (17, 9, 1.4), (15, -8, 1.2), (57, 6, 1.0)))
    foot(d, -17)
    return d


def scythe():
    """낫 — 다섯 조각 초승달. 끝으로 갈수록 조각이 작아지고 틈이 벌어진다. 이음매는 청동 고리 속의 룬돌"""
    d = design("scythe", "룬 낫")
    v = d.vox
    C.haft(v, LOOK, -21, 42, rings=(-21, -9, 8, 20, 41), wrap=(-8, 8))
    path = [(38.0, -3.0), (41.0, -11.0), (38.6, -20.6), (31.0, -29.2), (20.8, -35.4), (10.0, -38.0)]
    cells = K.band(path, [6.0, 6.4, 5.8, 4.6, 2.9, 0.5])
    force(v, path[:-1], 1.0, 0.5)
    gaps = ((0.2, 0.235), (0.4, 0.44), (0.6, 0.645), (0.78, 0.83))
    parts = [set() for _ in range(5)]
    for c, (g, u) in cells.items():
        g2 = g + 0.03 * u
        if any(a <= g2 < b for a, b in gaps):
            continue
        parts[sum(1 for a, b in gaps if g2 >= b)].add(c)
    for i, P in enumerate(parts):
        cut = {c for c in P if any((c[0] + dy, c[1] + dz) in cells and (c[0] + dy, c[1] + dz) not in P for dy, dz in C.NEAR)}
        slab(v, P, 1.25, edge=lambda y, z: cells[(y, z)][1] > 0.1 or cells[(y, z)][0] > 0.86, cut=cut, g0=70 - 16 * i, g1=70 - 16 * i + 1, lo=5 + i, hi=5 + i, salt=60 + i, shift=((0, 0), (1, 0), (0, 0), (0, -1), (0, -1))[i])
    glyph(v, 44, -7, "TH", 0)
    glyph(v, 45, -15, "T", 3)
    glyph(v, 38, -24, "R", 6, small=True)
    glyph(v, 29, -32, "S", 9, small=True)
    slab(v, C.poly_cells([(45, 3.4), (43, 9), (36, 11.6), (34, 6.4), (38, 3.4)]), 1.25, salt=68, lo=3, hi=8)  # 뒤에 뜬 추
    glyph(v, 41, 7, "L", 5, small=True)
    collar(v, 34, 43, 3, 1.75)
    K.gem(d, 38.5, 0, 3.6, 2.5, CRYSTAL, name="core")
    pebbles(d, ((50, -9, 1.7), (48, -20, 1.4), (38, -33, 1.3), (49, 4, 1.2), (30, 8, 1.3)))
    foot(d, -21)
    return d


def hammer():
    """망치 — 거석. 모서리 여덟이 떨어져 나가 떠 있는 돌덩이, 면마다 큰 룬이 새겨졌다"""
    d = design("hammer", "룬 망치")
    v = d.vox
    C.haft(v, LOOK, -13, 13, rings=(-6, 6), wrap=(-5, 5))
    yc, hy, hz, hx = 18.5, 8.5, 13, 5.0
    for y in range(10, 27):
        for z in range(-13, 13):
            dy, dz = abs(y + 0.5 - yc), abs(z + 0.5)
            corner = (dy - (hy - 6)) + (dz - (hz - 6))
            if corner > 6.0:  # 떨어져 나간 모서리
                continue
            x = hx - (0.5 if dy > hy - 1 or dz > hz - 1 else 0)
            face = STONE
            a = lv((y - 10) / 16.0, 3, 8) + (1 if _h((y + z // 3) // 5, z // 6, 71) > 0.7 else 0)
            seam = corner > 5.0
            v.put(y, z, round(x * 2) / 2.0, SEAM if seam else face, 1 if seam else min(11, a + (2 if dy > hy - 1 and y > yc else 0)))
    for sy in (1, -1):  # 떠 있는 모서리 돌
        for sz in (1, -1):
            pts = [(yc + sy * 3.6, sz * 15.0), (yc + sy * 10.6, sz * 15.0), (yc + sy * 10.6, sz * 8.0)]
            P = C.poly_cells(pts)
            n = {(1, 1): (-1, -1), (1, -1): (-1, 1), (-1, 1): (1, -1), (-1, -1): (1, 1)}[(sy, sz)]
            slab(v, P, 4.25, cut={c for c in P if (c[0] + n[0], c[1]) not in P and (c[0], c[1] + n[1]) not in P}, salt=74 + sy + sz, lo=6 if sy > 0 else 3, hi=9 if sy > 0 else 5)
    for y in range(9, 28):  # 청동 띠
        dy = abs(y + 0.5 - yc)
        for z in (-5, -4, 3, 4):
            v.put(y, z, hx + 0.5 if dy < 9 else hx - 0.5, BRONZE)
    glyph(v, 22, 0, "D", 0)
    for sg in (1, -1):
        glyph(v, 21, 9 * sg - (1 if sg < 0 else 0), "T" if sg > 0 else "R", 4, small=True)
        z = 12 if sg > 0 else -13  # 타격면의 룬 (앞뒤 끝 면에 두께 방향으로 새김)
        art = GLYPH["Z"]
        for r, line in enumerate(art):
            for c, s in enumerate(line):
                if s == "#":
                    v.put(22 - r, z, 0, RUNE, 6, x0=(c - 2.5) * 1.25, x1=(c - 1.5) * 1.25)
    collar(v, 6, 9, 2, 1.75)
    pebbles(d, ((31, 0, 1.8), (30, -9, 1.3), (32, 8, 1.4), (6, 10, 1.2), (6.6, -11, 1.3)))
    foot(d, -13)
    return d


def shield():
    """방패 — 비석. 룬 원이 새겨진 오래된 비석이 세 조각으로 갈라져 있고, 아래는 청동 물림쇠가 받친다"""
    d = design("shield", "룬 방패")
    v = d.vox
    B = (1.0, 1.75)
    cells = C.poly_cells([(24, 0), (17, 9.0), (15, 12.0), (-8, 12.0), (-12, 8.4), (-18, 0), (-12, -8.4), (-8, -12.0), (15, -12.0), (17, -9.0)])
    parts = [set(), set(), set()]
    for y, z in cells:
        q1 = (y + 0.5) - 13.5 - 0.62 * (z + 0.5)  # 오른쪽 위 조각
        q2 = (y + 0.5) + 7.4 - 0.8 * -(z + 0.5)  # 왼쪽 아래 조각
        parts[1 if q1 > 0 and z < 6 else 2 if q2 < 0 else 0].add((y, z))
    for y, z in cells:
        v.put(y, z, 0, FORCE, 0, x0=1.0, x1=1.375)
    for y, z in C.border(cells):
        v.erase(y, z)
    shifts = [(0, 0), (1, -1), (-1, -1)]
    for i, P in enumerate(parts):
        cut = {c for c in P if any((c[0] + dy, c[1] + dz) in cells and (c[0] + dy, c[1] + dz) not in P for dy, dz in C.NEAR)}
        slab(v, P, 0.375, cut=cut, g0=-17, g1=22, lo=3, hi=9, salt=80 + i, base=B, shift=shifts[i], bevel=0.25)
    cy, cz = 2.5, 0.0
    for y in range(-10, 16):
        for z in range(-12, 12):
            dy, dz = abs(y + 0.5 - cy), abs(z + 0.5 - cz)
            r = max(dy, dz, (dy + dz) * 0.73)
            if 7.6 <= r < 8.6 and v.has(y, z):
                v.paint(y, z, RUNE, int(6 + 6 * math.atan2(z + 0.5, y + 0.5 - cy) / math.pi) % 12)
    big = ["....#....", "...###...", "..#.#.#..", ".#..#..#.", "#...#...#", "....#....", "....#....", "....#....", "....#...."]  # 티르의 룬 (큰 글자)
    for r, line in enumerate(big):
        for c, s in enumerate(line):
            y, z = 6 - r, c - 4
            if s == "#" and v.has(y, z):
                v.paint(y, z, RUNE, 0)
                if v.has(y, z - 1) and c == 4:
                    v.paint(y, z - 1, RUNE, 0)
    glyph(v, 17, -2, "R", 5, small=True)
    glyph(v, -8, 0, "S", 8, small=True)
    for sg in (1, -1):  # 청동 물림쇠
        for y, z in C.poly_cells(sg_pts([(-4, 10.0), (-4, 13.4), (-9.4, 13.0), (-21, 0.0), (-16, 0.0), (-8.4, 10.0)], sg)):
            v.put(y, z, 0, BRONZE, 0, x0=0.75, x1=2.5)
        for y, z in C.poly_cells(sg_pts([(26, 0.0), (17.6, 11.4), (14.6, 11.4), (22, 0.0)], sg)):
            v.put(y, z, 0, BRONZE, 0, x0=0.75, x1=2.5)
    for y in (21, -17):
        K.gem(d, y, 0, 2.0, 0.875, CRYSTAL, x=2.25, name="core")
    pebbles(d, ((22, 12, 1.4, 1.75), (-15, -11.6, 1.4, 1.75), (-17, 10, 1.1, 1.75)))
    v.rect(-3, 3, -1, 1, 0.0, WRAP, x0=-0.5, x1=0.5)
    for y in (-4, 3):
        v.rect(y, y + 1, -1, 1, 0.0, BRONZE, x0=-0.5, x1=1.0)
    return L.lift(d)


def bow():
    """활 — 돌마디 활. 룬이 새겨진 돌마디들이 힘줄 하나에 꿰여 활처럼 휘어 있다"""
    d = design("bow", "룬 활")
    v = d.vox
    for sg in (1, -1):
        def m(p):
            return (p[0] * sg, p[1])
        path = [m(p) for p in ((3.0, -4.0), (9.0, -7.8), (16.0, -8.0), (22.0, -3.8), (27.0, 2.6), (31.0, 6.0))]
        cells = K.band(path, [3.6, 4.0, 3.6, 2.9, 2.2, 0.6])
        force(v, path, 0.75, 0.5)
        gaps = ((0.29, 0.335), (0.53, 0.58), (0.76, 0.815))
        parts = [set() for _ in range(4)]
        for c, (g, u) in cells.items():
            if any(a <= g < b for a, b in gaps):
                continue
            parts[sum(1 for a, b in gaps if g >= b)].add(c)
        for i, P in enumerate(parts):
            cut = {c for c in P if any((c[0] + dy, c[1] + dz) in cells and (c[0] + dy, c[1] + dz) not in P for dy, dz in C.NEAR)}
            slab(v, P, 1.25 - 0.125 * i, edge=lambda y, z: cells[(y, z)][1] * sg > 0.3 or cells[(y, z)][0] > 0.9, cut=cut, g0=0, g1=1, lo=5 + i, hi=5 + i, salt=90 + i + 7 * sg)
        glyph(v, 11 if sg > 0 else -7, -8, "R" if sg > 0 else "T", 0, small=True)
        glyph(v, 20 if sg > 0 else -15, -6, "S" if sg > 0 else "L", 5, small=True)
        pebbles(d, ((13 * sg, -15, 1.7), (22 * sg, -11.4, 1.4), (29 * sg, -4.4, 1.1)))
    d.box(-0.125, 0.125, -29.5, 29.5, 5.75, 6.05, K.line_mat("#22d6a6", "#78ffd8", "#e6fff6"), 15, name="string", faces=("west", "east", "north", "south"))
    v.rect(-4, 4, -4, -1, 0.875, WRAP)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -4, -1, 1.0, CORD, 5)
    for y in (-5, 4):
        v.rect(y, y + 1, -8, -1, 1.5, BRONZE)
    v.rect(-4, 4, -9, -4, 1.375, BRONZE)
    K.gem(d, 0, -7, 3.4, 2.25, CRYSTAL, name="core")
    return d


def wand():
    """완드 — 수정을 도는 석판. 청동 발톱 위에 룬의 힘이 뭉친 수정이 떠 있고, 석판 셋이 그 둘레를 지킨다"""
    d = design("wand", "룬 완드")
    v = d.vox
    C.haft(v, LOOK, -13, 22, rings=(-13, -6, 5, 13), wrap=(-5, 5))
    for sg in (1, -1):  # 청동 발톱
        for (y, z), (g, u) in K.band(sg_pts([(21.0, 1.4), (24.0, 5.6), (29.0, 7.4), (33.6, 6.0)], sg), [1.9, 1.8, 1.4, 0.6]).items():
            v.put(y, z, 1.5 - 0.75 * g, BRONZE)
        P = C.poly_cells(sg_pts([(30, 11.0), (33, 9.4), (49, 9.4), (53, 12.6), (49, 15.6), (33, 15.6)], sg))
        slab(v, P, 1.25, edge=None, salt=100 + sg, lo=3, hi=10)
        glyph(v, 46, 12 * sg - (1 if sg < 0 else 0), "R" if sg > 0 else "TH", 3 if sg > 0 else 8)
        for y in (36, 42):
            for z in range(5, 10):
                v.put(y, z if sg > 0 else -1 - z, 0.25, FORCE, 0)
    P = C.poly_cells([(55, -4.6), (59, -5.6), (64, 0), (59, 5.6), (55, 4.6), (53.4, 0)])
    slab(v, P, 1.25, salt=104, lo=6, hi=11)
    glyph(v, 60, 0, "T", 6, small=True)
    v.rect(47, 54, -1, 1, 0.375, FORCE, 0)
    v.rect(26, 33, -1, 1, 0.5, FORCE, 0)
    collar(v, 19, 23, 3, 1.75)
    K.gem(d, 40, 0, 7.0, 3.5, CRYSTAL, name="core")
    pebbles(d, ((31, 0, 1.4, 5.0), (31, 0, 1.4, -5.0), (47, 0, 1.6, 6.5), (47, 0, 1.6, -6.5), (57, 11, 1.5), (56, -10.6, 1.3), (26, -12, 1.3), (27, 12.6, 1.1)))
    foot(d, -13)
    return d


def scepter():
    """홀 — 큰 룬 글자. 지킴의 룬 (ᛉ) 을 통째로 돌에 깎아 세우고 그 골에 룬의 힘을 부었다. 갈래 끝의 돌은 떨어져 떠 있다"""
    d = design("scepter", "룬 홀")
    v = d.vox
    C.haft(v, LOOK, -11, 26, rings=(-11, 8, 15), wrap=(-8, 8))
    arm = [(30.0, 0.0), (32.2, 2.6), (50.2, 16.4), (57.0, 18.0), (53.8, 11.4), (37.0, -1.6)]
    S = C.poly_cells([(26, -3.0), (55, -3.0), (61, 0.0), (55, 3.0), (26, 3.0)]) | C.poly_cells(arm) | C.poly_cells(sg_pts(arm, -1))
    strokes = ([(27.0, 0.0), (56.0, 0.0)], [(34.0, 0.0), (53.0, 14.6)], [(34.0, 0.0), (53.0, -14.6)])
    parts = [set(), set(), set(), set()]  # 몸 · 세 갈래 끝
    gap = set()
    for y, z in S:
        side = abs(z + 0.5) > 4.0 and y > 34
        q = y + 0.5 + (0.75 * abs(z + 0.5) if side else 0)
        c = 52.0 if side else 49.4
        if c <= q < c + 1.7:
            gap.add((y, z))
        else:
            parts[0 if q < c else 1 if not side else 2 if z > 0 else 3].add((y, z))
    for y, z in gap:
        if min(math.hypot(y + 0.5 - 50, z + 0.5), *(abs((y + 0.5 - 34) * 14.6 - abs(z + 0.5) * 19) / 24.0 if abs(z) > 5 else 9 for _ in (0,))) < 1.6:
            v.put(y, z, 0.5, FORCE, 0)
    for i, P in enumerate(parts):
        cut = {c for c in P if any((c[0] + dy, c[1] + dz) in gap for dy, dz in C.NEAR)}
        slab(v, P, 1.625, cut=cut, g0=24, g1=58, lo=2, hi=9, salt=110 + i, shift=((0, 0), (1, 0), (1, 1), (1, -1))[i])
    for pts in strokes:  # 골의 빛 (띄운 조각에는 옮긴 자리에)
        for (y, z), (g, u) in K.band(pts, [0.95] * len(pts)).items():
            for P, (dy, dz) in zip(parts, ((0, 0), (1, 0), (1, 1), (1, -1))):
                if (y, z) in P and y > 28:
                    v.paint(y + dy, z + dz, FORCE, 0)
    collar(v, 22, 28, 3, 2.0)
    K.gem(d, 25, 0, 3.2, 2.875, CRYSTAL, name="core")
    for sg in (1, -1):  # 물림쇠에서 벌어진 청동 뿔
        for (y, z), (g, u) in K.band(sg_pts([(25.0, 3.0), (25.0, 7.0), (29.0, 10.0), (34.0, 10.0)], sg), [1.8, 1.6, 1.2, 0.5]).items():
            v.put(y, z, 1.25 - 0.6 * g, BRONZE)
    pebbles(d, ((62, 0, 1.8), (45, 17, 1.5), (43, -16.4, 1.7), (36, 13, 1.2), (35, -14, 1.0)))
    foot(d, -11)
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (96, 214, 180)
NOTES = {"sword": "네 조각 석판", "dagger": "갈라진 발톱", "axe": "룬 원의 석판", "lance": "떠 있는 오벨리스크", "scythe": "다섯 조각 초승달", "hammer": "거석", "shield": "비석",
         "bow": "돌마디", "wand": "수정을 도는 석판", "scepter": "지킴의 룬"}
icon = C.icon_maker(np.concatenate([_steps(8, "#1b2029", "#2e3542", "#464f60", "#626d80", "#8490a0", "#a9b4be", "#dbe9e0"), _hx("#5c3413", "#97602a", "#cf9446", "#f4cc7e"),
                                    _hx("#0f8a72", "#22d6a6", "#78ffd8", "#e6fff6")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
