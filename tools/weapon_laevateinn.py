#!/usr/bin/env python3
"""레바테인 무기 — 3판: 블록 (복셀) 방식 (2026-12-12 사용자 "너무 멋이 없는데 더 멋있게 해줘 그리고 너무 둥글둥글함 마크 느낌 좀만 추가해줘").

같은 날의 앞선 두 판을 갈음한다:
  1판 = 그 종류의 초월 디자인 모양에 재질만 새로 칠함 (tools/weapon_ember_style.py — 지움) → "칠하지만 말고 새로 디자인 하라는 뜻인데"
  2판 = 모양부터 새로 — 아무 각으로 돌린 가는 띠 · 둥근 고리 · 고해상도 그림 → "너무 멋이 없는데 … 너무 둥글둥글함 마크 느낌 좀만"
  3판 (이 파일) = 서버의 다른 초월 디자인 (그람 · 티르빙 … — tools/weapon_art, 사용자가 Claude Design 에서 쓰는 「공통 규칙」 claude/weapon-skins.md) 과 같은 문법:
    **칸에 맞춘 상자 · 계단 윤곽 · 두께 층 · 1칸 = 1픽셀 그림 (색마다 3 ~ 5단 명암 · 흐린 그라데이션 없음)**, 돌린 상자는 45° 보석 따위 몇 개뿐.

디자인 — 「종말의 불꽃」: 레바테인 조각 (무스펠의 불 거인 수르트의 검이 깨진 것) 을 다시 이은 무기.
  사용자가 준 사진에서는 분위기만 (붉게 달아오른 검신 · 검고 각진 쇠) — 모양은 그 검을 따라 그리지 않았다.
  · **붉은 검신 + 검은 등** — 날 쪽은 달아오른 진홍 (끝으로 흐르는 맥동), 등은 흑요석. 그 경계를 따라 **용암 심** 이 끝으로 흐른다.
  · **깨진 금** — 조각을 이은 자리가 계단 모양 용암 금으로 남았다 (날에는 이가 빠짐).
  · **가시** — 등에서 끝 쪽으로 돋은 계단 가시 (끝은 달아오름).
  · **뿔 코등이 + 불씨 심장** — 검은 쇠 뿔 (날 쪽이 더 긺) 사이에 마름모 불씨 보석.
  · **끊어진 사슬 · 자물쇠** — 봉인 (아홉 자물쇠) 이 끊긴 흔적: 자루 끝의 자물쇠 (열쇠 구멍이 빛남) 와 거기 매달린 끊어진 사슬 마디.
  · **불꽃** — 등과 끝에서 피어오르는 픽셀 불꽃 (얇은 판 · 움직이는 그림 · 직각으로 선 판을 겹쳐 앞뒤에서도 보임).
  색은 검정 + 진홍이 넓고 불은 붉은 쪽 (주황 · 노랑은 보석 · 끝의 점뿐) — 같은 불 무기인 그람 (주황 불) 과 갈린다.
  종류마다: 검 = 외날 장검 · 마검 = 끝이 갈라진 넓은 양날 · 단검 = 앞으로 굽은 송곳니 · 도끼 = 각진 수염 도끼 · 창 = 뿔이 감싼 잎날 ·
  낫 = 큰 초승달 (뒤에 매달린 자물쇠) · 망치 = 봉인된 화로 (창살 · 마그마 타격면) · 방패 = 뿔 초승달과 용암 가지 · 활 = 칼날 돋은 팔 ·
  완드 = 열쇠 (쇠 틀 안의 불씨 + 열쇠 이) · 홀 = 큰 초승달 뿔 사이의 불씨와 떠 있는 조각.

만드는 법
- 모양 = 디자인 좌표 (손 = 원점 · 날 끝 +y · 베는 날 -z · 두께 x) 의 **칸 판** (Vox): (y, z) 는 1칸, 두께 x 는 0.25칸 단위. 칸마다 재질 · 빛 · 덧값.
  칸들을 큰 상자로 묶고 (같은 빛 세기끼리 — 재질은 달라도 한 상자, 색은 그림이 가짐) 안 보이는 면은 뺀다. 한 칸 = 그림 한 칸.
- 그림 = 칸마다 재질 함수가 정한 색 (명암은 그 칸의 이웃이 비었는지로: 위 · 날 쪽 모서리는 밝게, 아래 · 등 쪽은 어둡게). 용암 · 진홍 · 불씨 · 불꽃은 FRAMES 장으로 움직인다 (.png.mcmeta interpolate).
- 손 자세 (display) · 크기 = 그 종류의 초월 디자인과 같은 뼈대 · 1인칭 자세로 tools/weapon_models.py 의 convert 가 계산 (상자 묶음의 범위만 넘김).
- 따로 놓는 상자 (Design.box): 45° 돌린 불씨 보석 · 불꽃 판 (비치는 그림 — 맨 뒤에 그림) · 활시위.
- 아이콘 (32×32) = 만든 모델의 옆모습 (끝이 왼쪽 위 — 다른 무기 아이콘과 같은 방법). 불꽃 판은 뺀다 (작은 그림에서 날과 뭉개짐).

  python3 tools/weapon_laevateinn.py --preview out.png [종류 …]     # 옆 · 비스듬히 · 밤 · 아이콘 (확인용)
  python3 tools/weapon_concept_art.py                              # 게임 파일로 (그 도구의 STYLES["laevateinn"] 이 이 파일의 DESIGNS)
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

FRAMES = 12
FRAMETIME = 4
ATLAS_SIZES = [(32, 32), (64, 32), (64, 64), (128, 64), (128, 128), (256, 128), (256, 256)]
FACES = ("north", "south", "west", "east", "up", "down")
FACE_AXIS = {"west": (0, -1), "east": (0, 1), "down": (1, -1), "up": (1, 1), "north": (2, -1), "south": (2, 1)}
ICON = 32
EDGE = (10, 8, 11, 255)  # 아이콘 테두리

XS = 0.25  # 두께 (x) 한 칸
GX, GY, GZ = 96, 176, 128  # 칸 판 크기: x ±12 · y -64 ~ 112 · z ±64
OX, OY, OZ = GX // 2, 64, GZ // 2


# ------------------------------------------------------------ 상자


class Part:
    __slots__ = ("lo", "hi", "rot", "mat", "emit", "name", "attrs")

    def __init__(self, lo, hi, rot, mat, emit, name, attrs):
        self.lo = np.array(lo, float)
        self.hi = np.array(hi, float)
        self.rot = rot  # (축, 각 (도), 중심) — 없으면 None
        self.mat = mat  # 재질 함수 (Ctx → N×4 색)
        self.emit = emit
        self.name = name
        self.attrs = attrs  # faces = 그릴 면 (없으면 여섯), alpha = 비치는 그림 (맨 뒤에 그림)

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

# ------------------------------------------------------------ 해시

SEED = 20261212


def _mix(h):
    h = h ^ (h >> np.uint32(16))
    h = h * np.uint32(0x7FEB352D)
    h = h ^ (h >> np.uint32(15))
    h = h * np.uint32(0x846CA68B)
    return h ^ (h >> np.uint32(16))




class Ctx:
    """돌린 상자 · 판의 면 하나의 칸들: P = 디자인 좌표, Q = 상자 안 자리 0 ~ 1, ii · jj = 칸 번호 (가로 · 세로), tw · th = 칸 수"""

    def __init__(self, part, face, P, Q, ii, jj, tw, th, frame):
        self.part = part
        self.face = face
        self.P = P
        self.Q = Q
        self.ii = ii
        self.jj = jj
        self.tw = tw
        self.th = th
        self.frame = frame
        self.n = len(P)


# ------------------------------------------------------------ 칸 판 (복셀)


class Mat:
    """칸 재질: fn(Cells) → N×4 색. emit = light_emission, alpha = 비치는 칸이 있음 (다른 칸을 가리지 않고 맨 뒤에 그림), anim = 프레임마다 다름"""

    def __init__(self, name, fn, emit=0, alpha=False, anim=False):
        self.name = name
        self.fn = fn
        self.emit = emit
        self.alpha = alpha
        self.anim = anim


def cell_hash(y, z, salt=0):
    """칸마다 0 ~ 1 (정수 해시 — 어디서 돌려도 같은 값)"""
    with np.errstate(over="ignore"):
        h = (np.asarray(y).astype(np.int64).astype(np.uint32) * np.uint32(0x8DA6B343)) ^ (np.asarray(z).astype(np.int64).astype(np.uint32) * np.uint32(0xD8163841)) \
            ^ np.uint32((SEED + salt * 7919) & 0xFFFFFFFF)
        h = _mix(h)
    return h.astype(np.float64) / 4294967296.0


class Cells:
    """재질 함수가 받는 칸들 (한 면의 칸 가운데 같은 재질인 것). y · z = 디자인 칸, face = 면, frame, aux = 칸에 적어 둔 덧값.
    flat = 무기의 옆얼굴 (west · east 면) — 명암은 여기서만 이웃을 봄"""

    def __init__(self, vox, ix, iy, iz, face, frame):
        self.vox = vox
        self.ix = ix
        self.iy = iy
        self.iz = iz
        self.y = iy - OY
        self.z = iz - OZ
        self.face = face
        self.frame = frame
        self.n = len(ix)
        self.flat = face in ("west", "east")
        self.xq = ix - OX  # 두께 칸 번호 (XS 단위)
        self.aux = vox.a[ix, iy, iz].astype(np.int64)

    def open(self, dy, dz):
        """같은 두께 층에서 그쪽 이웃 칸이 비었나 (윤곽 · 단이 지는 곳)"""
        return self.vox.m[self.ix, self.iy + dy, self.iz + dz] == 0

    def hash(self, salt=0):
        return cell_hash(self.y, self.z, salt)

    def relief(self):
        """옆얼굴의 명암: +1 = 위 · 날 쪽 (-z) 모서리 (빛을 받음), -1 = 아래 · 등 쪽 (+z) 모서리, 0 = 안쪽 · 양쪽이 다 열린 가는 줄"""
        if not self.flat:
            return {"up": 1, "north": 0, "south": -1, "down": -2}[self.face] * np.ones(self.n, np.int64)
        hi = self.open(1, 0) | self.open(0, -1)
        lo = self.open(-1, 0) | self.open(0, 1)
        return hi.astype(np.int64) - lo.astype(np.int64)


class Vox:
    """칸 판: m = 재질 번호 (0 = 빈 칸), a = 덧값. (y, z) 는 1칸 · x 는 XS 칸"""

    def __init__(self):
        self.m = np.zeros((GX, GY, GZ), np.int16)
        self.a = np.zeros((GX, GY, GZ), np.uint8)
        self.mats = [None]
        self._ids = {}

    def _id(self, mat):
        i = self._ids.get(id(mat))
        if i is None:
            i = len(self.mats)
            self.mats.append(mat)
            self._ids[id(mat)] = i
        return i

    @staticmethod
    def _slots(t, x, x0, x1):
        a = x - t if x0 is None else x0
        b = x + t if x1 is None else x1
        return OX + int(round(a / XS)), OX + int(round(b / XS))

    def put(self, y, z, t, mat, aux=0, x=0.0, x0=None, x1=None):
        """칸 (y, z) 에 두께 2t (x - t ~ x + t, 또는 x0 ~ x1) 의 기둥"""
        i0, i1 = self._slots(t, x, x0, x1)
        self.m[i0:i1, OY + y, OZ + z] = self._id(mat)
        self.a[i0:i1, OY + y, OZ + z] = aux

    def rect(self, y0, y1, z0, z1, t, mat, aux=0, **kw):
        """y0 ≤ y < y1 · z0 ≤ z < z1"""
        i0, i1 = self._slots(t, kw.get("x", 0.0), kw.get("x0"), kw.get("x1"))
        self.m[i0:i1, OY + y0:OY + y1, OZ + z0:OZ + z1] = self._id(mat)
        self.a[i0:i1, OY + y0:OY + y1, OZ + z0:OZ + z1] = aux

    def stamp(self, y_top, z0, art, legend, flip=False, **kw):
        """글자 그림: art 의 첫 줄이 맨 위 (y_top), 글자 하나 = 한 칸 (왼쪽 = z0, flip 이면 좌우를 뒤집음).
        legend[글자] = (재질, t) · (재질, t, aux) · {"mat", "x0", "x1", "aux"} (두께 구간을 따로). 빈 칸 · 점 · legend 에 없는 글자는 건너뜀"""
        for r, line in enumerate(art):
            for c, ch in enumerate(line):
                if ch in " .":
                    continue
                spec = legend.get(ch)
                if spec is None:
                    continue
                z = z0 + (len(line) - 1 - c if flip else c)
                if isinstance(spec, dict):
                    self.put(y_top - r, z, 0.0, spec["mat"], spec.get("aux", 0), x0=spec["x0"], x1=spec["x1"])
                else:
                    self.put(y_top - r, z, spec[1], spec[0], spec[2] if len(spec) > 2 else 0, **kw)

    def cut(self, y0, y1, z0, z1, t, x=0.0):
        """y0 ≤ y < y1 · z0 ≤ z < z1 에서 두께 2t (x - t ~ x + t) 밖의 칸을 비움 (홈을 팜)"""
        i0, i1 = self._slots(t, x, None, None)
        for sl in (slice(0, i0), slice(i1, GX)):
            self.m[sl, OY + y0:OY + y1, OZ + z0:OZ + z1] = 0
            self.a[sl, OY + y0:OY + y1, OZ + z0:OZ + z1] = 0

    def erase(self, y, z):
        self.m[:, OY + y, OZ + z] = 0
        self.a[:, OY + y, OZ + z] = 0

    def has(self, y, z):
        return bool(self.m[:, OY + y, OZ + z].any())

    def paint(self, y, z, mat, aux=None):
        """찬 칸의 재질만 바꿈 (모양은 그대로)"""
        col = self.m[:, OY + y, OZ + z]
        on = col > 0
        col[on] = self._id(mat)
        if aux is not None:
            self.a[:, OY + y, OZ + z][on] = aux

    # ---- 상자로 묶기

    def mesh(self):
        """칸들을 큰 상자로 (빛 세기 · 비침이 같은 것끼리 — 재질은 섞여도 됨). 안 보이는 면은 뺌 → Part 들"""
        emit = np.array([0] + [m.emit for m in self.mats[1:]], np.int16)[self.m]
        alpha = np.array([False] + [m.alpha for m in self.mats[1:]])[self.m]
        anim = np.array([False] + [m.anim for m in self.mats[1:]])[self.m]
        occ = self.m > 0
        solid = occ & ~alpha
        parts = []
        for al in (False, True):
            for em in sorted(set(emit[occ & (alpha == al)].tolist())):
                mask = occ & (alpha == al) & (emit == em)
                for (x0, x1, y0, y1, z0, z1) in _greedy(mask):
                    hidden = {
                        "west": solid[x0 - 1, y0:y1, z0:z1].all(), "east": solid[x1, y0:y1, z0:z1].all(),
                        "down": solid[x0:x1, y0 - 1, z0:z1].all(), "up": solid[x0:x1, y1, z0:z1].all(),
                        "north": solid[x0:x1, y0:y1, z0 - 1].all(), "south": solid[x0:x1, y0:y1, z1].all(),
                    }
                    faces = tuple(f for f in FACES if not hidden[f])
                    if not faces:
                        continue
                    lo = [(x0 - OX) * XS, y0 - OY, z0 - OZ]
                    hi = [(x1 - OX) * XS, y1 - OY, z1 - OZ]
                    attrs = {"faces": faces, "static": not anim[x0:x1, y0:y1, z0:z1].any()}
                    if al:
                        attrs["alpha"] = True
                    parts.append(Part(lo, hi, None, self.shade, int(em), "v", attrs))
        return parts

    def shade(self, ctx):
        """상자의 면 → 칸마다 그 칸 재질의 색"""
        axis, sign = FACE_AXIS[ctx.face]
        Q = ctx.P.copy()
        Q[:, axis] -= sign * (XS / 2 if axis == 0 else 0.5)
        ix = np.floor(Q[:, 0] / XS + 1e-6).astype(np.int64) + OX
        iy = np.floor(Q[:, 1] + 1e-6).astype(np.int64) + OY
        iz = np.floor(Q[:, 2] + 1e-6).astype(np.int64) + OZ
        mid = self.m[ix, iy, iz]
        out = np.zeros((ctx.n, 4))
        for i in np.unique(mid):
            if i == 0:
                continue
            sel = mid == i
            out[sel] = self.mats[i].fn(Cells(self, ix[sel], iy[sel], iz[sel], ctx.face, ctx.frame))
        return out


def _greedy(mask):
    """찬 칸들을 겹치지 않는 상자로: 두께 (x) → 길이 (y) → 폭 (z) 차례로 늘림"""
    mask = mask.copy()
    out = []
    xs, ys, zs = np.nonzero(mask)
    for i in np.lexsort((zs, ys, xs)):
        x, y, z = int(xs[i]), int(ys[i]), int(zs[i])
        if not mask[x, y, z]:
            continue
        x1 = x + 1
        while x1 < GX and mask[x1, y, z]:
            x1 += 1
        y1 = y + 1
        while y1 < GY and mask[x:x1, y1, z].all():
            y1 += 1
        z1 = z + 1
        while z1 < GZ and mask[x:x1, y:y1, z1].all():
            z1 += 1
        mask[x:x1, y:y1, z:z1] = False
        out.append((x, x1, y, y1, z, z1))
    return out


class Design:
    """무기 하나: vox = 칸 판, parts = 따로 놓는 상자 (돌린 보석 · 불꽃 판 — 디자인 좌표)"""

    def __init__(self, wtype, parent, title):
        self.wtype = wtype
        self.parent = parent  # 뼈대 · 1인칭 자세를 빌리는 디자인 (tools/weapon_art/<parent>.geo.json · designs.json)
        self.title = title
        self.vox = Vox()
        self.parts = []
        self.fp_scale = None  # 1인칭 크기를 부모와 다르게 (없으면 부모 것)
        self._all = None

    def box(self, x0, x1, y0, y1, z0, z1, mat, emit=0, rot=None, name=None, **attrs):
        p = Part([min(x0, x1), min(y0, y1), min(z0, z1)], [max(x0, x1), max(y0, y1), max(z0, z1)], rot, mat, emit, name, attrs)
        self.parts.append(p)
        self._all = None
        return p

    def all_parts(self):
        """칸 판을 묶은 상자 + 따로 놓은 상자 (비치는 것은 맨 뒤)"""
        if self._all is None:
            ps = self.vox.mesh() + self.parts
            self._all = [p for p in ps if not p.attrs.get("alpha")] + [p for p in ps if p.attrs.get("alpha")]
        return self._all

    def bounds(self):
        pts = np.concatenate([np.concatenate([p.corners(), [p.lo, p.hi]]) for p in self.all_parts()])
        return pts.min(axis=0), pts.max(axis=0)


# ------------------------------------------------------------ 색 · 재질 (픽셀 그림: 색마다 몇 단의 명암 — 흐린 그라데이션 없음)


def _hx(*cols):
    return np.array([[int(c[i:i + 2], 16) for i in (1, 3, 5)] for c in cols], float)


OBS = _hx("#0a090d", "#15121a", "#221e2b", "#3a3446", "#5a5268")  # 흑요석 · 검은 쇠: 테두리 · 그림자 · 바탕 · 밝음 · 반짝임
IRON = _hx("#121016", "#25212b", "#3d3846", "#625b6e", "#8b8496")  # 쇠 (사슬 · 띠 · 자물쇠)
CRIM = _hx("#2a0307", "#58060e", "#8e0e18", "#c21a22", "#ea3430", "#ff5a3c")  # 달아오른 검신: 검붉음 → 진홍 → 밝은 불빛
LAVA = _hx("#5e0810", "#a8121c", "#e22a28", "#ff5230", "#ff8a2e", "#ffc24e", "#fff0b8")  # 불 · 용암: 검붉음 → 붉음 → 달아오른 주홍 → 주황 → 호박 → 흰빛 (붉은 쪽이 넓다 — 그람의 주황 불과 다르게)
GOLD = _hx("#3e2608", "#7a4e12", "#b9852a", "#e8bc54", "#ffe69a")  # 낡은 금 (못 · 테)
HIDE = _hx("#100909", "#1f100e", "#331914", "#4a241b")  # 그을린 가죽
BLACK = OBS[0]


def _rgba(rgb, alpha=255.0):
    out = np.empty((len(rgb), 4))
    out[:, :3] = rgb
    out[:, 3] = alpha
    return out


def _wave(c, lam=20.0, shift=0.0):
    """끝 (+y) 쪽으로 흐르는 물결 -1 ~ 1 (한 바퀴 = FRAMES 장)"""
    return np.sin(2 * math.pi * (c.frame / FRAMES - c.y / lam + shift))


def ramp(name, cols, emit=0, speck=0.0, salt=0, base=2):
    """명암 단 재질: 옆얼굴은 이웃이 빈 쪽으로 밝음 · 어두움, 두께 면은 방향마다 한 단. speck = 안쪽 칸이 한 단 어두워질 확률 (돌 얼룩)"""
    cols = np.asarray(cols, float)

    def fn(c):
        idx = np.full(c.n, base) + c.relief()
        if c.flat and speck:
            idx[(c.relief() == 0) & (c.hash(salt) < speck)] -= 1
        return _rgba(cols[np.clip(idx, 0, len(cols) - 1)])

    return Mat(name, fn, emit)


def _crimson(c):
    # aux = 날에서 센 칸 수 (0 = 달아오른 날 바로 안쪽) — 날 쪽일수록 밝고 등 쪽으로 식는다. 끝으로 흐르는 맥동이 한 단 올림
    idx = 3 - np.minimum(c.aux, 2) + (_wave(c, 22.0) > 0.45)
    if c.flat:
        idx = idx - c.open(-1, 0) + (c.open(1, 0) & ~c.open(-1, 0))
    else:
        idx = idx + {"up": 0, "north": 0, "south": -1, "down": -1}[c.face]
    return _rgba(CRIM[np.clip(idx, 0, 5)])


def _hot(c):
    # 벼린 날 · 가시 끝: 가장 뜨거운 곳 (맥동)
    idx = 1 + (_wave(c, 22.0, 0.08) > 0.2).astype(np.int64) + (_wave(c, 22.0, 0.08) > 0.8)
    return _rgba(LAVA[np.clip(1 + idx + c.aux, 0, 6)])


def _lava_level(y, z, frame, salt=0):
    """흐르는 용암 얼룩 0 ~ 1: 끝 (+y) 쪽으로 한 장에 한 칸 (주기 = FRAMES 칸)"""
    ph = (y - frame) % FRAMES

    def h(a, b):
        return cell_hash(a % FRAMES, b, salt + 31)

    return 0.4 * h(ph, z) + 0.2 * (h(ph + 1, z) + h(ph - 1, z)) + 0.1 * (h(ph, z + 1) + h(ph, z - 1))


def _lava(c):
    # aux = 뜨거움 덤 (0 ~ 3)
    v = _lava_level(c.y, c.z, c.frame) + 0.16 * _wave(c, 12.0)
    idx = 2 + np.searchsorted(np.array([0.38, 0.54, 0.7]), v) + c.aux
    if not c.flat:
        idx = idx - 1
    return _rgba(LAVA[np.clip(idx, 0, 6)])


def _ember(c):
    # 불씨 못 · 열쇠 구멍: 제자리에서 맥동 (aux = 박자 어긋남)
    k = np.sin(2 * math.pi * (c.frame / FRAMES + c.aux / 8.0))
    return _rgba(LAVA[np.clip(3 + (k > -0.3).astype(np.int64) + (k > 0.6), 0, 6)])


def _magma(c):
    # 마그마 판 (망치의 타격면): 검붉은 껍질 사이로 용암 금 — 금은 맥동
    q = c.xq // 4 if not c.flat else np.zeros(c.n, np.int64)
    a, b = (c.y, c.z) if c.flat else ((c.y, q) if c.face in ("north", "south") else (c.z, q))
    h = cell_hash(a, b * 13 + 5, 17)
    k = math.sin(2 * math.pi * c.frame / FRAMES)
    hotidx = 3 + (h < 0.12).astype(np.int64) + (1 if k > 0.2 else 0)
    crust = np.where(h > 0.78, 1, 0)
    out = np.where((h < 0.34)[:, None], LAVA[np.clip(hotidx, 0, 6)], CRIM[crust])
    return _rgba(out)


M_OBS = ramp("obsidian", OBS)
M_DARK = ramp("dark", OBS, base=1)
M_IRON = ramp("iron", IRON)
M_GOLD = ramp("gold", GOLD)
M_HIDE = ramp("hide", HIDE, speck=0.12, salt=5)
M_CORD = ramp("cord", CRIM[:4], base=2)
M_CRIM = Mat("crimson", _crimson, emit=7, anim=True)
M_HOT = Mat("hot", _hot, emit=12, anim=True)
M_LAVA = Mat("lava", _lava, emit=15, anim=True)
M_EMBER = Mat("ember", _ember, emit=15, anim=True)
M_MAGMA = Mat("magma", _magma, emit=11, anim=True)


# ---- 따로 놓는 상자의 재질 (Ctx)


def m_gem(ctx):
    """불씨 보석 (45° 돌린 상자): 가운데가 흰빛, 모서리는 주황 — 맥동"""
    k = math.sin(2 * math.pi * ctx.frame / FRAMES)
    # 가장자리에서 센 칸 수: 0 = 테 (주홍) · 1 = 호박빛 · 2 이상 = 가운데 (흰빛은 맥동할 때만)
    ring = np.minimum(np.minimum(ctx.ii, ctx.tw - 1 - ctx.ii), np.minimum(ctx.jj, ctx.th - 1 - ctx.jj))
    idx = 3 + np.minimum(ring, 2) + (1 if k > 0.3 else 0) - (1 if k < -0.5 else 0)
    idx = np.where((ring >= 2) & (k > 0.3), 6, np.minimum(idx, 5))
    if ctx.tw < 3 or ctx.th < 3:
        idx = np.full(ctx.n, 4 + (1 if k > 0.3 else 0))
    return _rgba(LAVA[np.clip(idx, 0, 6)])


def m_string(ctx):
    """활시위: 가는 불빛 줄 — 끝에서 끝으로 흐름"""
    k = np.sin(2 * math.pi * (ctx.frame / FRAMES - ctx.P[:, 1] / 9.0))
    return _rgba(LAVA[np.clip(3 + (k > 0.0).astype(np.int64) + (k > 0.8), 0, 6)])


def m_flame(seed, lean=0.0, tall=1.0):
    """픽셀 불꽃 판 (비침): 아래 (jj 큰 쪽) 에서 위로 솟는 혀 — 칸마다 켜짐 · 꺼짐, 안쪽일수록 밝음. 프레임마다 혀의 높이가 바뀜"""

    def fn(ctx):
        tw, th = ctx.tw, ctx.th
        u = ctx.ii.astype(np.float64)
        v = (th - 1 - ctx.jj).astype(np.float64)  # 0 = 밑동
        ph = 2 * math.pi * ctx.frame / FRAMES
        cx = (tw - 1) / 2 + lean * v
        # 칸마다 혀의 높이: 가운데가 높고, 세 가지 박자로 일렁임
        col = np.arange(tw)
        hcol = th * tall * (0.55 + 0.45 * np.cos((col - (tw - 1) / 2) / max(1.0, tw / 2) * 1.35) ** 2)
        hcol = hcol * (0.72 + 0.16 * np.sin(ph + col * 1.9 + seed) + 0.12 * np.sin(2 * ph + col * 0.9 + seed * 1.7))
        hh = hcol[np.clip(np.rint(u - lean * v).astype(np.int64), 0, tw - 1)]
        inside = (v < hh) & (np.abs(u - cx) <= tw / 2)
        heat = 1 - v / np.maximum(hh, 1e-6)  # 1 = 밑동
        side = 1 - np.abs(u - cx) / (tw / 2 + 0.5)
        k = heat * 0.7 + side * 0.5
        idx = np.clip(np.searchsorted(np.array([0.36, 0.6, 0.86, 1.06]), k), 0, 4)
        out = _rgba(LAVA[1:6][idx])
        out[~inside, 3] = 0
        return out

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
    parts = design.all_parts()
    lo, hi = design.bounds()
    k, C0, display = hand_display(design, lo, hi)
    rects, owners = [], []
    for pi, p in enumerate(parts):
        dens = p.attrs.get("D", 1.0)
        for face in p.attrs.get("faces", FACES):
            du, dv = face_dims(p, face)
            rects.append((max(1, min(160, int(math.ceil(du * dens - 0.26)))), max(1, min(160, int(math.ceil(dv * dens - 0.26))))))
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
        still = None
        for f in range(FRAMES):
            if still is None or not p.attrs.get("static"):
                still = np.clip(p.mat(Ctx(p, face, P, Q, np.ravel(ii), np.ravel(jj), tw, th, f)), 0, 255).reshape(th, tw, 4)
            strip[f, py:py + th, px:px + tw, :] = still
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
        el["faces"] = {f: faces[pi][f] for f in FACES if f in faces[pi]}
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
    stats = {"parts": len(parts), "faces": len(rects), "atlas": (W, H), "k": round(k, 4), "lo": [round(float(v), 2) for v in lo], "hi": [round(float(v), 2) for v in hi]}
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


ICON_COLORS = np.concatenate([OBS, IRON, CRIM, LAVA, GOLD, HIDE])


def icon(model, frame, design):
    """32×32 아이콘: 옆모습 (+x 에서), 끝 (+y) 이 왼쪽 위 · 날 (-z) 이 오른쪽 위 — 다른 무기 아이콘 (tools/weapon_art_more.icon) 과 같은 방향.
    방패 · 활처럼 서 있는 것 (design.icon_upright) 은 눕히지 않음. 가는 무기는 폭을 조금 부풀림 (design.icon_fat — 작은 그림에서 묻히지 않게).
    크기는 화면에 놓인 모습이 30칸 안에 들어오게"""
    view = jmv.View([e for e in model["elements"] if e.get("name") != "flame"], frame)  # 불꽃 판은 빼고 (작은 그림에서는 날과 뭉개짐)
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

def gem(d, y, z, r, t, name="heart", x=0.0):
    """불씨 보석: (y, z) 평면에서 45° 돌린 네모 (가운데에서 꼭짓점까지 r) · 두께 2t (가운데 x)"""
    s = r / math.sqrt(2)
    d.box(x - t, x + t, y - s, y + s, z - s, z + s, m_gem, 15, rot=("x", 45.0, (x, y, z)), name=name, D=1.6)


def flame(d, y0, z0, w, h, seed, lean=0.0, x=0.0, cross=0):
    """픽셀 불꽃 판: (y0, z0) 에서 폭 w · 높이 h (무기의 옆얼굴과 나란히). cross = 직각으로 선 판의 폭 (앞 · 뒤에서도 보이게 — 0 이면 없음)"""
    d.box(x - 0.05, x + 0.05, y0, y0 + h, z0, z0 + w, m_flame(seed, lean), 15, name="flame", alpha=True, faces=("west", "east"))
    if cross:
        zc = z0 + w / 2.0 + lean * h * 0.3
        d.box(x - cross / 2.0, x + cross / 2.0, y0, y0 + h * 0.8, zc - 0.05, zc + 0.05, m_flame(seed + 2.7, 0.0), 15, name="flame", alpha=True, faces=("north", "south"))


def chain(v, y_top, z, links=3, broken=True):
    """아래로 늘어진 끊어진 사슬: 마디 = 앞에서 본 고리 (3 × 4 · 얇음) 와 옆에서 본 고리 (1 × 4 · 두꺼움) 가 번갈아. 맨 아래 마디는 끊겨 끝이 달아오름"""
    y = y_top
    for i in range(links):
        last = broken and i == links - 1
        if i % 2 == 0:
            v.stamp(y, z - 1, ["III", "I.I", "I.I", "I.." if last else "III"], {"I": (M_IRON, 0.25)})
            if last:
                v.put(y - 3, z, 0.25, M_HOT, 1)
        else:
            v.rect(y - 3, y + 1, z, z + 1, 0.75, M_IRON)
            if last:
                v.put(y - 3, z, 0.75, M_HOT, 1)
        y -= 3


def blade_row(v, y, z0, z1, spine=2, seam=True, t=1.0):
    """외날 한 줄 (z0 = 날 끝 칸 … z1 - 1 = 등 칸): 흑요석 등 spine 칸 · 용암 심 한 칸 (홈) · 진홍 검신 · 벼린 날 한 칸"""
    w = z1 - z0
    for z in range(z0, z1):
        i = z1 - 1 - z  # 등에서 센 칸
        j = z - z0  # 날에서 센 칸
        if w == 1:
            v.put(y, z, 0.25, M_HOT, 1)
        elif j == 0:
            v.put(y, z, 0.25, M_HOT)
        elif i < spine:
            v.put(y, z, t if (i > 0 or spine == 1) else t - 0.25, M_OBS)
        elif i == spine and seam:
            v.put(y, z, t - 0.5, M_LAVA)
        else:
            v.put(y, z, t - 0.25 if j > 1 else t - 0.5, M_CRIM, j - 1)


def blade_sym_row(v, y, h, gap=0, core=1, obs=2, t=1.0):
    """양날 한 줄 (가운데 z = 0 에서 양쪽으로 h 칸씩): 용암 심 core 칸 (홈) · 흑요석 obs 칸 · 진홍 · 벼린 날 한 칸.
    gap = 가운데에서 비운 칸 수 (갈라진 끝 — 갈래의 안쪽 칸은 달아오름)"""
    w = h - gap
    for side in (-1, 1):
        for i in range(gap, h):
            z = i if side > 0 else -1 - i
            j = h - 1 - i  # 날에서 센 칸
            if j == 0:
                v.put(y, z, 0.25, M_HOT, 1 if w == 1 else 0)
            elif gap and i == gap:
                v.put(y, z, t - 0.5, M_HOT, 1)
            elif i < core:
                v.put(y, z, t - 0.5, M_LAVA)
            elif i < core + obs:
                v.put(y, z, t if i < core + obs - 1 or obs == 1 else t - 0.25, M_OBS)
            else:
                v.put(y, z, t - 0.25 if j > 1 else t - 0.5, M_CRIM, j - 1)


def crack(v, y, z, n, dz=-1, notch=True):
    """깨진 금: (y, z) 에서 날 (dz) 쪽 아래로 계단 n 칸 — 용암이 비친다. 날에 닿는 곳은 이가 빠짐"""
    for i in range(n):
        if v.has(y - i, z + dz * i):
            v.paint(y - i, z + dz * i, M_LAVA, 1)
    if notch:
        v.erase(y - n, z + dz * n)


def fin(v, y, z, n=3, t=0.5, hot=True, dz=1):
    """가시 (지느러미): 밑동 (z) 에서 끝 (+y) · 바깥 (dz) 쪽으로 솟는 세모 — 끝 칸은 달아오름"""
    for i in range(n):
        v.rect(y + i, y + i + 2, z + dz * i, z + dz * i + 1, t, M_OBS)
    for i in range(n - 1):
        v.put(y + i + 1, z + dz * (i + 1), t, M_OBS)
    if hot:
        v.put(y + n + 1, z + dz * (n - 1), t - 0.25, M_HOT, 1)


def grip(v, y0, y1, z0=-1, z1=1, t=0.75, cord=3):
    """손잡이: 그을린 가죽 + 붉은 끈 (cord 줄마다) + 위아래 쇠 테"""
    for y in range(y0, y1):
        v.rect(y, y + 1, z0, z1, t, M_CORD if (y - y0) % cord == cord - 1 else M_HIDE)
    v.rect(y0, y0 + 1, z0 - 1, z1 + 1, t + 0.25, M_IRON)
    v.rect(y1 - 1, y1, z0 - 1, z1 + 1, t + 0.25, M_IRON)


def haft(v, y0, y1, bands=(), cord=None, heat=None, t=0.75, z0=-1, z1=1):
    """긴 자루 (검은 쇠): bands = 쇠 띠를 두를 y 들, cord = (ya, yb) 손이 쥐는 감개 구간, heat = (ya, yb) 머리 쪽에서 번져 내려온 불씨 점 (한 줄 걸러 좌우로 엇갈림 · 박자가 어긋난 맥동)"""
    v.rect(y0, y1, z0, z1, t, M_DARK)
    if cord:
        for y in range(cord[0], cord[1]):
            v.rect(y, y + 1, z0, z1, t, M_CORD if (y - cord[0]) % 3 == 2 else M_HIDE)
    if heat:
        for i, y in enumerate(range(heat[0], heat[1], 2)):
            v.paint(y, z0 + i % 2, M_EMBER, (i * 3) % 8)
    for y in bands:
        v.rect(y, y + 1, z0 - 1, z1 + 1, t + 0.25, M_IRON)


def padlock(v, y_top, w=6, t=1.25):
    """자루 끝의 자물쇠 (가운데 z = 0): 쇠 몸통 · 금 테 · 빛나는 열쇠 구멍"""
    I, G, K = (M_IRON, t), (M_GOLD, t + 0.25), (M_EMBER, t)
    art = {6: ["GGGGGG", "IIKKII", "IIKKII", "IIIIII", ".IIII."], 4: ["GGGG", "IKKI", "IKKI", ".II."]}[w]
    v.stamp(y_top, -w // 2, art, {"I": I, "G": G, "K": K})
    return y_top - len(art)


def horns(v, y_top, z0, art, flip=False, t=0.75, tb=1.25):
    """뿔 코등이 글자 그림: N = 뿔 (검은 쇠) · R = 뿔 안쪽의 붉은 날 · H = 달아오른 끝 · B = 몸통 (두꺼움) · G = 금 못"""
    v.stamp(y_top, z0, art, {"H": (M_HOT, t - 0.25, 1), "N": (M_OBS, t), "R": (M_CRIM, t, 1), "B": (M_OBS, tb), "G": (M_GOLD, tb + 0.25), "I": (M_IRON, tb)}, flip=flip)


# ---- 검


def sword():
    """검 — 붉게 달아오른 외날 장검. 흑요석 등에서 가시 셋과 불꽃, 등과 검신 사이로 용암 심, 깨진 금 둘, 뿔 코등이 한가운데 불씨 심장, 자루 끝 자물쇠와 끊어진 사슬"""
    d = Design("sword", "sword_transcend_lv0", "검")
    v = d.vox
    widths = [6, 7] + [8] * 17 + [7, 7, 7, 6, 6, 6, 5, 5, 4, 4, 3, 3, 2, 2, 1, 1]
    for i, w in enumerate(widths):
        blade_row(v, 10 + i, 3 - w, 3)
    crack(v, 21, -1, 4)
    crack(v, 30, -1, 3)
    fin(v, 15, 3, 4)
    fin(v, 23, 3, 3)
    fin(v, 30, 3, 2)
    # 뿔 코등이: 날 쪽 (-z) 뿔이 더 길다
    horns(v, 18, -11, [
        "..H.................",
        "..N.................",
        ".NN.................",
        ".NN...............H.",
        "NNR...............N.",
        "NNR..............NN.",
        "NNR..............RNN",
        ".NNR............RNN.",
        "..NNN..........NNN..",
        "...BGBBBBBBBBBBGB...",
        "..BBBBBBBBBBBBBBBB..",
        "..B..BBBBBBBBBB..B..",
        ".......BBBBBB.......",
    ])
    gem(d, 8.0, 0.0, 2.1, 1.7)
    flame(d, 19, 3, 6, 9, 1.0, 0.25, cross=4)
    flame(d, 27, 3, 5, 8, 2.3, 0.2, cross=3)
    flame(d, 33, 3, 4, 7, 4.1, 0.15)
    grip(v, -7, 6)
    chain(v, padlock(v, -8), 0, 3)
    d.fp_scale = 0.66
    d.icon_fat = 1.2
    return d


# ---- 마검


def greatsword():
    """마검 — 끝이 두 갈래로 갈라진 넓은 양날 대검. 한가운데 용암 심에 불씨 마디 셋, 갈라진 끝에서 불꽃이 솟는다. 양쪽으로 큰 뿔 코등이"""
    d = Design("greatsword", "greatsword_transcend_lv0", "마검")
    v = d.vox
    hs = [4, 4, 5, 5] + [6] * 15 + [7] * 8 + [7, 7, 6, 6, 5, 5, 4, 4, 3, 3]
    gaps = [0] * 27 + [0, 0, 1, 1, 2, 2, 2, 2, 2, 2]
    for i, (h, g) in enumerate(zip(hs, gaps)):
        blade_sym_row(v, 11 + i, h, g, t=1.25)
    crack(v, 24, -3, 3, dz=-1)
    crack(v, 31, 2, 3, dz=1)
    fin(v, 21, -7, 3, dz=-1)
    fin(v, 27, 6, 3, dz=1)
    for y in (16, 23.5, 31):
        gem(d, y, 0.0, 1.45, 1.4, name="node")
    art = [
        "..H.........",
        "..N.........",
        ".NN.........",
        ".NN.........",
        "NNR.........",
        "NNR.........",
        "NNR.........",
        ".NNR........",
        "..NNN.......",
        "...BGBBBBBBB",
        "..BBBBBBBBBB",
        "..B..BBBBBBB",
        "........BBBB",
    ]
    horns(v, 19, -12, art, tb=1.5, t=1.0)
    horns(v, 19, 0, art, flip=True, tb=1.5, t=1.0)
    gem(d, 9.0, 0.0, 2.6, 2.0)
    flame(d, 40, -2, 4, 10, 0.4, 0.0, cross=4)
    flame(d, 24, -12, 5, 8, 3.1, -0.2, cross=3)
    flame(d, 30, 7, 5, 8, 5.2, 0.2, cross=3)
    grip(v, -13, 7)
    chain(v, padlock(v, -14), 0, 3)
    d.fp_scale = 0.6
    return d


# ---- 단검


def dagger():
    """단검 — 앞으로 굽은 짧은 송곳니 (외날). 검은 등이 바깥으로 휘고 안쪽이 달아오른 날. 날 쪽으로 길게 굽은 뿔 하나, 등에서 불꽃"""
    d = Design("dagger", "dagger_transcend_lv0", "단검")
    v = d.vox
    widths = [5, 6, 6, 6, 6, 6, 6, 6, 5, 5, 5, 5, 4, 4, 4, 3, 3, 3, 2, 2, 1, 1]
    offs = [0, 0, 0, 0, 0, 0, 0, 0, 0, -1, -1, -1, -1, -2, -2, -2, -3, -3, -4, -4, -5, -5]
    for i, (w, o) in enumerate(zip(widths, offs)):
        blade_row(v, 6 + i, 3 + o - w, 3 + o)
    crack(v, 13, -1, 2)
    horns(v, 10, -6, [
        "H...........",
        "N...........",
        "NN.......H..",
        "NR.......N..",
        ".NN.....NN..",
        "..BBBBBBBB..",
        "...BBBBBB...",
        "....BBBB....",
    ])
    gem(d, 4.5, 0.0, 1.5, 1.6)
    flame(d, 13, 2, 4, 7, 2.0, 0.1, cross=3)
    grip(v, -6, 3)
    chain(v, padlock(v, -7, 4), 0, 2)
    return d


# ---- 도끼


def edge_row(v, y, z_edge, z_in, t=1.0, seam=4):
    """날이 -z 쪽인 한 줄 (z_edge = 벼린 날 칸 … z_in - 1): 벼린 날 · 진홍 · 용암 심 (날에서 seam 칸째) · 그 안쪽은 흑요석"""
    w = z_in - z_edge
    for z in range(z_edge, z_in):
        j = z - z_edge
        if j == 0:
            v.put(y, z, 0.25, M_HOT, 1 if w == 1 else 0)
        elif j < seam and j < w - 1:
            v.put(y, z, t - 0.25 if j > 1 else t - 0.5, M_CRIM, j - 1)
        elif j == seam and j < w - 1:
            v.put(y, z, t - 0.5, M_LAVA)
        else:
            v.put(y, z, t, M_OBS)


def butt_spike(v, y, z0=-1):
    """자루 아래 끝의 뾰족 (y 바로 아래로)"""
    v.rect(y - 2, y, z0, z0 + 2, 0.5, M_IRON)
    v.put(y - 3, z0, 0.5, M_IRON)
    v.put(y - 4, z0, 0.25, M_HOT, 1)


def axe():
    """도끼 — 수염이 길게 내려온 큰 초승달 외날. 검은 볼에서 붉은 날로, 그 사이 용암 심. 도끼눈에 불씨 심장, 뒤로 솟은 갈고리에서 불꽃, 꼭대기 가시"""
    d = Design("axe", "axe_transcend_lv0", "도끼")
    v = d.vox
    haft(v, -24, 30, bands=(-24, -7, 6, 12), cord=(-6, 6), heat=(7, 12))
    # 각진 수염 도끼날: 위는 비스듬히 뻗고, 날은 곧게 서고, 아래는 수염이 되어 자루에서 떨어진다
    prof = {34: -4, 33: -6, 32: -8, 31: -10, 30: -12, 29: -14, 28: -15, 27: -16, 12: -16, 11: -15, 10: -14, 9: -13}
    for y in range(13, 27):
        prof[y] = -17
    for y, ze in prof.items():
        zi = -1 if y >= 18 else -1 - int(round((18 - y) * 1.4))
        if zi - ze >= 1:
            edge_row(v, y, ze, zi, t=1.0, seam=5)
    crack(v, 29, -9, 4)
    crack(v, 19, -12, 4)
    for y, z in ((22, -3), (22, -4), (22, -5), (23, -6), (23, -7), (24, -8), (21, -6), (20, -7), (20, -8), (19, -9)):
        v.paint(y, z, M_LAVA, 0)
    # 도끼눈 (자루를 문 몸통) · 꼭대기 가시 · 뒤 갈고리
    v.rect(18, 27, -2, 2, 1.5, M_OBS)
    v.rect(18, 19, -2, 2, 1.75, M_IRON)
    v.rect(26, 27, -2, 2, 1.75, M_IRON)
    for z in (-2, 1):
        v.put(18, z, 2.0, M_GOLD)
        v.put(26, z, 2.0, M_GOLD)
    v.rect(30, 33, -1, 1, 0.75, M_OBS)
    v.rect(33, 35, -1, 0, 0.5, M_OBS)
    v.put(35, -1, 0.25, M_HOT, 1)
    v.rect(20, 25, 2, 3, 1.0, M_OBS)
    v.rect(21, 24, 3, 5, 0.75, M_OBS)
    fin(v, 22, 5, 4, t=0.75)
    gem(d, 22.5, 0.0, 2.4, 2.0)
    flame(d, 25, 5, 6, 9, 1.7, 0.2, cross=4)
    chain(v, padlock(v, -25, 4), 0, 2)
    d.fp_scale = 0.66
    return d


# ---- 창


def lance():
    """창 — 잎 모양 양날 창날 아래로 뿔 한 쌍이 날을 감싼다. 물미 자리에 불씨 심장, 뿔 끝에서 불꽃, 물미 아래 끊어진 사슬"""
    d = Design("lance", "lance_transcend_lv0", "창")
    v = d.vox
    haft(v, -20, 25, bands=(-20, -7, 6, 15), cord=(-6, 6), heat=(16, 25))
    hs = [2, 3, 3, 4, 4, 4, 4, 4, 4, 4, 3, 3, 3, 3, 2, 2, 2, 2, 1, 1, 1, 1]
    for i, h in enumerate(hs):
        blade_sym_row(v, 28 + i, h, core=1, obs=1 if h >= 3 else 0, t=1.0)
    crack(v, 36, -1, 2)
    crack(v, 40, 0, 2, dz=1)
    art = [
        "H.......",
        "N.......",
        "NN......",
        "NR......",
        ".NN.....",
        ".NR.....",
        "..NN....",
        "..NNN...",
        "...BBBBB",
        "....BBBB",
        ".....BBB",
    ]
    horns(v, 35, -8, art, t=0.75, tb=1.25)
    horns(v, 35, 0, art, flip=True, t=0.75, tb=1.25)
    v.rect(25, 26, -2, 2, 1.25, M_IRON)
    gem(d, 26.5, 0.0, 1.9, 1.8)
    flame(d, 34, -11, 4, 6, 2.2, -0.15, cross=3)
    flame(d, 34, 7, 4, 6, 5.0, 0.15, cross=3)
    chain(v, 24, -3, 2)
    v.put(25, -3, 0.75, M_IRON)
    butt_spike(v, -20)
    d.fp_scale = 0.6
    return d


# ---- 낫


def scythe():
    """낫 — 자루 머리에서 앞으로 뻗어 아래로 휘는 큰 초승달 날. 바깥 (위) 은 검은 등과 가시 · 불꽃, 안쪽 (아래) 이 벼린 날. 뒤 갈고리에 자물쇠가 사슬로 매달림"""
    d = Design("scythe", "scythe_transcend_lv0", "낫")
    v = d.vox
    haft(v, -25, 34, bands=(-25, -8, 7, 17, 27), cord=(-7, 7), heat=(18, 27))
    tops = {}
    for u in range(0, 31):
        z = -2 - u
        top = 42 - int(round(0.0245 * u * u))
        w = max(1 if u >= 29 else 2, int(round(9.0 - 7.4 * (u / 30.0) ** 1.5)))
        tops[z] = top
        for y in range(top - w, top):
            i, j = top - 1 - y, y - (top - w)
            if w == 1:
                v.put(y, z, 0.25, M_HOT, 1)
            elif j == 0:
                v.put(y, z, 0.25, M_HOT)
            elif i < (3 if w >= 7 else 2) and i < w - 1:
                v.put(y, z, 1.0 if i else 0.75, M_OBS)
            elif i == (3 if w >= 7 else 2) and w >= 5:
                v.put(y, z, 0.5, M_LAVA)
            else:
                v.put(y, z, 0.75 if j > 1 else 0.5, M_CRIM, j - 1)
    crack(v, 37, -9, 4)
    crack(v, 31, -18, 3)
    for z, n in ((-8, 3), (-14, 3), (-20, 2)):
        fin(v, tops[z], z, n, dz=1)
    # 자루 머리 · 꼭대기 가시 · 뒤 갈고리
    v.rect(33, 42, -2, 2, 1.5, M_OBS)
    v.rect(33, 34, -2, 2, 1.75, M_IRON)
    v.rect(41, 42, -2, 2, 1.75, M_IRON)
    v.rect(42, 44, -1, 1, 0.75, M_OBS)
    v.put(44, -1, 0.5, M_OBS)
    v.put(45, -1, 0.25, M_HOT, 1)
    fin(v, 36, 2, 3, t=0.75)
    v.rect(35, 37, 2, 4, 0.75, M_OBS)
    gem(d, 37.5, 0.0, 2.2, 2.0)
    flame(d, 42, -12, 7, 9, 0.9, 0.2, cross=4)
    flame(d, 38, -19, 6, 8, 3.3, 0.2, cross=3)
    flame(d, 32, -25, 4, 6, 5.6, 0.15)
    v.put(34, 4, 0.5, M_IRON)
    y = 33
    chain(v, y, 4, 2, broken=False)
    v.stamp(y - 6, 2, ["GGGG", "IKKI", "IKKI", ".II."], {"I": (M_IRON, 1.0), "G": (M_GOLD, 1.25), "K": (M_EMBER, 1.0)})
    butt_spike(v, -25)
    d.fp_scale = 0.62
    return d


# ---- 망치


def hammer():
    """망치 — 머리가 통째로 봉인된 화로: 흑요석 덩이를 쇠 테가 두르고, 옆면 한가운데 열쇠 구멍에서 용암이 비친다. 두 타격면은 마그마 판, 꼭대기 뿔 사이로 불꽃"""
    d = Design("hammer", "hammer_transcend_lv0", "망치")
    v = d.vox
    haft(v, -15, 6, bands=(-15, -5, 4), cord=(-4, 4), heat=(-13, -6))
    T = 3.5
    v.rect(6, 17, -7, 7, T, M_OBS)
    v.rect(7, 16, -8, -6, T - 0.25, M_MAGMA)
    v.rect(7, 16, 6, 8, T - 0.25, M_MAGMA)
    for z0 in (-6, 5):
        v.rect(6, 17, z0, z0 + 1, T + 0.25, M_IRON)
    v.rect(6, 7, -6, 6, T + 0.25, M_IRON)
    v.rect(16, 17, -6, 6, T + 0.25, M_IRON)
    for y, z in ((6, -6), (6, 5), (16, -6), (16, 5)):
        v.put(y, z, T + 0.5, M_GOLD)
    # 옆면: 화로의 창살 — 쇠 살 사이로 용암이 비친다 (홈). 그 위에 금 못 한 줄
    v.cut(9, 14, -4, 4, T - 0.75)
    v.rect(9, 14, -4, 4, T - 0.75, M_LAVA, 1)
    for z in (-2, 1):
        v.rect(9, 14, z, z + 1, T, M_IRON)
    v.rect(8, 9, -4, 4, T + 0.25, M_IRON)
    v.rect(14, 15, -4, 4, T + 0.25, M_IRON)
    for z in (-4, -1, 0, 3):
        v.put(15, z, T + 0.25, M_GOLD)
    # 꼭대기: 뿔 셋 + 불꽃
    fin(v, 17, -5, 3, dz=-1, t=1.0)
    fin(v, 17, 4, 3, dz=1, t=1.0)
    v.rect(17, 20, -1, 1, 1.0, M_OBS)
    v.put(20, -1, 0.75, M_OBS)
    v.put(21, -1, 0.5, M_HOT, 1)
    flame(d, 17, -4, 3, 6, 1.3, 0.0, cross=5)
    flame(d, 17, 1, 3, 6, 3.9, 0.0, cross=5)
    chain(v, padlock(v, -16, 4), 0, 2)
    return d


# ---- 방패


def shield():
    """방패 — 봉인의 문: 쇠 테 안의 붉은 판에 뿔 초승달과 불씨 심장, 그 아래로 뻗는 용암 가지 (상처 입히는 가지). 위에는 뿔 셋과 불꽃"""
    d = Design("shield", "shield_transcend_lv0", "방패")
    d.icon_upright = True
    v = d.vox
    art = [
        "IIIIIIIIIIIIII",
        "IGCCCCCCCCCCGI",
        "ICCOCCCCCCOCCI",
        "ICCOCCCCCCOCCI",
        "ICCOOCCCCOOCCI",
        "ICCCOOCCOOCCCI",
        "ICCCCOOOOCCCCI",
        "ICCCCCLLCCCCCI",
        "ICCCCCLLCCCCCI",
        "IGCLCCLLCCLCGI",
        ".ICCLCLLCLCCI.",
        ".ICCCLLLLCCCI.",
        ".ICCCCLLCCCCI.",
        "..ICCCLLCCCI..",
        "..ICLCLLCLCI..",
        "..ICCLLLLCCI..",
        "...ICCLLCCI...",
        "...ICCLLCCI...",
        "....ICLLCI....",
        "....ICLLCI....",
        ".....ILLI.....",
        ".....ILLI.....",
        "......II......",
        "......II......",
    ]
    xb, xm, xf = 1.25, 1.75, 2.25
    back = {ch: {"mat": M_OBS, "x0": xb, "x1": xm} for ch in "IGCOL"}
    front = {"I": {"mat": M_IRON, "x0": xm, "x1": xf + 0.25}, "G": {"mat": M_GOLD, "x0": xm, "x1": xf + 0.5}, "C": {"mat": M_CRIM, "x0": xm, "x1": xf, "aux": 1},
             "O": {"mat": M_OBS, "x0": xm, "x1": xf + 0.5}, "L": {"mat": M_LAVA, "x0": xm, "x1": xf - 0.25}}
    v.stamp(11, -7, art, back)
    v.stamp(11, -7, art, front)
    # 위의 뿔 셋
    for z0, flip in ((-7, False), (5, True)):
        v.stamp(15, z0, ["H.", "N.", "NN", "NN"], {"H": {"mat": M_HOT, "x0": xb + 0.25, "x1": xf - 0.25, "aux": 1}, "N": {"mat": M_OBS, "x0": xb, "x1": xf}}, flip=flip)
    v.stamp(16, -1, ["H.", "NN", "NN", "NN", "NN"], {"H": {"mat": M_HOT, "x0": xb + 0.25, "x1": xf - 0.25, "aux": 1}, "N": {"mat": M_OBS, "x0": xb, "x1": xf + 0.25}})
    gem(d, 7.5, 0.0, 2.3, 0.9, x=xf)
    for z0, sd in ((-5, 1.1), (2, 3.7)):
        flame(d, 12, z0, 3, 5, sd, 0.0, x=(xb + xf) / 2)
    # 뒤: 손잡이
    v.rect(-3, 3, -1, 1, 0.0, M_HIDE, x0=-0.5, x1=0.5)
    for y in (-4, 3):
        v.rect(y, y + 1, -1, 1, 0.0, M_IRON, x0=-0.5, x1=xb)
    d.fp_scale = 0.82
    return d


# ---- 활


def bow():
    """활 — 칼날 가시가 돋은 검은 두 팔. 팔 안쪽은 붉게 달아오르고 시위는 가는 불빛, 줌통 앞에 불씨 심장, 팔 끝에서 불꽃"""
    d = Design("bow", "bow_transcend_lv0", "활")
    d.icon_upright = True
    v = d.vox
    limb = {4: (-4, -1), 5: (-4, -1), 6: (-5, -2), 7: (-5, -2), 8: (-6, -3), 9: (-6, -3), 10: (-6, -3), 11: (-6, -3), 12: (-5, -2), 13: (-5, -2),
            14: (-4, -1), 15: (-3, 0), 16: (-2, 1), 17: (-1, 2), 18: (0, 3), 19: (2, 5), 20: (4, 6)}
    for sg in (1, -1):
        def yy(y):
            return y if sg > 0 else -1 - y
        for y, (za, zb) in limb.items():
            for z in range(za, zb):
                if y >= 20:
                    v.put(yy(y), z, 0.25, M_HOT, 1)
                elif z == zb - 1:
                    v.put(yy(y), z, 0.5, M_CRIM, 0)
                else:
                    v.put(yy(y), z, 0.75 if z > za else 0.5, M_OBS)
            if 7 <= y <= 12:  # 팔 바깥의 벼린 날
                v.put(yy(y), za - 1, 0.25, M_HOT)
        # 바깥 (-z) 으로 돋은 칼날 가시: 날의 위아래 끝
        for y0, z0 in ((13, -7), (5, -6)):
            v.put(yy(y0), z0, 0.5, M_OBS)
            v.put(yy(y0 + 1), z0, 0.5, M_OBS)
            v.put(yy(y0 + 1), z0 - 1, 0.5, M_OBS)
            v.put(yy(y0 + 2), z0 - 1, 0.25, M_HOT, 1)
    d.box(-0.1, 0.1, -19.0, 19.0, 6.3, 6.65, m_string, 15, name="string", faces=("west", "east", "north", "south"))
    # 줌통
    for y in range(-4, 4):
        v.rect(y, y + 1, -3, -1, 0.75, M_CORD if y % 3 == 0 else M_HIDE)
    v.rect(3, 4, -4, 0, 1.0, M_IRON)
    v.rect(-4, -3, -4, 0, 1.0, M_IRON)
    v.rect(-2, 2, -5, -3, 1.0, M_OBS)
    gem(d, 0.0, -4.6, 1.8, 1.5)
    flame(d, 19, 4, 4, 6, 3.0, 0.15, cross=3)
    return d


# ---- 완드


def claws_x(v, rows, z0=-1, z1=1):
    """앞 · 뒤 (x 쪽) 로 벌어지는 발톱: rows = [(y, x0, x1)] — 양쪽 (±x) 에 대칭으로"""
    for y, a, b in rows:
        v.rect(y, y + 1, z0, z1, 0.0, M_OBS, x0=a, x1=b)
        v.rect(y, y + 1, z0, z1, 0.0, M_OBS, x0=-b, x1=-a)


def wand():
    """완드 — 아홉 자물쇠의 열쇠: 머리는 모서리를 딴 검은 쇠 틀 (열쇠 손잡이) 안에 불씨 심장이 떠 있고 그 위로 불꽃, 자루 아래쪽에 달아오른 열쇠 이 둘"""
    d = Design("wand", "staff_transcend_lv0", "완드")
    v = d.vox
    haft(v, -16, 28, bands=(-16, -6, 5, 17), cord=(-5, 5), heat=(18, 28))
    for y0 in (-14, -10):
        v.rect(y0, y0 + 2, -5, -1, 0.5, M_OBS)
        v.rect(y0, y0 + 2, -6, -5, 0.25, M_HOT)
    v.rect(-15, -9, -2, -1, 0.75, M_IRON)
    horns(v, 40, -5, [
        "H........H",
        "N...HH...N",
        "N.NNNNNN.N",
        "NNN....NNN",
        "NN......NN",
        "NR......RN",
        "NR......RN",
        "NR......RN",
        "NN......NN",
        "NNN....NNN",
        "..NNNNNN..",
        "...BBBB...",
        "...GGGG...",
    ], t=1.0, tb=1.25)
    claws_x(v, [(32, 1.0, 1.75), (33, 1.0, 1.75), (36, 1.0, 1.75), (37, 1.0, 1.75)], z0=-5, z1=-4)
    claws_x(v, [(32, 1.0, 1.75), (33, 1.0, 1.75), (36, 1.0, 1.75), (37, 1.0, 1.75)], z0=4, z1=5)
    gem(d, 34.5, 0.0, 2.7, 1.8)
    flame(d, 38, -3, 6, 9, 0.7, 0.0, cross=6)
    v.put(30, 4, 0.75, M_IRON)
    chain(v, 29, 4, 2)
    butt_spike(v, -16)
    d.fp_scale = 0.72
    return d


# ---- 홀


def scepter():
    """홀 — 큰 초승달 뿔 한 쌍 사이에 떠 있는 종말의 불씨. 앞뒤로도 발톱이 감싸고, 위에는 검은 조각이 떠 있다. 뿔 밑동에 끊어진 사슬"""
    d = Design("scepter", "scepter_transcend_lv0", "홀")
    v = d.vox
    haft(v, -21, 26, bands=(-21, -8, 7, 17), cord=(-7, 7), heat=(18, 26))
    v.rect(26, 27, -2, 2, 1.25, M_IRON)
    v.rect(27, 28, -3, 3, 1.5, M_GOLD)
    art = [
        "..H.....",
        "..N.....",
        ".NN.....",
        ".NN.....",
        "NNR.....",
        "NNR.....",
        "NNR.....",
        "NNR.....",
        "NNR.....",
        "NNR.....",
        ".NNR....",
        ".NNNR...",
        "..NNNN..",
        "...BBBBB",
        "....BBBB",
    ]
    horns(v, 43, -8, art, t=1.0, tb=1.5)
    horns(v, 43, 0, art, flip=True, t=1.0, tb=1.5)
    claws_x(v, [(30, 1.5, 2.5), (31, 2.0, 3.0), (32, 2.5, 3.25), (33, 2.5, 3.25), (34, 2.5, 3.25), (35, 2.5, 3.25)])
    gem(d, 36.5, 0.0, 3.5, 2.3)
    for (y, z, x, r) in ((44.5, 0.0, 0.0, 1.3), (41.0, -3.2, 1.6, 0.8), (42.5, 3.4, -1.4, 0.8)):
        s_ = r / math.sqrt(2)
        d.box(x - 0.45, x + 0.45, y - s_, y + s_, z - s_, z + s_, m_gem, 15, rot=("x", 45.0, (x, y, z)), name="shard")
    flame(d, 40, -2, 4, 5, 2.6, 0.0, cross=4)
    v.put(28, -4, 0.75, M_IRON)
    chain(v, 27, -4, 3)
    butt_spike(v, -21)
    d.fp_scale = 0.6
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

