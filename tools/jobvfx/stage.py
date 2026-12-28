"""2026-12-28 속이는 자의 기록 연출 강화 (사용자 "로키 룬 리메이크" → 카드 "따로 두고 연출만 강화"): 로키의 무대 그림 묶음 lk (원래 색 그대로 —
환영 묶음에 넣었더니 도트 팔레트가 진홍 벨벳을 자홍 · 청록으로 바꿨음, CI 52200272110).

예전 거짓의 막은 붉은 먼지 기둥 (바닐라 dust — 얼룩진 네모 점이 화면 곳곳에 튐), 거울 가면은 작은 균열 그림 (rift) 이었음 → 칠한 그림으로.

- curtain (128 × 256 · 2칸, 면이 dir — 서버가 무대 둘레에 세워 가운데를 보게 함): 진홍 벨벳 막 — 세로 주름 (골 셋 · 마루 빛 · 골 그늘) · 위 금빛 단 · 술 장식 ·
  밑단 금줄 · 밑동의 분홍 공허 빛. 1 = 주름이 조금 일렁임 (서버가 0 · 1 을 번갈아)
- lmask (128 · 6칸, 카메라를 봄): 로키의 반쪽 가면 — 왼쪽 흰 사기 · 오른쪽 공허의 검보라 (분홍 실금) · 가운데 금빛 금 · 분홍 빛 눈 · 찢어진 웃음 · 이마 금 테.
  0 나타남 (번쩍 고리) · 1 · 2 숨 쉬듯 (눈빛) · 3 할큄 (눈 · 웃음이 타오름) · 4 금이 퍼짐 · 5 조각으로 깨짐

  cd tools && python3 -m jobvfx.stage --preview 폴더
"""
import math
import sys

import numpy as np

from .base import H, WHITE, bloom, compose, preview, sstep, to_img
from .element import STYLES

CURTAIN_FRAMES = 2
LMASK_FRAMES = 6
GOLD = H("#F2C35A")
GOLD_HI = H("#FFF0C0")
GOLD_LO = H("#7A4A0E")
VELVET = [H("#160206"), H("#33050E"), H("#5E0B19"), H("#8E1426"), H("#BC2036"), H("#E04A5C")]
PORCELAIN = [H("#6E6478"), H("#A89EB4"), H("#D8D2E2"), H("#F6F2FA"), H("#FFFFFF")]
VOID = [H("#0A0312"), H("#1C0830"), H("#34104E"), H("#561A78")]
PINK = H("#FF5CC8")
PINK_HI = H("#FFC8EE")


def S0():
    return STYLES["illusion"]


def lerp_ramp(cols, v):
    v = np.clip(v, 0, 1) * (len(cols) - 1)
    i = np.clip(np.floor(v).astype(int), 0, len(cols) - 2)
    t = (v - i)[..., None]
    c = np.array(cols)
    return c[i] * (1 - t) + c[i + 1] * t


def rect(w, h, ya):
    """x ∈ [−1, 1] · y ∈ [−ya, ya] (위가 +)"""
    xs = (np.arange(w) + 0.5) / w * 2 - 1
    ys = ((np.arange(h) + 0.5) / h * 2 - 1) * ya
    x, y = np.meshgrid(xs, -ys)
    return x, y


# ------------------------------------------------------------------ 진홍 벨벳 막

def curtain_frame(S, f, w=128, h=256):
    x, y = rect(w, h, 2.0)
    aa = 2.0 / w
    sway = 0.0 if f == 0 else 0.55
    ph = x * math.pi * 3.0 + sway * np.sin(y * 1.3 + 0.6)
    fold = 0.5 + 0.5 * np.cos(ph)  # 1 = 마루 · 0 = 골
    v = 0.18 + 0.62 * fold ** 1.4 + 0.12 * np.exp(-((fold - 0.92) / 0.06) ** 2)
    v = v - 0.1 * sstep(-0.6, -1.8, y) - 0.06 * sstep(1.2, 1.9, y)  # 아래 · 위 끝 조금 어둡게
    body = (1 - sstep(0.97 - aa, 0.97 + aa, np.abs(x))) * (1 - sstep(1.97 - aa, 1.97 + aa, np.abs(y)))
    layers = [(lerp_ramp(VELVET, v), body)]
    # 결 (가는 세로 실 · 벨벳의 반짝임)
    sheen = np.exp(-((fold - 0.97) / 0.02) ** 2) * (0.25 + 0.2 * np.sin(y * 9.0 + x * 2))
    layers.append((H("#FF8A98"), np.clip(sheen, 0, 1) * body * 0.55))
    # 위 금빛 단 (y 1.62 ~ 1.97) · 아래 물결 술
    val = sstep(1.62 - aa, 1.62 + aa, y) * body
    gv = 0.45 + 0.4 * np.exp(-((y - 1.86) / 0.05) ** 2) - 0.25 * np.exp(-((y - 1.7) / 0.03) ** 2)
    layers.append((lerp_ramp([GOLD_LO, GOLD, GOLD_HI], gv), val))
    scal = 1.62 - 0.12 * (0.5 + 0.5 * np.cos(x * math.pi * 6.0))
    fringe = sstep(scal - aa, scal + aa, y) * (1 - val) * body
    layers.append((GOLD, fringe * 0.95))
    tass = np.zeros_like(x)
    for tx in np.linspace(-0.83, 0.83, 6):
        tass = np.maximum(tass, (1 - sstep(0.035 - aa, 0.035 + aa, np.abs(x - tx))) * (y < 1.5) * (y > 1.18))
        tass = np.maximum(tass, 1 - sstep(0.07 - aa, 0.07 + aa, np.hypot(x - tx, (y - 1.16) * 0.8)))
    layers += [(GOLD_LO, tass * body), (GOLD, tass * body * 0.85)]
    # 밑단 금줄 · 밑동 분홍 공허 빛
    hem = np.exp(-((y + 1.84) / 0.025) ** 2) * body
    layers.append((GOLD_HI, np.clip(hem, 0, 1) * 0.9))
    glow = np.exp(-(y + 2.0) / 0.32) * body
    layers += [(PINK, np.clip(glow, 0, 1) * 0.55), (PINK_HI, np.clip(glow - 0.6, 0, 1) * 0.7)]
    rgb, a = compose(layers, (h, w))
    return rgb, a


# ------------------------------------------------------------------ 로키의 반쪽 가면

def lmask_frame(S, f, n=128):
    x, y = rect(n, n, 1.0)
    aa = 2.2 / n
    rng = np.random.default_rng(271)
    cx, cy, rx, ry = 0.0, 0.04, 0.6, 0.78
    e = np.hypot((x - cx) / rx, (y - cy) / ry)
    face = 1 - sstep(1 - aa * 2, 1 + aa * 2, e)
    left = face * (x < 0.0)
    right = face * (x >= 0.0)
    # 눈 구멍 (아몬드) · 웃음 (오른쪽에 찢어짐)
    eyes = np.zeros_like(x)
    for ex in (-0.26, 0.26):
        ed = np.hypot((x - ex) / 0.17, (y - 0.12) / (0.075 + 0.03 * (ex > 0)))
        eyes = np.maximum(eyes, 1 - sstep(1 - aa * 6, 1 + aa * 6, ed))
    gx = np.clip((x - 0.02) / 0.42, 0, 1)
    grin_y = -0.36 + 0.16 * gx ** 1.6
    grin = (1 - sstep(0.03 + 0.04 * (1 - gx), 0.045 + 0.04 * (1 - gx), np.abs(y - grin_y))) * (x > 0.02) * (x < 0.48)
    shade = 0.55 + 0.35 * np.clip(1 - np.hypot(x + 0.25, y - 0.35) / 0.9, 0, 1) - 0.25 * sstep(0.7, 1.0, e)
    layers = [(lerp_ramp(PORCELAIN, shade), left * (1 - eyes)),
              (lerp_ramp(VOID, 0.35 + 0.45 * np.clip(1 - e, 0, 1)), right * (1 - eyes))]
    # 오른쪽 분홍 실금 (공허 — 2 · 3 칸에 밝게)
    veins = np.zeros_like(x)
    for k in range(7):
        a0 = rng.uniform(-1.1, 1.1)
        px, py = 0.02, rng.uniform(-0.5, 0.55)
        for s in range(9):
            a0 += rng.uniform(-0.6, 0.6)
            qx, qy = px + 0.07 * math.cos(a0), py + 0.07 * math.sin(a0)
            t = np.clip(((x - px) * (qx - px) + (y - py) * (qy - py)) / max((qx - px) ** 2 + (qy - py) ** 2, 1e-9), 0, 1)
            d = np.hypot(x - (px + t * (qx - px)), y - (py + t * (qy - py)))
            veins = np.maximum(veins, np.exp(-(d / 0.011) ** 2) * (1 - s / 10))
            px, py = qx, qy
    vk = {0: 0.5, 1: 0.6, 2: 0.95, 3: 1.0, 4: 1.0, 5: 0.6}[f]
    layers.append((PINK, np.clip(veins * right * vk, 0, 1)))
    # 가운데 금빛 금 (지그재그)
    pts = [(0.0, 0.82), (-0.04, 0.5), (0.04, 0.22), (-0.03, -0.08), (0.05, -0.4), (0.0, -0.78)]
    seam = np.zeros_like(x)
    for (ax, ay), (bx, by) in zip(pts, pts[1:]):
        t = np.clip(((x - ax) * (bx - ax) + (y - ay) * (by - ay)) / ((bx - ax) ** 2 + (by - ay) ** 2), 0, 1)
        seam = np.maximum(seam, 1 - sstep(0.012, 0.024, np.hypot(x - (ax + t * (bx - ax)), y - (ay + t * (by - ay)))))
    layers += [(GOLD, seam * face), (GOLD_HI, seam * face * 0.5)]
    # 이마 금 테
    brow = np.exp(-((e - 0.93) / 0.025) ** 2) * (y > 0.25)
    layers.append((GOLD, np.clip(brow, 0, 1) * 0.95))
    # 눈 · 웃음 빛
    ek = {0: 0.7, 1: 0.75, 2: 1.0, 3: 1.35, 4: 1.0, 5: 0.5}[f]
    gk = {0: 0.4, 1: 0.5, 2: 0.6, 3: 1.25, 4: 0.8, 5: 0.4}[f]
    layers += [(PINK, np.clip(eyes * ek, 0, 1)), (PINK_HI, np.clip(eyes * (ek - 0.55), 0, 1)),
               (PINK, np.clip(grin * gk, 0, 1)), (PINK_HI, np.clip(grin * (gk - 0.6), 0, 1))]
    # 4 · 5: 금이 퍼짐 → 조각
    if f >= 4:
        cracks = np.zeros_like(x)
        for k in range(9):
            a0 = k * 2 * math.pi / 9 + rng.uniform(-0.2, 0.2)
            px, py = 0.0, 0.05
            for s in range(7):
                a0 += rng.uniform(-0.35, 0.35)
                qx, qy = px + 0.13 * math.cos(a0), py + 0.13 * math.sin(a0)
                t = np.clip(((x - px) * (qx - px) + (y - py) * (qy - py)) / ((qx - px) ** 2 + (qy - py) ** 2), 0, 1)
                d = np.hypot(x - (px + t * (qx - px)), y - (py + t * (qy - py)))
                cracks = np.maximum(cracks, 1 - sstep(0.008, 0.02, d))
                px, py = qx, qy
        layers += [(PINK_HI, cracks * face), (WHITE, cracks * face * 0.6)]
    rgb, a = compose(layers, n)
    if f == 5:
        # 조각: 보로노이 칸마다 바깥으로 밀린 듯 빈 틈 · 몇 칸은 빠짐
        seeds = rng.uniform(-0.75, 0.75, (16, 2))
        dd = np.stack([np.hypot(x - sx, y - sy) for sx, sy in seeds], -1)
        srt = np.sort(dd, -1)
        gapm = sstep(0.012, 0.03, srt[..., 1] - srt[..., 0])
        cell = np.argmin(dd, -1)
        keep = np.isin(cell, [i for i in range(16) if i % 4 != 1])
        a = a * gapm * keep * 0.9
    # 0: 나타남 — 둘레 번쩍 고리
    if f == 0:
        ring = np.exp(-((np.hypot(x, y * 0.9) - 0.9) / 0.05) ** 2)
        rgb, a = compose([(rgb, a), (PINK_HI, np.clip(ring, 0, 1) * 0.9), (WHITE, np.clip(ring - 0.5, 0, 1))], n)
    rgb, a = bloom(rgb, a, n, thresh=0.7, sigma=0.03, gain=0.55)
    return rgb, a * (1 - sstep(0.96, 1.0, np.maximum(np.abs(x), np.abs(y))))


def frames_of(name, S=None):
    S = S or S0()
    if name == "curtain":
        return [to_img(*curtain_frame(S, f)) for f in range(CURTAIN_FRAMES)]
    if name == "lmask":
        return [to_img(*lmask_frame(S, f)) for f in range(LMASK_FRAMES)]
    raise KeyError(name)


def sprites():
    """그림판 목록 [(이름, 만들기, colored)] — tools/vfx_sprites.py 가 더함 (lk_ 접두 · 도트 팔레트 없이)"""
    S = S0()
    p = "lk_"
    cache = {}

    def fr(name):
        def mk():
            if name not in cache:
                cache[name] = frames_of(name, S)
            return cache[name]
        return mk
    return [(p + k, fr(k), True) for k in ("curtain", "lmask")]


if __name__ == "__main__":
    if "--preview" in sys.argv:
        out = sys.argv[sys.argv.index("--preview") + 1]
        names = sys.argv[sys.argv.index("--only") + 1].split(",") if "--only" in sys.argv else ["curtain", "lmask"]
        preview({k: frames_of(k) for k in names}, out)
