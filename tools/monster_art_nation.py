#!/usr/bin/env python3
"""나라 섬 몬스터 여섯 (2026-12-04 — 사용자 "몬스터가 섬마다 다 다르게 하고 싶은데 같은 경우가 좀 있는듯 몬스터 추가하자"): 모델 · 텍스처 · 애니메이션.

번개 나라 섬 (일본 요괴 — 20 ~ 30렙): 갓파 · 가마이타치 · 라이주
바위 나라 섬 (무게 · 바위 — 55 ~ 60렙): 부유 가오리 · 바실리스크 · 분동 골렘

tools/monster_art_nation.py              tools/monster_art/<키>/ 에 <키>.geo.json · <키>.png · <키>.animation.json
tools/monster_art_nation.py --only kappa

좌표는 베드락 그대로 (픽셀 · 몬스터는 -z 를 봄 · -x 가 오른쪽). 동작: idle · walk (늘), attack (Monsters 가 틈), 특성 동작
charge_prep · charge (갓파 씨름 박치기 — 멧돼지 돌진 길), gust_prep · gust · screech (가마이타치), strike_prep · strike · strike_land (라이주),
bubble (부유 가오리), gaze_prep · gaze (바실리스크), well_prep · well (분동 골렘).
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from monster_art import ART, DM, LOOK_X, LOOK_Y, LT, MS, walk_amt  # noqa: E402
from monster_kit import Mat, Model, anim_file, kf, write_json  # noqa: E402


def zigzag(face, w, h, col, glow=1.0, x0=None, step=2, amp=1, seed=0):
    """면 (w × h) 에 위에서 아래로 꺾인 번개 줄 (decal 목록)"""
    out = []
    x = (w // 2 if x0 is None else x0)
    d = 1 if seed % 2 == 0 else -1
    for y in range(h):
        out.append((face, max(0, min(w - 1, x)), y, col, glow))
        if y % step == step - 1:
            x += d * amp
            d = -d
    return out


# ================================================================= 갓파 (번개 나라 · Lv21 — 논물 도둑)

def kappa():
    m = Model("kappa")
    skin = Mat("#5f9e6e", "scales", noise=6, accent="#3f7550", seed=901)
    belly = Mat("#a6d29a", "skin", noise=5, accent="#86b47c", seed=902)
    shell = Mat("#4b5a2f", "plates", noise=6, accent="#2c361a", band=3, seed=903)
    shell_rim = Mat("#7d8c4c", "flat", noise=5, seed=904)
    beak = Mat("#e2b240", "flat", noise=5, accent="#b88a28", edge=0.9, seed=905)
    hair = Mat("#273828", "bristle", noise=6, accent="#141f14", seed=906)
    dish = Mat("#e6eef0", "flat", noise=3, edge=0.92, seed=907)
    water = Mat("#55d6f0", "ice", noise=4, glow=0.75, seed=908, rim="#eef6f8", rim_glow=0.0)
    web = Mat("#7fbf86", "skin", noise=5, accent="#5e9a66", seed=909)
    claw = Mat("#e8e2c8", "flat", noise=3, seed=910)
    eye = (246, 226, 92)
    pupil = (20, 24, 20)

    body = m.bone("body", [0, 9, 0])
    body.box([-4, 5, -2.5], [8, 8, 5], skin, faces={"north": belly})
    body.box([-3, 4, -2], [6, 1, 4], skin.with_(seed=911))
    sh = m.bone("shell", [0, 9, 2.5], "body")
    sh.box([-5, 4.5, 2.5], [10, 9, 2], shell_rim)
    sh.box([-4, 5.5, 4.5], [8, 7, 2], shell)
    sh.box([-2.5, 7, 6.5], [5, 4, 1], shell.with_(seed=912))
    head = m.bone("head", [0, 13, -0.5], "body")
    head.box([-3.5, 13, -4], [7, 6, 6], skin.with_(seed=913), decals=[
        ("north", 1, 1, eye, 0.85), ("north", 2, 1, eye, 0.85), ("north", 4, 1, eye, 0.85), ("north", 5, 1, eye, 0.85),
        ("north", 1, 2, eye, 0.85), ("north", 2, 2, pupil), ("north", 4, 2, pupil), ("north", 5, 2, eye, 0.85),
        ("north", 0, 0, "#2f5a3a"), ("north", 6, 0, "#2f5a3a")])
    head.box([-4, 17.5, -4.5], [8, 2, 7], hair)
    head.box([-4.5, 16, -2], [1, 3, 4], hair.with_(seed=914))
    head.box([3.5, 16, -2], [1, 3, 4], hair.with_(seed=915))
    head.box([-2.5, 19.5, -3], [5, 1, 5], dish, faces={"up": water})
    head.box([-2, 15, -6], [4, 2, 2], beak, decals=[("up", 1, 1, "#8a5a18"), ("up", 2, 1, "#8a5a18")])
    jaw = m.bone("jaw", [0, 15, -4], "head")
    jaw.box([-1.5, 14, -5.5], [3, 1, 2], beak.with_(base="#c8962c", seed=916))
    for sx in (-1, 1):
        nm = "rightArm" if sx < 0 else "leftArm"
        a = m.bone(nm, [4.5 * sx, 12, 0], "body")
        ax = -6 if sx < 0 else 4
        a.box([ax, 7, -1], [2, 6, 2], skin.with_(seed=917 + sx))
        a.box([ax - 0.5, 5, -1.5], [3, 2, 3], web, decals=[("down", 0, 0, "#e8e2c8"), ("down", 2, 0, "#e8e2c8"), ("north", 0, 1, "#e8e2c8"), ("north", 2, 1, "#e8e2c8")])
        lg = m.bone("rightLeg" if sx < 0 else "leftLeg", [2 * sx, 5, 0])
        lx = -3.5 if sx < 0 else 0.5
        lg.box([lx, 1, -1], [3, 4, 3], skin.with_(seed=920 + sx))
        lg.box([lx - 0.5, 0, -2.5], [4, 1, 4], web.with_(seed=922 + sx))
        lg.box([lx - 0.5, 0, -3], [1, 1, 1], claw)
        lg.box([lx + 2.5, 0, -3], [1, 1, 1], claw)

    w = walk_amt()
    anims = {
        "idle": {"loop": True, "bones": {
            "body": {"position": [0, f"math.sin({LT} * 120) * 0.3", 0]},
            "head": {"rotation": [f"{LOOK_X} * 0.6 + math.sin({LT} * 80) * 3", f"{LOOK_Y} * 0.6", f"math.sin({LT} * 50) * 4"]},
            "rightArm": {"rotation": [f"math.sin({LT} * 90) * 6", 0, f"10 + math.sin({LT} * 70) * 4"]},
            "leftArm": {"rotation": [f"math.sin({LT} * 90 + 120) * 6", 0, f"-10 - math.sin({LT} * 70) * 4"]},
            "jaw": {"rotation": [f"math.max(0, math.sin({LT} * 60)) * 10", 0, 0]},
        }},
        # 뒤뚱 걸음: 몸이 좌우로 흔들림
        "walk": {"loop": True, "bones": {
            "rightLeg": {"rotation": [f"math.cos({DM} * 60) * 40 * {MS}", 0, 0]},
            "leftLeg": {"rotation": [f"-math.cos({DM} * 60) * 40 * {MS}", 0, 0]},
            "body": {"rotation": [f"6 * {w}", 0, f"math.sin({DM} * 60) * 8 * {w}"], "position": [0, f"math.abs(math.cos({DM} * 60)) * 0.6 * {w}", 0]},
            "rightArm": {"rotation": [f"-math.cos({DM} * 60) * 30 * {MS}", 0, f"18 * {w}"]},
            "leftArm": {"rotation": [f"math.cos({DM} * 60) * 30 * {MS}", 0, f"-18 * {w}"]},
        }},
        # 물갈퀴 손바닥 치기: 오른손을 뒤로 (0.2) → 앞으로 내리침 (0.4 = windup 8틱)
        "attack": {"animation_length": 0.62, "bones": {
            "rightArm": {"rotation": kf([(0, [0, 0, 0]), (0.2, [-130, 0, -20]), (0.4, [-20, 0, 10]), (0.62, [0, 0, 0])])},
            "body": {"rotation": kf([(0, [0, 0, 0]), (0.2, [-8, 12, 0]), (0.4, [12, -14, 0]), (0.62, [0, 0, 0])])},
            "head": {"rotation": kf([(0, [0, 0, 0]), (0.2, [-10, 0, 0]), (0.4, [10, 0, 0]), (0.62, [0, 0, 0])])},
            "jaw": {"rotation": kf([(0, [0, 0, 0]), (0.2, [25, 0, 0]), (0.42, [0, 0, 0])])},
        }},
        # 씨름 준비 (돌진 준비 14틱 = 0.7초): 오른발을 높이 들었다가 (0.25) 쿵 (0.42) → 낮게 웅크려 두 팔을 앞으로 (끝 자세 유지)
        "charge_prep": {"animation_length": 0.7, "bones": {
            "rightLeg": {"rotation": kf([(0, [0, 0, 0]), (0.25, [-20, 0, 60]), (0.42, [0, 0, 0])])},
            "body": {"rotation": kf([(0, [0, 0, 0]), (0.25, [0, 0, -18]), (0.42, [0, 0, 4]), (0.6, [24, 0, 0]), (0.7, [26, 0, 0])]),
                     "position": kf([(0, [0, 0, 0]), (0.42, [0, -0.6, 0]), (0.6, [0, -1.6, 0]), (0.7, [0, -1.6, 0])])},
            "rightArm": {"rotation": kf([(0, [0, 0, 0]), (0.25, [0, 0, 70]), (0.42, [0, 0, 30]), (0.6, [-70, 0, 10]), (0.7, [-75, 0, 10])])},
            "leftArm": {"rotation": kf([(0, [0, 0, 0]), (0.25, [0, 0, -40]), (0.42, [0, 0, -30]), (0.6, [-70, 0, -10]), (0.7, [-75, 0, -10])])},
            "head": {"rotation": kf([(0, [0, 0, 0]), (0.6, [-24, 0, 0]), (0.7, [-26, 0, 0])])},
        }},
        # 씨름 박치기 (달리는 동안 — 되풀이): 몸을 앞으로 눕히고 어깨로 들이받음
        "charge": {"loop": True, "bones": {
            "body": {"rotation": [36, 0, f"math.sin({LT} * 900) * 4"], "position": [0, -1.4, 0]},
            "head": {"rotation": [-30, 0, 0]},
            "rightArm": {"rotation": [-80, 0, 12]},
            "leftArm": {"rotation": [-80, 0, -12]},
            "rightLeg": {"rotation": [f"math.sin({LT} * 1100) * 55", 0, 0]},
            "leftLeg": {"rotation": [f"-math.sin({LT} * 1100) * 55", 0, 0]},
        }},
    }
    return m, anims


# ================================================================= 가마이타치 (번개 나라 · Lv24 — 대숲의 낫 족제비)

def kamaitachi():
    m = Model("kamaitachi")
    fur = Mat("#d8dccc", "fur", noise=8, accent="#a8b2a0", seed=931, veins=1, vein="#8ff0c4", vein_glow=0.7)
    pale = Mat("#f0f0e6", "fur", noise=7, seed=932)
    dark = Mat("#6a7568", "fur", noise=6, seed=933)
    blade = Mat("#c9d3d8", "metal", noise=4, edge=0.95, seed=934, rim="#a8ffd8", rim_glow=0.9)
    edge = Mat("#e8fff4", "flat", noise=3, glow=0.95, edge=1.0, seed=935)
    wind = Mat("#9ff4cc", "flat", noise=5, glow=0.8, edge=1.0, seed=936)
    nose = Mat("#2a2a2a", "flat", noise=2, seed=937)
    eye = (255, 72, 60)

    body = m.bone("body", [0, 6, 0])
    body.box([-2.5, 4, -5], [5, 4, 11], fur, faces={"down": pale})
    body.box([-3, 3.5, -7], [6, 5, 4], fur.with_(seed=938), faces={"down": pale, "north": pale})
    body.box([-1, 8, -3], [2, 1, 7], wind)
    head = m.bone("head", [0, 7, -7], "body")
    head.box([-2, 6, -11], [4, 4, 4], fur.with_(seed=939), decals=[("north", 0, 1, eye, 1.0), ("north", 3, 1, eye, 1.0), ("north", 1, 3, "#f0f0e6"),
                                                                ("north", 2, 3, "#f0f0e6")])
    head.box([-1, 6, -13], [2, 2, 2], pale, decals=[("north", 0, 0, (40, 40, 40)), ("north", 1, 0, (40, 40, 40))])
    head.box([-0.5, 7.5, -13.5], [1, 1, 1], nose)
    for sx in (-1, 1):
        ex = -2.5 if sx < 0 else 0.5
        head.box([ex, 10, -9], [2, 2, 1], dark.with_(seed=940 + sx), decals=[("north", 0, 0, "#f0f0e6")])
    for name, px, pz in (("frontRightLeg", -1.8, -5), ("frontLeftLeg", 1.8, -5), ("backRightLeg", -1.8, 4), ("backLeftLeg", 1.8, 4)):
        lg = m.bone(name, [px, 5, pz])
        lg.box([px - 1, 0, pz - 1], [2, 5, 2], dark.with_(seed=941 + int(pz)) if "front" in name else fur.with_(seed=942 + int(pz)))
    # 낫 (앞발 팔꿈치에 붙은 큰 낫 — 앞으로 뻗어 끝이 아래로 휨, 안쪽 날이 빛남)
    for sx in (-1, 1):
        nm = "rightBlade" if sx < 0 else "leftBlade"
        bx = -4 if sx < 0 else 3
        b = m.bone(nm, [bx + 0.5, 6, -5], "body", [-18, 0, 0])
        b.box([bx, 5, -12], [1, 2, 8], blade)
        b.box([bx, 4, -12], [1, 1, 6], edge)
        t = m.bone(nm + "Tip", [bx + 0.5, 6, -12], nm, [62, 0, 0])
        t.box([bx, 5, -17], [1, 2, 5], blade.with_(seed=945 + sx))
        t.box([bx, 4, -16], [1, 1, 4], edge.with_(seed=947 + sx))
        t.box([bx, 5.5, -18], [1, 1, 1], edge.with_(seed=949 + sx))
    t1 = m.bone("tail1", [0, 7, 6], "body", [30, 0, 0])
    t1.box([-1.5, 5.5, 6], [3, 3, 5], fur.with_(seed=950))
    t2 = m.bone("tail2", [0, 7, 11], "tail1", [22, 0, 0])
    t2.box([-2, 5, 11], [4, 4, 5], fur.with_(seed=951))
    t3 = m.bone("tail3", [0, 7, 16], "tail2", [18, 0, 0])
    t3.box([-1.5, 5.5, 16], [3, 3, 3], pale)
    t3.box([-0.5, 8.5, 16], [1, 2, 3], wind.with_(seed=952))
    t3.box([-2.5, 6, 18], [1, 1, 2], wind.with_(seed=953))
    t3.box([1.5, 6, 18], [1, 1, 2], wind.with_(seed=954))

    gal = f"math.cos({DM} * 70) * 42 * {MS}"
    w = walk_amt()
    anims = {
        "idle": {"loop": True, "bones": {
            "body": {"position": [0, f"math.sin({LT} * 160) * 0.25", 0]},
            "head": {"rotation": [f"{LOOK_X} * 0.6 + math.sin({LT} * 400) * 3 * math.max(0, math.sin({LT} * 40))", f"{LOOK_Y} * 0.6", 0]},
            "tail1": {"rotation": [f"math.sin({LT} * 70) * 6", f"math.sin({LT} * 110) * 16", 0]},
            "tail2": {"rotation": [0, f"math.sin({LT} * 110 - 40) * 14", 0]},
            "tail3": {"rotation": [0, f"math.sin({LT} * 110 - 80) * 12", 0]},
            "rightBlade": {"rotation": [f"math.sin({LT} * 90) * 4", 0, 0]},
            "leftBlade": {"rotation": [f"math.sin({LT} * 90 + 90) * 4", 0, 0]},
        }},
        # 깡충 뛰는 걸음 (족제비): 몸이 앞뒤로 출렁임
        "walk": {"loop": True, "bones": {
            "frontRightLeg": {"rotation": [gal, 0, 0]},
            "frontLeftLeg": {"rotation": [gal, 0, 0]},
            "backRightLeg": {"rotation": [f"-{gal}", 0, 0]},
            "backLeftLeg": {"rotation": [f"-{gal}", 0, 0]},
            "body": {"rotation": [f"math.sin({DM} * 70) * 10 * {w}", 0, 0], "position": [0, f"math.abs(math.sin({DM} * 70)) * 1.2 * {w}", 0]},
            "tail1": {"rotation": [f"math.sin({DM} * 70 - 60) * 14 * {w}", 0, 0]},
        }},
        # 두 낫 엇갈려 베기: 들었다가 (0.15) 앞으로 X 자로 (0.3 = windup 6틱)
        "attack": {"animation_length": 0.5, "bones": {
            "body": {"rotation": kf([(0, [0, 0, 0]), (0.15, [-16, 0, 0]), (0.3, [10, 0, 0]), (0.5, [0, 0, 0])])},
            "rightBlade": {"rotation": kf([(0, [0, 0, 0]), (0.15, [-50, -20, 0]), (0.3, [60, 35, 0]), (0.5, [0, 0, 0])])},
            "leftBlade": {"rotation": kf([(0, [0, 0, 0]), (0.15, [-50, 20, 0]), (0.3, [60, -35, 0]), (0.5, [0, 0, 0])])},
            "head": {"rotation": kf([(0, [0, 0, 0]), (0.15, [-14, 0, 0]), (0.3, [8, 0, 0]), (0.5, [0, 0, 0])])},
        }},
        # 칼바람 준비 (12틱 = 0.6초): 납작 엎드려 낫을 등 뒤로 · 꼬리를 곧게 (끝 자세 유지)
        "gust_prep": {"animation_length": 0.6, "bones": {
            "body": {"position": kf([(0, [0, 0, 0]), (0.4, [0, -1.8, 1]), (0.6, [0, -2, 1.2])]), "rotation": kf([(0, [0, 0, 0]), (0.6, [6, 0, 0])])},
            "rightBlade": {"rotation": kf([(0, [0, 0, 0]), (0.4, [-60, 25, 0]), (0.6, [-65, 28, 0])])},
            "leftBlade": {"rotation": kf([(0, [0, 0, 0]), (0.4, [-60, -25, 0]), (0.6, [-65, -28, 0])])},
            "tail1": {"rotation": kf([(0, [0, 0, 0]), (0.6, [20, 0, 0])])},
            "tail2": {"rotation": kf([(0, [0, 0, 0]), (0.6, [22, 0, 0])])},
            "frontRightLeg": {"rotation": kf([(0, [0, 0, 0]), (0.6, [-30, 0, 0])])},
            "frontLeftLeg": {"rotation": kf([(0, [0, 0, 0]), (0.6, [-30, 0, 0])])},
            "backRightLeg": {"rotation": kf([(0, [0, 0, 0]), (0.6, [40, 0, 0])])},
            "backLeftLeg": {"rotation": kf([(0, [0, 0, 0]), (0.6, [40, 0, 0])])},
        }},
        # 칼바람 (돌진 — 되풀이): 몸을 길게 펴고 낫을 양옆으로 활짝
        "gust": {"loop": True, "bones": {
            "body": {"rotation": [4, 0, f"math.sin({LT} * 1200) * 6"], "scale": [0.9, 0.9, 1.25], "position": [0, 0.5, 0]},
            "rightBlade": {"rotation": [20, 60, 0]},
            "leftBlade": {"rotation": [20, -60, 0]},
            "frontRightLeg": {"rotation": [-70, 0, 0]},
            "frontLeftLeg": {"rotation": [-70, 0, 0]},
            "backRightLeg": {"rotation": [70, 0, 0]},
            "backLeftLeg": {"rotation": [70, 0, 0]},
            "tail1": {"rotation": [30, 0, 0]},
            "tail2": {"rotation": [20, 0, 0]},
            "tail3": {"rotation": [20, 0, 0]},
        }},
        # 무리 부르기 (pack): 뒷발로 서서 고개를 들고 꼬리를 세움
        "screech": {"animation_length": 0.9, "bones": {
            "body": {"rotation": kf([(0, [0, 0, 0]), (0.2, [-40, 0, 0]), (0.7, [-40, 0, 0]), (0.9, [0, 0, 0])])},
            "head": {"rotation": kf([(0, [0, 0, 0]), (0.2, [-20, 0, 0]), (0.7, [-20, 0, 0]), (0.9, [0, 0, 0])])},
            "rightBlade": {"rotation": kf([(0, [0, 0, 0]), (0.2, [-40, 20, 0]), (0.7, [-40, 20, 0]), (0.9, [0, 0, 0])])},
            "leftBlade": {"rotation": kf([(0, [0, 0, 0]), (0.2, [-40, -20, 0]), (0.7, [-40, -20, 0]), (0.9, [0, 0, 0])])},
            "tail1": {"rotation": kf([(0, [0, 0, 0]), (0.2, [-30, 0, 0]), (0.7, [-30, 0, 0]), (0.9, [0, 0, 0])])},
        }},
    }
    return m, anims


# ================================================================= 라이주 (번개 나라 · Lv27 — 벼락을 타고 내려오는 짐승)

def raiju():
    m = Model("raiju")
    fur = Mat("#2c3062", "fur", noise=8, accent="#1b1e42", seed=961)
    belly = Mat("#3e4482", "fur", noise=7, seed=962)
    mane = Mat("#f2eed6", "bristle", noise=8, accent="#c8b878", seed=963, spots=4, spot="#ffe36a", spot_glow=0.9)
    gold = Mat("#ffd23c", "flat", noise=5, glow=0.95, edge=1.0, seed=964)
    core = Mat("#fffbe0", "flat", noise=3, glow=1.0, edge=1.0, seed=965)
    claw = Mat("#f4d06a", "flat", noise=3, glow=0.35, seed=966)
    dark = Mat("#14162e", "flat", noise=3, seed=967)
    GOLD = (255, 214, 72)
    eye = (190, 245, 255)

    body = m.bone("body", [0, 11, 0])
    stripes = zigzag("west", 14, 7, GOLD, 0.95, x0=3, step=2, seed=1) + zigzag("west", 14, 7, GOLD, 0.95, x0=10, step=2, seed=2) \
        + zigzag("east", 14, 7, GOLD, 0.95, x0=3, step=2, seed=3) + zigzag("east", 14, 7, GOLD, 0.95, x0=10, step=2, seed=4)
    body.box([-4, 8, -7], [8, 7, 14], fur, faces={"down": belly}, decals=stripes)
    body.box([-5, 8, -9], [10, 9, 6], mane)
    body.box([-1, 15, -2], [2, 1, 8], gold)
    head = m.bone("head", [0, 14, -8], "body")
    head.box([-3.5, 11, -13], [7, 6, 5], fur.with_(seed=968), decals=[("north", 1, 2, eye, 1.0), ("north", 5, 2, eye, 1.0), ("north", 1, 1, GOLD, 0.9),
                                                                    ("north", 5, 1, GOLD, 0.9), ("north", 3, 0, GOLD, 0.9), ("north", 3, 1, GOLD, 0.9)])
    head.box([-2, 11.5, -17], [4, 3, 4], fur.with_(base="#3a3f7a", seed=969), decals=[("up", 1, 0, "#0c0d1c"), ("up", 2, 0, "#0c0d1c")])
    head.box([-4.5, 15, -11], [9, 2, 2], mane.with_(seed=970))
    jaw = m.bone("jaw", [0, 12, -13], "head")
    jaw.box([-1.5, 10.5, -17], [3, 1, 4], dark, decals=[("up", 0, 0, "#f4f4f0"), ("up", 2, 0, "#f4f4f0"), ("up", 0, 3, "#f4f4f0"), ("up", 2, 3, "#f4f4f0")])
    for sx in (-1, 1):
        ear = m.bone("rightEar" if sx < 0 else "leftEar", [2.5 * sx, 17, -10], "head", [0, 0, 18 * sx])
        ex = -3.5 if sx < 0 else 1.5
        ear.box([ex, 17, -11], [2, 4, 1], fur.with_(base="#22264e", seed=971 + sx))
        ear.box([ex + 0.5, 21, -11], [1, 1, 1], gold.with_(seed=973 + sx))
        # 볼의 번개 수염
        head.box([3.5 * sx - (1 if sx < 0 else 0), 12.5, -15], [1, 1, 3], gold.with_(seed=975 + sx))
    for name, px, pz, top in (("frontRightLeg", -2.5, -5, 9), ("frontLeftLeg", 2.5, -5, 9), ("backRightLeg", -2.5, 5, 9), ("backLeftLeg", 2.5, 5, 9)):
        lg = m.bone(name, [px, top, pz])
        lg.box([px - 1.5, 2, pz - 1.5], [3, top - 2, 3], fur.with_(seed=977 + int(pz)), decals=zigzag("north", 3, top - 2, GOLD, 0.9, x0=1, step=2, seed=int(pz)))
        lg.box([px - 1.5, 0, pz - 2], [3, 2, 4], dark.with_(seed=979 + int(pz)))
        lg.box([px - 1.5, 0, pz - 2.5], [1, 1, 1], claw)
        lg.box([px + 0.5, 0, pz - 2.5], [1, 1, 1], claw)
    # 번개 꼬리 (꺾인 마디 셋 — 금빛 · 흰 심)
    t1 = m.bone("tail1", [0, 14, 7], "body", [-50, 0, 0])
    t1.box([-1, 13, 7], [2, 2, 5], gold.with_(seed=981))
    t2 = m.bone("tail2", [0, 14, 12], "tail1", [70, 0, 0])
    t2.box([-1, 13, 12], [2, 2, 5], gold.with_(seed=982))
    t2.box([-0.5, 13.5, 12], [1, 1, 5], core, )
    t3 = m.bone("tail3", [0, 14, 17], "tail2", [-75, 0, 0])
    t3.box([-1.5, 12.5, 17], [3, 3, 6], gold.with_(seed=983))
    t3.box([-0.5, 13.5, 23], [1, 1, 2], core.with_(seed=984))

    gal = f"math.cos({DM} * 50) * 38 * {MS}"
    w = walk_amt()
    anims = {
        "idle": {"loop": True, "bones": {
            "body": {"position": [0, f"math.sin({LT} * 100) * 0.25", 0]},
            "head": {"rotation": [f"{LOOK_X} * 0.6 + math.sin({LT} * 70) * 2", f"{LOOK_Y} * 0.6", 0]},
            "tail1": {"rotation": [0, f"math.sin({LT} * 160) * 10", 0]},
            "tail3": {"rotation": [0, 0, f"math.sin({LT} * 900) * 6 * math.max(0, math.sin({LT} * 50))"]},
            "jaw": {"rotation": [f"math.max(0, math.sin({LT} * 45)) * 6", 0, 0]},
        }},
        "walk": {"loop": True, "bones": {
            "frontRightLeg": {"rotation": [gal, 0, 0]},
            "backLeftLeg": {"rotation": [gal, 0, 0]},
            "frontLeftLeg": {"rotation": [f"-{gal}", 0, 0]},
            "backRightLeg": {"rotation": [f"-{gal}", 0, 0]},
            "body": {"position": [0, f"math.abs(math.sin({DM} * 50)) * 0.8 * {w}", 0]},
            "tail1": {"rotation": [f"10 * {w}", f"math.sin({DM} * 50) * 14 * {MS}", 0]},
        }},
        # 덮쳐 물기: 고개를 젖히고 입을 벌렸다가 (0.2) 콱 (0.45 = windup 9틱)
        "attack": {"animation_length": 0.65, "bones": {
            "head": {"rotation": kf([(0, [0, 0, 0]), (0.2, [-24, 0, 0]), (0.45, [18, 0, 0]), (0.65, [0, 0, 0])])},
            "jaw": {"rotation": kf([(0, [0, 0, 0]), (0.2, [40, 0, 0]), (0.43, [38, 0, 0]), (0.46, [0, 0, 0])])},
            "body": {"rotation": kf([(0, [0, 0, 0]), (0.2, [-8, 0, 0]), (0.45, [8, 0, 0]), (0.65, [0, 0, 0])]),
                     "position": kf([(0, [0, 0, 0]), (0.45, [0, 0, -2]), (0.65, [0, 0, 0])])},
            "frontRightLeg": {"rotation": kf([(0, [0, 0, 0]), (0.2, [-40, 0, 0]), (0.45, [25, 0, 0]), (0.65, [0, 0, 0])])},
            "frontLeftLeg": {"rotation": kf([(0, [0, 0, 0]), (0.2, [-40, 0, 0]), (0.45, [25, 0, 0]), (0.65, [0, 0, 0])])},
        }},
        # 벼락 타기 준비 (16틱 = 0.8초): 웅크리고 갈기 · 털을 곤두세움 · 꼬리를 하늘로 (끝 자세 유지)
        "strike_prep": {"animation_length": 0.8, "bones": {
            "body": {"position": kf([(0, [0, 0, 0]), (0.5, [0, -2.5, 0]), (0.8, [0, -3, 0])]), "rotation": kf([(0, [0, 0, 0]), (0.8, [-8, 0, 0])])},
            "head": {"rotation": kf([(0, [0, 0, 0]), (0.5, [-30, 0, 0]), (0.8, [-34, 0, 0])])},
            "jaw": {"rotation": kf([(0, [0, 0, 0]), (0.5, [30, 0, 0]), (0.8, [32, 0, 0])])},
            "tail1": {"rotation": kf([(0, [0, 0, 0]), (0.5, [-30, 0, 0]), (0.8, [-34, 0, 0])])},
            "frontRightLeg": {"rotation": kf([(0, [0, 0, 0]), (0.8, [-20, 0, 0])])},
            "frontLeftLeg": {"rotation": kf([(0, [0, 0, 0]), (0.8, [-20, 0, 0])])},
            "backRightLeg": {"rotation": kf([(0, [0, 0, 0]), (0.8, [30, 0, 0])])},
            "backLeftLeg": {"rotation": kf([(0, [0, 0, 0]), (0.8, [30, 0, 0])])},
        }},
        # 벼락이 되어 솟음 (몸을 세로로 쭉 — 서버가 감춤)
        "strike": {"loop": True, "bones": {
            "body": {"rotation": [-70, 0, 0], "scale": [0.8, 0.8, 1.3]},
            "frontRightLeg": {"rotation": [-80, 0, 0]},
            "frontLeftLeg": {"rotation": [-80, 0, 0]},
            "backRightLeg": {"rotation": [60, 0, 0]},
            "backLeftLeg": {"rotation": [60, 0, 0]},
        }},
        # 내리꽂힌 뒤 (0.5초): 낮게 웅크렸다 일어섬
        "strike_land": {"animation_length": 0.5, "bones": {
            "body": {"position": kf([(0, [0, -3, 0]), (0.15, [0, -3.5, 0]), (0.5, [0, 0, 0])])},
            "head": {"rotation": kf([(0, [20, 0, 0]), (0.5, [0, 0, 0])])},
            "frontRightLeg": {"rotation": kf([(0, [-35, 0, 25]), (0.5, [0, 0, 0])])},
            "frontLeftLeg": {"rotation": kf([(0, [-35, 0, -25]), (0.5, [0, 0, 0])])},
        }},
    }
    return m, anims


# ================================================================= 부유 가오리 (바위 나라 · Lv55 — 무게 없는 곳을 헤엄침)

def float_ray():
    m = Model("float_ray", 128)
    top = Mat("#d8cfae", "skin", noise=6, accent="#b9ad86", seed=1001, seam="#3fb8c8", seam_band=4, seam_dir="grid", seam_glow=0.55, seam_gap=0.35,
              spots=1, spot="#f0c850", spot_glow=0.6)
    under = Mat("#eceae2", "skin", noise=4, accent="#d6d2c2", seed=1002)
    belly = Mat("#8ff4ff", "flat", noise=4, glow=0.85, edge=1.0, seed=1003, rim="#ffffff", rim_glow=1.0)
    edge = Mat("#b8ae8c", "flat", noise=5, seed=1004, rim="#e8c860", rim_glow=0.4)
    stone = Mat("#a8a090", "flat", noise=7, accent="#8a8272", seed=1005)
    brass = Mat("#e8b84a", "metal", noise=4, seed=1006)
    pebble = Mat("#cfc6a8", "flat", noise=8, seed=1007)
    eye = (40, 230, 240)

    body = m.bone("body", [0, 14, 0])
    body.box([-5, 12, -8], [10, 3, 15], top, faces={"down": under})
    body.box([-3, 11, -6], [6, 1, 10], belly)
    body.box([-4, 15, -6], [8, 1, 10], top.with_(seed=1008))
    for sx in (-1, 1):
        hx = -5 if sx < 0 else 3
        body.box([hx, 12.5, -11], [2, 2, 3], edge.with_(seed=1009 + sx), decals=[("up", 0, 2, eye, 1.0), ("up", 1, 2, eye, 1.0)])
        nm = "rightWing" if sx < 0 else "leftWing"
        wg = m.bone(nm, [5 * sx, 13.5, 0], "body")
        wx = -12 if sx < 0 else 5
        wg.box([wx, 13, -7], [7, 1, 13], top.with_(seed=1011 + sx), faces={"down": under.with_(seed=1013 + sx)})
        tip = m.bone(nm + "Tip", [12 * sx, 13.5, 0], nm)
        tx = -19 if sx < 0 else 12
        tip.box([tx, 13, -5], [7, 1, 9], top.with_(seed=1015 + sx), faces={"down": under.with_(seed=1017 + sx)})
        tx2 = -23 if sx < 0 else 19
        tip.box([tx2, 13, -3], [4, 1, 5], edge.with_(seed=1019 + sx))
    t1 = m.bone("tail1", [0, 13.5, 7], "body")
    t1.box([-1, 13, 7], [2, 1, 9], top.with_(seed=1021))
    t2 = m.bone("tail2", [0, 13.5, 16], "tail1")
    t2.box([-0.5, 13, 16], [1, 1, 9], edge.with_(seed=1022))
    w = m.bone("weight", [0, 13.5, 25], "tail2")
    w.box([-1.5, 12, 25], [3, 3, 3], stone, decals=[("north", 1, 1, "#e8b84a"), ("south", 1, 1, "#e8b84a")])
    w.box([-2, 12.5, 25.5], [4, 2, 2], brass)
    # 둘레를 도는 작은 돌 (무게 없는 곳)
    orb = m.bone("orbit", [0, 13, 0], "body")
    for (x, y, z, s) in ((-13, 17, 6, 2), (11, 9, -8, 2), (2, 19, 12, 1), (-8, 8, -12, 1)):
        orb.box([x, y, z], [s, s, s], pebble.with_(seed=1030 + x))

    flap = f"math.sin({LT} * 120)"
    anims = {
        "idle": {"loop": True, "bones": {
            "body": {"position": [0, f"math.sin({LT} * 60) * 1.2", 0], "rotation": [f"math.sin({LT} * 60 - 60) * 3", 0, 0]},
            "rightWing": {"rotation": [0, 0, f"{flap} * 14"]},
            "leftWing": {"rotation": [0, 0, f"-{flap} * 14"]},
            "rightWingTip": {"rotation": [0, 0, f"math.sin({LT} * 120 - 50) * 18"]},
            "leftWingTip": {"rotation": [0, 0, f"-math.sin({LT} * 120 - 50) * 18"]},
            "tail1": {"rotation": [f"math.sin({LT} * 80) * 6", f"math.sin({LT} * 50) * 10", 0]},
            "tail2": {"rotation": [f"math.sin({LT} * 80 - 50) * 8", f"math.sin({LT} * 50 - 40) * 12", 0]},
            "orbit": {"rotation": [0, f"{LT} * 40", 0]},
        }},
        "walk": {"loop": True, "bones": {
            "body": {"rotation": [f"6 * {walk_amt()}", 0, 0]},
            "rightWing": {"rotation": [0, 0, f"math.sin({DM} * 40) * 14 * {MS}"]},
            "leftWing": {"rotation": [0, 0, f"-math.sin({DM} * 40) * 14 * {MS}"]},
        }},
        # 꼬리 추 내리치기: 꼬리를 등 위로 휘어 올렸다가 (0.25) 앞으로 (0.45 = windup 9틱)
        "attack": {"animation_length": 0.7, "bones": {
            "tail1": {"rotation": kf([(0, [0, 0, 0]), (0.25, [-70, 0, 0]), (0.45, [-120, 0, 0]), (0.7, [0, 0, 0])])},
            "tail2": {"rotation": kf([(0, [0, 0, 0]), (0.25, [-50, 0, 0]), (0.45, [-60, 0, 0]), (0.7, [0, 0, 0])])},
            "body": {"rotation": kf([(0, [0, 0, 0]), (0.25, [-12, 0, 0]), (0.45, [16, 0, 0]), (0.7, [0, 0, 0])])},
            "rightWing": {"rotation": kf([(0, [0, 0, 0]), (0.25, [0, 0, 25]), (0.45, [0, 0, -15]), (0.7, [0, 0, 0])])},
            "leftWing": {"rotation": kf([(0, [0, 0, 0]), (0.25, [0, 0, -25]), (0.45, [0, 0, 15]), (0.7, [0, 0, 0])])},
        }},
        # 무게 없는 거품 (모으기 18틱 = 0.9초 — 그때 쏨): 날개를 아래로 감싸 배의 빛이 커짐 → 펼치며 내뿜음
        "bubble": {"animation_length": 1.2, "bones": {
            "rightWing": {"rotation": kf([(0, [0, 0, 0]), (0.7, [0, 0, -40]), (0.9, [0, 0, 30]), (1.2, [0, 0, 0])])},
            "leftWing": {"rotation": kf([(0, [0, 0, 0]), (0.7, [0, 0, 40]), (0.9, [0, 0, -30]), (1.2, [0, 0, 0])])},
            "rightWingTip": {"rotation": kf([(0, [0, 0, 0]), (0.7, [0, 0, -30]), (0.9, [0, 0, 20]), (1.2, [0, 0, 0])])},
            "leftWingTip": {"rotation": kf([(0, [0, 0, 0]), (0.7, [0, 0, 30]), (0.9, [0, 0, -20]), (1.2, [0, 0, 0])])},
            "body": {"position": kf([(0, [0, 0, 0]), (0.7, [0, 3, 0]), (0.9, [0, 1, 0]), (1.2, [0, 0, 0])]),
                     "rotation": kf([(0, [0, 0, 0]), (0.7, [-14, 0, 0]), (0.9, [6, 0, 0]), (1.2, [0, 0, 0])])},
        }},
    }
    return m, anims


# ================================================================= 바실리스크 (바위 나라 · Lv56 — 보는 것을 굳히는 도마뱀 왕)

def basilisk():
    m = Model("basilisk")
    sc = Mat("#c8a45c", "scales", noise=6, accent="#8e6a34", seed=1101)
    band = Mat("#6e4e2a", "scales", noise=5, seed=1102)
    belly = Mat("#e8d6a6", "chitin", noise=4, band=2, seed=1103)
    crest = Mat("#b8b0a0", "plates", noise=5, accent="#8a8272", band=2, seed=1104)
    gold = Mat("#f0c850", "metal", noise=4, seed=1105)
    spike = Mat("#8f8a80", "flat", noise=5, seed=1106)
    mouth = Mat("#7a2a20", "flat", noise=4, seed=1107)
    tongue = Mat("#d0404a", "flat", noise=3, seed=1108)
    EYE = (255, 196, 60)

    body = m.bone("body", [0, 7, 0])
    body.box([-4, 4, -8], [8, 5, 16], sc, faces={"down": belly}, decals=[("up", x, y, "#6e4e2a") for y in range(0, 16, 4) for x in range(8)])
    for z in (-6, -2, 2, 6):
        body.box([-0.5, 9, z], [1, 2 if z % 4 else 3, 2], spike.with_(seed=1110 + z))
    head = m.bone("head", [0, 8, -8], "body")
    # 2026-12-04 사진첩: 밤에 눈이 거의 안 보였음 → 눈 둘 (2 × 2, 세로 동공) · 옆눈도 2칸으로 빛나게 (석화 시선의 신호)
    head.box([-3.5, 5.5, -14], [7, 4, 6], sc.with_(seed=1115), decals=[
        ("north", 0, 1, EYE, 1.0), ("north", 1, 1, EYE, 1.0), ("north", 0, 2, EYE, 1.0), ("north", 5, 1, EYE, 1.0), ("north", 6, 1, EYE, 1.0),
        ("north", 6, 2, EYE, 1.0), ("north", 1, 2, (40, 20, 0)), ("north", 5, 2, (40, 20, 0)),
        ("east", 0, 1, EYE, 1.0), ("east", 1, 1, EYE, 1.0), ("west", 4, 1, EYE, 1.0), ("west", 5, 1, EYE, 1.0)])
    head.box([-2.5, 6, -17], [5, 2, 3], sc.with_(seed=1116), decals=[("up", 1, 0, "#3a2a14"), ("up", 3, 0, "#3a2a14")])
    # 2026-12-04 사진첩: 앞면 눈이 주둥이에 가려 밤에 안 보였음 → 머리 앞 윗모서리 양옆으로 튀어나온 빛나는 눈알 (어느 쪽에서도 보임 — 석화 시선의 신호)
    eye = Mat("#ffc43c", "flat", noise=3, edge=1.0, glow=1.0, seed=1124)
    for sx in (-1, 1):
        head.box([-4 if sx < 0 else 3, 8, -14.5], [1, 1, 2], eye)
    cr = m.bone("crest", [0, 9.5, -11], "head")
    cr.box([-0.5, 9.5, -14], [1, 4, 6], crest, decals=[("up", 0, 0, "#f0c850", 0.8), ("up", 0, 2, "#f0c850", 0.8), ("up", 0, 4, "#f0c850", 0.8)])
    for sx in (-1, 1):
        cr.box([2.5 * sx - (1 if sx < 0 else 0) + (0 if sx < 0 else 0), 9.5, -13], [1, 3, 4], crest.with_(seed=1117 + sx))
        cr.box([3.5 * sx - (1 if sx < 0 else 0), 9, -11], [1, 2, 2], gold.with_(seed=1119 + sx))
    cr.box([-1.5, 9.5, -15], [3, 1, 1], gold)
    jaw = m.bone("jaw", [0, 6, -13], "head")
    jaw.box([-2.5, 5, -17], [5, 1, 4], sc.with_(base="#b8944c", seed=1121), faces={"up": mouth})
    tg = m.bone("tongue", [0, 6, -17], "jaw")
    tg.box([-0.5, 5.5, -21], [1, 1, 4], tongue)
    tg.box([-1.5, 5.5, -22], [1, 1, 1], tongue.with_(seed=1122))
    tg.box([0.5, 5.5, -22], [1, 1, 1], tongue.with_(seed=1123))
    for name, px, pz in (("frontRightLeg", -4, -5), ("frontLeftLeg", 4, -5), ("backRightLeg", -4, 5), ("backLeftLeg", 4, 5)):
        sx = -1 if px < 0 else 1
        lg = m.bone(name, [px, 6, pz])
        ux = px - 3 if sx < 0 else px
        lg.box([ux, 5, pz - 1], [3, 2, 2], sc.with_(seed=1125 + int(pz) + sx))
        lx = px - 3.5 if sx < 0 else px + 1.5
        lg.box([lx, 0, pz - 1.5], [2, 5, 3], band.with_(seed=1127 + int(pz) + sx))
        lg.box([lx - 0.5, 0, pz - 2.5], [3, 1, 1], gold.with_(base="#d8c8a0", seed=1129))
    t1 = m.bone("tail1", [0, 7, 8], "body")
    t1.box([-3, 4.5, 8], [6, 4, 7], sc.with_(seed=1131), faces={"down": belly})
    t1.box([-0.5, 8.5, 9], [1, 2, 2], spike.with_(seed=1132))
    t2 = m.bone("tail2", [0, 7, 15], "tail1")
    t2.box([-2, 5, 15], [4, 3, 7], band.with_(seed=1133), faces={"down": belly})
    t3 = m.bone("tail3", [0, 7, 22], "tail2")
    t3.box([-1, 5.5, 22], [2, 2, 7], sc.with_(seed=1134))
    t3.box([-1.5, 5, 29], [3, 3, 2], spike.with_(seed=1135))

    w = walk_amt()
    anims = {
        "idle": {"loop": True, "bones": {
            "body": {"position": [0, f"math.sin({LT} * 80) * 0.25", 0]},
            "head": {"rotation": [f"{LOOK_X} * 0.5", f"{LOOK_Y} * 0.6 + math.sin({LT} * 40) * 6", 0]},
            "tongue": {"scale": [1, 1, f"math.max(0.05, math.sin({LT} * 300) * (math.sin({LT} * 37) > 0.6 ? 1 : 0))"]},
            "tail1": {"rotation": [0, f"math.sin({LT} * 40) * 8", 0]},
            "tail2": {"rotation": [0, f"math.sin({LT} * 40 - 40) * 10", 0]},
            "tail3": {"rotation": [0, f"math.sin({LT} * 40 - 80) * 12", 0]},
        }},
        # 도마뱀 걸음: 몸이 좌우로 꿈틀 · 대각선 다리
        "walk": {"loop": True, "bones": {
            "body": {"rotation": [0, f"math.sin({DM} * 45) * 10 * {w}", 0]},
            "frontRightLeg": {"rotation": [f"math.cos({DM} * 45) * 35 * {MS}", 0, 0]},
            "backLeftLeg": {"rotation": [f"math.cos({DM} * 45) * 35 * {MS}", 0, 0]},
            "frontLeftLeg": {"rotation": [f"-math.cos({DM} * 45) * 35 * {MS}", 0, 0]},
            "backRightLeg": {"rotation": [f"-math.cos({DM} * 45) * 35 * {MS}", 0, 0]},
            "tail1": {"rotation": [0, f"-math.sin({DM} * 45) * 14 * {w}", 0]},
            "tail2": {"rotation": [0, f"-math.sin({DM} * 45 - 40) * 14 * {w}", 0]},
        }},
        # 물기: 고개를 뒤로 (0.3) → 앞으로 덥석 (0.55 = windup 11틱)
        "attack": {"animation_length": 0.8, "bones": {
            "head": {"rotation": kf([(0, [0, 0, 0]), (0.3, [-28, 0, 0]), (0.55, [16, 0, 0]), (0.8, [0, 0, 0])])},
            "jaw": {"rotation": kf([(0, [0, 0, 0]), (0.3, [45, 0, 0]), (0.53, [40, 0, 0]), (0.56, [0, 0, 0])])},
            "body": {"rotation": kf([(0, [0, 0, 0]), (0.3, [-10, 0, 0]), (0.55, [6, 0, 0]), (0.8, [0, 0, 0])]),
                     "position": kf([(0, [0, 0, 0]), (0.3, [0, 0, 1.5]), (0.55, [0, 0, -2.5]), (0.8, [0, 0, 0])])},
        }},
        # 석화 시선 준비 (22틱 = 1.1초): 앞몸을 일으키고 볏을 세움 (끝 자세 유지)
        "gaze_prep": {"animation_length": 1.1, "bones": {
            "body": {"rotation": kf([(0, [0, 0, 0]), (0.6, [-28, 0, 0]), (1.1, [-30, 0, 0])]), "position": kf([(0, [0, 0, 0]), (0.6, [0, 2, 2]), (1.1, [0, 2, 2])])},
            "head": {"rotation": kf([(0, [0, 0, 0]), (0.6, [20, 0, 0]), (1.1, [24, 0, 0])])},
            "crest": {"scale": kf([(0, [1, 1, 1]), (0.6, [1.25, 1.45, 1.1]), (1.1, [1.3, 1.5, 1.1])])},
            "jaw": {"rotation": kf([(0, [0, 0, 0]), (0.6, [18, 0, 0]), (1.1, [20, 0, 0])])},
            "frontRightLeg": {"rotation": kf([(0, [0, 0, 0]), (0.6, [30, 0, -20]), (1.1, [30, 0, -20])])},
            "frontLeftLeg": {"rotation": kf([(0, [0, 0, 0]), (0.6, [30, 0, 20]), (1.1, [30, 0, 20])])},
            "tail1": {"rotation": kf([(0, [0, 0, 0]), (0.6, [20, 0, 0]), (1.1, [22, 0, 0])])},
        }},
        # 노려봄 (0.6초): 고개를 앞으로 쭉 내밀고 볏을 활짝
        "gaze": {"animation_length": 0.8, "bones": {
            "body": {"rotation": kf([(0, [-30, 0, 0]), (0.15, [-22, 0, 0]), (0.8, [0, 0, 0])]), "position": kf([(0, [0, 2, 2]), (0.8, [0, 0, 0])])},
            "head": {"rotation": kf([(0, [24, 0, 0]), (0.12, [6, 0, 0]), (0.6, [6, 0, 0]), (0.8, [0, 0, 0])])},
            "crest": {"scale": kf([(0, [1.3, 1.5, 1.1]), (0.12, [1.4, 1.7, 1.15]), (0.6, [1.3, 1.5, 1.1]), (0.8, [1, 1, 1])])},
            "jaw": {"rotation": kf([(0, [20, 0, 0]), (0.12, [30, 0, 0]), (0.8, [0, 0, 0])])},
        }},
    }
    return m, anims


# ================================================================= 분동 골렘 (바위 나라 · Lv58 — 걸어 나온 큰 저울의 추)

def weight_golem():
    m = Model("weight_golem")
    sand = Mat("#d6c391", "plates", noise=6, accent="#a8925c", band=4, seed=1201)
    calcite = Mat("#e6e4dc", "flat", noise=5, accent="#c8c4b8", seed=1202)
    gold = Mat("#e8b84a", "metal", noise=4, seed=1203)
    lapis = Mat("#2e4fa8", "flat", noise=4, seed=1204, rim="#6ea8ff", rim_glow=0.5)
    iron = Mat("#4a4a52", "metal", noise=4, seed=1205)
    rune = Mat("#ffd45a", "flat", noise=3, glow=1.0, edge=1.0, seed=1206)
    dark = Mat("#3a3428", "flat", noise=4, seed=1207)
    GLOW = (255, 214, 90)

    # 다리 (쌓인 추)
    for sx in (-1, 1):
        lg = m.bone("rightLeg" if sx < 0 else "leftLeg", [4 * sx, 8, 0])
        lx = -7 if sx < 0 else 1
        lg.box([lx, 0, -3], [6, 3, 6], gold.with_(seed=1210 + sx))
        lg.box([lx + 0.5, 3, -2.5], [5, 2, 5], sand.with_(seed=1212 + sx))
        lg.box([lx + 1, 5, -2], [4, 3, 4], calcite.with_(seed=1214 + sx))
    body = m.bone("body", [0, 12, 0])
    body.box([-7, 8, -5], [14, 3, 10], gold, decals=[("north", x, 1, "#a07a28") for x in range(1, 14, 3)])
    body.box([-6, 11, -4.5], [12, 7, 9], sand, decals=[("north", 5, 2, GLOW, 1.0), ("north", 6, 2, GLOW, 1.0), ("north", 5, 3, GLOW, 1.0),
                                                       ("north", 6, 3, GLOW, 1.0), ("north", 4, 4, GLOW, 1.0), ("north", 7, 4, GLOW, 1.0)])
    body.box([-4, 12, -5], [8, 5, 1], lapis)
    body.box([-5, 18, -4], [10, 2, 8], calcite)
    body.box([-3.5, 20, -3], [7, 1, 6], gold.with_(seed=1220))
    head = m.bone("head", [0, 21, 0], "body")
    head.box([-3, 21, -3], [6, 4, 6], sand.with_(seed=1221), decals=[("north", 1, 1, GLOW, 1.0), ("north", 2, 1, GLOW, 1.0), ("north", 3, 1, GLOW, 1.0),
                                                                   ("north", 4, 1, GLOW, 1.0)])
    head.box([-2, 25, -2], [4, 1, 4], gold.with_(seed=1222))
    head.box([-1, 26, -0.5], [2, 2, 1], gold.with_(seed=1223))
    head.box([-0.5, 26.5, -1], [1, 1, 2], dark)
    for sx in (-1, 1):
        nm = "rightArm" if sx < 0 else "leftArm"
        a = m.bone(nm, [7.5 * sx, 18, 0], "body")
        sx0 = -10 if sx < 0 else 7
        a.box([sx0, 16, -2.5], [3, 4, 5], gold.with_(seed=1225 + sx))
        cx = -9 if sx < 0 else 8
        for i, y in enumerate((14, 12, 10)):
            a.box([cx - 0.5, y, -0.5], [1, 2, 1], iron.with_(seed=1227 + i + sx))
            a.box([cx - 1, y - 0.5, -1], [2, 1, 2], iron.with_(seed=1230 + i + sx))
        fist = m.bone(nm.replace("Arm", "Fist"), [cx, 9, 0], nm)
        fx = cx - 3
        fist.box([fx, 3, -3], [6, 6, 6], sand.with_(seed=1233 + sx), decals=[("north", 2, 2, GLOW, 0.9), ("north", 3, 2, GLOW, 0.9),
                                                                          ("north", 2, 3, GLOW, 0.9), ("north", 3, 3, GLOW, 0.9)])
        fist.box([fx - 0.5, 5, -3.5], [7, 2, 7], gold.with_(seed=1235 + sx))
        fist.box([fx + 1, 9, -1], [4, 1, 2], iron.with_(seed=1237 + sx))
        fist.box([fx + 0.5, 2, -2.5], [5, 1, 5], lapis.with_(seed=1239 + sx))
    core = m.bone("core", [0, 14, -5], "body")
    core.box([-1.5, 13, -5.5], [3, 3, 1], rune)

    w = walk_amt()
    anims = {
        "idle": {"loop": True, "bones": {
            "body": {"rotation": [0, 0, f"math.sin({LT} * 40) * 1.5"], "position": [0, f"math.sin({LT} * 80) * 0.2", 0]},
            "head": {"rotation": [f"{LOOK_X} * 0.4", f"{LOOK_Y} * 0.5", 0]},
            "rightArm": {"rotation": [f"math.sin({LT} * 60) * 5", 0, 0]},
            "leftArm": {"rotation": [f"math.sin({LT} * 60 + 120) * 5", 0, 0]},
            "core": {"scale": [f"1 + math.sin({LT} * 160) * 0.12", f"1 + math.sin({LT} * 160) * 0.12", 1]},
        }},
        # 쿵쿵 걸음: 다리를 짧게 · 몸이 좌우로 · 추가 흔들림
        "walk": {"loop": True, "bones": {
            "rightLeg": {"rotation": [f"math.cos({DM} * 40) * 26 * {MS}", 0, 0]},
            "leftLeg": {"rotation": [f"-math.cos({DM} * 40) * 26 * {MS}", 0, 0]},
            "body": {"rotation": [0, 0, f"math.sin({DM} * 40) * 5 * {w}"], "position": [0, f"-math.abs(math.cos({DM} * 40)) * 0.8 * {w}", 0]},
            "rightArm": {"rotation": [f"-math.cos({DM} * 40) * 18 * {MS}", 0, 0]},
            "leftArm": {"rotation": [f"math.cos({DM} * 40) * 18 * {MS}", 0, 0]},
        }},
        # 두 추 내려찍기: 높이 들었다가 (0.55) 쾅 (0.8 = windup 16틱)
        "attack": {"animation_length": 1.1, "bones": {
            "rightArm": {"rotation": kf([(0, [0, 0, 0]), (0.55, [-150, 0, 10]), (0.8, [-40, 0, 0]), (1.1, [0, 0, 0])])},
            "leftArm": {"rotation": kf([(0, [0, 0, 0]), (0.55, [-150, 0, -10]), (0.8, [-40, 0, 0]), (1.1, [0, 0, 0])])},
            "body": {"rotation": kf([(0, [0, 0, 0]), (0.55, [-14, 0, 0]), (0.8, [16, 0, 0]), (1.1, [0, 0, 0])])},
            "head": {"rotation": kf([(0, [0, 0, 0]), (0.55, [-10, 0, 0]), (0.8, [10, 0, 0]), (1.1, [0, 0, 0])])},
        }},
        # 무게 더하기 준비 (26틱 = 1.3초): 두 팔을 활짝 들고 몸을 젖힘 · 심장 룬이 커짐 (끝 자세 유지)
        "well_prep": {"animation_length": 1.3, "bones": {
            "rightArm": {"rotation": kf([(0, [0, 0, 0]), (0.6, [-110, 0, 40]), (1.3, [-120, 0, 45])])},
            "leftArm": {"rotation": kf([(0, [0, 0, 0]), (0.6, [-110, 0, -40]), (1.3, [-120, 0, -45])])},
            "body": {"rotation": kf([(0, [0, 0, 0]), (0.6, [-12, 0, 0]), (1.3, [-14, 0, 0])])},
            "head": {"rotation": kf([(0, [0, 0, 0]), (0.6, [-20, 0, 0]), (1.3, [-22, 0, 0])])},
            "core": {"scale": kf([(0, [1, 1, 1]), (1.3, [1.8, 1.8, 1.5])])},
        }},
        # 내려찍기 (0.6초): 두 추를 가운데로 쾅
        "well": {"animation_length": 0.7, "bones": {
            "rightArm": {"rotation": kf([(0, [-120, 0, 45]), (0.15, [-35, 0, -10]), (0.7, [0, 0, 0])])},
            "leftArm": {"rotation": kf([(0, [-120, 0, -45]), (0.15, [-35, 0, 10]), (0.7, [0, 0, 0])])},
            "body": {"rotation": kf([(0, [-14, 0, 0]), (0.15, [18, 0, 0]), (0.7, [0, 0, 0])]), "position": kf([(0, [0, 0, 0]), (0.15, [0, -1.5, 0]), (0.7, [0, 0, 0])])},
            "core": {"scale": kf([(0, [1.8, 1.8, 1.5]), (0.15, [1, 1, 1])])},
        }},
    }
    return m, anims


MAKERS = {"kappa": kappa, "kamaitachi": kamaitachi, "raiju": raiju, "float_ray": float_ray, "basilisk": basilisk, "weight_golem": weight_golem}


def build(keys=None):
    for key, fn in MAKERS.items():
        if keys and key not in keys:
            continue
        m, anims = fn()
        m.pack()
        tex = m.paint()
        d = os.path.join(ART, key)
        os.makedirs(d, exist_ok=True)
        write_json(os.path.join(d, f"{key}.geo.json"), m.geo_json())
        tex.save(os.path.join(d, f"{key}.png"))
        write_json(os.path.join(d, f"{key}.animation.json"), anim_file(key, anims))
        print(f"{key}: bones {len(m.bones)} · boxes {sum(len(b.boxes) for b in m.bones)} · texture {tex.size} · animations {sorted(anims)}")


def main():
    args = sys.argv[1:]
    keys = None
    if "--only" in args:
        keys = args[args.index("--only") + 1].split(",")
    build(keys)


if __name__ == "__main__":
    main()
