#!/usr/bin/env python3
"""2026-12-20 7장 「거수의 뿔피리」 그림 (7-2 하랄이 공허 거수의 뿔을 깎아 만든 뿔피리 — 바닐라 염소 뿔 그림 대신):
검보라 뿔 (밑동 굵고 끝으로 휘며 가늘어짐) · 하랄이 깎은 고리 셋 (분홍 빛이 새어 나오는 홈) · 흰 뼈 입대 (가는 끝) · 밑동 가장자리의 금 · 위쪽 빛 테.

만드는 것: assets/rpg/textures/item/story/behemoth_horn.png (32 × 32) · models/item/story/behemoth_horn.json · items/story/behemoth_horn.json
게임 쪽: field.HelGate.horn() (아이템 모델 rpg:story/behemoth_horn) · quest.Ch7Scenes.hornDrop (떨어지는 뿔 그림)

  python3 tools/ch7_horn.py [--preview 그림.png]
"""
import json
import math
import os
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RPG = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg")
N = 32

OUTLINE = (14, 6, 22)
DARK = (38, 18, 58)
MID = (70, 36, 104)
LIGHT = (122, 74, 168)
SHINE = (178, 132, 220)
GLOW = (255, 79, 216)
GLOW_HI = (255, 196, 244)
BONE = (226, 214, 190)
BONE_DARK = (156, 140, 116)
GOLD = (214, 168, 74)


def bezier(t, p0, p1, p2):
    a = (1 - t) * (1 - t)
    b = 2 * (1 - t) * t
    c = t * t
    return (a * p0[0] + b * p1[0] + c * p2[0], a * p0[1] + b * p1[1] + c * p2[1])


def main():
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    px = img.load()
    # 뿔의 가운데 줄: 아래 왼쪽 (굵은 밑동 — 입을 대는 쪽이 아니라 소리가 나오는 쪽) → 위 오른쪽으로 휘어 가늘어짐 (입대)
    P0, P1, P2 = (6.5, 25.5), (8.0, 8.0), (26.5, 6.5)
    STEPS = 400
    pts = [bezier(i / STEPS, P0, P1, P2) for i in range(STEPS + 1)]

    def radius(t):
        return 5.2 * (1 - t) ** 0.9 + 1.25

    # 칸마다 가장 가까운 줄의 점 · 그 자리의 t · 반지름
    for y in range(N):
        for x in range(N):
            cx, cy = x + 0.5, y + 0.5
            best = None
            for i, (qx, qy) in enumerate(pts):
                d = math.hypot(cx - qx, cy - qy)
                if best is None or d < best[0]:
                    best = (d, i)
            d, i = best
            t = i / STEPS
            r = radius(t)
            if d > r + 0.6:
                continue
            # 줄에 수직인 쪽 (위 · 아래 — 빛은 위 왼쪽에서)
            j = min(STEPS, i + 1)
            tx, ty = pts[j][0] - pts[max(0, i - 1)][0], pts[j][1] - pts[max(0, i - 1)][1]
            ln = math.hypot(tx, ty) or 1
            nx, ny = -ty / ln, tx / ln
            side = ((cx - pts[i][0]) * nx + (cy - pts[i][1]) * ny) / max(r, 0.5)  # −1 … 1 (− = 위)
            if d > r - 0.35:
                col = OUTLINE
            else:
                k = (1 - side) / 2  # 위쪽 1
                if k > 0.82:
                    col = SHINE
                elif k > 0.6:
                    col = LIGHT
                elif k > 0.3:
                    col = MID
                else:
                    col = DARK
                # 결 (휘는 줄을 따라 가는 홈)
                if (i // 18) % 2 == 0 and abs(side) < 0.25 and 0.1 < t < 0.85:
                    col = tuple(max(0, c - 14) for c in col)
            # 하랄이 깎은 고리 셋 (분홍 빛이 새는 홈)
            for ring in (0.22, 0.42, 0.62):
                if abs(t - ring) < 0.018 and d <= r - 0.35:
                    col = GLOW_HI if side < -0.3 else GLOW
            # 입대 (가는 끝 — 흰 뼈 · 금 띠)
            if t > 0.86 and d <= r - 0.2:
                col = BONE if side < 0.2 else BONE_DARK
                if 0.86 < t < 0.89:
                    col = GOLD
            # 밑동 가장자리 (소리가 나오는 입 — 금 테 · 안은 어두운 빛)
            if t < 0.035:
                col = GOLD if d > r - 1.3 else (60, 14, 70)
            px[x, y] = col + (255,)
    # 밑동 입 안의 빛 (분홍 · 두 칸)
    for (x, y) in ((6, 25), (7, 26)):
        if px[x, y][3]:
            px[x, y] = GLOW + (255,)
    tex = os.path.join(RPG, "textures", "item", "story")
    os.makedirs(tex, exist_ok=True)
    img.save(os.path.join(tex, "behemoth_horn.png"))
    mdl = {"parent": "minecraft:item/handheld", "textures": {"layer0": "rpg:item/story/behemoth_horn"}}
    p = os.path.join(RPG, "models", "item", "story", "behemoth_horn.json")
    os.makedirs(os.path.dirname(p), exist_ok=True)
    json.dump(mdl, open(p, "w"), ensure_ascii=False, indent=2)
    p = os.path.join(RPG, "items", "story", "behemoth_horn.json")
    os.makedirs(os.path.dirname(p), exist_ok=True)
    json.dump({"model": {"type": "minecraft:model", "model": "rpg:item/story/behemoth_horn"}}, open(p, "w"), ensure_ascii=False, indent=2)
    if "--preview" in sys.argv:
        out = sys.argv[sys.argv.index("--preview") + 1]
        bg = Image.new("RGBA", (N * 10, N * 10), (40, 40, 48, 255))
        bg.alpha_composite(img.resize((N * 10, N * 10), Image.NEAREST))
        bg.save(out)
        print("preview", out)
    print("horn", img.size)


if __name__ == "__main__":
    main()
