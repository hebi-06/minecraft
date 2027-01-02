#!/usr/bin/env python3
"""스피릿 브롤러 (정령술사 반전) 의 1인칭 주먹 — 2027-01-02.

정령으로 변한 동안 내 몸 (3D 정령) 은 내 1인칭 화면에서 셰이더가 버림 (SelfRig — 눈앞을 가리지 않게, 3인칭 · 다른 사람에게는 그대로 보임). 그 대신 1인칭에는 그 속성의 커다란
두 주먹 (정령의 몸과 같은 아래팔 · 주먹 모델) 이 스킬의 틱에 맞춰 싸움: 원투 · 어퍼컷 · 어깨 박치기 · 돌려차기 · 내리찍기 · 연타 · 장타. 왼손 칸의 가짜 아이템 (vanilla.FpArms) 의
정의 rpg:fparm/sp/<스킬> — 쿨타임 → 프레임 (틱마다 하나, FpFrames.range 와 같은 셈).

  python3 tools/spirit_fp.py                       # 정의를 씀 (assets/rpg/items/fparm/sp/*.json)
  python3 tools/spirit_fp.py --preview out.png [스킬 [틱 …]]   # 그 틱의 1인칭 그림

자리: 카메라 공간 (x 오른쪽 · y 위 · z 앞 — 칸), 손 시야 세로 70°. 주먹 가운데 · 아래팔이 가리키는 쪽 · 비틀기 (도).
"""
import json
import math
import os
import sys

import numpy as np

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "src", "main", "resources")
OUT = os.path.join(RES, "assets", "rpg", "items", "fparm", "sp")
MODELS = os.path.join(RES, "assets", "rpg", "models", "item", "fparm_sp")
MANIFEST = json.load(open(os.path.join(RES, "mmorpg", "vanilla_models.json"), encoding="utf-8"))
EMPTY = {"type": "minecraft:empty"}
# 왼손 아이템 자리 (바닐라 −0.56, −0.52, −0.72) 와 모델 가운데 (−0.5) 를 되돌림
HAND = np.array([1.06, 1.02, 1.22])
SCALE = 0.62

# ------------------------------------------------------------ 셈


def qmul(a, b):
    w1, x1, y1, z1 = a
    w2, x2, y2, z2 = b
    return np.array([w1 * w2 - x1 * x2 - y1 * y2 - z1 * z2, w1 * x2 + x1 * w2 + y1 * z2 - z1 * y2, w1 * y2 - x1 * z2 + y1 * w2 + z1 * x2, w1 * z2 + x1 * y2 - y1 * x2 + z1 * w2])


def qaxis(axis, deg):
    a = math.radians(deg) / 2
    v = np.array(axis, float)
    v = v / np.linalg.norm(v)
    return np.array([math.cos(a), *(v * math.sin(a))])


def qto(a, b):
    """a → b 의 가장 작은 회전"""
    a, b = np.array(a, float), np.array(b, float)
    a, b = a / np.linalg.norm(a), b / np.linalg.norm(b)
    c = np.cross(a, b)
    d = float(a @ b)
    if d < -0.9999:
        return qaxis([1, 0, 0], 180)
    q = np.array([1 + d, *c])
    return q / np.linalg.norm(q)


def qmat(q):
    w, x, y, z = q
    return np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)], [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                     [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])


def slerp(a, b, t):
    d = float(a @ b)
    if d < 0:
        b, d = -b, -d
    if d > 0.9995:
        q = a + (b - a) * t
        return q / np.linalg.norm(q)
    th = math.acos(d)
    return (a * math.sin((1 - t) * th) + b * math.sin(t * th)) / math.sin(th)


EASE = {"lin": lambda t: t, "io": lambda t: t * t * (3 - 2 * t), "in": lambda t: t * t, "out": lambda t: 1 - (1 - t) ** 2, "snap": lambda t: 1 - (1 - t) ** 3}


def orient(d, roll):
    """아래팔이 d (x 오른쪽 · y 위 · z 앞) 를 가리키는 회전: 쉬는 자세 = 앞 (손등이 위), roll = d 둘레 비틀기 (도 — + 는 내 쪽에서 볼 때 시계 반대)"""
    f = np.array([d[0], d[1], -d[2]], float)
    q = qmul(qto([0, 0, -1], f), qaxis([0, 0, 1], roll))
    return qmul(q, qaxis([1, 0, 0], 90))  # 모델은 팔을 늘어뜨린 꼴 (주먹이 아래 −y · 손등이 −z): 앞으로 듦 (−y → −z · −z → +y)


def key(t, p, d, roll=0.0, ease="io", s=1.0):
    return {"t": t, "p": np.array(p, float), "q": orient(d, roll), "e": ease, "s": s}


def at(track, t):
    """열쇠 사이 (열쇠의 이음 = 그 열쇠로 들어가는 꼴)"""
    if t <= track[0]["t"]:
        k = track[0]
        return k["p"], k["q"], k["s"]
    for a, b in zip(track, track[1:]):
        if t <= b["t"]:
            u = EASE[b["e"]]((t - a["t"]) / max(1e-6, b["t"] - a["t"]))
            return a["p"] + (b["p"] - a["p"]) * u, slerp(a["q"], b["q"], u), a["s"] + (b["s"] - a["s"]) * u
    k = track[-1]
    return k["p"], k["q"], k["s"]


def mirror(track):
    """오른손 줄 → 왼손 줄 (좌우 뒤집기)"""
    out = []
    for k in track:
        w, x, y, z = k["q"]
        out.append({**k, "p": k["p"] * np.array([-1, 1, 1]), "q": np.array([w, x, -y, -z])})
    return out


# ------------------------------------------------------------ 모델 (정령의 뼈 모델 그대로)


def bone(el, name):
    m = MANIFEST["models"][f"geometry.rpg.monster.brawler_{el}"]
    return m["path"], m["bones"][name]


PLAIN = {"armR": (6, 9, 6), "armL": (6, 9, 6), "legR": (6, 8, 6.4)}  # 살 상자만 (어깨 덩이 · 빛 없이) — 팔꿈치 · 무릎에서 화면 밖까지 늘임


def plain(el, name):
    """정령의 뼈 모델에서 살 상자 하나만 남긴 모델 (rpg:item/fparm_sp/<속성>_<뼈>) 의 내용"""
    path, b = bone(el, name)
    m = json.load(open(os.path.join(RES, "assets", "rpg", "models", "item", "vmob", path, b["model"] + ".json"), encoding="utf-8"))
    want = np.array(PLAIN[name], float) * (b.get("k", 1) or 1)
    best = min(m["elements"], key=lambda e: float(np.abs(np.array(e["to"]) - np.array(e["from"]) - want).sum()) + (9 if e.get("rotation") else 0))
    return {**m, "elements": [best]}


def num(v):
    t = f"{v:.4f}".rstrip("0").rstrip(".")
    return float(t) if t not in ("-0", "") else 0


def leaves(el, name, p, q, s, fc, sy=None):
    """뼈 name 의 가운데 점 fc (뼈 자리에서 칸) 가 카메라 공간 p 에 · 회전 q · 크기 s (sy = 팔 길이 쪽 크기 — 늘인 위팔, 빛 겹 없이)"""
    path, b = bone(el, name)
    k = b.get("k", 1) or 1
    c0 = np.array(b.get("c0", [8, 8, 8]), float)
    R = qmat(q)
    cam = np.array([p[0], p[1], -p[2]])
    sv = np.array([s, sy if sy else s, s])
    t = HAND + cam + R @ (sv * ((-0.5 - (c0 - 8) / 16) / k - np.array(fc)))
    if q[0] < 0:
        q = -q
    tr = {"translation": [num(v) for v in t], "left_rotation": [num(q[1]), num(q[2]), num(q[3]), num(q[0])], "scale": [num(v / k) for v in sv], "right_rotation": [0, 0, 0, 1]}
    ref = f"rpg:item/fparm_sp/{el}_{name.lower()}" if sy is not None else f"rpg:item/vmob/{path}/{b['model']}"
    out = [{"type": "minecraft:model", "model": ref, "transformation": tr}]
    if b.get("glow") and sy is None:
        out.append({"type": "minecraft:model", "model": f"rpg:item/vmob/{path}/{b['model']}_glow", "transformation": tr})
    return out


FIST = [0.0, -10.25 / 16, 0.0]  # 아래팔 뼈에서 주먹 가운데
ELBOW = [0.0, -8.5 / 16, 0.0]  # 위팔 뼈에서 팔꿈치
SHOULDER = np.array([0.86, -0.98, 0.30])  # 어깨 (화면 밖 오른쪽 아래) — 왼팔은 뒤집음
FOOT = [0.0, -5.5 / 16, -1.5 / 16]  # 정강이 뼈에서 발목
KNEE = [0.0, -7 / 16, 0.0]  # 허벅지 뼈에서 무릎
HIP = np.array([0.42, -1.25, 0.25])  # 엉덩이 (화면 밖 아래)

# ------------------------------------------------------------ 자세

OFF = key(0, (0.62, -1.15, 0.75), (-0.1, 0.5, 0.85))
GR = dict(p=(0.44, -0.38, 0.88), d=(-0.28, 0.42, 0.86))  # 오른손 겨눔 (왼손은 뒤집고 조금 앞)
GL = dict(p=(0.38, -0.34, 1.0), d=(-0.30, 0.45, 0.84))


def g(t, base=GR, ease="io", dy=0.0, **k):
    return key(t, (base["p"][0], base["p"][1] + dy, base["p"][2]), base["d"], ease=ease, **k)


def off(t, ease="in"):
    return {**OFF, "t": t, "e": ease}


def knuckle():
    r = [off(0), g(2, ease="out"), key(3.4, (0.60, -0.46, 0.60), (-0.1, 0.25, 0.96), 20, "out"), key(5, (0.10, -0.08, 1.34), (-0.40, 0.26, 0.88), -18, "snap", 1.3), key(6.2, (0.12, -0.10, 1.28), (-0.40, 0.26, 0.88), -18, "io", 1.25),
         g(8.4, ease="io"), key(13.5, (0.40, -0.72, 0.72), (-0.05, 0.05, 1.0), 30, "io"), key(15, (0.38, -0.78, 0.74), (-0.05, -0.05, 1.0), 30, "io"),
         key(17, (0.10, 0.16, 1.12), (-0.10, 0.94, 0.32), 0, "snap", 1.2), key(20, (0.08, 0.26, 1.10), (-0.10, 0.96, 0.25), 0, "out", 1.15), g(25, ease="io"), g(33), off(36)]
    l = [off(0), g(2, GL, "out"), g(6.6, GL), key(7.6, (0.56, -0.44, 0.66), (-0.1, 0.25, 0.96), 20, "out"), key(9, (0.08, -0.06, 1.34), (-0.40, 0.26, 0.88), -18, "snap", 1.3), key(10.4, (0.10, -0.08, 1.28), (-0.40, 0.26, 0.88), -18, "io", 1.25),
         g(13, GL), key(17, (0.52, -0.52, 0.80), (-0.25, 0.2, 0.94), ease="io"), g(25, GL), g(33, GL), off(36)]
    return 36, lambda t: "fire", r, mirror(l), None


def tackle():
    """3 ~ 10 어깨로 들이받음 (두 팔뚝을 눈앞에 모아 방패처럼) → 등 뒤에서 나타나 18 에 돌려차기"""
    r = [off(0), key(2.6, (0.16, -0.30, 0.98), (-0.72, 0.62, 0.30), 0, "out"), key(6, (0.12, -0.26, 1.06), (-0.74, 0.62, 0.25), 0, "io"), key(10.5, (0.13, -0.29, 1.02), (-0.73, 0.62, 0.28)), off(12.5),
         off(14), key(16.4, (0.62, -0.46, 0.84), (0.2, 0.4, 0.9), 0, "out"), key(18, (0.86, -0.42, 0.9), (0.5, 0.2, 0.85), 0, "io"), g(23), g(30), off(33)]
    l = [off(0), key(2.6, (0.14, -0.42, 0.86), (-0.66, 0.66, 0.34), 0, "out"), key(6, (0.10, -0.38, 0.94), (-0.68, 0.66, 0.30), 0, "io"), key(10.5, (0.12, -0.41, 0.9), (-0.67, 0.66, 0.32)), off(12.5),
         off(14), key(16.4, (0.30, -0.36, 0.92), (-0.5, 0.5, 0.7), 0, "out"), key(18, (0.66, -0.52, 0.84), (-0.1, 0.3, 0.95), 0, "io"), g(23, GL), g(30, GL), off(33)]
    # 발 (번개 정령의 다리): 오른쪽 밖 → 눈앞을 가로질러 → 왼쪽 밖
    k = [key(15.4, (2.4, -0.7, 0.9), (0, 0, 1), s=0.85), key(17, (1.0, -0.16, 1.35), (0, 0, 1), 0, "lin", 0.85), key(18, (0.04, -0.02, 1.62), (0, 0, 1), 0, "lin", 0.85),
         key(19.2, (-1.05, -0.12, 1.3), (0, 0, 1), 0, "lin", 0.85), key(20.8, (-2.6, -0.6, 0.8), (0, 0, 1), 0, "lin", 0.85)]
    return 33, lambda t: "bolt", r, mirror(l), k


def crusher():
    """뛰어올라 (2 ~ 14) 두 주먹을 머리 위로 모았다가 17 에 내리찍음"""
    r = [off(0), key(2.2, (0.34, -0.66, 0.72), (-0.1, -0.1, 0.99), 20, "out"), key(7, (0.40, 0.34, 1.02), (-0.30, 0.93, 0.2), 0, "out"), key(13.4, (0.34, 0.52, 0.98), (-0.34, 0.93, 0.02), 0, "io"),
         key(17, (0.23, -0.44, 1.34), (-0.12, -0.50, 0.86), 0, "in", 1.25), key(18, (0.23, -0.48, 1.32), (-0.12, -0.50, 0.86), 0, "io", 1.2), key(23, (0.23, -0.45, 1.32), (-0.12, -0.48, 0.87), 0, "io", 1.15), g(30), g(37), off(40)]
    return 40, lambda t: "rock", r, mirror(r), None


def barrage():
    """6 ~ 33 두 주먹을 번갈아 퍼부음 (4틱마다 오른 · 왼) → 36 허리까지 모았다가 40 두 손 장타"""
    r, l = [off(0), g(3, ease="out"), key(4.4, (0.54, -0.42, 0.66), (-0.12, 0.25, 0.96), 15, "out")], [off(0), g(3, GL, "out"), key(6, (0.50, -0.40, 0.70), (-0.12, 0.25, 0.96), 15, "io")]
    aim = [(0.05, -0.02), (0.20, -0.16), (-0.06, 0.06), (0.14, 0.02), (0.02, -0.20), (0.22, 0.08), (0.06, -0.08)]
    for i in range(7):
        t = 6 + i * 4
        x, y = aim[i]
        r += [key(t, (x + 0.06, y - 0.04, 1.34), (-0.38, 0.24, 0.89), -16, "snap", 1.25), key(t + 2, (0.50, -0.38, 0.72), (-0.12, 0.25, 0.96), 15, "io")]
        x, y = aim[(i + 3) % 7]
        l += [key(t + 2, (x + 0.06, y - 0.04, 1.34), (-0.38, 0.24, 0.89), -16, "snap", 1.25), key(t + 4, (0.48, -0.36, 0.76), (-0.12, 0.25, 0.96), 15, "io")]
    r += [key(36.5, (0.46, -0.60, 0.56), (-0.1, 0.1, 0.99), 60, "io"), key(38, (0.48, -0.62, 0.52), (-0.1, 0.1, 0.99), 60), key(40, (0.21, -0.08, 1.30), (-0.26, 0.34, 0.90), 60, "snap", 1.35), key(46, (0.21, -0.10, 1.25), (-0.26, 0.34, 0.90), 60, "io", 1.3),
          g(51), g(57), off(60)]
    l += [key(36.5, (0.46, -0.60, 0.56), (-0.1, 0.1, 0.99), 60, "io"), key(38, (0.48, -0.62, 0.52), (-0.1, 0.1, 0.99), 60), key(40, (0.21, -0.08, 1.30), (-0.26, 0.34, 0.90), 60, "snap", 1.35), key(46, (0.21, -0.10, 1.25), (-0.26, 0.34, 0.90), 60, "io", 1.3),
          g(51, GL), g(57, GL), off(60)]
    return 60, lambda t: "ice", r, mirror(l), None


def ult():
    """0 ~ 14 두 주먹이 커지며 하늘로 (거인이 됨 — 그 뒤 18 ~ 60 은 거인의 진짜 팔이 머리 위에서 떨어짐) → 61 ~ 76 오른 주먹 하나에 다섯 속성을 모음 (바위) → 거인의 마지막 주먹 (78)"""
    r = [off(0), key(3, (0.50, -0.40, 0.92), (-0.1, 0.55, 0.83), 0, "out", 1.1), key(7, (0.58, -0.16, 0.95), (0.10, 0.80, 0.58), 0, "io", 1.5), key(10, (0.56, -0.05, 0.95), (0.08, 0.90, 0.42), 0, "io", 1.7),
         key(14, (0.50, 1.5, 0.95), (-0.1, 0.98, 0.1), 0, "in", 1.8), key(14.1, (0.62, -1.4, 0.75), (-0.1, 0.5, 0.85), 0, "lin"), key(60, (0.72, -1.4, 0.7), (-0.1, 0.5, 0.85), 0, "lin", 1.5),
         key(64, (0.60, -0.42, 0.82), (-0.18, 0.42, 0.89), 0, "out", 1.6), key(66, (0.62, -0.38, 0.80), (-0.18, 0.45, 0.88), 6, "io", 1.65), key(68, (0.58, -0.40, 0.82), (-0.18, 0.43, 0.88), -6, "io", 1.72),
         key(70, (0.62, -0.37, 0.80), (-0.18, 0.46, 0.87), 6, "io", 1.8), key(72, (0.58, -0.39, 0.80), (-0.18, 0.44, 0.88), -6, "io", 1.88), key(74, (0.66, -0.46, 0.72), (-0.12, 0.35, 0.93), 0, "io", 1.95),
         key(77, (0.95, -1.4, 0.5), (0.0, 0.2, 0.98), 0, "in", 1.9), off(90)]
    l = [off(0), key(3, (0.48, -0.38, 0.95), (-0.1, 0.55, 0.83), 0, "out", 1.1), key(7, (0.56, -0.14, 0.97), (0.10, 0.80, 0.58), 0, "io", 1.5), key(10, (0.54, -0.03, 0.97), (0.08, 0.90, 0.42), 0, "io", 1.7),
         key(14, (0.48, 1.5, 0.97), (-0.1, 0.98, 0.1), 0, "in", 1.8), key(14.1, (0.62, -1.4, 0.75), (-0.1, 0.5, 0.85), 0, "lin"), off(90)]
    return 90, lambda t: "fire" if t < 30 else "rock", r, mirror(l), None


SKILLS = {"knuckle": knuckle, "tackle": tackle, "crusher": crusher, "barrage": barrage, "ult": ult}


def frame(skill, t):
    """틱 t 의 잎들 [(속성, 뼈, 자리, 회전, 크기, 가운데)]"""
    n, el, r, l, k = SKILLS[skill]()
    out = []
    for name, track in (("foreR", r), ("foreL", l)):
        p, q, s = at(track, t)
        if p[1] <= -1.1 or p[1] >= 1.35:
            continue
        sz = s * SCALE
        out.append((el(t), name, p, q, sz, FIST))
        # 위팔: 팔꿈치에서 화면 밖 어깨까지 (길이를 맞춰 늘임 — 내지른 주먹이 떠 있지 않게)
        axis = qmat(q) @ np.array([0, -1, 0])
        axis = np.array([axis[0], axis[1], -axis[2]])
        elbow = p - axis * (10.25 / 16) * sz
        sh = SHOULDER * np.array([1 if name.endswith("R") else -1, 1, 1])
        d = elbow - sh
        ln = float(np.linalg.norm(d))
        out.append((el(t), "arm" + name[-1], elbow, orient(d / ln, 0), SCALE * 0.78, ELBOW, max(sz, ln / (8.5 / 16))))
    if k and k[0]["t"] <= t <= k[-1]["t"]:
        p, _, s = at(k, t)
        d = (p - HIP) / np.linalg.norm(p - HIP)
        q = orient(d, 78)
        out.append((el(t), "shinR", p, q, s, FOOT))
        knee = p - d * (5.5 / 16) * s
        ln = float(np.linalg.norm(knee - HIP))
        out.append((el(t), "legR", knee, q, s, KNEE, max(s, ln / (7 / 16))))
    return out


def definition(skill):
    n = SKILLS[skill]()[0]
    fr = []
    for i in range(n):
        ms = [m for f in frame(skill, i + 0.5) for m in leaves(*f)]
        fr.append(EMPTY if not ms else {"type": "minecraft:composite", "models": ms})
    entries = []
    for i in range(n - 1, -1, -1):
        entries.append({"threshold": num((n - i - 0.5) / n), "model": fr[i]})
    return {"hand_animation_on_swap": False, "model": {"type": "minecraft:select", "property": "minecraft:display_context",
            "cases": [{"when": "firstperson_lefthand", "model": {"type": "minecraft:range_dispatch", "property": "minecraft:cooldown", "entries": entries, "fallback": EMPTY}}], "fallback": EMPTY}}


# ------------------------------------------------------------ 확인용 그림


def preview(out, skills, ticks=None, back=None):
    from PIL import Image, ImageDraw
    sys.path.insert(0, os.path.join(ROOT, "tools"))
    W, H = 640, 360
    tex = {}
    mods = {}

    def model(path, name):
        if (path, name) not in mods:
            mods[(path, name)] = json.load(open(os.path.join(RES, "assets", "rpg", "models", "item", "vmob", path, name + ".json"), encoding="utf-8"))
        return mods[(path, name)]

    def texture(ref):
        if ref not in tex:
            p = os.path.join(RES, "assets", "rpg", "textures", ref.split(":")[1] + ".png")
            tex[ref] = np.asarray(Image.open(p).convert("RGBA")).astype(float)
        return tex[ref]
    cells = []
    for skill in skills:
        n = SKILLS[skill]()[0]
        for t in (ticks or range(1, n, 2)):
            im = Image.open(back).convert("RGB").resize((W, H)) if back else Image.new("RGB", (W, H), (140, 178, 224))
            d = ImageDraw.Draw(im)
            polys = []
            for f in frame(skill, t):
                for lf in leaves(*f):
                    if "fparm_sp/" in lf["model"]:
                        name = lf["model"].split("/")[-1]
                        m = plain(f[0], f[1])
                    else:
                        path, name = lf["model"].split("vmob/")[1].split("/")
                        m = model(path, name)
                    tr = lf["transformation"]
                    x, y, z, w = tr["left_rotation"]
                    R = qmat(np.array([w, x, y, z])) @ np.diag(tr["scale"])
                    T = np.array(tr["translation"]) - HAND
                    glow = name.endswith("_glow")
                    for e in m["elements"]:
                        a, b = np.array(e["from"]) / 16, np.array(e["to"]) / 16
                        rot = e.get("rotation")
                        for fn, fc in e["faces"].items():
                            c = {"north": [(1, 1, 0), (0, 1, 0), (0, 0, 0), (1, 0, 0)], "south": [(0, 1, 1), (1, 1, 1), (1, 0, 1), (0, 0, 1)], "east": [(1, 1, 1), (1, 1, 0), (1, 0, 0), (1, 0, 1)],
                                 "west": [(0, 1, 0), (0, 1, 1), (0, 0, 1), (0, 0, 0)], "up": [(0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)], "down": [(0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0)]}[fn]
                            ps = [a + (b - a) * np.array(v) for v in c]
                            if rot:
                                o = np.array(rot["origin"]) / 16
                                if "axis" in rot:
                                    ax = {"x": [1, 0, 0], "y": [0, 1, 0], "z": [0, 0, 1]}[rot["axis"]]
                                    rm = qmat(qaxis(ax, rot["angle"]))
                                else:
                                    rm = qmat(qaxis([0, 0, 1], rot.get("z", 0))) @ qmat(qaxis([0, 1, 0], rot.get("y", 0))) @ qmat(qaxis([1, 0, 0], rot.get("x", 0)))
                                ps = [rm @ (p - o) + o for p in ps]
                            v = [R @ p + T for p in ps]
                            if all(p[2] > -0.05 for p in v):
                                continue
                            tx = texture(m["textures"][fc["texture"][1:]] if fc["texture"].startswith("#") else fc["texture"])
                            u = fc["uv"]
                            xa, xb = sorted([u[0], u[2]])
                            ya, yb = sorted([u[1], u[3]])
                            th, tw = tx.shape[:2]
                            px = tx[int(ya * th / 16):max(int(ya * th / 16) + 1, int(round(yb * th / 16))), int(xa * tw / 16):max(int(xa * tw / 16) + 1, int(round(xb * tw / 16)))].reshape(-1, 4)
                            px = px[px[:, 3] > 20]
                            if not len(px):
                                continue
                            nr = np.cross(v[1] - v[0], v[2] - v[0])
                            nl = np.linalg.norm(nr) or 1
                            if nr @ v[0] > 0:
                                continue  # 뒷면
                            sh = 1.0 if glow else 0.62 + 0.38 * max(0, nr[1] / nl) + 0.1 * abs(nr[2] / nl)
                            col = tuple(int(min(255, x * sh)) for x in px[:, :3].mean(0))
                            z = sum(p[2] for p in v) / 4 + (0.02 if glow else 0)
                            fy = H / 2 / math.tan(math.radians(35))
                            polys.append((z, [(W / 2 + p[0] / max(0.05, -p[2]) * fy, H / 2 - p[1] / max(0.05, -p[2]) * fy) for p in v], col, glow))
            for z, pts, col, glow in sorted(polys, key=lambda q: q[0]):
                d.polygon(pts, fill=col, outline=None if glow else tuple(int(c * 0.7) for c in col))
            d.text((6, 4), f"{skill} {t}", fill="yellow")
            cells.append(im)
    cols = 4
    S = Image.new("RGB", (W * cols, H * ((len(cells) + cols - 1) // cols)))
    for i, c in enumerate(cells):
        S.paste(c, ((i % cols) * W, (i // cols) * H))
    S.save(out)
    print(S.size)


def prop():
    """날아가는 정령의 주먹 (rpg:vfx/spirit_fist — 평타 · 남이 보는 연타): 기의 주먹 (vfx/fist) 과 같은 자리 (손가락 마디가 y 0 · 팔이 +y 24) 에 큰 덩어리 · 붕대 · 가죽 없이 모두 빛으로 물듦
    (tint 0 = 몸 · 1 = 밝은 마디 · 손등), 팔 끝은 불꽃처럼 흩어짐"""
    from PIL import Image
    rng = np.random.default_rng(7)
    im = np.zeros((32, 32, 4), np.uint8)
    # 왼쪽 위 16 × 16 = 몸 (중간 톤 얼룩 · 밝은 윗줄), 오른쪽 위 = 밝은 덩어리
    for y in range(32):
        for x in range(32):
            body = x < 16
            v = (214 if rng.random() < 0.35 else 190) if body else (255 if rng.random() < 0.5 else 240)
            if y % 16 == 0:
                v = 250 if body else 255
            if y % 16 == 15:
                v = 150 if body else 226
            im[y, x] = (v, v, v, 255)
    d = os.path.join(RES, "assets", "rpg")
    os.makedirs(os.path.join(d, "textures", "item", "vfx"), exist_ok=True)
    Image.fromarray(im).save(os.path.join(d, "textures", "item", "vfx", "spirit_fist.png"), optimize=True)
    boxes = [*(([1.2 + i * 3.45, 0.0, -4.2], [4.3 + i * 3.45, 2.4, 5.2], 1) for i in range(4)),
             ([1.0, 2.2, -5.0], [15.0, 11.0, 6.2], 0), ([4.2, 4.2, -6.4], [11.8, 10.0, -5.0], 1), ([-1.4, 4.0, -2.4], [1.0, 10.0, 3.2], 0),
             ([2.6, 11.0, -3.8], [13.4, 13.4, 5.0], 1), ([3.4, 13.4, -3.0], [12.6, 18.0, 4.2], 0),
             ([3.8, 18.0, -2.4], [7.2, 22.0, 1.4], 0), ([8.0, 18.0, -1.0], [12.0, 24.0, 3.4], 0), ([5.4, 18.0, 1.6], [8.4, 20.6, 4.0], 1)]
    els = []
    for a, b, tint in boxes:
        fs = {}
        for n, (w, h) in {"north": (0, 1), "south": (0, 1), "east": (2, 1), "west": (2, 1), "up": (0, 2), "down": (0, 2)}.items():
            fw, fh = min(8.0, (b[w] - a[w]) / 2), min(8.0, (b[h] - a[h]) / 2)
            u = 0 if tint == 0 else 8
            fs[n] = {"uv": [u, 0, num(u + fw), num(fh)], "texture": "#0", "tintindex": tint}
        els.append({"from": a, "to": b, "faces": fs, "shade": True})
    model = {"credit": "tools/spirit_fp.py — 정령의 주먹 (2027-01-02 스피릿 브롤러)", "textures": {"0": "rpg:item/vfx/spirit_fist", "particle": "rpg:item/vfx/spirit_fist"}, "elements": els}
    with open(os.path.join(d, "models", "item", "vfx", "spirit_fist.json"), "w", encoding="utf-8") as f:
        json.dump(model, f, ensure_ascii=False, separators=(",", ":"))
        f.write("\n")
    with open(os.path.join(d, "items", "vfx", "spirit_fist.json"), "w", encoding="utf-8") as f:
        f.write(open(os.path.join(d, "items", "vfx", "fist.json"), encoding="utf-8").read().replace("vfx/fist", "vfx/spirit_fist"))


def main():
    a = sys.argv[1:]
    if a and a[0] == "--preview":
        back = None
        if "--back" in a:
            i = a.index("--back")
            back = a[i + 1]
            a = a[:i] + a[i + 2:]
        skills = [x for x in a[2:] if x in SKILLS] or list(SKILLS)
        ticks = [float(x) for x in a[2:] if x not in SKILLS]
        preview(a[1], skills, ticks or None, back)
        return
    os.makedirs(OUT, exist_ok=True)
    os.makedirs(MODELS, exist_ok=True)
    for el in ("fire", "bolt", "rock", "ice"):
        for name in PLAIN:
            with open(os.path.join(MODELS, f"{el}_{name.lower()}.json"), "w", encoding="utf-8") as f:
                json.dump(plain(el, name), f, separators=(",", ":"))
                f.write("\n")
    prop()
    for skill in SKILLS:
        p = os.path.join(OUT, skill + ".json")
        with open(p, "w", encoding="utf-8") as f:
            json.dump(definition(skill), f, separators=(",", ":"))
            f.write("\n")
        print(skill, SKILLS[skill]()[0], "ticks", os.path.getsize(p) // 1024, "KB")


if __name__ == "__main__":
    main()
