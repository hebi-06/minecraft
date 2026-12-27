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

2026-12-22 (대화창 얼굴 — 이야기 NPC 가 모두 제 얼굴을 갖게, claude/early-story-implementation.md 「남은 NPC 스킨」):
- bran      훈련 조교 브란 — 붉은 갈색 짧은 머리 · 짧은 수염 · 가죽 조끼 · 붉은 띠
- eivind    룬술사 에이빈드 (북쪽) — 잿빛 금발 긴 머리 · 땋은 수염 · 짙은 청록 겉옷에 하늘빛 룬 무늬
- olaf      농부 올라프 (북쪽) — 볏짚빛 머리 · 큰 수염 · 삼베 윗옷 · 푸른 멜빵바지 · 밀짚 모자
- ragnar    대상 우두머리 라그나르 — 모래빛 두건 (붉은 보석) · 검은 수염 · 모래빛 겉옷 · 붉은 띠
- bjorn     늙은 선장 비요른 — 흰 머리 · 흰 큰 수염 · 남색 선장 외투 (놋 단추) · 선장 모자
- skadi     서리 사냥꾼 스카디 — 은빛 긴 머리 · 얼음빛 눈 · 흰 털 테 잿빛 사냥 가죽 · 가는 팔
- vis       검문소 관리 비스 (그라비스의 분신) — 네모난 검은 곱슬 수염 · 호박빛 눈 · 청금석 관복 · 금 도장 하나
- severin   현자 세베린 (바위 나라) — 잿빛 머리 · 다듬은 수염 · 금테 안경 · 돌빛 겉옷 · 모래빛 테
- mare      나그네 마레 (마레아의 분신) — 짙은 청록 긴 머리 · 산호 비녀 · 옥빛 나그네 망토 · 가는 팔
- nurit     거북 시종 느릿 — 초록 거북 얼굴 · 등딱지 · 노란 배딱지 · 시종의 붉은 띠
- yongwang  용왕 — 금 관과 옥 뿔 · 흰 긴 수염 · 금빛 눈 · 청록 용포 (금 테)
- hallgrim  섭정 할그림 — 잿빛 짧은 머리 · 다듬은 수염 · 남색 예복 (은 테) · 흰 털 깃
- niva      고물상 니바 (니바리아의 분신) — 백금빛 머리 · 얼음빛 눈 · 이마의 은 고글 · 기운 코발트 외투 · 주머니
- volva     마탑의 예언자 볼바 (북쪽) — 잿빛 긴 머리 · 흐린 은빛 눈 · 짙은 쪽빛 두건 겉옷 (은빛 별 · 룬) · 호박 목걸이 · 가는 팔

2026-12-24 (튜토리얼 연출 「대장간」 — 군나르가 망치질을 보여 줌 · 대화창 얼굴):
- gunnar    대장장이 군나르 (한마당) — 짙은 적갈색 짧은 머리 · 땋은 큰 수염 · 그을린 얼굴 · 걷어 올린 소매 · 가죽 앞치마 · 두꺼운 가죽 장갑

2026-12-27: fisher (항구 어부 — 노란 비옷 · 장화)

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


# ------------------------------------------------------------ 2026-12-22 남은 이야기 NPC


def hat(f, c, rows=2, band=None, top=True):
    """겉 겹 모자 (위 + 네 옆의 위 rows 줄) — band = 맨 아래 줄 색"""
    if top:
        u, v, w, h = f.s.rect("head", "top", 1)
        for y in range(h):
            for x in range(w):
                f.paint("head", "top", x, y, c, layer=1)
    for face in ("front", "back", "left", "right"):
        for y in range(rows):
            for x in range(8):
                f.paint("head", face, x, y, band if (band and y == rows - 1) else c, layer=1)


def fur(f, c, arms=True):
    """흰 털 테 (어깨 줄 · 소매 끝)"""
    f.part("body", c, faces=("front", "back", "left", "right"), rows=[0], noise=6)
    if arms:
        for arm in ("rarm", "larm"):
            f.part(arm, c, faces=("front", "back", "left", "right", "top"), rows=[0], noise=6)


def bran():
    f = Folk(False, 301)
    f.face("#c98f68", "#7a3a22", "#5a6a72", style="short", beard="#6a3420")
    f.body("#8a8a86", "#3e3a36", "#2a2020", belt="#4a2e1a", vest="#6a4426", sleeves="#8a8a86", hands="#c98f68")
    f.part("body", "#a8322a", faces=("front", "back", "left", "right"), rows=[9])  # 붉은 띠
    for (x, y) in ((1, 3), (6, 3), (1, 6), (6, 6)):
        f.paint("body", "front", x, y, "#4a2e1a", noise=3)  # 조끼 징
    return f.save("bran")


def eivind():
    f = Folk(False, 302)
    f.face("#e8cdb6", "#b8b0a0", "#7ab8d8", style="long", beard="#c8c0b0", brow="#9a9282")
    # 땋은 수염 (가운데 두 줄이 아래로 길게 — 겉 겹)
    for y in (6, 7):
        for x in (3, 4):
            f.paint("head", "front", x, y, "#d8d0c0", layer=1, noise=3)
    f.body("#1f4a4e", "#2a3436", "#2a2220", belt="#5a4630", trim="#c8a24a", sleeves="#1f4a4e", hands="#e8cdb6")
    # 하늘빛 룬 무늬 (겉옷 앞 · 소매)
    for (part, face, x, y) in (("body", "front", 1, 2), ("body", "front", 1, 3), ("body", "front", 2, 3), ("body", "front", 6, 5), ("body", "front", 5, 6),
                               ("body", "front", 6, 6), ("rarm", "front", 1, 4), ("larm", "front", 2, 6), ("body", "back", 3, 4), ("body", "back", 4, 5)):
        f.paint(part, face, x, y, "#7fe6ff", noise=2)
    return f.save("eivind")


def olaf():
    f = Folk(False, 303)
    f.face("#e0a882", "#d8b860", "#4a78a8", style="short", beard="#d0a850", cheeks="#e89a80")
    f.body("#d8c8a0", "#3e5a86", "#4a3422", sleeves="#d8c8a0", hands="#e0a882")
    # 멜빵 (어깨에서 바지까지)
    for y in range(0, 12):
        for x in (1, 6):
            f.paint("body", "front", x, y, "#3e5a86", noise=3)
            f.paint("body", "back", x, y, "#3e5a86", noise=3)
    for y in range(7, 12):
        for x in range(8):
            f.paint("body", "front", x, y, "#3e5a86", noise=3)
    # 밀짚 모자
    hat(f, "#e2c470", rows=2, band="#8a5a2a")
    return f.save("olaf")


def ragnar():
    f = Folk(False, 304)
    f.face("#b07a52", "#1e1a18", "#3a2a1a", style="short", beard="#241c18")
    f.body("#d6c08e", "#6a5236", "#4a3220", belt="#a8322a", collar="#f0e6c8", trim="#c8a24a", sleeves="#d6c08e", hands="#b07a52")
    # 모래빛 두건 (앞 가운데 붉은 보석)
    hat(f, "#e8dcc0", rows=3, band="#c8b48a")
    f.paint("head", "front", 3, 1, "#c8302a", layer=1, noise=1)
    f.paint("head", "front", 4, 1, "#e0b040", layer=1, noise=1)
    # 두건 꼬리 (뒤로 늘어짐)
    for y in range(3, 7):
        f.paint("head", "back", 3, y, "#e8dcc0", layer=1)
        f.paint("head", "back", 4, y, "#d8cca8", layer=1)
    return f.save("ragnar")


def bjorn():
    f = Folk(False, 305)
    f.face("#d29a76", "#e8e8e4", "#6a7a86", style="short", beard="#f0f0ec", brow="#d8d8d4")
    f.body("#1e2a44", "#262630", "#141414", belt="#2a1e14", collar="#f2efe6", trim="#d8b04a", sleeves="#1e2a44", hands="#d29a76")
    # 놋 단추 두 줄
    for y in (2, 4, 6):
        f.paint("body", "front", 2, y, "#e8c860", noise=2)
        f.paint("body", "front", 5, y, "#e8c860", noise=2)
    # 선장 모자 (남색 · 금줄)
    hat(f, "#1a2238", rows=2, band="#d8b04a")
    f.paint("head", "front", 3, 0, "#e8e0c8", layer=1)
    f.paint("head", "front", 4, 0, "#e8e0c8", layer=1)
    return f.save("bjorn")


def skadi():
    f = Folk(True, 306)
    f.face("#f0dccc", "#dfe6ee", "#8fd4f2", style="long", brow="#b8c4d0")
    f.body("#6a7480", "#3a424c", "#e8eaee", belt="#4a3a2a", collar="#f4f4f2", sleeves="#6a7480", hands="#f0dccc")
    fur(f, "#f4f4f2")
    # 등의 활 (어깨에서 허리로 비스듬히)
    for i in range(8):
        f.paint("body", "back", 1 + (i * 6) // 8, 1 + i, "#6a4a2a", noise=2)
    # 땋은 머리 (뒤 · 겉 겹)
    for y in range(4, 8):
        f.paint("head", "back", 3, y, "#e8eef4", layer=1)
        f.paint("head", "back", 4, y, "#cfd8e2", layer=1)
    return f.save("skadi")


def vis():
    f = Folk(False, 307)
    f.face("#c08a64", "#1a1614", "#e8a040", style="short", beard="#1e1816", brow="#1a1614")
    # 네모난 곱슬 수염 (아래 두 줄을 꽉 채움)
    for y in (6, 7):
        for x in range(8):
            f.paint("head", "front", x, y, "#221a16", noise=8)
    f.paint("head", "front", 3, 6, "#7a4a3a")
    f.paint("head", "front", 4, 6, "#7a4a3a")
    f.body("#21408f", "#2a2a36", "#3a2a20", belt="#b8643a", collar="#e2b88a", trim="#d6a93c", sleeves="#21408f", hands="#c08a64")
    # 허리의 금 도장 하나 (찍지 않은)
    f.paint("body", "front", 5, 9, "#f0c860", noise=1)
    f.paint("body", "front", 5, 10, "#b88a30", noise=1)
    # 관리 모자 (짙은 청금석 · 낮게)
    hat(f, "#1a3070", rows=1)
    return f.save("vis")


def severin():
    f = Folk(False, 308)
    f.face("#e2c4a8", "#8c8c8a", "#5a6a5a", style="short", brow="#7a7a78")
    # 다듬은 턱수염 (아래 줄 가운데만)
    for (x, y) in ((2, 7), (3, 7), (4, 7), (5, 7), (3, 6), (4, 6)):
        f.paint("head", "front", x, y, "#a8a8a4", noise=4)
    # 금테 안경 (눈 줄 둘레 — 겉 겹)
    for x in (0, 3, 4, 7):
        f.paint("head", "front", x, 3, "#d8b04a", layer=1, noise=1)
    for x in (1, 2, 5, 6):
        f.paint("head", "front", x, 2, "#d8b04a", layer=1, noise=1)
        f.paint("head", "front", x, 4, "#d8b04a", layer=1, noise=1)
    f.body("#7a7672", "#4a4642", "#3a3028", belt="#5a4a36", trim="#e2b88a", sleeves="#7a7672", hands="#e2c4a8")
    # 측량 끈 (어깨에서 허리 — 모래빛)
    for i in range(9):
        f.paint("body", "front", 6 - (i * 5) // 9, 1 + i, "#e2c08a", noise=2)
    return f.save("severin")


def mare():
    f = Folk(True, 309)
    f.face("#f2dccc", "#123a40", "#3ab8a0", style="long", brow="#0e2e34")
    # 산호 비녀 (머리 옆)
    for (x, y) in ((6, 0), (7, 1)):
        f.paint("head", "right", x - 6 if x > 6 else 1, y + 1, "#f0715f", layer=1, noise=1)
    f.paint("head", "front", 7, 1, "#f0715f", layer=1, noise=1)
    f.body("#2a6a5e", "#1e3a3a", "#5a4030", belt="#dcb85c", collar="#f6f1e6", sleeves="#2a6a5e", hands="#f2dccc")
    # 나그네 망토 (등 · 겉 겹)
    u, v, w, h = f.s.rect("body", "back", 1)
    for y in range(h):
        for x in range(w):
            f.paint("body", "back", x, y, "#24584e", layer=1, noise=4)
    # 진주 목걸이 한 알
    f.paint("body", "front", 4, 1, "#f6f1e6", noise=1)
    return f.save("mare")


def nurit():
    f = Folk(False, 310)
    green = "#7aa45a"
    f.part("head", green)
    for (x, y) in ((1, 3), (6, 3)):
        f.paint("head", "front", x, y, "#1a1a14", noise=1)
    for (x, y) in ((2, 3), (5, 3)):
        f.paint("head", "front", x, y, "#f0f0e0", noise=1)
    for x in range(2, 6):
        f.paint("head", "front", x, 6, "#4a6a34", noise=2)
    for x in range(8):
        f.paint("head", "front", x, 7, "#a8c47a", noise=3)
    f.body("#e6d79a", "#6a8a4a", "#4a5a30", belt="#b8322a", sleeves=green, hands=green)
    for leg in ("rleg", "lleg"):
        f.part(leg, green, faces=("front", "back", "left", "right"), rows=range(0, 9))
    # 등딱지 (뒤 · 옆 — 육각 무늬) + 겉 겹으로 두께
    shell = ("#5a4a22", "#7a6a32", "#8a7a3a")
    for face in ("back", "left", "right"):
        u, v, w, h = f.s.rect("body", face, 1)
        for y in range(h):
            for x in range(w):
                c = shell[(x // 2 + y // 3) % 3] if (x + y) % 4 else "#3a2e14"
                f.paint("body", face, x, y, c, layer=1, noise=3)
    # 배딱지 줄
    for y in (3, 6, 9):
        for x in range(1, 7):
            f.paint("body", "front", x, y, "#c8b878", noise=2)
    return f.save("nurit")


def yongwang():
    f = Folk(False, 311)
    f.face("#e6c8a6", "#e8ecec", "#e8b830", style="long", beard="#f4f4f0", brow="#d8dcdc")
    # 긴 수염 (겉 겹 — 아래로)
    for y in (6, 7):
        for x in range(1, 7):
            f.paint("head", "front", x, y, "#f4f4f0", layer=1, noise=3)
    f.body("#16585e", "#123a40", "#1a1a1a", belt="#c8302a", collar="#dcb85c", trim="#dcb85c", sleeves="#16585e", hands="#e6c8a6")
    # 금 관 (겉 겹 위 두 줄 · 윗면 테두리) + 옥 뿔 (앞 양 끝이 위로) · 이마 옥
    for face in ("front", "back", "left", "right"):
        for x in range(8):
            f.paint("head", face, x, 1, "#dcb85c", layer=1, noise=2)
            if x % 2 == 0:
                f.paint("head", face, x, 0, "#e8c870", layer=1, noise=2)
    u, v, w, h = f.s.rect("head", "top", 1)
    for y in range(h):
        for x in range(w):
            if x in (0, 7) or y in (0, 7):
                f.paint("head", "top", x, y, "#dcb85c", layer=1, noise=2)
    for (x, y) in ((0, 0), (7, 0)):
        f.paint("head", "front", x, y, "#2bae8e", layer=1, noise=2)
        f.paint("head", "front", x, y + 1, "#1e8a70", layer=1, noise=2)
    f.paint("head", "front", 3, 1, "#2bae8e", layer=1, noise=1)
    f.paint("head", "front", 4, 1, "#2bae8e", layer=1, noise=1)
    # 용포 비늘 무늬 (금)
    for (x, y) in ((2, 4), (5, 4), (3, 6), (4, 6), (2, 8), (5, 8)):
        f.paint("body", "front", x, y, "#c8a24a", noise=3)
    return f.save("yongwang")


def hallgrim():
    f = Folk(False, 312)
    f.face("#ecd6c6", "#6a6e74", "#7a98b8", style="short", beard="#7a7e84", brow="#5a5e64")
    f.body("#232c48", "#1a2030", "#141418", belt="#cfd8e4", trim="#cfd8e4", sleeves="#232c48", hands="#ecd6c6")
    fur(f, "#f4f6f8")
    # 은 사슬 (가슴)
    for x in range(1, 7):
        f.paint("body", "front", x, 2 + abs(x - 3.5) // 2, "#cfd8e4", noise=2)
    return f.save("hallgrim")


def niva():
    f = Folk(True, 313)
    f.face("#f4e4da", "#e8e4d8", "#a8e6ff", style="long", brow="#c8c4b8")
    # 이마의 은 고글 (겉 겹)
    for x in range(8):
        f.paint("head", "front", x, 1, "#8a929c", layer=1, noise=2)
    for x in (2, 5):
        f.paint("head", "front", x, 1, "#a8e6ff", layer=1, noise=1)
    for face in ("left", "right", "back"):
        for x in range(8):
            f.paint("head", face, x, 1, "#5a626c", layer=1, noise=2)
    f.body("#3a4a6e", "#2a3040", "#4a3a2c", belt="#6a5236", collar="#f5f8fc", sleeves="#3a4a6e", hands="#f4e4da",
           patches=[("body", "front", 1, 4), ("body", "front", 6, 9), ("rarm", "front", 1, 6), ("larm", "front", 1, 3), ("body", "back", 2, 6)])
    # 주머니 (앞 아래 · 열쇠 하나)
    for (x, y) in ((1, 8), (2, 8), (5, 6), (6, 6)):
        f.paint("body", "front", x, y, "#2a3656", noise=2)
    f.paint("body", "front", 2, 9, "#cfd8e4", noise=1)
    # 흰 목도리 (코발트 줄)
    f.part("body", "#f5f8fc", faces=("front", "back", "left", "right"), rows=[0, 1], noise=3)
    f.paint("body", "front", 3, 1, "#1f4fa8")
    f.paint("body", "front", 4, 0, "#1f4fa8")
    return f.save("niva")


def volva():
    f = Folk(True, 314)
    f.face("#e8d6c8", "#b8b4ae", "#c8d0dc", style="long", brow="#9a968e")
    f.body("#2a2650", "#1e1a3a", "#2a2020", belt="#6a5a3a", collar="#d8a040", sleeves="#2a2650", hands="#e8d6c8")
    # 두건 (겉 겹 — 얼굴 창만 비움, 앞 끝은 은빛 테)
    for face in ("top", "left", "right", "back"):
        u, v, w, h = f.s.rect("head", face, 1)
        for y in range(h):
            for x in range(w):
                f.paint("head", face, x, y, "#2e2a58", layer=1, noise=4)
    for y in range(8):
        for x in range(8):
            if y == 0 or x == 0 or x == 7:
                f.paint("head", "front", x, y, "#c8ccd8" if y == 0 else "#2e2a58", layer=1, noise=3)
    # 은빛 별 · 룬 (겉옷)
    for (part, face, x, y) in (("body", "front", 1, 3), ("body", "front", 6, 6), ("body", "front", 2, 9), ("body", "back", 4, 3), ("body", "back", 2, 8),
                               ("rarm", "front", 1, 7), ("larm", "front", 1, 4)):
        f.paint(part, face, x, y, "#e4e8f4", noise=2)
    # 호박 목걸이
    for x in (2, 3, 4, 5):
        f.paint("body", "front", x, 1 + (1 if x in (3, 4) else 0), "#e0a040", noise=2)
    return f.save("volva")


def gunnar():
    f = Folk(False, 330)
    f.face("#c08060", "#5a2a18", "#3a2a22", style="short", beard="#4a2414", brow="#3a1a0e", mouth="#7a4434")
    # 땋은 수염 (가운데 두 줄이 아래로 길게 — 겉 겹) · 끝의 쇠고리
    for y in (6, 7):
        for x in (3, 4):
            f.paint("head", "front", x, y, "#5a2c18", layer=1, noise=4)
    f.paint("head", "front", 3, 7, "#9a9aa0", layer=1, noise=2)
    f.paint("head", "front", 4, 7, "#9a9aa0", layer=1, noise=2)
    # 그을음 (뺨 · 이마)
    for (x, y) in ((1, 5), (6, 4), (2, 2)):
        f.paint("head", "front", x, y, "#7a5a48", noise=3)
    f.body("#6a2c22", "#3a3028", "#241c18", belt="#3a2416", sleeves="#6a2c22", hands="#3a2a22", apron="#7a5434")
    # 걷어 올린 소매 (팔뚝 살색 — 위 넷은 옷)
    for arm in ("rarm", "larm"):
        f.part(arm, "#c08060", faces=("front", "back", "left", "right"), rows=range(5, 9))
        f.part(arm, "#4a2018", faces=("front", "back", "left", "right"), rows=[4])
    # 앞치마 끈 · 그을음 · 불똥 자국
    for (part, face, x, y) in (("body", "front", 1, 3), ("body", "front", 6, 3), ("body", "back", 1, 4), ("body", "back", 6, 4)):
        f.paint(part, face, x, y, "#4a3020", noise=2)
    for (part, face, x, y) in (("body", "front", 5, 9), ("lleg", "front", 1, 5)):
        f.paint(part, face, x, y, "#5a3e28", noise=3)
    # 앞치마 주머니 (망치 고리)
    for x in (2, 3, 4, 5):
        f.paint("body", "front", x, 6, "#6a4628", noise=2)
    return f.save("gunnar")


def fisher():
    """2026-12-27 항구 어부 (낚시 · 요리 · 도감 — leisure.Fisher): 볕에 그은 얼굴 · 잿빛 짧은 수염 · 노란 비옷 모자 (뒤가 길게) · 노란 비옷 (짙은 단추) ·
    걷은 팔 · 짙은 초록 장화"""
    f = Folk(False, 331)
    f.face("#b8805c", "#8a8a86", "#3a4a5a", style="short", beard="#9a9a94", brow="#6a6a66", mouth="#7a4a3a", cheeks="#c88a6a")
    f.body("#e8c030", "#3a4458", "#2a4a2a", belt="#5a4a20", collar="#f0d860", sleeves="#e8c030", hands="#b8805c")
    # 비옷 단추 · 여밈 줄
    for y in range(1, 11):
        f.paint("body", "front", 3, y, "#c89a20", noise=2)
    for y in (2, 5, 8):
        f.paint("body", "front", 4, y, "#2a2a30", noise=1)
    # 걷은 소매 (팔뚝 살색) · 소매 끝 접힘
    for arm in ("rarm", "larm"):
        f.part(arm, "#b8805c", faces=("front", "back", "left", "right"), rows=range(7, 10))
        f.part(arm, "#c89a20", faces=("front", "back", "left", "right"), rows=[6])
    # 장화 (무릎까지 짙은 초록)
    for leg in ("rleg", "lleg"):
        f.part(leg, "#2e5a2e", faces=("front", "back", "left", "right"), rows=range(5, 12))
        f.part(leg, "#447a44", faces=("front", "back", "left", "right"), rows=[5])
    # 노란 비옷 모자 (챙 · 뒤로 긴 자락)
    hat(f, "#f0c838", rows=2, band="#d0a020")
    for y in range(2, 5):
        for x in range(8):
            f.paint("head", "back", x, y, "#e8c030", layer=1)
    for y in (2, 3):
        f.paint("head", "left", 6, y, "#e8c030", layer=1)
        f.paint("head", "left", 7, y, "#e8c030", layer=1)
        f.paint("head", "right", 0, y, "#e8c030", layer=1)
        f.paint("head", "right", 1, y, "#e8c030", layer=1)
    return f.save("fisher")


ALL = [nopsae, ine, lara, hanui, sig, clerk, father, bran, eivind, olaf, ragnar, bjorn, skadi, vis, severin, mare, nurit, yongwang, hallgrim, niva, volva, gunnar,
       fisher]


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
