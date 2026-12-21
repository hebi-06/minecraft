#!/usr/bin/env python3
"""2026-12-22 대화창 얼굴 판 (npc.Portraits — 모델 rpg:item/portrait_frame): 64 × 64 금테 둥근 판.

- 바깥 금테 3픽셀 (빛은 왼쪽 위) · 안쪽 짙은 선 · 짙은 남색 바탕 (가운데가 조금 밝은 동심원 단계 — 픽셀 그림)
- 위에 붉은 보석 하나 · 좌 · 우 · 아래 금 못
- 그 위에 NPC 머리 (플레이어 머리 아이템 — 모델 rpg:item/portrait_head 가 4배)

게임: assets/rpg/textures/item/ui/portrait_frame.png (아이템 아틀라스 — 그림 하나).
python3 tools/portrait_frame.py [--preview 그림.png]
"""
import math
import os
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg", "textures", "item", "ui", "portrait_frame.png")

N = 64
C = (N - 1) / 2.0

GOLD = [(92, 60, 18), (138, 96, 30), (186, 136, 46), (222, 178, 74), (246, 214, 122), (255, 240, 182)]
LINE = (58, 38, 12)
BG = [(14, 20, 40), (18, 26, 52), (23, 33, 64), (29, 41, 78), (35, 50, 92), (42, 60, 106)]
RUBY = [(96, 16, 20), (170, 34, 38), (220, 70, 64), (255, 176, 160)]


def gold_at(dx, dy, r, outer):
    # 빛: 왼쪽 위 (-1, -1)
    t = (-dx - dy) / (r * math.sqrt(2)) if r > 0 else 0
    k = (t + 1) / 2  # 0 (오른쪽 아래) .. 1 (왼쪽 위)
    i = 1 + int(k * 3.999)  # 1..4
    if outer and t > 0.55:
        i = 5
    if not outer and t < -0.4:
        i = 0
    return GOLD[i]


def build():
    im = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    px = im.load()
    for y in range(N):
        for x in range(N):
            dx, dy = x - C, y - C
            r = math.hypot(dx, dy)
            if r >= 31.6:
                continue
            if r >= 30.6:
                px[x, y] = gold_at(dx, dy, r, True) + (255,)
            elif r >= 28.6:
                px[x, y] = gold_at(dx, dy, r, False) + (255,)
            elif r >= 27.6:
                px[x, y] = LINE + (255,)
            else:
                # 바탕: 왼쪽 위로 조금 치우친 가운데가 밝음 (동심원 6단계)
                d = math.hypot(dx + 4, dy + 5) / 31.0
                i = max(0, min(5, 5 - int(d * 6)))
                if r >= 26.6:
                    i = 0
                px[x, y] = BG[i] + (255,)
    # 금 못 (좌 · 우 · 아래 — 금테 가운데 줄)
    for (sx, sy) in ((1, 31), (61, 31), (31, 61)):
        for (ax, ay) in ((0, 0), (1, 0), (0, 1), (1, 1)):
            px[sx + ax, sy + ay] = GOLD[5 if (ax + ay) == 0 else 3] + (255,)
    # 위 보석 (마름모 7 — 금 테두리 · 붉은 속 · 빛점)
    gx, gy = 31.5, 2.5
    for y in range(0, 7):
        for x in range(27, 37):
            d = abs(x - gx) + abs(y - gy)
            if d <= 3.6:
                if d >= 2.6:
                    px[x, y] = GOLD[4 if (x < gx or y < gy) else 2] + (255,)
                else:
                    c = RUBY[1]
                    if x < gx and y < gy:
                        c = RUBY[2]
                    if x > gx and y > gy:
                        c = RUBY[0]
                    px[x, y] = c + (255,)
    px[30, 1] = RUBY[3] + (255,)
    return im


def main():
    im = build()
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    im.save(OUT)
    print("wrote", os.path.relpath(OUT, ROOT))
    if "--preview" in sys.argv:
        p = sys.argv[sys.argv.index("--preview") + 1]
        big = Image.new("RGBA", (N * 6, N * 6), (120, 150, 200, 255))
        big.alpha_composite(im.resize((N * 6, N * 6), Image.NEAREST))
        big.save(p)
        print("preview", p)


if __name__ == "__main__":
    main()
