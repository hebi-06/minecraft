#!/usr/bin/env python3
"""2026-11-28 전사 각성 자이언트 슬레이어 (워로드 대신) · 수호기사 각성 이그드라실 워든 (피닉스 가드 대신) 스킬 아이콘 (메이플식 네모 그림 32×32 —
tools/job_skill_icons.py 와 같은 방식, 그 스크립트가 함께 부름). 사용자 "전사 각성과 수호기사 각성을 추가할거임" · 고른 것 「자이언트 슬레이어」 · 「이그드라실 워든」.
다른 게임 그림을 쓰지 않음 (느낌만 — 이 스크립트가 처음부터 그림).
색: 자이언트 슬레이어 = 붉은 룬 (첫째) · 서리 낀 강철 (둘째 — 무쇠 도끼머리 · 서리 날 · 붉은 룬 글자, 잿빛 밤 바탕),
이그드라실 워든 = 이끼 초록 (첫째) · 꽃빛 (둘째 — 나무껍질 갈색 뿌리 · 이끼 · 꽃잎, 짙은 숲 밤 바탕) — jobs.json advance."""
import math
import os
import sys

from PIL import ImageChops

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from job_skill_icons import WHITE, backdrop, crescent, disc, finish, glow, layer, line, mask, mix, poly, ring, stack, star  # noqa: E402
from job_skill_icons_adv import (ellipse, ground, heart_mask, lighter, petal, ribbon, rock_layer, rock_spike, slash, tapered,  # noqa: E402
                                 tongue)
from job_skill_icons_four import kite  # noqa: E402

BLACK = (0, 0, 0)

# ------------------------------------------------------------ 자이언트 슬레이어 (빛: 붉은 룬 → 서리 낀 강철 — 잿빛 밤 바탕)

GS_NIGHT = (16, 9, 10)
IRON_HI = (158, 154, 160)
IRON = (88, 86, 96)
IRON_LO = (30, 28, 34)
HAFT = (104, 78, 58)
HAFT_LO = (48, 34, 24)
HAFT_HI = (150, 118, 90)


def gs_back(A, B):
    return backdrop(mix(A, GS_NIGHT, 0.86), mix(A, (90, 28, 22), 0.45))


EARTH_HI = (64, 46, 38)
EARTH_LO = (22, 14, 12)


def earth_layer(m):
    return layer(m, EARTH_HI, EARTH_LO)


def giant_axe_masks(head, tail, blade=8.0, side=1):
    """거인의 도끼 (tools/vfx_hd.py giant_axe 와 같은 꼴 — 아이콘 크기에서 또렷하게): tail (자루 끝) → head (자루 위끝). 날 = 자루 위끝 한쪽 (side) 의 넓은
    초승달 날 (위 뿔 · 아래로 길게 늘어진 턱) · 반대쪽 네모난 망치머리 · 자루 끝 쇠고리 셋. 자루 · 도끼머리 · 서리 날 · 붉은 룬 글자 · 쇠고리"""
    hx, hy = head
    tx, ty = tail
    L = math.hypot(hx - tx, hy - ty)
    ux, uy = (hx - tx) / L, (hy - ty) / L
    px, py = -uy * side, ux * side
    k = blade / 8.0

    def at(u, p):
        return (hx + ux * u * k + px * p * k, hy + uy * u * k + py * p * k)

    handle = mask()
    line(handle, [tail, at(2.0, 0.0)], 2.0)
    bands = mask()
    for t in (0.1, 0.22, 0.6):
        cx, cy = tx + (hx - tx) * t, ty + (hy - ty) * t
        line(bands, [(cx + px * 1.3, cy + py * 1.3), (cx - px * 1.3, cy - py * 1.3)], 0.8)
    head_m = mask()
    outer = [at(4.6, 5.2), at(3.2, 6.6), at(1.2, 7.4), at(-1.4, 7.3), at(-3.8, 6.5), at(-6.0, 4.8)]
    poly(head_m, [at(1.8, 1.0), at(3.0, 2.4)] + outer + [at(-3.6, 3.2), at(-2.0, 1.5), at(-1.8, 1.0)])
    poly(head_m, [at(2.0, 1.1), at(2.0, -1.1), at(-2.0, -1.1), at(-2.0, 1.1)])
    poly(head_m, [at(1.5, -1.0), at(1.5, -3.4), at(-1.5, -3.4), at(-1.5, -1.0)])
    edge = mask()
    line(edge, outer, 1.0)
    rune = mask()
    line(rune, [at(1.8, 2.8), at(0.2, 4.6), at(-1.0, 3.2), at(-2.6, 5.0)], 0.6)
    return handle, bands, head_m, edge, rune


def giant_axe(head, tail, A, B, blade=8.0, side=1, ghost=0.0):
    """무쇠 도끼머리 · 서리 날 · 붉은 룬 (ghost 만큼 붉은 룬 빛 쪽으로 옅게 — 커지는 도끼의 환영)"""
    handle, bands, head_m, edge, rune = giant_axe_masks(head, tail, blade, side)
    fade = (lambda c: mix(c, mix(A, GS_NIGHT, 0.4), ghost)) if ghost > 0 else (lambda c: c)
    return [layer(handle, fade(HAFT_HI), fade(HAFT_LO), fade(mix(HAFT_HI, WHITE, 0.2)), None),
            layer(bands, fade(IRON_HI), fade(IRON_LO)),
            layer(head_m, fade(IRON_HI), fade(IRON), fade(mix(B, WHITE, 0.3)), fade(IRON_LO), axis=(0.7, 0.7)),
            layer(edge, fade(WHITE), fade(B)), layer(rune, fade(mix(A, WHITE, 0.55)), fade(A))]


def axe_glow_mask(head, tail, blade=8.0, side=1):
    m = mask()
    for mm in giant_axe_masks(head, tail, blade, side):
        m = lighter(m, mm)
    return m


def rune_cracks(m, x0, y0, pts_list, w):
    for pts in pts_list:
        line(m, [(x0, y0)] + list(pts), w)
    return m


def chunks(m, pts):
    """튀는 돌 조각 (모난 네모)"""
    for x, y, r, a in pts:
        aa = math.radians(a)
        poly(m, [(x + math.cos(aa + t) * r * s, y + math.sin(aa + t) * r * s) for t, s in ((0.0, 1.0), (1.7, 0.8), (3.1, 1.0), (4.5, 0.75))])
    return m


def giantslayer_cleave(A, B):
    # 자이언트 폴: 위 뒤에서 앞 땅으로 크게 내려친 궤적 (넓은 초승달 — 끝이 밝음) · 땅에 박힌 커다란 도끼 (날이 아래) · 앞으로 뻗어 나가며 넓어지는 갈라진 땅 띠 (붉은 룬 빛
    # 금) · 맞은 자리 섬광 · 튀는 돌
    trail = mask()
    crescent(trail, 19.0, 20.0, 15.0, 4.2, 196, 262)
    trail_hi = mask()
    crescent(trail_hi, 19.0, 20.0, 15.2, 1.2, 225, 262)
    gnd = ground(22.6)
    strip = mask()
    poly(strip, [(12.6, 22.6), (17.4, 22.6), (25.0, 31.0), (5.0, 31.0)])
    cracks = mask()
    rune_cracks(cracks, 15.0, 23.0, (((13.6, 26.0), (10.6, 28.4), (8.6, 31.0)), ((16.0, 26.6), (15.0, 29.0), (16.4, 31.0)),
                                     ((17.6, 25.4), (20.6, 28.0), (22.0, 31.0))), 0.8)
    hit = mask()
    star(hit, 15.0, 22.6, 6.2, 0.15)
    rocks = mask()
    chunks(rocks, ((5.6, 18.4, 1.4, 20), (25.4, 17.0, 1.6, 60), (8.4, 14.0, 0.9, 10), (27.6, 23.6, 1.0, 40)))
    axe = giant_axe((14.6, 18.4), (26.0, 2.0), A, B, blade=8.6, side=1)
    dark = mix(A, BLACK, 0.8)
    subject = stack(layer(trail, mix(B, WHITE, 0.2), mix(A, GS_NIGHT, 0.35), WHITE, None, axis=(1, 0)), layer(trail_hi, WHITE, B),
                    earth_layer(gnd), layer(strip, (24, 12, 10), dark), layer(cracks, mix(A, WHITE, 0.45), A),
                    layer(rocks, (150, 122, 96), (92, 70, 52), None, (40, 28, 20)), *axe, layer(hit, WHITE, A))
    return finish(subject, [glow(lighter(trail, trail_hi), B, 1.4, 0.7), glow(lighter(cracks, hit), A, 1.8, 1.0)], gs_back(A, B))


def giantslayer_leap(A, B):
    # 퀘이크 리프: 왼쪽 아래에서 높이 솟았다 내려오는 점선 포물선 (뛰어오름) · 가운데로 내리찍는 커다란 도끼 (날이 아래) · 땅의 둥근 충격파 고리 둘 · 둥근 금 (붉은 룬 빛) ·
    # 고리 둘레에서 바깥으로 기울어 솟는 돌창 · 섬광
    arc = mask()
    for i in range(6):
        t0, t1 = i / 6 + 0.02, i / 6 + 0.1

        def pt(t):
            return (2.0 + 11.0 * t, 24.0 - 21.0 * math.sin(math.pi * 0.62 * t))
        line(arc, [pt(t0), pt(t1)], 1.0)
    rings = mask()
    for rx, ry, w in ((13.4, 3.6, 1.0), (8.6, 2.2, 0.8)):
        line(rings, [(16.0 + math.cos(math.radians(a)) * rx, 26.0 + math.sin(math.radians(a)) * ry) for a in range(0, 361, 8)], w)
    gnd = ground(24.0)
    cracks = mask()
    for a in (200, 240, 300, 340, 20, 160):
        r = math.radians(a)
        line(cracks, [(16.0 + math.cos(r) * 2.0, 26.0 + math.sin(r) * 0.6), (16.0 + math.cos(r) * 6.0, 26.0 + math.sin(r) * 1.8)], 0.7)
    spikes = mask()
    for bx, h, lean, w in ((3.6, 9.0, -2.0, 4.0), (28.4, 9.0, 2.0, 4.0), (8.0, 6.0, -1.2, 3.2), (24.0, 6.0, 1.2, 3.2)):
        rock_spike(spikes, bx, 27.6, h, lean, w)
    hit = mask()
    star(hit, 15.6, 24.4, 6.0, 0.15)
    axe = giant_axe((15.4, 17.6), (21.6, 1.4), A, B, blade=8.4, side=1)
    subject = stack(earth_layer(gnd), layer(rings, mix(A, WHITE, 0.35), A), layer(cracks, mix(A, WHITE, 0.45), A),
                    rock_layer(spikes, A), layer(arc, mix(B, WHITE, 0.3), B), *axe, layer(hit, WHITE, A))
    return finish(subject, [glow(lighter(rings, cracks), A, 1.7, 0.95), glow(hit, A, 2.0, 1.0)], gs_back(A, B))


def giantslayer_sweep(A, B):
    # 타이탄 스윕: 앞을 가로로 크게 휩쓴 넓은 초승달 궤적 (왼쪽에서 오른쪽으로 — 오른쪽 끝이 굵고 밝음 · 서리 날 테) · 궤적 끝의 커다란 도끼 (날이 도는 쪽) · 밖으로 밀려나는 바람 줄 ·
    # 서리 눈꽃 (둔화) · 땅의 고리
    gnd = mask()
    ellipse(gnd, 16.0, 27.0, 15.0, 4.0)
    ring_l = mask()
    line(ring_l, [(16.0 + math.cos(math.radians(a)) * 12.8, 27.0 + math.sin(math.radians(a)) * 3.2) for a in range(0, 361, 6)], 0.8)
    arc = mask()
    pts = [(16.0 + math.cos(math.radians(a)) * 13.6, 8.0 + math.sin(math.radians(a)) * 11.0) for a in range(160, 14, -6)]
    tapered(arc, pts, 0.6, 7.4)
    edge = mask()
    pts2 = [(16.0 + math.cos(math.radians(a)) * 16.4, 8.0 + math.sin(math.radians(a)) * 13.4) for a in range(130, 14, -6)]
    tapered(edge, pts2, 0.3, 1.6)
    push = mask()
    for x, y, L in ((29.0, 6.0, 2.4), (30.6, 11.0, 2.0), (28.6, 22.6, 1.8)):
        tapered(push, [(x - L, y), (x + L, y)], 0.2, 1.0)
    frost = mask()
    for x, y, r in ((5.0, 5.0, 1.8), (10.6, 2.6, 1.2), (21.0, 3.0, 1.4)):
        star(frost, x, y, r, 0.24)
    axe = giant_axe((25.0, 10.6), (14.6, 24.4), A, B, blade=8.0, side=-1)
    subject = stack(earth_layer(gnd), layer(ring_l, mix(A, WHITE, 0.4), A), layer(arc, mix(A, WHITE, 0.5), mix(A, BLACK, 0.15), WHITE, mix(A, BLACK, 0.4), axis=(1, 0)),
                    layer(edge, WHITE, B), layer(push, WHITE, B), *axe, layer(frost, WHITE, B))
    return finish(subject, [glow(lighter(arc, ring_l), A, 1.8, 1.0), glow(edge, B, 1.2, 0.8), glow(frost, B, 1.2, 0.8)], gs_back(A, B))


def giantslayer_heart(A, B):
    # 자이언트 하트: 뒤에 크게 솟은 거인의 도끼 환영 (붉은 룬 빛으로 옅게 · 크게 — 단숨에 최대 크기) · 가운데 고동치는 붉은 룬 심장 (흰 속 · 테) · 둘레로 퍼지는 고동 고리
    # 셋 · 위로 솟는 붉은 불씨
    ghost = giant_axe((21.0, 8.6), (5.0, 31.0), A, B, blade=12.4, side=1, ghost=0.4)
    gm = axe_glow_mask((21.0, 8.6), (5.0, 31.0), 12.4, 1)
    pulses = mask()
    for r, w in ((12.4, 0.8), (9.6, 0.7)):
        crescent(pulses, 16.0, 19.6, r, w, 120, 420, taper=False)
    heart = heart_mask(16.0, 20.0, 6.4)
    core = heart_mask(16.0, 19.4, 2.8)
    sparks = mask()
    for x, y, r in ((8.0, 6.0, 1.2), (24.0, 4.0, 1.4), (27.0, 12.0, 0.9), (5.0, 13.0, 0.9)):
        poly(sparks, [(x, y - r * 1.6), (x + r * 0.6, y), (x, y + r * 1.6), (x - r * 0.6, y)])
    subject = stack(*ghost, layer(pulses, mix(A, WHITE, 0.35), A), layer(heart, mix(A, WHITE, 0.35), mix(A, BLACK, 0.3), WHITE, mix(A, BLACK, 0.55)),
                    layer(core, WHITE, mix(A, WHITE, 0.55)), layer(sparks, WHITE, A))
    return finish(subject, [glow(gm, A, 2.6, 0.7), glow(lighter(heart, pulses), A, 2.0, 1.0), glow(sparks, A, 1.0, 0.8)], gs_back(A, B))


def giantslayer_ult(A, B):
    # 헤븐 클리버: 붉게 물든 잿빛 구름을 뚫고 내려오는 하늘만 한 도끼 (자루가 그림 위 바깥까지) · 내려찍힌 자리부터 앞으로 쪼개지는 땅 (가까울수록 넓음 · 붉은 룬 빛) ·
    # 갈라짐 양옆에서 기울어 솟는 바위 · 섬광 · 튀는 돌
    clouds = mask()
    for x, y, r in ((2.0, 5.0, 3.2), (6.6, 3.4, 3.6), (11.0, 5.0, 2.6), (21.0, 5.0, 2.6), (25.4, 3.4, 3.6), (30.0, 5.0, 3.2)):
        disc(clouds, x, y, r)
    poly(clouds, [(0.0, 5.0), (32.0, 5.0), (32.0, 7.4), (0.0, 7.4)])
    cloud_lit = mask()
    line(cloud_lit, [(1.0, 7.6), (12.0, 7.6)], 0.9)
    line(cloud_lit, [(20.0, 7.6), (31.0, 7.6)], 0.9)
    gnd = ground(18.4)
    rift = mask()
    poly(rift, [(14.4, 18.4), (17.6, 18.4), (19.2, 22.0), (18.6, 25.6), (21.6, 31.0), (10.4, 31.0), (13.4, 25.6), (12.8, 22.0)])
    lava = mask()
    poly(lava, [(15.6, 19.0), (16.4, 19.0), (17.4, 22.0), (16.8, 25.6), (18.6, 31.0), (13.4, 31.0), (15.2, 25.6), (14.6, 22.0)])
    spikes = mask()
    rock_spike(spikes, 6.0, 31.0, 13.0, -2.4, 7.0)
    rock_spike(spikes, 26.0, 31.0, 13.0, 2.4, 7.0)
    rock_spike(spikes, 10.4, 23.0, 6.0, -1.2, 3.6)
    rock_spike(spikes, 21.6, 23.0, 6.0, 1.2, 3.6)
    hit = mask()
    star(hit, 16.0, 18.6, 7.2, 0.14)
    rocks = mask()
    chunks(rocks, ((4.6, 12.0, 1.2, 30), (27.4, 11.0, 1.4, 70), (9.6, 9.0, 0.8, 10), (22.4, 9.4, 0.8, 50)))
    axe = giant_axe((16.0, 14.4), (22.0, -6.0), A, B, blade=11.0, side=1)
    am = axe_glow_mask((16.0, 14.4), (22.0, -6.0), 11.0, 1)
    subject = stack(layer(clouds, (72, 56, 60), (40, 26, 28), (104, 84, 88), None), layer(cloud_lit, mix(A, WHITE, 0.3), A),
                    earth_layer(gnd), layer(rift, (24, 12, 10), mix(A, BLACK, 0.75)),
                    layer(lava, mix(A, WHITE, 0.35), A, None, None, axis=(0.0, -1.0)), rock_layer(spikes, A),
                    layer(rocks, (150, 122, 96), (92, 70, 52), None, (40, 28, 20)), *axe, layer(hit, WHITE, A))
    return finish(subject, [glow(lighter(lava, hit), A, 2.0, 1.0), glow(am, A, 1.8, 0.55), glow(cloud_lit, A, 1.2, 0.6)], gs_back(A, B))


# ------------------------------------------------------------ 이그드라실 워든 (빛: 이끼 초록 → 꽃빛 — 짙은 숲 밤 바탕 · 나무껍질 갈색 뿌리)

YW_NIGHT = (5, 16, 9)
BARK_HI = (160, 116, 78)
BARK_C = (100, 68, 44)
BARK_LO = (42, 27, 17)


def yw_back(A, B):
    return backdrop(mix(A, YW_NIGHT, 0.86), mix(A, (24, 70, 28), 0.45))


def bark_layer(m, A, axis=(0.7, 0.7)):
    return layer(m, BARK_HI, BARK_C, mix(BARK_HI, A, 0.3), BARK_LO, axis=axis)


def moss_layer(m, A):
    return layer(m, mix(A, WHITE, 0.3), mix(A, BLACK, 0.25))


def petals(m, pts):
    for x, y, s, a in pts:
        petal(m, x, y, 2.6 * s, 1.8 * s, a)
    return m


def blossom(m, cx, cy, r):
    """다섯 잎 꽃 (가운데 cx, cy · 꽃잎 길이 r)"""
    for i in range(5):
        petal(m, cx, cy, r, r * 0.8, -90 + i * 72)
    return m


def wood_shield(A, B, cx, cy, w, h, ang=0.0):
    """나무 방패 (연 꼴 — 세로 널빤지 · 나무껍질 테 · 이끼 · 가운데 꽃 보석)"""
    outer, inner = kite(cx, cy, w, h, ang), kite(cx, cy, w, h, ang, 0.74)
    rim = ImageChops.subtract(outer, inner)
    planks = mask()
    a = math.radians(ang)
    ux, uy = math.sin(-a), math.cos(a)
    px, py = math.cos(a), math.sin(a)
    for off in (-0.22, 0.0, 0.22):
        x0, y0 = cx + px * w * off - ux * h * 0.36, cy + py * w * off - uy * h * 0.36
        x1, y1 = cx + px * w * off + ux * h * 0.34, cy + py * w * off + uy * h * 0.34
        line(planks, [(x0, y0), (x1, y1)], 0.5)
    planks = ImageChops.multiply(planks, inner)
    moss = mask()
    disc(moss, cx - px * w * 0.32 - ux * h * 0.3, cy - py * w * 0.32 - uy * h * 0.3, w * 0.16)
    disc(moss, cx + px * w * 0.28 + ux * h * 0.16, cy + py * w * 0.28 + uy * h * 0.16, w * 0.12)
    moss = ImageChops.multiply(moss, outer)
    gem = mask()
    blossom(gem, cx - ux * h * 0.06, cy - uy * h * 0.06, w * 0.17)
    return outer, [layer(inner, BARK_HI, BARK_C, mix(BARK_HI, WHITE, 0.25), None, axis=(0.5, 1)), layer(planks, BARK_LO, BARK_LO),
                   layer(rim, mix(BARK_C, BLACK, 0.2), BARK_LO, BARK_HI, None), moss_layer(moss, A), layer(gem, WHITE, B)]


def root_band(m, p0, c, p2, w0, w1=0.4):
    """휘어 솟는 뿌리 (밑동 p0 → 끝 p2 · 조절점 c · 밑이 굵고 끝이 가늚)"""
    return tongue(m, p0, c, p2, w0 * 1.45, max(w1, 0.9))


def thorns_on(m, pts, every=3, size=1.3, side=1):
    """뿌리 · 덩굴 줄 pts 를 따라 가시 (every 칸마다 — side 쪽 바깥)"""
    for i in range(1, len(pts) - 1, every):
        (x0, y0), (x1, y1) = pts[i - 1], pts[i + 1]
        dx, dy = x1 - x0, y1 - y0
        L = math.hypot(dx, dy) or 1.0
        nx, ny = -dy / L * side, dx / L * side
        x, y = pts[i]
        poly(m, [(x - dx / L * 0.5, y - dy / L * 0.5), (x + nx * size, y + ny * size), (x + dx / L * 0.5, y + dy / L * 0.5)])
    return m


def yggwarden_grasp(A, B):
    # 루트 그래스프: 오른쪽 앞의 적 (검은 그림자) 을 발밑에서 솟은 뿌리 셋이 휘감음 · 왼쪽 아래 나무 방패에서 적에게 뻗는 덩굴 (끌어옴 — 방패 쪽 화살촉) · 땅에 박힌 자리의 금 ·
    # 도발 표 (적 머리 위 빛) · 꽃잎
    gnd = ground(26.0)
    foe = mask()
    disc(foe, 21.6, 9.6, 2.6)
    poly(foe, [(18.4, 12.6), (24.8, 12.6), (24.0, 21.0), (19.2, 21.0)])
    line(foe, [(20.2, 20.4), (19.6, 26.2)], 1.8)
    line(foe, [(23.0, 20.4), (23.6, 26.2)], 1.8)
    roots = mask()
    root_band(roots, (17.4, 27.0), (14.6, 18.0), (22.4, 15.6), 2.6, 0.5)
    root_band(roots, (26.4, 27.0), (29.6, 18.0), (20.6, 18.6), 2.6, 0.5)
    root_band(roots, (21.4, 27.6), (24.6, 22.0), (18.8, 12.0), 2.2, 0.4)
    vine = mask()
    tapered(vine, [(9.2, 22.0), (12.0, 19.4), (15.4, 19.6), (18.4, 17.6)], 1.4, 0.6)
    poly(vine, [(7.2, 23.8), (10.6, 20.0), (11.4, 23.2)])
    outer, shield = wood_shield(A, B, 7.0, 21.0, 9.0, 12.0, -14)
    taunt = mask()
    star(taunt, 21.6, 3.4, 2.6, 0.24)
    pp = mask()
    petals(pp, ((28.0, 5.0, 1.0, -30), (4.0, 6.0, 0.9, -150), (27.0, 30.0, 0.8, 20)))
    subject = stack(layer(gnd, mix(A, BLACK, 0.84), mix(A, BLACK, 0.62)), layer(foe, (40, 34, 44), (18, 14, 20), (80, 70, 86), None),
                    bark_layer(roots, A), layer(vine, mix(A, WHITE, 0.25), mix(A, BLACK, 0.25)), *shield, layer(taunt, WHITE, A), layer(pp, WHITE, B))
    return finish(subject, [glow(lighter(roots, vine), A, 1.6, 0.8), glow(taunt, A, 1.2, 0.9), glow(pp, B, 1.0, 0.7)], yw_back(A, B))


def yggwarden_ram(A, B):
    # 오크 램: 오른쪽으로 내달리며 앞세운 나무 방패 (조금 기욺) · 뒤로 흐르는 속도 줄 · 방패 앞에서 터지는 섬광 · 튀는 나무 조각 · 꽃잎 · 지나간 땅에 솟았다 가라앉는 작은 뿌리
    speed = mask()
    for y, x0, x1, w in ((9.0, 1.0, 9.0, 0.9), (14.0, 0.0, 8.0, 1.1), (19.0, 1.0, 9.0, 0.9), (24.0, 3.0, 9.6, 0.7)):
        tapered(speed, [(x0, y), (x1, y)], 0.2, w * 1.6)
    gnd = ground(27.4)
    sprouts = mask()
    for bx, h, d in ((4.0, 3.6, 1), (8.6, 4.6, -1), (13.0, 3.4, 1)):
        root_band(sprouts, (bx, 28.4), (bx + d * 2.2, 27.4 - h * 0.6), (bx + d * 0.6, 27.4 - h), 1.6, 0.3)
    outer, shield = wood_shield(A, B, 17.4, 15.0, 13.0, 17.0, 10)
    hit = mask()
    star(hit, 26.6, 14.0, 5.0, 0.16)
    chips = mask()
    for x, y, r, a in ((29.0, 6.4, 1.1, 30), (30.0, 22.0, 1.2, 70), (25.6, 25.0, 0.8, 10)):
        aa = math.radians(a)
        poly(chips, [(x + math.cos(aa) * r * 1.6, y + math.sin(aa) * r * 1.6), (x + math.cos(aa + 2.2) * r, y + math.sin(aa + 2.2) * r),
                     (x + math.cos(aa + 3.6) * r * 1.4, y + math.sin(aa + 3.6) * r * 1.4)])
    pp = mask()
    petals(pp, ((27.0, 4.0, 1.0, -40), (29.6, 26.6, 0.9, 40), (22.0, 3.0, 0.7, -80)))
    subject = stack(layer(speed, mix(A, WHITE, 0.45), A), layer(gnd, mix(A, BLACK, 0.84), mix(A, BLACK, 0.62)), bark_layer(sprouts, A), *shield,
                    layer(hit, WHITE, A), layer(chips, BARK_HI, BARK_C, None, BARK_LO), layer(pp, WHITE, B))
    return finish(subject, [glow(speed, A, 1.2, 0.6), glow(hit, A, 1.8, 1.0), glow(pp, B, 1.0, 0.7)], yw_back(A, B))


def yggwarden_thorns(A, B):
    # 쏜 바인드: 땅에 박은 방패 둘레로 솟은 가시덩굴 고리 (누운 타원 띠 · 바깥 가시) · 고리에서 솟아 안쪽으로 굽어 조이는 가시 뿌리 넷 · 가운데 찢는 섬광 · 꽃잎
    gnd = mask()
    ellipse(gnd, 16.0, 24.6, 15.0, 5.0)
    ring_pts = [(16.0 + math.cos(math.radians(a)) * 12.6, 24.6 + math.sin(math.radians(a)) * 3.8) for a in range(0, 361, 8)]
    vine = mask()
    line(vine, ring_pts, 1.2)
    thorns_on(vine, ring_pts, every=2, size=1.2, side=-1)
    back = mask()
    for bx, tip in ((8.0, (13.6, 10.0)), (24.0, (18.4, 10.0))):
        root_band(back, (bx, 22.0), (bx + (16 - bx) * -0.1, 12.0), tip, 2.2, 0.4)
    front = mask()
    for bx, c, tip in ((4.6, (3.0, 14.0), (11.6, 8.4)), (27.4, (29.0, 14.0), (20.4, 8.4))):
        root_band(front, (bx, 27.0), c, tip, 2.8, 0.4)
    spikes = mask()
    for bx, c, tip in ((4.6, (3.0, 14.0), (11.6, 8.4)), (27.4, (29.0, 14.0), (20.4, 8.4))):
        pts = []
        for i in range(9):
            t = i / 8
            pts.append(((1 - t) ** 2 * bx + 2 * (1 - t) * t * c[0] + t * t * tip[0], (1 - t) ** 2 * 27.0 + 2 * (1 - t) * t * c[1] + t * t * tip[1]))
        thorns_on(spikes, pts, every=2, size=1.4, side=1 if bx < 16 else -1)
    hit = mask()
    star(hit, 16.0, 16.0, 5.0, 0.16)
    outer, shield = wood_shield(A, B, 16.0, 21.4, 6.4, 8.6)
    pp = mask()
    petals(pp, ((5.0, 4.0, 0.9, -130), (27.0, 4.0, 1.0, -50), (16.0, 3.0, 0.8, -90)))
    subject = stack(layer(gnd, mix(A, BLACK, 0.84), mix(A, BLACK, 0.62)), bark_layer(back, A), *shield, layer(vine, mix(A, WHITE, 0.25), mix(A, BLACK, 0.3)),
                    bark_layer(front, A), layer(spikes, mix(A, WHITE, 0.35), A), layer(hit, WHITE, A), layer(pp, WHITE, B))
    return finish(subject, [glow(lighter(vine, spikes), A, 1.6, 0.9), glow(hit, A, 1.6, 1.0), glow(pp, B, 1.0, 0.7)], yw_back(A, B))


def yggwarden_bark(A, B):
    # 바크 아머: 나무껍질 판으로 덮인 갑옷 앞모습 (어깨 · 가슴 판 · 결 · 이끼) · 가슴의 꽃 보석 · 아래에서 몸을 감아 오르는 뿌리 둘 · 둘레의 이끼 빛 · 꽃잎
    body = mask()
    poly(body, [(8.6, 8.6), (23.4, 8.6), (25.6, 13.4), (22.4, 15.0), (21.6, 26.0), (10.4, 26.0), (9.6, 15.0), (6.4, 13.4)])
    neck = mask()
    poly(neck, [(13.0, 8.6), (19.0, 8.6), (17.6, 11.0), (14.4, 11.0)])
    grain = mask()
    for x0, x1 in ((12.0, 11.6), (16.0, 16.0), (20.0, 20.4)):
        line(grain, [(x0, 12.4), (x0 + 0.4, 18.0), (x1, 24.6)], 0.5)
    line(grain, [(10.0, 19.6), (22.0, 19.6)], 0.5)
    grain = ImageChops.multiply(grain, body)
    moss = mask()
    for x, y, r in ((8.6, 11.6, 1.8), (23.4, 11.2, 1.6), (12.4, 24.4, 1.4), (20.6, 23.2, 1.2)):
        disc(moss, x, y, r)
    moss = ImageChops.multiply(moss, body)
    gem = mask()
    blossom(gem, 16.0, 15.6, 2.4)
    roots = mask()
    root_band(roots, (4.0, 31.0), (2.0, 20.0), (9.4, 14.6), 2.4, 0.5)
    root_band(roots, (28.0, 31.0), (30.4, 20.0), (22.6, 14.6), 2.4, 0.5)
    root_band(roots, (11.0, 31.0), (17.0, 27.6), (22.0, 22.0), 1.8, 0.4)
    aura = mask()
    ring(aura, 16.0, 17.0, 14.0, 0.8)
    pp = mask()
    petals(pp, ((4.0, 5.0, 0.9, -140), (28.0, 4.0, 1.0, -40), (26.0, 28.0, 0.7, 30)))
    subject = stack(layer(aura, mix(A, WHITE, 0.35), A), bark_layer(body, A, axis=(0.4, 0.9)), layer(neck, BARK_C, BARK_LO), layer(grain, BARK_LO, BARK_LO),
                    moss_layer(moss, A), bark_layer(roots, A), layer(gem, WHITE, B), layer(pp, WHITE, B))
    return finish(subject, [glow(lighter(aura, moss), A, 1.6, 0.8), glow(gem, B, 1.4, 1.0), glow(pp, B, 1.0, 0.7)], yw_back(A, B))


def yggwarden_ult(A, B):
    # 월드 트리 포트리스: 가운데 솟은 세계수 (굵은 줄기 · 꽃 핀 넓은 잎 지붕) · 둘레 땅에서 솟아 안쪽으로 굽은 거대한 뿌리 기둥 (요새 — 앞은 굵고 뒤는 가늚) · 땅의 고리 ·
    # 지붕의 꽃 · 떨어지는 꽃잎
    gnd = mask()
    ellipse(gnd, 16.0, 26.4, 15.2, 4.8)
    canopy = mask()
    for x, y, r in ((16.0, 7.0, 6.4), (9.6, 9.4, 4.6), (22.4, 9.4, 4.6), (12.4, 4.4, 4.0), (19.6, 4.4, 4.0)):
        disc(canopy, x, y, r)
    canopy_hi = mask()
    for x, y, r in ((13.6, 4.6, 2.2), (20.0, 5.2, 1.8), (9.0, 8.6, 1.6)):
        disc(canopy_hi, x, y, r)
    trunk = mask()
    poly(trunk, [(14.0, 11.0), (18.0, 11.0), (19.0, 20.0), (21.6, 25.6), (10.4, 25.6), (13.0, 20.0)])
    flowers = mask()
    for x, y in ((11.0, 7.4), (17.6, 3.6), (22.4, 9.6), (15.0, 10.0), (7.4, 11.0)):
        blossom(flowers, x, y, 1.3)
    back = mask()
    for bx, tip in ((7.4, (11.6, 14.0)), (24.6, (20.4, 14.0))):
        root_band(back, (bx, 24.4), (bx + (1 if bx < 16 else -1) * -1.4, 16.0), tip, 2.2, 0.5)
    front = mask()
    for bx, c, tip in ((3.4, (1.4, 16.0), (9.6, 12.6)), (28.6, (30.6, 16.0), (22.4, 12.6)), (10.0, (8.4, 20.0), (12.6, 17.4)),
                       (22.0, (23.6, 20.0), (19.4, 17.4))):
        root_band(front, (bx, 29.6), c, tip, 3.0 if bx in (3.4, 28.6) else 2.2, 0.5)
    ring_l = mask()
    line(ring_l, [(16.0 + math.cos(math.radians(a)) * 12.6, 26.4 + math.sin(math.radians(a)) * 3.8) for a in range(0, 361, 8)], 0.8)
    pp = mask()
    petals(pp, ((4.0, 3.0, 0.8, -140), (28.4, 3.4, 0.9, -40), (26.4, 20.0, 0.7, 60)))
    subject = stack(layer(gnd, mix(A, BLACK, 0.84), mix(A, BLACK, 0.62)), layer(ring_l, mix(A, WHITE, 0.4), A), bark_layer(back, A),
                    bark_layer(trunk, A, axis=(1, 0)), layer(canopy, mix(A, WHITE, 0.15), mix(A, BLACK, 0.35), mix(A, WHITE, 0.45), mix(A, BLACK, 0.55)),
                    layer(canopy_hi, mix(A, WHITE, 0.45), A), layer(flowers, WHITE, B), bark_layer(front, A), layer(pp, WHITE, B))
    return finish(subject, [glow(canopy, A, 2.2, 0.7), glow(lighter(ring_l, flowers), B, 1.4, 0.8), glow(pp, B, 1.0, 0.7)], yw_back(A, B))


ICONS = {
    "giantslayer_cleave": giantslayer_cleave,
    "giantslayer_leap": giantslayer_leap,
    "giantslayer_sweep": giantslayer_sweep,
    "giantslayer_heart": giantslayer_heart,
    "giantslayer_ult": giantslayer_ult,
    "yggwarden_grasp": yggwarden_grasp,
    "yggwarden_ram": yggwarden_ram,
    "yggwarden_thorns": yggwarden_thorns,
    "yggwarden_bark": yggwarden_bark,
    "yggwarden_ult": yggwarden_ult,
}
