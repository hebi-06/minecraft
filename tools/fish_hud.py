#!/usr/bin/env python3
"""2026-12-27 낚시 손맛 게이지 · 채집 막대 · 입질 표시 그림 (VanillaFishHud — 화면 가운데 조준점 바로 아래, 셰이더 core/text.vsh rpgFishGauge 가 옮김).

python3 tools/fish_hud.py   → src/main/resources/mmorpg/vanilla/gui/fish/*.png + fish.json

자리 (y = 액션바 글자 줄 위 기준 — 셰이더가 화면 가운데 + 14 로): 비트맵 글자의 위 = 글자 줄 위 + 7 − ascent → ascent = 7 − y (그림 높이 ≥ ascent 여야 함 —
모자라면 아래를 투명하게 늘림). 흰 그림은 글자 색으로 물들임 (붙잡는 칸 초록 · 물고기 등급 색 · 채움 색).
  y −1  이름 판 (글자 뒤 어두운 판)   y 0  이름 글자 (글꼴 rpg:fish_t3)
  y 11  게이지 판 184 × 16 (물빛 안쪽)  y 14 붙잡는 칸 (높이 10 — 조각 1 ~ 64) · y 13 칸 끝 빛 · 물고기 13 × 11
  y 29  채움 판 184 × 7 · y 30 채움 (높이 5)
  y 38  도움 글 (rpg:fish_t41)
  채집: y 11 막대 판 124 × 9 · y 12 채움 (높이 7)        입질: y 0 큰 「!」 12 × 22 · y 24 「우클릭!」 (rpg:fish_t27)
"""
import json
import os

from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "src", "main", "resources", "mmorpg", "vanilla", "gui", "fish")
NS = "rpg"
STRIPS = [1, 2, 4, 8, 16, 32, 64]
TRACK_W, TRACK_H = 184, 16
GBAR_W, GBAR_H = 124, 9

# 메뉴 · HUD 색 (tools/vanilla_gui.py — 판 #171b26 · 검은 테 #0b0d12 · 금 줄 #d9b25a)
PANEL = (23, 27, 38, 232)
EDGE = (11, 13, 18, 255)
GOLD = (217, 178, 90, 255)


def advance(img):
    bb = img.getchannel("A").getbbox()
    return 1 if not bb else bb[2] + 1


def frame_box(w, h, water=False):
    """검은 테 1 · 금 줄 1 · 판 (물빛이면 안쪽이 물결 띠)"""
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    p = img.load()
    for y in range(h):
        for x in range(w):
            corner = (x in (0, w - 1)) and (y in (0, h - 1))
            if corner:
                continue
            if x == 0 or y == 0 or x == w - 1 or y == h - 1:
                p[x, y] = EDGE
            elif x == 1 or y == 1 or x == w - 2 or y == h - 2:
                p[x, y] = GOLD if not ((x in (1, w - 2)) and (y in (1, h - 2))) else (150, 118, 52, 255)
            else:
                if water:
                    t = (y - 2) / max(1, h - 5)
                    base = (16 + int(14 * (1 - t)), 40 + int(26 * (1 - t)), 66 + int(30 * (1 - t)), 236)
                    # 물결 띠 (가로로 흐르는 밝은 점)
                    if (x + 3 * y) % 23 == 0 and 3 <= y <= h - 4:
                        base = (70, 120, 160, 236)
                    p[x, y] = base
                else:
                    t = (y - 2) / max(1, h - 5)
                    p[x, y] = (int(PANEL[0] * (1.1 - 0.3 * t)), int(PANEL[1] * (1.1 - 0.3 * t)), int(PANEL[2] * (1.1 - 0.3 * t)), PANEL[3])
    return img


def plate(w, h):
    """이름 글자 뒤 어두운 판 (반투명 · 둥근 끝)"""
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((0, 0, w - 1, h - 1), radius=3, fill=(8, 10, 16, 150))
    return img


def strip(w, h, kind):
    img = Image.new("RGBA", (64, h), (0, 0, 0, 0))
    for y in range(h):
        if kind == "zone":
            v = 255 if y < 2 else (236 if y < h - 2 else 200)
            a = 226
        else:
            v = 255 if y < 1 else (232 if y < h - 1 else 190)
            a = 255
        for x in range(w):
            img.putpixel((x, y), (v, v, v, a))
    return img


FISH = [
    "....#####....",
    "..##00000#.#.",
    ".#000000000##",
    "#0010000000#.",
    "#000000000##.",
    ".#000000000##",
    "..##00000#.#.",
    "....#####....",
]


def fish_icon(alpha=255):
    """흰 물고기 (어두운 테 · 눈) — 글자 색 (등급) 으로 물들면 몸만 색 · 테는 어두운 그대로"""
    img = Image.new("RGBA", (13, 11), (0, 0, 0, 0))
    for y, row in enumerate(FISH):
        for x, c in enumerate(row):
            if c == "#":
                img.putpixel((x, y + 1), (20, 22, 30, alpha))
            elif c == "0":
                img.putpixel((x, y + 1), (255, 255, 255, alpha) if y < 4 else (226, 226, 226, alpha))
            elif c == "1":
                img.putpixel((x, y + 1), (12, 12, 18, alpha))
    return img


def bite_mark():
    """큰 「!」 (금빛 · 어두운 테) 12 × 22"""
    img = Image.new("RGBA", (12, 22), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((2, 0, 9, 14), radius=3, fill=EDGE)
    d.rounded_rectangle((3, 1, 8, 13), radius=2, fill=(255, 212, 84, 255))
    d.rectangle((4, 2, 5, 11), fill=(255, 244, 196, 255))
    d.ellipse((2, 15, 9, 21), fill=EDGE)
    d.ellipse((3, 16, 8, 20), fill=(255, 212, 84, 255))
    img.putpixel((4, 17), (255, 244, 196, 255))
    return img


def spark():
    img = Image.new("RGBA", (5, 5), (0, 0, 0, 0))
    for x, y in ((2, 0), (2, 1), (0, 2), (1, 2), (2, 2), (3, 2), (4, 2), (2, 3), (2, 4)):
        img.putpixel((x, y), (255, 255, 255, 255 if (x, y) == (2, 2) else 210))
    return img


def main():
    os.makedirs(OUT, exist_ok=True)
    for f in os.listdir(OUT):
        if f.endswith(".png"):
            os.remove(os.path.join(OUT, f))
    nxt = [0xE000]
    providers = []
    glyphs = {}

    def take():
        ch = chr(nxt[0])
        nxt[0] += 1
        return ch

    def single(name, img, y):
        if img.size[1] < 7 - y:
            big = Image.new("RGBA", (img.size[0], 7 - y), (0, 0, 0, 0))
            big.alpha_composite(img, (0, 0))
            img = big
        img.save(os.path.join(OUT, name + ".png"))
        ch = take()
        providers.append({"type": "bitmap", "file": f"{NS}:gui/fish/{name}.png", "height": img.size[1], "ascent": 7 - y, "chars": [ch]})
        glyphs[name] = [ch, advance(img)]

    def strips(kind, h, y):
        pieces = [strip(w, h, kind) for w in STRIPS]
        sheet = Image.new("RGBA", (64 * len(pieces), max(h, 7 - y)), (0, 0, 0, 0))
        for i, g in enumerate(pieces):
            sheet.alpha_composite(g, (i * 64, 0))
        sheet.save(os.path.join(OUT, kind + ".png"))
        chars = "".join(take() for _ in pieces)
        providers.append({"type": "bitmap", "file": f"{NS}:gui/fish/{kind}.png", "height": sheet.size[1], "ascent": 7 - y, "chars": [chars]})
        for w, ch in zip(STRIPS, chars):
            glyphs["%s_%d" % (kind, w)] = [ch, w + 1]

    single("plate", plate(150, 12), -1)
    single("track", frame_box(TRACK_W, TRACK_H, water=True), 11)
    strips("zone", 10, 14)
    cap = Image.new("RGBA", (1, 12), (255, 255, 255, 255))
    single("zone_cap", cap, 13)
    single("fish", fish_icon(), 13)
    single("fish_ghost", fish_icon(110), 13)
    single("spark", spark(), 12)
    single("prog_frame", frame_box(TRACK_W, 7), 29)
    strips("prog", 3, 31)
    single("gbar_frame", frame_box(GBAR_W, GBAR_H), 11)
    strips("gbar", 5, 13)
    single("bite", bite_mark(), 0)

    meta = {"providers": providers, "glyphs": glyphs, "strips": STRIPS, "track": [TRACK_W, TRACK_H], "gbar": [GBAR_W, GBAR_H]}
    with open(os.path.join(OUT, "fish.json"), "w", encoding="utf-8") as f:
        json.dump(meta, f, ensure_ascii=False, separators=(",", ":"))
    # 미리 보기 (작업 폴더 /tmp — 팩에는 넣지 않음)
    prev = Image.new("RGBA", (220, 70), (90, 130, 170, 255))
    prev.alpha_composite(Image.open(os.path.join(OUT, "track.png")), (18, 11))
    z = Image.new("RGBA", (40, 10), (90, 230, 120, 226))
    prev.alpha_composite(z, (18 + 4 + 60, 14))
    fi = fish_icon()
    tint = Image.new("RGBA", fi.size, (79, 163, 255, 255))
    from PIL import ImageChops
    prev.alpha_composite(ImageChops.multiply(fi, tint), (18 + 4 + 72, 13))
    prev.alpha_composite(Image.open(os.path.join(OUT, "prog_frame.png")), (18, 29))
    prev.alpha_composite(Image.new("RGBA", (100, 3), (255, 204, 82, 255)), (18 + 2, 31))
    prev.alpha_composite(bite_mark(), (200, 30))
    prev.resize((660, 210), Image.NEAREST).save("/tmp/fish_hud_preview.png")
    print("fish glyphs", len(glyphs), "providers", len(providers))


if __name__ == "__main__":
    main()
