#!/usr/bin/env python3
"""2027-01-01 평타 색 그림 (rules_more SLASH_COLOR — 평타 색 = 든 무기의 색).
게임에서 쓰는 참격 그림 (basic_slash_art.render) 에 게임과 같은 셈 (core SlashColors) 으로 색을 입혀 한 장에 — 색을 고치면 이것으로 먼저 봄.

  python3 tools/slash_color_sheet.py 폴더            # weapons_night · weapons_grass · weapons_sky.png (무기 29 — 바탕 셋)
"""
import json
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
sys.path.insert(0, HERE)
import basic_slash_art as art  # noqa: E402

RES = os.path.join(ROOT, "core/src/main/resources/mmorpg")
MORE = json.load(open(os.path.join(RES, "rules_more.json"), encoding="utf8"))
SC = MORE["SLASH_COLOR"]
CONCEPTS = MORE["WEAPON_CONCEPTS"]["concepts"]
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
BGS = {"night": (26, 30, 40), "grass": (86, 124, 52), "sky": (150, 184, 250)}


def white(c, t):
    return [x + (1 - x) * t for x in c]


def tint(concept):
    """core SlashColors.weapon → (몸통, 날 끝)"""
    w = SC["weapons"][concept]
    own = CONCEPTS[concept].get("slash") or {}
    return w["glow"], own.get("core") or white(w["glow"], SC["white"])


def slash(glow, core, bg, k=3, alpha=0.95):
    """참격 한 장 (칸 k) 을 바탕 bg 위에 — 글자 표시와 같은 섞기 (몸 → 날)"""
    lum, a, c = art.render(k)
    h, w = lum.shape
    out = np.zeros((h, w, 3)) + np.array(bg) / 255.0
    body = lum[..., None] * np.array(glow)
    a1 = (a * alpha)[..., None]
    out = out * (1 - a1) + body * a1
    c1 = (c * alpha)[..., None]
    out = out * (1 - c1) + np.array(core) * c1
    return Image.fromarray((np.clip(out, 0, 1) * 255).astype(np.uint8))


def icon(concept, kind="sword", size=48):
    p = os.path.join(ROOT, f"src/main/resources/assets/rpg/textures/item/{kind}/{kind}_{concept}.png")
    if not os.path.exists(p):
        return None
    im = Image.open(p).convert("RGBA")
    if im.height > im.width:
        im = im.crop((0, 0, im.width, im.width))
    return im.resize((size, size), Image.NEAREST)


def label(d, xy, text, size, fill, anchor="mm"):
    d.text(xy, text, font=ImageFont.truetype(FONT, size, index=1), fill=fill, anchor=anchor)


def sheet_weapons(path, bg):
    keys = [k for k in MORE["WEAPON_CONCEPTS"]["order"]]
    cols, cw, ch = 6, 270, 250
    rows = (len(keys) + cols - 1) // cols
    im = Image.new("RGB", (cols * cw, rows * ch), (20, 23, 31))
    d = ImageDraw.Draw(im)
    for i, k in enumerate(keys):
        x, y = i % cols * cw, i // cols * ch
        g, c = tint(k)
        im.paste(slash(g, c, BGS[bg]), (x + 7, y + 6))
        ic = icon(k)
        if ic:
            im.paste(ic, (x + 7 + 128 - 24, y + 6 + 110), ic)
        label(d, (x + cw // 2, y + 222), CONCEPTS[k]["name"], 24, (240, 240, 245))
    im.save(path)


if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "."
    os.makedirs(out, exist_ok=True)
    for b in BGS:
        sheet_weapons(os.path.join(out, f"weapons_{b}.png"), b)
