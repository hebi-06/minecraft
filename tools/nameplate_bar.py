#!/usr/bin/env python3
"""2026-12-24 몬스터 머리 위 체력 막대 (사용자 피드백 "체력바가 싼티남" · 카드 답 "몬스터 머리 위 체력, 바코드 모양이 싼티난다 함").

예전: 이름 아래 줄에 '|' 글자 20개 (초록 · 노랑 · 빨강) — 바코드처럼 보였음.
이제: 글꼴 rpg:nbar 의 막대 그림 한 글자 (채움 0 ~ INNER 칸마다 한 글자 — 이름표 글자 표시 엔티티의 둘째 줄).
  틀 50 × 7 (어두운 테 1칸) · 안쪽 48 × 5: 빈 곳은 검붉은 바탕 (위 1칸 살짝 밝게), 채움은 위에서 아래로 밝은 빨강 → 짙은 빨강 + 끝에 밝은 한 줄.

python3 tools/nameplate_bar.py  → src/main/resources/mmorpg/vanilla/gui/hud/hud_nbar.png + hud.json 의 skill_fonts["nbar"] (tools/vanilla_hud.py 도 같은 함수를 씀)
"""
import json
import os

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "src", "main", "resources", "mmorpg", "vanilla", "gui", "hud")
NS = "rpg"

W = 50
H = 7
INNER = W - 2
COLS = 7
FIRST = 0xE700
ASCENT = 6

OUTLINE = (16, 10, 10, 235)
BG_TOP = (92, 34, 30, 215)
BG = (52, 16, 14, 210)
FILL = [(255, 150, 118, 255), (244, 88, 62, 255), (226, 58, 42, 255), (194, 38, 30, 255), (150, 24, 20, 255)]
TIP = (255, 214, 186, 255)


def glyph(n):
    """채움 n 칸 (0 ~ INNER) 의 막대 한 장"""
    im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    px = im.load()
    for x in range(W):
        for y in range(H):
            edge = x == 0 or x == W - 1 or y == 0 or y == H - 1
            corner = (x in (0, W - 1)) and (y in (0, H - 1))
            if corner:
                continue  # 둥근 모서리
            if edge:
                px[x, y] = OUTLINE
                continue
            ix = x - 1
            iy = y - 1
            if ix < n:
                c = FILL[iy]
                if ix == n - 1 and n < INNER:
                    c = TIP if iy < 2 else FILL[max(0, iy - 1)]
                px[x, y] = c
            else:
                px[x, y] = BG_TOP if iy == 0 else BG
    return im


def fonts(out=OUT):
    """막대 글자판을 쓰고 글꼴 제공자 {"nbar": [...]} 를 돌려줌"""
    n = INNER + 1
    rows = (n + COLS - 1) // COLS
    sheet = Image.new("RGBA", (COLS * W, rows * H), (0, 0, 0, 0))
    chars = []
    for r in range(rows):
        line = ""
        for c in range(COLS):
            k = r * COLS + c
            if k < n:
                sheet.paste(glyph(k), (c * W, r * H))
                line += chr(FIRST + k)
            else:
                line += "\u0000"
        chars.append(line)
    sheet.save(os.path.join(out, "hud_nbar.png"))
    return {"nbar": [{"type": "bitmap", "file": f"{NS}:gui/hud/hud_nbar.png", "height": H, "ascent": ASCENT, "chars": chars}]}


def main():
    f = fonts()
    meta_path = os.path.join(OUT, "hud.json")
    with open(meta_path, encoding="utf-8") as fh:
        meta = json.load(fh)
    meta.setdefault("skill_fonts", {}).update(f)
    meta["nbar"] = {"first": FIRST, "inner": INNER, "width": W}
    with open(meta_path, "w", encoding="utf-8") as fh:
        json.dump(meta, fh, ensure_ascii=False, separators=(",", ":"))
    print("nbar glyphs", INNER + 1)


if __name__ == "__main__":
    main()
