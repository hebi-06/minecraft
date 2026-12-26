"""2026-12-26 이미르 덧붙임 동작 (사용자 "다른 보스도 광역으로 때리는 기믹 모션 같은것들 넣어줘" — boss.MoreYmir).

이미르는 PC 동작 틀 (tools/pc_anims) 밖 (예전 애드온 동작 — 뼈 일곱: body · head · rightArm · leftArm · club · rightLeg · leftLeg) 이라
assets/mmorpg/bedrock/entities.json 에 바로 넣음 (몇 번 돌려도 같음 — pc_bosses.py 는 이미르를 건드리지 않음).

- shatter (2.6초 · 1.50초에 땅을 침): 두 손으로 몽둥이를 머리 위 높이 들어 몸을 젖힘 → 앞으로 크게 내리찍어 빙원을 깨뜨림 → 낮게 버팀 → 돌아옴
- stamp (0.8초 · 0.45초에 땅을 구름): 오른발을 들어 쿵 (발 구르기 세기 — 잇따라 여러 번)

  python3 tools/ymir_more_anims.py
"""
import json
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PATH = os.path.join(ROOT, "src", "main", "resources", "assets", "mmorpg", "bedrock", "entities.json")


def keys(*pairs):
    return {("%g" % t): [round(float(v), 2) for v in vec] for t, vec in pairs}


SHATTER = {
    "animation_length": 2.6,
    "bones": {
        "body": {
            "rotation": keys((0, [0, 0, 0]), (0.9, [-14, 0, 0]), (1.3, [-16, 0, 0]), (1.5, [24, 0, 0]), (1.6, [22, 0, 0]), (2.0, [20, 0, 0]), (2.6, [0, 0, 0])),
            "position": keys((0, [0, 0, 0]), (0.9, [0, 1, 0]), (1.3, [0, 1.2, 0]), (1.5, [0, -2, 0]), (2.0, [0, -1.8, 0]), (2.6, [0, 0, 0])),
        },
        "head": {"rotation": keys((0, [0, 0, 0]), (0.9, [-18, 0, 0]), (1.3, [-20, 0, 0]), (1.5, [14, 0, 0]), (2.0, [12, 0, 0]), (2.6, [0, 0, 0]))},
        "rightArm": {"rotation": keys((0, [0, 0, 0]), (0.9, [-170, 0, 8]), (1.3, [-176, 0, 8]), (1.5, [-40, 0, 4]), (2.0, [-36, 0, 4]), (2.6, [0, 0, 0]))},
        "leftArm": {"rotation": keys((0, [0, 0, 0]), (0.9, [-160, 0, -10]), (1.3, [-166, 0, -10]), (1.5, [-36, 0, -6]), (2.0, [-32, 0, -6]), (2.6, [0, 0, 0]))},
        "club": {"rotation": keys((0, [0, 0, 0]), (0.9, [-40, 0, 0]), (1.3, [-46, 0, 0]), (1.5, [70, 0, 0]), (2.0, [66, 0, 0]), (2.6, [0, 0, 0]))},
        "rightLeg": {"rotation": keys((0, [0, 0, 0]), (0.9, [8, 0, 4]), (1.5, [-14, 0, 4]), (2.0, [-12, 0, 4]), (2.6, [0, 0, 0]))},
        "leftLeg": {"rotation": keys((0, [0, 0, 0]), (0.9, [-6, 0, -4]), (1.5, [10, 0, -4]), (2.0, [8, 0, -4]), (2.6, [0, 0, 0]))},
    },
}

STAMP = {
    "animation_length": 0.8,
    "bones": {
        "body": {
            "rotation": keys((0, [0, 0, 0]), (0.3, [-6, 0, -5]), (0.45, [8, 0, 2]), (0.55, [6, 0, 1]), (0.8, [0, 0, 0])),
            "position": keys((0, [0, 0, 0]), (0.3, [0, 1, 0]), (0.45, [0, -1.2, 0]), (0.8, [0, 0, 0])),
        },
        "head": {"rotation": keys((0, [0, 0, 0]), (0.3, [-8, 0, 0]), (0.45, [8, 0, 0]), (0.8, [0, 0, 0]))},
        "rightArm": {"rotation": keys((0, [0, 0, 0]), (0.3, [-18, 0, 26]), (0.45, [8, 0, 16]), (0.8, [0, 0, 0]))},
        "leftArm": {"rotation": keys((0, [0, 0, 0]), (0.3, [-18, 0, -26]), (0.45, [8, 0, -16]), (0.8, [0, 0, 0]))},
        "rightLeg": {"rotation": keys((0, [0, 0, 0]), (0.3, [-58, 0, 6]), (0.45, [4, 0, 0]), (0.55, [2, 0, 0]), (0.8, [0, 0, 0]))},
        "leftLeg": {"rotation": keys((0, [0, 0, 0]), (0.3, [6, 0, 0]), (0.45, [-2, 0, 0]), (0.8, [0, 0, 0]))},
    },
}

NEW = {"shatter": SHATTER, "stamp": STAMP}


def main():
    with open(PATH, encoding="utf-8") as f:
        d = json.load(f)
    ent = d["entities"]["rpg:boss_ymir"]
    for name, anim in NEW.items():
        full = "animation.rpg.boss.ymir." + name
        d["animations"][full] = anim
        ent["animations"][name] = full
    with open(PATH, "w", encoding="utf-8") as f:
        json.dump(d, f, ensure_ascii=False, separators=(",", ":"))
        f.write("\n")
    print("ymir anims:", ", ".join(sorted(NEW)))


if __name__ == "__main__":
    main()
