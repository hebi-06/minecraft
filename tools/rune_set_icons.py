#!/usr/bin/env python3
"""룬 재개발 (2026-11-17) 새 룬 30 의 아이템 그림 · 정의 · 모델 — 등급 테 (옛 힘 룬 그림의 테 그대로) + 룬마다 룬 글자 (엘더 푸타르크 · 묶음 글자) · 룬 색.

계열 · 스탯 표시는 없음 (사용자 "표시를 없애"): 글자 색은 그 룬의 색 (원소 · 컨셉), 테는 등급 색.

tools/rune_set_icons.py            그림 · items/*.json · models/item/*.json 을 씀
tools/rune_set_icons.py --sheet P   대조용 큰 그림 (P.png)
"""
import json
import os
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg")
TEX = os.path.join(RES, "textures", "item", "rune")
GRADES = ["common", "rare", "noble", "hero", "transcend"]

# 글자: 9 × 15 칸의 선 (x0, y0, x1, y1 …  — 꺾인 선은 이어진 점)
G = {
    "dagaz": [[(0, 0), (0, 14)], [(8, 0), (8, 14)], [(0, 0), (8, 14)], [(8, 0), (0, 14)]],
    "jera": [[(4, 1), (1, 4), (4, 7)], [(4, 7), (7, 10), (4, 13)]],
    "raidho": [[(1, 0), (1, 14)], [(1, 0), (6, 3), (1, 7)], [(1, 7), (7, 14)]],
    "isa": [[(4, 0), (4, 14)]],
    "kenaz": [[(7, 1), (1, 7), (7, 13)]],
    "algiz": [[(4, 2), (4, 14)], [(4, 7), (0, 2)], [(4, 7), (8, 2)]],
    "sowilo": [[(7, 0), (2, 5), (7, 9), (2, 14)]],
    "naudiz": [[(4, 0), (4, 14)], [(1, 4), (7, 10)]],
    "perthro": [[(1, 0), (1, 14)], [(1, 0), (4, 3), (7, 0)], [(1, 14), (4, 11), (7, 14)]],
    "laguz": [[(2, 0), (2, 14)], [(2, 0), (7, 4)]],
    "uruz": [[(1, 14), (1, 1), (7, 4), (7, 14)]],
    "berkano": [[(1, 0), (1, 14)], [(1, 0), (6, 3), (1, 7), (6, 10), (1, 14)]],
    "fehu": [[(1, 0), (1, 14)], [(1, 5), (7, 0)], [(1, 9), (7, 4)]],
    "hagalaz": [[(1, 0), (1, 14)], [(7, 0), (7, 14)], [(1, 4), (7, 10)]],
    "ehwaz": [[(1, 14), (1, 0), (4, 4), (7, 0), (7, 14)]],
    "frost": [[(4, 0), (4, 14)], [(4, 6), (0, 2)], [(4, 6), (8, 2)], [(4, 8), (0, 12)], [(4, 8), (8, 12)]],
    "firestorm": [[(1, 0), (1, 14)], [(7, 0), (7, 14)], [(7, 2), (2, 7), (7, 12)]],
    "othala": [[(4, 0), (8, 5), (4, 10), (0, 5), (4, 0)], [(6, 8), (1, 14)], [(2, 8), (7, 14)]],
    "thurisaz": [[(2, 0), (2, 14)], [(2, 4), (7, 7), (2, 10)]],
    "ansuz": [[(1, 0), (1, 14)], [(1, 0), (7, 4)], [(1, 4), (7, 8)]],
    "eihwaz": [[(4, 0), (4, 14)], [(4, 0), (7, 3)], [(4, 14), (1, 11)]],
    "blizzard": [[(1, 0), (1, 14)], [(4, 0), (4, 14)], [(7, 0), (7, 14)], [(1, 4), (7, 10)]],
    "ingwaz": [[(4, 2), (8, 7), (4, 12), (0, 7), (4, 2)]],
    "mannaz": [[(1, 0), (1, 14)], [(7, 0), (7, 14)], [(1, 0), (7, 6)], [(7, 0), (1, 6)]],
    "tiwaz_down": [[(4, 0), (4, 14)], [(0, 9), (4, 14), (8, 9)]],
    "gebo": [[(0, 1), (8, 13)], [(8, 1), (0, 13)]],
    "moon": [[(7, 0), (4, 2), (3, 5), (3, 9), (4, 12), (7, 14)], [(5, 5), (8, 9)], [(8, 5), (5, 9)]],
    "meteor": [[(8, 0), (3, 10)], [(0, 7), (3, 10), (6, 13)]],
    "star": [[(4, 0), (4, 14)], [(0, 7), (8, 7)], [(1, 2), (7, 12)], [(7, 2), (1, 12)]],
    "wunjo": [[(2, 0), (2, 14)], [(2, 0), (7, 3), (2, 6)]],
    # 2026-11-28 근접 딜 새 룬 다섯 (RuneMelee): 크로스 컷 = 가운데 가로획을 지른 X · 브루탈 클리브 = 자루에 달린 넓은 반달 날 · 팬텀 스러스트 = 코등이 있는 위 창끝 ·
    # 모탈 스트라이크 = 양날 처형 도끼 · 그랜드 크로스 = 긴 세로 십자가
    "crosscut": [[(0, 0), (8, 14)], [(8, 0), (0, 14)], [(2, 7), (6, 7)]],
    "cleave": [[(2, 0), (2, 14)], [(2, 0), (6, 2), (8, 6), (6, 10), (2, 12)]],
    "thrust": [[(4, 1), (4, 14)], [(1, 4), (4, 0), (7, 4)], [(1, 8), (7, 8)]],
    "headsman": [[(4, 0), (4, 14)], [(4, 2), (0, 0), (0, 7), (4, 5)], [(4, 2), (8, 0), (8, 7), (4, 5)]],
    "grandcross": [[(4, 0), (4, 14)], [(0, 4), (8, 4)], [(3, 14), (5, 14)]],
    # 2026-11-28 지원 새 룬 다섯 (RuneSupport): 라이프 볼트 = 잎이 달린 위로 솟는 빛살 · 워 드럼 = 엇갈린 북채 아래 북 · 새크리드 서클 = 원 안의 십자 ·
    # 발키리 송 = 날개 한 쌍에 세운 창 · 에덴 블룸 = 줄기 위에 핀 꽃
    "lifebolt": [[(4, 14), (4, 1)], [(1, 4), (4, 1), (7, 4)], [(4, 10), (7, 7)], [(4, 12), (1, 9)]],
    "wardrum": [[(1, 7), (7, 7), (7, 14), (1, 14), (1, 7)], [(1, 7), (4, 11), (7, 7)], [(0, 0), (4, 4)], [(8, 0), (4, 4)]],
    "sacredcircle": [[(3, 2), (5, 2), (7, 4), (7, 10), (5, 12), (3, 12), (1, 10), (1, 4), (3, 2)], [(4, 0), (4, 14)], [(0, 7), (8, 7)]],
    "valkyrie": [[(4, 0), (4, 14)], [(3, 2), (4, 0), (5, 2)], [(4, 7), (0, 3), (1, 9), (4, 9)], [(4, 7), (8, 3), (7, 9), (4, 9)]],
    "eden": [[(4, 14), (4, 8)], [(4, 8), (1, 5), (4, 1), (7, 5), (4, 8)], [(4, 8), (0, 6)], [(4, 8), (8, 6)], [(2, 12), (4, 11), (6, 12)]],
    # 2026-12-03 새 룬 19 의 1묶음 번개 다섯 (RuneVolt — 전기 원소의 보랏빛): 스파크 체인 = 갈래 친 번개 · 라이트닝 스트라이크 = 구름 아래 벼락 ·
    # 스태틱 케이지 = 번개를 가둔 우리 · 썬더 클리브 = 내려꽂은 칼 끝의 세 갈래 · 스톰 클라우드 = 큰 구름 아래 벼락 둘
    "sparkchain": [[(7, 0), (3, 6), (6, 8), (1, 14)], [(6, 8), (8, 12)]],
    "strike": [[(0, 4), (1, 2), (3, 1), (5, 1), (7, 2), (8, 4)], [(5, 4), (2, 9), (6, 9), (3, 14)]],
    "cage": [[(0, 0), (8, 0)], [(0, 14), (8, 14)], [(0, 0), (0, 14)], [(8, 0), (8, 14)], [(5, 2), (3, 7), (6, 7), (4, 12)]],
    "tcleave": [[(4, 0), (4, 9)], [(2, 3), (6, 3)], [(4, 9), (1, 14)], [(4, 9), (4, 14)], [(4, 9), (7, 14)]],
    "storm": [[(0, 5), (0, 3), (2, 1), (4, 2), (6, 0), (8, 3), (8, 5), (0, 5)], [(2, 7), (1, 11)], [(6, 7), (4, 10), (6, 10), (5, 14)]],
    # 2026-12-03 새 룬 19 의 2묶음 물 넷 (RuneWater — 바닷빛 물): 타이드 래시 = 끝이 말린 물 채찍 · 메일스트롬 = 안으로 감기는 소용돌이 ·
    # 하이드로 캐논 = 윤기 있는 큰 물방울 · 타이달 웨이브 = 말려 넘어오는 파도
    "lash": [[(1, 14), (2, 11), (4, 9), (6, 8), (7, 6), (7, 3), (5, 1), (3, 2), (3, 4), (5, 4)]],
    "maelstrom": [[(4, 7), (5, 8), (3, 9), (2, 7), (3, 5), (6, 5), (7, 8), (6, 11), (3, 12), (1, 11), (0, 8), (0, 5), (2, 2), (5, 1), (8, 2)]],
    "cannon": [[(4, 0), (1, 6), (1, 10), (4, 13), (7, 10), (7, 6), (4, 0)], [(3, 8), (3, 10), (4, 11)]],
    "wave": [[(0, 14), (1, 9), (3, 5), (6, 2), (8, 3), (8, 6), (6, 7), (5, 5)], [(3, 14), (4, 11), (7, 10)]],
    # 2026-12-03 새 룬 19 의 3묶음 쏘고 던지는 다섯 (RuneSky — 은빛 하늘빛): 피어싱 애로 = 촉 · 깃이 달린 위 화살 · 팰컨 다이브 = 날개를 치켜들고 내리꽂는 매 ·
    # 블레이드 팬 = 한 점에서 부채꼴로 퍼지는 칼날 셋 · 크레센트 글레이브 = 두 호가 끝에서 만나는 초승달 · 스카이 보우 = 아래를 겨눈 활 (활대 · 시위 · 화살)
    "pierce": [[(4, 0), (4, 14)], [(1, 3), (4, 0), (7, 3)], [(2, 14), (4, 11), (6, 14)]],
    "falcon": [[(0, 6), (1, 3), (2, 1), (4, 6), (6, 1), (7, 3), (8, 6)], [(4, 6), (4, 12)], [(2, 12), (4, 14), (6, 12)]],
    "fan": [[(4, 14), (4, 0)], [(4, 14), (0, 2)], [(4, 14), (8, 2)], [(2, 10), (6, 10)]],
    "glaive": [[(7, 0), (3, 2), (1, 7), (3, 12), (7, 14)], [(7, 0), (5, 3), (4, 7), (5, 11), (7, 14)]],
    "bow": [[(0, 6), (1, 3), (4, 1), (7, 3), (8, 6)], [(0, 6), (4, 8), (8, 6)], [(4, 1), (4, 14)], [(2, 12), (4, 14), (6, 12)]],
    # 2026-12-03 새 룬 19 의 4묶음 힘 · 체력 · 지원 다섯 (RuneBrawn · RuneWater): 어퍼 크래시 = 위로 그은 칼 아래 꺾인 땅 · 볼더 토스 = 날아가는 바위 (모난 덩이 · 자취) ·
    # 체인 훅 = 사슬 고리 셋 끝의 갈고리 · 워터 베일 = 사람을 감싼 물방울 막 · 힐링 레인 = 구름 아래 빗줄기 셋
    "upper": [[(4, 0), (4, 9)], [(2, 2), (4, 0), (6, 2)], [(0, 14), (2, 11), (4, 13), (6, 11), (8, 14)]],
    "boulder": [[(2, 2), (5, 0), (8, 2), (8, 7), (5, 9), (1, 8), (0, 4), (2, 2)], [(4, 2), (5, 5), (3, 7)], [(0, 11), (3, 11)], [(2, 14), (6, 14)]],
    "hook": [[(4, 0), (4, 3)], [(3, 4), (5, 4), (5, 6), (3, 6), (3, 4)], [(4, 7), (4, 10)], [(4, 10), (4, 13), (7, 13), (8, 10)], [(4, 13), (1, 13), (0, 10)]],
    "veil": [[(4, 0), (1, 3), (0, 7), (1, 11), (4, 14), (7, 11), (8, 7), (7, 3), (4, 0)], [(4, 4), (2, 8), (3, 10), (5, 10), (6, 8), (4, 4)]],
    "rain": [[(0, 4), (1, 2), (3, 1), (5, 1), (7, 2), (8, 4), (0, 4)], [(1, 7), (0, 10)], [(4, 7), (3, 12)], [(7, 7), (6, 10)], [(2, 13), (1, 14)]],
}

# 룬 → (글자, 색) — 색은 그 룬의 원소 · 컨셉 (무지개 없음)
RUNES = {
    "earthbreaker": ("common", "dagaz", (232, 150, 70)),
    "boomerangaxe": ("common", "jera", (238, 92, 62)),
    "galerush": ("common", "raidho", (120, 236, 192)),
    "icelance": ("common", "isa", (150, 216, 255)),
    "salamander": ("common", "kenaz", (255, 132, 52)),
    "rampart": ("common", "algiz", (242, 214, 120)),
    "solarwave": ("rare", "sowilo", (255, 214, 92)),
    "chainarrow": ("rare", "naudiz", (190, 230, 112)),
    "shadowstrike": ("rare", "perthro", (222, 92, 232)),
    "undine": ("rare", "laguz", (92, 182, 255)),
    "aurochs": ("rare", "uruz", (226, 176, 92)),
    "grove": ("rare", "berkano", (152, 240, 122)),
    "fissureslam": ("noble", "fehu", (212, 122, 62)),
    "bladehail": ("noble", "hagalaz", (204, 226, 255)),
    "thundervolley": ("noble", "ehwaz", (255, 236, 112)),
    "frostburst": ("noble", "frost", (172, 240, 255)),
    "firestorm": ("noble", "firestorm", (255, 112, 62)),
    "fortress": ("noble", "othala", (208, 196, 172)),
    "titanhammer": ("hero", "thurisaz", (255, 172, 82)),
    "runejavelin": ("hero", "ansuz", (255, 240, 182)),
    "shadowblitz": ("hero", "eihwaz", (202, 82, 255)),
    "blizzard": ("hero", "blizzard", (202, 236, 255)),
    "gnome": ("hero", "ingwaz", (192, 152, 92)),
    "bastion": ("hero", "mannaz", (255, 226, 142)),
    "skyfall": ("transcend", "tiwaz_down", (255, 216, 122)),
    "berserker": ("transcend", "gebo", (255, 72, 62)),
    "lunaexec": ("transcend", "moon", (216, 226, 255)),
    "meteor": ("transcend", "meteor", (255, 122, 52)),
    "spiritking": ("transcend", "star", (255, 240, 202)),
    "immortaloath": ("transcend", "wunjo", (255, 210, 112)),
    "crosscut": ("common", "crosscut", (96, 236, 236)),
    "brutalcleave": ("rare", "cleave", (255, 120, 60)),
    "phantomthrust": ("noble", "thrust", (226, 96, 246)),
    "mortalstrike": ("hero", "headsman", (244, 62, 70)),
    "grandcross": ("transcend", "grandcross", (255, 222, 110)),
    "lifebolt": ("common", "lifebolt", (120, 246, 150)),
    "wardrum": ("rare", "wardrum", (255, 128, 64)),
    "sacredcircle": ("noble", "sacredcircle", (255, 232, 150)),
    "valkyriesong": ("hero", "valkyrie", (176, 214, 255)),
    "edenbloom": ("transcend", "eden", (255, 150, 206)),
    "sparkchain": ("common", "sparkchain", (200, 168, 255)),
    "lightningstrike": ("rare", "strike", (176, 156, 255)),
    "staticcage": ("noble", "cage", (150, 200, 255)),
    "thundercleave": ("noble", "tcleave", (214, 140, 255)),
    "stormcloud": ("hero", "storm", (160, 146, 255)),
    "tidelash": ("common", "lash", (92, 196, 255)),
    "maelstrom": ("rare", "maelstrom", (70, 150, 255)),
    "hydrocannon": ("noble", "cannon", (120, 212, 255)),
    "tidalwave": ("hero", "wave", (64, 136, 246)),
    "piercingarrow": ("common", "pierce", (200, 232, 255)),
    "falcondive": ("rare", "falcon", (170, 214, 255)),
    "bladefan": ("rare", "fan", (214, 228, 250)),
    "crescentglaive": ("noble", "glaive", (190, 206, 255)),
    "skybow": ("transcend", "bow", (150, 212, 255)),
    "uppercrash": ("rare", "upper", (236, 170, 90)),
    "bouldertoss": ("noble", "boulder", (206, 160, 110)),
    "chainhook": ("noble", "hook", (196, 214, 236)),
    "waterveil": ("noble", "veil", (110, 206, 255)),
    "healingrain": ("hero", "rain", (150, 236, 230)),
}

OX, OY = 11, 8  # 글자 칸의 왼쪽 위 (32 × 32 그림 — 옛 글자 자리)


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def line(p0, p1):
    (x0, y0), (x1, y1) = p0, p1
    n = max(abs(x1 - x0), abs(y1 - y0), 1)
    return [(round(x0 + (x1 - x0) * i / n), round(y0 + (y1 - y0) * i / n)) for i in range(n + 1)]


def glyph_pixels(name):
    pts = set()
    for poly in G[name]:
        for a, b in zip(poly, poly[1:]):
            for x, y in line(a, b):
                pts.add((x, y))
                pts.add((x + 1, y))  # 두 칸 굵기
    return pts


def frame(grade):
    """옛 힘 룬 그림에서 글자를 지운 등급 테 (안쪽은 줄마다 양 끝의 바탕 색을 이어 칠함)"""
    im = Image.open(os.path.join(TEX, f"rune_str_{grade}.png")).convert("RGBA")
    px = im.load()
    out = im.copy()
    po = out.load()
    for y in range(3, 25):
        left = px[9, y]
        right = px[22, y]
        for x in range(10, 22):
            t = (x - 9) / 13.0
            c = mix(left[:3], right[:3], t)
            po[x, y] = c + (255,)
    return out


def draw(name):
    grade, g, col = RUNES[name]
    im = frame(grade)
    po = im.load()
    pts = glyph_pixels(g)
    light = mix(col, (255, 255, 255), 0.45)
    dark = tuple(int(c * 0.32) for c in col)
    # 빛 무리 (글자 둘레 한 칸 — 바탕에 색을 조금)
    halo = set()
    for (x, y) in pts:
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1):
                q = (x + dx, y + dy)
                if q not in pts:
                    halo.add(q)
    for (x, y) in halo:
        X, Y = OX + x, OY + y
        if 0 <= X < 32 and 0 <= Y < 32:
            r, g2, b, a = po[X, Y]
            po[X, Y] = mix((r, g2, b), col, 0.28) + (a,)
    # 그림자 (오른쪽 아래 한 칸)
    for (x, y) in pts:
        q = (x + 1, y + 1)
        if q not in pts:
            X, Y = OX + q[0], OY + q[1]
            if 0 <= X < 32 and 0 <= Y < 32:
                po[X, Y] = dark + (255,)
    for (x, y) in pts:
        X, Y = OX + x, OY + y
        # 왼쪽 위 가장자리는 밝게 (빛을 받은 면)
        edge = (x - 1, y) not in pts or (x, y - 1) not in pts
        po[X, Y] = (light if edge else col) + (255,)
    return im


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
        f.write("\n")


def item_json(name):
    base = {"type": "minecraft:model", "model": f"rpg:item/{name}"}
    entries = [{"threshold": i, "model": {"type": "minecraft:composite", "models": [dict(base), {"type": "minecraft:model", "model": f"rpg:item/rune/break_{i}"}]}}
               for i in range(1, 7)]
    return {"model": {"type": "minecraft:range_dispatch", "property": "minecraft:custom_model_data", "index": 0, "fallback": base, "entries": entries}}


def main():
    if "--sheet" in sys.argv:
        out = sys.argv[sys.argv.index("--sheet") + 1]
        names = list(RUNES)
        S = 8
        sheet = Image.new("RGBA", (8 * (32 * S + 16), 5 * (32 * S + 16)), (34, 34, 42, 255))
        for i, n in enumerate(names):
            im = draw(n).resize((32 * S, 32 * S), Image.NEAREST)
            gi = GRADES.index(RUNES[n][0])
            col = [k for k in names if RUNES[k][0] == RUNES[n][0]].index(n)
            sheet.alpha_composite(im, (col * (32 * S + 16), gi * (32 * S + 16)))
        sheet.save(out)
        print("sheet", out)
        return
    for n, (grade, _, _) in RUNES.items():
        rid = f"rune_{n}_{grade}"
        draw(n).save(os.path.join(TEX, rid + ".png"))
        write_json(os.path.join(RES, "items", rid + ".json"), item_json(rid))
        write_json(os.path.join(RES, "models", "item", rid + ".json"), {"parent": "minecraft:item/generated", "textures": {"layer0": f"rpg:item/rune/{rid}"}})
    print("wrote", len(RUNES), "rune icons")


if __name__ == "__main__":
    main()
