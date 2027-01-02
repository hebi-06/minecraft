#!/usr/bin/env python3
"""마법책 그림 (2027-01-02 — 정령술사의 무기, 사용자 카드 답 "새 무기: 마법책"): 컨셉마다 한 권 + 2차 스킨 둘.

  python3 tools/weapon_tomes.py --preview out.png [컨셉 …]     # 1인칭 · 3인칭 · 앞 (표지) · 안 (종이) · 아이콘
  python3 tools/weapon_concept_art.py --only <컨셉>            # 게임 파일로 (STYLES[컨셉]["tome"])
"""
import argparse
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_job_kit as K  # noqa: E402
import weapon_laevateinn as L  # noqa: E402
import weapon_tome_kit as T  # noqa: E402
from weapon_tome_kit import FRAMES, H, W, Art, Half, beat, block, col, cover_art, frames, hx, mirror_rows, page_art, shaded, steps, text_rows  # noqa: E402

HH = H / 2.0
ICON = False  # 아이콘을 그리는 동안만 참: 고리 · 뿔 · 사슬을 줄여 책이 크게 보이게


class Book:
    """책 한 권의 몸통: 표지 둘 · 종이 두 단 · 넘어가는 낱장 · 등과 띠"""

    def __init__(self, title, panel, rim, metal, paper, ink, groove=None, lining=None, glow=0, rim_glow=6, wtype="tome"):
        d = L.Design(wtype, "staff_transcend_lv0", title)
        d.icon_upright = True
        self.d = d
        self.panel, self.rim, self.metal, self.paper = panel, rim, metal, paper
        self.ink = ink
        self.groove = tuple(panel[0] * 0.55) if groove is None else col(groove)
        self.lining = tuple(panel[max(0, len(panel) // 3)]) if lining is None else col(lining)
        self.glow, self.rim_glow = glow, rim_glow
        self.l, self.r = Half(d, -1), Half(d, 1)

    def each(self):
        return (self.l, self.r)

    # ---- 몸통

    def covers(self, left=None, right=None, t=1.6, h=H, y=0.0, frame=True, panel=None, art=None, emit=None):
        """두 표지 (draw 함수 · 없으면 왼쪽과 같은 것)"""
        right = right or left
        for s, draw in ((self.l, left), (self.r, right)):
            a = art(s) if art else cover_art(self.panel if panel is None else panel, self.rim, self.groove, draw, h=h, frame=frame)
            inner = Art(h, W, self.lining)
            inner.frame(0, lambda r, c: self.rim[len(self.rim) // 3], "tbr")
            edge = tuple(self.rim[len(self.rim) // 2])
            low = tuple(self.rim[0])
            s.box(0, t, y - h / 2.0, y + h / 2.0, 0.9, 0.9 + W, {"cover": a, "page": inner, "top": tuple(self.rim[-1]), "bottom": low, "edge": edge, "hinge": low},
                  self.glow if emit is None else emit, name="cover")
        return self

    def pages(self, left=None, right=None, h=H - 3, sheet=None, edge=None, deep=(2.0, 2.9), emit=0, glow=None):
        """종이: left · right = 그 면에 그리는 함수 (Art, 장) → 글자 · 그림. glow = 글자가 빛나면 (겹친 그림 한 장을 종이 위에 띄움)"""
        p = self.paper
        w = W - 1
        a, b = tuple(p[len(p) // 2]), tuple(p[-1])
        for s, draw in ((self.l, left), (self.r, right)):
            base = page_art(p, h, w)
            if draw and not glow:
                draw(base, 0)
            low = Art(h, w)
            low.a = base.a * np.array([0.93, 0.93, 0.93, 1.0])
            side = T.paper_edge(h, 4, a, b)
            cap = T.paper_edge(4, w, a, b, vertical=False)
            s.box(-deep[0], 0, -h / 2.0, h / 2.0, 0.3, 0.3 + w, {"page": low, "edge": side, "top": cap, "bottom": cap}, emit, faces=("page", "edge", "top", "bottom"), name="paper")
            up = Art(h, w - 4)
            up.a = base.a[:, 2:w - 2].copy()
            s.box(-deep[1], -deep[0], -h / 2.0, h / 2.0, 2.3, w - 1.7, {"page": up, "edge": b, "hinge": a, "top": b, "bottom": a}, emit, faces=("page", "edge", "hinge", "top", "bottom"), name="paper2")
            if draw and glow:
                def lit(f, draw=draw):
                    o = Art(h, w - 4)
                    t = Art(h, w)
                    draw(t, f)
                    o.a = t.a[:, 2:w - 2].copy()
                    return o
                s.box(-deep[1] - 0.06, -deep[1] - 0.06, -h / 2.0, h / 2.0, 2.3, w - 1.7, {"page": frames(lit)}, glow, faces=("page",), name="ink")
        if sheet is not False:
            sg, ang = sheet or (1, 80)
            s = self.r if sg > 0 else self.l
            one = page_art(p, h - 1, w - 2)
            text_rows(one, tuple(p[0] * 0.62), 5, 2, h - 3, 2, w - 3, 3)
            s.box(-0.25, 0.25, -h / 2.0 + 0.5, h / 2.0 - 0.5, 1.2, w - 0.8, {"cover": one, "page": one, "*": b}, emit, ang=ang, faces=("cover", "page", "edge", "top"), name="sheet")
        return self

    def spine(self, ribs=(-7, 0, 7), w=1.7, x=(0.2, 3.0), over=0.5, pal=None, rib=None, art=None):
        pal = self.metal if pal is None else pal
        rib = self.rim if rib is None else rib
        block(self.d, x[0], x[1], -HH - over, HH + over, -w, w, art or shaded(pal, len(pal) * 0.45), self.glow, name="spine")
        for y in ribs:
            block(self.d, x[0] - 0.2, x[1] + 0.5, y - 0.9, y + 0.9, -w - 0.5, w + 0.5, shaded(rib, len(rib) * 0.5), self.rim_glow, name="rib")
        return self

    def corners(self, size=3.6, pal=None, emit=None, t=(-0.5, 2.3), which="tb", stud=None):
        """바깥 모서리의 쇠붙이"""
        pal = self.metal if pal is None else pal
        for s in self.each():
            for sy in ([1] if which == "t" else [-1] if which == "b" else [1, -1]):
                y0, y1 = sorted((sy * (HH + 0.5), sy * (HH + 0.5 - size)))
                n = int(round(size))
                a = Art(n, n)
                a.grad(pal, lambda r, c: 0.45 + 0.4 * (c / max(1, n - 1)) + (0.15 if (r == 0) else 0) - (0.2 if r == n - 1 else 0))
                hole = (lambda r, c: c < n - 1 - r) if sy < 0 else (lambda r, c: c < r)
                del hole
                s.box(t[0], t[1], y0, y1, 1.4 + W - size, 1.4 + W, {**shaded(pal, len(pal) * 0.6), "cover": a}, self.rim_glow if emit is None else emit, name="corner")
                if stud is not None:
                    c = s.spot(t[1] + 0.25, (y0 + y1) / 2.0, 1.4 + W - size / 2.0)
                    s.box(t[1], t[1] + 0.5, (y0 + y1) / 2 - 0.8, (y0 + y1) / 2 + 0.8, 1.4 + W - size / 2 - 0.8, 1.4 + W - size / 2 + 0.8, shaded(stud, len(stud) * 0.7), 8, name="stud")
                    del c
        return self

    def plate(self, art, x0, x1, emit=0, cy=0.0, cw=None, side=None, rim=None):
        """표지 위에 돋은 판 (Art — 빈 칸은 뚫림)"""
        cw = 0.9 + W / 2.0 if cw is None else cw
        for s in self.each() if side is None else [side]:
            h, w = (art[0] if isinstance(art, list) else art).a.shape[:2]
            s.box(x0, x1, cy - h / 2.0, cy + h / 2.0, cw - w / 2.0, cw + w / 2.0, {"cover": art}, emit, faces=("cover",), name="plate")
        return self


# ------------------------------------------------------------ 도우미

CREAM = steps(6, "#c2a878", "#e6d2a2", "#fbeecb", "#fffaea")
IVORY = steps(6, "#c8b07c", "#eedcae", "#fff6dc", "#fffdf4")
COLD = steps(6, "#8fb0cc", "#c4dcee", "#eaf6ff", "#ffffff")


def rows_lr(half):
    return mirror_rows(half)


def writer(ink, seed, fig=None, figc=None, step=2, top=2, bottom=2):
    """종이에 글줄 (+ 아래쪽에 그림)"""
    def fn(a, f):
        end = a.h - bottom
        if fig:
            rows = fig
            r0 = a.h - bottom - len(rows) + 1
            a.stamp(rows, figc if isinstance(figc, dict) else {"g": figc or ink}, r0=r0)
            end = r0 - 1
        text_rows(a, ink, seed, top, end, 2, a.w - 2, step)
    return fn


def figure(rows, legend, pulse=None):
    """종이 한가운데 그림. pulse = (어두운 색, 밝은 색) 이면 숨 쉼"""
    def fn(a, f):
        lg = legend
        if pulse:
            k = beat(f)
            c = tuple(col(pulse[0]) * (1 - k) + col(pulse[1]) * k)
            lg = {g: c for g in legend} if not isinstance(legend, dict) else {g: (c if v is None else v) for g, v in legend.items()}
        a.stamp(rows, lg)
    return fn


def glow_text(c0, c1, seed, step=2):
    """빛나는 글줄: 줄마다 차례로 밝아짐"""
    a0, a1 = col(c0), col(c1)

    def fn(a, f):
        t = Art(a.h, a.w)
        text_rows(t, "#ffffff", seed, 2, a.h - 2, 2, a.w - 2, step)
        for r in range(a.h):
            k = beat(f, -r / float(a.h))
            for c in range(a.w):
                if t.a[r, c, 3] > 0:
                    a.a[r, c] = a0 * (1 - k) + a1 * k
    return fn


def glow_fig(rows, c0, c1, key="g", also=None):
    """숨 쉬는 그림 (key 글자) + 그대로 빛나는 글자 (also)"""
    a0, a1 = col(c0), col(c1)

    def fn(a, f):
        k = beat(f, 0.25)
        a.stamp(rows, {**(also or {}), key: tuple(a0 * (1 - k) + a1 * k)})
    return fn


def gem(d, at, r, mat, t=1.0, emit=15):
    K.gem(d, at[1], at[2], r, t, mat, x=at[0], emit=emit, name="gem")


def ribbon(b, c0, c1, n=5.5, z=1.0, x=-1.4):
    """책갈피 끈 (등 아래로 늘어짐 — 끝이 갈라짐)"""
    a = Art(int(n), 3)
    for r in range(a.h):
        for c in range(3):
            a.put(r, c, c1 if c == 1 else c0)
    a.a[-1, 1, 3] = 0
    T.solid(T.flat_put(b.d), a, x - 0.25, x + 0.25, -HH + 0.8, z - 1.5, (c1, c0, c0, c0), 0, name="ribbon")


def crest(b, rows, legend, x0, x1, y_top, z0, sides, emit=0):
    """등 위 · 아래에 서는 판 (접히지 않음)"""
    a = Art(len(rows), max(len(r) for r in rows)).stamp(rows, legend, 0, 0)
    T.solid(T.flat_put(b.d), a, x0, x1, y_top, z0, sides, emit, name="crest")


def emblem(rows, legend):
    return lambda a: a.stamp(rows, legend)


# ------------------------------------------------------------ 일반 등급


def trainee():
    """수련장의 연습 책: 나무 표지 · 엇갈린 목검 · 빨간 끈 · 빨간 참 잘했어요 도장"""
    b = Book("수련생", hx("#7a3a0e", "#a4581a", "#c87c2a", "#e6a04c"), steps(6, "#c8904c", "#ffcc70", "#ffe8b0"), hx("#50260f", "#7a3e1a", "#a65c2a", "#d08644"), CREAM, "#8a5a2c", "#5a2c0e", "#c8a878")
    x = ["w.......w", "ww.....ww", ".ww...ww.", "..ww.ww..", "...www...", "...www...", "..ww.ww..", "rrw...wrr", ".rr...rr.", "rr.r.r.rr", "r.......r"]
    b.covers(emblem(x, {"w": "#ffe8b0", "r": "#ec383a"})).spine(ribs=(-5, 5), pal=hx("#80101a", "#bc1a24", "#ec383a", "#ff7262"), rib=steps(4, "#c8904c", "#ffe2a0"))
    stamp = ["..rrr..", ".r...r.", "r.r.r.r", "r.....r", "r.rrr.r", ".r...r.", "..rrr.."]
    b.pages(writer("#8a5a2c", 3), writer("#8a5a2c", 8, stamp, {"r": "#e0303a"}))
    ribbon(b, "#bc1a24", "#ff5a4c")
    return b.d


def iron():
    """대장간 장부: 못 박은 쇠판 · 모루 · 매달린 자물쇠"""
    plate = hx("#3a5270", "#54749a", "#7c9cc0", "#a8c4e0")
    b = Book("철", plate, steps(6, "#8ca8c8", "#c6dcf2", "#f4faff"), hx("#20272f", "#38434f", "#5a6a7c", "#8a9cb0", "#c0d0e0"), CREAM, "#5a4634", "#1c2632", "#54200c")
    an = ["...hhh...", "..hhHhh..", "ggggggggg", "gggggggg.", ".ggggggg.", "...ggg...", "...ggg...", "..ggggg..", ".ggggggg.", ".ggggggg."]
    b.covers(emblem(an, {"g": "#eaf4ff", "h": "#ff7a14", "H": "#ffe070"}), t=1.9).spine(ribs=(-6, 6), pal=hx("#2e0e04", "#54200c", "#823814", "#b05824"), rib=b.metal)
    b.corners(4.0, stud=b.rim)
    b.pages(writer("#5a4634", 11), writer("#5a4634", 12, ["ggggggg", ".ggggg.", "..ggg..", ".ggggg."], "#c8561c"))
    T.chain(b.d, 1.6, -HH - 0.6, 0.0, 1 if ICON else 2, b.metal, lock=hx("#8a4e08", "#cc8a1c", "#f6bc3c", "#ffe48c"))
    return b.d


def field():
    """농사책: 짚을 엮은 표지 · 이삭 · 멧돼지 엄니"""
    straw = hx("#a86410", "#d08c14", "#f0b424", "#ffd44c")
    b = Book("들녘", straw, steps(6, "#e8a83c", "#ffe8b4", "#fffaf0"), hx("#542a0e", "#80461c", "#ac6a32", "#d4965a"), CREAM, "#4a7a1c", "#6a3408", "#8a5a20")
    ear = ["....g....", "...ggg...", "g..ggg..g", "gg..g..gg", ".gg.g.gg.", "g.ggggg.g", "gg..g..gg", ".gg.g.gg.", "..ggggg..", "....g....", "...rrr...", "....g...."]

    def cov(a):
        for r in range(2, H - 2):
            for c in range(1, 11):
                if (r + 2 * c) % 4 == 0:
                    a.put(r, c, tuple(a.a[r, c, :3] * 0.84))
        a.stamp(ear, {"g": "#7a3c04", "r": "#d83c1c"})
        a.stamp(ear, {"g": "#fff4b4"}, r0=(H - len(ear)) // 2 - 1, c0=2)
    b.covers(cov).spine(ribs=(-7.5, 7.5), rib=hx("#3a9018", "#74cc30", "#c0f468"))
    tusk = steps(8, "#d09a5c", "#f6dca8", "#fffaf0")
    for s in b.each():
        for (y0, w0, y1, w1, wd) in ((-7.5, 12.5, -6.0, 17.0, 3.6), (-6.2, 16.6, -2.2, 18.4, 2.9), (-2.4, 18.4, 1.6, 17.6, 2.1), (1.4, 17.6, 4.2, 15.9, 1.3)):
            p0, p1 = s.spot(1.0, y0, w0), s.spot(1.0, y1, w1)
            T.bar(b.d, p0, p1, wd, tusk, 4, lv=3.5 + (y0 + 8) * 0.28, grow=0.5)
    b.pages(writer("#4a7a1c", 21), writer("#4a7a1c", 22, ear[:9], "#c8860c"))
    return b.d


def redsand():
    """사막 신전의 책: 계단 모양 사암 판 · 청록 태양 눈"""
    stone = hx("#9a3414", "#c85424", "#ee7c3c", "#ffa868")
    b = Book("붉은 모래", stone, steps(6, "#f09050", "#ffc890", "#ffeccc"), hx("#481410", "#70241a", "#9a3c28", "#c46040"), steps(6, "#b08850", "#dcb87c", "#f8e0b0", "#fff4d8"), "#8a2c14", "#4c140a", "#70241a")
    eye = ["....t....", ".t.....t.", "...ttt...", "..taaat..", "ttaakaatt", "..taaat..", "...ttt...", ".t.....t.", "....t...."]
    lg = {"t": "#34e0c4", "a": "#fff2c0", "k": "#06403c"}
    b.covers(emblem(eye, lg), t=1.9).spine(ribs=(-8, 8), pal=hx("#06605c", "#0fa090", "#34e0c4", "#a4fff0"), rib=b.rim)
    for s in b.each():
        for i, (w1, h) in enumerate(((11.6, 2.0), (8.0, 2.0), (4.6, 2.0))):
            y = HH + 2.0 * i
            a = Art(2, int(w1)).grad(stone, lambda r, c, i=i: 0.62 + 0.1 * i - 0.22 * r)
            s.box(0.1, 1.8, y, y + h, 0.9, w1, {"cover": a, "page": a, "top": tuple(b.rim[-1]), "edge": tuple(b.rim[2]), "*": tuple(stone[1])}, 0, name="step")
    b.pages(writer("#8a2c14", 31, step=3), figure(eye, {"t": "#1c9c8c", "a": "#ffdf9c", "k": "#70241a"}))
    return b.d


def coral():
    """조개 책: 펼치면 커다란 가리비 · 산호 가지 · 진주"""
    sh = hx("#dc2440", "#ff5044", "#ff8468", "#ffbe9c", "#ffe8d4")
    b = Book("산호", sh, steps(6, "#ffb498", "#ffdcc4", "#fff6ea"), hx("#073e3d", "#0f6660", "#1c978c", "#48d2c0"), steps(6, "#e0a890", "#ffd8c4", "#fff2ea", "#ffffff"), "#1c978c", "#a00c30", "#ffc8b0")
    d = b.d

    def fan(s):
        h, w = H + 1, W + 1
        a = Art(h, w)
        for r in range(h):
            for c in range(w):
                y, z = (h - 1 - r) + 3.5, c + 1.0
                R = math.hypot(y, z * 1.12)
                th = math.degrees(math.atan2(z * 1.12, y))
                if R > 22.0 + 0.9 * math.cos(math.radians(th * 360 / 15.0)) or (r > h - 4 and c > w - 1 - (r - (h - 4)) * 2):
                    continue
                k = (th % 15.0) / 15.0
                q = 0.08 + 0.55 * (R / 22.0) + (0.3 if 0.3 < k < 0.8 else -0.1 if k < 0.16 else 0.1)
                a.a[r, c, :3] = sh[int(round(min(1, max(0, q)) * 4))]
                a.a[r, c, 3] = 255
                if R > 19.9:
                    a.a[r, c, :3] = b.rim[4]
        return a
    for s in b.each():
        a = fan(s)
        back = Art(a.h, a.w, "#ffe0d0")
        T.solid(T.half_put(s), a, 0, 1.6, HH + 1.5, 0.6, (tuple(b.rim[4]), tuple(b.rim[2]), tuple(sh[0]), tuple(b.rim[2])), 2, back=back, name="shell")
        for (y0, w0, y1, w1, wd) in ((-6.5, 10.5, -3.0, 15.8, 2.6), (-3.2, 15.6, 2.0, 16.6, 2.2), (-3.0, 15.4, -4.6, 18.6, 1.8), (1.6, 16.4, 4.6, 14.6, 1.7), (1.4, 16.6, 4.0, 18.8, 1.6)):
            T.bar(d, s.spot(0.8, y0, w0), s.spot(0.8, y1, w1), wd, hx("#a00c30", "#dc2440", "#ff5044", "#ff9c84"), 3, lv=1.6 + 0.12 * (y0 + 7), grow=0.4)
    b.spine(ribs=(-7.5,), pal=b.metal, rib=steps(4, "#ffae1c", "#ffdc68", "#fff6cc"))
    b.pages(writer("#1c978c", 41), figure(["...g...", "..ggg..", "gg.g.gg", ".g.g.g.", ".g.g.g.", "..ggg..", "...g..."], {"g": "#ff7a5c"}), h=H - 5)
    gem(d, (-5.4, 0.0, 0.0), 2.6, K.gem_mat("#e0a0a0", "#ffd0c4", "#fff0ea", "#ffffff", "#ffffff", still=True), 1.5, 8)
    return d


def bamboo():
    """죽간: 대쪽을 붉은 끈으로 엮은 책 · 붉은 술"""
    cane = hx("#3c9a20", "#58bc28", "#8ce044", "#c8f484", "#f0ffc0")
    pith = steps(6, "#d8b45c", "#f6e09a", "#fff8d8")
    b = Book("대나무", cane, steps(6, "#c4f47c", "#e6ffb4", "#fbffe6"), hx("#28601e", "#44882e", "#72b850"), pith, "#3c2410")
    red = hx("#8c141c", "#d02c2c", "#ff6858", "#ffa898")
    ht = {0: 0.0, 1: 1.6, 2: -0.8, 3: 1.2, 4: 0.2}
    for s in b.each():
        for i in range(5):
            w0 = 0.2 + 2.75 * i
            h0, h1 = -HH - 0.5 + ht[(i * 3) % 5] * 0.6, HH + 0.8 + ht[i]
            n = int(round(h1 - h0))
            out, inn = Art(n, 3), Art(n, 3)
            for r in range(n):
                node = (r + 2 * i) % 7 == 3
                for c in range(3):
                    out.a[r, c] = col(tuple(cane[4 if node else min(3, max(0, 2 + (1 if c == 1 else 0) - (1 if c == 0 else 0)))]))
                    inn.a[r, c] = col(tuple(pith[min(5, 3 + (c == 1) + (1 if i % 2 else 0))]))
            rnd = np.random.RandomState(50 + i + 10 * s.sg)
            for r in range(2, n - 4, 4):
                inn.stamp([["###", ".#.", "#.#"], ["#.#", "###", ".#."], [".#.", "###", "#.#"], ["###", "#.#", "###"]][rnd.randint(4)], {"#": "#6a3c14"}, r0=r, c0=0)
            s.box(-0.9, 1.2, h0, h1, w0, w0 + 2.45, {"cover": out, "page": inn, "top": tuple(pith[5]), "bottom": tuple(cane[0]), "edge": tuple(cane[2]), "hinge": tuple(cane[0])}, 2, name="slat")
        for y in (-5.5, 5.5):
            s.box(-1.3, 1.6, y - 0.8, y + 0.8, 0.0, 14.2, {**shaded(red, 2), "cover": Art(1, 14).grad(red, lambda r, c: 0.75 if c % 3 else 0.3), "page": Art(1, 14).grad(red, lambda r, c: 0.75 if c % 3 else 0.3)}, 2, name="cord")
    T.bar(b.d, (1.4, 5.5, 0), (1.4, -HH - 2.0, 0), 1.2, red, 2, lv=1.4)
    block(b.d, 0.4, 2.4, -HH - 3.6, -HH - 1.6, -1.2, 1.2, shaded(steps(4, "#ffac34", "#ffdc74", "#fff6c4"), 2), 12, name="knot")
    block(b.d, 0.2, 2.6, -HH - 9.0, -HH - 3.6, -1.5, 1.5, {"*": Art(5, 3).grad(red, lambda r, c: 0.35 + 0.3 * (c % 2) + 0.06 * r)}, 2, name="tassel")
    return b.d


def steel():
    """기사의 교본: 책등이 그대로 한 자루 칼 · 방패 문장"""
    wine = hx("#4c0c16", "#7c1622", "#a8262e", "#cc3c40")
    b = Book("강철", wine, steps(6, "#8494b6", "#c8d8f8", "#f6faff"), hx("#232838", "#3a4258", "#5c6880", "#8c9ab4", "#c8d4ec"), IVORY, "#7c1622", "#20060a", "#38425c")
    sh = ["ggggggggg", "gsssgsssg", "gsssgsssg", "gsssgsssg", "ggggggggg", "gsssgsssg", "gsssgsssg", ".gssgssg.", "..gsgsg..", "...ggg...", "....g...."]
    b.covers(emblem(sh, {"g": "#ffd45c", "s": "#dfe9ff"})).corners(4.2)
    st = steps(8, "#5a6888", "#a4b4d4", "#e8f0ff", "#ffffff")
    d = b.d
    blade = Art(21, 3)
    for r in range(21):
        for c in range(3):
            blade.a[r, c] = col(tuple(st[(3, 7, 5)[c]]))
    block(d, 0.4, 2.8, -HH - 4.0, HH - 2.0, -1.6, 1.6, {"east": blade, "west": blade, "north": tuple(st[2]), "south": tuple(st[4]), "up": tuple(st[7]), "down": tuple(st[1])}, 4, name="blade")
    T.prism(d, (1.6, -HH - 3.9, 0.0), 180, 3.4, 3.2, st, 4, 2, t=1.0)
    brass = hx("#8a4e08", "#cc8a1c", "#f6bc3c", "#ffe48c")
    block(d, 0.0, 3.2, HH - 2.2, HH + 0.2, -6.0, 6.0, shaded(brass, 2), 4, name="guard")
    for z in (-6.0, 6.0):
        block(d, -0.3, 3.5, HH - 2.8, HH + 1.0, z - 1.2, z + 1.2, shaded(brass, 2.4), 4, name="guard")
    block(d, 0.7, 2.5, HH + 0.2, HH + 5.2, -1.0, 1.0, {"*": Art(5, 2).grad(wine, lambda r, c: 0.9 if r % 2 else 0.35)}, 0, name="grip")
    gem(d, (1.6, HH + 6.4, 0.0), 2.2, K.gem_mat("#5c0a14", "#b01824", "#f04a44", "#ff9c84", "#ffffff", still=True), 1.3, 8)
    b.pages(writer("#7c1622", 61), writer("#7c1622", 62, sh[4:], {"g": "#c8941c", "s": "#a8b8d8"}))
    return d


def wolfbone():
    """사냥꾼의 책: 늑대 머리뼈 · 등뼈 책등 · 털 · 송곳니"""
    hide = hx("#381a10", "#58301e", "#7c4a30", "#a46c4a")
    bone = steps(8, "#b8763a", "#eab878", "#ffe2ac", "#fff8e0")
    b = Book("늑대뼈", hide, bone, bone, CREAM, "#6a2c14", "#1c0c08", "#3a5278")
    wolf = ["b.......b", "bb.....bb", "bb.....bb", "bbb...bbb", "bbbbbbbbb", "bkkbbbkkb", "bkebbbekb", ".bbbbbbb.", "..bbbbb..", "..bkkkb..", "...bkb...", "..w.b.w.."]
    b.covers(lambda a: a.stamp(wolf, {"b": "#fff0cc", "k": "#1c0c08", "e": "#5cd0ff", "w": "#ffffff"}, r0=5))
    d = b.d
    for y in range(-8, 10, 4):
        block(d, 0.2, 3.2, y - 1.5, y + 1.5, -1.7, 1.7, shaded(bone, 5), 2, name="vertebra")
        block(d, 1.0, 4.4, y - 0.7, y + 0.9, -0.7, 0.7, shaded(bone, 4), 2, name="vertebra")
    block(d, 0.5, 2.4, -HH, HH, -1.2, 1.2, shaded(hide, 1), 0, name="spine")
    fur = hx("#3a5278", "#5c80ac", "#94b8dc", "#d8ecff")
    for s in b.each():
        a = Art(5, 14)
        drop = [3, 4, 3, 4, 3, 3, 4, 3, 3, 4, 3, 3, 4, 3]
        for c in range(14):
            for r in range(drop[c]):
                a.a[r, c] = col(tuple(fur[max(0, 3 - r) if (c + r) % 3 else max(0, 2 - r)]))
        T.solid(T.half_put(s), a, -0.7, 2.4, HH + 2.0, 0.6, (tuple(fur[3]), tuple(fur[2]), tuple(fur[0]), tuple(fur[1])), 1, name="fur")
        for y, n in ((-1.5, 3.4), (-5.0, 4.2), (-8.5, 3.0)):
            for i, (h, e) in enumerate(((1.25, n * 0.55), (0.65, n))):
                s.box(0.4, 1.8, y - h, y + h * 0.7, 14.1 + (0 if i == 0 else n * 0.55), 14.1 + e, shaded(bone, 5 + i), 3, name="fang")
    b.pages(writer("#6a2c14", 71), writer("#6a2c14", 72, wolf[:11], {"b": "#a86a3c", "k": "#fbeecb", "e": "#2c8ce0"}))
    return d


def ice():
    """얼음 속의 책: 언 열매 가지 · 눈 쌓인 위 · 고드름"""
    ic = hx("#1692dc", "#3cb8f4", "#78dcff", "#b8f2ff", "#eafdff")
    b = Book("얼음", ic, steps(6, "#a8ecff", "#dcfaff", "#ffffff"), hx("#142450", "#223a78", "#3a5ca8", "#6488d4"), COLD, "#2c6cb0", "#0a5ca8", "#86e8ff", glow=3)

    def cov(a):
        for r in range(1, H - 1):
            for c in range(1, 12):
                if (r + c) % 11 in (0, 1, 2):
                    a.a[r, c, :3] = a.a[r, c, :3] * 0.5 + 255 * 0.5
        a.stamp(["......t..", ".....t.r.", ".r..t.rR.", "rR.t..r..", "r..t.....", "..tt..r..", "..t.trR..", ".r.t..r..", "rR.t.....", "r.t......", "..t......", ".t......."],
                {"t": "#5a3a2e", "r": "#ff3a44", "R": "#ffc0b8"})
    b.covers(cov).spine(ribs=(), pal=ic, w=2.0)
    snow = hx("#a8cce8", "#dcf2ff", "#ffffff")
    for s in b.each():
        a = Art(4, 15)
        drip = [2, 2, 3, 4, 2, 2, 3, 2, 2, 4, 3, 2, 3, 2, 2]
        for c in range(15):
            for r in range(drip[c]):
                a.a[r, c] = col(tuple(snow[2 if r < 2 else 1]))
        T.solid(T.half_put(s), a, -1.0, 2.6, HH + 1.6, 0.0, (tuple(snow[2]), tuple(snow[1]), tuple(snow[0]), tuple(snow[1])), 3, name="snow")
        for w, n in ((3.0, 3.0), (6.4, 5.6), (9.0, 2.6), (12.4, 4.4)):
            p = s.spot(0.8, -HH + 0.4, w)
            T.prism(b.d, p, 180, n + 0.6, 2.2, ic, 6, 2, t=0.8)
    b.pages(writer("#2c6cb0", 81), figure(["...g...", ".g.g.g.", "..ggg..", "ggggggg", "..ggg..", ".g.g.g.", "...g..."], {"g": "#3cb8f4"}))
    return b.d


def volcanic():
    """화산 기록: 키가 다른 검붉은 돌기둥 · 노란 유황 분화구"""
    rk = hx("#5c1014", "#8c1c1c", "#c03428", "#ee6444", "#ffa480")
    b = Book("화산암", rk, steps(6, "#ff8c5c", "#ffc8a0", "#fff0e0"), hx("#1e1014", "#362024", "#54363a", "#7c5656"), steps(6, "#6c5450", "#a08478", "#d0b8a8", "#f0e0d0"), "#3a1416", "#1e080a", "#362024")
    sulf = {"y": "#ffe81c", "Y": "#fffbb0", "k": "#2c0c10"}
    vol = ["....y....", ".y..Y..y.", "...yYy...", "..y.y.y..", "...yYy...", "..kyYyk..", "..kkykk..", ".kkkykkk.", ".kkyykkk.", "kkkykkykk", "kkyykkyyk"]
    tops = (0.4, 2.6, 1.2, 4.0)
    for s in b.each():
        for i in range(4):
            w0, w1 = 0.9 + 3.3 * i, 0.9 + 3.3 * (i + 1) - 0.1
            y1 = HH + tops[i]
            n = int(round(y1 + HH))
            a = Art(n, 3)
            for r in range(n):
                for c in range(3):
                    q = 0.30 + 0.5 * (1 - r / float(n)) + (0.16 if c == 2 else -0.08 if c == 0 else 0)
                    a.a[r, c] = col(tuple(rk[int(round(min(1, q) * 4))]))
            a.rect(0, 1, 0, 3, tuple(b.rim[3]))
            off = int(round(tops[i]))
            for r, line in enumerate(vol):
                for c in range(3):
                    j = 3 * i + c - 2
                    if 0 <= j < 9 and line[j] in sulf:
                        a.put(r + off + 5, c, sulf[line[j]])
            e = 0.5 * (i % 2)
            s.box(0 - e * 0.4, 1.6 + e, -HH - (0.6 if i % 2 else 0), y1, w0, w1, {"cover": a, "page": tuple(rk[1]), "top": tuple(b.rim[4]), "bottom": tuple(rk[0]), "edge": tuple(rk[3]), "hinge": tuple(rk[0])}, 3, name="column")
    b.spine(ribs=(-7,), rib=hx("#a88400", "#e4c400", "#fff02c"), over=3.0)
    b.pages(writer("#3a1416", 91), figure(vol, {"y": "#e0501c", "Y": "#ff9c2c", "k": "#6c2420"}))
    return b.d


def _cracks(h, w, seed, n, wide, aspect=1.0):
    """갈라진 금 (가까운 두 씨앗까지의 거리가 비슷한 칸)"""
    rnd = np.random.RandomState(seed)
    P = np.stack([rnd.rand(n) * h, rnd.rand(n) * w * aspect], axis=1)
    out = np.zeros((h, w), bool)
    for r in range(h):
        for c in range(w):
            q = np.sort(np.hypot(P[:, 0] - r - 0.5, P[:, 1] - (c + 0.5) * aspect))
            out[r, c] = q[1] - q[0] < wide
    return out


def lava():
    """굳다 만 용암의 책: 검은 딱지 사이로 끓는 금 · 아래로 떨어지는 용암"""
    cr = hx("#1a1214", "#2c2022", "#44363a", "#64545a")
    mg = steps(8, "#d81c00", "#ff4404", "#ff8a10", "#ffc83c", "#fff0a0")
    b = Book("용암석", cr, steps(6, "#ff6a08", "#ffbe38", "#fff0a0"), hx("#171012", "#2c2224", "#483a3a", "#6c5a56"), mg, "#1a0c0c", "#080506", "#d83404", rim_glow=14)
    d = b.d
    for s in b.each():
        k = _cracks(H, W, 7 if s.sg < 0 else 19, 8, 0.62)

        def art(f, k=k):
            a = cover_art(cr, b.rim, "#0c0708")
            for r in range(1, H - 1):
                for c in range(0, W - 1):
                    if k[r, c]:
                        q = 0.45 + 0.35 * beat(f, r / 19.0) + 0.2 * (1 - r / 19.0)
                        a.a[r, c] = col(tuple(mg[int(q * 7)]))
            return a
        s.box(0, 1.7, -HH, HH, 0.9, 0.9 + W, {"cover": frames(art), "page": "#ff5a08", "top": tuple(b.rim[5]), "bottom": tuple(mg[2]), "edge": tuple(b.rim[3]), "hinge": tuple(cr[0])}, 9, name="cover")
        for w, n in ((4.0, 3.4), (8.6, 6.0), (12.0, 3.0)):
            T.prism(d, s.spot(0.8, -HH + 0.3, w), 180, n, 2.3, mg, 14, 2, t=0.9)
    b.spine(ribs=(-6, 6), pal=cr, rib=mg)
    isle = _cracks(H - 3, W - 1, 33, 7, 0.9)

    def page(a, f):
        for r in range(a.h):
            for c in range(a.w):
                if not isle[r, c]:
                    a.a[r, c, :3] = cr[2 if r % 5 else 1]
    b.pages(page, page, emit=10, sheet=False)
    return d


def riftstone():
    """정동석 책: 잿빛 껍질이 갈라지고 보라 수정이 돋음"""
    sh = hx("#2c3850", "#46567a", "#6c80a4", "#9cb0d0")
    cy = steps(8, "#5c14b8", "#9838f0", "#cc80ff", "#f4d4ff", "#ffffff")
    b = Book("균열석", sh, steps(6, "#7c8cb0", "#c0cce8", "#ecf2ff"), hx("#1a2236", "#2e3a56", "#4a5a7c", "#7486a8"), steps(6, "#a890d0", "#d4c4f0", "#f4ecff", "#ffffff"), "#7420c8", "#141c2c", "#3e2a64")
    geo = ["...kkk...", ".kkpppkk.", ".kpppppk.", "kpphhhppk", "kphwwhppk", "kphwwhppk", "kpphhhppk", ".kpppppk.", ".kkpppk..", "...kkk..."]
    b.covers(emblem(geo, {"k": "#1e1434", "p": "#9838f0", "h": "#d890ff", "w": "#fff4ff"})).spine(ribs=(-7, 7), rib=cy)
    d = b.d
    for s in b.each():
        sg = s.sg
        for y, w, ang, n, wd in ((6.5, 12.0, 34, 9.0, 4.0), (7.5, 9.0, 10, 7.0, 3.0), (3.0, 13.2, 66, 6.0, 2.8), (-7.5, 12.6, 128, 6.5, 3.0)):
            T.prism(d, s.spot(0.9, y, w), sg * ang, n, wd, cy, 11, 3)
    gem(d, (3.6, 0, 0), 2.6, K.gem_mat("#5c14b8", "#9838f0", "#cc80ff", "#f4d4ff", "#ffffff"), 0.9)
    b.pages(glow_text("#9838f0", "#e0a0ff", 101), glow_fig(["...g...", "..g.g..", ".g...g.", "g..g..g", "g.g.g.g", "g..g..g", ".g...g.", "..g.g..", "...g..."], "#9838f0", "#e8b0ff"), glow=10)
    return d


def voidstone():
    """깨져 떠 있는 비석 책: 푸른 글자 · 떨어져 나간 조각"""
    st = hx("#1e1e46", "#32326e", "#4a4a96", "#6c6cc4")
    b = Book("공허석", st, steps(6, "#5c5cc8", "#9494f4", "#d4d4ff"), hx("#14142c", "#242446", "#3a3a68", "#5e5e98"), steps(6, "#14142c", "#1e1e42", "#2a2a58", "#38386e"), "#78d8ff", "#0c0c20", "#14142c")
    d = b.d
    gl = ["...ggg...", ".gg.g.gg.", ".g..g..g.", "g..g.g..g", "gggg.gggg", "g..g.g..g", ".g..g..g.", ".gg.g.gg.", "...ggg..."]
    for s in b.each():
        full = cover_art(st, b.rim, "#0c0c20", emblem(gl, {"g": "#8ce4ff"}))
        brk = lambda r, c: c - 8.5 > (r - 1) * 0.9 + (0.8 if r % 3 == 0 else 0)  # noqa: E731
        brk2 = lambda r, c: c - 7 > (H - 2 - r) * 1.3 + (0.7 if r % 2 else 0)  # noqa: E731
        side = (tuple(b.rim[3]), tuple(b.rim[1]), tuple(st[0]), tuple(st[0]))
        main = full.copy().holes(lambda r, c: brk(r, c) or brk2(r, c))
        T.solid(T.half_put(s), main, 0, 1.8, HH, 0.9, side, 3, back=Art(H, W, "#1e1e46"), name="cover")
        T.solid(T.half_put(s), full.copy().holes(lambda r, c: not brk(r, c)), 0.3, 2.1, HH + 2.6, 2.9, side, 5, name="shard")
        T.solid(T.half_put(s), full.copy().holes(lambda r, c: not brk2(r, c)), -0.2, 1.6, HH - 1.4, 2.8, side, 5, name="shard")
        q = s.spot(1.0, 2.5, 18.0)
        T.prism(d, (q[0], q[1], q[2]), 0, 3.4, 2.2, steps(6, "#32326e", "#6c6cc4", "#c8c8ff"), 6, 2)
    b.spine(ribs=(-6.5, 0, 6.5), pal=b.metal, rib=steps(4, "#4c8cc0", "#84c4ec", "#dff6ff"))
    b.pages(glow_text("#4ca8e0", "#c4f2ff", 111), glow_fig(gl, "#4ca8e0", "#d8f8ff"), glow=14)
    return d


def granite():
    """돌판 책: 둥근 머리의 비석 둘 · 청동 띠 · 새긴 글"""
    gr = hx("#9a786a", "#c09c8c", "#e4c8b8", "#fbeadf")
    b = Book("화강암", gr, steps(6, "#e0c8b4", "#fff4e8", "#ffffff"), hx("#4c1a06", "#a04408", "#e07414", "#ffac40", "#ffe098"), steps(6, "#a48878", "#ccb0a0", "#ecd8ca", "#fff6ee"), "#6a4a3c", "#60463e", "#c09c8c")
    d = b.d
    arch = ["..ggkgg..", ".gg.k.gg.", "gg.....gg", "g.......g", "g..ggg..g", "g.ggggg.g", "g.ggggg.g", "g.ggggg.g", "g.ggggg.g", "ggggggggg"]
    n = H + 4
    for s in b.each():
        a = Art(n, W)
        for r in range(n):
            for c in range(W):
                if math.hypot(max(0.0, 7.0 - r), max(0.0, c - 5.5) if c > 5 else max(0.0, 2.5 - c)) > 7.3:
                    continue
                rnd = np.random.RandomState(r * 31 + c * 17 + 5)
                q = 0.62 + 0.3 * (1 - r / float(n)) - 0.1 + 0.14 * (rnd.rand() - 0.5)
                a.a[r, c] = col(tuple(gr[int(round(min(1, max(0, q)) * 3))]))
        m = a.a[..., 3] > 0
        for r in range(n):
            for c in range(W):
                if m[r, c] and (r == 0 or c == W - 1 or r == n - 1 or not m[r - 1, c] or (c + 1 < W and not m[r, c + 1])):
                    a.a[r, c] = col(tuple(b.rim[3]))
        a.stamp(arch, {"g": "#8a5a44", "k": "#ffac40"}, r0=7)
        pg = a.copy()
        pg.a[..., :3] = np.where(m[..., None], gr[2] * 0.97, 0)
        text_rows(pg, "#7a5444", 121 + s.sg, 5, n - 3, 2, W - 2, 2)
        T.solid(T.half_put(s), a, -1.0, 2.0, HH + 3.0, 0.9, (tuple(b.rim[5]), tuple(gr[2]), tuple(gr[0]), tuple(gr[0])), 1, back=pg, name="slab")
        for y in (-7.0, 3.4):
            s.box(-1.4, 2.5, y - 1.1, y + 1.1, 0.9, 14.5, shaded(b.metal, 2.6), 4, faces=("cover", "edge", "top", "bottom"), name="band")
            s.box(2.5, 3.2, y - 0.9, y + 0.9, 11.2, 13.0, shaded(b.metal, 3.6), 5, name="stud")
    b.spine(ribs=(-7, 3.4), w=1.5, x=(-0.6, 2.4), pal=b.metal, rib=b.metal)
    return d


# ------------------------------------------------------------ 희귀 등급


def bluesteel():
    """왕립 기사단의 마도서: 겹친 푸른 강판 · 기사 십자 · 사파이어"""
    st = hx("#123a94", "#1c5ad4", "#3488f8", "#6cbcff", "#b0e0ff")
    b = Book("푸른 강철", st, steps(6, "#6cb4ff", "#b8e0ff", "#f0faff"), hx("#1b2331", "#303b4e", "#50607a", "#8093ae", "#b8cce4"), COLD, "#1c5ad4", "#0a1c4c", "#0e2a70", glow=3, rim_glow=9)
    cross = ["..ggggg..", "...ggg...", "g..ggg..g", "ggg.g.ggg", "ggggsgggg", "ggg.g.ggg", "g..ggg..g", "...ggg...", "..ggggg.."]
    b.covers(emblem(cross, {"g": "#e8f6ff", "s": "#1c5ad4"})).corners(4.4, stud=b.rim).spine(ribs=(-7.5, -2.5, 2.5, 7.5), rib=b.rim)
    saph = K.gem_mat("#0f2a78", "#1f57d0", "#4f93ff", "#a6d0ff", "#ffffff", still=True)
    d = b.d
    for s in b.each():
        gem(d, s.spot(2.2, 0.0, 7.4), 2.5, saph, 0.9, 9)
        for i, (w0, w1, h) in enumerate(((1.4, 12.4, 1.6), (3.2, 10.6, 1.5), (5.2, 8.6, 1.5))):  # 위에 겹친 강판 세 단
            y = HH + sum((1.6, 1.5)[:i])
            s.box(0.1, 1.7, y, y + h, w0, w1, {**shaded(st, 2.4 + 0.5 * i), "top": tuple(b.rim[5])}, 5, name="plate")
    b.pages(glow_text("#3488f8", "#1c4cc0", 131), figure(cross, {"g": "#3488f8", "s": "#ffffff"}))
    return d


def scorpion():
    """전갈 책: 마디진 등딱지 · 등에서 솟아 앞으로 휘는 독침"""
    sh = hx("#74120c", "#b02812", "#e64c18", "#ff7e28", "#ffb050")
    b = Book("전갈", sh, steps(6, "#ff9c34", "#ffcc70", "#fff0c0"), hx("#200a0c", "#381416", "#5a2624", "#86423a"), CREAM, "#5a8c0c", "#3c0808", "#4e3416")
    d = b.d

    def art(s):
        a = Art(H, W)
        for r in range(H):
            k = r % 4
            for c in range(W - (1 if k == 3 else 0)):
                q = (0.85, 0.62, 0.42, 0.12)[k] + 0.12 * c / W
                a.a[r, c] = col(tuple(sh[int(round(min(1, q) * 4))]))
                if c >= W - 2 - (k == 3):
                    a.a[r, c] = col(tuple(b.rim[4 if k < 2 else 1]))
        return a.stamp(["...g...", "..g.g..", ".g...g.", "g..g..g", "g.ggg.g", ".g...g.", "..ggg.."], {"g": "#4a0c0a"}, c0=3)
    for s in b.each():
        a = art(s)
        T.solid(T.half_put(s), a, 0, 1.8, HH, 0.9, (tuple(b.rim[5]), tuple(b.rim[3]), tuple(sh[0]), tuple(sh[0])), 2, back=Art(H, W, "#4e3416"), name="shell")
        for y, w0, w1, h in ((-6.2, 13.4, 17.6, 2.4), (-2.2, 13.6, 18.6, 2.2), (1.8, 13.4, 17.6, 2.0)):  # 옆 다리
            T.bar(d, s.spot(0.9, y, w0), s.spot(0.9, y + 2.4, w1), h, sh, 2, lv=2.2, t=0.9)
            T.bar(d, s.spot(0.9, y + 2.4, w1), s.spot(0.9, y - 1.4, w1 + 2.2), h * 0.66, sh, 2, lv=3.2, t=0.7)
    b.spine(ribs=(-6, -2, 2, 6), pal=sh, rib=b.metal)
    # 꼬리 (x-y 평면으로 휨 — 등 위로 솟아 종이 쪽으로)
    pts = [(2.2, 8.0, 3.8), (4.2, 12.6, 3.5), (4.2, 17.0, 3.2), (1.6, 20.6, 2.9), (-2.6, 21.8, 2.6)]
    for (xa, ya, w), (xb, yb, _) in zip(pts[:-1], pts[1:]):
        n = math.hypot(xb - xa, yb - ya)
        ang = -math.degrees(math.atan2(xb - xa, yb - ya))
        seg = Art(4, 3).grad(sh, lambda r, c: 0.9 - 0.2 * r + 0.1 * (c == 1))
        block(d, xa - w / 2, xa + w / 2, ya - 0.2, ya + n * 0.94, -w / 2, w / 2, {"*": seg, "up": tuple(sh[4]), "down": tuple(sh[0])}, 2, rot=("z", ang, (xa, ya, 0)), name="tail")
    xa, ya, _ = pts[-1]
    ven = steps(6, "#5a9c08", "#a8ec28", "#ecffa0")
    block(d, xa - 1.9, xa + 1.9, ya - 2.1, ya + 1.9, -1.9, 1.9, shaded(sh, 3.2), 2, rot=("z", 20.0, (xa, ya, 0)), name="bulb")
    for i, (w, n) in enumerate(((1.1, 2.6), (0.6, 2.6))):
        block(d, xa - 1.9 - w - 0.5 * i, xa - 1.9 + w - 0.5 * i, ya - 1.5 - n * (i + 1), ya - 1.5 - n * i + 0.3, -w, w, shaded(ven, 2 + 2 * i), 12, name="sting")
    b.pages(writer("#5a8c0c", 141), figure(["..g...g..", ".g.....g.", ".gg...gg.", "..g.g.g..", "..ggggg..", "...ggg...", "..ggggg..", "...ggg...", "..g.g.g..", "....g....", "...g.g..."], {"g": "#c04414"}))
    return d


def tide():
    """물결 책: 표지 가득 말려 오르는 파도 · 조개 걸쇠의 진주"""
    wa = hx("#0a3cb0", "#0e68e0", "#28a8ff", "#6cdcff", "#c8f8ff")
    b = Book("물결", wa, steps(6, "#8ce6ff", "#d0fbff", "#ffffff"), hx("#96225e", "#dc4a80", "#ff7c98", "#ffa4a8", "#ffd8c8"), COLD, "#0e68e0", "#06205c", "#0a3cb0", glow=4, rim_glow=10)
    d = b.d
    curl = ["....wwwww....",
            "..wwwccccww..",
            ".wwcc...ccww.",
            ".wc..www.ccw.",
            "wwc.wwcww.ccw",
            "wc..wc.cw.ccw",
            "wc..ww....ccw",
            "ccw..wwwwcccw",
            "cccw.....cccc",
            "ccccwwwcccccc"]

    def art(s):
        a = Art(H + 4, W)
        for r in range(a.h):
            for c in range(W):
                top = 4 - int(round(4.0 * (c / (W - 1.0)) ** 1.6))  # 바깥으로 솟는 물머리
                if r < top:
                    continue
                y = r - 4
                wob = math.sin(c * 0.75 + (0.8 if s.sg > 0 else 0)) * 1.1
                band = int((y + wob + 40) // 4)
                q = (0.15, 0.4, 0.28, 0.5)[band % 4] + 0.25 * (1 - r / float(a.h))
                a.a[r, c] = col(tuple(wa[int(round(min(1, q) * 4))]))
                if (y + wob + 40) % 4 < 0.9 and y > 9:
                    a.a[r, c] = col(tuple(b.rim[1]))
                if r == top or (c == W - 1):
                    a.a[r, c] = col(tuple(b.rim[5 if r < 9 else 2]))
        for i, line in enumerate(curl):
            for j, ch in enumerate(line):
                if ch != "." and a.a[i + 3, j, 3] > 0:
                    a.put(i + 3, j, tuple(b.rim[5]) if ch == "w" else tuple(wa[2]))
        return a
    for s in b.each():
        T.solid(T.half_put(s), art(s), 0, 1.8, HH + 4.0, 0.9, (tuple(b.rim[5]), tuple(b.rim[3]), tuple(wa[0]), tuple(b.rim[3])), 4, back=Art(H + 4, W, "#0e68e0"), name="wave")
    b.spine(ribs=(-7.5, 7.5), pal=wa, rib=b.metal)
    shell = ["..sSs..", ".sSsSs.", "sSsSsSs", "sSsSsSs", ".sSsSs.", "..sss.."]
    crest(b, shell, {"s": "#ff7c98", "S": "#ffd8c8"}, 2.6, 4.0, 3.0, -3.5, (b.metal[4], b.metal[2], b.metal[0], b.metal[2]), 5)
    gem(d, (4.6, 0.0, 0.0), 1.9, K.gem_mat("#e0709c", "#ff9cb8", "#ffccd2", "#fff0ec", "#ffffff", still=True), 0.9, 10)
    b.pages(glow_text("#1c78e8", "#58c8ff", 151), glow_fig(["...g...", "..g.g..", "..g.g..", ".g...g.", "g.....g", "g.g...g", "g..gg.g", ".g...g.", "..ggg.."], "#1c78e8", "#58c8ff"))
    return d


def thunder():
    """벼락 책: 먹구름 표지를 꿰뚫은 번개 · 부적 두 장"""
    cl = hx("#23165e", "#38268c", "#5440bc", "#7c66e4")
    bo = steps(8, "#f09000", "#ffc400", "#ffee30", "#ffffb0")
    b = Book("벼락", cl, bo[2:], hx("#1a1148", "#2f2080", "#4e3cb8", "#8672ea"), steps(6, "#a89cdc", "#d4ccf8", "#f4f0ff", "#ffffff"), "#d88c00", "#120a34", "#23165e", glow=2, rim_glow=13)
    bolt = [".....bbb.", "....bbb..", "...bbb...", "..bbb....", ".bbbbbb..", "....bbb..", "...bbb...", "..bbb....", ".bbbbb...", "...bb....", "..bb.....", "..b......"]

    def cov(a):
        for r, c, q in ((3, 2, 3), (3, 3, 3), (4, 1, 3), (4, 4, 2), (13, 8, 3), (13, 9, 3), (14, 7, 2), (14, 10, 3), (15, 8, 1), (5, 8, 2), (5, 9, 2), (6, 10, 1)):
            a.put(r, c, tuple(cl[q]))
        a.stamp(bolt, {"b": "#3a2400"}, r0=(H - 12) // 2 + 1, c0=3)
        a.stamp(bolt, {"b": "#ffe21a"})
        for r in range(H):
            for c in range(W):
                if tuple(a.a[r, c, :3]) == (255.0, 226.0, 26.0) and (c == 0 or tuple(a.a[r, c - 1, :3]) != (255.0, 226.0, 26.0)):
                    a.put(r, c, "#fffbc0")
    b.covers(cov)
    d = b.d
    # 책등 = 위아래로 튀어나온 번개
    for (y0, z0, y1, z1, w) in ((16.6 if ICON else 19.0, 2.0 if ICON else 3.2, 13.0, -2.2, 3.0), (13.2, -2.4, 12.6, 2.6, 2.6), (12.8, 2.4, 8.6, -0.6, 2.8), (-8.6, 0.6, -13.2, -2.6, 2.6), (-13.0, -2.6, -12.4, 1.8, 2.0), (-12.4, 1.8, -15.0 if ICON else -18.0, 0.4 if ICON else -1.4, 2.0)):
        T.bar(d, (1.6, y0, z0), (1.6, y1, z1), w, bo, 14, lv=4.6 if y0 > 0 else 3.0, t=1.1)
    b.spine(ribs=(-7, 7), pal=b.metal, rib=bo)
    for s in b.each():
        ta = Art(9, 4, "#f6f4ff").stamp(["....", "r..r", "rrrr", "..r.", ".rr.", "r..r", ".rr.", "..r.", "...."], {"r": "#cc2626"}, 0, 0)
        ta.rect(0, 1, 0, 4, "#cc2626")
        s.box(0.4, 1.0, -HH - 7.6, -HH + 0.6, 7.0, 11.0, {"cover": ta, "page": ta, "*": "#dcd6fa"}, 6, name="charm")
    b.pages(glow_text("#e09000", "#ffd21c", 161), glow_fig(["....gg", "...gg.", "..gg..", ".gggg.", "...gg.", "..gg..", ".gg...", ".g...."], "#e09000", "#ffd820"))
    gem(d, (4.2, 0, 0), 2.4, K.gem_mat("#d87a00", "#ffc000", "#ffee3c", "#fffcb4", "#ffffff"), 0.9)
    return d


def frost():
    """얼어붙은 책: 검은 쇠 표지를 뚫고 자란 얼음 기둥 · 늑대 털"""
    fe = hx("#142034", "#243a58", "#40648a", "#7aa0c2")
    icp = steps(9, "#1a7cb4", "#30b4e0", "#64defa", "#b8f8ff", "#f4ffff")
    b = Book("서리", fe, steps(6, "#5cc4ec", "#b0f4ff", "#f0ffff"), hx("#142034", "#243a58", "#40648a", "#7aa0c2", "#b8d8ec"), COLD, "#1a7cb4", "#080e1a", "#243a58", glow=2, rim_glow=9)
    star = ["....i....", "..i.i.i..", "...iii...", ".i.iwi.i.", "iiiwwwiii", ".i.iwi.i.", "...iii...", "..i.i.i..", "....i...."]
    b.covers(emblem(star, {"i": "#64defa", "w": "#ffffff"})).spine(ribs=(-6.5, 6.5), rib=icp)
    d = b.d
    for s in b.each():
        sg = s.sg
        for y, w, ang, n, wd in ((6.0, 11.0, 30, 12.0, 5.0), (7.8, 7.0, 8, 8.5, 3.8), (2.0, 13.0, 62, 8.5, 3.8), (7.0, 13.4, 50, 6.0, 2.6), (-3.0, 13.4, 84, 5.0, 2.8)):
            T.prism(d, s.spot(0.8, y, w), sg * ang, n, wd, icp, 8, 3)
        fa = Art(5, 14)
        fur = hx("#664636", "#987056", "#ecd0a4", "#fff0cc")
        for c in range(14):
            for r in range((3, 4, 5, 3, 4, 3, 5, 4, 3, 5, 4, 3, 4, 3)[c]):
                fa.a[r, c] = col(tuple(fur[max(0, 3 - r - (c % 3 == 0))]))
        T.solid(T.half_put(s), fa, -0.9, 2.5, -HH + 2.0, 0.6, (tuple(fur[3]), tuple(fur[2]), tuple(fur[0]), tuple(fur[1])), 1, name="fur")
    gem(d, (3.8, 0, 0), 2.5, K.gem_mat("#0c5ca8", "#18a4ec", "#64e4ff", "#ccfaff", "#ffffff"), 0.9)
    b.pages(glow_text("#1a8cc8", "#64d8ff", 171), glow_fig(star, "#1a8cc8", "#64d8ff", "i"))
    return d


def snowflake():
    """눈꽃성의 책: 남빛 비단 · 은 테 · 종이 위에 떠 있는 눈꽃"""
    si = hx("#141a68", "#2430a4", "#3c50e0", "#6c84ff")
    b = Book("눈꽃", si, steps(6, "#aebcf0", "#e4ecff", "#ffffff"), hx("#3c4688", "#7080c6", "#aebcf0", "#e6eeff", "#ffffff"), steps(6, "#3c50e0", "#5c78f0", "#7c9cff", "#a4bcff"), "#3c50e0", "#0a0c3c", "#141a68", glow=3, rim_glow=12)
    fl = ["....s....", "..s.s.s..", ".ss.s.ss.", "...sSs...", "sssSwSsss", "...sSs...", ".ss.s.ss.", "..s.s.s..", "....s...."]
    b.covers(emblem(fl, {"s": "#dce8ff", "S": "#ffffff", "w": "#a4baff"})).corners(4.4, emit=12).spine(ribs=(-7, 0, 7), pal=si, rib=b.metal)
    d = b.d
    big = ["......s......", "....s.s.s....", ".....sss.....", ".s....s....s.", ".ss.s.s.s.ss.", "..sss.s.sss..", ".s..ssSss..s.", "sssssSwSsssss", ".s..ssSss..s.", "..sss.s.sss..", ".ss.s.s.s.ss.", ".s....s....s.", ".....sss.....", "....s.s.s....", "......s......"]

    def spin(f):
        k = beat(f)
        return Art(15, 13).stamp(big, {"s": tuple(col("#8cacff") * (1 - k) + col("#dce8ff") * k), "S": "#ffffff", "w": "#ffffff"})
    block(d, -7.0, -6.4, -7.5, 7.5, -6.5, 6.5, {"west": frames(spin), "east": frames(spin)}, 14, faces=("west", "east"), name="flake")
    for s in b.each():
        T.prism(d, s.spot(0.8, HH + 0.4, 12.6), s.sg * 12, 5.0, 2.8, steps(8, "#4866f6", "#a0c4ff", "#f6fbff"), 9, 2)
    gem(d, (3.8, 0, 0), 2.3, K.gem_mat("#14129a", "#2a34f0", "#6884ff", "#bcd0ff", "#ffffff"), 0.9)
    b.pages(sheet=False)
    return d


def flame():
    """전쟁의 신의 책: 달군 쇠판 · 눈이 타는 투구 · 붉은 깃 장식"""
    fe = hx("#39251f", "#5c3a2e", "#84513c", "#b4754e")
    hot = steps(8, "#ee4004", "#ff8410", "#ffc62c", "#fff49c")
    b = Book("불꽃", fe, hot[1:], hx("#7e3204", "#cc6608", "#ff9c18", "#ffd050", "#ffec9c"), steps(6, "#a46838", "#e8b878", "#ffe8b8", "#fff8e0"), "#c83808", "#1c0c08", "#521c14", glow=3, rim_glow=14)
    helm = ["...bbb...", ".bbbBbbb.", "bbbBBBbbb", "bbbbBbbbb", "bkkkbkkkb", "bkeebeekb", "bkkkbkkkb", "bbbkbkbbb", "bbbkkkbbb", ".bbkkkbb.", ".bbk.kbb.", "..b...b.."]
    b.covers(emblem(helm, {"b": "#ff9c18", "B": "#ffe48c", "k": "#200804", "e": "#fff49c"})).corners(4.4, emit=7).spine(ribs=(-7, 7), rib=b.metal)
    d = b.d
    red = hx("#98080e", "#e01c14", "#ff5030", "#ff9468")
    for i in range(7):  # 등 위로 솟은 투구 깃
        h = (4.0, 6.0, 7.2, 7.4, 6.6, 5.0, 3.0)[i]
        x = -6.0 + 2.1 * i
        a = Art(int(round(h)) + 2, 4).grad(red, lambda r, c, i=i: 0.95 - 0.1 * r + (0.12 if c in (1, 2) else -0.1) - 0.12 * (i % 2))
        block(d, x - 1.05, x + 1.05, HH + 1.2, HH + 1.2 + h, -1.7, 1.7, {"*": a, "up": tuple(red[3]), "down": tuple(red[0])}, 3, name="plume")
    block(d, -6.6, 8.2, HH + 0.1, HH + 1.5, -1.2, 1.2, shaded(b.metal, 2), 6, name="comb")
    b.pages(glow_text("#e04808", "#ffa020", 191), glow_fig(["...g...", "..g....", "..gg...", ".ggg.g.", ".ggggg.", "gg.ggg.", "gg..ggg", "g...ggg", ".g.ggg.", "..ggg.."], "#e04808", "#ffb020"))
    return d


def void():
    """균열 책: 책등 대신 벌어진 틈 · 발톱 · 떨어져 나가는 조각"""
    dk = hx("#140a30", "#241458", "#3c2490", "#5c3cd0")
    b = Book("공허", dk, steps(6, "#9a34ff", "#cc84ff", "#f8e6ff"), hx("#1b1338", "#33246a", "#5640a8", "#8a70e0"), steps(6, "#0c0619", "#150c2c", "#20123f", "#2c1a54"), "#c070ff", "#05020c", "#0c0619", glow=3, rim_glow=14)
    d = b.d
    eye = ["....p....", "...ppp...", "..ppPpp..", ".ppPwPpp.", ".pPwkwPp.", "ppPwkwPpp", ".pPwkwPp.", ".ppPwPpp.", "..ppPpp..", "...ppp...", "....p...."]
    lg = {"p": "#6428d8", "P": "#b060ff", "w": "#f4dcff", "k": "#0a0414"}
    for s in b.each():
        full = cover_art(dk, b.rim, "#05020c", emblem(eye, lg))
        for r, c in ((2, 2), (4, 9), (15, 3), (13, 9), (3, 6), (16, 8)):
            full.put(r, c, "#d8b8ff")
        bite = lambda r, c: (c > 9 + (r % 3) * 0.8 and 6 <= r <= 9)  # noqa: E731
        side = (tuple(b.rim[4]), tuple(b.rim[1]), tuple(dk[0]), tuple(b.rim[2]))
        T.solid(T.half_put(s), full.copy().holes(bite), 0, 1.8, HH, 1.6, side, 4, back=Art(H, W, "#0c0619"), name="cover")
        shp = steps(6, "#3c1690", "#8e4cff", "#dcb8ff")
        for y, w, r in ((2.0, 15.6, 1.9), (4.4, 18.0, 1.3), (-0.6, 18.6, 1.1)):
            q = s.spot(0.9, y, w)
            T.prism(d, (q[0], q[1] - r, q[2]), s.sg * 20, 2.2 * r, 1.5 * r, shp, 10, 2)
        for sy in (1, -1):  # 모서리의 발톱
            y0, y1 = sorted((sy * (HH + 1.0), sy * (HH - 3.4)))
            s.box(-0.7, 2.6, y0, y1, 11.6, 15.4, shaded(b.metal, 2), 2, name="claw")
            T.prism(d, s.spot(0.9, sy * (HH + 0.2), 14.4), s.sg * (40 if sy > 0 else 140), 5.6, 2.8, b.metal, 3, 2)
    rift = steps(8, "#5c10e4", "#a03cff", "#e8a8ff", "#ffffff")

    def split(f):
        a = Art(25, 5)
        for r in range(25):
            hw = (1.0 - abs(r - 12) / 12.5) * 2.4 + 0.25 * math.sin(r * 1.9)
            for c in range(5):
                q = abs(c - 2)
                if q <= hw:
                    a.a[r, c] = col(tuple(rift[int(min(7, max(0, 7 - 3 * q - 2 * (1 - beat(f, r / 12.0)))))]))
        return a
    block(d, 0.9, 0.9, -12.5, 12.5, -2.5, 2.5, {"east": frames(split), "west": frames(split)}, 15, faces=("east", "west"), name="rift")
    b.pages(glow_text("#8c38f0", "#e0a0ff", 201), glow_fig(eye, "#8c38f0", "#e0a0ff", "p"), glow=14)
    return d


# ------------------------------------------------------------ 고귀 등급


def gold():
    """왕실 비전서: 벨벳과 백합 · 책등 위의 왕관 · 에메랄드"""
    b = Book("황금", hx("#06291c", "#0b4630", "#147850", "#28a870"), steps(8, "#e89008", "#ffc824", "#ffec78", "#fffbd0"), hx("#8a4202", "#c86c04", "#f89c14", "#ffc83c", "#fff08c"),
             IVORY, "#b87404", "#032014", "#0b4630", rim_glow=12)
    lily = mirror_rows(["G", "gG", "gG", "g.gg", "gg.gG", "gg.gg", "g...g", "ggg", "g", "gg", "g"])
    b.covers(emblem(lily, {"g": "#ffc824", "G": "#fff6a8"})).spine(ribs=(-7.5, -2.5, 2.5, 7.5), rib=b.rim).corners(4.6, emit=8)
    d = b.d
    em = K.gem_mat("#04522e", "#0b9a52", "#2fe088", "#9cfac6", "#ffffff")
    for s in b.each():
        for sy in (1, -1):
            gem(d, s.spot(2.7, sy * (HH - 1.8), 12.1), 1.35, em, 0.6, 10)
    # 왕관
    g = b.metal
    block(d, -1.4, 4.6, HH + 0.4, HH + 3.0, -4.6, 4.6, {**shaded(g, 2.6), "up": tuple(g[1])}, 8, name="crown")
    for z, h in ((-4.0, 3.6), (-2.0, 2.2), (0.0, 5.0), (2.0, 2.2), (4.0, 3.6)):
        for x in (-0.9, 4.1):
            block(d, x - 0.5, x + 0.5, HH + 3.0, HH + 3.0 + h, z - 0.9, z + 0.9, shaded(g, 3.0), 8, name="crown")
        if h > 3:
            for x in (-0.9, 4.1):
                block(d, x - 0.7, x + 0.7, HH + 3.0 + h, HH + 4.5 + h, z - 0.75, z + 0.75, shaded(b.rim, 6), 12, name="crown")
    gem(d, (4.8, HH + 1.7, 0.0), 1.5, em, 0.5, 12)
    b.pages(writer("#b87404", 211), figure(lily, {"g": "#e89c10", "G": "#c07808"}))
    return d


def rune():
    """룬 비석 책: 맥동하는 큰 룬 둘 · 둘레를 떠도는 룬돌 넷"""
    st = hx("#3c4656", "#5a6678", "#808d9e", "#b0bcc6")
    mint = ("#17b48c", "#b8ffe8")
    b = Book("룬", st, steps(6, "#9cc4b8", "#d0f0e2", "#f8fff8"), hx("#2b1507", "#5c3413", "#97602a", "#cf9446", "#f4cc7e"), steps(6, "#8c98a0", "#c0cac8", "#e8f0e8", "#ffffff"), "#149c7c", "#1a2028", "#272e3a", rim_glow=8)
    odal = ["....g....", "...ggg...", "..gg.gg..", ".gg...gg.", "gg.....gg", ".gg...gg.", "..gg.gg..", "...ggg...", "..gg.gg..", ".gg...gg.", "gg.....gg"]
    algiz = ["gg..g..gg", "gg..g..gg", ".gg.g.gg.", "..ggggg..", "...ggg...", "....g....", "...ggg...", "...ggg...", "...ggg...", "...ggg...", "...ggg..."]
    a0, a1 = col(mint[0]), col(mint[1])
    d = b.d
    for s, rows in ((b.l, algiz), (b.r, odal)):
        def art(f, rows=rows):
            k = beat(f)
            a = cover_art(st, b.rim, "#1a2028")
            a.stamp(rows, {"g": "#143c34"}, r0=(H - 11) // 2 + 1)
            return a.stamp(rows, {"g": tuple(a0 * (1 - k) + a1 * k)})
        s.box(0, 2.0, -HH, HH, 0.9, 0.9 + W, {"cover": frames(art), "page": tuple(st[0]), "top": tuple(b.rim[5]), "bottom": tuple(st[0]), "edge": tuple(b.rim[2]), "hinge": tuple(st[0])}, 6, name="slab")
        for y in (-6.6, 6.6):
            s.box(-0.4, 2.5, y - 1.3, y + 1.3, 12.0, 15.0, shaded(b.metal, 3), 4, name="clasp")
        rs = Art(6, 5)
        for r in range(6):
            for c in range(5):
                if (r, c) not in ((0, 0), (0, 4), (5, 0), (5, 4)):
                    rs.a[r, c] = col(tuple(st[3 if r < 2 else 2 if r < 4 else 1]))
        g = (["..g..", ".g.g.", "..g..", ".g.g."], ["g.g", "ggg", ".g.", ".g."])[0 if s.sg > 0 else 1]
        rs.stamp(g, {"g": "#4cf0c4"})
        for y, w in ((HH + 5.6, 8.6), (2.4, 18.8)):
            T.solid(T.half_put(s), rs, -0.2, 2.0, y, w - 2.5, (tuple(st[3]), tuple(st[2]), tuple(st[0]), tuple(st[1])), 9, name="runestone")
    b.spine(ribs=(-7.5, -2.5, 2.5, 7.5), pal=b.metal, rib=b.metal)
    b.pages(glow_text("#149c7c", "#4cf0c4", 221), glow_fig(odal, "#149c7c", "#4cf0c4"))
    return d


def starsteel():
    """천문의: 밤하늘 표지 · 금빛 별자리 · 책을 두른 궤도 고리"""
    sk = hx("#101a50", "#1c2e80", "#2e4cb8", "#4c74e4")
    b = Book("별철", sk, steps(6, "#8cbcff", "#d4eaff", "#ffffff"), hx("#8a4e0c", "#c47c1c", "#f0ae3c", "#ffd878", "#fff4c0"), steps(6, "#101a50", "#18245c", "#20306c", "#2a3c80"), "#ffc848", "#080c28", "#101a50", glow=4, rim_glow=12)
    d = b.d
    lg = {"s": "#ffffff", "l": "#6c8cf0", "g": "#ffd24c", "G": "#fff6c4"}
    left = ["s....s...", ".l..l.l..", "..ll...s.", "..g....l.", ".gGg...l.", "..g...s..", "..l..l...", "...ll....", "...s.....", ".s.....s."]
    right = ["..s....s.", "...l..l..", "....gl...", "...gGg...", "....g....", "....l....", "...l.....", "..s..s...", "..l.l....", "...s....."]
    b.covers(emblem(left, lg), emblem(right, lg)).spine(ribs=(-7.5, 7.5), rib=b.metal)
    gd = steps(8, "#c47c1c", "#f0ae3c", "#ffe08c", "#fffbe0")
    R = 16.4 if ICON else 19.0
    T.orbit(d, 1.0, 0.0, 0.0, R, 1.8 if ICON else 1.5, gd, 11, 16)
    for a, r, m in ((38, 2.6, K.gem_mat("#c8690c", "#ffa92a", "#ffd968", "#fff3c0", "#ffffff")), (152, 1.9, K.gem_mat("#24418c", "#4a7ce0", "#8cb8ff", "#d4eaff", "#ffffff")),
                    (278, 2.2, K.gem_mat("#6c5cc8", "#9c8cf0", "#d0c4ff", "#f0ecff", "#ffffff"))):
        ar = math.radians(a)
        gem(d, (1.0, R * math.cos(ar), R * math.sin(ar)), r, m, 1.3, 14)
    gem(d, (4.0, 0, 0), 2.8, K.gem_mat("#c8690c", "#ffa92a", "#ffd968", "#fff3c0", "#ffffff"), 1.0)
    st = {"s": "#ffffff", "g": "#ffe08c", "G": "#ffffff"}
    b.pages(glow_fig(left, "#a8701c", "#ffcc58", "l", st), glow_fig(right, "#a8701c", "#ffcc58", "l", st), glow=14)
    return d


# ------------------------------------------------------------ 영웅 · 초월 등급


def abyss():
    """크라켄의 책: 표지마다 호박빛 눈 · 감아 쥔 촉수 · 책 위로 늘어진 아귀의 등불"""
    hu = hx("#0c2c3c", "#105068", "#16809a", "#34b8c4")
    b = Book("심해", hu, steps(6, "#2cc4c8", "#8cf4ea", "#e8fffa"), hx("#111e28", "#1e3442", "#345769", "#6799a4"), steps(6, "#06202c", "#0a2e3c", "#0e3e50", "#145064"), "#54ecdf", "#051018", "#0a1c28", glow=4, rim_glow=12)
    d = b.d
    lid = {"l": "#062430", "a": "#ff9a2c", "o": "#ffcb5e", "r": "#d86410", "k": "#14040a", "w": "#fff3c4", "e": "#8cf4ea"}
    ey = ["...eeeee...", ".eelllllee.", "elrraaarrle", "lraawkoaarl", "lraookooarl", "lraookooarl", "elraakaarle", ".eelllllee.", "...eeeee..."]

    def cov(a):
        for r in range(2, H - 2, 3):
            for c in range(1, 12):
                if (c + r) % 4 == 0:
                    a.put(r, c, tuple(hu[3]))
        a.stamp(ey, lid, c0=1)
    b.covers(cov).spine(ribs=(-7.5, 7.5), pal=b.metal, rib=b.rim)
    skin = hx("#2e1f52", "#4a357c", "#6b50a6", "#9274cc", "#bd9fe8")
    for s in b.each():
        sg = s.sg
        for base, pts in ((0.8, ((-9.6, 11.0, 3.8), (-5.0, 16.4, 3.4), (0.6, 17.4, 2.9), (4.6, 14.6, 2.3), (4.2, 11.4, 1.8))), (0.8, ((8.6, 10.2, 3.4), (12.8, 11.6, 2.9), (15.4, 8.8, 2.3), (14.0, 6.0, 1.7)))):
            for (y0, w0, wa), (y1, w1, _) in zip(pts[:-1], pts[1:]):
                T.bar(d, s.spot(base, y0, w0), s.spot(base, y1, w1), wa, skin, 3, lv=1.6 + 0.1 * (y0 + 10), t=1.3, grow=0.5)
            for (y0, w0, wa) in pts[1:-1]:
                q = s.spot(base + 1.4, y0, w0)
                block(d, q[0], q[0] + 0.5, y0 - 0.8, y0 + 0.8, q[2] - 0.8, q[2] + 0.8, shaded(hx("#cf9d92", "#f3cfba", "#ffeadb"), 2), 3, name="sucker")
        del sg
    # 아귀의 등불 (등 위에서 종이 쪽으로 휘어 늘어짐)
    rod = [(2.0, 9.6), (1.0, 14.6), (-2.4, 17.6), (-6.4, 16.6)]
    for (xa, ya), (xb, yb) in zip(rod[:-1], rod[1:]):
        n = math.hypot(xb - xa, yb - ya)
        block(d, xa - 0.6, xa + 0.6, ya - 0.2, ya + n + 0.2, -0.6, 0.6, shaded(b.metal, 2), 2, rot=("z", -math.degrees(math.atan2(xb - xa, yb - ya)), (xa, ya, 0)), name="rod")
    gem(d, (-6.6, 13.6, 0.0), 2.6, K.gem_mat("#0b7f92", "#18b0bc", "#5cf0e4", "#c8fff6", "#ffffff"), 1.7)
    b.pages(glow_text("#16a0a8", "#8cfff0", 231), glow_fig([".ggggg.", "g.....g", "g..g..g", "g.ggg.g", "g..g..g", "g.....g", ".ggggg.", "..g.g..", ".g.g.g.", "g..g..g"], "#16a0a8", "#8cfff0"), glow=14)
    return d


def worldtree():
    """세계수의 책: 나무껍질 · 뿌리가 감싼 호박 씨앗 · 사슴뿔"""
    bk = hx("#3c2410", "#5e3c1c", "#8a5c30", "#b88450")
    b = Book("세계수", bk, steps(6, "#7fd24a", "#c8f488", "#f4ffd8"), hx("#24160a", "#46301a", "#6d4a28", "#976d40", "#c39a63"), steps(6, "#b0b480", "#dce4b0", "#f6fae0", "#ffffff"), "#3c8a1c", "#140b05", "#2c1b0d", rim_glow=11)
    d = b.d
    root = [".rr....rr.", "..rr..rr..", "...r..r...", ".r.gGGg.r.", "rr.GWWG.rr", ".rrGWWGrr.", "...GWWG...", ".rrgGGgrr.", "rr..rr..rr", "r..rrrr..r", "..rr..rr..", ".rr....rr."]

    def cov(a):
        for r in range(1, H - 1):
            for c in range(1, 12):
                if (c * 3 + r // 5) % 4 == 0:
                    a.a[r, c, :3] *= 0.74
        a.stamp(root, {"r": "#e0b070", "g": "#d8880f", "G": "#ffbe34", "W": "#fff4b8"}, c0=1)
    b.covers(cov).spine(ribs=(-7.5, 7.5), pal=b.metal, rib=steps(6, "#2a8a31", "#52b53b", "#b4ee70"))
    horn = steps(8, "#a07840", "#dcc088", "#fff2d0")
    for s in b.each():
        for (y0, w0, y1, w1, wd) in ((8.4, 8.0, 13.6, 10.4, 3.0), (13.2, 10.2, 18.0, 15.2, 2.6), (17.6, 14.9, 24.0, 16.4, 2.0), (13.4, 10.4, 20.2, 8.4, 1.9), (17.8, 15.2, 17.6, 20.0, 1.8), (21.0, 15.8, 23.4, 20.0, 1.5)):
            if ICON and y0 > 20:
                continue
            if ICON and y1 > 23:
                y1, w1 = 20.5, 15.6
            T.bar(d, s.spot(0.8, y0, w0), s.spot(0.8, y1, w1), wd, horn, 4, lv=2.2 + 0.16 * (y0 - 8), t=wd * 0.45, grow=0.45)
    gem(d, (3.8, 0, 0), 2.6, K.gem_mat("#7a3a04", "#dd8410", "#ffbe34", "#ffe892", "#ffffff"), 1.0)
    b.pages(glow_text("#c8820c", "#ffce48", 241), glow_fig([".g.g.g.g.", "g.g.g.g.g", ".g.ggg.g.", "..ggggg..", "....g....", "....g....", "....g....", "...ggg...", "..g.g.g..", ".g..g..g."], "#c8820c", "#ffce48"))
    return d


def laevateinn():
    """봉인된 종말의 책: 진홍 판 · 열쇠 구멍 · 초승달 뿔 · 끊어진 사슬과 자물쇠"""
    cr = hx("#840d17", "#b4161d", "#e42c26", "#ff5a34")
    b = Book("레바테인", cr, steps(6, "#ff8a48", "#ffc88e", "#fff4e0"), hx("#15121a", "#221e2b", "#3a3446", "#5a5268", "#8b8496"), steps(6, "#180408", "#2c070c", "#420a10", "#5c0f16"), "#ff8a2e", "#1e0408", "#15121a", glow=4, rim_glow=14)
    d = b.d
    key = ["....y....", "...yry...", "..yrrry..", ".yrhhhry.", "yrhhWhhry", "yrhWWWhry", "yrhhWhhry", ".yrhWhry.", ".yrhWhry.", "..yhWhy..", "..yhWhy..", "...yhy...", "....y...."]

    def art(f):
        k = beat(f)
        a = cover_art(cr, b.rim, "#1e0408")
        return a.stamp(key, {"y": "#ffc24e", "r": "#5e0810", "h": "#2c0307", "W": tuple(col("#ff5a1c") * (1 - k) + col("#ffe890") * k)})
    for s in b.each():
        s.box(0, 1.9, -HH, HH, 0.9, 0.9 + W, {"cover": frames(art), "page": "#15121a", "top": tuple(b.rim[5]), "bottom": tuple(b.rim[0]), "edge": tuple(b.rim[3]), "hinge": tuple(cr[0])}, 7, name="cover")
        ho = steps(8, "#221e2b", "#5c1420", "#dc3226", "#ff7c44", "#ffd09c")
        for (y0, w0, y1, w1, wd, lv) in ((8.0, 10.6, 11.0, 14.6, 4.6, 1.0), (10.6, 14.4, 15.4, 17.0, 3.8, 2.6), (15.0, 16.9, 19.6, 16.4, 2.9, 4.4), (19.2, 16.5, 23.0, 13.6, 1.9, 6.4)):
            T.bar(d, s.spot(0.9, y0, w0), s.spot(0.9, y1, w1), wd, ho, 6 if lv < 4 else 12, lv=lv, t=1.3, grow=0.6)
        s.box(-0.6, 2.6, -HH - 0.6, -HH + 4.2, 10.0, 15.0, shaded(b.metal, 2), 1, name="corner")
        q = s.spot(1.0, -HH - 0.8, 12.4)
        if not ICON:
            T.chain(d, q[0], q[1], q[2], 2 if s.sg > 0 else 3, b.metal, hot="#ff8a2e")
    b.spine(ribs=(-7.5, 7.5), pal=b.metal, rib=b.metal)
    lock = ["..iiiii..", ".ii...ii.", ".i.....i.", ".i.....i.", "ggggggggg", "gyyyyyyyg", "gyyykyyyg", "gyykkkyyg", "gyyykyyyg", "gyyykyyyg", "gyyyyyyyg", "ggggggggg"]
    crest(b, lock, {"i": "#8b8496", "g": "#b9852a", "y": "#e8bc54", "k": "#ff5230"}, 2.6, 4.8, 6.0, -4.5, (hx("#ffe69a")[0], hx("#b9852a")[0], hx("#3e2608")[0], hx("#b9852a")[0]), 5)
    b.pages(glow_text("#e03c14", "#ffb04c", 251), glow_fig(key, "#e03c14", "#ffc060", "y"), glow=14)
    return d


def mistilteinn():
    """빛의 신의 경전: 상아빛 판 · 가지에 꿰뚫린 해 · 깨진 후광 · 진주"""
    iv = hx("#e0b868", "#f4dca0", "#fff2cc", "#fffdf0")
    gd = steps(8, "#c87c0c", "#ffb424", "#ffe07c", "#fffbe0")
    b = Book("미스틸테인", iv, gd[3:], hx("#a85400", "#e88c08", "#ffb81c", "#ffdc50", "#fff4a8"), steps(6, "#e8cc90", "#fff0cc", "#fffcf0", "#ffffff"), "#e89c18", "#b87414", "#f4dca0", glow=6, rim_glow=14)
    d = b.d
    sun = ["....t....", "g...t...g", ".g..t..g.", "...gtg...", "..gGtGg..", "ggGGtGGgg", "..gGtGg..", "...gtg...", ".g..t..g.", "g...t...g", "....t....", "...ttt...", "....t...."]
    b.covers(emblem(sun, {"g": "#ffb424", "G": "#ffd868", "t": "#3c9c6c"})).spine(ribs=(-7.5, -2.5, 2.5, 7.5), pal=b.metal, rib=gd)
    b.corners(4.4, emit=12)
    R = 15.4 if ICON else 17.5
    T.orbit(d, 4.6 if not ICON else -4.6, 0.0, 0.0, R, 2.2, gd, 14, 16, skip=(3, 10))
    for i in range(16):  # 햇살 (긴 것과 짧은 것)
        if i in (3, 10):
            continue
        ar = math.radians(22.5 * i)
        n = (4.2 if i % 2 == 0 else 2.0) if ICON else (6.4 if i % 2 == 0 else 3.4)
        T.prism(d, (4.6 if not ICON else -4.6, (R + 0.9) * math.cos(ar), (R + 0.9) * math.sin(ar)), 22.5 * i, n, 2.6 if i % 2 == 0 else 1.9, gd, 14, 2, t=0.55, lv=0.4)
    pearl = K.gem_mat("#c08a30", "#f0cc78", "#fff0c4", "#ffffff", "#ffffff")
    for s in b.each():
        for sy in (1, -1):
            gem(d, s.spot(2.7, sy * (HH - 1.7), 12.2), 1.7, pearl, 0.7)
    gem(d, (4.4, 0, 0), 3.0, pearl, 1.2)
    ribbon(b, "#1a6248", "#5cc48c", 7)
    b.pages(glow_text("#e09414", "#ffd458", 261), glow_fig(sun, "#e09414", "#ffd458"))
    return d


# ------------------------------------------------------------ 2차 직업 무기 스킨 (tools/weapon_job_skins.py 가 씀)

# 다섯 속성의 보석 (불 · 물 · 번개 · 얼음 · 바위 — 스킬 그림과 같은 색)
FIVE = (("#a82c08", "#ff6a1c", "#ffb648", "#ffe9a0", "#ffffff"), ("#0c3c9c", "#2a84f4", "#74c8ff", "#d2f2ff", "#ffffff"), ("#4c1a9c", "#9a4cf4", "#cf9cff", "#f2deff", "#ffffff"),
        ("#2c86b4", "#7cdcfa", "#c4f4ff", "#f0fdff", "#ffffff"), ("#7a4a10", "#d8922c", "#ffc864", "#ffeab0", "#ffffff"))


def skin_elementalist():
    """나인테일 인페르노: 화염의 최고위 정령 구미호의 얼굴이 된 책 — 흰 표지에 눈 하나씩 · 붉은 무늬 · 쫑긋 선 두 귀 · 등 뒤로 활짝 편 아홉 꼬리 (불붙은 끝) · 금방울"""
    fur = hx("#e6b48c", "#ffdcbe", "#fff0e0", "#ffffff")
    red = hx("#5c0c08", "#a01a10", "#e0361c", "#ff7048", "#ffbc98")
    b = Book("나인테일 인페르노", fur, steps(6, "#c8841c", "#ffcc54", "#fff2b4"), red, steps(6, "#f0c88c", "#ffe8c0", "#fff8e8", "#ffffff"), "#ff8a2e", "#d89468", "#ffdcbe", glow=4, rim_glow=12)
    d = b.d
    ey = ["r........rr", "rr.....rrr.", ".r..kkkkrr.", "...kyyyykk.", "..kyyokyyk.", "..kyokkyyk.", "...kyoyyk..", "....kkkk...", "...........", "pp......r..", "ppp...r..r.", ".p.....r..."]

    def cov(f):
        k = beat(f)
        a = cover_art(fur, b.rim, "#d89468")
        for r in range(2, H - 2, 3):
            for c in range(1, 12):
                if (c * 2 + r) % 7 == 0:
                    a.put(r, c, tuple(fur[1]))
        y = tuple(col("#ff8a1c") * (1 - k) + col("#ffd84c") * k)
        return a.stamp(ey, {"r": "#e0361c", "k": "#4a1410", "y": y, "o": "#fff4b0", "p": "#ffb49c"}, r0=5, c0=1)
    tip = steps(8, "#ff3c08", "#ff7a10", "#ffb01c", "#ffe04c", "#fffbc8")
    coat = steps(8, "#ff9a4a", "#ffc890", "#fff0dc", "#ffffff")
    # 아홉 꼬리: 등 뒤로 부채처럼 (뿌리 가늘게 · 가운데 통통 · 끝은 불꽃)
    for n in range(9):
        a = math.radians(-96 + 24 * n)
        edge = min((HH - 1.0) / max(0.05, abs(math.cos(a))), (W + 0.4) / max(0.05, abs(math.sin(a))))  # 표지 가장자리에서 시작 (눈을 가리지 않게)
        long = (0.66 if ICON else 1.0) * (1.0 if n % 2 == 0 else 0.86)
        x = -0.6 if n % 2 == 0 else -1.7
        out = 1 if a >= 0 else -1
        at = lambda r, e=0.0: (x, (edge + r * long) * math.cos(a + e), (edge + r * long) * math.sin(a + e))  # noqa: E731,B023
        T.bar(d, at(-1.5), at(3.0), 3.4, coat, 2, lv=1.6, t=1.3, grow=0.6, name="tail")
        T.bar(d, at(2.6), at(7.4), 4.9, coat, 2, lv=3.6, t=1.7, grow=0.6, name="tail")
        T.bar(d, at(6.9), at(10.2, 0.05 * out), 3.9, tip, 13, lv=2.0, t=1.4, grow=0.5, name="tip")
        T.bar(d, at(9.9, 0.05 * out), at(12.4, 0.12 * out), 2.0, tip, 15, lv=5.4, t=0.9, grow=0.3, name="tip")
    for s in b.each():
        s.box(0, 1.9, -HH, HH, 0.9, 0.9 + W, {"cover": frames(cov), "page": "#ffdcbe", "top": tuple(b.rim[5]), "bottom": tuple(b.rim[0]), "edge": tuple(b.rim[3]), "hinge": tuple(fur[0])}, 5, name="cover")
        # 귀: 위 바깥에 쫑긋 (안쪽 분홍 · 끝 붉게)
        for (y0, w0, y1, w1, wd, pal, lv, t) in ((9.0, 8.0, 14.2, 9.4, 7.2, coat, 4.6, 1.5), (13.6, 9.3, 18.0, 10.4, 5.0, coat, 4.0, 1.4), (17.4, 10.2, 21.4, 11.2, 2.8, red, 2.6, 1.2)):
            T.bar(d, s.spot(1.4, y0, w0), s.spot(1.4, y1, w1), wd, pal, 5, lv=lv, t=t, grow=0.4, name="ear")
        T.bar(d, s.spot(2.9, 10.4, 8.4), s.spot(2.9, 16.0, 9.9), 3.2, hx("#ff9c8c", "#ffb8a8", "#ffd0c4"), 5, lv=1.4, t=0.6, grow=0.2, name="ear")
    b.spine(ribs=(-7.5, 7.5), pal=red, rib=b.rim)
    gem(d, (4.4, -5.0, 0), 3.0, K.gem_mat("#a8640c", "#e89c18", "#ffd040", "#fff2a0", "#ffffff"), 1.3)  # 금방울
    gem(d, (4.0, 7.0, 0), 2.2, K.gem_mat("#a81c08", "#f0482a", "#ff8a5c", "#ffd0b0", "#ffffff"), 0.9)  # 이마의 불구슬
    b.pages(glow_text("#e0481c", "#ffa040", 311), glow_fig(["g.......g", "gg.....gg", "ggg...ggg", "ggggggggg", "gyggGggyg", "ggggGgggg", ".ggwwwgg.", "..gwkwg..", "...www..."], "#e0481c", "#ff8a3c", "g", {"G": "#c02010", "y": "#4a1410", "w": "#fff0dc", "k": "#4a1410"}), glow=12)
    return d


def skin_spiritbrawler():
    """펜타 임팩트: 정령 동물의 두 앞발이 움켜쥔 책 — 바깥에서 감아 쥔 통통한 발가락 넷씩 · 발톱마다 다른 속성의 빛 · 표지에 다섯 속성이 모인 별"""
    lea = hx("#1c1408", "#3c2810", "#64421a", "#94682c")
    b = Book("펜타 임팩트", lea, steps(6, "#d86c10", "#ffa838", "#ffe49c"), hx("#4a2c14", "#7c5030", "#b07c4c", "#dcae78", "#fff0d0"), IVORY, "#c86a14", "#120c04", "#3c2810", glow=3, rim_glow=12)
    d = b.d
    star = [".....f.....", "....ffF....", "....fff....", "rr..ggg..ww", ".rrrgGgwww.", "..rRGWGWw..", "...gGGGg...", "..iigGgtt..", "..iIi.tTt..", ".iii...ttt.", ".ii.....tt."]
    five = {"f": "#ff6a1c", "F": "#ffc45c", "w": "#2a84f4", "W": "#a4deff", "t": "#9a4cf4", "T": "#dcb8ff", "i": "#7cdcfa", "I": "#ecfcff", "r": "#d8922c", "R": "#ffd488"}

    def cov(f):
        k = beat(f)
        a = cover_art(lea, b.rim, "#120c04")
        return a.stamp(star, {**five, "W": "#a4deff", "g": tuple(col("#e88418") * (1 - k) + col("#ffb434") * k), "G": tuple(col("#ffd878") * (1 - k) + col("#fffbe0") * k)}, r0=4, c0=1)
    fur = steps(8, "#8a5c38", "#b88450", "#deb07c", "#f6d8ac", "#fff4dc")
    for s in b.each():
        s.box(0, 1.8, -HH, HH, 0.9, 0.9 + W, {"cover": frames(cov), "page": "#3c2810", "top": tuple(b.rim[5]), "bottom": tuple(b.rim[0]), "edge": tuple(b.rim[3]), "hinge": tuple(lea[0])}, 6, name="cover")
        # 앞발: 모서리 밖의 통통한 발등 · 표지 위로 감은 동그란 발가락 넷 · 발톱 (속성마다)
        T.bar(d, s.spot(0.2, 8.6, 17.4), s.spot(0.2, -8.8, 17.4), 5.6, fur, 2, lv=2.2, t=2.5, grow=0.9, name="paw")
        T.bar(d, s.spot(0.2, 6.0, 20.6), s.spot(0.2, -6.2, 20.6), 3.6, fur, 2, lv=1.2, t=1.9, grow=0.7, name="paw")
        for i in range(4):
            y = 7.9 - i * 5.3
            far = 11.8 if i in (0, 3) else 10.4
            T.bar(d, s.spot(2.4, y, 18.0), s.spot(2.8, y, far + 1.6), 3.9, fur, 3, lv=4.4, t=1.9, grow=0.9, name="toe")
            T.bar(d, s.spot(4.2, y + 0.2, 16.2), s.spot(4.3, y + 0.2, far + 2.6), 2.3, fur, 4, lv=6.2, t=0.9, grow=0.4, name="toe")
            g = FIVE[i if s.sg < 0 else 3 - i]
            T.bar(d, s.spot(3.4, y - 0.1, far + 1.4), s.spot(2.6, y - 0.4, far - 2.4), 1.7, steps(6, *g[1:]), 14, lv=2.2, t=1.0, grow=0.2, name="claw")
        # 며느리발가락: 윗모서리를 넘어 쥠 (바위의 호박 발톱)
        T.bar(d, s.spot(0.6, 11.4, 17.8), s.spot(1.2, 13.0, 13.4), 3.0, fur, 3, lv=4.8, t=1.6, grow=0.7, name="toe")
        T.bar(d, s.spot(1.5, 12.8, 13.6), s.spot(1.7, 11.6, 11.2), 1.6, steps(6, *FIVE[4][1:]), 14, lv=2.2, t=0.9, grow=0.2, name="claw")
    b.spine(ribs=(-7.5, 7.5), pal=b.metal, rib=b.rim)
    gem(d, (4.3, 0, 0), 2.8, K.gem_mat(*FIVE[4]), 1.1)
    b.pages(glow_text("#c86a14", "#ffc860", 321), glow_fig(star, "#c86a14", "#ffc860", "g", {**five, "G": "#ffe49c"}))
    return d


# ------------------------------------------------------------ 아이콘


def icon_of(make):
    """32×32 아이콘: 펼친 책을 앞 (표지 쪽) 에서 — 그 책의 그림에 있는 색만 써서 또렷하게"""
    global ICON
    import weapon_cards as WC
    ICON = True
    try:
        d = make()
    finally:
        ICON = False
    whole, strip, _, _ = L.build(d)
    fr = L.frames_of(whole, strip)[3]
    _, images, _, _ = WC.build(d, "x", "")
    cols = []
    for im in images.values():
        a = np.asarray(im.convert("RGBA")).reshape(-1, 4)
        cols.append(a[a[:, 3] > 200][:, :3])
    c, n = np.unique(np.concatenate(cols), axis=0, return_counts=True)
    keep = L.ICON_COLORS
    L.ICON_COLORS = c[np.argsort(-n)][:96].astype(float)
    try:
        return L.icon(whole, fr, d)
    finally:
        L.ICON_COLORS = keep


TOMES = {"trainee": trainee, "iron": iron, "field": field, "redsand": redsand, "coral": coral, "bamboo": bamboo, "steel": steel, "wolfbone": wolfbone, "ice": ice, "volcanic": volcanic, "lava": lava,
         "riftstone": riftstone, "voidstone": voidstone, "granite": granite,
         "bluesteel": bluesteel, "scorpion": scorpion, "tide": tide, "thunder": thunder, "frost": frost, "snowflake": snowflake, "flame": flame, "void": void,
         "gold": gold, "rune": rune, "starsteel": starsteel, "abyss": abyss, "worldtree": worldtree, "laevateinn": laevateinn, "mistilteinn": mistilteinn}


# 예전 조합 (rpg:tome_l<레벨>_<등급>) 의 모습: 그 등급을 대표하는 컨셉 — 새 그림 없이 아이템 정의만
LEGACY = {"common": "iron", "rare": "bluesteel", "noble": "gold", "hero": "worldtree", "transcend": "laevateinn"}


def write_legacy(assets, only):
    """only = TYPE_ONLY.tome {등급: [레벨]} → items/tome_l<레벨>_<등급>.json"""
    import json
    n = 0
    for grade, key in LEGACY.items():
        for lv in only.get(grade, []):
            path = os.path.join(assets, "items", "tome_l%d_%s.json" % (lv, grade))
            with open(path, "w", encoding="utf-8") as f:
                json.dump({"model": {"type": "minecraft:select", "property": "minecraft:display_context",
                                     "cases": [{"when": ["gui", "ground", "fixed", "head", "on_shelf"], "model": {"type": "minecraft:model", "model": "rpg:item/tome_" + key}}],
                                     "fallback": {"type": "minecraft:model", "model": "rpg:item/model/tome_c_" + key}}}, f, ensure_ascii=False, indent=2)
                f.write("\n")
            n += 1
    return n


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--preview", required=True)
    ap.add_argument("keys", nargs="*")
    a = ap.parse_args()
    import weapon_cards as WC
    import weapon_hold_preview as HP
    from PIL import Image
    rows = []
    for k in a.keys or list(TOMES):
        d = TOMES[k]()
        model, images, _, stats = WC.build(d, "tome_c_" + k, "")
        tex = WC.textures(images, 3)
        t = HP.tile(model, tex, k)
        whole, strip, _, _ = L.build(d)
        fr = L.frames_of(whole, strip)
        s = 9.0
        ims = [t, L.render(whole, fr[3], 90, 0, s), L.render(whole, fr[3], 130, 14, s), L.render(whole, fr[3], -62, 18, s)]
        print(k, stats)
        w, h = sum(i.width + 6 for i in ims), max(i.height for i in ims)
        o = Image.new("RGB", (w, h), (20, 20, 26))
        x = 0
        for im in ims:
            o.paste(im, (x, 0))
            x += im.width + 6
        rows.append(o)
    sheet = Image.new("RGB", (max(r.width for r in rows), sum(r.height + 6 for r in rows)), (20, 20, 26))
    y = 0
    for r in rows:
        sheet.paste(r, (0, y))
        y += r.height + 6
    sheet.save(a.preview)
    print(a.preview, sheet.size)


if __name__ == "__main__":
    main()
