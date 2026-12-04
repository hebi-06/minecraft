#!/usr/bin/env python3
"""2026-12-04 갑옷 개편 (core.ArmorGear) 아이콘 · 모델 · 아이템 정의 — 임시 그림 (디자인은 사용자가 따로 만듦).

tools/armor_gear_icons.py

아이템 rpg:armor_<섬>_<컨셉>_<부위> (섬 12 × 컨셉 4 × 부위 4 = 192) 마다:
- 그림 assets/rpg/textures/item/armor2/<섬>_<컨셉>_<부위>.png (32×32)
  · 바탕: 예전 힘 갑옷 아이콘의 모양 (섬의 look — l0 · l10 · l20 · l30 · l40 · l40t · l50t) 을 섬 색으로 물들임 (마을 섬은 그대로)
  · 오른쪽 아래 동그라미 = 컨셉 (예전 종류 동그라미 자리 — 컨셉 색 + 5×5 기호)
  · 왼쪽 위는 비움 (등급 보석 자리 — 겹치지 않게)
- 등급 보석 assets/rpg/textures/item/armor2/gem.png (흰 · 회색 — 아이템 정의의 tint 로 등급 색)
- 모델 rpg:item/armor2/<섬>_<컨셉>_<부위> (item/generated — layer0 바탕, layer1 보석)
- 아이템 정의: custom_model_data 글자 1번 (등급 — ArmorData) 으로 고름 → 같은 모델, 보석 tint 만 등급 색 (일반 = 회색)
"""
import json
import math
import os

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg")
OLD = os.path.join(RES, "textures", "item", "armor")
OUT_TEX = os.path.join(RES, "textures", "item", "armor2")
OUT_MODEL = os.path.join(RES, "models", "item", "armor2")
OUT_ITEMS = os.path.join(RES, "items")
RULES_MORE = os.path.join(ROOT, "core", "src", "main", "resources", "mmorpg", "rules_more.json")

PIECES = ["helmet", "chest", "legs", "boots"]
# 섬의 look → 예전 힘 갑옷 아이콘
LOOK = {"l0": "str_l0_common", "l10": "str_l10_common", "l20": "str_l20_common", "l30": "str_l30_common", "l40": "str_l40_common",
        "l40t": "str_l40_transcend", "l50t": "str_l50_transcend"}
# 섬 색 (바탕을 물들임 — None = 그대로) · 밝기 올림 (어두운 바탕을 밝은 색으로 — 서리 · 눈꽃)
ISLAND_TINT = {
    "midgard": None,
    "harvest": (122, 150, 58),
    "sands": (214, 88, 50),
    "tides": (47, 150, 176),
    "thunder": (226, 186, 30),
    "frost": (120, 182, 240),
    "snowcrown": (226, 230, 250),
    "shieldwall": (190, 70, 48),
    "muspel": (236, 96, 28),
    "cape": (84, 70, 160),
    "rift": (130, 52, 196),
    "sage": (128, 150, 112),
}
LIFT = {"frost": 96, "snowcrown": 118}
# 바탕 모양을 look 대신 (어두운 흑요석 모양 → 밝은 강철 모양 — 얼음 · 눈 색이 살게)
BASE_LOOK = {"frost": "l20", "snowcrown": "l20"}
# 등급 보석 색 (일반 = 회색)
GRADE_TINT = {"common": 0x8E8E96, "rare": 0x4F7BFF, "noble": 0xB265FF, "hero": 0xFF9A1F, "transcend": 0xFF3B3B}
GRADES = ["rare", "noble", "hero", "transcend"]

# 컨셉 기호 (5×5)
GLYPH = {
    "atk": ["....X", "...X.", "X.X..", ".X...", "X.X.."],  # 칼
    "crit": [".XXX.", "X...X", "X.X.X", "X...X", ".XXX."],  # 과녁 (매의 눈)
    "critDmg": ["X...X", ".X.X.", "..X..", ".X.X.", "X...X"],  # 부서짐
    "hp": [".X.X.", "XXXXX", "XXXXX", ".XXX.", "..X.."],  # 하트
    "def": ["XXXXX", "XXXXX", "XXXXX", ".XXX.", "..X.."],  # 방패
    "int": ["..X..", ".XXX.", "XXXXX", ".XXX.", "..X.."],  # 마력 결정
    "drop": [".X.X.", "XXXXX", ".XXX.", "..X..", "..X.."],  # 네잎
    "raid": ["X.X.X", "XXXXX", "XXXXX", ".....", "....."],  # 왕관
    "exp": ["..X..", ".XXX.", "X.X.X", "..X..", "..X.."],  # 위 화살표
    "aspd": ["X.X..", ".X.X.", "..X.X", ".X.X.", "X.X.."],  # 바람 (>>)
}

BADGE_C = (26.5, 26.5)  # 동그라미 가운데 (예전 종류 동그라미 자리 — 12×12, 20 ~ 31)
FILL_R = 4.8
LINE_R = 6.1
GEM_C = (3.5, 3.5)  # 왼쪽 위 보석 가운데
GEM_R = 3  # |dx| + |dy| ≤ 3 (마름모)
OUTLINE = (27, 23, 38, 255)


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
        f.write("\n")


def dist(x, y, c):
    return math.hypot(x + 0.5 - c[0], y + 0.5 - c[1])


def gem_d(x, y):
    return abs(x + 0.5 - GEM_C[0]) + abs(y + 0.5 - GEM_C[1])


def lerp(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def colorize(px, tint, lift=0):
    """밝기는 그대로 (lift 만큼 올림) 두고 색만 섬 색으로"""
    r, g, b, a = px
    lum = min(255.0, 0.299 * r + 0.587 * g + 0.114 * b + lift)
    dark = tuple(int(c * 0.3) for c in tint)
    light = lerp(tint, (255, 255, 255), 0.5)
    col = lerp(dark, tint, lum / 128) if lum < 128 else lerp(tint, light, (lum - 128) / 127)
    mix = lerp((r, g, b), col, 0.92 if lift else 0.8)
    return (*mix, a)


def edge(src, x, y):
    """테두리 칸 (상하좌우에 빈 칸 · 그림 밖)"""
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        nx, ny = x + dx, y + dy
        if nx < 0 or ny < 0 or nx > 31 or ny > 31 or src[nx, ny][3] == 0:
            return True
    return False


def old_dot(look, piece):
    """예전 종류 동그라미 자리 (같은 모양의 다른 종류 아이콘과 다른 칸 — 오른쪽 아래만)"""
    a = Image.open(os.path.join(OLD, f"{LOOK[look]}_{piece}.png")).convert("RGBA").load()
    out = set()
    for other in ("dex", "vit"):
        f = os.path.join(OLD, LOOK[look].replace("str_", other + "_", 1) + f"_{piece}.png")
        if not os.path.exists(f):
            continue
        b = Image.open(f).convert("RGBA").load()
        for y in range(32):
            for x in range(32):
                if a[x, y] != b[x, y] and dist(x, y, (26.2, 26.3)) < 7.5:
                    out.add((x, y))
    return out


def base_icon(island, look, concept, piece, crgb):
    look = BASE_LOOK.get(island, look)
    im = Image.open(os.path.join(OLD, f"{LOOK[look]}_{piece}.png")).convert("RGBA")
    out = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    src = im.load()
    dst = out.load()
    tint = ISLAND_TINT.get(island)
    lift = LIFT.get(island, 0)
    dot = old_dot(look, piece)
    for y in range(32):
        for x in range(32):
            px = src[x, y]
            if px[3] == 0 or gem_d(x, y) <= GEM_R + 0.6:
                continue  # 보석 자리는 비움
            if dist(x, y, BADGE_C) < LINE_R:
                continue  # 새 동그라미가 덮음
            if (x, y) in dot:
                dst[x, y] = OUTLINE  # 예전 동그라미의 남은 가장자리 → 테두리
                continue
            dst[x, y] = px if not tint or edge(src, x, y) else colorize(px, tint, lift)
    # 컨셉 동그라미: 테두리 · 채움 (왼쪽 위 밝게 · 오른쪽 아래 어둡게) · 기호
    lum = 0.299 * crgb[0] + 0.587 * crgb[1] + 0.114 * crgb[2]
    glyph_col = (40, 30, 50, 255) if lum > 165 else (255, 255, 255, 255)
    for y in range(32):
        for x in range(32):
            d = dist(x, y, BADGE_C)
            if d < FILL_R:
                dx = x + 0.5 - BADGE_C[0]
                dy = y + 0.5 - BADGE_C[1]
                c = crgb
                if dx + dy < -3.2:
                    c = lerp(crgb, (255, 255, 255), 0.38)
                elif dx + dy > 3.0:
                    c = lerp(crgb, (0, 0, 0), 0.22)
                dst[x, y] = (*c, 255)
            elif d < LINE_R:
                dst[x, y] = OUTLINE
    g = GLYPH[concept]
    gx = int(BADGE_C[0] - 0.5) - 2
    gy = int(BADGE_C[1] - 0.5) - 2
    for j, row in enumerate(g):
        for i, ch in enumerate(row):
            if ch == "X":
                dst[gx + i, gy + j] = glyph_col
    return out


def gem_icon():
    out = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    dst = out.load()
    for y in range(8):
        for x in range(8):
            d = gem_d(x, y)
            if d > GEM_R + 0.5:
                continue
            if d > GEM_R - 0.5:
                dst[x, y] = (46, 42, 58, 255)  # 테두리 (tint 를 곱해도 어두움)
                continue
            dx = x + 0.5 - GEM_C[0]
            dy = y + 0.5 - GEM_C[1]
            v = 255 if dx + dy < 0 else 196
            if dx + dy < -1.5:
                v = 255
                dst[x, y] = (255, 255, 255, 255) if (dx, dy) == (-1.0, -1.0) else (v, v, v, 255)
            else:
                dst[x, y] = (v, v, v, 255)
    return out


def model_case(path, grade):
    return {"type": "minecraft:model", "model": path,
            "tints": [{"type": "minecraft:constant", "value": 0xFFFFFF}, {"type": "minecraft:constant", "value": GRADE_TINT[grade]}]}


def main():
    rules = json.load(open(RULES_MORE, encoding="utf-8"))["ARMOR_GEAR"]
    islands = {k: v for k, v in rules["islands"].items() if not k.startswith("_")}
    concepts = {k: v for k, v in rules["concepts"].items() if not k.startswith("_")}
    os.makedirs(OUT_TEX, exist_ok=True)
    gem_icon().save(os.path.join(OUT_TEX, "gem.png"))
    n = 0
    for isle, idef in islands.items():
        look = idef["look"]
        for concept in idef["concepts"]:
            crgb = tuple(concepts[concept]["rgb"])
            for piece in PIECES:
                name = f"{isle}_{concept.lower()}_{piece}"  # 마인크래프트 ID · 자원 경로는 소문자만 (critDmg → critdmg — ArmorGear.id)
                base_icon(isle, look, concept, piece, crgb).save(os.path.join(OUT_TEX, f"{name}.png"))
                write_json(os.path.join(OUT_MODEL, f"{name}.json"),
                           {"parent": "minecraft:item/generated", "textures": {"layer0": f"rpg:item/armor2/{name}", "layer1": "rpg:item/armor2/gem"}})
                path = f"rpg:item/armor2/{name}"
                write_json(os.path.join(OUT_ITEMS, f"armor_{name}.json"), {"model": {
                    "type": "minecraft:select", "property": "minecraft:custom_model_data", "index": 1,
                    "cases": [{"when": g, "model": model_case(path, g)} for g in GRADES],
                    "fallback": model_case(path, "common")}})
                n += 1
    print(f"armor gear icons: {n} items, islands {len(islands)}")


if __name__ == "__main__":
    main()
