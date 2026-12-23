#!/usr/bin/env python3
"""2026-12-22 대화창 얼굴 모델 (npc.Portraits): 리소스 팩 스킨 (textures/entity/god/*.png) 마다 머리 하나를 아이템 모델로.

- 그림: 스킨 위 64 × 16 줄 (머리 · 겉 겹) 을 잘라 면마다 밝기를 미리 입힘 (윗면 밝게 · 옆 · 뒤 어둡게 — 대화창 아이템은 평면 빛)
  → textures/item/portrait/<이름>.png (아이템 아틀라스 — 하나에 1,024 텍셀)
- 모델: 머리 8 × 8 × 8 + 겉 겹 9 × 9 × 9 (플레이어 모델과 같은 비율), 대화창에서 조금 돌려 (10, 25) 3.9 배
  → models/item/portrait/<이름>.json
- 아이템: 금테 판 (rpg:item/portrait_frame — tools/portrait_frame.py) 먼저 그리고 머리 → items/portrait/<이름>.json (oversized_in_gui)
- 2026-12-23 판 없는 머리만 → models/item/portrait_head/<이름>.json (부모 = 위 머리 모델, GUI 자리만 다름) · items/portrait_head/<이름>.json
  (네모난 NPC 대화창 VanillaTalk — 판은 창 바탕 그림 (6, 5)–(70, 69), 머리는 칸 (0, 0) 가운데 (16, 26) 에서 판 가운데 (38, 37) 로 (+22, +11))
- 대화창 아이템 칸은 아이템을 칸 왼쪽 위 16 × 16 에 그림 → 64 × 64 칸 가운데로 (+24, -24) 옮김 (CI 50874881629 사진으로 확인)

플레이어 머리 아이템 (특수 모델 player_head) 은 큰 대화창 그림에서 자리가 어긋나고 잘려 (CI 50874881629) 보통 모델로 만듦.
python3 tools/portrait_heads.py
"""
import json
import os

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg")
SKINS = os.path.join(ASSETS, "textures", "entity", "god")
TEX = os.path.join(ASSETS, "textures", "item", "portrait")
MODELS = os.path.join(ASSETS, "models", "item", "portrait")
ITEMS = os.path.join(ASSETS, "items", "portrait")
HEADS = os.path.join(ASSETS, "items", "portrait_head")
HEAD_MODELS = os.path.join(ASSETS, "models", "item", "portrait_head")

# 면 (스킨 머리 칸, 8 × 8) → 밝기
FACES = {
    "top": ((8, 0), 1.06),
    "bottom": ((16, 0), 0.6),
    "right": ((0, 8), 0.8),
    "front": ((8, 8), 1.0),
    "left": ((16, 8), 0.8),
    "back": ((24, 8), 0.7),
}
# 블록 모델 면 → 스킨 면 (머리 앞 = 남쪽: 서쪽 = 그 사람의 오른쪽)
DIRS = {"up": "top", "down": "bottom", "west": "right", "south": "front", "east": "left", "north": "back"}

# 2026-12-22 CI 50878177470 사진: (20, 30) 은 정수리가 커서 내려다보는 얼굴 → 더 앞으로 (10, 25) · 판 안을 더 채움 (3.9)
GUI = {"rotation": [10, 25, 0], "translation": [24, -24, 0], "scale": [3.9, 3.9, 3.9]}


def players():
    out = []
    for f in sorted(os.listdir(SKINS)):
        if not f.endswith(".png") or f.endswith("_cape.png"):
            continue
        im = Image.open(os.path.join(SKINS, f))
        if im.size != (64, 64):
            continue
        out.append(f[:-4])
    return out


def crop(name):
    sk = Image.open(os.path.join(SKINS, name + ".png")).convert("RGBA")
    strip = sk.crop((0, 0, 64, 16))
    px = strip.load()
    for layer in (0, 32):
        for (u, v), k in FACES.values():
            for y in range(v, v + 8):
                for x in range(u + layer, u + layer + 8):
                    r, g, b, a = px[x, y]
                    px[x, y] = (min(255, int(r * k)), min(255, int(g * k)), min(255, int(b * k)), a)
    return strip


def uv(face, layer):
    (u, v), _ = FACES[face]
    u += layer
    return [u / 4, v, (u + 8) / 4, v + 8]


def model(name):
    tex = "rpg:item/portrait/" + name
    els = []
    for (lo, hi, layer) in (([4, 4, 4], [12, 12, 12], 0), ([3.5, 3.5, 3.5], [12.5, 12.5, 12.5], 32)):
        faces = {d: {"uv": uv(f, layer), "texture": "#skin"} for d, f in DIRS.items()}
        els.append({"from": lo, "to": hi, "shade": False, "faces": faces})
    return {"textures": {"skin": tex, "particle": tex}, "gui_light": "front", "elements": els, "display": {"gui": GUI}}


def item(name):
    return {
        "model": {
            "type": "minecraft:composite",
            "models": [
                {"type": "minecraft:model", "model": "rpg:item/portrait_frame"},
                {"type": "minecraft:model", "model": "rpg:item/portrait/" + name},
            ],
        },
        "oversized_in_gui": True,
    }


# 2026-12-23 대화창 머리판 얼굴 자리 (칸 (0, 0) 가운데에서 오른쪽 22 · 아래 11 — 모델 y 는 위가 +)
# 2026-12-24 넓은 대화창 (tools/vanilla_gui.py talk_page_wide — 얼굴 판이 72 왼쪽 날개로): x 22 → −50
TALK_GUI = {"rotation": [10, 25, 0], "translation": [-50, -11, 0], "scale": [3.9, 3.9, 3.9]}


def head_model(name):
    return {"parent": "rpg:item/portrait/" + name, "display": {"gui": TALK_GUI}}


def head_item(name):
    """2026-12-23 판 없는 머리 (대화창 상자 창 — 칸 (0, 0) 의 아이템을 64 × 64 얼굴 판 가운데로)"""
    return {"model": {"type": "minecraft:model", "model": "rpg:item/portrait_head/" + name}, "oversized_in_gui": True}


def write(path, obj):
    with open(path, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def main():
    for d in (TEX, MODELS, ITEMS, HEADS, HEAD_MODELS):
        os.makedirs(d, exist_ok=True)
    names = players()
    for n in names:
        crop(n).save(os.path.join(TEX, n + ".png"))
        write(os.path.join(MODELS, n + ".json"), model(n))
        write(os.path.join(ITEMS, n + ".json"), item(n))
        write(os.path.join(HEADS, n + ".json"), head_item(n))
        write(os.path.join(HEAD_MODELS, n + ".json"), head_model(n))
    print("portraits:", len(names), " ".join(names))


if __name__ == "__main__":
    main()
