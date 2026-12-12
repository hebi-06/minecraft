#!/usr/bin/env python3
"""레바테인 무기 — 새 디자인 (2026-12-12 사용자 "칠하지만 말고 새로 디자인 하라는 뜻인데").

같은 날 먼저 만든 것 (그 종류의 초월 디자인 모양에 재질만 새로 칠함 — tools/weapon_ember_style.py, 지움) 을 갈음한다: 열한 종류 모두 **모양부터 새로** 그린다.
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


def is_convex(poly, tol=1e-6):
    m = len(poly)
    for i in range(m):
        a, b, c = poly[i], poly[(i + 1) % m], poly[(i + 2) % m]
        if (b[0] - a[0]) * (c[1] - b[1]) - (b[1] - a[1]) * (c[0] - b[0]) < -tol:
            return False
    return True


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

    def box(self, x0, x1, y0, y1, z0, z1, mat, emit=0, rot=None, name=None, flat=None, **attrs):
        lo = [min(x0, x1), min(y0, y1), min(z0, z1)]
        hi = [max(x0, x1), max(y0, y1), max(z0, z1)]
        if flat is not None:  # 얇은 판 (flat = 얇은 축 0 x · 2 z): 두께를 조금 달리
            e = self._eps()
            lo[flat] -= e
            hi[flat] += e
        if min(hi[i] - lo[i] for i in range(3)) < 1e-6:
            return None
        p = Part(lo, hi, rot, mat, emit, name, attrs)
        self.parts.append(p)
        return p

    def rod(self, y0, y1, tx, tz, mat, emit=0, cz=0.0, cx=0.0, name=None, **attrs):
        return self.box(cx - tx / 2, cx + tx / 2, y0, y1, cz - tz / 2, cz + tz / 2, mat, emit, name=name, **attrs)

    def beam(self, a, b, width, t, mat, emit=0, offset=0.0, x=0.0, ext=(0.0, 0.0), name=None, plane="yz", **attrs):
        """(y, z) 평면의 띠: a → b 를 따라 길게, 폭 width (가운데 선을 왼쪽으로 offset 만큼 옮김), 두께 t (x). x 축으로 돌린 상자.
        plane = "yx" 면 (y, x) 평면 (a · b 의 둘째 좌표가 x, 두께는 z 쪽 — 인자 x 가 판의 가운데 z): z 축으로 돌린 상자"""
        a, b = _v(a), _v(b)
        d = b - a
        ln = float(np.linalg.norm(d))
        if ln < 1e-6:
            return None
        u = d / ln
        c = (a + b) / 2 + _left(u) * offset + u * (ext[1] - ext[0]) / 2
        half = ln / 2 + (ext[0] + ext[1]) / 2
        ang = math.degrees(math.atan2(u[1], u[0]))
        if plane == "yx":
            rot = None if abs(ang) < 1e-4 else ("z", round(-ang, 4), (float(c[1]), float(c[0]), x))
            return self.box(c[1] - width / 2, c[1] + width / 2, c[0] - half, c[0] + half, x - t / 2, x + t / 2, mat, emit, rot=rot, name=name, flat=2, **attrs)
        rot = None if abs(ang) < 1e-4 else ("x", round(ang, 4), (x, float(c[0]), float(c[1])))
        return self.box(x - t / 2, x + t / 2, c[0] - half, c[0] + half, c[1] - width / 2, c[1] + width / 2, mat, emit, rot=rot, name=name, flat=0, **attrs)

    def stroke(self, pts, width, t, mat, emit=0, x=0.0, name=None, **attrs):
        """이어진 띠 (가운데 선 pts) — 꺾이는 곳은 조금씩 겹침"""
        pts = [_v(p) for p in pts]
        for i in range(len(pts) - 1):
            e0 = width * 0.35 if i > 0 else 0.0
            e1 = width * 0.35 if i < len(pts) - 2 else 0.0
            self.beam(pts[i], pts[i + 1], width, t, mat, emit, x=x, ext=(e0, e1), name=name, **attrs)

    def ring(self, c, r, width, t, mat, emit=0, a0=0.0, a1=360.0, n=12, x=0.0, name=None, plane="yz", **attrs):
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
            self.beam(pts[i], pts[i + 1], width, t, mat, emit, x=x, ext=(e0, e1), name=name, plane=plane, **attrs)

    def fill(self, poly, t, mat, emit=0, band=None, x=0.0, min_band=0.14, tips=True, name=None, **attrs):
        """볼록 다각형 (y, z) 을 두께 t 의 판으로: 변마다 안쪽에 붙인 띠 — 폭 band 가 들어가는 구간만, 좁아지는 끝은 폭을 절반씩 줄여 가며.
        (띠는 다각형 밖으로 나가지 않는다 — 가장 뾰족한 끝만 min_band 폭의 가는 띠로 마무리. min_band 가 크면 좁아지는 끝에 틈이 생긴다:
        0.3 일 때 단검 끝이 떨어져 보였음)"""
        poly = ccw(poly)
        m = len(poly)
        assert is_convex(poly), "볼록하지 않은 다각형: %s %s" % (name, [(round(float(p[0]), 2), round(float(p[1]), 2)) for p in poly])
        w = min_width(poly)
        band = min(w, band if band else w * 0.56)
        min_band = min(min_band, band)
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


def _mix(h):
    h = h ^ (h >> np.uint32(16))
    h = h * np.uint32(0x7FEB352D)
    h = h ^ (h >> np.uint32(15))
    h = h * np.uint32(0x846CA68B)
    return h ^ (h >> np.uint32(16))


def grain(P, size, seed):
    """얼룩: 디자인 좌표를 size 칸으로 나눈 칸마다 0 ~ 1 (정수 해시 — 어디서 돌려도 같은 값)"""
    c = np.floor(P / size).astype(np.int64)
    with np.errstate(over="ignore"):
        h = (c[:, 0].astype(np.uint32) * np.uint32(0x8DA6B343)) ^ (c[:, 1].astype(np.uint32) * np.uint32(0xD8163841)) \
            ^ (c[:, 2].astype(np.uint32) * np.uint32(0xCB1AB31F)) ^ np.uint32(seed & 0xFFFFFFFF)
        h = _mix(h)
    return h.astype(np.float64) / 4294967296.0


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
        return grain(self.P, size, SEED + salt)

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
GLOW_LO = np.array([58.0, 8.0, 12.0])  # 아래 · 오른쪽 모서리가 받는 불빛
IRON = np.array([44.0, 38.0, 46.0])
IRON_HI = np.array([98.0, 84.0, 92.0])
CRIM = [np.array(c, float) for c in ((58, 6, 14), (112, 9, 20), (170, 16, 26), (212, 28, 34), (242, 58, 48))]
EDGE_HOT = np.array([255.0, 112.0, 70.0])
HEAT = (np.array([0.0, 0.3, 0.55, 0.8, 1.0]), np.array([[120.0, 10, 10], [206, 26, 16], [255, 74, 24], [255, 150, 48], [255, 214, 112]]))


def heat(h):
    h = np.clip(h, 0, 1)
    return np.stack([np.interp(h, HEAT[0], HEAT[1][:, i]) for i in range(3)], axis=-1)


def m_black(ctx):
    """검은 쇠: 고운 얼룩 + 깎인 모서리 (위 · 왼쪽 밝게)"""
    g = ctx.grain(0.5)
    rgb = BLACK * (0.82 + 0.36 * g[:, None])
    hi, lo = ctx.rim()
    rgb = np.where(hi[:, None], rgb * 0.45 + BLACK_HI * 0.55, rgb)
    rgb = np.where(lo[:, None], rgb * 0.5 + GLOW_LO * 0.5, rgb)
    return _rgba(rgb)


def m_iron(ctx):
    """테 · 못: 검붉은 빛이 도는 어두운 쇠"""
    g = ctx.grain(0.5, 3)
    rgb = IRON * (0.84 + 0.32 * g[:, None])
    hi, lo = ctx.rim()
    rgb = np.where(hi[:, None], rgb * 0.4 + IRON_HI * 0.6, rgb)
    rgb = np.where(lo[:, None], rgb * 0.5 + GLOW_LO * 0.5, rgb)
    return _rgba(rgb)


def m_grip(ctx):
    """손잡이: 그을린 가죽을 비스듬히 감음 + 붉은 끈"""
    P = ctx.P
    wrap = ((P[:, 1] * 1.0 + P[:, 0] * 0.55 + P[:, 2] * 0.55) % 2.4) / 2.4  # 한 바퀴 0 ~ 1 (비스듬히 감김)
    g = ctx.grain(0.5, 5)
    leather = np.array([27.0, 20.0, 23.0]) + np.array([30.0, 20.0, 18.0])[None, :] * np.clip((wrap[:, None] - 0.2) / 0.8, 0, 1) ** 1.5
    leather = leather * (0.9 + 0.2 * g[:, None])
    rgb = np.where((wrap < 0.2)[:, None], np.array([142.0, 16.0, 24.0]) * (0.85 + 0.3 * g[:, None]), leather)
    return _rgba(rgb)


def m_cord(ctx):
    """붉은 끈 고리"""
    g = ctx.grain(0.5, 7)
    rgb = np.array([138.0, 16.0, 22.0]) * (0.8 + 0.4 * g[:, None])
    hi, lo = ctx.rim()
    rgb = np.where(hi[:, None], rgb * 0.5 + np.array([226.0, 60.0, 50.0]) * 0.5, rgb)
    rgb = np.where(lo[:, None], rgb * 0.6, rgb)
    return _rgba(rgb)


def m_crimson(ctx):
    """붉은 쇠 (문장의 고리 · 장식): 모서리가 밝음"""
    g = ctx.grain(0.5, 9)
    rgb = np.array([150.0, 14.0, 24.0]) * (0.82 + 0.36 * g[:, None])
    hi, lo = ctx.rim()
    rgb = np.where(hi[:, None], rgb * 0.45 + np.array([236.0, 62.0, 52.0]) * 0.55, rgb)
    rgb = np.where(lo[:, None], rgb * 0.55, rgb)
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


def m_plate(base, light=None):
    """넓은 판 (여러 띠로 채운 것): 모서리 밝기 없이 고운 얼룩만 — 띠의 이음매가 보이지 않게"""
    base = np.array(base, float)

    def fn(ctx):
        g = ctx.grain(0.5, 17)
        return _rgba(base * (0.84 + 0.32 * g[:, None]))

    return fn


m_plate_black = m_plate(BLACK)
m_plate_iron = m_plate(IRON * 1.05)
m_plate_crimson = m_plate((108.0, 10.0, 20.0))


def m_haft(ctx):
    """자루: 그을린 검은 나무 — 세로 결"""
    P = ctx.P
    g = grain(P * np.array([1.0, 0.18, 1.0]), 0.42, SEED + 19)
    rgb = np.array([24.0, 19.0, 22.0]) * (0.8 + 0.45 * g[:, None])
    hi, lo = ctx.rim()
    rgb = np.where(hi[:, None], rgb * 0.6 + np.array([62.0, 50.0, 54.0]) * 0.4, rgb)
    return _rgba(rgb)


def m_glass(ctx):
    """봉인이 풀린 틈의 붉은 유리: 불빛이 끝으로 흐름. 거의 불투명 (옅게 비치는 붉은색은 밝은 하늘 앞에서 보랏빛으로 보임 — 시험 사진에서 봄)"""
    p = ctx.pulse(14.0)
    g = ctx.grain(0.8, 23)
    rgb = np.array([132.0, 9.0, 16.0]) * (0.72 + 0.5 * p[:, None]) + (g[:, None] - 0.5) * 18.0
    return _rgba(rgb, 242.0)


def m_face(ctx):
    """망치의 때리는 면: 달아오른 쇠 — 가운데가 가장 뜨겁고 가장자리는 검붉음"""
    q = ctx.Q
    # 면 안의 자리 (상자 좌표 0 ~ 1 가운데 두 축)
    a = np.abs(q[:, 0] - 0.5) * 2
    b = np.abs(q[:, 1] - 0.5) * 2
    r = np.maximum(a, b)
    p = ctx.pulse(9.0)
    g = ctx.grain(0.45, 29)
    cross = (np.minimum(a, b) < 0.16) & (r < 0.78)
    h = 0.5 - 0.42 * r + 0.16 * (p - 0.5) + 0.1 * (g - 0.5)
    rgb = heat(np.where(cross, h + 0.34, h))
    rgb = np.where((r > 0.86)[:, None], IRON * (0.8 + 0.3 * g[:, None]), rgb)
    return _rgba(rgb)


def m_string(ctx):
    """활시위: 가는 불빛 줄"""
    p = ctx.pulse(11.0)
    return _rgba(heat(0.42 + 0.3 * p))


class SymField:
    """양날 (가운데 선 z0 에 맞댄): 반폭 hw(y) — t = 0 가운데 (inner 안쪽) ~ 1 날, s = 0 뿌리 ~ 1 끝"""

    def __init__(self, half, inner=0.0, z0=0.0):
        self.hy = np.array([p[0] for p in half], float)
        self.hw = np.array([p[1] for p in half], float)
        self.inner = inner
        self.z0 = z0

    def ts(self, P):
        y = P[:, 1]
        hw = np.interp(y, self.hy, self.hw)
        span = np.maximum(hw - self.inner, 1e-6)
        t = (np.abs(P[:, 2] - self.z0) - self.inner) / span
        return np.clip(t, 0, 1), np.clip((y - self.hy[0]) / (self.hy[-1] - self.hy[0]), 0, 1), span


def _seg_dist(P2, a, b):
    """점들 (N×2) 에서 선분 a-b 까지: (거리, 선분 위 자리 0 ~ 1, 왼쪽이 + 인 옆 거리)"""
    d = b - a
    ln = float(d @ d)
    tau = np.clip(((P2 - a) @ d) / max(ln, 1e-12), 0, 1)
    foot = a + tau[:, None] * d
    diff = P2 - foot
    n = _left(d / math.sqrt(max(ln, 1e-12)))
    return np.sqrt((diff ** 2).sum(axis=1)), tau, diff @ n


class RibbonField:
    """굽은 날: 가운데 선 pts (y, z) · 반폭 hw — t = 0 등 ~ 1 날 (side = +1 이면 날이 진행 방향의 왼쪽, -1 이면 오른쪽), s = 0 뿌리 ~ 1 끝"""

    def __init__(self, pts, hw, side):
        self.pts = [_v(p) for p in pts]
        self.hw = [float(h) for h in hw]
        self.side = side
        self.len = [float(np.linalg.norm(self.pts[i + 1] - self.pts[i])) for i in range(len(pts) - 1)]
        self.cum = np.concatenate([[0.0], np.cumsum(self.len)])

    def ts(self, P):
        P2 = P[:, 1:3]
        best = np.full(len(P), 1e9)
        t = np.zeros(len(P))
        s = np.zeros(len(P))
        w = np.ones(len(P))
        for i in range(len(self.pts) - 1):
            dist, tau, lat = _seg_dist(P2, self.pts[i], self.pts[i + 1])
            h = self.hw[i] + (self.hw[i + 1] - self.hw[i]) * tau
            better = dist < best
            best = np.where(better, dist, best)
            t = np.where(better, 0.5 + self.side * lat / np.maximum(2 * h, 1e-6), t)
            s = np.where(better, (self.cum[i] + tau * self.len[i]) / self.cum[-1], s)
            w = np.where(better, 2 * h, w)
        return np.clip(t, 0, 1), np.clip(s, 0, 1), np.maximum(w, 1e-6)


class EdgeField:
    """날까지의 거리로: 날의 윤곽 edge (y, z 꺾은선) 에서 depth 만큼 들어가면 t = 0 (등), 날 위는 t = 1"""

    def __init__(self, edge, depth, along=1):
        self.pts = [_v(p) for p in edge]
        self.depth = depth
        self.along = along  # s 를 재는 축 (1 = y, 2 = z)
        vals = [p[along - 1] for p in self.pts]
        self.lo, self.hi = min(vals), max(vals)

    def ts(self, P):
        P2 = P[:, 1:3]
        best = np.full(len(P), 1e9)
        for i in range(len(self.pts) - 1):
            dist, _, _ = _seg_dist(P2, self.pts[i], self.pts[i + 1])
            best = np.minimum(best, dist)
        s = np.clip((P[:, self.along] - self.lo) / max(self.hi - self.lo, 1e-6), 0, 1)
        return np.clip(1 - best / self.depth, 0, 1), s, np.full(len(P), self.depth)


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
        # 벼린 날 (맨 끝 한 칸): 뜨거운 빛 — 넓은 면에서만 (날의 두께 면은 붉은 쇠 그대로: 앞에서 보면 그 면만 보임)
        wide = ctx.face in ("west", "east")
        if wide:
            hone = t > 1 - 1.15 * px
            red = np.where(hone[:, None], EDGE_HOT * (0.86 + 0.14 * p[:, None]), red)
        else:
            red = np.where((k > 0.5)[:, None], CRIM[3] * (0.9 + 0.2 * p[:, None]), red)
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
    """32×32 아이콘: 옆모습 (+x 에서), 끝 (+y) 이 왼쪽 위 · 날 (-z) 이 오른쪽 위 — 다른 무기 아이콘 (tools/weapon_art_more.icon) 과 같은 방향.
    방패 · 활처럼 서 있는 것 (design.icon_upright) 은 눕히지 않음. 가는 무기는 폭을 조금 부풀림 (design.icon_fat — 작은 그림에서 묻히지 않게).
    크기는 화면에 놓인 모습이 30칸 안에 들어오게"""
    view = jmv.View(model["elements"], frame)
    pts = np.concatenate([e.corners() for e in view.els])
    upright = getattr(design, "icon_upright", False)
    fat = getattr(design, "icon_fat", 1.0)
    r2 = 1 / math.sqrt(2)
    # 화면 (오른쪽 u · 아래 v) = A · (y, z · fat)
    A = np.array([[0.0, -1.0], [-1.0, 0.0]]) if upright else np.array([[-r2, r2], [-r2, -r2]])
    yz = np.stack([pts[:, 1], pts[:, 2] * fat], axis=1)
    uv = yz @ A.T
    lo, hi = uv.min(0), uv.max(0)
    scale = 29.6 / max(hi[0] - lo[0], hi[1] - lo[1])
    mid = (lo + hi) / 2
    Ainv = np.linalg.inv(A)
    ss = 5
    g = (np.arange(ICON * ss) + 0.5) / ss - ICON / 2
    uu, vv = np.meshgrid(g, g)
    U = uu / scale + mid[0]
    V = vv / scale + mid[1]
    Y = Ainv[0, 0] * U + Ainv[0, 1] * V
    Z = (Ainv[1, 0] * U + Ainv[1, 1] * V) / fat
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
    # 검은 쇠의 윤곽 (위 · 왼쪽이 빈 칸) 은 밝게 — 어두운 칸 바탕에서도 모양이 보이게
    up = np.roll(solid, 1, axis=0)
    up[0, :] = False
    left = np.roll(solid, 1, axis=1)
    left[:, 0] = False
    dark = snap.sum(axis=2) < 150
    lit = solid & dark & (~up | ~left)
    snap = np.where(lit[..., None], np.array([92.0, 82.0, 104.0]), snap)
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


def _dir(deg):
    a = math.radians(deg)
    return np.array([math.cos(a), math.sin(a)])  # 0 = +y (날 끝 쪽), 90 = +z (등 쪽), -90 = -z (날 쪽)


def fang(d, at, ang, length, width, t, mat=None, lean=0.0, x=0.0, name="fang"):
    """송곳니: at 에서 ang 도 쪽으로 length — 밑변 폭 width, 끝을 옆으로 lean 만큼 휨"""
    u = _dir(ang)
    n = _left(u)
    base = _v(at) - u * width * 0.3
    d.fill([base + n * width / 2, base - n * width / 2, _v(at) + u * length + n * lean], t, mat or m_plate_iron, x=x, name=name)


def lock_ring(d, c, r, width, t, gap, n=10, rivets=9, mat=None, at=0.0, x=0.0, name="ring", plane="yz"):
    """끊어진 자물쇠 고리: 가운데 c, 반지름 r — at 도 쪽으로 ±gap 도 만큼 열림 (0 = 날 끝 쪽). 고리 위의 불씨 못 rivets 개.
    → 끊어진 두 끝 (at + gap 쪽, at - gap 쪽)"""
    d.ring(c, r, width, t, mat or m_iron, a0=at + gap, a1=at + 360.0 - gap, n=n, x=x, name=name, plane=plane)
    for i in range(rivets if plane == "yz" else 0):
        deg = at + gap + 9.0 + (360.0 - 2 * gap - 18.0) * i / max(1, rivets - 1)
        q = _v(c) + r * _dir(deg)
        h = width * 0.21
        d.box(x - t / 2 - 0.1, x + t / 2 + 0.1, q[0] - h, q[0] + h, q[1] - h, q[1] + h, m_ember, 15, rot=("x", round(deg, 3), (x, float(q[0]), float(q[1]))), name="rivet",
              heat=0.7, shift=i / max(1, rivets))
    return _v(c) + r * _dir(at + gap), _v(c) + r * _dir(at - gap)


def heart(d, c, size, t, x=0.0, name="heart", cross=0.0):
    """불씨 심장: 마름모 (45° 돌린 네모) + 한가운데 흰빛"""
    y, z = c
    h = size / 2
    d.box(x - t / 2, x + t / 2, y - h, y + h, z - h, z + h, m_ember, 15, rot=("x", 45.0, (x, y, z)), name=name, heat=0.66, lam=9.0)
    h2 = h * 0.4
    hc = h * cross
    # 한가운데 흰빛은 가장 앞으로 (엇갈린 마름모보다도)
    out = max(t / 2 + 0.14, hc * math.sqrt(2) + 0.05)
    d.box(x - out, x + out, y - h2, y + h2, z - h2, z + h2, m_core, 15, rot=("x", 45.0, (x, y, z)), name=name + "_core", lam=9.0)
    if cross:
        # 날 쪽 · 등 쪽에서 봐도 마름모로 보이게: (y, x) 평면의 마름모 하나 더 (옆에서는 흰빛 뒤의 가는 줄)
        d.box(x - hc, x + hc, y - hc, y + hc, z - h2 * 0.8, z + h2 * 0.8, m_ember, 15, rot=("z", 45.0, (x, y, z)), name=name + "_cross", heat=0.6, lam=9.0)


def keyhole(d, y, z, t, s=1.0, x=0.0):
    """열쇠 구멍 (불씨): 동그라미 (네모 + 45° 네모 = 여덟모) + 아래로 벌어지는 홈"""
    r = 0.52 * s
    d.box(x - t / 2, x + t / 2, y - r, y + r, z - r, z + r, m_ember, 15, name="keyhole", heat=0.8, lam=7.0)
    d.box(x - t / 2 - 0.02, x + t / 2 + 0.02, y - r, y + r, z - r, z + r, m_ember, 15, rot=("x", 45.0, (x, y, z)), name="keyhole", heat=0.8, lam=7.0)
    d.fill([(y - 0.3 * s, -0.2 * s + z), (y - 1.9 * s, -0.62 * s + z), (y - 1.9 * s, 0.62 * s + z), (y - 0.3 * s, 0.2 * s + z)], t, m_ember, 15, min_band=0.2,
           tips=False, x=x, name="keyhole_slot", heat=0.68, lam=7.0)


def pommel_lock(d, y_top, s=1.0, t=1.5):
    """자루 끝: 자물쇠 몸통 (모를 딴 네모) + 열쇠 구멍"""
    body = [(y_top, -1.2 * s), (y_top, 1.2 * s), (y_top - 0.8 * s, 2.0 * s), (y_top - 3.7 * s, 2.0 * s), (y_top - 4.7 * s, 1.0 * s), (y_top - 4.7 * s, -1.0 * s),
            (y_top - 3.7 * s, -2.0 * s), (y_top - 0.8 * s, -2.0 * s)]
    d.fill(body, t, m_plate_iron, name="pommel")
    keyhole(d, y_top - 1.7 * s, 0.0, t + 0.22, s * 0.95)


def grip(d, y0, y1, tx, tz, cords=(), cz=0.0):
    """손잡이 (그을린 가죽) + 붉은 끈 고리"""
    d.rod(y0, y1, tx, tz, m_grip, cz=cz, name="grip")
    for y in cords:
        d.rod(y, y + 0.5, tx + 0.25, tz + 0.25, m_cord, cz=cz, name="cord")


def bands(d, ys, tx, tz, h=0.6, cz=0.0):
    """자루의 쇠 띠"""
    for y in ys:
        d.rod(y, y + h, tx + 0.3, tz + 0.3, m_iron, cz=cz, name="band")


def ribbon(d, pts, hw, t, mat, emit=0, name=None, x=0.0):
    """굽은 날 (가운데 선 pts · 반폭 hw): 마디마다 볼록한 네모로 채움"""
    pts = [_v(p) for p in pts]
    norms = []
    for i in range(len(pts)):
        u = np.zeros(2)
        if i > 0:
            e = pts[i] - pts[i - 1]
            u += e / np.linalg.norm(e)
        if i < len(pts) - 1:
            e = pts[i + 1] - pts[i]
            u += e / np.linalg.norm(e)
        norms.append(_left(u / np.linalg.norm(u)))
    for i in range(len(pts) - 1):
        quad = [pts[i] - norms[i] * hw[i], pts[i + 1] - norms[i + 1] * hw[i + 1], pts[i + 1] + norms[i + 1] * hw[i + 1], pts[i] + norms[i] * hw[i]]
        d.fill(quad, t, mat, emit, tips=(i == len(pts) - 2), x=x, name=name)


def seals(d, ys, z0, z1, t, x=0.0):
    """등마루의 불씨 눈금 — 자물쇠가 끊어진 자리 (ys 마다 한 줄, z0 ~ z1)"""
    for i, y in enumerate(ys):
        d.box(x - t / 2, x + t / 2, y - 0.14, y + 0.14, min(z0, z1), max(z0, z1), m_ember, 15, name="seal", heat=0.6, lam=30.0, shift=i * 0.07)


def vein(d, pts, width, t, twigs=(), x=0.0, heat_=0.62):
    """불씨 결 (가운데 선 pts) + 잔가지 [(시작, 끝)]"""
    d.stroke(pts, width, t, m_ember, 15, x=x, name="vein", heat=heat_)
    for a, b in twigs:
        d.beam(a, b, width * 0.78, t - 0.02, m_ember, 15, x=x, name="twig", heat=heat_ - 0.06)


# ---- 검


def sword():
    """검 — 가늘고 긴 외날 장검. 끊어진 고리 코등이 안에 불씨 심장, 심장에서 날 끝으로 흐르는 결, 등에 가시 셋, 자루 끝은 열쇠 구멍"""
    d = Design("sword", "sword_transcend_lv0", "검")
    d.fp_scale = 0.72  # 날 끝까지 화면에 들어오게 (부모 0.8)
    d.icon_fat = 1.35
    # 날 (y 9 ~ 40): 등은 곧게, 날은 배가 아주 살짝 부르다가 끝으로 모임
    spine = [(9.0, 1.7), (28.5, 1.35), (36.2, 0.75), (40.2, 0.1)]
    edge = [(9.0, -1.95), (14.5, -2.2), (30.0, -1.55), (36.8, -0.7), (40.2, 0.1)]
    field = BladeField(spine, edge)
    d.fill(edge + spine[::-1][1:], 0.9, m_blade(field), emit=3, name="blade")
    # 등마루: 등에서 결까지는 한 겹 두껍게 (검은 등이 도드라지고 붉은 날은 한 단 낮음)
    d.fill([(9.0, 0.42), (34.4, 0.26), (38.4, 0.39), (36.2, 0.75), (28.5, 1.35), (9.0, 1.7)], 1.3, m_blade(field), name="ridge")
    # 결: 심장에서 날 끝 쪽으로 (검은 등과 붉은 날의 경계를 따라) + 날 쪽으로 뻗는 잔가지 둘
    vein(d, [(8.2, 0.3), (15.0, 0.23), (23.0, 0.26), (29.5, 0.28), (35.2, 0.2)], 0.42, 1.46,
         twigs=[((17.6, 0.15), (19.4, -1.05)), ((25.4, 0.2), (26.9, -0.75))])
    # 등마루의 눈금 아홉 (아홉 자물쇠가 끊어진 자리)
    seals(d, [10.6 + 2.55 * i for i in range(9)], 0.72, 1.25, 1.36)
    # 등의 가시 셋 (끝 쪽으로 누움 — 위로 갈수록 작게)
    spike(d, (14.6, 1.55), (16.9, 1.55), (19.2, 3.2), 0.7, m_plate_black, name="thorn")
    spike(d, (21.0, 1.45), (22.9, 1.45), (24.8, 2.8), 0.7, m_plate_black, name="thorn")
    spike(d, (26.6, 1.3), (28.1, 1.3), (29.6, 2.35), 0.7, m_plate_black, name="thorn")
    # 슴베 (고리를 지나 손잡이로) · 목
    d.rod(2.6, 9.4, 1.1, 1.5, m_black, cz=-0.15, name="tang")
    d.rod(2.2, 3.1, 1.9, 2.3, m_iron, cz=-0.1, name="collar")
    # 끊어진 고리 + 벌어진 두 끝 (날 쪽이 더 긺) + 불씨 심장
    c = (6.6, -0.15)
    back, front = lock_ring(d, c, 4.3, 1.25, 1.5, gap=34.0)
    fang(d, back, 20.0, 3.4, 1.9, 1.3, lean=0.3)
    fang(d, front, -13.0, 5.7, 1.9, 1.3, lean=-0.3)
    heart(d, c, 2.5, 1.4, cross=0.72)
    grip(d, -8.2, 2.3, 1.5, 1.7, cords=(-6.6, -2.2, 1.2))
    pommel_lock(d, -8.2)
    return d


# ---- 마검


def greatsword():
    """마검 — 봉인이 풀려 속이 드러난 대검. 넓은 양날 한가운데가 길게 열려 있고 (붉은 유리) 그 안에 불씨 심지와 세 마디, 큰 고리 코등이"""
    d = Design("greatsword", "greatsword_transcend_lv0", "마검")
    d.fp_scale = 0.66
    d.icon_fat = 1.2
    half = [(12.2, 3.3), (24.0, 2.9), (35.0, 3.24), (37.0, 3.3), (41.6, 2.3), (46.4, 0.0)]
    inner = 0.95
    field = SymField(half, inner)
    mat = m_blade(field, split=0.3)
    win0, win1 = 16.0, 35.0
    # 뿌리 · 두 날 (틈의 양옆) · 끝
    d.fill([(12.2, -3.3), (win0, -3.17), (win0, 3.17), (12.2, 3.3)], 1.0, mat, emit=3, name="blade_root")
    for sg in (-1.0, 1.0):
        d.fill([(win0, sg * 3.17), (24.0, sg * 2.9), (24.0, sg * inner), (win0, sg * inner)], 1.0, mat, emit=3, name="rail")
        d.fill([(24.0, sg * 2.9), (win1, sg * 3.24), (win1, sg * inner), (24.0, sg * inner)], 1.0, mat, emit=3, name="rail")
        # 틈의 테 (검은 쇠 — 한 겹 두껍게)
        d.box(-0.72, 0.72, win0 - 0.6, win1 + 0.6, sg * inner, sg * (inner + 0.62), m_black, name="frame")
    d.fill([(win1, -3.24), (37.0, -3.3), (41.6, -2.3), (46.4, 0.0), (41.6, 2.3), (37.0, 3.3), (win1, 3.24)], 1.0, mat, emit=3, name="blade_top")
    for y0, y1 in ((win0 - 0.6, win0), (win1, win1 + 0.6)):
        d.box(-0.72, 0.72, y0, y1, -inner, inner, m_black, name="frame")
    # 틈: 붉은 유리 + 불씨 심지 + 세 마디
    d.box(-0.1, 0.1, win0, win1, -inner, inner, m_glass, 12, name="glass")
    d.stroke([(win0 + 0.3, 0.0), (win1 - 0.3, 0.0)], 0.46, 0.62, m_ember, 15, name="wick", heat=0.7)
    for y in (20.6, 25.5, 30.4):
        d.box(-0.5, 0.5, y - 0.62, y + 0.62, -0.62, 0.62, m_core, 15, rot=("x", 45.0, (0.0, y, 0.0)), name="node", lam=12.0)
    vein(d, [(win1 + 0.6, 0.0), (43.6, 0.0)], 0.4, 1.16, twigs=[((38.2, 0.0), (39.8, -1.25)), ((38.2, 0.0), (39.8, 1.25))])
    # 슴베 · 목 · 고리 · 심장
    d.rod(5.0, 12.6, 1.2, 1.7, m_black, name="tang")
    d.rod(4.6, 5.7, 2.2, 2.6, m_iron, name="collar")
    c = (9.0, 0.0)
    back, front = lock_ring(d, c, 5.0, 1.4, 1.7, gap=40.0, n=12)
    fang(d, back, 18.0, 4.6, 2.2, 1.4, lean=0.4)
    fang(d, front, -18.0, 4.6, 2.2, 1.4, lean=-0.4)
    fang(d, (c[0] + 0.4, c[1] + 5.3), 78.0, 3.6, 1.8, 1.3, lean=0.5, name="side_thorn")
    fang(d, (c[0] + 0.4, c[1] - 5.3), -78.0, 3.6, 1.8, 1.3, lean=-0.5, name="side_thorn")
    heart(d, c, 3.0, 1.5, cross=0.72)
    grip(d, -7.4, 4.7, 1.7, 1.9, cords=(-6.0, -2.6, 0.8, 3.6))
    pommel_lock(d, -7.4, 1.15, 1.7)
    return d


# ---- 단검


def dagger():
    """단검 — 가시. 날 쪽으로 휘어 든 짧은 외날, 손가락을 감싸는 작은 고리"""
    d = Design("dagger", "dagger_transcend_lv0", "단검")
    d.icon_fat = 1.3
    pts = [(7.2, 0.0), (13.0, -0.25), (19.0, -0.9), (24.0, -2.0), (27.4, -3.2), (29.2, -4.0)]
    hw = [1.8, 1.8, 1.5, 1.0, 0.42, 0.08]
    field = RibbonField(pts, hw, -1)
    ribbon(d, pts, hw, 0.8, m_blade(field), emit=3, name="blade")
    # 등마루 (등 쪽 절반 — 한 겹 두껍게)
    rp = [(7.2, 1.1), (13.0, 0.85), (19.0, 0.08), (23.6, -1.2)]
    ribbon(d, rp, [0.7, 0.7, 0.62, 0.3], 1.16, m_blade(field), name="ridge")
    vein(d, [(6.4, 0.35), (13.0, 0.1), (18.6, -0.5), (23.0, -1.55)], 0.36, 1.3, twigs=[((14.6, 0.0), (16.0, -1.0))])
    spike(d, (12.2, 1.5), (14.2, 1.4), (16.4, 2.9), 0.6, m_plate_black, name="thorn")
    d.rod(3.2, 7.6, 1.0, 1.3, m_black, name="tang")
    d.rod(2.9, 3.6, 1.6, 1.9, m_iron, name="collar")
    c = (5.4, 0.0)
    back, front = lock_ring(d, c, 2.75, 0.95, 1.3, gap=44.0, n=8, rivets=5)
    fang(d, back, 24.0, 2.0, 1.4, 1.1, lean=0.2)
    fang(d, front, -16.0, 4.0, 1.5, 1.1, lean=-0.3)
    heart(d, c, 1.7, 1.2, cross=0.72)
    grip(d, -3.6, 3.0, 1.3, 1.5, cords=(-2.6, 1.2))
    pommel_lock(d, -3.6, 0.8, 1.3)
    return d


# ---- 도끼


def axe():
    """도끼 — 자루를 문 고리 (도끼눈) 에서 앞으로 뻗은 수염 난 초승달 날 (검은 몸 · 붉게 달아오른 날), 심장에서 날로 흐르는 결, 뒤로 가시"""
    d = Design("axe", "axe_transcend_lv0", "도끼")
    d.icon_fat = 1.0
    c = (15.0, 0.0)
    # 날: 고리 앞 (-z) 에서 — 위 뿔은 위로, 아래 수염은 아래로 길게
    edge = [(6.4, -8.8), (9.6, -11.8), (13.6, -13.3), (18.0, -13.5), (22.2, -12.0), (24.6, -9.4)]
    horn_up = [(24.6, -9.4), (22.4, -7.0), (27.6, -8.2)]
    beard = [(6.4, -8.8), (9.0, -6.2), (3.4, -6.6)]
    field = EdgeField([beard[2]] + edge + [horn_up[2]], 10.6)
    mat = m_blade(field, split=0.6)
    d.fill([(17.9, -2.4)] + edge[::-1] + [(12.1, -2.4)], 0.9, mat, emit=3, name="blade")
    d.fill(horn_up, 0.9, mat, emit=3, name="horn")
    d.fill(beard, 0.9, mat, emit=3, name="beard")
    # 볼 (고리 쪽 두꺼운 부분)
    d.fill([(17.6, -2.4), (21.6, -7.4), (15.2, -9.2), (9.2, -7.2), (12.4, -2.4)], 1.34, m_plate_black, name="cheek")
    vein(d, [(15.0, -1.6), (15.3, -7.2), (15.8, -10.4)], 0.42, 1.5,
         twigs=[((15.3, -7.2), (19.8, -10.6)), ((15.3, -7.2), (11.2, -10.4))])
    # 자루 (위 끝은 가시)
    d.rod(-19.6, 24.6, 1.5, 1.7, m_haft, name="haft")
    grip(d, -5.2, 5.2, 1.62, 1.82, cords=(-4.4, -0.3, 3.8))
    bands(d, (8.6, 21.4, -12.0), 1.5, 1.7)
    d.rod(24.6, 25.8, 1.9, 2.1, m_iron, name="cap")
    spike(d, (25.8, -0.8), (25.8, 0.8), (28.6, 0.0), 1.2, m_plate_iron, name="top_spike")
    # 도끼눈: 날 쪽으로 열린 고리 + 심장, 뒤로 굽은 가시
    lock_ring(d, c, 3.5, 1.25, 2.0, gap=40.0, at=-90.0, n=10)
    fang(d, (c[0] + 0.2, 3.6), 80.0, 4.6, 2.2, 1.4, lean=1.0, name="back_spike")
    heart(d, c, 2.3, 2.4, cross=0.72)
    pommel_lock(d, -19.6, 1.0, 1.6)
    return d


# ---- 창


def lance():
    """창 — 긴 자루 끝의 가는 잎 모양 양날, 물미 자리의 고리와 심장, 고리에서 벌어진 두 가시"""
    d = Design("lance", "lance_transcend_lv0", "창")
    d.icon_fat = 1.45
    d.fp_scale = 0.62  # 창날까지 화면에 들어오게 (부모 0.72)
    half = [(33.0, 1.25), (37.2, 2.5), (41.4, 1.85), (46.4, 0.0)]
    field = SymField(half)
    left = [(y, -w) for y, w in half]
    right = [(y, w) for y, w in half[::-1][1:]]
    d.fill(left + right, 0.9, m_blade(field, split=0.3), emit=3, name="blade")
    d.fill([(33.0, -0.5), (41.4, -0.5), (44.6, 0.0), (41.4, 0.5), (33.0, 0.5)], 1.3, m_plate_black, name="ridge")
    vein(d, [(32.6, 0.0), (43.4, 0.0)], 0.38, 1.46, twigs=[((37.4, 0.0), (39.0, -1.35)), ((37.4, 0.0), (39.0, 1.35))])
    d.rod(-16.4, 30.2, 1.1, 1.2, m_haft, name="shaft")
    grip(d, -4.2, 4.2, 1.24, 1.34, cords=(-3.4, 0.0, 3.2))
    bands(d, (9.5, 17.0, 24.5, -10.5), 1.1, 1.2)
    d.rod(28.2, 33.4, 1.0, 1.3, m_black, name="socket")
    c = (30.9, 0.0)
    back, front = lock_ring(d, c, 2.7, 0.95, 1.5, gap=42.0, n=8, rivets=5)
    fang(d, back, 26.0, 3.0, 1.5, 1.2, lean=0.3)
    fang(d, front, -26.0, 3.0, 1.5, 1.2, lean=-0.3)
    heart(d, c, 1.7, 1.3, cross=0.72)
    pommel_lock(d, -16.4, 0.82, 1.3)
    return d


# ---- 낫


def scythe():
    """낫 — 자루 끝의 고리에서 앞으로 길게 휘어 내리는 초승달 날 (안쪽이 벼린 날), 뒤로 가시"""
    d = Design("scythe", "scythe_transcend_lv0", "낫")
    d.icon_fat = 1.0
    pts = [(32.0, -2.8), (35.0, -9.0), (34.9, -16.0), (31.6, -22.6), (26.2, -27.0), (21.2, -29.0), (18.8, -29.5)]
    hw = [2.5, 2.6, 2.3, 1.7, 0.95, 0.34, 0.07]
    field = RibbonField(pts, hw, -1)
    ribbon(d, pts, hw, 0.9, m_blade(field, split=0.4), emit=3, name="blade")
    rp = [(33.3, -2.2), (36.5, -8.6), (36.3, -15.8), (32.8, -22.0), (27.2, -26.2)]
    ribbon(d, rp, [1.0, 1.0, 0.85, 0.6, 0.25], 1.3, m_blade(field, split=0.4), name="ridge")
    vein(d, [(31.6, -1.6), (34.6, -8.8), (34.5, -15.8), (31.3, -22.2), (26.6, -26.2)], 0.4, 1.46,
         twigs=[((34.7, -11.6), (33.0, -13.2)), ((33.2, -19.2), (31.2, -19.9))])
    d.rod(-20.6, 33.0, 1.4, 1.6, m_haft, name="shaft")
    grip(d, -5.6, 5.6, 1.52, 1.72, cords=(-4.6, -0.3, 4.0))
    bands(d, (10.0, 19.0, 25.6, -12.6), 1.4, 1.6)
    c = (30.6, 0.0)
    back, front = lock_ring(d, c, 3.4, 1.2, 1.9, gap=38.0, at=-72.0, n=10)
    fang(d, (c[0] + 0.6, 3.5), 72.0, 4.2, 2.1, 1.4, lean=0.8, name="back_spike")
    d.rod(33.0, 34.4, 1.8, 2.0, m_iron, name="cap")
    spike(d, (34.4, -0.75), (34.4, 0.75), (37.4, 0.2), 1.2, m_plate_iron, name="top_spike")
    heart(d, c, 2.2, 2.0, cross=0.72)
    pommel_lock(d, -20.6, 1.0, 1.6)
    return d


# ---- 망치


def hammer():
    """망치 — 머리가 큰 자물쇠. 옆면의 열쇠 구멍이 빛나고, 위에는 끊어진 고리 (자물쇠 걸쇠), 때리는 두 면은 달아오른 쇠"""
    d = Design("hammer", "hammer_transcend_lv0", "망치")
    d.icon_fat = 1.0
    t = 5.6
    body = [(6.4, -3.9), (7.1, -4.6), (12.5, -4.6), (13.2, -3.9), (13.2, 3.9), (12.5, 4.6), (7.1, 4.6), (6.4, 3.9)]
    d.fill(body, t, m_plate_black, name="head")
    # 위아래 쇠 테 · 모서리 못
    d.box(-t / 2 - 0.18, t / 2 + 0.18, 6.4, 7.2, -4.05, 4.05, m_iron, name="rim")
    d.box(-t / 2 - 0.18, t / 2 + 0.18, 12.4, 13.2, -4.05, 4.05, m_iron, name="rim")
    for y in (8.2, 11.4):
        for z in (-3.5, 3.5):
            d.box(-t / 2 - 0.22, t / 2 + 0.22, y - 0.32, y + 0.32, z - 0.32, z + 0.32, m_ember, 15, name="rivet", heat=0.7)
    plate = [(7.6, -1.9), (7.6, 1.9), (8.3, 2.6), (11.9, 2.6), (12.6, 1.9), (12.6, -1.9), (11.9, -2.6), (8.3, -2.6)]
    d.fill(plate, t + 0.14, m_plate_crimson, emit=4, name="escutcheon")
    keyhole(d, 10.9, 0.0, t + 0.34, 1.55)
    # 때리는 면 (앞 · 뒤)
    for sg in (-1.0, 1.0):
        z0, z1 = sorted((sg * 4.6, sg * 5.3))
        d.box(-2.35, 2.35, 7.2, 12.4, z0, z1, m_face, 10, name="face")
    # 걸쇠: 머리 위의 끊어진 고리 — 앞쪽 발은 붙어 있고 뒤쪽은 끊겨 벌어짐
    c = (13.2, 0.0)
    d.ring(c, 3.1, 1.35, 1.9, m_iron, a0=-90.0, a1=40.0, n=6, name="shackle")
    fang(d, _v(c) + 3.1 * _dir(40.0), 112.0, 2.8, 1.5, 1.5, lean=0.4, name="shackle_end")
    d.rod(13.2, 14.3, 1.9, 1.35, m_iron, cz=3.1, name="shackle_stub")
    d.box(-1.05, 1.05, 14.3, 14.8, 2.5, 3.7, m_ember, 15, name="stub_glow", heat=0.74)
    # 자루
    d.rod(-13.4, 6.6, 1.5, 1.6, m_haft, name="shaft")
    d.rod(5.5, 6.5, 2.3, 2.4, m_iron, name="neck")
    grip(d, -4.6, 4.6, 1.62, 1.72, cords=(-3.8, -0.3, 3.2))
    bands(d, (-8.6,), 1.5, 1.6)
    d.rod(-14.6, -13.4, 2.0, 2.1, m_iron, name="butt")
    d.box(-0.55, 0.55, -15.1, -14.6, -0.55, 0.55, m_ember, 15, name="butt_glow", heat=0.7)
    return d


# ---- 방패


def shield():
    """방패 — 앞면이 통째로 자물쇠: 끊어진 고리 문장 한가운데의 불씨 심장이 열쇠 구멍의 동그라미, 그 아래로 벌어지는 홈. 위 모서리에 두 가시"""
    d = Design("shield", "shield_transcend_lv0", "방패")
    d.icon_upright = True
    xb, tb = 2.05, 1.1  # 판 가운데 x · 두께 (앞면 x = 2.6)
    outline = [(8.5, -4.9), (8.5, 4.9), (1.2, 5.25), (-6.2, 3.2), (-10.7, 0.0), (-6.2, -3.2), (1.2, -5.25)]
    rim_pts = outline + [outline[0]]
    field = EdgeField(rim_pts, 2.7)
    d.fill(outline, tb, m_blade(field, split=0.45), emit=2, x=xb, name="board")
    # 쇠 테 (판보다 한 겹 두껍게)
    d.stroke(rim_pts, 0.75, tb + 0.36, m_plate_iron, x=xb, name="rim")
    # 위 모서리의 가시 둘 · 가운데 볏
    fang(d, (8.2, -4.5), -14.0, 3.6, 1.6, tb, x=xb, lean=-0.3, name="horn")
    fang(d, (8.2, 4.5), 14.0, 3.6, 1.6, tb, x=xb, lean=0.3, name="horn")
    fang(d, (8.4, 0.0), 0.0, 2.3, 1.5, tb, x=xb, name="crest")
    # 문장: 고리 · 심장 · 열쇠 홈 · 아래 끝으로 흐르는 결
    xf = 2.6
    c = (2.2, 0.0)
    lock_ring(d, c, 3.0, 0.95, 0.5, gap=34.0, n=10, rivets=9, x=xf + 0.2, mat=m_crimson)
    heart(d, c, 2.1, 0.7, x=xf + 0.3)
    d.fill([(1.0, -0.36), (-2.4, -0.95), (-2.4, 0.95), (1.0, 0.36)], 0.34, m_ember, 15, min_band=0.2, tips=False, x=xf + 0.14, name="keyhole_slot", heat=0.66, lam=7.0)
    vein(d, [(-3.4, 0.0), (-8.8, 0.0)], 0.36, 0.3, x=xf + 0.12, twigs=[((-5.6, 0.0), (-4.2, -1.5)), ((-7.0, 0.0), (-5.8, 1.3))])
    # 뒤: 손잡이
    d.box(-0.3, 0.3, -2.6, 2.6, -0.35, 0.35, m_grip, name="handle")
    for y in (-2.3, 2.3):
        d.box(0.3, xb - tb / 2, y - 0.3, y + 0.3, -0.3, 0.3, m_iron, name="strut")
    return d


# ---- 활


def bow():
    """활 — 가시 돋친 두 가지가 휘어 만든 활. 줌통의 고리 안으로 화살이 지나가고 (시위 쪽으로 열림), 시위는 가는 불빛"""
    d = Design("bow", "bow_transcend_lv0", "활")
    d.icon_upright = True
    gz = -1.75
    for sg in (1.0, -1.0):
        pts = [(sg * 3.2, gz - 0.3), (sg * 8.4, gz - 1.5), (sg * 12.8, gz - 0.5), (sg * 16.3, gz + 2.9), (sg * 18.3, gz + 6.3)]
        hw = [1.0, 0.95, 0.8, 0.58, 0.3]
        if sg < 0:
            pts, hw = pts[::-1], hw[::-1]
        # 날 쪽 (붉은 쪽) = 시위 쪽 (+z): 위 가지는 진행 방향 (+y) 의 왼쪽, 아래 가지는 거꾸로 돌렸으니 그대로 왼쪽
        field = RibbonField(pts, hw, 1)
        ribbon(d, pts, hw, 1.0, m_blade(field, split=0.5), emit=3, name="limb")
        # 가지 끝의 갈고리 · 바깥쪽 가시
        tip = (sg * 18.3, gz + 6.3)
        fang(d, tip, 62.0 if sg > 0 else 118.0, 2.0, 0.9, 0.8, name="nock")
        fang(d, (sg * 8.6, gz - 2.3), -62.0 if sg > 0 else -118.0, 2.4, 1.4, 0.7, name="thorn")
        fang(d, (sg * 13.2, gz - 1.0), -40.0 if sg > 0 else -140.0, 1.9, 1.2, 0.7, name="thorn")
        vein(d, [(sg * 4.2, gz - 0.2), (sg * 8.4, gz - 1.2), (sg * 12.6, gz - 0.2), (sg * 15.6, gz + 2.4)], 0.3, 1.16)
    # 시위
    d.stroke([(-18.2, gz + 6.5), (18.2, gz + 6.5)], 0.2, 0.2, m_string, 15, name="string")
    # 줌통 · 고리 · 심장
    grip(d, -3.4, 3.4, 1.7, 2.1, cords=(-2.6, 2.1), cz=gz - 0.2)
    d.rod(3.4, 4.2, 2.0, 2.4, m_iron, cz=gz - 0.2, name="collar")
    d.rod(-4.2, -3.4, 2.0, 2.4, m_iron, cz=gz - 0.2, name="collar")
    c = (0.0, gz + 2.6)
    lock_ring(d, c, 2.5, 0.85, 1.2, gap=44.0, at=90.0, n=8, rivets=5)
    heart(d, (0.0, gz - 1.7), 1.7, 2.0)
    return d


# ---- 완드


def wand():
    """완드 — 열쇠. 머리는 열쇠 손잡이 (고리) 안에 직각으로 선 작은 고리 · 붉은 유리 · 뜬 불씨 심장, 자루 아래쪽에 열쇠 이 (날 쪽으로 난 두 톱니)"""
    d = Design("wand", "staff_transcend_lv0", "완드")
    d.icon_fat = 1.3
    d.rod(-15.4, 27.4, 1.3, 1.4, m_haft, name="shaft")
    grip(d, -4.9, 4.9, 1.44, 1.54, cords=(-4.0, -0.3, 3.4))
    bands(d, (8.0, 15.5, 23.0, -6.4), 1.3, 1.4)
    # 열쇠 이 (아래쪽 — 날 쪽으로)
    for y0, y1, ln in ((-14.6, -12.4, 3.8), (-11.2, -9.6, 2.7)):
        d.box(-0.55, 0.55, y0, y1, -0.6 - ln, -0.6, m_iron, name="bit")
        d.box(-0.6, 0.6, y0 + 0.25, y1 - 0.25, -0.75 - ln, -0.45 - ln, m_ember, 15, name="bit_edge", heat=0.62)
    d.rod(-16.4, -15.4, 1.8, 1.9, m_iron, name="butt")
    # 머리: 목 · 고리 (위로 열림) · 그 안에 엇갈려 선 작은 고리 · 붉은 유리 · 뜬 심장
    d.rod(27.4, 29.0, 1.9, 2.0, m_iron, name="neck")
    c = (33.6, 0.0)
    back, front = lock_ring(d, c, 4.4, 1.3, 1.6, gap=32.0, n=12)
    fang(d, back, 14.0, 4.2, 1.9, 1.3, lean=0.4)
    fang(d, front, -14.0, 4.2, 1.9, 1.3, lean=-0.4)
    fang(d, (c[0] - 0.3, 4.6), 74.0, 2.6, 1.5, 1.2, lean=0.4, name="side_thorn")
    fang(d, (c[0] - 0.3, -4.6), -74.0, 2.6, 1.5, 1.2, lean=-0.4, name="side_thorn")
    # (옆에서 심장이 가리지 않게 앞 · 뒤는 비우고 위 · 아래 두 조각만)
    d.ring(c, 2.7, 0.75, 0.9, m_black, a0=-54.0, a1=54.0, n=5, plane="yx", name="cross_ring")
    d.ring(c, 2.7, 0.75, 0.9, m_black, a0=126.0, a1=234.0, n=5, plane="yx", name="cross_ring")
    d.box(-0.09, 0.09, c[0] - 2.55, c[0] + 2.55, -2.55, 2.55, m_glass, 12, rot=("x", 45.0, (0.0, c[0], 0.0)), name="glass")
    heart(d, c, 2.6, 1.2, cross=0.9)
    vein(d, [(29.0, 0.0), (31.4, 0.0)], 0.34, 1.0)
    return d


# ---- 홀


def scepter():
    """홀 — 겹고리. 서로 엇갈려 선 두 고리 (바깥 고리는 위로 열리고, 안 고리는 직각으로 서서 아래로 열림) 한가운데의 붉은 유리와 불씨 심장, 위에는 세 가시 관"""
    d = Design("scepter", "scepter_transcend_lv0", "홀")
    d.icon_fat = 1.25
    d.fp_scale = 0.7  # 머리까지 화면에 들어오게 (부모 0.85)
    d.rod(-16.6, 23.6, 1.5, 1.6, m_haft, name="shaft")
    grip(d, -5.2, 5.2, 1.64, 1.74, cords=(-4.2, -0.3, 3.6))
    bands(d, (8.2, 15.4, 20.6, -6.6, -11.0), 1.5, 1.6)
    d.rod(23.6, 25.2, 2.3, 2.4, m_iron, name="neck")
    fang(d, (24.4, 1.0), 62.0, 3.0, 1.4, 1.2, lean=0.3, name="collar_thorn")
    fang(d, (24.4, -1.0), -62.0, 3.0, 1.4, 1.2, lean=-0.3, name="collar_thorn")
    c = (30.6, 0.0)
    back, front = lock_ring(d, c, 5.2, 1.25, 1.6, gap=30.0, n=14)
    d.ring(c, 3.3, 0.9, 1.1, m_black, a0=-56.0, a1=56.0, n=5, plane="yx", name="cross_ring")
    d.ring(c, 3.3, 0.9, 1.1, m_black, a0=124.0, a1=236.0, n=5, plane="yx", name="cross_ring")
    d.box(-0.09, 0.09, c[0] - 2.9, c[0] + 2.9, -2.9, 2.9, m_glass, 12, rot=("x", 45.0, (0.0, c[0], 0.0)), name="glass")
    fang(d, back, 12.0, 3.4, 1.8, 1.3, lean=0.3)
    fang(d, front, -12.0, 3.4, 1.8, 1.3, lean=-0.3)
    # 가운데 가시 (관의 한가운데) — 고리 위쪽 틈에 뜬 불씨 마름모에서 솟음
    d.box(-0.55, 0.55, 35.0, 36.1, -0.55, 0.55, m_core, 15, rot=("x", 45.0, (0.0, 35.55, 0.0)), name="crown_gem", lam=9.0)
    spike(d, (36.2, -0.6), (36.2, 0.6), (39.0, 0.0), 1.1, m_plate_iron, name="crown")
    heart(d, c, 2.6, 1.2, cross=0.9)
    pommel_lock(d, -16.6, 1.0, 1.6)
    return d


DESIGNS = {"sword": sword, "greatsword": greatsword, "dagger": dagger, "axe": axe, "lance": lance, "scythe": scythe, "hammer": hammer,
           "shield": shield, "bow": bow, "wand": wand, "scepter": scepter}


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
