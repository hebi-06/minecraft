#!/usr/bin/env python3
"""2026-12-27 낚시 · 채집 · 도감 그림 (사용자 "낚시랑 채집 컨텐츠 만들고 싶음 도감 컨텐츠도" — 바닐라 그림 없이 직접 그린 2D 도트):

- 물고기 74 (모양 24 가지 × 무늬 40 가지 — leisure.json 의 shape · pattern · colors) · 채집물 48 (종류 일곱) · 표류물 12 · 요리 12 · 로키의 그물
  → textures/item/leisure/<id>.png (32 × 32 — 전리품 아이콘처럼 등급 빛 바탕 · 진한 테두리 · 반짝임)
- 도감의 그림자 dim_<id> (모양만 어둡게 — 못 찾은 칸) · 섬 표 region_<섬> (섬 색 둥근 표) · region_legend
- 채집 지점 node_<채집물> (땅에서 솟은 모습 — 빛 바탕 없음, 아래 붙음: 덤불 · 꽃 · 바위 · 수정 · 조개 · 반딧불 · 버섯)
- 낚싯대 다섯 rod_<등급> (+ _cast 던진 뒤 — 줄 없음) · items/leisure/rod_*.json = fishing_rod/cast 조건
- 찌 (minecraft:textures/entity/fishing_hook.png — 빛나는 흰 · 빨강 찌 · 금 테)
- items/leisure/<id>.json · models/item/leisure/<id>.json (generated — 낚싯대는 handheld_rod)

python3 tools/leisure_icons.py [--preview 그림.png]
"""
import json
import zlib
import math
import os
import random
import sys

from PIL import Image, ImageDraw

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from loot_icons import Icon, N, OUT_DARK, clamp, mix, shade, write_json  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DATA = os.path.join(ROOT, "core", "src", "main", "resources", "mmorpg", "leisure.json")
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets")
TEX = os.path.join(ASSETS, "rpg", "textures", "item", "leisure")
MODELS = os.path.join(ASSETS, "rpg", "models", "item", "leisure")
ITEMS = os.path.join(ASSETS, "rpg", "items", "leisure")

GLOW = {"common": (200, 204, 214), "rare": (90, 150, 255), "noble": (178, 110, 255), "hero": (255, 160, 60), "transcend": (255, 72, 72)}
SPARK = {"common": 1, "rare": 2, "noble": 3, "hero": 4, "transcend": 6}
WHITE = (255, 255, 255)


def seed_of(s):
    """같은 글자면 늘 같은 수 (파이썬 hash 는 실행마다 다름)"""
    return zlib.crc32(s.encode("utf-8"))


def hx(s):
    s = s.lstrip("#")
    return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4))


def sparkles(n, seed, avoid, col=(255, 250, 230)):
    """반짝임 (테두리 밖 빈 칸 — 십자 끝 하나씩)"""
    rnd = random.Random(seed)
    out = []
    tries = 0
    while len(out) < n and tries < 400:
        tries += 1
        x, y = rnd.randint(2, 29), rnd.randint(2, 29)
        if any(abs(x - ax) <= 2 and abs(y - ay) <= 2 for (ax, ay) in avoid):
            continue
        out.append((x, y, col))
        avoid = set(avoid) | {(x, y)}
    return out


def cells_of(ic):
    return {(x, y) for y in range(N) for x in range(N) if ic.px[y][x] is not None}


# ------------------------------------------------------------------ 물고기 모양 (오른쪽을 봄 — 몸 칸 집합 · 눈 자리)

def fish_shape(ic, shape, c, seed):
    base, light, dark, fin = c
    M = ic.mask
    body = set()
    eye = None
    extra = []  # (칸 집합, 색, 밝기)

    def tail(pts, col=None):
        t = M(lambda d: d.polygon(pts, fill=255))
        extra.append((t, col or fin))
        return t

    if shape == "round":
        body = M(lambda d: d.ellipse((7, 9, 25, 23), fill=255))
        tail([(9, 16), (2, 9), (4, 16), (2, 23)])
        extra.append((M(lambda d: d.polygon([(11, 11), (16, 5), (21, 10)], fill=255)), fin))
        extra.append((M(lambda d: d.polygon([(14, 21), (17, 26), (19, 21)], fill=255)), fin))
        eye = (21, 14)
    elif shape == "long":
        body = M(lambda d: d.ellipse((5, 12, 28, 20), fill=255))
        tail([(7, 16), (1, 10), (3, 16), (1, 22)])
        extra.append((M(lambda d: d.polygon([(12, 13), (16, 8), (20, 13)], fill=255)), fin))
        extra.append((M(lambda d: d.polygon([(13, 19), (15, 23), (18, 19)], fill=255)), fin))
        eye = (24, 15)
    elif shape == "small":
        body = M(lambda d: d.ellipse((10, 12, 24, 21), fill=255))
        tail([(11, 16), (5, 11), (7, 16), (5, 22)])
        extra.append((M(lambda d: d.polygon([(14, 13), (17, 9), (20, 13)], fill=255)), fin))
        eye = (21, 15)
    elif shape in ("eel", "dragon"):
        pts = []
        for i in range(0, 27):
            x = 3 + i
            y = 16 + math.sin(i / 26 * math.pi * 2.2) * 4.5
            pts.append((x, y))
        w = 5 if shape == "eel" else 6
        body = M(lambda d: d.line(pts, fill=255, width=w))
        body |= M(lambda d: d.ellipse((24, 11, 31, 19), fill=255))
        eye = (28, 14)
        if shape == "dragon":
            for i in range(4, 24, 3):
                x, y = pts[i]
                extra.append((M(lambda d, x=x, y=y: d.polygon([(x - 1, y - 2), (x + 1, y - 6), (x + 2, y - 2)], fill=255)), fin))
            extra.append((M(lambda d: d.line([(26, 11), (24, 5)], fill=255, width=1)), fin))
            extra.append((M(lambda d: d.line([(29, 11), (30, 5)], fill=255, width=1)), fin))
            extra.append((M(lambda d: d.line([(31, 17), (31, 24)], fill=255, width=1)), light))
        else:
            extra.append((M(lambda d: d.polygon([(2, 14), (5, 16), (2, 19)], fill=255)), fin))
    elif shape == "whisker":
        body = M(lambda d: d.ellipse((4, 13, 27, 23), fill=255))
        body |= M(lambda d: d.rectangle((20, 14, 28, 22), fill=255))
        tail([(6, 18), (1, 12), (3, 18), (1, 24)])
        extra.append((M(lambda d: d.polygon([(11, 14), (14, 9), (18, 14)], fill=255)), fin))
        for (a, b) in (((28, 18), (31, 13)), ((28, 20), (31, 25)), ((27, 21), (29, 27))):
            extra.append((M(lambda d, a=a, b=b: d.line([a, b], fill=255, width=1)), dark))
        eye = (24, 16)
    elif shape == "ray":
        body = M(lambda d: d.polygon([(16, 3), (30, 14), (16, 22), (2, 14)], fill=255))
        extra.append((M(lambda d: d.line([(16, 21), (17, 26), (15, 31)], fill=255, width=1)), dark))
        eye = (19, 10)
        extra.append((M(lambda d: d.point((13, 10), fill=255)), (20, 20, 30)))
    elif shape == "jelly":
        dome = M(lambda d: d.chord((6, 4, 26, 24), 180, 360, fill=255))
        body = dome
        for i, x in enumerate((9, 13, 17, 21, 24)):
            pts = [(x + math.sin(k / 2 + i) * 1.2, 14 + k) for k in range(0, 16, 2)]
            extra.append((M(lambda d, pts=pts: d.line(pts, fill=255, width=1)), fin if i % 2 else light))
    elif shape == "box":
        body = M(lambda d: d.rounded_rectangle((8, 9, 24, 23), radius=3, fill=255))
        tail([(9, 16), (4, 12), (4, 20)])
        extra.append((M(lambda d: d.polygon([(13, 9), (16, 6), (19, 9)], fill=255)), fin))
        eye = (21, 13)
    elif shape == "flat":
        body = M(lambda d: d.ellipse((4, 9, 28, 23), fill=255))
        fringe = M(lambda d: d.ellipse((2, 7, 30, 25), fill=255)) - body
        extra.append((fringe, fin))
        eye = (21, 12)
        extra.append((M(lambda d: d.point((23, 15), fill=255)), (20, 20, 30)))
    elif shape == "pike":
        body = M(lambda d: d.ellipse((4, 13, 26, 20), fill=255))
        body |= M(lambda d: d.polygon([(22, 13), (31, 16), (22, 20)], fill=255))
        tail([(6, 16), (1, 11), (3, 16), (1, 21)])
        extra.append((M(lambda d: d.polygon([(8, 14), (11, 10), (13, 14)], fill=255)), fin))
        eye = (23, 15)
    elif shape in ("spiky", "puffer"):
        r = (8, 10, 24, 22) if shape == "spiky" else (7, 7, 25, 25)
        body = M(lambda d: d.ellipse(r, fill=255))
        cx, cy = (r[0] + r[2]) / 2, (r[1] + r[3]) / 2
        rr = (r[2] - r[0]) / 2
        for k in range(14 if shape == "puffer" else 9):
            a = k / (14 if shape == "puffer" else 9) * math.pi * 2 + 0.2
            if shape == "spiky" and math.cos(a) < -0.3:
                continue
            p0 = (cx + math.cos(a) * rr, cy + math.sin(a) * rr)
            p1 = (cx + math.cos(a) * (rr + 3), cy + math.sin(a) * (rr + 3))
            extra.append((M(lambda d, p0=p0, p1=p1: d.line([p0, p1], fill=255, width=1)), fin))
        tail([(int(r[0]) + 2, int(cy)), (int(r[0]) - 5, int(cy) - 5), (int(r[0]) - 5, int(cy) + 5)])
        eye = (int(r[2]) - 5, int(cy) - 2)
    elif shape == "crab":
        body = M(lambda d: d.ellipse((8, 12, 24, 22), fill=255))
        for sx in (-1, 1):
            cx = 16 + sx * 11
            extra.append((M(lambda d, cx=cx: d.ellipse((cx - 3, 6, cx + 3, 12), fill=255)), base))
            extra.append((M(lambda d, sx=sx: d.line([(16 + sx * 6, 14), (16 + sx * 10, 11)], fill=255, width=2)), dark))
            for k in range(3):
                extra.append((M(lambda d, sx=sx, k=k: d.line([(16 + sx * 7, 18 + k), (16 + sx * 12, 22 + k * 2)], fill=255, width=1)), dark))
        eye = (14, 12)
        extra.append((M(lambda d: d.point((18, 12), fill=255)), (20, 20, 30)))
    elif shape == "angler":
        body = M(lambda d: d.ellipse((9, 10, 28, 27), fill=255))
        tail([(11, 18), (3, 12), (5, 18), (3, 24)])
        extra.append((M(lambda d: d.line([(21, 11), (22, 6), (26, 3)], fill=255, width=1)), dark))
        extra.append((M(lambda d: d.ellipse((25, 1, 29, 5), fill=255)), fin))
        teeth = M(lambda d: d.polygon([(21, 20), (28, 19), (27, 23)], fill=255))
        extra.append((teeth, (14, 10, 18)))
        for x in (22, 24, 26):
            extra.append((M(lambda d, x=x: d.point((x, 20), fill=255)), WHITE))
        eye = (23, 14)
    elif shape == "seahorse":
        pts = [(16, 6), (19, 9), (18, 14), (15, 18), (15, 22), (18, 25), (21, 24), (20, 21)]
        body = M(lambda d: d.line(pts, fill=255, width=5))
        body |= M(lambda d: d.ellipse((13, 3, 21, 10), fill=255))
        extra.append((M(lambda d: d.line([(20, 6), (25, 7)], fill=255, width=2)), base))
        extra.append((M(lambda d: d.polygon([(12, 12), (9, 15), (13, 17)], fill=255)), fin))
        eye = (18, 6)
    elif shape == "squid":
        body = M(lambda d: d.polygon([(16, 2), (22, 10), (21, 19), (11, 19), (10, 10)], fill=255))
        extra.append((M(lambda d: d.polygon([(10, 6), (6, 10), (11, 12)], fill=255)), fin))
        extra.append((M(lambda d: d.polygon([(22, 6), (26, 10), (21, 12)], fill=255)), fin))
        for i, x in enumerate((11, 13, 15, 17, 19, 21)):
            pts = [(x + math.sin(k / 2.5 + i) * 1.4, 19 + k) for k in range(0, 12, 2)]
            extra.append((M(lambda d, pts=pts: d.line(pts, fill=255, width=1)), base if i % 2 else light))
        eye = (14, 15)
        extra.append((M(lambda d: d.point((18, 15), fill=255)), (20, 20, 30)))
    elif shape == "snail":
        body = M(lambda d: d.ellipse((5, 7, 21, 23), fill=255))
        foot = M(lambda d: d.polygon([(12, 21), (29, 22), (30, 26), (8, 26)], fill=255))
        extra.append((foot, light))
        extra.append((M(lambda d: d.line([(26, 22), (28, 15)], fill=255, width=1)), light))
        extra.append((M(lambda d: d.line([(28, 22), (31, 16)], fill=255, width=1)), light))
    elif shape == "drop":
        body = M(lambda d: d.ellipse((8, 11, 24, 27), fill=255))
        body |= M(lambda d: d.polygon([(9, 16), (16, 2), (23, 16)], fill=255))
        eye = (19, 18)
    elif shape == "star":
        pts = []
        for k in range(10):
            a = -math.pi / 2 + k * math.pi / 5
            rr = 14 if k % 2 == 0 else 6
            pts.append((16 + math.cos(a) * rr, 16.5 + math.sin(a) * rr))
        body = M(lambda d: d.polygon(pts, fill=255))
    elif shape == "sword":
        body = M(lambda d: d.ellipse((4, 14, 24, 21), fill=255))
        extra.append((M(lambda d: d.line([(22, 17), (31, 16)], fill=255, width=2)), light))
        extra.append((M(lambda d: d.polygon([(8, 15), (12, 5), (19, 15)], fill=255)), fin))
        tail([(6, 17), (1, 11), (3, 17), (1, 23)])
        eye = (20, 16)
    elif shape == "salamander":
        body = M(lambda d: d.ellipse((8, 13, 24, 20), fill=255))
        body |= M(lambda d: d.ellipse((21, 11, 30, 19), fill=255))
        extra.append((M(lambda d: d.line([(9, 17), (4, 18), (2, 22), (5, 25)], fill=255, width=2)), base))
        for (a, b) in (((12, 19), (10, 24)), ((20, 19), (22, 24)), ((12, 14), (10, 10)), ((20, 14), (22, 10))):
            extra.append((M(lambda d, a=a, b=b: d.line([a, b], fill=255, width=2)), dark))
        eye = (26, 14)
    elif shape == "half":
        body = M(lambda d: d.ellipse((7, 9, 25, 23), fill=255))
        tail([(9, 16), (2, 9), (4, 16), (2, 23)], col=dark)
        eye = (21, 14)
    elif shape == "crayfish":
        body = M(lambda d: d.ellipse((7, 14, 24, 20), fill=255))
        extra.append((M(lambda d: d.polygon([(8, 17), (2, 13), (3, 17), (2, 21)], fill=255)), dark))
        for sy in (-1, 1):
            extra.append((M(lambda d, sy=sy: d.line([(22, 17 + sy * 2), (26, 17 + sy * 6)], fill=255, width=1)), dark))
            extra.append((M(lambda d, sy=sy: d.ellipse((25, 17 + sy * 6 - 2, 30, 17 + sy * 6 + 2), fill=255)), base))
        extra.append((M(lambda d: d.line([(24, 16), (31, 9)], fill=255, width=1)), light))
        extra.append((M(lambda d: d.line([(24, 18), (31, 25)], fill=255, width=1)), light))
        eye = (22, 15)
    else:
        body = M(lambda d: d.ellipse((7, 10, 25, 22), fill=255))
        eye = (21, 14)
    return body, eye, extra


def fish_pattern(ic, body, pattern, c, rnd, shape):
    base, light, dark, fin = c
    if not body:
        return
    xs = [x for x, _ in body]
    ys = [y for _, y in body]
    x0, x1, y0, y1 = min(xs), max(xs), min(ys), max(ys)
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2

    def put(x, y, col):
        if (x, y) in body:
            ic.put(x, y, col)

    if pattern == "scales":
        for (x, y) in body:
            if (x + (y // 2) * 2) % 4 == 0 and y % 2 == 0:
                ic.put(x, y, shade(base, 0.78))
    elif pattern in ("line", "seam"):
        col = light if pattern == "line" else fin
        for x in range(x0 + 2, x1 - 1):
            put(x, int(cy), col)
        if pattern == "seam":
            for x in range(x0 + 2, x1 - 1, 3):
                put(x, int(cy) - 1, mix(fin, WHITE, 0.4))
    elif pattern == "stripe":
        for x in range(x0 + 3, x1 - 2, 4):
            for y in range(y0, y1 + 1):
                put(x, y, fin)
    elif pattern == "spots":
        for _ in range(9):
            x, y = rnd.randint(x0 + 1, x1 - 1), rnd.randint(y0 + 1, y1 - 1)
            put(x, y, dark)
            if rnd.random() < 0.5:
                put(x + 1, y, dark)
    elif pattern == "dots":
        for _ in range(10):
            put(rnd.randint(x0 + 1, x1 - 1), rnd.randint(y0 + 1, y1 - 1), fin)
    elif pattern in ("glow", "core", "lure", "lantern"):
        r = max(2.5, (x1 - x0) / 4)
        for (x, y) in body:
            d = math.hypot(x - cx, y - cy) / r
            if d < 1:
                ic.put(x, y, mix(ic.px[y][x], light if pattern != "core" else fin, (1 - d) * 0.85))
        if pattern == "lantern":
            for (x, y) in ((int(cx) - 2, int(cy) - 1), (int(cx) + 2, int(cy) - 1), (int(cx), int(cy) + 2), (int(cx) + 1, int(cy) + 2)):
                put(x, y, fin)
    elif pattern == "leaf":
        for k in range(x1 - x0):
            put(x0 + k, int(cy + (k - (x1 - x0) / 2) * 0.35), light)
        for x in range(x0 + 3, x1 - 2, 3):
            put(x, int(cy) - 2, shade(light, 0.85))
            put(x + 1, int(cy) + 2, shade(light, 0.85))
    elif pattern == "bristle":
        for x in range(x0 + 2, x1 - 2, 2):
            ic.put(x, y0 - 1, fin)
            ic.put(x, y0 - 2, mix(fin, WHITE, 0.4))
    elif pattern == "tail":
        pass
    elif pattern in ("shimmer", "mirror"):
        for k in range(-20, 20, 5 if pattern == "shimmer" else 9):
            for t in range(12):
                put(int(cx + k + t - 6), int(cy - 6 + t), mix(base, WHITE, 0.55 if pattern == "mirror" else 0.35))
    elif pattern == "diamond":
        for (x, y) in body:
            if (x + y) % 4 == 0 or (x - y) % 4 == 0:
                ic.put(x, y, shade(base, 0.8))
    elif pattern == "wave":
        for x in range(x0, x1):
            y = int(y0 + 2 + math.sin(x / 1.6) * 1.5)
            put(x, y, dark)
            put(x, y + 3, dark)
    elif pattern == "rings":
        for y in range(y0 + 2, y1, 3):
            for x in range(x0, x1 + 1):
                put(x, y, fin)
    elif pattern == "suckers":
        pass
    elif pattern == "pearls":
        for (x, y) in body:
            if (x + y) % 5 == 0 and ((x - 1, y) not in body or (x + 1, y) not in body or (x, y + 2) not in body):
                ic.put(x, y, fin)
        for _ in range(5):
            put(rnd.randint(x0 + 2, x1 - 2), rnd.randint(y0 + 2, y1 - 2), fin)
    elif pattern == "spiral":
        for k in range(60):
            a = k * 0.35
            r = 1 + k * 0.11
            put(int(cx + math.cos(a) * r), int(cy + math.sin(a) * r), dark)
    elif pattern == "koi":
        for (px, py, rr) in ((cx - 3, cy - 2, 3), (cx + 4, cy + 1, 2.5), (cx - 6, cy + 3, 2)):
            for (x, y) in body:
                if math.hypot(x - px, y - py) <= rr:
                    ic.put(x, y, fin)
    elif pattern == "dish":
        for (x, y) in body:
            if math.hypot(x - (x1 - 5), y - y0 - 1) <= 2.6:
                ic.put(x, y, fin)
    elif pattern == "bolt":
        pts = [(x0 + 4, int(cy) - 3), (int(cx), int(cy) - 1), (int(cx) - 2, int(cy) + 1), (x1 - 4, int(cy) + 3)]
        ic.line(pts, fin, body)
    elif pattern == "clear":
        for (x, y) in body:
            ic.put(x, y, mix(ic.px[y][x], WHITE, 0.35))
        for x in range(x0 + 2, x1 - 1):
            put(x, int(cy), shade(fin, 0.85))
        for x in range(x0 + 3, x1 - 2, 2):
            put(x, int(cy) - 1, fin)
            put(x, int(cy) + 1, fin)
    elif pattern == "flake":
        for a in range(6):
            ang = a * math.pi / 3
            for r in range(0, 5):
                put(int(round(cx + math.cos(ang) * r)), int(round(cy + math.sin(ang) * r)), fin)
    elif pattern == "flower":
        for a in range(5):
            ang = a * math.pi * 2 / 5
            put(int(round(cx + math.cos(ang) * 2)), int(round(cy + math.sin(ang) * 2)), fin)
            put(int(round(cx + math.cos(ang) * 3)), int(round(cy + math.sin(ang) * 3)), fin)
        put(int(cx), int(cy), (255, 230, 120))
    elif pattern == "aurora":
        for (x, y) in body:
            t = (y - y0) / max(1, y1 - y0)
            ic.put(x, y, mix(base, dark, t) if t < 0.6 else mix(dark, light, (t - 0.6) / 0.4))
    elif pattern == "shield":
        sh = ic.mask(lambda d: d.polygon([(cx - 3, cy - 3), (cx + 3, cy - 3), (cx + 3, cy + 1), (cx, cy + 4), (cx - 3, cy + 1)], fill=255))
        for (x, y) in sh & body:
            ic.put(x, y, fin)
        put(int(cx), int(cy), dark)
    elif pattern in ("cracks", "ember", "flame"):
        if pattern == "cracks":
            for _ in range(3):
                x, y = rnd.randint(x0 + 2, x1 - 3), rnd.randint(y0 + 1, y1 - 2)
                pts = [(x, y)]
                for _ in range(4):
                    x += rnd.choice((1, 1, 2))
                    y += rnd.choice((-1, 0, 1))
                    pts.append((x, y))
                ic.line(pts, fin, body)
        elif pattern == "ember":
            for _ in range(10):
                put(rnd.randint(x0 + 1, x1 - 1), rnd.randint(y0 + 1, y1 - 1), fin if rnd.random() < 0.6 else (255, 220, 120))
        else:
            for x in range(x0 + 1, x1, 3):
                h = rnd.randint(2, 4)
                for k in range(h):
                    put(x, y0 + k, mix(fin, WHITE, 0.2 * k))
                    ic.put(x, y0 - 1 - (h - k) // 2, fin) if k == 0 else None
    elif pattern == "crown":
        for k, x in enumerate(range(int(cx) - 3, int(cx) + 4)):
            ic.put(x, y0 - 1, fin)
            if k % 3 == 0:
                ic.put(x, y0 - 2, fin)
                ic.put(x, y0 - 3, mix(fin, WHITE, 0.5))
    elif pattern == "runes":
        for k in range(3):
            gx = int(x0 + 3 + k * (x1 - x0 - 4) / 3)
            gy = int(cy) - 1
            for (dx, dy) in ((0, 0), (0, 1), (0, 2), (1, 0), (1, 2)) if k % 2 == 0 else ((0, 0), (1, 1), (0, 2), (1, 2)):
                put(gx + dx, gy + dy, fin)
    elif pattern == "stars":
        for _ in range(8):
            put(rnd.randint(x0 + 1, x1 - 1), rnd.randint(y0 + 1, y1 - 1), fin)
    elif pattern == "half":
        for (x, y) in body:
            if x < cx:
                ic.put(x, y, mix(dark, (40, 50, 60), 0.3))
        for x in range(x0 + 2, int(cx), 2):
            for y in range(int(cy) - 3, int(cy) + 4):
                if (x, y) in body and abs(y - cy) > 0.5:
                    ic.put(x, y, fin)
        for x in range(x0 + 1, int(cx) + 1):
            put(x, int(cy), fin)
    elif pattern == "segments":
        for x in range(x0 + 3, x1 - 1, 3):
            for y in range(y0, y1 + 1):
                put(x, y, dark)
    elif pattern == "stone":
        for (x, y) in body:
            if rnd.random() < 0.18:
                ic.put(x, y, shade(base, 0.8 if rnd.random() < 0.5 else 1.15))
    elif pattern == "bubbles":
        for _ in range(4):
            bx, by = rnd.randint(x0, x1), rnd.randint(2, 8)
            ic.put(bx, by, fin)
    elif pattern == "balance":
        put(int(cx), int(cy) - 2, fin)
        put(int(cx), int(cy) - 1, fin)
        put(int(cx), int(cy), fin)
        for dx in (-3, -2, -1, 1, 2, 3):
            put(int(cx) + dx, int(cy) - 2, fin)
        put(int(cx) - 3, int(cy) - 1, fin)
        put(int(cx) + 3, int(cy) - 1, fin)


def paint_fish(f, dim=False):
    c = [hx(v) for v in f["colors"]]
    while len(c) < 4:
        c.append(c[-1])
    ic = Icon(GLOW[f["grade"]] if not f.get("legend") else (255, 210, 80))
    rnd = random.Random(seed_of(f["id"]) & 0xFFFF)
    body, eye, extra = fish_shape(ic, f["shape"], c, 1)
    for (cells, col) in extra:
        ic.fill(cells, col, light=0.25, dark=0.3, noise=4, seed=rnd.randint(0, 999))
    ic.fill(body, c[0], light=0.3, dark=0.32, noise=5, seed=rnd.randint(0, 999))
    # 배 (아래쪽 밝게)
    if body and f["shape"] not in ("ray", "star", "jelly", "crab", "snail"):
        ys = [y for _, y in body]
        y0, y1 = min(ys), max(ys)
        for (x, y) in body:
            if y > y0 + (y1 - y0) * 0.62:
                ic.put(x, y, mix(ic.px[y][x], c[1], 0.55))
    fish_pattern(ic, body, f["pattern"], c, rnd, f["shape"])
    if f["pattern"] == "suckers":
        for (cells, col) in extra:
            for (x, y) in cells:
                if (x + y) % 3 == 0:
                    ic.put(x, y, c[3])
    if f["pattern"] == "tail":
        for (cells, col) in extra:
            for (x, y) in cells:
                ic.put(x, y, mix(c[3], WHITE, 0.15 if (x + y) % 2 else 0))
    if eye:
        ex, ey = eye
        ic.put(ex, ey, (16, 16, 24))
        ic.put(ex, ey - 1, mix((16, 16, 24), WHITE, 0.2))
        if ex + 1 < N:
            ic.put(ex + 1, ey - 1, WHITE)
    return ic


# ------------------------------------------------------------------ 채집물 (아이콘) · 채집 지점 (땅)

def paint_gather(g, node=False):
    c = [hx(v) for v in g["colors"]]
    while len(c) < 3:
        c.append(c[-1])
    base, light, dark = c[0], c[1], c[2]
    ic = Icon(GLOW[g["grade"]])
    rnd = random.Random(seed_of(g["id"]) & 0xFFFF)
    M = ic.mask
    k = g["kind"]
    if k == "herb":
        if node:
            for i in range(7):
                a = -math.pi / 2 + (i - 3) * 0.38
                x2, y2 = 16 + math.cos(a) * 13, 30 + math.sin(a) * 15
                leaf = M(lambda d, x2=x2, y2=y2: d.ellipse((x2 - 3, y2 - 5, x2 + 3, y2 + 3), fill=255))
                ic.fill(leaf, base if i % 2 else shade(base, 0.85), noise=6, seed=rnd.randint(0, 999))
                ic.line([(16, 30), (int(x2), int(y2))], dark)
        else:
            ic.line([(9, 27), (15, 18), (19, 9), (21, 4)], dark)
            for (x, y, s) in ((10, 20, 1), (15, 13, -1), (19, 8, 1), (13, 22, -1), (18, 16, 1)):
                leaf = M(lambda d, x=x, y=y, s=s: d.polygon([(x, y), (x + 6 * s, y - 4), (x + 8 * s, y + 1), (x + 3 * s, y + 3)], fill=255))
                ic.fill(leaf, base, noise=6, seed=rnd.randint(0, 999))
                ic.line([(x, y), (x + 6 * s, y - 1)], light, leaf)
    elif k == "flower":
        spots = [(16, 10)] if not node else [(9, 13), (21, 9), (15, 18)]
        for (fx, fy) in spots:
            if node:
                ic.line([(fx, fy), (fx + rnd.randint(-1, 1), 31)], (70, 120, 60))
                lf = M(lambda d, fx=fx: d.ellipse((fx - 4, 24, fx, 28), fill=255))
                ic.fill(lf, (90, 150, 70), noise=4, seed=rnd.randint(0, 999))
            pr = 6 if not node else 4
            for a in range(5):
                ang = a * math.pi * 2 / 5 - math.pi / 2
                px, py = fx + math.cos(ang) * pr * 0.75, fy + math.sin(ang) * pr * 0.75
                pet = M(lambda d, px=px, py=py, pr=pr: d.ellipse((px - pr * 0.6, py - pr * 0.6, px + pr * 0.6, py + pr * 0.6), fill=255))
                ic.fill(pet, base if a % 2 else light, noise=5, seed=rnd.randint(0, 999))
            ctr = M(lambda d, fx=fx, fy=fy: d.ellipse((fx - 1.5, fy - 1.5, fx + 1.5, fy + 1.5), fill=255))
            ic.fill(ctr, dark, noise=3, seed=1)
        if not node:
            ic.line([(16, 16), (15, 29)], (70, 120, 60))
            lf = M(lambda d: d.ellipse((16, 21, 23, 25), fill=255))
            ic.fill(lf, (90, 150, 70), noise=4, seed=3)
    elif k == "ore":
        rock = M(lambda d: d.polygon([(4, 28), (6, 15), (12, 8), (20, 7), (27, 13), (29, 28)] if node else [(5, 24), (7, 13), (14, 7), (23, 9), (27, 17), (24, 26)], fill=255))
        ic.fill(rock, (92, 92, 104), noise=8, seed=rnd.randint(0, 999))
        for _ in range(5 if node else 4):
            x, y = rnd.randint(9, 23), rnd.randint(11, 24)
            vein = M(lambda d, x=x, y=y: d.polygon([(x, y), (x + 3, y - 2), (x + 4, y + 1), (x + 1, y + 3)], fill=255))
            ic.fill(vein & rock, base, light=0.45, noise=4, seed=rnd.randint(0, 999))
            ic.put(x + 2, y, light)
    elif k == "crystal":
        if node:
            rock = M(lambda d: d.polygon([(3, 31), (6, 25), (26, 24), (30, 31)], fill=255))
            ic.fill(rock, (80, 80, 96), noise=6, seed=2)
        shards = ((16, 4, 5, 26), (10, 10, 4, 26), (22, 12, 4, 27)) if node else ((16, 4, 5, 26), (10, 11, 4, 25), (22, 12, 4, 26))
        for i, (x, top, w, bot) in enumerate(shards):
            sh = M(lambda d, x=x, top=top, w=w, bot=bot: d.polygon([(x, top), (x + w, top + 4), (x + w - 1, bot), (x - w + 1, bot), (x - w, top + 4)], fill=255))
            ic.fill(sh, base if i == 0 else shade(base, 0.85), light=0.45, noise=4, seed=rnd.randint(0, 999))
            ic.line([(x, top + 1), (x, bot - 2)], light, sh)
    elif k == "shell":
        if node:
            sand = M(lambda d: d.chord((1, 22, 31, 40), 180, 360, fill=255))
            ic.fill(sand, (220, 200, 150), noise=6, seed=2)
        cy0 = 5 if not node else 9
        # 가리비: 위로 펼친 반달 부채 + 아래 경첩 (붙어 있음) · 부챗살
        shell = M(lambda d: d.pieslice((4, cy0, 28, cy0 + 26), 180, 360, fill=255))
        shell |= M(lambda d: d.polygon([(11, cy0 + 13), (21, cy0 + 13), (19, cy0 + 18), (13, cy0 + 18)], fill=255))
        ic.fill(shell, base, light=0.4, noise=5, seed=rnd.randint(0, 999))
        for a in range(-4, 5):
            ic.line([(16, cy0 + 14), (16 + a * 3, cy0 + 2 + abs(a))], dark, shell)
        ic.line([(12, cy0 + 15), (20, cy0 + 15)], light, shell)
    elif k == "bug":
        if node:
            for i in range(5):
                x = 6 + i * 5
                ic.line([(x, 31), (x + rnd.randint(-2, 2), 22 + rnd.randint(-2, 2))], (70, 120, 60))
        bugs = [(16, 14)] if not node else [(10, 10), (22, 6), (17, 16)]
        for (bx, by) in bugs:
            s = 1.0 if not node else 0.55
            for sx in (-1, 1):
                wing = M(lambda d, bx=bx, by=by, sx=sx, s=s: d.ellipse((bx + sx * 7 * s - 5 * s, by - 6 * s, bx + sx * 7 * s + 5 * s, by + 4 * s), fill=255))
                ic.fill(wing, light, light=0.4, noise=3, seed=rnd.randint(0, 999))
            bod = M(lambda d, bx=bx, by=by, s=s: d.ellipse((bx - 2.5 * s, by - 5 * s, bx + 2.5 * s, by + 8 * s), fill=255))
            ic.fill(bod, dark, noise=3, seed=rnd.randint(0, 999))
            ic.put(bx, int(by + 6 * s), base)
            ic.put(bx, int(by + 5 * s), mix(base, WHITE, 0.5))
    elif k == "mushroom":
        caps = [(16, 12, 11)] if not node else [(11, 16, 7), (21, 12, 8), (17, 22, 5)]
        for (mx, my, r) in caps:
            stem = M(lambda d, mx=mx, my=my, r=r: d.rectangle((mx - r * 0.3, my, mx + r * 0.3, my + r * 1.4 if not node else 31), fill=255))
            ic.fill(stem, (230, 222, 200), noise=4, seed=rnd.randint(0, 999))
            cap = M(lambda d, mx=mx, my=my, r=r: d.chord((mx - r, my - r * 0.8, mx + r, my + r * 0.6), 180, 360, fill=255))
            ic.fill(cap, base, light=0.35, noise=5, seed=rnd.randint(0, 999))
            for _ in range(3):
                ic.put(int(mx + rnd.uniform(-r * 0.6, r * 0.6)), int(my - rnd.uniform(1, r * 0.5)), light)
    return ic


# ------------------------------------------------------------------ 표류물 · 요리 · 그물 (손으로)

def paint_drift(d):
    ic = Icon(GLOW[d["grade"]])
    M = ic.mask
    i = d["id"]
    rnd = random.Random(seed_of(i) & 0xFFFF)
    if i == "drift_olive_crown":
        for k in range(14):
            a = k / 14 * math.pi * 2
            x, y = 16 + math.cos(a) * 9, 16 + math.sin(a) * 9
            leaf = M(lambda d, x=x, y=y, a=a: d.ellipse((x - 2.5, y - 2.5, x + 2.5, y + 2.5), fill=255))
            ic.fill(leaf, (120, 150, 70) if k % 2 else (150, 180, 90), noise=5, seed=k)
        for k in (2, 6, 10):
            a = k / 14 * math.pi * 2
            ic.put(int(16 + math.cos(a) * 11), int(16 + math.sin(a) * 11), (80, 60, 90))
    elif i == "drift_ogham_stick":
        st = M(lambda d: d.line([(6, 26), (26, 6)], fill=255, width=4))
        ic.fill(st, (150, 110, 70), noise=6, seed=1)
        for k in range(4, 22, 3):
            ic.line([(6 + k, 24 - k), (8 + k, 26 - k)], (70, 50, 30), st)
    elif i == "drift_amphora":
        body = M(lambda d: d.ellipse((9, 9, 23, 27), fill=255))
        body |= M(lambda d: d.rectangle((13, 4, 19, 10), fill=255))
        ic.fill(body, (196, 110, 60), noise=6, seed=2)
        for x in (8, 24):
            ic.line([(x, 8), (x, 15)], (150, 80, 40))
        for x in range(11, 22, 2):
            ic.put(x, 17, (40, 30, 26))
        ic.line([(14, 12), (17, 18), (15, 23)], (60, 40, 30), body)
    elif i == "drift_star_map":
        bottle = M(lambda d: d.rounded_rectangle((9, 9, 23, 28), radius=4, fill=255))
        bottle |= M(lambda d: d.rectangle((13, 3, 19, 10), fill=255))
        ic.fill(bottle, (120, 190, 200), light=0.4, noise=3, seed=3)
        scroll = M(lambda d: d.rectangle((12, 14, 20, 24), fill=255))
        ic.fill(scroll, (230, 214, 170), noise=4, seed=4)
        for (x, y) in ((14, 16), (18, 18), (15, 21), (17, 15)):
            ic.put(x, y, (60, 80, 160))
        ic.fill(M(lambda d: d.rectangle((13, 2, 19, 4), fill=255)), (150, 110, 70), noise=3, seed=5)
    elif i == "drift_lyre_string":
        frame = M(lambda d: d.arc((7, 4, 25, 26), 20, 160, fill=255, width=3))
        frame |= M(lambda d: d.line([(9, 18), (9, 27)], fill=255, width=3)) | M(lambda d: d.line([(23, 18), (23, 24)], fill=255, width=3))
        ic.fill(frame, (224, 182, 70), light=0.4, noise=4, seed=6)
        for x in (12, 15, 18):
            ic.line([(x, 10), (x, 26)], (240, 240, 220))
        ic.line([(21, 10), (19, 17)], (240, 240, 220))
        ic.fill(M(lambda d: d.rectangle((8, 26, 24, 28), fill=255)), (180, 130, 60), noise=3, seed=7)
    elif i == "drift_mistletoe":
        for (a, b) in (((8, 26), (16, 14)), ((16, 14), (24, 8)), ((16, 14), (12, 6)), ((16, 14), (25, 18))):
            ic.line([a, b], (110, 140, 60))
        for (x, y) in ((22, 9), (11, 7), (24, 17), (14, 17)):
            leaf = M(lambda d, x=x, y=y: d.ellipse((x - 4, y - 2, x + 3, y + 2), fill=255))
            ic.fill(leaf, (130, 170, 80), noise=5, seed=x)
        for (x, y) in ((17, 12), (19, 14), (15, 15)):
            ic.fill(M(lambda d, x=x, y=y: d.ellipse((x - 1.5, y - 1.5, x + 1.5, y + 1.5), fill=255)), (245, 245, 235), noise=2, seed=y)
    elif i == "drift_owl_coin":
        coin = M(lambda d: d.ellipse((5, 5, 27, 27), fill=255))
        ic.fill(coin, (200, 206, 214), light=0.4, noise=4, seed=8)
        ring = M(lambda d: d.ellipse((7, 7, 25, 25), fill=255)) - M(lambda d: d.ellipse((9, 9, 23, 23), fill=255))
        ic.fill(ring, (150, 156, 166), noise=3, seed=9)
        owl = M(lambda d: d.ellipse((12, 11, 20, 22), fill=255))
        ic.fill(owl, (130, 136, 146), noise=3, seed=10)
        for (x, y) in ((14, 14), (18, 14)):
            ic.put(x, y, (240, 240, 250))
        ic.put(16, 16, (90, 90, 100))
    elif i == "drift_golden_fleece":
        for k in range(7):
            x, y = 9 + (k % 4) * 4, 11 + (k // 4) * 6 + (k % 2) * 2
            puff = M(lambda d, x=x, y=y: d.ellipse((x - 4, y - 4, x + 4, y + 4), fill=255))
            ic.fill(puff, (240, 196, 70), light=0.45, noise=6, seed=k)
        ic.line([(12, 24), (16, 28), (20, 25)], (200, 150, 40))
    elif i == "drift_cauldron_shard":
        sh = M(lambda d: d.polygon([(5, 10), (20, 5), (28, 14), (22, 27), (9, 24)], fill=255))
        ic.fill(sh, (60, 62, 72), noise=6, seed=11)
        ic.line([(5, 10), (20, 5)], (120, 124, 136), sh)
        ic.line([(6, 12), (20, 7)], (40, 40, 48), sh)
        for _ in range(4):
            ic.put(rnd.randint(10, 22), rnd.randint(12, 22), (150, 90, 60))
    elif i == "drift_stone_scale":
        sc = M(lambda d: d.pieslice((5, 2, 27, 30), 30, 150, fill=255))
        sc = M(lambda d: d.ellipse((7, 6, 25, 28), fill=255))
        ic.fill(sc, (150, 150, 140), noise=8, seed=12)
        for y in range(10, 26, 4):
            ic.line([(9, y), (16, y + 2), (23, y)], (110, 110, 100), sc)
    elif i == "drift_light_shard":
        sh = M(lambda d: d.polygon([(6, 26), (22, 5), (27, 8), (11, 28)], fill=255))
        ic.fill(sh, (240, 240, 210), light=0.5, noise=3, seed=13)
        ic.line([(8, 26), (24, 6)], (255, 255, 255), sh)
        ic.line([(10, 27), (26, 8)], (250, 220, 140), sh)
    elif i == "drift_wall_shard":
        sh = M(lambda d: d.polygon([(4, 12), (14, 5), (28, 8), (26, 26), (8, 27)], fill=255))
        ic.fill(sh, (90, 120, 150), noise=7, seed=14)
        for y in (13, 19):
            ic.line([(6, y), (27, y)], (60, 84, 110), sh)
        for x in (11, 19):
            ic.line([(x, 8), (x, 13)], (60, 84, 110), sh)
            ic.line([(x + 4, 13), (x + 4, 19)], (60, 84, 110), sh)
        ic.line([(9, 23), (13, 21), (17, 23), (21, 21), (25, 23)], (170, 220, 255), sh)
    return ic


def plate(ic, col=(230, 230, 236), y=22, w=13):
    p = ic.mask(lambda d: d.ellipse((16 - w, y - 4, 16 + w, y + 5), fill=255))
    ic.fill(p, col, light=0.35, noise=3, seed=y)
    inner = ic.mask(lambda d: d.ellipse((16 - w + 3, y - 3, 16 + w - 3, y + 3), fill=255))
    ic.fill(inner & p, shade(col, 0.92), light=0.1, dark=0.1, noise=2, seed=y + 1)


def bowl(ic, col, soup, y=14):
    b = ic.mask(lambda d: d.chord((4, y - 8, 28, y + 14), 0, 180, fill=255))
    ic.fill(b, col, light=0.3, noise=4, seed=y)
    s = ic.mask(lambda d: d.ellipse((5, y - 3, 27, y + 4), fill=255))
    ic.fill(s, soup, light=0.35, noise=4, seed=y + 2)
    return s


def paint_food(f):
    ic = Icon(GLOW[f["grade"]])
    M = ic.mask
    i = f["id"]
    rnd = random.Random(seed_of(i) & 0xFFFF)
    if i == "food_grilled_fish":
        plate(ic)
        fish = M(lambda d: d.ellipse((7, 13, 24, 21), fill=255))
        ic.fill(fish, (196, 140, 70), noise=6, seed=1)
        ic.fill(M(lambda d: d.polygon([(8, 17), (3, 13), (3, 21)], fill=255)), (170, 110, 50), noise=4, seed=2)
        for x in range(11, 22, 3):
            ic.line([(x, 14), (x - 2, 20)], (90, 50, 26), fish)
        ic.put(21, 16, (30, 20, 20))
    elif i == "food_fish_soup":
        s = bowl(ic, (220, 214, 200), (230, 220, 170))
        for (x, y) in ((11, 13), (17, 12), (21, 14)):
            ic.put(x, y, (240, 150, 110))
        ic.put(14, 15, (120, 170, 80))
        ic.put(20, 12, (120, 170, 80))
    elif i == "food_mushroom_stew":
        bowl(ic, (150, 100, 60), (150, 96, 56))
        for (x, y) in ((11, 12), (18, 13), (22, 11)):
            cap = M(lambda d, x=x, y=y: d.chord((x - 3, y - 3, x + 3, y + 2), 180, 360, fill=255))
            ic.fill(cap, (200, 160, 110), noise=4, seed=x)
    elif i == "food_spicy_stew":
        bowl(ic, (60, 56, 60), (210, 60, 36))
        for (x, y) in ((10, 13), (16, 12), (21, 14), (13, 15)):
            ic.put(x, y, (255, 160, 60) if (x + y) % 2 else (120, 180, 80))
    elif i == "food_sashimi":
        plate(ic, (60, 70, 90))
        for k in range(4):
            sl = M(lambda d, k=k: d.rounded_rectangle((6 + k * 5, 15, 11 + k * 5, 22), radius=2, fill=255))
            ic.fill(sl, (240, 130, 120) if k % 2 == 0 else (245, 235, 225), light=0.35, noise=3, seed=k)
        ic.fill(M(lambda d: d.ellipse((23, 13, 28, 17), fill=255)), (120, 190, 90), noise=3, seed=9)
    elif i == "food_honey_salmon":
        plate(ic)
        fl = M(lambda d: d.rounded_rectangle((7, 12, 25, 21), radius=3, fill=255))
        ic.fill(fl, (246, 140, 90), light=0.35, noise=4, seed=1)
        for x in range(9, 24, 3):
            ic.line([(x, 13), (x + 2, 20)], (255, 200, 170), fl)
        ic.line([(8, 11), (13, 14), (18, 11), (24, 14)], (250, 200, 60))
        ic.put(14, 15, (255, 220, 90))
    elif i == "food_seafood_pot":
        bowl(ic, (70, 70, 80), (220, 120, 70))
        shrimp = M(lambda d: d.arc((8, 8, 16, 16), 200, 360, fill=255, width=2))
        ic.fill(shrimp, (250, 140, 100), noise=3, seed=1)
        clam = M(lambda d: d.chord((17, 8, 25, 15), 180, 360, fill=255))
        ic.fill(clam, (200, 180, 160), noise=3, seed=2)
    elif i == "food_frost_salad":
        bowl(ic, (190, 226, 250), (170, 230, 140))
        for (x, y) in ((10, 12), (15, 11), (21, 12), (18, 14)):
            ic.put(x, y, (240, 250, 255))
            ic.put(x + 1, y - 1, (200, 240, 255))
    elif i == "food_lava_skewer":
        ic.line([(4, 28), (28, 4)], (150, 110, 70))
        for k, (x, y) in enumerate(((10, 22), (16, 16), (22, 10))):
            ch = M(lambda d, x=x, y=y: d.rounded_rectangle((x - 3, y - 3, x + 3, y + 3), radius=1, fill=255))
            ic.fill(ch, (200, 60, 30) if k != 1 else (120, 60, 40), light=0.4, noise=5, seed=k)
            ic.put(x, y - 1, (255, 200, 80))
    elif i == "food_thunder_bowl":
        bowl(ic, (40, 46, 80), (245, 242, 230))
        ic.line([(11, 10), (15, 13), (13, 14), (19, 17)], (255, 220, 60))
        ic.put(21, 12, (255, 240, 140))
    elif i == "food_star_platter":
        plate(ic, (40, 44, 80))
        pts = []
        for k in range(10):
            a = -math.pi / 2 + k * math.pi / 5
            rr = 6 if k % 2 == 0 else 2.5
            pts.append((16 + math.cos(a) * rr, 17 + math.sin(a) * rr))
        star = M(lambda d: d.polygon(pts, fill=255))
        ic.fill(star, (255, 224, 110), light=0.45, noise=3, seed=4)
        for (x, y) in ((8, 15), (24, 14), (22, 21)):
            ic.put(x, y, (220, 230, 255))
    elif i == "food_world_feast":
        plate(ic, (210, 180, 110), y=23, w=14)
        roast = M(lambda d: d.ellipse((8, 10, 24, 22), fill=255))
        ic.fill(roast, (196, 110, 60), light=0.35, noise=6, seed=1)
        for (x, y) in ((6, 18), (26, 17), (16, 8)):
            leaf = M(lambda d, x=x, y=y: d.ellipse((x - 3, y - 2, x + 3, y + 2), fill=255))
            ic.fill(leaf, (110, 190, 90), noise=4, seed=x)
        for (x, y) in ((12, 13), (18, 12), (15, 17)):
            ic.put(x, y, (255, 220, 110))
    return ic


def paint_net():
    ic = Icon((90, 220, 120))
    M = ic.mask
    net = set()
    for k in range(5, 28, 5):
        net |= M(lambda d, k=k: d.line([(k, 4), (k - 3, 28)], fill=255, width=1))
        net |= M(lambda d, k=k: d.line([(3, k), (28, k - 2)], fill=255, width=1))
    rim = M(lambda d: d.ellipse((2, 2, 29, 29), fill=255)) - M(lambda d: d.ellipse((4, 4, 27, 27), fill=255))
    clip = M(lambda d: d.ellipse((3, 3, 28, 28), fill=255))
    ic.fill(net & clip, (70, 170, 90), light=0.35, noise=4, seed=1)
    ic.fill(rim, (200, 160, 60), light=0.4, noise=3, seed=2)
    for (x, y) in ((10, 10), (20, 9), (15, 18), (23, 21), (8, 22)):
        ic.put(x, y, (180, 255, 200))
    return ic


# ------------------------------------------------------------------ 낚싯대 · 찌

ROD = {
    "rod_wood": ((140, 96, 56), (90, 60, 34), (200, 200, 200), None),
    "rod_silver": ((200, 210, 224), (120, 130, 150), (230, 236, 250), (110, 160, 255)),
    "rod_gold": ((236, 190, 70), (170, 120, 30), (255, 240, 180), (255, 220, 110)),
    "rod_rune": ((70, 60, 90), (40, 34, 56), (200, 240, 255), (110, 230, 255)),
    "rod_worldtree": ((110, 170, 80), (70, 110, 50), (255, 240, 170), (255, 220, 90)),
}


def paint_rod(rid, cast):
    col, dk, line, glow = ROD[rid]
    im = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    p = im.load()

    def put(x, y, c):
        if 0 <= x < N and 0 <= y < N:
            p[x, y] = (*c, 255)

    # 손잡이 (왼쪽 아래) → 끝 (오른쪽 위) — 굵은 아래 · 가는 끝
    for t in range(0, 27):
        x, y = 3 + t, 28 - t
        put(x, y, col)
        if t < 9:
            put(x + 1, y, dk)
            put(x, y - 1, shade(col, 1.2))
    # 손잡이 감은 띠
    for t in (2, 4, 6):
        put(3 + t, 28 - t, dk)
        put(4 + t, 28 - t, shade(dk, 0.7))
    # 릴
    for (dx, dy) in ((0, 0), (1, 0), (0, 1), (1, 1), (-1, 0), (0, -1), (2, 1), (1, 2)):
        put(11 + dx, 22 + dy, line if (dx, dy) in ((0, 0), (1, 1)) else (60, 60, 70))
    # 룬 · 세계수 · 금 · 은: 빛 무늬 (마디)
    if glow:
        for t in (12, 17, 22):
            put(3 + t, 28 - t, glow)
        if rid == "rod_worldtree":
            for (x, y) in ((17, 9), (23, 4), (15, 12)):
                put(x, y, (130, 210, 90))
                put(x + 1, y, (100, 180, 70))
    # 끝 고리 · 줄
    put(29, 2, line)
    if not cast:
        for y in range(3, 20):
            put(29, y, line)
        put(28, 20, (230, 60, 60))
        put(29, 20, (230, 60, 60))
        put(28, 21, (250, 250, 250))
        put(29, 21, (250, 250, 250))
    # 테두리 (진한 바깥 선 — 아이템처럼)
    out = im.copy()
    po = out.load()
    for y in range(N):
        for x in range(N):
            if p[x, y][3] == 0:
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    q = (x + dx, y + dy)
                    if 0 <= q[0] < N and 0 <= q[1] < N and p[q[0], q[1]][3] > 0:
                        po[x, y] = OUT_DARK
                        break
    return out


def bobber():
    """찌 (바닐라 fishing_hook 자리 — 8 × 8): 흰 위 · 빨강 아래 · 금 테 · 빛"""
    im = Image.new("RGBA", (8, 8), (0, 0, 0, 0))
    p = im.load()
    for y in range(8):
        for x in range(8):
            d = math.hypot(x + 0.5 - 4, y + 0.5 - 4.2)
            if d < 3.4:
                c = (250, 250, 246) if y < 4 else (226, 54, 50)
                if 3.6 <= y + 0.5 <= 4.6:
                    c = (240, 196, 70)
                if x <= 2 and y <= 2:
                    c = (255, 255, 255)
                p[x, y] = (*c, 255)
            elif d < 4.1:
                p[x, y] = (30, 20, 24, 255)
    p[4, 0] = (240, 196, 70, 255)
    return im


# ------------------------------------------------------------------ 그림자 · 섬 표

def silhouette(img):
    out = Image.new("RGBA", img.size, (0, 0, 0, 0))
    p, po = img.load(), out.load()
    for y in range(img.size[1]):
        for x in range(img.size[0]):
            r, g, b, a = p[x, y]
            if a < 200:
                continue
            if (r, g, b) == OUT_DARK[:3]:
                po[x, y] = (88, 96, 124, 255)
            else:
                po[x, y] = (34, 38, 54, 255)
    return out


def region_badge(rgb, legend=False):
    ic = Icon(rgb)
    M = ic.mask
    sea = M(lambda d: d.ellipse((3, 3, 28, 28), fill=255))
    ic.fill(sea, (40, 90, 150) if not legend else (40, 40, 60), light=0.2, noise=3, seed=1)
    if legend:
        star = M(lambda d: d.polygon([(16, 5), (19, 13), (27, 13), (21, 18), (23, 26), (16, 21), (9, 26), (11, 18), (5, 13), (13, 13)], fill=255))
        ic.fill(star, (255, 210, 80), light=0.45, noise=3, seed=2)
    else:
        land = M(lambda d: d.polygon([(8, 19), (11, 12), (17, 9), (23, 12), (25, 19), (19, 23), (12, 23)], fill=255))
        ic.fill(land, rgb, light=0.4, noise=5, seed=3)
        ic.put(17, 14, mix(rgb, WHITE, 0.6))
    return ic


# ------------------------------------------------------------------ 쓰기

def item(name, model_parent="minecraft:item/generated"):
    write_json(os.path.join(MODELS, name + ".json"), {"parent": model_parent, "textures": {"layer0": "rpg:item/leisure/" + name}})
    write_json(os.path.join(ITEMS, name + ".json"), {"model": {"type": "minecraft:model", "model": "rpg:item/leisure/" + name}})


def save(name, im):
    os.makedirs(TEX, exist_ok=True)
    im.save(os.path.join(TEX, name + ".png"))


def main():
    d = json.load(open(DATA, encoding="utf-8"))
    os.makedirs(TEX, exist_ok=True)
    keep = set()
    preview = []
    for f in d["fish"]:
        ic = paint_fish(f)
        avoid = cells_of(ic)
        img = ic.render(sparkles(SPARK[f["grade"]] + (3 if f.get("legend") else 0), seed_of(f["id"]) & 0xFFF, avoid))
        save(f["id"], img)
        item(f["id"])
        save("dim_" + f["id"], silhouette(ic.render()))
        item("dim_" + f["id"])
        keep |= {f["id"], "dim_" + f["id"]}
        preview.append(img)
    for g in d["gather"]:
        ic = paint_gather(g)
        img = ic.render(sparkles(SPARK[g["grade"]], seed_of(g["id"]) & 0xFFF, cells_of(ic)))
        save(g["id"], img)
        item(g["id"])
        save("dim_" + g["id"], silhouette(ic.render()))
        item("dim_" + g["id"])
        nd = paint_gather(g, node=True)
        # 채집 지점: 빛 바탕 없이 (땅에서 솟은 모습)
        nd.glow = (0, 0, 0)
        node = nd.render()
        np_ = node.load()
        for y in range(N):
            for x in range(N):
                if np_[x, y][3] < 200:
                    np_[x, y] = (0, 0, 0, 0)
        save("node_" + g["id"], node)
        item("node_" + g["id"])
        keep |= {g["id"], "dim_" + g["id"], "node_" + g["id"]}
        preview.append(img)
    for x in d["drifts"]:
        ic = paint_drift(x)
        img = ic.render(sparkles(SPARK[x["grade"]], seed_of(x["id"]) & 0xFFF, cells_of(ic)))
        save(x["id"], img)
        item(x["id"])
        save("dim_" + x["id"], silhouette(ic.render()))
        item("dim_" + x["id"])
        keep |= {x["id"], "dim_" + x["id"]}
        preview.append(img)
    for f in d["foods"]:
        ic = paint_food(f)
        img = ic.render(sparkles(SPARK[f["grade"]], seed_of(f["id"]) & 0xFFF, cells_of(ic)))
        save(f["id"], img)
        item(f["id"])
        save("dim_" + f["id"], silhouette(ic.render()))
        item("dim_" + f["id"])
        keep |= {f["id"], "dim_" + f["id"]}
        preview.append(img)
    net = paint_net()
    save("loki_net", net.render(sparkles(4, 77, cells_of(net), (190, 255, 210))))
    item("loki_net")
    keep.add("loki_net")
    for r in d["regions"]:
        save("region_" + r["id"], region_badge(hx(r["color"])).render())
        item("region_" + r["id"])
        keep.add("region_" + r["id"])
    save("region_legend", region_badge((255, 210, 80), legend=True).render(sparkles(3, 5, set())))
    item("region_legend")
    keep.add("region_legend")
    for rid in ROD:
        save(rid, paint_rod(rid, False))
        save(rid + "_cast", paint_rod(rid, True))
        for nm in (rid, rid + "_cast"):
            write_json(os.path.join(MODELS, nm + ".json"), {"parent": "minecraft:item/handheld_rod", "textures": {"layer0": "rpg:item/leisure/" + nm}})
        write_json(os.path.join(ITEMS, rid + ".json"), {"model": {
            "type": "minecraft:condition", "property": "minecraft:fishing_rod/cast",
            "on_false": {"type": "minecraft:model", "model": "rpg:item/leisure/" + rid},
            "on_true": {"type": "minecraft:model", "model": "rpg:item/leisure/" + rid + "_cast"}}})
        keep |= {rid, rid + "_cast"}
        preview.append(paint_rod(rid, False))
    hook = os.path.join(ASSETS, "minecraft", "textures", "entity", "fishing_hook.png")
    os.makedirs(os.path.dirname(hook), exist_ok=True)
    bobber().save(hook)
    # 지난 그림 지우기 (이번에 만든 것만 남김)
    for folder, ext in ((TEX, ".png"), (MODELS, ".json"), (ITEMS, ".json")):
        for fn in os.listdir(folder):
            if fn.endswith(ext) and fn[: -len(ext)] not in keep:
                os.remove(os.path.join(folder, fn))
    print("leisure icons:", len(keep))
    if "--preview" in sys.argv:
        out = sys.argv[sys.argv.index("--preview") + 1]
        cols = 16
        rows = (len(preview) + cols - 1) // cols
        sheet = Image.new("RGBA", (cols * 34, rows * 34), (52, 54, 66, 255))
        for i, im in enumerate(preview):
            sheet.alpha_composite(im, ((i % cols) * 34 + 1, (i // cols) * 34 + 1))
        sheet.resize((sheet.size[0] * 2, sheet.size[1] * 2), Image.NEAREST).save(out)
        print("preview", out)


if __name__ == "__main__":
    main()
