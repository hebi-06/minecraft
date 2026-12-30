#!/usr/bin/env python3
"""들녘 무기 (일반 · 5렙) — 컨셉 무기 새 디자인 16번 (2026-12-30).

디자인 — 「농장 섬의 가을걷이」: 잘 여문 밀짚과 멧돼지 엄니로 만든 농부의 무기. 엄니가 날이 되고, 밀 이삭이 코등이에서 부채처럼 벌어진다.
  · 황금빛 밀짚 묶음 · 상앗빛 엄니 · 초록 끈과 잎 · 농장 물건 (쇠스랑 · 건초 더미 · 해바라기 · 허수아비). 빛나는 것 · 움직이는 것 없음
방식 · 규칙은 weapon_c_abyss.py 와 같음 (일반이라 면을 더 적게).

  python3 tools/weapon_c_field.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, _hx, _steps, design, grad, lv, metal, sg_pts, zs  # noqa: E402

STRAW = grad("fstraw", 12, "#8a4c04", "#c87e0c", "#f4b41c", "#ffd84c", "#fff0a0", emit=3)
TUSK = grad("ftusk", 10, "#b87c44", "#e8b878", "#ffe2ae", "#fff6dc", emit=3)
RIM = grad("frim", 7, "#ffe8b4", "#fff6d8", "#ffffff", emit=7, edge=False)
WOOD = metal("fwood", "#2e1406", "#542a0e", "#80461c", "#ac6a32", "#d4965a")
LEAF = grad("fleaf", 8, "#1c5a10", "#3a9018", "#74cc30", "#c0f468", emit=2)
SEED = grad("fseed", 6, "#3a1606", "#6a2e0c", "#a0541c", emit=0)
CORD = grad("fcord", 10, "#1c5a10", "#3a9018", "#74cc30", emit=1)
LOOK = C.Look(WOOD, STRAW, RIM, LEAF, WOOD, CORD, 6, n_plate=12)


def straw(v, y0, y1, z0, z1, t, up=True, lo=3, hi=9):
    """짚 묶음: 세로 줄이 번갈아 밝고 어두움"""
    for y in range(y0, y1):
        q = (y - y0) / float(max(1, y1 - y0 - 1))
        for z in range(z0, z1):
            v.put(y, z, t - (0.25 if z in (z0, z1 - 1) else 0), STRAW, max(0, lv(q if up else 1 - q, lo, hi) - (2 if z % 2 else 0)))


def twine(v, y, z0, z1, t, h=2):
    v.rect(y, y + h, z0, z1, t, LEAF, 4)
    v.rect(y, y + 1, z0, z1, t, LEAF, 2)


def ear(v, y, z, ang, n, w=2.2, t=0.875):
    """밀 이삭: 알이 어긋나게 붙은 마름모 + 수염"""
    a = math.radians(ang)
    u, m = (math.cos(a), math.sin(a)), (-math.sin(a), math.cos(a))
    pts = [(y, z), (y + u[0] * n, z + u[1] * n)]
    for (yy, zz), (g, s) in K.band(pts, [0.8, w, w * 0.9, 0.5]).items():
        if g > 0.2 or not v.has(yy, zz):
            v.put(yy, zz, t if g > 0.2 else 0.5, STRAW, max(1, min(11, lv(g, 4, 11) - (3 if (int(g * n * 1.0) + (1 if s > 0 else 0)) % 3 == 0 else 0))) if g > 0.2 else 2)
    for s in (-0.5, 0.5):
        q = [(y + u[0] * n * 0.9, z + u[1] * n * 0.9), (y + u[0] * n * 1.35 + m[0] * s * 4, z + u[1] * n * 1.35 + m[1] * s * 4)]
        for yy, zz in K.line_cells((int(round(q[0][0])), int(round(q[0][1]))), (int(round(q[1][0])), int(round(q[1][1])))):
            if not v.has(yy, zz):
                v.put(yy, zz, 0.25, STRAW, 10)


def tusk(v, pts, w, inner=1, t=1.0):
    """엄니: 뿌리가 누렇고 끝이 흰, 안쪽이 밝은 날"""
    cells = K.band(pts, w)
    C.bent(v, cells, inner, TUSK, RIM, t=t, light=(4, 9), dark=(1, 7), split=0.0)
    return cells


def sword():
    """검 — 엄니 큰칼. 크게 휜 멧돼지 엄니가 날이고, 밀 이삭 넷이 코등이"""
    d = design("sword", "들녘 검")
    v = d.vox
    tusk(v, [(8.0, 1.0), (20.0, 3.4), (34.0, 3.0), (48.0, -0.6), (58.0, -6.0), (64.0, -12.4)], [5.4, 7.4, 7.0, 5.6, 3.6, 0.5], t=1.0)
    for sg in (1, -1):
        ear(v, 6, 3 * sg, 78 * sg, 13)
        ear(v, 5, 3 * sg, 112 * sg, 11)
    straw(v, 6, 15, -6, 7, 1.5)
    twine(v, 9, -6, 7, 1.75, 3)
    v.rect(3, 6, -3, 3, 1.375, WOOD)
    C.hilt(v, LOOK)
    return d


def dagger():
    """단검 — 새끼 멧돼지의 엄니"""
    d = design("dagger", "들녘 단검")
    v = d.vox
    tusk(v, [(5.0, 0.0), (10.0, 1.2), (15.0, 0.2), (19.0, -3.4), (21.8, -8.4), (22.0, -14.0)], [3.0, 3.8, 3.5, 2.7, 1.6, 0.4], t=0.875)
    ear(v, 4, 2, 60, 9, 1.8, 0.75)
    ear(v, 4, -2, -96, 7, 1.6, 0.75)
    straw(v, 3, 9, -4, 4, 1.0)
    twine(v, 5, -4, 4, 1.25)
    K.grip(v, -3, 2, WOOD, CORD, WOOD, 0.625, 3, 6)
    v.rect(-6, -3, -2, 2, 0.875, WOOD)
    return d


def axe():
    """도끼 — 엄니 셋을 부챗살처럼 묶은 장작 도끼"""
    d = design("axe", "들녘 도끼")
    v = d.vox
    C.pole(v, LOOK, "axe")
    blade = C.poly_cells([(29, -4), (34, -12), (45, -18), (40, -23.6), (30, -26.6), (17, -26.6), (7, -23.6), (2, -18), (13, -12), (18, -4)])
    dist = K.edge_dist(blade)
    for (y, z), k in sorted(dist.items()):
        r = math.hypot(y + 0.5 - 23.5, z + 0.5 - 2)
        if k == 0 and z < -17:
            v.put(y, z, 0.25, RIM, lv((y - 2) / 43.0, 1, 6))
        else:
            a = math.degrees(math.atan2(y + 0.5 - 23.5, -(z + 0.5) + 2))
            groove = min(abs(a - 13), abs(a + 13)) * math.pi / 180 * r < 0.8
            v.put(y, z, 0.75 if groove else 1.0, TUSK, 0 if groove else max(1, lv(r / 30.0, 0, 9) - (1 if a < 0 else 0)))
    straw(v, 14, 33, -6, 4, 1.75)
    for y in (16, 22, 28):
        twine(v, y, -6, 4, 2.0)
    for a in (48, 88, 128):
        ear(v, 23.5, 4, a, 12, 2.4, 1.0)
    return d


def lance():
    """창 — 쇠스랑. 엄니 세 가닥이 곧게 뻗는다"""
    d = design("lance", "들녘 창")
    v = d.vox
    C.pole(v, LOOK, "lance")
    for sg in (1, -1):
        tusk(v, sg_pts([(27.0, 1.0), (28.0, 7.0), (34.0, 10.4), (44.0, 10.0), (55.0, 7.4)], sg), [2.2, 2.6, 2.6, 2.1, 0.5], inner=sg, t=0.875)
    C.facets(v, C.poly_cells([(27, -2.6), (40, -3.4), (64, 0), (40, 3.4), (27, 2.6)]), (27, 0), (64, 0), TUSK, RIM, t=1.0, light=(4, 9), dark=(1, 7), edge=lambda y, z: y > 38)
    straw(v, 17, 30, -4, 4, 1.75)
    twine(v, 20, -4, 4, 2.0)
    twine(v, 26, -4, 4, 2.0)
    ear(v, 18, 3, 128, 11, 2.0)
    ear(v, 18, -3, -128, 11, 2.0)
    return d


def scythe():
    """낫 — 가을걷이 낫. 길게 휜 엄니와 이삭 한 다발"""
    d = design("scythe", "들녘 낫")
    v = d.vox
    C.pole(v, LOOK, "scythe")
    tusk(v, [(37.0, 0.0), (41.0, -10.0), (39.0, -20.6), (31.6, -29.6), (21.0, -35.4), (9.4, -38.0)], [5.0, 5.9, 5.5, 4.3, 2.7, 0.5], t=1.0)
    for a in (24, 52, 80):
        ear(v, 40, 2, a, 14, 2.4, 1.0)
    straw(v, 30, 46, -4, 4, 1.75)
    twine(v, 33, -4, 4, 2.0)
    twine(v, 41, -4, 4, 2.0)
    return d


def hammer():
    """망치 — 건초 더미. 꽉 눌러 묶은 건초를 통째로 휘두른다"""
    d = design("hammer", "들녘 망치")
    v = d.vox
    C.pole(v, LOOK, "hammer")

    def hay(y, z):
        h = float(K.cell_hash(np.array([y]), np.array([(z + 90) // 5]), 31)[0])
        return max(1, min(11, lv((y - 10) / 18.0, 4, 9) + (2 if h > 0.7 else -2 if h < 0.24 else 0) + (1 if z in (-14, 13) else 0)))
    C.block(v, 9, 29, -14, 14, 6.0, STRAW, hay, cut=0.75, ends=0.5)
    for z in (-9, 7):
        C.block(v, 9, 29, z, z + 2, 6.375, LEAF, lambda y, zz: 4 - (zz - z), cut=0.75)
    C.block(v, 9, 29, -2, 2, 6.375, WOOD, cut=0.75)
    for y, z, n in ((29, -12, 3), (29, -6, 2), (29, 4, 3), (29, 11, 2)):  # 삐져나온 짚
        v.rect(y, y + n, z, z + 1, 0.5, STRAW, 10)
    v.rect(7, 9, -2, 2, 1.625, WOOD)
    v.rect(29, 32, -2, 2, 1.625, WOOD)
    return d


def shield():
    """방패 — 해바라기. 꽃잎이 두 겹으로 벌어지고 씨가 촘촘한 한가운데"""
    d = design("shield", "들녘 방패")
    v = d.vox
    cy = 3.0
    for y in range(-16, 23):
        for z in range(-16, 16):
            dy, dz = (y + 0.5 - cy) / 1.14, z + 0.5
            r, a = math.hypot(dy, dz), math.degrees(math.atan2(dz, dy)) % 360
            f = (a / 30.0) % 1.0  # 꽃잎 열둘
            f2 = (a / 30.0 + 0.5) % 1.0
            p1 = 15.4 - 14.0 * abs(f - 0.5) ** 1.6
            p2 = 15.4 - 14.0 * abs(f2 - 0.5) ** 1.6
            if r < 7.2:
                ring = max(abs(dy), abs(dz), (abs(dy) + abs(dz)) * 0.72)
                v.put(y, z, 0, SEED, (3 if (y + z) % 2 else 1) if ring < 5 else 5, x0=1.0, x1=3.0 if ring < 5 else 2.75)
            elif r < p1:
                v.put(y, z, 0, STRAW, max(2, lv((r - 6) / 9.0, 4, 10) - (2 if abs(f - 0.5) > 0.3 else 0)), x0=1.0, x1=2.5)
            elif r < p2:
                v.put(y, z, 0, STRAW, lv((r - 6) / 9.0, 1, 5), x0=1.0, x1=2.0)
            elif r < 13.4:
                v.put(y, z, 0, LEAF, 2, x0=1.0, x1=1.625)
    for sg in (1, -1):  # 아래 잎 둘
        for y, z in C.poly_cells(sg_pts([(-11, 2), (-13, 9), (-18, 13), (-20, 8), (-17, 2)], sg)):
            if not v.has(y, z):
                v.put(y, z, 0, LEAF, 3 + (y + 20) // 3, x0=1.0, x1=1.75)
    C.hold(v, WOOD, WOOD)
    return C.L.lift(d)


def bow():
    """활 — 엄니 한 쌍을 짚으로 동여맨 활"""
    d = design("bow", "들녘 활")
    v = d.vox
    for sg in (1, -1):
        p, cells = C.limb(sg)
        C.bent(v, cells, sg, TUSK, RIM, t=0.875, light=(3, 9), dark=(0, 7), split=0.0)
        for (y, z), (g, u) in cells.items():
            if 0.28 < g < 0.38:
                v.put(y, z, 1.125, LEAF, 4 if y % 2 else 2)
        y, z, a = C.along(p, 0.33, side=2.4 * sg)
        ear(v, y, z, a - 52 * sg, 10, 2.0, 0.875)
    C.string(d, "#e8c878", "#fff0c0")
    for y in range(-6, 6):
        for z in range(-7, -1):
            v.put(y, z, 1.25, STRAW, 7 if z % 2 else 4)
    v.rect(-3, 3, -5, -1, 1.375, WOOD)
    for y in (-6, -3, 2, 5):
        v.rect(y, y + 1, -7, -1, 1.5, LEAF, 4)
    return d


def wand():
    """완드 — 밀 이삭 다발"""
    d = design("wand", "들녘 완드")
    v = d.vox
    C.pole(v, LOOK, "wand")
    for a, n, y in ((52, 17, 28), (-52, 17, 28), (27, 22, 30), (-27, 22, 30), (0, 27, 32)):
        ear(v, y, 0, a, n, 2.9, 1.5 if a == 0 else 1.125)
    for sg in (1, -1):
        for (y, z), (g, u) in K.band(sg_pts([(23, 1), (26, 8), (24, 15), (18, 19)], sg), [1.4, 2.6, 2.0, 0.5]).items():
            if not v.has(y, z):
                v.put(y, z, 0.5, LEAF, lv(g, 2, 7) - (1 if u < 0 else 0))
    straw(v, 20, 34, -4, 4, 1.875, lo=4, hi=8)
    twine(v, 25, -5, 5, 2.25, 3)
    return d


def scepter():
    """홀 — 허수아비 머리. 밀짚모자를 눌러쓴 자루 얼굴이 웃고 있다"""
    d = design("scepter", "들녘 홀")
    v = d.vox
    C.pole(v, LOOK, "scepter")
    for y0, y1, r in ((30, 32, 5), (32, 43, 7), (43, 44, 6)):
        C.octo(v, y0, y1 - y0, r, TUSK, 5 if y0 == 32 else 3)
    for sx in (1, -1):  # 얼굴 (양옆) — 단추 눈 · 꿰맨 입
        for y, z in ((39, -4), (39, 3), (38, -4), (38, 3), (39, -3), (39, 2), (38, -3), (38, 2)):
            v.put(y, z, 0, SEED, 0, x0=min(sx * 6.5, sx * 7.5), x1=max(sx * 6.5, sx * 7.5))
        for y, z in ((35, -4), (34, -3), (34, -2), (34, -1), (34, 0), (34, 1), (34, 2), (35, 3), (35, -2), (33, 0), (35, 1)):
            v.put(y, z, 0, SEED, 1, x0=min(sx * 6.5, sx * 7.25), x1=max(sx * 6.5, sx * 7.25))
    C.octo(v, 43, 2, 11, STRAW, 6)  # 모자 챙
    C.octo(v, 45, 2, 8, LEAF, 4)
    for y0, h, r, a in ((47, 3, 7, 7), (50, 3, 5, 8), (53, 2, 3, 9)):
        C.octo(v, y0, h, r, STRAW, a)
    for z in range(-6, 6):  # 목의 짚
        for y in range(25 + (2 if z % 3 == 0 else 0), 31):
            v.put(y, z, max(1.0, 3.5 - 0.5 * abs(z + 0.5)), STRAW, 8 if z % 2 else 5)
    twine(v, 29, -5, 5, 3.5)
    ear(v, 47, 6, 40, 11, 2.0)
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (244, 196, 80)
NOTES = {"sword": "엄니 큰칼", "dagger": "작은 엄니", "axe": "엄니 장작 도끼", "lance": "쇠스랑", "scythe": "가을걷이 낫", "hammer": "건초 더미", "shield": "해바라기",
         "bow": "엄니 활", "wand": "밀 이삭 다발", "scepter": "허수아비"}
icon = C.icon_maker(np.concatenate([_hx("#2e1406", "#542a0e", "#80461c"), _steps(7, "#8a4c04", "#c87e0c", "#f4b41c", "#ffd84c", "#fff0a0"), _hx("#b87c44", "#e8b878", "#ffe2ae", "#fff6dc"), _hx("#1c5a10", "#3a9018", "#74cc30")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
