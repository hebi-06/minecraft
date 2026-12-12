#!/usr/bin/env python3
"""2026-12-12 큐브 자동분해 표시의 큐브 그림 (화면 아래 — client CubeAutoHud): 18×18 (9칸에 2배로), 비스듬히 본 상자 — 윗면 밝은 금빛 · 왼쪽 면 · 어두운 오른쪽 면,
금테 · 가운데 모서리의 청록 자물쇠 판 (장비 큐브 아이템 tools/gear_cube_art.py 와 같은 느낌의 금테 상자).

  python3 tools/cube_auto_icon.py                 # 씀 (assets/mmorpg/textures/gui/sprites/hud/cube_auto.png)
  python3 tools/cube_auto_icon.py --check         # 쓸 것이 없는지 (다르면 1)
  python3 tools/cube_auto_icon.py --preview out.png   # 12배로 키운 그림
"""
import argparse
import io
import os
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "mmorpg", "textures", "gui", "sprites", "hud", "cube_auto.png")
S = 18

OUTLINE = (38, 28, 20)
TOP = (236, 196, 108)
TOP_HI = (255, 232, 160)
LEFT = (176, 124, 62)
LEFT_SH = (140, 96, 48)
RIGHT = (112, 74, 40)
RIGHT_SH = (88, 58, 32)
BAND = (255, 222, 120)
BAND_SH = (196, 150, 60)
PLATE = (70, 200, 220)
PLATE_HI = (190, 250, 255)


def draw():
    """비스듬히 본 상자: 윗면 마름모 (9,1)-(17,5)-(9,9)-(1,5), 왼쪽 면 (1,5)-(9,9)-(9,17)-(1,13), 오른쪽 면 (9,9)-(17,5)-(17,13)-(9,17)"""
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    px = im.load()

    def top_y(x):
        """윗면 위 · 아래 변의 y (x 칸 가운데)"""
        ax = abs(x + 0.5 - 9.0)
        return 5.0 - 4.0 * (1 - ax / 8.0), 5.0 + 4.0 * (1 - ax / 8.0)

    for x in range(1, 17):
        t0, t1 = top_y(x)
        left = x < 9
        for y in range(S):
            m = y + 0.5
            if t0 <= m < t1:
                # 윗면: 왼쪽 위가 밝음 · 가운데를 지나는 금테 (두 대각선)
                u = (x + 0.5 - 9.0) / 8.0
                v = (m - 5.0) / 4.0
                c = TOP_HI if (u + v) < -0.15 else TOP
                if abs(u - v) < 0.2 or abs(u + v) < 0.2:
                    c = BAND
                px[x, y] = c + (255,)
            elif t1 <= m < t1 + 8.0:
                d = m - t1
                c = (LEFT if d < 5.0 else LEFT_SH) if left else (RIGHT if d < 5.0 else RIGHT_SH)
                # 옆면 가운데 금테 (세로 한 줄)
                if x in (4, 5):
                    c = BAND
                elif x in (12, 13):
                    c = BAND_SH
                px[x, y] = c + (255,)
    # 가운데 모서리의 자물쇠 판 (청록 보석 2×3)
    for (x, y, c) in [(8, 11, PLATE_HI), (9, 11, PLATE), (8, 12, PLATE), (9, 12, PLATE), (8, 13, PLATE), (9, 13, (40, 140, 160))]:
        px[x, y] = c + (255,)
    # 테두리 (어두운 한 줄 — 바깥 + 가운데 세로 모서리)
    src = im.copy().load()
    for y in range(S):
        for x in range(S):
            if src[x, y][3]:
                continue
            for (ox, oy) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + ox, y + oy
                if 0 <= nx < S and 0 <= ny < S and src[nx, ny][3]:
                    px[x, y] = OUTLINE + (255,)
                    break
    return im


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--preview")
    args = ap.parse_args()
    im = draw()
    buf = io.BytesIO()
    im.save(buf, "PNG")
    data = buf.getvalue()
    if args.preview:
        im.resize((S * 12, S * 12), Image.NEAREST).save(args.preview)
        print("preview", args.preview)
        return
    if args.check:
        same = os.path.exists(OUT) and open(OUT, "rb").read() == data
        print("같음" if same else "다름: " + os.path.relpath(OUT, ROOT))
        sys.exit(0 if same else 1)
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "wb") as f:
        f.write(data)
    print("wrote", os.path.relpath(OUT, ROOT), im.size)


if __name__ == "__main__":
    main()
