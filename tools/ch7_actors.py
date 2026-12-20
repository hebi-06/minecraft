#!/usr/bin/env python3
"""2026-12-20 7장 「망자의 여왕」 헬 배우 (사용자 카드 "환영도 헬 보스 모델로 (Recommended)" — 같은 모델에 검보라 빛 테 · 금 무늬, 6-2 환영도 이것으로).

보스 헬 (tools/hel.py — 사용자 디자인 모델 · 동작 · 텍스처) 을 그대로 쓰는 이야기 배우 둘을 더함:
- rpg:story_hel          진짜 헬 (텍스처 · 빛 = 보스 헬과 같음) — 대균열 앞에 서서 망자의 손으로 틈을 붙잡음 (NPC 32 의 몸) · 7장 연출
- rpg:story_hel_phantom  환영 헬 (로키의 환영 — 6-2 「틈을 여는 헬」 · 7-4 「두 헬」): 같은 모델 · 동작, 텍스처는 보스 헬에
                         (1) 검보라로 가라앉힌 바탕 (2) 상자 면마다 테두리에 번지는 검보라 빛 (몸의 윤곽에 공허 빛이 번짐 — 흔적 1)
                         (3) 뺨 · 손등 · 팔뚝 · 가슴의 금 같은 무늬 (잠식 무늬 — 흔적 2, 공허 생물의 무늬와 같은 보랏빛) (4) 눈 · 안개 빛을 보랏빛으로.
진짜 헬에는 흔적이 둘 다 없음 (7장 반전이 공정해지는 근거 — claude/quest-story-ch5-7.md 구현 메모).

쓰는 곳: mmorpg/entities.json (행동 — allies 무리 · 크기 2 · 맞지 않음) · assets/mmorpg/bedrock/entities.json (그리기 — 보스 헬 모델 · 동작 그대로) ·
assets/mmorpg/textures/entity/rpg/allies/story_hel_phantom(_emissive).png · assets/rpg/lang (이름).
모드 없는 클라이언트의 뼈 모델은 tools/vanilla_models.py 를 다시 돌림 (헬 모델의 텍스처가 셋이 됨 — hel · hel_rage · story_hel_phantom).

  python3 tools/hel.py && python3 tools/ch7_actors.py && python3 tools/vanilla_models.py
"""
import json
import math
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import geo_tex  # noqa: E402
import void_knight as vk  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "src", "main", "resources")
MM = os.path.join(RES, "assets", "mmorpg")
RPG = os.path.join(RES, "assets", "rpg")
HEL_TEX = "textures/entity/rpg/bosses/hel"
PH_TEX = "textures/entity/rpg/allies/story_hel_phantom"
GEO_ID = "geometry.rpg.boss.hel"
BOSS = "rpg:boss_hel"
REAL = "rpg:story_hel"
PHANTOM = "rpg:story_hel_phantom"

VIOLET_DARK = (52, 28, 84)
VIOLET_RIM = (96, 52, 150)
CRACK_BASE = (58, 18, 96)
CRACK_GLOW = (196, 124, 255)
RIM_GLOW = (150, 86, 230)


def h01(x, y, k):
    h = (x * 374761393 + y * 668265263 + k * 2246822519) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF) / 65535.0


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def rects(geo):
    """(뼈, 상자 번호, 면, (x, y, w, h)) — 면 칸 (UV 칸 단위 · 정수 · 크기 0 은 뺌)"""
    out = []
    for b in geo["bones"]:
        for i, c in enumerate(b.get("cubes", [])):
            u, v = c.get("uv", [0, 0])
            f = geo_tex.box_faces(u, v, c.get("size", [0, 0, 0]), c.get("mirror", False))
            for name, (x, y, w, h) in f.items():
                x0, x1 = sorted((x, x + w))
                y0, y1 = sorted((y, y + h))
                x0, y0, x1, y1 = int(math.floor(x0)), int(math.floor(y0)), int(math.ceil(x1)), int(math.ceil(y1))
                if x1 - x0 >= 1 and y1 - y0 >= 1:
                    out.append((b["name"], i, name, (x0, y0, x1 - x0, y1 - y0)))
    return out


def crack(rect, seed, length, start="bottom"):
    """면 안의 금 (1 칸 굵기 · 꺾이며 위로 · 가끔 갈래): 칸 목록"""
    x0, y0, w, h = rect
    pts = []
    x = x0 + int(h01(seed, 1, 3) * w)
    y = y0 + h - 1 if start == "bottom" else y0
    dy = -1 if start == "bottom" else 1
    for k in range(length):
        if not (x0 <= x < x0 + w and y0 <= y < y0 + h):
            break
        pts.append((x, y))
        r = h01(seed, k, 7)
        if r < 0.3:
            x += -1 if h01(seed, k, 11) < 0.5 else 1
        else:
            y += dy
        if h01(seed, k, 13) < 0.18:
            bx = x + (1 if h01(seed, k, 17) < 0.5 else -1)
            if x0 <= bx < x0 + w and y0 <= y < y0 + h:
                pts.append((bx, y))
    return pts


def phantom_textures(geo):
    base = Image.open(os.path.join(MM, HEL_TEX + ".png")).convert("RGBA")
    emi_src = Image.open(os.path.join(MM, HEL_TEX + "_emissive.png")).convert("RGBA")
    tw, th = base.size
    cells = vk.covered(geo, tw, th)
    out = base.copy()
    op = out.load()
    bp = base.load()
    glow = Image.new("RGBA", base.size, (0, 0, 0, 0))
    gp = glow.load()
    ep = emi_src.load()
    # 1 바탕: 검보라로 가라앉힘 (창백한 쪽은 잿빛 보라 · 검은 쪽은 짙은 보라)
    for (x, y) in cells:
        r, g, b, a = bp[x, y]
        op[x, y] = (*mix((r, g, b), VIOLET_DARK, 0.2), 255)
        er, eg, eb, ea = ep[x, y]
        if ea > 0:
            # 눈 · 안개 빛 → 보랏빛
            gp[x, y] = (min(255, int(er * 0.55 + 110)), int(eg * 0.45), min(255, int(eb * 0.8 + 70)), ea)
    rs = rects(geo)
    rim = 0
    # 2 상자 면 테두리에 번지는 검보라 빛 (안개 조각 · 손가락처럼 작은 면은 빼고)
    for bone, i, face, (x0, y0, w, h) in rs:
        if bone == "mist" or w < 3 or h < 3:
            continue
        for y in range(y0, y0 + h):
            for x in range(x0, x0 + w):
                edge = x in (x0, x0 + w - 1) or y in (y0, y0 + h - 1)
                if not edge or not (0 <= x < tw and 0 <= y < th) or (x, y) not in cells:
                    continue
                r, g, b, _ = op[x, y]
                op[x, y] = (*mix((r, g, b), VIOLET_RIM, 0.45), 255)
                if gp[x, y][3] < 120:
                    gp[x, y] = (*RIM_GLOW, 120)
                rim += 1
    # 3 잠식 무늬 (금): 머리 앞 · 옆 (뺨), 두 팔의 손 · 팔뚝, 가슴 — 아래에서 위로 꺾이며 번짐
    want = {
        ("head", 0): ("north", "east"), ("head", 1): ("north", "west"),
        ("rightArm", 0): ("north", "east", "south"), ("rightArm", 1): ("north", "east", "west", "south"), ("rightArm", 2): ("north", "east", "west", "south", "down"),
        ("leftArm", 1): ("north", "west", "south"), ("leftArm", 2): ("north", "west", "east", "south", "down"),
        ("body", 2): ("north",), ("body", 0): ("north",), ("body", 1): ("north",),
    }
    n = 0
    for bone, i, face, rect in rs:
        faces = want.get((bone, i))
        if not faces or face not in faces:
            continue
        seed = (hash((bone, i, face)) & 0xFFFF) + 31
        length = max(3, int(rect[3] * (0.75 if bone == "head" else 1.1)))
        for k in range(1 if rect[2] < 4 else 2):
            for (x, y) in crack(rect, seed + k * 101, length):
                if (x, y) not in cells:
                    continue
                r, g, b, _ = op[x, y]
                # 눈 (아주 어둡거나 짙은 색) 은 건드리지 않음
                if bone == "head" and (max(r, g, b) < 40 or (r > 180 and g < 140)):
                    continue
                op[x, y] = (*CRACK_BASE, 255)
                gp[x, y] = (*CRACK_GLOW, 255)
                n += 1
    os.makedirs(os.path.dirname(os.path.join(MM, PH_TEX)), exist_ok=True)
    out.save(os.path.join(MM, PH_TEX + ".png"))
    glow.save(os.path.join(MM, PH_TEX + "_emissive.png"))
    return rim, n


def behavior(fam):
    """allies 무리 (rune_mobs_art.behavior 와 같은 모양) — 크기 2 · 맞는 칸은 보스 헬과 같게 (그리기 · 가림 판정이 같게)"""
    c = {
        "minecraft:type_family": {"family": ["rpg_ally", fam]},
        "minecraft:health": {"value": 40, "max": 40},
        "minecraft:movement": {"value": 0.3},
        "minecraft:jump.static": {},
        "minecraft:collision_box": {"width": 1.3, "height": 4.6},
        "minecraft:scale": {"value": 2.0},
        "minecraft:physics": {"has_gravity": False},
        "minecraft:pushable": {"is_pushable": False, "is_pushable_by_piston": False},
        "minecraft:knockback_resistance": {"value": 1},
        "minecraft:follow_range": {"value": 24, "max": 24},
        "minecraft:fire_immune": {},
        "minecraft:damage_sensor": {"triggers": [{"cause": "all", "deals_damage": "no"}]},
        "minecraft:experience_reward": {"on_death": "0"},
        "minecraft:movement.basic": {},
        "minecraft:navigation.walk": {"can_path_over_water": True, "avoid_water": True, "avoid_damage_blocks": True},
    }
    return {"group": "allies", "properties": {}, "components": c, "component_groups": {}, "events": {}}


def main():
    ent_path = os.path.join(RES, "mmorpg", "entities.json")
    rend_path = os.path.join(MM, "bedrock", "entities.json")
    ents = vk.load(ent_path)
    rend = vk.load(rend_path)
    boss = rend["entities"].get(BOSS)
    if boss is None:
        raise SystemExit("보스 헬이 없음 — tools/hel.py 먼저")
    geo = rend["models"][GEO_ID]
    rim, n = phantom_textures(geo)
    for eid, tex, fam in ((REAL, HEL_TEX, "story_hel"), (PHANTOM, PH_TEX, "story_hel_phantom")):
        ents[eid] = behavior(fam)
        rend["entities"][eid] = {
            "identifier": eid,
            "materials": {"default": "entity_emissive"},
            "textures": {"default": tex},
            "geometry": {"default": GEO_ID},
            "animations": dict(boss["animations"]),
            "scripts": {"animate": ["idle", "hover"]},
            "render_controllers": ["controller.render.default"],
        }
    emissive = rend.setdefault("emissive", [])
    if PH_TEX not in emissive:
        emissive.append(PH_TEX)
    vk.write_json(ent_path, ents)
    vk.write_json(rend_path, rend)
    for code in ("ko_kr", "en_us"):
        p = os.path.join(RPG, "lang", code + ".json")
        d = vk.load(p)
        d["entity.rpg.story_hel"] = "헬" if code == "ko_kr" else "Hel"
        d["entity.rpg.story_hel_phantom"] = "헬의 환영" if code == "ko_kr" else "Phantom of Hel"
        vk.write_json(p, d, 2)
    print(f"{REAL} · {PHANTOM}: rim cells {rim}, crack cells {n}")


if __name__ == "__main__":
    main()
