#!/usr/bin/env python3
"""2026-12-21 새 메인 이야기 서장 ~ 4장의 몬스터 그림 — 도적 둘 (tools/monster_kit.py 로 짬 · tools/monster_art.py 와 같은 꼴).

- bandit (굶은 도적 · 농장 섬 1장 「밀 수레 도적」 — 6렙): 해진 녹갈색 두건 · 얼굴 가린 붉은 목도리 · 짧은 칼
- bandit_desert (모래 도적 · 사막 섬 2장 「털린 상자」 — 12렙): 모래빛 머릿수건 · 검붉은 베일 · 띠 · 곡도
- 전리품 그림 (16 × 16): loot_bandit (낡은 두건) · loot_bandit_desert (붉은 베일) — assets/rpg/textures/item/material + 모델 · 아이템 정의

tools/monster_art_story.py [--preview 그림.png]
그다음: python3 tools/more_monsters.py · python3 tools/vanilla_models.py
"""
import json
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from monster_kit import Mat, Model, anim_file, kf, preview, write_json  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ART = os.path.join(ROOT, "tools", "monster_art")
RPG = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg")
MORE = os.path.join(ROOT, "core", "src", "main", "resources", "mmorpg", "rules_more.json")

MS = "q.modified_move_speed"
DM = "q.modified_distance_moved"
LT = "q.life_time"
LOOK_X = "q.target_x_rotation"
LOOK_Y = "q.target_y_rotation"


def walk_amt(k=3):
    return f"math.min({MS} * {k}, 1)"


def humanoid(m, mats, hood=True):
    """사람 몸 (발 0 · 다리 12 · 몸 12 · 머리 8 — 플레이어 비율): 뼈 body · head · rightArm · leftArm · rightLeg · leftLeg · cloak"""
    body = m.bone("body", [0, 12, 0])
    body.box([-4, 12, -2], [8, 12, 4], mats["torso"])
    body.box([-4, 12, -2], [8, 2, 4], mats["belt"], inflate=0.25, decals=[("north", 5, 0, "#c9a35a"), ("north", 6, 0, "#c9a35a")])
    body.box([1.5, 11, -3], [2.5, 3, 1.5], mats["belt"].with_(seed=41))  # 허리 주머니
    cloak = m.bone("cloak", [0, 24, 2], "body", [6, 0, 0])
    cloak.box([-4.5, 10, 2], [9, 14, 1], mats["cloak"], faces={"north": mats["cloak"].with_(base=mats["cloak_in"])})
    head = m.bone("head", [0, 24, 0], "body")
    eye = mats["eye"]
    head.box([-4, 24, -4], [8, 8, 8], mats["skin"], decals=[
        ("north", 2, 3, "#1c1410"), ("north", 5, 3, "#1c1410"),        # 눈 (어둡게)
        ("north", 2, 3, eye, 0.55), ("north", 5, 3, eye, 0.55),        # 눈빛
        ("north", 1, 2, "#3a2a20"), ("north", 2, 2, "#3a2a20"), ("north", 5, 2, "#3a2a20"), ("north", 6, 2, "#3a2a20")])  # 눈썹
    head.box([-4.5, 24, -4.5], [9, 3.6, 9], mats["scarf"], inflate=0.05)  # 얼굴 가린 목도리 (코 아래)
    if hood:
        head.box([-4.5, 28.4, -3.6], [9, 4.4, 8.4], mats["hood"])
        head.box([-4.6, 31.2, -4.7], [9.2, 1.6, 1.2], mats["hood"].with_(seed=42))   # 두건 챙
        head.box([-1.5, 26, 4.2], [3, 5, 1.2], mats["hood"].with_(seed=43))          # 뒤로 늘어진 끝
    else:
        head.box([-4.6, 29.0, -4.4], [9.2, 3.6, 9], mats["hood"])                    # 머릿수건 (눈 위)
        head.box([-4.8, 29.4, -4.8], [9.6, 1.4, 9.6], mats["hood"].with_(seed=44, base=mats["hood_band"]))
        head.box([2.5, 25, 3.8], [2, 6, 1.4], mats["hood"].with_(seed=45))           # 늘어진 천
    for side, sx in (("right", -1), ("left", 1)):
        arm = m.bone(f"{side}Arm", [6 * sx, 22, 0], "body")
        x0 = -8 if sx < 0 else 4
        arm.box([x0, 15, -2], [4, 9, 4], mats["sleeve"].with_(seed=20 + sx))
        arm.box([x0, 12, -2], [4, 3, 4], mats["glove"])
        arm.box([x0 - 0.3, 21, -2.3], [4.6, 3, 4.6], mats["cloak"].with_(seed=24 + sx))  # 어깨 덮개
        leg = m.bone(f"{side}Leg", [2 * sx, 12, 0])
        lx = -4 if sx < 0 else 0
        leg.box([lx, 3, -2], [4, 9, 4], mats["pants"].with_(seed=30 + sx))
        leg.box([lx, 0, -2.6], [4, 3.5, 4.8], mats["boots"])
        leg.box([lx - 0.2, 3.5, -2.2], [4.4, 1, 4.4], mats["wrap"])  # 발목 감개
    return body, head


def bandit():
    m = Model("bandit")
    mats = {
        "torso": Mat("#6b4a30", "knit", noise=7, accent="#58391f", seed=1),
        "belt": Mat("#4e3220", "flat", noise=5, seed=2),
        "cloak": Mat("#56593a", "knit", noise=9, accent="#44472c", seed=3),
        "cloak_in": "#3d3f28",
        "skin": Mat("#d6a37e", "skin", noise=5, accent="#c08866", seed=4),
        "scarf": Mat("#8c2f26", "knit", noise=7, accent="#6e2019", seed=5),
        "hood": Mat("#4d5134", "knit", noise=8, accent="#3b3f27", seed=6),
        "sleeve": Mat("#5d4029", "knit", noise=7, seed=7),
        "glove": Mat("#3f2a1b", "flat", noise=6, seed=8),
        "pants": Mat("#4a4034", "knit", noise=6, seed=9),
        "boots": Mat("#33241a", "flat", noise=6, seed=10),
        "wrap": Mat("#8a7b62", "knit", noise=5, seed=11),
        "eye": (255, 226, 150),
    }
    humanoid(m, mats, hood=True)
    knife = m.bone("knife", [-6, 13.5, 0], "rightArm")
    metal = Mat("#bfc4ca", "metal", noise=5, edge=0.9, seed=12)
    knife.box([-6.5, 12.6, -2.6], [1, 1.8, 1.6], Mat("#5a3a22", "wood", noise=6, seed=13))      # 손잡이 끝
    knife.box([-7, 12.2, -3.2], [2, 2.6, 0.6], Mat("#8d7a58", "metal", noise=4, seed=14))       # 날밑
    knife.box([-6.5, 12.8, -9.2], [1, 1.4, 6], metal)                                         # 날
    knife.box([-6.5, 13.0, -10.2], [1, 0.9, 1], metal.with_(seed=15))                          # 날 끝
    return m, anims_for(m, "knife", stab=True)


def bandit_desert():
    m = Model("bandit_desert")
    mats = {
        "torso": Mat("#c4a06a", "knit", noise=7, accent="#a98652", seed=21),
        "belt": Mat("#8a3a28", "knit", noise=6, accent="#6c2a1c", seed=22),
        "cloak": Mat("#b48e5a", "knit", noise=8, accent="#957245", seed=23),
        "cloak_in": "#8e6d42",
        "skin": Mat("#b98257", "skin", noise=5, accent="#a06a44", seed=24),
        "scarf": Mat("#6e2a24", "knit", noise=7, accent="#521d18", seed=25),
        "hood": Mat("#e0d2b0", "knit", noise=7, accent="#c9b893", seed=26),
        "hood_band": "#8a3a28",
        "sleeve": Mat("#cfae78", "knit", noise=7, seed=27),
        "glove": Mat("#6e4a2c", "flat", noise=6, seed=28),
        "pants": Mat("#7a6248", "knit", noise=6, seed=29),
        "boots": Mat("#4e3626", "flat", noise=6, seed=30),
        "wrap": Mat("#e0d2b0", "knit", noise=5, seed=31),
        "eye": (255, 200, 120),
    }
    humanoid(m, mats, hood=False)
    blade = m.bone("blade", [-6, 13.5, 0], "rightArm")
    metal = Mat("#d0d4d8", "metal", noise=5, edge=0.9, seed=32)
    gold = Mat("#d6a648", "metal", noise=4, seed=33)
    blade.box([-6.5, 12.4, -2.4], [1, 2.2, 1.6], Mat("#3a2416", "wood", noise=5, seed=34))
    blade.box([-7.2, 12.0, -3.0], [2.4, 3.0, 0.6], gold)
    # 곡도: 앞으로 뻗다 끝이 위로 휨 (마디 넷)
    blade.box([-6.5, 12.5, -7.0], [1, 2.0, 4.0], metal)
    blade.box([-6.5, 13.0, -10.0], [1, 2.0, 3.0], metal.with_(seed=35))
    blade.box([-6.5, 13.8, -12.4], [1, 1.8, 2.4], metal.with_(seed=36))
    blade.box([-6.5, 14.8, -14.0], [1, 1.4, 1.6], metal.with_(seed=37))
    return m, anims_for(m, "blade", stab=False)


def anims_for(m, weapon, stab):
    look = {"rotation": [f"{LOOK_X} * 0.7", f"{LOOK_Y} * 0.7", 0]}
    hold = [-24, 0, 6]   # 칼을 앞으로 든 팔
    idle = {"loop": True, "bones": {
        "body": {"position": [0, f"math.sin({LT} * 120) * 0.25", 0]},
        "head": look,
        "cloak": {"rotation": [f"math.sin({LT} * 70) * 3", 0, f"math.sin({LT} * 55) * 2"]},
        "rightArm": {"rotation": [f"{hold[0]} + math.sin({LT} * 90) * 3", 0, hold[2]]},
        "leftArm": {"rotation": [f"math.sin({LT} * 90 + 90) * 4", 0, -5]},
    }}
    walk = {"loop": True, "bones": {
        "rightLeg": {"rotation": [f"math.cos({DM} * 38) * 40 * {walk_amt()}", 0, 0]},
        "leftLeg": {"rotation": [f"-math.cos({DM} * 38) * 40 * {walk_amt()}", 0, 0]},
        "leftArm": {"rotation": [f"math.cos({DM} * 38) * 34 * {walk_amt()}", 0, -5]},
        "rightArm": {"rotation": [f"{hold[0]} - math.cos({DM} * 38) * 10 * {walk_amt()}", 0, hold[2]]},
        "body": {"position": [0, f"math.abs(math.sin({DM} * 38)) * 0.6 * {walk_amt()}", 0], "rotation": [f"4 * {walk_amt()}", 0, 0]},
        "cloak": {"rotation": [f"10 * {walk_amt()} + math.sin({DM} * 38) * 6 * {walk_amt()}", 0, 0]},
    }}
    if stab:
        # 짧은 칼 찌르기: 뒤로 당김 (0.25) → 찌름 (0.4 — windup 8틱) → 돌아옴
        attack = {"animation_length": 0.7, "bones": {
            "rightArm": {"rotation": kf([(0, hold), (0.25, [30, 18, 10]), (0.4, [-88, -6, 0]), (0.52, [-80, -4, 0]), (0.7, hold)])},
            "body": {"rotation": kf([(0, [0, 0, 0]), (0.25, [-6, 14, 0]), (0.4, [12, -10, 0]), (0.7, [0, 0, 0])])},
            "leftArm": {"rotation": kf([(0, [0, 0, -5]), (0.25, [-30, 0, -20]), (0.4, [20, 0, -10]), (0.7, [0, 0, -5])])},
            "rightLeg": {"rotation": kf([(0, [0, 0, 0]), (0.4, [-22, 0, 0]), (0.7, [0, 0, 0])])},
            "leftLeg": {"rotation": kf([(0, [0, 0, 0]), (0.4, [16, 0, 0]), (0.7, [0, 0, 0])])},
        }}
    else:
        # 곡도 휘두르기: 오른쪽 위로 들어 (0.3) → 왼쪽 아래로 크게 벰 (0.45 — windup 9틱) → 돌아옴
        attack = {"animation_length": 0.8, "bones": {
            "rightArm": {"rotation": kf([(0, hold), (0.3, [-150, -30, -30]), (0.45, [-40, 60, 20]), (0.6, [-30, 55, 18]), (0.8, hold)])},
            "body": {"rotation": kf([(0, [0, 0, 0]), (0.3, [-8, 22, 0]), (0.45, [10, -26, 0]), (0.8, [0, 0, 0])])},
            "leftArm": {"rotation": kf([(0, [0, 0, -5]), (0.3, [-20, 0, -30]), (0.45, [10, 0, -12]), (0.8, [0, 0, -5])])},
            "cloak": {"rotation": kf([(0, [6, 0, 0]), (0.45, [24, 0, -10]), (0.8, [6, 0, 0])])},
        }}
    return {"idle": idle, "walk": walk, "attack": attack}


MAKERS = {"bandit": bandit, "bandit_desert": bandit_desert}


def loot_icons():
    """전리품 그림 16 × 16 (낡은 두건 · 붉은 베일) + 모델 · 아이템 정의"""
    hood = [
        "................",
        "......####......",
        "....##oooo##....",
        "...#oooOOooo#...",
        "..#ooOOOOOOoo#..",
        "..#oOOkkkkOOo#..",
        ".#ooOkkkkkkOoo#.",
        ".#oOkk....kkOo#.",
        ".#oOk......kOo#.",
        ".#oOk......kOo#.",
        ".#ooO......Ooo#.",
        "..#ooO....Ooo#..",
        "..#oooOOOOooo#..",
        "...##oooooo##...",
        ".....######.....",
        "................",
    ]
    veil = [
        "................",
        ".....######.....",
        "...##rrrrrr##...",
        "..#rrRRRRRRrr#..",
        "..#rRRggggRRr#..",
        ".#rRRRRRRRRRRr#.",
        ".#rRRRRRRRRRRr#.",
        ".#rRRRRRRRRRRr#.",
        "..#rRRRRRRRRr#..",
        "..#rrRRRRRRrr#..",
        "...#rrRRRRrr#...",
        "....#rrRRrr#....",
        ".....#rrrr#.....",
        "......#rr#......",
        ".......##.......",
        "................",
    ]
    pal_h = {"#": (34, 30, 20, 255), "o": (86, 90, 58, 255), "O": (108, 112, 74, 255), "k": (52, 54, 36, 255), ".": (0, 0, 0, 0)}
    pal_v = {"#": (40, 14, 12, 255), "r": (120, 40, 34, 255), "R": (156, 54, 44, 255), "g": (226, 182, 86, 255), ".": (0, 0, 0, 0)}
    for key, rows, pal in (("loot_bandit", hood, pal_h), ("loot_bandit_desert", veil, pal_v)):
        im = Image.new("RGBA", (16, 16))
        for y, row in enumerate(rows):
            for x, ch in enumerate(row):
                im.putpixel((x, y), pal[ch])
        im.save(os.path.join(RPG, "textures", "item", "material", key + ".png"))
        write_json(os.path.join(RPG, "models", "item", key + ".json"),
                   {"parent": "minecraft:item/generated", "textures": {"layer0": "rpg:item/material/" + key}}, 2)
        write_json(os.path.join(RPG, "items", key + ".json"), {"model": {"type": "minecraft:model", "model": "rpg:item/" + key}}, 2)


def main():
    args = sys.argv[1:]
    for key, fn in MAKERS.items():
        m, anims = fn()
        m.pack()
        tex = m.paint()
        d = os.path.join(ART, key)
        os.makedirs(d, exist_ok=True)
        write_json(os.path.join(d, f"{key}.geo.json"), m.geo_json())
        tex.save(os.path.join(d, f"{key}.png"))
        write_json(os.path.join(d, f"{key}.animation.json"), anim_file(key, anims))
    loot_icons()
    if "--preview" in args:
        out = args[args.index("--preview") + 1]
        more = json.load(open(MORE, encoding="utf-8"))["MONSTERS"]
        entries = []
        for key in MAKERS:
            mc = more[key]
            d = os.path.join(ART, key)
            geo = json.load(open(os.path.join(d, f"{key}.geo.json"), encoding="utf-8"))
            tex = Image.open(os.path.join(d, f"{key}.png")).convert("RGBA")
            a = json.load(open(os.path.join(d, f"{key}.animation.json"), encoding="utf-8"))["animations"]
            amap = {k.split(".")[-1]: v for k, v in a.items()}
            entries.append((key, mc["name"], geo, tex, amap, mc["scale"], (mc["box"][0] * mc["scale"], mc["box"][1] * mc["scale"]), mc["level"]))
        pose = args[args.index("--pose") + 1] if "--pose" in args else "idle"
        t = float(args[args.index("--t") + 1]) if "--t" in args else None
        preview(entries, out, [(pose, t)] if pose != "idle" else [("idle", None)], walk="--walk" in args)
        print("preview", out)
    print("story monsters:", ", ".join(MAKERS))


if __name__ == "__main__":
    main()
