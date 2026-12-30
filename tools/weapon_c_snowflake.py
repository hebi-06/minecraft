#!/usr/bin/env python3
"""눈꽃 무기 (희귀 · 35렙) — 컨셉 무기 새 디자인 11번 (2026-12-30).

디자인 — 「눈꽃성의 눈꽃 결정」: 얼음 여왕의 성에서 깎은 가지런한 결정. 여섯 갈래 눈꽃이 무기마다 크게 피었고, 하얀 결정 날에 짙은 사파이어를 박았다.
  · 여섯 갈래 눈꽃 (갈래마다 곁가지) · 육각 판 · 은빛 물림쇠 · 짙은 남색 비단과 사파이어. (서리 = 거칠고 푸르스름한 얼음, 여기는 하얗고 대칭)
  종류마다: 검 = 눈꽃에서 솟은 결정 검 · 단검 = 결정 발톱 · 도끼 = 반쪽 눈꽃 · 창 = 눈꽃 고리 창 · 낫 = 곁가지 돋은 초승달 · 망치 = 육각 결정 · 방패 = 큰 눈꽃 · 활 = 눈꽃 가지 활 · 완드 = 떠 있는 눈꽃 · 홀 = 눈꽃성의 첨탑.
방식 · 규칙은 weapon_c_abyss.py 와 같음 (면은 희귀라 적게).

  python3 tools/weapon_c_snowflake.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, _hx, _steps, design, grad, lv, metal, pulse, sg_pts, zs  # noqa: E402

SILVER = metal("nsilver", "#1c2150", "#3c4688", "#7080c6", "#aebcf0", "#e6eeff")
CRYST = grad("ncryst", 14, "#2c38c8", "#4866f6", "#749cff", "#a0c4ff", "#c4deff", "#e0f0ff", "#f6fbff", emit=9)
RIM = grad("nrim", 7, "#b8d6ff", "#d4e8ff", "#ecf6ff", "#ffffff", emit=14, edge=False)
SILK = metal("nsilk", "#0a0c3c", "#141a68", "#2430a4", "#4254de", "#8296ff")
CORD = grad("ncord", 10, "#7080c6", "#aebcf0", "#dce6ff", "#ffffff")
SAPH = K.gem_mat("#14129a", "#2a34f0", "#6884ff", "#bcd0ff", "#ffffff")
GLINT = pulse("nglint", "#2a34f0", "#5872ff", "#a4baff", "#e4ecff", lo=0.8)
LOOK = C.Look(SILVER, CRYST, RIM, GLINT, SILK, CORD, 7)


def flake(put, cy, cz, R, rot=0.0, hw=0.95, twigs=((0.42, 0.34), (0.7, 0.24)), arms=6, hub=0.26, lo=6, core=True, only=None):
    """눈꽃: 여섯 갈래 + 갈래마다 60° 곁가지 (twigs = (갈래의 비율, 곁가지 길이 비율)) + 가운데 육각. put(y, z, 층, 재질, 단): 층 0 = 가지 · 1 = 줄기 · 2 = 가운데"""
    strokes = []
    for i in range(arms):
        a = math.radians(rot + 360.0 / arms * i)
        u = (math.cos(a), math.sin(a))
        if only and not only(rot + 360.0 / arms * i):
            continue
        for s, n in twigs:
            for sg in (1, -1):
                b = a + sg * math.pi / 3
                p = (cy + u[0] * R * s, cz + u[1] * R * s)
                strokes.append(([p, (p[0] + math.cos(b) * R * n, p[1] + math.sin(b) * R * n)], [hw * 0.8, hw * 0.45], 0))
        strokes.append(([(cy, cz), (cy + u[0] * R, cz + u[1] * R)], [hw * 1.15, hw * 0.5], 1))
    for pts, hws, layer in strokes:
        for (y, z), _ in K.band(pts, hws).items():
            r = math.hypot(y + 0.5 - cy, z + 0.5 - cz) / R
            put(y, z, layer, RIM if r > 0.8 else CRYST, lv((r - 0.8) / 0.2, 2, 6) if r > 0.8 else lv(r, lo, 13))
    if core:
        h = hub * R
        for y in range(int(cy - h) - 1, int(cy + h) + 2):
            for z in range(int(cz - h) - 1, int(cz + h) + 2):
                dy, dz = abs(y + 0.5 - cy), abs(z + 0.5 - cz)
                q = max(dz, dz * 0.5 + dy * 0.866)
                if q < h:
                    put(y, z, 2, SILVER if q > h - 1.1 else CRYST, 0 if q > h - 1.1 else 9)


def relief(v, t0=0.625, step=0.375):
    """앞뒤로 같은 눈꽃 (층마다 도드라짐)"""
    return lambda y, z, layer, m, a: v.put(y, z, t0 + step * layer, m, a)


def crystal(v, cells, p0, p1, t=0.875, edge=None):
    """결정 날: 앞면은 하얗고 뒷면은 푸름"""
    return C.facets(v, cells, p0, p1, CRYST, RIM, t=t, light=(8, 13), dark=(3, 9), edge=edge)


def knob(d, y):
    v = d.vox
    v.rect(y - 2, y, -2, 2, 1.0, SILVER)
    v.rect(y - 3, y - 2, -1, 1, 0.75, SILK)
    K.gem(d, y - 4.8, 0, 2.2, 0.875, SAPH, name="saph")


# ------------------------------------------------------------ 종류


def sword():
    """검 — 눈꽃에서 솟은 결정 검. 활짝 핀 눈꽃이 코등이고 그 위 갈래가 그대로 길게 자라 날이 된다"""
    d = design("sword", "눈꽃 검")
    v = d.vox
    crystal(v, [(9, -4.6), (17, -6.0), (46, -5.4), (64, 0), (46, 5.4), (17, 6.0), (9, 4.6)], (9, 0), (64, 0), t=0.875)
    for y in range(15, 52):  # 가운데 짙은 줄과 마디마다의 작은 결정 무늬
        for z in (-1, 0):
            v.paint(y, z, SILK, 0)
        if (y - 18) % 9 == 0 and y < 46:
            for q in range(3):
                for z in (-2 - q, 1 + q):
                    v.paint(y + q, z, GLINT, q)
    flake(relief(v, 0.875), 7, 0, 14.5, rot=0, hw=1.1, twigs=((0.46, 0.3), (0.72, 0.2)), only=lambda a: a not in (0,))
    K.gem(d, 7, 0, 3.0, 2.125, SAPH, name="saph")
    C.grip(v, LOOK, -7, 2)
    knob(d, -7)
    return d


def dagger():
    """단검 — 결정 발톱. 앞으로 휜 하얀 날, 등에 눈꽃 곁가지 둘"""
    d = design("dagger", "눈꽃 단검")
    v = d.vox
    for y, z, a in ((8, 2, 44), (13, 2, 30)):
        C.spike(v, y, z, a, 8 if y == 8 else 6.6, 3.2, CRYST, RIM, t=0.5, light=(9, 13), dark=(5, 9))
    cells = K.band([(5.0, 0.0), (10.0, 1.0), (15.0, -0.2), (19.0, -3.8), (21.6, -8.6), (22.0, -13.6)], [2.8, 3.6, 3.3, 2.5, 1.5, 0.4])
    C.bent(v, cells, 1, CRYST, RIM, t=0.875, light=(8, 13), dark=(3, 9), split=0.0, vein=SILK, line=(0.02, 0.7))
    flake(relief(v, 0.75, 0.25), 4.4, 0, 8.6, rot=0, hw=0.95, twigs=((0.6, 0.3),), only=lambda a: a not in (0, 180))
    K.gem(d, 4.4, 0, 2.2, 1.625, SAPH, name="saph")
    K.grip(v, -4, 2, SILK, CORD, SILVER, 0.625, 3, 7)
    v.rect(-6, -4, -2, 2, 0.875, SILVER)
    K.gem(d, -7.4, 0, 1.7, 0.75, SAPH, name="saph")
    return d


def axe():
    """도끼 — 반쪽 눈꽃. 눈꽃의 앞쪽 세 갈래 사이를 결정 판이 메워 육각 날이 된다"""
    d = design("axe", "눈꽃 도끼")
    v = d.vox
    C.haft(v, LOOK, -11, 38, rings=(-11, 7, 37), wrap=(-7, 7))
    cy, cz = 23.5, -2.0
    hexa = C.poly_cells([(40, -2), (43.4, -8), (36.4, -21.6), (23.5, -24.6), (10.6, -21.6), (3.6, -8), (7, -2)])
    for (y, z), k in sorted(K.edge_dist(hexa).items()):
        dy, dz = y + 0.5 - cy, z + 0.5 - cz
        r = max(abs(dz), abs(dz) * 0.5 + abs(dy) * 0.866) / 21.0
        up = dy > 0
        if k == 0 and z < -5:
            v.put(y, z, 0.25, RIM, lv(0.5 + dy / 40.0, 2, 6))
        elif 0.5 < r < 0.56 or 0.76 < r < 0.82:
            v.put(y, z, 0.625, SILK if r < 0.6 else GLINT, 0 if r < 0.6 else int(6 + dy / 4) % 12)
        else:
            v.put(y, z, 0.875 if k > 1 else 0.625, CRYST, lv(r, 3, 12) - (0 if up else 2))
    flake(relief(v, 1.0, 0.25), cy, cz, 28.0, rot=30, hw=1.35, twigs=((0.4, 0.2), (0.64, 0.17)), hub=0.2, only=lambda a: a in (210, 270, 330))
    flake(relief(v, 1.0, 0.25), cy, cz, 15.0, rot=30, hw=1.3, twigs=((0.62, 0.3),), hub=0.42, only=lambda a: a in (30, 90, 150))
    K.gem(d, cy, cz, 4.0, 2.0, SAPH, name="saph")
    v.rect(9, 11, -2, 2, 1.5, SILVER)
    K.gem(d, 40.4, 0, 1.9, 1.0, SAPH, name="saph")
    knob(d, -11)
    return d


def lance():
    """창 — 눈꽃 고리 창. 결정 창끝의 목에 큰 눈꽃이 피었다"""
    d = design("lance", "눈꽃 창")
    v = d.vox
    C.haft(v, LOOK, -17, 30, rings=(-17, -8, 7, 14), wrap=(-7, 7))
    flake(relief(v, 0.75, 0.25), 27, 0, 16.0, rot=0, hw=1.15, twigs=((0.46, 0.28), (0.74, 0.2)), only=lambda a: a != 0)
    crystal(v, [(27, -2.4), (33, -5.6), (40, -6.4), (66, 0), (40, 6.4), (33, 5.6), (27, 2.4)], (27, 0), (66, 0), t=1.125)
    for y in range(33, 54):
        for z in (-1, 0):
            v.paint(y, z, SILK, 0)
    K.gem(d, 27, 0, 3.4, 2.0, SAPH, name="saph")
    v.rect(18, 20, -3, 3, 1.5, SILVER)
    knob(d, -17)
    return d


def scythe():
    """낫 — 곁가지 돋은 초승달. 하얀 초승달 등에 눈꽃 가지가 60° 로 돋고, 이음매에 눈꽃"""
    d = design("scythe", "눈꽃 낫")
    v = d.vox
    C.haft(v, LOOK, -21, 42, rings=(-21, -9, 8, 20), wrap=(-8, 8))
    pts = [(38.0, -2.0), (40.8, -11.0), (38.4, -20.8), (31.0, -29.2), (20.8, -35.2), (10.0, -37.8)]
    for g, n in ((0.14, 9), (0.3, 12), (0.46, 11), (0.62, 9)):
        y, z, a = C.along(pts, g, side=-3.4)
        for q, k in ((58, 1.0), (24, 0.6)):
            C.spike(v, y, z, a + q, n * k, 3.0 * (1.0 if k == 1.0 else 0.8), CRYST, RIM, t=0.5, light=(9, 13), dark=(5, 9))
    cells = K.band(pts, [4.8, 5.4, 5.0, 4.0, 2.6, 0.5])
    C.bent(v, cells, 1, CRYST, RIM, t=0.875, light=(8, 13), dark=(3, 9), split=-0.1, vein=SILK, line=(0.12, 0.76), back=SILVER)
    flake(relief(v, 1.125, 0.25), 38.5, 0.5, 13.5, rot=30, hw=1.15, twigs=((0.55, 0.3),), hub=0.4, only=lambda a: a != 270)
    K.gem(d, 38.5, 0.5, 3.2, 2.125, SAPH, name="saph")
    knob(d, -21)
    return d


def hammer():
    """망치 — 육각 결정. 여섯모로 깎은 큰 결정 기둥을 은띠로 물렸다. 양 끝 타격면에 눈꽃"""
    d = design("hammer", "눈꽃 망치")
    v = d.vox
    C.haft(v, LOOK, -13, 12, rings=(-6, 6), wrap=(-5, 5))
    yc, R = 19.0, 9.0
    for zc in range(0, 15):
        k = R - (1.0 if zc >= 13 else 0.0) - (0.0 if zc < 13 else 0.4 * (zc - 12))
        band = zc in (4, 5, 11)
        for y in range(9, 29):
            dy = abs(y + 0.5 - yc)
            if dy >= k:
                continue
            x = min(k * 0.62, (k - dy) * 1.24 + 0.6)
            x = round(x * 2) / 2.0 + (0.5 if band else 0)
            up = y + 0.5 > yc
            for sg in (1, -1):
                v.put(y, zs(zc, sg), x, SILVER if band else CRYST, 0 if band else lv(0.5 + (y + 0.5 - yc) / 18.0, 4, 13) - (1 if sg > 0 else 0))
            del up
    for sg in (1, -1):  # 타격면의 눈꽃 (끝 면)
        z = zs(14, sg)
        for y in range(11, 27):
            for i in range(-5, 5):
                dy, dx = y + 0.5 - yc, i + 0.5
                if abs(dy) > 7 or abs(dx) > (R - abs(dy)) * 1.1:
                    continue
                th = math.degrees(math.atan2(dx * 1.25, dy)) % 60
                on = min(th, 60 - th) * math.pi / 180 * math.hypot(dy, dx * 1.25) < 0.72
                if on:
                    v.put(y, z, 0, SILK, 0, x0=i, x1=i + 1)
    flake(lambda y, z, layer, m, a: v.put(y, z, 5.75 + 0.25 * layer, m, a), 19, 0, 8.4, rot=0, hw=0.95, twigs=((0.62, 0.3),), hub=0.42, lo=9)
    K.gem(d, 19, 0, 2.8, 6.75, SAPH, name="saph")
    for z, n in ((-8, 6), (0, 9), (7, 6)):
        C.spike(v, 27.4, z + (0.5 if z else 0), 0, n, 3.6, CRYST, RIM, t=1.0, light=(9, 13), dark=(5, 9))
    v.rect(8, 11, -2, 2, 1.75, SILVER)
    knob(d, -13)
    return d


def shield():
    """방패 — 큰 눈꽃. 짙은 남색 육각 판 위에 눈꽃 하나가 가득 피었다"""
    d = design("shield", "눈꽃 방패")
    v = d.vox
    xb, cy = 1.0, 3.0
    for y in range(-19, 25):
        for z in range(-15, 15):
            dy, dz = abs(y + 0.5 - cy) / 1.22, abs(z + 0.5)
            q = max(dz, dz * 0.5 + dy * 0.866)
            if q >= 14.4:
                continue
            up = (y + 0.5 - cy) / 40.0 + 0.5
            if q > 13.3:
                v.put(y, z, 0, RIM, lv(up, 1, 6), x0=xb, x1=1.75)
            elif q > 11.4:
                v.put(y, z, 0, CRYST, lv(up, 5, 12) - (1 if z > 0 else 0), x0=xb, x1=2.25)
            elif q > 10.4:
                v.put(y, z, 0, SILVER, 0, x0=xb, x1=2.0)
            else:
                v.put(y, z, 0, SILK, 0, x0=xb, x1=1.75)

    def put(y, z, layer, m, a):
        v.put(y, z, 0, m, a, x0=xb, x1=2.25 + 0.25 * layer)
    tmp = []
    flake(lambda y, z, layer, m, a: tmp.append((y, z, layer, m, a)), 0, 0, 13.4, rot=0, hw=1.15, twigs=((0.4, 0.36), (0.68, 0.26)), hub=0.3, lo=8)
    done = {}
    for y, z, layer, m, a in tmp:
        done[(y, z)] = (layer, m, a)
    for y in range(-19, 25):  # 위아래로 조금 늘린 눈꽃
        for z in range(-15, 15):
            c = done.get((int(math.floor((y + 0.5 - cy) / 1.22)), z))
            if c:
                put(y, z, *c)
    K.gem(d, cy, 0, 4.0, 0.75, SAPH, x=2.875, name="saph")
    v.rect(-3, 3, -1, 1, 0.0, SILK, x0=-0.5, x1=0.5)
    for y in (-4, 3):
        v.rect(y, y + 1, -1, 1, 0.0, SILVER, x0=-0.5, x1=1.0)
    return C.L.lift(d)


def bow():
    """활 — 눈꽃 가지 활. 눈꽃의 두 갈래가 길게 휘어 활이 되고, 마디마다 곁가지가 돋는다"""
    d = design("bow", "눈꽃 활")
    v = d.vox
    for sg in (1, -1):
        def m(p):
            return (p[0] * sg, p[1])
        pts = [m(p) for p in ((3.0, -4.0), (9.0, -7.8), (16.0, -8.0), (22.0, -4.0), (27.0, 2.4), (32.0, 6.4))]
        for g, n in ((0.24, 9.0), (0.44, 10.0), (0.64, 8.0)):
            y, z, a = C.along(pts, g, side=1.6 * sg)
            C.spike(v, y, z, a - 58 * sg, n, 3.0, CRYST, RIM, t=0.5, light=(9, 13), dark=(5, 9))
            y, z, a = C.along(pts, min(1, g + 0.05), side=-1.0 * sg)
            C.spike(v, y, z, a + 54 * sg, n * 0.55, 2.4, CRYST, RIM, t=0.5, light=(9, 13), dark=(5, 9))
        cells = K.band(pts, [2.4, 2.8, 2.6, 2.1, 1.6, 0.5])
        C.bent(v, cells, sg, CRYST, RIM, t=1.0, light=(8, 13), dark=(4, 9), split=0.1, vein=SILK, line=(0.12, 0.8))
    d.box(-0.125, 0.125, -29.5, 29.5, 5.75, 6.05, K.line_mat("#5872ff", "#bcd0ff", "#ffffff"), 15, name="string", faces=("west", "east", "north", "south"))
    v.rect(-4, 4, -4, -1, 0.875, SILK)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -4, -1, 1.0, CORD, 7)
    flake(relief(v, 1.0, 0.25), 0, -7, 9.4, rot=30, hw=1.05, twigs=((0.6, 0.3),), hub=0.42, only=lambda a: a != 90)
    K.gem(d, 0, -7, 2.7, 1.875, SAPH, name="saph")
    return d


def wand():
    """완드 — 떠 있는 눈꽃. 은빛 받침 위로 큰 눈꽃이 떠서 돌고, 가운데 사파이어가 빛난다"""
    d = design("wand", "눈꽃 완드")
    v = d.vox
    C.haft(v, LOOK, -13, 22, rings=(-13, -6, 5, 13), wrap=(-5, 5))
    for sg in (1, -1):
        for (y, z), (g, u) in K.band(sg_pts([(21.0, 1.6), (24.0, 6.4), (30.0, 8.4), (35.0, 6.6)], sg), [2.2, 2.3, 1.7, 0.5]).items():
            v.put(y, z, 1.25 - 0.5 * (g > 0.6), SILVER if g < 0.8 else RIM, 0 if g < 0.8 else 5)
    cy = 43
    flake(relief(v, 0.75, 0.375), cy, 0, 18.0, rot=0, hw=1.25, twigs=((0.4, 0.34), (0.68, 0.25)), hub=0.27)
    for sx in (1, -1):  # 직각으로 엇갈린 갈래 (두께 쪽)
        for y0, y1, a, b in ((cy - 1, cy + 1, 2.0, 9.0), (cy + 1, cy + 3, 5.0, 6.0), (cy - 3, cy - 1, 5.0, 6.0)):
            for y in range(y0, y1):
                for z in (-1, 0):
                    v.put(y, z, 0, CRYST, 11, x0=min(sx * a, sx * b), x1=max(sx * a, sx * b))
        for y in (cy - 1, cy):
            for z in (-1, 0):
                v.put(y, z, 0, RIM, 6, x0=min(sx * 9.0, sx * 10.5), x1=max(sx * 9.0, sx * 10.5))
    K.gem(d, cy, 0, 4.0, 2.5, SAPH, name="saph")
    v.rect(19, 23, -3, 3, 1.75, SILVER)
    for y, z, r in ((56, 14, 1.3), (30, -14, 1.2), (59, -10, 1.0)):
        K.gem(d, y, z, r, 0.625, SAPH, name="shard")
    knob(d, -13)
    return d


def scepter():
    """홀 — 눈꽃성의 첨탑. 자루 끝에 얼음 여왕의 성이 서 있고, 뾰족지붕 꼭대기에 눈꽃이 피었다"""
    d = design("scepter", "눈꽃 홀")
    v = d.vox
    C.haft(v, LOOK, -11, 24, rings=(-11, 8, 15), wrap=(-8, 8))
    for y, r in ((21, 4), (22, 5), (23, 6)):  # 받침
        C.octo(v, y, 1, r, SILVER)
    for y in range(24, 39):  # 큰 탑
        w = 4 if y > 25 else 5
        for z in range(-w, w):
            win = 28 <= y < 34 and z in (-1, 0)
            v.put(y, z, 3.5 if w == 4 else 4.5, GLINT if win else CRYST, (y % 3) * 2 if win else lv((y - 24) / 15.0, 6, 12) - (2 if z > 0 else 0) - (1 if y % 5 == 0 else 0))
    C.octo(v, 39, 1, 6, SILVER)
    for i in range(14):  # 뾰족지붕
        w = max(1, int(round(5 * (1 - i / 14.0))))
        for z in range(-w, w):
            v.put(40 + i, z, max(0.5, round(4.5 * (1 - i / 14.0) * 2) / 2.0), SILK if i < 12 else SILVER, 0)
    for sg in (1, -1):  # 곁탑 둘
        for y in range(27, 37):
            for zc in range(6, 10):
                win = 30 <= y < 33 and zc in (7, 8)
                v.put(y, zs(zc, sg), 1.75, GLINT if win else CRYST, 4 if win else lv((y - 27) / 10.0, 5, 11) - (2 if sg > 0 else 0))
        for y in range(24, 27):
            for zc in range(4, 9 - (26 - y)):
                v.put(y, zs(zc, sg), 1.75, SILVER)
        for zc in range(5, 11):
            v.put(37, zs(zc, sg), 2.25, SILVER)
        for i in range(8):
            w = max(1, int(round(3 * (1 - i / 8.0))))
            for q in range(-w, w):
                v.put(38 + i, zs(8 + q, sg), max(0.5, 2.0 - 0.25 * i), SILK if i < 7 else RIM, 0 if i < 7 else 5)
    flake(relief(v, 0.5, 0.25), 59, 0, 8.6, rot=0, hw=0.95, twigs=((0.58, 0.32),), hub=0.36)
    K.gem(d, 59, 0, 2.3, 1.375, SAPH, name="saph")
    K.gem(d, 24.6, 0, 2.2, 5.0, SAPH, name="saph")
    knob(d, -11)
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (196, 214, 255)
NOTES = {"sword": "눈꽃에서 솟은 검", "dagger": "결정 발톱", "axe": "반쪽 눈꽃", "lance": "눈꽃 고리 창", "scythe": "가지 돋은 초승달", "hammer": "육각 결정", "shield": "큰 눈꽃",
         "bow": "눈꽃 가지 활", "wand": "떠 있는 눈꽃", "scepter": "눈꽃성의 첨탑"}
icon = C.icon_maker(np.concatenate([_hx("#0a0c3c", "#141a68", "#2430a4", "#4254de"), _steps(8, "#3a48c4", "#5c76ec", "#88a8ff", "#b2ccff", "#d2e6ff", "#ecf7ff", "#ffffff"), _hx("#1c2150", "#3c4688", "#7080c6")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
