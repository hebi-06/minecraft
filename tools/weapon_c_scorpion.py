#!/usr/bin/env python3
"""전갈 무기 (희귀 · 10렙) — 컨셉 무기 새 디자인 7번 (2026-12-30).

디자인 — 「사막 전갈의 독침」: 전갈의 몸을 그대로 무기로. 마디마디 겹친 붉은 갈색 껍데기, 마디 사이의 검은 살, 끝의 침에서 연둣빛 독이 흐른다.
  · 마디 진 꼬리 · 크게 휜 독침 · 집게발 · 껍데기 등의 가시 · 독주머니
  종류마다: 검 = 꼬리를 곧게 편 검 · 단검 = 독침 · 도끼 = 큰 집게발 · 창 = 독침창 · 낫 = 머리 위로 휜 꼬리 · 망치 = 껍데기 덩이 · 방패 = 전갈의 등 · 활 = 두 꼬리 · 완드 = 독구슬을 감은 꼬리 · 홀 = 독을 문 집게.
방식 · 규칙은 weapon_c_abyss.py 와 같음 (면은 희귀라 적게).

  python3 tools/weapon_c_scorpion.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, _hx, _steps, design, flow, grad, lv, metal, sg_pts, zs  # noqa: E402

FLESH = metal("cflesh", "#0e0406", "#200a0c", "#381416", "#5a2624", "#86423a")
SHELL = grad("cshell", 14, "#3c0808", "#74120c", "#b02812", "#e64c18", "#ff7e28", "#ffae48", "#ffd880", emit=2)
RIM = grad("crim", 7, "#ffb44a", "#ffcc70", "#ffe2a0", "#fff2ca", emit=7, edge=False)
VENOM = flow("cvenom", "#4f8c06", "#8edc1a", "#ccfa46", "#f4ffb4", lam=12, noise=0.15)
DROP = K.gem_mat("#3a6c04", "#78c010", "#b8f432", "#eaff9a", "#ffffff")
CLOTH = metal("ccloth", "#2a1a0a", "#4e3416", "#7a5626", "#a87e40", "#d6ae6c")
CORD = grad("ccord", 10, "#3a0a08", "#7a1c10", "#b43c1a", "#e06a30", emit=0)
LOOK = C.Look(FLESH, SHELL, RIM, VENOM, CLOTH, CORD, 4)


def tail(v, pts, hws, n, t=1.25, t1=0.75, out=-1, spines=1.6, g0=0.0, base=None):
    """마디 진 꼬리: n 마디 — 마디마다 밑이 어둡고 위가 밝음, 사이는 가는 검은 살. out = 등 쪽의 u 부호, spines = 마디 끝의 가시 길이. → 칸들"""
    cells = K.band(pts, hws)
    for (y, z), (g, u) in sorted(cells.items()):
        s = (g * n) % 1.0
        tt = t + (t1 - t) * g
        if s < 0.2 and g > 0.03:
            if abs(u) < 0.66:
                v.put(y, z, tt - 0.5, FLESH)
            continue
        back = u * out
        a = lv(0.16 + 0.62 * s + 0.2 * back + 0.1 * g, 1, 12) - (2 if abs(u) > 0.74 and back < 0 else 0)
        v.put(y, z, tt - (0.25 if abs(u) > 0.7 else 0), SHELL, max(0, a))
    if spines:
        seg = [(i + 0.93) / n for i in range(n - 1)]
        for q in seg:
            c = min(cells, key=lambda c: abs(cells[c][0] - q) * 60 + abs(cells[c][1] - 0.8 * out))
            d = [c2 for c2 in cells if abs(cells[c2][0] - min(1.0, q + 0.04)) < 0.04 and abs(cells[c2][1]) < 0.4]
            if not d:
                continue
            m = (sum(p[0] for p in d) / len(d), sum(p[1] for p in d) / len(d))
            ang = math.degrees(math.atan2(c[1] - m[1], c[0] - m[0]))
            C.spike(v, c[0] + 0.5, c[1] + 0.5, ang, spines + 1.6, 2.4, SHELL, RIM, t=0.5, light=(8, 12), dark=(4, 8))
    return cells


def sting(v, pts, hws, inner=1, t=0.75, venom=True):
    """독침: 등은 짙은 껍데기에서 끝으로 밝아지고, 안쪽을 따라 독이 흐름"""
    cells = K.band(pts, hws)
    dist = K.edge_dist(set(cells))
    for (y, z), (g, u) in sorted(cells.items()):
        w = u * inner
        if g > 0.84:
            v.put(y, z, 0.375, RIM, lv((g - 0.84) / 0.16, 3, 6))
        elif venom and dist[(y, z)] >= 1 and -0.1 < w < 0.42 and g > 0.06:
            v.put(y, z, t - 0.125, VENOM, 0)
        elif dist[(y, z)] == 0 and w > 0:
            v.put(y, z, 0.25, RIM, lv(g, 1, 5))
        else:
            v.put(y, z, t - (0.25 if dist[(y, z)] == 0 else 0), SHELL, lv(g, 2, 11))
    return cells


def pincer(v, m, t=1.0, k=1.0):
    """집게발 하나: 원점 = 손목, +y 로 벌린 두 턱 (m = 점을 옮기는 함수). 안쪽에 톱니"""
    palm = C.poly_cells([m(p) for p in ((0, -2.0 * k), (3 * k, -4.6 * k), (9 * k, -5.0 * k), (12 * k, -2.0 * k), (11 * k, 3.0 * k), (6 * k, 4.6 * k), (1 * k, 2.4 * k))])
    c0 = m((6 * k, 0))
    for (y, z), q in sorted(K.edge_dist(palm).items()):
        r = math.hypot(y + 0.5 - c0[0], z + 0.5 - c0[1]) / (6.5 * k)
        v.put(y, z, t - (0.25 if q == 0 else 0), SHELL, lv(1 - r, 3, 10) if q else 2)
    for pts, hws, inner in (((( 9 * k, -3.0 * k), (15 * k, -6.0 * k), (21 * k, -5.0 * k), (25 * k, -0.6 * k)), (2.6 * k, 2.6 * k, 2.0 * k, 0.5), -1),
                            (((9 * k, 2.4 * k), (14 * k, 4.4 * k), (18.6 * k, 3.6 * k), (21.6 * k, 0.8 * k)), (1.9 * k, 1.8 * k, 1.4 * k, 0.5), 1)):
        P = [m(p) for p in pts]
        cells = K.band(P, list(hws))
        a, b = m((15 * k, 0)), None
        dist = K.edge_dist(set(cells))
        for (y, z), (g, u) in sorted(cells.items()):
            near = math.hypot(y + 0.5 - a[0], z + 0.5 - a[1]) < math.hypot(*(np.array(P[1]) + (np.array(P[2]) - np.array(P[1])) * 0.3 - np.array(a)))
            if g > 0.86:
                v.put(y, z, 0.375, RIM, lv(g, 3, 6))
            elif dist[(y, z)] == 0 and near:
                v.put(y, z, 0.5 if (y + z) % 3 else 0.75, RIM if (y + z) % 3 else IV, 2 if (y + z) % 3 else 3)
            else:
                v.put(y, z, t - (0.25 if dist[(y, z)] == 0 else 0), SHELL, lv(g, 4, 12))


IV = grad("civory", 4, "#c8a878", "#f4e0b4", "#fffaea", emit=3)


def sac(d, y, z, r, t=1.5):
    """독주머니: 껍데기 테를 두른 독방울"""
    q = r + 1.1
    for yy, zz in C.poly_cells([(y - q, z), (y, z + q), (y + q, z), (y, z - q)]):
        d.vox.put(yy, zz, t - 0.375, FLESH)
    K.gem(d, y, z, r, t, DROP, name="venom")


def knob(v, y):
    """자루 끝: 껍데기 마디 둘과 작은 침"""
    v.rect(y - 2, y, -2, 2, 1.0, SHELL, 7)
    v.rect(y - 3, y - 2, -1, 1, 0.75, FLESH)
    v.rect(y - 5, y - 3, -2, 2, 0.875, SHELL, 5)
    v.rect(y - 6, y - 5, -1, 1, 0.625, SHELL, 9)
    v.put(y - 7, -1, 0.375, RIM, 5)


# ------------------------------------------------------------ 종류


def sword():
    """검 — 곧게 편 꼬리. 껍데기 마디 다섯이 날을 이루고 끝은 크게 휜 독침, 코등이는 벌린 집게 둘"""
    d = design("sword", "전갈 검")
    v = d.vox
    cells = {}
    for y in range(9, 48):
        g = (y - 9) / 39.0
        w = int(round(6.6 - 2.4 * g))
        s = ((y - 9) / 7.8) % 1.0
        i = int((y - 9) / 7.8)
        flare = 1.0 if s > 0.72 else 0.0
        if s < 0.13 and i:
            v.rect(y, y + 1, -(w - 2), w - 2, 0.5, FLESH)
            continue
        ww = int(round(w - 1.2 + flare * 1.6 + 0.8 * s))
        for z in range(-ww, ww):
            r = abs(z + 0.5)
            if r > ww - 1:
                v.put(y, z, 0.25, RIM, lv(g, 1, 5))
            elif r < 1:
                v.put(y, z, 0.875, VENOM, 0) if 0.3 < s < 0.9 else v.put(y, z, 0.875, SHELL, 3)
            else:
                v.put(y, z, 0.875 if r < ww - 2 else 0.625, SHELL, max(0, lv(0.15 + 0.6 * s + 0.2 * g, 1, 11) - (2 if z > 0 else 0)))
        cells[y] = ww
    v.rect(47, 49, -2, 2, 0.5, FLESH)
    sting(v, [(49, 0.6), (54, 1.4), (59, -0.4), (63, -5.0)], [3.6, 3.0, 2.0, 0.5], inner=1)
    for sg in (1, -1):
        pincer(v, lambda p, sg=sg: (4.0 + 0.5 * p[0] - 0.55 * p[1], sg * (3.0 + 0.62 * p[0] + 0.3 * p[1])), t=1.125, k=0.86)
    v.rect(3, 9, -3, 3, 1.25, FLESH)
    sac(d, 6, 0, 2.8, 2.0)
    C.grip(v, LOOK, -6, 3)
    knob(v, -6)
    return d


def dagger():
    """단검 — 독침. 독주머니에서 뽑혀 나온 휜 침이 그대로 날"""
    d = design("dagger", "전갈 단검")
    v = d.vox
    sting(v, [(7.0, 0.6), (12.0, 1.2), (16.6, -0.6), (20.0, -4.6), (21.8, -9.4), (21.8, -14.0)], [3.4, 3.7, 3.1, 2.3, 1.3, 0.4], inner=1, t=0.875)
    C.spike(v, 11, 4, 62, 5, 3, SHELL, RIM, t=0.5)
    C.spike(v, 15, 3, 48, 4.4, 2.6, SHELL, RIM, t=0.5)
    for y, z in C.poly_cells([(2, -4.6), (5, -5.4), (9, -3.6), (10, 0), (9, 4.4), (5, 5.4), (2, 4.6)]):
        v.put(y, z, 1.0, SHELL, max(1, lv((y - 2) / 8.0, 4, 11) - (2 if z > 1 else 0)))
    sac(d, 5.4, 0, 2.6, 1.5)
    K.grip(v, -3, 2, CLOTH, CORD, FLESH, 0.625, 3, 4)
    v.rect(-5, -3, -2, 2, 0.875, SHELL, 7)
    v.rect(-6, -5, -1, 1, 0.625, FLESH)
    v.rect(-8, -6, -1, 1, 0.75, SHELL, 9)
    return d


def axe():
    """도끼 — 큰 집게발. 벌린 두 턱이 위아래 날이 되고, 그 사이로 독이 고인다"""
    d = design("axe", "전갈 도끼")
    v = d.vox
    C.haft(v, LOOK, -11, 35, rings=(-11, 7), wrap=(-7, 7))
    up = K.band([(27, -3), (36, -9), (41, -17), (37, -25), (28, -28.4)], [5.0, 5.4, 4.6, 3.2, 0.5])
    lo = K.band([(18, -3), (10, -8.6), (6, -15.6), (9, -23), (17, -26.6)], [4.6, 4.8, 4.0, 2.8, 0.5])
    for cells, inner in ((up, 1), (lo, -1)):
        dist = K.edge_dist(set(cells))
        for (y, z), (g, u) in sorted(cells.items()):
            w = u * inner
            if g > 0.9:
                v.put(y, z, 0.375, RIM, 6)
            elif dist[(y, z)] == 0 and w > 0 and g > 0.2:
                tooth = int(g * 34) % 4 == 0
                v.put(y, z, 0.75 if tooth else 0.375, IV if tooth else RIM, 3 if tooth else lv(g, 1, 4))
            elif dist[(y, z)] == 0 and w < 0 and g > 0.25:
                v.put(y, z, 0.25, RIM, lv(g, 1, 6))
            else:
                v.put(y, z, 1.125 - (0.25 if dist[(y, z)] == 0 else 0), SHELL, max(1, lv(0.35 + 0.4 * g - 0.35 * w, 2, 12)))
    for i, (y, z) in enumerate(((41, -7), (45, -14), (7, -6), (2.6, -13.4))):
        C.spike(v, y, z, (20 if i < 2 else 160) * -1, 5.6, 3.4, SHELL, RIM, t=0.625)
    for (y, z), q in sorted(K.edge_dist(C.poly_cells([(33, 3), (35, -3), (30, -9), (23, -11), (16, -9), (11, -3), (13, 3), (18, 6), (28, 6)])).items()):
        v.put(y, z, 1.75 if q else 1.375, SHELL, lv((y - 11) / 24.0, 3, 10) if q else 1)
    for a in ((30, 5, 58, 9, 5), (23, 6, 90, 11, 5.4), (16, 5, 122, 9, 5)):
        C.spike(v, *a, SHELL, RIM, t=0.875)
    sac(d, 23, -3.4, 4.2, 2.25)
    v.rect(35, 38, -2, 2, 1.25, SHELL, 8)
    knob(v, -11)
    return d


def lance():
    """창 — 독침창. 껍데기 마디가 목을 감싸고, 집게 둘이 침을 호위한다"""
    d = design("lance", "전갈 창")
    v = d.vox
    C.haft(v, LOOK, -17, 22, rings=(-17, -8, 7, 14), wrap=(-7, 7))
    for y0, y1, w0, w1 in ((19, 23, 2, 3), (24, 29, 3, 4), (30, 35, 4, 5)):
        for y in range(y0, y1):
            s = (y - y0) / float(y1 - y0 - 1)
            w = int(round(w0 + (w1 - w0) * s))
            v.rect(y, y + 1, -w, w, 1.5, SHELL, lv(s, 3, 11))
        v.rect(y1, y1 + 1, -(w0), w0, 1.0, FLESH)
    cells = C.poly_cells([(35, -3.6), (40, -6.4), (47, -5.6), (64, 0), (47, 5.6), (40, 6.4), (35, 3.6)])
    for (y, z), k in sorted(K.edge_dist(cells).items()):
        g = (y - 35) / 29.0
        if k == 0 and y > 38:
            v.put(y, z, 0.25, RIM, lv(g, 1, 6))
        elif abs(z + 0.5) < 1 and y < 56:
            v.put(y, z, 0.875, VENOM, 0)
        else:
            v.put(y, z, 1.0 - (0.25 if k <= 1 else 0), SHELL, max(1, lv(g, 4, 13) - (2 if z > 0 else 0)))
    for sg in (1, -1):
        pincer(v, lambda p, sg=sg: (25.0 + 0.95 * p[0], sg * (4.0 + 0.42 * p[0] + 0.72 * p[1] * -1)), t=0.875, k=0.84)
    sac(d, 31, 0, 2.8, 2.25)
    knob(v, -17)
    return d


def scythe():
    """낫 — 머리 위로 치켜든 꼬리. 마디 여섯이 앞으로 휘어 내려오고 끝의 침이 날이 된다"""
    d = design("scythe", "전갈 낫")
    v = d.vox
    C.haft(v, LOOK, -21, 34, rings=(-21, -9, 8, 20), wrap=(-8, 8))
    tail(v, [(33.0, 0.0), (42.0, 1.0), (48.0, -5.0), (48.6, -14.0), (44.0, -22.0)], [3.2, 4.2, 4.6, 4.8, 4.8], 5, t=1.75, t1=1.5, out=-1, spines=3.0)
    for (y, z), q in sorted(K.edge_dist(C.poly_cells([(47, -20), (49, -26), (45, -32), (38, -32), (36, -26), (39, -20)])).items()):
        v.put(y, z, 1.75 if q else 1.375, SHELL, lv((y - 36) / 13.0, 3, 11) if q else 2)
    sting(v, [(40.0, -28.0), (33.6, -34.0), (24.0, -36.6), (14.0, -34.6), (6.0, -28.6)], [4.6, 4.8, 4.0, 2.7, 0.5], inner=-1, t=1.0)
    C.spike(v, 34, -38, -50, 6, 3.6, SHELL, RIM, t=0.625)
    sac(d, 42.6, -26, 3.4, 2.375)
    knob(v, -21)
    return d


def hammer():
    """망치 — 껍데기 덩이. 양 끝으로 갈수록 두꺼워지는 껍데기 판을 겹치고, 등에는 가시를 세웠다"""
    d = design("hammer", "전갈 망치")
    v = d.vox
    C.haft(v, LOOK, -13, 13, rings=(-6, 6), wrap=(-5, 5))
    for sg in (1, -1):
        for z0, z1, h, x in ((0, 3, 5, 3.5), (3, 4, 4, 2.75), (4, 8, 6, 4.25), (8, 9, 5, 3.25), (9, 14, 8, 5.25)):
            joint = z1 - z0 == 1
            for zc in range(z0, z1):
                s = (zc - z0) / float(max(1, z1 - z0 - 1))
                for y in range(18 - h, 18 + h):
                    k = min(y - 18 + h, 17 + h - y)
                    if joint:
                        v.put(y, zs(zc, sg), x, FLESH)
                    elif zc == 13:
                        v.put(y, zs(zc, sg), x - (1.25 if k == 0 else 0.25), RIM, lv((y - 10) / 16.0, 1, 5))
                    else:
                        v.put(y, zs(zc, sg), x - (1.0 if k == 0 else 0), SHELL, max(1, min(12, lv(0.55 * (y - 18 + h) / (2.0 * h) + 0.35 * s, 2, 12))))
        for zc, n in ((5, 5), (10, 7)):
            C.spike(v, 23.5 if zc == 5 else 25.5, zs(zc, sg) + 0.5, 14 * sg, n, 3.6, SHELL, RIM, t=0.875)
        for y in range(14, 23):  # 타격면의 독 금
            v.put(y, zs(13, sg), 0.5 if y % 3 else 1.5, VENOM, 0)
    sac(d, 18, 0, 3.8, 4.75)
    v.rect(8, 13, -2, 2, 1.75, SHELL, 5)
    knob(v, -13)
    return d


def shield():
    """방패 — 전갈의 등. 위로는 집게 둘을 쳐들고, 겹친 등딱지를 따라 말린 꼬리가 한가운데로 침을 겨눈다"""
    d = design("shield", "전갈 방패")
    v = d.vox
    xb = 1.0
    body = C.poly_cells([(14, -7), (16, 0), (14, 7), (8, 11.4), (-2, 11.6), (-11, 7.4), (-18, 0), (-11, -7.4), (-2, -11.6), (8, -11.4)])
    dist = K.edge_dist(body)
    for (y, z), k in sorted(dist.items()):
        s = ((y + 0.3 * abs(z + 0.5) + 18) / 6.6) % 1.0
        if k == 0:
            v.put(y, z, 0, RIM, lv((y + 18) / 34.0, 0, 5), x0=xb, x1=1.75)
        elif s < 0.16:
            v.put(y, z, 0, FLESH, 0, x0=xb, x1=1.625)
        else:
            v.put(y, z, 0, SHELL, max(1, lv(0.12 + 0.6 * s + 0.2 * (1 - abs(z) / 12.0), 1, 11) - (1 if z > 0 else 0)), x0=xb, x1=2.0 if k > 1 else 1.875)
    top = L_shift(v)
    for sg in (1, -1):
        pincer(top, lambda p, sg=sg: (9.0 + 0.62 * p[0] - 0.1 * p[1], sg * (9.4 - 0.12 * p[0] + 0.62 * p[1] * -1)), t=1.0, k=0.9)
        for y, z, a in ((3, 11, 78), (-5, 10, 104), (-12, 6, 128)):
            C.spike(top, y, z * sg, a * sg, 5.4, 3.4, SHELL, RIM, t=0.75)
    top.flush(xb, 2.0)
    for y in range(-15, 15):  # 등줄기의 독
        for z in (-1, 0):
            if ((y + 18) / 6.6) % 1.0 > 0.2:
                v.put(y, z, 0, VENOM, 0, x0=xb, x1=2.25)
    for y, z in C.poly_cells([(8.4, 0), (2, 6.4), (-4.4, 0), (2, -6.4)]):
        v.put(y, z, 0, FLESH, 0, x0=xb, x1=2.5)
    K.gem(d, 2, 0, 5.0, 0.75, DROP, x=2.5, name="venom")
    v.rect(-3, 3, -1, 1, 0.0, CLOTH, x0=-0.5, x1=0.5)
    for y in (-4, 3):
        v.rect(y, y + 1, -1, 1, 0.0, FLESH, x0=-0.5, x1=1.0)
    return C.L.lift(d)


class L_shift:
    """방패의 앞면에 얹을 그림: put 을 모아 두었다가 (뒤 x, 앞 x) 구간으로 옮겨 놓음"""

    def __init__(self, v):
        self.v, self.c = v, {}

    def put(self, y, z, t, mat, aux=0, **kw):
        self.c[(y, z)] = (t, mat, aux)

    def has(self, y, z):
        return (y, z) in self.c

    def paint(self, y, z, mat, aux=0):
        self.c[(y, z)] = (self.c[(y, z)][0], mat, aux)

    def flush(self, x0, x1):
        for (y, z), (t, mat, aux) in sorted(self.c.items()):
            self.v.erase(y, z) if x0 < 1.5 else None
            self.v.put(y, z, 0, mat, aux, x0=x0, x1=x1 + (0.25 if t > 0.8 else 0.0 if t > 0.5 else -0.25))


def bow():
    """활 — 두 꼬리. 손잡이의 독주머니에서 위아래로 꼬리가 뻗어 휘고, 끝마다 독침"""
    d = design("bow", "전갈 활")
    v = d.vox
    for sg in (1, -1):
        def m(p):
            return (p[0] * sg, p[1])
        tail(v, [m(p) for p in ((3.0, -3.4), (9.0, -7.8), (16.0, -8.0), (21.6, -4.4), (25.6, 1.0))], [3.0, 3.4, 3.1, 2.6, 2.1], 4, t=1.125, t1=0.875, out=sg, spines=3.0)
        sting(v, [m(p) for p in ((25.6, 1.6), (29.6, 6.0), (34.4, 7.4), (38.0, 4.4))], [2.3, 2.1, 1.5, 0.5], inner=sg, t=0.75)
    d.box(-0.125, 0.125, -29.5, 29.5, 5.75, 6.05, K.line_mat("#8edc1a", "#ccfa46", "#f4ffb4"), 15, name="string", faces=("west", "east", "north", "south"))
    v.rect(-4, 4, -4, -1, 0.875, CLOTH)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -4, -1, 1.0, CORD, 5)
    for (y, z), q in sorted(K.edge_dist(C.poly_cells([(5, -2), (5, -7), (2, -11.6), (-2, -11.6), (-5, -7), (-5, -2)])).items()):
        v.put(y, z, 1.375 if q else 1.125, SHELL, lv((y + 5) / 10.0, 4, 10) if q else 2)
    K.gem(d, 0, -7, 2.8, 2.0, DROP, name="venom")
    return d


def wand():
    """완드 — 독구슬을 감은 꼬리. 자루에서 돋은 꼬리가 한 바퀴 감기며 독구슬을 품는다"""
    d = design("wand", "전갈 완드")
    v = d.vox
    C.haft(v, LOOK, -13, 23, rings=(-13, -6, 5, 13), wrap=(-5, 5))
    tail(v, [(22.0, 0.0), (28.0, 5.4), (35.0, 10.6), (43.6, 11.4), (51.0, 6.4), (53.4, -2.0), (50.0, -9.4)], [2.6, 3.4, 3.7, 3.7, 3.5, 3.2, 2.8], 7, t=1.5, t1=1.125, out=-1, spines=3.4)
    sting(v, [(50.0, -9.4), (45.0, -13.0), (38.6, -12.6), (34.0, -8.0)], [2.9, 2.6, 1.9, 0.5], inner=1, t=1.0)
    for sg in (-1,):
        cells = K.band([(22.0, -1.6), (25.6, -5.4), (30.6, -6.6)], [2.0, 1.6, 0.5])
        for (y, z), (g, u) in cells.items():
            v.put(y, z, 1.0, SHELL, lv(g, 4, 12))
    v.rect(19, 24, -3, 3, 1.75, SHELL, 6)
    v.rect(23, 24, -3, 3, 1.875, RIM, 2)
    K.gem(d, 40, -0.6, 6.4, 3.25, DROP, name="venom")
    for y, z, r in ((31, -1, 1.4), (27.6, 0.6, 1.0)):
        K.gem(d, y, z, r, 0.75, DROP, name="venom")
    knob(v, -13)
    return d


def scepter():
    """홀 — 독을 문 집게. 큰 집게발 둘이 독방울을 맞잡고, 그 뒤로 꼬리침이 솟는다"""
    d = design("scepter", "전갈 홀")
    v = d.vox
    C.haft(v, LOOK, -11, 24, rings=(-11, 8, 15), wrap=(-8, 8))
    for sg in (1, -1):
        cells = K.band(sg_pts([(25.0, 2.0), (30.0, 9.0), (38.0, 13.4), (47.0, 12.4), (54.0, 6.0)], sg), [3.4, 4.2, 4.2, 3.2, 0.5])
        dist = K.edge_dist(set(cells))
        for (y, z), (g, u) in sorted(cells.items()):
            w = u * sg  # 안쪽이 양수
            if g > 0.9:
                v.put(y, z, 0.375, RIM, 6)
            elif dist[(y, z)] == 0 and w > 0 and g > 0.3:
                tooth = int(g * 30) % 4 == 0
                v.put(y, z, 0.75 if tooth else 0.375, IV if tooth else RIM, 3 if tooth else 2)
            else:
                v.put(y, z, 1.25 - (0.25 if dist[(y, z)] == 0 else 0), SHELL, max(1, lv(0.3 + 0.5 * g - 0.3 * w, 2, 12)))
        for a in ((33, 13.6, 66, 6, 3.6), (42, 16, 48, 6, 3.4)):
            C.spike(v, a[0], a[1] * sg, a[2] * sg, a[3], a[4], SHELL, RIM, t=0.625)
        inner = K.band(sg_pts([(27.0, 2.0), (31.0, 5.4), (35.6, 6.0)], sg), [2.0, 1.7, 0.5])
        for (y, z), (g, u) in inner.items():
            v.put(y, z, 0.875, SHELL, lv(g, 5, 12))
    for (y, z), q in sorted(K.edge_dist(C.poly_cells([(22, -3), (28, -5), (31, 0), (28, 5), (22, 3)])).items()):
        v.put(y, z, 1.875 if q else 1.5, SHELL, lv((y - 22) / 9.0, 4, 10) if q else 2)
    K.gem(d, 41, 0, 5.0, 2.75, DROP, name="venom")
    K.gem(d, 26.4, 0, 2.2, 2.25, DROP, name="venom")
    K.gem(d, 50.6, 0, 1.6, 0.75, DROP, name="venom")
    knob(v, -11)
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (250, 170, 80)
NOTES = {"sword": "곧게 편 꼬리", "dagger": "독침", "axe": "큰 집게발", "lance": "독침창", "scythe": "치켜든 꼬리", "hammer": "껍데기 덩이", "shield": "전갈의 등",
         "bow": "두 꼬리", "wand": "독구슬을 감은 꼬리", "scepter": "독을 문 집게"}
icon = C.icon_maker(np.concatenate([_hx("#0e0504", "#22100a", "#3c1e12"), _steps(9, "#3a1006", "#6e2608", "#a8480e", "#dc741e", "#fa9e3c", "#ffc668", "#fff2ca"), _hx("#4f8c06", "#8edc1a", "#ccfa46", "#f4ffb4"), _hx("#7a5626", "#d6ae6c")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
