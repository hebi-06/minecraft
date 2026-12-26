#!/usr/bin/env python3
"""2026-12-26 헬 「망자의 행렬」 의 헬헤임 망자 텍스처 (사용자 카드 "필드 가장자리에서 망자 병사들이 헬에게 걸어옴 — 닿으면 헬이 회복, 잡아야 함"):
북쪽 몬스터 드라우그 (rpg:draugr — 뿔 투구 · 해골 얼굴 · 사슬 갑옷 · 방패 · 서리 도끼 · 망토) 의 텍스처를 헬헤임의 망자로 다시 칠함
→ assets/mmorpg/textures/entity/rpg/bosses/hel_dead(_emissive).png (모델 · 걷기는 드라우그 그대로 — tools/pc_bosses.py 의 rpg:prop_hel_dead).
네크로맨서 망자 선원 (tools/naglfar_crew_tex.py — 독초록) 과 같은 틀.

  python3 tools/hel_dead_tex.py              # 텍스처 두 장을 씀
  python3 tools/hel_dead_tex.py --preview D  # 확인용 그림 (드라우그 · 헬헤임 망자 나란히)

칠하기 (HSV — 밝기는 거의 그대로, 같은 무늬): 회색 (갑옷 · 피부 · 뼈) → 밝은 곳은 넋빛 살 (옅은 얼음빛 — vfx_hel GHOST) · 어두운 곳은 보랏빛이 도는 검은 쇠
(헬의 쇠 — vfx_hel HEL_IRON), 갈색 (녹 · 가죽 · 나무) → 헬의 검은 천 (짙은 남보라), 청록 빛 (눈 · 서리 도끼날) → 망자의 얼음빛 혼불 (더 희게 — 빛나는 칸 _emissive 도).
들판 드라우그 (청록 서리 · 회색 쇠) 와 한눈에 구별되게 (넋처럼 창백한 몸 · 검은 천 · 흰 혼불).
"""
import colorsys
import os
import sys

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "src/main/resources/assets/mmorpg/textures/entity/rpg/monsters/draugr")
OUT = os.path.join(ROOT, "src/main/resources/assets/mmorpg/textures/entity/rpg/bosses/hel_dead")

GHOST = 212 / 360.0  # 넋빛 살 (옅은 얼음빛)
IRON = 268 / 360.0  # 헬의 검은 쇠 (보랏빛)
SHROUD = 262 / 360.0  # 헬의 검은 천 (남보라)
GLOW = 196 / 360.0  # 망자의 얼음빛 혼불


def recolor_px(r, g, b):
    h, s, v = colorsys.rgb_to_hsv(r, g, b)
    if v < 0.02:
        return r, g, b
    deg = h * 360
    if s > 0.4 and 160 <= deg <= 215:  # 청록 빛 (눈 · 서리 도끼날) → 희고 차가운 혼불
        return colorsys.hsv_to_rgb(GLOW, 0.42, min(1.0, v * 1.2 + 0.08))
    if s >= 0.22 and 8 <= deg <= 65:  # 갈색 (녹 · 가죽 · 나무) → 헬의 검은 천
        return colorsys.hsv_to_rgb(SHROUD, min(0.55, 0.3 + s * 0.4), v * 0.52)
    # 회색: 밝은 곳 = 넋빛 살 · 어두운 곳 = 보랏빛 검은 쇠 (가운데는 RGB 로 섞음)
    k = max(0.0, min(1.0, (v - 0.34) / 0.24))
    pale = colorsys.hsv_to_rgb(GHOST, min(0.3, 0.16 + s * 0.3), min(1.0, v * 1.12 + 0.06))
    iron = colorsys.hsv_to_rgb(IRON, min(0.38, 0.24 + s * 0.5), v * 0.72)
    if k >= 1:
        return pale
    if k <= 0:
        return iron
    return tuple(iron[i] + (pale[i] - iron[i]) * k for i in range(3))


def recolor(path_in, path_out):
    im = np.asarray(Image.open(path_in).convert("RGBA")).astype(np.float64) / 255.0
    out = im.copy()
    hgt, wid = im.shape[:2]
    for y in range(hgt):
        for x in range(wid):
            r, g, b, a = im[y, x]
            if a <= 0:
                continue
            out[y, x, :3] = recolor_px(r, g, b)
    img = Image.fromarray((np.clip(out, 0, 1) * 255 + 0.5).astype(np.uint8), "RGBA")
    os.makedirs(os.path.dirname(path_out), exist_ok=True)
    img.save(path_out)
    return img


def main():
    a = recolor(SRC + ".png", OUT + ".png")
    recolor(SRC + "_emissive.png", OUT + "_emissive.png")
    print("wrote", os.path.relpath(OUT + ".png", ROOT), a.size, "+ _emissive")
    if "--preview" in sys.argv:
        d = sys.argv[sys.argv.index("--preview") + 1]
        os.makedirs(d, exist_ok=True)
        src = Image.open(SRC + ".png").convert("RGBA")
        s = 6
        W, H = src.size[0] * s, src.size[1] * s
        sheet = Image.new("RGBA", (W * 2 + 8, H), (40, 40, 48, 255))
        for i, im in enumerate((src, a)):
            big = im.resize((W, H), Image.NEAREST)
            sheet.paste(big, (i * (W + 8), 0), big)
        p = os.path.join(d, "hel_dead_tex.png")
        sheet.save(p)
        print("preview", p)


if __name__ == "__main__":
    main()
