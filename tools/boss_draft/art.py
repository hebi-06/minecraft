"""새 레이드 보스 그리기 도구 (2027-01-01 2판 — 사용자 "너무 밤티 남 … 일본 애니메이션이나 서브컬처 게임 …"):
뼈 · 상자 (세 축 자유 회전) · 면마다 그림 (texel 마다 모델 좌표를 알고 칠함 — 상자가 여럿이어도 무늬가 이어짐) → 판 (atlas) · 빛 판 · JSON.
좌표: 앞 = -z, 오른쪽 = +x (보는 사람에게는 왼쪽), y 위. 1px = 0.1블록 (배율 1.6)."""
import json, math, os
import numpy as np
from PIL import Image

FACES = ("right", "front", "left", "back", "top", "bottom")
PL = {"right": (2, 1, 0, -1, -1, 1), "left": (2, 1, 0, 1, -1, -1), "top": (0, 2, 1, 1, 1, 1), "bottom": (0, 2, 1, 1, -1, -1), "back": (0, 1, 2, 1, -1, 1), "front": (0, 1, 2, -1, -1, -1)}


def rx(a): c, s = math.cos(a), math.sin(a); return np.array([[1, 0, 0], [0, c, -s], [0, s, c]], float)
def ry(a): c, s = math.cos(a), math.sin(a); return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]], float)
def rz(a): c, s = math.cos(a), math.sin(a); return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]], float)
def mat_of(r): r = [math.radians(v) for v in r]; return rz(r[2]) @ ry(-r[1]) @ rx(-r[0])


def rot_of(R):
    """행렬 → 캔버스 회전 (rx, ry, rz) 도 (mat_of 의 거꾸로)"""
    b = math.asin(max(-1, min(1, -R[2, 0])))
    if abs(math.cos(b)) > 1e-6:
        a, c = math.atan2(R[2, 1], R[2, 2]), math.atan2(R[1, 0], R[0, 0])
    else:
        a, c = 0.0, math.atan2(-R[0, 1], R[1, 1])
    return [round(math.degrees(v), 3) + 0.0 for v in (-a, -b, c)]


def unit(v): v = np.asarray(v, float); n = np.linalg.norm(v); return v / n if n > 1e-9 else v


class P:
    """면 하나의 칠할 칸들: x · y (칸) · w · h · u · v (0..1) · X Y Z (모델 좌표 — 상자 회전 뒤, 뼈 회전 전) · lx ly lz (상자 안 자리) · n (면 방향)"""
    def __init__(s, face, size, o, R, piv, den):
        ua, va, wa, ud, vd, sg = PL[face]
        pw, ph = size[ua], size[va]
        s.face, s.w, s.h = face, max(1, math.ceil(pw * den - 1e-6)), max(1, math.ceil(ph * den - 1e-6))
        s.y, s.x = np.mgrid[0:s.h, 0:s.w].astype(float)
        s.u, s.v = (s.x + 0.5) / s.w, (s.y + 0.5) / s.h
        ix, iy = (1 - s.u, 1 - s.v) if face in ("top", "bottom") else (s.u, s.v)
        L = [None] * 3
        L[ua], L[va] = (ix - 0.5) * pw * ud, (iy - 0.5) * ph * vd
        L[wa] = np.full_like(ix, size[wa] / 2 * sg)
        c = np.array(o) + np.array(size) / 2
        q = np.stack([L[i] + c[i] for i in range(3)], -1)
        s.lx, s.ly, s.lz = L[0] + size[0] / 2, L[1] + size[1] / 2, L[2] + size[2] / 2
        n = np.zeros(3); n[wa] = sg
        if R is not None:
            q = (q - piv) @ R.T + piv; n = R @ n
        s.X, s.Y, s.Z, s.n, s.size = q[..., 0], q[..., 1], q[..., 2], n, size
        s.ex = np.minimum(s.x, s.w - 1 - s.x); s.ey = np.minimum(s.y, s.h - 1 - s.y)
        s.edge = np.minimum(s.ex, s.ey)


class Model:
    def __init__(s, den=1.0): s.bones, s.cubes, s.den, s.B = [], [], den, {}

    def bone(s, name, parent, pivot, rot=None):
        b = {"name": name, "parent": parent, "pivot": [float(v) for v in pivot], "rot": [float(v) for v in rot] if rot else None}
        s.bones.append(b); s.B[name] = b; return name

    def world(s, name):
        b = s.B[name]; R = mat_of(b["rot"]) if b["rot"] else np.eye(3); return s.world(b["parent"]) @ R if b["parent"] else R

    def aim(s, parent, R):
        """부모 뼈 아래에서 세계 회전 R 이 되는 쉬는 회전"""
        return rot_of(s.world(parent).T @ R)

    def grow(s, start, k, about):
        """start 번째 뒤의 상자들을 about 을 가운데로 k 배 (그림은 그대로)"""
        c0 = np.array(about, float)
        for c in s.cubes[start:]:
            for key in ("o", "p"): c[key] = [float(v) for v in (np.array(c[key]) - c0) * k + c0]
            c["s"] = [float(v) * k for v in c["s"]]
            for f, (a, g, q) in c["faces"].items(): q.X, q.Y, q.Z = ((v - o) * k + o for v, o in zip((q.X, q.Y, q.Z), c0)); q.size = [v * k for v in q.size]

    def box(s, bone, o, size, paint, r=None, p=None, R=None, only=None, blend=False, den=None):
        """상자: paint(P) → (h, w, 4) 0..1 색 · 알파, (h, w) 빛 0..1 (또는 색만). only = 그릴 면만"""
        if R is not None:
            r = rot_of(R)
        R = mat_of(r) if r and any(abs(v) > 1e-6 for v in r) else None
        piv = np.array(p if p is not None else [o[i] + size[i] / 2 for i in range(3)], float)
        faces = {}
        for f in (only or FACES):
            q = P(f, size, o, R, piv, den or s.den)
            out = paint(q)
            if out is None: continue
            col, glow = out if isinstance(out, tuple) else (out, None)
            col = np.clip(np.asarray(col, float), 0, 1)
            if col.ndim == 1: col = np.broadcast_to(col, (q.h, q.w, len(col)))
            if col.shape[-1] == 3: col = np.concatenate([col, np.ones(col.shape[:2] + (1,))], -1)
            glow = np.zeros(col.shape[:2]) if glow is None else np.broadcast_to(np.asarray(glow, float), col.shape[:2])
            if col[..., 3].max() <= 0.02: continue
            faces[f] = (col.copy(), glow.copy(), q)
        if faces:
            s.cubes.append({"bone": bone, "o": [float(v) for v in o], "s": [float(v) for v in size], "r": r if R is not None else None, "p": [float(v) for v in piv], "faces": faces, "blend": blend})

    # ---- 휘는 갈래 (머리칼 · 리본 · 가지): 점들을 지나는 곡선을 마디 상자로. 폭은 up 쪽, 두께는 그 수직
    def strand(s, bone, pts, widths, th, paint, n=6, normal=(0, 0, -1), over=0.35, bones=None, twist=0.0, only=None, last_only=None, den=None):
        pts = np.array(pts, float); C = bez(pts, n + 1); T = len(C) - 1
        for i in range(T):
            a, b = C[i], C[i + 1]; L = np.linalg.norm(b - a); d = (b - a) / L
            nn = unit(np.asarray(normal(i / max(1, T - 1)) if callable(normal) else normal, float)); X = unit(np.cross(d, nn))
            if twist: X = unit(X * math.cos(twist * i / T) + np.cross(d, X) * math.sin(twist * i / T))
            Zv = unit(np.cross(X, -d))   # 상자 y 축 = -d (위 → 아래로 그림 v), x = X, z = Zv
            R = np.column_stack([X, -d, Zv])
            if np.linalg.det(R) < 0: R[:, 0] *= -1
            t0, t1 = i / T, (i + 1) / T
            w = float(np.interp((t0 + t1) / 2, np.linspace(0, 1, len(widths)), widths)); tk = th if np.isscalar(th) else float(np.interp((t0 + t1) / 2, np.linspace(0, 1, len(th)), th))
            LL = L + over * 2; c = (a + b) / 2; o = c - np.array([w, LL, tk]) / 2
            bn = bones(t0) if bones else bone
            s.box(bn, o, [w, LL, tk], lambda q, t0=t0, t1=t1, i=i: paint(q, t0 + (t1 - t0) * (q.v if q.face not in ("top", "bottom") else 0.5 + 0 * q.v), i == T - 1), R=R, p=c, only=(last_only if i == T - 1 and last_only else only), den=den)

    def ao(s, dist=13.0, k=20, power=0.95, tint="#2a1464"):
        """굽기 그늘: 쉬는 자세에서 칸마다 반구로 짧은 빛살 → 막히는 몫만큼 보랏빛으로 어둡게 (빛나는 칸은 그대로)"""
        W = {}
        def bw(n):
            if n in W: return W[n]
            b = s.B[n]; pp = np.array(s.B[b["parent"]]["pivot"]) if b["parent"] else np.zeros(3); R = mat_of(b["rot"]) if b["rot"] else np.eye(3); t = np.array(b["pivot"]) - pp
            if b["parent"]: PR, pt = bw(b["parent"]); R, t = PR @ R, PR @ t + pt
            W[n] = (R, t); return W[n]
        B = []
        for c in s.cubes:
            R, t = bw(c["bone"]); pv = np.array(s.B[c["bone"]]["pivot"]); Rc = mat_of(c["r"]) if c["r"] else np.eye(3); o, z = np.array(c["o"]), np.array(c["s"])
            ctr = Rc @ (o + z / 2 - np.array(c["p"])) + np.array(c["p"]); B.append((R @ (ctr - pv) + t, R @ Rc, z / 2, c["blend"] or len(c["faces"]) <= 2))
        C = np.array([b[0] for b in B]); ext = np.array([np.abs(b[1]) @ b[2] for b in B]); ghost = np.array([b[3] for b in B])
        ii = (np.arange(k) + .5) / k; ph = np.arange(k) * 2.399963; rr = np.sqrt(ii); HEMI = np.stack([rr * np.cos(ph), rr * np.sin(ph), np.sqrt(1 - ii)], 1)
        for ci, c in enumerate(s.cubes):
            if c["blend"]: continue
            R, t = bw(c["bone"]); pv = np.array(s.B[c["bone"]]["pivot"])
            for f, (col, gl, q) in c["faces"].items():
                if gl.min() > 0.9: continue
                pos = (np.stack([q.X, q.Y, q.Z], -1).reshape(-1, 3) - pv) @ R.T + t; n = R @ q.n; lo, hi = pos.min(0) - dist, pos.max(0) + dist
                cand = [j for j in np.where(((C - ext) <= hi).all(1) & ((C + ext) >= lo).all(1))[0] if j != ci and not ghost[j]]
                if not cand: continue
                a = np.array([1., 0, 0]) if abs(n[0]) < .9 else np.array([0, 1., 0]); T1 = unit(np.cross(n, a)); T2 = np.cross(n, T1); D = HEMI @ np.stack([T1, T2, n]); O = pos + n * 0.05
                best = np.full((len(O), k), dist)
                for j in cand:
                    cc, Rb, hb, _ = B[j]; rel = (O - cc) @ Rb; d = D @ Rb; d = np.where(np.abs(d) < 1e-9, 1e-9, d)
                    ta = (-hb[None, None] - rel[:, None]) / d[None]; tb = (hb[None, None] - rel[:, None]) / d[None]; t0 = np.minimum(ta, tb).max(-1); t1 = np.maximum(ta, tb).min(-1)
                    hit = (t1 >= np.maximum(t0, 0)) & (t1 > 0); best = np.where(hit, np.minimum(best, np.maximum(t0, 0)), best)
                occ = np.clip((1 - best / dist).mean(1) * power * 1.6, 0, 0.85).reshape(q.h, q.w); m = (occ * (1 - gl))[..., None]; m = np.round(m * 10) / 10
                col[..., :3] = col[..., :3] * (1 - 0.72 * m) + hx(tint) * 0.20 * m

    # ---- 모으기
    def pack(s, pad=0):
        rects = [(ci, f, c["faces"][f][0].shape[1], c["faces"][f][0].shape[0]) for ci, c in enumerate(s.cubes) for f in c["faces"]]
        # 똑같은 그림은 한 자리
        uniq, key = {}, {}
        for ci, f, w, h in rects:
            col, gl, _ = s.cubes[ci]["faces"][f]
            k = (w, h, (col * 255).astype("uint8").tobytes(), (gl * 255).astype("uint8").tobytes()); key[(ci, f)] = k; uniq.setdefault(k, (w, h))
        items = sorted(uniq.items(), key=lambda kv: (-kv[1][1], -kv[1][0])); best = None
        for tw in (256, 512, 1024, 2048):
            if any(w > tw for _, (w, h) in items): continue
            sky = np.zeros(tw, int); pos = {}
            for k, (w, h) in items:
                m = np.lib.stride_tricks.sliding_window_view(sky, w).max(1); x = int(m.argmin()); y = int(m[x]); pos[k] = (x, y); sky[x:x + w] = y + h
            th = 64
            while th < sky.max(): th *= 2
            if best is None or tw * th < best[0] * best[1]: best = (tw, th, pos, int(sky.max()))
        tw, th, pos, used = best
        col, glow = np.zeros((th, tw, 4)), np.zeros((th, tw, 4))
        out = []
        for ci, c in enumerate(s.cubes):
            uv = {}
            for f, (a, g, _) in c["faces"].items():
                x, y = pos[key[(ci, f)]]; h, w = a.shape[:2]; col[y:y + h, x:x + w] = a; uv[f] = [x, y, w, h]
                gg = a.copy(); gg[..., 3] = a[..., 3] * g; glow[y:y + h, x:x + w] = gg
            out.append({"bone": c["bone"], "o": c["o"], "s": c["s"], "r": c["r"], "p": c["p"], "uv": uv, "blend": c["blend"]})
        return {"tw": tw, "th": th, "used": used, "cubes": out, "bones": s.bones}, col, glow

    def save(s, d, name, scale=1.6):
        J, col, glow = s.pack(); J["scale"] = scale; os.makedirs(d, exist_ok=True)
        json.dump(J, open(f"{d}/{name}.json", "w")); Image.fromarray((col * 255 + 0.5).astype("uint8")).save(f"{d}/{name}.png"); Image.fromarray((glow * 255 + 0.5).astype("uint8")).save(f"{d}/{name}_glow.png")
        print(name, "상자", len(J["cubes"]), "뼈", len(J["bones"]), "판", J["tw"], "x", J["th"], "찬 높이", J["used"])
        return J


def bez(pts, n):
    """점 셋 · 넷은 베지어, 더 많으면 캐트멀-롬"""
    t = np.linspace(0, 1, n)[:, None]
    if len(pts) == 2: return pts[0] * (1 - t) + pts[1] * t
    if len(pts) == 3: return (1 - t) ** 2 * pts[0] + 2 * (1 - t) * t * pts[1] + t ** 2 * pts[2]
    if len(pts) == 4: return (1 - t) ** 3 * pts[0] + 3 * (1 - t) ** 2 * t * pts[1] + 3 * (1 - t) * t ** 2 * pts[2] + t ** 3 * pts[3]
    Q = np.vstack([2 * pts[0] - pts[1], pts, 2 * pts[-1] - pts[-2]]); m = len(pts) - 1; out = []
    for tt in t[:, 0]:
        i = min(m - 1, int(tt * m)); f = tt * m - i; a, b, c, d = Q[i], Q[i + 1], Q[i + 2], Q[i + 3]
        out.append(0.5 * (2 * b + (c - a) * f + (2 * a - 5 * b + 4 * c - d) * f * f + (3 * b - a - 3 * c + d) * f ** 3))
    return np.array(out)


# ------------------------------------------------------------------ 색
def hx(h): h = h.lstrip("#"); return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], float) / 255
def ramp(cols, t, steps=0):
    """색 띠: t 0 (어두움) … 1 (밝음). steps = 계단 수 (셀 그림처럼)"""
    c = np.array([hx(v) if isinstance(v, str) else v for v in cols]); t = np.clip(np.asarray(t, float), 0, 1)
    if steps: t = np.round(t * steps) / steps
    k = t * (len(c) - 1); i = np.minimum(k.astype(int), len(c) - 2); f = (k - i)[..., None]
    return c[i] * (1 - f) + c[i + 1] * f
def mixc(a, b, m): m = np.asarray(m, float); m = m[..., None] if m.ndim and np.asarray(a).ndim > m.ndim or np.asarray(b).ndim == 1 and m.ndim else m; return a * (1 - m) + b * m
def smooth(a, b, x): t = np.clip((x - a) / (b - a + 1e-12), 0, 1); return t * t * (3 - 2 * t)


def _h3(i, j, k, s):
    v = np.sin(i * 12.9898 + j * 78.233 + k * 37.719 + s * 4.581) * 43758.5453; return v - np.floor(v)


def noise3(x, y, z, s=0):
    i, j, k = np.floor(x), np.floor(y), np.floor(z); fx, fy, fz = x - i, y - j, z - k
    fx, fy, fz = (f * f * (3 - 2 * f) for f in (fx, fy, fz)); r = 0
    for a in (0, 1):
        for b in (0, 1):
            for c in (0, 1):
                r = r + _h3(i + a, j + b, k + c, s) * (fx if a else 1 - fx) * (fy if b else 1 - fy) * (fz if c else 1 - fz)
    return r


def fbm(x, y, z, s=0, o=4):
    r, a, t = 0, 0.5, 0
    for i in range(o): r = r + a * noise3(x, y, z, s + i * 7); t += a; a *= 0.5; x, y, z = x * 2.03, y * 2.03, z * 2.03
    return r / t


SPACE = ["#07061a", "#120e38", "#26196a", "#4a2ea6", "#8158e6", "#c9a4ff", "#fbeeff"]


def galaxy(q, seed=0, lum=0.0, scale=1.0, stars=1.0, ramp_=SPACE):
    """별하늘 (모델 좌표로 이어짐): 짙은 남색 → 보라 성운 + 흰 별. lum = 밝기 더하기 (배열도 됨)"""
    x, y, z = q.X * 0.032 / scale, q.Y * 0.032 / scale, q.Z * 0.032 / scale
    w = fbm(x * 1.3 + 5, y * 1.3, z * 1.3, seed + 3, 3)
    n = fbm(x + w * 1.6, y * 0.8 + w * 1.2, z, seed, 4); ridge = 1 - np.abs(fbm(x * 1.7 + 9, y * 1.1 + w, z * 1.7, seed + 11, 4) - 0.5) * 4
    t = 0.08 + (n - 0.34) * 1.05 + np.clip(ridge, 0, 1) * 0.16 + lum
    c = ramp(ramp_, t)
    h = _h3(np.round(q.X), np.round(q.Y), np.round(q.Z), seed + 31)
    c = np.where((h > 1 - 0.011 * stars)[..., None], hx("#ffffff"), c); c = np.where(((h > 1 - 0.03 * stars) & (h <= 1 - 0.011 * stars))[..., None], c * 0.5 + hx("#b9a8ff") * 0.5, c)
    return c


def star4(dx, dy, r, thin=0.16):
    """네 갈래 별 (가운데에서 dx · dy, 반지름 r) 세기 0..1"""
    a, b = np.abs(dx) / r, np.abs(dy) / r
    return np.clip(1 - (a ** 0.55 + b ** 0.55), 0, 1) ** 0.5 if thin is None else np.clip(1 - np.maximum(a + b / thin, 0) , 0, 1) + np.clip(1 - np.maximum(b + a / thin, 0), 0, 1)
