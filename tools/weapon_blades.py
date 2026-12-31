#!/usr/bin/env python3
"""0.40.0 참격 궤적: 무기 디자인마다 손에 든 무기의 손잡이 · 무기 끝 자리 → WeaponBlades.java (손으로 고치지 않음).

무기 모델 (tools/weapon_models.py 와 같은 계산 — 상자 · 손 자세 display) 에서
- 3인칭: 오른팔 공간 (자바 모델 공간 블록 — 팔 축 기준 · 팔 회전 전, x 왼쪽 · y 아래 · z 뒤) 의 손잡이 (weapon 뼈 축) · 무기 끝
  (손잡이에서 무기 축 (모델 +y) 방향으로 가장 먼 꼭짓점 — 상자 회전 포함)
- 1인칭: 카메라 공간 (블록 — 오른쪽 +x · 위 +y · 앞 -z, 오른손 · 동작 없음 · 손 시야 70) 의 손잡이 · 무기 끝
- 2026-12-17 뒤로 잡는 무기 (단검 — weapon_models.REVERSE): 뒤로 잡은 쉬는 자세의 자리. 동작 중 앞으로 고쳐 잡는 몫은 클라이언트가 ReverseGrip 으로 계산
근접 무기 디자인 (칼 · 단검 · 도끼 · 마검 · 전투 망치 · 창 · 홀 · 낫 — 방패 · 활 · 완드는 빼고) 과 그 무기 스킨 (cosmetics.json).
- 2026-12-17 모양부터 새로 그린 컨셉 (STYLES — 레바테인: tools/weapon_laevateinn.py · 2026-12-29 심해: tools/weapon_c_abyss.py …) 은 <종류>_c_<컨셉> 으로 따로 적음. 전에는 그 등급의 예전 디자인
  (초월 = <종류>_transcend_lv0) 자리를 그대로 써서 궤적이 날과 어긋났음 (레바테인 검: 날 끝 3.5칸 · 궤적 2.4칸, 단검: 날 끝 1.3칸 · 궤적 2칸)
클라이언트 BladeTrails 가 동작 자세 (MotionPoses) 로 손잡이 → 무기 끝을 옮겨 칼이 지나간 길을 그림.

  python3 tools/weapon_blades.py            # WeaponBlades.java 를 씀 + 디자인마다 무기 끝까지 거리
  python3 tools/weapon_blades.py --json F   # 같은 값을 JSON 으로 (미리 보기 tools/blade_trail_preview.py)
"""
import json
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import geo_tex  # noqa: E402
import weapon_concept_art  # noqa: E402
import weapon_job_skins  # noqa: E402
import weapon_laevateinn  # noqa: E402
import weapon_models as wm  # noqa: E402

ROOT = wm.ROOT
OUT = os.path.join(ROOT, "src", "client", "java", "mmorpg", "fabric", "client", "motion", "WeaponBlades.java")
MELEE = ("sword_", "dagger_", "axe_", "greatsword_", "hammer_", "lance_", "scepter_", "scythe_")
# 모양부터 새로 그린 컨셉 (컨셉 키 → 종류마다 디자인을 만드는 함수들)
STYLES = weapon_concept_art.STYLES


def corners(f, t):
    return [np.array([x, y, z]) for x in (f[0], t[0]) for y in (f[1], t[1]) for z in (f[2], t[2])]


def previous():
    """지금 WeaponBlades.java 에 적힌 값 {디자인: 수 12} (없으면 빈 것)"""
    import re
    if not os.path.exists(OUT):
        return {}
    src = open(OUT, encoding="utf-8").read()
    out = {}
    for m in re.finditer(r'Map\.entry\("(\w+)", new Blade\(([^)]*)\)', src):
        out[m.group(1)] = [float(x.strip().rstrip("F")) for x in m.group(2).replace("\n", " ").split(",")]
    return out


def farthest(points, key, prev):
    """key 가 가장 큰 점. 날 끝이 대칭이면 같은 거리의 꼭짓점이 여럿인데, 부동소수점 끝자리 (환경 · numpy 판) 에 따라 다른 꼭짓점이 뽑혀 다시 만들 때마다
    값이 왔다 갔다 했다 (2026-12-17 — 단검 말고 21 디자인이 날 폭만큼 달라졌음). 그래서 같은 거리 (1e-6 안) 의 꼭짓점 가운데 지금 파일에 적힌 것 (prev) 이
    있으면 그것을, 없으면 좌표를 반올림한 차례로 맨 앞의 것을 고름"""
    best = max(key(q) for q in points)
    tied = [q for q in points if key(q) > best - 1e-6]
    if prev is not None:
        for q in tied:
            if np.allclose(q, prev, atol=2e-5):
                return q
    return min(tied, key=lambda q: tuple(np.round(q, 6)))


def blade(design, dm, prev=None):
    """디자인 하나: {grip, tip} (3인칭 팔 공간) · {fpGrip, fpTip} (1인칭 카메라 공간) — 블록. prev = 지금 파일의 그 디자인 값 (farthest)"""
    m = geo_tex.load(design, os.path.join(wm.ART, f"{design}.geo.json"), os.path.join(wm.ART, f"{design}.png"))
    geo = m.geo
    wb = next(b for b in geo["bones"] if b["name"].lower() == "weapon")
    P = np.array(wb.get("pivot") or [0, 0, 0], float)
    lo = np.full(3, 1e9)
    hi = np.full(3, -1e9)
    pts = []
    for c in m.cubes:
        a = wm.to3(np.array(c.lo, float)) - wm.to3(P)
        b = wm.to3(np.array(c.hi, float)) - wm.to3(P)
        f, t = np.minimum(a, b), np.maximum(a, b)
        lo, hi = np.minimum(lo, f), np.maximum(hi, t)
        cs = corners(f, t)
        if c.rot is not None:
            axis, ang, piv = c.rot
            three = {"x": -ang, "y": -ang, "z": ang}[axis]
            o = wm.to3(np.array(piv, float)) - wm.to3(P)
            R = {"x": wm.rx, "y": wm.ry, "z": wm.rz}[axis](math.radians(three))
            cs = [R @ (p - o) + o for p in cs]
        pts += cs
    extent = float(np.max(hi - lo))
    k = min(1.0, (wm.EXTENT_MAX - wm.EXTENT_MIN - 0.5) / extent)
    C0 = 8.0 - k * (lo + hi) / 2
    return placed(design, geo, dm["fp"], k, C0, [k * p + C0 for p in pts], prev)


def style_blade(wtype, make, metas, prev=None):
    """모양부터 새로 그린 컨셉 디자인 하나 (make() = weapon_laevateinn 의 Design — 손이 원점 · +y 가 끝): 손 자세는 그 종류의 초월 디자인 것을 빌림
    (weapon_laevateinn.hand_display 와 같은 뼈대 · 1인칭 자세 · 1인칭 배율), 꼭짓점은 그 디자인의 상자들 (돌린 상자 포함)"""
    d = make()
    lo, hi = d.bounds()
    k, C0, _ = weapon_laevateinn.hand_display(d, lo, hi)
    C0 = np.array(C0, float)
    dm = metas[d.parent]
    fp_meta = dict(dm["fp"], scale=[d.fp_scale] * 3) if d.fp_scale else dm["fp"]
    geo = json.load(open(os.path.join(wm.ART, d.parent + ".geo.json"), encoding="utf-8"))["minecraft:geometry"][0]
    # 2026-12-31 날개 (미스틸테인 — quill · bone) 는 베는 곳이 아니라 뺌: 도끼 · 낫 · 망치의 궤적 끝이 날개 끝으로 튀지 않게
    mpts = [k * np.array(q, float) + C0 for p in d.all_parts() if p.name not in ("quill", "bone") for q in p.corners()]
    # 이름 앞부분이 세워 들기 · 날 방향 · 뒤로 잡기를 정함 (weapon_models.UPRIGHT · REVERSE — hand_display 와 같은 이름)
    return placed(d.parent.split("_")[0] + "_laevateinn_lv0", geo, fp_meta, k, C0, mpts, prev)


def placed(design, geo, fp_meta, k, C0, mpts, prev=None):
    """모델 좌표의 꼭짓점들 (mpts) · 손잡이 (C0) → 손에 든 자리의 {grip, tip, fpGrip, fpTip}"""
    # 손 자세 (weapon_models.convert 와 같은 계산 — 뒤로 잡는 무기 (단검) 는 뒤로 잡은 쉬는 자세)
    hp = wm.hand_pose(design, geo, fp_meta, k, C0)
    R_fp, s_fp, t_fp, R_3p, s_3p, t_3p, Q = (hp[n] for n in ("R_fp", "s_fp", "t_fp", "R_3p_motion", "s_3p", "t_3p_motion", "Q"))  # 2026-12-24 3인칭은 동작 중 자세 (HoldTilt)

    def arm(p):
        return Q @ (wm.JAVA_3P_OFFSET + t_3p + R_3p @ (s_3p * (p / 16 - 0.5)))

    def fp(p):
        return wm.JAVA_FP_ARM + t_fp + R_fp @ (s_fp * (p / 16 - 0.5))

    grip, fgrip = arm(C0), fp(C0)
    ax, fax = Q @ R_3p @ np.array([0, 1.0, 0]), R_fp @ np.array([0, 1.0, 0])
    tip = farthest([arm(p) for p in mpts], lambda q: float((q - grip) @ ax), None if prev is None else np.array(prev[3:6]))
    ftip = farthest([fp(p) for p in mpts], lambda q: float((q - fgrip) @ fax), None if prev is None else np.array(prev[9:12]))
    return {"grip": grip.tolist(), "tip": tip.tolist(), "fpGrip": fgrip.tolist(), "fpTip": ftip.tolist()}


def jf(v):
    return f"{round(float(v), 5)!r}F"


def main(argv):
    meta = json.load(open(os.path.join(wm.ART, "designs.json"), encoding="utf-8"))
    data = {}
    prev = previous()
    for design, dm in sorted(meta["designs"].items()):
        if design.startswith(MELEE):
            data[design] = blade(design, dm, prev.get(design))
    for key, makers in sorted(STYLES.items()):
        for wtype, make in sorted(makers.items()):
            design = f"{wtype}_c_{key}"
            if design.startswith(MELEE):
                data[design] = style_blade(wtype, make, meta["designs"], prev.get(design))
    for job, make in sorted(weapon_job_skins.SKINS.items()):  # 2026-12-29 2차 직업 무기 스킨 (모양부터 새로)
        d = make()
        design = weapon_job_skins.name_of(job, d)
        if design.startswith(MELEE):
            data[design] = style_blade(d.wtype, make, meta["designs"], prev.get(design))
    data = dict(sorted(data.items()))
    if "--json" in argv:
        out = argv[argv.index("--json") + 1]
        with open(out, "w", encoding="utf-8") as fh:
            json.dump(data, fh, indent=1)
        print(f"{len(data)} designs → {out}")
        return 0
    cosmetics = json.load(open(os.path.join(ROOT, "src", "main", "resources", "mmorpg", "cosmetics.json"), encoding="utf-8"))
    skins = sorted((cid, it["design"]) for cid, it in cosmetics["items"].items() if it.get("slot") == "weapon" and it.get("design") in data)
    lines = []
    for design, b in data.items():
        g, t, fg, ft = b["grip"], b["tip"], b["fpGrip"], b["fpTip"]
        lines.append(f'            Map.entry("{design}", new Blade({jf(g[0])}, {jf(g[1])}, {jf(g[2])}, {jf(t[0])}, {jf(t[1])}, {jf(t[2])},\n'
                     f'                    {jf(fg[0])}, {jf(fg[1])}, {jf(fg[2])}, {jf(ft[0])}, {jf(ft[1])}, {jf(ft[2])}))')
    skin_lines = [f'            Map.entry("{cid}", "{d}")' for cid, d in skins]
    body = ",\n".join(lines)
    skin_body = ",\n".join(skin_lines)
    java = f'''package mmorpg.fabric.client.motion;

import java.util.Map;

/**
 * 0.40.0 참격 궤적: 근접 무기 디자인마다 손에 든 무기의 손잡이 · 무기 끝 (tools/weapon_blades.py 가 무기 모델에서 계산 — 손으로 고치지 않음).
 * <ul>
 *   <li>grip · tip: 3인칭 오른팔 공간 (자바 모델 공간 블록 — 팔 축 기준 · 팔 회전 전, x 왼쪽 · y 아래 · z 뒤)</li>
 *   <li>fpGrip · fpTip: 1인칭 카메라 공간 (블록 — 오른쪽 +x · 위 +y · 앞 -z), 오른손 · 동작 없음</li>
 * </ul>
 * 왼손은 x 를 뒤집음. 무기 ID 의 디자인은 종류 · 등급 (보통 = 종류_lv0, 나머지 = 종류_등급_lv0) — BladeTrails.designOf.
 * 2026-12-17 모양부터 새로 그린 컨셉 (레바테인 · 심해 …) 은 &lt;종류&gt;_c_&lt;컨셉&gt; — BladeTrails.bladeOf 가 먼저 찾음.
 */
public final class WeaponBlades {{
    private WeaponBlades() {{}}

    public record Blade(float gripX, float gripY, float gripZ, float tipX, float tipY, float tipZ, float fpGripX, float fpGripY, float fpGripZ,
            float fpTipX, float fpTipY, float fpTipZ) {{}}

    /** 디자인 → 손잡이 · 무기 끝 */
    public static final Map<String, Blade> BY_DESIGN = Map.ofEntries(
{body});

    /** 무기 스킨 (장식 ID — cosmetics.json) → 디자인 */
    public static final Map<String, String> SKIN_DESIGN = Map.ofEntries(
{skin_body});
}}
'''
    with open(OUT, "w", encoding="utf-8") as fh:
        fh.write(java)
    for design, b in data.items():
        g, t = np.array(b["grip"]), np.array(b["tip"])
        print(f"{design:26s} blade {np.linalg.norm(t - g):5.2f}")
    print(f"{len(data)} designs, {len(skins)} skins → {os.path.relpath(OUT, ROOT)}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
