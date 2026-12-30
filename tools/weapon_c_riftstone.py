#!/usr/bin/env python3
"""균열석 무기 (일반 · 50렙) — 컨셉 무기 새 디자인 25번 (2026-12-30).

디자인 — 「균열 곶의 자수정 돌」: 겉은 푸르스름한 잿빛 돌인데 쪼개 보면 속에 보랏빛 수정이 빼곡하다. 갈라진 돌껍질을 자루에 물리고, 속의 수정이 그대로 날이 됐다.
  · 잿빛 돌껍질 + 연보라 줄 + 굵은 수정 기둥 (밝은 면 · 가운데 면 · 짙은 면). 공허 (검은 속 + 보라 테) 와 갈리게 속까지 꽉 찬 밝은 수정으로
방식 · 규칙은 weapon_c_abyss.py 와 같음 (일반이라 면을 더 적게 — 수정은 제자리 빛, 움직임 없음).

  python3 tools/weapon_c_riftstone.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, _hx, _steps, design, grad, lv, metal, sg_pts, zs  # noqa: E402

CRYS = grad("rcrys", 12, "#4c0ca4", "#8428e4", "#b45cff", "#dc9cff", "#f8dcff", emit=9)
RIM = grad("rcrim", 7, "#e8b8ff", "#fae6ff", "#ffffff", emit=14, edge=False)
SHELL = grad("rshell", 12, "#1e2638", "#3a4862", "#5e7090", "#8a9cbc", "#bccae2", emit=1)
BAND = grad("rband", 6, "#8c78c8", "#c0acf0", "#ece0ff", emit=5)
DARK = metal("rcdark", "#0c1020", "#1a2236", "#2e3a56", "#4a5a7c", "#7486a8")
HIDE = metal("rchide", "#140c24", "#261840", "#3e2a64", "#5c4490", "#8468bc")
CORD = grad("rccord", 10, "#5e1cc0", "#9444f0", "#cc90ff", emit=4)
LOOK = C.Look(DARK, CRYS, RIM, CRYS, HIDE, CORD, 6, n_plate=12)


def crystal(v, y, z, ang, n, w, t=1.5, over=True, lo=0, tip=0.7):
    """굵은 수정 기둥: 옆면 셋 (밝음 · 가운데 · 짙음) 과 비스듬히 깎인 끝"""
    a = math.radians(ang)
    u, m = (math.cos(a), math.sin(a)), (-math.sin(a), math.cos(a))
    P = lambda s, q: (y + u[0] * s + m[0] * q, z + u[1] * s + m[1] * q)  # noqa: E731
    h = w / 2.0
    S = C.poly_cells([P(0, -h), P(n * tip, -h), P(n, -h * 0.1), P(n * tip, h), P(0, h)])
    flip = 1 if (m[0] - m[1]) >= 0 else -1
    dist = K.edge_dist(S)
    for (yy, zz), k in sorted(dist.items()):
        if not over and v.has(yy, zz):
            continue
        dy, dz = yy + 0.5 - y, zz + 0.5 - z
        s, q = dy * u[0] + dz * u[1], (dy * m[0] + dz * m[1]) / h * flip
        g = s / n
        if k == 0 and g > tip * 0.96:
            v.put(yy, zz, max(0.375, t - 0.75), RIM, lv(g, 2, 6))
        elif g > tip:
            v.put(yy, zz, t - 0.25, CRYS, 11 if q > 0.05 else 7)
        else:
            v.put(yy, zz, t - (0.25 if k == 0 else 0), CRYS, max(0, min(11, lo + (lv(g, 6, 10) if q > 0.36 else lv(g, 3, 7) if q > -0.3 else lv(g, 1, 4)))))
    return S


def shell(v, cells, t=1.75, salt=0, over=True, x0=None):
    """돌껍질: 큼직한 면이 조금씩 다른 밝기, 가장자리는 밝게 깨짐"""
    for (y, z), k in sorted(K.edge_dist(cells).items()):
        if not over and v.has(y, z):
            continue
        h = float(K.cell_hash(np.array([(y + 300 + (z + 300) // 5 % 2 * 3) // 6]), np.array([(z + 300) // 5]), 230 + salt)[0])
        a = 4 + int(round(4 * (h - 0.4))) + (2 if k == 0 else 0)
        if x0 is None:
            v.put(y, z, t - (0.25 if k == 0 else 0), SHELL, max(0, min(11, a)))
        else:
            v.put(y, z, 0, SHELL, max(0, min(11, a)), x0=x0, x1=x0 + t)


def sword():
    """검 — 수정 큰칼. 돌껍질 코등이에서 커다란 수정 하나가 솟았다"""
    d = design("sword", "균열석 검")
    v = d.vox
    for a, n, w in ((34, 20, 6.0), (-34, 20, 6.0), (17, 31, 7.4), (-17, 31, 7.4)):
        crystal(v, 7, 0, a, n, w, 1.25)
    crystal(v, 8, 0, 0, 58, 13.0, 1.75, tip=0.76)
    guard = C.poly_cells([(3, -11), (7, -14), (12, -10), (10, -4), (12, 2), (10, 6), (12, 11), (7, 14), (3, 11)])
    shell(v, guard, 2.0, 1)
    for y, z in ((10, -8), (9, -2), (11, 1), (9, 8)):
        v.put(y, z, 2.0, BAND, 4)
    C.hilt(v, LOOK)
    return d


def dagger():
    """단검 — 돌껍질을 등에 댄 수정 발톱"""
    d = design("dagger", "균열석 단검")
    v = d.vox
    cells = K.band([(5.0, 0.0), (10.0, 1.2), (15.0, 0.0), (19.0, -3.6), (21.8, -8.4), (22.2, -14.0)], [3.2, 4.4, 4.0, 3.0, 1.8, 0.4])
    C.bent(v, cells, 1, CRYS, RIM, t=1.0, light=(6, 11), dark=(2, 7), split=0.1)
    shell(v, {c for c, (g, u) in cells.items() if u < -0.42 and g < 0.66}, 1.375, 2)
    for c, (g, u) in cells.items():
        if -0.42 <= u < -0.2 and g < 0.66:
            v.put(c[0], c[1], 1.125, BAND, 4)
    v.rect(2, 6, -5, 5, 1.25, SHELL, 4)
    v.rect(5, 6, -5, 5, 1.25, SHELL, 7)
    K.grip(v, -3, 2, HIDE, CORD, DARK, 0.625, 3, 6)
    v.rect(-6, -3, -2, 2, 0.875, DARK)
    return d


def axe():
    """도끼 — 쪼갠 돌. 껍질을 등지고 수정이 부챗살로 터져 나온다"""
    d = design("axe", "균열석 도끼")
    v = d.vox
    C.pole(v, LOOK, "axe", top=12)
    for a, n in ((-34, 22), (-146, 22), (-55, 25), (-125, 25), (-74, 26), (-106, 26), (-90, 28)):
        crystal(v, 23.5, -2, a, n, 9.0, 1.25 if abs(a + 90) > 30 else 1.625, tip=0.8)
    cy, cz = 23.5, -2.0
    for y in range(4, 44):  # 껍질 (등 쪽 반원) 과 연보라 줄
        for z in range(-14, 18):
            dy, dz = (y + 0.5 - cy) / 1.06, z + 0.5 - cz
            r = max(abs(dy), abs(dz), (abs(dy) + abs(dz)) * 0.73)
            if dz < -7 or dz < -3 and r < 13:
                continue
            if 11.5 <= r < 15.6:
                shell(v, {(y, z)}, 2.25, 3)
                v.put(y, z, 2.25, SHELL, (8 if dy - dz > 6 else 4) + (y // 6 + z // 5) % 2)
            elif 9.6 <= r < 11.5:
                v.put(y, z, 2.0, BAND, 4 if r < 10.5 else 2)
            elif r < 9.6 and dz > -2:
                v.put(y, z, 1.75 if r > 6 else 1.375, CRYS, (9 if (y + z) % 5 < 2 else 6) if r > 6 else 1)
    v.rect(5, 10, -4, 4, 2.625, DARK)
    v.rect(9, 10, -4, 4, 2.875, BAND, 4)
    return d


def lance():
    """창 — 수정 창. 돌껍질 목에서 수정 다섯이 솟았다"""
    d = design("lance", "균열석 창")
    v = d.vox
    C.pole(v, LOOK, "lance")
    for a, n, w in ((40, 16, 5.0), (-40, 16, 5.0), (20, 24, 6.0), (-20, 24, 6.0)):
        crystal(v, 25, 0, a, n, w, 1.25)
    crystal(v, 26, 0, 0, 42, 10.4, 1.875, tip=0.7)
    shell(v, C.poly_cells([(18, -5), (23, -9), (28, -7), (26, -2), (29, 2), (27, 7), (22, 9), (18, 5)]), 2.25, 4)
    for y, z in ((26, -5), (25, 0), (27, 4)):
        v.put(y, z, 2.25, BAND, 4)
    v.rect(15, 18, -3, 3, 1.875, DARK)
    return d


def scythe():
    """낫 — 돌껍질 등을 따라 수정 이빨이 줄지어 돋았다"""
    d = design("scythe", "균열석 낫")
    v = d.vox
    C.pole(v, LOOK, "scythe")
    pts = [(39.0, 0.0), (42.6, -10.6), (40.4, -21.4), (33.0, -30.6), (22.4, -36.6), (13.0, -39.0)]
    for g0, n, w in ((0.94, 11, 5.0), (0.82, 12, 6.0), (0.70, 13, 6.4), (0.58, 14, 7.0), (0.46, 15, 7.4), (0.34, 15, 7.4), (0.22, 14, 7.4), (0.10, 12, 7.0)):
        y, z, a = C.along(pts, g0, side=-0.6)
        crystal(v, y, z, a - 58, n, w, 1.25, tip=0.55)
    cells = K.band(pts, [4.0, 4.2, 3.9, 3.2, 2.3, 0.8])
    shell(v, set(cells), 1.75, 5)
    for c, (g, u) in cells.items():
        if 0.45 < u < 0.8 and g < 0.86:
            v.put(c[0], c[1], 1.75, BAND, 3)
    shell(v, C.poly_cells([(31, -4), (45, -5), (48, 0), (46, 6), (38, 10), (32, 6)]), 2.25, 6)
    crystal(v, 41, 5, 52, 13, 6.0, 1.375, over=False)
    crystal(v, 38, 6, 88, 10, 5.0, 1.25, over=False)
    v.rect(28, 32, -3, 3, 2.0, DARK)
    return d


def hammer():
    """망치 — 돌덩이. 양 끝이 깨져 수정이 드러났다"""
    d = design("hammer", "균열석 망치")
    v = d.vox
    C.pole(v, LOOK, "hammer")
    for sg in (1, -1):
        for y0, a, n, w, t in ((12.6, 104, 11, 7.0, 3.5), (25.4, 76, 11, 7.0, 3.5), (19, 90, 14, 8.6, 5.0)):
            crystal(v, y0, 6 * sg, a * sg, n, w, t, tip=0.62)
    for y in range(8, 30):
        w = 9 + (0, 1, -1, 0, 2, 1, 0, -1)[y // 2 % 8]
        for z in range(-w, w):
            k = min(y - 8, 29 - y)
            edge = z in (-w, w - 1)
            h = float(K.cell_hash(np.array([(y + 60) // 6]), np.array([(z + 60) // 6]), 240)[0])
            v.put(y, z, 6.0 - (1.25 if k == 0 else 0.5 if k == 1 else 0), BAND if edge else SHELL, 4 if edge else max(0, min(11, 4 + int(round(4 * (h - 0.4))) + (2 if k == 0 and y > 20 else 0))))
    for y, z in C.poly_cells([(24, -1), (20, 2), (19, 0), (14, 2), (18, -3), (20, -1)]):  # 깨진 틈
        v.put(y, z, 6.125, CRYS, lv((y - 14) / 10.0, 5, 10))
    v.rect(5, 8, -2, 2, 1.75, DARK)
    v.rect(30, 32, -3, 3, 3.0, SHELL, 7)
    return d


def shield():
    """방패 — 정동. 돌을 가로로 켜서 드러난 속 — 껍질, 연보라 줄, 안쪽으로 자란 수정"""
    d = design("shield", "균열석 방패")
    v = d.vox
    cells = C.poly_cells([(17, -10), (23, -4), (22, 5), (16, 11), (6, 14), (-7, 12), (-15, 7), (-19, -1), (-14, -9), (-4, -13), (8, -14)])
    cy = 2.5
    for (y, z), k in sorted(K.edge_dist(cells).items()):
        dy, dz = (y + 0.5 - cy) / 1.36, z + 0.5
        r, a = math.hypot(dy, dz), math.degrees(math.atan2(dz, dy)) % 360
        f = abs((a / 24.0) % 1.0 - 0.5) * 2  # 0 = 수정 한가운데
        i = int(a / 24.0)
        inner = 3.6 + 2.6 * ((i * 7) % 3) / 2.0 + 4.6 * f
        if k <= 2:
            h = float(K.cell_hash(np.array([(y + 60) // 6]), np.array([(z + 60) // 5]), 250)[0])
            v.put(y, z, 0, SHELL, max(0, min(11, 4 + int(round(4 * (h - 0.4))) + (3 if k == 0 else 0))), x0=1.0, x1=2.75 if k else 2.5)
        elif k == 3:
            v.put(y, z, 0, BAND, 4, x0=1.0, x1=2.5)
        elif r > inner:
            side = (a / 24.0) % 1.0 < 0.5
            near = r - inner < 1.2
            v.put(y, z, 0, RIM if near else CRYS, 4 if near else (9 if side else 5) - (1 if k == 4 else 0), x0=1.0, x1=2.25 if near else 2.5 if side else 2.25)
        else:
            v.put(y, z, 0, CRYS, 0, x0=1.0, x1=1.75)
    C.hold(v, HIDE, DARK)
    return C.L.lift(d)


def bow():
    """활 — 돌껍질 활. 앞쪽에 수정이 자라났다"""
    d = design("bow", "균열석 활")
    v = d.vox
    for sg in (1, -1):
        p, cells = C.limb(sg, hws=(3.0, 3.4, 3.0, 2.4, 1.8, 0.6))
        for g0, n, w in ((0.76, 8, 4.0), (0.62, 10, 4.6), (0.48, 12, 5.4), (0.34, 13, 5.6), (0.2, 12, 5.4)):
            y, z, a = C.along(p, g0, side=0.6 * sg)
            crystal(v, y, z, a - 40 * sg, n, w, 1.0, tip=0.6)
        shell(v, {c for c, (g, u) in cells.items() if u * sg < 0.5 or g < 0.12 or g > 0.86}, 1.25, 7)
        for c, (g, u) in cells.items():
            if 0.2 < u * sg < 0.55 and 0.12 < g < 0.86:
                v.put(c[0], c[1], 1.25, BAND, 4)
    C.string(d, "#c89cff", "#f6e4ff", 9)
    v.rect(-5, 5, -8, -1, 1.5, DARK)
    v.rect(-3, 3, -5, -1, 1.625, HIDE)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -5, -1, 1.75, CORD, 6)
    return d


def wand():
    """완드 — 수정 다발"""
    d = design("wand", "균열석 완드")
    v = d.vox
    C.pole(v, LOOK, "wand")
    for a, n, w, t in ((64, 16, 5.4, 1.25), (-64, 16, 5.4, 1.25), (42, 22, 6.4, 1.5), (-42, 22, 6.4, 1.5), (20, 29, 7.4, 1.75), (-20, 29, 7.4, 1.75), (0, 35, 9.4, 2.5)):
        crystal(v, 28, 0, a, n, w, t, tip=0.7)
    for sx in (1, -1):  # 두께 쪽 수정
        for q, (y0, y1) in enumerate(((29, 38), (29, 35))):
            v.rect(y0, y1, -2, 1, 0, CRYS, 8 - 2 * q, x0=min(sx * (2.5 + 2 * q), sx * (4.5 + 2 * q)), x1=max(sx * (2.5 + 2 * q), sx * (4.5 + 2 * q)))
            v.rect(y1, y1 + 1, -1, 1, 0, RIM, 4, x0=min(sx * (2.5 + 2 * q), sx * (4 + 2 * q)), x1=max(sx * (2.5 + 2 * q), sx * (4 + 2 * q)))
    shell(v, C.poly_cells([(23, -5), (26, -9), (32, -9), (30, -4), (33, 0), (30, 4), (32, 9), (26, 9), (23, 5)]), 3.5, 8)
    for y, z in ((31, -7), (31, 0), (31, 6), (29, -3), (29, 3)):
        v.put(y, z, 3.5, BAND, 4)
    v.rect(20, 23, -3, 3, 2.25, DARK)
    return d


def scepter():
    """홀 — 깨진 알돌. 위가 깨져 나간 돌 속에서 수정이 솟는다"""
    d = design("scepter", "균열석 홀")
    v = d.vox
    C.pole(v, LOOK, "scepter")
    for a, n, w, t in ((34, 25, 6.4, 1.75), (-34, 24, 6.4, 1.75), (15, 32, 7.0, 2.25), (-15, 30, 7.0, 2.25), (0, 37, 8.4, 3.0)):
        crystal(v, 30, 0, a, n, w, t, tip=0.72)
    for y0, y1, r, a in ((27, 30, 6, 3), (30, 34, 9, 4), (34, 42, 10, 6)):
        C.octo(v, y0, y1 - y0, r, SHELL, a)
    for z in range(-10, 10):  # 들쭉날쭉 깨진 테
        n = (0, 2, 4, 3, 1, 0, 2, 5, 3, 1)[(z + 10) % 10]
        w = min(10, 14.2 - abs(z + 0.5))
        for q in range(n):
            for sx in (1, -1):
                v.put(42 + q, z, 0, SHELL, 7, x0=min(sx * (w - 2.0), sx * w), x1=max(sx * (w - 2.0), sx * w))
    C.octo(v, 41, 1, 9, BAND, 4)
    for sx in (1, -1):  # 두께 쪽 수정
        for z, h in ((-4, 50), (2, 53)):
            v.rect(42, h, z, z + 3, 0, CRYS, 7, x0=min(sx * 3.0, sx * 6.0), x1=max(sx * 3.0, sx * 6.0))
            v.rect(h, h + 2, z + 1, z + 2, 0, RIM, 4, x0=min(sx * 3.75, sx * 5.25), x1=max(sx * 3.75, sx * 5.25))
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (196, 130, 255)
NOTES = {"sword": "수정 큰칼", "dagger": "수정 발톱", "axe": "쪼갠 돌 도끼", "lance": "수정 창", "scythe": "수정 이빨 낫", "hammer": "깨진 돌덩이", "shield": "켜 낸 자수정 돌",
         "bow": "수정 자란 활", "wand": "수정 다발", "scepter": "깨진 알돌"}
icon = C.icon_maker(np.concatenate([_hx("#0c1020", "#1e2638", "#3a4862", "#5e7090", "#8a9cbc"), _steps(8, "#4c0ca4", "#8428e4", "#b45cff", "#dc9cff", "#fae6ff"), _hx("#c0acf0")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
