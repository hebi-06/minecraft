#!/usr/bin/env python3
"""세계수 무기 (영웅 · 40렙) — 컨셉 무기 새 디자인 2번 (2026-12-30, 사용자 "다른것도 더 만들어").

디자인 — 「살아 있는 세계수」: 세계수의 뿌리와 가지로 벼린 무기. 거인을 쓰러뜨린 재료라 뿌리 속에 호박빛 씨앗 (심장) 이 뛴다.
  · 톱니 진 **잎날** (짙은 초록 → 밝은 연두 테), 잎맥을 따라 뿌리에서 끝으로 오르는 **금빛 수액** · 나무껍질 뼈대 · 덩굴 · 사슴뿔 (세계수의 잎을 먹는 사슴 넷) · 나이테
  종류마다: 검 = 큰 잎날 · 단검 = 가시 · 도끼 = 나이테 원반에 돋은 잎날 · 창 = 뿌리가 꼰 잎창 · 낫 = 휜 가지와 늘어진 덩굴 · 망치 = 그루터기 (양 끝에 나이테) ·
  방패 = 세계수 문장 · 활 = 잎이 돋은 산 가지 · 완드 = 작은 세계수 · 홀 = 사슴 머리뼈와 뿔.
방식 · 규칙은 weapon_c_abyss.py 와 같음 (굵은 칸 · 밝은 테 · 그라데이션 · 움직이는 것은 수액 · 씨앗뿐).

  python3 tools/weapon_c_worldtree.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, L, _hx, _steps, at, design, flow, grad, lv, metal, pulse, sg_pts  # noqa: E402

BARK = metal("bark", "#140b05", "#2c1b0d", "#4e3319", "#7a5631", "#ab854f")
BARK_L = metal("barkl", "#24160a", "#46301a", "#6d4a28", "#976d40", "#c39a63")  # 그루터기의 밝은 결
WOOD = metal("wood", "#100904", "#23150a", "#3c2813", "#5e4020", "#856137")
LEAF = grad("leaf", 14, "#06200f", "#0c3a19", "#176027", "#2a8a31", "#52b53b", "#96dc52", "#d8f68c", emit=4)
RIM = grad("leafrim", 7, "#7fd24a", "#b4ee70", "#dcf8a0", "#effcc4", emit=13, edge=False)
SAP = flow("sap", "#8a4b06", "#cc8410", "#f7b92c", "#ffe07a", lam=18, noise=0.15)
NUT = pulse("nut", "#8a4b06", "#d0820f", "#f9b528", "#ffdc70", lo=0.5)
SEED = K.gem_mat("#7a3a04", "#dd8410", "#ffbe34", "#ffe892", "#ffffff")
VINE = grad("vine", 10, "#0c2a12", "#17491d", "#2a7029", "#479a35", "#7cc64a", "#b8e878", emit=2)
HORN = grad("horn", 9, "#6a5232", "#a58858", "#d8c08a", "#f2e2b8", "#fff6de", "#fffdf4", emit=4)
RING = grad("ring", 8, "#3a220e", "#5f3d1c", "#8c6234", "#b98c54", "#dcb47c", "#f2d8a8", edge=False)
HOLE = metal("hole", "#050302", "#0a0604", "#120a06", "#1c110a", "#2a1a10")
LOOK = C.Look(BARK, LEAF, RIM, SAP, WOOD, VINE, 6)


# ------------------------------------------------------------ 모양


def leaf(v, y, z, ang, n, w, t=0.375, lo=5, hi=12, over=False):
    """잎 하나: (y, z) 에서 ang 도 (0 = 끝 쪽 · 90 = 등 쪽 +z · -90 = 날 쪽 -z) 로 길이 n · 폭 w. 잎맥이 밝고 끝은 밝은 테"""
    a = math.radians(ang)
    u, m = np.array([math.cos(a), math.sin(a)]), np.array([-math.sin(a), math.cos(a)])
    b = np.array([y, z], float)
    poly = [b, b + u * 0.32 * n + m * w / 2, b + u * 0.68 * n + m * w * 0.34, b + u * n, b + u * 0.68 * n - m * w * 0.34, b + u * 0.32 * n - m * w / 2]
    for cy, cz in L.raster([tuple(p) for p in poly]):
        d = np.array([cy + 0.5, cz + 0.5]) - b
        s, q = float(d @ u) / n, float(d @ m)
        if v.has(cy, cz) and not over:
            continue
        if s > 0.8:
            v.put(cy, cz, max(0.25, t - 0.125), RIM, lv(s, 2, 6))
        elif abs(q) < 0.55:
            v.put(cy, cz, t + 0.125, LEAF, 13 if s > 0.25 else 9)
        else:
            v.put(cy, cz, t, LEAF, lv(0.25 + 0.65 * s, lo, hi))


def leaf_blade(v, y0, y1, half, period=7, tooth=1.7, stop=0.86, ts=0.75, rib=1, off=3):
    """톱니 진 잎날 (양날): 가운데 잎맥 = 수액, 톱니 끝마다 곁잎맥. half = [(y, 반폭)], 양쪽 톱니는 off 줄 어긋남"""
    for sg in (1, -1):
        shift = 0 if sg > 0 else off
        wid = {}
        for y in range(y0, y1):
            p = (y - y0 + shift) % period
            grow = tooth * p / (period - 1.0) if (y - y0) / float(y1 - y0) < stop else 0.0
            wid[y] = max(1, int(round(at(half, y + 0.5) + grow)))
        peaks = [y for y in range(y0, y1) if (y - y0 + shift) % period == period - 1]
        for y in range(y0, y1):
            g, w = (y - y0) / (y1 - 1.0 - y0), wid[y]
            for i in range(w):
                z = i if sg > 0 else -1 - i
                if w == 1:
                    v.put(y, z, ts - 0.25, RIM, 6)
                elif i == w - 1:
                    v.put(y, z, 0.25, RIM, lv(g, 1, 6))
                elif i < rib and w > 2:
                    v.put(y, z, ts, SAP, 0)
                else:
                    vein = any(abs((yk - y) - (wid[yk] - 1 - i) * 0.9) < 0.55 for yk in peaks if y <= yk)
                    a = lv(0.45 * g + 0.5 * i / max(1.0, w - 1.0), 1, 10)
                    v.put(y, z, ts - 0.125 if vein else ts - 0.25 if i > rib else ts, LEAF, min(13, a + 3) if vein else max(0, a - (2 if i == rib else 0)))


def root(v, pts, hws, t0=1.25, t1=0.5, glow=True, tip=None):
    """뿌리 · 가지: 나무껍질 띠 — 가운데를 따라 수액이 비치는 금이 드문드문"""
    cells = K.band(pts, hws)
    n = sum(math.hypot(b[0] - a[0], b[1] - a[1]) for a, b in zip(pts[:-1], pts[1:]))
    for (y, z), (g, u) in sorted(cells.items()):
        t = t0 + (t1 - t0) * g
        if glow and abs(u) < 0.22 and int(g * n) % 5 < 2 and 0.12 < g < 0.8:
            v.put(y, z, t, SAP, 0)
        else:
            v.put(y, z, t, tip if tip and g > 0.86 else BARK, 5 if tip and g > 0.86 else 0)
    return cells


def hang(v, y, z, n, t=0.375, ph=0.0, x=0.0, drop=True):
    """늘어진 덩굴: n 줄 · 살짝 물결 · 잎 두셋 · 끝에 빛나는 방울"""
    for i in range(n):
        zz = z + int(round(0.8 * math.sin(i * 0.7 + ph)))
        if i == n - 1 and drop:
            v.put(y - i, zz, t + 0.125, NUT, (i * 2) % 12, x=x)
        else:
            v.put(y - i, zz, t, VINE, lv(1 - i / float(n), 3, 7), x=x)
            if i % 3 == 1:
                v.put(y - i, zz + (1 if (i // 3) % 2 else -1), 0.25, LEAF, 11, x=x)


def seed(d, y, z, r, t, frame=True):
    """호박빛 씨앗 (나무껍질 테)"""
    if frame:
        q = r + 1.0
        L.fill(d.vox, [(y - q, z), (y, z + q), (y + q, z), (y, z - q)], t - 0.375, BARK)
    K.gem(d, y, z, r, t, SEED, name="seed")


def acorn(v, y_top, t=1.0):
    """자루 끝 도토리: 껍질 갓 + 뛰는 알맹이"""
    v.stamp(y_top, -3, [".BBBB.", "BBBBBB", ".NNNN.", ".NNNN.", "..NN.."], {"B": (BARK, t), "N": (NUT, t - 0.125)})
    v.put(y_top - 2, -1, t - 0.125, RIM, 6)


# ------------------------------------------------------------ 종류


def sword():
    """검 — 세계수의 잎날. 톱니 진 넓은 잎이 그대로 날, 금빛 수액이 잎맥을 타고 끝까지 오른다. 뿌리 둘이 코등이, 자루 끝은 도토리"""
    d = design("sword", "세계수 검")
    v = d.vox
    leaf_blade(v, 11, 60, [(11, 2.6), (17, 4.4), (27, 6.2), (37, 6.2), (47, 4.6), (55, 2.6), (60, 0.8)])
    cells = root(v, [(6.0, -3.0), (4.4, -7.5), (5.6, -12.0), (10.0, -14.6), (14.6, -13.0)], [2.6, 2.3, 2.0, 1.5, 0.7])
    root(v, [(5.0, -11.0), (2.0, -14.0), (0.4, -17.0)], [1.4, 1.0, 0.5], 0.875, 0.375, glow=False)
    root(v, [(6.0, 3.0), (7.4, 7.5), (5.4, 11.6), (1.0, 13.0), (-2.4, 11.0)], [2.5, 2.2, 1.8, 1.4, 0.7])
    leaf(v, 14, -13, -15, 7, 4.4)
    leaf(v, 7, 11, 40, 7, 4.4)
    leaf(v, 9, -14, -75, 6, 4)
    v.rect(9, 12, -3, 3, 1.25, BARK)
    v.rect(9, 12, -1, 1, 1.375, SAP, 0)
    seed(d, 6, 0, 3.6, 2.125)
    C.grip(v, LOOK, -6, 3)
    acorn(v, -7)
    return d


def dagger():
    """단검 — 가시. 앞으로 휜 가시날과 등의 잔가시, 잎 두 장이 코등이, 덩굴이 손가락을 감싼다"""
    d = design("dagger", "세계수 단검")
    v = d.vox
    C.claw(v, K.band([(5.0, 0.0), (9.2, 0.6), (13.6, -0.2), (17.4, -2.8), (20.2, -6.8), (21.4, -11.6)], [2.5, 2.9, 2.8, 2.3, 1.5, 0.45]), LOOK, ts=0.75, dark=0.45)
    for y, z in ((8, 3), (12, 3), (16, 1)):
        v.put(y, z, 0.625, BARK)
        v.put(y + 1, z, 0.625, BARK)
        v.put(y + 1, z + 1, 0.5, RIM, 3)
        v.put(y + 2, z + 1, 0.375, RIM, 6)
    leaf(v, 5, 3, 62, 8, 5, 0.5)
    leaf(v, 5, -3, -58, 7, 5, 0.5)
    for (y, z), (g, u) in K.band([(2.6, -4.0), (0.8, -6.6), (-2.0, -6.8), (-4.4, -5.0), (-4.6, -2.8)], [1.1, 1.0, 0.9, 0.8, 0.6]).items():
        v.put(y, z, 0.625 - 0.25 * g, VINE, lv(1 - g, 3, 8))
    leaf(v, -2, -8, -120, 5, 3.4)
    v.rect(2, 6, -3, 3, 0.875, BARK)
    seed(d, 4, 0, 2.4, 1.25)
    K.grip(v, -3, 2, WOOD, VINE, BARK, 0.625, 3, 6)
    v.stamp(-4, -2, ["BBBB", "NNNN", "NNNN", ".NN."], {"B": (BARK, 0.875), "N": (NUT, 0.75)})
    v.put(-5, -1, 0.75, RIM, 6)
    return d


def axe():
    """도끼 — 나이테. 세계수의 나이테 원반에서 잎날이 앞으로 크게 돋았다. 원반 둘레는 빛나는 수액, 뒤로는 잎 달린 가지"""
    d = design("axe", "세계수 도끼")
    v = d.vox
    C.haft(v, LOOK, -11, 33, rings=(-11, 7), wrap=(-7, 7))
    cy, cz = 24.0, -2.0

    def ro(y, z):
        a, b = abs(y + 0.5 - cy), abs(z + 0.5 - cz)
        return max(a, b, (a + b) * 0.74)

    poly = [(32.0, -6.0), (38.0, -9.0), (42.6, -13.6), (44.6, -19.0), (39.6, -19.6), (34.0, -22.4), (28.0, -24.0), (21.0, -24.2), (14.0, -22.4), (8.0, -18.6), (3.0, -15.0), (8.6, -11.4), (15.0, -6.0)]
    cells = {c for c in C.poly_cells(poly) if ro(*c) >= 8.0}
    for y0, n in ((37, 3), (30, 3), (23, 3), (16, 3), (10, 2)):  # 날의 톱니 (앞 가장자리 — 위로 갈수록 나옴)
        for i in range(n):
            zf = min(z for y, z in cells if y == y0 + i) if any(y == y0 + i for y, z in cells) else None
            if zf is not None:
                for q in range(1, 1 + (i + 1) // 1 - (1 if n == 2 and i else 0)):
                    cells.add((y0 + i, zf - q))
    dist = C.edge_plate(v, cells, LOOK, lambda y, z: z < -8 and ((y, z - 1) not in cells or (y > 36 and (y + 1, z) not in cells)), depth=15.0)
    for y, z in cells:  # 부챗살 잎맥
        th = math.degrees(math.atan2(-(z + 0.5 - cz), y + 0.5 - cy))
        if dist.get((y, z), 0) > 1 and min(abs(th - q) for q in (38, 62, 88, 114, 138)) < 26.0 / math.hypot(y - cy, z - cz):
            v.put(y, z, 1.0, LEAF, min(13, lv(1.0 - dist[(y, z)] / 15.0, 4, 13)))
    for y in range(14, 35):  # 나이테 원반
        for z in range(-13, 10):
            r = ro(y, z)
            if r >= 9.2:
                continue
            if r >= 8.0:
                v.put(y, z, 1.75, BARK)
            elif 6.0 <= r < 7.0:
                v.put(y, z, 1.625, SAP, 0)
            else:
                v.put(y, z, 1.5, RING, {0: 7, 1: 5, 2: 2, 3: 6, 4: 4, 5: 2, 7: 3}[int(r)])
    root(v, [(27.0, 6.0), (31.0, 9.6), (36.6, 10.6)], [1.8, 1.4, 0.6], 1.25, 0.5, glow=False)
    root(v, [(20.0, 6.0), (17.0, 9.6), (15.6, 13.4)], [1.7, 1.2, 0.5], 1.125, 0.5, glow=False)
    for a in ((36, 10, 10, 7, 4.6), (31, 11, 75, 7, 4.6), (18, 10, 60, 6, 4), (15, 13, 125, 6, 4), (31, -1, -18, 10, 6), (31, 0, 26, 9, 5)):
        leaf(v, *a)
    seed(d, 24, -2, 2.8, 2.25, frame=False)
    C.coil(v, 8, 15, 1.25, VINE, 4, 8, R=1.7, w0=0.8, w1=0.7)
    acorn(v, -12)
    d.fp_scale = 0.54
    return d


def lance():
    """창 — 뿌리가 꼰 자루 끝에 톱니 진 큰 잎창. 목에서 뿌리 둘이 뿔처럼 벌어져 솟고, 씨앗이 그 사이에서 뛴다"""
    d = design("lance", "세계수 창")
    v = d.vox
    C.haft(v, LOOK, -17, 22, rings=(-17, -8, 7), wrap=(-7, 7))
    C.coil(v, 8, 23, 1.75, BARK, 0, 0, R=1.6, w0=1.1, w1=1.0)
    C.coil(v, 8, 22, 1.75, VINE, 4, 8, R=1.8, w0=0.75, w1=0.6, phase=0.5)
    leaf_blade(v, 28, 64, [(28, 3.0), (34, 6.4), (41, 7.4), (49, 5.8), (57, 3.0), (64, 0.7)], period=6, tooth=1.6)
    for sg in (1, -1):
        root(v, sg_pts([(24.0, 2.0), (23.0, 7.0), (26.4, 11.4), (32.0, 13.0), (38.4, 11.6)], sg), [2.6, 2.3, 1.9, 1.4, 0.6])
        leaf(v, 37, 11 * sg - (1 if sg < 0 else 0), 8 * sg, 8, 4.6)
        leaf(v, 27, 12 * sg - (1 if sg < 0 else 0), 78 * sg, 6, 4)
        root(v, sg_pts([(24.0, 6.0), (20.0, 8.6), (16.6, 8.0)], sg), [1.4, 1.0, 0.5], 0.875, 0.375, glow=False)
    v.rect(21, 28, -3, 3, 1.375, BARK)
    seed(d, 24.5, 0, 3.2, 2.0)
    for i, (z, n) in enumerate(((-2, 5), (0, 7), (1, 4))):  # 물미의 잔뿌리
        for q in range(n):
            v.put(-18 - q, z, max(0.25, 0.75 - 0.1 * q), BARK if q < n - 2 else SAP, 0)
    return d


def scythe():
    """낫 — 휜 가지. 크게 휜 가지 아래로 톱니 진 잎날이 펼쳐지고, 가지 위에는 잎, 뒤로는 덩굴이 늘어진다"""
    d = design("scythe", "세계수 낫")
    v = d.vox
    C.haft(v, LOOK, -21, 40, rings=(-21, -9, 8), wrap=(-8, 8))
    C.coil(v, 12, 34, 2.5, VINE, 4, 8, R=1.7, w0=0.9, w1=0.6)
    blade = K.band([(38.0, -1.0), (39.0, -9.0), (36.6, -17.4), (31.2, -25.4), (23.4, -31.8), (13.6, -35.6)], [5.2, 5.8, 5.4, 4.4, 2.9, 0.5])
    for z0 in range(-30, -3, 5):  # 안쪽 톱니
        ys = [y for (y, z) in blade if z == z0]
        if ys:
            blade[(min(ys) - 1, z0)] = blade[(min(ys) - 1, z0 - 1)] = blade[(min(ys) - 2, z0 - 1)] = (blade[(min(ys), z0)][0], 1.0)
    C.claw(v, blade, LOOK, inner=1, ts=0.875, spine=1, core=False, dark=0.0, lo=1, hi=12)
    spine = [(39.5, 3.0), (44.6, -5.0), (44.4, -13.0), (40.4, -22.0), (32.6, -29.6), (22.4, -34.4)]
    for k0 in range(5):  # 곁잎맥
        for y, z in K.line_cells((41 - k0 * 2, -6 - 5 * k0), (33 - k0 * 3, -9 - 5 * k0)):
            if (y, z) in blade and blade[(y, z)][1] < 0.86:
                v.put(y, z, 0.875, LEAF, 11)
    root(v, spine, [2.6, 2.4, 2.1, 1.8, 1.4, 0.6], 1.5, 0.625)
    for a in ((46, -4, 5, 8, 5), (46, -11, -30, 8, 5), (44, -18, -40, 7, 4.6), (38, -26, -55, 7, 4.4), (30, -32, -70, 6, 4), (45, 3, 40, 7, 4.6)):
        leaf(v, *a)
    root(v, [(40.0, 2.0), (39.0, 7.0), (41.6, 11.0), (46.0, 12.0)], [2.2, 1.8, 1.3, 0.6])
    leaf(v, 45, 12, 15, 7, 4.4)
    hang(v, 37, 5, 11, ph=0.4)
    hang(v, 38, 9, 7, ph=2.0)
    v.rect(35, 45, -3, 3, 1.625, BARK)
    seed(d, 40, 0, 3.2, 2.25)
    for z, n in ((-1, 5), (0, 7)):
        for q in range(n):
            v.put(-22 - q, z, max(0.25, 0.875 - 0.12 * q), BARK if q < n - 2 else SAP, 0)
    return d


def hammer():
    """망치 — 그루터기. 세계수의 그루터기를 통째로 눕힌 머리, 양 끝 타격면에 빛나는 나이테. 뿌리가 머리를 움켜쥐고 위에는 새싹이 돋았다"""
    d = design("hammer", "세계수 망치")
    v = d.vox
    C.haft(v, LOOK, -13, 12, rings=(-6, 5), wrap=(-5, 5))
    yc, R = 17.5, 6.9
    for y in range(10, 25):
        dy = abs(y + 0.5 - yc)
        if dy >= R:
            continue
        xh = min(4.75, (R - dy) * 1.25 + 0.5)
        xh = max(1.5, round(xh * 4) / 4.0)
        for z in range(-13, 13):
            end = z in (-13, 12)
            if end:
                for i in range(int(-xh * 2), int(xh * 2)):
                    x = (i + 0.5) / 2.0
                    r = max(abs(x) * 1.25, dy, (abs(x) * 1.25 + dy) * 0.74)
                    m, a = (BARK, 0) if r >= 5.8 else (NUT, 3) if 3.0 <= r < 4.0 else (RING, {0: 7, 1: 4, 2: 6, 4: 5, 5: 2}[int(r)])
                    v.put(y, z, 0, m, a, x0=i / 2.0, x1=(i + 1) / 2.0)
            else:
                v.put(y, z, xh if y % 3 else xh - 0.25, BARK_L if y % 3 else BARK)  # 껍질의 긴 결 (세 줄마다 홈)
    for sg in (1, -1):  # 머리를 움켜쥔 뿌리 두 가닥 (앞뒤로 감음)
        for q, zc in enumerate((5, 9)):
            for y in range(9, 26):
                dy = abs(y + 0.5 - yc)
                xh = max(1.5, min(5.25, (R - dy) * 1.25 + 1.25))
                off = int(round((y - 17) * (0.28 if q == 0 else -0.2)))
                z = (zc + off) * sg - (1 if sg < 0 else 0)
                if dy < R + 0.9 and abs(z) < 13:
                    for zz in (z, z + (1 if sg > 0 else -1)):
                        v.put(y, zz, xh, VINE if q else WOOD, 5 if q else 0)
    for y, z in ((13, -3), (14, -4), (15, -4), (16, -5), (20, 3), (21, 4), (22, 4), (12, 3), (13, 4), (22, -4), (21, -3)):  # 수액이 비치는 금
        dy = abs(y + 0.5 - yc)
        v.put(y, z, min(4.75, (R - dy) * 1.25 + 0.5) + 0.125, SAP, 0)
    seed(d, 17.5, 0, 3.4, 5.5, frame=False)
    L.fill(v, [(17.5 - 4.6, 0), (17.5, 4.6), (17.5 + 4.6, 0), (17.5, -4.6)], 5.125, WOOD)
    root(v, [(12.0, -2.0), (8.6, -5.0), (6.0, -9.0)], [1.8, 1.4, 0.6], 1.5, 0.5)
    root(v, [(12.0, 2.0), (9.0, 5.4), (7.6, 9.4)], [1.8, 1.4, 0.6], 1.5, 0.5)
    for a in ((24, -1, -28, 9, 6, 0.75), (24, 1, 24, 10, 6, 0.75), (24, -5, -70, 6, 4, 0.625), (24, 6, 62, 6, 4, 0.625)):
        leaf(v, *a)
    acorn(v, -14)
    return d


def shield():
    """방패 — 세계수 문장. 나무껍질 테 안의 짙은 초록 판에 금빛 수액으로 뿌리와 가지를 편 세계수, 가지 끝마다 잎. 위쪽 모서리에 산 잎이 돋았다"""
    d = design("shield", "세계수 방패")
    v = d.vox
    xb, xm, xf = 1.0, 1.5, 2.0
    out = [(19, 0), (16.5, 6), (13, 11), (3, 12), (-6, 9), (-12, 4), (-16, 0), (-12, -4), (-6, -9), (3, -12), (13, -11), (16.5, -6)]
    cells = C.poly_cells([(float(a), float(b)) for a, b in out])
    dist = K.edge_dist(cells)
    for sg in (1, -1):
        for a in ((13, 9, 38, 9, 6), (9, 11, 78, 8, 5), (-5, 8, 118, 7, 4.6)):
            leaf(v, a[0], a[1] * sg - (1 if sg < 0 else 0), a[2] * sg, a[3], a[4], 0.5)
    for y in range(-20, 28):  # (잎을 판 자리로 옮김: 뒤판과 같은 두께 구간)
        for z in range(-24, 24):
            if v.has(y, z) and (y, z) not in cells:
                m = v.m[:, L.OY + y, L.OZ + z]
                i = int(np.argmax(m > 0))
                mat, aux = v.mats[m[i]], int(v.a[i, L.OY + y, L.OZ + z])
                v.erase(y, z)
                v.put(y, z, 0, mat, aux, x0=xb, x1=xf + 0.25)
    for (y, z), k in sorted(dist.items()):
        r = math.hypot(y + 0.5 - 4, z + 0.5) / 15.0
        v.put(y, z, 0, WOOD, x0=xb, x1=xm)
        if k <= 1:
            v.put(y, z, 0, BARK, x0=xm, x1=xf + 0.5)
        elif k == 2:
            v.put(y, z, 0, RIM, lv((y + 16) / 35.0, 0, 4), x0=xm, x1=xf + 0.125)
        else:
            v.put(y, z, 0, LEAF, lv(0.62 - 0.6 * r, 0, 9), x0=xm, x1=xf)

    def line(p, q, hw=0, mat=SAP, aux=0, up=0.5):
        for y, z in K.line_cells(p, q):
            for zz in range(z - hw, z + hw + 1):
                if dist.get((y, zz), 0) > 2:
                    v.put(y, zz, 0, mat, aux, x0=xm, x1=xf + up)

    for y in range(-5, 7):  # 줄기
        for z in (-2, -1, 0, 1) if y < 1 else (-1, 0):
            v.put(y, z, 0, SAP, 0, x0=xm, x1=xf + 0.625)
    for sg in (1, -1):
        q = lambda z: z if sg > 0 else -1 - z  # noqa: E731
        for p, e in (((5, 0), (11, 6)), ((3, 1), (7, 8)), ((7, 0), (15, 3)), ((-4, 1), (-9, 5)), ((-5, 0), (-12, 1)), ((-2, 1), (-4, 7))):
            line((p[0], q(p[1])), (e[0], q(e[1])))
        for y, z in ((12, 6), (13, 7), (11, 7), (12, 5), (8, 8), (9, 8), (8, 7), (15, 4), (14, 4), (10, 3), (11, 3), (9, 5), (13, 1), (6, 5)):  # 가지 끝의 잎
            if dist.get((y, q(z)), 0) > 2:
                v.put(y, q(z), 0, LEAF, 13, x0=xm, x1=xf + 0.375)
    K.gem(d, 2.5, 0.0, 3.0, 0.625, SEED, x=xf + 0.5, name="seed")
    v.rect(-3, 3, -1, 1, 0.0, WOOD, x0=-0.5, x1=0.5)
    for y in (-4, 3):
        v.rect(y, y + 1, -1, 1, 0.0, BARK, x0=-0.5, x1=xb)
    return L.lift(d)


def bow():
    """활 — 잎이 돋은 산 가지. 껍질 속으로 수액이 비치고 바깥으로 잎이 줄지어 돋았다. 팔 끝은 사슴뿔처럼 갈라짐, 시위는 금빛 수액 줄"""
    d = design("bow", "세계수 활")
    v = d.vox
    for sg in (1, -1):
        def m(p):
            return (p[0] * sg, p[1])

        def lf(y, z, ang, n, w):
            leaf(v, y * sg, z, ang if sg > 0 else 180 - ang, n, w)
        cells = K.band([m(p) for p in ((3.0, -2.4), (8.0, -6.2), (14.0, -7.6), (19.0, -5.2), (22.6, 0.0), (25.4, 5.6))], [2.2, 2.6, 2.6, 2.2, 1.8, 1.3])
        dist = K.edge_dist(set(cells))
        for (y, z), (g, u) in sorted(cells.items()):
            belly = u * sg > 0
            if belly and dist[(y, z)] == 0:
                v.put(y, z, 0.375, RIM, lv(g, 0, 5))
            elif abs(u) < 0.3 and int(g * 29) % 6 < 4 and 0.1 < g < 0.92:
                v.put(y, z, 1.0, SAP, 0)
            else:
                v.put(y, z, 1.0 - 0.25 * g, BARK)
        for a in ((7, -8, -62, 8, 5), (12, -10, -48, 9, 5.4), (17, -9, -30, 9, 5.4), (21, -5, -14, 8, 4.8), (15, -4, 55, 5, 3.4), (20, 0, 72, 5, 3.4)):
            lf(*a)
        for pts, hw in ((((25.0, 5.4), (29.0, 7.4), (32.6, 6.4)), (1.3, 1.0, 0.5)), (((26.0, 5.8), (27.0, 9.6), (30.0, 12.0)), (1.1, 0.9, 0.5)), (((24.0, 3.4), (27.6, 2.6), (30.4, 0.6)), (1.0, 0.8, 0.5))):
            for (y, z), (g, u) in K.band([m(p) for p in pts], list(hw)).items():
                v.put(y, z, 0.75 - 0.35 * g, HORN, lv(0.2 + 0.8 * g, 1, 8))
    d.box(-0.125, 0.125, -25.5, 25.5, 5.75, 6.05, K.line_mat("#b8730d", "#f7b92c", "#fff0b0"), 15, name="string", faces=("west", "east", "north", "south"))
    v.rect(-4, 4, -4, -1, 0.875, WOOD)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -4, -1, 1.0, VINE, 6)
    for y in (-5, 4):
        v.rect(y, y + 1, -6, 0, 1.25, BARK)
    L.fill(v, [(-4.6, -6.5), (0, -11.1), (4.6, -6.5), (0, -1.9)], 1.25, BARK)
    seed(d, 0, -6.8, 3.0, 1.75, frame=False)
    return d


def crown(v, y0, z0, ry, rz, rx, lo=3, hi=12, salt=0):
    """잎 덩어리 (네모진 구름 꼴): 가운데 (y0, z0) · 반지름들"""
    for y in range(int(y0 - ry) - 1, int(y0 + ry) + 2):
        for z in range(int(z0 - rz) - 1, int(z0 + rz) + 2):
            a, b = abs(y + 0.5 - y0) / ry, abs(z + 0.5 - z0) / rz
            r = (a ** 2.6 + b ** 2.6)
            if r >= 1.0:
                continue
            x = max(1.0, round(rx * (1 - r) ** (1 / 2.6)))
            top = (y + 0.5 - y0 + ry) / (2 * ry)
            k = K.cell_hash(np.array([y]), np.array([z]), 40 + salt)[0]
            v.put(y, z, x, LEAF, max(0, min(13, lv(0.12 + 0.75 * top + 0.12 * b, lo, hi) + (2 if k > 0.8 else -2 if k < 0.16 else 0))))


def wand():
    """완드 — 작은 세계수. 자루 끝에서 뿌리가 자루를 움켜쥐고, 휜 줄기 위로 잎 덩어리 셋, 가지마다 금빛 열매가 뛰고 덩굴이 늘어진다"""
    d = design("wand", "세계수 완드")
    v = d.vox
    C.haft(v, LOOK, -13, 20, rings=(-13, -6, 5), wrap=(-5, 5))
    C.coil(v, 9, 20, 1.25, BARK, 0, 0, R=1.6, w0=0.9, w1=1.2, phase=0.1)
    C.coil(v, 9, 20, 1.25, BARK, 0, 0, R=1.6, w0=0.8, w1=1.2, phase=0.6)
    root(v, [(19.0, 0.0), (25.0, -1.6), (31.0, 0.8), (38.0, 0.0)], [3.0, 2.5, 2.2, 1.8], 2.0, 1.5)
    root(v, [(28.0, -1.0), (32.0, -5.6), (37.0, -8.6)], [1.8, 1.5, 1.0], 1.25, 0.75)
    root(v, [(30.0, 1.0), (34.0, 5.6), (38.0, 8.4)], [1.7, 1.4, 1.0], 1.25, 0.75)
    for sg in (1, -1):
        root(v, sg_pts([(20.0, 1.6), (17.4, 4.6), (13.4, 5.4)], sg), [1.5, 1.2, 0.5], 1.0, 0.5, glow=False)
    crown(v, 39.0, -9.4, 4.6, 6.0, 4.5, 2, 11, 1)
    crown(v, 40.0, 9.4, 4.6, 6.0, 4.5, 2, 11, 2)
    crown(v, 46.4, 0.0, 6.6, 9.6, 6.5, 3, 13, 3)
    for y, z, t in ((42, -5, 6.75), (44, 6, 6.5), (37, -11, 5.0), (38, 11, 5.0), (48, -3, 7.0), (47, 2, 7.0), (40, 0, 6.0)):  # 열매
        v.rect(y, y + 2, z, z + 2, t, NUT, (y + z) % 12)
        v.put(y + 1, z, t, RIM, 6)
    for z, n, ph in ((-13, 9, 0.0), (-6, 7, 1.4), (6, 8, 2.6), (13, 10, 0.7)):
        hang(v, 35 if abs(z) > 8 else 39, z, n, ph=ph)
    for a in ((52, 0, -12, 6, 4.4, 1.0), (51, -5, -45, 5, 3.6, 0.75), (51, 5, 45, 5, 3.6, 0.75)):
        leaf(v, *a)
    v.stamp(-14, -1, ["BB", "BB", "NN", "NN"], {"B": (BARK, 0.875), "N": (NUT, 0.625)})
    return d


SKULL = [  # 사슴 머리뼈 오른쪽 반 (가운데에서 바깥으로 · 위에서 아래)
    "BBB....",
    "BBBBB..",
    "BBBBBBB",
    "BBDDDBB",
    "BDKKKDB",
    "BDKEKDB",
    "BBDKKD.",
    "DBBDD..",
    "DBBB...",
    "DBBB...",
    "DBBD...",
    "DBB....",
    "KBB....",
    "KBB....",
    "BBD....",
    "BD.....",
]


def scepter():
    """홀 — 세계수의 사슴. 눈이 타는 사슴 머리뼈에서 큰 뿔 둘이 갈라져 솟고, 그 사이에 씨앗이 떠 있다. 뿔에는 잎과 덩굴이 자랐다"""
    d = design("scepter", "세계수 홀")
    v = d.vox
    C.haft(v, LOOK, -11, 24, rings=(-11, 8, 14), wrap=(-8, 8))
    C.coil(v, 10, 21, 1.25, VINE, 4, 8, R=1.7, w0=0.8, w1=0.6)
    for sg in (1, -1):
        def m(*pts):
            return sg_pts(pts, sg)
        for pts, hws, t0 in ((m((33.0, 4.0), (36.6, 8.6), (42.6, 12.0), (49.0, 12.4), (55.4, 9.4)), [1.9, 1.8, 1.6, 1.3, 0.5], 1.375),
                             (m((37.0, 9.0), (36.0, 13.0), (38.6, 16.6)), [1.4, 1.1, 0.5], 1.0),
                             (m((42.0, 11.8), (44.0, 16.0), (48.6, 18.4)), [1.4, 1.1, 0.5], 1.0),
                             (m((48.0, 12.4), (51.6, 15.6), (56.0, 16.4)), [1.2, 0.9, 0.5], 0.875),
                             (m((45.0, 12.0), (48.4, 8.4), (51.0, 6.0)), [1.0, 0.8, 0.5], 0.75)):
            for (y, z), (g, u) in K.band(pts, hws).items():
                v.put(y, z, t0 * (1 - 0.55 * g), HORN, lv(0.12 + 0.8 * g + 0.12 * -u * sg, 0, 8))
        z = lambda q: q * sg - (1 if sg < 0 else 0)  # noqa: E731
        leaf(v, 41, z(13), 105 * sg, 6, 4)
        leaf(v, 47, z(11), -60 * sg, 5, 3.6)
        leaf(v, 34, z(8), 130 * sg, 6, 4)
        hang(v, 35, z(12), 8, ph=0.5 if sg > 0 else 2.0)
    t_of = {"B": 2.0, "D": 1.75, "K": 1.25, "E": 1.375}
    for r, line in enumerate(SKULL):
        for c, ch in enumerate(line):
            if ch == ".":
                continue
            for z in (c, -1 - c):
                t = t_of[ch] - 0.1 * c
                if ch == "K":
                    v.put(35 - r, z, t, HOLE)
                elif ch == "E":
                    v.put(35 - r, z, t, NUT, 2)
                else:
                    v.put(35 - r, z, t, HORN, (6 if ch == "B" else 3) - (1 if c > 4 else 0) + (1 if r < 3 else 0))
    seed(d, 43.5, 0, 4.4, 2.25, frame=False)
    K.gem(d, 51.0, 0, 1.5, 0.75, SEED, name="shard")
    leaf(v, 36, -1, -35, 6, 4, 1.0)
    leaf(v, 36, 1, 35, 6, 4, 1.0)
    v.stamp(-12, -1, ["BB", "BB", "NN", "NN"], {"B": (BARK, 0.875), "N": (NUT, 0.625)})
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (110, 178, 70)
NOTES = {"sword": "세계수의 잎날", "dagger": "가시", "axe": "나이테", "lance": "뿌리가 꼰 잎창", "scythe": "휜 가지와 덩굴", "hammer": "그루터기", "shield": "세계수 문장",
         "bow": "잎 돋은 산 가지", "wand": "작은 세계수", "scepter": "세계수의 사슴"}
icon = C.icon_maker(np.concatenate([_hx("#140b05", "#2c1b0d", "#4e3319", "#7a5631"), _steps(8, "#0c3a19", "#176027", "#2a8a31", "#52b53b", "#96dc52", "#d8f68c"), _hx("#effcc4"),
                                    _hx("#cc8410", "#f7b92c", "#ffe07a"), _hx("#8c6234", "#dcb47c"), _hx("#7d6743", "#dcc998", "#fffdf2"), _hx("#050302")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
