#!/usr/bin/env python3
"""갑옷 장식 (세트마다 — 이름의 느낌): 가시 · 뿔 · 엄니 · 털 · 깃 장식 · 날개 · 귀 · 왕관 · 불꽃 · 용암 금 · 고드름 · 결정 · 문장 (눈꽃 · 번개 · 눈 ·
별 · 클로버 · 해골 · 심장 · 이삭 · 물방울) · 룬 · 균열 · 금화 · 등딱지 무늬 · 산호 · 독침 꼬리 · 새싹 · 구름 · 이빨 · 나뭇결 · 돌 · 광맥 · 맥박 · 불티 · 진주 · 깃털 결.

각 함수: (ic, piece, a, M) — piece = helmet · chest · legs · boots, a = 부위 모양의 자리 (armor_shapes), M = 재료 · 색 표.
"""
import math
import random

import numpy as np

from armor_art import N, blank, ellipse, line, mirror, mix, poly, ramp, rect


def opaque(ic):
    return ic.mat >= 0


def top_y(ic, x):
    col = np.nonzero(ic.mat[:, int(x)] >= 0)[0]
    return int(col[0]) if len(col) else None


def _flip(points, axis=16.0):
    return [(2 * axis - 1 - x, y) for x, y in points]


# ------------------------------------------------------------------ 덧붙이는 판 (빛 계산)

def spikes(ic, piece, a, M, mat=None, big=False):
    mat = M["spike"] if mat is None else mat
    h = 5 if big else 4
    if piece == "helmet":
        for x, hh in ((12, h - 1), (16, h + 1), (20, h - 1)):
            ty = top_y(ic, x) or a["top"][1]
            ic.add(poly([(x - 1.5, ty + 2), (x + 1.5, ty + 2), (x, ty + 1 - hh)]), mat, "bevel", bevel=1.0)
    elif piece == "chest":
        for (sx, sy), s in ((a["shoulderL"], -1), (a["shoulderR"], 1)):
            for k, off in enumerate((-2, 2)):
                x = sx + off
                ty = top_y(ic, x) or sy
                ic.add(poly([(x - 1.5, ty + 2), (x + 1.5, ty + 2), (x + s * (1 + k), ty + 1 - h)]), mat, "bevel", bevel=1.0)
    elif piece == "legs":
        for kx, ky in (a["kneeL"], a["kneeR"]):
            ic.add(poly([(kx - 1.5, ky - 1), (kx + 1.5, ky - 1), (kx, ky - 1 - h)]), mat, "bevel", bevel=1.0)
    else:
        for cx, cy in (a["cuffB"], a["cuffF"]):
            for off in (-3, 3):
                ic.add(poly([(cx + off - 1.2, cy + 1), (cx + off + 1.2, cy + 1), (cx + off, cy - h + 1)]), mat, "bevel", bevel=1.0)


def _path_pixels(pts):
    out = []
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        n = int(max(abs(x1 - x0), abs(y1 - y0)) * 2) + 1
        for i in range(n + 1):
            t = i / n
            p = (int(round(x0 + (x1 - x0) * t)), int(round(y0 + (y1 - y0) * t)))
            if not out or out[-1] != p:
                out.append(p)
    return out


def thorns(ic, piece, a, M):
    """가시 덩굴: 판 위를 휘감는 붉은 덩굴 (1칸) + 3칸마다 위 · 아래로 번갈아 돋은 가시 (밝은 끝)"""
    plates = a["plates"]
    if piece == "helmet":
        paths = [[(6, 21), (9, 17), (13, 16), (16, 19), (19, 16), (23, 17), (26, 21)]]
    elif piece == "chest":
        paths = [[(9, 25), (11, 20), (15, 21), (18, 17), (22, 18), (23, 22)]]
    elif piece == "legs":
        paths = [[(9, 26), (10, 22), (13, 20), (12, 16)], [(22, 26), (21, 22), (18, 20), (19, 16)]]
    else:
        paths = [[(8, 23), (11, 20), (12, 15)], [(20, 21), (23, 18), (24, 13)]]
    vine_rgb = M["vine_rgb"]
    tip_rgb = M["thorn_rgb"]
    for pts in paths:
        pix = [(x, y) for x, y in _path_pixels(pts) if 0 <= x < N and 0 <= y < N and plates[y, x]]
        for x, y in pix:
            ic.emit[(x, y)] = vine_rgb
        for k, (x, y) in enumerate(pix):
            if k % 3 != 1:
                continue
            side = -1 if (k // 3) % 2 == 0 else 1
            q = (x, y + side)
            if plates[q[1], q[0]] and q not in pix:
                ic.emit[q] = tip_rgb
    spikes(ic, piece, a, M, M["spike"])


def horns(ic, piece, a, M):
    mat = M["horn"]
    if piece == "helmet":
        L = poly([(8, 12), (6, 13), (3, 9), (2, 4), (4, 2), (5, 6), (8, 9), (10, 10)])
        ic.add(L, mat, "bevel", bevel=1.3)
        ic.add(mirror(L), mat, "bevel", bevel=1.3)
    elif piece == "chest":
        for (sx, sy), s in ((a["shoulderL"], -1), (a["shoulderR"], 1)):
            pts = [(sx - 1, sy + 3), (sx + 2, sy + 3), (sx + s * 3, sy - 3), (sx + s * 4, sy - 5)]
            ic.add(poly(pts if s > 0 else [(2 * sx - x, y) for x, y in pts]), mat, "bevel", bevel=1.0)


def tusks(ic, piece, a, M):
    mat = M["bone"]
    if piece == "helmet":
        L = poly([(9, 22), (11, 23), (9, 26), (6, 26), (5, 23), (6, 25), (8, 24)])
        ic.add(L, mat, "bevel", bevel=1.0)
        ic.add(mirror(L), mat, "bevel", bevel=1.0)
    elif piece == "chest":
        for (sx, sy), s in ((a["shoulderL"], -1), (a["shoulderR"], 1)):
            pts = [(sx, sy + 2), (sx + s * 2, sy + 1), (sx + s * 4, sy - 2), (sx + s * 3, sy + 3)]
            ic.add(poly(pts), mat, "bevel", bevel=1.0)


def _tufted(mask, down=2, up=3):
    m = mask.copy()
    cols = np.nonzero(mask.any(axis=0))[0]
    for x in cols:
        ys = np.nonzero(mask[:, x])[0]
        if x % down == 0 and ys[-1] + 1 < N:
            m[ys[-1] + 1, x] = True
        if x % up == 0 and ys[0] - 1 >= 0:
            m[ys[0] - 1, x] = True
    return m


def fur(ic, piece, a, M):
    mat = M["fur"]
    if piece == "chest":
        ic.add(_tufted(ellipse(16, 7.8, 9.8, 2.6) & ~ellipse(16, 5.5, 3.3, 1.8)), mat, "cylh", c=(7.5, 3.2), soft=1.3)
        ic.add(ellipse(16, 5.6, 3.2, 1.7), M["inner_mat"], "flat", outline=False)
    elif piece == "helmet":
        ic.add(_tufted(rect(6, 21, 25, 23) & ellipse(16, 18, 11, 9)), mat, "cylh", c=(22, 2.4), soft=1.3)
    elif piece == "legs":
        ic.add(_tufted(rect(8, 3, 23, 5)), mat, "cylh", c=(4, 2.2), soft=1.3)
    else:
        for cx, cy in (a["cuffB"], a["cuffF"]):
            ic.add(_tufted(rect(cx - 4, cy - 1, cx + 4, cy + 1)), mat, "cylh", c=(cy, 2.2), soft=1.3)


def plume(ic, piece, a, M):
    if piece != "helmet":
        return
    tx, ty = a["top"]
    p = poly([(tx - 1, ty + 2), (tx + 1, ty - 1), (tx + 5, ty - 3), (tx + 10, ty - 1), (tx + 12, ty + 3), (tx + 9, ty + 1), (tx + 5, ty + 1), (tx + 2, ty + 3)])
    ic.add(p, M["plume"], "cloth", folds=(tx + 4, tx + 8))


def wings(ic, piece, a, M):
    mat = M["feather"]
    if piece == "helmet":
        L = poly([(7, 13), (2, 10), (1, 6), (4, 8), (3, 4), (6, 7), (6, 3), (8, 8), (9, 11)])
        ic.add(L, mat, "cloth", folds=(4, 6))
        ic.add(mirror(L), mat, "cloth", folds=(26, 28))
    elif piece == "boots":
        cx, cy = a["cuffB"]
        ic.add(poly([(cx + 3, cy + 4), (cx + 7, cy), (cx + 8, cy + 2), (cx + 6, cy + 3), (cx + 8, cy + 4), (cx + 5, cy + 6)]), mat, "cloth")
        cx, cy = a["cuffF"]
        ic.add(poly([(cx - 3, cy + 4), (cx - 7, cy), (cx - 8, cy + 2), (cx - 6, cy + 3), (cx - 8, cy + 4), (cx - 5, cy + 6)]), mat, "cloth")
    elif piece == "chest":
        for (sx, sy), s in ((a["shoulderL"], -1), (a["shoulderR"], 1)):
            pts = [(sx, sy + 3), (sx + s * 5, sy - 2), (sx + s * 6, sy + 1), (sx + s * 4, sy + 2), (sx + s * 6, sy + 4), (sx + s * 2, sy + 6)]
            ic.add(poly(pts), mat, "cloth")


def ears(ic, piece, a, M):
    if piece != "helmet":
        return
    L = poly([(9, 8), (8, 1), (13, 5)])
    ic.add(L, M["ear"], "cloth")
    ic.add(mirror(L), M["ear"], "cloth")
    ic.glow(poly([(9.6, 7), (9.2, 3), (11.6, 5.4)]), M["ear_inner"])
    ic.glow(mirror(poly([(9.6, 7), (9.2, 3), (11.6, 5.4)])), M["ear_inner"])


def crown(ic, piece, a, M):
    if piece != "helmet":
        return
    tx, ty = a["top"]
    y0, x0, x1 = a.get("crown", (ty + 3, 9, 22))
    ic.add(rect(x0, y0, x1, y0 + 1), M["gold"], "cylh", outline=True, c=(y0 + 0.5, 1.2))
    xs = [round(x0 + 1 + (x1 - x0 - 2) * i / 4) for i in range(5)]
    for x, hgt in zip(xs, (3, 4, 5, 4, 3)):
        ic.add(poly([(x - 1.2, y0), (x + 1.2, y0), (x, y0 - hgt)]), M["gold"], "bevel", bevel=1.0)
    for x in xs[1::2]:
        ic.glow(rect(x, y0 - 1, x, y0 - 1), M.get("crown_gem", (150, 230, 255)))


def flames(ic, piece, a, M, where=None):
    rng = random.Random(23 + len(piece))
    core, mid, edge, out = (255, 247, 190), (255, 196, 64), (250, 110, 30), (175, 40, 20)
    spots = []
    if piece == "helmet":
        tx, ty = a["top"]
        spots = [(tx - 4, ty + 3, 5), (tx, ty + 1, 7), (tx + 4, ty + 3, 5)]
    elif piece == "chest":
        for sx, sy in (a["shoulderL"], a["shoulderR"]):
            spots += [(sx - 2, sy + 2, 4), (sx + 1, sy + 1, 5)]
    elif piece == "legs":
        spots = [(11, 27, 4), (21, 27, 4)]
    else:
        for cx, cy in (a["cuffB"], a["cuffF"]):
            spots += [(cx - 2, cy + 1, 4), (cx + 2, cy, 5)]
    for x, y, hgt in spots:
        x, y = int(x), int(y)
        for k in range(hgt):
            w = max(0, int(round((hgt - k) / hgt * 1.6)))
            yy = y - k
            for dx in range(-w, w + 1):
                xx = x + dx + (1 if k > hgt * 0.6 and rng.random() < 0.4 else 0)
                if not (0 <= xx < N and 0 <= yy < N):
                    continue
                edge_px = abs(dx) == w or k == hgt - 1
                col = out if edge_px and w > 0 else (edge if k > hgt * 0.6 else (mid if abs(dx) >= w - 1 else core))
                ic.glow_any(rect(xx, yy, xx, yy), col, M["glow_mat"])


def lava(ic, piece, a, M):
    """판 위의 빛나는 금 (용암): 밝은 심 + 주황 테"""
    rng = random.Random(31 + len(piece) * 3)
    plates = a["plates"]
    ys, xs = np.nonzero(plates)
    if len(xs) == 0:
        return
    for _ in range(2 if piece in ("helmet", "boots") else 3):
        i = rng.randrange(len(xs))
        x, y = int(xs[i]), int(ys[i])
        for _ in range(rng.randint(4, 7)):
            if not plates[y, x]:
                break
            ic.glow(rect(x, y, x, y), M["lava_core"])
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                if 0 <= x + dx < N and 0 <= y + dy < N and plates[y + dy, x + dx] and (x + dx, y + dy) not in ic.emit:
                    ic.glow(rect(x + dx, y + dy, x + dx, y + dy), M["lava_edge"]) if rng.random() < 0.5 else None
            x += rng.choice((-1, 0, 1))
            y += rng.choice((1, 1, 0, -1))
            x = max(0, min(N - 1, x))
            y = max(0, min(N - 1, y))


def icicles(ic, piece, a, M):
    mat = M["ice"]
    spots = []
    if piece == "helmet":
        spots = [(9, 25, 3), (12, 26, 4), (20, 26, 4), (23, 25, 3)]
    elif piece == "chest":
        for sx, sy in (a["shoulderL"], a["shoulderR"]):
            spots += [(sx - 2, sy + 9, 3), (sx + 1, sy + 9, 4)]
    elif piece == "legs":
        spots = [(10, 13, 3), (13, 13, 2), (19, 13, 2), (22, 13, 3)]
    else:
        for cx, cy in (a["cuffB"], a["cuffF"]):
            spots += [(cx - 2, cy + 2, 3), (cx + 2, cy + 2, 2)]
    for x, y, hgt in spots:
        ic.add(poly([(x - 1, y), (x + 1, y), (x, y + hgt)]), mat, "bevel", bevel=0.8, lift=0.12)


def crystals(ic, piece, a, M):
    mat = M["crystal"]
    if piece == "helmet":
        tx, ty = a["top"]
        shards = [[(tx - 3, ty + 4), (tx - 1, ty - 1), (tx, ty + 4)], [(tx - 1, ty + 4), (tx + 1, ty - 4), (tx + 3, ty + 4)],
                  [(tx + 2, ty + 4), (tx + 4, ty), (tx + 5, ty + 4)]]
    elif piece == "chest":
        shards = []
        for sx, sy in (a["shoulderL"], a["shoulderR"]):
            shards += [[(sx - 2, sy + 3), (sx - 1, sy - 3), (sx + 1, sy + 3)], [(sx, sy + 3), (sx + 2, sy - 1), (sx + 3, sy + 3)]]
    elif piece == "legs":
        shards = [[(a["kneeL"][0] - 1, a["kneeL"][1]), (a["kneeL"][0], a["kneeL"][1] - 4), (a["kneeL"][0] + 1, a["kneeL"][1])],
                  [(a["kneeR"][0] - 1, a["kneeR"][1]), (a["kneeR"][0], a["kneeR"][1] - 4), (a["kneeR"][0] + 1, a["kneeR"][1])]]
    else:
        shards = []
        for cx, cy in (a["cuffB"], a["cuffF"]):
            shards += [[(cx - 3, cy + 1), (cx - 2, cy - 3), (cx - 1, cy + 1)], [(cx + 1, cy + 1), (cx + 2, cy - 2), (cx + 3, cy + 1)]]
    for pts in shards:
        m = poly(pts)
        ic.add(m, mat, "bevel", bevel=0.9, lift=0.1)
        # 면 나눔: 왼쪽 반은 밝게
        xs = [p[0] for p in pts]
        mid = sum(xs) / len(xs)
        ys, xx = np.nonzero(m)
        for x, y in zip(xx, ys):
            if x < mid - 0.3:
                ic.glow(rect(x, y, x, y), M["crystal_hi"])


# ------------------------------------------------------------------ 문장 (빛나는 작은 그림)

GLYPHS = {
    "snowflake": ["..#..", "#.#.#", ".###.", "#.#.#", "..#.."],
    "bolt": ["..##", ".##.", "####", ".##.", "##.."],
    "eye": [".###.", "#.#.#", ".###."],
    "star": ["..#..", ".###.", "#####", ".###.", "..#.."],
    "clover": [".#.#.", "##.##", "..#..", "##.##", ".#.#."],
    "skull": [".###.", "#.#.#", "#####", ".#.#."],
    "heart": [".#.#.", "#####", "#####", ".###.", "..#.."],
    "wheat": [".#.#.", "..#..", ".#.#.", "..#..", "..#.."],
    "drop": ["..#..", ".###.", "#####", ".###."],
    "rune1": ["#.#", ".#.", "#.#"],
    "rune2": ["##.", "#.#", ".##"],
    "rune3": ["#..", "###", "..#"],
    "sun": [".#.#.", "#####", "##.##", "#####", ".#.#."],
    # 2026-12-10 새 컨셉 열다섯의 문장 (타격 · 기예 · 토벌 · 신속 · 회피 · 시간 · 원소 · 치유 · 회복 · 결계 · 재물 · 사냥)
    "sword": ["..#..", "..#..", "..#..", ".###.", "..#.."],
    "burst": ["#.#.#", ".###.", "#####", ".###.", "#.#.#"],
    "crownlet": ["#.#.#", "#####", ".###."],
    "chevron": ["#.#..", ".#.#.", "..#.#", ".#.#.", "#.#.."],
    "moon": [".##..", "##...", "##...", "##...", ".##.."],
    "hourglass": ["#####", ".###.", "..#..", ".###.", "#####"],
    "flame": ["..#..", ".##..", ".###.", "#####", ".###."],
    "cross": ["..#..", "..#..", "#####", "..#..", "..#.."],
    "sprout": ["#...#", "##.##", ".###.", "..#..", "..#.."],
    "shield": ["#####", "#####", "#####", ".###.", "..#.."],
    "coin": [".###.", "#...#", "#.#.#", "#...#", ".###."],
    "arrow": ["..#..", ".###.", "#.#.#", "..#..", "..#.."],
}


def emblem(ic, cx, cy, name, rgb, halo=True):
    g = GLYPHS[name]
    hgt, wid = len(g), len(g[0])
    x0, y0 = int(cx - wid // 2), int(cy - hgt // 2)
    pts = [(x0 + i, y0 + j) for j, row in enumerate(g) for i, ch in enumerate(row) if ch == "#"]
    op = ic.mat >= 0
    if halo:
        dark = mix(rgb, (20, 10, 30), 0.78)
        for x, y in pts:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1)):
                q = (x + dx, y + dy)
                if q not in pts and 0 <= q[0] < N and 0 <= q[1] < N and op[q[1], q[0]] and q not in ic.emit:
                    ic.emit[q] = dark
    for x, y in pts:
        if 0 <= x < N and 0 <= y < N and op[y, x]:
            ic.emit[(x, y)] = rgb


def emblem_at(ic, piece, a, name, rgb):
    if piece == "chest":
        emblem(ic, a["center"][0], a["center"][1] + 1, name, rgb)
    elif piece == "helmet":
        pass
    elif piece == "legs":
        emblem(ic, a["kneeL"][0], a["kneeL"][1] + 5, name if name not in ("skull",) else "rune1", rgb, halo=True) if name in ("rune1", "rune2", "rune3") else None
    elif piece == "boots":
        pass


RUNE_SPOTS = {"helmet": [(10, 20), (22, 20)], "chest": [(11, 15), (21, 15), (16, 22)], "legs": [(11, 22), (21, 22)], "boots": [(10, 17), (22, 15)]}


def runes(ic, piece, a, M):
    rgb = M["rune_rgb"]
    names = ["rune1", "rune2", "rune3"]
    for i, (x, y) in enumerate(a.get("spots", RUNE_SPOTS[piece])):
        emblem(ic, x, y, names[i % 3], rgb, halo=False)


def cracks(ic, piece, a, M):
    rng = random.Random(41 + len(piece))
    plates = a["plates"]
    ys, xs = np.nonzero(plates)
    if len(xs) == 0:
        return
    for _ in range(2 if piece in ("helmet", "boots") else 3):
        i = rng.randrange(len(xs))
        x, y = int(xs[i]), int(ys[i])
        for step in range(rng.randint(4, 7)):
            if not plates[y, x]:
                break
            ic.glow(rect(x, y, x, y), M["crack_rgb"] if step % 3 else M["crack_hi"])
            x += rng.choice((-1, 1, 0))
            y += rng.choice((1, -1))
            x, y = max(0, min(N - 1, x)), max(0, min(N - 1, y))


def coins(ic, piece, a, M):
    gold = M["gold"]
    spots = {"helmet": [], "chest": [(11, 27), (16, 28), (21, 27)], "legs": [(10, 8), (13, 9), (19, 9), (22, 8)], "boots": []}[piece]
    for x, y in spots:
        ic.add(ellipse(x + 0.5, y + 0.5, 1.6, 1.6), gold, "dome", c=(x + 0.2, y + 0.2, 1.8, 1.8))


def shell(ic, piece, a, M):
    """거북 등딱지: 판 위의 육각 무늬 (어두운 선)"""
    plates = a["plates"]
    dark = M["shell_line"]
    for y in range(N):
        for x in range(N):
            if not plates[y, x]:
                continue
            row = y // 5
            xo = (x + (3 if row % 2 else 0)) % 6
            if (y % 5 == 0 and xo in (1, 2, 3, 4)) or (xo == 0 and y % 5 in (1, 2, 3)):
                ic.emit[(x, y)] = dark


def coral(ic, piece, a, M):
    mat = M["coral"]
    if piece == "helmet":
        tx, ty = a["top"]
        branches = [[(tx, ty + 3), (tx, ty - 3)], [(tx, ty), (tx - 3, ty - 3)], [(tx, ty + 1), (tx + 3, ty - 2)], [(tx - 6, ty + 6), (tx - 7, ty + 1)],
                    [(tx + 6, ty + 6), (tx + 7, ty + 2)]]
    elif piece == "chest":
        branches = []
        for sx, sy in (a["shoulderL"], a["shoulderR"]):
            branches += [[(sx, sy + 2), (sx, sy - 3)], [(sx, sy), (sx - 2, sy - 2)], [(sx, sy + 1), (sx + 2, sy - 2)]]
    else:
        return
    m = blank()
    for b in branches:
        m |= line(b, 1)
    ic.add(m, mat, "flat", outline=False)
    for b in branches:
        x, y = b[-1]
        ic.glow(rect(int(x), int(y), int(x), int(y)), M["coral_tip"])


def stinger(ic, piece, a, M):
    if piece != "helmet":
        return
    seg = M["carapace"]
    for (x, y, r) in ((25, 20, 2.4), (26, 15, 2.2), (25, 10, 2.0), (22, 6, 1.9), (18, 4, 1.7)):
        ic.add(ellipse(x, y, r, r), seg, "dome", c=(x - 0.3, y - 0.3, r + 0.4, r + 0.4))
    ic.add(poly([(17, 3), (13, 2), (15, 6)]), M["venom_mat"], "bevel", bevel=0.8)
    ic.glow(rect(14, 3, 14, 3), M["venom_rgb"])


def leaves(ic, piece, a, M):
    mat = M["leaf"]
    if piece == "helmet":
        tx, ty = a["top"]
        ic.add(line([(tx, ty + 3), (tx, ty - 2)], 1), M["stem"], "flat", outline=False)
        ic.add(poly([(tx, ty - 1), (tx - 5, ty - 4), (tx - 2, ty)]), mat, "cloth")
        ic.add(poly([(tx, ty - 1), (tx + 5, ty - 5), (tx + 2, ty + 1)]), mat, "cloth")
    elif piece == "chest":
        for (sx, sy), s in ((a["shoulderL"], -1), (a["shoulderR"], 1)):
            ic.add(poly([(sx, sy + 2), (sx + s * 4, sy - 3), (sx + s * 1, sy - 1)]), mat, "cloth")
    elif piece == "boots":
        for cx, cy in (a["cuffB"], a["cuffF"]):
            ic.add(poly([(cx + 2, cy), (cx + 6, cy - 3), (cx + 3, cy + 1)]), mat, "cloth")


def clouds(ic, piece, a, M):
    mat = M["cloud"]
    if piece == "chest":
        for sx, sy in (a["shoulderL"], a["shoulderR"]):
            ic.add(ellipse(sx - 1.5, sy + 2, 2.6, 2.0) | ellipse(sx + 1.5, sy + 1.5, 2.8, 2.4) | ellipse(sx + 0.5, sy + 3.5, 3.2, 1.8), mat, "cloth", soft=1.4)
    elif piece == "helmet":
        ic.add(ellipse(9, 23, 3, 2) | ellipse(12, 24, 3, 2) | ellipse(20, 24, 3, 2) | ellipse(23, 23, 3, 2), mat, "cloth", soft=1.4)
    elif piece == "boots":
        for cx, cy in (a["cuffB"], a["cuffF"]):
            ic.add(ellipse(cx - 2, cy + 1, 2.4, 1.8) | ellipse(cx + 2, cy + 1, 2.6, 2.0), mat, "cloth", soft=1.4)
    elif piece == "legs":
        ic.add(ellipse(10, 27, 2.6, 1.6) | ellipse(13, 27.5, 2.4, 1.5) | ellipse(19, 27.5, 2.4, 1.5) | ellipse(22, 27, 2.6, 1.6), mat, "cloth", soft=1.4)


def teeth(ic, piece, a, M):
    white = M["tooth_rgb"]
    if piece == "helmet":
        fx, fy = a["face"]
        for x in range(fx - 5, fx + 6, 2):
            ic.glow(rect(x, fy + 3, x, fy + 4), white)
            ic.glow(rect(x + 1, fy - 1, x + 1, fy), white)
    elif piece == "chest":
        for x in range(10, 23, 2):
            ic.glow(rect(x, 18, x, 19) | rect(x + 1, 18, x + 1, 18), white)


def bark(ic, piece, a, M):
    plates = a["plates"]
    rng = random.Random(53 + len(piece))
    for x0 in range(5, 28, 3):
        x = x0 + rng.choice((0, 1))
        for y in range(N):
            if plates[y, x] and rng.random() < 0.8:
                ic.emit.setdefault((x, y), M["grain"])
            if rng.random() < 0.25:
                x += rng.choice((-1, 1))
                x = max(0, min(N - 1, x))


def stone(ic, piece, a, M):
    plates = a["plates"]
    rng = random.Random(61 + len(piece))
    ys, xs = np.nonzero(plates)
    for x, y in zip(xs, ys):
        r = rng.random()
        if r < 0.08:
            ic.emit.setdefault((int(x), int(y)), M["speck_dark"])
        elif r < 0.14:
            ic.emit.setdefault((int(x), int(y)), M["speck_light"])


def veins(ic, piece, a, M, key="vein"):
    rng = random.Random(71 + len(piece) + len(key))
    plates = a["plates"]
    ys, xs = np.nonzero(plates)
    if len(xs) == 0:
        return
    for _ in range(3 if piece == "chest" else 2):
        i = rng.randrange(len(xs))
        x, y = int(xs[i]), int(ys[i])
        for step in range(rng.randint(5, 9)):
            if not plates[y, x]:
                break
            ic.emit[(x, y)] = M[key + "_hi"] if step % 4 == 0 else M[key]
            x += rng.choice((1, 1, 0, -1))
            y += rng.choice((1, 0, -1))
            x, y = max(0, min(N - 1, x)), max(0, min(N - 1, y))


def embers(ic, piece, a, M):
    rng = random.Random(83 + len(piece))
    plates = a["plates"]
    ys, xs = np.nonzero(plates)
    for x, y in zip(xs, ys):
        if rng.random() < 0.06:
            ic.emit[(int(x), int(y))] = rng.choice(((255, 160, 50), (255, 110, 30), (255, 220, 120)))


PEARL_BAND = {"helmet": (12, 8, 23), "chest": (8, 10, 22), "legs": (6, 9, 22), "boots": (12, 7, 13)}


def pearls(ic, piece, a, M):
    """진주 줄: 띠를 따라 두 칸마다 진주 (밝은 칸 + 아래 그림자) — 가운데 보석 자리는 비움"""
    y, x0, x1 = a.get("band", PEARL_BAND[piece])
    op = ic.mat >= 0
    rows = [(a.get("band", PEARL_BAND[piece]))]
    if piece == "boots":
        cy = a["cuffB"][1]
        rows.append((cy, a["cuffB"][0] - 3, a["cuffB"][0] + 3))
    for y, x0, x1 in rows:
        for x in range(int(x0), int(x1) + 1, 2):
            if piece != "boots" and 14 <= x <= 18:
                continue
            if 0 <= y < N and op[y, x]:
                ic.emit[(x, y)] = (252, 248, 240)
                if y + 1 < N and op[y + 1, x] and (x, y + 1) not in ic.emit:
                    ic.emit[(x, y + 1)] = (170, 176, 196)


def feathers(ic, piece, a, M):
    """천 위의 깃털 결 (밝은 사선)"""
    plates = a["plates"]
    for y in range(N):
        for x in range(N):
            if plates[y, x] and (x + y * 2) % 7 == 0 and y % 3 != 0:
                ic.emit.setdefault((x, y), M["feather_line"])


def stars(ic, piece, a, M):
    rng = random.Random(97 + len(piece))
    plates = a["plates"]
    ys, xs = np.nonzero(plates)
    for x, y in zip(xs, ys):
        r = rng.random()
        if r < 0.035:
            ic.emit[(int(x), int(y))] = (255, 255, 255)
        elif r < 0.07:
            ic.emit[(int(x), int(y))] = M["star_dim"]


def pulse(ic, piece, a, M):
    veins(ic, piece, a, M, key="pulse")


def drops(ic, piece, a, M):
    rgb = M["drop_rgb"]
    spots = {"helmet": [(20, 6)], "chest": [(11, 15), (21, 17)], "legs": [(11, 15), (21, 19)], "boots": [(10, 17), (22, 14)]}[piece]
    for x, y in spots:
        emblem(ic, x, y, "drop", rgb, halo=True)


def wheat(ic, piece, a, M):
    if piece == "helmet":
        emblem(ic, 9, 7, "wheat", M["gold_rgb"], halo=True)
        emblem(ic, 23, 7, "wheat", M["gold_rgb"], halo=True)
    elif piece == "legs":
        emblem(ic, 11, 20, "wheat", M["gold_rgb"], halo=True)
        emblem(ic, 21, 20, "wheat", M["gold_rgb"], halo=True)


MOTIFS = {
    "spikes": spikes, "thorns": thorns, "horns": horns, "tusks": tusks, "fur": fur, "plume": plume, "wings": wings, "ears": ears, "crown": crown,
    "flames": flames, "lava": lava, "icicles": icicles, "crystals": crystals, "runes": runes, "cracks": cracks, "coins": coins, "shell": shell,
    "coral": coral, "stinger": stinger, "leaves": leaves, "clouds": clouds, "teeth": teeth, "bark": bark, "stone": stone, "veins": veins,
    "embers": embers, "pearls": pearls, "feathers": feathers, "stars": stars, "pulse": pulse, "drops": drops, "wheat": wheat,
}
