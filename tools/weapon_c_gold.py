#!/usr/bin/env python3
"""황금 무기 (고귀 · 0 ~ 20렙) — 컨셉 무기 새 디자인 5번 (2026-12-30).

디자인 — 「왕실의 황금 무기」: 한마당 왕실 보물고의 무기. 두꺼운 황금 판에 흑요석을 박고 에메랄드로 눈을 넣었다.
  · 넓은 황금 판 (짙은 금 → 밝은 금 테) · 금줄 무늬를 새긴 흑요석 · 에메랄드 하나씩 · 왕관 · 사자 · 독수리 · 깃발
  종류마다: 검 = 왕관에서 솟은 왕의 검 · 단검 = 왕관 발톱 · 도끼 = 사자 도끼 · 창 = 왕실 깃창 · 낫 = 왕관 초승달 · 망치 = 금괴 · 방패 = 황금 사자 · 활 = 독수리 날개 ·
  완드 = 왕관 위의 에메랄드 · 홀 = 왕의 보주.
방식 · 규칙은 weapon_c_abyss.py 와 같음. (엑스칼리버 = 흰 날 · 무기고의 문 = 금과 빨강이라, 여기는 흑요석 · 에메랄드로 갈라 둠)

  python3 tools/weapon_c_gold.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, L, _hx, _steps, design, flow, grad, lv, metal, sg_pts  # noqa: E402

GOLD = grad("gold", 14, "#6e2c02", "#a24c02", "#d67604", "#fa9c0a", "#ffbc1c", "#ffd63a", "#ffe960", emit=5)
RIM = grad("goldrim", 7, "#ffc824", "#ffdc48", "#ffec78", "#fff6a8", emit=13, edge=False)
DARKG = metal("goldd", "#321202", "#6a2e02", "#a85404", "#e0860c", "#ffb826")
ONYX = metal("onyx", "#08070d", "#14131f", "#252437", "#403e5c", "#6a6790")
LINE = grad("goldline", 6, "#d88006", "#ffae16", "#ffd03a", "#ffe878", emit=9, edge=False)
GEM = K.gem_mat("#04522e", "#0b9a52", "#2fe088", "#9cfac6", "#ffffff")
EMER = grad("emer", 12, "#034a2a", "#087a42", "#14ac60", "#34dc88", "#7cf4b4", "#d0ffe4", emit=13, edge=False)
GLOW = flow("emerald", "#0b9a52", "#2fe088", "#9cfac6", "#eafff2", lam=16, noise=0.1)
VELVET = grad("velvet", 10, "#06291c", "#0b4630", "#136a48", "#229468", "#4cc492", edge=True)
WIRE = grad("wire", 6, "#a85404", "#f09a0c", "#ffcc30", emit=3)
IVORY = grad("givory", 6, "#a89468", "#dccca0", "#fff6d8", "#fffdf2", emit=4)
LOOK = C.Look(DARKG, GOLD, RIM, GLOW, VELVET, WIRE, 5, n_plate=14)


# ------------------------------------------------------------ 모양


def put(v, y, z, t, mat, aux, base=None):
    if base is None:
        v.put(y, z, t, mat, aux)
    else:
        v.put(y, z, 0, mat, aux, x0=base[0], x1=base[1] + t)


def plate(v, cells, t=1.0, frame=3, inlay=True, g=None, lo=4, hi=12, edge=None, base=None, inset=0.25, line=True):
    """금테를 두른 판: 가장자리 = 밝은 날 (또는 금), frame 칸까지 황금, 그 안은 흑요석 (경계에 금줄 한 칸)"""
    S = set(cells)
    dist = K.edge_dist(S)
    ys = [c[0] for c in S]
    y0, y1 = min(ys), max(ys)
    for (y, z), k in sorted(dist.items()):
        q = g(y, z) if g else (y - y0) / max(1.0, float(y1 - y0))
        if k == 0 and (edge is None or edge(y, z)):
            put(v, y, z, 0.25, RIM, lv(q, 1, 6), base)
        elif k < frame or not inlay:
            put(v, y, z, t - (0.25 if k <= 1 else 0.0), GOLD, max(0, min(13, lv(q, lo, hi) + (2 if k == 1 else 0))), base)
        elif k == frame and line:
            put(v, y, z, t - 0.125, GOLD, lv(q, 1, 4), base)
        else:
            put(v, y, z, t - inset, ONYX, 0, base)
    return dist


def fili(v, y0, y1, zc=0, w=2, period=9, only=None):
    """흑요석 위의 금줄 무늬: 마름모가 이어지는 띠 (w = 마름모 반폭)"""
    for y in range(y0, y1):
        p = (y - y0) % period
        q = p if p <= w else 2 * w - p if p <= 2 * w else None
        spots = [zc - 1 - q, zc + q] if q is not None else [zc - 1, zc] if p == 2 * w + (period - 2 * w) // 2 else []
        for z in spots:
            if v.has(y, z) and (only is None or only(y, z)):
                v.paint(y, z, LINE, lv((y - y0) / max(1.0, float(y1 - y0)), 1, 5))


LILY = [  # 백합 꽃 (왕실 문장) 오른쪽 반
    "R......",
    "R......",
    "G#.....",
    "G#.....",
    "G##.##.",
    "G##R##R",
    "G##.#.#",
    "G##.#..",
    "G#.##..",
    "G#.#...",
    "GR##...",
    "DDDDD..",
    "G##....",
    "G.##...",
    "G..##..",
]


def lily(v, y_top, cz, t=1.0, art=None):
    """백합 문장 (끝 쪽으로 섬)"""
    art = art or LILY
    for r, line in enumerate(art):
        g = 1 - r / float(len(art))
        for c, ch in enumerate(line):
            if ch == ".":
                continue
            m, a, tt = {"R": (RIM, 5, t - 0.25), "G": (GOLD, lv(g, 7, 13), t + 0.25), "#": (GOLD, lv(g, 4, 11), t), "D": (DARKG, 0, t + 0.375)}[ch]
            for z in (cz + c, cz - 1 - c):
                v.put(y_top - r, z, tt, m, a)


def prong(d, y, z, ang, n, w, t=0.875, ball=1.4):
    """왕관 갈래 하나: 넓은 밑동에서 뾰족하게, 끝에 에메랄드"""
    v = d.vox
    a = math.radians(ang)
    u, m = (math.cos(a), math.sin(a)), (-math.sin(a), math.cos(a))

    def P(s, q):
        return (y + u[0] * s + m[0] * q, z + u[1] * s + m[1] * q)

    S = C.poly_cells([P(0, -w / 2.0), P(n * 0.5, -w * 0.2), P(n, 0), P(n * 0.5, w * 0.2), P(0, w / 2.0)])
    lit = m[0] - m[1] >= 0
    for (yy, zz), k in K.edge_dist(S).items():
        s = ((yy + 0.5 - y) * u[0] + (zz + 0.5 - z) * u[1]) / n
        q = (yy + 0.5 - y) * m[0] + (zz + 0.5 - z) * m[1]
        v.put(yy, zz, t if s < 0.45 else t - 0.375, GOLD, max(0, min(13, lv(s, 5, 12) + (1 if (q >= 0) == lit else -3))))
    if ball:
        K.gem(d, P(n + 0.6, 0)[0], P(n + 0.6, 0)[1], ball, 0.75, GEM, name="gem")


def crystal(v, cy, cz, hy, hz, tip, xm, table=0.42):
    """위아래가 뾰족한 여섯모 에메랄드: 가운데 넓은 면 · 앞쪽 밝은 면 · 뒤쪽 어두운 면"""
    for y in range(int(cy - hy) - 1, int(cy + hy) + 1):
        dy = y + 0.5 - cy
        w = hz * min(1.0, (hy - abs(dy)) / float(tip))
        if w <= 0:
            continue
        for z in range(int(math.floor(cz - w)), int(math.ceil(cz + w))):
            q = (z + 0.5 - cz) / max(0.5, w)
            if abs(q) > 1.0:
                continue
            f = w / hz
            x = max(0.5, round(xm * f * min(1.0, (1.05 - abs(q)) / (1.0 - table)) * 2) / 2.0)
            a = 7 if abs(q) < table else 10 if q < 0 else 3
            a += (2 if dy > 0 else -2) if f < 0.98 else 0
            if abs(q) < table and abs(dy * 0.9 + (z + 0.5 - cz) - 2.0) < 0.95:
                a = 11
            v.put(y, z, x, EMER, max(0, min(11, a)))


def crown(d, y0, cz, half, h, prongs, t=1.5, gems=True, band=3, wide=2.2):
    """앞에서 본 왕관: 띠 band 줄 + 갈래 (가운데가 가장 높음), 갈래 끝마다 작은 에메랄드"""
    v = d.vox
    for y in range(y0, y0 + band):
        m, a = (RIM, 3) if y == y0 + band - 1 else (DARKG, 0) if y == y0 else (GOLD, 8)
        v.rect(y, y + 1, cz - half, cz + half, t + (0.25 if y != y0 + 1 else 0), m, a)
    for i, zc in enumerate(prongs):
        n = int(round(h * (1.0 - 0.34 * abs(zc) / max(1.0, half))))
        for q in range(n):
            w = wide * (1 - q / float(n)) + 0.4
            for z in range(int(math.floor(cz + zc - w)), int(math.ceil(cz + zc + w))):
                if abs(z + 0.5 - cz - zc) <= w:
                    v.put(y0 + band + q, z, t - 0.25 * (q / n), RIM if q == n - 1 else GOLD, 6 if q == n - 1 else lv(q / n, 7, 13))
        if gems:
            K.gem(d, y0 + band + n + 0.8, cz + zc, 1.3, 0.75, GEM, name="gem")


def octo(v, y, h, R, mat, aux=0, inner=None):
    """누운 여덟모 판 (h 줄): 두께 쪽은 한 칸씩 끊어 면 수를 줄임. inner 가 있으면 고리"""
    n = int(math.ceil(R))
    for z in range(-n, n):
        w = abs(z + 0.5)
        x = min(R, R * 1.42 - w)
        if w >= R or x <= 0:
            continue
        x = max(1.0, round(x))
        xi = 0 if inner is None else max(0, round(min(inner, inner * 1.42 - w))) if w < inner else 0
        for yy in range(y, y + h):
            if xi:
                v.put(yy, z, 0, mat, aux, x0=xi, x1=x)
                v.put(yy, z, 0, mat, aux, x0=-x, x1=-xi)
            else:
                v.put(yy, z, x, mat, aux)


def crown3(v, y0, R, h, n=8, t=1.0, band=3, phase=0.0):
    """입체 왕관: 누운 띠 + 둘레의 갈래 n 개"""
    for i in range(band):
        octo(v, y0 + i, 1, R, RIM if i == band - 1 else DARKG if i == 0 else GOLD, 3 if i == band - 1 else 0 if i == 0 else 9, inner=R - 2)
    tips = []
    for i in range(n):
        a = 2 * math.pi * (i + phase) / n
        cx, cz = round((R - 0.5) * math.cos(a) * 2) / 2.0, (R - 0.5) * math.sin(a)
        k = h if i % 2 == 0 else int(h * 0.62)
        for q in range(k):
            w = 1.6 * (1 - q / float(k)) + 0.5
            for z in range(int(math.floor(cz - w)), int(math.ceil(cz + w))):
                if abs(z + 0.5 - cz) <= w:
                    v.put(y0 + band + q, z, 0, RIM if q == k - 1 else GOLD, 6 if q == k - 1 else lv(q / k, 6, 13), x0=cx - (t if q < k * 0.6 else t * 0.6), x1=cx + (t if q < k * 0.6 else t * 0.6))
        tips.append((y0 + band + k, cx, cz))
    return tips


FACE = [  # 사자 얼굴 오른쪽 반 (가운데에서 바깥으로)
    "fFF......",
    "fFFF.ee..",
    "fFFFeKKe.",
    "fFFFFeKe.",
    "fFFFFFFF.",
    "fFFFFFDDF",
    "fFFFDDDFF",
    "fFDDDGGFF",
    "fDDGGGFF.",
    "fDFFGFFF.",
    "fDFFFFFF.",
    "fDDFFFF..",
    "KKKFLLF..",
    "KKKLLLF..",
    "DKLLLL...",
    "FKKLLK...",
    "FFWKKW...",
    "FFW..W...",
    "FFFF.....",
    ".FF......",
]


def lion(v, y_top, cz, t=1.5, base=None, rows=None):
    """사자 얼굴 (금 · 에메랄드 눈 · 흑요석 코)"""
    n = len(FACE)
    for r, line in enumerate(FACE):
        for c, ch in enumerate(line):
            if ch == "." or (rows and r not in rows):
                continue
            g = 1.0 - r / float(n)
            lift = {"f": 0.5, "K": 0.5 if 12 <= r <= 14 and c < 3 else 0.0, "L": 0.5, "W": 0.375, "D": 0.0, "G": 0.0, "e": 0.0}.get(ch, 0.25)
            mat, a = {"f": (GOLD, lv(g, 8, 13)), "F": (GOLD, lv(g, 6, 11)), "D": (GOLD, lv(g, 1, 3)), "L": (GOLD, 12), "K": (ONYX, 0), "G": (GLOW, 1), "W": (IVORY, 4), "e": (GOLD, 9)}[ch]
            for z in (cz + c, cz - 1 - c):
                put(v, y_top - r, z, t + lift, mat, a, base)


def mane(v, cy, cz, arms, R, r, t=1.0, base=None, ry=1.0):
    """갈기: 뾰족한 갈래들 — 갈래마다 한쪽 면은 밝고 한쪽은 어두움"""
    pts = []
    for i in range(arms * 2):
        a = math.pi * i / arms
        q = R if i % 2 == 0 else r
        pts.append((cy + q * ry * math.cos(a), cz + q * math.sin(a)))
    S = C.poly_cells(pts)
    for (y, z), k in sorted(K.edge_dist(S).items()):
        dy, dz = (y + 0.5 - cy) / ry, z + 0.5 - cz
        th, rr = math.atan2(dz, dy), math.hypot(dy, dz)
        q = (th * arms / math.pi + 1) % 2 - 1
        lit = q > 0 if dz < 0 else q < 0
        g = min(1.0, rr / R)
        if k == 0 and g > r / R * 0.98:
            put(v, y, z, 0.25, RIM, lv((dy / R + 1) / 2, 0, 5), base)
        else:
            put(v, y, z, t - (0.25 if k <= 1 else 0), GOLD, max(0, min(13, (lv(g, 5, 11) if lit else lv(g, 1, 6)))), base)
    return S


def butt(d, y, r=2.8):
    """자루 끝: 금 갓과 에메랄드"""
    v = d.vox
    v.rect(y - 2, y, -2, 2, 1.0, DARKG)
    L.fill(v, [(y - 1.4, 0), (y - 1.4 - r, r + 0.6), (y - 2.4 - 2 * r, 0), (y - 1.4 - r, -r - 0.6)], 1.0, GOLD, 9)
    K.gem(d, y - 1.9 - r, 0, r * 0.72, 1.5, GEM, name="gem")


# ------------------------------------------------------------ 종류


def sword():
    """검 — 왕의 검. 왕관 속에서 솟은 넓은 황금 날, 가운데 흑요석에는 금줄 무늬와 에메랄드"""
    d = design("sword", "황금 검")
    v = d.vox
    cells = C.poly_cells([(9, -6.0), (14, -7.0), (44, -7.4), (55, -5.0), (64, 0.0), (55, 5.0), (44, 7.4), (14, 7.0), (9, 6.0)])
    plate(v, cells, 0.875, frame=4, lo=4, hi=13)
    fili(v, 17, 53, 0, 2, 9)
    for y, r in ((28, 2.4), (41, 2.0)):
        K.gem(d, y, 0, r, 1.125, GEM, name="gem")
    crown(d, 5, 0, 10, 10, (0, 7.4, -7.4), t=1.5, wide=2.8)
    for sg in (1, -1):  # 왕관 띠에서 뻗은 코등이
        for (y, z), (g, u) in K.band(sg_pts([(6.4, 9.0), (6.0, 13.0), (3.0, 16.0), (-0.6, 16.0)], sg), [1.9, 1.7, 1.3, 0.6]).items():
            v.put(y, z, 1.25 - 0.6 * g, GOLD if g < 0.85 else RIM, lv(1 - g, 4, 10) if g < 0.85 else 5)
        K.gem(d, 6.5, 6.6 * sg, 1.5, 2.0, GEM, name="gem")
    K.gem(d, 6.5, 0, 3.0, 2.5, GEM, name="gem")
    C.grip(v, LOOK, -6, 5)
    butt(d, -6, 2.6)
    return d


def dagger():
    """단검 — 왕관 발톱. 작은 왕관에서 휘어 나온 황금 발톱, 등에는 흑요석"""
    d = design("dagger", "황금 단검")
    v = d.vox
    cells = K.band([(6.0, 0.0), (10.0, 1.0), (15.0, -0.2), (19.0, -3.8), (21.6, -8.6), (22.0, -13.6)], [2.8, 3.6, 3.4, 2.6, 1.5, 0.4])
    dist = K.edge_dist(set(cells))
    for (y, z), (g, u) in sorted(cells.items()):
        k = dist[(y, z)]
        if k == 0 and (u > 0 or g > 0.6):
            v.put(y, z, 0.25, RIM, lv(g, 1, 6))
        elif k >= 2 and g < 0.72 and u < 0.35:
            v.put(y, z, 0.75, ONYX)
        else:
            v.put(y, z, 0.875 - (0.25 if k == 0 else 0), GOLD, lv(g, 6, 13) - (2 if u < 0 else 0))
    for y, z in ((11, 1), (12, 0), (13, 1), (14, 0), (15, 0), (16, -1), (17, -2)):
        if v.has(y, z):
            v.paint(y, z, LINE, 4)
    crown(d, 3, 0, 5, 5, (0, 4.0, -4.0), t=1.125, band=2)
    K.gem(d, 4.0, 0, 2.2, 1.75, GEM, name="gem")
    K.grip(v, -3, 3, VELVET, WIRE, DARKG, 0.625, 3, 5)
    butt(d, -3, 1.7)
    return d


def axe():
    """도끼 — 사자 도끼. 도끼눈마다 황금 사자가 노려보고, 갈기 앞으로 큰 초승달 날이 펼쳐진다"""
    d = design("axe", "황금 도끼")
    v = d.vox
    C.haft(v, LOOK, -11, 40, rings=(-11, 7), wrap=(-7, 7))
    blade = C.poly_cells([(33, -6), (38, -12), (44, -14.4), (51, -11.6), (47.4, -19.4), (40, -25), (31, -28), (23.5, -28.6), (16, -28), (7, -25), (-0.4, -19.4), (-4, -11.6), (3, -14.4), (9, -12), (14, -6)])

    def q(y, z):
        return min(1.0, max(0.0, (-z - 6) / 20.0)) * 0.7 + 0.3 * (y + 4) / 55.0

    plate(v, blade, 1.0, frame=4, g=q, edge=lambda y, z: z < -17 or y > 44 or y < 3, lo=3, hi=13)
    for y, z in blade:  # 흑요석 위 금줄 (날과 나란한 띠)
        r = math.hypot((y + 0.5 - 23.5) / 1.06, z + 0.5 + 4)
        if 17.4 <= r < 18.4 and abs(y - 23) < 17:
            m = v.m[:, L.OY + y, L.OZ + z]
            if v.mats[m[m > 0][0]] is ONYX:
                v.paint(y, z, LINE, 3)
    for y, r in ((23.5, 1.9), (33.0, 1.4), (14.0, 1.4)):
        K.gem(d, y, -20.4 if y == 23.5 else -18.6, r, 1.25, GEM, name="gem")
    for a in ((30, 3, 48, 12, 7), (23.5, 5, 90, 13, 7), (17, 3, 132, 12, 7)):  # 뒤의 왕관 갈래
        prong(d, *a)
    mane(v, 23.5, -3, 12, 13.0, 9.6, 1.5)
    lion(v, 33, -3, 1.75)
    v.rect(38, 41, -2, 2, 1.25, DARKG)
    K.gem(d, 42.5, 0, 2.0, 1.25, GEM, name="gem")
    v.rect(9, 11, -2, 2, 1.5, GOLD, 9)
    butt(d, -11, 2.6)
    return d


def lance():
    """창 — 왕실 깃창. 황금 잎 모양 창끝 아래 왕관이 얹혔고, 자루에는 왕실의 초록 깃발이 늘어져 있다"""
    d = design("lance", "황금 창")
    v = d.vox
    C.haft(v, LOOK, -17, 30, rings=(-17, -8, 7, 21), wrap=(-7, 7))
    cells = C.poly_cells([(26, -3.0), (32, -6.0), (40, -7.4), (48, -5.4), (64, 0), (48, 5.4), (40, 7.4), (32, 6.0), (26, 3.0)])
    plate(v, cells, 1.0, frame=3, lo=4, hi=13)
    fili(v, 34, 52, 0, 1, 7)
    K.gem(d, 41, 0, 2.6, 1.5, GEM, name="gem")
    crown(d, 22, 0, 9, 11, (7.6, -7.6, 3.4, -3.4), t=1.75, wide=1.7)
    K.gem(d, 23.5, 0, 2.6, 2.5, GEM, name="gem")
    # 깃발 (날 쪽으로 늘어짐 — 두께 쪽으로 물결)
    flag = C.poly_cells([(20.6, -1), (20.6, -13), (22.0, -22.6), (14.4, -17.6), (7.0, -22.6), (8.4, -13), (8.4, -1)])
    dist = K.edge_dist(flag)
    for (y, z), k in dist.items():
        wave = round(1.6 * math.sin((-z - 1) * 0.36) * min(1.0, (-z) / 8.0) * 4) / 4.0
        shade = math.cos((-z - 1) * 0.36)
        if k == 0:
            v.put(y, z, 0.375, GOLD, 9 + (2 if shade > 0 else 0), x=wave)
        else:
            v.put(y, z, 0.25, VELVET, lv(0.5 + 0.42 * shade, 2, 8), x=wave)
    for y in range(8, 21):  # 깃발의 마름모 문장
        for z in range(-17, -3):
            r = abs(y + 0.5 - 14.5) + abs(z + 0.5 + 9.5)
            if 3.5 <= r < 4.6 or r < 1.2 or (6.0 <= r < 7.0 and (abs(y + 0.5 - 14.5) < 0.6 or abs(z + 0.5 + 9.5) < 0.6)):
                v.paint(y, z, LINE, 4)
    v.rect(20, 22, -3, 2, 1.125, DARKG)
    v.rect(8, 9, -3, 2, 1.125, DARKG)
    butt(d, -17, 2.8)
    return d


def scythe():
    """낫 — 왕관 초승달. 등을 따라 왕관 갈래가 줄지어 솟은 황금 초승달"""
    d = design("scythe", "황금 낫")
    v = d.vox
    C.haft(v, LOOK, -21, 42, rings=(-21, -9, 8, 20), wrap=(-8, 8))
    path = [(38.0, -2.0), (40.6, -10.6), (38.2, -20.4), (30.8, -29.0), (20.6, -35.0), (10.0, -37.6)]
    for a in ((42.4, -5.4, -6, 11, 7), (44.0, -12.6, -18, 8, 6), (41.6, -19.4, -34, 11, 7), (36.6, -26.4, -46, 7.4, 5.6), (30.4, -32.0, -58, 9, 6)):
        prong(d, *a)
    cells = K.band(path, [5.6, 6.0, 5.6, 4.4, 2.8, 0.5])
    dist = K.edge_dist(set(cells))
    for (y, z), (g, u) in sorted(cells.items()):
        k = dist[(y, z)]
        if k == 0 and (u > 0 or g > 0.7):
            v.put(y, z, 0.25, RIM, lv(g, 1, 6))
        elif k >= 3 and g < 0.74:
            v.put(y, z, 0.875, ONYX)
        else:
            v.put(y, z, 1.0 - (0.25 if k <= 1 and u > 0 else 0), GOLD, max(0, lv(g, 6, 13) - (3 if u < 0 else 0) - (3 if k == 2 and g < 0.76 else 0)))
    for i in range(9):  # 흑요석 위 점무늬
        g = 0.1 + 0.066 * i
        best = min(cells, key=lambda c: abs(cells[c][0] - g) * 40 + abs(cells[c][1]))
        if dist[best] >= 3:
            v.paint(best[0], best[1], LINE, 5)
    for a in ((38.5, 4, 90, 11, 8, 1.125), (42, 4, 52, 7.4, 5), (35, 4, 128, 7.4, 5)):
        prong(d, *a)
    v.rect(33, 44, -3, 3, 1.75, DARKG)
    for y in (33, 43):
        v.rect(y, y + 1, -4, 4, 2.0, GOLD, 9)
    prong(d, 44, 0, 0, 9, 7, 1.25)
    K.gem(d, 38.5, 0, 3.6, 2.75, GEM, name="gem")
    butt(d, -21, 2.8)
    return d


def hammer():
    """망치 — 금괴. 왕실 도장이 찍힌 커다란 금괴를 통째로 자루에 박고 왕관을 씌웠다"""
    d = design("hammer", "황금 망치")
    v = d.vox
    C.haft(v, LOOK, -13, 12, rings=(-6, 6), wrap=(-5, 5))
    for y in range(9, 26):
        g = (y - 9) / 16.0
        x = round((5.75 - 1.75 * g) * 4) / 4.0
        n = 14 - (1 if y > 21 else 0) - (1 if y in (9, 25) else 0)
        for z in range(-n, n):
            end = z in (-n, n - 1)
            a = lv(g, 4, 11)
            if y == 25 or end:
                v.put(y, z, x - 0.25, GOLD, min(13, a + 2))
            elif y == 9:
                v.put(y, z, x - 0.25, DARKG)
            else:
                v.put(y, z, x, GOLD, a)
    for sg in (1, -1):  # 타격면의 흑요석 (끝 면 안쪽)
        z = 13 if sg > 0 else -14
        for y in range(11, 21):
            w = 3.25 - 0.1 * (y - 11)
            v.put(y, z, w, ONYX)
        for i in range(-2, 3):
            v.put(16 + i, z, 0.5 + 0.75 * (2 - abs(i)), LINE, 4)
    for y in range(12, 23):  # 옆면의 도장 (흑요석 판 + 왕관)
        x = round((5.75 - 1.75 * (y - 9) / 16.0) * 4) / 4.0
        for z in range(-8, 8):
            if y in (12, 22) or z in (-8, 7):
                v.put(y, z, x + 0.25, GOLD, 12)
            else:
                v.put(y, z, x, ONYX)
    stampc = ["#...##...#", "##.####.##", "##########", "##########", "..........", "##########"]
    for r, line in enumerate(stampc):
        for c, s in enumerate(line):
            if s == "#":
                v.paint(20 - r, -5 + c, LINE, 5 - r // 2)
    K.gem(d, 17.4, 0, 1.6, 5.4, GEM, name="gem")
    tips = crown3(v, 26, 5.5, 6, 8, 1.0, 2)
    for y, x, z in tips[::2]:
        K.gem(d, y + 0.8, z, 1.1, 0.6, GEM, x=x, name="gem")
    v.rect(26, 28, -3, 3, 3.0, VELVET, 5)
    K.gem(d, 31.0, 0, 2.8, 2.0, GEM, name="gem")
    v.rect(6, 9, -2, 2, 1.75, DARKG)
    butt(d, -13, 2.6)
    return d


def shield():
    """방패 — 황금 사자. 갈기가 해처럼 뻗은 사자가 에메랄드 눈으로 노려본다. 머리에는 왕관"""
    d = design("shield", "황금 방패")
    v = d.vox
    B = (1.0, 1.5)
    for y, z in C.poly_cells([(17, 0), (14, 10), (4, 12.6), (-8, 9.6), (-17, 0), (-8, -9.6), (4, -12.6), (14, -10)]):
        v.put(y, z, 0, ONYX, 0, x0=1.0, x1=1.5)
    mane(v, 1.5, 0, 14, 15.6, 11.0, 0.5, base=B, ry=1.18)
    mane(v, 1.5, 0, 14, 11.6, 8.6, 0.875, base=B, ry=1.16)
    lion(v, 12, 0, 1.0, base=B)
    # 왕관
    for y in range(13, 16):
        v.rect(y, y + 1, -8, 8, 0, RIM if y == 15 else DARKG if y == 13 else GOLD, 3 if y == 15 else 9 if y == 14 else 0, x0=1.0, x1=3.0 if y != 14 else 2.75)
    for zc, n in ((0, 8), (3.9, 5), (-3.9, 5), (7.0, 7), (-7.0, 7)):
        for q in range(n):
            w = 1.5 * (1 - q / float(n)) + 0.4
            for z in range(int(math.floor(zc - w)), int(math.ceil(zc + w))):
                if abs(z + 0.5 - zc) <= w:
                    v.put(16 + q, z, 0, RIM if q == n - 1 else GOLD, 6 if q == n - 1 else lv(q / n, 7, 13), x0=1.0, x1=2.75 - 0.25 * (q > n // 2))
    K.gem(d, 14.6, 0, 2.2, 0.75, GEM, x=3.0, name="gem")
    for sg in (1, -1):
        K.gem(d, 14.6, 5.4 * sg, 1.3, 0.5, GEM, x=2.9, name="gem")
    v.rect(-3, 3, -1, 1, 0.0, VELVET, 4, x0=-0.5, x1=0.5)
    for y in (-4, 3):
        v.rect(y, y + 1, -1, 1, 0.0, DARKG, x0=-0.5, x1=1.0)
    return L.lift(d)


def bow():
    """활 — 독수리 날개. 황금 깃 넷이 겹친 날개 둘이 활이 되고, 가운데 독수리가 앞을 본다"""
    d = design("bow", "황금 활")
    v = d.vox
    for sg in (1, -1):
        def m(p):
            return (p[0] * sg, p[1])
        for i, (y, z, a, n, w) in enumerate(((5, -7.4, -66, 11, 4.4), (10, -9.2, -52, 13, 4.8), (15.5, -8.6, -36, 14, 4.8), (20.5, -5.4, -20, 13, 4.4))):  # 깃
            r = math.radians(a)
            u, q = (math.cos(r), math.sin(r)), (-math.sin(r), math.cos(r))

            def P(s, k):
                return m((y + u[0] * s + q[0] * k, z + u[1] * s + q[1] * k))
            cells = C.poly_cells([P(0, -w * 0.36), P(n * 0.55, -w * 0.5), P(n, -w * 0.1), P(n * 0.72, w * 0.5), P(0, w * 0.4)])
            dist = K.edge_dist(cells)
            b = m((y, z))
            for (yy, zz), k in dist.items():
                s = math.hypot(yy + 0.5 - b[0], zz + 0.5 - b[1]) / n
                if k == 0 and s > 0.4:
                    v.put(yy, zz, 0.25, RIM, lv(s, 1, 6))
                else:
                    v.put(yy, zz, 0.625 - 0.125 * (i % 2), GOLD, lv(s, 3, 12) - (0 if i % 2 else 2))
        cells = K.band([m(p) for p in ((3.0, -4.0), (9.0, -7.4), (16.0, -7.4), (22.0, -3.6), (27.0, 2.6), (31.0, 6.0))], [2.6, 2.9, 2.7, 2.2, 1.6, 0.5])
        dist = K.edge_dist(set(cells))
        for (y, z), (g, u) in sorted(cells.items()):
            k = dist[(y, z)]
            if k == 0:
                v.put(y, z, 0.875, GOLD, lv(g, 7, 13) - (0 if u * sg > 0 else 3))
            elif g < 0.8:
                v.put(y, z, 1.125, ONYX)
            else:
                v.put(y, z, 0.875, GOLD, 12)
        for i in range(5):
            g = 0.2 + 0.13 * i
            best = min(cells, key=lambda c: abs(cells[c][0] - g) * 40 + abs(cells[c][1]))
            v.paint(best[0], best[1], LINE, 5)
        K.gem(d, 31.4 * sg, 6.2, 1.5, 0.875, GEM, name="gem")
    d.box(-0.125, 0.125, -30.5, 30.5, 5.75, 6.05, K.line_mat("#e8a41e", "#ffd450", "#fff8d0"), 15, name="string", faces=("west", "east", "north", "south"))
    v.rect(-4, 4, -4, -1, 0.875, VELVET, 4)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -4, -1, 1.0, WIRE, 5)
    for y in (-5, 4):
        v.rect(y, y + 1, -8, -1, 1.375, GOLD, 9)
    head = ["..GGG...", ".GGGGGg.", "KGEEGGGG", "KKGGGGGG", "KKKGGGGG", ".K.DGGGD", "...DDDD."]  # 독수리 머리 (부리 = 앞)
    for r, line in enumerate(head):
        for c, ch in enumerate(line):
            if ch != ".":
                v.put(3 - r, -13 + c, {"K": 1.0, "E": 1.5}.get(ch, 1.625), {"K": ONYX, "E": GLOW}.get(ch, GOLD), {"G": 10 - r // 2, "g": 7, "D": 4, "E": 1, "K": 0}[ch])
    K.gem(d, 0, -4.6, 2.2, 2.0, GEM, name="gem")
    return d


def wand():
    """완드 — 왕관 위의 에메랄드. 활짝 핀 왕관 위에 커다란 에메랄드가 떠서 빛난다"""
    d = design("wand", "황금 완드")
    v = d.vox
    C.haft(v, LOOK, -13, 24, rings=(-13, -6, 5, 13), wrap=(-5, 5))
    for y, h, r in ((19, 2, 3), (21, 2, 4), (23, 1, 5), (24, 2, 6)):  # 받침 잔
        octo(v, y, h, r, DARKG if y in (19, 23) else GOLD, 0 if y in (19, 23) else 7 + (y - 20) // 2)
    tips = crown3(v, 26, 8.0, 10, 8, 1.125, 3)
    octo(v, 27, 1, 6, VELVET, 5)
    for i, (y, x, z) in enumerate(tips):
        K.gem(d, y + 1.0, z, 1.5 if i % 2 == 0 else 1.1, 0.75, GEM, x=x, name="gem")
    for i in range(4):  # 띠의 보석
        a = math.pi / 4 + math.pi / 2 * i
        d.box(8.4 * math.cos(a) - 0.9, 8.4 * math.cos(a) + 0.9, 26.9, 28.1, 8.4 * math.sin(a) - 0.9, 8.4 * math.sin(a) + 0.9, GEM, 15, name="gem", D=2.0)
    crystal(v, 45, 0, 12, 7, 6, 5.0)
    for y, z, x, r in ((61, 0, 0, 1.7), (52, 11, 0, 1.3), (54, -10.6, 0, 1.4)):
        K.gem(d, y, z, r, 0.75, GEM, x=x, name="gem")
    for sg in (1, -1):
        for (y, z), (g, u) in K.band(sg_pts([(22.0, 3.0), (19.0, 7.0), (21.0, 11.4), (27.0, 13.0), (33.0, 12.0)], sg), [1.8, 1.8, 1.7, 1.3, 0.5]).items():
            v.put(y, z, 1.0 - 0.5 * g, GOLD, lv(g, 4, 12))
        K.gem(d, 34, 12 * sg, 1.4, 0.75, GEM, name="gem")
    butt(d, -13, 2.6)
    return d


def scepter():
    """홀 — 왕의 보주. 황금 띠를 두른 흑요석 보주를 네 갈래가 받치고, 꼭대기에는 백합이 피었다"""
    d = design("scepter", "황금 홀")
    v = d.vox
    C.haft(v, LOOK, -11, 27, rings=(-11, 8, 15, 21), wrap=(-8, 8))
    cy, R = 40, 8.4
    for i in range(-9, 9):
        for j in range(-9, 9):
            a, b = abs(i + 0.5), abs(j + 0.5)
            r = max(a, b, (a + b) * 0.74)
            if r >= R:
                continue
            x = max(1.0, round(math.sqrt(max(0.0, R * R - r * r)) * 2) / 2.0)
            belt = i in (-1, 0)
            mer = j in (-1, 0) and i > 0
            if belt or mer:
                v.put(cy + i, j, x + 0.5, GOLD, 11 if i >= 0 else 7)
            else:
                v.put(cy + i, j, x, ONYX)
    for i, j in ((3, -4), (3, 3), (-4, -4), (-4, 3)):  # 네 칸마다 금 무늬 하나 (마름모)
        for a, b in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            v.paint(cy + i + a, j + b, LINE, 4 if (a, b) == (0, 0) else 2)
    K.ring_yz(v, cy, 0, R + 1.6, R - 0.4, lambda th, q, y, z: (GOLD, 1.25, lv(0.5 + 0.5 * math.cos(th), 4, 12)) if abs(th) > 0.35 and abs(z + 0.5) > 2.2 else None)
    K.gem(d, cy, 0, 3.4, R + 0.4, GEM, name="gem")
    for sg in (1, -1):  # 받치는 갈래
        for (y, z), (g, u) in K.band(sg_pts([(26.0, 1.6), (28.0, 6.0), (33.0, 10.4), (40.0, 12.6), (47.0, 11.6)], sg), [2.0, 2.0, 1.8, 1.4, 0.6]).items():
            v.put(y, z, 1.25 - 0.5 * g, GOLD if g < 0.9 else RIM, lv(g, 4, 12) - (2 if u * sg < 0 else 0) if g < 0.9 else 6)
        prong(d, 37, 12.6 * sg, 74 * sg, 7.4, 5.4)
        K.gem(d, 48, 11.4 * sg, 1.5, 0.875, GEM, name="gem")
        K.gem(d, 33, 10.4 * sg, 1.5, 1.5, GEM, name="gem")
    v.rect(47, 50, -3, 3, 1.75, DARKG)
    v.rect(49, 50, -4, 4, 2.0, RIM, 3)
    lily(v, 64, 0, 1.0)
    K.gem(d, 53.4, 0, 1.6, 1.75, GEM, name="gem")
    v.rect(24, 28, -2, 2, 1.75, DARKG)
    v.rect(27, 28, -3, 3, 2.0, GOLD, 10)
    butt(d, -11, 2.8)
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (246, 200, 84)
NOTES = {"sword": "왕의 검", "dagger": "왕관 발톱", "axe": "사자 도끼", "lance": "왕실 깃창", "scythe": "왕관 초승달", "hammer": "금괴", "shield": "황금 사자",
         "bow": "독수리 날개", "wand": "왕관 위의 에메랄드", "scepter": "왕의 보주"}
icon = C.icon_maker(np.concatenate([_steps(9, "#6e2c02", "#a24c02", "#d67604", "#fa9c0a", "#ffbc1c", "#ffd63a", "#fff6a8"), _hx("#08070d", "#1c1b2a", "#403e5c"), _hx("#04522e", "#0b9a52", "#2fe088", "#c8ffe0"),
                                    _hx("#0b4630", "#136a48")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
