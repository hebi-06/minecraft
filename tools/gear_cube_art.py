#!/usr/bin/env python3
"""2026-12-11 장비 큐브 (rpg:gear_cube_<섬> — 사용자 "갑옷은 몬스터를 잡으면 낮은 확률로 장비 큐브가 나오고 그 큐브를 까면 장비가 나오는 뽑기형식").

섬마다 큐브 하나 (rules_more.json ARMOR_GEAR.islands 가운데 drops 가 꺼지지 않은 섬 — core ArmorGear.cubeIslands): 같은 3D 모델 (상자 + 금 모서리 여덟 +
빛나는 띠 + 위의 보석) 에 섬 색 그림. 가방에서는 비스듬히 본 상자 (블록처럼), 열기 연출 (gear.GearCubes — Vfx 소품) 에서는 같은 모델이 떠서 돎.
그림은 자리표 (디자인은 사용자가) — 같은 이름의 png 를 덮어쓰면 바뀜.

2026-12-23 등급 큐브 (rpg:gear_cube_<섬>_<등급> — 사용자 "일반 박스, 희귀 박스, 등등 초월 박스 이런식으로 나눠서 해당하는 등급의 박스를 열면 그 등급에 맞게"):
몸은 섬 그림 그대로, 모서리 쇠 · 띠 · 보석은 등급 그림 (textures/item/gear_cube/grade_<등급>.png — 일반 은빛 쇠 · 희귀 푸른 강철 · 고귀 보랏빛 · 영웅 주황 금 ·
초월 진홍). 등급이 오를수록 꾸밈이 늘어남: 고귀부터 십자 띠 (선물 상자처럼 몸을 감쌈), 영웅부터 띠가 만나는 네 옆면 가운데 보석 · 큰 윗 보석, 초월은 위에
솟은 결정 넷 (왕관) · 긴 윗 결정.

  python3 tools/gear_cube_art.py                       # 씀 (assets/rpg/models/item/gear_cube_<섬>.json · textures/item/gear_cube/<섬>.png · items/gear_cube_<섬>.json)
  python3 tools/gear_cube_art.py --check               # 쓸 것이 없는지 (다르면 1)
  python3 tools/gear_cube_art.py --preview out.png     # 가방에서 보이는 모습 (섬 차례 — 3배)
"""
import argparse
import io
import json
import os
import sys

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg")
RULES = os.path.join(ROOT, "core", "src", "main", "resources", "mmorpg", "rules_more.json")
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import java_model_view as jv  # noqa: E402

T = 64  # 그림 한 장 (UV 1 = 4 픽셀)

# 섬마다 몸 색 · 빛 색 (띠 · 보석 · 문양)
LOOK = {
    "midgard": ("#7A5A3C", "#8BE06A"),     # 마을 섬 — 나무 · 가죽, 풀빛
    "harvest": ("#A8873A", "#FFE27A"),     # 농장 섬 — 밀빛
    "sands": ("#B9743A", "#FFB347"),       # 사막 섬 — 사암, 태양
    "tides": ("#1F6E7A", "#5CEBE0"),       # 바다 섬 — 청록
    "thunder": ("#4A3F8F", "#FFE65C"),     # 번개 나라 섬 — 남보라, 번개
    "frost": ("#4C6C94", "#AEE9FF"),       # 북쪽 섬 — 강철빛, 얼음
    "snowcrown": ("#B4C2D6", "#6FC2FF"),   # 눈꽃성 섬 — 은백, 하늘
    "shieldwall": ("#8C2F2A", "#FF8A4C"),  # 불 나라 섬 — 진홍, 불꽃
    "muspel": ("#2E2528", "#FF5A1F"),      # 무스펠 섬 — 현무암, 용암
    "cape": ("#4B3F66", "#C58CFF"),        # 균열 곶 — 보랏빛 돌
    "rift": ("#231A33", "#A76BFF"),        # 공허 섬 — 검보라, 공허
    "sage": ("#77736A", "#FFC94A"),        # 바위 나라 섬 — 화강암, 호박
}
GOLD = ("#5E3F0E", "#9A6A16", "#D9A62A", "#F4D36A", "#FFF2B8")

# 2026-12-23 등급마다 쇠 다섯 단 (어두운 것부터) · 빛 색 (띠 · 보석 · 결정)
GRADES = ("common", "rare", "noble", "hero", "transcend")
GRADE_LOOK = {
    "common": (("#3A3D44", "#6A6F7A", "#A9AFBA", "#D8DCE3", "#F6F8FB"), "#E6ECF4"),
    "rare": (("#0E2148", "#1E3F86", "#3A6CCB", "#78A6F2", "#C8DEFF"), "#4F9BFF"),
    "noble": (("#260E42", "#4A2282", "#7A44C4", "#AE84EA", "#E4D0FF"), "#BE72FF"),
    "hero": (("#4A2606", "#8A4A0E", "#D4801E", "#F6B64A", "#FFE9AC"), "#FFAA30"),
    "transcend": (("#3C0508", "#7A1016", "#C42230", "#F2585E", "#FFD4CC"), "#FF3C44"),
}
G = 64  # 등급 그림 한 장


def C(h):
    h = h.lstrip("#")
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], float)


def ramp(base):
    """몸 색 → 어두운 것부터 다섯 단 (어두울수록 조금 푸르게 · 밝을수록 조금 따뜻하게)"""
    b = C(base)
    cool = np.array([0.86, 0.9, 1.06])
    warm = np.array([1.05, 1.02, 0.94])
    return [np.clip(b * 0.42 * cool, 0, 255), np.clip(b * 0.66 * cool, 0, 255), b, np.clip(b * 1.22 * warm + 6, 0, 255), np.clip(b * 1.48 * warm + 16, 0, 255)]


def put(img, x, y, col, a=255):
    if 0 <= x < img.shape[1] and 0 <= y < img.shape[0]:
        img[y, x, :3] = np.clip(col, 0, 255)
        img[y, x, 3] = a


def rect(img, x0, y0, x1, y1, col):
    """(x0, y0) ~ (x1, y1) 포함"""
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            put(img, x, y, col)


def frame_face(img, ox, oy, r, rng, lit=1.0):
    """24 × 24 면: 바깥 테 (어두운 쇠) · 안쪽 판 (움푹 — 위 · 왼쪽 그림자, 아래 · 오른쪽 빛) · 얼룩"""
    n = 24
    for y in range(n):
        for x in range(n):
            edge = min(x, y, n - 1 - x, n - 1 - y)
            if edge == 0:
                c = r[0]
            elif edge == 1:
                c = r[1] if (x + y) % 7 else r[2]
            elif edge == 2:
                c = r[3] if (y == 2 or x == 2) else r[1]  # 테 안쪽 모서리 — 위 · 왼쪽이 밝음
            elif edge == 3:
                c = r[0] if (y == 3 or x == 3) else r[3]  # 움푹 들어간 판의 그림자 · 빛
            else:
                t = y / (n - 1)
                c = r[2] * (1.08 - 0.2 * t)
                if rng.random() < 0.12:
                    c = c * (0.9 if rng.random() < 0.5 else 1.08)
            put(img, ox + x, oy + y, np.asarray(c) * lit)


def diamond(img, cx, cy, rad, glow, core):
    """마름모 보석 (빛 색 — 가운데 흰 심지 · 금 테)"""
    g = C(glow)
    for y in range(-rad - 1, rad + 2):
        for x in range(-rad - 1, rad + 2):
            d = abs(x) + abs(y)
            if d == rad + 1:
                put(img, cx + x, cy + y, C(GOLD[1]) if (x + y) % 2 else C(GOLD[2]))
            elif d <= rad:
                k = 1 - d / (rad + 1)
                c = g * (0.62 + 0.5 * k)
                if x <= 0 and y <= 0 and d <= rad - 1:
                    c = c * 0.6 + core * 0.4  # 왼쪽 위 빛
                if d <= 1:
                    c = c * 0.35 + core * 0.65
                put(img, cx + x, cy + y, c)


def paint(island):
    body, glow = LOOK[island]
    r = ramp(body)
    g = C(glow)
    white = np.array([255.0, 255.0, 255.0])
    rng = np.random.default_rng(abs(hash(("gear_cube", island))) % (2 ** 32) if False else sum(ord(ch) for ch in island) * 7919)
    img = np.zeros((T, T, 4), np.uint8)
    # ---- 옆면 (0, 0) 24 × 24: 판 · 가운데 솔기 (띠가 덮음) · 마름모 보석 걸쇠 · 아래 금 못 셋
    frame_face(img, 0, 0, r, rng)
    rect(img, 4, 11, 19, 12, r[0])
    for x in (7, 16):
        put(img, x, 17, C(GOLD[3]))
        put(img, x + 1, 17, C(GOLD[2]))
        put(img, x, 18, C(GOLD[2]))
        put(img, x + 1, 18, C(GOLD[0]))
    for x in (6, 17):  # 위쪽 문양 — 짧은 빛 금 둘
        rect(img, x, 6, x, 8, g * 0.85)
        put(img, x, 5, g * 0.55)
    diamond(img, 11, 11, 4, glow, white)
    diamond(img, 12, 12, 4, glow, white)
    # ---- 윗면 (24, 0) 24 × 24: 판 · 대각선 홈 · 가운데 보석 자리 (금 고리)
    frame_face(img, 24, 0, r, rng, 1.08)
    for i in range(5, 19):
        put(img, 24 + i, i, r[1])
        put(img, 24 + 23 - i, i, r[1])
    for y in range(-4, 5):
        for x in range(-4, 5):
            d = max(abs(x), abs(y))
            if d == 4:
                put(img, 24 + 11 + (x > 0) + x, 11 + (y > 0) + y, C(GOLD[2]) if (x + y) % 2 == 0 else C(GOLD[3]))
            elif d < 4:
                put(img, 24 + 11 + (x > 0) + x, 11 + (y > 0) + y, r[0])
    # ---- 밑면 (0, 24) 24 × 24: 어두운 판
    frame_face(img, 0, 24, r, rng, 0.72)
    # ---- 금 모서리 (24, 24) 8 × 8
    for y in range(8):
        for x in range(8):
            edge = min(x, y, 7 - x, 7 - y)
            if edge == 0:
                c = C(GOLD[0]) if (x == 7 or y == 7) else C(GOLD[3])
            elif x + y < 6:
                c = C(GOLD[3]) if edge > 1 else C(GOLD[4])
            else:
                c = C(GOLD[2]) if x + y < 10 else C(GOLD[1])
            put(img, 24 + x, 24 + y, c)
    rect(img, 27, 27, 28, 28, C(GOLD[1]))
    put(img, 27, 27, C(GOLD[4]))
    # ---- 빛나는 띠 (32, 24) 26 × 4 · 띠의 위아래 (32, 30) 4 × 4
    for x in range(26):
        k = 0.82 + 0.18 * np.sin(x * 0.9)
        put(img, 32 + x, 24, g * 0.8 * k)
        put(img, 32 + x, 25, g * 0.45 + white * 0.55)
        put(img, 32 + x, 26, g * 0.3 + white * 0.7)
        put(img, 32 + x, 27, g * 0.75 * k)
    rect(img, 32, 30, 35, 33, g * 0.9)
    # ---- 위의 보석 (40, 32) 8 × 8
    for y in range(8):
        for x in range(8):
            edge = min(x, y, 7 - x, 7 - y)
            c = g * (0.7 + 0.12 * edge)
            if x + y < 6:
                c = c * 0.55 + white * 0.45
            if edge == 0 and (x == 7 or y == 7):
                c = g * 0.5
            put(img, 40 + x, 32 + y, c)
    put(img, 42, 34, white)
    put(img, 43, 34, white)
    put(img, 42, 35, white)
    return img


def paint_plain(island):
    """2026-12-23 등급 큐브의 몸 그림 (섬 색 판 — 섬 빛 무늬 · 금 걸쇠 · 금 고리 없이, 빛은 등급 그림이 냄): 옆면 (0, 0) · 윗면 (24, 0) · 밑면 (0, 24)"""
    body, _ = LOOK[island]
    r = ramp(body)
    rng = np.random.default_rng(sum(ord(ch) for ch in island) * 7919 + 1)
    img = np.zeros((T, T, 4), np.uint8)
    frame_face(img, 0, 0, r, rng)
    rect(img, 4, 11, 19, 12, r[0])
    for x in (7, 16):  # 아래 못 둘 (몸 쇠빛)
        put(img, x, 17, r[4])
        put(img, x + 1, 17, r[3])
        put(img, x, 18, r[3])
        put(img, x + 1, 18, r[0])
    frame_face(img, 24, 0, r, rng, 1.08)
    for i in range(5, 19):
        put(img, 24 + i, i, r[1])
        put(img, 24 + 23 - i, i, r[1])
    for y in range(-4, 5):
        for x in range(-4, 5):
            d = max(abs(x), abs(y))
            if d <= 4:
                put(img, 24 + 11 + (x > 0) + x, 11 + (y > 0) + y, r[1] if d == 4 else r[0])
    frame_face(img, 0, 24, r, rng, 0.72)
    return img


def uv(x0, y0, x1, y1, inset=0.08):
    """픽셀 사각형 (x1 · y1 은 끝 다음) → UV (0 ~ 16) — 이웃 칸이 번지지 않게 조금 안쪽"""
    k = 16.0 / T
    return [round(x0 * k + inset, 4), round(y0 * k + inset, 4), round(x1 * k - inset, 4), round(y1 * k - inset, 4)]


def elements():
    side, top, bottom = uv(0, 0, 24, 24), uv(24, 0, 48, 24), uv(0, 24, 24, 48)
    metal, band, band_cap, gem = uv(24, 24, 32, 32), uv(32, 24, 58, 28), uv(32, 30, 36, 34), uv(40, 32, 48, 40)

    def faces(s, u=None, d=None):
        out = {n: {"uv": s, "texture": "#0"} for n in ("north", "south", "east", "west")}
        out["up"] = {"uv": u or s, "texture": "#0"}
        out["down"] = {"uv": d or s, "texture": "#0"}
        return out

    els = [{"name": "body", "from": [2, 2, 2], "to": [14, 14, 14], "faces": faces(side, top, bottom)}]
    for ix, x in enumerate((1.4, 11.6)):
        for iy, y in enumerate((1.4, 11.6)):
            for iz, z in enumerate((1.4, 11.6)):
                els.append({"name": "corner_%d%d%d" % (ix, iy, iz), "from": [x, y, z], "to": [x + 3, y + 3, z + 3], "faces": faces(metal)})
    els.append({"name": "band", "from": [1.7, 7.45, 1.7], "to": [14.3, 8.55, 14.3], "light_emission": 15, "faces": faces(band, band_cap, band_cap)})
    els.append({"name": "gem", "from": [6.6, 13.6, 6.6], "to": [9.4, 15.4, 9.4], "light_emission": 15,
                "rotation": {"angle": 45, "axis": "y", "origin": [8, 14.5, 8]}, "faces": faces(gem)})
    return els


def grade_paint(grade):
    """등급 그림 (64 × 64): (0, 0) 모서리 쇠 8 × 8 · (0, 8) 빛나는 띠 26 × 4 · (28, 8) 띠 위아래 4 × 4 · (32, 0) 보석 8 × 8 · (40, 0) 십자 띠 4 × 24 ·
    (48, 0) 결정 4 × 12 · (52, 0) 옆 보석 4 × 4"""
    metal, glow = GRADE_LOOK[grade]
    m = [C(h) for h in metal]
    g = C(glow)
    white = np.array([255.0, 255.0, 255.0])
    img = np.zeros((G, G, 4), np.uint8)
    # 모서리 쇠 (금 모서리와 같은 결 — 등급 쇠)
    for y in range(8):
        for x in range(8):
            edge = min(x, y, 7 - x, 7 - y)
            if edge == 0:
                c = m[0] if (x == 7 or y == 7) else m[3]
            elif x + y < 6:
                c = m[3] if edge > 1 else m[4]
            else:
                c = m[2] if x + y < 10 else m[1]
            put(img, x, y, c)
    rect(img, 3, 3, 4, 4, m[1])
    put(img, 3, 3, m[4])
    # 빛나는 띠 (가운데가 흰 심지)
    for x in range(26):
        k = 0.82 + 0.18 * np.sin(x * 0.9)
        put(img, x, 8, g * 0.8 * k)
        put(img, x, 9, g * 0.45 + white * 0.55)
        put(img, x, 10, g * 0.3 + white * 0.7)
        put(img, x, 11, g * 0.75 * k)
    rect(img, 28, 8, 31, 11, g * 0.9)
    # 보석 (왼쪽 위 빛 · 흰 반짝임)
    for y in range(8):
        for x in range(8):
            edge = min(x, y, 7 - x, 7 - y)
            c = g * (0.7 + 0.12 * edge)
            if x + y < 6:
                c = c * 0.55 + white * 0.45
            if edge == 0 and (x == 7 or y == 7):
                c = g * 0.5
            put(img, 32 + x, y, c)
    put(img, 34, 2, white)
    put(img, 35, 2, white)
    put(img, 34, 3, white)
    # 십자 띠 (쇠 테 · 가운데 빛 줄 · 못)
    for y in range(24):
        put(img, 40, y, m[1])
        put(img, 41, y, m[3] if y % 6 else m[4])
        put(img, 42, y, g * 0.55 + m[2] * 0.45 if y % 6 else m[4])
        put(img, 43, y, m[0])
    # 결정 (아래 짙음 → 위 흰빛)
    for y in range(12):
        t = 1 - y / 11
        for x in range(4):
            c = g * (0.55 + 0.35 * t) + white * (0.45 * (1 - t) ** 2)
            if x == 0:
                c = c * 0.7 + white * 0.3
            if x == 3:
                c = c * 0.75
            put(img, 48 + x, y, c)
    # 옆 보석 (작은 마름모 빛)
    for y in range(4):
        for x in range(4):
            c = g * 0.85 if (x in (1, 2) or y in (1, 2)) else m[2]
            if x == 1 and y == 1:
                c = white
            put(img, 52 + x, y, c)
    return img


def guv(x0, y0, x1, y1, inset=0.08):
    """등급 그림의 픽셀 사각형 → UV"""
    k = 16.0 / G
    return [round(x0 * k + inset, 4), round(y0 * k + inset, 4), round(x1 * k - inset, 4), round(y1 * k - inset, 4)]


def graded_elements(grade):
    """등급 큐브: 몸 (#0 섬 그림) · 모서리 쇠 여덟 · 띠 · 보석 (#1 등급 그림) + 등급마다 꾸밈"""
    gi = GRADES.index(grade)
    side, top, bottom = uv(0, 0, 24, 24), uv(24, 0, 48, 24), uv(0, 24, 24, 48)
    metal, band, cap, gem = guv(0, 0, 8, 8), guv(0, 8, 26, 12), guv(28, 8, 32, 12), guv(32, 0, 40, 8)
    strap, crys, stud = guv(40, 0, 44, 24), guv(48, 0, 52, 12), guv(52, 0, 56, 4)

    def faces(s, u=None, d=None, tex="#1", only=None):
        out = {n: {"uv": s, "texture": tex} for n in ("north", "south", "east", "west")}
        out["up"] = {"uv": u or s, "texture": tex}
        out["down"] = {"uv": d or s, "texture": tex}
        if only:
            out = {k: v for k, v in out.items() if k in only}
        return out

    els = [{"name": "body", "from": [2, 2, 2], "to": [14, 14, 14], "faces": faces(side, top, bottom, tex="#0")}]
    for ix, x in enumerate((1.4, 11.6)):
        for iy, y in enumerate((1.4, 11.6)):
            for iz, z in enumerate((1.4, 11.6)):
                els.append({"name": "corner_%d%d%d" % (ix, iy, iz), "from": [x, y, z], "to": [x + 3, y + 3, z + 3], "faces": faces(metal)})
    els.append({"name": "band", "from": [1.7, 7.45, 1.7], "to": [14.3, 8.55, 14.3], "light_emission": 15, "faces": faces(band, cap, cap)})
    if gi >= 2:  # 고귀부터: 십자 띠 (몸을 위아래로 감쌈 — 선물 상자처럼)
        rot_up = {"uv": strap, "texture": "#1", "rotation": 90}
        els.append({"name": "strap_x", "from": [7.25, 1.75, 1.75], "to": [8.75, 14.25, 14.25],
                    "faces": {"north": {"uv": strap, "texture": "#1"}, "south": {"uv": strap, "texture": "#1"}, "up": {"uv": strap, "texture": "#1"},
                              "down": {"uv": strap, "texture": "#1"}}})
        els.append({"name": "strap_z", "from": [1.75, 1.75, 7.25], "to": [14.25, 14.25, 8.75],
                    "faces": {"east": {"uv": strap, "texture": "#1"}, "west": {"uv": strap, "texture": "#1"}, "up": dict(rot_up), "down": dict(rot_up)}})
    if gi >= 3:  # 영웅부터: 띠가 만나는 네 옆면 가운데 보석
        for name, f, t in (("stud_n", [7, 7, 1.2], [9, 9, 1.8]), ("stud_s", [7, 7, 14.2], [9, 9, 14.8]),
                           ("stud_w", [1.2, 7, 7], [1.8, 9, 9]), ("stud_e", [14.2, 7, 7], [14.8, 9, 9])):
            els.append({"name": name, "from": f, "to": t, "light_emission": 15, "faces": faces(stud)})
    if gi >= 4:  # 초월: 위에 솟은 결정 넷 (띠 끝 — 바깥으로 22.5° 기울어진 왕관) · 긴 윗 결정
        for name, f, t, axis, ang, org in (
                ("crown_n", [7.3, 13.4, 2.4], [8.7, 17.6, 3.8], "x", -22.5, [8, 13.4, 3.1]),
                ("crown_s", [7.3, 13.4, 12.2], [8.7, 17.6, 13.6], "x", 22.5, [8, 13.4, 12.9]),
                ("crown_w", [2.4, 13.4, 7.3], [3.8, 17.6, 8.7], "z", 22.5, [3.1, 13.4, 8]),
                ("crown_e", [12.2, 13.4, 7.3], [13.6, 17.6, 8.7], "z", -22.5, [12.9, 13.4, 8])):
            els.append({"name": name, "from": f, "to": t, "light_emission": 15, "rotation": {"angle": ang, "axis": axis, "origin": org},
                        "faces": faces(crys, cap, cap)})
        els.append({"name": "gem", "from": [6.9, 13.4, 6.9], "to": [9.1, 18.4, 9.1], "light_emission": 15,
                    "rotation": {"angle": 45, "axis": "y", "origin": [8, 15.9, 8]}, "faces": faces(crys, cap, cap)})
    else:
        r = 1.4 if gi < 3 else 1.9
        els.append({"name": "gem", "from": [8 - r, 13.6, 8 - r], "to": [8 + r, 13.6 + 2 * r * 0.65, 8 + r], "light_emission": 15,
                    "rotation": {"angle": 45, "axis": "y", "origin": [8, 14.5, 8]}, "faces": faces(gem)})
    return els


DISPLAY = {
    "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.3, 0.3, 0.3]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
    "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
}


def islands():
    rules = json.load(open(RULES, encoding="utf-8"))
    out = []
    for k, v in rules["ARMOR_GEAR"]["islands"].items():
        if v.get("drops", True):
            out.append((k, v["name"]))
    return out


def graded_files(out):
    """2026-12-23 등급 큐브: 등급 그림 다섯 · 섬 × 등급 모델 · 아이템 정의"""
    for g in GRADES:
        buf = io.BytesIO()
        Image.fromarray(grade_paint(g), "RGBA").save(buf, "PNG", optimize=True)
        out[os.path.join(RES, "textures", "item", "gear_cube", "grade_" + g + ".png")] = buf.getvalue()
    for key, name in islands():
        buf = io.BytesIO()
        Image.fromarray(paint_plain(key), "RGBA").save(buf, "PNG", optimize=True)
        out[os.path.join(RES, "textures", "item", "gear_cube", key + "_plain.png")] = buf.getvalue()
        for g in GRADES:
            tex = "rpg:item/gear_cube/" + key + "_plain"
            model = {"credit": "tools/gear_cube_art.py — " + name + " " + g + " 장비 큐브 (자리표)",
                     "textures": {"0": tex, "1": "rpg:item/gear_cube/grade_" + g, "particle": tex}, "elements": graded_elements(g), "display": DISPLAY}
            out[os.path.join(RES, "models", "item", "gear_cube_" + key + "_" + g + ".json")] = (json.dumps(model, ensure_ascii=False, indent=1) + "\n").encode()
            out[os.path.join(RES, "items", "gear_cube_" + key + "_" + g + ".json")] = (
                json.dumps({"model": {"type": "minecraft:model", "model": "rpg:item/gear_cube_" + key + "_" + g}}, indent=2) + "\n").encode()


def files():
    out = {}
    graded_files(out)
    for key, name in islands():
        assert key in LOOK, "no cube look for island " + key
        tex = "rpg:item/gear_cube/" + key
        model = {"credit": "tools/gear_cube_art.py — " + name + " 장비 큐브 (자리표)", "textures": {"0": tex, "particle": tex}, "elements": elements(),
                 "display": DISPLAY}
        buf = io.BytesIO()
        Image.fromarray(paint(key), "RGBA").save(buf, "PNG", optimize=True)
        out[os.path.join(RES, "models", "item", "gear_cube_" + key + ".json")] = (json.dumps(model, ensure_ascii=False, indent=1) + "\n").encode()
        out[os.path.join(RES, "textures", "item", "gear_cube", key + ".png")] = buf.getvalue()
        out[os.path.join(RES, "items", "gear_cube_" + key + ".json")] = (
            json.dumps({"model": {"type": "minecraft:model", "model": "rpg:item/gear_cube_" + key}}, indent=2) + "\n").encode()
    return out


def _two_tex(els, a, b):
    """미리보기용: 그림 두 장 (#0 · #1 — 64 × 64) 을 옆으로 붙인 한 장 (128 × 64) 과 UV 를 고친 elements"""
    tex = np.concatenate([a, b], axis=1)
    out = []
    for e in els:
        e2 = json.loads(json.dumps(e))
        for f in e2["faces"].values():
            u0, v0, u1, v1 = f["uv"]
            off = 8.0 if f.get("texture") == "#1" else 0.0
            f["uv"] = [off + u0 / 2, v0, off + u1 / 2, v1]
        out.append(e2)
    return out, tex


def gui_view(key, size=96, grade=None):
    """가방에서 보이는 모습 (display.gui — 30° 내려다보고 225° 돌림, 정사영) → RGBA (grade = 등급 큐브)"""
    if grade is None:
        view = jv.View(elements(), paint(key).astype(float))
    else:
        els, tex = _two_tex(graded_elements(grade), paint_plain(key), grade_paint(grade))
        view = jv.View(els, tex.astype(float))
    rx, ry = jv.axis_matrix("x", 30), jv.axis_matrix("y", 225)
    R = rx @ ry
    Ri = R.T
    s = np.linspace(-13, 13, size)
    sx, sy = np.meshgrid(s, -s)
    P = np.stack([sx.ravel(), sy.ravel(), np.full(sx.size, 200.0)], axis=1)
    P = (Ri @ P.T).T + 8
    D = Ri @ np.array([0.0, 0.0, -1.0])
    col, glow, front = view.trace(P, D)[:3]
    rgba = col.reshape(size, size, 4).copy()
    # 자바 아이템 빛 (위가 밝고 옆이 어두움) 은 흉내만: 빛나는 상자는 그대로, 나머지는 조금 어둡게
    lit = 0.82 + 0.18 * glow.reshape(size, size)
    rgba[..., :3] *= lit[..., None]
    return np.clip(rgba, 0, 255).astype(np.uint8)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--preview")
    a = ap.parse_args()
    if a.preview:
        keys = [k for k, _ in islands()]
        cell = 96
        sheet = Image.new("RGBA", (cell * len(keys), cell * (2 + len(GRADES))), (38, 40, 52, 255))
        for i, k in enumerate(keys):
            sheet.alpha_composite(Image.fromarray(gui_view(k, cell), "RGBA"), (i * cell, 0))
            sheet.alpha_composite(Image.fromarray(paint(k), "RGBA").resize((cell, cell), Image.NEAREST), (i * cell, cell))
            for j, g in enumerate(GRADES):
                sheet.alpha_composite(Image.fromarray(gui_view(k, cell, g), "RGBA"), (i * cell, (2 + j) * cell))
        sheet = sheet.resize((sheet.width * 2, sheet.height * 2), Image.NEAREST)
        sheet.save(a.preview)
        print("preview", a.preview, len(keys), "cubes")
        return 0
    out = files()
    stale = []
    for path, data in out.items():
        old = open(path, "rb").read() if os.path.exists(path) else None
        if old != data:
            stale.append(path)
            if not a.check:
                os.makedirs(os.path.dirname(path), exist_ok=True)
                with open(path, "wb") as f:
                    f.write(data)
    if a.check:
        for p in stale:
            print("stale:", os.path.relpath(p, ROOT))
        return 1 if stale else 0
    print("%d cubes · wrote %d of %d files" % (len(islands()), len(stale), len(out)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
