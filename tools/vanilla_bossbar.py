#!/usr/bin/env python3
"""보스 체력바 그림 (2026-12-22 · 사용자 "보스 체력바가 아티팩트에 있는대로 안나옴" — 클로드 디자인 「보스 몹 PC」 의 체력바 미리보기를 게임으로).

디자인 (보스 몹 PC.html · pc-bosses.js 의 bar): 화면 위 가운데, 이름 (흰 글자) → 굵은 막대 (어두운 테 3 · 회색 바깥 줄 1 · 아래 그림자) 안에
왼쪽 해골 · 가운데 남은 체력 · 오른쪽 남은 줄 수 x → 막대 아래 오른쪽에 모래시계 · 제한 시간. 한 줄 = 최대 체력 ÷ 줄 수, 줄이 바뀌면 색이 바뀌며
아래에 다음 줄 색이 깔림 (채움은 위 밝은 줄 · 아래 어두운 줄 — inset 0 3px rgba(255,255,255,.22) · inset 0 -3px rgba(0,0,0,.22)).

게임: 바닐라 보스 막대의 이름 글자 자리에 그림 글꼴로 그림 (VanillaBossBar — 바닐라 막대 그림은 흰색 막대를 팩에서 투명으로).
첫 막대 이름 글자 줄 위 y0 = 3 (다음 막대마다 +19) · 비트맵 글자의 위 = y0 + 7 − ascent → 줄 위에서 r 아래에 두려면 ascent = 7 − r.
한 보스 = 막대 둘 (이름 · 막대 / 아래 줄: 모래시계 · 시간 — 다음 막대 자리 y0 + 19 기준).

자리 (GUI px · 화면 가운데 x = 0, 줄 위 기준 r):
  이름 글자 (갈무리9 글자판 · 칸 위 r −1 — 글꼴 boss_t2) · 막대 바깥 줄 r 11 ~ 26 (242 × 16) + 아래 그림자 r 27 · 채움 칸 r 14 ~ 23 (236 × 10 — x −118 ~ 117)
  해골 r 15 (10 × 9 — 그림자 포함) · 체력 · ×줄 숫자 (갈무리7 숫자판 · 칸 위 r 13 — 글꼴 boss_n16, 숫자 r 16 ~ 22 · 어두운 테두리 1칸:
  좌우는 같은 글꼴, 위아래는 boss_n15 · boss_n17 — 헬처럼 밝은 줄 색에서도 흰 숫자가 보이게)
  아래 줄 (다음 막대 자리 기준 r′): 모래시계 r′ 10 (7 × 9) · 시간 숫자 (칸 위 r′ 8 — 글꼴 boss_n11, 숫자 r′ 11 ~ 17)

만드는 것 (모드 클라이언트도 같은 그림 — 모드 jar 의 assets 는 모드 클라이언트가 읽고, VanillaPack 이 팩에도 그대로 옮김):
  src/main/resources/assets/rpg/textures/gui/bossbar/*.png (틀 · 조각 · 해골 · 모래시계) · gui/sheet/text.png · num.png (글자판 · 숫자판 사본) ·
  assets/rpg/font/boss.json · boss_t2 · boss_n11 · boss_n15 · boss_n16 · boss_n17 (자리 옮김 글자 U+F801 ~ · U+F811 ~ 포함) ·
  assets/minecraft/textures/gui/sprites/boss_bar/white_background · white_progress (투명 — 바닐라 클라이언트는 VanillaPack 이 팩에 같은 것을)
  src/main/resources/mmorpg/vanilla/gui/bossbar/bossbar.json (서버 — 그림 {이름: [글자, 나아감]} · 조각 너비 · 자리 · 보스마다 줄 수 · 두 색
  (디자인 pc-bosses.js 의 bar 그대로 — 게임에만 있는 보스는 같은 결로))
python3 tools/vanilla_bossbar.py
"""
import json
import os
import shutil

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "src", "main", "resources")
GUI = os.path.join(RES, "mmorpg", "vanilla", "gui")
OUT = os.path.join(GUI, "bossbar")                                   # 서버 자료 (bossbar.json)
TEX = os.path.join(RES, "assets", "rpg", "textures", "gui", "bossbar")
SHEET = os.path.join(RES, "assets", "rpg", "textures", "gui", "sheet")   # 글자판 · 숫자판 사본 (오른쪽 퀘스트 판과 같이 씀)
FONT = os.path.join(RES, "assets", "rpg", "font")
MC_SPRITES = os.path.join(RES, "assets", "minecraft", "textures", "gui", "sprites", "boss_bar")
NS = "rpg"
TEXT_D, NUM_D, ROW_NUM_D = 2, 16, 11

INNER_W, INNER_H = 236, 10
BORDER, OUTLINE = 2, 1
FRAME_W = INNER_W + 2 * (BORDER + OUTLINE)       # 242
FRAME_H = INNER_H + 2 * (BORDER + OUTLINE)       # 16
STRIPS = [128, 64, 32, 16, 8, 4, 2, 1]

# 줄 위 (r) — ascent = 7 − r
TOP = {"frame": 11, "strip": 14, "skull": 15, "hour": 10}

OUTLINE_RGB = (0x4B, 0x4E, 0x55)
BORDER_RGB = (0x17, 0x18, 0x1B)
EMPTY_RGB = (0x22, 0x24, 0x29)
SHADOW = (0, 0, 0, int(0.35 * 255))
TEXT_SHADOW = (0x1D, 0x1D, 0x1D, 255)
GLOSS_A = int(0.22 * 255)

# 보스마다 줄 수 · 두 색 (디자인 pc-bosses.js 의 bar(체력, 줄, 시간, cur, next) — 맨 위 줄이 cur, 줄마다 번갈아)
LOOKS = {
    "rpg:boss_desert_scorpion": (48, "#6fa35a", "#b98a3c"),
    "rpg:boss_rock_scorpion": (72, "#d9622a", "#6e6860"),
    "rpg:boss_ymir": (62, "#6aa7c9", "#3d6f96"),
    "rpg:boss_jormungandr": (56, "#3f9a7a", "#2a6a80"),
    "rpg:boss_nidhogg": (58, "#9a3050", "#5a3a7a"),
    "rpg:boss_skoll_hati": (60, "#7fb0e0", "#d9703a"),
    "rpg:boss_scarecrow_king": (25, "#c9a24a", "#8a5a2a"),
    "rpg:boss_kraken": (53, "#4a7fc9", "#7a4aa8"),
    "rpg:boss_great_worm": (54, "#a8703a", "#d9a84a"),
    "rpg:boss_void_knight": (67, "#8a5ad9", "#4a3a8a"),
    "rpg:boss_surtr": (99, "#ff6a1a", "#8a2a0a"),
    "rpg:boss_hel": (99, "#e8e4f2", "#3a2d55"),
    "rpg:boss_loki": (99, "#ff4fd2", "#3b1737"),
    # 디자인에 없는 보스 (같은 결로): 이나에 (번개 — 금빛 · 폭풍 남빛) · 포르티아 (불 · 전쟁 — 진홍 · 호박)
    "rpg:boss_laeta": (55, "#f2cf4a", "#4a62d0"),
    "rpg:boss_fortia": (70, "#e0463a", "#f0a23c"),
    # 2026-12-29 결투 상대 체력 (duel.DuelPrep — 한 줄 · ×줄 없음 · 숫자 = 상대 레벨 단위): 진홍 · 어두운 피빛
    "rpg:duel": (1, "#e0404a", "#5a161c"),
}
# 수르트 업화 막대 (보스 막대만 보이는 소품 — 피해로 깎는 게이지): 한 줄 · 숫자 대신 비율
GAUGES = {"rpg:prop_surtr_gauge": ("#ffb030", "#8a2a0a")}
DEFAULT = (40, "#b04a5a", "#5a3a7a")


def frame():
    im = Image.new("RGBA", (FRAME_W, FRAME_H + 1), (0, 0, 0, 0))
    px = im.load()
    for y in range(FRAME_H):
        for x in range(FRAME_W):
            edge = min(x, y, FRAME_W - 1 - x, FRAME_H - 1 - y)
            if edge < OUTLINE:
                px[x, y] = (*OUTLINE_RGB, 255)
            elif edge < OUTLINE + BORDER:
                px[x, y] = (*BORDER_RGB, 255)
            else:
                px[x, y] = (*EMPTY_RGB, 255)
    # 아래 그림자 (테 상자를 1 아래로 — 바깥 줄 밑에 한 줄)
    for x in range(OUTLINE, FRAME_W - OUTLINE):
        px[x, FRAME_H] = SHADOW
    return im


def strip(w, kind):
    im = Image.new("RGBA", (128, INNER_H), (0, 0, 0, 0))
    px = im.load()
    for x in range(w):
        if kind == "f":
            for y in range(INNER_H):
                px[x, y] = (255, 255, 255, 255)
        else:  # g: 채움 위 밝은 줄 · 아래 어두운 줄 (색 위에 겹침)
            px[x, 0] = (255, 255, 255, GLOSS_A)
            px[x, INNER_H - 1] = (0, 0, 0, GLOSS_A)
    return im


def pixel_art(rows, dark=None):
    """'X' = 흰색, 'o' = 어두운 구멍 (dark), 그 밖 투명 → 오른쪽 아래 1칸 그림자를 더한 그림"""
    h, w = len(rows), max(len(r) for r in rows)
    im = Image.new("RGBA", (w + 1, h + 1), (0, 0, 0, 0))
    px = im.load()
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c in "Xo":
                px[x + 1, y + 1] = TEXT_SHADOW
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c == "X":
                px[x, y] = (255, 255, 255, 255)
            elif c == "o":
                px[x, y] = (*dark, 255)
    return im


# 디자인의 해골 (9 × 8 — svg path "M1 0h7v1h1v4h-1v1h-1v2…" · 눈 · 코 #17181b)
SKULL = [
    ".XXXXXXX.",
    "XXXXXXXXX",
    "XXooXooXX",
    "XXooXooXX",
    "XXXXXXXXX",
    ".XXXoXXX.",
    "..XXXXX..",
    "..X.X.X..",
]
# 디자인의 모래시계 (6 × 8 — svg path "M0 0h6v1h-1v2h-1v2h1v2h1v1h-6…")
HOUR = [
    "XXXXXX",
    ".XXXX.",
    ".XXXX.",
    "..XX..",
    "..XX..",
    ".XXXX.",
    ".XXXX.",
    "XXXXXX",
]


def advance(img):
    a = img.getchannel("A")
    bb = a.getbbox()
    return 1 if not bb else bb[2] + 1


def moves(extra=None):
    """자리 옮김 글자 (U+F801 ~ U+F809 = −1 ~ −256, U+F811 ~ U+F819 = +1 ~ +256 — VanillaPack.withMoves 와 같음)"""
    adv = {}
    for bit in range(9):
        adv[chr(0xF801 + bit)] = -(1 << bit)
        adv[chr(0xF811 + bit)] = 1 << bit
    if extra:
        adv.update(extra)
    return {"type": "space", "advances": adv}


def write_font(name, providers):
    with open(os.path.join(FONT, name + ".json"), "w", encoding="utf-8") as f:
        json.dump({"providers": providers}, f, ensure_ascii=False, separators=(",", ":"))


def main():
    for d in (OUT, TEX, SHEET, FONT, MC_SPRITES):
        os.makedirs(d, exist_ok=True)
    for d in (OUT, TEX):
        for fn in os.listdir(d):
            if fn.endswith(".png"):
                os.remove(os.path.join(d, fn))
    providers, glyphs = [], {}
    code = [0xE000]

    def one(name, img, top):
        ch = chr(code[0])
        code[0] += 1
        img.save(os.path.join(TEX, name + ".png"))
        assert img.size[0] <= 256 and img.size[1] <= 256, name
        asc = 7 - top
        assert asc <= img.size[1], (name, asc)
        providers.append({"type": "bitmap", "file": f"{NS}:gui/bossbar/{name}.png", "height": img.size[1], "ascent": asc, "chars": [ch]})
        glyphs[name] = [ch, advance(img)]

    one("frame", frame(), TOP["frame"])
    # 조각 (채움 f · 윤기 g — 1 · 2 · 4 … 128): 128 × 10 칸, 두 칸씩 여덟 줄 (256 × 80)
    cells = [(k, w) for k in ("f", "g") for w in STRIPS]
    sheet = Image.new("RGBA", (256, INNER_H * (len(cells) // 2)), (0, 0, 0, 0))
    rows = []
    for i, (k, w) in enumerate(cells):
        im = strip(w, k)
        sheet.paste(im, ((i % 2) * 128, (i // 2) * INNER_H))
        ch = chr(code[0])
        code[0] += 1
        if i % 2 == 0:
            rows.append(ch)
        else:
            rows[-1] += ch
        glyphs[f"{k}_{w}"] = [ch, w + 1]
    sheet.save(os.path.join(TEX, "strips.png"))
    providers.append({"type": "bitmap", "file": f"{NS}:gui/bossbar/strips.png", "height": INNER_H, "ascent": 7 - TOP["strip"], "chars": rows})
    one("skull", pixel_art(SKULL, BORDER_RGB), TOP["skull"])
    one("hour", pixel_art(HOUR), TOP["hour"])
    write_font("boss", [moves()] + providers)

    # 글자 · 숫자 글꼴 (갈무리9 글자판 · 갈무리7 숫자판 사본 — 칸 12, 칸 위 = 줄 위 + d − 3: VanillaPack.lineFont 와 같음)
    shutil.copyfile(os.path.join(GUI, "text.png"), os.path.join(SHEET, "text.png"))
    shutil.copyfile(os.path.join(GUI, "num.png"), os.path.join(SHEET, "num.png"))
    text_rows = json.load(open(os.path.join(GUI, "text_chars.json"), encoding="utf-8"))
    nums = json.load(open(os.path.join(GUI, "num_widths.json"), encoding="utf-8"))
    write_font("boss_t%d" % TEXT_D, [moves({" ": 4}),
                                     {"type": "bitmap", "file": f"{NS}:gui/sheet/text.png", "height": 12, "ascent": 10 - TEXT_D, "chars": text_rows}])
    for d in (NUM_D - 1, NUM_D, NUM_D + 1, ROW_NUM_D):
        write_font("boss_n%d" % d, [moves({" ": nums["space"]}),
                                    {"type": "bitmap", "file": f"{NS}:gui/sheet/num.png", "height": 12, "ascent": 10 - d, "chars": [nums["chars"]]}])

    # 바닐라 흰색 보스 막대 그림 (투명 — 보스 막대는 흰색으로 보내고 그림 글자로 그림)
    blank = Image.new("RGBA", (1, 1), (0, 0, 0, 0))
    for k in ("white_background", "white_progress"):
        blank.save(os.path.join(MC_SPRITES, k + ".png"))

    looks = {k: {"lines": v[0], "a": v[1], "b": v[2]} for k, v in LOOKS.items()}
    for k, v in GAUGES.items():
        looks[k] = {"lines": 1, "a": v[0], "b": v[1], "pct": True}
    meta = {
        "glyphs": glyphs, "strips": STRIPS,
        "layout": {"inner_x": -INNER_W // 2, "inner_w": INNER_W, "frame_x": -FRAME_W // 2, "frame_w": FRAME_W,
                   "text_d": TEXT_D, "num_d": NUM_D, "num_up_d": NUM_D - 1, "num_down_d": NUM_D + 1, "row_num_d": ROW_NUM_D},
        "looks": looks, "default": {"lines": DEFAULT[0], "a": DEFAULT[1], "b": DEFAULT[2]},
    }
    with open(os.path.join(OUT, "bossbar.json"), "w", encoding="utf-8") as f:
        json.dump(meta, f, ensure_ascii=False, separators=(",", ":"))
    print("bossbar glyphs", len(glyphs), "providers", len(providers), "looks", len(looks))


if __name__ == "__main__":
    main()
