#!/usr/bin/env python3
"""룬 재개발 (2026-11-17) — 계열 없이 등급만 (등급마다 6 = 30) · 룬마다 재사용 · 스탯과 상관없는 룬 위력 → core/src/main/resources/mmorpg/rules_runes.json

사용자: "직업별 스탯별 룬 있는데 그거 없애고 그냥 표시를 없애라는 뜻 … 체감상 이게 힘룬이구나를 느끼게" · "덤을 주면 안된다 … 모든 룬이 밸런스가 맞고" ·
"받피증은 딜러들한테 안넣어주고 힐러랑 한정 룬에만" · "다 쿨타임도 다르게 해서 딜 사이클도 다르게" ·
"쿨 바꿔서 직업 스킬하고 딜타임 만들어둘건데 그사이에 꽂아넣을수 있도록" ·
"버프 같은 스킬도 쿨 살짝 다르게 해서 딜레이 만들기 + 검사면 검사랑 어울리는 룬 스킬이 있으면 해당하는 두 스킬에 쿨이 같게 설정" →
2026-11-17 "쿨타임이 너무 극단적인거 같아서 쿨타임을 정해줌 일반은 6~15초 이내에서 만들고 희귀는 12초~21초 사이 고귀는 15초~25초 사이
영웅은 27초~38초 사이 초월은 32초~50초 사이로" (판 1 의 쓰임별 필러 4 ~ 8초 · 딜타임 27.5 ~ 70초 대신 등급마다 범위 — GRADE_CD).

규칙 (claude/rune-job-synergy.md · Docs 「룬 재개발 컨셉 (초안)」):
- 예산 (총 배율) = 등급의 초당 값 × 재사용 (일반 400%/8초 · 희귀 700/12 · 고귀 1200/18 · 영웅 2000/26 · 초월 3200/36 — 초당 값은 그대로) → 재사용이 길면 한 번이 셈
- 재사용 = 등급 범위 안 (GRADE_CD — 일반 6 ~ 15 · 희귀 12 ~ 21 · 고귀 15 ~ 25 · 영웅 27 ~ 38 · 초월 32 ~ 50초) — 범위 안에 어울리는 직업 스킬 (pair) 이 있으면
  그 스킬과 같은 쿨 (jobs.json 과 맞는지 · 범위 안인지 여기서 봄 · 직업 스킬 하나에 룬 하나 · RUNE_SET.pairs → RuneScaleTest). 범위 안에 어울리는 스킬이 없으면 짝 없음
- 실효 = 예산 × 거리 (근 ×1.2 · 중 ×1.1 · 원 ×1.0) × 원소 (−5%) × (1 − 유틸) × 시간 보정 × 범위 보정 — Runes.damageScale (+ 거리 · scale)
- 시간 보정: 원거리 시전 룬 (cast) 은 선딜 보정 없음 (거리 보정 안) · 막는 선딜 (spread guard — 선딜 동안 피해 감소) 도 선딜 보정 없음
- 유틸 값 = 표의 값 × 등급 기준 재사용 ÷ 룬의 재사용 (RUNE_SET.baseCd — Runes.utilCdFactor: 한 번에 같은 유틸 → 쿨이 길면 드물게 켜져 초당 값이 작음)
- 2026-11-28 지키는 유틸 (버팀 · 회복 · 흡혈 · 받는 피해 감소 · 보호막 · 아군 보호) 은 쿨이 등급 기준보다 짧으면 지속 · 세기를 쿨 ÷ 기준 만큼 줄임 (사용자 "너가 말한대로 하자" —
  더 자주 켜지는 만큼 한 번을 줄여 켜져 있는 몫을 등급 기준 그대로 · FIT: 룬마다 줄인 비율, 그 유틸 값 = 표의 값 × 비율 → uCost)
- 룬 위력 = 네 스탯의 합 (한정 룬 식 — sum)
- 받는 피해 증가는 일반 룬에 없음 (한정 룬만)
- 동작 (fn) 은 처음에 옛 룬의 것을 이어 씀 (look = 옛 계열:등급 — 위르드식 그림 묶음), 새 컨셉 여덟은 비슷한 옛 동작 → 시범 · 등급 묶음에서 전용 동작으로

tools/rune_set.py            rules_runes.json 을 씀 + 표 (실효) 를 찍음
tools/rune_set.py --md       표를 마크다운으로
"""
import json
import math
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "core", "src", "main", "resources", "mmorpg")
OUT = os.path.join(RES, "rules_runes.json")

GRADES = ["common", "rare", "noble", "hero", "transcend"]
GRADE_KO = {"common": "일반", "rare": "희귀", "noble": "고귀", "hero": "영웅", "transcend": "초월"}
# 등급의 (예산 %, 재사용 초) — 초당 값 = 예산 ÷ 재사용
GRADE_BASE = {"common": (400, 8), "rare": (700, 12), "noble": (1200, 18), "hero": (2000, 26), "transcend": (3200, 36)}
# 2026-11-28 다섯째 한정 룬 기준 (예산 34 · 재사용 36초) — 초월 등급 상한의 "다음 등급" (사용자 "모두가 해당 룬을 쓸거 같다는거 있으면 없애": 그랜드 크로스 112%)
LIMITED_BASE = (3400, 36)
# 2026-11-17 등급마다 재사용 범위 (초 — 사용자가 정함, 양 끝 포함)
# 2026-11-18 받는 피해 감소의 기준 (오록스 차지 −30% · 2초 = 완전히 막은 시간 0.6초 — 표의 값 0.1)
REDUCE_REF = 0.3 * 2
# 2026-11-28 지원 룬 (사용자 "근접 및 힐러 등 같은 애들의 룬 추가가 필요할듯" → 고른 것 "회복 + 아군 버프 반반"): 피해 없음 — 예산 (등급 초당 값 × 쿨, 1 = 위력 P 의 100%)
# 을 모두 회복 · 버프로 (claude/rune-job-synergy.md "지원 룬의 회복 · 버프는 유틸 값으로 피해 몫을 치름 (그로브 블레싱처럼)"). 값의 기준:
#   회복 (최대 체력 × 회복 배율 — 쓴 사람 몫, 둘레 아군은 share): 그로브 블레싱 (희귀 15초 · 예산 8.75 → 0.1667)
#   가하는 피해 + · 받는 피해 − (나 · 아군 모두 같은 세기) 1% · 1초: 세계수의 가호 (한정 48초 · 예산 34 ÷ 36 × 48 = 45.3 → 40렙 125포인트 0돌 +20% · −20% 12초)
#   공격 속도 + 1% · 1초 = 가하는 피해 × 평타 몫 0.3 (claude/balance-check.md — 칼 지속 피해의 평타 몫 37%: 공격 속도는 평타만 빠르게 함)
#   이동 속도 + 1% · 1초: 칼바람 폭풍 (이동 속도 유틸 0.05 × 영웅 예산 20 = 1 ↔ 신속 I (+20%) 2.5초)
#   나쁜 효과 제거 하나 = 유틸 값 cleanse 0.05 × 예산 · 장판 회복 (자리에 남아야 받음) = 시간 보정의 장판과 같게 4초 안 +10% · 넘으면 +15%
SUPPORT_HEAL = 0.1667 / 8.75
SUPPORT_BUFF = (3400 / 36 * 48 / 100) / ((20 + 20) * 12)
SUPPORT_HASTE = SUPPORT_BUFF * 0.3
SUPPORT_MOVE = 1.0 / (20 * 2.5)
SUPPORT_TOL = 0.05
# 2026-11-28 다섯째 (사용자 "곱해져서 쌓이면 룬 쿨을 늘리거나 버프 지속 시간을 줄이거나 계수를 줄여"): 아군에게 거는 가하는 피해 + 는 서로 곱해짐 (RuneSupport.dealtMult ·
# RuneGrove — 나팔은 가호와 센 것 하나) → 같이 켜면 세기 × 세기 만큼 더 셈. 고른 것 = 계수 (세기) — 쿨 · 지속을 바꾸면 켜진 동안의 곱 (한 번의 크기) 은 그대로라서.
# 가하는 피해 + 1% · 1초의 값 = SUPPORT_BUFF × (1 + 곱해서 늘어나는 몫 중 제 몫): 같이 켜지는 묶음 (지원 룬의 buffUp 들 + 한정 세계수의 가호 — 125포인트 0돌 +20%) 을
# 모두 켰을 때 늘어나는 몫 (곱 − 합) 을 버프마다 나눔 (Shapley — 다른 버프 묶음 T 마다 Π T ÷ (|T| + 1)). 한정 룬 (세계수의 가호) 은 그대로 (값의 기준)
STACK_LIMITED = {"세계수의 가호": 0.20}
# 툴팁 · 설명 글의 기준 회복 배율 (40렙 125포인트 — 네 스탯 합 125 × perPoint 0.02 × 0.5 + 1)
SUPPORT_REF_SCALE = 2.25
# 2026-11-28 지키는 유틸 — 쿨이 등급 기준보다 짧은 룬은 지속 · 세기를 쿨 ÷ 기준 만큼 (룬의 fit = 줄인 비율 · 기준과 0.03 안)
GUARD_UTILS = {"undying", "heal", "lifesteal", "reduce", "shield", "allyGuard"}
FIT_TOL = 0.03

GRADE_CD = {"common": (6, 15), "rare": (12, 21), "noble": (15, 25), "hero": (27, 38), "transcend": (32, 50)}
RANGE = {"melee": 1.2, "mid": 1.1, "far": 1.0}
RANGE_KO = {"melee": "근", "mid": "중", "far": "원"}
ELEM_KO = {"fire": "불", "water": "물", "thunder": "전기", "ice": "얼음", "rock": "바위", "multi": "여럿"}
OLD_VISIBLE = ["str", "dex", "vit", "int", "axe", "bow", "assassin", "blade", "spirit"]

# 새 룬 30 — key · 이름 · 등급 · 재사용 · 거리 · 출처 (옛 계열.등급 — fn · 그림 묶음) · 원소 · 유틸 · 범위 · 시전 (초 — 원거리) · 덮어쓸 값 · 시간 표 덮기
# 설명 (desc · use) 은 컨셉 문서의 흐름을 줄인 것 — 받는 피해 증가 (표식 · 방어 깨짐) 는 뺌
SET = [
    # ---------------------------------------------------------------- 일반 (초당 50%) — pair = 같은 쿨의 어울리는 직업 스킬 id
    dict(key="earthbreaker", name="어스 브레이커", grade="common", cd=7, pair=["warrior_crush"], r="melee", src="str.common", elem="rock", u=["stun05"], a="narrow",
         desc="무기로 앞 땅을 내려찍어 바위 기둥이 솟음 · 기절", use="근접 부채꼴 · 기절 0.5초"),
    dict(key="boomerangaxe", name="부메랑 액스", grade="common", cd=8, pair=["frostraider_throw"], r="mid", src="axe.common", u=[], a="narrow",
         set={"buff": 0}, desc="룬 도끼를 회전시켜 던져 갔다가 돌아옴", use="직선 왕복 2타"),
    dict(key="galerush", name="게일 러시", grade="common", cd=12, pair=["swordsman_flash"], r="melee", src="dex.common", u=["blink"], a="narrow",
         desc="앞으로 돌진하며 지나간 자리를 벰", use="돌진 · 이동"),
    dict(key="icelance", name="아이스 랜스", grade="common", cd=6, pair=["mage_bolts"], r="far", src="int.common", elem="ice", u=["slow"], a="narrow", cast=0.5,
         set={"fn": "iceLance", "fire": 0, "slowTicks": 40, "slowAmp": 1}, spread={"t": 6}, desc="얼음 창을 쏴 꽂고 터뜨림 · 둔화", use="원거리 · 파열 · 둔화 2초"),
    dict(key="salamander", name="샐러맨더", grade="common", cd=7, pair=["necromancer_call"], r="mid", src="spirit.common", elem="fire", u=[], a="narrow",
         desc="샐러맨더를 불러 4초 동안 불덩이를 뱉게 함", use="소환 · 불덩이 4번"),
    # 2026-11-17 램파트 · 블레이드 헤일 · 아이스 랜스는 새 동작 (RuneSet · RuneInt.iceLance — 옛 동작을 빌리지 않음), look = 그림 묶음 계열 (꼬리표 · 빛)
    dict(key="rampart", name="램파트", grade="common", cd=15, pair=["guardian_throw"], r="melee", src="blade.noble", u=["reduce", "knock"], a="narrow", look="gladiator:common",
         set={"fn": "rampart", "ticks": 60, "reduce": 0.5, "knock": 0.9}, spread={"t": 60, "w": 60, "guard": True}, guard_sec=3,
         desc="빛의 방패 결계로 3초 버티고 앞으로 밀어 냄", use="받는 피해 −50% 3초 · 끝에 앞을 밀쳐냄"),
    # 2026-11-28 근접 딜 새 룬 (사용자 "근접 및 힐러 등 같은 애들의 룬 추가가 필요할듯" → 고른 것 "등급마다 2개 · 10개" · "근접 딜 5개 먼저"):
    # 옛 동작을 빌리지 않음 (src 없음 — 정의는 set 만, RuneMelee). 크로스 컷 = 민첩 (가는 칼 · 빠른 X) · 짝 암살자 블랙 로즈 8초
    dict(key="crosscut", name="크로스 컷", grade="common", cd=8, pair=["assassin_bloom"], r="melee", stat_fam="dex", look="blade:common", u=[], a="narrow",
         set={"fn": "crossCut", "mult": 1.6, "crush": 2.4, "range": 3.8, "cone": 120, "hold": 10, "multName": "X 베기 ", "crushName": "X 폭발",
              "flow": ["칼날을 X 자로 두 번 그어 앞 {range}칸을 벰", "{t:hold} 뒤 허공의 X 가 터짐"]},
         spread={"t": 13, "w": 3}, desc="칼날을 X 자로 두 번 그은 뒤 터뜨림", use="근접 X 베기 · 0.5초 뒤 폭발"),
    # 2026-11-28 지원 룬 다섯 (SUPPORT_* — 회복은 예산의 남는 몫 전부): 라이프 볼트 = 겨눈 아군 (없으면 나) 에게 생명의 빛살 · 짝 사제 루미너스 터치 6초
    dict(key="lifebolt", name="라이프 볼트", grade="common", cd=6, pair=["priest_heal"], r="far", stat_fam="vit", look="spirit:common", u=[], support=True,
         set={"fn": "lifeBolt", "range": 16, "splash": 3, "share": 0.5, "flight": 6,
              "flow": ["겨눈 아군 ({range}칸 — 없으면 나) 에게 생명의 빛살", "닿은 자리 둘레 {splash}칸 아군은 절반"]},
         desc="생명의 빛살로 겨눈 아군 (없으면 나) 을 회복 · 빛 꽃이 핌", use="회복 — 대상 {heal} · 둘레 아군 {ally}"),
    # 2026-12-03 새 룬 19 (사용자 "일반 3개 추가, 희귀 5개 추가, 고귀 7개 추가 영우 3개 추가 초월 1개 더 추가하자" → 컨셉 문서 「새 룬 19」 확인 "이대로 진행해") —
    # 1묶음 번개 다섯 (전기 원소 · 그림 묶음 storm = el_volt 남보랏빛 번개, RuneVolt). 스파크 체인 = 마력 · 원거리 시전 0.5초: 손끝에 번개가 모였다가 (charge 틱 — 시전) 겨눈 적에
    # 꽂히고 둘레의 안 맞은 적에게 chains 번 튐 (적마다 한 번 — 같은 적을 두 번 치지 않음, 0.12초마다). 동작 rn_chain_lightning 을 motionAt 틱 뒤 (쏘는 칸 = 꽂히는 틱)
    dict(key="sparkchain", name="스파크 체인", grade="common", cd=7, r="far", stat_fam="int", look="storm:common", elem="thunder", u=[], cast=0.5,
         set={"fn": "sparkChain", "mult": 1, "range": 18, "cone": 12, "chains": 4, "chainRange": 5, "gap": 2.4, "charge": 10, "motionAt": 9,
              "flow": ["손끝에 번개를 모아 겨눈 적 ({range}칸) 에 꽂음", "둘레 {chainRange}칸 안 맞은 적에게 {chains}번 튐 (0.12초마다)"]},
         spread={"t": 10, "w": 10}, desc="손끝에 모은 번개가 겨눈 적에 꽂힌 뒤 둘레 적에게 튐", use="원거리 · 연쇄 4번"),
    # 2026-12-03 새 룬 19 의 2묶음 물 넷 (물 원소 · 그림 묶음 tide = el_water 바닷빛 물 — 소용돌이 · 물대포 줄기 · 파도 · 물보라 왕관, RuneWater). 타이드 래시 = 민첩 · 중거리:
    # 손에서 뻗은 물 채찍이 앞 range 칸 부채꼴 (cone 도) 을 오른쪽 → 왼쪽 (first 틱), gap 틱 뒤 왼쪽 → 오른쪽으로 휘감아 침 · 둘째에 맞은 적을 pull 칸 끌어옴 (보스 제외).
    # 짝 이그드라실 워든 루트 그래스프 6초 (둘 다 끌어옴). 동작 rn_gale_slash (motionAt 틱 뒤 — 오른쪽 → 왼쪽 휘두름 0.1 ~ 3.6틱) → 둘째 맞는 틱 3틱 앞에
    # rn_blood_crescent (rune:tideLash:back — 왼쪽 → 오른쪽 0 ~ 3.6틱). 룬 동작은 rn_ 만 (MotionsTest)
    dict(key="tidelash", name="타이드 래시", grade="common", cd=6, pair=["yggwarden_grasp"], r="mid", stat_fam="dex", look="tide:common", elem="water", u=["pull"],
         set={"fn": "tideLash", "mult": 1.0, "crush": 1.0, "range": 7, "cone": 100, "first": 6, "gap": 10, "pull": 1.5, "motionAt": 3, "multName": "채찍 ",
              "crushName": "휘감기",
              "flow": ["물 채찍이 앞 {range}칸 부채꼴을 오른쪽 → 왼쪽", "{t:gap} 뒤 왼쪽 → 오른쪽 — 맞은 적을 {pull}칸 끌어옴"]},
         spread={"t": 16, "w": 6}, desc="물 채찍으로 앞 부채꼴을 두 번 휘감아 치고 끌어옴", use="중거리 부채꼴 2타 · 끌당"),
    # 2026-12-03 새 룬 19 의 3묶음 쏘고 던지는 다섯 (무속성 · 그림 묶음 strike = 검사의 은빛 달빛 묶음 el_steel + 새 그림 매 · 초승달 원반 · 빛의 활 — rune.RuneSky).
    # 피어싱 애로 = 민첩 · 원거리 시전 0.5초: 손 앞에 빛의 활이 그려지며 시위를 당김 (charge 틱 — 시전) → 빛의 화살이 앞 range 칸 (벽 앞까지) 을 일직선으로 꿰뚫음 (speed 칸/틱 ·
    # 폭 width 칸 · 맞은 적 모두) → 화살이 지나간 자리마다 split 틱 뒤 줄이 빛으로 갈라지며 한 번 더 (컨셉 0.3초 → 0.5초: 같은 적 10틱 — 몹 무적 시간).
    # 동작 rn_pierce_arrow (당긴 채 시작 · 1틱에 놓음) 을 motionAt 틱 뒤 (놓는 칸 = 쏘는 틱)
    dict(key="piercingarrow", name="피어싱 애로", grade="common", cd=10, r="far", stat_fam="dex", look="strike:common", u=[], cast=0.5,
         set={"fn": "lightPierce", "mult": 1.0, "crush": 1.0, "range": 24, "width": 1.4, "charge": 9, "speed": 3, "split": 10, "motionAt": 8,
              "multName": "빛 화살 ", "crushName": "빛줄 갈라짐",
              "flow": ["손 앞에 빛의 활을 그려 앞 {range}칸을 꿰뚫음", "{t:split} 뒤 지나간 줄이 빛으로 갈라지며 한 번 더"]},
         spread={"t": 20, "w": 10}, desc="빛의 활로 쏜 화살이 일직선을 꿰뚫고 지나간 줄이 빛으로 갈라짐", use="원거리 관통 2타"),
    # ---------------------------------------------------------------- 희귀 (초당 58%)
    dict(key="solarwave", name="솔라 웨이브", grade="rare", cd=13, pair=["swordmaster_echo"], r="mid", src="blade.rare", u=[], look="holy:rare",
         desc="크게 감아 가로로 베어 태양빛 검기를 날림", use="직선 관통 검기"),
    dict(key="chainarrow", name="체인 애로", grade="rare", cd=12, pair=["bladeranger_boomerang"], r="far", src="bow.rare", u=["root"], a="single", cast=0.5,
         set={"root": 30}, desc="룬 활로 쏜 화살이 첫 적을 땅에 사슬로 묶음", use="원거리 단일 · 묶음 1.5초"),
    dict(key="shadowstrike", name="섀도 스트라이크", grade="rare", cd=13, pair=["trickster_twin"], r="mid", src="dex.noble", u=[],
         set={"vuln": 0, "vulnTicks": 0}, desc="그림자 분신이 둘레 적들을 하나씩 등 뒤에서 벰", use="여러 적 · 기습"),
    dict(key="undine", name="운디네", grade="rare", cd=18, r="mid", src="spirit.rare", elem="water", u=["knock"], a="narrow",
         desc="운디네를 불러 물줄기를 세 번 쏘게 함", use="소환 · 관통 · 밀쳐냄"),
    dict(key="aurochs", name="오록스 차지", grade="rare", cd=12, pair=["darkknight_lunge"], r="melee", src="gladiator.rare", u=["blink", "knock", "reduce"], a="narrow",
         set={"range": 6, "bison": 1}, guard_sec=2, desc="들소 영혼과 함께 앞으로 돌진해 부딪힌 적을 밀쳐냄", use="돌진 · 밀쳐냄 · 받는 피해 −30%"),
    dict(key="grove", name="그로브 블레싱", grade="rare", cd=15, pair=["priest_hymn"], r="mid", src="vit.rare", u=[], support=True,
         # 2026-11-17 쿨 6 → 15초: 회복도 초당 그대로 (0.0667 × 15 ÷ 6)
         set={"heal": 0.1667, "pulses": 4, "gap": 15, "radius": 5, "share": 0.5}, desc="발밑에 새싹이 자라 빛 잎을 흩날리며 나와 둘레 아군을 회복",
         use="회복 — 나 37% · 아군 19% (3초)"),
    # 2026-11-28 근접 딜 새 룬: 브루탈 클리브 = 힘 (크게 쓸어 벰 · 갈라진 땅 · 낮은 쿵) · 짝 전사 램페이지 러시 12초
    dict(key="brutalcleave", name="브루탈 클리브", grade="rare", cd=12, pair=["warrior_charge"], r="melee", stat_fam="str", look="str:rare", u=["knock"],
         set={"fn": "brutalCleave", "mult": 4.2, "crush": 2.8, "radius": 5.0, "cone": 200, "knock": 0.8, "quake": 10, "multName": "휩쓸기 ", "crushName": "땅 터짐",
              "flow": ["거대한 칼로 앞 {radius}칸 반원을 쓸어 벰 · 밀쳐냄", "{t:quake} 뒤 벤 자리를 따라 땅이 터짐"]},
         spread={"t": 12, "w": 2}, desc="거대한 칼로 앞을 크게 쓸어 벤 뒤 땅이 터짐", use="앞 반원 · 밀쳐냄 · 땅 터짐"),
    # 2026-11-28 지원: 워 드럼 = 전쟁 북 세 번 · 나와 둘레 아군 공격 속도 + 이동 속도 (신속 I) · 짝 세인트 페탈 베일 12초 (이동 속도 +40% 3초)
    dict(key="wardrum", name="워 드럼", grade="rare", cd=12, pair=["saint_veil"], r="mid", stat_fam="vit", look="str:rare", u=[], support=True,
         set={"fn": "warDrum", "haste": 0.35, "speedAmp": 0, "buffTicks": 100, "radius": 8, "beats": 3, "beatGap": 6,
              "flow": ["전쟁 북을 {beats}번 울림 — 나와 둘레 {radius}칸 아군 {t:buffTicks}"]},
         desc="전쟁 북을 세 번 울려 나와 둘레 아군을 북돋움", use="공격 속도 +35% · 이동 속도 +20% (5초)"),
    # 2026-12-03 새 룬 19 번개: 라이트닝 스트라이크 = 마력 · 원거리 시전 0.6초 — 조준한 곳 하늘에 작은 먹구름 → 벼락 세 줄기 (gap 틱마다 · 둘레 radius 칸 — 셋째가 가장 큼 · 기절).
    # 컨셉의 0.4초 간격은 같은 적 10틱 (몹 무적 시간) 에 걸려 0.5초. 동작 rn_divine_smite (12틱에 내리침 = 첫 벼락)
    dict(key="lightningstrike", name="라이트닝 스트라이크", grade="rare", cd=14, r="far", stat_fam="int", look="storm:rare", elem="thunder", u=["stun05"], cast=0.6,
         set={"fn": "lightningStrike", "mult": 1.0, "hits": 2, "crush": 1.6, "radius": 3, "range": 20, "first": 12, "gap": 10, "stun": 10, "multName": "벼락 ", "crushName": "셋째 벼락",
              "flow": ["조준한 곳 ({range}칸) 하늘에 먹구름", "{t:gap}마다 벼락 세 줄기 — 둘레 {radius}칸", "셋째 벼락에 {t:stun} 기절"]},
         spread={"t": 32, "w": 12}, desc="조준한 곳에 먹구름이 끼고 벼락 세 줄기가 떨어짐 · 기절", use="원거리 장판 3타 · 기절 0.5초"),
    # 2026-12-03 새 룬 19 물: 메일스트롬 = 마력 · 중거리 · 장판 — 조준한 곳 (range 칸 안) 땅에 소용돌이 (반지름 radius 칸) 가 first 틱부터 gap 틱마다 물살로 hits 번 치며
    # 가운데로 끌어당기고 (pull — 보스 제외) 끝 (first + hits × gap 틱) 에 가운데서 물기둥이 솟아 터지며 띄움 (lift — 보스 제외). 동작 rn_maelstrom (휘젓다가 두 손을 치켜듦 = 물기둥)
    dict(key="maelstrom", name="메일스트롬", grade="rare", cd=19, r="mid", stat_fam="int", look="tide:rare", elem="water", u=["pull", "lift"],
         set={"fn": "whirlpool", "mult": 1.0, "hits": 5, "crush": 2.5, "radius": 3.5, "range": 8, "first": 8, "gap": 10, "pull": 0.35, "lift": 0.75,
              "multName": "물살 ", "crushName": "물기둥",
              "flow": ["조준한 곳 ({range}칸 안) 에 소용돌이 (반지름 {radius}칸)", "{t:gap}마다 물살 {hits}번 — 가운데로 끌어당김", "끝에 물기둥이 솟아 터지며 띄움"]},
         spread={"t": 58, "w": 8, "zone": True}, desc="소용돌이가 적을 가운데로 끌어당기며 휘감고 물기둥으로 띄움", use="장판 2.5초 · 끌당 · 띄움"),
    # 2026-12-03 새 룬 19 쏘고 던지는 다섯: 팰컨 다이브 = 민첩 · 원거리 단일 — 빛의 매가 어깨에서 날아올라 겨눈 적 (range 칸 · cone 도 안) 위를 돌고 first 틱부터 gap 틱마다
    # 내리꽂힘 (hits 번 + 넷째 = 가장 큰 급강하 · 둘레 radius 칸 — 좁은 범위). 컨셉 0.4초 간격 → 0.5초 (같은 적 10틱). 짝 팬텀 아처 애로우 레인 15초.
    # 동작 rn_falcon_strike (1틱에 매를 띄우고 4.4 · 14.4 · 24.4 · 34.4 틱에 가리킴 = 급강하 셋)
    dict(key="falcondive", name="팰컨 다이브", grade="rare", cd=15, pair=["archer_blades"], r="far", stat_fam="dex", look="strike:rare", u=[], a="narrow",
         set={"fn": "falconDive", "mult": 1.0, "hits": 3, "crush": 2.0, "range": 24, "cone": 12, "radius": 1.5, "first": 14, "gap": 10,
              "multName": "급강하 ", "crushName": "마지막 급강하",
              "flow": ["빛의 매가 겨눈 적 ({range}칸) 위를 돎", "{t:gap}마다 네 번 내리꽂힘", "넷째가 가장 큼 — 둘레 {radius}칸"]},
         spread={"t": 44, "w": 14}, desc="빛의 매가 겨눈 적 위를 돌다가 네 번 내리꽂힘", use="원거리 단일 4타"),
    # 블레이드 팬 = 민첩 · 중거리: 손을 휘둘러 (throwAt 틱) 칼날 blades 개를 앞 부채꼴 (fan 도 · range 칸) 로 던짐 — 칼날은 speed 칸/틱으로 날아 처음 닿은 적 · 벽 · 끝에 박힘
    # (적마다 한 번) → burst 틱에 박힌 칼날이 한꺼번에 터짐 (둘레 radius 칸 — 적마다 한 번). 동작 rn_blade_fan (2.2틱에 던짐)
    dict(key="bladefan", name="블레이드 팬", grade="rare", cd=13, r="mid", stat_fam="dex", look="strike:rare", u=[],
         set={"fn": "fanBlades", "mult": 1.0, "crush": 1.5, "blades": 7, "fan": 70, "range": 10, "speed": 1.5, "throwAt": 2, "burst": 19, "radius": 1.6,
              "multName": "칼날 ", "crushName": "칼날 터짐",
              "flow": ["칼날 {blades}개를 앞 부채꼴 ({fan}° · {range}칸) 로 던짐", "박힌 칼날이 한꺼번에 터짐 — 둘레 {radius}칸"]},
         spread={"t": 19, "w": 4}, desc="칼날 일곱을 부채꼴로 던지고 박힌 칼날을 한꺼번에 터뜨림", use="중거리 부채꼴 · 터짐"),
    # 2026-12-03 새 룬 19 의 4묶음 힘 · 체력 · 지원 다섯 (rune.RuneBrawn — 땅 · 바위 · 사슬, 지원 둘은 rune.RuneWater 의 물결 그림).
    # 어퍼 크래시 = 힘 · 근거리: slashAt 틱에 무기로 앞 range 칸 (cone 도) 을 퍼 올려 벰 (앞을 보는 세로 칼빛 · 흙기둥) · 맞은 적을 lift 칸 띄움 (보스 제외) → 뛰어올라
    # (몸이 포물선 — 앞으로 조금) slam 틱에 공중에서 내리꽂아 내려선 자리 둘레 radius 칸 (충격 고리 · 금 간 땅 · 튀는 돌). 동작 rn_lift_slam (2틱에 퍼 올림 · 18틱에 내리꽂음)
    dict(key="uppercrash", name="어퍼 크래시", grade="rare", cd=17, r="melee", stat_fam="str", look="terra:rare", u=["lift"],
         set={"fn": "upperCrash", "mult": 1.0, "crush": 1.6, "range": 3.2, "cone": 120, "lift": 2, "radius": 3.0, "slashAt": 2, "slam": 18,
              "multName": "올려 베기 ", "crushName": "내리꽂기",
              "flow": ["무기로 앞 {range}칸을 퍼 올려 적을 {lift}칸 띄움", "뛰어올라 공중에서 내리꽂음 — 둘레 {radius}칸"]},
         spread={"t": 18, "w": 2}, desc="무기로 퍼 올려 띄운 적을 뛰어올라 공중에서 내리꽂음", use="근접 띄움 · 내리꽂기 2타"),
    # ---------------------------------------------------------------- 고귀 (초당 67%)
    dict(key="fissureslam", name="피셔 슬램", grade="noble", cd=16, r="mid", src="str.noble", u=["lift"], a="narrow",
         set={"vuln": 0, "vulnTicks": 0}, desc="위에서 아래로 내려찍어 앞 땅을 가름 · 띄움", use="직선 관통 · 띄움"),
    dict(key="bladehail", name="블레이드 헤일", grade="noble", cd=15, pair=["bloodknight_chains"], r="melee", src="dex.hero", u=[],
         set={"fn": "bladeHail", "speedTicks": 0}, spread={"t": 44, "w": 4, "zone": True}, desc="둘레에 룬 칼날이 우박처럼 꽂힘 (움직일 수 있음)", use="둘레 연타 · 장판"),
    dict(key="thundervolley", name="썬더 볼리", grade="noble", cd=15, pair=["arsenalking_rain"], r="far", src="bow.noble", elem="thunder", u=["leap"], cast=0.5,
         desc="뒤로 뛰며 번개 화살을 부채꼴로 쏨", use="뒤로 도약 · 부채꼴 연사"),
    dict(key="frostburst", name="프로스트 버스트", grade="noble", cd=15, pair=["frostraider_shatter"], r="melee", src="int.rare", elem="ice", u=["stun1"],
         desc="발을 굴러 둘레에 얼음 가시를 솟게 함 · 빙결", use="둘레 · 빙결 1초"),
    dict(key="firestorm", name="파이어 스톰", grade="noble", cd=18, pair=["warlock_nova"], r="far", src="int.noble", elem="fire", u=["pull"], cast=0.7,
         desc="겨눈 곳에 불기둥 소용돌이 · 끌어당김", use="장판 · 끌어당김"),
    dict(key="fortress", name="포트리스 슬램", grade="noble", cd=22, r="melee", src="golem.rare", elem=None, u=["shield"],
         desc="땅을 내리쳐 둘레에 성벽 조각을 세웠다가 쓰러뜨림 · 몸을 지킴", use="둘레 2타 · 보호막"),
    # 2026-11-28 근접 딜 새 룬: 팬텀 스러스트 = 민첩 (빠른 찌르기 · 그림자 분신) · 짝 피에로 벌룬 퍼레이드 15초
    dict(key="phantomthrust", name="팬텀 스러스트", grade="noble", cd=15, pair=["pierrot_balloon"], r="melee", stat_fam="dex", look="assassin:noble", u=[], a="narrow",
         set={"fn": "phantomThrust", "mult": 3.0, "hits": 2, "crush": 4.0, "length": 5.5, "width": 1.3, "gap": 10, "multName": "분신 찌르기 ", "crushName": "환영 창",
              "flow": ["앞 {length}칸을 꿰뚫어 찌름", "그림자 분신 둘이 함께 찌름 → 셋이 환영 창으로"]},
         spread={"t": 21, "w": 1}, desc="그림자 분신들과 함께 앞을 세 번 꿰뚫음", use="직선 관통 3연타"),
    # 2026-11-28 지원: 새크리드 서클 = 발밑 성스러운 원 (자리에 남음 · 5초 — 장판 4초 넘게 +15%) · 처음에 나쁜 효과 하나 제거 · 짝 세인트 글리머윙 15초
    dict(key="sacredcircle", name="새크리드 서클", grade="noble", cd=15, pair=["saint_wing"], r="mid", stat_fam="vit", look="holy:noble", u=[], support=True,
         zone=True, set={"fn": "sacredCircle", "radius": 4.5, "pulses": 6, "gap": 20, "share": 0.5, "cleanse": 1, "zoneTicks": 100,
                         "flow": ["발밑 반지름 {radius}칸 성스러운 원 {t:zoneTicks}", "안의 나 · 아군 회복 (아군은 절반)", "처음에 나쁜 효과 {cleanse}개 제거"]},
         desc="발밑에 성스러운 원 — 안의 아군 회복 · 나쁜 기운을 걷음", use="장판 5초 — 나 {heal} · 아군 {ally} · 나쁜 효과 하나 제거"),
    # 2026-12-03 새 룬 19 번개: 스태틱 케이지 = 마력 · 원거리 시전 0.7초 — 조준한 곳에 번개 기둥 여섯이 둥글게 솟아 우리 → 기둥 사이 번개가 gap 틱마다 안의 적을 hits 번 →
    # 우리가 오그라들며 터짐 (기절). 동작 rn_static_prison (창을 꽂고 10틱에 움켜쥠 = 첫 번개)
    dict(key="staticcage", name="스태틱 케이지", grade="noble", cd=21, r="far", stat_fam="int", look="storm:noble", elem="thunder", u=["stun1"], cast=0.7,
         set={"fn": "staticCage", "mult": 1.0, "hits": 4, "crush": 3.0, "radius": 3, "range": 18, "pillars": 6, "first": 10, "gap": 10, "stun": 20, "multName": "감전 ",
              "crushName": "우리 붕괴",
              "flow": ["조준한 곳 ({range}칸) 에 번개 기둥 {pillars}개 우리 (반지름 {radius}칸)", "{t:gap}마다 기둥 사이 번개가 안의 적을 {hits}번",
                       "우리가 오그라들며 터짐 — {t:stun} 기절"]},
         spread={"t": 50, "w": 10, "zone": True}, desc="번개 기둥 우리가 안의 적을 감전시키고 오그라들며 터짐", use="원거리 장판 5타 · 기절 1초"),
    # 썬더 클리브 = 힘 · 근거리 — 번개를 감은 무기를 치켜들어 앞 range 칸을 내려찍고 (동작 rn_execute 8틱), 찍은 자리에서 번개 forks 갈래가 땅을 타고 앞 forkLen 칸까지 뻗어
    # crawl 틱 뒤 갈래 끝 · 길에서 터짐 (적마다 한 번)
    dict(key="thundercleave", name="썬더 클리브", grade="noble", cd=19, r="melee", stat_fam="str", look="storm:noble", elem="thunder", u=[],
         set={"fn": "thunderCleave", "mult": 2.0, "crush": 1.0, "range": 3.5, "cone": 110, "slam": 8, "forks": 3, "forkLen": 7, "fan": 26, "crawl": 10, "multName": "내려찍기 ",
              "crushName": "번개 갈래",
              "flow": ["번개를 감은 무기로 앞 {range}칸을 내려찍음", "찍은 자리에서 번개 {forks}갈래가 땅을 타고 앞 {forkLen}칸까지 뻗어 터짐"]},
         spread={"t": 18, "w": 8}, desc="번개를 감은 무기로 내려찍고 세 갈래 번개가 땅을 타고 뻗어 터짐", use="근접 내려찍기 · 앞 7칸 세 갈래"),
    # 2026-12-03 새 룬 19 물: 하이드로 캐논 = 마력 · 원거리 시전 0.8초 — 두 손 앞에 물이 모였다가 (charge 틱 — 시전) 조준한 곳 (range 칸 · 벽 앞까지) 까지 물대포가
    # 꿰뚫음 (폭 width 칸 · 맞은 적 모두 · 밀쳐냄 knock — 보스 제외), burst 틱 뒤 끝에서 물이 터져 둘레 splash 칸을 한 번 더. 동작 rn_palm_blast (motionAt 틱 뒤 — 두 손을
    # 내지르는 칸 = 쏘는 틱)
    dict(key="hydrocannon", name="하이드로 캐논", grade="noble", cd=18, r="far", stat_fam="int", look="tide:noble", elem="water", u=["knock"], cast=0.8,
         set={"fn": "hydroCannon", "mult": 1.0, "crush": 0.5, "range": 20, "width": 2, "splash": 3, "charge": 16, "burst": 12, "knock": 0.9, "motionAt": 6,
              "multName": "물대포 ", "crushName": "물 터짐",
              "flow": ["두 손에 모은 물대포가 조준한 곳 ({range}칸) 까지 꿰뚫음", "폭 {width}칸 · 맞은 적은 밀려남", "{t:burst} 뒤 끝에서 터짐 — 둘레 {splash}칸"]},
         spread={"t": 28, "w": 16}, desc="두 손 앞에 모은 물을 거대한 물대포로 쏘아 꿰뚫고 끝에서 터뜨림", use="원거리 관통 · 밀쳐냄 · 끝 폭발"),
    # 2026-12-03 새 룬 19 쏘고 던지는 다섯: 크레센트 글레이브 = 민첩 · 중거리 — 초승달 원반을 겨눈 적 (range 칸 · cone 도 — 없으면 앞으로 range 칸) 에게 던져 (throwAt 틱 ·
    # speed 칸/틱) 둘레 bounceRange 칸의 안 맞은 적 bounces 명 사이를 gap 틱마다 튀며 벰 (적마다 한 번 — 컨셉 0.15초 → 0.2초: 툴팁이 0.1초 단위) → 마지막 적에서 돌다가 (첫 적을 친 지 10틱 넘게 — 같은 적 10틱)
    # 손으로 휘어 돌아오며 지나는 길 (폭 width 칸) 의 적을 다시 벰. 짝 검사 문라이트 서클 15초 (달). 동작 rn_axe_boomerang (0.9틱에 던지고 21.8틱에 받음)
    dict(key="crescentglaive", name="크레센트 글레이브", grade="noble", cd=15, pair=["swordsman_moon"], r="mid", stat_fam="dex", look="strike:noble", u=[],
         set={"fn": "crescentGlaive", "mult": 1.0, "crush": 1.0, "range": 12, "cone": 14, "bounces": 5, "bounceRange": 6, "speed": 1.5, "gap": 4, "width": 1.4,
              "throwAt": 1,
              "multName": "튀며 베기 ", "crushName": "돌아오며 베기",
              "flow": ["초승달 원반을 겨눈 적 ({range}칸) 에게 던짐", "둘레 {bounceRange}칸 적 {bounces}명 사이를 {t:gap}마다 튐", "손으로 돌아오며 지나는 길을 다시 벰"]},
         spread={"t": 13, "w": 3}, desc="초승달 원반이 적 사이를 튀며 베고 손으로 돌아오며 다시 벰", use="중거리 연쇄 · 돌아오며 2타"),
    # 2026-12-03 새 룬 19 의 4묶음: 볼더 토스 = 힘 · 원거리 시전 0.6초 · 바위 — 땅에서 큰 바위 (3D) 를 뜯어 머리 위로 들고 (0 ~ throwAt 틱) 조준한 곳 (range 칸) 으로 던짐
    # (포물선 · throwAt 틱부터 flight 틱 — 떨어지는 틱 = 시전) → 떨어진 자리에서 깨지며 둘레 radius 칸 (위력 × mult · 기절 stun 틱) → 깨진 조각이 사방으로 튀어 shardAt 틱 뒤
    # 둘레 shardRadius 칸 (위력 × crush). 짝 자이언트 슬레이어 타이탄 스윕 16초. 동작 rn_titan_smash (두 손을 머리 위로 든 채 시작 · 6틱에 앞으로 내던짐 — 바위는
    # 땅에서 뜯겨 두 손 위로 떠오름)
    dict(key="bouldertoss", name="볼더 토스", grade="noble", cd=16, pair=["giantslayer_sweep"], r="far", stat_fam="str", look="terra:noble", elem="rock", u=["stun05"],
         cast=0.6,
         set={"fn": "boulderToss", "mult": 1.0, "crush": 0.6, "range": 16, "radius": 3.5, "shardRadius": 5, "throwAt": 6, "flight": 6, "shardAt": 10, "stun": 10,
              "multName": "바위 ", "crushName": "튀는 조각",
              "flow": ["땅에서 큰 바위를 뜯어 머리 위로 듦", "조준한 곳 ({range}칸) 에 던져 둘레 {radius}칸 · 기절 {t:stun}", "깨진 조각이 튀어 둘레 {shardRadius}칸을 한 번 더"]},
         spread={"t": 22, "w": 12}, desc="땅에서 뜯은 큰 바위를 던져 깨뜨리고 조각이 튐", use="원거리 광역 · 기절 0.5초 · 조각"),
    # 체인 훅 = 체력 · 중거리: throwAt 틱에 사슬 갈고리 (3D) 를 겨눈 적 (range 칸 · cone 도) 에게 던져 fly 틱에 걸고 (위력 × mult) pullTicks 틱에 내 앞으로 끌어옴 (보스는
    # 끌려오지 않음) → slamAt 틱에 사슬을 머리 위로 휘둘러 끌어온 자리를 내려침 (둘레 radius 칸 · 위력 × crush · 기절 stun 틱). 동작 rn_chain_hook (0.8틱에 던짐 · 4.4틱에
    # 당김) → slamAt − 8 틱에 rn_war_chains_slam (rune:hookSlam:slam — 8.4틱에 내려침)
    dict(key="chainhook", name="체인 훅", grade="noble", cd=17, r="mid", stat_fam="vit", look="gladiator:noble", u=["pull", "stun05"],
         set={"fn": "hookSlam", "mult": 1.0, "crush": 1.5, "range": 12, "cone": 30, "radius": 2.5, "throwAt": 1, "fly": 3, "pullTicks": 4, "slamAt": 17, "stun": 10,
              "multName": "갈고리 ", "crushName": "사슬 내려치기",
              "flow": ["사슬 갈고리를 겨눈 적 ({range}칸) 에게 던져 내 앞으로 끌어옴", "사슬을 휘둘러 내려침 — 둘레 {radius}칸 · 기절 {t:stun}"]},
         spread={"t": 17, "w": 4}, desc="사슬 갈고리로 적을 끌어와 사슬로 내려침", use="중거리 끌당 · 내려치기 · 기절 0.5초"),
    # 지원: 워터 베일 = 체력 · 중거리 — 물의 장막이 둘레 radius 칸 아군 (나 포함 · 둘레 아군은 share 몫) 을 감싸 shieldTicks 틱 보호막 (값 = 회복과 같은 비율 SUPPORT_HEAL — 막은
    # 만큼 = 회복한 만큼, 컨셉 "보호막 값의 기준은 회복과 같은 비율로 새로 정함") → 끝날 때 남은 보호막의 endHeal 만큼 회복 (다 막으면 0 — 보호막 값 안이라 따로 셈하지
    # 않음). 동작 rn_spirit_water
    dict(key="waterveil", name="워터 베일", grade="noble", cd=20, r="mid", stat_fam="vit", look="tide:noble", u=[], support=True,
         set={"fn": "waterVeil", "radius": 8, "shieldTicks": 120, "share": 0.5, "endHeal": 0.5,
              "flow": ["물의 장막이 둘레 {radius}칸 아군 (나 포함) 을 감쌈", "보호막 {t:shieldTicks} (아군은 절반)", "끝날 때 남은 보호막의 절반만큼 회복"]},
         desc="물의 장막으로 나와 둘레 아군을 감싸 보호막 · 끝에 회복", use="보호막 6초 — 나 {shield} · 아군 {allyShield} · 끝에 회복"),
    # ---------------------------------------------------------------- 영웅 (초당 77%)
    dict(key="titanhammer", name="타이탄 해머", grade="hero", cd=37, pair=["warrior_spirit"], r="melee", src="str.hero", u=["leap", "stun1"],
         set={"range": 12}, desc="겨눈 곳으로 높이 뛰어 거대한 망치와 함께 내려찍음 · 기절", use="도약 · 기절 1초"),
    # 2026-11-17 룬 재블린은 새 동작 (RuneSet.javelin — 어깨 위 3D 빛의 창 · 창 던지기 동작, 옛 저격의 활 시위 · 석궁 소리가 설명 "던짐" 과 어긋났음 · CI 44046252216)
    dict(key="runejavelin", name="룬 재블린", grade="hero", cd=27.5, pair=["archer_burst"], r="far", src="bow.hero", u=[], a="single", cast=1.0,
         set={"fn": "javelin", "charge": 20, "len": 3.0, "push": 0}, spread={"t": 21, "w": 21}, desc="빛의 창을 만들어 던짐 — 처음 맞은 적에 꽂혀 터짐",
         use="원거리 단일 큰 한 방"),
    dict(key="shadowblitz", name="섀도 블리츠", grade="hero", cd=29.5, pair=["trickster_waltz"], r="mid", src="assassin.hero", u=["blink"], a="single",
         set={"vuln": 0, "vulnTicks": 0}, desc="대상 등 뒤로 순간 이동해 난도질", use="단일 연타 · 순간 이동"),
    dict(key="blizzard", name="블리자드", grade="hero", cd=34.5, pair=["frostraider_jotunn"], r="far", src="int.hero", elem="ice", u=["slow"], cast=0.8,
         desc="겨눈 곳 하늘에 구름을 모아 눈보라 · 둔화", use="장판 · 둔화"),
    dict(key="gnome", name="노움", grade="hero", cd=32.5, pair=["necromancer_blight"], r="mid", src="spirit.hero", elem="rock", u=["root"], a="narrow",
         desc="노움을 불러 바위 가시를 일으킴 · 묶음", use="소환 · 묶음 1초"),
    # 2026-11-18 코드 감사 (사용자 "정체성은 값, 덤은 줄임"): 0.5초마다 둘레 적을 밀쳐냄 0.7 (5초 — 방벽 밖으로 밀어냄) 이 표에 없던 유틸 → 밀쳐냄 값
    dict(key="bastion", name="바스티온", grade="hero", cd=32, pair=["guardian_bulwark"], r="melee", src="vit.hero", u=["allyGuard", "knock"], look="gladiator:hero",
         set={"reduce": 0.2, "ticks": 100, "pulse": 10}, spread={"t": 100, "zone": True},
         desc="방패 벽을 둘러 세워 아군을 지키고 안의 적을 침", use="장판 5초 · 아군 받는 피해 −20%"),
    # 2026-11-28 근접 딜 새 룬: 모탈 스트라이크 = 힘 (크게 젖혔다 내려찍는 한 방) · 짝 소드마스터 드래곤 블러드 27초
    # 2026-11-28 사거리 4.5 → 6칸 (영상 무대의 앞 과녁 5칸 — CI 46099514617 "film cast vanilla_mortalstrike_hero" 대상 없음): 하늘에서 내리꽂는 검이라 손 닿는 거리보다 넉넉히
    dict(key="mortalstrike", name="모탈 스트라이크", grade="hero", cd=27, pair=["swordmaster_blood"], r="melee", stat_fam="str", look="axe:hero", u=[], a="single",
         set={"fn": "mortalStrike", "mult": 14, "crush": 6.7692, "range": 6.0, "cone": 50, "wound": 10, "multName": "처형 일격 ", "crushName": "상처 터짐",
              "flow": ["앞 {range}칸의 적 하나에 처형의 검을 내리꽂음", "{t:wound} 뒤 깊은 상처가 터짐"]},
         spread={"t": 18, "w": 8}, desc="처형의 검을 한 적에게 내리꽂고 상처를 터뜨림", use="단일 큰 한 방 · 상처 터짐"),
    # 2026-11-28 지원: 발키리 송 = 발키리의 노래 · 나와 둘레 아군 가하는 피해 + · 받는 피해 − (받는 피해 감소는 다른 감소와 겹치지 않음 — 가호와 같음) · 짝 워록 애시본 37초
    dict(key="valkyriesong", name="발키리 송", grade="hero", cd=37, pair=["warlock_ash"], r="mid", stat_fam="vit", look="gladiator:hero", u=[], support=True,
         # 2026-11-28 다섯째 가하는 피해 +15 → +13% (에덴 블룸 · 세계수의 가호와 곱해지는 제 몫 +18.5% — stack_premium)
         set={"fn": "valkyrieSong", "buffUp": 0.13, "buffCut": 0.15, "buffTicks": 200, "radius": 8, "descend": 12,
              "flow": ["발키리의 노래 — 나와 둘레 {radius}칸 아군 {t:buffTicks}", "받는 피해 감소는 다른 감소와 겹치지 않음",
                       "가하는 피해는 다른 버프와 곱 (세기에 반영)"]},
         desc="발키리의 노래가 나와 둘레 아군에게 전장의 가호를 내림", use="가하는 피해 +13% · 받는 피해 −15% (10초)"),
    # 2026-12-03 새 룬 19 번개: 스톰 클라우드 = 마력 · 원거리 시전 0.8초 · 장판 — 조준한 곳 하늘에 큰 먹구름 (반지름 radius 칸) 이 머물며 gap 틱마다 구름 아래 적에게 벼락
    # (가까운 적부터 돌아가며 · 둘레 strike 칸 · hits 번) → 끝에 구름 가운데로 큰 벼락 (둘레 finalRadius 칸). 짝 아크메이지 셀레스티얼 오빗 30초 (둘 다 가까운 적에게 차례로).
    # 동작 rn_thundercloud (12틱에 겨눔 = 첫 벼락)
    dict(key="stormcloud", name="스톰 클라우드", grade="hero", cd=30, pair=["arcmage_orbit"], r="far", stat_fam="int", look="storm:hero", elem="thunder", u=[], cast=0.8,
         set={"fn": "stormCloud", "mult": 1.0, "hits": 9, "crush": 4.0, "radius": 7, "strike": 2, "range": 22, "first": 12, "gap": 10, "finalRadius": 5, "multName": "벼락 ",
              "crushName": "큰 벼락",
              "flow": ["조준한 곳 ({range}칸) 하늘에 먹구름 (반지름 {radius}칸)", "{t:gap}마다 구름 아래 적에게 벼락 {hits}번 (둘레 {strike}칸)", "가까운 적부터 돌아가며 내리침",
                       "끝에 구름 가운데로 큰 벼락 — 둘레 {finalRadius}칸"]},
         spread={"t": 102, "w": 12, "zone": True}, desc="조준한 곳 하늘에 먹구름이 머물며 벼락을 내리고 끝에 큰 벼락", use="원거리 장판 5초 · 벼락 9번 + 큰 벼락"),
    # 2026-12-03 새 룬 19 물: 타이달 웨이브 = 마력 · 원거리 시전 1초 — 조준한 곳 (range 칸) 왼쪽에 높이 height 칸 · 폭 span 칸 파도가 솟아 (0 ~ first 틱 — 시전) 오른쪽으로
    # sweep 칸을 휩쓸며 first 틱부터 gap 틱마다 덮침 (hits 번 · 밀쳐냄 knock — 보스 제외) → 끝에서 부서짐 (위력 × crush). 파도는 쓴 사람 쪽으로 오지 않음 (1인칭 화면을
    # 가로질러 지나감). 동작 rn_leviathan (두 손을 치켜들어 파도를 일으킨 뒤 20틱에 앞으로 내지름). 2026-12-03 CI 47045787410 3인칭 영상: 휩쓰는 길이 14칸은
    # 솟는 자리가 왼쪽 옆 영상 카메라에 붙어 화면 왼쪽을 덮었음 → 10칸 (파도 자리 12 × 12칸)
    dict(key="tidalwave", name="타이달 웨이브", grade="hero", cd=36, r="far", stat_fam="int", look="tide:hero", elem="water", u=["knock"], cast=1.0,
         set={"fn": "tidalSweep", "mult": 1.0, "hits": 2, "crush": 2.0, "range": 20, "height": 4, "span": 12, "sweep": 10, "first": 20, "gap": 12, "knock": 0.6,
              "multName": "덮침 ", "crushName": "부서지는 파도",
              "flow": ["조준한 곳 ({range}칸) 왼쪽에 큰 파도가 솟음", "높이 {height}칸 · 폭 {span}칸 — 오른쪽으로 {sweep}칸 휩쓺", "{t:gap}마다 덮침 · 밀쳐냄 — 끝에서 부서짐"]},
         spread={"t": 44, "w": 20}, desc="조준한 곳 옆에서 거대한 파도가 솟아 휩쓸고 지나가 부서짐", use="원거리 광역 3타 · 밀쳐냄"),
    # 2026-12-03 새 룬 19 의 4묶음 지원: 힐링 레인 = 체력 · 원거리 장판 — 조준한 곳 (range 칸) 위에 밝은 비구름 (반지름 radius 칸) 이 zoneTicks 틱 머묾: first 틱부터 gap
    # 틱마다 구름 아래 아군 (나 포함 · 둘레 아군은 share) 회복 (pulses 번) · 처음 들어설 때 나쁜 효과 cleanse 개 제거 (사람마다 한 번 — 정화 몫을 먼저 · 남는 예산이 회복,
    # 장판 4초 넘게 +15%). 숨긴 옛 치유의 비 (healingRain) 와 겹치지 않게 mendRain. 동작 rn_healing_rain
    dict(key="healingrain", name="힐링 레인", grade="hero", cd=33, r="far", stat_fam="vit", look="tide:hero", u=[], support=True,
         zone=True, set={"fn": "mendRain", "range": 18, "radius": 6, "pulses": 8, "gap": 20, "first": 20, "share": 0.5, "cleanse": 1, "zoneTicks": 160,
                         "flow": ["조준한 곳 ({range}칸) 위에 비구름 (반지름 {radius}칸) {t:zoneTicks}", "{t:gap}마다 구름 아래 나 · 아군 회복 (아군은 절반)",
                                  "처음 들어설 때 나쁜 효과 {cleanse}개 제거"]},
         desc="밝은 비구름이 머물며 빗줄기로 아군을 회복 · 나쁜 기운을 씻음", use="장판 8초 — 나 {heal} · 아군 {ally} · 나쁜 효과 하나 제거"),
    # ---------------------------------------------------------------- 초월 (초당 89%)
    # 2026-11-17 도감 메모 (천붕 → 스카이폴 "유틸 삭제 및 쿨타임 증가, 이에 따른 데미지 소량 증가"): 띄움을 뺌 (유틸 −5% 가 피해로 · 쿨 50초 = 예산 × 50/36)
    dict(key="skyfall", name="스카이폴", grade="transcend", cd=50, pair=["swordmaster_ult"], r="far", src="str.transcend", u=[], cast=1.0,
         set={"lift": 0}, desc="하늘 높이에서 거대한 검이 떨어져 꽂힘", use="원거리 광역 큰 한 방"),
    # 2026-11-28 쿨 32초 < 초월 기준 36초 → 지키는 유틸 세기 × 0.9 (받는 피해 −20 → −18% · 흡혈 2 → 1.8%)
    # 2026-11-28 사용자 메모 (룬 도감 판 15 — "도끼를 그냥 처음에 한번 크게 내려치고 그이후에는 버프만 받는걸로 지속딜 삭제 및 한방딜로 변경, 버프는 유지") ·
    # 흡혈 (사용자 고른 것 "광폭화 동안 모든 공격 흡혈"): 새 동작 rageSlam (옛 광전사의 혼 berserker 의 난타는 숨긴 옛 룬에 그대로) — windup 틱 치켜든 거대한
    # 도끼로 앞을 한 번 (예산 전부 — mult 32 · 선딜 0.65초 보정 +13%) → 그때부터 광폭화 ticks 틱: 받는 피해 −18% · 모든 공격 (평타 · 직업 스킬 · 룬) 준 피해의
    # leech 회복 (1초에 최대 체력 × heal × 회복 배율까지 — 옛 난타 흡혈의 한 적 몫 1초 1.8% 와 같은 상한). 유틸 값은 그대로 (흡혈 0.1 · 받는 피해 −18% 6초 × 0.9)
    dict(key="berserker", name="버서커", grade="transcend", cd=32, pair=["bloodknight_frenzy"], r="melee", src="axe.transcend", u=["lifesteal", "reduce"],
         set={"fn": "rageSlam", "mult": 32, "windup": 13, "dist": 2.8, "radius": 4.5, "ticks": 120, "reduce": 0.18, "heal": 0.018, "leech": 0.05,
              "flow": ["{t:windup} 치켜든 거대한 도끼로 앞 {radius}칸을 내려찍음", "그 뒤 광폭화 {t:ticks} (모든 공격 흡혈)"]},
         drop=["hits", "gap", "healMax"], spread={"t": 13, "w": 13, "zone": None}, guard_sec=6, fit={"lifesteal": 0.9, "reduce": 0.9},
         desc="핏빛 거대한 도끼로 크게 내려찍은 뒤 광폭화 · 모든 공격 흡혈", use="큰 한 방 · 광폭화 6초 (흡혈 · 받는 피해 −18%)"),
    # 2026-11-17 등급 안 밸런스: 달빛 폭발이 둘레 3칸 적도 침 (splashMult 16 — 대상의 절반) → 단일 (+15%) 이 아니라 좁은 범위 (+8% — π × 3² ≈ 28칸²)
    # 2026-11-18 코드 감사 (사용자 "램파트와 같게"): 표식 1초 (선딜) 동안 나는 투명 · 대상은 둔화 IV → 선딜이 위험이 아님 (램파트의 막는 선딜과 같음 — 선딜 보정 없음),
    # 투명 (은신) · 대상 둔화도 표에 없던 유틸 → 값
    dict(key="lunaexec", name="루나 엑시큐션", grade="transcend", cd=50, pair=["assassin_ult"], r="mid", src="assassin.transcend", u=["blink", "hide", "slow"], a="narrow",
         spread={"guard": True}, desc="달빛 표식 뒤 대상 등 뒤에 나타나 X 베기 · 달빛 폭발", use="대상 + 둘레 3칸 달빛 폭발 (절반) · 순간 이동"),
    # 2026-11-17 도감 메모 (메테오 "유틸 띄움 삭제 데미지 소량 증가 및 이에 따른 쿨타임 증가"): 띄움을 뺌 · 쿨 60초 (판 14 — 본 뒤 메모는 마법진 색만) →
    # 등급 범위 (초월 32 ~ 50초) 의 끝 50초 (긴 쿨 큰 한 방 그대로). 매지션의 범위 안 스킬 (프리즘 레이 35초) 은 스피릿 킹의 짝
    dict(key="meteor", name="메테오", grade="transcend", cd=50, r="far", src="int.transcend", elem="fire", u=[], cast=1.0,
         set={"lift": 0}, desc="각진 운석이 떨어져 폭발 · 불타는 땅", use="원거리 광역 큰 한 방"),
    dict(key="spiritking", name="스피릿 킹", grade="transcend", cd=35, pair=["mage_overload"], r="mid", src="spirit.transcend", elem="multi", u=["pull", "slow", "knock"],
         desc="네 정령이 차례로 공격한 뒤 정령왕이 강림", use="소환 · 원소"),
    # 2026-11-28 쿨 32초 < 초월 기준 36초 → 맹약 8 → 7초 (× 0.875 — 0.889 에 가까운 1초 단위 · 반격 · 회복 20틱마다 8 → 7번, 마지막 피해 140 → 120틱 ·
    # 돌파 10 → 9초 · 12 → 11초 — rune_break.json undyingPact)
    dict(key="immortaloath", name="이모탈 오스", grade="transcend", cd=32, pair=["priest_stigma", "saint_bond"], r="melee", src="vit.transcend", u=["undying", "heal"],
         set={"ticks": 140}, spread={"t": 120}, fit={"undying": 0.875, "heal": 0.875},
         desc="쓰러지지 않는 맹약 — 버티며 회복하고 둘레를 침", use="버팀 · 회복"),
    # 2026-11-28 근접 딜 새 룬: 그랜드 크로스 = 힘 (가로 · 세로 두 번 → 빛의 십자가) · 짝 다크 나이트 언홀리 프렌지 34.5초. 배율 합 32 (초월 돌파 선 32 · 39 · 50
    # — rune_break.json grandCross) × scale (34.5 ÷ 36)
    dict(key="grandcross", name="그랜드 크로스", grade="transcend", cd=34.5, pair=["darkknight_frenzy"], r="melee", stat_fam="str", look="holy:transcend", u=[],
         set={"fn": "grandCross", "mult": 8, "hits": 2, "crush": 16, "radius": 5.0, "length": 7.5, "width": 2.0, "at": 3.0, "multName": "베기 ",
              "crushName": "그랜드 크로스",
              "flow": ["가로로 앞 {radius}칸을 휩쓸고 세로로 내려침", "벤 자리에 빛의 십자가가 솟아 터짐"]},
         spread={"t": 24, "w": 1}, desc="가로 · 세로로 벤 자리에 빛의 십자가가 솟아 터짐", use="광역 2연타 · 십자 폭발"),
    # 2026-11-28 지원: 에덴 블룸 = 낙원의 꽃이 피어 둘레가 꽃밭 · 회복 (3초 나눠 — 그로브 블레싱처럼 몸을 따라감) + 가하는 피해 + (나 · 아군) · 짝 없음 (초월 범위의 직업 스킬
    # 중 어울리는 것 없음)
    dict(key="edenbloom", name="에덴 블룸", grade="transcend", cd=45, r="mid", stat_fam="vit", look="vit:transcend", u=[], support=True,
         # 2026-11-28 다섯째 가하는 피해 +18 → +15% (발키리 송 · 세계수의 가호와 곱해지는 제 몫 +17.3% — stack_premium · 회복은 남는 예산 그대로)
         set={"fn": "edenBloom", "buffUp": 0.15, "buffTicks": 240, "radius": 10, "pulses": 5, "gap": 15, "share": 0.5, "charge": 14,
              "flow": ["둘레 {radius}칸 꽃밭 — 나 · 아군 회복 (아군은 절반)", "나와 아군 가하는 피해 {t:buffTicks}",
                       "가하는 피해는 다른 버프와 곱 (세기에 반영)"]},
         desc="낙원의 꽃이 피어 둘레가 꽃밭으로 — 회복 · 아군을 북돋움", use="나 {heal} · 아군 {ally} 회복 · 가하는 피해 +15% 12초"),
    # 2026-12-03 새 룬 19 쏘고 던지는 다섯: 스카이 보우 = 민첩 · 원거리 시전 1초 — 조준한 곳 (range 칸) 하늘에 거대한 빛의 활이 그려지며 시위가 당겨지고 (first 틱 — 시전)
    # first 틱부터 gap 틱마다 거대한 화살 hits 발이 내리꽂힘 (둘레 radius 칸 · 꽂힌 자리 빛기둥) → 마지막 화살 gap 틱 뒤 둘레 rainRadius 칸에 화살비 (위력 × crush).
    # 컨셉 0.3초 간격 → 0.5초 (같은 적 10틱). 배율 합 32 (초월 돌파 선 32 · 39 · 50 — rune_break.json heavenBow) × scale. 짝 아스널 킹 킹스 저지먼트 37.5초 (둘 다
    # 하늘에서 내리꽂음). 동작 rn_sky_bow (하늘을 겨눠 당기고 16.6틱에 놓음)
    dict(key="skybow", name="스카이 보우", grade="transcend", cd=37.5, pair=["arsenalking_judge"], r="far", stat_fam="dex", look="strike:transcend", u=[], cast=1.0,
         set={"fn": "heavenBow", "mult": 4.0, "hits": 5, "crush": 12.0, "range": 28, "radius": 3, "rainRadius": 7, "first": 20, "gap": 10,
              "multName": "거대한 화살 ", "crushName": "화살비",
              "flow": ["조준한 곳 ({range}칸) 하늘에 거대한 빛의 활", "{t:gap}마다 거대한 화살 {hits}발 — 둘레 {radius}칸", "끝에 둘레 {rainRadius}칸 화살비"]},
         spread={"t": 70, "w": 20}, desc="하늘에 그린 거대한 빛의 활이 화살을 내리꽂고 화살비를 쏟음", use="원거리 광역 5타 · 화살비"),
]


# 옛 룬 → 새 룬 (컨셉 문서 「옛 룬 → 새 룬」 22 — 출처가 곧 옛 룬). 나머지 옛 계열 9 의 룬은 접속 때 룬 조각 (옛 등급의 갈기 값)
CARRIED = {"earthbreaker", "boomerangaxe", "galerush", "salamander", "chainarrow", "shadowstrike", "undine", "fissureslam", "thundervolley", "frostburst",
           "firestorm", "titanhammer", "shadowblitz", "blizzard", "gnome", "bastion", "skyfall", "berserker", "lunaexec", "meteor", "spiritking", "immortaloath"}


def load_json(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def merged_runes():
    r = load_json(os.path.join(RES, "rules.json"))
    m = load_json(os.path.join(RES, "rules_more.json"))
    runes = {k: dict(v) for k, v in r["RUNES"].items() if isinstance(v, dict)}
    for k, v in m["RUNES"].items():
        if k.startswith("_") or not isinstance(v, dict):
            continue
        runes[k] = v  # rules_more 는 계열을 통째로 바꿈 (Rules.merge 와 같음)
    return r, m, runes


def total_mult(d):
    """Runes.runeTotalMult 와 같은 셈"""
    fn = d.get("fn")
    if not d.get("mult"):
        return 0.0
    mult = d["mult"]
    if fn in ("bulwark", "undyingPact"):
        return mult * math.floor(d.get("ticks", float("nan")) / d.get("pulse", float("nan")))
    if fn == "spiritKing":
        return mult * d.get("hits", 1) + d.get("elemMult", 0) * 4 + d.get("burstMult", 0)
    return mult * d.get("hits", 1) + d.get("dot", 0) * d.get("dots", 0) + d.get("crush", 0)


def time_mult(sp, more, cast):
    """Runes.timeMult — 원거리 시전 룬은 선딜 보정 없음"""
    S = more["RUNE_SPREAD"]
    if not sp or "t" not in sp:
        return 1.0
    w = sp.get("w", 0)
    wt = w if w >= S["windup"]["min"] else 0
    wb = 0 if cast or sp.get("guard") else min(S["windup"]["max"], wt * S["windup"]["perTick"])
    d = max(0, sp["t"] - wt)
    if sp.get("zone"):
        kind = "zoneLong" if d > S["zoneLong"] else "zone"
    elif d <= S["instant"]:
        kind = None
    else:
        kind = "long" if d > S["short"] else "short"
    sb = 0 if kind is None else S["bonus"][kind]
    return min(S["cap"], (1 + wb) * (1 + sb))


def grade_cap(g):
    """Runes.gradeCap — 2026-11-28 보정 곱 상한 = 다음 등급 초당 값 ÷ 이 등급 초당 값 (초월은 다섯째부터 한정 룬 기준 LIMITED_BASE — 34 ÷ 36)"""
    i = GRADES.index(g)
    per = lambda x: GRADE_BASE[x][0] / GRADE_BASE[x][1]
    nxt = per(GRADES[i + 1]) if i + 1 < len(GRADES) else LIMITED_BASE[0] / LIMITED_BASE[1]
    return nxt / per(g)


def stack_premium(name, group):
    """2026-11-28 다섯째: name 의 가하는 피해 + 가 같이 켜진 다른 버프들 (group: 이름 → 세기) 과 곱해져 늘어나는 몫 가운데 제 몫 (세기 1 당) — 다른 버프 묶음 T 마다
    Π T ÷ (|T| + 1). 셋 (a · b · c) 이면 b / 2 + c / 2 + b × c / 3"""
    from itertools import combinations
    others = [v for k, v in group.items() if k != name]
    total = 0.0
    for n in range(1, len(others) + 1):
        for c in combinations(others, n):
            total += math.prod(c) / (n + 1)
    return total


def support_split(e, d, budget, S, premium=0.0):
    """2026-11-28 지원 룬 (SUPPORT_* 주석): 버프 · 정화 · 회복의 예산 몫. 회복하는 룬 (둘레 아군 몫 share 가 있음) 은 남는 예산이 모두 회복 (heal 을 씀 —
    그로브 블레싱처럼 정의에 있으면 그 값이 맞는지 봄), 회복 없는 룬은 버프가 예산과 맞는지 봄. 돌려줌: {guard: 지키는 몫 (회복 · 받는 피해 − · 정화), boost: 북돋는 몫}"""
    sec = d.get("buffTicks", 0) / 20.0
    up = d.get("buffUp", 0) * 100 * sec * SUPPORT_BUFF * (1 + premium)  # 2026-11-28 다섯째 곱해지는 몫 (stack_premium)
    cut = d.get("buffCut", 0) * 100 * sec * SUPPORT_BUFF
    haste = d.get("haste", 0) * 100 * sec * SUPPORT_HASTE
    move = (d["speedAmp"] + 1) * 20 * sec * SUPPORT_MOVE if "speedAmp" in d else 0
    cleanse = d.get("cleanse", 0) * S["utils"]["cleanse"]["cost"] * budget
    spent = up + cut + haste + move + cleanse
    heal_units = 0
    if "share" in d:
        zone = 1.0
        if e.get("zone"):
            t = (d["pulses"] - 1) * d["gap"]
            zone = 1 + S["bonus"]["zoneLong" if t > S["zoneLong"] else "zone"]
        heal_units = budget - spent
        if heal_units <= 0:
            raise SystemExit("지원 룬의 버프가 예산을 다 씀 (회복 몫 없음): " + e["name"])
        want = heal_units * SUPPORT_HEAL * zone
        # 2026-12-03 워터 베일 (보호막 — shieldTicks): 남는 예산이 보호막 (회복과 같은 비율 — 막은 만큼 = 회복한 만큼)
        key = "shield" if "shieldTicks" in d else "heal"
        if key in d:
            if abs(d[key] / want - 1) > SUPPORT_TOL:
                raise SystemExit("지원 룬 회복이 예산과 다름: {} {} ↔ {:.4f}".format(e["name"], d[key], want))
        else:
            d[key] = round(want, 4)
    elif abs(spent / budget - 1) > SUPPORT_TOL:
        raise SystemExit("지원 룬 버프가 예산과 다름: {} {:.2f} ↔ 예산 {:.2f}".format(e["name"], spent, budget))
    out = {"guard": round((heal_units + cut + cleanse) / budget, 3), "boost": round((up + haste + move) / budget, 3)}
    if premium > 0:
        out["stack"] = round(premium, 4)
    return out


def support_text(t, d):
    """설명 글의 {heal} · {ally} = 기준 회복 배율 (SUPPORT_REF_SCALE) 의 회복 % (쓴 사람 · 둘레 아군) · {shield} · {allyShield} = 보호막 % (2026-12-03 워터 베일)"""
    if "{shield}" in t:
        pct = lambda f: "{:.0f}%".format(f * SUPPORT_REF_SCALE * 100)
        return t.replace("{shield}", pct(d["shield"])).replace("{allyShield}", pct(d["shield"] * d.get("share", 0)))
    if "{heal}" not in t:
        return t
    pct = lambda f: "{:.0f}%".format(f * SUPPORT_REF_SCALE * 100)
    return t.replace("{heal}", pct(d["heal"])).replace("{ally}", pct(d["heal"] * d.get("share", 0)))


def job_skills():
    """jobs.json 의 직업 스킬 id → (이름, 쿨) — 1차 · 2차 모두"""
    j = load_json(os.path.join(RES, "jobs.json"))
    out = {}
    for job in list(j["jobs"].values()) + [v for k, v in j["advance"]["jobs"].items() if not k.startswith("_")]:
        for k in job["skills"]:
            out[k["id"]] = (k["name"], k["cd"])
    return out


def build():
    rules, more, runes = merged_runes()
    skills = job_skills()
    pairs = {}
    used = {}
    S = more["RUNE_SPREAD"]
    src_fams = dict(rules["RUNE_FAMILIES"])
    src_fams.update({k: v for k, v in more.get("RUNE_FAMILIES", {}).items() if not k.startswith("_")})
    fams, defs, spread, rows, migrate = {}, {}, {}, [], {}
    order = []
    # 2026-11-28 다섯째: 같이 켜져 곱해지는 가하는 피해 + 묶음 (지원 룬 buffUp + 한정 세계수의 가호)
    stack_group = dict(STACK_LIMITED)
    stack_group.update({x["name"]: x["set"]["buffUp"] for x in SET if x.get("support") and x.get("set", {}).get("buffUp")})
    for g in GRADES:
        for e in [x for x in SET if x["grade"] == g]:
            if e.get("src"):
                fam, grade = e["src"].split(".")
                src = dict(runes[fam][grade])
            else:
                # 2026-11-28 새 룬 (근접 딜 다섯 — 옛 동작을 빌리지 않음): 정의는 set 만 · 피해 종류 (공격 / 마법) 는 stat_fam 계열 · 그림 묶음은 look
                if not e.get("look") or not e.get("stat_fam"):
                    raise SystemExit("새 룬은 look · stat_fam 이 있어야 함: " + e["name"])
                fam, grade = e["stat_fam"], g
                src = {}
            d = dict(src)
            d.update(e.get("set", {}))
            # 2026-11-28 옛 동작에서 이어받은 값 중 새 동작에 없는 것 (버서커 rageSlam — 난타 hits · gap · 흡혈 명수 healMax)
            for k in e.get("drop", []):
                if k not in d:
                    raise SystemExit("drop 할 값이 없음: {} {}".format(e["name"], k))
                d.pop(k)
            d["name"] = e["name"]
            d["desc"] = e["desc"]
            d["use"] = e["use"]
            d["cd"] = e["cd"]
            d["look"] = e.get("look", fam + ":" + grade)
            budget_pct, base_cd = GRADE_BASE[g]
            budget = budget_pct / base_cd * e["cd"] / 100.0  # 배율 합 (예: 3.5 = 350%)
            old = total_mult(d)
            if not e.get("support") and old > 0:
                d["scale"] = round(budget / old, 4)
            sup = None
            if e.get("support"):
                if old > 0:
                    raise SystemExit("지원 룬에 피해가 있음: " + e["name"])
                prem = stack_premium(e["name"], stack_group) if d.get("buffUp") else 0.0
                sup = support_split(e, d, budget, S, prem)
                d["use"] = support_text(d["use"], d)
            sp = dict(S["runes"].get(e["src"]) or {}) if e.get("src") else {}
            sp.update(e.get("spread", {}))
            for k in [k for k, v in sp.items() if v is None]:
                sp.pop(k)  # 2026-11-28 옛 표의 값을 뺌 (None — 버서커: 장판 zone)
            sp["u"] = list(e["u"])
            if e.get("a"):
                sp["a"] = e["a"]
            else:
                sp.pop("a", None)
            if e.get("elem"):
                sp["elem"] = e["elem"]
            else:
                sp.pop("elem", None)
            sp["r"] = e["r"]
            if sup is not None:
                sp["sup"] = sup
            else:
                sp.pop("sup", None)
            if e.get("cast"):
                # 시전: 동작 안의 선딜 (w) 이 시전보다 짧으면 그만큼 먼저 기다림 (castAdd 틱 — 느리게 걷기), 시전 = 둘 중 긴 쪽
                w = int(sp.get("w", 0))
                ct = max(int(round(e["cast"] * 20)), w)
                sp["cast"] = ct / 20.0
                sp["castAdd"] = ct - w
            # 2026-11-18 받는 피해 감소 = 세기 × 막는 시간 비례 (사용자 "비례로 다시 매김" — 기준 −30% · 2초 = 표의 값 0.1)
            ucost = {}
            if "reduce" in e["u"]:
                sec = e.get("guard_sec")
                if not sec or not d.get("reduce"):
                    raise SystemExit("받는 피해 감소의 세기 · 시간이 없음: " + e["name"])
                ticks = d.get("ticks") or d.get("hits", 0) * d.get("gap", 0)
                if abs(ticks / 20.0 - sec) > 1e-9:
                    raise SystemExit("막는 시간이 정의와 다름: {} {}초 ↔ {}틱".format(e["name"], sec, ticks))
                ucost["reduce"] = round(S["utils"]["reduce"]["cost"] * d["reduce"] * sec / REDUCE_REF, 4)
            # 2026-11-28 지키는 유틸 · 쿨 (사용자 "너가 말한대로 하자"): 쿨이 등급 기준보다 짧으면 지속 · 세기를 쿨 ÷ 기준 만큼 줄였는지 (fit) 보고, 그 유틸 값 = 표의 값 × 비율
            # (받는 피해 감소는 줄인 세기 · 시간으로 위에서 셈)
            guard = sorted(GUARD_UTILS & set(e["u"]))
            fit = e.get("fit", {})
            if guard and e["cd"] < base_cd:
                want = e["cd"] / base_cd
                for u in guard:
                    if u not in fit or abs(fit[u] - want) > FIT_TOL:
                        raise SystemExit("쿨이 등급 기준보다 짧은 룬의 지키는 유틸을 줄이지 않음: {} {} (쿨 {} ÷ 기준 {} = {:.3f}, fit {})".format(
                            e["name"], u, e["cd"], base_cd, want, fit.get(u)))
            elif fit:
                raise SystemExit("쿨이 기준보다 짧지 않은데 fit: " + e["name"])
            for u, k in fit.items():
                if u not in e["u"]:
                    raise SystemExit("fit 의 유틸이 룬에 없음: {} {}".format(e["name"], u))
                if u != "reduce":
                    ucost[u] = round(S["utils"][u]["cost"] * k, 4)
            if ucost:
                sp["uCost"] = ucost
            else:
                sp.pop("uCost", None)
            key = e["key"]
            lo, hi = GRADE_CD[g]
            if not lo <= e["cd"] <= hi:
                raise SystemExit("재사용이 등급 범위 밖: {} {}초 ({} {} ~ {}초)".format(e["name"], e["cd"], GRADE_KO[g], lo, hi))
            for sid in e.get("pair", []):
                if sid not in skills or abs(skills[sid][1] - e["cd"]) > 1e-9:
                    raise SystemExit("짝 쿨이 다름: {} {}초 ↔ {} {}".format(e["name"], e["cd"], sid, skills.get(sid)))
                if sid in used:
                    raise SystemExit("직업 스킬 하나에 룬 둘: {} ↔ {} · {}".format(sid, used[sid], e["name"]))
                used[sid] = e["name"]
            if e.get("pair"):
                pairs[key] = list(e["pair"])
            # stat = 피해 종류 (마력 = 마법 · 나머지 = 공격 — RuneKit.runeHit) · 출처 계열의 것 (룬 위력은 네 스탯의 합 — coef 모두 1)
            fams[key] = {"stat": src_fams[fam]["stat"], "name": e["name"], "coef": {"str": 1, "dex": 1, "vit": 1, "int": 1}, "sum": True, "set": True}
            if key in CARRIED:
                migrate[e["src"]] = key + "." + g
            defs[key] = {g: d}
            spread[key + "." + g] = sp
            order.append(key)
            # 실효 (표 — 원거리 룬은 시전에 선딜 보정 없음)
            util = min(S["utilMax"], sum(sp.get("uCost", {}).get(u, S["utils"][u]["cost"]) for u in e["u"]) * base_cd / e["cd"])
            area = 1 + (S["area"][e["a"]]["bonus"] if e.get("a") else 0)
            el = 0.95 if e.get("elem") else 1.0
            tm = time_mult(sp, more, e.get("cast"))
            mods = RANGE[e["r"]] * el * (1 - util) * tm * area
            cap = grade_cap(g)
            # 2026-12-03 등급 상한에 걸린 룬 (보정 곱 > 상한 — 피해가 꼭 상한) 은 scale 을 내림 (넷째 자리): 반올림이 올라가면 0돌 피해/초가 다음 등급을 0.003% 넘었음
            # (스카이 보우 1.041667 → 1.0417 — RuneScaleTest "0돌 피해/초 ≤ 다음 등급"). 이때까지 상한에 걸린 다른 룬은 모두 반올림이 내림과 같음
            if not e.get("support") and old > 0 and mods > cap:
                d["scale"] = math.floor(budget / old * 10000) / 10000
            eff = 0 if e.get("support") else budget * 100 * min(mods, cap)
            rows.append(dict(grade=g, key=key, name=e["name"], cd=e["cd"], r=e["r"], elem=e.get("elem"), u=[S["utils"][u]["name"] for u in e["u"]], sup=sup,
                             budget=budget * 100, tm=tm, area=area, eff=eff, cast=sp.get("cast"), look=d["look"],
                             pair=[skills[x][0] for x in e.get("pair", [])], kind="필러" if e["cd"] <= 13 else "중간" if e["cd"] <= 25 else "딜타임"))
    hidden = list(more.get("RUNE_HIDDEN", []))
    for f in OLD_VISIBLE:
        if f not in hidden:
            hidden.insert(0, f)
    out = {
        "_comment": "2026-11-17 룬 재개발 (tools/rune_set.py 가 씀 — 손으로 고치지 말 것). 계열 없이 등급만 (등급마다 6 = 30 → 2026-11-28 근접 딜 · 지원 다섯씩 더해 8 = 40 — 지원 룬은 피해 없이 예산을 회복 · 버프로: RUNE_SET.spread 의 sup) · 룬마다 재사용 (등급 범위 안 — 일반 6 ~ 15 · 희귀 12 ~ 21 · 고귀 15 ~ 25 · 영웅 27 ~ 38 · 초월 32 ~ 50초, 예산 = 등급 초당 값 × 재사용) · "
                    "룬 위력 = 네 스탯의 합 · 거리 보정 (RUNE_SET.range) · 원거리 시전 (cast — 선딜 보정 없음) · 받는 피해 증가 없음 (한정 룬만). 옛 계열 9 는 숨김 (아이템은 접속 때 새 룬으로).",
        "RUNE_FAMILIES": fams,
        "RUNES": defs,
        "RUNE_FAMILY_ORDER": order,
        "RUNE_HIDDEN": hidden,
        "RUNE": {"ticketLore": ["§r§7보스·퀘스트·룬술사에게서 얻음", "§r§7들고 누르면 룬 하나를 뽑습니다", "§r§7일반 50% · 희귀 28% · 고귀 14%",
                                "§r§7영웅 6.5% · 초월 1.5%", "§r§7등급 안의 룬 중 하나 (같은 확률)"]},
        "RUNE_SET": {
            "range": RANGE,
            "rangeName": {"melee": "근거리", "mid": "중거리", "far": "원거리"},
            "cdRange": {g: list(GRADE_CD[g]) for g in GRADES},
            "_baseCd": "2026-11-17 유틸 값의 기준 재사용 (등급 · 한정 — Runes.utilCdFactor: 유틸 값 × 기준 ÷ 룬의 재사용)",
            "baseCd": dict({g: GRADE_BASE[g][1] for g in GRADES}, limited=36),
            "_budget": "2026-11-28 등급의 배율 합 (기준 재사용 baseCd 의 예산 — 초당 값 = budget ÷ baseCd). 등급 상한 (사용자 \"다음 등급을 못 넘게 상한\" — Runes.gradeCap): "
                       "보정 곱 (유틸 · 시간 · 범위 · 원소 · 거리) ≤ 다음 등급 초당 값 ÷ 이 등급 초당 값 → 0돌 피해/초가 다음 등급 기준을 넘지 않음 (초월의 다음 = 한정 기준 limited — 2026-11-28 다섯째, 한정은 없음)",
            "budget": dict({g: GRADE_BASE[g][0] / 100 for g in GRADES}, limited=LIMITED_BASE[0] / 100),
            "spread": spread,
            "migrateFamilies": OLD_VISIBLE,
            "migrate": migrate,
            "_pairs": "2026-11-17 룬 → 같은 쿨의 어울리는 직업 스킬 id (사용자 \"검사면 검사랑 어울리는 룬 스킬이 있으면 해당하는 두 스킬에 쿨이 같게\" — 등급 범위 안의 스킬만 · 직업 스킬 하나에 룬 하나) — 게임에는 안 보임 (룬에 직업 글자 없음), RuneScaleTest 가 쿨이 같은지 봄",
            "pairs": pairs,
        },
    }
    return out, rows


def support_label(x):
    """표의 실효 칸 — 지원 룬: 지키는 몫 · 북돋는 몫"""
    sup = x.get("sup") or {}
    parts = []
    if sup.get("guard"):
        parts.append("지킴 {:.0f}%".format(sup["guard"] * 100))
    if sup.get("boost"):
        parts.append("북돋움 {:.0f}%".format(sup["boost"] * 100))
    return "지원 (" + " · ".join(parts) + ")" if parts else "지원"


def md(rows):
    lines = ["| 등급 | 룬 | 쓰임 | 재사용 | 같은 쿨 직업 스킬 | 거리 | 원소 | 유틸 | 예산 | 시간 · 범위 | 실효 |", "|---|---|---|---|---|---|---|---|---|---|---|"]
    for x in rows:
        tb = "×" + format(x["tm"], ".2f") + (" · 단일 +15%" if x["area"] > 1.1 else " · 좁은 +8%" if x["area"] > 1.01 else "")
        lines.append("| {} | {} | {} | {}초 | {} | {}{} | {} | {} | {:.0f}% | {} | {} |".format(
            GRADE_KO[x["grade"]], x["name"], x["kind"], x["cd"], " · ".join(x["pair"]) or "—", RANGE_KO[x["r"]], " · 시전 " + str(x["cast"]) + "초" if x["cast"] else "",
            ELEM_KO.get(x["elem"], "—"), " · ".join(x["u"]) or "—", x["budget"], tb, support_label(x) if x["eff"] == 0 else "{:.0f}%".format(x["eff"])))
    return "\n".join(lines)


def main():
    out, rows = build()
    if "--md" in sys.argv:
        print(md(rows))
        return
    with open(OUT, "w", encoding="utf-8") as f:
        json.dump(out, f, ensure_ascii=False, indent=1)
        f.write("\n")
    for g in GRADES:
        rs = [x for x in rows if x["grade"] == g]
        cds = [x["cd"] for x in rs]
        print(GRADE_KO[g], "재사용 평균", sum(cds) / len(cds), "초당 실효", " · ".join("{} {:.0f}".format(x["name"], x["eff"] / x["cd"]) for x in rs if x["eff"]))
    print("wrote", OUT)


if __name__ == "__main__":
    main()
