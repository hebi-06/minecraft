#!/usr/bin/env python3
"""0.51.0 2차 직업 스킬 아이콘 — 검사 각성 소드마스터 · 반전 블러드 나이트 · 반전 프로스트 레이더 (2026-11-07 재설계안 3판 — 글래디에이터 대신) ·
마검사 각성 아케인 블레이드 (2026-11-05 룬 스미스 대신) · 반전 엘리멘탈 블레이드 (2026-11-07 소드 콜러 대신) · 매지션 각성 아크메이지 · 반전 네크로맨서 ·
궁수 각성 스나이퍼 · 반전 배틀 아처 (재설계안 2판 — 섀도 헌터 대신) · 암살자 각성 트릭스터 (2026-11-06 2판) · 반전 피에로 (블레이드 댄서 대신) · 창술사 각성 스톰 랜서 · 반전 드라군 · 사신 각성 소울 리퍼 · 반전 엑시큐셔너 (메이플식 네모 스킬 그림 32×32, tools/job_skill_icons.py 와 같은 방식 — 그 스크립트가 함께 부름).
모두 이 스크립트가 처음부터 그림 (다른 게임 그림을 쓰지 않음 — 룬 글자는 게임 그림 rfx_jglyph 와 같은 꼴, 아케인 블레이드의 검기는 rfx_jwave 와 같은 꼴).
색: 소드마스터 = 금빛 (첫째) · 은빛 (둘째), 블러드 나이트 = 짙은 피 (첫째) · 밝은 피 (둘째) (2026-11-28 전사 각성 자이언트 슬레이어 · 수호기사 각성 이그드라실 워든은 tools/job_skill_icons_awaken.py),
프로스트 레이더 = 얼음빛 (첫째) · 서리 흰빛 (둘째 — 얼어붙은 극야 바탕 · 도끼 자루는 짙은 남빛 쇠), 아케인 블레이드 = 보라 (첫째) · 청록 (둘째 — 짙은 남보라 밤 바탕),
엘리멘탈 블레이드 = 금빛 (첫째) · 얼음빛 (둘째 — 스킬마다 원소 빛 · 짙은 남색 밤 바탕), 아크메이지 = 별빛 파랑 (첫째) · 금빛 (둘째 — 밤하늘 자주 바탕),
네크로맨서 = 독초록 (첫째) · 뼈색 (둘째 — 짙은 녹색 안개 바탕), 스나이퍼 = 밝은 연두 (첫째) · 금빛 흰 섬광 (둘째 — 짙은 숲 바탕),
배틀 아처 = 폭풍 하늘빛 (첫째) · 번개 노랑 (둘째 — 짙은 폭풍 남청 바탕), 트릭스터 = 자홍 (첫째) · 검보라 (둘째 — 짙은 보라 바탕 · 환영은 청록 테 · 들불은 분홍),
피에로 = 빨강 (첫째) · 크림 금빛 (둘째 — 서커스 밤 바탕 · 할리퀸 마름모 무늬 · 금방울), 스톰 랜서 = 옥빛 바람 (첫째) · 흰빛 (둘째 — 짙은 옥빛 폭풍 바탕),
드라군 = 붉은 용 진홍 (첫째) · 불꽃 주황 (둘째 — 2026-11-06 사용자 "빨간 레드 드레곤 느낌에 화염" · 짙은 숯불 밤 바탕 · 불은 주홍),
소울 리퍼 = 영혼 하늘빛 (첫째) · 짙은 남청 (둘째 — 짙은 남청 밤 바탕 · 혼불은 흰 하늘빛), 엑시큐셔너 = 해 질 녘 금빛 (첫째) · 짙은 보라 (둘째 — 해 진 뒤의
자줏빛 바탕) — jobs.json advance."""
import math
import os
import sys

from PIL import ImageChops, ImageDraw

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from job_skill_icons import (GOLD, GOLD_HI, GOLD_LO, STEEL, STEEL_HI, STEEL_LO, WHITE, backdrop, crescent, disc, finish, glow, layer, line, mask, mix,  # noqa: E402
                             poly, ring, stack, star, sword_layers)
from job_skill_icons_more import axe_layers  # noqa: E402
from job_skill_icons import P, SS  # noqa: E402
from job_fx_art_v2 import GLYPHS  # noqa: E402 — 룬 글자 꼴 (게임의 룬 그림과 같음)
from job_skill_icons_three import hood as _hood  # noqa: E402 — 암살자 두건 (0.51.0 암살자 2차)
from job_skill_icons_three import spear as _spear  # noqa: E402 — 창 (0.51.0 창술사 2차)
from job_skill_icons_three import scythe as _scythe, soul as _soul  # noqa: E402 — 낫 · 혼불 (0.51.0 사신 2차)

NIGHT = (8, 10, 30)
DUSK = (28, 8, 10)


def lighter(*ms):
    out = ms[0]
    for m in ms[1:]:
        out = ImageChops.lighter(out, m)
    return out


def drop(m, cx, cy, r, ang=-90.0):
    """핏방울: 둥근 머리 (cx, cy) + ang 쪽 (도 — 화면 좌표, -90 = 위) 으로 가늘어지는 꼬리"""
    a = math.radians(ang)
    ux, uy = math.cos(a), math.sin(a)
    px, py = -uy, ux
    poly(m, [(cx + px * r * 0.92, cy + py * r * 0.92), (cx + ux * r * 2.7, cy + uy * r * 2.7), (cx - px * r * 0.92, cy - py * r * 0.92)])
    disc(m, cx, cy, r)
    return m


def gold_sword(tip, end, blade=2.6, guard=7.0):
    """금빛 코등이 · 은빛 날 (소드마스터)"""
    return sword_layers(tip, end, blade=blade, guard=guard, blade_cols=(STEEL_HI, STEEL, WHITE, STEEL_LO), guard_cols=(GOLD_HI, GOLD, GOLD_HI, GOLD_LO))


def blood_sword(tip, end, A, B, blade=2.6, guard=7.0):
    """검붉은 날 · 검은 코등이 (블러드 나이트 — 다인슬레이프)"""
    return sword_layers(tip, end, blade=blade, guard=guard, blade_cols=(mix(B, WHITE, 0.35), mix(A, B, 0.45), mix(B, WHITE, 0.6), mix(A, (0, 0, 0), 0.4)),
                        guard_cols=((96, 86, 92), (46, 40, 46), (140, 130, 136), (20, 16, 20)), grip_cols=(mix(A, (0, 0, 0), 0.5), mix(A, (0, 0, 0), 0.75), None, None))


# ------------------------------------------------------------ 소드마스터 (빛: 금빛 → 은빛) — 0.51.0 재설계안 2판

FIRE_C = (255, 112, 30)
FIRE_HI = (255, 232, 140)
LACQUER = (70, 22, 20)


def swordmaster_draw(A, B):
    # 칼집 섬광: 아래왼쪽의 검붉은 칼집 (금빛 어귀) 에서 막 뽑혀 위오른쪽으로 뻗은 칼 · 어귀의 섬광 · 뒤로 엇갈린 가는 칼자국 다발
    cuts = mask()
    for a, b, w in (((3.0, 9.0), (21.0, 3.5), 0.9), ((5.0, 15.5), (28.0, 9.0), 1.0), ((14.0, 27.5), (30.0, 14.5), 0.9), ((2.5, 20.0), (13.5, 2.5), 0.8),
                    ((19.0, 30.0), (29.0, 22.0), 0.8)):
        line(cuts, [a, b], w)
    sheath = mask()
    line(sheath, [(2.5, 29.5), (12.6, 19.4)], 3.4)
    fit = mask()
    disc(fit, 12.8, 19.2, 2.1)
    disc(fit, 4.4, 27.6, 1.5)
    sw = gold_sword((30.0, 2.0), (11.0, 21.0), blade=2.8, guard=6.6)
    sp = mask()
    star(sp, 13.4, 18.6, 6.0, 0.16, 45)
    star(sp, 25.0, 6.0, 2.4)
    subject = stack(layer(cuts, WHITE, mix(A, WHITE, 0.4), None, None, axis=(1, -1)), layer(sheath, mix(LACQUER, A, 0.25), LACQUER, mix(LACQUER, WHITE, 0.3),
                    mix(LACQUER, (0, 0, 0), 0.4)), layer(fit, GOLD_HI, GOLD, WHITE, GOLD_LO), *sw, layer(sp, WHITE, GOLD_HI))
    return finish(subject, [glow(lighter(cuts, sp), A, 1.6, 1.0)], backdrop(mix(A, NIGHT, 0.86), mix(A, (60, 40, 10), 0.45)))


def swordmaster_parry(A, B):
    # 받아넘기기: 곧게 세운 칼 · 왼쪽 위에서 날아든 검붉은 공격이 칼날에 막혀 튀는 큰 불꽃 · 오른쪽으로 되돌아 휘감는 은빛 받아치기 호
    hit = mask()
    crescent(hit, -2.0, 18.0, 17.0, 2.6, -70, -24)
    counter = mask()
    crescent(counter, 15.0, 16.0, 13.5, 2.8, -50, 70)
    sw = gold_sword((14.0, 2.0), (14.0, 29.0), blade=3.0, guard=8.6)
    sp = mask()
    star(sp, 14.0, 10.6, 7.0, 0.15, 0)
    star(sp, 14.0, 10.6, 4.0, 0.2, 45)
    sparks = mask()
    for cx, cy, r in ((7.0, 6.0, 1.0), (21.5, 5.0, 1.0), (8.5, 15.0, 0.8), (20.5, 14.0, 0.9)):
        disc(sparks, cx, cy, r)
    subject = stack(layer(hit, mix((150, 30, 30), WHITE, 0.2), (110, 20, 24), None, None), layer(counter, WHITE, B, WHITE, mix(B, (0, 0, 0), 0.4), axis=(0, 1)),
                    *sw, layer(sparks, GOLD_HI, A), layer(sp, WHITE, GOLD_HI))
    return finish(subject, [glow(lighter(sp, sparks), A, 1.8, 1.1), glow(counter, B, 1.2, 0.8)], backdrop(mix(A, NIGHT, 0.86), mix(B, (20, 30, 60), 0.4)))


def swordmaster_echo(A, B):
    # 블레이드 에코 (2026-11-07 3판 — 인페르노 링 대신): 가운데 아래 칼집에 막 넣은 칼 (금빛 코등이 · 어귀의 딸깍 섬광) · 둘레 허공에 걸린 가는 칼자국 일곱
    # (여러 쪽 — 가운데가 갈라지며 빛남) · 칼자국마다 작은 반짝임
    cuts, cuts_hi = mask(), mask()
    for (x0, y0), (x1, y1) in (((3.0, 5.5), (13.5, 10.0)), ((18.5, 3.0), (29.0, 9.5)), ((2.5, 17.0), (10.5, 12.0)), ((22.0, 13.5), (30.0, 18.5)),
                               ((4.0, 24.5), (11.5, 28.5)), ((21.0, 27.5), (29.5, 22.5)), ((12.0, 2.5), (20.0, 2.0))):
        line(cuts, [(x0, y0), (x1, y1)], 1.0)
        line(cuts_hi, [((x0 * 2 + x1) / 3, (y0 * 2 + y1) / 3), ((x0 + x1 * 2) / 3, (y0 + y1 * 2) / 3)], 0.5)
    sheath = mask()
    line(sheath, [(9.0, 30.0), (17.6, 17.4)], 3.4)
    fit = mask()
    disc(fit, 17.8, 17.1, 2.0)
    sw = gold_sword((9.4, 29.4), (21.6, 11.6), blade=2.2, guard=7.0)
    sp = mask()
    star(sp, 18.0, 16.8, 5.6, 0.15, 45)
    for x, y in ((8.2, 7.8), (23.8, 6.2), (6.5, 14.5), (26.0, 16.0), (7.8, 26.5), (25.2, 25.0), (16.0, 2.2)):
        star(sp, x, y, 1.5, 0.24)
    subject = stack(layer(cuts, WHITE, mix(A, WHITE, 0.35), None, None), layer(cuts_hi, WHITE, WHITE),
                    layer(sheath, mix(LACQUER, A, 0.25), LACQUER, mix(LACQUER, WHITE, 0.3), mix(LACQUER, (0, 0, 0), 0.4)), layer(fit, GOLD_HI, GOLD, WHITE, GOLD_LO),
                    *sw, layer(sp, WHITE, GOLD_HI))
    return finish(subject, [glow(lighter(cuts, sp), A, 1.7, 1.0)], backdrop(mix(A, NIGHT, 0.86), mix(A, (60, 40, 10), 0.45)))


def swordmaster_blood(A, B):
    # 용의 피: 금빛 용의 눈 (아몬드 꼴 · 세로로 갈라진 눈동자) · 눈 위로 솟는 금빛 불길 · 아래로 흐르는 금빛 핏방울
    eye = mask()
    up = [(4.0 + i * 1.2, 17.0 - math.sin(math.pi * i / 20) * 8.4) for i in range(21)]
    lo = [(28.0 - i * 1.2, 17.0 + math.sin(math.pi * i / 20) * 6.2) for i in range(21)]
    poly(eye, up + lo)
    iris = mask()
    disc(iris, 16.0, 16.4, 5.6)
    pupil = mask()
    poly(pupil, [(16.0, 10.4), (17.3, 16.4), (16.0, 22.4), (14.7, 16.4)])
    flames = mask()
    for x, y, r in ((8.0, 8.6, 1.7), (12.5, 6.0, 2.0), (16.0, 4.8, 2.2), (19.5, 6.0, 2.0), (24.0, 8.6, 1.7)):
        drop(flames, x, y, r, -90)
    drops = mask()
    drop(drops, 11.0, 27.4, 1.4, -90)
    drop(drops, 21.0, 28.4, 1.2, -90)
    sp = mask()
    star(sp, 13.6, 13.8, 2.0, 0.22)
    subject = stack(layer(flames, FIRE_HI, mix(A, FIRE_C, 0.4), WHITE, None), layer(eye, mix(A, (40, 20, 6), 0.55), mix(A, (20, 10, 4), 0.75), GOLD_HI, None),
                    layer(iris, GOLD_HI, mix(A, FIRE_C, 0.5), WHITE, GOLD_LO), layer(pupil, (24, 10, 6), (10, 4, 2)),
                    layer(drops, GOLD_HI, A, WHITE, GOLD_LO), layer(sp, WHITE, WHITE))
    return finish(subject, [glow(lighter(iris, flames), A, 2.0, 1.0)], backdrop(mix(A, NIGHT, 0.84), mix(A, (90, 40, 10), 0.45)))


def swordmaster_ult(A, B):
    # 엑스칼리버 (2026-11-07 3판 — 스타폴 블레이드 대신: 사용자 "엑스칼리버 같은 느낌으로 내리꽂는 커다란 검격"): 아래 가운데 금빛 코등이에서 위로 하늘을 찌르는
    # 거대한 빛의 칼날 (흰 속 · 금빛 테 · 넓은 빛무리) · 칼날에서 퍼지는 빛살 · 칼끝의 큰 별 · 아래로 깔리는 빛의 검격 호
    blade = mask()
    poly(blade, [(13.6, 25.0), (13.9, 6.0), (16.0, 1.4), (18.1, 6.0), (18.4, 25.0)])
    core = mask()
    poly(core, [(15.2, 24.6), (15.4, 7.0), (16.0, 3.6), (16.6, 7.0), (16.8, 24.6)])
    rays = mask()
    for ang in (-62, -38, -16, 16, 38, 62, 200, 340):
        a = math.radians(ang - 90)
        line(rays, [(16.0 + math.cos(a) * 5.0, 12.0 + math.sin(a) * 5.0), (16.0 + math.cos(a) * 14.0, 12.0 + math.sin(a) * 14.0)], 0.6)
    arc = mask()
    crescent(arc, 16.0, 36.0, 13.0, 2.4, 205, 335)
    guard = mask()
    line(guard, [(9.6, 25.6), (22.4, 25.6)], 2.0)
    grip = mask()
    line(grip, [(16.0, 26.4), (16.0, 30.4)], 2.0)
    pommel = mask()
    disc(pommel, 16.0, 30.6, 1.3)
    sp = mask()
    star(sp, 16.0, 2.6, 5.2, 0.14, 0)
    star(sp, 16.0, 25.4, 3.4, 0.2, 45)
    for x, y in ((6.0, 6.0), (26.4, 8.0), (4.4, 19.0), (27.6, 18.4)):
        star(sp, x, y, 1.3, 0.24)
    subject = stack(layer(arc, GOLD_HI, A, WHITE, None), layer(rays, mix(A, WHITE, 0.5), A), layer(blade, mix(A, WHITE, 0.55), A, WHITE, GOLD_LO, axis=(1, 0)),
                    layer(core, WHITE, WHITE), layer(guard, GOLD_HI, GOLD, WHITE, GOLD_LO), layer(grip, (110, 70, 30), (60, 34, 14)),
                    layer(pommel, GOLD_HI, GOLD, WHITE, GOLD_LO), layer(sp, WHITE, GOLD_HI))
    return finish(subject, [glow(lighter(blade, rays), A, 2.4, 1.0), glow(arc, A, 1.4, 0.8)], backdrop(mix(A, (14, 18, 52), 0.8), mix(A, (90, 70, 20), 0.5)))


# ------------------------------------------------------------ 블러드 나이트 (빛: 짙은 피 → 밝은 피) — 0.51.0 재설계안 2판

def bloodknight_cleave(A, B):
    # 핏빛 대검: 아래왼쪽을 가운데로 한 거대한 핏빛 휩쓸기 (바깥 끝 = 칼끝 자리가 가장 밝음) · 넓은 검붉은 대검 · 아래 세 핏방울 (세 번)
    sweep = mask()
    crescent(sweep, 3.0, 29.0, 26.0, 5.0, -90, 0)
    tip = mask()
    crescent(tip, 3.0, 29.0, 26.0, 1.6, -76, -14, taper=True)
    sw = blood_sword((27.5, 4.5), (6.0, 26.0), A, B, blade=4.0, guard=8.6)
    pips = mask()
    for x in (19.0, 23.5, 28.0):
        drop(pips, x, 28.6, 1.3, -90)
    dark = mix(A, (0, 0, 0), 0.45)
    subject = stack(layer(sweep, mix(B, WHITE, 0.3), A, mix(B, WHITE, 0.6), dark, axis=(0.7, 0.7)), layer(tip, WHITE, mix(B, WHITE, 0.6)), *sw,
                    layer(pips, mix(B, WHITE, 0.25), A, mix(B, WHITE, 0.6), dark))
    return finish(subject, [glow(lighter(sweep, tip), B, 1.8, 1.0)], backdrop(mix(A, DUSK, 0.82), mix(A, (70, 12, 16), 0.4)))


def bloodknight_leap(A, B):
    # 피의 돌진: 아래왼쪽에서 솟았다 떨어지는 점선 궤적 · 끝에 거꾸로 내리박힌 검붉은 칼 · 박힌 자리에서 크게 튀는 피 · 충격 반짝임
    arc = mask()
    for i in range(7):
        a0 = math.radians(192 + i * 21)
        a1 = math.radians(192 + i * 21 + 9)
        line(arc, [(14.0 + math.cos(a0) * 11.0, 22.0 + math.sin(a0) * 13.0), (14.0 + math.cos(a1) * 11.0, 22.0 + math.sin(a1) * 13.0)], 1.3)
    sw = blood_sword((23.0, 28.0), (23.0, 6.0), A, B, blade=3.2, guard=8.0)
    splat = mask()
    pts = []
    for i in range(16):
        a = math.radians(i * 22.5 + 11)
        r = 7.2 if i % 2 == 0 else 3.6
        pts.append((23.0 + math.cos(a) * r, 27.4 + math.sin(a) * r * 0.62))
    poly(splat, pts)
    drops = mask()
    drop(drops, 14.5, 25.0, 1.2, 20)
    drop(drops, 30.0, 22.5, 1.1, 150)
    sp = mask()
    star(sp, 23.0, 27.0, 4.2, 0.2)
    dark = mix(A, (0, 0, 0), 0.45)
    subject = stack(layer(arc, mix(B, WHITE, 0.35), B, None, None, axis=(1, 0)), *sw, layer(splat, mix(B, WHITE, 0.2), A, mix(B, WHITE, 0.55), dark),
                    layer(drops, mix(B, WHITE, 0.2), A, mix(B, WHITE, 0.55), dark), layer(sp, WHITE, mix(B, WHITE, 0.6)))
    return finish(subject, [glow(lighter(arc, splat), B, 1.6, 0.95)], backdrop(mix(A, DUSK, 0.84), mix(A, (60, 10, 14), 0.35)))


def bloodknight_chains(A, B):
    # 피의 사슬: 가운데 핏빛 덩이에서 세 쪽으로 뻗은 굵은 사슬 고리 (셋씩) · 끝에서 안쪽을 가리키는 갈고리 화살촉 (끌어당김)
    links = mask()
    ends = ((4.5, 5.5), (28.0, 6.5), (16.0, 30.0))
    for ex, ey in ends:
        for k, t in enumerate((0.36, 0.58, 0.8)):
            x, y = 16.0 + (ex - 16.0) * t, 16.0 + (ey - 16.0) * t
            ring(links, x, y, 2.3 if k % 2 == 0 else 1.9, 0.95)
    hooks = mask()
    for ex, ey in ends:
        dx, dy = 16.0 - ex, 16.0 - ey
        L = math.hypot(dx, dy)
        ux, uy = dx / L, dy / L
        px, py = -uy, ux
        bx, by = ex - ux * 1.2, ey - uy * 1.2
        poly(hooks, [(bx + ux * 4.2, by + uy * 4.2), (bx + px * 3.0, by + py * 3.0), (bx + ux * 1.4, by + uy * 1.4), (bx - px * 3.0, by - py * 3.0)])
    heart = mask()
    disc(heart, 16.0, 16.0, 4.6)
    core = mask()
    disc(core, 15.2, 15.2, 1.8)
    dark = mix(A, (0, 0, 0), 0.45)
    subject = stack(layer(links, mix(B, WHITE, 0.35), A, mix(B, WHITE, 0.65), dark), layer(hooks, mix(B, WHITE, 0.5), B, WHITE, dark),
                    layer(heart, mix(B, WHITE, 0.3), A, mix(B, WHITE, 0.7), dark), layer(core, mix(B, WHITE, 0.7), mix(B, WHITE, 0.45)))
    return finish(subject, [glow(lighter(links, heart), B, 1.7, 1.0)], backdrop(mix(A, DUSK, 0.82), mix(A, (70, 12, 16), 0.4)))


def bloodknight_frenzy(A, B):
    # 광란: 위오른쪽에서 아래왼쪽으로 그은 세 갈래 핏빛 할퀸 자국 · 뒤의 붉게 이글거리는 두 눈 · 튀는 핏방울
    claws = []
    for off in (-5.0, 0.0, 5.0):
        m = mask()
        crescent(m, 34.0 + off, 34.0 - off * 0.2, 27.0, 2.6, 196, 252)
        claws.append(m)
    eyes = mask()
    for cx in (10.0, 22.0):
        poly(eyes, [(cx - 3.4, 7.0), (cx, 5.0), (cx + 3.4, 7.4), (cx, 9.0)])
    drops = mask()
    drop(drops, 27.5, 26.0, 1.4, -135)
    drop(drops, 5.0, 27.0, 1.2, -60)
    dark = mix(A, (0, 0, 0), 0.45)
    subject = stack(layer(eyes, (255, 220, 200), (255, 60, 50), WHITE, None),
                    *[layer(m, mix(B, WHITE, 0.4), B, mix(B, WHITE, 0.7), dark, axis=(-0.7, 0.7)) for m in claws],
                    layer(drops, mix(B, WHITE, 0.2), A, mix(B, WHITE, 0.55), dark))
    return finish(subject, [glow(lighter(*claws), B, 1.6, 0.95), glow(eyes, (255, 40, 30), 1.4, 1.2)], backdrop(mix(A, DUSK, 0.82), mix(A, (80, 12, 16), 0.45)))


def bloodknight_ult(A, B):
    # 블러드 문: 위의 거대한 핏빛 달 (어두운 바다 · 붉게 타는 테 · 둥근 빛무리) · 아래 둘레의 적에게서 달로 빨려 오르는 핏줄기 셋 (위로 오르는 핏방울) · 땅을
    # 가로지르는 거대한 핏빛 초승달 검기 (뛰어올라 내려찍음 — 2026-11-05 사용자 "검사 궁 2갸 다른걸로 바꾸자 멋이 안난다")
    halo = mask()
    disc(halo, 16.0, 11.0, 11.6)
    moon = mask()
    disc(moon, 16.0, 11.0, 8.6)
    maria = mask()
    for cx, cy, r in ((13.0, 8.6, 2.6), (18.8, 13.6, 2.2), (19.4, 7.4, 1.4), (12.4, 14.2, 1.2)):
        disc(maria, cx, cy, r)
    rim = mask()
    ring(rim, 16.0, 11.0, 8.8, 1.3)
    streams = mask()
    line(streams, [(3.6, 29.0), (7.0, 23.6), (10.4, 18.6)], 0.8)
    line(streams, [(28.4, 29.0), (25.0, 23.6), (21.6, 18.6)], 0.8)
    line(streams, [(16.0, 30.6), (16.0, 20.4)], 0.8)
    drops = mask()
    drop(drops, 6.4, 24.6, 1.3, 122)
    drop(drops, 25.6, 24.6, 1.3, 58)
    drop(drops, 16.0, 23.6, 1.3, 90)
    wave = mask()
    crescent(wave, 16.0, 40.0, 15.0, 4.2, 214, 326)
    wave_hi = mask()
    crescent(wave_hi, 16.0, 40.0, 15.2, 1.3, 222, 318)
    dark = mix(A, (0, 0, 0), 0.45)
    subject = stack(layer(moon, mix(A, B, 0.5), mix(A, (0, 0, 0), 0.2), None, None, axis=(0.6, 0.8)),
                    layer(maria, mix(A, (0, 0, 0), 0.3), mix(A, (0, 0, 0), 0.5)), layer(rim, mix(B, WHITE, 0.5), B),
                    layer(streams, mix(B, WHITE, 0.2), A), layer(drops, mix(B, WHITE, 0.25), A, mix(B, WHITE, 0.6), dark),
                    layer(wave, mix(B, WHITE, 0.35), A, mix(B, WHITE, 0.65), dark, axis=(1, 0)), layer(wave_hi, WHITE, mix(B, WHITE, 0.5)))
    return finish(subject, [glow(halo, B, 2.6, 0.75), glow(rim, B, 1.4, 1.0), glow(lighter(wave, streams), B, 1.6, 0.9)],
                  backdrop(mix(A, DUSK, 0.8), mix(A, (90, 12, 16), 0.45)))


# ------------------------------------------------------------ 땅 · 돌창 도우미 (옛 워로드 — 2026-11-28 워로드는 지움 · 자이언트 슬레이어는 tools/job_skill_icons_awaken.py)

EMBER = (34, 14, 6)


ROCK = (92, 70, 52)
ROCK_HI = (150, 122, 96)
ROCK_LO = (40, 28, 20)


def rock_spike(m, bx, base, h, lean, w):
    """모난 돌창 (게임의 rfx_jspike 와 같은 꼴 — 밑동 bx · 높이 h · 끝 기울기 lean · 밑 너비 w)"""
    poly(m, [(bx - w / 2, base), (bx - w * 0.47 + lean * 0.22, base - h * 0.4), (bx + lean * 0.86 - w * 0.08, base - h * 0.88), (bx + lean, base - h),
             (bx + lean * 0.9 + w * 0.1, base - h * 0.82), (bx + w * 0.44 + lean * 0.3, base - h * 0.46), (bx + w / 2, base)])


def ribbon(m, cx, cy, rx, ry, a0, a1, w0, w1, steps=40):
    """누운 타원을 따라 굵기가 w0 → w1 로 바뀌는 띠 (휘두른 궤적 — 각도는 화면 기준 · 90° = 앞쪽 아래)"""
    outer, inner = [], []
    for i in range(steps + 1):
        t = i / steps
        a = math.radians(a0 + (a1 - a0) * t)
        w = w0 + (w1 - w0) * t
        k = ry / rx
        outer.append((cx + (rx + w) * math.cos(a), cy + (ry + w * k) * math.sin(a)))
        inner.append((cx + (rx - w) * math.cos(a), cy + (ry - w * k) * math.sin(a)))
    poly(m, outer + inner[::-1])


def ground(y, x0=1, x1=31, y1=31):
    m = mask()
    poly(m, [(x0, y), (x1, y), (x1, y1), (x0, y1)])
    return m


def ground_layer(m, B):
    return layer(m, mix(B, (40, 22, 10), 0.45), mix(B, (10, 5, 2), 0.75))


def rock_layer(m, A):
    return layer(m, ROCK_HI, ROCK, mix(A, WHITE, 0.45), ROCK_LO, axis=(0.7, 0.7))


# ------------------------------------------------------------ 프로스트 레이더 (빛: 얼음빛 → 서리 흰빛 — 얼어붙은 극야 바탕, 2026-11-07 재설계안 3판 · 글래디에이터 대신)

FROST_NIGHT = (6, 14, 34)
ICE_DEEP = (40, 92, 170)


def frost_back(A, B):
    return backdrop(mix(A, FROST_NIGHT, 0.86), mix(A, (24, 70, 140), 0.45))


def slash(m, x0, y0, x1, y1, w, steps=14):
    """가운데가 굵고 양끝이 뾰족한 베기 자국"""
    dx, dy = x1 - x0, y1 - y0
    n = math.hypot(dx, dy) or 1.0
    nx, ny = -dy / n, dx / n
    left, right = [], []
    for i in range(steps + 1):
        t = i / steps
        hw = w * math.sin(math.pi * t) ** 0.8
        px, py = x0 + dx * t, y0 + dy * t
        left.append((px + nx * hw, py + ny * hw))
        right.append((px - nx * hw, py - ny * hw))
    poly(m, left + right[::-1])


def ice_axe_masks(head, tail, blade=7.0, side=1):
    """서리 도끼 (턱수염 도끼 — 아이콘 크기에서 날이 또렷하게): tail (자루 끝) → head (자루 위끝). 날 = 자루 위끝 한쪽 (side) 의 큰 초승달 날 (위 뿔 · 아래로 길게
    늘어진 턱 · 바깥으로 불룩한 날 끝), 반대쪽 짧은 가시. 자루 · 날 · 날 끝 테 · 날의 얼음 결 (가운데 가는 줄)"""
    hx, hy = head
    tx, ty = tail
    L = math.hypot(hx - tx, hy - ty)
    ux, uy = (hx - tx) / L, (hy - ty) / L
    px, py = -uy * side, ux * side
    k = blade / 8.0

    def at(u, p):
        return (hx + ux * u * k + px * p * k, hy + uy * u * k + py * p * k)

    handle = mask()
    line(handle, [tail, at(1.4, 0.0)], 1.7)
    bl = mask()
    outer = [at(3.8, 4.6), at(2.6, 5.5), at(0.8, 6.0), at(-1.2, 5.9), at(-3.0, 5.3), at(-4.8, 4.2)]
    poly(bl, [at(1.3, 0.7), at(2.4, 2.0)] + outer + [at(-3.0, 3.0), at(-1.6, 1.6), at(-1.3, 0.7)])
    poly(bl, [at(0.9, -0.5), at(0.0, -2.4), at(-0.9, -0.5)])
    poly(bl, [at(1.4, 0.8), at(1.4, -0.8), at(-1.4, -0.8), at(-1.4, 0.8)])
    edge = mask()
    line(edge, outer, 0.9)
    vein = mask()
    line(vein, [at(2.0, 2.6), at(0.2, 4.2), at(-2.6, 3.8)], 0.5)
    return handle, bl, edge, vein


def ice_axe(head, tail, A, blade=7.0, side=1, ghost=0.0):
    """서리 도끼 (자루 = 짙은 남빛 쇠 · 날 = 얼음빛 — ghost 만큼 깊은 얼음빛 쪽으로 옅게: 거인의 도끼 환영)"""
    handle, bl, edge, vein = ice_axe_masks(head, tail, blade, side)
    fade = (lambda c: mix(c, (34, 78, 150), ghost)) if ghost > 0 else (lambda c: c)
    return [layer(handle, fade((92, 110, 140)), fade((44, 54, 76)), fade((150, 170, 200)), None),
            layer(bl, fade(mix(A, WHITE, 0.45)), fade(mix(A, ICE_DEEP, 0.45)), fade(WHITE), fade(mix(ICE_DEEP, (0, 0, 0), 0.3)), axis=(0.7, 0.7)),
            layer(vein, fade(WHITE), fade(mix(A, WHITE, 0.5))), layer(edge, fade(WHITE), fade(mix(A, WHITE, 0.6)))]


def ice_spike(m, x, base, h, w, lean=0.0):
    """얼음 가시 (밑 너비 w · 높이 h · 끝이 lean 만큼 기욺)"""
    poly(m, [(x - w / 2, base), (x - w * 0.18 + lean * 0.6, base - h * 0.62), (x + lean, base - h), (x + w * 0.22 + lean * 0.6, base - h * 0.6), (x + w / 2, base)])


def snowfall(m, pts):
    for x, y, r in pts:
        star(m, x, y, r, 0.24)


def frostraider_throw(A, B):
    # 프로스트 바이트: 가운데에서 돌며 날아가는 서리 도끼 · 도끼를 둘러싼 회전 궤적 (휜 띠 셋 — 끝이 밝음) · 왼쪽 아래에서 날아온 점선 · 아래로 되돌아오는 화살표 (되부름) ·
    # 눈꽃
    spin = mask()
    for a0 in (-40, 80, 200):
        crescent(spin, 16.6, 13.0, 11.6, 3.0, a0, a0 + 92)
    spin_hi = mask()
    for a0 in (-40, 80, 200):
        crescent(spin_hi, 16.6, 13.0, 11.8, 1.0, a0 + 40, a0 + 92)
    trail = mask()
    for i in range(3):
        t0, t1 = 0.05 + i * 0.3, 0.05 + i * 0.3 + 0.15
        x0, y0 = 1.0 + (6.4 - 1.0) * t0, 31.0 + (25.0 - 31.0) * t0
        x1, y1 = 1.0 + (6.4 - 1.0) * t1, 31.0 + (25.0 - 31.0) * t1
        line(trail, [(x0, y0), (x1, y1)], 1.3)
    back = mask()
    pts = [(16.0 + math.cos(math.radians(a)) * 12.4, 20.6 + math.sin(math.radians(a)) * 7.4) for a in range(20, 161, 6)]
    line(back, pts, 0.9)
    ex, ey = pts[-1]
    poly(back, [(ex - 0.4, ey - 2.4), (ex - 2.6, ey + 0.6), (ex + 1.4, ey + 1.4)])
    axe = ice_axe((21.8, 6.4), (11.0, 19.6), A, blade=8.2, side=1)
    sp = mask()
    snowfall(sp, ((28.6, 4.0, 2.0), (5.0, 4.4, 1.6), (27.4, 28.4, 1.4)))
    subject = stack(layer(spin, mix(B, WHITE, 0.25), mix(A, ICE_DEEP, 0.3), WHITE, mix(ICE_DEEP, (0, 0, 0), 0.3), axis=(1, 0)), layer(spin_hi, WHITE, B),
                    layer(trail, mix(A, WHITE, 0.4), A), layer(back, mix(A, WHITE, 0.5), A), *axe, layer(sp, WHITE, B))
    return finish(subject, [glow(lighter(spin, spin_hi), A, 1.8, 1.0), glow(back, A, 1.2, 0.6), glow(sp, B, 1.2, 0.8)], frost_back(A, B))


def frostraider_leap(A, B):
    # 아이스 바운드: 왼쪽 아래에서 솟은 점선 포물선 (서리 바람을 타고 날아감) · 가운데로 내리찍는 서리 도끼 (날이 아래) · 맞은 자리 섬광 · 둘레로 솟은 얼음 가시 · 땅의 얼음 고리
    arc = mask()
    for i in range(6):
        t0, t1 = i / 6 + 0.02, i / 6 + 0.1
        def pt(t):
            return (2.0 + 12.0 * t, 27.0 - 22.0 * math.sin(math.pi * 0.5 * t))
        line(arc, [pt(t0), pt(t1)], 1.0)
    halo = mask()
    pts = [(16.0 + math.cos(math.radians(a)) * 12.6, 26.6 + math.sin(math.radians(a)) * 3.0) for a in range(0, 361, 8)]
    line(halo, pts, 1.0)
    spikes = mask()
    for x, h, w, lean in ((4.0, 8.0, 4.0, -1.4), (9.2, 11.0, 4.4, -0.8), (23.0, 11.6, 4.6, 0.8), (28.2, 8.6, 4.0, 1.4)):
        ice_spike(spikes, x, 28.0, h, w, lean)
    hit = mask()
    star(hit, 15.0, 25.0, 6.4, 0.16)
    axe = ice_axe((15.4, 16.6), (19.8, 1.6), A, blade=8.6, side=1)
    subject = stack(layer(halo, mix(A, WHITE, 0.4), A), layer(arc, mix(B, WHITE, 0.3), A), layer(hit, WHITE, B),
                    layer(spikes, mix(A, ICE_DEEP, 0.35), mix(ICE_DEEP, (0, 0, 0), 0.35), mix(A, WHITE, 0.4), mix(ICE_DEEP, (0, 0, 0), 0.5), axis=(1, 0)), *axe)
    return finish(subject, [glow(lighter(spikes, halo), A, 1.6, 0.9), glow(hit, B, 2.0, 1.0)], frost_back(A, B))


def frostraider_shatter(A, B):
    # 샤터: 가운데 큰 육각 얼음 결정 (왼 면 짙게 · 오른 면 밝게) 에 금이 감 · 오른쪽에서 가로로 후려친 서리 도끼 · 맞은 자리 섬광 · 왼쪽으로 튀는 얼음 조각
    left_f = mask()
    poly(left_f, [(13.0, 4.0), (13.0, 30.0), (7.0, 25.0), (7.0, 9.0)])
    right_f = mask()
    poly(right_f, [(13.0, 4.0), (19.0, 9.0), (19.0, 25.0), (13.0, 30.0)])
    edge = mask()
    line(edge, [(13.0, 4.0), (19.0, 9.0), (19.0, 25.0), (13.0, 30.0), (7.0, 25.0), (7.0, 9.0), (13.0, 4.0)], 0.8)
    line(edge, [(13.0, 4.0), (13.0, 30.0)], 0.6)
    crack = mask()
    line(crack, [(19.0, 15.0), (16.0, 14.0), (14.4, 11.0), (12.0, 10.0)], 0.7)
    line(crack, [(16.0, 14.0), (14.0, 17.4), (10.6, 18.0), (8.4, 21.0)], 0.7)
    line(crack, [(14.0, 17.4), (15.0, 22.0), (13.4, 26.0)], 0.6)
    shards = mask()
    for x, y, r, a in ((3.0, 8.0, 1.8, 20), (2.4, 15.0, 2.2, -30), (3.6, 22.0, 1.6, 60), (5.6, 29.0, 1.4, 10)):
        poly(shards, [(x + math.cos(math.radians(a)) * r, y + math.sin(math.radians(a)) * r),
                      (x + math.cos(math.radians(a + 140)) * r * 0.8, y + math.sin(math.radians(a + 140)) * r * 0.8),
                      (x + math.cos(math.radians(a + 230)) * r, y + math.sin(math.radians(a + 230)) * r)])
    hit = mask()
    star(hit, 19.6, 15.0, 5.6, 0.16)
    cut = mask()
    slash(cut, 31.0, 13.0, 15.0, 17.0, 1.4)
    axe = ice_axe((22.4, 16.6), (30.6, 28.4), A, blade=7.2, side=-1)
    subject = stack(layer(left_f, mix(A, ICE_DEEP, 0.55), mix(ICE_DEEP, (0, 0, 0), 0.25)), layer(right_f, mix(A, WHITE, 0.45), mix(A, ICE_DEEP, 0.2)),
                    layer(edge, WHITE, mix(A, WHITE, 0.5)), layer(crack, WHITE, WHITE), layer(shards, mix(A, WHITE, 0.6), A, WHITE, ICE_DEEP),
                    layer(cut, WHITE, mix(A, WHITE, 0.4)), *axe, layer(hit, WHITE, B))
    return finish(subject, [glow(lighter(edge, crack), A, 1.6, 0.9), glow(hit, B, 2.0, 1.0), glow(shards, A, 1.0, 0.6)], frost_back(A, B))


def frostraider_jotunn(A, B):
    # 요툰 그립: 뒤에 크게 솟은 서리 거인의 도끼 환영 (옅게 · 크게) 과 같은 꼴로 앞에 든 서리 도끼 (또렷하게) · 발밑 얼음 고리 둘 · 거인의 숨 (눈꽃)
    halo = mask()
    for r, w in ((12.6, 1.0), (8.6, 0.7)):
        pts = [(16.0 + math.cos(math.radians(a)) * r, 27.0 + math.sin(math.radians(a)) * r * 0.24) for a in range(0, 361, 8)]
        line(halo, pts, w)
    ghost = ice_axe((20.6, 6.6), (3.0, 30.0), A, blade=12.0, side=1, ghost=0.55)
    axe = ice_axe((25.4, 15.4), (17.0, 27.6), A, blade=6.6, side=1)
    sp = mask()
    snowfall(sp, ((5.0, 5.0, 1.8), (29.0, 7.0, 1.6), (12.0, 13.0, 1.0)))
    gm = mask()
    for mm in ice_axe_masks((20.6, 6.6), (3.0, 30.0), 12.0, 1):
        gm = lighter(gm, mm)
    subject = stack(*ghost, layer(halo, mix(A, WHITE, 0.4), A), *axe, layer(sp, WHITE, B))
    return finish(subject, [glow(gm, A, 2.6, 0.7), glow(halo, A, 1.4, 0.8), glow(sp, B, 1.2, 0.8)], frost_back(A, B))


def frostraider_ult(A, B):
    # 핌불윈터: 하늘에서 거꾸로 내리꽂히는 거대한 빙하 도끼 (날이 아래 — 가운데 위) · 아래 솟아 가둔 빙하 (얼음 기둥 다섯) · 비스듬히 내리는 눈보라 줄 · 맞은 자리 섬광
    storm = mask()
    for x, y in ((3.0, 3.0), (8.0, 9.0), (26.0, 2.0), (29.0, 10.0), (4.0, 15.0), (27.0, 17.0)):
        line(storm, [(x, y), (x - 2.2, y + 3.4)], 0.6)
    glacier = mask()
    for x, h, w, lean in ((3.4, 9.0, 5.0, -1.2), (8.0, 6.6, 4.6, -0.6), (24.0, 7.0, 4.6, 0.6), (28.6, 9.6, 5.0, 1.2)):
        ice_spike(glacier, x, 31.0, h, w, lean)
    hit = mask()
    star(hit, 16.0, 26.0, 7.0, 0.14)
    axe = ice_axe((16.6, 19.6), (21.0, 0.4), A, blade=10.6, side=1)
    subject = stack(layer(storm, mix(B, WHITE, 0.3), A), layer(hit, WHITE, B),
                    layer(glacier, mix(A, ICE_DEEP, 0.35), mix(ICE_DEEP, (0, 0, 0), 0.35), mix(A, WHITE, 0.4), mix(ICE_DEEP, (0, 0, 0), 0.5), axis=(1, 0)), *axe)
    return finish(subject, [glow(glacier, A, 1.8, 0.9), glow(hit, B, 2.4, 1.0), glow(storm, B, 1.0, 0.5)], frost_back(A, B))


# ------------------------------------------------------------ 아케인 블레이드 (빛: 보라 → 청록 — 짙은 남보라 밤 바탕, 2026-11-05 룬 스미스 대신)

RUNE_NIGHT = (10, 6, 30)


def arcane_back(A, B):
    return backdrop(mix(A, RUNE_NIGHT, 0.84), mix(A, (40, 14, 84), 0.45))


def glyph(m, k, cx, cy, w, h, lw, ang=0.0):
    """룬 글자 k (job_fx_art_v2.GLYPHS — 게임의 rfx_jglyph 와 같은 꼴): (cx, cy) 가운데 · 폭 w · 높이 h · 굵기 lw · ang 도 돌림"""
    ca, sa = math.cos(math.radians(ang)), math.sin(math.radians(ang))

    def xf(x, y):
        dx, dy = (x - 0.5) * w, (y - 0.5) * h
        return (cx + dx * ca - dy * sa, cy + dx * sa + dy * ca)

    for st in GLYPHS[k % len(GLYPHS)]:
        if isinstance(st, tuple) and st and st[0] == "d":
            x, y = xf(st[1], st[2])
            disc(m, x, y, lw * 0.75)
        else:
            line(m, [xf(x, y) for x, y in st], lw)
    return m


def oval(m, cx, cy, rx, ry, w):
    """납작한 고리 (땅의 룬 원)"""
    d = ImageDraw.Draw(m)
    d.ellipse([(cx - rx) * SS, (cy - ry) * SS, (cx + rx) * SS, (cy + ry) * SS], fill=255)
    d.ellipse([(cx - rx + w) * SS, (cy - ry + w * 0.6) * SS, (cx + rx - w) * SS, (cy + ry - w * 0.6) * SS], fill=0)
    return m


def rune_sword(tip, end, A, B, blade=3.0, guard=7.0):
    """마력 칼: 흰 보랏빛 날 · 청록 코등이 (아케인 블레이드)"""
    return sword_layers(tip, end, blade=blade, guard=guard, blade_cols=(WHITE, mix(A, WHITE, 0.55), WHITE, mix(A, (0, 0, 0), 0.35)),
                        guard_cols=(mix(B, WHITE, 0.4), B, WHITE, mix(B, (0, 0, 0), 0.45)))


def tapered(m, pts, w0, w1):
    """가운데 줄 pts 를 따라 굵기 w0 → w1 로 가늘어지는 띠 (검기 · 빛줄기)"""
    n = len(pts)
    left, right = [], []
    for i, (x, y) in enumerate(pts):
        a, b = pts[max(0, i - 1)], pts[min(n - 1, i + 1)]
        tx, ty = b[0] - a[0], b[1] - a[1]
        L = math.hypot(tx, ty) or 1.0
        nx, ny = -ty / L, tx / L
        w = (w0 + (w1 - w0) * i / max(1, n - 1)) / 2
        left.append((x + nx * w, y + ny * w))
        right.append((x - nx * w, y - ny * w))
    poly(m, left + right[::-1])
    return m


def wave_layers(m_outer, m_edge, A, B, fade=0.0):
    """큰 검기 (게임의 rfx_jwave 와 같은 꼴): 넓은 보랏빛 몸 · 흰 날 (청록 테)"""
    def f(c):
        return mix(c, RUNE_NIGHT, fade)
    return [layer(m_outer, f(mix(A, WHITE, 0.35)), f(A), None, f(mix(A, (0, 0, 0), 0.35))), layer(m_edge, f(WHITE), f(mix(B, WHITE, 0.3)))]


def arcaneblade_crescent(A, B):
    # 크레센트 엣지: 위를 가로지르는 거대한 초승달 검기 (흰 날) · 그 뒤 옅게 선 세로 검기 (둘째) · 왼쪽 아래에서 휘두른 칼 · 검기 앞 끝의 반짝임 · 바람 줄
    back = mask()
    crescent(back, 13.0, 16.0, 12.6, 3.4, -58, 58)
    big = mask()
    crescent(big, 16.0, 30.0, 21.0, 6.4, 222, 318)
    edge = mask()
    crescent(edge, 16.0, 30.0, 21.0, 1.6, 226, 314)
    sw = rune_sword((14.6, 19.4), (3.0, 29.6), A, B, blade=3.0, guard=6.6)
    wind = mask()
    for (x0, y0), (x1, y1) in (((3.0, 16.0), (8.0, 13.0)), ((24.0, 13.0), (29.4, 16.4)), ((19.0, 20.6), (24.6, 21.8))):
        line(wind, [(x0, y0), (x1, y1)], 0.5)
    flash = mask()
    star(flash, 28.6, 14.6, 3.2, 0.2, 10)
    subject = stack(*wave_layers(back, mask(), A, B, fade=0.5), layer(wind, mix(A, WHITE, 0.3), mix(A, RUNE_NIGHT, 0.4)), *wave_layers(big, edge, A, B), *sw,
                    layer(flash, WHITE, B))
    return finish(subject, [glow(lighter(big, flash), A, 1.8, 1.0), glow(edge, B, 1.0, 0.7)], arcane_back(A, B))


def arcaneblade_cross(A, B):
    # 팬텀 크로스: 가운데를 가르는 거대한 X 검기 (두 획 — 흰 날) · 가운데 번쩍임 · 왼쪽 아래에서 꿰뚫고 온 잔상 (갈매기 셋 — 앞이 밝음) · 둘레 룬 고리
    xa = mask()
    tapered(xa, [(4.0, 4.0), (16.0, 16.0), (28.0, 28.0)], 1.0, 1.0)
    tapered(xa, [(28.0, 4.0), (16.0, 16.0), (4.0, 28.0)], 1.0, 1.0)
    xb = mask()
    for (x0, y0), (x1, y1) in (((4.6, 4.6), (27.4, 27.4)), ((27.4, 4.6), (4.6, 27.4))):
        slash(xb, x0, y0, x1, y1, 2.8)
    rring = mask()
    ring(rring, 16.0, 16.0, 9.6, 0.8)
    chev = []
    for i, (x, y) in enumerate(((3.0, 24.0), (6.6, 20.4), (10.2, 16.8))):
        m = mask()
        poly(m, [(x, y + 3.6), (x + 3.4, y + 0.2), (x + 6.8, y + 3.6), (x + 3.4, y + 1.8)])
        chev.append((m, 0.62 - 0.3 * i))
    flash = mask()
    star(flash, 16.0, 16.0, 5.0, 0.2, 45)
    layers_ = [layer(rring, mix(A, WHITE, 0.3), A, None, mix(A, (0, 0, 0), 0.4))]
    for m, fade in chev:
        layers_.append(layer(m, mix(WHITE, RUNE_NIGHT, fade), mix(A, RUNE_NIGHT, fade), None, mix(A, (0, 0, 0), 0.4)))
    subject = stack(*layers_, layer(xb, mix(A, WHITE, 0.35), A, None, mix(A, (0, 0, 0), 0.35)), layer(xa, WHITE, mix(B, WHITE, 0.3)), layer(flash, WHITE, B))
    return finish(subject, [glow(lighter(xb, flash), A, 1.8, 1.0), glow(xa, B, 1.0, 0.7)], arcane_back(A, B))


def arcaneblade_tempest(A, B):
    # 아케인 템페스트: 하늘로 세운 칼 둘레를 휘감아 오르는 초승달 검기 셋 (아래가 크고 위가 작음 — 회오리) · 발밑 룬 고리 · 칼끝의 반짝임
    gnd = mask()
    oval(gnd, 16.0, 27.4, 12.6, 3.4, 1.0)
    swirl = mask()
    ribbon(swirl, 16.0, 21.6, 13.6, 4.6, 20, 200, 2.6, 0.4)
    ribbon(swirl, 16.0, 13.6, 9.6, 3.4, 200, 380, 2.0, 0.3)
    ribbon(swirl, 16.0, 7.4, 6.0, 2.2, 20, 200, 1.4, 0.3)
    back = mask()
    ribbon(back, 16.0, 21.6, 13.6, 4.6, 200, 340, 0.4, 1.0)
    ribbon(back, 16.0, 13.6, 9.6, 3.4, 20, 160, 0.3, 0.8)
    sw = rune_sword((16.0, 2.4), (16.0, 26.0), A, B, blade=3.0, guard=7.0)
    flash = mask()
    star(flash, 16.0, 3.0, 3.4, 0.2, 0)
    subject = stack(layer(gnd, mix(A, WHITE, 0.3), A, None, mix(A, (0, 0, 0), 0.4)), layer(back, mix(A, WHITE, 0.2), mix(A, RUNE_NIGHT, 0.45)), *sw,
                    layer(swirl, WHITE, A, WHITE, mix(A, (0, 0, 0), 0.3)), layer(flash, WHITE, B))
    return finish(subject, [glow(lighter(swirl, flash), A, 1.8, 1.0), glow(gnd, A, 1.2, 0.6)], arcane_back(A, B))


def arcaneblade_rift(A, B):
    # 디멘션 슬래시: 비스듬히 가로지르는 차원의 틈 (찢긴 들쭉날쭉한 청록 테 · 끝이 뾰족 — 검은 속의 보라 소용돌이 · 별빛) · 틈을 가르고 양끝 너머로 뻗은 흰 검기 ·
    # 네 귀퉁이에서 틈으로 빨려 드는 빛줄기 (끌어당김 — 2026-11-05 스펠 오버드라이브 대신, 게임의 rfx_jtear 와 같은 꼴)
    import random as _r
    rnd = _r.Random(4117)
    ang = math.radians(-10)
    ca, sa = math.cos(ang), math.sin(ang)

    def rot(x, y):
        dx, dy = x - 16.0, y - 16.0
        return (16.0 + dx * ca - dy * sa, 16.0 + dx * sa + dy * ca)

    top, bot = [], []
    n = 16
    for i in range(n + 1):
        x = 2.0 + 28.0 * i / n
        u = abs(x - 16.0) / 14.0
        env = max(0.0, 1 - u ** 2.0) ** 0.85
        jt = 0.7 + rnd.random() * 0.5
        jb = 0.7 + rnd.random() * 0.5
        top.append(rot(x + rnd.uniform(-0.5, 0.5), 16.0 - 5.0 * env * jt))
        bot.append(rot(x + rnd.uniform(-0.5, 0.5), 16.0 + 4.6 * env * jb))
    tear = mask()
    poly(tear, top + bot[::-1])
    edge = mask()
    line(edge, top, 1.1)
    line(edge, bot, 1.1)
    swirl = mask()
    ribbon(swirl, 16.0, 16.0, 7.6, 2.2, 170, 370, 0.8, 0.15)
    ribbon(swirl, 16.0, 16.0, 3.8, 1.2, -10, 190, 0.6, 0.1)
    swirl = ImageChops.multiply(swirl, tear)
    stars = mask()
    for x, y, r in ((9.6, 16.8, 0.6), (22.0, 14.8, 0.7), (12.6, 18.0, 0.5), (24.4, 13.2, 0.5)):
        disc(stars, x, y, r)
    cut = mask()
    p0, p1 = rot(-0.6, 16.0), rot(32.6, 16.0)
    slash(cut, p0[0], p0[1], p1[0], p1[1], 1.8)
    pulls = mask()
    for x0, y0 in ((2.0, 3.0), (30.0, 4.0), (3.0, 29.0), (29.6, 28.0)):
        x1, y1 = x0 + (16.0 - x0) * 0.42, y0 + (16.0 - y0) * 0.42
        tapered(pulls, [(x0, y0), (x1, y1)], 0.4, 1.6)
        dx, dy = x1 - x0, y1 - y0
        L = math.hypot(dx, dy)
        ux, uy = dx / L, dy / L
        px, py = -uy, ux
        poly(pulls, [(x1 + ux * 2.2, y1 + uy * 2.2), (x1 + px * 1.6, y1 + py * 1.6), (x1 - px * 1.6, y1 - py * 1.6)])
    dark = mix(A, (0, 0, 0), 0.4)
    subject = stack(layer(pulls, mix(A, WHITE, 0.45), A, WHITE, dark), layer(tear, (16, 6, 36), (4, 2, 10)), layer(swirl, mix(A, WHITE, 0.25), A),
                    layer(stars, WHITE, mix(B, WHITE, 0.5)), layer(edge, mix(B, WHITE, 0.55), B), layer(cut, WHITE, mix(B, WHITE, 0.6)))
    return finish(subject, [glow(lighter(edge, cut), B, 1.8, 1.0), glow(lighter(tear, pulls), A, 2.0, 0.8)], arcane_back(A, B))


def arcaneblade_ult(A, B):
    # 월드 클리버: 하늘에서 내리꽂힌 거대한 마력 대검 (넓은 날 · 넓은 코등이 — 칼끝이 땅에) · 칼끝에서 좌우로 갈라진 땅 · 갈라진 땅을 따라 솟구치는 세로 검기 둘 · 칼끝 번쩍임
    gnd = ground(24.6)
    crack = mask()
    tapered(crack, [(16.0, 25.0), (11.0, 26.6), (6.4, 26.0), (1.2, 27.6)], 2.0, 0.6)
    tapered(crack, [(16.0, 25.0), (21.0, 26.4), (25.6, 25.8), (30.8, 27.2)], 2.0, 0.6)
    pillars = mask()
    crescent(pillars, 0.6, 17.0, 8.6, 2.6, -62, 62)
    crescent(pillars, 31.4, 17.0, 8.6, 2.6, 118, 242)
    sw = rune_sword((16.0, 25.2), (16.0, -1.0), A, B, blade=6.4, guard=12.6)
    flash = mask()
    star(flash, 16.0, 25.0, 5.6, 0.18, 0)
    subject = stack(ground_layer(gnd, A), layer(crack, WHITE, B), layer(pillars, mix(A, WHITE, 0.4), A, WHITE, mix(A, (0, 0, 0), 0.3)), *sw,
                    layer(flash, WHITE, B))
    return finish(subject, [glow(lighter(crack, flash), B, 1.6, 1.0), glow(pillars, A, 1.8, 0.9)], arcane_back(A, B))


# ------------------------------------------------------------ 엘리멘탈 블레이드 (빛: 금빛 → 얼음빛 — 스킬마다 원소 빛 · 짙은 남색 밤 바탕, 2026-11-07 소드 콜러 대신)

EB_NIGHT = (12, 14, 38)
EL_FIRE, EL_FIRE_HI = (255, 107, 26), (255, 230, 140)
EL_WATER, EL_WATER_HI = (46, 128, 255), (179, 235, 255)
EL_VOLT, EL_VOLT_HI = (184, 97, 255), (247, 224, 255)
EL_ICE, EL_ICE_HI = (128, 230, 255), (240, 252, 255)
EL_ROCK, EL_ROCK_HI = (204, 143, 51), (255, 219, 128)
EL_ORDER = ((EL_FIRE, EL_FIRE_HI), (EL_WATER, EL_WATER_HI), (EL_VOLT, EL_VOLT_HI), (EL_ICE, EL_ICE_HI), (EL_ROCK, EL_ROCK_HI))


def eb_back(c):
    """짙은 남색 밤에 그 원소 빛이 가운데서 번짐"""
    return backdrop(mix(c, EB_NIGHT, 0.86), mix(c, EB_NIGHT, 0.5))


def eb_sword(tip, end, A, c, hi, blade=2.6, guard=6.4):
    """원소가 깃든 칼 (날 = 그 원소 빛을 머금은 흰 날 · 코등이 = 직업 금빛)"""
    return sword_layers(tip, end, blade=blade, guard=guard, blade_cols=(mix(hi, WHITE, 0.35), mix(c, hi, 0.35), WHITE, mix(c, (0, 0, 0), 0.4)),
                        guard_cols=(mix(A, WHITE, 0.4), A, WHITE, mix(A, (0, 0, 0), 0.5)), grip_cols=((70, 52, 40), (34, 24, 20), None, None))


def eb_flame(m, x, base, h, w, lean=0.0):
    """불꽃 혀 (밑 너비 w · 높이 h · 끝이 lean 만큼 기욺 — 위로 가늘어지며 살짝 휨)"""
    poly(m, [(x - w / 2, base), (x - w * 0.42 + lean * 0.2, base - h * 0.45), (x - w * 0.12 + lean * 0.7, base - h * 0.82), (x + lean, base - h),
             (x + w * 0.2 + lean * 0.55, base - h * 0.62), (x + w * 0.46 + lean * 0.15, base - h * 0.3), (x + w / 2, base)])


def elementalblade_flare(A, B):
    # 플레어 엣지: 위를 가로지르는 거대한 불꽃 초승달 (흰 날 · 바깥으로 솟는 불꽃 혀) · 아래의 둘째 불꽃 회오리 (옅은 고리) · 왼쪽 아래에서 휘두른 칼 · 앞 끝 불티
    arc = mask()
    crescent(arc, 16.0, 21.0, 13.4, 4.6, 196, 344)
    edge = mask()
    crescent(edge, 16.0, 21.0, 13.4, 1.4, 204, 336)
    tongues = mask()
    for a, hh in ((214, 3.2), (238, 4.4), (262, 5.0), (286, 4.4), (312, 3.4), (332, 2.4)):
        r = math.radians(a)
        x, y = 16.0 + math.cos(r) * 13.0, 21.0 + math.sin(r) * 13.0
        eb_flame(tongues, x, y + 1.0, hh, 2.6, (x - 16.0) * 0.12)
    sw = eb_sword((22.6, 16.4), (4.4, 29.6), A, EL_FIRE, EL_FIRE_HI, blade=3.0, guard=6.4)
    sparks = mask()
    star(sparks, 29.0, 18.6, 2.6, 0.2, 0)
    star(sparks, 3.4, 17.6, 1.8, 0.24, 20)
    for x, y in ((25.0, 25.0), (28.4, 23.0), (20.6, 27.6)):
        disc(sparks, x, y, 0.75)
    subject = stack(layer(tongues, EL_FIRE_HI, EL_FIRE, None, mix(EL_FIRE, (0, 0, 0), 0.35)),
                    layer(arc, mix(EL_FIRE_HI, WHITE, 0.3), EL_FIRE, None, mix(EL_FIRE, (0, 0, 0), 0.4)), layer(edge, WHITE, EL_FIRE_HI), *sw,
                    layer(sparks, WHITE, EL_FIRE_HI))
    return finish(subject, [glow(lighter(arc, tongues), EL_FIRE, 2.0, 1.0), glow(sparks, EL_FIRE, 1.0, 0.8)], eb_back(EL_FIRE))


def elementalblade_surge(A, B):
    # 어스 서지: 왼쪽에서 땅을 긁으며 내달린 칼 (칼끝이 땅) · 지나간 땅의 금빛 갈라짐 · 갈라진 길에서 솟는 바위 가시 셋 (오른쪽이 큼) · 튀는 돌 조각
    gnd = ground(25.0)
    crack = mask()
    zigzag(crack, (5.0, 25.6), (30.0, 25.2), 8, 0.9, 1.2, 2)
    spikes = mask()
    for bx, hh, lean, w in ((13.0, 6.5, -0.6, 4.2), (19.6, 10.0, 0.4, 5.0), (26.4, 14.0, 1.0, 5.8)):
        rock_spike(spikes, bx, 25.4, hh, lean, w)
    seams = mask()
    for x0, y0, x1, y1 in ((19.4, 23.6, 20.2, 17.6), (26.0, 23.6, 27.0, 14.6), (13.0, 23.8, 12.6, 20.4)):
        line(seams, [(x0, y0), (x1, y1)], 0.55)
    chips = mask()
    for x, y, r in ((16.6, 12.6, 0.9), (22.6, 7.4, 1.0), (29.6, 9.0, 0.7), (11.0, 16.6, 0.7)):
        poly(chips, [(x - r, y), (x, y - r * 1.2), (x + r, y - 0.2), (x + r * 0.2, y + r)])
    sw = eb_sword((7.8, 26.0), (2.6, 9.6), A, EL_ROCK, EL_ROCK_HI, blade=2.6, guard=5.8)
    dust = mask()
    for x, y in ((4.0, 23.6), (6.6, 21.8), (9.2, 23.0)):
        disc(dust, x, y, 0.9)
    stone = ((214, 172, 112), (112, 80, 48), mix(EL_ROCK_HI, WHITE, 0.3), (46, 32, 20))
    subject = stack(layer(gnd, (64, 46, 30), (28, 20, 14)), layer(crack, WHITE, EL_ROCK_HI), layer(dust, mix(EL_ROCK, WHITE, 0.2), mix(EL_ROCK, EB_NIGHT, 0.3)),
                    layer(spikes, *stone, axis=(0.7, 0.7)), layer(seams, WHITE, EL_ROCK_HI), layer(chips, *stone), *sw)
    return finish(subject, [glow(lighter(crack, seams), EL_ROCK_HI, 1.8, 1.0), glow(spikes, EL_ROCK, 2.0, 0.7)], eb_back(EL_ROCK))


def elementalblade_bolt(A, B):
    # 볼트 피어스: 왼쪽에서 곧게 찔러 오른쪽 끝까지 뻗은 칼 · 칼날을 감는 번개 · 칼끝의 번쩍임 (꿰뚫음) · 오른쪽 위 하늘에서 칼끝으로 내리꽂히는 번개 · 찌른 바람 줄
    sw = eb_sword((29.6, 17.0), (3.0, 20.4), A, EL_VOLT, EL_VOLT_HI, blade=2.6, guard=6.4)
    coil = mask()
    zigzag(coil, (12.0, 17.0), (28.6, 16.4), 9, 1.6, 0.6, 1)
    strike = mask()
    zigzag(strike, (22.0, 1.0), (28.4, 15.4), 6, 1.8, 1.3, 3)
    zigzag(strike, (25.6, 6.4), (30.6, 9.6), 3, 0.7, 0.6, 0)
    flash = mask()
    star(flash, 29.0, 16.6, 4.6, 0.18, 0)
    wind = mask()
    for y, x0, x1 in ((12.6, 4.0, 11.0), (23.4, 6.0, 12.0)):
        line(wind, [(x0, y), (x1, y)], 0.5)
    subject = stack(layer(wind, mix(EL_VOLT, WHITE, 0.4), mix(EL_VOLT, EB_NIGHT, 0.4)), *sw, layer(coil, WHITE, EL_VOLT_HI),
                    layer(strike, WHITE, EL_VOLT_HI, None, mix(EL_VOLT, (0, 0, 0), 0.3)), layer(flash, WHITE, EL_VOLT_HI))
    return finish(subject, [glow(lighter(coil, strike, flash), EL_VOLT, 2.0, 1.0)], eb_back(EL_VOLT))


def elementalblade_tide(A, B):
    # 프로스트타이드: 가운데 곧게 선 칼 · 칼을 감아 오르는 물결 띠 (왼쪽 · 물빛) 와 서리 띠 (오른쪽 · 얼음빛) · 오른쪽의 눈꽃 · 왼쪽의 물방울
    water = mask()
    ribbon(water, 16.0, 17.0, 8.6, 4.2, 100, 250, 0.4, 1.8)
    ribbon(water, 16.0, 11.0, 6.4, 3.0, 110, 240, 0.3, 1.2)
    frost = mask()
    ribbon(frost, 16.0, 17.0, 8.6, 4.2, -70, 70, 1.8, 0.4)
    ribbon(frost, 16.0, 23.0, 6.8, 3.2, -60, 60, 1.2, 0.3)
    sw = eb_sword((16.0, 2.0), (16.0, 29.6), A, EL_ICE, EL_ICE_HI, blade=2.8, guard=7.0)
    flakes = mask()
    snowfall(flakes, [(27.0, 8.0, 2.0), (28.6, 24.0, 1.5), (24.0, 4.0, 1.2)])
    drops = mask()
    for x, y, r in ((4.6, 10.0, 1.1), (5.6, 23.6, 1.3), (8.4, 4.8, 0.9)):
        drop(drops, x, y, r)
    subject = stack(layer(drops, mix(EL_WATER_HI, WHITE, 0.3), EL_WATER), *sw, layer(water, mix(EL_WATER_HI, WHITE, 0.2), EL_WATER, None, mix(EL_WATER, (0, 0, 0), 0.4)),
                    layer(frost, WHITE, EL_ICE, None, mix(EL_ICE, (0, 0, 0), 0.45)), layer(flakes, WHITE, EL_ICE_HI))
    return finish(subject, [glow(water, EL_WATER, 1.8, 0.9), glow(lighter(frost, flakes), EL_ICE, 1.8, 0.9)], eb_back(mix(EL_WATER, EL_ICE, 0.5)))


def elementalblade_ult(A, B):
    # 엘리멘탈 칼라미티: 위에 둥글게 선 다섯 원소의 칼 (칼끝이 아래 — 불 · 물 · 전기 · 얼음 · 바위) · 가운데로 내리꽂히는 백금빛 대검 · 아래 땅의 원소 고리 · 꽂힌 자리 번쩍임
    swords = []
    for i, (c, hi) in enumerate(EL_ORDER):
        a = math.radians(-90 + (i - 2) * 34)
        cx, cy = 16.0 + math.cos(a) * 12.4, 15.4 + math.sin(a) * 9.6
        swords += eb_sword((cx, cy + 6.0), (cx, cy - 4.6), A, c, hi, blade=2.2, guard=4.2)
    big = sword_layers((16.0, 28.4), (16.0, 5.0), blade=3.6, guard=8.6, blade_cols=(WHITE, mix(A, WHITE, 0.55), WHITE, mix(A, (0, 0, 0), 0.3)),
                       guard_cols=(WHITE, mix(A, WHITE, 0.2), WHITE, mix(A, (0, 0, 0), 0.45)), grip_cols=((96, 72, 44), (48, 34, 22), None, None))
    ringm = mask()
    oval(ringm, 16.0, 27.8, 11.4, 3.0, 1.5)
    flash = mask()
    star(flash, 16.0, 27.4, 5.4, 0.16, 0)
    subject = stack(layer(ringm, mix(A, WHITE, 0.4), A, None, mix(A, (0, 0, 0), 0.4)), *swords, *big, layer(flash, WHITE, mix(A, WHITE, 0.5)))
    return finish(subject, [glow(lighter(ringm, flash), A, 1.8, 1.0)], eb_back(A))


# ------------------------------------------------------------ 아크메이지 (빛: 별빛 파랑 → 금빛 — 밤하늘 자주 바탕)

ARC_NIGHT = (10, 6, 34)


def arcmage_back(A, B):
    return backdrop(mix(A, ARC_NIGHT, 0.86), mix((70, 40, 150), A, 0.35))


def star5(m, cx, cy, r, inner=0.44, rot=0.0):
    """다섯 뿔 별"""
    pts = []
    for i in range(10):
        a = math.radians(rot) - math.pi / 2 + i * math.pi / 5
        rr = r if i % 2 == 0 else r * inner
        pts.append((cx + math.cos(a) * rr, cy + math.sin(a) * rr))
    poly(m, pts)
    return m


def zigzag(m, p0, p1, n, amp, w, seed=0):
    """두 점 사이 번개 (n 마디 · 옆으로 amp 만큼 흔들림)"""
    pts = [p0]
    dx, dy = p1[0] - p0[0], p1[1] - p0[1]
    L = math.hypot(dx, dy) or 1.0
    px, py = -dy / L, dx / L
    for i in range(1, n):
        t = i / n
        k = amp * (1 if (i + seed) % 2 else -1) * (0.6 + 0.4 * math.sin(i * 2.3 + seed))
        pts.append((p0[0] + dx * t + px * k, p0[1] + dy * t + py * k))
    pts.append(p1)
    line(m, pts, w)
    return m


def arcmage_chain(A, B):
    # 스타 체인: 완드 끝 (왼쪽 아래) 에서 나간 별빛 번개가 별 셋 (적) 을 차례로 꺾어 튐 — 마디마다 금빛 별 · 별을 잇는 옅은 금빛 별자리 선
    nodes = [(13.0, 17.0), (24.5, 8.5), (26.5, 22.5)]
    cons = mask()
    line(cons, [nodes[0], nodes[1], nodes[2], nodes[0]], 0.6)
    bolt = mask()
    zigzag(bolt, (6.5, 26.0), nodes[0], 4, 1.6, 1.9, 1)
    zigzag(bolt, nodes[0], nodes[1], 4, 1.4, 1.7, 2)
    zigzag(bolt, nodes[1], nodes[2], 4, 1.4, 1.5, 3)
    core = mask()
    zigzag(core, (6.5, 26.0), nodes[0], 4, 1.6, 0.6, 1)
    zigzag(core, nodes[0], nodes[1], 4, 1.4, 0.6, 2)
    zigzag(core, nodes[1], nodes[2], 4, 1.4, 0.5, 3)
    stars = mask()
    for i, (x, y) in enumerate(nodes):
        star5(stars, x, y, 3.4 - 0.4 * i)
    flash = mask()
    star(flash, nodes[0][0], nodes[0][1], 6.0, 0.16, 0)
    wand = mask()
    line(wand, [(1.5, 31.0), (6.0, 26.5)], 2.0)
    subject = stack(layer(cons, mix(B, WHITE, 0.2), B), layer(bolt, mix(A, WHITE, 0.35), A), layer(core, WHITE, WHITE), layer(wand, mix(A, WHITE, 0.2),
                    mix(A, (0, 0, 0), 0.4)), layer(flash, WHITE, mix(B, WHITE, 0.3)), layer(stars, WHITE, B, WHITE, mix(B, (0, 0, 0), 0.25)))
    return finish(subject, [glow(bolt, A, 1.6, 1.0), glow(stars, B, 1.6, 1.0)], arcmage_back(A, B))


def arcmage_halo(A, B):
    # 헤일로 배리어: 앞으로 날아가는 기운 별빛 고리 (가운데 금빛 별) · 고리가 돌아오는 휜 화살 (나갔다 되돌아옴) · 아래 금빛 방패 테 (보호막)
    shield = mask()
    poly(shield, [(9.0, 19.0), (16.0, 17.0), (23.0, 19.0), (22.0, 26.0), (16.0, 30.5), (10.0, 26.0)])
    shield_in = mask()
    poly(shield_in, [(11.0, 20.4), (16.0, 19.0), (21.0, 20.4), (20.2, 25.4), (16.0, 28.6), (11.8, 25.4)])
    shield_ring = ImageChops.subtract(shield, shield_in)
    path = mask()
    arc_pts = [(16.0 + math.cos(math.radians(a)) * 11.0, 13.0 + math.sin(math.radians(a)) * 7.0) for a in range(200, 341, 10)]
    line(path, arc_pts, 1.2)
    ex, ey = arc_pts[0]
    poly(path, [(ex - 2.6, ey + 0.8), (ex + 1.4, ey - 2.4), (ex + 1.8, ey + 1.8)])
    halo = mask()
    oval(halo, 21.5, 9.0, 7.5, 4.6, 1.6)
    st = mask()
    star5(st, 21.5, 9.0, 3.4)
    sp = mask()
    for x, y in ((4.0, 6.0), (29.0, 18.5), (6.0, 14.5)):
        star(sp, x, y, 1.9, 0.2, 0)
    subject = stack(layer(shield_ring, mix(B, WHITE, 0.3), B, WHITE, mix(B, (0, 0, 0), 0.35)), layer(shield_in, mix(A, (0, 0, 0), 0.4), mix(A, (0, 0, 0), 0.65)),
                    layer(path, mix(A, WHITE, 0.4), A), layer(halo, WHITE, mix(A, WHITE, 0.35), WHITE, mix(A, (0, 0, 0), 0.2)), layer(st, WHITE, B), layer(sp, WHITE, B))
    return finish(subject, [glow(halo, A, 1.8, 1.0), glow(lighter(st, shield_ring), B, 1.4, 0.8)], arcmage_back(A, B))


def arcmage_vortex(A, B):
    # 스타 볼텍스: 두 갈래 나선 팔의 별의 소용돌이 (가운데 밝은 금빛 · 팔을 따라 별) · 바깥에서 빨려 드는 빛 줄 셋
    arms = mask()
    core_line = mask()
    for k in range(2):
        pts = []
        for i in range(40):
            t = i / 39
            r = 1.5 + 12.0 * t
            a = k * math.pi + t * 3.6
            pts.append((16.0 + math.cos(a) * r, 16.0 + math.sin(a) * r * 0.86))
        tapered(arms, pts, 4.2, 1.2)
        line(core_line, pts[:30], 0.6)
    bulge = mask()
    disc(bulge, 16.0, 16.0, 3.4)
    stars = mask()
    for i in range(7):
        a = i * 0.9
        r = 4.5 + i * 1.4
        star(stars, 16.0 + math.cos(a + 0.6) * r, 16.0 + math.sin(a + 0.6) * r * 0.86, 1.6, 0.2, 0)
    pull = mask()
    for (x0, y0, x1, y1) in ((2.0, 4.0, 6.5, 8.0), (30.0, 6.0, 26.0, 9.5), (28.5, 29.0, 24.5, 25.0)):
        line(pull, [(x0, y0), (x1, y1)], 0.9)
    subject = stack(layer(pull, mix(A, WHITE, 0.3), A), layer(arms, mix(A, WHITE, 0.25), mix(A, (60, 20, 120), 0.4)), layer(core_line, mix(B, WHITE, 0.3), B),
                    layer(stars, WHITE, B), layer(bulge, WHITE, B))
    return finish(subject, [glow(arms, A, 1.8, 0.9), glow(lighter(bulge, stars), B, 1.8, 1.0)], arcmage_back(A, B))


def arcmage_orbit(A, B):
    # 셀레스티얼 오빗 (2026-11-07 3판 — 스펠 서지 대신): 가운데 큰 금빛 별 · 그 둘레로 기운 궤도 고리 (뒤쪽 반은 옅게) · 고리 위 금빛 별 넷 · 고리를 떠나 오른쪽 아래로
    # 떨어지는 별똥 하나와 그 끝의 터짐
    back = mask()
    line(back, [(15.0 + math.cos(math.radians(a)) * 12.6, 12.0 + math.sin(math.radians(a)) * 5.4) for a in range(180, 361, 6)], 1.0)
    front = mask()
    line(front, [(15.0 + math.cos(math.radians(a)) * 12.6, 12.0 + math.sin(math.radians(a)) * 5.4) for a in range(0, 181, 6)], 1.3)
    core = mask()
    star5(core, 15.0, 12.0, 5.8)
    shine = mask()
    star(shine, 15.0, 12.0, 9.4, 0.12, 0)
    small = mask()
    for ang in (150, 215, 300, 40):
        x = 15.0 + math.cos(math.radians(ang)) * 12.6
        y = 12.0 + math.sin(math.radians(ang)) * 5.4
        star5(small, x, y, 2.6)
    fall = mask()
    line(fall, [(22.0, 18.6), (24.6, 22.6), (26.6, 26.0)], 1.1)
    star5(fall, 26.8, 26.4, 2.4)
    blast = mask()
    star(blast, 26.8, 26.4, 5.0, 0.16, 20)
    subject = stack(layer(back, mix(A, (20, 10, 60), 0.4), mix(A, (10, 5, 40), 0.6)), layer(shine, WHITE, mix(B, WHITE, 0.3)),
                    layer(core, WHITE, B, WHITE, mix(B, (0, 0, 0), 0.25)), layer(front, mix(A, WHITE, 0.35), A), layer(small, WHITE, B, WHITE, mix(B, (0, 0, 0), 0.2)),
                    layer(fall, mix(B, WHITE, 0.3), B), layer(blast, WHITE, B))
    return finish(subject, [glow(lighter(core, shine), B, 2.0, 1.0), glow(lighter(front, back), A, 1.4, 0.8), glow(lighter(small, blast), B, 1.4, 0.9)],
                  arcmage_back(A, B))


def arcmage_ult(A, B):
    # 콘스텔레이션 (2026-11-07 3판 — 셀레스티얼 이글 대신): 위 하늘의 국자 일곱 별 (금빛 선으로 이어짐 · 그릇이 닫힘) · 별마다 아래로 내리꽂히는 별빛 줄 셋 · 아래 가운데 큰 터짐
    dip = [(4.0, 9.0), (8.6, 6.4), (13.0, 7.6), (17.0, 9.2), (17.6, 14.0), (23.4, 13.6), (23.0, 8.0)]
    lines = mask()
    line(lines, dip, 0.9)
    line(lines, [dip[6], dip[3]], 0.9)
    stars = mask()
    for i, (x, y) in enumerate(dip):
        star5(stars, x, y, 2.2 if i in (0, 6) else 1.8)
    rays = mask()
    for (x, y) in (dip[1], dip[4], dip[6]):
        line(rays, [(x, y + 2.0), (16.0 + (x - 16.0) * 0.25, 26.0)], 0.8)
    blast = mask()
    star(blast, 16.0, 27.0, 7.0, 0.14, 0)
    disc(blast, 16.0, 27.0, 2.0)
    subject = stack(layer(rays, mix(B, WHITE, 0.4), mix(A, B, 0.4)), layer(lines, mix(B, WHITE, 0.3), B), layer(stars, WHITE, B, WHITE, mix(B, (0, 0, 0), 0.2)),
                    layer(blast, WHITE, B))
    return finish(subject, [glow(lighter(stars, lines), B, 1.8, 1.0), glow(rays, A, 1.4, 0.8), glow(blast, B, 2.2, 1.0)], arcmage_back(A, B))


# ------------------------------------------------------------ 네크로맨서 (빛: 독초록 → 뼈색 — 짙은 녹색 안개 바탕)

NECRO_FOG = (4, 18, 10)


def necro_back(A, B):
    return backdrop(mix(A, NECRO_FOG, 0.86), mix((20, 70, 40), A, 0.3))


def skull_mask(cx, cy, s):
    """해골 (머리 · 턱 — 눈 · 코 구멍은 따로 eyes)"""
    m = mask()
    disc(m, cx, cy - 1.2 * s, 5.2 * s)
    poly(m, [(cx - 3.8 * s, cy + 1.0 * s), (cx + 3.8 * s, cy + 1.0 * s), (cx + 2.6 * s, cy + 5.6 * s), (cx - 2.6 * s, cy + 5.6 * s)])
    eyes = mask()
    disc(eyes, cx - 2.0 * s, cy, 1.4 * s)
    disc(eyes, cx + 2.0 * s, cy, 1.4 * s)
    poly(eyes, [(cx, cy + 1.6 * s), (cx - 0.8 * s, cy + 3.0 * s), (cx + 0.8 * s, cy + 3.0 * s)])
    return ImageChops.subtract(m, eyes), eyes


def bone_layers(m, B):
    return layer(m, mix(B, WHITE, 0.5), mix(B, (60, 50, 30), 0.35), WHITE, mix(B, (0, 0, 0), 0.45))


def tombstone(m, cx, base, w, h):
    """아치 묘비 (아래 base · 너비 w · 높이 h)"""
    poly(m, [(cx - w / 2, base), (cx - w / 2, base - h + w / 2), (cx + w / 2, base - h + w / 2), (cx + w / 2, base)])
    disc(m, cx, base - h + w / 2, w / 2)
    return m


def flame(m, cx, base, h, w):
    poly(m, [(cx - w / 2, base), (cx - w * 0.15, base - h * 0.6), (cx, base - h), (cx + w * 0.2, base - h * 0.55), (cx + w / 2, base)])
    return m


def necromancer_call(A, B):
    # 그레이브 콜: 위에서 내리꽂히는 거대한 뼈 창 (창끝이 아래 — 등뼈 자루 · 이빨 날) · 꽂힌 자리의 녹색 혼불 기둥 · 갈라진 땅 · 그 위 비명 해골
    shaft = mask()
    for i in range(6):
        t = i / 6
        disc(shaft, 23.0 - 6.0 * t, 1.5 + 13.5 * t, 1.6)
    blade = mask()
    poly(blade, [(17.0, 15.0), (19.5, 16.0), (17.6, 21.0), (16.0, 26.0), (15.0, 21.0), (14.2, 17.5)])
    hooks = mask()
    line(hooks, [(18.8, 14.5), (21.5, 16.0), (22.5, 18.8)], 0.9)
    line(hooks, [(15.0, 14.0), (12.4, 15.0), (11.2, 17.5)], 0.9)
    pillar = mask()
    flame(pillar, 16.0, 30.5, 13.0, 9.0)
    ground = mask()
    line(ground, [(2.0, 30.0), (30.0, 30.0)], 1.4)
    crack = mask()
    for pts in (((16.0, 30.0), (10.0, 31.4), (5.0, 30.6)), ((16.0, 30.0), (22.0, 31.5), (27.0, 30.6))):
        line(crack, list(pts), 0.8)
    sk, eyes = skull_mask(7.0, 9.0, 0.6)
    subject = stack(layer(pillar, mix(A, WHITE, 0.45), A, WHITE, None), layer(ground, mix(A, (0, 0, 0), 0.3), mix(A, (0, 0, 0), 0.6)), layer(crack, A, A),
                    bone_layers(shaft, B), bone_layers(hooks, B), bone_layers(blade, B), bone_layers(sk, B), layer(eyes, A, A))
    return finish(subject, [glow(pillar, A, 2.0, 1.0), glow(lighter(shaft, blade), A, 1.4, 0.7), glow(eyes, A, 1.0, 1.0)], necro_back(A, B))


def necromancer_yard(A, B):
    # 그레이브야드: 둥글게 둘러 솟은 묘비 다섯 (뒤 셋은 작게) · 묘비 꼭대기의 녹색 혼불 · 가운데 땅의 녹색 고리 · 가운데 갇힌 적의 눈 둘
    ringm = mask()
    oval(ringm, 16.0, 23.0, 13.0, 5.6, 1.2)
    back = mask()
    for (x, y, w, h) in ((8.0, 20.0, 4.6, 7.0), (16.0, 18.5, 4.8, 7.6), (24.0, 20.0, 4.6, 7.0)):
        tombstone(back, x, y, w, h)
    front = mask()
    for (x, y, w, h) in ((4.5, 28.0, 6.0, 10.0), (27.5, 28.0, 6.0, 10.0)):
        tombstone(front, x, y, w, h)
    flames = mask()
    for (x, y, h) in ((8.0, 11.6, 3.4), (16.0, 9.4, 4.0), (24.0, 11.6, 3.4), (4.5, 16.4, 4.2), (27.5, 16.4, 4.2)):
        flame(flames, x, y, h, 2.4)
    crosses = mask()
    for (x, y, k) in ((8.0, 16.5, 0.7), (16.0, 14.8, 0.75), (24.0, 16.5, 0.7), (4.5, 22.5, 1.0), (27.5, 22.5, 1.0)):
        line(crosses, [(x, y - 2.0 * k), (x, y + 2.4 * k)], 0.8 * k)
        line(crosses, [(x - 1.4 * k, y - 0.6 * k), (x + 1.4 * k, y - 0.6 * k)], 0.8 * k)
    eyes = mask()
    disc(eyes, 14.2, 24.0, 1.1)
    disc(eyes, 17.8, 24.0, 1.1)
    subject = stack(layer(ringm, mix(A, WHITE, 0.3), A), layer(flames, mix(A, WHITE, 0.45), A), bone_layers(back, mix(B, (0, 0, 0), 0.15)), bone_layers(front, B),
                    layer(crosses, mix(A, (0, 0, 0), 0.35), mix(A, (0, 0, 0), 0.6)), layer(eyes, (255, 80, 60), (200, 40, 30)))
    return finish(subject, [glow(lighter(ringm, flames), A, 1.8, 1.0)], necro_back(A, B))


def necromancer_mist(A, B):
    # 소울 미스트: 날아가는 혼령 구슬 (해골 얼굴 · 녹색 꼬리) → 아래 넓게 퍼진 녹색 안개 · 안개 위 표식 (녹색 해골 테)
    fog = mask()
    for (x, y, r) in ((6.0, 25.5, 4.6), (12.5, 27.0, 5.2), (20.0, 26.5, 5.4), (26.5, 25.0, 4.4), (16.0, 23.0, 4.6)):
        disc(fog, x, y, r)
    tail = mask()
    tapered(tail, [(3.0, 4.0), (8.0, 6.5), (13.0, 9.5)], 1.0, 6.0)
    orb = mask()
    disc(orb, 16.0, 11.5, 5.4)
    sk, eyes = skull_mask(16.0, 11.6, 0.62)
    mark = mask()
    ring(mark, 23.5, 19.0, 3.6, 0.9)
    wisps = mask()
    for (x0, y0, x1, y1) in ((8.0, 21.0, 6.0, 16.0), (24.0, 21.5, 27.0, 15.0)):
        line(wisps, [(x0, y0), ((x0 + x1) / 2 + 1.5, (y0 + y1) / 2), (x1, y1)], 1.0)
    subject = stack(layer(fog, mix(A, (0, 0, 0), 0.1), mix(A, (0, 0, 0), 0.55)), layer(wisps, mix(A, WHITE, 0.35), A), layer(tail, mix(A, WHITE, 0.2), A),
                    layer(orb, mix(A, WHITE, 0.5), A), bone_layers(sk, B), layer(eyes, A, mix(A, (0, 0, 0), 0.3)), layer(mark, mix(A, WHITE, 0.5), A))
    return finish(subject, [glow(lighter(orb, tail), A, 2.0, 1.0), glow(fog, A, 1.4, 0.6), glow(mark, A, 1.2, 0.9)], necro_back(A, B))


def necromancer_blight(A, B):
    # 블라이트: 발밑에 넓게 썩어 든 땅 (녹색 고리 · 사방으로 갈라진 금) · 가장자리에서 솟는 혼불 셋 · 가운데 시든 해골 · 떨어지는 독 방울
    rot = mask()
    ImageDraw.Draw(rot).ellipse([2.0 * SS, 17.0 * SS, 30.0 * SS, 31.0 * SS], fill=255)
    ringm = mask()
    oval(ringm, 16.0, 24.0, 14.0, 7.0, 1.3)
    cracks = mask()
    for a in range(0, 360, 45):
        r = math.radians(a)
        line(cracks, [(16.0, 24.0), (16.0 + math.cos(r) * 7.0, 24.0 + math.sin(r) * 3.5), (16.0 + math.cos(r + 0.25) * 12.0, 24.0 + math.sin(r + 0.25) * 6.0)], 0.7)
    flames = mask()
    for (x, y, h) in ((5.0, 24.0, 9.0), (27.0, 24.0, 9.0), (16.0, 19.0, 12.0)):
        flame(flames, x, y, h, 4.2)
    sk, eyes = skull_mask(16.0, 25.0, 0.5)
    drops = mask()
    for (x, y) in ((9.0, 8.0), (23.0, 6.5), (12.5, 3.5)):
        poly(drops, [(x, y - 2.0), (x + 1.2, y + 0.6), (x, y + 1.6), (x - 1.2, y + 0.6)])
    subject = stack(layer(rot, mix(A, (0, 0, 0), 0.45), mix(A, (0, 0, 0), 0.75)), layer(cracks, mix(A, WHITE, 0.2), A), layer(ringm, mix(A, WHITE, 0.35), A),
                    layer(flames, mix(A, WHITE, 0.45), A), bone_layers(sk, B), layer(eyes, A, A), layer(drops, mix(A, WHITE, 0.4), A))
    return finish(subject, [glow(lighter(flames, ringm), A, 1.8, 1.0), glow(cracks, A, 1.0, 0.7)], necro_back(A, B))


def necromancer_ult(A, B):
    # 팬텀 갤리온: 안개 위 망자의 배 옆모습 (휜 뱃머리 해골 · 찢긴 돛의 해골 무늬 · 방패) · 배에서 뛰어내리는 거대한 선장 (뿔 투구 · 도끼) · 배 밑 녹색 혼불
    fog = mask()
    for (x, y, r) in ((5.0, 27.0, 4.6), (12.0, 28.5, 5.0), (20.0, 28.0, 5.0), (27.0, 27.0, 4.6)):
        disc(fog, x, y, r)
    hull = mask()
    poly(hull, [(2.0, 20.5), (22.0, 20.5), (19.5, 25.5), (5.0, 25.5)])
    prow = mask()
    line(prow, [(21.0, 21.0), (23.0, 16.5), (22.5, 12.5)], 1.5)
    line(prow, [(3.0, 21.0), (1.0, 17.0), (2.0, 14.0)], 1.3)
    mast = mask()
    line(mast, [(11.5, 20.5), (11.5, 4.0)], 1.0)
    sail = mask()
    poly(sail, [(5.5, 6.0), (17.5, 6.0), (16.5, 16.0), (14.0, 14.4), (12.0, 16.6), (9.5, 14.4), (6.5, 16.0)])
    emb, emb_eyes = skull_mask(11.5, 10.0, 0.45)
    shields = mask()
    for x in (6.0, 10.0, 14.0, 18.0):
        disc(shields, x, 21.8, 1.2)
    # 선장: 오른쪽 위에서 뛰어내리는 큰 해골 (뿔 투구) · 든 도끼
    cap, cap_eyes = skull_mask(26.0, 7.5, 0.72)
    horns = mask()
    line(horns, [(22.6, 5.0), (21.0, 2.0), (21.6, 0.8)], 1.0)
    line(horns, [(29.4, 5.0), (31.0, 2.0), (30.4, 0.8)], 1.0)
    axe = mask()
    line(axe, [(28.0, 12.0), (30.5, 19.0)], 1.0)
    poly(axe, [(29.0, 17.0), (31.8, 15.5), (31.8, 21.5), (30.0, 21.0)])
    flames = mask()
    for (x, h) in ((5.0, 6.0), (10.0, 7.5), (16.0, 7.5), (21.0, 5.5)):
        flame(flames, x, 31.0, h, 3.2)
    subject = stack(layer(flames, mix(A, WHITE, 0.4), A), layer(sail, mix(A, (0, 0, 0), 0.5), mix(A, (0, 0, 0), 0.75), mix(A, (0, 0, 0), 0.3), None),
                    layer(emb, mix(A, WHITE, 0.2), A), layer(emb_eyes, mix(A, (0, 0, 0), 0.6), mix(A, (0, 0, 0), 0.7)),
                    layer(mast, mix(B, (0, 0, 0), 0.3), mix(B, (0, 0, 0), 0.6)), bone_layers(hull, B), bone_layers(prow, B),
                    layer(shields, A, mix(A, (0, 0, 0), 0.3)), bone_layers(horns, B), bone_layers(cap, B), layer(cap_eyes, A, A),
                    layer(axe, mix(B, (0, 0, 0), 0.15), mix(B, (0, 0, 0), 0.5)), layer(fog, mix(A, (0, 0, 0), 0.35), mix(A, (0, 0, 0), 0.7)))
    return finish(subject, [glow(flames, A, 2.0, 1.0), glow(lighter(emb, cap_eyes), A, 1.2, 1.0), glow(hull, A, 1.2, 0.5)], necro_back(A, B))


# ------------------------------------------------------------ 스나이퍼 (빛: 밝은 연두 → 금빛 흰 섬광 — 짙은 숲 바탕)

SNIPE_WOOD = (4, 18, 6)


def sniper_back(A, B):
    return backdrop(mix(A, SNIPE_WOOD, 0.86), mix((40, 90, 24), A, 0.35))


def sn_arrow(tip, ang, L, head=3.2, w=1.4, fletch=True):
    """빛의 화살 (tip = 촉 끝 · ang = 촉이 향한 쪽, 도): 살대 · 촉 · 깃 마스크"""
    a = math.radians(ang)
    ux, uy = math.cos(a), math.sin(a)
    px, py = -uy, ux
    tx, ty = tip
    shaft = mask()
    line(shaft, [(tx - ux * head * 0.8, ty - uy * head * 0.8), (tx - ux * L, ty - uy * L)], w)
    hd = mask()
    poly(hd, [(tx, ty), (tx - ux * head + px * head * 0.62, ty - uy * head + py * head * 0.62), (tx - ux * head * 0.68, ty - uy * head * 0.68),
              (tx - ux * head - px * head * 0.62, ty - uy * head - py * head * 0.62)])
    fl = mask()
    if fletch:
        for d in (0.0, 1.9):
            bx, by = tx - ux * (L - 1.4 - d), ty - uy * (L - 1.4 - d)
            line(fl, [(bx, by), (bx - ux * 2.6 + px * 2.1, by - uy * 2.6 + py * 2.1)], 1.0)
            line(fl, [(bx, by), (bx - ux * 2.6 - px * 2.1, by - uy * 2.6 - py * 2.1)], 1.0)
    return shaft, hd, fl


def sn_arrow_layers(A, B, shaft, hd, fl):
    return [layer(shaft, mix(A, WHITE, 0.55), A), layer(fl, WHITE, A), layer(hd, WHITE, B, WHITE, mix(B, (0, 0, 0), 0.35))]


def reticle4(m, cx, cy, r, w, gap=14):
    """네 토막 과녁 테 (토막 사이 gap 도)"""
    for q in range(4):
        a0, a1 = q * 90 + gap, (q + 1) * 90 - gap
        pts = [(cx + math.cos(math.radians(t)) * r, cy + math.sin(math.radians(t)) * r) for t in range(a0, a1 + 1, 6)]
        line(m, pts, w)
    return m


def big_arrow(tip, ang, L, hw=4.6, sw=2.0):
    """넓은 잎 촉 큰 화살 (tip · ang 도 · 길이 L): 살대 · 촉 · 깃 마스크"""
    a = math.radians(ang)
    ux, uy = math.cos(a), math.sin(a)
    px, py = -uy, ux

    def at(s, o=0.0):
        return (tip[0] - ux * s + px * o, tip[1] - uy * s + py * o)
    shaft = mask()
    line(shaft, [at(hw * 1.6), at(L)], sw)
    head = mask()
    poly(head, [at(0), at(hw, hw), at(hw * 2.0, hw * 1.05), at(hw * 2.2, hw * 0.4), at(hw * 1.8, 0), at(hw * 2.2, -hw * 0.4), at(hw * 2.0, -hw * 1.05), at(hw, -hw)])
    fl = mask()
    for d0 in (0.0, 2.6):
        line(fl, [at(L - 2.5 - d0), at(L + 0.5 - d0, 3.4)], 1.1)
        line(fl, [at(L - 2.5 - d0), at(L + 0.5 - d0, -3.4)], 1.1)
    return shaft, head, fl


def sniper_heart(A, B):
    # 하트시커: 왼쪽 아래 끝까지 당긴 활 (휜 활대 · 당겨진 시위) 에 걸린 큰 화살이 오른쪽 위 과녁 (네 토막 테) 을 겨눔 · 촉 끝 흰 섬광 · 과녁 가운데 금빛 점
    bow = mask()
    crescent(bow, 13.0, 19.0, 11.0, 2.2, 135, 315)
    string = mask()
    line(string, [(5.2, 11.2), (9.0, 23.0), (20.8, 26.8)], 0.8)
    arr = big_arrow((26.5, 5.5), -45, 24.0, 4.0, 1.9)
    tgt = mask()
    reticle4(tgt, 25.0, 7.0, 5.6, 1.2)
    dot = mask()
    disc(dot, 25.0, 7.0, 1.3)
    sp = mask()
    star(sp, 26.8, 5.2, 4.0, 0.2, 10)
    subject = stack(layer(tgt, WHITE, B, WHITE, mix(B, (0, 0, 0), 0.3)), layer(bow, mix(A, WHITE, 0.4), mix(A, (0, 0, 0), 0.35), WHITE, None),
                    layer(string, WHITE, mix(A, WHITE, 0.5)), layer(arr[0], WHITE, mix(B, WHITE, 0.3)), layer(arr[2], WHITE, A),
                    layer(arr[1], WHITE, B, WHITE, mix(B, (0, 0, 0), 0.3)), layer(dot, WHITE, B), layer(sp, WHITE, B))
    return finish(subject, [glow(lighter(arr[0], arr[1]), B, 1.8, 1.0), glow(bow, A, 1.4, 0.8), glow(tgt, B, 1.2, 0.7)], sniper_back(A, B))


def sniper_snare(A, B):
    # 스네어 샷: 오른쪽 위로 펼쳐지는 사각 그물 (팔각 테 · 그물코 · 매듭 · 추) 을 끄는 화살 · 왼쪽 아래 뒤로 물러나는 바람 줄 셋
    net = mask()
    cx, cy, R = 20.5, 11.5, 9.0
    rim = []
    for k in range(8):
        a = math.radians(22.5 + k * 45)
        rim.append((cx + math.cos(a) * R, cy + math.sin(a) * R))
    line(net, rim + [rim[0]], 1.3)
    for g in (-0.5, 0.0, 0.5):
        line(net, [(cx + g * R, cy - R * 0.9), (cx + g * R, cy + R * 0.9)], 0.8)
        line(net, [(cx - R * 0.9, cy + g * R), (cx + R * 0.9, cy + g * R)], 0.8)
    knots = mask()
    for gx in (-0.5, 0.0, 0.5):
        for gy in (-0.5, 0.0, 0.5):
            disc(knots, cx + gx * R, cy + gy * R, 0.9)
    weights = mask()
    for (x, y) in rim[::2]:
        disc(weights, x + (x - cx) * 0.18, y + (y - cy) * 0.18, 1.3)
    arr = sn_arrow((14.0, 18.0), -40, 11.0, 3.0, 1.2)
    wind = mask()
    for (x0, y0, L) in ((2.0, 22.0, 9.0), (4.0, 26.5, 8.0), (1.5, 30.0, 7.0)):
        line(wind, [(x0 + L, y0 - L * 0.35), (x0, y0)], 1.0)
    subject = stack(layer(wind, WHITE, A, WHITE, None), layer(net, mix(A, WHITE, 0.45), A, WHITE, mix(A, (0, 0, 0), 0.3)), layer(knots, WHITE, B),
                    layer(weights, mix(B, WHITE, 0.3), mix(B, (0, 0, 0), 0.4)), *sn_arrow_layers(A, B, *arr))
    return finish(subject, [glow(net, A, 1.6, 0.9), glow(knots, B, 1.0, 0.8), glow(wind, A, 1.2, 0.6)], sniper_back(A, B))


def sniper_trick(A, B):
    # 트릭 샷: 왼쪽 아래 과녁에 꽂힌 화살 (섬광) · 거기서 튀어 올라 높이 휘어 오른쪽 아래 과녁으로 내리꽂는 금빛 화살 (점선 호) · 두 과녁 반짝임
    t1 = mask()
    reticle4(t1, 8.5, 23.0, 4.6, 1.0, 18)
    t2 = mask()
    reticle4(t2, 25.5, 24.0, 4.6, 1.0, 18)
    arc = mask()
    pts = []
    for i in range(21):
        t = i / 20
        x = 8.5 + (25.5 - 8.5) * t
        y = 22.0 - 17.0 * math.sin(math.pi * t) * (1.0 - 0.15 * t)
        pts.append((x, y))
    for i in range(0, 20, 3):
        line(arc, pts[i:i + 2], 1.0)
    first = sn_arrow((8.5, 23.0), 20, 9.0, 2.8, 1.1)
    bounce = sn_arrow((25.0, 23.0), 72, 9.0, 3.2, 1.2, fletch=False)
    sp = mask()
    star(sp, 8.5, 23.0, 3.2, 0.22, 0)
    star(sp, 25.5, 24.0, 3.8, 0.22, 20)
    top = mask()
    star(top, pts[10][0], pts[10][1], 2.0, 0.25, 0)
    subject = stack(layer(t1, WHITE, A), layer(t2, WHITE, B), layer(arc, WHITE, B), *sn_arrow_layers(A, B, *first), layer(bounce[0], WHITE, B),
                    layer(bounce[1], WHITE, B, WHITE, mix(B, (0, 0, 0), 0.3)), layer(sp, WHITE, B), layer(top, WHITE, B))
    return finish(subject, [glow(lighter(arc, bounce[0], bounce[1]), B, 1.6, 1.0), glow(lighter(t1, t2), A, 1.2, 0.7)], sniper_back(A, B))


SILVER_C = (205, 225, 255)


def sniper_mark(A, B):
    # 헌터스 마크: 가운데 과녁 (네 토막 테) 을 비스듬히 꿰뚫는 은빛 큰 화살 · 과녁 위 표식 셋 (마름모 — 셋째만 은빛으로 밝게) · 은빛 섬광
    tgt = mask()
    reticle4(tgt, 16.0, 18.5, 8.5, 1.3)
    arr = big_arrow((27.5, 8.0), -38, 25.0, 3.8, 1.8)
    pips = []
    for i, x in enumerate((9.0, 16.0, 23.0)):
        m = mask()
        poly(m, [(x, 2.0), (x + 2.2, 4.6), (x, 7.2), (x - 2.2, 4.6)])
        pips.append(m)
    sp = mask()
    star(sp, 16.0, 18.5, 4.6, 0.18, 0)
    subject = stack(layer(tgt, WHITE, A, WHITE, mix(A, (0, 0, 0), 0.3)), layer(pips[0], mix(A, (0, 0, 0), 0.2), mix(A, (0, 0, 0), 0.5)),
                    layer(pips[1], mix(A, (0, 0, 0), 0.2), mix(A, (0, 0, 0), 0.5)), layer(pips[2], WHITE, SILVER_C, WHITE, mix(SILVER_C, (0, 0, 0), 0.35)),
                    layer(arr[0], WHITE, SILVER_C), layer(arr[2], WHITE, mix(SILVER_C, (0, 0, 0), 0.2)), layer(arr[1], WHITE, SILVER_C, WHITE, mix(SILVER_C, (0, 0, 0), 0.4)),
                    layer(sp, WHITE, SILVER_C))
    return finish(subject, [glow(lighter(arr[0], arr[1], pips[2]), SILVER_C, 1.8, 1.0), glow(tgt, A, 1.2, 0.7)], sniper_back(A, B))


def sniper_ult(A, B):
    # 2026-11-07 사일런트 아울 (데드아이 대신): 날개를 활짝 편 부엉이 정령 (손가락처럼 벌어진 칼깃 · 귀깃 · 큰 금빛 눈) · 가슴을 가로지르는 금빛 화살 · 반짝임
    wings = mask()
    for sgn in (-1, 1):
        def X(x):
            return 16.0 + sgn * (x - 16.0)
        poly(wings, [(X(13.0), 14.0), (X(7.5), 8.8), (X(1.5), 8.0), (X(1.0), 10.6), (X(3.2), 12.6), (X(1.6), 14.4), (X(4.6), 15.8), (X(3.4), 17.8),
                     (X(7.2), 18.6), (X(7.0), 20.8), (X(13.0), 20.5)])
    body = mask()
    disc(body, 16.0, 21.0, 4.6)
    poly(body, [(11.6, 21.0), (20.4, 21.0), (18.4, 28.0), (16.0, 29.5), (13.6, 28.0)])
    head = mask()
    disc(head, 16.0, 12.2, 5.2)
    poly(head, [(12.0, 9.6), (11.2, 4.4), (14.4, 7.6)])
    poly(head, [(20.0, 9.6), (20.8, 4.4), (17.6, 7.6)])
    eyes = mask()
    disc(eyes, 13.7, 12.4, 2.4)
    disc(eyes, 18.3, 12.4, 2.4)
    pupils = mask()
    disc(pupils, 13.9, 12.6, 1.0)
    disc(pupils, 18.1, 12.6, 1.0)
    beak = mask()
    poly(beak, [(15.2, 14.6), (16.8, 14.6), (16.0, 16.6)])
    feathers = mask()
    for sgn in (-1, 1):
        for i in range(3):
            x0 = 16.0 + sgn * (6.0 + 2.6 * i)
            line(feathers, [(x0, 11.5 + i * 0.6), (x0 + sgn * 1.2, 17.0 + i * 0.4)], 0.5)
    streak = mask()
    line(streak, [(3.0, 30.0), (12.5, 24.5)], 1.1)
    line(streak, [(19.5, 24.5), (29.0, 19.0)], 1.1)
    sp = mask()
    star(sp, 27.0, 4.0, 2.6, 0.22, 10)
    star(sp, 29.0, 19.0, 2.4, 0.22, 0)
    subject = stack(layer(wings, mix(A, WHITE, 0.3), A, WHITE, mix(A, (0, 0, 0), 0.35), axis=(0.0, 1.0)), layer(feathers, mix(A, (0, 0, 0), 0.45), mix(A, (0, 0, 0), 0.5)),
                    layer(body, mix(A, WHITE, 0.25), mix(A, (0, 0, 0), 0.15), WHITE, mix(A, (0, 0, 0), 0.35)), layer(head, mix(A, WHITE, 0.35), A, WHITE, mix(A, (0, 0, 0), 0.3)),
                    layer(eyes, mix(B, WHITE, 0.5), B), layer(pupils, (20, 24, 10), (10, 12, 6)),
                    layer(beak, WHITE, B), layer(streak, WHITE, B), layer(sp, WHITE, B))
    return finish(subject, [glow(lighter(wings, head), A, 1.6, 0.8), glow(lighter(eyes, streak), B, 1.6, 1.0)], sniper_back(A, B))


# ------------------------------------------------------------ 배틀 아처 (빛: 폭풍 하늘빛 → 번개 노랑 — 짙은 폭풍 남청 바탕)

STORM_NIGHT = (4, 10, 22)


def battle_back(A, B):
    return backdrop(mix(A, STORM_NIGHT, 0.86), mix((40, 90, 150), A, 0.3))


def bolt_mask(pts, w):
    m = mask()
    line(m, pts, w)
    return m


def battlearcher_swarm(A, B):
    # 호넷 스웜: 가운데 빛에서 사방으로 휘어 나는 화살 여덟 (끝이 바깥으로 휨 · 작은 촉) · 가운데 번개 섬광
    arrows = []
    for i in range(8):
        a0 = math.radians(i * 45 + 10)
        pts = []
        for k in range(9):
            t = k / 8
            r = 3.0 + 10.5 * t
            a = a0 + 0.55 * t
            pts.append((16.0 + math.cos(a) * r, 16.0 + math.sin(a) * r))
        sh = mask()
        line(sh, pts[:-1], 1.0)
        ax, ay = pts[-1]
        bx, by = pts[-2]
        ang = math.degrees(math.atan2(ay - by, ax - bx))
        hd = sn_arrow((ax, ay), ang, 2.0, 2.6, 0.9, fletch=False)[1]
        arrows.append((sh, hd))
    core = mask()
    disc(core, 16.0, 16.0, 2.8)
    sp = mask()
    star(sp, 16.0, 16.0, 4.6, 0.2, 0)
    layers = []
    for sh, hd in arrows:
        layers += [layer(sh, mix(A, WHITE, 0.35), A), layer(hd, WHITE, B, WHITE, mix(B, (0, 0, 0), 0.3))]
    subject = stack(*layers, layer(core, WHITE, B), layer(sp, WHITE, B))
    return finish(subject, [glow(lighter(*[s for s, _ in arrows]), A, 1.6, 0.9), glow(lighter(core, sp), B, 2.0, 1.0)], battle_back(A, B))


def battlearcher_dive(A, B):
    # 팰컨 다이브: 왼쪽 위에서 오른쪽 아래로 내리꽂는 폭풍 매 (V 자로 뒤로 젖힌 큰 날개 · 번개 결 · 부리) · 뒤로 끌리는 바람 줄 · 아래 내려앉은 자리의 고리와 사방 화살
    a = math.radians(40)
    ux, uy = math.cos(a), math.sin(a)
    px, py = -uy, ux
    hx, hy = 20.5, 18.5

    def at(s, o=0.0):
        return (hx - ux * s + px * o, hy - uy * s + py * o)
    body = mask()
    poly(body, [at(-2.6), at(0.5, 1.8), at(7.0, 2.2), at(12.0, 1.0), at(15.0, 2.2), at(15.0, -2.2), at(12.0, -1.0), at(7.0, -2.2), at(0.5, -1.8)])
    wings = mask()
    for sd in (1, -1):
        poly(wings, [at(2.5, sd * 1.6), at(9.0, sd * 8.0), at(15.5, sd * 12.5), at(13.0, sd * 7.0), at(10.5, sd * 2.0)])
    trail = mask()
    for o in (-5.0, 0.0, 5.0):
        line(trail, [at(17.0, o * 0.9), at(25.0, o * 1.3)], 0.8)
    ring_m = mask()
    d = ImageDraw.Draw(ring_m)
    d.ellipse([P(14.0, 26.0), P(31.0, 31.4)], fill=255)
    d.ellipse([P(16.0, 27.2), P(29.0, 30.2)], fill=0)
    spray = mask()
    for ang in (190, 230, 310, 350):
        aa = math.radians(ang)
        line(spray, [(22.5 + math.cos(aa) * 4.0, 28.7 + math.sin(aa) * 2.0), (22.5 + math.cos(aa) * 8.0, 28.7 + math.sin(aa) * 4.0)], 0.9)
    bolt = mask()
    line(bolt, [at(4.0, 2.4), at(7.0, 5.6), at(8.5, 3.6), at(12.0, 8.6)], 0.7)
    line(bolt, [at(4.0, -2.4), at(7.0, -5.6), at(8.5, -3.6), at(12.0, -8.6)], 0.7)
    eye = mask()
    disc(eye, hx - ux * 0.4 + px * 0.7, hy - uy * 0.4 + py * 0.7, 0.6)
    subject = stack(layer(trail, WHITE, A), layer(ring_m, mix(A, WHITE, 0.3), A), layer(spray, WHITE, B), layer(wings, mix(A, WHITE, 0.35), A, WHITE, mix(A, (0, 0, 0), 0.35)),
                    layer(body, mix(A, WHITE, 0.5), A, WHITE, mix(A, (0, 0, 0), 0.3)), layer(bolt, WHITE, B), layer(eye, WHITE, B))
    return finish(subject, [glow(lighter(body, wings), A, 1.8, 1.0), glow(lighter(bolt, spray), B, 1.2, 0.8), glow(ring_m, A, 1.2, 0.6)], battle_back(A, B))


def battlearcher_splinter(A, B):
    # 스플린터 샷: 왼쪽에 놓은 활 (휜 활대) · 활 앞 번쩍임 · 그 앞에서 오른쪽으로 부채꼴로 퍼지는 화살 조각 일곱 (가운데가 길고 굵음 · 조각 사이가 벌어짐) · 부채 끝 불티
    bow = mask()
    crescent(bow, 7.0, 16.0, 8.0, 2.0, 100, 260)
    shards = []
    for i in range(7):
        ang = -39 + i * 13
        a = math.radians(ang)
        r0 = 7.5
        L = 12.5 + (3.0 if i == 3 else 0.0) - abs(i - 3) * 0.9
        tip = (5.0 + math.cos(a) * (r0 + L), 16.0 + math.sin(a) * (r0 + L))
        shards.append(sn_arrow(tip, ang, L, 2.3, 1.3 if i == 3 else 0.85, fletch=False))
    flash = mask()
    star(flash, 7.6, 16.0, 4.4, 0.22, 0)
    sparks = mask()
    for i in (1, 5):
        a = math.radians(-39 + i * 13)
        star(sparks, 5.0 + math.cos(a) * 24.5, 16.0 + math.sin(a) * 24.5, 1.5, 0.25, 0)
    layers = []
    for sh in shards:
        layers += [layer(sh[0], mix(A, WHITE, 0.35), A), layer(sh[1], WHITE, B, WHITE, mix(B, (0, 0, 0), 0.3))]
    subject = stack(layer(bow, mix(A, WHITE, 0.4), mix(A, (0, 0, 0), 0.35), WHITE, None), *layers, layer(flash, WHITE, B), layer(sparks, WHITE, B))
    return finish(subject, [glow(lighter(*[sh[0] for sh in shards]), A, 1.4, 0.9), glow(flash, B, 2.0, 1.0)], battle_back(A, B))


def battlearcher_stride(A, B):
    # 스톰 스트라이드: 왼쪽에서 날아와 세 갈래로 갈라지는 화살 (가르는 자리 번쩍 · 위 · 가운데 · 아래로 벌어짐) · 그 밑 폭풍 바람 줄 셋 · 왼쪽 번개
    bolt = mask()
    line(bolt, [(7.5, 1.5), (4.5, 10.0), (9.0, 10.5), (5.0, 19.5)], 1.8)
    split = (15.0, 9.5)
    lead = mask()
    line(lead, [(9.0, 9.5), split], 1.3)
    fl = mask()
    for d0 in (0.0, 2.0):
        line(fl, [(10.0 + d0, 9.5), (8.0 + d0, 7.4)], 0.9)
        line(fl, [(10.0 + d0, 9.5), (8.0 + d0, 11.6)], 0.9)
    arrows = []
    for tip in ((30.0, 2.0), (31.0, 9.5), (30.0, 17.0)):
        ang = math.degrees(math.atan2(tip[1] - split[1], tip[0] - split[0]))
        L = math.hypot(tip[0] - split[0], tip[1] - split[1]) - 0.5
        arrows.append(sn_arrow(tip, ang, L, 3.0, 1.1, fletch=False))
    fx = mask()
    star(fx, split[0], split[1], 2.6, 0.25, 0)
    wind = mask()
    for (y, x0, L) in ((22.5, 10.0, 19.0), (26.5, 7.0, 22.0), (30.0, 11.0, 17.0)):
        pts = [(x0 + L * t, y + math.sin(t * math.pi * 2) * 1.1) for t in [i / 12 for i in range(13)]]
        line(wind, pts, 1.2)
    layers = []
    for arr in arrows:
        layers += [layer(arr[0], mix(A, WHITE, 0.45), A), layer(arr[1], WHITE, B, WHITE, mix(B, (0, 0, 0), 0.3))]
    subject = stack(layer(bolt, WHITE, B, WHITE, mix(B, (0, 0, 0), 0.35)), layer(wind, WHITE, A, WHITE, None), layer(lead, mix(A, WHITE, 0.45), A), layer(fl, WHITE, A), *layers,
                    layer(fx, WHITE, B))
    return finish(subject, [glow(bolt, B, 1.8, 1.0), glow(wind, A, 1.4, 0.8), glow(lighter(*[a[1] for a in arrows], fx), B, 1.2, 0.8)], battle_back(A, B))


def battlearcher_ult(A, B):
    # 퀴버 스톰: 오른쪽 위 먹구름 · 구름에서 내리치는 번개 · 왼쪽 아래 한 점에서 오른쪽으로 부채꼴로 쏟아지는 화살 아홉 (물결 둘)
    cloud = mask()
    for (x, y, r) in ((17.0, 5.5, 3.6), (22.5, 4.0, 4.0), (28.0, 5.5, 3.4), (20.0, 7.6, 3.0), (25.5, 7.6, 3.0)):
        disc(cloud, x, y, r)
    bolt = bolt_mask([(24.0, 8.5), (21.5, 13.5), (25.0, 13.8), (22.0, 19.5)], 1.2)
    arrows = []
    for i in range(9):
        ang = -38 + i * 8.0
        a = math.radians(ang)
        L = 7.0 + (i % 2) * 3.0
        r = 13.0 + (i % 3) * 4.5
        tip = (3.0 + math.cos(a) * r, 27.0 + math.sin(a) * r)
        arrows.append(sn_arrow(tip, ang, L, 2.6, 0.9, fletch=False))
    grey = (60, 70, 92)
    layers = []
    for arr in arrows:
        layers += [layer(arr[0], mix(A, WHITE, 0.35), A), layer(arr[1], WHITE, B, WHITE, mix(B, (0, 0, 0), 0.3))]
    subject = stack(layer(cloud, mix(grey, WHITE, 0.3), mix(grey, (0, 0, 0), 0.45), mix(grey, WHITE, 0.55), None), layer(bolt, WHITE, B, WHITE, mix(B, (0, 0, 0), 0.3)),
                    *layers)
    return finish(subject, [glow(bolt, B, 1.8, 1.0), glow(lighter(*[a[0] for a in arrows]), A, 1.4, 0.9)], battle_back(A, B))


# ------------------------------------------------------------ 트릭스터 (빛: 자홍 → 검보라 — 짙은 보라 바탕 · 청록 환영 테두리 · 거울) — 2026-11-06 2판 · 2026-11-07 3판 (트윈 리플렉션 · 팬텀 왈츠 · 미러 월드)

TEAL = (77, 242, 230)
TEAL_LO = (20, 110, 112)
BLACK = (0, 0, 0)


def trick_back(A, B):
    return backdrop(mix(B, (10, 2, 16), 0.8), mix(A, (44, 8, 56), 0.55))


def clip(m, region):
    return ImageChops.multiply(m, region)


def minus(m, cut):
    return ImageChops.subtract(m, cut)


def ellipse(m, cx, cy, rx, ry):
    ImageDraw.Draw(m).ellipse([(cx - rx) * SS, (cy - ry) * SS, (cx + rx) * SS, (cy + ry) * SS], fill=255)
    return m


def tongue(m, p0, c, p2, w0, w1=0.0, steps=20):
    """p0 → p2 로 휘는 띠 (2차 곡선 — 조절점 c) · 굵기 w0 → w1 (불꽃 혀 · 모자 뿔 · 자국)"""
    left, right = [], []
    for i in range(steps + 1):
        t = i / steps
        x = (1 - t) ** 2 * p0[0] + 2 * (1 - t) * t * c[0] + t * t * p2[0]
        y = (1 - t) ** 2 * p0[1] + 2 * (1 - t) * t * c[1] + t * t * p2[1]
        dx = 2 * (1 - t) * (c[0] - p0[0]) + 2 * t * (p2[0] - c[0])
        dy = 2 * (1 - t) * (c[1] - p0[1]) + 2 * t * (p2[1] - c[1])
        L = math.hypot(dx, dy) or 1.0
        nx, ny = -dy / L, dx / L
        w = (w0 + (w1 - w0) * t) / 2
        left.append((x + nx * w, y + ny * w))
        right.append((x - nx * w, y - ny * w))
    return poly(m, left + right[::-1])


def arc_arrow(m, cx, cy, r, a0, a1, w0, w1, head=2.4, steps=40, tip=True):
    """(cx, cy) 둘레 반지름 r 의 호 (a0 → a1 도 — 화면 좌표 · 0 = 오른쪽 · 90 = 아래) · 굵기 w0 → w1 · 끝에 화살촉"""
    outer, inner = [], []
    for i in range(steps + 1):
        t = i / steps
        a = math.radians(a0 + (a1 - a0) * t)
        w = (w0 + (w1 - w0) * t) / 2
        outer.append((cx + math.cos(a) * (r + w), cy + math.sin(a) * (r + w)))
        inner.append((cx + math.cos(a) * (r - w), cy + math.sin(a) * (r - w)))
    poly(m, outer + inner[::-1])
    if tip:
        a = math.radians(a1)
        ex, ey = cx + math.cos(a) * r, cy + math.sin(a) * r
        s = 1 if a1 > a0 else -1
        tx, ty = -math.sin(a) * s, math.cos(a) * s
        nx, ny = math.cos(a), math.sin(a)
        poly(m, [(ex + tx * head * 1.15, ey + ty * head * 1.15), (ex + nx * head * 0.9 - tx * 0.4, ey + ny * head * 0.9 - ty * 0.4),
                 (ex - nx * head * 0.9 - tx * 0.4, ey - ny * head * 0.9 - ty * 0.4)])
    return m


def shard(m, x, y, s, rot):
    """깨진 거울 조각 (뾰족한 세모)"""
    r = math.radians(rot)
    poly(m, [(x + math.cos(r) * s * 1.3, y + math.sin(r) * s * 1.3), (x + math.cos(r + 2.4) * s * 0.8, y + math.sin(r + 2.4) * s * 0.8),
             (x + math.cos(r + 3.9) * s * 0.9, y + math.sin(r + 3.9) * s * 0.9)])
    return m


def hood_layers(body, face, eyes, A, B, ghost=False):
    """두건 — 나 (검보라 몸 · 자홍 테) / 환영 (청록 테 · 비치는 몸)"""
    if ghost:
        return [layer(body, mix(TEAL, B, 0.5), mix(TEAL_LO, B, 0.55), mix(TEAL, WHITE, 0.3), None), layer(face, mix(B, BLACK, 0.65), mix(B, BLACK, 0.8)),
                layer(eyes, WHITE, TEAL)]
    return [layer(body, mix(B, A, 0.25), mix(B, BLACK, 0.5), mix(B, A, 0.6), None), layer(face, mix(B, BLACK, 0.75), mix(B, BLACK, 0.85)),
            layer(eyes, WHITE, mix(A, WHITE, 0.5))]


def hood_eyes(cx, top, w, h):
    m = mask()
    y = top + h * 0.235
    disc(m, cx - w * 0.07, y, max(0.6, w * 0.065))
    disc(m, cx + w * 0.11, y, max(0.6, w * 0.065))
    return m


def trickster_swap(A, B):
    # 섀도 스와프: 아래왼쪽의 나 (검보라 두건 · 자홍 테) 와 위오른쪽의 환영 (청록 테 · 비치는 두건) — 둘을 도는 두 화살 (자홍 = 나 → 환영 · 청록 = 환영 → 나) · 가운데 자리 바꿈 반짝임
    body, face = _hood(10.0, 13.0, 10.0, 17.0)
    ib, ifc = _hood(22.0, 2.5, 10.0, 17.0)
    fwd = mask()
    arc_arrow(fwd, 16.0, 16.0, 12.0, 198, 280, 0.9, 2.4, 3.2)
    back = mask()
    arc_arrow(back, 16.0, 16.0, 12.0, 18, 100, 0.9, 2.4, 3.2)
    sp = mask()
    star(sp, 16.0, 16.0, 3.6, 0.2, 45)
    subject = stack(*hood_layers(ib, ifc, hood_eyes(22.0, 2.5, 10.0, 17.0), A, B, ghost=True), *hood_layers(body, face, hood_eyes(10.0, 13.0, 10.0, 17.0), A, B),
                    layer(fwd, mix(A, WHITE, 0.35), A, WHITE, mix(B, BLACK, 0.3), axis=(1, 0)), layer(back, mix(TEAL, WHITE, 0.4), TEAL, WHITE, TEAL_LO, axis=(-1, 0)),
                    layer(sp, WHITE, mix(A, WHITE, 0.5)))
    return finish(subject, [glow(ib, TEAL, 1.6, 0.8), glow(fwd, A, 1.4, 0.9), glow(back, TEAL, 1.4, 0.9), glow(sp, A, 1.2, 0.9)], trick_back(A, B))


def trickster_dash(A, B):
    # 미라주 대시: 왼쪽에 남겨 둔 환영 (청록 테 두건) → 오른쪽으로 뻗은 빠른 줄 (자홍 → 흰) → 내려선 자리를 둘러 깨지는 거울 베기 고리 (거울 조각이 튐) ·
    # 위의 점선 되돌아오기 화살 (청록 — 다시 누르면 환영 자리로)
    ib, ifc = _hood(7.0, 14.0, 9.0, 15.0)
    streaks = mask()
    for (y, x0, x1, w) in ((19.5, 10.5, 19.0, 1.7), (23.5, 11.5, 18.5, 1.2), (15.8, 12.0, 17.5, 1.0), (27.0, 12.0, 17.0, 0.9)):
        tapered(streaks, [(x0, y), (x1, y)], 0.2, w)
    ring_m = mask()
    crescent(ring_m, 23.0, 20.0, 6.6, 2.4, -150, 160, taper=False)
    shards = mask()
    for (a, s, rot) in ((-105, 2.0, -100), (-48, 1.9, -40), (8, 1.7, 20), (58, 1.9, 70), (112, 1.6, 120)):
        r = math.radians(a)
        shard(shards, 23.0 + math.cos(r) * 9.4, 20.0 + math.sin(r) * 9.4, s, rot)
    ret = mask()
    n = 4
    for k in range(n):
        a0 = -28 - k * 30.0
        arc_arrow(ret, 15.0, 15.0, 9.0, a0, a0 - 18.0, 1.0, 1.0, 2.0, steps=10, tip=(k == n - 1))
    sp = mask()
    star(sp, 23.0, 20.0, 3.4, 0.2, 0)
    subject = stack(layer(ret, mix(TEAL, WHITE, 0.3), TEAL), *hood_layers(ib, ifc, hood_eyes(7.0, 14.0, 9.0, 15.0), A, B, ghost=True),
                    layer(streaks, WHITE, mix(A, WHITE, 0.2), None, None, axis=(-1, 0)),
                    layer(ring_m, mix(A, WHITE, 0.4), mix(B, A, 0.5), WHITE, mix(B, BLACK, 0.3), axis=(1, 1)), layer(shards, mix(TEAL, WHITE, 0.55), TEAL, WHITE, TEAL_LO),
                    layer(sp, WHITE, mix(A, WHITE, 0.5)))
    return finish(subject, [glow(ib, TEAL, 1.4, 0.7), glow(ring_m, A, 1.6, 0.9), glow(shards, TEAL, 1.2, 0.8), glow(streaks, A, 1.2, 0.7)], trick_back(A, B))


def trickster_twin(A, B):
    # 2026-11-07 3판 트윈 리플렉션: 왼쪽의 나 (검보라 두건 · 자홍 테) 와 오른쪽 아치 거울 (자홍 테 · 청록 유리) 속 거울 속 나 (비치는 두건) — 가운데 엇갈린 X 베기 (흰 → 자홍) ·
    # 거울에 맞은 자리에서 뻗는 금 · 튀는 거울 조각
    body, face = _hood(8.5, 12.0, 9.5, 17.0)
    cf, cg = mirror(23.5, 3.5, 12.0, 25.5, 1.5)
    rb, rfc = _hood(23.5, 10.5, 8.5, 15.0)
    rb, rfc = clip(rb, cg), clip(rfc, cg)
    re = clip(hood_eyes(23.5, 10.5, 8.5, 15.0), cg)
    cracks = mask()
    for pts in (((27.0, 9.0), (25.4, 12.4), (26.4, 15.6)), ((27.0, 9.0), (29.0, 12.0)), ((27.0, 9.0), (24.6, 7.4), (22.6, 8.2)), ((27.0, 9.0), (28.4, 5.6))):
        line(cracks, list(pts), 0.6)
    cracks = clip(cracks, cg)
    xm = mask()
    slash(xm, 10.5, 9.0, 21.5, 23.0, 1.9)
    slash(xm, 21.5, 9.0, 10.5, 23.0, 1.9)
    xc = mask()
    slash(xc, 12.0, 11.0, 20.0, 21.0, 0.6)
    slash(xc, 20.0, 11.0, 12.0, 21.0, 0.6)
    sh = mask()
    for (x, y, sz, rot) in ((30.0, 4.0, 1.3, -60), (30.5, 17.0, 1.1, 20), (18.0, 4.5, 1.0, -120)):
        shard(sh, x, y, sz, rot)
    frame_cols = (mix(A, WHITE, 0.15), mix(B, A, 0.6), mix(A, WHITE, 0.55), mix(B, BLACK, 0.35))
    subject = stack(layer(cg, mix(TEAL, WHITE, 0.45), mix(TEAL_LO, B, 0.3), None, None, axis=(0.6, 0.8)),
                    layer(rb, mix(TEAL, B, 0.45), mix(TEAL_LO, B, 0.6), mix(TEAL, WHITE, 0.3), None), layer(rfc, mix(B, BLACK, 0.7), mix(B, BLACK, 0.85)), layer(re, WHITE, TEAL),
                    layer(cracks, WHITE, mix(TEAL, WHITE, 0.6)), layer(cf, *frame_cols), *hood_layers(body, face, hood_eyes(8.5, 12.0, 9.5, 17.0), A, B),
                    layer(xm, mix(A, WHITE, 0.45), A, WHITE, mix(B, BLACK, 0.2), axis=(1, 1)), layer(xc, WHITE, WHITE), layer(sh, mix(TEAL, WHITE, 0.55), TEAL, WHITE, TEAL_LO))
    return finish(subject, [glow(cg, TEAL, 1.8, 0.6), glow(cf, A, 1.4, 0.8), glow(xm, A, 1.8, 0.9), glow(sh, TEAL, 1.0, 0.8)], trick_back(A, B))


def trickster_waltz(A, B):
    # 2026-11-07 3판 팬텀 왈츠: 손을 맞잡고 도는 나 (왼쪽 아래 — 검보라 두건) 와 춤 상대 환영 (오른쪽 위 — 청록 테 · 비치는 두건) · 둘을 휘감아 도는 리본 두 줄기 (자홍 · 청록) ·
    # 흩날리는 꽃잎 반짝임
    body, face = _hood(11.0, 11.5, 9.5, 17.0)
    ib, ifc = _hood(21.5, 4.5, 9.5, 17.0)
    hands = mask()
    line(hands, [(14.6, 17.5), (17.0, 14.5), (18.6, 12.8)], 1.2)
    # 머리 위를 휘감는 자홍 리본 (끝이 가는 띠 — 화살촉 없음) · 발밑 청록 춤판 고리
    rib1 = mask()
    tongue(rib1, (3.5, 15.0), (6.0, 0.5), (28.5, 3.0), 0.5, 2.6)
    tongue(rib1, (28.5, 3.0), (31.5, 9.0), (27.0, 13.0), 2.6, 0.4)
    rib2 = minus(ellipse(mask(), 16.0, 27.6, 14.2, 3.6), ellipse(mask(), 16.0, 27.4, 12.4, 2.4))
    pet = mask()
    for (x, y, r) in ((4.0, 6.0, 1.7), (28.5, 27.0, 1.8), (5.5, 27.5, 1.3), (29.0, 5.0, 1.2)):
        star(pet, x, y, r * 1.4, 0.3, 30)
    subject = stack(layer(rib2, mix(TEAL, WHITE, 0.4), TEAL, WHITE, TEAL_LO, axis=(-1, 0)), *hood_layers(ib, ifc, hood_eyes(21.5, 4.5, 9.5, 17.0), A, B, ghost=True),
                    *hood_layers(body, face, hood_eyes(11.0, 11.5, 9.5, 17.0), A, B), layer(hands, mix(A, WHITE, 0.5), mix(TEAL, WHITE, 0.3)),
                    layer(rib1, mix(A, WHITE, 0.35), A, WHITE, mix(B, BLACK, 0.3), axis=(1, 0)), layer(pet, WHITE, mix(A, WHITE, 0.5)))
    return finish(subject, [glow(ib, TEAL, 1.6, 0.8), glow(rib1, A, 1.4, 0.9), glow(rib2, TEAL, 1.4, 0.8), glow(pet, A, 1.0, 0.7)], trick_back(A, B))


def mirror(cx, top, w, h, frame):
    """아치 거울 — (테, 유리)"""
    outer = mask()
    tombstone(outer, cx, top + h, w, h)
    glass = mask()
    tombstone(glass, cx, top + h - frame, w - frame * 2, h - frame * 2)
    return minus(outer, glass), glass


def trickster_ult(A, B):
    # 2026-11-07 3판 미러 월드: 둘레를 둘러선 아치 거울 다섯 (뒤 셋은 작게 — 거울 세계) · 가운데 거대한 X (흰 → 자홍) · 위로 깨져 튀는 거울 조각 · 금
    frame_cols = (mix(A, WHITE, 0.15), mix(B, A, 0.6), mix(A, WHITE, 0.55), mix(B, BLACK, 0.35))
    mirrors = [(16.0, 2.5, 7.0, 13.0, 1.1), (7.5, 5.0, 6.4, 12.0, 1.1), (24.5, 5.0, 6.4, 12.0, 1.1), (3.6, 12.5, 6.6, 15.5, 1.2), (28.4, 12.5, 6.6, 15.5, 1.2)]
    layers = []
    glass_all = mask()
    frame_all = mask()
    for (cx, top, w, h, fr) in mirrors:
        f_, g_ = mirror(cx, top, w, h, fr)
        glass_all = lighter(glass_all, g_)
        frame_all = lighter(frame_all, f_)
        layers += [layer(g_, mix(TEAL, WHITE, 0.4), mix(TEAL_LO, B, 0.35), None, None, axis=(0.6, 0.8)), layer(f_, *frame_cols)]
    cr = mask()
    for pts in (((16.0, 7.5), (14.6, 10.0), (15.4, 12.6)), ((16.0, 7.5), (18.2, 9.4)), ((7.5, 10.0), (6.0, 12.6)), ((24.5, 10.0), (26.0, 12.4))):
        line(cr, list(pts), 0.55)
    cr = clip(cr, glass_all)
    xm = mask()
    slash(xm, 9.0, 13.0, 23.0, 29.0, 2.2)
    slash(xm, 23.0, 13.0, 9.0, 29.0, 2.2)
    xc = mask()
    slash(xc, 10.8, 15.0, 21.2, 27.0, 0.7)
    slash(xc, 21.2, 15.0, 10.8, 27.0, 0.7)
    sh = mask()
    for (x, y, sz, rot) in ((11.0, 1.8, 1.2, -100), (21.0, 1.6, 1.2, -60), (2.0, 4.0, 1.0, -150), (30.0, 3.6, 1.0, -20), (12.5, 30.0, 0.9, 80), (20.0, 30.5, 0.9, 110)):
        shard(sh, x, y, sz, rot)
    subject = stack(*layers, layer(cr, WHITE, mix(TEAL, WHITE, 0.6)), layer(xm, mix(A, WHITE, 0.45), A, WHITE, mix(B, BLACK, 0.2), axis=(1, 1)), layer(xc, WHITE, WHITE),
                    layer(sh, mix(TEAL, WHITE, 0.55), TEAL, WHITE, TEAL_LO))
    return finish(subject, [glow(glass_all, TEAL, 1.6, 0.55), glow(frame_all, A, 1.3, 0.7), glow(xm, A, 2.0, 1.0), glow(sh, TEAL, 1.1, 0.8)], trick_back(A, B))


# ------------------------------------------------------------ 피에로 (빛: 빨강 → 크림 금빛 — 서커스 밤 바탕 · 할리퀸 마름모 무늬 · 금방울) — 2026-11-06 블레이드 댄서 대신

CIRCUS_TEAL = (64, 214, 214)
SPRING = (GOLD_HI, GOLD, GOLD_HI, GOLD_LO)


def circus_back(A, B):
    return backdrop(mix(A, (12, 8, 34), 0.84), mix(A, (34, 16, 70), 0.5))


def harlequin(region, x0, y0, a, b):
    """할리퀸 마름모 무늬: region 을 두 벌 (첫째 · 둘째 마름모) 로 나눔 (가로 반폭 a · 세로 반높이 b, (x0, y0) = 첫째 마름모 가운데)"""
    m1, m2 = mask(), mask()
    for i in range(-12, 13):
        for j in range(-12, 13):
            for (m, ox, oy) in ((m1, 0.0, 0.0), (m2, a, b)):
                cx, cy = x0 + 2 * a * i + ox, y0 + 2 * b * j + oy
                if -4 < cx < 36 and -4 < cy < 36:
                    poly(m, [(cx - a, cy), (cx, cy - b), (cx + a, cy), (cx, cy + b)])
    return clip(m1, region), clip(m2, region)


def clown(cx, cy, r, tilt=0.0):
    """광대 머리 (가운데 cx, cy · 반지름 r · tilt 도 기울임): 흰 얼굴 · 빨간 코 · 마름모 눈 · 웃는 입 · 두 갈래 고깔모자 (끝에 금방울) — 마스크 dict"""
    t = math.radians(tilt)
    ct, st = math.cos(t), math.sin(t)

    def at(dx, dy):
        return (cx + (dx * ct - dy * st) * r, cy + (dx * st + dy * ct) * r)

    head = mask()
    disc(head, cx, cy, r)
    half = mask()
    poly(half, [at(-1.6, -0.28), at(1.6, -0.28), at(1.6, -1.6), at(-1.6, -1.6)])
    cap = clip(head, half)
    face = minus(head, cap)
    hat_l = mask()
    tongue(hat_l, at(-0.3, -0.62), at(-1.25, -1.9), at(-2.05, -0.55), r * 1.0, r * 0.22)
    hat_r = mask()
    tongue(hat_r, at(0.3, -0.62), at(1.25, -1.9), at(2.05, -0.55), r * 1.0, r * 0.22)
    bells = mask()
    for sx in (-1, 1):
        x, y = at(sx * 2.08, -0.3)
        disc(bells, x, y, max(0.75, r * 0.3))
    nose = mask()
    x, y = at(0.0, 0.22)
    disc(nose, x, y, max(0.7, r * 0.24))
    eyes = mask()
    for sx in (-0.45, 0.45):
        x, y = at(sx, -0.02)
        poly(eyes, [at(sx - 0.15, -0.02), at(sx, -0.3), at(sx + 0.15, -0.02), at(sx, 0.26)])
    mouth = mask()
    x, y = at(0.0, 0.05)
    crescent(mouth, x, y, r * 0.7, r * 0.22, 35 + tilt, 145 + tilt)
    return {"face": face, "cap": cap, "hat_l": hat_l, "hat_r": hat_r, "bells": bells, "nose": nose, "eyes": eyes, "mouth": mouth}


def clown_layers(c, A, B):
    return [layer(c["hat_r"], mix(B, WHITE, 0.3), mix(B, GOLD_LO, 0.35), WHITE, mix(B, GOLD_LO, 0.6)),
            layer(c["hat_l"], mix(A, WHITE, 0.25), mix(A, BLACK, 0.3), mix(A, WHITE, 0.5), mix(A, BLACK, 0.5)),
            layer(c["cap"], mix(A, WHITE, 0.2), mix(A, BLACK, 0.25), mix(A, WHITE, 0.45), None),
            layer(c["face"], WHITE, (232, 226, 240), None, (180, 170, 196)), layer(c["eyes"], (40, 24, 60), (20, 12, 36)),
            layer(c["mouth"], A, mix(A, BLACK, 0.3)), layer(c["nose"], mix(A, WHITE, 0.3), A), layer(c["bells"], *SPRING)]


def harlequin_layers(h1, h2, A, B):
    return [layer(h1, mix(A, WHITE, 0.15), mix(A, BLACK, 0.25)), layer(h2, mix(B, WHITE, 0.3), mix(B, GOLD_LO, 0.3))]


def coil(m, x, y0, y1, w, turns, lw):
    """용수철 (x 를 가운데로 y0 → y1 지그재그)"""
    pts = [(x, y0)]
    n = turns * 2
    for i in range(1, n):
        pts.append((x + (w / 2 if i % 2 else -w / 2), y0 + (y1 - y0) * i / n))
    pts.append((x, y1))
    line(m, pts, lw)
    return m


def jack_box(x0, y0, x1, y1, lid_side, A, B, lid_len=None):
    """깜짝 상자: 할리퀸 앞면 · 금빛 위 · 아래 테 · 열린 뚜껑 (lid_side = -1 왼쪽 · 1 오른쪽으로 젖힘) — 레이어 목록, 앞면 마스크"""
    front = mask()
    poly(front, [(x0, y0), (x1, y0), (x1, y1), (x0, y1)])
    w = x1 - x0
    h1, h2 = harlequin(front, x0, y0, max(1.6, w / 8.0), max(2.0, (y1 - y0) / 4.0))
    trim = mask()
    poly(trim, [(x0 - 0.6, y0 - 1.0), (x1 + 0.6, y0 - 1.0), (x1 + 0.6, y0 + 0.6), (x0 - 0.6, y0 + 0.6)])
    poly(trim, [(x0 - 0.6, y1 - 0.6), (x1 + 0.6, y1 - 0.6), (x1 + 0.6, y1 + 0.8), (x0 - 0.6, y1 + 0.8)])
    lid = mask()
    hx = x0 - 0.4 if lid_side < 0 else x1 + 0.4
    a = math.radians(-118 if lid_side < 0 else -62)
    L = lid_len or w * 0.62
    ux, uy = math.cos(a), math.sin(a)
    px, py = -uy * -lid_side, ux * -lid_side
    th = 2.2
    poly(lid, [(hx, y0 - 0.2), (hx + ux * L, y0 - 0.2 + uy * L), (hx + ux * L + px * th, y0 - 0.2 + uy * L + py * th), (hx + px * th, y0 - 0.2 + py * th)])
    return [layer(lid, mix(A, WHITE, 0.2), mix(A, BLACK, 0.35), *SPRING[2:]), *harlequin_layers(h1, h2, A, B), layer(trim, *SPRING)], front


def pierrot_box(A, B):
    # 잭 인 더 박스: 아래 할리퀸 마름모 상자 (금빛 테 · 왼쪽으로 젖혀진 뚜껑) → 금빛 용수철 → 튀어나온 광대 머리 (두 갈래 모자 · 금방울) · 오른쪽으로 날아가는 칼 (빠른 줄)
    box, front = jack_box(8.0, 21.0, 24.0, 30.0, -1, A, B, lid_len=9.0)
    spring = mask()
    coil(spring, 16.0, 20.5, 13.0, 5.0, 3, 1.1)
    c = clown(16.0, 10.0, 3.9, -6)
    knife = sword_layers((31.0, 13.0), (23.0, 16.6), blade=1.9, guard=3.6, blade_cols=(STEEL_HI, STEEL, WHITE, STEEL_LO), guard_cols=SPRING,
                         grip_cols=(mix(A, BLACK, 0.2), mix(A, BLACK, 0.5), None, None))
    sl = mask()
    tapered(sl, [(18.5, 18.6), (22.5, 17.0)], 0.2, 0.9)
    tapered(sl, [(20.0, 15.6), (23.0, 14.4)], 0.2, 0.8)
    subject = stack(*box, layer(spring, *SPRING), *clown_layers(c, A, B), layer(sl, WHITE, mix(B, WHITE, 0.4)), *knife)
    return finish(subject, [glow(lighter(c["face"], c["cap"]), B, 1.6, 0.7), glow(spring, GOLD, 1.2, 0.8)], circus_back(A, B))


def pierrot_spring(A, B):
    # 핸드스프링: 두 손으로 땅을 짚고 거꾸로 넘는 광대 (다리를 크게 벌린 재주넘기 — 왼다리 빨강 · 오른다리 크림 · 할리퀸 몸 · 거꾸로 늘어진 모자) ·
    # 발끝이 그린 재주넘기 자국 (위 — 크림 → 빨강) · 짚은 자리의 땅 울림 (금빛 고리 · 별)
    th = math.radians(166)
    ct, st = math.cos(th), math.sin(th)

    def at(x, y):
        return (16.0 + x * ct - y * st, 16.5 + x * st + y * ct)

    head, sh, hip = at(0, -6.6), at(0, -3.6), at(0, 3.0)
    hands = (at(-5.6, -10.4), at(5.6, -10.4))
    feet = (at(-6.8, 11.2), at(6.8, 11.2))
    trail = mask()
    for f, back in ((feet[1], -38), (feet[0], -40)):
        a = math.degrees(math.atan2(f[1] - hip[1], f[0] - hip[0]))
        rr = math.hypot(f[0] - hip[0], f[1] - hip[1]) + 1.6
        crescent(trail, hip[0], hip[1], rr, 2.4, a + back, a - 6)
    ringm = mask()
    oval(ringm, 18.0, 28.6, 8.6, 2.4, 1.2)
    sp = mask()
    star(sp, 18.0, 27.6, 3.4, 0.2, 0)
    leg_l, leg_r = mask(), mask()
    line(leg_l, [hip, feet[0]], 2.5)
    line(leg_r, [hip, feet[1]], 2.5)
    shoes = mask()
    for f, sgn in ((feet[0], 1), (feet[1], -1)):
        tongue(shoes, (f[0], f[1] + 0.4), (f[0] + sgn * 2.6, f[1] + 0.2), (f[0] + sgn * 2.8, f[1] - 1.8), 1.9, 0.7)
    torso = mask()
    tapered(torso, [sh, hip], 4.6, 3.6)
    h1, h2 = harlequin(torso, hip[0], hip[1], 1.6, 2.0)
    arms = mask()
    line(arms, [at(-1.4, -3.6), hands[0]], 1.9)
    line(arms, [at(1.4, -3.6), hands[1]], 1.9)
    gloves = mask()
    for h in hands:
        disc(gloves, h[0], h[1], 1.35)
    ruff = mask()
    pts = []
    for i in range(7):
        pts.append(at(-3.0 + 6.0 * i / 6, -4.2 if i % 2 == 0 else -2.8))
    line(ruff, pts, 1.1)
    c = clown(head[0], head[1], 2.9, 166)
    sleeve = (mix(A, WHITE, 0.15), mix(A, BLACK, 0.3))
    cream = (mix(B, WHITE, 0.3), mix(B, GOLD_LO, 0.35))
    subject = stack(layer(trail, mix(B, WHITE, 0.35), mix(A, BLACK, 0.1), WHITE, mix(A, BLACK, 0.4), axis=(1, 0)), layer(ringm, *SPRING),
                    layer(leg_l, *sleeve), layer(leg_r, *cream), layer(shoes, *SPRING), *harlequin_layers(h1, h2, A, B), layer(arms, *sleeve),
                    *clown_layers(c, A, B), layer(ruff, WHITE, mix(B, WHITE, 0.3)), layer(gloves, WHITE, (220, 214, 230)), layer(sp, WHITE, mix(B, WHITE, 0.3)))
    return finish(subject, [glow(trail, A, 1.6, 0.8), glow(lighter(ringm, sp), GOLD, 1.6, 0.9)], circus_back(A, B))


def balloon_layers(m, col, light=None):
    return layer(m, mix(col, WHITE, 0.25), mix(col, BLACK, 0.3), light or mix(col, WHITE, 0.55), mix(col, BLACK, 0.5), axis=(0.6, 0.8))


def pierrot_balloon(A, B):
    # 벌룬 퍼레이드: 가운데 빨간 풍선 강아지 (마디마다 꼬인 풍선 · 흰 반짝임) · 위오른쪽 둥근 풍선 둘 (금빛 · 청록 — 줄) · 위왼쪽에서 펑 터지는 풍선 (색종이)
    segs = [((11.0, 19.0), (19.5, 19.0), 4.0), ((10.6, 18.0), (8.6, 12.8), 3.4), ((8.4, 12.0), (4.0, 13.4), 3.2), ((9.2, 11.4), (11.2, 7.2), 2.6),
            ((10.8, 20.0), (9.8, 26.4), 2.8), ((13.2, 20.0), (13.8, 26.4), 2.8), ((18.0, 20.0), (17.6, 26.4), 2.8), ((20.2, 20.0), (21.4, 26.2), 2.8),
            ((20.4, 17.6), (23.2, 13.0), 2.6)]
    dog = mask()
    twists = mask()
    for (p0, p1, w) in segs:
        dx, dy = p1[0] - p0[0], p1[1] - p0[1]
        L = math.hypot(dx, dy)
        ux, uy = dx / L, dy / L
        line(dog, [(p0[0] + ux * w * 0.3, p0[1] + uy * w * 0.3), (p1[0] - ux * w * 0.1, p1[1] - uy * w * 0.1)], w)
    gl = mask()
    for (x, y, r) in ((13.0, 17.9, 0.7), (16.0, 17.9, 0.6), (8.4, 15.0, 0.6), (5.6, 12.5, 0.6)):
        disc(gl, x, y, r)
    eye = mask()
    disc(eye, 7.0, 12.4, 0.65)
    b1 = mask()
    ellipse(b1, 24.5, 6.8, 3.6, 4.4)
    poly(b1, [(23.7, 11.4), (25.3, 11.4), (24.5, 10.6)])
    b2 = mask()
    ellipse(b2, 28.4, 13.2, 2.8, 3.4)
    poly(b2, [(27.8, 16.9), (29.0, 16.9), (28.4, 16.2)])
    strings = mask()
    line(strings, [(24.5, 11.8), (23.6, 14.0), (25.0, 16.0), (24.0, 18.5)], 0.7)
    line(strings, [(28.4, 17.2), (27.6, 19.5), (28.6, 21.6)], 0.7)
    shine = mask()
    ellipse(shine, 23.2, 5.2, 0.9, 1.3)
    ellipse(shine, 27.5, 12.0, 0.7, 1.0)
    pop = mask()
    star(pop, 5.5, 5.0, 4.4, 0.22, 20)
    conf = [mask(), mask(), mask()]
    for k, (x, y, a) in enumerate(((11.0, 3.0, 20), (2.5, 11.0, -30), (12.0, 8.5, 60), (2.0, 2.5, 10), (9.0, 1.6, -50), (15.5, 4.0, 40))):
        r = math.radians(a)
        poly(conf[k % 3], [(x + math.cos(r) * 1.1 - math.sin(r) * 0.5, y + math.sin(r) * 1.1 + math.cos(r) * 0.5),
                           (x - math.cos(r) * 1.1 - math.sin(r) * 0.5, y - math.sin(r) * 1.1 + math.cos(r) * 0.5),
                           (x - math.cos(r) * 1.1 + math.sin(r) * 0.5, y - math.sin(r) * 1.1 - math.cos(r) * 0.5),
                           (x + math.cos(r) * 1.1 + math.sin(r) * 0.5, y + math.sin(r) * 1.1 - math.cos(r) * 0.5)])
    subject = stack(layer(strings, mix(B, WHITE, 0.3), mix(B, GOLD_LO, 0.3)), balloon_layers(dog, A), layer(gl, WHITE, WHITE), layer(eye, (40, 24, 60), (20, 12, 36)),
                    balloon_layers(b2, CIRCUS_TEAL), balloon_layers(b1, GOLD), layer(shine, WHITE, WHITE), layer(pop, WHITE, mix(B, WHITE, 0.3)),
                    layer(conf[0], mix(A, WHITE, 0.2), A), layer(conf[1], GOLD_HI, GOLD), layer(conf[2], mix(CIRCUS_TEAL, WHITE, 0.3), CIRCUS_TEAL))
    del twists
    return finish(subject, [glow(dog, A, 1.6, 0.8), glow(lighter(b1, b2), GOLD, 1.4, 0.7), glow(pop, B, 1.4, 1.0)], circus_back(A, B))


def pierrot_doll(A, B):
    # 할루시네이트: 위의 나무 십자 손잡이에서 내려온 줄에 매달린 커다란 광대 인형 (할리퀸 몸 · 주름 깃 · 흰 장갑 · 말린 신) · 오른손에 높이 든 커다란 뿅망치 (빨강 · 금빛 띠)
    bar = mask()
    line(bar, [(4.0, 2.6), (18.0, 2.6)], 1.5)
    line(bar, [(11.0, 0.8), (11.0, 6.0)], 1.3)
    strings = mask()
    line(strings, [(4.6, 3.2), (6.2, 20.0)], 0.7)
    line(strings, [(17.4, 3.2), (18.6, 15.0)], 0.7)
    line(strings, [(11.0, 6.0), (11.6, 8.6)], 0.7)
    c = clown(11.8, 12.2, 3.5, 4)
    torso = mask()
    poly(torso, [(8.6, 16.4), (15.4, 16.4), (16.8, 25.4), (7.4, 25.4)])
    h1, h2 = harlequin(torso, 12.0, 16.4, 1.7, 2.25)
    ruff = mask()
    pts = []
    for i in range(9):
        x = 8.0 + 8.0 * i / 8
        pts.append((x, 15.6 if i % 2 == 0 else 17.6))
    line(ruff, pts, 1.2)
    arms = mask()
    line(arms, [(9.0, 17.6), (6.2, 20.6)], 2.0)
    line(arms, [(15.0, 17.6), (18.8, 15.4)], 2.0)
    gloves = mask()
    disc(gloves, 6.0, 21.0, 1.35)
    disc(gloves, 19.4, 15.0, 1.35)
    legs = mask()
    line(legs, [(9.6, 25.0), (8.8, 29.2)], 2.3)
    line(legs, [(14.6, 25.0), (15.6, 29.2)], 2.3)
    shoes = mask()
    tongue(shoes, (9.6, 29.8), (6.0, 30.6), (5.4, 28.6), 1.8, 0.7)
    tongue(shoes, (14.8, 29.8), (18.6, 30.6), (19.2, 28.6), 1.8, 0.7)
    handle = mask()
    line(handle, [(19.4, 15.0), (24.6, 8.4)], 1.2)
    hd = (24.8, 8.0)
    ux, uy = 0.62, -0.78
    px, py = 0.78, 0.62
    head = mask()
    L, T = 4.6, 2.6
    poly(head, [(hd[0] + px * L + ux * T, hd[1] + py * L + uy * T), (hd[0] - px * L + ux * T, hd[1] - py * L + uy * T),
                (hd[0] - px * L - ux * T, hd[1] - py * L - uy * T), (hd[0] + px * L - ux * T, hd[1] + py * L - uy * T)])
    bands = mask()
    for s in (-3.0, 3.0):
        poly(bands, [(hd[0] + px * (s + 0.6) + ux * (T + 0.3), hd[1] + py * (s + 0.6) + uy * (T + 0.3)), (hd[0] + px * (s - 0.6) + ux * (T + 0.3), hd[1] + py * (s - 0.6) + uy * (T + 0.3)),
                     (hd[0] + px * (s - 0.6) - ux * (T + 0.3), hd[1] + py * (s - 0.6) - uy * (T + 0.3)), (hd[0] + px * (s + 0.6) - ux * (T + 0.3), hd[1] + py * (s + 0.6) - uy * (T + 0.3))])
    sp = mask()
    star(sp, 29.0, 15.0, 2.6, 0.22, 0)
    sleeve = (mix(A, WHITE, 0.15), mix(A, BLACK, 0.3))
    subject = stack(layer(strings, mix(B, WHITE, 0.5), mix(B, WHITE, 0.2)), layer(bar, (196, 132, 70), (120, 74, 36), (232, 180, 110), (84, 50, 24)),
                    layer(legs, *sleeve), layer(shoes, mix(A, BLACK, 0.2), mix(A, BLACK, 0.5), mix(A, WHITE, 0.3), None), *harlequin_layers(h1, h2, A, B),
                    layer(arms, *sleeve), layer(gloves, WHITE, (220, 214, 230)), layer(ruff, WHITE, mix(B, WHITE, 0.3)), *clown_layers(c, A, B),
                    layer(handle, mix(B, WHITE, 0.2), mix(B, GOLD_LO, 0.4)), layer(head, mix(A, WHITE, 0.3), mix(A, BLACK, 0.3), mix(A, WHITE, 0.55), mix(A, BLACK, 0.5),
                    axis=(0.6, 0.8)), layer(bands, *SPRING), layer(sp, WHITE, mix(B, WHITE, 0.3)))
    return finish(subject, [glow(head, A, 1.6, 0.8), glow(strings, B, 1.0, 0.6), glow(c["face"], B, 1.4, 0.5)], circus_back(A, B))


def firework(cx, cy, r, n, w0, w1, bead, rot=0.0):
    """불꽃놀이 한 송이 — (살 둘 (번갈아), 끝 구슬 둘)"""
    spokes, beads = [mask(), mask()], [mask(), mask()]
    for i in range(n):
        a = math.radians(rot + i * 360.0 / n)
        k = i % 2
        tapered(spokes[k], [(cx + math.cos(a) * r * 0.3, cy + math.sin(a) * r * 0.3), (cx + math.cos(a) * r * 0.82, cy + math.sin(a) * r * 0.82)], w0, w1)
        if bead:
            disc(beads[k], cx + math.cos(a) * r, cy + math.sin(a) * r, bead)
    return spokes, beads


def pierrot_ult(A, B):
    # 그랜드 피날레: 아래 양쪽의 커다란 깜짝 상자 둘 (할리퀸 · 바깥으로 젖힌 뚜껑) · 상자에서 솟는 불꽃 줄기 (금빛) → 위 가운데에서 크게 터지는 불꽃놀이 (빨강 · 금빛 살 · 끝 구슬) ·
    # 양옆 작은 불꽃 (청록 · 금빛)
    lbox, _ = jack_box(1.5, 23.5, 11.5, 31.0, -1, A, B, lid_len=5.5)
    rbox, _ = jack_box(20.5, 23.5, 30.5, 31.0, 1, A, B, lid_len=5.5)
    trails = mask()
    tongue(trails, (6.5, 22.0), (6.8, 18.5), (8.6, 15.4), 0.3, 1.5)
    tongue(trails, (25.5, 22.0), (25.2, 18.5), (23.4, 15.4), 0.3, 1.5)
    heads = mask()
    star(heads, 8.9, 14.9, 2.2, 0.26, 0)
    star(heads, 23.1, 14.9, 2.2, 0.26, 0)
    spokes, beads = firework(16.0, 8.6, 8.0, 8, 0.8, 2.0, 1.15, 22.5)
    ctr = mask()
    star(ctr, 16.0, 8.6, 3.8, 0.24, 0)
    tsp, _ = firework(4.4, 5.0, 4.0, 6, 0.5, 1.3, 0)
    gsp = mask()
    star(gsp, 28.0, 4.6, 2.8, 0.24, 0)
    subject = stack(*lbox, *rbox, layer(trails, WHITE, GOLD_HI), layer(heads, WHITE, GOLD_HI), layer(spokes[0], mix(A, WHITE, 0.25), A), layer(spokes[1], GOLD_HI, GOLD),
                    layer(beads[0], mix(A, WHITE, 0.4), A), layer(beads[1], WHITE, GOLD_HI), layer(lighter(*tsp), mix(CIRCUS_TEAL, WHITE, 0.4), CIRCUS_TEAL),
                    layer(ctr, WHITE, mix(B, WHITE, 0.4)), layer(gsp, WHITE, GOLD_HI))
    return finish(subject, [glow(lighter(*spokes, *beads), A, 2.2, 1.0), glow(lighter(trails, heads), GOLD, 1.2, 0.8), glow(lighter(*tsp), CIRCUS_TEAL, 1.2, 0.8)],
                  circus_back(A, B))


# ------------------------------------------------------------ 스톰 랜서 (빛: 옥빛 바람 → 흰빛 — 짙은 옥빛 폭풍 바탕) — 2026-11-06

GALE_NIGHT = (2, 16, 16)


def gale_back(A, B):
    return backdrop(mix(A, GALE_NIGHT, 0.86), mix((20, 90, 80), A, 0.3))


def gale_spear(tail, tip, A, B, head=5.0, hw=1.8, shaft=1.2):
    """옥빛 자루 · 흰 창날 (스톰 랜서)"""
    sh, bl = _spear(tail, tip, head, hw, shaft)
    return [layer(sh, mix(A, WHITE, 0.2), mix(A, (0, 0, 0), 0.45)), layer(bl, WHITE, mix(A, WHITE, 0.45), WHITE, mix(A, (0, 0, 0), 0.3), axis=(0.7, 0.7))], bl


def swirl_mask(cx, cy, R, arms=3, w=1.4, turn=1.6, rot=0.0):
    """바람 소용돌이: 가운데로 감기는 팔 arms 개 (바깥이 굵고 눈 쪽으로 가늚)"""
    m = mask()
    for k in range(arms):
        pts = []
        for i in range(14):
            t = i / 13
            r = R * (1 - t) + 1.0 * t
            a = rot + k * 2 * math.pi / arms + turn * t * math.pi
            pts.append((cx + math.cos(a) * r, cy + math.sin(a) * r))
        for i in range(len(pts) - 1):
            line(m, [pts[i], pts[i + 1]], w * (1 - i / 14) + 0.4)
    return m


def wind_lines(pts_list, w=0.9):
    m = mask()
    for pts in pts_list:
        line(m, pts, w)
    return m


def stormlancer_cross(A, B):
    # 크로스 게일: 왼쪽 위 · 왼쪽 아래에서 비껴 찌른 바람 창 둘이 오른쪽 가운데에서 엇갈림 · 엇갈린 자리의 소용돌이 · X 번쩍 · 지나간 바람 줄
    fp = (22.5, 16.0)
    layers, glows = [], []
    for (tail, tip) in (((1.5, 4.0), (27.5, 22.5)), ((1.5, 28.0), (27.5, 9.5))):
        ls, bl = gale_spear(tail, tip, A, B, head=5.0, hw=1.7, shaft=1.1)
        layers += ls
        glows.append(glow(bl, B, 1.2, 0.8))
    trail = wind_lines([[(0.5, 9.0), (8.0, 12.0)], [(0.5, 23.0), (8.0, 20.0)], [(3.0, 16.0), (10.0, 16.0)]], 0.8)
    sw = swirl_mask(fp[0], fp[1], 7.0, arms=3, w=1.2, turn=1.4, rot=0.4)
    xf = mask()
    star(xf, fp[0], fp[1], 5.0, 0.16, 45)
    star(xf, fp[0], fp[1], 2.6, 0.22, 0)
    subject = stack(layer(trail, mix(A, WHITE, 0.4), A, None, None, axis=(1, 0)), layer(sw, mix(A, WHITE, 0.4), A, WHITE, None), *layers, layer(xf, WHITE, B))
    return finish(subject, glows + [glow(sw, A, 1.6, 0.9), glow(xf, A, 1.8, 1.0)], gale_back(A, B))


def stormlancer_drive(A, B):
    # 게일 드라이브: 왼쪽에서 오른쪽으로 꿰뚫고 지나간 창 (오른쪽 끝) · 지나온 길의 바람 줄기 · 길 위의 적 셋 (어두운 덩이 — 바람이 감김) · 위로 휘어 되돌아오는 화살 (다시 누름)
    ls, bl = gale_spear((15.0, 17.5), (31.0, 17.5), A, B, head=5.0, hw=1.9, shaft=1.3)
    trail = wind_lines([[(1.0, 14.5), (16.0, 15.5)], [(2.5, 18.0), (17.0, 18.0)], [(1.0, 21.5), (16.0, 20.0)]], 1.0)
    foes = mask()
    for (x, y) in ((6.0, 18.0), (11.5, 18.0)):
        disc(foes, x, y - 2.0, 2.0)
        poly(foes, [(x - 2.4, y + 4.0), (x - 1.6, y - 0.5), (x + 1.6, y - 0.5), (x + 2.4, y + 4.0)])
    marks = mask()
    for (x, y) in ((6.0, 17.0), (11.5, 17.0)):
        crescent(marks, x, y, 3.6, 0.9, 200, 340)
    back = mask()
    crescent(back, 16.0, 13.0, 10.5, 1.8, 200, 340)
    head = mask()
    poly(head, [(5.0, 9.0), (8.6, 6.0), (9.4, 11.0)])
    subject = stack(layer(trail, mix(A, WHITE, 0.4), A, None, None, axis=(1, 0)), layer(foes, (40, 56, 60), (14, 22, 26)), layer(marks, WHITE, A),
                    layer(back, WHITE, mix(A, WHITE, 0.3)), layer(head, WHITE, mix(A, WHITE, 0.3)), *ls)
    return finish(subject, [glow(bl, B, 1.2, 0.8), glow(lighter(trail, marks), A, 1.4, 0.8), glow(lighter(back, head), A, 1.2, 0.7)], gale_back(A, B))


def stormlancer_drill(A, B):
    # 템페스트 드릴: 왼쪽 아래에서 오른쪽 위로 겨눈 창 · 창을 감싸며 끝으로 갈수록 가늘어지는 바람 드릴 (감긴 띠 다섯) · 창끝 번쩍
    ox, oy, tx, ty = 2.5, 27.5, 29.5, 4.5
    L = math.hypot(tx - ox, ty - oy)
    ux, uy = (tx - ox) / L, (ty - oy) / L
    px, py = -uy, ux
    drill = mask()
    for k in range(6):
        t0 = 0.18 + k * 0.13
        t1 = t0 + 0.1
        w0 = 7.0 * (1 - t0) + 1.0
        w1 = 7.0 * (1 - t1) + 1.0
        a = (ox + ux * L * t0 + px * w0, oy + uy * L * t0 + py * w0)
        b = (ox + ux * L * t1 - px * w1, oy + uy * L * t1 - py * w1)
        c = (ox + ux * L * (t0 + t1) / 2 + px * 0.3, oy + uy * L * (t0 + t1) / 2 + py * 0.3)
        line(drill, [a, c, b], 1.5)
    edge = mask()
    for s in (1, -1):
        line(edge, [(ox + ux * L * 0.15 + px * s * 7.2, oy + uy * L * 0.15 + py * s * 7.2), (tx - ux * 1.0, ty - uy * 1.0)], 0.7)
    ls, bl = gale_spear((ox, oy), (tx, ty), A, B, head=5.5, hw=1.8, shaft=1.2)
    sp = mask()
    star(sp, tx - 0.5, ty + 0.5, 4.0, 0.18, 30)
    subject = stack(layer(edge, mix(A, WHITE, 0.3), A, None, None), layer(drill, WHITE, A, WHITE, mix(A, (0, 0, 0), 0.3)), *ls, layer(sp, WHITE, B))
    return finish(subject, [glow(drill, A, 1.8, 1.0), glow(bl, B, 1.2, 0.8), glow(sp, A, 1.6, 1.0)], gale_back(A, B))


def stormlancer_rend(A, B):
    # 렌딩 게일: 가운데 어두운 적 몸에 비스듬히 박힌 바람 창 다섯 · 창마다 바깥으로 뽑히는 줄 · 몸 둘레 바람 소용돌이 · 아래 번쩍
    foe = mask()
    disc(foe, 16.0, 11.0, 3.6)
    poly(foe, [(10.5, 27.5), (12.0, 15.0), (20.0, 15.0), (21.5, 27.5)])
    sw = swirl_mask(16.0, 19.0, 11.5, arms=2, w=1.1, turn=1.0, rot=0.6)
    layers, glows = [], []
    pulls = mask()
    for ang in (-150, -110, -60, -20, 20):
        a = math.radians(ang)
        tip = (16.0 + math.cos(a) * 2.0, 19.0 + math.sin(a) * 4.0)
        tail = (16.0 + math.cos(a) * 13.0, 19.0 + math.sin(a) * 13.0)
        ls, bl = gale_spear(tail, tip, A, B, head=3.6, hw=1.3, shaft=0.9)
        layers += ls
        glows.append(glow(bl, B, 1.0, 0.7))
        line(pulls, [(16.0 + math.cos(a) * 14.0, 19.0 + math.sin(a) * 14.0), (16.0 + math.cos(a) * 16.5, 19.0 + math.sin(a) * 16.5)], 0.9)
    subject = stack(layer(sw, mix(A, WHITE, 0.3), A, None, None), layer(foe, (44, 60, 64), (12, 18, 22)), *layers, layer(pulls, WHITE, A))
    return finish(subject, glows + [glow(sw, A, 1.4, 0.8), glow(pulls, A, 1.2, 0.8)], gale_back(A, B))


def stormlancer_ult(A, B):
    # 아이 오브 더 스톰: 오른쪽에 솟은 거대한 회오리 (위로 넓어지는 띠 일곱 · 가운데 눈) · 왼쪽 아래에서 회오리 한가운데로 내지른 큰 창 · 눈의 번쩍 · 위 먹구름
    cx = 20.0
    tw = mask()
    for i in range(7):
        y = 28.5 - i * 3.7
        rx = 2.0 + i * 1.5
        crescent(tw, cx + math.sin(i * 1.1) * 0.8, y, rx, 1.1, 200 if i % 2 else 180, 340 if i % 2 else 360)
    cloud = mask()
    for (x, y, r) in ((11.0, 3.0, 3.4), (17.0, 2.0, 3.8), (24.0, 2.5, 3.6), (29.5, 3.5, 3.0)):
        disc(cloud, x, y, r)
    eye = swirl_mask(cx, 15.5, 4.6, arms=3, w=1.0, turn=1.2, rot=0.2)
    ls, bl = gale_spear((1.0, 30.0), (cx - 0.5, 16.0), A, B, head=6.0, hw=2.4, shaft=1.6)
    sp = mask()
    star(sp, cx, 15.5, 5.4, 0.16, 20)
    grey = (40, 70, 72)
    subject = stack(layer(cloud, mix(grey, WHITE, 0.25), mix(grey, (0, 0, 0), 0.4), mix(grey, WHITE, 0.45), None), layer(tw, mix(A, WHITE, 0.45), A, WHITE, None),
                    layer(eye, WHITE, A), *ls, layer(sp, WHITE, B))
    return finish(subject, [glow(tw, A, 1.8, 1.0), glow(bl, B, 1.2, 0.8), glow(sp, A, 1.8, 1.0)], gale_back(A, B))


# ------------------------------------------------------------ 드라군 (빛: 붉은 용 진홍 → 불꽃 주황 — 짙은 숯불 밤 바탕 · 불은 주홍) — 2026-11-06

WYRM_NIGHT = (22, 8, 5)
EMBER = (255, 92, 26)
EMBER_HI = (255, 220, 120)


def wyrm_back(A, B):
    return backdrop(mix(A, WYRM_NIGHT, 0.86), mix((70, 22, 10), A, 0.3))


def wyrm_spear(tail, tip, A, B, head=5.0, hw=1.9, shaft=1.3):
    """검붉은 자루 · 불꽃 창날 (드라군)"""
    sh, bl = _spear(tail, tip, head, hw, shaft)
    return [layer(sh, mix(A, (40, 10, 6), 0.35), mix(A, (0, 0, 0), 0.6)), layer(bl, WHITE, B, WHITE, mix(A, (0, 0, 0), 0.25), axis=(0.7, 0.7))], bl


def flame_mask(cx, base, h, w):
    """서 있는 불꽃 (아래가 둥글고 위로 뾰족)"""
    m = mask()
    pts = []
    for i in range(13):
        t = i / 12
        y = base - h * t
        ww = w * (math.sin(math.pi * min(1.0, 0.15 + t * 0.95)) ** 0.8) * (1 - t * 0.85)
        pts.append((cx + ww, y))
    pts2 = [(cx - (x - cx), y) for (x, y) in pts[::-1]]
    poly(m, pts + pts2)
    return m


def dragon_mask(cx, cy, s, dive=False):
    """용의 혼 (앞모습 — 날개를 편 용): 몸 · 목 · 머리 · 날개 둘 · 꼬리 (s = 크기)"""
    m = mask()
    sg = -1 if dive else 1
    disc(m, cx, cy, 1.6 * s)
    line(m, [(cx, cy), (cx, cy - sg * 3.6 * s)], 1.6 * s)
    poly(m, [(cx - 1.2 * s, cy - sg * 3.4 * s), (cx, cy - sg * 5.6 * s), (cx + 1.2 * s, cy - sg * 3.4 * s)])
    for hs in (-1, 1):
        line(m, [(cx + hs * 0.7 * s, cy - sg * 3.8 * s), (cx + hs * 1.8 * s, cy - sg * 4.6 * s)], 0.5 * s)
    line(m, [(cx, cy + sg * 1.0 * s), (cx + 1.2 * s, cy + sg * 3.4 * s), (cx - 0.6 * s, cy + sg * 5.0 * s), (cx + 0.6 * s, cy + sg * 6.2 * s)], 0.9 * s)
    for side in (-1, 1):
        sx, sy = cx + side * 1.0 * s, cy - sg * 1.0 * s
        lift = -1.0 if not dive else 1.0
        wrist = (sx + side * 3.4 * s, sy + lift * 3.0 * s)
        tips = [(sx + side * 7.4 * s, sy + lift * 4.6 * s), (sx + side * 7.8 * s, sy + lift * 1.0 * s), (sx + side * 6.4 * s, sy - lift * 2.2 * s)]
        hip = (cx + side * 0.6 * s, cy + sg * 1.8 * s)
        poly(m, [(sx, sy), wrist, tips[0], (sx + side * 5.6 * s, sy + lift * 2.0 * s), tips[1], (sx + side * 5.0 * s, sy - lift * 0.4 * s), tips[2],
                 (sx + side * 3.0 * s, sy - lift * 1.8 * s), hip])
    return m


def dragon_bones(cx, cy, s, dive=False):
    m = mask()
    sg = -1 if dive else 1
    for side in (-1, 1):
        sx, sy = cx + side * 1.0 * s, cy - sg * 1.0 * s
        lift = -1.0 if not dive else 1.0
        wrist = (sx + side * 3.4 * s, sy + lift * 3.0 * s)
        line(m, [(sx, sy), wrist], 0.45 * s)
        for tp in ((sx + side * 7.4 * s, sy + lift * 4.6 * s), (sx + side * 7.8 * s, sy + lift * 1.0 * s), (sx + side * 6.4 * s, sy - lift * 2.2 * s)):
            line(m, [wrist, tp], 0.3 * s)
    line(m, [(cx, cy - sg * 4.6 * s), (cx, cy + sg * 2.0 * s)], 0.35 * s)
    return m


def dragoon_tail(A, B):
    # 웜테일: 아래 둘레를 휩쓴 큰 고리 호 (자루 자국) · 위에서 거꾸로 내리꽂는 창 · 꽂힌 자리 번쩍 · 위로 띄워진 적 둘 (작은 덩이)
    sweep = mask()
    crescent(sweep, 16.0, 26.0, 13.5, 2.6, 160, 380)
    foes = mask()
    for (x, y) in ((6.0, 12.0), (26.0, 11.0)):
        disc(foes, x, y, 1.9)
        poly(foes, [(x - 2.0, y + 4.6), (x - 1.4, y + 0.6), (x + 1.4, y + 0.6), (x + 2.0, y + 4.6)])
    lifts = wind_lines([[(6.0, 22.0), (6.0, 18.0)], [(26.0, 21.0), (26.0, 17.0)]], 0.8)
    ls, bl = wyrm_spear((16.0, 1.5), (16.0, 25.5), A, B, head=6.0, hw=2.2, shaft=1.4)
    hit = mask()
    star(hit, 16.0, 26.5, 5.6, 0.16, 0)
    subject = stack(layer(sweep, mix(A, WHITE, 0.35), mix(A, B, 0.4), WHITE, None, axis=(1, 0)), layer(foes, (60, 44, 60), (20, 12, 22)), layer(lifts, WHITE, A),
                    *ls, layer(hit, WHITE, A))
    return finish(subject, [glow(sweep, A, 1.6, 0.9), glow(bl, A, 1.2, 0.8), glow(hit, EMBER, 1.8, 1.0)], wyrm_back(A, B))


def dragoon_jump(A, B):
    # 하이 점프: 왼쪽 아래에서 곧장 솟구친 금빛 자취 (위로) · 하늘의 작은 용의 혼 · 오른쪽 아래 겨눈 고리로 비스듬히 내리꽂는 창 (불꽃 꼬리)
    rise = wind_lines([[(5.0, 30.0), (5.0, 11.0)], [(2.6, 28.0), (2.6, 17.0)], [(7.4, 28.0), (7.4, 17.0)]], 0.55)
    dg = dragon_mask(7.0, 6.0, 0.8)
    target = mask()
    d = ImageDraw.Draw(target)
    d.ellipse([P(17.0, 26.0), P(31.0, 31.0)], fill=255)
    d.ellipse([P(19.0, 27.2), P(29.0, 29.8)], fill=0)
    trail = mask()
    line(trail, [(9.0, 6.0), (16.0, 14.0)], 2.6)
    line(trail, [(10.0, 9.0), (17.0, 16.5)], 1.2)
    ls, bl = wyrm_spear((12.0, 9.5), (23.5, 27.5), A, B, head=6.0, hw=2.2, shaft=1.4)
    hit = mask()
    star(hit, 24.0, 28.5, 4.4, 0.18, 0)
    subject = stack(layer(rise, WHITE, A, None, None), layer(dg, mix(A, WHITE, 0.4), A, WHITE, None), layer(trail, EMBER_HI, EMBER), layer(target, mix(A, WHITE, 0.3), A),
                    *ls, layer(hit, WHITE, A))
    return finish(subject, [glow(rise, A, 1.4, 0.8), glow(dg, A, 1.4, 0.9), glow(trail, EMBER, 1.6, 0.9), glow(hit, EMBER, 1.6, 1.0)], wyrm_back(A, B))


def dragoon_impale(A, B):
    # 임페일: 왼쪽 아래에서 위로 높이 치켜든 창 · 창끝에 꿰인 어두운 적 · 오른쪽으로 크게 휘어 땅으로 내리꽂는 화살 호 · 오른쪽 아래 땅의 충돌 (번쩍 · 금)
    ls, bl = wyrm_spear((6.0, 30.0), (12.0, 5.0), A, B, head=5.4, hw=2.0, shaft=1.3)
    foe = mask()
    disc(foe, 12.6, 4.0, 2.4)
    poly(foe, [(9.0, 12.0), (10.4, 6.0), (15.0, 6.0), (16.4, 12.0)])
    arc = mask()
    crescent(arc, 20.0, 16.0, 10.5, 2.0, 230, 395)
    head = mask()
    poly(head, [(27.0, 24.0), (31.0, 21.0), (31.0, 27.5)])
    ground = mask()
    poly(ground, [(14.0, 29.5), (31.5, 29.5), (31.5, 31.0), (14.0, 31.0)])
    hit = mask()
    star(hit, 26.0, 27.5, 5.6, 0.16, 0)
    crack = wind_lines([[(26.0, 29.5), (21.5, 31.5)], [(26.0, 29.5), (30.5, 31.5)]], 0.8)
    subject = stack(layer(ground, mix(B, (40, 20, 20), 0.5), mix(B, (0, 0, 0), 0.6)), layer(arc, WHITE, A, WHITE, None), layer(head, WHITE, A), *ls,
                    layer(foe, (70, 50, 70), (24, 14, 26)), layer(crack, WHITE, EMBER), layer(hit, WHITE, EMBER))
    return finish(subject, [glow(arc, A, 1.4, 0.8), glow(bl, A, 1.2, 0.8), glow(hit, EMBER, 2.0, 1.0)], wyrm_back(A, B))


def dragoon_breath(A, B):
    # 드래곤 브레스: 왼쪽 위 용의 머리 (옆모습 — 뿔 · 벌린 턱) · 입에서 오른쪽 아래로 부채꼴로 퍼지는 불길 (불꽃 혀 · 덩이) · 아래 땅의 작은 불꽃
    head = mask()
    poly(head, [(1.0, 6.0), (5.0, 3.0), (10.5, 4.0), (14.0, 6.6), (10.0, 8.0), (14.0, 10.0), (9.0, 11.6), (4.0, 12.0), (1.0, 10.0)])
    horn = mask()
    line(horn, [(5.5, 3.6), (2.0, 0.5)], 1.2)
    line(horn, [(8.0, 3.6), (6.0, 0.4)], 1.0)
    eye = mask()
    disc(eye, 8.4, 5.6, 0.7)
    fire = mask()
    for i in range(6):
        a = math.radians(14 + i * 9)
        r0, r1 = 3.0, 17.0 + (i % 2) * 4.0
        x0, y0 = 13.5 + math.cos(a) * r0, 8.6 + math.sin(a) * r0
        x1, y1 = 13.5 + math.cos(a) * r1, 8.6 + math.sin(a) * r1
        line(fire, [(x0, y0), (x1, y1)], 1.6 + i * 0.3)
    blobs = mask()
    for (x, y, r) in ((22.0, 17.0, 3.2), (27.0, 22.0, 3.6), (19.0, 22.5, 2.8), (28.0, 14.5, 2.4)):
        disc(blobs, x, y, r)
    hot = mask()
    for (x, y, r) in ((21.5, 17.0, 1.6), (26.5, 22.0, 1.8)):
        disc(hot, x, y, r)
    small = lighter(flame_mask(10.0, 31.0, 6.0, 2.2), flame_mask(16.0, 31.0, 4.5, 1.8))
    subject = stack(layer(fire, EMBER_HI, EMBER), layer(blobs, mix(EMBER, A, 0.5), EMBER, EMBER_HI, None), layer(hot, WHITE, EMBER_HI),
                    layer(small, EMBER_HI, EMBER), layer(head, mix(A, WHITE, 0.3), mix(A, B, 0.45), WHITE, mix(B, (0, 0, 0), 0.4)), layer(horn, WHITE, A), layer(eye, WHITE, B))
    return finish(subject, [glow(lighter(fire, blobs), EMBER, 2.0, 1.0), glow(head, A, 1.2, 0.7)], wyrm_back(A, B))


def dragoon_ult(A, B):
    # 드래곤폴: 위에서 내리꽂는 거대한 금빛 용의 혼 (머리가 아래 · 날개를 위로) · 뒤로 끌리는 불꽃 줄 · 아래 큰 충돌 (번쩍) · 양옆 불기둥
    dg = dragon_mask(16.0, 12.0, 1.55, dive=True)
    bones = dragon_bones(16.0, 12.0, 1.55, dive=True)
    streaks = wind_lines([[(10.0, 0.5), (11.0, 5.0)], [(16.0, 0.0), (16.0, 3.5)], [(22.0, 0.5), (21.0, 5.0)]], 0.9)
    ground = mask()
    poly(ground, [(0.5, 29.5), (31.5, 29.5), (31.5, 31.5), (0.5, 31.5)])
    hit = mask()
    star(hit, 16.0, 26.5, 7.6, 0.14, 0)
    star(hit, 16.0, 26.5, 4.0, 0.2, 45)
    pillars = lighter(flame_mask(4.0, 30.0, 11.0, 2.4), flame_mask(28.0, 30.0, 11.0, 2.4), flame_mask(9.0, 30.0, 6.0, 1.8), flame_mask(23.0, 30.0, 6.0, 1.8))
    subject = stack(layer(ground, mix(B, (40, 20, 20), 0.5), mix(B, (0, 0, 0), 0.6)), layer(pillars, EMBER_HI, EMBER, WHITE, None), layer(streaks, EMBER_HI, EMBER),
                    layer(dg, mix(A, WHITE, 0.35), A, WHITE, mix(A, B, 0.6)), layer(bones, WHITE, mix(A, WHITE, 0.5)), layer(hit, WHITE, A))
    return finish(subject, [glow(dg, A, 1.8, 1.0), glow(pillars, EMBER, 1.8, 1.0), glow(hit, EMBER, 2.2, 1.0)], wyrm_back(A, B))


# ------------------------------------------------------------ 소울 리퍼 (빛: 영혼 하늘빛 → 짙은 남청 — 짙은 남청 밤 바탕 · 혼불은 흰 하늘빛) — 2026-11-06

SOUL_NIGHT = (3, 8, 18)


def soul_back(A, B):
    return backdrop(mix(B, SOUL_NIGHT, 0.72), mix(B, (24, 70, 120), 0.4))


def soul_scythe(hand_lo, top, A, B, blade=12.0, bw=3.2, side=1, shaft=1.5):
    """검푸른 자루 · 영혼빛 날 (소울 리퍼)"""
    sh, bl, edge = _scythe(hand_lo, top, blade=blade, bw=bw, side=side, shaft=shaft)
    return [layer(sh, mix(B, (60, 80, 110), 0.4), mix(B, (0, 0, 0), 0.55), mix(B, WHITE, 0.3), None),
            layer(bl, mix(A, WHITE, 0.55), mix(A, B, 0.35), WHITE, mix(B, (0, 0, 0), 0.3), axis=(1, 1)), layer(edge, WHITE, WHITE)], bl


def soulreaper_crescent(A, B):
    # 리핑 크레센트: 가운데 낫 · 몸 둘레를 두 바퀴 휘감는 초승달 고리 둘 · 왼쪽의 내달린 줄 · 빨려 드는 혼불 둘
    rings = mask()
    crescent(rings, 17.0, 17.0, 13.5, 2.8, -150, 120)
    crescent(rings, 17.0, 17.0, 9.5, 2.0, 30, 290)
    dash = wind_lines([[(1.0, 12.0), (7.0, 12.0)], [(0.5, 17.0), (5.5, 17.0)], [(1.5, 22.0), (6.5, 22.0)]], 0.8)
    ss, bl = soul_scythe((22.5, 28.5), (14.0, 5.0), A, B, blade=10.0, bw=3.0, side=1, shaft=1.4)
    s1 = _soul(28.0, 9.0, 3.0, 5.0, -1.0)
    s2 = _soul(5.5, 30.0, 2.8, 4.6, 1.0)
    subject = stack(layer(dash, WHITE, A, None, None, axis=(1, 0)), layer(rings, mix(A, WHITE, 0.45), A, WHITE, None, axis=(1, -1)), *ss,
                    layer(lighter(s1, s2), WHITE, A))
    return finish(subject, [glow(rings, A, 1.8, 1.0), glow(lighter(s1, s2), A, 1.4, 0.9)], soul_back(A, B))


def soulreaper_trespass(A, B):
    # 엄브럴 트레스패스: 검은 적 그림자 (빛 금이 쩍쩍 갈라짐) · 그 몸을 왼쪽 아래에서 오른쪽 위로 찢고 나가는 큰 베어 올림 · 등 뒤로 흩어지는 혼불
    foe = mask()
    disc(foe, 13.0, 10.0, 4.4)
    poly(foe, [(5.0, 30.0), (7.0, 15.0), (19.0, 15.0), (21.0, 30.0)])
    cracks = mask()
    for pts in (((13.0, 18.0), (10.0, 22.0), (11.5, 26.0)), ((13.0, 18.0), (17.0, 21.0), (16.0, 25.5)), ((13.0, 18.0), (12.0, 13.5)), ((13.0, 10.0), (15.5, 8.0))):
        line(cracks, list(pts), 0.8)
    slash = mask()
    crescent(slash, 9.0, 26.0, 20.0, 3.6, -80, -10)
    sp = mask()
    star(sp, 13.0, 18.0, 4.6, 0.18, 20)
    s1 = _soul(27.5, 13.0, 3.0, 5.0, 1.0)
    s2 = _soul(24.0, 6.0, 2.4, 4.0, 1.4)
    subject = stack(layer(foe, (34, 36, 58), (8, 8, 20), (70, 80, 110), None), layer(cracks, WHITE, A), layer(slash, WHITE, A, WHITE, None, axis=(1, -1)),
                    layer(sp, WHITE, A), layer(lighter(s1, s2), WHITE, A))
    return finish(subject, [glow(cracks, A, 1.4, 1.0), glow(slash, A, 1.8, 1.0), glow(lighter(s1, s2), A, 1.2, 0.8)], soul_back(A, B))


def soulreaper_harvest(A, B):
    # 바운티풀 하베스트: 가운데 땅에 꽂은 낫 (날이 위에서 휨) · 날 끝에서 사방의 혼불 넷으로 뻗은 영혼 줄 · 땅의 금
    ground = mask()
    poly(ground, [(0.5, 28.5), (31.5, 28.5), (31.5, 31.5), (0.5, 31.5)])
    ss, bl = soul_scythe((16.0, 29.5), (16.0, 5.0), A, B, blade=11.0, bw=3.2, side=1, shaft=1.6)
    tethers = mask()
    knot = (16.0, 9.0)
    souls = []
    for (x, y, lean) in ((4.0, 8.0, 1.0), (28.0, 14.0, -1.0), (4.5, 24.0, 1.0), (27.5, 26.0, -1.0)):
        line(tethers, [knot, (x, y - 2.0)], 0.7)
        souls.append(_soul(x, y + 1.5, 3.0, 5.0, lean))
    sm = lighter(*souls)
    crack = wind_lines([[(16.0, 29.0), (11.0, 31.5)], [(16.0, 29.0), (21.5, 31.5)]], 0.7)
    hit = mask()
    star(hit, 16.0, 9.0, 3.6, 0.2, 0)
    subject = stack(layer(ground, mix(B, (30, 30, 40), 0.5), mix(B, (0, 0, 0), 0.6)), layer(tethers, WHITE, A), layer(crack, WHITE, A), *ss, layer(sm, WHITE, A),
                    layer(hit, WHITE, A))
    return finish(subject, [glow(tethers, A, 1.2, 0.9), glow(sm, A, 1.6, 1.0)], soul_back(A, B))


def soulreaper_scythe(A, B):
    # 스펙트럴 사이스 (2026-11-07 3판 — 랜턴 오브 소울즈 대신): 비스듬히 세운 낫 · 그 날을 감싸며 훨씬 크게 뻗은 반투명 영혼 낫날 (아래로 휜 큰 초승달) · 날로 빨려 드는 혼불 셋
    ss, bl = soul_scythe((7.0, 30.0), (19.0, 6.0), A, B, blade=10.0, bw=3.0, side=1, shaft=1.5)
    spectral = mask()
    crescent(spectral, 24.0, 22.0, 18.5, 4.6, -150, -62)
    rim = mask()
    crescent(rim, 24.0, 22.0, 18.5, 1.2, -150, -62, taper=False)
    souls = lighter(_soul(27.5, 14.0, 2.6, 4.4, -1.0), _soul(25.5, 27.5, 2.4, 4.0, -0.8), _soul(9.5, 13.0, 2.2, 3.6, 1.0))
    sp = mask()
    star(sp, 19.0, 6.0, 3.8, 0.2, 15)
    subject = stack(layer(spectral, mix(A, WHITE, 0.25), mix(B, A, 0.35), None, None, axis=(1, 1)), *ss, layer(rim, WHITE, A), layer(souls, WHITE, A), layer(sp, WHITE, A))
    return finish(subject, [glow(spectral, A, 2.2, 0.9), glow(souls, A, 1.4, 0.9), glow(bl, A, 1.2, 0.7)], soul_back(A, B))


def soulreaper_ult(A, B):
    # 페일 하베스트: 뒤의 커다란 두건 망령 사신 (빛나는 눈) · 그 낫이 앞을 크게 휩쓴 큰 고리 · 아래에서 솟는 혼불
    body, face = _hood(16.0, 2.0, 24.0, 26.0)
    face = mask()
    d = ImageDraw.Draw(face)
    d.ellipse([P(12.4, 6.4), P(19.6, 12.4)], fill=255)
    eyes = mask()
    disc(eyes, 14.5, 9.6, 1.0)
    disc(eyes, 17.5, 9.6, 1.0)
    sweep = mask()
    crescent(sweep, 16.0, 20.0, 14.5, 3.4, 10, 170)
    ss, bl = soul_scythe((5.0, 28.0), (6.0, 6.0), A, B, blade=9.0, bw=2.6, side=-1, shaft=1.3)
    souls = lighter(_soul(9.0, 31.0, 2.8, 4.6, 1.0), _soul(23.0, 31.0, 2.8, 4.6, -1.0), _soul(16.0, 31.5, 2.2, 3.6, 0.6))
    subject = stack(layer(body, mix(B, A, 0.3), mix(B, (0, 0, 0), 0.5), mix(A, WHITE, 0.2), None), layer(face, mix(B, (0, 0, 0), 0.75), mix(B, (0, 0, 0), 0.85)),
                    layer(eyes, WHITE, A), *ss, layer(sweep, WHITE, A, WHITE, None, axis=(1, 1)), layer(souls, WHITE, A))
    return finish(subject, [glow(body, A, 2.0, 0.7), glow(sweep, A, 1.8, 1.0), glow(eyes, A, 1.0, 1.0), glow(souls, A, 1.4, 0.9)], soul_back(A, B))


# ------------------------------------------------------------ 엑시큐셔너 (빛: 해 질 녘 금빛 → 짙은 보라 — 해 진 뒤의 자줏빛 바탕) — 2026-11-06

DUSK_SKY = (16, 4, 16)
DUSK_GOLD = (255, 196, 92)


def dusk_back(A, B):
    return backdrop(mix(B, DUSK_SKY, 0.72), mix((110, 44, 40), B, 0.45))


def dusk_scythe(hand_lo, top, A, B, blade=12.0, bw=3.2, side=1, shaft=1.5):
    """검보라 자루 · 금빛 날 (엑시큐셔너)"""
    sh, bl, edge = _scythe(hand_lo, top, blade=blade, bw=bw, side=side, shaft=shaft)
    return [layer(sh, mix(B, (90, 60, 80), 0.3), mix(B, (0, 0, 0), 0.6), mix(B, WHITE, 0.25), None),
            layer(bl, mix(A, WHITE, 0.45), mix(A, B, 0.3), WHITE, mix(B, (0, 0, 0), 0.3), axis=(1, 1)), layer(edge, WHITE, WHITE)], bl


def _foe(cx, top, w=1.0):
    """적 그림자 (머리 · 어깨 넓은 몸) — 머리 꼭대기 top · 너비 배율 w"""
    m = mask()
    disc(m, cx, top + 3.4 * w, 3.3 * w)
    poly(m, [(cx - 6.2 * w, 31.5), (cx - 4.6 * w, top + 7.6 * w), (cx + 4.6 * w, top + 7.6 * w), (cx + 6.2 * w, 31.5)])
    return m


FOE_COLORS = ((58, 30, 56), (16, 6, 18), (100, 60, 96), None)


def _raven(m, cx, cy, s, beat=0.0):
    """까마귀 (날갯짓하는 M 자 실루엣 — 32칸 아이콘에서도 새로 읽히게): 가운데 몸 · 양 날개 (beat = 날개 끝을 그만큼 아래로) · 꼬리"""
    line(m, [(cx - 4.2 * s, cy - 0.6 * s + beat * s), (cx - 2.2 * s, cy - 2.4 * s), (cx - 0.3 * s, cy - 0.2 * s)], 1.3 * s)
    line(m, [(cx + 4.2 * s, cy - 0.6 * s + beat * s), (cx + 2.2 * s, cy - 2.4 * s), (cx + 0.3 * s, cy - 0.2 * s)], 1.3 * s)
    disc(m, cx, cy, 1.0 * s)
    poly(m, [(cx - 0.7 * s, cy + 0.4 * s), (cx + 0.7 * s, cy + 0.4 * s), (cx, cy + 2.2 * s)])
    return m


def executioner_headhunt(A, B):
    # 헤드헌트 (2026-11-07 3판 — 컨뎀 대신): 가운데 적 그림자를 가로로 크게 벤 금빛 초승달 · 되돌려 비스듬히 베어 올린 둘째 획 (X) · 머리 위 선고 해골 · 엇갈린 자리 반짝임
    foe = _foe(16.0, 9.0, 1.05)
    sk, sk_eyes = skull_mask(16.0, 4.6, 0.5)
    cut1 = mask()
    crescent(cut1, 16.0, -6.0, 26.0, 3.8, 52, 128)
    cut2 = mask()
    crescent(cut2, 31.0, 33.0, 22.0, 3.0, -172, -98)
    sp = mask()
    star(sp, 17.5, 19.5, 5.0, 0.16, 20)
    subject = stack(layer(foe, *FOE_COLORS), layer(sk, WHITE, A, WHITE, None), layer(sk_eyes, B, B), layer(cut1, WHITE, A, WHITE, None, axis=(1, 0)),
                    layer(cut2, WHITE, mix(A, B, 0.25), WHITE, None, axis=(1, -1)), layer(sp, WHITE, A))
    return finish(subject, [glow(lighter(cut1, cut2), A, 1.8, 1.0), glow(sk, A, 1.2, 0.8), glow(sp, A, 1.4, 1.0)], dusk_back(A, B))


def executioner_raven(A, B):
    # 레이븐 시프트 (2026-11-07 3판 — 섀도 스토크 대신): 왼쪽 아래에서 적 머리 위를 넘어 날아가는 까마귀 떼 (검은 몸 · 금빛 테) · 오른쪽에서 모이며 낫으로 베어 올린 금빛 자국
    foe = _foe(11.0, 15.0, 0.85)
    flock = mask()
    for (x, y, sz, beat) in ((5.5, 11.5, 1.0, 0.9), (15.5, 5.6, 1.25, 0.0), (25.5, 9.8, 1.0, 1.1)):
        _raven(flock, x, y, sz, beat)
    cut = mask()
    crescent(cut, 17.5, 31.0, 13.0, 3.4, -86, -12)
    sp = mask()
    star(sp, 27.5, 21.0, 4.2, 0.18, 30)
    subject = stack(layer(foe, *FOE_COLORS), layer(flock, mix(B, WHITE, 0.2), mix(B, (0, 0, 0), 0.55), mix(A, WHITE, 0.3), None, axis=(0, 1)),
                    layer(cut, WHITE, A, WHITE, None, axis=(1, -1)), layer(sp, WHITE, A))
    return finish(subject, [glow(flock, A, 1.1, 1.0), glow(cut, A, 1.6, 1.0)], dusk_back(A, B))


def executioner_chains(A, B):
    # 체인 오브 저지먼트 (2026-11-07 3판 — 길로틴 대신): 땅 네 곳에서 솟아 적을 묶은 금빛 사슬 · 그 적을 세로로 내리벤 거대한 초승달 · 머리 위 해골
    foe = _foe(16.0, 8.0, 0.95)
    chains = mask()
    for (x0, y0) in ((1.5, 31.0), (30.5, 31.0), (1.0, 20.0), (31.0, 20.0)):
        x1, y1 = 16.0 + (x0 - 16.0) * 0.18, 19.0 + (y0 - 19.0) * 0.15
        n = 5
        for i in range(n):
            t0, t1 = i / n, (i + 1) / n
            cx = x0 + (x1 - x0) * (t0 + t1) / 2
            cy = y0 + (y1 - y0) * (t0 + t1) / 2
            ring(chains, cx, cy, 1.25, 0.55)
    anchors = mask()
    for (x0, y0) in ((1.5, 31.0), (30.5, 31.0), (1.0, 20.0), (31.0, 20.0)):
        disc(anchors, x0, y0, 1.3)
    cut = mask()
    crescent(cut, 3.0, 17.0, 14.0, 3.6, -58, 58)
    sk, sk_eyes = skull_mask(16.0, 4.0, 0.42)
    subject = stack(layer(foe, *FOE_COLORS), layer(chains, mix(A, WHITE, 0.35), mix(A, B, 0.45)), layer(anchors, WHITE, A),
                    layer(cut, WHITE, A, WHITE, None, axis=(0, 1)), layer(sk, WHITE, A), layer(sk_eyes, B, B))
    return finish(subject, [glow(chains, A, 1.2, 0.8), glow(cut, A, 1.8, 1.0)], dusk_back(A, B))


def executioner_knell(A, B):
    # 데스 넬 (2026-11-07 3판 — 원 라스트 데이 대신): 위에 매달린 큰 망령 종 (짙은 보라 · 금빛 테 · 추) · 아래로 퍼지는 종소리 고리 셋 · 양옆 겁에 질린 작은 해골
    bell = mask()
    pts = []
    for i in range(13):
        a = math.pi + math.pi * i / 12
        pts.append((16.0 + math.cos(a) * 6.0, 9.0 + math.sin(a) * 5.0))
    pts += [(23.0, 16.0), (25.0, 18.6), (7.0, 18.6), (9.0, 16.0)]
    poly(bell, [pts[-1]] + pts[:13] + pts[13:16])
    lip = mask()
    poly(lip, [(6.4, 18.0), (25.6, 18.0), (25.6, 19.8), (6.4, 19.8)])
    hang = mask()
    ring(hang, 16.0, 2.6, 1.8, 0.7)
    clap = mask()
    disc(clap, 16.0, 21.4, 1.6)
    waves = mask()
    for r, w in ((9.5, 1.1), (12.5, 0.9), (15.5, 0.7)):
        crescent(waves, 16.0, 13.0, r + 4.0, w, 35, 145, taper=True)
    s1, e1 = skull_mask(4.0, 27.0, 0.36)
    s2, e2 = skull_mask(28.0, 27.0, 0.36)
    subject = stack(layer(waves, mix(A, WHITE, 0.3), A), layer(bell, mix(B, WHITE, 0.25), mix(B, (0, 0, 0), 0.45), mix(B, WHITE, 0.5), None, axis=(1, 0)),
                    layer(lip, WHITE, A), layer(hang, mix(A, WHITE, 0.3), A), layer(clap, WHITE, A), layer(lighter(s1, s2), WHITE, A), layer(lighter(e1, e2), B, B))
    return finish(subject, [glow(waves, A, 1.6, 0.9), glow(lip, A, 1.2, 0.8), glow(bell, B, 1.8, 0.7)], dusk_back(A, B))


def executioner_ult(A, B):
    # 길로틴 오브 헤븐 (2026-11-07 3판 — 비포 선셋 대신): 하늘에서 내려와 땅에 박힌 거대한 단두대 (짙은 보라 기둥 · 들보 · 뾰족한 기둥 끝) · 떨어지는 금빛 비스듬한
    # 칼날 (위로 끌리는 빛 줄) · 목판의 섬광 · 들보 위 해골
    posts = mask()
    line(posts, [(7.0, 4.5), (7.0, 28.5)], 2.0)
    line(posts, [(25.0, 4.5), (25.0, 28.5)], 2.0)
    poly(posts, [(4.0, 2.6), (28.0, 2.6), (28.0, 5.4), (4.0, 5.4)])
    poly(posts, [(5.8, 28.0), (8.2, 28.0), (7.0, 31.6)])
    poly(posts, [(23.8, 28.0), (26.2, 28.0), (25.0, 31.6)])
    board = mask()
    poly(board, [(8.0, 23.0), (24.0, 23.0), (24.0, 25.6), (8.0, 25.6)])
    hole = mask()
    disc(hole, 16.0, 24.3, 1.6)
    board = ImageChops.subtract(board, hole)
    blade = mask()
    poly(blade, [(8.2, 12.0), (23.8, 12.0), (23.8, 14.6), (8.2, 19.8)])
    edge = mask()
    line(edge, [(23.8, 14.6), (8.2, 19.8)], 1.2)
    streaks = wind_lines([[(10.5, 6.5), (10.5, 11.0)], [(16.0, 6.0), (16.0, 11.0)], [(21.5, 6.5), (21.5, 11.0)]], 0.8)
    sk, sk_eyes = skull_mask(16.0, 1.8, 0.3)
    hit = mask()
    star(hit, 16.0, 24.3, 5.4, 0.16, 0)
    subject = stack(layer(streaks, WHITE, A), layer(posts, mix(B, WHITE, 0.3), mix(B, (0, 0, 0), 0.35), mix(B, WHITE, 0.55), None, axis=(1, 0)),
                    layer(board, mix(B, WHITE, 0.25), mix(B, (0, 0, 0), 0.3)), layer(blade, mix(A, WHITE, 0.4), mix(A, B, 0.3), WHITE, None, axis=(1, 1)),
                    layer(edge, WHITE, A), layer(sk, WHITE, A), layer(sk_eyes, B, B), layer(hit, WHITE, A))
    return finish(subject, [glow(edge, A, 1.6, 1.0), glow(streaks, A, 1.2, 0.8), glow(hit, A, 1.8, 1.0)], dusk_back(A, B))


# ------------------------------------------------------------ 썬더로드 (빛: 금빛 → 하늘빛 — 짙은 폭풍 남청 바탕 · 가운데 금빛) — 2026-11-06

from job_skill_icons_four import CLOUD, CLOUD_LO, STONE, STONE_HI, STONE_LO, bolt_pts, hammer_layers, person  # noqa: E402 — 망치 · 번개 · 먹구름 (1차 성기사)

THUNDER_NIGHT = (5, 7, 22)


def thunder_back(A, B):
    return backdrop(mix(B, THUNDER_NIGHT, 0.88), mix(A, (80, 64, 20), 0.55))


def cloud_mask(blobs):
    m = mask()
    for x, y, r in blobs:
        disc(m, x, y, r)
    return m


def foe_mask(cx, feet, h=10.0):
    """적 그림자 (머리 · 어깨가 넓은 몸)"""
    m = mask()
    r = h * 0.2
    disc(m, cx, feet - h + r, r)
    poly(m, [(cx - h * 0.34, feet), (cx - h * 0.28, feet - h + r * 2.2), (cx + h * 0.28, feet - h + r * 2.2), (cx + h * 0.34, feet)])
    return m


FOE = ((92, 84, 120), (34, 30, 56), (140, 132, 170), None)  # 적 그림자 (어두운 바탕 위에서 보이게)


def thunderlord_arc(A, B):
    # 아크 스매시: 왼쪽 아래에서 휩쓴 망치 · 가운데를 가로지르는 큰 금빛 휩쓸기 · 오른쪽 끝에서 두 적에게 갈라져 튀는 번개
    sweep = mask()
    crescent(sweep, 16.0, 36.0, 24.0, 4.2, 214, 318)
    forks = mask()
    for (x1, y1, sd) in ((29.5, 5.0, 1), (30.0, 27.0, 2)):
        line(forks, bolt_pts(24.5, 16.5, x1, y1, 4, 1.4, sd), 1.0)
    f1 = foe_mask(29.5, 9.5, 7.0)
    f2 = foe_mask(29.0, 31.5, 7.0)
    sparks = mask()
    star(sparks, 29.5, 5.6, 3.0, 0.2, 0)
    star(sparks, 29.6, 26.5, 3.0, 0.2, 0)
    ham, hd = hammer_layers(A, B, 7.5, 18.5, 120, head_w=11.0, head_h=6.0, handle=10.5, shaft=1.7)
    subject = stack(layer(lighter(f1, f2), *FOE), layer(sweep, WHITE, A, WHITE, None, axis=(1, 0)), layer(forks, WHITE, mix(B, WHITE, 0.3)), *ham,
                    layer(sparks, WHITE, B))
    return finish(subject, [glow(sweep, A, 2.0, 1.0), glow(forks, B, 1.4, 1.0), glow(sparks, B, 1.2, 1.0)], thunder_back(A, B))


def thunderlord_step(A, B):
    # 썬더스텝: 왼쪽 위 하늘에서 내리꽂힌 굵은 벼락 · 그 자리에 꽂힌 망치 (머리가 아래) · 둘레를 감싼 하늘빛 보호막 반구 · 땅의 번쩍
    bolt = mask()
    line(bolt, bolt_pts(4.0, 0.0, 17.0, 22.0, 5, 2.4, 1), 2.4)
    dome = mask()
    crescent(dome, 17.0, 29.5, 12.5, 1.6, 180, 360, taper=False)
    ground = mask()
    poly(ground, [(1.0, 29.5), (31.0, 29.5), (31.0, 30.8), (1.0, 30.8)])
    ham, hd = hammer_layers(A, B, 17.0, 24.5, -70, head_w=10.0, head_h=5.5, handle=9.0, shaft=1.6)
    hit = mask()
    star(hit, 17.0, 28.0, 6.0, 0.14, 0)
    subject = stack(layer(ground, mix(A, (60, 50, 30), 0.6), mix(A, (0, 0, 0), 0.6)), layer(dome, mix(B, WHITE, 0.5), B, WHITE, None),
                    layer(bolt, WHITE, A, WHITE, None), *ham, layer(hit, WHITE, A))
    return finish(subject, [glow(bolt, A, 2.0, 1.0), glow(dome, B, 1.6, 0.9), glow(hit, A, 2.0, 1.0)], thunder_back(A, B))


def thunderlord_spire(A, B):
    # 스톰 스파이어: 위의 먹구름 · 가운데로 떨어지는 굵은 번개 기둥 (흰 심 · 들쭉날쭉한 가장자리) · 땅에 퍼지는 금빛 고리 둘 · 튀는 작은 벼락
    cloud = cloud_mask(((5.0, 4.5, 4.4), (11.0, 3.4, 5.0), (17.5, 3.6, 5.4), (24.0, 3.4, 5.0), (29.0, 5.0, 3.8)))
    pillar = mask()
    left = bolt_pts(13.0, 6.0, 13.6, 26.5, 6, 1.0, 1)
    right = bolt_pts(19.0, 6.0, 18.4, 26.5, 6, 1.0, 2)
    poly(pillar, left + right[::-1])
    core = mask()
    line(core, bolt_pts(16.0, 6.0, 16.0, 26.5, 6, 0.8, 1), 1.4)
    rings_ = mask()
    d = ImageDraw.Draw(rings_)
    for rx, ry in ((8.5, 2.6), (13.5, 4.0)):
        d.ellipse([P(16 - rx, 27 - ry), P(16 + rx, 27 + ry)], outline=255, width=int(1.0 * SS))
    sparks = mask()
    for (x0, y0, x1, y1) in ((11.0, 20.0, 5.0, 16.0), (21.0, 18.0, 27.5, 14.0)):
        line(sparks, bolt_pts(x0, y0, x1, y1, 3, 0.9), 0.8)
    subject = stack(layer(cloud, CLOUD, CLOUD_LO, mix(CLOUD, WHITE, 0.3), None), layer(rings_, mix(A, WHITE, 0.3), A), layer(sparks, WHITE, B),
                    layer(pillar, mix(A, WHITE, 0.5), A, WHITE, None, axis=(1, 0)), layer(core, WHITE, WHITE))
    return finish(subject, [glow(pillar, A, 2.4, 1.0), glow(rings_, A, 1.4, 0.9), glow(sparks, B, 1.0, 0.8)], thunder_back(A, B))


def thunderlord_head(A, B):
    # 썬더헤드: 위의 먹구름 · 그 아래 세워 든 망치 (머리가 위) · 구름에서 망치 양옆으로 떨어지는 벼락 둘 · 아래의 하늘빛 보호 고리
    cloud = cloud_mask(((6.0, 5.0, 4.4), (12.0, 3.8, 5.2), (19.0, 3.8, 5.4), (25.5, 4.6, 4.6)))
    bolts = mask()
    line(bolts, bolt_pts(7.0, 8.0, 5.0, 22.0, 4, 1.4, 1), 1.3)
    line(bolts, bolt_pts(25.0, 8.0, 27.0, 22.0, 4, 1.4, 2), 1.3)
    ring_ = mask()
    d = ImageDraw.Draw(ring_)
    d.ellipse([P(4.0, 24.0), P(28.0, 30.5)], outline=255, width=int(1.2 * SS))
    ham, hd = hammer_layers(A, B, 16.0, 13.5, 90, head_w=11.5, head_h=6.0, handle=11.5, shaft=1.8)
    sparks = mask()
    star(sparks, 16.0, 13.5, 3.2, 0.2, 45)
    subject = stack(layer(ring_, mix(B, WHITE, 0.4), B), layer(cloud, CLOUD, CLOUD_LO, mix(CLOUD, WHITE, 0.3), None), layer(bolts, WHITE, A), *ham,
                    layer(sparks, WHITE, B))
    return finish(subject, [glow(bolts, A, 1.6, 1.0), glow(ring_, B, 1.6, 0.9), glow(hd, A, 1.8, 0.8)], thunder_back(A, B))


def thunderlord_ult(A, B):
    # 던브레이커: 뒤에서 떠오르는 새벽 (금빛 빛살 · 테) · 가운데 돌로 굳은 적 (모난 잿빛 덩이) 이 금빛 금으로 쩍 갈라짐 · 튀는 돌 조각
    rays = mask()
    for i in range(9):
        a = math.radians(-180 + i * 22.5)
        poly(rays, [(16.0, 20.0), (16.0 + math.cos(a - 0.07) * 17, 20.0 + math.sin(a - 0.07) * 17), (16.0 + math.cos(a + 0.07) * 17, 20.0 + math.sin(a + 0.07) * 17)])
    sun = mask()
    ring(sun, 16.0, 20.0, 12.0, 1.2)
    stone = mask()
    poly(stone, [(16.5, 4.5), (20.5, 6.0), (21.0, 10.0), (24.5, 12.5), (25.5, 19.0), (23.5, 26.5), (9.0, 26.5), (7.0, 19.5), (8.5, 12.5), (12.0, 10.0),
                 (12.5, 6.0)])
    cracks = mask()
    for pts in (((16.0, 15.5), (13.5, 11.5), (14.5, 7.5)), ((16.0, 15.5), (20.0, 13.0), (23.5, 14.5)), ((16.0, 15.5), (11.5, 19.0), (9.0, 23.5)),
                ((16.0, 15.5), (19.0, 20.0), (18.0, 26.0)), ((16.0, 15.5), (22.0, 21.0))):
        line(cracks, list(pts), 0.9)
    burst = mask()
    star(burst, 16.0, 15.5, 5.5, 0.16, 0)
    ground = mask()
    poly(ground, [(1.0, 26.5), (31.0, 26.5), (31.0, 28.2), (1.0, 28.2)])
    shards = mask()
    for (x, y, r, a) in ((5.0, 9.0, 1.6, 20), (27.5, 8.0, 1.5, 70), (4.0, 22.0, 1.3, 40), (28.5, 21.5, 1.4, 10)):
        poly(shards, [(x + math.cos(math.radians(a + k * 120)) * r, y + math.sin(math.radians(a + k * 120)) * r) for k in range(3)])
    subject = stack(layer(rays, mix(A, WHITE, 0.2), mix(A, (120, 60, 30), 0.4)), layer(sun, WHITE, A), layer(ground, mix(A, (60, 50, 30), 0.6), mix(A, (0, 0, 0), 0.6)),
                    layer(stone, STONE_HI, STONE_LO, WHITE, mix(STONE_LO, (0, 0, 0), 0.4), axis=(0.6, 0.8)), layer(cracks, WHITE, A), layer(burst, WHITE, A),
                    layer(shards, STONE_HI, STONE_LO))
    return finish(subject, [glow(rays, A, 1.6, 0.7), glow(sun, A, 2.0, 0.9), glow(cracks, A, 1.4, 1.0), glow(burst, A, 1.8, 1.0)], thunder_back(A, B))


# ------------------------------------------------------------ 타이런트 (빛: 보랏빛 번개 → 핏빛 — 짙은 보랏빛 밤 바탕 · 빼앗는 기운은 핏빛) — 2026-11-06

TYRANT_NIGHT = (8, 2, 16)


def tyrant_back(A, B):
    return backdrop(mix(A, TYRANT_NIGHT, 0.86), mix(B, (70, 10, 34), 0.5))


def tyrant_hammer(A, B, cx, cy, ang, head_w=11.0, head_h=6.0, handle=12.0, shaft=1.7):
    """검보라 망치 (머리에 보랏빛 · 띠는 핏빛)"""
    return hammer_layers(A, (40, 20, 50), cx, cy, ang, head_w, head_h, handle, shaft)


def tyrant_pillage(A, B):
    # 필리지: 위에서 크게 휘둘러 (보랏빛 길) 내려친 망치 (머리가 오른쪽 아래) · 맞은 적 그림자 · 맞은 자리 섬광 · 적에게서 빨려 나오는 핏빛 방울
    foe = foe_mask(23.0, 31.5, 12.0)
    ham, hd = tyrant_hammer(A, B, 18.5, 15.5, -140, head_w=12.0, head_h=6.5, handle=11.0)
    hit = mask()
    star(hit, 22.5, 20.5, 6.0, 0.14, 20)
    drops = mask()
    for (x, y, r) in ((11.0, 24.0, 1.4), (7.0, 20.5, 1.2), (5.0, 27.0, 1.1)):
        drop(drops, x, y, r, ang=20)
    trail = mask()
    crescent(trail, 7.0, 25.0, 19.0, 2.6, -88, -22)
    subject = stack(layer(foe, *FOE), layer(trail, mix(A, WHITE, 0.3), A, None, None, axis=(1, 1)), *ham, layer(hit, WHITE, A), layer(drops, mix(B, WHITE, 0.3), B))
    return finish(subject, [glow(hit, A, 2.2, 1.0), glow(hd, A, 1.6, 0.8), glow(drops, B, 1.2, 0.9)], tyrant_back(A, B))


def tyrant_shackle(A, B):
    # 섀클 볼트: 왼쪽 아래 주먹에서 오른쪽 위 적으로 뻗은 보랏빛 번개 사슬 (고리 · 옆에서 본 마디가 번갈아 · 곁의 지그재그 번개) · 적을 감은 사슬 고리 둘
    p0, p1 = (6.5, 25.5), (20.5, 12.0)
    L = math.hypot(p1[0] - p0[0], p1[1] - p0[1])
    ux, uy = (p1[0] - p0[0]) / L, (p1[1] - p0[1]) / L
    chain = mask()
    d = ImageDraw.Draw(chain)
    n = 6
    for i in range(n):
        t = (i + 0.5) / n
        cx, cy = p0[0] + (p1[0] - p0[0]) * t, p0[1] + (p1[1] - p0[1]) * t
        if i % 2 == 0:
            pts = [(cx + ux * 2.2 * math.cos(a) - uy * 1.3 * math.sin(a), cy + uy * 2.2 * math.cos(a) + ux * 1.3 * math.sin(a)) for a in [k * math.pi / 12 for k in range(24)]]
            d.polygon([P(x, y) for x, y in pts], outline=255, width=int(0.8 * SS))
        else:
            line(chain, [(cx - ux * 2.0, cy - uy * 2.0), (cx + ux * 2.0, cy + uy * 2.0)], 1.0)
    zig = mask()
    line(zig, bolt_pts(5.0, 23.0, 19.0, 9.5, 6, 1.3, 1), 0.7)
    fist = mask()
    disc(fist, 5.0, 27.0, 3.2)
    poly(fist, [(0.5, 31.5), (2.0, 28.0), (6.5, 29.0), (5.5, 31.5)])
    foe = foe_mask(25.0, 24.0, 15.0)
    wraps = mask()
    d = ImageDraw.Draw(wraps)
    for cy in (15.0, 19.5):
        d.ellipse([P(19.0, cy - 1.7), P(31.0, cy + 1.7)], outline=255, width=int(1.1 * SS))
    subject = stack(layer(foe, *FOE), layer(wraps, mix(A, WHITE, 0.45), A), layer(chain, mix(A, WHITE, 0.4), mix(A, (40, 20, 60), 0.3)), layer(zig, WHITE, A),
                    layer(fist, mix(A, (70, 50, 90), 0.5), mix(A, (0, 0, 0), 0.6), mix(A, WHITE, 0.3), None))
    return finish(subject, [glow(lighter(chain, zig), A, 1.6, 1.0), glow(wraps, A, 1.4, 0.9)], tyrant_back(A, B))


def tyrant_grip(A, B):
    # 킹스 그립: 오른쪽에서 뻗은 거대한 보랏빛 망령 주먹이 적을 꽉 쥠 (주먹 위로 적의 머리 · 아래로 버둥대는 다리) · 손가락 마디 줄 · 엄지 · 튀는 핏빛 방울
    arm = mask()
    poly(arm, [(31.5, 9.5), (31.5, 21.5), (22.0, 21.0), (22.0, 10.5)])
    fist = mask()
    poly(fist, [(9.0, 10.0), (23.5, 9.0), (25.0, 12.0), (25.0, 20.5), (23.0, 23.0), (9.5, 23.0), (7.0, 20.5), (7.0, 12.5)])
    knuckles = mask()
    for y in (13.4, 16.6, 19.8):
        line(knuckles, [(7.8, y), (16.0, y)], 0.7)
    thumb = mask()
    poly(thumb, [(10.0, 9.0), (21.0, 8.0), (22.5, 10.5), (21.0, 12.0), (11.0, 12.5), (9.0, 11.0)])
    head = mask()
    disc(head, 15.0, 5.5, 2.8)
    legs = mask()
    line(legs, [(13.0, 23.0), (11.0, 28.5), (12.0, 30.5)], 1.6)
    line(legs, [(17.0, 23.0), (18.5, 28.0), (20.5, 29.0)], 1.6)
    cuff = mask()
    line(cuff, bolt_pts(26.5, 9.5, 27.0, 21.5, 4, 1.2), 0.8)
    drops = mask()
    for (x, y, r, a) in ((4.0, 15.0, 1.2, 0), (5.0, 25.0, 1.1, -30), (4.0, 7.0, 1.0, 30), (26.0, 27.0, 1.1, -150)):
        drop(drops, x, y, r, ang=a)
    hand_cols = (mix(A, WHITE, 0.35), mix(A, (30, 10, 50), 0.35), WHITE, mix(A, (0, 0, 0), 0.5))
    subject = stack(layer(lighter(head, legs), *FOE), layer(arm, mix(A, (30, 10, 50), 0.2), mix(A, (0, 0, 0), 0.5), mix(A, WHITE, 0.2), None, axis=(1, 0)),
                    layer(fist, *hand_cols, axis=(0.3, 1)), layer(knuckles, mix(A, (0, 0, 0), 0.45), mix(A, (0, 0, 0), 0.6)), layer(thumb, *hand_cols, axis=(0.3, 1)),
                    layer(cuff, WHITE, A), layer(drops, mix(B, WHITE, 0.3), B))
    return finish(subject, [glow(lighter(fist, arm), A, 2.0, 0.9), glow(drops, B, 1.2, 0.9)], tyrant_back(A, B))


def tyrant_colossus(A, B):
    # 콜로서스: 머리 위의 보랏빛 번개 왕관 (뾰족 다섯 · 보석) · 아래 거대한 어깨 · 머리 그림자 (핏빛 눈) · 양옆 위로 자라는 화살
    crown = mask()
    pts = [(6.0, 12.0), (6.0, 4.5), (9.5, 8.5), (12.5, 2.0), (16.0, 7.5), (19.5, 2.0), (22.5, 8.5), (26.0, 4.5), (26.0, 12.0)]
    poly(crown, pts)
    gems = mask()
    for x in (11.0, 16.0, 21.0):
        disc(gems, x, 10.0, 1.1)
    body = mask()
    disc(body, 16.0, 18.5, 5.0)
    poly(body, [(2.0, 31.5), (4.0, 25.0), (10.0, 22.0), (22.0, 22.0), (28.0, 25.0), (30.0, 31.5)])
    eyes = mask()
    poly(eyes, [(12.8, 18.0), (15.2, 18.6), (15.0, 19.6), (13.0, 19.2)])
    poly(eyes, [(19.2, 18.0), (16.8, 18.6), (17.0, 19.6), (19.0, 19.2)])
    arrows = mask()
    for x in (3.5, 28.5):
        line(arrows, [(x, 21.0), (x, 14.5)], 1.0)
        poly(arrows, [(x - 2.0, 15.0), (x + 2.0, 15.0), (x, 12.0)])
    sparks = mask()
    for (x0, y0, x1, y1) in ((12.5, 2.0, 10.5, -1.0), (19.5, 2.0, 21.5, -1.0)):
        line(sparks, [(x0, y0), (x1, y1)], 0.7)
    subject = stack(layer(body, (46, 30, 60), (14, 6, 22), (90, 70, 110), None), layer(eyes, WHITE, B), layer(arrows, mix(B, WHITE, 0.3), B),
                    layer(crown, mix(A, WHITE, 0.45), A, WHITE, mix(A, (0, 0, 0), 0.4)), layer(gems, WHITE, B), layer(sparks, WHITE, A))
    return finish(subject, [glow(crown, A, 2.0, 1.0), glow(eyes, B, 1.0, 1.0), glow(arrows, B, 1.0, 0.7)], tyrant_back(A, B))


def tyrant_ult(A, B):
    # 스톨른 썬더: 가운데 세운 거대한 보랏빛 번개 망치 (머리가 위) · 둘레 가장자리의 핏빛 혼에서 망치 머리로 빨려 드는 번개 여섯
    ham, hd = tyrant_hammer(A, B, 16.0, 11.0, 90, head_w=16.0, head_h=8.5, handle=13.0, shaft=2.2)
    edge = mask()
    line(edge, bolt_pts(9.0, 9.0, 23.0, 13.0, 4, 1.0), 0.8)
    lines_ = mask()
    orbs = mask()
    for (x, y) in ((2.5, 4.0), (29.5, 4.0), (2.0, 17.0), (30.0, 17.0), (4.0, 28.5), (28.0, 28.5)):
        tx = 16.0 + (6.0 if x > 16 else -6.0)
        line(lines_, bolt_pts(x, y, tx, 11.0, 4, 1.1, 1 if x < 16 else 2), 0.8)
        disc(orbs, x, y, 1.6)
    subject = stack(layer(lines_, WHITE, A), layer(orbs, mix(B, WHITE, 0.3), B), *ham, layer(edge, WHITE, A))
    return finish(subject, [glow(lines_, A, 1.4, 1.0), glow(hd, A, 2.4, 1.0), glow(orbs, B, 1.2, 1.0)], tyrant_back(A, B))


# ------------------------------------------------------------ 세인트 (빛: 옅은 금빛 → 연둣빛 — 짙은 초록 밤 바탕 · 꽃잎은 분홍빛) — 2026-11-06

SAINT_NIGHT = (3, 14, 8)
PETAL_C = (255, 158, 204)
PETAL_HI = (255, 238, 246)
PETAL_LO = (190, 64, 126)


def saint_back(A, B):
    return backdrop(mix(B, SAINT_NIGHT, 0.88), mix(A, (60, 70, 30), 0.55))


def heart_pts(cx, cy, s, ang=0.0, steps=48):
    """하트 (가운데 cx, cy · 너비 2s · 높이 약 1.8s — 위가 갈라지고 아래가 뾰족, ang 도 기울임)"""
    k = s / 16.0
    ca, sa = math.cos(math.radians(ang)), math.sin(math.radians(ang))
    out = []
    for i in range(steps):
        t = i / steps * 2 * math.pi
        x = 16 * math.sin(t) ** 3 * k
        y = (-(13 * math.cos(t) - 5 * math.cos(2 * t) - 2 * math.cos(3 * t) - math.cos(4 * t)) - 2.5) * k
        out.append((cx + x * ca - y * sa, cy + x * sa + y * ca))
    return out


def heart_mask(cx, cy, s, ang=0.0):
    m = mask()
    poly(m, heart_pts(cx, cy, s, ang))
    return m


def petal(m, bx, by, length, width, ang):
    """꽃잎 하나: 뿌리 (bx, by) 에서 ang 쪽 (도 — 화면 좌표, -90 = 위) 으로 — 뿌리는 좁고 가운데가 넓고 끝이 뾰족"""
    a = math.radians(ang)
    ux, uy = math.cos(a), math.sin(a)
    px, py = -uy, ux
    left, right = [], []
    for i in range(13):
        t = i / 12
        w = width / 2 * (math.sin(math.pi * t) ** 0.85) * (1.0 - 0.2 * t)
        x, y = bx + ux * length * t, by + uy * length * t
        left.append((x + px * w, y + py * w))
        right.append((x - px * w, y - py * w))
    return poly(m, left + right[::-1])


def sparkles(pts):
    m = mask()
    for x, y, r in pts:
        star(m, x, y, r)
    return m


def blossom_pts(m, cx, cy, r, rot=0.0):
    """다섯 꽃잎 벚꽃 (가운데 cx, cy · 반지름 r)"""
    for i in range(5):
        petal(m, cx, cy, r, r * 0.95, -90 + rot + i * 72)
    return m


def saint_accord(A, B):
    # 2026-12-27 페탈 블레이드: 오른쪽 위로 날아가는 꽃잎 초승달 칼날 둘 (벚꽃 띠 — 앞 칼날이 크고 밝음) · 뒤로 흩날리는 꽃잎 · 반짝임
    blades = []
    for cx, cy, r, w in ((10.0, 26.0, 13.0, 3.4), (8.0, 28.5, 22.0, 4.2)):
        m = mask()
        crescent(m, cx, cy, r, w, -80, 10)
        blades.append(m)
    blooms = mask()
    for t in (0.15, 0.45, 0.75):
        a = math.radians(-80 + 90 * t)
        blossom_pts(blooms, 8.0 + math.cos(a) * 22.0, 28.5 + math.sin(a) * 22.0, 2.6, t * 40)
    petals = mask()
    petal(petals, 4.0, 10.0, 3.6, 2.2, -150)
    petal(petals, 14.0, 4.0, 3.2, 2.0, -110)
    petal(petals, 26.0, 30.0, 3.0, 1.9, 30)
    sp = sparkles(((27.0, 4.5, 1.8), (4.0, 22.0, 1.2), (20.0, 14.0, 1.0)))
    subject = stack(layer(blades[0], mix(PETAL_C, WHITE, 0.2), PETAL_LO), layer(blades[1], PETAL_HI, PETAL_C, WHITE, PETAL_LO, axis=(0.6, 0.8)),
                    layer(blooms, WHITE, PETAL_C, WHITE, PETAL_LO), layer(petals, PETAL_HI, PETAL_C), layer(sp, WHITE, A))
    return finish(subject, [glow(blades[1], PETAL_C, 2.0, 1.0), glow(blades[0], PETAL_C, 1.4, 0.8), glow(blooms, A, 1.2, 0.8)], saint_back(A, B))


def saint_veil(A, B):
    # 2026-12-27 블로섬 블링크: 왼쪽 아래 흩어지는 꽃 (꽃잎으로 부서짐) → 꽃잎 줄기 → 오른쪽 위에 다시 핀 큰 벚꽃 · 둘레의 옅은 보호막 고리 · 반짝임
    from job_skill_icons_four import kite
    shield = kite(22.0, 11.0, 13.0, 16.0)
    big = blossom_pts(mask(), 22.0, 11.0, 5.4, 10)
    center = mask()
    disc(center, 22.0, 11.0, 1.6)
    broken = mask()
    for i, (x, y) in enumerate(((5.0, 27.0), (8.0, 24.5), (10.5, 22.0), (13.0, 19.0), (15.5, 16.5))):
        petal(broken, x, y, 3.4 - i * 0.2, 2.2, -40 + i * 25)
    stream = mask()
    line(stream, [(4.0, 29.0), (9.0, 25.0), (14.0, 19.5), (18.0, 15.0)], 0.7)
    sp = sparkles(((28.5, 26.0, 1.6), (4.0, 5.0, 1.3), (28.0, 2.5, 1.1)))
    subject = stack(layer(shield, mix(B, WHITE, 0.55), mix(B, (20, 80, 40), 0.35), None, mix(B, (0, 0, 0), 0.4)), layer(stream, mix(PETAL_C, WHITE, 0.4), PETAL_C),
                    layer(broken, PETAL_HI, PETAL_C, None, PETAL_LO), layer(big, PETAL_HI, PETAL_C, WHITE, PETAL_LO, axis=(0.6, 0.8)), layer(center, WHITE, A),
                    layer(sp, WHITE, A))
    return finish(subject, [glow(big, PETAL_C, 2.0, 1.0), glow(shield, B, 1.6, 0.7), glow(broken, PETAL_C, 1.2, 0.8)], saint_back(A, B))


def butterfly(cx, cy, s):
    """빛나는 나비 (앞모습 — 위 날개 둘 · 아래 날개 둘 · 몸 · 더듬이), s = 크기 (날개 끝까지 약 7s/7)"""
    k = s / 7.0
    up, low = mask(), mask()
    petal(up, cx - 0.4 * k, cy - 0.2 * k, 7.4 * k, 6.4 * k, -148)
    petal(up, cx + 0.4 * k, cy - 0.2 * k, 7.4 * k, 6.4 * k, -32)
    petal(low, cx - 0.3 * k, cy + 0.6 * k, 5.0 * k, 4.4 * k, 128)
    petal(low, cx + 0.3 * k, cy + 0.6 * k, 5.0 * k, 4.4 * k, 52)
    body = mask()
    line(body, [(cx, cy - 3.6 * k), (cx, cy + 3.8 * k)], 1.3 * k)
    line(body, [(cx - 0.2 * k, cy - 3.4 * k), (cx - 2.2 * k, cy - 6.8 * k)], 0.6 * k)
    line(body, [(cx + 0.2 * k, cy - 3.4 * k), (cx + 2.2 * k, cy - 6.8 * k)], 0.6 * k)
    spots = mask()
    disc(spots, cx - 3.8 * k, cy - 2.6 * k, 1.1 * k)
    disc(spots, cx + 3.8 * k, cy - 2.6 * k, 1.1 * k)
    return up, low, body, spots


def saint_wing(A, B):
    # 2026-12-27 로즈 가든: 땅의 장미 정원 (타원 고리) 에서 솟아 감기는 가시덩굴 둘 · 덩굴 끝과 고리 위의 장미 · 흩날리는 꽃잎
    ring_ = mask()
    d = ImageDraw.Draw(ring_)
    d.ellipse([P(2.0, 21.0), P(30.0, 31.0)], outline=255, width=int(1.2 * SS))
    vines = mask()
    tips = []
    for x0, h, bend, ph in ((8.5, 13.0, 2.6, 0.0), (16.0, 19.0, 3.2, 1.6), (23.5, 11.0, 2.6, 3.0)):
        pts = [(x0 + bend * math.sin(t * 4.2 + ph) * (0.4 + t), 27.0 - t * h) for t in [i / 14 for i in range(15)]]
        line(vines, pts, 1.2)
        for k in range(2, 13, 3):
            x, y = pts[k]
            sx = 1 if k % 2 else -1
            line(vines, [(x, y), (x + sx * 1.7, y - 1.0)], 0.55)
        tips.append(pts[-1])
    roses = mask()
    for (x, y), r in zip(tips, (2.8, 4.0, 2.6)):
        blossom_pts(roses, x, y, r, 18)
    for x, y, r in ((4.0, 26.5, 1.8), (28.0, 26.5, 1.8)):
        blossom_pts(roses, x, y, r, 30)
    hearts = mask()
    for (x, y), r in zip(tips, (1.0, 1.4, 0.9)):
        disc(hearts, x, y, r)
    sp = sparkles(((4.0, 6.0, 1.5), (28.0, 8.0, 1.3), (27.0, 15.0, 1.0)))
    subject = stack(layer(ring_, mix(B, WHITE, 0.25), B), layer(vines, mix(B, (30, 90, 40), 0.4), mix(B, (10, 40, 20), 0.6), None, None),
                    layer(roses, PETAL_HI, PETAL_C, WHITE, PETAL_LO, axis=(0.6, 0.8)), layer(hearts, mix(A, WHITE, 0.4), A), layer(sp, WHITE, A))
    return finish(subject, [glow(roses, PETAL_C, 1.8, 1.0), glow(ring_, B, 1.4, 0.8), glow(vines, B, 1.0, 0.6)], saint_back(A, B))


def lemniscate(cx, cy, a, steps=72):
    """∞ 꼴 (가운데 cx, cy · 반 너비 a)"""
    out = []
    for i in range(steps + 1):
        t = i / steps * 2 * math.pi
        dn = 1 + math.sin(t) ** 2
        out.append((cx + a * math.cos(t) / dn, cy + a * math.sin(t) * math.cos(t) / dn * 1.25))
    return out


def saint_bond(A, B):
    # 2026-12-27 버터플라이 댄스: 둥글게 맴도는 빛의 나비 셋 (금빛 큰 나비 · 꽃잎빛 둘) · 나비가 남긴 빛 고리 · 반짝임
    orbit = mask()
    d = ImageDraw.Draw(orbit)
    d.ellipse([P(3.0, 7.0), P(29.0, 27.0)], outline=255, width=int(0.8 * SS))
    up1, low1, body1, spots1 = butterfly(16.0, 7.5, 6.2)
    up2, low2, body2, spots2 = butterfly(6.0, 21.0, 4.6)
    up3, low3, body3, spots3 = butterfly(26.0, 22.0, 4.6)
    sp = sparkles(((16.0, 17.0, 2.4), (28.0, 4.0, 1.3), (4.0, 4.5, 1.2), (16.0, 29.0, 1.1)))
    subject = stack(layer(orbit, mix(A, WHITE, 0.3), mix(B, WHITE, 0.2)), layer(sp, WHITE, A),
                    layer(lighter(low2, low3), mix(PETAL_C, WHITE, 0.3), PETAL_C, WHITE, PETAL_LO), layer(lighter(up2, up3), PETAL_HI, PETAL_C, WHITE, PETAL_LO),
                    layer(lighter(body2, body3), mix(A, (90, 60, 20), 0.5), mix(A, (40, 24, 8), 0.7)),
                    layer(low1, mix(B, WHITE, 0.3), B, WHITE, mix(B, (0, 0, 0), 0.4)), layer(up1, WHITE, A, WHITE, mix(A, (120, 80, 20), 0.5), axis=(0.4, 1)),
                    layer(spots1, mix(B, WHITE, 0.5), B), layer(body1, mix(A, (90, 60, 20), 0.5), mix(A, (40, 24, 8), 0.7)))
    return finish(subject, [glow(lighter(up1, low1), A, 2.0, 1.0), glow(lighter(up2, up3, low2, low3), PETAL_C, 1.6, 0.9), glow(orbit, A, 1.0, 0.7)], saint_back(A, B))


def saint_ult(A, B):
    # 에버블룸: 활짝 핀 큰 빛의 꽃 (분홍 바깥 꽃잎 여덟 · 금빛 안 꽃잎 여덟 · 흰 꽃술) · 흩날리는 꽃잎 · 반짝임
    outer = mask()
    for i in range(8):
        petal(outer, 16.0, 16.5, 13.0, 7.0, -90 + i * 45)
    inner = mask()
    for i in range(8):
        petal(inner, 16.0, 16.5, 8.2, 4.6, -67.5 + i * 45)
    center = mask()
    disc(center, 16.0, 16.5, 3.0)
    core = mask()
    disc(core, 16.0, 16.5, 1.5)
    veins = mask()
    for i in range(8):
        a = math.radians(-90 + i * 45)
        line(veins, [(16.0 + math.cos(a) * 4.0, 16.5 + math.sin(a) * 4.0), (16.0 + math.cos(a) * 10.5, 16.5 + math.sin(a) * 10.5)], 0.5)
    sp = sparkles(((4.0, 4.0, 1.8), (28.5, 28.0, 1.6), (28.0, 4.5, 1.2)))
    subject = stack(layer(outer, PETAL_HI, PETAL_C, WHITE, PETAL_LO, axis=(0.6, 0.8)), layer(veins, mix(PETAL_C, WHITE, 0.6), PETAL_HI),
                    layer(inner, WHITE, A, WHITE, mix(A, (130, 90, 30), 0.5)), layer(center, mix(A, WHITE, 0.4), A, WHITE, None), layer(core, WHITE, WHITE),
                    layer(sp, WHITE, A))
    return finish(subject, [glow(outer, PETAL_C, 2.0, 0.9), glow(inner, A, 1.8, 1.0), glow(center, A, 2.4, 1.0)], saint_back(A, B))


# ------------------------------------------------------------ 워록 (빛: 핏빛 → 금빛 — 검붉은 밤 바탕 · 피는 핏빛, 불티 · 테는 금빛) — 2026-11-06

WARLOCK_NIGHT = (14, 2, 6)
BLOOD_HI = (255, 112, 112)
BLOOD_C = (198, 14, 40)
BLOOD_LO = (86, 2, 14)


def warlock_back(A, B):
    return backdrop(mix(A, WARLOCK_NIGHT, 0.88), mix(A, (96, 10, 26), 0.5))


def _spear_masks(body, vein, tail, tip, w=1.0):
    """피의 창 하나 (꼬리 → 촉): 가는 대 · 긴 육각 촉 (넓어졌다 곧게 · 뾰족한 끝) · 촉 가운데 핏줄"""
    L = math.hypot(tip[0] - tail[0], tip[1] - tail[1])
    ux, uy = (tip[0] - tail[0]) / L, (tip[1] - tail[1]) / L
    px, py = -uy, ux
    prof = [(0.0, 0.42 * w), (0.6, 0.42 * w), (0.66, 1.25 * w), (0.7, 1.5 * w), (0.86, 1.5 * w), (1.0, 0.0)]
    left = [(tail[0] + ux * L * t + px * q, tail[1] + uy * L * t + py * q) for t, q in prof]
    right = [(tail[0] + ux * L * t - px * q, tail[1] + uy * L * t - py * q) for t, q in prof]
    poly(body, left + right[::-1])
    line(vein, [(tail[0] + ux * L * 0.66, tail[1] + uy * L * 0.66), (tail[0] + ux * L * 0.92, tail[1] + uy * L * 0.92)], 0.5 * w)


def warlock_rain(A, B):
    # 2026-12-23 생귄 레인: 왼쪽 위 (등 뒤 부채) 에서 오른쪽 아래 과녁 하나로 휘어 모여 드는 피의 창 셋 (뒤에 옅은 빛 자국) · 과녁에서 터지는 핏빛 · 튀는 핏방울
    body, vein, trail = mask(), mask(), mask()
    for (tail, tip, w) in (((1.5, 17.5), (16.5, 27.0), 1.0), ((3.5, 3.5), (21.5, 21.5), 1.15), ((17.5, 1.5), (27.0, 16.5), 1.0)):
        _spear_masks(body, vein, tail, tip, w)
        line(trail, [(tail[0] - (tip[0] - tail[0]) * 0.18, tail[1] - (tip[1] - tail[1]) * 0.18), tail], 0.7)
    burst = mask()
    star(burst, 26.8, 26.8, 4.2, 0.3, 45)
    disc(burst, 26.8, 26.8, 1.5)
    drops = mask()
    for (x, y, r, a) in ((29.5, 22.0, 0.9, -60), (22.0, 29.5, 0.9, -30), (30.0, 29.0, 0.8, -45)):
        drop(drops, x, y, r, ang=a)
    subject = stack(layer(trail, mix(A, WHITE, 0.2), A), layer(body, BLOOD_HI, BLOOD_C, WHITE, BLOOD_LO, axis=(0.7, 0.7)), layer(vein, (255, 214, 210), BLOOD_HI),
                    layer(burst, WHITE, mix(A, WHITE, 0.4)), layer(drops, BLOOD_HI, BLOOD_C))
    return finish(subject, [glow(body, A, 1.8, 1.0), glow(burst, A, 2.0, 1.0), glow(trail, A, 1.0, 0.6)], warlock_back(A, B))


def _blood_sword(blade, guard, grip, vein, tip, end, bw=1.6):
    """피의 검 하나 (자루 끝 → 칼끝): 곧은 넓은 결정 날 · 마름모 칼끝 · 곧은 코등이 · 손잡이 · 가운데 핏줄 (사용자 "단면이 깔끔했으면")"""
    L = math.hypot(tip[0] - end[0], tip[1] - end[1])
    ux, uy = (tip[0] - end[0]) / L, (tip[1] - end[1]) / L
    px, py = -uy, ux
    g = (end[0] + ux * L * 0.3, end[1] + uy * L * 0.3)
    shoulder = (tip[0] - ux * bw * 1.1, tip[1] - uy * bw * 1.1)
    poly(blade, [(g[0] + px * bw, g[1] + py * bw), (shoulder[0] + px * bw, shoulder[1] + py * bw), tip, (shoulder[0] - px * bw, shoulder[1] - py * bw),
                 (g[0] - px * bw, g[1] - py * bw)])
    line(guard, [(g[0] + px * 3.4, g[1] + py * 3.4), (g[0] - px * 3.4, g[1] - py * 3.4)], 1.4)
    line(grip, [g, end], 1.1)
    disc(grip, end[0], end[1], 1.0)
    line(vein, [(g[0] + ux * 1.2, g[1] + uy * 1.2), (shoulder[0] - ux * 0.8, shoulder[1] - uy * 0.8)], 0.55)


def warlock_cross(A, B):
    # 2026-12-23 크림슨 크로스: X 자로 교차한 두 피의 검 (자루가 아래 양쪽 · 칼끝이 위 양쪽) · 뒤로 X 자 핏빛 참격 빛 · 교차점의 반짝임
    blade, guard, grip, vein = mask(), mask(), mask(), mask()
    _blood_sword(blade, guard, grip, vein, (5.0, 4.5), (26.5, 28.0))
    _blood_sword(blade, guard, grip, vein, (27.0, 4.5), (5.5, 28.0))
    slash = mask()
    crescent(slash, 32.0, 32.0, 25.0, 1.8, 190, 260, taper=True)
    crescent(slash, 0.0, 32.0, 25.0, 1.8, 280, 350, taper=True)
    glint = sparkles(((16.0, 14.6, 3.0),))
    dark = (70, 12, 24)
    subject = stack(layer(slash, mix(A, WHITE, 0.35), A), layer(grip, dark, (24, 4, 8)), layer(blade, BLOOD_HI, BLOOD_C, WHITE, BLOOD_LO, axis=(0.6, 0.8)),
                    layer(vein, (255, 214, 210), BLOOD_HI), layer(guard, BLOOD_C, dark, BLOOD_HI, None), layer(glint, WHITE, B))
    return finish(subject, [glow(blade, A, 2.0, 1.0), glow(slash, A, 1.4, 0.9), glow(glint, B, 1.2, 1.0)], warlock_back(A, B))


def _bat_wing(memb, bone, side):
    """박쥐 날개 하나 (side −1 왼 · +1 오른): 몸 (16, 16) 에서 팔꿈치 · 손목으로 오른 뼈 → 손가락 넷 · 손가락 사이 안으로 휜 막"""
    def X(x):
        return 16.0 + side * (x - 16.0)
    root, elbow, wrist = (16.0, 15.5), (11.5, 9.0), (6.0, 6.0)
    tips = [(1.0, 9.0), (1.2, 16.0), (4.2, 21.5), (10.0, 22.0)]
    pts = [root, elbow, wrist, tips[0]]
    seq = tips + [(14.5, 20.0)]
    for a, b in zip(seq[:-1], seq[1:]):
        mid = ((a[0] + b[0]) / 2, (a[1] + b[1]) / 2)
        c = (mid[0] + (wrist[0] - mid[0]) * 0.42, mid[1] + (wrist[1] - mid[1]) * 0.42)
        for k in range(1, 9):
            t = k / 8
            pts.append(((1 - t) ** 2 * a[0] + 2 * (1 - t) * t * c[0] + t * t * b[0], (1 - t) ** 2 * a[1] + 2 * (1 - t) * t * c[1] + t * t * b[1]))
    poly(memb, [(X(x), y) for x, y in pts])
    line(bone, [(X(root[0]), root[1]), (X(elbow[0]), elbow[1]), (X(wrist[0]), wrist[1])], 1.25)
    for tx, ty in tips[:3]:
        line(bone, [(X(wrist[0]), wrist[1]), (X(tx), ty)], 0.7)
    line(bone, [(X(wrist[0]), wrist[1]), (X(wrist[0] + 1.2), wrist[1] - 3.5)], 0.9)


def warlock_wings(A, B):
    # 2026-12-23 블러드 윙: 가운데 피의 심장에서 양옆으로 활짝 편 박쥐 날개 한 쌍 (반투명 핏빛 막 · 검붉은 뼈 · 손목 발톱) · 둘레 핏방울 · 위로 오르는 빛
    memb, bone = mask(), mask()
    _bat_wing(memb, bone, -1)
    _bat_wing(memb, bone, 1)
    heart = heart_mask(16.0, 17.5, 3.6)
    drops = mask()
    for (x, y, r, a) in ((9.0, 27.0, 1.0, 90), (23.0, 27.5, 1.0, 90), (16.0, 28.5, 1.1, 90)):
        drop(drops, x, y, r, ang=a)
    sp = sparkles(((16.0, 6.0, 2.2), (3.0, 26.5, 1.2), (29.0, 26.5, 1.2)))
    subject = stack(layer(memb, BLOOD_C, BLOOD_LO, BLOOD_HI, None, axis=(0, 1)), layer(bone, (96, 16, 30), (30, 4, 10), BLOOD_HI, None),
                    layer(heart, BLOOD_HI, BLOOD_C, WHITE, BLOOD_LO), layer(drops, BLOOD_HI, BLOOD_C), layer(sp, WHITE, B))
    return finish(subject, [glow(memb, A, 1.6, 0.9), glow(heart, A, 2.2, 1.0), glow(sp, B, 1.0, 0.8)], warlock_back(A, B))


def warlock_chain(A, B):
    # 2026-12-23 블러드 체인: 아래 핏물 웅덩이에서 솟아 휘는 피의 사슬 셋 (고리가 앞 · 옆으로 엇갈림 — 끝은 가시) · 사슬을 타고 오르는 핏방울
    pool = mask()
    d = ImageDraw.Draw(pool)
    d.ellipse([P(2.0, 22.5), P(30.0, 30.0)], fill=255)
    links, edges, spikes = mask(), mask(), mask()
    paths = (((7.0, 26.0), (3.5, 15.0), (8.0, 4.5)), ((16.0, 26.5), (16.5, 15.0), (15.0, 3.0)), ((25.0, 26.0), (29.5, 16.0), (24.5, 5.0)))
    for (a, c, b) in paths:
        n = 7
        pts = []
        for k in range(n + 1):
            t = k / n
            pts.append(((1 - t) ** 2 * a[0] + 2 * (1 - t) * t * c[0] + t * t * b[0], (1 - t) ** 2 * a[1] + 2 * (1 - t) * t * c[1] + t * t * b[1]))
        for k in range(n):
            x0, y0 = pts[k]
            x1, y1 = pts[k + 1]
            cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
            if k % 2 == 0:
                ImageDraw.Draw(links).ellipse([P(cx - 1.2, cy - 1.9), P(cx + 1.2, cy + 1.9)], outline=255, width=int(0.75 * SS))
            else:
                line(edges, [(x0 + (x1 - x0) * 0.1, y0 + (y1 - y0) * 0.1), (x1 - (x1 - x0) * 0.1, y1 - (y1 - y0) * 0.1)], 0.9)
        ux, uy = b[0] - pts[-2][0], b[1] - pts[-2][1]
        L = math.hypot(ux, uy)
        ux, uy = ux / L, uy / L
        poly(spikes, [(b[0] - uy * 1.3, b[1] + ux * 1.3), (b[0] + ux * 3.0, b[1] + uy * 3.0), (b[0] + uy * 1.3, b[1] - ux * 1.3)])
    drops = mask()
    for (x, y, r) in ((11.5, 18.0, 0.9), (20.5, 12.0, 0.9), (12.0, 9.0, 0.8)):
        drop(drops, x, y, r, ang=-90)
    subject = stack(layer(pool, BLOOD_C, BLOOD_LO, BLOOD_HI, None, axis=(0, 1)), layer(edges, BLOOD_HI, BLOOD_C), layer(links, BLOOD_HI, BLOOD_C, WHITE, BLOOD_LO),
                    layer(spikes, (255, 214, 210), BLOOD_HI), layer(drops, mix(A, WHITE, 0.3), A))
    return finish(subject, [glow(lighter(links, edges), A, 1.6, 1.0), glow(pool, A, 1.4, 0.8), glow(spikes, A, 1.2, 0.9)], warlock_back(A, B))


def warlock_ult(A, B):
    # 2026-12-23 피의 창세록 (사용자 사진 — 검붉은 가시 왕관 · 붉게 빛나는 끝): 가운데 피의 왕관 (검붉은 테 · 가운데 핏빛 줄 · 가시 다섯 — 가운데가 가장 높음 · 끝이
    # 빛남 · 이마 보석) · 뒤로 퍼지는 핏빛 빛살 · 테에서 흘러내리는 핏방울
    band = mask()
    poly(band, [(5.0, 21.0), (27.0, 21.0), (26.2, 26.0), (5.8, 26.0)])
    line_m = mask()
    line(line_m, [(5.8, 23.4), (26.2, 23.4)], 0.8)
    spikes = mask()
    for (x, h, w) in ((6.8, 9.0, 2.0), (11.4, 5.5, 2.3), (16.0, 1.8, 2.7), (20.6, 5.5, 2.3), (25.2, 9.0, 2.0)):
        poly(spikes, [(x - w, 21.5), (x, h), (x + w, 21.5)])
    tips = mask()
    for (x, h) in ((6.8, 9.0), (11.4, 5.5), (16.0, 1.8), (20.6, 5.5), (25.2, 9.0)):
        poly(tips, [(x - 0.8, h + 3.4), (x, h), (x + 0.8, h + 3.4)])
    gem = mask()
    poly(gem, [(16.0, 21.6), (17.6, 23.5), (16.0, 25.4), (14.4, 23.5)])
    rays = mask()
    for k in range(7):
        a = math.radians(-165 + k * 25)
        line(rays, [(16.0 + math.cos(a) * 12.0, 17.0 + math.sin(a) * 12.0), (16.0 + math.cos(a) * 15.5, 17.0 + math.sin(a) * 15.5)], 0.6)
    drips = mask()
    for (x, y, r) in ((9.0, 28.6, 0.8), (22.5, 29.0, 0.9)):
        drop(drips, x, y, r, ang=90)
    dark, deep = (62, 8, 20), (20, 2, 6)
    subject = stack(layer(rays, mix(A, WHITE, 0.3), A), layer(spikes, BLOOD_C, BLOOD_LO, BLOOD_HI, deep, axis=(0, 1)), layer(tips, WHITE, BLOOD_HI),
                    layer(band, dark, deep, BLOOD_C, None, axis=(0, 1)), layer(line_m, BLOOD_HI, BLOOD_C), layer(gem, WHITE, BLOOD_HI),
                    layer(drips, BLOOD_HI, BLOOD_C))
    return finish(subject, [glow(spikes, A, 2.0, 1.0), glow(tips, A, 1.4, 1.0), glow(rays, A, 1.2, 0.7)], warlock_back(A, B))


# 2026-11-28 피닉스 가드는 지움 (이그드라실 워든 대신 — tools/job_skill_icons_awaken.py). 아래 불빛 값은 남김: 모듈 전체를 읽은 뒤 그림을 그려 앞의 용의 피
# (swordmaster_blood) 도 이 값을 씀 — 지금 그림 그대로
FIRE_HI = (226, 246, 255)
FIRE_C = (84, 172, 255)
FIRE_LO = (22, 66, 176)


# ------------------------------------------------------------ 다크 나이트 — 2026-12-26 명계불 집행관 (빛: 창백한 청백 명계불 → 짙은 남빛 — 검은 쇠 · 뼈빛)
# 사용자 "다크나이트 먼가 스킬셋이 너무 촌티나는데 재 설계하자" (12-25 일식 기사의 검은 태양 · 핏빛 대신): 명계불 망치 · 땅을 타는 혼불 · 망자의 손 · 해골 ·
# 처형 표식 · 명계의 종 · 거대한 망자 기사

DK_NIGHT = (2, 6, 14)
DK_IRON_HI = (128, 140, 162)
DK_IRON = (52, 58, 72)
DK_IRON_LO = (12, 14, 22)
DK_BONE = (232, 228, 214)
DK_BONE_LO = (138, 132, 116)


def darkknight_back(A, B):
    return backdrop(mix(B, DK_NIGHT, 0.78), mix(B, (26, 64, 112), 0.45))


def ghost_layer(m, A, B):
    """명계불 (속은 흰빛 → 바깥 창백한 청백)"""
    return layer(m, WHITE, A, WHITE, mix(A, B, 0.45), axis=(0, -1))


def dk_hammer(cx, cy, ang, A, B, head_w=11.0, head_h=6.0, handle=12.0, shaft=1.7):
    """다크 나이트 망치 (팔라딘 망치 꼴 — 검은 쇠 머리 · 청백 명계불 띠 · 뼈빛 자루): 층들 · 머리 마스크"""
    from job_skill_icons_four import hammer
    sh, hd, band = hammer(cx, cy, ang, head_w, head_h, handle, shaft)
    return [layer(sh, DK_BONE, DK_BONE_LO, WHITE, None), layer(hd, (92, 100, 120), (26, 30, 42), (176, 186, 206), DK_IRON_LO, axis=(0.6, 0.8)),
            layer(band, WHITE, A)], hd


def claw_hand(cx, base, h, w, lean=0.0, curl=0.35, fingers=3):
    """망자의 손 (땅 base 에서 솟은 뼈 손 — 손목 · 손바닥 · 펼친 손가락 fingers 개 · 끝이 안으로 굽음): 작은 그림에서도 손으로 읽히게 굵고 단순하게"""
    m = mask()
    th = max(1.0, w * 0.22)
    py = base - h * 0.45
    px = cx + lean * 0.4
    line(m, [(cx, base), (px, py)], th * 1.25)
    disc(m, px, py, th * 1.1)
    for i in range(fingers):
        u = (i / (fingers - 1) - 0.5) if fingers > 1 else 0.0
        a = math.radians(-90 + u * 70 + lean * 6)
        L = h * (0.5 - abs(u) * 0.12)
        mx, my = px + math.cos(a) * L * 0.6, py + math.sin(a) * L * 0.6
        b2 = math.radians(-90 + u * 70 * (1 - curl * 1.6) + lean * 6)
        tx, ty = mx + math.cos(b2) * L * 0.45, my + math.sin(b2) * L * 0.45
        line(m, [(px, py), (mx, my), (tx, ty)], th)
    return m


def gap_eyes(cx, cy, w):
    """투구의 눈 틈 (가로 틈 · 가운데 세로 틈 — T 자)"""
    m = mask()
    line(m, [(cx - w / 2, cy), (cx + w / 2, cy)], 1.2)
    line(m, [(cx, cy), (cx, cy + w * 0.5)], 1.1)
    return m


def comet(m, x, y, r, ang):
    """땅을 타는 혼불 (머리 x, y · ang 쪽으로 꼬리 — 화면 도)"""
    return drop(m, x, y, r, ang)


def darkknight_crunch(A, B):
    # 고스트플레임 크래시: 땅에 내리꽂은 망치 (머리가 아래 · 자루가 오른쪽 위) · 그 뒤로 크게 치솟는 명계불 · 내려찍은 자리의 청백 금 · 땅을 타고 오른쪽으로 달려 나가는
    # 혼불 셋 (꼬리가 뒤로)
    flames = lighter(_soul(11.0, 26.0, 9.0, 23.0, 1.0), _soul(4.5, 27.0, 5.5, 14.0, -1.4), _soul(17.5, 27.0, 5.0, 12.0, 1.6))
    ham, hd = dk_hammer(11.0, 22.0, -58, A, B, head_w=12.0, head_h=7.0, handle=12.5, shaft=2.0)
    crack = mask()
    line(crack, [(0.5, 28.5), (4.5, 27.4), (8.0, 29.4), (12.0, 27.6), (16.0, 29.0)], 1.0)
    line(crack, [(8.0, 29.4), (7.2, 31.6)], 0.8)
    wisps = mask()
    for x, y, r in ((21.0, 28.6, 1.9), (25.5, 26.8, 1.7), (29.5, 29.0, 1.6)):
        comet(wisps, x, y, r, 190)
    trail = wind_lines([[(16.5, 29.6), (19.0, 29.2)], [(21.5, 27.4), (23.6, 27.0)], [(25.8, 29.8), (27.8, 29.5)]], 0.8)
    subject = stack(ghost_layer(flames, A, B), *ham, layer(crack, WHITE, A), layer(trail, A, mix(A, B, 0.5)), ghost_layer(wisps, A, B))
    return finish(subject, [glow(flames, A, 2.6, 1.0), glow(crack, A, 1.4, 1.0), glow(wisps, A, 1.8, 1.0)], darkknight_back(A, B))


def darkknight_lunge(A, B):
    # 데스 마치: 왼쪽 아래에서 오른쪽 위로 멀어지는 청백 길 · 길 양옆으로 줄지어 솟은 망자의 손 (가까울수록 큼) · 길 끝에서 내려찍는 망치 (번쩍) · 내달린 자국
    path = mask()
    poly(path, [(0.5, 31.5), (7.0, 31.5), (26.0, 13.0), (23.5, 12.0)])
    hands = lighter(claw_hand(2.5, 27.0, 12.0, 6.0, -0.6), claw_hand(12.0, 30.5, 11.0, 5.5, 0.6), claw_hand(10.5, 20.0, 8.5, 4.5, -0.5),
                    claw_hand(19.5, 21.5, 8.0, 4.4, 0.5), claw_hand(17.5, 13.5, 6.0, 3.6, -0.4))
    ham, hd = dk_hammer(25.0, 9.5, -125, A, B, head_w=10.0, head_h=6.0, handle=8.0, shaft=1.7)
    hit = mask()
    star(hit, 25.5, 13.0, 4.4, 0.2, 10)
    trail = wind_lines([[(3.0, 17.0), (10.5, 10.0)], [(7.5, 22.5), (14.5, 16.0)]], 0.8)
    subject = stack(layer(path, WHITE, A, None, None, axis=(1, -1)), layer(trail, A, mix(A, B, 0.5)), layer(hands, DK_BONE, DK_BONE_LO, WHITE, None), layer(hit, WHITE, A),
                    *ham)
    return finish(subject, [glow(path, A, 1.8, 1.0), glow(hit, A, 1.8, 1.0), glow(hands, A, 1.2, 0.7)], darkknight_back(A, B))


def darkknight_feast(A, B):
    # 헬 그립: 갈라진 땅 (청백 금 · 처형 표식) 에서 솟은 거대한 망자의 손 (손가락 넷 · 엄지가 움켜쥐듯 굽음) · 손목을 감는 명계불 · 양옆에서 끌려오는 사슬
    ground = mask()
    poly(ground, [(0.5, 27.0), (31.5, 27.0), (31.5, 31.5), (0.5, 31.5)])
    crack = mask()
    line(crack, [(1.0, 28.6), (6.0, 27.8), (11.0, 29.4), (21.0, 29.4), (26.0, 27.8), (31.0, 28.6)], 0.9)
    xm = mask()
    line(xm, [(8.0, 31.5), (24.0, 27.4)], 1.2)
    line(xm, [(8.0, 27.4), (24.0, 31.5)], 1.2)
    hand = mask()
    line(hand, [(16.0, 28.5), (16.0, 17.0)], 4.4)
    poly(hand, [(11.0, 19.0), (21.0, 19.0), (22.0, 13.5), (10.0, 13.5)])
    for x0, x1, x2, y1, y2 in ((10.8, 7.6, 10.0, 7.0, 3.0), (14.2, 13.0, 15.5, 4.5, 1.5), (17.8, 19.0, 17.5, 4.5, 1.5), (21.2, 24.4, 22.5, 7.0, 3.0)):
        line(hand, [(x0, 13.8), (x1, y1), (x2, y2)], 2.0)
        disc(hand, x1, y1, 1.3)
    line(hand, [(10.5, 18.0), (6.0, 14.5), (7.5, 11.0)], 2.0)
    flames = lighter(_soul(9.5, 28.5, 5.0, 12.0, -1.4), _soul(22.5, 28.5, 5.0, 12.0, 1.4))
    chains = mask()
    for i in range(4):
        ring(chains, 1.6 + i * 2.2, 16.0 + i * 1.0, 1.0, 0.7)
        ring(chains, 30.4 - i * 2.2, 16.0 + i * 1.0, 1.0, 0.7)
    subject = stack(layer(ground, mix(B, (24, 30, 44), 0.5), mix(B, (0, 0, 0), 0.6)), layer(xm, WHITE, A), layer(crack, WHITE, A), layer(chains, DK_IRON_HI, DK_IRON, WHITE, None),
                    ghost_layer(flames, A, B), layer(hand, DK_BONE, DK_BONE_LO, WHITE, None))
    return finish(subject, [glow(hand, A, 2.2, 0.8), glow(flames, A, 2.2, 1.0), glow(xm, A, 1.4, 1.0)], darkknight_back(A, B))


def darkknight_frenzy(A, B):
    # 헬하임 아머: 검은 쇠 투구 (뼈빛 볏 · T 자 눈 틈에서 빛이 샘) 와 가슴 갑옷 (뼈빛 갈비 테 · 가운데 명계불 룬) · 투구 위로 왕관처럼 타오르는 명계불 · 두 어깨 틈에서
    # 솟는 불길
    crown = lighter(_soul(10.0, 12.5, 5.0, 11.5, -1.6), _soul(16.0, 10.5, 6.0, 10.5, 0.0), _soul(22.0, 12.5, 5.0, 11.5, 1.6))
    side = lighter(_soul(4.5, 26.0, 4.6, 12.0, -1.6), _soul(27.5, 26.0, 4.6, 12.0, 1.6))
    chest = mask()
    poly(chest, [(4.0, 24.5), (28.0, 24.5), (25.5, 31.8), (6.5, 31.8)])
    ribs = mask()
    for y in (27.0, 29.6):
        line(ribs, [(7.0, y), (13.5, y - 0.6)], 0.9)
        line(ribs, [(18.5, y - 0.6), (25.0, y)], 0.9)
    rune = mask()
    line(rune, [(16.0, 25.4), (16.0, 31.5)], 1.1)
    line(rune, [(16.0, 27.6), (13.8, 25.8)], 0.8)
    line(rune, [(16.0, 27.6), (18.2, 25.8)], 0.8)
    helm = mask()
    poly(helm, [(10.0, 12.0), (11.5, 9.0), (16.0, 7.5), (20.5, 9.0), (22.0, 12.0), (22.0, 22.0), (19.0, 25.0), (13.0, 25.0), (10.0, 22.0)])
    crest = mask()
    line(crest, [(16.0, 7.5), (16.0, 14.0)], 1.0)
    eyes = gap_eyes(16.0, 16.0, 9.0)
    subject = stack(ghost_layer(crown, A, B), ghost_layer(side, A, B), layer(chest, DK_IRON, DK_IRON_LO, DK_IRON_HI, None), layer(ribs, DK_BONE, DK_BONE_LO),
                    layer(rune, WHITE, A), layer(helm, DK_IRON, DK_IRON_LO, DK_IRON_HI, None, axis=(0.3, 1)), layer(crest, DK_BONE, DK_BONE_LO), layer(eyes, WHITE, A))
    return finish(subject, [glow(crown, A, 2.6, 1.0), glow(eyes, A, 1.6, 1.0), glow(side, A, 2.0, 1.0), glow(rune, A, 1.2, 1.0)], darkknight_back(A, B))


def darkknight_ult(A, B):
    # 라스트 벨: 뒤에서 솟은 거대한 망자 기사 (검은 쇠 투구 · 넓은 어깨 · 빛나는 T 자 눈 틈 — 창백한 빛 테) 가 치켜든 망치 · 그 앞에 울리는 명계의 종 (뼈빛 · 울림 고리) ·
    # 땅의 처형 표식
    from job_skill_icons_four import bell_mask
    giant = mask()
    poly(giant, [(9.0, 9.0), (11.0, 4.0), (16.0, 2.0), (21.0, 4.0), (23.0, 9.0), (23.0, 13.5), (30.5, 16.5), (31.5, 24.0), (0.5, 24.0), (1.5, 16.5), (9.0, 13.5)])
    eyes = gap_eyes(16.0, 8.2, 9.0)
    ham, hd = dk_hammer(27.5, 3.5, 118, A, B, head_w=8.0, head_h=5.0, handle=8.0, shaft=1.4)
    body, lip, clap = bell_mask(16.0, 14.0, 13.0, 12.0)
    rings = mask()
    crescent(rings, 16.0, 24.5, 12.0, 1.3, 195, 345)
    xm = mask()
    line(xm, [(6.0, 31.5), (26.0, 28.0)], 1.2)
    line(xm, [(6.0, 28.0), (26.0, 31.5)], 1.2)
    subject = stack(layer(giant, mix(B, DK_IRON, 0.85), mix(B, (0, 0, 0), 0.2), mix(DK_IRON_HI, A, 0.5), None, axis=(0, -1)), layer(eyes, WHITE, WHITE), *ham,
                    layer(rings, WHITE, A), layer(xm, WHITE, A), layer(body, DK_BONE, DK_BONE_LO, WHITE, DK_IRON_LO, axis=(0.4, 1)), layer(lip, A, mix(A, B, 0.4)),
                    layer(clap, WHITE, A))
    return finish(subject, [glow(giant, A, 2.2, 0.9), glow(eyes, WHITE, 1.4, 1.0), glow(rings, A, 1.6, 1.0), glow(xm, A, 1.4, 1.0)], darkknight_back(A, B))


ICONS = {
    "swordmaster_draw": swordmaster_draw,
    "swordmaster_parry": swordmaster_parry,
    "swordmaster_echo": swordmaster_echo,
    "swordmaster_blood": swordmaster_blood,
    "swordmaster_ult": swordmaster_ult,
    "bloodknight_cleave": bloodknight_cleave,
    "bloodknight_leap": bloodknight_leap,
    "bloodknight_chains": bloodknight_chains,
    "bloodknight_frenzy": bloodknight_frenzy,
    "bloodknight_ult": bloodknight_ult,
    "frostraider_throw": frostraider_throw,
    "frostraider_leap": frostraider_leap,
    "frostraider_shatter": frostraider_shatter,
    "frostraider_jotunn": frostraider_jotunn,
    "frostraider_ult": frostraider_ult,
    "arcaneblade_crescent": arcaneblade_crescent,
    "arcaneblade_cross": arcaneblade_cross,
    "arcaneblade_tempest": arcaneblade_tempest,
    "arcaneblade_rift": arcaneblade_rift,
    "arcaneblade_ult": arcaneblade_ult,
    "elementalblade_flare": elementalblade_flare,
    "elementalblade_surge": elementalblade_surge,
    "elementalblade_bolt": elementalblade_bolt,
    "elementalblade_tide": elementalblade_tide,
    "elementalblade_ult": elementalblade_ult,
    "arcmage_chain": arcmage_chain,
    "arcmage_halo": arcmage_halo,
    "arcmage_vortex": arcmage_vortex,
    "arcmage_orbit": arcmage_orbit,
    "arcmage_ult": arcmage_ult,
    "necromancer_call": necromancer_call,
    "necromancer_yard": necromancer_yard,
    "necromancer_mist": necromancer_mist,
    "necromancer_blight": necromancer_blight,
    "necromancer_ult": necromancer_ult,
    "sniper_heart": sniper_heart,
    "sniper_snare": sniper_snare,
    "sniper_trick": sniper_trick,
    "sniper_mark": sniper_mark,
    "sniper_ult": sniper_ult,
    "battlearcher_swarm": battlearcher_swarm,
    "battlearcher_dive": battlearcher_dive,
    "battlearcher_splinter": battlearcher_splinter,
    "battlearcher_stride": battlearcher_stride,
    "battlearcher_ult": battlearcher_ult,
    "trickster_swap": trickster_swap,
    "trickster_dash": trickster_dash,
    "trickster_twin": trickster_twin,
    "trickster_waltz": trickster_waltz,
    "trickster_ult": trickster_ult,
    "pierrot_box": pierrot_box,
    "pierrot_spring": pierrot_spring,
    "pierrot_balloon": pierrot_balloon,
    "pierrot_doll": pierrot_doll,
    "pierrot_ult": pierrot_ult,
    "stormlancer_cross": stormlancer_cross,
    "stormlancer_drive": stormlancer_drive,
    "stormlancer_drill": stormlancer_drill,
    "stormlancer_rend": stormlancer_rend,
    "stormlancer_ult": stormlancer_ult,
    "dragoon_tail": dragoon_tail,
    "dragoon_jump": dragoon_jump,
    "dragoon_impale": dragoon_impale,
    "dragoon_breath": dragoon_breath,
    "dragoon_ult": dragoon_ult,
    "soulreaper_crescent": soulreaper_crescent,
    "soulreaper_trespass": soulreaper_trespass,
    "soulreaper_harvest": soulreaper_harvest,
    "soulreaper_scythe": soulreaper_scythe,
    "soulreaper_ult": soulreaper_ult,
    "executioner_headhunt": executioner_headhunt,
    "executioner_raven": executioner_raven,
    "executioner_chains": executioner_chains,
    "executioner_knell": executioner_knell,
    "executioner_ult": executioner_ult,
    "thunderlord_arc": thunderlord_arc,
    "thunderlord_step": thunderlord_step,
    "thunderlord_spire": thunderlord_spire,
    "thunderlord_head": thunderlord_head,
    "thunderlord_ult": thunderlord_ult,
    "tyrant_pillage": tyrant_pillage,
    "tyrant_shackle": tyrant_shackle,
    "tyrant_grip": tyrant_grip,
    "tyrant_colossus": tyrant_colossus,
    "tyrant_ult": tyrant_ult,
    "saint_accord": saint_accord,
    "saint_veil": saint_veil,
    "saint_wing": saint_wing,
    "saint_bond": saint_bond,
    "saint_ult": saint_ult,
    "warlock_rain": warlock_rain,
    "warlock_cross": warlock_cross,
    "warlock_wings": warlock_wings,
    "warlock_chain": warlock_chain,
    "warlock_ult": warlock_ult,
    "darkknight_crunch": darkknight_crunch,
    "darkknight_lunge": darkknight_lunge,
    "darkknight_feast": darkknight_feast,
    "darkknight_frenzy": darkknight_frenzy,
    "darkknight_ult": darkknight_ult,
}
