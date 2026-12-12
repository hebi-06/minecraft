#!/usr/bin/env python3
"""무기 컨셉 자리표 그림 (2026-12-11 — 무기 디자인은 사용자가 Claude Design 에서 만듦, 이것은 그 전까지의 자리표).

컨셉 × 종류마다 그 등급의 지금 무기 모델 (tools/weapon_models.py 가 만든 것) 을 parent 로 한 자식 모델 + 컨셉 색으로 바꾼 텍스처.
모양은 그 종류 · 그 등급의 예전 디자인 그대로이고 색만 컨셉 색 (rules_more.json WEAPON_CONCEPTS.concepts.<키>.rgb).

  python3 tools/weapon_concept_art.py                  # 만듦 — weapon_models.py 를 돌렸으면 그 뒤에 다시 돌림 (그 도구가 models/item/model · textures/item/model 을 비움)
  python3 tools/weapon_concept_art.py --check          # 다시 만들어도 지금 파일과 같은지 (다르면 종료 코드 1)
  python3 tools/weapon_concept_art.py --preview out.png  # 컨셉 (줄) × 종류 (칸) 아이콘 표

만드는 것 (src/main/resources/assets/rpg):
  textures/item/model/<종류>_c_<컨셉>.png (+ .mcmeta)   그 등급 디자인의 텍스처를 컨셉 색으로 (맥동 프레임 · 반투명 그대로)
  models/item/model/<종류>_c_<컨셉>.json               {"parent": "rpg:item/model/<그 등급 디자인>", "textures": {"0": …}} — 상자 · 손 자세는 부모 것
  textures/item/<종류>/<종류>_<컨셉>.png                아이콘 (그 등급 디자인의 아이콘을 컨셉 색으로)
  models/item/<종류>_<컨셉>.json                       아이콘 모델
  items/<종류>_<컨셉>_l<레벨>.json                      아이템 정의 (가방 · 땅 · 액자 = 아이콘, 손 = 입체 모델) — 레벨 단계마다 같은 그림

재질을 새로 칠하는 컨셉 (STYLES — 지금은 레바테인): 자식 모델 · 색 바꾸기 대신 tools/weapon_ember_style.py 가 만든 통째 모델 · 텍스처 · 아이콘.

색 바꾸기: 칸마다 재질을 나눔 — 색이 있는 칸 (날의 빛 · 보석 · 장식) 은 밝기를 컨셉 색 띠 (어두운 색 → 본색 → 밝은 색) 로, 쇠 (채도 낮은 칸) 는 밝기는 두고
컨셉 색을 조금 섞고, 나무 · 가죽 · 아주 어두운 칸은 그대로. 알파는 그대로.

진짜 디자인이 오면: tools/weapon_art 에 디자인을 넣고 (weapon_pack_import.py) 이 도구의 DESIGNS 에 "<종류>_<컨셉>": "<디자인 이름>" 을 적으면 그 무기는
자리표 대신 그 디자인 (models/item/model/<디자인>.json · 아이콘 <디자인>.icon.png) 을 씀.
"""
import argparse
import glob
import json
import os
import re
import shutil
import sys
import tempfile

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_ember_style  # noqa: E402
import weapon_laevateinn  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ART = os.path.join(ROOT, "tools", "weapon_art")
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg")
RULES = os.path.join(ROOT, "core", "src", "main", "resources", "mmorpg")

# 진짜 디자인이 있는 컨셉 무기 ("<종류>_<컨셉>" → tools/weapon_art 의 디자인 이름) — 지금은 없음 (모두 자리표)
DESIGNS = {}

# 재질을 새로 칠하는 컨셉 (컨셉 키 → 방법) — 2026-12-12 레바테인 = 검은 날 · 붉게 달아오른 결 (사용자 "레바테인 컨셉의 디자인 이런 느낌으로 할거임",
# tools/weapon_ember_style.py): 모양은 그 종류의 초월 디자인 그대로, 면마다 텍스처 자리를 새로 잡은 모델 (부모 없이 통째) + 맥동하는 결 텍스처 + 다시 칠한 아이콘
STYLES = {"laevateinn": "ember"}


def rules():
    base = json.load(open(os.path.join(RULES, "rules.json"), encoding="utf-8"))
    more = json.load(open(os.path.join(RULES, "rules_more.json"), encoding="utf-8"))
    return base, more


def all_types(base, more):
    """core Weapons.allTypes: TYPE_ORDER, 그다음 TYPE_ONLY 의 종류 (덧붙임 규칙이 같은 키를 덮음)"""
    out = list(base["TYPE_ORDER"])
    only = dict(base.get("TYPE_ONLY", {}))
    only.update(more.get("TYPE_ONLY", {}))
    for t in only:
        if t not in out and not t.startswith("_"):
            out.append(t)
    return out


def concept_weapons():
    """[(종류, 컨셉 키, 컨셉, [레벨])] — core WeaponConcepts.allIds 와 같은 차례"""
    base, more = rules()
    cfg = more["WEAPON_CONCEPTS"]
    types = all_types(base, more)
    only = cfg.get("typeOnly", {})
    out = []
    for key in cfg["order"]:
        c = cfg["concepts"][key]
        for t in types:
            if t in only and key not in only[t]:
                continue
            out.append((t, key, c, sorted(int(l) for l in c["levels"])))
    return out


def base_design(meta, wtype, grade):
    """그 종류 · 등급의 예전 디자인 (designs.json weapons: rpg:<종류>_l<레벨>_<등급> → 디자인)"""
    pat = re.compile(r"^rpg:%s_l\d+_%s$" % (re.escape(wtype), re.escape(grade)))
    for wid in sorted(meta["weapons"]):
        if pat.match(wid):
            return meta["weapons"][wid], wid[len("rpg:"):]
    return None, None


def ramp(rgb):
    """밝기 0 ~ 1 → 색: 어두운 색 → 본색 → 밝은 색"""
    c = np.array(rgb, dtype=np.float32)
    xs = np.array([0.0, 0.5, 0.8, 1.0], dtype=np.float32)
    cols = np.stack([c * 0.2, c * 0.82, c, c + (255 - c) * 0.72])
    return xs, cols


def recolor(img, rgb):
    """컨셉 색으로 (재질마다 — 위 설명). 알파 그대로"""
    a = np.asarray(img.convert("RGBA")).astype(np.float32)
    r, g, b = a[..., 0], a[..., 1], a[..., 2]
    mx = np.maximum(np.maximum(r, g), b)
    mn = np.minimum(np.minimum(r, g), b)
    v = mx / 255.0
    s = np.where(mx > 0, (mx - mn) / np.maximum(mx, 1), 0)
    # 색상 (도)
    d = np.maximum(mx - mn, 1e-6)
    h = np.where(mx == r, ((g - b) / d) % 6, np.where(mx == g, (b - r) / d + 2, (r - g) / d + 4)) * 60.0
    lum = np.clip((0.299 * r + 0.587 * g + 0.114 * b) / 255.0 * 1.08, 0, 1)
    dark = v < 0.08
    metal = (~dark) & (s < 0.18)
    wood = (~dark) & (~metal) & (h >= 16) & (h < 48) & (v < 0.5)
    accent = (~dark) & (~metal) & (~wood)
    xs, cols = ramp(rgb)
    ramped = np.stack([np.interp(lum, xs, cols[:, i]) for i in range(3)], axis=-1)
    out = a.copy()
    out[..., :3] = np.where(accent[..., None], ramped, out[..., :3])
    k = 0.42  # 쇠: 밝기는 두고 컨셉 색을 조금
    out[..., :3] = np.where(metal[..., None], a[..., :3] * (1 - k) + ramped * k, out[..., :3])
    return Image.fromarray(np.clip(np.rint(out), 0, 255).astype(np.uint8), "RGBA")


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
        f.write("\n")


def item_definition(icon_model, hand_model):
    """weapon_models.py item_definition 과 같은 모양"""
    return {"model": {"type": "minecraft:select", "property": "minecraft:display_context",
                      "cases": [{"when": ["gui", "ground", "fixed", "head", "on_shelf"], "model": {"type": "minecraft:model", "model": icon_model}}],
                      "fallback": {"type": "minecraft:model", "model": hand_model}}}


def build(assets, report=None):
    meta = json.load(open(os.path.join(ART, "designs.json"), encoding="utf-8"))
    src_assets = ASSETS  # 부모 모델 · 원본 텍스처는 늘 진짜 자리에서 읽음
    n_items = n_designs = 0
    for wtype, key, c, levels in concept_weapons():
        name = "%s_%s" % (wtype, key)
        real = DESIGNS.get(name)
        if real:
            hand_model = "rpg:item/model/" + real
            icon_src = Image.open(os.path.join(ART, real + ".icon.png")).convert("RGBA")
            icon = icon_src
        else:
            design, old_id = base_design(meta, wtype, c["grade"])
            if design is None:
                raise SystemExit("그 종류 · 등급의 디자인이 없음: %s %s" % (wtype, c["grade"]))
            tex = os.path.join(src_assets, "textures", "item", "model", design + ".png")
            out_name = "%s_c_%s" % (wtype, key)
            out_tex = os.path.join(assets, "textures", "item", "model", out_name + ".png")
            os.makedirs(os.path.dirname(out_tex), exist_ok=True)
            icon_src = Image.open(os.path.join(ART, design + ".icon.png"))  # (아이템마다 놓인 아이콘과 같은 그림)
            if STYLES.get(key) == "ember" and wtype in weapon_laevateinn.DESIGNS:
                # 2026-12-12 새 디자인 (모양부터 새로 — tools/weapon_laevateinn.py): 통째 모델 · 텍스처 · 모델에서 찍은 아이콘
                new_design = weapon_laevateinn.DESIGNS[wtype]()
                model, strip, mcmeta, _ = weapon_laevateinn.build(new_design)
                strip.save(out_tex)
                write_json(out_tex + ".mcmeta", mcmeta)
                model_path = os.path.join(assets, "models", "item", "model", out_name + ".json")
                os.makedirs(os.path.dirname(model_path), exist_ok=True)
                with open(model_path, "w", encoding="utf-8") as f:
                    json.dump(model, f, ensure_ascii=False, separators=(",", ":"))
                    f.write("\n")
                icon = weapon_laevateinn.icon(model, weapon_laevateinn.frames_of(model, strip)[0], new_design)
            elif STYLES.get(key) == "ember":
                # 재질을 새로 칠함: 모양 (상자 · 손 자세) 은 그 디자인 그대로, 면의 텍스처 자리 · 텍스처 · 아이콘은 새로
                seed = weapon_ember_style.seed_of(wtype)
                model, strip, mcmeta, _ = weapon_ember_style.build(design, seed, src_assets)
                model["textures"] = {"0": "rpg:item/model/" + out_name, "particle": "rpg:item/model/" + out_name}
                strip.save(out_tex)
                write_json(out_tex + ".mcmeta", mcmeta)
                model_path = os.path.join(assets, "models", "item", "model", out_name + ".json")
                os.makedirs(os.path.dirname(model_path), exist_ok=True)
                with open(model_path, "w", encoding="utf-8") as f:
                    json.dump(model, f, ensure_ascii=False, separators=(",", ":"))
                    f.write("\n")
                icon = weapon_ember_style.paint_icon(icon_src, seed)
            else:
                recolor(Image.open(tex), c["rgb"]).save(out_tex)
                if os.path.exists(tex + ".mcmeta"):
                    shutil.copyfile(tex + ".mcmeta", out_tex + ".mcmeta")
                write_json(os.path.join(assets, "models", "item", "model", out_name + ".json"),
                           {"parent": "rpg:item/model/" + design,
                            "textures": {"0": "rpg:item/model/" + out_name, "particle": "rpg:item/model/" + out_name}})
                icon = recolor(icon_src, c["rgb"])
            hand_model = "rpg:item/model/" + out_name
            n_designs += 1
        icon_path = os.path.join(assets, "textures", "item", wtype, name + ".png")
        os.makedirs(os.path.dirname(icon_path), exist_ok=True)
        icon.save(icon_path)
        write_json(os.path.join(assets, "models", "item", name + ".json"),
                   {"parent": "minecraft:item/handheld", "textures": {"layer0": "rpg:item/%s/%s" % (wtype, name)}})
        for level in levels:
            write_json(os.path.join(assets, "items", "%s_l%d.json" % (name, level)), item_definition("rpg:item/" + name, hand_model))
            n_items += 1
        if report is not None:
            report.append((wtype, key, icon))
    return n_designs, n_items


def files_of(root):
    out = {}
    for pat in ("textures/item/model/*_c_*", "models/item/model/*_c_*.json", "textures/item/*/*.png", "models/item/*.json", "items/*.json"):
        for f in glob.glob(os.path.join(root, pat)):
            out[os.path.relpath(f, root)] = f
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--preview")
    args = ap.parse_args()
    if args.check:
        tmp = tempfile.mkdtemp(prefix="wconcept")
        try:
            build(tmp)
            bad = []
            for rel, f in sorted(files_of(tmp).items()):
                cur = os.path.join(ASSETS, rel)
                if not os.path.exists(cur) or open(cur, "rb").read() != open(f, "rb").read():
                    bad.append(rel)
            if bad:
                print("다름 %d: %s" % (len(bad), ", ".join(bad[:8])))
                sys.exit(1)
            print("같음 (%d 파일)" % len(files_of(tmp)))
        finally:
            shutil.rmtree(tmp, ignore_errors=True)
        return
    report = []
    n_designs, n_items = build(ASSETS, report)
    print("자리표 디자인 %d · 아이템 정의 %d" % (n_designs, n_items))
    if args.preview:
        keys = []
        types = []
        for t, k, _ in report:
            if k not in keys:
                keys.append(k)
            if t not in types:
                types.append(t)
        cell = 68
        sheet = Image.new("RGBA", (len(types) * cell + 8, len(keys) * cell + 8), (38, 40, 48, 255))
        for t, k, icon in report:
            big = icon.resize((64, 64), Image.NEAREST)
            sheet.alpha_composite(big, (6 + types.index(t) * cell, 6 + keys.index(k) * cell))
        sheet.save(args.preview)
        print("preview", args.preview, sheet.size, "rows", keys, "cols", types)


if __name__ == "__main__":
    main()
