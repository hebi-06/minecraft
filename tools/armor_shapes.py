#!/usr/bin/env python3
"""갑옷 부위 모양 (32×32): 투구 · 갑옷 · 바지 · 신발 × heavy (판금) · medium (반판금) · light (가죽 · 천) · mystic (로브).

각 함수는 Icon 에 판을 쌓고, 장식을 얹을 자리 (anchors) 를 돌려줌. P = 재료 표 (plate · trim · cloth · cloth2 · leather · inner · sole).
"""
import numpy as np
from scipy import ndimage

from armor_art import blank, ellipse, gem, line, mirror, poly, rect, sparkle, sym


def ndimage_erode(m):
    return ndimage.binary_erosion(m, structure=np.array([[0, 1, 0], [1, 1, 1], [0, 1, 0]]))


def _yy(cond):
    import numpy as np
    yy, xx = np.mgrid[0:32, 0:32]
    return cond(xx, yy)


# ------------------------------------------------------------------ 투구

def helmet(ic, style, P, gem_rgb):
    a = {}
    if style == "heavy":
        shell = (ellipse(16, 14.5, 10, 10.5) & _yy(lambda x, y: y < 15)) | poly([(6, 14), (25, 14), (25, 23), (23, 25), (8, 25), (6, 23)])
        ic.add(shell, P["plate"], "dome", c=(16, 12.5, 11, 13))
        ic.add(rect(6, 11, 25, 12) & shell, P["trim"], "cylh", outline=False, c=(12, 1.3))
        ic.add(rect(15, 4, 16, 10) & shell, P["trim"], "cylv", outline=False, c=(16, 1.4))
        ic.add(rect(9, 15, 22, 16), P["inner"], "flat", outline=False)
        ic.add(rect(15, 15, 16, 21), P["inner"], "flat", outline=False)
        for x, y in ((10, 20), (12, 21), (19, 21), (21, 20)):
            ic.add(rect(x, y, x, y), P["inner"], "flat", outline=False)
        ic.add(rect(7, 23, 24, 24) & shell, P["trim"], "cylh", outline=False, c=(23.5, 1.2))
        gem(ic, 16, 11, gem_rgb)
        a.update(top=(16, 4), sideL=(6, 13), sideR=(25, 13), brow=(16, 11), face=(16, 16), chin=(16, 25), plates=shell)
    elif style == "medium":
        shell = (ellipse(16, 14, 9.5, 10) & _yy(lambda x, y: y < 14)) | poly([(7, 13), (25, 13), (25, 22), (22, 25), (10, 25), (7, 22)])
        ic.add(shell, P["plate"], "dome", c=(16, 12, 10.5, 12))
        ic.add(poly([(11, 15), (21, 15), (21, 21), (19, 24), (13, 24), (11, 21)]), P["inner"], "flat", outline=False)
        ic.add(rect(15, 11, 16, 20), P["plate"], "cylv", c=(16, 1.2))
        ic.add(rect(7, 12, 24, 13) & shell, P["trim"], "cylh", outline=False, c=(12.5, 1.2))
        ic.add(rect(15, 4, 16, 11) & shell, P["trim"], "cylv", outline=False, c=(16, 1.3))
        sparkle(ic, 9, 17, ic.mats[P["trim"]]["ramp"][4])
        sparkle(ic, 22, 17, ic.mats[P["trim"]]["ramp"][3])
        gem(ic, 16, 12, gem_rgb)
        a.update(top=(16, 4), sideL=(7, 13), sideR=(24, 13), brow=(16, 12), face=(16, 18), chin=(16, 25), plates=shell)
    elif style == "light":
        hood = poly([(16, 3), (21, 5), (25, 11), (26, 19), (25, 26), (7, 26), (6, 19), (7, 11), (11, 5)])
        ic.add(hood, P["cloth"], "cloth", c=None, folds=(11, 21))
        rim = ellipse(16, 17.5, 7.6, 8) & ~ellipse(16, 17.8, 6.0, 6.5) & hood
        ic.add(rim, P["cloth2"], "cylh", outline=True, c=(17, 8), soft=1.2)
        face = ellipse(16, 17.8, 6.0, 6.5) & hood
        ic.add(face, P["inner"], "flat", outline=False)
        ic.add(poly([(10, 21), (22, 21), (21, 25), (11, 25)]) & hood, P["cloth2"], "cloth", outline=True)
        ic.glow(rect(13, 17, 13, 17) | rect(18, 17, 18, 17), ic.mats[P["accent"]]["ramp"][4])
        ic.glow(rect(14, 17, 14, 17) | rect(19, 17, 19, 17), ic.mats[P["accent"]]["ramp"][2])
        gem(ic, 16, 10, gem_rgb, size=2)
        a.update(top=(16, 3), sideL=(7, 11), sideR=(25, 11), brow=(16, 10), face=(16, 18), chin=(16, 26), plates=hood & ~face)
    else:  # mystic — 마법사 모자 (끝이 오른쪽으로 꺾인 고깔 + 넓은 챙 + 띠)
        brim = ellipse(16, 24.6, 13.4, 3.3)
        ic.add(brim, P["cloth"], "cylh", c=(23.6, 3.6))
        cone = poly([(8, 24), (11, 16), (14, 9), (16, 5), (18, 3), (21, 2), (25, 3), (21, 4), (19, 6), (19, 10), (21, 16), (24, 24)])
        ic.add(cone, P["cloth"], "cloth", folds=(13, 18))
        band = rect(0, 19, 31, 21) & cone
        ic.add(band, P["trim"], "cylh", c=(20, 1.6))
        ic.add(rect(23, 2, 25, 4) & cone, P["trim"], "bevel", bevel=1.0)
        gem(ic, 16, 20, gem_rgb)
        a.update(top=(23, 3), sideL=(3, 24), sideR=(28, 24), brow=(16, 20), face=(16, 23), chin=(16, 27), plates=cone & ~band,
                 band=(19, 10, 22), crown=(19, 10, 22), spots=[(13, 15), (17, 10)])
    return a


# ------------------------------------------------------------------ 갑옷 (가슴)

def chest(ic, style, P, gem_rgb):
    a = {}
    if style == "heavy":
        torso = poly([(10, 6), (22, 6), (25, 9), (24, 27), (8, 27), (7, 9)])
        ic.add(torso, P["plate"], "cylv", c=(16, 10.5))
        ic.add(ellipse(16, 5.6, 3.6, 2.0), P["inner"], "flat", outline=False)
        ic.add(rect(15, 8, 16, 18) & torso, P["plate"], "cylv", outline=False, c=(16, 1.2), lift=0.08)
        ic.add(poly([(9, 19), (23, 19), (23, 21), (9, 21)]) & torso, P["plate"], "cylh", c=(20, 1.6))
        ic.add(poly([(9, 22), (23, 22), (23, 24), (9, 24)]) & torso, P["plate"], "cylh", c=(23, 1.6))
        ic.add(rect(8, 25, 24, 27) & torso, P["leather"], "cylh", c=(26, 1.6))
        ic.add(rect(15, 25, 17, 27), P["trim"], "bevel", bevel=1)
        for cx in (8.5, 23.5):
            ic.add(ellipse(cx, 10, 5.6, 4.8), P["plate"], "dome", c=(cx - 0.5, 9, 6, 5.5))
            ic.add(ellipse(cx, 12.2, 5.4, 2.6) & ~ellipse(cx, 10.6, 5.4, 3.4), P["trim"], "cylh", outline=False, c=(13, 1.4))
        gem(ic, 16, 10, gem_rgb)
        a.update(shoulderL=(8, 5), shoulderR=(24, 5), center=(16, 15), belt=(16, 26), hem=(16, 27), neck=(16, 5), plates=torso)
    elif style == "medium":
        torso = poly([(10, 6), (22, 6), (24, 9), (23, 27), (9, 27), (8, 9)])
        ic.add(torso, P["plate"], "cylv", c=(16, 9.5))
        ic.add(rect(11, 5, 21, 7) & ~ellipse(16, 5.6, 3.4, 1.9), P["trim"], "cylh", c=(6, 1.5))
        ic.add(ellipse(16, 5.6, 3.4, 1.9), P["inner"], "flat", outline=False)
        ic.add(rect(9, 20, 23, 22) & torso, P["plate"], "cylh", c=(21, 1.5))
        ic.add(rect(9, 23, 23, 24) & torso, P["leather"], "cylh", c=(23.5, 1.2))
        ic.add(rect(9, 25, 23, 27) & torso, P["leather"], "cylh", c=(26, 1.5))
        ic.add(rect(15, 25, 17, 27), P["trim"], "bevel", bevel=1)
        for cx, s in ((9.5, -1), (22.5, 1)):
            ic.add(ellipse(cx, 9.5, 4.8, 3.6), P["plate"], "dome", c=(cx - 0.5, 8.5, 5, 4.5))
            ic.add(ellipse(cx + s * 0.6, 12.0, 4.4, 2.6) & ~ellipse(cx, 9.6, 4.8, 3.6), P["trim"], "cylh", c=(12.5, 1.4))
        gem(ic, 16, 10, gem_rgb)
        a.update(shoulderL=(9, 6), shoulderR=(23, 6), center=(16, 15), belt=(16, 26), hem=(16, 27), neck=(16, 5), plates=torso)
    elif style == "light":
        torso = poly([(11, 6), (21, 6), (23, 9), (22, 27), (10, 27), (9, 9)])
        ic.add(torso, P["cloth"], "cloth", folds=(13, 19))
        sl = poly([(9, 7), (12, 6), (12, 15), (7, 16), (5, 12)])
        ic.add(sl, P["cloth2"], "cloth")
        ic.add(mirror(sl), P["cloth2"], "cloth")
        ic.add(poly([(13, 6), (16, 11), (19, 6)]), P["inner"], "flat", outline=False)
        ic.add(line([(11, 8), (21, 21)], 2) & torso, P["leather"], "cylv", outline=True, c=(16, 3))
        ic.add(rect(10, 23, 22, 25) & torso, P["leather"], "cylh", c=(24, 1.5))
        ic.add(rect(15, 23, 17, 25), P["trim"], "bevel", bevel=1)
        for y in (13, 16, 19):
            sparkle(ic, 12 + (y - 13) * 0.6 // 1 + 1, y, ic.mats[P["trim"]]["ramp"][3])
        gem(ic, 18, 24, gem_rgb, size=2)
        a.update(shoulderL=(8, 7), shoulderR=(24, 7), center=(16, 16), belt=(16, 24), hem=(16, 27), neck=(16, 6), plates=torso)
    else:  # mystic — 긴 로브 (나팔 소매) + 어깨 망토 (가장자리 띠) + 여밈 보석
        robe = poly([(11, 6), (21, 6), (24, 10), (27, 29), (5, 29), (8, 10)])
        ic.add(robe, P["cloth"], "cloth", folds=(10, 16, 22))
        sl = poly([(8, 10), (3, 23), (9, 24), (11, 14)])
        ic.add(sl, P["cloth"], "cloth", folds=(6,))
        ic.add(mirror(sl), P["cloth"], "cloth", folds=(25,))
        cuff = line([(3, 22), (9, 23)], 2) & sl
        ic.add(cuff, P["trim"], "cylh", outline=False, c=(22.5, 1.2))
        ic.add(mirror(cuff), P["trim"], "cylh", outline=False, c=(22.5, 1.2))
        ic.add(rect(15, 14, 16, 29) & robe, P["trim"], "cylv", outline=False, c=(16, 1.3))
        ic.add(rect(9, 19, 23, 20) & robe, P["cloth2"], "cylh", outline=True, c=(19.5, 1.2))
        ic.add(rect(5, 28, 27, 29) & robe, P["trim"], "cylh", outline=False, c=(28.5, 1.2))
        mantle = poly([(10, 4), (22, 4), (26, 9), (25, 12), (20, 13), (16, 15), (12, 13), (7, 12), (6, 9)])
        ic.add(mantle, P["cloth2"], "dome", c=(15.5, 6.5, 11.5, 8.5))
        edge = line([(6, 11), (8, 12), (12, 13), (16, 15), (20, 13), (24, 12), (26, 11)], 1) & mantle
        ic.add(edge, P["trim"], "flat", outline=False)
        ic.add(ellipse(16, 5.4, 3.0, 1.6), P["inner"], "flat", outline=False)
        gem(ic, 16, 11, gem_rgb)
        a.update(shoulderL=(8, 7), shoulderR=(24, 7), center=(16, 22), belt=(16, 19), hem=(16, 29), neck=(16, 4), plates=robe & ~mantle,
                 band=(12, 9, 23), spots=[(11, 24), (21, 24), (16, 25)])
    return a


# ------------------------------------------------------------------ 바지

def legs(ic, style, P, gem_rgb):
    a = {}
    if style == "mystic":
        # 통 넓은 바지 (밑단 띠) + 가운데 앞자락 (테두리 · 뾰족한 끝) + 허리 띠 (매듭 · 늘어진 끈)
        left = poly([(7, 7), (16, 7), (16, 12), (14, 15), (14, 27), (6, 27), (6, 19)])
        right = mirror(left)
        hip = poly([(7, 7), (24, 7), (24, 12), (17, 15), (14, 15), (7, 12)])
        ic.add(left, P["cloth"], "cloth", folds=(9, 12))
        ic.add(right, P["cloth"], "cloth", folds=(19, 22))
        ic.add(hip, P["cloth"], "cloth", folds=(11, 20))
        ic.add((left | right) & rect(0, 25, 31, 27), P["trim"], "cylh", c=(26, 1.4))
        tab = poly([(12, 7), (19, 7), (19, 19), (15.5, 23), (12, 19)])
        ic.add(tab, P["cloth2"], "cloth", folds=(15.5,))
        rim_ = tab & ~ndimage_erode(tab)
        ic.add(rim_ & ~rect(0, 0, 31, 8), P["trim"], "flat", outline=False)
        ic.add(rect(7, 4, 24, 7), P["trim"], "cylh", c=(5.5, 2.0))
        ic.add(poly([(20, 7), (22, 7), (23, 14), (21, 14)]), P["cloth2"], "cloth")
        ic.add(rect(19, 4, 22, 7), P["cloth2"], "bevel", bevel=1.2)
        gem(ic, 16, 5, gem_rgb)
        a.update(belt=(16, 5), kneeL=(10, 18), kneeR=(21, 18), hem=(16, 27), plates=(left | right | hip) & ~tab, band=(5, 8, 18),
                 spots=[(15, 14), (10, 21), (21, 21)])
        return a
    left = poly([(8, 7), (14, 7), (14, 26), (13, 27), (9, 27), (8, 20)])
    right = mirror(left)
    hip = poly([(8, 7), (23, 7), (23, 12), (17, 13), (14, 13), (8, 12)])
    if style == "heavy":
        ic.add(left, P["plate"], "cylv", c=(11.5, 4.2))
        ic.add(right, P["plate"], "cylv", c=(20.5, 4.2))
        ic.add(hip, P["plate"], "cylh", c=(9.5, 3))
        ic.add(poly([(8, 8), (13, 8), (13, 13), (9, 14)]), P["plate"], "bevel", bevel=1.6)
        ic.add(mirror(poly([(8, 8), (13, 8), (13, 13), (9, 14)])), P["plate"], "bevel", bevel=1.6)
        for cx in (11.5, 20.5):
            ic.add(ellipse(cx, 18.5, 3.6, 2.9), P["trim"], "dome", c=(cx - 0.4, 17.8, 3.8, 3.3))
        ic.add(rect(8, 4, 23, 7), P["leather"], "cylh", c=(5.5, 2.0))
        ic.add(rect(14, 4, 17, 7), P["trim"], "bevel", bevel=1)
        a.update(belt=(16, 5), kneeL=(11, 18), kneeR=(21, 18), hem=(16, 27))
    elif style == "medium":
        ic.add(left, P["leather"], "cylv", c=(11.5, 4.2))
        ic.add(right, P["leather"], "cylv", c=(20.5, 4.2))
        ic.add(hip, P["leather"], "cylh", c=(9.5, 3))
        ic.add(left & _yy(lambda x, y: y >= 17), P["plate"], "cylv", c=(11.5, 4.0))
        ic.add(right & _yy(lambda x, y: y >= 17), P["plate"], "cylv", c=(20.5, 4.0))
        for cx in (11.5, 20.5):
            ic.add(ellipse(cx, 17.5, 3.2, 2.4), P["trim"], "dome", c=(cx - 0.4, 17, 3.4, 2.8))
        ic.add(rect(8, 4, 23, 7), P["leather"], "cylh", c=(5.5, 2.0))
        ic.add(rect(14, 4, 17, 7), P["trim"], "bevel", bevel=1)
        a.update(belt=(16, 5), kneeL=(11, 17), kneeR=(21, 17), hem=(16, 27))
    else:  # light
        ic.add(left, P["cloth"], "cloth", folds=(11,))
        ic.add(right, P["cloth"], "cloth", folds=(21,))
        ic.add(hip, P["cloth"], "cloth")
        for y0 in (20, 23):
            ic.add((left | right) & rect(0, y0, 31, y0 + 1), P["cloth2"], "cylh", outline=True, c=(y0 + 1, 1.2))
        ic.add(rect(8, 4, 23, 7), P["leather"], "cylh", c=(5.5, 2.0))
        ic.add(rect(20, 7, 23, 11), P["leather"], "bevel", bevel=1.2)
        ic.add(rect(14, 4, 17, 7), P["trim"], "bevel", bevel=1)
        a.update(belt=(16, 5), kneeL=(11, 17), kneeR=(21, 17), hem=(16, 27))
    gem(ic, 16, 5, gem_rgb, size=2)
    a["plates"] = left | right | hip
    return a


# ------------------------------------------------------------------ 신발 (한 켤레 — 뒤 · 앞)

def _boot(ic, style, P, dx, dy, back):
    shaft = rect(7 + dx, 12 + dy, 13 + dx, 23 + dy)
    foot = poly([(3 + dx, 23 + dy), (13 + dx, 23 + dy), (14 + dx, 27 + dy), (13 + dx, 28 + dy), (3 + dx, 28 + dy), (2 + dx, 26 + dy)])
    cuff = (10 + dx, 11 + dy)
    if style == "mystic":
        # 마법사 장화: 접힌 목 (V) + 위로 말린 뾰족 코
        shaft = rect(8 + dx, 14 + dy, 13 + dx, 23 + dy)
        foot = poly([(1 + dx, 22 + dy), (3 + dx, 23 + dy), (13 + dx, 23 + dy), (14 + dx, 27 + dy), (13 + dx, 28 + dy), (4 + dx, 28 + dy), (2 + dx, 26 + dy),
                     (1 + dx, 24 + dy)])
        foot |= rect(0 + dx, 21 + dy, 1 + dx, 22 + dy)
        cuff = (10 + dx, 12 + dy)
    lift = -0.06 if back else 0.0
    if style == "light":
        ic.add(shaft | foot, P["leather"], "cylv", c=(10 + dx, 4), lift=lift)
        for y in (15, 18, 21):
            ic.add(rect(7 + dx, y + dy, 13 + dx, y + dy), P["cloth2"], "flat", outline=False)
        ic.add(rect(6 + dx, 11 + dy, 14 + dx, 13 + dy), P["cloth2"], "cylh", c=(12 + dy, 1.4), lift=lift)
    elif style == "mystic":
        ic.add(shaft | foot, P["cloth"], "cloth", folds=(10.5 + dx,), lift=lift)
        ic.add(rect(8 + dx, 20 + dy, 13 + dx, 20 + dy) | rect(3 + dx, 24 + dy, 4 + dx, 24 + dy), P["trim"], "flat", outline=False)
        ic.add(poly([(7 + dx, 12 + dy), (14 + dx, 12 + dy), (14 + dx, 15 + dy), (10.5 + dx, 17 + dy), (7 + dx, 15 + dy)]), P["cloth2"], "bevel", bevel=1.3,
               lift=lift)
        ic.add(rect(7 + dx, 12 + dy, 14 + dx, 12 + dy), P["trim"], "flat", outline=False)
    else:
        mat = P["plate"]
        ic.add(shaft, mat, "cylv", c=(10 + dx, 3.8), lift=lift)
        ic.add(foot, mat, "cylh", c=(25.5 + dy, 3), lift=lift)
        if style == "heavy":
            ic.add(poly([(3 + dx, 23 + dy), (8 + dx, 23 + dy), (8 + dx, 26 + dy), (2 + dx, 26 + dy)]), mat, "bevel", bevel=1.4, lift=lift)
            ic.add(poly([(6 + dx, 11 + dy), (14 + dx, 11 + dy), (14 + dx, 14 + dy), (10 + dx, 16 + dy), (6 + dx, 14 + dy)]), P["trim"], "bevel", bevel=1.5, lift=lift)
        else:
            ic.add(rect(6 + dx, 11 + dy, 14 + dx, 13 + dy), P["trim"], "cylh", c=(12 + dy, 1.4), lift=lift)
            ic.add(rect(7 + dx, 19 + dy, 13 + dx, 22 + dy), P["leather"], "bevel", bevel=1.2, lift=lift)
    ic.add(rect(2 + dx, 28 + dy, 14 + dx, 28 + dy) & ~rect(0, 0, 1 + dx, 31), P["sole"], "flat", outline=False)
    return cuff, (3 + dx, 25 + dy), shaft | foot


def boots(ic, style, P, gem_rgb):
    cuffB, toeB, mB = _boot(ic, style, P, 12, -2, True)
    cuffF, toeF, mF = _boot(ic, style, P, 0, 0, False)
    if style == "mystic":
        gem(ic, 10, 14, gem_rgb, size=2)
        spots = [(10, 21), (22, 18)]
    else:
        gem(ic, 10, 12, gem_rgb, size=2)
        spots = [(10, 17), (22, 15)]
    return {"cuffF": cuffF, "cuffB": cuffB, "toeF": toeF, "toeB": toeB, "plates": mB | mF, "spots": spots,
            "band": (cuffF[1], cuffF[0] - 3, cuffF[0] + 3)}


PIECE_FN = {"helmet": helmet, "chest": chest, "legs": legs, "boots": boots}
