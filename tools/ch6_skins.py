#!/usr/bin/env python3
"""6장 「맹세」 인물 스킨 (2026-12-19 — 사용자 "연출에 시그리드 · 하랄 · 선왕 배우로 세움"): 64 × 64 플레이어 스킨 (god_npc_kit.Skin).

- sigrid      왕녀 시그리드 — 은빛 머리 (한쪽으로 땋아 어깨에) · 얼음빛 눈 · 흰 털을 두른 하늘빛 여행 망토 · 짙은 남색 웃옷 · 왼 허리에 왕좌의 칼집 (은 · 하늘빛) · 가는 팔
- haral       할아버지 하랄 — 짧게 센 흰 머리 · 덥수룩한 흰 수염 · 그을린 주름 · 바람의 나라 초록 겉옷 · 가죽 조끼 · 목도리 · 넓은 팔
- old_king    선왕 (공허의 기사 — 「맹세」): 검은 갑옷 (틈마다 검보라 빛) · 투구가 왼쪽 반만 남음 (오른쪽 반은 은빛 머리 · 수염의 늙은 얼굴 — 시그리드를 닮음) · 넓은 팔
- borgild     전초기지 대장 보르길드 — 얼음 나라 기사 (여) · 금빛 땋은 머리 둘 · 강철 갑옷 · 하늘빛 겉옷 (흰 눈꽃 문장) · 흰 털 어깨걸이 · 넓은 팔
- messenger   헬이 보낸 망자 — 흰 수의 (두건) · 잿빛 푸른 얼굴 · 눈에 푸른 불 · 넓은 팔
- hel_phantom 틈을 여는 헬 (로키의 환영 — 6-2): 흰 얼굴 (오른쪽 반은 잿빛 망자) · 긴 검은 머리 · 검보라 옷 · 오른 손등과 오른 뺨에 금 같은 무늬 (흔적 2 —
              배우가 검보라 테두리 빛을 둘러 흔적 1) · 가는 팔

게임: god_bosses.disguise_skins → textures/entity/god/<이름>.png (뼈 몸 배우 RigActor · NPC 스킨 패치).
"""
from god_npc_kit import Skin


def _fill_faces(s, part, faces, fn):
    for f in faces:
        u, v, w, h = s.rect(part, f)
        for y in range(h):
            for x in range(w):
                s.set(part, f, x, y, fn(f, x, y))


SIDES = ('front', 'back', 'left', 'right')


# ============================================================ 시그리드

def sigrid():
    s = Skin(slim=True)
    P = {
        'S': '#EBD3C3', 's': '#D4B6A2', 'n': '#BE9A86',
        'H': '#E4E8F0', 'h': '#C3CBDA', 'l': '#A6B0C4', 'G': '#F8FAFF',
        'E': '#6FC6F2', 'e': '#3E8FC4', 'K': '#1B2433', 'm': '#B97F7A',
        'C': '#8FC9EA', 'c': '#6AA9D2', 'd': '#4E86B0',
        'F': '#F4F4F2', 'f': '#D9DADA',
        'N': '#232D4A', 'v': '#1A2238',
        'A': '#C9D3E0', 'a': '#9AA8BC', 'B': '#4A5468', 'b': '#373F50',
        'Z': '#DCE9F6', 'z': '#7FB8DE',
    }
    # 머리: 은빛 (앞머리 · 옆머리) · 얼음빛 눈 · 오른쪽으로 땋아 내린 머리
    s.fill_part('head', P['H'])
    s.grid('head', 'front', [
        'HhGHHGhH',
        'HhHHHHhH',
        'HSSSSSSH',
        'hKESSEKh',
        'SeESSEeS',
        'SSSSSSSS',
        'SSSmmSSS',
        'sSSSSSSs',
    ], P)
    hair = lambda f, x, y: P['G'] if (x * 3 + y) % 7 == 0 else P['h'] if (x + y) % 4 == 0 else P['H']
    _fill_faces(s, 'head', ('left', 'right', 'back', 'top'), hair)
    s.grid('head', 'right', ['........', '........', '........', '......SS', '.....sSS', '.....SSS', '......SS', '......sS'], P)
    s.grid('head', 'left', ['........', '........', '........', 'SS......', 'SSs.....', 'SSS.....', 'SS......', 'Ss......'], P)
    s.grid('head', 'bottom', ['HHHHHHHH', 'HHHHHHHH', 'HsssssH.', 'ssssssss', 'ssssssss', 'ssssssss', 'snnnnnns', 'ssssssss'], P)
    # 겉 겹: 은빛 머리띠 (작은 얼음 결정) · 앞머리 결
    s.grid('head', 'front', ['zZzZZzZz', 'H.....hG', '........', '........', '........', '........', '........', '........'], P, layer=1)
    for y in range(8):
        for x in range(8):
            s.set('head', 'top', x, y, hair('top', x + 1, y), layer=1)
            s.set('head', 'back', x, y, hair('back', x, y + 1), layer=1)

    # 몸: 짙은 남색 웃옷 · 하늘빛 여행 망토 (흰 털 깃) · 은 허리띠 · 왼 허리에 왕좌의 칼집
    s.fill_part('body', P['N'])
    s.grid('body', 'front', [
        'FfFNNFfF',
        'CFNNNNFC',
        'CcNANNcC',
        'CcNNNNcC',
        'CcNNANcC',
        'CcNNNNcC',
        'CcNNNNcC',
        'CcNNNNcC',
        'CcNNNNcC',
        'AaAZZAaz',
        'CcNNNNcz',
        'CcNvvNcd',
    ], P)
    s.grid('body', 'back', ['FfFFFFfF', 'CCCCCCCC', 'CcCCCCcC', 'CCCCCCCC', 'CcCHHCcC', 'CCHhhHCC', 'CcCHHCcC', 'CCCCCCCC',
                            'CcCCCCcC', 'CCCCCCCC', 'CcCCCCcC', 'ccdddccc'], P)
    for f in ('right', 'left'):
        s.grid('body', f, ['FfFF', 'CCCC', 'CcCC', 'CCCC', 'CcCC', 'CCCC', 'CcCC', 'CCCC', 'CcCC', 'AaAA', 'CcCC', 'cdcc'], P)
    # 왼 허리 칼집 (몸 왼쪽 면 — 은 테 · 하늘빛 · 아래로)
    s.grid('body', 'left', ['....', '....', '....', '....', '....', '....', '....', '....', '.zZ.', '.Zz.', '.zZ.', '.ZA.'], P)
    s.grid('body', 'top', ['FfFFFFfF', 'FFfFFfFF', 'FFFFFFFF', 'FfFFFFfF'], P)
    # 겉 겹: 털 깃 (어깨) · 망토 자락
    for x in range(8):
        if x in (0, 1, 6, 7):
            s.set('body', 'front', x, 0, P['F'] if x % 2 else P['f'], layer=1)
        s.set('body', 'back', x, 0, P['F'] if x % 2 else P['f'], layer=1)
        s.set('body', 'back', x, 11, P['c'] if x % 2 else P['d'], layer=1)
    # 겉 겹: 왼 어깨로 넘겨 땋은 은빛 머리 (가슴까지 · 끝에 하늘빛 끈)
    for y in range(0, 7):
        s.set('body', 'front', 6, y, P['H'] if y % 2 else P['h'], layer=1)
        s.set('body', 'front', 5, y, P['G'] if y % 2 == 0 and y < 6 else None, layer=1)
    s.set('body', 'front', 6, 7, P['z'], layer=1)
    for y in range(4, 8):
        s.set('head', 'left', 1, y, P['h'] if y % 2 else P['H'], layer=1)
    # 팔 (가는 팔): 하늘빛 소매 · 흰 털 소맷부리 · 장갑
    for arm in ('rarm', 'larm'):
        s.fill_part(arm, P['C'])
        for f in SIDES:
            u, v, w, h = s.rect(arm, f)
            for x in range(w):
                s.set(arm, f, x, 0, P['F'])
                s.set(arm, f, x, 1, P['f'])
                if (x + 1) % 3 == 0:
                    for y in range(2, 8):
                        s.set(arm, f, x, y, P['c'])
                s.set(arm, f, x, 8, P['F'])
                s.set(arm, f, x, 9, P['f'])
                s.set(arm, f, x, 10, P['B'])
                s.set(arm, f, x, 11, P['b'])
        s.fill(arm, 'top', P['F'])
        s.fill(arm, 'bottom', P['b'])
    # 다리: 짙은 바지 · 잿빛 푸른 장화 (흰 털 테)
    for leg in ('rleg', 'lleg'):
        s.fill_part(leg, P['N'])
        for f in SIDES:
            for x in range(4):
                if x == 3:
                    for y in range(0, 6):
                        s.set(leg, f, x, y, P['v'])
                s.set(leg, f, x, 6, P['F'])
                for y in range(7, 12):
                    s.set(leg, f, x, y, P['a'] if (x + y) % 4 else P['A'])
                s.set(leg, f, x, 11, P['B'])
        s.fill(leg, 'bottom', P['b'])
    return s, None


# ============================================================ 하랄

def haral():
    s = Skin(slim=False)
    P = {
        'S': '#B98663', 's': '#9C6B4B', 'n': '#7E5236', 'o': '#CF9B78',
        'W': '#EEEDE8', 'w': '#CFCDC6', 'g': '#A9A69E',
        'K': '#1C1410', 'E': '#6B4B2E', 'm': '#5A3624',
        'G': '#3F6B3A', 'q': '#2F522C', 'j': '#557F4C',
        'L': '#6A4A2E', 'l': '#523820', 'k': '#86603E',
        'R': '#B9A27A', 'r': '#988159',
        'B': '#3D2B1C', 'b': '#2A1D12', 'C': '#B07A3A',
        'D': '#5B4A3A', 'd': '#45372A',
    }
    s.fill_part('head', P['S'])
    s.grid('head', 'front', [
        'WwWWWWwW',
        'WSSSSSSW',
        'SwwSSwwS',
        'SKESSEKS',
        'SsSnnSsS',
        'WWWmmWWW',
        'wWWWWWWw',
        'WwWWWWwW',
    ], P)
    hair = lambda f, x, y: (P['W'] if (x + y) % 3 else P['w']) if y < 4 or f == 'top' else (P['S'] if f != 'back' else P['w'])
    _fill_faces(s, 'head', ('left', 'right', 'back', 'top'), hair)
    s.grid('head', 'right', ['........', '........', '........', '......sS', '.....SSS', 'WW...SSW', 'wWWWWWWW', 'WwWWWwWW'], P)
    s.grid('head', 'left', ['........', '........', '........', 'Ss......', 'SSS.....', 'WSS...WW', 'WWWWWWWw', 'WWwWWWwW'], P)
    s.grid('head', 'back', ['WwWWWWwW', 'wWWwWWWw', 'WWwWWwWW', 'wWWWWWWw', 'sSSSSSSs', 'sSSSSSSs', 'ssSSSSss', 'ssssssss'], P)
    s.grid('head', 'bottom', ['WWWWWWWW', 'WWwWWwWW', 'WwWWWWwW', 'WWWWWWWW', 'wWWWWWWw', 'ssWWWWss', 'ssssssss', 'ssssssss'], P)
    # 겉 겹: 수염의 부피 (턱 아래로) · 덥수룩한 눈썹
    s.grid('head', 'front', ['........', '........', '.ww..ww.', '........', '........', 'W......W', 'Ww....wW', '.WwWWwW.'], P, layer=1)

    # 몸: 초록 겉옷 (바람의 나라) · 가죽 조끼 · 모래빛 목도리 · 허리띠
    s.fill_part('body', P['G'])
    s.grid('body', 'front', [
        'RrRRRRrR',
        'GRrRRrRG',
        'GLlGGlLG',
        'GLkGGkLG',
        'GLlGGlLG',
        'GLLGGLLG',
        'GLlGGlLG',
        'GLLGGLLG',
        'GLlGGlLG',
        'BbBCCBbB',
        'GqGGGGqG',
        'GGqjjqGG',
    ], P)
    s.grid('body', 'back', ['RrRRRRrR', 'GGGGGGGG', 'GqGGGGqG', 'GGGjGGGG', 'GqGGGGqG', 'GGGGjGGG', 'GqGGGGqG', 'GGGGGGGG',
                            'GqGGGGqG', 'BbBBBBbB', 'GqGGGGqG', 'GGqGGqGG'], P)
    for f in ('right', 'left'):
        s.grid('body', f, ['RrRR', 'GGGG', 'GqGG', 'GGGG', 'GqGG', 'GGGG', 'GqGG', 'GGGG', 'GqGG', 'BbBB', 'GqGG', 'GGqG'], P)
    s.grid('body', 'top', ['RrRRRRrR', 'RRrRRrRR', 'RRRRRRRR', 'RrRRRRrR'], P)
    for arm in ('rarm', 'larm'):
        s.fill_part(arm, P['G'])
        for f in SIDES:
            for x in range(4):
                if x == 3:
                    for y in range(0, 9):
                        s.set(arm, f, x, y, P['q'])
                s.set(arm, f, x, 9, P['L'])
                s.set(arm, f, x, 10, P['S'])
                s.set(arm, f, x, 11, P['s'])
        s.fill(arm, 'top', P['G'])
        s.grid(arm, 'bottom', ['ssss', 'sSSs', 'sSSs', 'ssss'], P)
    for leg in ('rleg', 'lleg'):
        s.fill_part(leg, P['D'])
        for f in SIDES:
            for x in range(4):
                if x == 3:
                    for y in range(0, 7):
                        s.set(leg, f, x, y, P['d'])
                for y in range(8, 12):
                    s.set(leg, f, x, y, P['B'] if (x + y) % 4 else P['b'])
                s.set(leg, f, x, 8, P['l'])
        s.fill(leg, 'bottom', P['b'])
    return s, None


# ============================================================ 선왕 (공허의 기사 — 반쯤 깨진 투구)

def old_king():
    """공허의 기사 보스 (tools/boss_art/void_knight — 사용자 디자인) 와 같은 빛깔: 검푸른 판금 (#1C1E2A · #2E3142 · 밝은 테 #4A5068) · 금 테 (#C9A25A) ·
    보라 겉옷 (빗금 #5A2A99 · #381A63) · 틈의 보라 빛 (#B278FF). 투구는 보는 이의 오른쪽 반만 남고 왼쪽 반은 늙은 얼굴 (은빛 머리 · 흰 수염 · 얼음빛 눈)"""
    s = Skin(slim=False)
    P = {
        'A': '#1C1E2A', 'a': '#2E3142', 'x': '#4A5068', 'k': '#13141C', 'N': '#232A52', 'n': '#141831',
        'G': '#C9A25A', 'g': '#86652F', 'j': '#EFD28A',
        'P': '#5A2A99', 'p': '#381A63', 'V': '#B278FF', 'v': '#7B3CFF',
        'S': '#DCCFC6', 's': '#BCAEA4', 'o': '#9C8E86',
        'H': '#E8EBF2', 'h': '#C2C8D6', 'W': '#F4F5F8',
        'E': '#79C7EE', 'K': '#1B2433', 'm': '#8E6E6A',
    }
    # 머리
    s.fill_part('head', P['A'])
    s.grid('head', 'front', [
        'HhHHGaAk',
        'HSSSgxaA',
        'hsSSkAAa',
        'SKESkVVk',
        'SSoSgAaA',
        'WHSSkaxA',
        'HWmWgAAa',
        'WhHWkGGG',
    ], P)
    s.grid('head', 'left', ['GaAAaAAG', 'xAAkAAax', 'AaAAAkAA', 'AAVVkAAA', 'aAAAAaAA', 'AAaAAAkx', 'AAAkaAAA', 'GGGGGGGG'], P)
    s.grid('head', 'right', ['HhHHHhHH', 'HHhHHHhH', 'hHHHHHHh', 'HHHsSSHH', 'HhHSSSoH', 'HHWHSoWh', 'hHWWWWWH', 'HhHWhWHH'], P)
    s.grid('head', 'back', ['HhHHGAaA', 'HHhHgAAa', 'hHHHgaAA', 'HHhHgAAx', 'HhHHgAaA', 'HHHhgAAA', 'hHHHgAAa', 'HhHHGGGG'], P)
    s.grid('head', 'top', ['HHhHGAaA', 'HhHHgaAA', 'HHHhgAAx', 'hHHHgAaA', 'HHhHgAAa', 'HhHHgaAA', 'HHHhgAAx', 'hHHHGAaA'], P)
    s.grid('head', 'bottom', ['WWWWAAAA', 'WhWWAAAA', 'WWWWAAAA', 'hWWWAAAA', 'WWWWAAAA', 'WhWWAAAA', 'ssssAAAA', 'ssssAAAA'], P)
    # 겉 겹: 깨진 투구 가장자리의 금 (보라 빛이 스밈) · 흰 수염 부피
    s.grid('head', 'front', ['....v...', '....V...', '........', '........', '....v...', 'W.......', 'Hh......', '.W......'], P, layer=1)

    # 몸: 가슴판 (금 테 · 가운데 금 별) · 허리 아래 보라 겉옷 (빗금) · 판 틈의 보라 빛 두 줄
    s.fill_part('body', P['A'])
    s.grid('body', 'front', [
        'GaxAAxaG',
        'gAaAAaAg',
        'AaAGGAaA',
        'AAGjjGAA',
        'AaAGGAaA',
        'kVkAAkVk',
        'AaAAAAaA',
        'xAaAAaAx',
        'AAAAAAAA',
        'GgGjjGgG',
        'PpPpPpPp',
        'pPpPpPpP',
    ], P)
    s.grid('body', 'back', ['GaAAAAaG', 'PpPpPpPp', 'pPpPpPpP', 'PpPpPpPp', 'pPpPpPpP', 'PpPpPpPp', 'pPpPpPpP', 'PpPpPpPp',
                            'pPpPpPpP', 'GgGGGGgG', 'PpPpPpPp', 'pPpPpPpP'], P)
    for f in ('right', 'left'):
        s.grid('body', f, ['GaAG', 'AaAA', 'AAaA', 'AaAA', 'kVkk', 'AAaA', 'AaAA', 'AAaA', 'AaAA', 'GgGG', 'PpPp', 'pPpP'], P)
    s.grid('body', 'top', ['GaAAAAaG', 'AaAAAAaA', 'AAAAAAAA', 'GaAAAAaG'], P)
    s.fill('body', 'bottom', P['k'])
    # 팔: 어깨 갑 (금 테) · 팔 판 · 팔꿈치 보라 빛 · 건틀릿
    for arm in ('rarm', 'larm'):
        s.fill_part(arm, P['A'])
        for f in SIDES:
            for x in range(4):
                s.set(arm, f, x, 0, P['x'])
                s.set(arm, f, x, 1, P['a'])
                s.set(arm, f, x, 2, P['G'] if x % 3 else P['g'])
                s.set(arm, f, x, 3, P['k'])
                s.set(arm, f, x, 5, P['V'] if x == 1 else P['k'])
                if x == 3:
                    for y in range(6, 9):
                        s.set(arm, f, x, y, P['a'])
                s.set(arm, f, x, 9, P['G'] if x % 2 else P['g'])
                s.set(arm, f, x, 10, P['a'])
                s.set(arm, f, x, 11, P['n'])
        s.fill(arm, 'top', P['x'])
        s.fill(arm, 'bottom', P['n'])
    # 다리: 겉옷 자락 아래 판금 · 무릎 금 · 무릎 아래 보라 빛 · 쇠 장화
    for leg in ('rleg', 'lleg'):
        s.fill_part(leg, P['A'])
        for f in SIDES:
            for x in range(4):
                s.set(leg, f, x, 0, P['P'] if x % 2 else P['p'])
                s.set(leg, f, x, 1, P['p'] if x % 2 else P['P'])
                if x == 3:
                    for y in range(2, 9):
                        s.set(leg, f, x, y, P['a'])
                s.set(leg, f, x, 4, P['G'] if x % 3 else P['j'])
                s.set(leg, f, x, 6, P['V'] if x == 2 else P['k'])
                for y in range(9, 12):
                    s.set(leg, f, x, y, P['n'] if (x + y) % 3 else P['N'])
        s.fill(leg, 'bottom', P['k'])
    return s, None


# ============================================================ 보르길드

def borgild():
    s = Skin(slim=False)
    P = {
        'S': '#E6C4A8', 's': '#C9A386', 'n': '#A98266',
        'Y': '#E9C766', 'y': '#C9A548', 'j': '#F4DE95',
        'E': '#5F9AC8', 'K': '#1A1C24', 'm': '#B07A6E',
        'I': '#B9C2CC', 'i': '#8E99A6', 'o': '#DDE3EA', 'k': '#5B6470',
        'C': '#7DB8E0', 'c': '#5C97C2', 'W': '#F5F7FA',
        'F': '#ECEBE7', 'f': '#CFCDC6',
        'B': '#3E4652', 'b': '#2C323C',
    }
    s.fill_part('head', P['Y'])
    s.grid('head', 'front', [
        'YyjYYjyY',
        'YYSSSSYY',
        'ySSSSSSy',
        'SKESSEKS',
        'SSSSSSSS',
        'SSSsSSSS',
        'SSSmmSSS',
        'sSSSSSSs',
    ], P)
    hair = lambda f, x, y: P['j'] if (x * 2 + y) % 7 == 0 else P['y'] if (x + y) % 3 == 0 else P['Y']
    _fill_faces(s, 'head', ('left', 'right', 'back', 'top'), hair)
    s.grid('head', 'right', ['........', '........', '........', '......SS', '.....sSS', '.....SSS', '......SS', '......sS'], P)
    s.grid('head', 'left', ['........', '........', '........', 'SS......', 'SSs.....', 'SSS.....', 'SS......', 'Ss......'], P)
    s.grid('head', 'bottom', ['YYYYYYYY', 'YsssssYY', 'ssssssss', 'ssssssss', 'ssssssss', 'ssssssss', 'snnnnnns', 'ssssssss'], P)
    # 겉 겹: 땋은 머리 둘 (양옆 — 어깨로) · 강철 이마 띠
    s.grid('head', 'front', ['iIiIIiIi', '........', '........', '........', '........', 'y......y', 'Y......Y', 'j......j'], P, layer=1)
    # 몸: 강철 가슴판 · 하늘빛 겉옷 (흰 눈꽃) · 흰 털 어깨걸이 · 허리띠
    s.fill_part('body', P['I'])
    s.grid('body', 'front', [
        'FfFFFFfF',
        'fFoIIoFf',
        'CCCWWCCC',
        'CcWCCWcC',
        'CCCWWCCC',
        'CcWCCWcC',
        'CCCWWCCC',
        'CcCCCCcC',
        'CCCCCCCC',
        'BbBooBbB',
        'CcCCCCcC',
        'ccCCCCcc',
    ], P)
    s.grid('body', 'back', ['FfFFFFfF', 'FFfFFfFF', 'FfFFFFfF', 'CCCCCCCC', 'CcCCCCcC', 'CCCCCCCC', 'CcCCCCcC', 'CCCCCCCC',
                            'CcCCCCcC', 'BbBBBBbB', 'CcCCCCcC', 'ccccccc.'], P)
    for f in ('right', 'left'):
        s.grid('body', f, ['FfFF', 'FFfF', 'IiII', 'IIiI', 'IiII', 'IIiI', 'IiII', 'IIiI', 'IiII', 'BbBB', 'CcCC', 'ccCC'], P)
    s.grid('body', 'top', ['FfFFFFfF', 'FFfFFfFF', 'FFFFFFFF', 'FfFFFFfF'], P)
    for arm in ('rarm', 'larm'):
        s.fill_part(arm, P['I'])
        for f in SIDES:
            for x in range(4):
                s.set(arm, f, x, 0, P['F'])
                s.set(arm, f, x, 1, P['f'])
                s.set(arm, f, x, 2, P['o'] if x % 2 else P['I'])
                s.set(arm, f, x, 5, P['k'])
                if x == 3:
                    for y in range(3, 9):
                        s.set(arm, f, x, y, P['i'])
                s.set(arm, f, x, 9, P['B'])
                s.set(arm, f, x, 10, P['b'])
                s.set(arm, f, x, 11, P['B'])
        s.fill(arm, 'top', P['F'])
        s.fill(arm, 'bottom', P['b'])
    for leg in ('rleg', 'lleg'):
        s.fill_part(leg, P['I'])
        for f in SIDES:
            for x in range(4):
                if x == 3:
                    for y in range(0, 12):
                        s.set(leg, f, x, y, P['i'])
                s.set(leg, f, x, 4, P['o'])
                s.set(leg, f, x, 5, P['k'])
                for y in range(9, 12):
                    s.set(leg, f, x, y, P['B'] if (x + y) % 3 else P['b'])
        s.fill(leg, 'bottom', P['b'])
    return s, None


# ============================================================ 헬이 보낸 망자

def messenger():
    s = Skin(slim=False)
    P = {
        'W': '#E8E6DF', 'w': '#C9C6BC', 'g': '#A7A498', 'G': '#F6F5F0',
        'S': '#9BA7B0', 's': '#7E8A94', 'n': '#5F6A74',
        'B': '#6FE3FF', 'b': '#2E9BD6', 'K': '#0E151C',
    }
    s.fill_part('head', P['W'])
    s.grid('head', 'front', [
        'WwWWWWwW',
        'WwSSSSwW',
        'WSSSSSSW',
        'wKBSSBKw',
        'WSbSSbSW',
        'WSSnnSSW',
        'WsSKKSsW',
        'WwSSSSwW',
    ], P)
    shroud = lambda f, x, y: P['G'] if (x + y) % 5 == 0 else P['w'] if (x + 2 * y) % 7 == 0 else P['W']
    _fill_faces(s, 'head', ('left', 'right', 'back', 'top'), shroud)
    s.grid('head', 'bottom', ['WWWWWWWW', 'WsssssWW', 'ssssssss', 'ssssssss', 'ssssssss', 'ssssssss', 'snnnnnns', 'ssssssss'], P)
    def robe(f, x, y):
        if y >= 10:
            return P['g'] if (x + y) % 2 else P['w']
        return P['G'] if (x + 3 * y) % 11 == 0 else P['w'] if (x + y) % 4 == 0 else P['W']
    for part in ('body', 'rarm', 'larm', 'rleg', 'lleg'):
        _fill_faces(s, part, ('front', 'back', 'left', 'right', 'top', 'bottom'), robe)
    for arm in ('rarm', 'larm'):
        for f in SIDES:
            for x in range(4):
                s.set(arm, f, x, 10, P['S'])
                s.set(arm, f, x, 11, P['s'])
        s.fill(arm, 'bottom', P['s'])
    return s, None


# ============================================================ 틈을 여는 헬 (로키의 환영)

def hel_phantom():
    s = Skin(slim=True)
    P = {
        'S': '#F1ECEA', 's': '#D9D2D0', 'n': '#BDB4B2',
        'D': '#9AA3AE', 'd': '#7B8592', 'q': '#5E6774',
        'H': '#141018', 'h': '#241C2C', 'l': '#3A2E46',
        'E': '#D9D2FF', 'K': '#0A070D', 'm': '#5A4058',
        'R': '#2A1838', 'r': '#1C1026', 'p': '#3E2856', 'F': '#8C8A92', 'f': '#6C6A72',
        'V': '#C77DFF', 'v': '#8F45E0',
    }
    s.fill_part('head', P['H'])
    # 얼굴: 보는 이의 왼쪽 반 = 산 사람 (흰) · 오른쪽 반 = 망자 (잿빛) · 오른 뺨에 금 같은 무늬 (흔적 2)
    s.grid('head', 'front', [
        'HhHHHHhH',
        'HSSSDDdH',
        'HSSSDdDH',
        'hKESDEKh',
        'SSSSDvDd',
        'SSSsDVvD',
        'SSSmmDDd',
        'sSSSDDdd',
    ], P)
    hair = lambda f, x, y: P['l'] if (x + 2 * y) % 9 == 0 else P['h'] if (x + y) % 3 == 0 else P['H']
    _fill_faces(s, 'head', ('left', 'right', 'back', 'top'), hair)
    s.grid('head', 'right', ['........', '........', '........', '......DD', '.....dDD', '.....DDD', '......DD', '......dD'], P)
    s.grid('head', 'left', ['........', '........', '........', 'SS......', 'SSs.....', 'SSS.....', 'SS......', 'Ss......'], P)
    s.grid('head', 'bottom', ['HHHHHHHH', 'HsssddHH', 'sssssddd', 'sssssddd', 'sssssddd', 'sssssddd', 'snnnqqqd', 'ssssdddd'], P)
    s.grid('head', 'front', ['hHhHHhHh', 'H......h', '........', '........', '........', '........', '........', '........'], P, layer=1)
    for y in range(8):
        for x in range(8):
            s.set('head', 'back', x, y, hair('back', x, y + 1), layer=1)
            s.set('head', 'top', x, y, hair('top', x + 1, y), layer=1)
    # 옷: 검보라 긴 옷 · 잿빛 털 깃
    def robe(f, x, y):
        if y <= 1:
            return P['F'] if (x + y) % 2 else P['f']
        return P['p'] if (x + 2 * y) % 7 == 0 else P['r'] if (x + y) % 3 == 0 else P['R']
    for part in ('body', 'rleg', 'lleg'):
        _fill_faces(s, part, ('front', 'back', 'left', 'right', 'top', 'bottom'), robe)
    # 팔: 긴 소매 · 손 — 오른손 (보는 이 왼쪽 팔 rarm) 손등에 금 같은 무늬 (흔적 2)
    for arm in ('rarm', 'larm'):
        _fill_faces(s, arm, ('front', 'back', 'left', 'right', 'top', 'bottom'), robe)
        for f in SIDES:
            u, v, w, h = s.rect(arm, f)
            for x in range(w):
                s.set(arm, f, x, 10, P['S'] if arm == 'larm' else P['D'])
                s.set(arm, f, x, 11, P['s'] if arm == 'larm' else P['d'])
        s.fill(arm, 'bottom', P['s'] if arm == 'larm' else P['d'])
    s.set('rarm', 'front', 0, 10, P['V'])
    s.set('rarm', 'front', 1, 11, P['v'])
    s.set('rarm', 'front', 2, 10, P['v'])
    s.set('rarm', 'right', 1, 10, P['V'])
    s.set('rarm', 'right', 2, 11, P['V'])
    return s, None


SKINS = {
    'sigrid': sigrid,
    'haral': haral,
    'old_king': old_king,
    'borgild': borgild,
    'messenger': messenger,
    'hel_phantom': hel_phantom,
}
