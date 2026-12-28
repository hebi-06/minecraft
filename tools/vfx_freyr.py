"""2026-12-28 한정 룬 프레이의 검 (사용자 "연속참이하는 한정 룬 만들거임 그냥 주위에 많은 참격으로 베는건데 쿨타임이 짧음" → 카드 컨셉 "프레이의 검 —
스스로 싸우는 신의 검이 내 주위를 돌며 연속으로 벰") 의 3D 검 — tools/vfx_hd.py 의 HD 칠 (모델 좌표 셰이더) 그대로.

- freyr_sword: 여름 햇살의 신검 (원작에 없는 새 디자인) — 따스한 은빛 넓은 날 (등 · 빗면 · 반사 띠 · 흰 날 끝) · 가운데 햇빛 홈 (흰 심 → 호박빛) ·
  홈 위 에메랄드 잎 셋 (바나신의 초록) · 해 원반 코등이 (금 테 · 빛살 여덟 — 가로 둘은 길게) · 가운데 에메랄드 · 초록 가죽 손잡이 (금실) ·
  해 원반 자루 끝 (토파즈 · 빛살 넷). 쥔 곳 · 칼끝은 투영 장검과 같음 (손잡이 (8, −3.5, 8) · 칼끝 y 31) — rune.RuneSwords.phantom 이 그대로 놓음.

  cd tools && python3 vfx_blocky.py --preview /tmp/freyr freyr_sword
"""
import vfx_hd as hd
from vfx_hd import EDGE, EMERALD, GOLD, HModel, TOPAZ, _blade_steps, energy, gem, metal, ramp, wrap

SUNSTEEL = ramp("#3A3020", "#625238", "#8E7C58", "#BCAA82", "#E2D6B2", "#F6F0DC", "#FFFCF2", "#FFFFFF")  # 따스한 은빛 날 (햇빛을 받은 강철)
SUN_EDGE = ramp("#F0D58A", "#FFF0C4", "#FFFBEE", "#FFFFFF")
SUN_GLOW = ramp("#4A1E02", "#8E4206", "#D27A10", "#F6AE2C", "#FFD666", "#FFF0B8", "#FFFDF2", "#FFFFFF")  # 햇빛 홈
VANIR = ramp("#06140A", "#0E2A14", "#1A4A22", "#286A30", "#3C8C42", "#62B262")  # 초록 가죽 (바나신)


def freyr_sword():
    m = HModel("freyr_sword", "프레이의 검 (2026-12-28 HD — 따스한 은빛 넓은 날 · 햇빛 홈 · 에메랄드 잎 · 해 원반 코등이 · 초록 가죽 손잡이)", d=5.0)
    gold = metal(GOLD, base=0.62)
    goldg = metal(GOLD, base=0.58, groove=0.5)
    # 자루 끝: 해 원반 (토파즈) + 빛살 넷
    m.hbox(goldg, (6.7, -12.2, 6.7), (9.3, -9.6, 9.3), name="gold")
    m.hbox(gem(TOPAZ, 0.55), (6.4, -11.5, 7.3), (9.6, -10.3, 8.7), name="topaz")
    m.hbox(gold, (7.55, -13.6, 7.55), (8.45, -12.2, 8.45), name="gold")
    m.hbox(gold, (7.55, -11.3, 5.5), (8.45, -10.5, 6.7), name="gold")
    m.hbox(gold, (7.55, -11.3, 9.3), (8.45, -10.5, 10.5), name="gold")
    # 손잡이: 초록 가죽 · 금실
    m.hbox(wrap(VANIR, period=1.2, wire=GOLD), (7.38, -9.6, 7.38), (8.62, -0.7, 8.62), name="grip")
    m.hbox(gold, (7.2, -1.0, 7.2), (8.8, -0.4, 8.8), name="gold")
    # 해 원반 코등이: 원반 (계단 셋) · 빛살 여덟 (가로 둘은 길게 · 비스듬한 넷 · 아래 둘은 짧게)
    m.hbox(goldg, (6.8, -0.6, 5.4), (9.2, 2.6, 10.6), name="gold")
    m.hbox(gold, (6.9, -1.5, 6.2), (9.1, 3.5, 9.8), name="gold")
    m.hbox(gold, (6.9, 0.2, 4.6), (9.1, 1.8, 11.4), name="gold")
    m.hbox(metal(GOLD, base=0.7), (7.1, 0.5, 0.4), (8.9, 1.5, 4.6), name="ray")
    m.hbox(metal(GOLD, base=0.7), (7.1, 0.5, 11.4), (8.9, 1.5, 15.6), name="ray")
    m.hbox(metal(GOLD, base=0.76), (7.25, 0.65, -0.4), (8.75, 1.35, 0.4), name="ray")
    m.hbox(metal(GOLD, base=0.76), (7.25, 0.65, 15.6), (8.75, 1.35, 16.4), name="ray")
    for zc, sgn in ((5.0, -1), (11.0, 1)):
        m.hbox(metal(GOLD, base=0.68), (7.2, 2.4, zc - 0.5), (8.8, 5.2, zc + 0.5), rot=("x", 45 * sgn, (8, 2.4, zc)), name="ray")
        m.hbox(metal(GOLD, base=0.66), (7.2, -3.2, zc - 0.45), (8.8, -1.0, zc + 0.45), rot=("x", -45 * sgn, (8, -1.0, zc)), name="ray")
    m.hbox(gem(EMERALD, 0.52), (6.3, -0.2, 6.8), (9.7, 2.2, 9.2), rot=("x", 45, (8, 1.0, 8)), name="emerald")
    # 넓은 날 (곧게 · 끝에서 좁아짐) · 햇빛 홈 · 에메랄드 잎 셋
    steps = ((2.4, 9.0, 4.9), (9.0, 16.5, 5.05), (16.5, 23.0, 5.35), (23.0, 27.0, 6.0), (27.0, 29.2, 6.8))
    _blade_steps(m, steps, SUNSTEEL, tip=(29.2, 31.2, 7.45), ylo=2.4, base=0.1, lit_hi=0.88, dark_lo=0.5, cool=("#E0B860", 0.22),
                 edge_pal=SUN_EDGE, spill=("#FFD58A", 0.32, 22.0))
    m.hbox(energy(SUN_GLOW, c=8.0, half=0.8, ylo=2.6, yhi=24.0, fade=0.12), (7.22, 3.0, 7.1), (8.78, 23.4, 8.9), name="sun")
    for y in (6.0, 11.6, 17.2):
        m.hbox(gem(EMERALD, 0.56), (7.04, y, 7.4), (8.96, y + 1.5, 8.6), rot=("x", 45, (8, y + 0.7, 8)), name="leaf")
    return m


BUILD = {"freyr_sword": freyr_sword}
VIEWS_OF = {"freyr_sword": [(1.0, 0.25, 0.0001), (1.0, 0.45, -0.7)]}

hd.BUILD.update(BUILD)
hd.VIEWS_OF.update(VIEWS_OF)
