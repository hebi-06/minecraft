#!/usr/bin/env python3
"""2027-01-02 보스전 묘비 (fabric boss.BossGraves — 사용자 "죽은 위치에 묘비 뜨고 거기에 10초 서 있으면 부활"): 룬 비석 · 둘레의 룬석 열 · 바닥 고리 · 빛기둥.

매끈한 어두운 돌판 + 청동 테 + 빛나는 룬 (물들임 0 — 빛 색은 서버가: 살릴 수 있으면 푸른 흰빛, 살리는 동안 금빛, 부활을 다 썼으면 꺼짐).
비석 가운데 네모 틀은 비어 있음 — 쓰러진 사람의 얼굴 (납작하게 누른 머리 아이템 표시) 이 그 자리에.
만드는 틀 (상자 · 그림 모으기) 은 tools/vfx_blocky.py 의 BModel.

  python3 tools/boss_grave.py                    # 씀 (assets/rpg/{models/item,textures/item,items}/vfx/boss_grave · grave_ring · grave_rune_<0~9> · grave_spark · grave_beam)
  python3 tools/boss_grave.py --check            # 쓸 것이 없는지
  python3 tools/boss_grave.py --preview <폴더>    # 미리보기
"""
import argparse
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import vfx_blocky as vb  # noqa: E402
from vfx_blocky import BModel, C, Mat  # noqa: E402

# 룬 글자 (엘더 푸타르크 모양 — 너비 0~4 · 높이 0~6, 아래가 0): 획마다 [(x, y), (x, y)]
RUNES = [
    [[(1, 0), (1, 6)], [(1, 6), (3.4, 4.2)], [(1, 4), (3.4, 2.2)]],                                   # ᚨ 안수즈 (아래로 기운 두 팔)
    [[(0.6, 0), (0.6, 6)], [(0.6, 6), (3.4, 4.4)], [(3.4, 4.4), (3.4, 0)]],                           # ᚢ 우루즈
    [[(2, 0), (2, 6)], [(2, 3.4), (0.3, 6)], [(2, 3.4), (3.7, 6)]],                                   # ᛉ 알기즈 (지킴)
    [[(2, 0), (2, 6)], [(2, 6), (0.3, 4)], [(2, 6), (3.7, 4)]],                                       # ᛏ 티와즈
    [[(0.4, 0), (3.6, 6)], [(3.6, 0), (0.4, 6)]],                                                     # ᚷ 게보
    [[(3.2, 6), (0.8, 4)], [(0.8, 4), (3.2, 2.4)], [(3.2, 2.4), (0.8, 0)]],                           # ᛊ 소윌로 (해)
    [[(0.8, 0), (0.8, 6)], [(0.8, 6), (3.3, 4.6)], [(3.3, 4.6), (0.8, 3)]],                           # ᚹ 운요
    [[(0.6, 0), (0.6, 6)], [(3.4, 0), (3.4, 6)], [(0.6, 4), (3.4, 2)]],                               # ᚺ 하갈라즈
    [[(0.4, 0), (2, 2.4)], [(3.6, 0), (2, 2.4)], [(2, 2.4), (0.5, 4.2)], [(2, 2.4), (3.5, 4.2)], [(0.5, 4.2), (2, 6)], [(3.5, 4.2), (2, 6)]],  # ᛟ 오달라
    [[(2, 0), (2, 6)], [(0.5, 4.3), (3.5, 1.7)]],                                                     # ᚾ 나우디즈
]


def rune_mask(w, h, k, box, lw, ss=6):
    """(h × w) 0~1 — 룬 k 를 box (x0, y0, x1, y1 — 픽셀, 위가 0) 안에 굵기 lw 픽셀로"""
    im = Image.new("L", (w * ss, h * ss), 0)
    d = ImageDraw.Draw(im)
    x0, y0, x1, y1 = box
    sx, sy = (x1 - x0) / 4.0, (y1 - y0) / 6.0
    for a, b in RUNES[k % len(RUNES)]:
        pa = ((x0 + a[0] * sx) * ss, (y1 - a[1] * sy) * ss)
        pb = ((x0 + b[0] * sx) * ss, (y1 - b[1] * sy) * ss)
        d.line([pa, pb], fill=255, width=max(1, int(lw * ss)))
        r = lw * ss / 2
        for p in (pa, pb):
            d.ellipse([p[0] - r, p[1] - r, p[0] + r, p[1] + r], fill=255)
    return np.asarray(im.resize((w, h), Image.BOX), float) / 255


def smooth_noise(w, h, rng, cells):
    """부드러운 얼룩 (−1 ~ 1)"""
    gw, gh = max(2, int(math.ceil(w / cells)) + 1), max(2, int(math.ceil(h / cells)) + 1)
    g = Image.fromarray((rng.random((gh, gw)) * 255).astype(np.uint8), "L").resize((w, h), Image.BICUBIC)
    return np.asarray(g, float) / 127.5 - 1


SLATE, SLATE_HI, SLATE_SH = "#4B5261", "#8C96AA", "#272B35"


def slate(base=SLATE, hi=SLATE_HI, sh=SLATE_SH, edge=True, chips=0.05):
    """매끈한 돌판: 넓은 얼룩 (두 단계) · 위가 조금 밝음 · 모서리 밝은 · 어두운 줄 · 이가 빠진 모서리 몇"""
    B, H, S = C(base), C(hi), C(sh)

    def paint(w, h, face, rng, frame):
        n = smooth_noise(w, h, rng, 9.0)
        step = np.where(n > 0.25, 1.07, np.where(n < -0.35, 0.91, 1.0))
        ys = np.arange(h)[:, None] / max(1, h - 1)
        shade = 1.07 - 0.16 * ys if face not in ("up", "down") else (1.1 if face == "up" else 0.7)
        img = B[None, None] * (step * shade)[..., None] if np.ndim(shade) else B[None, None] * (step * shade)[..., None]
        img = np.broadcast_to(img, (h, w, 3)).copy()
        if edge and h >= 4 and w >= 4:
            img[0, :] = H
            img[-1, :] = S
            img[1:-1, 0] = img[1:-1, 0] * 0.45 + H * 0.55
            img[1:-1, -1] = img[1:-1, -1] * 0.45 + S * 0.55
            for x in range(w):  # 이가 빠진 윗모서리
                if rng.random() < chips:
                    img[0, x] = img[min(1, h - 1), x] * 0.8
        return np.concatenate([np.clip(img, 0, 1), np.ones((h, w, 1))], -1), None
    return paint


def bronze():
    """청동 테: 밝은 윗줄 · 어두운 아랫줄 · 못 자국"""
    B, H, S, K = C("#A87B38"), C("#F2D089"), C("#5C3F18"), C("#7C5826")

    def paint(w, h, face, rng, frame):
        img = np.tile(B, (h, w, 1)).astype(float)
        long_h = w >= h
        L = w if long_h else h
        if h >= 2:
            img[0, :] = H
            img[-1, :] = S if h > 2 else B * 0.8
        if w >= 3:
            img[:, 0] = img[:, 0] * 0.4 + H * 0.6
            img[:, -1] = img[:, -1] * 0.4 + S * 0.6
        for q in range(4, L - 2, 9):
            y, x = (h // 2, q) if long_h else (q, w // 2)
            img[y, x] = K
        return np.concatenate([np.clip(img, 0, 1), np.ones((h, w, 1))], -1), None
    return paint


def recess():
    """얼굴이 들어갈 오목한 네모 (어두운 바탕 · 안쪽 그늘)"""
    def paint(w, h, face, rng, frame):
        ys, xs = np.mgrid[0:h, 0:w]
        d = np.minimum(np.minimum(xs, w - 1 - xs), np.minimum(ys, h - 1 - ys))
        v = 0.10 + 0.05 * np.clip(d / 4.0, 0, 1)
        img = np.stack([v, v * 1.06, v * 1.28], -1)
        return np.concatenate([img, np.ones((h, w, 1))], -1), None
    return paint


def rune_row(ks, lw):
    """오목한 띠에 새긴 룬 (바탕 어두운 돌 · 빛 겹 = 룬 획 + 번진 빛 — 맥동)"""
    B, S = C("#2C313D"), C("#1A1D26")

    def paint(w, h, face, rng, frame):
        img = np.tile(B, (h, w, 1)).astype(float)
        img[0, :] = S
        img[:, 0] = S
        m = np.zeros((h, w))
        n = len(ks)
        cw = w / n
        gh = h * 0.70
        gw = min(cw * 0.62, gh * 0.66)
        for i, k in enumerate(ks):
            cx = cw * (i + 0.5)
            m = np.maximum(m, rune_mask(w, h, k, (cx - gw / 2, h / 2 - gh / 2, cx + gw / 2, h / 2 + gh / 2), lw))
        pl = vb.pulse(frame)
        soft = np.asarray(Image.fromarray((m * 255).astype(np.uint8), "L").filter(ImageFilter.GaussianBlur(1.6)), float) / 255
        img = img * (1 - 0.55 * m[..., None])
        a = np.clip(m * (0.86 + 0.14 * pl) + soft * (0.34 + 0.16 * pl) * (m < 0.5), 0, 1)
        v = np.clip(0.72 + 0.28 * m, 0, 1)
        ov = np.concatenate([np.repeat(v[..., None], 3, -1), a[..., None]], -1)
        return np.concatenate([img, np.ones((h, w, 1))], -1), ov
    return paint


def crystal():
    """빛 조각 (회색 — 물들임): 세로 면 · 밝은 모서리"""
    def paint(w, h, face, rng, frame):
        pl = vb.pulse(frame)
        ys, xs = np.mgrid[0:h, 0:w]
        v = 0.62 + 0.30 * (1 - ys / max(1, h - 1)) + 0.08 * pl
        v = np.where((xs == 0) | (ys == 0), 1.0, v)
        return np.concatenate([np.repeat(np.clip(v, 0, 1)[..., None], 3, -1), np.ones((h, w, 1))], -1), None
    return paint


def soil():
    B = C("#3B3029")

    def paint(w, h, face, rng, frame):
        n = smooth_noise(w, h, rng, 4.0)
        img = B[None, None] * (1 + 0.16 * np.sign(n) * (np.abs(n) > 0.25))[..., None]
        sp = rng.random((h, w)) < 0.04
        img = np.broadcast_to(img, (h, w, 3)).copy()
        img[sp] = C("#6B6A70")
        return np.concatenate([np.clip(img, 0, 1), np.ones((h, w, 1))], -1), None
    return paint


def disc16(m, mat, c, R, z0, z1, top_only=False):
    """16각 원판 (앞 · 뒤로 난 두께): 가운데 c = (x, y), 막대 여덟 (22.5° 마다 — 90° 를 넘는 것은 가로 · 세로를 바꿔 −45 ~ 45 안으로). 겹친 앞면이 번쩍이지 않게 조금씩 앞으로"""
    cx, cy = c
    L, W = R * math.cos(math.radians(11.25)), R * math.sin(math.radians(11.25))
    for i in range(8):
        a = i * 22.5
        pad = 0.012 * i
        if a <= 45:
            f, t, rot = (cx - L, cy - W, z0 - pad), (cx + L, cy + W, z1 + pad), a
        elif a <= 135:
            f, t, rot = (cx - W, cy - L, z0 - pad), (cx + W, cy + L, z1 + pad), a - 90
        else:
            f, t, rot = (cx - L, cy - W, z0 - pad), (cx + L, cy + W, z1 + pad), a - 180
        m.box(mat, f, t, rot=("z", rot, (cx, cy, 8)) if abs(rot) > 1e-6 else None, faces=("north", "south"))


def arch_rim(m, mat, c, R, w, z0, z1):
    """반원 테 (위쪽 절반 — 접선 조각 여덟 + 끝 둘)"""
    cx, cy = c
    L = 2 * R * math.tan(math.radians(11.25)) * 1.04
    for i in range(9):
        th = i * 22.5
        r = math.radians(th)
        px, py = cx + R * math.cos(r), cy + R * math.sin(r)
        tang = (th + 90) % 180
        if tang > 90 + 1e-6:
            tang -= 180
        if abs(tang) <= 45 + 1e-6:
            f, t, rot = (px - L / 2, py - w / 2, z0), (px + L / 2, py + w / 2, z1), tang
        else:
            f, t, rot = (px - w / 2, py - L / 2, z0), (px + w / 2, py + L / 2, z1), tang - 90 if tang > 0 else tang + 90
        if i in (0, 8):  # 기둥 테와 이어지는 아래 끝은 반만
            t = (t[0], t[1], t[2])
            f = (f[0], py - 0.2, f[2])
        m.box(mat, f, t, rot=("z", rot, (px, py, 8)) if abs(rot) > 1e-6 else None)


# ------------------------------------------------------------------ 모델

def boss_grave():
    """룬 비석: 앞 = −Z (north). 밑 가운데 (8, 0, 8) · 높이 25.6 — 흙 · 두 단 받침 · 둥근 머리 돌판 · 청동 테 · 얼굴 틀 (가운데 (8, 17.2) · 안 7.4 × 7.4) ·
    아래 룬 네 글자 · 받침 양쪽 빛 조각"""
    m = BModel("boss_grave", "보스전 묘비 (2027-01-02 — 둥근 머리 돌판 · 청동 테 · 얼굴 틀 · 빛나는 룬, 빛은 서버가 물들임)", d=3.0)
    m.mat("slab", Mat(slate(edge=False)))
    m.mat("foot", Mat(slate("#3C4250", "#727B8E", "#1E222A")))
    m.mat("step", Mat(slate()))
    m.mat("rim", Mat(bronze()))
    m.mat("hole", Mat(recess()))
    m.mat("soil", Mat(soil()))
    m.mat("runes", Mat(rune_row((2, 5, 8, 3), 1.7), overlay_tint=0))
    m.mat("light", Mat(crystal(), tint=0, glow=True))
    # 파헤친 흙 · 받침
    m.box("soil", (-3.2, 0.0, 1.6), (19.2, 0.9, 14.4))
    m.box("soil", (-2.0, 0.0, 0.2), (18.0, 0.7, 15.8))
    m.box("foot", (-1.2, 0.0, 3.0), (17.2, 2.4, 13.0))
    m.box("step", (0.6, 2.4, 4.4), (15.4, 4.4, 11.6))
    # 돌판 · 둥근 머리
    cy, R = 18.4, 6.6
    m.box("slab", (8 - R + 0.1, 4.4, 6.2), (8 + R - 0.1, cy, 9.8), faces=("north", "south"))
    disc16(m, "slab", (8, cy), R, 6.2, 9.8)
    # 청동 테 (양옆 기둥 · 반원)
    for s in (-1, 1):
        x = 8 + s * R
        m.box("rim", (x - 0.75, 4.4, 5.7), (x + 0.75, cy + 0.1, 10.3))
    arch_rim(m, "rim", (8, cy), R, 1.5, 5.7, 10.3)
    # 머리 꼭대기 장식 (마름모 빛 조각 · 받침)
    m.box("rim", (6.7, cy + R + 0.3, 6.6), (9.3, cy + R + 1.3, 9.4))
    m.box("light", (7.1, cy + R + 1.2, 7.1), (8.9, cy + R + 3.0, 8.9), rot=("z", 45, (8, cy + R + 2.1, 8)))
    # 얼굴 틀: 오목한 네모 + 테 넷
    fx, fy, hw = 8.0, 17.2, 3.7
    m.box("hole", (fx - hw, fy - hw, 5.95), (fx + hw, fy + hw, 6.15), faces=("north",))
    t = 0.9
    m.box("rim", (fx - hw - t, fy + hw, 5.2), (fx + hw + t, fy + hw + t, 6.3))
    m.box("rim", (fx - hw - t, fy - hw - t, 5.2), (fx + hw + t, fy - hw, 6.3))
    m.box("rim", (fx - hw - t, fy - hw, 5.2), (fx - hw, fy + hw, 6.3))
    m.box("rim", (fx + hw, fy - hw, 5.2), (fx + hw + t, fy + hw, 6.3))
    # 룬 네 글자 (앞 · 뒤)
    m.box("runes", (3.2, 5.6, 5.9), (12.8, 11.4, 6.25), faces=("north", "up", "down", "east", "west"))
    m.box("runes", (3.2, 8.0, 9.75), (12.8, 13.8, 10.1), faces=("south", "up", "down", "east", "west"))
    # 받침 양쪽 빛 조각
    for s in (-1, 1):
        x = 8 + s * 8.1
        m.box("light", (x - 0.8, 2.4, 4.6), (x + 0.8, 5.8, 6.2), rot=("y", 45, (x, 4, 5.4)))
        m.box("light", (x - 0.5, 2.4, 6.9), (x + 0.5, 4.4, 7.9), rot=("y", 22.5, (x, 3, 7.4)))
    return m


def ring_paint():
    """바닥 고리 (회색 — 물들임): 바깥 두 줄 · 룬 스물 · 안쪽 옅은 빛 · 가운데로 난 눈금"""
    def paint(w, h, face, rng, frame):
        SS = 4
        W = w * SS
        c = W / 2
        R = c * 0.985
        im = Image.new("L", (W, W), 0)
        d = ImageDraw.Draw(im)

        def ring(r, wd, v=255):
            d.ellipse([c - r, c - r, c + r, c + r], outline=v, width=max(1, int(wd)))
        ring(R, SS * 2.2)
        ring(R * 0.945, SS * 1.0)
        ring(R * 0.80, SS * 1.6)
        ring(R * 0.34, SS * 1.0, 150)
        # 눈금 (열 — 룬석 자리에서 안쪽으로)
        for k in range(10):
            a = 2 * math.pi * k / 10 - math.pi / 2
            d.line([(c + math.cos(a) * R * 0.80, c + math.sin(a) * R * 0.80), (c + math.cos(a) * R * 0.70, c + math.sin(a) * R * 0.70)], fill=255, width=int(SS * 1.8))
        # 룬 (두 줄 사이 — 룬석 사이마다 둘)
        for k in range(20):
            a = 2 * math.pi * (k + 0.5) / 20 - math.pi / 2
            g = Image.new("L", (W // 8, W // 8), 0)
            gd = ImageDraw.Draw(g)
            n = W // 8
            sx, sy = n * 0.44 / 4, n * 0.62 / 6
            for p, q in RUNES[(k * 3) % len(RUNES)]:
                gd.line([(n * 0.28 + p[0] * sx, n * 0.81 - p[1] * sy), (n * 0.28 + q[0] * sx, n * 0.81 - q[1] * sy)], fill=235, width=max(1, int(SS * 1.3)))
            g = g.rotate(-math.degrees(a) - 90, resample=Image.BICUBIC)
            r = R * 0.872
            im.paste(255, (int(c + math.cos(a) * r - n / 2), int(c + math.sin(a) * r - n / 2)), g)
        ln = np.asarray(im.resize((w, h), Image.BOX), float) / 255
        gl = np.asarray(im.filter(ImageFilter.GaussianBlur(SS * 2.4)).resize((w, h), Image.BOX), float) / 255
        ys, xs = np.mgrid[0:h, 0:w]
        rad = np.hypot(xs + 0.5 - w / 2, ys + 0.5 - h / 2) / (w / 2 * 0.985)
        inside = np.clip((1.0 - rad) * 40, 0, 1)
        fill = inside * (0.07 + 0.17 * np.clip(rad, 0, 1) ** 3)
        a = np.clip(np.maximum(ln, 0.75 * gl + fill), 0, 1)
        v = np.clip(0.82 + 0.18 * ln, 0, 1)
        return np.concatenate([np.repeat(v[..., None], 3, -1), a[..., None]], -1), None
    return paint


def grave_ring():
    """바닥 고리: 가운데 (8, 0, 8) · 지름 48 (윗면 한 장)"""
    m = BModel("grave_ring", "묘비 둘레 바닥 고리 (2027-01-02 — 룬 · 눈금 열, 빛은 서버가 물들임)", d=126 / 48)
    m.mat("ring", Mat(ring_paint(), tint=0, glow=True))
    m.box("ring", (-16, 0, -16), (32, 0.02, 32), faces=("up",))
    return m


def stone_rune(k):
    """룬석의 룬 하나 (앞 · 뒤 — 빛 겹, 옆은 돌)"""
    plain = slate("#434957", "#808A9E", "#22262F")

    def paint(w, h, face, rng, frame):
        img, _ = plain(w, h, face, rng, frame)
        if face not in ("north", "south"):
            return img, None
        gh, gw = h * 0.58, min(w * 0.58, h * 0.40)
        m = rune_mask(w, h, k, (w / 2 - gw / 2, h * 0.52 - gh / 2, w / 2 + gw / 2, h * 0.52 + gh / 2), 1.6)
        soft = np.asarray(Image.fromarray((m * 255).astype(np.uint8), "L").filter(ImageFilter.GaussianBlur(1.3)), float) / 255
        img[..., :3] *= (1 - 0.6 * m)[..., None]
        a = np.clip(np.where(m > 0.5, 1.0, m + 0.4 * soft), 0, 1)
        ov = np.concatenate([np.repeat(np.clip(0.75 + 0.25 * m, 0, 1)[..., None], 3, -1), a[..., None]], -1)
        return img, ov
    return paint


def glow_column(power):
    """빛기둥 면 (가운데 진하고 옆 · 위로 옅어짐)"""
    def paint(w, h, face, rng, frame):
        ys, xs = np.mgrid[0:h, 0:w]
        u = np.abs((xs + 0.5) / w * 2 - 1)
        t = (ys + 0.5) / h  # 0 = 위
        side = np.clip(1 - u, 0, 1) ** 1.5
        up = np.clip(t, 0, 1) ** 1.25
        a = np.clip(side * up * power, 0, 1)
        v = 0.86 + 0.14 * np.clip(1 - u * 1.8, 0, 1)
        return np.concatenate([np.repeat(v[..., None], 3, -1), a[..., None]], -1), None
    return paint


def grave_rune(k):
    """둘레의 룬석 (열 개 중 k 번째): 밑 가운데 (8, 0, 8) · 높이 10.9 — 뾰족한 머리 돌 · 룬 (앞 · 뒤). 기울기는 서버가 (표시 엔티티 회전)"""
    m = BModel("grave_rune_%d" % k, "묘비 둘레 룬석 %d (2027-01-02 — 1초에 하나씩 켜짐, 룬 빛은 서버가 물들임)" % k, d=2.4)
    m.mat("stone", Mat(stone_rune(k), overlay_tint=0))
    m.mat("cap", Mat(slate("#434957", "#808A9E", "#22262F")))
    m.mat("foot", Mat(slate("#343945", "#656D7E", "#1B1E26")))
    m.box("foot", (4.4, 0.0, 5.6), (11.6, 1.5, 10.4), faces=("north", "south", "east", "west", "up"))
    m.box("stone", (5.1, 1.5, 6.3), (10.9, 8.0, 9.7), faces=("north", "south", "east", "west"))
    m.box("cap", (5.95, 5.95, 6.45), (10.05, 10.05, 9.55), rot=("z", 45, (8, 8, 8)), faces=("north", "south", "up", "east"))
    return m


def grave_spark():
    """켜진 룬석 위의 작은 빛줄기: 밑 가운데 (8, 0, 8) · 높이 20 (엇갈린 두 장) — 서버가 위로 늘이며 켬"""
    m = BModel("grave_spark", "켜진 룬석의 빛줄기 (2027-01-02 — 빛은 서버가 물들임)", d=1.4)
    m.mat("beam", Mat(glow_column(0.95), tint=0, glow=True))
    m.box("beam", (4.5, 0.0, 7.98), (11.5, 20.0, 8.02), faces=("north", "south"))
    m.box("beam", (7.98, 0.0, 4.5), (8.02, 20.0, 11.5), faces=("east", "west"))
    return m


def grave_beam():
    """묘비의 빛기둥 (멀리서 보임): 밑 가운데 (8, 0, 8) · 높이 32 (엇갈린 네 장) — 서버가 위로 늘임"""
    m = BModel("grave_beam", "묘비의 빛기둥 (2027-01-02 — 엇갈린 빛 판, 빛은 서버가 물들임)", d=1.5)
    m.mat("beam", Mat(glow_column(0.62), tint=0, glow=True))
    for rot in (0, 45):
        r = ("y", rot, (8, 0, 8)) if rot else None
        m.box("beam", (1.0, 0.0, 7.98), (15.0, 32.0, 8.02), faces=("north", "south"), rot=r)
        m.box("beam", (7.98, 0.0, 1.0), (8.02, 32.0, 15.0), faces=("east", "west"), rot=r)
    return m


BUILD = {"boss_grave": boss_grave, "grave_ring": grave_ring, "grave_spark": grave_spark, "grave_beam": grave_beam}
for _k in range(10):
    BUILD["grave_rune_%d" % _k] = (lambda k=_k: grave_rune(k))

TINT = {"grave_spark": [(1.0, 0.86, 0.45)]}
VIEWS = {"boss_grave": [(0.0001, 0.05, -1.0), (0.8, 0.5, -1.0), (-0.9, 0.35, 0.8)], "grave_ring": [(0.0001, 1.0, -0.0002), (0.3, 0.6, -1.0)]}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--preview")
    ap.add_argument("names", nargs="*")
    a = ap.parse_args()
    names = a.names or list(BUILD)
    built = {n: BUILD[n]().files() for n in names}
    if a.preview:
        os.makedirs(a.preview, exist_ok=True)
        for n, (files, js, img, T) in built.items():
            tint = TINT.get(n, [(0.72, 0.92, 1.0)])
            row = [vb.render(js["elements"], img[:T], tint, vw, W=520, H=520) for vw in VIEWS.get(n, [(0.5, 0.35, -1.0)])]
            sheet = Image.new("RGB", (sum(i.size[0] for i in row) + 8 * (len(row) - 1), row[0].size[1]), (30, 32, 38))
            x = 0
            for i in row:
                sheet.paste(i, (x, 0))
                x += i.size[0] + 8
            p = os.path.join(a.preview, n + ".png")
            sheet.save(p)
            print(p, len(js["elements"]), "elements · 그림", T, "×", img.shape[0])
        return
    stale = []
    for n, (files, js, img, T) in built.items():
        for path, data in files.items():
            old = open(path, "rb").read() if os.path.exists(path) else None
            if data is None:
                if old is not None:
                    stale.append(os.path.relpath(path, vb.ROOT))
                    if not a.check:
                        os.remove(path)
                continue
            if old != data:
                stale.append(os.path.relpath(path, vb.ROOT))
                if not a.check:
                    os.makedirs(os.path.dirname(path), exist_ok=True)
                    open(path, "wb").write(data)
    if a.check:
        if stale:
            print("boss_grave: 다시 만들어야 함:", ", ".join(stale))
            sys.exit(1)
        print("boss_grave: ok (%d)" % len(built))
    else:
        for n, (files, js, img, T) in built.items():
            print("boss_grave: %-16s %3d elements · 그림 %d × %d" % (n, len(js["elements"]), T, img.shape[0]))
        print("boss_grave: 씀", len(stale))


if __name__ == "__main__":
    main()
