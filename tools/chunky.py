#!/usr/bin/env python3
"""큰 덩어리 보스 그리기 도구 (2027-01-01 — 사용자 사진 「타이탄 크래그」 · "먼가 보스들이 다 고퀄로 할려다 보니 저퀄이 되고 있는거 같아서 이런 사진 느낌으로"):
큰 상자 몇십 개 · 굵은 픽셀 (1칸 = 배율 / 16 블록) · 납작한 색 두세 톤 + 한 칸 굵기의 네모난 이음줄 · 어두운 관절. 얼룩 · 디더 · 굽기 그늘은 쓰지 않음 (그늘은 게임의 면 밝기).

좌표 (캔버스와 같음): 앞 = -z, 오른쪽 = +x (보는 사람에게는 왼쪽), y 위 · px. 상자 회전은 한 축 · 22.5° 의 배수만 (자바 아이템 모델에 그대로 — 아니면 pc_bosses 가 자식 뼈로 뺌).
내보내기: tools/boss_art/<키>/ 에 geo · animation · png · glow · meta (tools/pc_boss_export.mjs 와 같은 모양) → tools/pc_bosses.py 가 게임 자원으로.
상태 텍스처 (variants): 같은 상자 · 같은 칸 배치에 그림만 다름 (칠하기 함수의 v — 0 = 기본).
굵기 (px): 한 칸이 모델 몇 px 인지 (작은 배율의 보스도 칸이 0.2 ~ 0.4블록이 되게). 상자 크기는 px 의 배수가 좋음.
있는 보스를 다시 그릴 때 (열두 보스를 이렇게 그렸다가 사용자가 되돌림 2027-01-02 — 그 그림 도구는 커밋 9c4974d6 의 tools/chunky_bosses.py): Boss.load 로 뼈대를 그대로 가져와 상자만 새로 (동작 파일은 건드리지 않음).
"""
import json
import math
import os

import numpy as np
from PIL import Image

FACES = ("right", "front", "left", "back", "top", "bottom")
# 면 → (u 축, v 축, 법선 축, u 부호, v 부호, 법선 부호): 앞면 칸 0 = +x 쪽, 오른면 칸 0 = 뒤, 윗면 윗줄 = 뒤
PL = {"right": (2, 1, 0, -1, -1, 1), "left": (2, 1, 0, 1, -1, -1), "top": (0, 2, 1, 1, 1, 1), "bottom": (0, 2, 1, 1, -1, -1), "back": (0, 1, 2, 1, -1, 1), "front": (0, 1, 2, -1, -1, -1)}


def hx(h):
    h = h.lstrip("#")
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], float) / 255


def rnd(i, j, k, s):
    v = np.sin(i * 12.9898 + j * 78.233 + k * 37.719 + s * 4.581) * 43758.5453
    return v - np.floor(v)


class Face:
    """면 하나의 칸들: x · y (칸) · w · h · X Y Z (모델 좌표) · edge (가장자리까지 칸) · face · v (상태 텍스처 번호)"""

    def __init__(self, face, size, o, v, px=1):
        ua, va, wa, ud, vd, sg = PL[face]
        pw, ph = size[ua], size[va]
        self.face, self.v, self.size = face, v, size
        self.w, self.h = (max(1, math.ceil(a - 1e-6) if px == 1 else round(a / px)) for a in (pw, ph))
        self.y, self.x = np.mgrid[0:self.h, 0:self.w].astype(float)
        u, w = (self.x + 0.5) / self.w, (self.y + 0.5) / self.h
        if face in ("top", "bottom"):
            u, w = 1 - u, 1 - w
        p = [None] * 3
        p[ua], p[va] = (u - 0.5) * pw * ud, (w - 0.5) * ph * vd
        p[wa] = np.full_like(u, size[wa] / 2 * sg)
        self.X, self.Y, self.Z = (p[i] + o[i] + size[i] / 2 for i in range(3))
        self.edge = np.minimum(np.minimum(self.x, self.w - 1 - self.x), np.minimum(self.y, self.h - 1 - self.y))
        self.side = face not in ("top", "bottom")

    def fill(self, c):
        return np.tile(hx(c) if isinstance(c, str) else c, (self.h, self.w, 1))


# ------------------------------------------------------------------ 재질

def seams(w, h, seed, den=4.6, rows=False):
    """굵은 이음줄: 가로줄 (4 ~ 5칸마다) + 띠마다 엇갈린 세로줄 + 꺾인 토막 → (줄 마스크, 판 번호)"""
    m = np.zeros((h, w), bool)
    pid = np.zeros((h, w), int)

    def r(a, b=0.0):
        return float(rnd(a * 1.0, b * 1.0, seed * 1.0, 3))
    n = max(0, round(h / den) - 1)
    ys = [int(round((i + 1) * h / (n + 1) + (r(i, 1) - .5) * 1.6)) for i in range(n)]
    b = [-1] + ys + [h]
    for i in range(len(b) - 1):
        y0, y1 = b[i] + 1, b[i + 1]
        k = 0 if rows else max(0, round(w / 7.5 + (r(i, 2) - .5) * 0.9) - (0 if w > 7 else 1))
        xs = sorted({int(round((j + 1) * w / (k + 1) + (r(i, 3 + j) - .5) * 3.2 + (1.4 if i % 2 else -1.4))) for j in range(k)})
        xs = [x for x in xs if 2 <= x <= w - 3]
        for x in xs:
            m[y0:y1, x] = True
        for j, (xa, xb) in enumerate(zip([-1] + xs, xs + [w])):
            pid[y0:y1, xa + 1:xb] = i * 7 + j + 1
        if xs and y1 - y0 >= 4 and r(i, 9) > 0.35:
            x = xs[0]
            yy = y0 + 1 + int(r(i, 8) * (y1 - y0 - 2))
            d = 1 if r(i, 7) > .5 else -1
            m[yy, max(0, min(x, x + d * 2)):max(x, x + d * 2) + 1] = True
    for i, y in enumerate(ys):
        if 0 < y < h:
            m[y] = True
            g = int(r(i, 11) * w)
            m[y, g:g + (2 if w > 8 and not rows else 0)] = False
    return m, pid


def block(pal, seed=0, line=True, flat=False, stars=None, glow_line=False, rim=True, rows=False):
    """덩어리 재질. pal = (밝은 판, 보통 판, 이음줄, 아랫줄) — 상태 텍스처마다 다르면 [pal0, pal1]. stars = 별 (밝은 한 칸) 색. rows = 가로줄만 (빛나는 이음줄이 F · T 같은 글자로
    보이지 않게 — 갈비뼈처럼). 칠하기 함수를 돌려줌"""
    def f(q):
        p = pal[q.v] if isinstance(pal, list) else pal
        st = stars[q.v] if isinstance(stars, list) else stars
        gl = glow_line[q.v] if isinstance(glow_line, list) else glow_line
        L, M, K, D = (hx(c) for c in p)
        h, w = q.h, q.w
        c, g = np.tile(M, (h, w, 1)), np.zeros((h, w))
        fs = seed * 11 + 1 + FACES.index(q.face)
        if line and w >= 4 and h >= 4 and not flat:
            m, pid = seams(w, h, fs, rows=rows)
            c = np.where((rnd(pid * 1.0, pid * 0.0, pid * 0.0 + fs, 5) > 0.45)[..., None], L, M)
            c = np.where(m[..., None], K, c)
            if gl:
                g = np.where(m, 1.0, 0.0)
        elif w * h > 6:
            c = np.where((rnd(np.floor(q.x / 3), np.floor(q.y / 2), q.x * 0 + fs, 5) > 0.62)[..., None], L, c)
        if rim and h >= 3 and q.side:
            c = np.where((q.y == 0)[..., None], L * 0.85 + 0.15, c)
            c = np.where((q.y == h - 1)[..., None], D if flat else c * 0.80, c)
        if st:
            s = (rnd(q.x, q.y, q.x * 0 + fs, 9) > 0.965) & (q.edge > 0)
            c, g = np.where(s[..., None], hx(st), c), np.where(s, 1.0, g)
        return c, g
    return f


def grooves(pal, every=3, seed=0):
    """세로 골 (호박 · 나무 · 널빤지): pal = (밝은, 보통, 골, 아랫줄)"""
    def f(q):
        L, M, K, D = (hx(c) for c in pal)
        x = q.x if q.side else q.x
        band = np.floor(x / every)
        c = np.where((rnd(band, band * 0, band * 0 + seed + FACES.index(q.face), 5) > 0.5)[..., None], L, M)
        c = np.where(((x % every == every - 1) & (x < q.w - 1))[..., None], K, c)
        if q.side and q.h >= 3:
            c = np.where((q.y == q.h - 1)[..., None], D, c)
        return c, np.zeros((q.h, q.w))
    return f


def slits(pal, every=4, glow=True, seed=0):
    """같은 사이의 빛나는 세로 틈 (아가미처럼): pal = (밝은, 보통, 빛나는 틈, 아랫줄)"""
    def f(q):
        L, M, K, D = (hx(c) for c in pal)
        off = (q.w - 1) % every // 2
        band = np.floor((q.x - off + every) / every)
        c = np.where((rnd(band, band * 0, band * 0 + seed + FACES.index(q.face), 5) > 0.5)[..., None], L, M)
        m = ((q.x - off) % every == 0) & (q.x > 0) & (q.x < q.w - 1) & q.side
        c = np.where(m[..., None], K, c)
        return c, np.where(m & glow, 1.0, 0.0)
    return f


def stamp(base, rows, legend, face="front", dx=0, dy=0, only=None):
    """면 하나에 글자 그림을 얹음 (보는 사람 쪽에서 본 그대로). legend = {글자: (색, 빛나는지)} · 색은 상태마다 [c0, c1] 도 됨 · '.' = 밑 그림. 가운데 맞춤 + dx · dy (칸)"""
    rows = [r for r in (rows.strip("\n").split("\n") if isinstance(rows, str) else rows)]

    def f(q):
        c, g = base(q)
        c, g = np.array(np.broadcast_to(c, (q.h, q.w, 3)), float), np.array(np.broadcast_to(np.asarray(g, float), (q.h, q.w)), float)
        if q.face not in ((face,) if isinstance(face, str) else face) or (only is not None and q.v != only):
            return c, g
        H, W = len(rows), max(len(r) for r in rows)
        y0, x0 = (q.h - H) // 2 + dy, (q.w - W) // 2 + dx
        for j, r in enumerate(rows):
            for i, ch in enumerate(r):
                if ch in legend and 0 <= y0 + j < q.h and 0 <= x0 + i < q.w:
                    col, gl = legend[ch]
                    c[y0 + j, x0 + i], g[y0 + j, x0 + i] = hx(col[q.v] if isinstance(col, list) else col), float(gl[q.v] if isinstance(gl, list) else gl)
        return c, g
    return f


def edge(base, color, sides, glow=1.0, faces=None):
    """가장자리 한 줄 (칼날 · 빛나는 테): sides = 면 → 'l' · 'r' · 't' · 'b' 글자들"""
    def f(q):
        c, g = base(q)
        c, g = np.array(np.broadcast_to(c, (q.h, q.w, 3)), float), np.array(np.broadcast_to(np.asarray(g, float), (q.h, q.w)), float)
        for k in sides.get(q.face, ""):
            m = {"l": q.x == 0, "r": q.x == q.w - 1, "t": q.y == 0, "b": q.y == q.h - 1}.get(k, np.ones_like(q.x, bool))
            col = color[q.v] if isinstance(color, list) else color
            gl = glow[q.v] if isinstance(glow, list) else glow
            c, g = np.where(m[..., None], hx(col), c), np.where(m, gl, g)
        return c, g
    return f


def split(top, low, k):
    """옆면 아래 k 줄과 밑면은 low (배), 나머지는 top"""
    def f(q):
        ca, ga = top(q)
        cb, gb = low(q)
        m = (q.y >= q.h - k) if q.side else np.full((q.h, q.w), q.face == "bottom")
        return np.where(m[..., None], cb, ca), np.where(m, gb, ga)
    return f


def pick(*paints):
    """상태 텍스처마다 다른 칠하기"""
    return lambda q: paints[min(q.v, len(paints) - 1)](q)


def lit(c, rim=None):
    """스스로 빛나는 납작한 색 (rim = 가장자리 색). 색은 상태마다 [c0, c1] 도 됨"""
    def f(q):
        a = c[q.v] if isinstance(c, list) else c
        b = rim[q.v] if isinstance(rim, list) else rim
        col = np.where(((q.edge == 0) & (q.w > 2) & (q.h > 2))[..., None], hx(b or a), hx(a))
        return col, np.ones((q.h, q.w))
    return f


def plain(c, top=None):
    """한 색 + 밝은 윗줄"""
    return lambda q: (np.where(((q.y == 0) if q.side else (q.y < 0))[..., None], hx(top or c), hx(c)), np.zeros((q.h, q.w)))


# ------------------------------------------------------------------ 동작 곡선 (캔버스 pc-kit.js 의 이음과 같음)
EASE = {
    "lin": lambda u: u, "in": lambda u: u ** 3, "out": lambda u: 1 - (1 - u) ** 3, "io": lambda u: 0.5 - 0.5 * math.cos(math.pi * u), "hit": lambda u: u * u,
    "snap": lambda u: 1 - (1 - u) ** 5, "back": lambda u: 1 + 2.7 * (u - 1) ** 3 + 1.7 * (u - 1) ** 2, "hold": lambda u: 0.0 if u < 1 else 1.0,
}


def at(ks, t):
    """열쇠 [(시각, 값, 이음)] 의 t 초 값 — 이음은 앞 열쇠에서 이 열쇠로 오는 모양"""
    if len(ks) == 1 or t <= ks[0][0]:
        return list(ks[0][1])
    k = 0
    while k < len(ks) - 2 and t > ks[k + 1][0]:
        k += 1
    t0, a = ks[k][0], ks[k][1]
    t1, b = ks[k + 1][0], ks[k + 1][1]
    e = ks[k + 1][2] if len(ks[k + 1]) > 2 else "io"
    u = min(1.0, max(0.0, (t - t0) / (t1 - t0))) if t1 > t0 else 1.0
    f = EASE[e](u)
    return [x + (y - x) * f for x, y in zip(a, b)]


class Boss:
    def __init__(self, key, scale, variants=("",), px=1):
        self.key, self.scale, self.variants, self.px = key, scale, variants, px
        self.bones, self.B, self.cubes, self.anims = [], {}, [], {}
        self.kept = False  # 있는 뼈대 (동작 파일을 그대로 둠)

    @classmethod
    def load(cls, key, scale, variants=("",), px=1, root=None):
        """있는 보스의 뼈대 (tools/boss_art/<키>/<키>.geo.json 의 이름 · 부모 · 피벗 · 쉬는 회전) 를 그대로 가져옴 — 상자만 새로 그림"""
        root = root or os.path.join(os.path.dirname(os.path.abspath(__file__)), "boss_art")
        K = cls(key, scale, variants, px)
        K.kept = True
        for b in json.load(open(os.path.join(root, key, f"{key}.geo.json"), encoding="utf-8"))["minecraft:geometry"][0]["bones"]:
            p = b["pivot"]
            K.bone(b["name"], b.get("parent"), [-p[0] + 0.0, p[1], p[2]], b.get("rotation"))
        return K

    def bone(self, name, parent, pivot, rot=None):
        b = {"name": name, "parent": parent, "pivot": [float(v) for v in pivot], "rot": [float(v) for v in rot] if rot else None}
        self.bones.append(b)
        self.B[name] = b
        return name

    def box(self, bone, o, s, paint, r=None, p=None):
        faces = {}
        for f in FACES:
            got = []
            for v in range(len(self.variants)):
                q = Face(f, s, o, v, self.px)
                c, g = paint(q)
                got.append((np.clip(np.broadcast_to(c, (q.h, q.w, 3)), 0, 1).copy(), np.broadcast_to(np.asarray(g, float), (q.h, q.w)).copy()))
            faces[f] = got
        if r:
            assert sum(1 for v in r if v) <= 1 and all(abs(v / 22.5 - round(v / 22.5)) < 1e-6 and abs(v) <= 45 for v in r), f"{bone} {o}: 상자 회전은 한 축 · 22.5° 배수 {r}"
        self.cubes.append({"bone": bone, "o": [float(v) for v in o], "s": [float(v) for v in s], "r": [float(v) for v in r] if r and any(r) else None,
                           "p": [float(v) for v in (p or [o[i] + s[i] / 2 for i in range(3)])], "faces": faces})

    def mirror(self):
        """좌우를 뒤집음 (거울 분신 — 뼈는 이미 뒤집힌 뼈대를 가져온 뒤, 상자만 본래 모습대로 그리고 부름)"""
        for c in self.cubes:
            c["o"][0], c["p"][0] = -(c["o"][0] + c["s"][0]), -c["p"][0]
            if c["r"]:
                c["r"] = [c["r"][0], -c["r"][1], -c["r"][2]]
            F = {f: [(a[:, ::-1].copy(), g[:, ::-1].copy()) for a, g in got] for f, got in c["faces"].items()}
            F["right"], F["left"] = F["left"], F["right"]
            c["faces"] = F

    def flicker(self, eps=0.05, least=3.0):
        """같은 평면에 같은 쪽을 보는 면이 겹친 곳 (게임에서 깜빡임) 을 찾음 → [(상자 번호 a, 면 a, 상자 번호 b, 면 b, 겹친 넓이 px²)]. 다른 상자 속에 숨은 곳 · 같은 색끼리는 뺌.
        뼈가 다르면 쉬는 회전이 같은 (없는) 것끼리만 봄"""
        def turn(c, p, n=False):
            if not c["r"]:
                return p
            ax = next(i for i, v in enumerate(c["r"]) if v)
            t = math.radians(c["r"][ax])
            o = np.zeros(3) if n else np.array(c["p"])
            q, i, j = np.array(p, float) - o, (ax + 1) % 3, (ax + 2) % 3
            r = q.copy()
            r[..., i], r[..., j] = q[..., i] * math.cos(t) - q[..., j] * math.sin(t), q[..., i] * math.sin(t) + q[..., j] * math.cos(t)
            return r + o

        def back(c, p):
            return turn({**c, "r": [-v for v in c["r"]]}, p) if c["r"] else np.array(p, float)

        def rest(b):
            out = []
            while b:
                if self.B[b]["rot"] and any(self.B[b]["rot"]):
                    out.append((b, tuple(self.B[b]["rot"])))
                b = self.B[b]["parent"]
            return tuple(out)
        L = []
        for ci, c in enumerate(self.cubes):
            o, s = np.array(c["o"]), np.array(c["s"])
            for f in FACES:
                ua, va, wa, _, _, sg = PL[f]
                P = np.tile(o, (4, 1))
                for k, (a, b) in enumerate(((0, 0), (1, 0), (1, 1), (0, 1))):
                    P[k, ua] += a * s[ua]
                    P[k, va] += b * s[va]
                if sg > 0:
                    P[:, wa] += s[wa]
                n = np.zeros(3)
                n[wa] = sg
                n = turn(c, n, True)
                P = turn(c, P)
                L.append((ci, f, n, float(n @ P[0]), P))
        R = [rest(c["bone"]) for c in self.cubes]

        def clip(A, Bp, n):
            """볼록 다각형 A 를 Bp 로 자름 (같은 평면)"""
            out = [np.array(p) for p in A]
            m = Bp.mean(0)
            for i in range(len(Bp)):
                a, b = Bp[i], Bp[(i + 1) % len(Bp)]
                e = np.cross(n, b - a)
                if (m - a) @ e < 0:
                    e = -e
                e /= max(1e-9, np.linalg.norm(e))
                src, out = out, []
                for j in range(len(src)):
                    p, q = src[j], src[(j + 1) % len(src)]
                    dp, dq = (p - a) @ e, (q - a) @ e
                    if dp >= 0:
                        out.append(p)
                    if (dp >= 0) != (dq >= 0):
                        out.append(p + (q - p) * dp / (dp - dq))
                if len(out) < 3:
                    return None
            return np.array(out)

        def color(ci, f, p):
            c = self.cubes[ci]
            q = back(c, p) - np.array(c["o"]) - np.array(c["s"]) / 2
            ua, va, _, ud, vd, _ = PL[f]
            img = c["faces"][f][0][0]
            h, w = img.shape[:2]
            u, v = q[ua] * ud / c["s"][ua] + .5, q[va] * vd / c["s"][va] + .5
            if f in ("top", "bottom"):
                u, v = 1 - u, 1 - v
            return img[min(h - 1, max(0, int(v * h))), min(w - 1, max(0, int(u * w)))]
        bad = []
        for i in range(len(L)):
            ci, fi, ni, di, Pi = L[i]
            for j in range(i + 1, len(L)):
                cj, fj, nj, dj, Pj = L[j]
                if ci == cj or abs(di - dj) > eps or ni @ nj < 0.9999 or (self.cubes[ci]["bone"] != self.cubes[cj]["bone"] and R[ci] != R[cj]):
                    continue
                C = clip(Pi, Pj, ni)
                if C is None:
                    continue
                area = 0.5 * np.linalg.norm(sum(np.cross(C[k] - C[0], C[k + 1] - C[0]) for k in range(1, len(C) - 1)))
                if area < least:
                    continue
                m = C.mean(0)
                seen = 0
                T = [m + (q - m) * t for q in C for t in (0.0, 0.45, 0.9)]
                for p in T:
                    x = p + ni * 0.12
                    hid = False
                    for ck, c in enumerate(self.cubes):
                        if ck in (ci, cj) or (c["bone"] != self.cubes[ci]["bone"] and R[ck] != R[ci]):
                            continue
                        y = back(c, x) - np.array(c["o"])
                        if np.all(y > 0) and np.all(y < np.array(c["s"])):
                            hid = True
                            break
                    if not hid and np.abs(color(ci, fi, p) - color(cj, fj, p)).max() > 0.05:
                        seen += 1
                if seen * 6 >= len(T):
                    bad.append((ci, fi, cj, fj, round(float(area), 1)))
        # 경첩: 동작은 거의 앞뒤 (x 축) 로 꺾으므로, 이어진 두 뼈에서 같은 x 에 있는 옆면은 꺾여도 늘 같은 평면 (턱과 머리의 이빨 · 팔꿈치 · 무릎) — 꺾이면 닿을 만큼 가까우면 겹친 것으로
        for i in range(len(L)):
            ci, fi, ni, di, Pi = L[i]
            if abs(ni[0]) < 0.9999:
                continue
            for j in range(i + 1, len(L)):
                cj, fj, nj, dj, Pj = L[j]
                a, b = self.cubes[ci]["bone"], self.cubes[cj]["bone"]
                if a == b or ni[0] * nj[0] < 0 or abs(di - dj) > eps or R[ci] != R[cj] or not (self.B[a]["parent"] == b or self.B[b]["parent"] == a or self.B[a]["parent"] == self.B[b]["parent"]):
                    continue
                ma, mb = Pi.mean(0)[1:], Pj.mean(0)[1:]
                if np.linalg.norm(ma - mb) < (np.linalg.norm(Pi[0] - Pi[2]) + np.linalg.norm(Pj[0] - Pj[2])) / 2 * 0.9:
                    bad.append((ci, fi, cj, fj, 0.0))
        return bad

    def settle(self, blocks=0.0125):
        """겹친 면마다 작은 상자 쪽을 0.0125블록 내밀어 깜빡임을 없앰 (그림 · 회전 중심은 그대로 — 눈에는 안 보이는 차이). 돌려줌 = 내민 면 수"""
        d, n = blocks * 16 / self.scale, 0
        vol = [float(np.prod(c["s"])) for c in self.cubes]   # 처음 크기로 (내밀면서 순서가 뒤집히지 않게)
        for _ in range(16):
            bad = self.flicker(eps=d * 0.6)
            if not bad:
                return n
            done = set()
            for a, fa, b, fb, _ in bad:
                i, f = (a, fa) if vol[a] < vol[b] * 0.999 else (b, fb)
                if (i, f) in done:
                    continue
                done.add((i, f))
                c, (_, _, w, _, _, sg) = self.cubes[i], PL[f]
                c["s"][w] += d
                if sg < 0:
                    c["o"][w] -= d
                n += 1
        print(f"!! {self.key}: 겹친 면이 남음 {[(self.cubes[a]['bone'], fa, self.cubes[b]['bone'], fb) for a, fa, b, fb, _ in bad][:6]}")
        return n

    # ---- 동작: bones = {뼈: {"r": 열쇠, "p": 열쇠, "s": 열쇠}} (열쇠 시각은 초). loop = False · True · "hold"
    def anim(self, name, length, bones, loop=False, override=True):
        out = {}
        n = round(length / 0.05)
        for bn, ch in bones.items():
            if bn not in self.B:
                raise SystemExit(f"{self.key}.{name}: 없는 뼈 {bn}")
            d = {}
            for k, full in (("r", "rotation"), ("p", "position"), ("s", "scale")):
                if k in ch:
                    d[full] = {f"{min(length, i * 0.05):.2f}": [round(v, 3) + 0.0 for v in at(ch[k], min(length, i * 0.05))] for i in range(n + 1)}
            out[bn] = d
        a = {"animation_length": length, "bones": out}
        if loop:
            a["loop"] = True if loop is True else "hold_on_last_frame"
        if override:
            a["override_previous_animation"] = True
        self.anims[name] = a

    def expr(self, name, bones, loop=True):
        """식으로 쓰는 반복 동작 (q.life_time 은 초)"""
        self.anims[name] = {"loop": loop, "bones": {b: {{"r": "rotation", "p": "position", "s": "scale"}[k]: v for k, v in ch.items()} for b, ch in bones.items()}}

    # ---- 판 짜기 · 내보내기
    def pack(self):
        uniq, key = {}, {}
        for ci, c in enumerate(self.cubes):
            for f, got in c["faces"].items():
                h, w = got[0][1].shape
                k = (w, h) + tuple((a * 255).astype("uint8").tobytes() + (g * 255).astype("uint8").tobytes() for a, g in got)
                key[(ci, f)] = k
                uniq.setdefault(k, (w, h))
        items = sorted(uniq.items(), key=lambda kv: (-kv[1][1], -kv[1][0]))
        best = None
        for tw in (64, 128, 256, 512, 1024):
            if any(w > tw for _, (w, h) in items):
                continue
            sky, pos = np.zeros(tw, int), {}
            for k, (w, h) in items:
                m = np.lib.stride_tricks.sliding_window_view(sky, w).max(1)
                x = int(m.argmin())
                pos[k] = (x, int(m[x]))
                sky[x:x + w] = int(m[x]) + h
            th = 32
            while th < sky.max():
                th *= 2
            if best is None or (tw * th, abs(math.log2(tw / th))) < (best[0] * best[1], abs(math.log2(best[0] / best[1]))):
                best = (tw, th, pos)
        tw, th, pos = best
        sheets = []
        for v in range(len(self.variants)):
            col, glow = np.zeros((th, tw, 4)), np.zeros((th, tw, 4))
            for ci, c in enumerate(self.cubes):
                for f, got in c["faces"].items():
                    a, g = got[v]
                    x, y = pos[key[(ci, f)]]
                    h, w = g.shape
                    col[y:y + h, x:x + w, :3], col[y:y + h, x:x + w, 3] = a, 1
                    glow[y:y + h, x:x + w, :3] = np.where((g > 0.5)[..., None], a, 0)
                    glow[y:y + h, x:x + w, 3] = g > 0.5
            sheets.append((Image.fromarray((col * 255 + 0.5).astype("uint8")), Image.fromarray((glow * 255 + 0.5).astype("uint8"))))
        uv = {k: [*pos[key[k]], self.cubes[k[0]]["faces"][k[1]][0][1].shape[1], self.cubes[k[0]]["faces"][k[1]][0][1].shape[0]] for k in key}
        return tw, th, uv, sheets

    def export(self, root):
        tw, th, uv, sheets = self.pack()
        by = {}

        def r3(v):
            return round(v, 3) + 0.0
        for ci, c in enumerate(self.cubes):
            F = {f: uv[(ci, f)] for f in FACES}
            (rw, rh), (fw, fh), (ww, wh) = F["right"][2:], F["front"][2:], F["top"][2:]
            cube = {"origin": [r3(-(c["o"][0] + c["s"][0])), r3(c["o"][1]), r3(c["o"][2])], "size": c["s"], "uv": {
                "east": {"uv": F["right"][:2], "uv_size": [rw, rh]}, "north": {"uv": F["front"][:2], "uv_size": [fw, fh]}, "west": {"uv": F["left"][:2], "uv_size": [rw, rh]},
                "south": {"uv": F["back"][:2], "uv_size": [fw, fh]}, "up": {"uv": [F["top"][0] + ww, F["top"][1] + wh], "uv_size": [-ww, -wh]},
                "down": {"uv": [F["bottom"][0] + ww, F["bottom"][1]], "uv_size": [-ww, wh]}}}
            if c["r"]:
                cube["pivot"] = [r3(-c["p"][0]), r3(c["p"][1]), r3(c["p"][2])]
                cube["rotation"] = c["r"]
            by.setdefault(c["bone"], []).append(cube)
        geo = {"format_version": "1.16.0", "minecraft:geometry": [{
            "description": {"identifier": f"geometry.rpg.{self.key}", "texture_width": tw, "texture_height": th, "visible_bounds_width": 16, "visible_bounds_height": 10,
                            "visible_bounds_offset": [0, 3, 0]},
            "bones": [{"name": b["name"], **({"parent": b["parent"]} if b["parent"] else {}), "pivot": [r3(-b["pivot"][0]), b["pivot"][1], b["pivot"][2]],
                       **({"rotation": b["rot"]} if b["rot"] else {}), "cubes": by.get(b["name"], [])} for b in self.bones]}]}
        d = os.path.join(root, self.key)
        os.makedirs(d, exist_ok=True)
        json.dump(geo, open(os.path.join(d, f"{self.key}.geo.json"), "w"), ensure_ascii=False, indent=1)
        meta = os.path.join(d, f"{self.key}.meta.json")
        if self.kept:
            old = json.load(open(meta, encoding="utf-8")) if os.path.exists(meta) else {"id": self.key}
            json.dump({**old, "tw": tw, "th": th, "cubes": len(self.cubes), "chunky": True}, open(meta, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
        else:
            json.dump({"format_version": "1.8.0", "animations": {f"animation.rpg.{self.key}.{k}": a for k, a in self.anims.items()}},
                      open(os.path.join(d, f"{self.key}.animation.json"), "w"), ensure_ascii=False, separators=(",", ":"))
        for v, (col, glow) in zip(self.variants, sheets):
            n = self.key + (f"_{v}" if v else "")
            col.save(os.path.join(d, f"{n}.png"))
            glow.save(os.path.join(d, f"{n}_glow.png"))
        if not self.kept:
            json.dump({"id": self.key, "scale": self.scale, "tw": tw, "th": th, "cubes": len(self.cubes), "chunky": True, "bones": [{"name": b["name"], "parent": b["parent"], "pivot": b["pivot"],
                       "rot": b["rot"]} for b in self.bones], "anims": {k: a.get("animation_length") for k, a in self.anims.items()}},
                      open(meta, "w"), ensure_ascii=False, indent=1)
        print(f"{self.key}: 뼈 {len(self.bones)} 상자 {len(self.cubes)} 판 {tw}x{th} 상태 {self.variants} 동작 {len(self.anims)}")
        return tw, th, uv, sheets

    def preview(self, d, name, v=0):
        """미리보기용 (캔버스 좌표 그대로): <name>.json · png · _glow.png"""
        tw, th, uv, sheets = self.pack()
        os.makedirs(d, exist_ok=True)
        sheets[v][0].save(f"{d}/{name}.png")
        sheets[v][1].save(f"{d}/{name}_glow.png")
        json.dump({"tw": tw, "th": th, "scale": self.scale, "bones": self.bones, "cubes": [{"bone": c["bone"], "o": c["o"], "s": c["s"], "r": c["r"], "p": c["p"], "blend": False,
                   "uv": {f: uv[(ci, f)] for f in FACES}} for ci, c in enumerate(self.cubes)]}, open(f"{d}/{name}.json", "w"))

    def pose(self, name, t, base=None):
        """동작의 t 초 자세 {뼈: {r, p, s}} (열쇠 동작만)"""
        out = {k: dict(v) for k, v in (base or {}).items()}
        a = self.anims[name]
        for bn, ch in a["bones"].items():
            d = {}
            for full, k in (("rotation", "r"), ("position", "p"), ("scale", "s")):
                if full in ch and isinstance(ch[full], dict):
                    ks = sorted((float(x), val) for x, val in ch[full].items())
                    d[k] = at([(x, val, "lin") for x, val in ks], t)
            out[bn] = d
        return out
