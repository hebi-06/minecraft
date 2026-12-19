#!/usr/bin/env python3
"""연출 배우 자세 (st_ — 2026-12-19 5장 「다시, 성벽 위에서」 · 「ㄳ」): 오래 머무는 자세 (30초 — 처음부터 그 자세).

assets/mmorpg/motion/poses.json 의 st_* 동작으로 쓰고, rules_more.json MOTION.storyMotions (이름) 를 고침.
배우 (RigActor.play) 만 씀 — 플레이어 동작 표에는 없음. 1인칭 열쇠 (fp) 는 빈 것 둘 (시험이 모든 동작에 바람).

  python3 tools/story_motions.py          # 씀
  python3 tools/story_motions.py --check  # 쓸 것이 없는지

자세 값 (poses.json 머리말과 같음): body = [앞으로 숙임, 오른쪽 비틂, 옆 기욺] 도 · head = [아래로 +, 옆] 도 · ra · la = {dir 어깨→팔꿈치 [오른 · 위 · 앞], bend 팔꿈치 도}
· rl · ll = 다리 [뒤로 +, y, z] 도 · rk · lk = 무릎 굽힘 도 · root = [위 칸, 앞 칸].
"""
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
POSES = os.path.join(ROOT, "src/main/resources/assets/mmorpg/motion/poses.json")
RULES = os.path.join(ROOT, "core/src/main/resources/mmorpg/rules_more.json")
PREFIX = "st_"
TICKS = 600


def unit(v):
    n = sum(x * x for x in v) ** 0.5
    return [round(x / n, 4) for x in v]


POSE = {
    # 한쪽 무릎 꿇기 (가르둔 — 「ㄳ」 끝): 오른 무릎이 땅 · 왼 허벅지 앞으로 · 고개 숙임 · 오른 주먹을 땅에 · 왼팔은 왼 무릎 위
    "st_kneel": {
        "body": [14, 0, 0], "head": [26, 0],
        "ra": {"dir": unit([0.18, -0.9, 0.4]), "bend": 10},
        "la": {"dir": unit([-0.22, -0.5, 0.84]), "bend": 64},
        "rl": [0, 0, 4], "rk": 90,
        "ll": [-86, 0, -6], "lk": 90,
        "root": [-0.36, 0.0],
    },
    # 걸터앉아 턱 괴기 (티아 — 「ㄳ」): 허벅지 앞으로 · 정강이 늘어뜨림 (가장자리 너머) · 오른 팔꿈치를 무릎에 · 손등에 턱 · 왼팔은 허벅지 위
    "st_sit_chin": {
        "body": [22, 0, 0], "head": [12, -6],
        "ra": {"dir": unit([0.12, -0.42, 0.9]), "bend": 150},
        "la": {"dir": unit([-0.2, -0.74, 0.64]), "bend": 34},
        "rl": [-90, 0, 6], "rk": 78,
        "ll": [-90, 0, -6], "lk": 96,
        "root": [-0.62, -0.04],
    },
    # 두 팔 번쩍 (전사들의 함성 — 「ㄳ」 첫 컷 · 「다시, 성벽 위에서」 "전진만 한다!")
    "st_cheer": {
        "body": [-6, 0, 0], "head": [-18, 0],
        "ra": {"dir": unit([0.3, 0.94, 0.12]), "bend": 8},
        "la": {"dir": unit([-0.3, 0.94, 0.12]), "bend": 8},
        "rl": [-4, 0, 6], "rk": 6,
        "ll": [6, 0, -6], "lk": 4,
        "root": [0.0, 0.0],
    },
}


def motion(key):
    k = dict(POSE[key])
    return {
        "ticks": TICKS,
        "parts": ["body", "ra", "la", "legs", "head", "root"],
        "softLegs": False,
        "fade": [0.02, 0.02],
        "keys": [dict(k, t=0.0), dict(k, t=1.0)],
        "fp": [{"t": 0.0}, {"t": 1.0}],
    }


def main():
    check = "--check" in sys.argv
    with open(POSES, encoding="utf-8") as f:
        src = f.read()
    poses = json.loads(src)
    ms = poses["motions"]
    out = {k: v for k, v in ms.items() if not k.startswith(PREFIX)}
    for key in POSE:
        out[key] = motion(key)
    poses["motions"] = out
    # 같은 꼴로 (job_motions · rune_motions 와 같은 motion_arcs.fmt)
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import motion_arcs
    text = motion_arcs.fmt(poses)
    with open(RULES, encoding="utf-8") as f:
        rsrc = f.read()
    rules = json.loads(rsrc)
    names = list(POSE)
    changed = text != src or rules.get("MOTION", {}).get("storyMotions") != names
    if check:
        print("story motions: " + ("다시 써야 함" if changed else "그대로"))
        sys.exit(1 if changed else 0)
    if text != src:
        with open(POSES, "w", encoding="utf-8") as f:
            f.write(text)
    if rules.get("MOTION", {}).get("storyMotions") != names:
        # rules_more.json 은 손으로 고친 꼴을 지킴: MOTION 의 "jobMotions" 줄 앞에 storyMotions 한 줄
        line = '    "storyMotions": ' + json.dumps(names, ensure_ascii=False) + ",\n"
        if '"storyMotions"' in rsrc:
            import re
            rsrc = re.sub(r'    "storyMotions": \[[^\]]*\],\n', line, rsrc)
        else:
            i = rsrc.index('"MOTION": {')
            j = rsrc.index("\n", i) + 1
            rsrc = rsrc[:j] + line + rsrc[j:]
        json.loads(rsrc)
        with open(RULES, "w", encoding="utf-8") as f:
            f.write(rsrc)
    print("story motions: " + ", ".join(names))


if __name__ == "__main__":
    main()
