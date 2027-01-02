#!/usr/bin/env python3
"""정령술사의 정령들 (2027-01-02 — 사용자 카드 답 "동물 정령" · 반전 "속성을 바꿔 입는 정령"): 큰 덩어리 그림체 (tools/chunky.py — 발드르와 같은 도구) 로 그린 3D 몹.

  spirit_fox 불여우 · spirit_serpent 물뱀 · spirit_bird 번개새 · spirit_stag 얼음사슴 · spirit_bear 바위곰 — 1차 · 각성이 부르는 동물 정령 (크기만 다르게)
  spirit_ninetail 구미호 · spirit_chimera 다섯 정령이 합쳐진 짐승 — 각성
  brawler_fire · _bolt · _rock · _ice · _water — 반전이 스킬 동안 입는 정령의 몸 (뼈대 · 동작은 같고 모양 · 색이 속성마다 다름)

행동 · 그리기 등록은 룬 스킬의 몹 (tools/rune_mobs_art.py 의 allies 무리) 과 같은 자리, 모드 없는 클라이언트의 뼈 모델은 그 뒤 python3 tools/vanilla_models.py.

  python3 tools/spirit_mobs.py [키 …]                  # 게임 자원으로
  python3 tools/spirit_mobs.py --preview 폴더 [키 …]   # 확인용 그림만 (자세마다 앞 · 옆 · 뒤)

좌표: 앞 = -z, 오른쪽 = +x, y 위 · 한 칸 = 1/16 블록 × 부르는 크기. 늘 트는 동작 idle, 나머지는 스킬이 틈.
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


# ------------------------------------------------------------------ 불여우

F_FUR = ("#ff9a4a", "#e8581c", "#a82c12")
F_CREAM = ("#fff4d8", "#ffdca6", "#e8a866")
F_SOCK = ("#7a2418", "#521410", "#300a0a")
F_FIRE = ("#e02c08", "#ff5a10", "#ff9a1c", "#ffd23c", "#fff6a8")


def fox(key="spirit_fox", tails=1):
    K = Boss(key, 1.0)
    red, cream, sock = fur(F_FUR, 1), fur(F_CREAM, 2), fur(F_SOCK, 3)
    K.bone("root", None, [0, 0, 0])
    K.bone("body", "root", [0, 10, 3])
    K.box("body", [-4, 7, -7], [8, 8, 15], fur(F_FUR, 4, low="#ffdca6", rows=2))
    K.box("body", [-4.5, 6, -10], [9, 8, 5], cream)  # 가슴 털
    K.box("body", [-3, 5, -9], [6, 2, 3], cream)
    for i, (z, w, h) in enumerate(((-6, 3, 4), (-2, 3, 5), (2, 3, 4), (5, 2, 3))):  # 등의 불갈기
        K.box("body", [-w / 2, 14.5, z], [w, h, 3], glowing(F_FIRE, seed=i), r=[-22.5, 0, 0], p=[0, 15, z + 1.5])
    K.bone("head", "body", [0, 13, -9])
    K.box("head", [-4.5, 11, -17], [9, 8, 8], stamp(stamp(red, ["ww.....ww", "wwk...kww", "www...www"], {"w": ("#ffdca6", False), "k": ("#300a0a", False)}, dy=2),
                                                     ["y.......y", "yy.....yy"], {"y": ("#fff6a8", True)}, dy=0))
    K.box("head", [-2, 11, -21], [4, 4, 4], stamp(cream, ["kk"], {"k": ("#300a0a", False)}, dy=-1))
    K.box("head", [-5.5, 11, -13], [11, 4, 3], cream)  # 볼 털
    for sg in (1, -1):
        K.box("head", [0.5 if sg > 0 else -5.5, 18.5, -14], [5, 4, 2], stamp(red, ["ddd", "ddd"], {"d": ("#521410", False)}, dy=1))
        K.box("head", [1.5 if sg > 0 else -5, 22.5, -14], [3.5, 3, 2], stamp(red, ["d"], {"d": ("#521410", False)}, dy=1))
        K.box("head", [2.5 if sg > 0 else -4.5, 25.5, -14], [2, 2.5, 2], glowing(F_FIRE[1:], seed=3))  # 귀 끝 불씨
    for n, x, z, d in (("legFR", 2.4, -6, 3), ("legFL", -2.4, -6, 3), ("legBR", 2.4, 5, 4), ("legBL", -2.4, 5, 4)):
        K.bone(n, "body" if n[3] == "B" else "body", [x, 8, z])
        K.box(n, [x - 1.5, 0, z - d / 2], [3, 9, d], C.split(red, sock, 5))
        K.box(n, [x - 1.5, 0, z - d / 2 - 1], [3, 2, 1], glowing(F_FIRE[1:4], seed=5))  # 발끝 불씨
    if tails == 1:
        K.bone("tail1", "body", [0, 12, 7], [38, 0, 0])
        K.box("tail1", [-2, 10, 7], [4, 4, 6], red)
        K.bone("tail2", "tail1", [0, 12, 12], [-22, 0, 0])
        K.box("tail2", [-3.5, 8.5, 12], [7, 7, 9], red)
        K.bone("tail3", "tail2", [0, 12, 20], [-20, 0, 0])
        K.box("tail3", [-3, 9, 20], [6, 6, 6], along(F_FIRE, seed=8))
        K.box("tail3", [-1.5, 10.5, 26], [3, 3, 4], lit("#fff6a8"))
    return K


def fox_anims(K, tails=("tail1", "tail2", "tail3")):
    T = {t: {"r": [lt(150, 4, 40 * i), lt(110, 9, 60 * i), 0]} for i, t in enumerate(tails)}
    K.expr("idle", {"body": {"p": [0, lt(200, 0.35), 0]}, "head": {"r": [lt(200, 2), lt(70, 6), 0]}, **T})
    run = lambda a, b: [(0, [a, 0, 0]), (0.1, [b, 0, 0], "io"), (0.2, [a, 0, 0], "io")]  # noqa: E731
    K.anim("run", 0.2, {"body": {"r": [(0, [8, 0, 0]), (0.1, [-8, 0, 0], "io"), (0.2, [8, 0, 0], "io")], "p": [(0, [0, 1, 0]), (0.05, [0, 3, 0]), (0.1, [0, 1, 0]), (0.2, [0, 1, 0])]},
                        "head": {"r": [(0, [-6, 0, 0]), (0.1, [6, 0, 0], "io"), (0.2, [-6, 0, 0], "io")]},
                        "legFR": {"r": run(-58, 46)}, "legFL": {"r": run(-48, 54)}, "legBR": {"r": run(52, -46)}, "legBL": {"r": run(44, -54)},
                        tails[0]: {"r": [(0, [-30, 0, 0]), (0.1, [-16, 0, 0]), (0.2, [-30, 0, 0])]}}, loop=True)
    # 물기 (0.35초 — 0.15 에 닿음): 몸을 낮췄다 앞으로 튕겨 묾
    K.anim("bite", 0.4, {"body": {"r": [(0, NIL), (0.08, [14, 0, 0], "out"), (0.15, [-16, 0, 0], "snap"), (0.28, [-8, 0, 0]), (0.4, NIL)],
                                  "p": [(0, NIL), (0.08, [0, -2, 4], "out"), (0.15, [0, 3, -7], "snap"), (0.4, NIL)]},
                         "head": {"r": [(0, NIL), (0.08, [-34, 0, 0], "out"), (0.15, [26, 0, 0], "snap"), (0.25, [18, 12, 0]), (0.4, NIL)]},
                         "legFR": {"r": [(0, NIL), (0.15, [-60, 0, 0], "snap"), (0.4, NIL)]}, "legFL": {"r": [(0, NIL), (0.15, [-50, 0, 0], "snap"), (0.4, NIL)]}})
    # 꼬리 휘두름 (0.5초 — 0.25 에 여우불이 나감): 몸을 낮추고 꼬리를 세워 좌우로 크게
    K.anim("whip", 0.55, {"body": {"r": [(0, NIL), (0.15, [16, 0, 0], "out"), (0.45, [14, 0, 0]), (0.55, NIL)], "p": [(0, NIL), (0.15, [0, -2.5, 0], "out"), (0.45, [0, -2.5, 0]), (0.55, NIL)]},
                          "head": {"r": [(0, NIL), (0.15, [-22, 0, 0], "out"), (0.45, [-20, 0, 0]), (0.55, NIL)]},
                          tails[0]: {"r": [(0, NIL), (0.12, [40, 46, 0], "out"), (0.24, [46, -50, 0], "io"), (0.36, [46, 44, 0], "io"), (0.55, NIL)]},
                          tails[1]: {"r": [(0, NIL), (0.14, [10, 26, 0], "out"), (0.27, [10, -30, 0], "io"), (0.39, [10, 26, 0], "io"), (0.55, NIL)]}})
    K.anim("summon", 0.35, {"root": popin(0.35, 4)})
    K.anim("vanish", 0.4, {"root": popout()})
    return K


# ------------------------------------------------------------------ 물뱀

W_BODY = ("#5cd0ff", "#1c84e0", "#0c48a0")
W_BELLY = ("#f2feff", "#b8f0ff", "#6cc4ec")
W_FIN = ("#18b8e8", "#5ceaff", "#c8fcff")
SEG = 12
COIL_AT = [15.07, 0, -3.5]  # 똬리 고리의 가운데를 뿌리에 (칸)


def serpent(key="spirit_serpent"):
    K = Boss(key, 1.0)
    K.bone("root", None, [0, 0, 0])
    wid = [2.5, 3.5, 4.5, 5.5, 6.5, 7, 7.5, 7.5, 7, 6.5, 6, 5.5]
    prev = "root"
    L = 7.0
    for i in range(SEG):
        n = "s%d" % i
        z = -L * i
        K.bone(n, prev, [0, 5, z])
        w = wid[i]
        scale = C.split(fur(W_BODY, 20 + i), fur(W_BELLY, 40 + i), 2)
        K.box(n, [-w / 2, 5 - w / 2, z - L - 0.5], [w, w, L + 1], scale)
        if i >= 2:  # 등지느러미
            h = 2.5 + 1.6 * math.sin(math.pi * (i - 1) / SEG)
            K.box(n, [-0.5, 5 + w / 2, z - L + 1], [1, h, L - 2], glowing(W_FIN, seed=i))
        prev = n
    K.box("s0", [-0.5, 2, -4], [1, 6, 8], glowing(W_FIN, seed=77))  # 꼬리 지느러미
    K.box("s0", [-0.5, 0.5, 3], [1, 9, 4], glowing(W_FIN, seed=78))
    z = -L * SEG
    K.bone("head", prev, [0, 5, z])
    K.box("head", [-4.5, 1.5, z - 9], [9, 8, 9], stamp(C.split(fur(W_BODY, 60), fur(W_BELLY, 61), 2), ["y.....y", "yy...yy"], {"y": ("#fffbd0", True)}, dy=-1))
    K.box("head", [-3.5, 3.5, z - 14], [7, 4, 5], stamp(fur(W_BODY, 62), ["k..k"], {"k": ("#0a2c5c", False)}, dy=-1))
    for sg in (1, -1):
        K.box("head", [3.5 if sg > 0 else -5.5, 9, z - 5], [2, 2, 7], lit("#c8fcff"), r=[22.5, 0, 0], p=[4.5 * sg, 10, z - 5])  # 뿔
        K.box("head", [4.5 if sg > 0 else -5.5, 1, z - 6], [1, 9, 6], glowing(W_FIN, seed=80), r=[0, 22.5 * sg, 0], p=[4.5 * sg, 5, z - 6])  # 볼 지느러미
    K.bone("jaw", "head", [0, 3, z - 3])
    K.box("jaw", [-3, 1, z - 13], [6, 2.5, 10], stamp(fur(W_BELLY, 63), ["rrrr", "rrrr", "rrrr"], {"r": ("#ff7c9c", False)}, face="top"))
    for x in (-3, 2):
        K.box("jaw", [x, 3.5, z - 13], [1, 1.5, 2], lit("#ffffff"))
    return K


def serpent_anims(K):
    segs = ["s%d" % i for i in range(SEG)]
    K.expr("idle", {**{s: {"r": [0, lt(160, 7, -34 * i), 0]} for i, s in enumerate(segs)}, "head": {"r": [0, lt(160, 8, -34 * SEG), 0]}, "jaw": {"r": [lt(120, 4, 0, 4), 0, 0]}})
    # 똬리 (되풀이 0.8초): 마디마다 26도씩 꺾여 둥근 고리 (반지름 15.6칸 = 크기 1 에서 약 1블록) — 고리 가운데가 뿌리에 오게 옮겨 (COIL_AT) 제자리에서 도는 소용돌이
    ring = {s: {"r": [(0, [-1.6, 26, 0]), (0.8, [-1.6, 26, 0])]} for i, s in enumerate(segs)}
    ring["s0"]["p"] = [(0, COIL_AT), (0.8, COIL_AT)]
    K.anim("coil", 0.8, {"root": {"r": [(0, [0, 0, 0]), (0.8, [0, -360, 0], "lin")]}, **ring, "head": {"r": [(0, [-16, 20, 0]), (0.8, [-16, 20, 0])]}, "jaw": {"r": [(0, [10, 0, 0]), (0.8, [10, 0, 0])]}}, loop=True)
    # 솟아 내리덮침 (0.8초 — 0.55 에 땅을 침): 몸을 곧추세웠다 머리부터 앞으로 내리꽂음. 뿌리 = 꼬리 쪽 (땅)
    up = [-70, -14, -6, -2, 2, 6, 10, 14, 16, 16, 14, 12]
    dn = [-54, -8, 2, 12, 20, 24, 22, 16, 10, 6, 2, 0]
    b = {}
    for i, s in enumerate(segs):
        b[s] = {"r": [(0, [up[i] * 0.3, 0, 0]), (0.3, [up[i], 0, 0], "out"), (0.42, [up[i] * 1.06, 0, 0]), (0.55, [dn[i], 0, 0], "in"), (0.68, [dn[i] * 0.96, 0, 0]), (0.8, [dn[i], 0, 0])]}
    b["head"] = {"r": [(0, NIL), (0.3, [8, 0, 0], "out"), (0.42, [-22, 0, 0]), (0.55, [22, 0, 0], "in"), (0.8, [18, 0, 0])]}
    b["jaw"] = {"r": [(0, NIL), (0.3, [20, 0, 0], "out"), (0.42, [46, 0, 0]), (0.55, [8, 0, 0], "in"), (0.8, [4, 0, 0])]}
    K.anim("strike", 0.8, b)
    # 헤엄쳐 지나감 (되풀이 0.5초): 물결치며 곧게
    K.anim("swim", 0.5, {**{s: {"r": [(t, [9 * math.sin(2 * math.pi * (t / 0.5) - 0.62 * i), 13 * math.sin(2 * math.pi * (t / 0.5) - 0.62 * i + 1.2), 0], "lin") for t in [j * 0.05 for j in range(11)]]}
                            for i, s in enumerate(segs)}, "jaw": {"r": [(0, [22, 0, 0]), (0.5, [22, 0, 0])]}}, loop=True)
    K.anim("summon", 0.35, {"root": {**popin(0.35, 8)}})
    K.anim("vanish", 0.45, {"root": popout(0.45, 12)})
    return K


# ------------------------------------------------------------------ 번개새

B_BODY = ("#7c62ec", "#4a34b4", "#241668")
B_DARK = ("#4a34b4", "#2c1c80", "#180e4c")
B_GOLD = ("#ff9c00", "#ffc814", "#fff04c", "#ffffd0")


def bird(key="spirit_bird"):
    K = Boss(key, 1.0)
    K.bone("root", None, [0, 0, 0])
    K.bone("body", "root", [0, 10, 0])
    K.box("body", [-4, 6, -6], [8, 7, 13], fur(B_BODY, 1, low="#fff04c", rows=1))
    K.box("body", [-3, 5, -8], [6, 7, 4], fur(("#fff8c8", "#ffe26a", "#d89a1c"), 2))  # 가슴
    K.bone("head", "body", [0, 12, -6])
    K.box("head", [-3.5, 10, -12], [7, 7, 7], stamp(fur(B_BODY, 3), ["y...y", "yy.yy"], {"y": ("#ffffd0", True)}, dy=0))
    K.box("head", [-1.5, 11, -17], [3, 3, 5], glowing(B_GOLD[:3], seed=1))  # 부리
    K.box("head", [-1, 10, -15.5], [2, 1.5, 3.5], lit("#d87c00"))
    for i, (y, z, h) in enumerate(((16, -11, 5), (16, -8, 7), (15, -5, 6))):  # 볏 (뒤로 누운 번개)
        K.box("head", [-1, y, z], [2, h, 2], glowing(B_GOLD, seed=4 + i), r=[22.5, 0, 0], p=[0, y, z + 1])
    for sg, s in ((1, "R"), (-1, "L")):
        X = lambda a, w: a if sg > 0 else -a - w  # noqa: E731,B023
        K.bone("wing" + s, "body", [4 * sg, 12, -2])
        K.box("wing" + s, [X(4, 10), 11, -6], [10, 2, 4], fur(B_DARK, 5))
        K.box("wing" + s, [X(4, 10), 11.2, -2], [10, 1.5, 9], C.edge(fur(B_BODY, 6), "#fff04c", {"top": "t", "bottom": "b", "back": "a"}))
        K.bone("wing" + s + "2", "wing" + s, [14 * sg, 12, -2])
        K.box("wing" + s + "2", [X(14, 12), 11.1, -5.5], [12, 1.8, 3.5], fur(B_DARK, 7))
        for i, (a, n) in enumerate(((14, 9), (18, 8), (22, 6.5))):  # 깃 셋 (끝이 번개)
            K.box("wing" + s + "2", [X(a, 3.5), 11.3, -2], [3.5, 1.3, n], along(("#4a34b4", "#4a34b4", "#8c6cf4", "#ffc814", "#fff04c", "#ffffd0"), seed=9 + i, glow=1.0))
        K.box("wing" + s + "2", [X(25.5, 3), 11.3, -5], [3, 1.3, 5], lit("#fff04c"))
    K.bone("tail", "body", [0, 10, 7])
    K.box("tail", [-3, 9, 6], [6, 1.5, 8], fur(B_BODY, 12))
    for sg in (1, -1):
        K.box("tail", [0.5 if sg > 0 else -3.5, 9, 13], [3, 1.5, 9], along(B_GOLD, seed=14), r=[0, 22.5 * sg, 0], p=[1.5 * sg, 10, 13])
    K.bone("legs", "body", [0, 7, 2])
    for sg in (1, -1):
        K.box("legs", [1 if sg > 0 else -3, 2, 1], [2, 5, 2], lit("#e08c00"))
        K.box("legs", [0.5 if sg > 0 else -3.5, 0.5, -1.5], [3, 2, 5], glowing(B_GOLD[:3], seed=16))
    return K


def bird_anims(K):
    K.expr("idle", {"body": {"r": [-4, 0, 0]}, "head": {"r": [lt(140, 3), lt(80, 7), 0]}, "tail": {"r": [lt(280, 5, 60), 0, 0]}, "legs": {"r": [lt(140, 4, 0, 20), 0, 0]}})

    def wings(a, b, sweep=0):
        return {"wingR": {"r": [(t, [0, -s, v], *e) for t, v, s, *e in a]}, "wingL": {"r": [(t, [0, s, -v], *e) for t, v, s, *e in a]},
                "wingR2": {"r": [(t, [0, -s, v], *e) for t, v, s, *e in b]}, "wingL2": {"r": [(t, [0, s, -v], *e) for t, v, s, *e in b]}}
    # 날갯짓 (되풀이 0.5초 — 내려칠 때 몸이 솟음)
    T = [i * 0.05 for i in range(11)]
    w1 = [(t, 12 + 34 * math.cos(4 * math.pi * t), 0, "lin") for t in T]
    w2 = [(t, 4 + 30 * math.cos(4 * math.pi * t - 1.1), 0, "lin") for t in T]
    K.anim("fly", 0.5, {**wings(w1, w2), "body": {"p": [(t, [0, -1.6 * math.cos(4 * math.pi * t - 0.5), 0], "lin") for t in T]}}, loop=True)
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
    K.anim("summon", 0.35, {"root": popin(0.35, -6)})
    K.anim("vanish", 0.4, {"root": popout(0.4, 16)})
    return K


# ------------------------------------------------------------------ 얼음사슴

S_COAT = ("#eefaff", "#b4dcf4", "#6c9ccc")
S_FROST = ("#ffffff", "#e6f8ff", "#a8d4f0")
S_ICE = ("#1c7cc4", "#3cb0ec", "#74dcff", "#b8f6ff", "#ffffff")


def stag(key="spirit_stag"):
    K = Boss(key, 1.0)
    ice = crystal(S_ICE, 1)
    K.bone("root", None, [0, 0, 0])
    K.bone("body", "root", [0, 14, 4])
    K.box("body", [-4.5, 11, -9], [9, 9, 19], fur(S_COAT, 1, low="#ffffff", rows=2))
    K.box("body", [-5, 10.5, -11], [10, 10, 7], fur(S_FROST, 2))  # 목덜미 갈기
    for i, (x, z, h) in enumerate(((-1.5, -7, 4), (-1, -2, 3), (-1.5, 4, 3))):
        K.box("body", [x, 19.5, z], [3 if i != 1 else 2, h, 3], ice, r=[22.5, 0, 0], p=[0, 20, z + 1])
    K.bone("neck", "body", [0, 18, -8], [-28, 0, 0])
    K.box("neck", [-3.5, 15, -13], [7, 13, 7], fur(S_FROST, 3))
    K.bone("head", "neck", [0, 26, -10], [28, 0, 0])
    K.box("head", [-3.5, 24, -17], [7, 7, 8], stamp(fur(S_COAT, 4), ["i.....i", "ii...ii"], {"i": ("#5cf0ff", True)}, dy=0))
    K.box("head", [-2, 24, -22], [4, 4, 5], stamp(fur(S_FROST, 5), ["kk"], {"k": ("#3c5c8c", False)}, dy=-1))
    for sg in (1, -1):
        X = lambda a, w: a if sg > 0 else -a - w  # noqa: E731,B023
        K.box("head", [X(3.5, 4), 28, -12], [4, 2, 2], fur(S_COAT, 6))  # 귀
        # 뿔 (얼음 결정): 옆으로 벌어져 위로 꺾임 · 가지 셋
        hi = ("#58c8f4", "#84e0ff", "#aef2ff", "#dcfcff", "#ffffff")
        K.box("head", [X(1.5, 2.4), 30, -12], [2.4, 6, 2.4], crystal(hi, 1), r=[0, 0, -22.5 * sg], p=[2.5 * sg, 30, -11])
        K.box("head", [X(4, 2.4), 35, -12], [2.4, 9, 2.4], crystal(hi, 2), r=[0, 0, -45 * sg], p=[5 * sg, 35.5, -11])
        K.box("head", [X(10.2, 2), 40.5, -12], [2, 7, 2], crystal(hi, 3))
        K.box("head", [X(10.6, 1.2), 47.5, -11.6], [1.2, 2.5, 1.2], lit("#ffffff"))
        K.box("head", [X(6.6, 1.8), 39, -12], [1.8, 7, 1.8], crystal(hi, 4))
        K.box("head", [X(6.9, 1.2), 46, -11.7], [1.2, 2, 1.2], lit("#ffffff"))
        K.box("head", [X(3.0, 1.8), 33, -17], [1.8, 1.8, 6], crystal(hi, 5), r=[-22.5, 0, 0], p=[4 * sg, 34, -12])
    for n, x, z in (("legFR", 2.6, -6.5), ("legFL", -2.6, -6.5), ("legBR", 2.6, 7), ("legBL", -2.6, 7)):
        K.bone(n, "body", [x, 12, z])
        K.box(n, [x - 1.6, 3, z - 1.8], [3.2, 9.5, 3.6], fur(S_COAT, 7))
        K.box(n, [x - 1.9, 0, z - 2.1], [3.8, 3.5, 4.2], ice)
    K.bone("tail", "body", [0, 18, 10])
    K.box("tail", [-1.5, 15, 9.5], [3, 5, 3], fur(S_FROST, 8))
    return K


def stag_anims(K):
    K.expr("idle", {"body": {"p": [0, lt(150, 0.4), 0]}, "neck": {"r": [lt(150, 2), lt(60, 5), 0]}, "head": {"r": [lt(150, 2, 60), 0, 0]}, "tail": {"r": [lt(260, 10), 0, 0]}})
    g = lambda a, b, ph=0: [(0, [a, 0, 0]), (0.15, [b, 0, 0], "io"), (0.3, [a, 0, 0], "io")]  # noqa: E731
    K.anim("gallop", 0.3, {"body": {"r": [(0, [9, 0, 0]), (0.15, [-9, 0, 0], "io"), (0.3, [9, 0, 0], "io")], "p": [(0, [0, 0, 0]), (0.07, [0, 3.5, 0], "out"), (0.15, [0, 1, 0]), (0.22, [0, 3, 0]), (0.3, NIL)]},
                           "neck": {"r": [(0, [26, 0, 0]), (0.15, [34, 0, 0], "io"), (0.3, [26, 0, 0], "io")]}, "head": {"r": [(0, [16, 0, 0]), (0.3, [16, 0, 0])]},
                           "legFR": {"r": g(-56, 44)}, "legFL": {"r": g(-44, 54)}, "legBR": {"r": g(50, -44)}, "legBL": {"r": g(40, -54)}}, loop=True)
    # 들이받음 (0.5초 — 0.2 에 닿음): 고개를 낮춰 뿔로 받아 올림
    K.anim("gore", 0.55, {"neck": {"r": [(0, [20, 0, 0]), (0.12, [64, 0, 0], "out"), (0.2, [70, 0, 0]), (0.3, [-22, 0, 0], "snap"), (0.55, NIL)]},
                          "head": {"r": [(0, NIL), (0.12, [30, 0, 0], "out"), (0.2, [34, 0, 0]), (0.3, [-14, 0, 0], "snap"), (0.55, NIL)]},
                          "body": {"r": [(0, NIL), (0.12, [10, 0, 0], "out"), (0.3, [-22, 0, 0], "snap"), (0.55, NIL)], "p": [(0, NIL), (0.2, [0, -1, -6], "in"), (0.3, [0, 3, -4], "out"), (0.55, NIL)]},
                          "legFR": {"r": [(0, NIL), (0.3, [-40, 0, 0], "snap"), (0.55, NIL)]}, "legFL": {"r": [(0, NIL), (0.3, [-30, 0, 0], "snap"), (0.55, NIL)]}})
    K.anim("summon", 0.35, {"root": popin(0.35, 6)})
    K.anim("vanish", 0.4, {"root": popout(0.4, 10)})
    return K


# ------------------------------------------------------------------ 바위곰

G_ROCK = ("#b49a7c", "#84694e", "#3c2a1e", "#54402e")
G_DARK = ("#7a624c", "#58422f", "#281a10", "#38281a")
G_AMBER = ("#c85a04", "#ff9414", "#ffc83c", "#fff2a4")


def bear(key="spirit_bear"):
    K = Boss(key, 1.0)
    st, dk = rock(G_ROCK, 1), rock(G_DARK, 2)
    amber = rock(G_ROCK, 3, seam="#ffb428")
    K.bone("root", None, [0, 0, 0])
    K.bone("body", "root", [0, 12, 8])
    K.box("body", [-9, 9, -6], [18, 14, 17], amber)
    K.box("body", [-10, 8, -14], [20, 18, 11], rock(G_ROCK, 4, seam="#ffb428"))  # 어깨
    K.box("body", [-7, 7, -5], [14, 3, 14], dk)
    for i, (x, y, z, w, h, d, a) in enumerate(((2, 24, -13, 7, 6, 6, 22.5), (-9, 24, -12, 7, 5, 6, -22.5), (-3, 25, -7, 6, 6, 6, 0), (-6, 22, 2, 5, 4, 6, 0), (2, 22, 4, 5, 3, 5, 0))):  # 등의 바위
        K.box("body", [x, y, z], [w, h, d], rock(G_DARK if i % 2 else G_ROCK, 10 + i), r=[0, 0, a] if a else None)
    K.box("body", [-2, 25.5, -13.5], [4, 7, 4], crystal(G_AMBER, 2), r=[22.5, 0, 0], p=[0, 26, -12])  # 호박 결정
    K.bone("head", "body", [0, 19, -13])
    K.box("head", [-6, 12, -24], [12, 11, 11], stamp(st, ["aa....aa", "aa....aa"], {"a": ("#ffd85c", True)}, dy=0))
    K.box("head", [-3.5, 12, -29], [7, 6, 5], stamp(dk, [".kkk.", "..k.."], {"k": ("#140c06", False)}, dy=-1))
    for sg in (1, -1):
        K.box("head", [3 if sg > 0 else -7, 22, -18], [4, 4, 3], dk)
    K.bone("jaw", "head", [0, 12.5, -16])
    K.box("jaw", [-3.5, 9.5, -28], [7, 3, 11], stamp(dk, ["aaaaa"] * 6, {"a": ("#ff9414", True)}, face="top"))
    for x in (-3, 2):
        K.box("jaw", [x, 12, -28], [1, 2, 1], lit("#fff2e0"))
    for n, x, z, w, h in (("armR", 6.5, -9, 8, 15), ("armL", -6.5, -9, 8, 15), ("legR", 5, 8, 7, 11), ("legL", -5, 8, 7, 11)):
        K.bone(n, "body", [x, h, z])
        K.box(n, [x - w / 2, 0, z - w / 2], [w, h, w], rock(G_ROCK, 20 + int(x), seam="#ffb428" if n[0] == "a" else None))
        K.box(n, [x - w / 2 - 0.5, 0, z - w / 2 - 2], [w + 1, 4, w + 1], dk)
        for j in range(3):
            K.box(n, [x - w / 2 + 0.5 + j * (w - 2) / 2.0, 0, z - w / 2 - 4], [1.5, 2.5, 2], lit("#ffc83c"))
    return K


def bear_anims(K):
    K.expr("idle", {"body": {"p": [0, lt(110, 0.4), 0]}, "head": {"r": [lt(110, 3), lt(50, 6), 0]}, "jaw": {"r": [lt(110, 3, 0, 4), 0, 0]}})
    # 일어섬 (0.6초 — 끝 자세를 지킴): 뒷발로 서서 두 앞발을 치켜듦 · 포효
    stand = {"body": [-66, 0, 0], "head": [44, 0, 0], "armR": [-64, 0, -26], "armL": [-64, 0, 26], "legR": [66, 0, 0], "legL": [66, 0, 0], "jaw": [34, 0, 0]}
    K.anim("rear", 0.6, {**{b: {"r": [(0, NIL), (0.15, [v[0] * -0.06, 0, 0], "out"), (0.6, v, "back")]} for b, v in stand.items()},
                         "root": {"p": [(0, NIL), (0.6, [0, 4, 4])]}}, loop="hold")
    # 내리찍음 (0.45초 — 0.25 에 땅을 침): 일어선 자세에서 두 앞발을 앞 땅에
    K.anim("slam", 0.5, {**{b: {"r": [(0, v), (0.1, [v[0] * 1.12, v[1], v[2]], "out"), (0.25, e, "in"), (0.5, e)]} for (b, v), e in zip(stand.items(), (
        [12, 0, 0], [-16, 0, 0], [-16, 0, -4], [-16, 0, 4], [-12, 0, 0], [-12, 0, 0], [20, 0, 0]))}, "root": {"p": [(0, [0, 4, 4]), (0.1, [0, 7, 3], "out"), (0.25, [0, -2, -6], "in"), (0.5, [0, -1, -6])]}}, loop="hold")
    K.anim("roar", 0.8, {"body": {"r": [(0, NIL), (0.2, [-10, 0, 0], "out"), (0.7, [-8, 0, 0]), (0.8, NIL)]}, "head": {"r": [(0, NIL), (0.2, [-30, 0, 0], "out"), (0.45, [-26, 10, 0]), (0.7, [-26, -10, 0]), (0.8, NIL)]},
                         "jaw": {"r": [(0, NIL), (0.2, [38, 0, 0], "out"), (0.7, [34, 0, 0]), (0.8, NIL)]}})
    # 앞발로 휘갈김 (0.4초 — 0.18 에 닿음)
    K.anim("swipe", 0.45, {"armR": {"r": [(0, NIL), (0.1, [-50, 0, -60], "out"), (0.18, [-70, 0, 40], "snap"), (0.45, NIL)]}, "body": {"r": [(0, NIL), (0.1, [-14, 0, 0], "out"), (0.18, [6, 0, 0], "snap"), (0.45, NIL)]},
                           "jaw": {"r": [(0, NIL), (0.1, [26, 0, 0]), (0.45, NIL)]}})
    # 걸음 (되풀이 0.6초 — 곁에서 따라올 때): 어슬렁어슬렁
    wk = lambda a, b: [(0, [a, 0, 0]), (0.3, [b, 0, 0], "io"), (0.6, [a, 0, 0], "io")]  # noqa: E731
    K.anim("walk", 0.6, {"armR": {"r": wk(-26, 24)}, "armL": {"r": wk(24, -26)}, "legR": {"r": wk(24, -24)}, "legL": {"r": wk(-24, 24)},
                         "body": {"r": [(0, [0, 0, 3]), (0.3, [0, 0, -3], "io"), (0.6, [0, 0, 3], "io")], "p": [(0, NIL), (0.15, [0, 1.2, 0]), (0.3, NIL), (0.45, [0, 1.2, 0]), (0.6, NIL)]},
                         "head": {"r": [(0, [4, 3, 0]), (0.3, [4, -3, 0], "io"), (0.6, [4, 3, 0], "io")]}}, loop=True)
    K.anim("summon", 0.45, {"root": {"s": [(0, [1.1, 0.05, 1.1]), (0.3, [0.96, 1.12, 0.96], "out"), (0.45, ONE, "io")], "p": [(0, [0, -6, 0]), (0.3, NIL, "out"), (0.45, NIL)]}})
    K.anim("vanish", 0.5, {"root": {"s": [(0, ONE), (0.15, [1.06, 0.94, 1.06]), (0.5, [1.0, 0.03, 1.0], "in")]}})
    return K


# ------------------------------------------------------------------ 구미호 (각성)


def ninetail():
    """불여우 + 아홉 꼬리 (뼈 셋에 세 가닥씩 부채로) · 금빛 이마 문장 · 목의 불구슬"""
    K = fox("spirit_ninetail", tails=0)
    red = fur(F_FUR, 1)
    K.box("head", [-1.5, 19.4, -16.5], [3, 2, 1.5], lit("#fff6a8"))
    K.box("body", [-1.5, 4, -11.5], [3, 3, 3], glowing(F_FIRE[2:], seed=31))
    for n, z in (("tailR", -52), ("tailC", 0), ("tailL", 52)):
        K.bone(n, "body", [0, 12, 7], [-34, 0, z])
        for i, a in enumerate((-22.5, 0, 22.5)):
            k = 0.0 if i != 1 else 3.0
            p = [0, 12, 7]
            K.box(n, [-1.4, 13, 6 + 0.1 * i], [2.8, 11, 3], red, r=[0, 0, a] if a else None, p=p)
            K.box(n, [-2.4, 23, 5.4 + 0.1 * i], [4.8, 10 + k, 4.4], fur(F_FUR, 33 + i), r=[0, 0, a] if a else None, p=p)
            K.box(n, [-2, 33 + k, 5.8 + 0.1 * i], [4, 6, 3.6], glowing(F_FIRE, seed=36 + i), r=[0, 0, a] if a else None, p=p)
            K.box(n, [-1, 39 + k, 6.6 + 0.1 * i], [2, 3.5, 2], lit("#fff6a8"), r=[0, 0, a] if a else None, p=p)
    return K


def ninetail_anims(K):
    fox_anims(K, ("tailC", "tailR"))
    K.anims["idle"]["bones"].update({n: {"rotation": [lt(120, 5, ph), lt(80, 4, ph), lt(100, 5, ph)]} for n, ph in (("tailR", 0), ("tailC", 70), ("tailL", 140))})
    # 아홉 꼬리를 활짝 폈다 앞으로 내리침 (0.6초 — 0.3 에 여우불이 나감)
    fan = lambda s: [(0, NIL), (0.18, [-24, 0, 16 * s], "out"), (0.3, [54, 0, 4 * s], "hit"), (0.6, NIL)]  # noqa: E731
    K.anim("whip", 0.65, {"body": {"r": [(0, NIL), (0.18, [14, 0, 0], "out"), (0.3, [-8, 0, 0], "hit"), (0.65, NIL)], "p": [(0, NIL), (0.18, [0, -2.5, 0], "out"), (0.65, NIL)]},
                          "head": {"r": [(0, NIL), (0.18, [-30, 0, 0], "out"), (0.3, [12, 0, 0], "hit"), (0.65, NIL)]}, "tailR": {"r": fan(-1)}, "tailC": {"r": fan(0)}, "tailL": {"r": fan(1)}})
    return K


# ------------------------------------------------------------------ 프라이멀 키메라 (각성 — 다섯 정령이 합쳐진 짐승)


def chimera():
    """바위곰의 몸 · 불여우의 얼굴과 불갈기 · 얼음사슴의 뿔 · 번개새의 날개 · 물뱀 꼬리"""
    K = Boss("spirit_chimera", 1.0)
    K.bone("root", None, [0, 0, 0])
    K.bone("body", "root", [0, 14, 10])
    K.box("body", [-8, 11, -6], [16, 13, 19], rock(G_ROCK, 3, seam="#ffb428"))
    K.box("body", [-9.5, 10, -15], [19, 17, 11], rock(G_ROCK, 4, seam="#ffb428"))
    K.box("body", [-6, 9, -5], [12, 3, 15], rock(G_DARK, 2))
    for i, (x, z, a) in enumerate(((4, -12, 22.5), (-9, -12, -22.5), (-3, 4, 0))):
        K.box("body", [x, 24, z], [5.5, 5, 6], rock(G_DARK, 12 + i), r=[0, 0, a] if a else None)
    # 불갈기 (목 둘레)
    K.bone("mane", "body", [0, 20, -15])
    for i, (x, y, w, h) in enumerate(((-9, 24, 6, 7), (-3, 27, 6, 8), (3, 24, 6, 7), (-12, 16, 5, 8), (7, 16, 5, 8), (-9, 9, 5, 7), (4, 9, 5, 7))):
        K.box("mane", [x, y, -18 + 0.2 * i], [w, h, 5], glowing(F_FIRE, seed=40 + i, up=y > 12))
    K.bone("head", "body", [0, 20, -17])
    red, cream = fur(F_FUR, 1), fur(F_CREAM, 2)
    K.box("head", [-6, 14, -28], [12, 12, 11], stamp(stamp(red, ["ww.......ww", "wwk.....kww", "www.....www"], {"w": ("#ffdca6", False), "k": ("#300a0a", False)}, dy=3),
                                                      ["y.........y", "yyy.....yyy", ".yy.....yy."], {"y": ("#fff6a8", True)}, dy=0))
    K.box("head", [-3, 14, -34], [6, 6, 6], stamp(cream, ["kkk"], {"k": ("#300a0a", False)}, dy=-2))
    hi = ("#58c8f4", "#84e0ff", "#aef2ff", "#dcfcff", "#ffffff")
    for sg in (1, -1):
        X = lambda a, w: a if sg > 0 else -a - w  # noqa: E731,B023
        K.box("head", [X(2, 4), 26, -24], [4, 5, 3], red)
        K.box("head", [X(4, 3), 26, -20], [3, 9, 3], crystal(hi, 1), r=[0, 0, -22.5 * sg], p=[5.5 * sg, 26, -18])
        K.box("head", [X(7.4, 3), 34, -20], [3, 12, 3], crystal(hi, 2), r=[0, 0, -45 * sg], p=[9 * sg, 34.5, -18])
        K.box("head", [X(16, 2.4), 41, -19.7], [2.4, 9, 2.4], crystal(hi, 3))
        K.box("head", [X(10.6, 2.4), 39, -19.7], [2.4, 10, 2.4], crystal(hi, 4))
        K.box("head", [X(7, 2.2), 31, -27], [2.2, 2.2, 8], crystal(hi, 5), r=[-22.5, 0, 0], p=[8 * sg, 32, -20])
    K.bone("jaw", "head", [0, 15, -21])
    K.box("jaw", [-3, 11, -33], [6, 3, 12], stamp(cream, ["aaaa"] * 7, {"a": ("#ff7a14", True)}, face="top"))
    for x in (-2.5, 1.5):
        K.box("jaw", [x, 14, -33], [1, 2, 1], lit("#ffffff"))
    for n, x, z, w, h in (("armR", 6.5, -11, 7.5, 16), ("armL", -6.5, -11, 7.5, 16), ("legR", 5, 9, 6.5, 13), ("legL", -5, 9, 6.5, 13)):
        K.bone(n, "body", [x, h, z])
        K.box(n, [x - w / 2, 0, z - w / 2], [w, h, w], rock(G_ROCK, 20 + int(x), seam="#ffb428" if n[0] == "a" else None))
        K.box(n, [x - w / 2 - 0.5, 0, z - w / 2 - 2], [w + 1, 4, w + 1], rock(G_DARK, 2))
        for j in range(3):
            K.box(n, [x - w / 2 + 0.5 + j * (w - 2) / 2.0, 0, z - w / 2 - 4], [1.5, 2.5, 2], lit("#c8fcff" if n[0] == "a" else "#ffc83c"))
    for sg, s in ((1, "R"), (-1, "L")):  # 번개 날개
        X = lambda a, w: a if sg > 0 else -a - w  # noqa: E731,B023
        K.bone("wing" + s, "body", [7 * sg, 25, -6], [0, -14 * sg, 22 * sg])
        K.box("wing" + s, [X(7, 16), 23.5, -11], [16, 3, 6], fur(B_DARK, 5))
        K.box("wing" + s, [X(7, 16), 24, -5], [16, 2, 15], C.edge(fur(B_BODY, 6), "#fff04c", {"top": "t", "bottom": "b", "back": "a"}))
        K.bone("wing" + s + "2", "wing" + s, [23 * sg, 25, -6], [0, -10 * sg, 10 * sg])
        K.box("wing" + s + "2", [X(23, 20), 23.8, -10.5], [20, 2.6, 5.5], fur(B_DARK, 7))
        for i, (a, n) in enumerate(((23, 15), (29, 13), (35, 10.5))):
            K.box("wing" + s + "2", [X(a, 6), 24.2, -5], [6, 1.6, n], along(("#4a34b4", "#4a34b4", "#8c6cf4", "#ffc814", "#fff04c", "#ffffd0"), seed=9 + i, glow=1.0))
        K.box("wing" + s + "2", [X(42, 5), 24.2, -9.5], [5, 1.6, 9], lit("#fff04c"))
    prev, z = "body", 13.0  # 물뱀 꼬리 (끝이 뱀 머리)
    for i, w in enumerate((8, 7.5, 7, 6.5, 6)):
        n = "tail%d" % (i + 1)
        K.bone(n, prev, [0, 18, z], [46 if i == 0 else -6 if i < 3 else -40, 0, 0])
        K.box(n, [-w / 2, 18 - w / 2, z - 0.5], [w, w, 9], C.split(fur(W_BODY, 50 + i), fur(W_BELLY, 55 + i), 2))
        K.box(n, [-0.5, 18 + w / 2, z + 1], [1, 3, 6], glowing(W_FIN, seed=i))
        prev, z = n, z + 8
    K.box(prev, [-4, 13.5, z], [8, 8, 8], C.split(fur(W_BODY, 60), fur(W_BELLY, 61), 2))
    K.box(prev, [-3, 15, z + 8], [6, 4, 5], fur(W_BODY, 62))
    for sg in (1, -1):
        K.box(prev, [3 if sg > 0 else -4.5, 19, z + 5], [1.5, 1.5, 2], lit("#fffbd0"))
        K.box(prev, [4 if sg > 0 else -5, 13, z + 1], [1, 9, 6], glowing(W_FIN, seed=70))
    return K


def chimera_anims(K):
    T = {"tail%d" % (i + 1): {"r": [lt(100, 5, 50 * i), lt(70, 8, 50 * i), 0]} for i in range(5)}
    K.expr("idle", {"body": {"p": [0, lt(110, 0.5), 0]}, "head": {"r": [lt(110, 3), lt(50, 5), 0]}, "mane": {"s": [lt(400, 0.05, 0, 1), lt(520, 0.07, 0, 1.02), 1]},
                    "wingR": {"r": [0, 0, lt(140, 8)]}, "wingL": {"r": [0, 0, lt(140, -8)]}, "wingR2": {"r": [0, 0, lt(140, 8, -50)]}, "wingL2": {"r": [0, 0, lt(140, -8, -50)]}, **T})
    W = lambda ks, k=1.0: {"wingR": {"r": [(t, [0, 0, v], *e) for t, v, *e in ks]}, "wingL": {"r": [(t, [0, 0, -v], *e) for t, v, *e in ks]},  # noqa: E731
                           "wingR2": {"r": [(t, [0, 0, v * k], *e) for t, v, *e in ks]}, "wingL2": {"r": [(t, [0, 0, -v * k], *e) for t, v, *e in ks]}}
    # 부르짖음 (0.9초): 날개를 활짝 펴며 고개를 젖힘
    K.anim("roar", 0.9, {"body": {"r": [(0, NIL), (0.25, [-16, 0, 0], "out"), (0.75, [-13, 0, 0]), (0.9, NIL)]}, "head": {"r": [(0, NIL), (0.25, [-26, 0, 0], "out"), (0.5, [-22, 10, 0]), (0.75, [-22, -10, 0]), (0.9, NIL)]},
                         "jaw": {"r": [(0, NIL), (0.25, [36, 0, 0], "out"), (0.75, [32, 0, 0]), (0.9, NIL)]}, "armR": {"r": [(0, NIL), (0.25, [10, 0, 0]), (0.9, NIL)]}, "armL": {"r": [(0, NIL), (0.25, [10, 0, 0]), (0.9, NIL)]},
                         **W([(0, 0), (0.25, 34, "out"), (0.75, 28), (0.9, 0)])})
    # 숨결 (1.2초 — 0.3 부터 뿜음)
    K.anim("breath", 1.3, {"head": {"r": [(0, NIL), (0.25, [-24, 0, 0], "out"), (0.35, [12, 0, 0], "hit"), (1.1, [10, 0, 0]), (1.3, NIL)]}, "jaw": {"r": [(0, NIL), (0.25, [10, 0, 0]), (0.35, [40, 0, 0], "hit"), (1.1, [38, 0, 0]), (1.3, NIL)]},
                           "body": {"r": [(0, NIL), (0.25, [-8, 0, 0], "out"), (0.35, [6, 0, 0], "hit"), (1.1, [5, 0, 0]), (1.3, NIL)]}, **W([(0, 0), (0.25, 20, "out"), (1.1, 12), (1.3, 0)])})
    # 뛰어올라 짓밟음 (1.0초 — 0.75 에 땅): 날개를 치며 솟았다 두 앞발로
    K.anim("stomp", 1.1, {"body": {"r": [(0, NIL), (0.2, [12, 0, 0], "out"), (0.5, [-46, 0, 0], "out"), (0.64, [-50, 0, 0]), (0.75, [16, 0, 0], "in"), (1.1, NIL)], "p": [(0, NIL), (0.2, [0, -4, 0], "out"), (0.5, [0, 26, -4], "out"), (0.64, [0, 28, -6]), (0.75, [0, -3, -10], "in"), (1.1, NIL)]},
                          "armR": {"r": [(0, NIL), (0.5, [-50, 0, -14], "out"), (0.64, [-58, 0, -14]), (0.75, [-14, 0, 0], "in"), (1.1, NIL)]}, "armL": {"r": [(0, NIL), (0.5, [-50, 0, 14], "out"), (0.64, [-58, 0, 14]), (0.75, [-14, 0, 0], "in"), (1.1, NIL)]},
                          "legR": {"r": [(0, NIL), (0.5, [40, 0, 0], "out"), (0.75, [-10, 0, 0], "in"), (1.1, NIL)]}, "legL": {"r": [(0, NIL), (0.5, [40, 0, 0], "out"), (0.75, [-10, 0, 0], "in"), (1.1, NIL)]},
                          "jaw": {"r": [(0, NIL), (0.5, [34, 0, 0]), (0.75, [20, 0, 0]), (1.1, NIL)]}, **W([(0, 0), (0.2, 40, "out"), (0.4, -36, "hit"), (0.64, 30), (0.75, -20, "hit"), (1.1, 0)])})
    K.anim("summon", 0.6, {"root": popin(0.6, 10, 180)})
    K.anim("vanish", 0.6, {"root": popout(0.6, 20)})
    return K


# ------------------------------------------------------------------ 정령의 몸 (반전 — 속성마다 한 벌)

E_PAL = {  # 살 (밝은 · 보통 · 어두운) · 갑 (짙은 덩어리) · 빛 (어두움 → 밝음) · 눈
    "fire": (("#ff8a3c", "#dc4410", "#8c1c08"), ("#5c1a10", "#3a100c", "#200806"), F_FIRE, "#fff6a8"),
    "bolt": (("#8c70f4", "#5038c0", "#241470"), ("#2c1c80", "#1c1058", "#100a34"), B_GOLD, "#ffffd0"),
    "rock": (("#b89c7c", "#8a6c50", "#4c3626"), ("#64503c", "#46362a", "#281c14"), G_AMBER, "#fff2a4"),
    "ice": (("#f4fcff", "#b4e0f8", "#6ca4d4"), ("#3c70b0", "#28508c", "#183460"), ("#3cb0ec", "#74dcff", "#b8f6ff", "#ffffff"), "#ffffff"),
    "water": (("#70d8ff", "#2090e8", "#1050a8"), ("#1858a8", "#103c80", "#08245c"), ("#18b8e8", "#5ceaff", "#c8fcff", "#ffffff"), "#ffffff"),
}


def brawler(elem):
    skin, plate, light, eye = E_PAL[elem]
    K = Boss("brawler_" + elem, 1.0)
    st = elem == "rock"
    S = rock((skin[0], skin[1], light[1], skin[2]), 1, seam=light[1]) if st else fur(skin, 1)
    P = rock((plate[0], plate[1], plate[2], plate[2]), 2) if st else fur(plate, 2)
    G = crystal(light, 1) if elem == "ice" else glowing(light, seed=3)
    K.bone("root", None, [0, 0, 0])
    K.bone("hips", "root", [0, 15, 0])
    K.box("hips", [-4.5, 12, -3.5], [9, 5, 7], P)
    K.box("hips", [-3, 8, -4.2], [6, 7, 1.5], G)  # 앞 띠
    K.bone("body", "hips", [0, 17, 0])
    K.box("body", [-5, 16.5, -3.5], [10, 5, 7], S)
    K.box("body", [-8, 21, -5], [16, 11, 10], stamp(S, ["g...........g", "gg.........gg", ".gg..ggg..gg.", "..ggggggggg..", "....ggggg....", ".....ggg.....", "......g......"], {"g": (light[-2], True)}, dy=1))
    K.bone("head", "body", [0, 31, -1])
    K.box("head", [-4.5, 30, -6.5], [9, 8, 9], stamp(P, ["e.....e", "ee...ee"], {"e": (eye, True)}, dy=1))
    # 머리 장식: 속성마다
    if elem == "fire":
        for i, (x, y, z, w, h, d, a) in enumerate(((-3.5, 37, -4, 7, 5, 5, 0), (-2.5, 40, -2, 5, 6, 5, -22.5), (-1.5, 36, 1, 3, 7, 4, -22.5), (-6, 36, -3, 3, 5, 4, 0), (3, 36, -3, 3, 5, 4, 0))):
            K.box("head", [x, y, z], [w, h, d], glowing(F_FIRE, seed=10 + i), r=[a, 0, 0] if a else None)
    elif elem == "bolt":
        for i, (y, z, h) in enumerate(((37, -6, 6), (37, -3, 9), (36, 0, 8))):
            K.box("head", [-1.5, y, z], [3, h, 3], glowing(B_GOLD, seed=10 + i), r=[-22.5, 0, 0], p=[0, y, z + 1.5])
        for sg in (1, -1):
            K.box("head", [4 if sg > 0 else -6, 34, -4], [2, 8, 3], glowing(B_GOLD, seed=14), r=[0, 0, -22.5 * sg], p=[5 * sg, 34, -3])
    elif elem == "rock":
        K.box("head", [-5.5, 36, -7], [11, 4, 6], rock((skin[0], skin[1], skin[2], skin[2]), 5))
        for sg in (1, -1):
            K.box("head", [3.5 if sg > 0 else -7, 37.5, -5], [3.5, 5, 4], rock((plate[0], plate[1], plate[2], plate[2]), 6), r=[0, 0, -22.5 * sg])
    elif elem == "ice":
        for sg in (1, -1):
            K.box("head", [3 if sg > 0 else -5.5, 36, -4], [2.5, 8, 2.5], crystal(light, 2), r=[0, 0, -22.5 * sg], p=[4 * sg, 36, -3])
            K.box("head", [6.5 if sg > 0 else -8.5, 42, -4], [2, 6, 2], crystal(light, 3))
        K.box("head", [-1.5, 37, -5], [3, 7, 3], crystal(light, 4))
    else:
        K.box("head", [-0.5, 36, -6], [1, 8, 9], glowing(light, seed=10))
        for sg in (1, -1):
            K.box("head", [4.5 if sg > 0 else -5.5, 31, -4], [1, 8, 7], glowing(light, seed=11), r=[0, 22.5 * sg, 0], p=[5 * sg, 34, -4])
    for sg, s in ((1, "R"), (-1, "L")):
        X = lambda a, w: a if sg > 0 else -a - w  # noqa: E731,B023
        K.bone("arm" + s, "body", [10 * sg, 29, 0])
        K.box("arm" + s, [X(7.5, 6), 20, -3], [6, 9, 6], S)
        K.box("arm" + s, [X(7, 8), 26.5, -4.5], [8, 6.5, 9], P)  # 어깨 덩이
        K.box("arm" + s, [X(9, 4), 33, -2], [4, 3, 4], G)
        K.bone("fore" + s, "arm" + s, [10.5 * sg, 20.5, 0])
        K.box("fore" + s, [X(7, 7), 13, -3.5], [7, 8, 7], S)
        K.box("fore" + s, [X(6, 9), 6, -5], [9, 8.5, 10], P)  # 큰 주먹
        K.box("fore" + s, [X(6.5, 8), 4.5, -4.5], [8, 2, 9], glowing(light, up=False, seed=5))  # 빛나는 손가락 마디 (내지르면 앞을 봄)
        K.box("fore" + s, [X(14.5, 1.5), 9, -3.5], [1.5, 9, 7], G)  # 팔뚝의 깃
        K.box("fore" + s, [X(8, 5), 7.5, -5.8], [5, 5, 1.2], G)  # 손등의 빛 (주먹을 뻗으면 위 — 1인칭에서 보임)
        K.bone("leg" + s, "hips", [3.5 * sg, 14, 0])
        K.box("leg" + s, [X(0.7, 6), 6.5, -3.2], [6, 8, 6.4], S)
        K.bone("shin" + s, "leg" + s, [3.7 * sg, 7, 0])
        K.box("shin" + s, [X(0.4, 6.6), 0, -3.6], [6.6, 7.5, 7.2], P)
        K.box("shin" + s, [X(0.9, 5.6), 0, -6], [5.6, 3, 2.6], G)
    return K


GUARD = {"hips": [0, 0, 0], "body": [10, 14, 0], "head": [-8, -12, 0], "armR": [-34, 0, 10], "foreR": [-92, 0, 0], "armL": [-58, 0, -6], "foreL": [-78, 0, 0],
         "legR": [18, 0, 6], "shinR": [18, 0, 0], "legL": [-24, 0, -6], "shinL": [20, 0, 0]}


def brawler_anims(K):
    """늘 트는 동작 = 주먹을 든 자세 — 다른 동작은 그 자세에서의 차이로 적음 (동작은 더해지므로)"""
    def body(ks):
        """ks = [(초, {뼈: 회전 (그대로 쓰는 자세)}, 이음, 뿌리 자리 · 회전)] — 적지 않은 뼈는 자세 그대로"""
        out, last = {}, {b: list(v) for b, v in GUARD.items()}
        names = set()
        for k in ks:
            names |= set(k[1])
        rows = {b: [] for b in names if b in GUARD}
        rp, rr = [], []
        for k in ks:
            t, pose = k[0], k[1]
            e = k[2] if len(k) > 2 else "io"
            for b in rows:
                v = pose.get(b, GUARD[b] if pose.get("*") == 0 else last[b])
                last[b] = v
                rows[b].append((t, [v[i] - GUARD[b][i] for i in range(3)], e))
            if "up" in pose or "at" in pose:
                rp.append((t, pose.get("at", [0, pose.get("up", 0), 0]), e))
            if "turn" in pose:
                rr.append((t, pose["turn"], e))
        for b, r in rows.items():
            out[b] = {"r": r}
        if rp or rr:
            out["root"] = {**({"p": rp} if rp else {}), **({"r": rr} if rr else {})}
        return out
    G = GUARD
    K.expr("idle", {**{b: {"r": list(v)} for b, v in G.items()}, "body": {"r": [lt(300, 1.5, 0, 10), 14, 0]}, "foreR": {"r": [lt(300, 3, 0, -92), 0, 0]}, "foreL": {"r": [lt(300, 3, 90, -78), 0, 0]},
                    "hips": {"p": [0, lt(300, 0.5, 0, -1), 0]}})
    back = {b: v for b, v in G.items()}
    # 오른손 곧은 주먹 (0.3초 — 0.1 에 닿음)
    K.anim("jab_r", 0.3, body([(0, back), (0.05, {"body": [6, 40, 0], "armR": [10, 0, 24], "foreR": [-110, 0, 0]}, "out"),
                               (0.1, {"body": [18, -38, 0], "armR": [-92, 0, 4], "foreR": [-4, 0, 0], "armL": [-20, 0, -16], "foreL": [-112, 0, 0], "legR": [34, 0, 4], "legL": [-40, 0, -4], "shinL": [40, 0, 0]}, "snap"),
                               (0.2, {"body": [16, -34, 0], "armR": [-90, 0, 4]}), (0.3, back)]))
    K.anim("jab_l", 0.3, body([(0, back), (0.05, {"body": [8, -26, 0], "armL": [6, 0, -24], "foreL": [-112, 0, 0]}, "out"),
                               (0.1, {"body": [18, 46, 0], "armL": [-92, 0, -4], "foreL": [-4, 0, 0], "armR": [-16, 0, 18], "foreR": [-114, 0, 0], "legL": [-42, 0, -4], "shinL": [42, 0, 0], "legR": [34, 0, 4]}, "snap"),
                               (0.2, {"body": [16, 42, 0], "armL": [-90, 0, -4]}), (0.3, back)]))
    # 어퍼컷 (0.55초 — 0.2 에 닿음): 깊이 낮췄다 오른 주먹을 하늘로
    K.anim("upper", 0.6, body([(0, back), (0.12, {"up": -4, "body": [34, 40, 0], "armR": [20, 0, 20], "foreR": [-60, 0, 0], "legR": [30, 0, 8], "shinR": [60, 0, 0], "legL": [-50, 0, -8], "shinL": [70, 0, 0]}, "out"),
                               (0.2, {"up": 3, "body": [-18, -30, 0], "head": [-34, 0, 0], "armR": [-168, 0, -4], "foreR": [-24, 0, 0], "armL": [10, 0, -20], "foreL": [-70, 0, 0], "legR": [14, 0, 4], "shinR": [6, 0, 0], "legL": [-8, 0, -4], "shinL": [10, 0, 0]}, "snap"),
                               (0.4, {"up": 4, "body": [-20, -26, 0], "armR": [-170, 0, -4]}), (0.6, {**back, "up": 0})]))
    # 어깨로 들이받음 (끝 자세를 지킴)
    dash = {"body": [46, -46, 0], "head": [-34, 36, 0], "armR": [-40, 0, 20], "foreR": [-120, 0, 0], "armL": [40, 0, -30], "foreL": [-30, 0, 0], "legR": [50, 0, 4], "shinR": [30, 0, 0], "legL": [-60, 0, -4], "shinL": [60, 0, 0], "up": -2}
    K.anim("ram", 0.2, body([(0, {**back, "up": 0}), (0.1, dash, "out"), (0.2, dash)]), loop="hold")
    # 돌려차기 (0.45초 — 0.2 에 닿음): 한 바퀴 돌며 오른 다리를 허리 높이로
    K.anim("kick", 0.5, body([(0, {**back, "turn": [0, 0, 0], "up": 0}), (0.08, {"body": [14, -40, 0], "legR": [30, 0, 10], "shinR": [80, 0, 0], "turn": [0, 60, 0], "up": 0}, "in"),
                              (0.2, {"body": [-6, 30, -20], "legR": [-20, 0, 92], "shinR": [4, 0, 0], "legL": [0, 0, -4], "shinL": [14, 0, 0], "armR": [20, 0, 50], "foreR": [-40, 0, 0], "armL": [-70, 0, -40], "foreL": [-70, 0, 0], "turn": [0, 270, 0], "up": 3}, "lin"),
                              (0.32, {"legR": [-10, 0, 80], "turn": [0, 350, 0], "up": 2}, "out"), (0.5, {**back, "turn": [0, 360, 0], "up": 0})]))
    # 뛰어오름 (끝 자세를 지킴): 두 주먹을 깍지 껴 머리 위로
    leap = {"body": [-26, 0, 0], "head": [-10, 0, 0], "armR": [-184, 0, 16], "foreR": [-34, 0, 0], "armL": [-184, 0, -16], "foreL": [-34, 0, 0], "legR": [30, 0, 8], "shinR": [90, 0, 0], "legL": [-20, 0, -8], "shinL": [80, 0, 0]}
    K.anim("leap", 0.3, body([(0, back), (0.1, {"body": [40, 0, 0], "armR": [30, 0, 10], "armL": [30, 0, -10], "foreR": [-20, 0, 0], "foreL": [-20, 0, 0], "legR": [-60, 0, 8], "shinR": [100, 0, 0], "legL": [-60, 0, -8], "shinL": [100, 0, 0]}, "out"),
                              (0.3, leap, "out")]), loop="hold")
    # 두 주먹 내리찍음 (0.5초 — 0.1 에 땅)
    # 몸은 조금만 숙이고 깊이 주저앉아 두 주먹을 멀리 앞 땅에 (거인일 때 머리가 내 1인칭 눈앞으로 내려오지 않게)
    hit = {"body": [32, 0, 0], "head": [-14, 0, 0], "armR": [-80, 0, -14], "foreR": [-6, 0, 0], "armL": [-80, 0, 14], "foreL": [-6, 0, 0], "legR": [-84, 0, 16], "shinR": [112, 0, 0], "legL": [-84, 0, -16], "shinL": [112, 0, 0], "up": -9}
    K.anim("hammer", 0.55, body([(0, {**leap, "up": 0}), (0.1, hit, "in"), (0.32, hit), (0.55, {**back, "up": 0})]))
    # 난타 (되풀이 0.2초): 오른 · 왼
    a = {"body": [20, -34, 0], "armR": [-92, 0, 4], "foreR": [-4, 0, 0], "armL": [14, 0, -20], "foreL": [-116, 0, 0], "legR": [34, 0, 4], "legL": [-40, 0, -4], "shinL": [40, 0, 0]}
    c = {"body": [20, 40, 0], "armL": [-92, 0, -4], "foreL": [-4, 0, 0], "armR": [14, 0, 20], "foreR": [-116, 0, 0], "legR": [34, 0, 4], "legL": [-40, 0, -4], "shinL": [40, 0, 0]}
    K.anim("barrage", 0.2, body([(0, a), (0.1, c, "io"), (0.2, a, "io")]), loop=True)
    # 두 손 장타 (0.6초 — 0.25 에 닿음): 두 손을 허리로 모았다 앞으로
    K.anim("palm", 0.65, body([(0, back), (0.18, {"up": -3, "body": [4, 50, 0], "armR": [30, 0, 16], "foreR": [-96, 0, 0], "armL": [-10, 0, 30], "foreL": [-100, 0, 0], "legR": [26, 0, 10], "shinR": [44, 0, 0], "legL": [-44, 0, -8], "shinL": [56, 0, 0]}, "out"),
                               (0.25, {"up": -2, "body": [22, 0, 0], "armR": [-90, 0, -12], "foreR": [-6, 0, 0], "armL": [-90, 0, 12], "foreL": [-6, 0, 0], "legR": [46, 0, 6], "shinR": [10, 0, 0], "legL": [-54, 0, -6], "shinL": [58, 0, 0]}, "snap"),
                               (0.48, {"up": -2}), (0.65, {**back, "up": 0})]))
    # 힘을 모음 (0.7초 · 끝 자세를 지킴): 웅크렸다 두 팔을 벌려 포효
    K.anim("charge", 0.7, body([(0, {**back, "up": 0}), (0.25, {"up": -5, "body": [44, 0, 0], "head": [16, 0, 0], "armR": [-40, 0, -24], "foreR": [-120, 0, 0], "armL": [-40, 0, 24], "foreL": [-120, 0, 0], "legR": [-50, 0, 14], "shinR": [90, 0, 0], "legL": [-50, 0, -14], "shinL": [90, 0, 0]}, "out"),
                                (0.45, {"up": 1, "body": [-22, 0, 0], "head": [-28, 0, 0], "armR": [-14, 0, 64], "foreR": [-60, 0, 0], "armL": [-14, 0, -64], "foreL": [-60, 0, 0], "legR": [10, 0, 20], "shinR": [10, 0, 0], "legL": [-10, 0, -20], "shinL": [10, 0, 0]}, "snap"), (0.7, {})]), loop="hold")
    # 거대한 한 방 (0.9초 — 0.45 에 닿음): 오른 주먹을 끝까지 뒤로 뺐다 아래 앞으로 내리꽂음
    K.anim("impact", 1.0, body([(0, {**back, "up": 0}), (0.28, {"up": -3, "body": [-14, 64, 0], "head": [0, -50, 0], "armR": [60, 0, 40], "foreR": [-70, 0, 0], "armL": [-96, 0, 10], "foreL": [-10, 0, 0], "legR": [34, 0, 10], "shinR": [40, 0, 0], "legL": [-50, 0, -8], "shinL": [44, 0, 0]}, "out"),
                                (0.38, {"body": [-16, 68, 0]}), (0.45, {"up": -8, "body": [30, -44, 0], "head": [-10, 34, 0], "armR": [-78, 0, 26], "foreR": [-2, 0, 0], "armL": [24, 0, -16], "foreL": [-118, 0, 0], "legR": [56, 0, 6], "shinR": [14, 0, 0], "legL": [-76, 0, -6], "shinL": [90, 0, 0]}, "snap"),
                                (0.78, {"up": -8}), (1.0, {**back, "up": 0})]))
    K.anim("summon", 0.25, {"root": popin(0.25)})
    K.anim("vanish", 0.3, {"root": popout(0.3, 6)})
    return K


# ------------------------------------------------------------------ 등록

MOBS = {
    "spirit_fox": (lambda: fox_anims(fox()), dict(move=0.42, box=[0.7, 1.0])),
    "spirit_serpent": (lambda: serpent_anims(serpent()), dict(move=0.3, box=[0.8, 0.8], fly=True)),
    "spirit_bird": (lambda: bird_anims(bird()), dict(move=0.4, box=[0.8, 0.9], fly=True)),
    "spirit_stag": (lambda: stag_anims(stag()), dict(move=0.42, box=[0.9, 1.6])),
    "spirit_bear": (lambda: bear_anims(bear()), dict(move=0.3, box=[1.3, 1.6])),
    "spirit_ninetail": (lambda: ninetail_anims(ninetail()), dict(move=0.42, box=[0.7, 1.0])),
    "spirit_chimera": (lambda: chimera_anims(chimera()), dict(move=0.3, box=[1.4, 1.8])),
    **{"brawler_" + e: ((lambda e=e: brawler_anims(brawler(e))), dict(move=0.4, box=[0.9, 2.2])) for e in E_PAL},
}
POSES = {
    "spirit_fox": ((["idle"], 0.0), (["idle", "run"], 0.0), (["idle", "bite"], 0.15), (["idle", "whip"], 0.24)),
    "spirit_serpent": ((["idle"], 0.0), (["coil"], 0.0), (["strike"], 0.4), (["strike"], 0.55), (["swim"], 0.1)),
    "spirit_bird": ((["idle"], 0.0), (["idle", "fly"], 0.0), (["idle", "fly"], 0.25), (["idle", "glide"], 0.2), (["idle", "dive"], 0.3), (["idle", "cry"], 0.2)),
    "spirit_stag": ((["idle"], 0.0), (["idle", "gallop"], 0.0), (["idle", "gore"], 0.2), (["idle", "gore"], 0.3)),
    "spirit_ninetail": ((["idle"], 0.0), (["idle", "run"], 0.0), (["idle", "whip"], 0.18), (["idle", "whip"], 0.3)),
    "spirit_chimera": ((["idle"], 0.0), (["idle", "roar"], 0.3), (["idle", "breath"], 0.5), (["idle", "stomp"], 0.6), (["idle", "stomp"], 0.75)),
    "brawler_fire": ((["idle"], 0.0), (["idle", "jab_r"], 0.1), (["idle", "jab_l"], 0.1), (["idle", "upper"], 0.2), (["idle", "palm"], 0.25)),
    "brawler_bolt": ((["idle"], 0.0), (["idle", "ram"], 0.2), (["idle", "kick"], 0.2)),
    "brawler_rock": ((["idle"], 0.0), (["idle", "leap"], 0.3), (["idle", "hammer"], 0.1)),
    "brawler_ice": ((["idle"], 0.0), (["idle", "barrage"], 0.0), (["idle", "barrage"], 0.1)),
    "brawler_water": ((["idle"], 0.0), (["idle", "charge"], 0.25), (["idle", "charge"], 0.5), (["idle", "impact"], 0.3), (["idle", "impact"], 0.45)),
    "spirit_bear": ((["idle"], 0.0), (["idle", "rear"], 0.6), (["idle", "slam"], 0.25), (["idle", "roar"], 0.3)),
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
    for n, an in anims.items():
        cl["animations"][f"animation.rpg.monster.{key}.{n}"] = an
    im.save(os.path.join(R.TEX, key + ".png"), optimize=True)
    if np.asarray(glow)[..., 3].any():
        glow.save(os.path.join(R.TEX, key + "_emissive.png"), optimize=True)
        if tex not in cl["emissive"]:
            cl["emissive"].append(tex)
    write_json(R.CLIENT, cl)


def main():
    a = sys.argv[1:]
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
