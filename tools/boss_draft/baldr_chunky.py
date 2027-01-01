"""발드르 3판 (2027-01-01 사용자 사진 「타이탄 크래그」 느낌 — "고퀄로 할려다 보니 저퀄이 되고 있는거 같아서"):
큰 상자 몇 개 · 칸 하나가 반 블록 (1px = 0.5블록, 배율 8) · 납작한 색 두세 톤 + 한 칸 굵기의 이음줄 · 어두운 관절 · 속이 빈 네모 머리. 그늘은 게임의 면 밝기에 맡김."""
import sys, math
import numpy as np
sys.path.insert(0, "/tmp/bd/v2")
from art import *
from art import _h3

T = {  # 재질: 밝은 판 · 보통 판 · 줄 · 줄 그늘
    "stone": ("#fffdf7", "#f3eadd", "#e0a63a", "#b5782a"), "void": ("#332a72", "#282060", "#7a4be0", "#4d2ba6"), "joint": ("#3a3d5c", "#2c2e48", "#22243a", "#1a1b2e"),
    "gold": ("#ffdc70", "#eab03e", "#c4842a", "#9a5f22"), "branch": ("#fffdf8", "#eee6f0", "#cfc2dc", "#b3a3c8"),
}


def lines(w, h, seed, den=4.6):
    """굵은 이음줄: 가로줄 (4 ~ 5칸마다) + 띠마다 엇갈린 세로줄 + 줄 끝의 꺾인 토막 → (줄 마스크, 판 번호)"""
    m = np.zeros((h, w), bool); pid = np.zeros((h, w), int); r = lambda a, b=0.0: float(_h3(np.array(a * 1.0), np.array(b * 1.0), np.array(seed * 1.0), 3)); n = max(0, round(h / den) - 1); ys = []
    for i in range(n): ys.append(int(round((i + 1) * h / (n + 1) + (r(i, 1) - .5) * 1.6)))
    b = [-1] + ys + [h]
    for i in range(len(b) - 1):
        y0, y1 = b[i] + 1, b[i + 1]; k = max(0, round(w / 7.5 + (r(i, 2) - .5) * 0.9) - (0 if w > 7 else 1)); xs = sorted({int(round((j + 1) * w / (k + 1) + (r(i, 3 + j) - .5) * 3.2 + (1.4 if i % 2 else -1.4))) for j in range(k)})
        xs = [x for x in xs if 2 <= x <= w - 3]
        for x in xs: m[y0:y1, x] = True
        for j, (xa, xb) in enumerate(zip([-1] + xs, xs + [w])): pid[y0:y1, xa + 1:xb] = i * 7 + j + 1
        # 꺾인 토막: 줄에서 안으로 한두 칸
        if xs and y1 - y0 >= 4 and r(i, 9) > 0.35: x = xs[0]; yy = y0 + 1 + int(r(i, 8) * (y1 - y0 - 2)); d = 1 if r(i, 7) > .5 else -1; m[yy, max(0, min(x, x + d * 2)):max(x, x + d * 2) + 1] = True
    for i, y in enumerate(ys):
        if 0 < y < h: m[y] = True; g = int(r(i, 11) * w); m[y, g:g + (2 if w > 8 else 0)] = False
    return m, pid


def mat(name, seed=0, line=True, rim=True, den=4.6, flat=False):
    L, M_, K, D = (hx(c) for c in T[name])
    def f(q):
        h, w = q.h, q.w; c = np.tile(M_, (h, w, 1)); g = np.zeros((h, w)); fs = seed * 11 + {"front": 1, "back": 2, "right": 3, "left": 4, "top": 5, "bottom": 6}[q.face]
        if line and w >= 4 and h >= 4 and not flat:
            m, pid = lines(w, h, fs, den); lit = _h3(pid * 1.0, pid * 0.0, pid * 0.0 + fs, 5) > 0.45; c = np.where(lit[..., None], L, M_); c = np.where(m[..., None], K, c); dn = np.zeros_like(m); dn[1:] = m[:-1]; dn &= ~m
            if name == "void": g = np.where(m, 1.0, 0)
        elif w * h > 6: c = np.where((_h3(np.floor(q.x / 3), np.floor(q.y / 2), q.x * 0 + fs, 5) > 0.62)[..., None], L, c)
        if rim and h >= 3 and q.face not in ("top", "bottom"): c = np.where((q.y == 0)[..., None], L * 0.85 + 0.15, c); c = np.where((q.y == h - 1)[..., None], D if name in ("gold", "joint") else c * 0.80, c)
        if name == "void":
            st = (_h3(q.x, q.y, q.x * 0 + fs, 9) > 0.965) & (q.edge > 0); c = np.where(st[..., None], hx("#efe4ff"), c); g = np.where(st, 1.0, g)
        return c, g
    return f


def frame(out, inn, core=None):
    """머리 앞면 아님 — 단색 상자 (윗줄 밝게)"""
    O, I = hx(out), hx(inn); return lambda q: np.where((q.y == 0)[..., None] if q.face not in ("top", "bottom") else (q.y < 0)[..., None], I, np.tile(O, (q.h, q.w, 1)))


glow = lambda c, c2=None: (lambda q: (np.where(((q.edge == 0) & (q.w > 2) & (q.h > 2))[..., None], hx(c2 or c), hx(c)), np.ones((q.h, q.w))))


def build(p2=False, name="chunky"):
    M = Model(); A = "void" if p2 else "stone"; sun = ("#b06cff", "#7a3fe0") if p2 else ("#ffe08a", "#f0a93a"); eye = "#ffffff"
    B = lambda bone, o, s, m, **k: M.box(bone, o, s, m, **k)
    M.bone("body", None, [0, 22, 0]); M.bone("chest", "body", [0, 26, 0], [6, 0, 0])
    # ---- 다리: 짧고 굵음
    for sg, nm, mt in ((1, "right", A), (-1, "left", "void")):
        X = lambda x, w: x if sg > 0 else -x - w
        M.bone(nm + "Leg", "body", [sg * 6, 19, 0], [0, 0, sg * 4]); B(nm + "Leg", [X(3, 7), 13, -3.5], [7, 7, 7], mat("joint", 1)); M.bone(nm + "Shin", nm + "Leg", [sg * 6.5, 14, 0], [0, 0, -sg * 4])
        B(nm + "Shin", [X(1.5, 10), 3, -5], [10, 11, 10], mat(mt, 2 + (sg < 0))); B(nm + "Shin", [X(3.5, 6), 11, -7], [6, 5, 3], mat("gold" if sg > 0 or not p2 else "void", 3, flat=True)); B(nm + "Shin", [X(0.5, 12), 0, -8], [12, 4, 14], mat(mt, 4, line=False)); B(nm + "Shin", [X(1.5, 10), 0, -10], [10, 3, 3], mat("gold", 5, flat=True))
    # ---- 허리 · 늘어진 판
    B("body", [-7, 17, -4.5], [14, 6, 9], mat("joint", 6)); B("body", [-5.5, 22, -3.5], [11, 6, 7], mat("joint", 7)); B("body", [-8, 21, -5.5], [16, 3, 11], mat("gold", 8, flat=True))
    M.bone("plateF", "body", [0, 21, -6], [-8, 0, 0]); B("plateF", [-4, 10, -7], [8, 11, 2], lambda q: sunplate(q, A)); M.bone("plateR", "body", [9, 21, 0], [0, 0, 12]); B("plateR", [8, 12, -4], [2, 9, 8], mat(A, 9)); M.bone("plateL", "body", [-9, 21, 0], [0, 0, -12]); B("plateL", [-10, 13, -4], [2, 8, 8], mat("void", 10))
    # ---- 가슴: 넓은 통 + 앞판 (가운데 네모 구멍)
    B("chest", [-11.6, 27, -6.2], [23.2, 14, 12.4], half(mat(A, 11), mat("void", 11))); 
    for o, s in (([-9, 37, -9], [18, 4, 3]), ([-9, 28, -9], [18, 3, 3]), ([3.5, 31, -9], [5.5, 6, 3]), ([-9, 31, -9], [5.5, 6, 3])): B("chest", o, s, half(mat(A, 12, line=False), mat("void", 12, line=False)))
    for o, s in (([-4.5, 36, -9.6], [9, 1.6, 3]), ([-4.5, 30.4, -9.6], [9, 1.6, 3]), ([2.9, 31, -9.6], [1.6, 6, 3]), ([-4.5, 31, -9.6], [1.6, 6, 3])): B("chest", o, s, mat("gold", 13, flat=True, rim=False))
    B("chest", [-4, 31, -7], [8, 6, 1], glow("#0d0826")); M.bone("heart", "chest", [0, 34, -8]); B("heart", [-1.6, 32.4, -8.6], [3.2, 3.2, 1.6], glow(eye, sun[0]), r=[0, 0, 45], p=[0, 34, -8]); B("chest", [-7, 41, -5], [14, 3, 9], mat("gold", 14, flat=True))
    # 가지: 가슴 구멍에 꽂힘
    M.bone("branch", "chest", [0, 34, -8], [14, -50, 0]); bk = lambda k: (lambda q: (mat("branch", k)(q)[0], np.full((q.h, q.w), 0.35))); tip = glow("#ffe08a", "#ffc65a")
    B("branch", [-1, 33, -27], [2, 2, 20], bk(15)); B("branch", [-1.4, 32.6, -29], [2.8, 2.8, 2.8], tip)
    for z, L, r, sg in ((-13, 7, 40, 1), (-18, 8, 38, -1), (-22, 6, 42, 1)):
        y0 = 34; oy = y0 if sg > 0 else y0 - L; B("branch", [-0.9, oy, z - .9], [1.8, L, 1.8], bk(16), r=[sg * r, 0, 0], p=[0, y0, z]); B("branch", [-1.3, (oy + L - 0.4) if sg > 0 else oy - 2.2, z - 1.3], [2.6, 2.6, 2.6], tip, r=[sg * r, 0, 0], p=[0, y0, z])
    # ---- 오른팔 (온전한 흰 돌): 어깨 두 겹 · 굵은 아래팔 · 굵은 손가락
    M.bone("rightArm", "chest", [13, 38, 0], [0, 0, 12]); B("rightArm", [11, 30, -6.5], [13, 11, 13], mat(A, 20)); B("rightArm", [12.5, 40, -5.5], [10, 4, 11], mat(A, 21, line=False)); B("rightArm", [10.5, 29, -7], [14, 2, 14], mat("gold", 22, flat=True)); B("rightArm", [20, 41, -2], [4, 9, 4], mat("gold", 23, flat=True), r=[0, 0, -28], p=[22, 41, 0]); B("rightArm", [14, 23, -3.5], [7, 7, 7], mat("joint", 24))
    M.bone("rightFore", "rightArm", [17.5, 24, 0], [-28, 0, -6]); B("rightFore", [11, 9, -6.5], [13, 15, 13], mat(A, 25)); B("rightFore", [10.5, 8, -7], [14, 2, 14], mat("gold", 26, flat=True)); B("rightFore", [13.5, 4, -4.5], [8, 5, 9], mat("joint", 27))
    M.bone("rightHand", "rightFore", [17.5, 6, 0]); [B("rightHand", [11.2, -3, -6 + i * 4.2], [5, 8, 3.8], mat(A, 28 + i)) for i in range(3)]; B("rightHand", [19.5, -2, -5], [4, 8, 4.5], mat(A, 31, line=False))
    # ---- 왼팔 (공허): 더 크고 길고, 깨진 흰 조각이 떠 있음
    M.bone("leftArm", "chest", [-13, 38, 0], [0, 0, -16]); B("leftArm", [-24, 30, -6.5], [13, 11, 13], mat("void", 40)); B("leftArm", [-21, 23, -3.5], [7, 7, 7], mat("joint", 41))
    M.bone("shards", "leftArm", [-18, 42, 0]); B("shards", [-24, 43, -5], [7, 4, 8], mat("stone", 42, line=False), r=[0, 14, 16], p=[-20, 45, 0]); B("shards", [-31, 37, -3], [3, 7, 7], mat("stone", 43, line=False), r=[0, 0, 12], p=[-29, 40, 0]); B("shards", [-16, 47, -3], [4, 3, 4], mat("stone", 44, line=False), r=[10, 30, 0], p=[-14, 48, 0]); B("shards", [-29, 47, 0], [3, 3, 3], mat("gold", 45, flat=True), r=[20, 20, 0], p=[-27, 48, 1])
    M.bone("leftFore", "leftArm", [-17.5, 24, 0], [-34, 0, 8]); B("leftFore", [-25, 7, -7.5], [15, 17, 15], mat("void", 46)); B("leftFore", [-25.6, 18, -8.1], [16.2, 2, 16.2], glow("#9a66f0", "#c9a2ff")); B("leftFore", [-25.6, 11, -8.1], [16.2, 2, 16.2], glow("#9a66f0", "#c9a2ff"))
    M.bone("leftHand", "leftFore", [-17.5, 7, 0])
    for i in range(3): z = -7.5 + i * 5.2; B("leftHand", [-25, -3, z], [5, 10, 4.4], mat("void", 47 + i, line=False), r=[0, 0, -8], p=[-22, 7, z]); B("leftHand", [-24.4, -7, z + .6], [3.8, 4, 3.2], glow("#c9a2ff", "#9a66f0"), r=[0, 0, -8], p=[-22, 7, z])
    B("leftHand", [-14, -2, -6], [4, 9, 5], mat("void", 50, line=False)); B("leftHand", [-13.6, -5, -5.4], [3.2, 3, 3.8], glow("#c9a2ff", "#9a66f0"))
    # ---- 머리: 속이 빈 네모 (일식) — 굵은 금 테 · 검은 속 · 떠 있는 눈 하나
    M.bone("head", "chest", [0, 44, -1], [-8, 0, 0]); B("head", [-3.5, 42, -4], [7, 4, 7], mat("joint", 60)); oz = -8
    B("head", [-7, 45, oz + 4], [14, 14, 8], frame("#171233", "#2c2460")); dk, lt = ("#6a35c8", "#b57cff") if p2 else ("#e2a035", "#ffd766")
    for o, s in (([-7, 45, oz], [14, 3, 5]), ([-7, 56, oz], [14, 3, 5]), ([-7, 48, oz], [3, 8, 5]), ([4, 48, oz], [3, 8, 5])): B("head", o, s, frame("#1f1845", "#3a2f7c"))
    gd, vd = ("#e2a035", "#ffd766"), ("#6a35c8", "#b57cff"); fr = lambda k: (lambda q: (np.where(((q.y == 0) if q.face not in ("top", "bottom") else (q.y < 0))[..., None], hx(k[1]), hx(k[0])), np.full((q.h, q.w), 0.999))); R_ = vd if p2 else gd
    for o, s, k in (([0, 46.5, oz - 1], [5.5, 2, 4], R_), ([-5.5, 46.5, oz - 1], [5.5, 2, 4], vd), ([-1, 55.5, oz - 1], [6.5, 2, 4], R_), ([-5.5, 55.5, oz - 1], [4.5, 2, 4], vd), ([3.5, 48.5, oz - 1], [2, 7, 4], R_), ([-5.5, 48.5, oz - 1], [2, 7, 4], vd)): B("head", o, s, fr(k))
    B("head", [-8.5, 44, 4], [17, 18, 3], half(mat(A, 59), mat("void", 59))); B("head", [-9, 61, 3.5], [18, 2, 4], half(mat("gold", 58, flat=True), mat("void", 58, line=False)))
    M.bone("eye", "head", [0, 52, oz + 1.5]); B("eye", [-1.5, 50.5, oz + 0.5], [3, 3, 2], glow(eye, sun[0]), r=[0, 0, 45], p=[0, 52, 0])
    # 왕관처럼 선 금 기둥 셋 · 뒤의 흰 판
    for x, h, r, m in ((-6.5, 3, 16, "void"), (-1.75, 9, 0, "gold"), (3, 6, -16, "gold")): B("head", [x, 58.5, -6], [3.5, h, 3.5], mat("void" if p2 else m, 64 + int(x), flat=True), r=[0, 0, r], p=[x + 1.75, 59, -4])
    # ---- 후광: 비스듬히 선 큰 네모 테 (토막 여덟 — 신의 왼쪽은 부서져 떠 있음)
    M.bone("halo", "chest", [0, 50, 9]); c = (0, 52); S = 15.5
    for k, (ang, broke) in enumerate(((45, int(p2)), (135, 1), (225, 1), (315, int(p2)))):
        a = math.radians(ang); R = [0, 0, ang - 90]
        for j, t in enumerate((-7.2, 7.2)):
            L = 13.5; bx = broke * (2.5 + 2.5 * j); px, py = c[0] + math.cos(a) * (S + bx), c[1] + math.sin(a) * (S + bx)
            M.box("halo", [px + t - L / 2, py - 2.5, 8 - broke * j * 2], [L, 5, 4], mat("void" if broke else "gold", 70 + k * 2 + j, flat=not broke), r=[0, 0, ang - 90 + broke * (10 if j else -7)], p=[px, py, 9.7])
    for ang, m in ((90, "void" if p2 else "gold"), (0, "gold"), (180, "void"), (270, "gold")):
        a = math.radians(ang); d = S * 1.414 + (4 if m == "void" else 1); M.box("halo", [c[0] + math.cos(a) * d - 3.5, c[1] + math.sin(a) * d - 3.5, 7], [7, 7, 6], mat(m, 80 + ang, flat=True), r=[0, 0, 45 + (18 if m == "void" else 0)], p=[c[0] + math.cos(a) * d, c[1] + math.sin(a) * d, 9])
        if ang != 270: M.box("halo", [c[0] + math.cos(a) * (d + 8) - 2.5, c[1] + math.sin(a) * (d + 8) - 5, 8], [5, 10, 4], mat(m, 84 + ang, flat=True), r=[0, 0, ang - 90], p=[c[0] + math.cos(a) * (d + 8), c[1] + math.sin(a) * (d + 8), 9])
    return M, M.save("/tmp/bd/v2", name, scale=6.3)


def half(a, b):
    """신의 왼쪽 (x < 계단 금) 은 공허"""
    def f(q):
        ca, ga = a(q); cb, gb = b(q); st = -2 + np.where(q.Y % 6 < 3, 0, -2) + np.where(q.Y % 9 < 2, 2, 0); m = q.X < st; e = (np.abs(q.X - st) < 0.75); c = np.where(m[..., None], cb, ca); c = np.where(e[..., None], hx("#c9a2ff"), c); return c, np.where(e, 1.0, np.where(m, gb, ga))
    return f


def sunplate(q, A):
    c, g = mat(A, 90, line=False)(q)
    if q.face in ("front", "back"):
        d = np.abs(q.x - (q.w - 1) / 2) + np.abs(q.y - 4.5); c = np.where((q.edge == 0)[..., None], hx(T["gold"][1]), c); c = np.where(((d <= 3.6) & (d > 2.1))[..., None], hx(T["gold"][1]), c); c = np.where((d <= 1.6)[..., None], hx("#1f1845"), c)
    return c, g


if __name__ == "__main__": build(False, "chunky"); build(True, "chunky2")
