#!/usr/bin/env python3
"""2026-12-19 신의 시험 (스토리 보스 — 번개 이나에 · 불 포르티아) 자원 만들기 (tools/more_monsters.py 가 끝에 부름 — 애드온 엔티티를 다시 옮겨도 남게).

사용자: "스토리에 속성 신이랑 싸우는 갓도 넣고 싶음 스토리 보스로 번개랑 불만 플레이어랑 싸우게 하고 싶은네" · 고른 것 "사람 크기 + 거대한 형상".
몸은 신 스킨의 뼈 몸 배우 (mmorpg.fabric.vanilla.RigActor — 표시 엔티티, 모든 클라이언트가 같은 것을 봄) 라 보스 엔티티 자체는 보이지 않음:
맞는 칸 · 체력 · 보스 막대만 (모델 = geometry.rpg_blank — rpg:prop_label 과 같은 빈 모델).

tools/god_bosses.py
- 쓰는 곳 (있으면 바꿈 · 없으면 더함):
  · src/main/resources/mmorpg/entities.json — 행동 (rpg:boss_<키>: 보스 막대 이름 · 체력 · 몸 상자 · 중력 · 충돌 없음 — 모듈이 매 틱 옮김)
  · assets/mmorpg/bedrock/entities.json — 그리기 (빈 모델)
  · 제단 블록 rpg:altar_<키> (blockstates · models · items · textures/block/altar/<키>_*) — 운영 · 영상용 (섬 맵의 보스 필드는 제단 없음)
  · assets/rpg/lang (엔티티 · 제단 이름)
수치는 core/src/main/resources/mmorpg/rules_more.json BOSSES.<키> (GOD_BOSS_ORDER 의 키).
"""
import json
import os

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "src", "main", "resources")
RPG = os.path.join(RES, "assets", "rpg")
MM = os.path.join(RES, "assets", "mmorpg")
CORE = os.path.join(ROOT, "core", "src", "main", "resources", "mmorpg")

# 제단 그림 색 (신마다): 바탕 돌 · 어두운 돌 · 띠 둘 · 금 · 빛
ALTAR = {
    # 이나에: 남색 바탕 · 볏짚 금줄 · 금빛 번개
    "laeta": {"stone": (126, 128, 132), "dark": (36, 50, 111), "band": (220, 190, 107), "band2": (248, 243, 230), "gold": (242, 193, 78), "light": (255, 240, 150)},
    # 포르티아: 흑요석 바탕 · 붉은 띠 · 불씨
    "fortia": {"stone": (92, 70, 58), "dark": (23, 17, 15), "band": (200, 38, 28), "band2": (201, 119, 43), "gold": (194, 115, 65), "light": (255, 170, 70)},
}
# 제단 윗면 무늬 (16 × 16 — 금 칸): 번개 · 불꽃
GLYPH = {
    "laeta": [(9, 3), (8, 4), (9, 4), (7, 5), (8, 5), (6, 6), (7, 6), (6, 7), (7, 7), (8, 7), (9, 7), (8, 8), (9, 8), (7, 9), (8, 9), (6, 10), (7, 10), (6, 11), (5, 12)],
    "fortia": [(8, 3), (7, 4), (8, 4), (7, 5), (8, 5), (9, 5), (6, 6), (7, 6), (9, 6), (6, 7), (9, 7), (10, 7), (5, 8), (6, 8), (10, 8), (5, 9), (10, 9), (5, 10), (6, 10), (9, 10), (10, 10),
               (6, 11), (7, 11), (8, 11), (9, 11)],
}
RING = [(6, 2), (7, 2), (8, 2), (9, 2), (4, 3), (5, 3), (10, 3), (11, 3), (3, 4), (12, 4), (3, 5), (12, 5), (2, 6), (13, 6), (2, 7), (13, 7), (2, 8), (13, 8),
        (2, 9), (13, 9), (3, 10), (12, 10), (3, 11), (12, 11), (4, 12), (5, 12), (10, 12), (11, 12), (6, 13), (7, 13), (8, 13), (9, 13)]


def load(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def write_json(path, data, indent=None):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        if indent:
            json.dump(data, f, ensure_ascii=False, indent=indent)
        else:
            json.dump(data, f, ensure_ascii=False, separators=(",", ":"))
        f.write("\n")


def behavior(key, b):
    """행동 팩 엔티티 (공허 기사와 같은 모양: 중력 · 충돌 없음, 이동 0 — 모듈이 매 틱 옮김). 속성은 번쩍임 · 분노만 (모델이 없어 쓰지 않지만 엔진이 보냄)"""
    hp = b["hp"]
    props = {
        "rpg:flash": {"type": "bool", "client_sync": True, "default": False},
        "rpg:rage": {"type": "bool", "client_sync": True, "default": False},
    }
    comps = {
        "minecraft:type_family": {"family": ["rpg_boss", key, "mob", "god"]},
        "minecraft:health": {"value": hp, "max": hp},
        "minecraft:attack": {"damage": 1},
        "minecraft:collision_box": {"width": b["box"][0], "height": b["box"][1]},
        "minecraft:scale": {"value": b["scale"]},
        "minecraft:physics": {"has_gravity": False, "has_collision": False},
        "minecraft:pushable": {"is_pushable": False, "is_pushable_by_piston": False},
        "minecraft:knockback_resistance": {"value": 1.0},
        "minecraft:fire_immune": {},
        "minecraft:breathable": {"breathes_air": True, "breathes_water": True, "suffocate_time": 0, "total_supply": 15},
        "minecraft:follow_range": {"value": 30, "max": 30},
        "minecraft:nameable": {"always_show": True, "allow_name_tag_renaming": False},
        "minecraft:persistent": {},
        "minecraft:boss": {"hud_range": 48, "should_darken_sky": False, "name": f"§e[Lv.{b['level']}] §6{b['title']} §c{b['name']}"},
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


def altar(key):
    """제단 그림 (다른 제단과 같은 틀 — 테두리 · 금 고리 · 가운데 무늬 / 옆: 돌 벽돌 + 띠 + 금 고리) · 블록 · 아이템 모델"""
    c = ALTAR[key]
    d = os.path.join(RPG, "textures", "block", "altar")
    os.makedirs(d, exist_ok=True)
    top = Image.new("RGBA", (16, 16), c["dark"] + (255,))
    p = top.load()
    for i in range(16):
        for j in (0, 15):
            p[i, j] = c["stone"] + (255,)
            p[j, i] = c["stone"] + (255,)
    for (x, y) in RING:
        p[x, y] = c["gold"] + (255,)
    for (x, y) in GLYPH[key]:
        p[x, y] = c["light"] + (255,)
    for (x, y) in ((4, 4), (11, 4), (4, 11), (11, 11)):
        p[x, y] = c["band2"] + (255,)
    top.save(os.path.join(d, f"{key}_top.png"))
    side = Image.new("RGBA", (16, 16), c["dark"] + (255,))
    s = side.load()
    for y in range(16):
        for x in range(16):
            if y in (0, 5, 10, 15) or x == 0 or x == 8 and (y < 5 or y > 10):
                col = c["dark"]
            else:
                col = c["stone"]
            if 6 <= y <= 9:
                col = c["band"] if (x + y) % 5 else c["band2"]
            s[x, y] = col + (255,)
    for y in range(5, 11):
        s[6, y] = c["gold"] + (255,)
        s[9, y] = c["gold"] + (255,)
    for x in range(6, 10):
        s[x, 5] = c["gold"] + (255,)
        s[x, 10] = c["gold"] + (255,)
    side.save(os.path.join(d, f"{key}_side.png"))
    Image.new("RGBA", (16, 16), c["dark"] + (255,)).save(os.path.join(d, f"{key}_bottom.png"))
    path = f"altar_{key}"
    write_json(os.path.join(RPG, "blockstates", path + ".json"), {"variants": {"": {"model": f"rpg:block/{path}"}}}, 2)
    write_json(os.path.join(RPG, "models", "block", path + ".json"), {"parent": "minecraft:block/cube_bottom_top", "textures": {
        "top": f"rpg:block/altar/{key}_top", "bottom": f"rpg:block/altar/{key}_bottom", "side": f"rpg:block/altar/{key}_side"}}, 2)
    write_json(os.path.join(RPG, "items", path + ".json"), {"model": {"type": "minecraft:model", "model": f"rpg:block/{path}"}}, 2)


def disguise_skins():
    """분신 스킨 (신의 시험 1페이즈 — 포르티아의 분신 티아): god_skins.py 의 그림 함수 → textures/entity/god/<이름>.png"""
    import sys
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import god_skins
    d = os.path.join(RPG, "textures", "entity", "god")
    os.makedirs(d, exist_ok=True)
    import ch6_skins
    import job_skins  # 2026-12-26 직업 스킬 배우 (다크 나이트 라스트 벨의 거대한 망자 기사)
    fns = [("tia", god_skins.tia), ("gardun", god_skins.gardun), ("light_body", god_skins.light_body)] + list(ch6_skins.SKINS.items()) + list(job_skins.SKINS.items())
    for name, fn in fns:
        skin, _ = fn()
        skin.save(os.path.join(d, name + ".png"))
        print(f"분신 스킨 {name}.png")


def capes():
    """신의 시험 배우의 망토 (등 소품 — 신 NPC 는 마네킹 프로필 망토라 배우에는 따로): 망토 그림 (64 × 32 바닐라 망토 배치) 을 아이템 그림으로 옮기고
    10 × 16 × 1 판 모델 (원점 = 목 뒤 위 가운데 — BossFortia.look 이 ops 로 등에 붙임). 바깥 (뒤 · +z · south) = 그림 (1,1)-(11,17) · 안 = (12,1)-(22,17)"""
    for key in ("fortia",):
        src = os.path.join(RPG, "textures", "entity", "god", key + "_cape.png")
        if not os.path.exists(src):
            continue
        dst = os.path.join(RPG, "textures", "item", "god", key + "_cape.png")
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        Image.open(src).convert("RGBA").save(dst)

        def uv(x0, y0, x1, y1):
            return [x0 / 4, y0 / 2, x1 / 4, y1 / 2]

        tex = f"rpg:item/god/{key}_cape"
        faces = {"south": uv(1, 1, 11, 17), "north": uv(12, 1, 22, 17), "west": uv(0, 1, 1, 17), "east": uv(11, 1, 12, 17), "up": uv(1, 0, 11, 1),
                 "down": uv(11, 0, 21, 1)}
        model = {"textures": {"0": tex, "particle": tex},
                 "elements": [{"from": [3, -8, 8], "to": [13, 8, 9], "faces": {d: {"uv": u, "texture": "#0"} for d, u in faces.items()}}]}
        write_json(os.path.join(RPG, "models", "item", "god", key + "_cape.json"), model)
        write_json(os.path.join(RPG, "items", "god", key + "_cape.json"), {"model": {"type": "minecraft:model", "model": f"rpg:item/god/{key}_cape"}})
        print(f"망토 소품 rpg:god/{key}_cape")


def main():
    disguise_skins()
    capes()
    more = load(os.path.join(CORE, "rules_more.json"))
    ent_path = os.path.join(RES, "mmorpg", "entities.json")
    rend_path = os.path.join(MM, "bedrock", "entities.json")
    ents = load(ent_path)
    rend = load(rend_path)
    blank = rend["entities"]["rpg:prop_label"]
    names = {}
    for key in more.get("GOD_BOSS_ORDER", []):
        b = more["BOSSES"][key]
        eid = f"rpg:boss_{key}"
        ents[eid] = behavior(key, b)
        rend["entities"][eid] = {"identifier": eid, "materials": dict(blank["materials"]), "textures": dict(blank["textures"]), "geometry": dict(blank["geometry"]),
                                 "render_controllers": list(blank["render_controllers"])}
        altar(key)
        names[key] = b["name"]
        print(f"{eid}: box {b['box']} hp {b['hp']} (빈 모델 — 몸은 뼈 몸 배우)")
    write_json(ent_path, ents)
    write_json(rend_path, rend)
    for code in ("ko_kr", "en_us"):
        p = os.path.join(RPG, "lang", code + ".json")
        d = load(p)
        for key, name in names.items():
            d["entity.rpg.boss_" + key] = name
            d["block.rpg.altar_" + key] = name + " 제단"
        write_json(p, d, 2)


if __name__ == "__main__":
    main()
