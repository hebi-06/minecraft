#!/usr/bin/env python3
"""2026-12-27 도감 보상 장식 (cosmetics.json 의 reward 가 있는 칭호 · 오라) 아이콘만 — tools/cosmetic_art.py 의 그림 틀로 (전체를 다시 그리지 않음)."""
import importlib.util, json, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
spec = importlib.util.spec_from_file_location('cosmetic_art', os.path.join(os.path.dirname(os.path.abspath(__file__)), 'cosmetic_art.py'))
ca = importlib.util.module_from_spec(spec); spec.loader.exec_module(ca)
defs = json.load(open(ca.COSMETICS, encoding='utf-8'))
src = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'cosmetic_art.py'), encoding='utf-8').read()
out_icons = os.path.join(ca.RPG, "textures", "item", "cosmetic")
out_icon_models = os.path.join(ca.RPG, "models", "item", "cosmetic")
n = 0
for iid, it in defs['items'].items():
    if not isinstance(it, dict) or 'reward' not in it: continue
    slot = it['slot']
    if slot == 'aura': icon = ca.aura_icon(it['aura']['colors'], it['aura'].get('kind'))
    elif slot == 'title': icon = ca.title_icon(it.get('color', [1, 1, 1]))
    else: raise SystemExit(iid)
    icon.save(os.path.join(out_icons, f"{iid}.png"))
    ca.write_json(os.path.join(out_icon_models, f"{iid}.json"), {"parent": "minecraft:item/generated", "textures": {"layer0": f"rpg:item/cosmetic/{iid}"}})
    ca.write_json(os.path.join(ca.RPG, "items", f"cosmetic_{iid}.json"), {"model": {"type": "minecraft:model", "model": f"rpg:item/cosmetic/{iid}"}})
    n += 1
print('reward cosmetic icons', n)
