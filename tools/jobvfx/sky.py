"""2026-12-03 하늘 (새 룬 19 의 3묶음 쏘고 던지는 다섯 — 피어싱 애로 · 팰컨 다이브 · 블레이드 팬 · 크레센트 글레이브 · 스카이 보우, 사용자 "이대로 진행해"):
검사의 은빛 달빛 묶음 el_steel (남빛 테 · 하늘빛 몸 · 흰 심 · 청록 끝빛) 에 더하는 그림. 공용 그림 (섬광 · 터짐 · 충격파 · 일섬 · 빛기둥 · 조각 · 불씨) 은
element.py 의 강철 결 그대로, 깃털은 lance.py (feather) 를 강철 빛으로. 여기는 룬 꾸러미 rune.RuneSky · job.SkyArt 가 쓰는 그림 셋:

- falcon (256 · 8칸 — 앞에서 본 빛의 매, 머리 = 그림 위 (+y) · 가슴 = 칸 가운데): 0 날개를 치켜듦 · 1 반쯤 · 2 펼침 · 3 내려침 · 4 올려 접으며 (손목이 먼저) ·
  5 활공 (활짝 · 조금 위로) · 6 급강하 (날개를 뒤로 접어 화살촉 모양) · 7 빛 깃털로 흩어짐. 0 ~ 4 되풀이 = 날갯짓, 서버가 판을 돌려 머리를 나는 쪽으로
- disc (192 · 8칸 되풀이 — 초승달 원반, 칸마다 45° 돎 + 뒤따르는 잔상 둘 · 흐린 회전 고리): 서버가 판도 돌림 (더 빠르게)
- bow (256 · 8칸 — 빛의 활, 활대 = 가로 (좌우) · 활 앞 = 그림 위 (+y) · 시위 = 아래 · 화살 = 위를 봄, 줌통 = (0, 0.22)): 0 줌통에서 빛줄이 그려지기 시작 ·
  1 활대 반 · 2 활대 · 시위 다 그려짐 · 3 반쯤 당김 (빛 화살이 생김) · 4 ~ 5 다 당김 (되풀이 — 촉의 빛이 숨 쉼) · 6 놓음 (시위가 튕겨 앞으로 · 줌통 섬광) ·
  7 흩어짐. 투영한 빛의 활: 겹줄 (흰 심 · 하늘빛 겉) · 활대의 눈금 · 끝의 초승달 장식

  cd tools && python3 -m jobvfx.sky --preview 폴더 [--only falcon,bow]
"""
import math
import sys

import numpy as np

from .base import WHITE, Noise3, bloom, compose, grid, preview, sstep, to_img
from .beast import disk, taper

FALCON_FRAMES = 8
DISC_FRAMES = 8
BOW_FRAMES = 8


def _poly(n, pts, ss=3):
    """grid 좌표 (−1 ~ 1, y 위로) 의 다각형 → 부드러운 가장자리 알파"""
    from PIL import Image, ImageDraw
    N = n * ss
    im = Image.new("L", (N, N), 0)
    pp = [((px + 1) / 2 * N, (1 - py) / 2 * N) for px, py in pts]
    ImageDraw.Draw(im).polygon(pp, fill=255)
    im = im.resize((n, n), Image.BOX)
    return np.asarray(im, float) / 255.0


def _rim(mask, n, px=1.6):
    """덩이 바깥 테 (마스크를 넓힌 것 − 마스크) — 밝은 하늘에서도 모양이 읽히게 짙은 남빛 테"""
    from scipy import ndimage
    grown = ndimage.gaussian_filter(mask, px * n / 256.0)
    return np.clip(grown * 1.8 - mask, 0, 1) * (grown > 0.02)


# ------------------------------------------------------------------ 빛의 매

# 칸마다 (어깨 → 손목 각 · 손목 → 끝 각 (도, 위로 +) · 어깨 → 손목 길이 · 손목 → 끝 길이 · 꼬리 펼침)
FALCON_POSE = [(46, 64, 0.32, 0.44, 1.0), (26, 36, 0.36, 0.48, 1.0), (6, 2, 0.38, 0.52, 1.0), (-22, -40, 0.36, 0.48, 1.0),
               (16, -22, 0.32, 0.44, 0.9), (10, -2, 0.38, 0.54, 1.15), (-48, -84, 0.2, 0.42, 0.55), None]


def _wing(sgn, pose):
    """한쪽 날개 다각형 (앞 가장자리 어깨 → 손목 → 끝, 뒤 가장자리 = 깃 끝 톱니) · 깃 끝 점들"""
    a1, a2, l1, l2 = pose[0], pose[1], pose[2], pose[3]
    sh = (sgn * 0.07, 0.25)
    wr = (sh[0] + sgn * l1 * math.cos(math.radians(a1)), sh[1] + l1 * math.sin(math.radians(a1)))
    tip = (wr[0] + sgn * l2 * math.cos(math.radians(a2)), wr[1] + l2 * math.sin(math.radians(a2)))
    lead = []
    for i in range(9):
        t = i / 8
        # 어깨 → 손목 (조금 불룩) → 끝
        if t <= 0.45:
            u = t / 0.45
            p = (sh[0] + (wr[0] - sh[0]) * u, sh[1] + (wr[1] - sh[1]) * u + 0.03 * math.sin(math.pi * u))
        else:
            u = (t - 0.45) / 0.55
            p = (wr[0] + (tip[0] - wr[0]) * u, wr[1] + (tip[1] - wr[1]) * u + 0.02 * math.sin(math.pi * u))
        lead.append(p)
    # 뒤 가장자리: 앞 가장자리에서 꼬리 쪽 (아래 · 몸 쪽) 으로 깃 너비 (몸 가까이 넓고 끝으로 좁음) — 깃 끝 톱니 열한 개
    trail = []
    tips = []
    nf = 11
    for i in range(nf + 1):
        t = 1 - i / nf
        k = t * 8
        j = min(7, int(k))
        u = k - j
        px = lead[j][0] + (lead[j + 1][0] - lead[j][0]) * u
        py = lead[j][1] + (lead[j + 1][1] - lead[j][1]) * u
        dx, dy = lead[j + 1][0] - lead[j][0], lead[j + 1][1] - lead[j][1]
        L = math.hypot(dx, dy) + 1e-9
        nx, ny = dy / L, -dx / L  # 앞 가장자리의 법선 — 꼬리 밑동 (0, −0.3) 쪽을 보게
        if nx * (0 - px) + ny * (-0.3 - py) < 0:
            nx, ny = -nx, -ny
        chord = (0.06 + 0.26 * (1 - t) ** 0.75) * (0.6 if pose[0] < -30 else 1.0)
        jag = 0.035 * (1 if i % 2 == 0 else -0.4) * (0.4 + t)
        q = (px + nx * (chord + jag), py + ny * (chord + jag))
        trail.append(q)
        if i % 2 == 0 and t > 0.15:
            tips.append(q)
    poly = [sh] + lead + trail + [(sgn * 0.04, 0.08)]
    return poly, tips, tip


def falcon_frame(S, f, n=256, frames=FALCON_FRAMES):
    x, y = grid(n)
    aa = 2.0 / n
    N = Noise3(7100)
    layers = []
    if FALCON_POSE[f] is None:
        # 7: 빛 깃털로 흩어짐 — 가운데 섬광 · 사방으로 날리는 깃 조각 · 옅은 고리
        rng = np.random.default_rng(7177)
        r = np.hypot(x, y)
        flake = np.zeros_like(x)
        for j in range(16):
            a = rng.uniform(0, 2 * math.pi)
            d0 = rng.uniform(0.25, 0.75)
            L = rng.uniform(0.08, 0.16)
            c = (d0 * math.cos(a), d0 * math.sin(a))
            e = (c[0] + L * math.cos(a + 0.6), c[1] + L * math.sin(a + 0.6))
            flake = np.maximum(flake, taper(x, y, [c, e], 0.035, 0.008, aa))
        ring = np.exp(-((r - 0.62) / 0.05) ** 2) * 0.55
        layers += [(S.main(0.55), np.exp(-(r / 0.7) ** 2) * 0.35), (S.main(0.8), ring), (S.main(0.9), flake), (S.accent(0.95), flake * 0.5),
                   (WHITE, np.exp(-(r / 0.16) ** 2))]
        rgb, a = compose(layers, n)
        rgb, a = bloom(rgb, a, n, thresh=0.7, sigma=0.03, gain=0.45)
        return rgb, a * (1 - sstep(0.93, 0.99, np.maximum(np.abs(x), np.abs(y))))
    pose = FALCON_POSE[f]
    wl, tl, tipl = _wing(-1, pose)
    wr_, tr, tipr = _wing(1, pose)
    wings = np.clip(_poly(n, wl) + _poly(n, wr_), 0, 1)
    # 몸 · 머리 · 부리 · 꼬리 (펼친 부채)
    body = disk(x, y, 0, 0.18, 0.095, 0.19, aa)
    head = disk(x, y, 0, 0.41, 0.072, 0.074, aa)
    beak = _poly(n, [(-0.026, 0.46), (0.026, 0.46), (0.0, 0.53)])
    spread = pose[4]
    tail = _poly(n, [(-0.05, 0.04), (0.05, 0.04), (0.15 * spread, -0.27), (0.08 * spread, -0.33), (0.0, -0.3), (-0.08 * spread, -0.33), (-0.15 * spread, -0.27)])
    bird = np.clip(wings + body + head + beak + tail, 0, 1)
    lit = np.clip(0.5 + 0.5 * (y + 0.2), 0, 1)
    # 날개 결: 깃 줄 (어깨에서 바깥으로) · 깃 끝 청록 · 몸 흰 심
    feather_lines = wings * (0.5 + 0.5 * np.sin((np.arctan2(y - 0.25, np.abs(x) - 0.02)) * 26))
    tips = np.zeros_like(x)
    for (px, py) in tl + tr:
        tips = np.maximum(tips, disk(x, y, px, py, 0.05, 0.05, aa))
    tips = tips * wings
    core = np.clip(disk(x, y, 0, 0.18, 0.045, 0.16, aa) + disk(x, y, 0, 0.42, 0.035, 0.04, aa), 0, 1)
    eye = disk(x, y, -0.03, 0.435, 0.012, 0.012, aa) + disk(x, y, 0.03, 0.435, 0.012, 0.012, aa)
    rim = _rim(bird, n, 1.8)
    glow = np.exp(-(np.hypot(x, y - 0.12) / 0.75) ** 2) * 0.28
    shade = np.clip(0.55 + 0.3 * lit + 0.15 * N.fbm(x * 4, y * 4, f * 0.2, 2), 0, 1)
    layers += [(S.main(0.42), glow), (S.main(0.16), rim), (S.main(shade * 0.85), bird), (S.main(0.86), feather_lines * 0.35),
               (S.accent(0.88), tips * 0.85), (WHITE, core * 0.75), (S.main(0.12), np.clip(eye, 0, 1)), (S.accent(0.7), beak * 0.6)]
    if f == 6:
        # 급강하: 등 뒤 (그림 아래) 로 날리는 빛줄 셋
        st = np.zeros_like(x)
        for dx in (-0.12, 0.0, 0.12):
            st = np.maximum(st, taper(x, y, [(dx, -0.2), (dx * 1.4, -0.95)], 0.03, 0.004, aa))
        layers.insert(0, (S.main(0.78), st * 0.7))
    rgb, a = compose(layers, n)
    rgb, a = bloom(rgb, a, n, thresh=0.72, sigma=0.022, gain=0.4)
    return rgb, a * (1 - sstep(0.94, 0.99, np.maximum(np.abs(x), np.abs(y))))


# ------------------------------------------------------------------ 초승달 원반

def _crescent(x, y, rot, R, aa, thick=0.36):
    """반지름 R 원에서 (안쪽으로 치우친) 원을 뺀 초승달 — rot 만큼 돎 (안 원은 +x 쪽으로 치우침)"""
    c, s = math.cos(rot), math.sin(rot)
    u = x * c + y * s
    v = -x * s + y * c
    outer = 1 - sstep(R - aa, R + aa, np.hypot(u, v))
    off = R * thick
    inner = 1 - sstep(R * 0.86 - aa, R * 0.86 + aa, np.hypot(u - off, v))
    m = np.clip(outer - inner, 0, 1)
    blade = m * (1 - sstep(R * 0.86 + 0.01, R * 0.86 + 0.07, np.hypot(u - off, v)))  # 날 (안쪽 가장자리 띠)
    return m, u, v, blade


def disc_frame(S, f, n=192, frames=DISC_FRAMES):
    x, y = grid(n)
    aa = 2.0 / n
    rot = -f / frames * 2 * math.pi
    R = 0.74
    layers = []
    r = np.hypot(x, y)
    # 도는 자취: 바깥 테를 따라 두 뿔 뒤로 끌리는 빛 (돌아가는 쪽의 반대 — 뿔 끝에서 옅어짐)
    th = np.arctan2(y, x)
    trail = np.zeros_like(x)
    for horn in (0.0, math.pi):
        d = np.mod(th - (rot + horn + 0.35) + math.pi, 2 * math.pi) - math.pi  # 뿔 뒤쪽이 + (0 ~ 1.4 라디안)
        trail = np.maximum(trail, np.exp(-((r - R * 0.93) / 0.045) ** 2) * sstep(0.0, 0.1, d) * (1 - sstep(0.2, 1.4, d)))
    layers.append((S.main(0.75), trail * 0.7))
    m, u, v, blade = _crescent(x, y, rot, R, aa)
    # 몸 = 강철 하늘빛 · 바깥 테 흰빛 · 안 날 청록 · 결 (돌아가는 쪽으로 빗금) · 짙은 남빛 테
    rim_out = m * sstep(R - 0.1, R - 0.01, np.hypot(u, v))
    grain = m * (0.5 + 0.5 * np.sin(np.arctan2(v, u) * 18))
    dark = _rim(m, n, 1.5)
    shade = np.clip(0.45 + 0.25 * (u / R) + 0.1 * (v / R), 0.2, 0.8)
    layers += [(S.main(0.16), dark), (S.main(shade), m), (S.main(0.8), grain * 0.3), (WHITE, rim_out * 0.9), (S.accent(0.9), blade * 0.9), (WHITE, blade * 0.35)]
    rgb, a = compose(layers, n)
    rgb, a = bloom(rgb, a, n, thresh=0.72, sigma=0.025, gain=0.45)
    return rgb, a * (1 - sstep(0.94, 0.99, np.maximum(np.abs(x), np.abs(y))))


# ------------------------------------------------------------------ 빛의 활

BOW_GRIP = (0.0, 0.22)
BOW_TIP_X = 0.84


def _limb_pts(sgn, reach=1.0, m=28):
    """활대 한쪽 가운데 줄 (줌통 → 끝, reach = 그려진 몫): 줌통에서 뒤 (아래) 로 휘어 내려가다 끝에서 앞으로 젖혀짐 (리커브)"""
    pts = []
    for i in range(m + 1):
        t = i / m * reach
        xx = sgn * (0.05 + 0.79 * t)
        yy = BOW_GRIP[1] - 0.06 - 0.42 * t ** 1.6 + 0.2 * sstep(0.82, 1.0, t) * (t - 0.82) * 5.5
        pts.append((xx, yy))
    return pts


def _tip(sgn):
    p = _limb_pts(sgn, 1.0)
    return p[-1]


def bow_frame(S, f, n=256, frames=BOW_FRAMES):
    x, y = grid(n)
    aa = 2.0 / n
    reach = [0.3, 0.68, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0][f]
    k = [0.75, 0.9, 1.0, 1.0, 1.0, 1.0, 1.0, 0.45][f]
    draw = [0.0, 0.0, 0.0, 0.5, 1.0, 1.0, -0.12, 0.0][f]  # 시위를 당긴 몫 (− = 놓아 앞으로 튕김)
    layers = []
    limbs = np.zeros_like(x)
    inner = np.zeros_like(x)
    ticks = np.zeros_like(x)
    for sgn in (-1, 1):
        pts = _limb_pts(sgn, reach)
        limbs = np.maximum(limbs, taper(x, y, pts, 0.045, 0.026, aa))
        inner = np.maximum(inner, taper(x, y, pts, 0.016, 0.009, aa))
        # 활대 눈금 (투영 선 — 짧은 가로 줄 다섯)
        for j in range(1, 6):
            t = j / 6
            if t > reach:
                break
            q = _limb_pts(sgn, t, 6)[-1]
            ticks = np.maximum(ticks, taper(x, y, [(q[0], q[1] + 0.05), (q[0], q[1] - 0.05)], 0.008, 0.008, aa))
        if reach >= 1.0:
            # 끝의 초승달 장식
            tp = _tip(sgn)
            moon = np.clip(disk(x, y, tp[0], tp[1] + 0.02, 0.07, 0.07, aa) - disk(x, y, tp[0] + sgn * 0.03, tp[1] + 0.035, 0.06, 0.06, aa), 0, 1)
            limbs = np.maximum(limbs, moon)
    grip = disk(x, y, BOW_GRIP[0], BOW_GRIP[1] - 0.04, 0.06, 0.08, aa)
    gem = disk(x, y, BOW_GRIP[0], BOW_GRIP[1] - 0.03, 0.03, 0.035, aa)
    layers += [(S.main(0.45), np.exp(-(np.hypot(x, y) / 0.85) ** 2) * 0.22 * k), (S.main(0.25), _rim(limbs, n, 1.4) * 0.6 * k), (S.main(0.7), limbs * k),
               (WHITE, inner * 0.85 * k), (S.accent(0.9), ticks * 0.8 * k), (S.main(0.8), grip * k), (S.accent(0.95), gem * k), (WHITE, gem * 0.5 * k)]
    if reach >= 1.0:
        tl, tr = _tip(-1), _tip(1)
        nock = (0.0, tl[1] - 0.6 * draw) if draw > 0 else (0.0, tl[1] - draw * 0.9)
        string = np.maximum(taper(x, y, [tl, nock], 0.011, 0.011, aa), taper(x, y, [nock, tr], 0.011, 0.011, aa))
        sglow = np.maximum(taper(x, y, [tl, nock], 0.03, 0.03, aa), taper(x, y, [nock, tr], 0.03, 0.03, aa))
        layers += [(S.accent(0.85), sglow * 0.45 * k), (WHITE, string * k)]
        if draw > 0:
            # 빛 화살 (오늬 = 당긴 시위 · 촉 = 위)
            head_y = BOW_GRIP[1] + 0.42 + 0.1 * draw
            shaft = taper(x, y, [(0, nock[1]), (0, head_y - 0.08)], 0.014, 0.014, aa)
            head = _poly(n, [(-0.06, head_y - 0.1), (0.0, head_y + 0.06), (0.06, head_y - 0.1), (0.0, head_y - 0.05)])
            fl = _poly(n, [(-0.05, nock[1] + 0.02), (0.0, nock[1] + 0.12), (0.05, nock[1] + 0.02), (0.0, nock[1] + 0.06)])
            pulse = 1.0 if f != 5 else 1.35
            glowh = np.exp(-(np.hypot(x, y - head_y) / (0.12 * pulse)) ** 2)
            layers += [(S.main(0.75), taper(x, y, [(0, nock[1]), (0, head_y)], 0.04, 0.04, aa) * 0.4 * draw), (WHITE, shaft * draw), (S.main(0.9), head * draw),
                       (WHITE, head * 0.6 * draw), (S.accent(0.85), fl * draw), (S.accent(0.95), glowh * 0.6 * draw), (WHITE, glowh * 0.4 * draw * (f == 5))]
        if f == 6:
            # 놓음: 줌통 위 섬광 · 앞으로 뻗는 빛줄
            fl6 = np.exp(-(np.hypot(x, y - BOW_GRIP[1] - 0.05) / 0.16) ** 2)
            speed = np.zeros_like(x)
            for dx in (-0.06, 0.0, 0.06):
                speed = np.maximum(speed, taper(x, y, [(dx, BOW_GRIP[1] + 0.12), (dx * 0.5, 0.95)], 0.012 if dx else 0.022, 0.003, aa))
            layers += [(S.accent(0.9), fl6 * 0.8), (WHITE, fl6 * 0.6), (S.main(0.9), speed), (WHITE, speed * 0.6)]
    if f == 0:
        # 그려지기 시작: 줌통 둘레 빛 점 · 끝에서 튀는 반짝임
        layers.append((S.accent(0.9), np.exp(-(np.hypot(x, y - BOW_GRIP[1]) / 0.1) ** 2) * 0.8))
    if f == 7:
        N = Noise3(7300)
        rgb, a = compose(layers, n)
        a = a * sstep(0.4, 0.62, N.fbm(x * 7, y * 7, 1.3, 2))
        rgb, a = bloom(rgb, a, n, thresh=0.7, sigma=0.02, gain=0.35)
        return rgb, a * (1 - sstep(0.94, 0.99, np.maximum(np.abs(x), np.abs(y))))
    rgb, a = compose(layers, n)
    rgb, a = bloom(rgb, a, n, thresh=0.7, sigma=0.022, gain=0.45)
    return rgb, a * (1 - sstep(0.94, 0.99, np.maximum(np.abs(x), np.abs(y))))


FRAMES = {"falcon": (FALCON_FRAMES, falcon_frame), "disc": (DISC_FRAMES, disc_frame), "bow": (BOW_FRAMES, bow_frame)}


def frames_of(name, S):
    n, fn = FRAMES[name]
    return [to_img(*fn(S, f)) for f in range(n)]


def sprites(S, names=tuple(FRAMES)):
    """하늘 그림판 (강철 묶음에 더함 — element.sets_for)"""
    p = S.lib + "_"
    cache = {}

    def fr(name):
        def mk():
            if name not in cache:
                cache[name] = frames_of(name, S)
            return cache[name]
        return mk
    return [(p + k, fr(k), True) for k in names]


if __name__ == "__main__":
    if "--preview" in sys.argv:
        from .element import STYLES
        out = sys.argv[sys.argv.index("--preview") + 1]
        S = STYLES[sys.argv[sys.argv.index("--style") + 1] if "--style" in sys.argv else "steel"]
        names = sys.argv[sys.argv.index("--only") + 1].split(",") if "--only" in sys.argv else list(FRAMES)
        preview({k: frames_of(k, S) for k in names}, out)
