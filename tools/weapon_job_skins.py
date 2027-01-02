#!/usr/bin/env python3
"""2차 직업 무기 스킨 14 (2026-12-29 · 2027-01-02 정령술사 줄 둘을 더해 16) — 사용자 "각 2차 직업에 컨셉에 맞게 무기 스킨을 만들어주자".

직업마다 **궁극기를 무기로 굳힌 모습** (이름도 궁극기 이름): 엑스칼리버 · 블러드 문 · 헤븐 클리버 · 핌불윈터 · 콘스텔레이션 · 팬텀 갤리온 · 아스널 게이트 ·
블레이드 이클립스 · 미러 월드 · 그랜드 피날레 · 던브레이커 · 라스트 벨 · 아크엔젤 · 피의 창세록. 색은 jobs.json 의 직업 색 둘 + 바탕색 (무지개 없음).

방식 = 레바테인 5판 (tools/weapon_laevateinn.py — 사용자 "사진방식으로 ㄱㄱ" · "그라게이션 같은거 넣어서 더 디테일을 높여줘"): 굵은 칸 (칸 = 디자인 1 = 그림 한 칸) ·
넓은 면 + 밝은 테 · 칸마다 단을 달리한 그라데이션 · 12장으로 움직이는 빛. 불꽃 판 · 잔무늬 없음 ("불꽃이 별로임" · "그림 좀 줄이자"), 손잡이는 짧고 날은 크게
("손잡이가 너무 크지 않나? 날도 너무 작은거 같고"), 도끼 · 홀은 손 아래 자루를 짧게.

  python3 tools/weapon_job_skins.py --preview out.png [직업 id …]   # 옆 · 뒤 · 비스듬히 · 밤 · 아이콘 (확인용)
  python3 tools/weapon_job_skins.py                                # 게임 파일로 (weapon_models.py 뒤에 — 그 도구가 models/item/model 을 비움)
  python3 tools/weapon_job_skins.py --check                        # 다시 만들어도 지금 파일과 같은지
"""
import argparse
import json
import math
import os
import shutil
import sys
import tempfile

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import java_model_view as jmv  # noqa: E402
import weapon_job_kit as K  # noqa: E402
import weapon_laevateinn as L  # noqa: E402
import weapon_tomes  # noqa: E402
from weapon_job_kit import flow, gem, gem_mat, glass, grad, lv, metal, night, pulse  # noqa: E402,F401

ROOT = L.ROOT
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg")
COSMETICS = os.path.join(ROOT, "src", "main", "resources", "mmorpg", "cosmetics.json")
ICON = 32


# ------------------------------------------------------------ 검 — 소드마스터 · 블러드 나이트


def swordmaster():
    """엑스칼리버 — 새벽빛 성검. 끝으로 갈수록 넓어졌다 뾰족해지는 상아빛 양날의 가운데로 금빛이 손잡이에서 칼끝까지 흐르고, 금빛 날개 셋씩을 펼친 코등이 한가운데에 별 보석"""
    d = L.Design("sword", "sword_transcend_lv0", "엑스칼리버")
    v = d.vox
    IV = grad("ivory", 12, "#7f7458", "#b5a988", "#e0d8bd", "#f6f1e0", "#fffdf6", emit=4, sheen=2)
    RIM = grad("rim", 6, "#fff0c4", "#fffaea", "#ffffff", emit=12, edge=False)
    LIGHT = flow("light", "#d9820f", "#ffae2a", "#ffd24e", "#ffeb92", "#fffbe0", lam=22, noise=0.12)
    GOLD = metal("gold", "#55300a", "#935d12", "#d2952a", "#f6cb50", "#fff0ac")
    FEA = grad("feather", 9, "#8a5210", "#c07f1c", "#e9b43a", "#ffd867", "#fff0b0", "#ffffff", emit=7)
    NAVY = metal("navy", "#0b1030", "#141d4e", "#1f2c74", "#32459e", "#5a72cc")
    y0, y1 = 12, 58

    def half(y):
        for lim, h in ((16, 5), (28, 4), (43, 5), (47, 4), (51, 3), (54, 2)):
            if y < lim:
                return h
        return 1

    for y in range(y0, y1):
        h, g = half(y), (y - y0) / (y1 - 1.0 - y0)
        for s in (-1, 1):
            for i in range(h):
                z = i if s > 0 else -1 - i
                j = h - 1 - i
                if h == 1:
                    v.put(y, z, 0.375, RIM, 5)
                elif j == 0:
                    v.put(y, z, 0.25, RIM, lv(g, 2, 5))
                elif i == 0:
                    v.put(y, z, 0.625, LIGHT, 1 if y > 40 else 0)
                elif i == 1 and h >= 5 and y > 18:
                    v.put(y, z, 0.75, FEA, lv(g, 3, 7))
                else:
                    v.put(y, z, 0.625 if j == 1 else 0.875, IV, lv(0.35 * g + 0.65 * (1.0 - (j - 1) / max(1, h - 2)), 2, 11))
    # 날 밑동의 금 상감 (빛을 따라 올라가는 뾰족)
    for y in range(12, 28):
        for z in range(1, 4):
            if z <= (3 if y < 16 else 2 if y < 21 else 1):
                for q in (z, -1 - z):
                    v.put(y, q, 1.0, GOLD)
    wing = [
        ".............t",
        "............tf",
        "...........tff",
        "........t..eff",
        ".......tf.eff.",
        ".......ff.eff.",
        "....t.eff.ff..",
        "...tf.ef.eff..",
        "..Bffeffeff...",
        ".BBBfeffef....",
        "BBBBBfffe.....",
        "BBBBBee.......",
        "BBBB..........",
        "BBBB..........",
        "BBB...........",
        "BBB...........",
    ]
    K.stamp2(v, 19, wing, {"t": (FEA, 0.5, 8), "f": (FEA, 1.0, 5), "e": (FEA, 1.0, 2), "B": (GOLD, 1.5)})
    G = gem_mat("#7a4a0a", "#e8981c", "#ffc544", "#ffe79a", "#ffffff")
    L.fill(v, [(4.4, 0), (8.5, 4.1), (12.6, 0), (8.5, -4.1)], 1.625, NAVY)
    gem(d, 8.5, 0, 3.1, 2.0, G)
    K.grip(v, -4, 4, NAVY, GOLD, GOLD)
    v.stamp(-5, -3, [".GGGG.", "GGFFGG", "GFFFFG", "GGFFGG", ".GGGG.", "..GG..", "..GG.."], {"G": (GOLD, 1.0), "F": (LIGHT, 1.25)})
    d.fp_scale = 0.5
    d.icon_fat = 1.15
    return d


def bloodknight():
    """블러드 문 — 피를 바친 저주의 검. 코등이는 핏빛 초승달이고 그 위로 휘어진 검은 날이 솟는다. 날 가운데의 핏줄은 칼끝에서 심장 (보석) 으로 거꾸로 흐름.
    등에는 가시, 자루 끝에는 끊어진 사슬 (헬 체인)"""
    d = L.Design("sword", "sword_transcend_lv0", "블러드 문")
    v = d.vox
    WINE = grad("wine", 10, "#0b0408", "#1a080f", "#2f0d18", "#4a1522", "#6d2130", "#94364a")
    EDGE = grad("edge", 7, "#8f6f78", "#c4a9ad", "#eadbd8", "#fff6f2", emit=9, edge=False)
    BLOOD = flow("blood", "#4a0009", "#8c0013", "#cf0a22", "#ff3346", "#ff8f90", lam=20, down=True, noise=0.25)
    MOON = grad("moon", 11, "#3d0008", "#74000f", "#ae0519", "#e3182e", "#ff4b54", "#ff9b94", "#ffe0d4", emit=13, sheen=1)
    IRON = metal("iron", "#0c0709", "#1f1519", "#36272c", "#5c464c", "#8c7177")
    LEA = metal("leather", "#1a0306", "#36070d", "#560d16", "#7d1a24", "#a83440")
    HOT = Mat_hot("hot", "#cf0a22", "#ff3346", "#ff9b94")
    pts = [(12.0, 0.0), (22.0, 1.1), (33.0, 1.2), (43.0, -0.5), (51.0, -3.6), (57.5, -8.0)]
    cells = K.band(pts, [4.4, 4.7, 5.0, 4.4, 3.0, 0.5])
    curved(v, cells, WINE, EDGE, BLOOD, inner=1, ts=1.0)
    # 등의 가시 (박쥐 날개 끝처럼 아래로 누움)
    for y, z in ((20, 6), (29, 6), (38, 6)):
        v.rect(y, y + 3, z - 2, z, 0.75, WINE, 3)
        v.put(y + 1, z, 0.75, WINE, 5)
        v.put(y, z, 0.75, WINE, 6)
        v.put(y, z + 1, 0.5, MOON, 6)
        v.put(y - 1, z + 1, 0.375, EDGE, 6)
    # 핏빛 초승달 (가운데 (15, 0) · 바깥 반지름 11.5 · 안쪽 원은 위로 밀림)
    for i in range(-13, 14):
        for j in range(-13, 14):
            dy, dz = i + 0.5, j + 0.5
            r = math.hypot(dy, dz)
            if r >= 11.6 or math.hypot(dy - 5.4, dz) < 10.1:
                continue
            din, dout = math.hypot(dy - 5.4, dz) - 10.1, 11.6 - r
            up = (dy + 11.5) / 20.0
            if din < 1.05:  # 안쪽 테 (달빛)
                v.put(15 + i, j, 1.0, MOON, lv(0.55 + 0.45 * up, 6, 10))
            else:
                crater = (i, abs(j + 0.5)) in ((-10, 2.5), (-9, 5.5), (-8, 6.5), (-6, 8.5), (-9, 2.5), (-3, 9.5))
                v.put(15 + i, j, 1.25 + 0.125 * min(3, int(min(din, dout))), MOON, lv(0.12 + 0.62 * up, 1, 8) - (2 if crater else 0) - (1 if dout < 1 else 0))
    G = gem_mat("#5a0010", "#c00a20", "#ff3a48", "#ffb0a8", "#fff0ea", beat=True)
    K.L.fill(v, [(2.4, 0), (6.4, 4.0), (10.4, 0), (6.4, -4.0)], 1.875, IRON)
    gem(d, 6.4, 0, 3.1, 2.3, G, name="heart")
    K.grip(v, -5, 3, LEA, IRON, IRON)
    v.stamp(-6, -2, ["IIII", "IRRI", "IRRI", ".II."], {"I": (IRON, 1.0), "R": (BLOOD, 1.0)})
    K.chain(v, -10, 0, 3, IRON, HOT)
    d.fp_scale = 0.5
    d.icon_fat = 1.15
    return d


def Mat_hot(name, *cols):
    c0 = K._hx(*cols)

    def fn(c):
        k = 0.5 + 0.5 * np.sin(K.TAU * (c.frame / L.FRAMES + c.y / 7.0))
        return K._rgba(c0[np.clip(np.rint(k * (len(c0) - 1)).astype(int), 0, len(c0) - 1)])

    return K.Mat(name, fn, 13, anim=True)


def curved(v, cells, body, rim, core, inner=1, ts=0.875, spine=1, n_body=10, n_rim=7, core_at=None):
    """굽은 외날 (band 의 칸들): 안쪽 (inner 부호) 가장자리 = 밝은 날, 바깥 = 등, core = 등에서 core_at 칸 안쪽의 빛 줄"""
    S = set(cells)
    near = ((1, 0), (-1, 0), (0, 1), (0, -1))

    def bfs(seed):
        dist = {c: 0 for c in seed}
        todo = list(seed)
        i = 0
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
        a, b = di.get(c, 9), do.get(c, 9)
        if a == 0:
            v.put(c[0], c[1], 0.25, rim, lv(g, n_rim // 2, n_rim - 1))
        elif b < spine:
            v.put(c[0], c[1], ts, body, lv(g, 1, n_body - 4))
        elif b == (spine + 1 if core_at is None else core_at) and a >= 2:
            v.put(c[0], c[1], ts - 0.375, core, lv(g, 0, 1))
        else:
            v.put(c[0], c[1], ts - (0.5 if a == 1 else 0.125), body, lv(0.4 * g + 0.6 * (b / max(1, a + b)), 2, n_body - 1))


# ------------------------------------------------------------ 도끼 — 자이언트 슬레이어 · 프로스트 레이더


RUNES = {  # 3 × 5 칸 룬 꼴 (세로 · 비스듬한 획)
    "T": [".#.", "###", "#.#", ".#.", ".#."],
    "R": ["##.", "#.#", "##.", "#.#", "#.#"],
    "H": ["#.#", "##.", "#.#", ".##", "#.#"],
    "S": ["#..", "##.", ".##", "..#", "..#"],
    "D": ["#.#", "###", "###", "#.#", "#.#"],
}


def giantslayer():
    """헤븐 클리버 — 하늘을 가르는 거인의 큰도끼. 자루보다 높이 솟은 거대한 강철 날에 붉은 룬 넷이 차례로 타오르고, 도끼눈에는 거인의 심장, 뒤에는 거인의 엄니"""
    d = L.Design("axe", "axe_transcend_lv0", "헤븐 클리버")
    v = d.vox
    STEEL = grad("steel", 14, "#1e2a40", "#38496a", "#5a7199", "#86a0c6", "#b6cbe8", "#e0ecfb", "#ffffff", emit=2, sheen=2)
    EDGE = grad("edge", 6, "#d4e8fc", "#f0f8ff", "#ffffff", emit=12, edge=False)
    RUNE = pulse("rune", "#6e0f0a", "#c21d12", "#ff3d22", "#ff7a4c", "#ffd9b8", lo=0.6)
    BRONZE = metal("bronze", "#3a1d08", "#6f4014", "#a86c26", "#dba24a", "#ffdc94")
    DARK = metal("dark", "#0d1017", "#1c2230", "#2e3748", "#4a566c", "#6f7f9a")
    LEA = metal("leather", "#1d0c08", "#391a10", "#5a2c1a", "#7f4529", "#a9653f")
    BONE = grad("bone", 9, "#5f4f38", "#93805e", "#c5b389", "#eadcb6", "#fff8e2")
    K.haft(v, -11, 41, DARK, BRONZE, rings=(-11, -6, 6, 12), wrap=(-5, 6), cord=LEA)
    v.rect(-5, 6, -1, 1, 1.0, LEA)
    for y in (-3, 0, 3):
        v.rect(y, y + 1, -1, 1, 1.125, BRONZE)
    v.stamp(-12, -2, [".BB.", "BBBB", ".BB."], {"B": (BRONZE, 1.25)})
    poly = [(55.0, -1.5), (52.0, -6.0), (46.0, -11.5), (38.0, -16.0), (28.0, -18.4), (18.0, -17.6), (10.0, -14.4), (4.6, -9.8), (9.6, -9.0), (14.0, -6.6), (16.6, -2.0), (16.6, 0.0), (44.0, 0.0), (55.0, 0.4)]
    cells = L.main_part(L.raster(poly))
    rows = L.spans(cells)

    def spec(y, z, k):
        zs = rows[y]
        j, w = z - zs[0], len(zs)
        g = (y - 5) / 50.0
        if k == 0 and (j <= 1 or y > 44 or (y < 14 and z < -8)):
            return EDGE, 0.25, lv(0.4 + 0.6 * g, 1, 5)
        if j == 1:
            return STEEL, 0.5, 12
        if j == 2:
            return STEEL, 0.75, 11
        a = 1.0 - (j - 3) / max(1.0, w - 4.0)
        return STEEL, 1.0 + 0.125 * (j > 6), lv(0.72 * a + 0.28 * g, 1, 10)

    K.plate(v, cells, spec)
    # 날 안쪽을 따라 도는 청동 테 · 붉은 룬
    for y in range(15, 45):
        zs = rows.get(y)
        if zs:
            z = -4 if y < 40 else -3
            v.put(y, z, 1.375, BRONZE)
    for i, ch in enumerate("TRHD"):
        yt = 41 - i * 7
        zc = {0: -8, 1: -10, 2: -10, 3: -10}[i]
        for r, line in enumerate(RUNES[ch]):
            for c, s in enumerate(line):
                if s == "#":
                    v.put(yt - r, zc - 1 + c, 1.25, RUNE, (3 * i) % 12)
    # 도끼눈: 청동 판 + 거인의 심장
    v.rect(22, 36, -3, 3, 1.75, DARK)
    for y in (22, 35):
        v.rect(y, y + 1, -3, 3, 1.875, BRONZE)
    v.stamp(34, -3, ["B....B", "BB..BB", "......", "......", "......", "......", "......", "......", "......", "......", "BB..BB", "B....B"], {"B": (BRONZE, 1.875)})
    H = gem_mat("#4a0604", "#b0140e", "#ff3a24", "#ff8a62", "#fff0da", beat=True)
    L.fill(v, [(24.4, 0), (29, 4.6), (33.6, 0), (29, -4.6)], 1.875, BRONZE)
    gem(d, 29, 0, 3.5, 2.4, H, name="heart")
    # 거인의 엄니 (뒤)
    tusk = K.band([(25.0, 3.0), (27.0, 6.8), (31.0, 10.2), (37.0, 11.8), (43.0, 11.0)], [2.9, 2.7, 2.2, 1.5, 0.4])
    for (y, z), (g, u) in sorted(tusk.items()):
        v.put(y, z, max(0.375, 1.375 * (1 - 0.7 * g)), BONE, lv(0.35 + 0.65 * g - 0.18 * u, 0, 8))
    for k in (0.30, 0.52):
        for (y, z), (g, u) in tusk.items():
            if abs(g - k) < 0.035:
                v.put(y, z, 1.375, BRONZE)
    d.fp_scale = 0.48
    return d


def frostraider():
    """핌불윈터 — 빙하에서 떼어 낸 얼음 도끼. 가운데 서리 심장에서 결정 면이 부챗살로 갈라지고, 날 끝마다 고드름이 솟는다. 위 · 뒤에도 얼음 가시, 자루 목에는 흰 털"""
    d = L.Design("axe", "axe_transcend_lv0", "핌불윈터")
    v = d.vox
    ICE = grad("ice", 14, "#0c2a56", "#174f8c", "#2a7fc0", "#56b4e4", "#96dcf8", "#d2f4ff", "#ffffff", emit=5, sheen=2)
    RIM = grad("rim", 6, "#c4efff", "#e8faff", "#ffffff", emit=12, edge=False)
    CLEAR = glass("clear", 8, "#3f9ad6", "#84d2f4", "#c6f0ff", "#ffffff", emit=9, a0=150, a1=230)
    CRACK = flow("crack", "#56b4e4", "#a4e6ff", "#e2faff", "#ffffff", lam=14, noise=0.2)
    IRON = metal("iron", "#0c1119", "#1a2230", "#2c3850", "#4b5d7c", "#7a90b2")
    LEA = metal("leather", "#1c120c", "#352317", "#523827", "#74543b", "#9c7858")
    FUR = grad("fur", 6, "#8995aa", "#b9c4d6", "#e1e8f2", "#ffffff")
    K.haft(v, -11, 36, IRON, IRON, rings=(-11, 7), wrap=None)
    v.rect(-9, 7, -1, 1, 1.0, LEA)
    for y in range(-8, 7, 3):
        v.rect(y, y + 1, -1, 1, 1.125, FUR, 1)
    v.stamp(-12, -3, [".IIII.", "II..II", "II..II", ".IIII."], {"I": (IRON, 0.5)})
    cy, cz = 27.0, -1.0
    shards = [  # 앞 날 (위 · 가운데 · 아래로 갈라진 빙하)
        [(33.0, -2.0), (42.0, -7.0), (48.5, -15.5), (41.0, -15.0), (38.0, -20.5), (32.0, -17.0), (27.5, -22.5), (22.5, -17.2), (15.5, -20.8), (14.6, -14.4), (4.0, -14.5), (12.5, -7.0), (20.0, -2.0)],
        [(33.0, 1.5), (45.5, 8.6), (36.0, 8.0), (31.5, 6.0)],  # 뒤 위
        [(31.0, 1.5), (30.0, 9.0), (26.5, 15.5), (24.0, 8.6), (23.0, 1.5)],  # 뒤 가운데
        [(23.0, 1.5), (19.0, 7.6), (9.5, 9.6), (17.5, 1.5)],  # 뒤 아래
        [(34.0, -3.0), (43.0, -1.8), (51.5, 0.0), (43.0, 2.4), (34.0, 3.0)],  # 꼭대기
    ]
    for si, poly in enumerate(shards):
        cells = L.main_part(L.raster(poly))
        dist = K.edge_dist(cells)
        rmax = max(math.hypot(y + 0.5 - cy, z + 0.5 - cz) for y, z in cells)
        for (y, z), k in sorted(dist.items()):
            dy, dz = y + 0.5 - cy, z + 0.5 - cz
            r, a = math.hypot(dy, dz), math.atan2(dz, dy)
            facet = int(math.floor((a + math.pi) / math.radians(17.0)))
            g = r / rmax
            step = (0, 2, -1, 1)[facet % 4]
            if k == 0:
                v.put(y, z, 0.25 if si == 0 else 0.375, RIM, lv(g, 1, 5))
            elif g > 0.80 and k <= 2:
                v.put(y, z, 0.5, CLEAR, lv(g, 1, 6))
            else:
                v.put(y, z, min(1.5, 0.625 + 0.25 * min(k, 3) + (0.125 if step > 0 else 0)), ICE, max(0, min(13, lv(g, 2, 10) + step)))
    # 서리 심장에서 갈라지는 빛 금
    for ty, tz in ((45, -13), (37, -18), (27, -20), (16, -18), (7, -13), (26, 13), (42, 7), (12, 8), (47, 0)):
        path = K.line_cells((27, -1 if tz < 0 else 0), (ty, tz))
        for i, (y, z) in enumerate(path):
            if v.has(y, z) and i > 3:
                v.paint(y, z, CRACK, 0)
    v.rect(20, 34, -3, 3, 1.75, IRON)
    for y in (20, 33):
        v.rect(y, y + 1, -3, 3, 2.0, FUR, 4)
    v.stamp(32, -3, ["I....I", "......", "......", "......", "......", "......", "......", "......", "......", "......", "I....I"], {"I": (FUR, 2.0, 3)})
    G = gem_mat("#1b5f9e", "#5cc2f2", "#b6ecff", "#eefcff", "#ffffff")
    L.fill(v, [(22.6, 0), (27, 4.4), (31.4, 0), (27, -4.4)], 1.875, ICE, 3)
    gem(d, 27, 0, 3.4, 2.5, G)
    # 목의 흰 털 (아래가 들쭉날쭉)
    v.stamp(20, -4, [".FFFFFF.", "FFFFFFFF", "FFFFFFFF", "FFFFFFFF", "FF.FFFFF", "F..FF.FF", "...F...F"], {"F": (FUR, 1.75, 3)})
    for y, z, a in ((19, -3, 5), (18, 1, 5), (17, -1, 1), (17, 3, 1), (16, -4, 1), (18, -4, 4)):
        v.put(y, z, 1.75, FUR, a)
    d.fp_scale = 0.54
    return d


# ------------------------------------------------------------ 완드 — 아크메이지 · 네크로맨서


def arcmage():
    """콘스텔레이션 — 밤하늘을 담은 별 지팡이. 금빛 고리 안의 밤하늘 창에 별이 반짝이고 가운데에 큰 별, 자루를 따라 별 셋이 금실로 이어진다 (국자 자루). 목에는 누운 별 고리"""
    d = L.Design("wand", "staff_transcend_lv0", "콘스텔레이션")
    v = d.vox
    NAVY = metal("navy", "#070b26", "#101a4c", "#1c2d7e", "#3350c4", "#6a8cff")
    GOLD = metal("gold", "#54340a", "#96650f", "#d6a02c", "#fbd35a", "#fff3b8")
    GLOW = grad("goldglow", 8, "#a86e14", "#dca22c", "#ffd05a", "#ffe9a0", "#fffbe6", emit=9, sheen=2)
    SKY = night("sky", ("#060a26", "#0d1a56", "#1b37a0", "#3a66e8", "#7fa6ff"), ("#6f8cff", "#cfdcff", "#ffffff", "#fff2b8"), emit=9, rate=0.13)
    STAR = grad("star", 8, "#ffb52e", "#ffd35a", "#ffeca4", "#fffbe6", "#ffffff", emit=15, edge=False)
    THREAD = grad("thread", 6, "#7a5410", "#b9851f", "#eabb48", "#ffe590", emit=10, edge=False)
    FAINT = grad("faint", 6, "#4a68d8", "#7f9bf4", "#c4d2ff", "#ffffff", emit=10, edge=False)
    G = gem_mat("#a8690e", "#f7a826", "#ffd05a", "#fff0b4", "#ffffff")
    K.haft(v, -13, 22, NAVY, GOLD, rings=(-13, -6, 5, 18), wrap=None)
    for y in (-3, 0, 3):
        v.rect(y, y + 1, -1, 1, 1.125, GOLD)
    K.spike_y(v, -13, 5, lambda g: (GLOW, lv(g, 1, 7)), up=False, t=0.875)
    # 자루의 별 셋 (금실로 이음 — 국자의 손잡이)
    for y in range(6, 18):
        v.rect(y, y + 1, -1, 1, 1.0, THREAD, 3)
    for y in (8, 12, 16):
        v.stamp(y + 1, -2, [".SS.", "SSSS", "SSSS", ".SS."], {"S": (GLOW, 1.375, 4)})
        gem(d, y, 0, 1.3, 1.75, G)
    yc = 34
    # 고리를 받치는 초승달 목
    K.stamp2(v, 26, [
        "...........g",
        "..........gG",
        ".........GG.",
        "GG....GGGG..",
        "GGGGGGGGG...",
        "GGGGGGG.....",
        "GGGG........",
        "GGG.........",
    ], {"G": (GOLD, 1.25), "g": (GLOW, 0.75, 6)})
    # 밤하늘 창
    for i in range(-10, 10):
        for j in range(-10, 10):
            r = math.hypot(i + 0.5, j + 0.5)
            if r < 9.7:
                v.put(yc + i, j, 0.25, SKY, lv(1.0 - r / 9.7 + 0.12 * math.sin((i - j) * 0.7), 1, 8))
    # 별자리: 국자의 네 별 (옅은 별빛 실로 이음)
    nodes = [(5, -7), (4, 5), (-6, 6), (-7, -4)]
    for p, q in zip(nodes, nodes[1:] + nodes[:1]):
        for i, (y, z) in enumerate(K.line_cells(p, q)[2:-2]):
            if i % 2 == 0:  # 점선 (굵은 줄이면 창살처럼 보였음)
                v.put(yc + y, z, 0.375, FAINT, 1)
    for y, z in nodes:
        v.put(yc + y, z, 0.75, STAR, 6)
        for dy, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            v.put(yc + y + dy, z + dz, 0.5, FAINT, 2)
    # 금빛 고리 + 마디
    K.ring_yz(v, yc, 0, 11.7, 9.7, lambda a, u, y, z: (GOLD, 1.0))
    for i in range(8):
        a = i * math.pi / 4
        y, z = yc + math.cos(a) * 10.8, math.sin(a) * 10.8
        for yy in (int(math.floor(y - 0.5)), int(math.floor(y + 0.5))):
            for zz in (int(math.floor(z - 0.5)), int(math.floor(z + 0.5))):
                v.put(yy, zz, 1.375, GLOW, 6)
    # 가운데 큰 별 (또렷한 네 갈래 — 끝으로 갈수록 가늘게)
    SP = K.flat_mat("#ffd35a", "#ffeca4", "#fffbe6")
    for w, n, t in ((0.4, 9.2, 0.5), (0.8, 7.0, 0.75), (1.4, 4.4, 1.0)):
        d.box(-t, t, yc - n, yc + n, -w, w, SP, 15, name="star")
        d.box(-t - 0.12, t + 0.12, yc - w, yc + w, -n * 0.82, n * 0.82, SP, 15, name="star")
    gem(d, yc, 0, 3.2, 1.9, G)
    # 꼭대기 별 · 누운 별 고리
    K.spike_y(v, yc + 11, 4, lambda g: (GLOW, lv(g, 2, 7)), t=0.875)
    gem(d, yc + 18, 0, 1.9, 0.75, G, name="polestar")
    K.ring_xz(v, 21, 7.6, 6.4, GLOW, aux=lambda z: 3 + (abs(z) % 3))
    for x, z in ((6.9, 0.0), (-6.9, 0.0)):
        gem(d, 21.5, z, 1.5, 0.75, G, x=x, name="orbit")
    gem(d, 21.5, 7.0, 1.6, 0.8, G, name="orbit")
    gem(d, 21.5, -7.0, 1.6, 0.8, G, name="orbit")
    d.fp_scale = 0.62
    return d


SKULL = [  # 오른쪽 반 (가운데에서 바깥으로) — 위에서 아래
    "BBBB..",
    "BBBBB.",
    "BBBBBB",
    "BDDDBB",
    "DKKKDB",
    "DKGKDB",
    "DKKKDB",
    "KDDDB.",
    "KDBBD.",
    "DDDD..",
    "TKTK..",
    "TKTK..",
]


def necromancer():
    """팬텀 갤리온 — 유령선의 키. 여덟 손잡이 키 바퀴 한가운데에 선장의 해골 (모자를 쓴), 바퀴살 사이로 초록 혼빛이 일렁이고, 자루 끝은 녹슨 닻"""
    d = L.Design("wand", "staff_transcend_lv0", "팬텀 갤리온")
    v = d.vox
    WOOD = metal("wood", "#0e0b08", "#211810", "#3a2a1c", "#5b442e", "#836547")
    BONE = grad("bone", 8, "#6a5c40", "#a39270", "#d2c49c", "#efe6c6", "#fffdf0")
    RUST = metal("rust", "#150e0a", "#2f2018", "#54382a", "#81583e", "#ac7e58")
    SOUL = flow("soul", "#06401f", "#0f8a45", "#34d873", "#8dffab", "#e6ffe8", lam=12, noise=0.35)
    EYE = pulse("eye", "#0f8a45", "#34d873", "#8dffab", "#f0fff0", lo=1)
    HAT = metal("hat", "#050907", "#0d1a13", "#173024", "#28503b", "#3f7a58")
    TRIM = metal("trim", "#3a2608", "#7a5514", "#b98a2c", "#e6bd58", "#fbe6a0")
    MIST0 = K._steps(8, "#0b5a2f", "#1fa858", "#5df592", "#d8ffe0")

    def mist(c):
        w = 0.5 + 0.5 * np.sin(K.TAU * (c.frame / L.FRAMES + c.uz / 13.0) + 0.5 * c.uy)
        k = K.cell_hash(c.y, c.z, 9)
        lvl = np.clip(np.rint(1.0 + 4.0 * w * (0.55 + 0.45 * k) + 0.4 * c.aux).astype(int), 0, 7)
        out = K._rgba(MIST0[lvl])
        out[:, 3] = 95 + 16 * lvl
        return out

    MIST = K.Mat("mist", mist, 12, alpha=True, anim=True)
    K.haft(v, -11, 22, WOOD, BONE, rings=(-11, 6, 11, 16, 20), wrap=None)
    for y in range(-8, 6, 3):
        v.rect(y, y + 1, -1, 1, 1.125, RUST)
    for i, y in enumerate((9, 14, 19)):  # 등뼈 마디
        v.stamp(y + 1, -2, ["BBBB", ".BB."], {"B": (BONE, 1.25, 4)})
    yc = 33
    for i in range(-9, 9):
        for j in range(-9, 9):
            r = math.hypot(i + 0.5, j + 0.5)
            if r < 9.6:
                v.put(yc + i, j, 0.125, MIST, int(3 * (1 - r / 9.6)))
    # 바퀴 (나무 테 · 뼈 못) + 손잡이 여덟
    K.ring_yz(v, yc, 0, 12.0, 9.4, lambda a, u, y, z: (WOOD, 1.0))
    for i in range(8):
        a = i * math.pi / 4
        ca, sa = math.cos(a), math.sin(a)
        if i % 2 == 0:
            for r in range(3, 17):
                y, z = ca * r, sa * r
                for w in (-1, 0):
                    yy, zz = (int(yc + round(y)) - (1 if ca < 0 else 0), w) if i in (0, 4) else (yc + w, int(round(z)) - (1 if sa < 0 else 0))
                    if r < 10:
                        v.put(yy, zz, 0.625, WOOD)
                    elif r > 11:
                        v.put(yy, zz, 0.75, BONE if r in (12, 16) else WOOD, 5)
        else:
            for r in range(4, 17):
                yy, zz = yc + int(math.floor(ca * r)), int(math.floor(sa * r))
                if r < 10:
                    v.put(yy, zz, 0.5, WOOD)
                elif r > 11:
                    v.put(yy, zz, 0.75, BONE if r >= 16 else WOOD, 5)
                    v.put(yy, zz + (1 if sa < 0 else -1), 0.75, BONE if r >= 16 else WOOD, 3)
            y, z = yc + ca * 10.7, sa * 10.7
            v.put(int(math.floor(y)), int(math.floor(z)), 1.25, BONE, 6)
    # 선장의 해골
    top = yc + 3
    legend = {"B": (BONE, 2.5, 5), "D": (BONE, 2.25, 2), "K": (HAT, 1.75), "G": (EYE, 2.0), "T": (BONE, 2.25, 6)}
    K.stamp2(v, top, SKULL, legend)
    for r, line in enumerate(SKULL):  # 이마는 밝고 턱으로 갈수록 어둡게 · 왼쪽 위에서 빛
        for c, ch in enumerate(line):
            if ch == "B":
                g = 1.0 - r / 12.0
                v.put(top - r, c, 2.5, BONE, lv(g, 2, 6))
                v.put(top - r, -1 - c, 2.5, BONE, lv(g, 3, 7))
    # 선장 모자 (이각모 — 뼈빛 테 · 초록 매듭)
    K.stamp2(v, top + 8, [
        "HHHH.........",
        "HHHHHH.......",
        "HHHHHHHH....b",
        "HHHHHHHHH..bH",
        "HHHHHHHHHHbHH",
        "HHHHHHHHHbHHH",
        "bbHHHHbbbHHb.",
        ".bbbbbb.bbb..",
    ], {"H": (HAT, 2.75), "b": (TRIM, 3.0)})
    gem(d, top + 4.5, 0, 1.9, 3.1, gem_mat("#0b5a2f", "#34d873", "#a8ffc0", "#f0fff0"), name="cockade")
    # 바퀴에서 늘어진 끊어진 사슬
    K.chain(v, yc - 9, 9, 3, RUST, SOUL)
    # 닻
    v.rect(-21, -11, -1, 1, 0.75, RUST)
    v.stamp(-12, -5, ["RRRRRRRRRR"], {"R": (RUST, 0.625)})
    K.stamp2(v, -16, [
        ".......G.",
        "......RR.",
        "......RRR",
        ".......RR",
        "R.....RR.",
        "RR...RRR.",
        "RRRRRRR..",
        ".RRRR....",
        "RR.......",
    ], {"R": (RUST, 0.75), "G": (SOUL, 0.5)})
    d.fp_scale = 0.6
    return d

# ------------------------------------------------------------ 활 — 아스널 킹 · 블레이드 레인저


def limb_cells(pts, hw):
    """위 팔의 칸 {(y, z): (따라간 비율, 옆 자리 — 양수 = 배 (-z))} 와 아래로 뒤집은 것"""
    up = K.band(pts, hw)
    return up, {(-y - 1, z): s for (y, z), s in up.items()}


def arsenalking():
    """아스널 게이트 — 왕의 보물 활. 활 앞에 열린 황금 문 다섯에서 보물 칼이 튀어나온다 (가운데가 가장 큼). 두 팔은 테를 두른 황금 판에 붉은 보석, 팔 끝은 왕관"""
    d = L.Design("bow", "bow_transcend_lv0", "아스널 게이트")
    d.icon_upright = True
    v = d.vox
    GOLD = grad("goldp", 12, "#5a3407", "#8e5a10", "#c5861d", "#efb53a", "#ffd95e", "#ffefa4", emit=3, sheen=2)
    RIM = grad("rim", 6, "#ffe07c", "#fff2bc", "#ffffff", emit=12, edge=False)
    DARK = metal("darkgold", "#2c1804", "#573409", "#875712", "#ba8223", "#e6b04a")
    RED = grad("red", 6, "#4a0610", "#8a0f1e", "#c01c30", "#ee4350", emit=2)
    GATE = pulse("gate", "#a86a0c", "#dc9a20", "#fbc53e", "#ffe07c", "#fff0b4", lo=0.4)
    RIP = flow("ripple", "#c5861d", "#f6bf44", "#ffe58a", "#fffbe0", lam=7, noise=0.1)
    up, dn = limb_cells([(2.0, -1.8), (6.5, -5.4), (12.0, -6.4), (17.0, -3.8), (20.6, 1.4), (23.0, 6.4)], [1.7, 2.7, 3.0, 2.6, 1.9, 0.9])
    for cells, sg in ((up, 1), (dn, -1)):
        dist = K.edge_dist(set(cells))
        for (y, z), k in sorted(dist.items()):
            g, u = cells[(y, z)]
            if k == 0 and u > 0:
                v.put(y, z, 0.375, RIM, lv(g, 1, 5))
            elif k == 0:
                v.put(y, z, 0.75, DARK)
            elif abs(u) < 0.36 and k >= 2 and 0.14 < g < 0.86:
                v.put(y, z, 0.875, RED, lv(0.3 + 0.7 * g, 1, 5))
            else:
                v.put(y, z, 1.0 if k > 1 else 0.875, GOLD, lv(0.3 + 0.45 * g + 0.3 * u, 2, 11))
        # 팔 끝의 왕관 · 보석
        ye = 21 if sg > 0 else -22
        v.rect(min(ye, ye + 2 * sg), max(ye, ye + 2 * sg) + 1, 4, 6, 0.75, DARK)
    R = gem_mat("#5a0612", "#c41c30", "#ff5560", "#ffc2b8", "#ffffff")
    for sg in (1, -1):
        gem(d, sg * 12.0, -6.2, 2.0, 1.5, R, name="ruby")
        gem(d, sg * 19.4, -0.4, 1.3, 1.25, R, name="ruby")
        for i, (dz, n) in enumerate(((3, 2), (5, 3), (7, 2))):  # 왕관 셋
            for q in range(n):
                y = 23 + q if sg > 0 else -24 - q
                v.put(y, dz, 0.5, RIM if q == n - 1 else GOLD, 5 if q == n - 1 else 8)
        y0 = 22 if sg > 0 else -23
        for z in range(3, 8):
            v.put(y0, z, 0.75, GOLD, 6)
    d.box(-0.125, 0.125, -21.5, 21.5, 5.75, 6.05, K.line_mat("#e09a1e", "#ffd95e", "#fffbe0"), 15, name="string", faces=("west", "east", "north", "south"))
    # 줌통
    v.rect(-4, 4, -3, -1, 0.875, RED, 1)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -3, -1, 1.0, RED, 3)
    for y in (-5, 4):
        v.rect(y, y + 1, -4, 0, 1.125, DARK)
    # 황금 문 다섯 (세운 빛 고리 두 겹 — 쏘는 쪽을 봄) 마다 보물 칼이 앞으로 튀어나옴: 가운데 큰 칼 · 위아래로 작아지며 살짝 벌어짐
    # (2026-12-29 게임 화면: 문 하나에서 부챗살로 뻗으면 꽃잎처럼 보였음)
    B1 = K.blade_mat(("#ffe9a0", "#ffffff"), ("#c5861d", "#efb53a", "#ffe07c"), ("#fff2bc", "#ffffff"))
    B2 = K.blade_mat(("#c9d6ea", "#ffffff"), ("#7f93b4", "#b4c4dd", "#eef4ff"), ("#ff5560", "#ffc2b8"))
    B3 = K.blade_mat(("#ffcf6a", "#fff2bc"), ("#8a0f1e", "#c01c30", "#ff5a60"), ("#ffe9a0", "#ffffff"))
    GU = K.flat_mat("#8e5a10", "#efb53a", "#ffe07c")
    for y, z, r, n, w, m, t, a in ((0, -7, 5.0, 22.0, 4.9, B1, 0.75, 0), (9, -11, 3.3, 11.5, 2.9, B2, 0.5, 9), (-9, -11, 3.3, 11.5, 2.9, B2, 0.5, -9),
                                   (16, -8, 2.5, 6.0, 2.2, B3, 0.4, 20), (-16, -8, 2.5, 6.0, 2.2, B3, 0.4, -20)):
        K.ring_xy(v, y, r, r - 1.1, GATE, aux=lambda i: (2 * i) % 12, z0=z, z1=z + 1)
        K.ring_xy(v, y, 0.62 * r, 0.62 * r - 0.5, RIP, aux=1, z0=z - 1, z1=z)
        v.rect(y - 1, y + 1, z, z + 4, 0.875, DARK)  # 문을 활에 잇는 칼자루
        K.mini_sword(d, y, z, a, 2.0, n, w, t, m, GU, w + 2.4, horiz=True, tip=4)
    d.fp_scale = None
    return d


def bladeranger():
    """블레이드 이클립스 — 쌍검을 맞댄 활. 두 팔이 그대로 휘어진 칼날 (배 쪽이 달아오른 날), 줌통 앞에는 검은 해와 타오르는 테"""
    d = L.Design("bow", "bow_transcend_lv0", "블레이드 이클립스")
    d.icon_upright = True
    v = d.vox
    STEEL = grad("steel", 10, "#08080c", "#14151d", "#232632", "#3a3f50", "#5a6178", "#878fa8", emit=0, sheen=1)
    HOT = grad("hot", 9, "#5a1602", "#a83404", "#ee5a0c", "#ff8a26", "#ffbf66", emit=11, sheen=1, edge=False)
    RIM = grad("rim", 6, "#ffc070", "#ffe3b4", "#ffffff", emit=14, edge=False)
    BLACK = metal("black", "#020203", "#08070a", "#0e0c10", "#1a1518", "#2c2224")
    CORONA = pulse("corona", "#c23c04", "#ff6a14", "#ff9a3a", "#ffd08a", "#fff4dc", lo=0.4)
    LEA = metal("leather", "#120a06", "#2a160c", "#472614", "#6b3c20", "#935836")
    pts = [(3.0, -1.8), (8.0, -6.0), (14.0, -7.6), (19.0, -5.4), (22.4, 0.2), (24.4, 6.6), (27.6, 11.4)]
    up, dn = limb_cells(pts, [1.5, 2.6, 3.1, 2.9, 2.3, 1.5, 0.4])
    for cells in (up, dn):
        S = set(cells)
        near = ((1, 0), (-1, 0), (0, 1), (0, -1))
        edge = {c for c in S if any((c[0] + dy, c[1] + dz) not in S for dy, dz in near)}
        di = {c: 0 for c in edge if cells[c][1] > 0}
        todo = sorted(di)
        i = 0
        while i < len(todo):
            c = todo[i]
            i += 1
            for dy, dz in near:
                n = (c[0] + dy, c[1] + dz)
                if n in S and n not in di:
                    di[n] = di[c] + 1
                    todo.append(n)
        for c in sorted(S):
            g, u = cells[c]
            k = di.get(c, 9)
            if k == 0:
                v.put(c[0], c[1], 0.25, RIM, lv(g, 1, 5))
            elif k == 1:
                v.put(c[0], c[1], 0.5, HOT, lv(0.35 + 0.65 * g, 3, 8))
            elif k == 2:
                v.put(c[0], c[1], 0.625, HOT, lv(g, 0, 5))
            elif c in edge:
                v.put(c[0], c[1], 0.875, STEEL, lv(g, 4, 7))
            else:
                v.put(c[0], c[1], 0.75, STEEL, lv(0.2 + 0.5 * g, 1, 6))
    # 칼등의 홈 둘 (불빛)
    for sg in (1, -1):
        for y, z in ((11, -4), (12, -4), (16, -4), (17, -3)):
            yy = y if sg > 0 else -y - 1
            if v.has(yy, z):
                v.put(yy, z, 0.875, CORONA, 3)
    d.box(-0.125, 0.125, -23.5, 23.5, 5.75, 6.05, K.line_mat("#c23c04", "#ff8a26", "#ffe3b4"), 15, name="string", faces=("west", "east", "north", "south"))
    v.rect(-4, 4, -3, -1, 0.875, LEA)
    for y in (-3, 0, 2):
        v.rect(y, y + 1, -3, -1, 1.0, HOT, 2)
    for y in (-5, 4):  # 두 칼의 코등이
        v.rect(y, y + 1, -6, 1, 1.25, STEEL, 6)
        v.put(y, -7, 0.75, HOT, 6)
        v.put(y, 1, 0.75, HOT, 6)
    # 검은 해
    yc, zc = 0, -9
    for i in range(-7, 7):
        for j in range(-7, 7):
            r = math.hypot(i + 0.5, j + 0.5)
            a = math.atan2(j + 0.5, i + 0.5)
            if r < 3.6:
                v.put(yc + i, zc + j, 1.0, BLACK)
            elif r < 4.7:
                v.put(yc + i, zc + j, 0.75, CORONA, int(6 * (a / math.pi + 1)))
    # 일식 둘레의 칼끝 같은 빛살 다섯 (밑이 넓고 끝이 뾰족)
    for ang, n, w in ((0, 9.5, 3.0), (30, 5.0, 2.2), (-30, 5.0, 2.2), (58, 7.5, 2.6), (-58, 7.5, 2.6)):
        K.ray(d, 0.0, -9.0, ang, 4.2, n, w, 0.5, ("#c23c04", "#ff6a14", "#ff9a3a", "#ffd08a", "#fff4dc"))
    v.rect(-1, 1, -5, -3, 1.0, STEEL, 5)
    d.fp_scale = None
    return d


# ------------------------------------------------------------ 단검 — 트릭스터 · 피에로


def trickster():
    """미러 월드 — 깨진 거울 단검. 두 면으로 꺾인 거울 날에 자홍빛 테, 비스듬히 깨진 자리에서 끝 조각이 어긋나 떠 있고 둘레에도 작은 조각. 초승달 코등이 가운데의 손거울, 자루 끝은 반쪽 가면"""
    d = L.Design("dagger", "dagger_transcend_lv0", "미러 월드")
    v = d.vox
    LIT = grad("mirror_l", 10, "#8f80cc", "#b9adea", "#dcd4ff", "#f6f2ff", "#ffffff", emit=7, sheen=3)
    DIM = grad("mirror_d", 10, "#3a2a72", "#5a4a9c", "#8070c2", "#ab9ce4", "#d8ceff", emit=6, sheen=3)
    RIM = grad("rim", 7, "#b01e9c", "#f040c6", "#ff8ce4", "#ffd6f6", emit=14, edge=False)
    CRACK = flow("crack", "#c22aac", "#ff56d2", "#ffa6ec", "#fff0fc", lam=9, noise=0.2)
    DARK = metal("dark", "#0c0414", "#1c0b2c", "#331650", "#54287e", "#8250b4")
    MARK = pulse("mark", "#7a1070", "#d828ae", "#ff5cd6", "#ffd0f4", lo=0.8)
    MASK = grad("mask", 7, "#8d86a4", "#c4bfd4", "#ece9f4", "#ffffff", emit=2)
    half = {5: 2, 6: 3, 7: 3, 8: 4, 9: 4, 10: 4, 11: 3, 12: 3, 13: 3, 14: 3, 15: 3, 16: 2, 17: 2, 18: 2, 19: 1, 20: 1, 21: 1}

    def shard(y0, y1, cut_lo, cut_hi, dz=0, dy=0):
        cs = {(y, z) for y, h in half.items() if y0 <= y <= y1 for z in range(-h, h)}
        cs = {(y, z) for y, z in cs if (cut_lo is None or y + 0.5 > cut_lo(z + 0.5)) and (cut_hi is None or y + 0.5 < cut_hi(z + 0.5))}
        dist = K.edge_dist(cs)
        for (y, z), k in sorted(dist.items()):
            g = (y - 5) / 16.0
            yy, zz = y + dy, z + dz
            if k == 0:
                v.put(yy, zz, 0.375, RIM, lv(0.35 * g + (0.65 if z < 0 else 0.25), 1, 6))
            else:
                ridge = z in (-1, 0)
                band_on = (y - z) % 8 < 2
                m = LIT if z < 0 else DIM
                v.put(yy, zz, 0.875 if ridge else 0.625, m, lv(0.3 + 0.6 * g, 2, 6) + (2 if band_on else 0) + (1 if ridge else 0))

    def line(z):
        return 12.6 + 0.7 * z
    shard(5, 21, None, lambda z: line(z) - 0.2)
    shard(5, 21, lambda z: line(z) + 0.2, None, dz=1, dy=2)
    for z in (-2, -1, 0, 1):  # 깨진 자리를 잇는 빛
        v.put(int(line(z + 0.5)), z, 0.125, CRACK, 1)
    # 떨어져 나온 거울 조각 (세모)
    GL = K.blade_mat(("#ff8ce4", "#ffd6f6"), ("#b9adea", "#dcd4ff", "#ffffff"))
    for y, z, w, h, r in ((19.0, -4.6, 1.8, 3.2, 26.0), (12.5, 6.6, 1.6, 2.8, -24.0), (9.0, -7.4, 1.4, 2.4, 32.0), (22.0, 5.0, 1.2, 2.0, -34.0)):
        rot = ("x", r, (0.0, y, z))
        d.box(-0.25, 0.25, y - h / 2, y + h / 6, z - w / 2, z + w / 2, GL, 12, rot=rot, name="shard", D=1.5)
        d.box(-0.2, 0.2, y + h / 6, y + h / 2, z - w / 4, z + w / 4, GL, 12, rot=rot, name="shard", D=1.5)
    # 초승달 코등이 + 손거울
    v.stamp(8, -7, [
        "m............m",
        "DD..........DD",
        ".DD........DD.",
        ".DDDD....DDDD.",
        "..DDDDDDDDDD..",
        "....DDDDDD....",
    ], {"D": (DARK, 1.0), "m": (MARK, 0.75, 2)})
    M = gem_mat("#6a0e62", "#c824a4", "#f857d2", "#ffb8f0", "#ffffff")
    gem(d, 4.6, 0.0, 2.2, 1.35, M, name="hand_mirror")
    K.grip(v, -4, 3, DARK, MARK, DARK, t=0.625)
    # 반쪽 가면 (흰 반 = 웃음 · 보라 반 = 눈물) — 단검은 뒤로 쥐므로 자루 끝이 위: 이마가 바깥 (아래 줄) 으로 가게 거꾸로 그림
    v.stamp(-4, -4, [
        "...WD...",
        "..KKMM..",
        ".KWWDDM.",
        "WWWWDDMD",
        "KWWKMDDM",
        "WKKWDMMD",
        ".WWWDDD.",
        "..WWDD..",
    ], {"W": (MASK, 0.875, 6), "D": (DARK, 0.875, 1), "K": (DARK, 0.75), "M": (MARK, 0.75, 3)})
    d.fp_scale = 0.7
    return d


def pierrot():
    """그랜드 피날레 — 광대의 단검. 빨강 · 크림 마름모 무늬 날에 금테, 방울 달린 광대 모자 뿔 코등이와 주름깃, 자루 끝은 별이 그려진 깜짝 상자. 둘레에 색종이"""
    d = L.Design("dagger", "dagger_transcend_lv0", "그랜드 피날레")
    v = d.vox
    RED = grad("red", 9, "#4a0614", "#8a0f22", "#c41e34", "#ee3e4c", "#ff7a74", emit=3, sheen=1)
    CRE = grad("cream", 9, "#a07c40", "#d2b06a", "#f2dc9c", "#fff3d0", "#ffffff", emit=4, sheen=1)
    BLK = metal("black", "#070508", "#130d12", "#221820", "#3b2c36", "#5c4854")
    GOLD = metal("gold", "#5a3606", "#9a6710", "#dca42c", "#ffd55e", "#fff6c4")
    RIM = grad("rim", 6, "#ffd55e", "#ffeda6", "#ffffff", emit=12, edge=False)
    STAR = pulse("star", "#dca42c", "#ffd55e", "#fff0b0", "#ffffff", lo=0.5)
    CONF = [pulse("conf%d" % i, *c, lo=0.0) for i, c in enumerate((("#8a0f22", "#ee3e4c", "#ff9a90"), ("#9a6710", "#ffd55e", "#fff6c4"), ("#a07c40", "#fff3d0", "#ffffff")))]
    cells = K.band([(5.0, 0.0), (9.0, 0.9), (13.0, 0.9), (16.5, -0.6), (19.2, -3.4), (20.8, -7.0)], [2.8, 3.3, 3.2, 2.5, 1.5, 0.4])
    dist = K.edge_dist(set(cells))
    for (y, z), k in sorted(dist.items()):
        g, u = cells[(y, z)]
        if k == 0:
            v.put(y, z, 0.25 if u > 0 else 0.625, RIM, lv(g, 1, 5) if u > 0 else 1)
            continue
        hw = 3.3 - 2.0 * max(0.0, g - 0.55)
        q = (y - 6) % 6
        inside = abs(u) * hw + abs(q - 2.5) * 0.92 < 2.75  # 가운데 마름모 줄 (빨강 · 검정 번갈아)
        lit = lv(0.35 + 0.35 * g + 0.3 * u, 2, 7)
        if inside:
            v.put(y, z, 0.875, BLK if ((y - 6) // 6) % 2 else RED, lit)
        else:
            v.put(y, z, 0.5 if k == 1 else 0.625, CRE, lit)
    # 광대 모자 뿔 (왼쪽 빨강 · 오른쪽 검정) + 금방울 + 주름깃
    v.stamp(9, -8, [
        ".gg..........gg.",
        "gggg........gggg",
        "gggg........gggg",
        ".RR..........KK.",
        ".RRR........KKK.",
        "..RRRR....KKKK..",
        "...RRRRRKKKKK...",
        "....CRCRCRCR....",
    ], {"g": (GOLD, 1.125), "R": (RED, 0.875, 5), "K": (BLK, 0.875), "C": (CRE, 1.375, 6)})
    for y, z in ((3, -5), (3, 4), (2, -4), (2, 3), (2, -2), (2, 1)):
        v.put(y, z, 1.375, CRE, 5)
    G = gem_mat("#8a560c", "#eeaa2e", "#ffd45c", "#fff0b4", "#ffffff")
    gem(d, 4.6, 0, 1.7, 1.35, G, name="star")
    K.grip(v, -4, 3, BLK, RED, GOLD, t=0.625, n=6)
    # 깜짝 상자 (빨강 · 크림 반반 · 금 모서리 · 별)
    for y in range(-9, -4):
        for z in range(-2, 2):
            v.put(y, z, 1.875 if y == -5 else 1.75, GOLD if y in (-9, -5) else RED if z < 0 else CRE, 4 if z < 0 else 5)
    for ang in (0.0, 45.0):
        t = 2.0 if ang else 2.12
        d.box(-t, t, -7.5, -5.5, -1.0, 1.0, G, 14, rot=("x", ang, (0.0, -6.5, 0.0)) if ang else None, name="box_star", D=2.4)
    DR, DC = K.flat_mat("#8a0f22", "#c41e34", "#ee3e4c"), K.flat_mat("#d2b06a", "#f2dc9c", "#fff3d0")
    for z, m in ((2.0, DR), (-2.0, DC)):  # 앞뒤 면의 마름모 · 밑면의 별
        d.box(-0.95, 0.95, -7.45, -5.55, z - 0.14, z + 0.14, m, 2, rot=("z", 45.0, (0.0, -6.5, z)), name="box_diamond", static=True)
    d.box(-1.1, 1.1, -9.14, -9.0, -1.1, 1.1, G, 12, name="box_lid", D=2.4)
    d.box(-1.1, 1.1, -9.18, -9.0, -1.1, 1.1, G, 12, rot=("y", 45.0, (0.0, -9.0, 0.0)), name="box_lid", D=2.4)
    # 색종이
    for i, (y, z) in enumerate(((19, 1), (15, -7), (12, 7), (9, -8), (17, 5), (21, -3))):
        v.put(y, z, 0.375, CONF[i % 3], (5 * i) % 12)
    d.fp_scale = 0.72
    return d

# ------------------------------------------------------------ 망치 — 썬더로드 · 다크 나이트


def thunderlord():
    """던브레이커 — 폭풍을 깨고 해를 올리는 망치. 먹구름빛 타격 덩이 둘을 금테가 두르고 번개 금이 갈라진다. 옆면 한가운데의 해 문양, 머리 위로 솟는 새벽 빛살, 자루 끝에는 번개 사슬"""
    d = L.Design("hammer", "hammer_transcend_lv0", "던브레이커")
    v = d.vox
    STORM = grad("storm", 12, "#141a28", "#26304a", "#3f4d6e", "#637598", "#92a6c6", "#c8d6ea", emit=0)
    GOLD = metal("gold", "#50300a", "#8f5c12", "#d09a2a", "#f8d256", "#fff4ba")
    DAWN = grad("dawn", 10, "#a8640f", "#d8942a", "#ffc545", "#ffe48a", "#fff8dc", "#ffffff", emit=12, sheen=2, edge=False)
    BOLT = flow("bolt", "#3f8fe0", "#7cc8ff", "#c2ecff", "#ffffff", "#ffffff", lam=10, noise=0.35)
    WHITE = metal("whiteleather", "#5c6478", "#8f98ac", "#c4ccdc", "#eaeff7", "#ffffff")
    DARK = metal("dark", "#0c101a", "#1a2133", "#2b354e", "#46536f", "#6d7d9c")
    K.haft(v, -15, 9, DARK, GOLD, rings=(-15, -6, 5), wrap=None)
    v.rect(-5, 5, -1, 1, 1.0, WHITE)
    for y in (-3, 0, 3):
        v.rect(y, y + 1, -1, 1, 1.125, GOLD)
    T, TC = 3.5, 4.5
    for y in range(9, 20):
        for z in range(-6, 6):
            v.put(y, z, T, STORM, lv((y - 9) / 10.0, 1, 5))
    for z in (-6, 5):
        v.rect(9, 20, z, z + 1, T + 0.375, GOLD)
    for z0, z1 in ((-14, -6), (6, 14)):
        slab(v, 7, 21, z0, z1, TC, STORM, GOLD, lambda y, u: lv(0.15 + 0.6 * y + 0.25 * u, 2, 9))
    # 번개 금 (옆면 · 타격면 · 윗면을 따라 갈라짐)
    for side in (-1, 1):
        for path in (((14, 7), (16, 8), (13, 10), (17, 12), (15, 13)), ((13, 10), (10, 11), (9, 13))):
            for p, q in zip(path, path[1:]):
                for y, z in K.line_cells(p, q):
                    zz = z if side > 0 else -1 - z
                    face_paint(v, y, zz, BOLT, 1)
        zf = -14 if side < 0 else 13
        for y, x in ((18, -1), (17, -1), (16, 0), (15, 0), (15, 1), (14, 1), (13, 0), (12, 0), (12, -1), (11, -1), (10, 0), (15, -2), (14, -3), (13, 2), (12, 3)):
            i0 = L.OX + int(round((x - 0.0) / L.XS))
            v.m[i0:i0 + 8, L.OY + y, L.OZ + zf] = v._id(BOLT)
            v.a[i0:i0 + 8, L.OY + y, L.OZ + zf] = 1
    # 해 문양
    for i in range(-6, 6):
        for j in range(-6, 6):
            r = math.hypot(i + 0.5, j + 0.5)
            a = math.atan2(j + 0.5, i + 0.5)
            ray = abs(math.sin(4 * a)) < 0.42
            if r < 3.9:
                v.put(14 + i, j, T + 0.625, GOLD)
            elif r < 5.9 and ray:
                v.put(14 + i, j, T + 0.375, DAWN, lv(1 - (r - 3.9) / 2.0, 3, 7))
    gem(d, 14, 0, 3.4, T + 1.0, gem_mat("#8a4e08", "#f79a1a", "#ffc544", "#ffeca0", "#ffffff"), name="sun")
    # 머리 위의 새벽 빛살
    v.rect(20, 22, -4, 4, 2.0, GOLD)
    v.rect(22, 23, -3, 3, 1.75, DAWN, 4)
    K.stamp2(v, 33, [
        "s........",
        "s........",
        "s........",
        "s...t....",
        "s...s....",
        "s..ss...t",
        "s..ss..ts",
        "s.ss..ts.",
        "s.ss.ts..",
        "ssssts...",
        "sssss....",
    ], {"s": (DAWN, 0.875, 6), "t": (DAWN, 0.5, 9)})
    for y in range(23, 34):  # 위로 갈수록 희게
        for z in range(-9, 9):
            if v.has(y, z):
                v.paint(y, z, DAWN, lv((y - 23) / 10.0 + abs(z + 0.5) / 22.0, 3, 9))
    # 자루 끝: 금 구슬 + 번개 사슬
    v.stamp(-16, -2, [".GG.", "GGGG", "GGGG", ".GG."], {"G": (GOLD, 1.5)})
    gem(d, -17.5, 0, 1.4, 1.75, gem_mat("#3f8fe0", "#7cc8ff", "#e2f7ff", "#ffffff"), name="spark")
    K.chain(v, -20, 0, 3, BOLT, BOLT)
    d.fp_scale = 0.58
    return d


def slab(v, y0, y1, z0, z1, T, body, frame, level, cham=1):
    """테를 두른 덩이: 열두 모서리 = frame, 네 (x · y) 모서리는 한 칸 깎음"""
    per = int(round(1 / L.XS))
    i0, i1 = v._slots(T, 0.0, None, None)
    fid = v._id(frame)
    out = -1 if z0 + z1 < 0 else 1
    for y in range(y0, y1):
        g = (y - y0) / max(1, y1 - 1 - y0)
        for z in range(z0, z1):
            u = (z - z0) / max(1, z1 - 1 - z0)
            v.put(y, z, T, body, level(g, u if out > 0 else 1 - u))
        sl = (slice(i0, i1), L.OY + y, slice(L.OZ + z0, L.OZ + z1))
        m = v.m[sl]
        ex = np.zeros(m.shape, bool)
        ex[:per] = True
        ex[-per:] = True
        ez = np.zeros(m.shape, bool)
        ez[:, :1] = True
        ez[:, -1:] = True
        edge = (ex.astype(int) + ez + int(y in (y0, y1 - 1))) >= 2
        m[edge] = fid
        v.a[sl][edge] = 0
        if cham and y in (y0, y1 - 1):  # 위 · 아래 모서리 깎기
            m[:per] = 0
            m[-per:] = 0


def face_paint(v, y, z, mat, aux, depth=0.25):
    """옆면 (±x) 의 겉 한 겹만 다른 재질로 (모양 그대로)"""
    col = v.m[:, L.OY + y, L.OZ + z]
    on = np.nonzero(col)[0]
    if not len(on):
        return
    n = max(1, int(round(depth / L.XS)))
    for a, b in ((on[0], on[0] + n), (on[-1] + 1 - n, on[-1] + 1)):
        col[a:b] = v._id(mat)
        v.a[a:b, L.OY + y, L.OZ + z] = aux


BELL_SKULL = [  # 위에서 아래 (12 칸 폭 — 화난 눈: 안쪽이 낮음)
    "...BBBBBB...",
    "..BBBBBBBB..",
    ".BBBBBBBBBB.",
    "BBBBBBBBBBBB",
    "BKKDBBBBDKKB",
    "BKKKDBBDKKKB",
    "BKEEKDDKEEKB",
    "BDKEKDDKEKDB",
    ".BDDDKKDDDB.",
    "..BBBKKBBB..",
    "..DTDTTDTD..",
    "...TKTTKT...",
    "...T.TT.T...",
]


def darkknight():
    """라스트 벨 — 명계의 종. 옆으로 누운 큰 무쇠 종: 입이 뒤로 벌어져 속의 명계불과 뼈로 된 혀가 보이고 (1인칭에서 가장 가까이 보이는 곳), 옆면에는 눈이 타는 해골.
    앞은 단두대 날 (타격면) 에 낙인 셋, 자루에는 사슬이 감겨 늘어짐.
    그릴 때는 종 입이 -z — 끝에서 판을 z 로 뒤집음 (2026-12-29 게임 화면: 입이 앞을 보면 1인칭에서 종인 줄 몰랐음)"""
    d = L.Design("hammer", "hammer_transcend_lv0", "라스트 벨")
    v = d.vox
    IRON = grad("iron", 14, "#070b13", "#101a2a", "#1c2d46", "#2c4566", "#42648c", "#6a8fb8", "#a4c4e4", emit=2)
    TRIM = metal("trim", "#1f2c42", "#3d5474", "#6583a8", "#9dbcdc", "#dcecfb")
    GHOST = flow("ghost", "#0f3c86", "#1f6fd0", "#4fb0f6", "#9adcff", "#e6f8ff", lam=11, noise=0.2)
    WALL = grad("wall", 6, "#0c1f42", "#174a94", "#2f86d8", "#7cc8fa", emit=8, edge=False)
    EYE = pulse("eye", "#1f6fd0", "#4fb0f6", "#8ad6ff", "#c4eeff", lo=0.6)
    EDGE = grad("edge", 7, "#4c9fe4", "#94d6fc", "#dcf5ff", "#ffffff", emit=13, edge=False)
    STEEL = grad("steel", 10, "#131c2b", "#22324a", "#385272", "#587a9f", "#8aabcc", emit=2, sheen=2)
    BONE = grad("bone", 9, "#46505e", "#717d8c", "#9fabb9", "#c8d1db", "#e8eef4", emit=3, edge=False)
    HOLE = metal("hole", "#020409", "#050a14", "#08101f", "#0d1930", "#142442")
    CH = metal("chain", "#0f1520", "#223048", "#3f5674", "#6a88ae", "#a6c2e0")
    BRAND = gem_mat("#0f3c86", "#2f8ae4", "#86d0fc", "#e6f8ff", "#ffffff")
    K.haft(v, -14, 10, IRON, TRIM, rings=(-14, -6, 5), wrap=None)
    v.rect(-14, 10, -1, 1, 1.0, IRON, 2)
    for y in range(-5, 5):
        v.rect(y, y + 1, -1, 1, 1.0, CH)
        v.put(y, (y % 2) - 1, 1.125, TRIM)
    # 누운 종 (축 = z · 입이 -z): z 마다 반지름
    yc = 14
    prof = {7: 2.6, 6: 4.0, 5: 5.0, 4: 5.6, 3: 6.0, 2: 6.3, 1: 6.5, 0: 6.6, -1: 6.7, -2: 6.8, -3: 6.9, -4: 7.1, -5: 7.3, -6: 7.6, -7: 8.0, -8: 8.5, -9: 9.1, -10: 9.8, -11: 10.5, -12: 11.1, -13: 11.1}
    KX = 0.66

    def half_x(R, dy):
        return max(1.0, float(round(KX * math.sqrt(max(0.0, R * R - dy * dy)))))

    for z, R in prof.items():
        Ri = R - (1.5 if z <= -11 else 1.9)  # 종 속 (입에서 다섯 칸 깊이)
        for i in range(-12, 12):
            dy = i + 0.5
            if abs(dy) >= R:
                continue
            y, x = yc + i, half_x(R, dy)
            if z in (4, -10) or z <= -12:
                v.put(y, z, x + (0.25 if z > -12 else 0.0), TRIM)
            else:
                v.put(y, z, x, IRON, lv(0.52 + 0.40 * dy / R + 0.012 * (-z), 2, 12))
            if z <= -9 and abs(dy) < Ri:
                hi = half_x(Ri, dy)
                if x - hi >= 0.5 and z >= -10:  # 속벽 (깊은 두 칸): 명계불에 물듦
                    w = 2 if z == -10 else 4
                    v.put(y, z, 0, WALL, w, x0=hi, x1=hi + 0.25)
                    v.put(y, z, 0, WALL, w, x0=-hi - 0.25, x1=-hi)
                v.clear(y, z, -hi, hi)
            if z == -8 and abs(dy) < R - 1.4:
                hi = half_x(R - 1.4, dy)
                v.put(y, z, 0, GHOST, 1 if abs(dy) < 3 else 0, x0=-hi, x1=hi)
    # 종의 혀 (뼈 주먹) · 입 밖으로 새는 명계불
    v.rect(13, 15, -13, -8, 0.875, BONE, 4)
    v.stamp(16, -16, [".BBB", "BBBB", "BBBB", ".BBB"], {"B": (BONE, 1.75, 6)})
    for y, z, n in ((6, -14, 2), (7, -14, 1), (21, -14, 2), (20, -14, 1), (10, -14, 1), (18, -14, 1)):
        v.rect(y, y + 1, z - n + 1, z + 1, 0.5, GHOST, 1)
    # 해골 (종 옆면에 돋움 — 종의 벌어지는 결을 따라감)
    for r, line in enumerate(BELL_SKULL):
        for c, ch in enumerate(line):
            if ch == ".":
                continue
            y, z = 20 - r, -8 + c
            hx = round(KX * prof[z] * 2) / 2
            low = min(hx, half_x(prof[z], y + 0.5 - yc)) - 0.5
            m, up, n = {"B": (BONE, 0.875, lv(0.95 - 0.055 * r + 0.10 * (c > 6), 2, 8)), "D": (BONE, 0.5, 2), "T": (BONE, 0.75, 7), "K": (HOLE, 0.125, 0),
                        "E": (EYE, 0.25, 0)}[ch]
            for sg in (-1, 1):
                x0, x1 = (low, hx + up) if sg > 0 else (-hx - up, -low)
                v.put(y, z, 0, m, n, x0=x0, x1=x1)
    # 단두대 날 (작고 곧게)
    blade = L.main_part(L.raster([(21.0, 6.0), (24.5, 11.0), (25.5, 15.4), (14.0, 17.0), (4.4, 15.8), (1.0, 13.0), (6.0, 9.0), (8.0, 6.0)]))
    for y, zs in L.spans(blade).items():
        for z in zs:
            j = zs[-1] - z
            g = y / 26.0
            if j <= 1:
                v.put(y, z, 0.25 + 0.125 * j, EDGE, lv(g, 2, 6) - 2 * j)
            else:
                v.put(y, z, 0.5 if j < 4 else 0.75, STEEL, lv(1.0 - (j - 2) / 8.0, 1, 9))
    # 종 고리 (꼭대기) · 자루 끝 · 사슬
    v.rect(20, 24, -2, 2, 1.25, TRIM)
    v.stamp(27, -3, [".TTTT.", "TT..TT", "TT..TT", "TT..TT"], {"T": (TRIM, 0.75)})
    v.stamp(-15, -2, ["TTTT", "TEET", "TEET", ".TT."], {"T": (TRIM, 1.0), "E": (EYE, 1.0, 0)})
    K.chain(v, -19, 0, 3, CH, GHOST)
    K.chain(v, 3, -12, 3, CH, GHOST)
    v.m, v.a = v.m[:, :, ::-1].copy(), v.a[:, :, ::-1].copy()  # 앞뒤 뒤집기 (z → -z)
    for y in (8.0, 14.0, 20.0):  # 낙인 셋 (단두날에 박힘)
        gem(d, y, -10.5, 1.7, 1.1, BRAND, name="brand")
    d.fp_scale = 0.52
    return d


# ------------------------------------------------------------ 홀 — 세인트 · 워록


def saint():
    """아크엔젤 — 대천사의 홀. 금빛 심장에서 날개 여섯이 위 · 옆 · 아래로 펼쳐지고, 한가운데로 빛의 창이 솟아 누운 빛고리를 꿰뚫는다"""
    d = L.Design("scepter", "scepter_transcend_lv0", "아크엔젤")
    v = d.vox
    FEA = grad("feather", 12, "#a9b1cc", "#ccd3e6", "#eaeef8", "#fbfcff", "#ffffff", emit=10, sheen=2)
    TIP = grad("tip", 6, "#ffd86a", "#ffeeb0", "#ffffff", emit=12, edge=False)
    GOLD = metal("gold", "#5a380a", "#9a6812", "#dba52e", "#fdd65c", "#fff6c4")
    RAY = flow("ray", "#ffc73c", "#ffe07e", "#fff4c8", "#ffffff", "#ffffff", lam=18, noise=0.1)
    HALO = pulse("halo", "#f0b02c", "#ffd75e", "#fff0b0", "#ffffff", lo=0.8)
    WHITE = metal("white", "#7a7f94", "#b2b8ca", "#e2e6f0", "#ffffff", "#ffffff")
    K.haft(v, -11, 22, WHITE, GOLD, rings=(-11, -6, 6, 11, 17), wrap=None)
    for y in (-3, 0, 3):
        v.rect(y, y + 1, -1, 1, 1.125, GOLD)
    v.rect(12, 17, -1, 1, 1.125, RAY, 0)
    K.spike_y(v, -11, 4, lambda g: (TIP, lv(g, 0, 5)), up=False, t=0.875)
    wing = [
        ".............t.",  # 50
        "............tf.",
        "............ff.",
        "...........tff.",
        "...........fff.",
        ".........t.ffe.",
        "........tf.fe..",
        "........ff.fe..",
        ".......tfffe...",
        ".......ffffe...",
        ".....t.fffe....",
        ".....fffffe....",
        "....ffffff....t",
        "....fffffe..ttf",
        "...fffffe.ttfff",
        "...ffffettffff.",
        "..Bfffffffffe..",
        "..BBfffffee.tt.",
        ".BBBBfffeetfff.",
        ".BBBBffffffee..",
        ".BBBBfffee.....",
        ".BBBffffft.....",
        "..BBefffff.....",
        "..B.effffft....",
        ".....eefffff...",
        ".......efffft..",
        ".........eefft.",
        "...........eft.",
        ".............t.",  # 22
    ]
    K.stamp2(v, 45, wing, {"t": (TIP, 0.5, 4), "f": (FEA, 0.875, 7), "e": (FEA, 1.0, 2), "B": (GOLD, 1.375)})
    for r, line in enumerate(wing):  # 깃: 뿌리는 짙고 끝은 희게 · 깃마다 결
        for c, ch in enumerate(line):
            if ch == "f":
                lvl = lv(0.35 + 0.65 * c / 14.0, 3, 10) - (2 if (r + c) % 4 == 0 else 0)
                for z in (c, -1 - c):
                    v.paint(45 - r, z, FEA, lvl)
    # 빛의 창 (한가운데)
    for y in range(23, 53):
        h = 1 if (y < 29 or y > 48) else 2
        for z in range(-h, h):
            inner = z in (-1, 0)
            if y > 50:
                v.put(y, z, 0.375, TIP, 5)
            else:
                v.put(y, z, 1.125 if inner else 0.5, RAY if inner else TIP, 1 if inner else lv((y - 23) / 30.0, 1, 5))
    L.fill(v, [(23.6, 0), (28.5, 4.9), (33.4, 0), (28.5, -4.9)], 1.5, GOLD)
    gem(d, 28.5, 0, 3.8, 2.1, gem_mat("#9a5c0c", "#f7ab26", "#ffd260", "#fff2bc", "#ffffff"), name="heart")
    # 누운 빛고리
    K.ring_xz(v, 43, 7.4, 5.9, HALO, aux=lambda z: (z * 2) % 12)
    d.fp_scale = 0.53
    return d


def warlock():
    """피의 창세록 — 피의 왕관을 쓴 홀. 검은 가시 발톱이 핏빛 수정 심장을 움켜쥐고, 양옆으로 피막 날개가 펼쳐지며, 그 위에 피의 왕관이 떠 있다. 자루에는 핏줄이 거꾸로 흐름"""
    d = L.Design("scepter", "scepter_transcend_lv0", "피의 창세록")
    v = d.vox
    CHAR = metal("char", "#0a0506", "#180c0e", "#2c161a", "#4a282e", "#744850")
    BLOOD = flow("blood", "#4a0010", "#96001e", "#dc0f36", "#ff4a62", "#ffb0a8", lam=16, down=True, noise=0.3)
    CRY = grad("crystal", 14, "#3a000c", "#780018", "#b8062a", "#ec2246", "#ff6478", "#ffb8b4", "#fff2ea", emit=11, sheen=3)
    WING = grad("wing", 10, "#22040a", "#4a0814", "#7e0e22", "#b81a36", "#e8405a", emit=5, sheen=1)
    BONE = metal("finger", "#0a0506", "#1c0d10", "#38191f", "#5e2f38", "#8f5560")
    GOLD = metal("gold", "#4a2606", "#8a5210", "#cf8f28", "#ffc95a", "#fff0b4")
    CROWN = grad("crown", 9, "#7e0018", "#c00a2c", "#f03450", "#ff8c86", "#ffe0d4", emit=13, sheen=1, edge=False)
    K.haft(v, -11, 23, CHAR, GOLD, rings=(-11, -6, 6, 12, 18), wrap=None)
    for y in range(-5, 23):  # 핏줄 (자루를 감아 내려감)
        z = (y // 2) % 4
        if y not in (-6, 6, 12, 18):
            v.put(y, (-1, -1, 0, 0)[z], 1.125, BLOOD, 0)
    K.spike_y(v, -11, 5, lambda g: (CRY, lv(g, 4, 12)), up=False, t=0.875)
    # 피막 날개
    tips = [((25, 2), (42, 13)), ((25, 2), (34, 16)), ((24, 2), (26, 15)), ((23, 2), (19, 11))]
    mem = set()
    fan = [(25.5, 1.5), (30.0, 5.0), (43.0, 13.5), (37.5, 13.4), (35.0, 16.8), (30.4, 13.6), (27.0, 15.8), (23.4, 11.6), (19.0, 11.6), (21.0, 6.0), (22.0, 1.5)]
    for y, z in L.main_part(L.raster(fan)):
        mem.add((y, z))
    dist = K.edge_dist(mem)
    for (y, z), k in dist.items():
        r = math.hypot(y - 25, z) / 20.0
        for zz in (z, -1 - z):
            v.put(y, zz, 0.25, WING, lv(0.25 + 0.75 * r, 1, 8) + (1 if k == 0 else 0))
    for p, q in tips:
        cells = K.line_cells(p, q)
        for i, (y, z) in enumerate(cells):
            g = i / max(1, len(cells) - 1)
            for zz in (z, -1 - z):
                if g > 0.93:
                    v.put(y, zz, 0.5, CROWN, 7)
                else:
                    v.put(y, zz, 0.875 - 0.375 * g, BONE)
    # 심장 수정 (결정 면)
    for y in range(24, 43):
        g = (y - 24) / 18.0
        h = min(5.6, 1.4 + (y - 24) * 0.72) if y < 34 else max(0.6, 5.6 - (y - 34) * 0.66)
        n = max(1, int(round(h)))
        for z in range(-n, n):
            u = abs(z + 0.5) / max(1.0, h)
            face = 2 if z < 0 else -1
            ridge = 2 if z in (-1, 0) and 26 < y < 40 else 0
            v.put(y, z, max(0.5, 2.75 * (1 - 0.75 * u) * min(1.0, h / 4.0)), CRY, max(0, min(13, lv(0.25 + 0.55 * g + 0.2 * (1 - u), 2, 9) + face + ridge)))
    # 검은 가시 발톱 (둘은 옆 · 둘은 앞뒤)
    for sg in (1, -1):
        for y, z, t in ((22, 2, 1.25), (23, 3, 1.25), (24, 4, 1.25), (25, 5, 1.125), (26, 6, 1.125), (27, 6, 1.0), (28, 7, 1.0), (29, 7, 1.0), (30, 7, 0.875), (31, 7, 0.875), (32, 7, 0.75), (33, 6, 0.625)):
            zz = z if sg > 0 else -1 - z
            v.put(y, zz, t, CHAR)
            if y < 30:
                v.put(y, zz - sg, t, CHAR)
        v.put(34, 6 if sg > 0 else -7, 0.5, CROWN, 6)
        v.put(30, 8 if sg > 0 else -9, 0.5, CROWN, 5)
    for y, a, b in ((22, 1.0, 2.0), (23, 1.5, 2.75), (24, 2.25, 3.5), (25, 2.75, 4.0), (26, 3.0, 4.25), (27, 3.25, 4.25), (28, 3.25, 4.25), (29, 3.25, 4.0), (30, 3.0, 3.75)):
        for sg in (1, -1):
            v.rect(y, y + 1, -1, 1, 0, CHAR, x0=a if sg > 0 else -b, x1=b if sg > 0 else -a)
    v.rect(20, 23, -2, 2, 1.5, GOLD)
    # 떠 있는 피의 왕관 (둥근 테 + 뾰족 여덟)
    K.ring_xz(v, 45, 5.6, 4.3, GOLD, h=2)
    for a in range(8):
        ang = a * math.pi / 4
        cx, cz = math.cos(ang) * 4.95, math.sin(ang) * 4.95
        z = int(math.floor(cz)) if abs(cz) > 0.2 else -1
        n = 5 if a % 2 == 0 else 3
        zs = (-1, 0) if abs(cz) < 0.2 else (z,)
        for q in range(n):
            for zz in zs:
                v.put(47 + q, zz, 0, CROWN, lv((q + 1) / n, 2, 8), x0=cx - (0.5 if q < n - 1 else 0.25), x1=cx + (0.5 if q < n - 1 else 0.25))
    for x, z in ((0.0, 5.3), (0.0, -5.3)):
        gem(d, 46, z, 1.2, 0.75, gem_mat("#6a0016", "#d81e3c", "#ff6272", "#ffd0c8", "#ffffff"), x=x, name="crown_gem")
    d.fp_scale = 0.52
    return d


SKINS = {
    "swordmaster": swordmaster,
    "bloodknight": bloodknight,
    "giantslayer": giantslayer,
    "frostraider": frostraider,
    "arcmage": arcmage,
    "necromancer": necromancer,
    "arsenalking": arsenalking,
    "bladeranger": bladeranger,
    "trickster": trickster,
    "pierrot": pierrot,
    "thunderlord": thunderlord,
    "darkknight": darkknight,
    "saint": saint,
    "warlock": warlock,
    "elementalist": weapon_tomes.skin_elementalist,  # 2027-01-02 정령술사 줄 (마법책 — 그림은 tools/weapon_tomes.py)
    "spiritbrawler": weapon_tomes.skin_spiritbrawler,
}


# ------------------------------------------------------------ 만들기


def name_of(job, design):
    return "%s_skin_%s" % ({"wand": "staff"}.get(design.wtype, design.wtype), job)


def build(job):
    d = SKINS[job]()
    model, img, mcmeta, stats = L.build(d)
    name = name_of(job, d)
    model["credit"] = "MMO RPG — 2차 직업 무기 스킨 %s (tools/weapon_job_skins.py 가 만듦, 손으로 고치지 않음)" % d.title
    model["textures"] = {"0": "rpg:item/model/" + name, "particle": "rpg:item/model/" + name}
    return d, name, model, img, mcmeta, stats


def icon(model, frame, design):
    """32×32 아이콘: 옆모습 (끝이 왼쪽 위 — 다른 무기 아이콘과 같은 방향). 색은 그 디자인의 그림에서 뽑은 색으로 또렷이"""
    keep = L.ICON_COLORS
    h, w = frame.shape[:2]
    flat = Image.fromarray(np.where(frame[..., 3:] > 40, frame, 0).astype(np.uint8)[..., :3], "RGB")
    pal = flat.quantize(colors=28, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE)
    cols = np.array(pal.getpalette()[:28 * 3], float).reshape(-1, 3)
    L.ICON_COLORS = np.unique(cols, axis=0)
    try:
        return L.icon(model, frame, design)
    finally:
        L.ICON_COLORS = keep


def unmark(img):
    """내 화면 표시 (SelfRig · tools/self_mark_guard.py) 와 우연히 같은 색이 없게 (팔레트의 그 색의 파랑을 하나 내림)"""
    import self_mark_guard
    if img.mode == "P":
        pal = np.array(img.getpalette("RGBA"), np.uint8).reshape(-1, 4)
        bad = self_mark_guard.marked(pal[None])[0]
        if bad.any():
            pal[bad, 2] -= 1
            img.putpalette(pal.reshape(-1).tolist(), "RGBA")
        return img
    a = np.asarray(img.convert("RGBA")).copy()
    bad = self_mark_guard.marked(a)
    a[bad, 2] -= 1
    return Image.fromarray(a, "RGBA")


def designs():
    """디자인 이름 → 직업 id (cosmetic_art.py · weapon_blades.py 가 같이 씀)"""
    return {name_of(j, SKINS[j]()): j for j in SKINS}


def icon_of(job):
    """꾸미기 창 아이콘 (32 × 32)"""
    if SKINS[job]().wtype == "tome":
        return unmark(weapon_tomes.icon_of(SKINS[job]))
    d, _, model, img, _, _ = build(job)
    return unmark(icon(model, L.frames_of(model, img)[0], d))


def write(assets):
    """손에 든 모델 · 움직이는 그림 (rpg:item/model/<디자인>). 아이콘 · 아이템 정의는 tools/cosmetic_art.py"""
    out = []
    for job in SKINS:
        _, name, model, img, mcmeta, stats = build(job)
        tex = os.path.join(assets, "textures", "item", "model", name + ".png")
        mod = os.path.join(assets, "models", "item", "model", name + ".json")
        for f in (tex, mod):
            os.makedirs(os.path.dirname(f), exist_ok=True)
        unmark(img).save(tex, optimize=True)
        with open(tex + ".mcmeta", "w", encoding="utf-8") as fh:
            json.dump(mcmeta, fh, ensure_ascii=False, indent=2)
            fh.write("\n")
        with open(mod, "w", encoding="utf-8") as fh:
            json.dump(model, fh, ensure_ascii=False, separators=(",", ":"))
            fh.write("\n")
        out += [tex, tex + ".mcmeta", mod]
        print("%-26s 상자 %3d · 면 %4d · 그림 %s" % (name, stats["parts"], stats["faces"], stats["atlas"]))
    return out


def preview(path, jobs, scale):
    tiles = []
    for job in jobs:
        d, name, model, img, _, stats = build(job)
        fr = L.frames_of(model, img)
        side = L.render(model, fr[0], 90, 0, scale, shade=True)
        angle = L.render(model, fr[3], 52, 16, scale)
        back = L.render(model, fr[6], 125, 10, scale)
        nightv = L.render(model, fr[6], 90, 0, scale * 0.6, bg=(12, 13, 22))
        ic = icon(model, fr[0], d).resize((ICON * 5, ICON * 5), Image.NEAREST)
        w = side.width + angle.width + back.width + nightv.width + ic.width + 48
        h = max(side.height, angle.height, back.height, nightv.height, ic.height) + 12
        tile = Image.new("RGB", (w, h), (150, 190, 255))
        x = 6
        for im in (side, angle, back, nightv):
            tile.paste(im, (x, 6))
            x += im.width + 8
        bgc = Image.new("RGBA", ic.size, (74, 76, 86, 255))
        bgc.alpha_composite(ic)
        tile.paste(bgc.convert("RGB"), (x, 6))
        tiles.append(tile)
        print(job, stats)
    sheet = Image.new("RGB", (max(t.width for t in tiles), sum(t.height for t in tiles) + 6 * (len(tiles) - 1)), (20, 20, 26))
    y = 0
    for t in tiles:
        sheet.paste(t, (0, y))
        y += t.height + 6
    sheet.save(path)
    print("preview", path, sheet.size)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--preview")
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--scale", type=float, default=9.0)
    ap.add_argument("jobs", nargs="*")
    args = ap.parse_args()
    if args.preview:
        preview(args.preview, args.jobs or list(SKINS), args.scale)
        return
    if args.check:
        import weapon_concept_art
        tmp = tempfile.mkdtemp(prefix="wjob")
        try:
            bad = [os.path.relpath(f, tmp) for f in write(tmp) if not os.path.exists(os.path.join(ASSETS, os.path.relpath(f, tmp)))
                   or not weapon_concept_art.same_file(os.path.join(ASSETS, os.path.relpath(f, tmp)), f)]
        finally:
            shutil.rmtree(tmp, ignore_errors=True)
        print("다름 %d: %s" % (len(bad), ", ".join(bad[:8])) if bad else "같음")
        sys.exit(1 if bad else 0)
    write(ASSETS)


if __name__ == "__main__":
    main()
