#!/usr/bin/env python3
"""컨셉 무기 게임 영상 묶기 (2026-12-29) — CI 영상 둘 (scene:concept_<컨셉> 3인칭 한 바퀴 + 밤 · scene:conceptfp_<컨셉> 1인칭) 을 위아래로 놓은 세로 영상 하나로.

  git show origin/ci-logs:films/vanilla_scene_concept_abyss.mp4 > tp.mp4 (… conceptfp … > fp.mp4)
  python3 tools/weapon_film.py tp.mp4 fp.mp4 weapon_c_abyss 심해 out.mp4
  (컨셉 여러 개는 네 값씩 이어 적고 맨 끝에 out.mp4 — 한 편으로 이음)
  초월의 특수 능력 (scene:power_<컨셉> · scene:powerfp_<컨셉>) 을 앞에 붙이기: --power power.mp4 powerfp.mp4 "맹세하지 않은 가지" "sword:7:32:86,…" 를 맨 앞에
  (넷째 값 = 무기:3인칭 첫 장:1인칭 첫 장:장 수 — 두 영상은 열매가 차는 때가 달라서 창이 나가는 장을 맞춰 자름)
종류 차례 · 장 수는 VanillaProbe.conceptFilm 과 같음 (CONCEPT_TURN 36 · CONCEPT_FP 40 · CONCEPT_NIGHT 24 — 밤 = 검 · 방패 · 낫).
"""
import importlib
import os
import shutil
import subprocess
import sys
import tempfile

from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_sheet as S  # noqa: E402

ORDER = ["sword", "dagger", "axe", "shield", "bow", "wand", "lance", "scythe", "hammer", "scepter"]
TURN, FP, NIGHT = 36, 40, 24
LAG = {"tp": 4, "fp": 8}  # 사진기가 서버보다 앞서 시작하는 장 수 (무기가 바뀌는 장이 이름표와 맞게)
W, H = 1080, 1500


def order(module):
    """종류 차례 (마검이 있는 컨셉은 완드 다음 — core WeaponConcepts.types)"""
    return ORDER[:6] + ["greatsword"] + ORDER[6:] if "greatsword" in importlib.import_module(module).DESIGNS else ORDER


def main(args, out, power=None):
    """args = [(3인칭 영상, 1인칭 영상, 도구 이름, 컨셉 이름) …] · power = (3인칭, 1인칭, 능력 이름, 자를 곳)"""
    with tempfile.TemporaryDirectory(prefix="wfilm") as d:
        os.makedirs(os.path.join(d, "out"))
        n = one(d, 0, power[0], power[1], args[0][2], args[0][3], power[2:]) if power else 0
        for tp_mp4, fp_mp4, module, concept in args:
            n = one(d, n, tp_mp4, fp_mp4, module, concept)
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-framerate", "16" if len(args) > 1 else "12", "-i", os.path.join(d, "out", "%04d.png"), "-c:v", "libx264", "-pix_fmt", "yuv420p",
                        "-crf", "25" if len(args) > 1 else "23",
                        "-preset", "slow", "-movflags", "+faststart", out], check=True)
        print(out, n, "장", os.path.getsize(out) // 1024, "KB")


def one(d, n, tp_mp4, fp_mp4, module, concept, power=None):
    m = importlib.import_module(module)
    tint = tuple(int(c * 0.6 + 255 * 0.4) for c in getattr(m, "TINT", (120, 200, 210)))
    notes = getattr(m, "NOTES", {})
    big, small = ImageFont.truetype(S.FONT_B, 60, index=S.KR), ImageFont.truetype(S.FONT_R, 34, index=S.KR)
    for name, src in (("tp", tp_mp4), ("fp", fp_mp4)):
        shutil.rmtree(os.path.join(d, name), ignore_errors=True)
        os.makedirs(os.path.join(d, name))
        subprocess.run(["ffmpeg", "-v", "error", "-i", src, os.path.join(d, name, "%04d.png")], check=True)
    last = {k: len(os.listdir(os.path.join(d, k))) for k in ("tp", "fp")}

    def shot(kind, i, box):
        i = min(last[kind] - 1, i + LAG[kind])
        return Image.open(os.path.join(d, kind, "%04d.png" % (i + 1))).convert("RGB").crop(box).resize((W, 750), Image.LANCZOS)

    def put(a, b, title, note):
        nonlocal n
        c = Image.new("RGB", (W, H), (8, 10, 16))
        c.paste(a, (0, 0))
        c.paste(b, (0, 750))
        dr = ImageDraw.Draw(c)
        dr.rectangle((0, 747, W, 752), fill=(8, 10, 16))
        dr.text((34, 26), note, font=small, fill=(226, 232, 240), stroke_width=3, stroke_fill=(8, 10, 16))
        dr.text((32, 68), title, font=big, fill=tint, stroke_width=4, stroke_fill=(8, 10, 16))
        c.save(os.path.join(d, "out", "%04d.png" % n))
        n += 1

    if power:  # 특수 능력: 3인칭은 사람과 줄지은 적이 다 보이게
        def raw(kind, i, box):
            return Image.open(os.path.join(d, kind, "%04d.png" % (min(last[kind] - 1, i) + 1))).convert("RGB").crop(box).resize((W, 750), Image.LANCZOS)

        for cut in power[1].split(","):
            t, a, b, k = cut.split(":")
            for q in range(int(k)):
                put(raw("tp", int(a) + q, (430, 260, 1510, 1010)), raw("fp", int(b) + q, (365, 0, 1920, 1080)), "「%s」" % power[0], "%s %s" % (concept, S.TYPE[t]))
        return n
    kinds = order(module)
    for k, t in enumerate(kinds):
        for q in range(TURN):
            put(shot("tp", k * TURN + q, (330, 190, 1590, 1065)), shot("fp", k * FP + q, (365, 0, 1920, 1080)), "%s %s" % (concept, S.TYPE[t]), notes.get(t, ""))
    for j, t in enumerate(("sword", "shield", "scythe")):
        for q in range(NIGHT):
            i = len(kinds) * TURN + j * NIGHT + q
            put(shot("tp", i, (330, 190, 1590, 1065)), shot("tp", i, (520, 330, 1420, 955)), "%s %s" % (concept, S.TYPE[t]), "밤에 본 모습")
    return n


if __name__ == "__main__":
    a = sys.argv[1:]
    pw = None
    if a[:1] == ["--power"]:
        pw, a = tuple(a[1:5]), a[5:]
    if len(a) % 4 != 1 or len(a) < 5:
        raise SystemExit(__doc__)
    main([tuple(a[i:i + 4]) for i in range(0, len(a) - 1, 4)], a[-1], pw)
