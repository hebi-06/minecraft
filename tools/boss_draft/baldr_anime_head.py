"""발드르 2판 「일식」: 공허에 반쯤 먹힌 빛의 신 — 오른쪽은 흰 예복의 젊은 신, 왼쪽은 별하늘이 들여다보이는 빈 자리. 등 뒤에 개기일식."""
import sys, math
import numpy as np
sys.path.insert(0, "/tmp/bd/v2")
from art import *
from art import _h3
from PIL import Image, ImageDraw

WHITE = ["#4d4788", "#7f7bbd", "#b4b1e2", "#dbd9f4", "#f3f2fd", "#ffffff"]
GOLD = ["#4f2940", "#8a5142", "#c68b4b", "#efc47b", "#ffebb8", "#fffef2"]
NAVY = ["#07061a", "#110e34", "#1c1850", "#2c2878", "#4845a6", "#7f82e0"]
HAIR = ["#4b4593", "#7d78c9", "#b0aeea", "#dadafa", "#f5f5ff", "#ffffff"]
SKIN = ["#a25a70", "#d79c9c", "#f2c6ba", "#fce0d3", "#fff1e8"]
LIGHT = hx("#fff4d0")
DIRV = {"top": 0.20, "front": 0.05, "right": -0.05, "left": -0.07, "back": -0.03, "bottom": -0.34}


def shade(q, base=0.64, grad=0.16, rim=0.16, noise=0.05, seed=0):
    """면 하나의 밝기: 위가 밝고 아래가 어두움 · 윗줄 빛 · 아랫줄 그늘 · 옆줄 그늘 · 옅은 얼룩"""
    v = base + DIRV[q.face] + grad * (0.5 - q.v) + (fbm(q.X * 0.09, q.Y * 0.05, q.Z * 0.09, seed, 3) - 0.5) * noise * 2
    if q.w > 3 and q.h > 3 and q.face not in ("top", "bottom"):
        v = v + np.where(q.y == 0, rim, 0) - np.where(q.y == q.h - 1, rim, 0) - np.where(q.ex == 0, rim * 0.55, 0)
    elif q.face == "top" and q.w > 3 and q.h > 3: v = v + np.where(q.edge == 0, rim * 0.5, 0)
    return v


def solid(r, base=0.64, steps=9, **k): return lambda q: ramp(r, shade(q, base, **k), steps)


def trim(paint, sides="tblr", w=1, tone=0.74, r=GOLD, inset=0, line=True):
    """가장자리에 금 선 (w 칸) + 안쪽 짙은 선 한 줄"""
    def f(q):
        out = paint(q)
        if out is None: return None
        col, gl = out if isinstance(out, tuple) else (out, None); col = np.array(np.broadcast_to(col, (q.h, q.w, np.shape(col)[-1])))
        d = np.full((q.h, q.w), 99.0)
        if "t" in sides: d = np.minimum(d, q.y)
        if "b" in sides: d = np.minimum(d, q.h - 1 - q.y)
        if "l" in sides: d = np.minimum(d, q.x)
        if "r" in sides: d = np.minimum(d, q.w - 1 - q.x)
        m = (d >= inset) & (d < inset + w); g = ramp(r, tone + 0.14 * (0.5 - q.v) * 2 + np.where(d == inset, 0.06, -0.08), 8)
        col[..., :3] = np.where(m[..., None], g, col[..., :3])
        if line: col[..., :3] = np.where((d == inset + w)[..., None], col[..., :3] * 0.72, col[..., :3])
        return (col, gl) if gl is not None else col
    return f


def rgba(c, a): return np.concatenate([np.broadcast_to(c, a.shape + (3,)), a[..., None]], -1)


def ss(q, fn, k=3):
    """칸마다 k × k 로 나눠 셈해 평균 (부드러운 곡선): fn(dx, dy) → (색, 알파, 빛). dx · dy = 상자 가운데에서 (보는 쪽과 상관없이 x = 모델 x)"""
    C = A = G = 0
    sx = -1 if q.face == "front" else 1
    for i in range(k):
        for j in range(k):
            ox, oy = ((i + .5) / k - .5) * q.size[0] / q.w, ((j + .5) / k - .5) * q.size[1] / q.h
            c, a, g = fn(q.lx - q.size[0] / 2 + ox * sx, q.ly - q.size[1] / 2 - oy); C = C + c * a[..., None]; A = A + a; G = G + g * a
    n = k * k; col = C / np.maximum(A, 1e-6)[..., None]
    return rgba(col, A / n), G / np.maximum(A, 1e-6)


# ================================================================= 후광 (일식)
def eclipse(dx, dy, R0=40.0):
    r, a = np.hypot(dx, dy), np.arctan2(dy, dx)          # a: x(+) = 신의 오른쪽
    hot = np.radians(128); da = np.abs((a - hot + np.pi) % (2 * np.pi) - np.pi)   # 다이아몬드 고리가 터지는 쪽 (보는 사람의 오른쪽 위)
    side = 0.5 + 0.5 * np.cos(da)
    fil = fbm(np.cos(a) * 5.5, np.sin(a) * 5.5, r * 0.018, 5, 4); fine = fbm(np.cos(a) * 17, np.sin(a) * 17, r * 0.03, 9, 3)
    d = np.maximum(r - R0, 0)
    I = np.exp(-d / (5 + 9 * side)) * (0.75 + 0.5 * side) + np.clip(fil - 0.44, 0, 1) * 3.4 * np.exp(-d / (11 + 12 * side)) * (0.45 + fine)
    I = np.clip(I, 0, 1.35)
    col = ramp(["#2b1266", "#5a2bb4", "#b06be0", "#ffc27a", "#ffe9b0", "#ffffff"], I * 0.86)
    alpha = np.clip(I * 1.25 - 0.06, 0, 1) * smooth(R0 + 40, R0 + 20, r)
    inside = r < R0
    dcol = ramp(["#030208", "#080516", "#150c38", "#3a1f86"], np.clip((r / R0) ** 7, 0, 1) * 0.9)
    st = _h3(np.floor(dx), np.floor(dy), 0 * dx, 77); dcol = np.where(((st > 0.986) & (r < R0 - 5))[..., None], hx("#8f7de0"), dcol)
    rimm = np.exp(-((r - R0 + 0.6) / (0.9 + 0.9 * side)) ** 2) * (0.55 + 0.6 * side)
    col = np.where(inside[..., None], dcol, col); col = col * (1 - np.clip(rimm, 0, 1))[..., None] + hx("#fffaf0") * np.clip(rimm, 0, 1)[..., None]
    alpha = np.where(inside, 1.0, np.maximum(alpha, np.clip(rimm, 0, 1)))
    hxp, hyp = math.cos(hot) * R0, math.sin(hot) * R0; s = np.clip(star4(dx - hxp, dy - hyp, 30, 0.07) * 1.3, 0, 1) + np.exp(-((dx - hxp) ** 2 + (dy - hyp) ** 2) / 34)
    s = np.clip(s, 0, 1); col = col * (1 - s[..., None]) + hx("#ffffff") * s[..., None]; alpha = np.maximum(alpha, s)
    return col, alpha, np.ones_like(r)


def ring_a(dx, dy, gap=(205, 262)):
    """금 고리: 눈금 · 마름모 마디 · 한쪽이 끊어짐"""
    r, a = np.hypot(dx, dy), np.degrees(np.arctan2(dy, dx)) % 360
    ok = ~((a > gap[0]) & (a < gap[1]))
    m = np.clip(1.9 - np.abs(r - 64), 0, 1); inner = np.clip(0.9 - np.abs(r - 59.6), 0, 1)
    t = np.abs((a + 3) % 6 - 3) * np.pi / 180 * r; tick = np.clip(0.9 - t, 0, 1) * ((r > 66.4) & (r < 69))
    t2 = np.abs((a + 15) % 30 - 15) * np.pi / 180 * r; big = np.clip(1.1 - t2, 0, 1) * ((r > 57) & (r < 74))
    dia = np.clip(4.6 - (t2 * 1.25 + np.abs(r - 64)), 0, 1)
    alpha = np.clip(m + inner * 0.95 + tick + big + dia, 0, 1) * ok
    tone = 0.62 + 0.2 * np.sin(np.radians(a) * 2 + 0.6) + np.where(np.abs(r - 63.4) < 0.6, 0.25, 0) + dia * 0.15 - np.where(r < 62.6, 0.12, 0)
    gl = np.clip(inner + tick, 0, 1)
    return np.where((gl > 0.4)[..., None], LIGHT, ramp(GOLD, tone)), alpha, np.where(gl > 0.4, 1.0, 0.35)


def ring_b(dx, dy):
    """바깥 얇은 고리: 호 셋 + 별 마디"""
    r, a = np.hypot(dx, dy), np.degrees(np.arctan2(dy, dx)) % 360
    on = ((a > 20) & (a < 118)) | ((a > 140) & (a < 196)) | (a > 275)
    m = np.clip(1.0 - np.abs(r - 84), 0, 1) * on + np.clip(0.7 - np.abs(r - 80.6), 0, 1) * (((a > 40) & (a < 100)) | (a > 300))
    s = 0
    for ang, rr in ((20, 9), (118, 7), (69, 12), (140, 7), (196, 8), (275, 8), (330, 11)):
        x0, y0 = math.cos(math.radians(ang)) * 84, math.sin(math.radians(ang)) * 84; s = s + star4(dx - x0, dy - y0, rr, 0.2) + (np.hypot(dx - x0, dy - y0) < 1.7)
    al = np.clip(m + s, 0, 1)
    return np.where((s > 0.3)[..., None], hx("#ffffff"), hx("#d9c4ff")), al, np.ones_like(r)


def blade_shape(v, waist=0.34, base=0.5):
    return np.where(v < waist, base + (1 - base) * smooth(0, waist, v), np.clip((1 - v) / (1 - waist), 0, 1) ** 0.8)


def blade_paint(core="#ffffff", r=GOLD, glow=1.0, slit=0.2, waist=0.3, base=0.45, er=None, ew=1.05):
    """긴 날 (앞 · 뒤 면만): 밑동 가까이가 가장 넓고 끝이 뾰족 · 가운데 빛나는 홈 · 짙은 테 → 밝은 모서리"""
    def f(q):
        u = np.abs(q.u - 0.5) * 2; v = 1 - q.v; half = blade_shape(v, waist, base)
        a = (u <= half).astype(float); k = u / np.maximum(half, 0.03); px = 2.0 / q.w
        edge = (half - u) < px * ew
        col = ramp(r, 0.46 + 0.30 * v + np.where(q.u < 0.5, 0.12, -0.04) - np.where((k > slit) & (k < slit + 2.2 * px / np.maximum(half, 0.05)), 0.22, 0), 9)
        col = np.where(edge[..., None], ramp(er or r, 0.86 + 0 * v), col)
        c = (k < slit) & (v > 0.06) & (v < 0.94)
        return rgba(np.where(c[..., None], hx(core), col), a), np.where(c, glow, np.where(edge, 0.5, 0.0))
    return f


def blade(M, bone, m, L, w, d, R, **k):
    """날 하나 = 잘라낸 앞 · 뒤 판 (두께 d) + 가운데 심 (옆에서도 두께가 보임)"""
    M.box(bone, m - np.array([w, L, d]) / 2, [w, L, d], blade_paint(**k), R=R, p=m, only=("front", "back"), den=2)
    r = k.get("r", GOLD); cc = k.get("core", "#ffffff")
    for u0, u1, kk in ((-0.44, -0.12, 0.62), (-0.14, 0.2, 0.5), (0.18, 0.36, 0.26)):
        h, ww = (u1 - u0) * L, w * kk; o = m + R @ np.array([0, (u0 + u1) / 2 * L, 0])
        M.box(bone, o - np.array([ww, h, d * 1.5]) / 2, [ww, h, d * 1.5], lambda q, r=r, cc=cc: (np.where((np.abs(q.u - .5) < .26)[..., None], hx(cc), ramp(r, shade(q, 0.62), 8)), np.where(np.abs(q.u - .5) < .26, 1.0, 0.0)) if q.face in ("front", "back") else ramp(r, shade(q, 0.52), 8), R=R, p=o)


def halo(M, parent, c, z):
    cx, cy = c
    M.bone("sun", parent, [cx, cy, z]); M.bone("ringA", parent, [cx, cy, z]); M.bone("ringB", parent, [cx, cy, z]); M.bone("rays", parent, [cx, cy, z])
    M.box("sun", [cx - 82, cy - 82, z - 0.5], [164, 164, 1], lambda q: ss(q, eclipse, 2), only=("front", "back"), blend=True)
    M.box("ringA", [cx - 76, cy - 76, z - 3.5], [152, 152, 1], lambda q: ss(q, ring_a, 3), only=("front", "back"), den=1.5)
    M.box("ringB", [cx - 97, cy - 97, z + 3.5], [194, 194, 1], lambda q: ss(q, ring_b, 3), only=("front", "back"), den=1.0)
    # 칼날 햇살: 신의 오른쪽 위로 여섯 (온전), 왼쪽은 부러져 흩어진 조각
    for ang, L, w, r0 in ((90, 62, 10, 70), (66, 34, 7, 72), (44, 50, 9, 71), (22, 30, 6.5, 72), (0, 42, 8, 71), (112, 32, 7, 72)):
        a = math.radians(ang); R = rz(a - math.pi / 2); m = np.array([cx + math.cos(a) * (r0 + L / 2), cy + math.sin(a) * (r0 + L / 2), z - 1.5]); blade(M, "rays", m, L, w, 2, R)
    V = ["#140d36", "#2c1b70", "#5c3cc0", "#9a74ec", "#dcc6ff", "#ffffff"]
    for ang, L, w, r0, tw in ((136, 26, 9, 77, 16), (157, 32, 8.5, 88, -24), (177, 19, 7, 75, 32), (198, 22, 7, 92, -12), (149, 13, 5, 110, 50), (186, 11, 4.5, 113, 20)):
        a = math.radians(ang); R = rz(a - math.pi / 2 + math.radians(tw)) @ rx(0.3 * math.sin(ang)); m = np.array([cx + math.cos(a) * (r0 + L / 2), cy + math.sin(a) * (r0 + L / 2), z - 2.5 - 4 * math.sin(ang * 3)])
        blade(M, "rays", m, L, w, 2, R, core="#e6d2ff", r=V, waist=0.5, base=0.1)


# ================================================================= 얼굴 · 머리
HEAD = (0, 214, 0)
FW, FH, FTOP = 28, 34, 248.0            # 얼굴 판: 폭 28 · 높이 34 (y 248 → 214), 칸 밀도 2


def face_art(S=8):
    """얼굴 그림 (보는 사람 기준 왼쪽 위부터, 단위 1 = 1px) → (68, 56, 3) 색 · 빛"""
    from PIL import ImageFilter
    W, H = FW * 2, FH * 2; K = 2 * S
    img = Image.new("RGB", (FW * K, FH * K)); d = ImageDraw.Draw(img)
    def P_(pts): return [(x * K, y * K) for x, y in pts]
    def crv(pts, n=40): return [tuple(v) for v in bez(np.array(pts, float), n)]
    hexs = lambda c: tuple(int(c[i:i + 2], 16) for i in (1, 3, 5))
    def poly(pts, c): d.polygon(P_(pts), fill=hexs(c))
    def line(pts, w, c): d.line(P_(pts), fill=hexs(c), width=max(1, int(w * K)), joint="curve")
    # 살: 앞머리 그늘 → 밝은 뺨
    for y in range(FH * K):
        t = y / K; c = ramp(SKIN, 0.80 - 0.34 * float(smooth(13, 7, t)) - 0.10 * float(smooth(29, 34, t))); d.line([(0, y), (FW * K, y)], fill=tuple(int(v * 255) for v in c))
    poly([(0, 8), (2.2, 12), (1.6, 22), (4.6, 31), (0, 34)], "#eebfb6")
    # 코 · 입
    poly([(13.9, 22.2), (15.4, 25.0), (13.2, 25.2)], "#e2a59c"); poly([(13.1, 21.6), (13.9, 21.8), (13.6, 24.6), (13.0, 24.4)], "#fff6ef")
    line(crv([(11.8, 28.7), (13.4, 29.1), (16.4, 28.5)]), 0.42, "#a4505e"); line([(13.0, 30.4), (15.0, 30.35)], 0.5, "#e9b0a8")
    # 오른눈 (보는 사람 왼쪽): 반쯤 감은 금빛 눈 · 짙은 속눈썹
    white = crv([(12.3, 19.7), (10.6, 15.8), (5.4, 15.2), (3.2, 17.6)]) + crv([(3.2, 17.6), (5.0, 21.6), (9.6, 22.0), (12.3, 19.7)])
    m = Image.new("L", img.size, 0); ImageDraw.Draw(m).polygon(P_(white), fill=255)
    eye = Image.new("RGB", img.size, hexs("#f7ecf2")); e = ImageDraw.Draw(eye)
    e.rectangle([0, 0, FW * K, 17.2 * K], fill=hexs("#cdb6d4"))
    ix, iy, irx, iry = 7.9, 18.4, 2.7, 3.1
    for j in range(60, 0, -1):
        f = j / 60; e.ellipse([(ix - irx * f) * K, (iy - iry * f) * K, (ix + irx * f) * K, (iy + iry * f) * K], fill=None)
    yy, xx = np.mgrid[0:FH * K, 0:FW * K] / K; rr = np.hypot((xx - ix) / irx, (yy - iy) / iry)
    ea = np.asarray(eye).astype(float) / 255; g = np.clip((yy - (iy - iry)) / (2 * iry), 0, 1)
    ic = ramp(["#5a2410", "#a5480f", "#f08a1c", "#ffc84a", "#fff0a0"], g); ic = np.where((rr > 0.84)[..., None], hx("#54200f"), ic)
    pup = np.clip(star4(xx - ix, (yy - iy), 2.3, 0.34), 0, 1) > 0.02; ic = np.where(((np.hypot((xx - ix) / 0.95, (yy - iy) / 1.5) < 1))[..., None], hx("#3a1408"), ic); ic = np.where((np.hypot((xx - ix) / 0.42, (yy - iy) / 0.8) < 1)[..., None], hx("#fff6c8"), ic)
    ea = np.where((rr < 1)[..., None], ic, ea); eye = Image.fromarray((ea * 255).astype("uint8")); e = ImageDraw.Draw(eye)
    e.ellipse([5.9 * K, 15.9 * K, 7.5 * K, 17.7 * K], fill=(255, 255, 255)); e.ellipse([9.0 * K, 20.0 * K, 9.8 * K, 20.9 * K], fill=(255, 250, 220))
    img.paste(eye, (0, 0), m); d = ImageDraw.Draw(img)
    up = crv([(13.1, 20.2), (10.9, 15.0), (5.2, 13.9), (1.4, 15.6)]); dn = crv([(3.0, 17.8), (5.6, 15.9), (10.2, 16.8), (13.1, 20.2)]); poly(up + dn, "#2b1746")
    poly([(1.6, 15.8), (0.3, 14.4), (3.6, 14.9), (4.4, 16.4)], "#2b1746"); line(crv([(3.2, 17.8), (4.6, 21.3), (8.4, 22.1)]), 0.34, "#8d4b68")
    line(crv([(11.4, 14.4), (8.0, 12.7), (4.0, 13.2)]), 0.26, "#d9a09a"); poly(crv([(13.2, 13.9), (9.4, 10.4), (1.8, 10.6)]) + crv([(1.8, 10.6), (8.8, 11.9), (12.6, 15.2)]), "#7f76c4")
    col = np.asarray(img.resize((W, H), Image.BOX)).astype(float) / 255
    # 왼쪽 (보는 사람 오른쪽) 빈 자리: 깨진 금 너머의 별하늘 · 별로 된 눈
    yy, xx = (np.mgrid[0:H * 3, 0:W * 3] + 0.5) / 6; crack = np.interp(yy, [0, 4, 8, 12, 15.5, 19, 23, 26.5, 30, 34], [15.0, 17.2, 15.2, 18.0, 16.0, 17.6, 19.8, 17.6, 20.4, 18.6]); dd = xx - crack
    class Q_: pass
    q = Q_(); q.X, q.Y, q.Z = xx * 2.2, -yy * 2.2, 0 * xx; sp = galaxy(q, 21, lum=0.02 + 0.10 * smooth(0, 9, dd), stars=0.5)
    ex, ey = 21.6, 18.6; r1 = np.hypot((xx - ex) / 4.5, (yy - ey) / 3.3); glowe = np.exp(-(r1 * 0.95) ** 2); sp = sp * (1 - 0.62 * glowe[..., None]) + hx("#8a5cff") * 0.62 * glowe[..., None]
    lid = (np.abs(r1 - 1) < 0.13) | ((np.abs(r1 - 0.52) < 0.09)); sp = np.where(lid[..., None], hx("#e6d4ff"), sp)
    st = np.clip(star4(xx - ex, yy - ey, 6.6, 0.15) * 2.4, 0, 1); sp = sp * (1 - st[..., None]) + st[..., None]; sp = np.where((np.hypot(xx - ex, yy - ey) < 1.0)[..., None], 1.0, sp)
    gl = (dd > 0.5).astype(float); rimm = (np.abs(dd) <= 0.5); shard = (dd < -0.5) & (dd > -1.3)
    base = np.repeat(np.repeat(col, 3, 0), 3, 1); base = np.where(shard[..., None], base * 0.72 + hx("#6a4a9a") * 0.18, base)
    out = np.where((dd > 0.5)[..., None], sp, base); out = np.where(rimm[..., None], hx("#fff0c0"), out); gl = np.where(rimm, 1.0, gl)
    out = out.reshape(H, 3, W, 3, 3).mean((1, 3)); gl = gl.reshape(H, 3, W, 3).mean((1, 3)); return out, gl


_FACE = None
def face_at(q):
    """얼굴 판에서 이 면의 칸 (앞면 · 모델 x · y 로) — 옆면은 가장자리 색을 이어 씀"""
    global _FACE
    if _FACE is None: _FACE = face_art()
    col, gl = _FACE; cx = np.clip(((FW / 2 - (q.lx - q.size[0] / 2)) * 2).astype(int), 0, FW * 2 - 1); cy = np.clip(((FTOP - q.Y0) * 2).astype(int), 0, FH * 2 - 1)
    return col[cy, cx], gl[cy, cx]


def skin(y0, cut=0):
    def f(q):
        q.Y0 = y0 + q.ly
        if q.face == "front":
            c, g = face_at(q); a = np.ones_like(g)
            if cut: a = np.where((q.h - 1 - q.y) * 1.0 + q.ex < cut, 0.0, 1.0)
            return rgba(c, a), g
        void = q.X < -2.5 - 2.0 * np.sin(q.Y * 0.8) if q.face in ("bottom", "top", "back") else np.full(q.x.shape, q.face == "left")
        return np.where(void[..., None], galaxy(q, 21, 0.04, stars=.5), ramp(SKIN, shade(q, 0.56, rim=0.04), 8)), void.astype(float)
    return f


def hair_paint(q, t, last, tip=0.0, seed=0, ring=(243.5, 2.2), dark=0.0, star_from=9.0):
    """머리칼 한 갈래: 가로로 둥근 밝기 · 세로 결 · 정수리의 윤기 띠 · 끝은 별하늘로 번짐"""
    side = q.face in ("right", "left"); u = q.u
    lane = _h3(np.floor(u * max(2, q.w / 1.6)), seed * 1.0 + 0 * u, 0 * u, 3)
    v = 0.66 + DIRV[q.face] * 0.7 + 0.20 * (1 - (np.abs(u - 0.42) * 2) ** 1.6) - 0.10 + (lane - 0.5) * 0.26 - dark - 0.10 * t - (0.10 if side else 0)
    if ring: v = v + np.exp(-((q.Y - ring[0] - 1.2 * np.sin(q.X * 0.55 + seed)) / ring[1]) ** 2) * 0.42
    col = ramp(HAIR, v, 9); m = smooth(star_from, star_from + 0.34, t + 0.05 * (lane - .5))
    gal = galaxy(q, 41, 0.14 + 0.16 * (1 - np.abs(u - .5) * 2), stars=1.6); col = col * (1 - m[..., None]) + gal * m[..., None]; a = np.ones_like(u)
    if last and q.face in ("front", "back", "right", "left") and tip > 0:
        vv = np.clip((q.v - (1 - tip)) / tip, 0, 1); a = (np.abs(u - 0.5) * 2 <= 1 - vv ** 1.5 * 1.0 + 1e-6).astype(float)
        if side: a = (vv < 0.85).astype(float)
    return rgba(col, a), m


def head(M):
    M.bone("head", "chest", HEAD, [-5, 0, 0])
    def plate(q):
        q.Y0 = 213.4 + q.ly; c, g = face_at(q); x = np.abs(q.lx - 14); y = q.Y0
        half = np.interp(y, [213.4, 214.2, 215.4, 217.4, 220, 224, 230, 240], [2.0, 4.0, 6.0, 8.8, 11.2, 13.0, 14, 14]); a = (x <= half).astype(float); e = (half - x) * 2
        c = np.where(((e < 1.2) & (y < 226))[..., None], c * 0.80 + hx("#8a4468") * 0.10, c); return rgba(c, a), g
    M.box("head", [-14, 213.4, -14.4], [28, 34.6, 1.0], plate, den=2, only=("front",))
    M.box("head", [-13.4, 224, -13.6], [26.8, 24, 26], skin(224)); M.box("head", [-10.6, 218, -13.6], [21.2, 7, 18], skin(218)); M.box("head", [-6, 214.6, -13.6], [12, 4, 13], skin(214.6))
    H = lambda **k: (lambda q, t, last: hair_paint(q, t, last, **k))
    def cap(seed, dark=0.0): return lambda q: hair_paint(q, 0.0, False, seed=seed, dark=dark)
    M.box("head", [-15.5, 236, -11], [31, 17, 28], cap(1)); M.box("head", [-13, 253, -8], [26, 3.4, 22], cap(2)); M.box("head", [-9, 256, -4], [18, 1.6, 14], cap(3)); M.box("head", [-14, 216, 5], [28, 22, 11], cap(4, 0.14)); M.box("head", [-15.6, 226, -5], [31.2, 14, 17], cap(5, 0.05))
    def lock(bone, pts, W, peak=0.45, root=0.55, n=9, normal=(0, 0, -1), seed=0, star_from=9.0, ring=(244, 2.4), dark=0.0, bones=None, power=0.72):
        """머리칼 한 자락: 폭 W 의 얇은 판을 곡선으로 잇고 가장자리를 잘라 날카로운 끝을 만듦 (가운데 밝고 가장자리에 짙은 선)"""
        def f(q, t, last):
            half = np.where(t < peak, root + (1 - root) * smooth(0, peak, t), np.clip((1 - t) / (1 - peak), 0, 1) ** power); u = (q.u - 0.5) * 2; u = -u if q.face == "back" else u; a = (np.abs(u) <= half).astype(float); px = 2.0 / q.w; e = (half - np.abs(u)) / px
            k = u / np.maximum(half, 0.05); lane = _h3(np.floor((k + 1) * 3.2), seed * 1.0 + 0 * u, 0 * u, 3); v = 0.70 + 0.17 * (1 - np.abs(k + 0.25) ** 1.5) + (lane - 0.5) * 0.13 - dark - 0.13 * t - np.where(k > 0.45, 0.13, 0) - (0.12 if q.face == "back" else 0)
            if ring: v = v + np.exp(-((q.Y - ring[0] - 1.6 * np.sin(q.X * 0.5 + seed) - 1.4 * lane) / ring[1]) ** 2) * 0.34
            c = ramp(HAIR, v, 10); m = smooth(star_from, star_from + 0.36, t + 0.04 * (lane - .5)); g = galaxy(q, 41, 0.14 + 0.16 * (1 - np.abs(k)), stars=1.5); c = c * (1 - m[..., None]) + g * m[..., None]
            o = (e < 1.1) & (half > 0.06); c = np.where(o[..., None], c * 0.55 + hx("#6d66c0") * 0.45 * (1 - m[..., None]) + hx("#e2d0ff") * 0.45 * m[..., None], c); return rgba(c, a), m
        M.strand(bone, pts, [W, W], 1.3, f, n=n, normal=normal, only=("front", "back"), den=2, bones=bones, over=0.25)
    nf = lambda bx: (lambda t, bx=bx: (bx * 0.05, 1.1 - 1.1 * min(1, t * 1.6), -1))
    # 앞머리: 가르마 (신의 왼쪽) 에서 오른쪽으로 크게 쓸림 — 눈은 가리지 않음
    for i, (x, y, z, bx, W, pk) in enumerate(((15.5, 217, -14.6, 14, 10, .5), (13.0, 226.5, -17.2, 10.5, 9.5, .5), (9.6, 229.5, -18.0, 7, 9, .5), (3.2, 226, -18.6, 2.5, 8.5, .5), (-0.5, 232, -18.3, -1.5, 7.5, .5), (-7.5, 228.5, -18.2, -6.5, 9, .5), (-12.4, 224, -17.4, -11, 9.5, .5), (-15.5, 214, -14.6, -14.5, 10, .5))):
        lock("head", [(-4, 254.8, -6), (bx, 259, -14), (bx * 1.15, 243, -20.5), (x, y, z)], W, pk, 0.6, seed=10 + i, normal=nf(bx), n=9)
    # 정수리에서 뻗친 가닥
    for i, pts in enumerate(([(-2, 255, -5), (6, 266, -9), (16, 262, -14), (23, 249, -15)], [(-4, 255, -3), (-13, 264, -7), (-20, 259, -10), (-26, 247, -10)], [(2, 256, 3), (12, 264, 4), (21, 257, 2), (27, 244, 0)], [(-4, 256, 4), (-12, 263, 6), (-21, 256, 4), (-28, 243, 3)], [(0, 256, -6), (-1, 268, -14), (4, 268, -22), (9, 260, -25)])):
        lock("head", pts, 7 if i < 4 else 4.5, 0.4, 0.35, seed=40 + i, normal=(0.3 if i in (0, 2) else -0.3, 0.9, -0.5), ring=None, n=8)
    # 옆 · 목덜미의 층진 자락 (바깥으로 뻗침)
    for sg in (1, -1):
        sf = 9 if sg > 0 else 0.5
        for i, (pts, W, nz) in enumerate((([(14.5, 251, -8), (21, 240, -14), (17.5, 224, -15.5), (20.5, 202, -19)], 10, (.7, 0, -1)), ([(15.5, 250, -3), (23, 237, -8), (19, 219, -9), (27, 198, -14)], 11, (1, 0, -.5)), ([(15.5, 248, 4), (24, 234, 1), (21, 215, 1), (32, 198, -4)], 11, (1, 0, -.15)), ([(15, 246, 10), (23, 230, 9), (19, 213, 9), (31, 193, 5)], 11, (1, 0, .2)), ([(12, 244, 15), (18, 226, 17), (14, 208, 16), (24, 190, 14)], 11, (.6, 0, 1)))):
            lock("head", [(sg * x, y - (4 if sg < 0 and j == 3 else 0), z) for j, (x, y, z) in enumerate(pts)], W, 0.42, 0.6, seed=50 + i + (7 if sg < 0 else 0), normal=(sg * nz[0], nz[1], nz[2]), star_from=sf, n=10)
    # 등 뒤로 길게 흐르는 머리 (끝으로 갈수록 별하늘) — 신의 왼쪽으로 흩날림
    M.bone("hairA", "head", [0, 232, 14]); M.bone("hairB", "hairA", [-14, 186, 26])
    for i, (x0, pts, W) in enumerate(((11, [(14, 200, 26), (6, 156, 36), (-8, 108, 46)], 14), (6, [(6, 196, 28), (-10, 148, 42), (-40, 98, 48)], 15), (0, [(-4, 194, 28), (-28, 152, 42), (-68, 122, 44)], 16), (-6, [(-14, 194, 26), (-44, 162, 36), (-92, 148, 34)], 15), (-11, [(-22, 198, 22), (-58, 180, 28), (-108, 182, 20)], 13), (-3, [(-10, 200, 30), (-46, 172, 34), (-84, 186, 34)], 9))):
        lock("hairA", [(x0, 242, 13), *pts], W, 0.35, 0.5, seed=60 + i, star_from=0.34, ring=None, n=15, normal=(-0.2, 0.15, -1), bones=lambda t: "hairA" if t < 0.4 else "hairB", power=0.85)


if __name__ == "__main__":
    M = Model(); M.bone("body", None, [0, 150, 0]); M.bone("chest", "body", [0, 160, 0]); head(M); halo(M, "chest", (0, 226), 30); M.save("/tmp/bd/v2", "head")
