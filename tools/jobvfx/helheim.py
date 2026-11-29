"""2026-11-28 한정 룬 헬헤임의 문 (사용자 "한정룬으로 헬의 힘을 쓰는 룬을 만들거임 … 이거는 잘 만들어야 함" → 고른 것: 헬헤임의 문 · 헬의 일부만 · 신급)
의 칠한 2D 그림 묶음 el_hel (원소 묶음 Style "hel" — 몸 = 산 자의 보랏빛 · 둘째 빛 = 망자의 얼음빛 · 연기 = 헬헤임의 검보랏빛 안개).

- 공용 그림 (element.sets_for 와 같은 그리기 — 룬이 부른 충격 고리 · 터짐 · 금 · 섬광 · 빛기둥 · 불티 · 조각 · 흙먼지 · 맞은 자리를 이 묶음 빛으로): 베기 (slash) 는 뺌
  (이 룬은 베지 않음 — 글꼴 무게)
- eyed · eyel (256 × 128 · 6): 하늘의 헬의 두 눈 — 죽은 쪽 (얼음빛 — 보는 사람의 왼쪽) · 산 쪽 (보랏빛 — 오른쪽). 0 감긴 눈 (빛나는 금) → 1 · 2 떠짐 →
  3 다 뜬 눈 (세로로 째진 눈동자 · 홍채 결 · 빛 번짐 · 옆으로 흐르는 안개) → 4 번쩍 (홍채가 밝아짐) → 5 눈동자가 좁아짐 (노려봄). 서버가 0 → 3 뜨고 3 · 4 · 5 를
  되풀이한 뒤 거꾸로 감음
- sigil (2 × 2 · 512 · 2): 헬헤임의 땅 마법진 (위에서 봄) — 검보랏빛 심연 · 굘 강의 소용돌이 · 겉 두 고리 · 룬 띠 · 안 고리의 뼈 이빨 · 반은 얼음빛 (죽은 쪽) ·
  반은 보랏빛 (산 쪽) · 금빛 점. 1 = 빛이 오른 모습 (맥동). 판 2 (CI 46161330037): 가운데 아치 · 눈 · 금 가름선을 뺌 (1인칭에서 알 · 흰 기둥처럼 보였음)
- soul (128 · 6 되풀이): 망자의 혼 — 얼음빛 혼불 (soul.py 의 혼불을 이 묶음 빛으로)
- 2026-11-29 판 3 영혼의 폭풍 (사용자 "영혼의 폭풍이 불어서 쟤네를 공격하는 거임 · 옛날 사신 1차 궁 같은 느낌" · "3d로 하지 말고 2d 느낌으로" — 3D 망자 떼 대신):
  wail (128 × 160 · 8): 비명 지르는 넋 (둥근 머리 · 일렁이는 꼬리 — 얼음빛 몸 · 보랏빛 꼬리 끝 · 퀭한 눈 · 보랏빛 눈동자 · 0 ~ 2 모임 → 3 · 4 비명 →
  5 ~ 7 찢겨 흩어짐). 판 3 의 세운 회오리 (storm) · 밑동 땅 회오리 (gust) 는 판 4 에서 뺌
- 2026-11-29 판 4 (사용자 "문에서 부터 나오는 회오리로 하고 싶음 세로로 서있는게 아니라 가로로"): 문 구멍에서 시전자 쪽으로 뻗는 가로 회오리 —
  vortex (448 × 256 · 8 되풀이): 옆모습 긴 깔때기 (왼쪽 = 문 · 바깥으로 넓어짐 — 서버가 축 둘레로 돌려 카메라를 보게 함) ·
  whirl (256 · 8 되풀이): 축을 따라 본 소용돌이 고리 (가운데가 빔 — 서버가 문에서 시전자 쪽으로 흘려 보내며 키움)

  cd tools && python3 -m jobvfx.helheim --preview 폴더 [--only eyed,eyel,sigil,soul]
"""
import math
import sys

import numpy as np

from .base import H, Noise3, WHITE, bloom, compose, grid, preview, ramp, sstep, tiled, to_img
from .beast import disk, gridhw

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
    """헬헤임의 땅 마법진 (위에서 봄 — 판 2, CI 46161330037: 가운데 아치 · 세로 눈 · 금 가름선을 뺌 — 1인칭의 낮은 각에서 알 · 흰 기둥 · 사다리꼴 틀로
    보였음. 밝은 흰빛 줄 → 짙은 얼음빛 · 보랏빛): 검보랏빛 심연 (가운데 짙게) · 굘 강의 소용돌이 (가는 나선 여섯) · 겉 두 고리 · 금 고리 · 룬 띠 · 안 고리 ·
    뼈 이빨 · 금빛 점. 반은 얼음빛 (보는 사람 왼쪽 — 죽은 쪽) · 반은 보랏빛, 가름은 좁은 띠로 섞음. 1 = 빛이 오른 모습 (맥동)"""
    g = (np.arange(n) + 0.5) / n * 2 - 1
    x, y = np.meshgrid(g, -g)
    r = np.hypot(x, y)
    th = np.arctan2(y, x)
    px = 2.0 / n
    k = 1.0 + 0.3 * f
    dead, live = S.accent, S.main

    def line(d, w):
        return 1 - sstep(w / 2 - px * 0.8, w / 2 + px * 0.8, np.abs(d))

    def glow(d, w, gw):
        return np.exp(-(np.maximum(np.abs(d) - w / 2, 0) / gw) ** 2)
    half = sstep(-0.04, 0.04, x)
    halfc = lambda t: dead(t) * (1 - half[..., None]) + live(t) * half[..., None]  # noqa: E731
    layers = []
    # 심연: 가운데가 짙은 검보랏빛 (땅이 꺼진 듯) · 고리 안쪽 은은한 빛
    layers.append((INK, (0.42 * (1 - sstep(0.05, 0.7, r))) * (r < 0.95)))
    layers.append((halfc(0.3), (0.1 + 0.1 * sstep(0.4, 0.72, r)) * (r < 0.93) * k))
    # 굘 강의 소용돌이: 가는 나선 여섯 (안 고리 안 — 가운데로 갈수록 옅게 · 끝은 고리에 닿기 전 사라짐)
    sw = np.cos(6 * (th + 2.4 * np.log(np.maximum(r, 0.02) / 0.7)))
    arms = sstep(0.86, 0.985, sw) * sstep(0.08, 0.3, r) * (1 - sstep(0.56, 0.68, r))
    layers += [(halfc(0.5), np.clip(arms * 0.5 * k, 0, 1)), (halfc(0.72), np.clip((arms - 0.55) * 1.4 * k, 0, 1))]
    # 겉 두 고리
    d1 = r - 0.925
    layers += [(halfc(0.45), glow(d1, 0.04, 0.035) * 0.55 * k), (halfc(0.74), line(d1, 0.034)), (halfc(0.86), line(d1, 0.01))]
    d2 = r - 0.865
    layers += [(GOLDC, glow(d2, 0.01, 0.014) * 0.35), (GOLDC, line(d2, 0.01))]
    # 룬 띠 (반마다 그 빛)
    pairs = []
    for i in range(30):
        pairs += rune_pairs(i, 2 * math.pi * (i + 0.5) / 30, 0.77, 0.84, 0.022)
    dr = segs_d(x, y, pairs)
    layers += [(halfc(0.5), glow(dr, 0.012, 0.014) * 0.5 * k), (halfc(0.8), line(dr, 0.012))]
    # 안 고리 · 고리 안쪽으로 뻗은 뼈 이빨 (헬헤임의 아가리)
    d3 = r - 0.72
    layers += [(halfc(0.45), glow(d3, 0.022, 0.03) * 0.55 * k), (halfc(0.72), line(d3, 0.022))]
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
    layers += [(H("#B9ACC8"), teeth * 0.9), (H("#4A3D5A"), teeth * sstep(0.5, 1.0, np.clip(0.72 - r, 0, 1) / 0.13) * 0.45)]
    # 금빛 점 여덟 (안 고리 위)
    for i in range(8):
        a0 = 2 * math.pi * i / 8 + math.pi / 8
        dd = np.abs(x - 0.72 * math.cos(a0)) + np.abs(y - 0.72 * math.sin(a0))
        layers += [(GOLDC, np.exp(-(dd / 0.028) ** 2) * 0.45), (GOLD_HI, 1 - sstep(0.016, 0.024, dd))]
    rgb, a = compose(layers, n)
    rgb, a = bloom(rgb, a, n, thresh=0.62, sigma=0.012, gain=0.4)
    return rgb, a * (r < 0.975)


# ------------------------------------------------------------------ 영혼의 폭풍 (2026-11-29 판 3 — 도감 메모 뒤 사용자 "영혼의 폭풍이 불어서 쟤네를 공격하는 거임 ·
# 옛날 사신 1차 궁 같은 느낌" · "3d로 하지 말고 2d 느낌으로": 3D 망자 떼 대신 칠한 2D 혼의 회오리)

VORTEX_FRAMES = 8
WHIRL_FRAMES = 8
WAIL_FRAMES = 8


def wrap(a):
    """각 (라디안) 을 −π ~ π 로"""
    return (a + math.pi) % (2 * math.pi) - math.pi


class Canvas:
    """gridhw (높이 h · 너비 w) 좌표의 그림 판에 둥근 점을 찍는 도구 (점 둘레 상자만 셈 — 혼 수백 개를 찍어도 빠름)"""

    def __init__(self, h, w):
        self.h, self.w = h, w
        self.s = max(h, w) / 2.0
        self.aa = 2.0 / max(h, w)

    def stamp(self, mask, cx, cy, rx, ry, val=1.0):
        """mask 에 (cx, cy) 둘레 반지름 rx · ry 의 부드러운 원을 val 까지 (큰 쪽)"""
        h, w, s = self.h, self.w, self.s
        c0 = int(math.floor((cx - rx * 1.6) * s + w / 2 - 0.5))
        c1 = int(math.ceil((cx + rx * 1.6) * s + w / 2 - 0.5)) + 1
        r0 = int(math.floor(h / 2 - 0.5 - (cy + ry * 1.6) * s))
        r1 = int(math.ceil(h / 2 - 0.5 - (cy - ry * 1.6) * s)) + 1
        c0, c1, r0, r1 = max(0, c0), min(w, c1), max(0, r0), min(h, r1)
        if c0 >= c1 or r0 >= r1:
            return
        xs = ((np.arange(c0, c1) + 0.5) - w / 2) / s
        ys = -((np.arange(r0, r1) + 0.5) - h / 2) / s
        X, Y = np.meshgrid(xs, ys)
        d = np.hypot((X - cx) / rx, (Y - cy) / ry)
        k = min(rx, ry)
        m = (1 - sstep(1 - self.aa / k, 1 + self.aa / k, d)) * val
        np.maximum(mask[r0:r1, c0:c1], m, out=mask[r0:r1, c0:c1])


def vortex_frame(S, f, h=256, w=448, frames=VORTEX_FRAMES):
    """
    2026-11-29 판 4 (사용자 "문에서 부터 나오는 회오리로 하고 싶음 세로로 서있는게 아니라 가로로"): 가로 회오리의 옆모습 (7 : 4 · 8칸 되풀이 — 왼쪽 끝 = 문 구멍,
    오른쪽 = 바깥): 문에서 나와 바깥으로 넓어지는 긴 혼의 깔때기 (입구 반지름 = 끝의 0.4 · 길이 = 끝 반지름의 3.65 배 — 5 : 4 판은 옆에서 봐도 키만 해 가로로 안 보였음,
    CI 46219331997). 넓은 혼 띠 (얼음빛 · 보랏빛) 가 깔때기를 비스듬히 감고 ·
    혼 (머리가 밝은 혼불 · 꼬리가 나선을 따라 가늘어짐) 이 축을 따라 바깥 (오른쪽) 으로 흘러가며 돎 — 앞쪽은 아래로 (서버가 그림을 축 둘레로 돌려 카메라를 보게 함:
    카메라가 반대쪽이면 그림이 위아래로 뒤집혀 도는 쪽이 그대로 맞음), 뒤쪽은 어둡게 · 가는 바람 줄 · 깔때기 겉을 따라 바깥으로 흐르는 곧은 바람 줄 · 둘레 불티 ·
    문 쪽 끝의 빛 (문 안 헬헤임의 빛이 새어 나옴). 나선 한 바퀴 = 깔때기 길이 (혼이 비스듬히 감겨 가로로 흐르는 게 보이게).
    되풀이: 혼마다 같은 나선 위에 120° · 길이 1/3 씩 어긋난 세 벌 → 한 바퀴 (8장) 에 모두 120° 돌고 1/3 나아가면 처음 그림과 같음 (두 끝은 흐려짐)
    """
    x, y = gridhw(h, w)  # x −1 ~ 1 · y −0.571 ~ 0.571
    cv = Canvas(h, w)
    lt = f / frames
    rng = np.random.default_rng(S.seed + 82)
    X0, X1 = -0.96, 0.94
    adv = 1.0 / 3.0
    per_rad = adv / (2 * math.pi / 3)
    copies = 3
    u = 0.714  # 굵기 단위 (5 : 4 판의 칸 단위 → 7 : 4 판 — 픽셀 굵기를 같게)

    def R(q):
        return 0.21 + 0.31 * q ** 0.9

    def cy(q):
        return 0.014 * math.sin(q * 4.4 - lt * 2 * math.pi) * (0.3 + q)

    def env(q):
        return min(1.0, q / 0.06) * (1 - sstep(0.78, 1.0, q))

    def point(a, q, rk):
        # 앞쪽 (z > 0) 은 문 쪽으로 조금 — 바깥 (시전자 쪽) 에서 비스듬히 본 원근 (카메라는 늘 시전자 쪽)
        return X0 + (X1 - X0) * q - 0.05 * math.cos(a) * R(q), cy(q) - R(q) * rk * math.sin(a), math.cos(a)

    fi, fv, bi, bv, core, lines_f, lines_b = (np.zeros_like(x) for _ in range(7))

    def stroke(a_head, q_head, rk, arc, w0, w1, front, back, hot=None, head_val=0.45, widen=0.0):
        """나선을 따라 머리 (a_head, q_head) 에서 뒤로 arc 라디안: 굵기 w0 → w1 (widen — 깔때기 반지름에 따라 굵어지는 몫) · 밝기 1 → 0
        (점 사이가 굵기의 0.4 배를 넘지 않게 촘촘히)"""
        length = arc * R(min(1.0, max(0.0, q_head))) * rk + arc * per_rad * (X1 - X0)
        n = max(6, int(math.ceil(length / (0.4 * min(w0, w1) * (1 - widen * 0.6)))))
        for j in range(n):
            t = j / (n - 1)
            a = a_head - t * arc
            q = q_head - t * arc * per_rad
            if q <= 0 or q >= 1:
                continue
            px, py, z = point(a, q, rk)
            e = env(q)
            if e <= 0.01:
                continue
            r_ = (w0 + (w1 - w0) * t) * (0.7 + 0.3 * (0.5 + 0.5 * z)) * (1 - widen + widen * R(q) / R(1.0))
            cv.stamp(front if z > 0 else back, px, py, r_ * 1.15, r_, e * (head_val + (1 - head_val) * (1 - t) ** 0.8))
            if hot is not None and t < 0.1 and z > 0:
                cv.stamp(hot, px, py, r_ * 0.62, r_ * 0.55, e)

    def helix(a0, q0, fn):
        for m in range(copies):
            fn(a0 + m * 2 * math.pi / 3 + lt * 2 * math.pi / 3, (q0 + m * adv + lt * adv) % 1.0)

    # 바람 줄 (회오리의 결 — 긴 나선 · 가늚)
    for k in range(7):
        a0, q0, rk = rng.uniform(0, 2 * math.pi), rng.uniform(0, 1), rng.uniform(0.9, 1.12)
        helix(a0, q0, lambda a, q, rk=rk: stroke(a, q, rk, 3.4, 0.01 * u, 0.004 * u, lines_f, lines_b, head_val=0.25))
    # 혼 띠 (깔때기를 비스듬히 감는 긴 띠 — 얼음빛 · 보랏빛 번갈아 · 끝으로 가늘어짐)
    for k in range(6):
        a0, q0, rk = rng.uniform(0, 2 * math.pi), rng.uniform(0, 1), rng.uniform(0.92, 1.05)
        arc_ = rng.uniform(2.2, 3.0)
        ice = k % 2 == 0
        helix(a0, q0, lambda a, q, rk=rk, ice=ice, arc_=arc_: stroke(a, q, rk, arc_, 0.05 * u, 0.01 * u, fi if ice else fv, bi if ice else bv,
                                                                     head_val=0.4, widen=0.5))
    # 혼 (머리 · 꼬리)
    for k in range(12):
        a0, q0, rk = rng.uniform(0, 2 * math.pi), rng.uniform(0, 1), rng.uniform(0.75, 1.15)
        hw, tail = rng.uniform(0.032, 0.046) * u, rng.uniform(1.0, 1.6)
        ice = k % 2 == 1
        helix(a0, q0, lambda a, q, rk=rk, hw=hw, tail=tail, ice=ice: stroke(a, q, rk, tail, hw, hw * 0.22, fi if ice else fv, bi if ice else bv,
                                                                            hot=core, widen=0.35))
    # 깔때기 앞쪽 겉을 따라 바깥으로 흐르는 짧은 바람 줄 (돌지 않음 — 세 벌 1/3 씩: 한 바퀴에 1/3 나아감)
    flow = np.zeros_like(x)
    for k in range(6):
        a = rng.uniform(-1.1, 1.1)
        q0 = rng.uniform(0, 1)
        span = rng.uniform(0.1, 0.18)
        rk = rng.uniform(1.04, 1.14)
        for m in range(copies):
            qh = (q0 + m * adv + lt * adv) % 1.0
            nn = 18
            for j in range(nn):
                t = j / (nn - 1)
                q = qh - t * span
                if q <= 0.02 or q >= 0.98:
                    continue
                px, py, z = point(a, q, rk)
                cv.stamp(flow, px, py, 0.009 * u, 0.006 * u, env(q) * (1 - t) ** 0.7)
    # 둘레 불티 (회오리 밖으로 튐)
    sparks = np.zeros_like(x)
    for k in range(10):
        a0, q0 = rng.uniform(0, 2 * math.pi), rng.uniform(0.1, 0.95)
        for m in range(copies):
            a = a0 + m * 2 * math.pi / 3 + lt * 2 * math.pi / 3
            q = (q0 + m * adv + lt * adv) % 1.0
            px, py, z = point(a, q, 1.14 + 0.06 * math.sin(a0 * 3 + m))
            if z > -0.2 and 0.05 < q < 0.95:
                cv.stamp(sparks, px, py, 0.014 * u, 0.012 * u, env(q))
    # 문 쪽 끝의 빛 (문 안 헬헤임의 빛 — 깔때기 입구를 채움 · 일렁임)
    nz = Noise3(S.seed + 81)
    mouth_d = np.hypot((x - X0 - 0.025) / 0.075, y / (R(0) * 0.9))
    mouth_n = nz.fbm(y * 5 + lt * 2 * math.pi, x * 5, 1.0, oct=2)
    mouth = np.exp(-mouth_d ** 2 * 1.6) * (0.75 + 0.35 * mouth_n)
    layers = [(S.main(0.26), lines_b * 0.6),
              (S.main(0.22), sstep(0.2, 0.6, bv) * 0.75),
              (S.accent(0.24), sstep(0.2, 0.6, bi) * 0.75),
              (S.accent(0.85), np.clip(mouth, 0, 1) * 0.9),
              (S.main(0.62), lines_f * 0.85),
              (S.accent(0.8), flow * 0.85),
              (S.main(0.2), np.clip(sstep(0.1, 0.25, np.maximum(fi, fv)) - sstep(0.3, 0.55, np.maximum(fi, fv)), 0, 1) * 0.8),
              (S.main(0.45 + 0.45 * fv), sstep(0.3, 0.55, fv)),
              (S.accent(0.5 + 0.47 * fi), sstep(0.3, 0.55, fi)),
              (WHITE, sstep(0.3, 0.7, core) * 0.95),
              (S.accent(0.97), sparks)]
    rgb, a = compose(layers, (h, w))
    rgb, a = bloom(rgb, a, (h, w), thresh=0.72, sigma=0.008, gain=0.45)
    return rgb, a * (1 - sstep(0.54, 0.57, np.abs(y))) * (1 - sstep(0.97, 1.0, np.abs(x)))


def whirl_frame(S, f, n=256, frames=WHIRL_FRAMES):
    """
    2026-11-29 판 4: 가로 회오리를 축을 따라 본 고리 (정사각 · 8칸 되풀이 — 서버가 축에 수직으로 세워 문 구멍에서 시전자 쪽으로 흘려 보내며 키움 · 시전자가 앞면을 봄):
    가운데가 빈 혼의 소용돌이 — 얼음빛 · 보랏빛 바람 날 여섯 (안쪽 테에서 머리 · 바깥으로 휘감기며 가늘어지는 꼬리) · 날 사이의 가는 바람 결 · 머리가 빛나는 혼
    알갱이 · 끊어지며 도는 안쪽 테 (얼음빛 — 회오리 속이 굴처럼 보임). 보는 사람에게 반시계로 돎 (장마다 15° — 120° 마다 같은 그림 셋을 돌려 붙여 8장이 이어짐) ·
    반지름 0.95 에서 흐려짐. 가운데 (반지름 0.3 안) 는 비어 문 안 · 붙잡힌 적이 보임
    """
    x, y = grid(n)
    lt = f / frames
    rot = lt * 2 * math.pi / 3
    r = np.hypot(x, y)
    th = np.arctan2(y, x)
    cv = Canvas(n, n)
    rng = np.random.default_rng(S.seed + 84)
    R_IN = 0.3

    def env(rr):
        return sstep(R_IN - 0.02, R_IN + 0.06, rr) * (1 - sstep(0.8, 0.95, rr))

    fi, fv, hot, lines = (np.zeros_like(x) for _ in range(4))

    def arc(th_head, r_head, sweep, dr, w0, w1, mask, hot_mask=None, val=1.0):
        """머리 (r_head, th_head) 에서 뒤로 (각이 줄어드는 쪽 — 반시계로 도니 꼬리가 뒤) sweep 라디안 · 반지름 dr 만큼 바깥으로: 굵기 w0 → w1 · 밝기 1 → 0.3"""
        length = sweep * (r_head + abs(dr))
        npts = max(6, int(math.ceil(length / (0.4 * min(w0, w1)))))
        for j in range(npts):
            t = j / (npts - 1)
            a = th_head - t * sweep
            rr = r_head + t * dr
            e = env(rr)
            if e <= 0.01:
                continue
            w_ = w0 + (w1 - w0) * t
            cv.stamp(mask, rr * math.cos(a), rr * math.sin(a), w_, w_, e * val * (0.3 + 0.7 * (1 - t) ** 0.8))
            if hot_mask is not None and t < 0.14:
                cv.stamp(hot_mask, rr * math.cos(a), rr * math.sin(a), w_ * 0.5, w_ * 0.5, e)

    # 120° 한 쪽의 날 · 결 · 혼 알갱이를 정해 셋으로 돌려 붙임 (돌아도 같은 그림)
    blades = [(0.0, True), (math.pi / 3 + rng.uniform(-0.12, 0.12), False)]
    blade_p = [(rng.uniform(0.33, 0.38), rng.uniform(1.6, 1.9), rng.uniform(0.46, 0.56), rng.uniform(0.05, 0.058)) for _ in blades]
    strands = [(rng.uniform(0, 2 * math.pi / 3), rng.uniform(0.38, 0.8), rng.uniform(0.7, 1.3), rng.uniform(0.08, 0.2), k % 2 == 0) for k in range(6)]
    souls = [(rng.uniform(0, 2 * math.pi / 3), rng.uniform(0, 1)) for _ in range(3)]
    for m in range(3):
        base = m * 2 * math.pi / 3 + rot
        for (off, ice), (rh, sw, dr, w0) in zip(blades, blade_p):
            arc(base + off, rh, sw, dr, w0, 0.01, fi if ice else fv)
            arc(base + off - 0.16, rh + 0.06, sw * 0.8, dr * 0.9, 0.016, 0.005, lines, val=0.8)
        for (off, rh, sw, dr, ice) in strands:
            arc(base + off, rh, sw, dr, 0.013, 0.004, lines, val=0.85)
        for (off, u0) in souls:
            u = (u0 + lt) % 1.0
            rr = R_IN + 0.06 + 0.56 * u
            e = sstep(0.0, 0.12, u) * (1 - sstep(0.8, 1.0, u))
            if e > 0.01:
                arc(base + off - 2.0 * (rr - R_IN), rr, 0.45, 0.12, 0.026, 0.008, fi, hot_mask=hot, val=e)
    # 안쪽 테 (끊어지며 돎 — 여섯 토막이 날과 함께)
    rim = np.exp(-((r - R_IN - 0.012) / 0.022) ** 2) * sstep(0.25, 0.75, 0.5 + 0.5 * np.cos(6 * (th - rot) - 0.6))
    layers = [(S.main(0.16), np.clip((fi + fv) * 1.5, 0, 1) * 0.5),
              (S.main(0.6), sstep(0.15, 0.5, lines) * 0.85),
              (S.main(0.5 + 0.4 * fv), sstep(0.35, 0.62, fv)),
              (S.accent(0.52 + 0.45 * fi), sstep(0.35, 0.62, fi)),
              (S.accent(0.9), rim),
              (WHITE, sstep(0.3, 0.7, hot) * 0.95)]
    rgb, a = compose(layers, n)
    rgb, a = bloom(rgb, a, n, thresh=0.75, sigma=0.018, gain=0.32)
    return rgb, a * (1 - sstep(0.95, 0.995, r))


def wail_frame(S, f, h=160, w=128, frames=WAIL_FRAMES):
    """
    비명 지르는 넋 (세움 · 4 : 5 · 8칸): 둥근 머리 · 아래로 가늘어지며 일렁이는 꼬리 (끝은 세 갈래) — 얼음빛 몸 (죽은 쪽) · 꼬리 끝은 보랏빛 (산 쪽),
    퀭한 눈구멍 (보랏빛 눈동자가 빛남) · 길게 벌어지는 입. 0 ~ 2 안개에서 모임 → 3 · 4 비명 (입이 크게 — 서버가 되풀이) → 5 ~ 7 찢겨 흩어짐 (위로 흩날림)
    """
    x, y = gridhw(h, w)  # x −0.8 ~ 0.8 · y −1 ~ 1
    aa = 2.0 / h
    nz = Noise3(S.seed + 76)
    form = [0.45, 0.72, 0.92, 1.0, 1.0, 1.0, 1.0, 1.0][f]
    tear = [0, 0, 0, 0, 0, 0.3, 0.55, 0.8][f]
    scream = [0.3, 0.45, 0.7, 0.95, 1.15, 1.1, 0.9, 0.7][f]
    lift = [0, 0, 0, 0, 0, 0.05, 0.12, 0.2][f]
    X = x / form
    Y = (y - 0.12 - lift) / form + 0.12
    qq = np.clip((0.3 - Y) / 1.22, 0, 1)
    wave = (0.2 * np.sin(Y * 3.2 + f * 0.85) + 0.14) * qq ** 1.3  # 꼬리는 S 자로 일렁이며 한쪽으로 끌림
    head = np.hypot(X / 0.4, (Y - 0.36) / 0.47)
    q = np.clip((0.3 - Y) / 1.22, 0, 1)  # 0 머리 아래 → 1 꼬리 끝
    tongue = 0.55 + 0.45 * np.abs(np.sin((X - wave) * 7.5 + f * 0.6))
    half = (0.41 * (1 - q) ** 0.85 + 0.025) * np.where(q > 0.6, tongue, 1.0)
    tail = (np.abs(X - wave) < half) * (Y < 0.36) * (Y > -0.93)
    body = np.clip(np.maximum(1 - sstep(0.94, 1.02, head), tail.astype(float)), 0, 1)
    mist = nz.fbm(x * 4, y * 4 + f * 0.3, f * 0.7, oct=3)
    if tear > 0:
        body = body * sstep(tear * 0.95, tear * 0.95 + 0.12, mist + 0.25 * (1 - q) - 0.1)
    if f < 2:
        body = body * sstep(0.62 - 0.25 * f, 0.8 - 0.25 * f, mist + 0.4)
    # 빛: 위 왼쪽이 밝음 · 테는 짙게 · 꼬리 끝은 보랏빛
    shade = np.clip(0.55 + 0.45 * (-(X + 0.15) * 0.8 + (Y - 0.2) * 0.6), 0, 1)
    rim = np.clip(body - sstep(0.88, 0.94, head) * 0 - (1 - sstep(0.8, 0.9, head)) * (Y > 0.05), 0, 1) * (head > 0.82) * (Y > -0.1)
    eyes = disk(X, Y, -0.16, 0.42, 0.1, 0.14, aa) + disk(X, Y, 0.16, 0.42, 0.1, 0.14, aa)
    pupil = disk(X, Y, -0.15, 0.4, 0.035, 0.04, aa) + disk(X, Y, 0.15, 0.4, 0.035, 0.04, aa)
    mouth = disk(X, Y, 0, 0.1 - 0.05 * scream, 0.11 * (0.6 + 0.4 * scream), 0.19 * scream, aa)
    holes = np.clip(eyes + mouth, 0, 1) * (f >= 1) * body
    glow = pupil * (f >= 2) * body
    layers = [(S.accent(np.clip(0.5 + 0.42 * shade, 0, 1)), body),
              (S.main(np.clip(0.55 + 0.3 * shade, 0, 1)), body * sstep(0.45, 1.0, q) * 0.85),
              (S.accent(0.32), rim * 0.9),
              (S.smoke(0.06), holes),
              (S.main(0.92), glow),
              (WHITE, glow * (1 - sstep(0.4, 0.8, np.hypot((X - np.sign(X) * 0.15) / 0.02, (Y - 0.4) / 0.02))) * 0.9)]
    rgb, a = compose(layers, (h, w))
    rgb, a = bloom(rgb, a, (h, w), thresh=0.75, sigma=0.02, gain=0.35)
    return rgb, a * (1 - sstep(0.76, 0.8, np.abs(x)))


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
    if name == "vortex":
        return [to_img(*vortex_frame(S, f)) for f in range(VORTEX_FRAMES)]
    if name == "whirl":
        return [to_img(*whirl_frame(S, f)) for f in range(WHIRL_FRAMES)]
    if name == "wail":
        return [to_img(*wail_frame(S, f)) for f in range(WAIL_FRAMES)]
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
    return ([(p + "eyed", fr("eyed"), True), (p + "eyel", fr("eyel"), True), (p + "soul", fr("soul"), True), (p + "vortex", fr("vortex"), True),
             (p + "whirl", fr("whirl"), True), (p + "wail", fr("wail"), True)] + tiled(p + "sigil", fr("sigil")))


if __name__ == "__main__":
    if "--preview" in sys.argv:
        out = sys.argv[sys.argv.index("--preview") + 1]
        names = sys.argv[sys.argv.index("--only") + 1].split(",") if "--only" in sys.argv else ["eyed", "eyel", "sigil", "soul", "vortex", "whirl", "wail"]
        preview({k: frames_of(k) for k in names}, out)
