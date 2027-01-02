#!/usr/bin/env python3
"""레바테인 무기 — 5판: 굵은 블록 방식 + 그라데이션 (2026-12-13).

사용자가 다른 서버의 굵은 무기 사진 (붉은 큰 망치 · 창 — 3인칭) 과 함께 "그림 좀 줄이자 아니면 무기를 이런식으로 만들래?" →
비교 시안 (① 그림을 줄임 · ② 사진 방식) 뒤 "2가 좋다 사진방식으로 ㄱㄱ" → "그라게이션 같은거 넣어서 더 디테일을 높여줘".

앞선 판 (모두 2026-12-12):
  1판 = 그 종류의 초월 디자인 모양에 재질만 새로 칠함 → "칠하지만 말고 새로 디자인 하라는 뜻인데"
  2판 = 아무 각으로 돌린 가는 띠 · 둥근 고리 · 고해상도 그림 → "너무 멋이 없는데 … 너무 둥글둥글함 마크 느낌 좀만"
  3판 = 블록 방식 (칸 = 1) + 픽셀 불꽃 → "아직 좀 짜친데?" · "불꽃이 별로임" · "검 모양이 뭉툭함" · "블록 방식, 픽셀을 더 촘촘히"
  4판 = 칸을 반으로 (그림 2배) · 가늘고 날카롭게 · 자물쇠와 끊어진 사슬은 되살림 ("사슬은 마음에 들었는데" · "자물쇠랑") — scratch 에 보관, git 799509a1
  5판 (이 파일) = **굵고 큰 덩어리 · 넓은 붉은 면 + 밝은 테 · 그림 1배 (칸 = 디자인 1 = 그림 한 칸 — 서버의 다른 초월 무기와 같은 굵기)**,
    면은 평평한 한 색이 아니라 **그라데이션** (칸마다 단을 적어 둠 — 진홍 16단 · 달아오르는 쇠 12단 · 밝은 테 8단).
  5판 고침 (2026-12-17 — 게임 화면을 본 사용자 "검 딘검 마검 은 손잡이가 너무 크지 않나? 날도 너무 작은거 같고 단검은 간지가 안나는데" · "단검 날도 바꾸자 멋이 안남"
    → 옆모습 시안 뒤 카드 답 "② 발톱" · 검 · 마검 새 비율 "이대로"): 검 = 손잡이 12 → 7줄 · 날 34 × 8 → 46 × 9칸 (톱니 셋 · 미늘 뺌), 마검 = 손잡이 21 → 12줄 ·
    날 42 × 12 → 58 × 14칸 (여섯 칸 자물쇠), 단검 = 앞으로 크게 휘는 발톱 (band · layered — 굽은 띠를 겹으로 칠함). 전체 길이는 거의 그대로 (검 69 → 72 · 마검 89 → 90줄).
    단검은 뒤로 잡는다 (모든 단검 — tools/weapon_models.py REVERSE): 자루 끝이 앞 · 위를 보게 되어 늘어진 사슬은 빼고 자물쇠만.

디자인 — 「종말의 불꽃」: 레바테인 조각 (무스펠의 불 거인 수르트의 검이 깨진 것) 을 다시 이은 무기. 사진에서는 방식만 (굵은 덩어리 · 테를 두른 면) — 모양은 따라 그리지 않았다.
  · **테를 두른 붉은 판** — 날 · 머리의 넓은 면은 진홍, 그 가장자리를 밝은 살구빛 테 (벼린 날) 와 용암 심이 두른다. 판은 밑동 · 등 쪽이 어둡고 날 · 끝 쪽으로 밝아진다.
  · **달아오르는 검은 쇠** — 등 · 코등이 · 자루는 검은 쇠인데, 끝 (뿔 · 가시 · 톱니 · 날 끝 쪽의 등) 과 보석 둘레로 갈수록 검정 → 검붉음 → 주홍 → 살구빛으로 달아오른다.
  · **초승달 뿔 코등이 + 불씨 보석** (금 테를 두른 마름모).
  · **자물쇠와 끊어진 사슬** — 봉인 (아홉 자물쇠) 이 끊긴 흔적. 넓은 면에는 맥동하는 열쇠 구멍 (망치의 타격면), 방패의 용암 줄기도 보석과 함께 열쇠 구멍 꼴.
  · 잔무늬 (깨진 금 · 불씨 점 · 이 빠진 자리 · 감개 무늬) 와 불꽃 판은 없다.
  종류마다: 검 = 넓은 외날 큰칼 (끝이 비스듬히 깎임) · 마검 = 넓은 양날 대검 · 단검 = 앞으로 크게 휘는 발톱 · 도끼 = 큰 수염 도끼 · 창 = 어깨가 각진 잎날 ·
  낫 = 두꺼운 초승달 (뒤 가시에 매달린 자물쇠) · 망치 = 테를 두른 붉은 타격 덩이 둘 (열쇠 구멍) · 방패 = 테 두 겹의 연 모양 판 · 활 = 굵은 두 팔 ·
  완드 = 열쇠 (여덟모 고리 안의 불씨 + 열쇠 이) · 홀 = 굵은 초승달 뿔 사이의 큰 불씨와 떠 있는 조각.

만드는 법
- 모양 = 디자인 좌표 (손 = 원점 · 날 끝 +y · 베는 날 -z · 두께 x) 의 **칸 판** (Vox): (y, z) 는 CS (= 1) 칸, 두께 x 는 XS (= 0.125) 단위. 칸마다 재질 · 덧값 (그라데이션 단).
  칸들을 큰 상자로 묶고 (같은 빛 세기끼리 — 재질은 달라도 한 상자, 색은 그림이 가짐) 안 보이는 면은 뺀다. 한 칸 = 그림 한 칸.
- 그림 = 칸마다 재질 함수가 정한 색. 식은 쇠 · 금은 이웃이 빈 쪽으로 명암 (ramp), 붉은 판 · 달아오르는 쇠 · 밝은 테는 칸에 적힌 단 (graded).
  용암 · 불씨는 FRAMES 장으로 움직이고 (.png.mcmeta interpolate), 붉은 판과 테에는 비스듬한 윤이 끝 쪽으로 지나간다.
- 손 자세 (display) · 크기 = 그 종류의 초월 디자인과 같은 뼈대 · 1인칭 자세로 tools/weapon_models.py 의 convert 가 계산 (상자 묶음의 범위만 넘김).
- 따로 놓는 상자 (Design.box): 45° 돌린 불씨 보석 · 활시위.
- 아이콘 (32×32) = 만든 모델의 옆모습 (끝이 왼쪽 위 — 다른 무기 아이콘과 같은 방법).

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

CS = 1.0  # 옆얼굴 (y, z) 한 칸 = 디자인 1 = 그림 한 칸 (3판 1 → 4판 0.5 → 5판 다시 1 — 사용자 "그림 좀 줄이자" · "사진방식으로")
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


def lift(d, clear=2.5):
    """방패 판을 팔에서 떼어 놓음 (2026-12-30): 3인칭의 팔은 x ±2 (겉옷 ±2.25) · y -1~11 · z ±2 를 차지해서, 그 자리의 판 앞면이 이보다 얕으면
    팔이 판을 뚫고 어른거림 → 모자란 만큼 판 · 보석을 앞으로 밀고 손잡이 받침을 늘임"""
    v = d.vox
    lo = OX + int(round(0.5 / XS))
    count = (v.m[lo:] != 0).sum(axis=(1, 2))
    back = lo + int(np.nonzero(count > 40)[0][0])  # 판의 뒷면 (그 앞은 손잡이 · 받침뿐)
    front = 99.0
    for y in range(-2, 12):
        for z in range(-3, 3):
            k = np.nonzero(v.m[:, OY + y, OZ + z])[0]
            f = (k.max() + 1 - OX) * XS if len(k) else 99.0
            for p in d.parts:  # 45° 로 돌린 보석이 덮은 칸
                c, r = (p.lo + p.hi) / 2.0, (p.hi[1] - p.lo[1]) * 0.7071
                if abs(y + 0.5 - c[1]) + abs(z + 0.5 - c[2]) <= r - 0.8:
                    f = max(f, float(p.hi[0]))
            front = min(front, f)
    n = int(math.ceil((clear - front) / XS - 1e-6))
    if n <= 0:
        return d
    for g in (v.m, v.a):
        old = g.copy()
        g[back + n:] = old[back:GX - n]
        g[back:back + n] = old[back - 1]
    for p in d.parts:
        if p.lo[0] >= (back - OX) * XS - 1e-6:
            p.lo[0] += n * XS
            p.hi[0] += n * XS
    d._all = None
    return d


# ------------------------------------------------------------ 색 · 재질 (식은 쇠 · 금 = 몇 단의 명암, 붉은 판 · 달아오르는 쇠 · 밝은 테 = 칸마다 적은 그라데이션 단)


def _hx(*cols):
    return np.array([[int(c[i:i + 2], 16) for i in (1, 3, 5)] for c in cols], float)


def _steps(n, *cols):
    """색 몇 개 (어두움 → 밝음) 사이를 고르게 이은 n단 — 그라데이션 재질의 색 줄"""
    stops = _hx(*cols)
    xs = np.linspace(0.0, len(stops) - 1.0, n)
    return np.stack([np.interp(xs, np.arange(len(stops)), stops[:, k]) for k in range(3)], axis=1)


OBS = _hx("#0a090d", "#15121a", "#221e2b", "#3a3446", "#5a5268")  # 검은 쇠 (식은 곳): 테두리 · 그림자 · 바탕 · 밝음 · 반짝임
IRON = _hx("#121016", "#25212b", "#3d3846", "#625b6e", "#8b8496")  # 쇠 (고리 · 자물쇠 · 사슬)
GOLD = _hx("#3e2608", "#7a4e12", "#b9852a", "#e8bc54", "#ffe69a")  # 낡은 금 (테 · 못)
LAVA = _hx("#5e0810", "#a8121c", "#e22a28", "#ff5230", "#ff8a2e", "#ffc24e", "#fff0b8")  # 용암 심 · 불씨 · 보석
CRIM = _steps(16, "#2c0307", "#560810", "#840d17", "#b0161d", "#d82824", "#f4422e", "#ff6c42")  # 붉은 판 — 16단 그라데이션 (밑동 · 등 쪽이 어둡고 날 · 끝 쪽이 밝다)
HEAT = _steps(12, "#1e0e16", "#3c0f18", "#600a12", "#8a1019", "#b61a1f", "#dc3226", "#fa522e", "#ff7c44", "#ffa664", "#ffd09c")  # 달아오르는 검은 쇠 — 12단 (갓 데워짐 → 살구빛)
TRIM = _steps(8, "#ff6a2c", "#ff8a48", "#ffa864", "#ffc88e", "#ffe2b8", "#fff4e0")  # 밝은 테 (날) — 8단 (밑동 주황 → 끝 흰 살구빛)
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


FACE_STEP = {"up": 1, "north": 0, "south": -1, "down": -2}  # 두께 면의 방향 명암 (단)


def ramp(name, cols, emit=0, base=2, deep=True):
    """명암 단 재질 (식은 쇠 · 금): 옆얼굴은 이웃이 빈 쪽으로 밝음 · 어두움 (deep = 두 칸 깊이로 — 모서리를 깎은 판처럼), 두께 면은 방향마다 한 단"""
    cols = np.asarray(cols, float)

    def fn(c):
        idx = np.full(c.n, base) + (c.relief2() if deep else c.relief())
        return _rgba(cols[np.clip(idx, 0, len(cols) - 1)])

    return Mat(name, fn, emit)


def graded(name, cols, emit=0, sheen=0, edge=True):
    """그라데이션 재질: 색 = cols[칸의 덧값 (aux — 디자인이 칸마다 적어 둔 단)] (+ 지나가는 윤 sheen 단 · 윤곽 모서리 한 단 · 두께 면은 방향마다 한 단)"""
    cols = np.asarray(cols, float)

    def fn(c):
        idx = c.aux.copy()
        if sheen:
            idx = idx + sheen * _sheen(c, 4)
        if not c.flat:
            idx = idx + FACE_STEP[c.face]
        elif edge:
            idx = idx + c.relief()
        return _rgba(cols[np.clip(idx, 0, len(cols) - 1)])

    return Mat(name, fn, emit, anim=bool(sheen))


def _hot(c):
    # 끊어진 사슬 끝 따위의 달아오른 점 (윤이 지날 때 한 단 더 — aux = 덤)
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
    # 열쇠 구멍 · 불씨: 제자리에서 맥동 (aux = 박자 어긋남)
    k = np.sin(2 * math.pi * (c.frame / FRAMES + c.aux / 8.0))
    return _rgba(LAVA[np.clip(3 + (k > -0.3).astype(np.int64) + (k > 0.6), 0, 6)])


M_OBS = ramp("obsidian", OBS)
M_DARK = ramp("dark", OBS, base=1)
M_IRON = ramp("iron", IRON)
M_GOLD = ramp("gold", GOLD)
M_CRIM = graded("crimson", CRIM, emit=7, sheen=2)  # 붉은 판 (aux = 0 ~ 13 단 · 윤이 지날 때 두 단 더)
M_CORD = graded("cord", CRIM)  # 감개의 붉은 끈 (빛나지 않음)
M_WARM = graded("warm", HEAT)  # 데워지기 시작한 검은 쇠 (aux 0 ~ 3)
M_HEAT = graded("heat", HEAT, emit=9)  # 달아오른 검은 쇠 (aux 4 ~ 11 — 스스로 빛남)
M_TRIM = graded("trim", TRIM, emit=13, sheen=1, edge=False)  # 밝은 테 (aux 0 ~ 7)
M_HOT = Mat("hot", _hot, emit=12, anim=True)
M_LAVA = Mat("lava", _lava, emit=15, anim=True)
M_EMBER = Mat("ember", _ember, emit=15, anim=True)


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
    if design.wtype == "tome":  # 2027-01-02 마법책: 손 앞에 떠 있는 제 자세
        import weapon_tome_kit
        return weapon_tome_kit.hand_display(lo, hi)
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


ICON_COLORS = np.concatenate([OBS, IRON, CRIM[1::2], HEAT[4::2], LAVA, GOLD, TRIM[::2]])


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




# ------------------------------------------------------------ 디자인 도우미 (칸 = 디자인 1 = 그림 한 칸 — 좌표는 칸: y = 줄 · z = 칸, 두께 x 만 디자인 길이)


def _lv(a, lo, hi):
    """0 ~ 1 → lo ~ hi 단 (그라데이션)"""
    return int(round(lo + (hi - lo) * min(1.0, max(0.0, a))))


def heat(level):
    """달아오름 단 (0 = 갓 데워진 검은 쇠 … 11 = 살구빛) → (재질, 덧값). 4단부터 스스로 빛난다"""
    level = int(min(11, max(0, level)))
    return (M_WARM if level < 4 else M_HEAT), level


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


def _repaint(v, y, z, old, mat, aux, x0=None, x1=None):
    """칸 (y, z) 에서 재질 번호가 old 인 곳만 mat (덧값 aux) 로 — 두께 구간 x0 ~ x1 (없으면 전부)"""
    a = 0 if x0 is None else OX + int(round(x0 / XS))
    b = GX if x1 is None else OX + int(round(x1 / XS))
    col = v.m[a:b, OY + y, OZ + z]
    on = col == old
    if on.any():
        col[on] = v._id(mat)
        v.a[a:b, OY + y, OZ + z][on] = aux


def glow_up(v, y0, y1, z0, z1, top=9, lo=0, x0=None, x1=None):
    """그 범위 (y0 ≤ y < y1 · z0 ≤ z < z1) 의 검은 쇠를 위로 갈수록 달아오르게 (맨 윗줄 = top 단) — 뿔 · 가시의 끝"""
    oid = v._id(M_OBS)
    for y in range(y0, y1):
        L = _lv((y - y0 + 1) / (y1 - y0), lo, top)
        for z in range(z0, z1):
            _repaint(v, y, z, oid, *heat(L), x0=x0, x1=x1)


def gem(d, y, z, r, t, name="heart", x=0.0):
    """불씨 보석: (y, z) 평면에서 45° 돌린 네모 (가운데에서 꼭짓점까지 r) · 두께 2t (가운데 x)"""
    s = r / math.sqrt(2)
    d.box(x - t, x + t, y - s, y + s, z - s, z + s, m_gem, 15, rot=("x", 45.0, (x, y, z)), name=name, D=3.2)


def jewel(d, y, z, r, t, halo=True):
    """금 테를 두른 불씨 보석 (두께 t 의 판 위에 — 테 t + 0.125 · 보석 t + 0.4). halo = 둘레의 검은 쇠가 보석 쪽으로 갈수록 데워짐"""
    v = d.vox
    if halo:
        oid = v._id(M_OBS)
        for rr, level in ((r + 3.4, 1), (r + 2.5, 2), (r + 1.7, 4)):
            for cy, cz in raster([(y - rr, z), (y, z + rr), (y + rr, z), (y, z - rr)]):
                _repaint(v, cy, cz, oid, *heat(level))
    fill(v, [(y - r - 0.8, z), (y, z + r + 0.8), (y + r + 0.8, z), (y, z - r - 0.8)], t + 0.125, M_GOLD)
    gem(d, y, z, r, t + 0.4)


def frame_box(v, y0, y1, z0, z1, T, lo=4, hi=12):
    """붉은 덩이 (칸 y0 ≤ y < y1 · z0 ≤ z < z1 · 두께 ±T): 속은 아래에서 위로 · 바깥 (타격면) 쪽으로 밝아지는 진홍, 열두 모서리 줄은 밝은 테 — 어느 면에서 봐도 테를 두른 판"""
    i0, i1 = v._slots(T, 0.0, None, None)
    per = int(round(CS / XS))
    tid = v._id(M_TRIM)
    out = -1 if z0 + z1 < 0 else 1  # 바깥 (타격면) 쪽
    for y in range(y0, y1):
        g = (y - y0) / max(1, y1 - 1 - y0)
        for z in range(z0, z1):
            u = (z - z0) / max(1, z1 - 1 - z0)
            v.put(y, z, T, M_CRIM, _lv(g, lo, hi) + _lv(u if out > 0 else 1.0 - u, -1, 1))
        sl = (slice(i0, i1), OY + y, slice(OZ + z0, OZ + z1))
        m = v.m[sl]
        ex = np.zeros(m.shape, bool)
        ex[:per] = True
        ex[-per:] = True
        ez = np.zeros(m.shape, bool)
        ez[:, :1] = True
        ez[:, -1:] = True
        edge = (ex.astype(int) + ez + int(y in (y0, y1 - 1))) >= 2
        m[edge] = tid
        v.a[sl][edge] = _lv(g, 1, 5)


KEYHOLE = [".KKK.", "KKKKK", "KKKKK", ".KKK.", ".KKK.", "KKKKK"]  # 열쇠 구멍 (타격면 · 방패)


def face_art(v, z, y_top, art, T, halo=3):
    """타격면 (z 칸 줄 — 덩이의 맨 바깥 칸) 에 글자 그림: 가로 = 두께 (x) 방향 한 칸씩 (가운데 맞춤) · 세로 = y. 그림 칸은 맥동하는 불씨, 그 둘레 한 칸은 더 밝은 진홍"""
    per = int(round(CS / XS))
    n = int(round(2 * T / CS))
    i0 = OX + int(round(-T / XS))
    c0 = (n - len(art[0])) // 2
    on = {(r, c) for r, line in enumerate(art) for c, ch in enumerate(line) if ch != "."}
    cid = v._id(M_CRIM)
    for r in range(-1, len(art) + 1):
        for c in range(-1, len(art[0]) + 1):
            a = i0 + (c0 + c) * per
            col = (slice(a, a + per), OY + y_top - r, OZ + z)
            if (r, c) in on:
                v.m[col] = v._id(M_EMBER)
                v.a[col] = 0
            elif halo and any((r + dr, c + dc) in on for dr in (-1, 0, 1) for dc in (-1, 0, 1)):
                sel = v.m[col] == cid
                v.a[col][sel] = np.minimum(13, v.a[col][sel] + halo)


def blade_row(v, y, z0, z1, g, tip=False, base=False, ts=1.0, spine=2):
    """외날 한 줄 (z0 = 날 칸 … z1 - 1 = 등 칸): 밝은 테 (날) · 붉은 판 · 용암 심 · 검은 쇠 등 spine 칸. g = 밑동 0 → 끝 1 (길이 방향 그라데이션 —
    판은 끝 · 날 쪽으로 밝아지고, 등은 끝 쪽 절반부터 달아오른다). tip = 끝 구간 (날이 깎여 올라감), base = 판의 아래 테 줄"""
    w = z1 - z0
    nc = w - 1 - spine - (1 if w >= spine + 3 else 0)
    sp = heat(_lv((g - 0.5) / 0.5, 0, 9)) if g > 0.5 else (M_OBS, 0)
    for z in range(z0, z1):
        j, i = z - z0, z1 - 1 - z
        if w == 1:
            v.put(y, z, ts - 0.5, M_TRIM, 7)
        elif w == 2:
            if i == 0:
                v.put(y, z, ts - 0.5, *heat(10))
            else:
                v.put(y, z, 0.25, M_TRIM, 7)
        elif j == 0:
            v.put(y, z, 0.25, M_TRIM, min(7, _lv(g, 1, 5) + (1 if tip else 0)))
        elif i < spine:
            v.put(y, z, ts if (i == 1 or spine == 1) else ts - 0.25, *sp)
        elif i == spine and w >= spine + 3:
            v.put(y, z, ts - 0.5, M_LAVA, _lv(g, 0, 2))
        elif base:
            v.put(y, z, ts - 0.25, M_TRIM, 1)
        else:
            across = 1.0 if nc <= 1 else 1.0 - (j - 1) / (nc - 1)
            v.put(y, z, ts - 0.5 if j == 1 else ts - 0.25, M_CRIM, _lv(0.6 * g + 0.4 * across, 2, 13))


def blade_sym_row(v, y, h, g, tip=False, base=False, ts=1.0, zc=0):
    """양날 한 줄 (가운데 zc 에서 양쪽으로 h 칸씩): 가운데 검은 쇠 등 · 용암 심 · 붉은 판 · 밝은 테 (날). g · tip · base 는 blade_row 와 같음"""
    nc = h - 2 - (1 if h >= 4 else 0)
    sp = heat(_lv((g - 0.5) / 0.5, 0, 9)) if g > 0.5 else (M_OBS, 0)
    for side in (-1, 1):
        for i in range(h):
            z = zc + i if side > 0 else zc - 1 - i
            j = h - 1 - i
            if j == 0:
                v.put(y, z, ts - 0.5 if h == 1 else 0.25, M_TRIM, 7 if h == 1 else min(7, _lv(g, 1, 5) + (1 if tip else 0)))
            elif i == 0:
                v.put(y, z, ts, *sp)
            elif i == 1 and h >= 4:
                v.put(y, z, ts - 0.5, M_LAVA, _lv(g, 0, 2))
            elif base:
                v.put(y, z, ts - 0.25, M_TRIM, 1)
            else:
                across = 1.0 if nc <= 1 else 1.0 - (j - 1) / (nc - 1)
                v.put(y, z, ts - 0.5 if j == 1 else ts - 0.25, M_CRIM, _lv(0.6 * g + 0.4 * across, 2, 13))


def edge_rows(v, poly, seam=5, ts=1.0):
    """날이 -z 쪽인 넓은 날 (도끼): 줄마다 날에서 안쪽으로 — 밝은 테 한 칸 · 붉은 판 (날 쪽이 밝음) · 용암 심 한 칸 · 그 안쪽 세 칸은 식어 가는 쇠 · 나머지는 검은 쇠 볼"""
    rows = spans(main_part(raster(poly)))
    y_lo, y_hi = min(rows), max(rows)
    for y, zs in rows.items():
        g = (y - y_lo) / max(1, y_hi - y_lo)
        w = len(zs)
        for j, z in enumerate(zs):
            if j == 0:
                v.put(y, z, 0.25, M_TRIM, _lv(g, 2, 6))
            elif j < seam and j < w - 2:
                across = 1.0 - (j - 1) / max(1, seam - 2)
                v.put(y, z, ts - 0.5 if j == 1 else ts - 0.25, M_CRIM, _lv(0.7 * across + 0.3 * g, 2, 13))
            elif j == seam and j < w - 2:
                v.put(y, z, ts - 0.5, M_LAVA, 1)
            elif seam < j <= seam + 3 and j < w - 1:
                v.put(y, z, ts, *heat((4, 2, 0)[j - seam - 1]))
            else:
                v.put(y, z, ts, M_OBS)


def blade_col(v, poly, ts=1.0):
    """누운 외날 (낫): 세로줄 (z) 마다 아래 (날) → 위 (등) — 밝은 테 · 붉은 판 · 용암 심 · 검은 쇠 등 두 칸. 뿌리 (자루 쪽) 에서 끝으로 갈수록 밝아진다"""
    cols = spans(main_part(raster(poly)), by=1)
    z_root, z_tip = max(cols), min(cols)
    for z, ys in cols.items():
        g = (z_root - z) / max(1, z_root - z_tip)
        w = len(ys)
        nc = w - 3 - (1 if w >= 5 else 0)
        sp = heat(_lv((g - 0.5) / 0.5, 0, 9)) if g > 0.5 else (M_OBS, 0)
        for j, y in enumerate(ys):
            i = w - 1 - j
            if w == 1:
                v.put(y, z, ts - 0.5, M_TRIM, 7)
            elif w == 2:
                if i == 0:
                    v.put(y, z, ts - 0.5, *heat(10))
                else:
                    v.put(y, z, 0.25, M_TRIM, 7)
            elif j == 0:
                v.put(y, z, 0.25, M_TRIM, _lv(g, 1, 6))
            elif i < 2:
                v.put(y, z, ts if i == 1 else ts - 0.25, *sp)
            elif i == 2 and w >= 5:
                v.put(y, z, ts - 0.5, M_LAVA, _lv(g, 0, 2))
            else:
                across = 1.0 if nc <= 1 else 1.0 - (j - 1) / (nc - 1)
                v.put(y, z, ts - 0.5 if j == 1 else ts - 0.25, M_CRIM, _lv(0.6 * g + 0.4 * across, 2, 13))
    return cols


def tooth(v, y0, z, dz=1, t=0.75):
    """등의 톱니: 밑동 (z) 네 줄 + 바깥 (z + dz) 위 두 줄 + 밝은 끝 — 끝 쪽 (+y) 으로 선 세모, 위로 갈수록 달아오른다"""
    v.rect(y0, y0 + 2, z, z + 1, t, M_OBS)
    v.rect(y0 + 2, y0 + 3, z, z + 1, t, *heat(1))
    v.rect(y0 + 3, y0 + 4, z, z + 1, t, *heat(3))
    v.rect(y0 + 2, y0 + 3, z + dz, z + dz + 1, t, *heat(5))
    v.rect(y0 + 3, y0 + 4, z + dz, z + dz + 1, t, *heat(8))
    v.put(y0 + 4, z + dz, t - 0.25, M_TRIM, 6)


def grip(v, y0, y1, t=0.75, cord=3):
    """손잡이 (y0 ≤ y < y1 · 두 칸 폭): 검은 가죽에 세 줄마다 붉은 끈, 위아래 쇠 고리"""
    for y in range(y0, y1):
        if (y - y0) % cord == cord - 1:
            v.rect(y, y + 1, -1, 1, t, M_CORD, 6)
        else:
            v.rect(y, y + 1, -1, 1, t, M_DARK)
    for y in (y0, y1 - 1):
        v.rect(y, y + 1, -2, 2, t + 0.25, M_IRON)


def haft(v, y0, y1, rings=(), wrap=None, glow=None, t=1.0):
    """긴 자루 (검은 쇠 · 두 칸 폭): rings = 쇠 고리를 두를 줄들, wrap = (ya, yb) 손이 쥐는 감개 (세 줄마다 붉은 끈), glow = (ya, yb) 머리 쪽으로 갈수록 달아오르는 구간"""
    v.rect(y0, y1, -1, 1, t, M_DARK)
    if wrap:
        for y in range(wrap[0], wrap[1]):
            if (y - wrap[0]) % 3 == 2:
                v.rect(y, y + 1, -1, 1, t, M_CORD, 6)
    if glow:
        for y in range(glow[0], glow[1]):
            v.rect(y, y + 1, -1, 1, t, *heat(_lv((y - glow[0] + 1) / (glow[1] - glow[0]), 0, 7)))
    for y in rings:
        v.rect(y, y + 1, -2, 2, t + 0.25, M_IRON)


def spike(v, y, n=4, up=False, t=0.75):
    """자루 끝의 뾰족 (두 칸 폭): up 이면 y 줄부터 위로 n 줄, 아니면 y 줄 바로 아래로 n 줄 — 끝으로 갈수록 달아오르고 끝 줄은 밝은 테"""
    for i in range(n):
        yy = y + i if up else y - 1 - i
        if i == n - 1:
            v.rect(yy, yy + 1, -1, 1, 0.25, M_TRIM, 6)
        else:
            v.rect(yy, yy + 1, -1, 1, t if 2 * i < n - 1 else t - 0.25, *heat(_lv((i + 1) / (n - 1), 1, 9)))


PADLOCKS = {
    4: ["GGGG", "IKKI", "IKKI", ".II."],
    6: ["GGGGGG", "IIKKII", "IIKKII", "IIIIII", ".IIII."],
    8: ["GGGGGGGG", "IIIKKIII", "IIKKKKII", "IIIKKIII", "IIIKKIII", "IIIIIIII", ".IIIIII."],
}


def padlock(v, y_top, w=6, t=1.25, cz=0):
    """자물쇠 (맨 위 줄 y_top · 가운데 cz · 폭 w 칸): 금 테 · 쇠 몸통 · 맥동하는 열쇠 구멍. → 바로 아래 줄"""
    art = PADLOCKS[w]
    v.stamp(y_top, cz - w // 2, art, {"I": (M_IRON, t), "G": (M_GOLD, t + 0.25), "K": (M_EMBER, t)})
    return y_top - len(art)


def chain(v, y_top, cz=0, links=3, broken=True):
    """아래로 늘어진 사슬 (맨 위 줄 y_top · 가운데 칸 cz): 앞에서 본 고리 (3 × 4칸 · 얇음) 와 옆에서 본 고리 (1 × 4칸 · 두꺼움) 가 번갈아 물린다.
    broken 이면 맨 아래 고리가 끊겨 끝이 달아오름. → 바로 아래 줄"""
    y = y_top
    for i in range(links):
        last = broken and i == links - 1
        if i % 2 == 0:
            v.stamp(y, cz - 1, ["III", "I.I", "I.I", "I.." if last else "III"], {"I": (M_IRON, 0.25)})
            if last:
                v.put(y - 3, cz - 1, 0.25, M_HOT, 1)
        else:
            v.rect(y - 3, y + 1, cz, cz + 1, 0.75, M_IRON)
            if last:
                v.put(y - 3, cz, 0.75, M_HOT, 1)
        y -= 3
    return y - 1


def band(pts, hws):
    """굽은 띠 (가운데 선 [(y, z)] 과 그 점들의 반폭): 칸 → (따라간 비율 0 ~ 1, 옆 자리 u — 가운데 선의 왼쪽이 양수)"""
    segs = list(zip(pts[:-1], pts[1:]))
    lens = [math.hypot(b[0] - a[0], b[1] - a[1]) for a, b in segs]
    total = sum(lens)
    out = {}
    ys = [p[0] for p in pts]
    zs = [p[1] for p in pts]
    for cy in range(int(min(ys)) - 5, int(max(ys)) + 6):
        for cz in range(int(min(zs)) - 5, int(max(zs)) + 6):
            P = ((cy + 0.5) * CS, (cz + 0.5) * CS)
            best = None
            acc = 0.0
            for k, (a, b) in enumerate(segs):
                dy, dz = b[0] - a[0], b[1] - a[1]
                t = min(1.0, max(0.0, ((P[0] - a[0]) * dy + (P[1] - a[1]) * dz) / (lens[k] ** 2)))
                q = (a[0] + dy * t, a[1] + dz * t)
                dist = math.hypot(P[0] - q[0], P[1] - q[1])
                cross = dz * (P[0] - a[0]) - dy * (P[1] - a[1])
                hw = hws[k] + (hws[k + 1] - hws[k]) * t
                if best is None or dist < best[0]:
                    best = (dist, (acc + lens[k] * t) / total, hw, 1 if cross > 0 else -1)
                acc += lens[k]
            if best[0] <= best[2]:
                out[(cy, cz)] = (best[1], best[3] * best[0] / best[2])
    return out


def layered(v, cells, inner_sign=1, ts=0.875, spine=1):
    """굽은 외날을 겹으로 (band 의 칸들): 안쪽 가장자리 = 밝은 테 (날), 바깥 가장자리 = 검은 쇠 등 (spine 겹 — 끝 쪽 절반부터 달아오름),
    그 안쪽 한 겹 = 용암 심, 나머지 = 붉은 판 (끝 · 날 쪽으로 밝아짐). inner_sign = 날이 있는 쪽의 u 부호"""
    S = set(cells)
    near = ((1, 0), (-1, 0), (0, 1), (0, -1))

    def bfs(seed):
        dist = {c: 0 for c in seed}
        todo = list(seed)
        while todo:
            c = todo.pop(0)
            for dy, dz in near:
                n = (c[0] + dy, c[1] + dz)
                if n in S and n not in dist:
                    dist[n] = dist[c] + 1
                    todo.append(n)
        return dist

    edge = [c for c in S if any((c[0] + dy, c[1] + dz) not in S for dy, dz in near)]
    di = bfs([c for c in edge if cells[c][1] * inner_sign > 0])
    do = bfs([c for c in edge if cells[c][1] * inner_sign <= 0])
    for c in sorted(S):
        g = cells[c][0]
        a, b = di.get(c, 9), do.get(c, 9)
        if a == 0 and b == 0:
            v.put(c[0], c[1], ts - 0.5, M_TRIM, 7)
        elif a == 0:
            v.put(c[0], c[1], 0.25, M_TRIM, _lv(g, 1, 6))
        elif b < spine:
            v.put(c[0], c[1], ts, *(heat(_lv((g - 0.5) / 0.5, 0, 9)) if g > 0.5 else (M_OBS, 0)))
        elif b == spine and a >= 2:
            v.put(c[0], c[1], ts - 0.5, M_LAVA, _lv(g, 0, 2))
        else:
            v.put(c[0], c[1], ts - 0.25, M_CRIM, _lv(0.6 * g + 0.4 * (b / max(1, a + b)), 2, 13))


# ---- 검


def sword():
    """검 — 넓고 긴 외날 큰칼 (날 46줄 × 9칸 · 손잡이 7줄). 밝은 테 (날) 와 용암 심이 두른 붉은 판 — 밑동은 어둡고 끝으로 갈수록 달아오른다. 검은 쇠 등에 톱니 셋,
    낮은 초승달 코등이 (뿔 끝이 달아오름) 와 불씨 보석, 자루 끝에는 자물쇠와 끊어진 사슬 (고리 둘)"""
    d = Design("sword", "sword_transcend_lv0", "검")
    v = d.vox
    for y in range(8, 10):  # 밑동 (리카소): 검은 쇠 + 용암 심
        v.rect(y, y + 1, -2, 3, 1.0, M_OBS)
        v.put(y, 0, 0.5, M_LAVA)
    y0, y1, yt = 10, 56, 40
    for y in range(y0, y1):
        g = (y - y0) / (y1 - 1.0 - y0)
        if y < yt:
            blade_row(v, y, -6, 3, g, base=(y == y0))
        else:
            blade_row(v, y, -6 + ((y - yt) // 2 + 1), 3, g, tip=True)
    for y in (14, 23, 32):
        tooth(v, y, 3)
    v.stamp(13, -10, [
        "H..................",
        "N...............H..",
        "NN..............N..",
        "NNN............NN..",
        ".NNN..........NNN..",
        "..NNNN......NNNN...",
        "...NNNNBBBBBBNNN...",
        ".....NNBBBBBBNN....",
        ".......BBBBBB......",
        ".......BBBBBB......",
        "........BBBB.......",
    ], {"H": (M_TRIM, 0.5, 6), "N": (M_OBS, 1.0), "B": (M_OBS, 1.5)})
    glow_up(v, 9, 13, -10, -6)
    glow_up(v, 9, 12, 4, 7)
    jewel(d, 5.5, 0, 2.6, 1.5)
    grip(v, -4, 3)
    chain(v, padlock(v, -5), 0, 2)
    d.fp_scale = 0.5
    d.icon_fat = 1.2
    return d


# ---- 마검


def greatsword():
    """마검 — 넓고 긴 양날 대검 (날 58줄 × 14칸 · 손잡이 12줄). 한가운데 검은 쇠 등의 양쪽으로 용암 심이 끝까지 흐르고, 붉은 판 둘을 밝은 테 (양쪽 날) 가 두른다.
    낮게 벌어진 초승달 코등이, 자루 끝 자물쇠와 끊어진 사슬 (고리 둘)"""
    d = Design("greatsword", "greatsword_transcend_lv0", "마검")
    v = d.vox
    for y in range(10, 12):
        v.rect(y, y + 1, -3, 3, 1.25, M_OBS)
        v.put(y, -2, 0.75, M_LAVA)
        v.put(y, 1, 0.75, M_LAVA)
    y0, y1, yt = 12, 70, 49
    for y in range(y0, y1):
        g = (y - y0) / (y1 - 1.0 - y0)
        if y < yt:
            blade_sym_row(v, y, 7, g, base=(y == y0), ts=1.25)
        else:
            blade_sym_row(v, y, max(1, 6 - (y - yt) // 3), g, tip=True, ts=1.25)
    v.stamp(17, -12, [
        "H......................H",
        "N......................N",
        "NN....................NN",
        "NNN..................NNN",
        "NNNN................NNNN",
        ".NNNN..............NNNN.",
        "..NNNNN..........NNNNN..",
        "...NNNNNNBBBBBBNNNNNN...",
        "....NNNNNBBBBBBNNNNN....",
        "......NNNBBBBBBNNN......",
        ".........BBBBBB.........",
        ".........BBBBBB.........",
        ".........BBBBBB.........",
        "..........BBBB..........",
    ], {"H": (M_TRIM, 0.5, 6), "N": (M_OBS, 1.25), "B": (M_OBS, 1.75)})
    glow_up(v, 12, 17, -12, -8)
    glow_up(v, 12, 17, 8, 12)
    jewel(d, 7, 0, 2.9, 1.75)
    grip(v, -8, 4)
    chain(v, padlock(v, -9), 0, 2)
    d.fp_scale = 0.42
    return d


# ---- 단검


def dagger():
    """단검 — 발톱: 앞으로 크게 휘는 굽은 외날 (안쪽이 밝은 테 · 바깥 굽이가 검은 쇠 등과 누운 톱니 둘). 뒤로 잡는 무기라 (모든 단검 — 2026-12-17) 자루 끝에는 자물쇠만 달고
    사슬은 뺐다 (자루 끝이 위를 보게 되어 늘어진 사슬이 서 버림). 날 쪽으로 선 작은 뿔 하나.
    크기: 손잡이에서 끝까지 약 20칸 (1.2 블록) — 처음 옮긴 발톱은 31칸 (2 블록 · 사람 키만 함) 이라 사용자 "레비아탄 단검 사이즈가 ㄷㄷ" → 칸 굵기는 그대로 두고 0.62배로 다시 그림"""
    d = Design("dagger", "dagger_transcend_lv0", "단검")
    v = d.vox
    layered(v, band([(4.0, 0.0), (7.6, -0.2), (11.2, -1.4), (14.2, -3.6), (16.4, -6.4), (17.4, -9.8)], [2.4, 2.6, 2.5, 2.0, 1.4, 0.5]), ts=0.75)
    for y, z in ((8, 2), (12, 1)):  # 등의 누운 톱니 둘
        v.put(y, z, 0.625, *heat(3))
        v.put(y + 1, z, 0.625, *heat(6))
        v.put(y + 1, z + 1, 0.5, M_TRIM, 6)
    v.stamp(6, -5, [
        "H........",
        "N......H.",
        ".NNBBBNN.",
        "...BBB...",
    ], {"H": (M_TRIM, 0.5, 6), "N": (M_OBS, 0.625), "B": (M_OBS, 1.0)})
    glow_up(v, 4, 6, -5, -3)
    jewel(d, 3.5, -0.5, 1.2, 1.0)
    grip(v, -3, 2, t=0.625)
    padlock(v, -4, 4, 0.875)
    d.fp_scale = 0.8  # 1인칭: 모양이 작아진 만큼 배율은 올림 (0.65 → 0.8 — 화면에서는 처음 발톱의 3/4 크기)
    return d


# ---- 도끼


def axe():
    """도끼 — 크고 각진 수염 도끼. 위 뿔에서 수염 끝까지 밝은 테를 두른 붉은 날, 용암 심 안쪽의 볼은 식어 가는 검은 쇠. 도끼눈의 불씨 보석, 꼭대기와 뒤의 계단 가시"""
    d = Design("axe", "axe_transcend_lv0", "도끼")
    v = d.vox
    # 2026-12-23 사용자 "도끼, 홀 아래쪽 손잡이가 김": 손 아래 자루 24 → 11줄 · 사슬 두 고리 → 하나
    haft(v, -11, 31, rings=(-11, 7, 14), wrap=(-7, 7), glow=(14, 18))
    edge_rows(v, [(28.0, -3.0), (35.0, -13.0), (33.0, -16.0), (22.0, -17.0), (13.0, -16.0), (8.0, -13.5), (12.0, -11.0), (18.0, -5.0), (18.0, -3.0)])
    v.rect(18, 28, -3, 3, 1.5, M_OBS)
    for y in (18, 27):
        v.rect(y, y + 1, -3, 3, 1.625, M_IRON)
    jewel(d, 23, 0, 2.3, 1.5)
    spike(v, 31, 5, up=True)
    for k, (ya, yb, za, zb, t) in enumerate(((20, 26, 3, 5, 1.25), (21, 25, 5, 7, 1.0), (22, 24, 7, 9, 0.75))):  # 뒤로 뻗은 계단 가시
        v.rect(ya, yb, za, zb, t, *heat(1 + 3 * k))
    v.rect(22, 24, 9, 10, 0.5, M_TRIM, 6)
    chain(v, padlock(v, -12), 0, 1)
    d.fp_scale = 0.66
    return d


# ---- 창


def lance():
    """창 — 넓은 잎 모양 양날 머리. 어깨가 각지게 벌어지고 끝은 길게 빠진다. 물미 자리의 불씨 보석을 초승달 날개가 감싸고, 날개 밑으로 끊어진 사슬"""
    d = Design("lance", "lance_transcend_lv0", "창")
    v = d.vox
    haft(v, -20, 24, rings=(-20, -8, 7, 16), wrap=(-7, 7), glow=(17, 24))
    spike(v, -20, 4)
    for y in (28, 29, 30):
        v.rect(y, y + 1, -2, 2, 1.0, M_OBS)
        v.put(y, -2, 0.5, M_LAVA)
        v.put(y, 1, 0.5, M_LAVA)
    v.put(30, -5, 0.25, M_TRIM, 2)
    v.put(30, 4, 0.25, M_TRIM, 2)
    y0, y1 = 31, 55
    for y in range(y0, y1):
        g = (y - y0) / (y1 - 1.0 - y0)
        if y < 43:
            blade_sym_row(v, y, 5, g, base=(y == y0))
        else:
            blade_sym_row(v, y, max(1, 4 - (y - 43) // 3), g, tip=True)
    v.stamp(35, -9, [
        "H................H",
        "N................N",
        "NN..............NN",
        "NN..............NN",
        "NN..............NN",
        "NNN............NNN",
        ".NNN..........NNN.",
        "..NNNN......NNNN..",
        "...NNNBBBBBBNNN...",
        ".....NBBBBBBN.....",
        "......BBBBBB......",
        "......BBBBBB......",
    ], {"H": (M_TRIM, 0.5, 6), "N": (M_OBS, 1.0), "B": (M_OBS, 1.5)})
    glow_up(v, 29, 35, -9, -6)
    glow_up(v, 29, 35, 6, 9)
    v.rect(24, 25, -3, 3, 1.625, M_GOLD)
    jewel(d, 26.5, 0, 1.8, 1.5)
    chain(v, 26, -6, 2)
    d.fp_scale = 0.54
    return d


# ---- 낫


def scythe():
    """낫 — 자루 머리에서 앞으로 뻗어 아래로 휘는 크고 두꺼운 초승달 날. 바깥 (위) 은 검은 쇠 등과 톱니, 안쪽 (아래) 이 밝은 테 — 끝으로 갈수록 달아오른다.
    뒤로 뻗은 계단 가시에 사슬로 매달린 자물쇠"""
    d = Design("scythe", "scythe_transcend_lv0", "낫")
    v = d.vox
    haft(v, -25, 36, rings=(-25, -9, 8, 18, 28), wrap=(-8, 8), glow=(29, 34))
    spike(v, -25, 4)
    cols = blade_col(v, [(44.0, -3.0), (44.0, -11.0), (42.4, -19.0), (37.4, -27.0), (29.4, -33.0), (18.0, -36.6),
                         (24.0, -31.0), (30.4, -25.0), (33.4, -17.0), (34.4, -9.0), (34.0, -3.0)])
    for z in (-10, -18):  # 등의 톱니 (끝 쪽으로 누운 지느러미 — 달아오름)
        top = max(max(cols[z + k]) for k in range(3))
        for k in range(3):  # 휜 등과 톱니 밑 사이의 틈을 메움
            v.rect(max(cols[z + k]) + 1, top + 1, z + k, z + k + 1, 0.75, M_OBS)
        v.rect(top + 1, top + 2, z, z + 3, 0.75, *heat(2))
        v.rect(top + 2, top + 3, z, z + 2, 0.75, *heat(5))
        v.put(top + 3, z, 0.75, *heat(8))
        v.put(top + 4, z, 0.5, M_TRIM, 6)
    v.rect(34, 44, -3, 3, 1.5, M_OBS)
    for y in (34, 43):
        v.rect(y, y + 1, -3, 3, 1.625, M_IRON)
    jewel(d, 39, 0, 2.3, 1.5)
    spike(v, 44, 5, up=True)
    for k, (ya, yb, za, zb, t) in enumerate(((36, 42, 3, 5, 1.25), (37, 41, 5, 7, 1.0), (38, 40, 7, 9, 0.75))):
        v.rect(ya, yb, za, zb, t, *heat(1 + 3 * k))
    v.rect(38, 40, 9, 10, 0.5, M_TRIM, 6)
    padlock(v, chain(v, 37, 8, 2, broken=False), 6, 1.0, cz=8)
    d.fp_scale = 0.58
    return d


# ---- 망치


def hammer():
    """망치 — 큰 화로 덩이. 가운데는 검은 쇠 몸통 (불씨 보석 · 쇠 띠), 양 끝은 밝은 테를 두른 붉은 타격 덩이 (아래에서 위로 밝아짐) — 타격면에는 맥동하는 열쇠 구멍"""
    d = Design("hammer", "hammer_transcend_lv0", "망치")
    v = d.vox
    haft(v, -16, 9, rings=(-16, -6, 5), wrap=(-5, 5), glow=(6, 9))
    T = 3.5
    v.rect(9, 19, -6, 6, T, M_OBS)
    for z in (-6, 5):  # 타격 덩이를 무는 쇠 띠 + 금 못
        v.rect(9, 19, z, z + 1, T + 0.125, M_IRON)
        for y in (9, 18):
            v.put(y, z, T + 0.25, M_GOLD)
    jewel(d, 14, 0, 2.8, T)
    TC = 4.5
    for z0, z1, zf in ((-12, -6, -12), (6, 12, 11)):
        frame_box(v, 8, 20, z0, z1, TC)
        face_art(v, zf, 17, KEYHOLE, TC)
    v.rect(19, 20, -2, 2, 1.5, M_IRON)
    spike(v, 20, 3, up=True)
    chain(v, padlock(v, -17), 0, 2)
    d.fp_scale = 0.6
    return d


# ---- 방패


def shield():
    """방패 — 크고 각진 연 모양 판. 검은 쇠 테 안쪽을 밝은 테가 한 번 더 두르고, 붉은 판은 보석 둘레가 가장 밝다. 초승달 뿔 문장과 불씨 보석, 그 아래로 용암 줄기 (보석과 함께 열쇠 구멍 꼴).
    위에는 달아오른 가시 셋"""
    d = Design("shield", "shield_transcend_lv0", "방패")
    d.icon_upright = True
    v = d.vox
    xb, xm, xf = 1.0, 1.5, 2.0
    y_lo, y_hi = -12, 16

    def half(y):
        return 9 if y >= 4 else 9 - (5 - y) // 2

    cells = {(y, z) for y in range(y_lo, y_hi) for z in range(-half(y), half(y))}

    def depth(y, z):
        """가장자리에서 몇 칸째 (1 = 가장자리) — 그 줄의 가로 거리와 그 칸의 세로 거리 가운데 작은 쪽"""
        k = 1
        while k < 4 and all(c in cells for c in ((y, z - k), (y, z + k), (y - k, z), (y + k, z))):
            k += 1
        return k

    field = set()
    for y, z in sorted(cells):
        k = depth(y, z)
        g = (y - y_lo) / (y_hi - 1.0 - y_lo)
        v.put(y, z, 0.0, M_OBS, x0=xb, x1=xm)
        if k <= 2:
            v.put(y, z, 0.0, M_OBS, x0=xm, x1=xf + 0.25)
        elif k == 3:
            v.put(y, z, 0.0, M_TRIM, _lv(g, 1, 5), x0=xm, x1=xf + 0.125)
        else:
            near = max(0.0, 1.0 - math.hypot(y + 0.5 - 7.0, z + 0.5) / 11.0)
            v.put(y, z, 0.0, M_CRIM, _lv(0.45 * g + 0.55 * near, 2, 13), x0=xm, x1=xf)
            field.add((y, z))
    for y, z in ((14, -8), (14, 7), (5, -8), (5, 7)):
        v.put(y, z, 0.0, M_GOLD, x0=xm, x1=xf + 0.375)
    for y in range(-9, 4):  # 용암 줄기 (보석 아래로 — 홈)
        for z in (-1, 0):
            if (y, z) in field:
                v.clear(y, z, xm, xf + 0.5)
                v.put(y, z, 0.0, M_LAVA, 1, x0=xm, x1=xf - 0.125)
    v.stamp(12, -6, [
        "H..........H",
        "N..........N",
        "NN........NN",
        "NN........NN",
        "NNN......NNN",
        ".NNN....NNN.",
        ".NNNN..NNNN.",
        "..NNNNNNNN..",
        "....NNNN....",
    ], {"N": {"mat": M_OBS, "x0": xm, "x1": xf + 0.375}, "H": {"mat": M_TRIM, "x0": xm, "x1": xf + 0.25, "aux": 6}})
    glow_up(v, 10, 12, -6, -3, top=4, lo=1, x0=xm)
    glow_up(v, 10, 12, 3, 6, top=4, lo=1, x0=xm)
    for y, z in raster([(7.0 - 3.5, 0.0), (7.0, 3.5), (7.0 + 3.5, 0.0), (7.0, -3.5)]):
        v.put(y, z, 0.0, M_GOLD, x0=xm, x1=xf + 0.5)
    gem(d, 7.0, 0.0, 2.7, 0.5, x=xf + 0.4)
    # 위의 가시 셋 (끝으로 갈수록 달아오름)
    for za, zb, n in ((-1, 1, 3), (-9, -7, 2), (7, 9, 2)):
        for i in range(n):
            v.rect(y_hi + i, y_hi + i + 1, za, zb, 0.0, *heat(2 + 3 * i), x0=xb, x1=xf)
        v.rect(y_hi + n, y_hi + n + 1, za, zb, 0.0, M_TRIM, 6, x0=xb + 0.125, x1=xf - 0.125)
    # 뒤: 손잡이
    v.rect(-3, 3, -1, 1, 0.0, M_DARK, x0=-0.5, x1=0.5)
    for y in (-4, 3):
        v.rect(y, y + 1, -1, 1, 0.0, M_IRON, x0=-0.5, x1=xb)
    d.fp_scale = 0.68
    return lift(d)


# ---- 활


def bow():
    """활 — 굵고 각지게 휜 검은 쇠 두 팔. 시위 쪽 안쪽은 끝으로 갈수록 밝아지는 붉은 줄, 바깥 배에는 밝은 테 (벼린 날) 와 톱니. 시위는 가는 불빛, 줌통 앞에 불씨 보석"""
    d = Design("bow", "bow_transcend_lv0", "활")
    d.icon_upright = True
    v = d.vox
    limb = band_poly([(3.0, -2.0), (8.0, -4.8), (12.5, -4.6), (16.5, -1.8), (19.5, 2.4), (21.6, 5.9)], [1.7, 1.7, 1.6, 1.4, 1.1, 0.7])
    for sg in (1, -1):
        rows = spans(main_part(raster(limb if sg > 0 else [(-y, z) for y, z in limb])))
        for y, zs in rows.items():
            a = abs(y + 0.5)
            g = min(1.0, max(0.0, (a - 3.0) / 18.0))
            for k, z in enumerate(zs):
                if a > 20.0:
                    v.put(y, z, 0.375, M_TRIM, 6)
                elif k == len(zs) - 1 and len(zs) > 1:
                    v.put(y, z, 0.5, M_CRIM, _lv(g, 3, 12))
                elif k == 0 and len(zs) > 2 and 6.0 <= a <= 15.0:
                    v.put(y, z, 0.375, M_TRIM, _lv(g, 1, 5))
                elif g > 0.6:
                    v.put(y, z, 0.75, *heat(_lv((g - 0.6) / 0.4, 0, 8)))
                else:
                    v.put(y, z, 0.75, M_OBS)
        for ya in (8, 12):  # 배의 톱니 (바깥으로)
            y = ya if sg > 0 else -ya - 1
            z = rows[y][0]
            v.put(y, z - 1, 0.5, *heat(5))
            v.put(y + sg, z - 1, 0.5, *heat(8))
            v.put(y + sg, z - 2, 0.375, M_TRIM, 6)
    d.box(-0.125, 0.125, -21.0, 21.0, 5.7, 6.0, m_string, 15, name="string", faces=("west", "east", "north", "south"))
    for y in range(-3, 3):
        v.rect(y, y + 1, -3, -1, 0.75, M_CORD if (y + 3) % 3 == 2 else M_DARK, 6 if (y + 3) % 3 == 2 else 0)
    for y in (-4, 3):
        v.rect(y, y + 1, -4, 0, 1.0, M_IRON)
    v.rect(-2, 2, -5, -3, 1.0, M_OBS)
    gem(d, 0.0, -4.5, 1.6, 1.35)
    return d


# ---- 완드


def claws_x(v, rows, z0=-1, z1=1):
    """앞 · 뒤 (x 쪽) 로 벌어지는 발톱: rows = [(ya, yb, x0, x1)] — 양쪽 (±x) 에 대칭으로"""
    for ya, yb, a, b in rows:
        v.rect(ya, yb, z0, z1, 0.0, M_OBS, x0=a, x1=b)
        v.rect(ya, yb, z0, z1, 0.0, M_OBS, x0=-b, x1=-a)


def wand():
    """완드 — 열쇠. 머리는 굵은 여덟모 쇠 고리 (안쪽 모서리가 붉게 달아오름) 안에 떠 있는 불씨 보석, 자루 아래쪽에는 열쇠 이 둘. 고리 옆 가시에 끊어진 사슬"""
    d = Design("wand", "staff_transcend_lv0", "완드")
    v = d.vox
    haft(v, -16, 29, rings=(-16, -6, 5, 17), wrap=(-5, 5), glow=(22, 28))
    spike(v, -16, 4)
    v.stamp(42, -7, [
        ".....NNNN.....",
        "...NNNNNNNN...",
        "..NNNRRRRNNN..",
        ".NNNR....RNNN.",
        ".NNR......RNN.",
        "NNR........RNN",
        "NNR........RNN",
        "NNR........RNN",
        "NNR........RNN",
        ".NNR......RNN.",
        ".NNNR....RNNN.",
        "..NNNRRRRNNN..",
        "...NNNNNNNN...",
        ".....NNNN.....",
    ], {"N": (M_OBS, 1.0), "R": (M_CRIM, 0.75, 9)})
    glow_up(v, 36, 43, -7, 7, top=6)
    v.rect(28, 29, -2, 2, 1.25, M_GOLD)
    gem(d, 36.0, 0.0, 2.8, 1.4)
    spike(v, 43, 4, up=True)
    for sg in (-1, 1):  # 고리 옆의 가시
        z = -8 if sg < 0 else 7
        v.rect(35, 37, z, z + 1, 0.75, *heat(5))
        v.put(36, z + sg, 0.5, M_TRIM, 6)
    for y0 in (-14, -11):  # 열쇠 이 (날 쪽으로 — 끝이 밝은 테)
        v.rect(y0, y0 + 2, -5, -1, 0.5, M_OBS)
        v.rect(y0, y0 + 2, -6, -5, 0.375, M_TRIM, 3)
    chain(v, 34, 8, 2)
    d.fp_scale = 0.72
    return d


# ---- 홀


def scepter():
    """홀 — 크게 치켜 올라간 굵은 초승달 뿔 (안쪽 모서리는 붉고 끝으로 갈수록 달아오름) 사이에 떠 있는 큰 불씨 보석, 그 위에 작은 조각 하나. 목에는 금 테, 그 밑으로 끊어진 사슬"""
    d = Design("scepter", "scepter_transcend_lv0", "홀")
    v = d.vox
    # 2026-12-23 사용자 "도끼, 홀 아래쪽 손잡이가 김": 손 아래 자루 21 → 11줄
    haft(v, -11, 28, rings=(-11, 8, 18), wrap=(-8, 8), glow=(21, 27))
    spike(v, -11, 4)
    v.stamp(46, -10, [
        "H..................H",
        "N..................N",
        "NN................NN",
        "NN................NN",
        "NNR..............RNN",
        "NNR..............RNN",
        "NNR..............RNN",
        "NNNR............RNNN",
        ".NNR............RNN.",
        ".NNNR..........RNNN.",
        "..NNR..........RNN..",
        "..NNNR........RNNN..",
        "...NNNR......RNNN...",
        "....NNNRR..RRNNN....",
        ".....NNNNRRNNNN.....",
        "......NNNNNNNN......",
        ".......BBBBBB.......",
        ".......BBBBBB.......",
        ".......GGGGGG.......",
        "........BBBB........",
    ], {"H": (M_TRIM, 0.5, 6), "N": (M_OBS, 1.0), "R": (M_CRIM, 0.75, 4), "B": (M_OBS, 1.5), "G": (M_GOLD, 1.625)})
    cid = v._id(M_CRIM)
    for y in range(32, 43):  # 안쪽 붉은 모서리: 위로 갈수록 밝게
        for z in range(-10, 10):
            _repaint(v, y, z, cid, M_CRIM, _lv((y - 32) / 10.0, 3, 12))
    glow_up(v, 38, 46, -10, -6)
    glow_up(v, 38, 46, 6, 10)
    claws_x(v, [(31, 32, 0.5, 1.25), (32, 33, 1.25, 2.0), (33, 35, 2.0, 2.625)])
    gem(d, 39.0, 0.0, 3.5, 1.7)
    gem(d, 46.5, 0.0, 1.2, 0.5, name="shard")
    chain(v, 30, -5, 3)
    d.fp_scale = 0.56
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

