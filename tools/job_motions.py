#!/usr/bin/env python3
"""0.47.0 직업 스킬 동작 (사용자 "다른 룬들도 다 고퀄리티의 모델링을 가지면 좋겠음 스킬이나 탈것도 그렇고 평타 같은것들 다 포함해서" · "직업 스킬부터"):
직업 11종 × 스킬 5 = 55 스킬마다 그 스킬이 하는 행동 (베기 · 회전 · 돌진 · 던지기 · 활 · 부르기 · 기도 …) 의 동작을 자세 조각 (rune_motion_kit) 으로 짜서
assets/mmorpg/motion/poses.json 의 jb_* 동작으로 쓰고, rules_more.json MOTION 의 jobMotions (이름) · skills (스킬 id → 동작) 를 고침.
타격 시각은 스킬 효과의 실제 틱 (Java 코드의 later · every — jobs.json 값) 에 맞춤. 시간이 길거나 때가 바뀌는 스킬 (궁극기 · 돌진 끝의 내려찍기 ·
방패가 돌아옴) 은 단계 열쇠 (스킬 id:단계) 의 동작을 서버가 그 순간에 다시 보냄 (JobKit.motion).

  python3 tools/job_motions.py          # 씀 (poses.json 의 jb_* 를 지우고 새로 · MOTION.jobMotions · skills 의 직업 스킬 열쇠)
  python3 tools/job_motions.py --check  # 쓸 것이 없는지
  python3 tools/job_motions.py --list   # 스킬 → 동작 표
"""
import copy
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import motion_arcs  # noqa: E402
import rune_motion_kit as K  # noqa: E402

K.PREFIX = "jb_"
import job_motions_a  # noqa: E402,F401
import job_motions_b  # noqa: E402,F401
import job_motions_c  # noqa: E402,F401
import job_motions_d  # noqa: E402,F401 — 0.51.0 2차 직업 (소드마스터 · 블러드 나이트 — 재설계안 2판)
import job_motions_e  # noqa: E402,F401 — 0.51.0 2차 직업 (프로스트 레이더 — 2026-11-07 3판 · 워로드는 2026-11-28 지움)
import job_motions_f  # noqa: E402,F401 — 0.51.0 2차 직업 (아케인 블레이드 · 소드 콜러)
import job_motions_g  # noqa: E402,F401 — 0.51.0 2차 직업 (아크메이지 · 네크로맨서)
import job_motions_h  # noqa: E402,F401 — 0.51.0 2차 직업 (스나이퍼 · 배틀 아처 — 재설계안 2판)
import job_motions_i  # noqa: E402,F401 — 0.51.0 2차 직업 (트릭스터 · 피에로 — 재설계안 2판)
import job_motions_j  # noqa: E402,F401 — 0.51.0 2차 직업 (스톰 랜서 · 드라군 — 2026-11-06)
import job_motions_k  # noqa: E402,F401 — 0.51.0 2차 직업 (소울 리퍼 · 엑시큐셔너 — 2026-11-06)
import job_motions_l  # noqa: E402,F401 — 0.51.0 2차 직업 (썬더로드 · 타이런트 — 2026-11-06)
import job_motions_m  # noqa: E402,F401 — 0.51.0 2차 직업 (세인트 · 워록 — 2026-11-06)
import job_motions_n  # noqa: E402,F401 — 0.51.0 2차 직업 (다크 나이트 — 2026-11-06 다시 · 피닉스 가드는 2026-11-28 지움)
import job_motions_o  # noqa: E402,F401 — 2026-11-28 새 각성 (자이언트 슬레이어 · 이그드라실 워든 — 워로드 · 피닉스 가드 자리)
import job_motions_p  # noqa: E402,F401 — 2027-01-02 정령술사 줄 (정령술사 · 엘리멘탈리스트 · 스피릿 브롤러)

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
POSES = os.path.join(ROOT, "src/main/resources/assets/mmorpg/motion/poses.json")
RULES = os.path.join(ROOT, "core/src/main/resources/mmorpg/rules_more.json")
JOBS = os.path.join(ROOT, "core/src/main/resources/mmorpg/jobs.json")
PREFIX = "jb_"


def job_skill_ids():
    d = json.load(open(JOBS, encoding="utf-8"))
    out = []
    for jid in d["order"]:
        for k in d["jobs"][jid]["skills"]:
            out.append(k["id"])
    adv = d.get("advance", {})  # 0.51.0 2차 직업 (각성 · 반전)
    for jid in adv.get("order", []):
        for k in adv["jobs"][jid]["skills"]:
            out.append(k["id"])
    return out


def is_job_key(k, ids):
    return k in ids or (":" in k and k.split(":")[0] in ids)


# 0.50.0 몸 움직임 (JobMove — 사용자 "플레이어 모션들이 역동적인게 내가 좋아하는 느낌"): 몸이 뜨거나 미끄러지는 동안의 다리. 동작 → [(시작 틱, 끝 틱, 꼴)] —
# 그 사이 열쇠의 다리 (rl · ll · rk · lk · root) 를 꼴로 덮고 양끝에 열쇠를 더함. 이 표에 있는 동작은 softLegs 를 끔 (몸이 옮겨지는 동안 걸음 다리가 나오지 않게)
AIR_LEGS = {
    "tuck": dict(rl=[-56, 0, 8], rk=96, ll=[-28, 0, -8], lk=82, root=[0.0, 0]),  # 뛰어올라 무릎을 당김
    "hop": dict(rl=[-34, 0, 6], rk=62, ll=[-12, 0, -6], lk=44, root=[0.0, 0]),  # 짧은 뜀
    "float": dict(rl=[-6, 0, 3], rk=16, ll=[8, 0, -3], lk=28, root=[0.0, 0]),  # 떠 있음 (발끝이 아래)
    "land": dict(rl=[-30, 0, 10], rk=62, ll=[-22, 0, -10], lk=56, root=[-0.2, 0]),  # 내려앉으며 웅크림
}
AIR = {
    "jb_swordsman_moon": [(2, 15, "tuck")],
    "jb_swordsman_ult": [(42, 49, "tuck"), (50, 55, "land")],
    "jb_warrior_crush": [(1, 5, "tuck"), (6, 9, "land")],
    "jb_spellblade_arcslash": [],
    "jb_spellblade_runedance": [(4, 34, "float")],
    "jb_spellblade_ult": [(3, 22, "tuck")],
    "jb_spellblade_ult_slash0": [(0, 12, "tuck")],
    "jb_spellblade_ult_slash1": [(0, 12, "tuck")],
    "jb_spellblade_ult_slash2": [(0, 12, "tuck")],
    "jb_spellblade_ult_thrust": [(0, 3, "tuck")],
    "jb_mage_bolts": [],
    "jb_mage_ult": [(3, 22, "float")],
    "jb_mage_ult_wave": [(0, 10, "float")],
    "jb_mage_ult_close": [(0, 8, "float")],
    "jb_archer_volley": [(1, 10, "hop")],
    "jb_archer_cross": [(1, 8, "tuck"), (8, 11, "land")],
    "jb_archer_blades": [(1, 9, "tuck")],
    "jb_assassin_bloom": [],
    "jb_lancer_triple": [],
    "jb_lancer_cyclone": [(2, 15, "tuck")],
    "jb_lancer_ult": [(41, 45, "hop")],
    "jb_reaper_reap": [],
    "jb_reaper_burst": [(1, 6, "tuck"), (8, 12, "land")],
    "jb_reaper_ult": [(2, 14, "float")],
    "jb_reaper_ult_drain": [(0, 10, "float")],
    "jb_reaper_ult_close": [(0, 2, "float")],
    # 2026-12-25 팔라딘 새 스킬셋: 썬더 콤보 (걸어 나가며 세 번 — 걸음 다리를 끔) · 라이트닝 러시 (4 ~ 13 뛰어올랐다 내려찍음) · 썬더 크로스 (0 ~ 6 제자리 뜀) ·
    # 성뢰의 십자가 (땅에 선 채 — 무릎 꿇음)
    "jb_paladin_smite": [],
    "jb_paladin_charge": [(5, 12, "tuck")],
    "jb_paladin_charge_slam": [(0, 3, "tuck"), (4, 7, "land")],
    "jb_paladin_quake": [(0, 5, "hop"), (6, 9, "land")],
    "jb_paladin_ult": [],
    "jb_priest_ult": [(3, 18, "float")],
    "jb_priest_ult_toll": [(0, 16, "float")],
    "jb_guardian_bash": [],
    "jb_guardian_ult": [(1, 9, "tuck"), (10, 14, "land")],
    # 0.51.0 2차 직업 (소드마스터 · 블러드 나이트 · 워로드 · 글래디에이터는 재설계안 2판 — 몸이 뜨는 단계의 다리를 job_motions_d · e 에서 직접 · softLegs 끔,
    # 아케인 블레이드 · 소드 콜러는 몸이 뜨지 않음)
    # 0.51.0 아크메이지 · 네크로맨서 (재설계안 2판 — 2026-11-06): 몸이 뜨지 않음 (완드 · 손짓만)
    # 0.51.0 스나이퍼 · 배틀 아처 (재설계안 2판 — 2026-11-06 · 2026-11-14 천벌의 사수 · 그림자 사수): 윙 스텝 (2 ~ 12 날갯짓에 뒤로 낮게 뜀) · 섀도 스위치 (몸은 뜨지 않음 —
    # 1 ~ 15 웅크려 분신이 뛰어드는 곳을 겨누다 12 에 자리를 바꿔 낮게 나타남). 저지먼트 · 헤븐즈 게이트 · 디바인 펀니시먼트 · 섀도 볼리 · 섀도 트랩 · 섀도 레기온은
    # 땅에 선 채
    "jb_sniper_snare": [(3, 10, "tuck"), (11, 14, "land")],
    "jb_battlearcher_dive": [(1, 15, "land")],
    # 0.51.0 트릭스터 · 피에로 (재설계안 2판 — 2026-11-06): 미라주 대시 (1 ~ 4 낮게 내달림 — 제 다리) · 핸드스프링 (0 ~ 8 재주넘기 — 몸 뒤집기 flip · 제 다리) 는
    # 걸음 다리를 끔. 섀도 스와프 · 트윈 리플렉션 · 미러 월드 (2026-11-07 3판) 의 순간 이동은 한 틱
    "jb_trickster_dash": [],
    "jb_pierrot_spring": [],
    # 0.51.0 스톰 랜서 · 드라군 (2026-11-06): 게일 드라이브 (0 ~ 5 바람을 타고 내달림 — 제 다리) · 드라군의 뜀 · 내리꽂음 (다리를 job_motions_j 에서 직접) 은
    # 걸음 다리를 끔
    "jb_stormlancer_drive": [],
    "jb_dragoon_tail": [],
    "jb_dragoon_jump": [],
    "jb_dragoon_jump_dive": [],
    "jb_dragoon_ult": [],
    # 0.51.0 소울 리퍼 · 엑시큐셔너 (2026-11-06): 리핑 크레센트 (0 ~ 4 낫을 끌며 내달림 — 제 다리) · 엄브럴 트레스패스 (그림자로 스며듦 · 웅크림 — 제 다리) ·
    # 페일 하베스트 :slam (제자리 뜀 — 제 다리) 은 걸음 다리를 끔. 2026-11-07 3판: 레이븐 시프트 (0 ~ 8 까마귀 떼로 날아감 — 보이지 않는 동안 웅크림 · 제 다리) 도
    # 걸음 다리를 끔 (섀도 스토크의 뜀 다리 뺌)
    "jb_soulreaper_crescent": [],
    "jb_soulreaper_trespass": [],
    "jb_soulreaper_ult_slam": [],
    "jb_executioner_raven": [],
    # 0.51.0 썬더로드 · 타이런트 (2026-11-06): 썬더스텝 (번개가 되어 솟구침 → :land 한 무릎으로 내려앉음) · 섀클 볼트 (4 ~ 10 사슬에 끌려감 — 어깨를 앞세움) ·
    # 스톨른 썬더 (32 ~ 44 뛰어올라 내려침) 는 제 다리 (job_motions_l) — 걸음 다리를 끔. 아크 스매시 · 필리지 · 그립 내리꽂음 · 던브레이커 새벽 · 콜로서스도 크게 내디딤 ·
    # 웅크림이라 걸음 다리를 끔 (job_motions_l 의 softLegs)
    "jb_thunderlord_step": [],
    "jb_thunderlord_step_land": [],
    "jb_tyrant_shackle": [],
    "jb_tyrant_ult": [],
    "jb_tyrant_ult_slam": [],
    # 0.51.0 세인트 (2026-11-06): 페탈 베일 · 에버블룸 꽃 피움도 크게 내디딤 · 웅크림이라 걸음 다리를 끔 (job_motions_m 의 softLegs) — 하트 어코드 · 글리머윙 ·
    # 소울본드 · 에버블룸의 긴 동작은 걸으며 쓰므로 걸음 다리를 둠. 2026-12-23 워록 리메이크: 크로스 · 윙 · 체인 · 창세록은 softLegs 끔, 생귄 레인은 움직이며 씀
    # 0.51.0 다크 나이트 (2026-11-06 다시 — 타락한 흑기사): 헝거 런지 (짐승처럼 엎드려 내달림 — 제 다리) 는 걸음 다리를 끔. 배시 · 무릎 꿇음 · 내디딤 · 웅크림
    # (job_motions_n 의 softLegs) 도 걸음 다리를 끔 (2026-11-28 피닉스 가드 윙 커버는 지움)
    # 2026-12-26 명계불 집행관: 데스 마치 (1 ~ 6 망치를 끌며 내달림 — 제 다리) · 헬 그립 :leap (1 ~ 9 뛰어올라 10 에 내려찍음 → 내려앉음) · 라스트 벨 :chop
    # (내리치고 웅크림 — 제 다리)
    "jb_darkknight_lunge": [],
    "jb_darkknight_feast_leap": [(1, 9, "tuck"), (10, 14, "land")],
    "jb_darkknight_ult_chop": [],
    # 2026-11-28 자이언트 슬레이어 · 이그드라실 워든 (job_motions_o): 퀘이크 리프 (1.6 ~ 12 뛰어올라 떨어짐 — 제 다리) · 오크 램 (0 ~ 3 방패를 앞세워 내달림 — 제
    # 다리) 은 걸음 다리를 끔. 나머지 내디딤 · 웅크림 · 무릎 꿇음도 softLegs 끔 — 월드 트리 포트리스의 버팀 (34 틱) 은 걸으며 쓸 수 있게 걸음 다리를 둠
    "jb_giantslayer_leap": [],
    "jb_yggwarden_ram": [],
}


def _keys(a, b, skip=()):
    """두 열쇠의 이름 (a 의 차례 → b 에만 있는 것 — 집합은 실행마다 차례가 달라 poses.json 이 매번 바뀜)"""
    return [k for k in list(a) + [x for x in b if x not in a] if k not in skip]


def _mix(a, b, s):
    """두 열쇠 값 사이 (수 · 수 목록 · 팔 {dir · bend · blade · face} — 방향은 다시 길이 1)"""
    if isinstance(a, (int, float)) and isinstance(b, (int, float)):
        return round(a + (b - a) * s, 4)
    if isinstance(a, list) and isinstance(b, list) and len(a) == len(b) and all(isinstance(x, (int, float)) for x in a + b):
        return [round(x + (y - x) * s, 4) for x, y in zip(a, b)]
    if isinstance(a, dict) and isinstance(b, dict):
        out = {}
        for k in _keys(a, b):
            if k in a and k in b:
                v = _mix(a[k], b[k], s)
                if k in ("dir", "blade", "face") and isinstance(v, list):
                    n = math.sqrt(sum(x * x for x in v)) or 1.0
                    v = [round(x / n, 4) for x in v]
                out[k] = v
            else:
                out[k] = copy.deepcopy(a.get(k, b.get(k)))
        return out
    return copy.deepcopy(b if s >= 0.5 else a)


def fill_key(mo, t):
    """0.51.0 t 에 열쇠가 없으면 앞 · 뒤 열쇠를 섞은 자세로 새로 만듦 (빈 열쇠는 팔 · 몸 · 몸 돎이 쉬는 자세로 읽혀 — MotionPoses — 몸이 뜨는 동안 팔이 잠깐 풀렸음)"""
    if t in mo.keys:
        return
    ts = sorted(mo.keys)
    prev = [x for x in ts if x < t]
    nxt = [x for x in ts if x > t]
    if not prev and not nxt:
        mo.keys[t] = {}
        return
    if not prev or not nxt:
        src = mo.keys[prev[-1] if prev else nxt[0]]
        mo.keys[t] = {k: copy.deepcopy(v) for k, v in src.items() if k != "ease"}
        return
    a, b = mo.keys[prev[-1]], mo.keys[nxt[0]]
    s = (t - prev[-1]) / (nxt[0] - prev[-1])
    mo.keys[t] = {k: _mix(a[k], b[k], s) if k in a and k in b else copy.deepcopy(a.get(k, b.get(k))) for k in _keys(a, b, ("ease",))}


def air_legs():
    """AIR 표를 동작 열쇠에 덮음 (0.50.0)"""
    by = {mo.name: mo for mo in K.MOTIONS}
    for name, spans in AIR.items():
        mo = by.get(name)
        if mo is None:
            raise SystemExit("AIR: 없는 동작 " + name)
        mo.head["softLegs"] = False
        for a, b, style in spans:
            legs = AIR_LEGS[style]
            ta, tb = mo.t(a), mo.t(b)
            for t in (ta, tb):
                fill_key(mo, t)
            for t, pose in mo.keys.items():
                if ta - 1e-9 <= t <= tb + 1e-9:
                    for k, v in legs.items():
                        pose[k] = list(v) if isinstance(v, list) else v


def borrow(ids):
    """2026-11-28 다른 스킬의 동작을 빌려 쓰는 열쇠 (2026-11-15 아스널 킹 · 블레이드 레인저 — rules_more MOTION.skills 에 손으로 맞춘 것, 이 도구에 그 스킬의
    동작이 없음) 는 그대로 두고, 지운 스킬 (스나이퍼 · 배틀 아처 · 워로드 · 피닉스 가드) 의 열쇠는 표에서 뺌 — 동작은 둠 (빌린 열쇠가 가리킴)"""
    names = {mo.name for mo in K.MOTIONS}
    old = json.loads(open(RULES, encoding="utf-8").read())["MOTION"]["skills"]
    for k in [k for k in K.TABLE if not is_job_key(k, ids)]:
        del K.TABLE[k]
    for k, v in old.items():
        if is_job_key(k, ids) and k not in K.TABLE and v in names:
            K.TABLE[k] = v


def write(check=False):
    ids = job_skill_ids()
    air_legs()
    borrow(ids)
    missing = [i for i in ids if i not in K.TABLE]
    stray = [k for k in K.TABLE if not is_job_key(k, ids)]
    if missing or stray:
        print("job motions: missing %s · stray %s" % (missing, stray))
        return 1
    # 왼손이 맨손인 동작: 첫 1인칭 왼팔 열쇠가 늦으면 처음에 내려 둠 (바닐라 쉬는 자리의 큰 팔 덩이가 잠깐 보이지 않게)
    for mo in K.MOTIONS:
        if mo.head.get("hands", {}).get("off") == "fist" and not any(0 < t <= mo.t(1.6) for t in mo.fpos):
            K.fpl(mo, 0.3, K.FP_LOW)
    src = open(POSES, encoding="utf-8").read()
    data = json.loads(src)
    # 차례: 손으로 쓴 동작 → 룬 (rn_) → 직업 스킬 (jb_) → 무기 스킬 (wp_ — tools/weapon_motions.py) — 룬 · 무기 스킬 도구와 같은 꼴
    ms = {k: v for k, v in data["motions"].items() if not k.startswith(PREFIX) and not k.startswith("wp_")}
    for mo in K.MOTIONS:
        m = mo.build()
        motion_arcs.densify(mo.name, m)
        ms[mo.name] = m
    for k, v in data["motions"].items():
        if k.startswith("wp_"):
            ms[k] = v
    data["motions"] = ms
    out = motion_arcs.fmt(data)
    rules_src = open(RULES, encoding="utf-8").read()
    rules = json.loads(rules_src)
    motion = rules["MOTION"]
    names = [mo.name for mo in K.MOTIONS]
    # skills: 무기 스킬 (그대로) → 직업 스킬 (직업 · 스킬 차례, 단계 열쇠는 그 스킬 뒤) → 룬 (그대로)
    old = motion["skills"]
    # 0.51.0 직업 스킬이 아닌 열쇠가 jb_ 동작을 가리키면 지운 스킬의 남은 열쇠 (재설계로 스킬 id 가 바뀜) — 버림
    skills = {k: v for k, v in old.items() if not k.startswith("rune:") and not is_job_key(k, ids) and not str(v).startswith(PREFIX)}
    order = {sid: i for i, sid in enumerate(ids)}
    for k in sorted(K.TABLE, key=lambda k: (order[k.split(":")[0]], k.count(":"), k)):
        skills[k] = K.TABLE[k]
    for k, v in old.items():
        if k.startswith("rune:"):
            skills[k] = v
    new_motion = dict(motion)
    new_motion["skills"] = skills
    new_motion["jobMotions"] = names
    rules_out = rules_src
    if new_motion != motion or list(new_motion["skills"]) != list(motion["skills"]):
        rules_out = K.write_motion_block(rules_src, new_motion)
    if check:
        bad = []
        if out != src:
            bad.append("poses.json")
        if rules_out != rules_src:
            bad.append("rules_more.json MOTION")
        if bad:
            print("job motions differ: " + ", ".join(bad) + " — python3 tools/job_motions.py")
            return 1
        print("job motions ok (%d motions, %d skill keys)" % (len(names), len(K.TABLE)))
        return 0
    if out != src:
        open(POSES, "w", encoding="utf-8").write(out)
    if rules_out != rules_src:
        open(RULES, "w", encoding="utf-8").write(rules_out)
    print("wrote %d job motions · %d skill keys" % (len(names), len(K.TABLE)))
    return 0


def listing():
    by = {}
    for k, v in K.TABLE.items():
        by.setdefault(v, []).append(k)
    for mo in K.MOTIONS:
        print("%-28s %3dt  %-40s %s" % (mo.name, mo.ticks, ", ".join(by.get(mo.name, [])), mo.about))


if __name__ == "__main__":
    if "--list" in sys.argv:
        listing()
        sys.exit(0)
    sys.exit(write(check="--check" in sys.argv))
