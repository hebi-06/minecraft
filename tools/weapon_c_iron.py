#!/usr/bin/env python3
"""철 무기 (일반 · 0 ~ 10렙, 무기 상점 · 깡공) — 컨셉 무기 새 디자인 15번 (2026-12-30).

디자인 — 「대장간의 첫 쇠」: 꾸밈없이 두들겨 만든 무기. 망치 자국이 남은 밝은 쇠판에 붉은 갈색 가죽끈을 엇갈려 동여맸다.
  · 망치 자국 (넓은 면이 조금씩 다른 밝기) · 엇갈린 가죽끈과 못 · 대장간 물건 (집게 · 모루). 빛나는 것은 완드의 달군 쇳덩이 하나뿐
방식 · 규칙은 weapon_c_abyss.py 와 같음 (일반이라 면을 더 적게).

  python3 tools/weapon_c_iron.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, _hx, _steps, design, grad, lv, metal, sg_pts, zs  # noqa: E402

PLATE = grad("iplate", 12, "#3a5270", "#6486aa", "#94b8d8", "#c2def4", "#ecf8ff", emit=3)
RIM = grad("iirim", 7, "#c6dcf2", "#e4f2ff", "#ffffff", emit=6, edge=False)
DARK = metal("idark", "#0e1218", "#202732", "#38434f", "#5a6a7c", "#8a9cb0")
HIDE = metal("ihide", "#2e0e04", "#54200c", "#823814", "#b05824", "#d88444")
CORD = grad("icord", 10, "#7c3812", "#b4682a", "#e09c58", "#f8cc90")
WOOD = grad("iwood", 8, "#54240c", "#8a461a", "#bc6e30", "#e2a05a", emit=1)
HOT = grad("ihot", 8, "#ff5a08", "#ff941c", "#ffd050", "#fff6b8", emit=14, edge=False)
LOOK = C.Look(DARK, PLATE, RIM, HOT, HIDE, CORD, 6, n_plate=12)


def dent(y, z, salt=0):
    """망치 자국: 다섯 칸 네모마다 한 단 밝거나 어두움"""
    h = float(K.cell_hash(np.array([(y + 300) // 5]), np.array([(z + 300 + 2 * ((y + 300) // 5 % 2)) // 5]), 210 + salt)[0])
    return 1 if h > 0.66 else -1 if h < 0.34 else 0


def iron(v, cells, g, t=0.875, edge=None, lo=3, hi=10, salt=0):
    """두들긴 쇠판: edge(y, z) 인 가장자리 = 벼린 날, 다른 가장자리 = 검은 쇠"""
    dist = K.edge_dist(cells)
    for (y, z), k in sorted(dist.items()):
        q = g(y, z)
        if k == 0 and (edge is None or edge(y, z)):
            v.put(y, z, 0.25, RIM, lv(q, 1, 6))
        elif k == 0:
            v.put(y, z, t, DARK)
        else:
            v.put(y, z, t - (0.25 if k == 1 else 0), PLATE, max(0, min(11, lv(q, lo, hi) + dent(y, z, salt) + (2 if k == 1 else 0))))
    return dist


def straps(v, y0, y1, w, t, z0=0):
    """엇갈려 감은 가죽끈 (폭 w 의 두 배) 과 못"""
    n = y1 - y0
    for y in range(y0, y1):
        q = (y - y0) / float(max(1, n - 1))
        for s in (1, -1):
            c = z0 + s * w * (1 - 2 * q)
            for z in range(int(math.floor(c - 1.4)), int(math.floor(c + 1.4)) + 1):
                if z0 - w <= z < z0 + w:
                    v.put(y, z, t, HIDE)
    v.rect(y0 + n // 2 - 1, y0 + n // 2 + 1, z0 - 1, z0 + 1, t + 0.25, CORD, 8)


def sword():
    """검 — 끝이 넓은 외날 큰칼 (폴션). 날 뿌리를 가죽끈으로 엇갈려 묶었다"""
    d = design("sword", "철 검")
    v = d.vox
    cells = C.poly_cells([(9, -4.6), (22, -5.6), (36, -8.0), (49, -10.6), (57, -8.0), (66, 3.4), (60, 5.0), (9, 5.0)])
    iron(v, cells, lambda y, z: (y - 9) / 56.0, t=1.0, edge=lambda y, z: z < -3 or y > 58)
    for y in range(26, 52):
        v.paint(y, 2, PLATE, 0)
    straps(v, 10, 22, 6, 1.375)
    for y, z in C.poly_cells([(3, -12), (7, -12), (9, -8), (9, 8), (7, 12), (3, 12)]):
        v.put(y, z, 1.375, DARK)
    for z in (-10, 9):
        v.rect(4, 6, z, z + 1, 1.625, PLATE, 9)
    C.hilt(v, LOOK)
    return d


def dagger():
    """단검 — 두꺼운 등의 휜 칼"""
    d = design("dagger", "철 단검")
    v = d.vox
    cells = K.band([(5.0, 0.0), (10.0, 1.0), (15.0, -0.2), (19.0, -3.8), (21.8, -8.6), (22.2, -13.6)], [2.9, 3.9, 3.7, 2.9, 1.7, 0.4])
    C.bent(v, cells, 1, PLATE, RIM, t=0.875, light=(6, 11), dark=(3, 7), split=0.0, back=DARK)
    straps(v, 6, 11, 4, 1.125, 0)
    v.rect(2, 6, -4, 4, 1.0, DARK)
    K.grip(v, -3, 2, HIDE, CORD, DARK, 0.625, 3, 6)
    v.rect(-6, -3, -2, 2, 0.875, DARK)
    return d


def axe():
    """도끼 — 쐐기 도끼. 양쪽으로 벌어진 두꺼운 쇠날을 자루에 가죽끈으로 묶었다"""
    d = design("axe", "철 도끼")
    v = d.vox
    C.pole(v, LOOK, "axe")
    head = C.poly_cells([(31, 0), (31, -8), (35, -13), (45, -20), (38, -25.6), (23.5, -28), (9, -25.6), (2, -20), (12, -13), (16, -8), (16, 0)])
    iron(v, head, lambda y, z: -z / 27.0, t=1.125, edge=lambda y, z: z < -18, salt=3)
    for y, z in C.poly_cells([(31, 3), (31, 10), (28, 12), (19, 12), (16, 10), (16, 3)]):
        v.put(y, z, 1.75, DARK if z < 10 else PLATE, 0 if z < 10 else 7)
    v.rect(15, 32, -3, 3, 1.625, DARK)
    straps(v, 16, 31, 5, 1.875, -1)
    return d


def lance():
    """창 — 마름모 창날에 가로대 하나"""
    d = design("lance", "철 창")
    v = d.vox
    C.pole(v, LOOK, "lance")
    cells = C.poly_cells([(29, -3), (38, -8.4), (64, 0), (38, 8.4), (29, 3)])
    C.facets(v, cells, (29, 0), (64, 0), PLATE, RIM, t=1.125, light=(6, 11), dark=(3, 7), edge=lambda y, z: y > 36)
    v.rect(22, 25, -10, 10, 1.25, DARK)
    for sg in (1, -1):
        for y, z in C.poly_cells(sg_pts([(21.4, 9), (27, 9), (31, 13), (25, 12.6), (21.4, 12)], sg)):
            v.put(y, z, 1.0, PLATE, 8)
    v.rect(17, 30, -2, 2, 1.5, DARK)
    straps(v, 17, 30, 3, 1.75)
    return d


def scythe():
    """낫 — 두꺼운 등쇠에 넓은 외날"""
    d = design("scythe", "철 낫")
    v = d.vox
    C.pole(v, LOOK, "scythe")
    cells = K.band([(38.0, -1.0), (41.4, -11.0), (39.0, -21.0), (31.4, -29.8), (20.6, -35.4), (9.6, -37.8)], [5.2, 6.2, 5.8, 4.6, 2.9, 0.5])
    dist = K.edge_dist(set(cells))
    for (y, z), (g, u) in sorted(cells.items()):
        if dist[(y, z)] == 0 and (u > 0 or g > 0.8):
            v.put(y, z, 0.25, RIM, lv(g, 1, 6))
        elif u < -0.55 and g < 0.8:
            v.put(y, z, 1.25, DARK)
        else:
            v.put(y, z, 0.875, PLATE, max(0, min(11, lv(0.5 * g + 0.3 * (u + 1) / 2, 3, 12) + dent(y, z, 5))))
    v.rect(31, 45, -3, 3, 1.75, DARK)
    straps(v, 31, 45, 4, 2.0)
    for g0 in (0.2, 0.4, 0.6):
        c = min(cells, key=lambda c: abs(cells[c][0] - g0) * 40 + abs(cells[c][1] + 0.78))
        v.rect(c[0], c[0] + 2, c[1], c[1] + 2, 1.5, PLATE, 9)
    return d


def hammer():
    """망치 — 대장장이의 큰 망치. 한쪽은 넓적한 타격면, 한쪽은 쐐기"""
    d = design("hammer", "철 망치")
    v = d.vox
    C.pole(v, LOOK, "hammer")
    C.block(v, 11, 27, -5, 5, 4.5, DARK, cut=1.0)
    C.block(v, 9, 29, -14, -5, 5.75, PLATE, lambda y, z: min(11, lv((y - 9) / 19.0, 3, 9) + dent(y, z, 7) + (3 if z == -14 else 0)), cut=1.25, ends=0.5)
    for z in range(5, 17):  # 쐐기 (끝으로 갈수록 납작)
        h = 9.0 - 0.72 * (z - 5)
        x = 5.25 - 0.18 * (z - 5)
        for y in range(int(round(19 - h)), int(round(19 + h))):
            v.put(y, z, round(x * 2) / 2.0, PLATE if z < 16 else RIM, min(11, lv((y - 9) / 19.0, 3, 9) + dent(y, z, 8)) if z < 16 else 4)
    straps(v, 10, 28, 5, 4.875)
    v.rect(7, 11, -2, 2, 1.625, DARK)
    v.rect(27, 30, -2, 2, 1.75, DARK)
    return d


def shield():
    """방패 — 판자 방패. 나무판을 쇠테로 두르고 한가운데 큰 쇠 징을 박았다"""
    d = design("shield", "철 방패")
    v = d.vox
    cells = C.poly_cells([(16, -12.4), (20, -8), (20, 8), (16, 12.4), (-8, 12.4), (-16, 7), (-16, -7), (-8, -12.4)])
    for (y, z), k in sorted(K.edge_dist(cells).items()):
        q = (y + 16) / 36.0
        if k <= 1:
            v.put(y, z, 0, PLATE, max(0, lv(q, 4, 10) - (2 if k else 0)), x0=1.0, x1=2.5 if k else 2.25)
        else:
            v.put(y, z, 0, WOOD, 0 if z % 5 == 2 else max(1, lv(q, 2, 6) + ((z // 5) % 2)), x0=1.0, x1=1.875 if z % 5 == 2 else 2.0)
    for y in (12, -8):  # 가로 쇠띠
        v.rect(y, y + 3, -11, 11, 0, DARK, x0=1.0, x1=2.375)
        for z in (-9, -4, 3, 8):
            v.put(y + 1, z, 0, PLATE, 10, x0=1.0, x1=2.75)
    for r, x, m, a in ((7.6, 2.5, DARK, 0), (6.2, 3.25, PLATE, 5), (4.4, 4.0, PLATE, 7), (2.6, 4.75, PLATE, 9)):  # 쇠 징
        for i in range(-8, 8):
            for j in range(-8, 8):
                q = max(abs(i + 0.5), abs(j + 0.5), (abs(i + 0.5) + abs(j + 0.5)) * 0.72)
                if q < r:
                    v.put(3 + i, j, 0, m, a, x0=1.0, x1=x)
    C.hold(v, HIDE, DARK)
    return C.L.lift(d)


def bow():
    """활 — 쇠를 덧댄 나무 활. 끝마다 쇠촉을 씌우고 가죽끈으로 동여맸다"""
    d = design("bow", "철 활")
    v = d.vox
    for sg in (1, -1):
        p, cells = C.limb(sg)
        dist = K.edge_dist(set(cells))
        for (y, z), (g, u) in sorted(cells.items()):
            w = u * sg
            if g > 0.74:
                v.put(y, z, 1.0 if dist[(y, z)] else 0.75, PLATE, lv(g, 4, 11) + (0 if w > 0 else -2))
            elif w > 0.2:
                v.put(y, z, 0.75, PLATE if dist[(y, z)] else RIM, lv(g, 4, 9) if dist[(y, z)] else 3)
            else:
                v.put(y, z, 0.875, WOOD, max(0, lv(g, 2, 6) + (0 if w > -0.4 else -1)))
        for a, b in ((0.26, 0.36), (0.5, 0.58), (0.7, 0.76)):
            for (y, z), (g, u) in cells.items():
                if a < g < b:
                    v.put(y, z, 1.125, HIDE)
    C.string(d, "#c8b89c", "#f2e8d4")
    v.rect(-5, 5, -7, -1, 1.125, DARK)
    v.rect(-4, 4, -6, -1, 1.25, HIDE)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -6, -1, 1.375, CORD, 6)
    return d


def wand():
    """완드 — 대장간 집게. 화로에서 꺼낸 달군 쇳덩이를 그대로 물고 있다"""
    d = design("wand", "철 완드")
    v = d.vox
    C.pole(v, LOOK, "wand")
    for sg in (1, -1):
        cells = K.band(sg_pts([(22.0, 1.0), (27.0, 5.4), (34.0, 9.4), (41.0, 9.6), (47.0, 7.0)], sg), [2.3, 2.6, 2.5, 2.3, 2.0])
        for (y, z), (g, u) in cells.items():
            v.put(y, z, 1.375, DARK if g < 0.4 else PLATE, 0 if g < 0.4 else lv(g, 3, 9) + (1 if u * sg > 0 else -1))
        v.rect(44, 51, *((5, 9) if sg > 0 else (-9, -5)), 2.0, DARK)
    for y in range(39, 56):  # 달군 쇳덩이
        for z in range(-5, 5):
            k = min(y - 39, 55 - y, z + 5, 4 - z)
            v.put(y, z, 3.0 if k else 2.5, HOT, max(0, lv((y - 39) / 16.0, 2, 7) - (2 if k == 0 else 0)))
    for y in (39, 40):
        v.rect(y, y + 1, -5, 5, 2.5, PLATE, 2 + 2 * (y - 39))
    v.rect(44, 51, -6, -5, 2.25, DARK)
    v.rect(44, 51, 5, 6, 2.25, DARK)
    v.rect(25, 29, -3, 3, 1.875, PLATE, 7)
    v.rect(26, 28, -1, 1, 2.25, DARK)
    return d


def scepter():
    """홀 — 모루. 대장간의 모루를 통째로 자루에 박았다"""
    d = design("scepter", "철 홀")
    v = d.vox
    C.pole(v, LOOK, "scepter")
    for y0, y1, w, x, m in ((27, 30, 7, 4.0, DARK), (30, 32, 6, 3.5, DARK), (32, 37, 4, 2.75, DARK), (37, 39, 6, 3.5, DARK)):
        v.rect(y0, y1, -w, w, x, m)
    C.block(v, 39, 49, -9, 9, 4.75, PLATE, lambda y, z: min(11, lv((y - 39) / 9.0, 4, 10) + dent(y, z, 11)), cut=0.5)
    for z in range(9, 20):  # 뿔 (한쪽으로 뾰족)
        q = (z - 9) / 10.0
        for y in range(40 + int(round(5.0 * q)), 49):
            v.put(y, z, max(1.0, round((4.25 - 3.4 * q) * 2) / 2.0), PLATE if q < 0.9 else RIM, lv((y - 39) / 9.0, 4, 10) if q < 0.9 else 5)
    v.rect(41, 48, -13, -9, 4.0, PLATE, 6)  # 뒤턱
    v.rect(47, 48, -13, -9, 4.25, RIM, 3)
    v.rect(48, 49, -9, 9, 4.25, RIM, 4)
    straps(v, 22, 30, 3, 1.75)
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (176, 200, 224)
NOTES = {"sword": "넓은 외날 큰칼", "dagger": "등 두꺼운 칼", "axe": "쐐기 도끼", "lance": "가로대 창", "scythe": "등쇠 낫", "hammer": "대장장이의 망치", "shield": "판자 방패",
         "bow": "쇠 덧댄 활", "wand": "달군 쇠를 문 집게", "scepter": "모루"}
icon = C.icon_maker(np.concatenate([_hx("#0e1218", "#202732", "#38434f"), _steps(8, "#34465e", "#58728e", "#84a2be", "#b2cce2", "#f4faff"), _hx("#54200c", "#823814", "#b05824", "#e09c58"), _hx("#ff941c", "#ffd050")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
