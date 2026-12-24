#!/usr/bin/env python3
"""2026-12-24 서재의 큰 책 (quest.BookScene — 사용자 "직업 선택은 해당 사진처럼 하고 싶음" · 카드 "좌·우클릭 넘김 · Shift 고름" ·
"Claude가 직업마다 그림", 캐릭터 고르기도 같은 책 — "직업 선택과 같게") 의 쪽 그림 · 모델.

쪽 그림 (256 × 352 — 양피지 · 잉크 · 금박):
- job_<직업>_art   왼쪽: 직업 그림 (직업 색 메달 · 무기 · 직업 무늬 · 이름 띠)
- job_<직업>_info  오른쪽: 이름 · 역할 · 한 줄 · 스킬 다섯 (아이콘 + 이름) · 특성
- intro_l · intro_r  직업의 서 첫 쪽 (제목 · 일곱 보석) · 누르는 법 (마우스 · Shift · F 그림)
- char_info        캐릭터 책 오른쪽 바탕 (글은 게임이 위에 띄움)
- char_empty · char_lock · char_novice   빈 칸 · 잠긴 칸 · 직업 없는 캐릭터
- cover_job · cover_char   가죽 겉장 (닫힌 책 — 오른쪽에 놓임)
- seal             고를 때 찍는 붉은 밀랍 도장 (64 × 64)

모델: 쪽은 누운 판 하나 (윗면만 — 뒷면은 안 보임). 등 (책등) 이 모델 가운데 (8, 8, 8) 의 z 줄:
왼쪽 쪽은 x −8 ~ 8, 오른쪽 쪽은 x 8 ~ 24 (모델 1칸 = 크기 1 에서 1/16 칸 — 쪽 너비 16 = 한 칸, 높이 22).
넘기는 장은 앞 (오른쪽 쪽) 과 뒤 (다음 왼쪽 쪽) 두 판을 같이 등 축 (z) 으로 돌림 — 판마다 한 면이라 뒤집힌 쪽은 보이지 않음.
넘기는 장은 놓인 쪽보다 살짝 위 (sheet_ 모델 — 같은 판에서 깜빡이지 않게).

python3 tools/book_assets.py [/tmp/galmuri/package/dist]
"""
import json
import math
import os
import random
import sys

import cairocffi as cairo
from PIL import Image, ImageDraw, ImageFont, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg")
TEX = os.path.join(ASSETS, "textures", "item", "theater", "book")
MODELS = os.path.join(ASSETS, "models", "item", "theater", "book")
ITEMS = os.path.join(ASSETS, "items", "theater", "book")
SKILL_ICONS = os.path.join(ROOT, "src", "main", "resources", "assets", "mmorpg", "textures", "gui", "sprites", "job_skill")
JOBS_JSON = os.path.join(ROOT, "core", "src", "main", "resources", "mmorpg", "jobs.json")
FONT_DIR = sys.argv[1] if len(sys.argv) > 1 and not sys.argv[1].startswith("-") else "/tmp/galmuri/package/dist"
PREVIEW = "--preview" in sys.argv

W, H = 256, 352
JOBS = ["swordsman", "warrior", "mage", "archer", "assassin", "priest", "guardian"]

PAPER = (233, 218, 182)
PAPER_DK = (205, 184, 140)
INK = (58, 38, 24)
INK_SOFT = (102, 76, 52)
GOLD = (196, 146, 52)
GOLD_HI = (240, 206, 120)
GOLD_DK = (128, 88, 30)


def font(bold=False):
    return ImageFont.truetype(os.path.join(FONT_DIR, "Galmuri11-Bold.ttf" if bold else "Galmuri11.ttf"), 12)


def rgb(c):
    return tuple(int(round(v * 255)) for v in c)


def mix(a, b, k):
    return tuple(int(round(a[i] + (b[i] - a[i]) * k)) for i in range(3))


def jobs():
    d = json.load(open(JOBS_JSON, encoding="utf-8"))
    d = d.get("jobs", d)
    return {k: d[k] for k in JOBS}


# ------------------------------------------------------------------ 바탕

def surface(w=W, h=H):
    s = cairo.ImageSurface(cairo.FORMAT_ARGB32, w, h)
    return s, cairo.Context(s)


def to_pil(s):
    """cairo (BGRA 미리 곱한 알파) → PIL RGBA"""
    w, h = s.get_width(), s.get_height()
    buf = bytes(s.get_data())
    im = Image.frombuffer("RGBA", (w, h), buf, "raw", "BGRA", 0, 1).copy()
    # 미리 곱한 알파 되돌림
    px = im.load()
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            if 0 < a < 255:
                px[x, y] = (min(255, r * 255 // a), min(255, g * 255 // a), min(255, b * 255 // a), a)
    return im


def from_pil(im):
    """PIL RGBA → cairo 바탕 (미리 곱한 알파)"""
    im = im.convert("RGBA")
    w, h = im.size
    px = im.load()
    out = Image.new("RGBA", (w, h))
    po = out.load()
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            po[x, y] = (b * a // 255, g * a // 255, r * a // 255, a)
    data = bytearray(out.tobytes())
    s = cairo.ImageSurface.create_for_data(data, cairo.FORMAT_ARGB32, w, h)
    return s, data


def parchment(side, seed=1):
    """양피지: 고른 바탕 · 섬유 얼룩 · 바깥 가장자리 어둡게 · 책등 쪽 그늘 (side 'l' = 오른쪽 가장자리가 책등)"""
    rnd = random.Random(seed)
    im = Image.new("RGB", (W, H), PAPER)
    px = im.load()
    # 얼룩 (낮은 주파수) — 몇 개의 큰 둥근 얼룩을 흐리게
    blot = Image.new("L", (W // 4, H // 4), 128)
    bd = ImageDraw.Draw(blot)
    for _ in range(40):
        x, y = rnd.randrange(W // 4), rnd.randrange(H // 4)
        r = rnd.randrange(3, 14)
        v = rnd.randrange(100, 156)
        bd.ellipse((x - r, y - r, x + r, y + r), fill=v)
    blot = blot.filter(ImageFilter.GaussianBlur(5)).resize((W, H), Image.BILINEAR)
    bp = blot.load()
    for y in range(H):
        for x in range(W):
            n = (bp[x, y] - 128) / 128.0  # -1 ~ 1
            fib = rnd.uniform(-1, 1)
            k = 0.10 * n + 0.035 * fib
            # 가장자리 (바깥 세 변) · 책등 그늘
            ex = x / (W - 1)
            if side == "l":
                edge_out = min(ex, y / (H - 1), (H - 1 - y) / (H - 1))
                spine = 1 - ex
            else:
                edge_out = min(1 - ex, y / (H - 1), (H - 1 - y) / (H - 1))
                spine = ex
            vign = max(0.0, 0.10 - edge_out) / 0.10  # 바깥 10% 에서 어두워짐
            gut = max(0.0, 0.16 - spine) / 0.16  # 책등 16%
            c = mix(PAPER, PAPER_DK, min(1.0, max(0.0, 0.5 + k * 3)) * 0.45)
            c = mix(c, (150, 120, 80), vign * 0.45)
            c = mix(c, (120, 92, 60), gut * gut * 0.55)
            px[x, y] = c
    return im.convert("RGBA")


def border(im, side, col=INK_SOFT):
    """두 겹 가는 테 · 모서리 금빛 꽃무늬 (안쪽 여백 12)"""
    s, data = from_pil(im)
    c = cairo.Context(s)
    m = 12.5
    x0, y0, x1, y1 = m, m, W - m, H - m
    c.set_source_rgba(*[v / 255 for v in col], 0.85)
    c.set_line_width(1.0)
    c.rectangle(x0, y0, x1 - x0, y1 - y0)
    c.stroke()
    c.set_line_width(2.0)
    c.rectangle(x0 + 4, y0 + 4, x1 - x0 - 8, y1 - y0 - 8)
    c.stroke()
    for (cx, cy, sx, sy) in ((x0, y0, 1, 1), (x1, y0, -1, 1), (x0, y1, 1, -1), (x1, y1, -1, -1)):
        corner(c, cx + 4 * sx, cy + 4 * sy, sx, sy)
    s.flush()
    return to_pil(s)


def corner(c, x, y, sx, sy):
    """모서리 꽃무늬 (금박): 사분원 덩굴 둘 · 마름모"""
    c.save()
    c.translate(x, y)
    c.scale(sx, sy)
    gold(c, 0, 0, 22, 22)
    c.set_line_width(1.6)
    c.move_to(2, 18)
    c.curve_to(2, 8, 8, 2, 18, 2)
    c.stroke()
    c.set_line_width(1.1)
    c.move_to(6, 22)
    c.curve_to(6, 13, 13, 6, 22, 6)
    c.stroke()
    c.move_to(0, 0)
    c.line_to(5, 0)
    c.line_to(0, 5)
    c.close_path()
    c.fill()
    c.arc(10, 10, 2.2, 0, math.tau)
    c.fill()
    c.restore()


def gold(c, x0, y0, x1, y1):
    g = cairo.LinearGradient(x0, y0, x1, y1)
    g.add_color_stop_rgb(0, *[v / 255 for v in GOLD_HI])
    g.add_color_stop_rgb(0.5, *[v / 255 for v in GOLD])
    g.add_color_stop_rgb(1, *[v / 255 for v in GOLD_DK])
    c.set_source(g)


# ------------------------------------------------------------------ 글

def text_layer(lines):
    """글 줄들 (도트 글꼴 — 크기 1 = 12 칸 그대로 · 2 = 1배로 그려 2배로 키움, 또렷하게): lines = [(글, x, y, 색, 굵게, 크기, 가운데?)]"""
    one = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    two = Image.new("RGBA", (W // 2, H // 2), (0, 0, 0, 0))
    for (t, x, y, col, bold, size, center) in lines:
        f = font(bold)
        canvas, k = (one, 1) if size == 1 else (two, 2)
        d = ImageDraw.Draw(canvas)
        d.fontmode = "1"
        tw = d.textlength(t, font=f)
        xx = (x / k - tw / 2) if center else x / k
        d.text((round(xx), round(y / k)), t, font=f, fill=col + (255,) if len(col) == 3 else col)
    out = two.resize((W, H), Image.NEAREST)
    out.alpha_composite(one)
    return out


def text_width(t, bold=False, size=1):
    d = ImageDraw.Draw(Image.new("RGBA", (4, 4)))
    return d.textlength(t, font=font(bold)) * size


def wrap(t, width_px, bold=False):
    """width_px 안에 들어가게 낱말로 나눔"""
    out, cur = [], ""
    for word in t.split(" "):
        nxt = (cur + " " + word).strip()
        if text_width(nxt, bold) <= width_px or not cur:
            cur = nxt
        else:
            out.append(cur)
            cur = word
    if cur:
        out.append(cur)
    return out


def shifted(im, dx, dy):
    out = Image.new("RGBA", im.size, (0, 0, 0, 0))
    out.alpha_composite(im.crop((max(0, -dx), max(0, -dy), im.size[0] - max(0, dx), im.size[1] - max(0, dy))), (max(0, dx), max(0, dy)))
    return out


def outlined(lines, outline=(40, 24, 12)):
    """글 + 바깥 테 (크기 1 은 1칸 · 2 는 2칸)"""
    out = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    for size in (1, 2):
        part = [ln for ln in lines if ln[5] == size]
        if not part:
            continue
        sh = text_layer([(t, x, y, outline, b, s, c) for (t, x, y, col, b, s, c) in part])
        for dx in (-size, 0, size):
            for dy in (-size, 0, size):
                if dx or dy:
                    out.alpha_composite(shifted(sh, dx, dy))
        out.alpha_composite(text_layer(part))
    return out


# ------------------------------------------------------------------ 저장 · 모델

def save_tex(name, im):
    os.makedirs(TEX, exist_ok=True)
    im.save(os.path.join(TEX, name + ".png"))


def page_model(name, tex, side, lift=0.0):
    """누운 쪽 (윗면만): side 'l' = x −8 ~ 8 · 'r' = x 8 ~ 24, z −3 ~ 19 (높이 22), y 8 (+lift)"""
    x0, x1 = (-8, 8) if side == "l" else (8, 24)
    y = 8 + lift
    model = {
        "textures": {"t": "rpg:item/theater/book/" + tex, "particle": "rpg:item/theater/book/" + tex},
        "gui_light": "front",
        "elements": [{
            "from": [x0, round(y - 0.02, 3), -3],
            "to": [x1, round(y + 0.02, 3), 19],
            "shade": False,
            "faces": {"up": {"uv": [0, 0, 16, 16], "texture": "#t"}},
        }],
    }
    write_model(name, model)


def flat_model(name, tex, size):
    """세운 작은 판 (앞 · 뒤 같은 그림 — 도장 등): size = 모델 칸"""
    h = size / 2
    face = {"uv": [0, 0, 16, 16], "texture": "#t"}
    model = {
        "textures": {"t": "rpg:item/theater/book/" + tex, "particle": "rpg:item/theater/book/" + tex},
        "gui_light": "front",
        "elements": [{
            "from": [8 - h, 8 - h, 7.98],
            "to": [8 + h, 8 + h, 8.02],
            "shade": False,
            "faces": {"north": dict(face), "south": dict(face)},
        }],
    }
    write_model(name, model)


def write_model(name, model):
    os.makedirs(MODELS, exist_ok=True)
    with open(os.path.join(MODELS, name + ".json"), "w", encoding="utf-8") as f:
        json.dump(model, f, ensure_ascii=False, indent=2)
        f.write("\n")
    os.makedirs(ITEMS, exist_ok=True)
    with open(os.path.join(ITEMS, name + ".json"), "w", encoding="utf-8") as f:
        json.dump({"model": {"type": "minecraft:model", "model": "rpg:item/theater/book/" + name}}, f, ensure_ascii=False, indent=2)
        f.write("\n")


def page(name, im, side):
    """쪽 그림 하나: 그림 · 놓인 모델 (<이름>) · 넘기는 장 모델 (sheet_<이름> — 살짝 위)"""
    save_tex(name, im)
    page_model(name, name, side)
    page_model("sheet_" + name, name, side, lift=0.05)


# ------------------------------------------------------------------ 그림 도움 (cairo)

def src(c, col, a=1.0):
    if len(col) == 4:
        c.set_source_rgba(col[0] / 255, col[1] / 255, col[2] / 255, col[3] / 255 * a)
    else:
        c.set_source_rgba(col[0] / 255, col[1] / 255, col[2] / 255, a)


def radial(c, cx, cy, r0, r1, stops):
    g = cairo.RadialGradient(cx, cy, r0, cx, cy, r1)
    for k, col, a in stops:
        g.add_color_stop_rgba(k, col[0] / 255, col[1] / 255, col[2] / 255, a)
    c.set_source(g)


def linear(c, x0, y0, x1, y1, stops):
    g = cairo.LinearGradient(x0, y0, x1, y1)
    for k, col, a in stops:
        g.add_color_stop_rgba(k, col[0] / 255, col[1] / 255, col[2] / 255, a)
    c.set_source(g)


def star4(c, x, y, r, col, a=1.0, thin=0.22):
    """반짝이 (네 갈래 별)"""
    c.save()
    c.translate(x, y)
    c.move_to(0, -r)
    for k in range(4):
        ang = math.pi / 2 * k
        nx, ny = math.cos(ang - math.pi / 2), math.sin(ang - math.pi / 2)
        mx, my = math.cos(ang - math.pi / 4), math.sin(ang - math.pi / 4)
        c.line_to(mx * r * thin, my * r * thin)
        nx2, ny2 = math.cos(ang), math.sin(ang)
        c.line_to(nx2 * r, ny2 * r)
    c.close_path()
    src(c, col, a)
    c.fill()
    c.restore()


def crescent(c, cx, cy, r, a0, a1, thick, col, alpha=1.0):
    """초승달 베기 (끝이 가늘어지는 호): 반지름 r 의 바깥 호 · 안쪽으로 thick 만큼 옮긴 같은 반지름의 호"""
    mid = (a0 + a1) / 2
    ox, oy = -math.cos(mid) * thick, -math.sin(mid) * thick
    c.new_path()
    c.arc(cx, cy, r, a0, a1)
    c.arc_negative(cx + ox, cy + oy, r, a1, a0)
    c.close_path()
    src(c, col, alpha)
    c.fill()


def outline_fill(c, fill_fn, line=(26, 16, 10), w=2.2):
    """모양 경로를 두 번: 테 (굵게) → 채움"""
    c.save()
    c.set_line_join(cairo.LINE_JOIN_ROUND)
    fill_fn(c)
    src(c, line)
    c.set_line_width(w)
    c.stroke_preserve()
    c.restore()


def metal(c, x0, y0, x1, y1, base=(200, 208, 222)):
    """금속 날: 가운데 밝은 줄이 있는 가로 그라데이션"""
    dk = mix(base, (40, 46, 60), 0.55)
    hi = mix(base, (255, 255, 255), 0.75)
    linear(c, x0, y0, x1, y1, [(0, dk, 1), (0.42, base, 1), (0.5, hi, 1), (0.58, base, 1), (1, dk, 1)])


def gold_src(c, x0, y0, x1, y1):
    linear(c, x0, y0, x1, y1, [(0, GOLD_DK, 1), (0.35, GOLD, 1), (0.5, GOLD_HI, 1), (0.65, GOLD, 1), (1, GOLD_DK, 1)])


def gem(c, x, y, r, col):
    light = mix(col, (255, 255, 255), 0.6)
    dark = mix(col, (0, 0, 0), 0.5)
    c.new_path()
    c.arc(x, y, r, 0, math.tau)
    radial(c, x - r * 0.35, y - r * 0.35, r * 0.1, r * 1.1, [(0, light, 1), (0.5, col, 1), (1, dark, 1)])
    c.fill_preserve()
    src(c, (26, 16, 10))
    c.set_line_width(1.4)
    c.stroke()
    c.arc(x - r * 0.35, y - r * 0.4, r * 0.28, 0, math.tau)
    src(c, (255, 255, 255), 0.85)
    c.fill()


# ------------------------------------------------------------------ 무기

def blade_path(c, L, w, tip):
    """곧은 날 (가운데 축 x, 손잡이 쪽 0 → 끝 L): 너비 w, 끝 tip 만큼 뾰족"""
    c.new_path()
    c.move_to(0, -w / 2)
    c.line_to(L - tip, -w / 2)
    c.line_to(L, 0)
    c.line_to(L - tip, w / 2)
    c.line_to(0, w / 2)
    c.close_path()


def weapon_sword(c, col, light):
    """긴 검: 몸 축 (−90 ~ 110), 날 · 홈 · 금빛 코등이 · 가죽 손잡이 · 보석 머리"""
    L = 118
    # 날
    blade_path(c, L, 18, 22)
    c.save()
    c.set_line_join(cairo.LINE_JOIN_ROUND)
    src(c, (22, 18, 26))
    c.set_line_width(3.2)
    c.stroke_preserve()
    metal(c, 0, -9, 0, 9, base=mix((214, 222, 236), light, 0.25))
    c.fill()
    c.restore()
    # 홈 (가운데 어두운 줄 · 빛)
    c.new_path()
    c.move_to(6, 0)
    c.line_to(L - 30, 0)
    src(c, mix(col, (30, 40, 70), 0.5), 0.85)
    c.set_line_width(3)
    c.stroke()
    c.move_to(6, -1.2)
    c.line_to(L - 32, -1.2)
    src(c, (255, 255, 255), 0.7)
    c.set_line_width(1)
    c.stroke()
    # 날 위 빛 (직업 색)
    for k in range(3):
        star4(c, 30 + k * 28, -2, 4 - k, light, 0.9)
    # 코등이
    c.new_path()
    c.move_to(-4, -26)
    c.curve_to(2, -22, 2, -14, 0, -10)
    c.line_to(0, 10)
    c.curve_to(2, 14, 2, 22, -4, 26)
    c.line_to(-10, 24)
    c.curve_to(-6, 18, -6, 12, -8, 8)
    c.line_to(-8, -8)
    c.curve_to(-6, -12, -6, -18, -10, -24)
    c.close_path()
    c.save()
    src(c, (26, 16, 10))
    c.set_line_width(2.4)
    c.stroke_preserve()
    gold_src(c, -10, -26, -10, 26)
    c.fill()
    c.restore()
    gem(c, -4, 0, 4.2, col)
    # 손잡이 (감은 가죽)
    c.new_path()
    c.rectangle(-40, -5, 32, 10)
    c.save()
    src(c, (26, 16, 10))
    c.set_line_width(2.4)
    c.stroke_preserve()
    linear(c, 0, -5, 0, 5, [(0, (70, 40, 26), 1), (0.5, (120, 74, 44), 1), (1, (52, 30, 18), 1)])
    c.fill()
    c.restore()
    for k in range(6):
        x = -38 + k * 5.4
        c.move_to(x, -5)
        c.line_to(x + 4, 5)
    src(c, (40, 22, 12), 0.9)
    c.set_line_width(1.3)
    c.stroke()
    # 머리
    c.new_path()
    c.arc(-46, 0, 8, 0, math.tau)
    c.save()
    src(c, (26, 16, 10))
    c.set_line_width(2.4)
    c.stroke_preserve()
    gold_src(c, -54, -8, -38, 8)
    c.fill()
    c.restore()
    gem(c, -46, 0, 4.4, col)


def weapon_axe(c, col, light):
    """전투 도끼: 긴 자루 · 큰 반달 날 (위) · 뒤 가시 · 금빛 띠"""
    # 자루
    c.new_path()
    c.rectangle(-62, -5, 150, 10)
    c.save()
    src(c, (26, 16, 10))
    c.set_line_width(2.6)
    c.stroke_preserve()
    linear(c, 0, -5, 0, 5, [(0, (66, 40, 22), 1), (0.5, (128, 84, 46), 1), (1, (50, 28, 14), 1)])
    c.fill()
    c.restore()
    for x in (-50, -18, 40):
        c.new_path()
        c.rectangle(x, -6.5, 6, 13)
        c.save()
        src(c, (26, 16, 10))
        c.set_line_width(1.6)
        c.stroke_preserve()
        gold_src(c, x, -6, x, 6)
        c.fill()
        c.restore()
    # 날 (자루 끝 쪽 76 ~ 84 에 물림 — 위 (−y) 로 큰 반달)
    c.new_path()
    c.move_to(62, -6)
    c.curve_to(60, -24, 52, -40, 40, -52)
    c.curve_to(64, -58, 98, -46, 108, -20)
    c.curve_to(112, -8, 110, 8, 104, 20)
    c.curve_to(96, 40, 70, 50, 46, 46)
    c.curve_to(56, 34, 62, 20, 62, 6)
    c.close_path()
    c.save()
    c.set_line_join(cairo.LINE_JOIN_ROUND)
    src(c, (22, 16, 18))
    c.set_line_width(3.2)
    c.stroke_preserve()
    radial(c, 70, 0, 6, 52, [(0, (120, 124, 136), 1), (0.62, (188, 194, 208), 1), (0.8, (236, 240, 248), 1), (1, (150, 154, 168), 1)])
    c.fill()
    c.restore()
    # 날 끝 빛 (직업 색 — 달아오름)
    c.new_path()
    c.move_to(41, -51)
    c.curve_to(64, -57, 98, -45, 107, -20)
    c.curve_to(111, -8, 109, 8, 103, 20)
    c.curve_to(95, 40, 70, 49, 47, 45)
    src(c, light, 0.9)
    c.set_line_width(2.4)
    c.stroke()
    # 뒤 가시
    c.new_path()
    c.move_to(80, 6)
    c.line_to(80, -6)
    c.line_to(62, -2)
    c.close_path()
    c.move_to(80, -2)
    c.line_to(80, 2)
    c.line_to(96, 0)
    # 자루 끝 금빛 머리
    c.new_path()
    c.move_to(88, -7)
    c.line_to(100, 0)
    c.line_to(88, 7)
    c.close_path()
    c.save()
    src(c, (26, 16, 10))
    c.set_line_width(2)
    c.stroke_preserve()
    gold_src(c, 88, -7, 88, 7)
    c.fill()
    c.restore()
    gem(c, 72, 0, 5, col)
    c.new_path()
    c.arc(-66, 0, 7, 0, math.tau)
    c.save()
    src(c, (26, 16, 10))
    c.set_line_width(2)
    c.stroke_preserve()
    gold_src(c, -72, -7, -60, 7)
    c.fill()
    c.restore()


def weapon_wand(c, col, light):
    """마법 지팡이: 가는 자루 · 금빛 갈퀴가 감싼 빛나는 구슬 · 별"""
    c.new_path()
    c.move_to(-70, -3)
    c.line_to(70, -4)
    c.line_to(70, 4)
    c.line_to(-70, 3)
    c.close_path()
    c.save()
    src(c, (26, 16, 10))
    c.set_line_width(2.4)
    c.stroke_preserve()
    linear(c, 0, -4, 0, 4, [(0, (48, 30, 60), 1), (0.5, (104, 70, 120), 1), (1, (36, 22, 44), 1)])
    c.fill()
    c.restore()
    # 감은 금줄
    for k in range(7):
        x = -60 + k * 16
        c.move_to(x, -4)
        c.line_to(x + 7, 4)
    gold_src(c, -70, -4, -70, 4)
    c.set_line_width(2)
    c.stroke()
    # 머리 갈퀴
    for s in (-1, 1):
        c.new_path()
        c.move_to(66, 3 * s)
        c.curve_to(80, 18 * s, 98, 20 * s, 104, 6 * s)
        c.save()
        src(c, (26, 16, 10))
        c.set_line_width(5.5)
        c.stroke_preserve()
        gold_src(c, 66, -20, 66, 20)
        c.set_line_width(3)
        c.stroke()
        c.restore()
    # 구슬 빛무리 · 구슬
    c.new_path()
    c.arc(92, 0, 30, 0, math.tau)
    radial(c, 92, 0, 2, 30, [(0, light, 0.85), (0.45, col, 0.4), (1, col, 0)])
    c.fill()
    gem(c, 92, 0, 11, col)
    star4(c, 92, 0, 26, (255, 255, 255), 0.9, thin=0.12)
    star4(c, 92, 0, 14, light, 1.0, thin=0.18)
    # 아래 끝
    c.new_path()
    c.move_to(-70, -3.5)
    c.line_to(-80, 0)
    c.line_to(-70, 3.5)
    c.close_path()
    src(c, (26, 16, 10))
    c.set_line_width(2)
    c.stroke_preserve()
    gold_src(c, -80, -4, -80, 4)
    c.fill()


def weapon_bow(c, col, light):
    """되굽은 활 (축 = 활 몸 — 위아래로 휨) · 시위 · 걸린 빛의 화살"""
    # 활 몸: 위 (−x) ~ 아래 (+x) 로 긴 곡선 — 이 함수의 축은 활 몸이 x 축을 따라 놓임
    def limb(sign):
        c.new_path()
        c.move_to(0, 0)
        c.curve_to(30 * sign, -28, 64 * sign, -30, 86 * sign, -12)
        c.curve_to(92 * sign, -8, 96 * sign, -12, 98 * sign, -18)
    for s in (-1, 1):
        limb(s)
        c.save()
        src(c, (26, 16, 10))
        c.set_line_width(9)
        c.stroke_preserve()
        linear(c, 0, -30, 0, 0, [(0, (150, 92, 50), 1), (0.6, (96, 56, 30), 1), (1, (60, 34, 18), 1)])
        c.set_line_width(5.5)
        c.stroke()
        c.restore()
        limb(s)
        gold_src(c, 0, -30, 0, 0)
        c.set_line_width(1.6)
        c.stroke()
    # 손잡이
    c.new_path()
    c.rectangle(-9, -6, 18, 12)
    src(c, (26, 16, 10))
    c.set_line_width(2)
    c.stroke_preserve()
    linear(c, 0, -6, 0, 6, [(0, (60, 30, 20), 1), (0.5, (110, 60, 36), 1), (1, (50, 26, 16), 1)])
    c.fill()
    # 시위 (당김 — 화살 깃 쪽으로)
    c.new_path()
    c.move_to(-97, -17)
    c.line_to(0, 34)
    c.line_to(97, -17)
    src(c, (240, 240, 250), 0.95)
    c.set_line_width(1.4)
    c.stroke()
    # 빛의 화살 (축과 직각 — 위로 날아감: −y)
    c.new_path()
    c.move_to(0, 36)
    c.line_to(0, -92)
    src(c, light, 0.55)
    c.set_line_width(7)
    c.stroke()
    c.move_to(0, 36)
    c.line_to(0, -92)
    src(c, (255, 255, 255), 0.95)
    c.set_line_width(2.4)
    c.stroke()
    # 촉
    c.new_path()
    c.move_to(0, -108)
    c.line_to(-8, -88)
    c.line_to(0, -92)
    c.line_to(8, -88)
    c.close_path()
    src(c, (26, 16, 10))
    c.set_line_width(1.8)
    c.stroke_preserve()
    linear(c, -8, 0, 8, 0, [(0, col, 1), (0.5, (255, 255, 255), 1), (1, col, 1)])
    c.fill()
    # 깃
    for s in (-1, 1):
        c.new_path()
        c.move_to(0, 30)
        c.line_to(9 * s, 40)
        c.line_to(9 * s, 26)
        c.line_to(0, 18)
        c.close_path()
        src(c, col, 0.95)
        c.fill()
    star4(c, 0, -100, 16, (255, 255, 255), 0.9, thin=0.14)


def dagger(c, col, light, flip=1):
    """휜 단검 하나 (축 x: 손잡이 0 → 끝 70)"""
    c.new_path()
    c.move_to(0, -6 * flip)
    c.curve_to(26, -9 * flip, 52, -6 * flip, 72, 6 * flip)
    c.curve_to(52, 2 * flip, 28, 6 * flip, 0, 6 * flip)
    c.close_path()
    c.save()
    c.set_line_join(cairo.LINE_JOIN_ROUND)
    src(c, (22, 16, 24))
    c.set_line_width(2.8)
    c.stroke_preserve()
    linear(c, 0, -8, 0, 8, [(0, (70, 64, 90), 1), (0.45, (190, 186, 214), 1), (0.55, (236, 232, 250), 1), (1, (96, 84, 120), 1)])
    c.fill()
    c.restore()
    c.new_path()
    c.move_to(4, -2 * flip)
    c.curve_to(26, -4 * flip, 48, -2 * flip, 64, 4 * flip)
    src(c, light, 0.9)
    c.set_line_width(1.4)
    c.stroke()
    # 코등이 · 손잡이
    c.new_path()
    c.rectangle(-4, -12, 6, 24)
    src(c, (26, 16, 10))
    c.set_line_width(2)
    c.stroke_preserve()
    gold_src(c, -4, -12, -4, 12)
    c.fill()
    c.new_path()
    c.rectangle(-28, -4, 24, 8)
    src(c, (26, 16, 10))
    c.set_line_width(2)
    c.stroke_preserve()
    linear(c, 0, -4, 0, 4, [(0, (40, 20, 44), 1), (0.5, (86, 46, 96), 1), (1, (30, 14, 34), 1)])
    c.fill()
    gem(c, -32, 0, 4.2, col)


def weapon_daggers(c, col, light):
    c.save()
    c.rotate(-0.55)
    c.translate(-14, 0)
    dagger(c, col, light, 1)
    c.restore()
    c.save()
    c.rotate(0.55)
    c.translate(-14, 0)
    dagger(c, col, light, -1)
    c.restore()


def weapon_scepter(c, col, light):
    """사제의 홀: 자루 · 금빛 날개 고리 · 고리 안의 종 · 보석"""
    c.new_path()
    c.rectangle(-72, -4.5, 130, 9)
    src(c, (26, 16, 10))
    c.set_line_width(2.4)
    c.stroke_preserve()
    linear(c, 0, -4.5, 0, 4.5, [(0, (230, 222, 200), 1), (0.5, (250, 246, 232), 1), (1, (190, 180, 160), 1)])
    c.fill()
    for x in (-60, -10, 40):
        c.new_path()
        c.rectangle(x, -6, 7, 12)
        src(c, (26, 16, 10))
        c.set_line_width(1.6)
        c.stroke_preserve()
        gold_src(c, x, -6, x, 6)
        c.fill()
    # 고리 (빛)
    c.new_path()
    c.arc(84, 0, 34, 0, math.tau)
    radial(c, 84, 0, 4, 36, [(0, light, 0.9), (0.6, light, 0.25), (1, light, 0)])
    c.fill()
    c.new_path()
    c.arc(84, 0, 26, 0, math.tau)
    src(c, (26, 16, 10))
    c.set_line_width(7)
    c.stroke_preserve()
    gold_src(c, 58, -26, 110, 26)
    c.set_line_width(4)
    c.stroke()
    # 날개 (고리 양옆)
    for s in (-1, 1):
        c.new_path()
        c.move_to(70, 22 * s)
        c.curve_to(64, 40 * s, 44, 50 * s, 30, 44 * s)
        c.curve_to(42, 40 * s, 50, 34 * s, 54, 26 * s)
        c.curve_to(40, 32 * s, 32, 30 * s, 26, 24 * s)
        c.curve_to(40, 22 * s, 52, 18 * s, 60, 12 * s)
        c.close_path()
        src(c, (26, 16, 10))
        c.set_line_width(2)
        c.stroke_preserve()
        linear(c, 30, 0, 70, 0, [(0, (255, 255, 255), 1), (1, (226, 220, 200), 1)])
        c.fill()
    # 종
    c.new_path()
    c.move_to(84 - 4, -14)
    c.curve_to(84 - 12, -12, 84 - 12, 6, 84 - 16, 12)
    c.line_to(84 + 16, 12)
    c.curve_to(84 + 12, 6, 84 + 12, -12, 84 + 4, -14)
    c.close_path()
    c.save()
    c.translate(84, 0)
    c.rotate(math.pi / 2)
    c.translate(-84, 0)
    src(c, (26, 16, 10))
    c.set_line_width(2)
    c.stroke_preserve()
    gold_src(c, 70, -14, 98, 14)
    c.fill()
    c.restore()
    gem(c, 58, 0, 6, col)
    star4(c, 84, 0, 20, (255, 255, 255), 0.85, thin=0.14)


def weapon_shield(c, col, light):
    """수호 방패 (앞에서 — 위아래 축이 y): 연 꼴 · 금빛 테 · 가운데 직업 색 문장 · 못"""
    c.new_path()
    c.move_to(0, -70)
    c.curve_to(30, -62, 52, -66, 62, -70)
    c.curve_to(66, -20, 56, 30, 0, 76)
    c.curve_to(-56, 30, -66, -20, -62, -70)
    c.curve_to(-52, -66, -30, -62, 0, -70)
    c.close_path()
    c.save()
    c.set_line_join(cairo.LINE_JOIN_ROUND)
    src(c, (22, 18, 26))
    c.set_line_width(4)
    c.stroke_preserve()
    gold_src(c, -62, -70, 62, 76)
    c.fill()
    c.restore()
    # 안쪽 판
    c.save()
    c.translate(0, 2)
    c.scale(0.82, 0.82)
    c.new_path()
    c.move_to(0, -70)
    c.curve_to(30, -62, 52, -66, 62, -70)
    c.curve_to(66, -20, 56, 30, 0, 76)
    c.curve_to(-56, 30, -66, -20, -62, -70)
    c.curve_to(-52, -66, -30, -62, 0, -70)
    c.close_path()
    c.restore()
    linear(c, -50, -60, 50, 60, [(0, mix(col, (255, 255, 255), 0.25), 1), (0.5, col, 1), (1, mix(col, (0, 0, 0), 0.45), 1)])
    c.fill_preserve()
    src(c, (26, 16, 10))
    c.set_line_width(1.6)
    c.stroke()
    # 십자 띠
    c.new_path()
    c.rectangle(-7, -52, 14, 104)
    c.rectangle(-44, -26, 88, 14)
    src(c, (26, 16, 10))
    c.set_line_width(1.8)
    c.stroke_preserve()
    gold_src(c, -44, -26, 44, 26)
    c.fill()
    gem(c, 0, -19, 9, light)
    for (x, y) in ((-46, -56), (46, -56), (-40, 14), (40, 14), (0, 54)):
        c.new_path()
        c.arc(x, y, 2.6, 0, math.tau)
        src(c, GOLD_HI)
        c.fill()
    star4(c, -34, -42, 10, (255, 255, 255), 0.9)


# ------------------------------------------------------------------ 직업 무늬 (메달 안 — 무기 뒤)

def motif_swordsman(c, cx, cy, col, light, rnd):
    # 달빛 원 (문라이트 서클) · 세 갈래 초승달 베기 (트리니티 엣지)
    c.new_path()
    c.arc(cx, cy, 62, 0, math.tau)
    src(c, light, 0.35)
    c.set_line_width(1.5)
    c.stroke()
    for k, (r, a0, a1, th) in enumerate(((70, -2.6, -0.3, 13), (56, 0.5, 2.6, 10), (44, -1.9, 0.4, 8))):
        crescent(c, cx, cy, r, a0, a1, th, light, 0.75 - k * 0.12)
        crescent(c, cx, cy, r - 2, a0 + 0.15, a1 - 0.15, th * 0.45, (255, 255, 255), 0.6)


def motif_warrior(c, cx, cy, col, light, rnd):
    # 아래에서 솟는 불길 · 불티
    for k in range(9):
        x = cx - 64 + k * 16 + rnd.uniform(-4, 4)
        h = rnd.uniform(60, 110)
        w = rnd.uniform(12, 20)
        c.new_path()
        c.move_to(x - w, cy + 80)
        c.curve_to(x - w, cy + 80 - h * 0.5, x + w * 0.6, cy + 80 - h * 0.6, x + rnd.uniform(-6, 6), cy + 80 - h)
        c.curve_to(x + w * 0.2, cy + 80 - h * 0.55, x + w, cy + 80 - h * 0.4, x + w, cy + 80)
        c.close_path()
        linear(c, 0, cy + 80, 0, cy + 80 - h, [(0, col, 0.9), (0.55, light, 0.75), (1, (255, 236, 160), 0.0)])
        c.fill()
    for _ in range(26):
        x, y = cx + rnd.uniform(-70, 70), cy + rnd.uniform(-70, 40)
        star4(c, x, y, rnd.uniform(1.5, 3.5), (255, 220, 120), rnd.uniform(0.5, 1.0), thin=0.4)


def motif_mage(c, cx, cy, col, light, rnd):
    # 금빛 마법진 (육각별 · 두 고리 · 글자 점) · 도는 구슬 셋
    c.new_path()
    c.arc(cx, cy, 66, 0, math.tau)
    src(c, light, 0.7)
    c.set_line_width(1.6)
    c.stroke()
    c.new_path()
    c.arc(cx, cy, 54, 0, math.tau)
    src(c, light, 0.5)
    c.set_line_width(1)
    c.stroke()
    for tri in (0, 1):
        c.new_path()
        for k in range(4):
            a = -math.pi / 2 + tri * math.pi / 3 + k * math.tau / 3
            x, y = cx + 54 * math.cos(a), cy + 54 * math.sin(a)
            (c.move_to if k == 0 else c.line_to)(x, y)
        src(c, light, 0.6)
        c.set_line_width(1.4)
        c.stroke()
    for k in range(24):
        a = k * math.tau / 24
        x, y = cx + 60 * math.cos(a), cy + 60 * math.sin(a)
        c.new_path()
        c.rectangle(x - 1, y - 1, 2, 2)
        src(c, light, 0.9)
        c.fill()
    for k in range(3):
        a = -0.4 + k * math.tau / 3
        x, y = cx + 74 * math.cos(a), cy + 74 * math.sin(a)
        c.new_path()
        c.arc(x, y, 12, 0, math.tau)
        radial(c, x, y, 1, 12, [(0, (255, 255, 255), 0.95), (0.4, col, 0.7), (1, col, 0)])
        c.fill()


def motif_archer(c, cx, cy, col, light, rnd):
    # 한 점으로 모이는 빛줄기 · 쏟아지는 작은 화살 (애로우 레인)
    for k in range(18):
        a = k * math.tau / 18 + 0.1
        c.new_path()
        c.move_to(cx + 20 * math.cos(a), cy + 20 * math.sin(a))
        c.line_to(cx + 90 * math.cos(a), cy + 90 * math.sin(a))
        src(c, light if k % 2 else col, 0.35)
        c.set_line_width(2 if k % 2 else 1)
        c.stroke()
    for _ in range(14):
        x, y = cx + rnd.uniform(-70, 70), cy + rnd.uniform(-70, 60)
        c.save()
        c.translate(x, y)
        c.rotate(math.pi * 0.75)
        c.new_path()
        c.move_to(-10, 0)
        c.line_to(8, 0)
        src(c, (255, 255, 255), 0.8)
        c.set_line_width(1.2)
        c.stroke()
        c.new_path()
        c.move_to(12, 0)
        c.line_to(7, -3)
        c.line_to(7, 3)
        c.close_path()
        src(c, col, 0.9)
        c.fill()
        c.restore()


def motif_assassin(c, cx, cy, col, light, rnd):
    # 개기 일식 (검은 달 · 보랏빛 테) · 연기 · 검은 장미 꽃잎
    c.new_path()
    c.arc(cx, cy - 6, 50, 0, math.tau)
    radial(c, cx, cy - 6, 40, 72, [(0, col, 0.9), (0.4, light, 0.55), (1, light, 0)])
    c.fill()
    c.new_path()
    c.arc(cx, cy - 6, 44, 0, math.tau)
    src(c, (12, 6, 18), 1)
    c.fill()
    for _ in range(9):
        x, y = cx + rnd.uniform(-70, 70), cy + rnd.uniform(10, 70)
        r = rnd.uniform(10, 22)
        c.new_path()
        c.arc(x, y, r, 0, math.tau)
        radial(c, x, y, 1, r, [(0, light, 0.45), (1, col, 0)])
        c.fill()
    for _ in range(10):
        x, y = cx + rnd.uniform(-66, 66), cy + rnd.uniform(-66, 66)
        c.save()
        c.translate(x, y)
        c.rotate(rnd.uniform(0, math.tau))
        c.new_path()
        c.move_to(0, -6)
        c.curve_to(5, -3, 5, 3, 0, 6)
        c.curve_to(-5, 3, -5, -3, 0, -6)
        src(c, mix(col, (0, 0, 0), 0.5), 0.95)
        c.fill()
        c.restore()


def motif_priest(c, cx, cy, col, light, rnd):
    # 빛살 고리 (금) · 초록 빛 방울 · 깃털
    for k in range(24):
        a = k * math.tau / 24
        r0, r1 = 40, 86 if k % 2 == 0 else 70
        c.new_path()
        c.move_to(cx + r0 * math.cos(a - 0.05), cy + r0 * math.sin(a - 0.05))
        c.line_to(cx + r1 * math.cos(a), cy + r1 * math.sin(a))
        c.line_to(cx + r0 * math.cos(a + 0.05), cy + r0 * math.sin(a + 0.05))
        c.close_path()
        src(c, col, 0.55)
        c.fill()
    c.new_path()
    c.arc(cx, cy, 40, 0, math.tau)
    radial(c, cx, cy, 4, 44, [(0, (255, 255, 240), 0.9), (1, col, 0.15)])
    c.fill()
    for _ in range(16):
        x, y = cx + rnd.uniform(-70, 70), cy + rnd.uniform(-70, 70)
        r = rnd.uniform(2, 5)
        c.new_path()
        c.arc(x, y, r, 0, math.tau)
        radial(c, x, y, 0.5, r, [(0, (255, 255, 255), 1), (1, light, 0.2)])
        c.fill()


def motif_guardian(c, cx, cy, col, light, rnd):
    # 육각 방벽 무늬 · 빛나는 테
    r = 13
    for row in range(-6, 7):
        for colm in range(-6, 7):
            x = cx + colm * r * 1.5
            y = cy + row * r * math.sqrt(3) + (colm % 2) * r * math.sqrt(3) / 2
            if math.hypot(x - cx, y - cy) > 80:
                continue
            c.new_path()
            for k in range(7):
                a = k * math.tau / 6
                (c.move_to if k == 0 else c.line_to)(x + r * math.cos(a), y + r * math.sin(a))
            src(c, light, 0.28 + 0.2 * (1 - math.hypot(x - cx, y - cy) / 80))
            c.set_line_width(1.2)
            c.stroke()
    c.new_path()
    c.arc(cx, cy, 74, 0, math.tau)
    src(c, light, 0.6)
    c.set_line_width(2.5)
    c.stroke()


MOTIF = {
    "swordsman": (motif_swordsman, weapon_sword, -0.78, (0, 6)),
    "warrior": (motif_warrior, weapon_axe, -0.82, (-4, 8)),
    "mage": (motif_mage, weapon_wand, -0.85, (-6, 10)),
    "archer": (motif_archer, weapon_bow, 0.6, (-6, 14)),
    "assassin": (motif_assassin, weapon_daggers, -1.5708, (8, 10)),
    "priest": (motif_priest, weapon_scepter, -0.85, (-8, 10)),
    "guardian": (motif_guardian, weapon_shield, 0.0, (0, 0)),
}


# ------------------------------------------------------------------ 쪽 그림

MED_C = (128, 148)
MED_R = 96


def medallion(c, col, light, motif, seed):
    """직업 색 메달: 금빛 바깥 고리 · 어두운 바탕 · 빛 · 무늬 (안쪽에 잘림)"""
    cx, cy = MED_C
    dark = mix(col, (8, 6, 14), 0.78)
    deep = mix(col, (14, 10, 20), 0.5)
    # 그림자
    c.new_path()
    c.arc(cx + 3, cy + 5, MED_R + 2, 0, math.tau)
    src(c, (60, 40, 20), 0.35)
    c.fill()
    # 금 고리
    c.new_path()
    c.arc(cx, cy, MED_R, 0, math.tau)
    src(c, (26, 16, 10))
    c.fill()
    c.new_path()
    c.arc(cx, cy, MED_R - 2, 0, math.tau)
    gold_src(c, cx - MED_R, cy - MED_R, cx + MED_R, cy + MED_R)
    c.fill()
    for k in range(48):
        a = k * math.tau / 48
        x, y = cx + (MED_R - 6) * math.cos(a), cy + (MED_R - 6) * math.sin(a)
        c.new_path()
        c.arc(x, y, 1.3 if k % 4 else 2.2, 0, math.tau)
        src(c, GOLD_DK if k % 4 else GOLD_HI)
        c.fill()
    # 안쪽 판
    c.new_path()
    c.arc(cx, cy, MED_R - 11, 0, math.tau)
    src(c, (26, 16, 10))
    c.fill()
    c.new_path()
    c.arc(cx, cy, MED_R - 12.5, 0, math.tau)
    radial(c, cx, cy - 10, 6, MED_R, [(0, mix(deep, light, 0.35), 1), (0.55, deep, 1), (1, dark, 1)])
    c.fill()
    # 무늬
    c.save()
    c.new_path()
    c.arc(cx, cy, MED_R - 12.5, 0, math.tau)
    c.clip()
    motif(c, cx, cy, col, light, random.Random(seed))
    c.restore()
    # 안쪽 고리 빛
    c.new_path()
    c.arc(cx, cy, MED_R - 16, 0, math.tau)
    src(c, light, 0.35)
    c.set_line_width(1)
    c.stroke()


def banner(c, y, col):
    """아래 이름 띠 (끝이 접힌 리본)"""
    dark = mix(col, (20, 10, 10), 0.55)
    darker = mix(col, (10, 6, 6), 0.75)
    x0, x1, h = 34, 222, 34
    for s in (-1, 1):
        ex = 128 + s * 112
        c.new_path()
        c.move_to(128 + s * 84, y + 8)
        c.line_to(ex, y + 8)
        c.line_to(ex - s * 12, y + 8 + h / 2)
        c.line_to(ex, y + 8 + h)
        c.line_to(128 + s * 84, y + 8 + h)
        c.close_path()
        src(c, (26, 16, 10))
        c.set_line_width(2)
        c.stroke_preserve()
        src(c, darker)
        c.fill()
    c.new_path()
    c.rectangle(x0, y, x1 - x0, h)
    src(c, (26, 16, 10))
    c.set_line_width(2.4)
    c.stroke_preserve()
    linear(c, 0, y, 0, y + h, [(0, mix(col, (255, 255, 255), 0.1), 1), (0.5, dark, 1), (1, darker, 1)])
    c.fill()
    c.new_path()
    c.rectangle(x0 + 3, y + 3, x1 - x0 - 6, h - 6)
    gold_src(c, x0, y, x1, y + h)
    c.set_line_width(1.2)
    c.stroke()


def job_art(jid, j, idx):
    col = rgb(j["color"][1])
    light = rgb(j["color"][0])
    # 직업 색 둘 중 밝은 쪽을 빛으로
    if sum(col) > sum(light):
        col, light = light, col
    if jid == "mage":
        col, light = rgb(j["color"][0]), rgb(j["color"][1])
    if jid == "archer":
        col, light = rgb(j["color"][0]), (255, 236, 236)
    im = border(parchment("l", seed=11 + idx), "l")
    s, data = from_pil(im)
    c = cairo.Context(s)
    motif, weapon, ang, off = MOTIF[jid]
    medallion(c, col, light, motif, 100 + idx)
    # 무기 (메달 위 — 비스듬히)
    c.save()
    c.translate(MED_C[0] + off[0], MED_C[1] + off[1])
    c.rotate(ang)
    if jid == "archer":
        c.scale(1.12, 1.12)
    weapon(c, col, light)
    c.restore()
    # 반짝이
    rnd = random.Random(7 + idx)
    for _ in range(7):
        a = rnd.uniform(0, math.tau)
        r = rnd.uniform(60, 100)
        star4(c, MED_C[0] + r * math.cos(a), MED_C[1] + r * math.sin(a), rnd.uniform(3, 7), (255, 255, 255), 0.9)
    banner(c, 268, col)
    s.flush()
    im = to_pil(s)
    name = j["name"]
    im.alpha_composite(outlined([(name, 128, 274, (250, 236, 200), True, 2, True)], outline=(30, 16, 10)))
    im.alpha_composite(text_layer([("— %d / %d —" % (idx + 1, len(JOBS)), 128, 318, INK_SOFT, False, 1, True)]))
    return im


def skill_icon(sid):
    p = os.path.join(SKILL_ICONS, sid + ".png")
    if not os.path.exists(p):
        return None
    return Image.open(p).convert("RGBA")


def clean_role(role):
    r = role.split("(")[0].strip()
    return r.replace(" · ", " · ")


def job_info(jid, j, idx):
    col = rgb(j["color"][1])
    light = rgb(j["color"][0])
    ink_col = mix(col if sum(col) < sum(light) else light, (30, 20, 20), 0.45)
    im = border(parchment("r", seed=31 + idx), "r")
    s, data = from_pil(im)
    c = cairo.Context(s)
    # 이름 밑줄 장식
    c.new_path()
    c.move_to(54, 52)
    c.line_to(202, 52)
    gold_src(c, 54, 52, 202, 52)
    c.set_line_width(1.6)
    c.stroke()
    c.new_path()
    c.move_to(128, 47)
    c.line_to(134, 52)
    c.line_to(128, 57)
    c.line_to(122, 52)
    c.close_path()
    gold_src(c, 120, 46, 136, 58)
    c.fill()
    # 역할 칩
    role = clean_role(j.get("role", ""))
    tw = text_width(role)
    c.new_path()
    rx0, rx1 = 128 - tw / 2 - 10, 128 + tw / 2 + 10
    c.rectangle(rx0, 62, rx1 - rx0, 18)
    src(c, mix(col, (40, 20, 20), 0.35))
    c.fill_preserve()
    src(c, (26, 16, 10))
    c.set_line_width(1.4)
    c.stroke()
    # 스킬 칸 (다섯 줄)
    y0 = 142
    for k in range(5):
        y = y0 + k * 34
        c.new_path()
        c.rectangle(34, y, 34, 34)
        src(c, (26, 16, 10))
        c.fill()
        c.new_path()
        c.rectangle(36, y + 2, 30, 30)
        src(c, mix(col, (20, 14, 20), 0.6))
        c.fill()
        if k < 4:
            c.new_path()
            c.move_to(76, y + 33)
            c.line_to(220, y + 33)
            src(c, INK_SOFT, 0.35)
            c.set_line_width(1)
            c.stroke()
    s.flush()
    im = to_pil(s)
    lines = [(j["name"], 128, 20, ink_col, True, 2, True), (role, 128, 65, (250, 240, 220), False, 1, True)]
    desc = wrap(j.get("line", "").split("—")[0].strip(), 184)
    for k, ln in enumerate(desc[:3]):
        lines.append((ln, 128, 88 + k * 15, INK, False, 1, True))
    im.alpha_composite(text_layer(lines))
    # 스킬 아이콘 · 이름
    lines = []
    for k, sk in enumerate(j.get("skills", [])[:5]):
        y = y0 + k * 34
        ic = skill_icon(sk["id"])
        if ic is not None:
            im.alpha_composite(ic.resize((30, 30), Image.NEAREST), (36, y + 2))
        nm = sk.get("name", "")
        ult = k == 4
        lines.append((nm, 78, y + 11, (120, 40, 20) if ult else INK, ult, 1, False))
    trait = (j.get("trait") or {}).get("name")
    if trait:
        lines.append(("특성 · " + trait, 128, 320, INK_SOFT, True, 1, True))
    im.alpha_composite(text_layer(lines))
    # 궁극기 표시 (작은 금 별)
    s2, d2 = from_pil(im)
    c2 = cairo.Context(s2)
    star4(c2, 64, y0 + 4 * 34 + 4, 6, GOLD_HI, 1.0)
    s2.flush()
    return to_pil(s2)


def mouse_pic(right):
    im = Image.new("RGBA", (12, 18), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle((0, 0, 11, 17), radius=4, fill=(30, 20, 14, 255))
    d.rounded_rectangle((1, 1, 10, 16), radius=3, fill=(244, 236, 214, 255))
    if right:
        d.rectangle((6, 1, 9, 7), fill=GOLD + (255,))
    else:
        d.rectangle((2, 1, 5, 7), fill=GOLD + (255,))
    d.line((5, 1, 5, 7), fill=(30, 20, 14, 255))
    d.line((1, 8, 10, 8), fill=(30, 20, 14, 255))
    return im.resize((24, 36), Image.NEAREST)


def key_pic(label, w):
    f = font(True)
    h = 16
    im = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, w - 1, h - 1), fill=(30, 20, 14, 255))
    d.rectangle((1, 1, w - 2, h - 3), fill=(244, 236, 214, 255))
    d.rectangle((1, h - 2, w - 2, h - 2), fill=(170, 150, 120, 255))
    tw = d.textlength(label, font=f)
    d.text(((w - tw) / 2, 0), label, font=f, fill=(30, 20, 14, 255))
    return im.resize((w * 2, h * 2), Image.NEAREST)


def intro_left(jd):
    im = border(parchment("l", seed=3), "l")
    s, data = from_pil(im)
    c = cairo.Context(s)
    cx, cy = 128, 184
    # 일곱 보석 고리 (직업 색)
    c.new_path()
    c.arc(cx, cy, 70, 0, math.tau)
    gold_src(c, cx - 70, cy - 70, cx + 70, cy + 70)
    c.set_line_width(3)
    c.stroke()
    c.new_path()
    c.arc(cx, cy, 62, 0, math.tau)
    src(c, INK_SOFT, 0.6)
    c.set_line_width(1)
    c.stroke()
    for k, jid in enumerate(JOBS):
        a = -math.pi / 2 + k * math.tau / 7
        x, y = cx + 70 * math.cos(a), cy + 70 * math.sin(a)
        colr = rgb(jd[jid]["color"][1]) if jid not in ("mage", "archer") else rgb(jd[jid]["color"][0])
        c.new_path()
        c.arc(x, y, 11, 0, math.tau)
        src(c, (26, 16, 10))
        c.fill()
        c.new_path()
        c.arc(x, y, 9.5, 0, math.tau)
        gold_src(c, x - 10, y - 10, x + 10, y + 10)
        c.fill()
        gem(c, x, y, 6.5, colr)
    # 가운데 펼친 책
    c.save()
    c.translate(cx, cy + 4)
    for sgn in (-1, 1):
        c.new_path()
        c.move_to(0, -18)
        c.curve_to(sgn * 12, -26, sgn * 28, -26, sgn * 36, -20)
        c.line_to(sgn * 36, 18)
        c.curve_to(sgn * 28, 12, sgn * 12, 12, 0, 20)
        c.close_path()
        src(c, (26, 16, 10))
        c.set_line_width(2)
        c.stroke_preserve()
        src(c, (250, 242, 222))
        c.fill()
        for k in range(4):
            c.new_path()
            c.move_to(sgn * 8, -12 + k * 7)
            c.line_to(sgn * 30, -14 + k * 7)
            src(c, INK_SOFT, 0.6)
            c.set_line_width(1)
            c.stroke()
    c.restore()
    c.new_path()
    c.arc(cx, cy - 28, 26, 0, math.tau)
    radial(c, cx, cy - 28, 1, 26, [(0, (255, 250, 220), 0.95), (1, GOLD_HI, 0)])
    c.fill()
    star4(c, cx, cy - 30, 14, (255, 255, 255), 0.95, thin=0.16)
    s.flush()
    im = to_pil(s)
    im.alpha_composite(outlined([("직업의 서", 128, 40, (250, 232, 180), True, 2, True)], outline=(60, 34, 16)))
    im.alpha_composite(text_layer([("일곱 갈래의 길", 128, 72, INK_SOFT, False, 1, True),
                                   ("모험가 길드 서재", 128, 300, INK_SOFT, False, 1, True)]))
    return im


def intro_right():
    im = border(parchment("r", seed=5), "r")
    rows = [(mouse_pic(False), "앞 쪽으로"), (mouse_pic(True), "다음 쪽으로"), (key_pic("Shift", 32), "이 길을 고르기"), (key_pic("F", 14), "덮기 (나중에)")]
    lines = [("고르는 법", 128, 30, INK, True, 2, True)]
    y = 92
    for pic, label in rows:
        pw, ph = pic.size
        im.alpha_composite(pic, (60 - pw // 2, y + 18 - ph // 2))
        lines.append((label, 100, y + 10, INK, False, 1, False))
        y += 52
    s, data = from_pil(im)
    c = cairo.Context(s)
    c.new_path()
    c.rectangle(34, 296, 188, 30)
    src(c, (150, 40, 30), 0.12)
    c.fill_preserve()
    src(c, (150, 40, 30), 0.8)
    c.set_line_width(1.4)
    c.stroke()
    s.flush()
    im = to_pil(s)
    lines.append(("한 번 고르면 바꿀 수 없어요", 128, 304, (150, 40, 30), True, 1, True))
    im.alpha_composite(text_layer(lines))
    return im


def char_info():
    im = border(parchment("r", seed=41), "r")
    s, data = from_pil(im)
    c = cairo.Context(s)
    # 위 머리 장식 (가운데 마름모 · 양쪽 덩굴)
    for sgn in (-1, 1):
        c.new_path()
        c.move_to(128 + sgn * 12, 52)
        c.curve_to(128 + sgn * 40, 44, 128 + sgn * 70, 60, 128 + sgn * 96, 50)
        gold_src(c, 30, 40, 226, 60)
        c.set_line_width(1.6)
        c.stroke()
    c.new_path()
    c.move_to(128, 44)
    c.line_to(136, 52)
    c.line_to(128, 60)
    c.line_to(120, 52)
    c.close_path()
    gold_src(c, 120, 44, 136, 60)
    c.fill()
    # 옅은 줄
    for k in range(9):
        y = 96 + k * 24
        c.new_path()
        c.move_to(40, y)
        c.line_to(216, y)
        src(c, INK_SOFT, 0.14)
        c.set_line_width(1)
        c.stroke()
    s.flush()
    return to_pil(s)


def char_empty():
    im = border(parchment("l", seed=43), "l")
    s, data = from_pil(im)
    c = cairo.Context(s)
    cx, cy = 128, 150
    # 점선 사람 꼴
    c.set_dash([4, 4])
    c.new_path()
    c.arc(cx, cy - 46, 20, 0, math.tau)
    c.move_to(cx - 44, cy + 66)
    c.curve_to(cx - 44, cy + 6, cx - 30, cy - 18, cx, cy - 18)
    c.curve_to(cx + 30, cy - 18, cx + 44, cy + 6, cx + 44, cy + 66)
    src(c, INK_SOFT, 0.7)
    c.set_line_width(2)
    c.stroke()
    c.set_dash([])
    # + 고리
    c.new_path()
    c.arc(cx, cy + 26, 22, 0, math.tau)
    src(c, (26, 16, 10))
    c.fill()
    c.new_path()
    c.arc(cx, cy + 26, 20, 0, math.tau)
    gold_src(c, cx - 20, cy + 6, cx + 20, cy + 46)
    c.fill()
    c.new_path()
    c.rectangle(cx - 3, cy + 14, 6, 24)
    c.rectangle(cx - 12, cy + 23, 24, 6)
    src(c, (60, 34, 16))
    c.fill()
    s.flush()
    im = to_pil(s)
    im.alpha_composite(text_layer([("빈 칸", 128, 278, INK, True, 2, True), ("새 모험가가 기다려요", 128, 314, INK_SOFT, False, 1, True)]))
    return im


def char_lock():
    im = border(parchment("l", seed=47), "l")
    s, data = from_pil(im)
    c = cairo.Context(s)
    cx, cy = 128, 150
    # 사슬 (X)
    for sgn in (-1, 1):
        for k in range(-6, 7):
            x = cx + k * 14
            y = cy + sgn * k * 14 * 1.1
            c.save()
            c.translate(x, y)
            c.rotate(sgn * 0.83 + (k % 2) * 1.5708)
            c.new_path()
            c.save()
            c.scale(1, 0.55)
            c.arc(0, 0, 8, 0, math.tau)
            c.restore()
            src(c, (40, 34, 30))
            c.set_line_width(4.5)
            c.stroke_preserve()
            src(c, (150, 146, 140))
            c.set_line_width(2.4)
            c.stroke()
            c.restore()
    # 자물쇠
    c.new_path()
    c.arc(cx, cy - 18, 18, math.pi, 0)
    src(c, (26, 16, 10))
    c.set_line_width(9)
    c.stroke_preserve()
    src(c, (160, 156, 150))
    c.set_line_width(5)
    c.stroke()
    c.new_path()
    c.rectangle(cx - 28, cy - 18, 56, 46)
    src(c, (26, 16, 10))
    c.set_line_width(2.4)
    c.stroke_preserve()
    gold_src(c, cx - 28, cy - 18, cx + 28, cy + 28)
    c.fill()
    c.new_path()
    c.arc(cx, cy + 0, 6, 0, math.tau)
    c.rectangle(cx - 2.5, cy, 5, 14)
    src(c, (40, 24, 12))
    c.fill()
    s.flush()
    im = to_pil(s)
    im.alpha_composite(text_layer([("잠긴 칸", 128, 278, INK, True, 2, True), ("골드로 열 수 있어요", 128, 314, INK_SOFT, False, 1, True)]))
    return im


def char_novice():
    """직업 없는 캐릭터 (서장): 나침반 메달"""
    im = border(parchment("l", seed=53), "l")
    s, data = from_pil(im)
    c = cairo.Context(s)
    col, light = (122, 96, 64), (236, 214, 160)

    def compass(c, cx, cy, col, light, rnd):
        for k in range(8):
            a = -math.pi / 2 + k * math.tau / 8
            r = 70 if k % 2 == 0 else 44
            c.new_path()
            c.move_to(cx, cy)
            c.line_to(cx + 10 * math.cos(a - 1.2), cy + 10 * math.sin(a - 1.2))
            c.line_to(cx + r * math.cos(a), cy + r * math.sin(a))
            c.line_to(cx + 10 * math.cos(a + 1.2), cy + 10 * math.sin(a + 1.2))
            c.close_path()
            src(c, light if k % 2 == 0 else mix(light, col, 0.5), 0.95)
            c.fill_preserve()
            src(c, (26, 16, 10), 0.8)
            c.set_line_width(1)
            c.stroke()
        c.new_path()
        c.arc(cx, cy, 74, 0, math.tau)
        src(c, light, 0.5)
        c.set_line_width(1.4)
        c.stroke()
    medallion(c, col, light, compass, 9)
    gem(c, MED_C[0], MED_C[1], 7, (200, 70, 50))
    banner(c, 268, (120, 84, 50))
    s.flush()
    im = to_pil(s)
    im.alpha_composite(outlined([("견습 모험가", 128, 274, (250, 236, 200), True, 2, True)], outline=(30, 16, 10)))
    return im


def cover(title, sub):
    """가죽 겉장 (오른쪽에 놓임 — 왼쪽 가장자리가 책등)"""
    rnd = random.Random(77)
    im = Image.new("RGB", (W, H), (92, 34, 28))
    px = im.load()
    for y in range(H):
        for x in range(W):
            n = rnd.uniform(-1, 1)
            k = 0.06 * n
            base = (92, 34, 28)
            ex = x / (W - 1)
            edge = min(1 - ex, y / (H - 1), (H - 1 - y) / (H - 1))
            vign = max(0.0, 0.08 - edge) / 0.08
            spine = max(0.0, 0.08 - ex) / 0.08
            c = tuple(max(0, min(255, int(v * (1 + k)))) for v in base)
            c = mix(c, (40, 14, 12), vign * 0.6)
            c = mix(c, (52, 18, 14), spine * 0.8)
            px[x, y] = c
    im = im.convert("RGBA")
    s, data = from_pil(im)
    c = cairo.Context(s)
    # 금박 테 · 모서리
    gold_src(c, 0, 0, W, H)
    c.set_line_width(3)
    c.rectangle(22, 18, W - 40, H - 36)
    c.stroke()
    c.set_line_width(1.2)
    c.rectangle(28, 24, W - 52, H - 48)
    c.stroke()
    for (x, y, sx, sy) in ((28, 24, 1, 1), (W - 24, 24, -1, 1), (28, H - 24, 1, -1), (W - 24, H - 24, -1, -1)):
        corner(c, x, y, sx, sy)
    # 가운데 문장 (책 · 빛)
    cx, cy = 134, 168
    c.new_path()
    c.arc(cx, cy, 58, 0, math.tau)
    gold_src(c, cx - 58, cy - 58, cx + 58, cy + 58)
    c.set_line_width(4)
    c.stroke()
    c.new_path()
    c.arc(cx, cy, 50, 0, math.tau)
    gold_src(c, cx - 50, cy - 50, cx + 50, cy + 50)
    c.set_line_width(1.2)
    c.stroke()
    for k in range(16):
        a = k * math.tau / 16
        r0, r1 = 20, 44 if k % 2 == 0 else 34
        c.new_path()
        c.move_to(cx + r0 * math.cos(a - 0.08), cy + r0 * math.sin(a - 0.08))
        c.line_to(cx + r1 * math.cos(a), cy + r1 * math.sin(a))
        c.line_to(cx + r0 * math.cos(a + 0.08), cy + r0 * math.sin(a + 0.08))
        c.close_path()
        gold_src(c, cx - 44, cy - 44, cx + 44, cy + 44)
        c.fill()
    gem(c, cx, cy, 12, (200, 60, 50))
    s.flush()
    im = to_pil(s)
    im.alpha_composite(outlined([(title, 134, 58, GOLD_HI, True, 2, True)], outline=(40, 14, 10)))
    im.alpha_composite(text_layer([(sub, 134, 270, (226, 186, 110), False, 1, True)]))
    return im


def seal():
    """붉은 밀랍 도장 (64 × 64)"""
    s, c = surface(64, 64)
    rnd = random.Random(3)
    c.new_path()
    for k in range(24):
        a = k * math.tau / 24
        r = 29 + rnd.uniform(-2.5, 1.5)
        (c.move_to if k == 0 else c.line_to)(32 + r * math.cos(a), 32 + r * math.sin(a))
    c.close_path()
    radial(c, 26, 24, 2, 34, [(0, (236, 90, 80), 1), (0.6, (170, 30, 30), 1), (1, (110, 16, 18), 1)])
    c.fill_preserve()
    src(c, (60, 8, 8))
    c.set_line_width(1.5)
    c.stroke()
    c.new_path()
    c.arc(32, 32, 19, 0, math.tau)
    src(c, (110, 16, 18))
    c.set_line_width(2)
    c.stroke()
    star4(c, 32, 32, 14, GOLD_HI, 1.0, thin=0.3)
    star4(c, 32, 32, 7, (255, 250, 220), 1.0, thin=0.3)
    s.flush()
    return to_pil(s)


def main():
    jd = jobs()
    made = []
    for i, jid in enumerate(JOBS):
        page("job_%s_art" % jid, job_art(jid, jd[jid], i), "l")
        page("job_%s_info" % jid, job_info(jid, jd[jid], i), "r")
        made += ["job_%s_art" % jid, "job_%s_info" % jid]
    page("intro_l", intro_left(jd), "l")
    page("intro_r", intro_right(), "r")
    page("char_info", char_info(), "r")
    page("char_empty", char_empty(), "l")
    page("char_lock", char_lock(), "l")
    page("char_novice", char_novice(), "l")
    page("cover_job", cover("직업의 서", "모험가 길드"), "r")
    page("cover_char", cover("모험가의 서", "나의 이야기"), "r")
    made += ["intro_l", "intro_r", "char_info", "char_empty", "char_lock", "char_novice", "cover_job", "cover_char"]
    save_tex("seal", seal())
    flat_model("seal", "seal", 16)
    print("pages", len(made), "→", TEX)
    if PREVIEW:
        preview(jd)


def preview(jd):
    """미리보기 (/tmp/book_preview.png): 펼친 쪽 (왼 · 오른) 을 줄줄이"""
    pairs = [("intro_l", "intro_r")] + [("job_%s_art" % j, "job_%s_info" % j) for j in JOBS] + [("char_novice", "char_info"), ("char_empty", "char_lock"), ("cover_job", "cover_char")]
    cols = 3
    rows = (len(pairs) + cols - 1) // cols
    sheet = Image.new("RGBA", (cols * (W * 2 + 24) + 24, rows * (H + 24) + 24), (30, 30, 34, 255))
    for k, (l, r) in enumerate(pairs):
        x = 24 + (k % cols) * (W * 2 + 24)
        y = 24 + (k // cols) * (H + 24)
        sheet.alpha_composite(Image.open(os.path.join(TEX, l + ".png")).convert("RGBA"), (x, y))
        sheet.alpha_composite(Image.open(os.path.join(TEX, r + ".png")).convert("RGBA"), (x + W, y))
    sheet.save("/tmp/book_preview.png")
    print("preview /tmp/book_preview.png", sheet.size)


if __name__ == "__main__":
    main()
