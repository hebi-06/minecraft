#!/usr/bin/env python3
"""별철 무기 (고귀 · 40렙) — 컨셉 무기 새 디자인 3번 (2026-12-30).

디자인 — 「껍질을 깨는 별」: 떨어진 별을 통째로 벼린 무기. 검푸른 운석 껍질이 갈라지며 그 틈으로 금빛 별빛이 새고, 속에서는 거울처럼 깎은 푸른 별철이 나온다.
  · **깎은 면** (능선을 따라 한쪽은 밝고 한쪽은 어두움) · 큼직하게 깨진 운석 껍질 · 껍질과 쇠가 맞닿은 금의 별빛 · 네 갈래 별 · 떨어져 나가 떠 있는 파편
  종류마다: 검 = 별의 조각 · 단검 = 별똥 발톱 · 도끼 = 반쪽 별 · 창 = 꼬리별 · 낫 = 별 돋은 초승달 · 망치 = 운석 덩이 · 방패 = 여덟 갈래 별 · 활 = 별빛 두 줄기 ·
  완드 = 깨진 고리 속의 별 · 홀 = 샛별 (가시 돋은 별).
방식 · 규칙은 weapon_c_abyss.py 와 같음.

  python3 tools/weapon_c_starsteel.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, L, _hx, _steps, design, flow, grad, lv, metal, sg_pts  # noqa: E402

ROCK = grad("rock", 10, "#0d1030", "#1b2152", "#2f3a7a", "#4a58a4", "#6d7ecc", "#97a8ee", edge=True)
DARK = metal("sdark", "#080a1c", "#141a3e", "#262f62", "#43508e", "#6c7cc0")
STEEL = grad("steel", 14, "#14225a", "#24418c", "#3a66c2", "#5c8eec", "#8cb8ff", "#b9d8ff", "#dcedff", emit=3)
RIM = grad("starrim", 7, "#8cbcff", "#b2d6ff", "#d4eaff", "#ecf7ff", emit=13, edge=False)
FIRE = flow("starfire", "#d07a14", "#ffb636", "#ffe07e", "#fff8dc", lam=18, noise=0.12)
STAR = K.gem_mat("#c8690c", "#ffa92a", "#ffd968", "#fff3c0", "#ffffff")
GLOW = grad("starglow", 10, "#a8560a", "#e08a1a", "#ffb836", "#ffd96e", "#fff0b4", emit=14, edge=False)
CHIP = K.gem_mat("#24418c", "#4a7ce0", "#8cb8ff", "#d4eaff", "#ffffff")
CORD = grad("scord", 10, "#8a4e0c", "#c47c1c", "#f0ae3c", "#ffd878", emit=1)
LOOK = C.Look(DARK, STEEL, RIM, FIRE, DARK, CORD, 5)


# ------------------------------------------------------------ 모양


def _h(a, b, salt):
    return float(K.cell_hash(np.array([int(a)]), np.array([int(b)]), salt)[0])


def rock_at(y, z, salt=0, pitch=5):
    """큰 조각으로 깨진 돌: 그 칸이 든 조각의 (밝기 0 ~ 1, 두께 덤 0 ~ 1)"""
    gy, gz, best = math.floor(y / pitch), math.floor(z / pitch), None
    for i in (-1, 0, 1):
        for j in (-1, 0, 1):
            cy, cz = (gy + i + 0.15 + 0.7 * _h(gy + i, gz + j, salt + 1)) * pitch, (gz + j + 0.15 + 0.7 * _h(gy + i, gz + j, salt + 2)) * pitch
            q = abs(y + 0.5 - cy) + abs(z + 0.5 - cz)
            if best is None or q < best[0]:
                best = (q, gy + i, gz + j)
    return _h(best[1], best[2], salt + 3), _h(best[1], best[2], salt + 4)


def put(v, y, z, t, mat, aux, base=None):
    """base = None 이면 양쪽으로 두께 t, 아니면 (뒤 x, 앞 x) 에서 앞으로만 t 덤 (방패)"""
    if base is None:
        v.put(y, z, t, mat, aux)
    else:
        v.put(y, z, 0, mat, aux, x0=base[0], x1=base[1] + t)


def crust(v, poly, t=1.25, salt=0, cracks=(), seam=True, base=None, lo=0, hi=7, pitch=5):
    """운석 껍질: 큰 조각마다 밝기 · 두께가 다름. 껍질과 맞닿은 쇠 칸은 별빛이 샘"""
    S = C.poly_cells(poly) if isinstance(poly, list) else set(poly)
    if seam:
        for y, z in sorted(S):
            for dy, dz in C.NEAR:
                n = (y + dy, z + dz)
                if n not in S and v.has(*n):
                    v.paint(n[0], n[1], FIRE, 0)
    dist = K.edge_dist(S)
    ys = [c[0] for c in S]
    y0, y1 = min(ys), max(ys)
    for (y, z), k in sorted(dist.items()):
        a, b = rock_at(y, z, salt, pitch)
        put(v, y, z, t - (0.25 if k == 0 else 0.0) + (0.25 if b > 0.55 else 0.0), ROCK, lv(0.62 * a + 0.38 * (y - y0) / max(1, y1 - y0), lo, hi), base)
    for a, b in cracks:
        for y, z in K.line_cells(a, b):
            if (y, z) in S:
                v.paint(y, z, FIRE, 0)
    return S


def shard(v, poly, p0, p1, t=0.875, light=(6, 13), dark=(1, 7), rim=True, edge=None, base=None, rlo=1, flip=False):
    """깎은 조각: 능선 p0 → p1, 위 · 앞을 보는 쪽 면이 밝음. 가장자리는 밝은 날"""
    S = C.poly_cells(poly)
    p0, p1 = np.array(p0, float), np.array(p1, float)
    n = float(np.hypot(*(p1 - p0)))
    u = (p1 - p0) / n
    m = np.array([-u[1], u[0]])
    if m[0] - m[1] < 0:  # 밝은 쪽 = 위 (+y) · 앞 (-z)
        m = -m
    if flip:
        m = -m
    for (y, z), k in sorted(K.edge_dist(S).items()):
        c = np.array([y + 0.5, z + 0.5]) - p0
        s, q = float(c @ u) / n, float(c @ m)
        if rim and k == 0 and (edge is None or edge(y, z)):
            put(v, y, z, 0.25, RIM, lv(s, rlo, 6), base)
        else:
            put(v, y, z, t - (0.25 if k <= 1 else 0.0), STEEL, lv(s, *(light if q >= 0 else dark)), base)
    return S


def star(v, cy, cz, arms, valley, t=1.0, light=(5, 13), dark=(1, 7), rim=0.45, base=None, keep=False):
    """갈래 별: arms = [(각 도 — 0 = 끝 쪽 · 90 = 등 쪽 · -90 = 날 쪽, 길이)] (각 순서로), valley = 갈래 사이 골의 반지름 (수 하나 또는 갈래마다).
    갈래마다 능선을 따라 한 면은 밝고 한 면은 어두움. rim = 이 비율 바깥의 가장자리는 밝은 날"""
    n = len(arms)
    val = [valley] * n if not isinstance(valley, (list, tuple)) else list(valley)
    pts = []
    for i, (a, r) in enumerate(arms):
        b = arms[(i + 1) % n][0] + (360 if i == n - 1 else 0)
        pts.append((cy + r * math.cos(math.radians(a)), cz + r * math.sin(math.radians(a))))
        mid = math.radians((a + b) / 2)
        pts.append((cy + val[i] * math.cos(mid), cz + val[i] * math.sin(mid)))
    S = C.poly_cells(pts)
    for (y, z), k in sorted(K.edge_dist(S).items()):
        if keep and v.has(y, z):
            continue
        dy, dz = y + 0.5 - cy, z + 0.5 - cz
        th, r = math.degrees(math.atan2(dz, dy)), math.hypot(dy, dz)
        i = min(range(n), key=lambda i: abs((th - arms[i][0] + 180) % 360 - 180))
        a, R = arms[i]
        q = (th - a + 180) % 360 - 180
        ar = math.radians(a + 90)
        up = math.cos(ar) - math.sin(ar) >= 0  # +q 쪽 면이 위 · 앞을 보나
        g = min(1.0, r / R)
        if rim is not None and k == 0 and g > rim:
            put(v, y, z, 0.25, RIM, lv((g - rim) / (1 - rim), 1, 6), base)
        else:
            put(v, y, z, t - (0.25 if k <= 1 else 0.0), STEEL, lv(g, *(light if (q >= 0) == up else dark)), base)
    return S


def chips(d, bits):
    """떠 있는 별 조각: bits = [(y, z, 크기, 별빛인가)]"""
    for y, z, r, hot in bits:
        K.gem(d, y, z, r, min(0.875, 0.3 + r * 0.3), STAR if hot else CHIP, name="star" if hot else "chip")


def boulder(v, y, z, art, t=0.875, salt=0):
    """떠 있는 운석 조각 (# 돌 · * 별빛)"""
    for r, line in enumerate(art):
        for c, ch in enumerate(line):
            if ch != ".":
                v.put(y - r, z + c, t - (0.25 if r in (0, len(art) - 1) else 0), FIRE if ch == "*" else ROCK, 0 if ch == "*" else max(2, 8 - 2 * r - (c > len(line) / 2)))


def ridge(v, p0, p1, wide=0.6):
    """능선의 별빛: p0 → p1 (앞 wide 만큼은 두 칸 폭)"""
    cells = K.line_cells(p0, p1)
    for i, (y, z) in enumerate(cells):
        flat = abs(p1[1] - p0[1]) > abs(p1[0] - p0[0])
        for q in ((0, 0), (1, 0) if flat else (0, 1)):
            if q != (0, 0) and i > wide * len(cells):
                continue
            if v.has(y + q[0], z + q[1]):
                v.paint(y + q[0], z + q[1], FIRE, 0)


def mark(v, y, z, n=1):
    """날에 새긴 네 갈래 별 (위아래가 더 긺)"""
    for i in range(-n - 1, n + 2):
        for c in ((y + i, z), (y, z + i)) if abs(i) <= n else ((y + i, z),):
            if v.has(*c):
                v.paint(c[0], c[1], FIRE, 1)


def tail_spike(v, y, n=7, t=0.875):
    """자루 끝의 별 조각 (아래로 뾰족)"""
    v.rect(y - 2, y, -2, 2, t + 0.125, DARK)
    for i in range(n):
        w = 2 if i < n * 0.4 else 1
        for z in range(-w, w):
            v.put(y - 3 - i, z, max(0.25, t * (1 - 0.8 * i / n)), STEEL if i < n - 2 else RIM, (lv(i / n, 6, 13) if z < 0 else lv(i / n, 2, 8)) if i < n - 2 else 5)


# ------------------------------------------------------------ 종류


def curved(v, cells, edge=1, t=0.875, line=(0.1, 0.72), split=0.0):
    """굽은 날 (K.band 의 칸들): 안쪽 면은 밝고 바깥 면은 어두움, 그 사이 능선에 별빛"""
    dist = K.edge_dist(set(cells))
    for (y, z), (g, u) in sorted(cells.items()):
        w = u * edge
        if dist[(y, z)] == 0 and (w > 0 or g > 0.62):
            v.put(y, z, 0.25, RIM, lv(g, 1, 6))
        else:
            v.put(y, z, t - (0.25 if dist[(y, z)] <= 1 else 0), STEEL, lv(g, 6, 12) if w > split else lv(g, 1, 7))
    for (y, z), (g, u) in cells.items():
        if line[0] < g < line[1] and dist[(y, z)] > 1 and split - 0.2 <= u * edge < split + 0.02:
            v.paint(y, z, FIRE, 0)
    return dist


def sword():
    """검 — 별의 조각. 코등이의 네 갈래 별에서 별빛 한 줄기가 능선을 타고 오른다. 한 면은 밝고 한 면은 밤처럼 짙고, 뿌리에는 아직 운석 껍질이 붙어 있다"""
    d = design("sword", "별철 검")
    v = d.vox
    shard(v, [(9, -4.4), (15, -7.0), (42, -7.4), (54, -4.8), (64, -0.4), (55, 4.4), (43, 6.4), (15, 6.0), (9, 4.4)], (9, 0), (64, 0), t=0.875, light=(6, 13), dark=(1, 6))
    ridge(v, (10, -1), (52, -1))
    for y, z, n in ((28, 3, 1), (37, 3, 2), (46, 2, 1)):
        mark(v, y, z, n)
    crust(v, [(8, -5.4), (13, -8.4), (20, -8.6), (24, -6.0), (19, -4.0), (15, -2.0), (8, -2)], 1.375, 3)
    crust(v, [(8, 2), (14, 2.4), (18, 4.4), (22, 5.0), (28, 7.4), (19, 7.8), (11, 7.0), (8, 5)], 1.375, 6)
    chips(d, ((34, 10.6, 2.0, 0), (43, 9.6, 1.5, 1), (51, 8.0, 1.3, 0), (27, 11.4, 1.3, 1)))
    star(v, 6, 0, [(-90, 16), (0, 11), (90, 16), (180, 6)], 4.4, t=1.625)
    K.gem(d, 6, 0, 3.4, 2.5, STAR, name="star")
    C.grip(v, LOOK, -6, 3)
    tail_spike(v, -6, 6)
    return d


def dagger():
    """단검 — 별똥 발톱. 앞으로 휘어 떨어지는 별똥의 꼬리가 그대로 날, 등에는 별 가시 둘"""
    d = design("dagger", "별철 단검")
    v = d.vox
    for poly, p0, p1 in (([(7, 2), (12, 2), (14.6, 7.0)], (9, 2), (14, 6.6)), ([(13, 1.4), (17.4, 0), (20, 4.4)], (15, 1), (20, 4))):
        shard(v, poly, p0, p1, t=0.625)
    curved(v, K.band([(5.0, 0.0), (10.0, 1.0), (15.0, -0.4), (19.0, -4.0), (21.4, -8.8), (21.8, -13.8)], [2.8, 3.5, 3.3, 2.6, 1.5, 0.4]), edge=1, line=(0.05, 0.8))
    crust(v, [(5, -3.4), (9, -4.0), (11.6, -2.4), (8, -0.4), (5, 0)], 1.125, 4)
    star(v, 4, 0, [(-78, 11), (0, 7), (102, 11), (180, 4)], 3.0, t=1.125)
    K.gem(d, 4, 0, 2.6, 1.625, STAR, name="star")
    chips(d, ((21, 1.6, 1.2, 1),))
    K.grip(v, -3, 2, DARK, CORD, DARK, 0.625, 3, 5)
    tail_spike(v, -3, 4, 0.75)
    return d


def axe():
    """도끼 — 반쪽 별. 별의 세 갈래가 앞으로 뻗어 그대로 날이 되고, 능선마다 별빛이 뻗는다. 등 쪽 반은 아직 운석"""
    d = design("axe", "별철 도끼")
    v = d.vox
    C.haft(v, LOOK, -11, 33, rings=(-11, 8), wrap=(-7, 7))
    star(v, 24, -4, [(-144, 27), (-90, 24), (-36, 27), (6, 17), (90, 9), (174, 9)], [15.5, 15.5, 9.0, 6.5, 6.5, 9.0], t=1.125, rim=0.5)
    for a, r in ((-144, 21), (-90, 19), (-36, 21)):
        ar = math.radians(a)
        ridge(v, (int(24 + 5 * math.cos(ar)), int(-4 + 5 * math.sin(ar))), (int(24 + r * math.cos(ar)), int(-4 + r * math.sin(ar))), 0.45)
    crust(v, [(34, -2.4), (31, -4.6), (30, -1), (24, 0), (18, -1), (17, -5), (14, -2), (15, 3), (19, 7), (24, 8), (30, 6.4), (34, 2)], 1.625, 7, cracks=[((30, 0), (27, 6)), ((18, 0), (21, 5)), ((24, 1), (24, 7))])
    for poly, p0, p1 in (([(27, 6), (22, 7), (25, 17)], (25, 7), (25, 17)), ([(33, 2), (30, 6), (38, 11)], (32, 4), (38, 11)), ([(18, 6), (15, 2), (10, 10)], (17, 4), (10, 10))):
        shard(v, poly, p0, p1, t=0.875)
    K.gem(d, 24, -4, 4.4, 2.25, STAR, name="star")
    chips(d, ((43, 5, 1.6, 0), (6, 6, 1.3, 1)))
    C.coil(v, 9, 15, 1.0, CORD, 3, 7, R=1.6, w0=0.7, w1=0.6)
    tail_spike(v, -11, 6)
    return d


def lance():
    """창 — 꼬리별. 앞으로 길게 뻗은 별이 날, 그 뒤로 별 조각들이 꼬리처럼 쓸려 흐른다"""
    d = design("lance", "별철 창")
    v = d.vox
    C.haft(v, LOOK, -17, 25, rings=(-17, -8, 7, 14), wrap=(-7, 7))
    for sg in (1, -1):
        shard(v, sg_pts([(30, 7.0), (28, 12.6), (18, 15.6), (5, 14.6), (15, 10.6), (22, 6.4)], sg), (29, 9 * sg), (5, 14.4 * sg), t=0.75, light=(12, 5), dark=(6, 1), rlo=4)
        shard(v, sg_pts([(21, 2.4), (20, 6.8), (12, 8.6), (2, 7.8), (9, 4.4), (15, 2.0)], sg), (21, 4 * sg), (2, 7.6 * sg), t=0.625, light=(11, 5), dark=(5, 1), rlo=4)
    star(v, 32, 0, [(-90, 17), (0, 33), (90, 17), (180, 11)], [7.4, 7.4, 6.0, 6.0], t=1.25)
    ridge(v, (34, -1), (56, -1))
    for sg in (1, -1):
        ridge(v, (32, 4 * sg), (32, 12 * sg), 0.0)
    crust(v, [(30, -3), (27, -7), (23, -5), (20, 0), (23, 5), (27, 7), (30, 3), (27, 0)], 1.625, 11, cracks=[((23, -2), (27, -5)), ((22, 1), (26, 4))])
    K.gem(d, 32, 0, 4.0, 2.375, STAR, name="star")
    chips(d, ((-1, 10, 1.4, 1), (-4, -9, 1.2, 0), (45, 9, 1.3, 1), (41, -12, 1.5, 0)))
    tail_spike(v, -17, 7)
    return d


def scythe():
    """낫 — 별 돋은 초승달. 등에 별 갈래 셋이 줄지어 솟고, 안팎 두 면 사이로 별빛이 끝까지 흐른다"""
    d = design("scythe", "별철 낫")
    v = d.vox
    C.haft(v, LOOK, -21, 40, rings=(-21, -9, 8, 20), wrap=(-8, 8))
    for poly, p0, p1 in (([(43, -8), (43, -15), (56, -16)], (43, -11), (56, -16)), ([(41, -18), (36, -25), (50, -29)], (39, -21), (50, -29)), ([(34, -27), (27, -33), (37, -40)], (31, -30), (37, -40))):
        shard(v, poly, p0, p1, t=0.75)
    cells = K.band([(38.0, -1.0), (40.6, -10.0), (38.0, -20.0), (30.6, -28.6), (20.6, -34.6), (10.6, -37.0)], [5.4, 6.0, 5.6, 4.4, 2.7, 0.5])
    curved(v, cells, edge=1, line=(0.12, 0.8), split=-0.1)
    star(v, 39, 1, [(0, 16), (90, 15), (180, 7), (-90, 8)], 5.0, t=1.375)
    crust(v, [(38, -3), (41, -6), (40, -10), (36, -9), (33, -5), (34, -1), (35, 3), (37, 2)], 1.5, 17, cracks=[((38, -7), (35, -3))])
    crust(v, [(42, 2), (45, 4), (43, 7.4), (39, 8), (36, 6), (38, 4)], 1.625, 19, cracks=[((42, 5), (39, 6))])
    K.gem(d, 39, 0.6, 3.8, 2.375, STAR, name="star")
    chips(d, ((49, 8, 1.7, 0), (33, 12, 1.4, 1), (54, 3, 1.2, 1)))
    tail_spike(v, -21, 7)
    return d


def hammer():
    """망치 — 운석 덩이. 떨어진 별을 깎지도 않고 통째로 자루에 박아 별철 띠로 조였다. 양 끝은 거울처럼 갈린 타격면, 그 한가운데 별이 박혔다"""
    d = design("hammer", "별철 망치")
    v = d.vox
    C.haft(v, LOOK, -13, 12, rings=(-6, 6), wrap=(-5, 5))
    yc = 18.0
    for z in range(-12, 12):
        for y in range(9, 28):
            dy, dz = abs(y + 0.5 - yc), abs(z + 0.5)
            a, b = rock_at(y, z, 31, 6)
            half = 8.4 - 0.12 * dz + (1.2 * (a - 0.5) if dz < 10 else 0)
            if dy >= half:
                continue
            x = min(5.0, (half - dy) * 1.05 + 1.0) - (0.75 if b > 0.6 else 0.0)
            v.put(y, z, max(1.25, round(x * 2) / 2.0), ROCK, lv(0.6 * a + 0.4 * (y - 9) / 18.0, 1, 8))
    for sg in (1, -1):  # 별철 띠와 타격면
        for z0, z1, h, x in ((7, 9, 9, 5.5), (12, 14, 8, 5.25), (14, 15, 7, 4.25)):
            for y in range(int(yc - h), int(yc + h)):
                dy = abs(y + 0.5 - yc)
                xx = min(x, (h - dy) * 1.2 + 1.0)
                for zz in range(z0, z1):
                    v.put(y, zz if sg > 0 else -1 - zz, round(xx * 2) / 2.0, STEEL, lv((y - yc + h) / (2.0 * h), 4, 12))
            if z0 == 12:  # 띠 위아래의 밝은 테
                for zz in range(z0, z1):
                    for y in (int(yc - h), int(yc + h) - 1):
                        v.put(y, zz if sg > 0 else -1 - zz, 1.0, RIM, 5 if y > yc else 1)
        for i in range(-4, 4):  # 타격면의 별 (앞뒤 끝 면)
            w = (0.5, 0.5, 1.0, 3.0)[min(3, int(4 - abs(i + 0.5)))]
            v.put(int(yc) + i, 14 if sg > 0 else -15, w, FIRE, 0)
    for a, b in (((25, -4), (21, -2)), ((21, -2), (22, 3)), ((22, 3), (26, 5)), ((14, 1), (17, 4)), ((14, 1), (11, -3)), ((17, 4), (13, 6)), ((21, -2), (17, -5)), ((17, -5), (13, -5))):
        for y, z in K.line_cells(a, b):
            if v.has(y, z):
                v.paint(y, z, FIRE, 0)
    star(v, 18, 0, [(-90, 8), (0, 9), (90, 8), (180, 9)], 3.0, t=5.75, rim=0.7, light=(8, 13), dark=(2, 7))
    K.gem(d, 18, 0, 3.4, 6.5, STAR, name="star")
    boulder(v, 32, -4, [".###.", "####*", ".#*#."], 1.5)
    boulder(v, 31, 4, ["##.", "#*#", ".##"], 1.25)
    chips(d, ((34, 1.6, 1.5, 1), (31, -8, 1.3, 0), (29, 10, 1.2, 1)))
    tail_spike(v, -13, 5)
    return d


def shield():
    """방패 — 여덟 갈래 별. 앞의 네 갈래는 밝은 별철, 뒤의 네 갈래는 운석. 가운데 껍질이 깨지며 별이 드러난다"""
    d = design("shield", "별철 방패")
    v = d.vox
    B = (1.0, 1.5)
    pts = []
    for i in range(8):
        a = math.radians(45 * i)
        pts += [(4 + (19 if i in (0, 4) else 14 if i in (2, 6) else 16) * math.cos(a), (19 if i in (0, 4) else 14 if i in (2, 6) else 16) * math.sin(a)),
                (4 + 11.4 * math.cos(a + math.radians(22.5)), 11.0 * math.sin(a + math.radians(22.5)))]
    dist = K.edge_dist(C.poly_cells(pts))
    for (y, z), k in sorted(dist.items()):
        a, b = rock_at(y, z, 41, 6)
        if k == 0:
            put(v, y, z, 0.25, RIM, lv(0.5 + (y - 4) / 40.0, 0, 5), B)
        elif k == 1:
            put(v, y, z, 0.375, STEEL, lv(0.5 + (y - 4) / 40.0, 3, 8), B)
        else:
            put(v, y, z, 0.25 if b < 0.6 else 0.375, ROCK, lv(0.6 * a + 0.4 * (y + 16) / 38.0, 0, 6), B)
    for sy in (1, -1):  # 뒤 네 갈래로 새는 별빛
        for sz in (1, -1):
            for y, z in K.line_cells((int(4 + 5 * sy), 5 * sz), (int(4 + 9 * sy), 9 * sz)):
                if dist.get((y, z), 0) > 1:
                    v.paint(y, z, FIRE, 0)
    star(v, 4, 0, [(-90, 13.6), (0, 18.6), (90, 13.6), (180, 18.6)], 6.8, t=0.875, rim=0.36, base=B)
    for sg in (1, -1):
        ridge(v, (4 + 5 * sg, -1), (4 + 13 * sg, -1), 1.0)
        ridge(v, (3, 5 * sg - (sg < 0)), (3, 10 * sg - (sg < 0)), 1.0)
    crust(v, [(10, -1), (8, -5), (4, -6), (-1, -5), (-3, -1), (-1, 4), (3, 6), (8, 4.6), (10, 2)], 1.375, 44, base=B, pitch=4)
    K.gem(d, 4, 0, 4.4, 0.75, STAR, x=3.0, name="star")
    v.rect(-3, 3, -1, 1, 0.0, DARK, x0=-0.5, x1=0.5)
    for y in (-4, 3):
        v.rect(y, y + 1, -1, 1, 0.0, DARK, x0=-0.5, x1=1.0)
    return L.lift(d)


def bow():
    """활 — 별빛 두 줄기. 손잡이의 별에서 위아래로 긴 갈래가 뻗어 그대로 활이 된다. 바깥으로 떨어진 조각들이 나란히 난다"""
    d = design("bow", "별철 활")
    v = d.vox
    for sg in (1, -1):
        def m(p):
            return (p[0] * sg, p[1])
        for poly, p0, p1 in (([(8, -9), (14, -9), (18, -18.6)], (11, -9), (18, -18)), ([(17, -8), (22, -5), (29, -12.6)], (19, -7), (29, -12)), ([(23, -3), (27, 1), (34, -4)], (25, -1), (34, -4))):
            shard(v, [m(p) for p in poly], m(p0), m(p1), t=0.625)
        cells = K.band([m(p) for p in ((2.0, -4.0), (8.0, -7.6), (15.0, -8.2), (21.0, -4.4), (26.0, 2.0), (32.0, 6.4))], [3.2, 3.2, 2.9, 2.4, 1.8, 0.5])
        curved(v, cells, edge=sg, line=(0.24, 0.86), split=0.1)
        crust(v, set(L.main_part([c for c, (g, u) in cells.items() if g < 0.2 + 0.12 * _h(c[1] // 2, sg, 53)])), 1.375, 51 + sg, cracks=[(m((5, -5)), m((10, -9)))])
        chips(d, ((24 * sg, -15.4, 1.5, 1), (11 * sg, -16.4, 1.3, 0)))
    d.box(-0.125, 0.125, -29.5, 29.5, 5.75, 6.05, K.line_mat("#ffb636", "#ffe07e", "#fff8dc"), 15, name="string", faces=("west", "east", "north", "south"))
    v.rect(-4, 4, -4, -1, 0.875, DARK)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -4, -1, 1.0, CORD, 5)
    star(v, 0, -7, [(-90, 12), (0, 9), (90, 4), (180, 9)], 4.0, t=1.625)
    K.gem(d, 0, -7, 3.4, 2.25, STAR, name="star")
    return d


def star3(v, cy, cz, arms, valley, xs):
    """입체 별 (빛 덩이): 가장자리에서 안으로 갈수록 두꺼워짐 (xs = 몇 칸째의 두께)"""
    S = star(v, cy, cz, arms, valley, t=1.0, rim=None)
    dist = K.edge_dist(S)
    for (y, z), k in sorted(dist.items()):
        m = v.m[:, L.OY + y, L.OZ + z]
        i = int(np.argmax(m > 0))
        aux = int(v.a[i, L.OY + y, L.OZ + z])
        v.put(y, z, xs[min(k, len(xs) - 1)], GLOW, max(0, min(9, aux - 3 + (1 if k == 0 else 0))))


def wand():
    """완드 — 깨진 고리 속의 별. 운석 받침이 갈라지며 별 하나가 떠올랐고, 깨진 고리 조각들이 그 둘레를 돈다"""
    d = design("wand", "별철 완드")
    v = d.vox
    C.haft(v, LOOK, -13, 22, rings=(-13, -6, 5, 13), wrap=(-5, 5))
    cy, R = 41, 18.0
    for y in range(cy - 19, cy + 19):  # 마름모 고리 (틈 셋)
        for z in range(-19, 19):
            dy, dz = y + 0.5 - cy, z + 0.5
            r = abs(dy) + abs(dz) * 1.1
            if not (R - 5.0 <= r < R):
                continue
            if -13 < dy < -4.5 or abs(dz) < 2.6 or 5.0 < abs(dz) < 7.0:
                continue
            f = (r - R + 5.0) / 5.0
            if f > 0.78:
                v.put(y, z, 0.375, RIM, lv(0.5 + dy / 34.0, 1, 6))
            elif f < 0.24:
                v.put(y, z, 0.625, FIRE if dy > 0 else STEEL, 0 if dy > 0 else 3)
            else:
                v.put(y, z, 1.0, STEEL, lv(0.5 + dy / 34.0, 5, 12) if dz < 0 else lv(0.5 + dy / 34.0, 1, 7))
    for sg in (1, -1):  # 받침에서 솟은 갈래
        shard(v, sg_pts([(22, 2.0), (22, 6.6), (30, 12.4), (36, 12.8), (29, 7.0)], sg), (22, 4 * sg), (36, 12.8 * sg), t=1.0)
    crust(v, [(27, -5.4), (24, -7.4), (20, -5.0), (17, -1.6), (17, 1.6), (20, 5.0), (24, 7.4), (27, 5.4), (25, 2.4), (27, 0), (25, -2.4)], 1.875, 63, cracks=[((20, -1), (24, -5)), ((20, 1), (24, 5))])
    star3(v, cy, 0, [(-90, 11), (0, 14), (90, 11), (180, 13)], 5.0, (0.5, 1.25, 2.0, 3.0, 4.0))
    K.gem(d, cy, 0, 3.4, 4.75, STAR, name="star")
    chips(d, ((60, 0, 2.0, 1), (52, 14, 1.5, 0), (50, -14.6, 1.4, 1), (31, 17, 1.4, 1), (29, -17, 1.5, 0)))
    tail_spike(v, -13, 5)
    return d


def scepter():
    """홀 — 샛별. 별의 속알에서 갈래가 사방으로 돋은 철퇴. 껍질이 거의 다 깨져 금마다 별빛이 쏟아진다"""
    d = design("scepter", "별철 홀")
    v = d.vox
    C.haft(v, LOOK, -11, 28, rings=(-11, 8, 15, 21), wrap=(-8, 8))
    cy = 40
    star(v, cy, 0, [(-135, 14), (-90, 18), (-45, 14), (0, 20), (45, 14), (90, 18), (135, 14), (180, 13)], 7.6, t=1.25, rim=0.55)
    for i in range(-7, 7):  # 속알 (여덟모 공)
        for j in range(-7, 7):
            a, b = abs(i + 0.5), abs(j + 0.5)
            r = max(a, b, (a + b) * 0.74)
            if r >= 6.6:
                continue
            x = math.sqrt(max(0.0, 6.6 ** 2 - r ** 2))
            h, k = rock_at(cy + i, j, 71, 5)
            v.put(cy + i, j, max(1.75, round((x - (0.75 if k > 0.6 else 0)) * 2) / 2.0), ROCK, lv(0.6 * h + 0.4 * (i + 8) / 16.0, 1, 8))
    for a, b in (((45, -2), (42, -5)), ((42, -5), (38, -4)), ((38, -4), (34, -1)), ((42, 4), (45, 1)), ((37, 5), (42, 4)), ((37, 5), (35, 2))):
        for y, z in K.line_cells(a, b):
            if v.has(y, z):
                v.paint(y, z, FIRE, 0)
    for sx in (1, -1):  # 양옆으로 돋은 갈래 (두께 쪽)
        for i, (h, x0, x1) in enumerate(((4, 5.0, 7.0), (3, 7.0, 8.5), (1, 8.5, 11.0))):
            for y in range(cy - h, cy + h):
                for z in range(-h, h):
                    if abs(y + 0.5 - cy) + abs(z + 0.5) <= h + 0.1:
                        v.put(y, z, 0, STEEL if i < 2 else RIM, (12 if y >= cy else 8) - (4 if z >= 0 else 0) if i < 2 else 6, x0=min(sx * x0, sx * x1), x1=max(sx * x0, sx * x1))
    for sg in (1, -1):  # 받침
        shard(v, sg_pts([(27, 1.0), (23, 4.4), (27, 10.0), (34, 13.4), (29, 6.0)], sg), (25, 3 * sg), (34, 13.4 * sg), t=0.875)
    chips(d, ((57, -8, 1.6, 0), (55, 9, 1.8, 1), (50, -16, 1.4, 1), (31, 17, 1.4, 0), (28, -14, 1.2, 1)))
    tail_spike(v, -11, 6)
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (140, 176, 255)
NOTES = {"sword": "별의 조각", "dagger": "별똥 발톱", "axe": "반쪽 별", "lance": "꼬리별", "scythe": "별 돋은 초승달", "hammer": "운석 덩이", "shield": "여덟 갈래 별",
         "bow": "별빛 두 줄기", "wand": "깨진 고리 속의 별", "scepter": "샛별"}
icon = C.icon_maker(np.concatenate([_hx("#080a1c", "#1b2152", "#2f3a7a", "#4a58a4"), _steps(9, "#14225a", "#24418c", "#3a66c2", "#5c8eec", "#8cb8ff", "#b9d8ff", "#ecf7ff"),
                                    _hx("#c8690c", "#ffb636", "#ffe07e", "#fff8dc")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
