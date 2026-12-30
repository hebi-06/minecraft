#!/usr/bin/env python3
"""미스틸테인 특수 능력 「맹세하지 않은 가지」 의 3D 그림 (2026-12-30) — 무기 (weapon_c_mistilteinn) 와 같은 재질 · 같은 굽기 (weapon_cards — 면 카드).

- mistil_spear: 날아가는 흰 가지 창 (끝 +y · 넓은 면 ±x) — 쥔 곳 · 길이는 찍어 주는 값을 gear.WeaponPowers 에 적음
- mistil_halo_1 ~ 5: 등 뒤에 열리는 부서진 후광 (고리의 앞뒤 ±x · 위 +y) — 겨우살이 열매가 1 ~ 5알 맺힘 (다섯 모델이 그림 한 장을 같이 씀)
- mistil_shard_1 ~ 3: 후광이 부서질 때 날아가는 고리 조각 (바깥쪽 +y — 고리의 38도 몫, 빛살 자리만 다름)

  python3 tools/vfx_mistil.py                    # 모델 · 그림 · 아이템 정의
  python3 tools/vfx_mistil.py --preview out.png
"""
import argparse
import copy
import json
import math
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_c_mistilteinn as M  # noqa: E402
import weapon_cards  # noqa: E402
import weapon_job_skins  # noqa: E402
from weapon_c_mistilteinn import BRANCH, C, GOLD, K, L, RIM, design, leaf, pearl, thorn, twig  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg")


def spear():
    d = design("lance", "맹세하지 않은 가지")
    v = d.vox
    half = [(-22, 0.8), (-14, 2.2), (2, 2.8), (22, 3.4), (40, 4.8), (52, 4.2), (62, 2.4), (72, 0.4)]
    for y, sg, n in ((44, 1, 17), (43, -1, 17), (27, 1, 13), (26, -1, 13)):  # 거꾸로 선 가시 두 쌍 (앞 쌍은 금에 담금)
        gold = y > 40
        C.spike(v, y, sg * 2.6, sg * 150, n, 7.0, GOLD if gold else BRANCH, RIM, 1.125, light=(7, 11) if gold else (9, 13), dark=(4, 8) if gold else (6, 9))
    thorn(v, half, t=1.75, g0=0.62, drips=(2, -9, 0, -16, -4, 1), n=2)
    for y, sg, a, n in ((-6, 1, 38, 13), (-12, -1, 34, 11), (8, -1, 40, 12)):  # 갈라진 곁가지
        twig(v, y, sg * 1.6, sg * a, n, 3.2, 1.0, gold=0.7)
    for y, sg, a in ((12, 1, 62), (12, -1, 62), (-2, 1, 118), (2, -1, 118)):
        leaf(v, y, sg * 2, sg * a, 11, 5.4, 1.125, over=False)
    for y, z in ((12, 0), (30, 0), (2, 0)):
        pearl(d, y, z, 2.8 if y == 12 else 2.2, 2.5)
    return d


BERRY = [90 + 72 * i for i in range(5)]  # 열매 자리 (고리의 각 — 0 = 위 (+y) · 90 = +z)


def halo():
    d = design("lance", "부서진 후광")
    v = d.vox
    M.HALO = K.grad("mhalos", 10, "#c87c0c", "#ffb424", "#ffdc68", "#fff6c4", "#ffffff", emit=14)  # 고리는 멈춘 그림 (열매만 맥동 — 내 화면용 사본까지 두 벌이라 가볍게)
    M.halo(v, 0, 0, 17.0, 3.6, rays=15, ray=7.0, start=6, gaps=((118, 134), (322, 331)), x=1.25, long=3, base=2.0)
    for i, a in enumerate(BERRY):
        y, z = math.cos(math.radians(a)) * 15.2, math.sin(math.radians(a)) * 15.2
        K.gem(d, y, z, 3.6, 2.5, M.PEARL, emit=15, name="berry%d" % i)
    return d


def shard(start):
    d = design("lance", "부서진 후광 조각")
    M.HALO = K.grad("mhalos", 10, "#c87c0c", "#ffb424", "#ffdc68", "#fff6c4", "#ffffff", emit=14)
    M.halo(d.vox, -17, 0, 17.0, 3.6, rays=15, ray=7.0, start=start, gaps=(), x=1.25, long=2, base=2.0, only=lambda a: a <= 19 or a >= 341)
    return d


def bake(name, d, assets, drop=None):
    """모델 · 그림을 item/vfx 에 (weapon_cards 는 item/model 이름으로 만듦 → 바꿈). 돌려주는 값 = (모델, 그림들, 움직임 표, 손 자리 · 배율)"""
    model, images, mcmeta, stats = weapon_cards.build(d, name, "MMO RPG — %s (tools/vfx_mistil.py 가 만듦, 손으로 고치지 않음)" % d.title)
    model.pop("display", None)
    model["textures"] = {k: t.replace("rpg:item/model/", "rpg:item/vfx/") for k, t in model["textures"].items()}
    lo, hi = d.bounds()
    k, C0, _ = L.hand_display(d, lo, hi)
    images = {s: weapon_job_skins.unmark(im) for s, im in images.items()}
    return model, images, mcmeta, stats, (k, np.array(C0, float), lo, hi)


def write_json(path, data, tight=False):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, **({"separators": (",", ":")} if tight else {"indent": 2}))
        f.write("\n")


def install(assets):
    def put(tex, model, name):
        write_json(os.path.join(assets, "models", "item", "vfx", name + ".json"), model, tight=True)
        write_json(os.path.join(assets, "items", "vfx", name + ".json"), {"model": {"type": "minecraft:model", "model": "rpg:item/vfx/" + name}})

    def pics(name, images, mcmeta):
        p = os.path.join(assets, "textures", "item", "vfx", name)
        os.makedirs(os.path.dirname(p), exist_ok=True)
        images["0"].save(p + ".png", optimize=True)
        if "1" in images:
            images["1"].save(p + "_a.png", optimize=True)
            write_json(p + "_a.png.mcmeta", mcmeta)

    for name, make in (("mistil_spear", spear), ("mistil_halo", halo), ("mistil_shard_1", lambda: shard(0)), ("mistil_shard_2", lambda: shard(12)), ("mistil_shard_3", lambda: shard(-10))):
        d = make()
        model, images, mcmeta, stats, (k, C0, lo, hi) = bake(name, d, assets)
        pics(name, images, mcmeta)
        if name == "mistil_halo":
            for n in range(1, 6):
                m = copy.deepcopy(model)
                m["elements"] = [e for e in m["elements"] if not (e.get("name", "").startswith("berry") and int(e["name"][5]) >= n)]
                put(None, m, "%s_%d" % (name, n))
        else:
            put(None, model, name)
        print("%-13s 면 %d · 그림 %s + %s · 손 (디자인 원점) = (%.3f, %.3f, %.3f) · 1칸 = %.4f px · 디자인 y %.0f ~ %.0f z %.0f ~ %.0f" % (
            name, stats["faces"], stats["static"], stats["anim"], C0[0], C0[1], C0[2], k, lo[1], hi[1], lo[2], hi[2]))


def preview(out):
    tiles = []
    for make in (spear, halo, lambda: shard(0), lambda: shard(12), lambda: shard(-10)):
        model, img, _, st = L.build(make())
        fr = L.frames_of(model, img)
        for yaw, pitch in ((90, 0), (55, 20)):
            tiles.append(L.render(model, fr[0], yaw, pitch, 12, bg=(20, 22, 34)))
    w, h = sum(t.width for t in tiles) + 10 * len(tiles), max(t.height for t in tiles)
    sh = Image.new("RGB", (w, h), (20, 22, 34))
    x = 0
    for t in tiles:
        sh.paste(t, (x, 0))
        x += t.width + 10
    s = min(1.0, 1800.0 / w)
    sh.resize((int(w * s), int(h * s)), Image.LANCZOS).save(out)
    print(out, sh.size)


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--preview")
    a = ap.parse_args()
    if a.preview:
        preview(a.preview)
    else:
        install(ASSETS)
