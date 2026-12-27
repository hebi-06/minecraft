#!/usr/bin/env python3
"""0.30.0 직업 스킬 아이콘 — 성기사 · 사제 · 수호기사 (메이플식 네모 스킬 그림 32×32, tools/job_skill_icons.py 와 같은 방식 — 그 스크립트가 함께 부름).
모두 이 스크립트가 처음부터 그림 (다른 게임 그림을 쓰지 않음)."""
import math
import os
import sys

from PIL import ImageChops, ImageDraw

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from job_skill_icons import (SS, STEEL, STEEL_HI, STEEL_LO, WHITE, backdrop, crescent, disc, finish, glow, layer, line, mask, mix, poly, ring,  # noqa: E402
                             stack, star)

N = 32
DARK = (0, 0, 0)
WOOD = (150, 96, 54)
WOOD_LO = (88, 54, 30)
STONE = (168, 166, 160)
STONE_LO = (96, 94, 92)
STONE_HI = (214, 212, 204)
FLAG = (60, 110, 220)
FLAG_LO = (30, 56, 140)
CLOUD = (70, 64, 104)
CLOUD_LO = (36, 32, 60)


def P(x, y):
    return (x * SS, y * SS)


def lighter(*ms):
    out = ms[0]
    for m in ms[1:]:
        out = ImageChops.lighter(out, m)
    return out


def local(cx, cy, ang, pts):
    """(x, y) 를 (cx, cy) 를 가운데로 ang 도 돌려 놓음"""
    a = math.radians(ang)
    c, s = math.cos(a), math.sin(a)
    return [(cx + x * c - y * s, cy + x * s + y * c) for x, y in pts]


def zigzag(m, pts, w):
    line(m, pts, w)
    return m


def hammer(cx, cy, ang, head_w=11.0, head_h=6.0, handle=12.0, shaft=1.6):
    """망치: 머리 가운데 (cx, cy) · ang = 자루가 뻗는 쪽 (도 — 0 = 오른쪽, 90 = 아래) — (자루, 머리, 머리 띠) 마스크"""
    a = math.radians(ang)
    ux, uy = math.cos(a), math.sin(a)
    sh = mask()
    s0 = head_h * 0.45
    s1 = head_h * 0.5 + handle
    line(sh, [(cx + ux * s0, cy + uy * s0), (cx + ux * s1, cy + uy * s1)], shaft)
    disc(sh, cx + ux * (s1 + 0.4), cy + uy * (s1 + 0.4), shaft * 0.85)
    hw, hh, c = head_w / 2, head_h / 2, min(head_w, head_h) * 0.18
    # 머리: 자루와 수직인 긴 쪽 (로컬 x = 자루에 수직 · y = 자루 쪽)
    pts = [(-hw + c, -hh), (hw - c, -hh), (hw, -hh + c), (hw, hh - c), (hw - c, hh), (-hw + c, hh), (-hw, hh - c), (-hw, -hh + c)]
    hd = mask()
    poly(hd, local(cx, cy, ang - 90, pts))
    band = mask()
    for bx in (-hw * 0.42, hw * 0.42):
        line(band, local(cx, cy, ang - 90, [(bx, -hh + 0.3), (bx, hh - 0.3)]), 0.8)
    return sh, hd, band


def hammer_layers(A, B, cx, cy, ang, head_w=11.0, head_h=6.0, handle=12.0, shaft=1.6):
    sh, hd, band = hammer(cx, cy, ang, head_w, head_h, handle, shaft)
    return [layer(sh, WOOD, WOOD_LO, mix(WOOD, WHITE, 0.3), None), layer(hd, mix(STEEL_HI, A, 0.2), mix(STEEL, A, 0.35), WHITE, STEEL_LO, axis=(0.6, 0.8)),
            layer(band, mix(A, WHITE, 0.2), A)], hd


KITE = [(-0.5, -0.36), (-0.3, -0.45), (0.0, -0.5), (0.3, -0.45), (0.5, -0.36), (0.52, -0.08), (0.42, 0.16), (0.24, 0.36), (0.0, 0.5), (-0.24, 0.36),
        (-0.42, 0.16), (-0.52, -0.08)]


def kite(cx, cy, w, h, ang=0.0, k=1.0):
    """연 모양 방패 (위 볼록 · 아래 뾰족): 가운데 (cx, cy) · 너비 w · 높이 h · ang 도 기욺"""
    m = mask()
    poly(m, local(cx, cy, ang, [(x * w * k, y * h * k) for x, y in KITE]))
    return m


def kite_layers(A, B, cx, cy, w, h, ang=0.0):
    outer = kite(cx, cy, w, h, ang)
    inner = kite(cx, cy, w, h, ang, 0.72)
    rim = ImageChops.subtract(outer, inner)
    ridge = mask()
    line(ridge, local(cx, cy, ang, [(0.0, -h * 0.32), (0.0, h * 0.3)]), 1.0)
    gem = mask()
    poly(gem, local(cx, cy, ang, [(0, -h * 0.2), (w * 0.12, -h * 0.07), (0, h * 0.06), (-w * 0.12, -h * 0.07)]))
    return [layer(inner, mix(A, (30, 40, 70), 0.35), mix(A, DARK, 0.45), mix(A, WHITE, 0.35), None, axis=(0.5, 1)),
            layer(rim, mix(B, WHITE, 0.4), mix(A, B, 0.4), WHITE, mix(A, DARK, 0.4)), layer(ridge, mix(A, WHITE, 0.3), A),
            layer(gem, WHITE, mix(B, WHITE, 0.5))], outer


def bolt_pts(x0, y0, x1, y1, n=5, amp=2.2, seed=1):
    """x0, y0 → x1, y1 지그재그 번개"""
    pts = [(x0, y0)]
    for i in range(1, n):
        t = i / n
        side = 1 if (i + seed) % 2 == 0 else -1
        dx, dy = x1 - x0, y1 - y0
        L = math.hypot(dx, dy) or 1
        px, py = -dy / L, dx / L
        pts.append((x0 + dx * t + px * amp * side, y0 + dy * t + py * amp * side))
    pts.append((x1, y1))
    return pts


def bolt_mask(x0, y0, x1, y1, w=1.4, n=5, amp=2.2, seed=1):
    m = mask()
    line(m, bolt_pts(x0, y0, x1, y1, n, amp, seed), w)
    return m


def cross(cx, cy, arm, w, up=0.0):
    """십자 (up = 가로대를 위로 — 0 이면 + · 0.3 이면 라틴 십자)"""
    m = mask()
    line(m, [(cx, cy - arm), (cx, cy + arm)], w)
    hy = cy - arm * up
    line(m, [(cx - arm * (1 - up * 0.6), hy), (cx + arm * (1 - up * 0.6), hy)], w)
    return m


def wing(cx, cy, side, span, lift=0.0):
    """날개 하나 (side −1 = 왼쪽): 뿌리 (cx, cy) 에서 바깥 위로 — 위 가장자리는 둥글고 아래는 깃털 끝 넷이 물결"""
    k = span / 14.0
    top = [(0, 0), (3, -4), (7, -8), (11.5, -10.2), (14, -9.4)]
    bottom = [(12.6, -4.2), (11.2, -6.4), (9.6, -1.6), (8.0, -4.4), (6.2, 0.6), (4.8, -2.4), (2.6, 1.8)]
    pts = [(cx + side * x * k, cy + y * k - lift) for x, y in top + bottom]
    m = mask()
    poly(m, pts)
    return m


def wing_lines(cx, cy, side, span):
    """날개 안의 깃털 줄 (어두운 선)"""
    k = span / 14.0
    m = mask()
    for (x0, y0, x1, y1) in ((11.2, -6.4, 10.0, -9.2), (8.0, -4.4, 7.4, -7.4), (4.8, -2.4, 4.4, -5.0)):
        line(m, [(cx + side * x0 * k, cy + y0 * k), (cx + side * x1 * k, cy + y1 * k)], 0.7)
    return m


def bell_mask(cx, top, w, h, ang=0.0):
    """종: 꼭대기 (cx, top) 에 매달림 · 아래 너비 w · 높이 h (ang 도 흔들림) — (몸, 입술 띠, 추)"""
    left = [(-0.2, 0.12), (-0.24, 0.3), (-0.27, 0.52), (-0.36, 0.78), (-0.5, 0.9), (-0.5, 1.0)]
    pts = [(x * w, y * h) for x, y in left] + [(-x * w, y * h) for x, y in left[::-1]]
    body = mask()
    poly(body, local(cx, top, ang, pts))
    loop_ = mask()
    ring(loop_, *local(cx, top, ang, [(0, h * 0.04)])[0], max(1.0, w * 0.1), 0.8)
    lip = mask()
    line(lip, local(cx, top, ang, [(-w * 0.46, h * 0.86), (w * 0.46, h * 0.86)]), 0.9)
    clap = mask()
    cxx, cyy = local(cx, top, ang * 0.6, [(0, h * 1.06)])[0]
    disc(clap, cxx, cyy, max(1.0, w * 0.1))
    return lighter(body, loop_), lip, clap


def note_mask(x, y, kind=0, k=1.0):
    """음표 (머리 가운데 x, y): kind 0 = 8분 · 1 = 이어진 8분 둘"""
    m = mask()
    d = ImageDraw.Draw(m)
    hw, hh = 2.0 * k, 1.5 * k
    if kind == 0:
        d.ellipse([P(x - hw, y - hh), P(x + hw, y + hh)], fill=255)
        line(m, [(x + hw * 0.8, y - 0.2), (x + hw * 0.8, y - 8 * k)], 0.9 * k)
        line(m, [(x + hw * 0.8, y - 8 * k), (x + hw * 0.8 + 2.4 * k, y - 5.6 * k), (x + hw * 0.8 + 2.0 * k, y - 3.6 * k)], 0.9 * k)
    else:
        x2, y2 = x + 6 * k, y - 1.2 * k
        for xx, yy in ((x, y), (x2, y2)):
            d.ellipse([P(xx - hw, yy - hh), P(xx + hw, yy + hh)], fill=255)
            line(m, [(xx + hw * 0.8, yy - 0.2), (xx + hw * 0.8, yy - 7.5 * k)], 0.9 * k)
        poly(m, [(x + hw * 0.8 - 0.4, y - 7.5 * k - 0.9), (x2 + hw * 0.8 + 0.4, y2 - 7.5 * k - 0.9), (x2 + hw * 0.8 + 0.4, y2 - 7.5 * k + 0.9),
                 (x + hw * 0.8 - 0.4, y - 7.5 * k + 0.9)])
    return m


def foot(cx, cy, ang, k=1.0):
    """발자국 하나 (발뒤꿈치 · 앞꿈치 · 사이 · 발가락 다섯 — 발가락이 위)"""
    m = mask()
    for (x, y, r) in ((0.0, 2.6, 1.7), (0.3, -1.2, 2.2)):
        px, py = local(cx, cy, ang, [(x * k, y * k)])[0]
        disc(m, px, py, r * k)
    poly(m, local(cx, cy, ang, [(-1.6 * k, 2.4 * k), (-1.7 * k, -1.0 * k), (2.3 * k, -1.2 * k), (1.6 * k, 2.4 * k)]))
    for (tx, ty, r) in ((-1.9, -4.2, 0.75), (-0.7, -4.9, 0.7), (0.5, -5.1, 0.65), (1.6, -4.8, 0.6), (2.5, -4.0, 0.55)):
        x, y = local(cx, cy, ang, [(tx * k, ty * k)])[0]
        disc(m, x, y, r * k)
    return m


def person(cx, feet_y, h=12.0):
    """작은 사람 (머리 · 몸) — 아군"""
    m = mask()
    r = h * 0.17
    disc(m, cx, feet_y - h + r, r)
    poly(m, [(cx - h * 0.22, feet_y - h + r * 2.3), (cx + h * 0.22, feet_y - h + r * 2.3), (cx + h * 0.28, feet_y), (cx - h * 0.28, feet_y)])
    return m


# ------------------------------------------------------------ 성기사 (빛: 금빛 → 하늘빛)

def paladin_back(A, B):
    return backdrop(mix(B, (4, 8, 26), 0.86), mix(B, (40, 56, 120), 0.5))


def swing_arc(cx, cy, r, w, a0, a1):
    """휘두른 자국 (초승달 — 끝이 가늘어짐)"""
    m = mask()
    crescent(m, cx, cy, r, w, a0, a1)
    return m


def ground_ellipse(cx, cy, rx, ry):
    m = mask()
    d = ImageDraw.Draw(m)
    d.ellipse([P(cx - rx, cy - ry), P(cx + rx, cy + ry)], fill=255)
    return m


def paladin_smite(A, B):
    # 2026-12-25 썬더 콤보: 망치 3연타 — 내려찍은 자국 (왼쪽) · 옆으로 휘두른 자국 (가운데) · 올려친 망치 (머리가 오른쪽 위) 와 크게 솟는 자국, 맞힌 자리마다 작은 벼락 셋
    a1 = swing_arc(9.0, 12.0, 8.0, 2.0, 200, 290)
    a2 = swing_arc(16.0, 17.0, 11.0, 2.4, 120, 200)
    a3 = swing_arc(15.0, 21.0, 12.5, 3.2, 255, 345)
    ham, hd = hammer_layers(A, B, 23.5, 7.5, 125, head_w=11.0, head_h=6.5, handle=11.0, shaft=1.7)
    bolts = lighter(bolt_mask(4.0, 22.0, 6.0, 29.5, 1.1, 3, 1.0, 1), bolt_mask(13.5, 24.0, 12.0, 30.5, 1.1, 3, 1.0, 2),
                    bolt_mask(28.5, 13.0, 30.0, 20.5, 1.1, 3, 1.0, 1))
    hit = mask()
    star(hit, 27.5, 4.5, 4.2, 0.16, 0)
    nums = mask()
    for k, (x, y) in enumerate(((3.0, 4.0), (6.0, 4.0), (9.0, 4.0))):
        disc(nums, x, y, 0.9 + k * 0.25)
    subject = stack(layer(a1, mix(A, WHITE, 0.55), mix(A, B, 0.4)), layer(a2, mix(A, WHITE, 0.45), A), layer(a3, WHITE, mix(A, WHITE, 0.3), axis=(1, -1)),
                    layer(bolts, WHITE, mix(B, WHITE, 0.4)), *ham, layer(hit, WHITE, A), layer(nums, WHITE, A))
    return finish(subject, [glow(a3, A, 1.8, 0.9), glow(bolts, B, 1.4, 1.0), glow(hit, A, 1.8, 1.0)], paladin_back(A, B))


def paladin_charge(A, B):
    # 2026-12-25 라이트닝 러시: 왼쪽에서 내달린 굵은 번개 줄기 (몸이 번개) · 줄기 둘레 잔 번개 · 오른쪽에서 뛰어올라 내려찍는 망치 (머리가 아래) · 땅의 번쩍 · 땅을 긁은 천둥 자국
    streak = bolt_mask(1.0, 13.0, 19.0, 15.5, 2.2, 6, 1.8, 1)
    fine = lighter(bolt_mask(2.0, 9.0, 15.0, 11.5, 0.8, 5, 1.2, 2), bolt_mask(3.0, 19.0, 16.0, 18.0, 0.8, 5, 1.2, 1))
    scorch = mask()
    line(scorch, [(1.5, 28.0), (18.0, 28.2)], 1.2)
    line(scorch, [(3.0, 30.0), (16.0, 30.2)], 0.8)
    ham, hd = hammer_layers(A, B, 24.0, 20.0, -80, head_w=10.5, head_h=6.0, handle=11.0, shaft=1.7)
    hit = mask()
    star(hit, 24.5, 27.0, 6.0, 0.14, 0)
    subject = stack(layer(scorch, mix(B, WHITE, 0.3), B), layer(fine, WHITE, B), layer(streak, WHITE, mix(B, WHITE, 0.35), axis=(1, 0)), layer(hit, WHITE, A), *ham)
    return finish(subject, [glow(streak, B, 2.0, 1.0), glow(fine, B, 1.2, 0.8), glow(hit, A, 2.0, 1.0)], paladin_back(A, B))


def paladin_quake(A, B):
    # 2026-12-25 썬더 크로스: 땅 (비스듬히 본 타원) 을 찍은 망치 (머리가 아래 가운데) · 땅을 십자로 가르는 번개 균열 넷 (앞뒤는 짧게 — 원근) · 갈래 끝에서 솟는 성뢰
    ground = ground_ellipse(16.0, 24.0, 14.5, 5.5)
    cracks = lighter(bolt_mask(16.0, 24.0, 2.0, 24.0, 1.5, 5, 0.9, 1), bolt_mask(16.0, 24.0, 30.0, 24.0, 1.5, 5, 0.9, 2),
                     bolt_mask(16.0, 24.0, 16.0, 18.8, 1.3, 3, 0.7, 1), bolt_mask(16.0, 24.0, 16.0, 30.5, 1.5, 3, 0.8, 2))
    rise = lighter(bolt_mask(3.0, 23.5, 4.0, 8.0, 1.2, 4, 1.2, 1), bolt_mask(29.0, 23.5, 28.0, 8.0, 1.2, 4, 1.2, 2),
                   bolt_mask(16.0, 18.5, 15.0, 3.0, 1.0, 4, 1.0, 1))
    ham, hd = hammer_layers(A, B, 16.0, 19.5, -90, head_w=10.0, head_h=5.5, handle=9.5, shaft=1.6)
    hit = mask()
    star(hit, 16.0, 24.0, 4.5, 0.18, 45)
    subject = stack(layer(ground, mix(B, (20, 26, 60), 0.75), mix(B, DARK, 0.8)), layer(cracks, WHITE, mix(B, WHITE, 0.35)), layer(rise, WHITE, mix(A, WHITE, 0.3)),
                    *ham, layer(hit, WHITE, A))
    return finish(subject, [glow(cracks, B, 1.8, 1.0), glow(rise, A, 1.6, 0.9), glow(hit, A, 1.6, 1.0)], paladin_back(A, B))


def paladin_oath(A, B):
    # 2026-12-25 크루세이드: 등 뒤 빛의 날개 · 높이 치켜든 망치 (머리가 위) · 하늘에서 망치로 떨어지는 성뢰 · 머리의 번쩍 · 아래의 금빛 기운
    wings = lighter(wing(14.0, 21.0, -1, 13.0), wing(18.0, 21.0, 1, 13.0))
    feathers = lighter(wing_lines(14.0, 21.0, -1, 13.0), wing_lines(18.0, 21.0, 1, 13.0))
    ham, hd = hammer_layers(A, B, 16.0, 10.5, 90, head_w=11.0, head_h=6.0, handle=14.0, shaft=1.8)
    bl = bolt_mask(16.5, 0.0, 16.0, 7.0, 1.6, 3, 1.4, 1)
    side = lighter(bolt_mask(10.5, 10.0, 6.0, 4.0, 0.8, 3, 0.8, 1), bolt_mask(21.5, 10.0, 26.0, 4.0, 0.8, 3, 0.8, 2))
    hit = mask()
    star(hit, 16.0, 7.5, 4.5, 0.16, 0)
    subject = stack(layer(wings, WHITE, mix(A, WHITE, 0.45), WHITE, mix(A, DARK, 0.3), axis=(0, 1)), layer(feathers, mix(A, DARK, 0.15), mix(A, DARK, 0.3)),
                    *ham, layer(side, WHITE, B), layer(bl, WHITE, mix(B, WHITE, 0.4)), layer(hit, WHITE, A))
    return finish(subject, [glow(wings, A, 1.8, 0.85), glow(bl, B, 1.6, 1.0), glow(hit, A, 1.8, 1.0)], paladin_back(A, B))


def paladin_ult(A, B):
    # 2026-12-25 성뢰의 십자가: 땅에서 솟은 거대한 빛의 십자가 (금빛 결정 · 하늘빛 속 · 가운데 고리) · 먹구름에서 십자가로 쏟아지는 번개 셋 · 밑동의 번쩍 · 땅의 금
    cloud = mask()
    for x, y, r in ((3.0, 2.0, 4.0), (9.0, 1.0, 4.6), (16.0, 0.5, 4.8), (23.0, 1.0, 4.6), (29.0, 2.0, 4.0)):
        disc(cloud, x, y, r)
    body = mask()
    poly(body, [(14.0, 7.0), (18.0, 7.0), (18.0, 12.0), (24.0, 12.0), (24.0, 15.5), (18.0, 15.5), (18.0, 27.0), (14.0, 27.0), (14.0, 15.5), (8.0, 15.5),
                (8.0, 12.0), (14.0, 12.0)])
    core = mask()
    line(core, [(16.0, 8.5), (16.0, 25.5)], 1.0)
    line(core, [(9.5, 13.75), (22.5, 13.75)], 1.0)
    halo = mask()
    ring(halo, 16.0, 13.75, 5.2, 0.9)
    bolts = lighter(bolt_mask(6.0, 4.0, 14.0, 9.0, 1.0, 3, 1.0, 1), bolt_mask(26.0, 4.0, 18.0, 9.0, 1.0, 3, 1.0, 2), bolt_mask(16.0, 3.0, 16.0, 7.0, 1.2, 2, 0.6, 1))
    base = mask()
    star(base, 16.0, 27.5, 7.0, 0.13, 0)
    crack = mask()
    line(crack, [(2.0, 29.5), (8.0, 28.4), (12.0, 29.6), (16.0, 28.5), (20.0, 29.6), (24.0, 28.4), (30.0, 29.5)], 0.9)
    subject = stack(layer(cloud, CLOUD, CLOUD_LO, mix(CLOUD, WHITE, 0.3), None), layer(crack, mix(A, WHITE, 0.3), A), layer(halo, mix(B, WHITE, 0.4), B),
                    layer(body, mix(A, WHITE, 0.5), mix(A, (150, 100, 30), 0.3), WHITE, mix(A, DARK, 0.4), axis=(0.4, 1)), layer(core, WHITE, mix(B, WHITE, 0.5)),
                    layer(bolts, WHITE, mix(B, WHITE, 0.4)), layer(base, WHITE, A))
    return finish(subject, [glow(body, A, 2.2, 1.0), glow(halo, B, 1.4, 0.9), glow(bolts, B, 1.4, 1.0), glow(base, A, 1.8, 1.0)], paladin_back(A, B))


# ------------------------------------------------------------ 사제 (빛: 옅은 금빛 → 초록)

def priest_back(A, B):
    return backdrop(mix(B, (2, 16, 8), 0.88), mix(B, (24, 60, 34), 0.62))


def priest_heal(A, B):
    # 2026-12-27 홀리 스마이트: 하늘에서 내리꽂히는 굵은 빛기둥 (위가 넓은 빛) · 땅에 닿은 자리의 터짐 (빛 조각 · 땅의 고리) · 반짝임
    pillar = mask()
    poly(pillar, [(12.6, 0.0), (19.4, 0.0), (18.0, 24.0), (14.0, 24.0)])
    core = mask()
    poly(core, [(14.8, 0.0), (17.2, 0.0), (16.7, 24.0), (15.3, 24.0)])
    ground = mask()
    d = ImageDraw.Draw(ground)
    d.ellipse([P(4.0, 23.0), P(28.0, 30.0)], outline=255, width=int(1.3 * SS))
    burst = mask()
    star(burst, 16.0, 25.0, 7.0, 0.16, 0)
    shards = mask()
    for x0, y0, x1, y1 in ((10.0, 22.0, 5.5, 17.5), (22.0, 22.0, 26.5, 17.5), (8.5, 26.0, 3.0, 25.0), (23.5, 26.0, 29.0, 25.0)):
        line(shards, [(x0, y0), (x1, y1)], 1.2)
    sp = mask()
    for x, y, r in ((5.0, 6.0, 1.6), (27.0, 8.0, 1.4), (24.0, 3.0, 1.1)):
        star(sp, x, y, r)
    subject = stack(layer(ground, mix(B, WHITE, 0.3), B), layer(pillar, mix(A, WHITE, 0.45), A, WHITE, mix(A, DARK, 0.3), axis=(0.0, 1.0)),
                    layer(core, WHITE, mix(A, WHITE, 0.6)), layer(shards, WHITE, A), layer(burst, WHITE, mix(A, WHITE, 0.3)), layer(sp, WHITE, A))
    return finish(subject, [glow(pillar, A, 2.6, 1.0), glow(burst, A, 2.0, 1.0), glow(ground, B, 1.2, 0.7)], priest_back(A, B))


def priest_step(A, B):
    # 2026-12-27 세라핌 차지: 날개 여섯 (위 · 가운데 · 아래 — 양쪽) 을 편 빛 · 가운데 아래로 남은 빛 꼬리 (위로 날아감) · 반짝임
    wings_up = lighter(wing(15.0, 12.0, -1, 11.0, 2.0), wing(17.0, 12.0, 1, 11.0, 2.0))
    wings_mid = lighter(wing(14.5, 16.0, -1, 13.0, -3.0), wing(17.5, 16.0, 1, 13.0, -3.0))
    wings_low = lighter(wing(15.0, 19.0, -1, 9.0, -8.5), wing(17.0, 19.0, 1, 9.0, -8.5))
    lines = lighter(wing_lines(14.5, 16.0, -1, 13.0), wing_lines(17.5, 16.0, 1, 13.0))
    trail = mask()
    poly(trail, [(14.6, 17.0), (17.4, 17.0), (16.6, 31.0), (15.4, 31.0)])
    body = mask()
    disc(body, 16.0, 15.0, 2.6)
    sp = mask()
    for x, y, r in ((4.0, 28.0, 1.4), (28.0, 28.0, 1.4), (16.0, 3.0, 1.6)):
        star(sp, x, y, r)
    subject = stack(layer(trail, mix(A, WHITE, 0.3), mix(B, DARK, 0.2)), layer(wings_low, mix(B, WHITE, 0.35), B, WHITE, mix(B, DARK, 0.4)),
                    layer(wings_up, mix(A, WHITE, 0.4), A, WHITE, mix(A, DARK, 0.4)), layer(wings_mid, WHITE, mix(A, WHITE, 0.3), WHITE, mix(A, DARK, 0.35)),
                    layer(lines, mix(A, DARK, 0.45), mix(A, DARK, 0.6)), layer(body, WHITE, mix(A, WHITE, 0.4)), layer(sp, WHITE, A))
    return finish(subject, [glow(lighter(wings_up, wings_mid), A, 2.0, 1.0), glow(wings_low, B, 1.4, 0.8), glow(trail, A, 1.4, 0.8)], priest_back(A, B))


def priest_hymn(A, B):
    # 2026-12-27 디바인 서클: 땅의 금빛 법진 (두 겹 타원 · 룬 점) · 하늘에서 내리꽂히는 빛의 창 셋 · 반짝임
    rings = mask()
    d = ImageDraw.Draw(rings)
    d.ellipse([P(2.0, 20.0), P(30.0, 31.0)], outline=255, width=int(1.3 * SS))
    d.ellipse([P(7.0, 22.5), P(25.0, 28.5)], outline=255, width=int(0.9 * SS))
    dots = mask()
    for i in range(8):
        th = math.radians(i * 45)
        disc(dots, 16.0 + math.cos(th) * 11.5, 25.5 + math.sin(th) * 4.6, 0.8)
    spears = mask()
    for x, top, bot in ((9.0, 3.0, 23.0), (16.0, 0.5, 25.5), (23.0, 4.0, 23.5)):
        line(spears, [(x, top), (x, bot - 3.0)], 1.2)
        poly(spears, [(x - 1.6, bot - 4.0), (x + 1.6, bot - 4.0), (x, bot + 0.5)])
    sp = mask()
    for x, y, r in ((4.0, 6.0, 1.5), (28.0, 10.0, 1.3), (27.0, 2.5, 1.0)):
        star(sp, x, y, r)
    subject = stack(layer(rings, mix(A, WHITE, 0.25), A), layer(dots, WHITE, A), layer(spears, WHITE, mix(A, WHITE, 0.4), WHITE, mix(A, DARK, 0.3)), layer(sp, WHITE, A))
    return finish(subject, [glow(rings, A, 1.6, 0.9), glow(spears, A, 1.6, 1.0), glow(dots, B, 1.0, 0.8)], priest_back(A, B))


def priest_stigma(A, B):
    # 빛나는 라틴 십자 · 뒤의 빛살 · 아래의 과녁 (적) 표시 — 작은 꺾쇠 둘
    rays = mask()
    for i in range(8):
        a = math.radians(i * 45 + 22.5)
        L = 14.0 if i % 2 == 0 else 10.0
        poly(rays, [(16.0 + math.cos(a + 1.5) * 0.9, 12.0 + math.sin(a + 1.5) * 0.9), (16.0 + math.cos(a) * L, 12.0 + math.sin(a) * L),
                    (16.0 + math.cos(a - 1.5) * 0.9, 12.0 + math.sin(a - 1.5) * 0.9)])
    cr = mask()
    line(cr, [(16.0, 3.0), (16.0, 24.0)], 2.6)
    line(cr, [(10.0, 9.5), (22.0, 9.5)], 2.6)
    marks = mask()
    for sx in (-1, 1):
        line(marks, [(16.0 + sx * 9.5, 24.5), (16.0 + sx * 12.0, 27.5), (16.0 + sx * 9.5, 30.5)], 1.1)
    subject = stack(layer(rays, mix(A, WHITE, 0.2), A), layer(cr, WHITE, mix(A, WHITE, 0.4), WHITE, mix(B, DARK, 0.3)), layer(marks, mix(B, WHITE, 0.3), B))
    return finish(subject, [glow(cr, A, 2.0, 1.0), glow(rays, A, 1.2, 0.6)], priest_back(A, B))


def priest_ult(A, B):
    # 2026-12-27 아크엔젤 디센트: 날개 여섯을 편 빛의 대천사 (머리 위 고리 · 흰 옷 · 오른손에 위로 든 빛의 창) · 아래로 내리는 빛 · 반짝임
    w_up = lighter(wing(14.0, 13.0, -1, 12.5, 3.0), wing(18.0, 13.0, 1, 12.5, 3.0))
    w_mid = lighter(wing(13.5, 15.5, -1, 14.0, -2.0), wing(18.5, 15.5, 1, 14.0, -2.0))
    w_low = lighter(wing(14.0, 18.0, -1, 10.0, -7.0), wing(18.0, 18.0, 1, 10.0, -7.0))
    robe = mask()
    poly(robe, [(13.4, 13.0), (18.6, 13.0), (20.5, 27.0), (11.5, 27.0)])
    head = mask()
    disc(head, 16.0, 10.0, 2.4)
    halo = mask()
    d = ImageDraw.Draw(halo)
    d.ellipse([P(12.4, 5.0), P(19.6, 7.4)], outline=255, width=int(0.9 * SS))
    spear = mask()
    line(spear, [(23.5, 30.0), (23.5, 4.0)], 1.0)
    poly(spear, [(22.0, 5.0), (25.0, 5.0), (23.5, 0.5)])
    light = mask()
    poly(light, [(12.0, 27.0), (20.0, 27.0), (24.0, 32.0), (8.0, 32.0)])
    sp = mask()
    for x, y, r in ((4.0, 4.0, 1.5), (28.5, 26.0, 1.3), (4.5, 28.0, 1.2)):
        star(sp, x, y, r)
    subject = stack(layer(light, mix(A, WHITE, 0.5), mix(A, DARK, 0.1)), layer(w_low, mix(B, WHITE, 0.4), B, WHITE, mix(B, DARK, 0.4)),
                    layer(w_up, WHITE, mix(A, WHITE, 0.3), WHITE, mix(A, DARK, 0.4)), layer(w_mid, WHITE, mix(A, WHITE, 0.5), WHITE, mix(A, DARK, 0.35)),
                    layer(robe, WHITE, mix(A, WHITE, 0.55), WHITE, mix(A, DARK, 0.3)), layer(head, WHITE, mix(A, WHITE, 0.6)), layer(halo, WHITE, A),
                    layer(spear, WHITE, A, WHITE, mix(A, DARK, 0.3)), layer(sp, WHITE, A))
    return finish(subject, [glow(lighter(w_up, w_mid, w_low), A, 2.2, 1.0), glow(robe, A, 1.6, 0.9), glow(spear, A, 1.4, 1.0), glow(light, A, 2.0, 0.8)],
                  priest_back(A, B))


# ------------------------------------------------------------ 수호기사 (빛: 강철 파랑 → 흰빛)

def guardian_back(A, B):
    return backdrop(mix(A, (4, 8, 20), 0.86), mix(A, (36, 56, 100), 0.5))


def guardian_bash(A, B):
    # 오른쪽으로 내지른 연 방패 · 부딪힘 번쩍 · 맞은 적의 기절 별 셋
    lines = mask()
    for y, x0, x1 in ((10.0, 1.0, 7.5), (17.0, 1.5, 8.5), (24.0, 1.0, 7.5)):
        line(lines, [(x0, y), (x1, y)], 1.0)
    ks, outer = kite_layers(A, B, 14.0, 17.0, 13.0, 19.0, 10)
    hit = mask()
    star(hit, 24.5, 15.0, 6.5, 0.14, 0)
    stars = mask()
    for x, y in ((25.0, 4.5), (29.5, 7.5), (21.0, 6.0)):
        star(stars, x, y, 1.7, 0.35, 45)
    subject = stack(layer(lines, mix(B, WHITE, 0.2), A, None, None, axis=(1, 0)), *ks, layer(hit, WHITE, B), layer(stars, (255, 236, 130), (230, 180, 60)))
    return finish(subject, [glow(outer, A, 1.6, 0.8), glow(hit, B, 2.0, 1.0), glow(stars, (255, 220, 100), 1.0, 0.8)], guardian_back(A, B))


def guardian_rush(A, B):
    # 왼쪽에서 달려 든 둥근 방패 · 오른쪽 아군 (작은 사람) · 둘을 잇는 빛의 사슬
    lines = mask()
    for y, x0, x1 in ((11.0, 0.5, 6.0), (18.0, 0.5, 5.0), (25.0, 0.5, 6.0)):
        line(lines, [(x0, y), (x1, y)], 1.0)
    sh = mask()
    disc(sh, 12.5, 18.0, 7.5)
    rim = mask()
    ring(rim, 12.5, 18.0, 7.5, 1.6)
    boss = mask()
    disc(boss, 12.5, 18.0, 2.0)
    ally = person(26.0, 30.0, 13.0)
    chain = mask()
    for i in range(4):
        x = 16.5 + i * 2.3
        d = ImageDraw.Draw(chain)
        if i % 2 == 0:
            d.ellipse([P(x - 1.4, 8.0), P(x + 1.4, 10.4)], outline=255, width=int(0.8 * SS))
        else:
            line(chain, [(x - 1.2, 9.2), (x + 1.2, 9.2)], 0.9)
    subject = stack(layer(lines, mix(B, WHITE, 0.2), A, None, None, axis=(1, 0)), layer(chain, WHITE, B),
                    layer(ally, mix(A, WHITE, 0.55), mix(A, WHITE, 0.2), WHITE, mix(A, DARK, 0.3)),
                    layer(sh, mix(A, (30, 40, 70), 0.3), mix(A, DARK, 0.45)), layer(rim, mix(B, WHITE, 0.4), mix(A, B, 0.4), WHITE, mix(A, DARK, 0.4)),
                    layer(boss, WHITE, B))
    return finish(subject, [glow(rim, A, 1.6, 0.9), glow(chain, B, 1.2, 0.9)], guardian_back(A, B))


def guardian_throw(A, B):
    # 돌며 날아가는 둥근 방패 (도는 자국) · 튕겨 가는 점선 · 맞은 자리 번쩍 둘
    trail = mask()
    for (x0, y0, x1, y1) in ((14.0, 18.0, 20.0, 10.0), (21.5, 9.0, 25.0, 17.5), (26.0, 19.5, 29.5, 11.0)):
        for i in range(3):
            t0, t1 = i / 3, (i + 0.55) / 3
            line(trail, [(x0 + (x1 - x0) * t0, y0 + (y1 - y0) * t0), (x0 + (x1 - x0) * t1, y0 + (y1 - y0) * t1)], 0.9)
    sh = mask()
    disc(sh, 9.0, 21.0, 7.0)
    rim = mask()
    ring(rim, 9.0, 21.0, 7.0, 1.5)
    inner = mask()
    ring(inner, 9.0, 21.0, 4.0, 0.8)
    boss = mask()
    disc(boss, 9.0, 21.0, 1.8)
    spin = mask()
    crescent(spin, 9.0, 21.0, 10.0, 1.8, 200, 320)
    hits = mask()
    star(hits, 20.5, 9.5, 3.4, 0.2, 0)
    star(hits, 25.5, 18.5, 3.0, 0.2, 0)
    subject = stack(layer(spin, mix(B, WHITE, 0.3), A), layer(trail, WHITE, B), layer(sh, mix(A, (30, 40, 70), 0.3), mix(A, DARK, 0.45)),
                    layer(rim, mix(B, WHITE, 0.4), mix(A, B, 0.4), WHITE, mix(A, DARK, 0.4)), layer(inner, mix(A, WHITE, 0.3), A), layer(boss, WHITE, B),
                    layer(hits, WHITE, B))
    return finish(subject, [glow(rim, A, 1.6, 0.9), glow(hits, B, 1.4, 1.0)], guardian_back(A, B))


def guardian_bulwark(A, B):
    # 크게 세운 연 방패 · 오른쪽에서 날아와 막혀 꺾인 화살 셋 · 막힌 자리 번쩍
    ks, outer = kite_layers(A, B, 13.0, 16.5, 17.0, 26.0)
    arrows = mask()
    for y, bend in ((7.0, -1), (16.0, 1), (24.0, -1)):
        line(arrows, [(31.0, y + bend * 1.0), (24.0, y)], 0.9)
        poly(arrows, [(23.0, y), (25.0, y - 1.2), (25.0, y + 1.2)])
    hits = mask()
    for y in (7.0, 16.0, 24.0):
        star(hits, 22.0, y, 2.4, 0.2, 0)
    subject = stack(*ks, layer(arrows, STEEL_HI, STEEL_LO), layer(hits, WHITE, B))
    return finish(subject, [glow(outer, A, 1.8, 0.9), glow(hits, B, 1.4, 1.0)], guardian_back(A, B))


def guardian_ult(A, B):
    # 돌 성벽 (성가퀴) · 양쪽 망루와 파란 깃발 · 위의 빛 고리 (요새)
    dome = mask()
    crescent(dome, 16.0, 22.0, 15.0, 1.6, -180, 0, taper=False)
    wall = mask()
    poly(wall, [(5.0, 30.5), (27.0, 30.5), (27.0, 20.0), (5.0, 20.0)])
    for x in (7.0, 11.5, 16.0, 20.5, 25.0):
        poly(wall, [(x - 1.5, 20.5), (x + 1.5, 20.5), (x + 1.5, 17.8), (x - 1.5, 17.8)])
    towers = mask()
    for x in (3.5, 28.5):
        poly(towers, [(x - 3.0, 30.5), (x + 3.0, 30.5), (x + 3.0, 13.0), (x - 3.0, 13.0)])
        for dx in (-2.2, 0.0, 2.2):
            poly(towers, [(x + dx - 0.8, 13.5), (x + dx + 0.8, 13.5), (x + dx + 0.8, 11.3), (x + dx - 0.8, 11.3)])
    gate = mask()
    poly(gate, [(13.5, 30.5), (18.5, 30.5), (18.5, 25.0), (16.0, 23.2), (13.5, 25.0)])
    poles = mask()
    flags = mask()
    for x in (3.5, 28.5):
        line(poles, [(x, 11.5), (x, 4.0)], 0.8)
        side = 1 if x < 16 else -1
        poly(flags, [(x, 4.0), (x + side * 5.0, 5.4), (x, 7.6)])
    bricks = mask()
    for y in (23.5, 27.0):
        line(bricks, [(5.0, y), (27.0, y)], 0.6)
    subject = stack(layer(dome, mix(B, WHITE, 0.3), A), layer(poles, WOOD, WOOD_LO), layer(flags, mix(FLAG, WHITE, 0.2), FLAG_LO),
                    layer(towers, STONE_HI, STONE, WHITE, STONE_LO), layer(wall, STONE_HI, STONE, WHITE, STONE_LO), layer(bricks, STONE_LO, STONE_LO),
                    layer(gate, mix(A, DARK, 0.55), mix(A, DARK, 0.7)))
    return finish(subject, [glow(dome, B, 1.6, 0.9), glow(wall, A, 1.6, 0.5)], guardian_back(A, B))


ICONS = {
    "paladin_smite": paladin_smite,
    "paladin_charge": paladin_charge,
    "paladin_quake": paladin_quake,
    "paladin_oath": paladin_oath,
    "paladin_ult": paladin_ult,
    "priest_heal": priest_heal,
    "priest_step": priest_step,
    "priest_hymn": priest_hymn,
    "priest_stigma": priest_stigma,
    "priest_ult": priest_ult,
    "guardian_bash": guardian_bash,
    "guardian_rush": guardian_rush,
    "guardian_throw": guardian_throw,
    "guardian_bulwark": guardian_bulwark,
    "guardian_ult": guardian_ult,
}
