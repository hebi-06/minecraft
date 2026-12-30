#!/usr/bin/env python3
"""대나무 무기 (일반 · 20렙) — 컨셉 무기 새 디자인 19번 (2026-12-30).

디자인 — 「번개 나라의 대숲」: 푸른 대를 비스듬히 베어 그대로 무기로. 마디마다 밝은 테가 지고, 잘린 자리에는 크림빛 속살이 보이며, 붉은 끈으로 묶고 댓잎을 남겨 두었다.
  · 마디 진 대 · 비스듬히 벤 크림빛 단면 · 붉은 끈 · 댓잎. 빛나는 것은 완드의 등롱 하나
방식 · 규칙은 weapon_c_abyss.py 와 같음 (일반이라 면을 더 적게).

  python3 tools/weapon_c_bamboo.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, _hx, _steps, design, grad, lv, metal, sg_pts, zs  # noqa: E402

CANE = grad("bcane", 12, "#17500e", "#2f8418", "#58bc28", "#92e44a", "#d6f994", emit=2)
RIM = grad("bbrim", 7, "#c4f47c", "#e6ffb4", "#fbffe6", emit=6, edge=False)
PITH = grad("bpith", 6, "#d8b45c", "#f6e09a", "#fff8d8", emit=3)
LEAF = grad("bleaf", 8, "#0c5a2c", "#18904a", "#44cc78", "#aaf8bc", emit=2)
DARK = metal("bdark", "#0a1c08", "#163a12", "#28601e", "#44882e", "#72b850")
RED = metal("bred", "#5c0a12", "#8c141c", "#c02428", "#e84440", "#ff8070")
CORD = grad("bbcord", 10, "#8c141c", "#d02c2c", "#ff6858", emit=1)
LAMP = grad("blamp", 8, "#ff7c1c", "#ffac34", "#ffdc74", "#fff6c4", emit=14, edge=False)
LOOK = C.Look(RED, CANE, RIM, LAMP, DARK, CORD, 6, n_plate=12)


def shade(u):
    """둥근 대의 명암 (u = -1 앞 ~ 1 뒤)"""
    return 2 if -0.7 < u < -0.2 else 0 if u <= 0.3 else -2


def cane(v, y0, y1, zc, w, slope=0.0, seg=11, x=None, phase=0, t0=0.0, lo=4, hi=8):
    """선 대 한 마디 줄: 가운데 zc · 반폭 w. slope > 0 이면 위를 비스듬히 베어 뒤 (+z) 로 갈수록 낮음 (< 0 이면 앞으로), 벤 자리는 크림빛"""
    for z in range(zc - w, zc + w):
        u = (z + 0.5 - zc) / w
        xx = (x or w) * (1.0 if abs(u) < 0.6 else 0.75) + t0
        top = y1 - (slope * (z - (zc - w)) if slope > 0 else -slope * (zc + w - 1 - z))
        for y in range(y0, int(round(top))):
            k = (y - y0 + phase) % seg
            q = (y - y0) / float(max(1, y1 - y0))
            if slope and y >= top - 2.2:
                v.put(y, z, xx, PITH, 4 if y >= top - 1.2 else 2)
            elif k == 0 and y > y0:
                v.put(y, z, xx + 0.375, CANE, 11)
            elif k == seg - 1:
                v.put(y, z, xx, CANE, 1)
            else:
                v.put(y, z, xx, CANE, max(0, min(11, lv(q, lo, hi) + shade(u))))


def lash(v, y, z0, z1, t, h=3):
    """붉은 끈"""
    for i in range(h):
        v.rect(y + i, y + i + 1, z0, z1, t, CORD, 7 if i % 2 == 0 else 3)


def leaf(v, y, z, ang, n, w=2.2, t=0.5, bend=14, lo=2, hi=7):
    """댓잎: 끝이 뾰족하고 살짝 휜 잎"""
    r, r2 = math.radians(ang), math.radians(ang + bend)
    m = (y + math.cos(r) * n * 0.5, z + math.sin(r) * n * 0.5)
    pts = [(y, z), m, (m[0] + math.cos(r2) * n * 0.5, m[1] + math.sin(r2) * n * 0.5)]
    for (yy, zz), (g, u) in K.band(pts, [0.7, w, 0.5]).items():
        if not v.has(yy, zz):
            v.put(yy, zz, t, LEAF, max(0, min(7, lv(g, lo, hi) + (1 if u > 0.15 else -1 if u < -0.35 else 0))))


def sword():
    """검 — 굵은 대를 길게 비스듬히 벤 칼"""
    d = design("sword", "대나무 검")
    v = d.vox
    for z in range(-8, 8):  # 날: 앞이 높고 뒤로 비스듬히 낮아짐
        u = (z + 0.5) / 8.0
        top = 65 - 2.5 * (z + 8) if z >= -6 else 60 + 2.5 * (z + 8)
        for y in range(9, int(round(top))):
            k = (y - 9) % 13
            if z == -8:
                v.put(y, z, 0.375, RIM, lv((y - 9) / 52.0, 1, 6))
            elif z >= -6 and y >= top - 5.0:
                v.put(y, z, 1.0, PITH, 5 if y >= top - 2.5 else 2)
            elif k == 0 and y > 9:
                v.put(y, z, 1.625, CANE, 11)
            elif k == 12:
                v.put(y, z, 1.25, CANE, 1)
            else:
                v.put(y, z, 1.25 if abs(u) < 0.7 else 1.0, CANE, max(0, min(11, lv((y - 9) / 50.0, 4, 9) + shade(u))))
    lash(v, 9, -8, 8, 1.625, 4)
    for sg in (1, -1):
        for a, n in ((58, 15), (88, 14), (118, 11)):
            leaf(v, 6, 2 * sg, a * sg, n, 2.4, 0.5, 14 * sg)
    v.rect(3, 9, -4, 4, 1.5, RED)
    C.hilt(v, LOOK)
    return d


def dagger():
    """단검 — 죽순. 겹겹이 싸인 껍질째 간 발톱"""
    d = design("dagger", "대나무 단검")
    v = d.vox
    cells = K.band([(5.0, 0.0), (10.0, 1.2), (15.0, 0.0), (19.0, -3.6), (21.8, -8.4), (22.2, -14.0)], [3.4, 4.0, 3.5, 2.6, 1.5, 0.4])
    dist = K.edge_dist(set(cells))
    for (y, z), (g, u) in sorted(cells.items()):
        s = (g * 5.0 + 0.35 * abs(u)) % 1.0
        if dist[(y, z)] == 0 and (u > 0 or g > 0.8):
            v.put(y, z, 0.25, RIM, lv(g, 1, 6))
        else:
            v.put(y, z, 0.875, CANE, max(0, min(11, lv(g, 2, 8) + (3 if s > 0.82 else -2 if s < 0.2 else 0) + (1 if u > 0 else 0))))
    leaf(v, 6, 3, 50, 10, 2.0)
    leaf(v, 5, 3, 96, 9, 1.9)
    lash(v, 5, -4, 4, 1.125, 3)
    v.rect(2, 5, -3, 3, 1.0, RED)
    K.grip(v, -3, 2, DARK, CORD, RED, 0.625, 3, 6)
    v.rect(-6, -3, -2, 2, 0.875, RED)
    return d


def axe():
    """도끼 — 대살 부채. 쪼갠 대 일곱 쪽을 부챗살처럼 벌려 묶었다"""
    d = design("axe", "대나무 도끼")
    v = d.vox
    C.pole(v, LOOK, "axe")
    cy, cz = 23.5, 1.0
    for y in range(-8, 55):
        for z in range(-31, -2):
            dy, dz = y + 0.5 - cy, z + 0.5 - cz
            r, a = math.hypot(dy, dz), math.degrees(math.atan2(dy, -dz))
            if abs(a) > 56 or r < 4:
                continue
            i = int(math.floor((a + 56) / 16.0))
            off = (a + 56) - 16.0 * i - 8.0
            half = off * math.pi / 180 * r
            if abs(half) > 3.7 or r > 29.6 - 0.5 * abs(i - 3) - 0.36 * (half + 3.7):  # 끝은 비스듬히 벰
                continue
            gap = abs(half) > min(3.7, 8 * math.pi / 180 * r) - 0.7
            end = 29.6 - 0.5 * abs(i - 3) - 0.36 * (half + 3.7) - r
            if end < 1.2:
                v.put(y, z, 0.375, RIM, 3 + i // 3)
            elif end < 3.0:
                v.put(y, z, 0.875, PITH, 3)
            elif 13.0 < r < 14.2 or 21.0 < r < 22.2:
                v.put(y, z, 0.875, CANE, 11)
            else:
                v.put(y, z, 0.875, CANE, 0 if gap else max(1, min(11, lv(r / 30.0, 3, 9) + (1 if i % 2 else 0) + (1 if half > 0 else -1))))
    for y, z in [(y, z) for y in range(5, 43) for z in range(-14, -2) if v.has(y, z)]:  # 부채를 꿴 붉은 끈
        r = math.hypot(y + 0.5 - cy, z + 0.5 - cz)
        if 8.0 < r < 10.4:
            v.put(y, z, 1.25, CORD, 6 if r < 9.2 else 3)
    for a in (52, 88, 126):
        leaf(v, 23, 3, a, 16, 2.8, 0.625)
    v.rect(16, 31, -4, 4, 1.75, RED)
    lash(v, 17, -4, 4, 2.0)
    lash(v, 27, -4, 4, 2.0)
    return d


def lance():
    """창 — 죽창 셋. 길이가 다른 대 셋을 비스듬히 베어 한데 묶었다"""
    d = design("lance", "대나무 창")
    v = d.vox
    C.pole(v, LOOK, "lance")
    cane(v, 26, 54, 5, 3, slope=3.4, seg=10, x=1.75)
    cane(v, 26, 50, -5, 3, slope=-3.4, seg=10, x=1.75, phase=4)
    cane(v, 24, 67, 0, 3, slope=3.6, seg=12, x=2.5)
    lash(v, 26, -8, 8, 2.875, 4)
    lash(v, 36, -8, 8, 2.875, 3)
    for sg in (1, -1):
        leaf(v, 22, 2 * sg, 60 * sg, 16, 2.6, 0.625, 20 * sg)
        leaf(v, 20, 2 * sg, 110 * sg, 13, 2.4, 0.625, 20 * sg)
    v.rect(18, 24, -3, 3, 1.875, RED)
    return d


def scythe():
    """낫 — 커다란 댓잎 하나가 날"""
    d = design("scythe", "대나무 낫")
    v = d.vox
    C.pole(v, LOOK, "scythe")
    for y in (-14, 14, 26):
        v.rect(y, y + 1, -2, 2, 1.25, CANE, 11)
    cells = K.band([(38.0, 0.0), (41.4, -10.6), (39.0, -21.0), (31.6, -29.8), (21.0, -35.6), (9.0, -38.0)], [3.0, 6.2, 6.6, 5.4, 3.4, 0.5])
    dist = K.edge_dist(set(cells))
    for (y, z), (g, u) in sorted(cells.items()):
        if dist[(y, z)] == 0 and (u > 0 or g > 0.8):
            v.put(y, z, 0.25, RIM, lv(g, 1, 6))
        elif abs(u) < 0.14 and g < 0.86:
            v.put(y, z, 1.125, CANE, 10)
        else:
            vein = (g * 26 + 2.4 * abs(u)) % 3.0 < 0.7
            v.put(y, z, 0.875, LEAF, max(0, min(7, lv(g, 1, 6) + (1 if u > 0 else -1) - (1 if vein else 0))))
    cane(v, 28, 52, 0, 3, slope=3.0, seg=9, x=2.5)
    lash(v, 34, -4, 4, 2.875, 4)
    for a, n in ((30, 15), (66, 15), (100, 12)):
        leaf(v, 40, 3, a, n, 2.6, 0.625)
    return d


def hammer():
    """망치 — 굵은 왕대 토막. 양 끝에 크림빛 속살과 빈 속이 보인다"""
    d = design("hammer", "대나무 망치")
    v = d.vox
    C.pole(v, LOOK, "hammer")
    for sg in (1, -1):
        for zc in range(0, 15):
            node = zc in (6, 7)
            for y in range(10, 28):
                k = min(y - 10, 27 - y)
                x = (3.0, 4.5, 5.5, 5.5)[min(3, k)] + (0.5 if node else 0)
                u = (18.5 - y) / 9.0
                if zc == 14:
                    v.put(y, zs(zc, sg), x - 0.25, PITH, 4 if k else 2)
                else:
                    v.put(y, zs(zc, sg), x, CANE, 11 if node else 1 if zc == 5 or zc == 8 else max(0, min(11, 6 + shade(u) - (1 if zc > 11 else 0))))
        for y in range(14, 24):  # 빈 속
            v.erase(y, zs(14, sg))
            v.put(y, zs(13, sg), 4.75, PITH, 2)
        for y in range(15, 23):
            v.put(y, zs(13, sg), 0, DARK, 0, x0=-3.0, x1=3.0)
    for z in (-4, 2):
        C.block(v, 10, 28, z, z + 2, 6.0, CORD, lambda y, zz: 7 if (y + zz) % 3 else 3, cut=2.0)
    for a in (-28, 6, 36):
        leaf(v, 28, 0, a, 13, 2.5, 0.625, 18 if a > 0 else -18)
    v.rect(7, 11, -2, 2, 1.75, RED)
    v.rect(27, 30, -2, 2, 1.75, RED)
    return d


def shield():
    """방패 — 대발. 비스듬히 벤 대 일곱 줄기를 붉은 끈으로 엮었다"""
    d = design("shield", "대나무 방패")
    v = d.vox
    tops, lows = (12, 17, 21, 24, 20, 18, 13), (-10, -13, -17, -15, -19, -13, -11)
    for i in range(7):
        z0 = -14 + 4 * i
        for z in range(z0, z0 + 4):
            j = z - z0
            top = tops[i] - (3 * j if i % 2 == 0 else 3 * (3 - j)) // 2
            low = lows[i] + (j if i % 2 else 3 - j)
            for y in range(low, top + 1):
                k = (y + 40 + 5 * i) % 13
                if y >= top - 1:
                    m, a, x = PITH, 4 if y == top else 2, 2.25
                elif k == 0:
                    m, a, x = CANE, 11, 2.75
                else:
                    m, a, x = CANE, 1 if k == 12 else max(0, min(11, lv((y + 18) / 40.0, 4, 8) + (2 if j == 1 else 0 if j in (0, 2) else -3))), 2.0 if j in (0, 3) else 2.5
                v.put(y, z, 0, m, a, x0=1.0, x1=x)
    for y in (9, 0, -9):
        for i in range(3):
            v.rect(y + i, y + i + 1, -14, 14, 0, CORD, 7 if i % 2 == 0 else 3, x0=1.0, x1=3.0)
    for z in (-8, 4):  # 매듭
        v.rect(-1, 4, z, z + 4, 0, RED, x0=1.0, x1=3.5)
    C.hold(v, DARK, RED)
    return C.L.lift(d)


def bow():
    """활 — 마디 진 대활. 양 끝에 댓잎"""
    d = design("bow", "대나무 활")
    v = d.vox
    for sg in (1, -1):
        p, cells = C.limb(sg, hws=(2.8, 3.2, 3.0, 2.5, 1.9, 0.9))
        dist = K.edge_dist(set(cells))
        for (y, z), (g, u) in sorted(cells.items()):
            w = u * sg
            k = (g * 4.2 + 0.1) % 1.0
            if k < 0.09 and g > 0.1:
                v.put(y, z, 1.25, CANE, 11)
            elif dist[(y, z)] == 0 and w > 0:
                v.put(y, z, 0.5, RIM, lv(g, 0, 4))
            else:
                v.put(y, z, 0.875, CANE, 1 if k > 0.92 else max(0, min(11, lv(g, 4, 8) + (2 if 0 < w < 0.6 else -2 if w < -0.4 else 0))))
        for g, a, n in ((0.42, 46, 12), (0.62, 40, 11), (0.8, 30, 9)):
            y, z, b = C.along(p, g, side=2.0 * sg)
            leaf(v, y, z, b - a * sg, n, 2.2, 0.5, -10 * sg)
    C.string(d, "#ff8070", "#ffe0c8")
    v.rect(-5, 5, -7, -1, 1.25, RED)
    v.rect(-3, 3, -6, -1, 1.375, DARK)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -6, -1, 1.5, CORD, 6)
    return d


def wand():
    """완드 — 대나무 등롱. 휜 대 끝에 따뜻한 등이 매달려 있다"""
    d = design("wand", "대나무 완드")
    v = d.vox
    C.pole(v, LOOK, "wand")
    pts = [(22.0, 0.0), (36.0, 1.6), (48.0, 1.0), (56.0, -3.4), (59.0, -10.4), (57.0, -16.0)]
    for (y, z), (g, u) in sorted(K.band(pts, [2.6, 2.4, 2.2, 1.9, 1.6, 0.8]).items()):
        k = (g * 5.4) % 1.0
        v.put(y, z, 1.375 if k < 0.1 else 1.125, CANE, 11 if k < 0.1 else 1 if k > 0.92 else max(0, min(11, lv(g, 4, 9) + (1 if u > 0 else -2))))
    v.rect(52, 57, -13, -12, 0.25, CORD, 5)
    for y0, y1, r, m, a in ((50, 52, 3, RED, 0), (48, 50, 5, LAMP, 4), (38, 48, 6, LAMP, 6), (36, 38, 5, LAMP, 3), (34, 36, 3, RED, 0)):  # 등
        n = r
        for z in range(-n, n):
            for y in range(y0, y1):
                xx = float(r) if abs(z + 0.5) < r - 1.5 else r - 1.5
                rib = m is LAMP and (y - 36) % 4 == 3
                v.put(y, z - 12, xx, m, max(0, a - (3 if rib else 0) - (1 if abs(z + 0.5) > r - 1.5 else 0)))
    for z in (-14, -12, -11):
        v.rect(29 + abs(z + 12), 34, z, z + 1, 0.375, CORD, 6)
    leaf(v, 47, 2, 40, 15, 2.6, 0.625)
    leaf(v, 40, 2, 70, 15, 2.6, 0.625)
    leaf(v, 34, 2, 104, 12, 2.4, 0.625)
    lash(v, 21, -3, 3, 1.75, 4)
    return d


def scepter():
    """홀 — 대피리. 길이가 다른 대롱 일곱을 나란히 묶었다"""
    d = design("scepter", "대나무 홀")
    v = d.vox
    C.pole(v, LOOK, "scepter")
    for i, h in enumerate((44, 50, 56, 62, 58, 52, 46)):
        cane(v, 27, h, -9 + 3 * i, 1, slope=1.0 if i % 2 else -1.0, seg=14, x=1.0, phase=3 * i, t0=2.0 if i % 2 else 1.25)
    for z in range(-10, 11):  # 대롱 사이를 메움
        for y in range(28, 42):
            if not v.has(y, z):
                v.put(y, z, 1.75, DARK)
    v.rect(25, 30, -9, 10, 3.0, RED)
    v.rect(23, 25, -5, 5, 2.5, RED)
    lash(v, 32, -11, 11, 3.5, 4)
    lash(v, 40, -11, 11, 3.5, 3)
    for sg in (1, -1):
        leaf(v, 34, 10 * sg, 52 * sg, 13, 2.4, 0.625, 16 * sg)
        leaf(v, 32, 10 * sg, 100 * sg, 11, 2.2, 0.625, 16 * sg)
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (140, 220, 90)
NOTES = {"sword": "비스듬히 벤 대칼", "dagger": "죽순", "axe": "대살 부채", "lance": "죽창 셋", "scythe": "댓잎 낫", "hammer": "왕대 토막", "shield": "대발 방패",
         "bow": "마디 대활", "wand": "대나무 등롱", "scepter": "대피리"}
icon = C.icon_maker(np.concatenate([_hx("#0a1c08", "#163a12"), _steps(8, "#17500e", "#2f8418", "#58bc28", "#92e44a", "#e6ffb4"), _hx("#8c141c", "#d02c2c", "#ff6858"), _hx("#f6e09a", "#fff8d8"), _hx("#ffac34", "#ffdc74")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
