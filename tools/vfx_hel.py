"""2026-11-28 한정 룬 헬헤임의 문 (사용자 "한정룬으로 헬의 힘을 쓰는 룬을 만들거임 … 이거는 잘 만들어야 함" → 고른 것: 컨셉 "헬헤임의 문" ·
헬 모습 "헬의 일부만 (하늘의 두 눈 — 보스 모델과 따로)" · 세기 "신급") 의 3D 물체 — tools/vfx_hd.py 의 HD 칠 (모델 좌표 셰이더) 그대로.
2026-11-29 도감 메모 "파도랑 창 없애고 망자들이 밖으로 엄청 많이 나가면서 폭딜을 넣는거로 하자" → 망자의 창 (hel_spear) 을 지우고 망자 (hel_dead) 를 더함.

색 (세계관 헬 — 몸의 오른쪽은 죽음 (검은 천 · 얼음빛 눈), 왼쪽은 삶 (보랏빛 천 · 보랏빛 눈), 금빛 장식): 뼈 (상아 · 보랏빛 그늘) · 검은 쇠 · 금 · 얼음빛 (죽은 쪽) ·
보랏빛 (산 쪽). 앞 (마주 보는 사람 쪽) = 모델 +Z, 보는 사람의 왼쪽 (−X) = 헬의 오른쪽 = 죽은 쪽 (얼음빛), 오른쪽 (+X) = 산 쪽 (보랏빛).

- hel_gate: 문 틀 — 검은 돌 받침 · 척추뼈를 쌓은 기둥 둘 (금 고리 · 앞면에 얼음빛 / 보랏빛 룬 줄) · 척추뼈 아치 (안팎 금 테) · 아치에서 돋은 얼음 가시 넷 ·
  해골 쐐기돌 (눈구멍 얼음빛 · 보랏빛 · 작은 금관) · 문지방 (굘 강의 얼음빛 줄). 쥔 곳 = 문지방 가운데 땅 (8, −16, 8) · 높이 48 (y −16 ~ 32) · 너비 36
  (x −10 ~ 26) · 문 구멍 x −2 ~ 18 · 아치 가운데 (8, 12) 안 반지름 10.
- hel_door_l · hel_door_r: 문짝 둘 (같은 좌표 — 틀과 겹쳐 놓음): 검은 쇠 널판 (위는 아치를 따라) · 금 띠 셋 · 뼈 징 · 가운데 눈 문양 (왼쪽 얼음빛 · 오른쪽 보랏빛).
  돌쩌귀 = (−2, −16, 8) · (18, −16, 8) — 서버가 그 점을 쥔 곳으로 돌림.
- hel_portal: 문 안 헬헤임 (아치 꼴 판 · 앞뒤 같은 그림): 검보랏빛 안개 소용돌이 · 아래 굘 강의 얼음빛 물결 · 먼 금빛 걀라르 다리 · 얼음빛 혼.
- dead_hand · dead_hand_grip: 망자의 손 (땅에서 솟음 — +Y 손끝 · 손바닥 +Z): 넋빛 살 (옅은 얼음빛 — 판 2, 잿빛 몹 옆에서도 보이게) · 빛나는 보랏빛 손톱 ·
  보랏빛 핏줄 · 헬의 검은 천 (얼음빛 단) · 금 팔찌. grip = 움켜쥔 손. 쥔 곳 = 팔 밑동 (8, −14, 8) · 손끝까지 약 38.
- hel_dead: 망자 (쇄도 — 문 안에서 떼로 쏟아져 나옴): 검은 천 두건 · 비명 지르는 넋빛 해골 (얼음빛 눈) · 앞으로 뻗은 넋빛 팔 (보랏빛 손톱) · 넋 꼬리.
  앞 = +Z · 쥔 곳 = 몸 가운데 (8, 4, 8) · 꼬리 끝 y −14.6 ~ 두건 끝 y 18.4.

  cd tools && python3 vfx_blocky.py --preview /tmp/hel hel_gate hel_door_l hel_portal dead_hand dead_hand_grip hel_dead
"""
import math

import numpy as np

import vfx_hd as hd
from vfx_hd import GOLD, HModel, Mat, STEEL, energy, factory, gem, local, metal, mixc, ramp, rgba, rime, sstep, wrap, bevel

BONE = ramp("#1A1424", "#352A3A", "#584A54", "#857870", "#B0A28E", "#D6C9AE", "#F0E6D0", "#FFFBF0")  # 뼈 (그늘은 보랏빛 · 밝은 쪽은 상아)
HEL_ICE = ramp("#071530", "#0F2F5E", "#1D5A98", "#3888CC", "#68B8EC", "#A8E0FF", "#E4F7FF", "#FFFFFF")  # 망자의 얼음빛 (죽은 쪽)
HEL_VIOLET = ramp("#14041F", "#2E0A4A", "#501682", "#7C2EBC", "#A860E6", "#D2A0FF", "#F0DEFF", "#FFFFFF")  # 산 자의 보랏빛 (산 쪽)
HEL_IRON = ramp("#060509", "#100D16", "#1B1624", "#2A2338", "#3E3452", "#58496E", "#7A6896", "#A694C2")  # 검은 쇠 (보랏빛이 도는)
ASH = ramp("#16121E", "#2C2734", "#4A4452", "#6C6676", "#918B9A", "#B6B0BE", "#D8D3DE", "#F3F0F6")  # 망자의 살 (잿빛 · 보랏빛 그늘 — 쇠처럼 보이지 않게)
GHOST = ramp("#141634", "#232A5C", "#38508E", "#5A80BE", "#86AEDE", "#B4D4F4", "#DCEEFF", "#F6FBFF")  # 망자의 넋빛 살 (판 2 — 옅은 얼음빛 · 그늘은 남보랏빛)
SHROUD = ramp("#050409", "#0D0A14", "#181220", "#251C30", "#352A44", "#4A3C5C")  # 헬의 검은 천
SPECTRE = ramp("#100C24", "#1C1A44", "#2A2E66", "#3C4A8E", "#5468B6", "#7590D8", "#A4BCF0")  # 망자의 옷 (넋빛 남색 — 2026-11-29 판 2: 검은 천은 떼로 모이면 검은 덩이로 보였음)
NAIL = ramp("#040306", "#0C0A10", "#18141E", "#2A2432", "#40384A")
GLACIER = ramp("#24406A", "#3C66A0", "#6A9ACC", "#A4CCEE", "#D6ECFF", "#F4FBFF", "#FFFFFF")  # 얼음 결정 (짙은 남빛 그늘 → 흰빛)


# ------------------------------------------------------------------ 셰이더

def crystal(pal, base=0.55, facets=3.0):
    """얼음 결정: 비스듬한 면 (번갈아 밝고 어둡게) · 모서리 흰빛 · 속의 빛 줄 · 반짝임"""
    @factory
    def mk(f, t):
        def fn(face, X, Y, Z, A, B):
            s, s0, s1, q, q0, q1 = local(face, X, Y, Z, f, t)
            sn = (s - s0) / max(s1 - s0, 1e-6)
            qn = (q - q0) / max(q1 - q0, 1e-6)
            band = np.floor((sn * facets + qn * 1.3) % 2)
            v = base + 0.12 * (band - 0.5) + 0.2 * qn
            v = v + 0.32 * (1 - sstep(0.0, 0.12, np.minimum(sn, 1 - sn)))
            v = v + 0.25 * np.exp(-((sn - 0.5 - 0.15 * (qn - 0.5)) / 0.07) ** 2)
            v = v + 0.18 * (np.sin(X * 7.0 + Y * 5.0 + Z * 3.0) > 0.96)
            if face == "up":
                v = v + 0.15
            elif face == "down":
                v = v - 0.15
            return rgba(pal(v))
        return fn
    return mk


def plank(pal, base=0.42, period=2.5, x0=-2.0):
    """검은 쇠 널판: 세로 널 (널마다 밝기가 조금씩 다름 · 사이 틈 어둡게) · 위쪽 빛 · 깎은 모서리"""
    @factory
    def mk(f, t):
        def fn(face, X, Y, Z, A, B):
            s, s0, s1, q, q0, q1 = local(face, X, Y, Z, f, t)
            k = np.floor((X - x0) / period)
            ph = ((X - x0) / period) % 1.0
            v = base + 0.06 * np.sin(k * 2.7 + 1.1) - 0.22 * (1 - sstep(0.0, 0.08, np.minimum(ph, 1 - ph)))
            v = v + 0.05 * np.sin(Y * 1.3 + k) + 0.04 * np.sin(Y * 4.1 + k * 3.1)
            qn = (q - q0) / max(q1 - q0, 1e-6)
            if face not in ("up", "down"):
                v = v + 0.1 * (qn - 0.5)
            v = v + bevel(face, X, Y, Z, f, t, bw=0.3, hi=0.12, lo=0.14)
            return rgba(pal(v))
        return fn
    return mk


def skin(pal, base=0.5, veins=None):
    """망자의 살: 마디 주름 (가로 띠) · 뼈가 비치는 등 · 깎은 모서리, veins = (램프, 세기) — 얼음빛 핏줄 무늬"""
    @factory
    def mk(f, t):
        def fn(face, X, Y, Z, A, B):
            s, s0, s1, q, q0, q1 = local(face, X, Y, Z, f, t)
            sn = (s - s0) / max(s1 - s0, 1e-6)
            v = base + 0.1 * np.sin(Y * 2.3 + X * 0.7) * 0.5 - 0.1 * np.abs(2 * sn - 1) ** 2
            v = v + 0.08 * np.exp(-((sn - 0.5) / 0.18) ** 2)
            if face == "up":
                v = v + 0.12
            elif face == "down":
                v = v - 0.14
            v = v + bevel(face, X, Y, Z, f, t, bw=0.25, hi=0.12, lo=0.16)
            rgb = pal(v)
            if veins is not None:
                vp, k = veins
                n = np.abs(np.sin(Y * 1.9 + np.sin(X * 2.2 + Z * 1.7) * 1.6)) < 0.11
                rgb = mixc(rgb, vp(0.8), n * k)
            return rgba(rgb)
        return fn
    return mk


# ------------------------------------------------------------------ 모양 도움

def seg_plane(m, fn, plane, p0, ang, L, w, t, name, d=None):
    """plane 면 (\"yz\" — 각 = +Y 에서 +Z 쪽 · \"xy\" — 각 = +X 에서 +Y 쪽 (반시계)) 의 점 p0 에서 ang 도 쪽으로 길이 L 의 막대 (너비 w · 두께 t):
    상자의 긴 축을 둘 중 가까운 축으로 골라 돌림은 −45° ~ 45° 안 (마크 모델 요소의 한계)"""
    a = math.radians(ang)
    if plane == "yz":
        dy, dz = math.cos(a), math.sin(a)
        cy, cz = p0[1] + dy * L / 2, p0[2] + dz * L / 2
        cx = p0[0]
        r = ang
        # 긴 축 Y (각 −45 ~ 45 · 135 ~ 225) 또는 Z
        rr = ((r + 180) % 360) - 180
        if -45 <= rr <= 45 or rr >= 135 or rr <= -135:
            rot = rr if -45 <= rr <= 45 else (rr - 180 if rr > 0 else rr + 180)
            f, tt = (cx - w / 2, cy - L / 2, cz - t / 2), (cx + w / 2, cy + L / 2, cz + t / 2)
        else:
            rot = rr - 90 if rr > 0 else rr + 90
            f, tt = (cx - w / 2, cy - t / 2, cz - L / 2), (cx + w / 2, cy + t / 2, cz + L / 2)
        # 마크의 x 축 돌림 (+) = y 가 −z 쪽으로 (오른손 · x 축에서 볼 때 반시계): +Y 에서 +Z 쪽 각은 음의 돌림
        m.hbox(fn, f, tt, rot=("x", -rot, (cx, cy, cz)) if abs(rot) > 1e-6 else None, name=name, d=d)
        return (p0[0], p0[1] + dy * L, p0[2] + dz * L)
    dx, dy = math.cos(a), math.sin(a)
    cx, cy = p0[0] + dx * L / 2, p0[1] + dy * L / 2
    cz = p0[2]
    rr = ((ang + 180) % 360) - 180
    if -45 <= rr <= 45 or rr >= 135 or rr <= -135:
        rot = rr if -45 <= rr <= 45 else (rr - 180 if rr > 0 else rr + 180)
        f, tt = (cx - L / 2, cy - w / 2, cz - t / 2), (cx + L / 2, cy + w / 2, cz + t / 2)
    else:
        rot = rr - 90 if rr > 0 else rr + 90
        f, tt = (cx - w / 2, cy - L / 2, cz - t / 2), (cx + w / 2, cy + L / 2, cz + t / 2)
    m.hbox(fn, f, tt, rot=("z", rot, (cx, cy, cz)) if abs(rot) > 1e-6 else None, name=name, d=d)
    return (p0[0] + dx * L, p0[1] + dy * L, p0[2])


def arc_boxes(m, fn, c, R, wr, z0, z1, angles, L, name, d=None):
    """XY 면 호 (Z 축 둘레 — 가운데 c · 반지름 R · 띠 너비 wr): angles (도 — +X 에서 반시계) 마다 접선 상자 (길이 L)"""
    cx, cy = c
    for thd in angles:
        a = math.radians(thd)
        px, py = cx + R * math.cos(a), cy + R * math.sin(a)
        tang = (thd + 90.0) % 180.0
        if tang > 90.0 + 1e-6:
            tang -= 180.0
        if abs(tang) <= 45.0 + 1e-6:
            f, t = (px - L / 2, py - wr / 2, z0), (px + L / 2, py + wr / 2, z1)
            ang = tang
        else:
            f, t = (px - wr / 2, py - L / 2, z0), (px + wr / 2, py + L / 2, z1)
            ang = tang - 90.0 if tang > 0 else tang + 90.0
        m.hbox(fn, f, t, rot=("z", ang, (px, py, (z0 + z1) / 2)) if abs(ang) > 1e-6 else None, name=name, d=d)


# ------------------------------------------------------------------ 문 틀

GATE_C = (8.0, 12.0)  # 아치 가운데
GATE_RIN = 10.0
GATE_ROUT = 18.0


def hel_gate():
    m = HModel("hel_gate", "헬헤임의 문 틀 (2026-11-28 HD — 척추뼈 기둥 · 척추뼈 아치 · 금 테 · 얼음 가시 · 고드름 · 해골 쐐기돌 · 금관 · 굘 강의 문지방)", d=3.0)
    bone = metal(BONE, base=0.56, groove=0.5, bw=0.32)
    bone_l = metal(BONE, base=0.64, top=0.22, bw=0.26)
    joint = metal(SHROUD, base=0.45, top=0.15, bw=0.2)
    gold = metal(GOLD, base=0.6, top=0.22, groove=0.5, bw=0.18)
    gold_s = metal(GOLD, base=0.66, top=0.22, bw=0.14)
    stone = metal(HEL_IRON, base=0.4, top=0.2, groove=0.62, bw=0.3)
    ice = crystal(GLACIER, 0.5)
    # 받침 (검은 돌 · 윗모서리 금 테 · 앞면 얼음빛 / 보랏빛 룬 점)
    for side, (x0, x1) in ((-1, (-12.0, 0.0)), (1, (16.0, 28.0))):
        m.hbox(stone, (x0, -16.0, 3.0), (x1, -11.2, 13.0), name="stone")
        m.hbox(gold_s, (x0 - 0.2, -11.6, 2.8), (x1 + 0.2, -11.0, 13.2), name="gold")
        pal = HEL_ICE if side < 0 else HEL_VIOLET
        cx = (x0 + x1) / 2
        m.hbox(gem(pal, 0.56), (cx - 1.0, -14.6, 12.9), (cx + 1.0, -12.6, 13.3), rot=("z", 45, (cx, -13.6, 13.1)), name="rune")
    # 문지방 (검은 돌 · 앞 가장자리 굘 강의 얼음빛 줄)
    m.hbox(stone, (0.0, -16.0, 4.0), (16.0, -15.0, 12.0), name="stone")
    m.hbox(energy(HEL_ICE, axis="x", c=8.0, half=8.0, ylo=-15.6, yhi=-15.0, fade=0.0), (0.0, -15.5, 12.0), (16.0, -15.05, 12.35), name="rune")
    # 기둥: 척추뼈 (뼈 마디 · 검은 이음) · 바깥으로 돋은 가시 돌기 · 금 고리 · 앞면 룬 줄 (보는 사람 왼쪽 = 죽은 쪽 얼음빛 · 오른쪽 = 산 쪽 보랏빛)
    for side, (x0, x1) in ((-1, (-10.0, -2.0)), (1, (18.0, 26.0))):
        y = -11.0
        k = 0
        while y < 11.0:
            h = 3.3
            y1 = min(y + h, 11.0)
            m.hbox(bone, (x0, y, 4.6), (x1, y1, 11.4), name="bone")
            # 가시 돌기 (바깥 옆으로 — 마디마다)
            ox = x0 if side < 0 else x1
            seg_plane(m, bone_l, "xy", (ox, y + h * 0.5, 8.0), 180 - 25 if side < 0 else 25, 3.0, 1.5, 3.2, "bone")
            y = y1
            if y < 11.0 - 0.4:
                m.hbox(joint, (x0 + 0.9, y, 5.6), (x1 - 0.9, y + 0.9, 10.4), name="joint")
                y += 0.9
            k += 1
        pal = HEL_ICE if side < 0 else HEL_VIOLET
        cx = (x0 + x1) / 2
        m.hbox(energy(pal, axis="x", c=cx, half=0.55, ylo=-9.0, yhi=9.5, fade=0.15), (cx - 0.55, -9.0, 11.4), (cx + 0.55, 9.5, 11.75), name="rune")
        m.hbox(energy(pal, axis="x", c=cx, half=0.55, ylo=-9.0, yhi=9.5, fade=0.15), (cx - 0.55, -9.0, 4.25), (cx + 0.55, 9.5, 4.6), name="rune")
        m.hbox(gold, (x0 - 0.6, 11.0, 3.8), (x1 + 0.6, 12.4, 12.2), name="gold")
        m.hbox(gold, (x0 - 0.4, -11.0, 4.0), (x1 + 0.4, -10.0, 12.0), name="gold")
        # 밑동의 얼음 결정 (바깥 앞 · 뒤)
        bx = x0 - 0.5 if side < 0 else x1 + 0.5
        for (zz, ang, L) in ((11.0, 90 + side * -28, 5.0), (5.5, 90 + side * -40, 4.0)):
            seg_plane(m, ice, "xy", (bx, -11.2, zz), ang, L, 1.9, 1.9, "ice")
    # 아치: 검은 바탕 띠 · 척추뼈 마디 아홉 · 안팎 금 테
    arc_boxes(m, joint, GATE_C, 14.0, 7.0, 5.2, 10.8, [k * 10 + 5 for k in range(18)], 2 * math.pi * 14 / 36 * 1.12, "joint")
    arc_boxes(m, bone, GATE_C, 14.0, 7.6, 4.6, 11.4, [k * 20 + 10 for k in range(9)], 2 * math.pi * 14 / 18 * 0.82, "bone")
    arc_boxes(m, gold_s, GATE_C, GATE_RIN + 0.3, 0.9, 4.0, 12.0, [k * 12 + 6 for k in range(15)], 2 * math.pi * (GATE_RIN + 0.3) / 30 * 1.12, "gold")
    arc_boxes(m, gold_s, GATE_C, GATE_ROUT - 0.3, 0.8, 4.3, 11.7, [k * 10 + 5 for k in range(18)], 2 * math.pi * (GATE_ROUT - 0.3) / 36 * 1.1, "gold")
    # 아치의 얼음빛 · 보랏빛 룬 점 (마디마다 앞면 — 왼쪽 반은 얼음빛, 오른쪽 반은 보랏빛)
    for k in range(9):
        thd = k * 20 + 10
        if 80 < thd < 100:
            continue
        a = math.radians(thd)
        px, py = GATE_C[0] + 14.0 * math.cos(a), GATE_C[1] + 14.0 * math.sin(a)
        pal = HEL_VIOLET if thd < 90 else HEL_ICE
        m.hbox(gem(pal, 0.56), (px - 0.7, py - 0.7, 11.35), (px + 0.7, py + 0.7, 11.75), rot=("z", 45, (px, py, 11.55)), name="rune")
    # 아치에서 돋은 얼음 가시 (바깥으로 — 쐐기돌 자리는 비움)
    for (thd, L, w) in ((24, 6.0, 2.2), (52, 5.4, 2.0), (128, 5.4, 2.0), (156, 6.0, 2.2)):
        a = math.radians(thd)
        p0 = (GATE_C[0] + (GATE_ROUT - 1.0) * math.cos(a), GATE_C[1] + (GATE_ROUT - 1.0) * math.sin(a), 8.0)
        seg_plane(m, ice, "xy", p0, thd, L, w, w, "ice")
        seg_plane(m, ice, "xy", (p0[0], p0[1], 8.0), thd + 16, L * 0.6, w * 0.7, w * 0.7, "ice")
    # 아치 안쪽에 매달린 고드름 (안 금 테 아래 — 아래를 향함)
    for (thd, L) in ((30, 3.2), (58, 4.4), (75, 2.6), (105, 2.6), (122, 4.4), (150, 3.2)):
        a = math.radians(thd)
        p0 = (GATE_C[0] + (GATE_RIN - 0.2) * math.cos(a), GATE_C[1] + (GATE_RIN - 0.2) * math.sin(a), 8.0)
        seg_plane(m, ice, "xy", p0, -90 + (thd - 90) * 0.15, L, 1.3, 1.3, "ice")
        seg_plane(m, ice, "xy", (p0[0] + 0.9 * (1 if thd < 90 else -1), p0[1], 9.6), -90, L * 0.55, 0.9, 0.9, "ice")
    # 해골 쐐기돌: 둥근 머리 (넓은 아래 · 좁은 위) · 눈두덩 · 깊은 눈구멍 (보는 사람 왼쪽 얼음빛 · 오른쪽 보랏빛 눈빛) · 광대 · 코 구멍 · 이 · 작은 금관
    sk = metal(BONE, base=0.66, top=0.2, bw=0.45)
    sk2 = metal(BONE, base=0.6, top=0.2, bw=0.35)
    dark = metal(SHROUD, base=0.22, top=0.05, bw=0.1)
    m.hbox(sk, (4.6, 23.2, 4.2), (11.4, 28.4, 12.2), name="skull")
    m.hbox(sk, (5.3, 28.4, 4.8), (10.7, 29.6, 11.6), name="skull")
    m.hbox(sk2, (3.9, 23.6, 6.0), (4.6, 26.6, 11.0), name="skull")
    m.hbox(sk2, (11.4, 23.6, 6.0), (12.1, 26.6, 11.0), name="skull")
    m.hbox(sk2, (4.9, 26.7, 12.1), (11.1, 27.5, 12.75), name="brow")
    for (x0, x1, pal) in ((5.1, 7.5, HEL_ICE), (8.5, 10.9, HEL_VIOLET)):
        m.hbox(dark, (x0, 24.5, 12.15), (x1, 26.7, 12.45), name="socket")
        xm = (x0 + x1) / 2
        m.hbox(gem(pal, 0.62), (xm - 0.55, 25.05, 12.3), (xm + 0.55, 26.15, 12.6), rot=("z", 45, (xm, 25.6, 12.45)), name="eye")
    m.hbox(sk2, (4.8, 23.4, 11.9), (6.4, 24.4, 12.5), name="cheek")
    m.hbox(sk2, (9.6, 23.4, 11.9), (11.2, 24.4, 12.5), name="cheek")
    m.hbox(dark, (7.55, 23.35, 12.15), (8.45, 24.5, 12.4), name="socket")
    m.hbox(sk2, (5.6, 21.2, 5.2), (10.4, 23.2, 11.6), name="jaw")
    for i in range(5):
        tx = 5.95 + i * 0.86
        m.hbox(metal(BONE, base=0.8, top=0.1, bw=0.2), (tx, 21.6, 11.55), (tx + 0.66, 23.3, 11.85), name="tooth")
    m.hbox(gold, (4.9, 29.3, 5.0), (11.1, 30.3, 11.4), name="crown")
    for (px, h) in ((5.8, 1.3), (8.0, 1.7), (10.2, 1.3)):
        top = min(32.0, 30.3 + h)
        m.hbox(gold_s, (px - 0.55, 30.3, 7.5), (px + 0.55, top, 8.6), name="crown")
        m.hbox(gem(HEL_VIOLET if px > 8 else HEL_ICE if px < 8 else hd.RUBY, 0.6), (px - 0.35, top - 0.9, 8.55), (px + 0.35, top - 0.2, 8.95), name="gem")
    return m


# ------------------------------------------------------------------ 문짝

def door_cols(x0, x1, n):
    """문짝 널 기둥 (x 범위 · 위 끝 y — 아치를 따라)"""
    out = []
    w = (x1 - x0) / n
    for i in range(n):
        a, b = x0 + i * w, x0 + (i + 1) * w
        xm = (a + b) / 2
        dx = abs(xm - GATE_C[0])
        top = GATE_C[1] + math.sqrt(max(0.0, GATE_RIN ** 2 - dx ** 2)) - 0.3
        out.append((a, b, top))
    return out


def hel_door(side):
    """side −1 = 왼쪽 (보는 사람 — 죽은 쪽: 얼음빛 눈 문양) · +1 = 오른쪽 (산 쪽 — 보랏빛)"""
    name = "hel_door_l" if side < 0 else "hel_door_r"
    m = HModel(name, "헬헤임의 문 문짝 (2026-11-28 HD — 검은 쇠 널 · 금 띠 · 뼈 징 · 눈 문양 %s)" % ("얼음빛" if side < 0 else "보랏빛"), d=3.0)
    pal = HEL_ICE if side < 0 else HEL_VIOLET
    x0, x1 = (-2.0, 8.0) if side < 0 else (8.0, 18.0)
    z0, z1 = 7.2, 8.8
    pl = plank(HEL_IRON, 0.42, 2.5, x0)
    for (a, b, top) in door_cols(x0, x1, 4):
        m.hbox(pl, (a, -15.0, z0), (b, top, z1), name="plank")
    gold = metal(GOLD, base=0.6, top=0.22, bw=0.16)
    # 가운데 맞닿는 쪽 금 테 · 바깥 (돌쩌귀) 쪽 검은 쇠 테
    ex = (x1 - 0.7, x1) if side < 0 else (x0, x0 + 0.7)
    m.hbox(gold, (ex[0], -15.0, z0 - 0.25), (ex[1], GATE_C[1] + GATE_RIN - 0.4, z1 + 0.25), name="gold")
    hx = (x0, x0 + 0.8) if side < 0 else (x1 - 0.8, x1)
    m.hbox(metal(HEL_IRON, base=0.55, top=0.2, bw=0.2), (hx[0], -15.0, z0 - 0.2), (hx[1], GATE_C[1] + 4.0, z1 + 0.2), name="iron")
    # 금 띠 셋 + 뼈 징
    stud = metal(BONE, base=0.7, top=0.22, bw=0.4)
    for y in (-10.5, -1.0, 8.5):
        m.hbox(gold, (x0, y, z0 - 0.3), (x1, y + 1.2, z1 + 0.3), name="gold")
        for i in range(3):
            sx = x0 + 1.6 + i * 3.4
            for (za, zb) in ((z1 + 0.3, z1 + 0.85), (z0 - 0.85, z0 - 0.3)):
                m.hbox(stud, (sx - 0.5, y + 0.1, za), (sx + 0.5, y + 1.1, zb), name="stud")
    # 널 위 끝 금 테 (아치를 따라)
    for (a, b, top) in door_cols(x0, x1, 4):
        m.hbox(gold, (a, top - 0.6, z0 - 0.2), (b, top, z1 + 0.2), name="gold")
    # 헬의 눈 문양 (앞뒤): 가로로 누운 눈 (위아래 눈꺼풀 금 테 · 가운데 빛나는 눈동자) · 위아래로 뻗은 룬 줄 · 끝 갈래
    cx = (x0 + x1) / 2
    for (za, zb) in ((z1, z1 + 0.3), (z0 - 0.3, z0)):
        zm = (za + zb) / 2
        e = energy(pal, axis="x", c=cx, half=0.4, ylo=-8.5, yhi=6.5, fade=0.0)
        m.hbox(e, (cx - 0.4, -8.5, za), (cx + 0.4, -3.4, zb), name="rune")
        m.hbox(e, (cx - 0.4, 1.0, za), (cx + 0.4, 6.5, zb), name="rune")
        for sgn in (-1, 1):
            seg_plane(m, gold, "xy", (cx - 3.2, -1.2, zm), sgn * 24, 3.5, 0.55, zb - za + 0.1, "gold")
            seg_plane(m, gold, "xy", (cx + 3.2, -1.2, zm), 180 - sgn * 24, 3.5, 0.55, zb - za + 0.1, "gold")
        m.hbox(metal(SHROUD, base=0.25), (cx - 2.2, -2.2, za), (cx + 2.2, -0.2, zb), name="eye")
        m.hbox(gem(pal, 0.62), (cx - 1.0, -2.2, za + 0.02), (cx + 1.0, -0.2, zb + 0.05), name="eye")
        for sgn in (-1, 1):
            seg_plane(m, e, "xy", (cx, 5.2, zm), 90 + sgn * 38, 2.6, 0.7, zb - za, "rune")
            seg_plane(m, e, "xy", (cx, -7.4, zm), -90 + sgn * 38, 2.4, 0.7, zb - za, "rune")
    return m


# ------------------------------------------------------------------ 문 안 헬헤임

def portal_img(w, h, ss=2):
    """문 구멍 (x −2 ~ 18 · y −15 ~ 22 — 위는 아치) 의 헬헤임: 검보랏빛 안개 소용돌이 · 가운데 아래 얼음빛 빛 · 굘 강 · 먼 금빛 다리 · 얼음빛 혼"""
    W, Hh = w * ss, h * ss
    xs = -2.0 + (np.arange(W) + 0.5) / W * 20.0
    ys = 22.0 - (np.arange(Hh) + 0.5) / Hh * 37.0
    X, Y = np.meshgrid(xs, ys)
    inside = (Y <= GATE_C[1]) | ((X - GATE_C[0]) ** 2 + (Y - GATE_C[1]) ** 2 <= (GATE_RIN - 0.1) ** 2)
    cx, cy = 8.0, 2.0
    dx, dy = (X - cx) / 10.0, (Y - cy) / 14.0
    r = np.hypot(dx, dy)
    th = np.arctan2(dy, dx)
    swirl = 0.5 + 0.5 * np.sin(th * 3.0 + r * 9.0 - 0.6)
    swirl2 = 0.5 + 0.5 * np.sin(th * 5.0 - r * 13.0 + 1.7)
    mist = 0.5 + 0.25 * np.sin(X * 0.9 + Y * 0.37) + 0.25 * np.sin(X * 0.31 - Y * 0.83 + 2.0)
    deep = np.array([0.03, 0.012, 0.06])
    vio = np.array([0.26, 0.08, 0.46])
    vio2 = np.array([0.5, 0.22, 0.78])
    icec = np.array([0.42, 0.78, 1.0])
    white = np.array([0.92, 0.98, 1.0])
    col = np.broadcast_to(deep, X.shape + (3,)).copy()
    col = mixc(col, vio, np.clip((1 - r) * 0.9 * (0.45 + 0.55 * swirl), 0, 1))
    col = mixc(col, vio2, np.clip(sstep(0.55, 0.95, swirl2) * (1 - sstep(0.2, 0.95, r)) * 0.55, 0, 1))
    col = mixc(col, deep, np.clip(sstep(0.6, 1.25, r) * 0.85 * mist, 0, 1))
    # 가운데 아래 얼음빛 빛 (저편)
    glow = np.exp(-(((X - cx) / 3.2) ** 2 + ((Y - (cy - 3.0)) / 4.2) ** 2))
    col = mixc(col, icec, np.clip(glow * 0.85, 0, 1))
    col = mixc(col, white, np.clip(np.exp(-(((X - cx) / 1.1) ** 2 + ((Y - (cy - 3.0)) / 1.6) ** 2)) * 0.9, 0, 1))
    # 먼 금빛 다리 (걀라르 다리 — 가는 금빛 호)
    bridge = np.abs(Y - (-5.2 + 2.6 * (1 - ((X - cx) / 8.5) ** 2))) < 0.28
    col = mixc(col, np.array([1.0, 0.78, 0.32]), bridge * (np.abs(X - cx) < 8.0) * 0.85)
    # 굘 강 (아래 — 얼음빛 물결 띠)
    river = sstep(-8.5, -11.0, Y) * (1 - sstep(-14.0, -15.0, Y))
    # 물결: 가로로 흐르는 결 (여러 주기를 겹친 가는 띠 — 지그재그가 되지 않게) · 저편 빛이 비친 줄
    flow = np.sin(Y * 5.3 + np.sin(X * 0.7) * 0.9) * 0.5 + np.sin(Y * 11.0 + X * 0.35 + 1.3) * 0.3 + np.sin(X * 0.21 + Y * 2.1) * 0.2
    wav = 0.5 + 0.5 * flow
    col = mixc(col, mixc(np.array([0.06, 0.16, 0.36]), icec, wav * 0.8), river * 0.92)
    refl = np.exp(-((X - cx) / 2.2) ** 2) * (wav > 0.62)
    col = mixc(col, white, river * refl * 0.75)
    # 얼음빛 혼 (작은 빛 알갱이)
    rng = np.random.default_rng(1228)
    for _ in range(26):
        px, py = rng.uniform(-1.0, 17.0), rng.uniform(-8.0, 19.0)
        s = rng.uniform(0.18, 0.4)
        d2 = ((X - px) ** 2 + (Y - py) ** 2) / s ** 2
        c = icec if rng.uniform() < 0.6 else np.array([0.78, 0.6, 1.0])
        col = mixc(col, c, np.clip(np.exp(-d2) * 0.9, 0, 1))
        col = mixc(col, white, np.clip(np.exp(-d2 * 4) * 0.9, 0, 1))
    # 테두리 쪽 짙게 (깊이)
    edge = np.minimum(np.minimum(X - (-2.0), 18.0 - X), np.where(Y <= GATE_C[1], 99.0, GATE_RIN - np.hypot(X - GATE_C[0], Y - GATE_C[1])))
    col = mixc(col, deep, np.clip(1 - sstep(0.0, 2.2, edge), 0, 1) * 0.8)
    img = np.concatenate([col, inside.astype(float)[..., None]], -1)
    return hd.down(img, ss)


def hel_portal():
    m = HModel("hel_portal", "헬헤임의 문 안 (2026-11-28 HD — 검보랏빛 안개 소용돌이 · 저편 얼음빛 · 금빛 걀라르 다리 · 굘 강 · 혼)", d=6.0)
    w, h = int(round(20 * 6.0)), int(round(37 * 6.0))
    img = portal_img(w, h)
    m.mat("portal", Mat(hd.img_paint(img, ("north", "south")), glow=True))
    m.box("portal", (-2.0, -15.0, 7.95), (18.0, 22.0, 8.05), faces=["north", "south"])
    return m


# ------------------------------------------------------------------ 망자의 손

def dead_hand(grip=False):
    """판 2 (CI 46161330037 — 잿빛 살 · 가는 손가락은 드라우그 같은 잿빛 몹 옆에서 묻혀 거의 안 보였음): 망자의 넋빛 살 (옅은 얼음빛 — 그늘은 남보랏빛) ·
    굵은 손 (손바닥 7.2 · 손가락 1.5) · 빛나는 보랏빛 손톱 · 보랏빛 핏줄 · 헬의 검은 천 (얼음빛 단) · 금 팔찌"""
    name = "dead_hand_grip" if grip else "dead_hand"
    m = HModel(name, "망자의 손 (2026-11-28 HD 판 2 — 넋빛 살 · 빛나는 보랏빛 손톱 · 보랏빛 핏줄 · 헬의 검은 천 · 얼음빛 단 · 금 팔찌%s)" % (" · 움켜쥠" if grip else ""), d=4.4)
    arm_s = skin(GHOST, 0.5, veins=(HEL_VIOLET, 0.85))
    hand_s = skin(GHOST, 0.6)
    fing = skin(GHOST, 0.64)
    nail = gem(HEL_VIOLET, 0.62)
    cloth = wrap(SHROUD, period=1.7, slope=0.9)
    hem = metal(HEL_ICE, base=0.7, top=0.2, bw=0.12)
    # 팔뚝 (밑동은 땅속 — 천이 감김 · 얼음빛 단) · 손목 금 팔찌
    m.hbox(arm_s, (5.6, -14.0, 6.0), (10.4, -2.5, 10.0), name="arm")
    m.hbox(arm_s, (5.8, -2.5, 6.2), (10.2, 4.0, 9.8), name="arm")
    m.hbox(cloth, (5.1, -14.0, 5.5), (10.9, -6.2, 10.5), name="cloth")
    m.hbox(cloth, (5.2, -6.2, 5.6), (8.2, -4.6, 10.4), name="cloth")
    m.hbox(cloth, (8.6, -6.2, 5.6), (10.8, -3.6, 10.4), name="cloth")
    m.hbox(hem, (5.0, -6.9, 5.4), (11.0, -6.1, 10.6), name="hem")
    m.hbox(energy(HEL_VIOLET, axis="x", c=8.0, half=0.4, ylo=-4.4, yhi=3.4, fade=0.1), (7.6, -4.4, 9.8), (8.4, 3.4, 9.95), name="vein")
    m.hbox(energy(HEL_VIOLET, axis="x", c=8.0, half=0.4, ylo=-4.4, yhi=3.4, fade=0.1), (7.6, -4.4, 6.05), (8.4, 3.4, 6.2), name="vein")
    m.hbox(metal(GOLD, base=0.6, top=0.22, bw=0.14), (5.5, 3.6, 5.9), (10.5, 4.8, 10.1), name="gold")
    m.hbox(gem(HEL_VIOLET, 0.6), (7.4, 3.75, 10.05), (8.6, 4.65, 10.4), name="gem")
    m.hbox(gem(HEL_ICE, 0.6), (7.4, 3.75, 5.6), (8.6, 4.65, 5.95), name="gem")
    # 손바닥 (앞 = +Z) · 손등 마디뼈
    m.hbox(hand_s, (4.4, 4.8, 6.4), (11.6, 11.4, 9.6), name="palm")
    for i in range(4):
        kx = 5.3 + i * 1.8
        m.hbox(metal(GHOST, base=0.72, top=0.18, bw=0.2), (kx - 0.6, 10.2, 6.0), (kx + 0.6, 11.3, 6.5), name="knuckle")
    # 손가락 넷 (가운데가 김) · 엄지
    lens = ((4.2, 3.3, 2.6), (4.8, 3.7, 2.9), (5.0, 3.8, 3.0), (4.4, 3.4, 2.6))
    spread = (-9.0, -3.0, 3.0, 9.0)
    for i in range(4):
        x = 5.3 + i * 1.8
        L = lens[i]
        if grip:
            angs = (40.0, 105.0, 160.0)
        else:
            angs = (6.0, 18.0, 32.0)
        p = (x, 11.2, 8.0)
        if not grip:
            p = (x + spread[i] * 0.05, 11.2, 8.0)
        for j in range(3):
            w = 1.5 - j * 0.14
            p = seg_plane(m, fing, "yz", p, angs[j], L[j], w, w, "finger")
        # 손톱 (끝 마디 끝 — 빛나는 보랏빛)
        a = math.radians(angs[2])
        tip = p
        back = (tip[0], tip[1] - math.cos(a) * 1.1, tip[2] - math.sin(a) * 1.1)
        seg_plane(m, nail, "yz", back, angs[2], 1.6, 1.3, 1.34, "nail")
    # 엄지 (손바닥 바깥에서 앞 · 위로)
    if grip:
        p = (4.2, 6.2, 8.6)
        p = seg_plane(m, fing, "yz", p, 70.0, 3.1, 1.6, 1.6, "finger")
        p = seg_plane(m, fing, "yz", (p[0] + 0.7, p[1], p[2]), 100.0, 2.4, 1.45, 1.45, "finger")
        seg_plane(m, nail, "yz", (p[0] + 0.7, p[1], p[2] - 0.7), 100.0, 1.3, 1.2, 1.2, "nail")
    else:
        p = (4.4, 6.6, 8.2)
        p = seg_plane(m, fing, "xy", p, 140.0, 3.6, 1.65, 1.65, "finger")
        p = seg_plane(m, fing, "xy", p, 118.0, 2.9, 1.45, 1.45, "finger")
        seg_plane(m, nail, "xy", p, 100.0, 1.4, 1.25, 1.3, "nail")
    return m


# ------------------------------------------------------------------ 망자 (쇄도)

def hel_dead():
    """2026-11-29 망자 (사용자 도감 메모 "파도랑 창 없애고 망자들이 밖으로 엄청 많이 나가면서 폭딜을 넣는거로 하자" — 문에서 쏟아져 나오는 망자 떼의 하나):
    헬의 검은 천 두건 · 비명을 지르는 넋빛 해골 (얼음빛으로 빛나는 눈 · 벌린 턱) · 검은 천 옷 (가슴에 보랏빛 룬 · 얼음빛 단) · 앞으로 뻗은 넋빛 팔 (보랏빛 손톱 ·
    한 손목에 끊긴 검은 쇠 고랑) · 다리 대신 뒤로 흐르는 넋 꼬리 (검은 천 → 끝은 옅은 넋빛). 앞 = +Z (날아가는 쪽) · 쥔 곳 = 몸 가운데 (8, 4, 8) ·
    꼬리 끝 y −14.6 ~ 두건 끝 y 18.4 (약 33)"""
    m = HModel("hel_dead", "망자 (2026-11-29 HD 판 2 — 헬의 검은 천 두건 · 넋빛 남색 옷 · 비명 지르는 넋빛 해골 · 얼음빛 눈 · 뻗은 넋빛 팔 · 보랏빛 손톱 · 끊긴 고랑 · 넋 꼬리)", d=4.0)
    hood = wrap(SHROUD, period=1.6, slope=0.9)
    cloth = wrap(SPECTRE, period=1.6, slope=0.9)  # 판 2 (CI 46205548882): 옷 · 소매 · 꼬리 윗단은 넋빛 남색 (두건만 검게 — 얼굴이 돋보이게)
    face = skin(GHOST, 0.66)
    arm = skin(GHOST, 0.56, veins=(HEL_VIOLET, 0.7))
    claw = skin(GHOST, 0.62)
    nail = gem(HEL_VIOLET, 0.62)
    hole = metal(NAIL, base=0.15, top=0.05, bw=0.1)
    eye = gem(HEL_ICE, 0.75)
    hem = metal(HEL_ICE, base=0.7, top=0.2, bw=0.12)
    # 두건 · 두건 끝 (뒤 위로)
    m.hbox(hood, (4.4, 9.0, 5.6), (11.6, 17.0, 11.4), name="hood")
    m.hbox(hood, (6.2, 16.6, 4.8), (9.8, 18.4, 8.4), name="hood")
    # 해골 얼굴 (두건 앞으로 나옴) · 눈구멍 · 얼음빛 눈 · 벌린 입 · 떨어진 턱
    m.hbox(face, (5.4, 10.4, 7.6), (10.6, 15.6, 11.9), name="skull")
    m.hbox(hole, (5.9, 12.3, 11.85), (7.6, 13.9, 12.0), name="socket")
    m.hbox(hole, (8.4, 12.3, 11.85), (10.1, 13.9, 12.0), name="socket")
    m.hbox(eye, (6.25, 12.65, 11.95), (7.25, 13.55, 12.2), name="eye")
    m.hbox(eye, (8.75, 12.65, 11.95), (9.75, 13.55, 12.2), name="eye")
    m.hbox(hole, (6.8, 10.6, 11.85), (9.2, 11.9, 12.0), name="mouth")
    m.hbox(face, (6.0, 8.4, 8.4), (10.0, 9.8, 11.7), name="jaw")
    m.hbox(hole, (6.6, 9.8, 9.0), (9.4, 10.4, 11.6), name="mouth")
    # 몸 (검은 천 옷) · 가슴의 보랏빛 룬 · 얼음빛 단
    m.hbox(cloth, (4.6, -1.0, 6.0), (11.4, 9.2, 10.6), name="robe")
    m.hbox(energy(HEL_VIOLET, axis="x", c=8.0, half=1.0, ylo=3.6, yhi=7.4, fade=0.12), (6.9, 3.6, 10.55), (9.1, 7.4, 10.8), name="rune")
    m.hbox(hem, (4.5, -1.6, 5.9), (11.5, -0.7, 10.7), name="hem")
    # 넋 꼬리 (다리 대신 — 아래로 가늘어지며 뒤로 흐름, 끝은 옅은 넋빛)
    tail = ((5.2, -5.0, 5.6, 10.8, -1.0, 10.0, cloth), (5.8, -8.6, 5.0, 10.2, -5.0, 9.2, cloth),
            (6.4, -11.8, 4.4, 9.6, -8.6, 8.2, wrap(GHOST, period=1.6, slope=0.9)), (7.0, -14.6, 3.8, 9.0, -11.8, 7.0, wrap(GHOST, period=1.4, slope=0.9)))
    for (x0, y0, z0, x1, y1, z1, sh) in tail:
        m.hbox(sh, (x0, y0, z0), (x1, y1, z1), name="tail")
    # 옷자락 · 넋 가닥 (아래 뒤로 — 끝에서 몸 쪽으로 그림: seg_plane 각 ±45° 안)
    for sgn in (-1, 1):
        seg_plane(m, cloth, "yz", (8.0 + sgn * 3.0, -6.54, 3.2), 30.0, 6.4, 1.3, 0.9, "tatter")
        seg_plane(m, wrap(GHOST, period=1.4, slope=0.9), "yz", (8.0 + sgn * 2.0, -9.56, 2.95), 22.0, 6.0, 1.1, 0.8, "wisp")
    # 앞으로 뻗은 팔 (어깨 → 팔꿈치 → 손목: 소매는 검은 천 · 아래팔은 넋빛 살) · 손가락 셋 · 보랏빛 손톱
    for side, (a0, a1) in ((-1, (72.0, 86.0)), (1, (80.0, 94.0))):
        x = 8.0 + side * 3.9
        elbow = seg_plane(m, cloth, "yz", (x, 8.0, 8.4), a0, 5.0, 2.5, 2.5, "sleeve")
        wrist = seg_plane(m, arm, "yz", elbow, a1, 4.6, 1.9, 1.9, "arm")
        if side < 0:
            seg_plane(m, metal(HEL_IRON, base=0.5, top=0.2, bw=0.15), "yz", (x, elbow[1] + (wrist[1] - elbow[1]) * 0.55, elbow[2] + (wrist[2] - elbow[2]) * 0.55),
                      a1, 1.3, 2.4, 2.4, "shackle")
        for j, dx in enumerate((-0.65, 0.0, 0.65)):
            tip = seg_plane(m, claw, "yz", (x + dx, wrist[1], wrist[2]), a1 + 22 + j * 6, 2.0, 0.62, 0.62, "finger")
            seg_plane(m, nail, "yz", tip, a1 + 48 + j * 6, 0.9, 0.58, 0.6, "nail")
    return m


BUILD = {"hel_gate": hel_gate, "hel_door_l": lambda: hel_door(-1), "hel_door_r": lambda: hel_door(1), "hel_portal": hel_portal,
         "dead_hand": lambda: dead_hand(False), "dead_hand_grip": lambda: dead_hand(True), "hel_dead": hel_dead}
VIEWS_OF = {"hel_gate": [(0.0001, 0.12, 1.0), (0.75, 0.3, 1.0)], "hel_door_l": [(0.0001, 0.12, 1.0), (0.8, 0.3, 0.6)],
            "hel_door_r": [(0.0001, 0.12, 1.0), (-0.8, 0.3, 0.6)], "hel_portal": [(0.0001, 0.1, 1.0)],
            "dead_hand": [(0.0001, 0.15, 1.0), (1.0, 0.2, 0.0001), (0.6, 0.35, 0.8)], "dead_hand_grip": [(0.0001, 0.15, 1.0), (1.0, 0.2, 0.0001), (0.6, 0.35, 0.8)],
            "hel_dead": [(0.0001, 0.12, 1.0), (1.0, 0.15, 0.0001), (0.7, 0.3, 0.7)]}

hd.BUILD.update(BUILD)
hd.VIEWS_OF.update(VIEWS_OF)
