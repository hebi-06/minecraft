#!/usr/bin/env python3
"""레바테인 무기의 재질 그림 — 검은 날 · 붉게 달아오른 결 (2026-12-12 사용자 "레바테인 컨셉의 디자인 이런 느낌으로 할거임").

자리표 그림이다 (진짜 레바테인 디자인은 사용자가 Claude Design 에서 만듦). 모양은 그 종류의 초월 디자인 (사용자 디자인 — tools/weapon_art/<종류>_transcend_lv0)
그대로 두고 재질만 새로 칠한다: 쇠 · 날 = 검은 화산유리 (식은 용암) + 갈라진 틈으로 달아오른 붉은 결, 빛나던 부분 (보석 · 빛 · 효과) = 녹은 불덩이,
손잡이 = 그을린 가죽, 금테 = 검붉은 쇠.

방법 (tools/weapon_concept_art.py 가 부름):
- 부모에서 반투명이던 효과 상자: 몸 위에 겹친 것은 검붉은 아지랑이, 허공의 가는 것 (번개 · 잎) 은 불덩이 줄기, 허공의 넓은 판 (연기) 은 결만 남기고 투명.
- 부모 모델 (assets/rpg/models/item/model/<디자인>.json) 의 상자를 그대로 쓰되 면마다 텍스처 자리를 새로 잡는다 (상자 치수 × DENSITY 칸 — 부모 텍스처는
  여러 면이 같은 칸을 나눠 써서 결을 그릴 수 없음). 결은 모델 공간의 3차원 무늬 (세포 무늬의 경계 = 갈라진 틈) 라 상자 · 면이 달라도 이어진다.
- 결의 밝기는 날을 따라 흐르듯 맥동 (FRAMES 프레임 · .png.mcmeta — interpolate), 날 끝으로 갈수록 뜨거움. 텍스처는 색 255개의 팔레트 그림 (파일 크기).
- 검은 날 · 불덩이 상자는 light_emission 15 (어두운 곳에서도 결이 빛남 — 검은 바탕은 밝혀도 검음), 손잡이 · 테는 빛나지 않음.
- 아이콘 (32×32) 은 그 디자인의 아이콘을 같은 재질로 다시 칠함 (윤곽 그대로).

  python3 tools/weapon_ember_style.py --preview out.png [종류 …]    # 지금 assets 의 부모 모델로 만든 모습 (옆 · 비스듬히) + 아이콘 — 확인용
"""
import argparse
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ART = os.path.join(ROOT, "tools", "weapon_art")
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg")

DENSITY = 2.0  # 모델 한 칸에 텍스처 칸 수
FRAMES = 12
FRAMETIME = 3
ATLAS_SIZES = [(64, 64), (128, 64), (128, 128), (256, 128), (256, 256)]
FACES = ("north", "south", "west", "east", "up", "down")

OBS_BASE = np.array([21.0, 18.0, 24.0])
OBS_LIGHT = np.array([58.0, 52.0, 68.0])
OBS_DARK = np.array([9.0, 8.0, 11.0])
TRIM_BASE = np.array([56.0, 44.0, 46.0])
TRIM_LIGHT = np.array([112.0, 86.0, 78.0])
GRIP_BASE = np.array([30.0, 23.0, 23.0])
GRIP_LIGHT = np.array([60.0, 42.0, 38.0])
HALO = np.array([128.0, 14.0, 10.0])
HAZE = np.array([168.0, 24.0, 14.0])
# 달아오른 정도 0 ~ 1 → 색 (검붉음 → 붉음 → 주황 → 노란 흰빛)
RAMP_X = np.array([0.0, 0.32, 0.6, 0.82, 1.0])
RAMP_C = np.array([[54.0, 5.0, 8.0], [142.0, 12.0, 12.0], [218.0, 30.0, 18.0], [255.0, 82.0, 28.0], [255.0, 176.0, 96.0]])
# 무늬: 세포 크기 (가로 · 날 방향 · 두께 — 날을 따라 길게) · 틈의 굵기 · 달아오른 둘레
CELL = (3.4, 7.6, 3.4)
CRACK = 0.105
HALO_W = 0.34
# 불덩이 (작은 장식) 가 차지해도 되는 겉넓이 몫
EMBER_SHARE = 0.11


def ramp(h):
    h = np.clip(h, 0, 1)
    return np.stack([np.interp(h, RAMP_X, RAMP_C[:, i]) for i in range(3)], axis=-1)


# ------------------------------------------------------------ 무늬 (정수 해시 — 어디서 돌려도 같은 값)

def _mix(h):
    h = h ^ (h >> np.uint32(16))
    h = h * np.uint32(0x7FEB352D)
    h = h ^ (h >> np.uint32(15))
    h = h * np.uint32(0x846CA68B)
    return h ^ (h >> np.uint32(16))


def hash3(ix, iy, iz, seed):
    """정수 칸 → 0 ~ 1 값 셋"""
    with np.errstate(over="ignore"):
        h = (ix.astype(np.int64).astype(np.uint32) * np.uint32(0x8DA6B343)) ^ (iy.astype(np.int64).astype(np.uint32) * np.uint32(0xD8163841)) \
            ^ (iz.astype(np.int64).astype(np.uint32) * np.uint32(0xCB1AB31F)) ^ np.uint32(seed & 0xFFFFFFFF)
        h1 = _mix(h)
        h2 = _mix(h1 ^ np.uint32(0x9E3779B9))
        h3 = _mix(h2 ^ np.uint32(0x85EBCA6B))
    k = 1.0 / 4294967296.0
    return h1.astype(np.float64) * k, h2.astype(np.float64) * k, h3.astype(np.float64) * k


def worley(P, scale, seed):
    """세포 무늬: 점마다 (가장 가까운 씨까지 거리, 둘째로 가까운 씨까지 거리, 가장 가까운 씨의 값 0 ~ 1). scale = 세포 크기 (축마다)"""
    Q = P / np.asarray(scale, float)
    base = np.floor(Q)
    n = len(Q)
    f1 = np.full(n, 1e9)
    f2 = np.full(n, 1e9)
    id1 = np.zeros(n)
    for dx in (-1, 0, 1):
        for dy in (-1, 0, 1):
            for dz in (-1, 0, 1):
                c = base + np.array([dx, dy, dz], float)
                hx, hy, hz = hash3(c[:, 0], c[:, 1], c[:, 2], seed)
                d = np.sqrt((Q[:, 0] - c[:, 0] - hx) ** 2 + (Q[:, 1] - c[:, 1] - hy) ** 2 + (Q[:, 2] - c[:, 2] - hz) ** 2)
                closer = d < f1
                f2 = np.where(closer, f1, np.minimum(f2, d))
                id1 = np.where(closer, hz, id1)
                f1 = np.where(closer, d, f1)
    return f1, f2, id1


def grain(P, size, seed):
    """칸마다 0 ~ 1 (거친 얼룩)"""
    c = np.floor(P / size)
    return hash3(c[:, 0], c[:, 1], c[:, 2], seed)[0]


# ------------------------------------------------------------ 부모 모델 읽기 · 재질

def load_parent(design, assets=ASSETS):
    model = json.load(open(os.path.join(assets, "models", "item", "model", design + ".json"), encoding="utf-8"))
    tex = np.asarray(Image.open(os.path.join(assets, "textures", "item", "model", design + ".png")).convert("RGBA")).astype(np.float64)
    w = tex.shape[1]
    return model, tex[:w]  # 첫 프레임


def element_color(e, frame):
    """부모 텍스처에서 이 상자의 평균 색 (r, g, b, a) — 면의 UV 칸들"""
    w = frame.shape[1]
    cols = []
    for face in e["faces"].values():
        u0, v0, u1, v1 = (x / 16.0 * w for x in face["uv"])
        x0, x1 = sorted((u0, u1))
        y0, y1 = sorted((v0, v1))
        xa = int(math.floor(x0 + 1e-6))
        ya = int(math.floor(y0 + 1e-6))
        for yy in range(ya, max(ya + 1, int(math.ceil(y1 - 1e-6)))):
            for xx in range(xa, max(xa + 1, int(math.ceil(x1 - 1e-6)))):
                cols.append(frame[min(yy, w - 1), min(xx, w - 1)])
    return np.array(cols).mean(axis=0) if cols else np.array([128.0, 128.0, 128.0, 255.0])


EMBER_WORDS = ("gem", "eye", "pupil", "orb", "glow", "rune", "core", "flame", "star", "inlay", "crack", "halo", "sunface", "dot", "spark")
GRIP_WORDS = ("grip", "strap")


def surface(e):
    dx, dy, dz = (e["to"][i] - e["from"][i] for i in range(3))
    return 2 * (dx * dy + dy * dz + dx * dz)


def covered(e, solids):
    """상자 e 가 불투명한 상자들 (solids — 회전은 보지 않음) 안에 얼마나 들어 있는지 0 ~ 1 (상자 안의 점 4×4×4 가운데 다른 상자 안에 있는 몫)"""
    if not solids:
        return 0.0
    lo = np.array(e["from"], float)
    hi = np.array(e["to"], float)
    g = (np.arange(4) + 0.5) / 4
    pts = np.array([[lo[0] + (hi[0] - lo[0]) * a, lo[1] + (hi[1] - lo[1]) * b, lo[2] + (hi[2] - lo[2]) * c] for a in g for b in g for c in g])
    inside = np.zeros(len(pts), dtype=bool)
    for o in solids:
        olo = np.array(o["from"], float) - 0.15
        ohi = np.array(o["to"], float) + 0.15
        inside |= np.all((pts >= olo) & (pts <= ohi), axis=1)
    return float(inside.mean())


def classify_all(elements, frame):
    """
    상자마다 재질: ember (녹은 불덩이 — 작은 장식만) · grip (그을린 가죽 · 나무) · trim (검붉은 쇠 테) · obsidian (검은 날 + 붉은 결) ·
    부모에서 반투명이던 효과 상자는 셋으로 — haze (몸 위에 겹친 것: 검붉은 아지랑이 — 검은 날 위라 붉게 보임) · arc (허공의 가는 것 — 번개 · 잎: 불덩이 줄기) ·
    wisp (허공의 넓은 판 — 연기: 결만 남기고 투명. 옅은 붉은 판은 밝은 하늘 앞에서 보랏빛으로 보여서).
    부모 디자인은 날이 가는 띠 여럿이라 상자 크기로는 날과 장식을 가를 수 없다 → 불덩이 후보 (이름 · 부모에서 빛남 · 진한 색) 에
    점수를 매겨 높은 것 · 작은 것부터 겉넓이의 EMBER_SHARE 까지만 불덩이로, 나머지는 검은 날.
    """
    kinds = [None] * len(elements)
    colors = []
    cand = []
    total = 0.0
    for i, e in enumerate(elements):
        rgba = element_color(e, frame)
        colors.append(rgba)
        name = e.get("name", "").lower()
        r, g, b, a = rgba
        mx, mn = max(r, g, b), min(r, g, b)
        v = mx / 255.0
        s = 0.0 if mx <= 0 else (mx - mn) / mx
        d = max(mx - mn, 1e-6)
        h = (((g - b) / d) % 6 if mx == r else (b - r) / d + 2 if mx == g else (r - g) / d + 4) * 60.0
        area = surface(e)
        if a < 250:
            kinds[i] = "haze"
            continue
        total += area
        if any(w in name for w in GRIP_WORDS):
            kinds[i] = "grip"
            continue
        wordy = any(w in name for w in EMBER_WORDS)
        glows = e.get("light_emission", 0) > 0
        brown = 14 <= h < 52 and s > 0.3
        if brown and not glows and not wordy:
            kinds[i] = "grip" if v < 0.6 and "band" not in name and "trim" not in name else "trim"
            continue
        kinds[i] = "obsidian"
        score = (3 if wordy else 0) + (2 if glows else 0) + (1 if s > 0.45 and v > 0.6 else 0)
        if score >= 2:
            cand.append((-score, area, i))
    budget = total * EMBER_SHARE
    for _, area, i in sorted(cand):
        if area > budget:
            continue
        budget -= area
        kinds[i] = "ember"
    solids = [e for i, e in enumerate(elements) if kinds[i] != "haze"]
    for i, e in enumerate(elements):
        if kinds[i] != "haze" or covered(e, solids) >= 0.9:  # (몸 밖으로 삐져나온 것도 허공의 것으로 — 삐져나온 끝이 하늘 앞에서 옅은 보랏빛이 됨)
            continue
        dims = sorted(e["to"][k] - e["from"][k] for k in range(3))
        kinds[i] = "wisp" if dims[1] * dims[2] >= 6 else "arc"  # 넓은 판 (가장 넓은 면이 6칸² 이상) 은 결만, 가는 띠 · 작은 조각은 불덩이 줄기
    return kinds, colors


# ------------------------------------------------------------ 면의 텍스처 칸 → 모델 공간 자리

def face_dims(e, face):
    dx, dy, dz = (e["to"][i] - e["from"][i] for i in range(3))
    return {"north": (dx, dy), "south": (dx, dy), "west": (dz, dy), "east": (dz, dy), "up": (dx, dz), "down": (dx, dz)}[face]


def rot_matrix(axis, deg):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    if axis == "x":
        return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
    if axis == "y":
        return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def apply_rotation(e, P):
    rot = e.get("rotation")
    if not rot or not rot.get("angle"):
        return P
    o = np.array(rot["origin"], float)
    return (P - o) @ rot_matrix(rot["axis"], rot["angle"]).T + o


def face_points(e, face, a, b):
    """면 위의 점: a = 텍스처 가로 (0 왼쪽 ~ 1 오른쪽), b = 세로 (0 위 ~ 1 아래) — 자바 블록 모델의 면 UV 방향 (회전 없는 UV)"""
    (x0, y0, z0), (x1, y1, z1) = e["from"], e["to"]
    dx, dy, dz = x1 - x0, y1 - y0, z1 - z0
    one = np.ones_like(a)
    if face == "north":
        p = (x1 - a * dx, y1 - b * dy, z0 * one)
    elif face == "south":
        p = (x0 + a * dx, y1 - b * dy, z1 * one)
    elif face == "west":
        p = (x0 * one, y1 - b * dy, z0 + a * dz)
    elif face == "east":
        p = (x1 * one, y1 - b * dy, z1 - a * dz)
    elif face == "up":
        p = (x0 + a * dx, y1 * one, z0 + b * dz)
    else:
        p = (x0 + a * dx, y0 * one, z1 - b * dz)
    return apply_rotation(e, np.stack([np.ravel(v) for v in p], axis=1))


def pack(rects):
    """[(너비, 높이)] → (판 너비, 판 높이, [(x, y)]) — 높은 것부터 줄에 채움 (칸 사이 1칸 띄움), 들어가는 가장 작은 판"""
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


# ------------------------------------------------------------ 모델 · 텍스처 만들기

def build(design, seed, assets=ASSETS):
    """부모 디자인 → (모델 JSON, 프레임 띠 그림, mcmeta) — 같은 입력이면 늘 같은 결과"""
    parent, frame = load_parent(design, assets)
    elements = parent["elements"]
    ys = [v for e in elements for v in (e["from"][1], e["to"][1])]
    y_lo, y_hi = min(ys), max(ys)
    kinds, colors = classify_all(elements, frame)
    alphas = [c[3] for c in colors]
    rects = []
    owners = []
    for ei, e in enumerate(elements):
        for face in FACES:
            if face not in e["faces"]:
                continue
            du, dv = face_dims(e, face)
            rects.append((max(1, min(96, int(round(du * DENSITY)))), max(1, min(96, int(round(dv * DENSITY))))))
            owners.append((ei, face))
    W, H, pos = pack(rects)
    strip = np.zeros((FRAMES, H, W, 4), dtype=np.float64)
    used = np.zeros((H, W), dtype=bool)
    new_faces = [dict() for _ in elements]
    for (ei, face), (tw, th), (px, py) in zip(owners, rects, pos):
        e = elements[ei]
        kind = kinds[ei]
        jj, ii = np.meshgrid(np.arange(th), np.arange(tw), indexing="ij")
        a = (ii + 0.5) / tw
        b = (jj + 0.5) / th
        P = face_points(e, face, a, b)
        s = np.clip((P[:, 1] - y_lo) / max(1e-6, y_hi - y_lo), 0, 1)  # 0 손잡이 끝 ~ 1 날 끝
        f1, f2, cid = worley(P, CELL, seed)
        gap = f2 - f1
        g1 = grain(P, 1.0, seed + 11)
        g2 = grain(P, 0.5, seed + 23)
        # 면 가장자리 (큰 면만): 위 · 왼쪽은 밝게, 아래 · 오른쪽은 어둡게 — 깎인 유리 같은 모서리
        edge_hi = np.ravel(((jj == 0) & (th >= 4)) | ((ii == 0) & (tw >= 4)))
        edge_lo = np.ravel(((jj == th - 1) & (th >= 4)) | ((ii == tw - 1) & (tw >= 4)))
        phase = s * 1.6 - cid * 0.9
        col = np.zeros((FRAMES, len(P), 4))
        for t in range(FRAMES):
            pulse = 0.5 + 0.5 * np.sin(2 * math.pi * (t / FRAMES - phase))  # 0 ~ 1 — 날을 따라 흐름
            if kind == "ember":
                # 녹은 불덩이: 세포 경계가 가장 밝고 (노란빛) 안쪽은 붉음
                heat = 0.42 + 0.4 * np.clip(1 - gap / 0.5, 0, 1) + 0.18 * (pulse - 0.5) + 0.08 * (g2 - 0.5)
                rgb = ramp(heat)
                alpha = np.full(len(P), 255.0)
            elif kind == "arc":
                # 허공의 가는 효과 (번개 · 잎 · 불똥): 불덩이 줄기
                heat = 0.36 + 0.4 * np.clip(1 - gap / 0.5, 0, 1) + 0.2 * (pulse - 0.5) + 0.08 * (g2 - 0.5)
                rgb = ramp(heat)
                alpha = np.full(len(P), 228.0)
            elif kind == "wisp":
                # 허공의 넓은 판 (연기): 갈라진 결만 빛나고 나머지는 투명
                line = np.clip(1 - gap / (CRACK * 1.6), 0, 1)
                rgb = ramp(0.38 + 0.5 * line * (0.55 + 0.45 * pulse))
                alpha = np.where(line > 0.3, 235.0, 0.0)  # (옅은 가장자리를 두지 않음 — 옅은 붉은색은 하늘 앞에서 보랏빛)
            elif kind == "haze":
                # 몸 위에 겹친 반투명 효과 (날의 빛): 검붉은 아지랑이 — 알파 110 ~ 190 (검은 날 위라 붉게 달아오른 것처럼 보임)
                rgb = HAZE * (0.75 + 0.5 * pulse[:, None]) + (g1[:, None] - 0.5) * 30.0
                alpha = np.full(len(P), min(190.0, max(110.0, alphas[ei] * 0.9))) * (0.8 + 0.2 * pulse)
            elif kind == "grip":
                # 그을린 가죽: 비스듬한 감은 줄
                wrap = ((P[:, 1] * 1.6 + P[:, 0] * 0.8 + P[:, 2] * 0.8) % 2.0) < 0.7
                rgb = np.where(wrap[:, None], GRIP_LIGHT, GRIP_BASE) * (0.86 + 0.28 * g1[:, None])
                alpha = np.full(len(P), 255.0)
            elif kind == "trim":
                rgb = TRIM_BASE * (0.84 + 0.32 * g1[:, None])
                rgb = np.where(edge_hi[:, None], rgb * 0.45 + TRIM_LIGHT * 0.55, rgb)
                rgb = np.where(edge_lo[:, None], rgb * 0.7, rgb)
                # 테에도 가는 불빛 (드물게)
                ember = np.clip(1 - gap / 0.07, 0, 1) * (0.55 + 0.45 * pulse)
                rgb = rgb * (1 - ember[:, None] * 0.8) + ramp(0.35 + 0.3 * ember) * ember[:, None] * 0.8
                alpha = np.full(len(P), 255.0)
            else:
                rgb = OBS_BASE * (0.78 + 0.44 * g1[:, None]) + (g2[:, None] - 0.5) * 5.0
                rgb = np.where(edge_hi[:, None], rgb * 0.5 + OBS_LIGHT * 0.5, rgb)
                rgb = np.where(edge_lo[:, None], rgb * 0.6 + OBS_DARK * 0.4, rgb)
                hot = 0.72 + 0.4 * s  # 날 끝으로 갈수록 뜨거움
                crack = np.clip(1 - gap / CRACK, 0, 1)
                halo = np.clip(1 - gap / HALO_W, 0, 1) ** 2
                glow = (0.52 + 0.48 * pulse) * hot
                rgb = rgb + HALO * (halo * 0.42 * glow)[:, None]
                heat = np.clip(crack ** 0.7 * glow, 0, 1)
                on = crack > 0
                rgb = np.where(on[:, None], rgb * (1 - crack[:, None]) + ramp(0.25 + 0.75 * heat) * crack[:, None], rgb)
                alpha = np.full(len(P), 255.0)
            col[t, :, :3] = rgb
            col[t, :, 3] = alpha
        strip[:, py:py + th, px:px + tw, :] = np.clip(col, 0, 255).reshape(FRAMES, th, tw, 4)
        used[py:py + th, px:px + tw] = True
        new_faces[ei][face] = {"uv": [round(px * 16.0 / W, 5), round(py * 16.0 / H, 5), round((px + tw) * 16.0 / W, 5), round((py + th) * 16.0 / H, 5)], "texture": "#0"}
    # 빈 칸: 옆 칸의 색을 한 칸 번지게 (밉맵 · 가장자리 번짐 대비), 나머지는 검은 바탕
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
    strip[:, ~filled, :3] = OBS_BASE
    strip[:, ~filled, 3] = 255
    out = Image.fromarray(np.clip(np.rint(strip.reshape(FRAMES * H, W, 4)), 0, 255).astype(np.uint8), "RGBA")
    # 색 255개의 팔레트 그림으로 (알파 포함) — 프레임 열둘이 거의 같아서 파일이 1/5 로 줄어듦 (게임은 읽을 때 RGBA 로 폄)
    out = out.quantize(colors=255, method=Image.Quantize.FASTOCTREE, dither=Image.Dither.NONE)
    new_elements = []
    for ei, e in enumerate(elements):
        el = {k: v for k, v in e.items() if k not in ("faces", "light_emission")}
        el["faces"] = {f: new_faces[ei][f] for f in FACES if f in new_faces[ei]}
        if kinds[ei] in ("ember", "obsidian", "haze", "arc", "wisp"):
            el["light_emission"] = 15
        new_elements.append(el)
    model = {
        "credit": "MMO RPG — 레바테인 재질 (%s 의 모양 · tools/weapon_ember_style.py 가 만듦, 손으로 고치지 않음)" % design,
        "texture_size": [W, H],
        "textures": dict(parent["textures"]),
        "elements": new_elements,
        "display": parent["display"],
    }
    # 프레임 크기를 적어 둠 (적지 않으면 게임은 정사각형 프레임으로 봄 — 판이 256×128 · 128×64 일 수 있음)
    mcmeta = {"animation": {"width": W, "height": H, "frametime": FRAMETIME, "interpolate": True, "frames": list(range(FRAMES))}}
    stats = {k: kinds.count(k) for k in ("obsidian", "ember", "haze", "arc", "wisp", "grip", "trim")}
    return model, out, mcmeta, stats


# ------------------------------------------------------------ 아이콘 (32×32)

def paint_icon(icon, seed):
    """그 디자인의 아이콘을 같은 재질로: 윤곽 그대로, 몸 = 검은 날, 빛나던 칸 = 불덩이, 갈색 = 그을린 가죽 + 몸을 가로지르는 붉은 결"""
    a = np.asarray(icon.convert("RGBA")).astype(np.float64)
    h, w = a.shape[:2]
    r, g, b, al = a[..., 0], a[..., 1], a[..., 2], a[..., 3]
    mx = np.maximum(np.maximum(r, g), b)
    mn = np.minimum(np.minimum(r, g), b)
    v = mx / 255.0
    s = np.where(mx > 0, (mx - mn) / np.maximum(mx, 1), 0)
    d = np.maximum(mx - mn, 1e-6)
    hue = np.where(mx == r, ((g - b) / d) % 6, np.where(mx == g, (b - r) / d + 2, (r - g) / d + 4)) * 60.0
    lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
    solid = al > 0
    outline = solid & (v < 0.17)
    wood = solid & ~outline & (hue >= 14) & (hue < 52) & (s > 0.28) & (v < 0.62)
    rest = solid & ~outline & ~wood
    # 불덩이: 가장 밝고 진한 칸 조금 (보석 · 심지 — 몸의 8%)
    score = np.where(rest, s * v + 0.35 * lum, -1.0)
    n_rest = int(rest.sum())
    cut = np.sort(score[rest])[int(n_rest * 0.94)] if n_rest > 12 else 9.0
    glow = rest & (score >= cut) & (score > 0.5)
    body = rest & ~glow
    out = a.copy()
    out[outline, :3] = np.array([8.0, 7.0, 9.0])
    # 몸: 밝기 차례만 남기고 검은 날의 어두운 색으로 (그 아이콘 안에서 고르게 펴서 — 밝은 날도 어두운 날도 같은 범위)
    order = np.zeros_like(lum)
    if body.any():
        ranks = np.argsort(np.argsort(lum[body]))
        order[body] = ranks / max(1, len(ranks) - 1)
    k = order[..., None]
    out[..., :3] = np.where(body[..., None], OBS_DARK + (OBS_LIGHT + 22 - OBS_DARK) * (k ** 1.7), out[..., :3])
    out[..., :3] = np.where(wood[..., None], GRIP_BASE * 0.8 + (GRIP_LIGHT - GRIP_BASE * 0.8) * np.clip(lum, 0, 1)[..., None], out[..., :3])
    out[..., :3] = np.where(glow[..., None], ramp(0.5 + 0.5 * np.clip((lum - 0.3) / 0.6, 0, 1)), out[..., :3])
    # 붉은 결: 아이콘은 끝이 왼쪽 위 (↖) — 날을 따라 길게 늘인 세포 무늬의 경계
    yy, xx = np.mgrid[0:h, 0:w]
    across = (xx + 0.5 - (yy + 0.5)) / math.sqrt(2)
    along = (xx + 0.5 + yy + 0.5) / math.sqrt(2)
    P = np.stack([np.ravel(across), np.ravel(along), np.zeros(h * w)], axis=1)
    f1, f2, cid = worley(P, (3.3, 6.6, 1.0), seed + 101)
    gap = (f2 - f1).reshape(h, w)
    cid = cid.reshape(h, w)
    vein = body & (gap < 0.13)
    tip = np.clip(1 - along.reshape(h, w) / (w * math.sqrt(2)), 0, 1)  # 왼쪽 위 (끝) 일수록 1
    heat = np.clip(0.3 + 0.36 * tip + 0.3 * (1 - gap / 0.13) + 0.12 * (cid - 0.5), 0, 1)
    out[..., :3] = np.where(vein[..., None], ramp(heat), out[..., :3])
    # 결 옆 칸은 검붉게 달아오름
    near = np.zeros_like(vein)
    for dy, dx in ((0, 1), (1, 0), (0, -1), (-1, 0)):
        near |= np.roll(vein, (dy, dx), axis=(0, 1))
    warm = body & ~vein & near
    out[..., :3] = np.where(warm[..., None], out[..., :3] * 0.72 + HALO * 0.28, out[..., :3])
    return Image.fromarray(np.clip(np.rint(out), 0, 255).astype(np.uint8), "RGBA")


# ------------------------------------------------------------ 미리보기 (확인용 — 게임 그림이 아님)

SHADE = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "west": 0.6, "east": 0.6}
NORMAL = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}


def render(model, frame, yaw, pitch, scale=7, bg=(34, 36, 44, 255)):
    """모델을 곧은 투영으로 그림 (면마다 칸 하나하나를 네모로 — 뒤에서 앞으로)"""
    W, H = model["texture_size"]
    cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    R = np.array([[1, 0, 0], [0, cp, -sp], [0, sp, cp]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    quads = []
    for e in model["elements"]:
        for face, fd in e["faces"].items():
            n = np.array(NORMAL[face], float)
            rot = e.get("rotation")
            if rot and rot.get("angle"):
                n = rot_matrix(rot["axis"], rot["angle"]) @ n
            if (R @ n)[2] <= 1e-6:
                continue
            u0, v0, u1, v1 = fd["uv"]
            x0, y0 = int(round(u0 * W / 16)), int(round(v0 * H / 16))
            tw, th = int(round((u1 - u0) * W / 16)), int(round((v1 - v0) * H / 16))
            ga, gb = np.meshgrid(np.arange(tw + 1) / tw, np.arange(th + 1) / th, indexing="xy")
            P = (face_points(e, face, ga, gb) @ R.T).reshape(th + 1, tw + 1, 3)
            for j in range(th):
                for i in range(tw):
                    c = frame[y0 + j, x0 + i]
                    if c[3] <= 0:
                        continue
                    pts = [P[j, i], P[j, i + 1], P[j + 1, i + 1], P[j + 1, i]]
                    depth = sum(p[2] for p in pts) / 4
                    k = SHADE[face]
                    quads.append((depth, [(p[0], p[1]) for p in pts], (int(c[0] * k), int(c[1] * k), int(c[2] * k), int(c[3]))))
    if not quads:
        return Image.new("RGBA", (16, 16), bg)
    xs = [p[0] for q in quads for p in q[1]]
    ys = [p[1] for q in quads for p in q[1]]
    x_lo, x_hi, y_lo, y_hi = min(xs), max(xs), min(ys), max(ys)
    pad = 10
    img = Image.new("RGBA", (int((x_hi - x_lo) * scale) + pad * 2, int((y_hi - y_lo) * scale) + pad * 2), bg)
    quads.sort(key=lambda q: q[0])
    for _, pts, c in quads:
        poly = [((x - x_lo) * scale + pad, (y_hi - y) * scale + pad) for x, y in pts]
        if c[3] >= 250:
            ImageDraw.Draw(img).polygon(poly, fill=c)
        else:
            layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
            ImageDraw.Draw(layer).polygon(poly, fill=c)
            img = Image.alpha_composite(img, layer)
    return img


def parent_design(wtype):
    return "staff_transcend_lv0" if wtype == "wand" else wtype + "_transcend_lv0"


def seed_of(wtype):
    return 7919 * sum(ord(ch) for ch in wtype) + 20261212


TYPES = ["sword", "dagger", "axe", "shield", "bow", "wand", "greatsword", "lance", "scythe", "hammer", "scepter"]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--preview", required=True)
    ap.add_argument("types", nargs="*")
    args = ap.parse_args()
    tiles = []
    for t in args.types or TYPES:
        design = parent_design(t)
        model, strip, _, stats = build(design, seed_of(t))
        W, H = model["texture_size"]
        frames = np.asarray(strip.convert("RGBA")).reshape(FRAMES, H, W, 4)
        side = render(model, frames[0], 90, 0)
        angle = render(model, frames[FRAMES // 2], 55, 18)
        icon = paint_icon(Image.open(os.path.join(ART, design + ".icon.png")), seed_of(t)).resize((128, 128), Image.NEAREST)
        tile = Image.new("RGBA", (side.width + angle.width + 150, max(side.height, angle.height, 150)), (34, 36, 44, 255))
        tile.alpha_composite(side, (0, 0))
        tile.alpha_composite(angle, (side.width, 0))
        tile.alpha_composite(icon, (side.width + angle.width + 10, 10))
        tiles.append(tile)
        print(t, design, "판", (W, H), "상자", len(model["elements"]), stats)
    gap = 6
    sheet = Image.new("RGBA", (sum(t.width for t in tiles) + gap * (len(tiles) + 1), max(t.height for t in tiles) + gap * 2), (20, 20, 26, 255))
    x = gap
    for t in tiles:
        sheet.alpha_composite(t, (x, gap))
        x += t.width + gap
    sheet.save(args.preview)
    print("preview", args.preview, sheet.size)


if __name__ == "__main__":
    main()
