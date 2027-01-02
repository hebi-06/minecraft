#!/usr/bin/env python3
"""무기 컨셉 자리표 그림 (2026-12-11 — 무기 디자인은 사용자가 Claude Design 에서 만듦, 이것은 그 전까지의 자리표).

컨셉 × 종류마다 그 등급의 지금 무기 모델 (tools/weapon_models.py 가 만든 것) 을 parent 로 한 자식 모델 + 컨셉 색으로 바꾼 텍스처.
모양은 그 종류 · 그 등급의 예전 디자인 그대로이고 색만 컨셉 색 (rules_more.json WEAPON_CONCEPTS.concepts.<키>.rgb).

  python3 tools/weapon_concept_art.py                  # 만듦 — weapon_models.py 를 돌렸으면 그 뒤에 다시 돌림 (그 도구가 models/item/model · textures/item/model 을 비움)
  python3 tools/weapon_concept_art.py --only abyss     # 그 컨셉만 (새 디자인을 넣을 때 — 다른 파일은 건드리지 않음)
  python3 tools/weapon_concept_art.py --check          # 다시 만들어도 지금 파일과 같은지 (다르면 종료 코드 1)
  python3 tools/weapon_concept_art.py --preview out.png  # 컨셉 (줄) × 종류 (칸) 아이콘 표

만드는 것 (src/main/resources/assets/rpg):
  textures/item/model/<종류>_c_<컨셉>.png (+ .mcmeta)   그 등급 디자인의 텍스처를 컨셉 색으로 (맥동 프레임 · 반투명 그대로)
  models/item/model/<종류>_c_<컨셉>.json               {"parent": "rpg:item/model/<그 등급 디자인>", "textures": {"0": …}} — 상자 · 손 자세는 부모 것
  textures/item/<종류>/<종류>_<컨셉>.png                아이콘 (그 등급 디자인의 아이콘을 컨셉 색으로)
  models/item/<종류>_<컨셉>.json                       아이콘 모델
  items/<종류>_<컨셉>_l<레벨>.json                      아이템 정의 (가방 · 땅 · 액자 = 아이콘, 손 = 입체 모델) — 레벨 단계마다 같은 그림

모양부터 새로 그린 컨셉 (STYLES — 레바테인, 2026-12-12 사용자 "칠하지만 말고 새로 디자인 하라는 뜻인데" · 2026-12-29 "무기 디자인 새로 하나 씩 뽑자" 부터
컨셉마다 하나씩 tools/weapon_c_<컨셉>.py): 자식 모델 · 색 바꾸기 대신 그 도구가 만든 통째 모델 · 텍스처 · 아이콘 (그 종류의 초월 디자인에서는 손 자세만 빌림).
2026-12-29 부터의 디자인 (CARDS) 은 면을 줄여 구움 (tools/weapon_cards.py — 그림 둘: <이름>.png 한 장짜리 · <이름>_a.png 움직이는 칸).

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
import weapon_c_abyss  # noqa: E402
import weapon_c_bamboo  # noqa: E402
import weapon_c_bluesteel  # noqa: E402
import weapon_c_coral  # noqa: E402
import weapon_c_field  # noqa: E402
import weapon_c_flame  # noqa: E402
import weapon_c_frost  # noqa: E402
import weapon_c_gold  # noqa: E402
import weapon_c_granite  # noqa: E402
import weapon_c_ice  # noqa: E402
import weapon_c_iron  # noqa: E402
import weapon_c_lava  # noqa: E402
import weapon_c_mistilteinn  # noqa: E402
import weapon_c_redsand  # noqa: E402
import weapon_c_riftstone  # noqa: E402
import weapon_c_rune  # noqa: E402
import weapon_c_scorpion  # noqa: E402
import weapon_c_snowflake  # noqa: E402
import weapon_c_starsteel  # noqa: E402
import weapon_c_steel  # noqa: E402
import weapon_c_thunder  # noqa: E402
import weapon_c_tide  # noqa: E402
import weapon_c_trainee  # noqa: E402
import weapon_c_void  # noqa: E402
import weapon_c_voidstone  # noqa: E402
import weapon_c_volcanic  # noqa: E402
import weapon_c_wolfbone  # noqa: E402
import weapon_c_worldtree  # noqa: E402
import weapon_cards  # noqa: E402
import weapon_laevateinn  # noqa: E402
import weapon_tomes  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ART = os.path.join(ROOT, "tools", "weapon_art")
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg")
RULES = os.path.join(ROOT, "core", "src", "main", "resources", "mmorpg")

# 진짜 디자인이 있는 컨셉 무기 ("<종류>_<컨셉>" → tools/weapon_art 의 디자인 이름) — 지금은 없음 (모두 자리표)
DESIGNS = {}

# 모양부터 새로 그린 컨셉 (컨셉 키 → 종류마다 디자인을 만드는 함수들) — 2026-12-12 레바테인 (tools/weapon_laevateinn.py)
CARDS = {
    "abyss": weapon_c_abyss, "worldtree": weapon_c_worldtree, "starsteel": weapon_c_starsteel, "rune": weapon_c_rune, "gold": weapon_c_gold,
    "bluesteel": weapon_c_bluesteel, "scorpion": weapon_c_scorpion, "tide": weapon_c_tide, "thunder": weapon_c_thunder,
    "frost": weapon_c_frost, "snowflake": weapon_c_snowflake, "flame": weapon_c_flame, "void": weapon_c_void,
    "trainee": weapon_c_trainee, "iron": weapon_c_iron, "field": weapon_c_field, "redsand": weapon_c_redsand,
    "coral": weapon_c_coral, "bamboo": weapon_c_bamboo, "steel": weapon_c_steel, "wolfbone": weapon_c_wolfbone,
    "ice": weapon_c_ice, "volcanic": weapon_c_volcanic, "lava": weapon_c_lava,
    "riftstone": weapon_c_riftstone, "voidstone": weapon_c_voidstone, "granite": weapon_c_granite,
    "mistilteinn": weapon_c_mistilteinn,
}
# (CARDS = 면을 줄여 굽는 컨셉 (2026-12-29 부터) → 그 도구 (DESIGNS · icon — 그 컨셉의 색으로 찍는 아이콘))
STYLES = {"laevateinn": weapon_laevateinn.DESIGNS, **{k: m.DESIGNS for k, m in CARDS.items()}}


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


def concept_weapons(only_types=None):
    """[(종류, 컨셉 키, 컨셉, [레벨])] — core WeaponConcepts.allIds 와 같은 차례. only_types = 그 종류만"""
    base, more = rules()
    cfg = more["WEAPON_CONCEPTS"]
    types = all_types(base, more)
    only = cfg.get("typeOnly", {})
    out = []
    for key in cfg["order"]:
        c = cfg["concepts"][key]
        for t in types:
            if (t in only and key not in only[t]) or (only_types and t not in only_types):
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


def build_tome(assets, key, c):
    """2027-01-02 마법책 (tools/weapon_tomes.py): 모든 컨셉이 제 책 한 권 — 예전 디자인이 없는 종류라 손 자세도 그 도구가 정함"""
    return build_cards(assets, "tome", key, c, weapon_tomes.TOMES[key](), weapon_tomes.__name__, lambda: weapon_tomes.icon_of(weapon_tomes.TOMES[key]))


def build_cards(assets, wtype, key, c, design, tool=None, icon=None):
    """2026-12-29 부터의 새 디자인: 모델 (면 카드) · 그림 둘 · 아이콘"""
    import weapon_job_skins  # (self_mark_guard 표시와 우연히 같은 색을 피함)
    name = "%s_c_%s" % (wtype, key)
    model, images, mcmeta, stats = weapon_cards.build(
        design, name, "MMO RPG — %s %s (tools/%s.py 가 만듦, 손으로 고치지 않음)" % (c["name"], wtype, tool or CARDS[key].__name__))
    tex = os.path.join(assets, "textures", "item", "model", name)
    os.makedirs(os.path.dirname(tex), exist_ok=True)
    for f in (tex + ".png.mcmeta", tex + "_a.png", tex + "_a.png.mcmeta"):  # (자리표의 움직이는 그림 표가 남지 않게)
        if os.path.exists(f):
            os.remove(f)
    weapon_job_skins.unmark(images["0"]).save(tex + ".png", optimize=True)
    if "1" in images:
        weapon_job_skins.unmark(images["1"]).save(tex + "_a.png", optimize=True)
        write_json(tex + "_a.png.mcmeta", mcmeta)
    model_path = os.path.join(assets, "models", "item", "model", name + ".json")
    os.makedirs(os.path.dirname(model_path), exist_ok=True)
    with open(model_path, "w", encoding="utf-8") as f:
        json.dump(model, f, ensure_ascii=False, separators=(",", ":"))
        f.write("\n")
    print("%-22s 면 %4d · 그림 %s + %s" % (name, stats["faces"], stats["static"], stats["anim"]))
    if icon:
        return weapon_job_skins.unmark(icon())
    whole, strip, _, _ = weapon_laevateinn.build(design)
    return weapon_job_skins.unmark(CARDS[key].icon(whole, weapon_laevateinn.frames_of(whole, strip)[0], design))


def build(assets, report=None, only=None, types=None):
    meta = json.load(open(os.path.join(ART, "designs.json"), encoding="utf-8"))
    src_assets = ASSETS  # 부모 모델 · 원본 텍스처는 늘 진짜 자리에서 읽음
    n_items = n_designs = 0
    for wtype, key, c, levels in concept_weapons(types):
        if only and key not in only:
            continue
        name = "%s_%s" % (wtype, key)
        real = DESIGNS.get(name)
        if wtype == "tome":
            icon = build_tome(assets, key, c)
            hand_model = "rpg:item/model/tome_c_" + key
            n_designs += 1
        elif real:
            hand_model = "rpg:item/model/" + real
            icon_src = Image.open(os.path.join(ART, real + ".icon.png")).convert("RGBA")
            icon = icon_src
        else:
            design, old_id = base_design(meta, wtype, c["grade"])
            if design is None:  # 마검은 예전 초월 디자인뿐 (2026-12-30 레바테인이 초월에서 내려감)
                design, old_id = base_design(meta, wtype, "transcend")
            if design is None:
                raise SystemExit("그 종류 · 등급의 디자인이 없음: %s %s" % (wtype, c["grade"]))
            tex = os.path.join(src_assets, "textures", "item", "model", design + ".png")
            out_name = "%s_c_%s" % (wtype, key)
            out_tex = os.path.join(assets, "textures", "item", "model", out_name + ".png")
            os.makedirs(os.path.dirname(out_tex), exist_ok=True)
            icon_src = Image.open(os.path.join(ART, design + ".icon.png"))  # (아이템마다 놓인 아이콘과 같은 그림)
            if key in CARDS:
                icon = build_cards(assets, wtype, key, c, STYLES[key][wtype]())
            elif key in STYLES:
                # 새 디자인 (모양부터 새로): 통째 모델 · 텍스처 · 모델에서 찍은 아이콘
                new_design = STYLES[key][wtype]()
                model, strip, mcmeta, _ = weapon_laevateinn.build(new_design)
                strip.save(out_tex)
                write_json(out_tex + ".mcmeta", mcmeta)
                model_path = os.path.join(assets, "models", "item", "model", out_name + ".json")
                os.makedirs(os.path.dirname(model_path), exist_ok=True)
                with open(model_path, "w", encoding="utf-8") as f:
                    json.dump(model, f, ensure_ascii=False, separators=(",", ":"))
                    f.write("\n")
                icon = weapon_laevateinn.icon(model, weapon_laevateinn.frames_of(model, strip)[0], new_design)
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
    tome = rules()[1].get("TYPE_ONLY", {}).get("tome")
    if tome and not only:
        n_items += weapon_tomes.write_legacy(assets, tome)
    return n_designs, n_items


def files_of(root):
    out = {}
    for pat in ("textures/item/model/*_c_*", "models/item/model/*_c_*.json", "textures/item/*/*.png", "models/item/*.json", "items/*.json"):
        for f in glob.glob(os.path.join(root, pat)):
            out[os.path.relpath(f, root)] = f
    return out


def same_file(a, b):
    """같은 파일인지 — 그림은 픽셀로 (Pillow 판이 다르면 픽셀이 같아도 압축된 바이트가 다름 — tools/png_keep_same.py)"""
    if open(a, "rb").read() == open(b, "rb").read():
        return True
    if not a.endswith(".png"):
        return False
    import png_keep_same
    return png_keep_same.same_pixels(Image.open(a), Image.open(b))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--only", nargs="+", help="컨셉 키 — 그 컨셉만")
    ap.add_argument("--types", nargs="+", help="무기 종류 — 그 종류만")
    ap.add_argument("--preview")
    args = ap.parse_args()
    if args.check:
        tmp = tempfile.mkdtemp(prefix="wconcept")
        try:
            build(tmp, only=args.only, types=args.types)
            bad = []
            for rel, f in sorted(files_of(tmp).items()):
                cur = os.path.join(ASSETS, rel)
                if not os.path.exists(cur) or not same_file(cur, f):
                    bad.append(rel)
            if bad:
                print("다름 %d: %s" % (len(bad), ", ".join(bad[:8])))
                sys.exit(1)
            print("같음 (%d 파일)" % len(files_of(tmp)))
        finally:
            shutil.rmtree(tmp, ignore_errors=True)
        return
    report = []
    n_designs, n_items = build(ASSETS, report, args.only, args.types)
    print("디자인 %d · 아이템 정의 %d" % (n_designs, n_items))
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
