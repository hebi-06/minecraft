#!/usr/bin/env python3
"""푸른 강철 무기 (희귀 · 0 ~ 40렙, 무기 상점) — 컨셉 무기 새 디자인 6번 (2026-12-30, 사용자 "희귀그리자").

디자인 — 「기사단 제식 무기」: 마법 없이 잘 벼린 쇠. 푸르게 달군 강철 판을 겹겹이 (V 꼴로) 대고 못을 박은 튼튼한 무기.
  · 겹친 V 꼴 철판 · 하얗게 벼린 날과 담금질 무늬 · 검은 쇠 테와 둥근 못 · 갈색 가죽 손잡이. 빛나는 것 · 움직이는 것 없음 (깡공 컨셉이라)
방식 · 규칙은 weapon_c_abyss.py 와 같음 (면은 희귀라 적게).

  python3 tools/weapon_c_bluesteel.py --preview out.png [종류 …]
"""
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, _hx, _steps, design, grad, lv, metal, sg_pts, zs  # noqa: E402

IRON = metal("biron", "#0d1119", "#1b2331", "#303b4e", "#50607a", "#8093ae")
STEEL = grad("bsteel", 14, "#0e2a70", "#174ab0", "#246ee4", "#3c94ff", "#66b6ff", "#94d2ff", "#bfe6ff", emit=3)
RIM = grad("brim", 7, "#7cc4ff", "#a0daff", "#c4ecff", "#e6f9ff", emit=9, edge=False)
STUD = grad("bstud", 4, "#6d84a4", "#a9c2dc", "#e2f0fc", emit=1)
HIDE = metal("bhide", "#1c0e07", "#371e0f", "#58331b", "#83522e", "#b27f4e")
CORD = grad("bcord", 10, "#5a3418", "#8c5a2e", "#c08a50", "#e6bd84")
SAPH = K.gem_mat("#0f2a78", "#1f57d0", "#4f93ff", "#a6d0ff", "#ffffff", still=True)
LOOK = C.Look(IRON, STEEL, RIM, STUD, HIDE, CORD, 6)


def steel(v, cells, g, t=0.875, lo=3, hi=11, edge=None, lames=None, period=6, slope=0.6, dark=None):
    """단조한 판: 가장자리 = 벼린 날 (edge) 또는 검은 테, 그 안 한 줄 = 담금질 무늬, 나머지 = 푸른 판.
    lames(y, z) = 겹판의 높이 (period 마다 새 판: 아래 끝이 어둡고 위로 밝아짐) 또는 None (매끈한 판)"""
    dist = K.edge_dist(set(cells))
    for (y, z), k in sorted(dist.items()):
        q = g(y, z)
        a = lv(q, lo, hi)
        if k == 0 and (edge is None or edge(y, z)):
            v.put(y, z, 0.25, RIM, lv(q, 1, 6))
            continue
        if k == 0:
            v.put(y, z, t, dark or IRON)
            continue
        if k == 1 and (edge is None or edge(y, z)):
            a += 2
        s = lames(y, z) if lames else None
        if s is not None:
            p = s % period
            a = lv(q, lo, hi - 2) + (-4 if p < 1 else 2 if p >= period - 1 else -1 + int(2 * p / period))
        v.put(y, z, t - (0.25 if k == 1 else 0), STEEL, max(0, min(13, a)))
    return dist


def studs(v, pts, t):
    for y, z in pts:
        v.put(y, z, t, STUD, 3)


def pommel(v, y):
    """자루 끝: 여덟모 쇠 추에 푸른 심"""
    v.stamp(y, -3, [".IIII.", "IISSII", "ISSSSI", "IISSII", ".IIII."], {"I": (IRON, 1.0), "S": (STEEL, 1.125)})
    v.rect(y - 2, y - 1, -1, 1, 1.125, STUD, 2)


def sword():
    """검 — 기사단의 큰칼. 날 뿌리에 V 꼴 겹판을 대고 못을 박았다. 끝이 벌어진 묵직한 십자 코등이"""
    d = design("sword", "푸른 강철 검")
    v = d.vox
    blade = C.poly_cells([(9, -6.0), (12, -9.0), (17, -9.4), (24, -6.6), (47, -6.6), (63, 0), (47, 6.6), (24, 6.6), (17, 9.4), (12, 9.0), (9, 6.0)])
    g = lambda y, z: (y - 9) / 53.0  # noqa: E731
    steel(v, blade, g, lo=4, hi=12, lames=lambda y, z: y - 9 - 0.8 * abs(z + 0.5) + 4 if y - 0.8 * abs(z + 0.5) < 23 else None)
    for y in range(27, 51):  # 피홈
        for z in (-1, 0):
            v.paint(y, z, STEEL, 0 if y < 47 else 3)
    for y in (28, 33, 38, 43):
        v.paint(y, -1, RIM, 2)
        v.paint(y, 0, RIM, 2)
    studs(v, ((13, -4), (13, 3), (19, -4), (19, 3)), 1.125)
    for sg in (1, -1):
        for y, z in C.poly_cells(sg_pts([(4, 1), (8, 1), (8, 8), (10.6, 12), (10.6, 15.4), (1.4, 15.4), (1.4, 12), (4, 8)], sg)):
            v.put(y, z, 1.375, IRON)
        for y, z in C.poly_cells(sg_pts([(3.4, 12), (8.6, 12), (8.6, 14.4), (3.4, 14.4)], sg)):
            v.put(y, z, 1.5, STEEL, 9)
    v.rect(3, 10, -3, 3, 1.5, IRON)
    K.gem(d, 6.4, 0, 2.8, 2.0, SAPH, emit=4, name="saph")
    C.grip(v, LOOK, -6, 3)
    pommel(v, -7)
    return d


def dagger():
    """단검 — 앞으로 휜 외날. 등에 검은 쇠를 대고 못 셋"""
    d = design("dagger", "푸른 강철 단검")
    v = d.vox
    cells = K.band([(5.0, 0.0), (10.0, 1.0), (15.0, -0.2), (19.0, -3.8), (21.6, -8.6), (22.0, -13.4)], [2.8, 3.6, 3.3, 2.5, 1.4, 0.4])
    C.bent(v, cells, 1, STEEL, RIM, t=0.875, light=(6, 12), dark=(2, 8), split=0.0)
    for (y, z), (g, u) in cells.items():
        if u < -0.38 and g < 0.62:
            v.put(y, z, 1.0, IRON)
    studs(v, ((8, 2), (12, 2), (16, 1)), 1.25)
    for sg in (1, -1):
        for y, z in C.poly_cells(sg_pts([(2, 1), (5, 1), (5, 5), (7, 8), (1, 8), (2, 5)], sg)):
            v.put(y, z, 1.0, IRON)
    v.rect(2, 6, -2, 2, 1.125, IRON)
    K.gem(d, 3.8, 0, 1.9, 1.5, SAPH, emit=4, name="saph")
    K.grip(v, -3, 2, HIDE, CORD, IRON, 0.625, 3, 6)
    v.stamp(-4, -2, ["IIII", "ISSI", ".II."], {"I": (IRON, 0.875), "S": (STEEL, 1.0)})
    return d


def axe():
    """도끼 — 수염 도끼. 넓은 날에 겹판이 비스듬히 겹치고, 뒤에는 쇠망치 머리"""
    d = design("axe", "푸른 강철 도끼")
    v = d.vox
    C.haft(v, LOOK, -11, 37, rings=(-11, 7, 36), wrap=(-7, 7))
    head = C.poly_cells([(33, -1), (35, -8), (41, -14.4), (46, -17.4), (41, -21.4), (32, -24.4), (22, -24.8), (11, -22.8), (1, -18), (5, -13), (13, -8), (16, -1)])
    g = lambda y, z: min(1.0, max(0.0, (-z - 1) / 23.0))  # noqa: E731
    steel(v, head, g, t=1.0, lo=2, hi=11, edge=lambda y, z: z < -12 and (z < -17 or y > 40 or y < 6), lames=lambda y, z: -z + 0.12 * abs(y - 23) if z > -16 else None, period=5)
    v.rect(15, 34, -3, 3, 1.625, IRON)
    for y in (17, 24, 31):
        studs(v, ((y, -2), (y, 1)), 1.875)
    for y, z in C.poly_cells([(29, 3), (30, 6), (31.4, 6), (31.4, 11), (17.6, 11), (17.6, 6), (19, 6), (20, 3)]):
        v.put(y, z, 1.75 if z < 9 else 2.0, IRON if z < 9 else STEEL, 0 if z < 9 else lv((y - 17) / 14.0, 5, 10))
    v.rect(9, 11, -2, 2, 1.375, IRON)
    pommel(v, -11)
    return d


def lance():
    """창 — 넓은 날창. 날 밑에 초승달 꼴 걸이 둘, 자루까지 내려온 쇠띠에 못"""
    d = design("lance", "푸른 강철 창")
    v = d.vox
    C.haft(v, LOOK, -17, 28, rings=(-17, -8, 7), wrap=(-7, 7))
    blade = C.poly_cells([(27, -2.6), (32, -6.4), (38, -7.4), (62, 0), (38, 7.4), (32, 6.4), (27, 2.6)])
    steel(v, blade, lambda y, z: (y - 27) / 35.0, t=1.0, lo=4, hi=12, lames=lambda y, z: y - 27 - 0.8 * abs(z + 0.5) + 6 if y - 0.8 * abs(z + 0.5) < 36 else None, period=5)
    for y in range(38, 53):
        for z in (-1, 0):
            v.paint(y, z, STEEL, 0 if y < 50 else 3)
    for sg in (1, -1):
        wing = C.poly_cells(sg_pts([(22, 2), (22, 6), (25, 10), (33, 14.6), (30, 8.6), (27, 5.4), (27, 2)], sg))
        steel(v, wing, lambda y, z: (y - 20) / 13.0, t=1.0, lo=3, hi=10, edge=lambda y, z: abs(z + 0.5) > 7)
    v.rect(18, 28, -2, 2, 1.5, IRON)
    v.rect(26, 28, -3, 3, 1.75, IRON)
    for y in (19, 23):
        studs(v, ((y, -1), (y, 0)), 1.75)
    K.gem(d, 27, 0, 2.4, 2.25, SAPH, emit=4, name="saph")
    pommel(v, -17)
    return d


def scythe():
    """낫 — 싸움낫. 두꺼운 쇠등을 따라 못을 박은 큰 외날"""
    d = design("scythe", "푸른 강철 낫")
    v = d.vox
    C.haft(v, LOOK, -21, 42, rings=(-21, -9, 8, 20), wrap=(-8, 8))
    cells = K.band([(38.0, -1.0), (41.0, -11.0), (38.6, -21.0), (31.0, -29.6), (20.6, -35.4), (10.0, -38.0)], [5.4, 5.9, 5.4, 4.2, 2.6, 0.5])
    C.bent(v, cells, 1, STEEL, RIM, t=0.875, light=(6, 12), dark=(3, 9), split=-0.1)
    for (y, z), (g, u) in cells.items():
        if u < -0.52 and g < 0.72:
            v.put(y, z, 1.125, IRON)
        elif g < 0.3 and (g * 60) % 6 < 1.2 and u < 0.8:
            v.paint(y, z, STEEL, 2)
    for g0 in (0.12, 0.26, 0.4, 0.54):
        c = min(cells, key=lambda c: abs(cells[c][0] - g0) * 40 + abs(cells[c][1] + 0.74))
        studs(v, (c,), 1.375)
    v.rect(33, 44, -3, 3, 1.75, IRON)
    for y, z in C.poly_cells([(43, 3), (45, 9), (41, 11), (35, 11), (33, 9), (35, 3)]):
        v.put(y, z, 1.5, IRON if z < 9 else STEEL, 0 if z < 9 else 8)
    studs(v, ((35, -2), (35, 1), (41, -2), (41, 1)), 2.0)
    K.gem(d, 38.4, 0, 2.6, 2.25, SAPH, emit=4, name="saph")
    pommel(v, -21)
    return d


def hammer():
    """망치 — 공성 망치. 양 끝이 벌어진 푸른 강철 덩이 둘을 검은 쇠 몸통에 물렸다"""
    d = design("hammer", "푸른 강철 망치")
    v = d.vox
    C.haft(v, LOOK, -13, 13, rings=(-6, 6), wrap=(-5, 5))
    v.rect(12, 25, -6, 6, 4.0, IRON)
    for y in (12, 24):
        v.rect(y, y + 1, -6, 6, 3.5, IRON)
    for sg in (1, -1):
        for zc, h, x in ((6, 7, 4.5), (7, 8, 5.0), (8, 9, 5.5), (9, 9, 5.5), (10, 9, 5.5), (11, 9, 5.5), (12, 9, 5.5), (13, 8, 5.0)):
            z = zs(zc, sg)
            for y in range(18 - h, 19 + h):
                k = min(y - 18 + h, 18 + h - y)
                q = (y - 9) / 18.0
                if k == 0:
                    v.put(y, z, x - 1.0, RIM if zc >= 12 else STEEL, lv(q, 1, 5) if zc >= 12 else lv(q, 5, 11))
                elif zc == 13:
                    v.put(y, z, x, RIM, lv(q, 1, 5))
                elif zc in (6, 9):
                    v.put(y, z, x + (0.25 if zc == 9 else 0), IRON)
                else:
                    v.put(y, z, x, STEEL, lv(q, 3, 11))
        for y in (13, 18, 23):
            v.put(y, zs(9, sg), 6.0, STUD, 3)
    for y, z in C.poly_cells([(18.5, -5.4), (24, 0), (18.5, 5.4), (13, 0)]):
        v.put(y, z, 4.375, STEEL, lv((y - 12) / 12.0, 5, 11))
    K.gem(d, 18.5, 0, 3.0, 5.0, SAPH, emit=4, name="saph")
    for i in range(5):  # 위로 솟은 쇠뿔
        w = 2 if i < 3 else 1
        v.rect(25 + i, 26 + i, -w, w, 1.5 - 0.25 * i, IRON if i < 3 else STEEL, 0 if i < 3 else 10)
    v.rect(8, 12, -2, 2, 1.75, IRON)
    pommel(v, -13)
    return d


def shield():
    """방패 — 기사단 방패. 검은 쇠 테에 못을 두르고, 푸른 판 위에 은빛 V 줄 둘"""
    d = design("shield", "푸른 강철 방패")
    v = d.vox
    cells = C.poly_cells([(20, -11), (22, 0), (20, 11), (4, 12), (-8, 8.4), (-18, 0), (-8, -8.4), (4, -12)])
    dist = K.edge_dist(cells)
    for (y, z), k in sorted(dist.items()):
        q = (y + 18) / 40.0
        s = y - 0.75 * (11 - abs(z + 0.5)) * -1 - 11  # V 줄의 높이 (가운데가 낮음)
        if k <= 1:
            m, a, x = IRON, 0, 2.375 if k == 0 else 2.5
        elif k == 2:
            m, a, x = STEEL, 1, 1.875
        elif -1.6 < s < 2.4 or -9.6 < s < -6.6:
            m, a, x = RIM, lv(q, 1, 5), 2.375
        else:
            m, a, x = STEEL, max(1, min(12, lv(q, 3, 10) + (2 if z < 0 else -1))), 2.0
        v.put(y, z, 0, m, a, x0=1.0, x1=x)
    for y, z in ((19, 0), (17, 6), (10, 10), (2, 10), (-6, 7), (-12, 3)):
        for sg in (1, -1):
            v.put(y, zs(z, sg), 0, STUD, 3, x0=1.0, x1=2.875)
    v.rect(14, 20, -3, 3, 0, IRON, x0=1.0, x1=2.625)
    K.gem(d, 17, 0, 2.6, 0.75, SAPH, x=2.6, emit=4, name="saph")
    v.rect(-3, 3, -1, 1, 0.0, HIDE, x0=-0.5, x1=0.5)
    for y in (-4, 3):
        v.rect(y, y + 1, -1, 1, 0.0, IRON, x0=-0.5, x1=1.0)
    return C.L.lift(d)


def bow():
    """활 — 쇠활. 푸른 강철 판 세 겹을 겹쳐 만든 팔, 끝에는 검은 쇠 고리"""
    d = design("bow", "푸른 강철 활")
    v = d.vox
    for sg in (1, -1):
        def m(p):
            return (p[0] * sg, p[1])
        cells = K.band([m(p) for p in ((3.0, -3.0), (9.0, -7.4), (16.0, -7.6), (22.0, -3.6), (27.0, 2.6), (31.0, 6.0))], [2.8, 3.1, 2.8, 2.3, 1.7, 0.6])
        dist = K.edge_dist(set(cells))
        for (y, z), (g, u) in sorted(cells.items()):
            out = u * sg > 0
            p = (g + 0.06 * abs(u)) / 0.3
            seg = p % 1.0
            if dist[(y, z)] == 0 and out:
                v.put(y, z, 0.375, RIM, lv(g, 1, 6))
            elif seg < 0.14 and p > 0.5:
                v.put(y, z, 1.125, IRON)
            else:
                v.put(y, z, 0.875 if p < 2 else 0.75, STEEL, max(0, min(13, lv(seg, 4, 10) + (2 if out else -2))))
        for p in ((12, -9), (19, -7)):
            studs(v, (m(p),), 1.375)
        for y, z in C.poly_cells([m(p) for p in ((29, 4.4), (33.6, 6.4), (33.6, 8.4), (28.4, 7.4))]):
            v.put(y, z, 0.875, IRON)
    d.box(-0.125, 0.125, -30.5, 30.5, 5.75, 6.05, K.flat_mat("#b8cce0", "#e8f2fc"), 4, name="string", faces=("west", "east", "north", "south"))
    v.rect(-4, 4, -4, -1, 0.875, HIDE)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -4, -1, 1.0, CORD, 6)
    for y in (-5, 4):
        v.rect(y, y + 1, -7, -1, 1.375, IRON)
    v.rect(-4, 4, -7, -4, 1.25, IRON)
    K.gem(d, 0, -5.6, 2.6, 1.75, SAPH, emit=4, name="saph")
    return d


def wand():
    """완드 — 네 날 지팡이. 벼린 강철 날 넷이 푸른 수정 하나를 에워쌌다"""
    d = design("wand", "푸른 강철 완드")
    v = d.vox
    C.haft(v, LOOK, -13, 24, rings=(-13, -6, 5, 13), wrap=(-5, 5))
    for sg in (1, -1):  # 앞뒤 날 둘
        cells = K.band(sg_pts([(23.0, 2.0), (28.0, 7.6), (36.0, 10.0), (44.0, 8.0), (53.0, 1.6)], sg), [2.4, 2.9, 2.7, 2.1, 0.5])
        C.bent(v, cells, -sg, STEEL, RIM, t=0.875, light=(6, 12), dark=(3, 9), split=0.0)
        spk = C.poly_cells(sg_pts([(30, 9), (34, 11), (41, 16), (37, 9.6)], sg))
        steel(v, spk, lambda y, z: (y - 30) / 11.0, t=0.75, edge=lambda y, z: y > 36)
        for sx in (1, -1):  # 양옆 날 (두께 쪽)
            for y0, y1, a, b in ((24, 27, 2.0, 4.5), (27, 31, 4.0, 6.5), (31, 40, 6.0, 8.0), (40, 44, 5.0, 7.0), (44, 48, 3.0, 5.5)):
                for y in range(y0, y1):
                    v.put(y, zs(0, sg), 0, STEEL if b < 7.5 else RIM, lv((y - 24) / 24.0, 5, 12) if b < 7.5 else 3, x0=min(sx * a, sx * b), x1=max(sx * a, sx * b))
    C.octo(v, 21, 3, 3, IRON)
    C.octo(v, 24, 1, 4, STEEL, 9)
    K.gem(d, 37, 0, 5.4, 2.75, SAPH, emit=10, name="saph")
    v.rect(26, 32, -1, 1, 1.0, IRON)
    pommel(v, -13)
    return d


def scepter():
    """홀 — 날개 철퇴. 강철 날개 여섯을 둘러 박은 기사단의 철퇴"""
    d = design("scepter", "푸른 강철 홀")
    v = d.vox
    C.haft(v, LOOK, -11, 28, rings=(-11, 8, 15, 21), wrap=(-8, 8))
    v.rect(27, 52, -2, 2, 2.0, IRON)
    for sg in (1, -1):
        wing = C.poly_cells(sg_pts([(29, 2), (34, 9.6), (38, 13.0), (43, 13.0), (48, 8.0), (51, 2)], sg))
        steel(v, wing, lambda y, z: (y - 29) / 22.0, t=1.0, lo=4, hi=12, edge=lambda y, z: abs(z + 0.5) > 5, lames=lambda y, z: abs(z + 0.5) if abs(z + 0.5) < 8 else None, period=4)
        for sx in (1, -1):  # 비스듬한 날개 (두께 쪽)
            for y0, y1, b in ((30, 33, 5.0), (33, 37, 8.0), (37, 44, 10.0), (44, 48, 7.0), (48, 50, 4.0)):
                for y in range(y0, y1):
                    v.put(y, zs(0, sg), 0, STEEL, lv((y - 29) / 22.0, 4, 11), x0=min(sx * 2.0, sx * b), x1=max(sx * 2.0, sx * b))
            for y in range(37, 44):
                v.put(y, zs(0, sg), 0, RIM, lv((y - 36) / 8.0, 1, 5), x0=min(sx * 10.0, sx * 11.0), x1=max(sx * 10.0, sx * 11.0))
    for y, w, t in ((52, 3, 3.0), (53, 3, 3.0), (54, 2, 2.0)):
        v.rect(y, y + 1, -w, w, t, IRON)
    for i in range(7):
        w = 2 if i < 3 else 1
        v.rect(55 + i, 56 + i, -w, w, max(0.5, 1.75 - 0.25 * i), STEEL if i < 5 else RIM, 8 + i // 2 if i < 5 else 5)
    for y in (27, 50):
        v.rect(y, y + 2, -3, 3, 3.0, IRON)
    K.gem(d, 40, 0, 2.8, 2.75, SAPH, emit=4, name="saph")
    pommel(v, -11)
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (110, 170, 255)
NOTES = {"sword": "기사단의 큰칼", "dagger": "못 박은 외날", "axe": "수염 도끼", "lance": "넓은 날창", "scythe": "싸움낫", "hammer": "공성 망치", "shield": "기사단 방패",
         "bow": "겹판 쇠활", "wand": "네 날 지팡이", "scepter": "날개 철퇴"}
icon = C.icon_maker(np.concatenate([_hx("#0d1119", "#1b2331", "#303b4e", "#50607a"), _steps(9, "#0f2454", "#1a3f8a", "#285fc0", "#3f84ea", "#66a8fc", "#98caff", "#eef8ff"), _hx("#371e0f", "#83522e", "#c08a50"), _hx("#a9c2dc")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
