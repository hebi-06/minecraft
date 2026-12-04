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


# 맞음 (2026-12-04 다듬기 — 늘 트는 동작 hurt): q.hurt_time 은 맞은 순간 10 → 틱마다 1 씩 줄어 0 (0.5초). 제곱이라 맞은 순간 크게 움찔하고 천천히 돌아옴
FLINCH = "math.pow(q.hurt_time / 10, 2)"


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
    """2026-12-04 다듬기: 상자 24 → 50 · 텍스처 2배 · 팔꿈치 · 갈퀴발 · 배딱지 · 단발머리 · 접시 물 (죽을 때 쏟아짐)"""
    m = Model("kappa", px=2)
    skin = Mat("#5f9e6e", "scales", noise=5, accent="#3f7550", seed=901)
    dark_skin = Mat("#4a8458", "scales", noise=5, accent="#30603e", seed=920)
    plast = Mat("#cdd68e", "chitin", noise=4, band=2, seed=902)
    shell = Mat("#56663a", "scute", noise=4, accent="#222a14", band=4, seed=903)
    shell_rim = Mat("#8c9a56", "chitin", noise=4, band=2, seed=904)
    beak = Mat("#e6b443", "flat", noise=4, accent="#b88a28", edge=0.82, seed=905)
    hair = Mat("#2c4636", "bristle", noise=5, accent="#16261c", seed=906)
    dish = Mat("#eef2f0", "flat", noise=2, edge=0.86, seed=907)
    water = Mat("#55d6f0", "ice", noise=3, glow=0.8, seed=908, rim="#e8ffff", rim_glow=0.35)
    web = Mat("#86c48c", "skin", noise=4, accent="#5e9a66", seed=909)
    claw = Mat("#ece6cc", "bone", noise=3, edge=0.9, seed=910)
    EYE = (250, 226, 88)
    PUP = (18, 22, 18)
    HI = (255, 255, 255)
    BROW = (40, 70, 48)

    # 다리 (뿌리 뼈): 허벅지 · 발목 · 넓은 갈퀴발 · 발톱 셋
    for sx in (-1, 1):
        lg = m.bone("rightLeg" if sx < 0 else "leftLeg", [2 * sx, 5, 0])
        lx = -3.5 if sx < 0 else 0.5
        lg.box([lx, 2, -1.5], [3, 3, 3], skin.with_(seed=921 + sx))
        lg.box([lx + 0.5, 1, -1], [2, 1, 2], dark_skin.with_(seed=923 + sx))
        lg.box([lx - 0.5, 0, -3], [4, 1, 4], web.with_(seed=925 + sx), decals=[("up", 1, 0, "#5e9a66", 0, 0.5), ("up", 2.5, 0, "#5e9a66", 0, 0.5)])
        for cx in (lx - 0.5, lx + 1, lx + 2.5):
            lg.box([cx, 0, -4], [1, 1, 1], claw)
    body = m.bone("body", [0, 9, 0])
    body.box([-3.5, 5, -2], [7, 3, 4], skin.with_(seed=911))
    body.box([-4, 8, -2.5], [8, 5, 5], skin)
    body.box([-3, 8.5, -3], [6, 4, 1], plast)
    body.box([-2.5, 5.5, -3], [5, 3, 1], plast.with_(seed=918))
    body.box([-4.5, 10.5, -2], [9, 2, 4], skin.with_(seed=912))
    body.box([-2, 13, -1.5], [4, 1, 3], dark_skin)
    sh = m.bone("shell", [0, 9, 2.5], "body")
    sh.box([-5, 4.5, 2.5], [10, 9, 1], shell_rim)
    sh.box([-4.5, 5, 3.5], [9, 8, 2], shell)
    sh.box([-3.5, 6, 5.5], [7, 6, 1], shell.with_(seed=913))
    sh.box([-2, 7.5, 6.5], [4, 3, 1], shell.with_(seed=914))
    sh.box([-0.5, 8.5, 7.5], [1, 1, 1], shell_rim.with_(seed=915))
    sh.box([-0.5, 6.5, 6.5], [1, 1, 1], shell_rim.with_(seed=916))
    head = m.bone("head", [0, 14, -0.5], "body")
    eyes = []
    # 눈: 앞면 (7 × 5) 의 양쪽 위 — 노란 눈 (3 × 3 픽셀) · 세로 동공 · 흰 빛점 · 눈썹 (부리에 가리지 않게 바깥쪽)
    for ex in (0.5, 5):
        eyes += [("north", ex, 1.5, EYE, 0.85, 1.5), ("north", ex + 0.5, 2, PUP, 0, 0.5), ("north", ex + 0.5, 2.5, PUP, 0, 0.5),
                 ("north", ex, 1.5, HI, 0.6, 0.5), ("north", ex, 1, BROW, 0, 0.5), ("north", ex + 0.5, 1, BROW, 0, 0.5), ("north", ex + 1, 1, BROW, 0, 0.5)]
    head.box([-3.5, 14, -4], [7, 5, 6], skin.with_(seed=917), decals=eyes)
    # 단발머리 (갓파): 뒤 · 옆 (뒤쪽만 — 얼굴이 보이게) · 앞머리 (이마 위 들쭉날쭉) · 접시 둘레
    head.box([-4, 15, 1.5], [8, 4, 1], hair)
    head.box([-4.5, 16, -2.5], [1, 3, 4], hair.with_(seed=930))
    head.box([3.5, 16, -2.5], [1, 3, 4], hair.with_(seed=931))
    head.box([-4, 18.5, -4.5], [8, 1, 1], hair.with_(seed=932))
    for fx in (-3.5, -1.5, 0.5, 2.5):
        head.box([fx, 17.75, -4.5], [1, 1, 1], hair.with_(seed=933 + int(fx)))
    head.box([-3.5, 19, -3.5], [7, 1, 5], hair.with_(seed=937))
    head.box([-1.5, 15, -6], [3, 2, 2], beak, decals=[("up", 0.5, 0.5, "#7a4e14", 0, 0.5), ("up", 2, 0.5, "#7a4e14", 0, 0.5)])
    head.box([-1, 15, -7], [2, 1, 1], beak.with_(base="#d09a30", seed=938))
    jaw = m.bone("jaw", [0, 15, -4], "head")
    jaw.box([-1, 14.25, -6], [2, 1, 2], beak.with_(base="#c8962c", seed=939))
    # 머리 접시 (흰 테 넷) + 물 (뼈 water — 죽을 때 쏟아짐)
    dsh = m.bone("dish", [0, 20, -1], "head")
    dsh.box([-2.5, 19.75, -3.5], [5, 1, 1], dish)
    dsh.box([-2.5, 19.75, 0.5], [5, 1, 1], dish.with_(seed=940))
    dsh.box([-2.5, 19.75, -2.5], [1, 1, 3], dish.with_(seed=941))
    dsh.box([1.5, 19.75, -2.5], [1, 1, 3], dish.with_(seed=942))
    wt = m.bone("water", [0, 20.5, -1], "dish")
    wt.box([-1.5, 19.5, -2.5], [3, 1, 3], water)
    # 팔 (위팔 · 아래팔 + 물갈퀴 손 · 발톱 둘)
    for sx in (-1, 1):
        nm = "rightArm" if sx < 0 else "leftArm"
        a = m.bone(nm, [4.5 * sx, 12.5, 0], "body")
        ax = -6 if sx < 0 else 4
        a.box([ax, 9, -1], [2, 4, 2], skin.with_(seed=943 + sx))
        fa = m.bone(nm.replace("Arm", "Forearm"), [5 * sx, 9, 0], nm)
        fa.box([ax, 6, -1], [2, 3, 2], dark_skin.with_(seed=945 + sx))
        hx = ax - 0.5
        fa.box([hx, 4.5, -1.5], [3, 2, 3], web.with_(seed=947 + sx))
        fa.box([hx, 3.5, -1.5], [1, 1, 1], claw)
        fa.box([hx + 2, 3.5, -1.5], [1, 1, 1], claw)

    w = walk_amt()
    F = FLINCH
    anims = {
        "idle": {"loop": True, "bones": {
            "body": {"position": [0, f"math.sin({LT} * 120) * 0.3", 0], "scale": [f"1 + math.sin({LT} * 120) * 0.012", 1, f"1 + math.sin({LT} * 120) * 0.02"]},
            "head": {"rotation": [f"{LOOK_X} * 0.6 + math.sin({LT} * 80) * 3", f"{LOOK_Y} * 0.6", f"math.sin({LT} * 50) * 4"]},
            "rightArm": {"rotation": [f"math.sin({LT} * 90) * 6", 0, f"10 + math.sin({LT} * 70) * 4"]},
            "leftArm": {"rotation": [f"math.sin({LT} * 90 + 120) * 6", 0, f"-10 - math.sin({LT} * 70) * 4"]},
            "rightForearm": {"rotation": [f"-12 + math.sin({LT} * 90 + 40) * 6", 0, 0]},
            "leftForearm": {"rotation": [f"-12 + math.sin({LT} * 90 + 160) * 6", 0, 0]},
            "jaw": {"rotation": [f"math.max(0, math.sin({LT} * 60)) * 10", 0, 0]},
            "dish": {"rotation": [f"math.sin({LT} * 50 + 30) * 1.5", 0, f"math.sin({LT} * 50) * 2"]},
        }},
        # 뒤뚱 걸음: 몸이 좌우로 흔들림 · 머리는 반대로 · 아래팔이 늦게 따라옴
        "walk": {"loop": True, "bones": {
            "rightLeg": {"rotation": [f"math.cos({DM} * 60) * 40 * {MS}", 0, 0]},
            "leftLeg": {"rotation": [f"-math.cos({DM} * 60) * 40 * {MS}", 0, 0]},
            "body": {"rotation": [f"6 * {w}", 0, f"math.sin({DM} * 60) * 8 * {w}"], "position": [0, f"math.abs(math.cos({DM} * 60)) * 0.6 * {w}", 0]},
            "head": {"rotation": [0, 0, f"-math.sin({DM} * 60) * 6 * {w}"]},
            "rightArm": {"rotation": [f"-math.cos({DM} * 60) * 30 * {MS}", 0, f"18 * {w}"]},
            "leftArm": {"rotation": [f"math.cos({DM} * 60) * 30 * {MS}", 0, f"-18 * {w}"]},
            "rightForearm": {"rotation": [f"(-math.cos({DM} * 60 - 50) * 18 - 14) * {w}", 0, 0]},
            "leftForearm": {"rotation": [f"(math.cos({DM} * 60 - 50) * 18 - 14) * {w}", 0, 0]},
        }},
        # 맞음 (늘 — q.hurt_time 10 → 0): 몸이 뒤로 젖혀지고 고개가 뒤로 · 팔이 벌어짐
        "hurt": {"loop": True, "bones": {
            "body": {"rotation": [f"-{F} * 14", 0, f"{F} * 5"], "position": [0, 0, f"{F} * 0.8"]},
            "head": {"rotation": [f"-{F} * 16", 0, 0]},
            "rightArm": {"rotation": [f"-{F} * 20", 0, f"{F} * 25"]},
            "leftArm": {"rotation": [f"-{F} * 20", 0, f"-{F} * 25"]},
            "jaw": {"rotation": [f"{F} * 22", 0, 0]},
        }},
        # 물갈퀴 손바닥 치기: 오른손을 뒤로 (0.2) → 앞으로 내리침 (0.4 = windup 8틱)
        "attack": {"animation_length": 0.62, "bones": {
            "rightArm": {"rotation": kf([(0, [0, 0, 0]), (0.2, [-130, 0, -20]), (0.4, [-20, 0, 10]), (0.62, [0, 0, 0])])},
            "rightForearm": {"rotation": kf([(0, [0, 0, 0]), (0.2, [-50, 0, 0]), (0.4, [0, 0, 0]), (0.62, [0, 0, 0])])},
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
            "rightForearm": {"rotation": kf([(0, [0, 0, 0]), (0.6, [-30, 0, 0]), (0.7, [-32, 0, 0])])},
            "leftForearm": {"rotation": kf([(0, [0, 0, 0]), (0.6, [-30, 0, 0]), (0.7, [-32, 0, 0])])},
            "head": {"rotation": kf([(0, [0, 0, 0]), (0.6, [-24, 0, 0]), (0.7, [-26, 0, 0])])},
        }},
        # 씨름 박치기 (달리는 동안 — 되풀이): 몸을 앞으로 눕히고 어깨로 들이받음
        "charge": {"loop": True, "bones": {
            "body": {"rotation": [36, 0, f"math.sin({LT} * 900) * 4"], "position": [0, -1.4, 0]},
            "head": {"rotation": [-30, 0, 0]},
            "rightArm": {"rotation": [-80, 0, 12]},
            "leftArm": {"rotation": [-80, 0, -12]},
            "rightForearm": {"rotation": [-25, 0, 0]},
            "leftForearm": {"rotation": [-25, 0, 0]},
            "rightLeg": {"rotation": [f"math.sin({LT} * 1100) * 55", 0, 0]},
            "leftLeg": {"rotation": [f"-math.sin({LT} * 1100) * 55", 0, 0]},
        }},
        # 죽음 (0.85초 · 끝 자세 유지): 휘청 앞으로 → 등딱지로 벌렁 넘어짐 · 팔다리가 하늘로 · 접시의 물이 쏟아짐
        "die": {"animation_length": 0.85, "loop": "hold_on_last_frame", "bones": {
            "body": {"rotation": kf([(0, [0, 0, 0]), (0.14, [14, 0, 6]), (0.5, [-96, 0, 0]), (0.62, [-84, 0, 0]), (0.75, [-90, 0, 0])]),
                     "position": kf([(0, [0, 0, 0]), (0.14, [0, -0.5, -1]), (0.5, [0, -0.6, 0]), (0.62, [0, 0.2, 0]), (0.75, [0, -0.3, 0])])},
            "rightLeg": {"rotation": kf([(0, [0, 0, 0]), (0.14, [-10, 0, 0]), (0.5, [-120, 0, 10]), (0.62, [-105, 0, 14]), (0.75, [-112, 0, 12])]),
                         "position": kf([(0, [0, 0, 0]), (0.14, [0, -0.3, -1]), (0.5, [0, 3.4, -3.6]), (0.75, [0, 3.7, -3.7])])},
            "leftLeg": {"rotation": kf([(0, [0, 0, 0]), (0.14, [-10, 0, 0]), (0.5, [-128, 0, -10]), (0.62, [-112, 0, -14]), (0.75, [-118, 0, -12])]),
                        "position": kf([(0, [0, 0, 0]), (0.14, [0, -0.3, -1]), (0.5, [0, 3.4, -3.6]), (0.75, [0, 3.7, -3.7])])},
            "rightArm": {"rotation": kf([(0, [0, 0, 0]), (0.14, [-40, 0, 30]), (0.5, [-150, 0, 40]), (0.75, [-140, 0, 34])])},
            "leftArm": {"rotation": kf([(0, [0, 0, 0]), (0.14, [-40, 0, -30]), (0.5, [-150, 0, -40]), (0.75, [-140, 0, -34])])},
            "rightForearm": {"rotation": kf([(0, [0, 0, 0]), (0.5, [-40, 0, 0]), (0.75, [-30, 0, 0])])},
            "leftForearm": {"rotation": kf([(0, [0, 0, 0]), (0.5, [-40, 0, 0]), (0.75, [-30, 0, 0])])},
            "head": {"rotation": kf([(0, [0, 0, 0]), (0.14, [-20, 0, 0]), (0.5, [14, 0, 8]), (0.75, [10, 0, 6])])},
            "jaw": {"rotation": kf([(0, [0, 0, 0]), (0.14, [30, 0, 0]), (0.75, [24, 0, 0])])},
            "dish": {"rotation": kf([(0, [0, 0, 0]), (0.3, [0, 0, 24]), (0.75, [0, 0, 30])])},
            "water": {"scale": kf([(0, [1, 1, 1]), (0.25, [1.3, 0.6, 1.3]), (0.45, [0.05, 0.05, 0.05])]),
                      "position": kf([(0, [0, 0, 0]), (0.45, [0, 1.5, 0])])},
        }},
    }
    return m, anims


# ================================================================= 가마이타치 (번개 나라 · Lv24 — 대숲의 낫 족제비)

def dissolve(main, others=(), length=0.8, spin=420, rise=5.0, curl=(0.25, 12)):
    """죽음: 몸 (main — 머리 · 꼬리 · 낫이 딸린 뿌리 뼈) 을 웅크렸다가 (curl 초까지 x 회전) 돌며 오그라들어 위로 흩어짐 (바람 · 벼락이 되어 사라짐).
    다른 뿌리 뼈 (다리 — 제 자리에서 돌면 몸에서 떨어져 보임) 는 웅크리는 동안 오그라들어 먼저 사라짐"""
    t1, ang = curl
    out = {main: {
        "rotation": kf([(0, [0, 0, 0]), (t1, [ang, 0, 0]), (length, [ang * 0.5, spin, 0])]),
        "scale": kf([(0, [1, 1, 1]), (t1, [1.08, 0.88, 1.08]), (length * 0.78, [0.35, 0.35, 0.35]), (length, [0.02, 0.02, 0.02])]),
        "position": kf([(0, [0, 0, 0]), (t1, [0, -0.8, 0]), (length, [0, rise, 0])]),
    }}
    for r in others:
        out[r] = {
            "rotation": kf([(0, [0, 0, 0]), (t1, [-25, 0, 0])]),
            "scale": kf([(0, [1, 1, 1]), (t1, [0.8, 0.6, 0.8]), (t1 + 0.14, [0.02, 0.02, 0.02])]),
            "position": kf([(0, [0, 0, 0]), (t1 + 0.14, [0, 2.5, 0])]),
        }
    return {"animation_length": length, "loop": "hold_on_last_frame", "bones": out}


def kamaitachi():
    """2026-12-04 다듬기: 상자 28 → 55 · 텍스처 2배 · 눈가 검은 띠 · 귀 (뼈 — 쫑긋) · 볼 털 · 송곳니 · 넓적다리 · 굽은 낫 · 꼬리 넷 (끝에 바람 소용돌이)"""
    m = Model("kamaitachi", px=2)
    fur = Mat("#dfe4d2", "fur", noise=5, accent="#b3bda7", seed=931, veins=1, vein="#8ff0c4", vein_glow=0.55)
    pale = Mat("#f2efe2", "fur", noise=5, seed=932)
    dark = Mat("#6c7a6a", "fur", noise=5, seed=933)
    ridge = Mat("#b6bfa9", "bristle", noise=5, accent="#7c8872", seed=944)
    blade = Mat("#c9d3d8", "metal", noise=3, edge=0.9, seed=934, rim="#a8ffd8", rim_glow=0.7)
    hilt = Mat("#e8e0c8", "bone", noise=3, edge=0.86, seed=943)
    edge = Mat("#e8fff4", "flat", noise=2, glow=0.95, edge=1.0, seed=935)
    wind = Mat("#9ff4cc", "flat", noise=4, glow=0.85, edge=1.0, seed=936)
    nose = Mat("#232823", "flat", noise=2, seed=937)
    fang = Mat("#fbfbf4", "flat", noise=2, seed=938)
    RED = (255, 66, 56)
    MASK = (52, 62, 54)
    PINK = (226, 150, 150)

    body = m.bone("body", [0, 6, 0])
    body.box([-2.5, 4, -5], [5, 4, 9], fur, faces={"down": pale})
    body.box([-3, 3.5, -8.5], [6, 5, 4], fur.with_(seed=939), faces={"down": pale, "north": pale})
    body.box([-2.5, 8, -7.5], [5, 1, 3], fur.with_(seed=940))
    body.box([-3, 3.5, 3], [6, 5, 3], fur.with_(seed=941), faces={"down": pale})
    body.box([-1.5, 8, -4], [3, 1, 7], ridge)
    body.box([-0.5, 8.5, -3.5], [1, 1, 6], wind)
    body.box([-2, 5, -11], [4, 4, 3], fur.with_(seed=942), faces={"down": pale, "north": pale})
    head = m.bone("head", [0, 7.5, -10.5], "body")
    face = []
    for x in range(10):
        face.append(("north", x * 0.5, 1, MASK, 0, 0.5))
        face.append(("north", x * 0.5, 1.5, MASK, 0, 0.5))
    face += [("north", 0.5, 1, RED, 1.0, 1), ("north", 3.5, 1, RED, 1.0, 1), ("north", 0.5, 1, (255, 230, 220), 0.7, 0.5),
             ("north", 3.5, 1, (255, 230, 220), 0.7, 0.5)]
    head.box([-2.5, 6, -14], [5, 4, 4], fur.with_(seed=945), decals=face)
    head.box([-1.5, 6, -16], [3, 2, 2], pale.with_(seed=946), decals=[("north", 1, 1, (60, 50, 50), 0, 0.5), ("north", 1.5, 1.5, (60, 50, 50), 0, 0.5)])
    head.box([-0.5, 7.5, -16.5], [1, 1, 1], nose)
    head.box([-1.5, 5.25, -15.75], [1, 1, 1], fang)
    head.box([0.5, 5.25, -15.75], [1, 1, 1], fang.with_(seed=947))
    head.box([-3, 6, -13], [1, 2, 2], pale.with_(seed=948, pattern="bristle"))
    head.box([2, 6, -13], [1, 2, 2], pale.with_(seed=949, pattern="bristle"))
    for sx in (-1, 1):
        ear = m.bone("rightEar" if sx < 0 else "leftEar", [1.5 * sx, 10, -12], "head", [0, 0, -12 * sx])
        ex = -2.5 if sx < 0 else 0.5
        ear.box([ex, 10, -12.5], [2, 1, 1], dark.with_(seed=950 + sx), decals=[("north", 0.5, 0, PINK, 0, 1)])
        ear.box([ex + (0 if sx < 0 else 1), 11, -12.5], [1, 1, 1], dark.with_(seed=952 + sx))
    for name, px_, pz in (("frontRightLeg", -1.8, -6), ("frontLeftLeg", 1.8, -6)):
        lg = m.bone(name, [px_, 5, pz])
        lg.box([px_ - 1, 2, pz - 1], [2, 3, 2], dark.with_(seed=953 + int(px_)))
        lg.box([px_ - 1, 0, pz - 1.5], [2, 2, 3], dark.with_(seed=955 + int(px_)), decals=[("north", 0, 1.5, (240, 236, 220), 0, 0.5),
                                                                                       ("north", 1, 1.5, (240, 236, 220), 0, 0.5)])
    for name, px_, pz in (("backRightLeg", -2, 4.5), ("backLeftLeg", 2, 4.5)):
        lg = m.bone(name, [px_, 5.5, pz])
        lg.box([px_ - 1.5, 2.5, pz - 1.5], [3, 3, 3], fur.with_(seed=957 + int(px_), veins=0))
        lg.box([px_ - 1, 0, pz - 1], [2, 3, 2], dark.with_(seed=959 + int(px_)))
        lg.box([px_ - 1, 0, pz - 2], [2, 1, 1], dark.with_(seed=961 + int(px_)))
    # 낫 (앞발 어깨에서 앞으로 뻗어 끝이 아래로 휨 — 뼈 손잡이 · 쇠 등 · 빛나는 안쪽 날)
    for sx in (-1, 1):
        nm = "rightBlade" if sx < 0 else "leftBlade"
        bx = -4 if sx < 0 else 3
        b = m.bone(nm, [bx + 0.5, 6, -6.5], "body", [-18, 0, 0])
        b.box([bx, 5, -8.5], [1, 2, 2], hilt.with_(seed=963 + sx))
        b.box([bx, 5.5, -13.5], [1, 2, 5], blade)
        b.box([bx, 4.5, -13.5], [1, 1, 5], edge)
        t = m.bone(nm + "Tip", [bx + 0.5, 6, -13.5], nm, [62, 0, 0])
        t.box([bx, 5.5, -17.5], [1, 2, 4], blade.with_(seed=965 + sx))
        t.box([bx, 4.5, -16.5], [1, 1, 3], edge.with_(seed=967 + sx))
        t.box([bx, 6, -18.5], [1, 1, 1], edge.with_(seed=969 + sx))
    t1 = m.bone("tail1", [0, 7, 6], "body", [25, 0, 0])
    t1.box([-1.5, 5.5, 6], [3, 3, 4], fur.with_(seed=970))
    t2 = m.bone("tail2", [0, 7, 10], "tail1", [18, 0, 0])
    t2.box([-2, 5, 10], [4, 4, 4], fur.with_(seed=971))
    t3 = m.bone("tail3", [0, 7, 14], "tail2", [14, 0, 0])
    t3.box([-2, 5, 14], [4, 4, 4], fur.with_(seed=972))
    t4 = m.bone("tail4", [0, 7, 18], "tail3", [10, 0, 0])
    t4.box([-1.5, 5.5, 18], [3, 3, 3], pale)
    t4.box([-0.5, 8.5, 17.5], [1, 1, 3], wind.with_(seed=973))
    t4.box([-2.5, 6, 19.5], [1, 1, 2], wind.with_(seed=974))
    t4.box([1.5, 6, 19.5], [1, 1, 2], wind.with_(seed=975))
    t4.box([-0.5, 4.5, 19.5], [1, 1, 2], wind.with_(seed=976))

    gal = f"math.cos({DM} * 70) * 42 * {MS}"
    w = walk_amt()
    F = FLINCH
    anims = {
        "idle": {"loop": True, "bones": {
            "body": {"position": [0, f"math.sin({LT} * 160) * 0.25", 0], "scale": [f"1 + math.sin({LT} * 160) * 0.02", f"1 + math.sin({LT} * 160) * 0.015", 1]},
            "head": {"rotation": [f"{LOOK_X} * 0.6 + math.sin({LT} * 400) * 3 * math.max(0, math.sin({LT} * 40))", f"{LOOK_Y} * 0.6", 0]},
            "rightEar": {"rotation": [f"math.max(0, math.sin({LT} * 130)) * math.max(0, math.sin({LT} * 23)) * 18", 0, 0]},
            "leftEar": {"rotation": [f"math.max(0, math.sin({LT} * 130 + 90)) * math.max(0, math.sin({LT} * 23 + 60)) * 18", 0, 0]},
            "tail1": {"rotation": [f"math.sin({LT} * 70) * 6", f"math.sin({LT} * 110) * 14", 0]},
            "tail2": {"rotation": [0, f"math.sin({LT} * 110 - 40) * 12", 0]},
            "tail3": {"rotation": [0, f"math.sin({LT} * 110 - 80) * 12", 0]},
            "tail4": {"rotation": [f"math.sin({LT} * 70 - 60) * 6", f"math.sin({LT} * 110 - 120) * 14", 0]},
            "rightBlade": {"rotation": [f"math.sin({LT} * 90) * 4", 0, 0]},
            "leftBlade": {"rotation": [f"math.sin({LT} * 90 + 90) * 4", 0, 0]},
        }},
        # 깡충 뛰는 걸음 (족제비): 몸이 앞뒤로 출렁임 · 꼬리가 늦게 따라옴 · 귀를 뒤로
        "walk": {"loop": True, "bones": {
            "frontRightLeg": {"rotation": [gal, 0, 0]},
            "frontLeftLeg": {"rotation": [gal, 0, 0]},
            "backRightLeg": {"rotation": [f"-{gal}", 0, 0]},
            "backLeftLeg": {"rotation": [f"-{gal}", 0, 0]},
            "body": {"rotation": [f"math.sin({DM} * 70) * 10 * {w}", 0, 0], "position": [0, f"math.abs(math.sin({DM} * 70)) * 1.2 * {w}", 0]},
            "head": {"rotation": [f"-math.sin({DM} * 70) * 8 * {w}", 0, 0]},
            "rightEar": {"rotation": [f"-25 * {w}", 0, 0]},
            "leftEar": {"rotation": [f"-25 * {w}", 0, 0]},
            "tail1": {"rotation": [f"math.sin({DM} * 70 - 60) * 14 * {w}", 0, 0]},
            "tail2": {"rotation": [f"math.sin({DM} * 70 - 100) * 10 * {w}", 0, 0]},
            "tail3": {"rotation": [f"math.sin({DM} * 70 - 140) * 10 * {w}", 0, 0]},
        }},
        # 맞음: 몸을 움츠리고 귀를 눕힘 · 꼬리털을 세움 · 낫을 든다
        "hurt": {"loop": True, "bones": {
            "body": {"rotation": [f"-{F} * 10", 0, f"{F} * 4"], "position": [0, f"-{F} * 0.6", f"{F} * 1"]},
            "head": {"rotation": [f"-{F} * 16", 0, 0]},
            "rightEar": {"rotation": [f"-{F} * 40", 0, 0]},
            "leftEar": {"rotation": [f"-{F} * 40", 0, 0]},
            "tail1": {"rotation": [f"-{F} * 18", 0, 0]},
            "rightBlade": {"rotation": [f"-{F} * 22", 0, 0]},
            "leftBlade": {"rotation": [f"-{F} * 22", 0, 0]},
        }},
        # 두 낫 엇갈려 베기: 들었다가 (0.15) 앞으로 X 자로 (0.3 = windup 6틱)
        "attack": {"animation_length": 0.5, "bones": {
            "body": {"rotation": kf([(0, [0, 0, 0]), (0.15, [-16, 0, 0]), (0.3, [10, 0, 0]), (0.5, [0, 0, 0])])},
            "rightBlade": {"rotation": kf([(0, [0, 0, 0]), (0.15, [-50, -20, 0]), (0.3, [60, 35, 0]), (0.5, [0, 0, 0])])},
            "leftBlade": {"rotation": kf([(0, [0, 0, 0]), (0.15, [-50, 20, 0]), (0.3, [60, -35, 0]), (0.5, [0, 0, 0])])},
            "head": {"rotation": kf([(0, [0, 0, 0]), (0.15, [-14, 0, 0]), (0.3, [8, 0, 0]), (0.5, [0, 0, 0])])},
            "tail1": {"rotation": kf([(0, [0, 0, 0]), (0.15, [-14, 0, 0]), (0.3, [10, 0, 0]), (0.5, [0, 0, 0])])},
        }},
        # 칼바람 준비 (12틱 = 0.6초): 납작 엎드려 낫을 등 뒤로 · 꼬리를 곧게 · 귀를 눕힘 (끝 자세 유지)
        "gust_prep": {"animation_length": 0.6, "bones": {
            "body": {"position": kf([(0, [0, 0, 0]), (0.4, [0, -1.8, 1]), (0.6, [0, -2, 1.2])]), "rotation": kf([(0, [0, 0, 0]), (0.6, [6, 0, 0])])},
            "rightBlade": {"rotation": kf([(0, [0, 0, 0]), (0.4, [-60, 25, 0]), (0.6, [-65, 28, 0])])},
            "leftBlade": {"rotation": kf([(0, [0, 0, 0]), (0.4, [-60, -25, 0]), (0.6, [-65, -28, 0])])},
            "rightEar": {"rotation": kf([(0, [0, 0, 0]), (0.3, [-45, 0, 0]), (0.6, [-45, 0, 0])])},
            "leftEar": {"rotation": kf([(0, [0, 0, 0]), (0.3, [-45, 0, 0]), (0.6, [-45, 0, 0])])},
            "tail1": {"rotation": kf([(0, [0, 0, 0]), (0.6, [-18, 0, 0])])},
            "tail2": {"rotation": kf([(0, [0, 0, 0]), (0.6, [-16, 0, 0])])},
            "tail3": {"rotation": kf([(0, [0, 0, 0]), (0.6, [-12, 0, 0])])},
            "tail4": {"rotation": kf([(0, [0, 0, 0]), (0.6, [-8, 0, 0])])},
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
            "rightEar": {"rotation": [-50, 0, 0]},
            "leftEar": {"rotation": [-50, 0, 0]},
            "frontRightLeg": {"rotation": [-70, 0, 0]},
            "frontLeftLeg": {"rotation": [-70, 0, 0]},
            "backRightLeg": {"rotation": [70, 0, 0]},
            "backLeftLeg": {"rotation": [70, 0, 0]},
            "tail1": {"rotation": [-20, 0, 0]},
            "tail2": {"rotation": [-14, 0, 0]},
            "tail3": {"rotation": [-10, 0, 0]},
            "tail4": {"rotation": [-8, f"math.sin({LT} * 1500) * 10", 0]},
        }},
        # 무리 부르기 (pack): 뒷발로 서서 고개를 들고 꼬리를 세움 · 귀를 쫑긋
        "screech": {"animation_length": 0.9, "bones": {
            "body": {"rotation": kf([(0, [0, 0, 0]), (0.2, [-40, 0, 0]), (0.7, [-40, 0, 0]), (0.9, [0, 0, 0])])},
            "head": {"rotation": kf([(0, [0, 0, 0]), (0.2, [-20, 0, 0]), (0.7, [-20, 0, 0]), (0.9, [0, 0, 0])])},
            "rightBlade": {"rotation": kf([(0, [0, 0, 0]), (0.2, [-40, 20, 0]), (0.7, [-40, 20, 0]), (0.9, [0, 0, 0])])},
            "leftBlade": {"rotation": kf([(0, [0, 0, 0]), (0.2, [-40, -20, 0]), (0.7, [-40, -20, 0]), (0.9, [0, 0, 0])])},
            "rightEar": {"rotation": kf([(0, [0, 0, 0]), (0.2, [20, 0, 0]), (0.7, [20, 0, 0]), (0.9, [0, 0, 0])])},
            "leftEar": {"rotation": kf([(0, [0, 0, 0]), (0.2, [20, 0, 0]), (0.7, [20, 0, 0]), (0.9, [0, 0, 0])])},
            "tail1": {"rotation": kf([(0, [0, 0, 0]), (0.2, [-30, 0, 0]), (0.7, [-30, 0, 0]), (0.9, [0, 0, 0])])},
        }},
        # 죽음 (0.8초 · 끝 자세 유지): 웅크렸다가 돌며 오그라들어 바람이 되어 흩어짐
        "die": dissolve("body", ["frontRightLeg", "frontLeftLeg", "backRightLeg", "backLeftLeg"], 0.8, 420, 5.0, (0.22, 10)),
    }
    return m, anims


# ================================================================= 라이주 (번개 나라 · Lv27 — 벼락을 타고 내려오는 짐승)

def zigzag_hd(face, w, h, col, glow=1.0, x0=None, seed=0, step=1.0):
    """면 (w × h 칸) 에 위에서 아래로 꺾인 1픽셀 번개 줄 (반 칸마다 — 텍스처 2배용 decal 목록)"""
    out = []
    x = (w / 2 if x0 is None else x0)
    d = 0.5 if seed % 2 == 0 else -0.5
    y = 0.0
    i = 0
    while y < h:
        out.append((face, max(0.0, min(w - 0.5, x)), y, col, glow, 0.5))
        i += 1
        if i % int(step * 2) == 0:
            x += d
            if i % int(step * 4) == 0:
                d = -d
        y += 0.5
    return out


def raiju():
    """2026-12-04 다듬기: 상자 34 → 60 · 텍스처 2배 · 깊은 가슴 · 갈기 (뼈 — 털이 일렁임) · 송곳니 · 볼 갈기 · 발목 흰 털 · 금빛 1픽셀 번개 줄 · 등의 번개 마루 · 갈라진 꼬리 끝"""
    m = Model("raiju", px=2)
    fur = Mat("#2c3062", "fur", noise=5, accent="#1b1e42", seed=961)
    belly = Mat("#40478a", "fur", noise=5, seed=962)
    dark = Mat("#151830", "flat", noise=3, seed=967)
    mane = Mat("#fff6dc", "fur", noise=4, accent="#e6d49a", seed=963, spots=2, spot="#ffe36a", spot_glow=0.9, light=1.08)
    gold = Mat("#ffd23c", "flat", noise=4, glow=0.95, edge=1.0, seed=964)
    core = Mat("#fffbe0", "flat", noise=2, glow=1.0, edge=1.0, seed=965)
    claw = Mat("#f4d06a", "flat", noise=3, glow=0.35, seed=966)
    fang = Mat("#fbfbf2", "flat", noise=2, seed=968)
    GOLD = (255, 214, 72)
    EYE = (170, 245, 255)

    body = m.bone("body", [0, 11, 0])
    stripes = []
    for face_, w_ in (("west", 6), ("east", 6)):
        stripes += zigzag_hd(face_, w_, 7, GOLD, 0.95, x0=1.5, seed=1) + zigzag_hd(face_, w_, 7, GOLD, 0.95, x0=4.5, seed=2)
    body.box([-4.5, 8, -8], [9, 7, 6], fur, faces={"down": belly}, decals=stripes)
    body.box([-3.5, 9, -2], [7, 5, 5], fur.with_(seed=969), faces={"down": belly},
             decals=zigzag_hd("west", 5, 5, GOLD, 0.95, x0=2.5, seed=3) + zigzag_hd("east", 5, 5, GOLD, 0.95, x0=2.5, seed=4))
    body.box([-4, 8.5, 3], [8, 6, 5], fur.with_(seed=970), faces={"down": belly},
             decals=zigzag_hd("west", 5, 6, GOLD, 0.95, x0=2, seed=5) + zigzag_hd("east", 5, 6, GOLD, 0.95, x0=3, seed=6))
    for i, z in enumerate((-6, -3, 0, 3, 6)):
        body.box([-0.5 + (0.5 if i % 2 else -0.5), 14.5 if z < -2 else 14, z], [1, 1, 2], gold.with_(seed=971 + i))
    mn = m.bone("mane", [0, 13, -8], "body")
    mn.box([-5, 8.5, -9.5], [10, 8, 3], mane)
    mn.box([-3.5, 16, -9], [7, 2, 4], mane.with_(seed=976))
    mn.box([-1, 17.5, -8], [2, 2, 2], mane.with_(seed=977))
    mn.box([-4, 16.5, -7], [1, 2, 2], mane.with_(seed=978))
    mn.box([3, 16.5, -7], [1, 2, 2], mane.with_(seed=979))
    mn.box([-6, 11, -9], [1, 4, 2], mane.with_(seed=980))
    mn.box([5, 11, -9], [1, 4, 2], mane.with_(seed=981))
    mn.box([-2, 7, -10], [4, 2, 2], mane.with_(seed=982))
    head = m.bone("head", [0, 14, -9.5], "body")
    face = [("north", 0.5, 1.5, EYE, 1.0, 1), ("north", 5.5, 1.5, EYE, 1.0, 1), ("north", 0.5, 1.5, (255, 255, 255), 0.8, 0.5),
            ("north", 5.5, 1.5, (255, 255, 255), 0.8, 0.5)]
    for x in (0, 0.5, 1, 1.5, 5, 5.5, 6, 6.5):
        face.append(("north", x, 1, GOLD, 0.9, 0.5))
    face += zigzag_hd("north", 7, 2, GOLD, 0.95, x0=3.5, seed=7)
    head.box([-3.5, 11, -14], [7, 6, 5], fur.with_(seed=983), decals=face)
    head.box([-2, 11, -18], [4, 3, 4], fur.with_(base="#3a4080", seed=984), decals=[("up", 1, 0.5, "#0c0d1c", 0, 0.5), ("up", 2.5, 0.5, "#0c0d1c", 0, 0.5)])
    head.box([-1, 13, -18.5], [2, 1, 1], dark)
    head.box([-1.5, 10.5, -17.75], [1, 1, 1], fang)
    head.box([0.5, 10.5, -17.75], [1, 1, 1], fang.with_(seed=985))
    for sx in (-1, 1):
        head.box([-4.5 if sx < 0 else 3.5, 11, -13.5], [1, 3, 3], mane.with_(seed=986 + sx))
        head.box([3.5 * sx - (1 if sx < 0 else 0), 12.5, -16], [1, 1, 3], gold.with_(seed=988 + sx))
        ear = m.bone("rightEar" if sx < 0 else "leftEar", [2.5 * sx, 17, -11.5], "head", [0, 0, 18 * sx])
        ex = -3.5 if sx < 0 else 1.5
        ear.box([ex, 17, -12], [2, 3, 1], fur.with_(base="#22264e", seed=990 + sx), decals=[("north", 0.5, 0.5, GOLD, 0.9, 1), ("north", 0.5, 1.5, GOLD, 0.9, 1)])
        ear.box([ex + 0.5, 20, -12], [1, 2, 1], gold.with_(seed=992 + sx))
    jaw = m.bone("jaw", [0, 12, -14], "head")
    jaw.box([-1.5, 10, -18], [3, 1, 4], dark, decals=[("up", 0, 0, "#f4f4f0"), ("up", 2, 0, "#f4f4f0"), ("up", 0, 3, "#f4f4f0"), ("up", 2, 3, "#f4f4f0")])
    for name, px_, pz in (("frontRightLeg", -2.5, -5.5), ("frontLeftLeg", 2.5, -5.5), ("backRightLeg", -2.5, 5.5), ("backLeftLeg", 2.5, 5.5)):
        lg = m.bone(name, [px_, 9, pz])
        lg.box([px_ - 1.5, 4, pz - 1.5], [3, 5, 3], fur.with_(seed=994 + int(pz)), decals=zigzag_hd("north", 3, 5, GOLD, 0.9, x0=1.5, seed=int(pz)))
        lg.box([px_ - 1, 1.5, pz - 1], [2, 3, 2], fur.with_(base="#242852", seed=996 + int(pz)))
        lg.box([px_ - 1.5, 1, pz - 1.5], [3, 1, 3], mane.with_(seed=998 + int(pz)))
        lg.box([px_ - 1.5, 0, pz - 2], [3, 1, 3], dark.with_(seed=1000 + int(pz)))
        lg.box([px_ - 1.5, 0, pz - 2.5], [1, 1, 1], claw)
        lg.box([px_ + 0.5, 0, pz - 2.5], [1, 1, 1], claw)
    # 번개 꼬리 (꺾인 마디 넷 — 금빛 · 흰 심 · 끝이 두 갈래)
    t1 = m.bone("tail1", [0, 14, 8], "body", [-50, 0, 0])
    t1.box([-1, 13, 8], [2, 2, 5], gold.with_(seed=1001))
    t2 = m.bone("tail2", [0, 14, 13], "tail1", [70, 0, 0])
    t2.box([-1, 13, 13], [2, 2, 5], gold.with_(seed=1002))
    t2.box([-0.5, 13.5, 13], [1, 1, 5], core)
    t3 = m.bone("tail3", [0, 14, 18], "tail2", [-75, 0, 0])
    t3.box([-1.5, 12.5, 18], [3, 3, 5], gold.with_(seed=1003))
    t3.box([-0.5, 13.5, 18], [1, 1, 5], core.with_(seed=1004))
    t4 = m.bone("tail4", [0, 14, 23], "tail3", [55, 0, 0])
    t4.box([-1, 13, 23], [2, 2, 3], gold.with_(seed=1005))
    t4.box([-2, 13, 25], [1, 1, 2], core.with_(seed=1006))
    t4.box([1, 13, 25], [1, 1, 2], core.with_(seed=1007))

    gal = f"math.cos({DM} * 50) * 38 * {MS}"
    w = walk_amt()
    F = FLINCH
    anims = {
        "idle": {"loop": True, "bones": {
            "body": {"position": [0, f"math.sin({LT} * 100) * 0.25", 0], "scale": [f"1 + math.sin({LT} * 100) * 0.015", f"1 + math.sin({LT} * 100) * 0.02", 1]},
            "head": {"rotation": [f"{LOOK_X} * 0.6 + math.sin({LT} * 70) * 2", f"{LOOK_Y} * 0.6", 0]},
            "mane": {"scale": [f"1 + math.sin({LT} * 260) * 0.03", f"1 + math.sin({LT} * 200 + 40) * 0.04", 1]},
            "rightEar": {"rotation": [f"math.max(0, math.sin({LT} * 140)) * math.max(0, math.sin({LT} * 29)) * 16", 0, 0]},
            "leftEar": {"rotation": [f"math.max(0, math.sin({LT} * 140 + 70)) * math.max(0, math.sin({LT} * 29 + 50)) * 16", 0, 0]},
            "tail1": {"rotation": [0, f"math.sin({LT} * 160) * 10", 0]},
            "tail3": {"rotation": [0, 0, f"math.sin({LT} * 900) * 6 * math.max(0, math.sin({LT} * 50))"]},
            "tail4": {"rotation": [0, f"math.sin({LT} * 700) * 8", 0]},
            "jaw": {"rotation": [f"math.max(0, math.sin({LT} * 45)) * 6", 0, 0]},
        }},
        "walk": {"loop": True, "bones": {
            "frontRightLeg": {"rotation": [gal, 0, 0]},
            "backLeftLeg": {"rotation": [gal, 0, 0]},
            "frontLeftLeg": {"rotation": [f"-{gal}", 0, 0]},
            "backRightLeg": {"rotation": [f"-{gal}", 0, 0]},
            "body": {"position": [0, f"math.abs(math.sin({DM} * 50)) * 0.8 * {w}", 0]},
            "head": {"rotation": [f"-math.abs(math.sin({DM} * 50)) * 4 * {w}", 0, 0]},
            "tail1": {"rotation": [f"10 * {w}", f"math.sin({DM} * 50) * 14 * {MS}", 0]},
            "tail4": {"rotation": [0, f"math.sin({DM} * 50 - 90) * 16 * {MS}", 0]},
        }},
        # 맞음: 몸을 낮추고 움찔 · 귀를 눕힘 · 갈기가 곤두섬 · 꼬리가 튐
        "hurt": {"loop": True, "bones": {
            "body": {"rotation": [f"-{F} * 9", 0, f"-{F} * 4"], "position": [0, f"-{F} * 0.8", f"{F} * 1"]},
            "head": {"rotation": [f"-{F} * 14", 0, 0]},
            "mane": {"scale": [f"1 + {F} * 0.12", f"1 + {F} * 0.18", 1]},
            "rightEar": {"rotation": [f"-{F} * 40", 0, 0]},
            "leftEar": {"rotation": [f"-{F} * 40", 0, 0]},
            "jaw": {"rotation": [f"{F} * 26", 0, 0]},
            "tail1": {"rotation": [f"-{F} * 20", 0, 0]},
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
            "mane": {"scale": kf([(0, [1, 1, 1]), (0.5, [1.15, 1.3, 1.05]), (0.8, [1.2, 1.35, 1.05])])},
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
            "mane": {"scale": kf([(0, [1.25, 1.35, 1.05]), (0.5, [1, 1, 1])])},
            "head": {"rotation": kf([(0, [20, 0, 0]), (0.5, [0, 0, 0])])},
            "frontRightLeg": {"rotation": kf([(0, [-35, 0, 25]), (0.5, [0, 0, 0])])},
            "frontLeftLeg": {"rotation": kf([(0, [-35, 0, -25]), (0.5, [0, 0, 0])])},
        }},
        # 죽음 (0.8초 · 끝 자세 유지): 하늘로 몸을 일으켜 (갈기가 곤두섬) → 세로로 길게 늘어나며 가늘어져 벼락처럼 솟아 사라짐
        "die": {"animation_length": 0.8, "loop": "hold_on_last_frame", "bones": {
            "body": {"rotation": kf([(0, [0, 0, 0]), (0.2, [-25, 0, 0]), (0.45, [-72, 0, 0])]),
                     "scale": kf([(0, [1, 1, 1]), (0.2, [1.06, 1.06, 1.06]), (0.45, [0.7, 0.7, 1.5]), (0.72, [0.06, 0.06, 2.2]), (0.8, [0.01, 0.01, 0.01])]),
                     "position": kf([(0, [0, 0, 0]), (0.2, [0, -1, 0]), (0.45, [0, 4, 0]), (0.8, [0, 16, 0])])},
            "mane": {"scale": kf([(0, [1, 1, 1]), (0.2, [1.25, 1.4, 1.1]), (0.45, [1.3, 1.5, 1.1])])},
            "head": {"rotation": kf([(0, [0, 0, 0]), (0.2, [-30, 0, 0]), (0.45, [-20, 0, 0])])},
            "jaw": {"rotation": kf([(0, [0, 0, 0]), (0.2, [40, 0, 0]), (0.45, [30, 0, 0])])},
            "frontRightLeg": {"scale": kf([(0, [1, 1, 1]), (0.2, [0.8, 0.6, 0.8]), (0.34, [0.02, 0.02, 0.02])])},
            "frontLeftLeg": {"scale": kf([(0, [1, 1, 1]), (0.2, [0.8, 0.6, 0.8]), (0.34, [0.02, 0.02, 0.02])])},
            "backRightLeg": {"scale": kf([(0, [1, 1, 1]), (0.2, [0.8, 0.6, 0.8]), (0.34, [0.02, 0.02, 0.02])])},
            "backLeftLeg": {"scale": kf([(0, [1, 1, 1]), (0.2, [0.8, 0.6, 0.8]), (0.34, [0.02, 0.02, 0.02])])},
        }},
    }
    return m, anims


# ================================================================= 부유 가오리 (바위 나라 · Lv55 — 무게 없는 곳을 헤엄침)

def float_ray():
    """2026-12-04 다듬기: 상자 19 → 42 · 텍스처 2배 · 뒤로 젖힌 세모 날개 (뿌리가 두껍고 끝으로 갈수록 얇음 · 앞 가장자리 빛줄) · 머리지느러미 (뼈 — 말렸다 펴짐) ·
    등 혹 · 옆눈 · 입 · 배의 아가미 빛 · 사슬에 매단 돌추 · 둘레를 도는 돌과 금빛 알갱이"""
    m = Model("float_ray", 128, px=2)
    top = Mat("#d6cdaa", "skin", noise=4, accent="#b2a67e", seed=1001, spots=1, spot="#f6f2e4", spot_glow=0.0)
    top2 = Mat("#c4b991", "skin", noise=4, accent="#a29672", seed=1008)
    under = Mat("#eeece4", "skin", noise=3, accent="#d6d2c2", seed=1002)
    belly = Mat("#8ff4ff", "flat", noise=3, glow=0.85, edge=1.0, seed=1003, rim="#ffffff", rim_glow=1.0)
    edge = Mat("#b8ae8c", "flat", noise=4, seed=1004, rim="#e8c860", rim_glow=0.4)
    stone = Mat("#a8a090", "stone", noise=5, accent="#7a7262", seed=1005)
    brass = Mat("#e8b84a", "metal", noise=3, seed=1006)
    pebble = Mat("#cfc6a8", "stone", noise=6, accent="#a09878", seed=1007)
    mote = Mat("#ffe08a", "flat", noise=2, glow=1.0, edge=1.0, seed=1040)
    TEAL = (64, 226, 236)
    EYE = (40, 230, 240)
    GILL = (120, 240, 255)

    def lead(w, d):
        """윗면 맨 끝 줄 (앞 가장자리 — 윗면의 마지막 줄이 앞 -z) 을 따라 빛줄"""
        return [("up", x * 0.5, d - 0.5, TEAL, 0.8, 0.5) for x in range(int(w * 2))]

    body = m.bone("body", [0, 14, 0])
    gills = []
    for sx_ in (0.5, 6.5):
        for z in (3, 4, 5, 6, 7):
            gills += [("down", sx_, z, GILL, 0.9, 0.5), ("down", sx_ + 0.5, z, GILL, 0.9, 0.5)]
    body.box([-4, 12, -8], [8, 3, 15], top, faces={"down": under}, decals=gills)
    body.box([-3, 15, -6], [6, 1, 10], top2, decals=[("up", 1, 2, TEAL, 0.8, 0.5), ("up", 1.5, 2.5, TEAL, 0.8, 0.5), ("up", 2, 3, TEAL, 0.8, 0.5),
                                                       ("up", 4.5, 2, TEAL, 0.8, 0.5), ("up", 4, 2.5, TEAL, 0.8, 0.5), ("up", 3.5, 3, TEAL, 0.8, 0.5)])
    body.box([-1.5, 16, -4], [3, 1, 6], top.with_(seed=1009))
    body.box([-3.5, 12.5, -11], [7, 2, 3], top.with_(seed=1010), faces={"down": under},
             decals=[("north", x * 0.5, 1.5, (60, 50, 40), 0, 0.5) for x in range(2, 12)] + [("east", 0.5, 0, EYE, 1.0, 1), ("west", 1.5, 0, EYE, 1.0, 1)])
    body.box([-2.5, 11, -6], [5, 1, 10], belly)
    for sx in (-1, 1):
        hn = m.bone("rightHorn" if sx < 0 else "leftHorn", [3 * sx, 13.5, -11], "body")
        hx = -3.5 if sx < 0 else 2.5
        hn.box([hx, 12.5, -14], [1, 2, 3], top2.with_(seed=1011 + sx))
        hn.box([hx + (1 if sx < 0 else -1), 12.5, -15], [1, 1, 1], top2.with_(seed=1013 + sx))
        nm = "rightWing" if sx < 0 else "leftWing"
        wg = m.bone(nm, [4 * sx, 13.5, 0], "body")
        wg.box([-8 if sx < 0 else 4, 12.5, -7], [4, 2, 13], top.with_(seed=1015 + sx), faces={"down": under.with_(seed=1017 + sx)}, decals=lead(4, 13))
        wg.box([-11 if sx < 0 else 8, 13, -6], [3, 1, 11], top.with_(seed=1019 + sx), faces={"down": under.with_(seed=1021 + sx)}, decals=lead(3, 11))
        tip = m.bone(nm + "Tip", [11 * sx, 13.5, 0], nm)
        tip.box([-15 if sx < 0 else 11, 13, -4], [4, 1, 8], top.with_(seed=1023 + sx), faces={"down": under.with_(seed=1025 + sx)}, decals=lead(4, 8))
        tip.box([-19 if sx < 0 else 15, 13, -2], [4, 1, 5], top2.with_(seed=1027 + sx), faces={"down": under.with_(seed=1029 + sx)}, decals=lead(4, 5))
        tip.box([-22 if sx < 0 else 19, 13, 0], [3, 1, 3], edge.with_(seed=1031 + sx))
    t1 = m.bone("tail1", [0, 13.5, 7], "body")
    t1.box([-1, 12.75, 7], [2, 1, 6], top2.with_(seed=1033))
    t2 = m.bone("tail2", [0, 13.5, 13], "tail1")
    t2.box([-0.5, 13, 13], [1, 1, 9], edge.with_(seed=1034))
    wgt = m.bone("weight", [0, 13.5, 22], "tail2")
    wgt.box([-0.5, 12.5, 22], [1, 2, 1], brass)
    wgt.box([-1.5, 11.5, 23], [3, 3, 3], stone, decals=[("north", 1, 1, "#e8b84a"), ("south", 1, 1, "#e8b84a")])
    wgt.box([-2, 12, 23.5], [4, 1, 2], brass.with_(seed=1035))
    wgt.box([-0.5, 10.5, 24], [1, 1, 1], stone.with_(seed=1036))
    # 둘레를 도는 돌 · 금빛 알갱이 (무게 없는 곳)
    orb = m.bone("orbit", [0, 13, 0], "body")
    for (x, y, z, s_, mt) in ((-13, 17, 6, 2, pebble), (11, 9, -8, 2, pebble), (2, 19, 12, 1, pebble), (-8, 8, -12, 1, pebble), (14, 18, 4, 1, pebble),
                              (-4, 20, -6, 1, pebble), (8, 19, 9, 1, mote), (-15, 10, -3, 1, mote)):
        orb.box([x, y, z], [s_, s_, s_], mt.with_(seed=1037 + x + z))

    flap = f"math.sin({LT} * 120)"
    F = FLINCH
    anims = {
        "idle": {"loop": True, "bones": {
            "body": {"position": [0, f"math.sin({LT} * 60) * 1.2", 0], "rotation": [f"math.sin({LT} * 60 - 60) * 3", 0, f"math.sin({LT} * 37) * 2"]},
            "rightWing": {"rotation": [0, 0, f"{flap} * 14"]},
            "leftWing": {"rotation": [0, 0, f"-{flap} * 14"]},
            "rightWingTip": {"rotation": [0, 0, f"math.sin({LT} * 120 - 50) * 18"]},
            "leftWingTip": {"rotation": [0, 0, f"-math.sin({LT} * 120 - 50) * 18"]},
            "rightHorn": {"rotation": [f"math.sin({LT} * 90) * 10", f"math.sin({LT} * 90) * 8", 0]},
            "leftHorn": {"rotation": [f"math.sin({LT} * 90 + 40) * 10", f"-math.sin({LT} * 90 + 40) * 8", 0]},
            "tail1": {"rotation": [f"math.sin({LT} * 80) * 6", f"math.sin({LT} * 50) * 10", 0]},
            "tail2": {"rotation": [f"math.sin({LT} * 80 - 50) * 8", f"math.sin({LT} * 50 - 40) * 12", 0]},
            "weight": {"rotation": [f"math.sin({LT} * 80 - 100) * 10", 0, 0]},
            "orbit": {"rotation": [0, f"{LT} * 40", 0]},
        }},
        "walk": {"loop": True, "bones": {
            "body": {"rotation": [f"6 * {walk_amt()}", 0, 0]},
            "rightWing": {"rotation": [0, 0, f"math.sin({DM} * 40) * 14 * {MS}"]},
            "leftWing": {"rotation": [0, 0, f"-math.sin({DM} * 40) * 14 * {MS}"]},
        }},
        # 맞음: 몸이 아래로 툭 떨어졌다 돌아오고 날개 끝이 위로 젖혀짐 · 꼬리가 휘청
        "hurt": {"loop": True, "bones": {
            "body": {"rotation": [f"-{F} * 10", 0, f"{F} * 6"], "position": [0, f"-{F} * 1.6", f"{F} * 0.8"]},
            "rightWing": {"rotation": [0, 0, f"{F} * 22"]},
            "leftWing": {"rotation": [0, 0, f"-{F} * 22"]},
            "rightWingTip": {"rotation": [0, 0, f"{F} * 18"]},
            "leftWingTip": {"rotation": [0, 0, f"-{F} * 18"]},
            "tail1": {"rotation": [f"-{F} * 25", 0, 0]},
            "rightHorn": {"rotation": [f"-{F} * 30", 0, 0]},
            "leftHorn": {"rotation": [f"-{F} * 30", 0, 0]},
        }},
        # 꼬리 추 내리치기: 꼬리를 등 위로 휘어 올렸다가 (0.25) 앞으로 (0.45 = windup 9틱)
        "attack": {"animation_length": 0.7, "bones": {
            "tail1": {"rotation": kf([(0, [0, 0, 0]), (0.25, [-70, 0, 0]), (0.45, [-120, 0, 0]), (0.7, [0, 0, 0])])},
            "tail2": {"rotation": kf([(0, [0, 0, 0]), (0.25, [-50, 0, 0]), (0.45, [-60, 0, 0]), (0.7, [0, 0, 0])])},
            "body": {"rotation": kf([(0, [0, 0, 0]), (0.25, [-12, 0, 0]), (0.45, [16, 0, 0]), (0.7, [0, 0, 0])])},
            "rightWing": {"rotation": kf([(0, [0, 0, 0]), (0.25, [0, 0, 25]), (0.45, [0, 0, -15]), (0.7, [0, 0, 0])])},
            "leftWing": {"rotation": kf([(0, [0, 0, 0]), (0.25, [0, 0, -25]), (0.45, [0, 0, 15]), (0.7, [0, 0, 0])])},
        }},
        # 무게 없는 거품 (모으기 18틱 = 0.9초 — 그때 쏨): 날개를 아래로 감싸 배의 빛이 커짐 → 펼치며 내뿜음 · 머리지느러미를 앞으로
        "bubble": {"animation_length": 1.2, "bones": {
            "rightWing": {"rotation": kf([(0, [0, 0, 0]), (0.7, [0, 0, -40]), (0.9, [0, 0, 30]), (1.2, [0, 0, 0])])},
            "leftWing": {"rotation": kf([(0, [0, 0, 0]), (0.7, [0, 0, 40]), (0.9, [0, 0, -30]), (1.2, [0, 0, 0])])},
            "rightWingTip": {"rotation": kf([(0, [0, 0, 0]), (0.7, [0, 0, -30]), (0.9, [0, 0, 20]), (1.2, [0, 0, 0])])},
            "leftWingTip": {"rotation": kf([(0, [0, 0, 0]), (0.7, [0, 0, 30]), (0.9, [0, 0, -20]), (1.2, [0, 0, 0])])},
            "rightHorn": {"rotation": kf([(0, [0, 0, 0]), (0.7, [20, 30, 0]), (0.9, [-10, -10, 0]), (1.2, [0, 0, 0])])},
            "leftHorn": {"rotation": kf([(0, [0, 0, 0]), (0.7, [20, -30, 0]), (0.9, [-10, 10, 0]), (1.2, [0, 0, 0])])},
            "body": {"position": kf([(0, [0, 0, 0]), (0.7, [0, 3, 0]), (0.9, [0, 1, 0]), (1.2, [0, 0, 0])]),
                     "rotation": kf([(0, [0, 0, 0]), (0.7, [-14, 0, 0]), (0.9, [6, 0, 0]), (1.2, [0, 0, 0])])},
        }},
        # 죽음 (0.9초 · 끝 자세 유지): 무게를 되찾아 — 날개가 축 처지고 머리부터 기울어 땅으로 떨어짐 · 둘레의 돌도 떨어짐
        "die": {"animation_length": 0.9, "loop": "hold_on_last_frame", "bones": {
            "body": {"rotation": kf([(0, [0, 0, 0]), (0.15, [-14, 0, 8]), (0.6, [22, 0, -10]), (0.75, [6, 0, -4]), (0.9, [8, 0, -5])]),
                     "position": kf([(0, [0, 0, 0]), (0.15, [0, 1.5, 0]), (0.6, [0, -11.5, 0]), (0.72, [0, -10.2, 0]), (0.9, [0, -11, 0])])},
            "rightWing": {"rotation": kf([(0, [0, 0, 0]), (0.15, [0, 0, 26]), (0.55, [0, 0, -30]), (0.7, [0, 0, 6]), (0.9, [0, 0, 2])])},
            "leftWing": {"rotation": kf([(0, [0, 0, 0]), (0.15, [0, 0, -26]), (0.55, [0, 0, 30]), (0.7, [0, 0, -6]), (0.9, [0, 0, -2])])},
            "rightWingTip": {"rotation": kf([(0, [0, 0, 0]), (0.15, [0, 0, 20]), (0.55, [0, 0, -24]), (0.7, [0, 0, 8]), (0.9, [0, 0, 4])])},
            "leftWingTip": {"rotation": kf([(0, [0, 0, 0]), (0.15, [0, 0, -20]), (0.55, [0, 0, 24]), (0.7, [0, 0, -8]), (0.9, [0, 0, -4])])},
            "tail1": {"rotation": kf([(0, [0, 0, 0]), (0.15, [-30, 0, 0]), (0.6, [20, 0, 0]), (0.9, [8, 12, 0])])},
            "tail2": {"rotation": kf([(0, [0, 0, 0]), (0.6, [12, 0, 0]), (0.9, [4, 10, 0])])},
            "rightHorn": {"rotation": kf([(0, [0, 0, 0]), (0.15, [-30, 0, 0]), (0.6, [24, 0, 0])])},
            "leftHorn": {"rotation": kf([(0, [0, 0, 0]), (0.15, [-30, 0, 0]), (0.6, [24, 0, 0])])},
            "orbit": {"position": kf([(0, [0, 0, 0]), (0.2, [0, 1, 0]), (0.6, [0, -4, 0])]), "scale": kf([(0, [1, 1, 1]), (0.4, [0.9, 0.9, 0.9]), (0.65, [0.02, 0.02, 0.02])])},
        }},
    }
    return m, anims


# ================================================================= 바실리스크 (바위 나라 · Lv56 — 보는 것을 굳히는 도마뱀 왕)

def basilisk():
    """2026-12-04 다듬기: 상자 36 → 66 · 텍스처 2배 · 넓은 어깨 · 목 · 돌 가시 세 줄 · 무거운 눈두덩 밑에 빛나는 눈알 · 왕관 볏 · 송곳니 · 팔꿈치가 꺾인 다리와 발톱 셋 ·
    꼬리 넷 마디 + 돌 곤봉"""
    m = Model("basilisk", px=2)
    sc = Mat("#c8a45c", "scales", noise=5, accent="#8e6a34", seed=1101)
    band = Mat("#7a5630", "scales", noise=4, accent="#4e3418", seed=1102)
    belly = Mat("#ead8a8", "chitin", noise=3, band=2, seed=1103)
    crest = Mat("#bab2a2", "stone", noise=4, accent="#7c7466", seed=1104)
    gold = Mat("#f0c850", "metal", noise=3, seed=1105)
    spike = Mat("#9a958a", "stone", noise=4, accent="#6c675e", seed=1106)
    mouth = Mat("#7a2a20", "flat", noise=3, seed=1107)
    tongue = Mat("#d0404a", "flat", noise=2, seed=1108)
    claw = Mat("#efe6cc", "bone", noise=3, edge=0.9, seed=1109)
    fang = Mat("#fbf8ee", "flat", noise=2, seed=1110)
    eye = Mat("#ffc43c", "flat", noise=2, edge=1.0, glow=1.0, seed=1124)
    EYE = (255, 196, 60)
    DARK = "#4e3418"

    body = m.bone("body", [0, 7, 0])
    body.box([-4, 4, -8], [8, 5, 16], sc, faces={"down": belly}, decals=[("up", x * 0.5, y + 0.5, DARK, 0, 0.5) for y in range(1, 16, 4) for x in range(16)])
    body.box([-4.5, 4.5, -9], [9, 4, 4], sc.with_(seed=1111), faces={"down": belly})
    body.box([-4.5, 4.5, 5], [9, 4, 4], sc.with_(seed=1112), faces={"down": belly})
    for i, z in enumerate((-6, -2, 2, 6)):
        body.box([-0.5, 9, z], [1, 3 if i % 2 == 0 else 2, 2], spike.with_(seed=1113 + i))
    for i, z in enumerate((-5, -1, 3)):
        body.box([-2.5, 9, z], [1, 2, 1], spike.with_(seed=1117 + i))
        body.box([1.5, 9, z], [1, 2, 1], spike.with_(seed=1120 + i))
    body.box([-3, 5, -11], [6, 4, 3], sc.with_(seed=1123), faces={"down": belly})
    head = m.bone("head", [0, 8, -11], "body")
    head.box([-3.5, 5.5, -15], [7, 4, 5], sc.with_(seed=1115), decals=[
        ("east", 0.5, 1, EYE, 1.0, 1), ("east", 1.5, 1, EYE, 1.0, 1), ("west", 3, 1, EYE, 1.0, 1), ("west", 4, 1, EYE, 1.0, 1),
        ("north", 0, 1, (40, 24, 8), 0, 0.5), ("north", 6.5, 1, (40, 24, 8), 0, 0.5)])
    head.box([-2.5, 5.5, -18], [5, 3, 3], sc.with_(seed=1116), decals=[("up", 1, 0.5, "#3a2a14", 0, 0.5), ("up", 3.5, 0.5, "#3a2a14", 0, 0.5)])
    head.box([-4, 9, -15], [2, 1, 3], crest.with_(seed=1125))
    head.box([2, 9, -15], [2, 1, 3], crest.with_(seed=1126))
    # 무거운 눈두덩 밑 양옆으로 튀어나온 빛나는 눈알 (어느 쪽에서도 보임 — 석화 시선의 신호)
    for sx in (-1, 1):
        head.box([-4 if sx < 0 else 3, 8, -14.5], [1, 1, 2], eye)
    cr = m.bone("crest", [0, 9.5, -12], "head")
    cr.box([-0.5, 9.5, -15], [1, 4, 6], crest, decals=[("up", 0, 0, "#f0c850", 0.8), ("up", 0, 2, "#f0c850", 0.8), ("up", 0, 4, "#f0c850", 0.8)])
    for sx in (-1, 1):
        cr.box([-3 if sx < 0 else 2, 9.5, -14], [1, 3, 2], crest.with_(seed=1127 + sx), decals=[("up", 0, 0, "#f0c850", 0.7, 1)])
        cr.box([-2 if sx < 0 else 1, 9.5, -11], [1, 2, 2], crest.with_(seed=1129 + sx))
        cr.box([-4 if sx < 0 else 3, 9, -12], [1, 2, 2], gold.with_(seed=1131 + sx))
    cr.box([-1.5, 9.5, -15.5], [3, 1, 1], gold)
    jaw = m.bone("jaw", [0, 6, -14], "head")
    jaw.box([-2.5, 4.5, -18], [5, 1, 4], sc.with_(base="#b8944c", seed=1133), faces={"up": mouth})
    jaw.box([-2, 5.25, -17.75], [1, 1, 1], fang)
    jaw.box([1, 5.25, -17.75], [1, 1, 1], fang.with_(seed=1134))
    tg = m.bone("tongue", [0, 6, -17], "jaw")
    tg.box([-0.5, 5.5, -21], [1, 1, 4], tongue)
    tg.box([-1.5, 5.5, -22], [1, 1, 1], tongue.with_(seed=1135))
    tg.box([0.5, 5.5, -22], [1, 1, 1], tongue.with_(seed=1136))
    for name, px_, pz in (("frontRightLeg", -4, -5.5), ("frontLeftLeg", 4, -5.5), ("backRightLeg", -4, 5.5), ("backLeftLeg", 4, 5.5)):
        sx = -1 if px_ < 0 else 1
        lg = m.bone(name, [px_, 6, pz])
        ux = px_ - 3 if sx < 0 else px_
        lg.box([ux, 5, pz - 1], [3, 2, 2], sc.with_(seed=1137 + int(pz) + sx))
        lx = px_ - 3.5 if sx < 0 else px_ + 1.5
        lg.box([lx, 1, pz - 1.5], [2, 4, 3], band.with_(seed=1139 + int(pz) + sx))
        lg.box([lx - 0.5, 0, pz - 2.5], [3, 1, 3], sc.with_(base="#a8844a", seed=1141 + int(pz) + sx))
        for cx in (lx - 0.5, lx + 0.5, lx + 1.5):
            lg.box([cx, 0, pz - 3.5], [1, 1, 1], claw)
    t1 = m.bone("tail1", [0, 7, 9], "body")
    t1.box([-3, 4.5, 9], [6, 4, 5], sc.with_(seed=1143), faces={"down": belly})
    t1.box([-0.5, 8.5, 10], [1, 2, 2], spike.with_(seed=1144))
    t2 = m.bone("tail2", [0, 7, 14], "tail1")
    t2.box([-2.5, 5, 14], [5, 3, 6], band.with_(seed=1145), faces={"down": belly})
    t2.box([-0.5, 8, 15], [1, 2, 2], spike.with_(seed=1146))
    t3 = m.bone("tail3", [0, 7, 20], "tail2")
    t3.box([-1.5, 5.5, 20], [3, 2, 6], sc.with_(seed=1147))
    t3.box([-0.5, 7.5, 21], [1, 1, 2], spike.with_(seed=1148))
    t4 = m.bone("tail4", [0, 7, 26], "tail3")
    t4.box([-1, 5.5, 26], [2, 2, 3], band.with_(seed=1149))
    t4.box([-1.5, 5, 28.5], [3, 3, 2], spike.with_(seed=1150))
    t4.box([-0.5, 8, 29], [1, 1, 1], spike.with_(seed=1151))
    t4.box([-2.5, 6, 29], [1, 1, 1], spike.with_(seed=1152))
    t4.box([1.5, 6, 29], [1, 1, 1], spike.with_(seed=1153))

    w = walk_amt()
    F = FLINCH
    anims = {
        "idle": {"loop": True, "bones": {
            "body": {"position": [0, f"math.sin({LT} * 80) * 0.25", 0], "scale": [f"1 + math.sin({LT} * 80) * 0.02", f"1 + math.sin({LT} * 80) * 0.025", 1]},
            "head": {"rotation": [f"{LOOK_X} * 0.5", f"{LOOK_Y} * 0.6 + math.sin({LT} * 40) * 6", 0]},
            "tongue": {"scale": [1, 1, f"math.max(0.05, math.sin({LT} * 300) * (math.sin({LT} * 37) > 0.6 ? 1 : 0))"]},
            "tail1": {"rotation": [0, f"math.sin({LT} * 40) * 8", 0]},
            "tail2": {"rotation": [0, f"math.sin({LT} * 40 - 40) * 10", 0]},
            "tail3": {"rotation": [0, f"math.sin({LT} * 40 - 80) * 12", 0]},
            "tail4": {"rotation": [0, f"math.sin({LT} * 40 - 120) * 12", 0]},
        }},
        # 도마뱀 걸음: 몸이 좌우로 꿈틀 · 대각선 다리 · 꼬리가 반대로 물결
        "walk": {"loop": True, "bones": {
            "body": {"rotation": [0, f"math.sin({DM} * 45) * 10 * {w}", 0]},
            "head": {"rotation": [0, f"-math.sin({DM} * 45) * 8 * {w}", 0]},
            "frontRightLeg": {"rotation": [f"math.cos({DM} * 45) * 35 * {MS}", 0, 0]},
            "backLeftLeg": {"rotation": [f"math.cos({DM} * 45) * 35 * {MS}", 0, 0]},
            "frontLeftLeg": {"rotation": [f"-math.cos({DM} * 45) * 35 * {MS}", 0, 0]},
            "backRightLeg": {"rotation": [f"-math.cos({DM} * 45) * 35 * {MS}", 0, 0]},
            "tail1": {"rotation": [0, f"-math.sin({DM} * 45) * 14 * {w}", 0]},
            "tail2": {"rotation": [0, f"-math.sin({DM} * 45 - 40) * 14 * {w}", 0]},
            "tail3": {"rotation": [0, f"-math.sin({DM} * 45 - 80) * 12 * {w}", 0]},
            "tail4": {"rotation": [0, f"-math.sin({DM} * 45 - 120) * 12 * {w}", 0]},
        }},
        # 맞음: 머리를 쳐들며 움찔 · 볏이 눕고 입이 벌어짐 · 꼬리가 휘청
        "hurt": {"loop": True, "bones": {
            "body": {"rotation": [f"-{F} * 7", f"{F} * 6", 0], "position": [0, 0, f"{F} * 1.2"]},
            "head": {"rotation": [f"-{F} * 18", 0, f"{F} * 8"]},
            "crest": {"scale": [1, f"1 - {F} * 0.25", 1]},
            "jaw": {"rotation": [f"{F} * 28", 0, 0]},
            "tail1": {"rotation": [0, f"-{F} * 16", 0]},
            "tail2": {"rotation": [0, f"-{F} * 14", 0]},
        }},
        # 물기: 고개를 뒤로 (0.3) → 앞으로 덥석 (0.55 = windup 11틱)
        "attack": {"animation_length": 0.8, "bones": {
            "head": {"rotation": kf([(0, [0, 0, 0]), (0.3, [-28, 0, 0]), (0.55, [16, 0, 0]), (0.8, [0, 0, 0])])},
            "jaw": {"rotation": kf([(0, [0, 0, 0]), (0.3, [45, 0, 0]), (0.53, [40, 0, 0]), (0.56, [0, 0, 0])])},
            "body": {"rotation": kf([(0, [0, 0, 0]), (0.3, [-10, 0, 0]), (0.55, [6, 0, 0]), (0.8, [0, 0, 0])]),
                     "position": kf([(0, [0, 0, 0]), (0.3, [0, 0, 1.5]), (0.55, [0, 0, -2.5]), (0.8, [0, 0, 0])])},
            "tail1": {"rotation": kf([(0, [0, 0, 0]), (0.3, [0, 14, 0]), (0.55, [0, -10, 0]), (0.8, [0, 0, 0])])},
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
        # 죽음 (0.85초 · 끝 자세 유지): 머리를 쳐들고 몸부림 → 배를 깔고 털썩 · 다리가 옆으로 벌어지고 머리가 옆으로 떨굼 · 볏이 눕고 꼬리가 늘어짐
        "die": {"animation_length": 0.85, "loop": "hold_on_last_frame", "bones": {
            "body": {"rotation": kf([(0, [0, 0, 0]), (0.15, [-18, 0, 0]), (0.5, [4, 0, 10]), (0.62, [2, 0, 7]), (0.75, [3, 0, 8])]),
                     "position": kf([(0, [0, 0, 0]), (0.15, [0, 1.5, 0]), (0.5, [0, -2.6, 0]), (0.62, [0, -2.1, 0]), (0.75, [0, -2.3, 0])])},
            "head": {"rotation": kf([(0, [0, 0, 0]), (0.15, [-32, 0, 0]), (0.5, [14, 18, -20]), (0.75, [11, 16, -16])])},
            "jaw": {"rotation": kf([(0, [0, 0, 0]), (0.15, [38, 0, 0]), (0.5, [22, 0, 0]), (0.75, [18, 0, 0])])},
            "crest": {"scale": kf([(0, [1, 1, 1]), (0.15, [1.3, 1.45, 1.1]), (0.5, [0.95, 0.7, 1]), (0.75, [0.95, 0.75, 1])])},
            "frontRightLeg": {"rotation": kf([(0, [0, 0, 0]), (0.15, [-30, 0, 0]), (0.5, [-20, 0, -55]), (0.75, [-15, 0, -50])]),
                              "position": kf([(0, [0, 0, 0]), (0.5, [0, -1.6, 0])])},
            "frontLeftLeg": {"rotation": kf([(0, [0, 0, 0]), (0.15, [-30, 0, 0]), (0.5, [-20, 0, 55]), (0.75, [-15, 0, 50])]),
                             "position": kf([(0, [0, 0, 0]), (0.5, [0, -1.6, 0])])},
            "backRightLeg": {"rotation": kf([(0, [0, 0, 0]), (0.5, [20, 0, -50]), (0.75, [16, 0, -46])]), "position": kf([(0, [0, 0, 0]), (0.5, [0, -1.6, 0])])},
            "backLeftLeg": {"rotation": kf([(0, [0, 0, 0]), (0.5, [20, 0, 50]), (0.75, [16, 0, 46])]), "position": kf([(0, [0, 0, 0]), (0.5, [0, -1.6, 0])])},
            "tail1": {"rotation": kf([(0, [0, 0, 0]), (0.15, [0, -18, 0]), (0.5, [6, 14, 0]), (0.75, [5, 12, 0])])},
            "tail2": {"rotation": kf([(0, [0, 0, 0]), (0.15, [0, -14, 0]), (0.5, [4, 12, 0])])},
            "tail3": {"rotation": kf([(0, [0, 0, 0]), (0.5, [2, 10, 0])])},
            "tongue": {"scale": kf([(0, [1, 1, 1]), (0.5, [1, 1, 1.2])])},
        }},
    }
    return m, anims


# ================================================================= 분동 골렘 (바위 나라 · Lv58 — 걸어 나온 큰 저울의 추)

def weight_golem():
    """2026-12-04 다듬기: 상자 38 → 66 · 텍스처 2배 · 모서리를 깎은 추 (테두리 띠) · 새긴 눈금 · 등의 큰 원판 추 · 어깨의 저울 접시 · 머리 위 고리 손잡이 ·
    심장 룬의 금 틀 · 주먹 추의 고리"""
    m = Model("weight_golem", px=2)
    sand = Mat("#d6c391", "plates", noise=5, accent="#a8925c", band=4, seed=1201, spots=1, spot="#ffd45a", spot_glow=0.7)
    calcite = Mat("#e6e4dc", "stone", noise=4, accent="#bcb8aa", seed=1202)
    gold = Mat("#e8b84a", "metal", noise=3, seed=1203)
    gold2 = Mat("#d4a23a", "metal", noise=3, seed=1208)
    lapis = Mat("#2e4fa8", "flat", noise=3, seed=1204, rim="#6ea8ff", rim_glow=0.5)
    iron = Mat("#4a4a52", "metal", noise=3, seed=1205)
    rune = Mat("#ffd45a", "flat", noise=2, glow=1.0, edge=1.0, seed=1206)
    dark = Mat("#3a3428", "flat", noise=3, seed=1207)
    GLOW = (255, 214, 90)
    MARK = "#8a6420"

    def marks(face, w, y, step=1.5):
        """추에 새긴 눈금 (어두운 금빛 짧은 줄)"""
        return [(face, x, y, MARK, 0, 0.5) for x in [i * step + 0.5 for i in range(int((w - 0.5) / step))]] + \
            [(face, x, y + 0.5, MARK, 0, 0.5) for x in [i * step + 0.5 for i in range(int((w - 0.5) / step))]]

    # 다리 (쌓인 추 — 깎은 테두리 띠)
    for sx in (-1, 1):
        lg = m.bone("rightLeg" if sx < 0 else "leftLeg", [4 * sx, 8, 0])
        lx = -7 if sx < 0 else 1
        lg.box([lx, 0, -3], [6, 3, 6], gold.with_(seed=1210 + sx), decals=marks("north", 6, 1))
        lg.box([lx - 0.5, 1, -3.5], [7, 1, 7], gold2.with_(seed=1212 + sx))
        lg.box([lx + 0.5, 3, -2.5], [5, 2, 5], sand.with_(seed=1214 + sx))
        lg.box([lx + 1, 5, -2], [4, 3, 4], calcite.with_(seed=1216 + sx))
    body = m.bone("body", [0, 12, 0])
    body.box([-7, 8, -5], [14, 3, 10], gold, decals=marks("north", 14, 1, 2.0))
    body.box([-7.5, 9, -5.5], [15, 1, 11], gold2)
    body.box([-6, 11, -4.5], [12, 7, 9], sand, decals=[("north", 5, 2, GLOW, 1.0), ("north", 6, 2, GLOW, 1.0), ("north", 4, 4, GLOW, 1.0), ("north", 7, 4, GLOW, 1.0)])
    body.box([-4, 12, -5], [8, 5, 1], lapis)
    body.box([-5, 18, -4], [10, 2, 8], calcite)
    body.box([-3.5, 20, -3], [7, 1, 6], gold.with_(seed=1220))
    body.box([-5, 11, 4.5], [10, 7, 1], gold.with_(seed=1221), decals=[("south", 4.5, 3, GLOW, 0.9, 1), ("south", 2, 1, MARK, 0, 0.5), ("south", 7.5, 1, MARK, 0, 0.5),
                                                                     ("south", 2, 5.5, MARK, 0, 0.5), ("south", 7.5, 5.5, MARK, 0, 0.5)])
    body.box([-3, 12.5, 5.5], [6, 4, 1], gold2.with_(seed=1222))
    # 심장 룬 + 금 틀 (네 쪽)
    core = m.bone("core", [0, 14.5, -5], "body")
    core.box([-1.5, 13, -5.5], [3, 3, 1], rune)
    body.box([-2.5, 16, -5.75], [5, 1, 1], gold.with_(seed=1223))
    body.box([-2.5, 12, -5.75], [5, 1, 1], gold.with_(seed=1224))
    body.box([-2.5, 13, -5.75], [1, 3, 1], gold.with_(seed=1225))
    body.box([1.5, 13, -5.75], [1, 3, 1], gold.with_(seed=1226))
    head = m.bone("head", [0, 21, 0], "body")
    head.box([-3, 21, -3], [6, 4, 6], sand.with_(seed=1227), decals=[("north", 1, 1, GLOW, 1.0), ("north", 2, 1, GLOW, 1.0), ("north", 3, 1, GLOW, 1.0),
                                                                   ("north", 4, 1, GLOW, 1.0)])
    head.box([-3.5, 22, -3.5], [7, 1, 7], gold2.with_(seed=1228))
    head.box([-2, 25, -2], [4, 1, 4], gold.with_(seed=1229))
    head.box([-2, 26, -0.5], [1, 2, 1], iron)
    head.box([1, 26, -0.5], [1, 2, 1], iron.with_(seed=1230))
    head.box([-2, 28, -0.5], [4, 1, 1], iron.with_(seed=1231))
    for sx in (-1, 1):
        nm = "rightArm" if sx < 0 else "leftArm"
        a = m.bone(nm, [7.5 * sx, 18, 0], "body")
        sx0 = -10 if sx < 0 else 7
        a.box([sx0, 16, -2.5], [3, 4, 5], gold.with_(seed=1232 + sx))
        # 어깨의 저울 접시 (금 · 가운데 낮게)
        a.box([sx0 - 1, 20, -3], [5, 1, 6], gold2.with_(seed=1234 + sx))
        a.box([sx0, 21, -3], [3, 1, 1], gold.with_(seed=1236 + sx))
        a.box([sx0, 21, 2], [3, 1, 1], gold.with_(seed=1238 + sx))
        cx = -9 if sx < 0 else 8
        for i, y in enumerate((14, 12, 10)):
            a.box([cx - 0.5, y, -0.5], [1, 2, 1], iron.with_(seed=1240 + i + sx))
            a.box([cx - 1, y - 0.5, -1], [2, 1, 2], iron.with_(seed=1243 + i + sx))
        fist = m.bone(nm.replace("Arm", "Fist"), [cx, 9, 0], nm)
        fx = cx - 3
        fist.box([fx, 3, -3], [6, 6, 6], sand.with_(seed=1246 + sx), decals=[("north", 2, 2, GLOW, 0.9), ("north", 3, 2, GLOW, 0.9),
                                                                          ("north", 2, 3, GLOW, 0.9), ("north", 3, 3, GLOW, 0.9)])
        fist.box([fx - 0.5, 5, -3.5], [7, 2, 7], gold.with_(seed=1248 + sx), decals=marks("north", 7, 0.5))
        fist.box([fx + 1, 9, -1], [4, 1, 2], iron.with_(seed=1250 + sx))
        fist.box([fx + 0.5, 2, -2.5], [5, 1, 5], lapis.with_(seed=1252 + sx))
        fist.box([fx + 1.5, 1, -1.5], [3, 1, 3], gold2.with_(seed=1254 + sx))

    w = walk_amt()
    F = FLINCH
    anims = {
        "idle": {"loop": True, "bones": {
            "body": {"rotation": [0, 0, f"math.sin({LT} * 40) * 1.5"], "position": [0, f"math.sin({LT} * 80) * 0.2", 0],
                     "scale": [f"1 + math.sin({LT} * 80) * 0.008", f"1 + math.sin({LT} * 80) * 0.012", 1]},
            "head": {"rotation": [f"{LOOK_X} * 0.4", f"{LOOK_Y} * 0.5", 0]},
            "rightArm": {"rotation": [f"math.sin({LT} * 60) * 5", 0, 0]},
            "leftArm": {"rotation": [f"math.sin({LT} * 60 + 120) * 5", 0, 0]},
            "rightFist": {"rotation": [f"math.sin({LT} * 60 - 40) * 4", 0, 0]},
            "leftFist": {"rotation": [f"math.sin({LT} * 60 + 80) * 4", 0, 0]},
            "core": {"scale": [f"1 + math.sin({LT} * 160) * 0.12", f"1 + math.sin({LT} * 160) * 0.12", 1]},
        }},
        # 쿵쿵 걸음: 다리를 짧게 · 몸이 좌우로 · 추가 늦게 흔들림
        "walk": {"loop": True, "bones": {
            "rightLeg": {"rotation": [f"math.cos({DM} * 40) * 26 * {MS}", 0, 0]},
            "leftLeg": {"rotation": [f"-math.cos({DM} * 40) * 26 * {MS}", 0, 0]},
            "body": {"rotation": [0, 0, f"math.sin({DM} * 40) * 5 * {w}"], "position": [0, f"-math.abs(math.cos({DM} * 40)) * 0.8 * {w}", 0]},
            "rightArm": {"rotation": [f"-math.cos({DM} * 40) * 18 * {MS}", 0, 0]},
            "leftArm": {"rotation": [f"math.cos({DM} * 40) * 18 * {MS}", 0, 0]},
            "rightFist": {"rotation": [f"-math.cos({DM} * 40 - 60) * 12 * {MS}", 0, 0]},
            "leftFist": {"rotation": [f"math.cos({DM} * 40 - 60) * 12 * {MS}", 0, 0]},
        }},
        # 맞음: 몸이 뒤로 휘청 · 추가 흔들림 · 심장 룬이 번쩍
        "hurt": {"loop": True, "bones": {
            "body": {"rotation": [f"-{F} * 7", 0, f"{F} * 4"], "position": [0, 0, f"{F} * 0.8"]},
            "head": {"rotation": [f"-{F} * 12", 0, f"-{F} * 6"]},
            "rightArm": {"rotation": [f"-{F} * 14", 0, f"{F} * 10"]},
            "leftArm": {"rotation": [f"-{F} * 14", 0, f"-{F} * 10"]},
            "rightFist": {"rotation": [f"{F} * 18", 0, 0]},
            "leftFist": {"rotation": [f"{F} * 18", 0, 0]},
            "core": {"scale": [f"1 + {F} * 0.5", f"1 + {F} * 0.5", 1]},
        }},
        # 두 추 내려찍기: 높이 들었다가 (0.55) 쾅 (0.8 = windup 16틱)
        "attack": {"animation_length": 1.1, "bones": {
            "rightArm": {"rotation": kf([(0, [0, 0, 0]), (0.55, [-150, 0, 10]), (0.8, [-40, 0, 0]), (1.1, [0, 0, 0])])},
            "leftArm": {"rotation": kf([(0, [0, 0, 0]), (0.55, [-150, 0, -10]), (0.8, [-40, 0, 0]), (1.1, [0, 0, 0])])},
            "rightFist": {"rotation": kf([(0, [0, 0, 0]), (0.55, [-20, 0, 0]), (0.8, [25, 0, 0]), (1.1, [0, 0, 0])])},
            "leftFist": {"rotation": kf([(0, [0, 0, 0]), (0.55, [-20, 0, 0]), (0.8, [25, 0, 0]), (1.1, [0, 0, 0])])},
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
        # 죽음 (0.9초 · 끝 자세 유지): 심장 룬이 번쩍였다가 꺼지며 무너짐 — 몸이 주저앉아 앞으로 기울고 머리 추가 굴러떨어지듯 · 팔이 땅으로
        "die": {"animation_length": 0.9, "loop": "hold_on_last_frame", "bones": {
            "body": {"rotation": kf([(0, [0, 0, 0]), (0.2, [-8, 0, 0]), (0.55, [18, 0, 6]), (0.68, [13, 0, 4]), (0.8, [15, 0, 5])]),
                     "position": kf([(0, [0, 0, 0]), (0.2, [0, 1, 0]), (0.55, [0, -5.2, -1]), (0.68, [0, -4.6, -1]), (0.8, [0, -4.9, -1])])},
            "head": {"rotation": kf([(0, [0, 0, 0]), (0.2, [-16, 0, 0]), (0.55, [38, 0, -24]), (0.8, [32, 0, -20])]),
                     "position": kf([(0, [0, 0, 0]), (0.55, [0, -1.8, -2]), (0.8, [0, -2, -2.2])])},
            "rightArm": {"rotation": kf([(0, [0, 0, 0]), (0.2, [-30, 0, 10]), (0.55, [-50, 0, 12]), (0.68, [-44, 0, 10]), (0.8, [-46, 0, 11])])},
            "leftArm": {"rotation": kf([(0, [0, 0, 0]), (0.2, [-30, 0, -10]), (0.55, [-50, 0, -12]), (0.68, [-44, 0, -10]), (0.8, [-46, 0, -11])])},
            "rightFist": {"rotation": kf([(0, [0, 0, 0]), (0.55, [32, 0, 0])])},
            "leftFist": {"rotation": kf([(0, [0, 0, 0]), (0.55, [32, 0, 0])])},
            "rightLeg": {"rotation": kf([(0, [0, 0, 0]), (0.55, [8, 0, -12])])},
            "leftLeg": {"rotation": kf([(0, [0, 0, 0]), (0.55, [8, 0, 12])])},
            "core": {"scale": kf([(0, [1, 1, 1]), (0.2, [1.7, 1.7, 1.4]), (0.55, [0.08, 0.08, 0.08])])},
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
