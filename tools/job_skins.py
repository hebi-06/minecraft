#!/usr/bin/env python3
"""직업 스킬 배우의 스킨 (2026-12-26 — 사용자 "다크나이트 먼가 스킬셋이 너무 촌티나는데 재 설계하자" · 카드 명계불 집행관): 64 × 64 플레이어 스킨 (god_npc_kit.Skin).

- dead_knight  라스트 벨의 거대한 망자 기사 (DarkknightSkills.DeadKnight — 뼈 몸 배우 RigActor · 늘 밝게 · 청백 테두리 빛): 검은 쇠 판금 (검푸른 #161A24 ·
               밝은 테 #39425A) · 뼈빛 갈비 · 볏 · 등뼈 · 어깨 테 (#E2DDCC) · 투구의 T 자 눈 틈과 가슴의 헬 룬 · 등 판 틈 · 팔꿈치 · 무릎 틈에서 새는 창백한
               명계불 (#A8E2FF — 기사는 쓴 사람의 등 뒤에서 앞을 보므로 등에도) · 허리 아래 짙은 남빛 겉옷 자락. 넓은 팔

게임: god_bosses.disguise_skins → textures/entity/god/<이름>.png.
  python3 tools/job_skins.py              # 씀
  python3 tools/job_skins.py --preview D  # 앞 · 옆 · 뒤 미리 보기
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from god_npc_kit import Skin  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg", "textures", "entity", "god")
SIDES = ('front', 'back', 'left', 'right')


def dead_knight():
    s = Skin(slim=False)
    P = {
        'k': '#07080C', 'A': '#161A24', 'a': '#222836', 'x': '#39425A',
        'B': '#E2DDCC', 'b': '#ABA591', 'o': '#6E695C',
        'V': '#A8E2FF', 'v': '#5AAFEF', 'W': '#F4FCFF',
        'N': '#0E1A30', 'n': '#08101E',
    }
    # 머리: 통 투구 — 뼈빛 볏 · 이마 테 · T 자 눈 틈 (명계불이 샘) · 숨구멍
    s.fill_part('head', P['A'])
    s.grid('head', 'front', [
        'aAAbBAAa',
        'AaAbBAaA',
        'xbBBBBbx',
        'kWVVVVWk',
        'AAAvVAAA',
        'aAxvVxAa',
        'AaAkkAaA',
        'kAaxxaAk',
    ], P)
    for f in ('left', 'right'):
        s.grid('head', f, ['aAAAAAAa', 'AaAAAAaA', 'bBBBBBBb', 'AAkAkAAA', 'AaAAAAaA', 'AxAkAxAA', 'AaAAAAaA', 'kAAaAAAk'], P)
    s.grid('head', 'back', ['aAAbBAAa', 'AaAbBAaA', 'bBBBBBBb', 'AAAbbAAA', 'AaAbbAaA', 'AvAbbAvA', 'AaAAAAaA', 'kvVaaVvk'], P)
    s.grid('head', 'top', ['aAAbBAAa', 'AaAbBAaA', 'AAAbBAAA', 'AaAbBAaA', 'AAAbBAAA', 'AaAbBAaA', 'AAAbBAAA', 'aAAbBAAa'], P)
    s.fill('head', 'bottom', P['k'])
    # 겉 겹: 볏이 투구 밖으로 솟음 · 눈 틈의 빛이 번짐
    s.grid('head', 'top', ['...BB...', '...Bb...', '...BB...', '...bB...', '...BB...', '...Bb...', '...BB...', '...bB...'], P, layer=1)
    s.grid('head', 'front', ['...BB...', '...Bb...', '........', '.v....v.', '........', '........', '........', '........'], P, layer=1)

    # 몸: 가슴판 — 뼈빛 갈비 · 가운데 헬 룬 (명계불) · 뼈 허리띠 · 남빛 겉옷 자락
    s.fill_part('body', P['A'])
    s.grid('body', 'front', [
        'xaABBAax',
        'aABbbBAa',
        'ABbVVbBA',
        'AbAvVAbA',
        'ABbAVbBA',
        'AbAvVAbA',
        'ABbAVbBA',
        'AAAvVAAA',
        'oBBBBBBo',
        'NnNvVnNn',
        'nNnNnNnN',
        'NnNnNnNn',
    ], P)
    # 등 (뒤에서 보는 일이 많음 — 라스트 벨의 기사는 쓴 사람의 등 뒤에서 앞을 봄): 뼈 등뼈 · 양옆 판 틈에서 새는 명계불 · 등의 헬 룬
    s.grid('body', 'back', ['xaAAAAax', 'AaABBAaA', 'vAAbbAAv', 'VaABBAaV', 'AAvbbvAA', 'AaVBBVaA', 'AAAbbAAA', 'kvVBBVvk', 'oBBBBBBo', 'NnNvVnNn',
                            'nNnNnNnN', 'NnNnNnNn'], P)
    for f in ('left', 'right'):
        s.grid('body', f, ['xaAx', 'AaAA', 'AAaA', 'AaAA', 'kvVk', 'AAaA', 'AaAA', 'AAaA', 'oBBo', 'NnNn', 'nNnN', 'NnNn'], P)
    s.grid('body', 'top', ['xaAAAAax', 'aAAAAAAa', 'aAAAAAAa', 'xaAAAAax'], P)
    s.fill('body', 'bottom', P['k'])
    # 팔: 뼈 테 어깨 갑 · 판 · 팔꿈치 틈의 명계불 · 뼈 팔찌 · 쇠 건틀릿
    for arm in ('rarm', 'larm'):
        s.fill_part(arm, P['A'])
        for f in SIDES:
            s.grid(arm, f, ['BBBB', 'xAAx', 'AaaA', 'bBBb', 'AaAA', 'kvVk', 'AaAA', 'aAAa', 'xAAx', 'BbbB', 'AaaA', 'kAAk'], P)
        s.grid(arm, 'top', ['xBBx', 'BbbB', 'BbbB', 'xBBx'], P)
        s.fill(arm, 'bottom', P['k'])
        # 겉 겹: 어깨 갑이 두툼하게
        for f in SIDES:
            s.grid(arm, f, ['BbbB', 'xAAx', '....', 'b..b'], P, layer=1)
        s.grid(arm, 'top', ['xBBx', 'BbbB', 'BbbB', 'xBBx'], P, layer=1)
    # 다리: 겉옷 자락 아래 판금 · 무릎 틈의 명계불 · 뼈 무릎 가리개 · 쇠 장화
    for leg in ('rleg', 'lleg'):
        s.fill_part(leg, P['A'])
        for f in SIDES:
            s.grid(leg, f, ['NnNn', 'nNnN', 'AaAA', 'aAAa', 'xAAx', 'kVvk', 'BbbB', 'AaAA', 'aAAa', 'AAaA', 'xAAx', 'kkkk'], P)
        s.grid(leg, 'top', ['NnNn', 'nNnN', 'NnNn', 'nNnN'], P)
        s.fill(leg, 'bottom', P['k'])
    return s, None


SKINS = {
    'dead_knight': dead_knight,
}


def main():
    if "--preview" in sys.argv:
        from god_npc_kit import player_quads, render
        d = sys.argv[sys.argv.index("--preview") + 1]
        os.makedirs(d, exist_ok=True)
        from PIL import Image
        for name, fn in SKINS.items():
            skin, _ = fn()
            ims = [render(player_quads(skin.img, skin.slim), yaw=y, pitch=8.0, scale=12.0, bg=(28, 34, 48, 255)) for y in (0.0, 40.0, 180.0)]
            sheet = Image.new("RGBA", (sum(i.size[0] for i in ims), ims[0].size[1]), (28, 34, 48, 255))
            x = 0
            for i in ims:
                sheet.alpha_composite(i, (x, 0))
                x += i.size[0]
            sheet.save(os.path.join(d, name + ".png"))
            print(os.path.join(d, name + ".png"))
        return
    os.makedirs(OUT, exist_ok=True)
    for name, fn in SKINS.items():
        skin, _ = fn()
        skin.save(os.path.join(OUT, name + ".png"))
        print(f"job skin {name}.png")


if __name__ == "__main__":
    main()
