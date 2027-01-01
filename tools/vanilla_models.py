#!/usr/bin/env python3
"""모드 없는 클라이언트의 몬스터 · 보스 · 소품 모델 (2026-11-07 로드맵 1번 2단계) — 베드락 모델 (assets/mmorpg/bedrock/entities.json)
의 뼈마다 자바 아이템 모델. 서버 (mmorpg.fabric.vanilla.VanillaModels) 가 뼈마다 아이템 표시 엔티티를 띄우고 동작 (core bedrock.Animator —
클라이언트 BedrockRenderer 와 같은 계산) 으로 틱마다 변환을 줌.

좌표 (j 공간 — weapon_models.to3 와 같은 x 거울: j = (-x, y, z) 베드락, 픽셀): 뼈 가운데 (pivot) 에서 본 상자.
모델 좌표 m = k · local + c0 (자바 상자 한계 -16 ~ 32 안 — k ≤ 1, 상자 묶음 가운데가 모델 가운데 8, 8, 8 에).
아이템 표시는 m 을 (m / 16 - 0.5) 블록에 그리므로 서버의 표시 변환 = 몸 · 뼈 사슬 (블록) · S(1 / (16 k)) · T(8 - c0) (픽셀).
면 UV 는 geo_tex.box_faces (베드락 면 이름 = 자바 면 이름 — x 거울로 east · west 가 맞음) 를 텍스처 UV 단위 → 0 ~ 16 으로.

만드는 것 (src/main/resources — 손으로 고치지 않음):
- assets/rpg/models/item/vmob/<모델>/<뼈>.json — 뼈의 상자 (텍스처 #0 = 그 모델의 첫 텍스처)
- assets/rpg/models/item/vmob/<모델>/<뼈>_glow.json — 빛나는 칸 겹 (같은 상자 0.02 픽셀 부풀림 · light_emission 15 · _glow 텍스처) — 빛나는 텍스처만.
  2026-12-30 면마다 빛나는 칸이 든 만큼만 잘라 얇은 판으로 (GlowSheet) — 아래 _glow.png 와 짝
- assets/rpg/models/item/vmob/<모델>/<텍스처>/<뼈>[_glow].json — 텍스처가 여럿인 엔티티의 다른 텍스처 (parent + 텍스처만)
- assets/rpg/items/vmob/... — 아이템 정의 (위 모델 하나씩)
- assets/rpg/textures/item/vmob/<텍스처>.png — assets/mmorpg/textures/entity 의 것을 아이템 그림 모음 (atlas) 안으로 복사
- assets/rpg/textures/item/vmob/<모델>_glow.png (다른 텍스처는 <모델>_<텍스처>_glow.png) — 빛나는 칸만 모은 작은 판. 전에는 _emissive 텍스처를 통째로 복사해서
  아이템 그림 모음 (8192 × 4096 = 33.5 M 칸) 의 7.1 M 칸을 차지했는데 그 97% 가 빈 칸이었음 (무기 디자인이 늘며 모음이 넘칠 뻔함)
- mmorpg/vanilla_models.json — 서버용 목록 (모델마다 뼈 → 모델 경로 · k · c0 · 빛 겹, 텍스처 경로 → 이름)

  python3 tools/vanilla_models.py           # 만들기
  python3 tools/vanilla_models.py --check   # 만들지 않고 숫자만
"""
import argparse
import json
import math
import os
import re
import shutil
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import geo_tex  # noqa: E402
import tex_compact  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "src", "main", "resources")
SRC = os.path.join(RES, "assets", "mmorpg", "bedrock", "entities.json")
TEX_SRC = os.path.join(RES, "assets", "mmorpg")
OUT_MODELS = os.path.join(RES, "assets", "rpg", "models", "item", "vmob")
OUT_ITEMS = os.path.join(RES, "assets", "rpg", "items", "vmob")
OUT_TEX = os.path.join(RES, "assets", "rpg", "textures", "item", "vmob")
OUT_MANIFEST = os.path.join(RES, "mmorpg", "vanilla_models.json")

EXTENT_MIN, EXTENT_MAX = -16.0, 32.0
GLOW_INFLATE = 0.02


def slug(s):
    s = re.sub(r"[^a-z0-9_]+", "_", s.lower()).strip("_")
    return s or "x"


def model_path(geo_id):
    """geometry.rpg.boss.surtr → boss_surtr"""
    short = geo_id.split("geometry.", 1)[-1]
    if short.startswith("rpg."):
        short = short[4:]
    return slug(short)


def tex_slug(tex_path):
    """textures/entity/rpg/bosses/surtr → bosses_surtr"""
    p = tex_path.split("textures/entity/", 1)[-1]
    if p.startswith("rpg/"):
        p = p[4:]
    return slug(p)


def to3(v):
    return np.array([-float(v[0]), float(v[1]), float(v[2])])


def cube_rot(geo, b, ci, c, P):
    """상자 회전 (2026-12-04 PC 보스) → (축, 자바 각, j 공간 회전 중심 — 뼈 가운데에서) · 한 축 · 22.5° 단위 · ±45° 로 맞춤 (어긋남이 큰 것은
    tools/pc_bosses.py 가 미리 자식 뼈로 옮김). 자바 각 = 베드락 x · y 는 반대, z 는 그대로 (VanillaModels 뼈 회전 Rz(z) · Ry(-y) · Rx(-x) 와 같은 규칙)"""
    rot = c.get("rotation")
    if not rot or all(abs(float(x)) < 1e-9 for x in rot):
        return None
    nz = [(i, float(a)) for i, a in enumerate(rot) if abs(float(a)) > 1e-9]
    where = f"{geo['description']['identifier']} 뼈 {b['name']} 상자 {ci}"
    if len(nz) != 1:
        raise SystemExit(f"{where}: 두 축 회전 {rot} — 자식 뼈로 옮겨야 함")
    i, a = nz[0]
    axis = "xyz"[i]
    ja = {"x": -a, "y": -a, "z": a}[axis]
    sn = min(geo_tex.ALLOWED_ANGLES, key=lambda x: abs(x - ja))
    if abs(sn - ja) > 11.25 + 1e-6:
        raise SystemExit(f"{where}: 회전 {a}° 는 ±45° 밖 — 자식 뼈로 옮겨야 함")
    if sn == 0:
        return None
    return axis, sn, to3(c.get("pivot") or [0, 0, 0]) - P


def bone_cubes(geo, b):
    """뼈의 상자 → [(f, t, faces, rot)] j 공간 · 뼈 가운데에서 (픽셀). rot = 상자 회전 (cube_rot) 또는 None"""
    P = to3(b.get("pivot") or [0, 0, 0])
    out = []
    for ci, c in enumerate(b.get("cubes") or []):
        rot = cube_rot(geo, b, ci, c, P)
        o = [float(x) for x in c["origin"]]
        s = [float(x) for x in c["size"]]
        g = float(c.get("inflate", 0) or 0)
        lo = [o[i] - g for i in range(3)]
        hi = [o[i] + s[i] + g for i in range(3)]
        uv = c.get("uv")
        if isinstance(uv, dict):
            faces = {}
            for f in geo_tex.FACES:
                fd = uv.get(f)
                if not fd:
                    continue
                fu, fv = (float(x) for x in fd["uv"])
                fw, fh = (float(x) for x in fd.get("uv_size", [1, 1]))
                faces[f] = (fu, fv, fw, fh)
        else:
            u, v = (float(x) for x in (uv or [0, 0]))
            faces = geo_tex.box_faces(u, v, s, bool(c.get("mirror", b.get("mirror", False))))
        a = to3(lo) - P
        z = to3(hi) - P
        out.append((np.minimum(a, z), np.maximum(a, z), faces, rot))
    return out


def folded_cubes(geo, B, A):
    """2026-12-04 묶은 뼈 B (geometry description.vanilla_fold — 크라켄 촉수 마디) 의 상자를 부모 A 의 j 공간으로: B 의 쉬는 자리 · 쉬는 회전을 거침.
    쉬는 회전은 가장 큰 축 하나를 22.5° 단위 (±45°) 로 맞춤 (상자 제 회전이 같은 축이면 더함, 다른 축이면 큰 쪽) — 바닐라 근사"""
    if A["name"] in (geo["description"].get("vanilla_fold") or {}):
        raise SystemExit(f"{geo['description']['identifier']}: 묶음이 이어짐 {B['name']} → {A['name']}")
    d = to3(B.get("pivot") or [0, 0, 0]) - to3(A.get("pivot") or [0, 0, 0])
    rx, ry, rz = (float(x) for x in (B.get("rotation") or [0, 0, 0]))
    ja = {"x": -rx, "y": -ry, "z": rz}
    axis = max(ja, key=lambda a: abs(ja[a]))
    ang = ja[axis]

    def snap(a):
        a = max(-45.0, min(45.0, a))
        return min(geo_tex.ALLOWED_ANGLES, key=lambda x: abs(x - a))
    out = []
    for f, t, faces, rot in bone_cubes(geo, B):
        r = None
        if abs(ang) > 1e-6:
            if rot is not None and rot[0] != axis and abs(rot[1]) > abs(ang):
                r = (rot[0], rot[1], rot[2] + d)
            else:
                sn = snap(ang + (rot[1] if rot is not None and rot[0] == axis else 0.0))
                if sn != 0:
                    r = (axis, sn, d.copy())
        elif rot is not None:
            r = (rot[0], rot[1], rot[2] + d)
        out.append((f + d, t + d, faces, r))
    return out


def fit(cubes):
    lo = np.full(3, 1e9)
    hi = np.full(3, -1e9)
    for f, t, _, _ in cubes:
        lo, hi = np.minimum(lo, f), np.maximum(hi, t)
    extent = float(np.max(hi - lo))
    room = EXTENT_MAX - EXTENT_MIN - 1.0
    k = min(1.0, room / max(extent, 1e-6))
    c0 = 8.0 - k * (lo + hi) / 2
    return k, c0


def elements(cubes, k, c0, tw, th):
    su, sv = 16.0 / tw, 16.0 / th
    els = []
    for f, t, faces, rot in cubes:
        mf = k * f + c0
        mt = k * t + c0
        assert np.all(mf >= EXTENT_MIN - 1e-6) and np.all(mt <= EXTENT_MAX + 1e-6), (mf, mt)
        fs = {}
        for name, (u, v, w, h) in faces.items():
            fs[name] = {"uv": [round(u * su, 5), round(v * sv, 5), round((u + w) * su, 5), round((v + h) * sv, 5)], "texture": "#0"}
        if not fs:
            continue
        el = {"from": [round(float(x), 4) for x in mf], "to": [round(float(x), 4) for x in mt], "faces": fs}
        if rot is not None:
            axis, ang, piv = rot
            el["rotation"] = {"origin": [round(float(x), 4) for x in k * piv + c0], "axis": axis, "angle": ang, "rescale": False}
        els.append(el)
    return els


def glow_area(img, tw, th):
    """면 사각형 안의 빛나는 픽셀 수 (텍스처 칸 단위) — 묶은 촉수의 작은 발광점은 바닐라 빛 겹을 띄우지 않음 (description.vanilla_glow_min)"""
    a = np.array(img.convert("RGBA"))[:, :, 3] > 0
    H, W = a.shape
    sx, sy = W / tw, H / th

    def area(u, v, w, h):
        x0, x1 = sorted((u * sx, (u + w) * sx))
        y0, y1 = sorted((v * sy, (v + h) * sy))
        x0, y0 = max(0, int(math.floor(x0))), max(0, int(math.floor(y0)))
        x1, y1 = min(W, int(math.ceil(x1))), min(H, int(math.ceil(y1)))
        return 0 if x1 <= x0 or y1 <= y0 else int(a[y0:y1, x0:x1].sum() / (sx * sy))
    return area


class GlowSheet:
    """한 모델의 빛나는 칸만 모은 판: 면 사각형마다 빛나는 칸의 테두리만큼 잘라 (모든 텍스처의 합집합 — 다른 텍스처도 같은 UV 를 씀) 빈틈없이 다시 놓음"""

    def __init__(self, imgs, tw, th):
        self.imgs = {t: np.array(im.convert("RGBA")) for t, im in imgs.items()}
        shapes = {a.shape for a in self.imgs.values()}
        assert len(shapes) == 1, shapes
        self.H, self.W = next(iter(shapes))[:2]
        self.sx, self.sy = self.W / tw, self.H / th
        self.lit = np.any([a[:, :, 3] > 0 for a in self.imgs.values()], axis=0)
        self.tiles = {}  # 픽셀 사각형 → 판 위 자리 (pack 뒤)

    def cut(self, u, v, w, h):
        """면 UV → (가로 비율 구간, 세로 비율 구간, 픽셀 사각형) 또는 None (빛나는 칸 없음)"""
        if abs(w) < 1e-9 or abs(h) < 1e-9:
            return None
        x0, x1 = sorted((u * self.sx, (u + w) * self.sx))
        y0, y1 = sorted((v * self.sy, (v + h) * self.sy))
        a, b = max(0, int(math.floor(x0 + 1e-6))), max(0, int(math.floor(y0 + 1e-6)))
        c, d = min(self.W, int(math.ceil(x1 - 1e-6))), min(self.H, int(math.ceil(y1 - 1e-6)))
        if c <= a or d <= b:
            return None
        ys, xs = np.nonzero(self.lit[b:d, a:c])
        if len(ys) == 0:
            return None
        px = (a + int(xs.min()), b + int(ys.min()), a + int(xs.max()) + 1, b + int(ys.max()) + 1)
        s = sorted((min(1.0, max(0.0, (q / self.sx - u) / w)) for q in (px[0], px[2])))
        t = sorted((min(1.0, max(0.0, (q / self.sy - v) / h)) for q in (px[1], px[3])))
        self.tiles.setdefault(px, None)
        return s, t, px

    def pack(self):
        order = sorted(self.tiles, key=lambda p: (p[1] - p[3], p[0] - p[2], p))
        best = None
        for W in (16, 32, 48, 64, 96, 128, 192, 256, 384, 512):
            pos, x, y, row = {}, 0, 0, 0
            for p in order:
                w, h = p[2] - p[0], p[3] - p[1]
                if w > W:
                    pos = None
                    break
                if x + w > W:
                    x, y, row = 0, y + row + 1, 0
                pos[p] = (x, y)
                x += w + 1
                row = max(row, h)
            if pos is None:
                continue
            H = (y + row + 15) // 16 * 16
            if best is None or (W * H, abs(W - H)) < (best[0] * best[1], abs(best[0] - best[1])):
                best = (W, H, pos)
        self.w, self.h, self.tiles = best

    def image(self, t):
        out = np.zeros((self.h, self.w, 4), np.uint8)
        for (a, b, c, d), (x, y) in self.tiles.items():
            out[y:y + d - b, x:x + c - a] = self.imgs[t][b:d, a:c]
        out[out[:, :, 3] == 0] = 0
        return Image.fromarray(out, "RGBA")

    def uv(self, u, v, w, h, s, t, px):
        """잘린 면의 자바 UV (0 ~ 16)"""
        x, y = self.tiles[px]
        q = [(x + (u + s[i] * w) * self.sx - px[0]) * 16.0 / self.w for i in (0, 1)]
        r = [(y + (v + t[i] * h) * self.sy - px[1]) * 16.0 / self.h for i in (0, 1)]
        return [round(q[0], 5), round(r[0], 5), round(q[1], 5), round(r[1], 5)]


def glow_cuts(cubes, sheet):
    """상자마다 빛나는 면 [(상자 번호, 면 이름, UV, 자른 것)]"""
    out = []
    for i, (_, _, faces, _) in enumerate(cubes):
        for name, (u, v, w, h) in faces.items():
            c = sheet.cut(u, v, w, h)
            if c is not None:
                out.append((i, name, (u, v, w, h), c))
    return out


def glow_elements(cubes, cuts, k, c0, sheet, inflate, light, flat=False):
    """빛나는 면마다 잘린 만큼의 얇은 판 (면의 가로 · 세로가 가는 쪽은 자바 FaceBakery — tools/weapon_laevateinn.face_points 와 같음)"""
    els = []
    for i, name, rect, (s, t, px) in cuts:
        f, to, _, rot = cubes[i]
        lo, hi = k * (f - inflate) + c0, k * (to + inflate) + c0
        a, b = lo.copy(), hi.copy()
        d = hi - lo
        if name in ("north", "south", "up", "down"):  # 가로 = x
            a[0], b[0] = (hi[0] - s[1] * d[0], hi[0] - s[0] * d[0]) if name == "north" else (lo[0] + s[0] * d[0], lo[0] + s[1] * d[0])
        else:  # 가로 = z
            a[2], b[2] = (hi[2] - s[1] * d[2], hi[2] - s[0] * d[2]) if name == "east" else (lo[2] + s[0] * d[2], lo[2] + s[1] * d[2])
        if name == "up":
            a[2], b[2] = lo[2] + t[0] * d[2], lo[2] + t[1] * d[2]
        elif name == "down":
            a[2], b[2] = hi[2] - t[1] * d[2], hi[2] - t[0] * d[2]
        else:
            a[1], b[1] = hi[1] - t[1] * d[1], hi[1] - t[0] * d[1]
        axis, top = {"west": (0, False), "east": (0, True), "down": (1, False), "up": (1, True), "north": (2, False), "south": (2, True)}[name]
        a[axis] = b[axis] = hi[axis] if top else lo[axis]
        assert np.all(a >= EXTENT_MIN - 1e-6) and np.all(b <= EXTENT_MAX + 1e-6), (a, b)
        el = {"from": [round(float(x), 4) for x in a], "to": [round(float(x), 4) for x in b],
              "faces": {name: {"uv": sheet.uv(*rect, s, t, px), "texture": "#0", **({"tintindex": 0} if flat else {})}}}
        if rot is not None:
            ax, ang, piv = rot
            el["rotation"] = {"origin": [round(float(x), 4) for x in k * piv + c0], "axis": ax, "angle": ang, "rescale": False}
        el["light_emission"] = light
        els.append(el)
    return els


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as fh:
        json.dump(obj, fh, ensure_ascii=False, separators=(",", ":"))
        fh.write("\n")


# 빛 겹을 어느 쪽에서 봐도 제 색으로 (2027-01-02 큰 덩어리 보스 — description.vanilla_glow_flat): 면에 이 색 (흰색과 거의 같음) 을 물들이면 shaders/core/item.vsh 가 방향 그늘을 약하게 함
GLOW_TINT = 0xFDFEFB


def item_def(path, model_id, flat=False):
    write_json(path, {"model": {"type": "minecraft:model", "model": model_id, **({"tints": [{"type": "minecraft:constant", "value": GLOW_TINT}]} if flat else {})}})


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()

    data = json.load(open(SRC, encoding="utf-8"))
    models = data["models"]
    emissive = set(data.get("emissive") or [])
    # 모델마다 쓰는 텍스처 (엔티티 순서 — 첫 텍스처가 기본)
    tex_of = {}
    for eid, e in data["entities"].items():
        geos = list((e.get("geometry") or {}).values())
        texs = list((e.get("textures") or {}).values())
        for g in geos:
            lst = tex_of.setdefault(g, [])
            for t in texs:
                if t not in lst:
                    lst.append(t)

    if not args.check:
        for d in (OUT_MODELS, OUT_ITEMS, OUT_TEX):
            if os.path.isdir(d):
                shutil.rmtree(d)

    manifest = {"models": {}, "textures": {}}
    n_models = n_bones = n_glow = n_cubes = glow_px = 0
    used_tex = set()
    for gid, geo in sorted(models.items()):
        texs = tex_of.get(gid)
        if not texs:
            continue
        desc = geo["description"]
        tw, th = float(desc.get("texture_width", 64)), float(desc.get("texture_height", 64))
        mp = model_path(gid)
        bones_out = {}
        names = set()
        glow_imgs = {}
        # 2026-12-26 vanilla_glow_base (pc_bosses vglow_base — 이미르): 다른 텍스처 (균열 셋) 도 기본 텍스처의 빛 겹을 씀 — 아이템 그림 모음 (8192 × 4096) 에
        # 상태마다 빛 텍스처를 넣지 않음 (모드 클라이언트는 상태 빛 텍스처를 그대로 씀)
        glow_base = bool(desc.get("vanilla_glow_base"))
        flat = bool(desc.get("vanilla_glow_flat"))
        for t in texs:
            if glow_base and t != texs[0]:
                continue
            gp = os.path.join(TEX_SRC, t + "_emissive.png")
            if t in emissive and os.path.exists(gp):
                glow_imgs[t] = Image.open(gp)
        sheet = GlowSheet(glow_imgs, tw, th) if glow_imgs else None
        glow_jobs = []
        fold = dict(desc.get("vanilla_fold") or {})
        by_name = {b["name"]: b for b in geo["bones"]}
        kids = {}
        for cn, pn in fold.items():
            if cn not in by_name or pn not in by_name:
                raise SystemExit(f"{gid}: 묶을 뼈가 없음 {cn} → {pn}")
            kids.setdefault(pn, []).append(cn)
        for b in geo["bones"]:
            if b["name"] in fold:
                continue
            cubes = bone_cubes(geo, b)
            for cn in kids.get(b["name"], []):
                cubes += folded_cubes(geo, by_name[cn], b)
            if not cubes:
                continue
            bn = slug(b["name"])
            while bn in names:
                bn += "_"
            names.add(bn)
            k, c0 = fit(cubes)
            base_tex = texs[0]
            els = elements(cubes, k, c0, tw, th)
            n_cubes += len(cubes)
            rel = f"{mp}/{bn}"
            glow = False
            if not args.check:
                write_json(os.path.join(OUT_MODELS, rel + ".json"),
                           {"textures": {"0": f"rpg:item/vmob/{tex_slug(base_tex)}", "particle": f"rpg:item/vmob/{tex_slug(base_tex)}"},
                            "elements": els})
                item_def(os.path.join(OUT_ITEMS, rel + ".json"), f"rpg:item/vmob/{rel}")
            # 빛 겹: 기본 텍스처가 빛나면 (다른 텍스처는 같은 상자 · 그 텍스처의 빛). vanilla_glow_min (텍셀) 보다 작게 빛나는 뼈는 겹 없이
            gmin = float(desc.get("vanilla_glow_min") or 0)
            small = False
            if glow_imgs and gmin > 0:
                areas = [glow_area(img, tw, th) for img in glow_imgs.values()]
                tot = max(sum(ar(u, v, w, h) for _, _, faces, _ in cubes for (u, v, w, h) in faces.values()) for ar in areas)
                small = tot < gmin
            if glow_imgs and not small:
                cuts = glow_cuts(cubes, sheet)
                if cuts:
                    glow = True
                    n_glow += 1
                    glow_jobs.append((bn, cubes, cuts, k, c0))
            # 다른 텍스처
            if not args.check:
                for t in texs[1:]:
                    ts = tex_slug(t)
                    write_json(os.path.join(OUT_MODELS, f"{mp}/{ts}/{bn}.json"),
                               {"parent": f"rpg:item/vmob/{rel}", "textures": {"0": f"rpg:item/vmob/{ts}", "particle": f"rpg:item/vmob/{ts}"}})
                    item_def(os.path.join(OUT_ITEMS, f"{mp}/{ts}/{bn}.json"), f"rpg:item/vmob/{mp}/{ts}/{bn}")
            bones_out[b["name"]] = {"model": bn, "k": round(k, 6), "c0": [round(float(x), 5) for x in c0], "glow": glow}
            n_bones += 1
        if glow_jobs:
            sheet.pack()
            first = texs[0] if texs[0] in glow_imgs else next(iter(glow_imgs))

            def glow_name(t):
                return f"{mp}_glow" if t == first else f"{mp}_{tex_slug(t)}_glow"
            glow_px += sheet.w * sheet.h * len(glow_imgs)
            if not args.check:
                os.makedirs(OUT_TEX, exist_ok=True)
                for t in glow_imgs:
                    sheet.image(t).save(os.path.join(OUT_TEX, glow_name(t) + ".png"), optimize=True)
                for bn, cubes, cuts, k, c0 in glow_jobs:
                    g = f"rpg:item/vmob/{glow_name(first)}"
                    write_json(os.path.join(OUT_MODELS, f"{mp}/{bn}_glow.json"),
                               {"textures": {"0": g, "particle": g}, "elements": glow_elements(cubes, cuts, k, c0, sheet, GLOW_INFLATE / max(k, 1e-6), 15, flat)})
                    item_def(os.path.join(OUT_ITEMS, f"{mp}/{bn}_glow.json"), f"rpg:item/vmob/{mp}/{bn}_glow", flat)
                    for t in texs[1:]:
                        ts = tex_slug(t)
                        g = f"rpg:item/vmob/{glow_name(t if t in glow_imgs else first)}"
                        write_json(os.path.join(OUT_MODELS, f"{mp}/{ts}/{bn}_glow.json"),
                                   {"parent": f"rpg:item/vmob/{mp}/{bn}_glow", "textures": {"0": g, "particle": g}})
                        item_def(os.path.join(OUT_ITEMS, f"{mp}/{ts}/{bn}_glow.json"), f"rpg:item/vmob/{mp}/{ts}/{bn}_glow", flat)
        for t in texs:
            used_tex.add(t)
        manifest["models"][gid] = {"path": mp, "textures": [tex_slug(t) for t in texs], "bones": bones_out, **({"fold": fold} if fold else {})}
        n_models += 1

    for t in sorted(used_tex):
        ts = tex_slug(t)
        manifest["textures"][t] = ts
        if args.check:
            continue
        src = os.path.join(TEX_SRC, t + ".png")
        os.makedirs(OUT_TEX, exist_ok=True)
        shutil.copy(src, os.path.join(OUT_TEX, ts + ".png"))

    if not args.check:
        write_json(OUT_MANIFEST, manifest)
    print(f"models {n_models}, bones {n_bones} (glow {n_glow}), cubes {n_cubes}, textures {len(used_tex)}, glow sheets {glow_px / 1e6:.2f} Mpx")
    if not args.check:
        tex_compact.compact(("vmob",))  # 몸 그림도 쓰는 칸만 (2026-12-30 — 몹 그림 절반이 빈자리였음)


if __name__ == "__main__":
    main()
