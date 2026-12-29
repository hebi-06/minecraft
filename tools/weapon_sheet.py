#!/usr/bin/env python3
"""무기 디자인 시안 장 (2026-12-29) — 어두운 바탕에 비스듬히 놓은 무기 카드. 게임 파일과 무관 (사용자에게 보여 주는 그림).

  python3 tools/weapon_sheet.py out.png weapon_c_abyss 심해 영웅 [종류 …]     # 컨셉 도구의 DESIGNS 를 카드로 (종류가 하나면 크게)
"""
import importlib
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_laevateinn as L  # noqa: E402

FONT_B = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
FONT_R = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
KR = 1  # ttc 안의 한국어 자리 (Noto Sans CJK: JP · KR · SC · TC · HK)
TYPE = {"sword": "검", "dagger": "단검", "axe": "도끼", "shield": "방패", "bow": "활", "wand": "완드", "greatsword": "마검", "lance": "창",
        "scythe": "낫", "hammer": "망치", "scepter": "홀"}
POSE = {"shield": (118, 8, 0), "bow": (108, 8, 14)}  # yaw · pitch · roll


def cut(model, frame, yaw, pitch, roll, scale):
    """투명 바탕으로 (검은 · 흰 바탕 두 번 그려 알파를 셈)"""
    a = np.asarray(L.render(model, frame, yaw, pitch, scale, bg=(0, 0, 0), roll=roll), float)
    b = np.asarray(L.render(model, frame, yaw, pitch, scale, bg=(255, 255, 255), roll=roll), float)
    al = np.clip(1.0 - (b - a).mean(axis=2) / 255.0, 0, 1)
    rgb = np.where(al[..., None] > 0.004, a / np.maximum(al[..., None], 0.004), 0)
    return Image.fromarray(np.dstack([np.clip(rgb, 0, 255), al * 255]).astype(np.uint8), "RGBA")


def card(model, frame, w, h, wtype, name, sub, tint, big=False):
    yaw, pitch, roll = POSE.get(wtype, (116, 14, 45))
    bg = np.zeros((h, w, 3))
    yy, xx = np.mgrid[0:h, 0:w]
    r = np.hypot((xx - w * 0.52) / (w * 0.62), (yy - h * 0.5) / (h * 0.66))
    k = np.clip(1 - r, 0, 1)[..., None] ** 1.25
    bg = np.array([13, 14, 22.0]) * (1 - k) + (np.array(tint, float) * 0.42 + 8) * k
    out = Image.fromarray(np.clip(bg, 0, 255).astype(np.uint8), "RGB").convert("RGBA")
    s = 10.0
    im = cut(model, frame, yaw, pitch, roll, s)
    fit = min((w - 44) / im.width, (h - 40) / im.height)
    s = max(2.0, s * fit)
    im = cut(model, frame, yaw, pitch, roll, s)
    x, y = (w - im.width) // 2 + (12 if wtype not in POSE else 44), (h - im.height) // 2 + 6  # (서 있는 방패 · 활은 글자를 피해 오른쪽으로)
    glow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    glow.alpha_composite(im, (max(0, x), max(0, y)))
    g = glow.filter(ImageFilter.GaussianBlur(9 if not big else 14))
    ga = np.asarray(g).astype(float)
    ga[..., 3] *= 0.55
    out.alpha_composite(Image.fromarray(ga.astype(np.uint8), "RGBA"))
    out.alpha_composite(glow)
    d = ImageDraw.Draw(out)
    f1, f2 = ImageFont.truetype(FONT_R, 20 if not big else 26, index=KR), ImageFont.truetype(FONT_B, 28 if not big else 40, index=KR)
    col = tuple(int(c * 0.55 + 255 * 0.45) for c in tint)
    d.text((18, 12), sub, font=f1, fill=(196, 202, 214))
    d.text((17, 34 if not big else 42), name, font=f2, fill=col, stroke_width=2, stroke_fill=(8, 9, 14))
    return out.convert("RGB")


def sheet(path, module, concept, sub, types=None, tint=None, frame=3, cols=2, cw=452, ch=372, notes=None):
    m = importlib.import_module(module)
    types = types or list(m.DESIGNS)
    tint = tint or getattr(m, "TINT", (60, 170, 190))
    cards = []
    for t in types:
        model, img, _, _ = L.build(m.DESIGNS[t]())
        fr = L.frames_of(model, img)
        big = len(types) == 1
        cards.append(card(model, fr[frame], 900 if big else cw, 760 if big else ch, t, "%s %s" % (concept, TYPE[t]), (notes or getattr(m, "NOTES", {})).get(t, sub), tint, big))
    if len(cards) == 1:
        cards[0].save(path, quality=92)
        print(path, cards[0].size)
        return
    rows = int(math.ceil(len(cards) / cols))
    gap = 8
    out = Image.new("RGB", (cols * cw + (cols + 1) * gap, rows * ch + (rows + 1) * gap), (6, 7, 10))
    for i, c in enumerate(cards):
        out.paste(c, (gap + (i % cols) * (cw + gap), gap + (i // cols) * (ch + gap)))
    out.save(path, quality=92)
    print(path, out.size)


if __name__ == "__main__":
    sheet(sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4], sys.argv[5:])
