#!/usr/bin/env python3
"""2026-12-24 서재의 큰 책 (quest.BookScene — 사용자 "직업 선택은 해당 사진처럼 하고 싶음" · "책은 3D로 아이콘은 그 위에 2D로 뛰우라고"):
마인크래프트 블록 모양의 3D 책 (글자 줄만 있는 종이 쪽 · 가죽 겉장) 과 책 위에 크게 띄우는 2D 도트 아이콘.

그림 (도트 — 바닐라처럼 칸마다 또렷하게):
- page_l · page_r (16 × 22)   쪽 윗면: 종이 · 글자 줄
- page_edge (16 × 16)           쪽 묶음 옆면: 종이 겹 줄
- leather (16 × 16) · cover (16 × 22)   가죽 · 겉장 (금박 테 · 마름모 — 왼쪽 반의 바깥 = 닫힌 책의 앞 겉장)
- icon_<이름> (32 × 32)          책 위 아이콘: 직업 일곱 (검 · 도끼 · 지팡이 · 활 · 쌍단검 · 홀 · 방패) · plus (빈 칸) · lock (잠긴 칸) · novice (직업 없음)

모델 (rpg:theater/book/<이름> — 모델 가운데 (8, 8, 8) = 책등의 쪽 윗면):
- book_left · book_right   반쪽 (쪽 묶음 15 × 3 × 20 · 그 밑 가죽 16 × 1 × 22 · 책등 띠) — 책등을 축으로 조금 들어 V 꼴.
                           닫힌 책 = 왼쪽 반을 반 바퀴 (roll −180) 돌려 오른쪽 반 위에 덮음 (왼쪽 반 가죽 아래면 = 겉장 그림)
- book_leaf_0 ~ 2          넘기는 한 장을 세 띠로 (책등 쪽부터 — 띠마다 안쪽 끝이 모델 가운데: 서버가 앞 띠 끝에 이어 붙이며 돌려 종이가 휨)

2026-12-24 (2) 표시 엔티티는 아이템 모델을 위아래 축으로 반 바퀴 돌려 그림 (오른쪽 반이 화면 왼쪽 · 돌림이 아래로 — CI 51610094549 영상: 넘기는
종이가 책상 밑으로 돌아 보이지 않았고 겉장이 책상을 뚫었음) → 책 모델은 미리 반 바퀴 돌려 씀 (spin) — 서버의 roll 이 그린 대로 (+ = 오른쪽 반이 들림)

python3 tools/book_assets.py [--preview]
"""
import json
import math
import os
import random
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg")
TEX = os.path.join(ASSETS, "textures", "item", "theater", "book")
MODELS = os.path.join(ASSETS, "models", "item", "theater", "book")
ITEMS = os.path.join(ASSETS, "items", "theater", "book")
JOBS_JSON = os.path.join(ROOT, "core", "src", "main", "resources", "mmorpg", "jobs.json")
PREVIEW = "--preview" in sys.argv
NS = "rpg:item/theater/book/"


def hexc(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def mix(a, b, k):
    return tuple(int(round(a[i] + (b[i] - a[i]) * k)) for i in range(3))


def ramp(base):
    """색 하나 → 네 단 (어둠 · 바탕 · 밝음 · 빛)"""
    return [mix(base, (16, 10, 24), 0.55), base, mix(base, (255, 255, 255), 0.35), mix(base, (255, 255, 255), 0.72)]


# 재질 (어둠 · 바탕 · 밝음 · 빛)
STEEL = [hexc("3b4252"), hexc("97a3b6"), hexc("d3dae6"), hexc("ffffff")]
GOLD = [hexc("7a4e12"), hexc("cf982a"), hexc("f2c85a"), hexc("fff2b0")]
WOOD = [hexc("4a2c15"), hexc("7e4e28"), hexc("a8713e"), hexc("cf9a63")]
GRIP = [hexc("2a170d"), hexc("553120"), hexc("7a4a2e"), hexc("9a6440")]
WHITE = [hexc("8a8170"), hexc("d6cdb8"), hexc("f4eee0"), hexc("ffffff")]
STRING = [hexc("8f8f9a"), hexc("d8d8e0"), hexc("f0f0f6"), hexc("ffffff")]
OUTLINE = hexc("1a120c")


# ------------------------------------------------------------------ 도트 그림 틀

class Icon:
    """32 × 32 도트: 부품 (다각형 · 원 · 굵은 선) 을 차례로 칠하고 (뒤에 칠한 것이 앞), 부품마다 위 · 왼쪽 가장자리는 밝게 · 아래 · 오른쪽은 어둡게, 둘레에 1칸 검은 테"""

    def __init__(self, n=32):
        self.n = n
        self.lab = [[-1] * n for _ in range(n)]
        self.parts = []
        self.fixed = {}

    def _part(self, mat):
        self.parts.append(mat)
        return len(self.parts) - 1

    def poly(self, pts, mat):
        pid = self._part(mat)
        xs = [p[0] for p in pts]
        ys = [p[1] for p in pts]
        for y in range(max(0, int(min(ys)) - 1), min(self.n, int(max(ys)) + 2)):
            for x in range(max(0, int(min(xs)) - 1), min(self.n, int(max(xs)) + 2)):
                if inside(pts, x + 0.5, y + 0.5):
                    self.lab[y][x] = pid
        return pid

    def circle(self, cx, cy, r, mat, r_in=0.0):
        pid = self._part(mat)
        for y in range(self.n):
            for x in range(self.n):
                d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
                if r_in <= d <= r:
                    self.lab[y][x] = pid
        return pid

    def bar(self, p0, p1, w, mat, w1=None):
        """굵은 선 (p0 너비 w → p1 너비 w1)"""
        w1 = w if w1 is None else w1
        dx, dy = p1[0] - p0[0], p1[1] - p0[1]
        L = math.hypot(dx, dy) or 1
        px, py = -dy / L, dx / L
        pts = [(p0[0] + px * w / 2, p0[1] + py * w / 2), (p1[0] + px * w1 / 2, p1[1] + py * w1 / 2),
               (p1[0] - px * w1 / 2, p1[1] - py * w1 / 2), (p0[0] - px * w / 2, p0[1] - py * w / 2)]
        return self.poly(pts, mat)

    def pix(self, x, y, mat_or_color, tone=1):
        """칸 하나 (색 고정 — 재질이면 그 부품의 칸으로 테 계산에 듦)"""
        if isinstance(mat_or_color, list):
            pid = self._part(mat_or_color)
            self.lab[y][x] = pid
            self.fixed[(x, y)] = mat_or_color[tone]
        else:
            self.fixed[(x, y)] = mat_or_color

    def spark(self, x, y, col=(255, 255, 255)):
        """반짝이 (+ 꼴 — 테 없음 · 빈 칸 위에만)"""
        for (dx, dy) in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            xx, yy = x + dx, y + dy
            if 0 <= xx < self.n and 0 <= yy < self.n and self.lab[yy][xx] == -1:
                self.fixed[(xx, yy)] = col if (dx, dy) == (0, 0) else mix(col, (255, 236, 190), 0.35)
                self.lab[yy][xx] = -2

    def render(self):
        n = self.n
        im = Image.new("RGBA", (n, n), (0, 0, 0, 0))
        px = im.load()

        def lab(x, y):
            return self.lab[y][x] if 0 <= x < n and 0 <= y < n else -1

        for y in range(n):
            for x in range(n):
                p = self.lab[y][x]
                if p == -2:
                    px[x, y] = self.fixed[(x, y)] + (255,)
                    continue
                if p < 0:
                    continue
                if (x, y) in self.fixed:
                    px[x, y] = self.fixed[(x, y)] + (255,)
                    continue
                m = self.parts[p]
                up, lf, dn, rt = lab(x, y - 1) != p, lab(x - 1, y) != p, lab(x, y + 1) != p, lab(x + 1, y) != p
                tl = up or lf
                br = dn or rt
                if tl and not br:
                    c = m[3] if (up and lf) else m[2]
                elif br and not tl:
                    c = m[0]
                else:
                    c = m[1]
                px[x, y] = c + (255,)
        out = im.copy()
        po = out.load()
        for y in range(n):
            for x in range(n):
                if self.lab[y][x] != -1:
                    continue
                for (dx, dy) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    if lab(x + dx, y + dy) >= 0:
                        po[x, y] = OUTLINE + (255,)
                        break
        return out


def inside(pts, x, y):
    c = False
    j = len(pts) - 1
    for i in range(len(pts)):
        xi, yi = pts[i]
        xj, yj = pts[j]
        if (yi > y) != (yj > y) and x < (xj - xi) * (y - yi) / (yj - yi + 1e-9) + xi:
            c = not c
        j = i
    return c


def along(p0, p1, t):
    return (p0[0] + (p1[0] - p0[0]) * t, p0[1] + (p1[1] - p0[1]) * t)


def off(p, d, k):
    return (p[0] + d[0] * k, p[1] + d[1] * k)


def unit(a, b):
    dx, dy = b[0] - a[0], b[1] - a[1]
    L = math.hypot(dx, dy)
    return (dx / L, dy / L)


def glint(gem):
    return mix(gem, (255, 255, 255), 0.55)


# ------------------------------------------------------------------ 직업 아이콘 (32 × 32)

def icon_sword(gem):
    ic = Icon()
    base, tip = (12.0, 20.0), (28.0, 4.0)
    d = unit(base, tip)
    p = (-d[1], d[0])
    near = along(base, tip, 0.82)
    ic.poly([off(base, p, 2.6), off(near, p, 2.6), tip, off(near, p, -2.6), off(base, p, -2.6)], STEEL)
    ic.bar(along(base, tip, 0.06), along(base, tip, 0.7), 1.1, [mix(gem, STEEL[2], 0.4)] * 4)
    g = along(base, tip, -0.02)
    ic.poly([off(off(g, p, 6.2), d, -0.4), off(off(g, p, 6.2), d, -2.6), off(off(g, p, -6.2), d, -2.6), off(off(g, p, -6.2), d, -0.4)], GOLD)
    h0 = off(g, d, -2.6)
    h1 = off(g, d, -9.0)
    ic.bar(h0, h1, 2.6, GRIP)
    ic.circle(h1[0] - d[0] * 1.4, h1[1] - d[1] * 1.4, 2.4, GOLD)
    ic.pix(int(h1[0] - d[0] * 1.4), int(h1[1] - d[1] * 1.4), ramp(gem), 2)
    ic.spark(26, 13)
    ic.spark(19, 5, glint(gem))
    return ic


def icon_axe(gem):
    ic = Icon()
    a = (5.0, 29.0)
    d = (0.7071, -0.7071)
    p = (0.7071, 0.7071)  # 아래 · 오른쪽 (뒤 가시)
    q = (-0.7071, -0.7071)  # 위 · 왼쪽 (날)
    H = (20.5, 13.5)
    ic.bar(a, off(H, d, 3.4), 2.6, WOOD)
    blade = [off(off(H, d, -4.0), q, 1.3), off(off(H, d, 4.0), q, 1.3), off(off(H, d, 7.0), q, 6.0), off(off(H, d, 5.5), q, 10.0),
             off(off(H, d, 0.0), q, 11.5), off(off(H, d, -5.5), q, 10.0), off(off(H, d, -7.0), q, 6.0)]
    ic.poly(blade, STEEL)
    edge = [off(off(H, d, 6.4), q, 7.2), off(off(H, d, 4.4), q, 10.0), off(off(H, d, 0.0), q, 11.0), off(off(H, d, -4.4), q, 10.0), off(off(H, d, -6.4), q, 7.2)]
    for i in range(len(edge) - 1):
        ic.bar(edge[i], edge[i + 1], 1.3, ramp(gem))
    ic.poly([off(off(H, d, -2.2), p, 1.2), off(off(H, d, 2.2), p, 1.2), off(H, p, 5.0)], STEEL)
    ic.bar(off(H, q, 1.8), off(H, p, 1.8), 2.0, GOLD)
    ic.bar(off(a, d, -0.6), off(a, d, 2.2), 3.4, GOLD)
    ic.spark(27, 4, glint(gem))
    ic.spark(8, 6)
    return ic


def icon_wand(gem):
    ic = Icon()
    a, b = (5.0, 28.0), (20.0, 13.0)
    d = unit(a, b)
    p = (-d[1], d[0])
    ic.bar(a, b, 2.4, [hexc("2a163a"), hexc("4e2e6a"), hexc("74489a"), hexc("9a6cc4")])
    for k in range(4):
        c = along(a, b, 0.15 + k * 0.2)
        ic.bar(off(c, p, -1.6), off(c, p, 1.6), 1.1, GOLD)
    ic.bar(off(a, d, -1.0), off(a, d, 1.5), 3.0, GOLD)
    O = (24.0, 9.0)
    ic.bar(off(b, p, 2.0), off(off(O, d, -1.0), p, 4.4), 1.6, GOLD)
    ic.bar(off(b, p, -2.0), off(off(O, d, -1.0), p, -4.4), 1.6, GOLD)
    ic.circle(O[0], O[1], 4.3, ramp(gem))
    ic.pix(int(O[0] - 2), int(O[1] - 2), (255, 255, 255))
    ic.pix(int(O[0] - 1), int(O[1] - 2), glint(gem))
    ic.spark(29, 3)
    ic.spark(17, 4, glint(gem))
    ic.spark(30, 14, glint(gem))
    return ic


def icon_tome(gem):
    """2027-01-02 정령술사 (마법책 — 가죽 표지 · 금 모서리 · 가운데 보석 · 아래 · 오른쪽에 종이 두께)"""
    ic = Icon()
    teal = [hexc("0c3a3c"), hexc("17605e"), hexc("22807a"), hexc("46b0a2")]
    paper = [hexc("b9a57e"), hexc("e8dcc0"), hexc("f6eedc"), hexc("ffffff")]
    # 비스듬히 선 책: 뒤표지 → 종이 두께 → 앞표지 (네모를 조금 기울여)
    def q(x, y):
        a = math.radians(-14)
        return (16 + x * math.cos(a) - y * math.sin(a), 16 + x * math.sin(a) + y * math.cos(a))
    ic.poly([q(-6.6, -9.0), q(11.4, -9.0), q(11.4, 12.6), q(-6.6, 12.6)], teal)
    ic.poly([q(-7.4, -9.6), q(10.2, -9.6), q(10.2, 11.2), q(-7.4, 11.2)], paper)
    for k in (-5.0, 0.0, 5.0):
        ic.bar(q(9.0, k), q(10.0, k + 2.0), 0.8, [hexc("b9a57e")] * 4)
    ic.poly([q(-9.6, -11.4), q(8.2, -11.4), q(8.2, 9.8), q(-9.6, 9.8)], teal)
    ic.poly([q(-9.6, -11.4), q(-6.8, -11.4), q(-6.8, 9.8), q(-9.6, 9.8)], [hexc("082628"), hexc("0f4442"), hexc("175c58"), hexc("2c8a80")])
    for (x, y, sx, sy) in ((8.2, -11.4, -1, 1), (8.2, 9.8, -1, -1)):
        ic.poly([q(x, y), q(x + sx * 4.6, y), q(x, y + sy * 4.6)], GOLD)
    for y in (-7.6, 6.0):
        ic.bar(q(-9.8, y), q(-6.6, y), 1.5, GOLD)
    c = q(1.2, -0.8)
    ic.circle(c[0], c[1], 4.9, GOLD)
    ic.circle(c[0], c[1], 3.2, ramp(gem))
    ic.pix(int(c[0] - 1), int(c[1] - 1), (255, 255, 255))
    ic.spark(28, 5, glint(gem))
    ic.spark(4, 27, glint(gem))
    ic.spark(5, 5)
    return ic


def icon_bow(gem):
    ic = Icon()
    P1, P2 = (3.5, 12.5), (19.5, 28.5)
    M = ((P1[0] + P2[0]) / 2, (P1[1] + P2[1]) / 2)
    bulge = (0.7071, -0.7071)
    C = off(M, bulge, 13.0)
    pts = []
    for i in range(13):
        t = i / 12
        pts.append(((1 - t) ** 2 * P1[0] + 2 * (1 - t) * t * C[0] + t * t * P2[0], (1 - t) ** 2 * P1[1] + 2 * (1 - t) * t * C[1] + t * t * P2[1]))
    N = off(M, bulge, -2.5)
    ic.bar(pts[0], N, 1.0, STRING)
    ic.bar(N, pts[-1], 1.0, STRING)
    for i in range(len(pts) - 1):
        ic.bar(pts[i], pts[i + 1], 2.6 if 3 <= i <= 8 else 2.1, WOOD)
    ic.bar(pts[5], pts[7], 3.0, GRIP)
    for tip in (pts[0], pts[-1]):
        ic.circle(tip[0], tip[1], 1.4, GOLD)
    head = (28.5, 3.5)
    hd = (0.7071, -0.7071)
    hp = (0.7071, 0.7071)
    ic.bar(N, off(head, hd, -2.5), 1.1, WOOD)
    ic.poly([head, off(off(head, hd, -4.2), hp, 2.6), off(off(head, hd, -3.0), hp, 0), off(off(head, hd, -4.2), hp, -2.6)], STEEL)
    for s in (1, -1):
        ic.poly([off(N, hd, 1.0), off(off(N, hd, 4.5), hp, 0.5 * s), off(off(N, hd, 3.0), hp, 2.8 * s), off(off(N, hd, -0.5), hp, 2.4 * s)], ramp(gem))
    ic.spark(24, 13, glint(gem))
    ic.spark(13, 4)
    return ic


def dagger(ic, base, tip, gem, grip):
    d = unit(base, tip)
    p = (-d[1], d[0])
    near = along(base, tip, 0.72)
    ic.poly([off(base, p, 1.4), off(near, p, 1.4), tip, off(near, p, -1.3), off(base, p, -1.3)], STEEL)
    ic.bar(off(base, p, -3.4), off(base, p, 3.4), 1.8, GOLD)
    h1 = off(base, d, -5.0)
    ic.bar(off(base, d, -0.8), h1, 2.2, grip)
    ic.circle(h1[0] - d[0] * 1.0, h1[1] - d[1] * 1.0, 1.7, ramp(gem))


def icon_daggers(gem):
    ic = Icon()
    grip = [hexc("1e0f22"), hexc("3e2046"), hexc("5e3468"), hexc("80508a")]
    dagger(ic, (9.5, 23.0), (27.5, 5.0), gem, grip)
    dagger(ic, (22.5, 23.0), (4.5, 5.0), gem, grip)
    ic.spark(16, 4, glint(gem))
    ic.spark(28, 17, glint(gem))
    return ic


def icon_scepter(gem):
    ic = Icon()
    a, b = (5.0, 28.0), (18.5, 14.5)
    d = unit(a, b)
    p = (-d[1], d[0])
    ic.bar(a, b, 2.4, WHITE)
    for t in (0.18, 0.55):
        c = along(a, b, t)
        ic.bar(off(c, p, -1.8), off(c, p, 1.8), 1.4, GOLD)
    ic.bar(off(a, d, -1.0), off(a, d, 1.5), 3.0, GOLD)
    O = (22.5, 10.5)
    # 빛살 (금 — 고리 둘레 여덟)
    for k in range(8):
        ang = k * math.pi / 4 + math.pi / 8
        r0, r1 = 6.0, 9.0 if k % 2 == 0 else 8.0
        ic.bar((O[0] + r0 * math.cos(ang), O[1] + r0 * math.sin(ang)), (O[0] + r1 * math.cos(ang), O[1] + r1 * math.sin(ang)), 1.3, GOLD, 0.6)
    ic.circle(O[0], O[1], 6.3, GOLD, r_in=4.2)
    ic.circle(O[0], O[1], 2.8, ramp(gem))
    ic.pix(int(O[0] - 1), int(O[1] - 1), (255, 255, 255))
    ic.spark(29, 3)
    ic.spark(14, 4, glint(gem))
    return ic


def icon_shield(gem):
    ic = Icon()
    outer = [(5.5, 4.5), (16, 3.0), (26.5, 4.5), (26.5, 15.0), (23.5, 22.5), (16, 29.0), (8.5, 22.5), (5.5, 15.0)]
    ic.poly(outer, GOLD)
    inner = [(8.0, 6.6), (16, 5.4), (24.0, 6.6), (24.0, 14.6), (21.6, 21.0), (16, 26.2), (10.4, 21.0), (8.0, 14.6)]
    ic.poly(inner, ramp(gem))
    ic.bar((16, 7.0), (16, 24.0), 2.6, GOLD)
    ic.bar((10.0, 13.0), (22.0, 13.0), 2.6, GOLD)
    ic.circle(16, 13, 2.0, ramp(glint(gem)))
    for (x, y) in ((7, 6), (24, 6), (16, 27)):
        ic.pix(x, y, GOLD, 3)
    ic.spark(10, 9)
    return ic


def icon_hammer(gem):
    """2026-12-25 팔라딘 (망치 — 금 테를 두른 굵은 강철 머리 · 가운데 벼락 보석)"""
    ic = Icon()
    a = (4.5, 29.5)
    d = (0.7071, -0.7071)  # 손잡이 → 머리
    p = (0.7071, 0.7071)  # 머리 한쪽 (아래 · 오른쪽)
    q = (-0.7071, -0.7071)  # 머리 다른 쪽 (위 · 왼쪽)
    H = (18.6, 15.4)
    ic.bar(a, off(H, d, 6.6), 2.8, WOOD)
    ic.bar(off(a, d, 3.6), off(a, d, 9.0), 3.2, GRIP)
    ic.bar(off(a, d, -0.8), off(a, d, 2.4), 3.8, GOLD)
    ic.bar(off(H, d, 5.0), off(H, d, 8.2), 2.6, GOLD, 1.0)
    head = [off(off(H, d, -5.4), q, 9.4), off(off(H, d, 5.4), q, 9.4), off(off(H, d, 5.4), p, 9.4), off(off(H, d, -5.4), p, 9.4)]
    ic.poly(head, STEEL)
    for s_ in (q, p):
        ic.bar(off(off(H, d, -5.9), s_, 7.6), off(off(H, d, 5.9), s_, 7.6), 2.4, GOLD)
    ic.poly([off(H, q, 4.2), off(H, d, 2.9), off(H, p, 4.2), off(H, d, -2.9)], ramp(gem))
    ic.pix(int(H[0] - 1), int(H[1] - 1), (255, 255, 255))
    ic.pix(int(H[0]), int(H[1] - 1), glint(gem))
    ic.spark(29, 4, glint(gem))
    ic.spark(7, 7)
    return ic


def icon_plus():
    ic = Icon()
    ic.circle(16, 16, 12.5, [hexc("10162a"), hexc("1d2744"), hexc("2c3a62"), hexc("3c4c7c")])
    ic.circle(16, 16, 12.5, GOLD, r_in=10.6)
    ic.bar((16, 9.0), (16, 23.0), 3.6, WHITE)
    ic.bar((9.0, 16), (23.0, 16), 3.6, WHITE)
    ic.spark(28, 5)
    return ic


def icon_lock():
    ic = Icon()
    ic.circle(16, 13, 8.0, STEEL, r_in=5.2)
    ic.poly([(6.0, 14.0), (26.0, 14.0), (26.5, 27.5), (5.5, 27.5)], GOLD)
    dark = [hexc("1a120c")] * 4
    ic.circle(16, 19.5, 2.4, dark)
    ic.bar((16, 20.5), (16, 24.5), 2.0, dark)
    ic.spark(25, 5)
    return ic


def icon_novice():
    ic = Icon()
    ic.circle(16, 16, 12.5, GOLD)
    ic.circle(16, 16, 10.2, [hexc("b9a57e"), hexc("e8dcc0"), hexc("f6eedc"), hexc("ffffff")])
    red = [hexc("6e1010"), hexc("c8302a"), hexc("e8605a"), hexc("ff9a90")]
    ic.poly([(16, 16), (13.8, 14.6), (22.5, 7.5), (17.4, 18.2)], red)
    ic.poly([(16, 16), (18.2, 17.4), (9.5, 24.5), (14.6, 13.8)], STEEL)
    ic.circle(16, 16, 1.6, GOLD)
    ic.spark(28, 4)
    return ic


ICONS = {
    "swordsman": icon_sword,
    "warrior": icon_axe,
    "mage": icon_wand,
    "spiritist": icon_tome,
    "archer": icon_bow,
    "assassin": icon_daggers,
    "priest": icon_scepter,
    "guardian": icon_shield,
    "paladin": icon_hammer,
}


def job_color(jid, j):
    c = j.get("color") or [[0.9, 0.8, 0.5]]
    a = tuple(int(round(v * 255)) for v in c[0])
    b = tuple(int(round(v * 255)) for v in (c[1] if len(c) > 1 else c[0]))
    pick = {"swordsman": b, "warrior": b, "mage": a, "spiritist": a, "archer": a, "assassin": a, "priest": b, "guardian": a, "paladin": b}.get(jid, b)
    if sum(pick) > 600:
        pick = mix(pick, (60, 80, 120), 0.25)
    return pick


# ------------------------------------------------------------------ 책 그림

PAPER = [hexc("e9d6a8"), hexc("dcc595"), hexc("f3e6c4")]
INKLINE = hexc("b3946a")
LEATHER = [hexc("3e1d10"), hexc("5e2e18"), hexc("74391e"), hexc("8a4626")]


def page(side, seed):
    """쪽 윗면 16 × 22: 종이 · 글자 줄 (줄마다 길이 다르게 — 책등 쪽 여백이 좁음)"""
    rnd = random.Random(seed)
    w, h = 16, 22
    im = Image.new("RGBA", (w, h), PAPER[0] + (255,))
    px = im.load()
    for y in range(h):
        for x in range(w):
            r = rnd.random()
            if r < 0.08:
                px[x, y] = PAPER[2] + (255,)
            elif r < 0.14:
                px[x, y] = PAPER[1] + (255,)
    for y in range(h):
        for x in range(w):
            outer = x == 0 if side == "l" else x == w - 1
            if outer or y == 0 or y == h - 1:
                px[x, y] = mix(px[x, y][:3], hexc("b89a6a"), 0.45) + (255,)
    sx = w - 1 if side == "l" else 0
    for y in range(h):
        px[sx, y] = mix(px[sx, y][:3], hexc("8a6c44"), 0.5) + (255,)
    x0, x1 = (2, w - 3) if side == "l" else (3, w - 2)
    for y in range(3, h - 2, 2):
        if rnd.random() < 0.15:
            continue
        x = x0 + (rnd.randrange(2) if y > 3 else 0)
        end = x1 - rnd.randrange(0, 4)
        while x < end:
            seg = rnd.randrange(2, 5)
            for k in range(seg):
                if x + k < end:
                    px[x + k, y] = INKLINE + (255,)
            x += seg + 1
    return im


def page_edge():
    im = Image.new("RGBA", (16, 16))
    px = im.load()
    rnd = random.Random(9)
    for y in range(16):
        for x in range(16):
            c = PAPER[0] if y % 2 == 0 else PAPER[1]
            if rnd.random() < 0.1:
                c = PAPER[2]
            px[x, y] = c + (255,)
    return im


def leather():
    im = Image.new("RGBA", (16, 16))
    px = im.load()
    rnd = random.Random(21)
    for y in range(16):
        for x in range(16):
            r = rnd.random()
            px[x, y] = (LEATHER[1] if r < 0.6 else LEATHER[2] if r < 0.85 else LEATHER[0]) + (255,)
    return im


def cover():
    """닫힌 책 겉장 16 × 22: 가죽 · 금박 테 · 가운데 마름모 (붉은 보석)"""
    im = Image.new("RGBA", (16, 22))
    px = im.load()
    rnd = random.Random(23)
    for y in range(22):
        for x in range(16):
            r = rnd.random()
            c = LEATHER[1] if r < 0.6 else LEATHER[2] if r < 0.85 else LEATHER[0]
            if x in (0, 15) or y in (0, 21):
                c = LEATHER[0]
            px[x, y] = c + (255,)
    for x in range(2, 14):
        px[x, 2] = GOLD[2] + (255,)
        px[x, 19] = GOLD[0] + (255,)
    for y in range(2, 20):
        px[2, y] = GOLD[2] + (255,)
        px[13, y] = GOLD[0] + (255,)
    cx, cy = 7.5, 10.5
    for y in range(22):
        for x in range(16):
            dd = abs(x - cx) + abs(y - cy)
            if dd <= 3.5:
                c = GOLD[0] if dd > 2.6 else (GOLD[3] if (x - cx) + (y - cy) < -1 else GOLD[1])
                px[x, y] = c + (255,)
    px[7, 10] = hexc("c8302a") + (255,)
    px[8, 11] = hexc("8e1c18") + (255,)
    return im


# ------------------------------------------------------------------ 저장 · 모델

def save_tex(name, im):
    os.makedirs(TEX, exist_ok=True)
    im.save(os.path.join(TEX, name + ".png"))


def write_model(name, model):
    os.makedirs(MODELS, exist_ok=True)
    with open(os.path.join(MODELS, name + ".json"), "w", encoding="utf-8") as f:
        json.dump(model, f, ensure_ascii=False, indent=2)
        f.write("\n")
    os.makedirs(ITEMS, exist_ok=True)
    with open(os.path.join(ITEMS, name + ".json"), "w", encoding="utf-8") as f:
        json.dump({"model": {"type": "minecraft:model", "model": NS + name}}, f, ensure_ascii=False, indent=2)
        f.write("\n")


def face(tex, uv):
    return {"uv": uv, "texture": "#" + tex}


def half(side):
    """책 반쪽: 쪽 묶음 (15 × 3 × 20) · 가죽 (16 × 1 × 22) · 책등 띠"""
    if side == "l":
        px0, px1, cx0, cx1, out = -7.0, 8.0, -8.0, 8.0, "west"
    else:
        px0, px1, cx0, cx1, out = 8.0, 23.0, 8.0, 24.0, "east"
    edge_uv = [0, 0, 16, 3]
    pages = {
        "from": [px0, 5, -2], "to": [px1, 8, 18], "shade": False,
        "faces": {"up": face("page", [0, 0, 16, 16]), "north": face("edge", edge_uv), "south": face("edge", edge_uv), out: face("edge", edge_uv),
                  "down": face("leather", [0, 0, 16, 16])},
    }
    cov = {
        "from": [cx0, 4, -3], "to": [cx1, 5, 19], "shade": False,
        "faces": {k: face("leather", [0, 0, 16, 1] if k in ("north", "south", "east", "west") else [0, 0, 16, 16])
                  for k in ("up", "down", "north", "south", "east", "west")},
    }
    if side == "l":
        # 닫힌 책의 앞 겉장 (왼쪽 반이 반 바퀴 돌아 위로 — 가죽 아래면이 하늘을 봄)
        cov["faces"]["down"] = face("cover", [0, 0, 16, 16])
    sx0, sx1 = (7.0, 8.0) if side == "l" else (8.0, 9.0)
    spine = {"from": [sx0, 3, -3], "to": [sx1, 5, 19], "shade": False,
             "faces": {k: face("leather", [0, 0, 16, 2]) for k in ("down", "north", "south", "west", "east")}}
    return {
        "textures": {"page": NS + ("page_l" if side == "l" else "page_r"), "edge": NS + "page_edge", "leather": NS + "leather",
                     "cover": NS + "cover", "particle": NS + "leather"},
        "gui_light": "front",
        "elements": [cov, spine, pages],
    }


LEAVES = 3
LEAF_X0, LEAF_X1 = 8.0, 22.7     # 한 장의 너비 (책등 → 바깥 끝 — 쪽 묶음 15 보다 조금 좁게)
LEAF_Z0, LEAF_Z1 = -1.8, 17.8
LEAF_Y0, LEAF_Y1 = 8.02, 8.24


def leaf(i):
    """넘기는 한 장의 i 번째 띠 (책등 쪽부터): 안쪽 끝이 모델 가운데 x = 8. 윗면 = 오른쪽 쪽 (page_r) 의 그 몫 · 아랫면 = 왼쪽 쪽 (page_l) 의 그 몫 (넘어가 왼쪽에
    눕으면 위로 — 가로를 뒤집어 왼쪽 쪽과 같은 결)"""
    w = (LEAF_X1 - LEAF_X0) / LEAVES
    u0, u1 = 16.0 * i / LEAVES, 16.0 * (i + 1) / LEAVES
    faces = {
        "up": {"uv": [round(u0, 3), 0, round(u1, 3), 16], "texture": "#page"},
        "down": {"uv": [round(16 - u0, 3), 0, round(16 - u1, 3), 16], "texture": "#back"},
        "north": face("edge", [0, 0, 16, 1]),
        "south": face("edge", [0, 0, 16, 1]),
    }
    if i == LEAVES - 1:
        faces["east"] = face("edge", [0, 0, 16, 1])
    # 띠 사이 틈이 보이지 않게 바깥쪽으로 조금 겹침 (다음 띠 안쪽 끝 밑으로)
    over = 0.35 if i < LEAVES - 1 else 0.0
    return {
        "textures": {"page": NS + "page_r", "back": NS + "page_l", "edge": NS + "page_edge", "particle": NS + "page_r"},
        "gui_light": "front",
        "elements": [{"from": [8.0, LEAF_Y0, LEAF_Z0], "to": [round(8.0 + w + over, 3), LEAF_Y1, LEAF_Z1], "shade": False, "faces": faces}],
    }


SWAP = {"north": "south", "south": "north", "east": "west", "west": "east", "up": "up", "down": "down"}


def spin(model):
    """모델을 위아래 축 (8, *, 8) 으로 반 바퀴 돌림 — 표시 엔티티가 다시 반 바퀴 돌려 그리므로 보이는 것은 처음 그린 대로"""
    out = dict(model)
    els = []
    for e in model["elements"]:
        f, t = e["from"], e["to"]
        ne = dict(e)
        ne["from"] = [round(16 - t[0], 4), f[1], round(16 - t[2], 4)]
        ne["to"] = [round(16 - f[0], 4), t[1], round(16 - f[2], 4)]
        faces = {}
        for k, v in e["faces"].items():
            nv = dict(v)
            if k in ("up", "down"):
                nv["rotation"] = (v.get("rotation", 0) + 180) % 360
            faces[SWAP[k]] = nv
        ne["faces"] = faces
        els.append(ne)
    out["elements"] = els
    return out


def icon_model(name):
    """세운 판 (아래 가운데가 모델 가운데 — 띄울 높이를 아래 끝 기준으로)"""
    f = {"uv": [0, 0, 16, 16], "texture": "#t"}
    return {
        "textures": {"t": NS + name, "particle": NS + name},
        "gui_light": "front",
        "elements": [{"from": [0, 8, 7.97], "to": [16, 24, 8.03], "shade": False, "faces": {"north": dict(f), "south": dict(f)}}],
    }


def main():
    jd = json.load(open(JOBS_JSON, encoding="utf-8"))
    jd = jd.get("jobs", jd)
    save_tex("page_l", page("l", 3))
    save_tex("page_r", page("r", 4))
    save_tex("page_edge", page_edge())
    save_tex("leather", leather())
    save_tex("cover", cover())
    write_model("book_left", spin(half("l")))
    write_model("book_right", spin(half("r")))
    for i in range(LEAVES):
        write_model("book_leaf_%d" % i, spin(leaf(i)))
    for old in ("book_sheet", "book_cover"):
        for d in (MODELS, ITEMS):
            f = os.path.join(d, old + ".json")
            if os.path.exists(f):
                os.remove(f)
    icons = {}
    for jid, fn in ICONS.items():
        icons[jid] = fn(job_color(jid, jd[jid])).render()
    icons["plus"] = icon_plus().render()
    icons["lock"] = icon_lock().render()
    icons["novice"] = icon_novice().render()
    for k, im in icons.items():
        save_tex("icon_" + k, im)
        write_model("icon_" + k, icon_model("icon_" + k))
    print("book models", 2 + LEAVES, "· icons", len(icons), "→", TEX)
    if PREVIEW:
        cols = 5
        rows = (len(icons) + cols - 1) // cols
        S = 8
        sheet_im = Image.new("RGBA", (cols * (32 * S + 16) + 16, rows * (32 * S + 16) + 16 + 22 * 8 + 16), (40, 34, 30, 255))
        for i, (k, im) in enumerate(icons.items()):
            x = 16 + (i % cols) * (32 * S + 16)
            y = 16 + (i // cols) * (32 * S + 16)
            sheet_im.alpha_composite(im.resize((32 * S, 32 * S), Image.NEAREST), (x, y))
        y = 16 + rows * (32 * S + 16)
        for j, n in enumerate(("page_l", "page_r", "cover")):
            im = Image.open(os.path.join(TEX, n + ".png")).convert("RGBA")
            sheet_im.alpha_composite(im.resize((16 * 8, 22 * 8), Image.NEAREST), (16 + j * 150, y))
        sheet_im.save("/tmp/book_icons.png")
        print("preview /tmp/book_icons.png", sheet_im.size)


if __name__ == "__main__":
    main()
