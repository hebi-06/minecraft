#!/usr/bin/env python3
"""벼락 무기 (희귀 · 20렙) — 컨셉 무기 새 디자인 9번 (2026-12-30).

디자인 — 「번개 나라의 벼락」: 짙은 보랏빛 먹구름 쇠에 벼락이 박혔다. 날은 지그재그로 꺾인 샛노란 번개, 받침은 번개 나라의 붉은 북과 흰 종이 술.
  · 꺾인 번개 날 (날 = 밝은 노랑, 등 = 먹구름 쇠, 경계는 지그재그) · 붉은 옻칠 북과 번개 표시 · 지그재그 종이 술 (시데) · 붉은 끈
  종류마다: 검 = 내리꽂힌 번개 · 단검 = 꺾인 번개 · 도끼 = 북과 번개 날 · 창 = 벼락창 · 낫 = 세 번 꺾인 번개 · 망치 = 큰 북 · 방패 = 천둥 북 · 활 = 번개 활 · 완드 = 종이 술 지팡이 · 홀 = 금강저.
방식 · 규칙은 weapon_c_abyss.py 와 같음 (면은 희귀라 적게).

  python3 tools/weapon_c_thunder.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, _hx, _steps, design, flow, grad, lv, metal, sg_pts, zs  # noqa: E402

INK = metal("hink", "#0b0722", "#1a1148", "#2f2080", "#4e3cb8", "#8672ea")
CLOUD = grad("hcloud", 8, "#140c38", "#23165e", "#38268c", "#5440bc", "#7c66e4", emit=1)
BOLT = grad("hbolt", 14, "#c06000", "#f09000", "#ffb800", "#ffd800", "#ffee30", "#fff878", "#ffffc4", emit=13, edge=False)
RIM = grad("hrim", 7, "#ffe21a", "#fff04a", "#fff984", "#ffffc8", emit=15, edge=False)
ARC = flow("harc", "#ffb800", "#ffe21a", "#fff984", "#ffffff", lam=11, noise=0.25)
RED = metal("hred", "#3c0410", "#86101c", "#cc2626", "#f8553c", "#ffa084", base=2)
SKIN = grad("hskin", 6, "#b8a088", "#e4d2b4", "#fff2d8", "#fffcf0", emit=3)
PAPER = grad("hpaper", 5, "#b4a8e8", "#dcd6fa", "#f6f4ff", emit=5, edge=False)
CORD = grad("hcord", 10, "#5c0812", "#a81a20", "#ea3e30", "#ff8a68", emit=1)
SPARK = K.gem_mat("#d87a00", "#ffc000", "#ffee3c", "#fffcb4", "#ffffff")
LOOK = C.Look(INK, CLOUD, RIM, ARC, INK, CORD, 6, n_plate=8)


def storm(v, S, edge, depth=4.2, jag=1.8, per=9.0, t=0.875, along=None, bright=0):
    """먹구름 쇠에 벼락 날: edge(y, z) 인 가장자리에서 depth 칸까지 번개 (경계는 지그재그), 그 경계에 불꽃 줄, 나머지는 먹구름 쇠"""
    S = set(S)
    B = C.border(S)
    E = [c for c in B if edge(*c)]
    dist = C.bfs(S, E)
    B = set(B)
    ys = [c[0] for c in S]
    y0, y1 = min(ys), max(ys)
    for (y, z), q in sorted(dist.items()):
        s = along(y, z) if along else y
        p = (s / per) % 1.0
        thr = depth + jag * (4 * abs(p - 0.5) - 1)
        g = (y - y0) / max(1.0, float(y1 - y0))
        if q == 0:
            v.put(y, z, 0.25, RIM, lv(g, 1, 6))
        elif q < thr - 1:
            v.put(y, z, t - (0.25 if q == 1 else 0.125), BOLT, min(13, lv(1 - q / (depth + jag), 3, 12) + bright))
        elif q < thr:
            v.put(y, z, t, ARC, 0)
        else:
            v.put(y, z, t - (0.25 if (y, z) in B else 0), CLOUD if (y, z) not in B else INK, lv(0.75 - 0.05 * (q - thr) + 0.2 * g, 1, 5) if (y, z) not in B else 0)
    return dist


def bolt(v, poly, axis, t=0.625, lo=5):
    """작은 번개 하나: 가장자리는 밝은 테, 속은 노랑"""
    S = C.poly_cells(poly)
    (ya, za), (yb, zb) = axis
    n = math.hypot(yb - ya, zb - za)
    for (y, z), k in sorted(K.edge_dist(S).items()):
        g = ((y + 0.5 - ya) * (yb - ya) + (z + 0.5 - za) * (zb - za)) / n ** 2
        v.put(y, z, 0.375 if k == 0 else t, RIM if k == 0 else BOLT, lv(g, 1, 6) if k == 0 else lv(g, lo, 12))
    return S


def zig(y, z, ang, n, w):
    """(y, z) 에서 ang 도로 뻗는 번개 꼴 꼭짓점 (한 번 꺾임)"""
    a = math.radians(ang)
    u, m = (math.cos(a), math.sin(a)), (-math.sin(a), math.cos(a))
    P = lambda s, q: (y + u[0] * s + m[0] * q, z + u[1] * s + m[1] * q)  # noqa: E731
    return [P(0, -w * 0.5), P(0, w * 0.5), P(n * 0.55, w * 0.7), P(n * 0.48, w * 0.12), P(n, 0.0), P(n * 0.42, -w * 0.7), P(n * 0.5, -w * 0.12)]


MARKS = {  # 북 가죽에 찍은 번개 표시 (크기마다)
    "s": ["..#", ".##", "##.", ".##", "##.", "#.."],
    "m": ["...##", "..##.", ".##..", "#####", "..##.", ".##..", "##...", "#...."],
    "l": ["....##", "...##.", "..###.", ".###..", "######", "..###.", ".###..", ".##...", "##....", "#....."],
}


def mark(size, i, j):
    """가운데에서 (i 줄 위 · j 칸 옆) 인 칸이 번개 표시인가"""
    art = MARKS[size]
    h, w = len(art), len(art[0])
    r, c = h // 2 - 1 - i, j + w // 2
    return 0 <= r < h and 0 <= c < w and art[r][c] == "#"


def drum(d, y, z, R, x, rim=2.0, x0=None):
    """옆에서 본 북: 붉은 옻칠 테 · 가죽 · 번개 표시. x0 이 있으면 앞면에만 (방패)"""
    v = d.vox
    n = int(math.ceil(R))
    for i in range(-n, n):
        for j in range(-n, n):
            dy, dz = i + 0.5, j + 0.5
            r = max(abs(dy), abs(dz), (abs(dy) + abs(dz)) * 0.74)
            if r >= R:
                continue
            if r >= R - rim:
                m, a, q = RED, 0, x + 0.25
            elif mark("s" if R - rim < 4.6 else "m" if R - rim < 6.4 else "l", i, j):
                m, a, q = INK, 0, x
            else:
                m, a, q = SKIN, lv(0.6 + 0.4 * dy / R, 1, 4), x
            if x0 is None:
                v.put(int(y) + i, int(z) + j, q, m, a)
            else:
                v.put(int(y) + i, int(z) + j, 0, m, a, x0=x0, x1=q)


def shide(v, y, z, n, side=1, x=0.0, w=3):
    """지그재그 종이 술: y 에서 아래로 n 마디 — 마디마다 side 로 번갈아 어긋남"""
    for i in range(n):
        o = (i % 2) * side
        for r in range(3):
            for c in range(w):
                zz = z + (c + o * 2 if side > 0 else -1 - c + o * 2)
                v.put(y - 3 * i - r, zz, 0.25, PAPER, 4 - r if i % 2 == 0 else 3 - r, x=x)


def knob(d, y):
    v = d.vox
    v.rect(y - 2, y, -2, 2, 1.0, RED)
    for i in range(6):
        w = 2 if i < 2 else 1
        v.rect(y - 3 - i, y - 2 - i, -w if i < 4 else -1, w if i < 4 else 0, 0.75 if i < 4 else 0.5, BOLT if i < 5 else RIM, 5 + i)


# ------------------------------------------------------------ 종류


def sword():
    """검 — 내리꽂힌 번개. 두 번 꺾인 큰 날의 앞쪽이 온통 벼락이고 등은 먹구름 쇠다. 코등이는 작은 북"""
    d = design("sword", "벼락 검")
    v = d.vox
    S = C.poly_cells([(9, 5.0), (31, 8.4), (28.6, 3.6), (49, 7.0), (46.6, 2.4), (65, 1.6), (42, -7.4), (44.4, -2.6), (22, -9.4), (24.6, -4.4), (9, -6.0)])
    storm(v, S, lambda y, z: z < 0 or y > 47, depth=4.6, jag=1.5, per=8.0)
    for sg in (1, -1):
        bolt(v, zig(6, 4 * sg, 74 * sg, 14, 4.6), ((6, 4 * sg), (9.6, 17 * sg)), t=0.875)
    drum(d, 7, 0, 6, 1.5, rim=1.6)
    C.grip(v, LOOK, -6, 2)
    knob(d, -6)
    return d


def dagger():
    """단검 — 꺾인 번개. 두 번 꺾여 앞으로 내리꽂는 날"""
    d = design("dagger", "벼락 단검")
    v = d.vox
    S = C.poly_cells([(5, 3.0), (13, 5.4), (12.4, 2.4), (20, 2.0), (18.6, -1.6), (24.0, -4.6), (22.6, -14.4), (19.0, -7.0), (17.4, -4.4), (14.0, -7.4), (12.4, -3.6), (5, -3.6)])
    storm(v, S, lambda y, z: z < -2 and not (y > 21 and z > -8), depth=2.6, jag=0.9, per=5.0, bright=1)
    for sg in (1, -1):
        bolt(v, zig(4, 2 * sg, 80 * sg, 8, 3.0), ((4, 2 * sg), (5.4, 10 * sg)), t=0.75)
    v.rect(2, 6, -3, 3, 1.125, RED)
    K.gem(d, 4, 0, 2.3, 1.5, SPARK, name="spark")
    K.grip(v, -3, 2, INK, CORD, RED, 0.625, 3, 6)
    v.rect(-5, -3, -2, 2, 0.875, RED)
    v.rect(-7, -5, -1, 1, 0.75, BOLT, 9)
    return d


def axe():
    """도끼 — 북과 번개 날. 붉은 북에서 터져 나온 번개가 톱니처럼 꺾인 날이 된다"""
    d = design("axe", "벼락 도끼")
    v = d.vox
    C.haft(v, LOOK, -11, 37, rings=(-11, 7, 36), wrap=(-7, 7))
    S = C.poly_cells([(30, -4), (38, -8), (50, -10), (42.4, -15.4), (45.6, -21), (35.4, -20.6), (35, -27.4), (25.6, -23.6), (22, -29.6), (17, -23.4), (9.4, -26.4), (9.6, -19.6), (0, -19.4), (4.4, -14), (-3, -8.6), (9, -7.6), (17, -4)])
    storm(v, S, lambda y, z: z < -8 and C_front(y, z), depth=5.0, jag=1.7, per=8.0, t=1.0)
    for a in ((32, 5, 42, 13, 5.0), (23.5, 7, 90, 13, 5.4), (15, 5, 138, 13, 5.0)):
        bolt(v, zig(*a), ((a[0], a[1]), (a[0] + math.cos(math.radians(a[2])) * a[3], a[1] + math.sin(math.radians(a[2])) * a[3])), t=0.875)
    drum(d, 24, 0, 9, 1.75, rim=2.2)
    v.rect(37, 40, -2, 2, 1.25, RED)
    K.gem(d, 41.8, 0, 2.0, 1.0, SPARK, name="spark")
    knob(d, -11)
    return d


def C_front(y, z):
    """도끼 날의 앞 가장자리 (북에서 먼 쪽)"""
    return math.hypot((y + 0.5 - 23.5) / 1.12, z + 0.5 + 4) > 13.5


def lance():
    """창 — 벼락창. 하늘에서 떨어진 번개 한 줄기를 그대로 자루에 꽂았다. 목에는 종이 술"""
    d = design("lance", "벼락 창")
    v = d.vox
    C.haft(v, LOOK, -17, 26, rings=(-17, -8, 7, 14), wrap=(-7, 7))
    S = C.poly_cells([(24, 3.0), (40, 9.0), (37.4, 3.6), (52, 6.6), (49.4, 1.8), (66, 0.0), (46, -6.6), (48.6, -1.8), (32, -9.0), (34.6, -3.6), (24, -3.0)])
    storm(v, S, lambda y, z: True, depth=2.6, jag=0.7, per=7.0, t=1.0, bright=1)
    for sg in (1, -1):
        bolt(v, zig(23, 3 * sg, 46 * sg, 15, 4.6), ((23, 3 * sg), (33.4, 13.8 * sg)), t=0.875)
        shide(v, 20, 3 if sg > 0 else -4, 4, side=sg)
    v.rect(19, 26, -3, 3, 1.625, RED)
    for y in (19, 25):
        v.rect(y, y + 1, -4, 4, 1.875, INK)
    K.gem(d, 22.6, 0, 2.7, 2.25, SPARK, name="spark")
    knob(d, -17)
    return d


def scythe():
    """낫 — 세 번 꺾인 번개. 먹구름에서 갈라져 내려오는 번개가 큰 날이 된다"""
    d = design("scythe", "벼락 낫")
    v = d.vox
    C.haft(v, LOOK, -21, 40, rings=(-21, -9, 8, 20), wrap=(-8, 8))
    S = C.poly_cells([(45, 0), (50, -11), (45.6, -11), (47.6, -22), (42.4, -21.4), (42.4, -31), (36.4, -29.4), (33, -36), (12, -41), (24, -33), (27.4, -27), (29.6, -31), (31.4, -20.6), (34.4, -24), (34.6, -11), (32.6, -13), (33, 0)])
    storm(v, S, lambda y, z: (y + 0.5) < 50 + 0.62 * (z + 0.5) * 0.9 - 6.4 and z < -3, depth=4.4, jag=1.3, per=8.0, t=1.0, along=lambda y, z: -z * 0.8 - y * 0.5)
    for a in ((42, 6, 58, 14, 5.4), (34, 6, 112, 13, 5.0)):
        bolt(v, zig(*a), ((a[0], a[1]), (a[0] + math.cos(math.radians(a[2])) * a[3], a[1] + math.sin(math.radians(a[2])) * a[3])), t=0.875)
    drum(d, 39, 1, 8, 1.75, rim=2.0)
    knob(d, -21)
    return d


def hammer():
    """망치 — 큰 북. 붉은 옻칠 북을 통째로 눕혔다. 양쪽 가죽이 타격면이고 칠 때마다 천둥이 친다"""
    d = design("hammer", "벼락 망치")
    v = d.vox
    C.haft(v, LOOK, -13, 13, rings=(-6, 6), wrap=(-5, 5))
    yc = 19
    for zc in range(0, 14):
        R = 8.6 if zc < 5 else 8.0 if zc < 9 else 7.4 if zc < 11 else 8.4
        X = 5.75 if zc < 5 else 5.25 if zc < 9 else 4.75 if zc < 11 else 5.5
        for y in range(9, 29):
            dy = abs(y + 0.5 - yc)
            if dy >= R:
                continue
            x = min(X, (R - dy) * 1.1 + 1.25)
            x = round(x * 2) / 2.0
            for sg in (1, -1):
                z = zs(zc, sg)
                if zc >= 11:
                    stud = int(dy) % 3 == 1 and zc == 12
                    v.put(y, z, x + (0.25 if stud else 0), BOLT if stud else INK, 9 if stud else 0)
                else:
                    v.put(y, z, x, RED)
    for sg in (1, -1):  # 가죽 (끝 면의 번개 표시)
        z = zs(14, sg)
        for y in range(12, 26):
            for i in range(-5, 5):
                dy, x = y + 0.5 - yc, i + 0.5
                r = max(abs(dy), abs(x) * 1.3, (abs(dy) + abs(x) * 1.3) * 0.74)
                if r >= 6.8:
                    continue
                on = mark("l", y - yc, i)
                v.put(y, z, 0, INK if on else SKIN, 0 if on else lv(0.6 + dy / 14.0, 1, 4), x0=i, x1=i + 1)
    for (y, z), k in sorted(K.edge_dist(C.poly_cells([(27.6, 2.0), (19.6, 5.6), (20.4, 1.4), (10.4, -1.6), (18.4, -5.4), (17.6, -1.2)])).items()):  # 옆면의 번개
        v.put(y, z, 6.0, RIM if k == 0 else BOLT, 4 if k == 0 else lv((y - 10) / 18.0, 6, 12))
    for a in ((27, -4, -16, 11, 4.6), (27.6, 4, 16, 11, 4.6), (28, 0, 0, 13, 4.6)):
        bolt(v, zig(*a), ((a[0], a[1]), (a[0] + a[3], a[1])), t=1.0)
    for sg in (1, -1):
        shide(v, 9, 8 if sg > 0 else -9, 3, side=sg)
    v.rect(8, 13, -2, 2, 1.75, INK)
    knob(d, -13)
    return d


def shield():
    """방패 — 천둥 북. 큰 북을 가운데 두고 작은 북 여덟을 둘렀다. 북 사이로 번개가 뻗는다"""
    d = design("shield", "벼락 방패")
    v = d.vox
    xb = 1.0
    cy = 3
    for i in range(8):  # 북 사이로 뻗는 번개
        a = 22.5 + 45 * i
        r = math.radians(a)
        S = C.poly_cells(zig(cy + 8 * math.cos(r), 8 * math.sin(r), a, 13.0 if i in (0, 3, 4, 7) else 9.6, 5.0))
        for (y, z), k in sorted(K.edge_dist(S).items()):
            g = (math.hypot(y + 0.5 - cy, z + 0.5) - 8) / 13.0
            v.put(y, z, 0, RIM if k == 0 else BOLT, lv(g, 1, 6) if k == 0 else lv(g, 5, 12), x0=xb, x1=1.625 if k == 0 else 1.875)
    for i in range(-15, 15):
        for j in range(-15, 15):
            dy, dz = i + 0.5, j + 0.5
            r = max(abs(dy) * 0.82, abs(dz) * 1.0, (abs(dy) * 0.82 + abs(dz)) * 0.74)
            if r < 11.0:
                v.put(cy + i, j, 0, INK if r > 9.8 else CLOUD, 0 if r > 9.8 else lv(0.5 + dy / 26.0, 1, 5), x0=xb, x1=2.125 if r > 9.8 else 1.875)
    for i in range(8):  # 작은 북 여덟
        a = math.radians(45 * i)
        yy, zz = cy + 14.0 * math.cos(a), 11.0 * math.sin(a)
        for y in range(int(yy) - 4, int(yy) + 5):
            for z in range(int(zz) - 4, int(zz) + 5):
                q = max(abs(y + 0.5 - yy), abs(z + 0.5 - zz), (abs(y + 0.5 - yy) + abs(z + 0.5 - zz)) * 0.76)
                if q < 3.3:
                    v.put(y, z, 0, RED if q > 2.0 else SKIN, 0 if q > 2.0 else 3, x0=xb, x1=2.625 if q > 2.0 else 2.5)
    drum(d, cy, 0, 8, 2.75, rim=1.9, x0=xb)
    v.rect(-3, 3, -1, 1, 0.0, INK, x0=-0.5, x1=0.5)
    for y in (-4, 3):
        v.rect(y, y + 1, -1, 1, 0.0, RED, x0=-0.5, x1=1.0)
    return C.L.lift(d)


def bow():
    """활 — 번개 활. 위아래로 꺾여 뻗은 번개 둘이 활이 되고, 시위도 번개 줄이다"""
    d = design("bow", "벼락 활")
    v = d.vox
    for sg in (1, -1):
        def m(p):
            return (p[0] * sg, p[1])
        S = C.poly_cells([m(p) for p in ((2, -2.0), (9.4, -4.6), (10.4, -2.4), (18.4, -4.0), (18.0, -1.4), (25.0, 2.0), (25.4, 4.4), (33.6, 8.4), (28.6, -0.6), (26.4, -0.4), (22.6, -8.4), (20.0, -7.0), (15.4, -14.0), (12.4, -10.4), (6.0, -14.0), (2, -7.4))])
        storm(v, S, lambda y, z, sg=sg: z + 0.5 < -9.5 + max(0.0, abs(y) - 8) * 0.62, depth=2.7, jag=0.7, per=6.0, t=1.0, bright=1)
    d.box(-0.125, 0.125, -30.5, 30.5, 5.75, 6.05, K.line_mat("#ffc000", "#fff04a", "#ffffff"), 15, name="string", faces=("west", "east", "north", "south"))
    v.rect(-4, 4, -4, -1, 0.875, INK)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -4, -1, 1.0, CORD, 6)
    drum(d, 0, -7, 5, 1.625, rim=1.5)
    return d


def wand():
    """완드 — 종이 술 지팡이. 먹구름 쇠의 뿔 사이에 번개 한 줄기가 떠 있고, 양쪽으로 흰 종이 술이 나부낀다"""
    d = design("wand", "벼락 완드")
    v = d.vox
    C.haft(v, LOOK, -13, 26, rings=(-13, -6, 5, 13), wrap=(-5, 5))
    for sg in (1, -1):
        cells = K.band(sg_pts([(25.0, 1.6), (28.0, 8.0), (35.0, 12.0), (43.0, 11.6), (50.0, 7.0)], sg), [2.6, 3.0, 2.8, 2.0, 0.5])
        dist = K.edge_dist(set(cells))
        for (y, z), (g, u) in sorted(cells.items()):
            if g > 0.8 or (dist[(y, z)] == 0 and u * sg > 0 and g > 0.2):
                v.put(y, z, 0.5, BOLT if g < 0.9 else RIM, lv(g, 5, 11) if g < 0.9 else 5)
            else:
                v.put(y, z, 1.25 - (0.25 if dist[(y, z)] == 0 else 0), INK if dist[(y, z)] == 0 else CLOUD, 0 if dist[(y, z)] == 0 else lv(g, 2, 6))
        shide(v, 30, 9 if sg > 0 else -10, 5, side=sg)
        bolt(v, zig(38, 14 * sg, 62 * sg, 8, 3.4), ((38, 14 * sg), (41.6, 21 * sg)), t=0.625)
    S = C.poly_cells([(59, 2.4), (43.4, 7.0), (45.0, 1.6), (29.4, -1.0), (43.0, -7.0), (41.4, -1.6)])  # 떠 있는 번개
    for (y, z), k in sorted(K.edge_dist(S).items()):
        g = (y - 29) / 30.0
        v.put(y, z, 0.5 if k == 0 else 1.5 if k == 1 else 2.25, RIM if k == 0 else ARC if k >= 2 else BOLT, lv(g, 1, 6) if k == 0 else 0 if k >= 2 else lv(g, 6, 12))
    v.rect(20, 27, -3, 3, 1.75, RED)
    for y in (20, 26):
        v.rect(y, y + 1, -4, 4, 2.0, INK)
    K.gem(d, 23.6, 0, 2.6, 2.375, SPARK, name="spark")
    knob(d, -13)
    return d


def scepter():
    """홀 — 금강저. 벼락을 쥐는 법구 — 휜 갈래 넷이 번개 구슬을 움켜쥔다"""
    d = design("scepter", "벼락 홀")
    v = d.vox
    C.haft(v, LOOK, -11, 25, rings=(-11, 8, 15), wrap=(-8, 8))
    for sg in (1, -1):
        cells = K.band(sg_pts([(27.0, 2.0), (31.0, 9.0), (39.0, 11.6), (47.0, 9.0), (54.0, 2.4)], sg), [2.6, 3.0, 3.0, 2.4, 0.5])
        dist = K.edge_dist(set(cells))
        for (y, z), (g, u) in sorted(cells.items()):
            if dist[(y, z)] == 0:
                v.put(y, z, 0.5 if u * sg < 0 or g > 0.8 else 1.0, RIM if u * sg < 0 or g > 0.8 else INK, lv(g, 2, 6) if u * sg < 0 or g > 0.8 else 0)
            else:
                v.put(y, z, 1.25, BOLT, lv(0.8 * g - 0.3 * u * sg + 0.1, 3, 12))
        bolt(v, zig(33, 11 * sg, 60 * sg, 9, 3.6), ((33, 11 * sg), (37.6, 19 * sg)), t=0.75)
        for sx in (1, -1):  # 양옆 갈래 (두께 쪽)
            for y0, y1, a, b in ((27, 30, 2.0, 5.0), (30, 34, 5.0, 8.0), (34, 44, 7.0, 9.5), (44, 48, 5.0, 8.0), (48, 51, 2.5, 5.0)):
                for y in range(y0, y1):
                    v.put(y, zs(0, sg), 0, BOLT, lv((y - 27) / 24.0, 4, 11), x0=min(sx * a, sx * b), x1=max(sx * a, sx * b))
    v.rect(22, 28, -3, 3, 2.25, RED)
    for y in (22, 27):
        v.rect(y, y + 1, -4, 4, 2.5, INK)
    K.gem(d, 25, 0, 2.5, 2.75, SPARK, name="spark")
    K.gem(d, 39.4, 0, 4.8, 3.0, SPARK, name="spark")
    for i in range(8):
        w = 2 if i < 3 else 1
        v.rect(52 + i, 53 + i, -w, w, max(0.5, 1.75 - 0.25 * i), BOLT if i < 6 else RIM, 7 + i if i < 6 else 6)
    for sg in (1, -1):
        shide(v, 20, 3 if sg > 0 else -4, 3, side=sg)
    knob(d, -11)
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (255, 226, 80)
NOTES = {"sword": "내리꽂힌 번개", "dagger": "꺾인 번개", "axe": "북과 번개 날", "lance": "벼락창", "scythe": "세 번 꺾인 번개", "hammer": "큰 북", "shield": "천둥 북",
         "bow": "번개 활", "wand": "종이 술 지팡이", "scepter": "금강저"}
icon = C.icon_maker(np.concatenate([_hx("#0b0722", "#1a1148", "#2f2080", "#4e3cb8", "#8672ea"), _steps(7, "#c06000", "#ffb800", "#ffd800", "#ffee30", "#ffffc4"), _hx("#86101c", "#cc2626", "#f8553c"), _hx("#e4d2b4", "#fff6e4", "#dcd6fa")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
