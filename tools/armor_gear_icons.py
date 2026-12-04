#!/usr/bin/env python3
"""2026-12-04 갑옷 아이콘 (섬 갑옷 192 = 세트 48 × 부위 4) — 사용자 "갑옷이 텍스처가 너무 짜치거든? 일단 수정 좀 해봐" (디자인은 나중에 사용자가 바꿀 수 있음).

tools/armor_gear_icons.py [--preview out.png]

- 그림 assets/rpg/textures/item/armor_gear/<섬>_<컨셉 소문자>_<부위>.png (32×32 — tools/armor_art · armor_shapes · armor_motifs 가 그림):
  컨셉마다 모양 (수호 · 생명 = 판금, 공격력 · 파괴 · 약탈 = 반판금, 치명타 · 질풍 · 행운 · 탐험 = 가죽 · 천, 마력 = 로브), 세트마다 색 · 장식 (이름의 느낌 —
  붉은 가시 = 가시 덩굴, 용암 송곳니 = 용암 금, 얼음 방벽 = 고드름 …), 보석 = 컨셉 색
- 등급 테 …/armor_gear/<이름>_rim.png: 실루엣 바깥 한 칸 (흰색 — 아이템 정의가 등급 색으로 물들임, 일반은 그리지 않음)
- 모델 rpg:item/armor_gear/<이름> · <이름>_rim, 아이템 정의 = composite [그림, custom_model_data 글자 1번 (등급 — ArmorData) 으로 고른 테]
"""
import json
import os
import shutil
import sys

import numpy as np
from PIL import Image
from scipy import ndimage

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from armor_art import Icon, mix  # noqa: E402
from armor_motifs import MOTIFS, emblem  # noqa: E402
from armor_shapes import PIECE_FN  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg")
OUT_TEX = os.path.join(RES, "textures", "item", "armor_gear")
OUT_MODEL = os.path.join(RES, "models", "item", "armor_gear")
OUT_ITEMS = os.path.join(RES, "items")
OLD_DIRS = [os.path.join(RES, "textures", "item", "armor2"), os.path.join(RES, "models", "item", "armor2")]
RULES_MORE = os.path.join(ROOT, "core", "src", "main", "resources", "mmorpg", "rules_more.json")

PIECES = ["helmet", "chest", "legs", "boots"]
STYLE = {"def": "heavy", "hp": "heavy", "atk": "medium", "critDmg": "medium", "raid": "medium", "crit": "light", "aspd": "light", "exp": "light",
         "drop": "light", "int": "mystic"}
# 등급 테 색 (희귀 ~ 초월 — 일반은 테 없음)
GRADE_TINT = {"rare": 0x5B8CFF, "noble": 0xB76BFF, "hero": 0xFFA126, "transcend": 0xFF4A3D}
GRADES = ["rare", "noble", "hero", "transcend"]

# ------------------------------------------------------------------ 세트 (섬 · 컨셉) — 색 · 장식 · 문장

GOLD = (222, 176, 72)
SILVER = (196, 204, 220)
BRONZE = (182, 118, 64)
IRON = (138, 142, 156)

SETS = {
    # 마을 섬 (0렙): 소박한 쇠 · 가죽 · 나무
    ("midgard", "atk"): dict(plate=IRON, trim=BRONZE, cloth=(126, 92, 60), cloth2=(196, 172, 124), leather=(112, 76, 48), motifs=[]),
    ("midgard", "hp"): dict(plate=(122, 170, 86), trim=(140, 98, 58), cloth=(98, 146, 70), cloth2=(206, 196, 140), leather=(112, 80, 50),
                            motifs=["leaves"], leaf=(120, 200, 80), stem=(80, 120, 50)),
    ("midgard", "def"): dict(plate=(128, 90, 56), trim=IRON, cloth=(110, 80, 52), cloth2=(170, 140, 100), leather=(96, 66, 42), motifs=["bark"],
                             grain=(86, 58, 36)),
    ("midgard", "exp"): dict(plate=IRON, trim=BRONZE, cloth=(72, 124, 132), cloth2=(196, 170, 120), leather=(150, 104, 62), motifs=[]),
    # 농장 섬 (1렙): 밀짚 · 이슬 · 클로버 · 멧돼지
    ("harvest", "hp"): dict(plate=(214, 176, 92), trim=(150, 104, 58), cloth=(200, 160, 80), cloth2=(236, 214, 150), leather=(126, 88, 54),
                            motifs=["wheat"], emblem=("wheat", (255, 222, 120))),
    ("harvest", "exp"): dict(plate=SILVER, trim=(200, 190, 230), cloth=(150, 166, 222), cloth2=(226, 226, 244), leather=(150, 120, 96),
                             motifs=["drops"], drop_rgb=(176, 232, 255), emblem=("drop", (190, 238, 255)), accent=(190, 240, 255)),
    ("harvest", "drop"): dict(plate=SILVER, trim=GOLD, cloth=(70, 152, 78), cloth2=(214, 226, 170), leather=(122, 86, 52), motifs=[],
                              emblem=("clover", (120, 240, 120)), accent=(150, 255, 150)),
    ("harvest", "atk"): dict(plate=(124, 84, 56), trim=(214, 204, 180), cloth=(112, 78, 52), cloth2=(160, 120, 84), leather=(96, 64, 42),
                             motifs=["tusks", "fur"], bone=(232, 224, 200), fur=(122, 92, 66)),
    # 사막 섬 (8렙): 붉은 모래 · 전갈 · 여우 · 신기루
    ("sands", "crit"): dict(plate=(206, 132, 58), trim=(96, 60, 36), cloth=(178, 110, 52), cloth2=(226, 196, 140), leather=(120, 76, 42),
                            motifs=["stinger"], carapace=(196, 120, 52), venom=(120, 230, 90), accent=(140, 255, 110)),
    ("sands", "critDmg"): dict(plate=(188, 88, 60), trim=GOLD, cloth=(170, 80, 56), cloth2=(222, 182, 130), leather=(110, 62, 40),
                               motifs=["spikes"], spike=(234, 210, 160)),
    ("sands", "aspd"): dict(plate=SILVER, trim=(250, 236, 210), cloth=(232, 132, 58), cloth2=(248, 230, 196), leather=(140, 80, 40),
                            motifs=["ears"], ear=(232, 132, 58), ear_inner=(255, 196, 170), accent=(255, 214, 120)),
    ("sands", "drop"): dict(plate=SILVER, trim=GOLD, cloth=(230, 212, 160), cloth2=(64, 186, 176), leather=(150, 110, 70), motifs=["coins"],
                            accent=(120, 240, 220)),
    # 바다 섬 (15렙): 산호 · 거북 · 진주 · 갈매기
    ("tides", "hp"): dict(plate=(236, 118, 128), trim=(250, 236, 226), cloth=(220, 110, 120), cloth2=(250, 220, 210), leather=(150, 80, 80),
                          motifs=["coral"], coral=(255, 150, 120), coral_tip=(255, 220, 200)),
    ("tides", "def"): dict(plate=(78, 140, 92), trim=BRONZE, cloth=(70, 120, 84), cloth2=(196, 210, 150), leather=(96, 80, 50), motifs=["shell"],
                           shell_line=(42, 84, 52)),
    ("tides", "int"): dict(plate=SILVER, trim=(236, 232, 244), cloth=(40, 72, 146), cloth2=(70, 120, 190), leather=(60, 60, 100), motifs=["pearls"],
                           emblem=("drop", (140, 220, 255)), accent=(150, 230, 255)),
    ("tides", "exp"): dict(plate=SILVER, trim=(250, 210, 80), cloth=(222, 228, 236), cloth2=(150, 164, 184), leather=(120, 110, 100),
                           motifs=["wings", "feathers"], feather=(240, 244, 250), feather_line=(196, 206, 222), accent=(255, 220, 110)),
    # 번개 나라 섬 (20렙): 섬광 · 매 · 뇌우 · 구름
    ("thunder", "aspd"): dict(plate=SILVER, trim=(120, 220, 255), cloth=(54, 104, 222), cloth2=(196, 226, 255), leather=(46, 60, 110),
                              motifs=[], emblem=("bolt", (150, 240, 255)), accent=(160, 245, 255)),
    ("thunder", "crit"): dict(plate=(96, 116, 158), trim=(248, 214, 70), cloth=(84, 102, 150), cloth2=(230, 226, 210), leather=(70, 60, 60),
                              motifs=["wings"], feather=(224, 230, 240), emblem=("bolt", (255, 230, 90)), accent=(255, 230, 90)),
    ("thunder", "drop"): dict(plate=(116, 122, 146), trim=GOLD, cloth=(104, 110, 138), cloth2=(206, 212, 232), leather=(70, 70, 90),
                              motifs=["clouds"], cloud=(214, 220, 236), emblem=("bolt", (255, 220, 90)), accent=(255, 220, 90)),
    ("thunder", "exp"): dict(plate=SILVER, trim=(130, 196, 255), cloth=(236, 240, 250), cloth2=(140, 186, 240), leather=(110, 120, 150),
                             motifs=["clouds"], cloud=(250, 252, 255), accent=(130, 200, 255)),
    # 북쪽 섬 (29렙): 얼음 · 늑대 · 서리 · 거인 사냥
    ("frost", "def"): dict(plate=(150, 198, 238), trim=SILVER, cloth=(110, 150, 196), cloth2=(220, 236, 250), leather=(80, 96, 120),
                           motifs=["icicles"], ice=(196, 236, 255)),
    ("frost", "hp"): dict(plate=(170, 176, 190), trim=(120, 130, 150), cloth=(150, 156, 170), cloth2=(240, 240, 244), leather=(90, 86, 90),
                          motifs=["fur"], fur=(238, 238, 242)),
    ("frost", "atk"): dict(plate=(130, 170, 212), trim=(236, 244, 255), cloth=(100, 130, 170), cloth2=(214, 230, 246), leather=(70, 80, 100),
                           motifs=["spikes", "icicles"], spike=(210, 240, 255), ice=(196, 236, 255)),
    ("frost", "raid"): dict(plate=(132, 104, 80), trim=(214, 206, 186), cloth=(116, 90, 68), cloth2=(190, 170, 140), leather=(90, 66, 48),
                            motifs=["fur", "horns"], fur=(214, 206, 196), horn=(226, 218, 196), emblem=("skull", (240, 236, 220))),
    # 눈꽃성 섬 (31렙): 얼음 여왕 · 고드름 · 수정 · 백야
    ("snowcrown", "int"): dict(plate=SILVER, trim=(226, 232, 255), cloth=(226, 220, 246), cloth2=(170, 160, 226), leather=(140, 130, 180),
                               motifs=["crown"], gold=(214, 226, 255), emblem=("snowflake", (200, 240, 255)), accent=(190, 240, 255)),
    ("snowcrown", "critDmg"): dict(plate=(84, 98, 130), trim=(170, 226, 246), cloth=(70, 84, 120), cloth2=(190, 226, 246), leather=(50, 60, 90),
                                   motifs=["crystals"], crystal=(160, 222, 246), crystal_hi=(226, 250, 255)),
    ("snowcrown", "def"): dict(plate=(190, 180, 238), trim=SILVER, cloth=(160, 150, 210), cloth2=(230, 226, 250), leather=(110, 100, 150),
                               motifs=["crystals"], crystal=(200, 190, 255), crystal_hi=(240, 236, 255)),
    ("snowcrown", "crit"): dict(plate=SILVER, trim=(240, 236, 210), cloth=(214, 218, 232), cloth2=(44, 52, 96), leather=(60, 64, 100),
                                motifs=[], emblem=("star", (255, 250, 210)), accent=(255, 250, 220)),
    # 불 나라 섬 (40렙): 불꽃 군단 · 처형인 · 불새 · 정복자
    ("shieldwall", "atk"): dict(plate=(186, 52, 42), trim=GOLD, cloth=(160, 44, 38), cloth2=(230, 200, 150), leather=(90, 44, 36),
                                motifs=["flames"]),
    ("shieldwall", "critDmg"): dict(plate=(70, 60, 66), trim=(200, 52, 40), cloth=(60, 50, 56), cloth2=(150, 40, 36), leather=(50, 40, 40),
                                    motifs=["spikes"], spike=(210, 70, 50), emblem=("skull", (240, 230, 210))),
    ("shieldwall", "aspd"): dict(plate=GOLD, trim=(255, 220, 120), cloth=(240, 112, 42), cloth2=(255, 210, 120), leather=(140, 60, 30),
                                 motifs=["wings", "feathers"], feather=(255, 150, 60), feather_line=(255, 196, 110), accent=(255, 220, 120)),
    ("shieldwall", "raid"): dict(plate=(170, 40, 46), trim=GOLD, cloth=(150, 36, 40), cloth2=(240, 210, 140), leather=(80, 36, 30),
                                 motifs=["plume", "crown"], plume=(230, 40, 40), gold=GOLD, crown_gem=(255, 90, 80)),
    # 무스펠 섬 (50렙): 붉은 가시 · 용암 · 불타는 심장 · 잿불
    ("muspel", "atk"): dict(plate=(86, 44, 56), trim=(150, 30, 44), cloth=(78, 36, 48), cloth2=(140, 30, 42), leather=(50, 30, 36),
                            motifs=["thorns"], spike=(214, 46, 58), vine_rgb=(196, 34, 50), thorn_rgb=(255, 132, 112)),
    ("muspel", "critDmg"): dict(plate=(46, 40, 50), trim=(120, 56, 40), cloth=(40, 34, 44), cloth2=(110, 50, 36), leather=(36, 30, 36),
                                motifs=["lava", "teeth"], lava_core=(255, 230, 120), lava_edge=(255, 120, 30), tooth_rgb=(250, 240, 220)),
    ("muspel", "hp"): dict(plate=(206, 74, 34), trim=(60, 44, 44), cloth=(180, 60, 30), cloth2=(255, 170, 70), leather=(80, 40, 30),
                           motifs=["flames"], emblem=("heart", (255, 220, 120)), accent=(255, 200, 90)),
    ("muspel", "raid"): dict(plate=(104, 98, 98), trim=(70, 64, 66), cloth=(88, 82, 84), cloth2=(170, 160, 150), leather=(60, 54, 56),
                             motifs=["embers", "spikes"], spike=(130, 120, 118), accent=(255, 150, 60)),
    # 균열 곶 (50렙): 파수꾼 · 감시안 · 차원 · 수확자
    ("cape", "def"): dict(plate=(72, 78, 104), trim=(160, 110, 230), cloth=(64, 66, 96), cloth2=(140, 110, 200), leather=(50, 50, 70),
                          motifs=["cracks"], crack_rgb=(190, 120, 255), crack_hi=(240, 210, 255)),
    ("cape", "crit"): dict(plate=SILVER, trim=(200, 150, 255), cloth=(84, 52, 124), cloth2=(190, 170, 230), leather=(60, 40, 80), motifs=[],
                           emblem=("eye", (230, 170, 255)), accent=(230, 170, 255)),
    ("cape", "exp"): dict(plate=SILVER, trim=(170, 190, 255), cloth=(32, 38, 76), cloth2=(70, 80, 140), leather=(40, 40, 70), motifs=["stars"],
                          star_dim=(150, 170, 240), accent=(200, 220, 255)),
    ("cape", "raid"): dict(plate=(40, 36, 46), trim=(214, 206, 186), cloth=(36, 32, 42), cloth2=(120, 110, 100), leather=(30, 28, 34),
                           motifs=["spikes", "horns"], spike=(220, 212, 190), horn=(220, 212, 190), emblem=("skull", (240, 236, 220))),
    # 공허 섬 (55렙): 속삭임 · 검은 별 · 포식자 · 잊힌 보물
    ("rift", "int"): dict(plate=SILVER, trim=(170, 90, 255), cloth=(52, 26, 74), cloth2=(110, 60, 150), leather=(40, 24, 56), motifs=["runes"],
                          rune_rgb=(200, 130, 255), accent=(210, 150, 255)),
    ("rift", "critDmg"): dict(plate=(30, 30, 42), trim=(220, 220, 240), cloth=(28, 28, 40), cloth2=(80, 80, 110), leather=(24, 24, 34),
                              motifs=["cracks"], crack_rgb=(150, 160, 255), crack_hi=(255, 255, 255), emblem=("star", (255, 255, 255))),
    ("rift", "raid"): dict(plate=(74, 32, 86), trim=(160, 80, 200), cloth=(64, 28, 76), cloth2=(140, 70, 170), leather=(44, 20, 52),
                           motifs=["teeth", "spikes"], spike=(200, 120, 230), tooth_rgb=(246, 236, 250)),
    ("rift", "drop"): dict(plate=(190, 160, 96), trim=(200, 160, 70), cloth=(96, 70, 120), cloth2=(200, 170, 100), leather=(70, 50, 80),
                           motifs=["coins"], gold=(220, 180, 80), accent=(255, 220, 120)),
    # 바위 나라 섬 (55렙): 화강암 · 대지 · 고대 룬 · 황금 광맥
    ("sage", "def"): dict(plate=(146, 140, 134), trim=BRONZE, cloth=(120, 114, 110), cloth2=(180, 170, 150), leather=(90, 80, 70),
                          motifs=["stone"], speck_dark=(100, 96, 92), speck_light=(196, 190, 182)),
    ("sage", "hp"): dict(plate=(112, 86, 60), trim=(90, 150, 70), cloth=(96, 74, 52), cloth2=(160, 190, 110), leather=(70, 54, 40),
                         motifs=["pulse"], pulse=(110, 230, 120), pulse_hi=(200, 255, 190), emblem=("heart", (150, 255, 150))),
    ("sage", "int"): dict(plate=SILVER, trim=(160, 150, 130), cloth=(110, 120, 138), cloth2=(160, 168, 180), leather=(80, 84, 96), motifs=["runes"],
                          rune_rgb=(110, 236, 255), accent=(130, 240, 255)),
    ("sage", "drop"): dict(plate=(84, 78, 80), trim=GOLD, cloth=(76, 70, 72), cloth2=(200, 170, 90), leather=(60, 54, 56), motifs=["veins"],
                           vein=(230, 180, 60), vein_hi=(255, 236, 150)),
}

DEFAULTS = dict(spike=(214, 214, 224), vine=(40, 30, 34), vine_rgb=(196, 34, 50), thorn_rgb=(255, 80, 80), crown_gem=(150, 230, 255), horn=(226, 218, 196), bone=(232, 224, 200), fur=(236, 236, 240),
                plume=(220, 40, 40), feather=(236, 240, 246), ear=(200, 150, 110), ear_inner=(255, 190, 170), gold=GOLD, ice=(196, 236, 255),
                crystal=(170, 220, 255), crystal_hi=(236, 250, 255), rune_rgb=(140, 230, 255), crack_rgb=(190, 120, 255), crack_hi=(240, 210, 255),
                shell_line=(40, 70, 46), coral=(255, 140, 120), coral_tip=(255, 220, 200), carapace=(190, 120, 52), venom=(120, 230, 90),
                venom_rgb=(170, 255, 140), leaf=(110, 200, 80), stem=(80, 120, 50), cloud=(240, 244, 255), tooth_rgb=(246, 240, 226), grain=(80, 54, 34),
                speck_dark=(90, 86, 84), speck_light=(200, 196, 190), vein=(230, 180, 60), vein_hi=(255, 236, 150), pulse=(110, 230, 120),
                pulse_hi=(200, 255, 190), lava_core=(255, 230, 120), lava_edge=(255, 120, 30), star_dim=(150, 170, 240), drop_rgb=(170, 230, 255),
                gold_rgb=(255, 222, 120), feather_line=(200, 210, 226), accent=(230, 240, 255), sole=(48, 38, 36))


def palette(ic, spec):
    s = dict(DEFAULTS)
    s.update(spec)
    P = {
        "plate": ic.material(s["plate"], "metal"),
        "trim": ic.material(s["trim"], "metal"),
        "cloth": ic.material(s["cloth"], "cloth"),
        "cloth2": ic.material(s["cloth2"], "cloth"),
        "leather": ic.material(s["leather"], "cloth"),
        "inner": ic.material(mix(s["cloth"], (14, 10, 20), 0.82), "cloth"),
        "sole": ic.material(s["sole"], "cloth"),
        "accent": ic.material(s["accent"], "glow"),
    }
    M = dict(s)
    M.update({
        "spike": ic.material(s["spike"], "metal"), "vine": ic.material(s["vine"], "cloth"), "horn": ic.material(s["horn"], "metal"),
        "bone": ic.material(s["bone"], "metal"), "fur": ic.material(s["fur"], "cloth"), "plume": ic.material(s["plume"], "cloth"),
        "feather": ic.material(s["feather"], "cloth"), "ear": ic.material(s["ear"], "cloth"), "gold": ic.material(s["gold"], "metal"),
        "ice": ic.material(s["ice"], "metal"), "crystal": ic.material(s["crystal"], "metal"), "coral": ic.material(s["coral"], "cloth"),
        "carapace": ic.material(s["carapace"], "metal"), "venom_mat": ic.material(s["venom"], "metal"), "leaf": ic.material(s["leaf"], "cloth"),
        "stem": ic.material(s["stem"], "cloth"), "cloud": ic.material(s["cloud"], "cloth"), "glow_mat": ic.material((255, 140, 40), "glow"),
        "inner_mat": P["inner"],
    })
    return P, M


def draw(island, concept, piece, gem_rgb, spec):
    ic = Icon()
    P, M = palette(ic, spec)
    style = spec.get("style", STYLE[concept])
    a = PIECE_FN[piece](ic, style, P, gem_rgb)
    for m in spec.get("motifs", []):
        MOTIFS[m](ic, piece, a, M)
    em = spec.get("emblem")
    if em and piece == "chest":
        emblem(ic, a["center"][0], a["center"][1] + 1, em[0], em[1])
    return ic.render()


def rim(img):
    """실루엣 바깥 한 칸 (흰색 · 조금 투명 — 등급 색으로 물들임)"""
    a = np.array(img)[:, :, 3] > 0
    ring = ndimage.binary_dilation(a, structure=np.array([[0, 1, 0], [1, 1, 1], [0, 1, 0]])) & ~a
    out = np.zeros((32, 32, 4), dtype=np.uint8)
    out[ring] = (255, 255, 255, 200)
    return Image.fromarray(out, "RGBA")


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
        f.write("\n")


def item_def(name):
    path = f"rpg:item/armor_gear/{name}"
    rim_cases = [{"when": g, "model": {"type": "minecraft:model", "model": path + "_rim", "tints": [{"type": "minecraft:constant", "value": GRADE_TINT[g]}]}}
                 for g in GRADES]
    return {"model": {"type": "minecraft:composite", "models": [
        {"type": "minecraft:model", "model": path},
        {"type": "minecraft:select", "property": "minecraft:custom_model_data", "index": 1, "cases": rim_cases, "fallback": {"type": "minecraft:empty"}},
    ]}}


def load_rules():
    rules = json.load(open(RULES_MORE, encoding="utf-8"))["ARMOR_GEAR"]
    islands = {k: v for k, v in rules["islands"].items() if not k.startswith("_")}
    concepts = {k: v for k, v in rules["concepts"].items() if not k.startswith("_")}
    return islands, concepts


def main():
    islands, concepts = load_rules()
    preview = sys.argv[sys.argv.index("--preview") + 1] if "--preview" in sys.argv else None
    for d in OLD_DIRS:
        if os.path.isdir(d):
            shutil.rmtree(d)
    os.makedirs(OUT_TEX, exist_ok=True)
    n = 0
    tiles = []
    for isle, idef in islands.items():
        for concept in idef["concepts"]:
            spec = SETS[(isle, concept)]
            gem_rgb = tuple(concepts[concept]["rgb"])
            row = []
            for piece in PIECES:
                name = f"{isle}_{concept.lower()}_{piece}"
                img = draw(isle, concept, piece, gem_rgb, spec)
                img.save(os.path.join(OUT_TEX, f"{name}.png"))
                rim(img).save(os.path.join(OUT_TEX, f"{name}_rim.png"))
                write_json(os.path.join(OUT_MODEL, f"{name}.json"), {"parent": "minecraft:item/generated", "textures": {"layer0": f"rpg:item/armor_gear/{name}"}})
                write_json(os.path.join(OUT_MODEL, f"{name}_rim.json"),
                           {"parent": "minecraft:item/generated", "textures": {"layer0": f"rpg:item/armor_gear/{name}_rim"}})
                write_json(os.path.join(OUT_ITEMS, f"armor_{name}.json"), item_def(name))
                row.append(img)
                n += 1
            tiles.append(row)
    if preview:
        W = 4
        cols = 8
        sheet = Image.new("RGBA", (cols * 34 * W, ((len(tiles) * 4 + cols - 1) // cols) * 34 * W), (139, 139, 139, 255))
        for k, img in enumerate(im for row in tiles for im in row):
            r, c = divmod(k, cols)
            big = img.resize((32 * W, 32 * W), Image.NEAREST)
            sheet.paste(big, (c * 34 * W + W, r * 34 * W + W), big)
        sheet.save(preview)
    print(f"armor gear icons: {n} items · {len(tiles)} sets")


if __name__ == "__main__":
    main()
