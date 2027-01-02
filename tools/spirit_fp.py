#!/usr/bin/env python3
"""스피릿 브롤러 (정령술사 반전) 의 1인칭 앞발 · 날개 · 발굽 2판 — 2027-01-02 (사용자 "정령 동물들로 바뀌어서 싸우는건데 이상한 건담이 있어서 별로임").

정령 동물로 변한 동안 내 몸은 내 1인칭 화면에서 셰이더가 버림 (SelfRig — 눈앞을 가리지 않게, 3인칭 · 다른 사람에게는 그대로 보임). 그 대신 1인칭에는 그 동물의 커다란 앞발이 스킬의 틱에
맞춰 싸움: 불여우의 두 앞발 · 꼬리 셋, 썬더버드의 두 날개, 바위곰의 두 앞발, 큰뿔사슴의 두 앞발굽 · 두 뿔. 왼손 칸의 가짜 아이템 (vanilla.FpArms) 의 정의 rpg:fparm/sp/<스킬> —
쿨타임 → 프레임 (틱마다 하나, FpFrames.range 와 같은 셈).

  python3 tools/spirit_fp.py                       # 모델 · 그림 · 정의를 씀 (assets/rpg/models/item/fparm_sp · textures/item/fparm_sp · items/fparm/sp) + 날아가는 앞발 소품 (vfx/spirit_paw)
  python3 tools/spirit_fp.py --preview out.png [스킬 [틱 …]]   # 그 틱의 1인칭 그림
  python3 tools/spirit_fp.py --limbs out.png                   # 앞발 · 날개 … 모델 하나씩

자리: 카메라 공간 (x 오른쪽 · y 위 · z 앞 — 칸), 손 시야 세로 70°. 발 가운데 · 발끝이 가리키는 쪽 · 비틀기 (도). 모델은 발끝이 앞 (-z) · 발등이 위 (+y).
"""
import json
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import spirit_mobs as S  # noqa: E402
import vanilla_models as VM  # noqa: E402
from chunky import Boss, lit  # noqa: E402
from spirit_mobs import along, ball, crystal, glowing, puff, rock  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "src", "main", "resources")
RPG = os.path.join(RES, "assets", "rpg")
OUT = os.path.join(RPG, "items", "fparm", "sp")
MODELS = os.path.join(RPG, "models", "item", "fparm_sp")
TEX = os.path.join(RPG, "textures", "item", "fparm_sp")
EMPTY = {"type": "minecraft:empty"}
# 왼손 아이템 자리 (바닐라 −0.56, −0.52, −0.72) 와 모델 가운데 (−0.5) 를 되돌림
HAND = np.array([1.06, 1.02, 1.22])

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


def orient(d, roll=0.0):
    """발끝이 d (x 오른쪽 · y 위 · z 앞) 를 가리키는 회전: 쉬는 자세 = 앞 (발등이 위), roll = d 둘레 비틀기 (도 — + 는 내 쪽에서 볼 때 시계 반대)"""
    return qmul(qto([0, 0, -1], [d[0], d[1], -d[2]]), qaxis([0, 0, 1], roll))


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


def mirror(track, dt=0.0):
    """오른쪽 줄 → 왼쪽 줄 (좌우 뒤집기 · dt 틱 늦게)"""
    out = []
    for k in track:
        w, x, y, z = k["q"]
        out.append({**k, "t": k["t"] + dt, "p": k["p"] * np.array([-1, 1, 1]), "q": np.array([w, x, -y, -z])})
    return out


# ------------------------------------------------------------ 모델 (발끝 -z · 발등 +y · 오른쪽 +x, 한 칸 = 1/16 블록 × 크기)

PAD = ("#ffc0a4", "#ff9a7c", "#e0705c")
AMB = ("#ff9c1c", "#ffc83c", "#ffe88c", "#fffbe0")


def limbs():
    K = Boss("spirit_limbs", 1.0)
    def new(n):
        K.bone("at_" + n, None, [0, 0, 0])
        K.bone(n, "at_" + n, [0, 0, 0])
    # ---- 불여우의 앞발: 동그란 양말 발 · 발가락 셋 · 불 발톱 · 발목의 불고리
    sock = ("#c46a48", "#9c4630", "#6a281c")
    new("paw_fire")
    ball(K, "paw_fire", (0, 0, 0.6), (9.6, 7.0, 8.4), puff(sock, -3.5, 3.5, seed=1), k=1.5)
    for x, y, z in ((-3.5, 0.0, -4.6), (0, 0.7, -6.0), (3.5, 0.0, -4.6)):
        ball(K, "paw_fire", (x, y, z), (4.1, 5.4, 5.6), puff(("#ec9a6c", "#c4623e", "#8a3a24"), y - 2.7, y + 2.7, seed=2), k=1.0)
        K.box("paw_fire", [x - 0.75, y - 0.9, z - 5.2], [1.5, 1.6, 3.2], along(S.F_FIRE[2:], back=False, seed=3))
        K.box("paw_fire", [x - 1.0, y - 3.15, z - 1.2], [2.0, 0.8, 2.2], puff(PAD, y - 3.2, y - 2))
    K.box("paw_fire", [-2.9, -4.5, -1.6], [5.8, 1.2, 4.6], puff(PAD, -5, -3.6))
    K.box("paw_fire", [-4.4, -3.5, 4.2], [8.8, 7.0, 1.8], glowing(("#ff6a10", "#ff9a1c", "#ffd23c"), seed=5))
    new("arm_fire")
    ball(K, "arm_fire", (0, 0, 8), (6.8, 6.2, 16), puff(S.F_RED, -3.1, 3.1, low=S.F_CRM[1], cut=0.25, seed=6))
    # ---- 불여우의 꼬리 (발끝 = 불붙은 끝)
    new("tail_fire")
    K.box("tail_fire", [-2.3, -2.3, -6], [4.6, 4.6, 14], puff(S.F_RED, -2.3, 2.3))
    ball(K, "tail_fire", (0, 0, -9.5), (9, 9, 11), puff(S.F_RED, -4.5, 4.5, seed=8), k=1.3)
    ball(K, "tail_fire", (0, 0.6, -17), (7.2, 7.2, 8.4), along(S.F_FIRE, back=False, seed=9), k=1.1)
    K.box("tail_fire", [-1.9, -0.9, -24.4], [3.8, 3.8, 5.0], along(S.F_FIRE[2:], back=False, seed=10))
    # ---- 바위곰의 앞발: 두툼한 발 · 발가락 넷 · 호박 발톱 · 젤리 · 바위 팔찌
    new("paw_rock")
    ball(K, "paw_rock", (0, 0, 0.8), (13.4, 9.0, 10.4), puff(S.G_FUR, -4.5, 4.5, seed=11), k=1.8)
    for x, y, z in ((-5.1, -0.4, -5.0), (-1.75, 0.5, -6.4), (1.75, 0.5, -6.4), (5.1, -0.4, -5.0)):
        ball(K, "paw_rock", (x, y, z), (4.0, 6.0, 5.6), puff(("#ecc89c", "#c49a6c", "#8a6644"), y - 3, y + 3, seed=12), k=1.0)
        K.box("paw_rock", [x - 0.9, y - 1.2, z - 5.6], [1.8, 2.0, 3.6], along(AMB, back=False, seed=13))
        K.box("paw_rock", [x - 1.15, y - 3.45, z - 1.2], [2.3, 0.9, 2.4], lit("#ffb46c"))
    K.box("paw_rock", [-4.2, -5.6, -1.8], [8.4, 1.4, 5.6], lit("#ffb46c", "#e8904c"))
    ball(K, "paw_rock", (0, 0, 6.6), (14.2, 10.0, 3.6), rock(S.G_ROCK, 31, seam="#ffb428"), k=1.1)  # 바위 팔찌
    K.box("paw_rock", [-1.9, 3.9, -1.6], [3.8, 1.7, 3.8], crystal(S.G_AMB, 7))  # 발등의 호박
    K.box("paw_rock", [-1.1, 5.3, -0.8], [2.2, 1.1, 2.2], lit("#fff4c0"))
    new("arm_rock")
    ball(K, "arm_rock", (0, 0, 8), (11.6, 9.6, 16), puff(S.G_FUR, -4.8, 4.8, low=S.G_CRM[1], cut=0.22, seed=14))
    # ---- 큰뿔사슴의 앞발굽: 갈라진 얼음 발굽 (바닥이 앞) · 눈 발목
    new("hoof_ice")
    ice = ("#3ca4e0", "#5cc4f4", "#86dcff", "#aceeff", "#c4f4ff", "#ffffff")
    for sg in (1, -1):
        K.box("hoof_ice", [0.4 if sg > 0 else -5.0, -3.8, -6.4], [4.6, 7.6, 7.4], crystal(ice, 1 + sg))
        K.box("hoof_ice", [0.9 if sg > 0 else -4.3, -3.1, -7.6], [3.4, 6.2, 1.6], lit("#dcfbff", "#a8ecff"))
        K.box("hoof_ice", [1.2 if sg > 0 else -4.0, 3.6, -5.4], [2.8, 1.0, 4.6], crystal(ice, 3 + sg))
    ball(K, "hoof_ice", (0, 0, 2.6), (8.6, 7.6, 3.8), puff(S.S_SNO, -3.8, 3.8, seed=15), k=1.1)
    new("arm_ice")
    ball(K, "arm_ice", (0, 0, 8), (6.4, 6.2, 16), puff(S.S_COT, -3.1, 3.1, low="#ffffff", cut=0.3, seed=16, spots="#ffffff"))
    for sg, s in ((1, "r"), (-1, "l")):
        X = lambda a, w: a if sg > 0 else -a - w  # noqa: E731,B023
        # ---- 썬더버드의 날개 (끝이 앞 · 앞깃 쪽이 안): 짙은 앞깃 줄 · 보드라운 덮깃 · 금빛 끝의 큰 깃
        n = "wing_" + s
        new(n)
        def sheet(pal, seed):
            """날개 겉: 윗면 · 밑면 모두 밝은 얼룩 (어느 쪽이 보여도 같은 날개)"""
            L, M, D = (S.hx(c) for c in pal)

            def f(q):
                c = np.where((S.rnd(np.floor(q.X / 2.4), np.floor(q.Z / 3.2), q.x * 0 + seed, 5) > 0.62)[..., None], L * 0.6 + M * 0.4, M)
                c = np.where((q.edge == 0)[..., None], L if q.face in ("top", "bottom") else D, c)
                return c, np.zeros((q.h, q.w))
            return f
        ball(K, n, (-4.6 * sg, 0, 0), (5.0, 4.2, 26), sheet(("#8a70f4", "#5c42c8", "#3c2896"), 17), k=0.8)
        K.box(n, [X(-2.4, 7.4), -1.6, -8], [7.4, 3.2, 20], sheet(("#b8a8ff", "#8468f0", "#5c42c8"), 18))
        K.box(n, [X(-7.5, 1.0), -1.0, -10.5], [1.0, 2.0, 20], lit("#ffe23c"))
        pal = ("#7458ea", "#7458ea", "#a894ff", "#ffc814", "#fff04c")
        for i, (x, z0, ln, w) in enumerate(((-6.6, -12, 12, 4.4), (-2.6, -11, 13, 4.4), (1.4, -9, 11, 4.2), (4.4, -4, 9.5, 4.0))):
            K.box(n, [X(x, w), -1.2 + 0.1 * i, z0 - ln], [w, 2.2, ln + 2], along(pal, back=False, seed=19 + i, glow=0.9), r=[0, sg * (0 if i < 2 else 22.5), 0], p=[(x + w / 2) * sg, 0, z0])
        for i, (z0, ln) in enumerate(((-3, 9), (2.6, 8.4), (8.2, 7.4))):
            K.box(n, [X(4.0, ln), -1.15 - 0.05 * i, z0], [ln, 2.1, 4.9], along(pal, axis=0, back=sg > 0, seed=25 + i, glow=0.9), r=[0, sg * 22.5, 0], p=[4.0 * sg, 0, z0 + 2.4])
        # ---- 큰뿔사슴의 뿔 (끝이 앞 · 바깥으로 벌어짐)
        n = "antler_" + s
        new(n)
        hi = ("#4cb8ec", "#6cd0f8", "#94e6ff", "#b4f2ff", "#ccf8ff", "#ffffff")
        K.box(n, [-1.9, -1.9, -9], [3.8, 3.8, 12], crystal(hi, 1), r=[0, 22.5 * sg, 0], p=[0, 0, 0])
        K.box(n, [X(1.6, 3.4), -1.7, -21], [3.4, 3.4, 13.5], crystal(hi, 2), r=[0, 22.5 * sg, 0], p=[3.3 * sg, 0, -8.2])
        K.box(n, [X(5.6, 9.6), -1.4, -15.6], [9.6, 2.8, 2.8], crystal(hi, 3), r=[0, -22.5 * sg, 0], p=[6.4 * sg, 0, -14.2])
        K.box(n, [X(13.4, 2.5), -1.3, -25.4], [2.5, 2.6, 8.4], crystal(hi, 4))
        K.box(n, [X(1.0, 2.4), -1.2, -20.4], [2.4, 2.4, 9.4], crystal(hi, 5), r=[0, -22.5 * sg, 0], p=[2.6 * sg, 0, -11])
        K.box(n, [X(6.4, 2.2), 0.6, -18.6], [2.2, 5.4, 2.2], crystal(hi, 6))
    for i, b in enumerate(K.bones):  # 겹친 면을 가릴 때 서로 닿지 않게 옆으로 벌려 둠 (모델은 뼈 가운데에서 본 자리라 그대로)
        b["pivot"][0] += 100.0 * (i // 2)
        for c in K.cubes:
            if c["bone"] == b["name"]:
                c["o"][0] += 100.0 * (i // 2)
                c["p"][0] += 100.0 * (i // 2)
    K.settle()
    return K


class Parts:
    """뼈마다 자바 아이템 모델 (바닐라 몹 모델과 같은 셈 — tools/vanilla_models.py)"""

    def __init__(self):
        from PIL import Image
        K = limbs()
        K.export(S.ART)
        d = os.path.join(S.ART, K.key)
        geo = json.load(open(os.path.join(d, K.key + ".geo.json"), encoding="utf-8"))["minecraft:geometry"][0]
        self.im = Image.open(os.path.join(d, K.key + ".png")).convert("RGBA")
        glow = Image.open(os.path.join(d, K.key + "_glow.png")).convert("RGBA")
        tw, th = float(geo["description"]["texture_width"]), float(geo["description"]["texture_height"])
        sheet = VM.GlowSheet({"g": glow}, tw, th)
        self.models, self.meta, jobs = {}, {}, []
        for b in geo["bones"]:
            cubes = VM.bone_cubes(geo, b)
            if not cubes:
                continue
            k, c0 = VM.fit(cubes)
            n = b["name"]
            self.models[n] = {"textures": {"0": "rpg:item/fparm_sp/limbs", "particle": "rpg:item/fparm_sp/limbs"}, "elements": VM.elements(cubes, k, c0, tw, th)}
            cuts = VM.glow_cuts(cubes, sheet)
            self.meta[n] = (k, np.array(c0, float), bool(cuts))
            if cuts:
                jobs.append((n, cubes, cuts, k, c0))
        sheet.pack()
        self.glow = sheet.image("g")
        for n, cubes, cuts, k, c0 in jobs:
            self.models[n + "_glow"] = {"textures": {"0": "rpg:item/fparm_sp/limbs_glow", "particle": "rpg:item/fparm_sp/limbs_glow"},
                                        "elements": VM.glow_elements(cubes, cuts, k, c0, sheet, VM.GLOW_INFLATE / max(k, 1e-6), 15)}

    def write(self):
        import shutil
        for d in (MODELS, TEX):
            shutil.rmtree(d, ignore_errors=True)
            os.makedirs(d)
        for n, m in self.models.items():
            VM.write_json(os.path.join(MODELS, n + ".json"), m)
        self.im.save(os.path.join(TEX, "limbs.png"), optimize=True)
        self.glow.save(os.path.join(TEX, "limbs_glow.png"), optimize=True)


PARTS = None


def parts():
    global PARTS
    if PARTS is None:
        PARTS = Parts()
    return PARTS


def num(v):
    t = f"{v:.4f}".rstrip("0").rstrip(".")
    return float(t) if t not in ("-0", "") else 0


def leaves(name, p, q, s, sz=None):
    """모델 name 의 가운데 (0, 0, 0) 가 카메라 공간 p 에 · 회전 q · 크기 s (sz = 앞뒤 쪽 크기 — 어깨까지 늘인 다리)"""
    k, c0, glow = parts().meta[name]
    R = qmat(q)
    sv = np.array([s, s, sz or s])
    t = HAND + np.array([p[0], p[1], -p[2]]) + R @ (sv * ((-0.5 - (c0 - 8) / 16) / k))
    if q[0] < 0:
        q = -q
    tr = {"translation": [num(v) for v in t], "left_rotation": [num(q[1]), num(q[2]), num(q[3]), num(q[0])], "scale": [num(v / k) for v in sv], "right_rotation": [0, 0, 0, 1]}
    return [{"type": "minecraft:model", "model": f"rpg:item/fparm_sp/{name}{g}", "transformation": tr} for g in (("", "_glow") if glow else ("",))]


# ------------------------------------------------------------ 자세

SHOULDER = np.array([0.95, -1.05, 0.35])  # 어깨 (화면 밖 오른쪽 아래) — 왼쪽은 뒤집음
WRIST = {"paw_fire": 4.6, "paw_rock": 6.4, "hoof_ice": 4.0}  # 발 가운데에서 다리가 이어지는 자리 (칸)
SIZE = {"paw_fire": 0.62, "paw_rock": 0.56, "hoof_ice": 0.62, "wing_r": 0.66, "wing_l": 0.66, "antler_r": 0.72, "antler_l": 0.72, "tail_fire": 0.86}


def off(t, x=0.66, ease="in"):
    return key(t, (x, -1.30, 0.85), (-0.1, 0.45, 0.88), 0, ease)


def g(t, ease="io", dx=0.0, dy=0.0, dz=0.0, **k):
    """겨눔 (오른 앞발 — 화면 오른쪽 아래, 발등과 발가락이 보이게 살짝 듦)"""
    return key(t, (0.58 + dx, -0.44 + dy, 1.05 + dz), (-0.20, 0.62, 0.76), 0, ease, **k)


def claw():
    """5 · 9 앞발 할퀴기 (위에서 안쪽 아래로) → 웅크렸다 17 에 꼬리 셋이 아래에서 위로 쓸어 올림"""
    def swipe(t):
        return [key(t - 1.8, (0.80, 0.34, 1.0), (0.10, 0.94, 0.32), -14, "out", 1.1), key(t, (0.06, -0.02, 1.2), (-0.62, 0.46, 0.64), 14, "snap", 1.35), key(t + 1.3, (-0.46, -0.40, 1.12), (-0.90, 0.05, 0.42), 20, "out", 1.25), g(t + 4.2)]
    low = [key(13.5, (0.50, -0.62, 0.98), (-0.1, 0.30, 0.95)), key(15, (0.48, -0.68, 1.0), (-0.1, 0.22, 0.97)), off(16.6, 0.5, "in"), off(21)]
    r = [off(0), g(2, "out"), *swipe(5), *low, g(25, "out"), g(33), off(36)]
    l = [off(0), g(2, "out", dx=-0.05, dz=0.08), g(6.6, dx=-0.05, dz=0.08), *swipe(9), *low, g(25, "out", dx=-0.05, dz=0.08), g(33, dx=-0.05, dz=0.08), off(36)]

    def whisk(x, lean, t0):
        """꼬리 밑동은 화면 아래 밖 · 끝이 앞 아래에서 머리 위까지 쓸어 올리고 아래로 거둠"""
        return [key(t0, (x, -1.55, 1.5), (lean * 0.4, 0.05, 1.0)), key(t0 + 1.4, (x, -1.25, 1.5), (lean * 0.55, 0.62, 0.78), 0, "in"), key(t0 + 2.7, (x * 1.1, -1.05, 1.5), (lean * 0.7, 1.0, 0.16), 0, "lin"), key(t0 + 4.0, (x * 1.15, -1.15, 1.45), (lean * 0.9, 1.0, -0.10), 0, "out"),
                key(t0 + 6.4, (x * 1.2, -3.0, 1.45), (lean, 1.0, 0.2), 0, "in")]
    return 36, [("paw_fire", r), ("paw_fire", mirror(l)), ("tail_fire", whisk(0.0, 0.0, 15.0)), ("tail_fire", whisk(0.62, 0.55, 15.4)), ("tail_fire", whisk(-0.62, -0.55, 15.4))]


def dive():
    """3 ~ 10 두 날개를 앞으로 모아 들이받음 → 등 뒤에서 나타나 18 에 오른 날개로 후려침 → 날개를 접음. 날개는 끝이 위 · 깃이 바깥으로 (윗면이 눈앞 — 날개 꼴이 보이게)"""
    gone = lambda t, e="in": key(t, (1.25, -1.9, 0.95), (0.15, 0.95, 0.3), 0, e)  # noqa: E731
    rest = lambda t, e="io": key(t, (0.98, -0.66, 1.15), (-0.12, 0.88, 0.46), 0, e)  # noqa: E731
    fold = lambda t, w, e="io": key(t, (0.74 + 0.03 * w, -0.42 + 0.03 * w, 1.10), (-0.46, 0.52 + 0.04 * w, 0.72), 6 * w, e, 1.05)  # noqa: E731
    r = [gone(0), fold(2.8, 0, "out"), fold(4.5, 1), fold(6.5, -1), fold(8.5, 1), fold(10.5, 0), gone(12.6), gone(13.9), key(14, (2.2, 0.0, 0.9), (0.9, 0.4, 0.2), -60, "lin", 1.2), key(16, (1.55, 0.0, 1.05), (0.55, 0.50, 0.66), -62, "io", 1.2),
         key(17.1, (0.95, -0.02, 1.35), (-0.15, 0.30, 0.94), -70, "lin", 1.25), key(18, (0.28, -0.02, 1.5), (-0.78, 0.16, 0.60), -76, "lin", 1.25), key(19, (-0.55, -0.10, 1.35), (-0.98, 0.02, 0.15), -80, "lin", 1.25), key(20.6, (-2.2, -0.35, 0.9), (-0.98, -0.1, -0.2), -84, "lin", 1.2),
         key(20.7, (1.25, -1.9, 0.95), (0.15, 0.95, 0.3), 0, "lin"), rest(25, "out"), rest(30), gone(33)]
    l = [gone(0), fold(2.8, 0, "out"), fold(4.5, -1), fold(6.5, 1), fold(8.5, -1), fold(10.5, 0), gone(12.6), gone(20.7), rest(25, "out"), rest(30), gone(33)]
    return 33, [("wing_r", r), ("wing_l", mirror(l))]


def press():
    """뛰어올라 (2 ~ 14) 두 앞발을 활짝 들었다가 17 에 배로 깔아뭉갬 (두 앞발이 눈앞 땅에)"""
    r = [off(0), key(2.2, (0.46, -0.66, 0.95), (-0.1, 0.25, 0.97), 0, "out"), key(6.5, (0.88, 0.20, 1.10), (0.16, 0.92, 0.36), 20, "out", 1.05), key(9, (0.92, 0.26, 1.10), (0.22, 0.92, 0.34), 26, "io", 1.05), key(11.5, (0.88, 0.28, 1.10), (0.16, 0.93, 0.32), 18, "io", 1.05),
         key(14, (0.82, 0.42, 1.05), (0.05, 0.97, 0.20), 10, "io", 1.1), key(17, (0.50, -0.42, 1.20), (-0.10, 0.20, 0.97), 0, "in", 1.4), key(18.2, (0.53, -0.47, 1.18), (-0.10, 0.28, 0.95), 0, "out", 1.38), key(24, (0.52, -0.44, 1.18), (-0.10, 0.34, 0.94), 0, "io", 1.3),
         g(30), g(37), off(40)]
    return 40, [("paw_rock", r), ("paw_rock", mirror(r))]


def barrage():
    """6 ~ 33 두 앞발굽을 번갈아 퍼부음 (4틱마다 오른 · 왼) → 고개를 숙여 40 에 두 뿔로 들이받고 쳐올림"""
    r, l = [off(0), g(3, "out"), key(4.4, (0.60, -0.50, 0.82), (-0.12, 0.45, 0.89), 0, "out")], [off(0), g(3, "out"), key(6, (0.56, -0.48, 0.84), (-0.12, 0.45, 0.89))]
    aim = [(0.05, -0.02), (0.22, -0.18), (-0.06, 0.08), (0.16, 0.02), (0.02, -0.22), (0.24, 0.10), (0.06, -0.08)]
    for i in range(7):
        t = 6 + i * 4
        x, y = aim[i]
        r += [key(t, (x + 0.08, y - 0.06, 1.42), (-0.30, 0.42, 0.86), 0, "snap", 1.25), key(t + 2, (0.58, -0.46, 0.88), (-0.12, 0.45, 0.89))]
        x, y = aim[(i + 3) % 7]
        l += [key(t + 2, (x + 0.08, y - 0.06, 1.42), (-0.30, 0.42, 0.86), 0, "snap", 1.25), key(t + 4, (0.56, -0.44, 0.90), (-0.12, 0.45, 0.89))]
    tail = [off(36.5), off(44), g(50, "out"), g(57), off(60)]
    horn = [key(36, (0.15, -2.0, 1.10), (0.02, 0.50, 0.86)), key(38.4, (0.16, -1.05, 1.02), (0.02, 0.42, 0.90), 0, "out"), key(40, (0.17, -0.98, 1.30), (0.03, 0.76, 0.65), 0, "snap", 1.3), key(41.6, (0.19, -0.88, 1.32), (0.05, 0.99, 0.12), 0, "out", 1.35),
            key(43.4, (0.20, -0.90, 1.32), (0.06, 1.0, 0.04), 0, "io", 1.35), key(46.5, (0.18, -2.4, 1.2), (0.03, 0.9, 0.4), 0, "in", 1.2)]
    return 60, [("hoof_ice", r + tail), ("hoof_ice", mirror(l + tail)), ("antler_r", horn), ("antler_l", mirror(horn))]


def ult():
    """거대한 다섯 동물: 18 여우 앞발 · 30 레비아탄 (몸이 그대로 보임 — 빈칸) · 42 썬더버드 날개 · 54 사슴 발굽 · 61 ~ 73 일어선 곰의 두 앞발에 다섯 속성을 모아 78 에 내리찍음"""
    def drop(t, s, x=0.62):
        """위로 치켜들었다 (t-5) t 에 눈앞 땅을 내리침 (발등이 보이게) · t+5 에 물러남"""
        return [off(t - 7.5, x, "lin"), key(t - 5.6, (x + 0.16, -0.26, 1.08), (0.05, 0.82, 0.56), 0, "out", s * 0.85), key(t - 2.6, (x + 0.22, 0.44, 1.06), (0.0, 0.97, 0.22), 0, "out", s * 0.95), key(t, (x - 0.06, -0.45, 1.26), (-0.10, 0.22, 0.97), 0, "in", s * 1.1),
                key(t + 2.5, (x - 0.04, -0.50, 1.24), (-0.10, 0.28, 0.95), 0, "io", s * 1.08), key(t + 5, (x + 0.1, -1.9, 0.9), (-0.1, 0.3, 0.95), 0, "in", s)]
    fire = [key(0, (0.66, -1.30, 0.85), (-0.1, 0.45, 0.88)), key(3, (0.62, -0.46, 1.05), (-0.2, 0.62, 0.76), 0, "out", 1.1), key(9, (0.72, -0.36, 1.05), (-0.1, 0.70, 0.70), 0, "io", 1.45), *drop(18, 1.55)[2:]]
    up = lambda t, x, y, e, s: key(t, (x, y, 1.15), (-0.10, 0.93, 0.35), 0, e, s)  # noqa: E731
    wing = [up(34, 1.15, -2.2, "lin", 1.3), up(37.2, 1.05, -0.40, "out", 1.4), up(39.6, 1.10, 0.12, "io", 1.45), key(42, (0.66, -0.74, 1.35), (-0.30, 0.20, 0.93), 0, "in", 1.55), key(44.4, (0.68, -0.80, 1.34), (-0.30, 0.24, 0.92), 0, "io", 1.5),
            key(47, (1.0, -2.3, 1.0), (-0.1, 0.4, 0.9), 0, "in", 1.4)]
    bear = [off(60, 0.8, "lin"), key(64, (0.88, -0.14, 1.12), (-0.02, 0.84, 0.54), 24, "out", 1.3)]
    for i, t in enumerate(range(65, 74)):
        bear.append(key(t, (0.88 + (0.012 if i % 2 else -0.012), -0.04 + 0.012 * i, 1.12), (-0.05, 0.92, 0.38), 30 + (3 if i % 2 else -3), "io", 1.32 + 0.025 * i))
    bear += [key(74.8, (0.88, 0.42, 1.06), (0.0, 0.98, 0.18), 16, "io", 1.6), key(78, (0.56, -0.46, 1.26), (-0.08, 0.20, 0.98), 0, "in", 1.8), key(79.4, (0.58, -0.52, 1.24), (-0.08, 0.28, 0.95), 0, "out", 1.75), key(85, (0.58, -0.48, 1.24), (-0.08, 0.32, 0.94), 0, "io", 1.65),
             key(90, (0.66, -1.9, 0.85), (-0.1, 0.3, 0.94), 0, "in", 1.3)]
    hoof = drop(54, 1.5, 0.54)
    return 90, [("paw_fire", fire), ("paw_fire", mirror(fire)), ("wing_r", wing), ("wing_l", mirror(wing)), ("hoof_ice", hoof), ("hoof_ice", mirror(hoof)), ("paw_rock", bear), ("paw_rock", mirror(bear))]


SKILLS = {"claw": claw, "dive": dive, "press": press, "barrage": barrage, "ult": ult}


def frame(skill, t):
    """틱 t 의 잎들 [(모델, 자리, 회전, 크기, 앞뒤 크기)]"""
    out = []
    for name, track in SKILLS[skill]()[1]:
        if not track[0]["t"] <= t <= track[-1]["t"]:
            continue
        p, q, s = at(track, t)
        if p[1] <= -1.25 or p[1] >= 1.6 or abs(p[0]) >= 2.3:
            continue
        sz = s * SIZE[name]
        out.append((name, p, q, sz, None))
        if name in WRIST:  # 다리: 발목에서 화면 밖 어깨까지 (길이를 맞춰 늘임 — 내지른 발이 떠 있지 않게)
            back = qmat(q) @ np.array([0, 0, 1.0])
            w = p + np.array([back[0], back[1], -back[2]]) * WRIST[name] / 16 * sz
            sh = SHOULDER * np.array([1 if p[0] >= 0 and track is not None and side(track) > 0 else -1, 1, 1])
            d = w - sh
            ln = float(np.linalg.norm(d))
            out.append(("arm" + name[name.index("_"):], w, orient(d / ln, 0), sz * 0.92, max(sz, ln)))
    return out


def side(track):
    """줄이 오른쪽인지 (첫 열쇠의 자리)"""
    return 1 if track[0]["p"][0] >= 0 else -1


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


# ------------------------------------------------------------ 확인용 그림 (텍스처까지 — 깊이 순서를 픽셀마다)


def raster(frames, W=640, H=360, back=None):
    """잎들 → 그림 (깊이 버퍼 · 그림 칸 그대로)"""
    from PIL import Image
    P = parts()
    img = np.asarray(Image.open(back).convert("RGB").resize((W, H))).astype(float).copy() if back else np.tile(np.array([140, 178, 224.0]), (H, W, 1))
    zb = np.full((H, W), 1e9)
    texs = {"rpg:item/fparm_sp/limbs": np.asarray(P.im).astype(float), "rpg:item/fparm_sp/limbs_glow": np.asarray(P.glow).astype(float)}
    fy = H / 2 / math.tan(math.radians(35))
    for f in frames:
        for lf in leaves(*f):
            m = P.models[lf["model"].split("/")[-1]]
            glow = lf["model"].endswith("_glow")
            tr = lf["transformation"]
            x, y, z, w = tr["left_rotation"]
            M = qmat(np.array([w, x, y, z])) @ np.diag(tr["scale"])
            T = np.array(tr["translation"]) - HAND
            tx = texs[m["textures"]["0"]]
            for e in m["elements"]:
                a, b = np.array(e["from"]) / 16, np.array(e["to"]) / 16
                rot = e.get("rotation")
                for fn, fc in e["faces"].items():
                    # (왼위, 오른위, 왼아래) 모서리 — 면을 바깥에서 볼 때
                    c = {"north": ((1, 1, 0), (0, 1, 0), (1, 0, 0)), "south": ((0, 1, 1), (1, 1, 1), (0, 0, 1)), "east": ((1, 1, 1), (1, 1, 0), (1, 0, 1)), "west": ((0, 1, 0), (0, 1, 1), (0, 0, 0)),
                         "up": ((0, 1, 0), (1, 1, 0), (0, 1, 1)), "down": ((0, 0, 1), (1, 0, 1), (0, 0, 0))}[fn]
                    ps = [a + (b - a) * np.array(v) for v in c]
                    if rot:
                        o = np.array(rot["origin"]) / 16
                        rm = qmat(qaxis({"x": [1, 0, 0], "y": [0, 1, 0], "z": [0, 0, 1]}[rot["axis"]], rot["angle"]))
                        ps = [rm @ (p - o) + o for p in ps]
                    p0, p1, p2 = (M @ p + T for p in ps)
                    U, V = p1 - p0, p2 - p0
                    N = np.cross(V, U)
                    ln = np.linalg.norm(N)
                    if ln < 1e-9 or N @ p0 >= 0:
                        continue
                    N = N / ln
                    cs = [p0, p1, p0 + U + V, p2]
                    if any(q[2] > -0.06 for q in cs):
                        continue
                    sx = [W / 2 + q[0] / -q[2] * fy for q in cs]
                    sy = [H / 2 - q[1] / -q[2] * fy for q in cs]
                    x0, x1, y0, y1 = max(0, int(min(sx))), min(W - 1, int(max(sx)) + 1), max(0, int(min(sy))), min(H - 1, int(max(sy)) + 1)
                    if x0 > x1 or y0 > y1:
                        continue
                    yy, xx = np.mgrid[y0:y1 + 1, x0:x1 + 1]
                    D = np.stack([(xx + 0.5 - W / 2) / fy, (H / 2 - yy - 0.5) / fy, -np.ones_like(xx, float)], -1)
                    den = D @ N
                    t = np.where(np.abs(den) > 1e-9, (p0 @ N) / np.where(np.abs(den) > 1e-9, den, 1), -1)
                    R0 = D * t[..., None] - p0
                    uu, uv, vv = U @ U, U @ V, V @ V
                    ru, rv = R0 @ U, R0 @ V
                    dt = uu * vv - uv * uv
                    s1, s2 = (ru * vv - rv * uv) / dt, (rv * uu - ru * uv) / dt
                    ok = (t > 0) & (s1 >= 0) & (s1 <= 1) & (s2 >= 0) & (s2 <= 1)
                    if not ok.any():
                        continue
                    u = fc["uv"]
                    th, tw = tx.shape[:2]
                    px = np.clip(((u[0] + (u[2] - u[0]) * s1) * tw / 16).astype(int), 0, tw - 1)
                    py = np.clip(((u[1] + (u[3] - u[1]) * s2) * th / 16).astype(int), 0, th - 1)
                    col = tx[py, px]
                    z = t - (0.004 if glow else 0)
                    ok &= (col[..., 3] > 20) & (z < zb[y0:y1 + 1, x0:x1 + 1])
                    sh = 1.0 if glow else 0.66 + 0.34 * max(0, N[1]) + 0.12 * abs(N[2])
                    sub = img[y0:y1 + 1, x0:x1 + 1]
                    sub[ok] = np.minimum(255, col[ok][:, :3] * sh)
                    zb[y0:y1 + 1, x0:x1 + 1][ok] = z[ok]
    return Image.fromarray(img.astype(np.uint8))


def grid(cells, out, cols=4):
    from PIL import Image
    w, h = cells[0].size
    sh = Image.new("RGB", (w * cols, h * ((len(cells) + cols - 1) // cols)))
    for i, c in enumerate(cells):
        sh.paste(c, ((i % cols) * w, (i // cols) * h))
    sh.save(out)
    print(out, sh.size)


def preview(out, skills, ticks=None, back=None):
    from PIL import ImageDraw
    cells = []
    for skill in skills:
        for t in (ticks or range(1, SKILLS[skill]()[0], 2)):
            im = raster(frame(skill, t), back=back)
            ImageDraw.Draw(im).text((6, 4), f"{skill} {t}", fill="yellow")
            cells.append(im)
    grid(cells, out)


def show(out):
    """모델 하나씩 (뒤 위 · 앞 아래에서)"""
    from PIL import ImageDraw
    cells = []
    for n in [x for x in parts().meta]:
        for d, roll in (((-0.35, -0.35, 0.87), 0), ((0.3, 0.9, -0.3), 0)):
            im = raster([(n, np.array([0, 0.0, 1.9]), orient(d, roll), 1.0, None)], W=360, H=300)
            ImageDraw.Draw(im).text((6, 4), n, fill="yellow")
            cells.append(im)
    grid(cells, out, 6)


def prop():
    """날아가는 정령의 앞발 (rpg:vfx/spirit_paw — 평타 · 남이 보는 연타): 기의 주먹 (vfx/fist) 과 같은 자리 (발끝이 y 0 · 팔이 +y 24). 동글동글한 젤리 앞발 — 발가락 넷 · 큰 젤리 · 짧은 발톱,
    모두 빛으로 물듦 (tint 0 = 털 · 1 = 밝은 젤리 · 발톱), 팔 끝은 불꽃처럼 흩어짐. 젤리는 앞뒤 두 면 (어느 쪽에서 봐도 발바닥)"""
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
    os.makedirs(os.path.join(RPG, "textures", "item", "vfx"), exist_ok=True)
    Image.fromarray(im).save(os.path.join(RPG, "textures", "item", "vfx", "spirit_paw.png"), optimize=True)
    boxes = []

    def blob(c, s, tint, k=1.0):
        x, y, z = c
        w, h, d = s
        for q in ((0, k, k), (k, 0, k), (k, k, 0)):
            boxes.append(([x - w / 2 + q[0], y - h / 2 + q[1], z - d / 2 + q[2]], [x + w / 2 - q[0], y + h / 2 - q[1], z + d / 2 - q[2]], tint))
    blob((8, 8.4, 0), (15, 11, 9.6), 0, 1.6)  # 발
    for x, y in ((1.9, 2.9), (6.0, 1.5), (10.0, 1.5), (14.1, 2.9)):  # 발가락 · 발톱 · 발가락 젤리
        blob((x, y + 0.6, 0), (4.0, 4.6, 7.4), 0, 0.9)
        boxes.append(([x - 0.7, y - 3.6, -0.9], [x + 0.7, y - 1.4, 0.9], 1))
        boxes.append(([x - 1.05, y - 0.9, -4.35], [x + 1.05, y + 1.5, 4.35], 1))
    blob((8, 9.2, 0), (7.6, 5.4, 11.0), 1, 1.1)  # 큰 젤리 (앞뒤로 나옴)
    blob((8, 15.2, 0), (10.6, 5.4, 7.6), 0, 1.2)  # 손목
    boxes.append(([2.2, 13.6, -4.4], [13.8, 15.2, 4.4], 1))  # 빛 고리
    boxes += [([3.6, 17.4, -2.6], [7.0, 21.6, 1.0], 0), ([8.4, 17.4, -1.0], [12.2, 24.0, 2.8], 0), ([6.2, 17.4, 0.6], [9.0, 20.4, 3.4], 1)]
    els = []
    for a, b, tint in boxes:
        fs = {}
        for n, (w, h) in {"north": (0, 1), "south": (0, 1), "east": (2, 1), "west": (2, 1), "up": (0, 2), "down": (0, 2)}.items():
            fw, fh = min(8.0, (b[w] - a[w]) / 2), min(8.0, (b[h] - a[h]) / 2)
            u = 0 if tint == 0 else 8
            fs[n] = {"uv": [u, 0, num(u + fw), num(fh)], "texture": "#0", "tintindex": tint}
        els.append({"from": [num(v) for v in a], "to": [num(v) for v in b], "faces": fs, "shade": True})
    model = {"credit": "tools/spirit_fp.py — 정령의 앞발 (2027-01-02 스피릿 브롤러)", "textures": {"0": "rpg:item/vfx/spirit_paw", "particle": "rpg:item/vfx/spirit_paw"}, "elements": els}
    with open(os.path.join(RPG, "models", "item", "vfx", "spirit_paw.json"), "w", encoding="utf-8") as f:
        json.dump(model, f, ensure_ascii=False, separators=(",", ":"))
        f.write("\n")
    with open(os.path.join(RPG, "items", "vfx", "spirit_paw.json"), "w", encoding="utf-8") as f:
        f.write(open(os.path.join(RPG, "items", "vfx", "fist.json"), encoding="utf-8").read().replace("vfx/fist", "vfx/spirit_paw"))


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
    if a and a[0] == "--limbs":
        show(a[1])
        return
    os.makedirs(OUT, exist_ok=True)
    for f in os.listdir(OUT):
        os.remove(os.path.join(OUT, f))
    parts().write()
    prop()
    for skill in SKILLS:
        p = os.path.join(OUT, skill + ".json")
        with open(p, "w", encoding="utf-8") as f:
            json.dump(definition(skill), f, separators=(",", ":"))
            f.write("\n")
        print(skill, SKILLS[skill]()[0], "ticks", os.path.getsize(p) // 1024, "KB")


if __name__ == "__main__":
    main()
