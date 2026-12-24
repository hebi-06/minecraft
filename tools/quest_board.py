"""2026-12-24 의뢰 게시판 모델 (quest.QuestBoard — 섬 마을 이동 지점 곁): 나무 기둥 둘 · 지붕 · 어두운 코르크판 · 압정으로 꽂은 종이 일곱 (크림 · 금 · 연두).

만드는 것 (src/main/resources/assets/rpg):
  items/board/quest_board.json · models/item/board/quest_board.json · textures/item/board/quest_board.png (64 × 64 — 1 텍셀 = 모델 1칸, 블록과 같은 결)

모델: x −10 ~ 26 (36칸 = 2.25블록) · y 0 ~ 33 · 정면 = 남 (+z). 서버가 1.25 배 · 이동 지점 쪽으로 돌림.

python3 tools/quest_board.py
"""
import json
import os

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg")

W = H = 64
OUT = (12, 8, 6, 255)
WOOD = [(70, 46, 26), (86, 57, 33), (101, 68, 40), (118, 80, 47)]
ROOF = [(96, 36, 30), (122, 48, 38), (146, 62, 46), (168, 80, 58)]
CORK = [(50, 38, 30), (58, 45, 35), (66, 52, 40), (44, 33, 26)]
CREAM = [(208, 196, 166), (226, 214, 184), (240, 230, 204), (250, 244, 226)]
GOLD = [(176, 128, 46), (204, 156, 64), (226, 182, 86), (246, 214, 128)]
GREEN = [(108, 150, 86), (128, 172, 102), (150, 192, 118), (178, 214, 146)]
PIN = (202, 52, 44, 255)
PIN_HI = (246, 120, 104, 255)
INK = (70, 56, 46, 255)
RED = (172, 40, 36, 255)


class Tex:
    def __init__(self):
        self.im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        self.seed = 11

    def rnd(self, n):
        self.seed = (self.seed * 1103515245 + 12345) & 0x7FFFFFFF
        return self.seed % n

    def put(self, x, y, c):
        if 0 <= x < W and 0 <= y < H:
            self.im.putpixel((x, y), tuple(c[:3]) + (c[3] if len(c) > 3 else 255,))

    def wood(self, x0, y0, w, h, vertical=False, pal=WOOD):
        """나뭇결 판 (vertical = 결이 세로)"""
        for y in range(h):
            for x in range(w):
                along = y if vertical else x
                across = x if vertical else y
                v = 2
                if (across + (along // 5)) % 4 == 0:
                    v = 1
                if self.rnd(9) == 0:
                    v = 3
                if (along * 7 + across * 3) % 13 == 0:
                    v = 0
                self.put(x0 + x, y0 + y, pal[v])

    def frame(self, x0, y0, w, h):
        """판 테 (2텍셀 — 위 · 왼쪽 밝게)"""
        for x in range(w):
            for k in range(2):
                self.put(x0 + x, y0 + k, WOOD[3 - k])
                self.put(x0 + x, y0 + h - 1 - k, WOOD[0 + k])
        for y in range(h):
            for k in range(2):
                self.put(x0 + k, y0 + y, WOOD[3 - k] if y < h - 2 else WOOD[1])
                self.put(x0 + w - 1 - k, y0 + y, WOOD[0 + k])

    def cork(self, x0, y0, w, h):
        for y in range(h):
            for x in range(w):
                v = 1
                r = self.rnd(17)
                if r == 0:
                    v = 2
                elif r == 1:
                    v = 3
                elif r == 2:
                    v = 0
                self.put(x0 + x, y0 + y, CORK[v])
        for x in range(w):
            self.put(x0 + x, y0, CORK[3])

    def note(self, x0, y0, w, h, pal, pict=None, seal=False, badge=False):
        """종이 (w × h): 접힌 귀 · 그림자 · 가는 글 줄 · 그림 (pict) · 압정 (왼쪽 위)"""
        for y in range(h):
            for x in range(w):
                if x >= w - 2 and y < 2 - (w - 1 - x):
                    continue
                v = 2
                if y == h - 1 or x == w - 1:
                    v = 0
                elif x == 0 or y == 0:
                    v = 3
                self.put(x0 + x, y0 + y, pal[v])
        self.put(x0 + w - 2, y0 + 1, pal[1])
        self.put(x0 + w - 1, y0 + 1, pal[0])
        # 글 줄 (그림이 없는 종이만)
        for ly in (range(y0 + h - 3, y0 + 1, -2) if not pict else ()):
            if ly < y0 + h // 2 + 1:
                break
            for x in range(x0 + 1, x0 + w - 2):
                if (x + ly) % 5 != 0:
                    self.put(x, ly, pal[0])
        if pict:
            for dy, row in enumerate(pict):
                for dx, ch in enumerate(row):
                    if ch != ".":
                        self.put(x0 + (w - len(row)) // 2 + dx, y0 + 2 + dy, {"#": INK, "r": RED, "g": (60, 110, 60, 255), "w": (240, 240, 240, 255)}[ch])
        self.put(x0 + 1, y0, PIN)
        self.put(x0 + 1, y0 - 1 if y0 > 0 else y0, PIN_HI)
        if seal:
            for (dx, dy) in ((0, 0), (1, 0), (0, 1), (1, 1)):
                self.put(x0 + w - 3 + dx, y0 + h - 3 + dy, RED if (dx, dy) != (0, 0) else (214, 70, 60, 255))
        if badge:
            self.put(x0 + w - 2, y0 + 2, (60, 110, 160, 255))
            self.put(x0 + w - 3, y0 + 2, (60, 110, 160, 255))


SWORD = ["...#", "..#.", "##..", ".#.."]
SKULL = [".##.", "#ww#", ".##."]
CROWN = ["#.#.#", "#####"]
SACK = [".#.", "###", "###"]
WHEAT = [".#.", "#g#", ".g."]


def build():
    t = Tex()
    # 판 앞 (32 × 20) · 판 뒤 (32 × 20)
    t.cork(0, 0, 32, 20)
    t.frame(0, 0, 32, 20)
    t.wood(32, 0, 32, 20)
    # 종이 (판 앞 위에 그림 — 앞면만): 그림이 든 종이 일곱
    t.note(3, 3, 7, 7, CREAM, SWORD)
    t.note(11, 2, 6, 8, CREAM, WHEAT, badge=True)
    t.note(18, 3, 8, 7, GOLD, CROWN, seal=True)
    t.note(26, 2, 4, 6, CREAM)
    t.note(4, 11, 6, 6, GREEN, SACK, badge=True)
    t.note(12, 11, 7, 7, CREAM, SKULL)
    t.note(21, 11, 7, 7, GOLD, SWORD, seal=True)
    # 기둥 (2 × 34 세로 결) · 지붕 판 (40 × 6) · 지붕 끝
    t.wood(0, 20, 4, 34, vertical=True)
    t.wood(4, 20, 4, 34, vertical=True)
    t.wood(8, 20, 40, 6, pal=ROOF)
    for x in range(8, 48, 4):
        t.put(x, 20, ROOF[0])
    t.wood(8, 26, 40, 4)
    t.wood(48, 20, 16, 16)
    # 이름판 (지붕 밑 가운데 — 12 × 4, 금 글씨 줄)
    for y in range(36, 40):
        for x in range(48, 60):
            t.put(x, y, WOOD[1] if y in (36, 39) else WOOD[0])
    for x in range(50, 58):
        if x % 2 == 0:
            t.put(x, 37, GOLD[3])
            t.put(x, 38, GOLD[1])
    return t.im


def face(u0, v0, u1, v1, tex="#t"):
    return {"uv": [u0 / 4, v0 / 4, u1 / 4, v1 / 4], "texture": tex}


def model():
    """모델 (64 텍셀 그림 — uv 는 0 ~ 16 단위라 ÷ 4)"""
    els = []

    def box(frm, to, faces, rot=None):
        e = {"from": frm, "to": to, "faces": faces}
        if rot:
            e["rotation"] = rot
        els.append(e)

    post = {d: face(0, 20, 2, 54) for d in ("north", "south", "east", "west")}
    post["up"] = face(0, 20, 2, 22)
    post["down"] = face(0, 20, 2, 22)
    box([-9, 0, 7], [-7, 31, 9], post)
    box([23, 0, 7], [25, 31, 9], {**post, **{d: face(4, 20, 6, 54) for d in ("north", "south", "east", "west")}})
    # 판 (32 × 20 × 1)
    box([-8, 9, 7.5], [24, 29, 8.5], {"south": face(0, 0, 32, 20), "north": face(32, 0, 64, 20), "up": face(32, 0, 64, 1), "down": face(32, 19, 64, 20),
                                      "east": face(32, 0, 33, 20), "west": face(63, 0, 64, 20)})
    # 지붕 (두 쪽 — 22.5° 기울임) · 용마루
    roof_faces = {"up": face(8, 20, 48, 26), "down": face(8, 26, 48, 30), "south": face(8, 20, 48, 21), "north": face(8, 20, 48, 21),
                  "east": face(8, 20, 14, 21), "west": face(8, 20, 14, 21)}
    box([-10.5, 30, 8], [26.5, 31, 12.5], roof_faces, {"angle": 22.5, "axis": "x", "origin": [8, 31, 8]})
    box([-10.5, 30, 3.5], [26.5, 31, 8], roof_faces, {"angle": -22.5, "axis": "x", "origin": [8, 31, 8]})
    box([-10.5, 31, 7.4], [26.5, 32, 8.6], {d: face(8, 26, 48, 27) for d in ("north", "south", "east", "west", "up", "down")})
    # 이름판 (지붕 밑 앞)
    box([2, 29, 8.4], [14, 31, 9], {"south": face(48, 36, 60, 40), "north": face(48, 36, 60, 40), "up": face(48, 36, 60, 37), "down": face(48, 39, 60, 40),
                                     "east": face(48, 36, 49, 40), "west": face(59, 36, 60, 40)})
    # 판 밑 받침 (가로대)
    box([-8, 7.5, 7.25], [24, 9, 8.75], {d: face(8, 26, 48, 28) for d in ("north", "south", "east", "west", "up", "down")})
    return {
        "credit": "tools/quest_board.py — 의뢰 게시판 (나무 기둥 · 지붕 · 코르크판 · 종이 일곱)",
        "texture_size": [64, 64],
        "textures": {"t": "rpg:item/board/quest_board", "particle": "rpg:item/board/quest_board"},
        "elements": els,
        "display": {"gui": {"rotation": [20, -30, 0], "translation": [0, -1, 0], "scale": [0.4, 0.4, 0.4]},
                    "fixed": {"scale": [0.5, 0.5, 0.5]}},
    }


def main():
    tex_dir = os.path.join(ASSETS, "textures", "item", "board")
    model_dir = os.path.join(ASSETS, "models", "item", "board")
    item_dir = os.path.join(ASSETS, "items", "board")
    for d in (tex_dir, model_dir, item_dir):
        os.makedirs(d, exist_ok=True)
    build().save(os.path.join(tex_dir, "quest_board.png"))
    json.dump(model(), open(os.path.join(model_dir, "quest_board.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    json.dump({"model": {"type": "minecraft:model", "model": "rpg:item/board/quest_board"}}, open(os.path.join(item_dir, "quest_board.json"), "w", encoding="utf-8"),
              indent=2)
    print("quest board model · texture")


if __name__ == "__main__":
    main()
