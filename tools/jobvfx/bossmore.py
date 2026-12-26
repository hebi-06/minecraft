"""2026-12-26 필드 보스 덧붙임 (사용자 "다른 보스도 광역으로 때리는 기믹 모션 같은것들 넣어줘" — 카드: 싸움터 연출도) 의 2D 그림 묶음 bm_*
(서버 boss.BossMore · More*.java 가 Vfx 그림으로 씀 — 도트 그림, 칸은 256 이하).

- moon (128 · 1): 하늘의 달 (흰 · 회색 — 서버가 물들임: 수확의 달 주황 · 핏빛 달 붉음). 바다 얼룩 · 구덩이 · 가장자리 어둡게 · 둘레 빛무리
- crow (64 · 6 되풀이): 나는 까마귀 (옆모습 — 검보랏빛 몸 · 보랏빛 테 · 호박빛 눈 · 날개 퍼덕임 위 → 아래)
- crowsit (64 · 2): 머리 위 · 토템 위에 앉은 까마귀 (앞모습 — 0 고개 · 1 날개를 반쯤 펴고 깍)
- star (64 · 4): 반짝이는 별 (흰 — 물들임: 전갈자리) · sun (128 · 2): 이글거리는 해 (흰 — 물들임) · vulture (64 · 4): 아래에서 본 나는 독수리 ·
  drop (48 × 64 · 2): 머리 위 독 방울 표식 (흰 — 물들임: 사막 노랑 · 바위 붉음)
- ship (96 × 72 · 2): 폭풍 너머 유령선 (미리 칠함) · bubble (32 · 2): 공기 방울 (흰 — 물들임) · sea (128 · 2): 차오른 바다의 물낯 (흰 — 물들임, 필드에 눕힘)
- noise (64 × 32 · 3): 웜이 듣는 사람 머리 위 소리 표식 ((( • )) — 흰, 물들임)
- coil (128 × 72 · 2): 수평선 바다에서 솟은 세계뱀의 똬리 (미리 칠함 — 요르문간드 빛깔 · 빛나는 청록 볏)
- rose (48 · 4): 니드호그의 썩은 꽃 (미리 칠함 — 봉오리 · 반쯤 · 활짝 · 터짐) · wing (128 × 96 · 2): 위에서 본 날개 그림자 (흰 — 물들임, 땅에 눕힘)
- giant (64 × 96 · 2): 눈보라 너머 서리 거인의 그림자 (흰 — 물들임 · 아래로 옅어짐)
- rift (64 × 128 · 2): 하늘의 공허 균열 (미리 칠함) · voidmark (48 · 2): 공허의 발자국 표식 — 검은 눈 · 보랏빛 테 · 분홍 눈동자 (미리 칠함)
- ember (64 · 4): 수르트의 불씨 표식 (미리 칠함 — 달아오른 숯 · 불꽃 혀 · 불똥) · firegiant (64 × 96 · 2): 아지랑이 너머 불의 거인 그림자 (흰 — 물들임 · 하늘로 든 불꽃 칼)

  cd tools && python3 -m jobvfx.bossmore --preview 폴더
"""
import math
import sys

import numpy as np
from PIL import Image, ImageDraw

INK = (22, 12, 34)
RIM = (92, 58, 128)
EYE = (255, 178, 40)
BEAK = (44, 36, 40)


def _up(img, k):
    return img.resize((img.width * k, img.height * k), Image.NEAREST)


# ------------------------------------------------------------------ 달

def moon_frame():
    n = 128
    y, x = np.mgrid[0:n, 0:n].astype(float)
    cx = cy = (n - 1) / 2
    r = np.hypot(x - cx, y - cy)
    R = 50.0
    rng = np.random.default_rng(7)
    disk = r <= R
    # 가장자리 어둡게 (빛을 받는 둥근 몸)
    mu = np.sqrt(np.clip(1 - (r / R) ** 2, 0, 1))
    v = 0.62 + 0.38 * mu
    # 바다 얼룩 (넓고 어두운 자리)
    for (mx, my, mr, k) in [(-14, -10, 17, 0.2), (12, 6, 13, 0.16), (-4, 18, 10, 0.14), (18, -16, 8, 0.12), (-22, 12, 7, 0.1)]:
        d = np.hypot(x - cx - mx, y - cy - my)
        v -= k * np.clip(1 - d / mr, 0, 1) ** 0.6
    # 구덩이 (어두운 바닥 · 밝은 테)
    for _ in range(26):
        a = rng.uniform(0, math.tau)
        rr = rng.uniform(0, R - 6) ** 0.85 * (R - 6) ** 0.15
        px, py = cx + math.cos(a) * rr, cy + math.sin(a) * rr
        cr = rng.uniform(1.6, 5.5)
        d = np.hypot(x - px, y - py)
        v -= 0.16 * (d < cr * 0.8)
        v += 0.1 * ((d >= cr * 0.8) & (d < cr * 1.15))
    v = np.clip(v, 0.25, 1.0)
    # 도트 (단계 다섯)
    v = np.round(v * 5) / 5
    a = disk.astype(float)
    # 빛무리 (바깥으로 옅어짐 — 단계)
    halo = np.clip(1 - (r - R) / 14, 0, 1) * (r > R)
    halo = np.round(halo * 4) / 4 * 0.42
    a = np.maximum(a, halo)
    val = np.where(disk, v, 1.0)
    rgb = np.stack([val, val, val], -1)
    img = np.concatenate([rgb, a[..., None]], -1)
    return Image.fromarray((np.clip(img, 0, 1) * 255 + 0.5).astype(np.uint8), "RGBA")


# ------------------------------------------------------------------ 까마귀

def _crow_body(d, s, wing):
    """32 × 32 판에 옆모습 까마귀 (오른쪽을 봄). wing = 날개 각 (-1 아래 ~ 1 위)"""
    # 꼬리 (왼쪽 쐐기)
    d.polygon([(4, 15), (11, 13), (11, 18), (4, 19)], fill=INK)
    d.line([(4, 15), (4, 19)], fill=RIM)
    # 몸통
    d.ellipse([9, 12, 22, 20], fill=INK)
    # 머리 · 부리
    d.ellipse([19, 10, 26, 16], fill=INK)
    d.polygon([(25, 12), (30, 13), (25, 15)], fill=BEAK)
    d.point((23, 12), fill=EYE)
    # 날개 (어깨에서 뒤 위 ~ 뒤 아래로 — 넓은 깃 · 끝 깃 셋)
    ang = math.radians(180 - 62 * wing)
    L = 13
    root_f, root_b = (18, 14), (12, 15)
    tip = (16 + L * math.cos(ang), 14 - L * math.sin(ang) * 1.0)
    # 깃 끝 (날개 끝에서 뒤 몸 쪽으로 셋)
    back = (root_b[0] - tip[0], root_b[1] - tip[1])
    nrm = (-back[1], back[0])
    nl = math.hypot(*nrm) or 1
    nrm = (nrm[0] / nl, nrm[1] / nl)
    f1 = (tip[0] + back[0] * 0.3 + nrm[0] * 1.5, tip[1] + back[1] * 0.3 + nrm[1] * 1.5)
    f2 = (tip[0] + back[0] * 0.55 + nrm[0] * 0.5, tip[1] + back[1] * 0.55 + nrm[1] * 0.5)
    front = (tip[0] + (root_f[0] - tip[0]) * 0.35 - nrm[0] * 2.2, tip[1] + (root_f[1] - tip[1]) * 0.35 - nrm[1] * 2.2)
    d.polygon([root_f, front, tip, f1, f2, root_b], fill=INK)
    d.line([root_f, front, tip], fill=RIM)
    # 다리 (몸 아래)
    d.line([(15, 20), (14, 22)], fill=BEAK)
    d.line([(18, 20), (18, 22)], fill=BEAK)
    # 등 테
    d.arc([9, 12, 22, 20], 200, 330, fill=RIM)


def crow_frames():
    out = []
    for f in range(6):
        wing = math.cos(f / 6 * math.tau)
        im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        _crow_body(ImageDraw.Draw(im), 1, wing)
        out.append(_up(im, 2))
    return out


def crowsit_frames():
    out = []
    for f in range(2):
        im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        d = ImageDraw.Draw(im)
        # 앞모습: 몸 · 머리 · 부리 · 두 눈 · 발
        d.ellipse([10, 13, 22, 27], fill=INK)
        d.ellipse([11, 6, 21, 15], fill=INK)
        d.polygon([(15, 11), (17, 11), (16, 15)], fill=BEAK)
        d.point((13, 9), fill=EYE)
        d.point((19, 9), fill=EYE)
        d.line([(13, 27), (13, 30)], fill=BEAK)
        d.line([(19, 27), (19, 30)], fill=BEAK)
        d.arc([10, 13, 22, 27], 160, 380, fill=RIM)
        if f == 1:
            # 날개를 반쯤 펴고 깍 (입을 벌림)
            d.polygon([(10, 16), (3, 12), (5, 22), (11, 22)], fill=INK)
            d.polygon([(22, 16), (29, 12), (27, 22), (21, 22)], fill=INK)
            d.line([(3, 12), (5, 22)], fill=RIM)
            d.line([(29, 12), (27, 22)], fill=RIM)
            d.polygon([(15, 13), (17, 13), (16, 16)], fill=(200, 60, 40))
        out.append(_up(im, 2))
    return out


# ------------------------------------------------------------------ 전갈 (사막): 별 · 해 · 독수리 · 독 방울

def star_frames():
    """반짝이는 별 (흰 — 물들임): 네 갈래 빛살 + 가운데 · 4 칸 (빛살 길이가 숨쉼)"""
    out = []
    n = 64
    y, x = np.mgrid[0:n, 0:n].astype(float)
    cx = cy = (n - 1) / 2
    for f in range(4):
        k = 0.75 + 0.25 * math.cos(f / 4 * math.tau)
        dx, dy = np.abs(x - cx), np.abs(y - cy)
        ray = np.maximum(np.clip(1 - dx / (26 * k), 0, 1) * (dy < 1.6), np.clip(1 - dy / (26 * k), 0, 1) * (dx < 1.6))
        diag = np.clip(1 - np.hypot(dx, dy) / (12 * k), 0, 1) * (np.abs(dx - dy) < 1.2)
        core = np.clip(1 - np.hypot(dx, dy) / 6, 0, 1)
        halo = np.clip(1 - np.hypot(dx, dy) / 14, 0, 1) * 0.35
        a = np.clip(np.maximum.reduce([ray, diag * 0.8, core * 1.6, halo]), 0, 1)
        a = np.round(a * 4) / 4
        img = np.stack([np.ones_like(a), np.ones_like(a), np.ones_like(a), a], -1)
        out.append(Image.fromarray((img * 255 + 0.5).astype(np.uint8), "RGBA"))
    return out


def sun_frames():
    """이글거리는 해 (흰 — 물들임): 둥근 몸 · 빛 고리 · 도는 빛살 열둘 · 2 칸"""
    out = []
    n = 128
    y, x = np.mgrid[0:n, 0:n].astype(float)
    cx = cy = (n - 1) / 2
    r = np.hypot(x - cx, y - cy)
    th = np.arctan2(y - cy, x - cx)
    for f in range(2):
        body = (r <= 30).astype(float)
        v = np.where(r <= 30, 1.0 - 0.18 * (r / 30) ** 2, 0)
        rays = np.clip(1 - (r - 34) / 26, 0, 1) * (r > 34) * (np.cos(th * 12 + f * math.pi / 12) > 0.55)
        ring = ((r > 31.5) & (r < 34)).astype(float) * 0.8
        glow = np.clip(1 - (r - 30) / 30, 0, 1) * 0.3 * (r > 30)
        a = np.clip(np.maximum.reduce([body, rays * 0.85, ring, glow]), 0, 1)
        a = np.round(a * 5) / 5
        val = np.where(body > 0, np.round(v * 5) / 5, 1.0)
        img = np.stack([val, val, val, a], -1)
        out.append(Image.fromarray((np.clip(img, 0, 1) * 255 + 0.5).astype(np.uint8), "RGBA"))
    return out


VUL = (58, 38, 30)
VUL_RIM = (120, 88, 60)
VUL_HEAD = (196, 120, 100)


def vulture_frames():
    """나는 독수리 (아래에서 본 모습 — 넓게 편 날개 · 끝 깃 · 붉은 민머리) · 4 칸 날갯짓"""
    out = []
    for f in range(4):
        wing = math.sin(f / 4 * math.tau)
        im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        d = ImageDraw.Draw(im)
        lift = int(round(4 * wing))
        # 몸 · 꼬리 · 머리
        d.ellipse([13, 12, 19, 22], fill=VUL)
        d.polygon([(13, 21), (19, 21), (18, 26), (14, 26)], fill=VUL)
        d.ellipse([14, 8, 18, 12], fill=VUL_HEAD)
        # 두 날개 (끝 깃 셋)
        for sx in (-1, 1):
            root = (16 + sx * 2, 14)
            tip = (16 + sx * 15, 12 - lift)
            d.polygon([root, (16 + sx * 8, 11 - lift // 2), tip, (16 + sx * 14, 16 - lift), (16 + sx * 12, 17 - lift), (16 + sx * 10, 18 - lift // 2),
                       (16 + sx * 3, 19)], fill=VUL)
            d.line([root, (16 + sx * 8, 11 - lift // 2), tip], fill=VUL_RIM)
        out.append(_up(im, 2))
    return out


def drop_frames():
    """독 방울 (흰 — 물들임: 사막 = 노랑 · 바위 = 붉음): 머리 위 표식 — 테 · 빛점 · 2 칸 (출렁)"""
    out = []
    for f in range(2):
        im = Image.new("RGBA", (24, 32), (0, 0, 0, 0))
        d = ImageDraw.Draw(im)
        squash = 1 if f == 1 else 0
        d.polygon([(12, 3 + squash), (18, 16), (6, 16)], fill=(255, 255, 255, 255))
        d.ellipse([5, 11 + squash, 19, 27], fill=(255, 255, 255, 255))
        d.ellipse([7, 13 + squash, 17, 25], fill=(220, 220, 220, 255))
        d.ellipse([8, 15 + squash, 11, 19], fill=(255, 255, 255, 255))
        d.arc([5, 11 + squash, 19, 27], 20, 160, fill=(150, 150, 150, 255))
        out.append(_up(im, 2))
    return out


# ------------------------------------------------------------------ 크라켄 (가라앉은 신전): 유령선 · 공기 방울 · 차오른 바다

GH_HULL = (26, 34, 40)
GH_RIM = (120, 230, 190)
GH_SAIL = (176, 214, 200)
GH_LAMP = (190, 255, 150)


def ship_frames():
    """유령선 (옆모습 — 폭풍 너머 수평선): 검푸른 배 몸 · 연둣빛 테 · 찢긴 돛 셋 (반투명) · 돛대 · 초록 등불 · 물안개. 2 칸 (돛 펄럭 · 등불 깜빡)"""
    out = []
    W, H = 96, 72
    for f in range(2):
        im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        d = ImageDraw.Draw(im)
        wl = 56  # 물 높이
        # 배 몸 (뱃머리 왼쪽 · 높은 고물 오른쪽)
        hull = [(6, wl - 13), (14, wl - 10), (64, wl - 11), (72, wl - 21), (90, wl - 23), (90, wl - 13), (84, wl - 1), (22, wl + 1), (10, wl - 6)]
        d.polygon(hull, fill=GH_HULL + (240,))
        d.line(hull + [hull[0]], fill=GH_RIM + (255,))
        # 뱃전 무늬 · 포문 (등불빛) · 고물 창
        d.line([(14, wl - 7), (84, wl - 9)], fill=(60, 110, 100, 255))
        for k, x in enumerate(range(22, 70, 8)):
            on = (k + f) % 3 != 0
            d.rectangle([x, wl - 5, x + 2, wl - 3], fill=(GH_LAMP + (255,)) if on else (70, 120, 90, 255))
        for k, x in enumerate((76, 80, 84)):
            d.rectangle([x, wl - 18, x + 2, wl - 15], fill=GH_LAMP + (255,) if (k + f) % 2 == 0 else (90, 150, 110, 255))
        # 돛대 셋 · 활대
        masts = [(30, 12), (52, 6), (72, 16)]
        for mx, top in masts:
            d.line([(mx, wl - 8), (mx, top)], fill=(40, 52, 58, 255), width=2)
            d.line([(mx, top), (mx, top - 2)], fill=GH_RIM + (255,))
        # 찢긴 돛 (펄럭 — 칸마다 아래 끝이 흔들림)
        for i, (mx, top) in enumerate(masts):
            w = 9 if i != 1 else 11
            h = (wl - 14 - top) * 0.8
            sway = (2 if (f + i) % 2 else -1)
            pts = [(mx - w, top + 3), (mx + w, top + 3), (mx + w + sway, top + 3 + h * 0.55), (mx + w - 2 + sway, top + 3 + h),
                   (mx + 3 + sway, top + 3 + h - 4), (mx + sway, top + 3 + h), (mx - 4 + sway, top + 3 + h - 3), (mx - w + sway, top + 3 + h * 0.8)]
            d.polygon(pts, fill=GH_SAIL + (150,))
            d.line(pts + [pts[0]], fill=GH_RIM + (200,))
            # 찢긴 구멍
            d.ellipse([mx - 3, top + 3 + h * 0.35, mx + 1, top + 3 + h * 0.35 + 3], fill=(0, 0, 0, 0))
            d.line([(mx - w, top + 3), (mx + w, top + 3)], fill=(40, 52, 58, 255), width=2)
        # 뱃머리 기움 돛대 · 깃발
        d.line([(12, wl - 8), (2, wl - 16)], fill=(40, 52, 58, 255), width=2)
        flag = [(52, 6), (60 + (1 if f else 0), 4), (58, 8), (62 - (1 if f else 0), 10), (52, 10)]
        d.polygon(flag, fill=GH_RIM + (200,))
        # 고물 등불 (빛무리)
        lx, ly = 88, wl - 26
        glow = 3 if f == 0 else 4
        d.ellipse([lx - glow - 2, ly - glow - 2, lx + glow + 2, ly + glow + 2], fill=GH_LAMP + (70,))
        d.ellipse([lx - 1, ly - 1, lx + 1, ly + 1], fill=(240, 255, 220, 255))
        # 물안개 (물 높이 둘레)
        for k in range(14):
            x0 = 2 + k * 7 + (f * 3)
            d.ellipse([x0, wl - 3, x0 + 12, wl + 4], fill=(150, 210, 190, 46))
        out.append(im)
    return out


def bubble_frames():
    """공기 방울 (흰 — 물들임): 테 · 빛점 · 옅은 속 · 2 칸 (출렁 — 납작)"""
    out = []
    n = 32
    y, x = np.mgrid[0:n, 0:n].astype(float)
    cx = cy = (n - 1) / 2
    for f in range(2):
        sx, sy = (1.0, 1.0) if f == 0 else (1.08, 0.92)
        r = np.hypot((x - cx) / sx, (y - cy) / sy)
        R = 12.5
        rim = ((r > R - 2.2) & (r <= R)).astype(float) * 0.95
        body = (r <= R - 2.2).astype(float) * 0.22
        hl = (np.hypot(x - cx + 4.5, y - cy + 4.5) < 2.6).astype(float)
        hl2 = (np.hypot(x - cx + 1.5, y - cy + 6.8) < 1.2).astype(float) * 0.9
        a = np.clip(np.maximum.reduce([rim, body, hl, hl2]), 0, 1)
        a = np.round(a * 5) / 5
        img = np.stack([np.ones_like(a), np.ones_like(a), np.ones_like(a), a], -1)
        out.append(Image.fromarray((img * 255 + 0.5).astype(np.uint8), "RGBA"))
    return out


def sea_frames():
    """차오른 바다의 물낯 (흰 — 물들임: 서버가 바닷빛으로 · 필드에 눕힘 — 위 · 아래에서 봄): 둥근 판 (속 옅게 · 일렁이는 빛 무늬) · 가장자리 물거품 테 · 2 칸"""
    out = []
    n = 128
    y, x = np.mgrid[0:n, 0:n].astype(float)
    cx = cy = (n - 1) / 2
    r = np.hypot(x - cx, y - cy)
    R = 62.0
    th = np.arctan2(y - cy, x - cx)
    for f in range(2):
        ph = f * math.pi
        # 빛 무늬 (물결 셋이 겹친 그물 — 밝은 줄)
        w1 = np.sin(x * 0.21 + y * 0.07 + ph) + np.sin(x * -0.09 + y * 0.23 + ph * 0.7) + np.sin((x + y) * 0.13 - ph * 1.3)
        caustic = np.clip((np.abs(w1) < 0.42).astype(float), 0, 1)
        a = np.where(r <= R, 0.5 + 0.22 * caustic, 0)
        v = np.where(r <= R, 0.72 + 0.28 * caustic, 1.0)
        # 가장자리 물거품 테 (흔들리는 테)
        edge = R - 3 + 1.2 * np.sin(th * 9 + ph)
        foam = (r > edge) & (r <= R)
        a = np.where(foam, 0.92, a)
        v = np.where(foam, 1.0, v)
        a = np.round(a * 6) / 6
        v = np.round(v * 6) / 6
        img = np.stack([v, v, v, a], -1)
        out.append(Image.fromarray((np.clip(img, 0, 1) * 255 + 0.5).astype(np.uint8), "RGBA"))
    return out


# ------------------------------------------------------------------ 거대 웜 (심층의 신전): 소리 표식

def noise_frames():
    """소리 표식 (흰 — 물들임: 웜이 듣는 사람 머리 위): 가운데 점 · 양쪽으로 퍼지는 소리 물결 셋 ((( • ))) · 3 칸 (물결이 바깥으로)"""
    out = []
    W, H = 64, 32
    y, x = np.mgrid[0:H, 0:W].astype(float)
    cx, cy = (W - 1) / 2, (H - 1) / 2
    r = np.hypot(x - cx, y - cy)
    th = np.abs(np.arctan2(y - cy, np.abs(x - cx)))
    for f in range(3):
        a = (r <= 3.2).astype(float)
        for k in range(3):
            rr = 8 + k * 7 + f * 2.3
            arc = (np.abs(r - rr) < 1.4) & (th < 0.75)
            a = np.maximum(a, arc * (1.0 - 0.25 * k - 0.1 * f))
        a = np.round(np.clip(a, 0, 1) * 4) / 4
        img = np.stack([np.ones_like(a), np.ones_like(a), np.ones_like(a), a], -1)
        out.append(Image.fromarray((img * 255 + 0.5).astype(np.uint8), "RGBA"))
    return out


# ------------------------------------------------------------------ 요르문간드 (뱀의 섬): 수평선의 똬리

def coil_frames():
    """수평선 바다에서 솟은 세계뱀의 똬리 (미리 칠함 — 요르문간드 모델과 같은 빛깔): 반원 아치 몸 (검푸른 비늘 · 비늘 줄 · 안쪽 모래빛 배) · 바깥 등의 빛나는 청록 볏 가시 ·
    양옆 발광점 · 물에 잠긴 밑동의 물거품. 2 칸 (볏 빛이 흐름)"""
    out = []
    W, H = 128, 72
    y, x = np.mgrid[0:H, 0:W].astype(float)
    cx, cy = (W - 1) / 2, 66.0
    r = np.hypot(x - cx, y - cy)
    th = np.arctan2(cy - y, x - cx)  # 0 = 오른쪽 · π/2 = 위
    R1, R0 = 50.0, 33.0
    body = (r <= R1) & (r >= R0) & (y <= cy)
    for f in range(2):
        img = np.zeros((H, W, 4))
        t = (r - R0) / (R1 - R0)  # 0 = 안 (배) · 1 = 바깥 (등)
        base = np.array([0.12, 0.36, 0.36])
        scale_row = (np.floor(th / 0.11) + np.floor(t * 5)) % 2
        col = base[None, None, :] * (0.8 + 0.25 * scale_row[..., None]) * (0.75 + 0.35 * t[..., None])
        belly = t < 0.22
        col = np.where(belly[..., None], np.array([0.78, 0.66, 0.42])[None, None, :] * (0.85 + 0.15 * scale_row[..., None]), col)
        rim = (np.abs(r - R1) < 1.2) | (np.abs(r - R0) < 1.0)
        col = np.where(rim[..., None], col * 0.55, col)
        # 발광점 (등 쪽 줄)
        dots = (np.abs(t - 0.62) < 0.07) & ((np.floor(th / 0.16) % 3) == f % 3)
        col = np.where(dots[..., None], np.array([0.6, 1.0, 0.95])[None, None, :], col)
        img[..., :3] = np.where(body[..., None], col, 0)
        img[..., 3] = body * 1.0
        # 볏 가시 (바깥 등 — 빛나는 청록)
        for k in range(15):
            a = 0.12 + k * (math.pi - 0.24) / 14
            ln = 7 + 3 * ((k + f) % 2)
            for j in range(int(ln)):
                rr = R1 + j
                xx = int(round(cx + math.cos(a + 0.05 * j / ln) * rr))
                yy = int(round(cy - math.sin(a + 0.05 * j / ln) * rr))
                if 0 <= xx < W and 0 <= yy < H:
                    w = 1 if j > ln * 0.5 else 2
                    for dx in range(-w + 1, w):
                        if 0 <= xx + dx < W:
                            g = 0.75 + 0.25 * (j / ln)
                            img[yy, xx + dx, :3] = [0.45 * g, 1.0 * g, 0.95 * g] if (k + f) % 3 else [0.8, 1.0, 1.0]
                            img[yy, xx + dx, 3] = 1.0
        # 물에 잠긴 밑동의 물거품
        for k in range(30):
            fx0 = 6 + k * 4 + (f * 2)
            fy0 = H - 8 + (k % 3)
            yy0, xx0 = np.ogrid[0:H, 0:W]
            m = ((xx0 - fx0) ** 2 / 9.0 + (yy0 - fy0) ** 2 / 4.0) <= 1
            img[m] = [0.85, 0.97, 0.95, 0.85]
        img = np.round(img * 8) / 8
        out.append(Image.fromarray((np.clip(img, 0, 1) * 255 + 0.5).astype(np.uint8), "RGBA"))
    return out


# ------------------------------------------------------------------ 니드호그 (세계수의 뿌리 방): 썩은 꽃 · 날개 그림자

ROT_PETAL = (92, 34, 96)
ROT_PETAL2 = (132, 52, 120)
ROT_RIM = (190, 110, 200)
ROT_CORE = (176, 255, 90)
ROT_STEM = (60, 70, 40)


def rose_frames():
    """썩은 꽃 (미리 칠함 — 땅에서 솟아 피었다 터짐): 0 봉오리 (검보랏빛 · 초록 줄기) · 1 반쯤 핌 · 2 활짝 (꽃잎 여섯 · 빛나는 초록 속) · 3 터짐 (꽃잎이 흩어지고 포자 구름)"""
    out = []
    W = H = 48
    cx, cy = 24, 26
    for f in range(4):
        im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        d = ImageDraw.Draw(im)
        if f < 3:
            d.line([(cx, H - 2), (cx, cy + 4)], fill=ROT_STEM + (255,), width=3)
            d.polygon([(cx, H - 10), (cx - 8, H - 16), (cx - 2, H - 8)], fill=ROT_STEM + (255,))
            d.polygon([(cx, H - 13), (cx + 8, H - 19), (cx + 2, H - 11)], fill=ROT_STEM + (255,))
        if f == 0:
            d.ellipse([cx - 6, cy - 10, cx + 6, cy + 6], fill=ROT_PETAL + (255,), outline=ROT_RIM + (255,))
            d.line([(cx, cy - 9), (cx, cy + 4)], fill=ROT_PETAL2 + (255,))
            d.point((cx, cy - 4), fill=ROT_CORE + (255,))
        elif f in (1, 2):
            n = 6
            rr = 9 if f == 1 else 15
            pw = 5 if f == 1 else 7
            for k in range(n):
                a = k / n * math.tau - math.pi / 2 + (0.25 if f == 2 else 0)
                tip = (cx + math.cos(a) * rr, cy + math.sin(a) * rr * 0.8)
                l = (cx + math.cos(a - 0.5) * pw, cy + math.sin(a - 0.5) * pw * 0.8)
                r = (cx + math.cos(a + 0.5) * pw, cy + math.sin(a + 0.5) * pw * 0.8)
                d.polygon([l, tip, r, (cx, cy)], fill=(ROT_PETAL if k % 2 else ROT_PETAL2) + (255,), outline=ROT_RIM + (255,))
            cr = 3 if f == 1 else 5
            d.ellipse([cx - cr - 2, cy - cr - 2, cx + cr + 2, cy + cr + 2], fill=ROT_CORE + (110,))
            d.ellipse([cx - cr, cy - cr, cx + cr, cy + cr], fill=ROT_CORE + (255,))
            d.point((cx - 1, cy - 1), fill=(240, 255, 210, 255))
        else:
            for k in range(14):
                a = k / 14 * math.tau
                rr = 8 + (k % 4) * 4
                x, y = cx + math.cos(a) * rr, cy + math.sin(a) * rr * 0.8
                d.ellipse([x - 4, y - 3, x + 4, y + 3], fill=(150, 220, 80, 120))
            for k in range(6):
                a = k / 6 * math.tau + 0.4
                rr = 16
                x, y = cx + math.cos(a) * rr, cy + math.sin(a) * rr * 0.8
                d.polygon([(x - 2, y), (x, y - 3), (x + 2, y), (x, y + 2)], fill=ROT_PETAL2 + (255,))
            d.ellipse([cx - 7, cy - 6, cx + 7, cy + 6], fill=ROT_CORE + (160,))
        out.append(im)
    return out


def wing_frames():
    """니드호그의 날개 그림자 (흰 — 물들임: 서버가 검보랏빛 · 땅에 눕힘): 위에서 본 날개를 편 용 — 몸 · 목 · 머리 (앞 = 위) · 꼬리 · 날개 둘 (뼈 사이 막이 패임) · 2 칸 (날개 끝이 오르내림)"""
    out = []
    W, H = 128, 96
    for f in range(2):
        im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        d = ImageDraw.Draw(im)
        cx = W // 2
        sw = 0 if f == 0 else 4
        # 몸 · 목 · 머리 (위가 앞)
        d.ellipse([cx - 7, 34, cx + 7, 62], fill=(255, 255, 255, 255))
        d.polygon([(cx - 4, 36), (cx + 4, 36), (cx + 3, 16), (cx - 3, 16)], fill=(255, 255, 255, 255))
        d.polygon([(cx - 5, 18), (cx + 5, 18), (cx + 3, 6), (cx, 2), (cx - 3, 6)], fill=(255, 255, 255, 255))
        # 꼬리
        d.polygon([(cx - 4, 60), (cx + 4, 60), (cx + 2, 80), (cx + 5, 90), (cx, 94), (cx - 5, 90), (cx - 2, 80)], fill=(255, 255, 255, 255))
        # 날개 둘 (뼈 넷 · 막이 패인 뒷가장자리)
        for sx in (-1, 1):
            sh = (cx + sx * 6, 38)
            tip = (cx + sx * 62, 22 + sw)
            pts = [sh, (cx + sx * 20, 24), (cx + sx * 40, 18 + sw // 2), tip]
            pts += [(cx + sx * 56, 40 + sw), (cx + sx * 48, 36 + sw), (cx + sx * 42, 52 + sw), (cx + sx * 34, 44), (cx + sx * 26, 58), (cx + sx * 18, 48), (cx + sx * 10, 58)]
            d.polygon(pts, fill=(255, 255, 255, 255))
        out.append(im)
    return out


# ------------------------------------------------------------------ 이미르 (태초의 빙원): 눈보라 너머의 서리 거인

def giant_frames():
    """눈보라 너머 서리 거인의 그림자 (흰 — 물들임: 서버가 옅은 얼음빛 · 반투명): 넓은 어깨 · 뿔 투구 · 오른손에 늘어뜨린 몽둥이 · 다리 둘 · 아래로 갈수록 눈안개에 옅어짐.
    2 칸 (숨 — 어깨가 살짝 오르내림 · 눈 빛)"""
    out = []
    W, H = 64, 96
    for f in range(2):
        im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        d = ImageDraw.Draw(im)
        up = 1 if f else 0
        c = (255, 255, 255, 255)
        cx = 32
        # 다리
        d.polygon([(cx - 12, 60), (cx - 3, 60), (cx - 4, 94), (cx - 14, 94)], fill=c)
        d.polygon([(cx + 3, 60), (cx + 12, 60), (cx + 14, 94), (cx + 4, 94)], fill=c)
        # 몸 · 어깨
        d.polygon([(cx - 18, 26 - up), (cx + 18, 26 - up), (cx + 14, 62), (cx - 14, 62)], fill=c)
        # 팔 (오른팔 = 그림 왼쪽 · 몽둥이)
        d.polygon([(cx - 18, 27 - up), (cx - 25, 30 - up), (cx - 27, 58), (cx - 21, 60), (cx - 16, 34)], fill=c)
        d.polygon([(cx + 18, 27 - up), (cx + 25, 30 - up), (cx + 26, 56), (cx + 20, 58), (cx + 16, 34)], fill=c)
        d.polygon([(cx - 27, 56), (cx - 21, 56), (cx - 18, 90), (cx - 30, 92)], fill=c)
        # 머리 · 뿔 투구
        d.ellipse([cx - 8, 10 - up, cx + 8, 28 - up], fill=c)
        d.polygon([(cx - 8, 14 - up), (cx - 16, 4 - up), (cx - 12, 14 - up)], fill=c)
        d.polygon([(cx + 8, 14 - up), (cx + 16, 4 - up), (cx + 12, 14 - up)], fill=c)
        # 눈 (빛 — 조금 더 짙게: 물들이면 밝게 보임)
        for ex in (cx - 4, cx + 3):
            d.rectangle([ex, 18 - up, ex + 1, 19 - up], fill=(255, 255, 255, 255) if f else (235, 235, 235, 255))
        a = np.asarray(im).astype(float)
        # 아래로 갈수록 눈안개 (투명해짐)
        y = np.arange(H)[:, None]
        fade = np.clip(1.15 - (y / H) ** 2 * 0.9, 0.25, 1.0)
        a[..., 3] = a[..., 3] * fade
        a[..., 3] = np.round(a[..., 3] / 255 * 5) / 5 * 255
        out.append(Image.fromarray(a.astype(np.uint8), "RGBA"))
    return out


# ------------------------------------------------------------------ 수르트 (무스펠헤임): 불씨 · 불의 거인

def ember_frames():
    """불씨 표식 (미리 칠함 — 불씨를 받은 사람 머리 위): 달아오른 숯 덩이 (흰 노랑 속 → 주황 → 붉은 테 · 검은 딱지 무늬) · 위로 일렁이는 불꽃 혀 셋 ·
    솟는 불똥 · 옅은 빛무리. 4 칸 (불꽃 높이 · 불똥이 오름)"""
    out = []
    n = 32
    for f in range(4):
        im = Image.new("RGBA", (n, n), (0, 0, 0, 0))
        px = im.load()
        cx, cy = 15.5, 20.0
        for y in range(n):
            for x in range(n):
                r = math.hypot(x - cx, (y - cy) * 1.08)
                if r <= 6.6:
                    k = r / 6.6
                    if k < 0.35:
                        c = (255, 250, 214)
                    elif k < 0.6:
                        c = (255, 214, 92)
                    elif k < 0.82:
                        c = (255, 140, 34)
                    else:
                        c = (214, 58, 18)
                    # 검은 딱지 (숯 무늬)
                    if 0.45 < k < 0.95 and ((x * 7 + y * 3 + f) % 11 == 0 or (x * 5 + y * 9) % 13 == 0):
                        c = (70, 22, 12)
                    px[x, y] = c + (255,)
                elif r <= 9.5:
                    a = int(round((1 - (r - 6.6) / 2.9) * 0.45 * 5)) / 5
                    if a > 0:
                        px[x, y] = (255, 120, 30, int(a * 255))
        d = ImageDraw.Draw(im)
        # 불꽃 혀 셋 (가운데 · 양옆) — 칸마다 높이가 다름
        hs = [(11, 8, 9, 7), (8, 11, 6, 9), (9, 7, 10, 8), (12, 9, 8, 10)][f]
        for (bx, h, w) in ((15.5, hs[0], 5), (11.5, hs[1] - 3, 3), (19.5, hs[2] - 3, 3)):
            top = cy - 5 - h
            sway = (1 if f % 2 else -1) * (1 if bx != 15.5 else 0.5)
            d.polygon([(bx - w / 2 - 0.5, cy - 3), (bx + w / 2 + 0.5, cy - 3), (bx + sway, top)], fill=(255, 120, 26, 255))
            d.polygon([(bx - w / 4, cy - 3), (bx + w / 4, cy - 3), (bx + sway * 0.6, top + h * 0.45)], fill=(255, 212, 80, 255))
            d.point((bx + sway, top), fill=(214, 50, 16, 255))
        # 불똥 (위로 오름)
        for i, (sx, sy) in enumerate(((9, 12), (22, 10), (14, 6), (19, 3))):
            yy = int((sy - f * 2) % 14)
            d.point((sx + (i % 2), yy), fill=(255, 230, 140, 255) if i % 2 else (255, 160, 60, 255))
        out.append(_up(im, 2))
    return out


def firegiant_frames():
    """무스펠헤임 불의 거인의 그림자 (흰 — 물들임: 서버가 불빛 · 반투명): 넓은 어깨 · 굽은 뿔 · 머리의 불꽃 관 · 오른손에 하늘로 든 불꽃 칼 · 다리 둘 ·
    아래로 갈수록 아지랑이에 옅어짐. 2 칸 (불꽃 관 · 칼 불꽃이 일렁임)"""
    out = []
    W, H = 64, 96
    for f in range(2):
        im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        d = ImageDraw.Draw(im)
        c = (255, 255, 255, 255)
        cx = 36
        # 다리
        d.polygon([(cx - 12, 70), (cx - 3, 70), (cx - 5, 95), (cx - 15, 95)], fill=c)
        d.polygon([(cx + 3, 70), (cx + 12, 70), (cx + 15, 95), (cx + 5, 95)], fill=c)
        # 몸 · 어깨
        d.polygon([(cx - 17, 40), (cx + 17, 40), (cx + 13, 72), (cx - 13, 72)], fill=c)
        # 왼팔 (그림 오른쪽 — 늘어뜨림)
        d.polygon([(cx + 17, 41), (cx + 24, 44), (cx + 25, 66), (cx + 19, 68), (cx + 15, 48)], fill=c)
        # 오른팔 (그림 왼쪽 — 하늘로 든 칼)
        d.polygon([(cx - 17, 41), (cx - 24, 40), (cx - 27, 24), (cx - 21, 22), (cx - 15, 36)], fill=c)
        # 칼 (손에서 하늘로 — 손잡이 · 가로막이 · 긴 날 · 날을 따라 불꽃)
        d.line([(cx - 30, 23), (cx - 18, 20)], fill=c, width=2)
        d.polygon([(cx - 26, 21), (cx - 22, 20), (cx - 31, 2), (cx - 34, 3)], fill=c)
        for i, (fx, fy) in enumerate(((cx - 33, 5), (cx - 31, 10), (cx - 29, 14), (cx - 27, 18))):
            dx = 3 if (i + f) % 2 else -2
            d.polygon([(fx, fy), (fx + 2, fy + 1), (fx + dx - 3, fy - 4)], fill=c)
        # 머리 · 뿔 · 불꽃 관
        d.ellipse([cx - 8, 24, cx + 8, 42], fill=c)
        d.polygon([(cx - 7, 28), (cx - 15, 22), (cx - 16, 14), (cx - 11, 24)], fill=c)
        d.polygon([(cx + 7, 28), (cx + 15, 22), (cx + 16, 14), (cx + 11, 24)], fill=c)
        for i, x in enumerate(range(cx - 6, cx + 7, 3)):
            h = (5, 8, 6, 9, 5)[(i + f) % 5]
            d.polygon([(x - 1, 25), (x + 2, 25), (x + (1 if f else 0), 25 - h)], fill=c)
        # 눈 (짙게)
        for ex in (cx - 4, cx + 3):
            d.rectangle([ex, 31, ex + 1, 32], fill=(235, 235, 235, 255) if f else (255, 255, 255, 255))
        a = np.asarray(im).astype(float)
        y = np.arange(H)[:, None]
        fade = np.clip(1.15 - (y / H) ** 2 * 0.9, 0.25, 1.0)
        a[..., 3] = a[..., 3] * fade
        a[..., 3] = np.round(a[..., 3] / 255 * 5) / 5 * 255
        out.append(Image.fromarray(a.astype(np.uint8), "RGBA"))
    return out


# ------------------------------------------------------------------ 공허의 기사: 하늘의 균열 · 공허의 눈 표식

VO_CORE = (8, 4, 16)
VO_RIM = (150, 70, 230)
VO_HOT = (236, 150, 255)


def rift_frames():
    """하늘의 공허 균열 (미리 칠함 — 수평선 위에 세로로 찢어진 틈): 검은 속 (별빛 점) · 보랏빛 테 · 끝의 분홍 빛 · 둘레 옅은 빛무리 · 2 칸 (테가 일렁임 · 별빛 깜빡)"""
    out = []
    W, H = 32, 64
    for f in range(2):
        im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        px = im.load()
        cx = 15.5
        for y in range(H):
            t = (y - 2) / (H - 5)
            if t < 0 or t > 1:
                continue
            # 가운데가 넓은 찢어진 틈 (조금 휨)
            half = 7.5 * math.sin(math.pi * t) ** 0.8 + 0.6
            bend = math.sin(t * 5.0 + f * 0.6) * 1.6
            for x in range(W):
                d = abs(x - (cx + bend)) - half
                if d <= -1.6:
                    c = VO_CORE
                    if (x * 13 + y * 7 + f * 5) % 37 == 0:
                        c = (220, 200, 255)
                    px[x, y] = c + (255,)
                elif d <= 0:
                    px[x, y] = (VO_HOT if (t < 0.12 or t > 0.88 or (y + f) % 6 == 0) else VO_RIM) + (255,)
                elif d <= 3.2:
                    a = int(round((1 - d / 3.2) * 0.5 * 5)) / 5
                    if a > 0:
                        px[x, y] = VO_RIM + (int(a * 255),)
        out.append(_up(im, 2))
    return out


def voidmark_frames():
    """공허의 눈 표식 (미리 칠함 — 발자국이 공허로 무너지는 사람 머리 위): 검은 아몬드 눈 · 보랏빛 테 · 분홍 눈동자 · 위아래 작은 균열 가시 · 2 칸 (눈동자가 커졌다 작아짐)"""
    out = []
    n = 24
    for f in range(2):
        im = Image.new("RGBA", (n, n), (0, 0, 0, 0))
        px = im.load()
        cx, cy = 11.5, 11.5
        for y in range(n):
            for x in range(n):
                # 아몬드 (두 원의 겹침)
                u = (x - cx) / 10.5
                v = (y - cy) / 6.0
                k = u * u + v * v * (1 + u * u * 1.6)
                if k <= 1.0:
                    r = math.hypot(x - cx, y - cy)
                    pr = 2.6 if f else 3.4
                    if r <= pr:
                        c = (255, 214, 255) if r <= pr * 0.45 else VO_HOT
                    elif k > 0.72:
                        c = VO_RIM
                    else:
                        c = VO_CORE
                    px[x, y] = c + (255,)
                elif k <= 1.5:
                    a = int(round((1 - (k - 1) / 0.5) * 0.5 * 5)) / 5
                    if a > 0:
                        px[x, y] = VO_RIM + (int(a * 255),)
        d = ImageDraw.Draw(im)
        for (a0, a1) in (((11, 4), (12, 0)), ((12, 19), (11, 23))):
            d.line([a0, a1], fill=VO_HOT + (255,))
        out.append(_up(im, 2))
    return out


# ------------------------------------------------------------------ 목록

FRAMES = {"moon": lambda: [moon_frame()], "crow": crow_frames, "crowsit": crowsit_frames, "star": star_frames, "sun": sun_frames, "vulture": vulture_frames,
          "drop": drop_frames, "ship": ship_frames, "bubble": bubble_frames, "sea": sea_frames,
          "noise": noise_frames, "coil": coil_frames, "rose": rose_frames, "wing": wing_frames,
          "giant": giant_frames, "ember": ember_frames, "firegiant": firegiant_frames,
          "rift": rift_frames, "voidmark": voidmark_frames}
# 이름 → 미리 칠한 그림인지 (False = 흰 그림 · 서버가 물들임)
COLORED = {"moon": False, "crow": True, "crowsit": True, "star": False, "sun": False, "vulture": True, "drop": False, "ship": True, "bubble": False,
           "sea": False, "noise": False, "coil": True, "rose": True, "wing": False, "giant": False, "ember": True, "firegiant": False,
           "rift": True, "voidmark": True}


def sprites():
    """[(이름, 만들기, colored)] — vfx_sprites.SPRITES 에 더함"""
    cache = {}

    def fr(name):
        def mk():
            if name not in cache:
                cache[name] = FRAMES[name]()
            return cache[name]
        return mk
    return [("bm_" + k, fr(k), COLORED[k]) for k in FRAMES]


if __name__ == "__main__":
    if "--preview" in sys.argv:
        out = sys.argv[sys.argv.index("--preview") + 1]
        import os
        os.makedirs(out, exist_ok=True)
        for k, mk in FRAMES.items():
            ims = mk()
            W = sum(i.width for i in ims) + 8 * len(ims)
            Hh = max(i.height for i in ims)
            for bg, name in (((30, 30, 40), "dark"), ((140, 190, 230), "sky")):
                sheet = Image.new("RGBA", (W * 2, Hh * 2), bg + (255,))
                xx = 0
                for i in ims:
                    big = i.resize((i.width * 2, i.height * 2), Image.NEAREST)
                    if not COLORED[k]:
                        tint = Image.new("RGBA", big.size, (255, 150, 60, 255))
                        big = Image.composite(Image.blend(big.convert("RGBA"), tint, 0.0), big, big)
                    sheet.alpha_composite(big, (xx * 2, 0))
                    xx += i.width + 8
                sheet.save(os.path.join(out, "%s_%s.png" % (k, name)))
