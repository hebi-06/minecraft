#!/usr/bin/env python3
"""2026-12-24 튜토리얼 연출 무대 (quest.Theater — 사용자 "사람들이 말로 하면 다 스킵을 때려서 … 애니메이션 같은 연출로 보여줘야 함") 의 그림:

- screen_<쪽>   무대의 큰 화면 (메뉴 창 그림 그대로 — mmorpg/vanilla/gui/menu_<쪽>.png 216 × 236)
- cursor        마우스 화살표 (끝 = 왼쪽 위 (1, 1))
- ring          누른 곳에 퍼지는 고리
- hover         칸 위에 올린 흰 빛 (반투명)
- glow          낀 칸의 금빛 테 (18 × 18)
- key_shift · key_f · mouse_r   누르는 키 그림 (흰 키 · 검은 글자 — 2배 크기로 그려 또렷이)

모델: 모두 판 하나 (앞 · 뒤 같은 그림 — 어느 쪽을 보아도 바로 보임, 그늘 없음). 그림 1칸 = 모델 1/16 (= 크기 1 에서 1/256 칸) 이라
같은 크기 값이면 화면 위에 놓은 화살표 · 테가 화면 그림과 같은 칸 크기 (Theater.PX).

python3 tools/theater_assets.py [/tmp/galmuri/package/dist]
"""
import json
import os
import sys

from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg")
GUI = os.path.join(ROOT, "src", "main", "resources", "mmorpg", "vanilla", "gui")
TEX = os.path.join(ASSETS, "textures", "item", "theater")
MODELS = os.path.join(ASSETS, "models", "item", "theater")
ITEMS = os.path.join(ASSETS, "items", "theater")
FONT_DIR = sys.argv[1] if len(sys.argv) > 1 else "/tmp/galmuri/package/dist"

INK = (11, 13, 18, 255)
WHITE = (240, 242, 248, 255)
KEY = (226, 230, 240, 255)
KEY_LO = (150, 156, 176, 255)
GOLD = (217, 178, 90, 255)
GOLD_HI = (245, 217, 142, 255)
CLEAR = (0, 0, 0, 0)

SCREENS = ["home", "equip", "relic"]


def save(name, im):
    os.makedirs(TEX, exist_ok=True)
    im.save(os.path.join(TEX, name + ".png"))
    w, h = im.size
    hw, hh = w / 32, h / 32
    face = {"uv": [0, 0, 16, 16], "texture": "#t"}
    model = {
        "textures": {"t": "rpg:item/theater/" + name, "particle": "rpg:item/theater/" + name},
        "gui_light": "front",
        "elements": [{
            "from": [round(8 - hw, 4), round(8 - hh, 4), 7.97],
            "to": [round(8 + hw, 4), round(8 + hh, 4), 8.03],
            "shade": False,
            "faces": {"north": dict(face), "south": dict(face)},
        }],
    }
    os.makedirs(MODELS, exist_ok=True)
    with open(os.path.join(MODELS, name + ".json"), "w", encoding="utf-8") as f:
        json.dump(model, f, ensure_ascii=False, indent=2)
        f.write("\n")
    os.makedirs(ITEMS, exist_ok=True)
    with open(os.path.join(ITEMS, name + ".json"), "w", encoding="utf-8") as f:
        json.dump({"model": {"type": "minecraft:model", "model": "rpg:item/theater/" + name}}, f, ensure_ascii=False, indent=2)
        f.write("\n")
    return (w, h)


def cursor():
    # 바닐라 같은 화살표 (12 × 16 안 · 끝 (1, 1)) — 검은 테 · 흰 속
    rows = [
        "X...........",
        "XX..........",
        "XWX.........",
        "XWWX........",
        "XWWWX.......",
        "XWWWWX......",
        "XWWWWWX.....",
        "XWWWWWWX....",
        "XWWWWWWWX...",
        "XWWWWWWWWX..",
        "XWWWWWXXXXX.",
        "XWWXWWX.....",
        "XWX.XWWX....",
        "XX..XWWX....",
        "X....XWWX...",
        ".....XXXX...",
    ]
    im = Image.new("RGBA", (16, 16), CLEAR)
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch == "X":
                im.putpixel((x + 1, y), INK)
            elif ch == "W":
                im.putpixel((x + 1, y), WHITE)
    return im


def ring():
    im = Image.new("RGBA", (32, 32), CLEAR)
    d = ImageDraw.Draw(im)
    d.ellipse((2, 2, 29, 29), outline=GOLD_HI, width=3)
    d.ellipse((5, 5, 26, 26), outline=(255, 255, 255, 150), width=1)
    return im


def hover():
    return Image.new("RGBA", (16, 16), (255, 255, 255, 110))


def glow():
    im = Image.new("RGBA", (20, 20), CLEAR)
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, 19, 19), outline=GOLD_HI, width=1)
    d.rectangle((1, 1, 18, 18), outline=GOLD, width=1)
    return im


def key(label, w):
    f = ImageFont.truetype(os.path.join(FONT_DIR, "Galmuri11-Bold.ttf"), 12)
    h = 18
    im = Image.new("RGBA", (w, h), CLEAR)
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, w - 1, h - 1), fill=INK)
    d.rectangle((1, 1, w - 2, h - 3), fill=KEY)
    d.rectangle((1, h - 2, w - 2, h - 2), fill=KEY_LO)
    tw = d.textlength(label, font=f)
    d.text(((w - tw) / 2, 1), label, font=f, fill=INK)
    return im.resize((w * 2, h * 2), Image.NEAREST)


def mouse_r():
    # 마우스 (오른쪽 단추가 금빛) 12 × 18 → 2배
    im = Image.new("RGBA", (12, 18), CLEAR)
    d = ImageDraw.Draw(im)
    d.rounded_rectangle((0, 0, 11, 17), radius=4, fill=INK)
    d.rounded_rectangle((1, 1, 10, 16), radius=3, fill=KEY)
    d.rectangle((6, 1, 9, 7), fill=GOLD)
    d.line((5, 1, 5, 7), fill=INK)
    d.line((1, 8, 10, 8), fill=INK)
    return im.resize((24, 36), Image.NEAREST)


def main():
    out = {}
    for s in SCREENS:
        src = os.path.join(GUI, "menu_" + s + ".png")
        out["screen_" + s] = save("screen_" + s, Image.open(src).convert("RGBA"))
    out["cursor"] = save("cursor", cursor())
    out["ring"] = save("ring", ring())
    out["hover"] = save("hover", hover())
    out["glow"] = save("glow", glow())
    out["key_shift"] = save("key_shift", key("Shift", 42))
    out["key_f"] = save("key_f", key("F", 18))
    out["mouse_r"] = save("mouse_r", mouse_r())
    for k, v in out.items():
        print(k, v)


if __name__ == "__main__":
    main()
