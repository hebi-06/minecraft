#!/usr/bin/env python3
"""2026-12-27 주간 레이드 보스 로키 (Lv.60 — 거짓과 변신의 신) 의 행동 엔티티 · 재료 그림 · 이름 (tools/more_monsters.py 가 hel.py 뒤 · pc_bosses.py 앞에 부름).

사용자: "로키를 넣자 스토리도 넣고" · "로키는 초월보스도 아니고 필드보스도 아닌 주에 한번씩만 돌수 있는 레이드 보스" (claude/loki-raid.md · quest-story-ch8.md).

- 모델 · 동작 · 텍스처는 캔버스 PC 모델 (b-loki.js · b-loki-anim.js — tools/boss_art/loki · loki_mirror) 을 tools/pc_bosses.py 가 옮김
  (PC 표 loki · 소품 rpg:prop_loki_mirror · rpg:prop_loki_face · rpg:prop_loki_string). 여기서는 그 앞에 행동 엔티티 rpg:boss_loki 를 만듦
  (pc_bosses 는 있는 행동 엔티티의 크기 · 몸 상자만 바꿈).
- 행동: 공허 기사 · 헬과 같은 모양 (중력 · 충돌 없음 · 이동 0 — BossLoki 가 매 틱 옮김), 속성 rpg:flash · rage · gait (떠서 다가옴 walk 무게) ·
  phase (1 = 깨진 가면 — idle2 겹침: 가면 숨김 · 고개 꺾임).
- 보스 재료 둘 (rules_more BOSS_MATERIALS loki_mask · puppet_thread): 아이콘 32×32 · items · models · assets/mmorpg/materials.json 이름.
- 이름 (assets/rpg/lang): 엔티티.

  python3 tools/loki.py
"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import void_knight as vk  # noqa: E402  (write_json · load)

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "src", "main", "resources")
RPG = os.path.join(RES, "assets", "rpg")
MM = os.path.join(RES, "assets", "mmorpg")
CORE = os.path.join(ROOT, "core", "src", "main", "resources", "mmorpg")
KEY = "loki"
EID = "rpg:boss_loki"


def behavior(b):
    """행동 팩 엔티티 (헬과 같은 모양 — 모듈이 매 틱 옮김)"""
    hp = b["hp"]
    props = {
        "rpg:flash": {"type": "bool", "client_sync": True, "default": False},
        "rpg:rage": {"type": "bool", "client_sync": True, "default": False},
        "rpg:gait": {"type": "float", "range": [0, 1], "default": 0, "client_sync": True},
        "rpg:phase": {"type": "int", "range": [0, 1], "default": 0, "client_sync": True},
    }
    comps = {
        "minecraft:type_family": {"family": ["rpg_boss", KEY, "mob", "void"]},
        "minecraft:health": {"value": hp, "max": hp},
        "minecraft:attack": {"damage": 1},
        "minecraft:collision_box": {"width": b["box"][0], "height": b["box"][1]},
        "minecraft:scale": {"value": b["scale"]},
        "minecraft:physics": {"has_gravity": False, "has_collision": False},
        "minecraft:pushable": {"is_pushable": False, "is_pushable_by_piston": False},
        "minecraft:knockback_resistance": {"value": 1.0},
        "minecraft:fire_immune": {},
        "minecraft:breathable": {"breathes_air": True, "breathes_water": True, "suffocate_time": 0, "total_supply": 15},
        "minecraft:follow_range": {"value": 40, "max": 40},
        "minecraft:nameable": {"always_show": True, "allow_name_tag_renaming": False},
        "minecraft:persistent": {},
        "minecraft:boss": {"hud_range": 60, "should_darken_sky": False, "name": f"§e[Lv.{b['level']}] §6{b['title']} §c{b['name']}"},
        "minecraft:mob_effect_immunity": {"mob_effects": ["slowness", "weakness", "poison", "fatal_poison", "wither", "levitation", "blindness", "nausea", "darkness",
                                                         "mining_fatigue", "hunger", "infested", "oozing", "weaving", "wind_charged"]},
        "minecraft:experience_reward": {"on_death": "0"},
        "minecraft:damage_sensor": {"triggers": [{"cause": "fall", "deals_damage": "no"}, {"cause": "suffocation", "deals_damage": "no"},
                                                 {"cause": "drowning", "deals_damage": "no"}]},
        "minecraft:movement": {"value": 0},
    }
    groups = {"rpg:free": {"minecraft:movement": {"value": 0}}, "rpg:held": {"minecraft:movement": {"value": 0}},
              "rpg:free_fast": {"minecraft:movement": {"value": 0.0}}}
    events = {
        "minecraft:entity_spawned": {"add": {"component_groups": ["rpg:free"]}},
        "rpg:hold": {"remove": {"component_groups": ["rpg:free", "rpg:free_fast"]}, "add": {"component_groups": ["rpg:held"]}},
        "rpg:release": {"remove": {"component_groups": ["rpg:held", "rpg:free_fast"]}, "add": {"component_groups": ["rpg:free"]}},
        "rpg:release_fast": {"remove": {"component_groups": ["rpg:held", "rpg:free"]}, "add": {"component_groups": ["rpg:free_fast"]}},
    }
    return {"group": "bosses", "properties": props, "components": comps, "component_groups": groups, "events": events}


# ---------------------------------------------------------------- 보스 재료 아이콘 (32×32 — tools/loot_icons.py 의 틀)

def material_icons(mats):
    import loot_icons as li
    out = {}

    def loki_mask(ic):
        # 깨진 가면 조각: 왼쪽 반 가면 (검보라 · 금 테) — 치켜 올라간 눈구멍의 분홍 빛 · 찢어진 웃음의 금 · 깨진 오른쪽 가장자리
        face = ic.mask(lambda d: d.polygon([(7, 6), (16, 4), (17, 9), (15, 14), (18, 19), (16, 23), (17, 28), (11, 29), (6, 24), (4, 15)], fill=255))
        ic.fill(face, (58, 40, 74), light=0.3, dark=0.35, noise=4, seed=501)
        rim = ic.mask(lambda d: d.line([(7, 6), (16, 4)], fill=255, width=2))
        ic.fill(rim, (226, 182, 86), light=0.3, dark=0.3, noise=3, seed=502)
        eye = ic.mask(lambda d: d.polygon([(8, 12), (14, 10), (13, 13), (9, 14)], fill=255))
        ic.fill(eye, (255, 120, 210), light=0.25, dark=0.1, noise=2, seed=503)
        ic.line([(7, 21), (10, 23), (13, 22), (16, 24)], (255, 150, 220), face)
        ic.line([(15, 14), (17, 17), (15, 20)], (24, 14, 30), face)
        ic.put(11, 12, (255, 236, 250))
        return [(24, 6, (255, 200, 240)), (5, 27, (255, 170, 230)), (26, 25, (230, 190, 255))]

    def puppet_thread(ic):
        # 꼭두각시 줄: 검은 나무 십자 손잡이 · 아래로 늘어진 분홍 빛 실 넷 · 끝의 작은 금 고리
        bar = ic.mask(lambda d: d.rectangle((6, 6, 26, 9), fill=255))
        ic.fill(bar, (52, 34, 30), light=0.3, dark=0.35, noise=3, seed=511)
        post = ic.mask(lambda d: d.rectangle((15, 3, 18, 15), fill=255))
        ic.fill(post, (64, 42, 36), light=0.3, dark=0.35, noise=3, seed=512)
        for x0, x1 in ((7, 8), (12, 11), (21, 22), (25, 26)):
            ic.line([(x0, 10), (x0, 18), (x1, 26)], (255, 110, 205))
            ic.put(x1, 27, (240, 196, 96))
        ic.line([(16, 16), (16, 24)], (255, 150, 220))
        return [(28, 4, (255, 200, 240)), (4, 15, (255, 170, 230)), (20, 29, (230, 190, 255))]

    paint = {"loki_mask": loki_mask, "puppet_thread": puppet_thread}
    for k, painter in paint.items():
        m = mats[k]
        ic = li.Icon((255, 120, 210))
        sparkles = painter(ic)
        name = m["item"].split(":")[1]
        ic.render(sparkles).save(os.path.join(RPG, "textures", "item", "material", f"{name}.png"))
        vk.write_json(os.path.join(RPG, "items", f"{name}.json"), {"model": {"type": "minecraft:model", "model": f"rpg:item/{name}"}}, 2)
        vk.write_json(os.path.join(RPG, "models", "item", f"{name}.json"), {"parent": "minecraft:item/generated", "textures": {"layer0": f"rpg:item/material/{name}"}}, 2)
        out[m["item"]] = {"name": f"{m['color']}{m['name']}§r§7 (보스 재료)", "glint": True, "stack": 64}
    return out


def main():
    more = vk.load(os.path.join(CORE, "rules_more.json"))
    b = more["BOSSES"][KEY]
    ent_path = os.path.join(RES, "mmorpg", "entities.json")
    ents = vk.load(ent_path)
    ents[EID] = behavior(b)
    vk.write_json(ent_path, ents)
    mats_path = os.path.join(MM, "materials.json")
    mats = vk.load(mats_path)
    mats.update(material_icons(more["BOSS_MATERIALS"]))
    vk.write_json(mats_path, mats, 2)
    for code in ("ko_kr", "en_us"):
        p = os.path.join(RPG, "lang", code + ".json")
        d = vk.load(p)
        d["entity.rpg.boss_" + KEY] = b["name"]
        vk.write_json(p, d, 2)
    print(f"{EID}: hp {b['hp']} scale {b['scale']} box {b['box']} — materials {sorted(k for k in mats if 'loki' in k or 'puppet' in k)}")


if __name__ == "__main__":
    main()
