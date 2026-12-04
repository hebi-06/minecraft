#!/usr/bin/env python3
"""2026-12-04 일반 보스를 PC 모델 (디자인 캔버스 「Mobile mark weapon design」 project/pc) 로 바꿈 — tools/boss_art/<키>/ (tools/pc_boss_export.mjs 가 뽑은
모델 · 동작 (캔버스 + tools/pc_anims/<키>.mjs 새 동작) · 색 · 발광 텍스처) 를 게임 자원으로 옮김 (tools/more_monsters.py 가 끝에 부름 — 애드온 엔티티를 다시 옮겨도 남게).

- 모델 geometry.rpg.boss.<키>: 상자 UV → 면 UV (캔버스 텍스처는 소수 크기를 올림으로 칠함 · 베드락 상자 UV 는 내림 — 그대로 두면 칸이 어긋남).
  회전 상자 가운데 자바 아이템 모델 (모드 없는 클라이언트) 의 22.5° 단위로 맞추면 0.75 px 넘게 어긋나는 것 (두 축 · 45° 넘음 포함) 은
  같은 (뼈 · 회전 · 회전 중심) 끼리 자식 뼈로 (뼈 회전 = 상자 회전 — 두 클라이언트 모두 정확). 나머지는 tools/vanilla_models.py 가 22.5° 로 맞춤.
- 동작 animation.rpg.boss.<키>.<이름>: 모듈 (Boss*.java) 이 부르는 이름 · 엔진 평타 (설정 melee.anim, 없으면 slash) 가 모두 있어야 함 (없으면 멈춤).
- 텍스처 assets/mmorpg/textures/entity/rpg/bosses/<키>.png (투명 칸 = 찢어진 천 — 자르기) + _emissive.png (발광 텍스처 그대로).
- 크기: core rules BOSSES.<키>.scale · box → entities.json 행동 (minecraft:scale · collision_box — 보스와 분신).

  python3 tools/pc_bosses.py            # 옮기기 (PC 로 바꾼 보스 모두)
  python3 tools/pc_bosses.py --check    # 쓰지 않고 숫자만
"""
import argparse
import json
import math
import os
import re
import shutil
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import geo_tex  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "src", "main", "resources")
MM = os.path.join(RES, "assets", "mmorpg")
CORE = os.path.join(ROOT, "core", "src", "main", "resources", "mmorpg")
ART = os.path.join(ROOT, "tools", "boss_art")
JAVA = os.path.join(ROOT, "src", "main", "java", "mmorpg", "fabric", "boss")

# PC 로 바꾼 보스: 키 → 모듈 파일 · 늘 트는 동작 · 분신 (같은 모델을 쓰는 다른 엔티티 — 동작 · 늘 트는 동작)
PC = {
    "scarecrow_king": {
        "java": "BossScarecrow.java",
        "animate": ["idle", "walk", "hurt"],
        "others": {"rpg:decoy_scarecrow_king": {"animations": ["idle", "no_crow", "appear", "hurt"], "animate": ["idle", "no_crow", "hurt"]}},
    },
}

SNAP_PX = 0.75


def load(p):
    with open(p, encoding="utf-8") as fh:
        return json.load(fh)


def write_json(p, d, indent=None):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8") as fh:
        json.dump(d, fh, ensure_ascii=False, indent=indent, separators=None if indent else (",", ":"))
        fh.write("\n")


def snap_err(c):
    """회전 상자를 자바 아이템 모델 (한 축 · 22.5° 단위 · ±45°) 로 맞출 때 가장 먼 모서리가 움직이는 거리 (px). 맞출 수 없으면 inf"""
    r = c.get("rotation")
    nz = [(i, float(a)) for i, a in enumerate(r) if abs(float(a)) > 1e-9]
    if len(nz) != 1:
        return math.inf
    i, a = nz[0]
    sn = min(geo_tex.ALLOWED_ANGLES, key=lambda x: abs(x - a))
    if abs(a - sn) > 11.25 + 1e-6:
        return math.inf
    s = c["size"]
    half = 0.5 * math.hypot(*[s[j] for j in range(3) if j != i])
    return math.radians(abs(a - sn)) * half


def face_uv(c):
    """상자 UV [u, v] → 면 UV (크기는 올림 — 캔버스 pc-tex.js 의 칠한 자리), 베드락 면 UV 뜻 (위 · 아래는 뒤집혀 저장)"""
    u, v = c["uv"]
    w, h, d = (math.ceil(x - 1e-9) for x in c["size"])
    f = geo_tex.box_faces(u, v, (w, h, d), False)
    return {k: {"uv": [a, b], "uv_size": [cw, ch]} for k, (a, b, cw, ch) in f.items()}


def convert(geo):
    """캔버스 모델 → 게임 모델: 면 UV · 맞출 수 없는 회전 상자를 자식 뼈로. (자식 뼈 수, 맞추는 회전 상자 수, 가장 큰 어긋남 px)"""
    bones = []
    kids = 0
    snapped = 0
    worst = 0.0
    for b in geo["bones"]:
        keep = []
        groups = {}
        for c in b.get("cubes") or []:
            c = dict(c)
            if isinstance(c.get("uv"), list):
                c["uv"] = face_uv(c)
            r = c.get("rotation")
            if r and any(abs(float(x)) > 1e-9 for x in r):
                e = snap_err(c)
                if e <= SNAP_PX:
                    snapped += 1
                    worst = max(worst, e)
                    keep.append(c)
                    continue
                key = (tuple(round(float(x), 4) for x in r), tuple(round(float(x), 4) for x in c["pivot"]))
                g = groups.setdefault(key, [])
                c.pop("rotation")
                c.pop("pivot")
                g.append(c)
                continue
            keep.append(c)
        nb = dict(b)
        nb["cubes"] = keep
        bones.append(nb)
        for n, ((rot, piv), cubes) in enumerate(groups.items()):
            bones.append({"name": f"{b['name']}__r{n}", "parent": b["name"], "pivot": list(piv), "rotation": list(rot), "cubes": cubes})
            kids += 1
    geo["bones"] = bones
    return kids, snapped, worst


def needed(key, cfg, boss):
    """모듈이 부르는 동작 이름 (anim(…, "이름" …)) + 엔진 평타"""
    src = open(os.path.join(JAVA, cfg["java"]), encoding="utf-8").read()
    names = set(re.findall(r'\banim\(\s*\w+\s*,\s*"([a-z_0-9]+)"', src))
    if boss.get("melee") is not None:
        names.add(boss["melee"].get("anim", "slash"))
    return names


def install(key, cfg, rules, ents, rend, check):
    boss = rules["BOSSES"][key]
    d = os.path.join(ART, key)
    geo = load(os.path.join(d, f"{key}.geo.json"))["minecraft:geometry"][0]
    gid = f"geometry.rpg.boss.{key}"
    geo["description"]["identifier"] = gid
    kids, snapped, worst = convert(geo)
    src = load(os.path.join(d, f"{key}.animation.json"))["animations"]
    pre_src = f"animation.rpg.{key}."
    pre = f"animation.rpg.boss.{key}."
    anims = {}
    for full, a in src.items():
        if not full.startswith(pre_src):
            raise SystemExit(f"{key}: 동작 이름이 {pre_src}… 가 아님: {full}")
        anims[full[len(pre_src):]] = a
    names = {b["name"] for b in geo["bones"]}
    for n, a in anims.items():
        for bn in (a.get("bones") or {}):
            if bn not in names:
                raise SystemExit(f"{key}.{n}: 모델에 없는 뼈 {bn}")
    need = needed(key, cfg, boss) | set(cfg["animate"])
    for o in cfg.get("others", {}).values():
        need |= set(o["animations"])
    miss = sorted(need - set(anims))
    if miss:
        raise SystemExit(f"{key}: 모듈이 부르는데 없는 동작 {miss}")
    eid = f"rpg:boss_{key}"
    tex = f"textures/entity/rpg/bosses/{key}"
    old = rend["entities"].get(eid) or {}
    rend["entities"][eid] = {
        "identifier": eid,
        "materials": {"default": "entity_emissive"},
        "textures": {"default": tex},
        "geometry": {"default": gid},
        "animations": {n: pre + n for n in sorted(anims)},
        "scripts": {"animate": cfg["animate"]},
        "render_controllers": old.get("render_controllers") or ["controller.render.rpg_boss"],
    }
    for oid, o in cfg.get("others", {}).items():
        prev = rend["entities"].get(oid) or {}
        rend["entities"][oid] = {
            "identifier": oid,
            "materials": {"default": "entity_emissive"},
            "textures": {"default": tex},
            "geometry": {"default": gid},
            "animations": {n: pre + n for n in o["animations"]},
            "scripts": {"animate": o["animate"]},
            "render_controllers": prev.get("render_controllers") or ["controller.render.rpg_boss"],
        }
    rend["models"][gid] = geo
    for k in [k for k in rend["animations"] if k.startswith(pre)]:
        del rend["animations"][k]
    for n, a in anims.items():
        rend["animations"][pre + n] = a
    emissive = rend.setdefault("emissive", [])
    if tex not in emissive:
        emissive.append(tex)
    # 행동: 크기 · 몸 상자 (설정과 같게)
    for e in [eid, *cfg.get("others", {})]:
        comps = ents[e]["components"]
        comps["minecraft:scale"] = {"value": boss["scale"]}
        comps["minecraft:collision_box"] = {"width": boss["box"][0], "height": boss["box"][1]}
    if not check:
        dst = os.path.join(MM, tex + ".png")
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        shutil.copyfile(os.path.join(d, f"{key}.png"), dst)
        shutil.copyfile(os.path.join(d, f"{key}_glow.png"), os.path.join(MM, tex + "_emissive.png"))
    n_cubes = sum(len(b.get("cubes") or []) for b in geo["bones"])
    print(f"{eid}: bones {len(geo['bones'])} (+{kids} rotated-cube bones), cubes {n_cubes}, snapped rotations {snapped} (max {worst:.2f} px), "
          f"animations {len(anims)}, needed {len(need)} ok, scale {boss['scale']} box {boss['box']}")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()
    rules = load(os.path.join(CORE, "rules.json"))
    more = load(os.path.join(CORE, "rules_more.json"))
    rules = {"BOSSES": {**rules.get("BOSSES", {}), **more.get("BOSSES", {})}}
    ent_path = os.path.join(RES, "mmorpg", "entities.json")
    rend_path = os.path.join(MM, "bedrock", "entities.json")
    ents = load(ent_path)
    rend = load(rend_path)
    for key, cfg in PC.items():
        install(key, cfg, rules, ents, rend, args.check)
    if not args.check:
        write_json(ent_path, ents)
        write_json(rend_path, rend)


if __name__ == "__main__":
    main()
