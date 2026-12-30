#!/usr/bin/env python3
"""공허 무기 (희귀 · 50렙) — 컨셉 무기 새 디자인 13번 (2026-12-30).

디자인 — 「균열에서 흘러나온 공허」: 날이 있어야 할 자리에 하늘이 찢겨 있다. 속은 빛이 없는 검정, 찢긴 가장자리만 보랏빛으로 타오르고, 부서진 공간의 조각이 그 둘레를 떠돈다.
  · 검은 속 + 밝은 보라 테 (다른 무기와 반대) · 둘레를 떠도는 조각 · 검은 구멍 (빛나는 고리) · 짙은 보랏빛 쇠 발톱
  종류마다: 검 = 찢긴 틈 · 단검 = 틈새 발톱 · 도끼 = 검은 구멍 도끼 · 창 = 두 갈래 균열 · 낫 = 찢긴 초승달 · 망치 = 공허의 상자 · 방패 = 부서진 방패 · 활 = 두 균열 · 완드 = 검은 구멍 · 홀 = 공허의 눈.
방식 · 규칙은 weapon_c_abyss.py 와 같음 (면은 희귀라 적게).

  python3 tools/weapon_c_void.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, L, _hx, _rgba, _steps, design, flow, grad, lv, metal, sg_pts, zs  # noqa: E402

CLAW = metal("vclaw", "#0a0716", "#1b1338", "#33246a", "#5640a8", "#8a70e0")
DARK = grad("vdark", 4, "#030108", "#07030f", "#0c0619", "#140a28", edge=False)
SHARD = grad("vshard", 14, "#1e0a4c", "#3c1690", "#6428d8", "#8e4cff", "#b884ff", "#dcb8ff", "#f6eaff", emit=8)
RIM = grad("vrim", 7, "#9a34ff", "#bc6cff", "#dca6ff", "#f8e6ff", emit=15, edge=False)
RIFT = flow("vrift", "#5c10e4", "#a03cff", "#e08cff", "#fff0ff", lam=12, noise=0.25)
STAR = grad("vstar", 3, "#8a5cff", "#d8b8ff", "#ffffff", emit=13, edge=False)
HIDE = metal("vhide", "#08060f", "#141022", "#241c3c", "#3a2f5e", "#5c4d8c")
CORD = grad("vcord", 10, "#33146e", "#5c28b8", "#9450f4", "#c89aff", emit=3)
LOOK = C.Look(CLAW, SHARD, RIM, RIFT, HIDE, CORD, 6)


def hole_mat():
    """검은 구멍: 속은 검고 테만 타오름 (12장 동안 숨 쉼)"""
    c0 = _hx("#030108", "#0c0619", "#4c14b0", "#a03cff", "#e8a8ff", "#ffffff")

    def fn(ctx):
        k = 0.5 + 0.5 * math.sin(2 * math.pi * ctx.frame / 12.0)
        ring = np.minimum(np.minimum(ctx.ii, ctx.tw - 1 - ctx.ii), np.minimum(ctx.jj, ctx.th - 1 - ctx.jj))
        if ctx.face not in ("west", "east"):
            return _rgba(c0[np.where(ring == 0, 3, np.where(ring == 1, 2, 0))])
        idx = np.where(ring == 0, 4 if k > 0.55 else 3, np.where(ring == 1, 3 if k > 0.8 else 2, 0))
        return _rgba(c0[idx])

    return fn


HOLE = hole_mat()


def rift(v, cells, t=0.75, g=None, star=0.035, thick=1, salt=0, edge=None):
    """찢긴 틈: 가장자리 = 타오르는 테 (도드라짐), 속 = 빛 없는 검정에 드문 별"""
    S = C.poly_cells(cells) if isinstance(cells, list) else set(cells)
    ys = [c[0] for c in S]
    y0, y1 = min(ys), max(ys)
    for (y, z), k in sorted(K.edge_dist(S).items()):
        q = g(y, z) if g else (y - y0) / max(1.0, float(y1 - y0))
        if k == 0 and (edge is None or edge(y, z)):
            v.put(y, z, t - 0.25, RIM, lv(q, 1, 6))
        elif k <= thick:
            v.put(y, z, t, SHARD if k < thick or edge is None or not edge(y, z) else RIFT, lv(q, 1, 5))
        else:
            h = float(K.cell_hash(np.array([y]), np.array([z]), 90 + salt)[0])
            v.put(y, z, t - 0.125, STAR if h < star else DARK, 1 + int(h * 60) % 2 if h < star else 1 + (1 if h > 0.8 else 0))
    return S


def shards(v, bits, t=0.625):
    """떠도는 공간 조각: bits = [(y, z, 각, 길이, 폭)] — 한쪽 끝이 뾰족한 깎은 조각"""
    for y, z, a, n, w in bits:
        r = math.radians(a)
        u, m = (math.cos(r), math.sin(r)), (-math.sin(r), math.cos(r))
        P = lambda s, q: (y + u[0] * s + m[0] * q, z + u[1] * s + m[1] * q)  # noqa: E731
        C.facets(v, [P(0, 0), P(n * 0.36, w * 0.5), P(n, 0.1 * w), P(n * 0.3, -w * 0.5)], P(0, 0), P(n, 0), SHARD, RIM, t=t, light=(7, 13), dark=(2, 8), bevel=0.0,
                 edge=lambda yy, zz: math.hypot(yy + 0.5 - y, zz + 0.5 - z) > n * 0.62)


def hole(d, y, z, r, t, ring=True):
    """검은 구멍 하나: 발톱 테를 두른 45° 구멍"""
    if ring:
        q = r + 1.2
        for yy, zz in C.poly_cells([(y - q, z), (y, z + q), (y + q, z), (y, z - q)]):
            d.vox.put(yy, zz, t - 0.375, CLAW)
    K.gem(d, y, z, r, t, HOLE, name="hole")


def talon(v, pts, hws, t=1.25, inner=1, glow=True):
    """짙은 보랏빛 쇠 발톱: 안쪽 가장자리와 끝이 타오름"""
    cells = K.band(pts, hws)
    dist = K.edge_dist(set(cells))
    for (y, z), (g, u) in sorted(cells.items()):
        if g > 0.8 or (glow and dist[(y, z)] == 0 and u * inner > 0 and g > 0.25):
            v.put(y, z, 0.5, RIM, lv(g, 0, 6))
        else:
            v.put(y, z, t - (0.25 if g > 0.5 else 0), CLAW)
    return cells


def knob(d, y):
    v = d.vox
    v.rect(y - 2, y, -2, 2, 1.0, CLAW)
    K.gem(d, y - 4.8, 0, 2.3, 0.875, HOLE, name="hole")


# ------------------------------------------------------------ 종류


def sword():
    """검 — 찢긴 틈. 날 대신 하늘이 길게 찢겨 있고, 뜯겨 나온 조각이 등 뒤로 흘러 올라간다"""
    d = design("sword", "공허 검")
    v = d.vox
    rift(v, [(8, -4.4), (13, -7.6), (22, -6.0), (25, -8.4), (36, -6.0), (39, -8.0), (50, -4.6), (65, -1.4), (54, 2.4), (50, 6.0), (41, 4.4), (37, 7.6), (28, 5.0), (24, 7.4), (14, 6.0), (8, 4.4)], t=0.875, salt=1)
    shards(v, ((22, 10, 22, 8, 4.4), (34, 9.6, 14, 9, 4.6), (45, 8.2, 8, 8, 3.8), (55, 5.6, 4, 6, 3.0), (30, -11.4, -14, 6, 3.4), (45, -10, -8, 5.4, 3.0)))
    for sg in (1, -1):
        talon(v, sg_pts([(5.0, 2.0), (4.0, 8.0), (7.0, 13.4), (13.6, 14.6)], sg), [2.5, 2.5, 2.0, 0.5], inner=-sg)
        talon(v, sg_pts([(4.0, 6.0), (0.0, 9.0), (-3.4, 8.0)], sg), [1.6, 1.3, 0.5], t=1.0, inner=sg, glow=False)
    v.rect(3, 9, -3, 3, 1.375, CLAW)
    hole(d, 6.4, 0, 3.4, 2.125)
    C.grip(v, LOOK, -6, 3)
    knob(d, -6)
    return d


def dagger():
    """단검 — 틈새 발톱. 휘어 찢긴 검은 날"""
    d = design("dagger", "공허 단검")
    v = d.vox
    cells = K.band([(5.0, 0.0), (10.0, 1.2), (15.0, 0.0), (19.0, -3.6), (21.8, -8.6), (22.2, -14.0)], [3.0, 4.0, 3.7, 2.9, 1.7, 0.4])
    rift(v, cells, t=0.875, g=lambda y, z: cells[(y, z)][0], thick=1, star=0.06, salt=5)
    shards(v, ((11, 7, 40, 6, 3.4), (17, 4.4, 26, 5.4, 3.0), (21.6, 0.6, -10, 4, 2.4)))
    for sg in (1, -1):
        talon(v, sg_pts([(3.6, 1.0), (3.0, 5.4), (6.4, 8.4)], sg), [1.8, 1.6, 0.5], t=1.0, inner=-sg)
    v.rect(2, 6, -2, 2, 1.0, CLAW)
    hole(d, 4, 0, 2.3, 1.5)
    K.grip(v, -3, 2, HIDE, CORD, CLAW, 0.625, 3, 6)
    v.rect(-5, -3, -2, 2, 0.875, CLAW)
    K.gem(d, -6.6, 0, 1.8, 0.75, HOLE, name="hole")
    return d


def axe():
    """도끼 — 검은 구멍 도끼. 도끼눈의 구멍이 앞의 공간을 초승달로 찢어 놓았다. 조각들이 구멍 둘레를 돈다"""
    d = design("axe", "공허 도끼")
    v = d.vox
    C.haft(v, LOOK, -11, 37, rings=(-11, 7, 36), wrap=(-7, 7))
    rift(v, [(37, -8), (45, -8.4), (53, -5.0), (49, -14), (43, -21), (38, -21.6), (34, -26.4), (27, -25.4), (23, -28.6), (18, -25.6), (12, -26.4), (9, -21.6), (3, -20), (-2, -13), (-5.6, -4.6), (2, -8), (10, -8), (15, -13.4), (23.5, -15.4), (32, -13.4)], t=1.0,
         g=lambda y, z: min(1.0, (-z - 4) / 24.0), salt=2)
    for sg in (1, -1):
        talon(v, [(23.5 + 7 * sg, -1.0), (23.5 + 12 * sg, -5.0), (23.5 + 14.4 * sg, -11.4)], [3.0, 2.4, 0.5], t=1.5, inner=sg)
    shards(v, ((34, 6, 46, 9, 5.0), (24.6, 9, 86, 10, 5.4), (13, 6, 134, 9, 5.0), (43, 1.6, 14, 7, 4.0)), t=0.875)
    for y, z in C.poly_cells([(33.6, -2), (31, 5), (23.5, 8.4), (16, 5), (13.4, -2), (16, -8.6), (23.5, -11), (31, -8.6)]):
        v.put(y, z, 1.625, CLAW)
    hole(d, 23.5, -1.4, 7.0, 2.25, ring=False)
    knob(d, -11)
    return d


def lance():
    """창 — 두 갈래 균열. 쇠 발톱 둘이 틈을 벌려 잡고 있고, 그 사이로 찢긴 하늘이 뻗어 나온다"""
    d = design("lance", "공허 창")
    v = d.vox
    C.haft(v, LOOK, -17, 27, rings=(-17, -8, 7, 14), wrap=(-7, 7))
    rift(v, [(26, -2.4), (34, -4.6), (41, -3.4), (44, -5.4), (52, -3.4), (66, 0.4), (55, 2.6), (50, 5.0), (42, 3.4), (38, 5.0), (31, 3.6), (26, 2.4)], t=1.0, salt=3)
    for sg in (1, -1):
        talon(v, sg_pts([(23.0, 1.6), (25.0, 7.0), (32.0, 10.6), (41.0, 10.4), (49.0, 7.0)], sg), [2.6, 3.0, 2.8, 2.1, 0.5], inner=sg, t=1.375)
        shards(v, ((30, 15 * sg, 14 * sg, 7, 3.8), (52 - 3 * (sg > 0), 9.6 * sg, 6 * sg, 6, 3.2)))
    v.rect(19, 28, -3, 3, 1.75, CLAW)
    hole(d, 24, 0, 3.3, 2.5)
    knob(d, -17)
    return d


def scythe():
    """낫 — 찢긴 초승달. 휘둘러 찢은 하늘이 그대로 날로 굳었다. 등 쪽은 아직 부서지고 있다"""
    d = design("scythe", "공허 낫")
    v = d.vox
    C.haft(v, LOOK, -21, 42, rings=(-21, -9, 8, 20), wrap=(-8, 8))
    pts = [(38.0, -1.0), (41.0, -11.0), (38.6, -21.0), (31.0, -29.6), (20.6, -35.6), (9.0, -38.2)]
    cells = K.band(pts, [5.4, 6.4, 6.0, 4.8, 3.0, 0.5])
    cells = {c: (g, u) for c, (g, u) in cells.items() if u > -1.0 + 0.34 * abs(((g * 5.5) % 1.0) - 0.5) * 2 * (1 - g)}
    rift(v, cells, t=1.0, g=lambda y, z: cells[(y, z)][0], salt=4)
    for g, a, n, w in ((0.16, 30, 8, 4.6), (0.32, 26, 9, 4.8), (0.48, 24, 8, 4.4), (0.64, 20, 7, 3.6)):
        y, z, b = C.along(pts, g, side=-8.4 + 3 * g)
        shards(v, ((y, z, b + a, n, w),), t=0.75)
    for sg, p in ((1, [(41.0, 2.0), (46.0, 6.0), (52.0, 5.4)]), (1, [(35.0, 2.0), (33.0, 8.0), (37.0, 13.0)])):
        talon(v, p, [2.6, 2.1, 0.5], t=1.375, inner=sg)
    v.rect(32, 44, -3, 3, 1.75, CLAW)
    hole(d, 38, 0, 4.0, 2.5)
    knob(d, -21)
    return d


def hammer():
    """망치 — 공허의 상자. 모서리만 빛나는 검은 상자 속에 별이 갇혀 있다. 귀퉁이가 뜯겨 떠오른다"""
    d = design("hammer", "공허 망치")
    v = d.vox
    C.haft(v, LOOK, -13, 13, rings=(-6, 6), wrap=(-5, 5))
    yc, hy, hz, hx = 19, 9, 13, 6.0
    for y in range(10, 28):
        for z in range(-13, 13):
            dy, dz = abs(y + 0.5 - yc), abs(z + 0.5)
            if (dy > 5 and dz > 9) and ((y > yc) == (z < 0)) and dy + dz > 17.4:  # 뜯겨 나간 귀퉁이 둘
                continue
            line = dy > hy - 1 or dz > hz - 1 or (((y > yc) == (z < 0)) and dy + dz > 16.0 and dy > 4 and dz > 8)
            h = float(K.cell_hash(np.array([y]), np.array([z]), 33)[0])
            if line:  # 모서리만 빛나고 윗면 · 끝면 속은 검정
                v.put(y, z, hx - 0.75, DARK, 1)
                for x0, x1 in ((hx - 0.75, hx), (-hx, 0.75 - hx)):
                    v.put(y, z, 0, RIM, lv((y - 10) / 17.0, 1, 6), x0=x0, x1=x1)
            elif dy > hy - 2 or dz > hz - 2:
                v.put(y, z, hx - 0.25, SHARD, lv((y - 10) / 17.0, 1, 4))
            else:
                v.put(y, z, hx - 0.375, STAR if h < 0.05 else DARK, 1 if h < 0.05 else 1 + (h > 0.8))
    for sg in (1, -1):  # 끝 면의 검은 속 (타격면)
        z = zs(12, sg)
        for y in range(12, 26):
            v.put(y, z, hx - 1.25, DARK, 1)
        for y in (15, 19, 23):
            v.put(y, z, 0, STAR, 1, x0=-3.0 + (y % 4), x1=-2.0 + (y % 4))
    for sg in (1, -1):
        for zc in (5, 6):
            for y in range(9, 29):
                v.put(y, zs(zc, sg), 6.5, CLAW)
    shards(v, ((29, -11, -22, 8, 5.0), (30, -3, 4, 7, 4.4), (30, 6, 14, 6, 3.8), (9, 12, 150, 7, 4.6), (24, -17, -40, 5.6, 3.6)), t=1.5)
    hole(d, 19, 0, 5.2, 7.0)
    v.rect(7, 12, -2, 2, 1.75, CLAW)
    knob(d, -13)
    return d


def shield():
    """방패 — 부서진 방패. 산산조각 난 큰 방패를 가운데의 검은 구멍이 붙들고 있다. 조각 사이로 균열이 타오르고 귀퉁이는 떠오르는 중"""
    d = design("shield", "공허 방패")
    v = d.vox
    xb, cy = 1.0, 4.0
    cuts = [18, 62, 104, 146, 180, 214, 256, 298, 342]  # 조각을 가르는 금 (위 = 0도)
    out = C.poly_cells([(20, -9), (24, 0), (20, 9), (23, 14), (9, 14), (-6, 10.6), (-14, 6), (-21, 0), (-14, -6), (-6, -10.6), (9, -14), (23, -14)])
    core = C.poly_cells([(13, -1.6), (9, 3.6), (10, 7.4), (4, 6.0), (-1, 7.6), (-3, 2.6), (-8, -0.6), (-3, -4.0), (-1.6, -7.6), (4, -6.4), (8.6, -7.4), (9, -3.6)])
    rim = K.edge_dist(core)
    dist = K.edge_dist(out)
    for (y, z), k in sorted(dist.items()):
        dy, dz = y + 0.5 - cy, z + 0.5
        r = math.hypot(dy, dz)
        a = (math.degrees(math.atan2(dz, dy)) + 5.0 * math.sin(r * 0.9) + 360) % 360  # 금이 삐뚤빼뚤
        gap = min(min(abs(a - c), 360 - abs(a - c)) for c in cuts) * math.pi / 180 * r
        i = sum(a > c for c in cuts) % len(cuts)
        h = float(K.cell_hash(np.array([y]), np.array([z]), 61)[0])
        if (y, z) in core:
            if rim[(y, z)] == 0:
                v.put(y, z, 0, RIM, lv((y + 8) / 21.0, 1, 6), x0=xb, x1=2.5)
            else:
                v.put(y, z, 0, STAR if h < 0.06 else DARK, 1 if h < 0.06 else 1 + (h > 0.8), x0=xb, x1=1.5)
        elif gap < 0.85:
            v.put(y, z, 0, RIFT, 0, x0=xb, x1=1.625)
        elif k == 0:
            v.put(y, z, 0, RIM, lv((y + 21) / 45.0, 0, 5), x0=xb, x1=2.0)
        else:
            lift = 0.25 * (i % 3)
            tone = (2, 5, 3, 6, 2, 5, 3, 6, 4)[i]
            v.put(y, z, 0, SHARD, min(10, max(1, tone + lv((r - 6) / 14.0, -1, 3) - (2 if gap < 1.9 else 0))), x0=xb, x1=2.5 + lift - (0.25 if k == 1 else 0))
    K.gem(d, cy, 0, 3.6, 0.75, HOLE, x=1.75, name="hole")
    for y, z, a, n, w in ((24, 9, 24, 6, 4.6), (24, -9, -24, 6, 4.6), (12, 16.0, 66, 5, 4.4), (12, -16.0, -66, 5, 4.4), (-12, 9.4, 128, 6, 4.4), (-12, -9.4, -128, 6, 4.4)):
        r = math.radians(a)
        u, m = (math.cos(r), math.sin(r)), (-math.sin(r), math.cos(r))
        for yy, zz in C.poly_cells([(y, z), (y + u[0] * n * 0.36 + m[0] * w * 0.5, z + u[1] * n * 0.36 + m[1] * w * 0.5), (y + u[0] * n, z + u[1] * n), (y + u[0] * n * 0.3 - m[0] * w * 0.5, z + u[1] * n * 0.3 - m[1] * w * 0.5)]):
            s = math.hypot(yy + 0.5 - y, zz + 0.5 - z) / n
            v.put(yy, zz, 0, RIM if s > 0.66 else SHARD, 5 if s > 0.66 else lv(s, 4, 11), x0=xb, x1=2.0)
    v.rect(-3, 3, -1, 1, 0.0, HIDE, x0=-0.5, x1=0.5)
    for y in (-4, 3):
        v.rect(y, y + 1, -1, 1, 0.0, CLAW, x0=-0.5, x1=1.0)
    return L.lift(d)


def bow():
    """활 — 두 균열. 손잡이의 구멍에서 위아래로 하늘이 찢어져 활이 된다"""
    d = design("bow", "공허 활")
    v = d.vox
    for sg in (1, -1):
        def m(p):
            return (p[0] * sg, p[1])
        pts = [m(p) for p in ((3.0, -4.0), (9.0, -7.8), (16.0, -8.0), (22.0, -4.0), (27.0, 2.4), (33.0, 6.6))]
        cells = K.band(pts, [3.0, 3.8, 3.6, 2.9, 2.2, 0.5])
        cells = {c: (g, u) for c, (g, u) in cells.items() if u * sg < 1.0 - 0.36 * abs(((g * 4.0) % 1.0) - 0.5) * 2 * (1 - g)}
        rift(v, cells, t=1.0, g=lambda y, z: cells[(y, z)][0], star=0.05, salt=7 + sg)
        for g, n, w in ((0.24, 7, 4.0), (0.42, 8, 4.2), (0.6, 7, 3.6)):
            y, z, b = C.along(pts, g, side=7.0 * sg - 2.4 * g * sg)
            shards(v, ((y, z, b - 14 * sg, n, w),))
    d.box(-0.125, 0.125, -30.5, 30.5, 5.75, 6.05, K.line_mat("#a03cff", "#e08cff", "#fff0ff"), 15, name="string", faces=("west", "east", "north", "south"))
    v.rect(-4, 4, -4, -1, 0.875, HIDE)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -4, -1, 1.0, CORD, 6)
    for y, z in C.poly_cells([(5.4, -2), (5.4, -8), (2, -11.6), (-2, -11.6), (-5.4, -8), (-5.4, -2)]):
        v.put(y, z, 1.375, CLAW)
    hole(d, 0, -7, 3.4, 2.0, ring=False)
    return d


def wand():
    """완드 — 검은 구멍. 발톱 위에 떠 있는 검은 구멍 둘레로 빛의 고리가 누워 돈다"""
    d = design("wand", "공허 완드")
    v = d.vox
    C.haft(v, LOOK, -13, 22, rings=(-13, -6, 5, 13), wrap=(-5, 5))
    cy = 42
    for sg in (1, -1):
        talon(v, sg_pts([(21.0, 1.6), (24.0, 7.4), (30.0, 11.0), (37.0, 11.4)], sg), [2.6, 2.8, 2.2, 0.5], inner=-sg, t=1.5)
    for y, r0, r1, m, a in ((cy, 11.4, 9.0, RIM, 3), (cy - 1, 11.4, 7.4, RIFT, 0), (cy - 2, 9.0, 7.4, SHARD, 5)):  # 누운 빛 고리
        K.ring_xz(v, y, r0, r1, m, a)
    K.gem(d, cy - 0.4, 0, 8.4, 4.4, HOLE, name="hole")
    shards(v, ((55, 5, 20, 7, 4.0), (54, -7, -26, 8, 4.4), (60, -1, 4, 5, 3.0), (47, 15, 60, 6, 3.6), (34, -15.6, -110, 6, 3.6)))
    v.rect(19, 24, -3, 3, 1.875, CLAW)
    hole(d, 22, 0, 2.8, 2.5)
    knob(d, -13)
    return d


def scepter():
    """홀 — 공허의 눈. 세로로 찢어진 틈이 눈처럼 열려 이쪽을 들여다본다"""
    d = design("scepter", "공허 홀")
    v = d.vox
    C.haft(v, LOOK, -11, 25, rings=(-11, 8, 15), wrap=(-8, 8))
    cy = 43
    S = set()
    for y in range(25, 62):
        w = 7.0 * (1 - (abs(y + 0.5 - cy) / 18.0) ** 1.35)
        n = int(round(w))
        for z in range(-n, n):
            S.add((y, z))
    rift(v, S, t=1.25, g=lambda y, z: 1 - abs(y - cy) / 20.0, salt=9)
    for y in range(cy - 9, cy + 9):  # 세로 눈동자
        w = 1 if abs(y + 0.5 - cy) > 5 else 2
        for z in range(-w, w):
            v.put(y, z, 1.5, RIFT if w == 2 and z in (-1, 0) or w == 1 else RIM, 1)
    K.gem(d, cy, 0, 2.6, 2.0, HOLE, name="hole")
    for sg in (1, -1):
        talon(v, sg_pts([(25.0, 2.0), (29.0, 9.0), (38.0, 13.0), (48.0, 12.6), (56.0, 8.0)], sg), [2.8, 3.3, 3.1, 2.3, 0.5], inner=sg, t=1.5)
        talon(v, sg_pts([(34.0, 12.0), (37.0, 17.0), (43.0, 18.4)], sg), [2.0, 1.6, 0.5], t=1.0, inner=sg, glow=False)
        shards(v, ((59 - 2 * (sg > 0), 9 * sg, 10 * sg, 6, 3.6), (50, 17.4 * sg, 16 * sg, 6, 3.4)))
    v.rect(22, 29, -3, 3, 2.0, CLAW)
    hole(d, 25.6, 0, 3.0, 2.625)
    knob(d, -11)
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (186, 120, 255)
NOTES = {"sword": "찢긴 틈", "dagger": "틈새 발톱", "axe": "검은 구멍 도끼", "lance": "두 갈래 균열", "scythe": "찢긴 초승달", "hammer": "공허의 상자", "shield": "부서진 방패",
         "bow": "두 균열", "wand": "검은 구멍", "scepter": "공허의 눈"}
icon = C.icon_maker(np.concatenate([_hx("#030108", "#0a0716", "#1b1338", "#33246a"), _steps(8, "#1e0a4c", "#3c1690", "#6428d8", "#8e4cff", "#b884ff", "#dcb8ff", "#f8e6ff"), _hx("#9a34ff", "#ffffff")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
