#!/usr/bin/env python3
"""2026-12-24 캐릭터 고르기 무대 (character.CharScene — 사용자가 보낸 사진 그대로: 마을 한 모퉁이 · 오른쪽에 내 캐릭터 · 왼쪽 흰 글
"[ 신규 캐릭터 생성 ] / 좌클릭하여 캐릭터를 생성하세요. / 캐릭터 슬롯: 0 / 2" · 아래 가운데 "◀ [+] ▶" · 오른쪽 "플레이 / 옵션").

보는 사람 머리 위 무대 (quest.Theater — 그 사람에게만 보이는 블록 표시) 에 세우는 마을: 사암 · 벽돌 · 가문비 나무 뼈대 집 둘 · 가운데 돌계단과
등불 기둥 · 오른쪽 이끼 낀 돌담 위 덤불 · 왼쪽 앞 나무 마루 · 풀밭 · 꽃 · 나무 그늘. 하늘은 진짜 하늘 (그동안 낮 — boss.BossSky).

좌표 (무대 기준 — 블록 칸, x 오른쪽 · y 위 · z 카메라 쪽): 카메라 (0, 1.3, 4.2) 가 −z 를 봄 · 배우 발 (1.6, 0, 1.6).
만드는 것: src/main/resources/mmorpg/lobby.json (블록 [x, y, z, 상태, 블록빛, 하늘빛 (, 크기 x, y, z)] — 칸의 작은 쪽 모서리) ·
--preview 면 /tmp/lobby_preview.png (카메라에서 본 색 상자 그림 — 진짜 세계가 비치는 틈은 빨강)

python3 tools/char_lobby.py [--preview]
"""
import json
import math
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "src", "main", "resources", "mmorpg", "lobby.json")
PREVIEW = "--preview" in sys.argv

EYE = (0.0, 1.3, 4.2)
LOOK = (0.2, 1.0, -1.0)
ACTOR = (1.6, 0.0, 1.6)

B = {}          # (x, y, z) → [state, bl, sl, sx, sy, sz]
SUN = (12, 15)  # 해 드는 곳
SHADE = (9, 12)  # 처마 밑 · 덤불 속
DEEP = (6, 9)    # 창 안


def put(x, y, z, state, light=SUN, size=(1, 1, 1)):
    B[(x, y, z)] = [state, light[0], light[1], size[0], size[1], size[2]]


def fill(x0, y0, z0, x1, y1, z1, state, light=SUN):
    for x in range(min(x0, x1), max(x0, x1) + 1):
        for y in range(min(y0, y1), max(y0, y1) + 1):
            for z in range(min(z0, z1), max(z0, z1) + 1):
                put(x, y, z, state, light)


def clear(x, y, z):
    B.pop((x, y, z), None)


def plant(x, z, kind, y=0):
    """풀 · 꽃 (땅 위 y) — 두 칸 풀은 아래 · 위"""
    if kind in ("tall_grass", "large_fern", "rose_bush", "lilac", "peony"):
        put(x, y, z, kind + "[half=lower]")
        put(x, y + 1, z, kind + "[half=upper]")
    else:
        put(x, y, z, kind)


# ------------------------------------------------------------------ 땅

def ground():
    g = "grass_block[snowy=false]"
    for x in range(-7, 7):
        for z in range(-4, 4):
            put(x, -1, z, g)
    # 먼 땅은 두 칸 판 (덮이는 곳이 많아 수를 줄임)
    for x in list(range(-15, -7, 2)) + list(range(7, 15, 2)):
        for z in range(-8, 4, 2):
            put(x, -1, z, g, SUN, (2, 1, 2))
    for x in range(-7, 7, 2):
        for z in range(-10, -4, 2):
            put(x, -1, z, g, SUN, (2, 1, 2))
    # 흙길 (가운데 계단에서 앞으로 — 마루 쪽으로 휘어짐)
    for (x, z) in [(0, -4), (-1, -4), (1, -4), (0, -3), (-1, -3), (-1, -2), (-2, -2), (-2, -1), (-3, -1), (-3, 0)]:
        put(x, -1, z, "dirt_path")


# ------------------------------------------------------------------ 왼쪽 집 (사암 · 벽돌 띠 · 가문비 뼈대 · 창 · 처마 등불)

def left_house():
    z = -4            # 앞벽 칸
    x0, x1 = -11, -2
    for x in range(x0, x1 + 1):
        for y in range(0, 7):
            pillar = x in (x0, -7, x1)
            if pillar:
                s = "spruce_log[axis=y]"
            elif y == 0:
                s = "stone_bricks"
            elif y == 1:
                s = "bricks"
            elif y == 4:
                s = "stripped_spruce_log[axis=x]"
            else:
                s = "cut_sandstone" if (x + y) % 3 else "smooth_sandstone"
            put(x, y, z, s, SHADE if y >= 5 else SUN)
    # 창 둘 (유리 · 안에 책장) · 덧문
    for wx in (-9, -5, -4):
        for y in (2, 3):
            put(wx, y, z, "glass_pane[east=true,west=true]")
            put(wx, y, z - 1, "bookshelf", DEEP)
    for (sx, y) in [(-10, 2), (-10, 3), (-8, 2), (-8, 3), (-6, 4), (-3, 2), (-3, 3)]:
        put(sx, y, z + 1, "spruce_trapdoor[facing=south,half=top,open=true]", SUN)
    # 창 밑 꽃 상자
    for wx in (-9, -5, -4):
        put(wx, 1, z + 1, "spruce_trapdoor[facing=north,half=top,open=true]")
        put(wx, 1, z + 1, "spruce_slab[type=top]")
        plant(wx, z + 1, "red_tulip" if wx % 2 else "allium", y=2)
    # 처마 (앞으로 한 칸 나온 지붕 · 계단꼴로 뒤로 오름)
    for x in range(x0 - 1, x1 + 2):
        put(x, 7, z + 1, "dark_oak_stairs[facing=north,half=bottom,shape=straight]", SUN)
        put(x, 7, z, "dark_oak_planks", SUN)
        put(x, 8, z - 1, "dark_oak_stairs[facing=north,half=bottom,shape=straight]", SUN)
        put(x, 9, z - 2, "dark_oak_stairs[facing=north,half=bottom,shape=straight]", SUN)
        put(x, 10, z - 3, "dark_oak_stairs[facing=north,half=bottom,shape=straight]", SUN)
        put(x, 6, z - 1, "cut_sandstone", SHADE)
    # 처마 밑 등불 (사슬)
    for lx in (-9, -5):
        put(lx, 6, z + 1, "lantern[hanging=true]", (15, 15))
    # 옆벽 (오른쪽 끝 — 가운데 계단 쪽에서 보임)
    for zz in range(-8, z):
        for y in range(0, 7):
            s = "spruce_log[axis=y]" if zz == -8 else ("stone_bricks" if y == 0 else ("bricks" if y == 1 else "cut_sandstone"))
            put(x1, y, zz, s, SHADE)
    # 문 (앞벽 가운데 — 오른쪽 기둥 옆)
    put(-6, 0, z, "spruce_door[half=lower,facing=south,hinge=left,open=false]")
    put(-6, 1, z, "spruce_door[half=upper,facing=south,hinge=left,open=false]")



# ------------------------------------------------------------------ 가운데: 돌계단 · 등불 기둥 · 뒤 마당

def center_steps():
    # 계단 (가운데 x −1 ~ 1 · 뒤로 오름) → 높이 3 의 뒤 마당
    for i in range(3):
        z = -5 - i
        for x in (-1, 0, 1):
            put(x, i, z, "stone_brick_stairs[facing=north,half=bottom,shape=straight]")
            for y in range(0, i):
                put(x, y, z, "stone_bricks")
    # 계단 옆 담 (이끼 낀 돌벽돌) · 등불 기둥
    for side in (-2, 2):
        for i in range(4):
            z = -4 - i
            for y in range(0, i + 1):
                put(side, y, z, "mossy_stone_bricks" if (y + i + side) % 3 == 0 else "stone_bricks")
        for (z, h) in [(-4, 1), (-7, 4)]:
            for y in range(h, h + 2):
                put(side, y, z, "spruce_fence")
            put(side, h + 2, z, "lantern[hanging=false]", (15, 15))
    # 뒤 마당 (높이 3 — 돌벽돌 바닥)
    for x in range(-1, 2):
        for z in range(-12, -7):
            put(x, 2, z, "stone_bricks" if (x + z) % 2 else "polished_andesite")


# ------------------------------------------------------------------ 오른쪽: 높은 터 (돌담 · 덤불) · 뒤 집

def right_terrace():
    # 높은 터 앞 돌담 (z −4, x 2 ~ 12 · 높이 0 ~ 2) 위 풀 · 덤불 (계단 오른쪽 — 사진 가운데 오른쪽의 돌계단 · 돌담)
    for x in range(3, 13):
        for y in range(0, 3):
            s = "mossy_cobblestone" if (x * 3 + y) % 4 == 0 else ("mossy_stone_bricks" if (x + y) % 3 == 0 else "stone_bricks")
            put(x, y, -4, s)
        if x % 4 != 1:
            put(x, 3, -4, "flowering_azalea_leaves" if x % 3 == 0 else "azalea_leaves", SUN)
        for z in range(-12, -4):
            put(x, 2, z, "grass_block[snowy=false]")
    # 오른쪽 끝 돌 화단 (사진 오른쪽: 이끼 돌담 위 덤불)
    for x in range(5, 10):
        for z in range(-2, 3):
            for y in range(0, 2):
                put(x, y, z, "mossy_cobblestone" if (x + z + y) % 3 == 0 else "cobblestone")
            put(x, 2, z, "oak_leaves[persistent=true]" if (x + z) % 2 else "azalea_leaves", SUN)
            if (x + z) % 3 == 0 and x > 5:
                put(x, 3, z, "flowering_azalea_leaves", SUN)
    # 뒤 집 (높은 터 위 z −8 · x 3 ~ 11): 사암 · 벽돌 테 · 문 · 등불
    z = -8
    for x in range(3, 12):
        for y in range(3, 9):
            pillar = x in (3, 7, 11)
            if pillar:
                s = "spruce_log[axis=y]"
            elif y == 3:
                s = "bricks"
            elif y == 6:
                s = "stripped_spruce_log[axis=x]"
            else:
                s = "smooth_sandstone" if (x + y) % 2 else "cut_sandstone"
            put(x, y, z, s, SHADE if y >= 7 else SUN)
    put(5, 3, z, "spruce_door[half=lower,facing=south,hinge=right,open=false]")
    put(5, 4, z, "spruce_door[half=upper,facing=south,hinge=right,open=false]")
    put(6, 5, z + 1, "lantern[hanging=true]", (15, 15))
    put(6, 6, z + 1, "iron_chain[axis=y]", SHADE)
    for wx in (9,):
        for y in (4, 5):
            put(wx, y, z, "glass_pane[east=true,west=true]")
            put(wx, y, z - 1, "bookshelf", DEEP)
    for x in range(2, 13):
        put(x, 9, z + 1, "spruce_stairs[facing=north,half=bottom,shape=straight]", SUN)
        put(x, 9, z, "spruce_planks", SUN)
        put(x, 10, z - 1, "spruce_stairs[facing=north,half=bottom,shape=straight]", SUN)
        put(x, 11, z - 2, "spruce_stairs[facing=north,half=bottom,shape=straight]", SUN)
    # 집 앞 통 · 짚단
    put(9, 3, -6, "barrel[facing=up,open=false]")
    put(10, 3, -6, "hay_block[axis=y]")
    put(10, 4, -6, "hay_block[axis=x]")


# ------------------------------------------------------------------ 위: 나무 그늘 (가운데 뒤 — 하늘을 조금 남김)

def tree():
    tx, tz = -1, -9
    for y in range(3, 9):
        put(tx, y, tz, "oak_log[axis=y]", SHADE)
    for (dx, dy, dz) in [(a, b, c) for a in range(-3, 4) for b in range(7, 11) for c in range(-2, 3)]:
        if abs(dx) + abs(dz) + max(0, dy - 8) * 2 > 4:
            continue
        if (dx, dz) == (0, 0) and dy < 9:
            continue
        put(tx + dx, dy, tz + dz, "oak_leaves[persistent=true]", SUN)
    # 앞으로 뻗은 가지 끝의 잎 (위 왼쪽 그늘)
    for (x, y, z) in [(-4, 8, -5), (-3, 8, -5), (-3, 9, -5), (-4, 9, -6), (-2, 9, -6), (-5, 8, -6)]:
        put(x, y, z, "oak_leaves[persistent=true]", SUN)


# ------------------------------------------------------------------ 왼쪽 앞: 나무 마루 · 계단

def deck():
    """왼쪽 집 앞 마루 (반 칸 높이 — 사진 왼쪽 아래의 나무 마루 · 계단)"""
    for x in range(-10, -3):
        for z in range(-2, 2):
            put(x, 0, z, "spruce_slab[type=bottom]")
    for z in range(-2, 2):
        put(-3, 0, z, "spruce_stairs[facing=west,half=bottom,shape=straight]")
    for x in range(-10, -3):
        put(x, 0, 2, "spruce_stairs[facing=north,half=bottom,shape=straight]")
    for (x, z) in [(-9, 1), (-4, 1)]:
        for y in range(1, 3):
            put(x, y, z, "spruce_fence")
        put(x, 3, z, "lantern[hanging=false]", (15, 15))
    put(-9, 1, -2, "barrel[facing=up,open=false]")
    put(-8, 1, -2, "potted_red_tulip")


# ------------------------------------------------------------------ 둘레 막이 (넓은 시야에서 진짜 세계가 비치지 않게)

def hedges():
    for x in (-14, 14):
        for z in range(-12, 4):
            for y in range(0, 5):
                put(x, y, z, "oak_leaves[persistent=true]" if (x + y + z) % 2 else "azalea_leaves", SHADE)
    for x in range(-15, 16):
        for y in range(0, 6):
            if (x, y, -13) not in B:
                put(x, y, -13, "oak_leaves[persistent=true]" if (x + y) % 3 else "azalea_leaves", SHADE)


# ------------------------------------------------------------------ 풀 · 꽃 (캐릭터 둘레는 비움)

def plants():
    tall = [(-2, -3), (3, -2), (-1, -2), (4, -1), (2, -3)]
    grass = [(0, 1), (1, 0), (-2, -1), (2, -1), (-1, 0), (0, -1), (1, -2), (3, 0), (2, 0), (-3, -2), (0, -2), (3, 1)]
    flowers = [((-2, 0), "poppy"), ((3, -1), "dandelion"), ((-1, -1), "cornflower"), ((1, 1), "azure_bluet"), ((0, 0), "oxeye_daisy"),
               ((1, -1), "allium"), ((-2, -2), "dandelion"), ((4, 1), "poppy"), ((-1, 1), "red_tulip")]
    ax, az = int(math.floor(ACTOR[0])), int(math.floor(ACTOR[2]))
    keep = {(ax, az), (ax - 1, az), (ax, az - 1), (ax - 1, az - 1), (ax + 1, az), (ax, az + 1)}
    project, _ = camera(70, 1920, 1080)

    def behind_ui(x, z, h):
        """글 · 단추 · 아래 슬롯 뒤 (화면에서 겹치는 풀 · 꽃은 뺌 — 붉은 꽃이 흰 글 뒤에서 글을 붉게 보이게 했음)"""
        for yy in (0.1, h):
            q = project((x + 0.5, yy, z + 0.5))
            if q is None:
                continue
            if 230 <= q[0] <= 900 and 420 <= q[1] <= 740:
                return True
            if 1620 <= q[0] <= 1920 and 360 <= q[1] <= 580:
                return True
            if 760 <= q[0] <= 1160 and 930 <= q[1] <= 1080:
                return True
        return False

    for (x, z) in tall:
        if (x, z) in keep or (x, 0, z) in B or behind_ui(x, z, 1.6):
            continue
        plant(x, z, "tall_grass")
    for (x, z) in grass:
        if (x, z) in keep or (x, 0, z) in B or behind_ui(x, z, 0.6):
            continue
        plant(x, z, "short_grass" if (x + z) % 3 else "fern")
    for ((x, z), f) in flowers:
        if (x, z) in keep or (x, 0, z) in B or behind_ui(x, z, 0.6):
            continue
        plant(x, z, f)


def build():
    ground()
    left_house()
    center_steps()
    right_terrace()
    tree()
    deck()
    hedges()
    plants()


# ------------------------------------------------------------------ 미리 보기 (색 상자)

COLORS = {
    "grass_block": ((96, 156, 56), (122, 92, 62)), "dirt_path": ((150, 122, 70),), "stone_bricks": ((122, 121, 122),),
    "mossy_stone_bricks": ((108, 120, 98),), "cobblestone": ((125, 125, 125),), "mossy_cobblestone": ((104, 118, 90),),
    "polished_andesite": ((132, 134, 133),), "cut_sandstone": ((218, 207, 160),), "smooth_sandstone": ((223, 214, 170),),
    "bricks": ((150, 97, 83),), "spruce_log": ((60, 40, 20),), "stripped_spruce_log": ((116, 90, 52),), "oak_log": ((100, 80, 48),),
    "spruce_planks": ((114, 84, 48),), "dark_oak_planks": ((66, 43, 20),), "dark_oak_stairs": ((66, 43, 20),),
    "spruce_stairs": ((114, 84, 48),), "spruce_slab": ((114, 84, 48),), "stone_brick_stairs": ((122, 121, 122),),
    "oak_leaves": ((62, 112, 42),), "azalea_leaves": ((92, 118, 46),), "flowering_azalea_leaves": ((118, 112, 80),),
    "glass_pane": ((170, 200, 215),), "bookshelf": ((110, 70, 40),), "lantern": ((250, 200, 100),), "iron_chain": ((60, 60, 70),),
    "spruce_fence": ((114, 84, 48),), "spruce_trapdoor": ((104, 76, 44),), "spruce_door": ((104, 76, 44),),
    "barrel": ((110, 80, 50),), "hay_block": ((182, 150, 40),), "potted_red_tulip": ((180, 80, 60),),
    "tall_grass": ((86, 140, 50),), "short_grass": ((86, 140, 50),), "fern": ((70, 120, 45),), "poppy": ((200, 40, 40),),
    "dandelion": ((240, 220, 50),), "cornflower": ((80, 110, 220),), "azure_bluet": ((225, 225, 235),), "oxeye_daisy": ((235, 235, 225),),
    "allium": ((180, 110, 220),), "red_tulip": ((210, 60, 50),),
}
SHORT = ("short_grass", "fern", "poppy", "dandelion", "cornflower", "azure_bluet", "oxeye_daisy", "allium", "red_tulip", "potted_red_tulip")
THIN = ("tall_grass", "short_grass", "fern", "poppy", "dandelion", "cornflower", "azure_bluet", "oxeye_daisy", "allium", "red_tulip",
        "spruce_fence", "iron_chain", "lantern", "glass_pane", "spruce_trapdoor", "potted_red_tulip", "spruce_door")


def preview(path="/tmp/lobby_preview.png", fov_deg=70):
    import numpy as np
    from PIL import Image, ImageDraw
    W, H = 960, 540
    fov = math.radians(fov_deg)
    ex, ey, ez = EYE
    lx, ly, lz = LOOK
    dx, dy, dz = lx - ex, ly - ey, lz - ez
    yaw = math.atan2(-dx, dz)
    pitch = -math.atan2(dy, math.hypot(dx, dz))
    f = np.array([-math.sin(yaw) * math.cos(pitch), -math.sin(pitch), math.cos(yaw) * math.cos(pitch)])
    r = np.array([-math.cos(yaw), 0.0, -math.sin(yaw)])
    u = np.cross(r, f)
    t = math.tan(fov / 2)
    aspect = W / H

    def project(p):
        v = np.array(p) - np.array(EYE)
        d = v @ f
        if d <= 0.02:
            return None
        return (W / 2 + (v @ r) / d / (t * aspect) * W / 2, H / 2 - (v @ u) / d / t * H / 2, d)

    zbuf = np.full((H, W), np.inf)
    img = np.zeros((H, W, 3), dtype=np.uint8)
    # 하늘 (지평선 위 파랑) · 땅 밑 (빨강 — 진짜 세계가 비침)
    for yy in range(H):
        ray = f + u * ((H / 2 - yy) / (H / 2) * t)
        img[yy, :, :] = (140, 185, 235) if ray[1] > 0 else (220, 30, 30)

    def tri(a, b, c, col):
        xs = [a[0], b[0], c[0]]
        ys = [a[1], b[1], c[1]]
        x0, x1 = max(0, int(min(xs))), min(W - 1, int(max(xs)) + 1)
        y0, y1 = max(0, int(min(ys))), min(H - 1, int(max(ys)) + 1)
        if x0 > x1 or y0 > y1:
            return
        gx, gy = np.meshgrid(np.arange(x0, x1 + 1) + 0.5, np.arange(y0, y1 + 1) + 0.5)
        den = (b[1] - c[1]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[1] - c[1])
        if abs(den) < 1e-9:
            return
        w0 = ((b[1] - c[1]) * (gx - c[0]) + (c[0] - b[0]) * (gy - c[1])) / den
        w1 = ((c[1] - a[1]) * (gx - c[0]) + (a[0] - c[0]) * (gy - c[1])) / den
        w2 = 1 - w0 - w1
        m = (w0 >= 0) & (w1 >= 0) & (w2 >= 0)
        z = w0 * a[2] + w1 * b[2] + w2 * c[2]
        sub = zbuf[y0:y1 + 1, x0:x1 + 1]
        m &= z < sub
        sub[m] = z[m]
        img[y0:y1 + 1, x0:x1 + 1][m] = col

    faces = [((0, 1, 0), [(0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)], 1.0), ((0, -1, 0), [(0, 0, 0), (0, 0, 1), (1, 0, 1), (1, 0, 0)], 0.5),
             ((0, 0, 1), [(0, 0, 1), (0, 1, 1), (1, 1, 1), (1, 0, 1)], 0.8), ((0, 0, -1), [(0, 0, 0), (1, 0, 0), (1, 1, 0), (0, 1, 0)], 0.8),
             ((1, 0, 0), [(1, 0, 0), (1, 0, 1), (1, 1, 1), (1, 1, 0)], 0.6), ((-1, 0, 0), [(0, 0, 0), (0, 1, 0), (0, 1, 1), (0, 0, 1)], 0.6)]
    for (x, y, z), (state, bl, sl, sx, sy, sz) in B.items():
        name = state.split("[")[0]
        cols = COLORS.get(name, ((255, 0, 255),))
        thin = name in THIN
        hgt = 0.5 if ("slab" in name and "bottom" in state) else (0.6 if name in SHORT else 1.0)
        light = max(bl, sl) / 15.0
        for n, quad, shade in faces:
            c0 = cols[0] if (n[1] > 0 or len(cols) == 1) else cols[1]
            col = tuple(int(min(255, v * shade * (0.55 + 0.45 * light))) for v in c0)
            pts = []
            for (qx, qy, qz) in quad:
                px = x + (0.35 + 0.3 * qx if thin else qx * sx)
                pz = z + (0.35 + 0.3 * qz if thin else qz * sz)
                py = y + qy * sy * hgt
                pts.append(project((px, py, pz)))
            if any(p is None for p in pts):
                continue
            tri(pts[0], pts[1], pts[2], col)
            tri(pts[0], pts[2], pts[3], col)
    im = Image.fromarray(img)
    d = ImageDraw.Draw(im)
    # 배우 (발 · 머리) · 글 자리 · 단추 · 아래 슬롯
    ax, ay, az = ACTOR
    fp, hp = project((ax, 0, az)), project((ax, 1.9, az))
    if fp and hp:
        w = (fp[1] - hp[1]) * 0.3
        d.rectangle([fp[0] - w, hp[1], fp[0] + w, fp[1]], outline=(255, 120, 0), width=2)
    for (p, label) in [((-1.6, 1.45, 1.6), "[ title ]"), ((-1.6, 1.15, 1.6), "line2"), ((-1.6, 0.9, 1.6), "slots")]:
        q = project(p)
        if q:
            d.text((q[0] - 30, q[1] - 6), label, fill=(255, 255, 255))
    im.save(path)
    print("preview", path, "blocks", len(B))


TRANSPARENT = ("leaves", "glass", "fence", "lantern", "chain", "grass", "fern", "poppy", "dandelion", "cornflower", "bluet", "daisy",
               "allium", "tulip", "trapdoor", "door", "potted")


def camera(fov_deg, W, H, eye=None, look=None):
    import numpy as np
    eye = eye or EYE
    look = look or LOOK
    fov = math.radians(fov_deg)
    ex, ey, ez = eye
    lx, ly, lz = look
    dx, dy, dz = lx - ex, ly - ey, lz - ez
    yaw = math.atan2(-dx, dz)
    pitch = -math.atan2(dy, math.hypot(dx, dz))
    f = np.array([-math.sin(yaw) * math.cos(pitch), -math.sin(pitch), math.cos(yaw) * math.cos(pitch)])
    r = np.array([-math.cos(yaw), 0.0, -math.sin(yaw)])
    u = np.cross(r, f)
    t = math.tan(fov / 2)
    aspect = W / H
    e = np.array(eye)

    def project(p):
        v = np.array(p) - e
        d = v @ f
        if d <= 0.02:
            return None
        return (W / 2 + (v @ r) / d / (t * aspect) * W / 2, H / 2 - (v @ u) / d / t * H / 2, d)
    return project, (f, r, u, t)


QUADS = [((0, 1, 0), [(0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)], 1.0), ((0, -1, 0), [(0, 0, 0), (0, 0, 1), (1, 0, 1), (1, 0, 0)], 0.5),
         ((0, 0, 1), [(0, 0, 1), (0, 1, 1), (1, 1, 1), (1, 0, 1)], 0.8), ((0, 0, -1), [(0, 0, 0), (1, 0, 0), (1, 1, 0), (0, 1, 0)], 0.8),
         ((1, 0, 0), [(1, 0, 0), (1, 0, 1), (1, 1, 1), (1, 1, 0)], 0.6), ((-1, 0, 0), [(0, 0, 0), (0, 1, 0), (0, 1, 1), (0, 0, 1)], 0.6)]


def box_quads(k):
    """블록 칸의 면들 (점 넷씩 · 면 그늘) — 얇은 것 (풀 · 꽃 · 울타리) 은 가운데 가는 상자 · 아래 반 칸 판"""
    x, y, z = k
    state, bl, sl, sx, sy, sz = B[k]
    name = state.split("[")[0]
    thin = name in THIN
    y0, y1 = 0.0, 1.0
    if "slab" in name:
        y0, y1 = (0.5, 1.0) if "type=top" in state else (0.0, 0.5)
    elif name in SHORT:
        y1 = 0.6
    out = []
    for n, quad, shade in QUADS:
        pts = []
        for (qx, qy, qz) in quad:
            px = x + (0.35 + 0.3 * qx if thin else qx * sx)
            pz = z + (0.35 + 0.3 * qz if thin else qz * sz)
            py = y + (y0 + (y1 - y0) * qy) * sy
            pts.append((px, py, pz))
        out.append((n, pts, shade))
    return out


def raster_tri(a, b, c, W, H):
    """삼각형이 덮는 칸 (y0, x0, 덮는 표, 깊이 표) — 없으면 None"""
    import numpy as np
    xs = [a[0], b[0], c[0]]
    ys = [a[1], b[1], c[1]]
    x0, x1 = max(0, int(min(xs))), min(W - 1, int(max(xs)) + 1)
    y0, y1 = max(0, int(min(ys))), min(H - 1, int(max(ys)) + 1)
    if x0 > x1 or y0 > y1:
        return None
    den = (b[1] - c[1]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[1] - c[1])
    if abs(den) < 1e-9:
        return None
    gx, gy = np.meshgrid(np.arange(x0, x1 + 1) + 0.5, np.arange(y0, y1 + 1) + 0.5)
    w0 = ((b[1] - c[1]) * (gx - c[0]) + (c[0] - b[0]) * (gy - c[1])) / den
    w1 = ((c[1] - a[1]) * (gx - c[0]) + (a[0] - c[0]) * (gy - c[1])) / den
    w2 = 1 - w0 - w1
    m = (w0 >= -1e-6) & (w1 >= -1e-6) & (w2 >= -1e-6)
    z = w0 * a[2] + w1 * b[2] + w2 * c[2]
    return y0, x0, m, z


def faces2d(k, project):
    out = []
    for n, pts, shade in box_quads(k):
        q = [project(p) for p in pts]
        if any(p is None for p in q):
            return None
        out.append((n, q, shade))
    return out


INTRO_FROM = (EYE[0] - 0.9, EYE[1] + 0.55, EYE[2] + 1.6)
INTRO_LOOK = (LOOK[0] - 0.4, LOOK[1] + 0.2, LOOK[2])


def cull():
    """카메라 (멈춘 자리 — 넓은 시야 · 다가오는 길) 에서 한 점이라도 보이는 블록만 남김 (덮인 블록 · 땅은 버림). 잎 · 유리 · 풀은 뒤를 가리지 않음"""
    keep = set()
    views = [(EYE, LOOK, 100)]
    for k in (0.0, 0.35, 0.7):
        e = tuple(INTRO_FROM[i] + (EYE[i] - INTRO_FROM[i]) * k for i in range(3))
        l = tuple(INTRO_LOOK[i] + (LOOK[i] - INTRO_LOOK[i]) * k for i in range(3))
        views.append((e, l, 90))
    for e, l, fov in views:
        keep |= visible(e, l, fov)
    for k in list(B.keys()):
        if k not in keep:
            del B[k]


def visible(eye, look, fov_deg, W=480, H=270):
    import numpy as np
    project, _ = camera(fov_deg, W, H, eye, look)
    zb = np.full((H, W), np.inf)
    cache = {}
    keep = set()
    for k in B:
        fs = faces2d(k, project)
        if fs is None:
            keep.add(k)  # 카메라를 걸침
            continue
        cache[k] = fs
        if any(w in B[k][0] for w in TRANSPARENT):
            continue
        for n, q, shade in fs:
            for tri in ((q[0], q[1], q[2]), (q[0], q[2], q[3])):
                r = raster_tri(*tri, W, H)
                if r is None:
                    continue
                y0, x0, m, z = r
                sub = zb[y0:y0 + m.shape[0], x0:x0 + m.shape[1]]
                mm = m & (z < sub)
                sub[mm] = z[mm]
    for k, fs in cache.items():
        vis = False
        for n, q, shade in fs:
            for tri in ((q[0], q[1], q[2]), (q[0], q[2], q[3])):
                r = raster_tri(*tri, W, H)
                if r is None:
                    continue
                y0, x0, m, z = r
                sub = zb[y0:y0 + m.shape[0], x0:x0 + m.shape[1]]
                if (m & (z <= sub + 0.02)).any():
                    vis = True
                    break
            if vis:
                break
        if vis:
            keep.add(k)
    return keep


# ------------------------------------------------------------------ 글꼴 (rpg:charsel — 아래 슬롯 상자 · 화살표 · 마우스 · 키)

FONT_JSON = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg", "font", "charsel.json")
FONT_TEX = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg", "textures", "font", "charsel")
BOOK_ICONS = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg", "textures", "item", "theater", "book")
# 글자 → (그림 이름, 높이, 위) — CharScene 과 같은 차례
GLYPHS = [
    ("\ue000", "mouse_l", 9, 8), ("\ue001", "mouse_r", 9, 8), ("\ue002", "key_a", 9, 8), ("\ue003", "key_d", 9, 8), ("\ue004", "key_f", 9, 8),
    ("\ue005", "box_plus", 16, 14), ("\ue006", "arrow_l", 9, 8), ("\ue007", "arrow_r", 9, 8), ("\ue008", "box_lock", 16, 14),
]
BOX_JOBS = ["swordsman", "warrior", "mage", "archer", "assassin", "priest", "paladin", "spiritist", "novice"]  # 2027-01-02 정령술사 · 2026-12-25 수호기사 → 팔라딘 (CharSelectScene.BOX_JOBS)
for i, j in enumerate(BOX_JOBS):
    GLYPHS.append((chr(0xE010 + i), "box_" + j, 16, 14))


def font():
    from PIL import Image, ImageDraw
    os.makedirs(FONT_TEX, exist_ok=True)
    W_ = (255, 255, 255, 255)
    INK = (34, 30, 28, 255)
    GOLD = (242, 200, 90, 255)
    GREY = (150, 150, 158, 255)

    def rounded(size, r, fill):
        im = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        d = ImageDraw.Draw(im)
        d.rounded_rectangle([0, 0, size - 1, size - 1], radius=r, fill=fill)
        return im

    imgs = {}
    # 아래 슬롯 상자 (사진: 흰 둥근 네모 · 검은 +) — 40 × 40 (글자 높이 16 에 그림 — 칸이 촘촘)
    box = rounded(40, 7, W_)
    plus = box.copy()
    d = ImageDraw.Draw(plus)
    d.rectangle([18, 9, 21, 30], fill=INK)
    d.rectangle([9, 18, 30, 21], fill=INK)
    imgs["box_plus"] = plus
    for j in BOX_JOBS + ["lock"]:
        src = Image.open(os.path.join(BOOK_ICONS, "icon_" + j + ".png")).convert("RGBA")
        b = box.copy()
        b.alpha_composite(src, (4, 4))
        imgs["box_" + j] = b
    # 화살표 (흰 세모 7 × 9)
    for name, pts in (("arrow_l", [(6, 0), (0, 4), (6, 8)]), ("arrow_r", [(0, 0), (6, 4), (0, 8)])):
        im = Image.new("RGBA", (7, 9), (0, 0, 0, 0))
        ImageDraw.Draw(im).polygon(pts, fill=W_)
        imgs[name] = im
    # 마우스 (7 × 9 — 누르는 쪽 금빛)
    for name, left in (("mouse_l", True), ("mouse_r", False)):
        im = Image.new("RGBA", (7, 9), (0, 0, 0, 0))
        d = ImageDraw.Draw(im)
        d.rounded_rectangle([0, 0, 6, 8], radius=3, fill=GREY)
        d.rectangle([0, 3, 6, 3], fill=(70, 70, 78, 255))
        d.rectangle([3, 0, 3, 3], fill=(70, 70, 78, 255))
        if left:
            d.rectangle([1, 1, 2, 2], fill=GOLD)
            d.point((2, 0), fill=GOLD)
        else:
            d.rectangle([4, 1, 5, 2], fill=GOLD)
            d.point((4, 0), fill=GOLD)
        imgs[name] = im
    # 키 (9 × 9 — 흰 테 · 글자 도트)
    LET = {"a": ["0110", "1001", "1111", "1001", "1001"], "d": ["1110", "1001", "1001", "1001", "1110"], "f": ["1111", "1000", "1110", "1000", "1000"]}
    for k, rows in LET.items():
        im = Image.new("RGBA", (9, 9), (0, 0, 0, 0))
        d = ImageDraw.Draw(im)
        d.rounded_rectangle([0, 0, 8, 8], radius=2, outline=W_, fill=(40, 40, 46, 200))
        for yy, row in enumerate(rows):
            for xx, c in enumerate(row):
                if c == "1":
                    im.putpixel((2 + xx, 2 + yy), W_)
        imgs["key_" + k] = im
    provs = []
    for ch, name, h, a in GLYPHS:
        imgs[name].save(os.path.join(FONT_TEX, name + ".png"))
        provs.append({"type": "bitmap", "file": "rpg:font/charsel/" + name + ".png", "height": h, "ascent": a, "chars": [ch]})
    provs.append({"type": "reference", "id": "minecraft:default"})
    with open(FONT_JSON, "w", encoding="utf-8") as fp:
        json.dump({"providers": provs}, fp, ensure_ascii=False, indent=1)
        fp.write("\n")
    print("font charsel", len(GLYPHS), "glyphs →", FONT_JSON)
    if PREVIEW:
        sheet = Image.new("RGBA", (len(imgs) * 48, 48), (70, 90, 60, 255))
        for i, (k, im) in enumerate(imgs.items()):
            sheet.alpha_composite(im, (i * 48 + 2, 2))
        sheet = sheet.resize((sheet.width * 2, sheet.height * 2), Image.NEAREST)
        sheet.save("/tmp/charsel_glyphs.png")


def main():
    font()
    build()
    before = len(B)
    cull()
    print("culled", before, "→", len(B))
    out = []
    for (x, y, z), (state, bl, sl, sx, sy, sz) in sorted(B.items(), key=lambda kv: (kv[0][2], kv[0][1], kv[0][0])):
        row = [x, y, z, state, bl, sl]
        if (sx, sy, sz) != (1, 1, 1):
            row += [sx, sy, sz]
        out.append(row)
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "w", encoding="utf-8") as fp:
        json.dump({"_comment": "tools/char_lobby.py 가 만든 캐릭터 고르기 무대 (블록 [x, y, z, 상태, 블록빛, 하늘빛 (, 크기)])",
                   "eye": EYE, "look": LOOK, "actor": ACTOR, "blocks": out}, fp, ensure_ascii=False, separators=(",", ":"))
    print("lobby blocks", len(out), "→", OUT)
    if PREVIEW:
        preview()
        preview("/tmp/lobby_preview_wide.png", 95)


if __name__ == "__main__":
    main()
