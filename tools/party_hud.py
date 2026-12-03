#!/usr/bin/env python3
"""2026-12-03 파티 창 그림 (VanillaPartyHud — 화면 왼쪽 가장자리 가운데, 사용자 "파티는 왼쪽에 체력하고 닉네임 플레이어 머리 스킨이 보이게"):
파티원 한 사람의 틀 120 × 26 — 바탕 판 · 왼쪽 띠 (파티장 금빛 · 파티원 초록 · 쓰러짐 빨강 · 접속 끊김 회색) · 머리 틀 (머리는 글자 속 플레이어 머리 —
셰이더가 16 × 16 으로) · 파티장 왕관 · 체력 막대 틀 · 채움 조각 (흰색 — 글자 색으로 물들임: 초록 · 노랑 · 빨강) · 보호막 줄 · 쓰러짐 · 접속 끊김 덮개.

python3 tools/party_hud.py   → src/main/resources/mmorpg/vanilla/gui/party/*.png + party.json

자리 (틀 왼쪽 위 기준 — 액션바 글자 줄 위가 틀 위: 셰이더 core/text.vsh 가 틀을 화면 왼쪽 가장자리로 옮김):
  비트맵 글자의 위 = 글자 줄 위 + 7 − ascent → 틀 안의 y 에 두려면 ascent = 7 − y (그림 높이 ≥ ascent 여야 함 — 모자라면 아래를 투명하게 늘림)
party.json: providers (글꼴 rpg:party 의 제공자 목록) · glyphs {이름: [글자, 나아감]} · strips (조각 너비) · 자리 상수 (VanillaPartyHud 와 같음)
"""
import json
import os

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "src", "main", "resources", "mmorpg", "vanilla", "gui", "party")
NS = "rpg"

FRAME_W, FRAME_H = 120, 26
BAR_X, BAR_Y, BAR_W, BAR_H = 24, 15, 66, 7
STRIPS = [1, 2, 4, 8, 16, 32, 64]
# 그림 → (x, y) 틀 안의 왼쪽 위
PLACE = {
    "panel": (0, 0),
    "accent": (1, 3),
    "head_frame": (3, 4),
    "head_cover": (4, 5),
    "crown": (8, 0),
    "bar_frame": (BAR_X - 1, BAR_Y - 1),
    "fill": (BAR_X, BAR_Y),
    "shield": (BAR_X, BAR_Y + BAR_H - 2),
    "bubble": (15, 1),
}

# 2026-12-03 파티 채팅 (사용자 "파티 챗도 구현하고 싶음"): 채팅 줄 앞 파티 표시 (초록 말풍선, 글자 줄 높이 8 · ascent 7) ·
# 파티 창의 말풍선 (말한 파티원의 머리 틀 오른쪽 위 — 3초)
CHAT_ICON = [  # 2026-12-03 2판: 초록 말풍선 (CI 47099837952 — 사람 둘 모양은 실제 크기에서 막대로 보였음)
    ".GGGGGGG.",
    "GGGGGGGGG",
    "GGdGdGdGG",
    "GGGGGGGGG",
    ".GGGGGGG.",
    "...GG....",
    "..G......",
    ".........",
]
BUBBLE = [
    ".######.",
    "########",
    "#d#d#d##",
    "########",
    ".######.",
    ".##.....",
    ".#......",
]


def rounded(w, h, r, fill_top, fill_bottom, border, highlight=None, shade=None):
    """둥근 모서리 판: 세로 그라데이션 채움 · 테 1px · 안쪽 위 밝은 줄 · 안쪽 아래 어두운 줄"""
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))

    def inside(x, y):
        for cx, cy in ((r, r), (w - 1 - r, r), (r, h - 1 - r), (w - 1 - r, h - 1 - r)):
            if (x < r and y < r and cx == r and cy == r) or (x > w - 1 - r and y < r and cx == w - 1 - r and cy == r) \
                    or (x < r and y > h - 1 - r and cx == r and cy == h - 1 - r) or (x > w - 1 - r and y > h - 1 - r and cx == w - 1 - r and cy == h - 1 - r):
                return (x - cx) ** 2 + (y - cy) ** 2 <= r * r + 0.5
        return True

    for y in range(h):
        t = y / max(1, h - 1)
        col = tuple(int(round(fill_top[i] + (fill_bottom[i] - fill_top[i]) * t)) for i in range(4))
        for x in range(w):
            if not inside(x, y):
                continue
            edge = not inside(x - 1, y) or not inside(x + 1, y) or not inside(x, y - 1) or not inside(x, y + 1) \
                or x == 0 or y == 0 or x == w - 1 or y == h - 1
            if edge:
                img.putpixel((x, y), border)
            elif highlight and y == 1:
                img.putpixel((x, y), highlight)
            elif shade and y == h - 2:
                img.putpixel((x, y), shade)
            else:
                img.putpixel((x, y), col)
    return img


def crown():
    """파티장 왕관 9 × 6 (금빛 · 어두운 테) — 높이 8 로 늘림 (ascent 7 ≤ 높이)"""
    rows = [
        "#...#...#",
        "##.###.##",
        "#########",
        "#########",
        "#.#.#.#.#",
        "#########",
    ]
    gold, dark, gem = (255, 214, 90, 255), (120, 72, 10, 255), (255, 120, 90, 255)
    img = Image.new("RGBA", (9, 8), (0, 0, 0, 0))
    body = {(x, y) for y, row in enumerate(rows) for x, c in enumerate(row) if c == "#"}
    for (x, y) in body:
        img.putpixel((x, y), gold if y < 4 else (230, 170, 50, 255))
    for (x, y) in [(4, 3)]:
        img.putpixel((x, y), gem)
    # 아래 테 (어두운)
    for x in range(9):
        if (x, 5) in body:
            img.putpixel((x, 5), dark)
    return img


def strip(w, h, kind):
    """흰 조각 (글자 색으로 물들임): fill = 위 두 줄이 더 밝은 윤기, shield = 고른 흰색"""
    img = Image.new("RGBA", (64, h), (0, 0, 0, 0))
    for y in range(h):
        if kind == "fill":
            v = 255 if y < 2 else (232 if y < h - 1 else 196)
        else:
            v = 255
        for x in range(w):
            img.putpixel((x, y), (v, v, v, 255))
    return img


def pixels(rows, colors):
    img = Image.new("RGBA", (len(rows[0]), len(rows)), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c in colors:
                img.putpixel((x, y), colors[c])
    return img


def advance(img):
    bb = img.getchannel("A").getbbox()
    return 1 if not bb else bb[2] + 1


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
        if img.size[1] < 7 - y:  # ascent ≤ 높이
            big = Image.new("RGBA", (img.size[0], 7 - y), (0, 0, 0, 0))
            big.alpha_composite(img, (0, 0))
            img = big
        img.save(os.path.join(OUT, name + ".png"))
        ch = take()
        providers.append({"type": "bitmap", "file": f"{NS}:gui/party/{name}.png", "height": img.size[1], "ascent": 7 - y, "chars": [ch]})
        glyphs[name] = [ch, advance(img)]

    single("panel", rounded(FRAME_W, FRAME_H, 2, (26, 30, 48, 205), (10, 12, 22, 215), (72, 82, 120, 235),
                            highlight=(120, 132, 180, 150), shade=(4, 5, 10, 200)), PLACE["panel"][1])
    accent = Image.new("RGBA", (2, 20), (0, 0, 0, 0))
    for y in range(20):
        a = 255 if 2 <= y <= 17 else 150
        for x in range(2):
            accent.putpixel((x, y), (255, 255, 255, a if x == 0 else int(a * 0.55)))
    single("accent", accent, PLACE["accent"][1])
    single("head_frame", rounded(18, 18, 1, (6, 7, 12, 240), (6, 7, 12, 240), (150, 160, 205, 255)), PLACE["head_frame"][1])
    cover = Image.new("RGBA", (16, 16), (255, 255, 255, 150))
    single("head_cover", cover, PLACE["head_cover"][1])
    single("crown", crown(), PLACE["crown"][1])
    single("bar_frame", rounded(BAR_W + 2, BAR_H + 2, 1, (6, 6, 12, 235), (14, 14, 24, 235), (64, 70, 98, 255)), PLACE["bar_frame"][1])

    # 채움 · 보호막 조각 (한 장에 너비별로 — 칸 64)
    for kind, h, (x0, y0) in (("fill", BAR_H, PLACE["fill"]), ("shield", 2, PLACE["shield"])):
        pieces = [strip(w, h, kind) for w in STRIPS]
        sheet = Image.new("RGBA", (64 * len(pieces), h), (0, 0, 0, 0))
        for i, g in enumerate(pieces):
            sheet.alpha_composite(g, (i * 64, 0))
        sheet.save(os.path.join(OUT, kind + ".png"))
        chars = "".join(take() for _ in pieces)
        providers.append({"type": "bitmap", "file": f"{NS}:gui/party/{kind}.png", "height": h, "ascent": 7 - y0, "chars": [chars]})
        for w, ch in zip(STRIPS, chars):
            glyphs["%s_%d" % (kind, w)] = [ch, w + 1]

    # 채팅 줄 앞 파티 표시 (글자 줄 위가 그림 위 — ascent 7) · 말풍선 (틀 안 자리)
    single("chat_icon", pixels(CHAT_ICON, {"G": (90, 215, 130, 255), "d": (20, 70, 40, 255)}), 0)
    single("bubble", pixels(BUBBLE, {"#": (246, 246, 255, 255), "d": (88, 98, 132, 255)}), PLACE["bubble"][1])

    meta = {"providers": providers, "glyphs": glyphs, "strips": STRIPS, "frame": [FRAME_W, FRAME_H],
            "bar": [BAR_X, BAR_Y, BAR_W, BAR_H], "place": PLACE}
    with open(os.path.join(OUT, "party.json"), "w", encoding="utf-8") as f:
        json.dump(meta, f, ensure_ascii=False, separators=(",", ":"))
    # 미리 보기 (작업 폴더 — 팩에는 넣지 않음): 세 틀 (파티장 · 파티원 · 쓰러짐)
    print("party glyphs", len(glyphs), "providers", len(providers))


if __name__ == "__main__":
    main()
