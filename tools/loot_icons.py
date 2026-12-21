#!/usr/bin/env python3
"""9단계 새 몬스터 전리품 아이콘 (32×32 — 애드온 전리품 아이콘처럼: 둥근 빛 바탕 · 진한 테두리 · 왼쪽 위 빛 · 반짝임).

tools/loot_icons.py
- src/main/resources/assets/rpg/textures/item/material/loot_<키>.png
- src/main/resources/assets/rpg/items/loot_<키>.json · models/item/loot_<키>.json (generated)
- src/main/resources/assets/mmorpg/materials.json 에 이름 (색 + "(전리품)") 더함
키 · 이름 · 색은 규칙 덧붙임 (core/src/main/resources/mmorpg/rules_more.json MONSTER_DROPS).
"""
import json
import math
import os
import random

from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "src", "main", "resources", "assets")
MORE = os.path.join(ROOT, "core", "src", "main", "resources", "mmorpg", "rules_more.json")
N = 32
OUT_DARK = (24, 18, 26, 255)


def clamp(v):
    return max(0, min(255, int(round(v))))


def mix(a, b, t):
    return tuple(clamp(a[i] + (b[i] - a[i]) * t) for i in range(3))


def shade(c, k):
    return tuple(clamp(x * k) for x in c[:3])


class Icon:
    def __init__(self, glow):
        self.px = [[None] * N for _ in range(N)]  # 칸마다 (색, 층)
        self.glow = glow

    def mask(self, draw_fn):
        """그리는 함수 (ImageDraw) 로 32×32 가림 — 칠한 칸 집합"""
        im = Image.new("L", (N, N), 0)
        draw_fn(ImageDraw.Draw(im))
        p = im.load()
        return {(x, y) for y in range(N) for x in range(N) if p[x, y] > 127}

    def fill(self, cells, base, light=0.28, dark=0.32, grad=0.18, noise=6, seed=1):
        """칸들을 칠함: 아래로 갈수록 어둡게, 왼쪽 위 가장자리는 밝게 · 오른쪽 아래 가장자리는 어둡게, 약한 얼룩"""
        rnd = random.Random(seed)
        if not cells:
            return
        ys = [y for _, y in cells]
        y0, y1 = min(ys), max(ys)
        for (x, y) in cells:
            t = (y - y0) / max(1, y1 - y0)
            c = shade(base, 1 + grad * (0.5 - t))
            ul = (x - 1, y) not in cells or (x, y - 1) not in cells
            dr = (x + 1, y) not in cells or (x, y + 1) not in cells
            if ul and not dr:
                c = mix(c, (255, 255, 255), light)
            elif dr and not ul:
                c = shade(c, 1 - dark)
            n = rnd.randint(-noise, noise)
            c = tuple(clamp(v + n) for v in c)
            self.px[y][x] = c

    def put(self, x, y, c):
        if 0 <= x < N and 0 <= y < N:
            self.px[y][x] = c[:3]

    def line(self, pts, c, cells=None):
        """점들을 잇는 1칸 선 (cells 가 있으면 그 안에서만)"""
        for (xa, ya), (xb, yb) in zip(pts, pts[1:]):
            n = max(abs(xb - xa), abs(yb - ya), 1)
            for i in range(n + 1):
                x = round(xa + (xb - xa) * i / n)
                y = round(ya + (yb - ya) * i / n)
                if cells is None or (x, y) in cells:
                    self.put(x, y, c)

    def render(self, sparkles=()):
        im = Image.new("RGBA", (N, N), (0, 0, 0, 0))
        p = im.load()
        # 빛 바탕 (둥근, 가운데 진하게)
        g = self.glow
        for y in range(N):
            for x in range(N):
                d = math.hypot(x + 0.5 - 16, y + 0.5 - 16) / 15.5
                if d < 1:
                    a = (1 - d) ** 1.6 * 120
                    p[x, y] = (*mix((40, 36, 48), g, 0.55), clamp(a))
        filled = {(x, y) for y in range(N) for x in range(N) if self.px[y][x] is not None}
        # 바깥 테두리
        for (x, y) in list(filled):
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                q = (x + dx, y + dy)
                if q not in filled and 0 <= q[0] < N and 0 <= q[1] < N:
                    p[q[0], q[1]] = OUT_DARK
        for (x, y) in filled:
            p[x, y] = (*self.px[y][x], 255)
        for (x, y, c) in sparkles:
            p[x, y] = (*c, 255)
        return im


def nisse(ic):
    # 빨간 뜨개 모자: 휜 원뿔 + 흰 털 테 + 끝의 방울
    cone = ic.mask(lambda d: d.polygon([(7, 24), (25, 24), (20, 13), (15, 6), (9, 3), (12, 10), (10, 17)], fill=255))
    ic.fill(cone, (205, 45, 40), seed=2)
    for y in range(6, 24, 3):  # 뜨개 줄
        ic.line([(8, y + 1), (24, y + 1)], (165, 30, 30), cone)
    brim = ic.mask(lambda d: d.rounded_rectangle((5, 22, 27, 27), radius=2, fill=255))
    ic.fill(brim, (236, 232, 222), light=0.2, dark=0.25, noise=10, seed=3)
    bob = ic.mask(lambda d: d.ellipse((5, 1, 11, 7), fill=255))
    ic.fill(bob, (240, 236, 228), noise=8, seed=4)
    return [(26, 7, (255, 220, 200)), (4, 15, (255, 200, 190))]


def boar(ic):
    # 휜 엄니 (상아) + 뿌리 (갈색)
    tusk = ic.mask(lambda d: d.polygon([(9, 26), (14, 27), (17, 21), (22, 14), (25, 6), (26, 3), (23, 6), (18, 12), (12, 18)], fill=255))
    ic.fill(tusk, (238, 226, 196), seed=5)
    ic.line([(13, 23), (18, 17), (22, 11), (24, 6)], (255, 250, 236), tusk)
    root = ic.mask(lambda d: d.polygon([(6, 24), (14, 22), (16, 27), (9, 30), (5, 28)], fill=255))
    ic.fill(root, (122, 78, 46), noise=10, seed=6)
    return [(27, 10, (255, 245, 220)), (5, 18, (255, 240, 210))]


def bandit(ic):
    # 2026-12-21 도적의 낡은 두건: 접힌 녹갈색 두건 (둥근 머리 · 늘어진 끝) + 해진 가장자리 + 붉은 목도리 한 줄
    hood = ic.mask(lambda d: d.polygon([(6, 25), (7, 14), (11, 7), (17, 5), (23, 8), (26, 15), (26, 25), (21, 22), (16, 24), (11, 22)], fill=255))
    ic.fill(hood, (92, 98, 62), noise=9, seed=31)
    inner = ic.mask(lambda d: d.polygon([(10, 22), (11, 14), (15, 10), (20, 11), (22, 16), (21, 21), (16, 20)], fill=255))
    ic.fill(inner, (44, 46, 30), light=0.05, dark=0.2, noise=5, seed=32)
    tail = ic.mask(lambda d: d.polygon([(24, 20), (29, 24), (28, 29), (24, 27), (22, 23)], fill=255))
    ic.fill(tail, (78, 84, 52), noise=9, seed=33)
    scarf = ic.mask(lambda d: d.polygon([(5, 24), (27, 24), (27, 28), (16, 30), (5, 28)], fill=255))
    ic.fill(scarf, (150, 48, 38), noise=8, seed=34)
    for x in range(6, 27, 3):  # 해진 올
        ic.put(x, 28 + (x % 2), (110, 32, 26))
    ic.line([(8, 15), (12, 9), (17, 7)], (140, 148, 100), hood)
    return [(27, 6, (236, 240, 200)), (4, 12, (220, 226, 180))]


def bandit_desert(ic):
    # 2026-12-21 모래 도적의 붉은 베일: 늘어진 검붉은 천 + 금빛 테 + 작은 동전 장식
    veil = ic.mask(lambda d: d.polygon([(5, 8), (27, 8), (26, 18), (22, 25), (16, 29), (10, 25), (6, 18)], fill=255))
    ic.fill(veil, (150, 44, 36), noise=8, seed=41)
    for y in range(11, 27, 4):  # 천 주름
        ic.line([(8, y), (16, y + 2), (24, y)], (112, 30, 24), veil)
    band = ic.mask(lambda d: d.rounded_rectangle((4, 5, 28, 9), radius=1, fill=255))
    ic.fill(band, (220, 172, 74), light=0.35, noise=5, seed=42)
    for x in (8, 13, 19, 24):
        coin = ic.mask(lambda d, x=x: d.ellipse((x - 1, 9, x + 2, 12), fill=255))
        ic.fill(coin, (240, 200, 96), light=0.4, noise=4, seed=43 + x)
    return [(27, 4, (255, 236, 180)), (16, 30, (255, 200, 170)), (3, 14, (255, 220, 190))]


def sand_scorpion(ic):
    # 마디진 꼬리 독침 (호박색) + 끝의 초록 독 방울
    segs = [(8, 27, 13, 22), (11, 21, 16, 16), (15, 15, 20, 11), (19, 11, 24, 8)]
    for i, (a, b, c, e) in enumerate(segs):
        m = ic.mask(lambda d, a=a, b=b, c=c, e=e: d.ellipse((min(a, c) - 1, min(b, e) - 1, max(a, c) + 2, max(b, e) + 2), fill=255))
        ic.fill(m, (214, 160, 72), seed=10 + i)
    sting = ic.mask(lambda d: d.polygon([(22, 9), (26, 6), (27, 2), (28, 9), (25, 12)], fill=255))
    ic.fill(sting, (92, 60, 32), seed=20)
    drop = ic.mask(lambda d: d.ellipse((24, 11, 29, 17), fill=255))
    ic.fill(drop, (120, 235, 80), light=0.45, dark=0.2, noise=4, seed=21)
    ic.put(25, 12, (230, 255, 210))
    return [(6, 12, (230, 255, 190)), (29, 22, (200, 255, 170))]


def crab(ic):
    # 집게발: 굵은 손 + 위 · 아래 집게 (끝이 밝음)
    hand = ic.mask(lambda d: d.ellipse((5, 13, 21, 28), fill=255))
    ic.fill(hand, (214, 78, 52), seed=30)
    top = ic.mask(lambda d: d.polygon([(16, 15), (21, 9), (27, 5), (29, 8), (25, 13), (20, 18)], fill=255))
    ic.fill(top, (226, 92, 60), seed=31)
    low = ic.mask(lambda d: d.polygon([(18, 21), (24, 18), (29, 17), (28, 20), (22, 24)], fill=255))
    ic.fill(low, (200, 70, 48), seed=32)
    for (x, y) in ((27, 6), (28, 7), (28, 18), (27, 19)):
        ic.put(x, y, (255, 214, 170))
    for (x, y) in ((9, 18), (12, 16), (10, 22), (14, 20)):  # 돌기
        ic.put(x, y, (246, 150, 110))
    return [(4, 8, (255, 220, 200)), (29, 26, (255, 210, 190))]


def worm_larva(ic):
    # 둥글게 말린 허물: 마디 (밝은 크림 · 반투명 느낌 — 안쪽이 밝음)
    ring = ic.mask(lambda d: (d.ellipse((4, 6, 28, 28), fill=255), d.ellipse((12, 13, 21, 22), fill=0)))
    ic.fill(ring, (232, 210, 150), light=0.35, dark=0.25, noise=8, seed=40)
    cx, cy = 16, 17
    for k in range(10):  # 마디 줄
        a = k / 10 * math.tau
        ic.line([(round(cx + math.cos(a) * 5), round(cy + math.sin(a) * 5)), (round(cx + math.cos(a) * 11), round(cy + math.sin(a) * 11))], (196, 168, 104), ring)
    head = ic.mask(lambda d: d.ellipse((20, 3, 28, 11), fill=255))
    ic.fill(head, (240, 222, 168), seed=41)
    ic.put(25, 6, (90, 60, 40))
    return [(4, 4, (255, 245, 210)), (28, 26, (255, 240, 200))]


def grendel(ic):
    # 갈고리 발톱: 검푸른 회색, 젖은 빛 (가는 밝은 줄)
    claw = ic.mask(lambda d: d.polygon([(8, 28), (13, 28), (16, 22), (21, 15), (25, 10), (27, 5), (24, 2), (25, 6), (20, 11), (13, 18), (9, 23)], fill=255))
    ic.fill(claw, (74, 80, 86), light=0.3, dark=0.35, seed=50)
    ic.line([(12, 24), (17, 18), (22, 12), (24, 7)], (170, 200, 205), claw)
    base = ic.mask(lambda d: d.ellipse((4, 22, 15, 31), fill=255))
    ic.fill(base, (104, 124, 98), noise=10, seed=51)
    return [(27, 13, (190, 230, 220)), (5, 14, (180, 220, 210))]


def frost_wolf(ic):
    # 은빛 가죽 (굴론 털가죽 모양 — 네 귀퉁이) + 서리 반짝임
    pelt = ic.mask(lambda d: d.polygon([(6, 7), (11, 9), (16, 6), (21, 9), (26, 7), (24, 14), (27, 20), (24, 25), (21, 23), (16, 27), (11, 23), (8, 25), (5, 20), (8, 14)], fill=255))
    ic.fill(pelt, (176, 200, 220), light=0.35, dark=0.3, noise=10, seed=60)
    mid = ic.mask(lambda d: d.ellipse((11, 11, 21, 22), fill=255))
    ic.fill({c for c in mid if c in pelt}, (214, 232, 246), light=0.2, dark=0.15, noise=8, seed=61)
    for (x, y) in ((9, 12), (14, 9), (22, 12), (19, 20), (12, 20), (24, 18)):
        ic.put(x, y, (240, 250, 255))
    return [(4, 4, (220, 245, 255)), (28, 28, (200, 240, 255)), (27, 4, (230, 250, 255))]


def frost_giant(ic):
    # 빛나는 얼음 심장 (깎은 보석): 바깥 진한 파랑 → 가운데 밝은 빛
    gem = ic.mask(lambda d: d.polygon([(16, 3), (25, 10), (25, 20), (16, 29), (7, 20), (7, 10)], fill=255))
    ic.fill(gem, (60, 150, 225), light=0.4, dark=0.35, noise=4, seed=70)
    core = ic.mask(lambda d: d.polygon([(16, 9), (21, 13), (21, 18), (16, 23), (11, 18), (11, 13)], fill=255))
    ic.fill(core, (170, 235, 255), light=0.3, dark=0.2, noise=3, seed=71)
    ic.line([(16, 3), (16, 9)], (150, 220, 255), gem)
    ic.line([(7, 10), (11, 13)], (110, 190, 245), gem)
    ic.line([(25, 10), (21, 13)], (40, 110, 190), gem)
    ic.line([(16, 29), (16, 23)], (36, 100, 180), gem)
    ic.put(15, 12, (255, 255, 255))
    ic.put(14, 13, (240, 252, 255))
    return [(4, 6, (210, 245, 255)), (28, 24, (200, 240, 255)), (27, 5, (230, 250, 255))]


# ---------------------------------------------------------------- 0.32.0 공허 몬스터 전리품 (검보라 · 분홍 발광)

VOID_DARK = (44, 32, 74)
VOID_PINK = (255, 92, 222)
VOID_LIGHT = (255, 214, 250)


def void_leaper(ic):
    # 공허 독주머니: 둥근 분홍 주머니 (안쪽이 밝음 · 빛 핏줄) + 위의 검보라 갑각 마개
    sac = ic.mask(lambda d: d.ellipse((6, 8, 26, 29), fill=255))
    ic.fill(sac, (214, 64, 190), light=0.35, dark=0.3, noise=6, seed=80)
    inner = ic.mask(lambda d: d.ellipse((11, 13, 21, 24), fill=255))
    ic.fill(inner, (255, 140, 236), light=0.25, dark=0.1, noise=4, seed=81)
    for pts in (((9, 18), (12, 15), (15, 16)), ((22, 14), (20, 18), (23, 22)), ((13, 26), (16, 23), (19, 26))):
        ic.line(list(pts), VOID_LIGHT, sac)
    cap = ic.mask(lambda d: d.polygon([(10, 9), (14, 4), (18, 4), (22, 9), (19, 11), (13, 11)], fill=255))
    ic.fill(cap, VOID_DARK, light=0.3, dark=0.35, noise=5, seed=82)
    ic.put(16, 5, (180, 110, 255))
    ic.put(14, 15, (255, 255, 255))
    return [(4, 6, VOID_LIGHT), (28, 20, (255, 170, 240)), (27, 4, (255, 220, 250))]


def void_stalker(ic):
    # 균열 칼날: 휘어진 연보라 뼈 칼날 · 분홍 빛 날 · 아래 검보라 손잡이 마디
    blade = ic.mask(lambda d: d.polygon([(9, 26), (12, 27), (16, 21), (21, 14), (25, 8), (27, 3), (24, 5), (19, 10), (13, 17), (9, 22)], fill=255))
    ic.fill(blade, (214, 205, 238), light=0.3, dark=0.3, noise=5, seed=90)
    ic.line([(10, 23), (14, 18), (19, 12), (23, 7), (26, 4)], VOID_PINK, blade)
    ic.line([(11, 24), (15, 19)], (255, 170, 240), blade)
    base = ic.mask(lambda d: d.polygon([(5, 25), (11, 22), (14, 27), (9, 31), (4, 29)], fill=255))
    ic.fill(base, VOID_DARK, noise=6, seed=91)
    ic.put(8, 27, VOID_PINK)
    return [(27, 12, VOID_LIGHT), (5, 13, (230, 190, 255))]


def void_jelly(ic):
    # 공허 핵: 빛나는 분홍 구슬 (가운데 흰 빛) · 둘레를 도는 검보라 고리 조각
    ring = ic.mask(lambda d: (d.ellipse((3, 9, 29, 23), fill=255), d.ellipse((6, 11, 26, 21), fill=0)))
    ic.fill(ring, VOID_DARK, light=0.35, dark=0.3, noise=5, seed=100)
    orb = ic.mask(lambda d: d.ellipse((9, 6, 23, 26), fill=255))
    ic.fill(orb, (238, 74, 214), light=0.4, dark=0.3, noise=5, seed=101)
    mid = ic.mask(lambda d: d.ellipse((12, 10, 20, 21), fill=255))
    ic.fill(mid, (255, 160, 240), light=0.2, dark=0.1, noise=3, seed=102)
    core = ic.mask(lambda d: d.ellipse((14, 13, 18, 18), fill=255))
    ic.fill(core, (255, 238, 252), light=0.1, dark=0.05, noise=2, seed=103)
    # 고리 앞쪽 (구슬 아래를 지남)
    front = ic.mask(lambda d: (d.ellipse((3, 9, 29, 23), fill=255), d.ellipse((6, 11, 26, 21), fill=0), d.rectangle((0, 0, 31, 16), fill=0)))
    ic.fill(front, (70, 50, 112), light=0.3, dark=0.3, noise=4, seed=104)
    return [(5, 5, VOID_LIGHT), (27, 26, (255, 180, 245)), (26, 4, (255, 230, 252))]


def void_borer(ic):
    # 굴착자의 턱: 세 갈래 뾰족한 연보라 턱 (드릴 끝) · 분홍 빛 안쪽 · 검보라 뿌리
    root = ic.mask(lambda d: d.ellipse((5, 18, 19, 30), fill=255))
    ic.fill(root, VOID_DARK, noise=6, seed=110)
    for i, poly in enumerate(([(10, 20), (13, 18), (18, 9), (21, 3), (16, 8), (11, 15)],
                              [(13, 22), (16, 21), (23, 14), (29, 10), (22, 12), (15, 18)],
                              [(9, 21), (11, 18), (8, 11), (6, 4), (5, 10), (6, 17)])):
        m = ic.mask(lambda d, p=poly: d.polygon(p, fill=255))
        ic.fill(m, (206, 196, 234), light=0.3, dark=0.32, noise=5, seed=111 + i)
    ic.line([(14, 16), (18, 9), (20, 5)], VOID_PINK)
    ic.line([(16, 19), (22, 14), (27, 11)], VOID_PINK)
    ic.line([(9, 17), (7, 10)], VOID_PINK)
    ic.put(12, 23, (255, 150, 240))
    return [(27, 4, VOID_LIGHT), (28, 22, (230, 190, 255))]


def void_behemoth(ic):
    # 공허 수정: 검보라 수정 다발 (가운데 큰 것 · 양옆) · 안쪽 분홍 빛 줄 · 위 끝이 밝음
    for i, (poly, base) in enumerate((([(5, 28), (9, 28), (10, 16), (7, 11), (4, 17)], (110, 64, 200)),
                                      ([(21, 28), (26, 28), (28, 18), (25, 12), (21, 18)], (120, 70, 210)),
                                      ([(10, 29), (21, 29), (21, 12), (16, 2), (11, 12)], (142, 82, 236)))):
        m = ic.mask(lambda d, p=poly: d.polygon(p, fill=255))
        ic.fill(m, base, light=0.4, dark=0.35, noise=5, seed=120 + i)
    ic.line([(16, 5), (16, 26)], (220, 170, 255))
    ic.line([(13, 14), (14, 26)], VOID_PINK)
    ic.line([(19, 14), (18, 25)], (200, 110, 255))
    ic.line([(25, 15), (24, 26)], (200, 120, 255))
    ic.line([(7, 14), (7, 26)], (190, 110, 250))
    ic.put(16, 3, (255, 255, 255))
    ic.put(15, 4, (250, 230, 255))
    base = ic.mask(lambda d: d.ellipse((4, 26, 28, 31), fill=255))
    ic.fill(base, (40, 28, 66), noise=4, seed=124)
    return [(4, 6, VOID_LIGHT), (28, 8, (230, 200, 255)), (27, 27, (255, 180, 245))]


# ---------------------------------------------------------------- 2026-12-04 나라 섬 몬스터 전리품 (번개 나라 요괴 · 바위 나라 무게)

def kappa(ic):
    # 갓파의 접시: 비스듬히 본 둥근 접시 (연한 회녹색 테 · 안쪽에 고인 맑은 물 · 물빛 반사)
    rim = ic.mask(lambda d: d.ellipse((3, 9, 29, 25), fill=255))
    ic.fill(rim, (176, 196, 172), light=0.35, dark=0.35, noise=5, seed=130)
    under = ic.mask(lambda d: (d.ellipse((3, 11, 29, 27), fill=255), d.ellipse((3, 9, 29, 25), fill=0)))
    ic.fill(under, (98, 128, 104), light=0.2, dark=0.3, noise=4, seed=131)
    water = ic.mask(lambda d: d.ellipse((7, 12, 25, 22), fill=255))
    ic.fill(water, (64, 170, 220), light=0.3, dark=0.15, grad=0.3, noise=3, seed=132)
    ic.line([(10, 15), (14, 14), (18, 14)], (200, 245, 255), water)
    ic.line([(13, 19), (19, 18)], (140, 215, 250), water)
    ic.put(11, 14, (255, 255, 255))
    # 넘쳐 떨어지는 물방울
    drop = ic.mask(lambda d: d.ellipse((22, 24, 26, 29), fill=255))
    ic.fill(drop, (90, 190, 240), light=0.4, dark=0.2, noise=2, seed=133)
    ic.put(23, 25, (230, 250, 255))
    return [(5, 5, (210, 250, 255)), (27, 6, (190, 240, 255)), (6, 28, (180, 235, 250))]


def kamaitachi(ic):
    # 낫 발톱: 크게 휜 낫 날 (흰 은빛 · 초록 바람 빛 날) · 아래 크림색 털 뭉치 손목
    blade = ic.mask(lambda d: d.polygon([(8, 27), (12, 26), (15, 20), (17, 14), (21, 9), (27, 6), (29, 8), (25, 9), (21, 13), (19, 19), (16, 25), (11, 29)],
                                        fill=255))
    ic.fill(blade, (222, 230, 226), light=0.35, dark=0.3, noise=4, seed=140)
    ic.line([(16, 24), (18, 19), (20, 14), (23, 10), (28, 7)], (120, 255, 190), blade)
    ic.line([(17, 22), (19, 17)], (200, 255, 230), blade)
    fur = ic.mask(lambda d: d.ellipse((3, 21, 15, 31), fill=255))
    ic.fill(fur, (232, 214, 172), light=0.25, dark=0.3, noise=8, seed=141)
    for x, y in ((6, 24), (9, 23), (12, 25), (7, 28), (11, 28)):
        ic.put(x, y, (196, 170, 120))
    # 바람 줄기
    ic.line([(3, 12), (8, 10), (13, 11)], (150, 255, 210))
    ic.line([(5, 16), (10, 15)], (120, 235, 190))
    return [(27, 13, (220, 255, 240)), (4, 6, (200, 255, 230))]


def raiju(ic):
    # 벼락 털: 남빛 털 뭉치 (끝이 금빛) + 가운데를 지나는 지그재그 금빛 번개
    tuft = ic.mask(lambda d: d.polygon([(6, 28), (4, 20), (7, 12), (11, 6), (14, 11), (17, 3), (20, 10), (24, 5), (25, 13), (28, 18), (26, 27), (16, 30)],
                                       fill=255))
    ic.fill(tuft, (58, 62, 140), light=0.35, dark=0.3, noise=7, seed=150)
    for pts in (((11, 7), (12, 12)), ((17, 4), (17, 10)), ((24, 6), (23, 12)), ((5, 19), (8, 18))):
        ic.line(list(pts), (255, 214, 80), tuft)
    ic.line([(19, 6), (14, 14), (19, 15), (12, 26)], (255, 232, 110), tuft)
    ic.line([(20, 7), (15, 14), (20, 16), (13, 26)], (255, 250, 210), tuft)
    ic.put(12, 26, (255, 255, 255))
    return [(4, 5, (255, 240, 160)), (28, 26, (255, 230, 120)), (28, 4, (255, 250, 210))]


def float_ray(ic):
    # 무게 없는 부레: 반투명 하늘빛 공기주머니 (안쪽이 밝음 · 위로 솟는 작은 방울) · 아래 매듭
    sac = ic.mask(lambda d: d.ellipse((6, 5, 26, 25), fill=255))
    ic.fill(sac, (110, 200, 240), light=0.45, dark=0.28, grad=0.25, noise=4, seed=160)
    inner = ic.mask(lambda d: d.ellipse((10, 8, 20, 18), fill=255))
    ic.fill(inner, (190, 240, 255), light=0.2, dark=0.1, noise=2, seed=161)
    ic.line([(9, 18), (12, 22), (17, 23), (22, 20)], (80, 160, 215), sac)
    knot = ic.mask(lambda d: d.polygon([(13, 24), (19, 24), (17, 28), (15, 28)], fill=255))
    ic.fill(knot, (88, 120, 150), noise=4, seed=162)
    ic.line([(16, 28), (15, 31)], (88, 120, 150))
    for (x, y) in ((27, 9), (28, 5), (4, 12)):
        ic.put(x, y, (200, 245, 255))
    ic.put(12, 10, (255, 255, 255))
    return [(26, 3, (230, 252, 255)), (3, 22, (190, 240, 255))]


def basilisk(ic):
    # 바실리스크의 눈: 호박빛 눈알 (세로 동공 · 둘레 돌 비늘 눈꺼풀)
    lid = ic.mask(lambda d: d.ellipse((2, 7, 30, 25), fill=255))
    ic.fill(lid, (128, 122, 108), light=0.3, dark=0.35, noise=7, seed=170)
    eye = ic.mask(lambda d: d.ellipse((6, 10, 26, 22), fill=255))
    ic.fill(eye, (255, 168, 40), light=0.35, dark=0.2, grad=0.3, noise=4, seed=171)
    iris = ic.mask(lambda d: d.ellipse((11, 11, 21, 21), fill=255))
    ic.fill(iris, (255, 206, 90), light=0.2, dark=0.15, noise=3, seed=172)
    pupil = ic.mask(lambda d: d.ellipse((14, 11, 18, 21), fill=255))
    ic.fill(pupil, (40, 24, 12), light=0.1, dark=0.1, noise=2, seed=173)
    ic.put(12, 13, (255, 250, 220))
    ic.put(13, 12, (255, 240, 200))
    # 눈꺼풀 비늘 줄
    ic.line([(4, 12), (8, 9), (14, 8), (20, 8), (26, 10)], (96, 90, 78), lid)
    return [(28, 4, (255, 230, 150)), (3, 27, (255, 210, 120))]


def weight_golem(ic):
    # 심장추: 금빛 저울추 (위 손잡이 고리 · 아래가 넓은 종 모양) · 가운데 빛나는 하트 홈
    ring = ic.mask(lambda d: (d.ellipse((11, 2, 21, 11), fill=255), d.ellipse((14, 5, 18, 8), fill=0)))
    ic.fill(ring, (184, 150, 80), light=0.3, dark=0.35, noise=4, seed=180)
    body = ic.mask(lambda d: d.polygon([(11, 10), (21, 10), (23, 13), (27, 26), (25, 29), (7, 29), (5, 26), (9, 13)], fill=255))
    ic.fill(body, (214, 172, 82), light=0.35, dark=0.35, noise=5, seed=181)
    band = ic.mask(lambda d: d.rectangle((6, 25, 26, 27), fill=255))
    ic.fill(band, (150, 116, 56), light=0.2, dark=0.3, noise=3, seed=182)
    heart = ic.mask(lambda d: d.polygon([(16, 22), (12, 18), (12, 16), (14, 15), (16, 17), (18, 15), (20, 16), (20, 18)], fill=255))
    ic.fill(heart, (255, 226, 130), light=0.3, dark=0.1, noise=2, seed=183)
    ic.put(14, 16, (255, 255, 235))
    return [(4, 8, (255, 240, 180)), (28, 14, (255, 230, 150)), (27, 3, (255, 250, 220))]


PAINT = {"nisse": nisse, "bandit": bandit, "bandit_desert": bandit_desert, "boar": boar, "sand_scorpion": sand_scorpion, "crab": crab, "worm_larva": worm_larva, "grendel": grendel,
         "frost_wolf": frost_wolf, "frost_giant": frost_giant, "void_leaper": void_leaper, "void_stalker": void_stalker, "void_jelly": void_jelly,
         "void_borer": void_borer, "void_behemoth": void_behemoth, "kappa": kappa, "kamaitachi": kamaitachi, "raiju": raiju, "float_ray": float_ray,
         "basilisk": basilisk, "weight_golem": weight_golem}


def write_json(path, data, indent=2):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=indent)
        f.write("\n")


def main():
    more = json.load(open(MORE, encoding="utf-8"))
    drops = more["MONSTER_DROPS"]
    mats_path = os.path.join(RES, "mmorpg", "materials.json")
    mats = json.load(open(mats_path, encoding="utf-8"))
    for key, d in drops.items():
        if key.startswith("_"):
            continue
        glow = tuple(clamp(v * 255) for v in d["rgb"])
        ic = Icon(glow)
        sparkles = PAINT[key](ic)
        name = d["item"].split(":")[1]
        ic.render(sparkles).save(os.path.join(RES, "rpg", "textures", "item", "material", f"{name}.png"))
        write_json(os.path.join(RES, "rpg", "items", f"{name}.json"), {"model": {"type": "minecraft:model", "model": f"rpg:item/{name}"}})
        write_json(os.path.join(RES, "rpg", "models", "item", f"{name}.json"),
                   {"parent": "minecraft:item/generated", "textures": {"layer0": f"rpg:item/material/{name}"}})
        mats[d["item"]] = {"name": f"{d['color']}{d['name']}§r§7 (전리품)", "glint": False, "stack": 64}
    write_json(mats_path, mats)
    print("loot icons:", len([k for k in drops if not k.startswith('_')]))


if __name__ == "__main__":
    main()
