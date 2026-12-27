#!/usr/bin/env python3
"""2026-12-24 튜토리얼 연출 무대 (quest.Theater — 사용자 "사람들이 말로 하면 다 스킵을 때려서 … 애니메이션 같은 연출로 보여줘야 함") 의 그림:

- screen_<쪽>   무대의 큰 화면 (메뉴 창 그림 그대로 — mmorpg/vanilla/gui/menu_<쪽>.png 216 × 236)
- cursor        마우스 화살표 (끝 = 왼쪽 위 (1, 1))
- ring          누른 곳에 퍼지는 고리
- hover         칸 위에 올린 흰 빛 (반투명)
- glow          낀 칸의 금빛 테 (18 × 18)
- key_shift · key_f · key_1 · key_2 · key_q · mouse_r · mouse_l   누르는 키 그림 (흰 키 · 검은 글자 — 2배 크기로 그려 또렷이)
- hotbar · slot_sel · shade   공중의 핫바 (9칸) · 고른 칸 테 · 재사용 대기 덮개
- circle_rune · circle_boss   바닥 마법진 (룬술사 · 보스 제단)
- screen_board · screen_tree   게임 화면 사진 (tools/theater_shots — CI 사진을 GUI 1배로), screen_travel (섬 안 이동 창 바탕),
  screen_map (세계 지도 — 2배 그림: 열린 섬 다섯은 색 · 나머지는 실루엣)
- water_sea     낚시 무대의 물 (움직이는 판 96 × 128 × 8 장면 · .mcmeta — 바닥에 눕혀 6 × 8 칸)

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

SCREENS = ["home", "equip", "relic", "stats", "gacha", "storage", "skills", "cosmetic", "dex", "path"]
FISH = os.path.join(GUI, "fish")  # 2026-12-27 낚시 게이지 · 채집 막대 그림 (tools/fish_hud.py)
SHOTS = os.path.join(ROOT, "tools", "theater_shots")  # 게임 화면에서 잘라 GUI 1배로 줄인 창 (board · tree — CI 사진, 2026-12-24)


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


def mouse(right=True):
    # 마우스 (누르는 단추가 금빛 — 오른쪽 · 왼쪽) 12 × 18 → 2배
    im = Image.new("RGBA", (12, 18), CLEAR)
    d = ImageDraw.Draw(im)
    d.rounded_rectangle((0, 0, 11, 17), radius=4, fill=INK)
    d.rounded_rectangle((1, 1, 10, 16), radius=3, fill=KEY)
    if right:
        d.rectangle((6, 1, 9, 7), fill=GOLD)
    else:
        d.rectangle((2, 1, 5, 7), fill=GOLD)
    d.line((5, 1, 5, 7), fill=INK)
    d.line((1, 8, 10, 8), fill=INK)
    return im.resize((24, 36), Image.NEAREST)


def mouse_r():
    return mouse(True)


def hotbar():
    """핫바 띠 (9칸 — 새 창 모양: 검은 테 · 어두운 칸)"""
    im = Image.new("RGBA", (182, 22), CLEAR)
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, 181, 21), fill=(11, 13, 18, 255))
    d.rectangle((1, 1, 180, 20), fill=(23, 27, 38, 255))
    for i in range(9):
        x = 2 + i * 20
        d.rectangle((x, 2, x + 17, 19), fill=(35, 40, 56, 255))
        d.line((x, 2, x + 17, 2), fill=(20, 24, 36, 255))
        d.line((x, 2, x, 19), fill=(20, 24, 36, 255))
        d.line((x + 1, 19, x + 17, 19), fill=(52, 59, 82, 255))
        d.line((x + 17, 3, x + 17, 19), fill=(52, 59, 82, 255))
    return im


def slot_sel():
    """고른 핫바 칸 테 (흰 테 2 — 바닐라처럼)"""
    im = Image.new("RGBA", (24, 24), CLEAR)
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, 23, 23), outline=(11, 13, 18, 255), width=1)
    d.rectangle((1, 1, 22, 22), outline=(245, 245, 250, 255), width=2)
    return im


def circle(col, glow):
    """바닥 마법진 (64 × 64 — 두 겹 고리 · 룬 점 · 가운데 별)"""
    import math
    im = Image.new("RGBA", (64, 64), CLEAR)
    d = ImageDraw.Draw(im)
    d.ellipse((2, 2, 61, 61), outline=col + (255,), width=2)
    d.ellipse((9, 9, 54, 54), outline=glow + (220,), width=1)
    for k in range(12):
        a = math.pi * 2 * k / 12
        x, y = 32 + 26 * math.cos(a), 32 + 26 * math.sin(a)
        d.rectangle((x - 1, y - 1, x + 1, y + 1), fill=glow + (255,))
    pts = [(32 + 20 * math.cos(math.pi / 2 + math.pi * 2 * k * 2 / 5), 32 - 20 * math.sin(math.pi / 2 + math.pi * 2 * k * 2 / 5)) for k in range(6)]
    d.line(pts, fill=col + (230,), width=1)
    return im


def shot(name, fix=None):
    im = Image.open(os.path.join(SHOTS, name + ".png")).convert("RGBA")
    if fix:
        fix(im)
    return im


def tree_fix(im):
    """나무 쪽 사진: 가운데 마우스가 올라간 칸 (흰 빛) 을 바탕 그림으로 되돌림 (줄 5 · 칸 4 — 칸 왼쪽 위 = (28 + 18 칸, 32 + 18 줄))"""
    base = Image.open(os.path.join(GUI, "menu_tree.png")).convert("RGBA")
    x, y = 20 + 8 + 18 * 4, 14 + 18 + 18 * 5
    im.paste(base.crop((x - 1, y - 1, x + 17, y + 17)), (x - 1, y - 1))


def map_screen():
    """세계 지도 (2배 — tools/vanilla_map.py 의 바탕 · 섬 그림: 열린 섬 다섯은 색, 나머지는 검은 실루엣)"""
    import importlib.util
    spec = importlib.util.spec_from_file_location("vm", os.path.join(ROOT, "tools", "vanilla_map.py"))
    vm = importlib.util.module_from_spec(spec)
    saved = sys.argv
    sys.argv = [saved[0], FONT_DIR]
    try:
        spec.loader.exec_module(vm)
    finally:
        sys.argv = saved
    bg = vm.background().resize((vm.MW * vm.S, vm.BG_H * vm.S), Image.NEAREST)
    opened = {"midgard", "harvest", "tides", "sands", "thunder"}
    for isl in vm.LAYOUT:
        col, dark, tx0, ty0, land = vm.island_art(isl)
        bg.alpha_composite(col if isl in opened else dark, (tx0, ty0))
    f = ImageFont.truetype(os.path.join(FONT_DIR, "Galmuri11-Bold.ttf"), 24)
    ImageDraw.Draw(bg).text((16, 30), "세계 지도", font=f, fill=(245, 217, 142, 255))
    return bg


def travel_screen():
    """섬 안 이동 창 (한마당 — tools/vanilla_travel.py 바탕)"""
    return Image.open(os.path.join(GUI, "travel", "travel_midgard.png")).convert("RGBA")


def fish_pieces(out):
    """2026-12-27 낚시 · 채집 튜토리얼 (TheaterScenesGuide): 게이지 판 · 초록 칸 · 물고기 · 입질 「!」 · 채움 틀 · 채움 (0 ~ 10 — 왼쪽부터, 판과 같은 너비) · 채집 막대"""
    def load(n):
        return Image.open(os.path.join(FISH, n + ".png")).convert("RGBA")

    out["fish_track"] = save("fish_track", load("track"))
    out["fish_fish"] = save("fish_fish", load("fish"))
    out["fish_bite"] = save("fish_bite", load("bite"))
    out["fish_prog"] = save("fish_prog", load("prog_frame"))
    out["gbar_frame"] = save("gbar_frame", load("gbar_frame"))
    # 초록 칸 (게이지 안 — 높이 10, 너비 44: 밝은 테 · 가운데 빛)
    z = Image.new("RGBA", (44, 10), CLEAR)
    d = ImageDraw.Draw(z)
    d.rectangle((0, 0, 43, 9), fill=(70, 200, 110, 210))
    d.rectangle((0, 0, 43, 0), fill=(170, 255, 190, 255))
    d.rectangle((0, 9, 43, 9), fill=(40, 140, 70, 255))
    d.rectangle((0, 0, 0, 9), fill=(170, 255, 190, 255))
    d.rectangle((43, 0, 43, 9), fill=(170, 255, 190, 255))
    out["fish_zone"] = save("fish_zone", z)
    for k in range(11):
        f = Image.new("RGBA", (184, 7), CLEAR)
        w = round(178 * k / 10)
        if w > 0:
            ImageDraw.Draw(f).rectangle((3, 2, 3 + w - 1, 4), fill=(110, 230, 120, 255))
        out["fish_fill_%d" % k] = save("fish_fill_%d" % k, f)
        g = Image.new("RGBA", (124, 9), CLEAR)
        w = round(118 * k / 10)
        if w > 0:
            ImageDraw.Draw(g).rectangle((3, 2, 3 + w - 1, 6), fill=(150, 230, 110, 255))
        out["gbar_fill_%d" % k] = save("gbar_fill_%d" % k, g)


def save_anim(name, frames, frametime, interpolate=True):
    """움직이는 판 (장면을 세로로 쌓은 그림 + .mcmeta) — 모델 크기는 한 장면 크기로"""
    w, h = frames[0].size
    strip = Image.new("RGBA", (w, h * len(frames)), CLEAR)
    for i, f in enumerate(frames):
        strip.paste(f, (0, i * h))
    save(name, strip)
    with open(os.path.join(TEX, name + ".png.mcmeta"), "w", encoding="utf-8") as f:
        # 장면이 정사각형이 아니면 width · height 를 꼭 적음 (없으면 장면 = 그림 너비의 정사각형으로 보고 못 읽어 보라 · 검정 칸 — CI 52122485869 영상)
        json.dump({"animation": {"frametime": frametime, "interpolate": interpolate, "width": w, "height": h}}, f)
        f.write("\n")
    # save() 는 모델을 쌓은 그림 크기로 씀 — 한 장면 크기로 다시
    hw, hh = w / 32, h / 32
    mp = os.path.join(MODELS, name + ".json")
    with open(mp, encoding="utf-8") as f:
        model = json.load(f)
    model["elements"][0]["from"] = [round(8 - hw, 4), round(8 - hh, 4), 7.97]
    model["elements"][0]["to"] = [round(8 + hw, 4), round(8 + hh, 4), 8.03]
    with open(mp, "w", encoding="utf-8") as f:
        json.dump(model, f, ensure_ascii=False, indent=2)
        f.write("\n")
    return (w, h)


def water_sea(n=8, w=96, h=128):
    """2026-12-27 낚시 무대의 물 (바닥에 눕힌 판 — 6 × 8 칸): 깊은 물빛 · 흔들리는 물결 줄 · 반짝임 · 가장자리 물거품.
    블록 표시는 물을 그리지 않고, 색유리는 칸마다 테두리가 보여 바닥 타일처럼 보였음. 장면 8 장이 한 바퀴 (물결 위상 2π)."""
    import math
    import random
    rnd = random.Random(2712)
    sparks = [(rnd.randrange(5, w - 5), rnd.randrange(5, h - 5), rnd.randrange(n)) for _ in range(40)]
    deep, mid, light, hi = (20, 60, 118), (32, 86, 152), (70, 136, 202), (150, 204, 240)
    foam, foam_lo = (226, 242, 252), (112, 172, 218)
    bayer = [[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]]

    def hsh(x, y, k):
        v = (x * 73856093) ^ (y * 19349663) ^ (k * 83492791)
        return ((v ^ (v >> 13)) * 1274126177 & 0xFFFFFFFF) / 0xFFFFFFFF

    frames = []
    for fi in range(n):
        ph = 2 * math.pi * fi / n
        im = Image.new("RGBA", (w, h))
        px = im.load()
        for y in range(h):
            for x in range(w):
                edge = min(x, y, w - 1 - x, h - 1 - y)
                # 얕은 곳 (가장자리 7칸) 에서 깊은 곳으로 — 점점 (도트 섞기)
                t = min(1.0, edge / 7.0)
                c = deep if t * 16 > bayer[y % 4][x % 4] + 0.5 else mid
                # 물결 줄: 가로로 흐르며 구불구불 (두 갈래 — 하나는 반대로)
                a = math.sin(0.52 * y + 1.5 * math.sin(0.13 * x + ph) + ph)
                b = math.sin(0.31 * y - 1.1 * math.sin(0.09 * x - ph + 0.7) - ph + 2.1)
                if a > 0.93:
                    c = hi if hsh(x, y, 3) > 0.6 else light
                elif b > 0.95:
                    c = light if hsh(x, y, 5) > 0.35 else c
                if edge <= 1 and hsh(x, y, fi // 2) > 0.3:
                    c = foam
                elif edge == 2 and hsh(x, y, fi // 2 + 9) > 0.55:
                    c = foam_lo
                px[x, y] = c + (255,)
        for sx, sy, k in sparks:
            d = (fi - k) % n
            if d == 0:
                for dx, dy in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
                    px[sx + dx, sy + dy] = (255, 255, 255, 255) if (dx, dy) == (0, 0) else hi + (255,)
            elif d == 1:
                px[sx, sy] = hi + (255,)
        frames.append(im)
    return frames


def main():
    out = {}
    for s in SCREENS:
        src = os.path.join(GUI, "menu_" + s + ".png")
        out["screen_" + s] = save("screen_" + s, Image.open(src).convert("RGBA"))
    out["screen_board"] = save("screen_board", shot("board"))
    out["screen_tree"] = save("screen_tree", shot("tree", tree_fix))
    out["screen_travel"] = save("screen_travel", travel_screen())
    out["screen_map"] = save("screen_map", map_screen())
    out["hotbar"] = save("hotbar", hotbar())
    out["shade"] = save("shade", Image.new("RGBA", (16, 16), (0, 0, 0, 150)))
    out["slot_sel"] = save("slot_sel", slot_sel())
    out["circle_rune"] = save("circle_rune", circle((176, 120, 255), (127, 230, 255)))
    out["circle_boss"] = save("circle_boss", circle((224, 70, 60), (255, 190, 90)))
    out["key_1"] = save("key_1", key("1", 18))
    out["key_2"] = save("key_2", key("2", 18))
    out["key_q"] = save("key_q", key("Q", 18))
    out["mouse_l"] = save("mouse_l", mouse(False))
    out["cursor"] = save("cursor", cursor())
    out["ring"] = save("ring", ring())
    out["hover"] = save("hover", hover())
    out["glow"] = save("glow", glow())
    out["key_shift"] = save("key_shift", key("Shift", 42))
    out["key_f"] = save("key_f", key("F", 18))
    out["mouse_r"] = save("mouse_r", mouse_r())
    out["key_f5"] = save("key_f5", key("F5", 24))
    fish_pieces(out)
    out["water_sea"] = save_anim("water_sea", water_sea(), 3)
    for k, v in out.items():
        print(k, v)


if __name__ == "__main__":
    main()
