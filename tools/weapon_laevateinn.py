#!/usr/bin/env python3
"""레바테인 무기 — 새 디자인 (2026-12-12 사용자 "칠하지만 말고 새로 디자인 하라는 뜻인데").

그 전의 것 (tools/weapon_ember_style.py — 그 종류의 초월 디자인 모양에 재질만 새로 칠함) 을 갈음한다: 열한 종류 모두 **모양부터 새로** 그린다.
사용자가 준 사진에서는 분위기만 (검고 가는 날 · 붉게 달아오른 빛) — 모양 · 무늬는 이 게임의 이야기에서 가져온 것이다:

  레바테인 = 로키가 죽음의 문 앞에서 벼린 "상처 입히는 가지". 신마라가 아홉 자물쇠를 채운 궤에 가둬 두었다 (피욀스빈의 노래).
  → **봉인이 풀린 검**: 끊어진 자물쇠 고리 (코등이 — 열린 고리, 끊긴 두 끝이 송곳니처럼 벌어짐) · 열쇠 구멍 (자루 끝) · 고리 안의 불씨 심장 ·
    날을 따라 흐르는 불씨 결 (심장에서 끝으로) · 검은 등 + 붉게 달아오른 날 (외날) · 등에 돋은 가시 (가지의 마디).

만드는 법
- 모양 = 디자인 좌표 (손 = 원점 · 날 끝 +y · 베는 날 -z · 두께 x — tools/weapon_models.py 의 weapon 뼈 좌표, x 만 뒤집힌 것) 의 상자들.
  비스듬한 윤곽은 계단 대신 **돌린 상자** (한 축 · 아무 각 — 1.21.11 부터 22.5° 단위 제한이 없음, CI 48953346042 로 26.3 에서 확인) 로:
  볼록 다각형은 변마다 안쪽에 붙인 띠 (Design.fill — 좁아지는 끝은 띠 폭을 절반씩), 고리 · 결은 이어 붙인 띠 (ring · stroke).
  같은 면에 겹치는 상자는 두께를 조금씩 달리해 깜빡임 (z-fighting) 을 막는다.
- 재질 = 자리 (디자인 좌표) 의 함수 — 상자 · 면이 달라도 무늬가 이어진다. 날은 등 → 날 방향의 띠 (검은 쇠 → 검붉음 → 붉음 → 벼린 날), 결 · 심장은 흐르듯 맥동
  (FRAMES 프레임 · .png.mcmeta interpolate). 면마다 텍스처 자리를 따로 잡는다 (디자인 한 칸 = D 칸).
- 손 자세 (display) · 크기 = 그 종류의 초월 디자인과 같은 뼈대 · 1인칭 자세로 tools/weapon_models.py 의 convert 가 계산 (상자 묶음의 범위만 넘김) —
  손잡이 자리 · 빛 알갱이 자리가 예전 그대로.
- 아이콘 (32×32) = 만든 모델의 옆모습 (끝이 왼쪽 위 — 다른 무기 아이콘과 같은 방법) 을 광선으로 찍어 줄임.

  python3 tools/weapon_laevateinn.py --preview out.png [종류 …]     # 옆 · 비스듬히 · 아이콘 (확인용)
  python3 tools/weapon_concept_art.py                              # 게임 파일로 (STYLES["laevateinn"] = "design")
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
import weapon_ember_style as es  # noqa: E402 — 무늬 (세포 · 얼룩)
import weapon_models  # noqa: E402 — 손 자세

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ART = os.path.join(ROOT, "tools", "weapon_art")

D = 2.4  # 디자인 한 칸에 텍스처 칸 수
FRAMES = 12
FRAMETIME = 4
ATLAS_SIZES = [(64, 64), (128, 64), (128, 128), (256, 128), (256, 256), (512, 256), (512, 512)]
FACES = ("north", "south", "west", "east", "up", "down")
ICON = 32
EDGE = (10, 8, 11, 255)  # 아이콘 테두리

# ------------------------------------------------------------ (y, z) 평면 도우미 — 좌표 (a, b) = (y, z), 반시계 다각형의 안쪽 = 변의 왼쪽


def _v(p):
    return np.array([float(p[0]), float(p[1])])


def _left(u):
    return np.array([-u[1], u[0]])


def poly_area(poly):
    s = 0.0
    for i in range(len(poly)):
        a, b = poly[i], poly[(i + 1) % len(poly)]
        s += a[0] * b[1] - b[0] * a[1]
    return s / 2


def ccw(poly):
    pts = [_v(p) for p in poly]
    return pts if poly_area(pts) > 0 else pts[::-1]


def clip_half(poly, p, n):
    """다각형에서 (x - p)·n >= 0 인 쪽만"""
    out = []
    m = len(poly)
    for i in range(m):
        a, b = poly[i], poly[(i + 1) % m]
        da, db = float((a - p) @ n), float((b - p) @ n)
        if da >= 0:
            out.append(a)
        if (da >= 0) != (db >= 0):
            out.append(a + (b - a) * (da / (da - db)))
    return out


def inset(poly, d):
    out = list(poly)
    m = len(poly)
    for i in range(m):
        a, b = poly[i], poly[(i + 1) % m]
        u = b - a
        ln = np.linalg.norm(u)
        if ln < 1e-9:
            continue
        n = _left(u / ln)
        out = clip_half(out, a + n * d, n)
        if len(out) < 3:
            return []
    return out if poly_area(out) > 1e-6 else []


def min_width(poly):
    best = 1e9
    m = len(poly)
    for i in range(m):
        a, b = poly[i], poly[(i + 1) % m]
        u = b - a
        ln = np.linalg.norm(u)
        if ln < 1e-9:
            continue
        n = _left(u / ln)
        best = min(best, max(float((p - a) @ n) for p in poly))
    return best


def chord(poly, i, depth):
    """변 i 에서 안쪽으로 depth 만큼 들어간 선이 다각형 안에 있는 구간 (변을 따라 잰 s0, s1) — 없으면 None"""
    m = len(poly)
    a, b = poly[i], poly[(i + 1) % m]
    u = b - a
    ln = float(np.linalg.norm(u))
    if ln < 1e-9:
        return None
    u = u / ln
    base = a + _left(u) * depth
    lo, hi = 0.0, ln
    for j in range(m):
        if j == i:
            continue
        p, q = poly[j], poly[(j + 1) % m]
        e = q - p
        le = np.linalg.norm(e)
        if le < 1e-9:
            continue
        n = _left(e / le)
        c0 = float((base - p) @ n)
        c1 = float(u @ n)
        if abs(c1) < 1e-12:
            if c0 < -1e-9:
                return None
            continue
        s = -c0 / c1
        if c1 > 0:
            lo = max(lo, s)
        else:
            hi = min(hi, s)
    return (lo, hi) if hi - lo > 1e-6 else None


# ------------------------------------------------------------ 모양


class Part:
    __slots__ = ("lo", "hi", "rot", "mat", "emit", "name", "attrs")

    def __init__(self, lo, hi, rot, mat, emit, name, attrs):
        self.lo = np.array(lo, float)
        self.hi = np.array(hi, float)
        self.rot = rot  # (축, 각 (도), 중심) — 없으면 None
        self.mat = mat
        self.emit = emit
        self.name = name
        self.attrs = attrs

    def matrix(self):
        return jmv.axis_matrix(self.rot[0], self.rot[1]) if self.rot else np.eye(3)

    def corners(self):
        out = []
        R = self.matrix()
        o = np.array(self.rot[2], float) if self.rot else np.zeros(3)
        for i in range(8):
            p = np.array([self.hi[0] if i & 1 else self.lo[0], self.hi[1] if i & 2 else self.lo[1], self.hi[2] if i & 4 else self.lo[2]])
            out.append(o + R @ (p - o))
        return np.array(out)


class Design:
    """무기 하나의 상자들 (디자인 좌표). mat = 재질 함수 (Ctx → N×4 색), emit = light_emission (0 ~ 15)"""

    def __init__(self, wtype, parent, title):
        self.wtype = wtype
        self.parent = parent  # 뼈대 · 1인칭 자세를 빌리는 디자인 (tools/weapon_art/<parent>.geo.json · designs.json)
        self.title = title
        self.parts = []
        self.fp_scale = None  # 1인칭 크기를 부모와 다르게 (없으면 부모 것)

    def _eps(self):
        # 같은 면에 겹치는 상자가 깜빡이지 않게 — 상자마다 두께를 조금씩 (잇달아 만든 것끼리 늘 다름)
        return (len(self.parts) % 41) * 0.0022

    def box(self, x0, x1, y0, y1, z0, z1, mat, emit=0, rot=None, name=None, flat=False, **attrs):
        lo = [min(x0, x1), min(y0, y1), min(z0, z1)]
        hi = [max(x0, x1), max(y0, y1), max(z0, z1)]
        if flat:  # 얇은 판 (x 로 얇음): 두께를 조금 달리
            e = self._eps()
            lo[0] -= e
            hi[0] += e
        if min(hi[i] - lo[i] for i in range(3)) < 1e-6:
            return None
        p = Part(lo, hi, rot, mat, emit, name, attrs)
        self.parts.append(p)
        return p

    def rod(self, y0, y1, tx, tz, mat, emit=0, cz=0.0, cx=0.0, name=None, **attrs):
        return self.box(cx - tx / 2, cx + tx / 2, y0, y1, cz - tz / 2, cz + tz / 2, mat, emit, name=name, **attrs)

    def beam(self, a, b, width, t, mat, emit=0, offset=0.0, x=0.0, ext=(0.0, 0.0), name=None, **attrs):
        """(y, z) 평면의 띠: a → b 를 따라 길게, 폭 width (가운데 선을 왼쪽으로 offset 만큼 옮김), 두께 t (x). x 축으로 돌린 상자"""
        a, b = _v(a), _v(b)
        d = b - a
        ln = float(np.linalg.norm(d))
        if ln < 1e-6:
            return None
        u = d / ln
        c = (a + b) / 2 + _left(u) * offset + u * (ext[1] - ext[0]) / 2
        half = ln / 2 + (ext[0] + ext[1]) / 2
        ang = math.degrees(math.atan2(u[1], u[0]))
        rot = None if abs(ang) < 1e-4 else ("x", round(ang, 4), (x, float(c[0]), float(c[1])))
        return self.box(x - t / 2, x + t / 2, c[0] - half, c[0] + half, c[1] - width / 2, c[1] + width / 2, mat, emit, rot=rot, name=name, flat=True, **attrs)

    def stroke(self, pts, width, t, mat, emit=0, x=0.0, name=None, **attrs):
        """이어진 띠 (가운데 선 pts) — 꺾이는 곳은 조금씩 겹침"""
        pts = [_v(p) for p in pts]
        for i in range(len(pts) - 1):
            e0 = width * 0.35 if i > 0 else 0.0
            e1 = width * 0.35 if i < len(pts) - 2 else 0.0
            self.beam(pts[i], pts[i + 1], width, t, mat, emit, x=x, ext=(e0, e1), name=name, **attrs)

    def ring(self, c, r, width, t, mat, emit=0, a0=0.0, a1=360.0, n=12, x=0.0, name=None, **attrs):
        """(y, z) 평면의 고리 조각: 가운데 c, 가운데 선 반지름 r, 각 a0 ~ a1 (도 — +y 에서 +z 쪽으로), n 조각"""
        c = _v(c)
        pts = []
        for i in range(n + 1):
            al = math.radians(a0 + (a1 - a0) * i / n)
            pts.append(c + r * np.array([math.cos(al), math.sin(al)]))
        full = abs((a1 - a0) - 360.0) < 1e-6
        for i in range(n):
            e = width * 0.5 * math.tan(math.radians(abs(a1 - a0) / n) / 2)
            e0 = e if (i > 0 or full) else 0.0
            e1 = e if (i < n - 1 or full) else 0.0
            self.beam(pts[i], pts[i + 1], width, t, mat, emit, x=x, ext=(e0, e1), name=name, **attrs)

    def fill(self, poly, t, mat, emit=0, band=None, x=0.0, min_band=0.3, tips=True, name=None, **attrs):
        """볼록 다각형 (y, z) 을 두께 t 의 판으로: 변마다 안쪽에 붙인 띠 — 폭 band 가 들어가는 구간만, 좁아지는 끝은 폭을 절반씩 줄여 가며.
        (띠는 다각형 밖으로 나가지 않는다 — 가장 뾰족한 끝만 min_band 폭의 가는 띠로 마무리)"""
        poly = ccw(poly)
        m = len(poly)
        w = min_width(poly)
        band = min(w, band if band else w * 0.56)
        prev = [None] * m
        b = band
        while b >= min_band - 1e-9:
            for i in range(m):
                iv = chord(poly, i, b)
                if iv is None:
                    continue
                pieces = [iv] if prev[i] is None else [(iv[0], prev[i][0]), (prev[i][1], iv[1])]
                a0 = poly[i]
                u = poly[(i + 1) % m] - a0
                u = u / np.linalg.norm(u)
                for s0, s1 in pieces:
                    if s1 - s0 < 0.12:
                        continue
                    self.beam(a0 + u * s0, a0 + u * s1, b, t, mat, emit, offset=b / 2, x=x, name=name, **attrs)
                prev[i] = iv if prev[i] is None else (min(iv[0], prev[i][0]), max(iv[1], prev[i][1]))
            b *= 0.5
        inner = inset(poly, band * 0.8)
        if inner and min_width(inner) >= 0.2 * band and poly_area(inner) > 0.05:
            self.fill(inner, t, mat, emit, band, x, min_band, False, name, **attrs)
        if tips:
            last = b * 2  # 마지막으로 쓴 띠 폭
            for i in range(m):
                p0, p1, p2 = poly[i - 1], poly[i], poly[(i + 1) % m]
                u1 = (p0 - p1) / np.linalg.norm(p0 - p1)
                u2 = (p2 - p1) / np.linalg.norm(p2 - p1)
                beta = math.acos(max(-1.0, min(1.0, float(u1 @ u2))))
                if beta > math.radians(50):
                    continue
                bis = (u1 + u2) / np.linalg.norm(u1 + u2)
                reach = last / (2 * math.tan(beta / 2))  # 폭이 last 인 곳까지
                self.beam(p1 + bis * min(reach, float(np.linalg.norm(p0 - p1)), float(np.linalg.norm(p2 - p1))), p1, min(last, min_band), t, mat, emit, x=x, name=name, **attrs)

    def bounds(self):
        """상자 묶음의 범위 — 돌린 꼭짓점과 돌리기 전 상자 (from · to) 모두 (게임은 돌리기 전 좌표가 -16 ~ 32 를 넘으면 모델을 읽지 않음)"""
        pts = np.concatenate([p.corners() for p in self.parts] + [np.array([p.lo, p.hi]) for p in self.parts])
        return pts.min(0), pts.max(0)


# ------------------------------------------------------------ 재질 (자리의 함수)

SEED = 20261212


class Ctx:
    """면 하나의 칸들: P = 디자인 좌표 (돌린 뒤), Q = 상자 안 자리 0 ~ 1 (돌리기 전), ii · jj = 칸 번호 (가로 · 세로), tw · th = 칸 수"""

    def __init__(self, part, face, P, Q, ii, jj, tw, th, frame, design):
        self.part = part
        self.face = face
        self.P = P
        self.Q = Q
        self.ii = ii
        self.jj = jj
        self.tw = tw
        self.th = th
        self.frame = frame
        self.design = design
        self.n = len(P)

    def pulse(self, lam=26.0, shift=0.0):
        """날 끝 쪽으로 흐르는 맥동 0 ~ 1 (lam = 물결 길이)"""
        return 0.5 + 0.5 * np.sin(2 * math.pi * (self.frame / FRAMES - self.P[:, 1] / lam + shift))

    def grain(self, size=0.6, salt=0):
        return es.grain(self.P, size, SEED + salt)

    def rim(self):
        """면 가장자리 칸: (밝은 쪽 — 위 · 왼쪽, 어두운 쪽 — 아래 · 오른쪽). 넉 칸보다 좁은 쪽은 치지 않음"""
        hi = ((self.jj == 0) & (self.th >= 4)) | ((self.ii == 0) & (self.tw >= 4))
        lo = ((self.jj == self.th - 1) & (self.th >= 4)) | ((self.ii == self.tw - 1) & (self.tw >= 4))
        return hi, lo


def _rgba(rgb, alpha=255.0):
    out = np.empty((len(rgb), 4))
    out[:, :3] = rgb
    out[:, 3] = alpha
    return out


def _lerp(a, b, k):
    return a + (b - a) * k[:, None]


def _steps(x, xs, cols):
    """구간마다 한 색 (픽셀 그림처럼 띠로): x < xs[0] → cols[0], xs[0] ≤ x < xs[1] → cols[1] …"""
    idx = np.searchsorted(np.asarray(xs, float), x, side="right")
    return np.asarray(cols, float)[idx]


BLACK = np.array([17.0, 15.0, 21.0])
BLACK_HI = np.array([52.0, 47.0, 62.0])
BLACK_LO = np.array([8.0, 7.0, 10.0])
IRON = np.array([44.0, 38.0, 46.0])
IRON_HI = np.array([98.0, 84.0, 92.0])
CRIM = [np.array(c, float) for c in ((58, 6, 14), (112, 9, 20), (170, 16, 26), (212, 28, 34), (242, 58, 48))]
EDGE_HOT = np.array([255.0, 156.0, 118.0])
HEAT = (np.array([0.0, 0.3, 0.55, 0.8, 1.0]), np.array([[120.0, 10, 10], [206, 26, 16], [255, 74, 24], [255, 150, 56], [255, 226, 160]]))


def heat(h):
    h = np.clip(h, 0, 1)
    return np.stack([np.interp(h, HEAT[0], HEAT[1][:, i]) for i in range(3)], axis=-1)


def m_black(ctx):
    """검은 쇠: 고운 얼룩 + 깎인 모서리 (위 · 왼쪽 밝게)"""
    g = ctx.grain(0.5)
    rgb = BLACK * (0.82 + 0.36 * g[:, None])
    hi, lo = ctx.rim()
    rgb = np.where(hi[:, None], rgb * 0.45 + BLACK_HI * 0.55, rgb)
    rgb = np.where(lo[:, None], rgb * 0.55 + BLACK_LO * 0.45, rgb)
    return _rgba(rgb)


def m_iron(ctx):
    """테 · 못: 검붉은 빛이 도는 어두운 쇠"""
    g = ctx.grain(0.5, 3)
    rgb = IRON * (0.84 + 0.32 * g[:, None])
    hi, lo = ctx.rim()
    rgb = np.where(hi[:, None], rgb * 0.4 + IRON_HI * 0.6, rgb)
    rgb = np.where(lo[:, None], rgb * 0.6, rgb)
    return _rgba(rgb)


def m_grip(ctx):
    """손잡이: 그을린 가죽을 비스듬히 감음 + 붉은 끈"""
    P = ctx.P
    wrap = ((P[:, 1] * 1.5 + P[:, 0] * 0.9 + P[:, 2] * 0.9) % 2.0)
    g = ctx.grain(0.5, 5)
    base = np.where((wrap < 0.6)[:, None], np.array([62.0, 42.0, 40.0]), np.array([34.0, 24.0, 26.0])) * (0.86 + 0.28 * g[:, None])
    cord = (wrap > 1.5) & (wrap < 1.85)
    rgb = np.where(cord[:, None], np.array([150.0, 18.0, 24.0]), base)
    return _rgba(rgb)


def m_cord(ctx):
    """붉은 끈 고리"""
    g = ctx.grain(0.5, 7)
    rgb = np.array([138.0, 16.0, 22.0]) * (0.8 + 0.4 * g[:, None])
    hi, lo = ctx.rim()
    rgb = np.where(hi[:, None], rgb * 0.5 + np.array([226.0, 60.0, 50.0]) * 0.5, rgb)
    rgb = np.where(lo[:, None], rgb * 0.6, rgb)
    return _rgba(rgb)


def m_ember(ctx):
    """불씨 (결 · 심장): 흐르듯 밝아졌다 어두워짐 — 가운데가 가장 뜨거움"""
    p = ctx.pulse(ctx.part.attrs.get("lam", 22.0), ctx.part.attrs.get("shift", 0.0))
    g = ctx.grain(0.42, 11)
    base = ctx.part.attrs.get("heat", 0.62)
    return _rgba(heat(base + 0.3 * (p - 0.5) + 0.1 * (g - 0.5)))


def m_core(ctx):
    """심장 한가운데: 노란 흰빛"""
    p = ctx.pulse(ctx.part.attrs.get("lam", 22.0), 0.15)
    return _rgba(heat(0.86 + 0.14 * p))


class BladeField:
    """곧은 날: 등 (z 큰 쪽) 과 날 (z 작은 쪽) 의 윤곽 z(y) — t = 0 등 ~ 1 벼린 날, s = 0 뿌리 ~ 1 끝"""

    def __init__(self, spine, edge):
        self.sy = np.array([p[0] for p in spine], float)
        self.sz = np.array([p[1] for p in spine], float)
        self.ey = np.array([p[0] for p in edge], float)
        self.ez = np.array([p[1] for p in edge], float)
        self.y0 = min(self.sy[0], self.ey[0])
        self.y1 = max(self.sy[-1], self.ey[-1])

    def ts(self, P):
        y = P[:, 1]
        zs = np.interp(y, self.sy, self.sz)
        ze = np.interp(y, self.ey, self.ez)
        t = (zs - P[:, 2]) / np.maximum(zs - ze, 1e-6)
        return np.clip(t, 0, 1), np.clip((y - self.y0) / (self.y1 - self.y0), 0, 1), np.maximum(zs - ze, 1e-6)


def m_blade(field, split=0.36):
    """날: 등 쪽 split 까지 검은 쇠, 그 너머는 검붉음 → 붉음 → 벼린 날 (띠로). 결 (split 근처) 옆은 달아오름, 맥동이 끝으로 흐름"""

    def fn(ctx):
        t, s, w = field.ts(ctx.P)
        g = ctx.grain(0.45, 13)
        p = ctx.pulse(24.0)
        # 검은 등: 등 모서리 한 칸은 밝게 (깎인 면)
        px = 1.0 / np.maximum(w * D, 1.0)  # 한 칸이 t 로 얼마인지
        black = BLACK * (0.84 + 0.32 * g[:, None])
        black = np.where((t < 1.2 * px)[:, None], black * 0.45 + BLACK_HI * 0.55, black)
        # 붉은 날: k = split 에서 0, 벼린 날에서 1
        k = np.clip((t - split) / (1 - split), 0, 1)
        k2 = k + 0.05 * (g - 0.5) + 0.06 * (p - 0.5) * (0.4 + 0.6 * s)
        red = _steps(k2, [0.16, 0.4, 0.66, 0.86], CRIM)
        red = red * (0.9 + 0.16 * s[:, None])  # 끝으로 갈수록 조금 밝게
        # 벼린 날 (맨 끝 한 칸): 뜨거운 빛
        hone = t > 1 - 1.15 * px
        red = np.where(hone[:, None], EDGE_HOT * (0.86 + 0.14 * p[:, None]), red)
        rgb = np.where((t < split)[:, None], black, red)
        # 결 옆 (split 바로 앞뒤): 검은 쪽은 검붉게 달아오르고, 붉은 쪽 첫 칸은 어두운 홈
        near = np.abs(t - split) / np.maximum(px, 1e-6)
        warm = (t < split) & (near < 1.6)
        rgb = np.where(warm[:, None], rgb * 0.55 + np.array([110.0, 10.0, 12.0]) * 0.45 * (0.7 + 0.3 * p[:, None]), rgb)
        return _rgba(rgb)

    return fn


# ------------------------------------------------------------ 모델 · 텍스처


def pack(rects):
    order = sorted(range(len(rects)), key=lambda i: (-rects[i][1], -rects[i][0], i))
    for W, H in ATLAS_SIZES:
        pos = [None] * len(rects)
        x = y = row = 0
        ok = True
        for i in order:
            w, h = rects[i]
            if w + 1 > W:
                ok = False
                break
            if x + w + 1 > W:
                x = 0
                y += row + 1
                row = 0
            if y + h + 1 > H:
                ok = False
                break
            pos[i] = (x, y)
            x += w + 1
            row = max(row, h)
        if ok:
            return W, H, pos
    raise SystemExit("텍스처 판에 들어가지 않음 (면 %d개)" % len(rects))


def face_dims(p, face):
    dx, dy, dz = (p.hi - p.lo)
    return {"north": (dx, dy), "south": (dx, dy), "west": (dz, dy), "east": (dz, dy), "up": (dx, dz), "down": (dx, dz)}[face]


def face_points(p, face, a, b):
    """면 위의 점 (상자 좌표 — 돌리기 전): a = 텍스처 가로 0 ~ 1, b = 세로 0 ~ 1 (자바 FaceBakery 방향 — java_model_view.face_ab 의 거꾸로)"""
    (x0, y0, z0), (x1, y1, z1) = p.lo, p.hi
    dx, dy, dz = x1 - x0, y1 - y0, z1 - z0
    one = np.ones_like(a)
    if face == "north":
        q = (x1 - a * dx, y1 - b * dy, z0 * one)
    elif face == "south":
        q = (x0 + a * dx, y1 - b * dy, z1 * one)
    elif face == "west":
        q = (x0 * one, y1 - b * dy, z0 + a * dz)
    elif face == "east":
        q = (x1 * one, y1 - b * dy, z1 - a * dz)
    elif face == "up":
        q = (x0 + a * dx, y1 * one, z0 + b * dz)
    else:
        q = (x0 + a * dx, y0 * one, z1 - b * dz)
    return np.stack([np.ravel(v) for v in q], axis=1)


def hand_display(design, lo, hi):
    """그 종류의 초월 디자인 (design.parent) 과 같은 뼈대 · 1인칭 자세로 손 자세를 계산 (weapon_models.convert — 상자 묶음의 범위만 넘김).
    → (k, C0, display): 모델 좌표 = k · 디자인 좌표 + C0"""
    meta = json.load(open(os.path.join(ART, "designs.json"), encoding="utf-8"))["designs"][design.parent]
    if design.fp_scale:
        meta = dict(meta)
        meta["fp"] = dict(meta["fp"], scale=[design.fp_scale] * 3)
    geo = json.load(open(os.path.join(ART, design.parent + ".geo.json"), encoding="utf-8"))
    g = geo["minecraft:geometry"][0]
    wb = next(b for b in g["bones"] if b["name"].lower() == "weapon")
    P = wb.get("pivot") or [0, 0, 0]
    # 디자인 좌표 L → 베드락 좌표: x = P.x - L.x, y = L.y + P.y, z = L.z + P.z
    origin = [P[0] - hi[0], lo[1] + P[1], lo[2] + P[2]]
    size = [hi[0] - lo[0], hi[1] - lo[1], hi[2] - lo[2]]
    face = {"uv": [0, 0], "uv_size": [1, 1]}
    wb["cubes"] = [{"origin": [round(float(v), 5) for v in origin], "size": [round(float(v), 5) for v in size],
                    "uv": {k: dict(face) for k in ("north", "east", "south", "west", "up", "down")}}]
    wb.pop("locators", None)
    for b in g["bones"]:
        if b is not wb:
            b.pop("cubes", None)
    g["description"]["texture_width"] = 16
    g["description"]["texture_height"] = 16
    name = design.parent.split("_")[0] + "_laevateinn_lv0"  # 이름 앞부분이 세워 들기 · 날 방향을 정함 (weapon_models.UPRIGHT)
    tmp = tempfile.mkdtemp(prefix="wlae")
    keep = weapon_models.ART
    try:
        with open(os.path.join(tmp, name + ".geo.json"), "w", encoding="utf-8") as f:
            json.dump(geo, f)
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        img.putpixel((0, 0), (20, 20, 24, 255))
        img.save(os.path.join(tmp, name + ".png"))
        weapon_models.ART = tmp
        weapon_models.convert(name, meta, tmp, tmp)
        out = json.load(open(os.path.join(tmp, name + ".json"), encoding="utf-8"))
    finally:
        weapon_models.ART = keep
        shutil.rmtree(tmp, ignore_errors=True)
    e = out["elements"][0]
    f, t = np.array(e["from"], float), np.array(e["to"], float)
    span = np.array(hi, float) - np.array(lo, float)
    i = int(np.argmax(span))
    k = float((t[i] - f[i]) / span[i])
    C0 = f - k * np.array(lo, float)
    assert np.allclose(k * np.array(hi, float) + C0, t, atol=2e-3), (k, C0, f, t)
    return k, C0, out["display"]


def build(design):
    """Design → (모델 JSON, 프레임 띠 그림 (팔레트), mcmeta, 통계)"""
    parts = design.parts
    lo, hi = design.bounds()
    k, C0, display = hand_display(design, lo, hi)
    rects, owners = [], []
    for pi, p in enumerate(parts):
        for face in FACES:
            du, dv = face_dims(p, face)
            rects.append((max(1, min(160, int(round(du * D)))), max(1, min(160, int(round(dv * D))))))
            owners.append((pi, face))
    W, H, pos = pack(rects)
    strip = np.zeros((FRAMES, H, W, 4), dtype=np.float64)
    used = np.zeros((H, W), dtype=bool)
    faces = [dict() for _ in parts]
    for (pi, face), (tw, th), (px, py) in zip(owners, rects, pos):
        p = parts[pi]
        jj, ii = np.meshgrid(np.arange(th), np.arange(tw), indexing="ij")
        a = (ii + 0.5) / tw
        b = (jj + 0.5) / th
        Qb = face_points(p, face, a, b)
        size = np.maximum(p.hi - p.lo, 1e-9)
        Q = (Qb - p.lo) / size
        if p.rot:
            o = np.array(p.rot[2], float)
            P = (Qb - o) @ p.matrix().T + o
        else:
            P = Qb
        for f in range(FRAMES):
            ctx = Ctx(p, face, P, Q, np.ravel(ii), np.ravel(jj), tw, th, f, design)
            strip[f, py:py + th, px:px + tw, :] = np.clip(p.mat(ctx), 0, 255).reshape(th, tw, 4)
        used[py:py + th, px:px + tw] = True
        faces[pi][face] = {"uv": [round(px * 16.0 / W, 5), round(py * 16.0 / H, 5), round((px + tw) * 16.0 / W, 5), round((py + th) * 16.0 / H, 5)], "texture": "#0"}
    # 빈 칸: 옆 칸의 색을 번지게 (밉맵 · 가장자리 번짐 대비), 나머지는 검은 바탕
    filled = used.copy()
    for _ in range(2):
        grow = filled.copy()
        for dy, dx in ((0, 1), (1, 0), (0, -1), (-1, 0)):
            src = np.roll(filled, (dy, dx), axis=(0, 1))
            take = src & ~grow
            if take.any():
                strip[:, take] = np.roll(strip, (dy, dx), axis=(1, 2))[:, take]
                grow |= take
        filled = grow
    strip[:, ~filled, :3] = BLACK
    strip[:, ~filled, 3] = 255
    img = Image.fromarray(np.clip(np.rint(strip.reshape(FRAMES * H, W, 4)), 0, 255).astype(np.uint8), "RGBA")
    img = img.quantize(colors=255, method=Image.Quantize.FASTOCTREE, dither=Image.Dither.NONE)
    elements = []
    for pi, p in enumerate(parts):
        el = {}
        if p.name:
            el["name"] = p.name
        el["from"] = [round(float(v), 4) for v in k * p.lo + C0]
        el["to"] = [round(float(v), 4) for v in k * p.hi + C0]
        if p.rot:
            el["rotation"] = {"origin": [round(float(v), 4) for v in k * np.array(p.rot[2], float) + C0], "axis": p.rot[0], "angle": float(p.rot[1]), "rescale": False}
        el["faces"] = {f: faces[pi][f] for f in FACES}
        if p.emit:
            el["light_emission"] = int(p.emit)
        elements.append(el)
    model = {
        "credit": "MMO RPG — 레바테인 %s (tools/weapon_laevateinn.py 가 만듦, 손으로 고치지 않음)" % design.title,
        "texture_size": [W, H],
        "textures": {"0": "rpg:item/model/%s_c_laevateinn" % design.wtype, "particle": "rpg:item/model/%s_c_laevateinn" % design.wtype},
        "elements": elements,
        "display": display,
    }
    mcmeta = {"animation": {"width": W, "height": H, "frametime": FRAMETIME, "interpolate": True, "frames": list(range(FRAMES))}}
    stats = {"parts": len(parts), "atlas": (W, H), "k": round(k, 4), "lo": [round(float(v), 2) for v in lo], "hi": [round(float(v), 2) for v in hi]}
    return model, img, mcmeta, stats


# ------------------------------------------------------------ 보기 (확인용) · 아이콘

LIGHT0 = np.array([0.2, 1.0, -0.7]) / np.linalg.norm([0.2, 1.0, -0.7])
LIGHT1 = np.array([-0.2, 1.0, 0.7]) / np.linalg.norm([-0.2, 1.0, 0.7])


def frames_of(model, img):
    W, H = model["texture_size"]
    return np.asarray(img.convert("RGBA")).reshape(FRAMES, H, W, 4)


def render(model, frame, yaw=90.0, pitch=0.0, scale=10.0, bg=(150, 190, 255), shade=True, roll=0.0):
    """모델을 곧은 투영으로 (광선 추적 — tools/java_model_view.py). yaw 90 = 옆 (+x 에서 봄 · 가로 z · 세로 y)"""
    view = jmv.View(model["elements"], frame)
    lo, hi = view.bounds()
    ctr = (lo + hi) / 2
    cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    fwd = np.array([-sy * cp, -sp, -cy * cp])  # 보는 방향
    right = np.array([cy, 0.0, -sy])
    up = np.cross(right, fwd)
    if roll:
        cr, sr = math.cos(math.radians(roll)), math.sin(math.radians(roll))
        right, up = right * cr + up * sr, up * cr - right * sr
    pts = np.concatenate([e.corners() for e in view.els]) - ctr
    us, vs = pts @ right, pts @ up
    pad = 1.0
    u0, u1, v0, v1 = us.min() - pad, us.max() + pad, vs.min() - pad, vs.max() + pad
    w, h = int(math.ceil((u1 - u0) * scale)), int(math.ceil((v1 - v0) * scale))
    uu, vv = np.meshgrid(u0 + (np.arange(w) + 0.5) / scale, v1 - (np.arange(h) + 0.5) / scale)
    P = ctr + np.outer(uu.ravel(), right) + np.outer(vv.ravel(), up) - fwd * 500.0
    col, glow, front, fel = view.trace(P, fwd, with_element=True)
    rgb = col[:, :3].copy()
    alpha = col[:, 3] / 255.0
    if shade:
        # 맞은 면의 방향으로 밝기 (게임의 아이템 빛과 같은 식 — 빛나는 상자는 그대로)
        k = np.ones(len(P))
        hitp = P + np.outer(np.where(np.isfinite(front), front, 0.0), fwd)
        for ei, el in enumerate(view.els):
            m = fel == ei
            if not m.any():
                continue
            lp = el.o + (el.R.T @ (hitp[m] - el.o).T).T
            d = np.stack([np.abs(lp[:, 0] - el.f[0]), np.abs(lp[:, 0] - el.t[0]), np.abs(lp[:, 1] - el.f[1]), np.abs(lp[:, 1] - el.t[1]),
                          np.abs(lp[:, 2] - el.f[2]), np.abs(lp[:, 2] - el.t[2])], axis=1)
            fi = np.argmin(d, axis=1)
            normals = np.array([[-1, 0, 0], [1, 0, 0], [0, -1, 0], [0, 1, 0], [0, 0, -1], [0, 0, 1]], float)[fi] @ el.R.T
            lit = np.minimum(1.0, 0.4 + 0.6 * (np.maximum(0, normals @ LIGHT0) + np.maximum(0, normals @ LIGHT1)))
            e = el.glow / 15.0
            k[m] = lit * (1 - e) + e
        rgb = rgb * k[:, None]
    out = np.array(bg, float)[None, :] * (1 - alpha[:, None]) + rgb * alpha[:, None]
    return Image.fromarray(np.clip(np.rint(out), 0, 255).astype(np.uint8).reshape(h, w, 3), "RGB")


ICON_COLORS = np.array([(8, 7, 10), (17, 15, 21), (30, 27, 36), (52, 47, 62), (44, 38, 46), (98, 84, 92), (26, 18, 20), (46, 30, 30),
                        (46, 5, 12), (92, 8, 16), (146, 14, 22), (196, 24, 30), (232, 46, 40), (255, 132, 96),
                        (206, 26, 16), (255, 74, 24), (255, 150, 56), (255, 226, 160), (138, 16, 22)], float)


def icon(model, frame, design):
    """32×32 아이콘: 옆모습 (+x 에서), 끝 (+y) 이 왼쪽 위 · 날 (-z) 이 오른쪽 위 — tools/weapon_art_more.icon 과 같은 자리 잡기.
    방패 · 활처럼 서 있는 것 (design.icon_upright) 은 눕히지 않음"""
    view = jmv.View(model["elements"], frame)
    lo, hi = view.bounds()
    ym, zm = (lo[1] + hi[1]) / 2, (lo[2] + hi[2]) / 2
    length, width = hi[1] - lo[1], hi[2] - lo[2]
    upright = getattr(design, "icon_upright", False)
    r2 = 1 / math.sqrt(2)
    if upright:
        scale = min(29.0 / length, 29.0 / max(1.0, width))
        ay, az = (0.0, -1.0), (-1.0, 0.0)  # 화면 (오른쪽 u · 아래 v) → 모델: y = -v, z = -u (날 · 앞면 -z 가 오른쪽)
    else:
        scale = min(41.0 / length, 30.0 / max(1.0, width))
        ay, az = (-r2, -r2), (r2, -r2)
    ss = 5
    g = (np.arange(ICON * ss) + 0.5) / ss - ICON / 2
    uu, vv = np.meshgrid(g, g)
    Y = ym + (uu * ay[0] + vv * ay[1]) / scale
    Z = zm + (uu * az[0] + vv * az[1]) / scale
    col, glow, front = jmv.grid_trace(view, Y, Z, True)
    col = col.reshape(ICON, ss, ICON, ss, 4)
    a = col[..., 3] / 255.0
    cover = a.mean(axis=(1, 3))
    wsum = np.maximum(a.sum(axis=(1, 3)), 1e-9)
    # 빛나는 칸 (불씨) 이 묻히지 않게 조금 더 침
    gl = glow.reshape(ICON, ss, ICON, ss)
    wgt = a * (1.0 + 1.2 * gl)
    rgb = (col[..., :3] * wgt[..., None]).sum(axis=(1, 3)) / np.maximum(wgt.sum(axis=(1, 3)), 1e-9)[..., None]
    solid = cover >= 0.34
    # 정해 둔 색으로 (픽셀 그림답게 또렷이)
    d = ((rgb[:, :, None, :] - ICON_COLORS[None, None, :, :]) ** 2).sum(axis=3)
    snap = ICON_COLORS[np.argmin(d, axis=2)]
    img = np.zeros((ICON, ICON, 4), np.uint8)
    img[solid, :3] = np.rint(snap[solid]).astype(np.uint8)
    img[solid, 3] = 255
    out = img.copy()
    for dy, dx in ((0, 1), (1, 0), (0, -1), (-1, 0)):
        nb = np.roll(solid, (dy, dx), axis=(0, 1))
        if dy == 1:
            nb[0, :] = False
        if dy == -1:
            nb[-1, :] = False
        if dx == 1:
            nb[:, 0] = False
        if dx == -1:
            nb[:, -1] = False
        edge = nb & ~solid & (out[..., 3] == 0)
        out[edge] = EDGE
    return Image.fromarray(out, "RGBA")


# ------------------------------------------------------------ 디자인


def spike(d, base0, base1, tip, t, mat, emit=0, name=None, **attrs):
    """가시 (세모): 밑변 base0 ~ base1, 끝 tip"""
    d.fill([base0, base1, tip], t, mat, emit, name=name, **attrs)


def lock_ring(d, c, r, width, t, gap, n=10, rivets=9, mat=None, name="ring"):
    """끊어진 자물쇠 고리: 가운데 c, 반지름 r — 위 (+y) 로 ±gap 도 만큼 열림. 고리 위의 불씨 못 rivets 개 (아홉 자물쇠)"""
    mat = mat or m_iron
    d.ring(c, r, width, t, mat, a0=gap, a1=360.0 - gap, n=n, name=name)
    for i in range(rivets):
        al = math.radians(gap + 8.0 + (360.0 - 2 * gap - 16.0) * i / (rivets - 1))
        y, z = c[0] + r * math.cos(al), c[1] + r * math.sin(al)
        s = width * 0.42
        d.box(-t / 2 - 0.1, t / 2 + 0.1, y - s / 2, y + s / 2, z - s / 2, z + s / 2, m_ember, 15, rot=("x", round(math.degrees(al), 3), (0.0, y, z)), name="rivet",
              heat=0.7, shift=i / rivets)


def heart(d, c, size, t, name="heart"):
    """불씨 심장: 마름모 (45° 돌린 네모) + 한가운데 흰빛"""
    y, z = c
    h = size / 2
    d.box(-t / 2, t / 2, y - h, y + h, z - h, z + h, m_ember, 15, rot=("x", 45.0, (0.0, y, z)), name=name, heat=0.66, lam=9.0)
    h2 = h * 0.5
    d.box(-t / 2 - 0.14, t / 2 + 0.14, y - h2, y + h2, z - h2, z + h2, m_core, 15, rot=("x", 45.0, (0.0, y, z)), name=name + "_core", lam=9.0)


def keyhole(d, y, z, t, s=1.0):
    """열쇠 구멍 (불씨): 동그라미 (네모 + 45° 네모 = 여덟모) + 아래로 벌어지는 홈"""
    r = 0.52 * s
    d.box(-t / 2, t / 2, y - r, y + r, z - r, z + r, m_ember, 15, name="keyhole", heat=0.8, lam=7.0)
    d.box(-t / 2 - 0.02, t / 2 + 0.02, y - r, y + r, z - r, z + r, m_ember, 15, rot=("x", 45.0, (0.0, y, z)), name="keyhole", heat=0.8, lam=7.0)
    d.fill([(y - 0.3 * s, -0.2 * s + z), (y - 1.9 * s, -0.62 * s + z), (y - 1.9 * s, 0.62 * s + z), (y - 0.3 * s, 0.2 * s + z)], t, m_ember, 15, min_band=0.2,
           tips=False, name="keyhole_slot", heat=0.68, lam=7.0)


def sword():
    """검 — 가늘고 긴 외날 장검. 끊어진 고리 코등이 안에 불씨 심장, 심장에서 날 끝으로 흐르는 결, 등에 가시 셋, 자루 끝은 열쇠 구멍"""
    d = Design("sword", "sword_transcend_lv0", "검")
    # 날 (y 9 ~ 43): 등은 곧게, 날은 배가 아주 살짝 부르다가 끝으로 모임
    spine = [(9.0, 1.7), (30.0, 1.35), (38.5, 0.75), (43.0, 0.1)]
    edge = [(9.0, -1.95), (15.0, -2.2), (32.0, -1.55), (39.5, -0.7), (43.0, 0.1)]
    field = BladeField(spine, edge)
    d.fill(edge + spine[::-1][1:], 0.9, m_blade(field), emit=3, name="blade")
    # 등마루: 등에서 결까지는 한 겹 두껍게 (검은 등이 도드라지고 붉은 날은 한 단 낮음)
    d.fill([(9.0, 0.42), (36.6, 0.26), (41.0, 0.39), (38.5, 0.75), (30.0, 1.35), (9.0, 1.7)], 1.3, m_blade(field), name="ridge")
    # 결: 심장에서 날 끝 쪽으로 (검은 등과 붉은 날의 경계를 따라) + 날 쪽으로 뻗는 잔가지 둘
    vein = [(8.2, 0.3), (15.0, 0.23), (24.0, 0.26), (31.0, 0.28), (37.6, 0.2)]
    d.stroke(vein, 0.42, 1.46, m_ember, 15, name="vein")
    d.beam((18.4, 0.15), (20.3, -1.05), 0.32, 1.06, m_ember, 15, name="twig", heat=0.56)
    d.beam((26.8, 0.2), (28.4, -0.75), 0.3, 1.06, m_ember, 15, name="twig", heat=0.56)
    # 등의 가시 셋 (끝 쪽으로 누움 — 위로 갈수록 작게)
    spike(d, (15.0, 1.55), (17.3, 1.55), (19.7, 3.25), 0.7, m_black, name="thorn")
    spike(d, (21.8, 1.45), (23.8, 1.45), (25.8, 2.85), 0.7, m_black, name="thorn")
    spike(d, (28.0, 1.3), (29.6, 1.3), (31.2, 2.4), 0.7, m_black, name="thorn")
    # 슴베 (고리를 지나 손잡이로) · 목
    d.rod(2.6, 9.4, 1.1, 1.5, m_black, cz=-0.15, name="tang")
    d.rod(2.2, 3.1, 1.9, 2.3, m_iron, cz=-0.1, name="collar")
    # 끊어진 고리 + 벌어진 두 끝 (날 쪽이 더 긺) + 불씨 심장
    c = (6.6, -0.15)
    r = 4.3
    lock_ring(d, c, r, 1.25, 1.5, gap=34.0)
    a = math.radians(34.0)
    eb = (c[0] + r * math.cos(a), c[1] + r * math.sin(a))
    ef = (c[0] + r * math.cos(-a), c[1] + r * math.sin(-a))
    spike(d, (eb[0] - 1.0, eb[1] + 0.8), (eb[0] + 0.25, eb[1] - 0.75), (eb[0] + 3.3, eb[1] + 1.2), 1.3, m_iron, name="fang_back")
    spike(d, (ef[0] - 1.0, ef[1] - 0.8), (ef[0] + 0.25, ef[1] + 0.75), (ef[0] + 5.6, ef[1] - 1.25), 1.3, m_iron, name="fang_front")
    heart(d, c, 2.5, 1.9)
    # 손잡이 · 끈
    d.rod(-8.2, 2.3, 1.5, 1.7, m_grip, name="grip")
    for y in (-6.6, -2.2, 1.2):
        d.rod(y, y + 0.5, 1.75, 1.95, m_cord, name="cord")
    # 자루 끝: 자물쇠 몸통 + 열쇠 구멍
    lock = [(-8.2, -1.2), (-8.2, 1.2), (-9.0, 2.0), (-11.9, 2.0), (-12.9, 1.0), (-12.9, -1.0), (-11.9, -2.0), (-9.0, -2.0)]
    d.fill(lock, 1.5, m_iron, name="pommel")
    keyhole(d, -9.9, 0.0, 1.72)
    return d


DESIGNS = {"sword": sword}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--preview", required=True)
    ap.add_argument("--scale", type=float, default=9.0)
    ap.add_argument("types", nargs="*")
    args = ap.parse_args()
    tiles = []
    for t in args.types or list(DESIGNS):
        design = DESIGNS[t]()
        model, img, _, stats = build(design)
        fr = frames_of(model, img)
        side = render(model, fr[0], 90, 0, args.scale, shade=False)
        other = render(model, fr[FRAMES // 2], -90, 0, args.scale)
        angle = render(model, fr[3], 52, 16, args.scale)
        night = render(model, fr[6], 90, 0, args.scale * 0.6, bg=(12, 13, 22))
        ic = icon(model, fr[0], design).resize((ICON * 5, ICON * 5), Image.NEAREST)
        w = side.width + other.width + angle.width + night.width + ic.width + 40
        h = max(side.height, other.height, angle.height, night.height, ic.height) + 12
        tile = Image.new("RGB", (w, h), (150, 190, 255))
        x = 6
        for im in (side, other, angle, night):
            tile.paste(im, (x, 6))
            x += im.width + 6
        bgc = Image.new("RGBA", ic.size, (74, 76, 86, 255))
        bgc.alpha_composite(ic)
        tile.paste(bgc.convert("RGB"), (x, 6))
        tiles.append(tile)
        print(t, stats)
    sheet = Image.new("RGB", (max(t.width for t in tiles), sum(t.height for t in tiles) + 6 * (len(tiles) - 1)), (20, 20, 26))
    y = 0
    for t in tiles:
        sheet.paste(t, (0, y))
        y += t.height + 6
    sheet.save(args.preview)
    print("preview", args.preview, sheet.size)


if __name__ == "__main__":
    main()
