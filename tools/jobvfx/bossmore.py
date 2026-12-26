"""2026-12-26 필드 보스 덧붙임 (사용자 "다른 보스도 광역으로 때리는 기믹 모션 같은것들 넣어줘" — 카드: 싸움터 연출도) 의 2D 그림 묶음 bm_*
(서버 boss.BossMore · More*.java 가 Vfx 그림으로 씀 — 도트 그림, 칸은 256 이하).

- moon (128 · 1): 하늘의 달 (흰 · 회색 — 서버가 물들임: 수확의 달 주황 · 핏빛 달 붉음). 바다 얼룩 · 구덩이 · 가장자리 어둡게 · 둘레 빛무리
- crow (64 · 6 되풀이): 나는 까마귀 (옆모습 — 검보랏빛 몸 · 보랏빛 테 · 호박빛 눈 · 날개 퍼덕임 위 → 아래)
- crowsit (64 · 2): 머리 위 · 토템 위에 앉은 까마귀 (앞모습 — 0 고개 · 1 날개를 반쯤 펴고 깍)
- star (64 · 4): 반짝이는 별 (흰 — 물들임: 전갈자리) · sun (128 · 2): 이글거리는 해 (흰 — 물들임) · vulture (64 · 4): 아래에서 본 나는 독수리 ·
  drop (48 × 64 · 2): 머리 위 독 방울 표식 (흰 — 물들임: 사막 노랑 · 바위 붉음)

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


# ------------------------------------------------------------------ 목록

FRAMES = {"moon": lambda: [moon_frame()], "crow": crow_frames, "crowsit": crowsit_frames, "star": star_frames, "sun": sun_frames, "vulture": vulture_frames,
          "drop": drop_frames}
# 이름 → 미리 칠한 그림인지 (False = 흰 그림 · 서버가 물들임)
COLORED = {"moon": False, "crow": True, "crowsit": True, "star": False, "sun": False, "vulture": True, "drop": False}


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
