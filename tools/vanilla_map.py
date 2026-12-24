#!/usr/bin/env python3
"""2026-12-21 세계 지도 창 (사용자 "이동시스템을 지도에서 해당 섬을 누르면 이동되게 할건데 섬 열리는걸 최소 레벨 + 전투력이 되어야 열리게 하고
최소 조건이 안되면 지도에서 검은색 실루엣만 보이게") — 모드 없는 클라이언트의 상자 창 (9 × 6 + 가방 자리) 제목 글자로 그리는 바탕 · 섬 그림.

- 바탕 map/map_bg.png (VanillaGui.Bg.MAP · 창 176 × 236, 위 14 는 금 장식 — 1배: 글꼴 그림은 한 장이 256 텍셀 넘으면 그려지지 않음): 남색 판 · 금테 ·
  바다 (2배로 그려 줄임 — 물결 · 위경선 · 어두운 가장자리 · 나침반)
- 섬마다 둘 (gui/map/): isl_<섬>.png (색 — 실제 지형을 위에서 본 그림 · 얕은 물 테 · 그림자 · 이름) · isl_<섬>_dark.png (검은 실루엣 — 이름 없음).
  자리는 그림 지도 (LAYOUT — 방향은 실제와 같고 거리는 줄임), 크기는 모든 섬이 같은 배율 (ART)
- here.png: 지금 있는 섬 핀 (섬마다 세로 자리가 다른 글꼴 — 같은 그림)
- map.json: fonts (VanillaPack.mapFonts 가 그대로 — 글꼴 rpg:map_*), glyphs (이름 → 글꼴 · 글자 · 너비 · 창 x), islands (섬 → 누르는 칸 [줄, 칸] ·
  핀 글자)

섬 모양: tools/map_art/islands/<섬>.png (tools/map_art/IslandShapes.java — core FieldTerrain 을 6 블록/픽셀로, 바다는 투명).
python3 tools/vanilla_map.py [Galmuri 글꼴 폴더 (기본 /tmp/galmuri/package/dist)]
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
GUI = os.path.join(ROOT, "src", "main", "resources", "mmorpg", "vanilla", "gui")
OUT = os.path.join(GUI, "map")
ART_DIR = os.path.join(ROOT, "tools", "map_art", "islands")
FONTS = sys.argv[1] if len(sys.argv) > 1 else "/tmp/galmuri/package/dist"

S = 2                        # 그림 배율 (GUI 1px = 2 텍셀)
MW, VH, MTOP = 176, 221, 14  # 창 너비 · 바닐라 상자 그림 높이 (0 ~ 220 불투명) · 위 여유
BG_H = 236                   # 바탕 글자 높이 (VanillaGui.MENU_H)
SEA = (4, 15, 171, 217)      # 바다 판 (창 좌표, 끝 포함)

# 2026-12-24 고른 방향 (시안 Final-Menu — 메뉴 · 대화창과 같은 창: 검은 테 · 금 줄 · 어두운 판)
VOID = (11, 13, 18)
PANEL = (23, 27, 38)
OUTLINE = (11, 13, 18)
GOLD_HI = (245, 217, 142)
GOLD = (217, 178, 90)
GOLD_MID = (176, 134, 58)
GOLD_LO = (120, 88, 34)
GOLD_DK = (70, 52, 22)
GEM = (226, 112, 60)
GEM_HI = (255, 196, 128)

ART = 0.026   # 섬 그림 크기: GUI px / 블록 (모든 섬 같음 — 2026-12-22 섬을 0.7 ~ 0.85 배로 줄여 0.020 → 0.026, 지도에서 크기는 비슷하게)
# 섬 → 지도 이름 · 그림 가운데 (창 좌표) · 이름 자리 ("b" 아래 가운데 · "r" 오른쪽 · "l" 왼쪽, 이름 가운데 x 를 dx 만큼 옮김)
LAYOUT = {
    # 2026-12-23 섬 자리를 흩음 (사용자 "섬 위치도 너무 직선으로 되어 있음 약간 퍼져 있어도 될듯") — 실제 자리 × 0.0195 (가운데 87 · 116 쪽으로), 붙은 곶은 북쪽 섬 위
    "rift": ("공허 섬", 41, 36, "b", 0),
    "cape": ("균열 곶", 81, 55, "r", 0),
    "frost": ("북쪽 섬", 81, 75, "r", 0),
    "snowcrown": ("눈꽃성", 39, 86, "b", 0),
    "tides": ("바다 섬", 33, 119, "b", -2),
    "midgard": ("한마당", 73, 114, "b", 0),
    "harvest": ("농장 섬", 106, 100, "b", 0),
    "sage": ("바위 나라", 145, 108, "b", 0),
    "sands": ("사막 섬", 62, 146, "b", 0),
    "thunder": ("번개 나라", 117, 144, "b", 0),
    "shieldwall": ("불 나라", 96, 181, "r", 0),
    "muspel": ("무스펠", 60, 201, "r", 0),
}
# 묶음 (큰 섬 그림에 함께 — 실제 자리 차를 SPREAD 배 벌려서)
GROUP = {"tides": ["serpent", "gull", "seal"]}
SPREAD = 1.3


def font(name, size):
    return ImageFont.truetype(os.path.join(FONTS, name), size)


def cell_x(c):
    return 7 + 18 * c


def cell_y(r):
    return 17 + 18 * r if r < 6 else (138 + 18 * (r - 6) if r < 9 else 196)


def rounded(w, h, r):
    m = np.ones((h, w), dtype=bool)
    for y in range(h):
        for x in range(w):
            dx = min(x, w - 1 - x)
            dy = min(y, h - 1 - y)
            if dx < r and dy < r and (r - dx - 0.5) ** 2 + (r - dy - 0.5) ** 2 > r * r:
                m[y, x] = False
    return m


def erode(m):
    n = m.copy()
    n[1:, :] &= m[:-1, :]
    n[:-1, :] &= m[1:, :]
    n[:, 1:] &= m[:, :-1]
    n[:, :-1] &= m[:, 1:]
    n[0, :] = n[-1, :] = False
    n[:, 0] = n[:, -1] = False
    return n


def dilate(m, k):
    im = Image.fromarray((m * 255).astype(np.uint8), "L").filter(ImageFilter.MaxFilter(2 * k + 1))
    return np.array(im) > 0


def label(text, fnt, fill=(250, 236, 196), edge=(14, 16, 26)):
    """텍셀 해상도 글자 (외곽선 1 · 아래 그림자 1) — RGBA"""
    tmp = Image.new("L", (200, 30), 0)
    d = ImageDraw.Draw(tmp)
    d.fontmode = "1"
    d.text((3, 20), text, font=fnt, fill=255, anchor="ls")
    bb = tmp.getbbox()
    g = np.array(tmp.crop(bb)) > 0
    h, w = g.shape
    pad = np.zeros((h + 3, w + 2), bool)
    pad[1:h + 1, 1:w + 1] = g
    ring = dilate(pad, 1) & ~pad
    shadow = np.zeros_like(pad)
    shadow[2:, 1:] = pad[:-2, :-1] | ring[1:-1, :-1]
    out = np.zeros(pad.shape + (4,), np.uint8)
    out[shadow & ~pad & ~ring] = (0, 0, 0, 110)
    out[ring] = edge + (255,)
    out[pad] = fill + (255,)
    return Image.fromarray(out, "RGBA")


# ------------------------------------------------------------------ 바탕

def background():
    W, H = MW, BG_H
    base = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    px = base.load()

    def put(x, y, col):
        yy = y + MTOP
        if 0 <= x < W and 0 <= yy < H:
            px[x, yy] = tuple(col[:3]) + (255,)

    def rings(x0, y0, x1, y1, cols, r=3):
        w, h = x1 - x0 + 1, y1 - y0 + 1
        cur = rounded(w, h, r)
        for col in cols:
            for yy in range(h):
                for xx in range(w):
                    if cur[yy, xx]:
                        put(x0 + xx, y0 + yy, col)
            cur = erode(cur)

    for y in range(VH):
        for x in range(MW):
            put(x, y, VOID)
    rings(0, 0, MW - 1, VH - 1, [OUTLINE, GOLD, OUTLINE, PANEL], r=0)
    for x in range(3, MW - 3):
        for y in (3, 4):
            put(x, y, (42, 48, 70))
    for y in range(3, VH - 3):
        for x in (3, 4):
            put(x, y, (42, 48, 70))
    rings(SEA[0] - 2, SEA[1] - 2, SEA[2] + 2, SEA[3] + 2, [OUTLINE, (52, 59, 82), OUTLINE], r=0)
    # (예전: 위 금 장식 — 메뉴와 같은 날개 + 보석. 2026-12-24 시안에는 없음)
    cx = MW // 2
    for dx in ([] if True else range(-30, 31)):
        t = abs(dx) / 30
        hgt = int(round(4 * (1 - t) ** 0.7))
        for dy in range(hgt + 1):
            put(cx + dx, -1 - dy, GOLD_HI if dy == hgt else (GOLD if dy > hgt // 2 else GOLD_MID))
        put(cx + dx, -2 - hgt, OUTLINE)
    big = base.resize((W * S, H * S), Image.NEAREST)

    # 바다 (2배)
    x0, y0 = SEA[0] * S, (SEA[1] + MTOP) * S
    w, h = (SEA[2] - SEA[0] + 1) * S, (SEA[3] - SEA[1] + 1) * S
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    # 가운데 (한마당 근처) 가 밝은 물빛 → 가장자리 깊은 남색
    cxp, cyp = (87 - SEA[0]) * S, (112 - SEA[1]) * S
    d = np.sqrt(((xx - cxp) / (w * 0.62)) ** 2 + ((yy - cyp) / (h * 0.62)) ** 2)
    t = np.clip(1 - d, 0, 1) ** 1.3
    deep = np.array([14, 36, 64], np.float32)
    mid = np.array([30, 84, 120], np.float32)
    sea = deep + (mid - deep) * t[..., None]
    # 큰 물결 무늬 (느린 사인 둘 — 물빛 얼룩)
    blot = np.sin(xx * 0.045 + np.sin(yy * 0.03) * 2.0) * np.sin(yy * 0.05 + np.sin(xx * 0.02) * 1.5)
    sea += (blot * 6)[..., None]
    # 작은 물결 표시 ("︶" 모양 — 흩어 둠)
    rng = np.random.default_rng(7)
    wave_layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    wd = ImageDraw.Draw(wave_layer)
    for _ in range(70):
        wx, wy = rng.uniform(6, w - 12), rng.uniform(6, h - 8)
        a = int(rng.uniform(50, 90))
        for k in range(2):
            ox = wx + k * 5
            wd.arc((ox, wy, ox + 5, wy + 4), 200, 340, fill=(150, 200, 225, a), width=1)
    # 위경선 (점선 · 흐린 금)
    grid = np.zeros((h, w), bool)
    for gxp in range(0, w, 30 * S):
        grid[:, gxp] = (np.arange(h) // 2) % 3 == 0
    for gyp in range(0, h, 30 * S):
        grid[gyp, :] = (np.arange(w) // 2) % 3 == 0
    sea = np.where(grid[..., None], sea * 0.75 + np.array([150, 130, 80], np.float32) * 0.25, sea)
    # 가장자리 어둡게 (안쪽 그림자)
    edge = np.minimum(np.minimum(xx, w - 1 - xx), np.minimum(yy, h - 1 - yy)) / S
    dark = np.clip(1 - edge / 10, 0, 1) ** 1.8
    sea = sea * (1 - dark[..., None] * 0.55)
    sea_img = Image.fromarray(np.clip(sea, 0, 255).astype(np.uint8), "RGB").convert("RGBA")
    sea_img.alpha_composite(wave_layer)
    big.paste(sea_img, (x0, y0))

    # 나침반 (왼쪽 아래)
    compass(big, 26 * S, (194 + MTOP) * S)
    # 2026-12-21 바탕은 1배 (CI 50771826593 사진: 글꼴 그림은 한 장이 256 텍셀을 넘으면 그려지지 않음 — 2배 352 × 472 는 빠지고 뒤 글자가 왼쪽으로 밀림):
    # 바다 · 나침반은 2배로 그려 줄이고 (부드럽게), 금테는 1배 그대로, 안내 글자는 1배 픽셀 글꼴
    small = big.resize((W, H), Image.BOX)
    frame = base.copy()
    sx0, sy0 = SEA[0], SEA[1] + MTOP
    sea_small = small.crop((sx0, sy0, SEA[2] + 1, SEA[3] + MTOP + 1))
    frame.paste(sea_small, (sx0, sy0))
    # (안내 글 "섬을 누르면 이동" 은 뺌 — 1배 글자가 공허 섬 · 무스펠 이름과 겹침 (CI 50773838495 사진), 섬 설명에 "눌러서 이동")
    return frame


def compass(img, cx, cy):
    d = ImageDraw.Draw(img)
    r = 13 * S
    d.ellipse((cx - r, cy - r, cx + r, cy + r), outline=(214, 170, 80, 170), width=2)
    d.ellipse((cx - r + 6, cy - r + 6, cx + r - 6, cy + r - 6), outline=(120, 88, 34, 160), width=1)
    for ang in range(0, 360, 45):
        a = math.radians(ang)
        main = ang % 90 == 0
        ln = (r - 2) if main else (r - 10)
        tip = (cx + math.sin(a) * ln, cy - math.cos(a) * ln)
        wdt = 4 if main else 3
        s1 = (cx + math.sin(a + 1.57) * wdt, cy - math.cos(a + 1.57) * wdt)
        s2 = (cx + math.sin(a - 1.57) * wdt, cy - math.cos(a - 1.57) * wdt)
        col_l = (250, 226, 156, 235) if main else (176, 134, 58, 220)
        col_d = (176, 134, 58, 235) if main else (120, 88, 34, 220)
        d.polygon([tip, s1, (cx, cy)], fill=col_l)
        d.polygon([tip, s2, (cx, cy)], fill=col_d)
    d.ellipse((cx - 3, cy - 3, cx + 3, cy + 3), fill=(255, 236, 190, 255), outline=(70, 52, 22, 255))
    n = label("N", font("Galmuri9.ttf", 10), fill=(250, 226, 156), edge=(20, 16, 10))
    img.alpha_composite(n, (int(cx - n.size[0] / 2), int(cy - r - n.size[1] - 1)))


# ------------------------------------------------------------------ 섬

META = json.load(open(os.path.join(ART_DIR, "meta.json")))


def shape(island):
    """섬 모양 (투명 바다 · 다른 섬 땅은 뺌) — RGB (얕은 물 위에 합침) · 땅 가림 (0 ~ 1)"""
    a = np.array(Image.open(os.path.join(ART_DIR, island + ".png")).convert("RGBA")).astype(np.float32)
    land = a[:, :, 3] >= 250
    water = (a[:, :, 3] > 0) & (a[:, :, 3] < 250) & (a[:, :, 2] > a[:, :, 0] + 10)
    rgb = a[:, :, :3].copy()
    shallow = np.array([96, 170, 196], np.float32)
    al = a[:, :, 3:4] / 255
    rgb = np.where(water[..., None], rgb * al + shallow * (1 - al), rgb)
    keep = land | water
    rgb[~keep] = shallow
    return rgb, land.astype(np.float32), keep.astype(np.float32)


def scaled(island, scale_px):
    """섬 모양을 텍셀 배율로 (k 블록/픽셀 → scale_px 텍셀/블록): RGB · 땅 (0 ~ 1) · 모양 (땅 + 안쪽 물)"""
    m = META[island]
    rgb, land, keep = shape(island)
    f = scale_px * m["k"]
    w = max(2, int(round(rgb.shape[1] * f)))
    hgt = max(2, int(round(rgb.shape[0] * f)))
    rgb_s = np.array(Image.fromarray(rgb.astype(np.uint8), "RGB").resize((w, hgt), Image.LANCZOS)).astype(np.float32)
    land_s = np.array(Image.fromarray((land * 255).astype(np.uint8), "L").resize((w, hgt), Image.BOX)).astype(np.float32) / 255
    keep_s = np.array(Image.fromarray((keep * 255).astype(np.uint8), "L").resize((w, hgt), Image.BOX)).astype(np.float32) / 255
    return rgb_s, land_s, keep_s, f


def island_art(island):
    """색 그림 · 검은 실루엣 (같은 크기) · 그림 왼쪽 위의 창 자리 (텍셀) · 땅 가림 (클릭 칸)"""
    name, gxc, gyc, side, ldx = LAYOUT[island]
    group = [island] + GROUP.get(island, [])
    tex = ART * S                       # 텍셀 / 블록
    parts = []
    for g in group:
        m = META[g]
        rgb, land, keep, f = scaled(g, tex)
        # 모양 그림 가운데 (블록) 와 섬 가운데의 차
        cxw = m["x0"] + rgb.shape[1] / f * m["k"] / m["k"] / 1.0
        box_cx = m["x0"] + m["w"] * m["k"] / 2
        box_cz = m["z0"] + m["w"] * m["k"] / 2
        if g == island:
            ox, oz = 0.0, 0.0
        else:
            mi = META[island]
            ox, oz = (m["x"] - mi["x"]) * SPREAD, (m["z"] - mi["z"]) * SPREAD
        # 섬 가운데의 텍셀 자리 (창 기준 · MTOP 포함)
        ccx = gxc * S + ox * tex + (box_cx - m["x"]) * tex
        ccy = (gyc + MTOP) * S + oz * tex + (box_cz - m["z"]) * tex
        parts.append((rgb, land, keep, ccx - rgb.shape[1] / 2, ccy - rgb.shape[0] / 2))
    pad = 6
    x0 = int(math.floor(min(p[3] for p in parts))) - pad
    y0 = int(math.floor(min(p[4] for p in parts))) - pad
    x1 = int(math.ceil(max(p[3] + p[0].shape[1] for p in parts))) + pad
    y1 = int(math.ceil(max(p[4] + p[0].shape[0] for p in parts))) + pad
    x0 -= x0 % S
    y0 -= y0 % S
    W, H = x1 - x0, y1 - y0
    W += W % S
    H += H % S
    rgb = np.zeros((H, W, 3), np.float32)
    land = np.zeros((H, W), np.float32)
    keep = np.zeros((H, W), np.float32)
    for prgb, pl, pk, px_, py_ in parts:
        ix, iy = int(round(px_ - x0)), int(round(py_ - y0))
        h_, w_ = pl.shape
        sl = (slice(iy, iy + h_), slice(ix, ix + w_))
        sel = pk > keep[sl]
        rgb[sl][sel] = prgb[sel]
        keep[sl] = np.maximum(keep[sl], pk)
        land[sl] = np.maximum(land[sl], pl)
    landm = land > 0.5
    shapem = (keep > 0.5) | landm
    rim1 = dilate(shapem, 1) & ~shapem         # 얕은 물 테 (안 — 밝게)
    rim = dilate(shapem, 2) & ~shapem          # 얕은 물 테 (바깥 — 흐리게)
    edge = dilate(shapem, 3) & ~dilate(shapem, 2)  # 바깥 어두운 테
    col = np.zeros((H, W, 4), np.float32)
    # 그림자 (오른쪽 아래 2 텍셀)
    sh = np.zeros((H, W), bool)
    sh[2:, 2:] = dilate(shapem, 2)[:-2, :-2]
    col[sh] = (4, 10, 20, 120)
    col[edge] = (8, 22, 36, 170)
    col[rim] = (78, 150, 180, 170)
    col[rim1] = (140, 206, 222, 235)
    # 땅: 조금 밝고 진하게 + 해안선 1 텍셀 밝은 모래빛
    body = rgb.copy()
    body = np.clip((body - 128) * 1.08 + 128 + 6, 0, 255)
    coast = shapem & ~erode(shapem)
    col[shapem, :3] = body[shapem]
    col[shapem, 3] = 255
    col[coast, :3] = np.clip(body[coast] * 0.7 + np.array([230, 220, 180]) * 0.3, 0, 255)
    color = Image.fromarray(col.astype(np.uint8), "RGBA")
    # 검은 실루엣: 모양 · 테 (이름 없음)
    dk = np.zeros((H, W, 4), np.uint8)
    dk[sh] = (2, 4, 8, 110)
    dk[rim] = (40, 46, 62, 255)
    dk[shapem] = (8, 9, 14, 255)
    dark = Image.fromarray(dk, "RGBA")
    # 이름 (색 그림만)
    lab = label(name, font("Galmuri11-Bold.ttf", 12))
    ys, xs = np.where(landm)
    if side == "b":
        lx = int(round(gxc * S - x0 + ldx * S - lab.size[0] / 2))
        ly = int(ys.max()) + 3
    elif side == "r":
        lx = int(xs.max()) + 5
        ly = int(round((gyc + MTOP) * S - y0 - lab.size[1] / 2))
    else:
        lx = int(xs.min()) - 5 - lab.size[0]
        ly = int(round((gyc + MTOP) * S - y0 - lab.size[1] / 2))
    # 이름이 그림 밖이면 그림을 늘림
    ex0, ey0 = min(0, lx), min(0, ly)
    ex1, ey1 = max(W, lx + lab.size[0]), max(H, ly + lab.size[1])
    ex0 -= (-ex0) % S if ex0 < 0 else 0
    ey0 -= (-ey0) % S if ey0 < 0 else 0
    NW, NH = ex1 - ex0, ey1 - ey0
    NW += NW % S
    NH += NH % S
    big_c = Image.new("RGBA", (NW, NH), (0, 0, 0, 0))
    big_c.alpha_composite(color, (-ex0, -ey0))
    big_c.alpha_composite(lab, (lx - ex0, ly - ey0))
    big_d = Image.new("RGBA", (NW, NH), (0, 0, 0, 0))
    big_d.alpha_composite(dark, (-ex0, -ey0))
    land_full = np.zeros((NH, NW), bool)
    land_full[-ey0:-ey0 + H, -ex0:-ex0 + W] = shapem
    return big_c, big_d, x0 + ex0, y0 + ey0, land_full


def adv(im, scale):
    a = np.array(im)[:, :, 3]
    cols = np.where(a.any(axis=0))[0]
    w = 0 if len(cols) == 0 else int(cols[-1]) + 1
    return int(0.5 + w * scale) + 1


def pin():
    """지금 있는 곳 핀 (빛 + 금 물방울) — 11 × 15 GUI"""
    W, H = 11 * S, 15 * S
    im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse((1, 1, W - 2, W - 2), fill=(255, 220, 120, 90))
    im.alpha_composite(glow.filter(ImageFilter.GaussianBlur(1.5)))
    cx = W / 2
    d.polygon([(cx - 6, 12), (cx + 6, 12), (cx, H - 1)], fill=(232, 150, 52, 255), outline=(40, 20, 8, 255))
    d.ellipse((cx - 8, 3, cx + 8, 19), fill=(255, 206, 96, 255), outline=(40, 20, 8, 255), width=2)
    d.ellipse((cx - 3, 8, cx + 3, 14), fill=(255, 255, 236, 255))
    d.ellipse((cx - 6, 5, cx - 2, 9), fill=(255, 240, 200, 160))
    return im


def main():
    os.makedirs(OUT, exist_ok=True)
    fonts = {}
    glyphs = {}
    code = [0xEC00]

    def glyph(name, file, im, wx, wy, font_name):
        """그림 im (2배) 을 창 (wx, wy) GUI 자리에 (wy = 창 위 기준 — 위 여유 MTOP 는 빼고)"""
        ch = chr(code[0])
        code[0] += 1
        h = im.size[1] // S
        asc = 13 - wy
        assert asc <= h, (name, asc, h)
        fonts.setdefault(font_name, []).append({"type": "bitmap", "file": "rpg:gui/map/" + file + ".png", "height": h, "ascent": asc, "chars": [ch]})
        glyphs[name] = {"font": "rpg:" + font_name, "char": ch, "adv": adv(im, 1 / S), "x": wx}

    bg1 = background()
    bg1.save(os.path.join(OUT, "map_bg.png"))
    bg = bg1.resize((bg1.size[0] * S, bg1.size[1] * S), Image.NEAREST)  # 미리보기 (섬 그림과 같은 2배)
    islands = {}
    lands = {}
    for isl in LAYOUT:
        col, dark, tx0, ty0, land = island_art(isl)
        assert tx0 % S == 0 and ty0 % S == 0, (isl, tx0, ty0)
        col.save(os.path.join(OUT, "isl_" + isl + ".png"))
        dark.save(os.path.join(OUT, "isl_" + isl + "_dark.png"))
        wx, wy = tx0 // S, ty0 // S - MTOP
        glyph("isl_" + isl, "isl_" + isl, col, wx, wy, "map_isl")
        glyph("isl_" + isl + "_dark", "isl_" + isl + "_dark", dark, wx, wy, "map_isl")
        lands[isl] = (land, tx0, ty0)
        islands[isl] = {"name": LAYOUT[isl][0], "cx": LAYOUT[isl][1], "cy": LAYOUT[isl][2]}
    # 누르는 칸: 칸 안쪽 (16 × 16) 을 가장 많이 덮는 섬 (8% 넘게) · 칸이 없는 섬은 제 땅을 가장 많이 덮는 칸을 빼앗음
    cover = {}
    for r in range(10):
        for c in range(9):
            bx0, by0 = cell_x(c) * S, (cell_y(r) + MTOP) * S
            best = None
            for isl, (land, tx0, ty0) in lands.items():
                xa, ya = bx0 - tx0, by0 - ty0
                sub = land[max(0, ya):max(0, ya + 16 * S), max(0, xa):max(0, xa + 16 * S)]
                v = sub.sum() / (16 * S) ** 2 if sub.size else 0
                cover[(r, c, isl)] = v
                if v > 0.08 and (best is None or v > best[1]):
                    best = (isl, v)
            if best:
                islands[best[0]].setdefault("cells", []).append([r, c])
    owner = {(r, c): isl for isl in islands for r, c in islands[isl].get("cells", [])}
    for isl in islands:
        if islands[isl].get("cells"):
            continue
        r, c = max(((r, c) for r in range(10) for c in range(9)), key=lambda rc: cover[(rc[0], rc[1], isl)])
        prev = owner.get((r, c))
        if prev:
            islands[prev]["cells"].remove([r, c])
        islands[isl]["cells"] = [[r, c]]
        owner[(r, c)] = isl
    for isl in islands:
        assert islands[isl]["cells"], isl
    # 핀 (섬마다 세로 자리 — 끝이 섬 가운데 조금 위)
    p = pin()
    p.save(os.path.join(OUT, "here.png"))
    for isl, info in islands.items():
        glyph("here_" + isl, "here", p, info["cx"] - 5, info["cy"] - 16, "map_here")
    json.dump({"fonts": fonts, "glyphs": glyphs, "islands": islands}, open(os.path.join(OUT, "map.json"), "w", encoding="utf-8"),
              ensure_ascii=False, indent=1)
    # 미리보기 (모두 열림 · 반쯤 · 칸 표시)
    for mode in ("open", "half", "cells"):
        prev = bg.copy()
        for i, (isl, info) in enumerate(islands.items()):
            dark_ = mode == "half" and i % 2 == 1
            im = Image.open(os.path.join(OUT, "isl_" + isl + ("_dark" if dark_ else "") + ".png"))
            g = glyphs["isl_" + isl]
            prev.alpha_composite(im, (g["x"] * S, (13 - fonts["map_isl"][[f["chars"][0] for f in fonts["map_isl"]].index(g["char"])]["ascent"] + MTOP) * S))
        if mode == "half":
            g = glyphs["here_midgard"]
            prev.alpha_composite(p, (g["x"] * S, (islands["midgard"]["cy"] - 16 + MTOP) * S))
        if mode == "cells":
            d = ImageDraw.Draw(prev)
            for isl, info in islands.items():
                for r, c in info["cells"]:
                    d.rectangle((cell_x(c) * S, (cell_y(r) + MTOP) * S, (cell_x(c) + 16) * S - 1, (cell_y(r) + 16 + MTOP) * S - 1), outline=(255, 80, 80, 255))
                    d.text((cell_x(c) * S + 3, (cell_y(r) + MTOP) * S + 2), isl[:3], fill=(255, 255, 0, 255))
        prev.save("/tmp/map_preview_%s.png" % mode)
    print("map glyphs", len(glyphs), {k: v["cells"] for k, v in islands.items()})


if __name__ == "__main__":
    main()
