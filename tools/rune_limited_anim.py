#!/usr/bin/env python3
"""2026-12-20 한정 룬 아이콘 움직임 (사용자 "한정 룬스킬 아이템 아이콘이 움직이게 할거임").

tools/rune_limited_anim.py — tools/rune_family_more.py 가 부름 (한정 룬 일곱: RUNE_LIMITED_ORDER)

assets/rpg/textures/item/rune/rune_<계열>_transcend.png 를 32 × 32 프레임 N 장 (위에서 아래로) 으로 쓰고 .mcmeta (frametime 2 · interpolate — 2.4초 돌이)
를 곁에 둠. 첫 프레임 = 예전 멈춘 그림 그대로 (HUD 스킬 칸 · 뽑기 연출 tools/vanilla_hud.py · tools/vanilla_gui_cine.py 는 첫 프레임만 씀).
움직임은 모두 t = 0 에서 0 (돌기는 대칭이라 한 바퀴 끝 = 처음):

- 모두: 무지갯빛 테두리 모서리의 반짝이가 저마다 다른 때 반짝 (십자 빛) · 끝 무렵 그림 전체를 사선으로 훑는 빛 (t 0.72 ~ 0.97)
- 무간참역 (endless): 끊어진 진홍 고리가 천천히 돎 (90° — 네 토막) · 작은 참격 여섯이 차례로 번쩍 · 큰 일섬을 따라 흰 빛이 그어짐 · 끝에서 진홍 불티
- 대지 가르기 (terra): 칼 가운데 호박빛 맥이 숨쉬듯 밝아짐 · 빛이 맥을 타고 칼끝으로 → 갈라진 땅을 따라 좌우로 번짐 · 틈에서 불티가 오름
- 세계수의 가호 (yggdrasil): 잎 지붕이 은은히 빛남 · 열매 셋이 차례로 반짝 · 가호 고리를 따라 빛이 돎 · 빛나는 잎이 떨어짐
- 심연의 낙인 (abyss): 가시 돋은 낙인 고리가 돎 (60° — 가시 여섯) · 갈라진 눈이 한 번 감았다 뜸 · 눈빛이 맥동
- 만년빙하 (glacier): 눈꽃 둘이 돌며 반짝 · 가운데 결정 모서리를 따라 흰 빛이 오르고 끝에서 반짝 · 결정들 위로 빛 띠가 지나감 · 눈이 내림
- 헬헤임의 문 (helheim): 문 안 검보랏빛 안개가 일렁임 · 왼쪽 (얼음빛) · 오른쪽 (보랏빛) 눈이 번갈아 빛남 · 가운데 금을 따라 금빛이 내려옴
- 선왕의 기록 (oath): 칼의 빛 홈을 따라 빛이 내려옴 · 꽂힌 자리 얼음 고리에서 물결이 퍼짐 · 금관 끝 반짝
- 속이는 자의 기록 (trick): 분홍 두 눈이 번갈아 깜빡이며 빛남 · 가운데 금을 따라 금빛이 내려옴 · 찢어진 웃음이 한 번 번쩍 · 꼭두각시 실을 타고 분홍 빛이 내려옴 ·
  갈고리 손톱 끝 반짝
"""
import json
import math
import os

import numpy as np
from PIL import Image

import rune_family_more as R

N = 24
FRAMETIME = 2
OUTER = 0.85  # draw_glyph 의 바깥 (빛) 두께


# ------------------------------------------------------------ 덮임 · 그리기 (rune_family_more.draw_glyph 와 같은 셈 — 첫 프레임이 같게)

def near_of(cov_out):
    near = np.zeros_like(cov_out)
    for dy in range(-2, 3):
        for dx in range(-2, 3):
            if dx == 0 and dy == 0:
                continue
            w = 0.42 if max(abs(dx), abs(dy)) == 1 else 0.16
            near = np.maximum(near, np.roll(np.roll(cov_out, dy, 0), dx, 1) * w)
    return near


def covs(shape):
    """shape(grow) → (안 덮임, 바깥 덮임, 둘레 빛)"""
    ci = R.coverage(shape(0.0))
    co = R.coverage(shape(OUTER))
    return ci, co, near_of(co)


def comp(img, cv, core, mid, glow):
    """draw_glyph 와 같은 겹 그리기 (색은 (3,) 또는 (32, 32, 3)) → 반올림한 새 그림"""
    ci, co, near = cv
    core, mid, glow = (np.broadcast_to(np.asarray(c, float), (32, 32, 3)) for c in (core, mid, glow))
    px = img[..., :3]
    g = (near * (1 - co))[..., None]
    px = px * (1 - g) + glow * g
    px = px * (1 - co[..., None]) + mid * co[..., None]
    px = px * (1 - ci[..., None]) + core * ci[..., None]
    out = img.copy()
    out[..., :3] = px
    return np.clip(np.round(out), 0, 255)


def rotated(shape, cx, cy, deg):
    """shape 를 (cx, cy) 둘레로 deg 도 돌린 꼴 (화면 좌표 — + 가 시계 방향)"""
    if abs(deg) < 1e-9:
        return shape
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)

    def make(g):
        f = shape(g)
        return lambda x, y: f(cx + (x - cx) * c + (y - cy) * s, cy - (x - cx) * s + (y - cy) * c)
    return make


def scaled(shape, cx, cy, sx, sy):
    def make(g):
        f = shape(g)
        return lambda x, y: f(cx + (x - cx) / sx, cy + (y - cy) / sy)
    return make


# ------------------------------------------------------------ 덧그림 (밝힘 · 반짝 · 불티)

def bump(t, at, w):
    """t 가 at 에서 1, ±w 밖에서 0 (부드럽게 — 돌이를 넘어가며 이어짐)"""
    d = abs(((t - at) + 0.5) % 1.0 - 0.5)
    if d >= w:
        return 0.0
    return 0.5 + 0.5 * math.cos(math.pi * d / w)


def lighten(img, amount, color=(255, 255, 255)):
    """amount (32, 32) 0 ~ 1 만큼 color 쪽으로 (알파는 그대로 — 투명한 곳은 그대로)"""
    a = np.clip(amount, 0, 1)[..., None] * (img[..., 3:4] / 255.0)
    out = img.copy()
    out[..., :3] = img[..., :3] * (1 - a) + np.asarray(color, float) * a
    return out


def add_glow(img, amount, color):
    """빛을 더함 (밝은 쪽으로만 — 덧셈) · 투명한 곳엔 알파도 조금"""
    a = np.clip(amount, 0, 1)
    out = img.copy()
    out[..., :3] = np.minimum(255, img[..., :3] + np.asarray(color, float) * a[..., None])
    out[..., 3] = np.maximum(img[..., 3], np.minimum(255, a * 255))
    return out


YY, XX = np.mgrid[0:32, 0:32] + 0.5


def dot(x, y, r):
    """(x, y) 가운데 반지름 r 의 부드러운 점 (0 ~ 1)"""
    d = np.hypot(XX - x, YY - y)
    return np.clip(1 - d / r, 0, 1)


def cross(x, y, arm, k):
    """네 갈래 반짝 (가운데 + 가는 십자 — 길이 arm)"""
    d = np.clip(1 - np.hypot(XX - x, YY - y) / 1.1, 0, 1)
    h = np.clip(1 - np.abs(YY - y) / 0.6, 0, 1) * np.clip(1 - np.abs(XX - x) / max(arm, 0.1), 0, 1)
    v = np.clip(1 - np.abs(XX - x) / 0.6, 0, 1) * np.clip(1 - np.abs(YY - y) / max(arm, 0.1), 0, 1)
    return np.maximum(d, np.maximum(h, v)) * k


def along(p0, p1, u0, w):
    """선분 p0 → p1 위의 몫 u0 둘레 (±w 몫) 밝기 (선분에서 먼 곳은 0 — 덮임과 곱해서 씀)"""
    dx, dy = p1[0] - p0[0], p1[1] - p0[1]
    L2 = dx * dx + dy * dy
    u = ((XX - p0[0]) * dx + (YY - p0[1]) * dy) / L2
    return np.clip(1 - np.abs(u - u0) / w, 0, 1)


# ------------------------------------------------------------ 모두 (테두리 반짝이 · 훑는 빛)

SPARKS = [(5.5, 4.5, 0.18), (23.0, 4.0, 0.42), (27.5, 9.5, 0.6), (8.5, 26.5, 0.33), (26.5, 27.0, 0.82)]


def common(img, t):
    for x, y, at in SPARKS:
        k = bump(t, at, 0.07)
        if k > 0:
            img = add_glow(img, cross(x, y, 2.6, k), (255, 250, 236))
    k = (t - 0.72) / 0.25
    if 0 <= k <= 1:
        s = (XX + YY) * 0.7071
        c = -4 + 52 * k
        band = np.clip(1 - np.abs(s - c) / 2.4, 0, 1) * 0.42 * math.sin(math.pi * k) ** 0.5
        img = lighten(img, band)
    return img


# ------------------------------------------------------------ 계열마다

def frames_endless():
    L = R.endless_layers()
    ring, small, big = L
    cx, cy = 16.0, 15.6
    cuts = [((9.2, 14.4), (16.4, 9.2), 0.6), ((15.4, 22.8), (22.8, 17.4), 0.6), ((10.0, 9.6), (14.6, 14.2), 0.5), ((17.4, 17.2), (21.8, 21.6), 0.5),
            ((19.2, 8.0), (22.6, 11.4), 0.42), ((9.4, 18.6), (12.4, 21.6), 0.42)]
    cut_cov = [R.coverage(R.seg(p0[0], p0[1], p1[0], p1[1], w + 0.45)) for p0, p1, w in cuts]
    small_cv, big_cv = covs(small[0]), covs(big[0])
    out = []
    for i in range(N):
        t = i / N
        img = STONE.copy()
        img = comp(img, covs(rotated(ring[0], cx, cy, 90 * t)), *ring[1:])
        img = comp(img, small_cv, *small[1:])
        img = comp(img, big_cv, *big[1:])
        for k, cc in enumerate(cut_cov):
            f = bump(t, 0.08 + k * 0.075, 0.06)
            if f > 0:
                img = add_glow(img, near_of(cc) * f * 0.9, (150, 10, 24))
                img = lighten(img, cc * f)
        f = (t - 0.52) / 0.16
        if 0 <= f <= 1:
            line = along((7.4, 21.4), (24.0, 9.0), f, 0.16) * big_cv[1]
            img = add_glow(img, near_of(line) * 1.6, (200, 20, 40))
            img = lighten(img, line)
        for j, (sx, sy, dx, dy) in enumerate(((24.0, 9.0, 1.6, -2.2), (24.0, 9.0, 2.6, -0.6), (7.4, 21.4, -2.0, 1.6))):
            f = (t - 0.62 - j * 0.03) / 0.14
            if 0 <= f <= 1:
                img = add_glow(img, dot(sx + dx * f, sy + dy * f, 0.9) * (1 - f), (255, 70, 60))
        out.append(common(img, t))
    return out


def frames_terra():
    crack, sword, vein = R.terra_layers()
    crack_cv, sword_cv, vein_cv = covs(crack[0]), covs(sword[0]), covs(vein[0])
    out = []
    for i in range(N):
        t = i / N
        img = STONE.copy()
        img = comp(img, crack_cv, *crack[1:])
        img = comp(img, sword_cv, *sword[1:])
        img = comp(img, vein_cv, *vein[1:])
        # 맥이 숨쉼
        p = 0.5 - 0.5 * math.cos(2 * math.pi * t)
        img = add_glow(img, vein_cv[2] * (1 - vein_cv[1]) * p * 0.8, (120, 50, 0))
        img = lighten(img, vein_cv[0] * p * 0.35, (255, 236, 170))
        # 빛이 맥을 타고 칼끝으로 (0.1 ~ 0.4) → 땅의 틈을 따라 좌우로 (0.38 ~ 0.7)
        f = (t - 0.1) / 0.3
        if 0 <= f <= 1:
            img = lighten(img, along((16.0, 9.0), (16.0, 22.4), f, 0.14) * vein_cv[1] * 0.9, (255, 246, 200))
        f = (t - 0.38) / 0.32
        if 0 <= f <= 1:
            w = np.clip(1 - np.abs(np.abs(XX - 16.0) - 10.5 * f) / 2.2, 0, 1) * (1 - f * 0.4)
            img = add_glow(img, near_of(crack_cv[1] * w) * 1.4, (140, 60, 0))
            img = lighten(img, crack_cv[1] * w * 0.85, (255, 226, 130))
        for j, (x0, at) in enumerate(((11.6, 0.5), (20.6, 0.6), (14.2, 0.78), (18.0, 0.2))):
            f = (t - at) / 0.22
            if 0 <= f <= 1:
                img = add_glow(img, dot(x0 + math.sin(f * 5 + j) * 0.6, 22.6 - 6.5 * f, 0.85) * (1 - f) * 0.95, (255, 150, 40))
        out.append(common(img, t))
    return out


def frames_yggdrasil():
    halo, crown, wood, fruits = R.yggdrasil_layers()
    cvs = [covs(l[0]) for l in (halo, crown, wood, fruits)]
    fr = [(12.6, 10.4, 0.12), (16.0, 7.4, 0.34), (19.4, 10.4, 0.56)]
    out = []
    for i in range(N):
        t = i / N
        img = STONE.copy()
        for l, cv in zip((halo, crown, wood, fruits), cvs):
            img = comp(img, cv, *l[1:])
        p = 0.5 - 0.5 * math.cos(2 * math.pi * t)
        img = lighten(img, cvs[1][1] * p * 0.2, (200, 255, 190))
        for x, y, at in fr:
            k = bump(t, at, 0.08)
            if k > 0:
                img = add_glow(img, cross(x, y, 2.2, k), (255, 250, 200))
        # 가호 고리를 따라 도는 빛 (왼쪽 아래 끝 140° → 위 → 오른쪽 아래 끝 40°, 0.15 ~ 0.75)
        f = (t - 0.15) / 0.6
        if 0 <= f <= 1:
            a = math.radians(140 + 260 * f)
            hx, hy = 16.0 + 9.3 * math.cos(a), 15.2 + 9.3 * math.sin(a)
            k = math.sin(math.pi * f)
            img = add_glow(img, dot(hx, hy, 2.6) * cvs[0][1] * k, (140, 255, 160))
            img = lighten(img, dot(hx, hy, 1.8) * cvs[0][1] * k, (255, 255, 236))
        # 떨어지는 빛 잎 둘
        for j, (x0, at) in enumerate(((13.0, 0.05), (19.5, 0.5))):
            f = (t - at) / 0.42
            if 0 <= f <= 1:
                x = x0 + math.sin(f * 7 + j * 2) * 1.2
                y = 12.0 + 12.0 * f
                img = add_glow(img, dot(x, y, 0.95) * math.sin(math.pi * f) * 0.95, (150, 255, 150))
        out.append(common(img, t))
    return out


def frames_abyss():
    chains, seal, tri, eye = R.abyss_layers()
    cx, cy = 16.0, 15.0
    chains_cv, tri_cv = covs(chains[0]), covs(tri[0])
    eye_cv0 = covs(eye[0])
    out = []
    for i in range(N):
        t = i / N
        img = STONE.copy()
        img = comp(img, chains_cv, *chains[1:])
        img = comp(img, covs(rotated(seal[0], cx, cy, 60 * t)), *seal[1:])
        img = comp(img, tri_cv, *tri[1:])
        # 눈: 0.42 ~ 0.58 에 감았다 뜸 (세로로 오므림)
        b = bump(t, 0.5, 0.08)
        ecv = eye_cv0 if b <= 0 else covs(scaled(eye[0], cx, cy - 0.6, 1.0, max(0.12, 1 - b)))
        img = comp(img, ecv, *eye[1:])
        p = 0.5 - 0.5 * math.cos(2 * math.pi * t * 2)
        img = add_glow(img, ecv[2] * (1 - ecv[1]) * p * 1.1, (150, 10, 110))
        img = lighten(img, ecv[0] * p * 0.4)
        out.append(common(img, t))
    return out


def frames_glacier():
    floor, crystals, edge, f1, f2 = R.glacier_layers()
    floor_cv, cr_cv, edge_cv = covs(floor[0]), covs(crystals[0]), covs(edge[0])
    out = []
    for i in range(N):
        t = i / N
        img = STONE.copy()
        img = comp(img, floor_cv, *floor[1:])
        img = comp(img, cr_cv, *crystals[1:])
        img = comp(img, edge_cv, *edge[1:])
        img = comp(img, covs(rotated(f1[0], 9.4, 8.2, 60 * t)), *f1[1:])
        img = comp(img, covs(rotated(f2[0], 22.8, 7.4, -60 * t)), *f2[1:])
        for x, y, at in ((9.4, 8.2, 0.3), (22.8, 7.4, 0.68)):
            k = bump(t, at, 0.08)
            if k > 0:
                img = add_glow(img, cross(x, y, 2.8, k), (220, 245, 255))
        # 가운데 결정 모서리를 따라 오르는 흰 빛 (0.1 ~ 0.4) → 끝에서 반짝 (0.44)
        f = (t - 0.1) / 0.3
        if 0 <= f <= 1:
            img = lighten(img, along((16.0, 21.8), (16.0, 8.4), f, 0.16) * cr_cv[1] * 0.95)
        k = bump(t, 0.44, 0.06)
        if k > 0:
            img = add_glow(img, cross(16.0, 6.6, 3.0, k), (230, 248, 255))
        # 결정들 위로 지나는 빛 띠 (0.5 ~ 0.75 — 아래에서 위로)
        f = (t - 0.5) / 0.25
        if 0 <= f <= 1:
            band = np.clip(1 - np.abs(YY - (24 - 18 * f)) / 1.8, 0, 1) * math.sin(math.pi * f)
            img = lighten(img, band * cr_cv[1] * 0.45, (236, 250, 255))
        # 내리는 눈
        for j, (x0, at) in enumerate(((12.5, 0.08), (19.5, 0.36), (15.0, 0.62))):
            f = (t - at) / 0.34
            if 0 <= f <= 1:
                img = add_glow(img, dot(x0 + math.sin(f * 6 + j) * 0.8, 5.5 + 17 * f, 0.8) * math.sin(math.pi * f) * 0.85, (235, 248, 255))
        out.append(common(img, t))
    return out


def frames_helheim():
    inside, arch, seam, eye_l, eye_r, sill = R.helheim_layers()
    cvs = [covs(l[0]) for l in (inside, arch, seam, eye_l, eye_r, sill)]
    rng = np.random.default_rng(7)
    ph = rng.uniform(0, 2 * math.pi, (4,))
    out = []
    for i in range(N):
        t = i / N
        img = STONE.copy()
        img = comp(img, cvs[0], *inside[1:])
        # 문 안 검보랏빛 안개 (일렁임 — 한 돌이에 숨쉬듯 짙어졌다 옅어짐)
        k = math.sin(math.pi * t) ** 2
        if k > 0:
            m = (np.sin(XX * 0.9 + YY * 0.35 + 2 * math.pi * t + ph[0]) + np.sin(YY * 0.8 - XX * 0.3 - 2 * math.pi * t * 2 + ph[1])
                 + np.sin((XX + YY) * 0.55 + 2 * math.pi * t + ph[2])) / 3
            m = np.clip(m, 0, 1) * cvs[0][0] * k
            img = add_glow(img, m * 0.85, (90, 40, 140))
        img = comp(img, cvs[1], *arch[1:])
        img = comp(img, cvs[2], *seam[1:])
        img = comp(img, cvs[3], *eye_l[1:])
        img = comp(img, cvs[4], *eye_r[1:])
        img = comp(img, cvs[5], *sill[1:])
        for cv, at, col in ((cvs[3], 0.22, (60, 150, 255)), (cvs[4], 0.6, (150, 70, 255))):
            k = bump(t, at, 0.16)
            if k > 0:
                img = add_glow(img, cv[2] * (1 - cv[1]) * k * 1.6, col)
                img = lighten(img, cv[0] * k * 0.6)
        f = (t - 0.36) / 0.22
        if 0 <= f <= 1:
            img = lighten(img, along((16.0, 9.6), (16.0, 23.6), f, 0.14) * cvs[2][1] * 0.9, (255, 240, 180))
        out.append(common(img, t))
    return out


def frames_oath():
    ring, blade, fuller, grip, guard, crown = R.oath_layers()
    cvs = [covs(l[0]) for l in (ring, blade, fuller, grip, guard, crown)]
    out = []
    for i in range(N):
        t = i / N
        img = STONE.copy()
        img = comp(img, cvs[0], *ring[1:])
        # 꽂힌 자리 얼음 고리에서 퍼지는 물결 (0.42 ~ 0.8)
        f = (t - 0.42) / 0.38
        if 0 <= f <= 1:
            s = 1 + 0.42 * f
            rc = R.coverage(scaled(ring[0], 16.0, 24.0, s, s * 0.9)(0.2))
            img = add_glow(img, rc * (1 - f) ** 1.2 * 0.95, (120, 200, 255))
        for l, cv in zip((blade, fuller, grip, guard, crown), cvs[1:]):
            img = comp(img, cv, *l[1:])
        p = 0.5 - 0.5 * math.cos(2 * math.pi * t)
        img = lighten(img, cvs[1][1] * p * 0.12, (226, 248, 255))
        f = (t - 0.08) / 0.32
        if 0 <= f <= 1:
            img = lighten(img, along((16.0, 10.4), (16.0, 25.4), f, 0.14) * cvs[1][1] * 0.95)
        k = bump(t, 0.86, 0.06)
        if k > 0:
            img = add_glow(img, cross(16.0, 1.8, 2.6, k), (255, 240, 190))
        out.append(common(img, t))
    return out


def frames_trick():
    layers = R.trick_layers()
    cvs = [covs(l[0]) for l in layers]
    thread, left, right, seam, eye_l, eye_r, grin, claw = range(8)
    out = []
    for i in range(N):
        t = i / N
        img = STONE.copy()
        for l, cv in zip(layers, cvs):
            img = comp(img, cv, *l[1:])
        # 꼭두각시 실을 타고 내려오는 분홍 빛 (0.02 ~ 0.3)
        f = (t - 0.02) / 0.28
        if 0 <= f <= 1:
            img = add_glow(img, along((16.0, 0.6), (16.0, 6.6), f, 0.2) * cvs[thread][1] * 1.4, (255, 120, 220))
        # 두 눈이 번갈아 빛남 (왼쪽 0.3 · 오른쪽 0.55)
        for cv, at in ((cvs[eye_l], 0.3), (cvs[eye_r], 0.55)):
            k = bump(t, at, 0.12)
            if k > 0:
                img = add_glow(img, cv[2] * (1 - cv[1]) * k * 1.8, (255, 90, 210))
                img = lighten(img, cv[0] * k * 0.5)
        # 가운데 금을 따라 금빛이 내려옴 (0.36 ~ 0.62)
        f = (t - 0.36) / 0.26
        if 0 <= f <= 1:
            img = lighten(img, along((16.0, 7.0), (16.0, 24.2), f, 0.16) * cvs[seam][1] * 0.95, (255, 236, 170))
        # 찢어진 웃음이 한 번 번쩍 (0.66)
        k = bump(t, 0.66, 0.07)
        if k > 0:
            img = add_glow(img, cvs[grin][2] * (1 - cvs[grin][1]) * k * 1.6, (255, 80, 200))
        # 갈고리 손톱 끝 반짝 (0.84)
        k = bump(t, 0.84, 0.06)
        if k > 0:
            img = add_glow(img, cross(25.6, 6.4, 2.4, k), (255, 236, 180))
        out.append(common(img, t))
    return out


def frames_freyr():
    """프레이의 검: 둘레의 금빛 참격 셋이 돎 (120° — 셋이 같은 꼴이라 한 돌이 끝 = 처음) · 햇빛 홈을 따라 빛이 칼끝으로 오름 · 에메랄드 반짝 · 코등이 빛살이 번쩍 ·
    칼끝 반짝"""
    layers = R.freyr_layers()
    cvs = [covs(l[0]) for l in layers]
    spin, blade, fuller, grip, guard, gem, pommel = range(7)
    out = []
    for i in range(N):
        t = i / N
        img = STONE.copy()
        for j, (l, cv) in enumerate(zip(layers, cvs)):
            if j == spin:
                cv = covs(R.freyr_spin(120.0 * t))
            img = comp(img, cv, *l[1:])
        # 햇빛 홈을 따라 빛이 칼끝으로 (0.08 ~ 0.4)
        f = (t - 0.08) / 0.32
        if 0 <= f <= 1:
            img = lighten(img, along((16.0, 17.6), (16.0, 4.0), f, 0.18) * cvs[fuller][1] * 1.1, (255, 240, 180))
            img = add_glow(img, along((16.0, 17.6), (16.0, 4.0), f, 0.2) * cvs[blade][2] * 0.6, (255, 210, 110))
        # 에메랄드 반짝 (0.48)
        k = bump(t, 0.48, 0.08)
        if k > 0:
            img = add_glow(img, cvs[gem][2] * k * 1.6, (120, 255, 170))
        # 코등이 빛살 번쩍 (0.6)
        k = bump(t, 0.6, 0.08)
        if k > 0:
            img = add_glow(img, cvs[guard][2] * (1 - cvs[guard][1]) * k * 1.4, (255, 220, 120))
        # 칼끝 반짝 (0.8)
        k = bump(t, 0.8, 0.06)
        if k > 0:
            img = add_glow(img, cross(16.0, 3.8, 2.6, k), (255, 248, 210))
        out.append(common(img, t))
    return out


FRAMES = {"endless": frames_endless, "terra": frames_terra, "yggdrasil": frames_yggdrasil, "abyss": frames_abyss, "glacier": frames_glacier,
          "helheim": frames_helheim, "oath": frames_oath, "trick": frames_trick,
          "freyr": frames_freyr}

STONE = None


def make(fam, stone, path):
    """stone = 무지갯빛 테두리 돌 (float 32 × 32 × 4) → path (.png 프레임 줄 + .mcmeta)"""
    global STONE
    STONE = np.clip(np.round(stone), 0, 255)
    frames = FRAMES[fam]()
    strip = np.concatenate([np.clip(np.round(f), 0, 255) for f in frames], 0).astype(np.uint8)
    Image.fromarray(strip, "RGBA").save(path)
    with open(path + ".mcmeta", "w", encoding="utf-8") as f:
        json.dump({"animation": {"frametime": FRAMETIME, "interpolate": True}}, f)
        f.write("\n")
    return strip


def first_frame(im):
    """세로로 프레임을 이은 그림이면 첫 프레임만 (HUD · 뽑기 연출 그림판이 씀)"""
    if im.height > im.width:
        return im.crop((0, 0, im.width, im.width))
    return im
