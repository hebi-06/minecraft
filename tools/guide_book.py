#!/usr/bin/env python3
"""
2026-12-24 그림 안내서 (quest.HelpBook — 사용자 "사람들은 기능이 어떤 것이 있는지 모른다 말이야 그런걸 하나하나 자세히 그림 같은걸로 알려줘야 한다"):
쪽마다 바탕 그림 (176 × 222 + 위 여유 14 — 메뉴와 같은 틀, 고른 방향 "어두운 판 + 그림 단추"):

  y   3 ~  15  제목 띠 (글자는 서버 — 줄 0)
  y  20 ~ 117  그림 판 (이 도구가 그림 — 게임 아이템 그림 32 × 32 · 사람 · 모루 · 화살표 · 번호)
  y 120 ~ 192  설명 판 (글자 다섯 줄은 서버 — HelpBook.LINE_D 125 · 137 · 149 · 161 · 173)
  y 196 ~ 213  단추 (핫바 줄: ◀ · ▶ · 목록 · 닫기)

쓰기: python3 tools/guide_book.py /tmp/galmuri/package/dist/Galmuri9.ttf  → src/main/resources/mmorpg/vanilla/gui/book/book_<쪽>.png
      (--preview <폴더>: 3배 크기 미리보기도)
"""
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import vanilla_gui as vg  # noqa: E402

ROOT = vg.ROOT
TEX = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg", "textures", "item")
OUT = os.path.join(vg.OUT, "book")

# 고른 방향의 색 (Final-Menu · Final-Board 시안)
INK = (11, 13, 18)          # #0b0d12 테
PANEL = (23, 27, 38)        # #171b26 판
DEEP = (15, 18, 26)         # #0f121a 안쪽
CARD = (35, 40, 56)         # #232838 칸 · 단추
CARD_HI = (52, 59, 82)      # #343b52
CARD_LO = (20, 24, 36)      # #141824
GOLD = (217, 178, 90)       # #d9b25a
GOLD_HI = (245, 217, 142)   # #f5d98e
GOLD_DK = (120, 92, 40)
RED = (122, 42, 42)         # #7a2a2a
RED_HI = (168, 74, 74)
WHITE = (230, 233, 242)
MUTED = (138, 147, 173)
GREEN = (95, 192, 106)
BLUE = (111, 168, 255)
ORANGE = (224, 136, 58)

BUTTONS = [(8, 24), (26, 42), (44, 148), (150, 167)]


def tex(path):
    im = Image.open(os.path.join(TEX, path)).convert("RGBA")
    if im.size[1] > im.size[0]:  # 움직이는 그림 (세로로 이은 장) — 첫 장
        im = im.crop((0, 0, im.size[0], im.size[0]))
    return im


def item(c, path, x, y, size=32, alpha=1.0):
    im = tex(path)
    if im.size != (size, size):
        im = im.resize((size, size), Image.NEAREST)
    c.paste(im, x, y, alpha=alpha)


def frame(index=False):
    """틀: 검은 테 · 금 띠 · 판 · 제목 띠 · 그림 판 · 설명 판 · 단추 넷 (목록 쪽은 그림 판이 줄 0 ~ 5 를 덮고 설명 판이 작음)"""
    c = vg.Canvas()
    c.rect(0, 0, vg.MW - 1, vg.VANILLA_H - 1, INK)
    # 금 띠 (2px — 위 · 왼쪽 밝게)
    for k in range(1, 3):
        for x in range(k, vg.MW - k):
            c.put(x, k, GOLD_HI if k == 1 else GOLD)
            c.put(x, vg.VANILLA_H - 1 - k, GOLD_DK if k == 1 else GOLD)
        for y in range(k, vg.VANILLA_H - k):
            c.put(k, y, GOLD_HI if k == 1 else GOLD)
            c.put(vg.MW - 1 - k, y, GOLD_DK if k == 1 else GOLD)
    c.rect(3, 3, vg.MW - 4, vg.VANILLA_H - 4, INK)
    c.rect(4, 4, vg.MW - 5, vg.VANILLA_H - 5, PANEL)
    # 안쪽 밝은 그림자 (시안의 inset 6px #2a3046 — 작게)
    for x in range(4, vg.MW - 5):
        c.put(x, 4, (42, 48, 70))
    for y in range(4, vg.VANILLA_H - 5):
        c.put(4, y, (42, 48, 70))
    # 제목 띠
    c.rect(6, 5, vg.MW - 7, 16, (29, 34, 48))
    c.rect(6, 17, vg.MW - 7, 17, INK)
    # 그림 판 · 설명 판 (우묵하게)
    if index:
        inset(c, 5, 16, vg.MW - 6, 126)
        inset(c, 6, 130, vg.MW - 7, 192)
    else:
        inset(c, 6, 20, vg.MW - 7, 117)
        inset(c, 6, 120, vg.MW - 7, 192)
    # 단추
    for i, (x0, x1) in enumerate(BUTTONS):
        button(c, x0, 196, x1, 213, red=(i == 3), gold=(i == 2))
    return c


def inset(c, x0, y0, x1, y1):
    c.rect(x0, y0, x1, y1, INK)
    c.rect(x0 + 1, y0 + 1, x1 - 1, y1 - 1, DEEP)
    for x in range(x0 + 1, x1):
        c.put(x, y0 + 1, (35, 40, 56))
    for y in range(y0 + 1, y1):
        c.put(x0 + 1, y, (35, 40, 56))
    for x in range(x0 + 2, x1):
        c.put(x, y1 - 1, (26, 31, 44))


def button(c, x0, y0, x1, y1, red=False, gold=False):
    fill, hi = (RED, RED_HI) if red else ((96, 76, 34), (150, 120, 58)) if gold else (CARD, CARD_HI)
    c.rect(x0, y0, x1, y1, INK)
    c.rect(x0 + 1, y0 + 1, x1 - 1, y1 - 1, fill)
    for x in range(x0 + 1, x1):
        c.put(x, y0 + 1, hi)
    for y in range(y0 + 1, y1):
        c.put(x0 + 1, y, hi)


def card(c, x0, y0, x1, y1, accent=None, fill=CARD):
    """그림 판 안의 칸 (시안의 단추 — 아래 색 띠)"""
    c.rect(x0, y0, x1, y1, INK)
    c.rect(x0 + 1, y0 + 1, x1 - 1, y1 - 1, fill)
    for x in range(x0 + 1, x1):
        c.put(x, y0 + 1, CARD_HI)
    for y in range(y0 + 1, y1):
        c.put(x0 + 1, y, CARD_HI)
    if accent:
        c.rect(x0 + 1, y1 - 2, x1 - 1, y1 - 1, accent)


def badge(c, n, x, y, col=GOLD):
    """번호 (11 × 11 동그라미 — 설명 판의 ① ② ③ 과 같은 번호): 금 바탕 · 검은 숫자 (작은 숫자 그림 3 × 5)"""
    for yy in range(11):
        for xx in range(11):
            d = (xx - 5) ** 2 + (yy - 5) ** 2
            if d <= 30:
                c.put(x + xx, y + yy, INK if d > 20 else col)
    digits = {1: ["010", "110", "010", "010", "111"], 2: ["111", "001", "111", "100", "111"], 3: ["111", "001", "011", "001", "111"],
              4: ["101", "101", "111", "001", "001"], 5: ["111", "100", "111", "001", "111"]}
    rows = digits.get(n, digits[1])
    for yy, row in enumerate(rows):
        for xx, ch in enumerate(row):
            if ch == "1":
                c.put(x + 4 + xx, y + 3 + yy, INK)


def arrow(c, x0, x1, y, col=GOLD):
    """→ 화살표 (굵기 2, 촉 5)"""
    for x in range(x0, x1 - 3):
        c.put(x, y, col)
        c.put(x, y + 1, col)
    for k in range(5):
        for yy in range(-k, k + 2):
            c.put(x1 - 1 - k, y + yy, col)
    for x in range(x0, x1 - 3):
        c.put(x, y + 2, INK)


def arrow_down(c, x, y0, y1, col=GOLD):
    for y in range(y0, y1 - 3):
        c.put(x, y, col)
        c.put(x + 1, y, col)
    for k in range(5):
        for xx in range(-k, k + 2):
            c.put(x + xx, y1 - 1 - k, col)


def label(c, x, y, s, col=WHITE, size=9, center=True, bold=False):
    f = vg.font("Galmuri11-Bold.ttf", 12) if bold else vg.font("Galmuri9.ttf" if size >= 9 else "Galmuri7.ttf", size if size >= 9 else 8)
    return c.text(x, y, s, f, col, outline=INK, center=center)


def keycap(c, x, y, s, w=None):
    """키 그림 (흰 키 · 검은 글자) — 가운데 x"""
    f = vg.font("Galmuri9.ttf", 9)
    tw = vg.text_width(s, f)
    w = w or max(12, tw + 6)
    x0 = x - w // 2
    c.rect(x0, y, x0 + w - 1, y + 12, INK)
    c.rect(x0 + 1, y + 1, x0 + w - 2, y + 10, (226, 230, 240))
    c.rect(x0 + 1, y + 11, x0 + w - 2, y + 11, (150, 156, 176))
    c.text(x0 + w // 2, y + 2, s, f, INK, center=True)
    return w


def person(c, x, y, shirt, hair=(70, 46, 28), skin=(232, 184, 148), apron=None, pants=(52, 56, 74), beard=None):
    """사람 (16 × 28 — 머리 8 · 몸 10 · 다리 10, 앞모습): x = 왼쪽, y = 머리 위"""
    # 머리
    c.rect(x + 4, y, x + 11, y + 7, skin)
    c.rect(x + 4, y, x + 11, y + 1, hair)
    c.put(x + 4, y + 2, hair)
    c.put(x + 11, y + 2, hair)
    c.put(x + 6, y + 4, INK)
    c.put(x + 9, y + 4, INK)
    if beard:
        c.rect(x + 5, y + 6, x + 10, y + 7, beard)
        c.rect(x + 6, y + 8, x + 9, y + 8, beard)
    # 몸 · 팔
    c.rect(x + 4, y + 8, x + 11, y + 17, shirt)
    c.rect(x + 1, y + 8, x + 3, y + 16, shirt)
    c.rect(x + 12, y + 8, x + 14, y + 16, shirt)
    c.rect(x + 1, y + 16, x + 3, y + 17, skin)
    c.rect(x + 12, y + 16, x + 14, y + 17, skin)
    if apron:
        c.rect(x + 5, y + 10, x + 10, y + 19, apron)
    # 다리
    c.rect(x + 4, y + 18, x + 7, y + 26, pants)
    c.rect(x + 8, y + 18, x + 11, y + 26, pants)
    c.rect(x + 4, y + 27, x + 7, y + 27, INK)
    c.rect(x + 8, y + 27, x + 11, y + 27, INK)
    # 테
    for yy in range(y - 1, y + 29):
        for xx in range(x, x + 16):
            pass


def anvil(c, x, y):
    """모루 (28 × 14): x = 왼쪽, y = 위"""
    top, mid, dk = (150, 156, 172), (96, 102, 120), (56, 60, 74)
    c.rect(x, y, x + 27, y + 3, top)
    c.rect(x + 22, y + 1, x + 27, y + 2, top)
    c.rect(x + 2, y + 4, x + 21, y + 5, mid)
    c.rect(x + 8, y + 6, x + 17, y + 10, mid)
    c.rect(x + 4, y + 11, x + 21, y + 13, dk)
    c.rect(x, y - 1, x + 27, y - 1, INK)
    c.rect(x + 1, y, x + 26, y, (200, 206, 220))


def sparkle(c, x, y, col=GOLD_HI):
    for d in range(-2, 3):
        c.put(x + d, y, col)
        c.put(x, y + d, col)
    c.put(x, y, (255, 255, 255))


def slot(c, x, y, s=18):
    c.rect(x, y, x + s - 1, y + s - 1, CARD_LO)
    for k in range(s):
        c.put(x + k, y, (14, 16, 24))
        c.put(x, y + k, (14, 16, 24))
        c.put(x + k, y + s - 1, CARD_HI)
        c.put(x + s - 1, y + k, CARD_HI)


def coin_tag(c, x, y, text):
    """실버 · 골드 작은 표 (동전 그림 16 + 글자)"""
    item(c, "material/silver_coin.png", x, y, 16)
    label(c, x + 18, y + 4, text, (220, 224, 236), size=9, center=False)


# ------------------------------------------------------------------ 쪽

INDEX = [("smith", "대장간", "icon/smith_hammer.png", GOLD), ("smith_more", "강화·분해", "material/enhance_stone.png", ORANGE),
         ("runesmith", "룬술사", "material/rune_shard.png", (154, 111, 208)), ("runes", "룬·스킬", "rune/rune_abyss_transcend.png", BLUE),
         ("equip", "장비", "armor_gear/cape_basic_chest.png", BLUE), ("relic", "아티팩트", "relic/brisingamen_rare.png", GOLD),
         ("stats", "스탯", "icon/level_badge.png", GREEN), ("board", "게시판", "icon/quill_scroll.png", GREEN),
         ("travel", "이동", "icon/compass_rose.png", BLUE), ("boss", "보스", "icon/crit_burst.png", (224, 90, 74)),
         ("people", "함께", "icon/person.png", GREEN), ("market", "장터·창고", "icon/price_tag.png", GOLD)]
INDEX_COLS = [0, 2, 5, 7]


def tile_box(k, r):
    """목록 칸 (칸 둘 × 줄 둘): 그림 바탕 좌표 (서버 HelpBook.INDEX 와 같은 칸)"""
    c0, r0 = INDEX_COLS[k], 2 * r
    return vg.cell_x(c0), vg.cell_y(r0), vg.cell_x(c0 + 1) + 17, vg.cell_y(r0 + 1) + 17


def page_index():
    """목록 쪽: 칸 넷 × 셋 (칸 둘 × 줄 둘마다 — 그림 24 + 이름, 누르면 그 쪽)"""
    c = frame(index=True)
    for i, (key, name, icon_path, acc) in enumerate(INDEX):
        r, k = divmod(i, 4)
        x0, y0, x1, y1 = tile_box(k, r)
        card(c, x0, y0, x1, y1, accent=acc)
        im = tex(icon_path)
        im = im.resize((24, 24), Image.BOX) if im.size[0] == 32 else im.resize((24, 24), Image.NEAREST)
        c.paste(im, (x0 + x1) // 2 - 11, y0 + 2)
        label(c, (x0 + x1) // 2 + 1, y1 - 11, name, WHITE, size=7)
    return c


def page_smith():
    """대장간 · 무기 만들기: ① 군나르 (모루) → ② 재료 (전리품 + 실버) → ③ 무기 (품질 %)"""
    c = frame()
    # ① 대장장이
    card(c, 9, 24, 56, 114, accent=GOLD)
    person(c, 14, 40, shirt=(120, 70, 40), hair=(60, 40, 26), apron=(70, 60, 54), beard=(90, 60, 36))
    anvil(c, 26, 92)
    item(c, "icon/smith_hammer.png", 34, 62, 20)
    badge(c, 1, 11, 26)
    label(c, 37, 27, "대장간", GOLD_HI, size=9)
    # 화살표
    arrow(c, 58, 68, 68)
    # ② 재료
    card(c, 69, 24, 114, 114, accent=GREEN)
    badge(c, 2, 71, 26)
    label(c, 92, 27, "재료", (180, 236, 190), size=9)
    slot(c, 73, 42)
    slot(c, 92, 42)
    item(c, "material/loot_boar.png", 74, 43, 16)
    item(c, "material/loot_nisse.png", 93, 43, 16)
    slot(c, 73, 62)
    slot(c, 92, 62)
    item(c, "material/loot_scarecrow.png", 74, 63, 16)
    item(c, "material/silver_coin.png", 93, 63, 16)
    label(c, 92, 84, "전리품", WHITE, size=7)
    label(c, 92, 94, "+ 실버", (200, 206, 222), size=7)
    # 화살표
    arrow(c, 116, 126, 68)
    # ③ 무기
    card(c, 127, 24, 166, 114, accent=ORANGE)
    badge(c, 3, 129, 26)
    label(c, 148, 27, "완성", (255, 200, 150), size=9)
    item(c, "sword/sword_field.png", 131, 44, 32)
    sparkle(c, 160, 46)
    sparkle(c, 134, 74)
    c.rect(131, 86, 163, 100, INK)
    c.rect(132, 87, 162, 99, (52, 40, 20))
    label(c, 147, 89, "품질", GOLD_HI, size=9)
    return c


def page_smith_more():
    """대장간 · 강화 · 레벨 올리기 · 분해"""
    c = frame()
    cols = [(9, 59, GOLD), (63, 113, BLUE), (117, 166, ORANGE)]
    for i, (x0, x1, acc) in enumerate(cols):
        card(c, x0, 24, x1, 114, accent=acc)
        badge(c, i + 1, x0 + 2, 26)
    # ① 강화 +1 ~ +10
    label(c, 36, 27, "강화", GOLD_HI, size=9)
    item(c, "sword/sword_bluesteel.png", 18, 42, 32)
    item(c, "material/enhance_stone.png", 38, 66, 16)
    c.rect(16, 88, 52, 100, INK)
    c.rect(17, 89, 51, 99, (52, 40, 20))
    label(c, 34, 90, "+1~+10", GOLD_HI, size=7)
    # ② 레벨 올리기
    label(c, 90, 27, "레벨", (180, 210, 255), size=9)
    item(c, "sword/sword_abyss.png", 72, 42, 32)
    arrow_down(c, 100, 44, 60, BLUE)
    item(c, "material/star_ore.png", 92, 64, 16)
    label(c, 88, 90, "30→40", (180, 210, 255), size=7)
    # ③ 분해 → 골드
    label(c, 143, 27, "분해", (255, 200, 150), size=9)
    item(c, "armor_gear/cape_basic_chest.png", 124, 42, 24)
    arrow(c, 148, 160, 54, ORANGE)
    item(c, "material/gold_coin.png", 133, 68, 24)
    label(c, 142, 94, "골드", GOLD_HI, size=7)
    return c


def page_runesmith():
    """룬술사 · 룬 갈기 → 조각 → 뽑기권"""
    c = frame()
    card(c, 9, 24, 56, 114, accent=(154, 111, 208))
    person(c, 14, 40, shirt=(70, 60, 130), hair=(200, 200, 210), beard=(210, 210, 220))
    item(c, "rune/rune_abyss_transcend.png", 30, 78, 24)
    badge(c, 1, 11, 26)
    label(c, 37, 27, "룬술사", (210, 190, 255), size=9)
    arrow(c, 58, 68, 68, (154, 111, 208))
    card(c, 69, 24, 114, 114, accent=(154, 111, 208))
    badge(c, 2, 71, 26)
    label(c, 92, 27, "갈기", (210, 190, 255), size=9)
    item(c, "material/rune_shard.png", 76, 46, 32)
    label(c, 92, 86, "룬 조각", WHITE, size=7)
    arrow(c, 116, 126, 68, (154, 111, 208))
    card(c, 127, 24, 166, 114, accent=GOLD)
    badge(c, 3, 129, 26)
    label(c, 151, 27, "뽑기권", GOLD_HI, size=9)
    item(c, "rune/high_rune_ticket.png", 131, 46, 32)
    sparkle(c, 160, 48)
    return c


def page_runes():
    """룬 스킬: 스킬 칸 여덟 · F = 룬 모드 · 숫자 1 ~ 8 · 재사용 대기 (덮개 + 남은 초)"""
    c = frame()
    # 위: F 키 → 룬 모드
    keycap(c, 26, 28, "F", 16)
    label(c, 56, 30, "룬 모드 켜기 · 끄기", WHITE, size=9, center=False)
    # 가운데: 핫바 여덟 (룬)
    runes = ["rune/rune_abyss_transcend.png"] * 8
    names = sorted(f for f in os.listdir(os.path.join(TEX, "rune")) if f.startswith("rune_") and f.endswith(".png"))
    for i in range(8):
        p = "rune/" + names[(i * 7) % len(names)] if names else runes[i]
        x = 12 + i * 19
        slot(c, x, 52)
        item(c, p, x + 1, 53, 16)
        label(c, x + 9, 72, str(i + 1), GOLD_HI, size=7)
    # 재사용 대기 칸 (덮개 + 남은 초)
    x = 12 + 2 * 19
    for yy in range(53, 63):
        for xx in range(x + 1, x + 17):
            c.blend(xx, yy, (5, 6, 10), 0.66)
    label(c, x + 9, 55, "12", (255, 211, 74), size=9)
    # 아래: 직업 스킬 키 (마우스 · Q)
    keycap(c, 30, 90, "우클릭")
    keycap(c, 74, 90, "⇧+우")
    keycap(c, 112, 90, "Q")
    keycap(c, 144, 90, "⇧+Q")
    label(c, 88, 106, "직업 스킬 키 (메뉴 → 스킬에서 끼움)", MUTED, size=7)
    return c


def page_equip():
    """장비: Shift + F → 장비 — 갑옷 넷 · 장신구 다섯 · 무기 칸"""
    c = frame()
    keycap(c, 28, 26, "Shift+F")
    arrow(c, 50, 62, 31)
    card(c, 64, 22, 104, 40, accent=BLUE)
    label(c, 84, 26, "장비", WHITE, size=9)
    # 갑옷 넷
    for i, piece in enumerate(["helmet", "chest", "legs", "boots"]):
        x = 14 + i * 19
        slot(c, x, 50)
        item(c, "armor_gear/cape_basic_%s.png" % piece, x + 1, 51, 16)
    label(c, 51, 72, "갑옷 — 방어력", (180, 210, 255), size=7)
    # 장신구
    acc = ["artifact/ring_rare.png", "artifact/ring_noble.png", "artifact/earring_rare.png", "artifact/bracelet_rare.png"]
    for i, p in enumerate(acc):
        x = 96 + i * 18
        slot(c, x, 50)
        if os.path.exists(os.path.join(TEX, p)):
            item(c, p, x + 1, 51, 16)
    label(c, 131, 72, "장신구 — 스탯", (255, 200, 150), size=7)
    # 무기 칸 (9번)
    slot(c, 79, 84)
    item(c, "sword/sword_field.png", 80, 85, 16)
    label(c, 88, 105, "무기 칸 — 9번 칸 (손에 든 칸)", MUTED, size=7)
    return c


def page_relic():
    """아티팩트 판: 3 × 3 판에 꽂기 · 같은 계열을 이으면 단계"""
    c = frame()
    names = sorted(f for f in os.listdir(os.path.join(TEX, "relic")) if f.endswith("_rare.png"))
    for r in range(3):
        for k in range(3):
            x = 16 + k * 22
            y = 28 + r * 22
            slot(c, x, y, 20)
            if names and (r, k) != (2, 2):
                item(c, "relic/" + names[(r * 3 + k) % len(names)], x + 2, y + 2, 16)
    # 이은 줄 (위 줄 셋 — 금빛)
    c.rect(16, 26, 81, 26, GOLD)
    c.rect(16, 49, 81, 49, GOLD)
    arrow(c, 90, 104, 60)
    card(c, 106, 30, 166, 92, accent=GOLD)
    label(c, 136, 36, "단계 켜짐", GOLD_HI, size=9)
    label(c, 136, 52, "같은 계열", WHITE, size=7)
    label(c, 136, 62, "가로 · 세로로", WHITE, size=7)
    label(c, 136, 72, "이으면 더 강해짐", WHITE, size=7)
    return c


def board_pic(c, x, y):
    """게시판 그림 (64 × 70): 나무 기둥 둘 · 지붕 · 어두운 판 · 압정 종이 넷 (금 · 연두 · 빨강 · 회색)"""
    wood, wood_hi, wood_lo = (122, 82, 48), (160, 112, 66), (78, 50, 28)
    # 지붕
    for k in range(8):
        c.rect(x + 6 - k // 2 + 0, y + k, x + 58 + k // 2, y + k, wood_lo if k % 3 == 0 else wood)
    c.rect(x + 2, y + 8, x + 62, y + 9, wood_hi)
    # 기둥
    c.rect(x + 6, y + 10, x + 10, y + 68, wood)
    c.rect(x + 54, y + 10, x + 58, y + 68, wood)
    c.rect(x + 6, y + 10, x + 6, y + 68, wood_hi)
    c.rect(x + 54, y + 10, x + 54, y + 68, wood_hi)
    # 판
    c.rect(x + 3, y + 12, x + 61, y + 52, INK)
    c.rect(x + 4, y + 13, x + 60, y + 51, (44, 34, 26))
    c.rect(x + 6, y + 15, x + 58, y + 49, (30, 26, 22))
    notes = [(x + 9, y + 18, (217, 178, 90)), (x + 34, y + 17, (95, 192, 106)), (x + 10, y + 34, (192, 90, 102)), (x + 35, y + 33, (110, 116, 132))]
    for nx, ny, col in notes:
        c.rect(nx, ny, nx + 19, ny + 13, INK)
        c.rect(nx + 1, ny + 1, nx + 18, ny + 12, (236, 226, 200))
        c.rect(nx + 1, ny + 1, nx + 18, ny + 2, col)
        c.rect(nx + 4, ny + 6, nx + 14, ny + 6, (120, 100, 80))
        c.rect(nx + 4, ny + 9, nx + 11, ny + 9, (120, 100, 80))
        c.put(nx + 9, ny, (224, 70, 60))
        c.put(nx + 10, ny, (224, 70, 60))
    # 땅
    c.rect(x, y + 69, x + 64, y + 70, (60, 70, 50))


def page_board():
    """의뢰 게시판: 섬 마을마다 · 한 번 의뢰 · 보스 의뢰 · 반복 의뢰 (10분)"""
    c = frame()
    board_pic(c, 10, 24)
    label(c, 42, 100, "섬마다 마을에", MUTED, size=7)
    arrow(c, 78, 90, 60)
    notes = [((92, 24), (217, 178, 90), "한 번"), ((131, 24), (192, 90, 102), "보스"), ((92, 70), (95, 192, 106), "반복"), ((131, 70), (80, 84, 100), "10:00")]
    for (x, y), col, s in notes:
        card(c, x, y, x + 35, y + 41, accent=col)
        label(c, x + 18, y + 27, s, WHITE, size=9)
    item(c, "material/loot_boar.png", 102, 30, 16)
    item(c, "material/gold_coin.png", 141, 30, 16)
    item(c, "material/loot_nisse.png", 102, 76, 16)
    item(c, "icon/hourglass.png", 141, 76, 16)
    return c


def page_travel():
    """이동: 이동 지점 · 섬 안 이동 · 항구 뱃사공 → 세계 지도"""
    c = frame()
    for i, (acc, name) in enumerate([(BLUE, "이동 지점"), (GREEN, "섬 안 이동"), (ORANGE, "뱃사공")]):
        x0 = 9 + i * 53
        card(c, x0, 24, x0 + 49, 114, accent=acc)
        badge(c, i + 1, x0 + 2, 26)
        label(c, x0 + 25, 100, name, WHITE, size=7)
    # 이동 지점 돌 (그림)
    c.rect(26, 52, 41, 92, (110, 116, 132))
    c.rect(28, 48, 39, 51, (130, 136, 152))
    c.rect(30, 58, 37, 80, (111, 168, 255))
    sparkle(c, 33, 46, (180, 220, 255))
    # 섬 안 이동 (지도 + 핀)
    item(c, "icon/compass_rose.png", 70, 50, 32)
    c.rect(88, 52, 91, 55, (224, 90, 74))
    # 뱃사공 (사람 + 배)
    person(c, 126, 40, shirt=(40, 90, 140), hair=(220, 220, 230), beard=(210, 210, 220))
    c.rect(116, 78, 156, 82, (120, 76, 45))
    c.rect(119, 83, 153, 86, (90, 56, 32))
    c.rect(114, 87, 158, 89, (52, 110, 170))
    return c


def page_boss():
    """보스 제단: 원 안에서 도전 · 결계 · 재사용 대기는 사람마다"""
    c = frame()
    # 원 (결계)
    cx, cy, r = 50, 70, 38
    for y in range(cy - r - 2, cy + r + 3):
        for x in range(cx - r - 2, cx + r + 3):
            d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            if r - 1.2 <= d <= r + 0.6:
                c.put(x, y, (224, 90, 74))
            elif d < r - 1.2 and (x + y) % 7 == 0:
                c.blend(x, y, (224, 90, 74), 0.18)
    # 보스 (큰 그림자 사람)
    person(c, cx - 8, cy - 22, shirt=(90, 30, 30), hair=(30, 10, 10), skin=(160, 60, 50), pants=(60, 20, 20))
    c.rect(cx - 3, cy - 26, cx + 2, cy - 23, GOLD)
    person(c, cx - 30, cy + 4, shirt=(70, 110, 170))
    person(c, cx + 14, cy + 4, shirt=(70, 150, 100))
    # 오른쪽: 재사용 대기 (사람마다)
    card(c, 98, 26, 166, 112, accent=GOLD)
    label(c, 132, 30, "재사용 대기", GOLD_HI, size=9)
    item(c, "icon/hourglass.png", 106, 48, 16)
    label(c, 126, 52, "나만 10분", WHITE, size=7, center=False)
    item(c, "icon/person.png", 106, 72, 16)
    label(c, 126, 76, "친구는 바로", (180, 236, 190), size=7, center=False)
    return c


def page_people():
    """사람과 함께: 다른 플레이어 Shift + 우클릭 → 정보 · 친구 · 파티 · 결투 · 거래"""
    c = frame()
    person(c, 18, 44, shirt=(70, 110, 170))
    person(c, 54, 44, shirt=(150, 90, 60))
    keycap(c, 44, 28, "Shift+우클릭")
    arrow(c, 76, 90, 60)
    items = [("친구", "icon/person.png", BLUE), ("파티", "icon/shield_emblem.png", GREEN), ("결투", "icon/sword_emblem.png", (224, 90, 74)),
             ("거래", "icon/price_tag.png", GOLD)]
    for i, (s, p, acc) in enumerate(items):
        x0 = 94 + (i % 2) * 36
        y0 = 26 + (i // 2) * 44
        card(c, x0, y0, x0 + 33, y0 + 40, accent=acc)
        item(c, p, x0 + 9, y0 + 5, 16)
        label(c, x0 + 17, y0 + 26, s, WHITE, size=9)
    label(c, 46, 100, "일반 모드에서", MUTED, size=7)
    return c


def page_stats():
    """스탯: 힘 · 민첩 · 체력 · 마력 (레벨마다 점) · 스탯 트리 (스탯마다 열리는 칸)"""
    c = frame()
    stats = [("힘", (224, 90, 74), 30), ("민첩", (255, 211, 74), 44), ("체력", (95, 192, 106), 56), ("마력", (111, 168, 255), 38)]
    for i, (s, col, h) in enumerate(stats):
        x0 = 16 + i * 20
        c.rect(x0, 96 - h, x0 + 11, 96, INK)
        c.rect(x0 + 1, 97 - h, x0 + 10, 95, col)
        c.rect(x0 + 1, 97 - h, x0 + 10, 97 - h, (255, 255, 255))
        label(c, x0 + 6, 100, s, col, size=7)
    c.rect(12, 97, 94, 97, MUTED)
    arrow(c, 98, 110, 60)
    card(c, 112, 26, 166, 112, accent=GREEN)
    label(c, 139, 30, "스탯 트리", (180, 236, 190), size=9)
    # 작은 나무 (칸 · 줄)
    pts = [(139, 48), (126, 66), (152, 66), (120, 86), (139, 86), (158, 86)]
    for (ax, ay), (bx, by) in [(pts[0], pts[1]), (pts[0], pts[2]), (pts[1], pts[3]), (pts[1], pts[4]), (pts[2], pts[5])]:
        steps = max(abs(bx - ax), abs(by - ay))
        for t in range(steps + 1):
            c.put(ax + (bx - ax) * t // steps, ay + (by - ay) * t // steps, GOLD_DK)
    for i, (x, y) in enumerate(pts):
        c.rect(x - 4, y - 4, x + 4, y + 4, INK)
        c.rect(x - 3, y - 3, x + 3, y + 3, GREEN if i < 3 else CARD_HI)
    return c


def page_market():
    """장터 · 상점 · 뽑기 · 창고"""
    c = frame()
    items = [("장터", "icon/price_tag.png", GOLD), ("뽑기", "rune/high_rune_ticket.png", (154, 111, 208)), ("창고", "icon/strongbox.png", BLUE),
             ("쓰레기통", "icon/trash.png", (224, 90, 74))]
    for i, (s, p, acc) in enumerate(items):
        x0 = 9 + i * 40
        card(c, x0, 30, x0 + 37, 104, accent=acc)
        item(c, p, x0 + 3, 44, 32)
        label(c, x0 + 19, 84, s, WHITE, size=9)
    return c


PAGES = [("index", page_index), ("smith", page_smith), ("smith_more", page_smith_more), ("runesmith", page_runesmith), ("runes", page_runes),
         ("equip", page_equip), ("relic", page_relic), ("board", page_board), ("travel", page_travel), ("boss", page_boss), ("people", page_people),
         ("stats", page_stats), ("market", page_market)]


def main():
    if len(sys.argv) < 2:
        print(__doc__)
        sys.exit(1)
    vg.FONT_DIR = os.path.dirname(os.path.abspath(sys.argv[1]))
    os.makedirs(OUT, exist_ok=True)
    prev = sys.argv[sys.argv.index("--preview") + 1] if "--preview" in sys.argv else None
    if prev:
        os.makedirs(prev, exist_ok=True)
    for name, fn in PAGES:
        img = fn().final()
        img.save(os.path.join(OUT, "book_" + name + ".png"))
        if prev:
            img.resize((img.size[0] * 3, img.size[1] * 3), Image.NEAREST).save(os.path.join(prev, "book_" + name + ".png"))
        print("book", name, img.size)


if __name__ == "__main__":
    main()
