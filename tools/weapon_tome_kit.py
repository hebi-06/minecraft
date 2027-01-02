#!/usr/bin/env python3
"""마법책 (정령술사의 무기, 2027-01-02) 의 공용 틀 — tools/weapon_tomes.py 가 씀.

책은 펼친 채 손 앞에 떠 있다: 등 (spine) 을 축으로 두 표지가 ANG 도씩 접히고, 그 안쪽에 종이 두 단 · 막 넘어가는 낱장 한 장.
좌표: 등 = 원점 · 위 +y · 오른쪽 장 (읽는 사람이 볼 때) +z · 바깥 (표지) +x · 안쪽 (종이) -x, 한 칸 = 그림 한 칸.
반쪽 (Half) 의 상자는 펼치기 전 좌표로 놓는다: w = 등에서 바깥 모서리 쪽으로 몇 칸 (두 쪽 모두 +), x · y 는 그대로.

그림 (Art) = 글자 그림 · 색 줄로 칠한 작은 판 (세로 × 가로 × 4, 0번 줄 = 위, 0번 칸 = 등 쪽). 움직이는 것은 12장 (FRAMES) 목록.
손 자세는 다른 무기와 달리 여기서 정한다 (hand_display): 1인칭 = 화면 오른쪽 아래에서 펼친 면이 눈을 봄 · 3인칭 = 손 앞에 떠서 펼친 면이 얼굴을 봄.
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_laevateinn as L  # noqa: E402
import weapon_models as wm  # noqa: E402
from weapon_laevateinn import FRAMES, _hx, _steps  # noqa: E402

ANG = 21.0  # 표지 한 장이 접힌 각
W, H = 13, 19  # 표지 한 장 (칸)
TAU = 2 * math.pi

# ------------------------------------------------------------ 손 자세

FP_AT = np.array([0.58, -0.40, -1.06])  # 1인칭 책 가운데 (카메라 공간 칸 — 오른쪽 +x · 위 +y · 앞 -z)
FP_FACE = np.array([-0.34, 0.44, 0.83])  # 펼친 면이 보는 쪽
FP_UP = np.array([0.10, 1.0, -0.35])
FP_SCALE = 0.335
TP_AT = np.array([-2.2, 4.6, -10.5]) / 16  # 3인칭 책 가운데 (어깨 기준 · 사람 공간 칸 — x 왼쪽 · y 아래 · z 뒤)
TP_FACE = np.array([0.10, -0.36, 0.93])  # 펼친 면이 보는 쪽 (얼굴)
TP_UP = np.array([0.0, -1.0, -0.38])
TP_SCALE = 0.60
LIFT = 0.84  # 바깥 면 밝기 (감마)
ARM_REST = math.radians(18.0)  # 무기를 든 팔이 앞으로 들린 각


def _frame(face, up):
    """책의 (x, y, z) 축이 가는 쪽: -x = face, +y = up (face 에 수직인 몫)"""
    f = face / np.linalg.norm(face)
    u = up - (up @ f) * f
    u = u / np.linalg.norm(u)
    return np.column_stack([-f, u, np.cross(-f, u)])


def hand_display(lo, hi):
    """(k, C0, display) — weapon_laevateinn.hand_display 와 같은 꼴 (책 = 등의 가운데가 원점)"""
    lo, hi = np.array(lo, float), np.array(hi, float)
    extent = float(np.max(hi - lo))
    k = min(1.0, (wm.EXTENT_MAX - wm.EXTENT_MIN - 0.5) / extent)
    C0 = 8.0 - k * (lo + hi) / 2
    R_fp, s_fp = _frame(FP_FACE, FP_UP), FP_SCALE / k
    t_fp = FP_AT - wm.JAVA_FP_ARM - R_fp @ (s_fp * (C0 / 16 - 0.5))
    un = wm.rx(ARM_REST)  # 사람 공간 → 팔 공간 (팔이 18° 들려 있음)
    Q = wm.rx(math.radians(-90)) @ wm.ry(math.radians(180))
    R_3p, s_3p = Q.T @ un @ _frame(TP_FACE, TP_UP), TP_SCALE / k
    t_3p = Q.T @ (un @ TP_AT) - wm.JAVA_3P_OFFSET - R_3p @ (s_3p * (C0 / 16 - 0.5))
    return k, C0, {"firstperson_righthand": wm.display(R_fp, s_fp, t_fp), "thirdperson_righthand": wm.display(R_3p, s_3p, t_3p)}


# ------------------------------------------------------------ 그림판


def hx(*c):
    return _hx(*c)


def steps(n, *c):
    return _steps(n, *c)


def col(c):
    """#rrggbb · (r, g, b) · (r, g, b, a) → 4칸"""
    if isinstance(c, str):
        c = [int(c[i:i + 2], 16) for i in range(1, len(c), 2)]
    c = np.array(list(c), float)
    return c if len(c) == 4 else np.append(c, 255.0)


class Art:
    """작은 그림판 (h 줄 × w 칸). 0번 줄 = 위 · 0번 칸 = 등 쪽"""

    def __init__(self, h, w, c=(0, 0, 0, 0)):
        self.h, self.w = h, w
        self.a = np.zeros((h, w, 4)) + col(c)

    def copy(self):
        o = Art(self.h, self.w)
        o.a = self.a.copy()
        return o

    def put(self, r, c, v):
        if 0 <= r < self.h and 0 <= c < self.w:
            self.a[r, c] = col(v)
        return self

    def rect(self, r0, r1, c0, c1, v):
        self.a[max(0, r0):max(0, r1), max(0, c0):max(0, c1)] = col(v)
        return self

    def frame(self, k, v, sides="tblr"):
        """가장자리에서 k 칸째 줄 (v = 색 또는 (r, c) → 색)"""
        f = v if callable(v) else (lambda r, c: v)
        for r in range(k, self.h - k):
            for c in range(k, self.w - k):
                on = ("t" in sides and r == k) or ("b" in sides and r == self.h - 1 - k) or ("l" in sides and c == k) or ("r" in sides and c == self.w - 1 - k)
                if on:
                    self.a[r, c] = col(f(r, c))
        return self

    def grad(self, pal, fn, r0=0, r1=None, c0=0, c1=None):
        """fn(r, c) → 0 ~ 1 을 색 줄 pal 로"""
        n = len(pal) - 1
        for r in range(r0, self.h if r1 is None else r1):
            for c in range(c0, self.w if c1 is None else c1):
                q = fn(r, c)
                if q is not None:
                    self.a[r, c, :3] = pal[int(round(min(1.0, max(0.0, q)) * n))]
                    self.a[r, c, 3] = 255.0
        return self

    def stamp(self, rows, legend, r0=None, c0=None, flip=False):
        """글자 그림 (가운데 맞춤이 기본): legend[글자] = 색"""
        w = max(len(x) for x in rows)
        r0 = (self.h - len(rows)) // 2 if r0 is None else r0
        c0 = (self.w - w) // 2 if c0 is None else c0
        for i, line in enumerate(rows):
            line = line.ljust(w)
            for j, ch in enumerate(line[::-1] if flip else line):
                if ch in legend:
                    self.put(r0 + i, c0 + j, legend[ch])
        return self

    def holes(self, fn):
        for r in range(self.h):
            for c in range(self.w):
                if fn(r, c):
                    self.a[r, c, 3] = 0
        return self


def frames(fn):
    """장마다 그림 fn(장) → 목록"""
    return [fn(f) for f in range(FRAMES)]


def beat(f, phase=0.0):
    """숨 쉬는 밝기 0 ~ 1"""
    return 0.5 + 0.5 * math.sin(TAU * (f / FRAMES + phase))


# ------------------------------------------------------------ 상자

SIDE = {1: {"east": "cover", "west": "page", "south": "edge", "north": "hinge", "up": "top", "down": "bottom"},
        -1: {"east": "cover", "west": "page", "north": "edge", "south": "hinge", "up": "top", "down": "bottom"}}


def _painter(sg, w0, w1, art):
    """면마다 그림 (Art · 장 목록 · 색) → weapon_laevateinn 의 재질 함수"""
    cache = {}

    def pick(name):
        v = art.get(name, art.get("*"))
        if v is None:
            v = next(iter(art.values()))
        return v

    def fn(ctx):
        name = SIDE[sg][ctx.face] if sg else ctx.face
        v = pick(name)
        if isinstance(v, (list, tuple)) and len(v) == FRAMES:
            v = v[ctx.frame]
        if not isinstance(v, Art):
            key = (name, str(v))
            if key not in cache:
                cache[key] = col(v)
            return np.repeat(cache[key][None, :], ctx.n, axis=0)
        p = ctx.part
        q = (p.lo + ctx.Q * (p.hi - p.lo))
        x = (q[:, 0] - p.lo[0]) / max(1e-9, p.hi[0] - p.lo[0])
        y = (q[:, 1] - p.lo[1]) / max(1e-9, p.hi[1] - p.lo[1])
        z = q[:, 2] * (sg or 1)
        u = (z - w0) / max(1e-9, w1 - w0)
        if name in ("cover", "page", "east", "west"):
            r, c = 1 - y, u
        elif name in ("top", "bottom", "up", "down"):
            r, c = x, u
        else:
            r, c = 1 - y, x
        a = v.a
        if name in ("cover", "east"):  # 바깥 면은 앞 · 아래를 봐서 게임에서 가장 어두움 → 조금 밝게
            a = a.copy()
            a[..., :3] = 255.0 * (a[..., :3] / 255.0) ** LIFT
        return a[np.clip((r * a.shape[0]).astype(int), 0, a.shape[0] - 1), np.clip((c * a.shape[1]).astype(int), 0, a.shape[1] - 1)]

    return fn


def still(art):
    return not any(isinstance(v, list) and len(v) == FRAMES for v in art.values())


class Half:
    """책의 한쪽 (sg = -1 왼쪽 장 · +1 오른쪽 장) — 상자는 펼치기 전 좌표로"""

    def __init__(self, d, sg, ang=ANG, shift=0.0):
        self.d, self.sg, self.ang, self.shift = d, sg, ang, shift

    def box(self, x0, x1, y0, y1, w0, w1, art, emit=0, faces=None, D=1.0, alpha=False, ang=None, name=None):
        """art = {"cover" · "page" · "top" · "bottom" · "edge" · "hinge" · "*": Art 또는 색 또는 12장}"""
        if not isinstance(art, dict):
            art = {"*": art}
        sg = self.sg
        a = self.ang if ang is None else ang
        rot = ("y", -sg * a, (0.0, 0.0, 0.0)) if a else None
        kw = {"D": D, "static": still(art)}
        if faces:
            back = {v: k for k, v in SIDE[sg].items()}
            kw["faces"] = tuple(f for f in L.FACES if f in {back[n] for n in faces})
        if alpha:
            kw["alpha"] = True
        z0, z1 = sorted((sg * w0, sg * w1))
        return self.d.box(x0, x1, y0, y1, z0, z1, _painter(sg, w0, w1, art), emit, rot=rot, name=name, **kw)

    def spot(self, x, y, w, ang=None):
        """펼치기 전 (x, y, w) → 디자인 좌표 (따로 놓는 보석 · 기둥의 자리)"""
        a = math.radians(-self.sg * (self.ang if ang is None else ang))
        z = self.sg * w
        return np.array([math.cos(a) * x + math.sin(a) * z, y, -math.sin(a) * x + math.cos(a) * z])


def block(d, x0, x1, y0, y1, z0, z1, art, emit=0, rot=None, faces=None, D=1.0, alpha=False, name=None):
    """책과 함께 접히지 않는 상자 (등 · 떠 있는 것). 면 이름 = 자바 면"""
    if not isinstance(art, dict):
        art = {"*": art}
    kw = {"D": D, "static": still(art)}
    if faces:
        kw["faces"] = faces
    if alpha:
        kw["alpha"] = True
    return d.box(x0, x1, y0, y1, z0, z1, _painter(0, z0, z1, art), emit, rot=rot, name=name, **kw)


def shaded(pal, lv=None):
    """면 방향마다 한 단 (상자 하나를 한 색 줄로): pal = 어두움 → 밝음, lv = 넓은 면의 단"""
    n = len(pal)
    b = (n - 1) * 0.6 if lv is None else lv

    def g(k):
        return tuple(pal[int(min(n - 1, max(0, round(k))))])

    return {"cover": g(b), "page": g(b), "edge": g(b - 0.5), "hinge": g(b - 1), "top": g(b + 1), "bottom": g(b - 1.5), "east": g(b), "west": g(b), "north": g(b - 0.5),
            "south": g(b - 0.5), "up": g(b + 1), "down": g(b - 1.5)}



def rects(mask):
    """찬 칸 (세로 × 가로 참 · 거짓) → 겹치지 않는 네모 [(r0, r1, c0, c1)] — 큰 것부터"""
    m = mask.copy()
    out = []
    while m.any():
        best = None
        hgt = np.zeros(m.shape[1] + 1, int)
        for r in range(m.shape[0]):
            hgt[:-1] = np.where(m[r], hgt[:-1] + 1, 0)
            stack = []
            for c in range(m.shape[1] + 1):
                start = c
                while stack and stack[-1][1] >= hgt[c]:
                    c0, h0 = stack.pop()
                    area = h0 * (c - c0)
                    if h0 and (best is None or area > best[0]):
                        best = (area, r - h0 + 1, r + 1, c0, c)
                    start = c0
                stack.append((start, hgt[c]))
        _, r0, r1, c0, c1 = best
        m[r0:r1, c0:c1] = False
        out.append((r0, r1, c0, c1))
    return out


def crop(art, r0, r1, c0, c1):
    if isinstance(art, list):
        return [crop(a, r0, r1, c0, c1) for a in art]
    o = Art(r1 - r0, c1 - c0)
    o.a = art.a[r0:r1, c0:c1].copy()
    return o


def solid(put, art, x0, x1, y_top, w0, sides, emit=0, back=None, name=None):
    """빈 칸이 있는 그림 → 두께가 있는 판 (네모로 나눠 상자로, 드러난 옆면만). put = Half.box 또는 block 을 감싼 함수 (x0, x1, y0, y1, w0, w1, art, emit, faces, name)
    sides = (위, 바깥 모서리, 아래, 등 쪽) 색. back = 안쪽 면 그림 (없으면 같은 그림)"""
    a0 = art[0] if isinstance(art, list) else art
    m = a0.a[..., 3] > 0
    h, w = m.shape
    at = lambda r, c: 0 <= r < h and 0 <= c < w and m[r, c]  # noqa: E731
    for r0, r1, c0, c1 in rects(m):
        faces = ["cover", "page"]
        if any(not at(r0 - 1, c) for c in range(c0, c1)):
            faces.append("top")
        if any(not at(r1, c) for c in range(c0, c1)):
            faces.append("bottom")
        if any(not at(r, c1) for r in range(r0, r1)):
            faces.append("edge")
        if any(not at(r, c0 - 1) for r in range(r0, r1)):
            faces.append("hinge")
        cut = crop(art, r0, r1, c0, c1)
        bk = cut if back is None else back if not isinstance(back, (Art, list)) else crop(back, r0, r1, c0, c1)
        put(x0, x1, y_top - r1, y_top - r0, w0 + c0, w0 + c1, {"cover": cut, "page": bk, "top": sides[0], "edge": sides[1], "bottom": sides[2], "hinge": sides[3]}, emit, faces, name)


def half_put(s, ang=None):
    return lambda x0, x1, y0, y1, w0, w1, art, emit, faces, name: s.box(x0, x1, y0, y1, w0, w1, art, emit, faces=faces, ang=ang, name=name)


def flat_put(d, sg=1, rot=None):
    """가운데 (접히지 않는) 판: 그림 0번 칸 = -z (sg = 1)"""
    names = {"cover": "east", "page": "west", "top": "up", "bottom": "down", "edge": "south", "hinge": "north"}
    return lambda x0, x1, y0, y1, w0, w1, art, emit, faces, name: block(d, x0, x1, y0, y1, w0, w1, {names[k]: v for k, v in art.items()}, emit, rot=rot,
                                                                         faces=tuple(names[f] for f in faces), name=name)


def prism(d, at, ang, n, w, pal, emit=6, cut=3, t=None, lv=0.3, name="prism"):
    """뾰족한 기둥 (y-z 평면에서 ang 도 — 0 = 위, + = +z 쪽): 마디 cut 개, 끝으로 갈수록 좁고 밝음"""
    x, y, z = at
    t = w * 0.36 if t is None else t
    rot = ("x", float(ang), (x, y, z)) if ang else None
    lim = [0.0, 0.62, 0.86, 1.0] if cut == 3 else [0.0, 0.72, 1.0] if cut == 2 else [i / float(cut) for i in range(cut + 1)]
    wid = [1.0, 0.66, 0.3] if cut == 3 else [1.0, 0.5] if cut == 2 else [1.0 - 0.8 * i / cut for i in range(cut)]
    m = len(pal) - 1
    for i in range(cut):
        g = lv + (1 - lv) * (lim[i] + lim[i + 1]) / 2.0
        c = lambda k: tuple(pal[int(min(m, max(0, round(g * m + k))))])  # noqa: E731,B023
        hw, tt = w / 2.0 * wid[i], t * (1.0 - 0.18 * i)
        a = Art(max(1, int(round(n * (lim[i + 1] - lim[i])))), max(1, int(round(2 * hw))))
        for cc in range(a.w):
            a.a[:, cc] = col(c(0.9 if cc < (a.w + 1) // 2 else -0.9))  # 앞면 = 밝은 면 · 어두운 면
        b = {"east": a, "west": a, "north": c(1.4), "south": c(-1.6), "up": c(1.5), "down": c(-2)}
        faces = ("east", "west", "north", "south") + (("up",) if i == cut - 1 or wid[i + 1] < wid[i] else ()) + (("down",) if i == 0 else ())
        block(d, x - tt, x + tt, y + n * lim[i], y + n * lim[i + 1], z - hw, z + hw, b, emit, rot=rot, faces=faces, name=name)


def bar(d, p0, p1, w, pal, emit=0, lv=None, t=None, x=None, grow=0.3, name="bar"):
    """두 점 (x, y, z) 을 잇는 네모 막대 (y-z 평면에서만 기움 — x 는 가운데 값)"""
    x = (p0[0] + p1[0]) / 2.0 if x is None else x
    dy, dz = p1[1] - p0[1], p1[2] - p0[2]
    n = math.hypot(dy, dz)
    ang = math.degrees(math.atan2(dz, dy))
    t = w / 2.0 if t is None else t
    block(d, x - t, x + t, p0[1] - grow, p0[1] + n + grow, p0[2] - w / 2.0, p0[2] + w / 2.0, shaded(pal, lv), emit, rot=("x", ang, (x, p0[1], p0[2])), name=name)


def chain(d, x, y, z, links, pal, hot=None, lock=None):
    """늘어진 사슬: 앞에서 보이는 고리 · 옆을 보는 고리가 번갈아. hot = 끊긴 끝의 색, lock = 끝에 자물쇠 (색 줄)"""
    for i in range(links):
        last = i == links - 1
        if i % 2 == 0:
            rows = ["III", "I.I", "I.I", "III"]
            if last and hot is not None:
                rows = ["III", "I.I", "I..", "h.."]
            a = Art(4, 3).stamp(rows, {"I": pal[len(pal) * 3 // 5], "h": hot if hot is not None else pal[-1]})
            solid(flat_put(d), a, x - 0.3, x + 0.3, y, z - 1.5, (tuple(pal[-1]), tuple(pal[2]), tuple(pal[0]), tuple(pal[2])), 0, name="link")
        else:
            block(d, x - 0.9, x + 0.9, y - 4.4, y + 0.6, z - 0.45, z + 0.45, shaded(pal, len(pal) * 0.45), 0, name="link")
        y -= 3.4
    if lock is not None:
        a = Art(8, 7).stamp(["..iii..", ".i...i.", ".i...i.", "ggggggg", "gGGkGGg", "gGGkGGg", "gGGkGGg", "ggggggg"],
                            {"i": pal[len(pal) * 3 // 5], "g": lock[len(lock) // 2], "G": lock[-1], "k": "#160a04"})
        solid(flat_put(d), a, x - 1.1, x + 1.1, y + 0.6, z - 3.5, (tuple(lock[-1]), tuple(lock[len(lock) // 2]), tuple(lock[0]), tuple(lock[len(lock) // 2])), 2, name="lock")
    return y


def orbit(d, x, yc, zc, R, w, pal, emit=10, n=16, t=0.45, skip=(), lv=None, name="ring"):
    """세운 고리 (y-z 평면): 막대 n 개"""
    L_ = 2 * R * math.tan(math.pi / n)
    for i in range(n):
        if i in skip:
            continue
        a = 360.0 * i / n
        ar = math.radians(a)
        y, z = yc + R * math.cos(ar), zc + R * math.sin(ar)
        g = (0.5 + 0.5 * math.cos(ar)) if lv is None else lv
        m = len(pal) - 1
        c = lambda k: tuple(pal[int(min(m, max(0, round(g * m + k))))])  # noqa: E731,B023
        block(d, x - t, x + t, y - w / 2.0, y + w / 2.0, z - L_ / 2.0 - 0.05, z + L_ / 2.0 + 0.05, {"east": c(0), "west": c(0), "up": c(1), "down": c(-1)}, emit,
              rot=("x", a, (x, y, z)) if a else None, faces=("east", "west", "up", "down"), name=name)


# ------------------------------------------------------------ 책 몸통


def paper_edge(h, w, a, b, vertical=True):
    """종이 옆면: 낱장이 겹친 줄"""
    o = Art(h, w, a)
    for r in range(h):
        for c in range(w):
            if (c if vertical else r) % 2 == 1:
                o.put(r, c, b)
    return o


def text_rows(art, ink, seed, r0, r1, c0, c1, step=2, gap=0.24):
    """글줄: step 줄마다 끊긴 낱말"""
    rnd = np.random.RandomState(seed)
    for r in range(r0, r1, step):
        c = c0
        end = c1 - (rnd.randint(0, max(1, (c1 - c0) // 2)) if rnd.rand() < 0.4 else 0)
        while c < end:
            n = rnd.randint(1, 4)
            for k in range(n):
                if c + k < end:
                    art.put(r, c + k, ink)
            c += n + 1
    return art


def page_art(pal, h, w, draw=None):
    """종이 한 면: 등 쪽이 어둡고 가장자리가 밝음 (pal = 어두움 → 밝음) 위에 draw(Art)"""
    a = Art(h, w)
    a.grad(pal, lambda r, c: 0.25 + 0.75 * min(1.0, c / (w * 0.45)) - (0.12 if r == h - 1 else 0))
    if draw:
        draw(a)
    return a


def cover_art(panel, rim, groove, draw=None, h=H, w=W, lit=0.0, frame=True):
    """표지 한 장: 밝은 테 한 칸 · 어두운 홈 한 칸 · 넓은 판 (위 · 바깥이 밝음) 위에 draw(Art)"""
    a = Art(h, w)
    a.grad(panel, lambda r, c: 0.28 + 0.34 * (1 - r / (h - 1.0)) + 0.34 * c / (w - 1.0) + lit)
    if frame:
        a.frame(1, groove, "tbr")
        a.frame(0, lambda r, c: rim[int(round((1 - r / (h - 1.0)) * (len(rim) - 1) * 0.6 + c / (w - 1.0) * (len(rim) - 1) * 0.4))], "tbr")
        for r in range(h):
            a.put(r, 0, groove)
    if draw:
        draw(a)
    return a


def mirror_rows(rows):
    """오른쪽 반 → 좌우 대칭 (가운데 한 칸은 함께 씀)"""
    w = max(len(r) for r in rows)
    return [r.ljust(w, ".")[:0:-1] + r.ljust(w, ".") for r in rows]
