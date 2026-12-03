"""2026-12-03 물결 (새 룬 19 의 2묶음 물 넷 — 타이드 래시 · 메일스트롬 · 하이드로 캐논 · 타이달 웨이브, 사용자 "이대로 진행해"): 묶음 el_water
(깊은 바닷빛 몸 · 하늘빛 물보라 · 흰 거품 — 원소 물 빛 [0.18, 0.5, 1] · [0.7, 0.92, 1]) 의 대표 그림.

공용 그림 (베기 · 터짐 · 충격파 · 섬광 · 방울 · 기둥 · 젖은 자국 · 물안개) 은 element.py 의 물 결 (피 묶음과 같은 물 그림 — 튀는 방울 · 윤기 · 처짐) 을 바닷빛으로.
여기는 물 묶음에만 있는 그림 (칸 차례 · 틀은 rune.RuneWater · job.WaterArt 가 씀):

- vortex (256 · 8칸 되풀이 — 땅에 누움, 바깥 반지름 = 반 크기 × 0.92): 위에서 본 소용돌이 — 안으로 감겨 드는 나선 물살 넷 · 거품 줄 · 짙은 눈 · 거품 테
  (칸이 돌면 물살이 안으로 빨려 듦 — 8칸이 팔 하나만큼 돌아 이음매 없이 되풀이, 서버가 판도 돌림)
- jet (256 × 64 · 6칸 되풀이 — 가는 쪽 (+x) 으로 누움 · 조각을 이어 붙임, 끝은 옅게 겹침): 물대포 줄기 — 굵은 물살 (원통 그늘 · 흰 심) · 앞으로 흐르는 결 ·
  가장자리에서 뒤로 날리는 물보라
- wave (512 × 320 · 8칸 — 옆모습, 아래 끝 = 땅 · 오른쪽 (+x) 으로 감): 0 부풂 · 1 ~ 2 솟음 · 3 ~ 5 말려 넘어오는 물마루 (되풀이 — 입술 · 거품 · 물보라가 흔들림) ·
  6 부서짐 (입술이 땅에 떨어져 흰 거품이 터짐) · 7 거품이 낮게 밀려 퍼짐. 물마루 x = 0.42
- wall (512 × 320 · 8칸 — 앞모습, 아래 끝 = 땅): 0 ~ 2 솟는 물벽 · 3 ~ 5 쏟아지는 마루 (되풀이) · 6 부서짐 · 7 거품
- splash (256 · 8칸 — 세움, 아래 끝 = 땅): 물보라 왕관 — 0 튐 · 1 ~ 3 왕관이 솟음 (가운데 되튀는 물줄기) · 4 ~ 6 방울로 흩어져 떨어짐 · 7 흐려짐
- orb (256 · 10칸 되풀이 → charge 자리): 물 구슬 — 속에서 도는 물살 · 윤기 · 둘레를 도는 방울
- drop (128 · 8칸 → shard 자리): 구르는 물방울 (꼬리가 도는 방향이 칸마다 다름)
- geyser · pool (hex.py 의 피 기둥 · 웅덩이를 물빛으로): 물기둥 · 젖은 땅
- 2026-12-03 4묶음 지원 둘 (워터 베일 · 힐링 레인 — rune.RuneWater):
  cloud (384 × 192 · 8칸 — JobFx.cloud 와 같은 차례: 0 ~ 1 모여 듦 · 2 ~ 5 일렁임 (되풀이) · 6 ~ 7 흩어짐): 밝은 비구름 (해를 받은 흰 위 · 옅은 남빛 밑 · 속빛)
  rain (128 × 256 · 4칸 되풀이 — 세움): 빗줄기 다발 (가는 흰 물빛 줄 열넷이 칸마다 1/4 내려와 이음매 없이 되풀이 · 위 · 아래 끝은 옅게)
  ripple (256 · 8칸 — 땅에 누움): 빗방울 물결 — 0 ~ 1 가운데 튀는 방울 · 고리 셋이 차례로 퍼지며 옅어짐
  veil (224 × 320 · 8칸 — 세움, 몸을 감싸는 물의 장막): 0 ~ 1 아래에서 솟아 감쌈 · 2 ~ 5 일렁임 (되풀이 — 위로 흐르는 물결 띠 · 도는 윤기) · 6 깨짐 (위에서
  갈라져 방울로) · 7 방울이 떨어지며 흐려짐

  cd tools && python3 -m jobvfx.water --preview 폴더 [--only vortex,wave]
"""
import math
import sys

import numpy as np
from scipy import ndimage

from .base import WHITE, Noise3, bloom, compose, grid, preview, sstep, to_img
from .beast import disk, gridhw, taper
from .element import drops_layer, wet

VORTEX_FRAMES = 8
JET_FRAMES = 6
WAVE_FRAMES = 8
WALL_FRAMES = 8
SPLASH_FRAMES = 8
ORB_FRAMES = 10
DROP_FRAMES = 8
CLOUD_FRAMES = 8
RAIN_FRAMES = 4
RIPPLE_FRAMES = 8
VEIL_FRAMES = 8


def _foam_noise(N, x, y, t, s=6.0):
    return N.fbm(x * s + 3.1, y * s - 1.7, t, 4)


# ------------------------------------------------------------------ 소용돌이 (위에서 봄 — 256 · 8칸 되풀이)

def vortex_frame(S, f, n=256, frames=VORTEX_FRAMES):
    x, y = grid(n)
    aa = 2.0 / n
    r = np.hypot(x, y)
    th = np.arctan2(y, x)
    N = Noise3(7100)
    R = 0.92
    arms = 4
    rot = f / frames * 2 * math.pi  # 팔 하나 (2π / arms) 만큼 돌면 같은 그림 → 위상으로는 2π
    lr = np.log(np.maximum(r, 0.02) / R)
    twist = 2.6
    ph = arms * (th + twist * lr) + rot
    band = 0.5 + 0.5 * np.cos(ph)
    # 가장자리: 거품이 이는 들쭉날쭉한 테 · 눈 (짙은 구멍)
    edge_n = N.fbm(np.cos(th) * 3 + 5, np.sin(th) * 3, 0.4, 3) - 0.5
    rim = R * (1 + 0.05 * edge_n)
    body = (1 - sstep(rim - aa * 3, rim + aa, r))
    eye_r = 0.11
    eye = 1 - sstep(eye_r - aa * 2, eye_r + aa * 2, r)
    depth = sstep(0.04, R * 0.95, r)  # 0 가운데 (깊음) → 1 가장자리
    turb = _foam_noise(N, x, y, 0.3, 4.0)
    tone = 0.2 + 0.42 * depth + 0.16 * band * depth + 0.1 * (turb - 0.5)
    layers = [(S.main(0.3), np.exp(-(r / 0.95) ** 4) * 0.35)]
    layers.append((S.main(np.clip(tone, 0, 1)), body * (0.9 - 0.25 * eye)))
    # 물살 결: 나선을 따라 밝은 띠 (가운데로 갈수록 가늘고 빠름)
    crest = sstep(0.62, 0.86, band) * body * sstep(0.12, 0.3, r) * (0.55 + 0.45 * depth)
    layers.append((S.main(0.78), crest * 0.75))
    # 거품 줄: 띠의 앞 날에 가는 흰 줄 (잡음으로 끊김)
    foam_line = np.exp(-(((ph % (2 * math.pi)) - 0.35) / 0.32) ** 2) * body * sstep(0.14, 0.32, r)
    foam_line *= sstep(0.42, 0.62, _foam_noise(N, x * 1.3, y * 1.3, 1.1 + f * 0.05, 7.0))
    layers.append((S.accent(0.88), np.clip(foam_line * 1.2, 0, 1)))
    layers.append((WHITE, np.clip(foam_line * 1.4 - 0.55, 0, 1)))
    # 바깥 거품 테 (들쭉날쭉 · 끊긴 흰 줄)
    rim_band = np.exp(-((r - rim * 0.96) / 0.03) ** 2) * sstep(0.35, 0.6, _foam_noise(N, x, y, 2.0 + 0.1 * f, 9.0))
    layers.append((S.accent(0.92), np.clip(rim_band * 1.3, 0, 1)))
    # 눈: 짙은 구멍 + 흰 입술
    layers.append((S.main(0.06), eye * 0.95))
    lip = np.exp(-((r - eye_r * 1.15) / 0.018) ** 2) * (0.6 + 0.4 * np.cos(th * 3 - rot))
    layers.append((S.accent(0.95), np.clip(lip, 0, 1)))
    # 튀는 물방울 (가장자리 바깥으로 — 칸마다 다른 자리)
    rng = np.random.default_rng(7110 + f)
    items = []
    for i in range(10):
        a = rng.uniform(0, 2 * math.pi)
        rr = rng.uniform(0.8, 0.98)
        items.append((rr * math.cos(a), rr * math.sin(a), rng.uniform(0.012, 0.022), -math.sin(a), math.cos(a), 0.9))
    dr, dh = drops_layer(x, y, items, aa)
    layers += [(S.main(0.7), dr), (WHITE, dh * dr * 0.8)]
    rgb, a = compose(layers, n)
    rgb, a = bloom(rgb, a, n, thresh=0.78, sigma=0.02, gain=0.3)
    return rgb, a * (1 - sstep(0.96, 0.995, r))


# ------------------------------------------------------------------ 물대포 줄기 (256 × 64 · 6칸 되풀이 — +x 로 흐름)

def jet_frame(S, f, w=256, h=64, frames=JET_FRAMES):
    x, y = gridhw(h, w)  # x −1 ~ 1 · y −0.25 ~ 0.25
    aa = 2.0 / w
    N = Noise3(7200)
    t = f / frames
    # 끝은 옅게 (조각끼리 겹쳐 이음매가 보이지 않게)
    tp = np.clip((1 - np.abs(x)) / 0.1, 0, 1) ** 0.8
    # 굵기가 흐름을 따라 울렁임 (칸이 돌면 같은 결로 — 정수 번 감는 사인)
    wob = 0.012 * np.sin(2 * math.pi * (2 * (x + 1) / 2 - t)) + 0.008 * np.sin(2 * math.pi * (5 * (x + 1) / 2 - 2 * t) + 1.3)
    hw = 0.15 + 0.018 * np.sin(2 * math.pi * (3 * (x + 1) / 2 - t) + 0.4)
    d = np.abs(y - wob)
    rel = np.clip(d / hw, 0, 1.6)
    body = (1 - sstep(hw - aa * 1.5, hw + aa * 1.5, d)) * tp
    # 물살 결: 앞으로 흐르는 줄 (정수 번 감김 — 6칸이 되풀이)
    flow = np.zeros_like(x)
    # 긴 물살 줄 (한 줄에 두세 토막 — 칸이 돌면 앞으로 흐름, 6칸 되풀이: k 토막이 t 만큼 밀림)
    for k, ph0, yy, wgt, wd in ((2, 0.0, 0.5, 1.0, 0.1), (3, 0.37, -0.25, 0.85, 0.08), (2, 0.71, 0.12, 0.7, 0.07), (3, 0.2, -0.62, 0.8, 0.07),
                                (2, 0.55, 0.78, 0.6, 0.05)):
        lane = np.exp(-(((y - wob) / hw - yy) / wd) ** 2)
        seg = 0.5 + 0.5 * np.sin(2 * math.pi * (k * (x + 1) / 2 - t) + ph0)
        flow = np.maximum(flow, lane * sstep(0.35, 0.75, seg) * wgt)
    grain = N.fbm(x * 6, y * 30, 0.5, 3)
    # 2026-12-03 CI 47045787410 영상: 몸이 거의 흰 하늘빛이라 물대포가 옅은 안개처럼 보였음 → 몸은 푸른 바다빛 · 흰 심은 가늘게
    T = 0.3 + 0.3 * (1 - rel ** 2) + 0.14 * flow + 0.06 * (grain - 0.5)
    layers = [(S.main(0.45), np.exp(-(d / (hw * 1.9)) ** 2) * tp * 0.45)]
    layers.append((S.main(np.clip(T, 0, 1)), body * 0.95))
    # 위쪽 윤기 줄 · 흰 심
    spec = np.exp(-(((y - wob) / hw - 0.5) / 0.14) ** 2) * body
    layers.append((S.accent(0.86), spec * 0.55))
    core = np.exp(-(((y - wob) / hw) / 0.18) ** 2) * body
    layers.append((S.main(0.86), core * 0.4))
    layers.append((S.accent(0.92), np.clip(flow * body * 1.1, 0, 1) * 0.8))
    layers.append((WHITE, np.clip(flow * core * 1.5 - 0.4, 0, 1)))
    # 가장자리 거품 (끊긴 흰 테)
    edge = np.exp(-((rel - 0.95) / 0.1) ** 2) * tp * sstep(0.45, 0.65, N.fbm(x * 9 - t * 0, y * 9, 1.5 + t, 3))
    layers.append((S.accent(0.95), np.clip(edge, 0, 1) * 0.85))
    # 뒤로 날리는 물방울 (위 · 아래 가장자리)
    rng = np.random.default_rng(7210)
    items = []
    for i in range(16):
        side = 1 if i % 2 == 0 else -1
        x0 = rng.uniform(-1, 1)
        xx = ((x0 + 1 - 2 * t * rng.uniform(0.3, 0.6)) % 2) - 1  # 뒤로 밀림 (되풀이)
        yy = side * (0.15 + rng.uniform(0.01, 0.07) + 0.03 * ((x0 - xx) % 2))
        tpx = max(0.0, min(1.0, (1 - abs(xx)) / 0.12))
        items.append((xx, yy, rng.uniform(0.008, 0.016), -1.0, side * 0.35, 0.95 * tpx))
    dr, dh = drops_layer(x, y, items, aa)
    layers += [(S.main(0.72), dr), (WHITE, dh * dr * 0.7)]
    rgb, a = compose(layers, (h, w))
    rgb, a = bloom(rgb, a, (h, w), thresh=0.75, sigma=0.03, gain=0.35)
    return rgb, a * (1 - sstep(0.24, 0.25, np.abs(y)))


# ------------------------------------------------------------------ 옆모습 파도 (512 × 320 · 8칸 — 오른쪽으로 감, 아래 끝 = 땅)

GROUND = -0.6


def _bez(p0, p1, p2, p3, n=24):
    """3차 베지어 점 n 개 (끝점 둘 포함)"""
    out = []
    for i in range(n):
        t = i / (n - 1)
        a, b, c, d = (1 - t) ** 3, 3 * t * (1 - t) ** 2, 3 * t * t * (1 - t), t ** 3
        out.append((a * p0[0] + b * p1[0] + c * p2[0] + d * p3[0], a * p0[1] + b * p1[1] + c * p2[1] + d * p3[1]))
    return out


def _poly(h, w, pts, ss=3):
    """정규 좌표 (gridhw — 긴 변 −1 ~ 1, y 위로) 의 다각형 → 부드러운 가장자리 알파 (ss 배로 그려 줄임)"""
    from PIL import Image, ImageDraw
    s = max(h, w)
    H, W = h * ss, w * ss
    im = Image.new("L", (W, H), 0)
    pp = [((px * s / 2 + w / 2) * ss, (h / 2 - py * s / 2) * ss) for px, py in pts]
    ImageDraw.Draw(im).polygon(pp, fill=255)
    im = im.resize((w, h), Image.BOX)
    return np.asarray(im, float) / 255.0


def _wave_outline(f):
    """칸 f 의 파도 외곽 (왼쪽 땅 → 등 → 물마루 → 입술 바깥 → 입술 끝 → 통 천장 → 앞면 → 땅) 과 물마루 · 입술 끝 · 통 가운데"""
    G = GROUND
    # 칸마다: 물마루 (x, y) · 입술 길이 (0 = 없음) · 입술이 내려온 몫 · 앞면 밑동 x
    cx, top, lip, drop, foot = [(0.05, G + 0.24, 0.0, 0.0, 0.42), (0.12, G + 0.52, 0.0, 0.0, 0.42), (0.18, 0.12, 0.2, 0.2, 0.42),
                                (0.2, 0.36, 0.42, 0.62, 0.44), (0.21, 0.38, 0.46, 0.7, 0.45), (0.2, 0.37, 0.44, 0.66, 0.44),
                                (0.3, 0.08, 0.3, 1.0, 0.6), (0.4, G + 0.2, 0.0, 0.0, 0.7)][f]
    back = _bez((-1.0, G), (-0.55, G + 0.02), (cx - 0.55, top - 0.05), (cx, top), 30)
    if lip <= 0:
        front = _bez((cx, top), (cx + 0.18, top - 0.02), (foot - 0.05, G + 0.25 * (top - G)), (foot + 0.1, G), 24)
        pts = [(-1.0, G - 0.02)] + back + front[1:] + [(foot + 0.12, G - 0.02)]
        return pts, (cx, top), None, None, foot + 0.1
    # 입술 바깥: 물마루에서 앞으로 뻗어 둥글게 말려 내려옴 (drop — 입술 끝 높이 몫)
    tip = (cx + lip * 0.95, top - (top - G) * 0.55 * drop)
    outer = _bez((cx, top), (cx + lip * 0.55, top + 0.06), (cx + lip * 1.15, top - 0.05), tip, 26)
    # 입술 안쪽 (통 천장): 끝에서 물마루 밑으로 돌아옴 → 앞면 (통 뒷벽) 이 땅으로
    inner = _bez(tip, (tip[0] - 0.04, tip[1] + 0.12), (cx + lip * 0.55, top - 0.12), (cx + lip * 0.2, top - 0.1), 20)
    face = _bez((cx + lip * 0.2, top - 0.1), (cx - 0.02, top - 0.25), (cx + 0.02, G + 0.3), (foot, G), 22)
    pts = [(-1.0, G - 0.02)] + back + outer[1:] + inner[1:] + face[1:] + [(foot + 0.02, G - 0.02)]
    barrel = (cx + lip * 0.42, (top + tip[1]) / 2 - 0.05)
    return pts, (cx, top), tip, barrel, foot


def wave_frame(S, f, h=320, w=512, frames=WAVE_FRAMES):
    x, y = gridhw(h, w)  # x −1 ~ 1 · y −0.625 ~ 0.625
    aa = 2.0 / w
    N = Noise3(7300)
    rng = np.random.default_rng(7310 + f)
    G = GROUND
    pts, (cx, top), tip, barrel, foot = _wave_outline(f)
    body = _poly(h, w, pts)
    lit = wet(body, (h, w))
    hgt = np.clip((y - G) / max(top - G, 0.05), 0, 1)
    # 그늘: 아래 · 등은 짙은 바다 · 물마루와 입술은 빛이 비쳐 밝은 하늘빛 (얇은 물) · 통 안은 그늘
    thin = np.exp(-(((x - cx - 0.15) / 0.32) ** 2 + ((y - top + 0.05) / 0.22) ** 2))
    T = 0.3 + 0.34 * hgt ** 1.1 + 0.3 * thin + 0.07 * (N.fbm(x * 5, y * 5, 0.3 * f, 3) - 0.5) + 0.12 * lit
    if barrel is not None:
        T = T - 0.22 * np.exp(-(((x - barrel[0]) / 0.14) ** 2 + ((y - barrel[1]) / 0.16) ** 2))
    layers = [(S.main(0.3), ndimage.gaussian_filter(body, 5) * 0.3)]
    layers.append((S.main(np.clip(T, 0, 1)), body * 0.92))
    layers.append((S.accent(0.72), body * thin * 0.35))
    # 등의 결 (물면을 따라 누운 밝은 줄 · 거품 줄)
    lines = sstep(0.62, 0.8, N.fbm(x * 2.2 - 0.25 * f, (y - 0.5 * hgt) * 16, 1.0, 3)) * body * (x < cx) * (0.25 + 0.75 * hgt)
    layers.append((S.main(0.82), lines * 0.45))
    # 앞면 (통 뒷벽) 의 세로 결
    face = body * sstep(cx - 0.1, cx + 0.05, x) * (y < top - 0.05)
    strk = sstep(0.58, 0.82, N.fbm(x * 16, y * 2.0 - 0.3 * f, 0.5, 3))
    layers.append((S.main(0.75), face * strk * 0.45))
    # 물마루 · 입술 바깥 거품 (물면 바로 아래의 흰 띠 — 잡음으로 들쭉날쭉)
    surf_d = ndimage.distance_transform_edt(body > 0.5) / (max(h, w) / 2)
    crest_zone = sstep(cx - 0.5, cx - 0.1, x) * sstep(top - 0.3, top - 0.05, y)
    if tip is not None:
        crest_zone = np.maximum(crest_zone, sstep(cx - 0.05, cx + 0.1, x) * sstep(tip[1] - 0.08, tip[1] + 0.05, y))
    foam = np.exp(-(surf_d / 0.022) ** 2) * body * crest_zone * sstep(0.32, 0.55, N.fbm(x * 11, y * 11, 1.5 + 0.25 * f, 3))
    layers.append((S.accent(0.95), np.clip(foam * 1.4, 0, 1)))
    layers.append((WHITE, np.clip(foam * 1.7 - 0.45, 0, 1)))
    # 입술 끝 · 밑동의 흰 거품 덩이 (잡음 구름)
    blobs = np.zeros_like(x)
    if tip is not None:
        blobs = np.maximum(blobs, np.exp(-(((x - tip[0]) / 0.09) ** 2 + ((y - tip[1]) / 0.08) ** 2)))
    foot_y = G + 0.04
    kf = [0.25, 0.4, 0.55, 0.75, 0.8, 0.75, 1.0, 1.0][f]
    blobs = np.maximum(blobs, np.exp(-(((y - foot_y) / 0.045) ** 2)) * sstep(cx - 0.25, cx, x) * (1 - sstep(foot - 0.04, foot + 0.1, x)) * kf)
    if f == 6:  # 부서짐: 입술이 땅에 떨어져 앞에 크게 흰 거품이 터짐
        blobs = np.maximum(blobs, np.exp(-(((x - cx - 0.35) / 0.32) ** 2 + ((y - G - 0.18) / 0.22) ** 2)) * 1.2)
    if f == 7:  # 거품이 낮게 밀려 퍼짐
        blobs = np.maximum(blobs, np.exp(-((y - G - 0.06) / 0.08) ** 2) * sstep(-0.3, 0.1, x) * (1 - sstep(0.85, 0.98, x)) * 1.1)
    cloud = np.clip(blobs * 1.4 - 0.25, 0, 1) * sstep(0.3, 0.55, N.fbm(x * 9, y * 9, 2.0 + 0.3 * f, 4))
    layers.append((S.accent(0.9), cloud))
    layers.append((WHITE, np.clip(cloud * 1.4 - 0.3, 0, 1)))
    # 물보라 · 방울 (입술 끝에서 앞 · 위로, 부서질 때 크게)
    items = []
    nspr = [2, 4, 8, 12, 14, 12, 26, 10][f]
    for i in range(nspr):
        if f == 6:
            a = rng.uniform(0.25, math.pi - 0.4)
            px, py = cx + 0.35 + rng.uniform(0.15, 0.5) * math.cos(a), G + 0.15 + rng.uniform(0.2, 0.55) * math.sin(a)
            vx, vy = math.cos(a), math.sin(a)
        elif tip is not None:
            px, py = tip[0] + rng.uniform(-0.06, 0.12), tip[1] + rng.uniform(-0.04, 0.2)
            vx, vy = rng.uniform(0.3, 1.0), rng.uniform(-0.3, 0.7)
        else:
            px, py = cx + rng.uniform(-0.05, 0.15), top + rng.uniform(0.0, 0.1)
            vx, vy = rng.uniform(0.2, 0.8), rng.uniform(0.0, 0.6)
        items.append((px, py, rng.uniform(0.008, 0.017), vx, vy, 0.95))
    dr, dh = drops_layer(x, y, items, aa)
    layers += [(S.main(0.78), dr), (WHITE, dh * dr * 0.8)]
    # 물안개 (말린 입술 앞 · 부서질 때)
    if f >= 3:
        mx = tip[0] + 0.1 if tip is not None else cx + 0.35
        mist = np.exp(-(((x - mx) / 0.35) ** 2 + ((y - G - 0.3) / 0.3) ** 2)) * sstep(0.4, 0.75, N.fbm(x * 4, y * 4, f * 0.4, 3))
        layers.insert(1, (S.smoke(0.92), mist * [0, 0, 0, 0.2, 0.25, 0.25, 0.65, 0.45][f]))
    rgb, a = compose(layers, (h, w))
    rgb, a = bloom(rgb, a, (h, w), thresh=0.82, sigma=0.012, gain=0.25)
    return rgb, a * (1 - sstep(0.96, 0.995, np.abs(x)))


# ------------------------------------------------------------------ 앞모습 물벽 (512 × 320 · 8칸, 아래 끝 = 땅)

WALL_TOP = [-0.4, -0.15, 0.12, 0.3, 0.32, 0.3, 0.02, -0.42]


def wall_frame(S, f, h=320, w=512, frames=WALL_FRAMES):
    x, y = gridhw(h, w)
    aa = 2.0 / w
    N = Noise3(7400)
    rng = np.random.default_rng(7410 + f)
    top = WALL_TOP[f]
    side = np.clip(1 - (np.abs(x) / 0.96) ** 2.5, 0, 1)  # 가운데가 높고 양 끝으로 둥글게 낮아짐
    edge_y = GROUND + (top - GROUND) * side ** 0.28 + 0.03 * np.sin(x * 7 + f * 1.1) + 0.025 * (N.fbm(x * 5 + f * 0.3, 0.5, 0.3 * f, 3) - 0.5)
    body = (1 - sstep(edge_y - aa * 2, edge_y + aa * 2, y)) * sstep(GROUND - 0.03, GROUND, y) * (np.abs(x) < 0.97)
    hgt = np.clip((y - GROUND) / max(top - GROUND, 0.05), 0, 1)
    T = 0.26 + 0.38 * hgt + 0.1 * (N.fbm(x * 6, y * 3, 0.3 * f, 3) - 0.5)
    layers = [(S.main(0.3), ndimage.gaussian_filter(body, 6) * 0.3)]
    layers.append((S.main(np.clip(T, 0, 1)), body * 0.8))
    # 세로로 쏟아지는 결
    strk = sstep(0.55, 0.82, N.fbm(x * 26, y * 2 - 0.35 * f, 0.7, 3)) * body
    layers.append((S.main(0.8), strk * 0.45))
    # 마루의 흰 거품 띠 (쏟아질수록 두꺼움)
    thick = [0.02, 0.03, 0.04, 0.07, 0.08, 0.07, 0.12, 0.05][f]
    cap = np.exp(-((y - edge_y + thick * 0.5) / thick) ** 2) * body * sstep(0.35, 0.6, N.fbm(x * 12, y * 12, 1.0 + 0.2 * f, 3))
    layers.append((S.accent(0.95), np.clip(cap * 1.3, 0, 1)))
    layers.append((WHITE, np.clip(cap * 1.6 - 0.5, 0, 1)))
    # 밑동 거품
    foot = np.exp(-((y - GROUND - 0.03) / 0.045) ** 2) * body * sstep(0.35, 0.62, N.fbm(x * 9, y * 9, 3.0 + 0.3 * f, 3))
    layers.append((S.accent(0.9), foot * 0.85))
    items = []
    for i in range([0, 4, 8, 14, 16, 14, 26, 8][f]):
        px = rng.uniform(-0.85, 0.85)
        py = (top if f < 6 else GROUND + 0.2) + rng.uniform(-0.05, 0.18 if f < 6 else 0.5)
        items.append((px, py, rng.uniform(0.008, 0.017), rng.uniform(-0.3, 0.3), rng.uniform(0.2, 1.0), 0.95))
    dr, dh = drops_layer(x, y, items, aa)
    layers += [(S.main(0.75), dr), (WHITE, dh * dr * 0.8)]
    if f >= 5:
        mist = np.exp(-((y - GROUND - 0.3) / 0.35) ** 2) * side * sstep(0.4, 0.75, N.fbm(x * 4, y * 4, f * 0.4, 3))
        layers.insert(1, (S.smoke(0.9), mist * [0, 0, 0, 0, 0, 0.25, 0.6, 0.45][f]))
    rgb, a = compose(layers, (h, w))
    rgb, a = bloom(rgb, a, (h, w), thresh=0.8, sigma=0.015, gain=0.3)
    return rgb, a


# ------------------------------------------------------------------ 물보라 왕관 (256 · 8칸 — 세움, 아래 끝 = 땅 y −0.95)

def splash_frame(S, f, n=256, frames=SPLASH_FRAMES):
    """옆에서 본 물보라 왕관: 바닥에서 벌어지며 솟는 물막 (속이 비친 잔 — 양 벽은 짙고 가운데는 옅음) · 테두리의 흰 거품 고리 · 테에서 위 · 바깥으로 뻗는
    손가락 (끝에 방울 → 4칸부터 떨어져 날아감) · 가운데 되튀는 물줄기 (3 ~ 6) · 바닥 물결 고리 · 물안개"""
    x, y = grid(n)
    aa = 2.0 / n
    N = Noise3(7500)
    rng = np.random.default_rng(7501)
    g0 = -0.95
    u = f / (frames - 1)
    hc = [0.14, 0.46, 0.72, 0.8, 0.68, 0.46, 0.22, 0.08][f]
    r1 = [0.3, 0.4, 0.5, 0.58, 0.64, 0.68, 0.7, 0.72][f]
    b0 = 0.2
    sheet_k = [0.85, 0.8, 0.75, 0.68, 0.55, 0.4, 0.22, 0.1][f]
    flen = [0.0, 0.12, 0.24, 0.3, 0.22, 0.1, 0.0, 0.0][f]
    col_h = [0.0, 0.0, 0.0, 0.3, 0.6, 0.8, 0.55, 0.2][f]
    layers = []
    # 물안개 (바닥)
    mist = np.exp(-((x / (0.5 + 0.35 * u)) ** 2 + ((y - g0 - 0.2) / 0.25) ** 2)) * sstep(0.35, 0.7, N.fbm(x * 4, y * 4, f * 0.4, 3))
    layers.append((S.smoke(0.92), mist * 0.55 * sstep(0.0, 0.3, u) * (1 - 0.6 * u)))
    # 바닥 물결 고리 (납작한 타원)
    rr = 0.3 + 0.62 * u
    ring = np.exp(-((np.hypot(x / rr, (y - g0 - 0.02) / (rr * 0.16)) - 1) / 0.1) ** 2)
    layers.append((S.accent(0.88), ring * 0.75 * (1 - sstep(0.7, 1.0, u))))
    # 물막 (잔): 바닥 반폭 b0 → 테 반폭 r1 (높이 hc). 벽 가까이 짙고 (물을 비스듬히 봄) 가운데는 옅음
    top_y = g0 + hc
    q = np.clip((y - g0) / max(hc, 1e-3), 0, 1)
    half = b0 + (r1 - b0) * q ** 0.8
    inside = (1 - sstep(half - aa * 2, half + aa * 2, np.abs(x))) * sstep(g0 - 0.01, g0 + 0.01, y) * (1 - sstep(top_y - aa * 2, top_y + aa * 2, y))
    wall = np.exp(-((np.abs(x) - half) / 0.05) ** 2) * inside
    grain = N.fbm(x * 8, y * 5 - 0.4 * f, 1.0, 3)
    layers.append((S.main(np.clip(0.55 + 0.25 * q + 0.1 * (grain - 0.5), 0, 1)), inside * 0.42 * sheet_k))
    layers.append((S.main(0.66), wall * 0.85 * sheet_k))
    layers.append((S.accent(0.85), wall * sstep(0.6, 0.95, q) * 0.7 * sheet_k))
    # 테 (거품 고리 — 앞쪽 반은 밝게)
    rim = np.exp(-((np.hypot(x / max(r1, 1e-3), (y - top_y) / (r1 * 0.2)) - 1) / 0.07) ** 2) * (hc > 0.05)
    front = sstep(-0.01, 0.02, top_y - y + 0.0) * 0.4 + 0.6
    rim *= sstep(0.3, 0.55, N.fbm(x * 12, y * 12, 2.0 + 0.3 * f, 3)) * front
    layers.append((S.accent(0.95), np.clip(rim * 1.3, 0, 1) * sheet_k))
    layers.append((WHITE, np.clip(rim * 1.5 - 0.5, 0, 1) * sheet_k))
    # 손가락 (테에서 위 · 바깥으로) · 끝 방울
    fingers = np.zeros_like(x)
    drops = []
    for i in range(12):
        a = i * 2 * math.pi / 12 + rng.uniform(-0.15, 0.15)
        px, py = r1 * math.cos(a), top_y + r1 * 0.2 * math.sin(a)
        ox = math.cos(a)
        L = flen * rng.uniform(0.7, 1.15)
        dx, dy = ox * 0.55, 1.0
        dl = math.hypot(dx, dy)
        dx, dy = dx / dl, dy / dl
        ww = 0.03 * (0.75 + 0.25 * math.sin(a))  # 앞 (sin > 0 은 뒤 — 위에서 볼 때) 은 조금 가늘게
        if L > 0.02:
            fingers = np.maximum(fingers, taper(x, y, [(px, py), (px + dx * L * 0.6, py + dy * L * 0.6 - 0.02 * ox), (px + dx * L, py + dy * L - 0.05)], ww, ww * 0.4, aa))
            drops.append((px + dx * L * 1.08, py + dy * L * 1.02, ww * 0.85, dx, dy, 0.95))
        if f >= 4:
            fly = (f - 3.5) * 0.12
            L0 = 0.28
            hx, hy = px + dx * L0 + dx * fly * 1.6, py + dy * L0 + 0.35 * fly - 2.2 * fly * fly
            drops.append((hx, hy, 0.024 * (1 - 0.35 * u), dx, dy - 4 * fly, float(1 - sstep(0.75, 1.0, u))))
    lit = wet(fingers, n)
    layers.append((S.main(np.clip(0.62 + 0.3 * lit, 0, 1)), fingers * 0.95))
    layers.append((S.accent(0.9), fingers * sstep(0.5, 0.9, lit) * 0.7))
    # 가운데 되튀는 물줄기
    if col_h > 0:
        col = taper(x, y, [(0, g0), (0.0, g0 + col_h * 0.55), (0.01, g0 + col_h)], 0.06, 0.028, aa)
        lc = wet(col, n)
        layers.append((S.main(np.clip(0.62 + 0.3 * lc, 0, 1)), col * 0.95))
        layers.append((S.accent(0.9), col * sstep(0.5, 0.9, lc) * 0.7))
        drops.append((0.01, g0 + col_h + 0.06, 0.04, 0.0, 1.0 - 0.4 * (f - 3), 0.95))
    bd, hd = drops_layer(x, y, drops, aa)
    layers += [(S.main(0.72), bd), (WHITE, hd * bd * 0.85)]
    if f <= 1:  # 처음 튐 — 흰 번쩍
        layers.append((WHITE, np.exp(-((x / 0.3) ** 2 + ((y - g0 - 0.1) / 0.12) ** 2)) * (0.85 - 0.45 * f)))
    rgb, a = compose(layers, n)
    rgb, a = bloom(rgb, a, n, thresh=0.8, sigma=0.02, gain=0.35)
    return rgb, a * (1 - sstep(0.96, 0.995, np.maximum(np.abs(x), np.abs(y))))


# ------------------------------------------------------------------ 물 구슬 (256 · 10칸 되풀이 — charge 자리)

def orb_frame(S, f, n=256, frames=ORB_FRAMES):
    x, y = grid(n)
    aa = 2.0 / n
    r = np.hypot(x, y)
    th = np.arctan2(y, x)
    N = Noise3(7600)
    ph = f / frames
    R = 0.5 * (1 + 0.03 * math.sin(ph * 2 * math.pi * 2))
    wob = 0.02 * np.sin(th * 3 + ph * 2 * math.pi) + 0.015 * np.sin(th * 5 - ph * 2 * math.pi * 2)
    rr = R * (1 + wob)
    body = 1 - sstep(rr - aa * 1.5, rr + aa * 1.5, r)
    q = np.clip(r / rr, 0, 1)
    # 속에서 도는 물살 (나선 · 칸마다 돎)
    swirl = 0.5 + 0.5 * np.cos(3 * (th + 1.8 * q) - ph * 2 * math.pi)
    inner = sstep(0.55, 0.9, swirl) * (1 - q ** 3)
    T = 0.36 + 0.3 * (1 - q ** 2) + 0.18 * inner + 0.08 * (N.fbm(x * 4, y * 4, ph * 3, 3) - 0.5)
    rim = np.exp(-((q - 0.94) / 0.06) ** 2) * body
    caustic = np.exp(-(((x + 0.05) / 0.22) ** 2 + ((y + 0.22) / 0.12) ** 2)) * body
    spec = np.exp(-(((x + 0.18) / 0.1) ** 2 + ((y - 0.22) / 0.06) ** 2)) * body
    layers = [(S.main(0.6), np.exp(-(r / 0.75) ** 2) * 0.3)]
    layers.append((S.main(np.clip(T, 0, 1)), body * 0.9))
    layers.append((S.accent(0.85), inner * body * 0.5))
    layers.append((S.main(0.2), rim * 0.7))
    layers.append((S.accent(0.9), np.clip(caustic * 1.2, 0, 1) * 0.7))
    layers.append((WHITE, np.clip(spec * 1.6, 0, 1)))
    # 둘레를 도는 방울 셋
    items = []
    for i in range(3):
        a = ph * 2 * math.pi + i * 2 * math.pi / 3
        rr2 = 0.72 + 0.06 * math.sin(a * 2)
        items.append((rr2 * math.cos(a), rr2 * math.sin(a) * 0.8, 0.045, -math.sin(a), math.cos(a) * 0.8, 0.95))
    dr, dh = drops_layer(x, y, items, aa)
    layers += [(S.main(0.7), dr), (WHITE, dh * dr * 0.8)]
    rgb, a = compose(layers, n)
    rgb, a = bloom(rgb, a, n, thresh=0.78, sigma=0.03, gain=0.4)
    return rgb, a * (1 - sstep(0.92, 0.99, r))


# ------------------------------------------------------------------ 구르는 물방울 (128 · 8칸 — shard 자리)

def drop_frames(S, n=128, frames=DROP_FRAMES):
    x, y = grid(n)
    aa = 2.0 / n
    out = []
    for f in range(frames):
        a = f / frames * 2 * math.pi
        bd, hd = drops_layer(x, y, [(0.1 * math.cos(a), 0.1 * math.sin(a), 0.32, -math.cos(a), -math.sin(a), 1.0)], aa)
        r = np.hypot(x, y)
        rgb, al = compose([(S.main(0.5), np.exp(-(r / 0.62) ** 2) * 0.3), (S.main(0.58), bd), (S.accent(0.9), hd * bd * 0.9)], n)
        out.append(to_img(rgb, al * (1 - sstep(0.9, 0.99, np.maximum(np.abs(x), np.abs(y))))))
    return out


# ------------------------------------------------------------------ 밝은 비구름 (384 × 192 · 8칸 — JobFx.cloud 차례)

def cloud_frame(S, f, h=192, w=384, frames=CLOUD_FRAMES):
    x, y = gridhw(h, w)  # x −1 ~ 1 · y −0.5 ~ 0.5
    N = Noise3(7700)
    grow = [0.55, 0.8, 1.0, 1.0, 1.0, 1.0, 1.05, 1.1][f]
    k = [0.65, 0.9, 1, 1, 1, 1, 0.6, 0.28][f]
    drift = [0.0, 0.0, 0.0, 0.03, 0.05, 0.03, 0.0, 0.0][f]
    puffs = [(-0.56, -0.04, 0.3), (-0.22, 0.09, 0.37), (0.18, 0.07, 0.36), (0.54, -0.03, 0.3), (-0.8, -0.13, 0.19), (0.8, -0.12, 0.2), (0.0, -0.1, 0.33),
             (-0.38, 0.2, 0.2), (0.36, 0.19, 0.21)]
    body = np.zeros_like(x)
    lit = np.zeros_like(x)
    for i, (cx, cy, r) in enumerate(puffs):
        cx = cx * grow + drift * math.sin(i * 1.7 + f)
        r = r * grow * 0.95 * (1 + 0.04 * math.sin(i * 2.3 + f * 1.4))
        d = np.hypot((x - cx) / r, (y - cy) / (r * 0.8))
        sph = np.sqrt(np.clip(1 - d * d, 0, 1))
        body = np.maximum(body, sph)
        lit = np.maximum(lit, sph * np.clip(0.55 + 0.55 * ((y - cy) / r) - 0.15 * ((x - cx) / r), 0, 1))
    fine = N.fbm(x * 4 + 0.25 * f, y * 4, 0.2 * f, 4)
    fluff = N.fbm(x * 11 - 0.2 * f, y * 11, 1.3 + 0.15 * f, 3)
    dens = body * (0.82 + 0.36 * fine) + 0.22 * (fluff - 0.5) - 0.25 * (f >= 6) * (f - 5) / 2
    alpha = sstep(0.08, 0.42, dens) * k
    # 밑 (옅은 하늘빛 그늘) → 위 (해를 받은 흰빛) — 먹구름과 다르게 밝게
    under = sstep(0.0, -0.22, y)
    tone = np.clip(0.88 + 0.12 * lit + 0.05 * (fine - 0.5) - 0.1 * under, 0, 1)
    layers = [(S.main(np.clip(tone, 0, 1)), alpha)]
    # 속빛 (구름 속에서 은은히 빛남) · 위 테 흰빛
    glow = np.exp(-((x / 0.55) ** 2 + ((y - 0.02) / 0.22) ** 2)) * alpha
    layers.append((S.accent(0.9), glow * 0.35 * (1 if 2 <= f <= 5 else 0.6)))
    rim = alpha * sstep(0.55, 0.95, lit) * (1 - under)
    layers.append((WHITE, rim * 0.55))
    rgb, a = compose(layers, (h, w))
    rgb, a = bloom(rgb, a, (h, w), thresh=0.82, sigma=0.02, gain=0.25)
    return rgb, a * (1 - sstep(0.94, 1.0, np.abs(x))) * (1 - sstep(0.46, 0.5, np.abs(y)))


# ------------------------------------------------------------------ 빗줄기 다발 (128 × 256 · 4칸 되풀이 — 세움)

def rain_frame(S, f, h=256, w=128, frames=RAIN_FRAMES):
    x, y = gridhw(h, w)  # x −0.5 ~ 0.5 · y −1 ~ 1
    aa = 2.0 / h
    rng = np.random.default_rng(7800)
    streak = np.zeros_like(x)
    core = np.zeros_like(x)
    for i in range(20):
        cx = rng.uniform(-0.42, 0.42)
        L = rng.uniform(0.26, 0.48)
        y0 = rng.uniform(-1, 1)
        wd = rng.uniform(0.014, 0.022)
        # 칸마다 한 주기의 1/4 (높이 2) 만큼 내려옴 — 위로 감싸 이음매 없음
        yc = ((y0 - f * 2.0 / frames + 1) % 2.0) - 1
        for off in (-2.0, 0.0, 2.0):
            ty = yc + off
            d = np.abs(x - cx)
            along = (y - (ty - L / 2)) / L  # 0 = 아래 끝 (앞) · 1 = 위 끝 (꼬리)
            band = sstep(-0.05, 0.05, along) * (1 - sstep(0.95, 1.05, along))
            fall = np.clip(1 - along, 0, 1) ** 0.6
            m = (1 - sstep(wd - aa, wd + aa, d)) * band * fall
            streak = np.maximum(streak, m)
            core = np.maximum(core, (1 - sstep(wd * 0.4 - aa, wd * 0.4 + aa, d)) * band * fall * sstep(0.0, 0.25, 1 - along))
    ends = sstep(1.0, 0.75, np.abs(y))
    layers = [(S.main(0.84), streak * ends), (WHITE, core * ends)]
    rgb, a = compose(layers, (h, w))
    rgb, a = bloom(rgb, a, (h, w), thresh=0.7, sigma=0.012, gain=0.5)
    return rgb, a * (1 - sstep(0.46, 0.5, np.abs(x)))


# ------------------------------------------------------------------ 빗방울 물결 (256 · 8칸 — 땅에 누움)

def ripple_frame(S, f, n=256, frames=RIPPLE_FRAMES):
    x, y = grid(n)
    aa = 2.0 / n
    r = np.hypot(x, y)
    N = Noise3(7900)
    layers = []
    for j, (t0, gain) in enumerate(((0, 1.0), (1.5, 0.75), (3, 0.55))):
        t = f - t0
        if t < 0:
            continue
        u = t / (frames - 1 - t0 * 0.5)
        rr = 0.12 + 0.8 * u
        wd = 0.025 + 0.02 * u
        fade = (1 - sstep(0.55, 1.0, u)) * gain
        ring = np.exp(-((r - rr) / wd) ** 2) * (0.85 + 0.3 * (N.fbm(x * 6, y * 6, f * 0.3 + j, 2) - 0.5))
        inner = np.exp(-((r - rr + wd * 1.8) / (wd * 0.8)) ** 2)
        layers += [(S.main(0.55), inner * 0.35 * fade), (S.main(0.86), ring * 0.85 * fade), (WHITE, ring * sstep(0.55, 0.9, ring) * 0.6 * fade)]
    if f <= 1:
        # 가운데 튀는 방울 · 번쩍
        bd, hd = drops_layer(x, y, [(0.0, 0.05 + 0.08 * f, 0.07 - 0.02 * f, 0.0, 1.0, 1.0)], aa)
        layers += [(S.main(0.75), bd), (WHITE, hd * bd * 0.9), (WHITE, np.exp(-(r / 0.12) ** 2) * (0.7 - 0.4 * f))]
    rgb, a = compose(layers, n)
    return rgb, a * (1 - sstep(0.95, 1.0, r))


# ------------------------------------------------------------------ 물의 장막 (224 × 320 · 8칸 — 세움, 몸을 감쌈)

def veil_frame(S, f, h=320, w=224, frames=VEIL_FRAMES):
    x, y = gridhw(h, w)  # x −0.7 ~ 0.7 · y −1 ~ 1
    aa = 2.0 / h
    N = Noise3(8000)
    rng = np.random.default_rng(8001 + f)
    rx, ry = 0.62, 0.95
    th = np.arctan2(y / ry, x / rx)
    ph = (f - 2) / 4.0 if 2 <= f <= 5 else 0.0
    wob = 0.015 * np.sin(th * 4 + ph * 2 * math.pi) + 0.01 * np.sin(th * 7 - ph * 2 * math.pi)
    d = np.hypot(x / rx, y / ry) - wob
    shell = 1 - sstep(1 - aa * 2, 1 + aa * 2, d)
    q = np.clip(d, 0, 1)
    # 솟아 감쌈 (0 ~ 1): 아래에서 위로 채워짐
    fill = [-0.25, 0.55, 1.2, 1.2, 1.2, 1.2, 1.2, 1.2][f]
    risen = 1 - sstep(fill - 0.08, fill + 0.08, y)
    k = [0.8, 0.95, 1, 1, 1, 1, 0.75, 0.0][f]
    layers = []
    if f <= 5:
        # 막 (가운데는 거의 비침 · 테는 짙음 — 물을 비스듬히 봄)
        film = shell * (0.08 + 0.55 * q ** 4) * risen * k
        bands = 0.5 + 0.5 * np.sin(y * 9 - ph * 2 * math.pi * 2 + 1.5 * N.fbm(x * 3, y * 3, ph, 2))
        flow = shell * sstep(0.55, 0.95, bands) * (0.06 + 0.5 * q ** 2) * risen * k
        rim = np.exp(-((d - 0.97) / 0.035) ** 2) * risen * k
        spin = np.exp(-(((th - (0.9 + ph * 2 * math.pi)) % (2 * math.pi) - math.pi) / 0.35) ** 2) * rim
        spec = np.exp(-(((x + 0.3) / 0.08) ** 2 + ((y - 0.55) / 0.16) ** 2)) * shell * risen * k
        layers += [(S.main(0.6), film), (S.main(0.82), flow * 0.8), (S.main(0.9), rim * 0.9), (S.accent(0.92), np.clip(spin * 1.4, 0, 1)),
                   (WHITE, np.clip(spec * 1.2 + rim * 0.25, 0, 1))]
        if f <= 1:
            # 솟는 물 끝 (흰 거품 띠)
            crest = np.exp(-((y - fill) / 0.05) ** 2) * shell
            layers.append((WHITE, crest * 0.7))
        # 둘레를 도는 작은 방울
        items = []
        for i in range(5):
            a = ph * 2 * math.pi + i * 2 * math.pi / 5 + 0.4
            items.append((rx * 1.02 * math.cos(a), ry * 0.9 * math.sin(a) * 0.6 - 0.1, 0.025, -math.sin(a), math.cos(a) * 0.6, 0.9 * (f >= 1)))
        bd, hd = drops_layer(x, y, items, aa)
        layers += [(S.main(0.72), bd * k), (WHITE, hd * bd * 0.8 * k)]
    else:
        # 깨짐 (6): 위에서 갈라져 방울로 · (7) 떨어지며 흐려짐
        items = []
        for i in range(26):
            a = rng.uniform(0, 2 * math.pi)
            px, py = rx * math.cos(a), ry * math.sin(a)
            out = 0.08 if f == 6 else 0.2
            fall = 0.0 if f == 6 else 0.25
            items.append((px * (1 + out), py * (1 + out * 0.5) - fall, rng.uniform(0.02, 0.04), math.cos(a), math.sin(a) - (0 if f == 6 else 2), 0.95 if f == 6 else 0.6))
        bd, hd = drops_layer(x, y, items, aa)
        rim = np.exp(-((d - 0.97) / 0.05) ** 2) * sstep(0.2, -0.4, y) * (f == 6)
        layers += [(S.main(0.8), rim * 0.6), (S.main(0.72), bd), (WHITE, hd * bd * 0.85)]
        if f == 6:
            layers.append((WHITE, np.exp(-((x / 0.5) ** 2 + ((y - 0.8) / 0.2) ** 2)) * 0.5))
    rgb, a = compose(layers, (h, w))
    rgb, a = bloom(rgb, a, (h, w), thresh=0.8, sigma=0.02, gain=0.35)
    return rgb, a * (1 - sstep(0.66, 0.7, np.abs(x)))


FRAMES = {
    "vortex": (VORTEX_FRAMES, vortex_frame),
    "jet": (JET_FRAMES, jet_frame),
    "wave": (WAVE_FRAMES, wave_frame),
    "wall": (WALL_FRAMES, wall_frame),
    "splash": (SPLASH_FRAMES, splash_frame),
    "orb": (ORB_FRAMES, orb_frame),
    "cloud": (CLOUD_FRAMES, cloud_frame),
    "rain": (RAIN_FRAMES, rain_frame),
    "ripple": (RIPPLE_FRAMES, ripple_frame),
    "veil": (VEIL_FRAMES, veil_frame),
}


def frames_of(name, S):
    if name == "drop":
        return drop_frames(S)
    n, fn = FRAMES[name]
    return [to_img(*fn(S, f)) for f in range(n)]


def sprites(S, names=("vortex", "jet", "wave", "wall", "splash", "cloud", "rain", "ripple", "veil")):
    """물 묶음에만 있는 그림판 (orb · drop 은 charge · shard 자리 — element.frames_of, geyser · pool 은 hex.py)"""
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
        S = STYLES["water"]
        names = sys.argv[sys.argv.index("--only") + 1].split(",") if "--only" in sys.argv else list(FRAMES) + ["drop"]
        preview({k: frames_of(k, S) for k in names}, out)
