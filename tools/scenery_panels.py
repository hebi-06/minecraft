#!/usr/bin/env python3
"""먼 풍경 판 (2026-12-19 — claude/landmark-builds.md "남쪽 바다 건너 무스펠 화산 불빛 (먼 풍경 판)").

무스펠 섬은 방패 성벽에서 1200칸 밖이라 클라이언트가 불러오지 않는다. 연출 카메라 (5-1 「방패 성벽」 2 컷 · 5-3 「불의 밤」 1 컷) 앞 약 100칸에 이 판을
크게 세워 수평선 위의 화산섬처럼 보이게 한다 (vanilla.FarPanel — 그 사람에게만 · 늘 밝게).

판: 512 × 160 (3.2 : 1) — 화산 셋 (가운데가 가장 높음 · 꼭대기 분화구 불빛 · 비탈의 용암 줄기) · 가운데 분화구에서 오르는 연기 기둥 · 밑동의 바다 안개.
그림 자리 (FarPanel.at 의 u · v — 연출 코드가 분화구에 불을 터뜨림): 왼쪽 (0.24, 0.50) · 가운데 (0.52, 0.22) · 오른쪽 (0.79, 0.44).

모델: 32 × 10 단위의 평평한 판 하나 (앞 · 뒤 — 뒤는 거울) → rpg:item/scenery/muspel_far · 아이템 rpg:scenery/muspel_far.
"""
import json
import math
import os
import random

import cairocffi as cairo
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RPG = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg")
W, H = 512, 160

# 화산 (꼭대기 u · v · 분화구 반폭 · 밑동 반폭) — FarPanel 의 분화구 자리와 같게 (Ch5Scenes.MUSPEL_PEAKS)
PEAKS = [(0.24, 0.50, 0.020, 0.24), (0.52, 0.22, 0.026, 0.36), (0.79, 0.44, 0.020, 0.22)]


def peak_y(x, p):
    """화산 하나의 윗면 높이 (v — 위 0 · 아래 1). 꼭대기 가까이 가파르고 밑동으로 갈수록 완만 (오목한 비탈)"""
    u, v, crater, half = p
    d = abs(x - u)
    if d <= crater:
        # 분화구: 가운데가 조금 꺼짐
        return v + 0.025 * (1 - (d / crater) ** 2)
    k = min(1.0, (d - crater) / (half - crater))
    return v + (1.0 - v) * (k ** 0.62)


def surface(x):
    return min(peak_y(x, p) for p in PEAKS)


def paint():
    s = cairo.ImageSurface(cairo.FORMAT_ARGB32, W, H)
    c = cairo.Context(s)
    rnd = random.Random(6600)

    # 연기 기둥 (가운데 분화구 → 위로 오르며 오른쪽으로 흐름 · 아래는 불빛에 물듦)
    cu, cv = PEAKS[1][0], PEAKS[1][1]
    for i in range(90):
        k = (i / 89) ** 0.9
        x = (cu + 0.07 * k ** 1.6 + rnd.uniform(-0.010, 0.010) * (0.4 + k)) * W
        y = (cv - 0.01 - (cv - 0.07) * k) * H
        r = (0.012 + 0.040 * k) * W * rnd.uniform(0.75, 1.2)
        lit = max(0.0, 1 - k * 2.0)
        base = (0.24 + 0.10 * k, 0.19 + 0.08 * k, 0.21 + 0.08 * k)
        col = tuple(base[j] * (1 - lit) + (0.85, 0.34, 0.10)[j] * lit for j in range(3))
        g = cairo.RadialGradient(x - r * 0.25, y - r * 0.3, 0, x, y, r)
        g.add_color_stop_rgba(0, *col, 0.30 * (1 - 0.45 * k))
        g.add_color_stop_rgba(0.6, *col, 0.16 * (1 - 0.45 * k))
        g.add_color_stop_rgba(1, *col, 0)
        c.set_source(g)
        c.arc(x, y, r, 0, math.tau)
        c.fill()

    # 섬 몸 (화산 셋의 윗면 — 위가 조금 밝은 현무암)
    c.move_to(0, H)
    n = 256
    for i in range(n + 1):
        x = i / n
        c.line_to(x * W, surface(x) * H)
    c.line_to(W, H)
    c.close_path()
    g = cairo.LinearGradient(0, PEAKS[1][1] * H, 0, H)
    g.add_color_stop_rgb(0, 0.20, 0.12, 0.14)
    g.add_color_stop_rgb(0.55, 0.13, 0.08, 0.10)
    g.add_color_stop_rgb(1, 0.09, 0.06, 0.07)
    c.set_source(g)
    c.fill_preserve()
    c.save()
    c.clip()

    # 골짜기 · 등성이 (꼭대기에서 밑동으로 — 어두운 줄 · 밝은 줄)
    for p in PEAKS:
        u, v, crater, half = p
        for j in range(14):
            spread = (j / 13 - 0.5) * 2  # -1 .. 1
            light = j % 3 == 0
            c.set_source_rgba(*(0.30, 0.19, 0.19) if light else (0.05, 0.03, 0.04), 0.22 if light else 0.55)
            c.set_line_width(rnd.uniform(0.8, 1.8))
            x0 = u + spread * crater * 0.8
            c.move_to(x0 * W, (v + 0.035) * H)
            reach = rnd.uniform(0.45, 0.85)
            for t in range(1, 17):
                k = t / 16 * reach
                x = x0 + spread * half * 0.75 * k ** 1.5 + math.sin(k * 6 + j) * 0.004
                y = v + 0.035 + (1.0 - v) * k
                y = max(y, surface(x) + 0.02)
                c.line_to(x * W, y * H)
            c.stroke()

    # 용암 줄기 (분화구에서 비탈로 — 넓은 붉은 빛 · 가는 노란 속)
    def lava(p, off, length, wob):
        u, v, crater, half = p
        pts = []
        for t in range(0, 25):
            k = t / 24 * length
            x = u + off * crater * 0.6 + off * half * 0.42 * k ** 1.4 + math.sin(k * 11 + wob) * 0.005
            y = v + 0.02 + (1.0 - v) * k
            y = max(y, surface(x) + 0.015)
            pts.append((x * W, y * H))
        for width, rgba in ((7.0, (1.0, 0.30, 0.06, 0.22)), (3.6, (1.0, 0.42, 0.08, 0.55)), (1.6, (1.0, 0.78, 0.30, 0.95))):
            c.set_line_width(width)
            c.set_line_cap(cairo.LINE_CAP_ROUND)
            c.set_line_join(cairo.LINE_JOIN_ROUND)
            g2 = cairo.LinearGradient(pts[0][0], pts[0][1], pts[-1][0], pts[-1][1])
            g2.add_color_stop_rgba(0, *rgba)
            g2.add_color_stop_rgba(1, rgba[0], rgba[1] * 0.6, rgba[2], 0)
            c.set_source(g2)
            c.move_to(*pts[0])
            for q in pts[1:]:
                c.line_to(*q)
            c.stroke()

    lava(PEAKS[1], -1, 0.62, 0.3)
    lava(PEAKS[1], 1, 0.48, 1.7)
    lava(PEAKS[1], 0.35, 0.80, 2.9)
    lava(PEAKS[0], 1, 0.55, 0.9)
    lava(PEAKS[0], -1, 0.38, 2.2)
    lava(PEAKS[2], -1, 0.50, 1.1)
    lava(PEAKS[2], 0.6, 0.66, 2.5)
    c.restore()

    # 분화구 불빛 (둥근 빛 — 가운데가 가장 큼)
    for i, p in enumerate(PEAKS):
        u, v, crater, half = p
        x, y = u * W, (v + 0.01) * H
        r = (0.075 if i == 1 else 0.05) * W
        g = cairo.RadialGradient(x, y, 0, x, y, r)
        g.add_color_stop_rgba(0, 1.0, 0.86, 0.48, 0.95)
        g.add_color_stop_rgba(0.25, 1.0, 0.48, 0.10, 0.70)
        g.add_color_stop_rgba(1, 1.0, 0.25, 0.05, 0)
        c.set_source(g)
        c.arc(x, y, r, 0, math.tau)
        c.fill()

    # 밑동의 바다 안개 (수평선에 녹아듦)
    g = cairo.LinearGradient(0, H * 0.86, 0, H)
    g.add_color_stop_rgba(0, 0.85, 0.50, 0.32, 0)
    g.add_color_stop_rgba(1, 0.85, 0.50, 0.32, 0.42)
    c.set_source(g)
    c.rectangle(0, H * 0.86, W, H * 0.14)
    c.fill()
    return s


def to_pil(s):
    """cairo ARGB32 (미리 곱한 알파 · BGRA) → PIL RGBA"""
    buf = bytes(s.get_data())
    im = Image.frombuffer("RGBA", (W, H), buf, "raw", "BGRA", 0, 1).copy()
    px = im.load()
    for y in range(H):
        for x in range(W):
            r, g, b, a = px[x, y]
            if 0 < a < 255:
                px[x, y] = (min(255, r * 255 // a), min(255, g * 255 // a), min(255, b * 255 // a), a)
    return im


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)
        f.write("\n")


def grain(im):
    """현무암 잔 무늬: 다 덮인 몸 픽셀 (불투명 · 어두운 것) 에 ±7 밝기 · 몇 픽셀 크기 덩어리 (마인크래프트 그림 결)"""
    rnd = random.Random(4380)
    px = im.load()
    blocks = {}
    for y in range(H):
        for x in range(W):
            r, g, b, a = px[x, y]
            if a < 250 or r > 120:
                continue
            key = (x // 3, y // 2)
            if key not in blocks:
                blocks[key] = rnd.randint(-7, 7)
            d = blocks[key] + rnd.randint(-2, 2)
            px[x, y] = (max(0, min(255, r + d)), max(0, min(255, g + d)), max(0, min(255, b + d)), a)
    return im


def main():
    im = grain(to_pil(paint()))
    tex = os.path.join(RPG, "textures", "item", "scenery", "muspel_far.png")
    os.makedirs(os.path.dirname(tex), exist_ok=True)
    im.save(tex)
    t = "rpg:item/scenery/muspel_far"
    write_json(os.path.join(RPG, "models", "item", "scenery", "muspel_far.json"), {
        "textures": {"0": t, "particle": t},
        "elements": [{"from": [-8, 0, 8], "to": [24, 10, 8], "shade": False,
                      "faces": {"south": {"uv": [0, 0, 16, 16], "texture": "#0"}, "north": {"uv": [16, 0, 0, 16], "texture": "#0"}}}]})
    write_json(os.path.join(RPG, "items", "scenery", "muspel_far.json"), {"model": {"type": "minecraft:model", "model": "rpg:item/scenery/muspel_far"}})
    print("먼 풍경 판 rpg:scenery/muspel_far", im.size)


if __name__ == "__main__":
    main()
