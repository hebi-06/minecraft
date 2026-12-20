#!/usr/bin/env python3
"""2026-12-20 7장 「망자의 여왕」 이야기 3D 몹 (사용자 7장 카드 "7-1 ~ 7-7 다" · 대균열 틈 "모두에게 늘"):
룬 스킬의 3D 몹 (tools/rune_mobs_art.py) 과 같은 길 — tools/monster_kit.py 로 모델 · 텍스처 · 동작을 짜고 그 파일의 build · install 로
행동 (mmorpg/entities.json — allies 무리) · 그리기 (assets/mmorpg/bedrock/entities.json) · 텍스처 (assets/mmorpg/textures/entity/rpg/allies) 에 넣음.
모드 없는 클라이언트의 뼈 모델은 tools/vanilla_models.py 를 다시 돌려 만듦. 움직임은 rune.RuneMob (quest.Ch7Scenes · field.HelRift).

  python3 tools/story_mobs_art.py                       # 모두 쓰고 게임 자원에 넣음
  python3 tools/story_mobs_art.py --preview 폴더         # 확인용 그림 (자세마다)

몹 (키 → 엔티티 rpg:<키>):
- story_dead_hand  망자의 손 (헬이 땅에서 일으키는 손 — 보스 헬의 「망자의 손」 그림과 같은 빛깔: 창백한 잿빛 살 · 뼈 마디 · 영혼 빛 핏줄 · 검은 손톱의 영혼 빛 테 ·
                   찢긴 수의 소매). 땅에서 솟은 팔뚝 위 손 (손바닥이 앞 −Z · 손가락이 위), 크기 1 에서 높이 약 3칸 — 발목을 잡는 손은 0.5배 안팎,
                   대균열 틈을 붙잡는 손은 4배 안팎. 동작: idle (꿈틀) · rise (땅에서 솟음 — 끝 = 활짝) · spread (활짝) · grab (움켜쥠) · hold (쥔 채 버팀 — 떨림) ·
                   brace (팔뚝을 앞으로 기울여 쥔 채 버팀 — 틈 가장자리) · release (놓음) · sink (땅으로 가라앉음)
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import rune_mobs_art as R  # noqa: E402
from monster_kit import Mat, Model, kf  # noqa: E402

LT = R.LT

# ================================================================== 망자의 손

DH_SKIN = (204, 208, 206)
DH_SHADE = (142, 150, 160)
DH_BONE = (232, 226, 208)
DH_NAIL = (34, 32, 42)
DH_SOUL = (104, 214, 240)
DH_CLOTH = (58, 64, 80)
DH_CLOTH_DARK = (34, 38, 50)
# 손가락 넷의 가운데 (x — 손바닥 너비 12)
DH_FINGERS = (-4.5, -1.5, 1.5, 4.5)
# 손가락 길이 차이 (가운데 둘이 김)
DH_LEN = (0, 1, 1, -1)


def story_dead_hand():
    m = Model("story_dead_hand", tex_w=128)
    skin = Mat(DH_SKIN, "skin", noise=9, edge=0.8, seed=2101, accent=DH_SHADE, veins=1, vein=DH_SOUL, vein_glow=0.55)
    skin2 = skin.with_(seed=2102, veins=0)
    bone = Mat(DH_BONE, "bone", noise=5, edge=0.86, seed=2103)
    nail = Mat(DH_NAIL, "chitin", noise=3, edge=0.9, seed=2104, rim=DH_SOUL, rim_glow=0.55)
    cloth = Mat(DH_CLOTH, "knit", noise=6, edge=0.85, seed=2105, accent=DH_CLOTH_DARK)
    rag = cloth.with_(seed=2106, base=DH_CLOTH_DARK)
    root = m.bone("root", [0, 0, 0])
    arm = m.bone("arm", [0, 0, 0], "root")
    # 팔뚝 (땅 밑 8칸부터 — 기울여도 밑동이 보이지 않게) · 찢긴 수의 소매 (땅 둘레) · 팔목 뼈 마디
    arm.box([-4, -8, -3], [8, 26, 6], skin)
    arm.box([-5, -8, -4], [10, 9, 8], cloth)
    arm.box([-5, 1, -4], [3, 2, 1], rag)
    arm.box([1, 1, -4], [4, 3, 1], rag.with_(seed=2107))
    arm.box([-5, 1, 3], [4, 2, 1], rag.with_(seed=2108))
    arm.box([4, 1, -2], [1, 2, 4], rag.with_(seed=2109))
    arm.box([-1, 4, 2], [2, 11, 2], bone.with_(seed=2110))
    arm.box([-5, 15, -4], [10, 3, 8], bone.with_(seed=2111))
    palm = m.bone("palm", [0, 18, 0], "arm")
    # 손바닥 · 손등 마디 (뼈)
    palm.box([-6, 18, -3], [12, 11, 5], skin2)
    palm.box([-6, 28, -3], [12, 2, 6], bone.with_(seed=2112))
    palm.box([-4, 20, 2], [1, 7, 1], bone.with_(seed=2113))
    palm.box([3, 20, 2], [1, 7, 1], bone.with_(seed=2114))
    # 손가락 넷: 뿌리 마디 · 끝 마디 · 검은 손톱 (영혼 빛 테)
    for i, x in enumerate(DH_FINGERS):
        ln = DH_LEN[i]
        f1 = m.bone(f"f{i}a", [x, 30, 0], "palm")
        f1.box([x - 1.5, 30, -2.5], [3, 8 + ln, 4], skin2.with_(seed=2120 + i))
        f1.box([x - 1.5, 37 + ln, -2.8], [3, 1, 4], bone.with_(seed=2125 + i), inflate=0.05)
        f2 = m.bone(f"f{i}b", [x, 38 + ln, 0], f"f{i}a")
        f2.box([x - 1, 38 + ln, -2], [2, 7, 3], skin2.with_(seed=2130 + i))
        f2.box([x - 1, 45 + ln, -2], [2, 3, 2], nail.with_(seed=2135 + i))
    # 엄지 (−X 옆 — 바깥 위로 비스듬히)
    t1 = m.bone("thumbA", [-6, 21, 0], "palm", [0, 0, 55])
    t1.box([-12, 19, -2.5], [6, 4, 4], skin2.with_(seed=2140))
    t2 = m.bone("thumbB", [-12, 21, 0], "thumbA")
    t2.box([-17, 19.5, -2], [5, 3, 3], skin2.with_(seed=2141))
    t2.box([-19, 19.5, -2], [2, 3, 3], nail.with_(seed=2142))
    return m


DH_BONES = ("root", "arm", "palm", "thumbA", "thumbB") + tuple(f"f{i}{p}" for i in range(4) for p in "ab")


def _dh_pose(kind):
    """손의 자세: spread = 활짝 (손가락이 뒤로 젖혀지고 벌어짐) · grip = 쥠 (손가락이 앞 (손바닥 쪽) 으로 감김) · crush = 꽉 쥠"""
    if kind == "spread":
        p = {"palm": [-4, 0, 0], "thumbA": [0, 0, 16], "thumbB": [0, 0, 10]}
        for i in range(4):
            p[f"f{i}a"] = [-14, 0, (1.5 - i) * -9]
            p[f"f{i}b"] = [-8, 0, 0]
        return p
    if kind in ("grip", "crush"):
        k = 1.0 if kind == "grip" else 1.15
        p = {"palm": [8 * k, 0, 0], "thumbA": [0, -30 * k, -22 * k], "thumbB": [0, -34 * k, 0]}
        for i in range(4):
            p[f"f{i}a"] = [62 * k, 0, (i - 1.5) * 2]
            p[f"f{i}b"] = [70 * k, 0, 0]
        return p
    return {}


def _dh_move(times, poses, extra=None, length=None, loop=None):
    bones = {}
    for b in DH_BONES:
        keys = [(t, (_dh_pose(p) if isinstance(p, str) else p).get(b, [0, 0, 0])) for t, p in zip(times, poses)]
        if any(v != [0, 0, 0] for _, v in keys):
            bones[b] = {"rotation": kf(keys)}
    for b, v in (extra or {}).items():
        bones.setdefault(b, {}).update(v)
    out = {"bones": bones}
    if length is not None:
        out["animation_length"] = length
    if loop is not None:
        out["loop"] = loop
    return out


def story_dead_hand_anims():
    wob = f"math.sin({LT} * 70)"
    shake = f"math.sin({LT} * 1300) * 1.6"
    grip = _dh_pose("grip")
    out = {
        # 늘 (작게): 손가락이 꿈틀 · 팔뚝이 조금 흔들림
        "idle": {"loop": True, "bones": {
            "arm": {"rotation": [f"{wob} * 1.5", 0, f"math.sin({LT} * 50) * 1.2"]},
            "f0b": {"rotation": [f"math.sin({LT} * 110) * 5", 0, 0]},
            "f2b": {"rotation": [f"math.sin({LT} * 110 + 90) * 5", 0, 0]},
            "thumbB": {"rotation": [0, f"math.sin({LT} * 80) * 6", 0]},
        }},
        # 솟음 (0.5초 — 끝 = 활짝): 땅 밑 46 픽셀에서 솟아 조금 넘쳤다가 자리
        "rise": dict(_dh_move([0, 0.35, 0.5], [{}, "spread", "spread"], {
            "root": {"position": kf([(0, [0, -46, 0]), (0.32, [0, 3, 0]), (0.5, [0, 0, 0])])}}, 0.5), loop="hold_on_last_frame"),
        # 활짝 (이어 돎)
        "spread": _dh_move([0], ["spread"], loop=True),
        # 움켜쥠 (0.2초 — 끝 자세를 지킴)
        "grab": _dh_move([0, 0.12, 0.2], ["spread", {k: [v[0] * 1.12, v[1], v[2]] for k, v in grip.items()}, "grip"], length=0.2, loop="hold_on_last_frame"),
        # 쥔 채 버팀 (이어 돎 — 손가락이 떨림)
        "hold": {"loop": True, "bones": {
            **{f"f{i}a": {"rotation": [f"{grip[f'f{i}a'][0]} + {shake}", 0, grip[f'f{i}a'][2]]} for i in range(4)},
            **{f"f{i}b": {"rotation": [grip[f"f{i}b"][0], 0, 0]} for i in range(4)},
            "palm": {"rotation": [grip["palm"][0], 0, 0]},
            "thumbA": {"rotation": grip["thumbA"]},
            "thumbB": {"rotation": grip["thumbB"]},
            "arm": {"rotation": [f"math.sin({LT} * 900) * 0.8", 0, 0]},
        }},
        # 기울여 버팀 (이어 돎 — 대균열 틈 가장자리를 쥔 거대한 손): 팔뚝을 앞으로 16° · 쥔 손 · 버티는 떨림
        "brace": {"loop": True, "bones": {
            **{f"f{i}a": {"rotation": [f"{grip[f'f{i}a'][0] * 1.08} + {shake}", 0, grip[f'f{i}a'][2]]} for i in range(4)},
            **{f"f{i}b": {"rotation": [grip[f"f{i}b"][0] * 1.08, 0, 0]} for i in range(4)},
            "palm": {"rotation": [grip["palm"][0], 0, 0]},
            "thumbA": {"rotation": grip["thumbA"]},
            "thumbB": {"rotation": grip["thumbB"]},
            "arm": {"rotation": [f"16 + math.sin({LT} * 900) * 0.7 + math.sin({LT} * 40) * 1.5", 0, 0]},
        }},
        # 2026-12-20 틈 가장자리를 걸어 쥠 (이어 돎 — 대균열 양옆의 거대한 손): 팔뚝을 틈 쪽으로 30° 눕히고 손가락을 갈고리처럼 걸어 가장자리를 붙듦 ·
        # 버티는 떨림 (brace 는 거의 곧게 서서 기둥처럼 보였음 — 사진첩 fr_19)
        "edge": {"loop": True, "bones": {
            **{f"f{i}a": {"rotation": [f"40 + {shake}", 0, (i - 1.5) * -5]} for i in range(4)},
            **{f"f{i}b": {"rotation": [58, 0, 0]} for i in range(4)},
            "palm": {"rotation": [-10, 0, 0]},
            "thumbA": {"rotation": [0, -12, 30]},
            "thumbB": {"rotation": [0, -20, 0]},
            "arm": {"rotation": [f"30 + math.sin({LT} * 900) * 0.6 + math.sin({LT} * 40) * 1.2", 0, 0]},
        }},
        # 놓음 (0.3초): 쥔 손 → 활짝
        "release": _dh_move([0, 0.3], ["grip", "spread"], length=0.3, loop="hold_on_last_frame"),
        # 가라앉음 (0.6초): 손가락을 오므리며 땅 밑으로
        "sink": dict(_dh_move([0, 0.6], ["spread", "grip"], {
            "root": {"position": kf([(0, [0, 0, 0]), (0.12, [0, 2, 0]), (0.6, [0, -50, 0])])}}, 0.6), loop="hold_on_last_frame"),
    }
    return out


R.MOBS["story_dead_hand"] = (story_dead_hand, story_dead_hand_anims, dict(fam="story_dead_hand", health=40, move=0.3, box=[0.8, 2.8], fly=True),
                             "entity_emissive", ["idle"], None)
R.PREVIEW_POSES["story_dead_hand"] = ((["idle"], 0.0), (["idle", "spread"], 0.0), (["idle", "grab"], 0.2), (["idle", "hold"], 0.3),
                                      (["idle", "brace"], 0.3), (["idle", "edge"], 0.3), (["rise"], 0.2), (["sink"], 0.3))
STORY_MOBS = ("story_dead_hand",)


def main():
    args = sys.argv[1:]
    keys = [k for k in args if k in STORY_MOBS] or list(STORY_MOBS)
    rest = [a for a in args if a not in R.MOBS]
    sys.argv = [sys.argv[0]] + rest + keys
    R.main()


if __name__ == "__main__":
    main()
