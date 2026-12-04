#!/usr/bin/env python3
"""갑옷 아이콘 그리기 (32×32 픽셀 아트 — tools/armor_gear_icons.py 가 씀).

부위 (투구 · 갑옷 · 바지 · 신발) × 모양 (heavy 판금 · medium 반판금 · light 가죽 · 천 · mystic 로브) 을 도형으로 쌓고
(부위마다 높이 → 법선 → 왼쪽 위 빛 → 다섯 톤 — 그림자는 푸른 쪽, 밝은 곳은 노란 쪽으로 색을 돌림),
테두리 (빛 쪽은 조금 밝게), 겹친 판 사이 선, 장식 (가시 · 뿔 · 불꽃 · 고드름 · 결정 · 깃털 · 털 · 룬 · 균열 …) 과
보석 (컨셉 색) 을 얹음.
"""
import colorsys
import math
import random

import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage

N = 32
LIGHT = np.array([-0.55, -0.75, 0.62])
LIGHT = LIGHT / np.linalg.norm(LIGHT)


# ------------------------------------------------------------------ 색

def _hue_toward(h, target, amt):
    d = (target - h + 0.5) % 1.0 - 0.5
    return (h + max(-amt, min(amt, d))) % 1.0


def ramp(rgb, kind="metal"):
    """다섯 톤 [테두리, 그림자, 바탕, 밝음, 반짝] — 그림자는 푸른 · 보라 쪽, 밝은 곳은 노란 쪽"""
    r, g, b = [c / 255.0 for c in rgb]
    h, l, s = colorsys.rgb_to_hls(r, g, b)
    out = []
    spec = {
        "metal": [(0.22, 0.06, 1.05), (0.58, 0.03, 1.0), (1.0, 0.0, 1.0), (1.32, -0.02, 0.9), (1.75, -0.04, 0.55)],
        "cloth": [(0.25, 0.05, 1.05), (0.68, 0.025, 1.02), (1.0, 0.0, 1.0), (1.2, -0.015, 0.95), (1.38, -0.025, 0.85)],
        "glow": [(0.35, 0.03, 1.0), (0.75, 0.0, 1.0), (1.0, 0.0, 1.0), (1.25, 0.0, 0.85), (1.6, 0.0, 0.5)],
    }[kind]
    for lm, hs, sm in spec:
        if hs > 0:
            hh = _hue_toward(h, 0.68, hs)
        elif hs < 0:
            hh = _hue_toward(h, 0.14, -hs)
        else:
            hh = h
        if lm <= 1:
            ll = l * lm
        else:
            ll = l + (1 - l) * min(1.0, (lm - 1) * 0.9)
        ss = max(0.0, min(1.0, s * sm))
        rr, gg, bb = colorsys.hls_to_rgb(hh, max(0.0, min(1.0, ll)), ss)
        out.append((int(round(rr * 255)), int(round(gg * 255)), int(round(bb * 255))))
    return out


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


# ------------------------------------------------------------------도형 (불 마스크)

def blank():
    return np.zeros((N, N), dtype=bool)


def rect(x0, y0, x1, y1):
    m = blank()
    m[max(0, y0):min(N, y1 + 1), max(0, x0):min(N, x1 + 1)] = True
    return m


def ellipse(cx, cy, rx, ry):
    yy, xx = np.mgrid[0:N, 0:N]
    return ((xx + 0.5 - cx) / rx) ** 2 + ((yy + 0.5 - cy) / ry) ** 2 <= 1.0


def poly(points):
    im = Image.new("L", (N, N), 0)
    ImageDraw.Draw(im).polygon([(x, y) for x, y in points], fill=255, outline=255)
    return np.array(im) > 0


def line(points, width=1):
    im = Image.new("L", (N, N), 0)
    ImageDraw.Draw(im).line([(x, y) for x, y in points], fill=255, width=width)
    return np.array(im) > 0


def mirror(m, axis=16.0):
    """가운데 (x = axis) 를 두고 좌우를 뒤집은 것"""
    out = blank()
    for y in range(N):
        for x in range(N):
            if m[y, x]:
                mx = int(round(2 * axis - 1 - x))
                if 0 <= mx < N:
                    out[y, mx] = True
    return out


def sym(m, axis=16.0):
    return m | mirror(m, axis)


# ------------------------------------------------------------------ 그림판

class Icon:
    def __init__(self):
        self.mat = np.full((N, N), -1, dtype=int)
        self.part = np.full((N, N), -1, dtype=int)
        self.parts = []
        self.mats = []
        self.emit = {}
        self.extra = []  # 그린 뒤 얹을 것 (보석 · 반짝이)

    def material(self, rgb, kind="metal"):
        self.mats.append({"ramp": ramp(rgb, kind), "kind": kind, "rgb": rgb})
        return len(self.mats) - 1

    def add(self, mask, mat, prof="bevel", outline=True, **kw):
        if mask is None or not mask.any():
            return -1
        pid = len(self.parts)
        self.parts.append({"mat": mat, "prof": prof, "outline": outline, "kw": kw})
        self.mat[mask] = mat
        self.part[mask] = pid
        for k in list(self.emit.keys()):
            if mask[k[1], k[0]]:
                del self.emit[k]
        return pid

    def cut(self, mask):
        self.mat[mask] = -1
        self.part[mask] = -1
        for k in list(self.emit.keys()):
            if mask[k[1], k[0]]:
                del self.emit[k]

    def glow(self, mask, rgb):
        """빛나는 칸 (빛 계산 없이 그 색 — 바탕 위에)"""
        ys, xs = np.nonzero(mask)
        for x, y in zip(xs, ys):
            if self.mat[y, x] >= 0:
                self.emit[(int(x), int(y))] = rgb

    def glow_any(self, mask, rgb, mat):
        """빛나는 칸 (바탕이 없는 곳이면 그 재료로 칸을 만듦)"""
        ys, xs = np.nonzero(mask)
        for x, y in zip(xs, ys):
            if self.mat[y, x] < 0:
                self.mat[y, x] = mat
                self.part[y, x] = self.add_point_part(mat)
            self.emit[(int(x), int(y))] = rgb

    def add_point_part(self, mat):
        pid = len(self.parts)
        self.parts.append({"mat": mat, "prof": "flat", "outline": False, "kw": {}})
        return pid

    # ---------------------------------------------------------- 그리기

    def _height(self, pid, region):
        p = self.parts[pid]
        kw = p["kw"]
        prof = p["prof"]
        yy, xx = np.mgrid[0:N, 0:N]
        xx = xx + 0.5
        yy = yy + 0.5
        d = ndimage.distance_transform_edt(region)
        bev = kw.get("bevel", 2.2)
        hb = np.minimum(d, bev) / bev
        if prof == "dome":
            cx, cy, rx, ry = kw["c"]
            q = 1 - ((xx - cx) / rx) ** 2 - ((yy - cy) / ry) ** 2
            h = np.sqrt(np.clip(q, 0, 1)) * 1.6 + hb * 0.5
        elif prof == "cylv":
            cx, r = kw["c"]
            h = np.sqrt(np.clip(1 - ((xx - cx) / r) ** 2, 0, 1)) * 1.4 + hb * 0.5
        elif prof == "cylh":
            cy, r = kw["c"]
            h = np.sqrt(np.clip(1 - ((yy - cy) / r) ** 2, 0, 1)) * 1.2 + hb * 0.5
        elif prof == "flat":
            h = hb * 0.25
        elif prof == "cloth":
            h = hb * 0.7
            folds = kw.get("folds")
            if folds:
                for fx in folds:
                    h = h + 0.35 * np.cos(np.clip((xx - fx) / 1.8, -math.pi, math.pi)) * (np.abs(xx - fx) < 1.8 * math.pi)
        else:
            h = hb
        h = np.where(region, h, 0.0)
        return h

    def render(self):
        img = np.zeros((N, N, 4), dtype=np.uint8)
        tone = np.full((N, N), -1, dtype=int)
        for pid, p in enumerate(self.parts):
            region = self.part == pid
            if not region.any():
                continue
            h = self._height(pid, region)
            gy, gx = np.gradient(h)
            kind = self.mats[p["mat"]]["kind"]
            nz = {"metal": 0.75, "cloth": 1.25, "glow": 2.0}[kind] * p["kw"].get("soft", 1.0)
            nx, ny = -gx, -gy
            norm = np.sqrt(nx * nx + ny * ny + nz * nz)
            inten = (nx * LIGHT[0] + ny * LIGHT[1] + nz * LIGHT[2]) / norm
            ys = np.nonzero(region)[0]
            y0, y1 = ys.min(), ys.max()
            yy = np.mgrid[0:N, 0:N][0]
            inten = inten - 0.14 * (yy - y0) / max(1, (y1 - y0)) + p["kw"].get("lift", 0.0)
            if kind == "metal":
                t = np.select([inten > 0.86, inten > 0.66, inten > 0.42, inten > 0.16], [4, 3, 2, 1], 1)
            elif kind == "cloth":
                t = np.select([inten > 0.8, inten > 0.5, inten > 0.22], [3, 2, 1], 1)
            else:
                t = np.select([inten > 0.75, inten > 0.45], [3, 2], 1)
            tone[region] = t[region]
        # 테두리 (바깥 — 빛 쪽은 조금 밝게) · 겹친 판 사이 선 (위에 있는 판 쪽)
        op = self.mat >= 0
        for y in range(N):
            for x in range(N):
                if not op[y, x]:
                    continue
                m = self.mats[self.mat[y, x]]
                rp = m["ramp"]
                col = rp[tone[y, x]] if tone[y, x] >= 0 else rp[2]
                out_up = y == 0 or not op[y - 1, x]
                out_left = x == 0 or not op[y, x - 1]
                out_down = y == N - 1 or not op[y + 1, x]
                out_right = x == N - 1 or not op[y, x + 1]
                pid = self.part[y, x]
                if out_down or out_right:
                    col = rp[0]
                elif out_up or out_left:
                    col = mix(rp[0], rp[1], 0.45)
                elif self.parts[pid]["outline"]:
                    # 아래 · 오른쪽 (또는 위 · 왼쪽) 이웃이 먼저 그린 다른 판이면 선
                    for dx, dy, dark in ((0, 1, True), (1, 0, True), (0, -1, False), (-1, 0, False)):
                        q = self.part[y + dy, x + dx]
                        if q != pid and q >= 0 and q < pid:
                            col = rp[0] if dark else mix(rp[0], rp[1], 0.6)
                            break
                img[y, x, :3] = col
                img[y, x, 3] = 255
        for (x, y), rgb in self.emit.items():
            img[y, x, :3] = rgb
            img[y, x, 3] = 255
        for fn in self.extra:
            fn(img)
        return Image.fromarray(img, "RGBA")


# ------------------------------------------------------------------ 보석 · 반짝이

def gem(icon, cx, cy, rgb, size=3):
    """보석 (컨셉 색): 3×3 (가운데 + 빛 · 그림자) 또는 2×2 — 테두리는 어두운 같은 색"""
    rp = ramp(rgb, "glow")
    cx, cy = int(cx), int(cy)

    def draw(img):
        if size >= 3:
            pts = {(-1, -1): rp[1], (0, -1): rp[3], (1, -1): rp[2], (-1, 0): rp[3], (0, 0): rp[2], (1, 0): rp[1], (-1, 1): rp[2],
                   (0, 1): rp[1], (1, 1): rp[0]}
            pts[(-1, -1)] = rp[4]
        else:
            pts = {(0, 0): rp[4], (1, 0): rp[2], (0, 1): rp[2], (1, 1): rp[1]}
        for (dx, dy), c in pts.items():
            x, y = cx + dx, cy + dy
            if 0 <= x < N and 0 <= y < N and img[y, x, 3] > 0:
                img[y, x, :3] = c
    icon.extra.append(draw)


def sparkle(icon, x, y, rgb=(255, 255, 240)):
    x, y = int(x), int(y)

    def draw(img):
        if 0 <= x < N and 0 <= y < N and img[y, x, 3] > 0:
            img[y, x, :3] = rgb
    icon.extra.append(draw)
