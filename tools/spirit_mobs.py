#!/usr/bin/env python3
"""정령술사의 정령들 2판 (2027-01-02 — 사용자 "정령은 지금보다 더 귀엽게 그리면 좋겠음" · "정령 등급을 하위 정령, 중위 정령, 고위 정령, 최고위 정령으로 해서 궁은 화염 최고위 정령이
공격하는걸로" · 반전은 "정령 동물들로 바뀌어서 싸우는건데 이상한 건담이 있어서 별로임"): 머리가 크고 다리가 짧은 아기 동물 · 모서리를 깎은 둥근 덩어리 (ball) · 큰 눈 + 눈빛 · 볼 터치

  중위 (1차가 부름)   spirit_fox 불여우 · spirit_serpent 물뱀 · spirit_bird 번개새 · spirit_stag 얼음사슴
  고위 (각성이 부름 · 반전이 변하는 몸)  spirit_fox3 세 꼬리 불여우 · spirit_leviathan 레비아탄 · spirit_thunderbird 썬더버드 · spirit_elk 큰뿔 얼음사슴 · spirit_bear 바위곰 (1차 궁)
  최고위 (각성 궁)    spirit_ninetail 화염의 구미호
  하위 정령 = 평타 탄 · 곁에 남는 작은 정령 (중위 모델을 작게)

행동 · 그리기 등록은 룬 스킬의 몹 (tools/rune_mobs_art.py 의 allies 무리) 과 같은 자리, 모드 없는 클라이언트의 뼈 모델은 그 뒤 python3 tools/vanilla_models.py.

  python3 tools/spirit_mobs.py [키 …]                  # 게임 자원으로
  python3 tools/spirit_mobs.py --preview 폴더 [키 …]   # 확인용 그림만 (자세마다 앞 · 옆 · 뒤)

좌표: 앞 = -z, 오른쪽 = +x, y 위 · 한 칸 = 1/16 블록 × 부르는 크기. 늘 트는 동작 idle, 나머지는 스킬이 틈 (더해짐).
"""
import json
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import chunky as C  # noqa: E402
import rune_mobs_art as R  # noqa: E402
from chunky import Boss, hx, lit, rnd, stamp  # noqa: E402

ROOT = R.ROOT
ART = os.path.join(ROOT, "tools", "spirit_art")

# ------------------------------------------------------------------ 칠하기


def fur(pal, seed=0, low=None, rows=3):
    """털 · 살갗: 넓은 얼룩 두 톤 + 밝은 윗줄 + 어두운 아랫줄. pal = (밝은, 보통, 어두운). low = 옆면 아래 rows 줄과 밑면의 색 (배)"""
    def f(q):
        L, M, D = (hx(c) for c in pal)
        fs = seed * 11 + 1 + C.FACES.index(q.face)
        c = np.where((rnd(np.floor(q.x / 2.6), np.floor(q.y / 2.2), q.x * 0 + fs, 5) > 0.66)[..., None], L * 0.55 + M * 0.45, M)
        if q.side:
            c = np.where((q.y == 0)[..., None], L, c)
            if q.h >= 3:
                c = np.where((q.y == q.h - 1)[..., None], D, c)
        elif q.face == "top":
            c = np.where((q.edge == 0)[..., None], L, L * 0.4 + M * 0.6)
        else:
            c = np.where(q.edge[..., None] >= 0, D, c)
        if low is not None:
            lo = hx(low)
            m = (q.y >= q.h - rows) if q.side else np.full((q.h, q.w), q.face == "bottom")
            c = np.where(m[..., None], lo, c)
        return c, np.zeros((q.h, q.w))
    return f


def glowing(pal, up=True, seed=0, whole=True):
    """스스로 빛나는 덩어리: 아래 → 위 (up) 로 색 줄 pal. whole = 모두 빛남"""
    P = [hx(c) for c in pal]

    def f(q):
        n = len(P) - 1
        if q.side:
            u = (q.h - 1 - q.y) / max(1.0, q.h - 1.0) if up else q.y / max(1.0, q.h - 1.0)
        else:
            u = np.full((q.h, q.w), 1.0 if (q.face == "top") == up else 0.0)
        u = np.clip(u + (rnd(q.x, q.y, q.x * 0 + seed, 7) - 0.5) * 0.3, 0, 1)
        i = np.clip(np.rint(u * n).astype(int), 0, n)
        return np.stack(P)[i], np.ones((q.h, q.w)) if whole else np.zeros((q.h, q.w))
    return f


def along(pal, axis=2, back=True, seed=0, glow=1.0):
    """길이 (모델 좌표 축) 를 따라 바뀌는 빛: back = 뒤 (+z) 로 갈수록 밝은 쪽"""
    P = np.stack([hx(c) for c in pal])

    def f(q):
        v = (q.X, q.Y, q.Z)[axis]
        lo, hi = float(v.min()), float(v.max())
        n = len(P) - 1
        if hi - lo < 1e-6:
            u = np.full((q.h, q.w), 1.0 if ((q.face == "back") == back) else 0.0)
        else:
            u = (v - lo) / (hi - lo)
            u = u if back else 1 - u
        u = np.clip(u + (rnd(q.x, q.y, q.x * 0 + seed, 7) - 0.5) * 0.25, 0, 1)
        return P[np.clip(np.rint(u * n).astype(int), 0, n)], np.full((q.h, q.w), float(glow))
    return f


def crystal(pal, seed=0, glow=True):
    """깎은 결정: 면마다 한 톤 + 빗금 윤 (밝은 모서리)"""
    P = [hx(c) for c in pal]
    tone = {"front": 2, "right": 3, "left": 1, "back": 1, "top": 4, "bottom": 0}

    def f(q):
        i = min(len(P) - 1, tone[q.face])
        c = np.tile(P[i], (q.h, q.w, 1))
        m = ((q.x + q.y + seed) % 5 == 0) & (q.edge >= 0) & (q.w > 1)
        c = np.where(m[..., None], P[min(len(P) - 1, i + 1)], c)
        if q.side:
            c = np.where((q.y == 0)[..., None], P[-1], c)
        return c, np.full((q.h, q.w), 1.0 if glow else 0.0)
    return f


def rock(pal, seed=0, seam=None):
    """바위: 굵은 이음줄 (seam = 줄이 빛나는 색)"""
    L, M, K, D = pal
    return C.block((L, M, seam or K, D), seed=seed, glow_line=bool(seam))


# ------------------------------------------------------------------ 동작 도우미


def rep(ks, k=1.0):
    return [(t, [x * k for x in v], *r) for t, v, *r in ks]


def lt(speed, amp, phase=0, base=0):
    """되풀이 식: base + amp · sin(초 × speed + phase)"""
    return f"{base} + math.sin(q.life_time * {speed} + {phase}) * {amp}"


ONE, NIL = [1, 1, 1], [0, 0, 0]


def popin(length=0.35, lift=0.0, spin=0):
    """나타남: 빛에서 튀어나와 조금 넘쳤다 제 크기로"""
    d = {"s": [(0, [0.05, 0.05, 0.05]), (length * 0.6, [1.14, 1.14, 1.14], "out"), (length, ONE, "io")]}
    if lift:
        d["p"] = [(0, [0, -lift, 0]), (length * 0.7, NIL, "out"), (length, NIL)]
    if spin:
        d["r"] = [(0, [0, spin, 0]), (length, NIL, "out")]
    return d


def popout(length=0.4, rise=10):
    return {"s": [(0, ONE), (length * 0.3, [1.12, 1.12, 1.12], "out"), (length, [0.03, 0.03, 0.03], "in")], "p": [(0, NIL), (length, [0, rise, 0], "in")]}


def puff(pal, y0, y1, low=None, cut=0.3, seed=0, spots=None):
    """보드라운 털: 모델 높이 (y0 ~ y1) 로 칠함 — 위 = 밝게 · 가운데 · 아래 = 배 (low) 나 어둡게. 상자를 겹쳐 둥글게 만든 덩어리의 면들이 한 덩어리로 이어져 보임"""
    L, M, D = (hx(c) for c in pal)
    lo = hx(low) if low else None

    def f(q):
        u = (q.Y - y0) / max(1e-6, y1 - y0)
        c = np.where((u > 0.86)[..., None], L, M)
        c = np.where(((u > 0.7) & (u <= 0.86) & (rnd(np.floor(q.X / 2), np.floor(q.Z / 2), q.x * 0 + seed, 3) > 0.45))[..., None], L * 0.55 + M * 0.45, c)
        if lo is not None:
            c = np.where((u < cut)[..., None], lo, c)
            if q.face == "bottom":
                c = np.broadcast_to(lo, (q.h, q.w, 3))
        else:
            c = np.where((u < 0.12)[..., None], D, c)
            if q.face == "bottom":
                c = np.broadcast_to(D, (q.h, q.w, 3))
        if spots is not None and q.face == "top":
            m = rnd(np.floor((q.X + 50) / 2), np.floor((q.Z + 50) / 2), q.x * 0 + seed, 9) > 0.72
            c = np.where(m[..., None], hx(spots), c)
        return c, np.zeros((q.h, q.w))
    return f


def ball(K, bone, c, s, paint, face=None, k=1.0, r=None, p=None):
    """모서리를 깎은 둥근 덩어리 (상자 셋): 가운데 c · 크기 s · k = 깎는 칸. face = 앞면 (얼굴) 칠하기"""
    x, y, z = c
    w, h, d = s
    p = p or list(c)
    K.box(bone, [x - w / 2, y - h / 2 + k, z - d / 2 + k], [w, h - 2 * k, d - 2 * k], paint, r=r, p=p)
    K.box(bone, [x - w / 2 + k, y - h / 2, z - d / 2 + k], [w - 2 * k, h, d - 2 * k], paint, r=r, p=p)
    K.box(bone, [x - w / 2 + k, y - h / 2 + k, z - d / 2], [w - 2 * k, h - 2 * k, d], face or paint, r=r, p=p)


def eyes(base, rows, extra=None, dy=0):
    """얼굴 그림: k 눈 · w 눈빛 (흰) · a 눈 아래 빛 · b 볼 터치 · c 밝은 털 · 그 밖은 extra"""
    lg = {"k": ("#22100c", False), "w": ("#ffffff", True), "b": ("#ff8f7c", False)}
    lg.update(extra or {})
    return stamp(base, rows, lg, dy=dy)


# ------------------------------------------------------------------ 불여우
F_RED = ("#ffb25c", "#ff7a2e", "#d84a14")
F_CRM = ("#fffdf0", "#fff0d0", "#f4cfa0")
F_SOK = ("#8a3a24", "#5e2016", "#3c120e")
F_FIRE = ("#ff3c08", "#ff6a10", "#ff9a1c", "#ffd23c", "#fff6a8")
F_IVO = ("#ffffff", "#fff2dc", "#f6d2a4")
GOLD = ("#fff4a8", "#ffcf3c", "#c8841c")


def paw(K, n, x, z, h, w, pal, d=None, toe=1.2):
    """짧은 다리 + 동그란 발"""
    d = d or w
    K.box(n, [x - w / 2, 1.2, z - d / 2], [w, h - 1.2, d], puff(pal[0], 1.2, h))
    K.box(n, [x - w / 2 - 0.35, 0, z - d / 2 - toe], [w + 0.7, 2.6, d + toe + 0.35], puff(pal[1], 0, 2.6))


def plume(K, n, parent, at, rot, big, red, seed=0, glow=F_FIRE, bones=3, tip="#fff6a8"):
    """커다란 불꽃 꼬리 한 가닥: 뼈 셋 (밑동 · 통통한 가운데 · 불붙은 끝). at = 붙는 자리 · rot = 쉬는 회전 · big = 통통한 크기"""
    x, y, z = at
    K.bone(n + "1", parent, [x, y, z], rot)
    K.box(n + "1", [x - 1.6, y - 1.6, z - 0.5], [3.2, 3.2, 5], puff(red, y - 1.6, y + 1.6))
    K.bone(n + "2", n + "1", [x, y, z + 3.5], [-14, 0, 0])
    ball(K, n + "2", (x, y, z + 3.5 + big * 0.55), (big, big, big * 1.15), puff(red, y - big / 2, y + big / 2, seed=seed))
    K.bone(n + "3", n + "2", [x, y, z + 3.5 + big * 1.0], [-16, 0, 0])
    a = big * 0.78
    ball(K, n + "3", (x, y, z + 3.5 + big * 1.0 + a * 0.45), (a, a, a * 1.1), along(glow, seed=seed))
    K.box(n + "3", [x - a * 0.26, y - a * 0.26, z + 3.5 + big + a * 0.95], [a * 0.52, a * 0.52, a * 0.5], lit(tip))


def fox(key="spirit_fox", rank=1):
    """rank 1 중위 (꼬리 하나) · 2 고위 (꼬리 셋 · 목털 · 방울) · 3 최고위 (구미호 — 흰 털 · 금관 · 아홉 꼬리)"""
    K = Boss(key, 1.0)
    red = F_RED if rank < 3 else F_IVO
    sock = F_SOK if rank < 3 else ("#ff9a4a", "#f0562a", "#b02c18")
    K.bone("root", None, [0, 0, 0])
    K.bone("body", "root", [0, 7, 3])
    ball(K, "body", (0, 7.5, 2), (9, 8, 12), puff(red, 3.5, 11.5, low=F_CRM[1], cut=0.3, seed=1))
    ball(K, "body", (0, 7.6, -4.0), (8, 7, 5), puff(F_CRM, 4, 11))  # 가슴 털
    K.bone("head", "body", [0, 10.5, -4])
    hx0 = puff(red, 10, 21, seed=2)
    face = eyes(hx0, [
        "...........",
        "..c.....c..",
        "...........",
        ".wk.....wk.",
        ".kk.....kk.",
        ".ka.....ak.",
        "bccc...cccb",
        "cccc...cccc",
        "ccccccccccc"], {"c": (F_CRM[1], False), "a": ("#ffb43c", True)}, dy=0)
    if rank == 3:
        face = eyes(hx0, [
            "....rgr....",
            ".r...g...r.",
            "rr.......rr",
            "rwk.....wkr",
            ".kk.....kk.",
            ".ka.....ak.",
            "b.........b",
            "...........",
            "..........."], {"a": ("#ffb43c", True), "r": ("#f0442a", False), "g": ("#ffd23c", True)}, dy=0)
    ball(K, "head", (0, 15.5, -7.5), (13, 11, 10), hx0, face=face)
    K.box("head", [-2, 11.2, -14.6], [4, 2.8, 2.6], puff(F_CRM, 11, 14))  # 주둥이
    K.box("head", [-1, 13.1, -15.1], [2, 1.3, 1.2], lit("#3a1410") if rank < 3 else lit("#5a1c18"))
    for sg in (1, -1):
        X = lambda a, w: a if sg > 0 else -a - w  # noqa: E731,B023
        K.box("head", [X(5.4, 3), 11.4, -10.2], [3, 3.4, 4.2], puff(F_CRM, 11, 15), r=[0, 0, 22.5 * sg], p=[5.6 * sg, 12, -8])  # 볼 털
        # 귀: 크고 바깥으로 벌어짐 · 안쪽 분홍
        pin = {"p": ("#ffb49a", False)}
        q = [3.9 * sg, 20, -7]
        K.box("head", [X(1.6, 5), 19, -8.2], [5, 4, 2.6], stamp(puff(red, 15, 24), ["ppp", "ppp", "ppp"], pin, dy=1), r=[0, 0, -22.5 * sg], p=q)
        K.box("head", [X(2.3, 3.6), 23, -8.0], [3.6, 2.6, 2.3], stamp(puff(red, 15, 30), ["pp", "pp"], pin, dy=1), r=[0, 0, -22.5 * sg], p=q)
        K.box("head", [X(3.1, 2), 25.6, -7.8], [2, 2.2, 1.9], puff(sock, 24, 28) if rank == 1 else glowing(F_FIRE[1:], seed=3), r=[0, 0, -22.5 * sg], p=q)
    if rank < 3:  # 이마의 불꽃 머리털
        K.box("head", [-1.4, 20.4, -10.5], [2.8, 2.4, 2.8], glowing(F_FIRE[1:], seed=6))
        K.box("head", [-0.9, 22.6, -10.0], [1.8, 2.2, 1.8], glowing(F_FIRE[2:], seed=7))
    for n, x, z in (("legFR", 2.5, -3.2), ("legFL", -2.5, -3.2), ("legBR", 2.6, 6.2), ("legBL", -2.6, 6.2)):
        K.bone(n, "body", [x, 5.2, z])
        paw(K, n, x, z, 5.6, 3.0, (red, sock))
        if rank >= 2:
            K.box(n, [x - 1.9, 2.5, z - 1.9], [3.8, 1.3, 3.8], glowing(F_FIRE[2:], seed=5))  # 발목 불고리
    if rank == 1:
        plume(K, "tail", "body", (0, 9, 7), [44, 0, 0], 8.0, red, seed=8)
    elif rank == 2:
        for n, yaw, pit, b in (("tail", 0, 52, 7.4), ("tailR", 34, 34, 6.6), ("tailL", -34, 34, 6.6)):
            plume(K, n, "body", (0.9 * (1 if yaw > 0 else -1 if yaw < 0 else 0), 9 + (1 if yaw == 0 else 0), 7), [pit, yaw, 0], b, red, seed=8 + len(n))
        ball(K, "body", (0, 9.6, -4.6), (11, 6, 7), puff(F_CRM, 6.6, 12.6))  # 복슬한 목털
        K.box("body", [-1.7, 5.6, -9.4], [3.4, 3.4, 3.0], puff(GOLD, 5.6, 9))  # 방울
        K.box("body", [-0.5, 5.4, -9.7], [1, 1.6, 0.6], lit("#7a4410"))
    else:
        ball(K, "body", (0, 9.6, -4.6), (11.6, 6.4, 7.4), puff(F_CRM, 6.4, 12.8))
        K.box("body", [-5.2, 7.2, -8.9], [10.4, 1.6, 8.8], puff(("#ff6a4a", "#e0301c", "#a01a12"), 7.2, 8.8))  # 붉은 목줄
        K.box("body", [-2, 4.4, -10.2], [4, 4, 3.2], puff(GOLD, 4.4, 8.4))  # 큰 방울
        K.box("body", [-0.5, 4.2, -10.5], [1, 1.8, 0.6], lit("#7a4410"))
        K.box("head", [-3.6, 20.2, -12.0], [7.2, 1.6, 3.4], puff(GOLD, 20.2, 21.8))  # 이마 위의 작은 금관
        for x, h in ((-2.6, 2.0), (0, 3.6), (2.6, 2.0)):
            K.box("head", [x - 0.9, 21.6, -11.6], [1.8, h, 1.8], glowing(("#ffb01c", "#ffd23c", "#fff6a8"), seed=int(x) + 5))
        K.box("head", [-0.9, 20.1, -12.6], [1.8, 1.8, 1.0], lit("#ff4a2a"))
        # 아홉 꼬리 부채 (뼈 셋에 셋씩)
        for n, base in (("tailR", -56), ("tailC", 0), ("tailL", 56)):
            K.bone(n, "body", [0, 10, 7], [-30, 0, base])
            for i, a in enumerate((-22.5, 0, 22.5)):
                p = [0, 10, 7]
                k = 0 if i != 1 else 2.0
                r = [0, 0, a] if a else None
                z = 6.0 + 0.4 * i
                K.box(n, [-1.5, 11, z], [3, 8, 3], puff(red, 11, 30), r=r, p=p)
                K.box(n, [-2.8, 17.5, z - 1.0], [5.6, 6.5 + k, 5], puff(red, 11, 30, seed=i), r=r, p=p)
                K.box(n, [-3.4, 22.5 + k, z - 1.3], [6.8, 5.5, 5.6], puff(("#ffe2b0", "#ffc27c", "#ff9a4a"), 20, 29 + k, seed=i), r=r, p=p)
                # 끝은 바깥으로 말리는 불꽃
                t = math.radians(a)
                ln = 27.0 + k - 10
                q = [-math.sin(t) * ln, 10 + math.cos(t) * ln, 7]
                b2 = max(-45, min(45, a * 2)) if a else 0
                r2 = [0, 0, b2] if b2 else None
                K.box(n, [q[0] - 2.7, q[1], z - 0.8], [5.4, 5, 4.6], glowing(F_FIRE, seed=36 + i), r=r2, p=q)
                K.box(n, [q[0] - 1.6, q[1] + 4.6, z + 0.1], [3.2, 3.6, 2.8], glowing(F_FIRE[3:], seed=39 + i), r=r2, p=q)
    return K


# ------------------------------------------------------------------ 번개새
B_BOD = ("#a894ff", "#7458ea", "#4a34b4")
B_DRK = ("#7458ea", "#4a34b4", "#2c1c80")
B_CRM = ("#fffef0", "#fff3c4", "#f0cf80")
B_GOLD = ("#ff9c00", "#ffc814", "#fff04c", "#ffffd0")


def bird(key="spirit_bird", rank=1):
    """뱁새처럼 동그란 몸 · 큰 머리 · 번개 볏. rank 2 고위 = 썬더버드 (큰 날개 · 세 갈래 볏 · 금빛 목털)"""
    K = Boss(key, 1.0)
    K.bone("root", None, [0, 0, 0])
    K.bone("body", "root", [0, 8, 0])
    ball(K, "body", (0, 7, 1), (12, 9, 13), puff(B_BOD, 2.5, 11.5, low=B_CRM[1], cut=0.36, seed=1))
    ball(K, "body", (0, 6.6, -3.8), (9, 7, 5), puff(B_CRM, 3, 10))  # 배
    K.bone("head", "body", [0, 11, -2])
    hp = puff(B_BOD, 9.5, 21, seed=3)
    face = eyes(hp, [
        ".............",
        ".............",
        ".............",
        "..wk.....wk..",
        "..kk.....kk..",
        "..kk.....kk..",
        ".y.........y.",
        "yyccc...cccyy",
        "..ccccccccc..",
        ".ccccccccccc."], {"c": (B_CRM[1], False), "y": ("#ffe23c", True), "k": ("#1a1030", False)}, dy=0)
    ball(K, "head", (0, 15.2, -3.2), (14.6, 11.6, 11.6), hp, face=face, k=1.3)
    K.box("head", [-1.7, 11.9, -11.3], [3.4, 2.0, 3.0], puff(("#ffd84c", "#ffb01c", "#d87c00"), 12, 14))  # 부리
    K.box("head", [-1.2, 11.1, -10.7], [2.4, 1.0, 2.2], lit("#e08c00"))
    bolts = ((0, 20.6, -5.5, 1.0),) if rank == 1 else ((0, 20.6, -6.5, 1.25), (3.4, 20.0, -3.5, 0.95), (-3.4, 20.0, -3.5, 0.95))
    for i, (x, y, z, k) in enumerate(bolts):  # 번개 모양 볏 (지그재그)
        K.box("head", [x - 1.1 * k, y, z - 1.2 * k], [2.2 * k, 3.4 * k, 2.6 * k], glowing(B_GOLD[1:], seed=4 + i), r=[-22.5, 0, 0], p=[x, y, z])
        K.box("head", [x - 1.0 * k, y + 2.4 * k, z - 0.6 * k], [2.0 * k, 2.0 * k, 4.4 * k], glowing(B_GOLD[1:], seed=7 + i))
        K.box("head", [x - 0.8 * k, y + 3.6 * k, z + 2.0 * k], [1.6 * k, 3.6 * k, 1.8 * k], glowing(B_GOLD[2:], seed=9 + i), r=[22.5, 0, 0], p=[x, y + 3.6 * k, z + 2.4 * k])
    W = 1.0 if rank == 1 else 1.45
    for sg, s in ((1, "R"), (-1, "L")):
        X = lambda a, w: a if sg > 0 else -a - w  # noqa: E731,B023
        a0 = 5.0
        w1, w2 = 7.5 * W, 8.0 * W
        K.bone("wing" + s, "body", [a0 * sg, 9.5, 0])
        K.box("wing" + s, [X(a0, w1), 8.4, -3.6 * W], [w1, 2.4, 9 * W], puff(B_BOD, 7, 10.8, seed=5))
        K.box("wing" + s, [X(a0, w1), 8.1, -4.4 * W], [w1, 2.9, 3 * W], puff(B_DRK, 7, 11))
        K.bone("wing" + s + "2", "wing" + s, [(a0 + w1) * sg, 9.5, 0])
        K.box("wing" + s + "2", [X(a0 + w1 - 0.4, w2 * 0.55), 8.3, -4.0 * W], [w2 * 0.55, 2.5, 3.2 * W], puff(B_DRK, 7, 11))
        for i, (f, n) in enumerate(((0.0, 8.0), (0.33, 7.0), (0.64, 5.4))):  # 동글한 깃 셋 (끝이 번개 빛)
            fw = w2 * 0.36
            K.box("wing" + s + "2", [X(a0 + w1 - 0.2 + w2 * f, fw), 8.55 - 0.05 * i, -2.2 * W - 0.5 * i], [fw, 2.0, n * W], along(("#7458ea", "#7458ea", "#a894ff", "#ffc814", "#fff04c"), seed=9 + i, glow=0.9))
    K.bone("tail", "body", [0, 8, 7])
    K.box("tail", [-2.6, 7, 6], [5.2, 2, 5], puff(B_DRK, 6, 9))
    for i, x in enumerate((0,) if rank == 1 else (-2.6, 2.6, 0)):  # 번개 꼬리
        o = 0 if x else 1.5 * (rank - 1)
        K.box("tail", [x - 1.5, 7.2, 10 + o], [3, 1.6, 4], along(B_GOLD, seed=14 + i))
        K.box("tail", [x - 0.2, 7.25, 13 + o], [2.6, 1.5, 3], along(B_GOLD, seed=15 + i))
        K.box("tail", [x - 1.6, 7.2, 15 + o], [2.4, 1.6, 4], along(B_GOLD[1:], seed=16 + i))
    if rank == 2:
        ball(K, "body", (0, 10.2, -2.6), (13.4, 4.2, 10), glowing(("#ffb01c", "#ffd83c", "#fff6a8"), seed=21, whole=False))  # 금빛 목털
    K.bone("legs", "body", [0, 4, 1])
    for sg in (1, -1):
        K.box("legs", [1.6 if sg > 0 else -3.2, 1.2, 0.6], [1.6, 2.6, 1.6], lit("#ffb01c"))
        K.box("legs", [1.0 if sg > 0 else -3.8, 0, -1.6], [2.8, 1.4, 4.0], puff(("#ffd84c", "#ffb01c", "#d87c00"), 0, 1.4))
    return K


# ------------------------------------------------------------------ 물뱀
W_BOD = ("#8ce6ff", "#3cb4f4", "#1a78cc")
W_BEL = ("#ffffff", "#e0fbff", "#a8e0f4")
W_FIN = ("#28c8f0", "#6cf0ff", "#d8ffff")
SEG, SEGL = 12, 7.0
COIL_AT = [15.07, 0, -3.5]  # 똬리 고리의 가운데를 뿌리에 (칸)


def serpent(key="spirit_serpent", rank=1):
    """동그란 얼굴의 새끼 물뱀 (볼에 우파루파 같은 아가미 깃). rank 2 고위 = 레비아탄 (짙은 물빛 · 산호 뿔 · 진주 · 큰 지느러미)"""
    K = Boss(key, 1.0)
    bod = W_BOD if rank == 1 else ("#6cc8ff", "#2a7ce8", "#1448a8")
    fin = W_FIN if rank == 1 else ("#20a8f0", "#5cf0ff", "#e8ffff")
    K.bone("root", None, [0, 0, 0])
    wid = [3, 4.5, 6, 7.2, 8, 8.6, 9, 9, 8.8, 8.4, 8, 7.6]
    prev = "root"
    for i in range(SEG):
        n, z, w = "s%d" % i, -SEGL * i, wid[i]
        K.bone(n, prev, [0, 5, z])
        y0, y1 = 5 - w / 2, 5 + w / 2
        pt = puff(bod, y0, y1, low=W_BEL[1], cut=0.34, seed=20 + i)
        K.box(n, [-w / 2, y0 + 0.9, z - SEGL - 0.5], [w, w - 1.8, SEGL + 1], pt)
        K.box(n, [-w / 2 + 0.9, y0, z - SEGL - 0.45], [w - 1.8, w, SEGL + 0.9], pt)
        if i >= 2 and (i % 2 == 0 or rank == 2):  # 물방울 같은 등지느러미
            h = (2.4 if rank == 1 else 3.6) + 1.0 * math.sin(math.pi * (i - 1) / SEG)
            K.box(n, [-0.8, y1 - 0.3, z - SEGL + 1.2], [1.6, h, SEGL - 3], glowing(fin, seed=i))
            K.box(n, [-0.6, y1 - 0.2, z - SEGL + 3.6], [1.2, h * 0.6, SEGL - 3.4], glowing(fin, seed=i + 30))
        prev = n
    for sg in (1, -1):  # 하트 꼬리
        K.box("s0", [0 if sg > 0 else -4.5, 4.2, 0], [4.5, 1.6, 5], glowing(fin, seed=77), r=[0, 22.5 * sg, 0], p=[0, 5, 0])
        K.box("s0", [1.6 if sg > 0 else -5.4, 4.3, 3.2], [3.8, 1.4, 4], glowing(fin[1:], seed=78), r=[0, 22.5 * sg, 0], p=[0, 5, 0])
    z = -SEGL * SEG
    K.bone("head", prev, [0, 5, z + 1])
    hp = puff(bod, 0.5, 12.5, low=W_BEL[1], cut=0.24, seed=60)
    face = eyes(hp, [
        ".............",
        ".............",
        ".wkk.....wkk.",
        ".kkk.....kkk.",
        ".kka.....akk.",
        "b..n.....n..b"[:13],
        "bb..k...k..bb",
        ".....kkk.....",
        "............."], {"k": ("#0c2450", False), "a": ("#6cf0ff", True), "b": ("#ff9cb0", False), "n": ("#3cb4f4", False)}, dy=0)
    ball(K, "head", (0, 6.5, z - 5), (15, 12, 12), hp, face=face, k=1.2)
    K.bone("jaw", "head", [0, 2.6, z - 2])
    K.box("jaw", [-4.5, 0.0, z - 10.4], [9, 2.4, 9], stamp(puff(W_BEL, 0, 2.4), ["rrrrrr"] * 5, {"r": ("#ff8cac", False)}, face="top"))
    for sg in (1, -1):
        X = lambda a, w: a if sg > 0 else -a - w  # noqa: E731,B023
        for j, (a, l, y) in enumerate(((-45, 5.0, 9.5), (-22.5, 6.0, 7.5), (0, 5.0, 5.0)) if rank == 1 else ((-45, 7.0, 10), (-22.5, 8.4, 8.0), (0, 7.0, 5.4))):  # 아가미 깃
            a = -a * sg
            K.box("head", [X(7.0, l), y - 0.9, z - 4.4 + 0.4 * j], [l, 1.8, 1.6], along(fin, axis=0, back=sg > 0, seed=80 + j), r=[0, 0, a] if a else None, p=[7.0 * sg, y, z - 4])
        if rank == 1:
            K.box("head", [X(2.6, 2.2), 12.0, z - 6], [2.2, 2.0, 2.2], puff(W_BEL, 12, 14))  # 아기 뿔
        else:
            co = ("#ff8c9c", "#ffb0b8", "#ffe0e0")
            K.box("head", [X(2.6, 2.4), 11.6, z - 5], [2.4, 5.2, 2.4], glowing(co, seed=3))  # 산호 뿔
            K.box("head", [X(4.6, 3.0), 13.8, z - 4.7], [3.0, 1.8, 1.8], glowing(co[1:], seed=4))
            K.box("head", [X(6.2, 1.8), 15.0, z - 4.7], [1.8, 2.6, 1.8], glowing(co[2:], seed=6))
            K.box("head", [X(2.0, 2.0), 16.4, z - 4.8], [2.0, 2.8, 2.0], glowing(co[1:], seed=5), r=[0, 0, 22.5 * sg], p=[3.4 * sg, 16.6, z - 3.8])
    if rank == 2:
        K.box("head", [-2.0, 9.6, z - 11.5], [4, 3.4, 1.0], puff(GOLD, 9.6, 13))  # 이마의 진주 (금테)
        K.box("head", [-1.3, 10.3, z - 12.1], [2.6, 2.2, 1.0], lit("#f4ffff"))
        ball(K, "s11", (0, 5, z + 5.4), (11.6, 11.6, 4.6), glowing(("#20a8f0", "#5cd8ff", "#e8ffff"), seed=90, whole=False))  # 물결 목깃
    return K


# ------------------------------------------------------------------ 얼음사슴
S_COT = ("#f4fcff", "#c4e6fa", "#86b8e0")
S_SNO = ("#ffffff", "#f2faff", "#c4e0f4")
S_ICE = ("#3c9cdc", "#5cc4f4", "#90e4ff", "#c8f8ff", "#ffffff")


def stag(key="spirit_stag", rank=1):
    """꽃사슴 새끼 (흰 점 · 눈 목도리 · 작은 얼음 뿔). rank 2 고위 = 큰 결정 뿔 · 고드름 · 눈꽃 갈기"""
    K = Boss(key, 1.0)
    ice = crystal(S_ICE, 1)
    K.bone("root", None, [0, 0, 0])
    K.bone("body", "root", [0, 10, 3])
    ball(K, "body", (0, 10.5, 2), (9.6, 8.4, 14), puff(S_COT, 6.3, 14.7, low="#ffffff", cut=0.3, seed=1, spots="#ffffff"))
    K.bone("neck", "body", [0, 12, -3.5])
    b = 11.0 if rank == 1 else 13.0
    ball(K, "neck", (0, 13.2, -4.6), (b, 6.4 if rank == 1 else 8, 7.6 if rank == 1 else 9), puff(S_SNO, 10, 16.6))  # 눈 목도리
    K.bone("head", "neck", [0, 15.5, -5])
    hp = puff(S_COT, 14.5, 25, seed=4)
    face = eyes(hp, [
        ".....i.....",
        "....iii....",
        ".....i.....",
        "kwk.....wkk",
        ".kk.....kk.",
        ".ki.....ik.",
        "b.........b",
        "...........",
        "..........."], {"i": ("#5cf0ff", True), "k": ("#142c54", False), "b": ("#ffb0c4", False)}, dy=0)
    ball(K, "head", (0, 20, -7.8), (12.6, 10.6, 10.4), hp, face=face)
    K.box("head", [-2.4, 15.4, -15.6], [4.8, 3.6, 3.2], puff(S_SNO, 15.4, 19))
    K.box("head", [-1.2, 17.8, -16.1], [2.4, 1.5, 1.3], lit("#2c4c84"))
    for sg in (1, -1):
        X = lambda a, w: a if sg > 0 else -a - w  # noqa: E731,B023
        K.box("head", [X(5.4, 7), 19.8, -7.6], [7, 3.6, 2], stamp(puff(S_COT, 19, 24), ["ppppp", "ppppp"], {"p": ("#ffc4d0", False)}), r=[0, 0, -22.5 * sg], p=[5.6 * sg, 21.5, -6.6])  # 처진 큰 귀
        hi = ("#6cd0f8", "#94e6ff", "#bcf6ff", "#e4feff", "#ffffff")
        if rank == 1:
            K.box("head", [X(2.0, 2.0), 24.6, -7.6], [2.0, 4.6, 2.0], crystal(hi, 1), r=[0, 0, -22.5 * sg], p=[3 * sg, 25, -6.6])
            K.box("head", [X(4.3, 1.8), 28.2, -7.5], [1.8, 3.6, 1.8], crystal(hi, 2))
            K.box("head", [X(4.9, 3.0), 27.4, -7.4], [3.0, 1.6, 1.6], crystal(hi, 3), r=[0, 0, 22.5 * sg], p=[5 * sg, 28, -6.6])
        else:
            K.box("head", [X(2.0, 2.6), 24.6, -7.9], [2.6, 7, 2.6], crystal(hi, 1), r=[0, 0, -22.5 * sg], p=[3 * sg, 25, -6.6])
            K.box("head", [X(5.4, 2.4), 30.2, -7.8], [2.4, 8.5, 2.4], crystal(hi, 2), r=[0, 0, -22.5 * sg], p=[6 * sg, 31, -6.6])
            K.box("head", [X(6.4, 6.4), 31.4, -7.6], [6.4, 2.0, 2.0], crystal(hi, 3), r=[0, 0, 22.5 * sg], p=[6.6 * sg, 32, -6.6])
            K.box("head", [X(12.0, 1.8), 33.4, -7.5], [1.8, 4.6, 1.8], crystal(hi, 4))
            K.box("head", [X(3.0, 1.8), 31.6, -7.5], [1.8, 5.4, 1.8], crystal(hi, 5))
            K.box("head", [X(8.2, 1.2), 28.4, -7.2], [1.2, 3.4, 1.2], lit("#e4feff"))  # 고드름 장식
            K.box("head", [X(11.0, 1.0), 30.6, -7.1], [1.0, 2.6, 1.0], lit("#e4feff"))
    h = 7.5 if rank == 1 else 8.5
    for n, x, z in (("legFR", 2.8, -3.4), ("legFL", -2.8, -3.4), ("legBR", 2.8, 7), ("legBL", -2.8, 7)):
        K.bone(n, "body", [x, 8, z])
        K.box(n, [x - 1.5, 2, z - 1.5], [3, h - 1, 3], puff(S_COT, 2, 9))
        K.box(n, [x - 1.8, 0, z - 1.8], [3.6, 2.8, 3.6], ice)
        if rank == 2:
            K.box(n, [x - 2.2, 2.6, z - 2.2], [4.4, 1.8, 4.4], puff(S_SNO, 2.6, 4.4))  # 눈 발목
    K.bone("tail", "body", [0, 13, 8.6])
    ball(K, "tail", (0, 13.4, 10), (4, 4, 4), puff(S_SNO, 11.4, 15.4), k=0.7)
    if rank == 2:
        for i, (x, z, s) in enumerate(((0, -0.5, 1.2), (-2, 3, 0.9), (2, 3.4, 0.9), (0, 6, 1.0))):
            K.box("body", [x - 1.1 * s, 14.2, z], [2.2 * s, 3.6 * s, 2.2 * s], ice, r=[22.5, 0, 0], p=[x, 14.4, z + 1])
    return K


# ------------------------------------------------------------------ 바위곰
G_FUR = ("#d8b48c", "#b08860", "#7c5a3c")
G_CRM = ("#fff4dc", "#f4dcb4", "#d4b080")
G_ROCK = ("#b8a894", "#94826e", "#5a4a3c", "#6a5a4a")
G_AMB = ("#e07a0c", "#ff9c1c", "#ffc83c", "#ffe88c", "#fffbe0")


def bear(key="spirit_bear"):
    """통통한 아기 곰 (바위 등딱지 · 호박 결정 · 발바닥 젤리)"""
    K = Boss(key, 1.0)
    st = rock(G_ROCK, 4, seam="#ffb428")
    K.bone("root", None, [0, 0, 0])
    K.bone("body", "root", [0, 8, 9])
    ball(K, "body", (0, 11.5, 4), (19, 16, 18), puff(G_FUR, 3.5, 19.5, low=G_CRM[1], cut=0.26, seed=1), k=1.8)
    # 바위 등딱지 + 호박 결정
    ball(K, "body", (0, 18.4, 5), (15, 5, 14), st, k=1.2)
    for i, (x, z, s) in enumerate(((0, 0.5, 1.25), (-4, 5, 1.0), (4, 5.6, 1.0), (0, 9, 1.0))):
        K.box("body", [x - 1.5 * s, 20.2, z], [3 * s, 4.6 * s, 3 * s], crystal(G_AMB, i), r=[22.5, 0, 0], p=[x, 20.4, z + 1.5])
    K.bone("head", "body", [0, 16, -5])
    hp = puff(G_FUR, 11, 26, seed=2)
    face = eyes(hp, [
        "...............",
        "...............",
        "...............",
        "...............",
        "..wk.......wk..",
        "..kk.......kk..",
        "..ka.......ak..",
        ".bb.........bb.",
        "...............",
        "...............",
        "..............."], {"k": ("#1c100a", False), "a": ("#ffb43c", True), "b": ("#ff9c70", False)}, dy=0)
    ball(K, "head", (0, 18.5, -9), (19, 15, 13), hp, face=face, k=1.8)
    K.box("head", [-3.8, 12.4, -18.2], [7.6, 5.4, 3.4], stamp(puff(G_CRM, 12, 18), ["..kk..", "......"], {"k": ("#1c100a", False)}, dy=1))  # 주둥이
    K.box("head", [-1.8, 16.0, -18.9], [3.6, 2.2, 1.4], lit("#2a1810"))  # 코
    for sg in (1, -1):
        ball(K, "head", (7.0 * sg, 25.4, -7.6), (6, 6, 4), puff(G_FUR, 22.4, 28.4), face=stamp(puff(G_FUR, 22.4, 28.4), ["ppp", "ppp"], {"p": ("#ffcf9c", False)}), k=0.9)  # 동그란 귀
    for i, (x, h, s) in enumerate(((0, 4.4, 1.15), (-2.9, 3.2, 0.95), (2.9, 3.2, 0.95))):
        K.box("head", [x - 1.2 * s, 25.0, -10.4], [2.4 * s, h, 2.4 * s], crystal(G_AMB, 7 + i), r=[0, 0, -22.5 * (1 if x > 0 else -1)] if x else None, p=[x, 25.2, -9.2])  # 머리 결정
    K.bone("jaw", "head", [0, 12.8, -12])
    K.box("jaw", [-3, 10.8, -17.4], [6, 2, 6.4], stamp(puff(G_CRM, 10.8, 12.8), ["rrrr"] * 4, {"r": ("#ff7a6c", False)}, face="top"))
    pad = ["..o.o..", ".......", "..ooo..", "..ooo.."]
    for n, x, z, w, h in (("armR", 6.8, -4.6, 7.4, 10.5), ("armL", -6.8, -4.6, 7.4, 10.5), ("legR", 5.8, 9.5, 7.2, 7.5), ("legL", -5.8, 9.5, 7.2, 7.5)):
        K.bone(n, "body", [x, h - 0.5, z])
        K.box(n, [x - w / 2, 2, z - w / 2], [w, h - 2, w], puff(G_FUR, 2, h + 3))
        K.box(n, [x - w / 2 - 0.5, 0, z - w / 2 - 1.8], [w + 1, 3.8, w + 2.2], stamp(rock(G_ROCK, 12 + int(x)) if n[0] == "a" else puff(("#a07850", "#7c5a3c", "#5a3e28"), 0, 3.8), pad, {"o": ("#ffb46c", True)}, face="bottom"))
        if n[0] == "a":
            K.box(n, [x - w / 2 - 0.9, 3.6, z - w / 2 - 0.9], [w + 1.8, 2.2, w + 1.8], rock(G_ROCK, 30 + int(x), seam="#ffb428"))  # 바위 팔찌
        for j in range(3):
            K.box(n, [x - w / 2 + 0.4 + j * (w - 2.2) / 2.0, 0.2, z - w / 2 - 2.9], [1.4, 1.5, 1.4], lit("#ffd87c"))
    K.bone("tail", "body", [0, 13, 13])
    ball(K, "tail", (0, 12.5, 14), (5, 5, 4), puff(G_FUR, 10, 15), k=0.8)
    return K


# ------------------------------------------------------------------ 동작

def both(d):
    """오른쪽 (…R) 동작 → 왼쪽도 (좌우 뒤집음: y · z 회전 · x 자리)"""
    out = dict(d)
    for n, v in d.items():
        if n.endswith("R"):
            out[n[:-1] + "L"] = {c: [(t, [x, -y, -z] if c == "r" else [-x, y, z] if c == "p" else [x, y, z], *e) for t, (x, y, z), *e in ks] for c, ks in v.items()}
    return out


def flip(d):
    """동작 통째로 좌우 뒤집기 (오른 앞발 → 왼 앞발)"""
    out = {}
    for n, v in d.items():
        m = n[:-1] + ("L" if n[-1] == "R" else "R") if n[-1] in "RL" else n
        out[m] = {c: [(t, [x, -y, -z] if c == "r" else [-x, y, z] if c == "p" else [x, y, z], *e) for t, (x, y, z), *e in ks] for c, ks in v.items()}
    return out


def fox_anims(K, rank=1):
    T = {1: ["tail"], 2: ["tail", "tailR", "tailL"], 3: ["tailC", "tailR", "tailL"]}[rank]
    base = [t + "1" for t in T] if rank < 3 else T
    wag = {}
    for i, t in enumerate(T):
        if rank < 3:
            wag.update({t + "1": {"r": [lt(150, 4, 40 * i), lt(190, 13, 50 * i), 0]}, t + "2": {"r": [lt(150, 4, 60 * i + 30), lt(190, 10, 50 * i - 50), 0]}, t + "3": {"r": [0, lt(190, 10, 50 * i - 100), 0]}})
        else:
            wag[t] = {"r": [lt(120, 4, 70 * i), lt(80, 4, 70 * i), lt(100, 5, 70 * i)]}
    K.expr("idle", {"body": {"p": [0, lt(200, 0.35), 0]}, "head": {"r": [lt(200, 2), lt(70, 6), lt(45, 5)]}, **wag})
    run = lambda a, b: [(0, [a, 0, 0]), (0.12, [b, 0, 0], "io"), (0.24, [a, 0, 0], "io")]  # noqa: E731
    K.anim("run", 0.24, {"body": {"r": [(0, [10, 0, 0]), (0.12, [-10, 0, 0], "io"), (0.24, [10, 0, 0], "io")], "p": [(0, NIL), (0.06, [0, 2.6, 0], "out"), (0.12, [0, 0.4, 0]), (0.18, [0, 2.2, 0], "out"), (0.24, NIL)]},
                         "head": {"r": [(0, [-8, 0, 0]), (0.12, [7, 0, 0], "io"), (0.24, [-8, 0, 0], "io")]},
                         "legFR": {"r": run(-62, 48)}, "legFL": {"r": run(-50, 58)}, "legBR": {"r": run(56, -50)}, "legBL": {"r": run(46, -58)},
                         **{b: {"r": [(0, [-14, 0, 0]), (0.12, [-2, 0, 0]), (0.24, [-14, 0, 0])]} for b in base}}, loop=True)
    # 물기 (0.35초 — 0.15 에 닿음): 몸을 낮췄다 앞으로 튕겨 묾
    K.anim("bite", 0.4, {"body": {"r": [(0, NIL), (0.08, [14, 0, 0], "out"), (0.15, [-16, 0, 0], "snap"), (0.28, [-8, 0, 0]), (0.4, NIL)],
                                  "p": [(0, NIL), (0.08, [0, -1.5, 3], "out"), (0.15, [0, 3, -6], "snap"), (0.4, NIL)]},
                         "head": {"r": [(0, NIL), (0.08, [-30, 0, 0], "out"), (0.15, [24, 0, 0], "snap"), (0.25, [16, 12, 0]), (0.4, NIL)]},
                         "legFR": {"r": [(0, NIL), (0.15, [-64, 0, 0], "snap"), (0.4, NIL)]}, "legFL": {"r": [(0, NIL), (0.15, [-52, 0, 0], "snap"), (0.4, NIL)]}})
    # 꼬리 휘두름 (0.25 에 여우불이 나감): 엉덩이를 들고 꼬리를 좌우로 크게
    sweep = lambda s: [(0, NIL), (0.12, [26, 40 * s, 0], "out"), (0.24, [34, -44 * s, 0], "io"), (0.36, [34, 38 * s, 0], "io"), (0.55, NIL)]  # noqa: E731
    K.anim("whip", 0.55, {"body": {"r": [(0, NIL), (0.15, [18, 0, 0], "out"), (0.45, [15, 0, 0]), (0.55, NIL)], "p": [(0, NIL), (0.15, [0, 1.2, 0], "out"), (0.45, [0, 1.0, 0]), (0.55, NIL)]},
                          "head": {"r": [(0, NIL), (0.15, [-24, 0, 0], "out"), (0.45, [-20, 0, 0]), (0.55, NIL)]},
                          **{b: {"r": sweep(1 if i % 2 == 0 else -1) if rank < 3 else [(0, NIL), (0.14, [-22, 0, 0], "out"), (0.25, [48, 0, 0], "hit"), (0.55, NIL)]} for i, b in enumerate(base)}})
    # 앞발 할퀴기 (0.3초 — 0.1 에 닿음): 뒷발로 서서 한 앞발을 크게
    claw = {"body": {"r": [(0, NIL), (0.05, [-26, -16, 0], "out"), (0.1, [-14, 22, 0], "snap"), (0.2, [-12, 18, 0]), (0.3, NIL)], "p": [(0, NIL), (0.1, [0, 2.5, -4], "snap"), (0.3, NIL)]},
            "head": {"r": [(0, NIL), (0.05, [14, 10, 0], "out"), (0.1, [16, -12, 10], "snap"), (0.3, NIL)]},
            "legFR": {"r": [(0, NIL), (0.05, [-140, 0, -50], "out"), (0.1, [-76, 0, 34], "snap"), (0.2, [-56, 0, 40]), (0.3, NIL)], "s": [(0, ONE), (0.05, [1.5, 1.5, 1.5], "out"), (0.1, [1.9, 2.1, 1.9], "snap"), (0.2, [1.6, 1.8, 1.6]), (0.3, ONE)]},
            "legFL": {"r": [(0, NIL), (0.05, [-30, 0, 0], "out"), (0.3, NIL)]},
            "legBR": {"r": [(0, NIL), (0.05, [24, 0, 0], "out"), (0.3, NIL)]}, "legBL": {"r": [(0, NIL), (0.05, [24, 0, 0], "out"), (0.3, NIL)]}}
    K.anim("claw_r", 0.3, claw)
    K.anim("claw_l", 0.3, flip(claw))
    # 뒤로 공중제비 (0.65초 — 0.3 에 꼬리가 눈앞을 아래에서 위로 쓸어 올림): 웅크렸다 뛰어올라 한 바퀴
    K.anim("flip", 0.65, {"root": {"r": [(0, NIL), (0.1, [14, 0, 0], "out"), (0.2, [-110, 0, 0], "in"), (0.3, [-226, 0, 0], "lin"), (0.42, [-326, 0, 0], "lin"), (0.52, [-360, 0, 0], "out"), (0.65, [-360, 0, 0])],
                                   "p": [(0, NIL), (0.1, [0, -1, 2], "out"), (0.2, [0, 19, 0], "out"), (0.3, [0, 24, 0], "out"), (0.4, [0, 17, 3], "in"), (0.52, [0, 0, 4], "in"), (0.58, [0, 1.2, 2]), (0.65, NIL)]},
                          **{b: {"r": [(0, NIL), (0.12, [-20, 0, 0], "out"), (0.24, [30, 0, 0], "snap"), (0.5, NIL)]} for b in base},
                          "legFR": {"r": [(0, NIL), (0.2, [-50, 0, 0]), (0.52, NIL)]}, "legFL": {"r": [(0, NIL), (0.2, [-50, 0, 0]), (0.52, NIL)]},
                          "legBR": {"r": [(0, NIL), (0.2, [56, 0, 0]), (0.52, NIL)]}, "legBL": {"r": [(0, NIL), (0.2, [56, 0, 0]), (0.52, NIL)]}})
    # 두 앞발로 내리찍음 (0.6초 — 0.25 에 땅): 일어섰다 온몸으로
    K.anim("pounce", 0.6, {"body": {"r": [(0, NIL), (0.14, [-58, 0, 0], "out"), (0.25, [16, 0, 0], "in"), (0.4, [12, 0, 0]), (0.6, NIL)], "p": [(0, NIL), (0.14, [0, 6, 3], "out"), (0.25, [0, -2, -7], "in"), (0.4, [0, -2, -7]), (0.6, NIL)]},
                           "head": {"r": [(0, NIL), (0.14, [30, 0, 0], "out"), (0.25, [-16, 0, 0], "in"), (0.6, NIL)]},
                           "legFR": {"r": [(0, NIL), (0.14, [-90, 0, -16], "out"), (0.25, [-44, 0, 0], "in"), (0.4, [-40, 0, 0]), (0.6, NIL)], "s": [(0, ONE), (0.14, [1.5, 1.6, 1.5], "out"), (0.25, [1.7, 1.5, 1.7], "in"), (0.4, [1.5, 1.4, 1.5]), (0.6, ONE)]},
                           "legFL": {"r": [(0, NIL), (0.14, [-90, 0, 16], "out"), (0.25, [-44, 0, 0], "in"), (0.4, [-40, 0, 0]), (0.6, NIL)], "s": [(0, ONE), (0.14, [1.5, 1.6, 1.5], "out"), (0.25, [1.7, 1.5, 1.7], "in"), (0.4, [1.5, 1.4, 1.5]), (0.6, ONE)]},
                           "legBR": {"r": [(0, NIL), (0.14, [58, 0, 0], "out"), (0.25, [-10, 0, 0], "in"), (0.6, NIL)]}, "legBL": {"r": [(0, NIL), (0.14, [58, 0, 0], "out"), (0.25, [-10, 0, 0], "in"), (0.6, NIL)]},
                           **{b: {"r": [(0, NIL), (0.14, [-24, 0, 0], "out"), (0.25, [26, 0, 0], "hit"), (0.6, NIL)]} for b in base}})
    if rank == 3:
        # 하늘에서 내려앉음 (끝 자세 = 늘 자세): 웅크려 떨어져 땅에서 눌렸다 일어섬
        K.anim("land", 0.5, {"root": {"s": [(0, [0.9, 1.16, 0.9]), (0.08, [1.22, 0.72, 1.22], "out"), (0.24, [0.95, 1.08, 0.95], "io"), (0.36, ONE, "io"), (0.5, ONE)]},
                             "head": {"r": [(0, [20, 0, 0]), (0.1, [30, 0, 0]), (0.3, [-6, 0, 0], "io"), (0.5, NIL)]}, **{b: {"r": [(0, [60, 0, 0]), (0.14, [34, 0, 0], "out"), (0.34, [-10, 0, 0], "io"), (0.5, NIL)]} for b in base}})
        # 울부짖음 (0.9초 — 0.3 부터): 고개를 하늘로 · 아홉 꼬리를 활짝
        K.anim("howl", 0.95, {"body": {"r": [(0, NIL), (0.16, [10, 0, 0], "out"), (0.3, [-20, 0, 0], "snap"), (0.75, [-18, 0, 0]), (0.95, NIL)]}, "head": {"r": [(0, NIL), (0.16, [16, 0, 0], "out"), (0.3, [-40, 0, 0], "snap"), (0.5, [-38, 6, 0]), (0.75, [-38, -6, 0]), (0.95, NIL)]},
                              "legFR": {"r": [(0, NIL), (0.3, [20, 0, 0], "snap"), (0.75, [18, 0, 0]), (0.95, NIL)]}, "legFL": {"r": [(0, NIL), (0.3, [20, 0, 0], "snap"), (0.75, [18, 0, 0]), (0.95, NIL)]},
                              "tailR": {"r": [(0, NIL), (0.3, [14, 0, -12], "snap"), (0.75, [12, 0, -10]), (0.95, NIL)]}, "tailL": {"r": [(0, NIL), (0.3, [14, 0, 12], "snap"), (0.75, [12, 0, 10]), (0.95, NIL)]}, "tailC": {"r": [(0, NIL), (0.3, [14, 0, 0], "snap"), (0.75, [12, 0, 0]), (0.95, NIL)]}})
        # 꼬리 불 쏘기 (0.5초 — 0.2 에 아홉 불이 나감): 꼬리를 뒤로 젖혔다 앞으로 튕김
        K.anim("volley", 0.5, {"body": {"r": [(0, NIL), (0.1, [-8, 0, 0], "out"), (0.2, [14, 0, 0], "hit"), (0.5, NIL)], "p": [(0, NIL), (0.2, [0, -1.4, 0], "hit"), (0.5, NIL)]}, "head": {"r": [(0, NIL), (0.1, [8, 0, 0], "out"), (0.2, [-14, 0, 0], "hit"), (0.5, NIL)]},
                               **{b: {"r": [(0, NIL), (0.1, [-26, 0, 0], "out"), (0.2, [40, 0, 0], "hit"), (0.5, NIL)]} for b in base}})
        # 온몸을 불덩이로 (뛰어오를 때 지키는 자세): 몸을 말고 꼬리로 감쌈
        curl = {"body": [30, 0, 0], "head": [40, 0, 0], "legFR": [-50, 0, 0], "legFL": [-50, 0, 0], "legBR": [50, 0, 0], "legBL": [50, 0, 0], "tailR": [86, 0, 30], "tailC": [92, 0, 0], "tailL": [86, 0, -30]}
        K.anim("curl", 0.25, {b: {"r": [(0, NIL), (0.25, v, "io")]} for b, v in curl.items()}, loop="hold")
    K.anim("summon", 0.35, {"root": popin(0.35, 4)})
    K.anim("vanish", 0.4, {"root": popout()})
    return K


def serpent_anims(K):
    segs = ["s%d" % i for i in range(SEG)]
    K.expr("idle", {**{s: {"r": [0, lt(160, 7, -34 * i), 0]} for i, s in enumerate(segs)}, "head": {"r": [lt(90, 3), lt(160, 8, -34 * SEG), lt(70, 5)]}, "jaw": {"r": [lt(120, 2, 0, 2), 0, 0]}})
    # 똬리 (되풀이 0.8초): 마디마다 26도씩 꺾여 둥근 고리 (반지름 15.6칸 = 크기 1 에서 약 1블록) — 고리 가운데가 뿌리에 오게 옮겨 (COIL_AT) 제자리에서 도는 소용돌이
    ring = {s: {"r": [(0, [-1.6, 26, 0]), (0.8, [-1.6, 26, 0])]} for i, s in enumerate(segs)}
    ring["s0"]["p"] = [(0, COIL_AT), (0.8, COIL_AT)]
    K.anim("coil", 0.8, {"root": {"r": [(0, [0, 0, 0]), (0.8, [0, -360, 0], "lin")]}, **ring, "head": {"r": [(0, [-10, 20, 0]), (0.8, [-10, 20, 0])]}, "jaw": {"r": [(0, [8, 0, 0]), (0.8, [8, 0, 0])]}}, loop=True)
    # 솟아 내리덮침 (0.8초 — 0.55 에 땅을 침): 몸을 곧추세웠다 머리부터 앞으로 내리꽂음. 뿌리 = 꼬리 쪽 (땅)
    up = [-70, -14, -6, -2, 2, 6, 10, 14, 16, 16, 14, 12]
    dn = [-54, -8, 2, 12, 20, 24, 22, 16, 10, 6, 2, 0]
    b = {}
    for i, s in enumerate(segs):
        b[s] = {"r": [(0, [up[i] * 0.3, 0, 0]), (0.3, [up[i], 0, 0], "out"), (0.42, [up[i] * 1.06, 0, 0]), (0.55, [dn[i], 0, 0], "in"), (0.68, [dn[i] * 0.96, 0, 0]), (0.8, [dn[i], 0, 0])]}
    b["head"] = {"r": [(0, NIL), (0.3, [8, 0, 0], "out"), (0.42, [-22, 0, 0]), (0.55, [22, 0, 0], "in"), (0.8, [18, 0, 0])]}
    b["jaw"] = {"r": [(0, NIL), (0.3, [14, 0, 0], "out"), (0.42, [36, 0, 0]), (0.55, [6, 0, 0], "in"), (0.8, [2, 0, 0])]}
    K.anim("strike", 0.8, b)
    # 거대한 몸으로 내리덮침 (0.7초 — 0.35 에 땅 · 반전 궁): 솟은 채 나타나 바로 내리꽂음
    b = {}
    for i, s in enumerate(segs):
        b[s] = {"r": [(0, [up[i] * 0.72, 0, 0]), (0.14, [up[i], 0, 0], "out"), (0.2, [up[i] * 1.06, 0, 0]), (0.35, [dn[i], 0, 0], "in"), (0.5, [dn[i] * 0.97, 0, 0]), (0.7, [dn[i], 0, 0])]}
    b["head"] = {"r": [(0, NIL), (0.14, [4, 0, 0], "out"), (0.2, [-22, 0, 0]), (0.35, [22, 0, 0], "in"), (0.7, [18, 0, 0])]}
    b["jaw"] = {"r": [(0, [14, 0, 0]), (0.2, [38, 0, 0]), (0.35, [6, 0, 0], "in"), (0.7, [2, 0, 0])]}
    K.anim("smash", 0.7, b)
    # 헤엄쳐 지나감 (되풀이 0.5초): 물결치며 곧게
    K.anim("swim", 0.5, {**{s: {"r": [(t, [9 * math.sin(2 * math.pi * (t / 0.5) - 0.62 * i), 13 * math.sin(2 * math.pi * (t / 0.5) - 0.62 * i + 1.2), 0], "lin") for t in [j * 0.05 for j in range(11)]]}
                            for i, s in enumerate(segs)}, "jaw": {"r": [(0, [14, 0, 0]), (0.5, [14, 0, 0])]}}, loop=True)
    K.anim("ride", 0.5, ride_keys(segs), loop=True)
    K.anim("summon", 0.35, {"root": {**popin(0.35, 8)}})
    K.anim("vanish", 0.45, {"root": popout(0.45, 12)})
    return K


RIDE = 8  # 사람이 서는 마디 (뿌리에서 RIDE × SEGL 칸 앞)


def ride_keys(segs):
    """사람을 태우고 헤엄침 (되풀이 0.5초 — 타이드 라이드): 선 자리 (RIDE 마디) 는 제자리 · 제 쪽으로 두고 꼬리만 물결치며, 목을 조금 들어 머리가 앞을 봄 (1인칭에서 머리가 시선 아래에 보임)"""
    out = {n: {"r": []} for n in segs}
    out["s0"]["p"] = []
    out["head"] = {"r": []}
    for q in range(11):
        t = q * 0.05
        w = 2 * math.pi * t / 0.5
        yaw = [0.0] + [(4 + 2.6 * (RIDE - i)) * math.sin(w + 0.8 * i) for i in range(1, RIDE)]
        yaw[0] = -sum(yaw)
        a = jx = jz = 0.0
        for v in yaw:  # 마디 i 의 쪽 = 앞 마디들의 합 → RIDE 마디가 (0, -RIDE × SEGL) 에 오게 뿌리를 옮김
            a += math.radians(v)
            jx -= SEGL * math.sin(a)
            jz -= SEGL * math.cos(a)
        for i, v in enumerate(yaw):
            out[segs[i]]["r"].append((t, [0, v, 0], "lin"))
        out["s0"]["p"].append((t, [-jx, 0, -RIDE * SEGL - jz], "lin"))
        sway = 3 * math.sin(w)
        for i, pitch in zip(range(RIDE, SEG), (-2, -12, -8, 8)):
            out[segs[i]]["r"].append((t, [pitch + 1.5 * math.sin(w + i), sway * 0.5, 0], "lin"))
        out["head"]["r"].append((t, [10, -sway, 0], "lin"))
    return {**out, "jaw": {"r": [(0, [12, 0, 0]), (0.5, [12, 0, 0])]}}


def bird_anims(K):
    K.expr("idle", {"body": {"r": [-4, 0, 0]}, "head": {"r": [lt(140, 3), lt(80, 8), lt(55, 6)]}, "tail": {"r": [lt(280, 5, 60), 0, 0]}, "legs": {"r": [lt(140, 4, 0, 20), 0, 0]}})

    def wings(a, b, sweep=0):
        return {"wingR": {"r": [(t, [0, -s, v], *e) for t, v, s, *e in a]}, "wingL": {"r": [(t, [0, s, -v], *e) for t, v, s, *e in a]},
                "wingR2": {"r": [(t, [0, -s, v], *e) for t, v, s, *e in b]}, "wingL2": {"r": [(t, [0, s, -v], *e) for t, v, s, *e in b]}}
    # 날갯짓 (되풀이 0.5초 — 내려칠 때 몸이 솟음)
    T = [i * 0.05 for i in range(11)]
    w1 = [(t, 12 + 36 * math.cos(4 * math.pi * t), 0, "lin") for t in T]
    w2 = [(t, 4 + 32 * math.cos(4 * math.pi * t - 1.1), 0, "lin") for t in T]
    K.anim("fly", 0.5, {**wings(w1, w2), "body": {"p": [(t, [0, -1.8 * math.cos(4 * math.pi * t - 0.5), 0], "lin") for t in T]}}, loop=True)
    # 활강 (되풀이): 날개를 활짝 편 채 조금씩 저음
    K.anim("glide", 0.4, {**wings([(0, 4, 8), (0.2, 12, 8), (0.4, 4, 8)], [(0, -6, 8), (0.2, 2, 8), (0.4, -6, 8)]), "body": {"r": [(0, [-4, 0, 0]), (0.4, [-4, 0, 0])]},
                          "legs": {"r": [(0, [60, 0, 0]), (0.4, [60, 0, 0])]}, "head": {"r": [(0, [4, 0, 0]), (0.4, [4, 0, 0])]}}, loop=True)
    # 내리꽂음 (0.35초): 날개를 접고 머리부터
    K.anim("dive", 0.35, {**wings([(0, 20, 0), (0.12, 40, 30, "out"), (0.35, 26, 58)], [(0, 10, 0), (0.12, 20, 20, "out"), (0.35, 6, 30)]),
                          "body": {"r": [(0, NIL), (0.14, [38, 0, 0], "out"), (0.35, [52, 0, 0])]}, "legs": {"r": [(0, [20, 0, 0]), (0.35, [70, 0, 0])]}})
    # 부르짖음 (0.6초 — 0.25 에 벼락): 날개를 위로 젖혔다 내리침
    K.anim("cry", 0.6, {**wings([(0, 0, 0), (0.2, 62, 0, "out"), (0.32, -34, 0, "hit"), (0.6, 0, 0)], [(0, 0, 0), (0.22, 34, 0, "out"), (0.36, -24, 0, "hit"), (0.6, 0, 0)]),
                        "body": {"r": [(0, NIL), (0.2, [-34, 0, 0], "out"), (0.32, [-10, 0, 0], "hit"), (0.6, NIL)], "p": [(0, NIL), (0.2, [0, -2, 0]), (0.34, [0, 5, 0], "out"), (0.6, NIL)]},
                        "head": {"r": [(0, NIL), (0.2, [-28, 0, 0], "out"), (0.32, [18, 0, 0], "hit"), (0.6, NIL)]}})
    # 몸을 말고 팽이처럼 돌며 들이받음 (되풀이 0.3초)
    K.anim("drill", 0.3, {**wings([(0, 18, 64), (0.3, 18, 64)], [(0, 8, 40), (0.3, 8, 40)]), "body": {"r": [(0, [58, 0, 0]), (0.3, [58, 0, 0])], "p": [(0, [0, -11, 0]), (0.3, [0, -11, 0])]}, "head": {"r": [(0, [-34, 0, 0]), (0.3, [-34, 0, 0])]},
                          "legs": {"r": [(0, [70, 0, 0]), (0.3, [70, 0, 0])]}, "root": {"r": [(0, [0, 0, 0]), (0.3, [0, 0, 360], "lin")], "p": [(0, [0, 17, 0]), (0.3, [0, 17, 0])]}}, loop=True)
    # 날개로 돌려 침 (0.5초 — 0.2 에 닿음): 날개를 펼친 채 한 바퀴
    K.anim("wingslash", 0.5, {**wings([(0, 0, 0), (0.08, 10, -30, "out"), (0.2, 4, 26, "snap"), (0.5, 0, 0)], [(0, 0, 0), (0.08, 10, -20, "out"), (0.2, -4, 24, "snap"), (0.5, 0, 0)]),
                              "root": {"r": [(0, NIL), (0.08, [0, 50, 0], "out"), (0.2, [-10, -180, -14], "in"), (0.34, [-4, -350, 0], "out"), (0.5, [0, -360, 0])], "p": [(0, NIL), (0.2, [0, 4, -3], "out"), (0.5, NIL)]}})
    # 두 날개로 땅을 내리침 (0.55초 — 0.2 에 닿음 · 거인)
    K.anim("slam", 0.55, {**wings([(0, 0, 0), (0.12, 74, -14, "out"), (0.2, -42, 30, "hit"), (0.34, -38, 28), (0.55, 0, 0)], [(0, 0, 0), (0.12, 40, 0, "out"), (0.22, -46, 30, "hit"), (0.34, -40, 26), (0.55, 0, 0)]),
                          "body": {"r": [(0, NIL), (0.12, [-26, 0, 0], "out"), (0.2, [26, 0, 0], "hit"), (0.55, NIL)], "p": [(0, NIL), (0.12, [0, 5, 2], "out"), (0.2, [0, -2, -4], "hit"), (0.55, NIL)]}, "head": {"r": [(0, NIL), (0.12, [-16, 0, 0], "out"), (0.2, [-14, 0, 0]), (0.55, NIL)]}})
    K.anim("summon", 0.35, {"root": popin(0.35, -6)})
    K.anim("vanish", 0.4, {"root": popout(0.4, 16)})
    return K


def stag_anims(K):
    K.expr("idle", {"body": {"p": [0, lt(150, 0.4), 0]}, "neck": {"r": [lt(150, 2), lt(60, 5), 0]}, "head": {"r": [lt(150, 2, 60), 0, lt(50, 5)]}, "tail": {"r": [lt(360, 14), 0, 0]}})
    g = lambda a, b: [(0, [a, 0, 0]), (0.15, [b, 0, 0], "io"), (0.3, [a, 0, 0], "io")]  # noqa: E731
    K.anim("gallop", 0.3, {"body": {"r": [(0, [10, 0, 0]), (0.15, [-10, 0, 0], "io"), (0.3, [10, 0, 0], "io")], "p": [(0, NIL), (0.07, [0, 4, 0], "out"), (0.15, [0, 1, 0]), (0.22, [0, 3.4, 0]), (0.3, NIL)]},
                           "neck": {"r": [(0, [14, 0, 0]), (0.15, [22, 0, 0], "io"), (0.3, [14, 0, 0], "io")]}, "head": {"r": [(0, [10, 0, 0]), (0.3, [10, 0, 0])]},
                           "legFR": {"r": g(-60, 46)}, "legFL": {"r": g(-46, 58)}, "legBR": {"r": g(54, -46)}, "legBL": {"r": g(42, -58)}}, loop=True)
    # 들이받음 (0.5초 — 0.2 에 닿음): 고개를 낮춰 뿔로 받아 올림
    K.anim("gore", 0.55, {"neck": {"r": [(0, [8, 0, 0]), (0.12, [30, 0, 0], "out"), (0.2, [34, 0, 0]), (0.3, [-18, 0, 0], "snap"), (0.55, NIL)]},
                          "head": {"r": [(0, NIL), (0.12, [30, 0, 0], "out"), (0.2, [34, 0, 0]), (0.3, [-14, 0, 0], "snap"), (0.55, NIL)]},
                          "body": {"r": [(0, NIL), (0.12, [8, 0, 0], "out"), (0.3, [-22, 0, 0], "snap"), (0.55, NIL)], "p": [(0, NIL), (0.2, [0, -1, -6], "in"), (0.3, [0, 3, -4], "out"), (0.55, NIL)]},
                          "legFR": {"r": [(0, NIL), (0.3, [-40, 0, 0], "snap"), (0.55, NIL)]}, "legFL": {"r": [(0, NIL), (0.3, [-30, 0, 0], "snap"), (0.55, NIL)]}})
    # 앞발굽 연타 (되풀이 0.2초): 뒷발로 서서 두 앞발굽을 번갈아
    st = {"body": [-40, 0, 0], "neck": [18, 0, 0], "head": [16, 0, 0], "legBR": [40, 0, 0], "legBL": [40, 0, 0]}
    K.anim("box", 0.2, {**{b: {"r": [(0, v), (0.2, v)]} for b, v in st.items()}, "root": {"p": [(0, [0, 2, 2]), (0.05, [0, 2.6, 1]), (0.1, [0, 2, 2]), (0.15, [0, 2.6, 1]), (0.2, [0, 2, 2])]},
                        "body": {"r": [(0, [-40, 10, 0]), (0.1, [-40, -10, 0], "io"), (0.2, [-40, 10, 0], "io")]},
                        "legFR": {"r": [(0, [-72, 0, 0]), (0.1, [-16, 0, -10], "io"), (0.2, [-72, 0, 0], "snap")], "s": [(0, [1.5, 1.8, 1.5]), (0.1, [1, 0.9, 1], "io"), (0.2, [1.5, 1.8, 1.5], "snap")]},
                        "legFL": {"r": [(0, [-16, 0, 10]), (0.1, [-72, 0, 0], "snap"), (0.2, [-16, 0, 10], "io")], "s": [(0, [1, 0.9, 1]), (0.1, [1.5, 1.8, 1.5], "snap"), (0.2, [1, 0.9, 1], "io")]}}, loop=True)
    # 일어섰다 두 앞발굽으로 내리찍음 (0.6초 — 0.25 에 땅)
    K.anim("stomp", 0.6, {"body": {"r": [(0, NIL), (0.14, [-54, 0, 0], "out"), (0.25, [12, 0, 0], "in"), (0.4, [10, 0, 0]), (0.6, NIL)], "p": [(0, NIL), (0.14, [0, 6, 3], "out"), (0.25, [0, -2, -6], "in"), (0.4, [0, -2, -6]), (0.6, NIL)]},
                          "neck": {"r": [(0, NIL), (0.14, [20, 0, 0], "out"), (0.25, [10, 0, 0], "in"), (0.6, NIL)]},
                          "legFR": {"r": [(0, NIL), (0.14, [-88, 0, 0], "out"), (0.25, [-34, 0, 0], "in"), (0.4, [-30, 0, 0]), (0.6, NIL)]}, "legFL": {"r": [(0, NIL), (0.14, [-88, 0, 0], "out"), (0.25, [-34, 0, 0], "in"), (0.4, [-30, 0, 0]), (0.6, NIL)]},
                          "legBR": {"r": [(0, NIL), (0.14, [54, 0, 0], "out"), (0.25, [-8, 0, 0], "in"), (0.6, NIL)]}, "legBL": {"r": [(0, NIL), (0.14, [54, 0, 0], "out"), (0.25, [-8, 0, 0], "in"), (0.6, NIL)]}})
    K.anim("summon", 0.35, {"root": popin(0.35, 6)})
    K.anim("vanish", 0.4, {"root": popout(0.4, 10)})
    return K


def bear_anims(K):
    K.expr("idle", {"body": {"p": [0, lt(110, 0.4), 0]}, "head": {"r": [lt(110, 3), lt(50, 6), lt(42, 5)]}, "jaw": {"r": [lt(110, 2, 0, 2), 0, 0]}, "tail": {"r": [0, lt(300, 14), 0]}})
    # 일어섬 (0.6초 — 끝 자세를 지킴): 뒷발로 서서 두 앞발을 치켜듦 (발바닥 젤리가 보임)
    stand = {"body": [-62, 0, 0], "head": [44, 0, 0], "armR": [-96, 0, 40], "armL": [-96, 0, -40], "legR": [62, 0, 0], "legL": [62, 0, 0], "jaw": [26, 0, 0]}
    K.anim("rear", 0.6, {**{b: {"r": [(0, NIL), (0.15, [v[0] * -0.06, 0, 0], "out"), (0.6, v, "back")]} for b, v in stand.items()},
                         "root": {"p": [(0, NIL), (0.6, [0, 2, 3])]}}, loop="hold")
    # 내리찍음 (0.45초 — 0.25 에 땅을 침): 일어선 자세에서 두 앞발을 앞 땅에
    K.anim("slam", 0.5, {**{b: {"r": [(0, v), (0.1, [v[0] * 1.12, v[1], v[2]], "out"), (0.25, e, "in"), (0.5, e)]} for (b, v), e in zip(stand.items(), (
        [12, 0, 0], [-16, 0, 0], [-18, 0, -4], [-18, 0, 4], [-12, 0, 0], [-12, 0, 0], [16, 0, 0]))}, "root": {"p": [(0, [0, 2, 3]), (0.1, [0, 5, 2], "out"), (0.25, [0, -1.5, -5], "in"), (0.5, [0, -1, -5])]}}, loop="hold")
    K.anim("roar", 0.8, {"body": {"r": [(0, NIL), (0.2, [-10, 0, 0], "out"), (0.7, [-8, 0, 0]), (0.8, NIL)]}, "head": {"r": [(0, NIL), (0.2, [-26, 0, 0], "out"), (0.45, [-22, 10, 0]), (0.7, [-22, -10, 0]), (0.8, NIL)]},
                         "jaw": {"r": [(0, NIL), (0.2, [30, 0, 0], "out"), (0.7, [28, 0, 0]), (0.8, NIL)]}})
    # 앞발로 휘갈김 (0.4초 — 0.18 에 닿음)
    K.anim("swipe", 0.45, {"armR": {"r": [(0, NIL), (0.1, [-50, 0, -60], "out"), (0.18, [-70, 0, 40], "snap"), (0.45, NIL)]}, "body": {"r": [(0, NIL), (0.1, [-14, 0, 0], "out"), (0.18, [6, 0, 0], "snap"), (0.45, NIL)]},
                           "jaw": {"r": [(0, NIL), (0.1, [26, 0, 0]), (0.45, NIL)]}})
    # 걸음 (되풀이 0.6초 — 곁에서 따라올 때): 뒤뚱뒤뚱
    wk = lambda a, b: [(0, [a, 0, 0]), (0.3, [b, 0, 0], "io"), (0.6, [a, 0, 0], "io")]  # noqa: E731
    K.anim("walk", 0.6, {"armR": {"r": wk(-28, 26)}, "armL": {"r": wk(26, -28)}, "legR": {"r": wk(28, -28)}, "legL": {"r": wk(-28, 28)},
                         "body": {"r": [(0, [0, 0, 5]), (0.3, [0, 0, -5], "io"), (0.6, [0, 0, 5], "io")], "p": [(0, NIL), (0.15, [0, 1.2, 0]), (0.3, NIL), (0.45, [0, 1.2, 0]), (0.6, NIL)]},
                         "head": {"r": [(0, [4, 3, -4]), (0.3, [4, -3, 4], "io"), (0.6, [4, 3, -4], "io")]}}, loop=True)
    # 뛰어오름 (끝 자세를 지킴): 네 발을 활짝 펴고 배를 아래로
    star = {"body": [-26, 0, 0], "head": [14, 0, 0], "armR": [-80, 0, 58], "armL": [-80, 0, -58], "legR": [64, 0, 30], "legL": [64, 0, -30], "jaw": [24, 0, 0]}
    K.anim("leap", 0.3, {**{b: {"r": [(0, NIL), (0.1, [-v[0] * 0.3, 0, 0], "out"), (0.3, v, "out")]} for b, v in star.items()}, "root": {"s": [(0, ONE), (0.1, [1.12, 0.82, 1.12], "out"), (0.2, [0.94, 1.1, 0.94], "out"), (0.3, ONE, "io")]}}, loop="hold")
    # 배로 깔아뭉갬 (0.55초 — 0.1 에 땅): 납작하게 눌렸다 튕겨 일어남
    flat = {**star, "body": [4, 0, 0], "head": [-16, 0, 0], "armR": [-70, 0, 74], "armL": [-70, 0, -74], "legR": [70, 0, 50], "legL": [70, 0, -50]}
    K.anim("flop", 0.6, {**{b: {"r": [(0, star[b]), (0.1, v, "in"), (0.34, v), (0.6, NIL, "io")]} for b, v in flat.items()},
                         "root": {"p": [(0, NIL), (0.1, [0, -3.4, 0], "in"), (0.34, [0, -3.0, 0]), (0.46, [0, 2, 0], "out"), (0.6, NIL, "in")], "s": [(0, ONE), (0.1, [1.26, 0.6, 1.26], "in"), (0.2, [1.08, 0.9, 1.08], "out"), (0.34, [1.1, 0.88, 1.1]), (0.6, ONE, "io")]}})
    K.anim("summon", 0.45, {"root": {"s": [(0, [1.1, 0.05, 1.1]), (0.3, [0.96, 1.12, 0.96], "out"), (0.45, ONE, "io")], "p": [(0, [0, -6, 0]), (0.3, NIL, "out"), (0.45, NIL)]}})
    K.anim("vanish", 0.5, {"root": {"s": [(0, ONE), (0.15, [1.06, 0.94, 1.06]), (0.5, [1.0, 0.03, 1.0], "in")]}})
    return K


# ------------------------------------------------------------------ 등록

def _m(make, anims, **d):
    return (lambda: anims(make())), d


MOBS = {
    "spirit_fox": _m(lambda: fox(), lambda K: fox_anims(K, 1), move=0.42, box=[0.7, 1.0]),
    "spirit_fox3": _m(lambda: fox("spirit_fox3", 2), lambda K: fox_anims(K, 2), move=0.42, box=[0.7, 1.0]),
    "spirit_ninetail": _m(lambda: fox("spirit_ninetail", 3), lambda K: fox_anims(K, 3), move=0.42, box=[0.7, 1.0]),
    "spirit_serpent": _m(lambda: serpent(), serpent_anims, move=0.3, box=[0.8, 0.8], fly=True),
    "spirit_leviathan": _m(lambda: serpent("spirit_leviathan", 2), serpent_anims, move=0.3, box=[0.8, 0.8], fly=True),
    "spirit_bird": _m(lambda: bird(), bird_anims, move=0.4, box=[0.8, 0.9], fly=True),
    "spirit_thunderbird": _m(lambda: bird("spirit_thunderbird", 2), bird_anims, move=0.4, box=[0.8, 0.9], fly=True),
    "spirit_stag": _m(lambda: stag(), stag_anims, move=0.42, box=[0.9, 1.6]),
    "spirit_elk": _m(lambda: stag("spirit_elk", 2), stag_anims, move=0.42, box=[0.9, 1.6]),
    "spirit_bear": _m(lambda: bear(), bear_anims, move=0.3, box=[1.3, 1.6]),
}
FOXP = ((["idle"], 0.0), (["idle", "run"], 0.0), (["idle", "bite"], 0.15), (["idle", "whip"], 0.24), (["idle", "claw_r"], 0.05), (["idle", "claw_r"], 0.1), (["idle", "flip"], 0.2), (["idle", "flip"], 0.3), (["idle", "flip"], 0.35), (["idle", "pounce"], 0.14), (["idle", "pounce"], 0.25))
SERP = ((["idle"], 0.0), (["coil"], 0.0), (["strike"], 0.4), (["strike"], 0.55), (["swim"], 0.1), (["ride"], 0.0), (["ride"], 0.15), (["smash"], 0.0), (["smash"], 0.35))
BIRP = ((["idle"], 0.0), (["idle", "fly"], 0.0), (["idle", "fly"], 0.25), (["idle", "glide"], 0.2), (["idle", "dive"], 0.3), (["idle", "cry"], 0.2), (["idle", "drill"], 0.05), (["idle", "wingslash"], 0.2), (["idle", "slam"], 0.12), (["idle", "slam"], 0.22))
STAP = ((["idle"], 0.0), (["idle", "gallop"], 0.0), (["idle", "gore"], 0.2), (["idle", "gore"], 0.3), (["idle", "box"], 0.0), (["idle", "box"], 0.1), (["idle", "stomp"], 0.14), (["idle", "stomp"], 0.25))
POSES = {
    "spirit_fox": FOXP, "spirit_fox3": FOXP, "spirit_serpent": SERP, "spirit_leviathan": SERP, "spirit_bird": BIRP, "spirit_thunderbird": BIRP, "spirit_stag": STAP, "spirit_elk": STAP,
    "spirit_ninetail": ((["idle"], 0.0), (["idle", "land"], 0.08), (["idle", "howl"], 0.4), (["idle", "volley"], 0.1), (["idle", "volley"], 0.2), (["idle", "curl"], 0.25), (["idle", "pounce"], 0.25), (["idle", "run"], 0.0)),
    "spirit_bear": ((["idle"], 0.0), (["idle", "rear"], 0.6), (["idle", "slam"], 0.25), (["idle", "roar"], 0.3), (["idle", "swipe"], 0.1), (["idle", "walk"], 0.0), (["idle", "leap"], 0.3), (["idle", "flop"], 0.1)),
}


def write_json(path, o, compact=True):
    with open(path, "w", encoding="utf-8") as f:
        json.dump(o, f, ensure_ascii=False, **({"separators": (",", ":")} if compact else {"indent": 1}))
        f.write("\n")


def build(key):
    K = MOBS[key][0]()
    K.settle()
    K.export(ART)
    d = os.path.join(ART, key)
    geo = json.load(open(os.path.join(d, key + ".geo.json"), encoding="utf-8"))
    g = geo["minecraft:geometry"][0]
    g["description"]["identifier"] = f"geometry.rpg.monster.{key}"
    from PIL import Image
    return K, geo, Image.open(os.path.join(d, key + ".png")).convert("RGBA"), Image.open(os.path.join(d, key + "_glow.png")).convert("RGBA"), K.anims


def install(key, geo, im, glow, anims):
    """룬 스킬의 몹과 같은 등록 (tools/rune_mobs_art.py install)"""
    beh_def = MOBS[key][1]
    beh = json.load(open(R.BEHAVIOR, encoding="utf-8"))
    beh["rpg:" + key] = R.behavior(fam=key, health=40, **beh_def)
    write_json(R.BEHAVIOR, beh)
    cl = json.load(open(R.CLIENT, encoding="utf-8"))
    os.makedirs(R.TEX, exist_ok=True)
    eid, tex = "rpg:" + key, f"textures/entity/rpg/allies/{key}"
    cl["entities"][eid] = {"identifier": eid, "materials": {"default": "entity_emissive"}, "textures": {"default": tex}, "geometry": {"default": f"geometry.rpg.monster.{key}"},
                           "animations": {n: f"animation.rpg.monster.{key}.{n}" for n in anims}, "scripts": {"animate": ["idle"]}, "render_controllers": ["controller.render.default"]}
    g = geo["minecraft:geometry"][0]
    cl["models"][g["description"]["identifier"]] = {"description": g["description"], "bones": g["bones"]}
    for n in [n for n in cl["animations"] if n.startswith(f"animation.rpg.monster.{key}.")]:
        del cl["animations"][n]
    for n, an in anims.items():
        cl["animations"][f"animation.rpg.monster.{key}.{n}"] = an
    im.save(os.path.join(R.TEX, key + ".png"), optimize=True)
    if np.asarray(glow)[..., 3].any():
        glow.save(os.path.join(R.TEX, key + "_emissive.png"), optimize=True)
        if tex not in cl["emissive"]:
            cl["emissive"].append(tex)
    write_json(R.CLIENT, cl)


GONE = ("spirit_chimera", "brawler_fire", "brawler_bolt", "brawler_rock", "brawler_ice", "brawler_water")  # 1판의 몸 (2판에서 뺌)


def drop(keys):
    """게임 자원에서 지움 (행동 · 그리기 등록 · 그림 · 도구 그림)"""
    import shutil
    beh = json.load(open(R.BEHAVIOR, encoding="utf-8"))
    cl = json.load(open(R.CLIENT, encoding="utf-8"))
    for key in keys:
        beh.pop("rpg:" + key, None)
        cl["entities"].pop("rpg:" + key, None)
        cl["models"].pop(f"geometry.rpg.monster.{key}", None)
        for n in [n for n in cl["animations"] if n.startswith(f"animation.rpg.monster.{key}.")]:
            del cl["animations"][n]
        t = f"textures/entity/rpg/allies/{key}"
        if t in cl["emissive"]:
            cl["emissive"].remove(t)
        for f in (key + ".png", key + "_emissive.png"):
            if os.path.exists(os.path.join(R.TEX, f)):
                os.remove(os.path.join(R.TEX, f))
        shutil.rmtree(os.path.join(ART, key), ignore_errors=True)
    write_json(R.BEHAVIOR, beh)
    write_json(R.CLIENT, cl)


def main():
    a = sys.argv[1:]
    if a[:1] == ["--drop"]:
        drop(a[1:] or GONE)
        return
    folder = None
    if "--preview" in a:
        i = a.index("--preview")
        folder = a[i + 1]
        a = a[:i] + a[i + 2:]
    for key in [k for k in a if k in MOBS] or list(MOBS):
        K, geo, im, glow, anims = build(key)
        if folder:
            import bedrock_preview as BP
            from PIL import Image
            os.makedirs(folder, exist_ok=True)
            out = []
            for names, t in POSES.get(key, ((["idle"], 0.0),)):
                p = os.path.join(folder, f"{key}_{'_'.join(names)}_{t:.2f}.png")
                BP.sheet(geo, im, anims, names, t, p, label=key)
                out.append(Image.open(p))
            sh = Image.new("RGB", (max(o.width for o in out), sum(o.height for o in out)))
            y = 0
            for o in out:
                sh.paste(o, (0, y))
                y += o.height
            sh.save(os.path.join(folder, key + ".png"))
            continue
        install(key, geo, im, glow, anims)


if __name__ == "__main__":
    main()
