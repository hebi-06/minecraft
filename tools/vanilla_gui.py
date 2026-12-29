"""모드 없는 클라이언트의 창 그림 (1번 4b): 상자 메뉴 제목 글자로 그리는 바탕 · 글자.

바닐라 상자 메뉴는 제목 (글자) 을 칸 아이템보다 먼저 그림 → 리소스 팩 글꼴의 큰 그림 글자 하나를 제목 자리에 두면 창 전체의 바탕이 되고,
뒤로 가는 빈 글자 (space) 로 자리를 옮겨 그 위에 글자를 씀. 세로 자리는 글꼴마다 다른 ascent (줄 글꼴 rpg:gl<d>) 로.

메뉴 (Shift + F — VanillaMenu) 2판 (사용자 2026-11-08: "너무 똑같은데 조금은 다르게", "색이나 배열이나 그런거 다르게 해서 그리고
바닐라 아이템으로 꾸미는가 너무 밤티남"): 6줄 상자 메뉴 (9 × 6) 하나에 쪽을 바꿔 그림. 모드 창 (rpgui — 남색 판 · 금테 · 주황 보석) 과 같은 계열,
위 탭 (홈 · 스탯 · 장비 · 스킬) + 닫기, 아래 진짜 가방 (어두운 칸). 쪽마다 바탕 그림 하나 (176 × 236 — 창 176 × 222 + 위 14: 금 장식).
바닐라 상자 그림 (창 0 ~ 175 × 0 ~ 220) 위는 모두 불투명하게. 그림 조각 (아이콘) 은 모두 직접 그림 (tools/vanilla_gui_art.py).

만드는 것 (src/main/resources/mmorpg/vanilla/gui — 모드 클라이언트가 읽는 assets 밖, VanillaPack 이 팩에만 넣음):
  text.png · text_chars.json · text_widths.json — 갈무리9 (Galmuri9, SIL OFL 1.1 — quiple) 를 10px 로 그린 글자판
      (ASCII · 쓰는 기호 · 한글 KS X 1001 2350자 + 데이터에 나오는 글자 + 그림 글자 U+E100 ~ — 동전 · 하트 · 마름모 · 뽑기권 · 전투력).
      칸 12 × 12, 기준선 10. 너비 = 오른쪽 끝 + 2 (마인크래프트 비트맵 글꼴 규칙)
  num.png · num_widths.json — 작은 숫자판 (갈무리7 — 같은 폴더의 Galmuri7.ttf): 스탯 값 · 강화 +N
  menu_home · menu_stats · menu_equip · menu_skills · menu_tree · menu_gacha .png — 메뉴 쪽 바탕
  icons/*.png — 칸에 놓는 아이템 그림 (rpg:vui/<이름> — 빈 그림 · 스탯 트리 보너스 종류 kind_* · 갈래 · 카드 뒷면 · 단추)
  tooltip/menu_background.png · menu_frame.png — 메뉴 아이템 설명 상자 (tooltip_style rpg:menu)

python3 tools/vanilla_gui.py <Galmuri9.ttf>   (같은 폴더에 Galmuri7.ttf · Galmuri11-Bold.ttf)
python3 tools/vanilla_gui.py <Galmuri9.ttf> --only menu_skills   (쪽 바탕 하나만 — 글자판은 그대로)
"""
import json
import math
import os
import re
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import vanilla_gui_art as art  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "src", "main", "resources", "mmorpg", "vanilla", "gui")
SPRITES = os.path.join(ROOT, "src", "main", "resources", "assets", "mmorpg", "textures", "gui", "sprites")

CELL_W = 12
CELL_H = 12
BASE = 10  # 칸 안의 기준선 (위에서)
COLS = 64

# 그림 글자 (글자판 끝에 — 글자 색 흰색으로 쓰면 그림 색 그대로)
ICON_GLYPHS = {
    "": "coin",
    "": "heart",
    "": "gem",
    "": "ticket",
    "": "power",   # 2026-11-08 총 전투력 (장비 쪽 제목 줄 — 엇갈린 칼 둘)
}

# ------------------------------------------------------------------ 색 (2026-12-24 고른 방향 — 시안 Final-Menu "어두운 판 + 그림 단추": 검은 테 · 금 줄 · 어두운 판 · 칸은 우묵하게)
# (예전: 남색 판 · 두꺼운 금테 · 주황 보석 — 사용자 "저거 창은 바꾼다고 했는데 옛날 창 그대로인데?")
VOID = (11, 13, 18)          # 판 사이 틈 · 검은 테 #0b0d12
PANEL = (23, 27, 38)         # 판 #171b26
PANEL_HI = (23, 27, 38)      # 내용 판 (판과 같음 — 시안은 판 위에 바로)
PANEL_LO = (15, 18, 26)      # 우묵한 곳 #0f121a
GLOW = (42, 48, 70)          # 가운데 빛 (약하게 #2a3046)
OUTLINE = (11, 13, 18)
GOLD_HI = (245, 217, 142)    # #f5d98e
GOLD = (217, 178, 90)        # #d9b25a
GOLD_MID = (176, 142, 70)
GOLD_LO = (120, 92, 40)
GOLD_DK = (72, 56, 26)
SLOT = (35, 40, 56)          # 칸 #232838 (위 · 왼쪽 그늘 #141824 · 아래 · 오른쪽 빛 #343b52)
SLOT_DK = (20, 24, 36)
SLOT_HI = (52, 59, 82)
BTN = (35, 40, 56)           # 단추 #232838 · 위 · 왼쪽 빛 #343b52
BTN_HI = (52, 59, 82)
BEVEL = (42, 48, 70)         # 판 안쪽 위 · 왼쪽 빛 #2a3046
GEM = (226, 112, 60)
GEM_HI = (255, 196, 128)
CREAM = (240, 228, 200)
MUTED = (138, 147, 173)      # #8a93ad
DIM = (88, 96, 122)
WHITE = (255, 255, 255)

MW, MH, MTOP = 176, 222, 14   # 9 × 6 상자 창 · 위 여유 (금 장식)
# 2026-12-24 메뉴 (Shift + F) 의 넓은 테 (사용자 "shift +f 창 저렇게 만들라는거 아닌데 더 정신 없어서 졌음" · 카드 "창 테두리만 넓게"): 날개 대신 창 양옆으로
# 판 · 금테만 이만큼 넓게 (그림 너비 MW + 2 × MENU_RIM — VanillaGui.MENU_RIM 과 같게)
MENU_RIM = 20
VANILLA_H = 221               # 바닐라 상자 그림 높이 (17 + 6 × 18 + 96) — 이 안은 모두 불투명


def charset():
    chars = set(chr(c) for c in range(0x21, 0x7F))
    chars.update("°±²·»½×÷—…←→↔↑↓⇧−√∞≈≤≥②━▶◀◆◇◈◎★☆「」『』♥♡●○■□▲▼△▽")
    for b1 in range(0xB0, 0xC9):
        for b2 in range(0xA1, 0xFF):
            try:
                c = bytes([b1, b2]).decode("euc-kr")
            except UnicodeDecodeError:
                continue
            if "가" <= c <= "힣":
                chars.add(c)
    pat = re.compile("[가-힣]")
    for base in ["core/src/main/resources", "src/main/resources/mmorpg", "src/main/java", "core/src/main/java"]:
        for dp, _, fn in os.walk(os.path.join(ROOT, base)):
            for f in fn:
                if f.endswith((".json", ".java")):
                    try:
                        chars.update(pat.findall(open(os.path.join(dp, f), encoding="utf-8").read()))
                    except (OSError, UnicodeDecodeError):
                        pass
    return chars


# ------------------------------------------------------------------ 작은 그림 (글자 · 리본 · 탭)

def pattern(rows, color, shade=None, light=None):
    """글자 그림 ('#' = 색, '+' = 어두운 색, '*' = 밝은 색, 그 밖 = 빔)"""
    h = len(rows)
    w = max(len(r) for r in rows)
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch == "#":
                img.putpixel((x, y), color + (255,))
            elif ch == "+" and shade:
                img.putpixel((x, y), shade + (255,))
            elif ch == "*" and light:
                img.putpixel((x, y), light + (255,))
    return img


ICON_ART = {
    "coin": ([
        "..####..",
        ".#****#.",
        "#**##*+#",
        "#*#**#+#",
        "#*#**#+#",
        "#**##++#",
        ".#++++#.",
        "..####..",
    ], (232, 182, 82), (176, 124, 52), (255, 230, 150)),
    "heart": ([
        ".##.##.",
        "#**#**#",
        "#*####+",
        "#####++",
        ".###++.",
        "..#++..",
        "...+...",
    ], (230, 70, 80), (170, 40, 52), (255, 170, 170)),
    "gem": ([
        "...#...",
        "..#*#..",
        ".#**##.",
        "#*####+",
        ".##++#.",
        "..#++..",
        "...+...",
    ], (120, 200, 255), (60, 120, 200), (220, 245, 255)),
    "ticket": ([
        "########",
        "#**#**+#",
        ".*#*#*+.",
        "#**#**+#",
        "########",
    ], (236, 214, 160), (176, 140, 90), (255, 244, 214)),
    "power": ([
        "*.......*",
        ".*.....*.",
        "..*...*..",
        "...*.*...",
        "....*....",
        ".#.*.*.#.",
        "..#...#..",
        ".+.#.#.+.",
        "#.......#",
    ], (232, 182, 82), (150, 96, 44), (226, 234, 246)),
}


def icon_glyph(name):
    rows, col, shade, light = ICON_ART[name]
    return pattern(rows, col, shade, light)


def text_sheet(font_path):
    from fontTools.ttLib import TTFont
    cmap = TTFont(font_path).getBestCmap()
    font = ImageFont.truetype(font_path, 10)
    chars = sorted(c for c in charset() if ord(c) in cmap) + sorted(ICON_GLYPHS)
    rows = (len(chars) + COLS - 1) // COLS
    sheet = Image.new("RGBA", (COLS * CELL_W, rows * CELL_H), (0, 0, 0, 0))
    widths = {}
    lines = []
    for r in range(rows):
        row = chars[r * COLS:(r + 1) * COLS]
        row += ["\u0000"] * (COLS - len(row))
        lines.append("".join(row))
        for c_i, ch in enumerate(row):
            if ch == "\u0000":
                continue
            if ch in ICON_GLYPHS:
                g = icon_glyph(ICON_GLYPHS[ch])
                cell = Image.new("RGBA", (CELL_W, CELL_H), (0, 0, 0, 0))
                gy = BASE - g.size[1]  # 바닥을 기준선 위에 (글자와 같은 높이)
                cell.alpha_composite(g, (0, max(0, gy)))
                sheet.paste(cell, (c_i * CELL_W, r * CELL_H))
                widths[ch] = g.size[0] + 1
                continue
            cell = Image.new("L", (CELL_W, CELL_H), 0)
            d = ImageDraw.Draw(cell)
            d.fontmode = "1"
            d.text((0, BASE), ch, font=font, fill=255, anchor="ls")
            px = cell.load()
            right = -1
            for x in range(CELL_W):
                if any(px[x, y] for y in range(CELL_H)):
                    right = x
            if right < 0:
                continue
            white = Image.new("RGBA", (CELL_W, CELL_H), (255, 255, 255, 0))
            white.putalpha(cell)
            sheet.paste(white, (c_i * CELL_W, r * CELL_H))
            widths[ch] = right + 2  # 마인크래프트: 그림 너비 (오른쪽 끝 + 1) + 글자 사이 1
    return sheet, lines, widths


# 2026-12-23 대화창 큰 글자 (사용자 "저러면 너무 가독성이 떨어지지 않나"): 갈무리11 (12px) 보통 · 굵게 — 칸 14 × 14, 기준선 12 (글자 위 = 칸 위 + 1)
BIG_CELL, BIG_BASE = 14, 12


def big_sheet(font_path):
    """큰 글자판 (VanillaTalk 말 상자 · 이름): 글자판과 같은 글자 (글꼴에 있는 것) + 그림 글자 — (판, 줄 글자, 너비)"""
    from fontTools.ttLib import TTFont
    cmap = TTFont(font_path).getBestCmap()
    font = ImageFont.truetype(font_path, 12)
    chars = sorted(c for c in charset() if ord(c) in cmap) + sorted(ICON_GLYPHS)
    rows = (len(chars) + COLS - 1) // COLS
    sheet = Image.new("RGBA", (COLS * BIG_CELL, rows * BIG_CELL), (0, 0, 0, 0))
    widths, lines = {}, []
    for r in range(rows):
        row = chars[r * COLS:(r + 1) * COLS]
        row += ["\u0000"] * (COLS - len(row))
        lines.append("".join(row))
        for c_i, ch in enumerate(row):
            if ch == "\u0000":
                continue
            if ch in ICON_GLYPHS:
                g = icon_glyph(ICON_GLYPHS[ch])
                cell = Image.new("RGBA", (BIG_CELL, BIG_CELL), (0, 0, 0, 0))
                cell.alpha_composite(g, (0, max(0, BIG_BASE - g.size[1])))
                sheet.paste(cell, (c_i * BIG_CELL, r * BIG_CELL))
                widths[ch] = g.size[0] + 1
                continue
            cell = Image.new("L", (BIG_CELL, BIG_CELL), 0)
            d = ImageDraw.Draw(cell)
            d.fontmode = "1"
            d.text((0, BIG_BASE), ch, font=font, fill=255, anchor="ls")
            px = cell.load()
            right = -1
            for x in range(BIG_CELL):
                if any(px[x, y] for y in range(BIG_CELL)):
                    right = x
            if right < 0:
                continue
            white = Image.new("RGBA", (BIG_CELL, BIG_CELL), (255, 255, 255, 0))
            white.putalpha(cell)
            sheet.paste(white, (c_i * BIG_CELL, r * BIG_CELL))
            widths[ch] = right + 2
    return sheet, lines, widths


NUM_CHARS = "0123456789+-%./:,×k~분명주회"   # 2026-12-28 보스 도전 창 값 (3~4 · 10분 · 주1회 — 갈무리9 로는 칸보다 넓음)


def num_sheet(font_path):
    """작은 숫자판 (갈무리7 — 8px, 숫자 4px 너비): 스탯 값 · 강화 +N · 수. 칸 12 × 12, 기준선 10 (글자판과 같은 규칙)"""
    font = ImageFont.truetype(font_path, 8)
    sheet = Image.new("RGBA", (len(NUM_CHARS) * CELL_W, CELL_H), (0, 0, 0, 0))
    widths = {}
    for i, ch in enumerate(NUM_CHARS):
        cell = Image.new("L", (CELL_W, CELL_H), 0)
        d = ImageDraw.Draw(cell)
        d.fontmode = "1"
        d.text((0, BASE), ch, font=font, fill=255, anchor="ls")
        bb = cell.getbbox()
        if not bb:
            continue
        white = Image.new("RGBA", (CELL_W, CELL_H), (255, 255, 255, 0))
        white.putalpha(cell)
        sheet.paste(white, (i * CELL_W, 0))
        widths[ch] = bb[2] + 1
    return sheet, widths


# ------------------------------------------------------------------ 그리기 (창 좌표 — 위 여유 MTOP 만큼 내려 그림)

def rounded(w, h, r):
    """모서리를 r 만큼 깎은 네모 (픽셀 둥글기 — dx + dy < r 인 모서리 칸을 뺌)"""
    m = np.ones((h, w), dtype=bool)
    for dy in range(r):
        for dx in range(r - dy):
            m[dy, dx] = m[dy, w - 1 - dx] = m[h - 1 - dy, dx] = m[h - 1 - dy, w - 1 - dx] = False
    return m


def erode(m):
    e = m.copy()
    e[1:, :] &= m[:-1, :]
    e[:-1, :] &= m[1:, :]
    e[:, 1:] &= m[:, :-1]
    e[:, :-1] &= m[:, 1:]
    e[0, :] = e[-1, :] = False
    e[:, 0] = e[:, -1] = False
    return e


class Canvas:
    def __init__(self, w=MW, h=MH, top=MTOP, ox=0):
        """ox = 창 왼쪽 (x 0) 이 그림의 몇 번째 칸인지 (2026-12-24 넓은 메뉴 테 — 창 밖 양옆 MENU_RIM 칸)"""
        self.w, self.h, self.top, self.ox = w, h, top, ox
        self.img = Image.new("RGBA", (w, h + top), (0, 0, 0, 0))
        self.px = self.img.load()

    def put(self, x, y, col):
        yy = y + self.top
        x = x + self.ox
        if 0 <= x < self.w and 0 <= yy < self.h + self.top:
            self.px[x, yy] = tuple(col[:3]) + ((col[3],) if len(col) > 3 else (255,))

    def blend(self, x, y, col, a):
        yy = y + self.top
        x = x + self.ox
        if not (0 <= x < self.w and 0 <= yy < self.h + self.top):
            return
        r, g, b, al = self.px[x, yy]
        self.px[x, yy] = (round(r + (col[0] - r) * a), round(g + (col[1] - g) * a), round(b + (col[2] - b) * a), max(al, 255 if a >= 1 else al))

    def rect(self, x0, y0, x1, y1, col):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.put(x, y, col)

    def mask(self, x0, y0, m, col):
        h, w = m.shape
        for yy in range(h):
            for xx in range(w):
                if m[yy, xx]:
                    self.put(x0 + xx, y0 + yy, col)

    def box(self, x0, y0, x1, y1, fill, edge=None, r=2, hi=None, lo=None, lo_h=1, hi_h=1):
        """둥근 상자 (끝 좌표 포함): 테두리 · 안 · 안쪽 위 밝은 줄 · 안쪽 아래 어두운 줄"""
        w, h = x1 - x0 + 1, y1 - y0 + 1
        m = rounded(w, h, r)
        inner = erode(m) if edge else m
        if edge:
            self.mask(x0, y0, m, edge)
        self.mask(x0, y0, inner, fill)
        rows = np.where(inner.any(axis=1))[0]
        if len(rows) == 0:
            return
        if hi:
            for k in range(hi_h):
                y = rows[0] + k
                for xx in np.where(inner[y])[0]:
                    self.put(x0 + xx, y0 + y, hi)
        if lo:
            for k in range(lo_h):
                y = rows[-1] - k
                for xx in np.where(inner[y])[0]:
                    self.put(x0 + xx, y0 + y, lo)

    def paste(self, img, x, y, tint=None, alpha=1.0):
        src = img.convert("RGBA")
        for yy in range(src.size[1]):
            for xx in range(src.size[0]):
                r, g, b, a = src.getpixel((xx, yy))
                if a == 0:
                    continue
                if tint:
                    r, g, b = (r * tint[0] // 255, g * tint[1] // 255, b * tint[2] // 255)
                self.blend(x + xx, y + yy, (r, g, b), a / 255 * alpha)

    def text(self, x, y, s, font, col, outline=None, center=False):
        """글자 (갈무리 — 픽셀 글꼴, 테두리 1px). y = 글자 위"""
        tmp = Image.new("L", (200, 24), 0)
        d = ImageDraw.Draw(tmp)
        d.fontmode = "1"
        d.text((2, 14), s, font=font, fill=255, anchor="ls")
        bb = tmp.getbbox()
        if not bb:
            return
        g = np.array(tmp.crop(bb)) > 0
        h, w = g.shape
        if center:
            x = x - w // 2
        if outline:
            pad = np.zeros((h + 2, w + 2), dtype=bool)
            pad[1:-1, 1:-1] = g
            o = pad.copy()
            o[1:, :] |= pad[:-1, :]
            o[:-1, :] |= pad[1:, :]
            o[:, 1:] |= pad[:, :-1]
            o[:, :-1] |= pad[:, 1:]
            self.mask(x - 1, y - 1, o & ~pad, outline)
        self.mask(x, y, g, col)
        return w

    def final(self, vh=VANILLA_H):
        """바닐라 상자 그림 자리 (0 ~ 175 × 0 ~ vh − 1 — 9 × 6 은 221) 가 빈 곳 없이 불투명한지 확인"""
        a = np.array(self.img)[self.top:self.top + vh, self.ox:self.ox + MW, 3]
        if (a < 255).any():
            ys, xs = np.where(a < 255)
            raise SystemExit("바닐라 상자 그림이 비침: %d칸 (예: x %d y %d)" % (len(xs), xs[0], ys[0]))
        return self.img


def cell_x(c):
    return 7 + 18 * c


def cell_y(r):
    """9 × 6 메뉴의 줄 r 칸 틀 위 (0 ~ 5 메뉴 칸, 6 ~ 8 가방, 9 핫바)"""
    return 17 + 18 * r if r < 6 else (138 + 18 * (r - 6) if r < 9 else 196)


def mid_x(c):
    return 16 + 18 * c


def mid_y(r):
    return cell_y(r) + 9


FONTS = {}


def font(name, size):
    key = (name, size)
    if key not in FONTS:
        FONTS[key] = ImageFont.truetype(os.path.join(FONT_DIR, name), size)
    return FONTS[key]


FONT_DIR = ""


def sprite(path):
    return Image.open(os.path.join(SPRITES, path)).convert("RGBA")


# ------------------------------------------------------------------ 조각

def gold_frame(c, x0, y0, x1, y1, fill, gems=True, r=2):
    """2026-12-24 창 테 (시안 Final-Menu): 검은 테 1 · 금 줄 1 · 검은 줄 1 · 판 (안쪽 위 · 왼쪽 2칸 빛). 보석 · 둥근 모서리 없음"""
    c.rect(x0, y0, x1, y1, OUTLINE)
    c.rect(x0 + 1, y0 + 1, x1 - 1, y1 - 1, GOLD)
    c.rect(x0 + 2, y0 + 2, x1 - 2, y1 - 2, OUTLINE)
    c.rect(x0 + 3, y0 + 3, x1 - 3, y1 - 3, fill)
    c.rect(x0 + 3, y0 + 3, x1 - 3, y0 + 4, BEVEL)
    c.rect(x0 + 3, y0 + 3, x0 + 4, y1 - 3, BEVEL)


def old_gold_frame(c, x0, y0, x1, y1, fill, gems=True, r=2):
    """예전 금테 판 (모드 rpgui frame.png 처럼): 검은 테 · 금 띠 (위 · 왼쪽 밝게) · 안쪽 어두운 줄 · 판 + 모서리 보석"""
    w, h = x1 - x0 + 1, y1 - y0 + 1
    m0 = rounded(w, h, r)
    m1 = erode(m0)
    m2 = erode(m1)
    m3 = erode(m2)
    c.mask(x0, y0, m0, OUTLINE)
    # 금 띠 2px: 위 · 왼쪽 = 밝게, 아래 · 오른쪽 = 어둡게
    for yy in range(h):
        for xx in range(w):
            if m1[yy, xx] and not m3[yy, xx]:
                light = (xx + yy) < (w + h) / 2 and (yy < 3 or xx < 3)
                dark = yy >= h - 3 or xx >= w - 3
                outer = not m2[yy, xx]
                col = (GOLD_HI if outer else GOLD) if light else (GOLD_LO if dark and outer else (GOLD_MID if dark else GOLD))
                c.put(x0 + xx, y0 + yy, col)
    m4 = erode(m3)
    for yy in range(h):
        for xx in range(w):
            if m3[yy, xx] and not m4[yy, xx]:
                c.put(x0 + xx, y0 + yy, GOLD_DK)
            elif m4[yy, xx]:
                c.put(x0 + xx, y0 + yy, fill)
    if gems:
        for (gx, gy) in [(x0 + 1, y0 + 1), (x1 - 3, y0 + 1), (x0 + 1, y1 - 3), (x1 - 3, y1 - 3)]:
            gem(c, gx, gy)


def gem(c, x, y, big=False):
    """주황 보석 (3 × 3 마름모 — 큰 것 5 × 5)"""
    if big:
        pts = {(2, 0): GEM_HI, (1, 1): GEM_HI, (2, 1): GEM_HI, (3, 1): GEM, (0, 2): GEM_HI, (1, 2): GEM, (2, 2): WHITE, (3, 2): GEM,
               (4, 2): GEM, (1, 3): GEM, (2, 3): GEM, (3, 3): (170, 70, 40), (2, 4): (170, 70, 40)}
        for (dx, dy), col in pts.items():
            c.put(x + dx, y + dy, col)
        for (dx, dy) in [(2, -1), (-1, 2), (5, 2), (2, 5), (1, 0), (3, 0), (0, 1), (4, 1), (0, 3), (4, 3), (1, 4), (3, 4)]:
            if (dx, dy) not in pts:
                c.put(x + dx, y + dy, OUTLINE)
        return
    c.put(x + 1, y, GEM_HI)
    c.put(x, y + 1, GEM_HI)
    c.put(x + 1, y + 1, WHITE)
    c.put(x + 2, y + 1, GEM)
    c.put(x + 1, y + 2, GEM)


def thin_frame(c, x0, y0, x1, y1, fill, edge=GOLD_LO, r=2, glow=None):
    """얇은 줄 판 (안쪽 판 · 카드 — 2026-12-24 모서리 1칸만 둥글게)"""
    r = min(r, 1)
    w, h = x1 - x0 + 1, y1 - y0 + 1
    m0 = rounded(w, h, r)
    m1 = erode(m0)
    c.mask(x0, y0, m0, edge)
    c.mask(x0, y0, m1, fill)
    if glow:
        cx, cy, rad, col, a = glow
        for yy in range(h):
            for xx in range(w):
                if not m1[yy, xx]:
                    continue
                d = math.hypot(x0 + xx + 0.5 - cx, y0 + yy + 0.5 - cy) / rad
                if d < 1:
                    c.blend(x0 + xx, y0 + yy, col, a * (1 - d) ** 1.5)


def slot(c, col, row):
    """칸 (rpgui slot.png — 우묵: 위 · 왼쪽 어둡게, 아래 · 오른쪽 밝게)"""
    x, y = cell_x(col), cell_y(row)
    slot_at(c, x, y)


def slot_at(c, x, y):
    """칸 (시안: #232838 · 위 · 왼쪽 그늘 · 아래 · 오른쪽 빛 — 우묵하게)"""
    c.rect(x, y, x + 17, y + 17, SLOT)
    c.rect(x, y, x + 17, y, SLOT_DK)
    c.rect(x, y, x, y + 17, SLOT_DK)
    c.rect(x + 1, y + 17, x + 17, y + 17, SLOT_HI)
    c.rect(x + 17, y + 1, x + 17, y + 17, SLOT_HI)


def flat_button(c, x0, y0, x1, y1, kind=None):
    """2026-12-24 시안 단추: 검은 테 1 · 안 (기본 #232838 · gold = 고른 것 · red = 닫기) · 위 · 왼쪽 1칸 빛"""
    fill, hi = {None: (BTN, BTN_HI), "gold": (GOLD, GOLD_HI), "red": ((122, 42, 42), (168, 74, 74)),
                "deep": (PANEL_LO, (35, 40, 56))}[kind]
    c.rect(x0, y0, x1, y1, OUTLINE)
    c.rect(x0 + 1, y0 + 1, x1 - 1, y1 - 1, fill)
    c.rect(x0 + 1, y0 + 1, x1 - 1, y0 + 1, hi)
    c.rect(x0 + 1, y0 + 1, x0 + 1, y1 - 1, hi)


def button(c, x0, y0, x1, y1, tint=None, gold=True):
    """단추 (2026-12-24 시안 — 검은 테 · 어두운 안 · 위 · 왼쪽 빛, 색이 있으면 그 색으로 물든 판)"""
    if tint is None:
        flat_button(c, x0, y0, x1, y1)
        return
    fill = tuple(int(BTN[i] * 0.45 + tint[i] * 0.55) for i in range(3))
    hi = tuple(min(255, int(fill[i] * 1.35 + 14)) for i in range(3))
    c.rect(x0, y0, x1, y1, OUTLINE)
    c.rect(x0 + 1, y0 + 1, x1 - 1, y1 - 1, fill)
    c.rect(x0 + 1, y0 + 1, x1 - 1, y0 + 1, hi)
    c.rect(x0 + 1, y0 + 1, x0 + 1, y1 - 1, hi)


def old_button(c, x0, y0, x1, y1, tint=None, gold=True):
    """예전 단추 (rpgui button.png — 남색 + 금 테두리, 위 밝은 줄, 아래 그림자)"""
    fill = BTN if not tint else tuple(int(BTN[i] * 0.45 + tint[i] * 0.55) for i in range(3))
    hi = BTN_HI if not tint else tuple(min(255, int(fill[i] * 1.35 + 14)) for i in range(3))
    lo = tuple(int(fill[i] * 0.7) for i in range(3))
    w, h = x1 - x0 + 1, y1 - y0 + 1
    m0 = rounded(w, h, 2)
    m1 = erode(m0)
    m2 = erode(m1)
    c.mask(x0, y0, m0, OUTLINE)
    c.mask(x0, y0, m1, GOLD_MID if gold else (60, 62, 96))
    c.mask(x0, y0, m2, fill)
    rows = np.where(m2.any(axis=1))[0]
    for xx in np.where(m2[rows[0]])[0]:
        c.put(x0 + xx, y0 + rows[0], hi)
    for k in (1, 2):
        for xx in np.where(m2[rows[-k]])[0]:
            c.put(x0 + xx, y0 + rows[-k], lo)
    if gold:
        for xx in np.where(m1[1])[0]:
            if not m2[1, xx]:
                c.put(x0 + xx, y0 + 1, GOLD_HI)


def text_width(s, f):
    tmp = Image.new("L", (240, 24), 0)
    d = ImageDraw.Draw(tmp)
    d.fontmode = "1"
    d.text((2, 14), s, font=f, fill=255, anchor="ls")
    bb = tmp.getbbox()
    return 0 if not bb else bb[2] - bb[0]


def icon(c, rows, x, y, col):
    c.paste(art.art(rows, one=col), x, y)


def label(c, x, y, s, f, col, outline=OUTLINE, center=False):
    return c.text(x, y, s, f, col, outline=outline, center=center)


def glow(c, cx, cy, rad, col, a, box=None):
    x0, y0, x1, y1 = box or (int(cx - rad), int(cy - rad), int(cx + rad), int(cy + rad))
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy) / rad
            if d < 1:
                c.blend(x, y, col, a * (1 - d) ** 1.6)


def dotted_h(c, x0, x1, y, col):
    for x in range(min(x0, x1), max(x0, x1) + 1):
        if (x - x0) % 2 == 0:
            c.put(x, y, col)


def dotted_v(c, x, y0, y1, col):
    for y in range(min(y0, y1), max(y0, y1) + 1):
        if (y - y0) % 2 == 0:
            c.put(x, y, col)


def ring(c, cx, cy, r0, r1, col, a=1.0):
    """원 띠 (반지름 r0 ~ r1)"""
    for y in range(int(cy - r1 - 1), int(cy + r1 + 2)):
        for x in range(int(cx - r1 - 1), int(cx + r1 + 2)):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if r0 <= d <= r1:
                c.blend(x, y, col, a)


def node_socket(c, col, row, color=GOLD_LO, fork=False):
    """나무 칸 받침: 칸 + 1px 색 테 (갈래는 금 테 + 모서리 보석)"""
    x, y = cell_x(col), cell_y(row)
    slot_at(c, x, y)
    for k in range(18):
        c.put(x + k, y, color)
        c.put(x + k, y + 17, color)
        c.put(x, y + k, color)
        c.put(x + 17, y + k, color)
    if fork:
        for (gx, gy) in ((x - 1, y - 1), (x + 16, y - 1), (x - 1, y + 16), (x + 16, y + 16)):
            gem(c, gx, gy)


def socket(c, col, row, color=GOLD_LO, diamond=False):
    """칸 둘레 둥근 받침 (스탯 칸)"""
    cx, cy = mid_x(col), mid_y(row)
    if diamond:
        for y in range(cy - 12, cy + 13):
            for x in range(cx - 12, cx + 13):
                d = abs(x + 0.5 - cx) + abs(y + 0.5 - cy)
                if 11.0 <= d <= 12.2:
                    c.put(x, y, color)
                elif 12.2 < d <= 13.2:
                    c.put(x, y, OUTLINE)
    else:
        ring(c, cx, cy, 9.6, 10.8, color)
        ring(c, cx, cy, 10.8, 11.8, OUTLINE)
    slot_at(c, cx - 9, cy - 9)


# ------------------------------------------------------------------ 공통 틀

TABS = [("home", "홈"), ("stats", "스탯"), ("equip", "장비"), ("skills", "스킬")]


def frame(active, inv=True, tb=35, merge=PANEL_HI, tabs=True):
    """판 · 위 탭 넷 + 닫기 · 가방 (모든 쪽 같음 — 켜진 탭만 다름). inv = False: 가방 칸을 그리지 않음 (그 쪽이 아래 판을 씀 — 스탯 트리).
    tb = 탭 아래 끝 (스탯 트리는 31). tabs = False: 위 탭 · 닫기 없음 (뽑기 전용 창). 탭은 그림만 (이름은 마우스를 올리면).
    2026-12-24 고른 방향 (시안 Final-Menu — 사용자 "저거 창은 바꾼다고 했는데 옛날 창 그대로인데?"): 한 창 (검은 테 · 금 줄 · 어두운 판) ·
    탭 = 그림 단추 (고른 탭은 금빛 판에 어두운 그림) · 닫기 = 붉은 단추 · 가방 = 우묵한 판"""
    c = Canvas(w=MW + 2 * MENU_RIM, ox=MENU_RIM)
    c.rect(-MENU_RIM, 0, MW - 1 + MENU_RIM, VANILLA_H - 1, VOID)
    gold_frame(c, -MENU_RIM, 0, MW - 1 + MENU_RIM, VANILLA_H - 1, PANEL)
    if tabs:
        for i, (key, name) in enumerate(TABS):
            x0, x1 = cell_x(2 * i) + 1, cell_x(2 * i + 1) + 16
            on = key == active
            flat_button(c, x0, 18, x1, tb - 1, "gold" if on else None)
            dicon(c, "tab_" + key, (x0 + x1 + 1) // 2 - 6, (18 + tb - 1) // 2 - 5, mono=PANEL if on else None)
        flat_button(c, cell_x(8) + 1, 18, cell_x(8) + 16, tb - 1, "red")
        dicon(c, "close", cell_x(8) + 3, (18 + tb - 1) // 2 - 5)
    # 가방: 우묵한 판 (줄 6 ~ 9 — 핫바 앞 얇은 줄)
    flat_button(c, 3, 133, MW - 4, VANILLA_H - 4, "deep")
    if inv:
        for row in range(6, 10):
            for col in range(9):
                slot(c, col, row)
        c.rect(8, 193, MW - 9, 193, SLOT_HI)
    ornament(c)
    return c


# ------------------------------------------------------------------ 그림 (2026-12-24 시안 Final-Menu 의 그림 단추 — 12 × 12 칸, (x, y, 너비, 높이, 색))

DICONS = {
    # 2026-12-28 낚시터 (VanillaFishPage) · 사람 창 (VanillaPeoplePage) — 사용자 "낚시터도 UI새로 만들고 사람한테 shift 우클릭해서 나오는 창도 UI 만들고"
    "f_rod": [(1, 10, 2, 1, "#8a5a2a"), (2, 9, 2, 1, "#a0703a"), (3, 8, 2, 1, "#a0703a"), (4, 7, 2, 1, "#b8844a"), (5, 6, 2, 1, "#b8844a"),
              (6, 5, 2, 1, "#c8945a"), (7, 4, 2, 1, "#c8945a"), (8, 3, 2, 1, "#d8a46a"), (9, 2, 2, 1, "#d8a46a"), (2, 8, 2, 2, "#8a93ad"),
              (10, 3, 1, 5, "#dfe6f2"), (9, 8, 3, 2, "#e05a4a"), (9, 10, 3, 1, "#ffffff")],
    "f_sell": [(2, 9, 8, 2, "#8a93ad"), (2, 8, 8, 1, "#c8cede"), (3, 6, 8, 2, "#8a93ad"), (3, 5, 8, 1, "#e8edf7"), (2, 3, 8, 2, "#8a93ad"),
               (2, 2, 8, 1, "#c8cede"), (10, 0, 1, 3, "#ffd34a"), (9, 1, 3, 1, "#ffd34a")],
    "f_cook": [(4, 0, 1, 3, "#e8edf7"), (7, 1, 1, 3, "#e8edf7"), (1, 4, 10, 1, "#c8cede"), (2, 5, 8, 5, "#8a93ad"), (0, 5, 1, 2, "#c8cede"),
               (11, 5, 1, 2, "#c8cede"), (3, 6, 6, 1, "#5a6280"), (3, 11, 6, 1, "#f0a65e"), (4, 10, 4, 1, "#ffd34a")],
    "f_net": [(2, 1, 1, 10, "#6fb3c0"), (5, 1, 1, 10, "#6fb3c0"), (8, 1, 1, 10, "#6fb3c0"), (1, 2, 9, 1, "#9fd6e0"), (1, 5, 9, 1, "#9fd6e0"),
              (1, 8, 9, 1, "#9fd6e0"), (10, 0, 2, 2, "#e05a4a")],
    "p_friend": [(2, 2, 3, 2, "#e05a4a"), (7, 2, 3, 2, "#e05a4a"), (1, 3, 10, 3, "#e05a4a"), (2, 6, 8, 2, "#e05a4a"), (3, 8, 6, 1, "#e05a4a"),
                 (4, 9, 4, 1, "#e05a4a"), (5, 10, 2, 1, "#e05a4a"), (3, 3, 1, 1, "#ffb0a6"), (2, 4, 1, 1, "#ffb0a6")],
    "p_party": [(2, 1, 3, 3, "#6fa8ff"), (7, 1, 3, 3, "#6fd0a0"), (1, 5, 5, 6, "#6fa8ff"), (6, 5, 5, 6, "#6fd0a0"), (3, 2, 1, 1, "#c8e0ff"),
                (8, 2, 1, 1, "#c8f0d8")],
    "p_duel": [(1, 1, 2, 1, "#dfe6f2"), (2, 2, 2, 1, "#dfe6f2"), (3, 3, 2, 1, "#dfe6f2"), (4, 4, 2, 1, "#dfe6f2"), (6, 6, 2, 1, "#dfe6f2"),
               (9, 1, 2, 1, "#dfe6f2"), (8, 2, 2, 1, "#dfe6f2"), (7, 3, 2, 1, "#dfe6f2"), (6, 4, 2, 1, "#dfe6f2"), (4, 6, 2, 1, "#dfe6f2"),
               (5, 5, 2, 1, "#ffffff"), (7, 7, 3, 1, "#ffd34a"), (8, 8, 1, 3, "#a0703a"), (2, 7, 3, 1, "#ffd34a"), (3, 8, 1, 3, "#a0703a")],
    "p_trade": [(1, 3, 8, 2, "#5fc06a"), (8, 1, 1, 6, "#5fc06a"), (9, 2, 1, 4, "#5fc06a"), (10, 3, 1, 2, "#5fc06a"), (3, 7, 8, 2, "#ffd34a"),
                (3, 5, 1, 6, "#ffd34a"), (2, 6, 1, 4, "#ffd34a"), (1, 7, 1, 2, "#ffd34a")],
    # 2026-12-28 보스 도전 창 (VanillaBossPage): 레벨 (별) · 제한 시간 (모래시계) · 재사용 (돌아가는 화살표 시계) · 취소 (X)
    "b_lv": [(5, 0, 2, 2, "#ffd34a"), (4, 2, 4, 1, "#ffd34a"), (0, 3, 12, 2, "#ffd34a"), (2, 5, 8, 2, "#ffd34a"), (3, 7, 6, 1, "#ffd34a"),
             (2, 8, 3, 2, "#e8b33a"), (7, 8, 3, 2, "#e8b33a"), (1, 10, 2, 1, "#e8b33a"), (9, 10, 2, 1, "#e8b33a"), (5, 3, 2, 3, "#fff4c0")],
    "b_time": [(2, 0, 8, 1, "#c8945a"), (2, 11, 8, 1, "#c8945a"), (2, 1, 1, 10, "#8a5a2a"), (9, 1, 1, 10, "#8a5a2a"),
               (3, 1, 6, 1, "#c8cede"), (3, 2, 6, 1, "#ffd34a"), (4, 3, 4, 1, "#ffd34a"), (5, 4, 2, 1, "#ffd34a"), (5, 5, 2, 2, "#e8b33a"),
               (5, 7, 2, 1, "#c8cede"), (4, 8, 4, 1, "#c8cede"), (3, 9, 6, 1, "#ffd34a"), (3, 10, 6, 1, "#e8b33a")],
    "b_cd": [(4, 0, 4, 1, "#6fd0e0"), (2, 1, 2, 1, "#6fd0e0"), (8, 1, 2, 1, "#6fd0e0"), (1, 2, 1, 2, "#6fd0e0"), (0, 4, 1, 4, "#6fd0e0"),
             (1, 8, 1, 2, "#6fd0e0"), (2, 10, 2, 1, "#6fd0e0"), (8, 10, 2, 1, "#6fd0e0"), (4, 11, 4, 1, "#6fd0e0"), (10, 8, 1, 2, "#6fd0e0"),
             (11, 4, 1, 4, "#6fd0e0"), (9, 0, 3, 1, "#c8f4ff"), (11, 1, 1, 2, "#c8f4ff"), (5, 3, 2, 4, "#e8edf7"), (7, 6, 2, 2, "#e8edf7")],
    "b_back": [(1, 1, 3, 2, "#e8edf7"), (3, 3, 2, 2, "#e8edf7"), (5, 5, 2, 2, "#ffffff"), (7, 7, 2, 2, "#e8edf7"), (8, 9, 3, 2, "#e8edf7"),
               (8, 1, 3, 2, "#e8edf7"), (7, 3, 2, 2, "#e8edf7"), (3, 7, 2, 2, "#e8edf7"), (1, 9, 3, 2, "#e8edf7")],
    "tab_home": [(5, 1, 2, 1, "#c8cede"), (4, 2, 4, 1, "#c8cede"), (3, 3, 6, 1, "#c8cede"), (2, 4, 8, 1, "#c8cede"), (1, 5, 10, 1, "#c8cede"),
                 (2, 6, 8, 5, "#c8cede"), (5, 8, 2, 3, "#5a6280")],
    "tab_stats": [(1, 7, 2, 4, "#e05a4a"), (4, 5, 2, 6, "#ffd34a"), (7, 3, 2, 8, "#5fc06a"), (10, 1, 2, 10, "#6fa8ff"), (0, 11, 12, 1, "#8a93ad")],
    "tab_equip": [(2, 1, 3, 2, "#bfe6ee"), (7, 1, 3, 2, "#bfe6ee"), (1, 2, 10, 3, "#bfe6ee"), (2, 5, 8, 6, "#bfe6ee"), (5, 2, 2, 2, "#232838"),
                  (2, 7, 8, 1, "#6fb3c0")],
    "tab_skills": [(4, 1, 4, 10, "#f0a65e"), (2, 3, 8, 6, "#f0a65e"), (3, 2, 6, 8, "#f0a65e"), (4, 3, 4, 6, "#ffd9a8"), (5, 4, 2, 2, "#ffffff")],
    "close": [(2, 2, 2, 2, "#ffffff"), (3, 3, 2, 2, "#ffffff"), (4, 4, 2, 2, "#ffffff"), (5, 5, 2, 2, "#ffffff"), (6, 6, 2, 2, "#ffffff"),
              (7, 7, 2, 2, "#ffffff"), (8, 8, 2, 2, "#ffffff"), (8, 2, 2, 2, "#ffffff"), (7, 3, 2, 2, "#ffffff"), (6, 4, 2, 2, "#ffffff"),
              (4, 6, 2, 2, "#ffffff"), (3, 7, 2, 2, "#ffffff"), (2, 8, 2, 2, "#ffffff")],
    # 홈 타일 (2배로 — 24 × 24)
    "t_equip": [(2, 1, 3, 2, "#bfe6ee"), (7, 1, 3, 2, "#bfe6ee"), (1, 2, 10, 3, "#bfe6ee"), (2, 5, 8, 6, "#bfe6ee"), (5, 2, 2, 2, "#232838"),
                (2, 7, 8, 1, "#6fb3c0")],
    "t_skill": [(4, 1, 4, 10, "#f0a65e"), (2, 3, 8, 6, "#f0a65e"), (3, 2, 6, 8, "#f0a65e"), (4, 3, 4, 6, "#ffd9a8"), (5, 4, 2, 2, "#ffffff")],
    "t_market": [(5, 1, 2, 9, "#ffd34a"), (1, 2, 10, 1, "#ffd34a"), (1, 3, 1, 3, "#e8c27a"), (10, 3, 1, 3, "#e8c27a"), (0, 6, 3, 1, "#ffd34a"),
                 (9, 6, 3, 1, "#ffd34a"), (3, 10, 6, 1, "#ffd34a")],
    "t_gacha": [(5, 0, 2, 12, "#c6f0ff"), (4, 2, 4, 8, "#c6f0ff"), (3, 4, 6, 4, "#c6f0ff"), (5, 3, 1, 6, "#ffffff"), (6, 5, 2, 2, "#7fd0f0")],
    # 빠른 단추 (줄 5)
    "q_quest": [(2, 1, 8, 2, "#c9ae7d"), (3, 3, 6, 6, "#ead9b3"), (2, 9, 8, 2, "#c9ae7d"), (4, 4, 4, 1, "#7a5230"), (4, 6, 3, 1, "#7a5230")],
    "q_storage": [(1, 3, 10, 7, "#a8743f"), (1, 3, 10, 1, "#c9945c"), (1, 6, 10, 1, "#5a3a1f"), (5, 5, 2, 3, "#ffd34a")],
    "q_mount": [(2, 2, 2, 7, "#c8ccd8"), (8, 2, 2, 7, "#c8ccd8"), (3, 8, 6, 2, "#c8ccd8"), (2, 1, 2, 1, "#eef0f6"), (8, 1, 2, 1, "#eef0f6"),
                (2, 4, 1, 1, "#5a6280"), (2, 6, 1, 1, "#5a6280"), (9, 4, 1, 1, "#5a6280"), (9, 6, 1, 1, "#5a6280")],
    "q_map": [(1, 2, 10, 8, "#4f8fd0"), (2, 3, 4, 4, "#5fc06a"), (3, 7, 2, 2, "#5fc06a"), (7, 5, 3, 3, "#5fc06a"), (8, 6, 1, 1, "#e05a4a")],
    "q_relic": [(1, 1, 10, 1, "#d9b25a"), (1, 10, 10, 1, "#d9b25a"), (1, 1, 1, 10, "#d9b25a"), (10, 1, 1, 10, "#d9b25a"),
                (3, 3, 2, 2, "#9a6fd0"), (5, 3, 2, 2, "#ffd34a"), (7, 3, 2, 2, "#6fa8ff"), (3, 5, 2, 2, "#ffd34a"), (5, 5, 2, 2, "#6fa8ff"),
                (7, 5, 2, 2, "#9a6fd0"), (3, 7, 2, 2, "#6fa8ff"), (5, 7, 2, 2, "#9a6fd0"), (7, 7, 2, 2, "#ffd34a")],
    "q_tree": [(5, 7, 2, 4, "#a8743f"), (3, 1, 6, 1, "#5fc06a"), (2, 2, 8, 4, "#5fc06a"), (3, 6, 6, 1, "#5fc06a"), (3, 2, 2, 1, "#7fe09a"),
               (7, 4, 1, 1, "#ffd34a"), (4, 4, 1, 1, "#ffd34a"), (3, 11, 6, 1, "#5a3a1f")],
    "q_cosmetic": [(2, 2, 7, 1, "#c9945c"), (1, 3, 10, 6, "#c9945c"), (2, 9, 7, 1, "#c9945c"), (7, 6, 2, 2, "#232838"), (3, 4, 2, 2, "#e05a4a"),
                   (6, 3, 2, 2, "#ffd34a"), (3, 7, 2, 1, "#6fa8ff"), (8, 4, 1, 1, "#5fc06a")],
    "q_trash": [(4, 1, 4, 1, "#b8c0d4"), (1, 2, 10, 1, "#b8c0d4"), (2, 3, 8, 8, "#8a93ad"), (4, 5, 1, 4, "#5a6280"), (7, 5, 1, 4, "#5a6280")],
    "q_help": [(2, 1, 8, 10, "#6fa8ff"), (3, 10, 7, 1, "#e6e9f2"), (2, 1, 1, 10, "#3f6fc0"), (5, 3, 2, 1, "#ffffff"), (7, 4, 1, 2, "#ffffff"),
               (6, 6, 1, 1, "#ffffff"), (6, 8, 1, 1, "#ffffff")],
    # 2026-12-27 길라잡이 (이정표 — 기둥 · 화살 판 둘)
    "path": [(5, 1, 2, 11, "#8a5a32"), (1, 2, 8, 3, "#f0dca0"), (9, 3, 1, 1, "#f0dca0"), (3, 6, 8, 3, "#e8c27a"), (2, 7, 1, 1, "#e8c27a"),
             (2, 3, 5, 1, "#a8743f"), (5, 7, 5, 1, "#8a5a32"), (4, 11, 4, 1, "#5a3a1f")],
    # 2026-12-27 도감 탭 (물고기 · 채집 · 표류물 · 요리 · 보상)
    "dex_fish": [(3, 4, 6, 4, "#6fb8f0"), (2, 5, 1, 2, "#6fb8f0"), (9, 3, 1, 6, "#4f8fd0"), (10, 2, 1, 2, "#4f8fd0"), (10, 8, 1, 2, "#4f8fd0"),
                 (4, 3, 4, 1, "#9fd6ff"), (4, 8, 4, 1, "#3f6fc0"), (3, 5, 1, 1, "#14181f")],
    "dex_gather": [(5, 6, 2, 5, "#5a8a3a"), (2, 2, 4, 4, "#5fc06a"), (6, 1, 4, 4, "#7fe09a"), (3, 3, 2, 2, "#9ff0b0"), (7, 2, 2, 2, "#c0ffd0"),
                   (4, 6, 1, 1, "#5fc06a"), (7, 5, 1, 1, "#5fc06a")],
    "dex_drift": [(4, 1, 4, 2, "#c9945c"), (3, 3, 6, 8, "#9fe0f0"), (4, 4, 4, 6, "#d8f6ff"), (5, 6, 2, 2, "#e8c27a"), (3, 10, 6, 1, "#6fb8d0")],
    "dex_food": [(1, 6, 10, 1, "#e8c27a"), (2, 7, 8, 3, "#c9945c"), (3, 10, 6, 1, "#a8743f"), (3, 2, 1, 3, "#e6e9f2"), (6, 1, 1, 4, "#e6e9f2"),
                 (9, 2, 1, 3, "#e6e9f2"), (3, 5, 6, 1, "#ff9a5a")],
    "dex_reward": [(3, 1, 6, 5, "#ffd34a"), (1, 2, 2, 2, "#ffd34a"), (9, 2, 2, 2, "#ffd34a"), (5, 6, 2, 2, "#e8b030"), (3, 8, 6, 2, "#c98a20"),
                   (4, 2, 2, 2, "#fff0a0")],
    # 2026-12-29 무한의 탑 (홈 단추 rpg:vui/tower · 창 도전 단추): 뾰족 탑 · 금 띠 · 창 · 문
    "tower": [(5, 0, 2, 1, "#fff0a0"), (5, 1, 2, 2, "#c9a6ff"), (4, 3, 4, 3, "#8f6ad8"), (5, 4, 2, 1, "#ffe070"), (2, 5, 8, 1, "#e8c27a"),
              (3, 6, 6, 4, "#6f4fb8"), (4, 6, 1, 4, "#9d7ee6"), (5, 8, 2, 2, "#232838"), (2, 10, 8, 2, "#3a2f5a")],
}


def hexc(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def dicon(c, name, x, y, scale=1, mono=None):
    """그림 단추의 그림 (12 × 12 칸 — scale 배). mono = 한 색 (고른 금빛 탭의 어두운 그림)"""
    for (rx, ry, rw, rh, col) in DICONS[name]:
        if mono is None:
            cc = hexc(col)
        else:
            # 고른 탭 (금빛 판): 그림은 어둡게 · 뚫린 곳은 판 색 · 문 같은 작은 곳은 밝은 금
            cc = GOLD if col == "#232838" else GOLD_HI if col == "#5a6280" else mono
        c.rect(x + rx * scale, y + ry * scale, x + (rx + rw) * scale - 1, y + (ry + rh) * scale - 1, cc)


def ornament(c):
    """2026-12-24 시안에는 위 장식이 없음 (예전: 금 날개 + 보석 — old_ornament)"""
    return


def old_ornament(c):
    """위 금 장식 (창 위 가운데 — 날개 + 보석)"""
    cx = MW // 2
    for dx in range(-30, 31):
        t = abs(dx) / 30
        hgt = int(round(4 * (1 - t) ** 0.7))
        for dy in range(hgt + 1):
            y = -1 - dy
            col = GOLD_HI if dy == hgt else (GOLD if dy > hgt // 2 else GOLD_MID)
            c.put(cx + dx, y, col)
        c.put(cx + dx, -2 - hgt, OUTLINE)
    for dx in range(-9, 10):
        for dy in range(-9, 1):
            d = abs(dx) + abs(dy + 5)
            if d <= 5:
                c.put(cx + dx, dy - 1, OUTLINE if d == 5 else (GEM_HI if dy < -5 and dx <= 0 else GEM if d > 2 else WHITE if d == 0 else (255, 150, 90)))


# ------------------------------------------------------------------ 상자 창 (Forms 상자 창 · 창고 · 쓰레기통 — 줄 1 ~ 6)

def form_page(rows):
    """2026-11-08 Forms 상자 창 · 상자 메뉴 (창고 · 쓰레기통) 바탕 (줄 rows = 1 ~ 6 — 바닐라 상자 창 자리 그대로): 위 판 (제목 줄 + 칸 rows 줄) ·
    가방 판. 칸 틀은 모든 칸에 (아이템이 어디든 놓임 — 진짜 상자인 창고 · 쓰레기통도 같은 그림). 제목 글자는 서버가 줄 글꼴로 (VanillaGui.containerTitle)"""
    c = Canvas()
    top_end = 21 + 18 * rows                 # 위 판 아래 끝 (6줄 = 129 — 메뉴와 같음)
    bag_top, bottom = top_end + 2, 112 + 18 * rows   # 가방 판 (6줄 = 131 ~ 220)
    c.rect(0, 0, MW - 1, bottom, VOID)
    gold_frame(c, 0, 0, MW - 1, top_end, PANEL)
    thin_frame(c, 3, 15, MW - 4, 18 + 18 * rows, PANEL_HI, edge=GOLD_LO, r=2, glow=(88, 16 + 9 * rows, 90, GLOW, 0.45))
    for r in range(rows):
        for col in range(9):
            slot_at(c, cell_x(col), 17 + 18 * r)
    gold_frame(c, 0, bag_top, MW - 1, bottom, PANEL)
    for k in range(3):
        for col in range(9):
            slot_at(c, cell_x(col), 30 + 18 * rows + 18 * k)
    for col in range(9):
        slot_at(c, cell_x(col), 88 + 18 * rows)
    c.rect(8, 85 + 18 * rows, MW - 9, 85 + 18 * rows, GOLD_LO)
    c.rect(8, 86 + 18 * rows, MW - 9, 86 + 18 * rows, GOLD_DK)
    ornament(c)
    return c.final(bottom + 1)


# ------------------------------------------------------------------ 홈

# 2026-12-24 고른 방향 (시안 Final-Menu): 줄 1 = 레벨 · 직업 · 경험치 막대 (글자 · 채움은 서버 — VanillaMenu) · 줄 2 ~ 4 = 큰 타일 넷 (2칸 × 3줄 —
# 큰 그림 위 · 이름 아래 · 아래 색 띠) · 칸 4 = 가운데 장식 · 줄 5 = 빠른 단추 (그림만)
TILES = [  # (칸 c0, 이름, 그림, 색 띠)
    (0, "장비", "t_equip", (63, 127, 140)),
    (2, "스킬", "t_skill", (224, 136, 58)),
    (5, "장터", "t_market", (192, 90, 102)),
    (7, "뽑기", "t_gacha", (154, 111, 208)),
]
QUICK_ROW = ["quest", "storage", "mount", "map", "relic", "tree", "cosmetic", "trash", "help"]  # 2026-12-21 칸 3: 탈것 고르기 → 세계 지도
# 경험치 막대 (줄 1 — 채움 글자 tree_xp 의 x · y · 너비 · 단계: VanillaGui.XP_X · XP_Y · XP_W · XP_STEPS 와 같게)
XP_X, XP_Y, XP_W, XP_STEPS = 110, 41, 36, 20


def menu_home():
    c = frame("home")
    fl = font("Galmuri11.ttf", 12)
    # 줄 1: 경험치 막대 홈 (검은 판 · 테)
    c.rect(XP_X - 2, XP_Y - 2, XP_X + XP_W + 1, XP_Y + 6, (52, 59, 82))
    c.rect(XP_X - 1, XP_Y - 1, XP_X + XP_W, XP_Y + 5, VOID)
    for (c0, name, ic, accent) in TILES:
        x0, y0 = cell_x(c0) + 1, cell_y(2) + 1
        x1, y1 = cell_x(c0 + 1) + 16, cell_y(4) + 16
        flat_button(c, x0, y0, x1, y1)
        c.rect(x0 + 1, y1 - 3, x1 - 1, y1 - 1, accent)
        c.rect(x0 + 1, y1 - 3, x1 - 1, y1 - 3, tuple(min(255, int(v * 1.25)) for v in accent))
        # 그림 24 + 사이 5 + 이름 (갈무리11 보통 · 그림자 1) 을 색 띠 위 칸 가운데에 (사용자 "장비 스킬 같은 글자들 위치나 글자 크기 … 이상함")
        dicon(c, ic, (x0 + x1 + 1) // 2 - 12, y0 + 5, scale=2)
        cx = (x0 + x1 + 1) // 2
        c.text(cx + 1, y0 + 34, name, fl, (8, 9, 14), center=True)
        c.text(cx, y0 + 33, name, fl, WHITE, center=True)
    # 가운데 세로 장식 (칸 4 · 줄 2 ~ 4) — 2026-12-27 가운데 (줄 3) 는 도감 단추 (물고기 그림 — VanillaDexPage)
    # 2026-12-27 줄 2 = 길라잡이 (이정표) · 줄 3 = 도감 (물고기) — 사이 · 아래는 금 줄
    xm = mid_x(4)
    for y in range(cell_y(2) + 3, cell_y(5) - 3):
        if cell_y(2) - 1 <= y <= cell_y(3) + 18:
            continue
        c.put(xm, y, GOLD_DK if (y // 2) % 2 else GOLD_LO)
    for (row, ic) in ((2, "path"), (3, "dex_fish")):
        x, y = cell_x(4), cell_y(row)
        flat_button(c, x + 1, y + 1, x + 16, y + 16, "gold")
        dicon(c, ic, x + 3, y + 3, mono=PANEL)
    # 빠른 단추 (줄 5 · 칸 0 ~ 8 — 그림만, 이름은 마우스를 올리면)
    for i, key in enumerate(QUICK_ROW):
        x, y = cell_x(i), cell_y(5)
        flat_button(c, x + 1, y + 1, x + 16, y + 16)
        dicon(c, "q_" + key, x + 3, y + 3)
    return c.final()


# ------------------------------------------------------------------ 꾸미기 전용 창 (2026-11-08 로드맵 3번 — 홈 빠른 단추 · /장식)
#
# 위 탭 없음 (뽑기 창처럼). 줄 0: 돌아가기 (0, 0) · 닫기 (0, 8) · 가운데 판. 줄 1: 칸 탭 다섯 (무기 · 머리 · 등 · 오라 · 칭호 — 가운데 칸 2 ~ 6,
# 그림은 Java 가 글자 cat_<칸> 으로 물들여 그림, 고른 탭은 tab_sel 빛). 줄 2 ~ 4: 그 칸의 장식 27칸 (가진 것 = 그림, 아직 = 어둡게,
# 입은 것 = 금 ring). 줄 5: 원래대로 · 미리보기 · 도움말. 아래 판: 진짜 가방 (비춤).
# 2026-11-11 갑옷 칸 탭 넷 (투구 · 갑옷 · 바지 · 신발 — 갑옷 스킨) 을 뺌 (사용자 "없애 갑옷 스킨과 모드 창의 숨기기 없애고").

COSMETIC_TABS = ["weapon", "head", "back", "aura", "title"]
# 첫 탭의 칸 (가운데로 — VanillaCosmeticPage.TAB0 과 같게)
COSMETIC_TAB0 = (9 - len(COSMETIC_TABS)) // 2


def cosmetic_tab_art(key):
    return art.GHOST["sword"] if key == "weapon" else art.COSMETIC[key]


def menu_cosmetic():
    c = frame(None, inv=True, tabs=False)
    # 줄 0: 돌아가기 · 가운데 판 · 닫기
    button(c, cell_x(0) + 1, cell_y(0) + 1, cell_x(0) + 16, cell_y(0) + 16, tint=(120, 104, 70))
    icon(c, art.QUICK["left"], cell_x(0) + 3, cell_y(0) + 3, CREAM)
    # 가운데 판 (칸 이름 · 금화 — Java 글자 줄 17)
    c.box(cell_x(1) + 1, cell_y(0) + 2, cell_x(7) + 16, cell_y(0) + 15, (16, 18, 38), edge=GOLD_DK, r=2, hi=(30, 34, 64))
    button(c, cell_x(8) + 1, cell_y(0) + 1, cell_x(8) + 16, cell_y(0) + 16, tint=(150, 50, 50))
    icon(c, art.QUICK["close"], cell_x(8) + 3, cell_y(0) + 3, GOLD_HI)
    # 줄 1: 칸 탭 (단추 판 — 그림은 Java 글자, 가운데 칸 COSMETIC_TAB0 부터)
    for col in range(COSMETIC_TAB0, COSMETIC_TAB0 + len(COSMETIC_TABS)):
        button(c, cell_x(col) + 1, cell_y(1) + 1, cell_x(col) + 16, cell_y(1) + 16, tint=(40, 44, 84))
    c.rect(8, cell_y(2) - 1, MW - 9, cell_y(2) - 1, GOLD_LO)
    # 줄 2 ~ 4: 장식 칸 (안쪽 판 + 칸 27)
    thin_frame(c, 4, cell_y(2) + 1, MW - 5, cell_y(4) + 18, (17, 19, 38), edge=GOLD_DK, r=2,
               glow=(MW / 2, cell_y(3) + 9, 70, GLOW, 0.5))
    for r in range(2, 5):
        for col in range(9):
            slot_at(c, cell_x(col), cell_y(r))
    # 줄 5: 단추 (원래대로 · 미리보기 · 도움말 — 갑옷은 늘 안 보여 숨기기 단추 없음, 사용자 "갑옷 아예 빼버려 안보이게를 기본으로 하자 보이게 하지 마")
    # 2026-11-13 + 내 모션 보기 (칸 7 — 켜면 Java 가 금 ring 을 그림)
    for (col, rows, tint) in ((0, art.QUICK["reset"], (110, 90, 60)), (6, art.COSMETIC["preview"], (50, 110, 130)), (7, art.COSMETIC["motion"], (60, 120, 80)),
                              (8, art.QUICK["help"], (50, 90, 150))):
        x, y = cell_x(col), cell_y(5)
        button(c, x + 1, y + 1, x + 16, y + 16, tint=tint)
        icon(c, rows, x + 3, y + 3, GOLD_HI)
    return c.final()


# ------------------------------------------------------------------ 스탯 (기둥 넷 — 칸 1 · 3 · 5 · 7)

STATS = [("힘", (226, 92, 84)), ("민첩", (96, 206, 112)), ("체력", (236, 120, 170)), ("마력", (96, 150, 240))]


def menu_stats():
    c = frame("stats")
    f9 = font("Galmuri9.ttf", 10)
    for i, (name, col) in enumerate(STATS):
        cc = 1 + 2 * i
        x0, x1 = mid_x(cc) - 15, mid_x(cc) + 14
        y0, y1 = cell_y(1) + 2, cell_y(4) + 15
        thin_frame(c, x0, y0, x1, y1, (22, 24, 46), edge=GOLD_LO, r=3, glow=(mid_x(cc), mid_y(2), 18, col, 0.35))
        # 머리 띠 (스탯 색 — 이름은 마우스를 올리면)
        band = tuple(int(v * 0.55) for v in col)
        c.rect(x0 + 1, y0 + 1, x1 - 1, y0 + 5, band)
        c.rect(x0 + 1, y0 + 6, x1 - 1, y0 + 6, tuple(int(v * 0.8) for v in col))
        # 그림 받침 (줄 2)
        socket(c, cc, 2, color=tuple(int(v * 0.85) for v in col))
        # 값 받침 (줄 3 위 — 숫자 글꼴 d 68: y 74 ~ 80) · 효과 (d 78: y 84 ~ 90)
        c.rect(x0 + 3, 72, x1 - 3, 82, (14, 15, 28))
        c.rect(x0 + 3, 82, x1 - 3, 82, GOLD_DK)
        # 아래 + 표시
        px, py = mid_x(cc), y1 - 9
        for k in range(-2, 3):
            c.put(px + k, py, GOLD_MID)
            c.put(px, py + k, GOLD_MID)
    # 가운데 아래로 흐르는 점선 + 화살표 → 스탯 트리 단추
    xm = mid_x(4)
    dotted_v(c, xm, cell_y(1) + 6, cell_y(4) + 8, GOLD_LO)
    arrow = ["#######", ".#####.", "..###..", "...#..."]
    icon(c, arrow, xm - 3, cell_y(4) + 10, GOLD)
    # 스탯 트리 단추 (줄 5 · 칸 4 — 그림만)
    button(c, cell_x(4) + 1, cell_y(5) + 1, cell_x(4) + 16, cell_y(5) + 16, tint=(40, 110, 90))
    icon(c, art.QUICK["tree"], cell_x(4) + 3, cell_y(5) + 3, GOLD_HI)
    return c.final()


# ------------------------------------------------------------------ 장비 (가운데 사람 · 왼쪽 갑옷 · 오른쪽 아티팩트 · 아래 손)

def figure(c, cx, top):
    """사람 그림 (앞모습 — 어두운 몸 + 금 테두리 빛)"""
    body = np.zeros((70, 40), dtype=bool)

    def ellipse(x0, y0, x1, y1):
        cxx, cyy, rx, ry = (x0 + x1) / 2, (y0 + y1) / 2, (x1 - x0) / 2, (y1 - y0) / 2
        for y in range(int(y0), int(y1) + 1):
            for x in range(int(x0), int(x1) + 1):
                if ((x + 0.5 - cxx) / rx) ** 2 + ((y + 0.5 - cyy) / ry) ** 2 <= 1 and 0 <= y < 70 and 0 <= x < 40:
                    body[y, x] = True

    def poly(pts):
        from matplotlib.path import Path  # noqa
        p = Path(pts)
        for y in range(70):
            for x in range(40):
                if p.contains_point((x + 0.5, y + 0.5)):
                    body[y, x] = True

    ellipse(14, 0, 26, 12)                       # 머리
    poly([(17, 11), (23, 11), (23, 15), (17, 15)])  # 목
    poly([(8, 15), (32, 15), (29, 38), (11, 38)])    # 몸
    poly([(8, 15), (11, 17), (6, 38), (3, 37)])      # 왼팔
    poly([(32, 15), (29, 17), (34, 38), (37, 37)])   # 오른팔
    ellipse(2, 36, 7, 41)                        # 왼손
    ellipse(33, 36, 38, 41)                      # 오른손
    poly([(11, 37), (19, 37), (18, 66), (12, 66)])   # 왼다리
    poly([(21, 37), (29, 37), (28, 66), (22, 66)])   # 오른다리
    poly([(10, 64), (19, 64), (19, 69), (9, 69)])    # 왼발
    poly([(21, 64), (30, 64), (31, 69), (21, 69)])   # 오른발
    x0 = cx - 20
    for y in range(70):
        for x in range(40):
            if not body[y, x]:
                continue
            on_edge = (x == 0 or not body[y, x - 1]) or (x == 39 or not body[y, x + 1]) or (y == 0 or not body[y - 1, x]) or (y == 69 or not body[y + 1, x])
            if on_edge:
                c.put(x0 + x, top + y, GOLD if x < 20 else GOLD_MID)
            else:
                shade = 1 - abs(x - 19.5) / 24
                c.put(x0 + x, top + y, (int(40 + 28 * shade), int(46 + 30 * shade), int(84 + 48 * shade)))


EQUIP_ARMOR = ["helmet", "chest", "legs", "boots"]
ART_GHOSTS = ["ghost_ring", "ghost_ring", "ghost_necklace", "ghost_earring", "ghost_bracelet"]


def menu_equip():
    c = frame("equip")
    cx = mid_x(4)
    glow(c, cx, 70, 46, GLOW, 0.8)
    # 받침 (발 아래 금 타원)
    for y in range(102, 110):
        for x in range(cx - 26, cx + 27):
            d = ((x + 0.5 - cx) / 26) ** 2 + ((y + 0.5 - 106) / 4) ** 2
            if 0.62 <= d <= 1.0:
                c.put(x, y, GOLD_LO if y > 105 else GOLD_MID)
    figure(c, cx, 36)
    # 왼쪽 갑옷 (칸 0 · 줄 1 ~ 4) — 점선으로 몸까지
    body_x = [cx - 7, cx - 12, cx - 6, cx - 6]
    body_y = [42, 62, 84, 101]
    for i, key in enumerate(EQUIP_ARMOR):
        r = 1 + i
        slot(c, 0, r)
        icon(c, art.GHOST[key], cell_x(0) + 3, cell_y(r) + 3, (54, 58, 92))
        y = mid_y(r)
        dotted_h(c, cell_x(1), body_x[i] - 3, y, GOLD_DK)
        if body_y[i] != y:
            dotted_v(c, body_x[i] - 3, y, body_y[i], GOLD_DK)
        c.put(body_x[i] - 2, body_y[i], GOLD)
    # 오른쪽 아티팩트 (칸 8 · 줄 1 ~ 5) — 강화 +N 은 칸 왼쪽 (칸 7)
    for i, g in enumerate(ART_GHOSTS):
        r = 1 + i
        slot(c, 8, r)
        c.paste(sprite("artifact/" + g + ".png"), cell_x(8) + 1, cell_y(r) + 1, tint=(120, 110, 170), alpha=0.45)
        y = mid_y(r)
        if r <= 4:
            dotted_h(c, cx + 14, cell_x(7) + 2, y, GOLD_DK)  # 칸 7 오른쪽은 강화 +N 자리
    # 아래 손 (줄 5 · 칸 3 = 무기, 칸 5 = 왼손) · 정보 단추 (칸 0)
    for col, key in ((3, "sword"), (5, "shield")):
        slot(c, col, 5)
        icon(c, art.GHOST[key], cell_x(col) + 3, cell_y(5) + 3, (54, 58, 92))
    button(c, cell_x(0) + 1, cell_y(5) + 1, cell_x(0) + 16, cell_y(5) + 16, tint=(60, 120, 80))
    icon(c, art.QUICK["info"], cell_x(0) + 3, cell_y(5) + 3, GOLD_HI)
    return c.final()


# ------------------------------------------------------------------ 스킬 장착 (숫자 키 모양)

def keycap(c, col, row, tint=None):
    x, y = cell_x(col), cell_y(row)
    fill = (40, 44, 78) if not tint else tint
    c.rect(x, y, x + 17, y + 17, OUTLINE)
    c.rect(x + 1, y + 1, x + 16, y + 16, tuple(int(v * 0.6) for v in fill))
    c.rect(x + 1, y + 1, x + 16, y + 14, fill)
    c.rect(x + 2, y + 1, x + 15, y + 1, tuple(min(255, int(v * 1.6) + 10) for v in fill))
    c.rect(x + 1, y + 2, x + 1, y + 13, tuple(min(255, int(v * 1.3) + 6) for v in fill))


def menu_skills():
    """2026-11-18 축복의 길 (스킬 키 여섯 — SkillKeys): 룬 줄 (줄 1 · 칸 0 ~ 5 — 아래 숫자 1 ~ 6: 룬 칸 SkillBar.SIZE 6 — 2026-12-28 사용자
    "룬칸 6칸인데 8칸까지 착용되는거 처럼 보임" → 아래 스킬 키 여섯과 같은 칸 0 ~ 5) · 빼기 (칸 8 — 아래 화살표),
    스킬 키 줄 (줄 3 · 칸 0 ~ 5 — 아래 키 이름 우 · ⇧우 · ⇧좌 · ⇧⇧ · Q · ⇧Q, Shift 와 함께인 키는 금빛) · 도움말 (칸 8),
    가진 스킬 줄 (줄 5 · 칸 0 ~ 8 — 직업 스킬 다섯 + 연 공용 스킬, 위에 가는 줄). 글자 없음 (사용자 "글자를 최대한 줄여서" — 이름 · 쓰는 법은 칸 설명)"""
    c = frame("skills")
    f7 = font("Galmuri7.ttf", 8)
    for i in range(RUNE_SLOTS):
        keycap(c, i, 1, tint=(34, 58, 74))
        c.text(mid_x(i) - 1, cell_y(2), str(i + 1), f7, (150, 220, 230), center=True)
    # 빼기 (가방으로 — 아래 화살표: 바로 위 닫기 X 와 헷갈리지 않게)
    button(c, cell_x(8) + 1, cell_y(1) + 1, cell_x(8) + 16, cell_y(1) + 16, tint=(120, 70, 50))
    icon(c, art.QUICK["down"], cell_x(8) + 3, cell_y(1) + 3, GOLD_HI)
    for i, label in enumerate(SKILL_KEY_LABELS):
        shift = label.startswith("⇧")
        keycap(c, i, 3, tint=(84, 64, 34) if shift else (70, 40, 80))
        c.text(mid_x(i), cell_y(4), label, f7, (255, 204, 90) if shift else (230, 170, 240), center=True)
    button(c, cell_x(8) + 1, cell_y(3) + 1, cell_x(8) + 16, cell_y(3) + 16, tint=(50, 90, 150))
    icon(c, art.QUICK["help"], cell_x(8) + 3, cell_y(3) + 3, GOLD_HI)
    # 가진 스킬 줄 (줄 5): 위 가는 줄 · 칸 아홉
    c.rect(cell_x(0) + 2, cell_y(5) - 4, cell_x(8) + 15, cell_y(5) - 4, (70, 52, 90))
    for i in range(9):
        slot(c, i, 5)
    return c.final()


# 룬 칸 수 (SkillBar.SIZE)
RUNE_SLOTS = 6

# 스킬 키 여섯 이름 (SkillKeys.Key 차례 — 우클릭 · Shift + 우클릭 · Shift + 좌클릭 · Shift 두 번 · Q · Shift + Q)
SKILL_KEY_LABELS = ["우", "⇧우", "⇧좌", "⇧⇧", "Q", "⇧Q"]


# ------------------------------------------------------------------ 스탯 트리 (3판 — 2026-11-08 사용자 그림: 위 = 갈라지는 나무, 아래 = 방향 키 · 탭)
#
# 위 판 (줄 1 ~ 5): 나무 판 (칸 · 선은 글자 — rpg:gt<줄> 글꼴, 색을 입혀 그림: 열린 길 = 스탯 색, 고를 수 있음 = 금, 닫힘 = 어둡게).
#   나무 = 세로 19줄 (단계 i 는 줄 2i, 사이 줄 = 선), 가운데 칸 4 · 갈래 칸 2 / 6. 보이는 곳은 5줄 (방향 키 ↑↓ 로 2줄씩).
# 아래 판 (가방 자리 — 줄 6 ~ 9): 설명 카드 (칸 0 ~ 5 · 줄 6 ~ 8 — 그림 칸 + 글 세 줄) · 방향 키 (칸 6 ~ 8 · 줄 6 ~ 7) ·
#   탭 막대 (줄 9 · 칸 2 ~ 6 = 힘 · 민첩 · 체력 · 마력 · 합계, 아래 세모) · 도움말 (칸 0) · 초기화 (칸 8). 창 밑에 "[ 힘 스탯 트리 ]".

TREE_BOARD = (17, 19, 36)
TREE_LINE_X = 8   # 선 두께 2px: 칸 안 x 8 ~ 9 (세로) · y 8 ~ 9 (가로)
TAB_COLS = [2, 3, 4, 5, 6]


def tree_board(c, x0, y0, x1, y1):
    """나무 판: 어두운 남색 + 안쪽 가는 테 + 모서리 금 꺾쇠, 위 · 아래 가장자리는 그늘 (더 있음 — 방향 키로 내림)"""
    thin_frame(c, x0, y0, x1, y1, TREE_BOARD, edge=GOLD_LO, r=2)
    glow(c, (x0 + x1) / 2, y0 + 30, 70, (34, 40, 78), 0.55, box=(x0 + 1, y0 + 1, x1 - 1, y1 - 1))
    ix0, iy0, ix1, iy1 = x0 + 2, y0 + 2, x1 - 2, y1 - 2
    for x in range(ix0, ix1 + 1):
        c.put(x, iy0, (38, 42, 78))
        c.put(x, iy1, (38, 42, 78))
    for y in range(iy0, iy1 + 1):
        c.put(ix0, y, (38, 42, 78))
        c.put(ix1, y, (38, 42, 78))
    for (cx, cy, dx, dy) in ((ix0, iy0, 1, 1), (ix1, iy0, -1, 1), (ix0, iy1, 1, -1), (ix1, iy1, -1, -1)):
        for k in range(5):
            c.put(cx + dx * k, cy, GOLD_MID)
            c.put(cx, cy + dy * k, GOLD_MID)
        c.put(cx + dx, cy + dy, GOLD_HI)
    for k in range(5):  # 위 · 아래 그늘
        a = (5 - k) / 7
        for x in range(ix0 + 1, ix1):
            c.blend(x, iy0 + 1 + k, (6, 6, 12), a)
            c.blend(x, iy1 - 1 - k, (6, 6, 12), a)


def dpad_key(c, col, row, arrow):
    """방향 키 (어두운 키 + 금 화살표)"""
    keycap(c, col, row, tint=(44, 48, 86))
    icon(c, art.QUICK[arrow], cell_x(col) + 3, cell_y(row) + 2, GOLD_HI)


def menu_tree():
    c = frame("stats", inv=False, tb=31, merge=TREE_BOARD)
    # 위: 나무 판 (줄 1 ~ 5 전체 — 칸 테 (칸 틀 2px 바깥) 가 판 안에 들게 위 31 · 아래 127) · 오른쪽 끝 스크롤 홈 (x 168 ~ 170 — 손잡이는 글자 rpg:gtx)
    tree_board(c, 3, 31, MW - 4, 127)
    c.rect(168, 38, 170, 123, (10, 11, 20))
    # 아래: 방향 키 (가운데 — 칸 3 ~ 5 · 줄 6 ~ 7: 받침 십자 + 키 넷, 사용자 그림처럼). 설명 카드는 없음 (사용자 "글자를 최대한 줄여서 …
    # 마우스 커서를 올리면 설명" — 칸의 설명 상자)
    base = (13, 14, 26)
    c.box(cell_x(4) - 2, cell_y(6) - 2, cell_x(4) + 19, cell_y(7) + 19, base, edge=GOLD_DK, r=3)
    c.box(cell_x(3) - 2, cell_y(7) - 2, cell_x(5) + 19, cell_y(7) + 19, base, edge=GOLD_DK, r=3)
    c.rect(cell_x(4) - 1, cell_y(7) - 2, cell_x(4) + 18, cell_y(7) - 1, base)
    dpad_key(c, 4, 6, "up")
    dpad_key(c, 3, 7, "left")
    dpad_key(c, 4, 7, "down")
    dpad_key(c, 5, 7, "right")
    # 양옆 장식 (가는 금 줄 · 보석)
    for (x0, x1) in ((10, cell_x(3) - 8), (cell_x(6) + 8, MW - 11)):
        c.rect(x0, mid_y(7), x1, mid_y(7), GOLD_DK)
        gem(c, (x0 + x1) // 2 - 1, mid_y(7) - 1)
    # 탭 막대 (줄 9 · 칸 2 ~ 6) · 아래 세모 (y 215 ~ 217 — 고른 탭은 글자로 밝게)
    bx0, bx1 = cell_x(2) - 2, cell_x(6) + 19
    c.box(bx0, cell_y(9) - 2, bx1, cell_y(9) + 19, (13, 14, 26), edge=GOLD_LO, r=3)
    for i, col in enumerate(TAB_COLS):
        x, y = cell_x(col), cell_y(9)
        c.rect(x + 1, y + 1, x + 16, y + 16, (24, 26, 46))
        c.rect(x + 1, y + 1, x + 16, y + 1, (40, 44, 76))
        if i:
            c.rect(x, y + 3, x, y + 14, GOLD_DK)
        mx = mid_x(col)
        for dy, w in ((0, 0), (1, 1), (2, 2)):
            for dx in range(-w, w + 1):
                c.put(mx + dx, 215 + dy, (52, 56, 92))
    # 도움말 (칸 0 · 줄 9) · 초기화 (칸 8 · 줄 9)
    button(c, cell_x(0) + 1, cell_y(9) + 1, cell_x(0) + 16, cell_y(9) + 16, tint=(50, 90, 150))
    icon(c, art.QUICK["help"], cell_x(0) + 3, cell_y(9) + 3, GOLD_HI)
    button(c, cell_x(8) + 1, cell_y(9) + 1, cell_x(8) + 16, cell_y(9) + 16, tint=(150, 50, 50))
    icon(c, art.QUICK["reset"], cell_x(8) + 3, cell_y(9) + 3, GOLD_HI)
    return c.final()


# ------------------------------------------------------------------ 나무 · 목록 글자 (칸 선 · 칸 테 · 탭 빛 · 세모 · 스크롤 손잡이 · 고른 목록 테)
#
# 흰색 (밝기만) 으로 그려 글자 색으로 물들임. 선 조각 (18 × 18 — 칸 틀 자리에 그대로): 위 · 아래 · 왼 · 오른 반쪽, 테두리 (검정 — 먼저) 와
# 속 (물들임 — 나중) 따로 → 어떤 갈림이든 반쪽들을 겹쳐 그림. 칸 테 (22 × 22 — 칸 틀보다 2px 바깥).

TREE_GLYPHS = {}   # 이름 → (글자, 파일, 칸 너비, 칸 높이)


def _line_img(part, outline):
    im = Image.new("RGBA", (18, 18), (0, 0, 0, 0))
    px = im.load()
    a, b = TREE_LINE_X, TREE_LINE_X + 1
    if part in ("up", "down"):
        ys = range(0, b + 1) if part == "up" else range(a, 18)
        for y in ys:
            if outline:
                px[a - 1, y] = (8, 8, 14, 255)
                px[b + 1, y] = (8, 8, 14, 255)
            else:
                px[a, y] = (255, 255, 255, 255)
                px[b, y] = (200, 200, 208, 255)
    else:
        xs = range(0, b + 1) if part == "left" else range(a, 18)
        for x in xs:
            if outline:
                px[x, a - 1] = (8, 8, 14, 255)
                px[x, b + 1] = (8, 8, 14, 255)
            else:
                px[x, a] = (255, 255, 255, 255)
                px[x, b] = (196, 196, 204, 255)
    return im


def _tab_sel_img():
    im = Image.new("RGBA", (18, 18), (0, 0, 0, 0))
    m = rounded(16, 16, 2)
    for y in range(16):
        for x in range(16):
            if m[y, x]:
                v = 255 if y < 13 else 190
                im.putpixel((x + 1, y + 1), (v, v, v, 255))
    for x in range(3, 15):
        im.putpixel((x, 2), (255, 255, 255, 255))
    return im


def _node_frame_img(sel):
    """칸 테 22 × 22 (칸 틀 위 왼쪽 2px 바깥부터): 검은 테 · 2px 띠 (위 · 왼쪽 밝게) · 안 어둡게 (그림 16 × 16 자리 3 ~ 18)"""
    im = Image.new("RGBA", (22, 22), (0, 0, 0, 0))
    m0 = rounded(22, 22, 3)
    m1 = erode(m0)
    m2 = erode(m1)
    m3 = erode(m2)
    for y in range(22):
        for x in range(22):
            if not m0[y, x]:
                continue
            if not m1[y, x]:
                col = (8, 8, 14)
            elif not m3[y, x]:
                light = x + y < 22
                col = (255, 255, 255) if light else (176, 176, 186)
            else:
                col = (30, 32, 52)
            im.putpixel((x, y), col + (255,))
    for x in range(4, 18):
        im.putpixel((x, 3), (90, 92, 120, 255))
    if sel:  # 고른 칸: 띠 바깥 모서리 반짝 + 안쪽 1px 띠
        for y in range(3, 19):
            for x in range(3, 19):
                if x in (3, 18) or y in (3, 18):
                    im.putpixel((x, y), (236, 236, 240, 255))
    return im


def _cat_img(key):
    """꾸미기 창 칸 탭 그림 (18 × 18 — 칸 틀 자리, 12 × 12 흰 그림을 가운데 (3, 3) 에 — 글자 색으로 물들임)"""
    im = Image.new("RGBA", (18, 18), (0, 0, 0, 0))
    im.alpha_composite(art.art(cosmetic_tab_art(key), one=(255, 255, 255)), (3, 3))
    return im


def _ring_img():
    """칸 틀 자리 18 × 18 의 1px 테 (등급 색으로 물들임) + 안쪽 모서리 빛"""
    im = Image.new("RGBA", (18, 18), (0, 0, 0, 0))
    for k in range(18):
        for (x, y) in ((k, 0), (k, 17), (0, k), (17, k)):
            im.putpixel((x, y), (255, 255, 255, 255))
    for k in range(1, 5):
        for (x, y) in ((k, 1), (1, k), (16 - k + 1, 16), (16, 16 - k + 1)):
            im.putpixel((x, y), (150, 150, 160, 255))
    return im


def _tri_img():
    im = Image.new("RGBA", (6, 4), (0, 0, 0, 0))
    for dy, w in ((0, 0), (1, 1), (2, 2)):
        for dx in range(-w, w + 1):
            im.putpixel((2 + dx, dy), (255, 255, 255, 255))
    return im


THUMB_H, THUMB_STEPS, TREE_ROWS, VIEW_ROWS = 86, 8, 19, 5


def _thumb_imgs():
    out = []
    ln = max(8, round(THUMB_H * VIEW_ROWS / TREE_ROWS))
    for k in range(THUMB_STEPS):
        im = Image.new("RGBA", (3, THUMB_H), (0, 0, 0, 0))
        y0 = round((THUMB_H - ln) * k / (THUMB_STEPS - 1))
        for y in range(y0, y0 + ln):
            for x in range(3):
                end = y in (y0, y0 + ln - 1)
                if end and x != 1:
                    continue
                im.putpixel((x, y), (255, 255, 255, 255) if x < 2 else (180, 180, 190, 255))
        out.append(im)
    return out


def _bar_imgs():
    """천장 막대 채움 (0 ~ BAR_STEPS 칸 — 흰색 위 밝게 · 아래 어둡게, 금으로 물들임)"""
    w = BAR_X1 - BAR_X0 - 1
    out = []
    for k in range(BAR_STEPS + 1):
        im = Image.new("RGBA", (w, 5), (0, 0, 0, 0))
        n = round(w * k / BAR_STEPS)
        for x in range(n):
            for y in range(5):
                v = 255 if y < 2 else (215 if y < 4 else 160)
                im.putpixel((x, y), (v, v, v, 255))
        if k == 0:
            im.putpixel((0, 0), (0, 0, 0, 1))  # 빈 글자도 너비가 있게 (거의 투명)
        out.append(im)
    return out


def _plate_img():
    """뽑기 목록의 고른 줄 테 (칸 6 ~ 8 · 56 × 20 — 칸 틀 1px 바깥)"""
    im = Image.new("RGBA", (56, 20), (0, 0, 0, 0))
    m0 = rounded(56, 20, 3)
    m1 = erode(m0)
    m2 = erode(m1)
    for y in range(20):
        for x in range(56):
            if m0[y, x] and not m2[y, x]:
                outer = not m1[y, x]
                im.putpixel((x, y), ((255, 255, 255) if outer else (200, 200, 210)) + (255,))
    return im


def _row_sel_img():
    """2026-12-23 퀘스트 창 고른 줄 테 (칸 0 ~ 8 · 164 × 20 — 칸 틀 1px 바깥): 바깥 줄 밝게 · 안 줄 조금 어둡게 (색은 서버가 물들임)"""
    im = Image.new("RGBA", (164, 20), (0, 0, 0, 0))
    m0 = rounded(164, 20, 3)
    m1 = erode(m0)
    m2 = erode(m1)
    for y in range(20):
        for x in range(164):
            if m0[y, x] and not m2[y, x]:
                outer = not m1[y, x]
                im.putpixel((x, y), ((255, 255, 255) if outer else (196, 196, 206)) + (255,))
    # 왼쪽 · 오른쪽 끝 반짝 (작은 마름모)
    for cx in (2, 161):
        for dx, dy in ((0, -2), (-1, -1), (0, -1), (1, -1), (-1, 0), (0, 0), (1, 0), (-1, 1), (0, 1), (1, 1), (0, 2)):
            im.putpixel((cx + dx, 10 + dy), (255, 255, 255, 255))
    return im


def adv(im, scale=1.0):
    """마인크래프트 비트맵 글자 너비: (int)(0.5 + 오른쪽 끝 (+1) × 크기) + 1"""
    a = np.array(im)[:, :, 3]
    cols = np.where(a.any(axis=0))[0]
    w = 0 if len(cols) == 0 else int(cols[-1]) + 1
    return int(0.5 + w * scale) + 1


def _xp_imgs():
    """경험치 막대 채움 (0 ~ XP_STEPS 칸 — 흰색 위 밝게 · 아래 어둡게)"""
    out = []
    for k in range(XP_STEPS + 1):
        im = Image.new("RGBA", (XP_W, 5), (0, 0, 0, 0))
        n = round(XP_W * k / XP_STEPS)
        for x in range(n):
            for y in range(5):
                v = 255 if y < 1 else (205 if y < 4 else 150)
                im.putpixel((x, y), (v, v, v, 255))
        if k == 0:
            im.putpixel((0, 0), (0, 0, 0, 1))  # 빈 글자도 너비가 있게 (거의 투명)
        out.append(im)
    return out


def tree_sheets(out_dir):
    """글자판 파일들 + tree_glyphs.json ({이름: [글자, 너비]} · 파일마다 글자 차례) — VanillaPack 이 글꼴 rpg:gt<줄> · rpg:gtx 로"""
    files = {
        "tree_cells": [("up_o", _line_img("up", True)), ("down_o", _line_img("down", True)), ("left_o", _line_img("left", True)),
                       ("right_o", _line_img("right", True)), ("up", _line_img("up", False)), ("down", _line_img("down", False)),
                       ("left", _line_img("left", False)), ("right", _line_img("right", False)), ("tab_sel", _tab_sel_img()),
                       ("ring", _ring_img())] + [("cat_" + k, _cat_img(k)) for k in COSMETIC_TABS],
        "tree_frames": [("frame", _node_frame_img(False)), ("frame_sel", _node_frame_img(True))],
        "tree_plate": [("plate", _plate_img())],
        "tree_rowsel": [("row_sel", _row_sel_img())],
        "tree_tri": [("tri", _tri_img())],
        "tree_thumb": [("thumb%d" % k, im) for k, im in enumerate(_thumb_imgs())],
        "tree_bar": [("bar%d" % k, im) for k, im in enumerate(_bar_imgs())],
        # 2026-12-24 의뢰 게시판 종이 (52 × 52 — 줄 글꼴 rpg:gt<r>, 칸 틀 1px 바깥)
        "tree_note": note_glyphs(),
        # 2026-12-24 (2) 메뉴 홈 경험치 막대 채움 (XP_W × 5 — 글꼴 rpg:gtx, y XP_Y · 초록으로 물들임)
        "tree_xp": [("xp%d" % k, im) for k, im in enumerate(_xp_imgs())],
    }
    meta = {"glyphs": {}, "files": {}}
    code = 0xE200
    for fname, items in files.items():
        w, h = items[0][1].size
        sheet = Image.new("RGBA", (w * len(items), h), (0, 0, 0, 0))
        chars = ""
        for i, (name, im) in enumerate(items):
            sheet.paste(im, (i * w, 0))
            ch = chr(code)
            code += 1
            chars += ch
            meta["glyphs"][name] = [ch, adv(im)]
        sheet.save(os.path.join(out_dir, fname + ".png"))
        meta["files"][fname] = {"chars": chars, "w": w, "h": h}
    json.dump(meta, open(os.path.join(out_dir, "tree_glyphs.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    return meta


# ------------------------------------------------------------------ 룬 뽑기 전용 창 (4판 — 2026-11-08 사용자 그림 · "뽑기 전용 인터페이스로 넘어가고
# 뽑기만 할 수 있는 창 … 위에 바 있는게 거슬림" · "글자를 최대한 줄여서 … 마우스 커서를 올리면 설명")
#
# 위 탭 없음. 위 판: 진열판 (칸 0 ~ 7 · 줄 0 ~ 3 — 가운데 큰 룬 (rpg:vbig — 칸 (1, 3) 에서 오른쪽 · 아래 9px = 진열판 가운데) + 마법진 · 받침,
#   왼쪽 위 (0, 0) 돌아가기 · 오른쪽 위 (0, 7) 정보), 줄 4 = 뽑기 단추 둘 (칸 1 ~ 2 · 5 ~ 6 — 뽑기권 그림 칸 + ×1 / ×10),
#   줄 5 = 천장 막대 (채움은 글자 rpg:gtx bar<k>) + 선물 (5, 7), 목록 (칸 8 · 줄 0 ~ 3 — 한정 · 일반 · 고급 · 스탯), (4, 8) 기록 · (5, 8) 도움말.
# 아래 판: 진짜 가방 (비춤). 확인 창 (menu_gacha_confirm): 이 창을 어둡게 + 가운데 창 (제목 · 뽑기권 칸 (3, 3) + ×N · 네 / 아니요 (줄 5)).

SHOW_X0, SHOW_X1, SHOW_Y0, SHOW_Y1 = 4, 150, 15, 88
SHOW_CX, SHOW_CY = 78.5, 52.5
BAR_X0, BAR_X1, BAR_Y = 10, 128, 112      # 천장 막대 홈 (안쪽 채움 x 11 ~ 127 · y 113 ~ 117)
BAR_STEPS = 20


def magic_circle(c, cx, cy, r, col=GOLD, mid=GOLD_MID, lo=GOLD_LO, hi=GOLD_HI, a=1.0):
    ring(c, cx, cy, r - 1.2, r, col, 1.0 * a)
    ring(c, cx, cy, r - 4.5, r - 3.6, mid, 0.9 * a)
    ring(c, cx, cy, r * 0.55 - 0.6, r * 0.55 + 0.4, lo, 0.8 * a)
    for k in range(6):  # 육각별
        a0 = math.pi / 2 + k * math.pi / 3
        a1 = a0 + 2 * math.pi / 3
        x0, y0 = cx + (r - 4) * math.cos(a0), cy - (r - 4) * math.sin(a0)
        x1, y1 = cx + (r - 4) * math.cos(a1), cy - (r - 4) * math.sin(a1)
        n = int(max(abs(x1 - x0), abs(y1 - y0)))
        for t in range(n + 1):
            c.blend(int(x0 + (x1 - x0) * t / n), int(y0 + (y1 - y0) * t / n), mid, 0.75 * a)
    for k in range(16):  # 룬 점
        ang = k * math.pi / 8
        c.blend(int(cx + (r - 2.4) * math.cos(ang)), int(cy + (r - 2.4) * math.sin(ang)), hi, 0.9 * a)


def gacha_page(c):
    # 진열판 (칸 0 ~ 7 · 줄 0 ~ 3): 금 테 · 어두운 안 · 안쪽 가는 테 (사용자 그림처럼) · 빛 · 마법진 · 받침 · 별
    thin_frame(c, SHOW_X0, SHOW_Y0, SHOW_X1, SHOW_Y1, (14, 14, 30), edge=GOLD_MID, r=3)
    glow(c, SHOW_CX, SHOW_CY, 64, (92, 52, 140), 0.8, box=(SHOW_X0 + 1, SHOW_Y0 + 1, SHOW_X1 - 1, SHOW_Y1 - 1))
    ix0, iy0, ix1, iy1 = SHOW_X0 + 4, SHOW_Y0 + 4, SHOW_X1 - 4, SHOW_Y1 - 4
    for x in range(ix0 + 3, ix1 - 2):
        c.blend(x, iy0, (120, 130, 200), 0.35)
        c.blend(x, iy1, (120, 130, 200), 0.35)
    for y in range(iy0 + 3, iy1 - 2):
        c.blend(ix0, y, (120, 130, 200), 0.35)
        c.blend(ix1, y, (120, 130, 200), 0.35)
    magic_circle(c, SHOW_CX, SHOW_CY + 1, 30, col=(150, 110, 210), mid=(110, 76, 170), lo=(80, 56, 130), hi=(220, 190, 255), a=0.55)
    for y in range(SHOW_Y1 - 16, SHOW_Y1 - 8):
        for x in range(int(SHOW_CX) - 30, int(SHOW_CX) + 32):
            d = ((x + 0.5 - SHOW_CX) / 30) ** 2 + ((y + 0.5 - (SHOW_Y1 - 12)) / 3.6) ** 2
            if 0.55 <= d <= 1.0:
                c.put(x, y, GOLD_LO if y > SHOW_Y1 - 12 else GOLD_MID)
    for (sx, sy, big) in ((30, 34, True), (40, 74, False), (126, 38, True), (118, 76, False), (52, 28, False), (106, 27, False)):
        c.blend(sx, sy, (230, 210, 255), 0.9)
        if big:
            for (dx, dy) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                c.blend(sx + dx, sy + dy, (170, 140, 230), 0.6)
    # 돌아가기 (0, 0) · 정보 (0, 7) — 진열판 모서리
    button(c, cell_x(0) + 1, cell_y(0) + 1, cell_x(0) + 16, cell_y(0) + 16, tint=(120, 104, 70))
    icon(c, art.QUICK["left"], cell_x(0) + 3, cell_y(0) + 3, CREAM)
    button(c, cell_x(7) + 1, cell_y(0) + 1, cell_x(7) + 16, cell_y(0) + 16, tint=(60, 90, 150))
    icon(c, art.QUICK["info"], cell_x(7) + 3, cell_y(0) + 3, GOLD_HI)
    # 뽑기 단추 (줄 4 · 칸 1 ~ 2 · 칸 5 ~ 6): 단추 + 왼쪽 뽑기권 그림 칸 (글자 ×1 · ×10 은 Java — 숫자 글꼴)
    for (c0, tint) in ((1, (96, 64, 160)), (5, (190, 120, 40))):
        x0, x1 = cell_x(c0), cell_x(c0 + 1) + 17
        button(c, x0, cell_y(4) + 1, x1, cell_y(4) + 16, tint=tint)
        slot_at(c, cell_x(c0), cell_y(4))
    # 천장 막대 (줄 5): 홈 + 눈금 (10칸마다) · 선물 칸 (5, 7)
    c.box(BAR_X0 - 1, BAR_Y - 1, BAR_X1 + 1, BAR_Y + 7, (8, 8, 16), edge=GOLD_LO, r=2)
    for k in range(1, 10):
        x = BAR_X0 + 1 + round((BAR_X1 - BAR_X0 - 2) * k / 10)
        c.put(x, BAR_Y + 6, GOLD_DK)
    slot_at(c, cell_x(7), cell_y(5))
    # 목록 (칸 8 · 줄 0 ~ 3 — 기둥 판 + 받침 칸) · 기록 (4, 8) · 도움말 (5, 8)
    c.box(cell_x(8) - 2, SHOW_Y0, cell_x(8) + 19, SHOW_Y1, (16, 18, 40), edge=GOLD_LO, r=3, hi=(30, 34, 66))
    for r in range(4):
        slot_at(c, cell_x(8), cell_y(r))
        c.rect(cell_x(8) + 3, cell_y(r) + 17, cell_x(8) + 14, cell_y(r) + 17, GOLD_DK)
    for (r, key, tint) in ((4, "history", (90, 70, 130)), (5, "help", (50, 90, 150))):
        button(c, cell_x(8) + 1, cell_y(r) + 1, cell_x(8) + 16, cell_y(r) + 16, tint=tint)
        icon(c, art.QUICK[key], cell_x(8) + 3, cell_y(r) + 3, GOLD_HI)
    return c


def menu_gacha():
    c = frame(None, inv=True, tabs=False)
    gacha_page(c)
    return c.final()


def menu_gacha_confirm():
    """확인 창: 뽑기 창 그림을 어둡게 + 가운데 창 (줄 2 제목 · 줄 3 뽑기권 칸 (3, 3) + ×N · 줄 5 네 / 아니요)"""
    c = frame(None, inv=True, tabs=False)
    gacha_page(c)
    for y in range(-MTOP, VANILLA_H):
        for x in range(MW):
            r, g, b, a = c.px[x, y + MTOP]
            if a:
                c.px[x, y + MTOP] = (r * 30 // 100, g * 30 // 100, b * 34 // 100, a)
    f9 = font("Galmuri9.ttf", 10)
    gold_frame(c, 14, 47, MW - 15, 131, PANEL)
    c.rect(24, 68, MW - 25, 68, GOLD_DK)
    slot_at(c, cell_x(3), cell_y(3))
    for (c0, txt, tint) in ((2, "네", (60, 130, 80)), (5, "아니요", (120, 60, 60))):
        x0, x1 = cell_x(c0) + 1, cell_x(c0 + 1) + 16
        button(c, x0, cell_y(5) + 1, x1, cell_y(5) + 16, tint=tint)
        tw = text_width(txt, f9)
        label(c, (x0 + x1 + 1) // 2 - tw // 2, cell_y(5) + 4, txt, f9, CREAM)
    return c.final()


def crystal(c, cx, base):
    """보라 수정 (아래 받침 + 길쭉한 결정 셋)"""
    glow(c, cx, base - 12, 14, (170, 120, 255), 0.5)
    for (dx, h, w) in ((0, 22, 3), (-4, 13, 2), (4, 15, 2)):
        for k in range(h):
            yy = base - k
            ww = w if k < h - w else max(0, h - 1 - k)
            for x in range(cx + dx - ww, cx + dx + ww + 1):
                col = (200, 170, 255) if x < cx + dx else ((140, 100, 220) if x == cx + dx else (96, 64, 170))
                c.put(x, yy, col)
            c.put(cx + dx - ww - 1, yy, OUTLINE)
            c.put(cx + dx + ww + 1, yy, OUTLINE)
        c.put(cx + dx, base - h, OUTLINE)
    c.rect(cx - 7, base + 1, cx + 7, base + 2, GOLD_LO)
    c.rect(cx - 7, base + 3, cx + 7, base + 3, GOLD_DK)


# ------------------------------------------------------------------ 2026-12-23 아티팩트 판 · 창고 고르기 (모드 없는 클라이언트 — VanillaRelicPage · VanillaStoragePage)
#
# 사용자 "창고 늘리는것도 안되고 있고 아티팩트도 바꾸는게 안되고 있음": 모드 없는 클라이언트는 아티팩트 판을 채팅 요약으로만 · 창고는 명령어 (/창고 사기 · 번호) 로만
# 다뤄서 고칠 길이 없었음 → 메뉴 쪽 둘. 위 탭 없음 (뽑기 · 꾸미기처럼 전용 창) · 줄 0: 돌아가기 (0, 0) · 닫기 (0, 8).

def page_head(c):
    """전용 창 공통: 안쪽 판 · 돌아가기 · 닫기 단추"""
    thin_frame(c, 3, 15, MW - 4, 126, PANEL_HI, edge=GOLD_LO, r=2, glow=(88, 70, 96, GLOW, 0.45))
    button(c, cell_x(0) + 1, cell_y(0) + 1, cell_x(0) + 16, cell_y(0) + 16, tint=(120, 104, 70))
    icon(c, art.QUICK["left"], cell_x(0) + 3, cell_y(0) + 3, CREAM)
    button(c, cell_x(8) + 1, cell_y(0) + 1, cell_x(8) + 16, cell_y(0) + 16, tint=(150, 50, 50))
    icon(c, art.QUICK["close"], cell_x(8) + 3, cell_y(0) + 3, GOLD_HI)


def menu_relic():
    """아티팩트 판: 가운데 3 × 3 (칸 3 ~ 5 · 줄 1 ~ 3 — 금 테 판 · 칸 받침 · 이웃 사이 점선), 왼쪽 스탯 줄 여덟 (칸 0 ~ 1 · 줄 1 ~ 4 — 고른 칸의 줄),
    오른쪽 패시브 (칸 7 ~ 8 · 줄 1 ~ 4), 줄 5: 빼기 (3) · 합계 (4) · 도움말 (5). 아래 판: 진짜 가방 (아티팩트를 누르면 고른 칸에 꽂음 · 있던 것과 바꿈)"""
    c = frame(None, inv=True, tabs=False)
    page_head(c)
    x0, y0, x1, y1 = cell_x(3) - 7, cell_y(1) - 7, cell_x(5) + 24, cell_y(3) + 24
    gold_frame(c, x0, y0, x1, y1, (16, 16, 34))
    glow(c, (x0 + x1) // 2, (y0 + y1) // 2, 36, (110, 80, 170), 0.55, box=(x0 + 2, y0 + 2, x1 - 2, y1 - 2))
    magic_circle(c, (x0 + x1) / 2, (y0 + y1) / 2, 26, col=(150, 120, 210), mid=(110, 86, 170), lo=(70, 56, 120), hi=(210, 190, 255), a=0.35)
    for r in range(1, 4):
        for col in range(3, 5):
            dotted_h(c, cell_x(col) + 18, cell_x(col + 1) - 1, mid_y(r), GOLD_LO)
    for col in range(3, 6):
        for r in range(1, 3):
            dotted_v(c, mid_x(col), cell_y(r) + 18, cell_y(r + 1) - 1, GOLD_LO)
    for r in range(1, 4):
        for col in range(3, 6):
            socket(c, col, r, color=GOLD_MID)
    # 스탯 줄 (칸 0 ~ 1 · 줄 1 ~ 4) · 패시브 (칸 7 ~ 8 · 줄 1 ~ 4)
    for (ca, cb) in ((0, 1), (7, 8)):
        thin_frame(c, cell_x(ca) - 3, cell_y(1) - 3, cell_x(cb) + 20, cell_y(4) + 20, PANEL_LO, edge=GOLD_DK, r=2)
        for r in range(1, 5):
            for col in (ca, cb):
                slot(c, col, r)
    # 줄 5: 빼기 · 합계 · 도움말
    for (col, key, tint) in ((3, "remove", (150, 60, 60)), (4, "sum", (60, 100, 150)), (5, "help", (90, 90, 120))):
        button(c, cell_x(col) + 1, cell_y(5) + 1, cell_x(col) + 16, cell_y(5) + 16, tint=tint)
        icon(c, art.QUICK[key], cell_x(col) + 3, cell_y(5) + 3, GOLD_HI)
    return c.final()


DEX_TABS = (("dex_fish", 2), ("dex_gather", 3), ("dex_drift", 4), ("dex_food", 5), ("dex_reward", 6))   # 2026-12-27 도감 탭 (줄 0 · 칸)


def menu_dex():
    """2026-12-27 도감 (VanillaDexPage): 줄 0 = 돌아가기 · 탭 다섯 (물고기 · 채집 · 표류물 · 요리 · 보상 — 칸 2 ~ 6) · 닫기, 줄 1 ~ 5 = 칸 아홉씩 (섬 줄 —
    칸 0 섬 표 · 칸 1 ~ 6 항목 · 칸 8 섬 보상), 아래 판 줄 6 ~ 8 = 같은 칸 (가방 자리 — 메뉴가 그림), 줄 9 = 앞 · 뒤 쪽 · 정보 · 모두 받기.
    섬 표 칸 (칸 0) 은 섬 색 띠를 Java 가 아이콘으로 · 보상 칸 (칸 8) 은 금 테"""
    c = frame(None, inv=True, tabs=False)
    page_head(c)
    for key, col in DEX_TABS:
        x0, x1 = cell_x(col) + 1, cell_x(col) + 16
        flat_button(c, x0, cell_y(0) + 1, x1, cell_y(0) + 16, None)
        dicon(c, key, x0 + 2, cell_y(0) + 3)
    for r in range(1, 6):
        for col in range(9):
            if col == 7:
                continue
            slot(c, col, r)
        thin_frame(c, cell_x(8) - 1, cell_y(r) - 1, cell_x(8) + 17, cell_y(r) + 17, PANEL_LO, edge=GOLD_LO, r=1)
        slot(c, 8, r)
    for r in range(6, 9):
        thin_frame(c, cell_x(8) - 1, cell_y(r) - 1, cell_x(8) + 17, cell_y(r) + 17, PANEL_LO, edge=GOLD_LO, r=1)
        slot(c, 8, r)
    # 줄 9: 앞 쪽 (0) · 정보 (4) · 모두 받기 (6) · 뒤 쪽 (8)
    for (col, key, tint) in ((0, "left", (90, 90, 120)), (4, "info", (60, 100, 150)), (6, "gift", (150, 120, 60)), (8, "right", (90, 90, 120))):
        button(c, cell_x(col) + 1, cell_y(9) + 1, cell_x(col) + 16, cell_y(9) + 16, tint=tint)
        icon(c, art.QUICK[key], cell_x(col) + 3, cell_y(9) + 3, GOLD_HI)
    return c.final()


def menu_path():
    """2026-12-27 길라잡이 (VanillaPathPage): 줄 0 = 돌아가기 · 닫기 (제목은 Java), 줄 1 ~ 8 = 단계 한 줄씩 (긴 판 — 칸 0 상태 둥근 받침 · 칸 1 ~ 5 이름 띠 (글자는 Java) ·
    칸 6 ~ 7 보상 칸 · 칸 8 받기 단추 테), 줄 9 = 앞 쪽 · 정보 · 모두 받기 · 뒤 쪽"""
    c = frame(None, inv=False, tabs=False)
    page_head(c)
    for r in range(1, 9):
        y0, y1 = cell_y(r) - 1, cell_y(r) + 17
        thin_frame(c, cell_x(0) - 2, y0, cell_x(8) + 18, y1, (18, 20, 36), edge=GOLD_DK, r=2)
        slot(c, 0, r)
        c.rect(cell_x(1) + 1, cell_y(r) + 2, cell_x(5) + 16, cell_y(r) + 15, (12, 13, 24))
        for col in (6, 7):
            slot(c, col, r)
        flat_button(c, cell_x(8) + 1, cell_y(r) + 1, cell_x(8) + 16, cell_y(r) + 16, None)
    for (col, key, tint) in ((0, "left", (90, 90, 120)), (4, "info", (60, 100, 150)), (6, "gift", (150, 120, 60)), (8, "right", (90, 90, 120))):
        button(c, cell_x(col) + 1, cell_y(9) + 1, cell_x(col) + 16, cell_y(9) + 16, tint=tint)
        icon(c, art.QUICK[key], cell_x(col) + 3, cell_y(9) + 3, GOLD_HI)
    return c.final()


FISH_TABS = (("f_rod", 2), ("f_sell", 3), ("f_cook", 4), ("f_net", 5), ("dex_fish", 6))   # 2026-12-28 낚시터 탭 (줄 0 · 칸)
WATER = (22, 52, 78)
WATER_HI = (60, 120, 160)
WATER_LO = (14, 32, 52)


def water_band(c, x0, y0, x1, y1):
    """물결 띠 (짙은 바다 · 물결 줄 둘 · 반짝임)"""
    c.rect(x0, y0, x1, y1, OUTLINE)
    c.rect(x0 + 1, y0 + 1, x1 - 1, y1 - 1, WATER)
    c.rect(x0 + 1, y1 - 4, x1 - 1, y1 - 1, WATER_LO)
    for k, yy in enumerate((y0 + 5, y0 + 11)):
        for x in range(x0 + 2, x1 - 1):
            if ((x + 6 * k) // 3) % 4 == 0:
                c.rect(x, yy - (1 if (x // 3) % 2 else 0), x, yy - (1 if (x // 3) % 2 else 0), WATER_HI)
    for x in range(x0 + 7, x1 - 4, 23):
        c.rect(x, y0 + 3, x + 1, y0 + 3, (190, 226, 240))


def menu_tower():
    """2026-12-29 무한의 탑 (VanillaTowerPage): 줄 0 = 돌아가기 · 닫기 (제목은 Java), 줄 1 = 순위표 탭 아홉 (긴 판 — 전체 · 전투력 · 1차 직업 일곱, 그림은 Java 아이템),
    줄 2 = 이름 띠 (칸 0 ~ 1) · 2차 탭 셋 (칸 2 ~ 4) · 남은 시간 띠 (칸 5 ~ 8), 줄 3 ~ 8 = 순위 줄 여섯 (칸 0 등 받침 · 칸 1 머리 · 칸 2 ~ 8 글 띠 — 글자는 Java),
    줄 9 = 앞 쪽 · 내 기록 · 도전 (탑) · 보상 · 뒤 쪽"""
    c = frame(None, inv=False, tabs=False)
    page_head(c)
    thin_frame(c, cell_x(0) - 3, cell_y(1) - 3, cell_x(8) + 20, cell_y(1) + 20, PANEL_LO, edge=GOLD_DK, r=2, glow=(88, cell_y(1) + 8, 70, GLOW, 0.3))
    for col in range(9):
        slot(c, col, 1)
    c.rect(cell_x(1) + 19, cell_y(1) + 2, cell_x(1) + 19, cell_y(1) + 15, GOLD_DK)
    for (a, b) in ((0, 1), (5, 8)):
        c.rect(cell_x(a) + 1, cell_y(2) + 2, cell_x(b) + 16, cell_y(2) + 15, (12, 13, 24))
        c.rect(cell_x(a) + 1, cell_y(2) + 15, cell_x(b) + 16, cell_y(2) + 15, GOLD_DK)
    for col in (2, 3, 4):
        slot(c, col, 2)
    for r in range(3, 9):
        y0, y1 = cell_y(r) - 1, cell_y(r) + 17
        thin_frame(c, cell_x(0) - 2, y0, cell_x(8) + 18, y1, (18, 20, 36), edge=GOLD_DK, r=2)
        slot(c, 0, r)
        slot(c, 1, r)
        c.rect(cell_x(2) + 1, cell_y(r) + 2, cell_x(8) + 16, cell_y(r) + 15, (12, 13, 24))
    for (col, key, tint) in ((0, "left", (90, 90, 120)), (2, "info", (60, 120, 90)), (6, "gift", (150, 120, 60)), (8, "right", (90, 90, 120))):
        button(c, cell_x(col) + 1, cell_y(9) + 1, cell_x(col) + 16, cell_y(9) + 16, tint=tint)
        icon(c, art.QUICK[key], cell_x(col) + 3, cell_y(9) + 3, GOLD_HI)
    button(c, cell_x(4) + 1, cell_y(9) + 1, cell_x(4) + 16, cell_y(9) + 16, tint=(120, 70, 170))
    dicon(c, "tower", cell_x(4) + 3, cell_y(9) + 3)
    return c.final()


def menu_fish():
    """2026-12-28 낚시터 (VanillaFishPage — 어부): 줄 0 = 돌아가기 · 탭 다섯 (낚싯대 · 팔기 · 요리 · 그물 · 도감 — 칸 2 ~ 6) · 닫기,
    줄 1 = 물결 띠 (칸 0 ~ 2 숙련 · 도감 배지 · 칸 3 ~ 5 찌와 물고기 그림 · 칸 7 ~ 8 실버 · 골드), 줄 2 ~ 5 = 탭마다 칸 (Java),
    아래 판 = 가방 (팔기 탭에서 누르면 그 묶음을 팖)"""
    c = frame(None, inv=True, tabs=False)
    page_head(c)
    for key, col in FISH_TABS:
        x0, x1 = cell_x(col) + 1, cell_x(col) + 16
        flat_button(c, x0, cell_y(0) + 1, x1, cell_y(0) + 16, None)
        dicon(c, key, x0 + 2, cell_y(0) + 3)
    water_band(c, cell_x(0) - 3, cell_y(1) - 2, cell_x(8) + 20, cell_y(1) + 19)
    for col in (0, 1, 2, 7, 8):
        slot(c, col, 1)
    # 찌 · 낚싯줄 · 물고기 그림자 (칸 3 ~ 5 — 그림만)
    bx = mid_x(4)
    c.rect(bx, cell_y(1) - 1, bx, cell_y(1) + 7, (223, 230, 242))
    c.rect(bx - 2, cell_y(1) + 7, bx + 2, cell_y(1) + 9, (224, 90, 74))
    c.rect(bx - 2, cell_y(1) + 10, bx + 2, cell_y(1) + 10, (255, 255, 255))
    ring(c, bx, cell_y(1) + 10, 5, 6, (120, 190, 220), 0.7)
    fx, fy = cell_x(3) + 2, cell_y(1) + 12
    c.rect(fx + 2, fy, fx + 9, fy + 2, (10, 24, 40))
    c.rect(fx + 10, fy - 1, fx + 11, fy + 3, (10, 24, 40))
    c.rect(fx + 1, fy + 1, fx + 1, fy + 1, (10, 24, 40))
    for r in range(2, 6):
        for col in range(9):
            slot(c, col, r)
    return c.final()


PEOPLE_BTNS = (("p_friend", 0, (150, 60, 70)), ("p_party", 2, (60, 100, 150)), ("p_duel", 5, (150, 70, 50)), ("p_trade", 7, (150, 120, 60)))


def menu_people():
    """2026-12-28 사람 창 (VanillaPeoplePage — 다른 플레이어 Shift + 우클릭): 줄 0 = 닫기 (제목 = 이름 · Lv · 직업 — Java),
    왼쪽 초상 판 (칸 0 ~ 2 · 줄 1 ~ 4 — 가운데 칸 (2, 1) 의 큰 머리 · 아래 이름판), 오른쪽 장비 판 (칸 4 ~ 8 · 줄 1 ~ 2 — 갑옷 넷 · 무기 / 장신구 다섯),
    스탯 판 (칸 4 ~ 8 · 줄 3 ~ 4 — 체력 · 공격력 · 방어 · 치명 · 전투력 그림 칸), 아래 큰 단추 넷 (줄 6 ~ 7 · 두 칸씩 — 친구 · 파티 · 결투 · 거래, 이름은 줄 8)"""
    c = frame(None, inv=False, tabs=False)
    thin_frame(c, 3, 15, MW - 4, 126, PANEL_HI, edge=GOLD_LO, r=2, glow=(40, 60, 70, GLOW, 0.4))
    button(c, cell_x(8) + 1, cell_y(0) + 1, cell_x(8) + 16, cell_y(0) + 16, tint=(150, 50, 50))
    icon(c, art.QUICK["close"], cell_x(8) + 3, cell_y(0) + 3, GOLD_HI)
    # 초상 판
    x0, y0, x1, y1 = cell_x(0) - 3, cell_y(1) - 3, cell_x(2) + 20, cell_y(4) + 20
    gold_frame(c, x0, y0, x1, y1, (16, 18, 34))
    glow(c, (x0 + x1) // 2, cell_y(2) + 8, 30, (90, 110, 170), 0.55, box=(x0 + 2, y0 + 2, x1 - 2, cell_y(4) - 2))
    ring(c, (x0 + x1) // 2, cell_y(3) + 12, 16, 17, GOLD_LO, 0.5)
    c.rect(x0 + 3, cell_y(4) - 1, x1 - 3, cell_y(4) + 17, (12, 13, 24))
    c.rect(x0 + 3, cell_y(4) - 1, x1 - 3, cell_y(4) - 1, GOLD_DK)
    # 장비 판 (줄 1 ~ 2 칸) · 스탯 판 (줄 3 그림 칸 · 줄 4 값 띠)
    for (ra, rb) in ((1, 2), (3, 4)):
        thin_frame(c, cell_x(4) - 3, cell_y(ra) - 3, cell_x(8) + 20, cell_y(rb) + 20, PANEL_LO, edge=GOLD_DK, r=2)
    for r in (1, 2, 3):
        for col in range(4, 9):
            slot(c, col, r)
    # 빈 장비 칸의 그림자 (갑옷 넷 · 무기 — 메뉴 장비 쪽과 같은 그림)
    for col, key in ((4, "helmet"), (5, "chest"), (6, "legs"), (7, "boots"), (8, "sword")):
        icon(c, art.GHOST[key], cell_x(col) + 3, cell_y(1) + 3, (54, 58, 92))
    c.rect(cell_x(4), cell_y(4) + 2, cell_x(8) + 17, cell_y(4) + 15, (12, 13, 24))
    # 큰 단추 넷 (줄 6 ~ 7) · 이름 띠 (줄 8)
    for key, col, tint in PEOPLE_BTNS:
        bx0, by0, bx1, by1 = cell_x(col) + 1, cell_y(6) + 1, cell_x(col + 1) + 16, cell_y(7) + 16
        button(c, bx0, by0, bx1, by1, tint=tint)
        dicon(c, key, (bx0 + bx1 + 1) // 2 - 12, (by0 + by1 + 1) // 2 - 12, scale=2)
        c.rect(bx0, cell_y(8) + 2, bx1, cell_y(8) + 15, (12, 13, 24))
    return c.final()


BOSS_CHIPS = ("b_lv", "p_party", "b_time", "b_cd")   # 2026-12-28 보스 도전 창 줄 1 · 칸 5 ~ 8 (레벨 · 권장 인원 · 제한 시간 · 재사용)
BOSS_BTNS = (("p_duel", 0, 4, (165, 48, 42)), ("b_back", 5, 8, (78, 82, 104)))   # 도전 (칸 0 ~ 4) · 취소 (칸 5 ~ 8) — 줄 6 ~ 7


def menu_boss():
    """2026-12-28 보스 도전 창 (VanillaBossPage — 사용자 "보스 진행 또는 포기 창도 바꾸자 UI 로"): 줄 0 = 이름 (Java) · 닫기 (칸 8),
    왼쪽 초상 판 (금 테 4 ~ 93 · 32 ~ 127 — 안쪽 (8, 36) 부터 82 × 88 은 보스 그림 글자 rpg:boss_pt — tools/vanilla_boss_gui.py), 오른쪽 판 (칸 5 ~ 8):
    줄 1 그림 넷 (BOSS_CHIPS) + 줄 2 값 띠 (Java 글자), 줄 3 ~ 4 보상 칸 여덟, 줄 5 파티 칸 넷, 아래 큰 단추 둘 (BOSS_BTNS — 줄 6 ~ 7) + 이름 띠 (줄 8)"""
    c = frame(None, inv=False, tabs=False)
    thin_frame(c, 3, 15, MW - 4, 130, PANEL_HI, edge=GOLD_LO, r=2, glow=(40, 60, 70, GLOW, 0.4))
    button(c, cell_x(8) + 1, cell_y(0) + 1, cell_x(8) + 16, cell_y(0) + 16, tint=(150, 50, 50))
    icon(c, art.QUICK["close"], cell_x(8) + 3, cell_y(0) + 3, GOLD_HI)
    gold_frame(c, 4, 32, 93, 127, (14, 15, 26))
    thin_frame(c, cell_x(5) - 2, cell_y(1) - 3, cell_x(8) + 20, cell_y(5) + 20, PANEL_LO, edge=GOLD_DK, r=2)
    for i, key in enumerate(BOSS_CHIPS):
        col = 5 + i
        slot(c, col, 1)
        dicon(c, key, cell_x(col) + 3, cell_y(1) + 3)
    c.rect(cell_x(5), cell_y(2) + 2, cell_x(8) + 17, cell_y(2) + 15, (12, 13, 24))
    c.rect(cell_x(5) + 1, cell_y(3) - 2, cell_x(8) + 16, cell_y(3) - 2, GOLD_DK)
    for r in (3, 4):
        for col in range(5, 9):
            slot(c, col, r)
    c.rect(cell_x(5) + 1, cell_y(5) - 1, cell_x(8) + 16, cell_y(5) - 1, (60, 52, 90))
    for col in range(5, 9):
        slot(c, col, 5)
    for key, c0, c1, tint in BOSS_BTNS:
        bx0, by0, bx1, by1 = cell_x(c0) + 1, cell_y(6) + 1, cell_x(c1) + 16, cell_y(7) + 16
        button(c, bx0, by0, bx1, by1, tint=tint)
        dicon(c, key, (bx0 + bx1 + 1) // 2 - 12, (by0 + by1 + 1) // 2 - 12, scale=2)
        c.rect(bx0, cell_y(8) + 2, bx1, cell_y(8) + 15, (12, 13, 24))
    return c.final()


STORAGE_COLS = (0, 2, 4, 6, 8)   # 상자 다섯 (칸 c — 판은 그 칸 가운데로 너비 24, 줄 1 ~ 3)


def chest_art(c, cx, cy):
    """엔더 상자 그림 (가운데 cx · cy — 18 × 16): 검은 몸 · 초록 띠 · 금 자물쇠 · 초록 눈"""
    for y in range(cy - 7, cy + 9):
        for x in range(cx - 9, cx + 10):
            edge = x in (cx - 9, cx + 9) or y in (cy - 7, cy + 8)
            c.put(x, y, OUTLINE if edge else ((34, 40, 50) if y < cy - 2 else (24, 28, 36)))
    c.rect(cx - 8, cy - 2, cx + 8, cy - 1, (20, 110, 96))
    c.rect(cx - 2, cy - 3, cx + 2, cy + 2, GOLD_LO)
    c.put(cx, cy - 1, (120, 255, 210))
    glow(c, cx, cy, 14, (60, 200, 170), 0.3)


def menu_storage():
    """창고 고르기: 상자 다섯 (칸 STORAGE_COLS 가운데 · 줄 1 ~ 3 — 판 · 상자 그림 · 번호), 줄 4: 상태 글자 (Java), 줄 5: 도움말 (4).
    상자를 누르면 그 상자 (열린 것) · 다음 상자는 사기 (값은 설명 상자)"""
    c = frame(None, inv=True, tabs=False)
    page_head(c)
    f7 = font("Galmuri7.ttf", 8)
    for i, c0 in enumerate(STORAGE_COLS):
        cx = mid_x(c0)
        xa, xb = cx - 12, cx + 12
        thin_frame(c, xa, cell_y(1) + 1, xb, cell_y(3) + 16, (20, 22, 42), edge=GOLD_DK, r=3, glow=(cx, cell_y(2), 16, GLOW, 0.3))
        chest_art(c, cx, cell_y(2) + 8)
        tw = text_width(str(i + 1), f7)
        label(c, cx - tw // 2, cell_y(1) + 4, str(i + 1), f7, CREAM)
    button(c, cell_x(4) + 1, cell_y(5) + 1, cell_x(4) + 16, cell_y(5) + 16, tint=(90, 90, 120))
    icon(c, art.QUICK["help"], cell_x(4) + 3, cell_y(5) + 3, GOLD_HI)
    return c.final()


# ------------------------------------------------------------------ 아이템 그림 · 설명 상자

def tooltip_sprites():
    """설명 상자 (nine_slice 32 × 32, 테두리 9): 남색 바탕 + 금 테 (모서리 깎음).
    바닐라는 이 그림을 글자 둘레 12px 바깥까지 늘려 그림 (여백 3 + 9) — 보이는 상자는 그림 안쪽 8px 부터 (글자 둘레 4px)"""
    bg = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    fr = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    # 2026-12-24 시안 (Final-Menu 설명 상자): 검은 바탕 #0b0d12 · 금 줄 1 · 네모 모서리
    for y in range(16):
        for x in range(16):
            bg.putpixel((x + 8, y + 8), VOID + (245,))
            if x in (0, 15) or y in (0, 15):
                fr.putpixel((x + 8, y + 8), GOLD + (255,))
    return bg, fr


def extra_kind_icons(base):
    """2026-12-23 마력 (matk — 공격력 그림을 푸른 보라로) · 최대 체력 % (hpPct — 체력 그림 + 오른쪽 아래 작은 %): 스탯 트리 합계 · 아티팩트 판 스탯 줄"""
    out = {}
    atk = base.get("kind_atk")
    if atk is not None:
        im = atk.copy()
        px = im.load()
        for y in range(im.height):
            for x in range(im.width):
                r, g, b, a = px[x, y]
                if a == 0:
                    continue
                lum = (r * 3 + g * 6 + b) / 10
                px[x, y] = (int(min(255, lum * 0.62 + 30)), int(min(255, lum * 0.66 + 34)), int(min(255, lum * 1.05 + 60)), a)
        out["kind_matk"] = im
    hp = base.get("kind_hp")
    if hp is not None:
        im = hp.copy()
        pct = ["XX...X", "XX..X.", "...X..", "..X...", ".X..XX", "X...XX"]   # 6 × 6 % (오른쪽 아래 — 검은 테)
        ox, oy = 9, 9
        for y in range(-1, 7):
            for x in range(-1, 7):
                if 0 <= ox + x < 16 and 0 <= oy + y < 16:
                    im.putpixel((ox + x, oy + y), (12, 10, 18, 255))
        for y, row in enumerate(pct):
            for x, ch in enumerate(row):
                if ch == "X":
                    im.putpixel((ox + x, oy + y), (255, 240, 200, 255))
        out["kind_hppct"] = im
    return out


def lock_icon(buy):
    """2026-12-23 창고 고르기의 잠긴 상자 덮개 (칸 아이템 rpg:vui/lock · lock_buy): 어두운 반투명 판 (밑 상자 그림이 흐리게) + 자물쇠.
    buy = 다음에 살 상자 (금 자물쇠 · 반짝임), 아니면 회색 자물쇠"""
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), (8, 8, 16, 150))
    body, hi, lo = ((236, 186, 70), (255, 236, 150), (150, 100, 30)) if buy else ((128, 132, 150), (180, 184, 200), (70, 72, 88))
    shackle = ["..XXXX..", ".X....X.", ".X....X.", ".X....X."]
    for y, row in enumerate(shackle):
        for x, ch in enumerate(row):
            if ch == "X":
                im.putpixel((4 + x, 2 + y), hi if y == 0 else body)
    for y in range(6, 13):
        for x in range(3, 13):
            edge = x in (3, 12) or y in (6, 12)
            im.putpixel((x, y), (20, 16, 10, 255) if edge else (hi if y == 7 else (lo if y == 11 else body)))
    for (x, y) in ((7, 8), (8, 8), (7, 9), (8, 9), (7, 10)):
        im.putpixel((x, y), (30, 22, 12, 255))
    if buy:
        for (x, y) in ((13, 2), (14, 1), (14, 3), (15, 2), (14, 2)):
            im.putpixel((x, y), (255, 250, 210, 255))
    return im


def item_icons():
    """칸 아이템 그림 (rpg:vui/<이름>): 빈 그림 · 스탯 트리 보너스 종류 · 갈래 고르기 · 카드 뒷면 · 정보"""
    out = {"blank": Image.new("RGBA", (16, 16), (0, 0, 0, 0))}
    for k, im in art.kind_icons().items():
        out["kind_" + k.lower()] = im  # 리소스 경로는 소문자만 (critDmg → kind_critdmg)
    out.update(extra_kind_icons(out))
    out["lock"] = lock_icon(False)
    out["lock_buy"] = lock_icon(True)
    out["fork"] = art.fork_icon()
    out["card_back"] = art.card_icon()
    pane = Image.new("RGBA", (16, 16), (0, 0, 0, 0))  # 2026-11-08 빈 자리 채움 (Slot.PANE): 어두운 남색 판 + 옅은 빗금 — 칸이 꺼진 듯
    for y in range(16):
        for x in range(16):
            pane.putpixel((x, y), (24, 26, 44, 255) if (x + y) % 4 == 0 else (15, 16, 28, 255))
    out["pane"] = pane
    # 2026-12-29 홈 무한의 탑 단추 (rpg:vui/tower — 길라잡이 · 도감처럼 금 단추 위 어두운 탑)
    tc = Canvas(16, 16, 0)
    flat_button(tc, 0, 0, 15, 15, "gold")
    dicon(tc, "tower", 2, 2, mono=PANEL)
    out["tower"] = tc.img.crop((0, 0, 16, 16))
    for key in ("left", "right"):  # 2026-12-29 쪽 넘기기 (꾸미기 창 — 장식이 27칸을 넘는 칸에서만 나옴)
        pc = Canvas(16, 16, 0)
        button(pc, 0, 0, 15, 15, tint=(90, 90, 120))
        icon(pc, art.QUICK[key], 2, 2, GOLD_HI)
        out["page_" + key] = pc.img.crop((0, 0, 16, 16))
    for key in ("info", "sum", "reset", "help", "history", "gift"):  # 단추 그림 (12 × 12 → 16 × 16 가운데)
        im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        im.alpha_composite(art.art(art.QUICK[key], one=GOLD_HI), (2, 2))
        out[key] = im
    return out


# ------------------------------------------------------------------ NPC 대화창 (2026-12-23 VanillaTalk)
#
# 사용자 "npc 창도 이런 느낌이 아니라 네모난 창으로 되서 npc머리랑 글이 나오는걸로 하고 싶음" → 2판 (사용자 "저러면 너무 가독성이 떨어지지 않나"):
# 얼굴 옆 좁은 줄을 없애고 위 머리판 (얼굴 판 64 × 64 + 오른쪽 이름판 — 직함 · 굵은 이름 · 금 줄) 과 아래 넓은 말 상자 (큰 글자 갈무리11 · 16px 줄) 로 나눔.
# 한 판 (창 전체 — 가방 자리까지), 아래 고르는 단추 n 개 (줄 10 − n ~ 9 — 칸 0 은 그림 홈). face = False: 머리판 없이 제목 줄 + 말 상자.
TALK_FACE = (6, 5, 70, 69)     # 얼굴 판 (끝 좌표 포함 — 가운데 38, 37 = 머리 모델 자리)
TALK_BOX_TOP = 74              # 얼굴 있는 말 상자 위


def talk_page(face, n):
    c = Canvas()
    c.rect(0, 0, MW - 1, VANILLA_H - 1, VOID)
    gold_frame(c, 0, 0, MW - 1, VANILLA_H - 1, PANEL)
    top_btn = cell_y(10 - n)
    box_bottom = top_btn - 4
    box_top = TALK_BOX_TOP if face else 15
    thin_frame(c, 3, box_top, MW - 4, box_bottom, PANEL_HI, edge=GOLD_LO, r=2,
               glow=(88, box_top + (box_bottom - box_top) // 3, 120, GLOW, 0.35))
    if face:
        x0, y0, x1, y1 = TALK_FACE
        gold_frame(c, x0, y0, x1, y1, (16, 17, 32), gems=True)
        # 얼굴 판 안: 머리 뒤 둥근 빛 · 아래 어두운 띠
        for yy in range(y0 + 4, y1 - 3):
            for xx in range(x0 + 4, x1 - 3):
                d = math.hypot(xx + 0.5 - 38, yy + 0.5 - 34) / 30
                if d < 1:
                    c.blend(xx, yy, (74, 82, 150), 0.75 * (1 - d) ** 1.6)
        for yy in range(y1 - 12, y1 - 3):
            for xx in range(x0 + 4, x1 - 3):
                c.blend(xx, yy, (8, 9, 18), 0.25 + 0.45 * (yy - (y1 - 12)) / 9)
        # 이름판: 오른쪽 판 (직함 · 이름 — 서버가 글자로) · 이름 아래 금 줄 (가운데 마름모)
        thin_frame(c, 75, 9, MW - 5, 65, (24, 27, 50), edge=GOLD_DK, r=2, glow=(122, 30, 60, GLOW, 0.3))
        ly = 50
        for x in range(80, MW - 9):
            t = abs(x - (80 + MW - 9) / 2) / ((MW - 9 - 80) / 2)
            c.blend(x, ly, GOLD, 0.95 - 0.7 * t)
            c.blend(x, ly + 1, GOLD_DK, 0.6 - 0.5 * t)
        cx = (80 + MW - 9) // 2
        for dx, dy in ((0, -2), (-1, -1), (0, -1), (1, -1), (-2, 0), (-1, 0), (0, 0), (1, 0), (2, 0), (-1, 1), (0, 1), (1, 1), (0, 2)):
            c.put(cx + dx, ly + dy, GOLD_HI if abs(dx) + abs(dy) <= 1 else GOLD)
    # 고르는 단추 (줄 10 − n ~ 9)
    for k in range(n):
        r = 10 - n + k
        y0 = cell_y(r)
        button(c, 8, y0 + 1, MW - 9, y0 + 16)
        thin_frame(c, 9, y0 + 2, 24, y0 + 15, (14, 15, 26), edge=GOLD_DK, r=2)
    ornament(c)
    return c.final()


# 2026-12-24 넓은 대화창 (사용자 "퀘스트 대화 창(크기에 비해 폰트가 큼)" · "UI 크기 키우기 — 대화 창"): 위 말 판을 상자 창 양옆으로 넓힘 (TW = 320 —
# 상자 창 왼쪽이 그림의 x TOX). 말 상자 한 줄 ~24 글자. 아래 고르는 단추 판은 상자 창 너비 그대로 (누를 수 있는 칸 자리). 글자 그림은 256 을 넘지 못해
# 반씩 두 장 (talk_w?n_a · _b — 창 x −72 · 88 에 그림, VanillaTalk)
TW, TOX = 320, 72


def ornament_at(c, cx):
    """2026-12-24 시안에는 위 장식이 없음 (예전 금 날개 + 보석 — old_ornament_at)"""
    return


def old_ornament_at(c, cx):
    """위 금 장식을 x cx 가운데에"""
    for dx in range(-30, 31):
        t = abs(dx) / 30
        hgt = int(round(4 * (1 - t) ** 0.7))
        for dy in range(hgt + 1):
            y = -1 - dy
            col = GOLD_HI if dy == hgt else (GOLD if dy > hgt // 2 else GOLD_MID)
            c.put(cx + dx, y, col)
        c.put(cx + dx, -2 - hgt, OUTLINE)
    for dx in range(-9, 10):
        for dy in range(-9, 1):
            d = abs(dx) + abs(dy + 5)
            if d <= 5:
                c.put(cx + dx, dy - 1, OUTLINE if d == 5 else (GEM_HI if dy < -5 and dx <= 0 else GEM if d > 2 else WHITE if d == 0 else (255, 150, 90)))


def talk_page_wide(face, n):
    c = Canvas(w=TW)
    top_btn = cell_y(10 - n)
    panel_bottom = top_btn - 3
    # 위 말 판 (넓게)
    c.rect(0, 0, TW - 1, panel_bottom, VOID)
    gold_frame(c, 0, 0, TW - 1, panel_bottom, PANEL)
    box_top = TALK_BOX_TOP if face else 15
    thin_frame(c, 3, box_top, TW - 4, panel_bottom - 4, PANEL_HI, edge=GOLD_LO, r=2,
               glow=(TW // 2, box_top + (panel_bottom - box_top) // 3, 170, GLOW, 0.35))
    if face:
        # 얼굴 판은 왼쪽 날개 (그림 x 6 ~ 70 = 창 x −66 ~ −2 — 머리 모델도 72 왼쪽으로: tools/portrait_heads.py TALK_GUI)
        x0, y0, x1, y1 = TALK_FACE
        gold_frame(c, x0, y0, x1, y1, (16, 17, 32), gems=True)
        fx, fy = 38, 34
        for yy in range(y0 + 4, y1 - 3):
            for xx in range(x0 + 4, x1 - 3):
                d = math.hypot(xx + 0.5 - fx, yy + 0.5 - fy) / 30
                if d < 1:
                    c.blend(xx, yy, (74, 82, 150), 0.75 * (1 - d) ** 1.6)
        for yy in range(y1 - 12, y1 - 3):
            for xx in range(x0 + 4, x1 - 3):
                c.blend(xx, yy, (8, 9, 18), 0.25 + 0.45 * (yy - (y1 - 12)) / 9)
        # 이름판: 얼굴 오른쪽 끝까지 · 이름 아래 금 줄 (가운데 마름모)
        px0, px1 = 75, TW - 6
        thin_frame(c, px0, 9, px1, 65, (24, 27, 50), edge=GOLD_DK, r=2, glow=((px0 + px1) // 2, 30, 120, GLOW, 0.3))
        ly = 50
        for x in range(px0 + 5, px1 - 3):
            t = abs(x - (px0 + 5 + px1 - 4) / 2) / ((px1 - 4 - px0 - 5) / 2)
            c.blend(x, ly, GOLD, 0.95 - 0.7 * t)
            c.blend(x, ly + 1, GOLD_DK, 0.6 - 0.5 * t)
        cx = (px0 + 5 + px1 - 4) // 2
        for dx, dy in ((0, -2), (-1, -1), (0, -1), (1, -1), (-2, 0), (-1, 0), (0, 0), (1, 0), (2, 0), (-1, 1), (0, 1), (1, 1), (0, 2)):
            c.put(cx + dx, ly + dy, GOLD_HI if abs(dx) + abs(dy) <= 1 else GOLD)
    # 아래 고르는 단추 판 (상자 창 너비 — 위 판에 붙음)
    c.rect(TOX, panel_bottom - 3, TOX + MW - 1, VANILLA_H - 1, VOID)
    gold_frame(c, TOX, panel_bottom - 3, TOX + MW - 1, VANILLA_H - 1, PANEL)
    # 이음매: 위 판 아래 테를 단추 판 자리만큼 지움 (한 판처럼)
    for x in range(TOX + 3, TOX + MW - 3):
        for y in range(panel_bottom - 3, panel_bottom + 2):
            c.put(x, y, PANEL)
    for k in range(n):
        r = 10 - n + k
        y0 = cell_y(r)
        button(c, TOX + 8, y0 + 1, TOX + MW - 9, y0 + 16)
        thin_frame(c, TOX + 9, y0 + 2, TOX + 24, y0 + 15, (14, 15, 26), edge=GOLD_DK, r=2)
    ornament_at(c, TW // 2)
    # 바닐라 상자 그림 자리 (그림의 x TOX ~ TOX + 175) 가 빈 곳 없이 불투명한지
    a = np.array(c.img)[c.top:c.top + VANILLA_H, TOX:TOX + MW, 3]
    if (a < 255).any():
        ys, xs = np.where(a < 255)
        raise SystemExit("넓은 대화창: 바닐라 상자 그림이 비침 %d칸 (예: x %d y %d)" % (len(xs), xs[0] + TOX, ys[0]))
    return c.img


def talk_half(face, n, k):
    img = talk_page_wide(face, n)
    half = TW // 2
    return img.crop((k * half, 0, (k + 1) * half, img.height))


# ------------------------------------------------------------------ 퀘스트 창 (2026-12-23 사용자 "퀘스트 목록창도 우리 UI로 만들고 싶음" — QuestWindow)
#
# 위 판 (줄 0 ~ 5): 줄 0 = 메인 이야기 카드 (금빛 띠), 줄 1 ~ 5 = 퀘스트 줄 (칸 0 은 그림 홈 · 글은 서버가). 고른 줄 테는 글자 row_sel (tree_rowsel).
# 아래 판: 자세히 상자 (줄 6 ~ 8 — 작은 글자 네 줄 137 · 149 · 161 · 173), 맨 아래 (핫바 자리) 단추 다섯 — ◀ · ▶ · 길 안내 (칸 2 ~ 4) · 포기 (5 ~ 6) · 일지 (7 ~ 8).
QUEST_BUTTONS = [(8, 24), (26, 42), (44, 96), (98, 132), (134, 167)]


def quest_page():
    c = Canvas()
    c.rect(0, 0, MW - 1, VANILLA_H - 1, VOID)
    gold_frame(c, 0, 0, MW - 1, VANILLA_H - 1, PANEL)
    thin_frame(c, 3, 15, MW - 4, 127, PANEL_HI, edge=GOLD_LO, r=2, glow=(88, 60, 110, GLOW, 0.35))
    # 줄 0: 메인 이야기 카드
    y0 = cell_y(0)
    button(c, 8, y0 + 1, MW - 9, y0 + 16, tint=(170, 124, 44))
    thin_frame(c, 9, y0 + 2, 24, y0 + 15, (20, 16, 10), edge=GOLD_MID, r=2)
    # 줄 1 ~ 5: 퀘스트 줄
    for r in range(1, 6):
        y0 = cell_y(r)
        thin_frame(c, 8, y0 + 1, MW - 9, y0 + 16, (22, 24, 44), edge=(54, 58, 96), r=2)
        thin_frame(c, 9, y0 + 2, 24, y0 + 15, (14, 15, 26), edge=GOLD_DK, r=2)
    # 자세히 상자
    thin_frame(c, 3, 131, MW - 4, 192, (22, 24, 44), edge=GOLD_LO, r=2, glow=(88, 150, 100, GLOW, 0.25))
    # 단추
    for x0, x1 in QUEST_BUTTONS:
        button(c, x0, 197, x1, 212)
    ornament(c)
    return c.final()


# ------------------------------------------------------------------ 의뢰 게시판 (2026-12-24)

BOARD_BUTTONS = [(8, 24), (26, 42), (44, 112), (114, 148), (150, 167)]
CORK = (54, 42, 33)
CORK_HI = (66, 52, 40)
CORK_LO = (42, 32, 25)
WOOD = (112, 76, 45)
WOOD_HI = (150, 106, 64)
WOOD_LO = (66, 43, 24)


# 2026-12-24 고른 방향 (사용자 "색감은 어두운게 좋고 잘보이는거는 그림 많게" — 시안 Final-Board): 어두운 판 · 금 테 · 어두운 종이 카드
DK_INK = (11, 13, 18)
DK_PANEL = (23, 27, 38)
DK_DEEP = (15, 18, 26)
DK_CARD = (35, 40, 56)
DK_CARD_HI = (52, 59, 82)
DK_GOLD = (217, 178, 90)
DK_GOLD_HI = (245, 217, 142)
DK_GOLD_DK = (120, 92, 40)


def dark_frame(c, x0, y0, x1, y1):
    """어두운 판 틀: 검은 테 · 금 띠 2px (위 · 왼쪽 밝게) · 검은 줄 · 판"""
    c.rect(x0, y0, x1, y1, DK_INK)
    for k in (1, 2):
        for x in range(x0 + k, x1 - k + 1):
            c.put(x, y0 + k, DK_GOLD_HI if k == 1 else DK_GOLD)
            c.put(x, y1 - k, DK_GOLD_DK if k == 1 else DK_GOLD)
        for y in range(y0 + k, y1 - k + 1):
            c.put(x0 + k, y, DK_GOLD_HI if k == 1 else DK_GOLD)
            c.put(x1 - k, y, DK_GOLD_DK if k == 1 else DK_GOLD)
    c.rect(x0 + 3, y0 + 3, x1 - 3, y1 - 3, DK_INK)
    c.rect(x0 + 4, y0 + 4, x1 - 4, y1 - 4, DK_PANEL)
    for x in range(x0 + 4, x1 - 3):
        c.put(x, y0 + 4, (42, 48, 70))
    for y in range(y0 + 4, y1 - 3):
        c.put(x0 + 4, y, (42, 48, 70))


def dark_inset(c, x0, y0, x1, y1):
    """우묵한 안쪽 판 (#0f121a — 위 · 왼쪽 그림자 줄)"""
    c.rect(x0, y0, x1, y1, DK_INK)
    c.rect(x0 + 1, y0 + 1, x1 - 1, y1 - 1, DK_DEEP)
    for x in range(x0 + 1, x1):
        c.put(x, y0 + 1, DK_CARD)
    for y in range(y0 + 1, y1):
        c.put(x0 + 1, y, DK_CARD)
    for x in range(x0 + 2, x1):
        c.put(x, y1 - 1, (26, 31, 44))


def dark_button(c, x0, y0, x1, y1, kind=None):
    fill, hi = {"gold": ((96, 76, 34), (150, 120, 58)), "red": ((122, 42, 42), (168, 74, 74))}.get(kind, (DK_CARD, DK_CARD_HI))
    c.rect(x0, y0, x1, y1, DK_INK)
    c.rect(x0 + 1, y0 + 1, x1 - 1, y1 - 1, fill)
    for x in range(x0 + 1, x1):
        c.put(x, y0 + 1, hi)
    for y in range(y0 + 1, y1):
        c.put(x0 + 1, y, hi)


def board_page():
    """2026-12-24 의뢰 게시판 (quest.BoardWindow — 사용자 "계시판에서 의뢰를 받는거 처럼"): 2판 — 고른 방향 (어두운 판 + 그림 종이, 시안 Final-Board):
    어두운 판 · 금 테, 위 = 우묵한 게시판 (칸 0 ~ 8 · 줄 0 ~ 5 — 종이 여섯은 서버가 그림 글자 note · note_top 으로 · 그림은 칸 아이템),
    아래 = 자세히 상자 (네 줄) · 단추 다섯 (◀ ▶ · 받기 (금) · 길 안내 · 닫기 (빨강))"""
    c = Canvas()
    c.rect(0, 0, MW - 1, VANILLA_H - 1, DK_INK)
    dark_frame(c, 0, 0, MW - 1, VANILLA_H - 1)
    # 제목 띠
    c.rect(5, 5, MW - 6, 13, (29, 34, 48))
    # 게시판 (우묵하게) — 종이 자리 아래 옅은 점 무늬
    dark_inset(c, 5, 14, MW - 6, 127)
    for y in range(17, 125, 6):
        for x in range(9 + (y // 6) % 2 * 3, MW - 9, 6):
            c.put(x, y, (21, 25, 36))
    # 자세히 상자
    dark_inset(c, 5, 131, MW - 6, 192)
    # 단추 (받기 단추는 금빛 · 닫기는 빨강)
    for i, (bx0, bx1) in enumerate(BOARD_BUTTONS):
        dark_button(c, bx0, 197, bx1, 212, kind="gold" if i == 2 else "red" if i == 4 else None)
    return c.final()


NOTE_W = NOTE_H = 52


def _note_paper():
    """종이 카드 (흰 몸 — 서버가 물들임: 한 번 = 어두운 남색 · 보스 = 금 · 반복 = 어두운 초록 · 기다림 · 잠김 = 회색): 4 ~ 47 × 4 ~ 47 · 검은 테 1px ·
    오른쪽 아래 그림자 2px (시안 Final-Board — 6px 그림자를 작게)"""
    im = Image.new("RGBA", (NOTE_W, NOTE_H), (0, 0, 0, 0))
    x0, y0, x1, y1 = 4, 4, 47, 47
    for y in range(y0 + 2, y1 + 3):
        for x in range(x0 + 2, x1 + 3):
            if x > x1 or y > y1:
                im.putpixel((x, y), (0, 0, 0, 150))
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            edge = x in (x0, x1) or y in (y0, y1)
            im.putpixel((x, y), (0, 0, 0, 255) if edge else (255, 255, 255, 255))
    # 안쪽 왼쪽 · 위 밝은 줄 (흰빛 — 물들면 밝은 테)
    return im


def _note_top():
    """카드 위 띠 (흰빛 — 서버가 물들임: 금 · 초록 · 회색): 5 ~ 46 × 5 ~ 8"""
    im = Image.new("RGBA", (NOTE_W, NOTE_H), (0, 0, 0, 0))
    for y in range(5, 9):
        for x in range(5, 47):
            im.putpixel((x, y), (255, 255, 255, 255))
    return im


def _note_ring():
    """고른 종이 테 (금 — 2px, 종이 1px 바깥)"""
    im = Image.new("RGBA", (NOTE_W, NOTE_H), (0, 0, 0, 0))
    x0, y0, x1, y1 = 1, 1, 50, 51
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            d = min(x - x0, x1 - x, y - y0, y1 - y)
            if d < 2:
                im.putpixel((x, y), (255, 255, 255, 255) if d == 0 else (200, 200, 210, 255))
    for cx, cy in ((x0 + 1, y0 + 1), (x1 - 1, y0 + 1), (x0 + 1, y1 - 1), (x1 - 1, y1 - 1)):
        for dx, dy in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            if 0 <= cx + dx < NOTE_W and 0 <= cy + dy < NOTE_H:
                im.putpixel((cx + dx, cy + dy), (255, 255, 255, 255))
    return im


def _note_mark(kind):
    """종이 위 작은 표 (흰빛 — 서버가 물들임): pin = 왼쪽 위 압정 · seal = 오른쪽 아래 밀랍 봉인 · badge = 오른쪽 위 ↻ (반복) ·
    lock = 오른쪽 아래 자물쇠 · done = 오른쪽 위 ✓ · bang = 오른쪽 위 ! (보고)"""
    im = Image.new("RGBA", (NOTE_W, NOTE_H), (0, 0, 0, 0))
    W, L, D = (255, 255, 255, 255), (214, 214, 222, 255), (150, 150, 160, 255)

    def px(x, y, col):
        if 0 <= x < NOTE_W and 0 <= y < NOTE_H:
            im.putpixel((x, y), col)

    if kind == "pin":
        for dy in range(-3, 4):
            for dx in range(-3, 4):
                d = dx * dx + dy * dy
                if d <= 9:
                    px(8 + dx, 7 + dy, D if d > 6 else (W if dx + dy < 0 else L))
        px(7, 6, W)
        px(9, 11, D)
        px(10, 12, D)
    elif kind == "seal":
        cx, cy = 41, 41
        for dy in range(-6, 7):
            for dx in range(-6, 7):
                d = dx * dx + dy * dy
                if d <= 36 and not (d > 30 and (dx + dy) % 3 == 0):
                    px(cx + dx, cy + dy, D if d > 25 else (L if d > 9 else W))
        for dx, dy in ((0, -2), (-2, 1), (2, 1), (0, 0), (-1, -1), (1, -1)):
            px(cx + dx, cy + dy, D)
    elif kind in ("badge", "done", "bang"):
        cx, cy = 44, 8
        for dy in range(-6, 7):
            for dx in range(-6, 7):
                d = dx * dx + dy * dy
                if d <= 36:
                    px(cx + dx, cy + dy, D if d > 28 else W)
        ink = (90, 90, 100, 255)
        if kind == "badge":
            for (dx, dy) in ((-2, -3), (-1, -3), (0, -3), (1, -3), (2, -2), (3, -1), (3, 0), (2, 1), (-3, -1), (-3, 0), (-3, 1), (-2, 2), (-1, 3), (0, 3), (1, 3),
                             (2, -4), (3, -3), (-2, 4), (-3, 3)):
                px(cx + dx, cy + dy, ink)
        elif kind == "done":
            for (dx, dy) in ((-3, 0), (-2, 1), (-1, 2), (0, 1), (1, 0), (2, -1), (3, -2), (-3, 1), (-2, 2), (-1, 3), (0, 2), (1, 1), (2, 0), (3, -1)):
                px(cx + dx, cy + dy, ink)
        else:
            for dy in range(-4, 2):
                px(cx, cy + dy, ink)
                px(cx + 1, cy + dy, ink)
            px(cx, cy + 3, ink)
            px(cx + 1, cy + 3, ink)
    elif kind == "lock":
        cx, cy = 41, 41
        for dx in range(-4, 5):
            for dy in range(0, 6):
                px(cx + dx, cy + dy, W if dy < 5 else L)
        for dy in range(-5, 1):
            px(cx - 3, cy + dy, L)
            px(cx + 3, cy + dy, L)
        for dx in range(-2, 3):
            px(cx + dx, cy - 5, L)
        px(cx, cy + 2, D)
        px(cx, cy + 3, D)
    return im


def note_glyphs():
    return [("note", _note_paper()), ("note_sel", _note_ring()), ("note_pin", _note_mark("pin")), ("note_seal", _note_mark("seal")),
            ("note_badge", _note_mark("badge")), ("note_lock", _note_mark("lock")), ("note_done", _note_mark("done")), ("note_bang", _note_mark("bang")),
            ("note_top", _note_top())]


# ------------------------------------------------------------------ 날개 판 (넓은 창)

WING_W = 120


def wing_page(rows):
    """2026-12-24 넓은 창 날개 (사용자 "shift + F 로 들어가는 UI 가로로 늘리기" · "UI 크기 키우기 — 메뉴 · 상점 · 대화 창"): 상자 창 (줄 rows — 메뉴는 6)
    옆에 붙는 판 WING_W × 창 높이 (112 + 18 × rows). 머리 띠 (y 3 ~ 16 — 제목 글자는 서버가 줄 글꼴 0 으로) · 글 판 (y 19 ~ 아래 − 4 — 큰 글자 줄은
    서버가 VanillaWings 로). 창 왼쪽 (x −123) · 오른쪽 (x 179) 에 같은 그림 — 그림 너비 + 1 만큼 나아감"""
    bottom = 112 + 18 * rows
    c = Canvas(w=WING_W)
    c.rect(0, 0, WING_W - 1, bottom, VOID)
    gold_frame(c, 0, 0, WING_W - 1, bottom, PANEL)
    thin_frame(c, 3, 3, WING_W - 4, 16, PANEL_LO, edge=GOLD_DK, r=2)
    # 머리 띠 양 끝 작은 마름모 (금)
    for cx in (8, WING_W - 9):
        for dx, dy in ((0, -1), (-1, 0), (0, 0), (1, 0), (0, 1)):
            c.put(cx + dx, 9 + dy, GOLD_HI if (dx, dy) == (0, 0) else GOLD)
    thin_frame(c, 3, 19, WING_W - 4, bottom - 4, PANEL_HI, edge=GOLD_LO, r=2, glow=(WING_W // 2, 70, 100, GLOW, 0.3))
    return c.img


PAGES = [("menu_home", menu_home), ("menu_stats", menu_stats), ("menu_equip", menu_equip), ("menu_skills", menu_skills),
         ("menu_tree", menu_tree), ("menu_gacha", menu_gacha), ("menu_gacha_confirm", menu_gacha_confirm), ("menu_cosmetic", menu_cosmetic)] + \
        [("form_%d" % n, (lambda n=n: form_page(n))) for n in range(1, 7)] + \
        [("talk_f%d" % n, (lambda n=n: talk_page(True, n))) for n in range(1, 5)] + \
        [("talk_n%d" % n, (lambda n=n: talk_page(False, n))) for n in range(1, 5)] + \
        [("talk_w%s%d_%s" % (fn, n, ab), (lambda n=n, f=(fn == "f"), k=k: talk_half(f, n, k))) for fn in ("f", "n") for n in range(1, 5)
         for k, ab in ((0, "a"), (1, "b"))] + \
        [("quest_log", quest_page), ("menu_relic", menu_relic), ("menu_storage", menu_storage), ("quest_board", board_page), ("menu_dex", menu_dex), ("menu_path", menu_path), ("menu_fish", menu_fish), ("menu_people", menu_people), ("menu_boss", menu_boss), ("menu_tower", menu_tower)] + \
        [("wing_%d" % n, (lambda n=n: wing_page(n))) for n in range(1, 7)]


def main():
    global FONT_DIR
    if len(sys.argv) < 2:
        print(__doc__)
        sys.exit(1)
    FONT_DIR = os.path.dirname(os.path.abspath(sys.argv[1]))
    if "--big" in sys.argv:
        # 2026-12-23 큰 글자판만 (대화창)
        for name, ttf in (("talk_text", "Galmuri11.ttf"), ("talk_bold", "Galmuri11-Bold.ttf")):
            bsheet, blines, bwidths = big_sheet(os.path.join(FONT_DIR, ttf))
            bsheet.save(os.path.join(OUT, name + ".png"))
            json.dump({"chars": blines, "space": 4, "default": 12, "widths": bwidths}, open(os.path.join(OUT, name + ".json"), "w", encoding="utf-8"),
                      ensure_ascii=False, separators=(",", ":"))
            print("big", name, bsheet.size, len(bwidths))
        return
    if "--board" in sys.argv:
        # 2026-12-24 의뢰 게시판 쪽 + 그림 글자판 (tree_*.png · tree_glyphs.json — 글꼴과 상관없음)
        board_page().save(os.path.join(OUT, "quest_board.png"))
        tree_sheets(OUT)
        print("board page + tree sheets")
        return
    if "--only" in sys.argv:
        # 2026-11-18 쪽 바탕 하나만 다시 (글자판 · 아이콘 · 다른 쪽은 그대로 — 글꼴 판이 달라도 글자판이 바뀌지 않게)
        names = sys.argv[sys.argv.index("--only") + 1].split(",")
        for name, fn in PAGES:
            if name in names:
                fn().save(os.path.join(OUT, name + ".png"))
                print("page", name)
        return
    os.makedirs(os.path.join(OUT, "icons"), exist_ok=True)
    os.makedirs(os.path.join(OUT, "tooltip"), exist_ok=True)
    sheet, lines, widths = text_sheet(sys.argv[1])
    sheet.save(os.path.join(OUT, "text.png"))
    json.dump(lines, open(os.path.join(OUT, "text_chars.json"), "w", encoding="utf-8"), ensure_ascii=False)
    json.dump({"space": 4, "default": 6, "widths": widths}, open(os.path.join(OUT, "text_widths.json"), "w", encoding="utf-8"),
              ensure_ascii=False, separators=(",", ":"))
    for name, ttf in (("talk_text", "Galmuri11.ttf"), ("talk_bold", "Galmuri11-Bold.ttf")):
        bsheet, blines, bwidths = big_sheet(os.path.join(FONT_DIR, ttf))
        bsheet.save(os.path.join(OUT, name + ".png"))
        json.dump({"chars": blines, "space": 4, "default": 12, "widths": bwidths}, open(os.path.join(OUT, name + ".json"), "w", encoding="utf-8"),
                  ensure_ascii=False, separators=(",", ":"))
    nsheet, nwidths = num_sheet(os.path.join(FONT_DIR, "Galmuri7.ttf"))
    nsheet.save(os.path.join(OUT, "num.png"))
    json.dump({"chars": NUM_CHARS, "space": 3, "widths": nwidths}, open(os.path.join(OUT, "num_widths.json"), "w", encoding="utf-8"),
              ensure_ascii=False, separators=(",", ":"))
    for name, fn in PAGES:
        fn().save(os.path.join(OUT, name + ".png"))
    keep = {n + ".png" for n, _ in PAGES} | {"text.png", "num.png", "talk_text.png", "talk_bold.png", "tree_cells.png", "tree_frames.png", "tree_plate.png",
                                             "tree_rowsel.png", "tree_tri.png", "tree_note.png",
                                             "tree_thumb.png", "tree_bar.png"}
    for f in os.listdir(OUT):
        if f.endswith(".png") and f not in keep:
            os.remove(os.path.join(OUT, f))
    for f in os.listdir(os.path.join(OUT, "icons")):
        os.remove(os.path.join(OUT, "icons", f))
    for name, im in item_icons().items():
        im.save(os.path.join(OUT, "icons", name + ".png"))
    tree_sheets(OUT)
    bg, fr = tooltip_sprites()
    bg.save(os.path.join(OUT, "tooltip", "menu_background.png"))
    fr.save(os.path.join(OUT, "tooltip", "menu_frame.png"))
    print("glyphs", len(widths), "sheet", sheet.size, "rows", len(lines))


if __name__ == "__main__":
    main()
