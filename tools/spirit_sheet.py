#!/usr/bin/env python3
"""정령 등급표 한 장 (2027-01-02 — 사용자에게 보여 주는 그림 · 게임 파일과 무관): python3 tools/spirit_sheet.py out.png"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bedrock_preview as BP  # noqa: E402
import spirit_mobs as SM  # noqa: E402

B, R = "/usr/share/fonts/opentype/noto/NotoSansCJK-Black.ttc", "/usr/share/fonts/opentype/noto/NotoSansCJK-Medium.ttc"
KEY = (1, 2, 3)
COL = {"불": (255, 128, 48), "번개": (168, 120, 255), "물": (80, 176, 255), "얼음": (150, 226, 255), "바위": (224, 168, 88)}


def font(p, s):
    return ImageFont.truetype(p, s, index=1)


def draw(key, anim, t, S, dv=(0.6, 0.24, 1.0), fit=0.94):
    """정령 하나를 투명 바탕으로 (2배로 그려 줄임)"""
    _, geo, im, _, an = SM.build(key)
    env = {"life_time": 0.4, "anim_time": t, "modified_distance_moved": 0.0, "modified_move_speed": 0.0}
    rot, pos, scl = BP.pose(an, ["idle"] + ([anim] if anim else []), t, env)
    qs = BP.quads(geo, im, rot, pos, scl, 1.0)
    d = np.array(dv, float) / np.linalg.norm(dv)
    right = np.cross(-d, [0, 1, 0])
    right /= np.linalg.norm(right)
    up = np.cross(right, -d)
    P = np.array([q[0] for q in qs])
    X, Y, Z = P @ right, P @ up, P @ d
    k = min(S[0] * 2 * fit / (X.max() - X.min()), S[1] * 2 * fit / (Y.max() - Y.min()))
    cx, cy = (X.max() + X.min()) / 2, (Y.max() + Y.min()) / 2
    W, H = S[0] * 2, S[1] * 2
    out = Image.new("RGB", (W, H), KEY)
    g = ImageDraw.Draw(out)
    lit = Image.new("L", (W, H), 0)
    gl = ImageDraw.Draw(lit)
    for i in np.argsort(Z.mean(1)):
        _, c, n = qs[i]
        if n @ d <= 0:
            continue
        sh = 1.0 if c[3] < 255 else 0.80 + 0.20 * max(0, n[1]) + 0.13 * max(0, n[2]) - 0.05 * abs(n[0])
        poly = [(W / 2 + (x - cx) * k, H / 2 - (y - cy) * k) for x, y in zip(X[i], Y[i])]
        g.polygon(poly, fill=tuple(int(max(4, min(255, v * sh))) for v in c[:3]))
        gl.polygon(poly, fill=255 if c[3] < 255 else 0)
    a = np.asarray(out).astype(int)
    al = np.where((np.abs(a - np.array(KEY)).sum(2) == 0), 0, 255).astype(np.uint8)
    im = Image.fromarray(np.dstack([a.astype(np.uint8), al]), "RGBA").resize(S, Image.LANCZOS)
    return im, lit.resize(S, Image.LANCZOS)


def cell(W, H, key, name, el, anim=None, t=0.0, dv=(0.6, 0.24, 1.0), big=False):
    yy, xx = np.mgrid[0:H, 0:W]
    r = np.hypot((xx - W * 0.5) / (W * 0.62), (yy - H * 0.56) / (H * 0.62))
    k = np.clip(1 - r, 0, 1)[..., None] ** 1.2
    c = np.array(COL[el], float)
    out = Image.fromarray(np.clip(np.array([20, 22, 34.0]) * (1 - k) + (c * 0.42 + 20) * k, 0, 255).astype(np.uint8), "RGB").convert("RGBA")
    top = 96 if big else 62
    im, lit = draw(key, anim, t, (W - 20, H - top - 14), dv)
    at = (10, top)
    sh = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    sh.paste(Image.new("RGBA", im.size, (*(int(v) for v in c), 255)), at, lit)
    b = np.asarray(sh.filter(ImageFilter.GaussianBlur(16 if big else 9))).astype(float)
    b[..., 3] *= 0.75
    out.alpha_composite(Image.fromarray(b.astype(np.uint8), "RGBA"))
    out.alpha_composite(im, at)
    d = ImageDraw.Draw(out)
    d.text((16, 9), name, font=font(B, 42 if big else 27), fill="white", stroke_width=2, stroke_fill=(12, 12, 20))
    d.text((17, 64 if big else 42), el, font=font(R, 24 if big else 18), fill=tuple(int(v * 0.7 + 76) for v in c))
    return out.convert("RGB")


def main():
    G = 8
    rows = [("중위 정령", "1차 정령술사가 부름", 4, 262, [("spirit_fox", "불여우", "불", None, 0), ("spirit_bird", "번개새", "번개", "fly", 0.0), ("spirit_serpent", "물뱀", "물", "coil", 0.0), ("spirit_stag", "얼음사슴", "얼음", None, 0)]),
            ("고위 정령", "각성이 부르고 반전이 변하는 몸", 3, 330, [("spirit_fox3", "세 꼬리 불여우", "불", "run", 0.0), ("spirit_thunderbird", "썬더버드", "번개", "fly", 0.0), ("spirit_leviathan", "레비아탄", "물", "coil", 0.0),
                                                         ("spirit_elk", "큰뿔 얼음사슴", "얼음", None, 0), ("spirit_bear", "바위곰", "바위", None, 0), ("spirit_bear", "바위곰 (일어섬)", "바위", "rear", 0.6)]),
            ("화염의 최고위 정령", "각성 궁극기", 1, 640, [("spirit_ninetail", "구미호", "불", "howl", 0.14)])]
    W = 1180
    H = sum(70 + (math.ceil(len(c) / n)) * (h + G) for _, _, n, h, c in rows) + G
    S = Image.new("RGB", (W, H), (12, 13, 20))
    d = ImageDraw.Draw(S)
    y = 6
    for title, sub, n, h, cells in rows:
        d.text((14, y + 8), title, font=font(B, 36), fill="white")
        d.text((26 + d.textlength(title, font=font(B, 36)), y + 24), sub, font=font(R, 22), fill=(160, 168, 186))
        y += 66
        w = (W - G * (n + 1)) // n
        for i, (key, name, el, anim, t) in enumerate(cells):
            S.paste(cell(w, h, key, name, el, anim, t, big=n == 1, dv=(0.5, 0.2, 1.0) if n == 1 else (0.6, 0.24, 1.0)), (G + (i % n) * (w + G), y + (i // n) * (h + G)))
        y += math.ceil(len(cells) / n) * (h + G) + 4
    S.save(sys.argv[1])
    print(S.size)


if __name__ == "__main__":
    main()
