#!/usr/bin/env python3
"""2026-12-21 새 메인 이야기 서장 · 1장 인물 스킨 (64 × 64 플레이어 스킨 — god_npc_kit.Skin, 모양을 값으로 정하는 마을 사람 틀).

- nopsae    길드장 높새 — 짧은 짙은 갈색 머리 · 짧은 수염 · 금 테를 두른 남색 외투 · 넓은 팔
- ine       쌀 상인 이네 (번개 나라) — 올림머리 검은 머리 · 연두 겉옷 (짙은 초록 띠) · 가는 팔
- lara      떡장수 라라 — 꿀빛 긴 머리 · 호박빛 눈 · 주황 옷 위 흰 앞치마 · 가는 팔
- hanui     하늬 (뱃사람의 딸) — 갈색 말총머리 · 빨간 리본 · 남색 깃 흰 윗옷 · 가는 팔
- sig       북쪽에서 온 소녀 시그 (시그리드가 정체를 숨김) — 깊은 잿빛 두건 · 은빛 앞머리 · 얼음빛 눈 · 흰 털 테 망토 · 가는 팔
- clerk     길드 출장소 직원 — 밝은 갈색 머리 · 흰 셔츠 위 길드 남색 조끼 · 넓은 팔
- father    도적의 아버지 — 헝클어진 머리 · 덥수룩한 수염 · 기운 갈색 옷 · 넓은 팔
- citizen_a ~ citizen_d  한마당 시민 (시민 회의 연출)

게임: textures/entity/god/<이름>.png (NPC 스킨 — FieldSetup.mainNpc · 연출 배우 RigActor).
python3 tools/story_skins.py [--preview 그림.png]
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from god_npc_kit import Skin  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg", "textures", "entity", "god")

SHADE = {"top": 1.08, "front": 1.0, "left": 0.9, "right": 0.9, "back": 0.84, "bottom": 0.72}


def hexrgb(c):
    c = c.lstrip("#")
    return tuple(int(c[i:i + 2], 16) for i in (0, 2, 4))


def tone(c, k):
    r, g, b = hexrgb(c) if isinstance(c, str) else c
    return tuple(max(0, min(255, int(v * k))) for v in (r, g, b))


class Folk:
    """마을 사람 스킨: 값 (머리 모양 · 색 · 옷) 으로 그림"""

    def __init__(self, slim, seed):
        self.s = Skin(slim)
        self.rnd = random.Random(seed)

    def paint(self, part, face, x, y, c, layer=0, noise=4):
        n = self.rnd.randint(-noise, noise)
        col = tone(c, SHADE[face])
        col = tuple(max(0, min(255, v + n)) for v in col)
        self.s.set(part, face, x, y, col, layer)

    def part(self, part, c, layer=0, faces=("top", "bottom", "right", "front", "left", "back"), rows=None, noise=4):
        for f in faces:
            u, v, w, h = self.s.rect(part, f, layer)
            for y in range(h):
                if rows is not None and y not in rows:
                    continue
                for x in range(w):
                    self.paint(part, f, x, y, c, layer, noise)

    def face(self, skin, hair, eyes, style="short", beard=None, cheeks=None, brow=None, mouth=None):
        S = skin
        self.part("head", hair)
        # 얼굴 (앞): 머리 위 두 줄 · 눈 줄 3 · 입 줄 6
        for y in range(2, 8):
            for x in range(8):
                self.paint("head", "front", x, y, S)
        if style in ("long", "ponytail", "bun", "hood"):
            for y in range(2, 5):
                self.paint("head", "front", 0, y, hair)
                self.paint("head", "front", 7, y, hair)
        if style == "long":
            for y in range(5, 8):
                self.paint("head", "front", 0, y, hair)
                self.paint("head", "front", 7, y, hair)
        b = brow or tone(hair, 0.7)
        for x in (1, 2, 5, 6):
            self.paint("head", "front", x, 2, b if style != "hood" else S, noise=2)
        white = (240, 238, 232)
        for (x, c) in ((1, white), (2, eyes), (5, eyes), (6, white)):
            self.paint("head", "front", x, 3, c, noise=1)
        self.paint("head", "front", 2, 4, tone(eyes, 0.7), noise=1)
        self.paint("head", "front", 5, 4, tone(eyes, 0.7), noise=1)
        self.paint("head", "front", 3, 5, tone(S, 0.86))
        self.paint("head", "front", 4, 5, tone(S, 0.86))
        m = mouth or tone(S, 0.72)
        self.paint("head", "front", 3, 6, m, noise=2)
        self.paint("head", "front", 4, 6, m, noise=2)
        if cheeks:
            self.paint("head", "front", 1, 5, cheeks, noise=2)
            self.paint("head", "front", 6, 5, cheeks, noise=2)
        if beard:
            for (x, y) in ((0, 5), (7, 5), (0, 6), (1, 6), (2, 6), (5, 6), (6, 6), (7, 6), (0, 7), (1, 7), (2, 7), (3, 7), (4, 7), (5, 7), (6, 7), (7, 7), (2, 5), (5, 5)):
                self.paint("head", "front", x, y, beard, noise=6)
        # 옆: 짧은 머리는 귀 아래 살색
        for f in ("left", "right"):
            for y in range(8):
                for x in range(8):
                    short_face = style == "short" and y >= 3 and ((f == "right" and x >= 5) or (f == "left" and x <= 2))
                    if short_face:
                        self.paint("head", f, x, y, S)
            if beard:
                for y in (5, 6, 7):
                    for x in range(8):
                        if (f == "right" and x >= 5) or (f == "left" and x <= 2):
                            self.paint("head", f, x, y, beard, noise=6)
        for x in range(8):
            for y in range(8):
                if y >= 2 and 1 <= x <= 6:
                    self.paint("head", "bottom", x, y, tone(S, 0.9))

    def body(self, shirt, pants, boots, belt=None, collar=None, trim=None, sleeves=None, hands=None, apron=None, vest=None, patches=None):
        self.part("body", shirt)
        self.part("rarm", sleeves or shirt)
        self.part("larm", sleeves or shirt)
        self.part("rleg", pants)
        self.part("lleg", pants)
        for leg in ("rleg", "lleg"):
            self.part(leg, boots, faces=("front", "back", "left", "right", "bottom"), rows=range(9, 12))
        hand = hands or "#d9a680"
        for arm in ("rarm", "larm"):
            self.part(arm, hand, faces=("front", "back", "left", "right", "bottom"), rows=range(10, 12))
        if collar:
            for (x, y) in ((3, 0), (4, 0), (2, 0), (5, 0), (3, 1), (4, 1)):
                self.paint("body", "front", x, y, collar)
        if belt:
            self.part("body", belt, faces=("front", "back", "left", "right"), rows=[8])
            self.paint("body", "front", 3, 8, "#d9b45a", noise=2)
            self.paint("body", "front", 4, 8, "#d9b45a", noise=2)
        if trim:
            for y in range(12):
                self.paint("body", "front", 3, y, trim, noise=2)
            self.part("body", trim, faces=("front", "back", "left", "right"), rows=[11])
            for arm in ("rarm", "larm"):
                self.part(arm, trim, faces=("front", "back", "left", "right"), rows=[9])
        if vest:
            for y in range(1, 11):
                for x in (0, 1, 2, 5, 6, 7):
                    self.paint("body", "front", x, y, vest)
            self.part("body", vest, faces=("back", "left", "right"), rows=range(1, 11))
        if apron:
            for y in range(4, 12):
                for x in range(1, 7):
                    self.paint("body", "front", x, y, apron, noise=3)
            for leg in ("rleg", "lleg"):
                for y in range(0, 7):
                    for x in range(4):
                        if (leg == "rleg" and x >= 1) or (leg == "lleg" and x <= 2):
                            self.paint(leg, "front", x, y, apron, noise=3)
            self.paint("body", "front", 2, 4, tone(apron, 0.8))
            self.paint("body", "front", 5, 4, tone(apron, 0.8))
        if patches:
            for (part, f, x, y) in patches:
                self.paint(part, f, x, y, tone(shirt, 0.7), noise=8)

    def save(self, name):
        os.makedirs(OUT, exist_ok=True)
        self.s.save(os.path.join(OUT, name + ".png"))
        return self.s


# ------------------------------------------------------------ 인물

def nopsae():
    f = Folk(False, 101)
    f.face("#d8a47e", "#3b2a20", "#3b5a7a", style="short", beard="#4a3828")
    f.body("#2e3b5e", "#3a3a44", "#1e1a1a", belt="#5a3a22", collar="#e8dcc0", trim="#d9b45a", hands="#d8a47e")
    return f.save("nopsae")


def ine():
    f = Folk(True, 102)
    f.face("#efcdb0", "#1c1a20", "#3a2a1e", style="bun", cheeks="#e6a8a0")
    # 올림머리: 머리 위 뒤쪽에 겉 겹 덩어리
    for x in range(2, 6):
        for y in range(0, 3):
            f.paint("head", "back", x, y, "#2a2630", layer=1)
    for x in range(2, 6):
        for y in range(5, 8):
            f.paint("head", "top", x, y, "#2a2630", layer=1)
    f.body("#9cc7a4", "#36574a", "#6a4a2c", belt="#3e6b57", collar="#f0ece0", sleeves="#a8d0b0", hands="#efcdb0")
    return f.save("ine")


def lara():
    f = Folk(True, 103)
    f.face("#f2d2b8", "#e7b54a", "#d98e1e", style="long", cheeks="#f0a090", mouth="#c46a60")
    f.body("#e07a3f", "#8a4a2a", "#5a3a22", collar="#f4e6c8", apron="#f6f2e8", hands="#f2d2b8")
    # 머리에 작은 쌀알 장식 (반짝)
    for (x, y) in ((1, 1), (6, 0)):
        f.paint("head", "front", x, y, "#fff6d8", noise=1)
    return f.save("lara")


def hanui():
    f = Folk(True, 104)
    f.face("#e6bc98", "#7a4b2a", "#5a3a22", style="ponytail", cheeks="#e09888")
    # 말총: 뒤 · 겉 겹 아래로
    for y in range(2, 8):
        for x in (3, 4):
            f.paint("head", "back", x, y, "#6a3f22", layer=1)
    for x in (2, 5):
        f.paint("head", "back", x, 2, "#c83a32", layer=1)  # 빨간 리본
    f.body("#f2f0ea", "#2f4a7a", "#5a3a22", collar="#2f4a7a", trim=None, sleeves="#f2f0ea", hands="#e6bc98")
    for x in range(8):
        f.paint("body", "front", x, 0, "#2f4a7a")
        f.paint("body", "back", x, 0, "#2f4a7a")
        f.paint("body", "back", x, 1, "#2f4a7a")
    f.paint("body", "front", 3, 2, "#c83a32")
    f.paint("body", "front", 4, 2, "#c83a32")
    return f.save("hanui")


def sig():
    f = Folk(True, 105)
    f.face("#ebd3c3", "#3a4256", "#6fc6f2", style="hood")
    # 두건 아래 은빛 앞머리
    for x in (1, 2, 5, 6):
        f.paint("head", "front", x, 2, "#e4e8f0", noise=2)
    for x in range(8):
        f.paint("head", "front", x, 1, "#2c3242", noise=2)
    # 겉 겹 두건 (얼굴 창만 비움)
    for face in ("top", "left", "right", "back"):
        u, v, w, h = f.s.rect("head", face, 1)
        for y in range(h):
            for x in range(w):
                f.paint("head", face, x, y, "#3a4256", layer=1, noise=5)
    for y in range(8):
        for x in range(8):
            if y <= 1 or x == 0 or x == 7:
                f.paint("head", "front", x, y, "#323a4c", layer=1, noise=5)
    f.body("#4b5568", "#2c3242", "#3a2e2a", belt="#5a4a3a", collar="#f4f4f2", sleeves="#4b5568", hands="#ebd3c3")
    # 흰 털 테 (어깨 · 단)
    f.part("body", "#f4f4f2", faces=("front", "back", "left", "right"), rows=[0], noise=6)
    for arm in ("rarm", "larm"):
        f.part(arm, "#f4f4f2", faces=("front", "back", "left", "right", "top"), rows=[0], noise=6)
    return f.save("sig")


def clerk():
    f = Folk(False, 106)
    f.face("#e8c09c", "#9a6a3c", "#4a6a8a", style="short")
    f.body("#f2efe6", "#4a4a52", "#2a2422", belt="#5a3a22", vest="#2e4a7a", hands="#e8c09c")
    return f.save("clerk")


def father():
    f = Folk(False, 107)
    f.face("#c9946e", "#4a3a2c", "#3a2a20", style="short", beard="#5a4636")
    for x in (0, 3, 6):
        f.paint("head", "front", x, 0, "#3a2c20", noise=8)
        f.paint("head", "front", x + 1, 1, "#5a4836", noise=8)
    f.body("#7a5a3a", "#4a3e30", "#3a2a1e", belt="#3a2818", hands="#c9946e",
           patches=[("body", "front", 1, 3), ("body", "front", 2, 3), ("body", "front", 6, 7), ("rarm", "front", 1, 5), ("rleg", "front", 2, 4),
                    ("lleg", "front", 1, 6), ("body", "back", 4, 5)])
    return f.save("father")


CITIZENS = [
    ("citizen_a", False, "#d8a47e", "#5a3a22", "#4a6a3a", "#6a7a4a", "#4a4234"),
    ("citizen_b", True, "#f0d0b4", "#c89a50", "#7a3a5a", "#8a5a7a", "#3a3240"),
    ("citizen_c", False, "#b88060", "#1e1a1a", "#3a5a8a", "#8a7a5a", "#3a3a3a"),
    ("citizen_d", True, "#e8c4a4", "#8a3a22", "#a8743a", "#d8c8a0", "#5a4a3a"),
]


def citizens():
    out = []
    for i, (name, slim, skin, hair, shirt, accent, pants) in enumerate(CITIZENS):
        f = Folk(slim, 200 + i)
        f.face(skin, hair, "#3a2a20", style="long" if slim else "short", beard=("#3a2a20" if name == "citizen_c" else None),
               cheeks="#e0a090" if slim else None)
        f.body(shirt, pants, "#3a2a1e", belt="#5a3a22", collar=accent, hands=skin)
        out.append(f.save(name))
    return out


ALL = [nopsae, ine, lara, hanui, sig, clerk, father]


def main():
    skins = [fn() for fn in ALL] + citizens()
    if "--preview" in sys.argv:
        from PIL import Image
        out = sys.argv[sys.argv.index("--preview") + 1]
        sheet = Image.new("RGBA", (64 * len(skins), 64), (60, 60, 70, 255))
        for i, s in enumerate(skins):
            sheet.alpha_composite(s.img, (64 * i, 0))
        sheet.resize((sheet.size[0] * 3, 192), Image.NEAREST).save(out)
        print("preview", out)
    print("story skins:", len(skins))


if __name__ == "__main__":
    main()
