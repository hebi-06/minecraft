#!/usr/bin/env python3
"""강철 무기 (일반 · 15 ~ 40렙, 무기 상점 · 깡공) — 컨셉 무기 새 디자인 20번 (2026-12-30).

디자인 — 「용병의 강철」: 잘 벼려 각을 세운 어두운 강철. 능선을 사이에 두고 한 면은 밝고 한 면은 짙으며, 날만 하얗게 갈려 있다. 놋쇠 장식과 검붉은 가죽.
  · 각진 깎은 면 · 하얗게 간 날 · 놋쇠 테 · 검붉은 가죽과 천 · 사슬. 철 (밝은 쇠 · 망치 자국 · 갈색 끈) · 푸른 강철 (새파란 겹판) 과 갈리게 어두운 쇠와 놋쇠로
방식 · 규칙은 weapon_c_abyss.py 와 같음 (일반이라 면을 더 적게).

  python3 tools/weapon_c_steel.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, _hx, _steps, design, grad, lv, metal, sg_pts, zs  # noqa: E402

STEEL = grad("ssteel", 12, "#1e2436", "#38425c", "#5a6888", "#8494b6", "#b8c8e6", emit=2)
RIM = grad("ssrim", 7, "#c8d8f8", "#e8f0ff", "#ffffff", emit=7, edge=False)
DARK = metal("sdark", "#07080e", "#131622", "#232838", "#3a4258", "#5c6880")
BRASS = metal("sbrass", "#4a2404", "#8a4e08", "#cc8a1c", "#f6bc3c", "#ffe48c")
WINE = metal("swine", "#28060c", "#4c0c16", "#7c1622", "#ac2a34", "#de5450")
CORD = grad("scord", 10, "#8a4e08", "#cc8a1c", "#f6bc3c", emit=1)
RED = grad("sred", 8, "#5c0a14", "#98141e", "#d02c30", "#ff6a58", emit=1)
GARNET = K.gem_mat("#5c0a14", "#b01824", "#f04a44", "#ff9c84", "#ffffff", still=True)
LOOK = C.Look(DARK, STEEL, RIM, RED, WINE, CORD, 6, n_plate=12)
HI, LO = (7, 11), (2, 6)


def cut(v, cells, p0, p1, t=1.0, edge=None, light=HI, dark=LO, **kw):
    """각을 세운 강철판"""
    return C.facets(v, cells, p0, p1, STEEL, RIM, t=t, light=light, dark=dark, edge=edge, **kw)


def spike(v, y, z, ang, n, w, t=1.0, **kw):
    return C.spike(v, y, z, ang, n, w, STEEL, RIM, t=t, light=HI, dark=LO, **kw)


def rivet(v, pts, t):
    for y, z in pts:
        v.put(y, z, t, BRASS)


def pommel(v, y):
    """자루 끝: 놋쇠 추"""
    v.rect(y - 3, y, -2, 2, 1.25, BRASS)
    v.rect(y - 4, y - 3, -1, 1, 1.0, BRASS)


def sword():
    """검 — 용병의 큰칼. 날 뿌리 위로 받아치기 갈고리가 솟고, 넓은 양날이 곧게 뻗는다"""
    d = design("sword", "강철 검")
    v = d.vox
    cells = C.poly_cells([(9, -5.0), (17, -5.4), (19, -7.4), (48, -7.0), (66, 0), (48, 7.0), (19, 7.4), (17, 5.4), (9, 5.0)])
    cut(v, cells, (9, 0), (66, 0), 1.125, edge=lambda y, z: y > 18)
    for y in range(12, 46):
        for z in (-1, 0):
            v.paint(y, z, STEEL, 0 if y < 43 else 4)
    for sg in (1, -1):
        spike(v, 13, 5 * sg, 52 * sg, 13, 5.0, 1.0)
        for y, z in C.poly_cells(sg_pts([(3, 1), (8, 1), (8, 10), (12, 15.4), (5, 14.4), (3, 9)], sg)):
            v.put(y, z, 1.375, DARK)
        v.rect(6, 9, *((12, 14) if sg > 0 else (-14, -12)), 1.625, BRASS)
    v.rect(3, 10, -4, 4, 1.5, BRASS)
    K.gem(d, 6.4, 0, 2.8, 2.0, GARNET, emit=4, name="garnet")
    C.grip(v, LOOK, -6, 3)
    pommel(v, -6)
    return d


def dagger():
    """단검 — 놋쇠 등을 댄 각진 발톱"""
    d = design("dagger", "강철 단검")
    v = d.vox
    cells = K.band([(5.0, 0.0), (10.0, 1.0), (15.0, -0.2), (19.0, -3.8), (21.8, -8.6), (22.2, -14.0)], [3.0, 3.9, 3.6, 2.8, 1.7, 0.4])
    C.bent(v, cells, 1, STEEL, RIM, t=0.875, light=HI, dark=LO, split=0.0)
    for (y, z), (g, u) in cells.items():
        if u < -0.6 and g < 0.6:
            v.put(y, z, 1.125, BRASS)
    for sg in (1, -1):
        spike(v, 4, 2 * sg, 74 * sg, 7, 3.4, 0.875)
    v.rect(2, 6, -3, 3, 1.125, DARK)
    v.rect(3, 5, -1, 1, 1.375, BRASS)
    K.grip(v, -3, 2, WINE, CORD, DARK, 0.625, 3, 6)
    v.rect(-6, -3, -2, 2, 0.875, BRASS)
    return d


def axe():
    """도끼 — 미늘 도끼. 초승달 날에 위로는 송곳, 뒤로는 갈고리"""
    d = design("axe", "강철 도끼")
    v = d.vox
    C.pole(v, LOOK, "axe", knob=BRASS)
    head = C.poly_cells([(30, -2), (31, -10), (38, -15), (50, -16.6), (43, -23.4), (33, -27.4), (23.5, -28.4), (14, -27.4), (4, -23.4), (-3, -16.6), (9, -15), (16, -10), (17, -2)])
    for (y, z), k in sorted(K.edge_dist(head).items()):
        up = y + 0.5 > 23.5
        q = (-z - 2) / 26.0
        bev = -z + 0.012 * (y - 23.5) ** 2 > 22.6
        if k == 0 and z < -16:
            v.put(y, z, 0.25, RIM, lv((y + 3) / 53.0, 1, 6))
        elif bev:
            v.put(y, z, 0.75, STEEL, 11 if up else 9)
        else:
            v.put(y, z, 1.125, STEEL, lv(q, 5, 9) if up else lv(q, 1, 5))
    spike(v, 37, 0, 0, 20, 7.0, 1.125)
    hook = K.band([(23.5, 3.0), (25.0, 10.0), (21.0, 16.4), (13.6, 19.0)], [4.0, 3.4, 2.4, 0.5])
    C.bent(v, hook, -1, STEEL, RIM, t=1.0, light=HI, dark=LO, split=0.0)
    v.rect(14, 33, -3, 3, 1.625, DARK)
    for y in (14, 32):
        v.rect(y, y + 1, -4, 4, 1.875, BRASS)
    rivet(v, [(18, -2), (18, 1), (23, -2), (23, 1), (28, -2), (28, 1)], 1.875)
    return d


def lance():
    """창 — 날개창. 넓은 외곬 창날에 위로 휜 날개 둘"""
    d = design("lance", "강철 창")
    v = d.vox
    C.pole(v, LOOK, "lance", knob=BRASS)
    cut(v, C.poly_cells([(28, -3.4), (34, -7.8), (68, 0), (34, 7.8), (28, 3.4)]), (28, 0), (68, 0), 1.125, edge=lambda y, z: y > 33)
    for y in range(33, 52):
        for z in (-1, 0):
            v.paint(y, z, STEEL, 0 if y < 49 else 4)
    for sg in (1, -1):
        wing = K.band(sg_pts([(25.0, 2.0), (25.0, 8.0), (29.0, 13.0), (37.0, 14.6)], sg), [2.6, 2.8, 2.2, 0.5])
        C.bent(v, wing, -sg, STEEL, RIM, t=1.0, light=HI, dark=LO, split=0.0)
        for (y, z), (g, u) in K.band(sg_pts([(17, 2), (13, 5), (7, 6)], sg), [1.4, 2.2, 0.6]).items():  # 검붉은 술
            if not v.has(y, z):
                v.put(y, z, 0.625, RED, lv(1 - g, 2, 6))
    v.rect(17, 29, -2, 2, 1.625, DARK)
    for y in (17, 28):
        v.rect(y, y + 1, -3, 3, 1.875, BRASS)
    K.gem(d, 24.6, 0, 2.6, 2.25, GARNET, emit=4, name="garnet")
    return d


def scythe():
    """낫 — 등에 톱니가 선 각진 외날"""
    d = design("scythe", "강철 낫")
    v = d.vox
    C.pole(v, LOOK, "scythe", knob=BRASS)
    pts = [(38.0, -1.0), (41.0, -11.0), (38.8, -21.0), (31.4, -29.8), (20.8, -35.6), (9.2, -38.2)]
    for g0, n in ((0.12, 7), (0.27, 7), (0.42, 6), (0.57, 5)):
        y, z, a = C.along(pts, g0, side=-3.6)
        spike(v, y, z, a + 48, n + 3, 5.0, 0.875)
    cells = K.band(pts, [4.8, 5.8, 5.6, 4.6, 3.0, 0.5])
    C.bent(v, cells, 1, STEEL, RIM, t=1.0, light=HI, dark=LO, split=-0.05)
    spike(v, 38, 2, 78, 15, 7.0, 1.125)
    v.rect(31, 45, -3, 3, 1.75, DARK)
    for y in (31, 44):
        v.rect(y, y + 1, -4, 4, 2.0, BRASS)
    K.gem(d, 38, 0, 3.0, 2.375, GARNET, emit=4, name="garnet")
    return d


def hammer():
    """망치 — 전쟁 망치. 앞은 네모난 강철 덩이, 뒤는 길게 휜 까마귀 부리"""
    d = design("hammer", "강철 망치")
    v = d.vox
    C.pole(v, LOOK, "hammer", knob=BRASS)
    C.block(v, 12, 26, -6, 6, 4.5, DARK, cut=1.0)
    for z in range(-15, -5):  # 앞 덩이 (끝으로 벌어짐)
        h, x = (7, 4.5) if z > -9 else (9, 5.75)
        for y in range(19 - h, 19 + h):
            k = min(y - 19 + h, 18 + h - y)
            up = y >= 19
            v.put(y, z, x - (1.0 if k == 0 else 0), RIM if z == -15 else STEEL, lv((y - 9) / 19.0, 0, 5) if z == -15 else (lv((y - 9) / 19.0, 5, 10) if up else lv((y - 9) / 19.0, 2, 6)))
    v.rect(11, 27, -9, -8, 5.25, BRASS)
    beak = K.band([(20.0, 5.0), (21.4, 12.0), (18.4, 19.0), (11.0, 24.0)], [6.2, 5.0, 3.4, 0.5])
    C.bent(v, beak, -1, STEEL, RIM, t=2.5, light=HI, dark=LO, split=0.0, bevel=1.0)
    v.rect(12, 27, 5, 7, 4.75, BRASS)
    spike(v, 25, 0, 0, 13, 6.0, 1.5)
    K.gem(d, 19, 0, 4.0, 5.25, GARNET, emit=4, name="garnet")
    v.rect(8, 12, -2, 2, 1.75, BRASS)
    return d


def shield():
    """방패 — 연 방패. 검붉은 바탕을 강철 테로 두르고, 한가운데에 큰 송곳을 박았다"""
    d = design("shield", "강철 방패")
    v = d.vox
    cells = C.poly_cells([(18, -11.4), (22, -7), (23, 0), (22, 7), (18, 11.4), (6, 12.4), (-8, 8.4), (-19, 0), (-8, -8.4), (6, -12.4)])
    for (y, z), k in sorted(K.edge_dist(cells).items()):
        q = (y + 19) / 42.0
        lit = (z < 0) == (y + 0.5 > 4)
        if k == 0:
            v.put(y, z, 0, RIM, lv(q, 0, 5), x0=1.0, x1=2.0)
        elif k <= 2:
            v.put(y, z, 0, STEEL, lv(q, 6, 10) if z < 0 else lv(q, 3, 7), x0=1.0, x1=2.5)
        elif k == 3:
            v.put(y, z, 0, BRASS, 0, x0=1.0, x1=2.75)
        elif abs(z + 0.5) < 2 or abs(y + 0.5 - 4) < 2:  # 덧댄 강철 띠 (세로 · 가로)
            v.put(y, z, 0, STEEL, 9 if z < 0 or y > 4 else 5, x0=1.0, x1=2.5)
        else:
            v.put(y, z, 0, RED, 4 if lit else 2, x0=1.0, x1=2.0)
    for r, x, m, a in ((6.4, 2.875, BRASS, 0), (5.0, 3.75, STEEL, 5), (3.4, 5.0, STEEL, 8), (2.0, 7.0, STEEL, 10), (1.0, 9.0, RIM, 5)):  # 가운데 송곳
        n = int(math.ceil(r))
        for i in range(-n, n):
            for j in range(-n, n):
                if max(abs(i + 0.5), abs(j + 0.5), (abs(i + 0.5) + abs(j + 0.5)) * 0.72) < r:
                    v.put(4 + i, j, 0, m, a if m is not STEEL or j < 0 else a - 3, x0=1.0, x1=x)
    C.hold(v, WINE, DARK)
    return C.L.lift(d)


def bow():
    """활 — 각진 강철 팔을 놋쇠 이음쇠로 물린 활"""
    d = design("bow", "강철 활")
    v = d.vox
    for sg in (1, -1):
        p, cells = C.limb(sg, hws=(2.8, 3.5, 3.2, 2.5, 1.8, 0.5))
        C.bent(v, cells, sg, STEEL, RIM, t=0.875, light=HI, dark=LO, split=0.0)
        for (y, z), (g, u) in cells.items():
            if 0.2 < g < 0.26 or 0.54 < g < 0.59:
                v.put(y, z, 1.25, BRASS)
        y, z, a = C.along(p, 0.4, side=2.0 * sg)
        spike(v, y, z, a - 40 * sg, 10, 4.4, 0.75)
    C.string(d, "#a8b4cc", "#eef4ff")
    v.rect(-5, 5, -7, -1, 1.25, DARK)
    v.rect(-4, 4, -5, -1, 1.375, WINE)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -5, -1, 1.5, CORD, 6)
    K.gem(d, 0, -7, 2.8, 1.75, GARNET, emit=4, name="garnet")
    return d


def wand():
    """완드 — 창살 지팡이. 강철 창살 넷 사이에 석류석이 갇혀 있다"""
    d = design("wand", "강철 완드")
    v = d.vox
    C.pole(v, LOOK, "wand", knob=BRASS)
    for sg in (1, -1):
        cells = K.band(sg_pts([(23.0, 2.0), (29.0, 7.6), (38.0, 9.6), (47.0, 7.4), (58.0, 1.4)], sg), [2.4, 2.8, 2.8, 2.4, 0.5])
        C.bent(v, cells, -sg, STEEL, RIM, t=0.875, light=HI, dark=LO, split=0.0)
        spike(v, 33, 9 * sg, 48 * sg, 11, 4.6, 0.75)
        for y0, y1, a, b in ((25, 30, 2.0, 5.0), (30, 42, 4.5, 7.0), (42, 47, 3.0, 5.5), (47, 51, 1.0, 3.5)):  # 두께 쪽 창살
            v.rect(y0, y1, -1, 1, 0, STEEL, 9 if y0 < 40 else 11, x0=min(sg * a, sg * b), x1=max(sg * a, sg * b))
    K.gem(d, 38, 0, 5.4, 2.75, GARNET, emit=9, name="garnet")
    C.octo(v, 22, 2, 4, DARK)
    C.octo(v, 24, 1, 5, BRASS)
    v.rect(20, 22, -3, 3, 2.0, BRASS)
    return d


def scepter():
    """홀 — 철퇴 도리깨. 굵은 사슬 끝에 가시 돋친 강철 공이 매달려 있다"""
    d = design("scepter", "강철 홀")
    v = d.vox
    C.pole(v, LOOK, "scepter", top=42, knob=BRASS)
    v.rect(30, 44, -3, 3, 2.0, DARK)
    for y in (30, 36, 43):
        v.rect(y, y + 1, -4, 4, 2.25, BRASS)
    spike(v, 44, 0, 0, 12, 6.0, 1.5)
    path = [(40.0, -3.0), (43.0, -8.0), (41.0, -14.0), (33.0, -16.5)]
    for i in range(6):  # 굵은 사슬: 앞에서 본 고리와 옆에서 본 고리가 번갈아
        y, z, a = C.along(path, (i + 0.4) / 5.6)
        r = math.radians(a)
        for yy in range(int(y) - 4, int(y) + 5):
            for zz in range(int(z) - 4, int(z) + 5):
                dy, dz = yy + 0.5 - y, zz + 0.5 - z
                s, q = dy * math.cos(r) + dz * math.sin(r), -dy * math.sin(r) + dz * math.cos(r)
                if i % 2 == 0:
                    e = math.hypot(s / 3.3, q / 2.6)
                    if 0.42 < e < 1.0:
                        v.put(yy, zz, 0.5, STEEL, 9 if s > 0 else 6)
                elif abs(s) < 2.8 and abs(q) < 0.9:
                    v.put(yy, zz, 1.5, STEEL, 7)
    cy, cz = 24, -16
    for y in range(-8, 8):  # 가시 공
        for z in range(-8, 8):
            q = max(abs(y + 0.5), abs(z + 0.5), (abs(y + 0.5) + abs(z + 0.5)) * 0.74)
            if q < 8:
                v.put(cy + y, cz + z, 6.0 if q < 5 else 4.5 if q < 7 else 2.5, STEEL, lv((y + 8) / 15.0, 5, 10) if z < 0 else lv((y + 8) / 15.0, 1, 6))
    for a in (45, 90, 135, 180, 225, 270, 315):
        r = math.radians(a)
        spike(v, cy + math.cos(r) * 7, cz + math.sin(r) * 7, a, 7, 4.6, 1.25, over=False)
    for sx in (1, -1):
        for q in range(3):
            w = 2 if q < 1 else 1
            v.rect(cy - w, cy + w, cz - w, cz + w, 0, STEEL if q < 2 else RIM, 8 + q if q < 2 else 5, x0=min(sx * (6 + 1.5 * q), sx * (7.5 + 1.5 * q)), x1=max(sx * (6 + 1.5 * q), sx * (7.5 + 1.5 * q)))
    v.rect(31, 34, cz - 2, cz + 2, 1.75, BRASS)
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (150, 172, 214)
NOTES = {"sword": "용병의 큰칼", "dagger": "각진 발톱", "axe": "미늘 도끼", "lance": "날개창", "scythe": "톱니 등 낫", "hammer": "까마귀 부리 망치", "shield": "송곳 방패",
         "bow": "강철 활", "wand": "창살 지팡이", "scepter": "사슬 철퇴"}
icon = C.icon_maker(np.concatenate([_hx("#07080e", "#131622", "#232838"), _steps(8, "#1e2436", "#38425c", "#5a6888", "#8494b6", "#e8f0ff"), _hx("#8a4e08", "#cc8a1c", "#f6bc3c"), _hx("#4c0c16", "#98141e", "#d02c30")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
