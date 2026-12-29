#!/usr/bin/env python3
"""컨셉 무기 게임 영상 묶기 (2026-12-29) — CI 영상 둘 (scene:concept_<컨셉> 3인칭 한 바퀴 + 밤 · scene:conceptfp_<컨셉> 1인칭) 을 위아래로 놓은 세로 영상 하나로.

  git show origin/ci-logs:films/vanilla_scene_concept_abyss.mp4 > tp.mp4 (… conceptfp … > fp.mp4)
  python3 tools/weapon_film.py tp.mp4 fp.mp4 weapon_c_abyss 심해 out.mp4
종류 차례 · 장 수는 VanillaProbe.conceptFilm 과 같음 (CONCEPT_TURN 36 · CONCEPT_FP 40 · CONCEPT_NIGHT 24 — 밤 = 검 · 방패 · 낫).
"""
import importlib
import os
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


def main(tp_mp4, fp_mp4, module, concept, out):
    m = importlib.import_module(module)
    tint = tuple(int(c * 0.6 + 255 * 0.4) for c in getattr(m, "TINT", (120, 200, 210)))
    notes = getattr(m, "NOTES", {})
    big, small = ImageFont.truetype(S.FONT_B, 60, index=S.KR), ImageFont.truetype(S.FONT_R, 34, index=S.KR)
    with tempfile.TemporaryDirectory(prefix="wfilm") as d:
        for name, src in (("tp", tp_mp4), ("fp", fp_mp4)):
            os.makedirs(os.path.join(d, name))
            subprocess.run(["ffmpeg", "-v", "error", "-i", src, os.path.join(d, name, "%04d.png")], check=True)
        os.makedirs(os.path.join(d, "out"))

        last = {k: len(os.listdir(os.path.join(d, k))) for k in ("tp", "fp")}

        def shot(kind, i, box):
            i = min(last[kind] - 1, i + LAG[kind])
            return Image.open(os.path.join(d, kind, "%04d.png" % (i + 1))).convert("RGB").crop(box).resize((W, 750), Image.LANCZOS)

        n = 0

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

        for k, t in enumerate(ORDER):
            for q in range(TURN):
                put(shot("tp", k * TURN + q, (330, 190, 1590, 1065)), shot("fp", k * FP + q, (365, 0, 1920, 1080)), "%s %s" % (concept, S.TYPE[t]), notes.get(t, ""))
        for j, t in enumerate(("sword", "shield", "scythe")):
            for q in range(NIGHT):
                i = len(ORDER) * TURN + j * NIGHT + q
                put(shot("tp", i, (330, 190, 1590, 1065)), shot("tp", i, (520, 330, 1420, 955)), "%s %s" % (concept, S.TYPE[t]), "밤에 본 모습")
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-framerate", "12", "-i", os.path.join(d, "out", "%04d.png"), "-c:v", "libx264", "-pix_fmt", "yuv420p", "-crf", "23",
                        "-preset", "slow", "-movflags", "+faststart", out], check=True)
        print(out, n, "장", os.path.getsize(out) // 1024, "KB")


if __name__ == "__main__":
    main(*sys.argv[1:6])
