#!/usr/bin/env python3
"""2026-12-11 장비 큐브 (rpg:gear_cube_<섬> — 사용자 "갑옷은 몬스터를 잡으면 낮은 확률로 장비 큐브가 나오고 그 큐브를 까면 장비가 나오는 뽑기형식").

섬마다 큐브 하나 (rules_more.json ARMOR_GEAR.islands 가운데 drops 가 꺼지지 않은 섬 — core ArmorGear.cubeIslands): 같은 3D 모델 (상자 + 금 모서리 여덟 +
빛나는 띠 + 위의 보석) 에 섬 색 그림. 가방에서는 비스듬히 본 상자 (블록처럼), 열기 연출 (gear.GearCubes — Vfx 소품) 에서는 같은 모델이 떠서 돎.
그림은 자리표 (디자인은 사용자가) — 같은 이름의 png 를 덮어쓰면 바뀜.

  python3 tools/gear_cube_art.py                       # 씀 (assets/rpg/models/item/gear_cube_<섬>.json · textures/item/gear_cube/<섬>.png · items/gear_cube_<섬>.json)
  python3 tools/gear_cube_art.py --check               # 쓸 것이 없는지 (다르면 1)
  python3 tools/gear_cube_art.py --preview out.png     # 가방에서 보이는 모습 (섬 차례 — 3배)
"""
import argparse
import io
import json
import os
import sys

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg")
RULES = os.path.join(ROOT, "core", "src", "main", "resources", "mmorpg", "rules_more.json")
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import java_model_view as jv  # noqa: E402

T = 64  # 그림 한 장 (UV 1 = 4 픽셀)

# 섬마다 몸 색 · 빛 색 (띠 · 보석 · 문양)
LOOK = {
    "midgard": ("#7A5A3C", "#8BE06A"),     # 마을 섬 — 나무 · 가죽, 풀빛
    "harvest": ("#A8873A", "#FFE27A"),     # 농장 섬 — 밀빛
    "sands": ("#B9743A", "#FFB347"),       # 사막 섬 — 사암, 태양
    "tides": ("#1F6E7A", "#5CEBE0"),       # 바다 섬 — 청록
    "thunder": ("#4A3F8F", "#FFE65C"),     # 번개 나라 섬 — 남보라, 번개
    "frost": ("#4C6C94", "#AEE9FF"),       # 북쪽 섬 — 강철빛, 얼음
    "snowcrown": ("#B4C2D6", "#6FC2FF"),   # 눈꽃성 섬 — 은백, 하늘
    "shieldwall": ("#8C2F2A", "#FF8A4C"),  # 불 나라 섬 — 진홍, 불꽃
    "muspel": ("#2E2528", "#FF5A1F"),      # 무스펠 섬 — 현무암, 용암
    "cape": ("#4B3F66", "#C58CFF"),        # 균열 곶 — 보랏빛 돌
    "rift": ("#231A33", "#A76BFF"),        # 공허 섬 — 검보라, 공허
    "sage": ("#77736A", "#FFC94A"),        # 바위 나라 섬 — 화강암, 호박
}
GOLD = ("#5E3F0E", "#9A6A16", "#D9A62A", "#F4D36A", "#FFF2B8")


def C(h):
    h = h.lstrip("#")
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], float)


def ramp(base):
    """몸 색 → 어두운 것부터 다섯 단 (어두울수록 조금 푸르게 · 밝을수록 조금 따뜻하게)"""
    b = C(base)
    cool = np.array([0.86, 0.9, 1.06])
    warm = np.array([1.05, 1.02, 0.94])
    return [np.clip(b * 0.42 * cool, 0, 255), np.clip(b * 0.66 * cool, 0, 255), b, np.clip(b * 1.22 * warm + 6, 0, 255), np.clip(b * 1.48 * warm + 16, 0, 255)]


def put(img, x, y, col, a=255):
    if 0 <= x < img.shape[1] and 0 <= y < img.shape[0]:
        img[y, x, :3] = np.clip(col, 0, 255)
        img[y, x, 3] = a


def rect(img, x0, y0, x1, y1, col):
    """(x0, y0) ~ (x1, y1) 포함"""
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            put(img, x, y, col)


def frame_face(img, ox, oy, r, rng, lit=1.0):
    """24 × 24 면: 바깥 테 (어두운 쇠) · 안쪽 판 (움푹 — 위 · 왼쪽 그림자, 아래 · 오른쪽 빛) · 얼룩"""
    n = 24
    for y in range(n):
        for x in range(n):
            edge = min(x, y, n - 1 - x, n - 1 - y)
            if edge == 0:
                c = r[0]
            elif edge == 1:
                c = r[1] if (x + y) % 7 else r[2]
            elif edge == 2:
                c = r[3] if (y == 2 or x == 2) else r[1]  # 테 안쪽 모서리 — 위 · 왼쪽이 밝음
            elif edge == 3:
                c = r[0] if (y == 3 or x == 3) else r[3]  # 움푹 들어간 판의 그림자 · 빛
            else:
                t = y / (n - 1)
                c = r[2] * (1.08 - 0.2 * t)
                if rng.random() < 0.12:
                    c = c * (0.9 if rng.random() < 0.5 else 1.08)
            put(img, ox + x, oy + y, np.asarray(c) * lit)


def diamond(img, cx, cy, rad, glow, core):
    """마름모 보석 (빛 색 — 가운데 흰 심지 · 금 테)"""
    g = C(glow)
    for y in range(-rad - 1, rad + 2):
        for x in range(-rad - 1, rad + 2):
            d = abs(x) + abs(y)
            if d == rad + 1:
                put(img, cx + x, cy + y, C(GOLD[1]) if (x + y) % 2 else C(GOLD[2]))
            elif d <= rad:
                k = 1 - d / (rad + 1)
                c = g * (0.62 + 0.5 * k)
                if x <= 0 and y <= 0 and d <= rad - 1:
                    c = c * 0.6 + core * 0.4  # 왼쪽 위 빛
                if d <= 1:
                    c = c * 0.35 + core * 0.65
                put(img, cx + x, cy + y, c)


def paint(island):
    body, glow = LOOK[island]
    r = ramp(body)
    g = C(glow)
    white = np.array([255.0, 255.0, 255.0])
    rng = np.random.default_rng(abs(hash(("gear_cube", island))) % (2 ** 32) if False else sum(ord(ch) for ch in island) * 7919)
    img = np.zeros((T, T, 4), np.uint8)
    # ---- 옆면 (0, 0) 24 × 24: 판 · 가운데 솔기 (띠가 덮음) · 마름모 보석 걸쇠 · 아래 금 못 셋
    frame_face(img, 0, 0, r, rng)
    rect(img, 4, 11, 19, 12, r[0])
    for x in (7, 16):
        put(img, x, 17, C(GOLD[3]))
        put(img, x + 1, 17, C(GOLD[2]))
        put(img, x, 18, C(GOLD[2]))
        put(img, x + 1, 18, C(GOLD[0]))
    for x in (6, 17):  # 위쪽 문양 — 짧은 빛 금 둘
        rect(img, x, 6, x, 8, g * 0.85)
        put(img, x, 5, g * 0.55)
    diamond(img, 11, 11, 4, glow, white)
    diamond(img, 12, 12, 4, glow, white)
    # ---- 윗면 (24, 0) 24 × 24: 판 · 대각선 홈 · 가운데 보석 자리 (금 고리)
    frame_face(img, 24, 0, r, rng, 1.08)
    for i in range(5, 19):
        put(img, 24 + i, i, r[1])
        put(img, 24 + 23 - i, i, r[1])
    for y in range(-4, 5):
        for x in range(-4, 5):
            d = max(abs(x), abs(y))
            if d == 4:
                put(img, 24 + 11 + (x > 0) + x, 11 + (y > 0) + y, C(GOLD[2]) if (x + y) % 2 == 0 else C(GOLD[3]))
            elif d < 4:
                put(img, 24 + 11 + (x > 0) + x, 11 + (y > 0) + y, r[0])
    # ---- 밑면 (0, 24) 24 × 24: 어두운 판
    frame_face(img, 0, 24, r, rng, 0.72)
    # ---- 금 모서리 (24, 24) 8 × 8
    for y in range(8):
        for x in range(8):
            edge = min(x, y, 7 - x, 7 - y)
            if edge == 0:
                c = C(GOLD[0]) if (x == 7 or y == 7) else C(GOLD[3])
            elif x + y < 6:
                c = C(GOLD[3]) if edge > 1 else C(GOLD[4])
            else:
                c = C(GOLD[2]) if x + y < 10 else C(GOLD[1])
            put(img, 24 + x, 24 + y, c)
    rect(img, 27, 27, 28, 28, C(GOLD[1]))
    put(img, 27, 27, C(GOLD[4]))
    # ---- 빛나는 띠 (32, 24) 26 × 4 · 띠의 위아래 (32, 30) 4 × 4
    for x in range(26):
        k = 0.82 + 0.18 * np.sin(x * 0.9)
        put(img, 32 + x, 24, g * 0.8 * k)
        put(img, 32 + x, 25, g * 0.45 + white * 0.55)
        put(img, 32 + x, 26, g * 0.3 + white * 0.7)
        put(img, 32 + x, 27, g * 0.75 * k)
    rect(img, 32, 30, 35, 33, g * 0.9)
    # ---- 위의 보석 (40, 32) 8 × 8
    for y in range(8):
        for x in range(8):
            edge = min(x, y, 7 - x, 7 - y)
            c = g * (0.7 + 0.12 * edge)
            if x + y < 6:
                c = c * 0.55 + white * 0.45
            if edge == 0 and (x == 7 or y == 7):
                c = g * 0.5
            put(img, 40 + x, 32 + y, c)
    put(img, 42, 34, white)
    put(img, 43, 34, white)
    put(img, 42, 35, white)
    return img


def uv(x0, y0, x1, y1, inset=0.08):
    """픽셀 사각형 (x1 · y1 은 끝 다음) → UV (0 ~ 16) — 이웃 칸이 번지지 않게 조금 안쪽"""
    k = 16.0 / T
    return [round(x0 * k + inset, 4), round(y0 * k + inset, 4), round(x1 * k - inset, 4), round(y1 * k - inset, 4)]


def elements():
    side, top, bottom = uv(0, 0, 24, 24), uv(24, 0, 48, 24), uv(0, 24, 24, 48)
    metal, band, band_cap, gem = uv(24, 24, 32, 32), uv(32, 24, 58, 28), uv(32, 30, 36, 34), uv(40, 32, 48, 40)

    def faces(s, u=None, d=None):
        out = {n: {"uv": s, "texture": "#0"} for n in ("north", "south", "east", "west")}
        out["up"] = {"uv": u or s, "texture": "#0"}
        out["down"] = {"uv": d or s, "texture": "#0"}
        return out

    els = [{"name": "body", "from": [2, 2, 2], "to": [14, 14, 14], "faces": faces(side, top, bottom)}]
    for ix, x in enumerate((1.4, 11.6)):
        for iy, y in enumerate((1.4, 11.6)):
            for iz, z in enumerate((1.4, 11.6)):
                els.append({"name": "corner_%d%d%d" % (ix, iy, iz), "from": [x, y, z], "to": [x + 3, y + 3, z + 3], "faces": faces(metal)})
    els.append({"name": "band", "from": [1.7, 7.45, 1.7], "to": [14.3, 8.55, 14.3], "light_emission": 15, "faces": faces(band, band_cap, band_cap)})
    els.append({"name": "gem", "from": [6.6, 13.6, 6.6], "to": [9.4, 15.4, 9.4], "light_emission": 15,
                "rotation": {"angle": 45, "axis": "y", "origin": [8, 14.5, 8]}, "faces": faces(gem)})
    return els


DISPLAY = {
    "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.3, 0.3, 0.3]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
    "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
}


def islands():
    rules = json.load(open(RULES, encoding="utf-8"))
    out = []
    for k, v in rules["ARMOR_GEAR"]["islands"].items():
        if v.get("drops", True):
            out.append((k, v["name"]))
    return out


def files():
    out = {}
    for key, name in islands():
        assert key in LOOK, "no cube look for island " + key
        tex = "rpg:item/gear_cube/" + key
        model = {"credit": "tools/gear_cube_art.py — " + name + " 장비 큐브 (자리표)", "textures": {"0": tex, "particle": tex}, "elements": elements(),
                 "display": DISPLAY}
        buf = io.BytesIO()
        Image.fromarray(paint(key), "RGBA").save(buf, "PNG", optimize=True)
        out[os.path.join(RES, "models", "item", "gear_cube_" + key + ".json")] = (json.dumps(model, ensure_ascii=False, indent=1) + "\n").encode()
        out[os.path.join(RES, "textures", "item", "gear_cube", key + ".png")] = buf.getvalue()
        out[os.path.join(RES, "items", "gear_cube_" + key + ".json")] = (
            json.dumps({"model": {"type": "minecraft:model", "model": "rpg:item/gear_cube_" + key}}, indent=2) + "\n").encode()
    return out


def gui_view(key, size=96):
    """가방에서 보이는 모습 (display.gui — 30° 내려다보고 225° 돌림, 정사영) → RGBA"""
    view = jv.View(elements(), paint(key).astype(float))
    rx, ry = jv.axis_matrix("x", 30), jv.axis_matrix("y", 225)
    R = rx @ ry
    Ri = R.T
    s = np.linspace(-13, 13, size)
    sx, sy = np.meshgrid(s, -s)
    P = np.stack([sx.ravel(), sy.ravel(), np.full(sx.size, 200.0)], axis=1)
    P = (Ri @ P.T).T + 8
    D = Ri @ np.array([0.0, 0.0, -1.0])
    col, glow, front = view.trace(P, D)[:3]
    rgba = col.reshape(size, size, 4).copy()
    # 자바 아이템 빛 (위가 밝고 옆이 어두움) 은 흉내만: 빛나는 상자는 그대로, 나머지는 조금 어둡게
    lit = 0.82 + 0.18 * glow.reshape(size, size)
    rgba[..., :3] *= lit[..., None]
    return np.clip(rgba, 0, 255).astype(np.uint8)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--preview")
    a = ap.parse_args()
    if a.preview:
        keys = [k for k, _ in islands()]
        cell = 96
        sheet = Image.new("RGBA", (cell * len(keys), cell * 2), (38, 40, 52, 255))
        for i, k in enumerate(keys):
            sheet.alpha_composite(Image.fromarray(gui_view(k, cell), "RGBA"), (i * cell, 0))
            sheet.alpha_composite(Image.fromarray(paint(k), "RGBA").resize((cell, cell), Image.NEAREST), (i * cell, cell))
        sheet = sheet.resize((sheet.width * 2, sheet.height * 2), Image.NEAREST)
        sheet.save(a.preview)
        print("preview", a.preview, len(keys), "cubes")
        return 0
    out = files()
    stale = []
    for path, data in out.items():
        old = open(path, "rb").read() if os.path.exists(path) else None
        if old != data:
            stale.append(path)
            if not a.check:
                os.makedirs(os.path.dirname(path), exist_ok=True)
                with open(path, "wb") as f:
                    f.write(data)
    if a.check:
        for p in stale:
            print("stale:", os.path.relpath(p, ROOT))
        return 1 if stale else 0
    print("%d cubes · wrote %d of %d files" % (len(islands()), len(stale), len(out)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
