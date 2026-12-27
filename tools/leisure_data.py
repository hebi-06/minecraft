#!/usr/bin/env python3
"""2026-12-27 낚시 · 채집 · 도감 · 요리 규칙 (사용자 "낚시랑 채집 컨텐츠 만들고 싶음 도감 컨텐츠도" — 카드: 셋 다 한 번에 · 게이지 붙잡기 ·
도감 보상 칭호 · 꾸미기 + 작은 영구 스탯 + 골드 · 재료 · 전설 물고기 · 요리).

python3 tools/leisure_data.py
  → core/src/main/resources/mmorpg/leisure.json      (core Leisure 가 읽음)
  → src/main/resources/mmorpg/cosmetics.json 의 도감 보상 장식 (칭호 · 오라 — "reward" = 보상으로만, 사지 못함)

물고기 74 (섬 열둘 × 여섯 = 일반 둘 · 희귀 · 고귀 · 영웅 · 초월 + 전설 둘), 표류물 12, 채집물 48 (섬마다 넷), 요리 12.
물 종류: sea (바다) · fresh (민물 — 강 · 호수 · 연못 · 폭포 밑 · 논 모두) · paddy (번개 나라 논만) · fall (폭포 밑 웅덩이만).
그림 (tools/leisure_icons.py) 은 shape · colors 를 읽음.
"""
import json
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "core", "src", "main", "resources", "mmorpg", "leisure.json")
COS = os.path.join(ROOT, "src", "main", "resources", "mmorpg", "cosmetics.json")

GRADES = ["common", "rare", "noble", "hero", "transcend"]

# 섬 (IslandTravel.groupOf — 뱀의 섬 · 갈매기 바위 · 물개 바위는 바다 섬): 이름 · 도감 줄 차례 · 레벨 (실버 단위) · 띠 색
REGIONS = [
    ("midgard", "마을 섬", 1, "7FD36E"),
    ("harvest", "농장 섬", 5, "E7C24A"),
    ("sands", "사막 섬", 15, "E8B36A"),
    ("tides", "바다 섬", 22, "4FB6E8"),
    ("thunder", "번개 나라 섬", 25, "F2D547"),
    ("snowcrown", "눈꽃성 섬", 32, "A8DFFF"),
    ("frost", "북쪽 섬", 35, "CFE8F5"),
    ("shieldwall", "불 나라 섬", 45, "F06A3A"),
    ("muspel", "무스펠 섬", 50, "FF8A2A"),
    ("cape", "균열 곶", 52, "9A7AD8"),
    ("rift", "공허 섬", 56, "B05CFF"),
    ("sage", "바위 나라 섬", 58, "C9A27A"),
]

# 등급: 고를 무게 · 숙련 경험치 (낚시 · 채집) · 파는 값 (실버 — × 섬 레벨 실버 단위 × 크기) · 게이지 (물고기 빠르기 · 방향 바꿈 확률 · 붙잡으면 오름 · 놓치면 내림)
GRADE_RULES = {
    "common": {"weight": 62, "fishXp": 5, "gatherXp": 4, "sell": 1, "gatherSell": 1, "speed": 0.55, "change": 0.025, "gain": 0.0085, "drain": 0.0055},
    "rare": {"weight": 24, "fishXp": 12, "gatherXp": 10, "sell": 3, "gatherSell": 2, "speed": 0.80, "change": 0.032, "gain": 0.0078, "drain": 0.0062},
    "noble": {"weight": 9.5, "fishXp": 30, "gatherXp": 24, "sell": 8, "gatherSell": 5, "speed": 1.10, "change": 0.040, "gain": 0.0072, "drain": 0.0070},
    "hero": {"weight": 3.8, "fishXp": 70, "gatherXp": 55, "sell": 20, "gatherSell": 12, "speed": 1.65, "change": 0.056, "gain": 0.0066, "drain": 0.0082},
    "transcend": {"weight": 0.7, "fishXp": 160, "gatherXp": 120, "sell": 60, "gatherSell": 30, "speed": 2.15, "change": 0.068, "gain": 0.0060, "drain": 0.0095},
}

# 물고기 움직임: calm (느긋 — 목표를 천천히) · dart (가끔 멀리 튐) · drift (한쪽으로 흐르다 돌아옴) · wild (자주 튐) · legend (번쩍 옮김 · 가짜)
BEHAVIOR = {
    "calm": {"speed": 0.85, "change": 0.8, "jump": 0.25},
    "dart": {"speed": 1.0, "change": 1.0, "jump": 0.75},
    "drift": {"speed": 0.9, "change": 0.7, "jump": 0.35},
    "wild": {"speed": 1.15, "change": 1.3, "jump": 0.65},
    "legend": {"speed": 1.35, "change": 1.5, "jump": 0.9},
}

# 물고기: id · 이름 · 등급 · 섬 · 물 · 때 · 날씨 · 크기 (cm) · 움직임 · 그림 꼴 · 색 (몸 · 배 · 지느러미 · 무늬) · 무늬 · 한 줄
F = []


def fish(id, name, grade, region, water, time, weather, size, beh, shape, colors, pattern, lore):
    F.append({"id": id, "name": name, "grade": grade, "region": region, "water": water, "time": time, "weather": weather,
              "size": list(size), "behavior": beh, "shape": shape, "colors": colors, "pattern": pattern, "lore": lore})


fish("midgard_crucian", "붕어", "common", "midgard", "fresh", "any", "any", (10, 30), "calm", "round", ["8C8A3E", "D8CE8A", "6E6A2C", "5E5C24"], "scales", "어느 연못에나 사는 물고기. 낚시는 여기서부터.")
fish("midgard_scad", "전갱이", "common", "midgard", "sea", "any", "any", (15, 35), "calm", "long", ["6F8FB0", "DDE6EE", "4E6A88", "C9D6E4"], "line", "항구 물살을 따라 떼로 다닌다.")
fish("midgard_rainbow_trout", "무지개송어", "rare", "midgard", "fresh", "any", "any", (30, 65), "dart", "long", ["7F9A6A", "F1E2C8", "5F7A4E", "E87A8E"], "stripe", "옆구리의 분홍 띠가 햇빛에 번진다.")
fish("midgard_leaf_carp", "세계수 잎잉어", "noble", "midgard", "fresh", "day", "any", (40, 85), "drift", "round", ["5FA24A", "E8E6A0", "3E7A30", "C8E05A"], "leaf", "비늘에 잎맥 무늬가 있다. 세계수 그늘에서 자란다고.")
fish("midgard_moon_sweetfish", "달빛 은어", "hero", "midgard", "fresh", "night", "any", (20, 40), "dart", "long", ["B8C4D8", "F4F6FF", "8C9AB8", "FFFFFF"], "glow", "달이 뜨면 물 위로 은빛 길을 낸다.")
fish("midgard_dew_koi", "세계수 이슬 잉어", "transcend", "midgard", "fresh", "any", "rain", (60, 110), "wild", "round", ["E8F8EE", "FFFFFF", "9AE0B0", "6FD3A0"], "glow", "비 오는 날 세계수 잎에서 떨어진 이슬이 물고기가 되었다는 이야기가 있다.")

fish("harvest_loach", "미꾸라지", "common", "harvest", "fresh", "any", "any", (8, 20), "drift", "eel", ["8A6A44", "C8A878", "6A4E30", "5A3E22"], "spots", "논두렁 진흙 속에서 꼬물거린다.")
fish("harvest_catfish", "메기", "common", "harvest", "fresh", "any", "any", (30, 90), "calm", "whisker", ["5A5E62", "B8B4A8", "3E4246", "2E3236"], "none", "수염으로 물 바닥을 더듬는다.")
fish("harvest_golden_carp", "황금 잉어", "rare", "harvest", "fresh", "day", "any", (35, 70), "calm", "round", ["E8B23A", "FFE6A0", "C08A1E", "FFD866"], "scales", "풍년이 들면 강에 금빛이 돈다고 한다.")
fish("harvest_moon_trout", "수확달 송어", "noble", "harvest", "fresh", "night", "any", (35, 75), "dart", "long", ["D88A3A", "F8DDB0", "A8602A", "FFB060"], "stripe", "수확의 달이 뜨는 밤에만 강을 거슬러 오른다.")
fish("harvest_pumpkin_snakehead", "호박등 가물치", "hero", "harvest", "fresh", "night", "any", (50, 100), "wild", "long", ["2E2A24", "6E5A40", "1E1A16", "FF9A2E"], "lantern", "몸의 무늬가 호박등처럼 빛난다. 허수아비 킹의 짚 냄새를 좋아한다.")
fish("harvest_gullinbursti", "굴린부르스티 잉어", "transcend", "harvest", "fresh", "day", "any", (70, 130), "wild", "round", ["F2C04A", "FFF0B0", "D89A20", "FFE070"], "bristle", "프레이르의 황금 멧돼지처럼 등에 금빛 갈기가 솟아 있다.")

fish("sands_sand_loach", "모래 미꾸리", "common", "sands", "fresh", "any", "any", (10, 25), "drift", "eel", ["C8A870", "EAD8A8", "A8885A", "9A7A4A"], "spots", "오아시스 바닥 모래 속에 숨는다.")
fish("sands_boxfish", "사막 거북복", "common", "sands", "sea", "day", "any", (15, 35), "calm", "box", ["E8C84A", "FFF0A8", "C8A428", "3E3A2E"], "dots", "단단한 껍데기 덕에 모래 폭풍에도 끄떡없다.")
fish("sands_oasis_guppy", "오아시스 구피", "rare", "sands", "fresh", "day", "any", (4, 9), "dart", "small", ["4AC8C0", "D8F8F0", "2AA0E0", "FF7AA8"], "tail", "꼬리가 작은 깃발처럼 펄럭인다.")
fish("sands_mirage_fish", "신기루 물고기", "noble", "sands", "fresh", "day", "any", (25, 50), "wild", "long", ["E8E0D0", "FFFFFF", "C8B8A0", "F8C8A0"], "shimmer", "잡기 전까지 진짜인지 아무도 모른다.")
fish("sands_sand_eel", "모래뱀 장어", "hero", "sands", "sea", "night", "any", (80, 180), "drift", "eel", ["B8905A", "E8D0A0", "8A6A3A", "5A4228"], "diamond", "밤바다 모래톱을 뱀처럼 미끄러진다.")
fish("sands_sun_koi", "태양 비늘 잉어", "transcend", "sands", "fresh", "day", "any", (60, 120), "wild", "round", ["FF9A2A", "FFE8A0", "E86A10", "FFD040"], "glow", "한낮의 해를 비늘마다 하나씩 담았다.")

fish("tides_mackerel", "고등어", "common", "tides", "sea", "any", "any", (25, 45), "dart", "long", ["3A6A9A", "E0E8F0", "2A4E78", "1A2E48"], "wave", "등의 물결무늬가 파도를 닮았다.")
fish("tides_red_seabream", "참돔", "common", "tides", "sea", "any", "any", (30, 70), "calm", "round", ["E87A7A", "FFE0D8", "C85A5A", "6AC8F0"], "dots", "잔칫상에 오르는 붉은 도미.")
fish("tides_pufferfish", "복어", "rare", "tides", "sea", "any", "any", (15, 40), "drift", "puffer", ["C8A85A", "F8F0D0", "A0843A", "4A3A22"], "spots", "놀라면 공처럼 부푼다. 함부로 먹지 말 것.")
fish("tides_sea_knight", "해마 기사", "noble", "tides", "sea", "day", "any", (10, 30), "calm", "seahorse", ["F08A4A", "FFD0A0", "C8602A", "FFE070"], "rings", "꼬리를 창처럼 세우고 산호 성을 지킨다.")
fish("tides_kraken_spawn", "크라켄 새끼", "hero", "tides", "sea", "any", "rain", (40, 90), "wild", "squid", ["A84A6A", "F0B0C8", "7A2A4A", "FFD0E0"], "suckers", "비가 오면 수면 가까이 올라온다. 어미는 근처에 없길.")
fish("tides_ran_ray", "란의 진주 가오리", "transcend", "tides", "sea", "night", "any", (120, 300), "wild", "ray", ["2A4A9A", "C8D8F8", "1A2E6A", "F8F8FF"], "pearls", "바다의 여신 란의 그물에서 빠져나왔다는 가오리. 등에 진주가 박혀 있다.")

fish("thunder_snail", "논우렁이", "common", "thunder", "paddy", "any", "any", (3, 8), "calm", "snail", ["4A5A3A", "A8B088", "2E3A24", "C8C098"], "spiral", "벼 사이를 느릿느릿 기어 다닌다.")
fish("thunder_sweetfish", "은어", "common", "thunder", "fresh", "day", "any", (15, 30), "dart", "long", ["8A9A6A", "E8ECD8", "6A7A4A", "F8E070"], "line", "맑은 물에서만 산다. 수박 냄새가 난다고.")
fish("thunder_koi", "비단잉어", "rare", "thunder", "fresh", "any", "any", (40, 80), "calm", "round", ["F8F4EE", "FFFFFF", "E8E0D8", "E84A3A"], "koi", "흰 몸에 붉은 무늬. 사당 연못의 자랑.")
fish("thunder_kappa_catfish", "갓파 메기", "noble", "thunder", "fresh", "any", "rain", (40, 90), "drift", "whisker", ["5A8A4A", "C8D8A0", "3A6A2E", "A8C8D8"], "dish", "머리에 접시 같은 무늬가 있다. 오이를 미끼로 쓰면 좋다는 소문.")
fish("thunder_bolt_catfish", "벼락 메기", "hero", "thunder", "fresh", "any", "thunder", (50, 110), "wild", "whisker", ["3A3E5A", "A8A8C8", "2A2E48", "FFE04A"], "bolt", "천둥이 치는 밤에만 물 위로 오른다. 몸에서 찌릿한 소리가 난다.")
fish("thunder_dragon_carp", "등용 잉어", "transcend", "thunder", "fall", "any", "any", (80, 150), "wild", "dragon", ["E8B84A", "FFF0C0", "3AA0E0", "FFE070"], "glow", "폭포를 거슬러 오르면 용이 된다는 잉어. 수염이 벌써 자랐다.")

fish("snow_ice_trout", "얼음 송어", "common", "snowcrown", "fresh", "any", "any", (25, 50), "calm", "long", ["8AB8D8", "E8F4FF", "6A98B8", "C8E8FF"], "dots", "차가운 호수에서도 꼬리를 힘차게 친다.")
fish("snow_snowflake_jelly", "눈송이 해파리", "common", "snowcrown", "sea", "any", "any", (10, 30), "drift", "jelly", ["D8ECFF", "FFFFFF", "A8D0F0", "FFFFFF"], "flake", "눈송이처럼 물에 떠다닌다. 쏘이면 차갑다.")
fish("snow_crystal_smelt", "수정 빙어", "rare", "snowcrown", "fresh", "day", "any", (10, 20), "dart", "small", ["D8F0FF", "FFFFFF", "A8D8F8", "88C8F0"], "clear", "몸이 비쳐 뼈가 보인다.")
fish("snow_frostflower_carp", "서리꽃 잉어", "noble", "snowcrown", "fresh", "any", "any", (40, 80), "calm", "round", ["F0F8FF", "FFFFFF", "C8E0F8", "6AA8E8"], "flower", "흰 몸에 푸른 서리꽃이 피었다.")
fish("snow_mirror_fish", "얼음 거울고기", "hero", "snowcrown", "fresh", "night", "any", (30, 60), "wild", "flat", ["C8D8E8", "FFFFFF", "98A8C0", "E8F8FF"], "mirror", "비늘이 거울처럼 매끈하다. 들여다보면 다른 하늘이 비친다는 말이 있다.")
fish("snow_queen_tear", "얼음 여왕의 눈물", "transcend", "snowcrown", "fresh", "night", "any", (15, 30), "wild", "drop", ["A8E0FF", "FFFFFF", "6AC0FF", "E8FBFF"], "glow", "얼음 여왕이 단 한 번 흘린 눈물이 호수에 떨어져 물고기가 되었다고 한다.")

fish("frost_smelt", "빙어", "common", "frost", "fresh", "any", "any", (8, 15), "dart", "small", ["B8C8D0", "F0F8FF", "98A8B0", "E8F0F8"], "clear", "얼음 구멍 아래 반짝이는 작은 물고기.")
fish("frost_cod", "대구", "common", "frost", "sea", "any", "any", (40, 100), "calm", "long", ["8A7A60", "E0D8C8", "6A5A42", "5A4A34"], "spots", "입이 커서 뭐든 삼킨다.")
fish("frost_arctic_char", "북극 곤들매기", "rare", "frost", "fresh", "any", "any", (30, 70), "dart", "long", ["5A6A5A", "F07A4A", "3E4A3E", "F8E0C8"], "dots", "배가 노을처럼 붉다.")
fish("frost_aurora_salmon", "오로라 연어", "noble", "frost", "fresh", "night", "any", (50, 100), "wild", "long", ["4AC8A0", "E8FFF4", "B05CE8", "8AF0C8"], "aurora", "북쪽 하늘의 빛을 몸에 두르고 강을 오른다.")
fish("frost_icefang_pike", "얼음 이빨 강꼬치", "hero", "frost", "fresh", "any", "any", (60, 130), "wild", "pike", ["6A8AA8", "D8E8F8", "4A6A88", "F8FFFF"], "stripe", "이빨이 얼음 송곳처럼 날카롭다. 손가락 조심.")
fish("frost_njord_star", "니외르드의 바다별", "transcend", "frost", "sea", "night", "any", (30, 60), "wild", "star", ["3AD8D0", "E8FFFF", "1AA0A8", "FFF8C0"], "glow", "바다의 신 니외르드가 스카디에게 보낸 선물이라는 이야기가 전해진다.")

fish("shield_ember_minnow", "불씨 피라미", "common", "shieldwall", "fresh", "any", "any", (8, 18), "dart", "small", ["E86A2A", "FFD0A0", "C84A1A", "FFE070"], "line", "작지만 꼬리 끝이 불씨처럼 빛난다.")
fish("shield_red_rockfish", "붉은 쏨뱅이", "common", "shieldwall", "sea", "any", "any", (20, 40), "calm", "spiky", ["C83A2A", "F8B0A0", "A02A1A", "6A1A12"], "spots", "가시가 많으니 장갑을 끼고 잡을 것.")
fish("shield_war_drum", "전쟁북 민어", "rare", "shieldwall", "sea", "day", "any", (50, 110), "calm", "long", ["A8784A", "E8D0A8", "7A5430", "D8A050"], "line", "물속에서 북소리 같은 울음을 낸다.")
fish("shield_shield_boxfish", "방패 거북복", "noble", "shieldwall", "sea", "any", "any", (25, 50), "drift", "box", ["B8683A", "F0C890", "3A2A2E", "E8B050"], "shield", "등껍질에 방패 성벽의 문양이 새겨져 있다.")
fish("shield_volcano_eel", "화산 장어", "hero", "shieldwall", "sea", "night", "any", (80, 160), "wild", "eel", ["2A2226", "5A3A2E", "1A1418", "FF7A2A"], "cracks", "갈라진 무늬 사이로 용암빛이 흐른다.")
fish("shield_fortia_sword", "포르티아의 불꽃 칼고기", "transcend", "shieldwall", "sea", "day", "any", (150, 320), "wild", "sword", ["C82A2A", "FFD0A0", "8A1A1A", "FFC040"], "glow", "전쟁의 신이 던진 창이 바다에 떨어져 물고기가 되었다고 한다.")

fish("muspel_ash_goby", "잿빛 망둑", "common", "muspel", "sea", "any", "any", (8, 20), "drift", "small", ["7A7470", "C8C0B8", "5A5450", "3A3430"], "spots", "화산재가 내려앉은 바다 바닥에 붙어 산다.")
fish("muspel_fire_salamander", "화염 도롱뇽", "common", "muspel", "fresh", "any", "any", (15, 35), "calm", "salamander", ["C8321E", "FF9A5A", "2A1A16", "FFD040"], "spots", "뜨거운 샘에서 헤엄친다. 물고기는 아니지만 도감에는 있다.")
fish("muspel_obsidian_crab", "흑요석 게", "rare", "muspel", "sea", "any", "any", (10, 30), "drift", "crab", ["2A2430", "6A5A70", "1A141E", "FF8A3A"], "cracks", "껍데기가 흑요석처럼 반질거린다.")
fish("muspel_char_carp", "숯 잉어", "noble", "muspel", "fresh", "night", "any", (40, 80), "calm", "round", ["3A3434", "8A7A70", "2A2424", "FF6A2A"], "ember", "숯처럼 검은 비늘 사이로 불씨가 붉다.")
fish("muspel_surtr_eel", "수르트의 불꽃 장어", "hero", "muspel", "sea", "night", "any", (100, 200), "wild", "eel", ["E84A1A", "FFC070", "A02A0A", "FFE860"], "flame", "불꽃 거인의 칼끝에서 떨어진 불꽃이 바다에서 헤엄친다.")
fish("muspel_giant_heart", "불꽃 거인의 심장어", "transcend", "muspel", "sea", "any", "any", (60, 120), "wild", "round", ["5A1A12", "FF8A3A", "3A0E0A", "FFE070"], "core", "가슴 속에서 작은 해가 뛴다.")

fish("cape_rift_anchovy", "균열 멸치", "common", "cape", "sea", "any", "any", (5, 12), "dart", "small", ["5A6070", "C8CCD8", "3A4050", "8A7AD8"], "line", "균열 빛을 따라 몰려다닌다.")
fish("cape_black_rockfish", "검은 우럭", "common", "cape", "sea", "any", "any", (25, 50), "calm", "spiky", ["2E2E38", "7A7A88", "1A1A22", "5A5A6A"], "spots", "곶 바위틈에서 꼼짝 않고 기다린다.")
fish("cape_crack_eel", "틈새 뱀장어", "rare", "cape", "sea", "night", "any", (60, 120), "drift", "eel", ["1E1A26", "5A4A70", "120E18", "B07AFF"], "seam", "몸을 따라 보랏빛 금이 나 있다.")
fish("cape_void_jelly", "공허 해파리", "noble", "cape", "sea", "any", "any", (20, 50), "drift", "jelly", ["6A3AA8", "E0C8FF", "4A2280", "FFFFFF"], "glow", "속이 텅 빈 것처럼 보인다. 들여다보면 어지럽다.")
fish("cape_king_crab", "선왕의 투구게", "hero", "cape", "sea", "day", "any", (30, 70), "calm", "crab", ["6A7080", "C8CCD8", "4A5060", "E8C050"], "crown", "등딱지가 투구를 닮았다. 테두리에 금빛 줄이 있다.")
fish("cape_abyss_fish", "대균열 심연어", "transcend", "cape", "sea", "night", "any", (100, 250), "wild", "angler", ["1A1424", "4A3A6A", "0E0A16", "C8A0FF"], "lure", "대균열 아래 가장 깊은 곳에서 올라왔다. 이마의 빛을 보면 안 된다.")

fish("rift_eyeless", "눈 없는 물고기", "common", "rift", "fresh", "any", "any", (10, 25), "calm", "long", ["D8B8C0", "F8E8EC", "B898A0", "E8C8D0"], "none", "빛이 없는 물에서 눈을 잃었다.")
fish("rift_void_minnow", "공허 피라미", "common", "rift", "sea", "any", "any", (6, 14), "dart", "small", ["3A2A4A", "8A7AA0", "2A1E36", "B05CFF"], "line", "작고 재빠르다. 꼬리에 공허 빛이 남는다.")
fish("rift_lantern_fish", "망자의 등불고기", "rare", "rift", "fresh", "night", "any", (15, 35), "drift", "angler", ["4A6A8A", "B8D8F0", "2A4A6A", "9AF0FF"], "lure", "굘 강에서 망자의 길을 비춘다고 한다.")
fish("rift_star_ray", "별빛 가오리", "noble", "rift", "sea", "night", "any", (80, 200), "calm", "ray", ["1E2A4A", "8A9AC8", "121A34", "FFF8C0"], "stars", "등에 별자리가 떠 있다. 이 하늘의 별은 아니다.")
fish("rift_fungus_jelly", "수정 버섯 해파리", "hero", "rift", "fresh", "any", "any", (20, 50), "wild", "jelly", ["E87AD8", "FFE0F8", "6AE0F0", "FFFFFF"], "glow", "수정 버섯 숲 아래 웅덩이에서 피어난다.")
fish("rift_hel_half", "헬의 반쪽고기", "transcend", "rift", "fresh", "night", "any", (50, 100), "wild", "half", ["8AB8C8", "E8F4F8", "2A3A44", "F8F8F0"], "half", "반은 살아 있고 반은 뼈다. 헬이 굘 강에 풀어 둔 것이라는 말이 있다.")

fish("sage_crayfish", "바위틈 가재", "common", "sage", "fresh", "any", "any", (8, 20), "calm", "crayfish", ["A85A3A", "E8B898", "7A3A22", "5A2A18"], "segments", "집게를 들고 바위틈에서 버틴다.")
fish("sage_stone_flounder", "돌가자미", "common", "sage", "sea", "any", "any", (25, 50), "drift", "flat", ["8A8478", "C8C0B0", "6A6458", "5A544A"], "stone", "돌바닥과 똑같아 보인다.")
fish("sage_weightless", "무게 없는 물고기", "rare", "sage", "fresh", "any", "any", (15, 35), "drift", "round", ["E8E4D8", "FFFFFF", "C8C0B0", "A8D8F0"], "bubbles", "건져 올리면 손 위에서 떠오른다.")
fish("sage_scale_bream", "저울 비늘 도미", "noble", "sage", "sea", "day", "any", (40, 80), "calm", "round", ["B8904A", "F0D8A0", "8A6A30", "E8C050"], "balance", "비늘 하나하나가 같은 무게라고 한다.")
fish("sage_tablet_ray", "규율의 석판 가오리", "hero", "sage", "sea", "any", "any", (100, 220), "wild", "ray", ["5A5E6A", "B8BCC8", "3A3E48", "E8D8A0"], "runes", "등에 새겨진 줄글은 아직 아무도 읽지 못했다.")
fish("sage_fossil_fish", "첫 말의 화석어", "transcend", "sage", "fresh", "any", "any", (60, 120), "wild", "round", ["C89A4A", "F8E0A8", "8A6A2A", "FFF0B0"], "runes", "몸에 첫 말이 새겨진 살아 있는 화석.")

# 전설 (초월 등급 · 도감 전설 줄): 폭포 밑 웅덩이에서만. 안드바리 = 낮 · 로키 연어 = 밤 (8장을 끝낸 사람 · 처음 한 번은 빠져나감 — 그물이 있어야)
fish("legend_andvari", "안드바리", "transcend", "legend", "fall", "day", "any", (90, 150), "legend", "pike", ["E8B83A", "FFF0B0", "C08A1A", "FFFFFF"], "glow",
     "폭포 밑에 사는 황금 강꼬치. 본디 난쟁이였다고 한다. 반지만은 절대 내주지 않는다.")
fish("legend_loki_salmon", "로키 연어", "transcend", "legend", "fall", "night", "any", (80, 140), "legend", "long", ["3A8A4A", "E8F0C8", "1E5A2E", "E8C050"], "glow",
     "폭포 밑으로 숨은 장난꾸러기 연어. 꼬리가 가는 것은 누군가 꽉 붙잡았던 탓이라고.")
for f in F:
    if f["region"] == "legend":
        f["legend"] = True

# 표류물 (낚시로 가끔 — 다른 신화의 물건 · 이야기 복선): id · 이름 · 등급 · 한 줄
DRIFTS = [
    ("drift_olive_crown", "올리브 가지 화관", "common", "바다 건너 어딘가의 승리자에게 씌운 관. 잎이 아직 푸르다."),
    ("drift_ogham_stick", "오검 문자 막대", "common", "줄을 그어 새긴 글자. 이 섬의 어떤 글과도 닮지 않았다."),
    ("drift_amphora", "금 간 항아리", "common", "검은 그림이 그려진 항아리. 포도주 냄새가 희미하게 난다."),
    ("drift_star_map", "병 속 별 지도", "common", "별자리가 이 하늘과 조금씩 어긋나 있다."),
    ("drift_lyre_string", "부서진 리라 줄", "rare", "튕기면 저승까지 들릴 것 같은 소리가 난다고 한다."),
    ("drift_mistletoe", "겨우살이 가지", "rare", "작은 가지 하나. 어느 신도 이것에게만은 맹세를 받지 못했다."),
    ("drift_owl_coin", "올빼미 은화", "rare", "한 면에 올빼미가 새겨진 동전. 지혜의 여신의 새라고 한다."),
    ("drift_golden_fleece", "금양모 한 올", "noble", "햇빛 아래서 실처럼 빛나는 양털 한 가닥."),
    ("drift_cauldron_shard", "큰 솥 조각", "noble", "아무리 퍼도 줄지 않는 솥의 조각이라고 한다."),
    ("drift_stone_scale", "돌이 된 비늘", "hero", "만지면 손끝이 잠깐 굳는다."),
    ("drift_light_shard", "빛의 검 부스러기", "hero", "어떤 칼에서 떨어진 빛. 아직 따뜻하다."),
    ("drift_wall_shard", "바다 끝 벽 조각", "transcend", "섬 바깥 바다 끝에서 떠내려온 매끈한 조각. 아무것도 비치지 않는다."),
]

# 채집물 (섬마다 넷 — 일반 둘 · 희귀 · 고귀): id · 이름 · 등급 · 섬 · 종류 (herb 약초 · flower 꽃 · ore 광석 · crystal 수정 · shell 조개 · bug 곤충 · mushroom 버섯) · 때 · 색 · 한 줄
G = []


def gather(id, name, grade, region, kind, time, colors, lore):
    G.append({"id": id, "name": name, "grade": grade, "region": region, "kind": kind, "time": time, "colors": colors, "lore": lore})


gather("midgard_leaf", "세계수 잎", "common", "midgard", "herb", "any", ["5FA24A", "A8D86A", "3E7A30"], "세계수 아래 떨어진 잎. 약초꾼들이 늘 찾는다.")
gather("midgard_meadow_honey", "들꽃 꿀", "common", "midgard", "flower", "any", ["F2C84A", "FFF0A0", "E87AA8"], "들꽃에 고인 달콤한 꿀.")
gather("midgard_dew_mushroom", "이슬 버섯", "rare", "midgard", "mushroom", "any", ["E8E0F0", "FFFFFF", "A898C8"], "아침 이슬을 머금은 흰 버섯.")
gather("midgard_tree_sap", "세계수 수액", "noble", "midgard", "herb", "any", ["E8B84A", "FFE8A0", "A87A2A"], "세계수 껍질에서 흘러나온 금빛 방울.")

gather("harvest_mint", "들 박하", "common", "harvest", "herb", "any", ["6AC86A", "C8F0A8", "3E8A3E"], "밭둑에 자라는 향긋한 풀.")
gather("harvest_sunseed", "해바라기 씨", "common", "harvest", "flower", "day", ["F2C030", "FFE890", "6A4A20"], "해를 따라 돌던 꽃이 남긴 씨앗.")
gather("harvest_golden_wheat", "황금 밀 이삭", "rare", "harvest", "herb", "any", ["E8C04A", "FFF0A8", "B88A2A"], "풍년의 이삭. 빵이 유난히 잘 부푼다.")
gather("harvest_firefly", "반딧불이", "noble", "harvest", "bug", "night", ["E8F04A", "FFFFC0", "6A7A2A"], "밤 밭둑에 떠다니는 작은 빛.")

gather("sands_wormwood", "사막 쑥", "common", "sands", "herb", "any", ["A8B888", "E0E8C8", "6A7A50"], "모래바람에도 꺾이지 않는 쑥.")
gather("sands_quartz", "모래 수정", "common", "sands", "crystal", "any", ["F0E0C0", "FFFFFF", "C8A878"], "모래 속에서 반짝이는 작은 수정.")
gather("sands_cactus_flower", "선인장꽃", "rare", "sands", "flower", "day", ["F07AA8", "FFD0E0", "4A8A4A"], "가시 끝에 피는 분홍 꽃.")
gather("sands_sun_beetle", "태양 풍뎅이", "noble", "sands", "bug", "day", ["E8A82A", "FFE070", "6A3A1A"], "등딱지에 작은 해가 떠 있다.")

gather("tides_kelp", "바다 다시마", "common", "tides", "herb", "any", ["4A7A3A", "8AB86A", "2A4A22"], "파도에 밀려온 긴 다시마.")
gather("tides_conch", "소라 껍데기", "common", "tides", "shell", "any", ["E8C8A8", "FFF0E0", "B88A6A"], "귀에 대면 파도 소리가 난다.")
gather("tides_pearl_clam", "진주 조개", "rare", "tides", "shell", "any", ["D8D0E0", "FFFFFF", "9A8AB0"], "운이 좋으면 진주가 들어 있다.")
gather("tides_starfish", "별 불가사리", "noble", "tides", "shell", "night", ["F08A4A", "FFD0A0", "C85A2A"], "밤 바닷가에 떨어진 별.")

gather("thunder_rice", "벼 이삭", "common", "thunder", "herb", "any", ["D8C87A", "F8F0C0", "8A7A3A"], "번개 나라 논의 벼.")
gather("thunder_bamboo", "죽순", "common", "thunder", "herb", "any", ["8AB84A", "D8F0A0", "5A7A2A"], "비 온 뒤 쑥쑥 자란다.")
gather("thunder_bolt_ear", "벼락 이삭", "rare", "thunder", "herb", "any", ["F2D547", "FFFFC0", "8A7A2A"], "벼락 맞은 자리에서만 자라는 금빛 이삭.")
gather("thunder_spark_firefly", "번개 반딧불", "noble", "thunder", "bug", "night", ["8AD8FF", "FFFFFF", "3A6AA8"], "깜박일 때마다 작은 번개가 튄다.")

gather("snow_crystal_flake", "눈꽃 결정", "common", "snowcrown", "crystal", "any", ["D8F0FF", "FFFFFF", "8AC8F0"], "녹지 않는 눈송이.")
gather("snow_ice_mint", "얼음 박하", "common", "snowcrown", "herb", "any", ["8AD8C8", "E8FFF8", "4A9A8A"], "입에 넣으면 숨결이 하얗게 언다.")
gather("snow_blue_ice", "푸른 얼음 수정", "rare", "snowcrown", "crystal", "any", ["6AB8F8", "D8F0FF", "3A78C8"], "궁전 얼음과 같은 푸른 수정.")
gather("snow_queen_rose", "얼음 여왕의 장미", "noble", "snowcrown", "flower", "any", ["A8D8FF", "FFFFFF", "5A98D8"], "얼음으로 된 장미. 꺾어도 시들지 않는다.")

gather("frost_moss", "서리 이끼", "common", "frost", "herb", "any", ["8AA8A0", "D8E8E0", "4A6A62"], "바위에 붙은 차가운 이끼.")
gather("frost_iron", "철광석", "common", "frost", "ore", "any", ["8A8A90", "D8C8B8", "5A5A62"], "대장장이들이 반기는 광석.")
gather("frost_flower", "서리꽃", "rare", "frost", "flower", "any", ["C8E8FF", "FFFFFF", "6AA0D8"], "서리 내린 아침에만 피는 꽃.")
gather("frost_aurora_moth", "오로라 나방", "noble", "frost", "bug", "night", ["6AE8C0", "E8FFF8", "A85CE8"], "날개에 북쪽 하늘의 빛이 흐른다.")

gather("shield_chili", "화염 고추", "common", "shieldwall", "herb", "any", ["E83A2A", "FF9A6A", "3A8A2A"], "한 입이면 입에서 불이 난다.")
gather("shield_red_iron", "붉은 철광", "common", "shieldwall", "ore", "any", ["A84A3A", "E8A890", "6A2A22"], "방패 성벽을 쌓은 붉은 돌.")
gather("shield_blade_flower", "칼꽃", "rare", "shieldwall", "flower", "any", ["E8E0E8", "FFFFFF", "C83A3A"], "꽃잎이 칼날처럼 곧다.")
gather("shield_fire_moth", "불나방", "noble", "shieldwall", "bug", "night", ["FF8A2A", "FFE070", "8A2A1A"], "불빛을 향해 날아드는 붉은 나방.")

gather("muspel_firestone", "화염석", "common", "muspel", "ore", "any", ["E8602A", "FFC070", "6A2A1A"], "손에 쥐면 따뜻하다.")
gather("muspel_ash_mushroom", "재 버섯", "common", "muspel", "mushroom", "any", ["8A8078", "D8D0C8", "4A4440"], "화산재 위에서 자라는 회색 버섯.")
gather("muspel_obsidian", "흑요석 조각", "rare", "muspel", "crystal", "any", ["3A2A4A", "8A7AA8", "1A1424"], "깨진 면이 칼처럼 날카롭다.")
gather("muspel_lava_flower", "용암꽃", "noble", "muspel", "flower", "any", ["FF6A1A", "FFE070", "8A1A0A"], "용암 곁에서만 피는 불꽃 같은 꽃.")

gather("cape_rift_weed", "균열 해초", "common", "cape", "herb", "any", ["4A3A6A", "9A8AC8", "2A2240"], "균열 물살에 보랏빛으로 물든 해초.")
gather("cape_black_sand", "검은 모래", "common", "cape", "ore", "any", ["3A3640", "8A8494", "1E1A24"], "균열 곶의 검은 모래. 자석처럼 쇠에 붙는다.")
gather("cape_void_pearl", "공허 진주", "rare", "cape", "shell", "any", ["8A5AC8", "E8D8FF", "4A2A80"], "속이 비친다. 안에서 무언가 움직인다.")
gather("cape_king_plate", "선왕의 갑옷 조각", "noble", "cape", "ore", "day", ["8A90A0", "E8E8F0", "C8A040"], "30년 전 원정대의 갑옷 조각. 금빛 문양이 남아 있다.")

gather("rift_crystal_mushroom", "수정 버섯", "common", "rift", "mushroom", "any", ["E87AD8", "FFE0F8", "8A3A9A"], "수정 버섯 숲의 작은 버섯.")
gather("rift_void_crystal", "공허 수정", "common", "rift", "crystal", "any", ["9A5AE8", "E8D0FF", "4A2A8A"], "공허의 빛이 굳은 수정.")
gather("rift_star_moss", "별빛 이끼", "rare", "rift", "herb", "night", ["4A6AC8", "D8E8FF", "1E2A6A"], "밤이면 이끼 사이로 별이 뜬다.")
gather("rift_dead_flower", "망자의 꽃", "noble", "rift", "flower", "any", ["D8E8F0", "FFFFFF", "6A8AA8"], "굘 강가에 핀 흰 꽃. 꺾으면 서늘하다.")

gather("sage_light_stone", "무게 없는 돌", "common", "sage", "ore", "any", ["D8D0C0", "FFFFFF", "8A8478"], "손을 놓으면 천천히 떠오른다.")
gather("sage_rock_moss", "바위 이끼", "common", "sage", "herb", "any", ["7A8A5A", "C8D8A0", "4A5A32"], "저울대 그늘에 자란 이끼.")
gather("sage_scale_crystal", "저울 수정", "rare", "sage", "crystal", "any", ["E8C86A", "FFF0C0", "A8883A"], "언제나 수평으로 놓이는 수정.")
gather("sage_word_tablet", "첫 말 석판 조각", "noble", "sage", "ore", "any", ["8A8E9A", "D8DCE8", "C8A050"], "첫 말이 새겨진 석판의 조각. 글자가 손끝에 따뜻하다.")

# 요리: id · 이름 · 등급 · 재료 (fish = 물고기 · gather = 채집물 id · kind = 채집 종류) · 버프 (스탯 트리 종류 → 값) · 한 줄
FOODS = [
    ("food_grilled_fish", "생선구이", "common", [{"fish": "common", "n": 1}, {"kind": "herb", "n": 1}], {"hpPct": 3}, "소금만 쳐도 맛있다."),
    ("food_fish_soup", "맑은 생선국", "common", [{"fish": "common", "n": 2}], {"def": 2}, "속이 든든해진다."),
    ("food_mushroom_stew", "버섯 스튜", "rare", [{"kind": "mushroom", "n": 2}, {"fish": "common", "n": 1}], {"def": 3, "hpPct": 2}, "버섯 향이 진한 스튜."),
    ("food_spicy_stew", "매운탕", "rare", [{"fish": "common", "n": 2}, {"gather": "shield_chili", "n": 1}], {"atk": 3}, "땀이 나는 만큼 힘이 난다."),
    ("food_sashimi", "모둠 회", "rare", [{"fish": "rare", "water": "sea", "n": 1}, {"kind": "herb", "n": 1}], {"critDmg": 6}, "신선한 바다 물고기를 얇게 떴다."),
    ("food_honey_salmon", "꿀 바른 연어", "noble", [{"fish": "noble", "n": 1}, {"kind": "flower", "n": 2}], {"speed": 5}, "달콤한 꿀에 구운 물고기."),
    ("food_seafood_pot", "해물 냄비", "noble", [{"kind": "shell", "n": 2}, {"fish": "common", "water": "sea", "n": 2}], {"hpPct": 6}, "조개와 물고기를 한 냄비에."),
    ("food_frost_salad", "서리 냉채", "noble", [{"gather": "snow_ice_mint", "n": 1}, {"fish": "noble", "n": 1}], {"cdr": 4}, "머리가 맑아지는 차가운 냉채."),
    ("food_lava_skewer", "화산 꼬치", "hero", [{"fish": "common", "regions": ["shieldwall", "muspel"], "n": 2}, {"gather": "muspel_firestone", "n": 1}], {"atk": 5}, "화염석에 구워 불맛이 난다."),
    ("food_thunder_bowl", "뇌전 덮밥", "hero", [{"gather": "thunder_rice", "n": 2}, {"fish": "hero", "n": 1}], {"crit": 3}, "한 숟갈마다 찌릿하다."),
    ("food_star_platter", "별빛 정식", "hero", [{"gather": "rift_star_moss", "n": 1}, {"fish": "common", "regions": ["rift", "cape"], "n": 2}], {"rune": 6}, "별빛 이끼를 곁들인 공허 물고기 정식."),
    ("food_world_feast", "세계수 만찬", "transcend", [{"fish": "transcend", "n": 1}, {"gather": "midgard_tree_sap", "n": 1}, {"kind": "flower", "n": 2}],
     {"atk": 4, "hpPct": 5, "speed": 3}, "세계수 아래에서 차린 잔치 한 상."),
]

# 낚싯대: 등급 · 이름 · 붙잡는 칸 배율 · 기다림 배율 · 운 (높은 등급 무게 + %) · 값 (실버 기본 · 실버 단위 레벨) · 골드 · 도감 물고기 수 조건
RODS = [
    {"id": "rod_wood", "name": "나무 낚싯대", "grade": "common", "zone": 1.00, "wait": 1.00, "luck": 0, "silver": 0, "level": 1, "gold": 0, "dex": 0},
    {"id": "rod_silver", "name": "은 낚싯대", "grade": "rare", "zone": 1.12, "wait": 0.85, "luck": 5, "silver": 30, "level": 15, "gold": 0, "dex": 0},
    {"id": "rod_gold", "name": "금 낚싯대", "grade": "noble", "zone": 1.25, "wait": 0.75, "luck": 10, "silver": 30, "level": 30, "gold": 0, "dex": 10},
    {"id": "rod_rune", "name": "룬 낚싯대", "grade": "hero", "zone": 1.40, "wait": 0.65, "luck": 18, "silver": 30, "level": 45, "gold": 0, "dex": 25},
    {"id": "rod_worldtree", "name": "세계수 낚싯대", "grade": "transcend", "zone": 1.55, "wait": 0.55, "luck": 25, "silver": 0, "level": 1, "gold": 15, "dex": 45},
]

# 도감 보상: 분류마다 모은 수 → 보상 (title · aura = 장식 id, stats = 영구 (스탯 트리 종류 → 값), gold, silver (실버 기본 × 섬 레벨 단위 — 레벨 30), items)
DEX = {
    "fish": [
        {"at": 10, "title": "title_angler_novice", "gold": 2},
        {"at": 25, "stats": {"hpPct": 1}, "items": [["rpg:enhance_stone", 10]]},
        {"at": 40, "title": "title_angler_wave", "stats": {"atk": 1}},
        {"at": 55, "stats": {"critDmg": 2}, "gold": 5},
        {"at": 74, "title": "title_angler_king", "aura": "aura_tide", "stats": {"atk": 1}, "gold": 20},
    ],
    "gather": [
        {"at": 12, "title": "title_gatherer", "gold": 2},
        {"at": 24, "stats": {"def": 1}, "items": [["rpg:enhance_stone", 10]]},
        {"at": 36, "stats": {"speed": 2}, "gold": 5},
        {"at": 48, "title": "title_earth_hand", "aura": "aura_meadow", "stats": {"hpPct": 2}, "gold": 20},
    ],
    "drift": [
        {"at": 6, "title": "title_drift_collector", "gold": 3},
        {"at": 12, "title": "title_other_sky", "stats": {"rune": 2}, "gold": 10},
    ],
    "food": [
        {"at": 6, "title": "title_cook", "gold": 3},
        {"at": 12, "title": "title_worldtree_chef", "stats": {"hpPct": 1}, "gold": 10},
    ],
    # 섬 물고기 여섯을 모두 → 골드 2 + 실버 (기본 60 × 그 섬 레벨 단위)
    "island": {"gold": 2, "silver": 60},
    # 전설: 칭호 (하늘 눈 · 서버 알림)
    "legend": {"legend_andvari": "title_andvari_ring", "legend_loki_salmon": "title_loki_catcher"},
}

# 도감 보상 장식 (cosmetics.json 에 더함 — reward 글이 있으면 사지 못함)
REWARD_COSMETICS = {
    "title_angler_novice": {"slot": "title", "name": "초보 낚시꾼", "title": "§b≈ 초보 낚시꾼 ≈", "color": [0.5, 0.85, 1.0], "desc": ["§7첫 물고기의 손맛을 아는 사람"], "reward": "도감 — 물고기 10"},
    "title_angler_wave": {"slot": "title", "name": "물결 사냥꾼", "title": "§3≈ 물결 사냥꾼 ≈", "color": [0.3, 0.75, 0.9], "desc": ["§7물결만 봐도 무엇이 사는지 안다"], "reward": "도감 — 물고기 40"},
    "title_angler_king": {"slot": "title", "name": "대어왕", "title": "§c§l♒ 대어왕 ♒", "color": [1.0, 0.35, 0.3], "desc": ["§7모든 물고기를 낚은 사람"], "reward": "도감 — 물고기 74 (전부)"},
    "title_gatherer": {"slot": "title", "name": "약초꾼", "title": "§a❦ 약초꾼 ❦", "color": [0.5, 0.95, 0.5], "desc": ["§7풀 한 포기도 그냥 지나치지 않는다"], "reward": "도감 — 채집 12"},
    "title_earth_hand": {"slot": "title", "name": "대지의 손", "title": "§6§l❦ 대지의 손 ❦", "color": [0.95, 0.75, 0.3], "desc": ["§7모든 섬의 땅이 내준 것을 모은 사람"], "reward": "도감 — 채집 48 (전부)"},
    "title_drift_collector": {"slot": "title", "name": "표류물 수집가", "title": "§e⚓ 표류물 수집가 ⚓", "color": [1.0, 0.86, 0.4], "desc": ["§7바다가 가져온 것을 모은다"], "reward": "도감 — 표류물 6"},
    "title_other_sky": {"slot": "title", "name": "다른 하늘을 본 자", "title": "§d§l✧ 다른 하늘을 본 자 ✧", "color": [0.85, 0.55, 1.0], "desc": ["§7바다 너머에 무엇이 있는지 짐작하는 사람"], "reward": "도감 — 표류물 12 (전부)"},
    "title_cook": {"slot": "title", "name": "요리사", "title": "§6♨ 요리사 ♨", "color": [1.0, 0.7, 0.35], "desc": ["§7잡은 것을 맛있게 만드는 사람"], "reward": "도감 — 요리 6"},
    "title_worldtree_chef": {"slot": "title", "name": "세계수 주방장", "title": "§a§l♨ 세계수 주방장 ♨", "color": [0.55, 1.0, 0.55], "desc": ["§7모든 요리를 해 본 사람"], "reward": "도감 — 요리 12 (전부)"},
    "title_andvari_ring": {"slot": "title", "name": "안드바리의 반지", "title": "§6§l◎ 안드바리의 반지 ◎", "color": [1.0, 0.8, 0.25], "desc": ["§7폭포 밑 황금 강꼬치를 낚은 사람"], "reward": "전설 물고기 — 안드바리"},
    "title_loki_catcher": {"slot": "title", "name": "로키를 낚은 자", "title": "§2§l♆ 로키를 낚은 자 ♆", "color": [0.35, 0.8, 0.45], "desc": ["§7장난꾸러기 연어를 끝내 붙잡은 사람"], "reward": "전설 물고기 — 로키 연어"},
    "aura_tide": {"slot": "aura", "name": "물결 오라", "color": [0.4, 0.8, 1.0], "desc": ["§7몸 둘레를 물방울이 돎"], "reward": "도감 — 물고기 74 (전부)",
                  "aura": {"kind": "orbit", "rate": 16, "colors": [[0.45, 0.85, 1.0], [0.85, 0.97, 1.0], [0.3, 0.65, 0.95]]}},
    "aura_meadow": {"slot": "aura", "name": "들꽃 오라", "color": [1.0, 0.9, 0.45], "desc": ["§7발밑에서 들꽃잎이 날림"], "reward": "도감 — 채집 48 (전부)",
                    "aura": {"kind": "petals", "rate": 9, "colors": [[1.0, 0.92, 0.5], [0.75, 1.0, 0.55], [1.0, 1.0, 0.92]]}},
}

MASTERY = {"max": 30, "base": 15, "exp": 1.5,
           "fish": {"zonePerLevel": 0.01, "luckPerLevel": 0.6, "gates": {"hero": 5, "transcend": 12, "legend": 20}},
           "gather": {"speedPerLevel": 0.015, "doublePerLevel": 1.0, "glowPerLevel": 0.2}}

# 게이지 (core Leisure.Gauge — 길이 100 의 막대): 붙잡는 칸 기본 너비 · Shift 미는 힘 · 떼면 흘러가는 힘 · 최대 빠르기 · 벽 튕김 · 처음 채움
GAUGE = {"length": 100, "zone": 24, "push": 0.42, "fall": 0.34, "maxSpeed": 2.6, "damp": 0.94, "bounce": 0.3, "start": 0.30,
         "driftGrade": {"common": 0.05, "rare": 0.08, "noble": 0.11, "hero": 0.14, "transcend": 0.17}}

# 낚시 기다림 (틱 — 바닐라 기다림 대신): 입질까지 min ~ max · 물고기 떼 배율 · 비 배율 · 입질 창 (우클릭할 시간)
BITE = {"min": 100, "max": 360, "school": 0.4, "rain": 0.8, "nibble": 40, "driftChance": {"sea": 6, "fresh": 3, "paddy": 2, "fall": 3}}

# 채집: 채집 지점 수 (섬마다) · 다시 자람 (틱 — 사람마다) · 캐는 시간 (등급마다 틱) · 빛나는 변종 확률 % · 빛나면 개수 배
GATHER = {"perIsland": 34, "respawn": 6000, "time": {"common": 30, "rare": 40, "noble": 50, "hero": 60, "transcend": 70}, "glow": 7, "glowYield": 3,
          "kindWeight": {"herb": 4, "flower": 3, "ore": 3, "crystal": 2, "shell": 3, "bug": 2, "mushroom": 2}, "gradeWeight": {"common": 70, "rare": 22, "noble": 8}}

FOOD = {"duration": 24000}


def main():
    regions = [{"id": r[0], "name": r[1], "level": r[2], "color": r[3]} for r in REGIONS]
    ids = set()
    for f in F:
        assert f["id"] not in ids, f["id"]
        ids.add(f["id"])
        assert f["grade"] in GRADES and f["water"] in ("sea", "fresh", "paddy", "fall") and f["time"] in ("any", "day", "night")
        assert f["behavior"] in BEHAVIOR
    for r in REGIONS:
        mine = [f for f in F if f["region"] == r[0]]
        assert len(mine) == 6, (r[0], len(mine))
        gs = sorted(GRADES.index(f["grade"]) for f in mine)
        assert gs == [0, 0, 1, 2, 3, 4], (r[0], gs)
        gm = [g for g in G if g["region"] == r[0]]
        assert len(gm) == 4, (r[0], len(gm))
    for g in G:
        assert g["id"] not in ids, g["id"]
        ids.add(g["id"])
    drifts = [{"id": d[0], "name": d[1], "grade": d[2], "lore": d[3]} for d in DRIFTS]
    for d in drifts:
        assert d["id"] not in ids
        ids.add(d["id"])
    foods = []
    for fd in FOODS:
        assert fd[0] not in ids
        ids.add(fd[0])
        foods.append({"id": fd[0], "name": fd[1], "grade": fd[2], "needs": fd[3], "buff": fd[4], "lore": fd[5]})
    gids = {g["id"] for g in G}
    for fd in foods:
        for n in fd["needs"]:
            if "gather" in n:
                assert n["gather"] in gids, n
    data = {
        "_doc": "tools/leisure_data.py 가 만듦 — 손으로 고치지 말고 스크립트를 고쳐 다시",
        "grades": GRADES, "gradeRules": GRADE_RULES, "behavior": BEHAVIOR, "regions": regions,
        "fish": F, "drifts": drifts, "gather": G, "foods": foods, "rods": RODS, "dex": DEX, "mastery": MASTERY,
        "gauge": GAUGE, "bite": BITE, "gatherRules": GATHER, "food": FOOD,
    }
    with open(OUT, "w", encoding="utf-8") as fp:
        json.dump(data, fp, ensure_ascii=False, indent=1)
        fp.write("\n")
    print("leisure.json:", len(F), "fish ·", len(G), "gather ·", len(drifts), "drifts ·", len(foods), "foods")
    # 도감 보상 장식 → cosmetics.json (글로 — 다른 줄의 모양은 그대로: 없는 것만 "items" 맨 끝에 한 줄씩)
    with open(COS, encoding="utf-8") as fp:
        text = fp.read()
    cos = json.loads(text)
    items = cos["items"]
    add = []
    for k, v in REWARD_COSMETICS.items():
        v = dict(v)
        v.setdefault("price", 0)
        if k in items:
            assert items[k] == v, "cosmetics.json 의 " + k + " 이 스크립트와 다름 — 손으로 맞출 것"
            continue
        add.append("    " + json.dumps(k, ensure_ascii=False) + ": " + json.dumps(v, ensure_ascii=False))
    if add:
        body = text.rstrip()
        assert body.endswith("}")
        outer = body.rfind("}")                 # 파일 끝 }
        inner = body[:outer].rstrip()
        assert inner.endswith("}")              # "items" 의 끝 }
        cut = len(inner) - 1
        text = inner[:cut].rstrip() + ",\n" + ",\n".join(add) + "\n  }\n}\n"
        assert set(json.loads(text)["items"]) >= set(REWARD_COSMETICS)
        with open(COS, "w", encoding="utf-8") as fp:
            fp.write(text)
    print("cosmetics.json: reward cosmetics added", len(add))


if __name__ == "__main__":
    main()
