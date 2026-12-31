#!/usr/bin/env python3
"""미스틸테인 무기 (초월 · 60렙) — 새 초월 컨셉 (2026-12-30, 사용자 "레바테인 … 고귀등급으로 하향시키고 초월등급은 다른걸로 만들거임" → 카드 답 "미스틸테인").

디자인 — 「빛의 신을 꿰뚫은 가지」: 세상 모든 것이 빛의 신을 해치지 않겠다고 맹세했지만 겨우살이만 맹세하지 않았다. 그 가지가 신을 꿰뚫었고, 무기가 됐다.
  · **흰 겨우살이 가지** (깎은 상앗빛 날 · 거꾸로 선 가시) · 끝에서 흘러내린 **신의 금빛 피** (녹은 금이 흐르며 스며듦) · 부서진 **후광** (금빛 고리와 빛살 — 가지가 그 한가운데를 꿰뚫음) ·
    진주 열매 · **흰 깃털 날개** (금테 · 어깨뼈와 손목의 진주) · 끊어진 **맹세의 사슬** 과 열린 자물쇠.
    (2026-12-31 사용자: "원시부족 느낌 나는데 좀 더 신적인 느낌이 났으면 함" · "나뭇잎만 마음에 안듬" → 잎을 모두 날개로. 날개만 곧은 돌린 상자로 그려 계단이 없음)
  종류마다 후광이 다른 자리: 검 = 날 밑동 · 마검 = 두 갈래 날 뒤 · 창 = 끝 가까이 꿰인 고리 · 도끼 = 깨진 후광이 그대로 날 · 낫 = 없음 (등 뒤 자리는 날개) · 망치 = 머리 위로 떠오름 ·
  방패 = 판에 박힘 · 활 = 줌통 앞 · 완드 = 신의 눈물 둘레 · 홀 = 엇갈린 두 고리 · 단검 = 손가락 지킴이.
방식 · 규칙은 weapon_c_abyss.py 와 같음 (굵은 칸 · 밝은 테 · 그라데이션). 움직이는 것 = 흘러내리는 금 · 진주의 맥동 · 후광의 윤.

  python3 tools/weapon_c_mistilteinn.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, L, _hx, _steps, at, design, flow, grad, lv, metal, pulse, sg_pts, zs  # noqa: E402

BRANCH = grad("mbranch", 14, "#7a5426", "#bc9048", "#e8c684", "#ffeab8", "#fffbec", emit=10)
RIM = grad("mrim", 7, "#fff2c8", "#fffdf0", "#ffffff", emit=14, edge=False)
BLOOD = flow("mblood", "#d07a08", "#f8a818", "#ffce48", "#ffeb9c", "#fffbe4", emit=15, lam=20, down=True, noise=0.12)
GOLD = grad("mgold", 12, "#a85400", "#e88c08", "#ffb81c", "#ffdc50", "#fff4a8", emit=12)
HALO = grad("mhalo", 10, "#c87c0c", "#ffb424", "#ffdc68", "#fff6c4", "#ffffff", emit=14, sheen=2)
PEARL = K.gem_mat("#c08a30", "#f0cc78", "#fff0c4", "#ffffff", "#ffffff")
ENAMEL = grad("mleaf", 10, "#0c3428", "#1a6248", "#3c9c6c", "#8ad49c", "#d8f8d0", emit=3)  # 방패 판의 검푸른 칠
PLUME = _steps(12, "#5f78cf", "#94abee", "#c9d8fd", "#f3f7ff", "#ffffff", "#ffffff")  # 깃 (뿌리의 푸른 그늘 → 흰빛)
GILT = _steps(6, "#c27a10", "#f2ac28", "#ffd45c", "#ffee9c")  # 깃 아래 가장자리의 금테
BONE = _steps(12, "#b06408", "#eea21c", "#ffd048", "#ffee9c", "#fffbe0")  # 날개 뼈
CHAIN = metal("mchain", "#7a4408", "#b87414", "#f0ac2c", "#ffd868", "#fff4c0", emit=8)
DARK = metal("mdark", "#0a120e", "#14241c", "#223a2e", "#385846", "#5c8268")
HIDE = metal("mhide", "#0a1812", "#12281e", "#1e4030", "#305e48", "#528a6c")
CORD = grad("mcord", 10, "#c07c14", "#ffc848", "#fff0a8", emit=6)
LOOK = C.Look(DARK, BRANCH, RIM, BLOOD, HIDE, CORD, 6)


# ------------------------------------------------------------ 모양


DRIP = (5, -3, 2, -9, -1, -6, 4, -12, 1, -4, -8, 3, -2, -10, 0, -5)


def dip(v, cells, gof, g0, drips=DRIP, n=2, wide=0.012, side=None):
    """날 끝을 금물에 담근 듯: gof(y, z) = (자루 → 끝 비율, 가로 칸) 이 g0 을 넘으면 금. 경계는 굵은 방울이 자루 쪽으로 흘러내림"""
    for y, z in cells:
        g, q = gof(y, z)
        d = drips[int(math.floor(q / n)) % len(drips)] * wide
        if g < g0 + d:
            continue
        near = g < g0 + d + 0.035
        old = v.has(y, z)
        if not old:
            continue
        v.paint(y, z, BLOOD if near else GOLD, 1 if near else lv((g - g0) / (1.0 - g0), 7, 11) - (0 if side is None or side(y, z) else 2))


def halo(v, yc, zc, r, w=2.6, rays=12, ray=5.0, gaps=((18, 44), (214, 226)), x=1.25, start=15.0, only=None, long=2, base=1.7, shard=None):
    """부서진 후광: 굵은 금 고리 (바깥 · 안쪽 두 단) + 바깥으로 뻗은 빛살 (long 개마다 긴 것). 각은 도 (0 = 끝 쪽 · 90 = 등 쪽).
    gaps = 깨져 나간 곳 (빛살도 없음), shard = (각0, 각1, 밀려난 칸) 깨진 조각이 떠 있는 자리, only(각) = 그릴 곳"""
    def ang(a, g):
        return g[0] <= a <= g[1] if g[0] <= g[1] else a >= g[0] or a <= g[1]

    n = int(math.ceil(r + ray + (shard[2] if shard else 0))) + 1
    y0, z0 = int(math.floor(yc)), int(math.floor(zc))
    for i in range(-n, n):
        for j in range(-n, n):
            dy, dz = i + 0.5, j + 0.5
            q, a = math.hypot(dy, dz), math.degrees(math.atan2(dz, dy)) % 360
            if shard and ang(a, shard[:2]):
                am = math.radians((shard[0] + shard[1]) / 2.0)
                dy, dz = dy - math.cos(am) * shard[2], dz - math.sin(am) * shard[2]
                q, a = math.hypot(dy, dz), math.degrees(math.atan2(dz, dy)) % 360
                if not ang(a, (shard[0] + 3, shard[1] - 3)):
                    continue
            elif any(ang(a, g) for g in gaps):
                continue
            if v.has(y0 + i, z0 + j) or (only and not only(a)):
                continue
            up = 0.5 + 0.5 * math.cos(math.radians(a - 25))
            if r - w <= q < r:
                inner = q < r - w * 0.45
                v.put(y0 + i, z0 + j, x - (0.375 if inner else 0), HALO, lv(up, 1, 4) if inner else lv(up, 4, 8))
            elif r <= q < r + ray:
                m = round((a - start) / (360.0 / rays))
                off = abs(a - start - m * 360.0 / rays) * math.pi / 180 * q
                h = (q - r) / (ray if m % long == 0 else ray * 0.55)
                if h < 1 and off < base * (1 - h) + 0.3:
                    v.put(y0 + i, z0 + j, max(0.375, x - 0.25 - 0.375 * h), HALO, lv(h, 5, 9))


def wrap(v, y0, turns, half, rise=8.0, w=4.0, x=2.5):
    """날을 감고 오르는 흰 가지: 앞면은 왼쪽 아래 → 오른쪽 위, 뒷면은 이어서 되돌아감. half(y) = 날 반폭"""
    for face in (1, -1):
        for k in range(turns):
            base = y0 + (2 * k + (0 if face > 0 else 1)) * rise
            h = half(base + rise / 2.0) + 1.0
            n = int(math.ceil(h))
            for z in range(-n, n):
                g = (z + 0.5 + h) / (2 * h)
                if not 0 <= g <= 1:
                    continue
                g = g if face > 0 else 1 - g
                yc = base + rise * g
                ww = w * (1 - 0.12 * k)
                for y in range(int(math.floor(yc - ww / 2)), int(math.ceil(yc + ww / 2))):
                    q = (y + 0.5 - yc) / (ww / 2)
                    if abs(q) > 1.05:
                        continue
                    bulge = x - 0.5 * abs(2 * g - 1) - (0.5 if q < -0.5 else 0)
                    m, a = (RIM, 4) if q > 0.55 else (BRANCH, 12 if q > -0.1 else 8 if q > -0.6 else 4)
                    v.put(y, z, 0, m, a, x0=min(0.5 * face, bulge * face), x1=max(0.5 * face, bulge * face))


def polar(y, z, ang, r):
    a = math.radians(ang)
    return y + math.cos(a) * r, z + math.sin(a) * r


def quill(d, y, z, ang, n, w, t, low, x=0.0, g0=0.35, line=0.95):
    """깃 하나 (돌린 상자 둘 — 곧은 몸 + 45° 돌린 네모 끝): 뿌리는 푸른 그늘, 끝으로 흰빛, 아래 가장자리에 금테. low = 아래쪽이 +z 로 도는 쪽이면 1 · 아니면 -1"""
    a = math.radians(ang)
    u, m = (math.cos(a), math.sin(a)), (-math.sin(a) * low, math.cos(a) * low)
    N, G = len(PLUME), len(GILT)

    def fn(ctx):
        dy, dz = ctx.P[:, 1] - y, ctx.P[:, 2] - z
        s, q = dy * u[0] + dz * u[1], dy * m[0] + dz * m[1]
        v = g0 + (1.0 - g0) * np.clip(s / (n * 0.8), 0, 1) - 0.1 * (q > 0.05 * w) - (0 if ctx.face in ("west", "east") else 0.08)
        out = PLUME[np.clip(np.rint(v * (N - 1)).astype(int), 0, N - 1)].copy()
        rim = (np.where(s < n, w / 2 - q, w / 2 - np.abs(q) - (s - n)) < line) & (q > -0.2)
        out[rim] = GILT[np.clip(np.rint((0.15 + 0.85 * np.clip(s / n, 0, 1)) * (G - 1)).astype(int), 0, G - 1)][rim]
        return K._rgba(out)

    d.box(x - t, x + t, y, y + n, z - w / 2, z + w / 2, fn, 14, rot=("x", float(ang), (x, y, z)), name="quill", static=True, faces=("west", "east", "north", "south"))
    yy, zz = polar(y, z, ang, n)
    h = w / math.sqrt(2) / 2
    d.box(x - t + 0.03, x + t - 0.03, yy - h, yy + h, zz - h, zz + h, fn, 14, rot=("x", ang + 45.0, (x, yy, zz)), name="quill", static=True, faces=("west", "east", "up", "north"))


ARM = (56.0, 11.0)  # 날개 뼈 (각 · 길이): 어깨 → 손목
PRIM = ((22, 26.0), (33, 24.0), (45, 20.5), (58, 16.0), (72, 12.0), (87, 8.5))  # 손목에서 펼치는 큰 깃 (각 · 길이)
SEC = ((0.62, 100, 7.5), (0.3, 112, 6.0))  # 뼈에 달린 둘째 깃 (뼈의 자리 · 각 · 길이)
COV = ((36, 11.0), (54, 9.0), (74, 7.0))  # 큰 깃 뿌리를 덮는 덮깃


SIMPLE = False  # 아이콘을 그릴 때만 참: 깃을 굵은 셋으로 (32칸 그림에서 여섯이면 흰 덩어리로 뭉개짐)


def wing(d, y, z, sg, size=1.0, turn=0.0, t=1.25, x=0.0, skip=0, sec=2, cov=3, down=False, w=3.6, orb=2.3, front=None):
    """흰 깃털 날개: 어깨 (y, z) 에서 sg 쪽 (+z · -z) 으로 치켜든다. turn = 덜 치켜듦 (도), skip = 맨 아래 큰 깃을 몇 장 뺌, down = 위아래를 뒤집음.
    손목 자리를 돌려줌. front = 앞면만 보이는 것 (방패 — 뒤로 두께를 주지 않음)"""
    def A(a):
        a = a + turn
        return sg * (180.0 - a if down else a)

    low = sg * (-1 if down else 1)
    wy, wz = polar(y, z, A(ARM[0]), ARM[1] * size)
    if SIMPLE:
        for i, (a, n) in enumerate(((24, 25.0), (50, 20.0), (80, 12.0))):
            quill(d, wy, wz, A(a), n * size, 7.4 * size, t - 0.2 * i, low, x, line=2.6 * size)
        d.box(x - t - 0.8, x + t + 0.8, y, y + ARM[1] * size, z - 1.8, z + 1.8, lambda ctx: K._rgba(np.repeat(BONE[7][None, :], ctx.n, axis=0)), 13, rot=("x", float(A(ARM[0])), (x, y, z)), name="bone", static=True)
        return wy, wz
    w = max(2.5, w * size)
    prim = PRIM[:len(PRIM) - skip]
    for i, (a, n) in enumerate(prim):
        quill(d, wy, wz, A(a), n * size, w - 0.1 * i, t - 0.1 * i, low, x)
    for i, (q, a, n) in enumerate(SEC[:sec]):
        sy, sz = polar(y, z, A(ARM[0]), ARM[1] * size * q)
        quill(d, sy, sz, A(a), n * size, w - 0.3, t - 0.1 * (len(prim) + i), low, x)
    for i, (a, n) in enumerate(COV[:cov]):
        quill(d, wy, wz, A(a), n * size, max(2.3, w - 0.3), t + 0.55 - 0.1 * i, low, x, 0.45)
    n, b = ARM[1] * size, max(2.2, 3.0 * size)

    def bone(ctx):
        q = (ctx.P[:, 1] - y) * -math.sin(math.radians(A(ARM[0]))) * low + (ctx.P[:, 2] - z) * math.cos(math.radians(A(ARM[0]))) * low
        v = 0.45 + 0.5 * ctx.Q[:, 1] - 0.24 * (q > 0) - (0 if ctx.face in ("west", "east") else 0.06)
        return K._rgba(BONE[np.clip(np.rint(v * 11).astype(int), 0, 11)])

    d.box(x - t - 0.8, x + t + 0.8, y, y + n + 1.0, z - b / 2, z + b / 2, bone, 13, rot=("x", float(A(ARM[0])), (x, y, z)), name="bone", static=True, faces=("west", "east", "north", "south", "up"))
    if orb:
        pearl(d, wy, wz, orb * (0.4 + 0.6 * size), t + 1.25, x=x)
    return wy, wz


def pearl(d, y, z, r, t, x=0.0, phase=0):
    """진주 열매 (맥동)"""
    K.gem(d, y, z, r, t, PEARL, x=x, emit=15, name="pearl")


def barb(v, y, z, sg, n=6, w=4.0, t=0.75, gold=False):
    """날 옆의 거꾸로 선 가시 (뽑히지 않는 갈고리): (y, z) 에서 바깥 · 자루 쪽으로"""
    C.spike(v, y, z, 90 + 42 if sg > 0 else -(90 + 42), n, w, GOLD if gold else BRANCH, RIM, t, light=(7, 11) if gold else (8, 13), dark=(4, 8) if gold else (4, 9), over=False)


def oath(v, y, z, links, lock=False):
    """끊어진 맹세의 사슬 (끝에 열린 자물쇠)"""
    yy = K.chain(v, y, z, links, CHAIN, None, broken=not lock)
    if lock:
        v.stamp(yy + 1, z - 2, [".CC.", "C..C", "C...", "GGGG", "GDDG", "GDGG", "GGGG"], {"C": (CHAIN, 0.375), "G": (GOLD, 0.75, 8), "D": (DARK, 0.875)})


def thorn(v, half, zc=0.0, t=1.5, g0=0.6, drips=(3, -10, 1, -5, -15, 2), groove=True, tip=None, n=3):
    """흰 가지 날 (곧은 것): 두 면으로 깎은 날 · 밝은 테 · 금물에 담근 끝 · 가운데 홈으로 스미는 금빛 피. half = [(y, 반폭)]"""
    y0, y1 = half[0][0], half[-1][0]
    poly = [(y, zc - w) for y, w in half] + [(y, zc + w) for y, w in reversed(half)]
    cells = C.facets(v, poly, (y0, zc), (y1, zc if tip is None else tip), BRANCH, RIM, t, light=(10, 13), dark=(6, 9), bevel=0.375)
    dist = K.edge_dist(cells)
    dip(v, {c for c in cells if dist[c] > 0}, lambda y, z: ((y - y0) / float(y1 - y0), z - zc + 8), g0, n=n, drips=drips, side=lambda y, z: z + 0.5 < zc)
    if groove:
        for y in range(y0 + 1, int(y0 + (y1 - y0) * (g0 + 0.08))):
            for z in ((int(math.floor(zc)) - 1, int(math.floor(zc))) if abs(zc - round(zc)) < 0.01 else (int(math.floor(zc)),)):
                if dist.get((y, z), 0) > 0:
                    v.paint(y, z, BLOOD, 0)
    return cells, dist


def curve(v, pts, hws, inner=1, t=1.25, g0=0.62, drips=(0.02, -0.12, 0.04, -0.2, -0.05), groove=True, back=None, light=(10, 13), dark=(5, 9)):
    """흰 가지 날 (굽은 것): inner 부호 쪽이 밝은 면과 날. 끝은 금물에 담금"""
    cells = K.band(pts, hws)
    dist = K.edge_dist(set(cells))
    for (y, z), (g, u) in sorted(cells.items()):
        w, k = u * inner, dist[(y, z)]
        d = drips[int((u + 1) * 0.499 * len(drips)) % len(drips)]
        gold = g > g0 + d
        if k == 0 and (w > 0 or g > 0.8):
            v.put(y, z, 0.375, RIM, lv(g, 1, 6))
        elif gold and g < g0 + d + 0.05:
            v.put(y, z, t - (0.25 if k == 0 else 0), BLOOD, 1)
        elif gold:
            v.put(y, z, t - (0.25 if k == 0 else 0), GOLD, lv((g - g0) / (1 - g0), 7, 11) - (0 if w > 0 else 2))
        elif groove and -0.16 < w < 0.12 and 0.04 < g:
            v.put(y, z, t, BLOOD, 0)
        else:
            v.put(y, z, t - (0.25 if k == 0 else 0), BRANCH, lv(g, *(light if w > 0 else dark)))
    return cells


def twig(v, y, z, ang, n, w=2.4, t=0.75, gold=0.55, over=False):
    """곁가지 하나: 곧게 뻗다 뾰족해지고 끝은 금 — 갈라지는 겨우살이의 Y 자 마디에 씀"""
    a = math.radians(ang)
    u, m = (math.cos(a), math.sin(a)), (-math.sin(a), math.cos(a))
    P = lambda s, q: (y + u[0] * s + m[0] * q, z + u[1] * s + m[1] * q)  # noqa: E731
    S = C.poly_cells([P(0, -w / 2), P(n * 0.6, -w * 0.42), P(n, 0), P(n * 0.6, w * 0.42), P(0, w / 2)])
    flip = 1 if m[0] >= 0 else -1
    for yy, zz in sorted(S):
        if not over and v.has(yy, zz):
            continue
        dy, dz = yy + 0.5 - y, zz + 0.5 - z
        s, q = (dy * u[0] + dz * u[1]) / n, (dy * m[0] + dz * m[1]) * flip
        if s > 0.86:
            v.put(yy, zz, t - 0.25, RIM, 6)
        elif s > gold:
            v.put(yy, zz, t, GOLD, lv(s, 6, 10))
        else:
            v.put(yy, zz, t, BRANCH, 12 if q > 0 else 7)


def collar(v, y0, y1, w, t):
    """검은 마디 + 위아래 금테"""
    v.rect(y0, y1, -w, w, t, DARK)
    for y in (y0, y1 - 1):
        v.rect(y, y + 1, -w - 1, w + 1, t + 0.25, GOLD, 8)


def shaft(v, wtype, top=None):
    """긴 자루: 검푸른 자루 · 금 마디 · 끝의 진주 자리"""
    C.pole(v, LOOK, wtype, top=top, knob=GOLD)
    y0 = C.POLE[wtype][0]
    for y in range(y0 - 4, y0):
        for z in range(-2, 2):
            if v.has(y, z):
                v.paint(y, z, GOLD, (4, 6, 8, 10)[y - y0 + 4] - (0 if z < 0 else 2))


# ------------------------------------------------------------ 종류


def sword():
    """검 — 빛의 신을 꿰뚫은 가지. 흰 가지 날이 부서진 후광 한가운데를 꿰뚫었고, 신의 금빛 피가 날 끝에서 흘러내린다"""
    d = design("sword", "미스틸테인 검")
    v = d.vox
    half = [(11, 4.2), (20, 4.8), (34, 6.4), (46, 7.0), (55, 5.4), (63, 2.9), (71, 0.5)]
    for sg in (1, -1):  # 거꾸로 선 미늘 (금에 담근 화살촉)
        C.spike(v, 52, sg * 4.0, sg * 146, 17, 8.0, GOLD, RIM, 1.125, light=(7, 11) if sg < 0 else (5, 9), dark=(5, 9) if sg < 0 else (3, 7))
    thorn(v, half)
    wrap(v, 13, 2, lambda y: at(half, y), rise=7.0, w=4.4)
    halo(v, 22, 0, 14.0, 2.8, rays=12, ray=5.4, shard=(18, 44, 3.4), gaps=((212, 226),))
    for sg in (1, -1):
        wing(d, 5.5, sg * 2.0, sg, 0.86, w=3.8)
    v.rect(3, 12, -3, 3, 1.75, DARK)
    v.rect(11, 12, -4, 4, 2.0, GOLD, 8)
    pearl(d, 7.5, 0, 4.2, 2.9)
    C.grip(v, LOOK, -6, 3)
    v.rect(-8, -6, -2, 2, 1.125, GOLD, 8)
    pearl(d, -10.4, 0, 2.8, 1.75)
    oath(v, 2, 12, 3, lock=True)
    oath(v, 3, -13, 2)
    return d


def greatsword():
    """마검 — 두 갈래로 갈라진 가지. 갈래 사이로 신의 빛이 흐르고, 부서진 후광이 두 날을 한데 묶는다"""
    d = design("greatsword", "미스틸테인 마검")
    v = d.vox
    for sg in (1, -1):
        half = [(12, 3.0), (26, 3.4), (46, 4.4), (56, 4.0), (66, 2.2), (75, 0.4)]
        thorn(v, half, zc=sg * 6.0, t=1.375, g0=0.62, groove=False, tip=sg * 3.4, drips=(2, -8, 0, -13, -4) if sg > 0 else (-5, 1, -11, -2, 3))
        C.spike(v, 60, sg * 8.0, sg * 142, 13, 6.4, GOLD, RIM, 1.0, light=(7, 11), dark=(4, 8), over=False)
    for y in range(12, 66):  # 갈래 사이의 빛
        g = (y - 12) / 54.0
        w = 2 if g < 0.8 else 1
        for z in range(-w, w):
            if not v.has(y, z):
                v.put(y, z, 0.5, BLOOD, 1 if abs(z + 0.5) < 1 else 0)
    halo(v, 40, 0, 16.4, 3.0, rays=12, ray=5.4, shard=(100, 128, 3.0), gaps=((318, 330),), x=1.75)
    for y in range(36, 45):  # 두 날을 묶는 걸쇠 (검은 띠 + 금테)
        edge = y in (36, 44)
        for z in range(-12, 12):
            q = abs(z + 0.5)
            if q > 11 - max(0, abs(y - 40) - 2):
                continue
            v.put(y, z, 2.0 if edge else 1.75, GOLD if edge or q > 9.6 - max(0, abs(y - 40) - 2) else DARK, (9 if y == 44 else 6) if edge else 8 if q > 9 - max(0, abs(y - 40) - 2) else 0)
    pearl(d, 40, 0, 5.0, 3.0)
    for sg in (1, -1):
        pearl(d, 40, sg * 7.6, 1.9, 2.5)
    pearl(d, 63, 0, 2.6, 1.5)
    for sg in (1, -1):
        wing(d, 7.0, sg * 3.0, sg, 0.9, t=1.5, w=3.8)
    collar(v, 3, 13, 4, 2.0)
    pearl(d, 8, 0, 4.4, 3.0)
    C.grip(v, LOOK, -10, 3)
    v.rect(-12, -10, -2, 2, 1.125, GOLD, 8)
    pearl(d, -14.6, 0, 3.0, 1.75)
    oath(v, 3, 15, 4, lock=True)
    oath(v, 4, -16, 3)
    return d


def dagger():
    """단검 — 겨우살이 가시. 흰 발톱 날의 끝이 금에 물들고, 깨진 후광 반쪽이 손가락을 지킨다"""
    d = design("dagger", "미스틸테인 단검")
    v = d.vox
    halo(v, -1.5, -1, 9.0, 2.2, rays=12, ray=3.6, gaps=(), start=15, only=lambda a: 196 <= a <= 344, x=0.875, base=1.4)
    curve(v, [(5.0, 0.0), (10.0, 1.2), (15.0, 0.0), (19.4, -3.8), (22.2, -9.0), (22.6, -15.4)], [3.4, 4.6, 4.2, 3.2, 2.0, 0.4], 1, 1.125, g0=0.56)
    C.spike(v, 11, 3.4, 58, 8, 3.8, BRANCH, RIM, 0.875, light=(9, 13), dark=(6, 9), over=False)
    wing(d, 3.6, 1.5, 1, 0.66, turn=6, t=1.0, skip=1, sec=1, cov=2, w=3.8)
    v.rect(2, 7, -3, 3, 1.25, DARK)
    v.rect(6, 7, -4, 4, 1.375, GOLD, 8)
    pearl(d, 4.4, 0, 2.8, 1.875)
    K.grip(v, -3, 2, HIDE, CORD, DARK, 0.625, 3, 6)
    v.rect(-5, -3, -2, 2, 0.875, GOLD, 8)
    pearl(d, -6.6, 0, 2.0, 1.25)
    return d


def axe():
    """도끼 — 깨진 후광이 그대로 날. 세 갈래로 갈라진 흰 가지가 후광에 박혀 붙들고, 박힌 자리마다 신의 빛이 금 가듯 번진다"""
    d = design("axe", "미스틸테인 도끼")
    v = d.vox
    shaft(v, "axe", top=38)
    cy, cz, R0, R1 = 23.5, -1.0, 12.6, 27.6
    for y in range(-8, 56):
        for z in range(-32, 2):
            dy, dz = y + 0.5 - cy, z + 0.5 - cz
            r, a = math.hypot(dy, dz), math.degrees(math.atan2(dy, -dz))  # 0 = 앞 · 90 = 위
            e = abs(a) / 68.0
            if e > 1:
                continue
            lo, hi = R0 + 4.0 * e * e, R1 - 1.6 * e
            if not lo <= r < hi:
                continue
            q = (r - lo) / (hi - lo)
            ray = 1 - abs(((a + 90) / 22.5) % 1.0 - 0.5) * 2  # 1 = 빛살 사이 · 0 = 빛살 가운데
            if hi - r < 1.2:
                v.put(y, z, 0.375, RIM, lv(1 - e, 3, 6))
            elif q < 0.1:
                v.put(y, z, 1.75, GOLD, 2 if a < 0 else 4)
            elif q < 0.24:
                v.put(y, z, 1.875, HALO, lv(0.5 + a / 136.0, 4, 9))
            elif q < 0.3 + 0.44 * (1 - ray):  # 새겨진 빛살 (날 쪽으로 뾰족)
                v.put(y, z, 1.625, HALO if a > 0 else GOLD, 8 if a > 0 else 11)
            elif q < 0.66 + 0.1 * (1 - ray):
                v.put(y, z, 1.25, GOLD, 2 if a > 0 else 1)
            else:
                v.put(y, z, 1.5 - 0.75 * q, GOLD, max(0, min(11, lv((q - 0.66) / 0.34, 6, 11) - (2 if a < -8 else 0))))
    for sg in (1, -1):  # 위아래 끝의 빛살
        a = math.radians(70)
        C.spike(v, cy + sg * math.sin(a) * 21.0, cz - math.cos(a) * 21.0, -90 + sg * 86, 11, 6.4, HALO, RIM, 1.125, light=(5, 9), dark=(2, 6))
    for ang, n, w in ((-54, 21, 6.4), (-126, 21, 6.4), (-90, 24, 9.0)):  # 박힌 가지 (세 갈래)
        C.spike(v, cy, 0, ang, n, w, BRANCH, RIM, 2.25, light=(10, 13), dark=(6, 9))
    C.spike(v, cy, 2, 90, 21, 8.4, BRANCH, RIM, 1.875, light=(10, 13), dark=(6, 9))
    for y in range(18, 30):  # 뒤 끝도 금에 물듦
        for z in range(13, 24):
            if v.has(y, z) and z >= 15 + (y * 7) % 4:
                v.paint(y, z, GOLD, lv((z - 13) / 10.0, 7, 11))
    wing(d, 28.0, 2.0, 1, 0.88, turn=-4, t=1.5, skip=1)
    wing(d, 19.0, 2.0, 1, 0.64, turn=2, t=1.375, skip=1, sec=1, cov=2, down=True, w=3.8)
    collar(v, 15, 32, 3, 2.375)
    pearl(d, 23.5, 0, 5.0, 3.375)
    pearl(d, 40.6, 0, 2.6, 1.75)
    oath(v, 13, 9, 4, lock=True)
    return d


def lance():
    """창 — 세상에서 하나뿐인 맹세하지 않은 가지. 길고 곧은 흰 가시가 후광을 꿰어 들고 있고, 꿰뚫은 자리 위로는 온통 금빛 피"""
    d = design("lance", "미스틸테인 창")
    v = d.vox
    shaft(v, "lance")
    half = [(28, 3.2), (38, 4.4), (50, 5.4), (60, 4.4), (69, 2.4), (79, 0.4)]
    for sg in (1, -1):  # 후광을 받치는 두 곁가지
        curve(v, [(28.0, sg * 1.6), (32.0, sg * 7.0), (37.4, sg * 9.8), (44.0, sg * 9.2)], [2.8, 3.2, 2.4, 0.4], sg, 1.25, g0=0.8, groove=False)
    thorn(v, half, t=1.625, g0=0.5, drips=(2, -8, 0, -14, -3), n=2)
    halo(v, 55, 0, 13.0, 3.0, rays=10, ray=5.4, start=18, gaps=((116, 130),), x=1.25)
    for sg in (1, -1):
        wing(d, 22.0, sg * 1.5, sg, 0.8, t=1.5, w=3.8)
    collar(v, 20, 30, 3, 1.875)
    pearl(d, 25, 0, 4.0, 2.75)
    pearl(d, 55, 0, 3.2, 2.25)
    oath(v, 20, 11, 4, lock=True)
    oath(v, 20, -11, 2)
    return d


def scythe():
    """낫 — 굽은 흰 가지. 등에서 곁가지가 갈라지고, 이음새 뒤로 흰 날개 하나가 치솟는다"""
    d = design("scythe", "미스틸테인 낫")
    v = d.vox
    shaft(v, "scythe")
    pts = [(39.0, 1.0), (43.0, -10.6), (41.2, -22.0), (34.0, -31.6), (23.4, -38.4), (9.6, -42.0)]
    for g, side, da, n in ((0.2, 4.4, -52, 13), (0.4, 4.0, -46, 12), (0.58, 3.4, -42, 10)):  # 등의 곁가지 (Y 자)
        y, z, a = C.along(pts, g, side=-side)
        twig(v, y, z, a - da, n, 3.2, 1.0)
    curve(v, pts, [4.6, 5.6, 5.2, 4.2, 2.9, 0.4], 1, 1.5, g0=0.58)
    wing(d, 40.0, 2.0, 1, 1.12, turn=4, t=1.625)
    collar(v, 33, 48, 3, 2.25)
    pearl(d, 41, 0, 5.0, 3.375)
    y, z, _ = C.along(pts, 0.5, side=5.0)
    oath(v, int(y) - 2, int(z) + 1, 3, lock=True)
    pearl(d, 51.4, 0, 2.6, 1.75)
    return d


def hammer():
    """망치 — 해를 박은 통나무. 흰 가지 다발의 양 끝에 금빛 해, 뒤로 부서진 후광"""
    d = design("hammer", "미스틸테인 망치")
    v = d.vox
    shaft(v, "hammer")
    cy = 21.0
    for y in range(10, 32):  # 가지 다발 (굵은 결 넷)
        i = (31 - y) % 6
        s = min(y - 10, 31 - y)
        for z in range(-10, 10):
            v.put(y, z, (4.5 if s < 2 else 5.25) - (0.75 if i == 5 else 0), BRANCH, (13, 12, 10, 8, 6, 2)[i])
    for sg in (1, -1):  # 금물에 담근 양 끝 + 해 테
        for z in range(9, 17):
            zz = zs(z, sg)
            flare = 0 if z < 11 else 1 if z < 14 else 2
            for y in range(10 - flare, 32 + flare):
                k = min(y - (10 - flare), 31 + flare - y)
                if z == 9 and (y * 5) % 7 < 3:
                    continue
                m, a = (RIM, 4) if z == 16 or k == 0 and z >= 14 else (HALO, 6) if z == 11 else (GOLD, max(3, min(11, 10 - abs(y - 24) // 3)))
                v.put(y, zz, (5.75 if k > 1 else 5.0) + (0.25 if z == 11 else 0) - (0.5 if z == 16 else 0), m, a)
    halo(v, 30, 0, 14.6, 3.0, rays=12, ray=6.0, start=0, gaps=((38, 47),), only=lambda a: a <= 84 or a >= 276, x=1.5)
    for sg in (1, -1):
        wing(d, 31.0, sg * 4.0, sg, 0.8, turn=4, t=1.875, sec=0, w=4.0)
    C.spike(v, 30, 0, 0, 13, 6.4, BRANCH, RIM, 2.0, light=(10, 13), dark=(6, 9))
    collar(v, 5, 10, 3, 2.5)
    pearl(d, cy, 0, 5.2, 6.25)
    for sg in (1, -1):
        pearl(d, cy, sg * 13.5, 2.8, 6.25)
    oath(v, 7, 9, 3, lock=True)
    return d


def shield():
    """방패 — 꿰뚫린 방벽. 검푸른 판 한가운데를 흰 가지가 아래에서 위로 꿰뚫어 금빛 끝이 솟았고, 박힌 자리에 부서진 후광이 걸려 있다"""
    d = design("shield", "미스틸테인 방패")
    d.fp_scale = 0.56  # 날개 끝이 1인칭 조준점을 가리지 않게 (다른 방패 0.66)
    v = d.vox
    out = [(16.0, 0.0), (21.6, -8.0), (18.0, -14.0), (1.0, -14.0), (-11.0, -9.0), (-21.0, 0.0), (-11.0, 9.0), (1.0, 14.0), (18.0, 14.0), (21.6, 8.0)]
    dist = K.edge_dist(C.poly_cells(out))
    for (y, z), k in sorted(dist.items()):
        g = (y + 21) / 42.0
        lit = z + 0.5 < 0
        if k == 0:
            m = (RIM, lv(g, 1, 6), 2.5)
        elif k == 1:
            m = (GOLD, lv(g, 6, 11) - (0 if lit else 2), 3.0)
        elif k == 2:
            m = (DARK, 0, 1.75)
        else:
            m = (ENAMEL, lv(g, 1, 4) + (1 if lit else 0), 2.0)
        v.put(y, z, 0, m[0], m[1], x0=1.0, x1=1.0 + m[2])
    cy, r = 5.0, 9.8  # 걸린 후광 (빛살은 판 안에서 끝남)
    for y in range(-12, 24):
        for z in range(-15, 15):
            dy, dz = y + 0.5 - cy, z + 0.5
            q, a = math.hypot(dy, dz), math.degrees(math.atan2(dz, dy)) % 360
            up = 0.5 + 0.5 * math.cos(math.radians(a - 335))
            if 112 <= a <= 126 or dist.get((y, z), 0) < 1:
                continue
            if r - 2.8 <= q < r:
                inner = q < r - 1.3
                v.put(y, z, 0, HALO, lv(up, 1, 4) if inner else lv(up, 4, 8), x0=1.0, x1=3.75 if inner else 4.125)
            elif r <= q < r + 4.6:
                k = round(a / 30.0)
                h = (q - r) / (3.8 if k % 2 == 0 else 2.0)
                if h < 1 and abs(a - k * 30) * math.pi / 180 * q < 1.8 * (1 - h) + 0.3:
                    v.put(y, z, 0, HALO, lv(h, 5, 9), x0=1.0, x1=3.75 - 0.5 * h)
    for sg in (1, -1):  # 판 위로 펼친 날개 한 쌍
        wing(d, -4.0, sg * 2.0, sg, 0.72, turn=0, t=0.75, x=3.9, skip=1, w=3.8)
    half = [(-19.0, 0.8), (-10.0, 2.6), (4.0, 3.4), (15.0, 4.4), (21.0, 3.2), (30.0, 0.4)]  # 꿰뚫은 가지
    S = C.poly_cells([(y, -w) for y, w in half] + [(y, w) for y, w in reversed(half)])
    for (y, z), k in sorted(K.edge_dist(S).items()):
        w, g = abs(z + 0.5), (y + 19) / 49.0
        lit = z + 0.5 < 0
        gold = y > 15 + (2, -4, 1, -7, -2, 3)[(z + 6) // 2 % 6]
        if k == 0 and y > -6:
            m = (RIM, lv(g, 1, 6))
        elif w < 1 and y < 16:
            m = (BLOOD, 0)
        elif gold:
            m = (GOLD, lv(g, 7, 11) - (0 if lit else 2))
        else:
            m = (BRANCH, lv(g, 11, 13) if lit else lv(g, 6, 9))
        v.put(y, z, 0, m[0], m[1], x0=1.0, x1=5.0 - (0.75 if k == 0 else 0.0) - (0.25 if w < 1 and y < 16 else 0))
    pearl(d, cy, 0, 4.6, 2.0, x=5.0)
    for sg in (1, -1):
        pearl(d, -7.4, sg * 3.0, 1.9, 1.25, x=4.75)
    yy = K.chain(v, -8, 11, 4, CHAIN, None, broken=False)  # 옆에 늘어진 맹세의 사슬
    v.stamp(yy + 1, 9, [".CC.", "C..C", "C...", "GGGG", "GDDG", "GDGG", "GGGG"], {"C": (CHAIN, 0.375), "G": (GOLD, 0.75, 8), "D": (DARK, 0.875)})
    C.hold(v, HIDE, DARK)
    return C.L.lift(d)


def bow():
    """활 — 갈라진 흰 가지. 앞쪽에 떠오르는 해 (반쪽 후광) 와 그 위아래로 펼친 날개, 시위는 신의 빛"""
    d = design("bow", "미스틸테인 활")
    v = d.vox
    halo(v, 0, -2, 14.0, 2.8, rays=12, ray=5.6, start=30, gaps=((302, 311),), only=lambda a: 214 <= a <= 326, x=1.125)
    for sg in (1, -1):
        p = [(3.0 * sg, -3.4), (9.0 * sg, -8.0), (16.0 * sg, -8.4), (22.0 * sg, -4.2), (27.6 * sg, 2.2), (33.0 * sg, 6.2)]
        cells = K.band(p, [2.7, 3.5, 3.4, 2.8, 2.0, 0.6])
        dist = K.edge_dist(set(cells))
        for (y, z), (g, uu) in sorted(cells.items()):
            w, k = uu * sg, dist[(y, z)]
            gold = g > 0.66 + (0.0, -0.1, 0.04, -0.05)[int((uu + 1) * 1.99) % 4]
            if k == 0 and (w > 0 or g > 0.8):
                v.put(y, z, 0.5, RIM, lv(g, 1, 6))
            elif -0.18 < w < 0.14 and 0.05 < g < 0.72:
                v.put(y, z, 1.375, BLOOD, 0)
            elif gold:
                v.put(y, z, 1.125, GOLD, lv(g, 6, 11) - (0 if w > 0 else 2))
            else:
                v.put(y, z, 1.375 - (0.25 if k == 0 else 0), BRANCH, lv(g, 11, 13) if w > 0 else lv(g, 5, 9))
        wing(d, sg * 9.0, -8.0, -1, 0.8, t=1.5, skip=1, sec=0, down=sg < 0)
        pearl(d, *C.along(p, 0.62, side=0)[:2], 1.9, 1.75)
    C.string(d, "#ffc83c", "#fff6cc", 13)
    v.rect(-6, 6, -9, -1, 1.75, DARK)
    for y in (-6, 5):
        v.rect(y, y + 1, -10, 0, 2.0, GOLD, 8)
    v.rect(-4, 4, -5, -1, 1.875, HIDE)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -5, -1, 2.0, CORD, 6)
    pearl(d, 0, -8.6, 3.4, 2.75)
    return d


def wand():
    """완드 — 두 갈래 가지가 품은 신의 눈물. 큰 진주를 부서진 후광이 감싼다"""
    d = design("wand", "미스틸테인 완드")
    v = d.vox
    shaft(v, "wand")
    for sg in (1, -1):  # 갈라진 두 팔
        pts = [(25.0, sg * 0.6), (31.0, sg * 5.6), (38.0, sg * 9.4), (46.0, sg * 10.2), (54.0, sg * 6.8), (61.0, sg * 1.6)]
        curve(v, pts, [2.6, 3.0, 2.9, 2.5, 1.9, 0.4], sg, 1.5, g0=0.6, groove=False)
        y, z, a = C.along(pts, 0.5, side=-2.4 * sg)
        twig(v, y, z, a + 44 * sg, 10, 3.0, 1.0)
        wing(d, 22.5, sg * 2.0, sg, 0.78, turn=10, t=1.75, skip=1, w=3.8)
    halo(v, 42, 0, 17.0, 2.6, rays=12, ray=5.0, start=15, shard=(20, 46, 3.0), gaps=((204, 216),), x=0.875)
    K.gem(d, 42, 0, 7.4, 4.0, PEARL, emit=15, name="pearl")
    for sg in (1, -1):
        K.gem(d, 42, 0, 3.2, 1.0, PEARL, x=sg * 4.75, emit=15, name="pearl")
    twig(v, 26, 0, 0, 9, 3.6, 1.5, over=True)
    collar(v, 20, 26, 3, 2.0)
    pearl(d, 23, 0, 2.8, 2.75)
    oath(v, 20, 8, 3, lock=True)
    return d


def scepter():
    """홀 — 꿰뚫린 후광. 앞뒤로 엇갈린 두 후광 한가운데를 흰 가시가 꿰뚫었다"""
    d = design("scepter", "미스틸테인 홀")
    v = d.vox
    shaft(v, "scepter")
    half = [(26, 2.6), (36, 3.0), (48, 3.4), (56, 2.6), (68, 0.4)]
    for sg in (1, -1):
        C.spike(v, 54, sg * 2.0, sg * 148, 11, 5.0, GOLD, RIM, 1.0, light=(7, 11), dark=(4, 8))
    thorn(v, half, t=1.75, g0=0.58, drips=(1, -6, -2, -9), n=2, groove=False)
    halo(v, 40, 0, 13.6, 3.0, rays=8, ray=6.4, start=22.5, gaps=(), x=1.5, long=1, base=2.2)
    K.ring_xz(v, 39, 10.6, 8.4, HALO, lambda z: lv(0.5 + z / 24.0, 3, 8), h=3)  # 누운 후광
    for sg in (1, -1):
        wing(d, 24.0, sg * 2.0, sg, 0.8, turn=2, t=1.75, w=3.8)
    collar(v, 22, 28, 3, 2.25)
    pearl(d, 25, 0, 3.0, 3.0)
    pearl(d, 40.5, 0, 5.4, 3.5)
    oath(v, 22, 9, 3, lock=True)
    oath(v, 22, -9, 2)
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter,
           "greatsword": greatsword}
TINT = (255, 224, 140)
NOTES = {"sword": "빛의 신을 꿰뚫은 가지", "dagger": "겨우살이 가시", "axe": "깨진 후광 날", "lance": "맹세하지 않은 가지", "scythe": "굽은 흰 가지", "hammer": "해를 박은 통나무",
         "shield": "꿰뚫린 방벽", "bow": "떠오르는 해", "wand": "신의 눈물", "scepter": "꿰뚫린 후광", "greatsword": "두 갈래 가지"}
_icon = C.icon_maker(np.concatenate([_hx("#0a120e", "#223a2e"), _steps(6, "#5a4a30", "#dcc998", "#fffaec"), _steps(6, "#8a4a04", "#ffb828", "#fff8d0"), _steps(3, "#1a6248", "#3c9c6c"), _hx("#a9bdf4", "#dbe6ff", "#ffffff")]))


def icon(model, frame, d):
    """아이콘은 깃을 굵은 셋으로 그린 모델에서"""
    global SIMPLE
    SIMPLE = True
    try:
        d2 = DESIGNS[d.wtype]()
        m2, img, _, _ = L.build(d2)
        return _icon(m2, L.frames_of(m2, img)[0], d2)
    finally:
        SIMPLE = False


if __name__ == "__main__":
    C.main(DESIGNS, icon)
