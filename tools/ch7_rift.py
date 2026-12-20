#!/usr/bin/env python3
"""2026-12-20 7장 「망자의 여왕」 대균열 틈 그림 (사용자 카드 "모두에게 늘 (Recommended)" — 헬이 30년 동안 망자의 손으로 붙잡은 틈):
헬 싸움 원 북쪽 허공의 찢어진 틈 — 게임 쪽 field.HelRift 가 아이템 표시 엔티티 (늘 보는 사람 쪽 — billboard vertical · 늘 밝게) 로 세움.

- rpg:story/rift        찢어진 틈 (64 × 192 · 8 칸 움직임 — 3틱마다): 위아래가 뾰족하고 가운데가 넓은 눈물 꼴 · 들쭉날쭉한 가장자리 (칸마다 조금씩 떨림) ·
                        안은 검보라 어둠의 소용돌이 · 반짝이는 먼 빛 알갱이, 가장자리 안쪽 띠는 분홍 · 보랏빛으로 타오르고 맨 가장자리는 흰 분홍, 바깥은 보랏빛 번짐.
                        (6장 · 5장 공허 틈 그림 rfx rift 와 같은 빛깔 — 분홍 FF4FD8 · 보라 A857FF · 흰 분홍)
- rpg:story/rift_halo   틈 뒤 둥근 보랏빛 번짐 (64 × 64 — 알파가 낮음)

만드는 것: assets/rpg/textures/item/story/rift.png (+ .mcmeta) · rift_halo.png · models/item/story/*.json · items/story/*.json

  python3 tools/ch7_rift.py [--preview 그림.png]
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RPG = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg")
W, H, FRAMES = 64, 192, 8

PINK = np.array([255, 79, 216], float)
VIOLET = np.array([168, 87, 255], float)
WHITE_PINK = np.array([255, 226, 248], float)
DEEP = np.array([20, 4, 40], float)
VOID = np.array([5, 1, 12], float)


def hash2(x, y, k):
    h = (x * 374761393 + y * 668265263 + k * 2246822519) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF) / 65535.0


def vnoise(xs, ys, cell, k):
    """값 잡음 (부드럽게) — xs · ys 배열"""
    gx = xs / cell
    gy = ys / cell
    x0 = np.floor(gx).astype(int)
    y0 = np.floor(gy).astype(int)
    fx = gx - x0
    fy = gy - y0
    fx = fx * fx * (3 - 2 * fx)
    fy = fy * fy * (3 - 2 * fy)
    hv = np.vectorize(lambda a, b: hash2(int(a), int(b), k))
    n00 = hv(x0, y0)
    n10 = hv(x0 + 1, y0)
    n01 = hv(x0, y0 + 1)
    n11 = hv(x0 + 1, y0 + 1)
    return (n00 * (1 - fx) + n10 * fx) * (1 - fy) + (n01 * (1 - fx) + n11 * fx) * fy


def profile(f):
    """틈의 가운데 줄 · 반너비 (줄마다) — 칸 f 마다 가장자리가 조금씩 떨림"""
    cx = np.zeros(H)
    half = np.zeros(H)
    for y in range(H):
        t = (y + 0.5) / H
        cx[y] = W / 2 + 3.2 * math.sin(t * math.pi * 1.6 + 0.4) + 1.4 * math.sin(t * math.pi * 5.0)
        body = math.sin(math.pi * t) ** 0.85
        # 가운데 조금 아래가 가장 넓음 · 위아래는 뾰족
        body *= 0.78 + 0.22 * math.sin(math.pi * min(1.0, t * 1.15))
        jag = (hash2(y // 4, 0, 41) - 0.5) * 3.0 + (hash2(y // 2, f, 43) - 0.5) * 0.7
        half[y] = max(0.0, 15.5 * body + jag * body ** 0.5)
    return cx, half


def frame(f):
    ys, xs = np.mgrid[0:H, 0:W].astype(float)
    cx, half = profile(f)
    d = np.abs(xs - cx[:, None]) - half[:, None]  # < 0 = 안 · 가장자리까지 거리
    out = np.zeros((H, W, 4), float)
    inside = d < 0
    # 안: 검보라 소용돌이 (칸마다 아래로 흐름) · 먼 빛 알갱이
    swirl = vnoise(xs * 1.0 + 7, ys + f * 3.0, 9.0, 11) * 0.6 + vnoise(xs * 1.0 + 31, ys * 0.7 - f * 2.0, 5.0, 13) * 0.4
    depth = np.clip(-d / 9.0, 0, 1)
    col = VOID[None, None, :] * depth[..., None] + DEEP[None, None, :] * (1 - depth[..., None])
    col = col + (VIOLET[None, None, :] * 0.55 - col) * (np.clip(swirl - 0.48, 0, 1) * 1.9)[..., None] * (0.45 + 0.55 * (1 - depth))[..., None]
    rgb = col
    a = np.where(inside, 255.0, 0.0)
    # 빛 알갱이 (깜빡임)
    for i in range(40):
        sx = int(hash2(i, 1, 51) * W)
        sy = int(hash2(i, 2, 52) * H)
        if not inside[sy, sx] or d[sy, sx] > -2.5:
            continue
        tw = 0.5 + 0.5 * math.sin(f / FRAMES * math.tau * (1 + i % 3) + i)
        c = WHITE_PINK if i % 4 else PINK
        rgb[sy, sx] = rgb[sy, sx] + (c - rgb[sy, sx]) * (0.35 + 0.65 * tw)
    # 가장자리 안쪽 띠: 분홍 · 보라로 타오름 (안쪽 4칸) · 맨 가장자리 흰 분홍
    band = inside & (d > -4.2)
    k = np.clip(1 + d / 4.2, 0, 1)  # 가장자리 1 → 안쪽 0
    flick = 0.8 + 0.2 * vnoise(xs + f * 5.0, ys * 0.5, 4.0, 17)
    edge_col = VIOLET[None, None, :] + (PINK - VIOLET)[None, None, :] * (k ** 1.4)[..., None]
    edge_col = edge_col + (WHITE_PINK - edge_col) * (np.clip(k - 0.72, 0, 1) / 0.28)[..., None]
    mixk = (k ** 0.8 * flick)[..., None]
    rgb = np.where(band[..., None], rgb * (1 - mixk) + edge_col * mixk, rgb)
    # 바깥 번짐 (보랏빛 · 6칸에 걸쳐 사라짐)
    outside = ~inside
    g = np.clip(1 - d / 6.5, 0, 1) ** 1.8 * (0.85 + 0.15 * flick)
    rgb = np.where(outside[..., None], VIOLET[None, None, :] * 0.85 + PINK[None, None, :] * 0.15, rgb)
    a = np.where(outside, 150 * g, a)
    out[..., :3] = np.clip(rgb, 0, 255)
    out[..., 3] = np.clip(a, 0, 255)
    return out.astype(np.uint8)


def halo():
    ys, xs = np.mgrid[0:64, 0:64].astype(float)
    r = np.hypot((xs - 31.5) / 31.5, (ys - 31.5) / 31.5)
    a = np.clip(1 - r, 0, 1) ** 2.2 * 110
    out = np.zeros((64, 64, 4), float)
    out[..., :3] = VIOLET * 0.8 + PINK * 0.2
    out[..., 3] = a
    return out.astype(np.uint8)


def item(name):
    # 2026-12-20 판 한 장 (앞 · 뒤 두 면 — item/generated 의 가장자리 두께 면 수천 개 없이 · 그늘 없이). 보는 쪽 (+z) 이 앞
    tex = f"rpg:item/story/{name}"
    mdl = {"textures": {"t": tex, "particle": tex},
           "elements": [{"from": [0, 0, 8], "to": [16, 16, 8], "shade": False,
                         "faces": {"south": {"uv": [0, 0, 16, 16], "texture": "#t"},
                                   "north": {"uv": [16, 0, 0, 16], "texture": "#t"}}}]}
    p = os.path.join(RPG, "models", "item", "story", name + ".json")
    os.makedirs(os.path.dirname(p), exist_ok=True)
    json.dump(mdl, open(p, "w"), ensure_ascii=False, indent=2)
    p = os.path.join(RPG, "items", "story", name + ".json")
    os.makedirs(os.path.dirname(p), exist_ok=True)
    json.dump({"model": {"type": "minecraft:model", "model": f"rpg:item/story/{name}"}}, open(p, "w"), ensure_ascii=False, indent=2)


def main():
    tex = os.path.join(RPG, "textures", "item", "story")
    os.makedirs(tex, exist_ok=True)
    frames = [frame(f) for f in range(FRAMES)]
    strip = np.concatenate(frames, axis=0)
    Image.fromarray(strip, "RGBA").save(os.path.join(tex, "rift.png"))
    # 칸 크기를 적어야 함 — 안 적으면 정사각 칸 (64 × 64) 으로 잘려 틈이 가는 띠 조각들로 보임 (2026-12-20 사진첩 fr_19)
    json.dump({"animation": {"frametime": 3, "interpolate": True, "width": W, "height": H}}, open(os.path.join(tex, "rift.png.mcmeta"), "w"), indent=2)
    Image.fromarray(halo(), "RGBA").save(os.path.join(tex, "rift_halo.png"))
    item("rift")
    item("rift_halo")
    if "--preview" in sys.argv:
        out = sys.argv[sys.argv.index("--preview") + 1]
        bg = Image.new("RGBA", (W * 4 * 4 + 30, H * 4), (24, 22, 34, 255))
        for i in range(4):
            im = Image.fromarray(frames[i * 2], "RGBA").resize((W * 4, H * 4), Image.NEAREST)
            bg.alpha_composite(im, (i * (W * 4 + 10), 0))
        bg.save(out)
        print("preview", out)
    print("rift", strip.shape, "halo")


if __name__ == "__main__":
    main()
