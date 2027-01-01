#!/usr/bin/env python3
"""2026-12-28 보스 도전 창의 보스 그림 (VanillaBossPage — 사용자 "보스 진행 또는 포기 창도 바꾸자 UI 로").

게임에서 보이는 모델 그대로 (assets/mmorpg/bedrock/entities.json — 보스 엔티티 rpg:boss_<키> 의 모델 · 텍스처 + 발광 텍스처 · idle 자세 —
tools/bedrock_preview.py 의 텍셀 사각형) 를 앞 3/4 에서 크게 그려 줄인 그림 카드 (82 × 88 GUI · 2배 그림): 보스 색 빛이 번지는 어두운 바탕 ·
발밑 그늘 · 어두운 테두리. 신 (이나에 · 포르티아 — 싸움은 뼈 몸 배우) 은 64 × 64 스킨 (gods.json — slim · 망토) 을 사람 모양 상자로.
사막 전갈 · 바위 전갈은 둘을 겹쳐 (바위가 뒤).

나가는 것: src/main/resources/mmorpg/vanilla/gui/boss/<키>.png + boss.json
  fonts.boss_pt — 글자 하나 = 보스 하나 (창 (GX, GY) 에 그려지는 높이 · ascent — tools/vanilla_map.py 와 같은 규칙: ascent = 13 − y)
  glyphs.<키> — {font, char, adv, x}  (VanillaBossPage 가 VanillaGui.Title.raw 로)

  python3 tools/vanilla_boss_gui.py                    # 모두
  python3 tools/vanilla_boss_gui.py --sheet /tmp/s.png # 확인용 한 장 (쓰지 않음)
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bedrock_preview as bp  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "src", "main", "resources")
MM = os.path.join(RES, "assets", "mmorpg")
RPG = os.path.join(RES, "assets", "rpg")
CORE = os.path.join(ROOT, "core", "src", "main", "resources", "mmorpg")
OUT = os.path.join(RES, "mmorpg", "vanilla", "gui", "boss")

S = 2                 # 그림 배율 (GUI 1px = 그림 2px)
GW, GH = 82, 88       # 그림 크기 (GUI) — 초상 판 안 (칸 0 ~ 4 · 줄 1 ~ 5, 금 테 안쪽)
GX, GY = 8, 36        # 창 자리 (창 왼쪽 · 위 기준 GUI)
FIRST = 0xED00
RENDER = 900          # 줄이기 전 그림 크기 (px — 부드럽게 줄임)

# 도전 창이 뜨는 보스 (제단 · 보스 필드) — 갈래 (surtr_wall · void_knight_pass · hel_story · loki_story) 는 Java 가 기본 키 그림으로
ORDER = ["scarecrow_king", "scorpions", "kraken", "great_worm", "laeta", "jormungandr", "nidhogg", "skoll_hati", "ymir", "fortia", "surtr",
         "void_knight", "hel", "loki", "baldr"]
MODELS = {"scorpions": ["desert_scorpion", "rock_scorpion"]}
GODS = {"laeta", "fortia"}
# 보는 쪽 (몸이 +Z 를 봄 — 오른쪽 앞 위에서) · 긴 몸 (뱀 · 웜) 은 조금 더 옆에서
VIEW = {"default": (0.55, 0.28, 1.0), "jormungandr": (0.2, 0.35, 1.0), "great_worm": (0.5, 0.2, 1.0), "kraken": (0.3, 0.35, 1.0),
        "skoll_hati": (0.75, 0.3, 1.0), "nidhogg": (0.8, 0.32, 1.0)}

BG_DARK = (14, 15, 26)


def bosses_def():
    out = {}
    for f in ("rules.json", "rules_more.json"):
        with open(os.path.join(CORE, f), encoding="utf-8") as fh:
            d = json.load(fh)
        b = d.get("BOSSES")
        if isinstance(b, dict):
            for k, v in b.items():
                if isinstance(v, dict) and not k.startswith("_"):
                    out.setdefault(k, {}).update(v)
    return out


def bundle():
    with open(os.path.join(MM, "bedrock", "entities.json"), encoding="utf-8") as fh:
        return json.load(fh)


def texture(path_no_ext):
    """텍스처 + 발광 텍스처 (발광 칸은 발광 색 · 알파 254 = 그늘 없이)"""
    tex = Image.open(path_no_ext + ".png").convert("RGBA")
    em_path = path_no_ext + "_emissive.png"
    if os.path.exists(em_path):
        em = Image.open(em_path).convert("RGBA").resize(tex.size, Image.NEAREST)
        t = np.array(tex).astype(np.float32)
        e = np.array(em).astype(np.float32)
        k = (e[:, :, 3:4] / 255.0) * (t[:, :, 3:4] > 0)
        rgb = t[:, :, :3] + (e[:, :, :3] - t[:, :, :3]) * k
        a = np.where(k[:, :, 0] > 0, 254, t[:, :, 3])
        tex = Image.fromarray(np.dstack([rgb, a]).clip(0, 255).astype(np.uint8), "RGBA")
    return tex


def entity_quads(d, ent_key):
    ent = d["entities"]["rpg:boss_" + ent_key]
    model = d["models"][ent["geometry"]["default"]]
    geo = model if "minecraft:geometry" in model else {"minecraft:geometry": [model]}
    tex = texture(os.path.join(MM, ent["textures"]["default"]))
    anims = {short: d["animations"][full] for short, full in ent.get("animations", {}).items() if full in d["animations"]}
    env = {"life_time": 0.4, "anim_time": 0.4, "modified_distance_moved": 0.0, "modified_move_speed": 0.0}
    rot, pos, scl = bp.pose(anims, ["idle"] if "idle" in anims else [], 0.4, env)
    return bp.quads(geo, tex, rot, pos, scl, 1.0)


def humanoid(slim):
    aw = 3 if slim else 4

    def part(name, piv, origin, size, uv, uv2, rot=None, parent="body"):
        b = {"name": name, "pivot": piv, "cubes": [{"origin": origin, "size": size, "uv": uv},
                                                    {"origin": origin, "size": size, "uv": uv2, "inflate": 0.25 if name != "head" else 0.5}]}
        if parent:
            b["parent"] = parent
        if rot:
            b["rotation"] = rot
        return b

    bones = [
        part("body", [0, 24, 0], [-4, 12, -2], [8, 12, 4], [16, 16], [16, 32], parent=None),
        part("head", [0, 24, 0], [-4, 24, -4], [8, 8, 8], [0, 0], [32, 0], rot=[0, -8, 0]),
        part("rightArm", [-5, 22, 0], [-4 - aw, 12, -2], [aw, 12, 4], [40, 16], [40, 32], rot=[-6, 0, 7]),
        part("leftArm", [5, 22, 0], [4, 12, -2], [aw, 12, 4], [32, 48], [48, 48], rot=[6, 0, -7]),
        part("rightLeg", [-1.9, 12, 0], [-3.9, 0, -2], [4, 12, 4], [0, 16], [0, 32], rot=[4, 0, 1]),
        part("leftLeg", [1.9, 12, 0], [-0.1, 0, -2], [4, 12, 4], [16, 48], [0, 48], rot=[-4, 0, -1]),
    ]
    return {"minecraft:geometry": [{"description": {"texture_width": 64, "texture_height": 64}, "bones": bones}]}


def cape_geo():
    bones = [{"name": "cape", "pivot": [0, 24, 2], "rotation": [8, 0, 0], "cubes": [{"origin": [-5, 8, 2], "size": [10, 16, 1], "uv": [0, 0]}]}]
    return {"minecraft:geometry": [{"description": {"texture_width": 64, "texture_height": 32}, "bones": bones}]}


def god_quads(key):
    with open(os.path.join(RES, "mmorpg", "gods.json"), encoding="utf-8") as fh:
        g = json.load(fh)["gods"][key]

    def tex_of(ident):
        ns, path = ident.split(":", 1)
        return os.path.join(RES, "assets", ns, "textures", path)

    qs = bp.quads(humanoid(bool(g.get("slim"))), texture(tex_of(g["skin"])), {}, {}, {}, 1.0)
    if g.get("cape"):
        qs = qs + bp.quads(cape_geo(), texture(tex_of(g["cape"])), {}, {}, {}, 1.0)
    return qs


def render(qs, view, size=RENDER, fov=28):
    allp = np.array([p for q in qs for p in q[0]])
    lo, hi = allp.min(0), allp.max(0)
    c = (lo + hi) / 2
    ext = float(max(hi - lo))
    dv = np.array(view, float)
    dv /= np.linalg.norm(dv)
    eye = c + dv * ext * 3.0
    fwd = c - eye
    fwd /= np.linalg.norm(fwd)
    right = np.cross(fwd, [0, 1, 0])
    right /= np.linalg.norm(right)
    up = np.cross(right, fwd)
    f = (size / 2) / math.tan(math.radians(fov / 2))
    im = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    dr = ImageDraw.Draw(im)
    light = np.array([0.45, 0.8, 0.55])
    light /= np.linalg.norm(light)
    items = []
    for pts, col, n in qs:
        cc = pts.mean(0)
        if np.dot(n, eye - cc) <= 0:
            continue
        rel = pts - eye
        z = rel @ fwd
        if (z <= 0.05).any():
            continue
        xs = size / 2 + (rel @ right) / z * f
        ys = size / 2 - (rel @ up) / z * f
        k = 0.5 + 0.5 * max(0.0, float(np.dot(n, light)))
        glow = col[3] < 255
        rgb = tuple(int(min(255, v * (1.0 if glow else k))) for v in col[:3])
        items.append((float(np.linalg.norm(cc - eye)), list(zip(xs, ys)), rgb + (255,)))
    items.sort(key=lambda t: -t[0])
    for _, poly, rgb in items:
        dr.polygon(poly, fill=rgb)
    bb = im.getbbox()
    return im.crop(bb) if bb else im


def figure(d, key):
    if key in GODS:
        return render(god_quads(key), VIEW.get(key, VIEW["default"]))
    ents = MODELS.get(key, [key])
    ims = [render(entity_quads(d, e), VIEW.get(key, VIEW["default"])) for e in ents]
    if len(ims) == 1:
        return ims[0]
    # 둘 (전갈): 두 번째를 뒤 오른쪽 위에 조금 작게
    a, b = ims[0], ims[1]
    b = b.resize((int(b.width * 0.82), int(b.height * 0.82)), Image.LANCZOS)
    w = int(a.width * 0.62 + b.width)
    h = int(max(a.height, b.height * 0.75 + a.height * 0.45))
    out = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    out.alpha_composite(b, (w - b.width, 0))
    out.alpha_composite(a, (0, h - a.height))
    return out


def card(fig, color):
    """그림 카드 (불투명 — 글자 그림의 반투명 칸은 바닐라가 버림): 어두운 바탕 · 보스 색 빛 · 발밑 그늘 · 테두리 · 모델"""
    W, H = GW * S, GH * S
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    cx, cy = W / 2, H * 0.52
    dd = np.sqrt(((xx - cx) / (W * 0.62)) ** 2 + ((yy - cy) / (H * 0.62)) ** 2)
    k = np.clip(1 - dd, 0, 1) ** 1.5
    col = np.array([min(255, c * 255) for c in color], np.float32)
    base = np.array(BG_DARK, np.float32)
    rgb = base + (col * 0.55 - base) * k[:, :, None] * 0.75
    # 가장자리 어둡게 (안쪽 그늘)
    edge = np.minimum.reduce([xx, yy, W - 1 - xx, H - 1 - yy])
    rgb *= (0.72 + 0.28 * np.clip(edge / 14.0, 0, 1))[:, :, None]
    im = Image.fromarray(np.dstack([rgb, np.full((H, W), 255, np.float32)]).clip(0, 255).astype(np.uint8), "RGBA")
    # 모델 맞추기 (발이 아래에서 7px 위 · 가운데)
    mw, mh = W - 12, H - 14
    sc = min(mw / fig.width, mh / fig.height)
    fw, fh = max(1, int(round(fig.width * sc))), max(1, int(round(fig.height * sc)))
    f = fig.resize((fw, fh), Image.LANCZOS)
    fx, fy = (W - fw) // 2, H - 7 - fh
    # 발밑 그늘
    sh = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(sh).ellipse((fx + fw * 0.12, H - 13, fx + fw * 0.88, H - 3), fill=(0, 0, 0, 150))
    im.alpha_composite(sh.filter(ImageFilter.GaussianBlur(2.5)))
    # 테두리 (모델 둘레 1 GUI px — 어두운 색)
    a = f.split()[3]
    ol = a.filter(ImageFilter.MaxFilter(5))
    out_l = Image.new("RGBA", (fw, fh), (10, 8, 18, 0))
    out_l.putalpha(ol.point(lambda v: 210 if v > 40 else 0))
    im.alpha_composite(out_l, (fx, fy))
    im.alpha_composite(f, (fx, fy))
    # 바닐라 글자: 알파 0.1 아래는 버림 — 모두 불투명으로
    im.putalpha(255)
    return im


def adv(im, scale):
    a = np.array(im)[:, :, 3]
    cols = np.where(a.any(axis=0))[0]
    w = 0 if len(cols) == 0 else int(cols[-1]) + 1
    return int(0.5 + w * scale) + 1


def main():
    args = sys.argv[1:]
    sheet = args[args.index("--sheet") + 1] if "--sheet" in args else None
    d = bundle()
    defs = bosses_def()
    cards = {}
    for key in ORDER:
        color = defs.get(key, {}).get("color") or [0.8, 0.7, 0.5]
        cards[key] = card(figure(d, key), color)
        print(key, cards[key].size)
    if sheet:
        cols = 7
        W, H = GW * S, GH * S
        rows = (len(ORDER) + cols - 1) // cols
        sh = Image.new("RGBA", (cols * (W + 8) + 8, rows * (H + 8) + 8), (40, 44, 60, 255))
        for i, key in enumerate(ORDER):
            sh.alpha_composite(cards[key], (8 + (i % cols) * (W + 8), 8 + (i // cols) * (H + 8)))
        sh.save(sheet)
        print("sheet", sheet)
        return
    os.makedirs(OUT, exist_ok=True)
    fonts = {"boss_pt": []}
    glyphs = {}
    for i, key in enumerate(ORDER):
        ch = chr(FIRST + i)
        # 색 256 (불투명 그림 — 팩 크기를 1/3 로: 바닐라는 팔레트 PNG 도 RGBA 로 읽음)
        cards[key].convert("RGB").quantize(256, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.FLOYDSTEINBERG).save(os.path.join(OUT, key + ".png"))
        asc = 13 - GY
        assert asc <= GH, (key, asc)
        fonts["boss_pt"].append({"type": "bitmap", "file": "rpg:gui/boss/" + key + ".png", "height": GH, "ascent": asc, "chars": [ch]})
        glyphs[key] = {"font": "rpg:boss_pt", "char": ch, "adv": adv(cards[key], 1 / S), "x": GX}
    with open(os.path.join(OUT, "boss.json"), "w", encoding="utf-8") as fh:
        json.dump({"_": "tools/vanilla_boss_gui.py 가 만듦 — 보스 도전 창 (VanillaBossPage) 의 보스 그림 글자", "fonts": fonts, "glyphs": glyphs}, fh,
                  ensure_ascii=False, indent=1)
    print("wrote", len(glyphs), "->", OUT)


if __name__ == "__main__":
    main()
