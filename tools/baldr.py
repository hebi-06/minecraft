#!/usr/bin/env python3
"""2027-01-01 주간 레이드 보스 발드르 (Lv.60 — 공허가 죽음을 먹어 버린 빛의 신) 의 행동 엔티티 · 재료 그림 · 이름 (tools/more_monsters.py 가 loki.py 뒤 · pc_bosses.py 앞에 부름).

- 모델 · 동작 · 텍스처는 tools/chunky_baldr.py (큰 덩어리 모델 — 사용자 사진 「타이탄 크래그」 느낌) → tools/boss_art/baldr → tools/pc_bosses.py (PC 표 baldr).
- 행동: 로키와 같은 모양 (tools/loki.py behavior — 모듈 BossBaldr 가 매 틱 옮김) · 속성 rpg:gait (걷기 무게) · rpg:phase (1 = 온몸이 먹힘 — 텍스처 rage · idle2).
- 렌더 컨트롤러 controller.render.rpg_boss_baldr: Array.skin 을 rpg:phase 로 고름.
- 보스 재료 셋 (rules_more BOSS_MATERIALS baldr_twig · sun_shard · oath_thread): 아이콘 32×32 (모델처럼 납작한 색 덩어리) · items · models · materials.json 이름.
- 제단 블록 rpg:altar_baldr (공허의 기사 제단 그림을 그대로 씀 — 전당은 제단 블록 없이 원에 들어서면 도전 창) · 이름 (assets/rpg/lang).

  python3 tools/baldr.py
"""
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import loki  # noqa: E402
import void_knight as vk  # noqa: E402

ROOT, RES, RPG, MM, CORE = loki.ROOT, loki.RES, loki.RPG, loki.MM, loki.CORE
KEY = "baldr"
EID = "rpg:boss_baldr"
CONTROLLER = "controller.render.rpg_boss_baldr"

OUT = (27, 20, 44, 255)          # 둘레 줄
GOLD = [(126, 74, 20), (196, 126, 32), (244, 182, 58), (255, 222, 120), (255, 246, 200)]
STONE = [(128, 118, 132), (176, 170, 176), (222, 218, 214), (255, 253, 246)]
VOID = [(28, 18, 62), (52, 32, 104), (94, 54, 168), (156, 98, 244), (226, 196, 255)]


class Dot:
    """점 그림 (32×32): 네모 · 줄을 칠하고 둘레에 어두운 줄"""

    def __init__(self):
        self.p = {}

    def box(self, x, y, w, h, c):
        for i in range(w):
            for j in range(h):
                self.p[(x + i, y + j)] = c

    def line(self, x0, y0, x1, y1, c, w=1):
        n = max(abs(x1 - x0), abs(y1 - y0), 1)
        for t in range(n + 1):
            x, y = round(x0 + (x1 - x0) * t / n), round(y0 + (y1 - y0) * t / n)
            for i in range(w):
                for j in range(w):
                    self.p[(x + i, y + j)] = c

    def put(self, x, y, c):
        self.p[(x, y)] = c

    def image(self):
        im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        for (x, y) in list(self.p):
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                q = (x + dx, y + dy)
                if q not in self.p and 0 <= q[0] < 32 and 0 <= q[1] < 32:
                    im.putpixel(q, OUT)
        for (x, y), c in self.p.items():
            if 0 <= x < 32 and 0 <= y < 32:
                im.putpixel((x, y), (*c, 255))
        return im


def berry(d, x, y):
    d.box(x, y, 5, 5, GOLD[2])
    d.box(x, y, 5, 1, GOLD[3])
    d.box(x, y, 1, 5, GOLD[3])
    d.box(x + 1, y + 1, 2, 2, GOLD[4])
    d.box(x, y + 4, 5, 1, GOLD[1])
    d.box(x + 4, y + 1, 1, 4, GOLD[1])


def twig():
    """빛을 꿰뚫은 가지: 왼아래에서 오른위로 곧은 흰 가지 · 곁가지 둘 · 끝마다 네모난 금 열매"""
    d = Dot()
    d.line(5, 26, 22, 9, STONE[1], 3)
    d.line(5, 26, 22, 9, STONE[3], 2)
    for k in range(3):
        d.put(8 + k * 5, 25 - k * 5, STONE[0])
    d.line(12, 18, 9, 11, STONE[2], 2)
    d.line(17, 15, 24, 18, STONE[2], 2)
    berry(d, 21, 4)
    berry(d, 6, 6)
    berry(d, 23, 17)
    d.box(3, 27, 3, 2, VOID[3])
    d.put(3, 27, VOID[4])
    return d.image()


def shard():
    """꺼진 해 조각: 부서진 후광 한 토막 — 왼쪽은 금, 오른쪽은 별이 박힌 밤, 가운데 금이 간 경계"""
    d = Dot()
    rows = [(13, 19), (11, 21), (9, 23), (7, 25), (5, 26), (5, 27), (4, 27), (4, 28), (5, 28), (6, 27), (7, 26), (9, 26), (10, 24), (12, 23), (13, 21), (15, 19)]
    for i, (a, b) in enumerate(rows):
        for y in (4 + i * 3 // 2, 5 + i * 3 // 2):
            edge = 15 + (1 if (i // 2) % 2 else -1)
            for x in range(a, b + 1):
                if x <= edge:
                    k = 3 if x <= a + 1 or i < 2 else 1 if y > 22 else 2
                    d.p[(x, y)] = GOLD[k]
                else:
                    k = 2 if x >= b - 1 else 0 if y > 20 else 1
                    d.p[(x, y)] = VOID[k]
            d.p[(edge + 1, y)] = VOID[4] if i % 3 else (255, 255, 255)
    for x, y in ((8, 10), (9, 10), (10, 10), (10, 11), (10, 12), (7, 17), (8, 17), (9, 17), (9, 18), (12, 20), (13, 20)):
        d.put(x, y, GOLD[0])
    for x, y in ((20, 9), (23, 13), (19, 16), (24, 17), (21, 21)):
        d.put(x, y, (255, 255, 255))
    d.box(7, 8, 3, 1, GOLD[4])
    return d.image()


def thread():
    """맹세의 금실: 네모난 실패에 감긴 금실 · 풀려나온 끝"""
    d = Dot()
    d.box(8, 4, 16, 4, STONE[2])
    d.box(8, 4, 16, 1, STONE[3])
    d.box(8, 7, 16, 1, STONE[0])
    d.box(8, 22, 16, 4, STONE[2])
    d.box(8, 22, 16, 1, STONE[3])
    d.box(8, 25, 16, 1, STONE[0])
    for j in range(14):
        c = GOLD[2] if j % 3 == 0 else GOLD[3] if j % 3 == 1 else GOLD[1]
        d.box(10, 8 + j, 12, 1, c)
        d.put(10, 8 + j, GOLD[1])
        d.put(21, 8 + j, GOLD[0])
    for j in range(0, 14, 3):
        d.box(12, 9 + j, 3, 1, GOLD[4])
    d.line(21, 19, 26, 21, GOLD[3], 1)
    d.line(26, 21, 27, 27, GOLD[2], 1)
    d.line(27, 27, 23, 29, GOLD[3], 1)
    d.box(14, 5, 4, 2, VOID[2])
    d.box(14, 23, 4, 2, VOID[2])
    return d.image()


def material_icons(mats):
    out = {}
    for k, art in {"baldr_twig": twig, "sun_shard": shard, "oath_thread": thread}.items():
        m = mats[k]
        name = m["item"].split(":")[1]
        art().save(os.path.join(RPG, "textures", "item", "material", f"{name}.png"))
        vk.write_json(os.path.join(RPG, "items", f"{name}.json"), {"model": {"type": "minecraft:model", "model": f"rpg:item/{name}"}}, 2)
        vk.write_json(os.path.join(RPG, "models", "item", f"{name}.json"), {"parent": "minecraft:item/generated", "textures": {"layer0": f"rpg:item/material/{name}"}}, 2)
        out[m["item"]] = {"name": f"{m['color']}{m['name']}§r§7 (보스 재료)", "glint": True, "stack": 64}
    return out


def main():
    more = vk.load(os.path.join(CORE, "rules_more.json"))
    b = more["BOSSES"][KEY]
    ent_path = os.path.join(RES, "mmorpg", "entities.json")
    ents = vk.load(ent_path)
    beh = loki.behavior(b)
    beh["components"]["minecraft:type_family"] = {"family": ["rpg_boss", KEY, "mob", "void"]}
    # 머리 (높이 21 ~ 28칸) 안에 이름표 글자가 박혀 보임 (CI 53128612641) — 이름은 보스 막대에 있으므로 늘 보이는 이름표를 끔
    beh["components"]["minecraft:nameable"] = {"always_show": False, "allow_name_tag_renaming": False}
    ents[EID] = beh
    vk.write_json(ent_path, ents)
    rend_path = os.path.join(MM, "bedrock", "entities.json")
    rend = vk.load(rend_path)
    rend["render_controllers"][CONTROLLER] = {
        "arrays": {"textures": {"Array.skin": ["Texture.default", "Texture.rage"]}},
        "geometry": "Geometry.default",
        "materials": [{"*": "Material.default"}],
        "textures": ["Array.skin[q.property('rpg:phase')]"],
        "overlay_color": {"r": 1.0, "g": 0.86, "b": 0.5, "a": "q.property('rpg:flash') ? 0.35 : 0.0"},
    }
    rend["entities"].setdefault(EID, {})["render_controllers"] = [CONTROLLER]
    vk.write_json(rend_path, rend)
    mats_path = os.path.join(MM, "materials.json")
    mats = vk.load(mats_path)
    mats.update(material_icons(more["BOSS_MATERIALS"]))
    vk.write_json(mats_path, mats, 2)
    for code in ("ko_kr", "en_us"):
        p = os.path.join(RPG, "lang", code + ".json")
        d = vk.load(p)
        d["entity.rpg.boss_" + KEY] = b["name"]
        d["block.rpg.altar_" + KEY] = b["name"] + " 제단 (주간 레이드)"
        vk.write_json(p, d, 2)
    vk.write_json(os.path.join(RPG, "blockstates", f"altar_{KEY}.json"), {"variants": {"": {"model": "rpg:block/altar_void_knight"}}}, 2)
    vk.write_json(os.path.join(RPG, "items", f"altar_{KEY}.json"), {"model": {"type": "minecraft:model", "model": "rpg:block/altar_void_knight"}}, 2)
    vk.write_json(os.path.join(RPG, "models", "block", f"altar_{KEY}.json"), {"parent": "rpg:block/altar_void_knight"})
    print(f"{EID}: hp {b['hp']} scale {b['scale']} box {b['box']}")


if __name__ == "__main__":
    main()
