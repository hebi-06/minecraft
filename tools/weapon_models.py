#!/usr/bin/env python3
"""무기 3D 모델: 애드온 (베드락) 디자인 31종 + 12단계 새 무기 디자인 20종 (tools/weapon_art_more.py) → 자바 아이템 모델.
0.12.7: 디자인마다 사용자 리워크 (자바 모델 — tools/weapon_art/<디자인>.java.json, tools/weapon_pack_import.py) 가 있으면 그것을 씀
(geo_tex.load_java — 손 자세 · 뼈대는 .geo.json 그대로). 그때는 텍스처를 그대로 (반투명 · 발광 맥동 프레임 + .png.mcmeta),
빛나는 상자는 light_emission 그대로, 면 rotation 그대로, 빛 알갱이 자리 · 색은 fx 자리에서 가장 가까운 빛나는 상자.

  python3 tools/weapon_models.py --import <애드온 폴더>   # 원본을 tools/weapon_art 로 가져옴 (geo · 팔레트 텍스처 · 1인칭 자세 · 무기 → 디자인)
  python3 tools/weapon_models.py                         # tools/weapon_art → src/main/resources/assets/rpg (모델 · 텍스처 · 아이템 정의)

만들어지는 것
- textures/item/model/<디자인>.png        텍스처 (애드온 16×16 팔레트 · 다듬은 큰 텍스처 모두 — 빛나는 칸 (알파 < 255, 애드온 102) 은 불투명으로,
                                          상자 면 넓이의 절반 넘게 빛나면 그 상자는 light_emission 15)
- models/item/model/<디자인>.json         상자 (weapon 뼈 · 그 아래 뼈의 상자 — 면 UV · 상자 UV · mirror · inflate, 회전은 한 축 22.5° 단위 · ±45°:
                                          tools/geo_tex.py 가 읽음, 맞지 않는 회전은 경고) + 손 자세 (display). 자체 시험: tools/geo_tex_selftest.py
- items/<무기 ID>.json                    인벤토리 · 땅 · 액자 = 아이콘, 손 = 3D 모델

손 자세 (display) 는 애드온 화면과 같은 자리가 되도록 계산한다 (Blockbench 베드락 미리보기 규칙 — 애드온 generator/tools/attachable_emu.py 와 같은 값):
- 1인칭: 베드락 1인칭 (오른팔 회전 -95,45,115 · 위치 -13.5,-10,12 · 아이템 뼈 -7 · 카메라 (0, 27.41, 0) 에서 +z · 세로 시야 70)
  에서 무기 상자가 카메라 앞 어디에 있는지 → 자바 1인칭 (손 자리 0.56, -0.52, -0.72 · 세로 시야 70) 에 같은 자리.
  다만 칼 · 단검 · 도끼 · 창 · 마검 · 완드 (UPRIGHT) 는 손잡이 (weapon 뼈 축) 자리는 그대로 두고 날이 UPRIGHT_DIR 쪽 (거의 수직) 으로
  서도록 돌림 (가장 작은 회전). 애드온 자세는 날이 화면 가운데 쪽으로 약 35° 기울어 있었음 (2026-10-10 요청).
  날이 있는 무기 (EDGE_FORWARD — 완드 빼고) 는 세운 다음 날 축 둘레로 돌려 베는 날이 앞 (적 쪽) 을 향하게 함 (넓은 면은 옆, 같은 날 요청):
  세운 자세에서 화면 오른쪽을 향하던 날 (모델 -z 쪽 — 외날 도끼 · 단검 모두) 을 앞으로. 활 · 방패는 애드온 자세가 이미 서 있어 그대로.
- 3인칭: 오른팔 기준 무기 자리 (베드락 rightItem → weapon 뼈 · 무기를 든 팔 18°) → 자바 ItemInHandLayer (팔 → X -90° · Y 180° · (1, 2, -10)/16)
- 2026-12-17 단검 (REVERSE) 은 뒤로 잡는다 (역수 — 사용자 "모든 단검을 뒤로 들게"): 쉬는 자세의 display 가 뒤로 잡은 모습 (hand_pose), 동작 중 앞으로 고쳐 잡는 데
  쓰는 값은 ReverseGrip.java (write_reverse_java). 아래 REVERSE_* 의 설명을 볼 것
좌표: 베드락 → three.js (x 반전, 오른손 좌표계) 를 모델 좌표로 쓴다. 자바 모델 상자는 -16 ~ 32 안이어야 해서 큰 무기는 줄여 넣고 display 배율로 키운다.
"""
import argparse
import glob
import json
import math
import os
import re
import shutil
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import geo_tex  # noqa: E402 — 베드락 무기 모델 읽기 (weapon_art_more · java_fx_art 와 같이 씀)

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ART = os.path.join(ROOT, "tools", "weapon_art")
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg")

GLOW_ALPHA = 102  # 애드온 텍스처에서 빛나는 칸
EXTENT_MIN, EXTENT_MAX = -16.0, 32.0  # 자바 모델 상자 범위 (CuboidModelElement)
MAX_TRANSLATION = 80.0  # display translation 한계 (5블록 = 80)
MAX_SCALE = 4.0

# 자바 1인칭 손 자리 (ItemInHandRenderer.applyItemArmTransform, 오른손, 들기 · 휘두르기 없음)
JAVA_FP_ARM = np.array([0.56, -0.52, -0.72])
# 1인칭에서 세워 드는 무기 (디자인 이름 앞부분) 와 날 방향 (자바 카메라 공간: 오른쪽 +x · 위 +y · 앞 -z) — 왼쪽으로 약 6° · 끝이 앞으로 약 13°
UPRIGHT = ("sword_", "dagger_", "axe_", "spear_", "greatsword_", "staff_", "lance_", "scythe_", "hammer_", "scepter_")  # 12단계 새 무기 4종 포함
# 2026-12-24 되돌림: 2026-12-23 에 1인칭을 바닐라 칼처럼 바깥으로 24° (wand_ 도 세움) 로 바꿨으나 사용자 "1인칭은 활이랑 단검 빼고 만족해서 3인칭 이였거든? 1인칭은
# 다시 원래대로" — 1인칭은 2026-10-10 "세워 들기" 그대로 (왼쪽 6° · 앞 13°), 바닐라 기울기는 3인칭 (아래 VANILLA_3P)
UPRIGHT_DIR = np.array([-0.10, 0.97, -0.22]) / np.linalg.norm([-0.10, 0.97, -0.22])
# 세운 뒤 날 축 둘레로 돌려 날이 앞을 향하게 하는 무기 (완드는 날이 없어 장식 면이 화면 쪽 그대로)
EDGE_FORWARD = ("sword_", "dagger_", "axe_", "spear_", "greatsword_", "lance_", "scythe_", "hammer_")  # 홀은 완드처럼 장식 면이 화면 쪽
# 자바 3인칭 (ItemInHandLayer): 팔 → X -90° → Y 180° → 이동 (1/16, 2/16, -10/16) (오른손)
JAVA_3P_OFFSET = np.array([1 / 16, 2 / 16, -10 / 16])
# 2026-12-24 3인칭 = 바닐라 (사용자 "3인칭을 바닐라 무기 드는 기울기로 바꿔 활도 활 시위가 뒤로 가게"): 손잡이 (베드락 3인칭 손잡이 자리 그대로) 를 축으로
# - VANILLA_3P (칼 · 도끼 · 마검 · 망치 · 창 · 낫 · 홀 · 완드): 바닐라 칼 (handheld thirdperson 0, -90, 55) 처럼 팔을 내린 채 무기 끝이 앞에서 10° 아래
#   (오른팔 공간 — x 왼쪽 · y 아래 · z 뒤), 베는 날 (모델 -z) 이 아래. 예전 (베드락): 앞에서 위로 30° (완드 60°)
# - 활: 바닐라 활 (thirdperson -80, 260, -40) 처럼 세워 들고 (활대 축 모델 +y 가 위) 시위 (모델 +z 쪽) 가 뒤. 예전 (베드락): 앞으로 눕혀 시위가 위
# - 단검 (뒤로 잡기) · 방패는 그대로
# 동작 (poses.json — 팔 풀기 "tilt" 는 예전 자세 기준) 중에는 무게만큼 예전 자세로 돌려 잡음 (HoldTilt.java — write_hold_java)
VANILLA_3P = ("sword_", "axe_", "spear_", "greatsword_", "staff_", "lance_", "scythe_", "hammer_", "scepter_", "wand_")
VANILLA_TILT = math.radians(-10.0)
# 2026-12-24 (2) 같이 한 사람들 "활 드는게 이상함": 예전 (위 두 줄의 바닐라 세워 들기 — 활대가 팔을 따라 서서 팔 기울기 -18° 만큼 위 끝이 뒤로 ~23°)
# 은 위 끝이 머리에 박히고 길이 2.75칸 (사람 키의 1.5배). → 쉬는 궁수 (몸 옆에 들고 다님): 활대 위 끝이 앞으로 BOW_3P_LEAN_DEG · 바깥으로
# BOW_3P_ROLL_DEG (팔 기울기를 뺀 플레이어 공간 — 첫 판 15° · 0° 는 가까운 사진기에서 위 끝이 얼굴 앞 · CI 51456173991), 시위가 뒤,
# 3인칭 길이 BOW_3P_LEN 픽셀까지 (사람 키 32 — 그보다 길면 줄임, 손잡이 자리 그대로 — 28 은 1.64칸으로 아직 커서 위 끝이 얼굴 높이 · CI 51459633047).
# 아래 두 축 = rx(+18°) @ (−sin 10°, −cos 30° cos 10°, −sin 30° cos 10°) · rx(+18°) @ (그에 수직인 뒤쪽) (오른팔 공간 — x 왼쪽 · y 아래 · z 뒤, 팔 회전 전)
# 2026-12-24 (3) 사용자 "활 기울기는 3번째 사진이 마음에 듬" (미리보기 B vanilla — 표시 회전 [5.08, -0.87, 9.96]): 바닐라 활 (thirdperson -80, 260, -40) 이
# 그림 (활대 = 왼쪽 아래 → 오른쪽 위 · 시위 = 오른쪽 아래) 을 드는 기울기 그대로 — 활대 축 = Q · Dv · (1, 1, 0)/√2 · 시위 = Q · Dv · (1, −1, 0)/√2,
# 손잡이 (C0) 는 다른 무기와 같은 자리 (HoldTilt 의 축 하나 — 미리보기의 손 자리와 1 · 2 픽셀 차이), 길이 BOW_3P_LEN (바닐라 활 그림의 대각선 × 0.9 ≈ 20).
# 30° · 10° (쉬는 궁수) 판은 BOW_3P_LEAN_DEG 로 남김
BOW_3P_LEAN_DEG, BOW_3P_ROLL_DEG = 30.0, 10.0
BOW_3P_UP = np.array([0.17299, -0.08453, -0.98129])  # 활대 축 (모델 +y) — 쉬는 궁수 판 (-0.174, -0.659, -0.732)
BOW_3P_STRING = np.array([0.01513, -0.99596, 0.08846])  # 시위 쪽 (모델 +z) — 쉬는 궁수 판 (0, -0.743, 0.669)
BOW_3P_LEN = 20.0
BOW_3P_GRIP = None  # 손잡이 자리를 바꿀 때 (아이템 자리 공간 · 칸 — JAVA_3P_OFFSET 뒤, None = 다른 무기와 같은 자리)
# 1인칭 활 (2026-12-24 같은 사용자 말 — "1인칭은 활이랑 단검 빼고 만족"): 베드락 1인칭 자세에서 활대 축 둘레로 돌려 시위가 카메라 쪽 (뒤) 에서 바깥 (오른쪽) 으로
# BOW_FP_OUT 도 (활이 화면 오른쪽에 있어 바로 뒤를 보면 활이 옆으로 서서 가늘게 보임 — 15° 바깥이면 굽은 활대가 보임). 예전: 시위가 왼쪽 (화면 가운데 쪽)
BOW = ("bow_",)
BOW_FP_OUT = math.radians(15.0)

# 베드락 1인칭 카메라 (three.js 공간): (0, 27.41, 0) 에서 +z, 위 +y, 화면 오른쪽 = -x
BEDROCK_FP_CAMERA = np.array([0.0, 27.41, 0.0])


# ------------------------------------------------------------ 회전

def rx(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def ry(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def rz(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def three_rot(deg):
    """three.js Euler (x, y, z) 도, 순서 ZYX → Rz · Ry · Rx (Blockbench 베드락 미리보기)"""
    x, y, z = (math.radians(v) for v in deg)
    return rz(z) @ ry(y) @ rx(x)


def euler_xyz_deg(R):
    """R = Rx(a) · Ry(b) · Rz(c) 의 (a, b, c) 도 — 자바 ItemTransform 은 Quaternionf.rotationXYZ (Rx · Ry · Rz)"""
    b = math.asin(max(-1.0, min(1.0, R[0, 2])))
    if abs(R[0, 2]) < 0.999999:
        a = math.atan2(-R[1, 2], R[2, 2])
        c = math.atan2(-R[0, 1], R[0, 0])
    else:  # 짐벌 잠금: c = 0
        a = math.atan2(R[2, 1], R[1, 1])
        c = 0.0
    return [math.degrees(a), math.degrees(b), math.degrees(c)]


def check_euler(R, deg):
    a, b, c = (math.radians(v) for v in deg)
    back = rx(a) @ ry(b) @ rz(c)
    assert np.allclose(back, R, atol=1e-6), (R, back)


# ------------------------------------------------------------ 베드락 뼈대 (attachable_emu 와 같은 규칙)

def to3(v):
    return np.array([-v[0], v[1], v[2]], float)


class Bone:
    def __init__(self, name, parent, pivot, rot):
        self.name = name
        self.parent = parent
        self.origin = to3(pivot or [0, 0, 0])
        r = rot or [0, 0, 0]
        self.rest_rot = np.array([-r[0], -r[1], r[2]], float)
        self.rot_set = None
        self.rot_add = np.zeros(3)
        self.pos_add = np.zeros(3)
        self.scale = 1.0


def skeleton(geo):
    bones = {}
    for b in geo["bones"]:
        bones[b["name"].lower()] = Bone(b["name"].lower(), (b.get("parent") or "").lower() or None, b.get("pivot"), b.get("rotation"))
    return bones


def world(bones, name, cache=None):
    cache = {} if cache is None else cache
    if name in cache:
        return cache[name]
    b = bones[name]
    if b.parent and b.parent in bones:
        pm = world(bones, b.parent, cache)
        p_origin = bones[b.parent].origin
    else:
        pm = np.eye(4)
        p_origin = np.zeros(3)
    rot = b.rot_set if b.rot_set is not None else b.rest_rot + b.rot_add
    m = np.eye(4)
    m[:3, :3] = three_rot(rot) * b.scale
    m[:3, 3] = b.origin - p_origin + b.pos_add
    w = pm @ m
    cache[name] = w
    return w


def pose_first_person(bones, anim):
    ra, ri = bones["rightarm"], bones["rightitem"]
    ra.rot_set = np.array([-95.0, 45, 115])
    ra.pos_add = np.array([-13.5, -10, 12])
    ri.pos_add = np.array([0, -7.0, 0])
    w = bones["weapon"]
    if "rotation" in anim:
        r = anim["rotation"]
        w.rot_add = np.array([-r[0], -r[1], r[2]], float)
    if "position" in anim:
        p = anim["position"]
        w.pos_add = np.array([-p[0], p[1], p[2]], float)
    if "scale" in anim:
        s = anim["scale"]
        assert abs(s[0] - s[1]) < 1e-9 and abs(s[1] - s[2]) < 1e-9, s
        w.scale = float(s[0])


def pose_third_person(bones):
    bones["rightarm"].rot_set = np.array([18.0, 0, 0])


# ------------------------------------------------------------ 변환

def min_rot(a, b):
    """a 를 b 로 돌리는 가장 작은 회전 (로드리게스)"""
    a = a / np.linalg.norm(a)
    b = b / np.linalg.norm(b)
    v = np.cross(a, b)
    c = float(a @ b)
    if np.linalg.norm(v) < 1e-12:
        assert c > 0, "opposite directions"
        return np.eye(3)
    vx = np.array([[0, -v[2], v[1]], [v[2], 0, -v[0]], [-v[1], v[0], 0]])
    return np.eye(3) + vx + vx @ vx * (1 / (1 + c))


def axis_rot(axis, ang):
    """axis 둘레로 ang 라디안 (오른손 규칙)"""
    a = axis / np.linalg.norm(axis)
    K = np.array([[0, -a[2], a[1]], [a[2], 0, -a[0]], [-a[1], a[0], 0]])
    return np.eye(3) + math.sin(ang) * K + (1 - math.cos(ang)) * K @ K


def edge_forward():
    """UPRIGHT_DIR 둘레의 회전: 화면 오른쪽 (+x) 을 날 축에 수직인 면에 투영한 것 → 앞 (-z) 의 투영"""
    d = UPRIGHT_DIR

    def proj(v):
        p = v - d * (v @ d)
        return p / np.linalg.norm(p)

    a, b = proj(np.array([1.0, 0, 0])), proj(np.array([0, 0, -1.0]))
    return axis_rot(d, math.atan2(np.cross(a, b) @ d, a @ b))


def tip_edge_rotation(tip, edge):
    """모델 +y (무기 끝) → tip, 모델 -z (베는 날) → edge 의 tip 에 수직인 몫 인 회전"""
    b = np.array(tip, float)
    b = b / np.linalg.norm(b)
    e = np.array(edge, float)
    e = e - (e @ b) * b
    e = e / np.linalg.norm(e)
    return np.column_stack([np.cross(b, -e), b, -e])


# 2026-12-17 뒤로 잡는 무기 (역수 — 사용자 "단검은 뒤로 잡게 할까? 날을 앞으로 잡는게 아니라 뒤로" · "모든 단검을 뒤로 들게 하자는가임"): 디자인 이름 앞부분.
# 쉴 때의 손 자세 (display) 가 뒤로 잡은 모습이고, 동작 중에는 동작이 정한 쪽 (MotionPoses — 평타 dagger_x 는 뒤로 잡은 채 "tilt": REVERSE_TILT,
# 그 밖의 동작은 앞으로 고쳐 잡음 — ReverseGrip · MotionRender · VanillaRig · BladeTrails · tools/fp_frames.py).
# - 3인칭: 앞으로 잡은 자세를 손잡이를 축으로 REVERSE_FLIP (모델 좌표 — 날 축 (z) 둘레 180° 뒤 두께 축 (x) 둘레 REVERSE_BACK 도): 끝이 주먹 아래쪽 (새끼손가락 쪽) 으로
#   나가 곧게 뒤로 눕고 (팔을 내린 채 앞에서 위로 30° → 160° — 팔을 18° 든 채 서 있으면 땅과 나란함), 베는 날은 팔뚝 바깥쪽 그대로 (굽은 날은 뒤에서 아래로 휨).
#   2026-12-29 130 → 160 (사용자 "저거 단검 너무 팔 뒷꿈치로 가있다"): 130 은 날이 팔과 40° 라 팔꿈치 · 어깨에 붙어 보였음 → 70°. 더 눕히면 (170 ~) 굽은 날
#   (레바테인 발톱) 끝이 걸을 때 땅에 박힘 — 160 은 걸을 때 0.04칸 위, 달릴 때만 살짝 (−0.07칸) 닿음.
# - 1인칭: 주먹을 눈높이 오른쪽에 들고 날이 왼쪽 아래 · 화면 안쪽으로 (REVERSE_FP_* — 카메라 공간: 오른쪽 +x · 위 +y · 앞 -z). 쥔 팔 (FpArms.ANCHOR) 은 오른쪽 아래에서
#   비스듬히 올라와 날과 거의 직각 (2026-12-29 — 전에는 팔이 바로 아래에서 올라와 날이 팔뚝에 겹쳤음).
REVERSE = ("dagger_",)
REVERSE_BACK = -50.0
REVERSE_FLIP = rx(math.radians(REVERSE_BACK)) @ np.diag([-1.0, -1.0, 1.0])
REVERSE_TILT = 160  # 뒤로 잡은 무기 끝의 각 (팔을 내린 채 앞에서 위로 — 앞으로 잡으면 30): 30 + 180 + REVERSE_BACK
REVERSE_FP_GRIP = np.array([0.27, 0.32, -0.44])  # 손잡이 (손 자리 JAVA_FP_ARM 기준 — 칸). 2026-12-22 0.52 → 0.34 (사용자 "단검 너무 … 올라가 있는거 같음 좀 내려도 될듯")
REVERSE_FP_TIP = np.array([-0.46, -0.75, -0.47])  # 무기 끝이 보는 쪽 (2026-12-29 (-0.28, -0.90, -0.33) → 왼쪽으로 더 눕힘 — 팔뚝에서 떨어지게)
# 베는 날이 보는 쪽 (끝에 수직인 몫만 씀). 2026-12-23 사용자 "단검 날 방향을 반대로" · 카드 "거꾸로 그대로 · 날만 뒤집기": (-0.92, 0.20, -0.33) → 반대 (0.92, -0.20, 0.33).
# 2026-12-24 사용자 "단검은 기울기를 너가 바꾼 저 상태에서 날이 앞으로만 가게": 끝 · 손잡이는 그대로, 날만 앞 (화면 안쪽 — 옆 · 뒤 몫 없이). 3인칭은 그대로
REVERSE_FP_EDGE = np.array([0.0, 0.0, -1.0])


def hand_pose(design, geo, fp_meta, k, C0, extent=None):
    """손 자세 (display 의 회전 · 배율 · 이동 — 모델 좌표 m = k · local + C0, 손잡이 = C0) → dict.
    R_fp · s_fp · t_fp · R_3p · s_3p · t_3p = 쉴 때 (뒤로 잡는 무기는 뒤로 잡은 자세), fwd = 앞으로 잡은 자세의 같은 여섯 값 (뒤로 잡는 무기만 다름),
    그 밖은 빛 알갱이 자리 계산에 쓰는 베드락 쪽 값. tools/weapon_blades.py · tools/fp_frames.py 와 같이 씀.
    extent = 모델 (픽셀) 의 활대 축 (+y) 길이 — 활 3인칭 길이 상한 (BOW_3P_LEN) 에 씀"""
    # 1인칭: 베드락 화면 자리 그대로
    bones = skeleton(geo)
    pose_first_person(bones, fp_meta)
    R_w, sig, Wt = split_affine(world(bones, "weapon"))
    D = np.diag([-1.0, 1.0, -1.0])  # three.js 카메라 공간 → 자바 카메라 공간 (오른쪽 = -x · 앞 = +z → 오른쪽 +x · 앞 -z)
    R_fp = D @ R_w
    s_fp = sig / k
    J_P = D @ (Wt - BEDROCK_FP_CAMERA) / 16
    if design.startswith(UPRIGHT):
        # 세워 들기: 날 (모델 +y) 이 UPRIGHT_DIR 를 향하게, 손잡이 (J_P) 를 축으로
        R_fp = min_rot(R_fp @ np.array([0.0, 1.0, 0.0]), UPRIGHT_DIR) @ R_fp
        if design.startswith(EDGE_FORWARD):
            # 베는 날이 앞으로 (날 축 둘레 — 모델 -z 쪽 날이 화면 오른쪽에서 앞으로)
            R_fp = edge_forward() @ R_fp
            assert (R_fp @ np.array([0, 0, -1.0]))[2] < -0.9, design
    if design.startswith(BOW):
        # 활: 활대 축 (모델 +y) 둘레로 돌려 시위 (모델 +z 쪽) 가 뒤에서 BOW_FP_OUT 만큼 바깥으로 (손잡이 J_P 그대로)
        a = R_fp @ np.array([0.0, 1.0, 0.0])
        s_now = R_fp @ np.array([0.0, 0.0, 1.0])
        want = np.array([math.sin(BOW_FP_OUT), 0.0, math.cos(BOW_FP_OUT)])
        want = want - (want @ a) * a
        want = want / np.linalg.norm(want)
        R_fp = axis_rot(a, math.atan2(np.cross(s_now, want) @ a, s_now @ want)) @ R_fp
        R_w = D @ R_fp  # 빛 알갱이 확인 (베드락 자리 = 자바 자리) 이 새 자세를 따르게
    t_fp = J_P - JAVA_FP_ARM - R_fp @ (s_fp * (C0 / 16 - 0.5))

    # 3인칭: 오른팔 기준 무기 자리
    bones = skeleton(geo)
    pose_third_person(bones)
    cache = {}
    rel = np.linalg.inv(world(bones, "rightarm", cache)) @ world(bones, "weapon", cache)
    R_rel, sig3, rel_t = split_affine(rel)
    T3J = np.diag([-1.0, -1.0, 1.0])  # three.js (x 오른쪽 · y 위 · z 뒤) → 자바 모델 (x 왼쪽 · y 아래 · z 뒤)
    Q = rx(math.radians(-90)) @ ry(math.radians(180))
    R_3p = Q.T @ T3J @ R_rel
    s_3p = sig3 / k
    t_3p = Q.T @ T3J @ rel_t / 16 - JAVA_3P_OFFSET - R_3p @ (s_3p * (C0 / 16 - 0.5))
    R_3p_old, t_3p_old = R_3p, t_3p
    grip3 = JAVA_3P_OFFSET + t_3p + R_3p @ (s_3p * (C0 / 16 - 0.5))  # 손잡이 (팔 회전 전 · 아이템 자리 공간)
    if design.startswith(VANILLA_3P) or design.startswith(BOW):
        # 바닐라 3인칭 (VANILLA_3P · BOW_3P_*): 손잡이를 축으로
        if design.startswith(BOW):
            R_arm = axes_rotation(BOW_3P_UP, BOW_3P_STRING)
            if BOW_3P_GRIP is not None:
                grip3 = JAVA_3P_OFFSET + BOW_3P_GRIP
            if extent and s_3p * extent > BOW_3P_LEN:
                # 길이 상한: 손잡이 (C0) 를 축으로 줄임 — 빛 알갱이 자리 (sig3) 도 같이
                f = BOW_3P_LEN / (s_3p * extent)
                s_3p, sig3 = s_3p * f, sig3 * f
        else:
            tip = np.array([0.0, -math.sin(VANILLA_TILT), -math.cos(VANILLA_TILT)])
            edge = np.array([0.0, math.cos(VANILLA_TILT), -math.sin(VANILLA_TILT)])
            R_arm = axes_rotation(tip, -edge)
        R_3p = Q.T @ R_arm
        t_3p = grip3 - JAVA_3P_OFFSET - R_3p @ (s_3p * (C0 / 16 - 0.5))
        R_rel = T3J @ Q @ R_3p  # 빛 알갱이 확인 (베드락 자리 = 자바 자리) 이 새 자세를 따르게
        if design.startswith(BOW) and BOW_3P_GRIP is not None:
            rel_t = 16 * (T3J @ (Q @ grip3))  # 활 손잡이 자리를 바꿨으면 (BOW_3P_GRIP) 빛 알갱이 자리가 따라가게
    # 동작 중 예전 3인칭 자세로 돌려 잡는 회전 (HoldTilt.java): 오른팔 공간 (Q) 에서 지금 → 예전, 손잡이 자리 (뒤로 잡는 단검은 바꾸지 않아 없음)
    hold = {"type": TYPE_OF_DESIGN.get(design.split("_")[0], design.split("_")[0]), "C": (Q @ R_3p_old) @ (Q @ R_3p).T,
            "grip": Q @ grip3, "changed": not np.allclose(R_3p_old, R_3p, atol=1e-9)}
    out = {"R_w": R_w, "sig": sig, "Wt": Wt, "D": D, "R_rel": R_rel, "sig3": sig3, "rel_t": rel_t, "T3J": T3J, "Q": Q,
           "fwd": (R_fp, s_fp, t_fp, R_3p, s_3p, t_3p), "reverse": design.startswith(REVERSE)}
    if out["reverse"]:
        # 뒤로 잡기 — 1인칭: 손잡이를 REVERSE_FP_GRIP 에, 끝 · 날을 REVERSE_FP_TIP · REVERSE_FP_EDGE 쪽으로 / 3인칭: 손잡이 (C0) 는 그 자리, REVERSE_FLIP
        out["fp_grip_fwd"] = J_P - JAVA_FP_ARM
        R_fp = tip_edge_rotation(REVERSE_FP_TIP, REVERSE_FP_EDGE)
        t_fp = REVERSE_FP_GRIP - R_fp @ (s_fp * (C0 / 16 - 0.5))
        R_3p = R_3p @ REVERSE_FLIP
        t_3p = Q.T @ T3J @ rel_t / 16 - JAVA_3P_OFFSET - R_3p @ (s_3p * (C0 / 16 - 0.5))
    out.update(R_fp=R_fp, s_fp=s_fp, t_fp=t_fp, R_3p=R_3p, s_3p=s_3p, t_3p=t_3p, hold=hold)
    # 동작 중 3인칭 자세 (HoldTilt 로 돌려 잡은 예전 자세 — tools/weapon_blades.py 의 참격 궤적 손잡이 · 끝)
    out["R_3p_motion"], out["t_3p_motion"] = (R_3p_old, t_3p_old) if hold["changed"] else (R_3p, t_3p)
    return out


# 디자인 이름 앞부분 → 무기 종류 (staff 디자인 = 완드)
TYPE_OF_DESIGN = {"staff": "wand"}


def axes_rotation(y_to, z_to):
    """모델 +y → y_to, 모델 +z → z_to (y 에 수직인 몫) 인 회전"""
    y = np.array(y_to, float)
    y = y / np.linalg.norm(y)
    z = np.array(z_to, float)
    z = z - (z @ y) * y
    z = z / np.linalg.norm(z)
    return np.column_stack([np.cross(y, z), y, z])


def reverse_consts(hp):
    """뒤로 잡는 무기의 손 자세 (hand_pose) → 앞으로 고쳐 잡는 데 쓰는 값 (ReverseGrip.java — 종류마다 같음):
    axis · grip = 3인칭 오른팔 공간 (자바 모델 공간 칸 — x 왼쪽 · y 아래 · z 뒤) 에서 손잡이를 지나는 축 (이 축 둘레 180° 가 뒤로 ↔ 앞으로),
    fpGrip · fpGripFwd = 1인칭 손잡이 (손 자리 기준 — 뒤로 · 앞으로), fpC = 1인칭 회전 (뒤로 잡은 쉬는 자세 → 앞으로 세워 든 자세 — 사원수 x, y, z, w)"""
    R_fp0, _, _, R_3p0, _, _ = hp["fwd"]
    Q = hp["Q"]
    # REVERSE_FLIP 은 모델 좌표의 180° 회전: 축 = 고유값 1 의 방향
    w, v = np.linalg.eig(REVERSE_FLIP)
    a = np.real(v[:, int(np.argmin(np.abs(w - 1.0)))])
    assert np.allclose(REVERSE_FLIP @ a, a, atol=1e-9) and abs(np.trace(REVERSE_FLIP) + 1.0) < 1e-9, REVERSE_FLIP
    axis = Q @ R_3p0 @ a
    axis = axis / np.linalg.norm(axis)
    if axis[1] > 0:
        axis = -axis  # 위 (팔 공간 y 는 아래) 를 보게 — 오른팔은 이 축 둘레 + 쪽으로 돌리면 날이 몸 바깥으로 돌아 나감
    grip = Q @ (JAVA_3P_OFFSET + hp["t_3p"] + hp["R_3p"] @ (hp["s_3p"] * (hp["C0"] / 16 - 0.5)))
    C = R_fp0 @ hp["R_fp"].T
    return {"axis": axis, "grip": grip, "fpGrip": REVERSE_FP_GRIP.copy(), "fpGripFwd": hp["fp_grip_fwd"], "fpC": quat_xyzw(C)}


def quat_xyzw(R):
    """회전 행렬 → 사원수 (x, y, z, w) — w ≥ 0"""
    t = np.trace(R)
    if t > 0:
        s = math.sqrt(t + 1.0) * 2
        q = np.array([(R[2, 1] - R[1, 2]) / s, (R[0, 2] - R[2, 0]) / s, (R[1, 0] - R[0, 1]) / s, 0.25 * s])
    else:
        i = int(np.argmax([R[0, 0], R[1, 1], R[2, 2]]))
        j, l = (i + 1) % 3, (i + 2) % 3
        s = math.sqrt(1.0 + R[i, i] - R[j, j] - R[l, l]) * 2
        q = np.zeros(4)
        q[i] = 0.25 * s
        q[j] = (R[j, i] + R[i, j]) / s
        q[l] = (R[l, i] + R[i, l]) / s
        q[3] = (R[l, j] - R[j, l]) / s
    return q if q[3] >= 0 else -q


def split_affine(W):
    """4×4 → (회전, 균일 배율, 이동)"""
    M = W[:3, :3]
    s = np.cbrt(np.linalg.det(M))
    R = M / s
    assert np.allclose(R @ R.T, np.eye(3), atol=1e-6), "not a similarity"
    return R, s, W[:3, 3]


def display(R, s, t):
    """자바 display 항목 (translation 은 1/16 블록 단위)"""
    rot = euler_xyz_deg(R)
    check_euler(R, rot)
    tr = t * 16
    if np.any(np.abs(tr) > MAX_TRANSLATION) or s > MAX_SCALE:
        raise ValueError(f"display out of range: t={tr} s={s}")
    r6 = lambda v: [round(float(x), 4) for x in v]
    return {"rotation": r6(rot), "translation": r6(tr), "scale": r6([s, s, s])}


def convert(design, meta, out_models, out_textures):
    m = geo_tex.load(design, os.path.join(ART, f"{design}.geo.json"), os.path.join(ART, f"{design}.png"))
    geo = m.geo
    wb = next(b for b in geo["bones"] if b["name"].lower() == "weapon")
    P = np.array(wb.get("pivot") or [0, 0, 0], float)
    for w in m.warnings:
        print(f"  경고 {design}: {w}")

    # 모델 좌표: local = to3(p) - to3(P) (three.js, 오른손 좌표계), m = k · local + C0 (상자 범위 안으로)
    lo = np.full(3, 1e9)
    hi = np.full(3, -1e9)
    boxes = []
    for c in m.cubes:
        a = to3(np.array(c.lo, float)) - to3(P)
        b = to3(np.array(c.hi, float)) - to3(P)
        f, t = np.minimum(a, b), np.maximum(a, b)
        lo, hi = np.minimum(lo, f), np.maximum(hi, t)
        boxes.append((f, t, c))
    extent = float(np.max(hi - lo))
    room = EXTENT_MAX - EXTENT_MIN - 0.5
    k = min(1.0, room / extent)
    C0 = 8.0 - k * (lo + hi) / 2  # 상자 묶음 가운데를 모델 가운데 (8, 8, 8) 에

    # 텍스처: 팔레트 (면마다 한 칸 — 애드온 · 임시 디자인) 는 쓰는 칸만 불투명, 다듬은 텍스처는 보이는 픽셀 모두 불투명 (빛나는 칸도 색 그대로),
    # 자바 모델 디자인 (사용자 리워크) 은 그대로 (반투명 · 맥동 프레임 — .png.mcmeta 도)
    tex = m.tex
    palette = m.palette
    out_tex = Image.new("RGBA", tex.size, (0, 0, 0, 0))
    if m.java:
        out_tex = m.java["strip"]
        if m.java["mcmeta"]:
            with open(os.path.join(out_textures, f"{design}.png.mcmeta"), "w", encoding="utf-8") as fh:
                json.dump(m.java["mcmeta"], fh, ensure_ascii=False, indent=2)
                fh.write("\n")
    elif palette:
        for c in m.cubes:
            for u, v, _, _ in c.faces.values():
                r, g, b, a = m.pixel(u, v)
                out_tex.putpixel((int(u * tex.size[0] / m.tw), int(v * tex.size[1] / m.th)), (r, g, b, 255))
    else:
        px = tex.load()
        dst = out_tex.load()
        for y in range(tex.size[1]):
            for x in range(tex.size[0]):
                r, g, b, a = px[x, y]
                if a > 0:
                    dst[x, y] = (r, g, b, 255)
    out_tex.save(os.path.join(out_textures, f"{design}.png"))

    su, sv = 16.0 / m.tw, 16.0 / m.th  # UV 단위 → 자바 모델 UV (0 ~ 16)
    elements = []
    for f, t, c in boxes:
        mf = k * f + C0
        mt = k * t + C0
        assert np.all(mf >= EXTENT_MIN - 1e-6) and np.all(mt <= EXTENT_MAX + 1e-6), (design, mf, mt)
        faces = {}
        for name, (u, v, w, h) in c.faces.items():
            if palette:  # 한 칸의 가운데 (가장자리 번짐 없이)
                uv = [u + 0.25, v + 0.25, u + 0.75, v + 0.75]
            else:
                uv = [u, v, u + w, v + h]
            nd = 4 if palette else 6  # 큰 텍스처는 칸 경계가 어긋나지 않게 더 자세히
            faces[name] = {"uv": [round(uv[0] * su, nd), round(uv[1] * sv, nd), round(uv[2] * su, nd), round(uv[3] * sv, nd)], "texture": "#0"}
            if c.face_rot.get(name):
                faces[name]["rotation"] = c.face_rot[name]
        el = {"from": [round(float(x), 4) for x in mf], "to": [round(float(x), 4) for x in mt], "faces": faces}
        if c.name:
            el = {"name": c.name, **el}
        if c.rot is not None:
            axis, ang, piv = c.rot
            three_ang = {"x": -ang, "y": -ang, "z": ang}[axis]  # 베드락 → three.js (x 반전 — Bone.rest_rot 과 같은 규칙)
            o = k * (to3(np.array(piv, float)) - to3(P)) + C0
            el["rotation"] = {"origin": [round(float(x), 4) for x in o], "axis": axis, "angle": three_ang + 0.0, "rescale": bool(c.rescale)}
        glow = c.glow if c.glow is not None else (15 if m.glow_fraction(c) >= 0.5 else 0)
        if glow > 0:
            el["light_emission"] = int(glow)
        elements.append(el)

    # 손 자세 (1인칭 · 3인칭 — 뒤로 잡는 무기는 뒤로 잡은 자세)
    hp = hand_pose(design, geo, meta["fp"], k, C0, extent=max(e["to"][1] for e in elements) - min(e["from"][1] for e in elements))
    hp["C0"] = C0
    R_fp, s_fp, t_fp, R_3p, s_3p, t_3p = (hp[n] for n in ("R_fp", "s_fp", "t_fp", "R_3p", "s_3p", "t_3p"))
    R_w, sig, Wt, D, R_rel, sig3, rel_t, T3J, Q = (hp[n] for n in ("R_w", "sig", "Wt", "D", "R_rel", "sig3", "rel_t", "T3J", "Q"))

    # 빛 알갱이 자리 (weapon 뼈의 fx 위치) — 상자와 같은 규칙으로 옮김
    fx = None
    loc = m.fx
    if loc is not None:
        local_l = to3(np.array(loc, float)) - to3(P)
        m_l = k * local_l + C0
        # 1인칭: 자바 카메라 공간 (블록 — 오른쪽 +x · 위 +y · 앞 -z), 오른손 · 휘두르기 없음 — 자바가 그리는 순서 (손 자리 → display → -0.5 → 모델 / 16)
        fx_fp = JAVA_FP_ARM + t_fp + R_fp @ (s_fp * (m_l / 16 - 0.5))
        if not design.startswith(UPRIGHT):
            # 세워 들기를 하지 않은 디자인은 베드락 화면 자리와 같아야 함
            assert np.allclose(fx_fp, D @ (Wt + sig * (R_w @ local_l) - BEDROCK_FP_CAMERA) / 16, atol=1e-9), design
        # 3인칭: 오른팔 공간 (자바 모델 공간 블록 — 팔 축 기준, 팔 회전 전)
        # 자바가 모델을 그리는 순서로 계산한 자리
        via_arm = Q @ (JAVA_3P_OFFSET + t_3p + R_3p @ (s_3p * (m_l / 16 - 0.5)))
        if hp["reverse"]:
            fx_arm = via_arm  # 뒤로 잡는 무기: 베드락 자세를 뒤집었으니 자바 쪽 자리만
        else:
            fx_arm = T3J @ (rel_t + sig3 * (R_rel @ local_l)) / 16
            # 확인: 자바가 모델을 그리는 순서로 계산해도 같은 자리
            assert np.allclose(via_arm, fx_arm, atol=1e-9), design
        fx = {"fp": [round(float(x), 5) for x in fx_fp], "arm": [round(float(x), 5) for x in fx_arm]}

    if m.java:
        credit = f"MMO RPG — 사용자 디자인 {design} (tools/weapon_art/{design}.java.json → tools/weapon_models.py 가 만듦, 손으로 고치지 않음)"
        tsize = list(m.java["frame"])
    else:
        credit = f"MMO RPG — 애드온 디자인 {design} (tools/weapon_models.py 가 만듦, 손으로 고치지 않음)"
        tsize = [int(m.tw) if float(m.tw).is_integer() else m.tw, int(m.th) if float(m.th).is_integer() else m.th]
    model = {
        "credit": credit,
        "texture_size": tsize,
        "textures": {"0": f"rpg:item/model/{design}", "particle": f"rpg:item/model/{design}"},
        "elements": elements,
        "display": {
            "firstperson_righthand": display(R_fp, s_fp, t_fp),
            "thirdperson_righthand": display(R_3p, s_3p, t_3p),
        },
    }
    with open(os.path.join(out_models, f"{design}.json"), "w", encoding="utf-8") as fh:
        json.dump(model, fh, ensure_ascii=False, indent=1)
    return {"cubes": len(elements), "glow": sum(1 for e in elements if "light_emission" in e), "k": round(k, 3),
            "fp": model["display"]["firstperson_righthand"], "tp": model["display"]["thirdperson_righthand"], "fx": fx,
            "fx_colors": m.fx_colors, "java": bool(m.java), "reverse": reverse_consts(hp) if hp["reverse"] else None, "hold": hp["hold"]}


def item_definition(weapon_id, design):
    path = weapon_id.split(":", 1)[1]
    icon = {"type": "minecraft:model", "model": f"rpg:item/{path}"}
    return {
        "model": {
            "type": "minecraft:select",
            "property": "minecraft:display_context",
            "cases": [{"when": ["gui", "ground", "fixed", "head", "on_shelf"], "model": icon}],
            "fallback": {"type": "minecraft:model", "model": f"rpg:item/model/{design}"},
        }
    }


# ------------------------------------------------------------ 가져오기 · 만들기

# 빛 알갱이 (애드온 RPG_RP/particles/rpg/weapon_fx): 바닐라 particles.png 의 칸 → 자바 파티클 그림
VANILLA_PARTICLE_CELL = {(0, 0): "minecraft:generic_0", (0, 24): "minecraft:flame"}
RANDOM_COLOR = re.compile(r"^v\.particle_random_1 < ([\d.]+) \? ([\d.]+) : \(v\.particle_random_1 < ([\d.]+) \? ([\d.]+) : ([\d.]+)\)$")


def read_fx(rp, identifier, anim):
    """무기를 들고 있는 동안 fx 위치에서 계속 나오는 빛 알갱이 — 애드온 값 그대로 (움직임 · 크기 · 색 · 그림)"""
    assert anim == {"loop": True, "animation_length": 1, "particle_effects": {"0.0": {"effect": "fx", "locator": "fx"}}}, (identifier, anim)
    name = identifier.split(":", 1)[1].replace("_fx", "")
    pe = json.load(open(os.path.join(rp, "particles", "rpg", "weapon_fx", f"{name}.particle.json"), encoding="utf-8"))["particle_effect"]
    assert pe["description"]["identifier"] == identifier, identifier
    assert pe["description"]["basic_render_parameters"]["material"] == "particles_add", identifier
    assert pe["description"]["basic_render_parameters"]["texture"] == "textures/particle/particles", identifier
    c = pe["components"]
    # 1초짜리 발생기를 1초마다 다시 (애니메이션 loop 1초) = 들고 있는 동안 초당 spawn_rate 개
    assert c["minecraft:emitter_lifetime_once"] == {"active_time": 1}, identifier
    rate = c["minecraft:emitter_rate_steady"]
    shape = c["minecraft:emitter_shape_sphere"]
    assert shape.get("direction") == "outwards" and not shape.get("surface_only"), identifier
    motion = c["minecraft:particle_motion_dynamic"]
    acc = motion["linear_acceleration"]
    assert acc[0] == 0 and acc[2] == 0, identifier
    bb = c["minecraft:particle_appearance_billboard"]
    assert bb["facing_camera_mode"] == "lookat_xyz", identifier
    size_expr = "{} * (1 - v.particle_age / v.particle_lifetime)"
    m = re.match(r"^([\d.]+) \* \(1 - v\.particle_age / v\.particle_lifetime\)$", bb["size"][0])
    assert m and bb["size"][0] == bb["size"][1] == size_expr.format(m.group(1)), identifier
    uv = bb["uv"]
    assert (uv["texture_width"], uv["texture_height"], tuple(uv["uv_size"])) == (128, 128, (8, 8)), identifier
    texture = VANILLA_PARTICLE_CELL[tuple(uv["uv"])]
    color = c["minecraft:particle_appearance_tinting"]["color"]
    assert color[3] == 1, identifier
    if all(isinstance(v, (int, float)) for v in color[:3]):
        cuts, colors = [], [[float(v) for v in color[:3]]]
    else:  # 알갱이마다 무작위로 색 (v.particle_random_1 < a ? x : (… < b ? y : z))
        parts = [RANDOM_COLOR.match(v) for v in color[:3]]
        assert all(parts), identifier
        cuts = [float(parts[0].group(1)), float(parts[0].group(3))]
        assert all([float(p.group(1)), float(p.group(3))] == cuts for p in parts), identifier
        colors = [[float(p.group(i)) for p in parts] for i in (2, 4, 5)]
    return {
        "rate": float(rate["spawn_rate"]), "max": int(rate["max_particles"]),
        "radius": float(shape["radius"]), "speed": float(c["minecraft:particle_initial_speed"]),
        "life": float(c["minecraft:particle_lifetime_expression"]["max_lifetime"]),
        "accel": float(acc[1]), "drag": float(motion["linear_drag_coefficient"]),
        "size": float(m.group(1)), "texture": texture, "cuts": cuts, "colors": colors,
    }


def do_import(addon):
    rp = os.path.join(addon, "RPG_RP")
    os.makedirs(ART, exist_ok=True)
    anims = json.load(open(os.path.join(rp, "animations", "rpg_weapons.animation.json"), encoding="utf-8"))["animations"]
    mapping = {}
    fx_of = {}  # 디자인 → 빛 알갱이 파티클 이름 (영웅 · 초월 디자인의 attachable particle_effects.fx)
    for f in glob.glob(os.path.join(rp, "attachables", "rpg", "*", "*.json")):
        d = json.load(open(f, encoding="utf-8"))["minecraft:attachable"]["description"]
        design = d["geometry"]["default"].replace("geometry.rpg.art.", "")
        mapping[d["identifier"]] = design
        effects = d.get("particle_effects") or {}
        if effects:
            assert set(effects) == {"fx"} and "fx" in d["scripts"]["animate"], f
            assert fx_of.get(design, effects["fx"]) == effects["fx"], f
            fx_of[design] = effects["fx"]
    designs = {}
    for design in sorted(set(mapping.values())):
        shutil.copy(os.path.join(rp, "models", "entity", "rpg_weapons", f"{design}.geo.json"), os.path.join(ART, f"{design}.geo.json"))
        shutil.copy(os.path.join(rp, "textures", "entity", "rpg", "weapons", f"{design}.png"), os.path.join(ART, f"{design}.png"))
        fp = anims[f"animation.rpg.art.{design}.first_person"]["bones"]["weapon"]
        designs[design] = {"fp": fp}
        if design in fx_of:
            designs[design]["fx"] = read_fx(rp, fx_of[design], anims.get(f"animation.rpg.art.{design}.fx"))
    meta = {"source": "MMO RPG 애드온 RPG_RP (models/entity/rpg_weapons · textures/entity/rpg/weapons · attachables · animations/rpg_weapons)",
            "designs": designs, "weapons": dict(sorted(mapping.items()))}
    with open(os.path.join(ART, "designs.json"), "w", encoding="utf-8") as fh:
        json.dump(meta, fh, ensure_ascii=False, indent=1)
    print(f"imported {len(designs)} designs, {len(mapping)} weapon ids → {ART}")


def do_build():
    meta = json.load(open(os.path.join(ART, "designs.json"), encoding="utf-8"))
    out_models = os.path.join(ASSETS, "models", "item", "model")
    out_textures = os.path.join(ASSETS, "textures", "item", "model")
    for d in (out_models, out_textures):
        shutil.rmtree(d, ignore_errors=True)
        os.makedirs(d)
    report = {}
    for design, m in sorted(meta["designs"].items()):
        report[design] = convert(design, m, out_models, out_textures)
    # 아이템 정의: 모드에 있는 무기만 (items/*.json 이 있는 것)
    n = 0
    items = set()
    for f in sorted(glob.glob(os.path.join(ASSETS, "items", "*.json"))):
        wid = "rpg:" + os.path.basename(f)[:-5]
        design = meta["weapons"].get(wid)
        if design is None:
            continue
        items.add(wid)
        with open(f, "w", encoding="utf-8") as fh:
            json.dump(item_definition(wid, design), fh, ensure_ascii=False, indent=2)
            fh.write("\n")
        n += 1
    for design, r in report.items():
        print(f"{design:28s} {'J' if r['java'] else ' '} cubes {r['cubes']:3d} glow {r['glow']:2d} k {r['k']:.3f}  fp {r['fp']['rotation']} {r['fp']['translation']} {r['fp']['scale'][0]}  3p {r['tp']['rotation']} {r['tp']['translation']} {r['tp']['scale'][0]}"
              + (f"  fx {r['fx']['fp']} {r['fx_colors']}" if r.get("fx") else ""))
    print(f"{len(report)} models, {n} item definitions")
    write_fx_java(meta, report, items)
    write_reverse_java(report)
    write_hold_java(report)


def jf(v):
    return f"{float(v)!r}F"


def write_reverse_java(report):
    """뒤로 잡는 무기 (REVERSE) 의 손 자세 값 → ReverseGrip.java (공통 코드 — 모드 화면 · 뼈 몸 · 참격 궤적이 같이 씀)"""
    consts = [(d, r["reverse"]) for d, r in sorted(report.items()) if r.get("reverse")]
    assert consts, "뒤로 잡는 디자인이 없음"
    first = consts[0][1]
    for d, c in consts:  # 디자인이 달라도 같은 값 (같은 뼈대 · 같은 1인칭 자세)
        for key in first:
            assert np.allclose(c[key], first[key], atol=1e-6), (d, key, c[key], first[key])
    assert abs(first["axis"][0]) < 1e-9 and abs(first["grip"][2]) < 1e-9, first
    types = sorted({p.rstrip("_") for p in REVERSE})
    f5 = lambda v: f"{round(float(v), 5) + 0.0!r}F"
    vec = lambda v: ", ".join(f5(x) for x in v)
    cases = " || ".join(f'"{t}".equals(type)' for t in types)
    java = f'''package mmorpg.fabric.motion;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 2026-12-17 뒤로 잡는 무기 (역수 — 사용자 "모든 단검을 뒤로 들게 하자는가임"): 단검 — tools/weapon_models.py 가 만듦, 손으로 고치지 않음.
 * 무기 모델의 손 자세 (display) 가 뒤로 잡은 모습이라 쉴 때는 그대로 그리면 되고, 동작 중에만 여기 값으로 고쳐 잡음:
 * <ul>
 *   <li>3인칭: 동작이 뒤로 잡은 채 하는 것 (Motion.reverse — "tilt" 가 90° 를 넘음, 평타 dagger_x) 이 아니면 무게만큼 앞으로 돌려 잡음 — 손잡이 {{@link #GRIP}} 를
 *       지나는 축 {{@link #AXIS}} 둘레로 180° (오른팔 공간: 자바 모델 공간 칸 — x 왼쪽 · y 아래 · z 뒤, 팔 회전 전). 왼팔은 거울</li>
 *   <li>1인칭: 열쇠에 자세가 있으면 (blade · r · p) 앞으로 세워 든 자세 기준 그대로 — 쉬는 자세 (뒤로) 에서 거기까지 {{@link #FP_C}} 를 곱하고 손잡이를
 *       {{@link #FP_SHIFT}} 만큼 옮김 (MotionPoses.fpAt 이 열쇠마다 — Pose.fpQr · fpFwd). 아무것도 없는 열쇠 (동작의 처음 · 끝) 는 쉬는 자세 그대로</li>
 * </ul>
 */
public final class ReverseGrip {{
    private ReverseGrip() {{}}

    /** 뒤로 잡는 무기 종류인지 */
    public static boolean is(String type) {{
        return {cases};
    }}

    /** 뒤로 잡은 무기 끝의 각 (도 — 팔을 내린 채 앞에서 위로, 앞으로 잡으면 30): 뒤로 잡은 채 하는 동작의 "tilt" */
    public static final float TILT = {REVERSE_TILT}F;
    /** 3인칭 손잡이 · 돌리는 축 (오른팔 공간 — 왼팔은 x 를 뒤집음) */
    public static final Vector3f GRIP = new Vector3f({vec(first["grip"])});
    public static final Vector3f AXIS = new Vector3f({vec(first["axis"])});
    /** 1인칭 손잡이 (손 자리 기준 — 화면 공간 칸 · 오른손): 쉴 때 (뒤로) · 앞으로 세워 든 자세 */
    public static final Vector3f FP_GRIP = new Vector3f({vec(first["fpGrip"])});
    public static final Vector3f FP_GRIP_FORWARD = new Vector3f({vec(first["fpGripFwd"])});
    /** 1인칭: 앞으로 세워 든 자세의 손잡이 − 쉴 때의 손잡이 */
    public static final Vector3f FP_SHIFT = new Vector3f(FP_GRIP_FORWARD).sub(FP_GRIP);
    /** 1인칭: 쉬는 자세 (뒤로) → 앞으로 세워 든 자세 (오른손) */
    public static final Quaternionf FP_C = new Quaternionf({vec(first["fpC"])}).normalize();

    /** 3인칭: 무게 u (0 = 뒤로 · 1 = 앞으로) 만큼 고쳐 잡는 회전 — 오른팔은 날이 몸 바깥 (오른쪽) 으로 돌아 나가고 왼팔은 거울 */
    public static Quaternionf turn(boolean right, float u, Quaternionf out) {{
        float a = (float) Math.PI * Math.max(0F, Math.min(1F, u));
        return out.rotationAxis(right ? a : -a, right ? AXIS.x : -AXIS.x, AXIS.y, AXIS.z);
    }}

    /** 3인칭: 팔 공간 행렬 (손 자리 — 굽힘 · 비틀기 · 손목 뒤, 아이템 자리로 옮기기 전) 에 고쳐 잡기를 더함 */
    public static void turn(Matrix4f m, boolean right, float u) {{
        if (u <= 0F) return;
        float gx = right ? GRIP.x : -GRIP.x;
        m.translate(gx, GRIP.y, GRIP.z).rotate(turn(right, u, new Quaternionf())).translate(-gx, -GRIP.y, -GRIP.z);
    }}

    /** 3인칭: 팔 공간의 점 (무기 위의 점 — 뒤로 잡은 자리) 을 무게 u 만큼 고쳐 잡은 자리로 */
    public static Vector3f turn(Vector3f p, boolean right, float u) {{
        if (u <= 0F) return p;
        float gx = right ? GRIP.x : -GRIP.x;
        return turn(right, u, new Quaternionf()).transform(p.sub(gx, GRIP.y, GRIP.z)).add(gx, GRIP.y, GRIP.z);
    }}

    /** 1인칭 열쇠의 회전: 자세가 있는 열쇠 (세워 든 자세 → 동작 q) 를 쉬는 자세 (뒤로) 기준으로 — q · FP_C */
    public static Quaternionf fpKey(Quaternionf q, Quaternionf out) {{
        return out.set(q).mul(FP_C);
    }}
}}
'''
    out = os.path.join(ROOT, "src", "main", "java", "mmorpg", "fabric", "motion", "ReverseGrip.java")
    with open(out, "w", encoding="utf-8") as fh:
        fh.write(java)
    print(f"reverse grip: {len(consts)} designs ({', '.join(types)}) → {os.path.relpath(out, ROOT)}")


def write_hold_java(report):
    """2026-12-24 3인칭 바닐라 손 자세 (VANILLA_3P · BOW) 를 동작 중에 예전 자세로 돌려 잡는 값 → HoldTilt.java (공통 코드 — 뼈 몸 · 배우 · 모드 화면)"""
    by_type = {}
    for d, r in sorted(report.items()):
        h = r.get("hold")
        if not h or not h["changed"]:
            continue
        q = quat_xyzw(h["C"])
        prev = by_type.get(h["type"])
        if prev is not None:  # 종류가 같으면 같은 값 (같은 베드락 3인칭 자세)
            assert np.allclose(prev[0], q, atol=1e-6) and np.allclose(prev[1], h["grip"], atol=1e-6), (d, prev, q, h["grip"])
        by_type[h["type"]] = (q, h["grip"])
    assert by_type, "바닐라 3인칭으로 바꾼 종류가 없음"
    grips = [g for _, g in by_type.values()]
    assert all(np.allclose(g, grips[0], atol=1e-6) for g in grips), grips
    f5 = lambda v: f"{round(float(v), 5) + 0.0!r}F"
    vec = lambda v: ", ".join(f5(x) for x in v)
    groups = []  # 같은 회전끼리 한 상수
    for t, (q, _) in sorted(by_type.items()):
        for g in groups:
            if np.allclose(g[0], q, atol=1e-6):
                g[1].append(t)
                break
        else:
            groups.append((q, [t]))
    consts = "\n".join(f"    private static final Quaternionf Q{i} = new Quaternionf({vec(q)}).normalize(); // {' · '.join(ts)}"
                       for i, (q, ts) in enumerate(groups))
    cases = "\n".join("            case " + ", ".join('"' + t + '"' for t in ts) + f" -> Q{i};" for i, (q, ts) in enumerate(groups))
    java = HOLD_JAVA.replace("@GRIP@", vec(grips[0])).replace("@CONSTS@", consts).replace("@CASES@", cases)
    out = os.path.join(ROOT, "src", "main", "java", "mmorpg", "fabric", "motion", "HoldTilt.java")
    with open(out, "w", encoding="utf-8") as fh:
        fh.write(java)
    print(f"hold tilt: {', '.join(sorted(by_type))} → {os.path.relpath(out, ROOT)}")


HOLD_JAVA = """package mmorpg.fabric.motion;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 2026-12-24 3인칭 손 자세 = 바닐라 (사용자 "3인칭을 바닐라 무기 드는 기울기로 바꿔 활도 활 시위가 뒤로 가게") — tools/weapon_models.py 가 만듦, 손으로 고치지 않음.
 * 쉴 때는 무기 모델의 3인칭 display (칼 · 도끼 · 마검 · 망치 · 창 · 낫 · 홀 · 완드 = 바닐라 칼처럼 팔을 내린 채 앞에서 10° 아래 · 날이 아래, 활 = 세워 들고 시위가 뒤)
 * 그대로. 동작 (poses.json — 팔 풀기의 "tilt" 는 예전 자세 기준: 칼은 앞에서 위로 30°) 중에는 무게만큼 예전 자세로 돌려 잡음 — 손잡이 {@link #GRIP} 를 축으로
 * {@link #of} (오른팔 공간: 자바 모델 공간 칸 — x 왼쪽 · y 아래 · z 뒤, 팔 회전 전 · 아이템 자리로 옮기기 전). 왼팔은 거울. 단검 (뒤로 잡기) · 방패는 그대로
 */
public final class HoldTilt {
    private HoldTilt() {}

    /** 손잡이 (오른팔 공간 — 왼팔은 x 를 뒤집음) */
    public static final Vector3f GRIP = new Vector3f(@GRIP@);
@CONSTS@

    /** 무기 종류의 예전 자세로 돌리는 회전 (오른팔 · 지금 쉬는 자세 → 예전) — 바꾸지 않은 종류는 null */
    public static Quaternionf of(String type) {
        return switch (type == null ? "" : type) {
@CASES@
            default -> null;
        };
    }

    /** 무게 w (0 = 쉬는 자세 · 1 = 예전 자세) 만큼의 회전 — 왼팔은 거울 (x 축 반사: y · z 뒤집음) */
    public static Quaternionf turn(String type, boolean right, float w, Quaternionf out) {
        Quaternionf q = of(type);
        if (q == null || w <= 0F) return out.identity();
        Quaternionf to = right ? q : new Quaternionf(q.x, -q.y, -q.z, q.w);
        return out.identity().slerp(to, Math.min(1F, w));
    }

    /** 3인칭: 팔 공간 행렬 (손 자리 — 굽힘 · 비틀기 · 손목 뒤, 아이템 자리로 옮기기 전) 에 더함 */
    public static void apply(Matrix4f m, boolean right, String type, float w) {
        if (w <= 0F || of(type) == null) return;
        float gx = right ? GRIP.x : -GRIP.x;
        m.translate(gx, GRIP.y, GRIP.z).rotate(turn(type, right, w, new Quaternionf())).translate(-gx, -GRIP.y, -GRIP.z);
    }
}
"""


def rgb(c):
    return "0x" + "".join(f"{round(max(0.0, min(1.0, x)) * 255):02X}" for x in c)


def write_fx_java(meta, report, items):
    """영웅 · 초월 무기의 빛 알갱이 → WeaponFxData.java (클라이언트가 들고 있는 무기마다 fx 자리에서 뿌림)"""
    specs = []
    for design, r in sorted(report.items()):
        fx = meta["designs"][design].get("fx")
        if fx is None:
            assert r["fx"] is None, design
            continue
        assert r["fx"] is not None, f"{design}: 파티클은 있는데 fx 위치가 없음"
        fp, arm = r["fx"]["fp"], r["fx"]["arm"]
        if r.get("fx_colors"):  # 사용자 디자인 (자바 모델): fx 자리 상자의 빛나는 색 한 가지
            fx = dict(fx, colors=r["fx_colors"], cuts=[])
        cuts = "new float[] {" + ", ".join(jf(c) for c in fx["cuts"]) + "}"
        colors = "new int[] {" + ", ".join(rgb(c) for c in fx["colors"]) + "}"
        tex = fx["texture"].split(":", 1)[1]
        specs.append((design, f'    private static final Spec {design.upper()} = new Spec("{design}", {jf(fp[0])}, {jf(fp[1])}, {jf(fp[2])}, '
                              f'{jf(arm[0])}, {jf(arm[1])}, {jf(arm[2])},\n            {jf(fx["rate"])}, {jf(fx["radius"])}, {jf(fx["speed"])}, '
                              f'{jf(fx["accel"])}, {jf(fx["drag"])}, {jf(fx["life"])}, {jf(fx["size"])}, "{tex}", {cuts}, {colors});'))
    with_fx = {d for d, _ in specs}
    entries = [f'            Map.entry("{wid.split(":", 1)[1]}", {design.upper()})' for wid, design in sorted(meta["weapons"].items())
               if design in with_fx and wid in items]
    # 무기 스킨 (장식 — cosmetics.json 의 weapon 칸): 스킨 ID → 그 디자인의 빛 알갱이
    cosmetics = json.load(open(os.path.join(ROOT, "src", "main", "resources", "mmorpg", "cosmetics.json"), encoding="utf-8"))
    skins = [f'            Map.entry("{cid}", {it["design"].upper()})' for cid, it in sorted(cosmetics["items"].items())
             if it.get("slot") == "weapon" and it.get("design") in with_fx]
    body = "\n".join(line for _, line in specs)
    table = ",\n".join(entries)
    skin_table = ",\n".join(skins)
    java = f'''package mmorpg.fabric.client;

import java.util.Map;

/**
 * 무기 빛 알갱이 (애드온 영웅 · 초월 무기 attachable 의 fx 파티클 — RPG_RP/particles/rpg/weapon_fx) — tools/weapon_models.py 가 만듦, 손으로 고치지 않음.
 * 무기를 들고 있는 동안 무기의 fx 자리에서 초당 rate 개: 반지름 radius 공 안 아무 곳에서 바깥쪽으로 speed, 위로 accel 가속 · drag 끌림,
 * 반 크기 size 에서 수명 life 동안 줄어들어 사라짐. 색은 무작위 r 이 cuts[i] 보다 작으면 colors[i] (없으면 마지막 색).
 *
 * @param fpX  1인칭 fx 자리: 카메라 공간 (블록 — 오른쪽 +x · 위 +y · 앞 -z), 오른손 · 휘두르기 없음 · 손 시야 70
 * @param armX 3인칭 fx 자리: 오른팔 공간 (자바 모델 공간 블록 — 팔 축 기준 · 팔 회전 전, x 왼쪽 · y 아래 · z 뒤)
 */
public final class WeaponFxData {{
    private WeaponFxData() {{}}

    public record Spec(String design, float fpX, float fpY, float fpZ, float armX, float armY, float armZ, float rate, float radius, float speed,
            float accel, float drag, float life, float size, String texture, float[] cuts, int[] colors) {{}}

{body}

    /** 무기 ID (rpg: 뒤) → 빛 알갱이 */
    public static final Map<String, Spec> BY_ITEM = Map.ofEntries(
{table});

    /** 무기 스킨 (장식 ID — cosmetics.json) → 빛 알갱이 (없으면 스킨을 든 동안 빛 알갱이 없음) */
    public static final Map<String, Spec> BY_SKIN = Map.ofEntries(
{skin_table});
}}
'''
    out = os.path.join(ROOT, "src", "client", "java", "mmorpg", "fabric", "client", "WeaponFxData.java")
    with open(out, "w", encoding="utf-8") as fh:
        fh.write(java)
    print(f"weapon fx: {len(specs)} designs, {len(entries)} weapons, {len(skins)} skins → {os.path.relpath(out, ROOT)}")


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--import", dest="addon", help="애드온 폴더 (RPG_RP 가 있는 곳) 에서 원본을 가져옴")
    a = ap.parse_args()
    if a.addon:
        do_import(a.addon)
    do_build()
