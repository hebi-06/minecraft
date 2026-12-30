#!/usr/bin/env python3
"""컨셉 무기 새 디자인의 공용 틀 (2026-12-30) — tools/weapon_c_<컨셉>.py 들이 씀 (심해는 제 파일 안에 따로).

Look = 컨셉 하나의 재질 묶음 (뼈대 · 넓은 판 · 밝은 테 · 흐르는 빛 · 자루). 모양 도우미는 Look 을 받아 그 색으로 칠함.
좌표는 weapon_laevateinn 과 같음: 손 = 원점 · 끝 +y · 베는 날 -z · 두께 x, 한 칸 = 1/16 블록.
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_job_kit as K  # noqa: E402
import weapon_laevateinn as L  # noqa: E402
from weapon_job_kit import _hx, _rgba, _steps, flow, glass, grad, lv, metal, pulse  # noqa: E402,F401

NEAR = ((1, 0), (-1, 0), (0, 1), (0, -1))
FP = {"sword": 0.5, "greatsword": 0.46, "dagger": 0.8, "axe": 0.6, "lance": 0.46, "scythe": 0.52, "hammer": 0.5, "shield": 0.66, "bow": None, "wand": 0.62, "scepter": 0.52}  # 1인칭 크기
PARENT = {"wand": "staff"}


def design(wtype, title):
    """그 종류의 빈 디자인 (손 자세 · 1인칭 크기)"""
    d = L.Design(wtype, PARENT.get(wtype, wtype) + "_transcend_lv0", title)
    d.fp_scale = FP[wtype]
    if wtype in ("shield", "bow"):
        d.icon_upright = True
    return d


class Look:
    """재질 묶음: dark (등 · 고리 — metal) · plate (넓은 판 — grad np 단) · rim (밝은 테 — grad nr 단) · vein (흐르는 빛) · grip (자루 — metal) · cord (감개 — grad) · cn (감개 단)"""

    def __init__(self, dark, plate, rim, vein, grip, cord, cn=6, n_plate=14, n_rim=7):
        self.dark, self.plate, self.rim, self.vein, self.grip, self.cord, self.cn, self.np, self.nr = dark, plate, rim, vein, grip, cord, cn, n_plate, n_rim


def bfs(S, seed):
    """seed 에서 몇 칸째 (S 안에서만)"""
    dist, todo, i = {c: 0 for c in seed}, sorted(seed), 0
    while i < len(todo):
        c = todo[i]
        i += 1
        for dy, dz in NEAR:
            n = (c[0] + dy, c[1] + dz)
            if n in S and n not in dist:
                dist[n] = dist[c] + 1
                todo.append(n)
    return dist


def border(S):
    return [c for c in sorted(S) if any((c[0] + dy, c[1] + dz) not in S for dy, dz in NEAR)]


def at(path, y):
    """꺾은선 [(y, 값)] 의 y 자리 값"""
    if y <= path[0][0]:
        return path[0][1]
    for (ya, a), (yb, b) in zip(path[:-1], path[1:]):
        if ya <= y <= yb:
            return a + (b - a) * (y - ya) / float(max(1e-9, yb - ya))
    return path[-1][1]


def sg_pts(pts, sg):
    return [(y, z * sg) for y, z in pts]


def claw(v, cells, k, inner=1, ts=0.875, spine=1, core=True, lo=1, hi=None, dark=0.55, plate=None):
    """굽은 외날 (K.band 의 칸들): 안쪽 (inner 부호) 가장자리 = 밝은 날, 바깥 = 어두운 등 (끝 쪽은 판 색), 등 안쪽 한 줄 = 빛"""
    hi = k.np - 2 if hi is None else hi
    plate = plate or k.plate
    S = set(cells)
    edge = border(S)
    di = bfs(S, [c for c in edge if cells[c][1] * inner > 0])
    do = bfs(S, [c for c in edge if cells[c][1] * inner <= 0])
    for c in sorted(S):
        g = cells[c][0]
        i, o = di.get(c, 9), do.get(c, 9)
        if i == 0 and o == 0:
            v.put(c[0], c[1], ts - 0.5, k.rim, k.nr - 1)
        elif i == 0:
            v.put(c[0], c[1], 0.25, k.rim, lv(g, 2, k.nr - 1))
        elif o < spine:
            v.put(c[0], c[1], ts, k.dark if g < dark else plate, 0 if g < dark else lv(g, 3, hi))
        elif core and o == spine and i >= 2:
            v.put(c[0], c[1], ts - 0.375, k.vein, 0)
        else:
            v.put(c[0], c[1], ts - (0.375 if i == 1 else 0.125), plate, lv(0.55 * g + 0.5 * (o / max(1, i + o)), lo, hi))


def edge_plate(v, cells, k, is_edge, ts=1.0, depth=13.0, lines=(), lo=1, hi=None, tip=None):
    """넓은 판 (도끼 …): is_edge(y, z) 인 가장자리 칸 = 밝은 날, 거기서 멀어질수록 어두워짐. lines = {몇 칸째: 단 덤} 결. → 날에서의 거리"""
    hi = k.np - 3 if hi is None else hi
    S = set(cells)
    edge = [c for c in border(S) if is_edge(*c)]
    dist = bfs(S, edge)
    ys = [c[0] for c in S]
    y0, y1 = min(ys), max(ys)
    for (y, z), q in sorted(dist.items()):
        g = (y - y0) / max(1.0, float(y1 - y0))
        if q == 0:
            v.put(y, z, 0.25, k.rim, lv(g, 2, k.nr - 1))
        else:
            a = lv(1.0 - (q - 1) / depth, lo, hi) + (lines.get(q, 0) if lines else 0)
            v.put(y, z, 0.5 if q == 1 else ts - 0.125 if q < 5 else ts, k.plate, max(0, min(k.np - 1, a)))
    return dist


def coil(v, y0, y1, turns, mat, lo=3, hi=8, R=1.75, w0=1.0, w1=0.55, phase=0.0, zc=0.0, xc=0.0):
    """자루 (두 칸 폭) 를 감아 오르는 줄기 — 위로 갈수록 가늘고 밝음"""
    n = y1 - y0
    per = 10
    for i in range(n * per):
        g = i / float(n * per)
        th = 2 * math.pi * (turns * g + phase)
        w = w0 + (w1 - w0) * g
        cz, cx = zc + R * math.sin(th), xc + R * math.cos(th)
        y = y0 + i // per
        for z in range(int(math.floor(cz - w)), int(math.ceil(cz + w))):
            if abs(z + 0.5 - cz) <= w:
                v.put(y, z, 0, mat, lv(0.35 + 0.5 * g + 0.25 * math.cos(th), lo, hi), x0=cx - w * 0.8, x1=cx + w * 0.8)


def haft(v, k, y0, y1, rings=(), wrap=None, t=1.0):
    """긴 자루: 자루 재질 + 감개 + 고리"""
    K.haft(v, y0, y1, k.grip, k.dark, rings=rings, wrap=wrap, cord=k.cord, n=k.cn, t=t)


def grip(v, k, y0, y1, t=0.75):
    K.grip(v, y0, y1, k.grip, k.cord, k.dark, t, 3, k.cn)


def fang(v, y, z, n, mat, top, up=True, w=2, side=0, t=0.75, lo=2):
    """뾰족한 이 · 가시: 폭 w 칸에서 시작해 n 줄 동안 가늘어짐 (side = 끝이 쏠리는 쪽)"""
    for i in range(n):
        yy = y + i if up else y - i
        g = (i + 1) / float(n)
        ww = w if i < n * 0.45 else max(1, w - 1)
        z0 = z + (w - ww if side > 0 else 0)
        for zz in range(z0, z0 + ww):
            v.put(yy, zz, max(0.25, t * (1 - 0.7 * i / n)), mat, lv(g, lo, top))


def poly_cells(poly):
    return set(L.main_part(L.raster(poly)))


def fan(v, k, root, tips, web, t=0.25, dip=0.42, ray=0.625, nweb=6):
    """부챗살 (지느러미 · 날개 막): 살 사이는 가장자리가 움푹한 막"""
    for i in range(len(tips) - 1):
        a, b, ra, rb = (np.array(q, float) for q in (tips[i], tips[i + 1], root[i], root[i + 1]))
        base = (ra + rb) / 2
        mid = (a + b) / 2 + (base - (a + b) / 2) * dip
        poly = [tuple(ra), tuple(a), tuple((a + mid) / 2 + (base - mid) * 0.1), tuple(mid), tuple((b + mid) / 2 + (base - mid) * 0.1), tuple(b), tuple(rb)]
        for y, z in L.raster(poly):
            if not v.has(y, z):
                v.put(y, z, t, web, lv(math.hypot(y - base[0], z - base[1]) / 9.0, 1, nweb))
    for r, p in zip(root, tips):
        cells = K.line_cells((int(round(r[0])), int(round(r[1]))), (int(round(p[0])), int(round(p[1]))))
        for i, (y, z) in enumerate(cells):
            g = i / max(1, len(cells) - 1)
            if g > 0.8:
                v.put(y, z, 0.375, k.rim, lv(g, 3, k.nr - 1))
            else:
                v.put(y, z, ray - 0.2 * g, k.dark if g < 0.35 else k.plate, 0 if g < 0.35 else lv(g, 5, k.np - 2))


# ------------------------------------------------------------ 희귀 컨셉부터 같이 쓰는 모양 (2026-12-30) — 재질을 인자로 받음


def facets(v, cells, p0, p1, plate, rim=None, t=0.875, light=(6, 12), dark=(1, 6), edge=None, bevel=0.25, rlo=1, nr=7, flip=False, over=True):
    """깎은 조각: 능선 p0 → p1 을 사이에 두고 위 · 앞 (날) 을 보는 면은 밝고 반대쪽은 어두움. edge(y, z) 인 가장자리 = 밝은 날 (None = 모두)"""
    S = poly_cells(cells) if isinstance(cells, list) else set(cells)
    p0, p1 = np.array(p0, float), np.array(p1, float)
    n = float(np.hypot(*(p1 - p0)))
    u = (p1 - p0) / n
    m = np.array([-u[1], u[0]])
    if (m[0] - m[1] < 0) != flip:
        m = -m
    for (y, z), k in sorted(K.edge_dist(S).items()):
        if not over and v.has(y, z):
            continue
        c = np.array([y + 0.5, z + 0.5]) - p0
        s, q = float(c @ u) / n, float(c @ m)
        if rim and k == 0 and (edge is None or edge(y, z)):
            v.put(y, z, 0.25, rim, lv(s, rlo, nr - 1))
        else:
            v.put(y, z, t - (bevel if k == 0 else 0.0), plate, lv(s, *(light if q >= 0 else dark)))
    return S


def bent(v, cells, inner, plate, rim, t=0.875, light=(6, 12), dark=(1, 7), split=0.0, vein=None, line=(0.1, 0.75), back=None, tip=0.7, bevel=0.25, nr=7):
    """굽은 날 (K.band 의 칸): inner 부호 쪽 = 밝은 면과 날, 바깥 = 어두운 면 (back = 등 가장자리의 재질), 그 사이 능선에 vein"""
    dist = K.edge_dist(set(cells))
    for (y, z), (g, u) in sorted(cells.items()):
        w = u * inner
        if dist[(y, z)] == 0 and (w > 0 or g > tip):
            v.put(y, z, 0.25, rim, lv(g, 1, nr - 1))
        elif dist[(y, z)] == 0 and back:
            v.put(y, z, t, back)
        else:
            v.put(y, z, t - (bevel if dist[(y, z)] == 0 else 0), plate, lv(g, *(light if w > split else dark)))
    if vein:
        for (y, z), (g, u) in cells.items():
            if line[0] < g < line[1] and dist[(y, z)] > 1 and split - 0.2 <= u * inner < split + 0.02:
                v.paint(y, z, vein, 0)
    return dist


def tri(y, z, ang, n, w):
    """(y, z) 에서 ang 도 (0 = 끝 쪽 · 90 = 등 쪽 · -90 = 날 쪽) 로 뻗는 뾰족한 세모 (길이 n · 밑변 w) 의 꼭짓점"""
    a = math.radians(ang)
    u, m = (math.cos(a), math.sin(a)), (-math.sin(a), math.cos(a))
    return [(y + m[0] * w / 2, z + m[1] * w / 2), (y + u[0] * n * 0.4 + m[0] * w * 0.32, z + u[1] * n * 0.4 + m[1] * w * 0.32), (y + u[0] * n, z + u[1] * n),
            (y + u[0] * n * 0.4 - m[0] * w * 0.32, z + u[1] * n * 0.4 - m[1] * w * 0.32), (y - m[0] * w / 2, z - m[1] * w / 2)]


def spike(v, y, z, ang, n, w, plate, rim, t=0.625, light=(6, 12), dark=(2, 7), over=True, nr=7):
    """깎은 가시 하나 (tri 꼴)"""
    a = math.radians(ang)
    return facets(v, tri(y, z, ang, n, w), (y, z), (y + math.cos(a) * n, z + math.sin(a) * n), plate, rim, t, light, dark, bevel=0.0, nr=nr, over=over,
                  edge=lambda yy, zz: math.hypot(yy + 0.5 - y, zz + 0.5 - z) > n * 0.45)


def along(pts, g, side=0.0):
    """꺾은선을 g (0 ~ 1) 만큼 따라간 자리와 나아가는 방향 (도 — 0 = 끝 쪽 · 90 = 등 쪽). side = 왼쪽 (K.band 의 u 가 양수인 쪽) 으로 비킨 칸 수"""
    segs = list(zip(pts[:-1], pts[1:]))
    lens = [math.hypot(b[0] - a[0], b[1] - a[1]) for a, b in segs]
    s = g * sum(lens)
    for (a, b), n in zip(segs, lens):
        if s <= n or (a, b) == segs[-1]:
            q = s / n
            u = ((b[0] - a[0]) / n, (b[1] - a[1]) / n)
            return a[0] + (b[0] - a[0]) * q + u[1] * side, a[1] + (b[1] - a[1]) * q - u[0] * side, math.degrees(math.atan2(u[1], u[0]))
        s -= n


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


def zs(z, sg):
    """오른쪽 (+z) 칸 번호 → sg 쪽 칸 번호 (가운데 선 대칭)"""
    return z if sg > 0 else -1 - z


# ------------------------------------------------------------ 일반 컨셉의 뼈대 (2026-12-30) — 면이 적은 표준 자루 · 덩이 · 손잡이

POLE = {"axe": (-11, 37, (-7, 7)), "lance": (-17, 28, (-7, 7)), "scythe": (-21, 42, (-8, 8)), "hammer": (-13, 13, (-5, 5)), "wand": (-13, 24, (-5, 5)), "scepter": (-11, 27, (-8, 8))}


def pole(v, k, wtype, top=None, rings=None, knob=None, t=1.0):
    """그 종류의 표준 자루: 감개 · 감개 위아래 고리 · 자루 끝 마디 (knob = 재질)"""
    y0, y1, w = POLE[wtype]
    y1 = y1 if top is None else top
    haft(v, k, y0, y1, rings=(w[0] - 1, w[1]) if rings is None else rings, wrap=w, t=t)
    v.rect(y0 - 3, y0, -2, 2, t + 0.25, knob or k.dark)
    v.rect(y0 - 4, y0 - 3, -1, 1, t, knob or k.dark)


def hilt(v, k, y0=-6, y1=3, knob=None, t=0.75):
    """검의 손잡이 + 네모난 자루 끝"""
    grip(v, k, y0, y1, t)
    v.rect(y0 - 4, y0, -2, 2, t + 0.375, knob or k.dark)
    v.rect(y0 - 5, y0 - 4, -1, 1, t + 0.125, knob or k.dark)


def hold(v, mat, bar):
    """방패의 손잡이와 받침"""
    v.rect(-3, 3, -1, 1, 0.0, mat, x0=-0.5, x1=0.5)
    for y in (-4, 3):
        v.rect(y, y + 1, -1, 1, 0.0, bar, x0=-0.5, x1=1.0)


def string(d, a, b, emit=2):
    """활시위 (빛나지 않는 실)"""
    d.box(-0.125, 0.125, -30.5, 30.5, 5.75, 6.05, K.flat_mat(a, b), emit, name="string", faces=("west", "east", "north", "south"))


def limb(sg, pts=((3.0, -3.4), (9.0, -7.6), (16.0, -7.8), (22.0, -3.8), (27.0, 2.4), (32.0, 6.4)), hws=(2.7, 3.3, 3.1, 2.5, 1.8, 0.5)):
    """활의 한 팔 (sg = 1 위 · -1 아래) → (꺾은선, K.band 칸). 등 (앞) 쪽 = u * sg > 0"""
    p = [(y * sg, z) for y, z in pts]
    return p, K.band(p, list(hws))


def block(v, y0, y1, z0, z1, x, mat, aux=0, cut=0.75, ends=0.0):
    """두꺼운 덩이 (망치 머리): 위아래 줄은 cut 만큼 얇게 깎고 양 끝 한 칸은 ends 만큼. aux = 단 또는 (y, z) → 단"""
    for y in range(y0, y1):
        for z in range(z0, z1):
            xx = x - (cut if y in (y0, y1 - 1) else 0.0) - (ends if z in (z0, z1 - 1) else 0.0)
            v.put(y, z, xx, mat, aux(y, z) if callable(aux) else aux)


# ------------------------------------------------------------ 아이콘 · 보기


def icon_maker(colors):
    """32×32 아이콘 — 그 컨셉의 색만 써서 또렷하게"""
    def icon(model, frame, d):
        keep = L.ICON_COLORS
        L.ICON_COLORS = colors
        try:
            return L.icon(model, frame, d)
        finally:
            L.ICON_COLORS = keep
    return icon


def preview(designs, icon, path, types, scale=8.0, cols=1):
    """옆 · 비스듬히 · 뒤 · 밤 · 아이콘"""
    from PIL import Image
    tiles = []
    for t in types:
        d = designs[t]()
        model, img, _, stats = L.build(d)
        fr = L.frames_of(model, img)
        s = scale / stats["k"] * 0.62  # (k 가 디자인마다 달라 같은 칸 크기로 보이게)
        ims = [L.render(model, fr[0], 90, 0, s), L.render(model, fr[3], 52, 16, s), L.render(model, fr[6], 125, 10, s), L.render(model, fr[6], 90, 0, s * 0.5, bg=(12, 13, 22))]
        ic = icon(model, fr[0], d).resize((128, 128), Image.NEAREST)
        bg = Image.new("RGBA", ic.size, (74, 76, 86, 255))
        bg.alpha_composite(ic)
        ims.append(bg.convert("RGB"))
        w, h = sum(i.width + 6 for i in ims) + 6, max(i.height for i in ims) + 8
        tile = Image.new("RGB", (w, h), (150, 190, 255))
        x = 4
        for im in ims:
            tile.paste(im, (x, 4))
            x += im.width + 6
        tiles.append(tile)
        print(t, "상자", stats["parts"], "면", stats["faces"], "크기", stats["lo"], stats["hi"])
    rows = [tiles[i:i + cols] for i in range(0, len(tiles), cols)]
    cw = [max(r[c].width for r in rows if c < len(r)) for c in range(min(cols, len(tiles)))]
    sheet = Image.new("RGB", (sum(cw) + 6 * (len(cw) - 1), sum(max(t.height for t in r) + 6 for r in rows)), (20, 20, 26))
    y = 0
    for r in rows:
        x = 0
        for c, t in enumerate(r):
            sheet.paste(t, (x, y))
            x += cw[c] + 6
        y += max(t.height for t in r) + 6
    sheet.save(path)
    print("preview", path, sheet.size)


def main(designs, icon):
    import argparse
    ap = argparse.ArgumentParser()
    ap.add_argument("--preview", required=True)
    ap.add_argument("--scale", type=float, default=8.0)
    ap.add_argument("--cols", type=int, default=1)
    ap.add_argument("types", nargs="*")
    a = ap.parse_args()
    preview(designs, icon, a.preview, a.types or list(designs), a.scale, a.cols)
