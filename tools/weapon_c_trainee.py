#!/usr/bin/env python3
"""수련생 무기 (일반 · 0렙) — 컨셉 무기 새 디자인 14번 (2026-12-30, 사용자 "일반 등급 만들자").

디자인 — 「수련장의 연습 무기」: 한마당 수련장에 걸려 있는 나무 무기. 꿀빛 나무를 두툼하게 깎고, 붉은 천을 질끈 묶고, 손잡이에는 흰 무명을 감았다.
  · 꿀빛 나무 + 붉은 천 · 연습하다 찍힌 자국 · 흰 무명 손잡이. 빛나는 것 · 움직이는 것 없음
방식 · 규칙은 weapon_c_abyss.py 와 같음 (일반이라 면을 더 적게 — 60 ~ 170).

  python3 tools/weapon_c_trainee.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, _hx, _steps, design, grad, lv, metal, sg_pts, zs  # noqa: E402

WOOD = grad("twood", 12, "#7a3a0e", "#b4641c", "#e09434", "#fabc58", "#ffe09a", emit=2)
RIM = grad("trim", 7, "#ffcc70", "#ffe2a0", "#fff3cc", emit=5, edge=False)
DARK = metal("tdark", "#2c1206", "#50260f", "#7a3e1a", "#a65c2a", "#d08644")
CLOTH = grad("tcloth", 8, "#80101a", "#bc1a24", "#ec383a", "#ff7262", emit=2)
COTTON = grad("tcotton", 8, "#c8a878", "#ecd4a4", "#fff2cc", emit=1)
GRIP = metal("tgrip", "#8a6a40", "#bc9860", "#e6c88c", "#fae6b8", "#fff8e0")
CORD = grad("tcord", 10, "#8c1018", "#c82028", "#f04840", emit=1)
LOOK = C.Look(DARK, WOOD, RIM, CLOTH, GRIP, CORD, 5, n_plate=12)


def wood(v, cells, g, t=0.875, edge=None, lo=2, hi=10, along=True, nick=()):
    """깎은 나무: 결이 길게 흐름 (세 칸마다 한 단 어두움), edge(y, z) 인 가장자리 = 얇고 밝은 날. nick = 찍힌 자국의 가운데"""
    for (y, z), k in sorted(K.edge_dist(cells).items()):
        if any(abs(y - a) + abs(z - b) < 2 for a, b in nick):
            continue
        q = lv(g(y, z), lo, hi)
        if k == 0 and edge and edge(y, z):
            v.put(y, z, 0.375, RIM, lv(g(y, z), 1, 6))
        else:
            v.put(y, z, t - (0.25 if k == 0 else 0), WOOD, max(0, q - (2 if (z if along else y) % 4 == 1 else 0) - (1 if z > 1 else 0)))


def tie(v, cells, t, tail=None):
    """붉은 천: cells 의 칸을 두르고 매듭 (tail = (y, z)) 에서 두 자락이 늘어짐"""
    for y, z in cells:
        v.put(y, z, t, CLOTH, 5 if y % 2 else 3)
    if tail:
        y, z = tail
        v.rect(y - 2, y + 2, z, z + 3, t + 0.25, CLOTH, 6)
        for pts, w in (([(y, z + 2), (y - 4, z + 6), (y - 11, z + 7)], (1.5, 1.9, 1.7)), ([(y, z + 2), (y - 1, z + 8), (y - 6, z + 12.4)], (1.5, 1.8, 1.6))):
            for (yy, zz), (g, u) in K.band(pts, list(w)).items():
                if not v.has(yy, zz):
                    v.put(yy, zz, 0.375, CLOTH, lv(1 - g, 2, 6))


def sword():
    """검 — 넓은 목검. 날에 찍힌 자국이 셋, 붉은 천을 질끈 묶었다"""
    d = design("sword", "수련생 검")
    v = d.vox
    cells = C.poly_cells([(9, -5.4), (13, -7.6), (45, -8.0), (57, -5.2), (65, 2.0), (55, 5.4), (44, 6.4), (13, 6.4), (9, 4.6)])
    wood(v, cells, lambda y, z: (y - 9) / 54.0, t=1.0, edge=lambda y, z: z < 0 or y > 54, nick=((27, -8), (38, -8), (49, -8)))
    for y in range(24, 50):
        v.paint(y, 0, WOOD, 1)
    tie(v, [(y, z) for y in range(13, 19) for z in range(-8, 7)], 1.25, tail=(16, 6))
    for sg in (1, -1):
        for y, z in C.poly_cells(sg_pts([(3, 0), (9, 0), (9, 9), (7.6, 12.4), (3, 12.4)], sg)):
            v.put(y, z, 1.375, DARK)
    C.hilt(v, LOOK)
    return d


def dagger():
    """단검 — 나무를 깎아 만든 발톱"""
    d = design("dagger", "수련생 단검")
    v = d.vox
    cells = K.band([(5.0, 0.0), (10.0, 1.0), (15.0, -0.2), (19.0, -3.8), (21.8, -8.6), (22.2, -13.6)], [2.8, 3.8, 3.6, 2.8, 1.7, 0.4])
    C.bent(v, cells, 1, WOOD, RIM, t=0.875, light=(5, 11), dark=(2, 7), split=0.0)
    tie(v, [(y, z) for y in range(7, 10) for z in range(-3, 5)], 1.125, tail=(8, 4))
    v.rect(2, 6, -4, 4, 1.0, DARK)
    K.grip(v, -3, 2, GRIP, CORD, DARK, 0.625, 3, 5)
    v.rect(-6, -3, -2, 2, 0.875, DARK)
    return d


def axe():
    """도끼 — 통나무를 깎은 도끼. 날을 따라 붉은 줄을 칠하고 자루에 흰 무명을 감아 묶었다"""
    d = design("axe", "수련생 도끼")
    v = d.vox
    C.pole(v, LOOK, "axe")
    head = C.poly_cells([(32, -1), (34, -8), (45, -19), (40, -24), (23.5, -27), (7, -24), (2, -19), (13, -8), (15, -1)])
    r = lambda y, z: -z + 0.10 * abs(y - 23.5)  # noqa: E731
    wood(v, head, lambda y, z: -z / 26.0, t=1.125, edge=lambda y, z: z < -17, along=False, nick=((14, -26), (31, -26)))
    for (y, z) in head:
        if 18.2 <= r(y, z) < 21.2 and v.has(y, z) and z > -23:
            v.paint(y, z, CLOTH, 5)
    for y in range(14, 33):
        for z in range(-3, 3):
            v.put(y, z, 1.625, COTTON, 6 if (y + z) % 6 > 1 else 2)
    v.rect(17, 30, 3, 9, 1.5, DARK)
    return d


def lance():
    """창 — 나무 창날과 붉은 술. 연습 상대가 다치지 않게 끝을 비스듬히 깎았다"""
    d = design("lance", "수련생 창")
    v = d.vox
    C.pole(v, LOOK, "lance")
    cells = C.poly_cells([(28, -3), (33, -7.4), (40, -8.0), (64, 0.6), (40, 7.4), (33, 6.6), (28, 3)])
    wood(v, cells, lambda y, z: (y - 28) / 34.0, t=1.0, edge=lambda y, z: y > 33, nick=((46, -6),))
    for y in range(34, 54):
        v.paint(y, 0, WOOD, 1)
    for z in range(-7, 7):  # 붉은 술
        n = (12, 9, 13, 10, 12, 8, 6)[int(abs(z + 0.5))]
        for q in range(n):
            v.put(24 - q, z, max(0.5, 1.75 - 0.25 * int(abs(z + 0.5))), CLOTH, max(0, lv(1 - q / 13.0, 1, 6) - (2 if z % 2 else 0)))
    v.rect(24, 29, -3, 3, 1.875, DARK)
    v.rect(26, 27, -3, 3, 2.0, COTTON, 6)
    return d


def scythe():
    """낫 — 휜 나뭇가지를 그대로 깎은 낫"""
    d = design("scythe", "수련생 낫")
    v = d.vox
    C.pole(v, LOOK, "scythe")
    cells = K.band([(38.0, -1.0), (41.0, -11.0), (38.4, -21.0), (31.0, -29.4), (20.8, -35.2), (10.0, -37.8)], [5.0, 5.8, 5.6, 4.5, 2.9, 0.5])
    C.bent(v, cells, 1, WOOD, RIM, t=1.0, light=(5, 11), dark=(2, 8), split=-0.1)
    for y, z in ((34, -14), (22, -30)):  # 찍힌 자국
        for yy in range(y - 2, y + 1):
            v.erase(yy, z)
    tie(v, [c for c, (g, u) in cells.items() if 0.12 < g < 0.2], 1.25)
    for y in range(32, 45):
        for z in range(-3, 3):
            v.put(y, z, 1.625, COTTON, 6 if (y + z) % 6 > 1 else 2)
    tie(v, [], 1.375, tail=(38, 3))
    return d


def hammer():
    """망치 — 떡메. 통나무 양 끝을 천으로 동여맸다"""
    d = design("hammer", "수련생 망치")
    v = d.vox
    C.pole(v, LOOK, "hammer")
    C.block(v, 10, 28, -14, 14, 5.5, WOOD, lambda y, z: max(1, lv((y - 10) / 17.0, 3, 9) - (2 if y % 4 == 1 else 0) + (2 if z in (-14, 13) else 0)), cut=1.25)
    for z0 in (-11, 8):
        C.block(v, 10, 28, z0, z0 + 3, 5.875, CLOTH, lambda y, z: 5 if z % 3 != 1 else 3, cut=1.25)
    C.block(v, 11, 27, -3, 3, 5.875, DARK, cut=1.0)
    v.rect(7, 11, -2, 2, 1.625, DARK)
    v.rect(28, 31, -2, 2, 1.625, DARK)
    tie(v, [], 1.5, tail=(24, 14))
    return d


def shield():
    """방패 — 과녁. 여덟모 판자에 붉은 과녁을 칠했고, 누가 쏜 화살 하나가 아직 꽂혀 있다"""
    d = design("shield", "수련생 방패")
    v = d.vox
    for y in range(-16, 21):
        for z in range(-14, 14):
            dy, dz = abs(y + 0.5 - 2.5) / 1.28, abs(z + 0.5)
            q = max(dy, dz, (dy + dz) * 0.735)
            if q >= 14:
                continue
            seam = z in (-6, 5)
            if q > 12:
                m, a, x = DARK, 0, 2.5
            elif q > 9:
                m, a, x = COTTON, 2 if seam else 6, 2.0
            elif q > 6:
                m, a, x = CLOTH, 2 if seam else 5, 2.125
            elif q > 3:
                m, a, x = COTTON, 2 if seam else 7, 2.0
            else:
                m, a, x = CLOTH, 6, 2.25
            v.put(y, z, 0, m, a, x0=1.0, x1=x)
    y, z = 7, 4  # 꽂힌 화살
    v.rect(y, y + 1, z, z + 1, 0, WOOD, 9, x0=2.0, x1=9.5)
    for dy, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        v.rect(y + dy, y + dy + 1, z + dz, z + dz + 1, 0, CLOTH, 6, x0=7.0, x1=9.5)
    C.hold(v, GRIP, DARK)
    return C.L.lift(d)


def bow():
    """활 — 두툼한 나무 활. 팔마다 흰 무명을 두 군데 감고 끝에 붉은 천을 맸다"""
    d = design("bow", "수련생 활")
    v = d.vox
    for sg in (1, -1):
        p, cells = C.limb(sg)
        dist = K.edge_dist(set(cells))
        for (y, z), (g, u) in sorted(cells.items()):
            w = u * sg
            if dist[(y, z)] == 0 and w > 0:
                v.put(y, z, 0.5, RIM, lv(g, 1, 5))
            else:
                v.put(y, z, 0.875, WOOD, max(0, lv(g, 3, 9) + (1 if w > 0 else -2)))
        for a, b, m, c in ((0.3, 0.4, COTTON, 6), (0.6, 0.68, COTTON, 6), (0.84, 0.93, CLOTH, 5)):
            for (y, z), (g, u) in cells.items():
                if a < g < b:
                    v.put(y, z, 1.125, m, c)
    C.string(d, "#e8d4a8", "#fff6dc")
    v.rect(-5, 5, -7, -1, 1.125, DARK)
    v.rect(-4, 4, -5, -1, 1.25, COTTON, 6)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -5, -1, 1.375, CLOTH, 5)
    return d


def wand():
    """완드 — 두 갈래 나뭇가지. 갈래 사이에 연습용 수정 하나를 붉은 끈으로 매달았다"""
    d = design("wand", "수련생 완드")
    v = d.vox
    C.pole(v, LOOK, "wand")
    for sg, pts, w in ((1, [(22, 0), (27, 4.6), (34, 9.0), (43, 9.6), (52, 6.4), (60, 7.6)], [2.4, 2.6, 2.4, 2.1, 1.7, 0.5]), (-1, [(22, 0), (27, -4.6), (34, -9.4), (42, -10.4), (49, -8.4), (54, -10.0)], [2.4, 2.6, 2.4, 2.1, 1.6, 0.5])):
        for (y, z), (g, u) in K.band(pts, w).items():
            v.put(y, z, 1.375 - 0.625 * g, WOOD, max(0, lv(g, 3, 10) + (1 if u * sg > 0 else -1)))
    for pts in ([(39, 10), (43, 14.6), (49, 15.4)], [(36, -10), (39, -14.4), (44, -15.0)]):  # 곁가지
        for (y, z), (g, u) in K.band(pts, [1.5, 1.3, 0.5]).items():
            if not v.has(y, z):
                v.put(y, z, 0.625, WOOD, lv(g, 5, 10))
    for z in range(-9, 9):
        v.rect(43, 44, z, z + 1, 0.375, CLOTH, 5)
    K.gem(d, 37, 0, 5.0, 2.0, K.gem_mat("#9c5a10", "#e09a24", "#ffd258", "#ffedaa", "#ffffff", still=True), emit=8, name="stone")
    for y in (20, 24):
        v.rect(y, y + 2, -3, 3, 1.75, CLOTH, 5)
    return d


def scepter():
    """홀 — 교관의 방망이. 옹이를 그대로 남긴 여덟모 머리에 붉은 띠"""
    d = design("scepter", "수련생 홀")
    v = d.vox
    C.pole(v, LOOK, "scepter")
    for y0, y1, r in ((27, 30, 4), (30, 34, 6), (34, 48, 8), (48, 51, 6), (51, 54, 4)):
        C.octo(v, y0, y1 - y0, r, WOOD, lv((y0 - 24) / 30.0, 3, 10))
    for y in (36, 45):
        C.octo(v, y, 2, 8.5, CLOTH, 5)
    for sg in (1, -1):  # 옹이
        for y, z, n in ((41, 8, 6), (32, 6, 5), (50, 6, 5)):
            C.spike(v, y, z * sg, 62 * sg, n, 4.6, WOOD, RIM, t=1.5, light=(5, 11), dark=(2, 7))
        for y in (40, 41):
            v.put(y, zs(0, sg), 9.5, WOOD, 9)
    for i in range(4):
        w = 3 if i < 2 else 2
        v.rect(54 + i, 55 + i, -w, w, 2.5 - 0.5 * i, WOOD, 9 + i // 2)
    tie(v, [], 1.5, tail=(25, 3))
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (232, 176, 100)
NOTES = {"sword": "넓은 목검", "dagger": "나무 발톱", "axe": "통나무 도끼", "lance": "붉은 술 창", "scythe": "휜 가지 낫", "hammer": "떡메", "shield": "과녁 방패",
         "bow": "나무 활", "wand": "두 갈래 가지", "scepter": "교관의 방망이"}
icon = C.icon_maker(np.concatenate([_hx("#2c1206", "#50260f", "#7a3e1a"), _steps(8, "#7a3a0e", "#b4641c", "#e09434", "#fabc58", "#fff3cc"), _hx("#80101a", "#bc1a24", "#ec383a", "#ff7262"), _hx("#ecd4a4")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
