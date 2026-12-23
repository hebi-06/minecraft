#!/usr/bin/env python3
"""2026-12-23 섬 안 이동 창 (field.TravelWindow — 사용자 "해당 섬에서 메뉴판에서 이동 UI에서도 기본적인 마크 UI말고 우리 UI로 세련되게"):
모드 없는 클라이언트의 상자 창 (9 × 6 + 가방 자리) 바탕을 섬마다 하나씩.

- 위 판 (줄 0 ~ 5 자리 — 창 x 4 ~ 171 · y 15 ~ 127): 바다 + 그 섬을 위에서 본 지도 (tools/map_art/islands/<섬>.png — IslandShapes.java, 6 블록/픽셀).
  갈 곳 핀은 서버가 칸 아이템으로 (rpg:vui/pin_<종류> — 마우스를 올리면 이름 · 거리, 누르면 이동).
- 아래 판: 빠른 줄 셋 (줄 6 ~ 8 — 지금 퀘스트 · 마을 · 항구, 칸 0 은 핀 홈), 맨 아래 단추 둘 (세계 지도 칸 0 ~ 4 · 닫기 5 ~ 8).
- 바다 섬 묶음 (뱀의 섬 · 갈매기 바위 · 물개 바위 = 바다 섬 — IslandTravel.PART_OF) 은 한 지도에.
- 출력: src/main/resources/mmorpg/vanilla/gui/travel/travel_<섬>.png · travel.json ({섬: {wx, wz, mx, my, f}} — 창 x = mx + (월드 x − wx) × f) ·
  pins/pin_<종류>.png (16 × 16 — VanillaPack 이 rpg:vui/pin_<종류>)

python3 tools/vanilla_travel.py
"""
import importlib.util
import json
import math
import os
import sys

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
spec = importlib.util.spec_from_file_location("vg", os.path.join(ROOT, "tools", "vanilla_gui.py"))
vg = importlib.util.module_from_spec(spec)
spec.loader.exec_module(vg)

GUI = os.path.join(ROOT, "src", "main", "resources", "mmorpg", "vanilla", "gui")
OUT = os.path.join(GUI, "travel")
PINS = os.path.join(GUI, "pins")
ISL = os.path.join(ROOT, "tools", "map_art", "islands")
META = json.load(open(os.path.join(ISL, "meta.json"), encoding="utf-8"))
GROUPS = {"tides": ["tides", "serpent", "gull", "seal"]}
PART_OF = {"serpent", "gull", "seal"}

MAP = (4, 15, 171, 127)          # 지도 판 (창 좌표, 끝 포함)
INNER = (7, 18, 168, 124)        # 지도를 그리는 안쪽
SEA_DEEP, SEA, SEA_LIGHT = (14, 32, 66), (22, 52, 98), (40, 82, 136)


def group_image(gid):
    """묶음의 섬 그림을 월드 좌표 한 장에 (6 블록/픽셀) — (그림, 월드 x0, z0, k)"""
    ids = GROUPS.get(gid, [gid])
    k = META[ids[0]]["k"]
    x0 = min(META[i]["x0"] for i in ids)
    z0 = min(META[i]["z0"] for i in ids)
    x1 = max(META[i]["x0"] + META[i]["w"] * k for i in ids)
    z1 = max(META[i]["z0"] + META[i]["w"] * k for i in ids)
    W, H = (x1 - x0) // k + 1, (z1 - z0) // k + 1
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    for i in ids:
        im = Image.open(os.path.join(ISL, i + ".png")).convert("RGBA")
        img.alpha_composite(im, ((META[i]["x0"] - x0) // k, (META[i]["z0"] - z0) // k))
    return img, x0, z0, k


def sea(c):
    x0, y0, x1, y1 = MAP
    c.box(x0, y0, x1, y1, SEA_DEEP, edge=vg.GOLD_LO, r=2)
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    rng = np.random.default_rng(7)
    for y in range(y0 + 2, y1 - 1):
        for x in range(x0 + 2, x1 - 1):
            d = math.hypot((x - cx) / (x1 - x0), (y - cy) / (y1 - y0)) * 2
            t = max(0.0, 1 - d * 0.9)
            col = tuple(int(SEA_DEEP[i] + (SEA[i] - SEA_DEEP[i]) * t) for i in range(3))
            c.put(x, y, col)
    # 물결 (짧은 밝은 줄)
    for _ in range(70):
        x = int(rng.integers(x0 + 4, x1 - 8))
        y = int(rng.integers(y0 + 4, y1 - 3))
        for k in range(int(rng.integers(2, 5))):
            c.blend(x + k, y, SEA_LIGHT, 0.45)


def compass(c, x, y):
    """작은 나침반 (지도 왼쪽 위) — N 금빛"""
    for dx, dy, col in ((0, -4, vg.GOLD_HI), (0, -3, vg.GOLD), (0, -2, vg.GOLD), (0, -1, vg.GOLD_MID), (0, 1, vg.MUTED_RGB), (0, 2, vg.MUTED_RGB),
                        (0, 3, vg.MUTED_RGB), (-1, 0, vg.MUTED_RGB), (-2, 0, vg.MUTED_RGB), (1, 0, vg.MUTED_RGB), (2, 0, vg.MUTED_RGB), (0, 0, vg.GOLD_HI)):
        c.put(x + dx, y + dy, col)
    # N
    for dy in range(4):
        c.put(x - 1, y - 10 + dy, vg.GOLD)
        c.put(x + 1, y - 10 + dy, vg.GOLD)
    c.put(x, y - 9, vg.GOLD)
    c.put(x, y - 8, vg.GOLD)


def travel_page(gid):
    c = vg.Canvas()
    c.rect(0, 0, vg.MW - 1, vg.VANILLA_H - 1, vg.VOID)
    vg.gold_frame(c, 0, 0, vg.MW - 1, vg.VANILLA_H - 1, vg.PANEL)
    sea(c)
    img, wx0, wz0, k = group_image(gid)
    a = np.array(img)[:, :, 3]
    ys, xs = np.where(a > 0)
    bx0, bx1, by0, by1 = max(0, xs.min() - 3), min(img.size[0], xs.max() + 4), max(0, ys.min() - 3), min(img.size[1], ys.max() + 4)
    crop = img.crop((bx0, by0, bx1, by1))
    iw, ih = INNER[2] - INNER[0] + 1, INNER[3] - INNER[1] + 1
    s = min(iw / crop.size[0], ih / crop.size[1])
    tw, th = max(1, int(crop.size[0] * s)), max(1, int(crop.size[1] * s))
    small = crop.resize((tw, th), Image.LANCZOS)
    arr = np.array(small)
    arr[:, :, 3] = np.where(arr[:, :, 3] > 110, 255, 0)
    small = Image.fromarray(arr)
    ox = INNER[0] + (iw - tw) // 2
    oy = INNER[1] + (ih - th) // 2
    # 그림자 (오른쪽 아래 1px) → 섬
    al = arr[:, :, 3] > 0
    for y in range(th):
        for x in range(tw):
            if al[y, x]:
                c.blend(ox + x + 1, oy + y + 1, (6, 14, 30), 0.55)
    c.paste(small, ox, oy)
    # 바닷가 빛 (섬 둘레 바깥 1px 밝은 물)
    for y in range(-1, th + 1):
        for x in range(-1, tw + 1):
            inside = 0 <= x < tw and 0 <= y < th and al[y, x]
            if inside:
                continue
            near = any(0 <= x + dx < tw and 0 <= y + dy < th and al[y + dy, x + dx] for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            if near:
                c.blend(ox + x, oy + y, (120, 180, 220), 0.55)
    compass(c, MAP[0] + 9, MAP[1] + 14)
    # 아래 빠른 줄 셋 · 단추 둘
    for r in (6, 7, 8):
        y0 = vg.cell_y(r)
        vg.button(c, 8, y0 + 1, vg.MW - 9, y0 + 16)
        vg.thin_frame(c, 9, y0 + 2, 24, y0 + 15, (14, 15, 26), edge=vg.GOLD_DK, r=2)
    vg.button(c, 8, 197, 96, 212)
    vg.button(c, 98, 197, vg.MW - 9, 212)
    vg.ornament(c)
    # 월드 → 창: 창 x = mx + (x − wx) × f
    f = s / k
    meta = {"wx": int(wx0 + bx0 * k), "wz": int(wz0 + by0 * k), "mx": int(ox), "my": int(oy), "f": round(float(f), 6)}
    return c.final(), meta


# ------------------------------------------------------------------ 핀 (16 × 16)

PIN_COL = {
    "quest": ((255, 214, 92), (196, 140, 30)),
    "town": ((96, 160, 255), (40, 90, 190)),
    "harbor": ((80, 214, 214), (24, 130, 140)),
    "hamlet": ((120, 214, 110), (50, 140, 60)),
    "zone": ((240, 96, 96), (160, 40, 40)),
    "boss": ((200, 120, 240), (120, 50, 170)),
    "here": ((255, 255, 255), (170, 176, 200)),
}
EMBLEM = {
    "quest": ["..#..", "..#..", "..#..", ".....", "..#.."],
    "town": ["..#..", ".###.", "#####", ".#.#.", ".###."],
    "harbor": ["..#..", ".###.", "..#..", "#.#.#", ".###."],
    "hamlet": [".....", "..#..", ".###.", ".#.#.", "....."],
    "zone": ["#...#", ".#.#.", "..#..", ".#.#.", "#...#"],
    "boss": [".###.", "#.#.#", "#####", ".#.#.", "....."],
    "here": [".....", ".###.", ".###.", ".###.", "....."],
}


def pin(kind):
    hi, lo = PIN_COL[kind]
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = im.load()
    cx, cy, r = 7.5, 6.0, 5.6
    for y in range(16):
        for x in range(16):
            d = math.hypot(x + 0.5 - cx - 0.5, y + 0.5 - cy)
            tip = y >= 9 and abs(x + 0.5 - cx - 0.5) <= (15 - y) * 0.55
            if d <= r or tip:
                t = min(1.0, max(0.0, (y - 1) / 13))
                col = tuple(int(hi[i] + (lo[i] - hi[i]) * t) for i in range(3))
                px[x, y] = col + (255,)
    # 테두리 (검정 1px)
    a = np.array(im)[:, :, 3] > 0
    for y in range(16):
        for x in range(16):
            if a[y, x]:
                continue
            if any(0 <= x + dx < 16 and 0 <= y + dy < 16 and a[y + dy, x + dx] for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                px[x, y] = (12, 12, 20, 255)
    # 문양 (흰색 5 × 5 — 동그라미 가운데)
    em = EMBLEM[kind]
    for j, row in enumerate(em):
        for i, ch in enumerate(row):
            if ch == "#":
                px[6 + i, 4 + j] = (255, 255, 255, 255) if kind != "here" else (230, 70, 70, 255)
    # 윗 반짝
    if px[6, 2][3]:
        px[6, 2] = tuple(min(255, v + 60) for v in px[6, 2][:3]) + (255,)
    return im


def main():
    os.makedirs(OUT, exist_ok=True)
    os.makedirs(PINS, exist_ok=True)
    vg.MUTED_RGB = (150, 154, 190)
    out = {}
    for gid in META:
        if gid in PART_OF:
            continue
        im, meta = travel_page(gid)
        im.save(os.path.join(OUT, "travel_" + gid + ".png"))
        out[gid] = meta
        print("travel", gid, meta)
    json.dump(out, open(os.path.join(OUT, "travel.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    for kind in PIN_COL:
        pin(kind).save(os.path.join(PINS, "pin_" + kind + ".png"))
    print("pins", len(PIN_COL))


if __name__ == "__main__":
    main()
