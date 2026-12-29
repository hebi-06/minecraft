#!/usr/bin/env python3
"""칸 판 무기의 면 줄이기 (2026-12-29) — 같은 평면 · 같은 방향의 면을 **구멍 뚫린 그림 한 장** 으로 묶음 (보이는 모습은 그대로).

까닭: 모드 없는 클라이언트는 무기 디자인마다 1인칭 동작 프레임 (잎 1,500 ~ 2,000) 이 저마다 면 목록을 가진다 (claude/first-person-frames.md 「메모리」) —
  힙 = 잎 × (약 250 바이트 + 면 수 × 4). 면 1,000 개짜리 디자인 하나가 약 7.6 MB 라, 컨셉 27 × 종류 10 을 이 굵기로 그리면 런처 기본 2 GB 를 넘는다.
방식: 상자로 묶는 대신 (weapon_laevateinn.build), 평면마다 보이는 칸 면을 그림의 칸으로 옮긴다 — 빈 칸은 알파 0. 면 수가 "모양이 꺾이는 평면의 수" 만큼만 남는다
  (심해 열 종류: 평균 1,000 → 270). 두께는 0.25 단위로 묶고 (QX), 빛 세기는 세 단 (emit_class) 으로 나눈다.
  움직이는 칸 (눈 · 흐르는 빛 · 테) 만 12장짜리 그림 (<이름>_a) 으로, 나머지는 한 장짜리 그림 (<이름>) 으로 — 열두 배 큰 그림 메모리를 움직이는 칸에만 쓴다.
돌린 상자 (보석 · 활시위) 는 상자 그대로.

  model, images, mcmeta, stats = build(design, "sword_c_abyss", "글")    # images = {"0": 그림, "1": 12장 띠 또는 없음}
"""
import math
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_laevateinn as L  # noqa: E402
from weapon_laevateinn import CS, FACE_AXIS, FACES, FRAMES, GX, OX, OY, OZ, XS  # noqa: E402

QX = 2  # 두께를 묶는 칸 (XS = 0.125 단위) → 0.25
COSTS = {False: (700, 420, 300, 220, 160, 110, 70), True: (200, 120, 70, 40, 20)}  # 면 하나를 줄이려고 더 써도 되는 빈 그림 칸 (한 장짜리 · 12장짜리) — 차례로 해 보고 고름
# 고르는 셈 (바이트): 면 하나 = 1인칭 프레임 잎 1,800 × 4 (힙) · 그림 칸 하나 = (GPU 4 + 메모리 4 × 장 수) × 2 (그림 + 내 화면용 사본 SelfRig).
# 힙이 가장 모자라므로 (런처 기본 2 GB) 면의 무게를 두 배로
FACE_BYTES = 2 * 1800 * 4
TEXEL_BYTES = {False: 16, True: 2 * (4 + 4 * FRAMES)}
WIDTHS = (16, 32, 48, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, 384, 448, 512)  # 그림 판의 폭 — 높이는 16 의 배수 (아이템 그림 모음은 2의 거듭제곱이 아니어도 됨)


def emit_class(e):
    """빛 세기 (0 ~ 15) → 세 단"""
    return 0 if e < 5 else 6 if e < 10 else 14


def coarse(v):
    """두께를 QX 칸씩 묶은 칸 판 (반 넘게 찬 묶음 = 참, 재질 = 바깥쪽 칸의 것)"""
    out, aux = np.zeros_like(v.m), np.zeros_like(v.a)
    n = GX // 2 // QX
    for s in range(-n, n):
        i0 = OX + s * QX
        blk, ax = v.m[i0:i0 + QX], v.a[i0:i0 + QX]
        on = (blk > 0).sum(axis=0) * 2 >= QX
        mm, aa = np.zeros(blk.shape[1:], v.m.dtype), np.zeros(blk.shape[1:], v.a.dtype)
        for k in (range(QX - 1, -1, -1) if s >= 0 else range(QX)):
            take = (mm == 0) & (blk[k] > 0)
            mm[take] = blk[k][take]
            aa[take] = ax[k][take]
        out[i0:i0 + QX] = np.where(on, mm, 0)
        aux[i0:i0 + QX] = np.where(on, aa, 0)
    w = L.Vox()
    w.m, w.a, w.mats, w._ids = out, aux, v.mats, v._ids
    return w


class Card:
    """평면 한 장: 면 방향 · 상자 (한 축은 두께 0) · 그림 칸 수 · 빛 · 비침 · 움직임 · 그 카드가 그리는 칸 (kind 번호)"""
    __slots__ = ("face", "lo", "hi", "tw", "th", "emit", "alpha", "anim", "kind", "rot")

    def __init__(self, face, lo, hi, tw, th, emit, alpha, anim, kind):
        self.face, self.lo, self.hi, self.tw, self.th = face, np.array(lo, float), np.array(hi, float), int(tw), int(th)
        self.emit, self.alpha, self.anim, self.kind, self.rot = emit, alpha, anim, kind, None


def _runs(vs, lo, hi, cost):
    """한 줄로 놓인 칸들 (차례 vs · 줄마다 두께 구간 lo ~ hi) 을 카드로 나눔: 면 수 × cost + 그림 칸이 가장 작게"""
    n = len(vs)
    best, cut = [0.0] + [1e18] * n, [0] * (n + 1)
    for j in range(1, n + 1):
        a, b = 10 ** 9, -10 ** 9
        for k in range(j - 1, -1, -1):
            a, b = min(a, lo[k]), max(b, hi[k])
            c = best[k] + cost + (b - a) * (vs[j - 1] - vs[k] + 1)
            if c < best[j]:
                best[j], cut[j] = c, k
    out, j = [], n
    while j > 0:
        out.append((cut[j], j))
        j = cut[j]
    return out[::-1]


def _boxes(mask, cost):
    """옆얼굴 평면의 칸들 → 직사각형 카드 [(y0, y1, z0, z1)]: 이어진 덩어리에서 시작해 합치는 편이 싸면 합침"""
    left = set(zip(*[a.tolist() for a in np.nonzero(mask)]))
    boxes = []
    while left:
        seed = left.pop()
        todo, y0, y1, z0, z1 = [seed], seed[0], seed[0], seed[1], seed[1]
        while todo:
            y, z = todo.pop()
            y0, y1, z0, z1 = min(y0, y), max(y1, y), min(z0, z), max(z1, z)
            for dy in (-1, 0, 1):
                for dz in (-1, 0, 1):
                    c = (y + dy, z + dz)
                    if c in left:
                        left.discard(c)
                        todo.append(c)
        boxes.append((y0, y1 + 1, z0, z1 + 1))
    boxes.sort()

    def area(b):
        return (b[1] - b[0]) * (b[3] - b[2])

    while len(boxes) > 1:
        gain, pick = 0, None
        for i in range(len(boxes)):
            for j in range(i + 1, len(boxes)):
                a, b = boxes[i], boxes[j]
                m = (min(a[0], b[0]), max(a[1], b[1]), min(a[2], b[2]), max(a[3], b[3]))
                g = cost + area(a) + area(b) - area(m)
                if g > gain:
                    gain, pick = g, (i, j, m)
        if pick is None:
            break
        i, j, m = pick
        boxes = [b for k, b in enumerate(boxes) if k not in (i, j)] + [m]
        boxes.sort()
    return boxes


def cards(v, costs):
    """묶은 칸 판 → (카드들, 면마다 보이는 칸 {면: 참 거짓 판}, 칸마다 kind 번호). costs = {움직임: 빈 칸 값}, 없는 쪽은 건너뜀"""
    kinds, key = {}, [0]
    for m in v.mats[1:]:
        k = (emit_class(m.emit), bool(m.alpha), bool(m.anim))
        key.append(kinds.setdefault(k, len(kinds) + 1))
    kind = np.array(key, np.int16)[v.m]
    alpha = np.array([False] + [bool(m.alpha) for m in v.mats[1:]])[v.m]
    occ = v.m > 0
    solid = occ & ~alpha
    out, seen = [], {}
    for face, (axis, sg) in FACE_AXIS.items():
        nb, nbo = np.roll(solid, -sg, axis=axis), np.roll(occ, -sg, axis=axis)
        ex = occ & ~nb & ~(alpha & nbo)
        seen[face] = ex
        other = tuple(a for a in (0, 1, 2) if a != axis)
        for i in np.nonzero(ex.any(axis=other))[0].tolist():
            E, K = np.take(ex, i, axis=axis), np.take(kind, i, axis=axis)
            for (em, al, an), kid in kinds.items():
                if an not in costs:
                    continue
                s = E & (K == kid)
                if not s.any():
                    continue
                cost = costs[an]
                if axis == 0:
                    x = (i + (1 if sg > 0 else 0) - OX) * XS
                    for y0, y1, z0, z1 in _boxes(s, cost):
                        out.append(Card(face, [x, (y0 - OY) * CS, (z0 - OZ) * CS], [x, (y1 - OY) * CS, (z1 - OZ) * CS], z1 - z0, y1 - y0, em, al, an, kid))
                else:
                    xs, vs = np.nonzero(s)
                    uv = np.unique(vs)
                    lo = [int(xs[vs == q].min()) // QX for q in uv]
                    hi = [int(xs[vs == q].max()) // QX + 1 for q in uv]
                    for a, b in _runs(uv.tolist(), lo, hi, cost):
                        x0, x1 = min(lo[a:b]), max(hi[a:b])
                        fx = [(x0 * QX - OX) * XS, (x1 * QX - OX) * XS]
                        q0, q1 = int(uv[a]), int(uv[b - 1]) + 1
                        if axis == 1:
                            y = (i + (1 if sg > 0 else 0) - OY) * CS
                            out.append(Card(face, [fx[0], y, (q0 - OZ) * CS], [fx[1], y, (q1 - OZ) * CS], x1 - x0, q1 - q0, em, al, an, kid))
                        else:
                            z = (i + (1 if sg > 0 else 0) - OZ) * CS
                            out.append(Card(face, [fx[0], (q0 - OY) * CS, z], [fx[1], (q1 - OY) * CS, z], x1 - x0, q1 - q0, em, al, an, kid))
    return out, seen, kind


def paint(v, c, seen, kind):
    """카드의 그림 (장 × 세로 × 가로 × 4) — 그 카드의 칸이 아닌 곳은 알파 0"""
    jj, ii = np.meshgrid(np.arange(c.th), np.arange(c.tw), indexing="ij")
    P = L.face_points(c, c.face, (ii + 0.5) / c.tw, (jj + 0.5) / c.th)
    axis, sign = FACE_AXIS[c.face]
    Q = P.copy()
    Q[:, axis] -= sign * (XS / 2 if axis == 0 else CS / 2)
    ix = np.floor(Q[:, 0] / XS + 1e-6).astype(np.int64) + OX
    iy = np.floor(Q[:, 1] / CS + 1e-6).astype(np.int64) + OY
    iz = np.floor(Q[:, 2] / CS + 1e-6).astype(np.int64) + OZ
    on = seen[c.face][ix, iy, iz] & (kind[ix, iy, iz] == c.kind)
    out = np.zeros((FRAMES if c.anim else 1, c.th * c.tw, 4))
    mid = v.m[ix, iy, iz]
    for f in range(len(out)):
        for i in np.unique(mid[on]):
            sel = on & (mid == i)
            out[f, sel] = np.clip(v.mats[i].fn(L.Cells(v, ix[sel], iy[sel], iz[sel], c.face, f)), 0, 255)
    return np.rint(out).reshape(len(out), c.th, c.tw, 4)


def _skyline(rects, order, W, limit):
    """왼쪽 아래부터 채우기 (윤곽선 — (x, y, 폭) 들): 폭 W 에 다 넣었을 때의 높이와 자리. limit 보다 높아지면 None"""
    sky, pos, top = [(0, 0, W + 1)], [None] * len(rects), 0
    for i in order:
        w, h = rects[i][0] + 1, rects[i][1] + 1
        best = None
        for a in range(len(sky)):
            x, y = sky[a][0], 0
            if x + w > W + 1:
                break
            b, left = a, w
            while left > 0:
                y = max(y, sky[b][1])
                left -= sky[b][2]
                b += 1
            if best is None or (y, x) < best[:2]:
                best = (y, x, a)
        if best is None or best[0] + h - 1 > limit:
            return None
        y, x, a = best
        pos[i] = (x, y)
        top = max(top, y + h - 1)
        out, end = sky[:a] + [(x, y + h, w)], x + w
        for (sx, sy, sw) in sky[a:]:
            if sx + sw > end:
                q = max(sx, end)
                out.append((q, sy, sx + sw - q))
        sky = []
        for seg in out:
            if sky and sky[-1][1] == seg[1]:
                sky[-1] = (sky[-1][0], seg[1], sky[-1][2] + seg[2])
            else:
                sky.append(seg)
    return top, pos


def _pack(rects):
    """사각형들을 가장 작은 판에 (2026-12-30 — 전에는 2의 거듭제곱 판이라 넷 가운데 하나가 빈자리였음). 칸 사이는 한 칸 띔"""
    order = sorted(range(len(rects)), key=lambda i: (-rects[i][1], -rects[i][0], i))
    best = None
    for W in WIDTHS:
        if max(r[0] for r in rects) > W:
            continue
        got = _skyline(rects, order, W, 512 if best is None else min(512, best[0] * best[1] // W))
        if got is None:
            continue
        H = max(16, (got[0] + 15) // 16 * 16)
        if best is None or (W * H, abs(W - H)) < (best[0] * best[1], abs(best[0] - best[1])):
            best = (W, H, got[1])
    if best is None:
        raise SystemExit("그림 판에 들어가지 않음 (카드 %d)" % len(rects))
    return best


def _bleed(strip):
    """빈 칸에 옆 칸 색을 번지게 (알파는 0 그대로 — 밉맵 · 가장자리)"""
    on = (strip[..., 3] > 0).any(axis=0)
    filled = on.copy()
    for _ in range(2):
        grow = filled.copy()
        for dy, dx in ((0, 1), (1, 0), (0, -1), (-1, 0)):
            src = np.roll(filled, (dy, dx), axis=(0, 1))
            take = src & ~grow
            if take.any():
                strip[:, take, :3] = np.roll(strip, (dy, dx), axis=(1, 2))[:, take, :3]
                grow |= take
        filled = grow
    return strip


def _image(strip):
    """장 × 세로 × 가로 × 4 → 그림 (색이 256 안이면 색표 그림 — 색은 그대로)"""
    n, h, w, _ = strip.shape
    a = np.clip(np.rint(strip), 0, 255).astype(np.uint8).reshape(n * h, w, 4)
    a[a[..., 3] == 0] = np.where((a[a[..., 3] == 0][:, :3].sum(axis=1) == 0)[:, None], 0, a[a[..., 3] == 0])
    uniq, inv = np.unique(a.reshape(-1, 4), axis=0, return_inverse=True)
    if len(uniq) > 256:
        return Image.fromarray(a, "RGBA")
    img = Image.fromarray(inv.reshape(n * h, w).astype(np.uint8), "P")
    img.putpalette(uniq.reshape(-1).tolist(), "RGBA")
    return img


def choose(v):
    """빈 칸 값을 바꿔 가며 카드로 나눠 보고 (면 × FACE_BYTES + 그림판 칸 × TEXEL_BYTES) 가 가장 작은 것 → cards 와 같은 꼴"""
    out, seen, kind = [], None, None
    for anim, tries in COSTS.items():
        best = None
        for cost in tries:
            cs, seen, kind = cards(v, {anim: cost})
            if not cs:
                break
            sizes = {}
            for c in cs:  # (좌우 같은 그림은 build 에서 하나로 — 여기서는 크기만: 옆얼굴은 절반)
                sizes[(c.tw, c.th, c.face in ("west", "east"), tuple(c.lo[1:]))] = (c.tw, c.th)
            W, H, _ = _pack(list(sizes.values()))
            score = len(cs) * FACE_BYTES + W * H * TEXEL_BYTES[anim]
            if best is None or score < best[0]:
                best = (score, cs)
        if best:
            out += best[1]
    return out, seen, kind


def build(design, name, credit):
    """Design → (모델 JSON, {"0": 그림, "1": 12장 띠}, mcmeta, 통계)"""
    v = coarse(design.vox)
    cs, seen, kind = choose(v)
    lo, hi = design.bounds()
    k, C0, display = L.hand_display(design, lo, hi)
    tiles = []  # [움직임, 그림 (장 × 세로 × 가로 × 4)]
    refs = []  # 요소마다: (상자 lo, hi, 돌림, 이름, 빛, [(면, 그림 번호, 가로 뒤집음)], 비침)
    index = {}

    def tile(arr, anim):
        """같은 그림 (가로로 뒤집은 것도) 은 한 번만"""
        key = (anim, arr.shape, arr.tobytes())
        if key in index:
            return index[key]
        flip = arr[:, :, ::-1]
        index[key] = (len(tiles), False)
        index.setdefault((anim, flip.shape, flip.tobytes()), (len(tiles), True))
        tiles.append((anim, arr))
        return index[key]

    for c in cs:
        t, fl = tile(paint(v, c, seen, kind), c.anim)
        refs.append((c.lo, c.hi, None, None, c.emit, [(c.face, t, fl)], c.alpha))
    for p in design.parts:  # 따로 놓은 상자 (돌린 보석 · 활시위 · 빛살)
        dens = p.attrs.get("D", 1.0 / CS)
        fs = []
        for face in p.attrs.get("faces", FACES):
            du, dv = L.face_dims(p, face)
            tw, th = max(1, min(240, int(math.ceil(du * dens - 0.26)))), max(1, min(240, int(math.ceil(dv * dens - 0.26))))
            jj, ii = np.meshgrid(np.arange(th), np.arange(tw), indexing="ij")
            Qb = L.face_points(p, face, (ii + 0.5) / tw, (jj + 0.5) / th)
            Q = (Qb - p.lo) / np.maximum(p.hi - p.lo, 1e-9)
            P = (Qb - np.array(p.rot[2], float)) @ p.matrix().T + np.array(p.rot[2], float) if p.rot else Qb
            anim = not p.attrs.get("static")
            arr = np.stack([np.clip(p.mat(L.Ctx(p, face, P, Q, np.ravel(ii), np.ravel(jj), tw, th, f)), 0, 255).reshape(th, tw, 4) for f in range(FRAMES if anim else 1)])
            arr = np.rint(arr)
            if anim and (arr == arr[:1]).all():
                anim, arr = False, arr[:1]
            t, fl = tile(arr, anim)
            fs.append((face, t, fl))
        refs.append((p.lo, p.hi, p.rot, p.name, emit_class(p.emit), fs, bool(p.attrs.get("alpha"))))
    images, place, sizes = {}, {}, {}
    for anim, slot in ((False, "0"), (True, "1")):
        ids = [i for i, (a, _) in enumerate(tiles) if a == anim]
        if not ids:
            continue
        W, H, pos = _pack([(tiles[i][1].shape[2], tiles[i][1].shape[1]) for i in ids])
        strip = np.zeros((FRAMES if anim else 1, H, W, 4))
        for i, (px, py) in zip(ids, pos):
            arr = tiles[i][1]
            strip[:, py:py + arr.shape[1], px:px + arr.shape[2]] = arr
            place[i] = (slot, px, py, arr.shape[2], arr.shape[1])
        images[slot] = _image(_bleed(strip))
        sizes[slot] = (W, H)
    if "0" not in images:  # (움직이는 칸만 있는 디자인은 없지만 — 그림 0 은 늘 있어야 함)
        raise SystemExit("한 장짜리 그림이 없음: " + name)
    elements = []
    for lo_, hi_, rot, nm, em, fs, al in [r for r in refs if not r[6]] + [r for r in refs if r[6]]:
        el = {"name": nm} if nm else {}
        el["from"] = [round(float(q), 4) for q in k * np.array(lo_) + C0]
        el["to"] = [round(float(q), 4) for q in k * np.array(hi_) + C0]
        if rot:
            el["rotation"] = {"origin": [round(float(q), 4) for q in k * np.array(rot[2], float) + C0], "axis": rot[0], "angle": float(rot[1]), "rescale": False}
        el["faces"] = {}
        for face, t, fl in fs:
            slot, px, py, tw, th = place[t]
            W, H = sizes[slot]
            u0, u1 = px * 16.0 / W, (px + tw) * 16.0 / W
            if fl:
                u0, u1 = u1, u0
            el["faces"][face] = {"uv": [round(u0, 5), round(py * 16.0 / H, 5), round(u1, 5), round((py + th) * 16.0 / H, 5)], "texture": "#" + slot}
        if em:
            el["light_emission"] = em
        elements.append(el)
    tex = {"0": "rpg:item/model/" + name}
    if "1" in images:
        tex["1"] = "rpg:item/model/" + name + "_a"
    tex["particle"] = tex["0"]
    model = {"credit": credit, "textures": tex, "elements": elements, "display": display}
    mcmeta = None
    if "1" in images:
        W, H = sizes["1"]
        mcmeta = {"animation": {"width": W, "height": H, "frametime": L.FRAMETIME, "interpolate": True, "frames": list(range(FRAMES))}}
    stats = {"elements": len(elements), "faces": sum(len(e["faces"]) for e in elements), "static": sizes.get("0"), "anim": sizes.get("1"), "k": round(k, 4)}
    return model, images, mcmeta, stats


def textures(images, frame=0):
    """미리 보기용: {"#0": 배열, "#1": 그 장의 배열}"""
    out = {}
    for slot, img in images.items():
        a = np.asarray(img.convert("RGBA"))
        if slot == "1":
            h = a.shape[0] // FRAMES
            a = a[h * frame:h * (frame + 1)]
        out["#" + slot] = a
    return out
