#!/usr/bin/env python3
"""2차 직업 무기 스킨의 바탕 (2026-12-29) — tools/weapon_job_skins.py 가 씀.

칸 판 · 상자 묶기 · 모델 · 손 자세는 레바테인 5판의 것 (tools/weapon_laevateinn.py — 한 칸 = 디자인 1 = 그림 한 칸) 을 그대로 쓰고, 여기에는
직업마다 다른 색 · 재질 · 모양 도우미만 있다.

좌표 (weapon_laevateinn 과 같음): 손 = 원점 · 무기 끝 +y · 베는 날 -z · 두께 x. 칸 = (y 줄, z 칸), 두께만 디자인 길이.
"""
import math

import numpy as np

import weapon_laevateinn as L
from weapon_laevateinn import FRAMES, XS, Mat, _hx, _rgba, _steps, band, cell_hash, main_part, raster, spans  # noqa: F401 (다시 내보냄)

TAU = 2 * math.pi


def lv(a, lo, hi):
    """0 ~ 1 → lo ~ hi 단"""
    return int(round(lo + (hi - lo) * min(1.0, max(0.0, a))))


# ------------------------------------------------------------ 재질


def metal(name, *cols, emit=0, base=2, deep=True):
    """식은 쇠 · 금 · 뼈: 다섯 단 (어두움 → 밝음), 이웃이 빈 쪽으로 명암"""
    return L.ramp(name, _hx(*cols), emit, base, deep)


def grad(name, n, *cols, emit=0, sheen=0, edge=True):
    """그라데이션 판: n 단 (칸마다 aux = 단)"""
    return L.graded(name, _steps(n, *cols), emit, sheen, edge)


def flow(name, *cols, emit=15, lam=16.0, down=False, noise=0.3, lo=1.0, hi=None, salt=0):
    """흐르는 빛 (끝 쪽으로 · down 이면 손잡이 쪽으로). aux = 밝기 덤"""
    c0 = _hx(*cols)
    top = len(c0) - 1 if hi is None else hi

    def fn(c):
        s = -1.0 if down else 1.0
        w = 0.5 + 0.5 * np.sin(TAU * (s * c.frame / FRAMES - c.uy / lam + 0.11 * c.uz / lam))
        k = cell_hash(c.y, c.z, salt + 5)
        v = lo + (top - lo) * np.clip(w * (1 - noise) + k * noise, 0, 1) + c.aux
        idx = np.rint(v).astype(np.int64) - (0 if c.flat else 1)
        return _rgba(c0[np.clip(idx, 0, len(c0) - 1)])

    return Mat(name, fn, emit, anim=True)


def pulse(name, *cols, emit=15, lo=1.0, hi=None, beat=False, amp=1.0):
    """제자리에서 숨 쉬는 빛 (aux = 박자 어긋남 0 ~ 11 장). beat = 심장처럼 두 번 뛰고 쉼"""
    c0 = _hx(*cols)
    top = len(c0) - 1 if hi is None else hi

    def fn(c):
        f = (c.frame + c.aux) % FRAMES
        if beat:
            w = np.exp(-((f - 2.0) ** 2) / 1.2) + 0.75 * np.exp(-((f - 5.0) ** 2) / 1.2)
            w = np.clip(w, 0, 1)
        else:
            w = 0.5 + 0.5 * np.sin(TAU * f / FRAMES)
        idx = np.rint(lo + (top - lo) * w * amp).astype(np.int64) + (0 if c.flat else -1)
        return _rgba(c0[np.clip(idx, 0, len(c0) - 1)])

    return Mat(name, fn, emit, anim=True)


def night(name, sky, stars, emit=6, alpha=None, rate=0.09, salt=0):
    """밤하늘 판: 바탕 그라데이션 (aux = 단) 에 제자리에서 반짝이는 별 칸"""
    s0, t0 = _steps(12, *sky), _hx(*stars)

    def fn(c):
        rgb = s0[np.clip(c.aux, 0, 11)].copy()
        h = cell_hash(c.y, c.z, salt + 71)
        ph = cell_hash(c.y, c.z, salt + 72)
        on = h < rate
        w = 0.5 + 0.5 * np.sin(TAU * (c.frame / FRAMES + ph))
        rgb[on] = t0[np.clip(np.rint(w[on] * (len(t0) - 1)).astype(int), 0, len(t0) - 1)]
        return _rgba(rgb, 255.0 if alpha is None else alpha)

    return Mat(name, fn, emit, alpha=alpha is not None, anim=True)


def glass(name, n, *cols, emit=8, a0=150, a1=235, sheen=2):
    """비치는 얼음 · 거울 (aux = 단 — 높을수록 밝고 덜 비침). 윤이 비스듬히 지나감"""
    c0 = _steps(n, *cols)

    def fn(c):
        idx = c.aux + (sheen * L._sheen(c, 4) if sheen else 0) + (c.relief() if c.flat else L.FACE_STEP[c.face])
        idx = np.clip(idx, 0, n - 1)
        out = _rgba(c0[idx])
        out[:, 3] = a0 + (a1 - a0) * idx / (n - 1.0)
        return out

    return Mat(name, fn, emit, alpha=True, anim=bool(sheen))


def gem_mat(*cols, beat=False, still=False):
    """돌린 상자의 재질 — 깎은 보석: 짙은 테 · 빛 받는 위 두 면과 그늘진 아래 두 면 · 가운데 넓은 면 · 작은 흰 점. 맥동은 한 단만
    (2026-12-29 게임 화면: 안쪽이 모두 흰빛이면 햇빛 아래에서 텅 빈 네모로 보였음)"""
    c0 = _steps(9, *cols)

    def fn(ctx):
        f = ctx.frame
        if still:
            k = 0.0
        elif beat:
            k = 2.0 * min(1.0, math.exp(-((f - 2.0) ** 2) / 1.2) + 0.75 * math.exp(-((f - 5.0) ** 2) / 1.2)) - 1.0
        else:
            k = math.sin(TAU * f / FRAMES)
        up = 1 if k > 0.25 else -1 if k < -0.6 else 0
        if ctx.face not in ("west", "east"):  # 두께 면: 위를 보는 둘은 밝고 아래 둘은 어둡게, 양 모서리는 테
            base = {"up": 3, "north": 4, "south": 1, "down": 2}[ctx.face]
            rim = (ctx.ii == 0) | (ctx.ii == ctx.tw - 1)
            return _rgba(c0[np.clip(np.where(rim & (ctx.tw > 2), base - 1, base) + up, 0, 8)])
        u, w = 2 * ctx.Q[:, 2] - 1, 2 * ctx.Q[:, 1] - 1  # 상자 안 자리 (+z · +y — 돌리면 -z 는 위 앞, +y 는 위 뒤)
        au, aw = np.abs(u), np.abs(w)
        facet = np.where(aw >= au, np.where(w > 0, 1, 3), np.where(u < 0, 0, 2))
        ring = np.minimum(np.minimum(ctx.ii, ctx.tw - 1 - ctx.ii), np.minimum(ctx.jj, ctx.th - 1 - ctx.jj))
        idx = np.array([5, 4, 1, 2])[facet] + up
        idx = np.where(ring == 0, np.array([3, 2, 0, 1])[facet], idx)
        n = min(ctx.tw, ctx.th)
        table = np.maximum(au, aw) < (0.46 if n >= 6 else 0.6)
        idx = np.where(table, 4 + up, idx)
        # 흰 점 = 가운데 면의 위 모서리 (+y · -z), 맞은편에는 옅은 점
        glint = np.abs(u + 0.24) + np.abs(w - 0.24)
        far = np.abs(u - 0.3) + np.abs(w + 0.3)
        idx = np.where(glint <= glint.min() + 1e-6, 8, idx)
        if n >= 6:
            idx = np.where((glint > glint.min() + 1e-6) & (glint < 2.6 / n) & table, 7, idx)
            idx = np.where(far <= far.min() + 1e-6, 6, idx)
        return _rgba(c0[np.clip(idx, 0, 8)])

    return fn


def line_mat(*cols, lam=9.0):
    """활시위처럼 가는 줄: 끝에서 끝으로 흐르는 빛"""
    c0 = _hx(*cols)

    def fn(ctx):
        k = 0.5 + 0.5 * np.sin(TAU * (ctx.frame / FRAMES - ctx.P[:, 1] / lam))
        return _rgba(c0[np.clip(np.rint(k * (len(c0) - 1)).astype(int), 0, len(c0) - 1)])

    return fn


# ------------------------------------------------------------ 모양


def gem(d, y, z, r, t, mat, x=0.0, emit=15, name="gem", dens=2.0):
    """(y, z) 평면에서 45° 돌린 네모 보석 (꼭짓점까지 r · 두께 2t)"""
    s = r / math.sqrt(2)
    d.box(x - t, x + t, y - s, y + s, z - s, z + s, mat, emit, rot=("x", 45.0, (x, y, z)), name=name, D=dens)


def mirror(art):
    """오른쪽 반 (첫 글자 = 가운데에서 바로 오른쪽 칸) → 좌우 대칭 그림"""
    w = max(len(r) for r in art)
    return [r.ljust(w, ".")[::-1] + r.ljust(w, ".") for r in art]


def stamp2(v, y_top, art, legend):
    """가운데 (z = 0) 맞춤 대칭 그림: art = 오른쪽 반"""
    full = mirror(art)
    v.stamp(y_top, -len(full[0]) // 2, full, legend)


def cells_of(v):
    """찬 칸 {(y, z)}"""
    ys, zs = np.nonzero((v.m > 0).any(axis=0))
    return set(zip((ys - L.OY).tolist(), (zs - L.OZ).tolist()))


def edge_dist(cells, limit=30):
    """칸마다 가장자리에서 몇 칸째 (0 = 가장자리)"""
    S = set(cells)
    near = ((1, 0), (-1, 0), (0, 1), (0, -1))
    dist = {c: 0 for c in S if any((c[0] + dy, c[1] + dz) not in S for dy, dz in near)}
    todo = list(dist)
    i = 0
    while i < len(todo):
        c = todo[i]
        i += 1
        if dist[c] >= limit:
            continue
        for dy, dz in near:
            n = (c[0] + dy, c[1] + dz)
            if n in S and n not in dist:
                dist[n] = dist[c] + 1
                todo.append(n)
    return dist


def plate(v, cells, spec, **kw):
    """판: 칸마다 spec(y, z, 가장자리에서 몇 칸째) → (재질, 두께 반, 단) 또는 None"""
    dist = edge_dist(cells)
    for (y, z), k in sorted(dist.items()):
        s = spec(y, z, k)
        if s is not None:
            v.put(y, z, s[1], s[0], s[2] if len(s) > 2 else 0, **kw)
    return dist


def blade2(v, rows, core, body, rim, n_body=12, n_rim=6, ts=1.0, core_w=1, glow=(0, 2), zc=0):
    """양날: rows = [(y, 반폭)] — 가운데 빛 (core) core_w 칸 · 판 (body) · 날 (rim). 끝 · 날 쪽으로 밝아짐"""
    y0, y1 = rows[0][0], rows[-1][0]
    for y, h in rows:
        g = (y - y0) / max(1, y1 - y0)
        for side in (-1, 1):
            for i in range(h):
                z = zc + (i if side > 0 else -1 - i)
                j = h - 1 - i
                if h == 1:
                    v.put(y, z, ts - 0.5, rim, n_rim - 1)
                elif j == 0:
                    v.put(y, z, 0.25, rim, lv(g, n_rim // 2, n_rim - 1))
                elif i < core_w and h > core_w + 1:
                    v.put(y, z, ts - 0.375, core, lv(g, *glow))
                else:
                    a = 1.0 - (j - 1) / max(1, h - core_w - 2)
                    v.put(y, z, ts - 0.5 if j == 1 else ts - 0.125 * (1 if i > core_w else 0), body, lv(0.45 * g + 0.55 * a, 1, n_body - 1))


def aura(v, cells, mat, t=0.125, only=None, level=None):
    """둘레 한 칸의 비치는 빛 테 (cells 의 바깥 이웃 칸)"""
    S = set(cells)
    done = set()
    for (y, z) in sorted(S):
        for dy, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            c = (y + dy, z + dz)
            if c in S or c in done or v.has(*c) or (only and not only(*c)):
                continue
            done.add(c)
            v.put(c[0], c[1], t, mat, level(*c) if level else 0)
    return done


def ring_xz(v, y, r_out, r_in, mat, aux=0, zc=0.0, h=1, broken=None):
    """누운 고리 (x-z 평면 · 높이 h 줄): 칸 (z) 마다 두께 구간"""
    n = int(math.ceil(r_out))
    for z in range(-n, n):
        w = abs(z + 0.5 - zc)
        if w >= r_out:
            continue
        xo = math.sqrt(max(0.0, r_out ** 2 - w ** 2))
        xi = math.sqrt(max(0.0, r_in ** 2 - w ** 2)) if w < r_in else 0.0
        if broken and broken(z):
            continue
        a = aux(z) if callable(aux) else aux
        for yy in range(y, y + h):
            if xi > 0.0:
                v.put(yy, z, 0, mat, a, x0=xi, x1=max(xi + 0.5, xo))
                v.put(yy, z, 0, mat, a, x0=-max(xi + 0.5, xo), x1=-xi)
            else:
                v.put(yy, z, 0, mat, a, x0=-xo, x1=xo)


def ring_xy(v, yc, r_out, r_in, mat, aux=0, z0=-1, z1=1):
    """세운 고리 (x-y 평면 · 칸 z0 ≤ z < z1): 줄 (y) 마다 두께 구간"""
    n = int(math.ceil(r_out))
    for i in range(-n, n):
        w = abs(i + 0.5)
        if w >= r_out:
            continue
        xo = math.sqrt(max(0.0, r_out ** 2 - w ** 2))
        xi = math.sqrt(max(0.0, r_in ** 2 - w ** 2)) if w < r_in else 0.0
        a = aux(i) if callable(aux) else aux
        for z in range(z0, z1):
            if xi > 0.0:
                v.put(yc + i, z, 0, mat, a, x0=xi, x1=max(xi + 0.5, xo))
                v.put(yc + i, z, 0, mat, a, x0=-max(xi + 0.5, xo), x1=-xi)
            else:
                v.put(yc + i, z, 0, mat, a, x0=-xo, x1=xo)


def ring_yz(v, yc, zc, r_out, r_in, spec):
    """옆에서 보이는 고리 (y-z 평면): spec(각 (라디안 — 0 = 끝 쪽 · +z 로), 반지름 비율, y, z) → (재질, 두께 반, 단) 또는 None"""
    n = int(math.ceil(r_out)) + 1
    out = []
    for i in range(-n, n):
        for j in range(-n, n):
            dy, dz = i + 0.5, j + 0.5
            r = math.hypot(dy, dz)
            if not (r_in <= r < r_out):
                continue
            s = spec(math.atan2(dz, dy), (r - r_in) / max(1e-6, r_out - r_in), yc + i, zc + j)
            if s is None:
                continue
            v.put(yc + i, zc + j, s[1], s[0], s[2] if len(s) > 2 else 0)
            out.append((yc + i, zc + j))
    return out


def grip(v, y0, y1, leather, cord, cap, t=0.75, every=3, n=0):
    """손잡이 (두 칸 폭): 가죽 + every 줄마다 끈 · 위아래 고리"""
    for y in range(y0, y1):
        if (y - y0) % every == every - 1:
            v.rect(y, y + 1, -1, 1, t, cord, n)
        else:
            v.rect(y, y + 1, -1, 1, t, leather)
    for y in (y0, y1 - 1):
        v.rect(y, y + 1, -2, 2, t + 0.25, cap)


def haft(v, y0, y1, wood, cap, rings=(), wrap=None, cord=None, n=0, t=1.0):
    """긴 자루 (두 칸 폭)"""
    v.rect(y0, y1, -1, 1, t, wood)
    if wrap:
        for y in range(wrap[0], wrap[1]):
            if (y - wrap[0]) % 3 == 2:
                v.rect(y, y + 1, -1, 1, t, cord, n)
    for y in rings:
        v.rect(y, y + 1, -2, 2, t + 0.25, cap)


def chain(v, y_top, cz, links, iron, hot=None, broken=True):
    """늘어진 사슬 (앞에서 본 고리 · 옆에서 본 고리가 번갈아). broken 이면 끝이 끊겨 hot 으로 빛남 → 바로 아래 줄"""
    y = y_top
    for i in range(links):
        last = broken and i == links - 1
        if i % 2 == 0:
            v.stamp(y, cz - 1, ["III", "I.I", "I.I", "I.." if last else "III"], {"I": (iron, 0.25)})
            if last and hot:
                v.put(y - 3, cz - 1, 0.25, hot, 1)
        else:
            v.rect(y - 3, y + 1, cz, cz + 1, 0.75, iron)
            if last and hot:
                v.put(y - 3, cz, 0.75, hot, 1)
        y -= 3
    return y - 1


def spike_y(v, y, n, mat_of, up=True, half=1, t=0.75):
    """위 (아래) 로 뾰족: 두 칸 폭 n 줄 — mat_of(비율) → (재질, 단)"""
    for i in range(n):
        yy = y + i if up else y - 1 - i
        m, a = mat_of((i + 1) / n)
        w = half if i < n - 1 or half == 1 else 1
        v.rect(yy, yy + 1, -w, w, max(0.25, t * (1 - i / (n + 0.5))), m, a)


def line_cells(p0, p1):
    """칸과 칸을 잇는 곧은 길"""
    (y0, z0), (y1, z1) = p0, p1
    n = max(abs(y1 - y0), abs(z1 - z0), 1)
    return [(int(round(y0 + (y1 - y0) * i / n)), int(round(z0 + (z1 - z0) * i / n))) for i in range(n + 1)]


# ------------------------------------------------------------ 비스듬한 작은 칼 (돌린 상자)


def blade_mat(edge, mid, core=None, spark=False):
    """돌린 상자의 날: 폭을 따라 가장자리 (edge) → 안쪽 (mid) → 가운데 (core). 길이 방향으로 살짝 밝아짐"""
    e0, m0 = _hx(*edge), _hx(*mid)
    c0 = _hx(*core) if core else None

    def fn(ctx):
        tall = ctx.th >= ctx.tw
        across, n = (ctx.ii, ctx.tw) if tall else (ctx.jj, ctx.th)
        along = (1.0 - ctx.jj / max(1, ctx.th - 1)) if tall else (1.0 - ctx.ii / max(1, ctx.tw - 1) if ctx.face == "west" else ctx.ii / max(1, ctx.tw - 1))
        ring = np.minimum(across, n - 1 - across)
        out = m0[np.clip((along * (len(m0) - 1) + 0.5).astype(int), 0, len(m0) - 1)].copy()
        el = e0[np.clip((along * (len(e0) - 1) + 0.5).astype(int), 0, len(e0) - 1)]
        if n >= 3:
            out = np.where((ring == 0)[:, None], el, out)
        elif n < 3:
            out = np.where((across == 0)[:, None], el, out)
        if c0 is not None and n % 2 == 1 and n >= 3:
            k = 0.5 + 0.5 * np.sin(TAU * (ctx.frame / FRAMES - along))
            mid_on = across == n // 2
            out = np.where(mid_on[:, None], c0[np.clip(np.rint(k * (len(c0) - 1)).astype(int), 0, len(c0) - 1)], out)
        return _rgba(out)

    return fn


def flat_mat(*cols):
    """돌린 상자의 한 색 (면 방향 · 위아래로 몇 단)"""
    c0 = _hx(*cols)

    def fn(ctx):
        base = {"up": 1, "north": 0, "south": -1, "down": -2, "west": 0, "east": 0}[ctx.face]
        g = (1.0 - ctx.jj / max(1, ctx.th - 1)) * (len(c0) - 1)
        return _rgba(c0[np.clip(np.rint(g + 0.5 * base).astype(int), 0, len(c0) - 1)])

    return fn


def mini_sword(d, y, z, ang, base, length, w, t, blade, guard=None, gw=None, emit=10, x=0.0, horiz=False, tip=2):
    """(y, z) 에서 뻗는 작은 칼: +y 쪽 (ang 도 만큼 +z 로 기움 — 자바 x 축 회전), horiz 면 -z 쪽 (ang > 0 이면 끝이 위로).
    base = 원점에서 날 밑동까지, length = 날 길이, w = 폭, t = 두께 반"""
    rot = ("x", float(ang), (x, y, z)) if ang else None

    def put(a0, a1, hw, tt, mat, em, name):
        if horiz:
            d.box(x - tt, x + tt, y - hw, y + hw, z - a1, z - a0, mat, em, rot=rot, name=name)
        else:
            d.box(x - tt, x + tt, y + a0, y + a1, z - hw, z + hw, mat, em, rot=rot, name=name)

    put(base, base + length - tip, w / 2.0, t, blade, emit, "mini")
    for i in range(tip):
        put(base + length - tip + i, base + length - tip + i + 1, max(0.35, w / 2.0 * (1 - (i + 0.6) / (tip + 0.2))), t * 0.8, blade, emit, "mini_tip")
    if guard:
        put(base - 1.0, base, (gw or w + 2) / 2.0, t + 0.2, guard, 4, "mini_guard")


def ray(d, y, z, ang, base, length, w, t, cols, steps=5, emit=14, name="ray", x=0.0):
    """(y, z) 에서 앞 (-z) 으로 뻗는 빛살: 밑이 넓고 끝이 뾰족한 창끝 — 마디마다 좁아지고 밝아짐 (ang > 0 이면 끝이 위로)"""
    c = _steps(steps, *cols)
    rot = ("x", float(ang), (x, y, z)) if ang else None
    for i in range(steps):
        a0, a1 = base + length * i / steps, base + length * (i + 1) / steps
        hw = w / 2.0 * (1.0 - i / float(steps)) + 0.12
        tt = max(0.2, t * (1.0 - 0.6 * i / steps))

        def fn(ctx, i=i):
            low = 1 if ctx.face in ("down", "south") else 0
            return _rgba(np.repeat(c[max(0, i - low)][None, :], ctx.n, axis=0))

        d.box(x - tt, x + tt, y - hw, y + hw, z - a1, z - a0, fn, emit, rot=rot, name=name, static=True)
