"""보스 결계 벽 그림 (BossFields.Barrier — 모드 없는 클라이언트도 아이템 표시 하나로):

사용자 2026-12-24 "원이 나오면 원대로 결계가 쳐지면 좋겠음 마크 세계경계처럼": 결계가 닫히면 싸움 원 둘레에 반투명 벽이 솟음 —
비스듬한 빗금이 위로 흘러가는 (움직이는 그림 — mcmeta) 한 장. 흰색으로 그려 보스 색으로 물들임 (아이템 모델 tints · custom_model_data 색 0).
벽 한 판 = 가로 1 : 세로 4 (BossFields 가 판 너비를 높이 / 4 로 맞춤 — 빗금이 45°), 바닥 쪽은 밝은 띠 · 위 35 % 는 흐려짐. 그림은 직접 그림 (마인크래프트 그림 아님).

만드는 것 (모드 jar 의 assets/rpg — 리소스 팩으로 그대로):
  textures/item/vfx/boss_barrier.png (+ .mcmeta) · models/item/vfx/boss_barrier.json · items/vfx/boss_barrier.json
python3 tools/boss_barrier.py
"""
import json
import math
import os

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg")
W, H = 32, 128          # 한 장 (가로 1 : 세로 4)
PERIOD = 16             # 빗금 사이 (텍셀)
FRAMES = PERIOD         # 한 칸씩 흘러 한 바퀴
FRAME_TIME = 2


def smoothstep(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def frame(k):
    x = np.arange(W)[None, :].astype(np.float32) + 0.5
    yb = (H - 1 - np.arange(H))[:, None].astype(np.float32) + 0.5   # 바닥에서 높이
    h = yb / H
    d = np.mod(x + yb - k, PERIOD)
    t = np.minimum(d, PERIOD - d)                                      # 빗금 가운데까지
    stripe = np.clip(1 - t / 2.6, 0, 1) ** 1.3
    a = 0.12 + 0.56 * stripe
    a = a + 0.55 * np.clip(1 - yb / 18.0, 0, 1) ** 2                   # 바닥 쪽 밝은 띠
    a = np.where(yb < 1.5, 0.95, a)                                    # 땅에 닿는 가는 줄
    a = a * (1 - smoothstep(0.62, 1.0, h))                             # 위로 흐려짐
    a = np.clip(a, 0, 1)
    img = np.zeros((H, W, 4), dtype=np.uint8)
    img[..., :3] = 255
    img[..., 3] = (a * 255 + 0.5).astype(np.uint8)
    return img


def main():
    tex = os.path.join(ASSETS, "textures", "item", "vfx")
    os.makedirs(tex, exist_ok=True)
    sheet = np.concatenate([frame(k) for k in range(FRAMES)], axis=0)
    Image.fromarray(sheet, "RGBA").save(os.path.join(tex, "boss_barrier.png"))
    json.dump({"animation": {"frametime": FRAME_TIME, "interpolate": True, "width": W, "height": H}},
              open(os.path.join(tex, "boss_barrier.png.mcmeta"), "w", encoding="utf-8"), indent=2)
    face = lambda uv: {"uv": uv, "texture": "#t", "tintindex": 0}
    model = {
        "credit": "tools/boss_barrier.py — 보스 결계 벽 (빗금이 흐르는 반투명 판, 앞뒤 두 면 · 보스 색 tint 0)",
        "textures": {"t": "rpg:item/vfx/boss_barrier", "particle": "rpg:item/vfx/boss_barrier"},
        "elements": [{"from": [0, 0, 8], "to": [16, 16, 8], "shade": False,
                      "faces": {"south": face([0, 0, 16, 16]), "north": face([16, 0, 0, 16])}}],
    }
    mdir = os.path.join(ASSETS, "models", "item", "vfx")
    os.makedirs(mdir, exist_ok=True)
    json.dump(model, open(os.path.join(mdir, "boss_barrier.json"), "w", encoding="utf-8"), indent=1, ensure_ascii=False)
    idir = os.path.join(ASSETS, "items", "vfx")
    os.makedirs(idir, exist_ok=True)
    item = {"model": {"type": "minecraft:model", "model": "rpg:item/vfx/boss_barrier",
                      "tints": [{"type": "minecraft:custom_model_data", "index": 0, "default": 16777215}]}}
    json.dump(item, open(os.path.join(idir, "boss_barrier.json"), "w", encoding="utf-8"), indent=2)
    print("boss barrier", sheet.shape)


if __name__ == "__main__":
    main()
