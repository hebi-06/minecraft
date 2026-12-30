#!/usr/bin/env python3
"""붉은 모래 무기 (일반 · 10렙) — 컨셉 무기 새 디자인 17번 (2026-12-30).

디자인 — 「사막 섬의 붉은 사암」: 층층이 쌓인 붉은 사암을 계단처럼 깎은 무기. 층마다 색이 조금씩 다르고, 새김 자리에 청록 돌을 박았다.
  · 계단 꼴 윤곽 (단을 지어 깎은 등) · 가로로 쌓인 층 · 청록 돌 새김 · 흰 삼베 손잡이. 전갈 (붉은 껍데기 + 연둣빛 독) 과 갈리게 네모난 돌과 청록으로
방식 · 규칙은 weapon_c_abyss.py 와 같음 (일반이라 면을 더 적게).

  python3 tools/weapon_c_redsand.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, _hx, _steps, design, grad, lv, metal, sg_pts, zs  # noqa: E402

STONE = grad("rstone", 12, "#74200c", "#ae3a18", "#e2622e", "#ff9450", "#ffc48a", emit=2)
RIM = grad("rrim", 7, "#ffc07c", "#ffdca8", "#fff2d4", emit=6, edge=False)
DARK = metal("rdark", "#260a08", "#481410", "#70241a", "#9a3c28", "#c46040")
TURQ = grad("rturq", 8, "#06605c", "#0fa090", "#34e0c4", "#a4fff0", emit=5)
LINEN = metal("rlinen", "#7c5c34", "#ae8850", "#dcb87c", "#f6dcaa", "#fff2d0")
CORD = grad("rcord", 10, "#06605c", "#0fa090", "#34e0c4", emit=2)
SAND = grad("rsand", 6, "#d8501c", "#ff8438", "#ffc070", emit=4)
LOOK = C.Look(DARK, STONE, RIM, TURQ, LINEN, CORD, 6, n_plate=12)


def layer(y, period=5):
    """쌓인 층: 층마다 한 단 다름"""
    return (1, -1, 0, 2, -1, 1, 0)[((y + 400) // period) % 7]


def stone(v, cells, g, t=0.875, edge=None, lo=3, hi=9, period=5, along=False, sy=lambda y, z: y):
    """사암 판: edge(y, z) 인 가장자리 = 갈아 낸 밝은 날, 나머지는 층진 돌"""
    dist = K.edge_dist(cells)
    for (y, z), k in sorted(dist.items()):
        q = g(y, z)
        if k == 0 and edge and edge(y, z):
            v.put(y, z, 0.25, RIM, lv(q, 1, 6))
        else:
            s = int(math.floor(sy(y, z)))
            v.put(y, z, t - (0.25 if k == 0 else 0), STONE, max(0, min(11, lv(q, lo, hi) + layer(s, period) - (1 if (s + 400) % period == 0 else 0) + (1 if k == 0 else 0))))
    return dist


def inlay(v, pts, t=1.125, n=3):
    """청록 돌 새김 (줄): pts = 꺾은선"""
    for a, b in zip(pts[:-1], pts[1:]):
        for y, z in K.line_cells(a, b):
            v.put(y, z, t, TURQ, n + (1 if y % 2 else 0))


def tile(v, y, z, h, w, t, n=4):
    """네모난 청록 돌"""
    v.rect(y, y + h, z, z + w, t, TURQ, n)
    v.rect(y + h - 1, y + h, z, z + w, t, TURQ, n + 2)


def sword():
    """검 — 낫칼 (케페시). 곧게 서다가 앞으로 크게 휘어 나온 날, 등은 계단처럼 깎았다"""
    d = design("sword", "붉은 모래 검")
    v = d.vox
    cells = C.poly_cells([(9, -4), (24, -4), (31, -9), (40, -13.6), (50, -13.4), (59, -8.6), (66, -0.6), (58, 3.4), (50, 1.0), (42, 0.6), (34, 4.0), (26, 5.4), (9, 5)])
    cells |= {(y, z) for a, b, w in ((12, 17, 9), (20, 25, 9), (28, 33, 8)) for y in range(a, b) for z in range(3, w)}
    stone(v, cells, lambda y, z: (y - 9) / 56.0, t=1.0, edge=lambda y, z: y > 25 and (z < -3 or y > 56))
    inlay(v, [(12, 0), (28, 0), (36, -4), (48, -6), (56, -4)], 1.25)
    for y in (15, 22):
        tile(v, y, -2, 3, 4, 1.375)
    for y0, y1, w in ((3, 5, 13), (5, 7, 11), (7, 9, 8)):
        v.rect(y0, y1, -w, w, 1.5, STONE, 3 + (y0 - 3))
    tile(v, 4, -2, 4, 4, 1.75)
    C.hilt(v, LOOK)
    return d


def dagger():
    """단검 — 작은 낫칼"""
    d = design("dagger", "붉은 모래 단검")
    v = d.vox
    cells = K.band([(5.0, 0.0), (10.0, 1.6), (15.0, 0.6), (19.0, -3.2), (21.8, -8.4), (22.0, -14.0)], [2.8, 3.4, 3.6, 3.2, 2.0, 0.4])
    dist = K.edge_dist(set(cells))
    for (y, z), (g, u) in sorted(cells.items()):
        if dist[(y, z)] == 0 and (u > 0 or g > 0.8):
            v.put(y, z, 0.25, RIM, lv(g, 1, 6))
        else:
            v.put(y, z, 0.875, STONE, max(0, min(11, lv(0.6 * g + 0.2 * (u + 1), 3, 10) + layer(int(g * 26), 4))))
    for y, z in ((8, 5), (12, 5), (16, 3)):  # 등의 단
        v.rect(y, y + 3, z - 1, z + 1, 0.75, STONE, 5)
    inlay(v, [(8, 1), (14, 1), (18, -2)], 1.125)
    for y0, y1, w in ((2, 4, 6), (4, 6, 4)):
        v.rect(y0, y1, -w, w, 1.125, STONE, 4 + y0)
    K.grip(v, -3, 2, LINEN, CORD, DARK, 0.625, 3, 6)
    v.rect(-6, -3, -2, 2, 0.875, DARK)
    return d


def axe():
    """도끼 — 계단 신전을 눕힌 도끼. 단을 지어 벌어지다가 넓은 날로 끝난다"""
    d = design("axe", "붉은 모래 도끼")
    v = d.vox
    C.pole(v, LOOK, "axe")
    cells = set()
    for z0, z1, h in ((-8, -2, 8), (-12, -8, 11), (-16, -12, 14), (-20, -16, 18), (-23, -20, 21), (-25, -23, 19), (-27, -25, 14), (-28, -27, 7)):
        cells |= {(y, z) for y in range(24 - h, 24 + h) for z in range(z0, z1)}
    stone(v, cells, lambda y, z: -z / 27.0, t=1.125, edge=lambda y, z: z < -20 or (z < -16 and abs(y - 23.5) > 17), lo=2, hi=9, period=4, sy=lambda y, z: -z)
    inlay(v, [(24 - 9, -14), (24 + 8, -14)], 1.375)
    for y in (19, 27):
        tile(v, y - 1, -10, 3, 3, 1.375)
    for z0, z1, h in ((2, 6, 8), (6, 9, 5), (9, 12, 3)):
        v.rect(24 - h, 24 + h, z0, z1, 1.625, STONE, 7 - z0 // 3)
    v.rect(15, 33, -3, 3, 1.75, DARK)
    tile(v, 21, -2, 5, 4, 2.0)
    return d


def lance():
    """창 — 오벨리스크 창. 네모반듯한 돌기둥 위에 뾰족한 돌촉"""
    d = design("lance", "붉은 모래 창")
    v = d.vox
    C.pole(v, LOOK, "lance")
    cells = C.poly_cells([(29, -4.4), (42, -3.6), (43, -8.6), (68, 0), (43, 8.6), (42, 3.6), (29, 4.4)])
    for (y, z), k in sorted(K.edge_dist(cells).items()):
        q = (y - 29) / 38.0
        x = 2.5 if y < 43 else max(0.5, round((2.25 - 0.08 * (y - 43)) * 4) / 4.0)
        if y >= 45 and k == 0:
            v.put(y, z, 0.375, RIM, lv(q, 1, 6))
        else:
            v.put(y, z, x - (0.5 if k == 0 else 0), STONE, max(0, min(11, lv(q, 3, 10) + layer(y, 5) - (2 if z > 0 else 0))))
    for y, w in ((32, 3), (37, 3), (46, 4)):
        tile(v, y, -w // 2, 3, w, 2.75)
    for y0, y1, w in ((21, 24, 8), (24, 27, 7), (27, 30, 6)):  # 계단 받침
        v.rect(y0, y1, -w, w, 3.0, STONE, 3 + (y0 - 21) // 2)
    v.rect(17, 21, -3, 3, 2.0, DARK)
    return d


def scythe():
    """낫 — 등이 계단으로 깎인 사암 초승달"""
    d = design("scythe", "붉은 모래 낫")
    v = d.vox
    C.pole(v, LOOK, "scythe")
    pts = [(37.0, 0.0), (40.4, -10.4), (38.2, -20.8), (31.2, -29.4), (21.0, -35.2), (10.0, -37.8)]
    cells = K.band(pts, [4.8, 5.4, 5.2, 4.2, 2.8, 0.5])
    dist = K.edge_dist(set(cells))
    for g0, n in ((0.08, 7), (0.22, 7), (0.36, 6), (0.5, 5)):  # 등의 계단
        y, z, a = C.along(pts, g0, side=-5.0)
        y, z = int(round(y)), int(round(z))
        v.rect(y - 2, y + n - 3, z - 3, z + 3, 1.0, STONE, 4)
        v.rect(y + n - 4, y + n - 3, z - 3, z + 3, 1.0, STONE, 7)
    for (y, z), (g, u) in sorted(cells.items()):
        if dist[(y, z)] == 0 and (u > 0 or g > 0.8):
            v.put(y, z, 0.25, RIM, lv(g, 1, 6))
        else:
            v.put(y, z, 1.125, STONE, max(0, min(11, lv(0.5 * g + 0.3 * (u + 1) / 2, 3, 11) + layer(int(g * 60), 4))))
    for (y, z), (g, u) in cells.items():
        if 0.08 < g < 0.66 and -0.3 < u < 0.0 and dist[(y, z)] > 1:
            v.put(y, z, 1.375, TURQ, 3 if int(g * 60) % 4 else 6)
    v.rect(31, 44, -4, 4, 1.75, DARK)
    v.rect(44, 47, -3, 3, 1.5, STONE, 7)
    tile(v, 35, -2, 5, 4, 2.0)
    return d


def hammer():
    """망치 — 사암 덩이. 양 끝을 계단처럼 넓히고 가운데에 청록 해를 새겼다"""
    d = design("hammer", "붉은 모래 망치")
    v = d.vox
    C.pole(v, LOOK, "hammer")
    for z0, z1, h, x in ((0, 5, 7, 4.5), (5, 8, 8, 5.25), (8, 11, 9, 6.0), (11, 14, 10, 6.5)):
        for sg in (1, -1):
            for zc in range(z0, z1):
                for y in range(19 - h, 19 + h):
                    a = max(0, min(11, lv((y - 9) / 19.0, 3, 9) + layer(y, 4) + (1 if zc == 13 else 0)))
                    v.put(y, zs(zc, sg), x, STONE, a)
    for sg in (1, -1):
        for y in range(12, 26, 4):
            v.put(y, zs(9, sg), 6.375, TURQ, 5)
            v.put(y + 1, zs(9, sg), 6.375, TURQ, 3)
    for y, z in C.poly_cells([(19, -4), (23, 0), (19, 4), (15, 0)]):
        v.put(y, z, 4.875, TURQ, lv((y - 15) / 8.0, 2, 6))
    v.rect(8, 12, -2, 2, 1.75, DARK)
    for y0, w in ((26, 4), (28, 3), (30, 2)):  # 위의 작은 계단
        v.rect(y0, y0 + 2, -w, w, w - 0.25, STONE, 6 + (y0 - 26) // 2)
    return d


def shield():
    """방패 — 사막의 해. 계단 꼴 마름모 돌판에 청록 해가 떠 있다"""
    d = design("shield", "붉은 모래 방패")
    v = d.vox
    steps = ((22, 4), (18, 8), (13, 11), (7, 14), (-5, 14), (-10, 11), (-14, 8), (-18, 4))
    cy = 2.0
    for y in range(-18, 22):
        w = 14 if -5 <= y < 7 else 11 if -10 <= y < 13 else 8 if -14 <= y < 18 else 4
        for z in range(-w, w):
            k = min(w - 1 - z, z + w)
            top = (y + 1 >= 7 and w == 14) or (y + 1 == 13) or (y + 1 == 18) or (y + 1 == 22)
            q = (y + 18) / 40.0
            if k == 0 or top or y in (-18, -14, -10, -5) and k < 4:
                v.put(y, z, 0, STONE, lv(q, 7, 11), x0=1.0, x1=2.5)
            else:
                v.put(y, z, 0, STONE, max(0, lv(q, 2, 7) + layer(y, 4)), x0=1.0, x1=2.0)
    for i in range(-13, 13):  # 청록 해
        for j in range(-13, 13):
            dy, dz = i + 0.5, j + 0.5
            r = max(abs(dy), abs(dz), (abs(dy) + abs(dz)) * 0.72)
            a = math.degrees(math.atan2(dz, dy)) % 45
            y = int(cy) + i
            if not v.has(y, j):
                continue
            if r < 4.4:
                v.put(y, j, 0, TURQ, lv(1 - r / 5.0, 3, 6), x0=1.0, x1=3.0)
            elif r < 5.6:
                v.put(y, j, 0, DARK, 0, x0=1.0, x1=2.75)
            elif math.hypot(dy, dz) < 11 and min(a, 45 - a) < 10 - 0.5 * math.hypot(dy, dz):
                v.put(y, j, 0, TURQ, 4, x0=1.0, x1=2.5)
    del steps
    C.hold(v, LINEN, DARK)
    return C.L.lift(d)


def bow():
    """활 — 계단으로 깎은 돌 팔에 청록 줄을 박았다"""
    d = design("bow", "붉은 모래 활")
    v = d.vox
    for sg in (1, -1):
        p, cells = C.limb(sg, hws=(3.0, 3.6, 3.3, 2.7, 2.0, 0.6))
        dist = K.edge_dist(set(cells))
        for (y, z), (g, u) in sorted(cells.items()):
            w = u * sg
            if dist[(y, z)] == 0 and w > 0:
                v.put(y, z, 0.5, RIM, lv(g, 1, 5))
            else:
                v.put(y, z, 1.0, STONE, max(0, min(11, lv(g, 3, 9) + layer(int(g * 36), 4) - (2 if w < -0.4 else 0))))
            if 0.24 < g < 0.8 and -0.25 < w < 0.15 and dist[(y, z)] > 0:
                v.put(y, z, 1.25, TURQ, 4)
        for g0 in (0.3, 0.46, 0.62):  # 앞쪽 단
            y, z, a = C.along(p, g0, side=3.6 * sg)
            y, z = int(round(y)), int(round(z))
            v.rect(y - 2, y + 2, z - 2, z + 1, 0.75, STONE, 7)
    C.string(d, "#e8c890", "#fff0cc")
    v.rect(-5, 5, -8, -1, 1.25, DARK)
    v.rect(-3, 3, -5, -1, 1.375, LINEN)
    tile(v, -2, -9, 4, 3, 1.625)
    return d


def wand():
    """완드 — 계단 신전 (지구라트). 꼭대기에 청록 돌을 얹었다"""
    d = design("wand", "붉은 모래 완드")
    v = d.vox
    C.pole(v, LOOK, "wand")
    for y0, y1, w, a in ((24, 27, 5, 2), (27, 30, 8, 4), (30, 35, 10, 3), (35, 39, 8, 5), (39, 43, 6, 6), (43, 47, 4, 8)):
        v.rect(y0, y1, -w, w, float(w), STONE, a)
        v.rect(y1 - 1, y1, -w, w, float(w), STONE, a + 2)
    for sg in (1, -1):
        for y0, h, w in ((31, 3, 10), (36, 2, 8)):
            for z in (-6, -2, 3) if w == 10 else (-4, 1):  # 새김
                v.put(y0, z, 0, TURQ, 4, x0=min(sg * (w - 0.5), sg * (w + 0.125)), x1=max(sg * (w - 0.5), sg * (w + 0.125)))
                v.rect(y0, y0 + h, z, z + 2, 0, TURQ, 4, x0=min(sg * (w - 0.5), sg * (w + 0.125)), x1=max(sg * (w - 0.5), sg * (w + 0.125)))
    K.gem(d, 53.5, 0, 6.0, 2.75, K.gem_mat("#06605c", "#0fa090", "#34e0c4", "#a4fff0", "#ffffff", still=True), emit=9, name="stone")
    v.rect(47, 50, -2, 2, 2.0, DARK)
    v.rect(20, 24, -3, 3, 2.0, DARK)
    return d


def scepter():
    """홀 — 모래시계. 사암 받침 둘 사이로 붉은 모래가 흘러내린다"""
    d = design("scepter", "붉은 모래 홀")
    v = d.vox
    C.pole(v, LOOK, "scepter")
    for y0, y1, r, a in ((27, 29, 6, 3), (29, 32, 9, 5), (52, 55, 9, 6), (55, 57, 6, 8), (57, 59, 3, 9)):
        C.octo(v, y0, y1 - y0, r, STONE, a)
    for y0, y1, r, a in ((32, 34, 7, 4), (34, 36, 6, 4), (36, 38, 4, 3), (45, 47, 4, 3), (47, 49, 6, 4), (49, 50, 7, 5)):  # 모래 (아래에 쌓인 것 · 위에 남은 것)
        C.octo(v, y0, y1 - y0, r, SAND, a)
    v.rect(38, 45, -1, 1, 1.0, SAND, 5)
    C.octo(v, 41, 1, 3, TURQ, 5)
    C.octo(v, 42, 1, 3, TURQ, 3)
    for sx in (1, -1):  # 기둥 넷
        for z in (-8, 6):
            v.rect(32, 52, z, z + 2, 0, DARK, x0=min(sx * 5.0, sx * 7.0), x1=max(sx * 5.0, sx * 7.0))
            for y in (36, 47):
                v.rect(y, y + 2, z, z + 2, 0, TURQ, 4, x0=min(sx * 5.0, sx * 7.25), x1=max(sx * 5.0, sx * 7.25))
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (240, 130, 80)
NOTES = {"sword": "낫칼", "dagger": "작은 낫칼", "axe": "계단 도끼", "lance": "오벨리스크 창", "scythe": "계단 초승달", "hammer": "사암 덩이", "shield": "사막의 해",
         "bow": "계단 돌활", "wand": "계단 신전", "scepter": "모래시계"}
icon = C.icon_maker(np.concatenate([_hx("#260a08", "#481410", "#70241a"), _steps(8, "#74200c", "#ae3a18", "#e2622e", "#ff9450", "#ffdca8"), _hx("#06605c", "#0fa090", "#34e0c4"), _hx("#dcb87c")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
