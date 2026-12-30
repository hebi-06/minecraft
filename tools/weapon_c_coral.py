#!/usr/bin/env python3
"""산호 무기 (일반 · 15렙) — 컨셉 무기 새 디자인 18번 (2026-12-30).

디자인 — 「바다 섬의 붉은 산호」: 가지째 꺾어 온 산호가 그대로 무기. 뿌리는 진한 다홍, 가지 끝은 연한 살구색으로 바래고, 청록 끈 자루에 노란 불가사리가 붙어 있다.
  · 어긋나게 돋은 가지 · 다홍에서 살구색으로 번지는 색 · 청록 자루 · 노란 불가사리. 물결 (파란 파도 + 분홍 조개) 과 갈리게 붉은 산호와 청록 · 노랑으로
방식 · 규칙은 weapon_c_abyss.py 와 같음 (일반이라 면을 더 적게).

  python3 tools/weapon_c_coral.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, _hx, _steps, design, grad, lv, metal, sg_pts, zs  # noqa: E402

CORAL = grad("ccoral", 12, "#a00c30", "#dc2440", "#ff5044", "#ff8468", "#ffbe9c", "#ffeed8", emit=3)
RIM = grad("crim", 7, "#ffb498", "#ffdcc4", "#fff6ea", emit=6, edge=False)
TEAL = metal("cteal", "#02201f", "#073e3d", "#0f6660", "#1c978c", "#48d2c0")
STAR = grad("cstar", 8, "#e07404", "#ffae1c", "#ffdc68", "#fff6cc", emit=4)
CORD = grad("ccord", 10, "#c88c4c", "#f0c88c", "#fff0cc", emit=1)
SHELL = grad("cshell", 6, "#e8b890", "#ffe4c4", "#fffaf0", emit=3)
LOOK = C.Look(TEAL, CORAL, RIM, STAR, TEAL, CORD, 6, n_plate=12)


def branch(v, pts, ws, t=1.0, lo=2, hi=10, over=False, thin=0.4):
    """가지 하나: 뿌리는 진하고 끝은 바램, 위 · 앞을 보는 쪽이 밝음"""
    cells = K.band(pts, list(ws))
    for (y, z), (g, u) in sorted(cells.items()):
        if over or not v.has(y, z):
            v.put(y, z, max(0.5, round((t - thin * g) * 4) / 4.0), CORAL, max(0, min(11, lv(g, lo, hi) + (1 if u > 0.1 else -1))))
    return cells


def twigs(v, pts, spec, t=0.875, lo=4):
    """줄기 (꺾은선) 에서 어긋나게 돋는 가지: spec = [(자리 0~1, 쪽 ±1, 벌어지는 각, 길이, 폭)]"""
    for g, sg, ang, n, w in spec:
        y, z, a = C.along(pts, g, side=0.6 * sg)
        r = math.radians(a - ang * sg)
        r2 = math.radians(a - (ang - 24) * sg)
        m = (y + math.cos(r) * n * 0.6, z + math.sin(r) * n * 0.6)
        branch(v, [(y, z), m, (m[0] + math.cos(r2) * n * 0.5, m[1] + math.sin(r2) * n * 0.5)], (w, w * 0.86, 0.5), t, lo, 11)


def star(v, y, z, R, x0, x1, turn=0.0):
    """불가사리 (다섯 팔): 두께 x0 ~ x1 한쪽 면에"""
    for i in range(-R, R):
        for j in range(-R, R):
            dy, dz = i + 0.5, j + 0.5
            a = (math.degrees(math.atan2(dz, dy)) + turn) % 72
            r = math.hypot(dy, dz)
            top = R * (0.42 + 0.58 * abs(1 - 2 * min(a, 72 - a) / 72.0) ** 1.5)
            if r < top:
                mid = min(a, 72 - a) * math.pi / 180 * r < 0.8
                v.put(y + i, z + j, 0, STAR, max(0, lv(1 - r / R, 2, 6) + (1 if mid else -1)), x0=x0, x1=x1)


def pin(v, y, z, R, t):
    """양면에 붙은 작은 불가사리"""
    star(v, y, z, R, t, t + 0.375)
    star(v, y, z, R, -t - 0.375, -t)


def sword():
    """검 — 산호 가지 검. 굵은 줄기에서 가지가 어긋나게 돋아 톱날을 이룬다"""
    d = design("sword", "산호 검")
    v = d.vox
    pts = [(8.0, 0.0), (22.0, 0.8), (36.0, -0.8), (50.0, 0.6), (65.0, -0.6)]
    branch(v, pts, (6.2, 5.6, 4.6, 3.2, 0.5), 1.25, 1, 11, over=True)
    twigs(v, pts, [(0.10, 1, 52, 14, 2.6), (0.17, -1, 52, 14, 2.6), (0.28, 1, 50, 13, 2.4), (0.36, -1, 50, 13, 2.4), (0.47, 1, 48, 12, 2.2), (0.55, -1, 48, 11, 2.1), (0.66, 1, 46, 9, 1.9), (0.74, -1, 44, 8, 1.7)])
    for sg in (1, -1):
        for (y, z), (g, u) in K.band(sg_pts([(5.4, 1.0), (5.0, 7.0), (8.4, 12.4), (14.0, 14.0)], sg), [2.4, 2.3, 1.8, 0.5]).items():
            v.put(y, z, 1.375, TEAL)
    v.rect(3, 9, -3, 3, 1.5, TEAL)
    pin(v, 6, 0, 5, 1.5)
    C.hilt(v, LOOK)
    return d


def dagger():
    """단검 — 가지 하나를 간 발톱"""
    d = design("dagger", "산호 단검")
    v = d.vox
    pts = [(5.0, 0.0), (10.0, 1.2), (15.0, 0.0), (19.0, -3.6), (21.8, -8.4), (22.2, -14.0)]
    cells = K.band(pts, [2.9, 3.6, 3.3, 2.5, 1.5, 0.4])
    C.bent(v, cells, 1, CORAL, RIM, t=0.875, light=(5, 11), dark=(1, 7), split=0.0)
    twigs(v, pts, [(0.30, -1, 40, 6, 1.7), (0.52, -1, 40, 6, 1.6)], 0.625)
    v.rect(2, 6, -4, 4, 1.0, TEAL)
    pin(v, 4, 0, 4, 1.0)
    K.grip(v, -3, 2, TEAL, CORD, TEAL, 0.625, 3, 6)
    v.rect(-6, -3, -2, 2, 0.875, TEAL)
    return d


def axe():
    """도끼 — 부채산호. 부챗살 사이가 얇은 막으로 이어진 넓은 날"""
    d = design("axe", "산호 도끼")
    v = d.vox
    C.pole(v, LOOK, "axe")
    cy, cz = 23.5, 3.0
    S = {}
    for y in range(-6, 54):
        for z in range(-32, -2):
            dy, dz = y + 0.5 - cy, z + 0.5 - cz
            r, a = math.hypot(dy * 0.92, dz), math.degrees(math.atan2(dy * 0.92, -dz))
            top = 29.0 - 0.0009 * a * a * a / 60.0 * (1 if a > 0 else -1) - 5.0 * abs(((a + 90) / 15.0 + 0.5) % 1.0 - 0.5)
            if abs(a) < 58 and 4 < r < top and abs(dy) < 8 + 0.95 * max(0, -dz - 5):
                S[(y, z)] = (r / 29.0, a)
    dist = K.edge_dist(set(S))
    for (y, z), (g, a) in sorted(S.items()):
        rib = min((a + 90) % 15, 15 - (a + 90) % 15) * math.pi / 180 * g * 29 < 1.15
        if dist[(y, z)] == 0 and g > 0.6:
            v.put(y, z, 0.375, RIM, lv(g, 0, 6))
        else:  # (살과 막은 같은 두께 — 색으로만 갈라 면을 아낌)
            v.put(y, z, 1.25 if g < 0.36 else 0.875, CORAL, lv(g, 4, 11) if rib or g < 0.3 else lv(g, 1, 6))
    pts = [(23.5, 2.0), (24.0, 14.0)]
    twigs(v, pts, [(0.2, 1, 60, 12, 2.6), (0.3, -1, 60, 12, 2.6), (0.66, 1, 30, 11, 2.2), (0.76, -1, 34, 10, 2.1)], 1.0, 3)
    branch(v, pts, (3.0, 1.6), 1.5, 3, 7)
    v.rect(15, 32, -3, 3, 1.75, TEAL)
    pin(v, 23, 0, 7, 1.75)
    return d


def lance():
    """창 — 산호 세 갈래창"""
    d = design("lance", "산호 창")
    v = d.vox
    C.pole(v, LOOK, "lance")
    pts = [(27.0, 0.0), (40.0, 0.6), (52.0, -0.4), (66.0, 0.2)]
    branch(v, pts, (3.4, 3.6, 2.8, 0.5), 1.25, 2, 11, over=True)
    for sg in (1, -1):
        side = sg_pts([(27.0, 1.0), (29.0, 7.4), (36.0, 10.4), (46.0, 9.6), (56.0, 11.0)], sg)
        branch(v, side, (2.4, 2.6, 2.4, 1.9, 0.5), 1.0, 2, 11)
        twigs(v, side, [(0.46, -sg, 50, 7, 1.7), (0.66, -sg, 46, 6, 1.5)], 0.75, 5)
    twigs(v, pts, [(0.42, 1, 46, 7, 1.7), (0.52, -1, 46, 7, 1.7)], 0.75, 6)
    v.rect(18, 29, -3, 3, 1.75, TEAL)
    pin(v, 24, 0, 6, 1.75)
    return d


def scythe():
    """낫 — 등에 잔가지가 줄지어 돋은 산호 초승달"""
    d = design("scythe", "산호 낫")
    v = d.vox
    C.pole(v, LOOK, "scythe")
    pts = [(38.0, -1.0), (40.6, -11.0), (38.0, -20.8), (31.0, -29.2), (20.8, -35.2), (9.6, -38.0)]
    cells = K.band(pts, [4.6, 5.2, 5.0, 4.1, 2.7, 0.5])
    C.bent(v, cells, 1, CORAL, RIM, t=1.0, light=(5, 11), dark=(1, 7), split=0.0)
    twigs(v, pts, [(0.06, -1, 70, 13, 2.6), (0.2, -1, 58, 13, 2.5), (0.34, -1, 52, 12, 2.3), (0.48, -1, 48, 10, 2.1), (0.62, -1, 44, 8, 1.8)], 0.875)
    branch(v, [(38, 2), (42, 8), (49, 10)], (2.6, 2.2, 0.5), 1.0, 3, 11)
    branch(v, [(35, 2), (34, 9), (39, 14)], (2.4, 2.0, 0.5), 1.0, 3, 11)
    v.rect(31, 44, -3, 3, 1.75, TEAL)
    pin(v, 38, 0, 6, 1.75)
    return d


def hammer():
    """망치 — 성게. 온몸에 가시가 돋았다"""
    d = design("hammer", "산호 망치")
    v = d.vox
    C.pole(v, LOOK, "hammer")
    for zc in range(0, 14):
        h = 9 if zc < 9 else 8 if zc < 11 else 7 if zc < 13 else 6
        x = 5.5 if zc < 11 else 4.75
        for sg in (1, -1):
            C.block(v, 19 - h, 19 + h, zs(zc, sg), zs(zc, sg) + 1, x, CORAL, lambda y, z: max(0, lv((y - 10) / 18.0, 1, 7) + (2 if (zc // 2 + y // 3) % 2 else 0)), cut=1.25)
    for sg in (1, -1):
        for y, z, a, n in ((27, 4, 12, 9), (27, 10, 34, 9), (22, 13, 66, 9), (16, 13, 104, 9), (11, 10, 146, 8)):
            C.spike(v, y, z * sg, a * sg, n, 3.6, CORAL, RIM, t=1.0, light=(6, 11), dark=(4, 8), over=False)
        for y, z in ((14, 5), (23, 5), (18, 10), (23, 10), (14, 10)):  # 두께 쪽 가시
            for q, w in ((0, 2), (1, 1)):
                v.rect(y, y + 2 - q, zs(z, sg), zs(z, sg) + 1, 0, CORAL, 8 + 2 * q, x0=5.0 + 1.5 * q, x1=7.0 + 1.5 * q)
                v.rect(y, y + 2 - q, zs(z, sg), zs(z, sg) + 1, 0, CORAL, 8 + 2 * q, x0=-7.0 - 1.5 * q, x1=-5.0 - 1.5 * q)
    C.block(v, 10, 28, -2, 2, 6.0, TEAL, cut=1.0)
    pin(v, 19, 0, 6, 6.0)
    v.rect(7, 10, -2, 2, 1.75, TEAL)
    return d


def shield():
    """방패 — 불가사리. 산호 가지로 엮은 판 위에 큰 불가사리가 붙어 있다"""
    d = design("shield", "산호 방패")
    v = d.vox
    cells = C.poly_cells([(18, -8), (21, 0), (18, 8), (11, 13), (0, 14), (-9, 11), (-16, 5), (-18, 0), (-16, -5), (-9, -11), (0, -14), (11, -13)])
    for (y, z), k in sorted(K.edge_dist(cells).items()):
        q = (y + 18) / 39.0
        if k <= 1:
            v.put(y, z, 0, CORAL, lv(q, 5, 10) - 2 * k, x0=1.0, x1=2.5 - 0.25 * (1 - k))
        else:
            net = (y + z) % 7 < 2 or (y - z) % 7 < 2
            v.put(y, z, 0, CORAL if net else TEAL, lv(q, 2, 6) if net else 0, x0=1.0, x1=2.0)
    for sg in (1, -1):  # 테 밖으로 돋은 가지
        for y, z, a, n in ((18, 7, 24, 7), (12, 12, 56, 7), (-8, 11, 122, 7), (-15, 6, 152, 7)):
            r = math.radians(a)
            for (yy, zz), (g, u) in K.band([(y, z * sg), (y + math.cos(r) * n, (z + math.sin(r) * n) * sg)], [2.0, 0.6]).items():
                if not v.has(yy, zz):
                    v.put(yy, zz, 0, CORAL, lv(g, 5, 11), x0=1.0, x1=1.75)
    star(v, 2, 0, 14, 1.0, 3.25)
    star(v, 2, 0, 5, 3.0, 3.75, turn=36)
    C.hold(v, TEAL, TEAL)
    return C.L.lift(d)


def bow():
    """활 — 산호 가지 둘"""
    d = design("bow", "산호 활")
    v = d.vox
    for sg in (1, -1):
        p, cells = C.limb(sg)
        C.bent(v, cells, sg, CORAL, RIM, t=0.875, light=(3, 11), dark=(1, 8), split=0.0)
        twigs(v, p, [(0.3, sg, 46, 10, 2.1), (0.48, sg, 44, 9, 1.9), (0.66, sg, 42, 7, 1.7)], 0.625)
    C.string(d, "#48d2c0", "#c8fff4")
    v.rect(-5, 5, -7, -1, 1.25, TEAL)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -5, -1, 1.375, CORD, 6)
    pin(v, 0, -7, 5, 1.25)
    return d


def wand():
    """완드 — 바다 유리를 움켜쥔 산호"""
    d = design("wand", "산호 완드")
    v = d.vox
    C.pole(v, LOOK, "wand")
    for sg in (1, -1):
        side = sg_pts([(22.0, 0.6), (27.0, 6.4), (35.0, 10.0), (44.0, 9.6), (53.0, 5.6)], sg)
        branch(v, side, (2.6, 2.9, 2.6, 2.1, 0.5), 1.375, 1, 11)
        twigs(v, side, [(0.34, -sg, 52, 9, 2.0), (0.52, -sg, 44, 9, 1.9), (0.7, -sg, 36, 8, 1.7)], 0.875, 5)
        for q in range(4):  # 두께 쪽 가지
            v.rect(25 + 3 * q, 29 + 3 * q, -1, 1, 0, CORAL, 3 + 2 * q, x0=min(sg * (2 + q), sg * (3.5 + q)), x1=max(sg * (2 + q), sg * (3.5 + q)))
    K.gem(d, 37.5, 0, 6.2, 3.0, K.gem_mat("#04605c", "#0ca89a", "#3ce8d0", "#b0fff0", "#ffffff", still=True), emit=9, name="glass")
    v.rect(20, 26, -3, 3, 2.0, TEAL)
    pin(v, 23, 0, 5, 2.0)
    return d


def scepter():
    """홀 — 말미잘. 촉수가 왕관처럼 벌어져 있다"""
    d = design("scepter", "산호 홀")
    v = d.vox
    C.pole(v, LOOK, "scepter")
    for y0, y1, r, a in ((27, 30, 5, 1), (30, 39, 7, 3), (39, 42, 9, 5)):
        C.octo(v, y0, y1 - y0, r, CORAL, a)
    C.octo(v, 40, 2, 7, CORAL, 1)
    for i, (x, z) in enumerate(((7, 0), (5, 5), (0, 8), (-5, 5), (-7, 0), (-5, -5), (0, -8), (5, -5), (3, 0), (-3, 0), (0, 3), (0, -3))):  # 촉수
        n = (13, 10, 15, 11, 14, 10, 13, 11, 18, 16, 17, 19)[i]
        for q in range(n):
            out = 1 if q > n * 0.55 and i < 8 else 0
            xx, zz = x + (out if x > 0 else -out if x < 0 else 0), z + (out if z > 0 else -out if z < 0 else 0)
            tip = q >= n - 2
            v.rect(42 + q, 43 + q, zz - 1, zz + 1, 0, STAR if tip else CORAL, 6 if tip else lv(q / float(n), 5, 11), x0=xx - 1.0, x1=xx + 1.0)
    for sg in (1, -1):
        pin(v, 35, 0, 5, 7.0)
    v.rect(24, 28, -3, 3, 2.0, TEAL)
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (255, 128, 110)
NOTES = {"sword": "산호 가지 검", "dagger": "산호 발톱", "axe": "부채산호", "lance": "세 갈래 산호창", "scythe": "잔가지 초승달", "hammer": "성게", "shield": "불가사리",
         "bow": "두 산호 가지", "wand": "바다 유리를 쥔 산호", "scepter": "말미잘"}
icon = C.icon_maker(np.concatenate([_hx("#02201f", "#073e3d", "#0f6660", "#1c978c"), _steps(8, "#a00c30", "#dc2440", "#ff5044", "#ff8468", "#ffeed8"), _hx("#ffae1c", "#ffdc68")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
