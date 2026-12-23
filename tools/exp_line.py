#!/usr/bin/env python3
"""2026-12-24 경험치 줄 (사용자 피드백 "레벨 UI 개선 필요 바닐라 레벨 창 말고 인벤토리 아래에 줄로 표현").

바닐라 경험치 막대 · 초록 레벨 숫자 대신 화면 맨 아래 (핫바 밑) 를 가로지르는 얇은 줄 — 액션바 HUD 의 글자로 그리고, 셰이더
(assets/minecraft/shaders/core/text.vsh rpgExpLine) 가 가운데 오른쪽 아주 먼 곳 (4000 + x) 의 이 글자를 화면 너비 전체로 늘려 맨 아래에 붙임.

  바탕 BG: 256 × 4 (위 1칸 어두운 테 · 아래 3칸 반투명 남색)
  채움 strip_<w>: 흰 조각 w × 3 (w = 1, 2, 4 … 128 — 글자 색으로 물들임, 위 줄이 가장 밝음) → 채운 너비만큼 이어 붙임

python3 tools/exp_line.py  → src/main/resources/mmorpg/vanilla/gui/hud/hud_expl_*.png + hud.json 의 skill_fonts["expl"] · "expl" (tools/vanilla_hud.py 도 같은 함수를 씀)
"""
import json
import os

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "src", "main", "resources", "mmorpg", "vanilla", "gui", "hud")
NS = "rpg"

W = 256
BG_H = 4
FILL_H = 3
# 글꼴 규칙: ascent 는 높이보다 클 수 없음 → 그림을 GLYPH_H 로 (아래는 투명 — 셰이더가 화면 밖으로 보냄)
GLYPH_H = 8
STRIPS = [1, 2, 4, 8, 16, 32, 64, 128]
FIRST = 0xE780
# 줄 위 = 액션바 줄 위 (ascent 7 → 글자 위가 줄 위) · 채움은 그 1칸 아래
BG_ASCENT = 7
FILL_ASCENT = 6

EDGE = (8, 8, 16, 235)
BG = (18, 20, 34, 185)
SHADES = [255, 222, 186]


def bg_glyph():
    im = Image.new("RGBA", (W, GLYPH_H), (0, 0, 0, 0))
    px = im.load()
    for x in range(W):
        px[x, 0] = EDGE
        for y in range(1, BG_H):
            px[x, y] = BG
    return im


def strip_glyph(w):
    im = Image.new("RGBA", (max(STRIPS), GLYPH_H), (0, 0, 0, 0))
    px = im.load()
    for x in range(w):
        for y in range(FILL_H):
            s = SHADES[y]
            px[x, y] = (s, s, s, 255)
    return im


def fonts(out=OUT):
    """줄 그림을 쓰고 (글꼴 제공자 {"expl": [...]}, 자리 정보) 를 돌려줌"""
    bg = bg_glyph()
    bg.save(os.path.join(out, "hud_expl_bg.png"))
    strips = Image.new("RGBA", (max(STRIPS) * len(STRIPS), GLYPH_H), (0, 0, 0, 0))
    line = ""
    for i, w in enumerate(STRIPS):
        strips.paste(strip_glyph(w), (i * max(STRIPS), 0))
        line += chr(FIRST + 1 + i)
    strips.save(os.path.join(out, "hud_expl_strip.png"))
    prov = [
        {"type": "bitmap", "file": f"{NS}:gui/hud/hud_expl_bg.png", "height": GLYPH_H, "ascent": BG_ASCENT, "chars": [chr(FIRST)]},
        {"type": "bitmap", "file": f"{NS}:gui/hud/hud_expl_strip.png", "height": GLYPH_H, "ascent": FILL_ASCENT, "chars": [line]},
    ]
    meta = {"first": FIRST, "w": W, "strips": STRIPS}
    return {"expl": prov}, meta


def main():
    f, meta = fonts()
    meta_path = os.path.join(OUT, "hud.json")
    with open(meta_path, encoding="utf-8") as fh:
        m = json.load(fh)
    m.setdefault("skill_fonts", {}).update(f)
    m["expl"] = meta
    with open(meta_path, "w", encoding="utf-8") as fh:
        json.dump(m, fh, ensure_ascii=False, separators=(",", ":"))
    print("expl", meta)


if __name__ == "__main__":
    main()
