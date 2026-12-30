#!/usr/bin/env python3
"""늑대뼈 무기 (일반 · 30렙) — 컨셉 무기 새 디자인 21번 (2026-12-30).

디자인 — 「서리 늑대의 뼈」: 북쪽 섬 큰 늑대의 뼈와 이빨을 힘줄로 동여맨 사냥꾼의 무기. 누런 상앗빛 뼈에 잿빛 푸른 털, 머리뼈의 눈구멍에는 아직 서늘한 빛이 남아 있다.
  · 마디 굵은 뼈 · 줄지은 이빨 · 푸른 잿빛 털 · 붉은 힘줄 끈. 서리 (얼음 기둥 + 얼음 늑대) 와 갈리게 누런 뼈로
방식 · 규칙은 weapon_c_abyss.py 와 같음 (일반이라 면을 더 적게).

  python3 tools/weapon_c_wolfbone.py --preview out.png [종류 …]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_concept_kit as C  # noqa: E402
from weapon_concept_kit import K, _hx, _steps, design, grad, lv, metal, sg_pts, zs  # noqa: E402

BONE = grad("wbone", 12, "#7a4218", "#b8763a", "#eab878", "#ffe2ac", "#fff8e0", emit=2)
RIM = grad("wrim", 7, "#ffe6b8", "#fff6de", "#ffffff", emit=6, edge=False)
PIT = metal("wpit", "#180a06", "#2c140c", "#462418", "#643a28", "#865440")
FUR = grad("wfur", 8, "#22304a", "#3a5278", "#5c80ac", "#94b8dc", "#d8ecff", emit=1)
SINEW = grad("wsinew", 10, "#6a0c10", "#a81c1c", "#e04838", emit=1)
HIDE = metal("whide", "#1c0c08", "#381a10", "#58301e", "#7c4a30", "#a46c4a")
EYE = grad("weye", 4, "#1c90ff", "#6cd0ff", "#dcf8ff", emit=15, edge=False)
LOOK = C.Look(PIT, BONE, RIM, EYE, HIDE, SINEW, 5, n_plate=12)


def bone(v, pts, ws, t=1.25, lo=3, hi=9, sg=1):
    """뼈 하나: 가운데가 둥글게 밝고 가장자리가 짙음"""
    cells = K.band(pts, list(ws))
    for (y, z), (g, u) in sorted(cells.items()):
        v.put(y, z, t - (0.5 if abs(u) > 0.7 else 0), BONE, max(0, min(11, lv(1 - abs(u), lo - 1, hi) + (1 if u * sg > 0 else -1))))
    return cells


def fang(v, y, z, ang, n, w, t=0.875, over=True):
    """이빨 하나"""
    return C.spike(v, y, z, ang, n, w, BONE, RIM, t=t, light=(6, 11), dark=(3, 8), over=over)


def fur(v, y0, y1, z0, z1, t, down=5, salt=0):
    """털 목도리: 아래 끝이 들쭉날쭉"""
    for z in range(z0, z1):
        n = (0, 3, 1, 4, 2, 5, 1, 3)[(z + 40 + salt) % 8] * down // 5
        for y in range(y0 - n, y1):
            q = (y - y0 + n) / float(y1 - y0 + n)
            v.put(y, z, t - (0.25 if (z + salt) % 3 == 0 else 0), FUR, max(0, min(7, lv(q, 5, 1) + (1 if (z + salt) % 3 == 1 else 0))))


def wrap(v, y0, y1, z0, z1, t):
    """힘줄 끈"""
    for y in range(y0, y1):
        v.rect(y, y + 1, z0, z1, t, SINEW, 6 if (y - y0) % 3 != 2 else 1)


def sword():
    """검 — 턱뼈 검. 늑대의 아래턱이 통째로 날이고, 이빨이 줄지어 섰다"""
    d = design("sword", "늑대뼈 검")
    v = d.vox
    pts = [(8.0, 1.0), (22.0, 2.6), (38.0, 2.4), (52.0, -0.6), (64.0, -7.0)]
    for g0, n, w in ((0.16, 10, 5.4), (0.27, 9, 5.0), (0.38, 11, 5.6), (0.49, 8, 4.8), (0.6, 9, 4.8), (0.71, 7, 4.2), (0.82, 7, 3.8)):
        y, z, a = C.along(pts, g0, side=3.4 - 2.2 * g0)
        fang(v, y, z, a - 66, n, w, 1.0)
    bone(v, pts, (6.0, 5.6, 4.8, 3.6, 0.6), 1.375, lo=3, hi=9)
    for y, z in ((18, 2), (30, 2), (42, 1)):  # 뼈의 구멍
        v.rect(y, y + 3, z, z + 2, 1.5, PIT)
    fur(v, 8, 13, -8, 9, 1.75, 5)
    wrap(v, 4, 9, -4, 4, 1.875)
    for sg in (1, -1):
        fang(v, 5, 3 * sg, 70 * sg, 13, 5.4, 1.0)
    C.hilt(v, LOOK)
    return d


def dagger():
    """단검 — 송곳니 하나"""
    d = design("dagger", "늑대뼈 단검")
    v = d.vox
    cells = K.band([(4.0, 0.0), (10.0, 1.4), (15.0, 0.4), (19.0, -3.2), (21.8, -8.2), (22.2, -14.0)], [3.6, 4.2, 3.8, 2.8, 1.6, 0.4])
    C.bent(v, cells, 1, BONE, RIM, t=1.0, light=(6, 11), dark=(2, 8), split=0.0)
    fur(v, 5, 8, -5, 6, 1.25, 3)
    wrap(v, 2, 5, -3, 3, 1.25)
    K.grip(v, -3, 2, HIDE, SINEW, PIT, 0.625, 3, 5)
    v.rect(-6, -3, -2, 2, 0.875, BONE, 7)
    return d


def axe():
    """도끼 — 어깨뼈 도끼. 넓은 어깨뼈를 갈아 날을 세웠다"""
    d = design("axe", "늑대뼈 도끼")
    v = d.vox
    C.pole(v, LOOK, "axe", knob=BONE)
    head = C.poly_cells([(28, -2), (32, -10), (45, -18.6), (39, -23.8), (30, -26.6), (18, -26.8), (7, -23.4), (0, -17), (13, -10), (18, -2)])
    for (y, z), k in sorted(K.edge_dist(head).items()):
        q = (-z - 2) / 25.0
        r = abs(y + 0.5 - 23.5 - 0.10 * (z + 2))  # 가운데 능선
        if k == 0 and z < -15:
            v.put(y, z, 0.25, RIM, lv((y + 1) / 46.0, 1, 6))
        elif r < 1.6 + 1.0 * (1 - q):
            v.put(y, z, 1.625, BONE, lv(q, 6, 11))
        else:
            v.put(y, z, 1.0, BONE, max(1, lv(q, 2, 9) - (0 if y > 23 else 1)))
    fur(v, 14, 33, -4, 4, 1.875, 5)
    wrap(v, 18, 22, -5, 5, 2.125)
    wrap(v, 26, 30, -5, 5, 2.125)
    for a, n in ((56, 12), (90, 14), (124, 12)):
        fang(v, 23.5, 4, a, n, 5.0, 1.0)
    return d


def lance():
    """창 — 등뼈 마디를 쌓고 끝에 큰 송곳니를 꽂았다"""
    d = design("lance", "늑대뼈 창")
    v = d.vox
    C.pole(v, LOOK, "lance", knob=BONE)
    for i, y in enumerate((21, 26, 31, 36)):  # 등뼈 마디
        w = 4 - i // 2
        v.rect(y, y + 4, -w, w, 2.25, BONE, 7)
        v.rect(y + 3, y + 4, -w, w, 2.25, BONE, 9)
        v.rect(y + 4, y + 5, -2, 2, 1.5, PIT)
        for sg in (1, -1):
            fang(v, y + 2, w * sg, (76 - 8 * i) * sg, 9 - i, 4.0, 1.0)
    cells = K.band([(40.0, 0.4), (48.0, 2.0), (57.0, 1.0), (66.0, -4.0)], [4.0, 5.0, 3.6, 0.5])
    C.bent(v, cells, 1, BONE, RIM, t=1.375, light=(6, 11), dark=(3, 9), split=0.0)
    fur(v, 18, 21, -5, 5, 1.875, 6)
    return d


def scythe():
    """낫 — 갈비뼈 낫. 큰 갈비 하나가 날이고 작은 갈비들이 등에 돋았다"""
    d = design("scythe", "늑대뼈 낫")
    v = d.vox
    C.pole(v, LOOK, "scythe", knob=BONE)
    pts = [(38.0, 0.0), (41.4, -10.6), (39.0, -21.0), (31.6, -29.8), (21.0, -35.4), (9.4, -38.0)]
    for g0, n in ((0.12, 13), (0.28, 12), (0.44, 10), (0.6, 8)):  # 등의 작은 갈비
        y, z, a = C.along(pts, g0, side=-3.0)
        r, r2 = math.radians(a + 62), math.radians(a + 26)
        m = (y + math.cos(r) * n * 0.5, z + math.sin(r) * n * 0.5)
        cells = K.band([(y, z), m, (m[0] + math.cos(r2) * n * 0.6, m[1] + math.sin(r2) * n * 0.6)], [2.4, 2.0, 0.5])
        for (yy, zz), (g, u) in cells.items():
            v.put(yy, zz, 0.875, BONE, lv(g, 3, 10))
    C.bent(v, K.band(pts, [4.8, 5.6, 5.4, 4.4, 2.8, 0.5]), 1, BONE, RIM, t=1.125, light=(6, 11), dark=(2, 8), split=-0.05)
    for a, n in ((52, 13), (84, 15), (116, 12)):
        fang(v, 38, 3, a, n, 5.0, 1.0)
    fur(v, 32, 44, -4, 4, 1.875, 6)
    wrap(v, 36, 41, -5, 5, 2.125)
    return d


def hammer():
    """망치 — 털가죽을 쓴 늑대 머리뼈. 앞으로 드러낸 이빨이 그대로 타격면"""
    d = design("hammer", "늑대뼈 망치")
    v = d.vox
    C.pole(v, LOOK, "hammer", knob=BONE)
    skull = C.poly_cells([(12, 9), (22, 11), (29, 8), (31, 1), (29, -5.4), (23.6, -8.6), (22.6, -18), (20.6, -21.4), (16.6, -21), (15.6, -12), (13.4, -6), (12, 2)])
    for (y, z), k in sorted(K.edge_dist(skull).items()):
        x = 5.0 if z > -8 else 3.5
        v.put(y, z, x - (1.25 if k == 0 else 0), BONE, max(0, min(11, lv((y - 11) / 18.0, 4, 11) + (0 if z < 0 else -2))))
    jaw = K.band([(14.0, 6.0), (8.4, 1.0), (6.6, -8.0), (8.0, -18.0)], [3.0, 2.8, 2.5, 1.4])
    for (y, z), (g, u) in jaw.items():
        if not v.has(y, z):
            v.put(y, z, 2.75, BONE, lv(1 - abs(u), 2, 8))
    for z, n, w in ((-18, 9, 5.0), (-12, 5, 3.6), (-8, 4, 3.4)):  # 윗니
        fang(v, 16.4, z, 180, n, w, 2.25)
    for z, n in ((-15, 7), (-10, 4)):  # 아랫니
        fang(v, 9.0, z, 0, n, 3.6, 1.5, over=False)
    for sx in (1, -1):  # 치켜뜬 눈 · 코
        a, b = (4.25, 5.125) if sx > 0 else (-5.125, -4.25)
        for y, z in C.poly_cells([(27.6, -1.0), (24.6, -7.0), (21.4, -6.0), (21.4, -1.0)]):
            v.put(y, z, 0, PIT, 0, x0=a, x1=b)
        v.rect(22, 24, -5, -3, 0, EYE, 2, x0=a, x1=b)
        c, e = (2.75, 3.625) if sx > 0 else (-3.625, -2.75)
        v.rect(19, 21, -20, -18, 0, PIT, 0, x0=c, x1=e)
        for y, z in C.poly_cells(C.tri(29, 4, 10, 14, 8.4)):  # 귀
            g = (y - 28) / 14.0
            v.put(y, z, 0, FUR, lv(g, 2, 6) - (1 if z > 4 else 0), x0=min(sx * 1.5, sx * 4.5), x1=max(sx * 1.5, sx * 4.5))
    hood = C.poly_cells([(12, 6), (13, 12), (24, 14), (31, 10), (33.4, 3), (32.4, -3), (30, -6), (28.4, 0), (24, 5), (16, 6)])  # 털가죽
    for y, z in hood:
        v.put(y, z, 5.5, FUR, max(0, min(7, lv((y - 12) / 20.0, 1, 5) + (1 if (y + z) % 4 == 0 else 0))))
    for y in range(9, 31):  # 목덜미의 갈기
        n = (3, 7, 4, 8, 5, 9, 4, 6)[y % 8]
        for z in range(9, 13 + n):
            if not v.has(y, z):
                v.put(y, z, 3.0 if z < 15 else 1.75, FUR, max(0, min(7, lv((z - 8) / 13.0, 1, 7) + (1 if y % 3 == 0 else 0))))
    wrap(v, 6, 11, -2, 2, 1.75)
    return d


def shield():
    """방패 — 갈비 방패. 털가죽 위에 갈비 다섯 쌍을 덧대고 가운데에 등뼈"""
    d = design("shield", "늑대뼈 방패")
    v = d.vox
    cells = C.poly_cells([(20, -9), (22, 0), (20, 9), (12, 13), (-4, 12.4), (-14, 7), (-19, 0), (-14, -7), (-4, -12.4), (12, -13)])
    for (y, z), k in sorted(K.edge_dist(cells).items()):
        v.put(y, z, 0, FUR, max(0, min(7, lv((y + 19) / 41.0, 1, 4) + (2 if k == 0 else 1 if (y * 2 + z) % 5 == 0 else 0))), x0=1.0, x1=1.875)
    for i, (y0, w) in enumerate(((15, 11), (9, 13), (3, 13), (-3, 12), (-9, 9))):  # 갈비
        for sg in (1, -1):
            rib = K.band(sg_pts([(y0 + 2, 1.0), (y0 + 3.4, w * 0.5), (y0 + 1.4, w * 0.86), (y0 - 3.0, w + 0.6)], sg), [1.7, 1.8, 1.6, 0.6])
            for (y, z), (g, u) in rib.items():
                v.put(y, z, 0, BONE, max(1, min(11, lv(1 - abs(u), 4, 9) - i // 2)), x0=1.0, x1=2.875 - (0.5 if abs(u) > 0.6 else 0))
    for i, y in enumerate(range(-15, 19, 5)):  # 등뼈
        v.rect(y, y + 4, -2, 2, 0, BONE, 9, x0=1.0, x1=3.5)
        v.rect(y + 4, y + 5, -1, 1, 0, PIT, 0, x0=1.0, x1=3.0)
    for sg in (1, -1):  # 위의 송곳니
        for y, z in C.tri(17, 7 * sg, 22 * sg, 11, 5.0) and C.poly_cells(C.tri(17, 7 * sg, 22 * sg, 11, 5.0)):
            v.put(y, z, 0, BONE, lv((y - 17) / 10.0, 6, 11), x0=1.0, x1=2.75)
    C.hold(v, HIDE, PIT)
    return C.L.lift(d)


def bow():
    """활 — 긴 뼈 둘을 힘줄로 이은 활"""
    d = design("bow", "늑대뼈 활")
    v = d.vox
    for sg in (1, -1):
        p, cells = C.limb(sg, hws=(3.0, 2.6, 2.4, 2.2, 1.8, 0.6))
        bone(v, p, (3.4, 2.8, 2.6, 2.3, 1.8, 0.6), 1.125, sg=sg)
        for g0, n in ((0.36, 10), (0.6, 8)):
            y, z, a = C.along(p, g0, side=1.8 * sg)
            fang(v, y, z, a - 52 * sg, n, 4.0, 0.75)
        for (y, z), (g, u) in cells.items():
            if 0.46 < g < 0.54 or 0.74 < g < 0.8:
                v.put(y, z, 1.25, SINEW, 5)
    C.string(d, "#e04838", "#ffb8a0")
    v.rect(-4, 4, -7, -1, 1.375, HIDE)
    wrap(v, -3, 3, -7, -1, 1.625)
    for y in range(-5, 6):
        for z in range(-12 - (y % 3), -7):
            v.put(y, z, 1.25, FUR, lv((-7 - z) / 6.0, 2, 6))
    return d


def wand():
    """완드 — 늑대의 앞발. 발톱 넷이 서늘한 돌을 움켜쥐고 있다"""
    d = design("wand", "늑대뼈 완드")
    v = d.vox
    C.pole(v, LOOK, "wand", knob=BONE)
    for sg, w in ((1, 1.0), (-1, 1.0)):
        toe = K.band(sg_pts([(25.0, 1.0), (31.0, 8.0), (39.0, 10.4), (46.0, 8.6)], sg), [2.8, 3.0, 2.7, 2.2])
        for (y, z), (g, u) in toe.items():
            joint = abs(g - 0.45) < 0.05
            v.put(y, z, 1.75 if not joint else 1.25, PIT if joint else BONE, 0 if joint else lv(1 - abs(u), 3, 9))
        claw = K.band(sg_pts([(45.0, 8.8), (51.0, 7.6), (56.0, 2.6)], sg), [2.7, 2.2, 0.5])
        C.bent(v, claw, -sg, FUR, RIM, t=1.0, light=(4, 7), dark=(1, 4), split=0.0)
        for y0, y1, a, b in ((26, 32, 2.0, 5.0), (32, 42, 4.5, 7.5), (42, 47, 3.5, 6.0)):  # 두께 쪽 발가락
            v.rect(y0, y1, -1, 1, 0, BONE, 7 if y0 < 40 else 9, x0=min(sg * a, sg * b), x1=max(sg * a, sg * b))
        v.rect(47, 52, -1, 1, 0, FUR, 6, x0=min(sg * 1.5, sg * 4.0), x1=max(sg * 1.5, sg * 4.0))
    K.gem(d, 38.5, 0, 5.0, 2.5, K.gem_mat("#0c4aa0", "#1c90ff", "#6cd0ff", "#dcf8ff", "#ffffff", still=True), emit=13, name="eye")
    fur(v, 21, 28, -5, 5, 2.25, 6)
    wrap(v, 24, 27, -5, 5, 2.5)
    return d


def scepter():
    """홀 — 이빨 철퇴. 뼈 머리에 늑대 송곳니를 세 겹으로 둘러 박고, 꼭대기에 가장 큰 이빨"""
    d = design("scepter", "늑대뼈 홀")
    v = d.vox
    C.pole(v, LOOK, "scepter", knob=BONE)
    for y0, y1, r, a in ((27, 31, 4, 5), (31, 45, 6, 7), (45, 48, 4, 8)):
        C.octo(v, y0, y1 - y0, r, BONE, a)
    for y in (31, 37, 43):
        C.octo(v, y, 2, 6.5, SINEW, 5)
    for sg in (1, -1):
        for y, a, n in ((33, 66, 11), (39, 58, 12), (45, 46, 12)):
            fang(v, y, 5 * sg, a * sg, n, 5.6, 1.5, over=False)
        for y0 in (33, 39, 44):  # 두께 쪽 이빨
            for q in range(4):
                v.rect(y0 + q, y0 + 4 + (q + 1) // 2, -1, 1, 0, BONE, 7 + q, x0=min(sg * (5.5 + 1.25 * q), sg * (6.75 + 1.25 * q)), x1=max(sg * (5.5 + 1.25 * q), sg * (6.75 + 1.25 * q)))
    C.bent(v, K.band([(46.0, 0.0), (53.0, 1.4), (60.0, 0.6), (66.0, -3.4)], [3.6, 3.8, 2.8, 0.5]), 1, BONE, RIM, t=1.5, light=(6, 11), dark=(3, 9), split=0.0)
    fur(v, 24, 29, -5, 5, 2.75, 6)
    return d


DESIGNS = {"sword": sword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer, "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}
TINT = (232, 206, 164)
NOTES = {"sword": "턱뼈 검", "dagger": "송곳니", "axe": "어깨뼈 도끼", "lance": "등뼈 창", "scythe": "갈비뼈 낫", "hammer": "털가죽 쓴 머리뼈", "shield": "갈비 방패",
         "bow": "힘줄로 이은 뼈활", "wand": "늑대 앞발", "scepter": "이빨 철퇴"}
icon = C.icon_maker(np.concatenate([_hx("#180a06", "#2c140c", "#462418"), _steps(8, "#7a4218", "#b8763a", "#eab878", "#ffe2ac", "#fff8e0"), _hx("#22304a", "#3a5278", "#5c80ac", "#94b8dc"), _hx("#a81c1c", "#e04838", "#6cd0ff")]))

if __name__ == "__main__":
    C.main(DESIGNS, icon)
