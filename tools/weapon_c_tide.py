#!/usr/bin/env python3
"""물결 무기 (희귀 · 15렙) — 컨셉 무기 새 디자인 8번 (2026-12-30).

디자인 — 「생명의 신의 물결」: 치유의 무기라 밝고 맑음. 겹겹이 층진 파란 물결이 날이 되고 앞쪽 끝은 하얀 물거품, 받침은 살굿빛 조개껍데기와 진주.
  · 결을 따라 흐르는 물결 층 · 말려 오르는 물마루 · 물거품 발톱 · 부챗살 조개 · 진주 (심해 = 어두운 괴물 바다, 여기는 햇빛 드는 바다)
  종류마다: 검 = 두 번 치는 물마루 · 단검 = 잔물결 · 도끼 = 부채조개 · 창 = 송곳고둥 · 낫 = 덮치는 큰 물결 · 망치 = 소라 · 방패 = 큰 조개 · 활 = 두 물결 · 완드 = 진주를 감은 물결 · 홀 = 생명의 샘.
방식 · 규칙은 weapon_c_abyss.py 와 같음 (면은 희귀라 적게).

  python3 tools/weapon_c_tide.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, _hx, _steps, design, flow, grad, lv, metal, sg_pts, zs  # noqa: E402

DEEP = metal("tdeep", "#06164a", "#0c2a78", "#1546ac", "#2a70dc", "#62a8f8")
WATER = grad("twater", 14, "#0a34a0", "#0e5cd6", "#1488f6", "#2cb6ff", "#66dcff", "#a6f4ff", "#dcfeff", emit=5)
FOAM = grad("tfoam", 7, "#8ce6ff", "#b6f4ff", "#daffff", "#f2ffff", emit=12, edge=False)
RUN = flow("trun", "#1488f6", "#52d0ff", "#aaf6ff", "#eeffff", lam=14, noise=0.1)
SHELL = grad("tshell", 12, "#96225e", "#dc4a80", "#ff7c98", "#ffa4a8", "#ffc8b8", "#ffe6d2", emit=6)
PEARL = K.gem_mat("#e0709c", "#ff9cb8", "#ffccd2", "#fff0ec", "#ffffff")
CLOTH = metal("tcloth", "#141e48", "#22346e", "#365098", "#5676c4", "#8caaec")
CORD = grad("tcord", 10, "#a85a78", "#e08e98", "#ffc4b8", "#ffe6d8", emit=1)
LOOK = C.Look(DEEP, WATER, FOAM, RUN, CLOTH, CORD, 6)
BANDS = (1, 4, 6, 9, 11)


def wave(v, pts, hws, front=1, t=1.0, foam=0.7, claws=(), claw_n=5.0, tip=0.94, run=True, bright=0):
    """물결 띠: 뒤 (어두움) → 앞 (밝음) 다섯 층, 앞 가장자리와 끝은 물거품. claws = 물거품 발톱이 돋는 자리 (비율들). front = 앞쪽의 u 부호"""
    cells = K.band(pts, hws)
    dist = K.edge_dist(set(cells))
    for (y, z), (g, u) in sorted(cells.items()):
        w = u * front
        if (dist[(y, z)] == 0 and w > 0) or w > foam + 0.18 or g > tip:
            v.put(y, z, 0.375, FOAM, lv(0.35 + 0.65 * g, 1, 6))
            continue
        i = min(4, max(0, int((w + 1) / (1 + foam + 0.18) * 5)))
        if run and i == 3 and 0.08 < g < 0.86:
            v.put(y, z, t - 0.125, RUN, 0)
        else:
            v.put(y, z, t - (0.25 if dist[(y, z)] == 0 else 0), WATER, min(13, BANDS[i] + bright + lv(g, 0, 2)))
    for g in claws:
        i = min(len(pts) - 2, int(g * (len(pts) - 1)))
        hw = hws[i] + (hws[i + 1] - hws[i]) * (g * (len(pts) - 1) - i)
        y, z, a = C.along(pts, g, side=front * (hw - 1.0))
        C.spike(v, y, z, a - front * 38, claw_n, 3.2, WATER, FOAM, t=0.5, light=(9, 13), dark=(8, 12))
    return cells


def crest(v, y, z, ang, n, side=-1, t=0.75, w=3.4):
    """솟은 물마루 하나: 밑이 넓고 끝이 side 쪽으로 살짝 굽은 뿔"""
    pts, a, p = [(y, z)], ang, (y, z)
    for s, turn in ((0.36, 0), (0.32, 24), (0.22, 34), (0.16, 34)):
        a += turn * side
        r = math.radians(a)
        p = (p[0] + math.cos(r) * n * s, p[1] + math.sin(r) * n * s)
        pts.append(p)
    cells = K.band(pts, [w, w * 0.86, w * 0.58, w * 0.34, 0.5])
    dist = K.edge_dist(set(cells))
    for (yy, zz), (g, u) in sorted(cells.items()):
        if v.has(yy, zz) and g < 0.3:
            continue
        rim = dist[(yy, zz)] == 0 and g > 0.12
        v.put(yy, zz, 0.375 if rim else t, FOAM if rim or g > 0.8 else WATER, lv(g, 2, 6) if rim or g > 0.8 else lv(g, 6, 12))


def curl(v, y, z, ang, n, side=1, t=0.75, w=1.7):
    """말린 물마루 하나: (y, z) 에서 ang 도로 나가 side 쪽으로 말림"""
    pts = []
    a, p = ang, (y, z)
    for i, (s, turn) in enumerate(((0, 0), (0.42, 22), (0.34, 58), (0.24, 74), (0.18, 70))):
        a += turn * side
        r = math.radians(a)
        p = (p[0] + math.cos(r) * n * s, p[1] + math.sin(r) * n * s)
        pts.append(p)
    cells = K.band(pts, [w, w, w * 0.8, w * 0.62, 0.5])
    for (yy, zz), (g, u) in sorted(cells.items()):
        out = -u * -side
        v.put(yy, zz, t if g < 0.6 else t - 0.25, FOAM if g > 0.62 or out > 0.3 else WATER, lv(g, 2, 6) if g > 0.62 or out > 0.3 else lv(g, 6, 12))


def scallop(put, y0, z0, R, a0, a1, n, r0=0.0, rib=2.2, rim=None, lo=2, hi=11):
    """부채조개: (y0, z0) = 이음매, 각 a0 ~ a1 (0 = 끝 쪽 · 90 = 등 쪽) 에 부챗살 n 줄. 바깥 끝이 살마다 볼록. put(y, z, 두께 덤, 재질, 단)"""
    out = []
    for y in range(int(y0 - R) - 2, int(y0 + R) + 3):
        for z in range(int(z0 - R) - 2, int(z0 + R) + 3):
            dy, dz = y + 0.5 - y0, z + 0.5 - z0
            r = math.hypot(dy, dz)
            th = math.degrees(math.atan2(dz, dy))
            q = ((th - a0 + 180) % 360 - 180 + (360 if (th - a0 + 180) % 360 - 180 < 0 and a1 - a0 > 180 else 0)) / (a1 - a0) * n
            if r < r0 or not (0 <= q < n):
                continue
            f = abs(q % 1.0 - 0.5) * 2  # 0 = 살 가운데 · 1 = 골
            edge = R - rib * f * f
            if r >= edge:
                continue
            g = r / R
            if r > edge - 1.15:
                put(y, z, -0.25, rim or FOAM, lv(1 - f, 2, 6))
            else:
                ring = 2 if (r % 6.0) < 1.1 and r > 5 else 0
                put(y, z, 0.25 if f < 0.55 else 0.0, SHELL, max(0, min(11, lv(g, lo, hi) - (4 if f > 0.72 else 0) - ring)))
            out.append((y, z))
    return out


def pearl(d, y, z, r, t, x=0.0, cup=True):
    if cup:
        q = r + 1.1
        for yy, zz in C.poly_cells([(y - q, z), (y, z + q), (y + q, z), (y, z - q)]):
            d.vox.put(yy, zz, t - 0.375, DEEP)
    K.gem(d, y, z, r, t, PEARL, x=x, name="pearl")


def drops(d, bits):
    for y, z, r in bits:
        K.gem(d, y, z, r, 0.625, DROP, name="drop")


DROP = K.gem_mat("#0e5cd6", "#2cb6ff", "#8cecff", "#dcfeff", "#ffffff")


def knob(d, y):
    v = d.vox
    v.rect(y - 2, y, -2, 2, 1.0, SHELL, 8)
    v.rect(y - 3, y - 2, -1, 1, 0.75, DEEP)
    K.gem(d, y - 4.6, 0, 2.0, 0.875, PEARL, name="pearl")


# ------------------------------------------------------------ 종류


def sword():
    """검 — 두 번 치는 물마루. 층진 물결이 솟구쳐 날이 되고 앞쪽으로 물마루 둘이 말린다. 코등이는 부채조개"""
    d = design("sword", "물결 검")
    v = d.vox
    pts = [(8.0, 0.0), (20.0, 1.4), (34.0, 0.4), (47.0, 0.8), (57.0, -1.6), (64.0, -6.0)]
    wave(v, pts, [5.6, 6.6, 6.6, 5.4, 3.4, 0.5], front=1, t=0.875)
    for y, z, a, n, w in ((19, -4, -34, 14, 4.0), (35, -4.4, -30, 12.6, 3.6)):
        crest(v, y, z, a, n, side=-1, t=0.75, w=w)
    scallop(lambda y, z, e, m, a: v.put(y, z, 1.25 + e, m, a), 2.6, 0, 12.4, -72, 72, 7, lo=3)
    for sg in (1, -1):
        for (y, z), (g, u) in K.band(sg_pts([(4.0, 6.0), (3.4, 11.0), (6.0, 15.0), (10.4, 15.4)], sg), [2.0, 2.0, 1.6, 0.5]).items():
            v.put(y, z, 1.125 - 0.5 * (g > 0.6), WATER if g < 0.66 else FOAM, lv(g, 3, 11) if g < 0.66 else 5)
    pearl(d, 4.4, 0, 2.9, 2.125)
    C.grip(v, LOOK, -6, 3)
    knob(d, -6)
    return d


def dagger():
    """단검 — 잔물결. 앞으로 휜 물결 하나가 날, 등에서 물마루가 말린다"""
    d = design("dagger", "물결 단검")
    v = d.vox
    wave(v, [(5.0, 0.0), (10.0, 1.2), (15.0, -0.2), (19.0, -3.8), (21.6, -8.6), (22.0, -13.8)], [3.0, 3.8, 3.5, 2.7, 1.6, 0.4], front=1, t=0.875)
    crest(v, 8, 2.6, 34, 8.4, side=1, t=0.625, w=2.4)
    scallop(lambda y, z, e, m, a: v.put(y, z, 1.0 + e, m, a), 1.4, 0, 7.4, -80, 80, 5, lo=3)
    pearl(d, 3.4, 0, 2.0, 1.625)
    K.grip(v, -3, 2, CLOTH, CORD, DEEP, 0.625, 3, 6)
    v.rect(-5, -3, -2, 2, 0.875, SHELL, 8)
    K.gem(d, -6.6, 0, 1.7, 0.75, PEARL, name="pearl")
    return d


def axe():
    """도끼 — 부채조개. 앞으로 활짝 편 조개의 끝을 물결 날이 두른다. 뒤로는 물마루 둘이 말린다"""
    d = design("axe", "물결 도끼")
    v = d.vox
    C.haft(v, LOOK, -11, 36, rings=(-11, 7), wrap=(-7, 7))
    y0, z0, R = 23.0, 1.0, 27.0
    for y in range(-8, 54):  # 물결 날 (조개 바깥의 초승달)
        for z in range(-29, -4):
            dy, dz = y + 0.5 - y0, z + 0.5 - z0
            r, th = math.hypot(dy * 0.94, dz), math.degrees(math.atan2(dz, dy))
            a = abs(th + 90)
            top = R + 1.0 - 0.0016 * a * a
            if a > 74 or not (17.0 <= r < top):
                continue
            q = (r - 17.0) / (top - 17.0)
            if r > top - 1.1 or a > 72.4:
                v.put(y, z, 0.25, FOAM, lv(1 - a / 80.0, 2, 6))
            elif 0.42 < q < 0.56:
                v.put(y, z, 0.75, RUN, 0)
            else:
                v.put(y, z, 0.75, WATER, lv(q, 2, 12))
    scallop(lambda y, z, e, m, a: v.put(y, z, 1.375 + e, m, a), y0, z0 + 1.0, 21.0, -152, -28, 7, lo=2)
    for sg in (1, -1):
        curl(v, 23 + 5 * sg, 3, 90 - 44 * sg, 14, side=sg, t=1.0, w=2.6)
    pearl(d, 23, 0, 4.0, 2.375)
    v.rect(36, 39, -2, 2, 1.25, SHELL, 9)
    K.gem(d, 40.6, 0, 1.9, 1.0, PEARL, name="pearl")
    knob(d, -11)
    return d


def lance():
    """창 — 송곳고둥. 비틀려 오르는 고둥이 창끝이 되고, 골마다 물이 흐른다. 밑에서 물결 둘이 갈라져 솟는다"""
    d = design("lance", "물결 창")
    v = d.vox
    C.haft(v, LOOK, -17, 26, rings=(-17, -8, 7, 14), wrap=(-7, 7))
    for y in range(26, 65):
        g = (y - 26) / 39.0
        h = 6.4 * (1 - g) ** 0.8 + 0.4
        w = max(1, int(round(h)))
        for z in range(-w, w):
            u = (z + 0.5) / h
            s = ((y + 0.62 * z) / 6.4) % 1.0
            x = max(0.5, round(h * 0.62 * math.sqrt(max(0.0, 1 - min(1.0, abs(u)) ** 2)) * 2) / 2.0 + 0.25)
            if y > 60:
                v.put(y, z, 0.5, FOAM, 6)
            elif s < 0.3:
                v.put(y, z, max(0.25, x - 0.5), RUN if s < 0.16 else WATER, 0 if s < 0.16 else 4)
            else:
                v.put(y, z, x, SHELL, max(1, lv(0.35 + 0.5 * g + 0.3 * (s - 0.5) - 0.25 * u, 2, 11)))
    for sg in (1, -1):
        wave(v, sg_pts([(22.0, 1.6), (24.0, 7.0), (30.0, 11.6), (38.0, 12.4), (43.0, 9.6)], sg), [2.6, 3.2, 3.0, 2.0, 0.5], front=-sg, t=1.0, claws=(0.55,), claw_n=5.4)
    v.rect(19, 27, -3, 3, 1.75, DEEP)
    pearl(d, 24, 0, 2.9, 2.5)
    knob(d, -17)
    return d


def scythe():
    """낫 — 덮치는 큰 물결. 등을 부풀린 파도가 앞으로 말리며 물거품 발톱을 세운다"""
    d = design("scythe", "물결 낫")
    v = d.vox
    C.haft(v, LOOK, -21, 38, rings=(-21, -9, 8, 20), wrap=(-8, 8))
    pts = [(33.0, 2.0), (42.0, 1.0), (47.0, -7.0), (46.0, -17.0), (39.0, -26.6), (28.0, -33.0), (15.0, -35.0)]
    wave(v, pts, [3.4, 5.6, 6.6, 6.6, 5.6, 3.8, 0.5], front=1, t=1.125, claws=(0.56, 0.72, 0.87), claw_n=8.0)
    crest(v, 48, -10, -34, 13, side=-1, t=1.0, w=3.6)
    curl(v, 40, 4, 62, 12, side=1, t=1.0, w=2.4)
    scallop(lambda y, z, e, m, a: v.put(y, z, 1.625 + e, m, a), 29.0, 0, 12.6, -62, 62, 5, lo=3)
    pearl(d, 32.4, 0, 3.2, 2.5)
    drops(d, ((22, -26, 1.5), (28, -24, 1.1), (51, -22, 1.3)))
    knob(d, -21)
    return d


def hammer():
    """망치 — 소라. 말린 소라를 통째로 자루에 박았다. 벌어진 입에서 물이 솟구쳐 타격면이 된다"""
    d = design("hammer", "물결 망치")
    v = d.vox
    C.haft(v, LOOK, -13, 12, rings=(-6, 6), wrap=(-5, 5))
    cy, cz = 19.0, 5.0
    for y in range(7, 32):
        for z in range(-8, 17):
            dy, dz = y + 0.5 - cy, z + 0.5 - cz
            r = max(abs(dy), abs(dz), (abs(dy) + abs(dz)) * 0.74)
            if r >= 10.6:
                continue
            th = (math.atan2(dy, -dz) / (2 * math.pi)) % 1.0  # 앞 (-z) 에서 위로 감김
            s = (math.hypot(dy, dz) / 4.1 + th) % 1.0
            x = max(1.5, round((6.0 - 0.36 * r) * 2) / 2.0)
            if s < 0.2:
                v.put(y, z, x - 0.75, SHELL, 1)
            else:
                v.put(y, z, x, SHELL, max(2, lv(0.35 + 0.5 * s + 0.02 * dy, 3, 11)))
    for zc in range(-15, -4):  # 벌어진 입
        g = (-4 - zc) / 11.0
        h, x = 6.0 + 4.0 * g, 4.0 + 1.75 * g
        for y in range(int(19 - h), int(19 + h)):
            k = min(y - int(19 - h), int(19 + h) - 1 - y)
            if zc == -15:
                v.put(y, zc, round((x - (1.25 if k == 0 else 0.0)) * 2) / 2.0, FOAM, lv((y - 9) / 20.0, 1, 6))
            elif (zc + 15) % 4 == 1:
                v.put(y, zc, round((x - (1.0 if k == 0 else 0)) * 2) / 2.0, SHELL, 3)
            else:
                v.put(y, zc, round((x - (1.0 if k == 0 else 0)) * 2) / 2.0, SHELL, lv(0.3 + 0.5 * g + (y - 19) / 40.0, 4, 11))
    for y in range(12, 26):  # 입 속의 물 (타격면)
        w = 3.5 if 13 <= y < 25 else 2.5
        v.put(y, -16, w, WATER, lv((y - 12) / 13.0, 4, 11))
    for y in range(15, 23):
        v.put(y, -17, 2.0, RUN if y % 3 else FOAM, 0 if y % 3 else 4)
    for y, z, a, n in ((26, -8, -8, 13), (27, 2, 4, 12)):
        crest(v, y, z, a, n, side=-1 if z < 0 else 1, t=1.375, w=3.4)
    K.gem(d, cy, cz, 2.6, 6.25, PEARL, name="pearl")
    drops(d, ((34, -13, 1.5), (31, -17, 1.1), (6, -15, 1.3)))
    v.rect(7, 12, -2, 2, 1.75, DEEP)
    knob(d, -13)
    return d


def shield():
    """방패 — 큰 조개. 부챗살 아홉이 활짝 펴지고 골마다 물이 비친다. 이음매에는 진주"""
    d = design("shield", "물결 방패")
    v = d.vox
    xb = 1.0

    def put(y, z, e, m, a):
        v.put(y, z, 0, m, a, x0=xb, x1=2.125 + e)
    for y in range(-19, 25):  # 뒤판 (물결 테) + 부챗살
        for z in range(-14, 14):
            dy, dz = y + 0.5 + 13, z + 0.5
            r, th = math.hypot(dy, dz), math.degrees(math.atan2(dz, dy))
            if abs(th) > 58 or r < 2:
                continue
            q = (th + 58) / 116.0 * 9
            f = abs(q % 1.0 - 0.5) * 2
            edge = min(35.6 - 2.4 * f * f, (13.6 - 0.8 * f) / max(0.05, abs(math.sin(math.radians(th)))))
            if r >= edge:
                continue
            g = r / 34.0
            if r > edge - 2.2:
                v.put(y, z, 0, FOAM if r > edge - 1.1 else WATER, lv(g, 1, 6) if r > edge - 1.1 else 10, x0=xb, x1=1.75)
            elif f > 0.7:
                put(y, z, -0.25, RUN if g > 0.22 else SHELL, 0 if g > 0.22 else 1)
            else:
                put(y, z, 0.25 if f < 0.45 else 0.0, SHELL, max(1, lv(g, 3, 11) - (3 if (r % 7.0) < 1.1 else 0) - (1 if z > 0 else 0)))
    for sg in (1, -1):
        for y, z in C.poly_cells(sg_pts([(-9, 1), (-7, 8), (-10, 10.6), (-15, 7), (-19, 1)], sg)):
            v.put(y, z, 0, SHELL, lv((y + 19) / 11.0, 3, 10), x0=xb, x1=2.375)
    for y, z in C.poly_cells([(-7.6, 0), (-13, 5.4), (-18.4, 0), (-13, -5.4)]):
        v.put(y, z, 0, DEEP, 0, x0=xb, x1=2.625)
    K.gem(d, -13, 0, 4.2, 0.875, PEARL, x=2.75, name="pearl")
    v.rect(-3, 3, -1, 1, 0.0, CLOTH, x0=-0.5, x1=0.5)
    for y in (-4, 3):
        v.rect(y, y + 1, -1, 1, 0.0, DEEP, x0=-0.5, x1=1.0)
    return C.L.lift(d)


def bow():
    """활 — 두 물결. 손잡이의 진주에서 위아래로 물결이 밀려 나가 끝에서 말린다"""
    d = design("bow", "물결 활")
    v = d.vox
    for sg in (1, -1):
        def m(p):
            return (p[0] * sg, p[1])
        pts = [m(p) for p in ((2.0, -3.4), (9.0, -7.8), (16.0, -8.2), (22.0, -4.4), (27.0, 2.0), (30.0, 6.0))]
        wave(v, pts, [3.0, 3.6, 3.4, 2.8, 2.1, 1.0], front=sg, t=1.0, claws=(0.34, 0.54), claw_n=5.4)
        curl(v, 28.0 * sg, 4.0, 40 if sg > 0 else 140, 9.0, side=sg, t=0.75, w=1.7)
    d.box(-0.125, 0.125, -29.5, 29.5, 5.75, 6.05, K.line_mat("#2cb6ff", "#a6f4ff", "#ffffff"), 15, name="string", faces=("west", "east", "north", "south"))
    v.rect(-4, 4, -4, -1, 0.875, CLOTH)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -4, -1, 1.0, CORD, 6)
    for sg in (1, -1):
        for y, z in C.poly_cells([(4 * sg, -2), (6.4 * sg, -7), (3.4 * sg, -11.4), (0, -11.8), (0, -2)]):
            v.put(y, z, 1.375, SHELL, lv(abs(y) / 6.0, 4, 11))
    pearl(d, 0, -7, 2.8, 2.0)
    return d


def wand():
    """완드 — 진주를 감은 물결. 조개 받침에서 솟은 물결이 고리처럼 말려 진주를 품는다"""
    d = design("wand", "물결 완드")
    v = d.vox
    C.haft(v, LOOK, -13, 22, rings=(-13, -6, 5, 13), wrap=(-5, 5))
    pts = [(24.0, 2.0), (28.0, 9.4), (37.0, 13.6), (47.0, 11.6), (54.0, 4.0), (54.0, -5.6), (47.6, -11.4), (40.0, -11.0)]
    wave(v, pts, [3.4, 4.4, 4.8, 4.8, 4.4, 3.6, 2.4, 0.5], front=1, t=1.375, claws=(0.5, 0.62, 0.74), claw_n=5.4, foam=0.66)
    curl(v, 26, -2, -62, 12, side=1, t=1.0, w=2.3)
    curl(v, 50, 10, 28, 9, side=1, t=0.875, w=2.0)
    scallop(lambda y, z, e, m, a: v.put(y, z, 1.875 + e, m, a), 17.6, 0, 11.4, -58, 58, 5, lo=3)
    v.rect(17, 20, -3, 3, 2.0, DEEP)
    K.gem(d, 39.6, 0.6, 6.0, 3.0, PEARL, name="pearl")
    drops(d, ((60, -9, 1.5), (34, -15, 1.4), (29.4, 1, 1.2), (57, 12, 1.1)))
    knob(d, -13)
    return d


def scepter():
    """홀 — 생명의 샘. 조개 잔에서 물줄기 셋이 솟아 갈라지고, 그 위에 진주가 떠 있다"""
    d = design("scepter", "물결 홀")
    v = d.vox
    C.haft(v, LOOK, -11, 24, rings=(-11, 8, 15), wrap=(-8, 8))
    for sg in (1, -1):
        wave(v, sg_pts([(29.0, 2.0), (38.0, 3.6), (46.0, 8.0), (49.0, 14.0), (45.0, 18.6), (39.0, 18.0)], sg), [2.4, 2.9, 3.0, 2.7, 1.9, 0.5], front=-sg, t=1.25, claws=(0.62,), claw_n=5.0)
    pts = [(29, 0), (40, 0), (50, 0)]
    for y in range(28, 50):
        g = (y - 28) / 22.0
        w = 2 if g < 0.75 else 1
        for z in range(-w, w):
            v.put(y, z, 1.5 - 0.75 * g, RUN if abs(z + 0.5) < 1 else WATER, 0 if abs(z + 0.5) < 1 else lv(g, 6, 12))
    v.rect(50, 52, -1, 1, 0.5, FOAM, 6)
    scallop(lambda y, z, e, m, a: v.put(y, z, 2.0 + e, m, a), 20.6, 0, 14.0, -64, 64, 7, lo=2)
    v.rect(19, 23, -3, 3, 2.125, DEEP)
    K.gem(d, 24.8, 0, 2.6, 2.625, PEARL, name="pearl")
    K.gem(d, 58, 0, 4.6, 2.5, PEARL, name="pearl")
    drops(d, ((52, 8, 1.4), (53, -8.4, 1.2), (34, 17.4, 1.5), (33, -17.6, 1.3)))
    knob(d, -11)
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (96, 200, 255)
NOTES = {"sword": "두 번 치는 물마루", "dagger": "잔물결", "axe": "부채조개", "lance": "송곳고둥", "scythe": "덮치는 큰 물결", "hammer": "소라", "shield": "큰 조개",
         "bow": "두 물결", "wand": "진주를 감은 물결", "scepter": "생명의 샘"}
icon = C.icon_maker(np.concatenate([_hx("#06164a", "#0c2a78"), _steps(9, "#0a34a0", "#0e5cd6", "#1488f6", "#2cb6ff", "#66dcff", "#a6f4ff", "#f2ffff"), _steps(6, "#8a4468", "#c06a86", "#ec98a0", "#ffc0b4", "#fff0de")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
