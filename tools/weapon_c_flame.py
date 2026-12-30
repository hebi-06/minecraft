#!/usr/bin/env python3
"""불꽃 무기 (희귀 · 40렙) — 컨셉 무기 새 디자인 12번 (2026-12-30).

디자인 — 「전쟁의 신이 지핀 불꽃」: 화로에서 막 꺼낸 달군 쇠. 물결치는 날 (플랑베르주) 이 뿌리의 검붉은 색에서 끝의 샛노란 색으로 달아오르고, 쇠 화로 속에서 불씨가 뛴다.
  · 물결치는 날 · 달군 쇠의 번지는 색 · 검은 쇠 화로 · 청동과 투구의 붉은 깃. (사용자가 싫어한 불꽃 판은 쓰지 않음 — 불은 화로 · 횃불 속에만.
    레바테인 = 검정 + 진홍 + 사슬이라 여기는 주황 · 노랑 + 청동으로 갈라 둠)
  종류마다: 검 = 물결 큰칼 · 단검 = 물결 발톱 · 도끼 = 달군 도끼 · 창 = 깃 단 물결창 · 낫 = 달군 초승달 · 망치 = 쇠 화로 · 방패 = 전쟁의 투구 · 활 = 달군 뿔 활 · 완드 = 횃불 · 홀 = 타는 해.
방식 · 규칙은 weapon_c_abyss.py 와 같음 (면은 희귀라 적게).

  python3 tools/weapon_c_flame.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, _hx, _steps, design, flow, grad, lv, metal, sg_pts, zs  # noqa: E402

IRON = metal("eiron", "#0c0706", "#201312", "#39251f", "#5e4033", "#92684e")
HOT = grad("ehot", 14, "#5c0a02", "#ac1c02", "#ee4004", "#ff7008", "#ffa414", "#ffd434", "#fff28c", emit=11)
RIM = grad("erim", 7, "#ffb010", "#ffd02a", "#ffea60", "#fffab8", emit=15, edge=False)
EMBER = flow("eember", "#e03402", "#ff7a0c", "#ffc42a", "#fff4a4", lam=12, noise=0.3)
BRASS = metal("ebrass", "#3a1202", "#7e3204", "#cc6608", "#ff9c18", "#ffd050")
PLUME = grad("eplume", 10, "#4c0408", "#98080e", "#e01c14", "#ff5030", "#ff9468", emit=3)
HIDE = metal("ehide", "#160605", "#30100c", "#521c14", "#7e3022", "#b05038")
CORD = grad("ecord", 10, "#7c3a08", "#c47212", "#f4aa2c", "#ffe07c", emit=1)
COAL = K.gem_mat("#c42a02", "#ff6a06", "#ffb41e", "#ffec88", "#ffffff")
LOOK = C.Look(IRON, HOT, RIM, EMBER, HIDE, CORD, 6)


def flamberge(v, y0, y1, half, amp=1.7, lam=11.0, t=0.875, ph=0.0, iron=0.0, core=True, lo=1):
    """물결치는 양날: half = [(y, 반폭)], 두 날이 나란히 물결침. 뿌리 (iron 비율까지) 는 검은 쇠, 위로 갈수록 달아오름"""
    for y in range(y0, y1):
        g = (y - y0) / float(y1 - y0 - 1)
        w = C.at(half, y + 0.5)
        c = amp * min(1.0, 1.4 * g + 0.15) * math.sin(2 * math.pi * ((y - y0) / lam + ph)) * min(1.0, w / 2.5)
        a, b = int(round(c - w)), int(round(c + w))
        if b <= a:
            b = a + 1
        for z in range(a, b):
            k = min(z - a, b - 1 - z)
            u = (z + 0.5 - c) / max(0.5, w)
            if k == 0:
                v.put(y, z, 0.25, RIM, lv(g, 0, 6))
            elif core and abs(z + 0.5 - c) < 1.0 and 0.04 < g < 0.86:
                v.put(y, z, t, EMBER, 0)
            elif g < iron - 0.05 * abs(u):
                v.put(y, z, t, IRON)
            else:
                v.put(y, z, t - (0.25 if k == 1 else 0.0), HOT, min(13, lv(0.78 * g + 0.26 * abs(u), lo, 12) - (1 if u > 0 else 0)))


def wavy(cells, n, depth=0.2, ph=0.0, side=1):
    """K.band 의 칸에서 side 쪽 가장자리를 물결치게 깎음"""
    return {c: (g, u) for c, (g, u) in cells.items() if u * side < 1.0 - depth * (0.5 + 0.5 * math.sin(2 * math.pi * (g * n + ph))) * min(1.0, (1 - g) * 5)}


def heated(v, cells, inner=1, t=0.875, back=0.5, upto=0.6, lo=1):
    """달군 굽은 날: 등은 검은 쇠, 날 쪽 · 끝 쪽으로 달아오름"""
    dist = K.edge_dist(set(cells))
    for (y, z), (g, u) in sorted(cells.items()):
        w = u * inner
        if dist[(y, z)] == 0 and (w > 0 or g > 0.72):
            v.put(y, z, 0.25, RIM, lv(g, 1, 6))
        elif w < -back and g < upto:
            v.put(y, z, t + 0.125, IRON)
        elif -back <= w < -back + 0.22 and 0.05 < g < 0.8:
            v.put(y, z, t, EMBER, 0)
        else:
            v.put(y, z, t - (0.25 if dist[(y, z)] <= 1 else 0), HOT, lv(0.55 * g + 0.3 * (w + 1) / 2 + 0.05, lo, 13))


def plume(v, y, z, ang, n, w=3.0, t=0.75, droop=26, mat=None):
    """붉은 깃: (y, z) 에서 ang 도로 나와 droop 만큼 휘며 늘어짐"""
    pts, a, p = [(y, z)], ang, (y, z)
    for i in range(4):
        r = math.radians(a)
        p = (p[0] + math.cos(r) * n / 4.0, p[1] + math.sin(r) * n / 4.0)
        pts.append(p)
        a += droop
    for (yy, zz), (g, u) in sorted(K.band(pts, [w * 0.5, w, w * 0.95, w * 0.7, 0.5]).items()):
        v.put(yy, zz, t if g < 0.6 else t - 0.25, mat or PLUME, max(0, min(9, lv(1 - g, 2, 8) + (1 if u < 0 else -1) - (2 if int(u * 3 + 9) % 2 else 0))))


def brazier(d, y, z, r, t):
    """불씨 하나: 청동 테를 두른 불꽃 보석"""
    q = r + 1.1
    for yy, zz in C.poly_cells([(y - q, z), (y, z + q), (y + q, z), (y, z - q)]):
        d.vox.put(yy, zz, t - 0.375, BRASS)
    K.gem(d, y, z, r, t, COAL, name="coal")


def knob(d, y):
    v = d.vox
    v.rect(y - 2, y, -2, 2, 1.0, BRASS)
    v.rect(y - 5, y - 2, -2, 2, 1.0, IRON)
    v.rect(y - 4, y - 3, -1, 1, 1.125, EMBER, 0)
    v.rect(y - 6, y - 5, -1, 1, 0.75, BRASS)


# ------------------------------------------------------------ 종류


def sword():
    """검 — 물결 큰칼. 물결치는 넓은 날이 뿌리에서 끝까지 달아오른다. 코등이는 치켜든 청동 뿔"""
    d = design("sword", "불꽃 검")
    v = d.vox
    flamberge(v, 9, 65, [(9, 5.6), (20, 6.8), (40, 6.0), (54, 4.0), (65, 0.6)], amp=1.9, lam=13.0, iron=0.12)
    for sg in (1, -1):
        for (y, z), (g, u) in K.band(sg_pts([(6.0, 2.0), (5.0, 8.0), (7.6, 13.4), (14.0, 16.0)], sg), [2.4, 2.4, 2.0, 0.5]).items():
            v.put(y, z, 1.375 - (0.25 if g > 0.6 else 0), BRASS if g < 0.72 else HOT, 0 if g < 0.72 else lv((g - 0.72) / 0.28, 5, 12))
        for (y, z), (g, u) in K.band(sg_pts([(4.4, 6.0), (0.6, 9.4), (-2.6, 9.0)], sg), [1.5, 1.2, 0.5]).items():
            v.put(y, z, 1.0, IRON)
    v.rect(3, 10, -3, 3, 1.5, IRON)
    brazier(d, 6.6, 0, 3.0, 2.25)
    C.grip(v, LOOK, -6, 3)
    knob(d, -6)
    return d


def dagger():
    """단검 — 물결 발톱. 물결치며 휘는 달군 날"""
    d = design("dagger", "불꽃 단검")
    v = d.vox
    cells = K.band([(5.0, 0.0), (10.0, 1.2), (15.0, -0.2), (19.0, -3.8), (21.8, -8.6), (22.4, -14.0)], [3.1, 4.2, 3.9, 3.0, 1.8, 0.4])
    cells = wavy(wavy(cells, 3.0, 0.3, 0.1, 1), 3.0, 0.3, 0.6, -1)
    heated(v, cells, 1, back=0.42, upto=0.5)
    for sg in (1, -1):
        for (y, z), (g, u) in K.band(sg_pts([(3.6, 1.0), (3.6, 5.4), (6.6, 8.0)], sg), [1.6, 1.4, 0.5]).items():
            v.put(y, z, 1.0, BRASS)
    v.rect(2, 6, -2, 2, 1.0, IRON)
    brazier(d, 4, 0, 1.9, 1.5)
    K.grip(v, -3, 2, HIDE, CORD, BRASS, 0.625, 3, 6)
    v.rect(-5, -3, -2, 2, 0.875, IRON)
    v.rect(-6, -5, -1, 1, 0.75, BRASS)
    return d


def axe():
    """도끼 — 달군 도끼. 날 끝이 불길처럼 물결치고, 도끼눈의 화로에서 열이 번져 나간다"""
    d = design("axe", "불꽃 도끼")
    v = d.vox
    C.haft(v, LOOK, -11, 37, rings=(-11, 7, 36), wrap=(-7, 7))
    cy, cz = 23.5, 2.0
    S = C.poly_cells([(33, -3), (37, -9), (44, -12), (53, -11.6), (46.6, -17.4), (46.4, -23.0), (39.6, -22.6), (37.6, -29.0), (30.6, -26.2), (23.5, -31.6), (16.4, -26.2), (9.4, -29.0), (7.4, -22.6), (0.6, -23.0), (0.4, -17.4), (-6, -11.6), (3, -12), (10, -9), (14, -3)])
    dist = K.edge_dist(S)
    for (y, z), k in sorted(dist.items()):
        dy, dz = y + 0.5 - cy, z + 0.5 - cz
        g = math.hypot(dy * 0.82, dz) / 31.0
        if k == 0 and g > 0.5:
            v.put(y, z, 0.25, RIM, lv(1.3 - g, 1, 6))
        elif g < 0.44:
            v.put(y, z, 1.25, IRON)
        elif g < 0.5:
            v.put(y, z, 1.125, EMBER, 0)
        else:
            v.put(y, z, 1.0 if k > 1 else 0.75, HOT, lv((g - 0.48) / 0.5, 2, 12))
    for a in ((31, 3, 50, 13, 5.6), (23.5, 4, 90, 14, 6.0), (16, 3, 130, 13, 5.6)):
        C.spike(v, *a, HOT, RIM, t=0.875, light=(5, 13), dark=(1, 9))
    v.rect(14, 33, -3, 4, 1.625, IRON)
    for y in (14, 32):
        v.rect(y, y + 1, -4, 5, 1.875, BRASS)
    brazier(d, 23.5, 0, 4.0, 2.375)
    v.rect(37, 40, -2, 2, 1.25, BRASS)
    v.rect(40, 42, -1, 1, 0.875, EMBER, 0)
    knob(d, -11)
    return d


def lance():
    """창 — 깃 단 물결창. 물결치는 긴 창날 밑으로 투구의 붉은 깃이 양쪽으로 늘어진다"""
    d = design("lance", "불꽃 창")
    v = d.vox
    C.haft(v, LOOK, -17, 28, rings=(-17, -8, 7), wrap=(-7, 7))
    for sg in (1, -1):
        plume(v, 20, 2.0 * sg, 74 * sg, 17, w=3.0, droop=26 * sg)
    flamberge(v, 28, 66, [(28, 3.4), (35, 6.8), (46, 5.6), (57, 3.2), (66, 0.6)], amp=1.7, lam=10.5, t=1.0, iron=0.1)
    for sg in (1, -1):
        for (y, z), (g, u) in K.band(sg_pts([(25.0, 2.0), (25.4, 7.0), (30.0, 10.6), (36.6, 10.6)], sg), [2.2, 2.2, 1.7, 0.5]).items():
            v.put(y, z, 1.25 - (0.25 if g > 0.6 else 0), BRASS if g < 0.7 else HOT, 0 if g < 0.7 else lv((g - 0.7) / 0.3, 5, 12))
    v.rect(17, 29, -2, 2, 1.625, IRON)
    for y in (17, 22, 28):
        v.rect(y, y + 1, -3, 3, 1.875, BRASS)
    brazier(d, 25.4, 0, 2.5, 2.375)
    knob(d, -17)
    return d


def scythe():
    """낫 — 달군 초승달. 검은 쇠등 아래로 물결치는 날이 달아올라 있다"""
    d = design("scythe", "불꽃 낫")
    v = d.vox
    C.haft(v, LOOK, -21, 42, rings=(-21, -9, 8, 20), wrap=(-8, 8))
    pts = [(38.0, -1.0), (41.0, -10.8), (38.6, -20.8), (31.0, -29.4), (20.8, -35.4), (9.6, -38.0)]
    for g, n in ((0.16, 7.0), (0.32, 8.0), (0.48, 7.0)):
        y, z, a = C.along(pts, g, side=-3.6)
        C.spike(v, y, z, a + 52, n, 4.4, HOT, RIM, t=0.75, light=(4, 13), dark=(1, 8))
    heated(v, wavy(K.band(pts, [5.4, 6.6, 6.2, 5.0, 3.2, 0.5]), 5.0, 0.34, 0.2, 1), 1, t=0.875, back=0.4, upto=0.72)
    v.rect(33, 45, -3, 3, 1.75, IRON)
    for y in (33, 44):
        v.rect(y, y + 1, -4, 4, 2.0, BRASS)
    plume(v, 40, 3.0, 62, 15, w=3.2, droop=24)
    brazier(d, 39, 0, 3.0, 2.5)
    knob(d, -21)
    return d


def hammer():
    """망치 — 쇠 화로. 타오르는 화로를 통째로 휘두른다. 쇠창살 사이로 불씨가 보이고 타격면은 벌겋게 달았다"""
    d = design("hammer", "불꽃 망치")
    v = d.vox
    C.haft(v, LOOK, -13, 13, rings=(-6, 6), wrap=(-5, 5))
    yc = 19
    for zc in range(0, 14):
        for y in range(10, 28):
            dy = abs(y + 0.5 - yc)
            ring = zc in (4, 5, 10, 11)
            face = zc >= 12
            lid = dy > 7
            x = 5.5 - (0.75 if dy > 8 else 0)
            for sg in (1, -1):
                z = zs(zc, sg)
                if face:
                    v.put(y, z, x + (0.25 if zc == 12 else -0.5), HOT if zc == 12 else RIM, lv((y - 10) / 17.0, 3, 10) if zc == 12 else lv((y - 10) / 17.0, 0, 5))
                elif ring or lid:
                    v.put(y, z, x + (0.5 if ring else 0.25), IRON if not (ring and dy > 8) else BRASS)
                elif zc in (0, 2, 7) and zc != 0:
                    v.put(y, z, x + 0.125, IRON)
                else:
                    v.put(y, z, x - 0.75, EMBER, 1 if dy < 3 else 0)
    for sg in (1, -1):
        C.spike(v, 27.4, 8.0 * sg, 10 * sg, 8, 4.4, HOT, RIM, t=1.25, light=(4, 13), dark=(2, 9))
        for y in (13, 24):
            v.put(y, zs(4, sg), 6.25, BRASS)
            v.put(y, zs(10, sg), 6.25, BRASS)
    C.spike(v, 27.4, 0.0, 0, 11, 5.0, HOT, RIM, t=1.5, light=(4, 13), dark=(2, 9))
    brazier(d, 19, 0, 4.2, 6.75)
    v.rect(7, 12, -2, 2, 1.75, BRASS)
    knob(d, -13)
    return d


HELM = [  # 전쟁의 투구 오른쪽 반 (가운데에서 바깥으로): b 청동 · B 밝은 청동 · k 어두운 틈 · e 타는 눈
    "Bb......",
    "Bbbb....",
    "Bbbbbb..",
    "Bbbbbbb.",
    "Bbbbbbb.",
    "Bbbbbbbb",
    "BBBBBBBB",
    "Bbbkkkbb",
    "Bbkeeekb",
    "Bbkkeekb",
    "Bb.kkkbb",
    "Bb.kkbbb",
    "Bb..kbbb",
    "Bb..kbbb",
    "Bb..kbbb",
    "Bb..kbb.",
    "B...kbb.",
    "....kbb.",
    "....kb..",
    ".....b..",
]


def shield():
    """방패 — 전쟁의 투구. 검은 쇠 방패에 청동 투구가 새겨져 있고, 눈구멍에서 불이 탄다. 위로 붉은 깃"""
    d = design("shield", "불꽃 방패")
    v = d.vox
    xb = 1.0
    cells = C.poly_cells([(17, -10), (20, -6), (20, 6), (17, 10), (10, 12.4), (-6, 11.4), (-14, 6), (-19, 0), (-14, -6), (-6, -11.4), (10, -12.4)])
    for (y, z), k in sorted(K.edge_dist(cells).items()):
        g = (y + 19) / 39.0
        if k == 0:
            v.put(y, z, 0, RIM, lv(g, 0, 6), x0=xb, x1=1.75)
        elif k <= 2:
            v.put(y, z, 0, HOT, lv(g, 2, 11) - (k - 1), x0=xb, x1=2.125)
        elif k == 3:
            v.put(y, z, 0, BRASS, 0, x0=xb, x1=2.375)
        else:
            v.put(y, z, 0, IRON, 0, x0=xb, x1=1.875)
    for r, line in enumerate(HELM):
        for c, ch in enumerate(line):
            if ch == ".":
                continue
            for z in (c, -1 - c):
                y = 11 - r
                if ch == "e":
                    v.put(y, z, 0, EMBER, 1, x0=xb, x1=2.5)
                elif ch == "k":
                    v.put(y, z, 0, IRON, 0, x0=xb, x1=2.25)
                else:
                    v.put(y, z, 0, BRASS, 0, x0=xb, x1=3.0 if ch == "B" else 2.75)
    for y in range(8, 27):  # 투구의 깃 (부채꼴)
        for z in range(-9, 9):
            dy, dz = y + 0.5 - 9, z + 0.5
            r, th = math.hypot(dy, dz), math.degrees(math.atan2(dz, dy))
            edge = 16.0 - (1.4 if int((th + 60) / 9.0) % 2 else 0.0)
            if abs(th) < 47 and 4.0 < r < edge and (r > 7 or dy > 3):
                band = int((th + 60) / 9.0) % 2
                v.put(y, z, 0, PLUME, max(0, lv(1 - r / 17.0, 1, 7) + (2 if band else 0)), x0=xb, x1=2.625 if band else 2.5)
    K.gem(d, 9.4, 0, 2.2, 0.75, COAL, x=2.9, name="coal")
    v.rect(-3, 3, -1, 1, 0.0, HIDE, x0=-0.5, x1=0.5)
    for y in (-4, 3):
        v.rect(y, y + 1, -1, 1, 0.0, BRASS, x0=-0.5, x1=1.0)
    return C.L.lift(d)


def bow():
    """활 — 달군 뿔 활. 청동 손잡이에서 뻗은 뿔 둘이 끝으로 갈수록 달아올라 물결친다"""
    d = design("bow", "불꽃 활")
    v = d.vox
    for sg in (1, -1):
        def m(p):
            return (p[0] * sg, p[1])
        pts = [m(p) for p in ((3.0, -4.0), (9.0, -7.8), (16.0, -8.0), (22.0, -4.0), (27.0, 2.4), (33.0, 6.6))]
        cells = wavy(K.band(pts, [3.0, 3.8, 3.6, 2.9, 2.2, 0.5]), 3.6, 0.36, 0.0, sg)
        dist = K.edge_dist(set(cells))
        for (y, z), (g, u) in sorted(cells.items()):
            w = u * sg
            if dist[(y, z)] == 0 and (w > 0 or g > 0.84):
                v.put(y, z, 0.375, RIM, lv(g, 0, 6))
            elif g < 0.3 - 0.12 * w:
                v.put(y, z, 1.125, IRON)
            elif -0.35 < w < 0.05 and g < 0.86:
                v.put(y, z, 1.0, EMBER, 0)
            else:
                v.put(y, z, 1.0 - (0.25 if dist[(y, z)] == 0 else 0), HOT, lv(0.8 * g + 0.15 * w, 1, 13))
        for g, n in ((0.36, 7.0), (0.58, 6.4)):
            y, z, a = C.along(pts, g, side=0.6 * sg)
            C.spike(v, y, z, a - 48 * sg, n + 2.4, 4.4, HOT, RIM, t=0.625, light=(5, 13), dark=(2, 9))
    d.box(-0.125, 0.125, -30.5, 30.5, 5.75, 6.05, K.line_mat("#ff7a0c", "#ffc42a", "#fff4a4"), 15, name="string", faces=("west", "east", "north", "south"))
    v.rect(-4, 4, -4, -1, 0.875, HIDE)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -4, -1, 1.0, CORD, 6)
    for y, z in C.poly_cells([(6, -2), (6, -7), (2.4, -11.4), (-2.4, -11.4), (-6, -7), (-6, -2), (-3, -4), (3, -4)]):
        v.put(y, z, 1.375, BRASS)
    brazier(d, 0, -7, 2.9, 2.0)
    return d


def wand():
    """완드 — 횃불. 청동 테를 두른 쇠 화로에서 네모난 불길이 솟구친다"""
    d = design("wand", "불꽃 완드")
    v = d.vox
    C.haft(v, LOOK, -13, 22, rings=(-13, -6, 5, 13), wrap=(-5, 5))
    prof = (24, 21, 24, 18, 20, 13, 9, 5)  # 가운데에서 바깥으로 불길의 높이 (한 칸마다)
    for i, n in enumerate(prof):
        for sg in (1, -1):
            h = n - (3 if sg > 0 and i in (1, 3, 5) else 0)
            for q in range(h):
                g = q / float(h)
                x = max(0.75, round((6.0 - 0.62 * i) * (1 - 0.72 * g) * 1.0) / 1.0)
                core = i <= 2 and g < 0.55
                v.put(31 + q, zs(i, sg), x, EMBER if core else HOT if g < 0.93 else RIM, 1 if core else max(1, lv(1 - g, 2, 13)) if g < 0.93 else 0)
    for y, r, m in ((21, 3, IRON), (22, 4, IRON), (23, 5, BRASS), (24, 6, IRON), (25, 6, IRON)):
        C.octo(v, y, 1, r, m)
    for y in range(26, 32):  # 화로의 창살
        for z in range(-7, 7):
            bar = z in (-7, -4, -1, 0, 3, 6) or y in (26, 31)
            v.put(y, z, 6.0 if abs(z + 0.5) < 5 else 4.5, (BRASS if y == 31 else IRON) if bar else EMBER, 0 if bar else 1)
    for sg in (1, -1):
        for (y, z), (g, u) in K.band(sg_pts([(24.0, 6.0), (27.0, 10.0), (33.0, 12.0), (39.0, 11.0)], sg), [2.0, 2.0, 1.5, 0.5]).items():
            v.put(y, z, 1.25 - (0.25 if g > 0.6 else 0), BRASS if g < 0.7 else HOT, 0 if g < 0.7 else lv((g - 0.7) / 0.3, 5, 12))
    for y, z, r in ((59, 4, 1.4), (56, -8, 1.2), (50, 11, 1.1), (62, -2, 1.0)):
        K.gem(d, y, z, r, 0.75, COAL, name="spark")
    brazier(d, 28.6, 0, 2.5, 6.75)
    knob(d, -13)
    return d


def scepter():
    """홀 — 타는 해. 청동 고리 속의 불덩이에서 달군 햇살 여덟이 물결치며 뻗는다"""
    d = design("scepter", "불꽃 홀")
    v = d.vox
    C.haft(v, LOOK, -11, 35, rings=(-11, 8, 15), wrap=(-8, 8))
    cy = 41
    for i in range(8):
        a = 45.0 * i
        n = 20.0 if i in (0,) else 17.0 if i in (2, 6) else 9.0 if i == 4 else 15.0
        r = math.radians(a)
        pts = []
        for j in range(5):  # 물결치는 햇살
            s = 7.0 + (n - 7.0) * j / 4.0
            q = (0.0, 1.3, -1.1, 0.8, 0.0)[j] * (1 if i % 2 else -1)
            pts.append((cy + math.cos(r) * s - math.sin(r) * q, math.sin(r) * s + math.cos(r) * q))
        cells = K.band(pts, [2.9, 2.7, 2.2, 1.6, 0.5])
        dist = K.edge_dist(set(cells))
        for (y, z), (g, u) in cells.items():
            if dist[(y, z)] == 0 and g > 0.2:
                v.put(y, z, 0.375, RIM, lv(g, 0, 6))
            else:
                v.put(y, z, 1.0, HOT, lv(g, 2, 12) - (1 if u > 0 else 0))
    for i in range(-9, 9):
        for j in range(-9, 9):
            a, b = abs(i + 0.5), abs(j + 0.5)
            r = max(a, b, (a + b) * 0.74)
            if r < 8.2:
                ring = r >= 6.2
                v.put(cy + i, j, 1.75 if ring else max(1.0, 3.5 - 0.25 * int(r)), BRASS if ring else EMBER, 0 if ring else (1 if r < 4 else 0))
    K.gem(d, cy, 0, 4.4, 4.0, COAL, name="coal")
    for sg in (1, -1):
        for (y, z), (g, u) in K.band(sg_pts([(25.0, 2.0), (26.0, 7.0), (31.0, 9.6)], sg), [2.0, 1.8, 0.5]).items():
            v.put(y, z, 1.25, BRASS)
    v.rect(22, 30, -3, 3, 2.0, IRON)
    for y in (22, 29):
        v.rect(y, y + 1, -4, 4, 2.25, BRASS)
    v.rect(25, 27, -1, 1, 2.125, EMBER, 1)
    knob(d, -11)
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (255, 150, 60)
NOTES = {"sword": "물결 큰칼", "dagger": "물결 발톱", "axe": "달군 도끼", "lance": "깃 단 물결창", "scythe": "달군 초승달", "hammer": "쇠 화로", "shield": "전쟁의 투구",
         "bow": "달군 뿔 활", "wand": "횃불", "scepter": "타는 해"}
icon = C.icon_maker(np.concatenate([_hx("#0c0706", "#201312", "#39251f", "#5e4033"), _steps(9, "#5c0a02", "#ac1c02", "#ee4004", "#ff7008", "#ffa414", "#ffd434", "#fffab8"), _hx("#7c3a08", "#c47212", "#f4aa2c"), _hx("#98080e", "#e01c14")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
