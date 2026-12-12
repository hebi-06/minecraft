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
ATLAS_SIZES = [(64, 64), (128, 64), (128, 128), (256, 128), (256, 256), (512, 256), (512, 512)]
FACES = ("north", "south", "west", "east", "up", "down")
FACE_AXIS = {"west": (0, -1), "east": (0, 1), "down": (1, -1), "up": (1, 1), "north": (2, -1), "south": (2, 1)}
ICON = 32
EDGE = (10, 8, 11, 255)  # 아이콘 테두리

CS = 0.5  # 옆얼굴 (y, z) 한 칸 = 디자인 0.5 = 그림 한 칸 (3판은 1 — 사용자 "블록 방식, 픽셀을 더 촘촘히")
XS = 0.125  # 두께 (x) 한 칸
GX, GY, GZ = 192, 352, 256  # 칸 판 크기: x ±12 · y -64 ~ 112 · z ±64 (디자인 단위)
OX, OY, OZ = GX // 2, 128, GZ // 2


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
        self.uy = (self.y + 0.5) * CS  # 디자인 좌표
        self.uz = (self.z + 0.5) * CS
        self.face = face
        self.frame = frame
        self.n = len(ix)
        self.flat = face in ("west", "east")
        self.xq = ix - OX  # 두께 칸 번호 (XS 단위)
        self.aux = vox.a[ix, iy, iz].astype(np.int64)

    def open(self, dy, dz):
        """같은 두께 층에서 그쪽 이웃 칸이 비었나 (윤곽 · 단이 지는 곳)"""
        return self.vox.m[self.ix, self.iy + dy, self.iz + dz] == 0

    def relief(self):
        """옆얼굴의 명암: +1 = 위 · 날 쪽 (-z) 모서리 (빛을 받음), -1 = 아래 · 등 쪽 (+z) 모서리, 0 = 안쪽 · 양쪽이 다 열린 가는 줄"""
        if not self.flat:
            return {"up": 1, "north": 0, "south": -1, "down": -2}[self.face] * np.ones(self.n, np.int64)
        hi = self.open(1, 0) | self.open(0, -1)
        lo = self.open(-1, 0) | self.open(0, 1)
        return hi.astype(np.int64) - lo.astype(np.int64)

    def relief2(self):
        """두 칸 깊이의 명암 (판의 모서리를 깎은 듯): +2 = 빛 받는 모서리 줄 · +1 = 그 안쪽 한 줄 · -1 = 어두운 쪽 안쪽 한 줄 · -2 = 어두운 모서리 줄"""
        if not self.flat:
            return {"up": 1, "north": 0, "south": -1, "down": -2}[self.face] * np.ones(self.n, np.int64)
        hi1 = self.open(1, 0) | self.open(0, -1)
        lo1 = self.open(-1, 0) | self.open(0, 1)
        hi2 = self.open(2, 0) | self.open(0, -2)
        lo2 = self.open(-2, 0) | self.open(0, 2)
        out = np.zeros(self.n, np.int64)
        out[hi2 & ~lo2] = 1
        out[lo2 & ~hi2] = -1
        out[hi1 & ~lo1] = 2
        out[lo1 & ~hi1] = -2
        out[hi1 & lo1] = 0
        return out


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

    def clear(self, y, z, x0, x1):
        """칸 (y, z) 의 두께 구간 x0 ~ x1 을 비움"""
        i0, i1 = self._slots(0.0, 0.0, x0, x1)
        self.m[i0:i1, OY + y, OZ + z] = 0
        self.a[i0:i1, OY + y, OZ + z] = 0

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
                    lo = [(x0 - OX) * XS, (y0 - OY) * CS, (z0 - OZ) * CS]
                    hi = [(x1 - OX) * XS, (y1 - OY) * CS, (z1 - OZ) * CS]
                    attrs = {"faces": faces, "static": not anim[x0:x1, y0:y1, z0:z1].any()}
                    if al:
                        attrs["alpha"] = True
                    parts.append(Part(lo, hi, None, self.shade, int(em), "v", attrs))
        return parts

    def shade(self, ctx):
        """상자의 면 → 칸마다 그 칸 재질의 색"""
        axis, sign = FACE_AXIS[ctx.face]
        Q = ctx.P.copy()
        Q[:, axis] -= sign * (XS / 2 if axis == 0 else CS / 2)
        ix = np.floor(Q[:, 0] / XS + 1e-6).astype(np.int64) + OX
        iy = np.floor(Q[:, 1] / CS + 1e-6).astype(np.int64) + OY
        iz = np.floor(Q[:, 2] / CS + 1e-6).astype(np.int64) + OZ
        mid = self.m[ix, iy, iz]
        out = np.zeros((ctx.n, 4))
        for i in np.unique(mid):
            if i == 0:
                continue
            sel = mid == i
            out[sel] = self.mats[i].fn(Cells(self, ix[sel], iy[sel], iz[sel], ctx.face, ctx.frame))
        return out


def _greedy(mask):
    """찬 칸들을 겹치지 않는 상자로: 두께 (x) 를 먼저 늘리고, 길이 (y) → 폭 (z) 와 폭 → 길이 가운데 더 큰 쪽"""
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
        ya = y + 1
        while ya < GY and mask[x:x1, ya, z].all():
            ya += 1
        za = z + 1
        while za < GZ and mask[x:x1, y:ya, za].all():
            za += 1
        zb = z + 1
        while zb < GZ and mask[x:x1, y, zb].all():
            zb += 1
        yb = y + 1
        while yb < GY and mask[x:x1, yb, z:zb].all():
            yb += 1
        y1, z1 = (ya, za) if (ya - y) * (za - z) >= (yb - y) * (zb - z) else (yb, zb)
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
IRON = _hx("#121016", "#25212b", "#3d3846", "#625b6e", "#8b8496")  # 쇠 (띠 · 테)
CRIM = _hx("#240206", "#4c050c", "#7c0b14", "#ac141c", "#d62426", "#f43c30", "#ff6a44")  # 달아오른 검신: 검붉음 → 진홍 → 밝은 불빛
LAVA = _hx("#5e0810", "#a8121c", "#e22a28", "#ff5230", "#ff8a2e", "#ffc24e", "#fff0b8")  # 용암 · 불씨: 검붉음 → 붉음 → 주홍 → 주황 → 호박 → 흰빛 (붉은 쪽이 넓다 — 그람의 주황 불과 다르게)
GOLD = _hx("#3e2608", "#7a4e12", "#b9852a", "#e8bc54", "#ffe69a")  # 낡은 금 (테 · 못)
HIDE = _hx("#0e0808", "#1c0f0d", "#2e1712", "#44211a", "#5c3024")  # 그을린 가죽
BLACK = OBS[0]


def _rgba(rgb, alpha=255.0):
    out = np.empty((len(rgb), 4))
    out[:, :3] = rgb
    out[:, 3] = alpha
    return out


def _wave(c, lam=20.0, shift=0.0):
    """끝 (+y) 쪽으로 흐르는 물결 -1 ~ 1 (lam = 물결 길이 — 디자인 단위, 한 바퀴 = FRAMES 장)"""
    return np.sin(2 * math.pi * (c.frame / FRAMES - c.uy / lam + shift))


def _sheen(c, width=3):
    """끝 쪽으로 비스듬히 지나가는 윤 (한 바퀴에 48칸 — 한 장에 4칸)"""
    return ((c.y + 2 * c.z - 4 * c.frame) % 48) < width


def ramp(name, cols, emit=0, base=2, deep=True):
    """명암 단 재질: 옆얼굴은 이웃이 빈 쪽으로 밝음 · 어두움 (deep = 두 칸 깊이로 — 모서리를 깎은 판처럼), 두께 면은 방향마다 한 단"""
    cols = np.asarray(cols, float)

    def fn(c):
        idx = np.full(c.n, base) + (c.relief2() if deep else c.relief())
        return _rgba(cols[np.clip(idx, 0, len(cols) - 1)])

    return Mat(name, fn, emit)


def _crimson(c):
    # aux = 띠 (0 = 날 바로 안쪽의 가장 밝은 띠 … 4 = 등 쪽의 가장 어두운 띠). 비스듬한 윤이 끝 쪽으로 지나감
    idx = 5 - np.minimum(c.aux, 4) + _sheen(c)
    if c.flat:
        idx = idx - c.open(-1, 0) + (c.open(1, 0) & ~c.open(-1, 0))
    else:
        idx = idx + {"up": 0, "north": 0, "south": -1, "down": -1}[c.face]
    return _rgba(CRIM[np.clip(idx, 0, 6)])


def _hot(c):
    # 벼린 날 · 가시 끝: 가장 뜨거운 곳 (윤이 지날 때 한 단 더 — aux = 덤)
    return _rgba(LAVA[np.clip(3 + _sheen(c, 5) + c.aux, 0, 6)])


def _lava_level(y, z, frame, salt=0):
    """흐르는 용암 얼룩 0 ~ 1: 끝 (+y) 쪽으로 한 장에 두 칸 (주기 = 2 FRAMES 칸)"""
    n = 2 * FRAMES
    ph = (y - 2 * frame) % n

    def h(a, b):
        return cell_hash(a % n, b, salt + 31)

    return 0.4 * h(ph, z) + 0.2 * (h(ph + 1, z) + h(ph - 1, z)) + 0.1 * (h(ph, z + 1) + h(ph, z - 1))


def _lava(c):
    # aux = 뜨거움 덤 (0 ~ 3)
    v = _lava_level(c.y, c.z, c.frame) + 0.16 * _wave(c, 6.0)
    idx = 2 + np.searchsorted(np.array([0.46, 0.66]), v) + c.aux
    if not c.flat:
        idx = idx - 1
    return _rgba(LAVA[np.clip(idx, 0, 6)])


def _ember(c):
    # 불씨 점: 제자리에서 맥동 (aux = 박자 어긋남)
    k = np.sin(2 * math.pi * (c.frame / FRAMES + c.aux / 8.0))
    return _rgba(LAVA[np.clip(3 + (k > -0.3).astype(np.int64) + (k > 0.6), 0, 6)])


def _magma(c):
    # 마그마 판 (망치의 타격면): 검붉은 껍질 사이로 용암 금 — 금은 맥동
    q = c.xq // 4 if not c.flat else np.zeros(c.n, np.int64)
    a, b = (c.y, c.z) if c.flat else ((c.y, q) if c.face in ("north", "south") else (c.z, q))
    h = cell_hash(a // 2, (b // 2) * 13 + 5, 17)
    k = math.sin(2 * math.pi * c.frame / FRAMES)
    hotidx = 3 + (h < 0.12).astype(np.int64) + (1 if k > 0.2 else 0)
    crust = np.where(h > 0.78, 2, 1)
    out = np.where((h < 0.34)[:, None], LAVA[np.clip(hotidx, 0, 6)], CRIM[crust])
    return _rgba(out)


def _wrap(c):
    # 손잡이 감개: 비스듬히 감은 가죽 띠 (두 칸마다 골) + 드문드문 붉은 끈
    k = (c.y + c.z) % 4
    idx = np.where(k == 0, 1, np.where(k == 1, 3, 2))
    if c.flat:
        idx = idx - c.open(0, 1) + c.open(0, -1)
    out = HIDE[np.clip(idx, 0, 4)]
    cord = ((c.y - c.z) % 12) < 2
    out = np.where(cord[:, None], CRIM[np.clip(idx + 1, 0, 6)], out)
    return _rgba(out)


M_OBS = ramp("obsidian", OBS)
M_DARK = ramp("dark", OBS, base=1)
M_IRON = ramp("iron", IRON)
M_GOLD = ramp("gold", GOLD)
M_HIDE = Mat("wrap", _wrap)
M_CRIM = Mat("crimson", _crimson, emit=7, anim=True)
M_HOT = Mat("hot", _hot, emit=12, anim=True)
M_LAVA = Mat("lava", _lava, emit=15, anim=True)
M_EMBER = Mat("ember", _ember, emit=15, anim=True)
M_MAGMA = Mat("magma", _magma, emit=11, anim=True)


# ---- 따로 놓는 상자의 재질 (Ctx)


def m_gem(ctx):
    """불씨 보석 (45° 돌린 상자): 테는 붉고 안쪽으로 갈수록 주황 — 맥동 (가운데 흰빛은 밝아질 때만)"""
    k = math.sin(2 * math.pi * ctx.frame / FRAMES)
    # 가장자리에서 센 칸 수: 0 = 테 (주홍) · 1 = 호박빛 · 2 이상 = 가운데 (흰빛은 맥동할 때만)
    ring = np.minimum(np.minimum(ctx.ii, ctx.tw - 1 - ctx.ii), np.minimum(ctx.jj, ctx.th - 1 - ctx.jj))
    idx = 2 + np.minimum(ring, 2) + (1 if k > 0.3 else 0) - (1 if k < -0.5 else 0)
    idx = np.where((ring >= 3) & (k > 0.3), 6, np.minimum(idx, 5))
    if ctx.tw < 3 or ctx.th < 3:
        idx = np.full(ctx.n, 3 + (1 if k > 0.3 else 0))
    return _rgba(LAVA[np.clip(idx, 0, 6)])


def m_string(ctx):
    """활시위: 가는 불빛 줄 — 끝에서 끝으로 흐름"""
    k = np.sin(2 * math.pi * (ctx.frame / FRAMES - ctx.P[:, 1] / 9.0))
    return _rgba(LAVA[np.clip(3 + (k > 0.0).astype(np.int64) + (k > 0.8), 0, 6)])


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
        dens = p.attrs.get("D", 1.0 / CS)
        for face in p.attrs.get("faces", FACES):
            du, dv = face_dims(p, face)
            rects.append((max(1, min(240, int(math.ceil(du * dens - 0.26)))), max(1, min(240, int(math.ceil(dv * dens - 0.26))))))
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




# ------------------------------------------------------------ 디자인 (좌표: 길이 = 디자인 단위, 칸 = CS)


def U(x):
    """디자인 길이 → 칸 수"""
    return int(round(x / CS))


def _inside(poly, Y, Z):
    """점들이 다각형 [(y, z)] 안인가 (짝홀 규칙)"""
    inside = np.zeros(Y.shape, bool)
    n = len(poly)
    for i in range(n):
        y0, z0 = poly[i]
        y1, z1 = poly[(i + 1) % n]
        if y0 == y1:
            continue
        cross = (y0 > Y) != (y1 > Y)
        zc = z0 + (Y - y0) * (z1 - z0) / (y1 - y0)
        inside ^= cross & (Z < zc)
    return inside


def raster(poly):
    """다각형 (디자인 좌표) 안에 가운데가 드는 칸들 [(cy, cz)]"""
    ys = [p[0] for p in poly]
    zs = [p[1] for p in poly]
    cy, cz = np.meshgrid(np.arange(math.floor(min(ys) / CS), math.ceil(max(ys) / CS)), np.arange(math.floor(min(zs) / CS), math.ceil(max(zs) / CS)), indexing="ij")
    m = _inside(poly, (cy + 0.5) * CS, (cz + 0.5) * CS)
    return list(zip(cy[m].tolist(), cz[m].tolist()))


def main_part(cells):
    """가장 큰 덩어리만 (여덟 방향으로 이어진 칸들) — 뾰족한 끝에서 떨어져 나온 낱 칸을 버림"""
    left = set(cells)
    best = []
    while left:
        seed = left.pop()
        comp, todo = [seed], [seed]
        while todo:
            y, z = todo.pop()
            for dy in (-1, 0, 1):
                for dz in (-1, 0, 1):
                    c = (y + dy, z + dz)
                    if c in left:
                        left.discard(c)
                        comp.append(c)
                        todo.append(c)
        if len(comp) > len(best):
            best = comp
    return sorted(best)


def spans(cells, by=0):
    """줄마다 (by = 0: cy 줄의 cz 들 · 1: cz 줄의 cy 들) 차례로"""
    out = {}
    for c in cells:
        out.setdefault(c[by], []).append(c[1 - by])
    return {k: sorted(vs) for k, vs in sorted(out.items())}


def fill(v, poly, t, mat, aux=0, **kw):
    cells = main_part(raster(poly))
    for y, z in cells:
        v.put(y, z, t, mat, aux, **kw)
    return cells


def gem(d, y, z, r, t, name="heart", x=0.0):
    """불씨 보석: (y, z) 평면에서 45° 돌린 네모 (가운데에서 꼭짓점까지 r) · 두께 2t (가운데 x)"""
    s = r / math.sqrt(2)
    d.box(x - t, x + t, y - s, y + s, z - s, z + s, m_gem, 15, rot=("x", 45.0, (x, y, z)), name=name, D=3.2)


def blade1(v, poly, ts=0.75, seam=True, groove=True, by=0):
    """외날 (다각형): 줄마다 날 (-z) → 등 (+z) — 벼린 날 한 칸 · 진홍 검신 (날 쪽이 밝고 등 쪽으로 식음 · 두께가 한 단씩 오름) ·
    용암 심 한 칸 (홈) · 흑요석 등. groove = 심 옆에 한 칸 깊은 골 (피홈). by = 1 이면 세로줄마다 날 (아래) → 등 (위) — 낫처럼 누운 날"""
    for a, bs in spans(raster(poly), by).items():
        w = len(bs)
        ns = 3 if w >= 9 else 2 if w >= 6 else 1 if w >= 3 else 0
        nc = w - 1 - ns - (1 if seam and w >= 5 else 0)
        for j, b in enumerate(bs):
            y, z = (a, b) if by == 0 else (b, a)
            i = w - 1 - j
            if w == 1:
                v.put(y, z, 0.125, M_HOT, 1)
            elif j == 0:
                v.put(y, z, 0.125, M_HOT)
            elif i < ns:
                v.put(y, z, ts if i or by else ts - 0.125, M_OBS)
            elif seam and w >= 5 and i == ns:
                v.put(y, z, ts - 0.375, M_LAVA)
            else:
                band = 0 if nc <= 1 else int(round(3.0 * (j - 1) / (nc - 1)))
                t = 0.25 if j == 1 else ts - 0.25
                if groove and nc >= 4 and j == nc:
                    band, t = 4, ts - 0.375
                v.put(y, z, t, M_CRIM, band)


def edge_blade(v, poly, ts=0.875, seam=8):
    """날이 -z 쪽인 넓은 날 (도끼): 줄마다 날에서 안쪽으로 — 벼린 날 한 칸 · 진홍 seam 칸 (두께가 한 단씩 오름) · 용암 심 한 칸 · 그 안쪽은 흑요석 볼"""
    for y, zs in spans(raster(poly)).items():
        w = len(zs)
        for j, z in enumerate(zs):
            if j == 0:
                v.put(y, z, 0.125, M_HOT, 1 if w == 1 else 0)
            elif j < seam and j < w - 2:
                v.put(y, z, 0.25 if j == 1 else ts - 0.25, M_CRIM, int(round(3.0 * (j - 1) / max(1, seam - 2))))
            elif j == seam and j < w - 2:
                v.put(y, z, ts - 0.375, M_LAVA)
            else:
                v.put(y, z, ts, M_OBS)


def band_poly(pts, hw):
    """가운데 선 [(y, z)] 과 반폭들 → 띠 모양 다각형"""
    pts = [np.array(p, float) for p in pts]
    left, right = [], []
    for i, p in enumerate(pts):
        u = np.zeros(2)
        if i > 0:
            e = p - pts[i - 1]
            u += e / np.linalg.norm(e)
        if i < len(pts) - 1:
            e = pts[i + 1] - p
            u += e / np.linalg.norm(e)
        u /= np.linalg.norm(u)
        n = np.array([-u[1], u[0]])
        left.append(tuple(p + n * hw[i]))
        right.append(tuple(p - n * hw[i]))
    return left + right[::-1]


def haft(v, y0, y1, bands=(), cord=None, heat=None, hw=1.0, t=0.75):
    """긴 자루 (검은 쇠 · 반폭 hw): bands = 금 테를 두를 높이들, cord = (ya, yb) 손이 쥐는 감개 구간, heat = (ya, yb) 머리 쪽에서 번져 내려온 불씨 점"""
    v.rect(U(y0), U(y1), U(-hw), U(hw), t, M_DARK)
    if cord:
        v.rect(U(cord[0]), U(cord[1]), U(-hw), U(hw), t, M_HIDE)
    if heat:
        for i, y in enumerate(range(U(heat[0]), U(heat[1]), 4)):
            v.paint(y, U(-hw) + 1 + (i % 2), M_EMBER, (i * 3) % 8)
    for y in bands:
        v.rect(U(y), U(y) + 2, U(-hw) - 1, U(hw) + 1, t + 0.125, M_IRON)
        v.rect(U(y), U(y) + 1, U(-hw) - 1, U(hw) + 1, t + 0.125, M_GOLD)


def spike_end(v, y, hw=1.0, n=3.5):
    """자루 아래 끝의 뾰족 (y 에서 아래로 n)"""
    thorn_ = fill(v, [(y, -hw - 0.25), (y, hw + 0.25), (y - n, 0.0)], 0.625, M_IRON)
    low = min(thorn_)
    v.put(low[0], low[1], 0.375, M_HOT, 1)


def blade2(v, poly, ts=0.875, zc=0.0, core=True):
    """양날 (다각형 · 가운데 zc): 줄마다 양쪽 벼린 날 한 칸씩 · 진홍 (날 쪽이 밝음) · 가운데는 흑요석 심과 그 속을 흐르는 용암 줄 (홈)"""
    c0 = U(zc)
    for y, zs in spans(raster(poly)).items():
        w = len(zs)
        half = w // 2
        nob = 2 if half >= 7 else 1 if half >= 4 else 0
        lava = 1 if core and half >= 3 else 0
        nc = half - 1 - lava - nob
        for z in zs:
            j = min(z - zs[0], zs[-1] - z)
            dc = (z - c0) if z >= c0 else (c0 - 1 - z)
            if w <= 2:
                v.put(y, z, 0.125, M_HOT, 1)
            elif j == 0:
                v.put(y, z, 0.125, M_HOT)
            elif lava and dc == 0:
                v.put(y, z, ts - 0.375, M_LAVA)
            elif dc < lava + nob:
                v.put(y, z, ts if dc < lava + nob - 1 or nob == 1 else ts - 0.125, M_OBS)
            else:
                band = 0 if nc <= 1 else int(round(3.0 * (j - 1) / (nc - 1)))
                v.put(y, z, 0.25 if j == 1 else ts - 0.25, M_CRIM, band)


def mirror(poly):
    """z 를 뒤집은 다각형 (가운데 z = 0)"""
    return [(y, -z) for y, z in poly]


def sym(half):
    """한쪽 윤곽 [(y, 반폭)] (아래 → 위) → 좌우 대칭 다각형"""
    return [(y, -z) for y, z in half] + [(y, z) for y, z in reversed(half)]


def line_cells(a, b):
    """두 점 (디자인 좌표) 사이의 칸들"""
    (y0, z0), (y1, z1) = (a[0] / CS, a[1] / CS), (b[0] / CS, b[1] / CS)
    n = int(max(abs(y1 - y0), abs(z1 - z0)) * 2) + 1
    out = []
    for k in range(n + 1):
        c = (int(math.floor(y0 + (y1 - y0) * k / n)), int(math.floor(z0 + (z1 - z0) * k / n)))
        if not out or out[-1] != c:
            out.append(c)
    return out


def crack(v, a, b, notch=True):
    """깨진 금: a → b 로 가는 가는 용암 줄 (찬 칸만 물들임). 끝 (b) 이 윤곽에 닿으면 이가 빠짐"""
    cells = line_cells(a, b)
    for y, z in cells:
        if v.has(y, z):
            v.paint(y, z, M_LAVA, 1)
    if notch and cells:
        v.erase(*cells[-1])


def thorn(v, poly, t=0.375):
    """가시 (다각형 — 마지막 꼭짓점이 끝): 검은 쇠 · 끝 칸은 달아오름"""
    cells = fill(v, poly, t, M_OBS)
    ty, tz = poly[-1][0] / CS, poly[-1][1] / CS
    tip = min(cells, key=lambda c: (c[0] + 0.5 - ty) ** 2 + (c[1] + 0.5 - tz) ** 2)
    v.put(tip[0], tip[1], t - 0.125, M_HOT, 1)
    return cells


def fin(v, y0, y1, z0, dz, t=0.375):
    """등의 지느러미 가시: 밑변 (z0 · y0 ~ y1) 에서 끝 쪽 (+y) 으로 갈수록 dz 만큼 솟는 곧은 세모 — 위 모서리가 끝 (달아오름)"""
    return thorn(v, [(y0, z0), (y1, z0), (y1, z0 + dz)], t)


def horn(v, poly, inner, t=0.625, glow_from=None):
    """뿔 (다각형): 검은 쇠, 날을 보는 쪽 (inner = +1 · -1 : z 방향) 가장자리는 붉게 달아오름 (glow_from 높이부터), 끝은 달아오름"""
    cells = fill(v, poly, t, M_OBS)
    have = set(cells)
    for y, z in cells:
        if (y, z + inner) not in have and (glow_from is None or y >= U(glow_from)) and not v.has(y, z + inner):
            v.put(y, z, t - 0.125, M_CRIM, 1)
    top = max(cells)
    v.put(top[0], top[1], t - 0.25, M_HOT, 1)
    return cells


def grip(v, y0, y1, hw=1.0, t=0.625):
    """손잡이 (y0 ~ y1 · 반폭 hw): 비스듬히 감은 가죽 + 위아래 금 테"""
    v.rect(U(y0), U(y1), U(-hw), U(hw), t, M_HIDE)
    for ya in (y0, y1 - 0.5):
        v.rect(U(ya), U(ya) + 1, U(-hw) - 1, U(hw) + 1, t + 0.125, M_GOLD)


LOCKS = {
    "small": ["GGGGGGGG", ".IIIIII.", ".IIKKII.", ".IKKKKI.", ".IIKKII.", ".IIKKII.", "..IIII.."],
    "mid": ["GGGGGGGGGG", ".IIIIIIII.", ".IIIKKIII.", ".IIKKKKII.", ".IIKKKKII.", ".IIIKKIII.", ".IIIKKIII.", ".IIIIIIII.", "..IIIIII.."],
    "big": ["GGGGGGGGGGGG", ".IIIIIIIIII.", ".IIIIKKIIII.", ".IIIKKKKIII.", ".IIIKKKKIII.", ".IIIIKKIIII.", ".IIIIKKIIII.", ".IIIIKKIIII.", ".IIIIIIIIII.", "..IIIIIIII.."],
}


def padlock(v, cy, size="mid", t=1.0, cz=0):
    """자물쇠 (맨 위 줄 cy · 가운데 cz — 칸): 금 테 · 쇠 몸통 · 빛나는 열쇠 구멍. → 아래 끝 줄 (칸)"""
    art = LOCKS[size]
    v.stamp(cy, cz - len(art[0]) // 2, art, {"G": (M_GOLD, t + 0.125), "I": (M_IRON, t), "K": (M_EMBER, t - 0.125)})
    return cy - len(art) + 1


LINK = [".IIII.", "IIIIII", "II..II", "II..II", "II..II", "II..II", "IIIIII", ".IIII."]
LINK_CUT = [".IIII.", "IIIIII", "II..II", "II..II", "II..II", "II....", "II....", "......"]


def chain(v, cy, links=3, broken=True, cz=0):
    """아래로 늘어진 사슬 (맨 위 줄 cy · 가운데 cz — 칸): 앞에서 본 고리 (6 × 8칸 · 얇음) 와 옆에서 본 고리 (2 × 8칸 · 두꺼움) 가 번갈아 물린다.
    broken 이면 맨 아래 고리가 끊겨 끝이 달아오름. → 아래 끝 줄 (칸)"""
    y = cy
    for i in range(links):
        last = broken and i == links - 1
        if i % 2 == 0:
            v.stamp(y, cz - 3, LINK_CUT if last else LINK, {"I": (M_IRON, 0.25)})
            if last:
                v.rect(y - 6, y - 5, cz - 3, cz - 1, 0.25, M_HOT, 1)
                v.rect(y - 4, y - 3, cz + 1, cz + 3, 0.25, M_HOT, 1)
        else:
            v.rect(y - 7, y + 1, cz - 1, cz + 1, 0.75, M_IRON)
            if last:
                v.rect(y - 7, y - 6, cz - 1, cz + 1, 0.75, M_HOT, 1)
        y -= 6
    return y + 6 - 7


def guard(d, y, hw, r, t=1.0):
    """코등이 몸통 (y ~ y + 3 · 반폭 hw) + 금 테를 두른 불씨 보석 (반지름 r)"""
    v = d.vox
    fill(v, [(y, -hw + 1.0), (y, hw - 1.0), (y + 1.0, hw + 0.25), (y + 3.0, hw), (y + 3.0, -hw), (y + 1.0, -hw - 0.25)], t, M_OBS)
    fill(v, [(y + 1.5 - r - 0.7, 0.0), (y + 1.5, r + 0.65), (y + 1.5 + r + 0.7, 0.0), (y + 1.5, -r - 0.65)], t + 0.125, M_GOLD)
    gem(d, y + 1.5, 0.0, r, t + 0.4)


# ---- 검


def sword():
    """검 — 가늘고 긴 외날. 붉게 달아오른 검신과 검은 등 사이로 용암 심이 끝까지 흐르고, 등 밑동에 가시 둘. 치켜 올라간 날개 코등이 한가운데 불씨 보석,
    자루 끝에는 자물쇠와 끊어진 사슬"""
    d = Design("sword", "sword_transcend_lv0", "검")
    v = d.vox
    blade1(v, [(8.5, -3.25), (8.5, 2.0), (28.0, 1.85), (38.0, 1.45), (44.0, 0.8), (47.0, 0.3), (47.0, 0.05), (43.5, -0.9), (38.0, -2.0), (30.0, -2.9), (22.0, -3.1), (13.0, -2.9), (11.5, -3.25)])
    # 날 밑동의 이 빠진 자리 둘 (세모로 파임) · 깨진 금 둘 · 등의 불씨 점 셋
    for y0 in (12.0, 14.5):
        for y, z in raster([(y0, -3.4), (y0 + 1.6, -3.4), (y0 + 0.5, -2.2)]):
            v.erase(y, z)
    crack(v, (24.0, 0.2), (21.2, -3.0))
    crack(v, (34.5, 0.3), (32.4, -2.5))
    for i, y in enumerate((11.0, 16.0, 21.0)):
        v.paint(U(y), U(1.0), M_EMBER, i * 3)
    fin(v, 11.5, 16.0, 2.0, 2.25)
    fin(v, 18.0, 21.5, 2.0, 1.75)
    # 코등이: 몸통 + 날 쪽 (-z) 으로 길게 치켜 올라간 날개 + 등 쪽의 짧은 날개 + 아래로 뻗은 송곳니 둘 — 굽은 선 없이 곧은 변과 꺾임만
    guard(d, 5.5, 3.5, 1.75)
    horn(v, [(5.9, -3.0), (6.6, -6.6), (9.0, -8.2), (16.5, -9.0), (10.6, -6.4), (9.0, -5.2), (8.6, -3.0)], +1, glow_from=8.8)
    horn(v, [(5.9, 3.0), (6.6, 5.6), (8.4, 6.9), (13.5, 7.4), (9.8, 5.4), (8.8, 4.4), (8.6, 3.0)], -1, glow_from=8.8)
    fill(v, [(6.4, -2.8), (6.0, -5.4), (3.0, -6.2)], 0.5, M_OBS)
    fill(v, [(6.4, 2.8), (6.0, 4.8), (3.6, 5.4)], 0.5, M_OBS)
    grip(v, -7.5, 5.5)
    chain(v, padlock(v, U(-7.5) - 1) + 1, 3)
    d.fp_scale = 0.62
    d.icon_fat = 1.3
    return d


# ---- 마검


def greatsword():
    """마검 — 넓고 긴 양날 대검. 한가운데 검은 심 속으로 용암이 끝까지 흐르고 양쪽 날이 붉게 달아오른다. 날 밑동의 가시 둘, 양쪽으로 크게 치켜 올라간 날개 코등이"""
    d = Design("greatsword", "greatsword_transcend_lv0", "마검")
    v = d.vox
    blade2(v, sym([(10.0, 3.0), (12.0, 3.75), (30.0, 3.75), (37.0, 4.5), (41.5, 3.75), (46.5, 2.0), (51.0, 0.0)]), ts=1.0)
    crack(v, (26.0, -0.6), (23.4, -3.8))
    crack(v, (34.0, 0.6), (31.6, 4.2))
    crack(v, (41.0, -0.6), (39.6, -3.9))
    fin(v, 13.0, 17.5, 3.75, 2.5)
    fin(v, 13.0, 17.5, -3.75, -2.5)
    guard(d, 6.5, 4.0, 2.2, t=1.125)
    wing = [(6.9, -3.6), (7.6, -8.0), (10.4, -10.2), (19.5, -11.4), (12.4, -8.0), (10.4, -6.4), (9.8, -3.6)]
    horn(v, wing, +1, t=0.75, glow_from=10.0)
    horn(v, mirror(wing), -1, t=0.75, glow_from=10.0)
    fang = [(7.4, -3.2), (7.0, -6.4), (3.6, -7.6)]
    fill(v, fang, 0.625, M_OBS)
    fill(v, mirror(fang), 0.625, M_OBS)
    grip(v, -13.5, 6.5)
    chain(v, padlock(v, U(-13.5) - 1, "big", t=1.125) + 1, 3)
    d.fp_scale = 0.58
    return d


# ---- 단검


def dagger():
    """단검 — 끝이 앞으로 굽은 짧은 송곳니 (외날). 검은 등이 바깥으로 휘고 안쪽이 달아오른 날. 날 쪽으로 길게 치켜 올라간 날개 하나"""
    d = Design("dagger", "dagger_transcend_lv0", "단검")
    v = d.vox
    blade1(v, [(5.5, -2.5), (5.5, 1.75), (12.0, 1.6), (17.0, 0.9), (21.0, -0.5), (25.0, -3.0), (24.6, -3.25), (20.0, -2.9), (14.0, -2.9), (9.0, -2.75)])
    crack(v, (14.5, -0.2), (12.6, -2.8))
    v.paint(U(8.0), U(0.75), M_EMBER, 0)
    fin(v, 7.5, 10.5, 1.75, 1.5)
    guard(d, 2.75, 2.75, 1.35, t=0.875)
    horn(v, [(3.2, -2.4), (3.8, -5.2), (5.8, -6.6), (11.6, -7.2), (7.4, -5.0), (6.0, -4.0), (5.7, -2.4)], +1, t=0.5, glow_from=6.0)
    horn(v, [(3.2, 2.4), (3.8, 4.2), (5.2, 5.2), (8.8, 5.6), (6.6, 4.2), (5.9, 3.4), (5.7, 2.4)], -1, t=0.5, glow_from=6.0)
    grip(v, -6.0, 2.75)
    chain(v, padlock(v, U(-6.0) - 1, "small", t=0.875) + 1, 2)
    return d


# ---- 도끼


def axe():
    """도끼 — 각진 수염 도끼. 위 뿔에서 수염 끝까지 곧게 선 붉은 날, 검은 볼에는 용암 가지 무늬. 도끼눈의 불씨 보석, 꼭대기와 뒤로 날카로운 가시"""
    d = Design("axe", "axe_transcend_lv0", "도끼")
    v = d.vox
    haft(v, -24.0, 29.0, bands=(-24.0, -7.0, 6.0, 12.0), cord=(-6.0, 6.0), heat=(7.5, 12.0))
    edge_blade(v, [(27.5, -1.0), (34.0, -13.0), (30.5, -15.6), (22.0, -17.0), (15.0, -16.5), (9.5, -14.4), (12.5, -11.6), (17.5, -5.0), (17.5, -1.0)])
    crack(v, (29.5, -10.2), (27.2, -15.6))
    crack(v, (17.2, -10.6), (15.6, -15.8))
    for a, b in (((22.5, -2.6), (22.9, -6.0)), ((22.9, -6.0), (24.6, -9.4)), ((22.9, -6.0), (20.4, -8.4)), ((20.4, -8.4), (19.4, -10.8))):
        crack(v, a, b, notch=False)
    fill(v, [(18.0, -2.0), (18.0, 2.0), (19.0, 2.75), (26.0, 2.75), (27.0, 2.0), (27.0, -2.0), (26.0, -2.75), (19.0, -2.75)], 1.25, M_OBS)
    fill(v, [(19.6, 0.0), (22.5, 2.75), (25.4, 0.0), (22.5, -2.75)], 1.375, M_GOLD)
    gem(d, 22.5, 0.0, 2.1, 1.65)
    thorn(v, [(29.0, -1.0), (29.0, 1.0), (35.5, 0.0)], t=0.5)
    thorn(v, [(20.0, 2.6), (24.8, 2.6), (27.4, 9.0)], t=0.625)
    chain(v, padlock(v, U(-24.0) - 1, "small") + 1, 2)
    d.fp_scale = 0.66
    return d


# ---- 창


def lance():
    """창 — 가늘고 긴 잎 모양 양날. 날 밑동을 치켜 올라간 날개 한 쌍이 감싸고, 물미 자리에 불씨 보석"""
    d = Design("lance", "lance_transcend_lv0", "창")
    v = d.vox
    haft(v, -20.0, 25.0, bands=(-20.0, -7.0, 6.0, 15.0), cord=(-6.0, 6.0), heat=(16.5, 24.0))
    blade2(v, sym([(27.5, 1.0), (29.5, 2.25), (34.0, 2.5), (42.0, 1.75), (50.5, 0.0)]), ts=0.75)
    crack(v, (37.0, -0.5), (35.4, -2.3))
    guard(d, 24.5, 2.75, 1.35, t=1.0)
    wing = [(24.9, -2.2), (25.5, -5.0), (27.4, -6.4), (34.0, -7.0), (29.0, -4.8), (27.8, -3.8), (27.4, -2.2)]
    horn(v, wing, +1, t=0.5, glow_from=27.6)
    horn(v, mirror(wing), -1, t=0.5, glow_from=27.6)
    chain(v, U(24.5) - 1, 2, cz=U(-2.5))
    spike_end(v, -20.0)
    d.fp_scale = 0.6
    return d


# ---- 낫


def scythe():
    """낫 — 자루 머리에서 앞으로 뻗어 아래로 휘는 길고 날카로운 초승달 날. 바깥 (위) 은 검은 등과 작은 가시, 안쪽 (아래) 이 달아오른 날. 뒤로 솟은 가시"""
    d = Design("scythe", "scythe_transcend_lv0", "낫")
    v = d.vox
    haft(v, -25.0, 34.0, bands=(-25.0, -8.0, 7.0, 17.0, 27.0), cord=(-7.0, 7.0), heat=(18.5, 27.0))
    blade1(v, [(41.0, -1.0), (41.6, -8.0), (39.8, -16.0), (35.4, -23.0), (28.4, -28.8), (19.0, -32.5),
               (23.4, -28.4), (29.6, -22.0), (33.2, -15.0), (34.6, -8.0), (34.4, -1.0)], ts=0.875, by=1, groove=False)
    crack(v, (40.2, -10.0), (34.6, -12.4))
    crack(v, (35.8, -21.0), (31.2, -21.4))
    thorn(v, [(41.5, -5.0), (41.4, -8.4), (44.2, -5.4)])
    thorn(v, [(40.4, -12.4), (39.4, -15.6), (42.6, -13.4)])
    fill(v, [(33.5, -2.0), (33.5, 2.0), (34.5, 2.75), (41.5, 2.75), (42.5, 2.0), (42.5, -2.0), (41.5, -2.75), (34.5, -2.75)], 1.25, M_OBS)
    fill(v, [(35.1, 0.0), (38.0, 2.75), (40.9, 0.0), (38.0, -2.75)], 1.375, M_GOLD)
    gem(d, 38.0, 0.0, 2.1, 1.65)
    thorn(v, [(42.5, -1.0), (42.5, 1.0), (47.0, 0.0)], t=0.5)
    thorn(v, [(35.5, 2.6), (40.0, 2.6), (42.6, 8.4)], t=0.625)
    padlock(v, chain(v, U(38.0), 2, broken=False, cz=U(5.5)) + 1, "small", cz=U(5.5))
    spike_end(v, -25.0)
    d.fp_scale = 0.58
    return d


# ---- 망치


def hammer():
    """망치 — 모서리를 딴 흑요석 덩이. 옆면 한가운데 불씨 보석에서 네 모서리로 용암 금이 뻗고, 두 타격면은 달아오른 마그마 판"""
    d = Design("hammer", "hammer_transcend_lv0", "망치")
    v = d.vox
    haft(v, -15.0, 6.5, bands=(-15.0, -5.0, 4.5), cord=(-4.0, 4.0))
    T = 3.25
    fill(v, [(6.5, -6.0), (6.5, 6.0), (7.5, 7.0), (15.5, 7.0), (16.5, 6.0), (16.5, -6.0), (15.5, -7.0), (7.5, -7.0)], T, M_OBS)
    for z0 in (-7.0, 6.0):
        v.cut(U(8.0), U(15.0), U(z0), U(z0 + 1.0), T - 0.25)
        v.rect(U(8.0), U(15.0), U(z0), U(z0 + 1.0), T - 0.25, M_MAGMA)
    for z0 in (-5.5, 5.0):
        v.rect(U(6.5), U(16.5), U(z0), U(z0) + 1, T + 0.125, M_IRON)
    for y0 in (6.5, 16.0):
        v.rect(U(y0), U(y0) + 1, U(-5.5), U(5.5), T + 0.125, M_IRON)
    for y0 in (6.5, 16.0):
        for z0 in (-5.5, 5.0):
            v.put(U(y0), U(z0), T + 0.25, M_GOLD)
    for a, b in (((13.2, 1.7), (15.6, 4.6)), ((13.2, -1.7), (15.6, -4.6)), ((9.8, 1.7), (7.4, 4.6)), ((9.8, -1.7), (7.4, -4.6))):
        crack(v, a, b, notch=False)
    fill(v, [(8.2, 0.0), (11.5, 3.1), (14.8, 0.0), (11.5, -3.1)], T + 0.125, M_GOLD)
    gem(d, 11.5, 0.0, 2.4, T + 0.4)
    thorn(v, [(16.5, -1.25), (16.5, 1.25), (20.5, 0.0)], t=0.75)
    chain(v, padlock(v, U(-15.0) - 1) + 1, 2)
    return d


# ---- 방패


def shield():
    """방패 — 각진 연 모양 판. 검은 쇠 테 안의 붉은 판에 치켜 올라간 날개와 불씨 보석, 그 아래로 뻗는 용암 가지. 위에는 날카로운 가시 셋"""
    d = Design("shield", "shield_transcend_lv0", "방패")
    d.icon_upright = True
    v = d.vox
    xb, xm, xf = 1.25, 1.75, 2.25
    cells = set(raster([(11.0, -7.0), (11.0, 7.0), (2.0, 7.0), (-5.0, 5.0), (-13.0, 0.0), (-5.0, -5.0), (2.0, -7.0)]))
    for y, z in cells:
        v.put(y, z, 0.0, M_OBS, x0=xb, x1=xm)
        rim = any((y + dy, z + dz) not in cells for dy in (-2, -1, 0, 1, 2) for dz in (-2, -1, 0, 1, 2))
        near = any((y + dy, z + dz) not in cells for dy in (-3, 0, 3) for dz in (-3, 0, 3))
        if rim:
            v.put(y, z, 0.0, M_IRON, x0=xm, x1=xf + 0.125)
        else:
            v.put(y, z, 0.0, M_CRIM, 4 if near else 2, x0=xm, x1=xf)
    for y, z in ((10.0, -6.0), (10.0, 5.5), (2.0, -6.0), (2.0, 5.5)):
        v.put(U(y), U(z), 0.0, M_GOLD, x0=xm, x1=xf + 0.25)
    # 용암 가지: 가운데 줄기 + 위로 벌어지는 가지 세 쌍
    for a, b in (((3.0, -0.25), (-10.0, -0.25)), ((3.0, 0.25), (-10.0, 0.25))):
        for y, z in line_cells(a, b):
            if (y, z) in cells:
                v.clear(y, z, xm, xf + 0.5)
                v.put(y, z, 0.0, M_LAVA, 1, x0=xm, x1=xf - 0.125)
    for y0, n in ((0.0, 3.0), (-3.5, 2.4), (-7.0, 1.6)):
        for sg in (-1, 1):
            for y, z in line_cells((y0, sg * 0.5), (y0 + n * 0.8, sg * (0.5 + n))):
                if (y, z) in cells and not v.m[OX + int(round(xf / XS)), OY + y, OZ + z]:
                    v.clear(y, z, xm, xf + 0.5)
                    v.put(y, z, 0.0, M_LAVA, 0, x0=xm, x1=xf - 0.125)
    # 날개 문장 + 보석
    wing = [(4.4, -0.8), (4.9, -3.2), (6.2, -4.5), (9.4, -5.2), (7.0, -3.4), (6.3, -2.5), (6.2, -0.8)]
    for poly in (wing, mirror(wing)):
        for y, z in raster(poly):
            v.put(y, z, 0.0, M_OBS, x0=xm, x1=xf + 0.375)
    for y, z in raster([(3.6, 0.0), (6.0, 2.3), (8.4, 0.0), (6.0, -2.3)]):
        v.put(y, z, 0.0, M_GOLD, x0=xm, x1=xf + 0.375)
    gem(d, 6.0, 0.0, 1.75, 0.5, x=xf + 0.3)
    # 위의 가시 셋
    for poly in ([(11.0, -1.25), (11.0, 1.25), (15.0, 0.0)], [(11.0, -7.0), (11.0, -4.8), (14.2, -6.6)], [(11.0, 7.0), (11.0, 4.8), (14.2, 6.6)]):
        cs = raster(poly)
        for y, z in cs:
            v.put(y, z, 0.0, M_OBS, x0=xb, x1=xf)
        top = max(cs)
        v.put(top[0], top[1], 0.0, M_HOT, 1, x0=xb + 0.125, x1=xf - 0.125)
    # 뒤: 손잡이
    v.rect(U(-3.0), U(3.0), U(-0.5), U(0.5), 0.0, M_HIDE, x0=-0.5, x1=0.5)
    for y0 in (-3.5, 3.0):
        v.rect(U(y0), U(y0) + 1, U(-0.5), U(0.5), 0.0, M_IRON, x0=-0.5, x1=xb)
    d.fp_scale = 0.82
    return d


# ---- 활


def bow():
    """활 — 가늘고 날카롭게 휜 검은 두 팔. 팔 안쪽은 붉게 달아오르고 바깥 배에는 벼린 날, 시위는 가는 불빛. 줌통 앞에 불씨 보석"""
    d = Design("bow", "bow_transcend_lv0", "활")
    d.icon_upright = True
    v = d.vox
    limb = band_poly([(3.0, -2.4), (7.5, -4.6), (12.0, -4.4), (16.0, -1.8), (19.2, 2.6), (21.0, 5.9)], [1.1, 1.0, 0.9, 0.7, 0.5, 0.25])
    for sg in (1, -1):
        cells = raster(limb if sg > 0 else [(-y, z) for y, z in limb])
        rows = spans(cells)
        for y, zs in rows.items():
            for k, z in enumerate(zs):
                if abs((y + 0.5) * CS) > 19.6:
                    v.put(y, z, 0.25, M_HOT, 1)
                elif k == len(zs) - 1 and len(zs) > 1:
                    v.put(y, z, 0.375, M_CRIM, 1)
                else:
                    v.put(y, z, 0.625 if 0 < k else 0.5, M_OBS)
            if 6.5 <= abs((y + 0.5) * CS) <= 13.0:
                v.put(y, zs[0] - 1, 0.125, M_HOT)
        for poly in ([(12.6, -5.2), (15.0, -3.8), (15.8, -6.6)], [(5.0, -4.4), (7.4, -5.6), (5.4, -7.2)]):
            thorn(v, [(sg * y, z) for y, z in poly], t=0.375)
    d.box(-0.1, 0.1, -20.8, 20.8, 5.7, 6.0, m_string, 15, name="string", faces=("west", "east", "north", "south"))
    v.rect(U(-3.5), U(3.5), U(-3.0), U(-1.0), 0.625, M_HIDE)
    for ya in (-3.5, 3.0):
        v.rect(U(ya), U(ya) + 1, U(-3.0) - 1, U(-1.0) + 1, 0.75, M_GOLD)
    fill(v, [(-2.2, -3.0), (2.2, -3.0), (1.2, -5.2), (-1.2, -5.2)], 0.75, M_OBS)
    gem(d, 0.0, -4.4, 1.5, 1.15)
    return d


# ---- 완드


def claws_x(v, rows, z0=-0.5, z1=0.5):
    """앞 · 뒤 (x 쪽) 로 벌어지는 발톱: rows = [(ya, yb, x0, x1)] — 양쪽 (±x) 에 대칭으로"""
    for ya, yb, a, b in rows:
        v.rect(U(ya), U(yb), U(z0), U(z1), 0.0, M_OBS, x0=a, x1=b)
        v.rect(U(ya), U(yb), U(z0), U(z1), 0.0, M_OBS, x0=-b, x1=-a)


def wand():
    """완드 — 각진 마름모 틀 (눈) 안에 불씨 보석이 떠 있는 짧은 지팡이. 틀의 안쪽 모서리가 붉게 달아오르고 꼭대기에 가시"""
    d = Design("wand", "staff_transcend_lv0", "완드")
    v = d.vox
    haft(v, -16.0, 27.5, bands=(-16.0, -6.0, 5.0, 17.0), cord=(-5.0, 5.0), heat=(18.5, 26.0))
    outer = set(raster([(27.0, 0.0), (34.5, -5.5), (42.0, 0.0), (34.5, 5.5)]))
    inner = set(raster([(30.2, 0.0), (34.5, -3.2), (38.8, 0.0), (34.5, 3.2)]))
    frame = outer - inner
    for y, z in frame:
        glow = any((y + dy, z + dz) in inner for dy, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        v.put(y, z, 0.625 if glow else 0.75, M_CRIM if glow else M_OBS, 1 if glow else 0)
    thorn(v, [(40.5, -1.0), (40.5, 1.0), (45.5, 0.0)], t=0.5)
    for sg in (-1, 1):
        thorn(v, [(33.5, sg * 5.0), (35.5, sg * 5.0), (36.4, sg * 7.4)], t=0.5)
    v.rect(U(27.0), U(28.0), U(-1.5), U(1.5), 1.0, M_GOLD)
    gem(d, 34.5, 0.0, 2.4, 1.5)
    # 자루 아래쪽의 열쇠 이 둘 (날 쪽으로 — 끝이 달아오름): 이 지팡이가 아홉 자물쇠의 열쇠
    for y0 in (-14.5, -11.0):
        v.rect(U(y0), U(y0 + 2.0), U(-4.5), U(-1.0), 0.5, M_OBS)
        v.rect(U(y0), U(y0 + 2.0), U(-5.0), U(-4.5), 0.375, M_HOT)
    chain(v, U(33.5), 2, cz=U(6.0))
    spike_end(v, -16.0)
    d.fp_scale = 0.72
    return d


# ---- 홀


def scepter():
    """홀 — 크게 치켜 올라간 검은 날개 한 쌍 사이에 떠 있는 큰 불씨 보석, 그 위에 작은 조각 하나"""
    d = Design("scepter", "scepter_transcend_lv0", "홀")
    v = d.vox
    haft(v, -21.0, 26.5, bands=(-21.0, -8.0, 7.0, 17.0), cord=(-7.0, 7.0), heat=(18.5, 25.0))
    fill(v, [(26.0, -1.5), (26.0, 1.5), (27.0, 2.5), (29.0, 2.25), (29.0, -2.25), (27.0, -2.5)], 1.0, M_OBS)
    v.rect(U(26.0), U(26.5), U(-2.0), U(2.0), 1.125, M_GOLD)
    wing = [(26.8, -1.8), (27.6, -6.0), (30.4, -8.4), (43.0, -9.4), (33.0, -6.2), (30.6, -4.4), (29.6, -1.8)]
    horn(v, wing, +1, t=0.75, glow_from=30.0)
    horn(v, mirror(wing), -1, t=0.75, glow_from=30.0)
    claws_x(v, [(29.0, 30.0, 0.5, 1.25), (30.0, 31.0, 1.25, 2.0), (31.0, 32.5, 2.0, 2.625)])
    gem(d, 36.0, 0.0, 3.3, 1.7)
    gem(d, 42.6, 0.0, 1.15, 0.5, name="shard")
    chain(v, U(26.0) - 1, 3, cz=U(-3.0))
    spike_end(v, -21.0)
    d.fp_scale = 0.62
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

