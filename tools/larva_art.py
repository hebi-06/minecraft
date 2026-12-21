#!/usr/bin/env python3
"""2026-12-21 웜 유충 그림 옮기기 (사용자 "웜 유충도" — 새 거대 웜 A 의 새끼):
tools/boss_art/worm_larva (캔버스 모델 — tools/pc_anims/great_worm.mjs props, tools/pc_boss_export.mjs 가 만듦)
→ tools/monster_art/worm_larva (tools/more_monsters.py 가 읽는 꼴: <키>.geo.json · <키>.png · <키>.animation.json)
- 빛: 몬스터 그림은 알파 < 255 = 빛나는 칸 (more_monsters 가 _emissive.png 로 나눔) → 빛 그림 (_glow.png) 의 알파만큼 알파를 뺌
- 동작 이름: animation.rpg.worm_larva.<이름> → animation.rpg.monster.worm_larva.<이름> (뼈 · 축은 예전 유충과 같아 예전 동작 그대로)
쓰는 법: python3 tools/larva_art.py → python3 tools/more_monsters.py → python3 tools/vanilla_models.py
"""
import json
import os
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "tools", "boss_art", "worm_larva")
DST = os.path.join(ROOT, "tools", "monster_art", "worm_larva")
KEY = "worm_larva"


def main():
    os.makedirs(DST, exist_ok=True)
    geo = json.load(open(os.path.join(SRC, f"{KEY}.geo.json"), encoding="utf-8"))
    geo["minecraft:geometry"][0]["description"]["identifier"] = f"geometry.rpg.monster.{KEY}"
    with open(os.path.join(DST, f"{KEY}.geo.json"), "w", encoding="utf-8") as fh:
        json.dump(geo, fh, ensure_ascii=False, indent=1)
    col = Image.open(os.path.join(SRC, f"{KEY}.png")).convert("RGBA")
    glow = Image.open(os.path.join(SRC, f"{KEY}_glow.png")).convert("RGBA")
    cp, gp = col.load(), glow.load()
    n = 0
    for y in range(col.height):
        for x in range(col.width):
            r, g, b, a = cp[x, y]
            ga = gp[x, y][3]
            if a and ga:
                cp[x, y] = (r, g, b, max(0, 255 - ga))
                n += 1
    col.save(os.path.join(DST, f"{KEY}.png"))
    anims = json.load(open(os.path.join(SRC, f"{KEY}.animation.json"), encoding="utf-8"))
    anims["animations"] = {k.replace(f"animation.rpg.{KEY}.", f"animation.rpg.monster.{KEY}."): v for k, v in anims["animations"].items()}
    with open(os.path.join(DST, f"{KEY}.animation.json"), "w", encoding="utf-8") as fh:
        json.dump(anims, fh, ensure_ascii=False)
    print(f"{KEY}: {col.width}x{col.height}, glow px {n}, anims {sorted(k.rsplit('.', 1)[1] for k in anims['animations'])}")


if __name__ == "__main__":
    main()
