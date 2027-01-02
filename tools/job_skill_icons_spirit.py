#!/usr/bin/env python3
"""2027-01-02 정령술사 줄 직업 스킬 아이콘 15 (정령술사 · 엘리멘탈리스트 · 스피릿 브롤러) — 그 스킬에 나오는 3D 정령 (tools/spirit_mobs.py) 을 같은 모양 · 같은 색으로 32×32 에 찍고
1픽셀 검은 테두리 · 속성 빛 둥근 배경 · 작은 속성 그림 (불꽃 · 번개 · 물결 · 얼음 · 바위) 을 얹음 (다른 직업 아이콘과 같은 틀 — tools/job_skill_icons.py).

  python3 tools/job_skill_icons_spirit.py                 # 아이콘을 씀
  python3 tools/job_skill_icons_spirit.py --sheet a.png   # 한눈에 보기
"""
import math
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bedrock_preview as BP  # noqa: E402
import spirit_mobs as SM  # noqa: E402
from job_skill_icons import (OUT, backdrop, crescent, disc, glow, layer, line, mask, mix, outline, poly, ring, star, WHITE)  # noqa: E402

N = 32
SS = 8
# 속성: 바깥 빛 · 속빛 · 짙은 빛
EL = {"fire": ((255, 108, 30), (255, 226, 130), (150, 34, 10)), "thunder": ((184, 100, 255), (246, 226, 255), (70, 24, 140)),
      "water": ((54, 140, 255), (186, 236, 255), (14, 50, 130)), "ice": ((128, 226, 255), (240, 253, 255), (30, 96, 150)),
      "rock": ((214, 150, 60), (255, 224, 140), (92, 58, 20)), "multi": ((110, 240, 214), (255, 232, 160), (30, 90, 90))}
_cache = {}


def model(key):
    if key not in _cache:
        K, geo, im, gl, an = SM.build(key)
        _cache[key] = (geo, im, an)
    return _cache[key]


def shot(key, names, t, view, target, span, flip=False):
    """정령을 view 쪽에서 (target 을 가운데 · 세로 span 칸이 32픽셀) 비춰 32×32 RGBA — 반 넘게 덮인 칸만"""
    geo, tex, an = model(key)
    env = {"life_time": 0.4, "anim_time": t, "modified_distance_moved": 0.0, "modified_move_speed": 0.0}
    rot, pos, scl = BP.pose(an, names, t, env)
    qs = BP.quads(geo, tex, rot, pos, scl, 1.0)
    dv = np.array(view, float)
    dv /= np.linalg.norm(dv)
    tg = np.array(target, float)
    dist = 14.0
    fov = math.degrees(2 * math.atan(span / 2 / dist))
    key_c = (1, 255, 2)
    W = N * SS
    im = BP.render(qs, tg + dv * dist, tg, W, W, fov, key_c)
    a = np.asarray(im).astype(float)
    hit = ~((a[:, :, 0] == key_c[0]) & (a[:, :, 1] == key_c[1]) & (a[:, :, 2] == key_c[2]))
    out = np.zeros((N, N, 4), np.uint8)
    for y in range(N):
        for x in range(N):
            b = hit[y * SS:(y + 1) * SS, x * SS:(x + 1) * SS]
            if b.mean() < 0.5:
                continue
            c = a[y * SS:(y + 1) * SS, x * SS:(x + 1) * SS][b]
            # 칸 안에서 가장 많은 밝기 쪽 (흐려지지 않게 — 가운데 값)
            lum = c.sum(1)
            m = c[np.argsort(lum)[len(lum) // 2]]
            out[y, x, :3] = np.clip((m - 128) * 1.12 + 136, 0, 255)
            out[y, x, 3] = 255
    r = Image.fromarray(out, "RGBA")
    return r.transpose(Image.FLIP_LEFT_RIGHT) if flip else r


# ------------------------------------------------------------ 속성 작은 그림

def fl(x, y, h, w=None):
    """불꽃 혀: 아래 가운데 (x, y) · 높이 h"""
    w = w or h * 0.5
    m = mask()
    poly(m, [(x - w * 0.5, y - h * 0.18), (x - w * 0.42, y - h * 0.5), (x - w * 0.12, y - h * 0.62), (x, y - h), (x + w * 0.24, y - h * 0.66), (x + w * 0.5, y - h * 0.42),
             (x + w * 0.46, y - h * 0.12), (x + w * 0.2, y), (x - w * 0.24, y)])
    i = mask()
    poly(i, [(x - w * 0.2, y - h * 0.08), (x - w * 0.14, y - h * 0.34), (x + w * 0.04, y - h * 0.56), (x + w * 0.24, y - h * 0.28), (x + w * 0.16, y - h * 0.04)])
    o, c, d = EL["fire"]
    return [layer(m, mix(o, c, 0.3), o, mix(o, c, 0.5), d), layer(i, WHITE, c)]


def bolt(pts, w=1.6, el="thunder"):
    m = mask()
    line(m, pts, w)
    o, c, d = EL[el]
    return [layer(m, WHITE, mix(c, o, 0.35), WHITE, o)]


def drop(x, y, r):
    m = mask()
    disc(m, x, y, r)
    poly(m, [(x - r * 0.8, y - r * 0.5), (x, y - r * 2.1), (x + r * 0.8, y - r * 0.5)])
    o, c, d = EL["water"]
    return [layer(m, c, o, WHITE, d)]


def wave(y, amp=1.6, x0=1, x1=31, n=3):
    m = mask()
    pts = [(x0 + (x1 - x0) * i / 40, y + math.sin(i / 40 * math.pi * 2 * n) * amp) for i in range(41)]
    poly(m, pts + [(x1, 31.4), (x0, 31.4)])
    o, c, d = EL["water"]
    return [layer(m, mix(o, c, 0.45), mix(o, d, 0.5), WHITE, None)]


def spike(x, y, h, w, lean=0.0, el="ice"):
    m = mask()
    poly(m, [(x - w / 2, y), (x - w * 0.2 + lean * 0.5, y - h * 0.55), (x + lean, y - h), (x + w * 0.3 + lean * 0.5, y - h * 0.5), (x + w / 2, y)])
    o, c, d = EL[el]
    return [layer(m, c, mix(o, d, 0.25), WHITE if el == "ice" else c, d)]


def rock(x, y, r, rot=0.0):
    m = mask()
    poly(m, [(x + math.cos(math.radians(rot + a)) * r * k, y + math.sin(math.radians(rot + a)) * r * k) for a, k in
             ((0, 1.0), (55, 0.86), (110, 1.0), (170, 0.82), (225, 1.0), (290, 0.9))])
    o, c, d = EL["rock"]
    return [layer(m, mix(o, c, 0.4), mix(o, d, 0.55), c, d)]


def spark(x, y, r, col=WHITE):
    m = mask()
    star(m, x, y, r)
    return [layer(m, WHITE, col)]


def arc(cx, cy, r, w, a0, a1, el):
    m = mask()
    crescent(m, cx, cy, r, w, a0, a1)
    o, c, d = EL[el]
    return [layer(m, WHITE, mix(c, o, 0.5), WHITE, o)]


def make(el, under, body, over, k=1.0):
    o, c, d = EL[el]
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    img.alpha_composite(backdrop(d, mix(o, d, 0.35), k))
    sub = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    for l in under:
        sub.alpha_composite(l)
    img.alpha_composite(outline(sub))
    b = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    for l in body:
        b.alpha_composite(l)
    img.alpha_composite(outline(b))
    s = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    for l in over:
        s.alpha_composite(l)
    img.alpha_composite(outline(s))
    return img


FRONT = (0.62, 0.34, 1.0)
SIDE = (1.0, 0.2, 0.25)


def icons():
    S = {}
    # 1차 정령술사
    S["spiritist_fox"] = make("fire", fl(4, 20, 9) + fl(28, 20, 9), [shot("spirit_fox", ["idle"], 0, FRONT, (-0.02, 0.9, 1.0), 1.62)], spark(28, 27, 2.6))
    S["spiritist_wing"] = make("thunder", [], [shot("spirit_bird", ["idle", "glide"], 0.1, (0.16, -0.05, 1.0), (0, 0.78, 0.1), 2.9)],
                               bolt([(6, 19), (9, 23), (6, 25), (9, 31)], 1.5) + bolt([(26, 19), (23, 23), (26, 25), (23, 31)], 1.5))
    S["spiritist_tide"] = make("water", [], [shot("spirit_serpent", ["strike"], 0.4, (1.0, 0.08, 0.62), (0, 3.95, 2.0), 2.75, True)], wave(28, 1.3) + drop(28, 19, 1.6) + drop(24, 24, 1.2))
    S["spiritist_horn"] = make("ice", [], [shot("spirit_stag", ["idle"], 0, FRONT, (0.02, 2.12, 0.8), 1.75)], spike(5, 31.5, 9, 5, -1) + spike(27, 31.5, 10, 5, 1) + spark(27, 5, 2.4))
    S["spiritist_ult"] = make("rock", rock(4, 9, 3.2, 20) + rock(28, 8, 2.8, 50), [shot("spirit_bear", ["idle", "roar"], 0.3, (0.45, 0.2, 1.0), (0, 1.26, 0.9), 1.9)], rock(6, 28, 3.4) + rock(26, 28, 3.8, 30))
    # 각성 엘리멘탈리스트
    S["elementalist_ninetail"] = make("fire", [], [shot("spirit_ninetail", ["idle"], 0, (0.25, 0.18, 1.0), (0, 1.42, 0), 2.95)], fl(4, 31, 8) + fl(28, 31, 8) + spark(5, 5, 2.2))
    S["elementalist_coil"] = make("water", ring_l("water"), [shot("spirit_serpent", ["coil"], 0.3, (0.1, 1.1, 1.0), (0, 0.42, 0), 2.9)], drop(4.5, 7, 1.6) + drop(28, 27, 1.5))
    S["elementalist_storm"] = make("thunder", bolt([(16, 15), (12, 21), (18, 23), (13, 31.5)], 3.0), [shot("spirit_bird", ["idle", "fly"], 0.0, (0.2, 0.05, 1.0), (0, 1.25, 0.1), 3.0)],
                                   bolt([(4, 18), (7, 22), (4, 24), (6, 30)], 1.4) + bolt([(28, 18), (25, 22), (28, 24), (26, 30)], 1.4))
    S["elementalist_stampede"] = make("ice", [dim(shot("spirit_stag", ["idle", "gallop"], 0.0, (1.0, 0.16, 0.5), (0, 1.5, 1.0), 4.0), 0.55)],
                                      [shot("spirit_stag", ["idle", "gallop"], 0.0, (1.0, 0.16, 0.5), (0, 1.45, -0.1), 3.4)], spike(4, 31.5, 6, 4) + spike(28, 31.5, 7, 4))
    S["elementalist_ult"] = make("multi", [], [shot("spirit_chimera", ["idle", "roar"], 0.3, (0.35, 0.16, 1.0), (0, 1.75, 0.6), 3.0)], [])
    # 반전 스피릿 브롤러
    S["spiritbrawler_knuckle"] = make("fire", fl(5, 31, 12) + fl(27, 31, 12), [shot("brawler_fire", ["idle", "upper"], 0.25, (0.3, 0.02, 1.0), (0.05, 1.9, 0.1), 2.75)], [])
    S["spiritbrawler_tackle"] = make("thunder", bolt([(1, 9), (8, 9), (6, 12), (13, 12)], 1.4) + bolt([(1, 20), (7, 20), (5, 23), (12, 23)], 1.4),
                                     [shot("brawler_bolt", ["idle", "ram"], 0.2, (1.0, 0.16, 0.55), (0, 1.05, 0.35), 2.7)], spark(28, 10, 2.8))
    S["spiritbrawler_crusher"] = make("rock", [], [shot("brawler_rock", ["idle", "leap"], 0.3, (0.3, 0.02, 1.0), (0, 1.75, 0.2), 2.9)], rock(4, 28, 3.4) + rock(28, 28, 3.6, 40) + rock(16, 30, 2.6, 10))
    S["spiritbrawler_barrage"] = make("ice", [], [shot("brawler_ice", ["idle", "barrage"], 0.0, (0.35, 0.1, 1.0), (0.0, 1.5, 0.3), 2.5)], arc(16, 16, 15, 2.4, 200, 262, "ice") + arc(16, 16, 15, 2.4, 20, 82, "ice")
                                      + spark(27, 6, 2.6))
    S["spiritbrawler_ult"] = make("multi", fives(), [shot("brawler_fire", ["idle", "impact"], 0.28, (0.25, 0.04, 1.0), (0, 1.7, 0), 2.9)], [])
    return S


def ring_l(el):
    m = mask()
    ring(m, 16, 18, 15, 1.6)
    o, c, d = EL[el]
    return [layer(m, c, o, WHITE, d)]


def dim(im, k):
    """뒤에 선 무리 (어둡게)"""
    a = np.asarray(im).astype(float)
    a[:, :, :3] = a[:, :, :3] * k + np.array(EL["ice"][2]) * (1 - k) * 0.6
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), "RGBA")


def fives():
    """다섯 속성 구슬이 둘레에"""
    out = []
    for i, el in enumerate(("fire", "water", "thunder", "ice", "rock")):
        a = math.radians(-90 + i * 72)
        m = mask()
        disc(m, 16 + math.cos(a) * 12.4, 16 + math.sin(a) * 12.4, 2.6)
        o, c, d = EL[el]
        out.append(layer(m, c, o, WHITE, d))
    return out


def main():
    S = icons()
    if "--sheet" in sys.argv:
        p = sys.argv[sys.argv.index("--sheet") + 1]
        k = 6
        sh = Image.new("RGBA", (5 * (N * k + 10) + 10, 3 * (N * k + 10) + 10 + 52), (34, 36, 46, 255))
        for i, (n, im) in enumerate(S.items()):
            x, y = 10 + (i % 5) * (N * k + 10), 10 + (i // 5) * (N * k + 10)
            sh.paste((20, 21, 30, 255), (x, y, x + N * k, y + N * k))
            sh.alpha_composite(im.resize((N * k, N * k), Image.NEAREST), (x, y))
            sh.alpha_composite(im, (10 + i * 40, sh.size[1] - 42))
        sh.convert("RGB").save(p)
        print(p)
        return
    for n, im in S.items():
        im.save(os.path.join(OUT, n + ".png"))
    print("icons", len(S))


if __name__ == "__main__":
    main()
