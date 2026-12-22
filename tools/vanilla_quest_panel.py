#!/usr/bin/env python3
"""오른쪽 퀘스트 판 (2026-12-22 · 사용자 "오른쪽 퀘스트 표시 좀 더 세련되게 하고 싶음 ui로" — QuestTracker · VanillaQuestPanel).

바닐라 화면 오른쪽에 붙는 것은 점수판 (sidebar) 뿐 → 점수판 제목 글자에 그림 글꼴로 판 전체를 그림 (제목 · 줄 글자는 나아감 0 이라 바닐라 회색 바탕은
오른쪽 끝 4칸 띠만 남음 — 판의 오른쪽 테 (불투명) 가 덮음). 빈 줄 몇 개로 판의 세로 자리만 잡음.
제목 글자 줄 위 y_t · 글자의 시작 x = 화면 오른쪽 − 3 (x0) · 비트맵 글자의 위 = y_t + 7 − ascent → 줄 위에서 r 아래에 두려면 ascent = 7 − r.
점수판 글자는 그림자 없이 그려짐 (drawString … false) → 판은 어두워서 글자 그림자 없이.

판 (GUI px — x0 기준, 판 위 P = −1): 너비 PW, 머리 줄 18 (보석 · 「메인 퀘스트」 · 오른쪽 장 · 금 선) → 줄 칸 s (위 17 + 12s, 높이 12) → 아래 6.
줄 칸마다 바탕 조각 · 왼쪽 띠 (흰색 — 메인 금빛 · 그 밖 초록으로 물들임) · 그림 (체크 상자 · 체크 · 말풍선 · 화살표 여덟 · 진행 막대) ·
글자 (갈무리9 — 글꼴 quest_t<s>) · 숫자 (갈무리7 — quest_n<s>).

만드는 것: assets/rpg/textures/gui/questpanel/*.png · assets/rpg/textures/gui/sheet/text.png · num.png (글자판 사본 — 보스 체력바와 같이 씀) ·
assets/rpg/font/quest.json · quest_h · quest_t0..9 · quest_n0..9 · 서버 자료 mmorpg/vanilla/gui/questpanel/quest.json (그림 {이름: [글자, 나아감]} · 자리)
python3 tools/vanilla_quest_panel.py
"""
import json
import os
import shutil

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "src", "main", "resources")
GUI = os.path.join(RES, "mmorpg", "vanilla", "gui")
OUT = os.path.join(GUI, "questpanel")
TEX = os.path.join(RES, "assets", "rpg", "textures", "gui", "questpanel")
SHEET = os.path.join(RES, "assets", "rpg", "textures", "gui", "sheet")
FONT = os.path.join(RES, "assets", "rpg", "font")
NS = "rpg"

PW = 150            # 판 너비 (x0 − 148 ~ x0 + 1 — 오른쪽 4칸은 바닐라 띠를 덮는 불투명 테)
P = -1              # 판 위 (제목 글자 줄 위 기준)
HEAD = 18
PITCH = 12
BOTTOM = 6
SLOTS = 10          # 줄 칸 0 ~ 9 (아래 끝은 0 ~ 10)
PAD = 7             # 왼쪽 띠 (2) + 여백
RIGHT = 6           # 오른쪽 테 (4) + 여백
BAR_W = PW - PAD - RIGHT - 11 - 30   # 진행 막대 (오른쪽에 n/m 숫자)

BG = (10, 13, 22, 205)
EDGE = (6, 8, 14, 255)          # 오른쪽 테 (불투명 — 바닐라 점수판 바탕 띠를 덮음)
EDGE_IN = (52, 58, 76, 255)
TOP_LINE = (255, 255, 255, 30)
BOTTOM_LINE = (0, 0, 0, 130)
GOLD = (240, 192, 96)
SH = (12, 14, 20, 200)


def slot_top(s):
    return P + HEAD + PITCH * s


def bg(h, top=False, bottom=False):
    im = Image.new("RGBA", (PW, h), BG)
    px = im.load()
    for y in range(h):
        for x in range(PW - 4, PW):
            px[x, y] = EDGE
        px[PW - 4, y] = EDGE_IN
    if top:
        for x in range(PW - 4):
            px[x, 0] = (TOP_LINE[0], TOP_LINE[1], TOP_LINE[2], 235)
        # 금 선 (왼쪽에서 오른쪽으로 옅어짐) — 머리 줄 아래
        n = PW - PAD - RIGHT + 1
        for i in range(n):
            a = int(175 * (1 - i / n) ** 1.3)
            if a > 0:
                r, g, b = GOLD
                base = px[PAD - 1 + i, 14]
                al = a / 255
                px[PAD - 1 + i, 14] = (int(r * al + base[0] * (1 - al)), int(g * al + base[1] * (1 - al)), int(b * al + base[2] * (1 - al)), 225)
    if bottom:
        for x in range(PW - 4):
            px[x, h - 1] = (BOTTOM_LINE[0], BOTTOM_LINE[1], BOTTOM_LINE[2], 235)
    return im


def accent(h):
    return Image.new("RGBA", (2, h), (255, 255, 255, 255))


def art(rows, shadow=True):
    h, w = len(rows), max(len(r) for r in rows)
    im = Image.new("RGBA", (w + 1, h + 1), (0, 0, 0, 0))
    px = im.load()
    if shadow:
        for y, row in enumerate(rows):
            for x, c in enumerate(row):
                if c == "X":
                    px[x + 1, y + 1] = SH
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c == "X":
                px[x, y] = (255, 255, 255, 255)
    return im


GEM = ["...X...", "..XXX..", ".XXXXX.", "XXXXXXX", ".XXXXX.", "..XXX..", "...X..."]
BOX = ["XXXXXXX", "X.....X", "X.....X", "X.....X", "X.....X", "X.....X", "XXXXXXX"]
CHECK = [".......X", "......XX", "X....XX.", "XX..XX..", ".XXXX...", "..XX...."]
TALK = [".XXXXXXX.", "XXXXXXXXX", "XX.X.X.XX", "XXXXXXXXX", ".XXXXXXX.", "...XX....", "..X......"]
UP = ["....X....", "...XXX...", "..XXXXX..", ".XXXXXXX.", "XXXXXXXXX", "...XXX...", "...XXX...", "...XXX...", "...XXX..."]
UPRIGHT = ["....XXXXX", ".....XXXX", "....XXXXX", "...XXX.XX", "..XXX...X", ".XXX.....", "XXX......", "XX.......", "X........"]
PIN = ["..XXX..", ".XXXXX.", "XXX.XXX", "XXXXXXX", ".XXXXX.", "..XXX..", "...X..."]


def rot(rows, turns):
    """시계 방향 90° × turns"""
    out = rows
    for _ in range(turns):
        h, w = len(out), len(out[0])
        out = ["".join(out[h - 1 - y][x] for y in range(h)) for x in range(w)]
    return out


def cell(icon, dy, w=12, h=PITCH):
    im = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    im.alpha_composite(icon, (0, dy))
    return im


def advance(img):
    bb = img.getchannel("A").getbbox()
    return 1 if not bb else bb[2] + 1


def moves(extra=None):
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
    for d in (OUT, TEX, SHEET, FONT):
        os.makedirs(d, exist_ok=True)
    for fn in os.listdir(TEX):
        if fn.endswith(".png"):
            os.remove(os.path.join(TEX, fn))
    providers, glyphs = [], {}
    code = [0xE000]

    def chars(n):
        s = "".join(chr(code[0] + i) for i in range(n))
        code[0] += n
        return s

    def sheet_provider(fname, items, cw, ch, top, cols=None):
        """items = [(이름, 그림)] → 칸 cw × ch 그림판 (cols 칸씩) + 제공자 (칸 위 = 줄 위 top) · 그림 표 (나아감은 그림의 불투명 끝 + 1)"""
        cols = cols or len(items)
        rows_n = (len(items) + cols - 1) // cols
        path = os.path.join(TEX, fname + ".png")
        if not os.path.exists(path):
            sheet = Image.new("RGBA", (cw * cols, ch * rows_n), (0, 0, 0, 0))
            for i, (_, im) in enumerate(items):
                sheet.paste(im, ((i % cols) * cw, (i // cols) * ch))
            assert sheet.size[0] <= 256 and sheet.size[1] <= 256, fname
            sheet.save(path)
        cs = chars(len(items) + (cols * rows_n - len(items)))
        lines = [cs[r * cols:(r + 1) * cols] for r in range(rows_n)]
        # 남는 칸은 빈 글자 (U+0000)
        flat = cs
        for i, (name, im) in enumerate(items):
            glyphs[name] = [flat[i], advance(im)]
        if cols * rows_n > len(items):
            last = list(lines[-1])
            for k in range(len(items) - (rows_n - 1) * cols, cols):
                last[k] = "\u0000"
            lines[-1] = "".join(last)
        asc = 7 - top
        assert asc <= ch, (fname, asc)
        providers.append({"type": "bitmap", "file": f"{NS}:gui/questpanel/{fname}.png", "height": ch, "ascent": asc, "chars": lines})

    # 머리 줄 (판 위 P): 바탕 · 왼쪽 띠 · 보석
    sheet_provider("head_bg", [("head_bg", bg(HEAD, top=True))], PW, HEAD, P)
    sheet_provider("head_accent", [("head_accent", accent(HEAD))], 2, HEAD, P)
    sheet_provider("gem", [("gem", art(GEM))], 8, 8, P + 4)
    # 줄 칸 · 아래 끝 (칸마다 같은 그림판 · 다른 ascent)
    mid = bg(PITCH)
    bot = bg(BOTTOM, bottom=True)
    icons = [("box", cell(art(BOX), 1)), ("check", cell(art(CHECK), 2)), ("talk", cell(art(TALK), 1)), ("pin", cell(art(PIN), 1))]
    for k in range(8):
        base = UP if k % 2 == 0 else UPRIGHT
        icons.append(("arrow%d" % k, cell(art(rot(base, k // 2)), 0)))
    bar_items = [("bar_bg", cell(Image.new("RGBA", (BAR_W, 5), (0, 0, 0, 170)), 3, 128))]
    for w in (64, 32, 16, 8, 4, 2, 1):
        bar_items.append(("fill_%d" % w, cell(Image.new("RGBA", (w, 5), (255, 255, 255, 255)), 3, 128)))
        bar_items.append(("shine_%d" % w, cell(Image.new("RGBA", (w, 1), (255, 255, 255, 90)), 3, 128)))
    for s in range(SLOTS + 1):
        top = slot_top(s)
        if s < SLOTS:
            sheet_provider("mid", [("mid%d" % s, mid)], PW, PITCH, top)
            sheet_provider("accent_mid", [("accent_mid%d" % s, accent(PITCH))], 2, PITCH, top)
            sheet_provider("icons", [(n + "_%d" % s, im) for n, im in icons], 12, PITCH, top, cols=6)
            sheet_provider("bars", [(n + "_%d" % s, im) for n, im in bar_items], 128, PITCH, top, cols=2)
        sheet_provider("bot", [("bot%d" % s, bot)], PW, BOTTOM, top)
        sheet_provider("accent_bot", [("accent_bot%d" % s, accent(BOTTOM))], 2, BOTTOM, top)
    write_font("quest", [moves()] + providers)

    # 글자판 사본 (보스 체력바와 같이 씀) · 글자 · 숫자 글꼴 (칸 위 = 줄 위 + d − 3)
    shutil.copyfile(os.path.join(GUI, "text.png"), os.path.join(SHEET, "text.png"))
    shutil.copyfile(os.path.join(GUI, "num.png"), os.path.join(SHEET, "num.png"))
    text_rows = json.load(open(os.path.join(GUI, "text_chars.json"), encoding="utf-8"))
    nums = json.load(open(os.path.join(GUI, "num_widths.json"), encoding="utf-8"))

    def text_font(name, d):
        write_font(name, [moves({" ": 4}), {"type": "bitmap", "file": f"{NS}:gui/sheet/text.png", "height": 12, "ascent": 10 - d, "chars": text_rows}])

    def num_font(name, d):
        write_font(name, [moves({" ": nums["space"]}), {"type": "bitmap", "file": f"{NS}:gui/sheet/num.png", "height": 12, "ascent": 10 - d, "chars": [nums["chars"]]}])

    head_d = (P + 1) + 3
    text_font("quest_h", head_d)
    for s in range(SLOTS):
        text_font("quest_t%d" % s, slot_top(s) - 1 + 3)
        num_font("quest_n%d" % s, slot_top(s) - 2 + 3)

    meta = {
        "glyphs": glyphs,
        "layout": {"pw": PW, "pad": PAD, "right": RIGHT, "head": HEAD, "pitch": PITCH, "bottom": BOTTOM, "slots": SLOTS, "bar_w": BAR_W,
                   "strips": [64, 32, 16, 8, 4, 2, 1]},
    }
    with open(os.path.join(OUT, "quest.json"), "w", encoding="utf-8") as f:
        json.dump(meta, f, ensure_ascii=False, separators=(",", ":"))
    print("quest panel glyphs", len(glyphs), "providers", len(providers), "chars", code[0] - 0xE000)


if __name__ == "__main__":
    main()
