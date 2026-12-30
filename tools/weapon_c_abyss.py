#!/usr/bin/env python3
"""심해 무기 (영웅 · 30 ~ 40렙) — 컨셉 무기 새 디자인 1번 (2026-12-29, 사용자 "무기 디자인 새로 하나 씩 뽑자").

디자인 — 「크라켄의 눈」: 크라켄과 거대 웜의 재료로 벼린 무기라 무기가 살아 있다.
  · **크라켄의 눈** — 어느 종류든 한가운데에 호박빛 눈. 세로로 찢어진 눈동자가 곁눈질을 하고 가끔 깜빡인다 (12장 움직이는 그림).
  · **청록 판 + 밝은 테** — 밑동은 심해의 검푸른 색, 날 · 끝으로 갈수록 밝은 청록. 날의 빛은 끝에서 눈으로 **빨려 든다** (주옵션 = 흡혈).
  · **촉수** — 보랏빛 살갗에 살구빛 빨판. 코등이 · 활대 · 지팡이 머리를 감는다.
  · **초롱 (아귀의 등불) 과 사슬** — 자루 끝에 매단 푸른 등불.
  종류마다: 검 = 등지느러미 큰칼 · 단검 = 크라켄 부리 · 도끼 = 부서지는 파도 · 망치 = 닻 · 창 = 삼지창 · 낫 = 아귀 지느러미 · 활 = 두 촉수 · 방패 = 이빨 두른 큰 눈 ·
  완드 = 촉수 갈고리에 매달린 등불 · 홀 = 해파리.
방식 = 레바테인 5판 (tools/weapon_laevateinn.py — 굵은 칸 · 넓은 면 + 밝은 테 · 그라데이션 · 12장 움직이는 빛). 불꽃 판 · 잔무늬 · 무지개 없음, 손잡이는 짧고 날은 크게.

  python3 tools/weapon_c_abyss.py --preview out.png [종류 …]   # 옆 · 비스듬히 · 뒤 · 밤 · 아이콘 (확인용)
  python3 tools/weapon_concept_art.py                          # 게임 파일로 (그 도구의 STYLES["abyss"])
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_job_kit as K  # noqa: E402
import weapon_laevateinn as L  # noqa: E402
from weapon_job_kit import _hx, _rgba, _steps, flow, glass, grad, lv, metal, pulse  # noqa: E402

# ------------------------------------------------------------ 색 · 재질

HULL = metal("hull", "#070d14", "#111e28", "#1e3442", "#345769", "#6799a4")  # 검푸른 껍데기 (등 · 고리 · 뼈대)
ABYSS = grad("abyss", 14, "#031019", "#05222f", "#083c50", "#0c5f76", "#14889c", "#2bb7c0", "#74e4de", emit=4)  # 청록 판 (움직이지 않음 — 12장짜리 그림은 테 · 눈 · 빛 줄에만: tools/weapon_cards.py)
RIM = grad("rim", 7, "#2cc4c8", "#6fe8e0", "#aef9ee", "#dcfff8", emit=13, edge=False)  # 밝은 테 (날 — 맨 끝도 흰색까지 가지 않음: 게임의 그늘에서 잿빛으로 보였음)
GLOW = flow("glow", "#0a6b80", "#16b2c0", "#54ecdf", "#b6fff2", "#ffffff", lam=18, down=True, noise=0.15)  # 눈으로 빨려 드는 빛
VEIN = flow("vein", "#0a6b80", "#12a0b0", "#36d6d0", "#8df6ea", lam=16, down=True, noise=0.12)  # 굽은 날의 빛 줄 (흰빛까지 가지 않음 — 계단진 줄이 점선처럼 보이지 않게)
SPOT = pulse("spot", "#0c7c8e", "#1fc0c8", "#7cf6e8", "#e6fffa", lo=0.2)  # 심해어의 빛점
LAMP = pulse("lamp", "#0b7f92", "#18b0bc", "#3fdcd4", "#8ff6ea", "#dcfffa", lo=0.4, hi=3.0)  # 초롱 (속까지 희면 햇빛 아래에서 빈 네모로 보임)
SKIN = grad("skin", 10, "#1a1030", "#2e1f52", "#4a357c", "#6b50a6", "#9274cc", "#bd9fe8", emit=2)  # 촉수의 살갗
SUCK = metal("sucker", "#94656a", "#cf9d92", "#f3cfba", "#ffeadb", "#fffaf2")  # 빨판
FANG = grad("fang", 8, "#6b6146", "#9f9368", "#d2c69a", "#f0e8cc", "#fffdf4", emit=2)  # 거대 웜의 송곳니
WEB = glass("web", 8, "#0a4658", "#11788a", "#23b0b8", "#7eeae2", emit=7, a0=120, a1=215, sheen=0)  # 지느러미 막
EYE = _hx("#3d0f02", "#8a2f05", "#d86410", "#ff9a2c", "#ffcb5e", "#fff3c4")
PUPIL = _hx("#0a0306", "#1e0803")
LID = _hx("#0b141e", "#162734", "#2a4859")


# ------------------------------------------------------------ 크라켄의 눈

EYE_ART = {  # 눈알이 보이는 칸 (위에서 아래)
    "l": ["...####...", ".########.", "##########", "##########", ".########.", "...####..."],
    "m": ["..####..", "########", "########", "..####.."],
    "s": [".####.", "######", "######", ".####."],
    "xl": [".....######.....", "...##########...", ".##############.", "################", "################", ".##############.", "...##########...", ".....######....."],
}


def eye_mat(yc, zc, h, w, pw=1.0, still=False):
    """호박빛 눈알 (가운데 (yc, zc) · 높이 h · 폭 w 칸 · 눈동자 반폭 pw): 12장 동안 가운데 → 앞 (-z) 곁눈질 → 깜빡"""
    look = [0, 0, 0, 0, -1, -1, -1, 0, 0, 0, 0, 0]
    shut = [9, 9, 9, 9, 9, 9, 9, 9, 9, 1, 0, 1]  # 가운데에서 이 줄보다 먼 줄은 감김
    ph = h / 2.0 - 0.9  # 눈동자 반높이 (위아래에 홍채가 남게 — 세로로 뾰족한 눈동자)

    def fn(c):
        f = c.frame
        sy = c.y + 0.5 - yc
        dy = np.abs(sy)
        dz = c.z + 0.5 - zc - (0 if still else look[f])
        az = np.abs(dz)
        r = np.maximum(az - pw + 0.5, 0) / (w / 2.0 - pw) + 0.12 * (dy / (h / 2.0)) ** 2
        idx = np.where(r < 0.34, 4, np.where(r < 0.62, 3, np.where(r < 0.86, 2, 1)))
        idx = np.where((dy > h / 2.0 - 1.0) & (idx > 2), idx - 1, idx)
        out = EYE[idx].copy()
        slit = (az < pw) & (dy < ph)
        out[slit] = PUPIL[0]
        glint = (np.abs(dz + pw + 0.5) < 0.5) & (sy > 0.6) & (sy < 1.6)
        out[glint] = EYE[5]
        if not still:
            closed = dy > shut[f]
            out[closed] = LID[1]
            if shut[f] == 0:
                out[(dy < 1.0) & (sy < 0)] = LID[2]
        if not c.flat:  # 볼록한 단의 옆면: 같은 색의 그늘 (눈동자 위에 홍채 색 줄이 생기지 않게)
            out = out * {"up": 1.0, "north": 0.9, "south": 0.72, "down": 0.6}[c.face]
        return _rgba(out)

    return K.Mat("eye", fn, 12, anim=not still)


def eye(v, yc, zc, size="l", t=2.0, lid=None, pw=1.0, still=False, x0=None):
    """눈: 눈알 (가운데로 갈수록 볼록) + 둘레의 눈꺼풀 (lid = 재질, 없으면 껍데기). x0 를 주면 그쪽 (방패 앞) 에만 볼록 → 찬 칸"""
    art = EYE_ART[size]
    h, w = len(art), len(art[0])
    y_top, z0 = int(yc + h / 2) - 1, int(zc - w / 2)
    mat = eye_mat(yc, zc, h, w, pw, still)
    ball = {(y_top - r, z0 + c) for r, line in enumerate(art) for c, ch in enumerate(line) if ch == "#"}
    ring = {(y + dy, z + dz) for y, z in ball for dy, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))} - ball
    lid = lid or BROW
    for y, z in ring:
        up = y + 0.5 > yc
        if x0 is None:
            v.put(y, z, t + (0.375 if up else 0.125), lid)
        else:
            v.put(y, z, 0, lid, x0=x0, x1=x0 + t + (0.375 if up else 0.125))
    for y, z in ball:
        k = min(1.0, math.hypot((y + 0.5 - yc) / (h / 2.0), (z + 0.5 - zc) / (w / 2.0)))
        tt = t - 0.125 + 0.5 * (1 - k * k)
        if x0 is None:
            v.put(y, z, tt, mat)
        else:
            v.put(y, z, 0, mat, x0=x0, x1=x0 + tt)
    return ball | ring


# ------------------------------------------------------------ 촉수 · 지느러미 · 초롱


def tentacle(v, pts, hws, inner=1, t0=1.125, t1=0.5, every=3.0, lo=2, hi=8, x=0.0, suck=True):
    """촉수: pts 를 따라 가늘어지는 띠 (바깥 = 보랏빛 살갗 · 안쪽 (inner 부호) = 빨판이 every 칸마다)"""
    cells = K.band(pts, hws)
    total = sum(math.hypot(b[0] - a[0], b[1] - a[1]) for a, b in zip(pts[:-1], pts[1:]))
    S = set(cells)
    near = ((1, 0), (-1, 0), (0, 1), (0, -1))
    for (y, z), (g, u) in sorted(cells.items()):
        edge = any((y + a, z + b) not in S for a, b in near)
        s = g * total
        t = t0 + (t1 - t0) * g
        if suck and edge and u * inner > 0.15 and g < 0.93:
            if (s % every) < every * 0.5:
                v.put(y, z, t + 0.25, SUCK, x=x)
            else:
                v.put(y, z, t - 0.125, SKIN, lv(g, lo + 1, hi), x=x)
        else:
            v.put(y, z, t, SKIN, lv(0.45 * g + 0.6 * max(0.0, -u * inner), lo, hi), x=x)
    return cells


def fin(v, root, tips, t=0.25, dip=0.42, ray=0.625):
    """지느러미: root = 살이 나오는 자리들, tips = 살 끝들 — 살 사이는 가장자리가 움푹한 비치는 막"""
    for i in range(len(tips) - 1):
        a, b, ra, rb = np.array(tips[i], float), np.array(tips[i + 1], float), np.array(root[i], float), np.array(root[i + 1], float)
        mid = (a + b) / 2 + ((ra + rb) / 2 - (a + b) / 2) * dip
        poly = [tuple(ra), tuple(a), tuple((a + mid) / 2 + ((ra + rb) / 2 - mid) * 0.1), tuple(mid), tuple((b + mid) / 2 + ((ra + rb) / 2 - mid) * 0.1), tuple(b), tuple(rb)]
        for y, z in L.raster(poly):
            if not v.has(y, z):
                d = math.hypot(y - (ra[0] + rb[0]) / 2, z - (ra[1] + rb[1]) / 2)
                v.put(y, z, t, WEB, lv(d / 9.0, 1, 6))
    for r, p in zip(root, tips):
        cells = K.line_cells((int(round(r[0])), int(round(r[1]))), (int(round(p[0])), int(round(p[1]))))
        for i, (y, z) in enumerate(cells):
            g = i / max(1, len(cells) - 1)
            if g > 0.8:
                v.put(y, z, 0.375, RIM, lv(g, 3, 6))
            else:
                v.put(y, z, ray - 0.2 * g, HULL if g < 0.35 else ABYSS, 0 if g < 0.35 else lv(g, 5, 12))


def spots(v, cells, t):
    """심해어의 빛점: [(y, z)] 두 칸짜리 점들 — 끝에서 눈 쪽으로 차례로 밝아짐"""
    for i, (y, z) in enumerate(cells):
        v.put(y, z, t, SPOT, (i * 2) % 12)


def lantern(v, y_top, cz=0, t=1.0):
    """초롱: 껍데기 갓 · 빛나는 속 · 아래 뾰족 → 바로 아래 줄"""
    v.stamp(y_top, cz - 2, [".HH.", "HHHH", "HLLH", "HLLH", "HHHH", ".RR."], {"H": (HULL, t), "L": (LAMP, t + 0.125), "R": (RIM, t - 0.375, 5)})
    v.put(y_top - 2, cz - 1, t + 0.125, RIM, 5)
    return y_top - 6


def grip(v, y0, y1, t=0.75):
    """손잡이: 촉수를 감은 듯 보랏빛 끈 · 껍데기 고리"""
    K.grip(v, y0, y1, HULL_DARK, SKIN, HULL, t, 3, 6)


BROW = metal("brow", "#0b141e", "#1b3140", "#2f5266", "#4d7f92", "#7fb4c0")  # 눈꺼풀 (껍데기보다 한 단 밝음)
HULL_DARK = metal("hulldark", "#070b11", "#0f1922", "#1a2a36", "#2c4654", "#486c7a")


def claw(v, cells, inner=1, ts=0.875, spine=1, core=True, lo=1, hi=12, dark=0.55):
    """굽은 외날 (K.band 의 칸들): 안쪽 (inner 부호) 가장자리 = 밝은 날, 바깥 = 껍데기 등 (끝 쪽은 청록), 등 안쪽 한 줄 = 눈으로 빨려 드는 빛"""
    S = set(cells)
    near = ((1, 0), (-1, 0), (0, 1), (0, -1))

    def bfs(seed):
        dist, todo, i = {c: 0 for c in seed}, list(seed), 0
        while i < len(todo):
            c = todo[i]
            i += 1
            for dy, dz in near:
                n = (c[0] + dy, c[1] + dz)
                if n in S and n not in dist:
                    dist[n] = dist[c] + 1
                    todo.append(n)
        return dist

    edge = [c for c in sorted(S) if any((c[0] + dy, c[1] + dz) not in S for dy, dz in near)]
    di = bfs([c for c in edge if cells[c][1] * inner > 0])
    do = bfs([c for c in edge if cells[c][1] * inner <= 0])
    for c in sorted(S):
        g = cells[c][0]
        i, o = di.get(c, 9), do.get(c, 9)
        if i == 0 and o == 0:
            v.put(c[0], c[1], ts - 0.5, RIM, 6)
        elif i == 0:
            v.put(c[0], c[1], 0.25, RIM, lv(g, 2, 6))
        elif o < spine:
            v.put(c[0], c[1], ts, HULL if g < dark else ABYSS, 0 if g < dark else lv(g, 3, hi))
        elif core and o == spine and i >= 2:
            v.put(c[0], c[1], ts - 0.375, VEIN, 0)
        else:
            v.put(c[0], c[1], ts - (0.375 if i == 1 else 0.125), ABYSS, lv(0.55 * g + 0.5 * (o / max(1, i + o)), lo, hi))


def coil(v, y0, y1, turns, R=1.75, w0=1.0, w1=0.55, phase=0.0, lo=3, hi=8, zc=0.0, xc=0.0):
    """자루 (두 칸 폭) 를 감아 오르는 촉수 — 위로 갈수록 가늘고 밝음. 빨판은 아래쪽 가장자리에"""
    n = y1 - y0
    per = 10
    for i in range(n * per):
        g = i / float(n * per)
        th = 2 * math.pi * (turns * g + phase)
        w = w0 + (w1 - w0) * g
        cz, cx = zc + R * math.sin(th), xc + R * math.cos(th)
        y = y0 + i // per
        for z in range(int(math.floor(cz - w)), int(math.ceil(cz + w))):
            if abs(z + 0.5 - cz) > w:
                continue
            s = int(g * n * 1.4) % 3 == 0 and z + 0.5 < cz
            v.put(y, z, 0, SUCK if s else SKIN, 0 if s else lv(0.35 + 0.5 * g + 0.25 * math.cos(th), lo, hi), x0=cx - w * 0.8, x1=cx + w * 0.8)


def fang(v, y, z, n, up=True, w=2, side=0, t=0.75, lo=2):
    """송곳니: 폭 w 칸에서 시작해 n 줄 동안 뾰족해짐 (side = 끝이 쏠리는 쪽)"""
    for k in range(n):
        yy = y + k if up else y - k
        g = (k + 1) / float(n)
        ww = w if k < n * 0.45 else max(1, w - 1)
        z0 = z + (w - ww if side > 0 else 0)
        for zz in range(z0, z0 + ww):
            v.put(yy, zz, max(0.25, t * (1 - 0.7 * k / n)), FANG, lv(g, lo, 7))


def spire(v, y, n, up=False, t=0.75):
    """자루 끝의 송곳니 못 (두 칸 폭)"""
    K.spike_y(v, y, n, lambda g: (FANG, lv(g, 2, 7)), up=up, t=t)


def haft(v, y0, y1, rings=(), wrap=None, t=1.0):
    """긴 자루: 껍데기 + 감개 (보랏빛 끈) + 고리"""
    K.haft(v, y0, y1, HULL_DARK, HULL, rings=rings, wrap=wrap, cord=SKIN, n=6, t=t)


# ------------------------------------------------------------ 검


def sword():
    """검 — 등지느러미 큰칼. 넓은 청록 날의 끝이 앞으로 기울어 뾰족하고, 등에는 비치는 지느러미. 날 가운데의 빛이 코등이의 큰 눈으로 빨려 든다. 양쪽 촉수 코등이, 자루 끝 초롱"""
    d = L.Design("sword", "sword_transcend_lv0", "심해 검")
    v = d.vox
    y0, y1 = 11, 58
    front = [(11, -4), (15, -6), (22, -7), (34, -8), (45, -8), (51, -7), (55, -6), (58, -5)]
    rear = [(11, 3), (38, 3), (42, 2), (46, 0), (50, -2), (54, -4), (58, -5)]

    def at(path, y):
        for (ya, za), (yb, zb) in zip(path[:-1], path[1:]):
            if ya <= y <= yb:
                return za + (zb - za) * (y - ya) / float(yb - ya)
        return path[-1][1]

    fin(v, [(14, 2), (22, 2), (31, 2), (39, 2)], [(12, 8), (24, 11), (35, 11), (47, 6)])
    for y in range(y0, y1):
        a = int(round(at(front, y)))
        b = max(a + 1, int(round(at(rear, y + 0.5))))
        g, w = (y - y0) / (y1 - 1.0 - y0), b - a
        for z in range(a, b):
            j, i = z - a, b - 1 - z
            if w == 1:
                v.put(y, z, 0.5, RIM, 6)
            elif j == 0:
                v.put(y, z, 0.25, RIM, lv(g, 2, 6))
            elif i == 0:
                v.put(y, z, 1.0, HULL if g < 0.6 else ABYSS, 0 if g < 0.6 else lv(g, 3, 13))
            elif i == 1 and w >= 4:
                v.put(y, z, 1.125, HULL if g < 0.6 else ABYSS, 0 if g < 0.6 else lv(g, 2, 12))
            elif i == 2 and w >= 5:
                v.put(y, z, 0.625, GLOW, 0)
            else:
                across = 1.0 - (j - 1) / max(1, w - 4)
                v.put(y, z, 0.5 if j == 1 else 0.875, ABYSS, lv(0.62 * g + 0.45 * across, 2, 12))
    spots(v, [(y, -2) for y in (17, 22, 27, 32, 37, 42)], 1.0)
    # 코등이: 눈 + 촉수 둘
    tentacle(v, [(6.0, -5.0), (4.6, -8.5), (5.4, -12.4), (9.2, -14.6), (13.2, -13.4), (14.2, -10.6), (12.0, -9.0)], [2.6, 2.5, 2.2, 1.8, 1.5, 1.2, 0.7], inner=-1)
    tentacle(v, [(6.0, 5.0), (7.0, 8.4), (5.0, 11.8), (0.8, 12.4), (-2.2, 10.0), (-0.8, 7.8)], [2.5, 2.3, 2.0, 1.6, 1.2, 0.7], inner=-1)
    v.rect(9, 12, -4, 3, 1.25, HULL)
    v.rect(9, 12, 0, 1, 1.375, GLOW, 1)
    for z, n in ((-6, 4), (5, 4)):  # 눈 위의 송곳니
        for k in range(n):
            v.rect(9 + k, 10 + k, z if k < n - 1 else z, z + (2 if k < 2 else 1) if z < 0 else z + 1, 0.875 - 0.125 * k, FANG, 3 + k)
            if z > 0 and k < 2:
                v.put(9 + k, z - 1, 0.875, FANG, 3 + k)
    eye(v, 6, 0, "l", 1.875)
    grip(v, -6, 3)
    v.rect(-8, -6, -2, 2, 1.0, HULL)
    lantern(v, K.chain(v, -9, 0, 2, HULL, broken=False) + 1, 0, 0.875)
    d.fp_scale = 0.5
    d.icon_fat = 1.1
    return d


# ------------------------------------------------------------ 단검


def dagger():
    """단검 — 크라켄 부리. 앞으로 크게 휜 굽은 날, 등에는 작은 지느러미. 코등이의 눈에서 내려온 촉수가 손가락을 감싼다 (뒤로 잡는 무기 — 자루 끝에는 등불만)"""
    d = L.Design("dagger", "dagger_transcend_lv0", "심해 단검")
    v = d.vox
    fin(v, [(8, 2), (12, 2), (16, 0)], [(8, 6), (14, 6), (19, 2)], dip=0.5)
    claw(v, K.band([(5.0, 0.0), (9.0, 0.4), (13.2, -0.6), (17.0, -3.0), (19.8, -6.8), (21.0, -11.4)], [3.0, 3.3, 3.1, 2.5, 1.6, 0.45]), ts=0.75)
    tentacle(v, [(3.5, -4.6), (2.2, -7.0), (-0.6, -7.4), (-3.4, -6.2), (-4.8, -3.8), (-3.6, -2.4)], [1.5, 1.4, 1.2, 1.0, 0.8, 0.55], inner=-1, t0=0.75, t1=0.375, every=2.4)
    eye(v, 4, 0, "m", 1.125)
    for z in (-5, 4):  # 눈가의 송곳니
        v.put(6, z, 0.625, FANG, 4)
        v.put(7, z, 0.5, FANG, 6)
    K.grip(v, -3, 2, HULL_DARK, SKIN, HULL, 0.625, 3, 6)
    v.stamp(-4, -2, ["HHHH", "HLLH", "HLLH", ".HH.", ".RR."], {"H": (HULL, 0.875), "L": (LAMP, 1.0), "R": (RIM, 0.375, 5)})
    v.put(-5, -1, 1.0, RIM, 5)
    d.fp_scale = 0.8
    return d


# ------------------------------------------------------------ 도끼


def axe():
    """도끼 — 부서지는 파도. 넓은 반달 날 위로 물마루가 앞으로 말려 덮치고 (흰 물거품 발톱 셋), 날 속에는 겹겹의 물결. 도끼눈에 큰 눈, 뒤로는 지느러미, 자루를 촉수가 감아 오른다"""
    d = L.Design("axe", "axe_transcend_lv0", "심해 도끼")
    v = d.vox
    haft(v, -11, 32, rings=(-11, 7), wrap=(-7, 7))
    poly = [(29.5, -2.0), (34.0, -4.6), (39.6, -8.6), (43.0, -14.0), (43.6, -19.0), (41.4, -23.6), (37.4, -26.8), (31.4, -28.6), (35.0, -24.6), (36.6, -21.4), (35.8, -18.4),
            (32.6, -17.4), (28.0, -19.6), (22.0, -21.0), (15.0, -20.0), (9.0, -17.4), (2.6, -12.6), (8.8, -11.0), (13.4, -8.0), (16.4, -4.6), (16.8, -2.0)]
    cells = set(L.main_part(L.raster(poly)))
    front = [c for c in cells if (c[0], c[1] - 1) not in cells or ((c[0] - 1, c[1]) not in cells and c[0] > 30 and c[1] < -17) or ((c[0] + 1, c[1]) not in cells and c[1] < -8 and c[0] > 30)]
    dist = {c: 0 for c in front}
    todo, i = sorted(front), 0
    while i < len(todo):
        c = todo[i]
        i += 1
        for dy, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            n = (c[0] + dy, c[1] + dz)
            if n in cells and n not in dist:
                dist[n] = dist[c] + 1
                todo.append(n)
    for (y, z), k in sorted(dist.items()):
        g = (y - 4) / 37.0
        if k == 0:
            v.put(y, z, 0.25, RIM, lv(g, 2, 6))
        elif k in (5, 10):  # 겹겹의 물결
            v.put(y, z, 1.0, ABYSS, 10 if k == 5 else 7)
        else:
            v.put(y, z, 0.5 if k == 1 else 0.875 if k < 5 else 1.0, ABYSS, max(0, lv(1.0 - (k - 1) / 13.0, 1, 11) + (1 if g > 0.75 else 0)))
    tops = {z: max(y for y, zz in cells if zz == z) for z in {c[1] for c in cells}}
    for z in (-9, -14, -19):  # 물마루의 물거품 발톱 (앞으로 말린 갈고리)
        t0 = tops[z]
        for zz, ya, yb, a in ((z, t0 + 1, t0 + 2, 4), (z - 1, tops[z - 1] + 1, t0 + 3, 4), (z - 2, max(tops[z - 2] + 1, t0 + 1), t0 + 3, 5), (z - 3, t0 + 1, t0 + 2, 6)):
            for y in range(ya, yb):
                v.put(y, zz, 0.5 if a < 6 else 0.375, RIM, a)
    v.rect(16, 30, -3, 3, 1.5, HULL)
    for y in (15, 30):
        v.rect(y, y + 1, -3, 3, 1.625, HULL)
    fin(v, [(18, 3), (23, 3), (28, 3)], [(15, 9), (24, 12), (34, 9)])
    eye(v, 23, 0, "m", 1.875)
    K.spike_y(v, 32, 4, lambda g: (RIM, lv(g, 2, 6)), up=True, t=0.75)
    coil(v, 8, 15, 1.25, R=1.7, w0=0.9, w1=0.7)
    lantern(v, -12, 0, 0.875)
    d.fp_scale = 0.6
    return d


# ------------------------------------------------------------ 창


def lance():
    """창 — 삼지창. 가운데 긴 양날과 양옆으로 벌어졌다 솟는 갈래 둘 (끝은 미늘 달린 촉), 갈래 밑동 사이의 비치는 막. 목의 눈, 자루를 촉수가 감아 오르고 물미는 송곳니"""
    d = L.Design("lance", "lance_transcend_lv0", "심해 창")
    v = d.vox
    haft(v, -17, 22, rings=(-17, -8, 7), wrap=(-7, 7))
    spire(v, -17, 5)
    for sg in (1, -1):  # 갈래 사이의 막 (밑동만)
        for y in range(28, 37):
            for q in range(4, 11):
                if q - 4 < (36 - y) * 0.5 or 10 - q < (36 - y) * 0.7:
                    v.put(y, q if sg > 0 else -1 - q, 0.25, WEB, lv((y - 28) / 8.0, 1, 5))
    for sg in (1, -1):  # 양옆 갈래: 바깥이 밝은 날 · 끝은 화살촉
        claw(v, K.band([(23.6, 3.0 * sg), (25.8, 8.0 * sg), (31.0, 11.2 * sg), (37.0, 11.8 * sg), (45.0, 11.4 * sg)], [2.9, 2.9, 2.5, 2.0, 1.7]), inner=1 if sg > 0 else -1, ts=1.0, core=False, lo=1, hi=11)
        for i, w in enumerate((4, 4, 3, 3, 2, 2, 1, 1, 1)):
            for q in range(-w, w):
                z = 11 + q if sg > 0 else -12 - q
                tip = q in (-w, w - 1)
                v.put(44 + i, z, 0.375 if tip else 0.875, RIM if tip else ABYSS, lv(i / 8.0, 3, 6) if tip else 12)
        for q in (-4, 3):  # 미늘
            z = 11 + q if sg > 0 else -12 - q
            v.put(43, z, 0.375, RIM, 3)
    half = [(y, 4) for y in range(28, 46)] + [(46, 6), (47, 6), (48, 5), (49, 5), (50, 4), (51, 4), (52, 4), (53, 3), (54, 3), (55, 3), (56, 2), (57, 2), (58, 2), (59, 1), (60, 1), (61, 1)]
    K.blade2(v, half, VEIN, ABYSS, RIM, n_body=13, n_rim=7, ts=1.125, glow=(0, 1))
    for z in (-6, 5):  # 가운데 촉의 미늘
        v.put(45, z, 0.375, RIM, 3)
    v.rect(20, 28, -4, 4, 1.375, HULL)
    eye(v, 24, 0, "l", 1.875)
    coil(v, 8, 20, 1.75, R=1.7, w0=1.0, w1=0.7)
    d.fp_scale = 0.46
    return d


# ------------------------------------------------------------ 낫


def scythe():
    """낫 — 아귀. 자루 머리의 눈 앞으로 크게 휜 턱이 날이 되고 안쪽에 바늘 이빨, 등에는 지느러미. 이마에서 휘어 나온 줄기 끝에 등불이 턱 앞에 매달린다"""
    d = L.Design("scythe", "scythe_transcend_lv0", "심해 낫")
    v = d.vox
    haft(v, -21, 37, rings=(-21, -9, 8), wrap=(-8, 8))
    spire(v, -21, 5)
    pts = [(39.0, -1.0), (39.6, -9.0), (37.6, -17.0), (32.6, -25.0), (25.0, -31.4), (16.0, -35.0)]
    cells = K.band(pts, [6.0, 6.2, 5.6, 4.4, 2.8, 0.5])
    fin(v, [(44, -5), (43, -12), (40, -20), (33, -28)], [(49, -9), (49, -17), (44, -26), (34, -34)])
    claw(v, cells, inner=1, ts=1.0, spine=2)
    for z, n in ((-6, 6), (-10, 5), (-14, 5), (-18, 4), (-22, 3)):  # 바늘 이빨 (안쪽 — 아래로)
        for zz, m in ((z, n), (z + 1, n // 2)):
            ys = [y for (y, q) in cells if q == zz]
            for k in range(m):
                v.put(min(ys) - k, zz, 0.625 - 0.1 * k, FANG, lv((k + 1) / n, 3, 7))
    v.rect(34, 45, -3, 3, 1.5, HULL)
    for y in (33, 45):
        v.rect(y, y + 1, -3, 3, 1.625, HULL)
    eye(v, 39, 0, "m", 1.875)
    # 이마에서 나온 줄기 + 등불
    stalk = K.band([(45.0, 1.0), (50.5, 1.6), (55.0, -2.0), (56.6, -8.0), (54.6, -13.6)], [1.5, 1.2, 1.0, 0.8, 0.6])
    for (y, z), (g, u) in stalk.items():
        v.put(y, z, 0.75 - 0.3 * g, SKIN, lv(0.3 + 0.7 * g, 3, 9))
    lantern(v, 53, -14, 1.0)
    fin(v, [(35, 3), (39, 3), (43, 3)], [(32, 8), (39, 10), (47, 8)])
    coil(v, 12, 32, 2.5, R=1.7, w0=1.0, w1=0.6)
    d.fp_scale = 0.52
    return d


# ------------------------------------------------------------ 망치


def hammer():
    """망치 — 가라앉은 배의 닻. 두꺼운 두 팔이 아래로 휘어 넓적한 갈고리로 끝나고, 한가운데에 큰 눈. 촉수가 두 팔을 휘감고 자루 끝에는 닻고리와 사슬"""
    d = L.Design("hammer", "hammer_transcend_lv0", "심해 망치")
    v = d.vox
    haft(v, -13, 14, rings=(-6, 5), wrap=(-5, 5))
    for sg in (1, -1):  # 두 팔: 가운데에서 바깥 · 아래로 휨 (아랫면은 청록 판 · 맨 아래는 밝은 테)
        arm = K.band([(19.0, 0.0), (20.0, 6.0 * sg), (18.0, 11.6 * sg), (12.6, 15.6 * sg)], [4.4, 4.0, 3.4, 2.8])
        dist = K.edge_dist(set(arm))
        for (y, z), (g, u) in arm.items():
            low = u * sg > 0
            if low and dist[(y, z)] == 0:
                v.put(y, z, 2.5 - 0.5 * g, ABYSS, lv(0.4 + 0.6 * g, 4, 11))
                v.put(y, z, 0.875, RIM, lv(g, 1, 5))
            elif low:
                v.put(y, z, 3.25 - 0.5 * g, ABYSS, lv(0.2 + 0.6 * g + 0.2 * abs(u), 2, 10))
            else:
                v.put(y, z, 3.5 - 0.5 * g, HULL)
        for i, w in enumerate((5, 5, 5, 4, 4, 4, 3, 3, 2, 2, 1, 1, 1)):  # 갈고리 (넓적한 세모 — 끝이 아래)
            y, zc, g = 14 - i, 16, i / 12.0
            for q in range(-w, w):
                z = zc + q if sg > 0 else -1 - zc - q
                rim = q in (-w, w - 1)
                v.put(y, z, (1.25 if rim else 3.0 if q in (1 - w, w - 2) and w > 2 else 4.0) * (1 - 0.45 * g), RIM if rim else ABYSS, lv(g, 2, 6) if rim else lv(0.3 + 0.65 * g, 3, 12))
        # 팔을 감은 촉수 두 바퀴 + 위로 말린 끝
        for zc in (8,):
            for (y, z), (g, u) in arm.items():
                q = z if sg > 0 else -1 - z
                off = int(round((y - 18) * 0.35))
                if q in (zc + off, zc + off + 1):
                    v.put(y, z, 4.0 - 0.5 * g, SUCK if q == zc + off and y % 3 == 0 else SKIN, 0 if q == zc + off and y % 3 == 0 else lv(0.5 + 0.35 * u * -sg, 3, 8))
    tentacle(v, [(14.0, -3.0), (10.6, -4.4), (7.6, -7.0), (7.4, -10.4), (10.2, -11.6), (11.6, -9.2)], [2.0, 1.9, 1.6, 1.3, 1.0, 0.6], inner=-1, t0=1.5, t1=0.625, every=2.6, lo=3, hi=9)
    coil(v, 7, 14, 1.0, R=1.75, w0=0.8, w1=1.0, phase=0.35)
    v.rect(13, 24, -5, 5, 3.75, HULL)
    for y in (13, 23):
        v.rect(y, y + 1, -5, 5, 3.875, HULL)
    for y, h, t in ((24, 3, 1.75), (25, 3, 1.75), (26, 2, 1.5), (27, 2, 1.25), (28, 2, 1.0), (29, 1, 0.875), (30, 1, 0.625)):  # 닻머리의 창끝
        for z in range(-h, h):
            rim = z in (-h, h - 1)
            v.put(y, z, t if not rim else max(0.375, t - 0.5), RIM if rim else ABYSS, lv((y - 24) / 6.0, 2, 6) if rim else lv((y - 24) / 6.0, 5, 12))
    eye(v, 18, 0, "l", 4.0)
    # 닻채 (가로대) · 닻고리 · 사슬
    v.rect(-11, -9, -6, 6, 0.75, HULL)
    for z in (-7, 6):
        v.rect(-11, -9, z, z + 1, 0.5, RIM, 4)
    v.stamp(-14, -3, [".HHHH.", "HH..HH", "H....H", "H....H", "HH..HH", ".HHHH."], {"H": (HULL, 0.625)})
    K.chain(v, -18, 0, 2, HULL, None, broken=False)
    d.fp_scale = 0.5
    return d


# ------------------------------------------------------------ 방패


def shield():
    """방패 — 크라켄이 뒤에서 노려본다. 청록 껍데기 판 한가운데에 큰 눈, 눈둘레를 송곳니가 두르고, 뒤에서 뻗은 촉수 넷이 테를 움켜쥔다"""
    d = L.Design("shield", "shield_transcend_lv0", "심해 방패")
    d.icon_upright = True
    v = d.vox
    xb, xm, xf = 1.0, 1.5, 2.0
    out = [(17, -5), (17, 5), (13, 10), (4, 11), (-5, 8), (-14, 0), (-5, -8), (4, -11), (13, -10)]
    cells = set(L.main_part(L.raster([(float(y), float(z)) for y, z in out])))
    dist = K.edge_dist(cells)
    # 뒤에서 나온 촉수 넷
    for pts in ([(12.0, 8.0), (15.6, 11.6), (19.4, 11.4), (20.4, 8.0), (18.2, 6.4)], [(-3.0, 7.0), (-5.6, 11.0), (-9.8, 11.4), (-11.4, 8.2), (-9.4, 6.4)]):
        for sg in (1, -1):
            p2 = [(y, z * sg) for y, z in pts]
            up = pts[0][0] > 0
            cs = K.band(p2, [2.4, 2.2, 1.8, 1.3, 0.7])
            inner = (1 if up else -1) * sg
            S = set(cs)
            for (y, z), (g, u) in cs.items():
                edge = any((y + a, z + b) not in S for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))
                suck = edge and u * inner > 0.1 and int(g * 12) % 3 == 0 and g < 0.95
                v.put(y, z, 0, SUCK if suck else SKIN, 0 if suck else lv(0.45 * g + 0.5 * max(0.0, -u * inner), 2, 8), x0=xb, x1=xf + 0.75 - 0.5 * g)
    for (y, z), k in sorted(dist.items()):
        g = (y + 14) / 31.0
        v.put(y, z, 0, HULL_DARK, x0=xb, x1=xm)
        if k == 0:
            v.put(y, z, 0, HULL, x0=xm, x1=xf + 0.375)
        elif k == 1:
            v.put(y, z, 0, RIM, lv(g, 1, 5), x0=xm, x1=xf + 0.25)
        else:
            r = math.hypot(y + 0.5 - 4, z + 0.5) / 13.0
            v.put(y, z, 0, ABYSS, lv(0.95 - 0.75 * r + 0.1 * g, 2, 12), x0=xm, x1=xf)
    for y in range(-11, 17):  # 가운데 등줄기
        if (y, 0) in dist and dist[(y, 0)] > 1:
            for z in (-1, 0):
                v.put(y, z, 0, HULL, x0=xm, x1=xf + 0.25)
    eye(v, 4, 0, "xl", 1.25, x0=xm + 0.25)
    for z, n in ((-7, 3), (-4, 4), (3, 4), (6, 3)):  # 눈을 두른 송곳니 (위 · 아래)
        base = 9 if abs(z + 0.5) > 5 else 10
        for k in range(n):
            v.put(base - k, z, 0, FANG, lv((k + 1) / n, 4, 7), x0=xm, x1=xf + 1.5 - 0.15 * k)
            v.put(-base + 7 + k, z, 0, FANG, lv((k + 1) / n, 4, 7), x0=xm, x1=xf + 1.5 - 0.15 * k)
    for za, zb, n in ((-1, 1, 4), (-5, -3, 2), (3, 5, 2)):  # 위의 가시
        for i in range(n):
            v.rect(17 + i, 18 + i, za, zb, 0, RIM if i == n - 1 else HULL, 5 if i == n - 1 else 0, x0=xb, x1=xf)
    v.rect(-3, 3, -1, 1, 0.0, HULL_DARK, x0=-0.5, x1=0.5)
    for y in (-4, 3):
        v.rect(y, y + 1, -1, 1, 0.0, HULL, x0=-0.5, x1=xb)
    d.fp_scale = 0.66
    return L.lift(d)


# ------------------------------------------------------------ 활


def bow():
    """활 — 두 촉수. 줌통의 큰 눈에서 위아래로 뻗은 촉수가 활대 (시위 쪽에 빨판), 앞배에는 청록 껍데기 날과 지느러미, 팔 끝은 앞으로 말린다. 시위는 푸른 빛줄"""
    d = L.Design("bow", "bow_transcend_lv0", "심해 활")
    d.icon_upright = True
    v = d.vox
    pts = [(3.0, -2.6), (8.0, -6.6), (14.0, -8.0), (19.0, -5.6), (22.6, -0.4), (25.4, 5.4)]
    hws = [2.4, 3.0, 3.1, 2.7, 2.1, 1.5]
    tip = [(25.4, 5.4), (28.6, 7.4), (31.4, 5.2), (31.2, 1.8), (28.6, 1.0)]
    for sg in (1, -1):
        def m(p):
            return (p[0] * sg, p[1])
        fin(v, [m((9, -9)), m((14, -11)), m((19, -8))], [m((9, -13)), m((17, -16)), m((24, -11))])
        cells = K.band([m(p) for p in pts], hws)
        dist = K.edge_dist(set(cells))
        tot = 29.0
        for (y, z), (g, u) in sorted(cells.items()):
            belly = u * sg > 0  # 앞배 (-z)
            k = dist[(y, z)]
            if belly and k == 0:
                v.put(y, z, 0.25, RIM, lv(g, 1, 6))
            elif belly:
                v.put(y, z, 0.75 if k == 1 else 0.875, ABYSS, lv(0.35 + 0.45 * g + 0.3 * abs(u), 3, 12))
            elif k == 0 and (g * tot) % 3.0 < 1.5 and g > 0.08:
                v.put(y, z, 1.125, SUCK)
            else:
                v.put(y, z, 1.0 - 0.2 * g, SKIN, lv(0.35 + 0.45 * g, 2, 7))
        tentacle(v, [m(p) for p in tip], [1.5, 1.4, 1.1, 0.8, 0.5], inner=1 * sg, t0=0.75, t1=0.375, every=2.2, lo=4, hi=9)
    d.box(-0.125, 0.125, -25.5, 25.5, 5.75, 6.05, K.line_mat("#0f8a9c", "#3fdcd4", "#e6fffa"), 15, name="string", faces=("west", "east", "north", "south"))
    v.rect(-4, 4, -4, -1, 0.875, HULL_DARK)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -4, -1, 1.0, SKIN, 6)
    for y in (-5, 4):
        v.rect(y, y + 1, -6, 0, 1.25, HULL)
    eye(v, 0, -8, "m", 1.5)
    d.fp_scale = None
    return d


# ------------------------------------------------------------ 완드


def wand():
    """완드 — 촉수 갈고리. 자루 끝이 촉수가 되어 크게 말리고 그 속에 심해의 등불 (진주) 이 떠 있다. 말린 바깥 굽이의 지느러미, 목의 눈, 물미는 송곳니"""
    d = L.Design("wand", "staff_transcend_lv0", "심해 완드")
    v = d.vox
    haft(v, -13, 20, rings=(-13, -6, 5, 13), wrap=(-5, 5))
    spire(v, -13, 5)
    pts = [(20.0, 0.0), (25.6, 3.0), (31.8, 7.2), (38.6, 7.9), (44.2, 3.9), (45.8, -2.7), (42.6, -8.4), (37.0, -9.8), (32.8, -6.8), (33.0, -3.2)]
    fin(v, [(33, 10), (40, 9), (46, 4), (48, -3)], [(32, 15), (41, 15), (50, 9), (54, -3)])
    tentacle(v, pts, [2.2, 2.7, 2.7, 2.6, 2.4, 2.1, 1.9, 1.5, 1.2, 0.6], inner=-1, t0=1.375, t1=0.625, every=3.2, lo=3, hi=8)
    eye(v, 23, 0, "m", 1.875)
    K.gem(d, 38.8, -0.9, 4.2, 2.1, K.gem_mat("#04505f", "#0fa0b0", "#3fe0d6", "#b4fff4", "#ffffff"), name="pearl")
    K.ring_xz(v, 38, 6.0, 5.2, SPOT, aux=lambda z: (z * 2) % 12, zc=-0.9)
    d.fp_scale = 0.62
    return d


# ------------------------------------------------------------ 홀


def scepter():
    """홀 — 왕관 해파리. 껍데기 갈비를 두른 갓이 아래로 갈수록 밝아지고 테마다 갈고리 가시, 꼭대기에는 가시 왕관. 갓에서 큰 눈이 내다보고 빛나는 촉수들이 자루 둘레에 늘어진다"""
    d = L.Design("scepter", "scepter_transcend_lv0", "심해 홀")
    v = d.vox
    haft(v, -11, 32, rings=(-11, 8), wrap=(-8, 8))
    spire(v, -11, 4)
    b0 = 30
    for i, r in enumerate((10.6, 10.6, 9.6, 8.9, 8.5, 8.2, 7.9, 7.5, 6.9, 6.1, 5.1, 3.7, 2.0)):
        y, n = b0 + i, int(math.ceil(r))
        g = 1.0 - i / 12.0
        for z in range(-n, n):
            w = abs(z + 0.5)
            if w >= r:
                continue
            x = max(0.75, round(math.sqrt(r * r - w * w) * 0.72 * 2) / 2.0)
            if i == 0:
                v.put(y, z, x, RIM, 2 + (z % 3 == 0) * 2)
            else:
                v.put(y, z, x, ABYSS, lv(0.18 + 0.75 * g + 0.1 * (w / r), 2, 12))
            if i > 1:  # 갈비: 앞뒤 (x) 로 하나 · 옆 (z) 으로 하나 · 사이에 둘
                v.put(y, z, min(x, 0.75), HULL)
                if abs(w - 0.7 * r) < 0.5 or w < 1.0:
                    v.put(y, z, x + 0.125, HULL)
    for sg in (1, -1):  # 테의 갈고리 가시 (옆 · 앞뒤)
        z = 10 if sg > 0 else -11
        for dy, dz, t, m, a in ((1, 0, 1.0, HULL, 0), (0, 1, 1.0, HULL, 0), (-1, 1, 0.875, ABYSS, 8), (-2, 2, 0.75, ABYSS, 11), (-3, 2, 0.625, RIM, 4), (-4, 2, 0.5, RIM, 5), (-5, 1, 0.25, RIM, 6)):
            v.put(b0 + dy, z + sg * dz, t, m, a)
            if dy in (0, -1, -2):
                v.put(b0 + dy, z + sg * (dz - 1), t, m, a)
        for dy, x, m, a in ((0, 7.75, HULL, 0), (-1, 8.25, ABYSS, 9), (-2, 8.5, RIM, 4), (-3, 8.5, RIM, 6)):
            v.rect(b0 + dy, b0 + dy + 1, -1, 1, 0, m, a, x0=sg * x - 0.5, x1=sg * x + 0.5)
    for y, h, t in ((43, 2, 1.0), (44, 2, 1.0), (45, 1, 0.875), (46, 1, 0.75), (47, 1, 0.5), (48, 1, 0.375)):  # 가시 왕관: 가운데 · 양옆
        v.rect(y, y + 1, -h, h, t, RIM if y > 44 else HULL, lv((y - 44) / 4.0, 2, 6) if y > 44 else 0)
    for z0, sg in ((-6, -1), (4, 1)):
        for y, a, b, t in ((40, 0, 2, 0.875), (41, 0, 2, 0.875), (42, 0, 2, 0.75), (43, 1 if sg > 0 else 0, 2 if sg > 0 else 1, 0.625), (44, 1 if sg > 0 else 0, 2 if sg > 0 else 1, 0.5), (45, 2 if sg > 0 else -1, 3 if sg > 0 else 0, 0.375)):
            v.rect(y, y + 1, z0 + a, z0 + b, t, RIM if y > 41 else HULL, lv((y - 41) / 4.0, 2, 6) if y > 41 else 0)
    eye(v, b0 + 6, 0, "l", 6.0)
    for z, n, ph in ((-9, 11, 0.0), (-6, 16, 1.6), (5, 15, 3.0), (8, 10, 4.4)):  # 늘어진 촉수
        for k in range(n):
            zz = z + int(round(0.9 * math.sin(k * 0.62 + ph)))
            g = k / float(n - 1)
            for q in ((0, 1) if k < n * 0.45 else (0,)):
                v.put(b0 - 1 - k, zz + q, 0.875 - 0.4 * g, VEIN if g > 0.72 else SKIN, 2 if g > 0.72 else lv(0.4 + 0.6 * g, 4, 9))
    for sg in (1, -1):
        for x, n, ph in ((4.2, 13, 0.8), (4.2, 9, 2.6)):
            for k in range(n):
                g = k / float(n - 1)
                v.put(b0 - 1 - k, (-1 if ph < 1 else 0) + int(round(0.7 * math.sin(k * 0.6 + ph))), 0, VEIN if g > 0.72 else SKIN, 2 if g > 0.72 else lv(0.4 + 0.6 * g, 4, 9),
                      x0=sg * x - 0.625, x1=sg * x + 0.625)
    d.fp_scale = 0.52
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}


ICON = np.concatenate([_hx("#0b141c", "#16242f", "#2a4555", "#52808e"), _steps(9, "#04161f", "#083c50", "#0c5f76", "#14889c", "#2bb7c0", "#74e4de"), _hx("#b8fbf0", "#f4fffc"),
                       _hx("#2e1f52", "#4a357c", "#6b50a6", "#9274cc"), _hx("#cf9d92", "#f3cfba"), _hx("#9f9368", "#f0e8cc"), _hx("#0a0306", "#8a2f05", "#d86410", "#ff9a2c", "#ffcb5e")])
TINT = (52, 170, 190)
NOTES = {"sword": "등지느러미 큰칼", "dagger": "크라켄 부리", "axe": "부서지는 파도", "lance": "삼지창", "scythe": "아귀와 등불", "hammer": "가라앉은 닻",
         "shield": "노려보는 눈", "bow": "두 촉수", "wand": "촉수 갈고리와 진주", "scepter": "왕관 해파리"}  # 시안 장의 글 (tools/weapon_sheet.py)


def icon(model, frame, design):
    """32×32 아이콘 — 이 컨셉의 색만 써서 또렷하게"""
    keep = L.ICON_COLORS
    L.ICON_COLORS = ICON
    try:
        return L.icon(model, frame, design)
    finally:
        L.ICON_COLORS = keep


# ------------------------------------------------------------ 보기


def preview(path, types, scale=9.0):
    from PIL import Image
    tiles = []
    for t in types:
        d = DESIGNS[t]()
        model, img, _, stats = L.build(d)
        fr = L.frames_of(model, img)
        ims = [L.render(model, fr[0], 90, 0, scale), L.render(model, fr[3], 52, 16, scale), L.render(model, fr[6], 125, 10, scale),
               L.render(model, fr[6], 90, 0, scale * 0.6, bg=(12, 13, 22))]
        ic = icon(model, fr[0], d).resize((160, 160), Image.NEAREST)
        bg = Image.new("RGBA", ic.size, (74, 76, 86, 255))
        bg.alpha_composite(ic)
        ims.append(bg.convert("RGB"))
        w, h = sum(i.width + 8 for i in ims) + 8, max(i.height for i in ims) + 12
        tile = Image.new("RGB", (w, h), (150, 190, 255))
        x = 6
        for im in ims:
            tile.paste(im, (x, 6))
            x += im.width + 8
        tiles.append(tile)
        print(t, stats)
    sheet = Image.new("RGB", (max(t.width for t in tiles), sum(t.height + 6 for t in tiles)), (20, 20, 26))
    y = 0
    for t in tiles:
        sheet.paste(t, (0, y))
        y += t.height + 6
    sheet.save(path)
    print("preview", path, sheet.size)


def main():
    import argparse
    ap = argparse.ArgumentParser()
    ap.add_argument("--preview", required=True)
    ap.add_argument("--scale", type=float, default=9.0)
    ap.add_argument("types", nargs="*")
    a = ap.parse_args()
    preview(a.preview, a.types or list(DESIGNS), a.scale)


if __name__ == "__main__":
    main()
