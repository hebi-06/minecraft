"""발드르 2판: 몸 · 팔 · 다리 · 망토 · 가지 · 칼"""
from baldr import *
from art import _h3


def crack_x(y):
    """깨진 금의 x (모델): 얼굴 → 목 → 가슴 (심장 자리에서 크게 벌어짐) → 허리 → 왼 골반"""
    ys = [40, 90, 120, 140, 148, 156, 164, 171, 178, 184, 190, 196, 202, 208, 214, 260]
    xs = [-16, -12, -13, -7, -10, -5, -8.5, -3.5, -6, 1.5, -1.5, -7, -3.5, -6, -4, -3]
    return np.interp(y, ys, xs)


def split(paint, seed=0, lum=0.06, rim=0.62, shift=0.0):
    """금 너머 (모델 x 가 작은 쪽) 는 별하늘, 금 가장자리는 금빛"""
    def f(q):
        out = paint(q)
        if out is None: return None
        col, gl = out if isinstance(out, tuple) else (out, np.zeros((q.h, q.w))); col = np.array(np.broadcast_to(col, (q.h, q.w, np.shape(col)[-1]))); a = col[..., 3] if col.shape[-1] == 4 else np.ones((q.h, q.w))
        d = q.X - crack_x(q.Y) - shift; g = galaxy(q, seed + 21, lum - 0.03 + 0.06 * smooth(0, -12, d), stars=1.2, ramp_=VOID); ee = (q.edge == 0) & (q.w > 3) & (q.h > 3) & (q.face not in ("top", "bottom")); g = np.where(ee[..., None], g * 0.55 + hx("#c9abff") * 0.45, g)
        c = np.where((d < 0)[..., None], g, col[..., :3]); c = np.where(((d >= rim) & (d < rim + 1.1))[..., None], c * 0.7, c); c = np.where((np.abs(d) < rim)[..., None], LIGHT, c)
        return rgba(c, a), np.where(d < rim, 1.0, gl)
    return f


VOID = ["#04030c", "#0a0822", "#170f44", "#35208a", "#7448dc", "#cdb0ff", "#ffffff"]
LINING = ["#060716", "#0b0d2a", "#121646", "#1c2468", "#333f9c", "#7d8be0", "#e8ecff"]


def void_(seed=0, lum=0.02, rim=0.5, **k):
    """별하늘 살: 짙은 바탕 · 모서리에 밝은 보랏빛 윤곽"""
    def f(q):
        e = (q.edge == 0) & (q.w > 3) & (q.h > 3) & (q.face not in ("top", "bottom")); e2 = (q.edge == 1) & (q.w > 6) & (q.h > 6)
        c = galaxy(q, seed + 21, lum + DIRV[q.face] * 0.3 + 0.10 * e2 + 0.06 * (0.5 - q.v), stars=1.2, ramp_=VOID, **k); return np.where(e[..., None], c * (1 - rim) + hx("#c9abff") * rim, c), np.ones((q.h, q.w))
    return f


white = lambda base=0.70, **k: solid(WHITE, base, **k)
navy = lambda base=0.46, **k: solid(NAVY, base, rim=0.10, **k)
gold = lambda base=0.62, **k: solid(GOLD, base, steps=8, **k)


def cut_tip(paint, tip, power=1.2, notch=0.0):
    """아래 tip 칸을 뾰족하게 잘라냄 (앞 · 뒤 면), 옆면은 그만큼 짧게"""
    def f(q):
        out = paint(q)
        if out is None: return None
        col, gl = out if isinstance(out, tuple) else (out, np.zeros((q.h, q.w))); col = np.array(np.broadcast_to(col, (q.h, q.w, np.shape(col)[-1]))); a = col[..., 3] if col.shape[-1] == 4 else np.ones((q.h, q.w))
        e = (q.h - 1 - q.y) / max(1, tip * q.h / q.size[1]); u = np.abs(q.u - 0.5) * 2
        if q.face in ("front", "back"): a = np.where((e < 1) & (u > e ** power + 0.5 / q.w), 0, a)
        elif q.face in ("left", "right"): a = np.where(e < 0.92, 0, a)
        elif q.face == "bottom": return None
        return rgba(col[..., :3], a), gl
    return f


def star_emb(q, col, gl, x0, y0, r, c="#ffe2a0", thin=0.3, glow=0.0):
    """수놓은 네 갈래 별 (모델 x · y)"""
    m = np.clip(star4(q.X - x0, q.Y - y0, r, thin), 0, 1) > 0.04; col[..., :3] = np.where(m[..., None], hx(c), col[..., :3]); return col, np.where(m, np.maximum(gl, glow), gl)


def torso(M):
    M.bone("body", None, [0, 150, 0]); M.bone("chest", "body", [0, 162, 0], [-2, 0, 0])
    sp = lambda paint, k: split(paint, k)
    # 골반 · 허리 (좁음) · 가슴 (위로 넓어짐) · 어깨
    M.box("body", [-12.5, 138, -8], [25, 12, 15.5], sp(navy(0.42), 3)); M.box("body", [-13.5, 149, -9.4], [27, 5, 18], sp(trim(navy(0.5), "tb", 1), 4))
    for y0, y1, w, d in ((153, 163, 23, 14), (162, 172, 25, 15), (171, 181, 29, 16.5), (180, 191, 33, 18), (190, 200, 36, 18)):
        M.box("chest", [-w / 2, y0, -d / 2], [w, y1 - y0, d], sp(lambda q: ramp(WHITE, shade(q, 0.66, rim=0.0, grad=0.06), 9), 5))
    M.box("chest", [-16, 199, -7.5], [32, 4.6, 14], sp(white(0.74, rim=0.05), 7)); M.box("chest", [-5, 200, -5], [10, 16, 10], split(solid(SKIN, 0.52, rim=0.05), 8, shift=2))
    # 앞: 가운데 남색 속옷 (V 자로 열림) · 금 선을 두른 긴 옷깃 둘
    def inner(q):
        u = np.abs(q.X); w = 1.5 + np.clip(q.Y - 168, 0, 40) * 0.27; c = ramp(NAVY, shade(q, 0.44, rim=0), 9); c = np.where((np.abs(u) < 0.8)[..., None], ramp(GOLD, 0.66 + 0 * u), c); c = np.where(((q.Y * 0.5 % 4 < 0.6) & (q.Y < 196))[..., None], c * 1.25 + 0.03, c); return rgba(c, (u < w + 0.6).astype(float)), np.zeros_like(u)
    M.box("chest", [-11, 153, -10.1], [22, 49, 1.4], sp(inner, 9), only=("front",))
    for sg in (1, -1):
        M.box("chest", [sg * 9.2 - 3.6, 168, -12.2], [7.2, 36, 2.4], sp(cut_tip(trim(white(0.80), "tblr", 1), 7), 10), r=[0, sg * 6, -sg * 15], p=[sg * 9.2, 186, -11]); M.box("chest", [sg * 7.6 - 2.2, 151.5, -9.8], [4.4, 19, 2.2], sp(trim(white(0.76), "lr", 1), 11), r=[0, 0, sg * 9], p=[sg * 7.6, 161, -9])
        # 높이 선 깃 (안은 남색)
        M.box("chest", [sg * 9.2 - 1.1, 200, -9.5], [2.2, 20, 17], sp(trim(lambda q, sg=sg: (navy(0.5) if (q.face == "left") == (sg > 0) and q.face in ("left", "right") else white(0.80))(q), "tblr", 1), 16), r=[0, sg * 12, -sg * 20], p=[sg * 9.2, 201, 0])
    M.box("chest", [-9, 200, 5.4], [18, 16, 2.2], sp(trim(white(0.72), "tblr", 1), 17), r=[-16, 0, 0], p=[0, 201, 6])
    # 등판의 금 선
    M.box("chest", [-14, 176, 8.6], [28, 24, 1.4], sp(trim(white(0.70), "tblr", 1), 13))
    # 왼쪽 깃 · 소매는 조각나 떠 있음
    M.bone("shards", "chest", [-24, 196, -6])
    for i, (x, y, z, w, h, r) in enumerate(((-22, 211, -9, 7, 11, (0, 20, 32)), (-31, 204, -12, 9, 13, (10, -24, 58)), (-37, 216, -2, 6, 8, (0, 30, 12)), (-29, 187, -15, 8, 11, (0, 10, -24)), (-45, 207, -6, 5, 7, (20, 0, 70)), (-24, 170, -13, 6, 9, (0, -14, 18)), (-43, 192, -9, 5, 6, (0, 0, 40)), (-36, 176, -12, 4, 5, (0, 20, 65)))):
        M.box("shards", [x - w / 2, y - h / 2, z - 0.9], [w, h, 1.8], cut_tip(trim(white(0.82), "tblr", 1), h * 0.55), r=list(r), p=[x, y, z], den=2)


def heart(M):
    """꿰뚫린 심장: 금빛 별 모양으로 터진 틈 + 흰 겨우살이 가지"""
    M.bone("heart", "chest", [-1, 186, -13]); c = (-1, 186)
    def burst(dx, dy):
        r, a = np.hypot(dx, dy), np.arctan2(dy, dx); f = 0.55 + 0.45 * fbm(np.cos(a) * 4, np.sin(a) * 4, r * 0.05, 3, 3); g = np.exp(-(r / (7.5 * f + 2)) ** 1.3) + np.clip(star4(dx, dy, 21, 0.13) * 1.4, 0, 1) + np.clip(star4(dx * .7071 - dy * .7071, dx * .7071 + dy * .7071, 12, 0.18), 0, 1)
        g = np.clip(g, 0, 1); return ramp(["#b0561c", "#f29a34", "#ffd680", "#fff6d8", "#ffffff"], g * 1.05), np.clip(g * 1.25 - 0.05, 0, 1), np.ones_like(g)
    M.box("heart", [c[0] - 22, c[1] - 22, -16.4], [44, 44, 0.6], lambda q: ss(q, burst, 2), only=("front", "back"), blend=True, den=1.5)
    def bark(q, t, last):
        v = shade(q, 0.74, rim=0.06) - 0.12 * (_h3(np.floor(q.u * 3), np.floor(q.Y / 3), 0 * q.u, 5) > 0.7); col = ramp(["#6a5f96", "#a7a0cf", "#dedaf2", "#fbf8ff", "#ffffff"], v, 8); w = np.exp(-((t - 0.52) / 0.10) ** 2); m = (np.abs(q.u - 0.5 - 0.22 * np.sin(t * 40)) < 0.16) & (w > 0.25)
        return np.where(m[..., None], hx("#ffd880"), col * (1 - 0.35 * w[..., None]) + hx("#ffe9b8") * 0.35 * w[..., None]), np.where(m, 1.0, 0.35 * w)
    M.bone("branch", "chest", [-1, 186, -13])
    M.strand("branch", [(-31, 160, -62), (-21, 168, -42), (-11, 177, -26), (-1, 186, -12), (9, 194, 12), (17, 201, 30), (25, 211, 46)], [1.4, 2.8, 3.6, 4.0, 3.6, 2.6, 1.0], [1.4, 2.8, 3.6, 4.0, 3.6, 2.6, 1.0], bark, n=16, normal=(0, 1, 0.3))
    tw = [((-23.5, 166, -47), (-31, 171, -49), (-38, 169, -55)), ((-16, 172.6, -33), (-16, 164, -39), (-22, 157, -44)), ((-27, 163, -53), (-27, 155, -58), (-33, 149, -63)), ((-8, 180, -21), (-13, 186, -29), (-21, 187, -34)), ((17, 201, 30), (25, 200, 36), (33, 205, 42)), ((12, 197, 18), (11, 206, 26), (15, 215, 32))]
    for i, pts in enumerate(tw):
        M.strand("branch", pts, [2.6, 1.9, 0.9], [2.4, 1.8, 0.9], lambda q, t, last: bark(q, t * 0.3, last), n=5, normal=(0, 0.2, -1)); x, y, z = pts[-1]
        M.box("branch", [x - 1.8, y - 1.8, z - 1.8], [3.6, 3.6, 3.6], lambda q: (ramp(["#ffbf58", "#ffe9a8", "#ffffff"], 0.55 + DIRV[q.face] + 0.3 * (0.5 - q.v)), np.ones((q.h, q.w))), r=[20, 45, 0], p=[x, y, z])


def arms(M):
    # ---- 오른팔: 흰 소매 · 어깨의 칼날 깃 셋 · 종 모양 소맷부리 (안은 별하늘) · 남색 장갑
    M.bone("rightArm", "chest", [20, 199, 0], [6, 0, 24]); M.box("rightArm", [14.5, 164, -6], [12, 38, 12], white(0.66)); M.box("rightArm", [13.5, 190, -7.5], [15, 14, 15], trim(white(0.76), "tblr", 1)); M.box("rightArm", [15.5, 203, -5.5], [11, 2.4, 11], gold(0.7)); M.box("rightArm", [14, 176, -6.6], [13, 2.4, 13.2], gold(0.64))
    for ang, L, w, z, o in ((14, 50, 13, 1, 5), (-12, 41, 11.5, -1.6, 4), (-40, 30, 10, -4, 3)):
        a = math.radians(ang); R = rz(a - math.pi / 2) @ ry(math.radians(-16)); m = np.array([23 + math.cos(a) * (L / 2 + o), 198 + math.sin(a) * (L / 2 + o), z]); blade(M, "rightArm", m, L, w, 2.2, R, r=WHITE, er=GOLD, ew=2.1, core="#ffdf9a", glow=0.9, slit=0.1, waist=0.42, base=0.5)
    M.bone("rightFore", "rightArm", [20.5, 165, 0], [-26, 0, 8]); M.box("rightFore", [15.5, 140, -5.5], [10.5, 27, 11], navy(0.5))
    def bell(q):
        col = ramp(WHITE, shade(q, 0.74, rim=0.05) + 0.06 * np.sin(q.lx * 0.9 + q.lz * 0.9), 9); gl = np.zeros((q.h, q.w)); yy = q.Y
        for y0 in (147.5, 145.3): col = np.where((np.abs(yy - y0) < 0.55)[..., None], ramp(GOLD, 0.70 + 0 * yy), col)
        cx = q.lx - q.size[0] / 2 if q.face in ("front", "back") else q.lz - q.size[2] / 2; m = np.clip(star4(cx, yy - 138.5, 6.2, 0.36), 0, 1) > 0.03; col = np.where(m[..., None], ramp(GOLD, 0.78 + 0 * yy), col); return col, np.where(m, 0.5, gl)
    for y0, y1, w, d in ((154, 168, 14, 14), (143, 155, 18, 17), (131, 144, 23, 21)):
        last = y0 == 131
        M.box("rightFore", [20.5 - w / 2, y0, -d / 2 + 1], [w, y1 - y0, d], (trim(bell, "b" if last else "", 2) if last else bell), only=("right", "left", "front", "back", "top") if not last else ("right", "left", "front", "back"))
        M.box("rightFore", [20.5 - w / 2 + 0.7, y0, -d / 2 + 1.7], [w - 1.4, y1 - y0, d - 1.4], lambda q: galaxy_in(q), only=("right", "left", "front", "back")) if last else None
    M.bone("rightHand", "rightFore", [20.5, 140, 0]); M.box("rightHand", [16.5, 127, -5], [8, 13, 9.5], navy(0.56)); M.box("rightHand", [16, 137, -5.6], [9, 2, 10.8], gold(0.66))
    for i in range(4): M.box("rightHand", [15.4, 124.6 - (i == 3) * -0.8, -5.2 + i * 2.5], [4.4, 7, 2.2], navy(0.62)); 
    M.box("rightHand", [22.4, 125.5, -5.4], [3, 7.5, 3], navy(0.6))
    # ---- 왼팔: 별하늘 팔 (길고 굵음) · 빛 금 · 긴 손톱
    M.bone("leftArm", "chest", [-20, 198, 0], [-8, 0, -34])
    def vein(seed):
        def f(q):
            c, g = void_(seed, 0.07)(q); h = 0.5 + 0.34 * np.sin(q.Y * 0.16 + seed + (q.face in ("left", "right")) * 2) + 0.05 * np.sin(q.Y * 0.9); m = np.abs(q.u - h) < 0.55 / q.w; return np.where(m[..., None], hx("#fff3d2"), c), g
        return f
    M.box("leftArm", [-27, 186, -7], [14, 16, 14], vein(1)); M.box("leftArm", [-26, 158, -6], [12, 30, 12], vein(2))
    M.bone("leftFore", "leftArm", [-20, 158, 0], [-38, 0, 6]); M.box("leftFore", [-26.5, 132, -6.5], [13, 28, 13], vein(3)); M.box("leftFore", [-28, 112, -8], [16, 22, 16], vein(4))
    for i, (y, w) in enumerate(((150, 15), (136, 17), (120, 19.5))): M.box("leftFore", [-20 - w / 2, y, -w / 2], [w, 1.6, w], lambda q: (ramp(["#9a6cff", "#e9d8ff", "#ffffff"], 0.6 + DIRV[q.face]), np.ones((q.h, q.w))))
    M.bone("leftHand", "leftFore", [-20, 112, 0], [-8, 0, 6]); M.box("leftHand", [-28.5, 97, -7.5], [16, 16, 14], vein(5))
    for i, (x, sp, L) in enumerate(((-27, -12, 34), (-22.6, -4, 39), (-18.2, 5, 38), (-14, 14, 32))):
        M.bone(f"claw{i}", "leftHand", [x, 98, -3]); a = math.radians(sp)
        M.strand(f"claw{i}", [(x, 99, -3), (x + math.sin(a) * L * .35, 99 - L * .38, -9), (x + math.sin(a) * L * .8, 99 - L * .74, -7), (x + math.sin(a) * L, 99 - L, 1)], [5, 4.6, 3.4, 1.0], [5, 4.6, 3.2, 1.0], claw, n=7)
    M.strand("leftHand", [(-12.5, 107, -3), (-5, 101, -9), (-3.5, 90, -13), (-7, 80, -14)], [5, 4.6, 3.2, 1], [5, 4.4, 3, 1], claw, n=6, normal=(1, 0, -1))


def claw(q, t, last):
    c = galaxy(q, 21, 0.06 + DIRV[q.face] * 0.25, stars=1); m = smooth(0.42, 0.95, t); c = c * (1 - m[..., None]) + ramp(["#8a5cff", "#d6bcff", "#ffffff"], 0.35 + 0.65 * smooth(0.5, 1, t) + DIRV[q.face] * .5) * m[..., None]
    return np.where(((q.x == 0) & (q.w > 2))[..., None], c * 0.6 + hx("#e9dcff") * 0.4, c), np.ones_like(t)


def galaxy_in(q): return galaxy(q, 51, 0.16, stars=1.5), np.ones((q.h, q.w))


def coat(M):
    """예복 자락: 앞 좌우 · 옆 · 뒤 꼬리 (겉은 흰색 → 아래로 남색 · 금 선 · 별 수, 안은 별하늘)"""
    M.bone("skirtR", "body", [10, 150, -4]); M.bone("skirtL", "body", [-10, 150, -4]); M.bone("skirtB", "body", [0, 150, 8])
    PK = dict(only=("front", "back", "left", "right"), last_only=("front", "back"))
    def panel(seed, void=False, y0=150, y1=52):
        def f(q, t, last):
            inside = q.face == ("back" if seed < 20 else "front"); 
            if void: c, g = galaxy(q, 51 + seed, 0.10 + 0.14 * t, stars=1.6), np.ones((q.h, q.w))
            elif inside: c, g = galaxy_in(q)
            else:
                v = 0.74 + DIRV[q.face] * 0.6 + 0.10 * np.sin(q.u * 9 + seed) * (0.3 + 0.7 * t) - 0.06 * t; c = ramp(WHITE, v, 9); m = smooth(0.50, 1.02, t); n = ramp(NAVY, v * 0.72 - 0.06, 9); c = c * (1 - m[..., None]) + n * m[..., None]; g = np.zeros((q.h, q.w))
            e = np.minimum(q.x, q.w - 1 - q.x)
            if q.face in ("front", "back"):
                gm = (e < 1.5) | ((np.abs(e - 3) < 0.6) & (t > 0.1)); c = np.where(gm[..., None], ramp(GOLD, 0.72 + 0.10 * np.sin(t * 9)), c); g = np.where(gm, 0.25, g)
            elif not void: c = ramp(GOLD, np.full((q.h, q.w), 0.6)); g = g * 0
            a = np.ones((q.h, q.w))
            if last and q.face in ("front", "back"):
                tip = np.clip((q.v - 0.25) / 0.75, 0, 1); lim = 1 - tip ** 1.3; u = np.abs(q.u - 0.5) * 2; a = (u <= lim).astype(float); ed = (lim - u) < 3.2 / q.w; c = np.where((ed & (a > 0))[..., None], ramp(GOLD, np.full(a.shape, 0.78)), c)
            elif last and q.face in ("left", "right"): a = (q.v < 0.3).astype(float)
            return rgba(c, a), g
        return f
    # 앞: 오른쪽은 온전, 왼쪽은 별하늘로 찢김
    M.strand("skirtR", [(10, 153, -9), (13, 128, -15), (18, 98, -18), (25, 66, -17)], [14, 17, 19, 17], 1.6, panel(1), **PK, n=7); M.strand("skirtR", [(16, 153, -2), (22, 126, -5), (29, 96, -6), (38, 62, -4)], [15, 18, 20, 18], 1.6, panel(2), **PK, n=7, normal=(0.9, 0, -0.45))
    M.strand("skirtL", [(-11, 153, -9), (-15, 130, -15), (-20, 106, -19), (-28, 82, -20)], [13, 15, 15, 10], 1.6, panel(3, True), **PK, n=6); M.strand("skirtL", [(-16, 153, -2), (-23, 128, -5), (-31, 102, -7), (-42, 74, -6)], [14, 17, 17, 11], 1.6, panel(4, True), **PK, n=6, normal=(-0.9, 0, -0.45))
    M.strand("skirtB", [(8, 153, 8), (11, 122, 16), (16, 84, 24), (24, 40, 30)], [17, 20, 22, 19], 1.6, panel(21), **PK, n=9, normal=(0.15, 0, -1)); M.strand("skirtB", [(-8, 153, 8), (-12, 122, 16), (-18, 86, 24), (-28, 46, 30)], [17, 20, 22, 17], 1.6, panel(22, True), **PK, n=9, normal=(-0.15, 0, -1))
    # 허리띠의 일식 버클
    def buckle(dx, dy):
        r = np.hypot(dx, dy); c = np.where((r < 4)[..., None], hx("#0a0620"), ramp(GOLD, 0.66 + 0.25 * (dy / 6))); c = np.where((np.abs(r - 4.2) < 0.5)[..., None], hx("#fff6da"), c); s = star4(dx, dy, 9.5, 0.34) > 0.02; return np.where((s & (r > 4.6))[..., None], hx("#ffe2a0"), c), ((r < 6.6) | s).astype(float), (np.abs(r - 4.2) < 0.5).astype(float)
    M.box("body", [-10, 141.5, -12.6], [20, 20, 1.6], lambda q: ss(q, buckle, 3), only=("front", "back"), den=2); M.box("body", [-5, 146.5, -12.2], [10, 10, 2.6], gold(0.5), only=("left", "right", "top", "bottom"))


def legs(M):
    boot = lambda q: trim(white(0.72), "t", 2)(q)
    M.bone("rightLeg", "body", [7.5, 143, 0], [2, 0, -2]); M.box("rightLeg", [1.5, 98, -6.5], [12, 46, 12.5], navy(0.42)); M.box("rightLeg", [1, 92, -7.2], [13, 26, 13.8], trim(white(0.72), "t", 2)); M.box("rightLeg", [5.8, 96, -8.4], [3.4, 20, 2], gold(0.68))
    M.bone("rightShin", "rightLeg", [7.5, 96, 0], [5, 0, 0]); M.box("rightShin", [2, 52, -6], [11, 46, 11.5], white(0.70)); M.box("rightShin", [1.5, 66, -6.8], [12, 2.2, 13], gold(0.66)); M.box("rightShin", [1.5, 50, -6.6], [12, 2.4, 12.6], gold(0.66))
    M.box("rightShin", [3.2, 88, -10.5], [8.6, 8.6, 4], gold(0.64), r=[0, 0, 45], p=[7.5, 92.3, -8]); M.box("rightShin", [5.2, 90, -11], [4.6, 4.6, 1.2], lambda q: (np.broadcast_to(LIGHT, (q.h, q.w, 3)), np.ones((q.h, q.w))), r=[0, 0, 45], p=[7.5, 92.3, -10.4]); blade(M, "rightShin", np.array([7.5, 77, -8.4]), 24, 5, 1.8, rz(math.pi) @ rx(0), r=GOLD)
    def shoe(q, t, last): return trim(white(0.72), "", 1)(q) if t.mean() < 0.72 else gold(0.68)(q)
    M.bone("rightFoot", "rightShin", [7.5, 52, 0]); M.strand("rightFoot", [(7.5, 53, 0.5), (7.5, 42, -1), (7.5, 30, -7), (7.5, 17, -12)], [11, 10, 7.5, 2], [11, 10.5, 7, 2], shoe, n=7, normal=(0, 0.3, -1)); M.strand("rightFoot", [(7.5, 47, 5), (7.5, 38, 8), (7.5, 27, 8)], [4, 2.6, 1], [4, 2.6, 1], lambda q, t, l: gold(0.64)(q), n=4)
    # 왼다리: 무릎을 굽혀 뒤로 · 발끝으로 갈수록 별하늘
    M.bone("leftLeg", "body", [-7.5, 143, 0], [-24, 0, 4]); M.box("leftLeg", [-13.5, 98, -6.5], [12, 46, 12.5], split(navy(0.42), 31, shift=0)); M.box("leftLeg", [-14, 92, -7.2], [13, 26, 13.8], trim(white(0.72), "t", 2))
    M.bone("leftShin", "leftLeg", [-7.5, 96, 0], [46, 0, 0])
    def fade(y0, y1, paint, seed=33):
        def f(q):
            out = paint(q); c, g = out if isinstance(out, tuple) else (out, np.zeros((q.h, q.w))); c = np.array(c)[..., :3]; d = q.Y - (y0 + y1) / 2 - 4 * np.sin(q.X * 0.9 + q.Z * 0.7) - 2 * np.sin(q.X * 2.1); c = np.where((d < 0)[..., None], galaxy(q, seed, 0.12, stars=1.4), c); c = np.where((np.abs(d) < 0.8)[..., None], LIGHT, c); return c, np.where(d < 0.8, 1.0, g)
        return f
    M.box("leftShin", [-13, 52, -6], [11, 46, 11.5], fade(72, 92, white(0.70))); M.box("leftShin", [-11.8, 88, -10.5], [8.6, 8.6, 4], gold(0.64), r=[0, 0, 45], p=[-7.5, 92.3, -8]); M.box("leftShin", [-9.8, 90, -11], [4.6, 4.6, 1.2], lambda q: (np.broadcast_to(LIGHT, (q.h, q.w, 3)), np.ones((q.h, q.w))), r=[0, 0, 45], p=[-7.5, 92.3, -10.4])
    M.bone("leftFoot", "leftShin", [-7.5, 52, 0]); M.strand("leftFoot", [(-7.5, 53, 0.5), (-7.5, 42, -1), (-7.5, 30, -7), (-7.5, 17, -12)], [11, 10, 7.5, 2], [11, 10.5, 7, 2], lambda q, t, l: claw(q, t * 0.8, l), n=7, normal=(0, 0.3, -1))


def cape(M):
    """망토: 어깨에서 넓게 퍼지는 다섯 폭 — 겉 (뒤) 은 흰색에서 깊은 별하늘로, 안 (앞) 은 밝은 성운"""
    M.bone("capeA", "chest", [0, 204, 9]); M.bone("capeB", "capeA", [0, 142, 20]); M.bone("capeC", "capeB", [0, 82, 34])
    cols = [(-21, (-40, 158, 22), (-66, 104, 40), (-104, 56, 42), (13, 26, 34, 26)), (-10.5, (-19, 152, 26), (-34, 92, 48), (-64, 24, 60), (13, 24, 32, 30)), (0, (0, 150, 27), (-3, 88, 50), (-18, 2, 66), (13, 22, 30, 32)), (10.5, (17, 150, 25), (26, 88, 46), (26, 6, 60), (13, 22, 28, 28)), (21, (34, 152, 20), (50, 96, 34), (62, 32, 44), (13, 22, 27, 20))]
    SKY = ["#0a0826", "#171046", "#2f2080", "#5b3cc4", "#9a78f2", "#dcc8ff", "#ffffff"]
    for i, (x0, p1, p2, p3, ws) in enumerate(cols):
        def paint(q, t, last, i=i):
            n = np.zeros((q.h, q.w)); fold = 0.10 * np.sin(q.u * 8.5 + i * 1.7) + 0.05 * np.sin(q.u * 17 + i)
            if q.face == "back":     # 겉
                c = ramp(WHITE, 0.74 + fold - 0.10 * t, 9); m = smooth(0.22, 0.66, t + fold * 0.5); g = galaxy(q, 61, 0.02 + 0.22 * t + fold * 0.6, stars=1.8, ramp_=SKY); c = c * (1 - m[..., None]) + g * m[..., None]; gl = smooth(0.34, 0.7, t)
                # 별자리 선과 별
                for (ax, ay), (bx, by) in LINES:
                    d, k = seg(q.X, q.Y, ax, ay, bx, by); c = np.where((d < 0.5)[..., None], hx("#bfa6ff"), c); gl = np.where(d < 0.5, 0.9, gl)
                for (sx, sy), r in STARS: s_ = np.clip(star4(q.X - sx, q.Y - sy, r, 0.26) * 2, 0, 1); c = c * (1 - s_[..., None]) + s_[..., None]; gl = np.maximum(gl, s_)
            elif q.face == "front": m = smooth(0.62, 1.0, t); c = galaxy(q, 71, 0.03 + fold * 0.8 - 0.05 * (1 - t), stars=1.3, ramp_=LINING) * (1 - m[..., None]) + galaxy(q, 61, 0.14 + fold * 0.6, stars=1.6) * m[..., None]; gl = n + 0.75
            else: c = ramp(GOLD, n + 0.62); gl = n
            e = q.x if (i == 0) == (q.face == "back") else q.w - 1 - q.x
            if i in (0, 4) and q.face in ("front", "back"): gm = (e < 2) | (np.abs(e - 4) < 0.6); c = np.where(gm[..., None], ramp(GOLD, 0.72 + 0.12 * np.sin(t * 11)), c); gl = np.where(gm, 0.3, gl)
            a = n + 1
            if t.max() > 0.80 and q.face in ("front", "back"):   # 아래 끝: 길게 갈라지며 네모난 조각으로 흩어짐
                k = smooth(0.80, 1.0, t); col_ = np.floor((q.X + 200) / 3.0); thr = _h3(col_, 0 * col_, 0 * col_, 9) * 0.75 + _h3(col_, np.floor(q.Y / 3.0), 0 * col_, 10) * 0.34; a = (k < thr + 0.05).astype(float)
            elif t.max() > 0.84: a = n
            return rgba(c, a), gl
        M.strand("capeA", [(x0, 205, 10), p1, p2, p3], list(ws), 1.2, paint, n=12, normal=(x0 * 0.012, 0, -1), bones=lambda t: "capeA" if t < 0.33 else "capeB" if t < 0.66 else "capeC", over=0.3, only=("front", "back", "left", "right"), last_only=("front", "back"))


STARS = [((-30, 128), 9), ((-8, 112), 13), ((18, 126), 8), ((34, 104), 10), ((8, 84), 9), ((-22, 78), 11), ((-48, 62), 9), ((-4, 52), 12), ((28, 58), 9), ((52, 66), 8), ((12, 30), 9), ((-30, 32), 10)]
LINES = [(STARS[a][0], STARS[b][0]) for a, b in ((0, 1), (1, 2), (2, 3), (1, 4), (4, 7), (1, 5), (5, 6), (4, 8), (8, 9), (7, 10), (5, 11))]
def seg(X, Y, ax, ay, bx, by):
    L = (bx - ax) ** 2 + (by - ay) ** 2; k = np.clip(((X - ax) * (bx - ax) + (Y - ay) * (by - ay)) / L, 0, 1); return np.hypot(X - ax - k * (bx - ax), Y - ay - k * (by - ay)), k


def sword(M, hand=(18.5, 128, 0)):
    """일식의 대검: 짧은 자루 · 넓은 날 (속은 별하늘, 밝은 금 테) · 코등이는 깨진 해 고리 · 끝 조각은 떨어져 떠 있음"""
    x, y, z = hand; d = unit([0.60, -0.72, -0.34]); nz = unit(np.cross(np.cross(d, [0.25, 0.1, -1]), d)); Rw = np.column_stack([np.cross(-d, -nz), -d, -nz]); M.bone("sword", "rightHand", list(hand), M.aim("rightHand", Rw))
    M.box("sword", [x - 1.8, y - 8, z - 1.8], [3.6, 26, 3.6], navy(0.5)); [M.box("sword", [x - 2.3, yy, z - 2.3], [4.6, 1.6, 4.6], gold(0.7)) for yy in (y - 7, y + 2, y + 11)]; blade(M, "sword", np.array([x, y + 24, z]), 15, 7, 3, np.eye(3), r=GOLD)
    def guard(dx, dy):
        r, a = np.hypot(dx, dy), np.degrees(np.arctan2(dy, dx)) % 360; on = ~((a > 228) & (a < 312)); wd = 1.0 + 2.2 * np.clip(np.sin(np.radians(a + 0)) * 0.5 + 0.5, 0, 1); ring = np.clip(wd - np.abs(r - 17 - wd * 0.3), 0, 1) * on; inn = np.clip(0.8 - np.abs(r - 12.4), 0, 1) * on; disc = (r < 7.5).astype(float)
        c = np.where((r < 7.5)[..., None], hx("#0a0522"), ramp(GOLD, 0.68 + 0.02 * dy)); c = np.where(((np.abs(r - 7.4) < 0.9) | (inn > 0.3))[..., None], hx("#fff4cc"), c); s = np.clip(star4(dx, dy, 24, 0.10) * 1.6, 0, 1) * (r > 7.5); return np.where((s > 0.3)[..., None], hx("#ffe6ac"), c), np.clip(ring + inn + disc + s, 0, 1), ((np.abs(r - 7.4) < 0.9) | (inn > 0.3)).astype(float)
    M.box("sword", [x - 25, y - 39, z - 1.5], [50, 50, 3], lambda q: ss(q, guard, 3), only=("front", "back"), den=2); M.box("sword", [x - 4.4, y - 18.4, z - 2.6], [8.8, 8.8, 5.2], lambda q: (np.broadcast_to(hx("#0a0522"), (q.h, q.w, 3)) if q.face in ("front", "back") else ramp(GOLD, shade(q, 0.6), 8)), r=[0, 0, 45], p=[x, y - 14, z])
    # 날: 세 조각 (사이 틈에 빛)
    def bl(y_top, L, w0, w1, pts, seed):
        def f(q):
            t = q.v; half = np.interp(t, [p[0] for p in pts], [p[1] for p in pts]); u = np.abs(q.u - 0.5) * 2; a = (u <= half).astype(float); px = 2 / q.w; e = (half - u) / px
            c = galaxy(q, 81, 0.10 + 0.16 * (1 - u), stars=1.6); g = np.ones_like(u); c = np.where((e < 5.2)[..., None], ramp(WHITE, 0.80 + 0.14 * (q.u < 0.5) - 0.02 * e), c); g = np.where(e < 5.2, 0.2, g); c = np.where(((e >= 5.2) & (e < 6.6))[..., None], ramp(GOLD, 0.72 + 0 * u), c); c = np.where((e < 1.2)[..., None], 1.0, c); g = np.where((e < 1.2) | ((e >= 5.2) & (e < 6.6)), 0.9, g)
            m = np.abs(q.u - 0.5) < 0.045; c = np.where(m[..., None], hx("#fff6dc"), c); g = np.where(m, 1.0, g); return rgba(c, a), g
        M.box("sword", [x - w0 / 2, y_top - L, z - 1.1], [w0, L, 2.2], f, only=("front", "back"), den=2); M.box("sword", [x - w0 * 0.3, y_top - L * 0.94, z - 2], [w0 * 0.6, L * 0.86, 4], lambda q: galaxy(q, 81, 0.12, stars=1.2) if q.face in ("front", "back") else ramp(WHITE, shade(q, 0.6), 8), only=("left", "right"))
    bl(y - 26, 74, 23, 0, [(0, 0.62), (0.1, 0.9), (0.2, 1.0), (0.32, 0.86), (0.9, 0.80), (0.93, 0.8), (1.0, 0.62)], 1); bl(y - 102, 26, 19, 0, [(0, 0.66), (0.08, 0.96), (0.9, 0.9), (1.0, 0.66)], 2); bl(y - 130, 34, 17, 0, [(0, 0.7), (0.06, 1.0), (0.25, 0.9), (1.0, 0.0)], 3)


def build(name="baldr", ao=True):
    M = Model(); torso(M); k0 = len(M.cubes); head(M); M.grow(k0, 1.18, (0, 213, 0)); halo(M, "chest", (0, 222), 30); heart(M); arms(M); coat(M); legs(M); cape(M); sword(M)
    if ao: M.ao()
    return M, M.save("/tmp/bd/v2", name)


if __name__ == "__main__": build(ao="noao" not in sys.argv)
