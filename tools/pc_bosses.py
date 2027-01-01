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
    # 사막 전갈 · 바위 전갈: 같은 뼈대 · 같은 동작 묶음 (tools/pc_anims/scorpion.mjs), 수치는 BOSSES.scorpions.units
    "desert_scorpion": {"java": "BossScorpions.java", "animate": ["idle", "walk", "hurt"]},
    "rock_scorpion": {"java": "BossScorpions.java", "animate": ["idle", "walk", "hurt"]},
    # 크라켄: 움직이지 않음 (걷기 없음). 바닐라는 촉수 마디를 둘씩 묶음 (뼈 115 → 표시 59)
    "kraken": {"java": "BossKraken.java", "animate": ["idle", "hurt"],
               # 휘감기 팔 늘이기 (서버가 대상 거리에 맞춤 — 동작 grab 의 rightArm1 크기)
               "props": {"rpg:reach": {"type": "float", "range": [0.5, 2.0], "default": 1.0, "client_sync": True}},
               "vfold": {f"{side}Arm{n}_{k}": f"{side}Arm{n}_{k - 1}" for side in ("right", "left") for n in (1, 2, 3, 4) for k in (2, 4, 6, 8, 10, 12)},
               "vglow_min": 40},
    # 거대 웜: 굴에 박혀 움직이지 않음 (걷기 없음)
    "great_worm": {"java": "BossWorm.java", "animate": ["idle", "hurt"]},
    # 요르문간드: 해자를 헤엄쳐 돎 (모듈이 옮김). 똬리 꼬리를 곧게 · 머리가 원점 (tools/pc_anims/jormungandr.mjs bones), 늘 slither (rpg:tail · rpg:curve · rpg:sink)
    "jormungandr": {"java": "BossJormungandr.java", "animate": ["idle", "slither", "hurt"]},
    # 니드호그: 모듈이 걷게 하고 날게 함 — 걸음 (stride, rpg:gait 무게) · 날기 (fly, rpg:fly 무게) 를 섞음
    "nidhogg": {"java": "BossNidhogg.java",
                "animate": [{"idle": "1 - q.property('rpg:fly')"}, {"stride": "q.property('rpg:gait') * (1 - q.property('rpg:fly'))"}, {"fly": "q.property('rpg:fly')"}, "hurt"]},
    # 스콜과 하티: 모듈이 걷게 하고 뛰게 함 — 걸음 (stride, rpg:gait 무게) · 낮밤 자세 (sun_up 낮 · moon_up 밤 · both_up 황혼 — rpg:day · rpg:dusk 무게).
    #   상태 텍스처 (렌더 컨트롤러 Array.phase: 0 낮 · 1 밤 · 2 황혼 = 기본 — 잠든 머리의 눈 · 갈기 빛이 꺼짐) = tools/pc_anims/skoll_hati.mjs variants
    "skoll_hati": {"java": "BossSkoll.java",
                   "animate": ["idle", {"stride": "q.property('rpg:gait')"}, {"sun_up": "q.property('rpg:day') * (1 - q.property('rpg:dusk'))"},
                               {"moon_up": "(1 - q.property('rpg:day')) * (1 - q.property('rpg:dusk'))"}, {"both_up": "q.property('rpg:dusk')"}, "hurt"],
                   "textures": ["day", "night"], "need": ["bite_sun", "bite_moon"]},

    # 2026-12-20 공허의 기사: 예전 모바일 모델 (사용자 디자인 — tools/boss_art/void_knight_user) → 캔버스 PC 모델 (같은 디자인, 사용자 "보스 모델링 …
    #   pc 서버로 옮긴 만큼 더 손볼거고"). 캔버스 동작을 모듈의 X_ready · X · X_rec 시각으로 나눔 (tools/pc_anims/void_knight.mjs). 걸음 stride (rpg:gait) ·
    #   옆걸음 strafe / strafeL (rpg:strafe ±). 2페이즈 텍스처 rage (렌더 컨트롤러 · 행동은 tools/void_knight.py — 앞에 돎)
    "void_knight": {"java": "BossVoidKnight.java",
                    "animate": ["idle", {"stride": "q.property('rpg:gait')"}, {"strafe": "math.max(0, q.property('rpg:strafe'))"},
                                {"strafeL": "math.max(0, -q.property('rpg:strafe'))"}, "hurt"],
                    "textures": ["rage"]},
    # 2026-12-20 수르트: 예전 애드온 모델 (128 텍스처) → 캔버스 PC 모델 (같은 디자인 · 크기 거의 같음 — 키 약 34칸). 동작 이름 · 타격 시각이 모듈과 같음 (캔버스).
    #   상태 텍스처 blade · fist · both (핵이 부서진 칼 · 건틀릿의 빛이 꺼짐 — tools/pc_anims/surtr.mjs variants) · 불꽃 왕관 뼈 flames (렌더 컨트롤러 그대로).
    #   모듈의 유지 동작 (hold · release — anim( 이 아닌 이름) 은 need 로
    "surtr": {"java": "BossSurtr.java",
              "animate": ["idle", {"stride": "q.property('rpg:gait')"}, {"blaze": "q.property('rpg:heat')"}, "hurt"],
              "textures": ["blade", "fist", "both"],
              "need": ["bound", "channel", "collapse", "leap", "ragnarok", "release", "roar_hold", "recoil", "slam", "emerge", "unbind", "rise", "rest"]},
    # 2026-12-26 이미르: 예전 애드온 모델 (뼈 7 · 128 텍스처) → 캔버스 PC 모델 시안 C 「태초의 서리 거인」 (사용자 "이미르 저거 옛날 모델링 아닌가? 다시 세련되게" ·
    #   "C로 하는데 도끼를 정상적인 플레이처럼 들게"). 배율 1.4 (BOSS_LOOK — 몸 상자 × 배율은 예전과 같음). 동작 이름 · 타격 시각은 모듈 그대로 (캔버스 b-ymir-anim.js).
    #   균열 텍스처 crack1 ~ 3 (렌더 컨트롤러 rpg_boss_ymir 그대로 — 다리 얼음에 금, tools/pc_anims/ymir.mjs variants). 유지 동작 · MoreYmir 의 동작은 need 로
    "ymir": {"java": "BossYmir.java",
             "animate": ["idle", {"stride": "q.property('rpg:gait')"}, "hurt"],
             "textures": ["crack1", "crack2", "crack3"],
             "need": ["emerge", "roar_hold", "leap", "inhale", "exhale", "kneel", "rise", "rest", "shatter", "stamp", "roar", "slam"]},
    # 2026-12-27 로키 (주간 레이드 · 8장 「아버지」 — 캔버스 b-loki.js · tools/pc_anims/loki): 떠서 다가옴 (모듈이 옮김 — walk = rpg:gait 무게) ·
    #   깨진 가면 2페이즈 idle2 (rpg:phase). 맞을 때 동작 (hurt) 은 없음 — 번쩍임만. 동작 이름 · 타격 시각은 BossLoki 와 같음
    "loki": {"java": "BossLoki.java",
             "animate": [{"idle": "1 - q.property('rpg:phase')"}, {"idle2": "q.property('rpg:phase')"}, {"walk": "q.property('rpg:gait')"}]},
    # 2027-01-01 발드르 (주간 레이드 — 큰 덩어리 모델 tools/chunky_baldr.py): 걷기 walk (rpg:gait) · 2페이즈 온몸이 먹힌 텍스처 rage + 부서진 후광이 도는 겹 idle2 (rpg:phase).
    #   끝 연출 (BaldrStory) 의 die · freed 는 need 로
    "baldr": {"java": "BossBaldr.java",
              "animate": ["idle", {"idle2": "q.property('rpg:phase')"}, {"walk": "q.property('rpg:gait')"}],
              "textures": ["rage"],
              "need": ["slam", "sweep", "tiles", "rays", "gaze", "call", "pull", "flick", "guard", "unguard", "stagger", "rise", "awaken", "nightfall", "eclipse", "spawn", "die", "freed"]},
}

SNAP_PX = 0.75

# 새 패턴의 소품 (2026-12-04): 엔티티 ID → 행동 (밑으로 쓸 소품 · 크기 · 몸 상자 · 체력 · 뺄 구성 요소) + 그리기 (캔버스에서 뽑은 모델 art 또는 있는 모델 model_of)
PROPS = {
    # 허수아비 킹 「굴러오는 큰 호박」: 왕의 호박 머리를 떼어 크게 (모듈이 틱마다 옮김 · 구르기 동작)
    "rpg:prop_great_pumpkin": {"name": "큰 호박", "base": "rpg:prop_pumpkin_bomb", "scale": 2.0, "box": [1.5, 1.5], "health": 20, "drop": ["minecraft:behavior.look_at_player"],
                               "art": "great_pumpkin", "animate": ["roll"]},
    # 허수아비 킹 「허수아비 군대」: 말뚝 허수아비가 살아나 가운데로 깡충깡충 (들판 허수아비 모델 · 걷기를 시간으로)
    "rpg:prop_scarecrow_soldier": {"name": "허수아비 병사", "base": "rpg:prop_straw_cage", "scale": 1.1, "box": [0.9, 2.4], "health": 100,
                                   "drop": ["minecraft:behavior.look_at_player", "minecraft:custom_hit_test"],
                                   "model_of": "rpg:scarecrow", "march": "walk", "animate": ["idle", "march", "hurt"]},
    # 거대 웜 「포식자의 포효」: 대각선 굴에서 나와 가운데 굴로 기어가는 웜 유충 (들판 유충 모델 · 기어가기를 시간으로)
    "rpg:prop_worm_larva": {"name": "웜 유충", "base": "rpg:prop_straw_cage", "scale": 1.2, "box": [0.9, 1.5], "health": 150,
                            "drop": ["minecraft:behavior.look_at_player", "minecraft:custom_hit_test"],
                            "model_of": "rpg:worm_larva", "march": "walk", "animate": ["idle", "march"]},
    # 2026-12-26 헬 「망자의 행렬」: 필드 가장자리 성문에서 헬에게 걸어오는 헬헤임의 망자 (드라우그 모델 · 넋빛 텍스처 tools/hel_dead_tex.py · 걷기를 시간으로) —
    # 맞는 소품 (길잡이 · 따르는 망자 — 체력은 rules_more BOSSES.hel.march 가 정함, 길잡이는 서버가 더 크게)
    "rpg:prop_hel_dead": {"name": "헬헤임의 망자", "base": "rpg:prop_straw_cage", "scale": 1.1, "box": [0.8, 2.3], "health": 300,
                          "drop": ["minecraft:behavior.look_at_player", "minecraft:custom_hit_test"],
                          "model_of": "rpg:draugr", "march": "walk", "animate": ["idle", "march"],
                          "textures": {"default": "textures/entity/rpg/bosses/hel_dead"}},
    # 요르문간드 「세계를 감는 고리」: PC 몸 마디 36 (지금 고리와 같은 뼈대 · constrict — 반지름 rpg:radius)
    "rpg:prop_jorm_ring": {"name": "요르문간드의 고리", "base": "rpg:prop_jorm_ring", "scale": 1, "box": [0.1, 0.1], "health": 20,
                           "art": "jorm_ring", "animate": ["constrict"], "render": "controller.render.rpg_boss"},
    # 요르문간드 「허물 벗기」: 벗은 허물 (꼬리 일곱 마디를 허물 색으로) 이 해자 위를 떠다님 — 맞는 소품 (부수면 보스가 받는 피해 줄임이 풀림)
    "rpg:prop_jorm_skin": {"name": "요르문간드의 허물", "base": "rpg:prop_straw_cage", "scale": 0.7, "box": [3.6, 2.0], "health": 600,
                           "drop": ["minecraft:behavior.look_at_player", "minecraft:custom_hit_test"],
                           "art": "jorm_skin", "animate": ["float"], "need": ["appear"], "render": "controller.render.rpg_boss"},
    # 요르문간드 「갈비뼈 다리」: 내려친 꼬리의 맞는 자리 (보이지 않음 — 모델은 보스의 꼬리). 맞은 피해 × 1.3 을 보스에게
    "rpg:prop_jorm_tail": {"name": "요르문간드의 꼬리", "base": "rpg:prop_straw_cage", "scale": 1, "box": [3.0, 1.8], "health": 1000,
                           "drop": ["minecraft:behavior.look_at_player", "minecraft:custom_hit_test"], "model_of": "rpg:prop_label", "animate": []},
    # 스콜과 하티 「해와 달의 사슬」: 빛나는 선돌 (맞는 소품 — 보이지 않음, 선돌 블록이 보임 · 체력 이름표는 모듈). 체력 = BOSSES.skoll_hati.chains.hp
    "rpg:prop_skoll_stone": {"name": "빛나는 선돌", "base": "rpg:prop_straw_cage", "scale": 1, "box": [2.2, 5.0], "health": 160,
                             "drop": ["minecraft:behavior.look_at_player", "minecraft:custom_hit_test"], "model_of": "rpg:prop_label", "animate": []},
    # 크라켄의 촉수 (물구덩이에서 솟는 맞는 소품): PC 앞 촉수 마디 열둘을 세움 — 몸 상자는 전과 같은 2 × 6 블록
    "rpg:prop_kraken_tentacle": {"name": "크라켄의 촉수", "base": "rpg:prop_kraken_tentacle", "scale": 0.6, "box": [3.333, 10.0], "health": 380,
                                 "art": "kraken_tentacle", "animate": ["idle"], "need": ["rise", "idle", "coil", "whip", "sink", "die"],
                                 "render": "controller.render.rpg_boss",
                                 "vfold": {f"seg{k}": f"seg{k - 1}" for k in (2, 4, 6, 8, 10, 12)}, "vglow_min": 40},
    # 2026-12-21 수르트 부위의 핵 (사용자 "패턴하고 연출에서도 모댈 바꾸고"): 예전 애드온 핵 → 새 수르트 재질의 결정 · 쇠 갈비 (tools/pc_anims/surtr.mjs props).
    #   부위마다 텍스처 (렌더 컨트롤러 Array.part — 이름은 예전과 같음): sword = 밑 그림 · fist · crown = 상태 텍스처
    "rpg:prop_surtr_core": {"name": "수르트의 핵", "base": "rpg:prop_surtr_core", "scale": 1.0, "box": [0.2, 0.2], "health": 5000,
                            "art": "surtr_core", "animate": ["appear", "spin"], "render": "controller.render.rpg_surtr_core",
                            "textures": {"sword": "", "fist": "fist", "crown": "crown"}},
    # 2026-12-21 허수아비 킹 「호박 폭탄」: 예전 애드온 호박 → 큰 호박 (왕의 호박 머리 · 심지) 모델을 작게 (몸 상자 · 체력은 예전 그대로)
    "rpg:prop_pumpkin_bomb": {"name": "호박 폭탄", "base": "rpg:prop_pumpkin_bomb", "scale": 0.45, "box": [0.8, 0.8], "health": 20,
                              "model_of": "rpg:prop_great_pumpkin", "animate": ["pulse"]},
    # 2026-12-27 로키 「가면 무도회」의 가짜 셋: 좌우가 뒤집힌 거울 모습 (가면이 오른쪽 · 공허 팔이 왼쪽 — tools/boss_art/loki_mirror) · 맞으면 때린 사람이 맞음 (모듈)
    "rpg:prop_loki_mirror": {"name": "로키 — 거울 분신", "base": "rpg:prop_straw_cage", "scale": 3.2, "box": [1.0, 7.0], "health": 100000,
                             "drop": ["minecraft:behavior.look_at_player", "minecraft:custom_hit_test"],
                             "art": "loki_mirror", "animate": ["idle"], "need": ["masque", "orb", "vanish", "appear", "laugh"]},
    # 로키 「아는 얼굴들」: 걸어오는 얼굴 (배우 — 하랄 · 시그리드 · 하늬 · 헬) 의 맞는 칸 (보이지 않음 — 모듈이 몸을 따라 옮김)
    "rpg:prop_loki_face": {"name": "아는 얼굴", "base": "rpg:prop_straw_cage", "scale": 1, "box": [0.9, 2.0], "health": 1000,
                           "drop": ["minecraft:behavior.look_at_player", "minecraft:custom_hit_test"], "model_of": "rpg:prop_label", "animate": []},
    # 로키 「막간극」 (레이드): 무대 뒤의 꼭두각시 줄 (맞는 소품 — 보이지 않음, 분홍 실은 모듈의 알갱이 · 체력 = coop.interlude.stringHp × 보스 최대 체력)
    "rpg:prop_loki_string": {"name": "꼭두각시 줄", "base": "rpg:prop_straw_cage", "scale": 1, "box": [1.4, 7.0], "health": 1000,
                             "drop": ["minecraft:behavior.look_at_player", "minecraft:custom_hit_test"], "model_of": "rpg:prop_label", "animate": []},
}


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
    # "bite_" + head 처럼 이어 붙이는 앞부분은 빼고 그 이름들 (bite_sun · bite_moon) 은 cfg need 로
    names = {n for n in names if not n.endswith("_")} | set(cfg.get("need", []))
    if boss.get("melee") is not None:
        names.add(boss["melee"].get("anim", "slash"))
    return names


def boss_cfg(rules, key):
    """BOSSES.<키> 또는 여러 마리 보스의 units 안 (전갈 둘)"""
    B = rules["BOSSES"]
    if key in B:
        return B[key]
    for b in B.values():
        for u in (b.get("units") or []) if isinstance(b, dict) else []:
            if u.get("key") == key:
                return u
    raise SystemExit(f"{key}: 설정 BOSSES 에 없음")


def chunky(d, key):
    """큰 덩어리로 그린 모델 (tools/chunky.py 가 meta 에 적음): 빛나는 칸이 어느 쪽에서 봐도 제 색 (vanilla_models 의 vanilla_glow_flat — shaders/core/item.vsh)"""
    p = os.path.join(d, f"{key}.meta.json")
    return os.path.exists(p) and bool(load(p).get("chunky"))


def install(key, cfg, rules, ents, rend, check):
    boss = boss_cfg(rules, key)
    d = os.path.join(ART, key)
    geo = load(os.path.join(d, f"{key}.geo.json"))["minecraft:geometry"][0]
    gid = f"geometry.rpg.boss.{key}"
    geo["description"]["identifier"] = gid
    kids, snapped, worst = convert(geo)
    if cfg.get("vfold"):
        geo["description"]["vanilla_fold"] = dict(cfg["vfold"])
    if cfg.get("vglow_min"):
        geo["description"]["vanilla_glow_min"] = cfg["vglow_min"]
    if cfg.get("vglow_base"):
        geo["description"]["vanilla_glow_base"] = True
    if chunky(d, key):
        geo["description"]["vanilla_glow_flat"] = True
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
    need = needed(key, cfg, boss) | {a if isinstance(a, str) else next(iter(a)) for a in cfg["animate"]}
    for o in cfg.get("others", {}).values():
        need |= set(o["animations"])
    miss = sorted(need - set(anims))
    if miss:
        raise SystemExit(f"{key}: 모듈이 부르는데 없는 동작 {miss}")
    eid = f"rpg:boss_{key}"
    tex = f"textures/entity/rpg/bosses/{key}"
    old = rend["entities"].get(eid) or {}
    variants = list(cfg.get("textures", []))
    rend["entities"][eid] = {
        "identifier": eid,
        "materials": {"default": "entity_emissive"},
        "textures": {"default": tex, **{v: f"{tex}_{v}" for v in variants}},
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
    for t in [tex, *(f"{tex}_{v}" for v in variants)]:
        if t not in emissive:
            emissive.append(t)
    # 행동: 크기 · 몸 상자 (설정과 같게) · 모델 속성
    for pk, pv in cfg.get("props", {}).items():
        ents[eid].setdefault("properties", {})[pk] = pv
    for e in [eid, *cfg.get("others", {})]:
        comps = ents[e]["components"]
        comps["minecraft:scale"] = {"value": boss["scale"]}
        comps["minecraft:collision_box"] = {"width": boss["box"][0], "height": boss["box"][1]}
    if not check:
        dst = os.path.join(MM, tex + ".png")
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        shutil.copyfile(os.path.join(d, f"{key}.png"), dst)
        shutil.copyfile(os.path.join(d, f"{key}_glow.png"), os.path.join(MM, tex + "_emissive.png"))
        for v in variants:
            shutil.copyfile(os.path.join(d, f"{key}_{v}.png"), os.path.join(MM, f"{tex}_{v}.png"))
            shutil.copyfile(os.path.join(d, f"{key}_{v}_glow.png"), os.path.join(MM, f"{tex}_{v}_emissive.png"))
    n_cubes = sum(len(b.get("cubes") or []) for b in geo["bones"])
    print(f"{eid}: bones {len(geo['bones'])} (+{kids} rotated-cube bones), cubes {n_cubes}, snapped rotations {snapped} (max {worst:.2f} px), "
          f"animations {len(anims)}, needed {len(need)} ok, scale {boss['scale']} box {boss['box']}")


def march_of(walk):
    """걷기 (걸은 거리 · 빠르기) → 시간으로 (모듈이 틱마다 옮기는 소품 — 걸은 거리가 늘지 않을 수 있음): 거리 × k → 시간 × 6.6k, 빠르기 → 0.4"""
    t = json.dumps(walk)
    t = re.sub(r"q\.modified_distance_moved \* ([0-9.]+)", lambda m: f"q.life_time * {float(m.group(1)) * 6.6:g}", t)
    t = t.replace("q.modified_move_speed", "0.4")
    if "modified_" in t:
        raise SystemExit("걷기 식을 시간으로 바꾸지 못함: " + t)
    return json.loads(t)


def install_prop(pid, cfg, ents, rend, check):
    """새 소품: 행동은 밑 소품을 베껴 크기 · 몸 상자 · 체력을 바꿈, 그리기는 캔버스 모델 (art) 또는 있는 엔티티의 모델 (model_of)"""
    key = pid.split(":", 1)[1]
    beh = json.loads(json.dumps(ents[cfg["base"]]))
    comps = beh["components"]
    for k in cfg.get("drop", []):
        comps.pop(k, None)
    comps["minecraft:scale"] = {"value": cfg["scale"]}
    comps["minecraft:collision_box"] = {"width": cfg["box"][0], "height": cfg["box"][1]}
    comps["minecraft:health"] = {"value": cfg["health"], "max": cfg["health"]}
    ents[pid] = beh
    pre = f"animation.rpg.prop.{key.removeprefix('prop_')}."
    if cfg.get("art"):
        art = cfg["art"]
        d = os.path.join(ART, art)
        geo = load(os.path.join(d, f"{art}.geo.json"))["minecraft:geometry"][0]
        gid = f"geometry.rpg.prop.{art}"
        geo["description"]["identifier"] = gid
        convert(geo)
        if cfg.get("vfold"):
            geo["description"]["vanilla_fold"] = dict(cfg["vfold"])
        if cfg.get("vglow_min"):
            geo["description"]["vanilla_glow_min"] = cfg["vglow_min"]
        if chunky(d, art):
            geo["description"]["vanilla_glow_flat"] = True
        rend["models"][gid] = geo
        tex = f"textures/entity/rpg/bosses/{art}"
        # 2026-12-21 상태 텍스처 (cfg textures = {렌더 이름: 상태 이름 ('' = 밑 그림)} → textures/…/<art>_<렌더 이름>)
        texs = {k: (f"{tex}_{k}", f"{art}_{v}" if v else art) for k, v in (cfg.get("textures") or {}).items()} or {"default": (tex, art)}
        anims = {full.rsplit(".", 1)[1]: a for full, a in load(os.path.join(d, f"{art}.animation.json"))["animations"].items()}
        for k in [k for k in rend["animations"] if k.startswith(pre)]:
            del rend["animations"][k]
        for n, a in anims.items():
            rend["animations"][pre + n] = a
        amap = {n: pre + n for n in anims}
        emissive = rend.setdefault("emissive", [])
        for t, src in texs.values():
            if t not in emissive:
                emissive.append(t)
            if not check:
                dst = os.path.join(MM, t + ".png")
                os.makedirs(os.path.dirname(dst), exist_ok=True)
                shutil.copyfile(os.path.join(d, f"{src}.png"), dst)
                shutil.copyfile(os.path.join(d, f"{src}_glow.png"), os.path.join(MM, t + "_emissive.png"))
        look = {"materials": {"default": "entity_emissive"}, "textures": {k: t for k, (t, _) in texs.items()}, "geometry": {"default": gid}}
    else:
        src = rend["entities"][cfg["model_of"]]
        amap = dict(src.get("animations") or {})
        if cfg.get("march"):
            march = pre + "march"
            rend["animations"][march] = march_of(rend["animations"][amap[cfg["march"]]])
            amap["march"] = march
        look = {"materials": dict(src["materials"]), "textures": dict(src["textures"]), "geometry": dict(src["geometry"])}
        # 2026-12-26 같은 모델에 다른 텍스처 (헬헤임의 망자 — 드라우그 모델): 빛나는 겹 (_emissive) 이 있으면 emissive 목록에도
        if cfg.get("textures"):
            look["textures"] = dict(cfg["textures"])
            emissive = rend.setdefault("emissive", [])
            for t in cfg["textures"].values():
                if os.path.exists(os.path.join(MM, t + "_emissive.png")) and t not in emissive:
                    emissive.append(t)
    miss = [a for a in [*cfg["animate"], *cfg.get("need", [])] if a not in amap]
    if miss:
        raise SystemExit(f"{pid}: 늘 트는 · 모듈이 부르는 동작이 없음 {miss}")
    rend["entities"][pid] = {"identifier": pid, **look, "animations": {n: amap[n] for n in sorted(amap)}, "scripts": {"animate": cfg["animate"]},
                             "render_controllers": [cfg.get("render", "controller.render.default")]}
    print(f"{pid}: scale {cfg['scale']} box {cfg['box']} hp {cfg['health']}, look {look['geometry']['default']}, animate {cfg['animate']}")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()
    rules = load(os.path.join(CORE, "rules.json"))
    more = load(os.path.join(CORE, "rules_more.json"))
    rules = {"BOSSES": {**rules.get("BOSSES", {}), **more.get("BOSSES", {})}}
    # 2026-12-20 보스 모습 덮기 (rules_more BOSS_LOOK — core Rules.applyLook 과 같음: 크기 · 몸 상자 · 이름표 높이)
    for k, v in (more.get("BOSS_LOOK") or {}).items():
        if not k.startswith("_") and k in rules["BOSSES"]:
            rules["BOSSES"][k] = {**rules["BOSSES"][k], **v}
    ent_path = os.path.join(RES, "mmorpg", "entities.json")
    rend_path = os.path.join(MM, "bedrock", "entities.json")
    ents = load(ent_path)
    rend = load(rend_path)
    for key, cfg in PC.items():
        install(key, cfg, rules, ents, rend, args.check)
    for pid, cfg in PROPS.items():
        install_prop(pid, cfg, ents, rend, args.check)
    if not args.check:
        write_json(ent_path, ents)
        write_json(rend_path, rend)
        for code in ("ko_kr", "en_us"):
            p = os.path.join(RES, "assets", "rpg", "lang", code + ".json")
            d = load(p)
            for pid, cfg in PROPS.items():
                d["entity.rpg." + pid.split(":", 1)[1]] = cfg["name"]
            write_json(p, d, 2)


if __name__ == "__main__":
    main()
