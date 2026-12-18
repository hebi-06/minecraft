#!/usr/bin/env python3
"""다시 만든 그림 (PNG) 가운데 git 에 있는 것과 픽셀이 같은 파일은 git 의 파일로 되돌림.

그림 생성기 (weapon_models.py · weapon_concept_art.py …) 는 폴더를 비우고 모두 다시 쓰는데, Pillow · zlib 판이 다르면 픽셀이 같아도 압축된 바이트가 달라
바뀌지 않은 그림까지 바뀐 것으로 잡힌다 (2026-12-17 작업 환경이 바뀌며 62 파일). 생성기를 돌린 뒤 이것을 돌리면 정말 바뀐 그림만 남는다.

  python3 tools/png_keep_same.py            # 작업 폴더에서 바뀐 PNG 를 살펴 픽셀이 같으면 되돌림
  python3 tools/png_keep_same.py --dry      # 되돌리지 않고 세기만
"""
import io
import subprocess
import sys

import numpy as np
from PIL import Image


def same_pixels(a, b):
    """두 그림 (PIL) 이 같은지: 크기 · 방식 · 픽셀 (RGBA 로 풀어서) · 팔레트"""
    if a.size != b.size or a.mode != b.mode:
        return False
    if a.mode == "P" and a.getpalette() != b.getpalette():
        return False
    return bool(np.array_equal(np.asarray(a.convert("RGBA")), np.asarray(b.convert("RGBA"))))


def main(argv):
    dry = "--dry" in argv
    out = subprocess.run(["git", "status", "--short", "--untracked-files=no"], capture_output=True, text=True, check=True).stdout
    files = [line[3:] for line in out.splitlines() if line[:2].strip() == "M" and line.endswith(".png")]
    same, changed = [], []
    for f in files:
        old = subprocess.run(["git", "show", "HEAD:" + f], capture_output=True, check=True).stdout
        (same if same_pixels(Image.open(io.BytesIO(old)), Image.open(f)) else changed).append(f)
    if same and not dry:
        for i in range(0, len(same), 200):
            subprocess.run(["git", "checkout", "--"] + same[i:i + 200], check=True)
    print("픽셀이 같은 그림 %d (%s) · 정말 바뀐 그림 %d" % (len(same), "그대로 둠" if dry else "되돌림", len(changed)))
    for f in changed:
        print("  바뀜", f)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
