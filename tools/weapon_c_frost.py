#!/usr/bin/env python3
"""서리 무기 (희귀 · 30렙) — 컨셉 무기 새 디자인 10번 (2026-12-30).

디자인 — 「북쪽 섬의 서리」: 차가운 검은 쇠 위로 거친 얼음 기둥이 제멋대로 자라났다. 손과 목에는 서리 늑대의 털.
  · 크기가 다른 얼음 기둥 (면마다 밝고 어두움) · 얼어붙은 검푸른 쇠 · 따뜻한 갈색 늑대 털 · 늘어진 고드름. (눈꽃 = 하얗고 가지런한 결정, 여기는 거칠고 푸르스름함)
  종류마다: 검 = 얼음 기둥 검 · 단검 = 고드름 발톱 · 도끼 = 얼어 터진 도끼 · 창 = 큰 고드름 · 낫 = 서리 낫 · 망치 = 얼음 덩이 · 방패 = 얼음 울타리 · 활 = 얼음 뿔 활 · 완드 = 얼음 기둥 무리 · 홀 = 울부짖는 서리 늑대.
방식 · 규칙은 weapon_c_abyss.py 와 같음 (면은 희귀라 적게).

  python3 tools/weapon_c_frost.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, _hx, _steps, design, grad, lv, metal, sg_pts, zs  # noqa: E402

IRON = metal("firon", "#080e1a", "#142034", "#243a58", "#40648a", "#7aa0c2")
ICE = grad("fice", 14, "#10487c", "#1a7cb4", "#30b4e0", "#64defa", "#a0f6ff", "#d2ffff", "#f4ffff", emit=7)
RIM = grad("frim", 7, "#a0f4ff", "#c8fcff", "#eaffff", "#ffffff", emit=12, edge=False)
FUR = grad("ffur", 10, "#3a2620", "#664636", "#987056", "#c89e78", "#ecd0a4", "#fff0cc", emit=1)
HIDE = metal("fhide", "#1a100c", "#32201a", "#54382a", "#80583e", "#b0845c")
CORD = grad("fcord", 10, "#987056", "#c89e78", "#ecd0a4", "#fff0cc")
CORE = K.gem_mat("#0c5ca8", "#18a4ec", "#64e4ff", "#ccfaff", "#ffffff")
LOOK = C.Look(IRON, ICE, RIM, ICE, HIDE, CORD, 6)


def crys(y, z, ang, n, w):
    """얼음 기둥 꼭짓점: 밑이 좁고 넷째 자리에서 가장 넓은 여섯모"""
    a = math.radians(ang)
    u, m = (math.cos(a), math.sin(a)), (-math.sin(a), math.cos(a))
    P = lambda s, q: (y + u[0] * s + m[0] * q, z + u[1] * s + m[1] * q)  # noqa: E731
    return [P(0, -w * 0.36), P(0, w * 0.36), P(n * 0.3, w * 0.5), P(n * 0.72, w * 0.36), P(n, 0.04 * w), P(n * 0.78, -w * 0.32), P(n * 0.34, -w * 0.5)]


def ice(v, y, z, ang, n, w, t=0.875, over=True, lo=0, base=None):
    """얼음 기둥 하나: 능선 앞쪽 면은 밝고 뒤쪽은 짙음, 끝으로 갈수록 하얌"""
    a = math.radians(ang)
    S = C.poly_cells(crys(y, z, ang, n, w))
    u = np.array([math.cos(a), math.sin(a)])
    m = np.array([-u[1], u[0]])
    if m[0] * 0.6 - m[1] < 0:
        m = -m
    dist = K.edge_dist(S)
    for (yy, zz), k in sorted(dist.items()):
        if not over and v.has(yy, zz):
            continue
        d = np.array([yy + 0.5 - y, zz + 0.5 - z])
        s, q = float(d @ u) / n, float(d @ m)
        if k == 0 and s > 0.3:
            mat, aa, tt = RIM, lv(s, 0, 6), 0.375
        else:
            mat, aa, tt = ICE, max(0, min(13, lv(s, 4 + lo, 12) if q >= -0.16 * w * 0.5 else lv(s, 1 + lo, 8))), t - (0.25 if k == 0 else 0)
        if base is None:
            v.put(yy, zz, tt, mat, aa)
        else:
            v.put(yy, zz, 0, mat, aa, x0=base[0], x1=base[1] + tt)
    return S


def icicles(v, y, bits, t=0.5):
    """늘어진 고드름: bits = [(z, 길이)] — y 에서 아래로"""
    for z, n in bits:
        for i in range(n):
            w = 2 if i < n * 0.4 else 1
            for zz in range(z, z + w):
                v.put(y - i, zz, max(0.25, t * (1 - 0.6 * i / n)), RIM if i >= n - 2 else ICE, 6 if i >= n - 2 else lv(i / n, 6, 12))


def fur(v, y0, y1, hz, t, tufts=True):
    """늑대 털 뭉치: 아래로 삐죽삐죽"""
    n = y1 - y0
    for z in range(-hz, hz):
        low = y0 - (1 + (abs(z * 7 + 3) % 3)) if tufts else y0
        top = y1 - (1 if (z * 5) % 4 == 1 else 0)
        for y in range(low, top):
            g = (y - low) / float(max(1, top - low - 1))
            w = t * (1.0 if 0.2 < g < 0.85 else 0.75)
            v.put(y, z, round(w * 4) / 4.0, FUR, max(0, min(9, lv(g, 2, 9) - (2 if (z + y) % 3 == 0 else 0))))
    return n


def studs(v, pts, t):
    for y, z in pts:
        v.put(y, z, t, ICE, 11)


def knob(d, y):
    v = d.vox
    v.rect(y - 2, y, -2, 2, 1.0, IRON)
    for i in range(5):
        w = 2 if i < 2 else 1
        v.rect(y - 3 - i, y - 2 - i, -w if i < 4 else -1, w if i < 4 else 0, 0.75 if i < 4 else 0.5, ICE if i < 4 else RIM, 6 + 2 * i if i < 4 else 6)


# ------------------------------------------------------------ 종류


def sword():
    """검 — 얼음 기둥 검. 검은 쇠날을 삼키며 자란 큰 얼음 기둥이 날이 되고, 곁기둥들이 비죽비죽 솟는다"""
    d = design("sword", "서리 검")
    v = d.vox
    for a in ((12, 4, 13, 26, 7.0), (22, 4.4, 9, 24, 6.0)):
        ice(v, *a, t=0.75)
    for a in ((11, -4, -16, 24, 7.0), (24, -5, -11, 26, 6.4)):
        ice(v, *a, t=0.75)
    ice(v, 8, 0, 0, 57, 12.0, t=1.0)
    for y in range(9, 38):  # 속에 비치는 쇠날
        w = 2 if y < 32 else 1
        for z in range(-w, w):
            v.paint(y, z, IRON, 0)
    for sg in (1, -1):
        for y, z in C.poly_cells(sg_pts([(4, 1), (8, 1), (7.4, 9), (10, 14), (5, 13), (3.4, 8)], sg)):
            v.put(y, z, 1.375, IRON)
        ice(v, 6, 11 * sg, 118 * sg, 9, 4.4, t=0.75, over=False)
        ice(v, 8, 10 * sg, 40 * sg, 8, 4.0, t=0.75, over=False)
    fur(v, 2, 5, 5, 1.625)
    v.rect(5, 9, -3, 3, 1.5, IRON)
    K.gem(d, 7.2, 0, 2.8, 2.125, CORE, name="core")
    C.grip(v, LOOK, -6, 2)
    knob(d, -6)
    return d


def dagger():
    """단검 — 고드름 발톱. 앞으로 휜 얼음 날, 등에 얼음 기둥 둘"""
    d = design("dagger", "서리 단검")
    v = d.vox
    for a in ((7, 2.4, 40, 10, 4.6), (12, 2.4, 24, 9, 4.0)):
        ice(v, *a, t=0.625)
    cells = K.band([(5.0, 0.0), (10.0, 1.0), (15.0, -0.2), (19.0, -3.8), (21.6, -8.6), (22.0, -13.6)], [2.9, 3.7, 3.4, 2.6, 1.5, 0.4])
    C.bent(v, cells, 1, ICE, RIM, t=0.875, light=(6, 13), dark=(1, 8), split=0.0)
    for (y, z), (g, u) in cells.items():
        if -0.3 < u < 0.2 and g < 0.4:
            v.paint(y, z, IRON, 0)
    fur(v, 2, 4, 4, 1.25)
    v.rect(3, 6, -3, 3, 1.125, IRON)
    K.gem(d, 4.6, 0, 2.0, 1.5, CORE, name="core")
    K.grip(v, -3, 1, HIDE, CORD, IRON, 0.625, 3, 6)
    v.rect(-5, -3, -2, 2, 0.875, IRON)
    v.rect(-7, -5, -1, 1, 0.625, ICE, 10)
    return d


def axe():
    """도끼 — 얼어 터진 도끼. 작은 쇠머리에서 얼음 기둥이 부챗살로 터져 나와 날이 되었다"""
    d = design("axe", "서리 도끼")
    v = d.vox
    C.haft(v, LOOK, -11, 37, rings=(-11, 36), wrap=(-7, 7))
    web = C.poly_cells([(33, -6), (39, -10), (45, -11), (43, -17), (37, -22), (30, -25), (24, -26), (18, -25), (11, -22), (5, -17), (3, -11), (9, -10), (15, -6)])  # 기둥 사이를 메운 얼음 날
    for (y, z), k in K.edge_dist(web).items():
        v.put(y, z, 0.375 if k == 0 else 0.75, RIM if k == 0 and z < -10 else ICE, 3 if k == 0 and z < -10 else max(1, 7 - k // 2))
    for a in ((18, -5, -148, 24, 7.6), (30, -5, -32, 24, 7.6), (21, -6, -116, 24, 8.4), (27, -6, -64, 24, 8.4), (24, -6, -90, 24.6, 8.4)):
        ice(v, *a, t=1.0)
    for a in ((30, 3, 52, 12, 5.0), (24, 5, 88, 13, 5.4), (18, 3, 126, 10, 4.6)):
        ice(v, *a, t=0.875)
    for y, z in C.poly_cells([(34, 4), (35, -4), (31, -10), (24, -12), (17, -10), (13, -4), (14, 4), (24, 7)]):
        v.put(y, z, 1.625, IRON)
    studs(v, ((31, -6), (17, -6), (31, 2), (17, 2)), 1.875)
    K.gem(d, 24, -4, 3.8, 2.125, CORE, name="core")
    fur(v, 9, 14, 3, 1.75)
    icicles(v, 12, ((4, 7), (-6, 5)))
    knob(d, -11)
    return d


def lance():
    """창 — 큰 고드름. 자루 끝에서 얼음 기둥 하나가 길게 자랐고, 밑동에 작은 기둥들이 둘러섰다"""
    d = design("lance", "서리 창")
    v = d.vox
    C.haft(v, LOOK, -17, 26, rings=(-17, -8, 7), wrap=(-7, 7))
    for sg in (1, -1):
        for a in ((24, 3, 52, 15, 5.0), (27, 4, 30, 19, 5.6), (30, 3, 13, 22, 6.0)):
            ice(v, a[0], a[1] * sg, a[2] * sg, a[3] - (2 if sg > 0 else 0), a[4], t=0.75)
    ice(v, 25, 0, 0, 40, 11.0, t=1.25)
    for y in range(26, 44):
        w = 2 if y < 38 else 1
        for z in range(-w, w):
            v.paint(y, z, IRON, 0)
    v.rect(21, 28, -3, 3, 1.75, IRON)
    fur(v, 15, 22, 4, 2.0)
    K.gem(d, 25, 0, 2.7, 2.375, CORE, name="core")
    icicles(v, 15, ((-5, 6), (3, 8)))
    knob(d, -17)
    return d


def scythe():
    """낫 — 서리 낫. 휜 얼음 날의 등을 따라 얼음 기둥이 솟고, 이음매의 털 밑으로 고드름이 늘어진다"""
    d = design("scythe", "서리 낫")
    v = d.vox
    C.haft(v, LOOK, -21, 41, rings=(-21, -9, 8), wrap=(-8, 8))
    for a in ((42, -5, -8, 13, 6.0), (43, -11, -24, 17, 6.6), (42, -18, -38, 14, 6.0), (38, -25, -50, 13, 5.4), (32, -30, -62, 9, 4.6)):
        ice(v, *a, t=0.75)
    cells = K.band([(38.0, -1.0), (40.6, -10.6), (38.2, -20.4), (30.8, -29.0), (20.6, -35.0), (10.0, -37.6)], [5.2, 5.8, 5.4, 4.2, 2.7, 0.5])
    C.bent(v, cells, 1, ICE, RIM, t=0.875, light=(6, 13), dark=(1, 7), split=-0.1)
    for (y, z), (g, u) in cells.items():
        if u < -0.3 and g < 0.4 - 0.1 * ((y * 3 + z) % 3):
            v.put(y, z, 1.0, IRON)
    v.rect(33, 44, -3, 3, 1.75, IRON)
    for a in ((42, 3, 48, 12, 5.0), (37, 4, 84, 11, 5.0)):
        ice(v, *a, t=0.875, over=False)
    fur(v, 27, 34, 4, 2.0)
    icicles(v, 27, ((2, 9), (-5, 6), (5, 5)))
    K.gem(d, 38.6, 0, 3.0, 2.375, CORE, name="core")
    knob(d, -21)
    return d


def hammer():
    """망치 — 얼음 덩이. 통째로 언 얼음 덩이에 쇠띠를 둘렀다. 위로는 얼음 기둥, 아래로는 고드름"""
    d = design("hammer", "서리 망치")
    v = d.vox
    C.haft(v, LOOK, -13, 12, rings=(-6, 6), wrap=(-5, 5))
    for a in ((25, -9, -18, 11, 5.6), (26, -4, 6, 14, 6.0), (26, 3, -8, 11, 5.4), (25, 9, 20, 13, 5.6)):
        ice(v, *a, t=1.25)
    for y in range(10, 28):
        for z in range(-14, 14):
            dy, dz = abs(y + 0.5 - 19), abs(z + 0.5)
            cut = (dy - 5) + (dz - 10)
            if cut > 5:
                continue
            x = 5.5 - (0.75 if dy > 8 or dz > 13 else 0) - (0.5 if cut > 3.5 else 0)
            s = y - 19 + 0.8 * (z + 0.5)
            p = math.floor(s / 7.0)
            a = [3, 9, 5, 11][int(p) % 4] + (1 if y > 19 else -1)
            edge = dy > 8 or dz > 13
            v.put(y, z, x, RIM if edge and y > 17 else ICE, lv((y - 10) / 17.0, 1, 5) if edge and y > 17 else max(1, min(12, a)))
    for sg in (1, -1):
        for zc in (6, 7, 8):
            for y in range(9, 29):
                dy = abs(y + 0.5 - 19)
                v.put(y, zs(zc, sg), 6.0 if dy < 8 else 5.0, IRON)
        for y in (13, 19, 25):
            v.put(y, zs(7, sg), 6.25, ICE, 11)
        icicles(v, 9, ((11 if sg > 0 else -12, 7), (4 if sg > 0 else -6, 5)), t=1.0)
    K.gem(d, 19, 0, 4.0, 6.5, CORE, name="core")
    fur(v, 6, 10, 3, 2.0)
    knob(d, -13)
    return d


def shield():
    """방패 — 얼음 울타리. 높이가 다른 얼음 기둥 다섯을 세워 쇠띠 둘로 묶었다. 어깨에는 늑대 털"""
    d = design("shield", "서리 방패")
    v = d.vox
    xb = 1.0
    for z0, z1, lo_, hi_, x in ((-14, -9, -9, 13, 1.875), (9, 14, -10, 15, 1.875), (-9, -3, -15, 19, 2.125), (3, 9, -14, 21, 2.125), (-3, 3, -19, 25, 2.5)):
        n = z1 - z0
        mid = (z0 + z1) / 2.0
        for z in range(z0, z1):
            u = (z + 0.5 - mid) / (n / 2.0)
            top = hi_ - abs(u) * n * 0.75
            bot = lo_ + abs(u) * n * 0.6
            for y in range(int(bot), int(top)):
                g = (y - lo_) / float(hi_ - lo_)
                edge = y >= int(top) - 1 or y == int(bot) or z in (z0,)
                m, a = (RIM, lv(g, 0, 6)) if edge and (y > 0 or z == z0) else (ICE, lv(g, 4, 12) if u < 0.1 else lv(g, 1, 8))
                v.put(y, z, 0, m, a, x0=xb, x1=x - (0.25 if edge else 0))
    for y0 in (-7, 7):
        for y in range(y0, y0 + 4):
            for z in range(-14, 14):
                v.put(y, z, 0, IRON, 0, x0=xb, x1=3.0 if abs(z) < 4 else 2.625 if abs(z) < 10 else 2.375)
        for z in (-12, -7, 6, 11):
            v.put(y0 + 1, z, 0, ICE, 11, x0=xb, x1=3.0)
            v.put(y0 + 2, z, 0, ICE, 12, x0=xb, x1=3.0)
    for y, z in C.poly_cells([(8, 0), (2, 6), (-4, 0), (2, -6)]):
        v.put(y, z, 0, IRON, 0, x0=xb, x1=3.125)
    K.gem(d, 2, 0, 4.4, 0.875, CORE, x=3.125, name="core")
    for z in list(range(-15, -8)) + list(range(8, 15)):  # 어깨의 털
        n = 4 + (abs(z * 7) % 3)
        for i in range(n):
            y = 12 - i + (1 if abs(z) < 12 else 0)
            v.put(y, z, 0, FUR, max(0, lv(1 - i / float(n), 2, 9) - (2 if (z + i) % 3 == 0 else 0)), x0=0.75, x1=2.75 if i < n - 1 else 2.5)
    v.rect(-3, 3, -1, 1, 0.0, HIDE, x0=-0.5, x1=0.5)
    for y in (-4, 3):
        v.rect(y, y + 1, -1, 1, 0.0, IRON, x0=-0.5, x1=1.0)
    return C.L.lift(d)


def bow():
    """활 — 얼음 뿔 활. 휜 얼음 팔의 바깥으로 얼음 기둥이 돋고, 손잡이는 털로 감쌌다"""
    d = design("bow", "서리 활")
    v = d.vox
    for sg in (1, -1):
        def m(p):
            return (p[0] * sg, p[1])
        for a in ((8, -8, -58, 11, 5.0), (13, -9.4, -42, 13, 5.4), (18, -8, -26, 13, 5.0), (23, -3.4, -14, 11, 4.4)):
            ice(v, a[0] * sg, a[1], a[2] if sg > 0 else -180 - a[2], a[3], a[4], t=0.625)
        cells = K.band([m(p) for p in ((3.0, -3.0), (9.0, -7.4), (16.0, -7.6), (22.0, -3.6), (27.0, 2.6), (32.0, 6.4))], [2.6, 2.9, 2.7, 2.2, 1.6, 0.5])
        C.bent(v, cells, sg, ICE, RIM, t=1.0, light=(6, 13), dark=(1, 7), split=0.1)
        for (y, z), (g, u) in cells.items():
            if g < 0.3 and u * sg < 0.6:
                v.put(y, z, 1.125, IRON)
    d.box(-0.125, 0.125, -29.5, 29.5, 5.75, 6.05, K.flat_mat("#8ce8ff", "#e4ffff"), 13, name="string", faces=("west", "east", "north", "south"))
    v.rect(-4, 4, -4, -1, 0.875, HIDE)
    for y in range(-5, 5):
        for z in range(-8, -3):
            v.put(y, z, 1.375, FUR, max(0, lv((y + 5) / 9.0, 3, 9) - (2 if (z + y) % 3 == 0 else 0)))
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -3, -1, 1.0, CORD, 6)
    K.gem(d, 0, -6.6, 2.7, 1.875, CORE, name="core")
    return d


def wand():
    """완드 — 얼음 기둥 무리. 쇠 발톱에서 얼음 기둥들이 무리 지어 솟는다. 가운데 기둥 속에 푸른 알맹이"""
    d = design("wand", "서리 완드")
    v = d.vox
    C.haft(v, LOOK, -13, 24, rings=(-13, -6, 5), wrap=(-5, 5))
    for sg in (1, -1):
        for a in ((26, 4, 62, 14, 5.0), (28, 5, 40, 20, 6.4), (30, 4, 19, 25, 6.8)):
            ice(v, a[0], a[1] * sg, a[2] * sg, a[3] - (3 if sg < 0 else 0), a[4], t=1.0)
        for sx in (1, -1):  # 앞뒤 (두께 쪽) 기둥
            for y0, y1, b in ((27, 32, 3.5), (32, 40, 4.5), (40, 44, 3.5), (44, 47, 2.5)):
                for y in range(y0, y1):
                    v.put(y, zs(0, sg), 0, ICE if y < 45 else RIM, lv((y - 27) / 20.0, 4, 11) if y < 45 else 5, x0=min(sx * 2.0, sx * b), x1=max(sx * 2.0, sx * b))
    ice(v, 26, 0, 0, 36, 9.0, t=2.25)
    for sg in (1, -1):
        for (y, z), (g, u) in K.band(sg_pts([(21.0, 2.0), (25.0, 6.4), (31.0, 8.0), (36.0, 6.0)], sg), [2.2, 2.2, 1.6, 0.5]).items():
            v.put(y, z, 1.5 - 0.5 * (g > 0.6), IRON)
    v.rect(20, 28, -3, 3, 2.0, IRON)
    fur(v, 14, 21, 4, 2.0)
    icicles(v, 14, ((-5, 6), (3, 8)))
    K.gem(d, 37, 0, 4.0, 2.75, CORE, name="core")
    for y, z, r in ((56, 11, 1.5), (52, -13, 1.3), (63, -5, 1.1)):
        K.gem(d, y, z, r, 0.75, CORE, name="shard")
    knob(d, -13)
    return d


WOLF = [  # 울부짖는 늑대 옆얼굴 (왼쪽 = 앞) — i 얼음 · h 밝은 얼음 · d 짙은 얼음 · K 입속 · W 이빨 · E 눈 · f 털 · F 밝은 털
    "...KKh...................",
    "..Khhih..................",
    "..hiiiih.................",
    "...hiiiih..........hh....",
    "K...hiiiih........hiih...",
    "dK.W.hiiiih......hiidh...",
    "ddK.WKhiiiih....hiiddh...",
    ".ddW.KKhiiiiihhhiiiddF...",
    ".dddKKKWhiiiiiiiiiiidFF..",
    "..dddKKKKiiiEEiiiiiiFfF..",
    "...dddKKKKiiiEEiiiiFFfFF.",
    "....ddddKKdiiiiiiiFFfFFf.",
    ".....dddddddiiiiiFFfFFfF.",
    ".......dddddiiiiFFfFFfFFf",
    ".........dddiiiFFfFFfFFff",
    "..........ddiiFFfFFfFFff.",
    "..........ddiFFfFFfFFfff.",
    "...........ddFFfFFfFFff..",
    "...........dFFfFFfFFfff..",
    "...........FFfFFfFFfff...",
    "...........FfFFfFFfff....",
    "............fFFfFFff.....",
    "............ff.ff.f......",
]


def scepter():
    """홀 — 울부짖는 서리 늑대. 얼음으로 깎은 늑대가 하늘을 보고 울고, 목덜미의 털이 자루를 덮는다"""
    d = design("scepter", "서리 홀")
    v = d.vox
    C.haft(v, LOOK, -11, 28, rings=(-11, 8, 15), wrap=(-8, 8))
    y0, z0 = 51, -15
    for r, line in enumerate(WOLF):
        for c, ch in enumerate(line):
            if ch == ".":
                continue
            y, z = y0 - r, z0 + c
            back = c / float(len(line))
            t = 1.25 + 1.5 * min(1.0, back * 1.6) - (0.5 if ch in "h" else 0)
            t = round(t * 2) / 2.0
            m, a, tt = {"i": (ICE, 7 - r // 6 + (1 if (r + c) % 7 < 3 else 0), t), "h": (RIM, 5 - r // 6, t - 0.25), "d": (ICE, 3, t - 0.25), "K": (IRON, 0, max(0.5, t - 0.75)), "W": (RIM, 6, t),
                        "E": (EYE, 1, t + 0.25), "f": (FUR, 3 + (r + c) % 2, t + 0.25), "F": (FUR, 7 - (c % 2), t + 0.25)}[ch]
            v.put(y, z, max(0.375, tt), m, a)
    for a in ((37, 7, 62, 10, 4.6), (32, 5, 84, 9, 4.4)):
        ice(v, *a, t=1.0, over=False)
    v.rect(22, 31, -3, 3, 2.0, IRON)
    for y in (22, 30):
        v.rect(y, y + 1, -4, 4, 2.25, IRON)
    K.gem(d, 26.4, 0, 2.7, 2.625, CORE, name="core")
    icicles(v, 22, ((-5, 7), (3, 5)))
    knob(d, -11)
    return d


EYE = grad("feye", 3, "#18a4ec", "#8cf0ff", "#ffffff", emit=15, edge=False)

DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (150, 226, 250)
NOTES = {"sword": "얼음 기둥 검", "dagger": "고드름 발톱", "axe": "얼어 터진 도끼", "lance": "큰 고드름", "scythe": "서리 낫", "hammer": "얼음 덩이", "shield": "얼음 울타리",
         "bow": "얼음 뿔 활", "wand": "얼음 기둥 무리", "scepter": "울부짖는 서리 늑대"}
icon = C.icon_maker(np.concatenate([_hx("#080e1a", "#142034", "#243a58", "#40648a"), _steps(9, "#12486e", "#1e7ca4", "#38b0d0", "#6cdaec", "#a4f4fc", "#d4ffff", "#ffffff"), _steps(5, "#3a2620", "#664636", "#987056", "#c89e78", "#fff0cc")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
