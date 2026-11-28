"""2026-11-28 한정 룬 헬헤임의 문 (사용자 "한정룬으로 헬의 힘을 쓰는 룬을 만들거임 … 이거는 잘 만들어야 함" → 고른 것: 헬헤임의 문 · 헬의 일부만 · 신급)
의 칠한 2D 그림 묶음 el_hel (원소 묶음 Style "hel" — 몸 = 산 자의 보랏빛 · 둘째 빛 = 망자의 얼음빛 · 연기 = 헬헤임의 검보랏빛 안개).

- 공용 그림 (element.sets_for 와 같은 그리기 — 룬이 부른 충격 고리 · 터짐 · 금 · 섬광 · 빛기둥 · 불티 · 조각 · 흙먼지 · 맞은 자리를 이 묶음 빛으로): 베기 (slash) 는 뺌
  (이 룬은 베지 않음 — 글꼴 무게)
- eyed · eyel (256 × 128 · 6): 하늘의 헬의 두 눈 — 죽은 쪽 (얼음빛 — 보는 사람의 왼쪽) · 산 쪽 (보랏빛 — 오른쪽). 0 감긴 눈 (빛나는 금) → 1 · 2 떠짐 →
  3 다 뜬 눈 (세로로 째진 눈동자 · 홍채 결 · 빛 번짐 · 옆으로 흐르는 안개) → 4 번쩍 (홍채가 밝아짐) → 5 눈동자가 좁아짐 (노려봄). 서버가 0 → 3 뜨고 3 · 4 · 5 를
  되풀이한 뒤 거꾸로 감음
- sigil (2 × 2 · 512 · 2): 헬헤임의 땅 마법진 (위에서 봄) — 겉 두 고리 · 룬 띠 · 안 고리의 뼈 이빨 · 반은 얼음빛 (죽은 쪽) · 반은 보랏빛 (산 쪽) · 가운데 문 (아치) 과
  세로 눈 · 금빛 점. 1 = 빛이 오른 모습 (맥동)
- soul (128 · 6 되풀이): 망자의 혼 — 얼음빛 혼불 (soul.py 의 혼불을 이 묶음 빛으로)

  cd tools && python3 -m jobvfx.helheim --preview 폴더 [--only eyed,eyel,sigil,soul]
"""
import math
import sys

import numpy as np

from .base import H, WHITE, bloom, compose, preview, ramp, sstep, tiled, to_img

EYE_FRAMES = 6
SIGIL_FRAMES = 2
GOLDC = H("#F6C65C")
GOLD_HI = H("#FFF0C0")
INK = H("#07030E")


def S0():
    from .element import STYLES
    return STYLES["hel"]


def rect_grid(h, w):
    """가로 [-1, 1] · 세로 [-h/w, h/w] (픽셀이 정사각)"""
    gx = (np.arange(w) + 0.5) / w * 2 - 1
    gy = ((np.arange(h) + 0.5) / h * 2 - 1) * (h / w)
    x, y = np.meshgrid(gx, -gy)
    return x, y


# ------------------------------------------------------------------ 하늘의 눈

def eye_frame(S, f, which, h=128, w=256):
    """헬의 눈 하나 (which "dead" = 얼음빛 · "live" = 보랏빛)"""
    x, y = rect_grid(h, w)
    aa = 2.0 / w
    pal = S.accent if which == "dead" else S.main
    other = S.main if which == "dead" else S.accent
    o = (0.05, 0.32, 0.68, 1.0, 1.0, 1.0)[f]
    bright = (0.85, 0.9, 0.95, 1.0, 1.18, 1.0)[f]
    a_half = 0.8
    u = np.clip(x / a_half, -1, 1)
    top = 0.33 * o * np.clip(1 - u ** 2, 0, 1) ** 0.72
    bot = -0.24 * o * np.clip(1 - u ** 2, 0, 1) ** 0.9
    inside = (np.abs(x) < a_half) & (y < top) & (y > bot)
    din = np.minimum(top - y, y - bot)
    inside_s = sstep(-aa, aa * 1.5, din) * (np.abs(x) < a_half)
    # 옆으로 흐르는 안개 (눈 양옆 — 날개처럼) · 둘레 빛 번짐
    streak = np.exp(-(y / (0.05 + 0.08 * np.abs(x))) ** 2) * sstep(1.0, 0.35, np.abs(x)) * (0.35 + 0.65 * o)
    haze = np.exp(-((x / 0.9) ** 2 + (y / 0.34) ** 2) * 2.2) * (0.3 + 0.5 * o)
    # 위 눈꺼풀 (굵은 빛 줄 — 바깥 끝이 날개처럼 뻗음) · 아래 눈꺼풀 (가는 줄)
    lid_top = np.exp(-((y - top - 0.006) / (0.012 + 0.006 * o)) ** 2) * (np.abs(x) < a_half * 1.02)
    wing = np.zeros_like(x)
    for s in (-1, 1):
        t = np.clip((s * x - a_half * 0.82) / 0.2, 0, 1)
        yy = 0.005 + 0.06 * t ** 1.4 * o
        wing = np.maximum(wing, np.exp(-((y - yy) / (0.012 * (1 - t) + 0.004)) ** 2) * (s * x > a_half * 0.8) * (s * x < a_half * 1.03))
    lid_bot = np.exp(-((y - bot + 0.004) / 0.008) ** 2) * (np.abs(x) < a_half * 0.96) * 0.75
    # 홍채 (가운데 — 결 · 안쪽 밝게) · 세로로 째진 눈동자 · 반짝임
    cy = 0.015
    rI = 0.17 * min(1.0, 0.35 + o)
    r = np.hypot(x, (y - cy) * 1.0)
    th = np.arctan2(y - cy, x)
    iris = (r < rI) & inside
    v_iris = 0.6 + 0.33 * (1 - r / max(rI, 1e-6)) + 0.07 * np.sin(th * 22) * (r > rI * 0.4)
    v_iris = np.clip(v_iris * bright, 0, 1)
    pw = (0.03 if f < 5 else 0.018) * min(1.0, 0.4 + o)
    pupil = (np.abs(x) < pw * np.sqrt(np.clip(1 - ((y - cy) / max(rI * 0.92, 1e-6)) ** 2, 0, 1))) & iris
    ring = np.exp(-((r - rI) / 0.012) ** 2) * inside
    glint = np.exp(-(((x + 0.05) / 0.02) ** 2 + ((y - cy - 0.06) / 0.018) ** 2))
    sclera_v = 0.1 + 0.22 * np.exp(-(r / 0.42) ** 2)
    layers = [(pal(0.35), np.clip(haze * 0.55, 0, 1)), (pal(0.55), np.clip(streak * 0.75, 0, 1)), (pal(0.85), np.clip(streak * 0.5 - 0.15, 0, 1)),
              (INK, inside_s * 0.96), (pal(np.clip(sclera_v, 0, 1)), inside_s * 0.85),
              (other(0.55), inside_s * np.exp(-((y - bot) / 0.03) ** 2) * 0.35),
              (pal(v_iris), iris.astype(float)), (pal(0.98), ring), (INK, pupil.astype(float)),
              (pal(0.92), np.clip(lid_top * 1.4, 0, 1)), (WHITE, np.clip(lid_top * 1.4 - 0.55, 0, 1)), (pal(0.88), np.clip(wing * 1.3, 0, 1)),
              (pal(0.8), lid_bot), (WHITE, glint * inside_s * (1 if o > 0.6 else 0))]
    rgb, a = compose(layers, (h, w))
    rgb, a = bloom(rgb, a, (h, w), thresh=0.6, sigma=0.03, gain=0.75 * bright)
    fade = sstep(1.0, 0.9, np.abs(x)) * sstep(h / w, h / w * 0.82, np.abs(y))
    return rgb, a * fade


# ------------------------------------------------------------------ 헬헤임의 땅 마법진

def seg_d(x, y, p, q):
    p, q = np.asarray(p, float), np.asarray(q, float)
    d = q - p
    L2 = max(float(d @ d), 1e-12)
    t = np.clip(((x - p[0]) * d[0] + (y - p[1]) * d[1]) / L2, 0, 1)
    return np.hypot(x - (p[0] + t * d[0]), y - (p[1] + t * d[1]))


def segs_d(x, y, pairs):
    d = np.full_like(x, 9.0)
    for p, q in pairs:
        d = np.minimum(d, seg_d(x, y, p, q))
    return d


def rune_pairs(k, th, r0, r1, wt):
    n = np.array([math.cos(th), math.sin(th)])
    t = np.array([-math.sin(th), math.cos(th)])

    def P(rr, tt):
        return tuple(n * (r0 + (r1 - r0) * rr) + t * wt * tt)
    kind = (k * 7 + 3) % 5
    if kind == 0:
        return [(P(0, 0), P(1, 0)), (P(0.6, 0), P(1, 1))]
    if kind == 1:
        return [(P(0, 0), P(1, 0)), (P(0.3, -1), P(0.7, 1))]
    if kind == 2:
        return [(P(0, -1), P(1, 0)), (P(1, 0), P(0, 1))]
    if kind == 3:
        return [(P(0.1, 0), P(0.5, 1)), (P(0.5, 1), P(0.9, 0)), (P(0.9, 0), P(0.5, -1)), (P(0.5, -1), P(0.1, 0))]
    return [(P(0, -1), P(0, 1)), (P(0, 0), P(1, 0))]


def sigil_frame(S, f, n=512):
    g = (np.arange(n) + 0.5) / n * 2 - 1
    x, y = np.meshgrid(g, -g)
    r = np.hypot(x, y)
    px = 2.0 / n
    k = 1.0 + 0.25 * f
    dead, live = S.accent, S.main

    def line(d, w):
        return 1 - sstep(w / 2 - px * 0.8, w / 2 + px * 0.8, np.abs(d))

    def glow(d, w, gw):
        return np.exp(-(np.maximum(np.abs(d) - w / 2, 0) / gw) ** 2)
    half = np.where(x < 0, 0.0, 1.0)
    halfc = lambda t: dead(t) * (1 - half[..., None]) + live(t) * half[..., None]  # noqa: E731
    layers = []
    # 바닥 빛 (반은 얼음빛 · 반은 보랏빛) · 가운데 어두운 심연
    layers.append((halfc(0.42), (0.12 + 0.12 * (1 - r)) * (r < 0.95) * k))
    # 겉 두 고리
    d1 = r - 0.925
    layers += [(halfc(0.55), glow(d1, 0.04, 0.04) * 0.7 * k), (halfc(0.95), line(d1, 0.04))]
    d2 = r - 0.865
    layers += [(GOLDC, glow(d2, 0.012, 0.016) * 0.5), (GOLD_HI, line(d2, 0.012))]
    # 룬 띠 (반마다 그 빛)
    pairs = []
    for i in range(30):
        pairs += rune_pairs(i, 2 * math.pi * (i + 0.5) / 30, 0.77, 0.84, 0.022)
    dr = segs_d(x, y, pairs)
    layers += [(halfc(0.6), glow(dr, 0.012, 0.014) * 0.6 * k), (halfc(0.97), line(dr, 0.012))]
    # 안 고리 · 고리 안쪽으로 뻗은 뼈 이빨 (헬헤임의 아가리)
    d3 = r - 0.72
    layers += [(halfc(0.55), glow(d3, 0.022, 0.03) * 0.65 * k), (halfc(0.94), line(d3, 0.022))]
    teeth = np.zeros_like(x)
    for i in range(24):
        a0 = 2 * math.pi * (i + 0.5) / 24
        ca, sa = math.cos(a0), math.sin(a0)
        along = 0.72 - (x * ca + y * sa)
        perp = np.abs(-x * sa + y * ca)
        L = 0.13 if i % 2 == 0 else 0.08
        t = np.clip(along / L, 0, 1)
        w = 0.022 * (1 - t)
        teeth = np.maximum(teeth, (perp < w) * (along > 0) * (along < L))
    layers += [(H("#E8DCC4"), teeth * 0.95), (H("#6A5A70"), teeth * sstep(0.5, 1.0, np.clip(0.72 - r, 0, 1) / 0.13) * 0.4)]
    # 금빛 점 여덟 (안 고리 위)
    for i in range(8):
        a0 = 2 * math.pi * i / 8 + math.pi / 8
        dd = np.abs(x - 0.72 * math.cos(a0)) + np.abs(y - 0.72 * math.sin(a0))
        layers += [(GOLDC, np.exp(-(dd / 0.03) ** 2) * 0.6), (GOLD_HI, 1 - sstep(0.02, 0.03, dd))]
    # 가운데를 가르는 금빛 선 (삶과 죽음의 경계 — 위아래)
    dl = segs_d(x, y, [((0, -0.7), (0, -0.36)), ((0, 0.36), (0, 0.7))])
    layers += [(GOLDC, glow(dl, 0.012, 0.02) * 0.5), (GOLD_HI, line(dl, 0.012))]
    # 가운데 문 (아치) · 문 안의 세로 눈
    arch = []
    R = 0.2
    cy = 0.02
    arch += [((-R, -0.3), (-R, cy)), ((R, -0.3), (R, cy)), ((-R - 0.05, -0.3), (R + 0.05, -0.3))]
    for i in range(12):
        a0, a1 = math.pi * i / 12, math.pi * (i + 1) / 12
        arch.append(((R * math.cos(a0), cy + R * math.sin(a0)), (R * math.cos(a1), cy + R * math.sin(a1))))
    da = segs_d(x, y, arch)
    layers += [(halfc(0.6), glow(da, 0.02, 0.012) * 0.45 * k), (GOLD_HI, line(da, 0.024))]
    ey = np.hypot(x / 0.075, (y + 0.08) / 0.17)
    layers += [(halfc(0.8), (1 - sstep(0.85, 1.05, ey)) * 0.95), (WHITE, (1 - sstep(0.35, 0.6, ey)) * 0.95),
               (INK, (np.abs(x) < 0.016) * (ey < 0.85) * 0.95)]
    rgb, a = compose(layers, n)
    rgb, a = bloom(rgb, a, n, thresh=0.7, sigma=0.012, gain=0.45)
    return rgb, a * (r < 0.975)


# ------------------------------------------------------------------ 목록

def frames_of(name, S=None):
    S = S or S0()
    if name == "eyed":
        return [to_img(*eye_frame(S, f, "dead")) for f in range(EYE_FRAMES)]
    if name == "eyel":
        return [to_img(*eye_frame(S, f, "live")) for f in range(EYE_FRAMES)]
    if name == "sigil":
        return [to_img(*sigil_frame(S, f)) for f in range(SIGIL_FRAMES)]
    if name == "soul":
        from . import soul
        return [to_img(*soul.soul_frame(S, f)) for f in range(soul.SOUL_FRAMES)]
    raise KeyError(name)


def sprites_for(S):
    """el_hel 의 Hel 전용 그림판 [(이름, 만들기, colored)] — element.sets_for 가 공용 그림 뒤에 더함"""
    p = S.lib + "_"
    cache = {}

    def fr(name):
        def mk():
            if name not in cache:
                cache[name] = frames_of(name, S)
            return cache[name]
        return mk
    return [(p + "eyed", fr("eyed"), True), (p + "eyel", fr("eyel"), True), (p + "soul", fr("soul"), True)] + tiled(p + "sigil", fr("sigil"))


if __name__ == "__main__":
    if "--preview" in sys.argv:
        out = sys.argv[sys.argv.index("--preview") + 1]
        names = sys.argv[sys.argv.index("--only") + 1].split(",") if "--only" in sys.argv else ["eyed", "eyel", "sigil", "soul"]
        preview({k: frames_of(k) for k in names}, out)
